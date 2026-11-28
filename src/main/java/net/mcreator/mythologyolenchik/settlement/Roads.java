package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.BiomeTags;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import javax.annotation.Nullable;

import java.util.WeakHashMap;
import java.util.Set;
import java.util.PriorityQueue;
import java.util.Optional;
import java.util.Map;
import java.util.List;
import java.util.HashSet;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.concurrent.Future;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

/**
 * Чумацькі шляхи між селищами — від кінця сільської вулиці до кінця вулиці сусіднього села, хоч яка відстань. Мод
 * наперед знає, де стоятимуть селища, як ляжуть їхні вулиці й як вони зватимуться (за тим самим розкладом, що й
 * генератор світу). Маршрут шукається по рельєфу (A* на сітці 16×16): шлях обходить гори, озера, ставки й чужі села, а
 * через річку, яку не обійти, кладе широкий міст із поруччям. Морем шляху нема. Висота шляху згладжена (не більше
 * блока на три кроки); полотно — рівна натоптана земля завширшки 3 блоки, з підсипкою і зрізаними узбіччями. Дерева на
 * шляху рубаються цілком, а обрубки довкола прибираються. Шляхом їздять чумацькі валки.
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Roads {
	private static final int FOREST_CLEARANCE = 26;

	private static boolean forest(long seed, int x, int z, int clearance) {
		return net.mcreator.mythologyolenchik.forest.HiddenForests.reservesRoad(seed, x, z, clearance);
	}

	private static boolean crossesForest(long seed, int[] road, int clearance) {
		for (int i = 0; i + 3 < road.length; i += 4) {
			int x = road[i], z = road[i + 1];
			if (forest(seed, x, z, clearance)) return true;
			if (i + 7 < road.length && forestAlong(seed, x, z, road[i + 4], road[i + 5], clearance)) return true;
		}
		return false;
	}

	private static boolean forestAlong(long seed, int fromX, int fromZ, int toX, int toZ, int clearance) {
		int dx = toX - fromX, dz = toZ - fromZ;
		int steps = Math.max(Math.abs(dx), Math.abs(dz)) / 3 + 1;
		for (int i = 1; i < steps; i++)
			if (forest(seed, fromX + dx * i / steps, fromZ + dz * i / steps, clearance)) return true;
		return false;
	}

	private static final String NODES = "RN3", ROADS = "RD3", REGIONS = "RR4", PLANNED = "RP3", TIDY = "TD9";
	private static final ResourceKey<Structure> SETTLEMENT = key("settlement");
	private static final List<ResourceKey<Structure>> HUTS = List.of(key("chicken_hut"), key("swamp_hut_boss"));
	/** Скільки регіонів розкладу (по 26 чанків) навколо кожного відомого селища передбачати. */
	private static final int AHEAD = 2;
	/** Крок сітки пошуку маршруту. */
	private static final int G = 16;
	/** Найдовший міст; довша вода — то вже море чи велике озеро, шляху нема. */
	private static final int MAX_BRIDGE = 56;
	private static final int ST_PLAN = 0, ST_OK = 1, ST_NONE = 2;

	private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "olenchik-roads");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY); // генерація чанків важливіша за прокладання шляхів
		return t;
	});
	private static final ExecutorService PREDICT = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "olenchik-settlement-preview");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY); // генерація чанків важливіша за прокладання шляхів
		return t;
	});
	private static Future<SettlementStructure.Preview> prediction;
	private static SettlementData predictionData;
	private static long predictionRegion;

	@net.minecraftforge.eventbus.api.SubscribeEvent
	public static void stopped(net.minecraftforge.event.server.ServerStoppedEvent event) {
		if (job != null)
			job.cancel(true);
		if (prediction != null)
			prediction.cancel(true);
		job = null;
		jobData = null;
		prediction = null;
		predictionData = null;
		DECODED.clear();
		INDEX.clear();
		RESEND.clear();
		SettlementStructure.clearPlans();
		RoadTerrain.clear();
	}

	@Nullable
	private static Future<int[]> job;
	@Nullable
	private static SettlementData jobData;
	private static int jobRoad = -1;
	private static long jobStart;
	private static volatile int jobExpanded;
	private static final Map<int[], List<int[]>> DECODED = new WeakHashMap<>();
	private static final Map<int[], Map<Long, List<Integer>>> INDEX = new WeakHashMap<>();

	private Roads() {
	}

	private static ResourceKey<Structure> key(String id) {
		return ResourceKey.create(Registries.STRUCTURE, new ResourceLocation("mythology_olenchik", id));
	}

	private static ListTag roads(SettlementData data) {
		return data.global.getList(ROADS, Tag.TAG_COMPOUND);
	}

	private static ListTag nodes(SettlementData data) {
		return data.global.getList(NODES, Tag.TAG_COMPOUND);
	}

	// ------------------------------------------------------------------ вузли (селища, відомі й передбачені)

	/**
	 * Найближче місто до точки: уже знане або ще не збудоване — з того самого розкладу регіонів, за яким генерується світ
	 * (місто — посередині кожного гурту 3×3 регіонів, якщо земля там годиться). null — поблизу нема.
	 */
	@javax.annotation.Nullable
	public static BlockPos findCity(ServerLevel l, BlockPos from) {
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (Settlement s : SettlementData.get(l).all())
			if (CityLife.city(s) && s.center.distSqr(from) < bd) {
				bd = s.center.distSqr(from);
				best = s.center;
			}
		Optional<Holder.Reference<Structure>> sh = l.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(SETTLEMENT);
		if (sh.isEmpty())
			return best;
		ChunkGeneratorStructureState state = l.getChunkSource().getGeneratorState();
		RandomSpreadStructurePlacement rp = null;
		for (StructurePlacement p : state.getPlacementsForStructure(sh.get()))
			if (p instanceof RandomSpreadStructurePlacement r) {
				rp = r;
				break;
			}
		if (rp == null)
			return best;
		int spacing = rp.spacing();
		int rx0 = Math.floorDiv(from.getX() >> 4, spacing), rz0 = Math.floorDiv(from.getZ() >> 4, spacing);
		java.util.List<int[]> cand = new java.util.ArrayList<>();
		for (int dx = -10; dx <= 10; dx++)
			for (int dz = -10; dz <= 10; dz++)
				if (SettlementStructure.cityRegion(rx0 + dx, rz0 + dz))
					cand.add(new int[] {rx0 + dx, rz0 + dz});
		cand.sort(java.util.Comparator.comparingDouble(r -> Math.pow((r[0] + 0.5) * spacing * 16 - from.getX(), 2) + Math.pow((r[1] + 0.5) * spacing * 16 - from.getZ(), 2)));
		int tries = 0;
		for (int[] r : cand) {
			ChunkPos cp = rp.getPotentialStructureChunk(state.getLevelSeed(), r[0] * spacing, r[1] * spacing);
			double dd = Math.pow(cp.getMiddleBlockX() - from.getX(), 2) + Math.pow(cp.getMiddleBlockZ() - from.getZ(), 2);
			if (dd > bd + 200 * 200)
				break; // далі лише дальші за вже знане місто
			if (!rp.isStructureChunk(state, cp.x, cp.z))
				continue;
			Structure.GenerationContext g = context(l, cp);
			SettlementStructure.Preview p = g == null ? null : SettlementStructure.preview(g);
			if (p != null && p.wall() > 0) {
				BlockPos at = new BlockPos(p.x(), p.y(), p.z());
				if (at.distSqr(from) < bd)
					best = at;
				break;
			}
			if (++tries >= 16)
				break;
		}
		return best;
	}

	@Nullable
	private static Structure.GenerationContext context(ServerLevel l, ChunkPos cp) {
		Optional<Holder.Reference<Structure>> sh = l.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(SETTLEMENT);
		if (sh.isEmpty())
			return null;
		ChunkGenerator gen = l.getChunkSource().getGenerator();
		ChunkGeneratorStructureState state = l.getChunkSource().getGeneratorState();
		return new Structure.GenerationContext(l.registryAccess(), gen, gen.getBiomeSource(), l.getChunkSource().randomState(), l.getStructureManager(), state.getLevelSeed(), cp, l,
				sh.get().value().biomes()::contains);
	}

	private static CompoundTag node(SettlementStructure.Preview p, int s) {
		CompoundTag n = new CompoundTag();
		n.putInt("X", p.x());
		n.putInt("Z", p.z());
		n.putBoolean("MX", p.mainX());
		n.putInt("ML", p.mainLen());
		n.putInt("CL", p.crossLen());
		n.putInt("W", p.wall());
		n.putInt("S", s);
		if (p.culture() != null)
			n.putString("C", p.culture().id);
		n.putLong("SD", p.seed());
		return n;
	}

	/** Зареєстровані селища — у вузли (прив'язати до передбаченого поруч або додати новий). */
	private static void bindSettlements(ServerLevel l, SettlementData data) {
		ListTag ns = nodes(data);
		boolean changed = false;
		for (Settlement s : data.all()) {
			boolean found = false;
			for (int i = 0; i < ns.size() && !found; i++)
				found = ns.getCompound(i).getInt("S") == s.id + 1;
			if (found)
				continue;
			int best = nearNode(ns, s.center.getX(), s.center.getZ(), 48, true);
			if (best >= 0) {
				ns.getCompound(best).putInt("S", s.id + 1);
				ns.getCompound(best).remove("Legacy");
			} else {
				Structure.GenerationContext g = context(l, new ChunkPos(s.center));
				CompoundTag n;
				SettlementStructure.Preview preview = g == null ? null : SettlementStructure.preview(g);
				if (preview != null) {
					n = node(preview, s.id + 1);
				} else {
					n = new CompoundTag();
					n.putInt("X", s.center.getX());
					n.putInt("Z", s.center.getZ());
					n.putBoolean("MX", true);
					n.putInt("ML", 50);
					n.putInt("CL", 30);
					n.putInt("S", s.id + 1);
				}
				n.putInt("X", s.center.getX());
				n.putInt("Z", s.center.getZ());
				n.putString("N", s.name);
				ns.add(n);
			}
			changed = true;
		}
		if (changed) {
			data.global.put(NODES, ns);
			data.changed();
		}
	}

	private static int nearNode(ListTag ns, int x, int z, int r, boolean freeOnly) {
		int best = -1;
		double bd = (double) r * r;
		for (int i = 0; i < ns.size(); i++) {
			CompoundTag n = ns.getCompound(i);
			if (!freeOnly && n.getBoolean("Legacy") || freeOnly && n.getInt("S") != 0)
				continue;
			double dx = n.getInt("X") - x, dz = n.getInt("Z") - z;
			if (dx * dx + dz * dz < bd) {
				bd = dx * dx + dz * dz;
				best = i;
			}
		}
		return best;
	}

	/** Назва, яку наперед дано передбаченому селищу тут (щоб на дошці й у чутках вона була та сама). */
	@Nullable
	static String reservedName(SettlementData data, BlockPos center) {
		ListTag ns = nodes(data);
		int i = nearNode(ns, center.getX(), center.getZ(), 48, true);
		return i < 0 || !ns.getCompound(i).contains("N") ? null : ns.getCompound(i).getString("N");
	}

	/** Перенесення старого кешу: збережені села й дороги лишаються, хибні передбачення перераховуються. */
	private static void upgrade(SettlementData data) {
		if (data.global.getInt("RoadVersion") == 4)
			upgradeCities(data);
		if (data.global.getInt("RoadVersion") >= 4)
			return;
		ListTag ns = nodes(data);
		for (Tag tag : ns) {
			CompoundTag n = (CompoundTag) tag;
			if (n.getInt("S") == 0)
				n.putBoolean("Legacy", true);
		}
		for (Tag tag : roads(data)) {
			CompoundTag r = (CompoundTag) tag;
			int a = r.getInt("A"), b = r.getInt("B");
			boolean legacy = a >= ns.size() || b >= ns.size() || ns.getCompound(a).getBoolean("Legacy") || ns.getCompound(b).getBoolean("Legacy");
			if (legacy && r.getInt("St") != ST_OK) {
				r.putInt("St", ST_NONE);
				r.putBoolean("Legacy", true);
			} else if (!legacy && r.getInt("St") == ST_NONE)
				r.putInt("St", ST_PLAN);
		}
		data.global.putInt(PLANNED, -1);
		data.global.putInt("RoadVersion", 4);
		data.changed();
	}

	/** v5: міста тепер у серединних регіонах — старі передбачення там (як села) перераховуємо. */
	private static void upgradeCities(SettlementData data) {
		ListTag ns = nodes(data);
		Set<Long> drop = new HashSet<>();
		for (Tag tag : ns) {
			CompoundTag n = (CompoundTag) tag;
			int rx = Math.floorDiv(n.getInt("X") >> 4, SettlementStructure.REGION), rz = Math.floorDiv(n.getInt("Z") >> 4, SettlementStructure.REGION);
			if (n.getInt("S") == 0 && !n.getBoolean("Legacy") && n.getInt("W") == 0 && SettlementStructure.cityRegion(rx, rz)) {
				n.putBoolean("Legacy", true);
				drop.add(ChunkPos.asLong(rx, rz));
			}
		}
		for (Tag tag : roads(data)) {
			CompoundTag r = (CompoundTag) tag;
			int a = r.getInt("A"), b = r.getInt("B");
			boolean legacy = a >= ns.size() || b >= ns.size() || ns.getCompound(a).getBoolean("Legacy") || ns.getCompound(b).getBoolean("Legacy");
			if (legacy && r.getInt("St") != ST_OK) {
				r.putInt("St", ST_NONE);
				r.putBoolean("Legacy", true);
			}
		}
		List<Long> keep = new ArrayList<>();
		for (long c : data.global.getLongArray(REGIONS))
			if (!drop.contains(c))
				keep.add(c);
		data.global.put(REGIONS, new LongArrayTag(keep.stream().mapToLong(Long::longValue).toArray()));
		data.global.putInt(PLANNED, -1);
		data.global.putInt("RoadVersion", 5);
		data.changed();
	}

	/** Для мапи: усі вузли — і збудовані, і лише передбачені (щоб село стояло там, де сходяться шляхи). */
	static ListTag mapNodes(SettlementData data) {
		return nodes(data);
	}

	private static void rerouteThroughForests(ServerLevel level, SettlementData data) {
		var layout = net.mcreator.mythologyolenchik.forest.HiddenForests.get();
		if (data.global.getBoolean("ForestRoutes") || layout == null || layout.seed != level.getSeed()) return;
		for (Tag entry : roads(data)) {
			CompoundTag road = (CompoundTag) entry;
			if (road.getInt("St") != ST_OK || !crossesForest(level.getSeed(), road.getIntArray("P"), 12)) continue;
			road.putInt("St", road.getBoolean("Spur") || road.getBoolean("Legacy") ? ST_NONE : ST_PLAN);
			for (String tag : new String[]{"P", "Done", "Anc0", "Anc1", "Retry", "InnDone"}) road.remove(tag);
		}
		data.global.putBoolean("ForestRoutes", true);
		data.changed();
	}

	/** Перевірка майданів і ділянок працює у фоні, а до світу додається тільки готовий результат. */
	private static void predictOne(ServerLevel l, SettlementData data) {
		if (prediction != null) {
			if (predictionData != data) {
				prediction.cancel(true);
				prediction = null;
			} else if (!prediction.isDone())
				return;
			else {
				try {
					SettlementStructure.Preview at = prediction.get();
					if (at != null) {
						ListTag ns = nodes(data);
						if (nearNode(ns, at.x(), at.z(), 96, false) < 0) {
							CompoundTag n = node(at, 0);
							Set<String> used = new HashSet<>();
							for (Settlement o : data.all())
								used.add(o.name);
							for (Tag t : ns)
								used.add(((CompoundTag) t).getString("N"));
							if (at.culture() != null)
								n.putString("N", SettlementNames.pick(at.culture(), at.seed(), used));
							ns.add(n);
							data.global.put(NODES, ns);
						}
					}
					Set<Long> checked = new HashSet<>();
					for (long c : data.global.getLongArray(REGIONS))
						checked.add(c);
					checked.add(predictionRegion);
					data.global.put(REGIONS, new LongArrayTag(checked.stream().mapToLong(Long::longValue).toArray()));
					data.changed();
				} catch (Exception ex) {
					net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.warn("[olenchik roads] settlement preview failed", ex);
				}
				prediction = null;
			}
		}
		Optional<Holder.Reference<Structure>> sh = l.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(SETTLEMENT);
		if (sh.isEmpty())
			return;
		ChunkGeneratorStructureState state = l.getChunkSource().getGeneratorState();
		RandomSpreadStructurePlacement rp = null;
		for (StructurePlacement sp : state.getPlacementsForStructure(sh.get()))
			if (sp instanceof RandomSpreadStructurePlacement r) {
				rp = r;
				break;
			}
		if (rp == null)
			return;
		Set<Long> checked = new HashSet<>();
		for (long c : data.global.getLongArray(REGIONS))
			checked.add(c);
		int spacing = rp.spacing();
		long best = 0;
		double priority = Double.MAX_VALUE;
		boolean found = false;
		for (Settlement s : data.all()) {
			int rx = Math.floorDiv(s.center.getX() >> 4, spacing), rz = Math.floorDiv(s.center.getZ() >> 4, spacing);
			for (int dx = -AHEAD; dx <= AHEAD; dx++)
				for (int dz = -AHEAD; dz <= AHEAD; dz++) {
					long key = ChunkPos.asLong(rx + dx, rz + dz);
					if (checked.contains(key))
						continue;
					double rank = (dx * dx + dz * dz) * 256.0 * spacing * spacing;
					for (ServerPlayer p : l.players())
						rank = Math.min(rank, Math.pow((rx + dx + 0.5) * spacing * 16 - p.getX(), 2) + Math.pow((rz + dz + 0.5) * spacing * 16 - p.getZ(), 2));
					if (rank < priority) {
						priority = rank;
						best = key;
						found = true;
					}
				}
		}
		if (!found)
			return;
		ChunkPos region = new ChunkPos(best);
		ChunkPos cp = rp.getPotentialStructureChunk(state.getLevelSeed(), region.x * spacing, region.z * spacing);
		Structure.GenerationContext g = context(l, cp);
		boolean valid = rp.isStructureChunk(state, cp.x, cp.z);
		predictionData = data;
		predictionRegion = best;
		prediction = PREDICT.submit(() -> valid && g != null ? SettlementStructure.preview(g) : null);
	}

	// ------------------------------------------------------------------ план шляхів

	/** Кожен вузол — до двох найближчих сусідів (без обмеження відстані). */
	private static void plan(SettlementData data) {
		ListTag ns = nodes(data);
		if (data.global.getInt(PLANNED) == ns.size())
			return;
		ListTag rs = roads(data);
		Set<String> have = new HashSet<>();
		for (Tag t : rs)
			have.add(((CompoundTag) t).getInt("A") + "-" + ((CompoundTag) t).getInt("B"));
		for (int i = 0; i < ns.size(); i++) {
			if (ns.getCompound(i).getBoolean("Legacy"))
				continue;
			List<Integer> near = new ArrayList<>();
			for (int j = 0; j < ns.size(); j++)
				if (j != i && !ns.getCompound(j).getBoolean("Legacy"))
					near.add(j);
			final int fi = i;
			near.sort((x, y) -> Double.compare(dist2(ns, fi, x), dist2(ns, fi, y)));
			int made = 0;
			// до міста сходяться шляхи від усіх сіл довкола
			boolean city = ns.getCompound(i).getInt("W") > 0;
			for (int k = 0; k < near.size() && k < (city ? 10 : 5) && made < (city ? 6 : 2); k++) {
				int j = near.get(k);
				if (city && dist2(ns, i, j) > 1100.0 * 1100.0)
					break;
				int a = Math.min(i, j), b = Math.max(i, j);
				String key = a + "-" + b;
				if (have.contains(key)) {
					made++;
					continue;
				}
				// не вести шлях повз інше селище майже впритул (тоді краще через нього)
				if (k > 0 && passesNear(ns, a, b))
					continue;
				// є третє село ближче до обох — їх з'єднає шлях через нього (а не два шляхи поруч)
				if (k > 0 && !city && viaThird(ns, a, b))
					continue;
				have.add(key);
				CompoundTag r = new CompoundTag();
				r.putInt("A", a);
				r.putInt("B", b);
				r.putInt("St", ST_PLAN);
				r.put("Done", new LongArrayTag(new long[0]));
				rs.add(r);
				made++;
			}
		}
		data.global.put(ROADS, rs);
		data.global.putInt(PLANNED, ns.size());
		data.changed();
	}

	/**
	 * Чи села a і b уже з'єднані іншими шляхами (готовими, а з planned — ще й запланованими, коротшими за цей), і той
	 * обхід не довший за 1.35 прямої відстані.
	 */
	private static boolean linked(ListTag rs, ListTag ns, int self, int a, int b, boolean planned) {
		int n = ns.size();
		double direct = Math.sqrt(dist2(ns, a, b));
		double[] best = new double[n];
		java.util.Arrays.fill(best, Double.MAX_VALUE);
		best[a] = 0;
		List<double[]> edges = new ArrayList<>();
		for (int ri = 0; ri < rs.size(); ri++) {
			CompoundTag o = rs.getCompound(ri);
			if (ri == self || o.getBoolean("Spur") || o.getBoolean("Legacy"))
				continue;
			int oa = o.getInt("A"), ob = o.getInt("B");
			if (oa >= n || ob >= n)
				continue;
			double len;
			if (o.getInt("St") == ST_OK)
				len = Math.max(Math.sqrt(dist2(ns, oa, ob)), o.getIntArray("P").length / 4.0);
			else if (planned && o.getInt("St") == ST_PLAN && (dist2(ns, oa, ob) < direct * direct || dist2(ns, oa, ob) == direct * direct && ri < self))
				len = Math.sqrt(dist2(ns, oa, ob)) * 1.15;
			else
				continue;
			edges.add(new double[] {oa, ob, len});
		}
		for (int pass = 0; pass < n; pass++) {
			boolean changed = false;
			for (double[] e : edges) {
				int p = (int) e[0], q = (int) e[1];
				if (best[p] + e[2] < best[q]) {
					best[q] = best[p] + e[2];
					changed = true;
				}
				if (best[q] + e[2] < best[p]) {
					best[p] = best[q] + e[2];
					changed = true;
				}
			}
			if (!changed)
				break;
		}
		return best[b] <= 1.35 * direct;
	}

	/**
	 * Чи є село k, ближче і до a, і до b, ніж вони одне до одного, і обхід через нього не довший за півтори прямої:
	 * тоді прямий шлях a—b ішов би майже поруч зі шляхами a—k і k—b (так і виходили «пучки» паралельних доріг).
	 */
	private static boolean viaThird(ListTag ns, int a, int b) {
		double ab = Math.sqrt(dist2(ns, a, b));
		for (int k = 0; k < ns.size(); k++) {
			if (k == a || k == b || ns.getCompound(k).getBoolean("Legacy"))
				continue;
			double ak = Math.sqrt(dist2(ns, a, k)), kb = Math.sqrt(dist2(ns, k, b));
			if (ak < ab && kb < ab && ak + kb < 1.5 * ab)
				return true;
		}
		return false;
	}

	/** У села ще нема жодного шляху (готового чи запланованого, крім відкинутих) — йому шлях потрібен будь-що. */
	private static boolean lonely(ListTag rs, int v) {
		for (int ri = 0; ri < rs.size(); ri++) {
			CompoundTag o = rs.getCompound(ri);
			if (o.getBoolean("Spur") || o.getBoolean("Legacy") || o.getInt("St") == ST_NONE)
				continue;
			if (o.getInt("A") == v || o.getInt("B") == v)
				return false;
		}
		return true;
	}

	private static double dist2(ListTag ns, int i, int j) {
		double dx = ns.getCompound(i).getInt("X") - ns.getCompound(j).getInt("X"), dz = ns.getCompound(i).getInt("Z") - ns.getCompound(j).getInt("Z");
		return dx * dx + dz * dz;
	}

	private static boolean passesNear(ListTag ns, int a, int b) {
		double ax = ns.getCompound(a).getInt("X"), az = ns.getCompound(a).getInt("Z"), bx = ns.getCompound(b).getInt("X"), bz = ns.getCompound(b).getInt("Z");
		double vx = bx - ax, vz = bz - az, len2 = Math.max(1, vx * vx + vz * vz);
		for (int k = 0; k < ns.size(); k++) {
			if (k == a || k == b)
				continue;
			double px = ns.getCompound(k).getInt("X") - ax, pz = ns.getCompound(k).getInt("Z") - az;
			double t = (px * vx + pz * vz) / len2;
			if (t <= 0.1 || t >= 0.9)
				continue;
			double qx = px - vx * t, qz = pz - vz * t;
			if (qx * qx + qz * qz < 90 * 90)
				return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ пошук маршруту (у фоновому потоці)

	/** Що треба знати про селище для маршруту: центр і вулиці. */
	private record VNode(int x, int z, boolean mainX, int mainLen, int crossLen, int wall) {
		static VNode of(CompoundTag n) {
			return new VNode(n.getInt("X"), n.getInt("Z"), n.getBoolean("MX"), n.getInt("ML"), n.getInt("CL"), n.getInt("W"));
		}

		/** Кінці вулиць: {x, z, куди веде назовні dx, dz}. */
		int[][] ports() {
			int m = mainLen + SettlementStructure.RESERVE_ROAD + 1, c = crossLen + 1;
			int[][] out = new int[4][];
			int k = 0;
			for (int dir : new int[] {1, -1}) {
				out[k++] = mainX ? new int[] {x + dir * m, z, dir, 0} : new int[] {x, z + dir * m, 0, dir};
				out[k++] = mainX ? new int[] {x, z + dir * c, 0, dir} : new int[] {x + dir * c, z, dir, 0};
			}
			return out;
		}

		/** Чи точка в межах села (вулиці з хатами обабіч) — шлях туди не йде. */
		boolean inside(int px, int pz) {
			int rx = px - x, rz = pz - z;
			if (wall > 0) // місто: шлях іде лише до брами, не попід стіною
				return Math.max(Math.abs(rx), Math.abs(rz)) <= wall + 3;
			int along = mainX ? rx : rz, lat = mainX ? rz : rx;
			if (Math.abs(along) <= mainLen + SettlementStructure.RESERVE_ROAD + 4 && Math.abs(lat) <= 22)
				return true;
			if (Math.abs(lat) <= crossLen + 8 && Math.abs(along) <= 22)
				return true;
			return rx * rx + rz * rz < 30 * 30;
		}
	}

	/** Маршрут між кінцями вулиць двох сіл: точки {x, z, y, міст?} підряд; порожньо — шляху нема (море, велика вода). */
	private static final class Router implements java.util.concurrent.Callable<int[]> {
		final ChunkGenerator gen;
		final RandomState rs;
		final BiomeSource biomes;
		final LevelHeightAccessor lh;
		final ChunkGeneratorStructureState state;
		final List<Holder<Structure>> huts;
		final int sea;
		final List<VNode> villages;
		final int ia, ib;
		final Map<Long, int[]> col = new HashMap<>();
		final RoadTerrain terrain;
		final List<int[]> existing;
		final long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
		final List<int[]> hutAt = new ArrayList<>();
		/** Клітинки сітки (світові), де шлях різав гору надто глибоко: повторний пошук їх оминає. */
		final Set<Long> banned = new HashSet<>();
		int worstCut, worstCx, worstCz;
		static final int MAX_CUT = 9;

		final List<int[]> blocked;
		/** Подвір'я всіх сіл (хати, конюшні, загони): шлях їх оминає, а не проходить крізь. */
		final List<int[]> villagePlots = new ArrayList<>();
		/** Відгалуження: з якого кінця вулиці (індекс ports()) і до якої точки чужого шляху {x, z, y}; -1 — звичайний шлях. */
		int spurPort = -1, spurX, spurZ, spurY;
		/** Номер шляху — для журналу olenchik_debug/roads/road_N.txt і картинки сітки road_N.png. */
		final int roadId;
		/** Готові шляхи між селами (не відгалуження): новий шлях може йти ними й вливатися в них. */
		final List<int[]> netRoads;
		/** До кожного готового шляху: {село A, село B, номер шляху}. */
		final List<int[]> netMeta;
		final StringBuilder trace = new StringBuilder();
		@Nullable
		java.awt.image.BufferedImage gridImage;

		void log(String s) {
			trace.append(s).append('\n');
		}

		Router(ServerLevel l, List<VNode> villages, int ia, int ib, List<int[]> existing, List<int[]> blocked, int roadId, List<int[]> netRoads, List<int[]> netMeta) {
			this.existing = existing;
			this.roadId = roadId;
			this.netRoads = netRoads;
			this.netMeta = netMeta;
			this.blocked = blocked;
			gen = l.getChunkSource().getGenerator();
			rs = l.getChunkSource().randomState();
			biomes = gen.getBiomeSource();
			lh = LevelHeightAccessor.create(l.getMinBuildHeight(), l.getHeight());
			state = l.getChunkSource().getGeneratorState();
			sea = l.getSeaLevel();
			huts = new ArrayList<>();
			for (ResourceKey<Structure> k : HUTS)
				l.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolder(k).ifPresent(huts::add);
			this.villages = villages;
			this.ia = ia;
			this.ib = ib;
			for (Settlement s : SettlementData.get(l).all())
				for (SettlementData.Building plot : s.buildings) {
					BoundingBox box = plot.box();
					villagePlots.add(new int[] {box.minX(), box.minZ(), box.maxX(), box.maxZ()});
				}
			VNode a = villages.get(ia), b = villages.get(ib);
			int margin = Math.max(160, (int) (Math.hypot(a.x - b.x, a.z - b.z) * 0.5));
			terrain = new RoadTerrain(l, Math.min(a.x, b.x) - margin, Math.min(a.z, b.z) - margin, Math.max(a.x, b.x) + margin, Math.max(a.z, b.z) + margin);
		}

		private void checkBudget() {
			if (Thread.currentThread().isInterrupted())
				throw new java.util.concurrent.CancellationException();
			if (System.nanoTime() > deadline)
				throw new DeferredRoute();
		}

		private static final class DeferredRoute extends RuntimeException {
		}

		/** {верх твердої землі, верх води (або = землі)} у колонці — з генератора, ще до появи чанків. */
		int[] column(int x, int z) {
			checkBudget();
			return col.computeIfAbsent(((long) x << 32) ^ (z & 0xffffffffL), k -> terrain.guide(x, z));
		}

		boolean ocean(int x, int z) {
			return biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z), rs.sampler()).is(BiomeTags.IS_OCEAN);
		}

		/** Де можуть стояти хати відьом у цій смузі: шлях їх обминає. */
		void findHuts(int x0, int z0, int x1, int z1) {
			for (Holder<Structure> h : huts)
				for (StructurePlacement sp : state.getPlacementsForStructure(h)) {
					if (!(sp instanceof RandomSpreadStructurePlacement rp))
						continue;
					int s = rp.spacing();
					for (int rx = Math.floorDiv(x0 >> 4, s); rx <= Math.floorDiv(x1 >> 4, s); rx++)
						for (int rz = Math.floorDiv(z0 >> 4, s); rz <= Math.floorDiv(z1 >> 4, s); rz++) {
							ChunkPos cp = rp.getPotentialStructureChunk(state.getLevelSeed(), rx * s, rz * s);
							if (!rp.isStructureChunk(state, cp.x, cp.z))
								continue;
							int hx = cp.getMiddleBlockX(), hz = cp.getMiddleBlockZ();
							int y = column(hx, hz)[0];
							if (h.value().biomes().contains(biomes.getNoiseBiome(QuartPos.fromBlock(hx), QuartPos.fromBlock(y), QuartPos.fromBlock(hz), rs.sampler())))
								hutAt.add(new int[] {hx, hz});
						}
				}
		}

		@Override
		public int[] call() {
			long t0 = System.nanoTime();
			int[] res = null;
			boolean deferred = false;
			try {
				res = spurPort >= 0 ? solveSpur() : solve();
				if (res != null && crossesForest(state.getLevelSeed(), res, 12)) {
					log("Згладжений маршрут зайшов у межі лісу");
					res = new int[0];
				}
				return res;
			} catch (DeferredRoute ex) {
				deferred = true;
				log("Не вклався у 8 с — порахую пізніше ще раз");
				return null;
			} finally {
				log("Підсумок: " + (deferred || res == null ? "відкладено" : res.length < 8 ? "шляху нема" : res.length / 4 + " точок") + ", " + (System.nanoTime() - t0) / 1_000_000 + " мс");
				if (gridImage != null)
					log("Картинка сітки road_" + roadId + ".png: клітинка " + G + " бл = 3 пікс., лівий верхній кут — x " + sx0 * G + ", z " + sz0 * G
							+ ". Сіре — земля (світліше вище), помаранчеве — урвище в клітинці, червоне — село/подвір'я/споруда, синє — вода, зеленкувате — переглянуті, жовте — шлях, блакитне/рожеве/бурштинове — старти, фініші й з'їзди готових шляхів.");
				RoadDiag.write("roads/road_" + roadId + ".txt", trace.toString(), false);
				if (gridImage != null)
					RoadDiag.png("roads/road_" + roadId + ".png", gridImage);
			}
		}

		private int[] solve() {
			worstCut = 0;
			int[] res = solveOnce();
			// шлях свердлив гору (виїмка глибша за MAX_CUT) — заборонити ту місцину й шукати обхід; до 4 разів
			while (res != null && res.length >= 8 && worstCut > MAX_CUT && banned.size() < 4 * 9) {
				int gx = Math.floorDiv(worstCx, G), gz = Math.floorDiv(worstCz, G);
				for (int dx = -1; dx <= 1; dx++)
					for (int dz = -1; dz <= 1; dz++)
						banned.add(pkey(gx + dx, gz + dz));
				log("Виїмка " + worstCut + " блоків біля " + worstCx + " " + worstCz + " — це вже свердління гори; обходжу цю місцину, шукаю знову");
				worstCut = 0;
				trace.append("--- повторний пошук ---\n");
				res = solveOnce();
			}
			return res;
		}

		private int[] solveOnce() {
			VNode va = villages.get(ia), vb = villages.get(ib);
			int[] pa = dry(port(va, vb)), pb = dry(port(vb, va));
			int sax = pa[0] + pa[2] * 10, saz = pa[1] + pa[3] * 10, sbx = pb[0] + pb[2] * 10, sbz = pb[1] + pb[3] * 10;
			log("Шлях №" + roadId + ": село #" + ia + " (" + va.x + " " + va.z + ") → село #" + ib + " (" + vb.x + " " + vb.z + "), напряму " + (int) Math.hypot(va.x - vb.x, va.z - vb.z) + " бл.");
			log("Кінці вулиць: A " + pa[0] + " " + pa[1] + " (виїзд " + sax + " " + saz + "), B " + pb[0] + " " + pb[1] + " (виїзд " + sbx + " " + sbz + ")");
			Net net = buildNet();
			// один прохід: круті схили й урвища дуже дорогі (шлях їх обходить), а неможливі — лише зовсім стрімкі
			int[] states = null;
			for (int attempt = 0; attempt < 4; attempt++) {
				states = search(sax, saz, sbx, sbz, net);
				if (states == null)
					return new int[0];
				// Точний прохід лише знайденим коридором: уточнюємо схили й повторюємо пошук, якщо він зрізав урвище.
				String unsafe = null;
				for (int i = 0; i < states.length; i++) {
					if (states[i] >= sW)
						continue;
					checkBudget();
					double[] point = cellCenter(states[i]);
					int x = (int) point[0], z = (int) point[1];
					int[] c = terrain.exact(x, z);
					col.put(pkey(x, z), c);
					if (c[1] - c[0] > 14 || c[1] > c[0] && ocean(x, z))
						unsafe = "глибоку воду біля " + x + " " + z;
					if (i > 0 && states[i - 1] < sW) {
						double[] pp = cellCenter(states[i - 1]);
						int[] pc = col.get(pkey((int) pp[0], (int) pp[1]));
						if (pc != null && Math.abs(Math.max(c[0], c[1]) - Math.max(pc[0], pc[1])) > 0.9 * Math.hypot(point[0] - pp[0], point[1] - pp[1]))
							unsafe = "урвище між " + (int) pp[0] + " " + (int) pp[1] + " (висота " + Math.max(pc[0], pc[1]) + ") і " + x + " " + z + " (" + Math.max(c[0], c[1]) + ")";
					}
				}
				if (unsafe == null)
					break;
				log("Спроба " + (attempt + 1) + ": коридор зрізав " + unsafe + " — уточнив висоти, шукаю знову");
				if (attempt == 3) {
					log("Після 4 спроб коридор досі небезпечний — відкладено");
					return null;
				}
			}
			// стани пошуку → ділянки: готовим шляхом (точки копіюються як є) і нові (згладжені, з висотами)
			List<int[]> out = new ArrayList<>();
			int m = states.length;
			for (int i = 0; i < m;) {
				boolean onNet = states[i] >= sW;
				int j = i;
				while (j + 1 < m && (states[j + 1] >= sW) == onNet)
					j++;
				if (onNet) {
					int r = net.road[states[i] - sW], k0 = net.k[states[i] - sW], k1 = net.k[states[j] - sW];
					int[] P = netRoads.get(r);
					for (int k = k0;; k += k1 >= k0 ? 1 : -1) {
						add(out, new int[] {P[k * 4], P[k * 4 + 1], P[k * 4 + 2], P[k * 4 + 3]});
						if (k == k1)
							break;
					}
					log("Іде готовим шляхом №" + netMeta.get(r)[2] + " від " + P[k0 * 4] + " " + P[k0 * 4 + 1] + " до " + P[k1 * 4] + " " + P[k1 * 4 + 1] + " (" + (Math.abs(k1 - k0) + 1) + " точок)");
				} else {
					int[] sa = i > 0 ? nodePoint(net, states[i - 1]) : null, sb = j < m - 1 ? nodePoint(net, states[j + 1]) : null;
					if (sa != null)
						log("З'їзд із готового шляху біля " + sa[0] + " " + sa[1] + " (висота " + sa[2] + ")");
					List<double[]> line = new ArrayList<>();
					line.add(sa != null ? new double[] {sa[0] + 0.5, sa[1] + 0.5} : new double[] {sax, saz});
					for (int q = i + 1; q < j; q++)
						line.add(cellCenter(states[q]));
					for (int q = i + 1; q <= j; q++) {
						double[] a = cellCenter(states[q - 1]), b = cellCenter(states[q]);
						double ax = Math.abs(a[0] - b[0]), az = Math.abs(a[1] - b[1]);
						if ((ax > 1.5 * G || az > 1.5 * G) && !(Math.min(ax, az) > 0.5 * G && Math.min(ax, az) < 1.5 * G && Math.max(ax, az) < 2.5 * G))
							log("Проліт через яр/урвище: " + (int) a[0] + " " + (int) a[1] + " → " + (int) b[0] + " " + (int) b[1]);
					}
					line.add(sb != null ? new double[] {sb[0] + 0.5, sb[1] + 0.5} : new double[] {sbx, sbz});
					for (int it = 0; it < 3; it++)
						line = chaikin(line);
					if (sa == null)
						line.add(0, new double[] {pa[0], pa[1]});
					if (sb == null)
						line.add(new double[] {pb[0], pb[1]});
					int[] enc = build(raster(line), sa, sb);
					if (enc == null) {
						log("Нова ділянка: міст задовгий (понад " + MAX_BRIDGE + ") — шляху нема");
						return new int[0];
					}
					for (int q = 0; q + 3 < enc.length; q += 4)
						add(out, new int[] {enc[q], enc[q + 1], enc[q + 2], enc[q + 3]});
					if (sb != null)
						log("Вливається в готовий шлях біля " + sb[0] + " " + sb[1] + " (висота " + sb[2] + ")");
				}
				i = j + 1;
			}
			if (out.size() < 2)
				return new int[0];
			int[] res = new int[out.size() * 4];
			for (int i = 0; i < out.size(); i++)
				System.arraycopy(out.get(i), 0, res, i * 4, 4);
			return res;
		}

		static void add(List<int[]> out, int[] p) {
			if (out.isEmpty() || out.get(out.size() - 1)[0] != p[0] || out.get(out.size() - 1)[1] != p[1])
				out.add(p);
		}

		/** Нова ділянка: висоти (мости, яри, плавний профіль), серпантини; кінці, що вливаються в готовий шлях, — точно на його висоті. */
		@Nullable
		private int[] build(List<int[]> pts, @Nullable int[] sa, @Nullable int[] sb) {
			if (pts.size() < 4) {
				int[] o = new int[pts.size() * 4];
				for (int i = 0; i < pts.size(); i++) {
					o[i * 4] = pts.get(i)[0];
					o[i * 4 + 1] = pts.get(i)[1];
					o[i * 4 + 2] = sa != null ? sa[2] : sb != null ? sb[2] : terrain.exact(pts.get(i)[0], pts.get(i)[1])[0];
				}
				return o;
			}
			Lay lay = lay(pts);
			if (lay == null)
				return null;
			Set<Long> mountain = new HashSet<>();
			List<int[]> climbed = climb(pts, lay, mountain);
			if (climbed != pts) {
				pts = climbed;
				lay = lay(pts);
				if (lay == null)
					return null;
			}
			int n = pts.size();
			if (sa != null)
				pin(lay.y, 0, 1, sa[2]);
			if (sb != null)
				pin(lay.y, n - 1, -1, sb[2]);
			int[] enc = encode(pts, lay, mountain);
			int br = 0, tr = 0, mt = 0, fill = 0, cut = 0, fx = 0, fz = 0, cx = 0, cz = 0;
			for (int i = 0; i < n; i++) {
				int f = enc[i * 4 + 3], d = enc[i * 4 + 2] - lay.ground[i];
				if (f == 1)
					br++;
				else if (f == 2)
					tr++;
				else if (f == 4)
					mt++;
				else if (d > fill) {
					fill = d;
					fx = enc[i * 4];
					fz = enc[i * 4 + 1];
				} else if (-d > cut) {
					cut = -d;
					cx = enc[i * 4];
					cz = enc[i * 4 + 1];
				}
			}
			log("Нова ділянка: " + n + " точок від " + enc[0] + " " + enc[1] + " до " + enc[(n - 1) * 4] + " " + enc[(n - 1) * 4 + 1] + "; міст " + br + ", естакада " + tr + ", серпантин " + mt
					+ " точок; найвищий насип " + fill + (fill > 0 ? " (" + fx + " " + fz + ")" : "") + ", найглибша виїмка " + cut + (cut > 0 ? " (" + cx + " " + cz + ")" : ""));
			if (cut > worstCut) {
				worstCut = cut;
				worstCx = cx;
				worstCz = cz;
			}
			return enc;
		}

		/** Кінець ділянки — на висоті полотна, у яке вона вливається; далі плавно (блок на два кроки) до своєї висоти. */
		static void pin(double[] y, int from, int step, double h) {
			y[from] = h;
			for (int i = from + step; i >= 0 && i < y.length; i += step) {
				double c = Math.max(y[i - step] - 0.5, Math.min(y[i - step] + 0.5, y[i]));
				if (Math.abs(c - y[i]) < 0.01)
					break;
				y[i] = c;
			}
		}

		/** Готові шляхи як граф: вузли — кожна 6-та точка й кінці; уздовж шляху — дешево, з'їзд на сітку — лише з рівного земляного полотна. */
		private static final class Net {
			int n;
			int[] x, z, y, road, k, prev, next;
			boolean[] src, dst, join;
		}

		private static final int JOIN = 12;

		Net buildNet() {
			List<int[]> rows = new ArrayList<>();
			for (int r = 0; r < netRoads.size(); r++) {
				int n = netRoads.get(r).length / 4;
				if (n < 12)
					continue;
				for (int k = 0; k < n; k = k == n - 1 ? n : Math.min(n - 1, k + 6))
					rows.add(new int[] {r, k});
			}
			Net net = new Net();
			int N = rows.size(), srcs = 0, dsts = 0, joins = 0;
			net.n = N;
			net.x = new int[N];
			net.z = new int[N];
			net.y = new int[N];
			net.road = new int[N];
			net.k = new int[N];
			net.prev = new int[N];
			net.next = new int[N];
			net.src = new boolean[N];
			net.dst = new boolean[N];
			net.join = new boolean[N];
			for (int j = 0; j < N; j++) {
				int r = rows.get(j)[0], k = rows.get(j)[1];
				int[] P = netRoads.get(r), meta = netMeta.get(r);
				int n = P.length / 4;
				net.road[j] = r;
				net.k[j] = k;
				net.x[j] = P[k * 4];
				net.z[j] = P[k * 4 + 1];
				net.y[j] = P[k * 4 + 2];
				net.prev[j] = j > 0 && rows.get(j - 1)[0] == r ? j - 1 : -1;
				net.next[j] = j + 1 < N && rows.get(j + 1)[0] == r ? j + 1 : -1;
				net.src[j] = k == 0 && meta[0] == ia || k == n - 1 && meta[1] == ia;
				net.dst[j] = k == 0 && meta[0] == ib || k == n - 1 && meta[1] == ib;
				boolean ok = k >= 10 && k <= n - 11;
				for (int q = Math.max(0, k - 4); ok && q <= Math.min(n - 1, k + 4); q++)
					if (P[q * 4 + 3] != 0)
						ok = false;
				for (VNode v : villages)
					if (ok && v.inside(net.x[j], net.z[j]))
						ok = false;
				if (ok && inBox(blocked, net.x[j], net.z[j], 4))
					ok = false;
				net.join[j] = ok;
				srcs += net.src[j] ? 1 : 0;
				dsts += net.dst[j] ? 1 : 0;
				joins += ok ? 1 : 0;
			}
			log("Мережа: готових шляхів " + netRoads.size() + ", вузлів " + N + " (можливих з'їздів " + joins + "); готових шляхів від села A: " + srcs + ", до села B: " + dsts);
			return net;
		}

		int[] nodePoint(Net net, int state) {
			int j = state - sW;
			return new int[] {net.x[j], net.z[j], net.y[j]};
		}

		double[] cellCenter(int c) {
			return new double[] {(c % sw + sx0) * G + G / 2.0, (c / sw + sz0) * G + G / 2.0};
		}

		/**
		 * Відгалуження: від кінця вулиці, з якого не виходить жоден шлях, — до найближчого шляху між іншими селами (щоб
		 * доріжка з села не вела в нікуди, а вливалася в шлях). Кінець — точно на полотні того шляху, на його висоті.
		 */
		private int[] solveSpur() {
			VNode va = villages.get(ia);
			int[] pa = dry(va.ports()[spurPort]);
			log("Відгалуження №" + roadId + ": із кінця вулиці " + pa[0] + " " + pa[1] + " села #" + ia + " до шляху біля " + spurX + " " + spurZ);
			int sax = pa[0] + pa[2] * 10, saz = pa[1] + pa[3] * 10;
			List<double[]> cells = astar(sax, saz, spurX, spurZ, false);
			if (cells == null || cells.size() < 2)
				return new int[0];
			List<double[]> line = new ArrayList<>();
			line.add(new double[] {sax, saz});
			for (int i = 1; i < cells.size() - 1; i++)
				line.add(cells.get(i));
			line.add(new double[] {spurX, spurZ});
			for (int it = 0; it < 3; it++)
				line = chaikin(line);
			line.add(0, new double[] {pa[0], pa[1]});
			line.add(new double[] {spurX, spurZ});
			List<int[]> pts = raster(line);
			if (pts.size() < 8)
				return new int[0];
			Lay lay = lay(pts);
			if (lay == null)
				return new int[0];
			Set<Long> mountain = new HashSet<>();
			List<int[]> climbed = climb(pts, lay, mountain);
			if (climbed != pts) {
				pts = climbed;
				lay = lay(pts);
				if (lay == null)
					return new int[0];
			}
			// останні кроки — плавно (блок на два кроки) до висоти полотна, у яке вливається відгалуження
			int n = pts.size();
			lay.y[n - 1] = spurY;
			for (int i = n - 2; i >= 0; i--) {
				double c = Math.max(lay.y[i + 1] - 0.5, Math.min(lay.y[i + 1] + 0.5, lay.y[i]));
				if (Math.abs(c - lay.y[i]) < 0.01)
					break;
				lay.y[i] = c;
			}
			return encode(pts, lay, mountain);
		}

		/** Точки {x, z, y, позначка} підряд: міст, серпантин, естакада чи земляне полотно. */
		private int[] encode(List<int[]> pts, Lay lay, Set<Long> mountain) {
			int n = pts.size();
			double[] y = lay.y;
			int[] ground = lay.ground;
			boolean[] bridge = lay.bridge;
			int[] out = new int[n * 4];
			double[] lift = new double[n];
			for (int i = 0; i < n; i++)
				lift[i] = bridge[i] || mountain.contains(pkey(pts.get(i)[0], pts.get(i)[1])) ? 0 : y[i] - ground[i];
			boolean[] trestle = trestles(lift, ground);
			for (int i = 0; i < n; i++) {
				out[i * 4] = pts.get(i)[0];
				out[i * 4 + 1] = pts.get(i)[1];
				out[i * 4 + 2] = (int) Math.round(y[i]);
				// міст через воду — 1; серпантин у горі (кам'яна підпірна стінка й парапет) — 4;
				// глибокий яр (насип вийшов би вищим за 6 блоків) — дерев'яна естакада на палях — 2; нижче — земляний насип
				out[i * 4 + 3] = bridge[i] ? 1 : mountain.contains(pkey(pts.get(i)[0], pts.get(i)[1])) ? 4 : trestle[i] ? 2 : 0;
			}
			return out;
		}

		private record Lay(double[] y, int[] ground, boolean[] bridge, boolean[] span) {
		}

		/** Насип до 6 блоків — земляний (з укосами); естакада — лише над глибшим яром і не коротша за 5 кроків. */
		static boolean[] trestles(double[] lift, int[] ground) {
			int n = lift.length;
			boolean[] t = new boolean[n];
			for (int i = 0; i < n;) {
				if (lift[i] <= 8) {
					i++;
					continue;
				}
				int j = i;
				double hi = lift[i];
				while (j + 1 < n && lift[j + 1] > 6) {
					j++;
					hi = Math.max(hi, lift[j]);
				}
				// яр: земля перед і за прогоном майже на одній висоті; якщо ж це підйом на гору — лишається земляний насип з укосами
				int ga = ground[Math.max(0, i - 4)], gb = ground[Math.min(n - 1, j + 4)];
				boolean ravine = Math.abs(ga - gb) <= 5;
				if (ravine && (j - i + 1 >= 5 || hi > 12))
					for (int k = i; k <= j; k++)
						t[k] = true;
				i = j + 1;
			}
			return t;
		}

		static long pkey(int x, int z) {
			return ((long) x << 32) ^ (z & 0xffffffffL);
		}

		/** Висоти полотна вздовж точок: земля, мости через воду, плавний профіль. null — задовгий міст. */
		private Lay lay(List<int[]> pts) {
			int n = pts.size();
			// висота кожної точки (кеш генератора — по 4 блоки): земля, вода
			double[] y = new double[n];
			int[] ground = new int[n], top = new int[n];
			boolean[] wet = new boolean[n];
			for (int i = 0; i < n; i++) {
				if ((i & 15) == 0)
					checkBudget();
				int[] c = terrain.exact(pts.get(i)[0], pts.get(i)[1]);
				ground[i] = c[0];
				top[i] = c[1];
				wet[i] = c[1] > c[0];
				y[i] = c[0];
			}
			// острівці й мілини посеред води (до 6 кроків) — один суцільний міст, а не шматки
			for (int i = 0, last = -1; i < n; i++)
				if (wet[i]) {
					if (last >= 0 && i - last > 1 && i - last <= 7)
						for (int j = last + 1; j < i; j++)
							wet[j] = true;
					last = i;
				}
			// кожен міст — рівний настил від берега до берега (по 2 кроки на берег), над найвищою водою
			boolean[] bridge = new boolean[n];
			for (int i = 0; i < n;) {
				if (!wet[i]) {
					i++;
					continue;
				}
				int j = i, hi = Integer.MIN_VALUE, deep = 0;
				while (j + 1 < n && wet[j + 1])
					j++;
				for (int k = i; k <= j; k++) {
					hi = Math.max(hi, top[k]);
					deep = Math.max(deep, top[k] - ground[k]);
				}
				if (j - i + 1 <= 6 && deep <= 2 || j - i + 1 <= 3 && deep <= 4) {
					// калюжа — гать (засипає road)
					for (int k = i; k <= j; k++)
						y[k] = top[k] + 1;
					i = j + 1;
					continue;
				}
				if (j - i + 1 > MAX_BRIDGE)
					return null;
				int a0 = Math.max(0, i - 2), b0 = Math.min(n - 1, j + 2);
				// високі береги — настил на рівні нижчого берега (не пірнати до води й назад), але не вище 12 над водою
				double deck = Math.max(hi + 1, Math.min(Math.min(ground[a0], ground[b0]), hi + 12));
				for (int k = a0; k <= b0; k++) {
					bridge[k] = true;
					y[k] = deck;
				}
				i = b0 + 1;
			}
			// яр чи урвище (обидва краї майже на одній висоті, між ними глибоко й круто) — рівний проліт від краю до краю:
			// там, де він високо над землею, стане естакадою на палях, а не пірнатиме в яр і назад
			boolean[] fixed = bridge.clone(), span = new boolean[n];
			for (int i = 1; i < n - 2;) {
				if (bridge[i] || ground[i + 1] >= ground[i] - 1) {
					i++;
					continue;
				}
				int edge = ground[i], lo = edge, steep = 0, j = -1;
				for (int k = i + 1; k < n && k <= i + 140; k++) {
					if (bridge[k])
						break;
					lo = Math.min(lo, ground[k]);
					steep = Math.max(steep, Math.abs(ground[k] - ground[k - 1]));
					if (ground[k] >= edge - 2) {
						j = k;
						break;
					}
				}
				int depth = edge - lo;
				// яр — вузький і крутий (ширина не більша за тричі глибину); пологу долину шлях проходить по землі, вниз і вгору
				boolean ravine = j >= 0 && (depth >= 7 && steep >= 3 && j - i <= Math.max(10, 3 * depth) || depth >= 12 && j - i <= 2 * depth);
				if (!ravine) {
					i++;
					continue;
				}
				for (int k = i; k <= j; k++) {
					span[k] = true;
					fixed[k] = true;
					y[k] = ground[i] + (ground[j] - ground[i]) * (k - i) / (double) (j - i);
				}
				log("Яр біля " + pts.get(i)[0] + " " + pts.get(i)[1] + " — " + pts.get(j)[0] + " " + pts.get(j)[1] + ": глибина " + (edge - lo) + ", рівний проліт " + (j - i + 1) + " точок");
				i = j + 1;
			}
			profile(y, fixed);
			return new Lay(y, ground, bridge, span);
		}

		/**
		 * Серпантини: ділянки, де полотно відстає від землі більш ніж на 3 блоки (а земля помітно йде вгору чи вниз), —
		 * переплановуємо дрібною сіткою вздовж схилу: витки з петлями або навколо гори, не крутіше блока на два кроки.
		 * Повертає новий список (або той самий, якщо нічого не змінено); точки серпантину — у mountain.
		 */
		private List<int[]> climb(List<int[]> pts, Lay lay, Set<Long> mountain) {
			int n = pts.size();
			List<int[]> spans = new ArrayList<>();
			// і біля самого села: шлях знизу до села на горі теж іде витками, а не насипом чи палями від підніжжя
			for (int k = 3; k < n - 3; k++) {
				// і насип вище 3, і виїмка глибше 2 (траншея в горі) — шлях має обійти гору витками, а не різати її
				if (lay.bridge[k] || lay.span[k] || lay.y[k] - lay.ground[k] <= 4 && lay.ground[k] - lay.y[k] <= 3)
					continue;
				int a = Math.max(2, k - 28), b = Math.min(n - 3, k + 28);
				if (!spans.isEmpty() && a <= spans.get(spans.size() - 1)[1] + 12)
					spans.get(spans.size() - 1)[1] = Math.max(b, spans.get(spans.size() - 1)[1]);
				else
					spans.add(new int[] {a, b});
			}
			if (spans.isEmpty())
				return pts;
			List<int[]> out = new ArrayList<>();
			int last = 0;
			boolean changed = false;
			for (int[] sp : spans) {
				int a = sp[0], b = sp[1];
				boolean wet = false;
				for (int k = a; k <= b && !wet; k++)
					wet = lay.bridge[k] || lay.span[k];
				// через воду чи яр (кінці на одній висоті) серпантин не допоможе — лишається міст чи естакада
				if (wet || Math.abs(lay.ground[b] - lay.ground[a]) < 8 || a < last)
					continue;
				int[] pa = pts.get(a), pb = pts.get(b), pin = pts.get(Math.max(0, a - 4));
				List<double[]> fine = serpentine(pa[0], pa[1], pb[0], pb[1], Math.atan2(pa[1] - pin[1], pa[0] - pin[0]));
				if (fine == null) {
					// не вклалися витки на короткому відтинку — ширший відтинок схилу (більше місця для петель)
					int a2 = Math.max(Math.max(2, last), a - 30), b2 = Math.min(n - 3, b + 30);
					boolean wet2 = false;
					for (int k = a2; k <= b2 && !wet2; k++)
						wet2 = lay.bridge[k] || lay.span[k];
					if (!wet2 && (a2 != a || b2 != b)) {
						int[] qa = pts.get(a2), qb = pts.get(b2), qin = pts.get(Math.max(0, a2 - 4));
						fine = serpentine(qa[0], qa[1], qb[0], qb[1], Math.atan2(qa[1] - qin[1], qa[0] - qin[0]));
						if (fine != null) {
							a = a2;
							b = b2;
						}
					}
				}
				if (fine == null) {
					log("Схил біля " + pts.get(a)[0] + " " + pts.get(a)[1] + ": витки серпантину не вклалися (вода, село чи завелика гора) — лишається насип/виїмка");
					continue;
				}
				log("Серпантин: від " + pts.get(a)[0] + " " + pts.get(a)[1] + " до " + pts.get(b)[0] + " " + pts.get(b)[1] + ", перепад " + Math.abs(lay.ground[b] - lay.ground[a]) + " бл.");
				for (int k = last; k < a; k++)
					out.add(pts.get(k));
				for (int it = 0; it < 2; it++)
					fine = chaikin(fine);
				List<int[]> r = raster(fine);
				for (int[] q : r) {
					if (!out.isEmpty() && out.get(out.size() - 1)[0] == q[0] && out.get(out.size() - 1)[1] == q[1])
						continue;
					out.add(q);
					mountain.add(pkey(q[0], q[1]));
				}
				last = b + 1;
				changed = true;
			}
			if (!changed)
				return pts;
			for (int k = last; k < n; k++)
				if (out.isEmpty() || out.get(out.size() - 1)[0] != pts.get(k)[0] || out.get(out.size() - 1)[1] != pts.get(k)[1])
					out.add(pts.get(k));
			return out;
		}

		/**
		 * Дрібний пошук (клітинка 4 блоки) з напрямком руху: за крок поворот не більше 45°, тож розворот — це петля на три
		 * клітинки (витки за 12 блоків один від одного), а поворот коштує — витки виходять довгі, як на гірських шляхах.
		 * Ухил між клітинками — не більше блока на два кроки; вода, села, споруди при дорогах — ні.
		 */
		private List<double[]> serpentine(int sx, int sz, int tx, int tz, double inHeading) {
			final int F = 4;
			int hs = terrain.exact(sx, sz)[0], ht = terrain.exact(tx, tz)[0];
			int pad = 40 + Math.min(80, Math.abs(ht - hs));
			int x0 = Math.floorDiv(Math.min(sx, tx) - pad, F), z0 = Math.floorDiv(Math.min(sz, tz) - pad, F);
			int x1 = Math.floorDiv(Math.max(sx, tx) + pad, F), z1 = Math.floorDiv(Math.max(sz, tz) + pad, F);
			int w = x1 - x0 + 1, h = z1 - z0 + 1;
			if ((long) w * h > 30_000)
				return null;
			int[][] moves = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}, {2, 1}, {2, -1}, {-2, 1}, {-2, -1}, {1, 2}, {1, -2}, {-1, 2}, {-1, -2}};
			int M = moves.length;
			double[] ang = new double[M];
			for (int m = 0; m < M; m++)
				ang[m] = Math.atan2(moves[m][1], moves[m][0]);
			short[] hg = new short[w * h];
			byte[] ok = new byte[w * h]; // 0 — не знаємо, 1 — можна, 2 — ні
			java.util.function.IntPredicate free = c -> {
				if (ok[c] == 0) {
					int x = (c % w + x0) * F + F / 2, z = (c / w + z0) * F + F / 2;
					int[] col = terrain.exact(x, z);
					hg[c] = (short) col[0];
					boolean bad = forest(state.getLevelSeed(), x, z, FOREST_CLEARANCE) || col[1] > col[0] || inBox(blocked, x, z, 4);
					for (VNode v : villages)
						if (!bad && v.inside(x, z))
							bad = true;
					ok[c] = (byte) (bad ? 2 : 1);
				}
				return ok[c] == 1;
			};
			int sc = (Math.floorDiv(sx, F) - x0) + (Math.floorDiv(sz, F) - z0) * w, tc = (Math.floorDiv(tx, F) - x0) + (Math.floorDiv(tz, F) - z0) * w;
			ok[sc] = 0;
			ok[tc] = 0;
			free.test(sc);
			free.test(tc);
			ok[sc] = 1;
			ok[tc] = 1;
			int S = w * h * M;
			float[] gs = new float[S];
			int[] from = new int[S];
			java.util.Arrays.fill(gs, Float.MAX_VALUE);
			java.util.Arrays.fill(from, -1);
			java.util.BitSet closed = new java.util.BitSet(S);
			PriorityQueue<float[]> open = new PriorityQueue<>((p, q) -> Float.compare(p[0], q[0]));
			int tcx = tc % w, tcz = tc / w;
			for (int m = 0; m < M; m++) {
				double d = Math.abs(Math.atan2(Math.sin(ang[m] - inHeading), Math.cos(ang[m] - inHeading)));
				if (d > 0.8)
					continue;
				int st = sc * M + m;
				gs[st] = 0;
				open.add(new float[] {0, st});
			}
			int found = -1, expanded = 0;
			while (!open.isEmpty()) {
				checkBudget();
				float[] e = open.poll();
				int st = (int) e[1];
				if (closed.get(st))
					continue;
				closed.set(st);
				int c = st / M, hd = st % M;
				if (c == tc) {
					found = st;
					break;
				}
				if (++expanded > 160_000)
					return null;
				int cx = c % w, cz = c / w;
				for (int m = 0; m < M; m++) {
					double turn = Math.abs(Math.atan2(Math.sin(ang[m] - ang[hd]), Math.cos(ang[m] - ang[hd])));
					if (turn > 0.8)
						continue;
					int nx = cx + moves[m][0], nz = cz + moves[m][1];
					if (nx < 0 || nz < 0 || nx >= w || nz >= h)
						continue;
					int nc = nx + nz * w;
					if (!free.test(nc))
						continue;
					double len = F * Math.sqrt(moves[m][0] * moves[m][0] + moves[m][1] * moves[m][1]);
					double grade = Math.abs(hg[nc] - hg[c]) / len;
					if (grade > 0.5)
						continue;
					if (Math.abs(moves[m][0]) + Math.abs(moves[m][1]) == 3) {
						int mc = (cx + moves[m][0] / 2) + (cz + moves[m][1] / 2) * w;
						if (!free.test(mc) || Math.abs(hg[mc] - hg[c]) > len * 0.5 * 0.6 + 1)
							continue;
					}
					int ns = nc * M + m;
					if (closed.get(ns))
						continue;
					double cost = len * (1 + (grade > 0.3 ? 6 * (grade - 0.3) : 0)) + turn * 6;
					float ng = (float) (gs[st] + cost);
					if (ng < gs[ns]) {
						gs[ns] = ng;
						from[ns] = st;
						double ddx = (nx - tcx) * F, ddz = (nz - tcz) * F;
						double hh = Math.max(Math.sqrt(ddx * ddx + ddz * ddz), Math.abs(hg[nc] - ht) / 0.5);
						open.add(new float[] {(float) (ng + 1.3 * hh), ns});
					}
				}
			}
			if (found < 0)
				return null;
			List<double[]> path = new ArrayList<>();
			for (int st = found; st >= 0; st = from[st]) {
				int c = st / M;
				path.add(0, new double[] {(c % w + x0) * F + F / 2.0, (c / w + z0) * F + F / 2.0});
			}
			path.set(0, new double[] {sx + 0.5, sz + 0.5});
			path.set(path.size() - 1, new double[] {tx + 0.5, tz + 0.5});
			return path;
		}

		/** Кінець вулиці у воді (вулиця не йде в озеро) — шлях починається з останнього сухого місця вулиці, звідти й міст. */
		int[] dry(int[] p) {
			for (int k = 0; k <= 40; k += 2) {
				int x = p[0] - p[2] * k, z = p[1] - p[3] * k;
				int[] c = terrain.exact(x, z);
				if (c[1] <= c[0])
					return k == 0 ? p : new int[] {x, z, p[2], p[3]};
			}
			return p;
		}

		/** Кінець вулиці, з якого ще не йде інший шлях (якщо такий дивиться хоч трохи в бік b); інакше — найкращий. */
		int[] freePort(VNode a, VNode b) {
			int[] best = port(a, b);
			if (!used(dry(best)))
				return best;
			double dx = b.x - a.x, dz = b.z - a.z, len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
			int[] alt = null;
			double bd = 0.2;
			for (int[] p : a.ports()) {
				double dot = (p[2] * dx + p[3] * dz) / len;
				if (p != best && dot > bd && !used(dry(p))) {
					bd = dot;
					alt = p;
				}
			}
			return alt != null ? alt : best;
		}

		/** Чи з цього кінця вулиці вже виходить готовий шлях. */
		boolean used(int[] p) {
			for (int[] old : existing) {
				int n = old.length / 4;
				if (n < 2)
					continue;
				for (int e : new int[] {0, n - 1})
					if (Math.abs(old[e * 4] - p[0]) + Math.abs(old[e * 4 + 1] - p[1]) <= 6)
						return true;
			}
			return false;
		}

		/** Кінець вулиці села a, що найкраще дивиться на село b. */
		static int[] port(VNode a, VNode b) {
			double dx = b.x - a.x, dz = b.z - a.z, len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
			int[] best = null;
			double bd = -9;
			for (int[] p : a.ports()) {
				double dot = (p[2] * dx + p[3] * dz) / len;
				if (dot > bd) {
					bd = dot;
					best = p;
				}
			}
			return best;
		}

		/** Перепад висот усередині клітинки (крутий схил чи урвище між її кутами). */
		byte[] rgh;
		/** Сітка останнього пошуку: стан < sW — клітинка (sx0 + c % sw, sz0 + c / sw), інакше — вузол мережі sW + j. */
		int sW, sx0, sz0, sw;

		/** Пошук для відгалуження (без мережі): центри клітинок підряд; null — нема. */
		@Nullable
		List<double[]> astar(int sx, int sz, int tx, int tz, boolean strict) {
			int[] st = search(sx, sz, tx, tz, null);
			if (st == null)
				return null;
			List<double[]> out = new ArrayList<>();
			for (int s : st)
				out.add(cellCenter(s));
			return out;
		}

		private static final int[][] MOVES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}, {2, 1}, {2, -1}, {-2, 1}, {-2, -1}, {1, 2}, {1, -2}, {-1, 2}, {-1, -2}};

		/**
		 * A* по сітці: ціна — довжина, крутизна (гори обходимо), вода (озера обходимо, річку — мостом), чужі села й хати відьом.
		 * Готові шляхи — частина графа: ними йти втричі дешевше, з'їхати чи влитися — за невелику плату; тож новий шлях
		 * вливається в той, що вже веде в потрібний бік, а не біжить поруч паралельно. Над яром чи урвищем, де обидва краї на
		 * одній висоті, — проліт на 2–4 клітинки (естакада). Повертає стани від старту до фінішу; null — нема.
		 */
		@Nullable
		int[] search(int sx, int sz, int tx, int tz, @Nullable Net net) {
			int scx = Math.floorDiv(sx, G), scz = Math.floorDiv(sz, G), tcx = Math.floorDiv(tx, G), tcz = Math.floorDiv(tz, G);
			int dist = (int) Math.sqrt((double) (scx - tcx) * (scx - tcx) + (double) (scz - tcz) * (scz - tcz));
			int margin = Math.max(forestAlong(state.getLevelSeed(), sx, sz, tx, tz, FOREST_CLEARANCE) ? 26 : 16,
					(int) (dist * 0.45));
			int x0 = Math.min(scx, tcx) - margin, z0 = Math.min(scz, tcz) - margin, x1 = Math.max(scx, tcx) + margin, z1 = Math.max(scz, tcz) + margin;
			int w = x1 - x0 + 1, h = z1 - z0 + 1;
			if ((long) w * h > 400_000) {
				log("A*: сітка завелика (" + w + "×" + h + ")");
				return null;
			}
			if (hutAt.isEmpty())
				findHuts(x0 * G, z0 * G, x1 * G, z1 * G);
			int W = w * h, N = net == null ? 0 : net.n, S = W + N;
			sW = W;
			sx0 = x0;
			sz0 = z0;
			sw = w;
			float[] gs = new float[S];
			int[] from = new int[S];
			byte[] info = new byte[W]; // 0 — не знаємо, 1 — можна, 2 — не можна
			short[] hgt = new short[W];
			byte[] water = new byte[W];
			boolean[] closed = new boolean[S];
			rgh = new byte[W];
			java.util.Arrays.fill(gs, Float.MAX_VALUE);
			java.util.Arrays.fill(from, -1);
			int start = (scx - x0) + (scz - z0) * w, goal = (tcx - x0) + (tcz - z0) * w;
			double tgx = tcx * G + G / 2.0, tgz = tcz * G + G / 2.0;
			// вузли мережі — у своїх клітинках
			int[] cellOf = new int[N];
			Map<Integer, List<Integer>> joinAt = new HashMap<>();
			for (int j = 0; j < N; j++) {
				int cx = Math.floorDiv(net.x[j], G) - x0, cz = Math.floorDiv(net.z[j], G) - z0;
				cellOf[j] = cx >= 0 && cz >= 0 && cx < w && cz < h ? cx + cz * w : -1;
				if (cellOf[j] >= 0 && net.join[j])
					joinAt.computeIfAbsent(cellOf[j], q -> new ArrayList<>()).add(j);
			}
			PriorityQueue<float[]> open = new PriorityQueue<>((a, b) -> Float.compare(a[0], b[0]));
			gs[start] = 0;
			open.add(new float[] {0, start});
			for (int j = 0; j < N; j++)
				if (net.src[j]) {
					gs[W + j] = 0;
					open.add(new float[] {(float) (2.5 * Math.hypot(net.x[j] - tgx, net.z[j] - tgz)), W + j});
				}
			int expanded = 0, found = -1, jumps = 0;
			while (!open.isEmpty()) {
				checkBudget();
				float[] e = open.poll();
				int c = (int) e[1];
				if (closed[c])
					continue;
				closed[c] = true;
				if (c == goal || c >= W && net.dst[c - W]) {
					found = c;
					break;
				}
				if (++expanded > 90_000)
					break;
				jobExpanded = expanded;
				if (c >= W) {
					// вузол готового шляху: далі шляхом (дешево) або з'їзд на сітку
					int j = c - W;
					for (int nb : new int[] {net.prev[j], net.next[j]})
						if (nb >= 0)
							relax(gs, from, closed, open, c, W + nb, 0.3 * 0.8 * Math.abs(net.k[nb] - net.k[j]), net.x[nb], net.z[nb], tgx, tgz);
					int cc = cellOf[j];
					if (net.join[j] && cc >= 0 && !closed[cc]) {
						learn(cc, cc % w, cc / w, x0, z0, w, info, hgt, water, start, goal);
						double[] cp = {(cc % w + x0) * G + G / 2.0, (cc / w + z0) * G + G / 2.0};
						if (info[cc] != 2 && water[cc] == 0 && Math.abs(hgt[cc] - net.y[j]) <= 4)
							relax(gs, from, closed, open, c, cc, JOIN + Math.hypot(cp[0] - net.x[j], cp[1] - net.z[j]), cp[0], cp[1], tgx, tgz);
					}
					continue;
				}
				int cx = c % w, cz = c / w;
				learn(c, cx, cz, x0, z0, w, info, hgt, water, start, goal);
				boolean edge = false;
				for (int[] mv : MOVES) {
					int nx = cx + mv[0], nz = cz + mv[1];
					if (nx < 0 || nz < 0 || nx >= w || nz >= h)
						continue;
					int nc = nx + nz * w;
					if (closed[nc])
						continue;
					learn(nc, nx, nz, x0, z0, w, info, hgt, water, start, goal);
					if (info[nc] == 2 || nc != goal && !banned.isEmpty() && banned.contains(pkey(nx + x0, nz + z0)))
						continue;
					int wet = water[nc];
					// хід конем — через проміжну клітинку
					if (Math.abs(mv[0]) + Math.abs(mv[1]) == 3) {
						int mx = cx + mv[0] / 2, mz = cz + mv[1] / 2;
						int mc = Math.max(0, Math.min(w - 1, mx)) + Math.max(0, Math.min(h - 1, mz)) * w;
						learn(mc, mc % w, mc / w, x0, z0, w, info, hgt, water, start, goal);
						if (info[mc] == 2)
							continue;
						wet = Math.max(wet, water[mc]);
					}
					int fromX = (cx + x0) * G + G / 2, fromZ = (cz + z0) * G + G / 2;
					int toX = (nx + x0) * G + G / 2, toZ = (nz + z0) * G + G / 2;
					if (forestAlong(state.getLevelSeed(), fromX, fromZ, toX, toZ, 12)) continue;
					double len = G * Math.sqrt(mv[0] * mv[0] + mv[1] * mv[1]);
					double grade = Math.abs(hgt[nc] - hgt[c]) / len;
					int rg = rgh[nc];
					if (grade > 0.42 || rg > 11)
						edge = true;
					if (grade > 0.9)
						continue;
					if (rg > 11 && nc != goal)
						continue;
					double cost = len * (1 + 2.5 * grade + (grade > 0.2 ? 30 * (grade - 0.2) : 0) + (rg > 2 ? (rg - 2) * 2.0 : 0) + (grade > 0.42 ? 40 : 0)
							+ (rg > 6 ? (rg - 6) * 6.0 : 0));
					if (wet > 0)
						cost += len * (16 + 2.5 * Math.min(wet, 10));
					// поруч із готовим шляхом, але не ним (паралельна смуга) — трохи дорожче: краще влитися
					if (nc != goal && nc != start) {
						if (joinAt.containsKey(nc))
							cost *= 1.7;
						else
							for (int ddx = -1; ddx <= 1; ddx++)
								for (int ddz = -1; ddz <= 1; ddz++)
									if ((ddx != 0 || ddz != 0) && nx + ddx >= 0 && nz + ddz >= 0 && nx + ddx < w && nz + ddz < h
											&& joinAt.containsKey(nx + ddx + (nz + ddz) * w)) {
										cost *= 1.35;
										ddx = 2;
										break;
									}
					}
					int wx = nx + x0, wz = nz + z0;
					for (int vi = 0; vi < villages.size(); vi++) {
						if (vi == ia || vi == ib)
							continue;
						VNode v = villages.get(vi);
						double ddx = wx * G + G / 2.0 - v.x, ddz = wz * G + G / 2.0 - v.z, rad = v.mainLen + SettlementStructure.RESERVE_ROAD + 48;
						if (ddx * ddx + ddz * ddz < rad * rad) {
							cost *= 1.6;
							break;
						}
					}
					for (int[] hut : hutAt) {
						double ddx = wx * G + 4 - hut[0], ddz = wz * G + 4 - hut[1];
						if (ddx * ddx + ddz * ddz < 56 * 56)
							cost += len * 30;
					}
					relax(gs, from, closed, open, c, nc, cost, wx * G + G / 2.0, wz * G + G / 2.0, tgx, tgz);
				}
				// влитися в готовий шлях, що проходить цією клітинкою
				List<Integer> js = joinAt.get(c);
				if (js != null && water[c] == 0)
					for (int j : js)
						if (Math.abs(hgt[c] - net.y[j]) <= 4)
							relax(gs, from, closed, open, c, W + j, JOIN + Math.hypot((cx + x0) * G + G / 2.0 - net.x[j], (cz + z0) * G + G / 2.0 - net.z[j]), net.x[j], net.z[j], tgx, tgz);
				// на краю яру чи урвища — проліт до протилежного краю на тій самій висоті
				if (edge && water[c] == 0)
					for (int d = 0; d < 8; d++)
						for (int L = 2; L <= 4; L++) {
							int ex = cx + MOVES[d][0] * L, ez = cz + MOVES[d][1] * L;
							if (ex < 0 || ez < 0 || ex >= w || ez >= h)
								break;
							int ec = ex + ez * w;
							if (closed[ec])
								continue;
							learn(ec, ex, ez, x0, z0, w, info, hgt, water, start, goal);
							if (info[ec] == 2 || water[ec] > 0 || Math.abs(hgt[ec] - hgt[c]) > 3 || rgh[ec] > 11 && ec != goal)
								continue;
							int lo = Integer.MAX_VALUE;
							boolean ok = true, cliff = false, wetMid = false;
							for (int s = 1; s < L && ok; s++) {
								int mc = (cx + MOVES[d][0] * s) + (cz + MOVES[d][1] * s) * w;
								learn(mc, mc % w, mc / w, x0, z0, w, info, hgt, water, start, goal);
								if (info[mc] == 2)
									ok = false;
								lo = Math.min(lo, hgt[mc]);
								cliff |= rgh[mc] > 11;
								wetMid |= water[mc] > 0;
							}
							if (!ok || !cliff && lo >= Math.min(hgt[c], hgt[ec]) - 6)
								continue;
							double len = G * L * (d >= 4 ? Math.sqrt(2) : 1);
							if (relax(gs, from, closed, open, c, ec, len * (wetMid ? 9 : 2.6) + 24, (ex + x0) * G + G / 2.0, (ez + z0) * G + G / 2.0, tgx, tgz))
								jumps++;
						}
			}
			gridImage = draw(w, h, info, hgt, water, closed, from, found >= 0 ? found : goal, net, cellOf, start, goal);
			if (found < 0) {
				if (goal != start) {
					log("A*: ціль недосяжна — переглянуто " + expanded + " клітинок" + (expanded > 90_000 ? " (ліміт 90 000)" : ", довкола все закрито (село, вода, урвища)"));
					return null;
				}
				found = goal;
			}
			List<Integer> path = new ArrayList<>();
			for (int c = found; c >= 0; c = from[c]) {
				path.add(0, c);
				if (c == start)
					break;
			}
			log("A*: переглянуто " + expanded + " клітинок, можливих прольотів " + jumps + (found >= W ? "; фініш — готовий шлях, що веде в село B" : "")
					+ (path.get(0) >= W ? "; старт — готовий шлях, що виходить із села A" : ""));
			int[] out = new int[path.size()];
			for (int i = 0; i < out.length; i++)
				out[i] = path.get(i);
			return out;
		}

		private static boolean relax(float[] gs, int[] from, boolean[] closed, PriorityQueue<float[]> open, int c, int nc, double cost, double hx, double hz, double tgx, double tgz) {
			if (closed[nc])
				return false;
			float ng = (float) (gs[c] + cost);
			if (ng >= gs[nc])
				return false;
			gs[nc] = ng;
			from[nc] = c;
			// помірно зважена евристика: швидко, але схил дорожчий за обхід — шлях огинає гору
			open.add(new float[] {(float) (ng + 2.5 * Math.hypot(hx - tgx, hz - tgz)), nc});
			return true;
		}

		/** Картинка сітки пошуку: 3 пікселі на клітинку. */
		@Nullable
		private java.awt.image.BufferedImage draw(int w, int h, byte[] info, short[] hgt, byte[] water, boolean[] closed, int[] from, int found, @Nullable Net net, int[] cellOf, int start, int goal) {
			final int P = 3;
			if ((long) w * h * P * P > 16_000_000)
				return null;
			java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(w * P, h * P, java.awt.image.BufferedImage.TYPE_INT_RGB);
			int W = w * h, lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
			for (int c = 0; c < W; c++)
				if (info[c] == 1 && water[c] == 0) {
					lo = Math.min(lo, hgt[c]);
					hi = Math.max(hi, hgt[c]);
				}
			for (int c = 0; c < W; c++) {
				int rgb;
				if (info[c] == 0)
					rgb = 0x101010;
				else if (info[c] == 2)
					rgb = water[c] > 0 ? 0x10206a : 0x8a1c1c;
				else if (water[c] > 0)
					rgb = 0x3a6fd8;
				else if (rgh[c] > 11)
					rgb = 0xd07020;
				else {
					int v = 60 + (int) (150.0 * (hgt[c] - lo) / Math.max(1, hi - lo));
					rgb = v << 16 | v << 8 | v;
					if (rgh[c] > 6)
						rgb = (rgb & 0xfefefe) >> 1 | 0x603000;
				}
				if (closed[c])
					rgb = (rgb & 0xfefefe) >> 1 | 0x105010;
				for (int a = 0; a < P; a++)
					for (int b = 0; b < P; b++)
						img.setRGB(c % w * P + a, c / w * P + b, rgb);
			}
			for (int j = 0; net != null && j < net.n; j++)
				if (cellOf[j] >= 0) {
					int px = Math.max(0, Math.min(w * P - 1, (net.x[j] - sx0 * G) * P / G)), pz = Math.max(0, Math.min(h * P - 1, (net.z[j] - sz0 * G) * P / G));
					img.setRGB(px, pz, net.src[j] ? 0x40e0ff : net.dst[j] ? 0xff60c0 : net.join[j] ? 0xffa000 : 0x806030);
				}
			for (int c = found; c >= 0; c = from[c]) {
				if (c < W) {
					for (int a = 0; a < P; a++)
						img.setRGB(c % w * P + a, c / w * P + 1, 0xffe040);
				} else if (cellOf[c - W] >= 0)
					img.setRGB(Math.max(0, Math.min(w * P - 1, (net.x[c - W] - sx0 * G) * P / G)), Math.max(0, Math.min(h * P - 1, (net.z[c - W] - sz0 * G) * P / G)), 0xffffa0);
				if (c == start)
					break;
			}
			for (int[] m : new int[][] {{start, 0x00ff00}, {goal, 0xff00ff}})
				for (int a = 0; a < P; a++)
					for (int b = 0; b < P; b++)
						img.setRGB(m[0] % w * P + a, m[0] / w * P + b, m[1]);
			return img;
		}

		void learn(int c, int cx, int cz, int x0, int z0, int w, byte[] info, short[] hgt, byte[] water, int start, int goal) {
			if (info[c] != 0)
				return;
			int x = (cx + x0) * G + G / 2, z = (cz + z0) * G + G / 2;
			if (forest(state.getLevelSeed(), x, z, FOREST_CLEARANCE)) {
				info[c] = 2;
				return;
			}
			int[] col = column(x, z);
			int depth = col[1] - col[0];
			hgt[c] = (short) (depth > 0 ? col[1] + 1 : col[0]);
			water[c] = (byte) Math.min(100, depth);
			// урвища всередині клітинки: центри сусідів їх не бачать — дивимося на кути
			if (depth == 0) {
				int lo = col[0], hi = col[0];
				// кути клітинки спільні з сусідніми — кожен рахується раз (висота з генератора — дорога)
				int kx = (cx + x0) * G, kz = (cz + z0) * G;
				for (int[] o : new int[][] {{0, 0}, {G, 0}, {0, G}, {G, G}}) {
					int[] q = column(kx + o[0], kz + o[1]);
					if (q[1] > q[0])
						continue;
					lo = Math.min(lo, q[0]);
					hi = Math.max(hi, q[0]);
				}
				rgh[c] = (byte) Math.min(100, (hi - lo) * 8 / G);
			}
			boolean bad = depth > 14 || depth > 0 && ocean(x, z) || inBox(blocked, x, z, G / 2 + 3);
			if (!bad && c != start && c != goal && inBox(villagePlots, x, z, G / 2))
				bad = true;
			if (!bad && c != start && c != goal)
				for (VNode v : villages)
					if (v.inside(x, z)) {
						bad = true;
						break;
					}
			info[c] = (byte) (bad ? 2 : 1);
		}

		static List<double[]> chaikin(List<double[]> in) {
			if (in.size() < 3)
				return in;
			List<double[]> out = new ArrayList<>();
			out.add(in.get(0));
			for (int i = 0; i < in.size() - 1; i++) {
				double[] p = in.get(i), q = in.get(i + 1);
				out.add(new double[] {p[0] * 0.75 + q[0] * 0.25, p[1] * 0.75 + q[1] * 0.25});
				out.add(new double[] {p[0] * 0.25 + q[0] * 0.75, p[1] * 0.25 + q[1] * 0.75});
			}
			out.add(in.get(in.size() - 1));
			return out;
		}

		/** Ламана — у блоки підряд (без діагональних розривів). */
		static List<int[]> raster(List<double[]> line) {
			List<int[]> out = new ArrayList<>();
			int lx = Integer.MIN_VALUE, lz = 0;
			for (int i = 0; i < line.size() - 1; i++) {
				double[] p = line.get(i), q = line.get(i + 1);
				double dx = q[0] - p[0], dz = q[1] - p[1];
				int steps = Math.max(1, (int) Math.ceil(Math.sqrt(dx * dx + dz * dz) * 2));
				for (int s = 0; s <= steps; s++) {
					int x = (int) Math.floor(p[0] + dx * s / steps), z = (int) Math.floor(p[1] + dz * s / steps);
					if (lx != Integer.MIN_VALUE) {
						if (x == lx && z == lz)
							continue;
						if (x != lx && z != lz)
							out.add(new int[] {x, lz});
					}
					out.add(new int[] {x, z});
					lx = x;
					lz = z;
				}
			}
			return out;
		}

		/**
		 * Плавна висота: ковзне середнє по землі (але не вище землі на 2 й не нижче на 3), далі — не більше блока на три
		 * кроки (мости — як є). Де так дорога зависла б над схилом (вийшла б довга естакада), там ухил крутішає до блока на
		 * два кроки: це все одно по одному блоку за крок, тож віз, воли й коні (крок 1 блок) піднімаються.
		 */
		static void profile(double[] y, boolean[] fixed) {
			int n = y.length;
			double[] ground = y.clone(), s = new double[n], lim = new double[n];
			java.util.Arrays.fill(lim, 1 / 3.0);
			for (int pass = 0; pass < 3; pass++) {
				for (int i = 0; i < n; i++) {
					if (fixed[i]) {
						s[i] = ground[i];
						continue;
					}
					double sum = 0;
					int k = 0;
					for (int j = Math.max(0, i - 5); j <= Math.min(n - 1, i + 5); j++) {
						sum += ground[j];
						k++;
					}
					s[i] = Math.max(ground[i] - 2, Math.min(ground[i] + 2, sum / k));
				}
				for (int i = 1; i < n; i++)
					if (!fixed[i])
						s[i] = Math.max(s[i - 1] - lim[i], Math.min(s[i - 1] + lim[i], s[i]));
				for (int i = n - 2; i >= 0; i--)
					if (!fixed[i])
						s[i] = Math.max(s[i + 1] - lim[i + 1], Math.min(s[i + 1] + lim[i + 1], s[i]));
				boolean hang = false;
				for (int i = 0; i < n; i++)
					if (!fixed[i] && (s[i] - ground[i] > 3 || ground[i] - s[i] > 2) && lim[i] < 0.5) {
						hang = true;
						for (int j = Math.max(0, i - 10); j <= Math.min(n - 1, i + 10); j++)
							lim[j] = 0.5;
					}
				if (!hang)
					break;
			}
			System.arraycopy(s, 0, y, 0, n);
		}
	}

	/** Споруди при дорогах (корчми з подвір'ям, поштові станції, ярмарки, святині): {x0, z0, x1, z1}. Шлях їх обходить і не малює крізь них. */
	static List<int[]> roadside(SettlementData data) {
		List<int[]> out = new ArrayList<>();
		WaysideSites.routeReservations(data, out);
		for (Settlement s : data.inns())
			for (SettlementData.Building b : s.buildings) {
				BoundingBox bb = b.box();
				out.add(new int[] {bb.minX(), bb.minZ(), bb.maxX(), bb.maxZ()});
			}
		for (Settlement s : data.all()) {
			int[] box = s.extra.getIntArray("RuralShoreBounds");
			if (box.length == 4 && (s.extra.contains("PondShape") || s.extra.contains("RuralPondJob")))
				out.add(box);
		}
		for (String k : new String[] {PostStations.KEY, Fairs.KEY})
			for (Tag t : data.global.getList(k, Tag.TAG_COMPOUND)) {
				int[] box = ((CompoundTag) t).getIntArray("Box");
				if (box.length == 6)
					out.add(new int[] {box[0], box[2], box[3], box[5]});
			}
		return out;
	}

	static boolean intersectsRoute(SettlementData data, net.minecraft.world.phys.AABB area) {
		for (Tag entry : roads(data)) {
			var road = decode((CompoundTag) entry);
			if (road == null)
				continue;
			for (int[] p : road)
				if (p[0] >= area.minX - 5 && p[0] <= area.maxX + 5 && p[1] >= area.minZ - 5 && p[1] <= area.maxZ + 5)
					return true;
		}
		return false;
	}

	static boolean inBox(List<int[]> boxes, int x, int z, int pad) {
		for (int[] b : boxes)
			if (x >= b[0] - pad && x <= b[2] + pad && z >= b[1] - pad && z <= b[3] + pad)
				return true;
		return false;
	}

	/** Для /olenchik shliakhy serpantyn: найближчий гірський серпантин (точки з позначкою 4). */
	static String debugSerpentine(SettlementData data, BlockPos at) {
		int[] best = null;
		double bd = Double.MAX_VALUE;
		int total = 0;
		for (Tag t : roads(data)) {
			List<int[]> pts = decode((CompoundTag) t);
			boolean in = false;
			for (int[] p : pts) {
				if (p[3] != 4) {
					in = false;
					continue;
				}
				if (!in)
					total++;
				in = true;
				double d = Math.pow(p[0] - at.getX(), 2) + Math.pow(p[1] - at.getZ(), 2);
				if (d < bd) {
					bd = d;
					best = p;
				}
			}
		}
		if (best == null)
			return "§7Серпантинів ще нема: вони прокладаються лише для нових шляхів, що йдуть крутим схилом (старі шляхи не перебудовуються).";
		return "§6Серпантинів: " + total + ". Найближчий: §e" + best[0] + " " + (best[2] + 1) + " " + best[1] + " §7(" + (int) Math.sqrt(bd) + " блоків). /tp @s " + best[0] + " " + (best[2] + 2) + " " + best[1];
	}

	/**
	 * Для /olenchik shliakhy karta [r]: карта живого світу довкола гравця (кольори мапи, тінь від висоти) і поверх —
	 * шляхи (колір — тип полотна, підпис — номер шляху), подвір'я, споруди при дорогах, кінці вулиць. Поруч — текст:
	 * які шляхи тут і де їхні журнали. Усе — у теку olenchik_debug.
	 */
	static String debugMap(ServerLevel l, BlockPos at, int r) {
		SettlementData data = SettlementData.get(l);
		int P = r > 256 ? 1 : 2, size = 2 * r + 1, x0 = at.getX() - r, z0 = at.getZ() - r;
		java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(size * P, size * P, java.awt.image.BufferedImage.TYPE_INT_RGB);
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		int[] prev = new int[size];
		for (int dz = 0; dz < size; dz++)
			for (int dx = 0; dx < size; dx++) {
				int x = x0 + dx, z = z0 + dz, rgb = 0x202020;
				if (l.hasChunk(x >> 4, z >> 4)) {
					int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
					BlockState s = l.getBlockState(m.set(x, y, z));
					int c = s.getMapColor(l, m).col;
					if (c == 0)
						c = 0x7f7f7f;
					double k = dz == 0 ? 1 : y > prev[dx] ? 1.15 : y < prev[dx] ? 0.78 : 1;
					rgb = Math.min(255, (int) ((c >> 16 & 255) * k)) << 16 | Math.min(255, (int) ((c >> 8 & 255) * k)) << 8 | Math.min(255, (int) ((c & 255) * k));
					prev[dx] = y;
				}
				for (int a = 0; a < P; a++)
					for (int b = 0; b < P; b++)
						img.setRGB(dx * P + a, dz * P + b, rgb);
			}
		java.awt.Graphics2D g = img.createGraphics();
		java.util.function.BiConsumer<int[], Integer> box = (b, c) -> {
			g.setColor(new java.awt.Color(c));
			g.drawRect((b[0] - x0) * P, (b[1] - z0) * P, (b[2] - b[0] + 1) * P, (b[3] - b[1] + 1) * P);
		};
		for (Settlement s : data.all())
			for (SettlementData.Building b : s.buildings) {
				BoundingBox bb = b.box();
				box.accept(new int[] {bb.minX(), bb.minZ(), bb.maxX(), bb.maxZ()}, 0xff3030);
			}
		for (int[] b : roadside(data))
			box.accept(b, 0xff40ff);
		for (Tag t : nodes(data)) {
			VNode v = VNode.of((CompoundTag) t);
			for (int[] p : v.ports())
				box.accept(new int[] {p[0] - 1, p[1] - 1, p[0] + 1, p[1] + 1}, 0x40ffff);
		}
		StringBuilder sb = new StringBuilder("Карта " + x0 + " " + z0 + " — " + (x0 + size - 1) + " " + (z0 + size - 1) + " (" + P + " пікс. на блок)\n");
		sb.append("Колір полотна: жовтий — земляний шлях, зелений — відгалуження, синій — міст, рожевий — естакада, сірий — серпантин.\n");
		sb.append("Червоні рамки — подвір'я, фіолетові — споруди при дорогах, блакитні квадратики — кінці вулиць.\n\n");
		ListTag rs = roads(data);
		g.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, 11));
		for (int ri = 0; ri < rs.size(); ri++) {
			CompoundTag road = rs.getCompound(ri);
			List<int[]> pts = decode(road);
			if (pts == null)
				continue;
			boolean spur = road.getBoolean("Spur"), here = false;
			int lx = 0, lz = 0;
			for (int[] p : pts) {
				int dx = p[0] - x0, dz = p[1] - z0;
				if (dx < 0 || dz < 0 || dx >= size || dz >= size)
					continue;
				int c = p[3] == 1 ? 0x3080ff : p[3] == 2 ? 0xff40d0 : p[3] == 4 ? 0xd0d0d0 : spur ? 0x50ff50 : 0xffd040;
				for (int a = 0; a < P; a++)
					for (int b = 0; b < P; b++)
						img.setRGB(dx * P + a, dz * P + b, c);
				if (!here) {
					lx = dx;
					lz = dz;
				}
				here = true;
			}
			if (!here)
				continue;
			int[] mid = pts.get(pts.size() / 2);
			if (mid[0] >= x0 && mid[1] >= z0 && mid[0] < x0 + size && mid[1] < z0 + size) {
				lx = mid[0] - x0;
				lz = mid[1] - z0;
			}
			String label = "№" + ri;
			g.setColor(java.awt.Color.BLACK);
			g.drawString(label, lx * P + 4, lz * P - 3);
			g.setColor(java.awt.Color.WHITE);
			g.drawString(label, lx * P + 3, lz * P - 4);
			sb.append("№").append(ri).append(spur ? " (відгалуження)" : "").append(": села #").append(road.getInt("A")).append(" → #").append(road.getInt("B")).append(", ").append(pts.size())
					.append(" точок, домальовано чанків ").append(road.getLongArray("Done").length).append("; журнал roads/road_").append(ri).append(".txt, сітка road_").append(ri)
					.append(".png, пропуски полотна road_").append(ri).append("_paint.txt\n");
		}
		g.setColor(java.awt.Color.RED);
		g.fillOval(r * P - 4, r * P - 4, 9, 9);
		g.dispose();
		String name = "karta_" + at.getX() + "_" + at.getZ();
		java.nio.file.Path p = RoadDiag.png(name + ".png", img);
		RoadDiag.write(name + ".txt", sb.toString(), false);
		return "§eКарту збережено: §f" + p.toAbsolutePath() + " §7(і .txt поруч; журнали шляхів — у теці roads)";
	}

	/** Для /olenchik shliakhy: скільки шляхів у плані, прокладено, без маршруту; чи рахується зараз. */
	static String debugStatus(SettlementData data) {
		int plan = 0, ok = 0, none = 0, painted = 0;
		for (Tag t : roads(data)) {
			CompoundTag r = (CompoundTag) t;
			if (r.getBoolean("Legacy"))
				continue;
			switch (r.getInt("St")) {
				case ST_OK -> {
					ok++;
					if (r.getLongArray("Done").length > 0)
						painted++;
				}
				case ST_NONE -> none++;
				default -> plan++;
			}
		}
		int active = 0;
		for (Tag tag : nodes(data))
			if (!((CompoundTag) tag).getBoolean("Legacy"))
				active++;
		return "§eСелищ відомо: " + active + ", шляхів: прокладено " + ok + " (з них домальовуються " + painted + "), у черзі " + plan + ", неможливих " + none
				+ (job != null ? " — зараз рахується шлях №" + jobRoad + " (" + (System.currentTimeMillis() - jobStart) / 1000 + " с, клітинок " + jobExpanded + ")." : ".");
	}

	/** Узяти в роботу наступний неспланований маршрут; забрати готовий. */
	private static void route(ServerLevel l, SettlementData data) {
		ListTag rs = roads(data);
		if (job != null && jobData != data) {
			job.cancel(true);
			job = null;
		}
		if (job != null) {
			if (!job.isDone())
				return;
			int[] res;
			try {
				res = job.get();
			} catch (Exception e) {
				net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.warn("[olenchik roads] router failed", e);
				res = new int[0];
			}
			net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.info("[olenchik roads] road {} routed in {} s, cells {}, points {}", jobRoad, (System.currentTimeMillis() - jobStart) / 1000,
					jobExpanded, res == null ? 0 : res.length / 4);
			if (jobData == data && jobRoad >= 0 && jobRoad < rs.size()) {
				CompoundTag r = rs.getCompound(jobRoad);
				if (res == null) {
					r.putLong("Retry", l.getGameTime() + 40);
				} else if (res.length >= 8) {
					r.putInt("St", ST_OK);
					r.put("P", new IntArrayTag(res));
				} else {
					r.putInt("St", ST_NONE);
				}
				data.changed();
			}
			job = null;
			jobData = null;
			jobRoad = -1;
		}
		ListTag ns = nodes(data);
		List<VNode> vs = new ArrayList<>();
		for (int i = 0; i < ns.size(); i++)
			vs.add(VNode.of(ns.getCompound(i)));
		// спершу — шляхи від відомих селищ, ближчі до гравців
		int best = -1;
		double bd = Double.MAX_VALUE;
		for (int ri = 0; ri < rs.size(); ri++) {
			CompoundTag r = rs.getCompound(ri);
			if (r.getInt("St") != ST_PLAN || r.getLong("Retry") > l.getGameTime() || r.getBoolean("Legacy"))
				continue;
			int a = r.getInt("A"), b = r.getInt("B");
			if (a >= vs.size() || b >= vs.size())
				continue;
			if (!r.getBoolean("Spur")) {
				if (linked(rs, ns, ri, a, b, false)) {
					r.putInt("St", ST_NONE);
					r.putBoolean("Merged", true);
					data.changed();
					RoadDiag.write("roads/road_" + ri + ".txt", "Шлях №" + ri + ": село #" + a + " → село #" + b
							+ " — не прокладаю: їх уже з'єднують готові шляхи через інші села (не довші за 1.35 прямої). Два шляхи поруч — гірше, ніж один.\n", false);
					continue;
				}
				// ще не прокладений коротший шлях може з'єднати ці села — спершу він
				if (linked(rs, ns, ri, a, b, true))
					continue;
				if (viaThird(ns, a, b) && !lonely(rs, a) && !lonely(rs, b)) {
					r.putInt("St", ST_NONE);
					r.putBoolean("Merged", true);
					data.changed();
					RoadDiag.write("roads/road_" + ri + ".txt", "Шлях №" + ri + ": село #" + a + " → село #" + b
							+ " — не прокладаю: є село ближче до обох, шлях піде через нього (інакше два шляхи бігли б поруч).\n", false);
					continue;
				}
			}
			double d = Double.MAX_VALUE;
			for (ServerPlayer p : l.players()) {
				double mx = (vs.get(a).x + vs.get(b).x) / 2.0 - p.getX(), mz = (vs.get(a).z + vs.get(b).z) / 2.0 - p.getZ();
				d = Math.min(d, mx * mx + mz * mz);
			}
			if (ns.getCompound(a).getInt("S") == 0 && ns.getCompound(b).getInt("S") == 0)
				d *= 4;
			// короткі шляхи — першими (довгий у горах рахується довше)
			d += dist2(ns, a, b);
			if (d < bd) {
				bd = d;
				best = ri;
			}
		}
		if (best < 0)
			return;
		CompoundTag r = rs.getCompound(best);
		jobData = data;
		jobRoad = best;
		jobStart = System.currentTimeMillis();
		jobExpanded = 0;
		List<int[]> shared = new ArrayList<>(), net = new ArrayList<>(), meta = new ArrayList<>();
		for (int oi = 0; oi < rs.size(); oi++) {
			CompoundTag old = rs.getCompound(oi);
			if (old == r || old.getInt("St") != ST_OK || old.getBoolean("Legacy"))
				continue;
			int[] p = old.getIntArray("P").clone();
			shared.add(p);
			if (!old.getBoolean("Spur")) {
				net.add(p);
				meta.add(new int[] {old.getInt("A"), old.getInt("B"), oi});
			}
		}
		Router router = new Router(l, vs, r.getInt("A"), r.getInt("B"), List.copyOf(shared), roadside(data), best, net, meta);
		if (r.getBoolean("Spur")) {
			router.spurPort = r.getInt("K");
			router.spurX = r.getInt("TX");
			router.spurZ = r.getInt("TZ");
			router.spurY = r.getInt("TY");
		}
		job = EXEC.submit(router);
	}

	// ------------------------------------------------------------------ точки шляху

	@Nullable
	private static List<int[]> decode(CompoundTag road) {
		if (road.getInt("St") != ST_OK)
			return null;
		int[] raw = road.getIntArray("P");
		return DECODED.computeIfAbsent(raw, k -> {
			List<int[]> out = new ArrayList<>(k.length / 4);
			for (int i = 0; i + 3 < k.length; i += 4)
				out.add(new int[] {k[i], k[i + 1], k[i + 2], k[i + 3]});
			return out;
		});
	}

	/** Точки шляху {x, z, y, міст} для воза. */
	@Nullable
	static ListTag roadsTag(SettlementData data) {
		return roads(data);
	}

	static List<int[]> points(SettlementData data, CompoundTag road) {
		return decode(road);
	}

	record Connection(int index, Settlement from, Settlement to, List<int[]> points) {}

	/** Тільки готові маршрути між справжніми зареєстрованими селами. */
	static List<Connection> connections(SettlementData data) {
		List<Connection> result=new ArrayList<>();
		ListTag ns=nodes(data), rs=roads(data);
		for(int i=0;i<rs.size();i++) {
			CompoundTag r=rs.getCompound(i);
			int a=r.getInt("A"),b=r.getInt("B");
			if(a<0||b<0||a>=ns.size()||b>=ns.size()||a==b||r.getBoolean("Spur"))continue;
			Settlement from=settlementOf(data,ns,a),to=settlementOf(data,ns,b);
			List<int[]> points=decode(r);
			if(from!=null&&to!=null&&!from.inn()&&!to.inn()&&points!=null&&points.size()>48)
				result.add(new Connection(i,from,to,points));
		}
		return result;
	}

	@Nullable
	static CompoundTag road(SettlementData data, int index) {
		ListTag l = roads(data);
		return index >= 0 && index < l.size() ? l.getCompound(index) : null;
	}

	/** Прямий шлях між двома селищами: {індекс шляху, найближча до near точка, напрям до b}; null — нема. */
	@Nullable
	static int[] roadBetween(SettlementData data, Settlement a, Settlement b, BlockPos near) {
		ListTag ns = nodes(data), rs = roads(data);
		for (int ri = 0; ri < rs.size(); ri++) {
			CompoundTag road = rs.getCompound(ri);
			int ia = road.getInt("A"), ib = road.getInt("B");
			if (ia >= ns.size() || ib >= ns.size())
				continue;
			Settlement sa = settlementOf(data, ns, ia), sb = settlementOf(data, ns, ib);
			if (!(sa == a && sb == b || sa == b && sb == a))
				continue;
			List<int[]> pts = decode(road);
			if (pts == null || pts.size() < 4)
				continue;
			int best = 0;
			double bd = Double.MAX_VALUE;
			for (int i = 0; i < pts.size(); i++) {
				double dx = pts.get(i)[0] - near.getX(), dz = pts.get(i)[1] - near.getZ();
				if (dx * dx + dz * dz < bd) {
					bd = dx * dx + dz * dz;
					best = i;
				}
			}
			int[] p0 = pts.get(0), pn = pts.get(pts.size() - 1);
			double d0 = Math.pow(p0[0] - a.center.getX(), 2) + Math.pow(p0[1] - a.center.getZ(), 2);
			double dn = Math.pow(pn[0] - a.center.getX(), 2) + Math.pow(pn[1] - a.center.getZ(), 2);
			return new int[] {ri, best, d0 < dn ? 1 : -1};
		}
		return null;
	}

	@Nullable
	private static Settlement settlementOf(SettlementData data, ListTag ns, int node) {
		int s = ns.getCompound(node).getInt("S");
		return s == 0 ? null : data.byId(s - 1);
	}

	/** Які точки шляху зачіпають кожен чанк (полотно з мостом і поруччям — до 3 блоків від осі). */
	private static Map<Long, List<Integer>> index(CompoundTag road, List<int[]> pts) {
		return INDEX.computeIfAbsent(road.getIntArray("P"), k -> {
			Map<Long, List<Integer>> m = new HashMap<>();
			for (int i = 0; i < pts.size(); i++) {
				int[] p = pts.get(i);
				Set<Long> cs = new HashSet<>();
				for (int dx = -15; dx <= 15; dx += 15)
					for (int dz = -15; dz <= 15; dz += 15)
						cs.add(ChunkPos.asLong((p[0] + dx) >> 4, (p[1] + dz) >> 4));
				for (long c : cs)
					m.computeIfAbsent(c, q -> new ArrayList<>()).add(i);
			}
			return m;
		});
	}

	// ------------------------------------------------------------------ тік

	/** Чанки, які треба переслати гравцям після перерахунку світла: чанк → коли. */
	private static final Map<Long, Long> RESEND = new HashMap<>();

	/** Перерахувати світло в чанку (й сусідах) і за пів секунди переслати його гравцям — щоб нова дорога не була чорна. */
	static void relight(ServerLevel l, ChunkPos cp) {
		var le = l.getChunkSource().getLightEngine();
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				if (l.hasChunk(cp.x + dx, cp.z + dz))
					le.propagateLightSources(new ChunkPos(cp.x + dx, cp.z + dz));
		RESEND.put(cp.toLong(), l.getGameTime() + 10);
	}

	private static void resend(ServerLevel l) {
		if (RESEND.isEmpty())
			return;
		long now = l.getGameTime();
		var it = RESEND.entrySet().iterator();
		while (it.hasNext()) {
			var e = it.next();
			if (e.getValue() > now)
				continue;
			it.remove();
			ChunkPos cp = new ChunkPos(e.getKey());
			net.minecraft.world.level.chunk.LevelChunk ch = l.getChunkSource().getChunkNow(cp.x, cp.z);
			if (ch == null)
				continue;
			var pkt = new net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket(ch, l.getLightEngine(), null, null);
			for (ServerPlayer sp : l.getChunkSource().chunkMap.getPlayers(cp, false))
				sp.connection.send(pkt);
		}
	}

	static void tick(ServerLevel l) {
		long now = l.getGameTime();
		resend(l);
		if (now % 5 != 0)
			return;
		SettlementData data = SettlementData.get(l);
		if (now % 20 == 0)
			Mill.tick(l, data);
		if (data.all().isEmpty())
			return;
		upgrade(data);
		rerouteThroughForests(l, data);
		if (now % 20 == 0)
			bindSettlements(l, data);
		predictOne(l, data);
		plan(data);
		route(l, data);
		int budget = 8;
		long paintUntil = System.nanoTime() + 8_000_000L;
		ListTag rs = roads(data);
		for (int ri = 0; ri < rs.size() && budget > 0; ri++) {
			CompoundTag road = rs.getCompound(ri);
			List<int[]> pts = decode(road);
			if (pts == null)
				continue;
			if (anchor(l, road, pts))
				pts = decode(road);
			boolean spur = road.getBoolean("Spur");
			if(!spur&&now%200==0)Waysides.consider(l,data,road,pts,ri);
			if(!spur&&now%200==50)RoadSigns.consider(l,data,ri,pts);
			if(!spur&&now%200==100)PostStations.consider(l,data,road,pts,ri);
			if(!spur&&now%200==150)Fairs.consider(l,data,road,pts,ri);
			if(!spur&&now%40==20)Fairs.tick(l,data,ri,pts);
			Map<Long, List<Integer>> idx = index(road, pts);
			// маршрут відомий — чи не стане при ньому корчма (ставиться, коли завантажено середину шляху)
			if (!spur && !road.getBoolean("InnDone") && now % 200 == 0)
				Inns.consider(l, data, road, pts);
			// готовий шлях — далі не розбирати (раніше щоразу складалася множина з усіх його чанків)
			long[] doneArr = road.getLongArray("Done");
			if (doneArr.length >= idx.size() || System.nanoTime() >= paintUntil)
				continue;
			Set<Long> done = new HashSet<>();
			for (long c : doneArr)
				done.add(c);
			boolean changed = false;
			for (Map.Entry<Long, List<Integer>> e : idx.entrySet()) {
				if (budget <= 0 || System.nanoTime() >= paintUntil)
					break;
				long c = e.getKey();
				if (done.contains(c))
					continue;
				ChunkPos cp = new ChunkPos(c);
				if (!Trees.ready(l, cp))
					continue;
				boolean early = false;
				for (int pi : e.getValue())
					if (!road.getBoolean("Anc0") && pi < 90 || !road.getBoolean("Anc1") && pi > pts.size() - 91) {
						early = true;
						break;
					}
				if (early)
					continue;
				RoadDiag.begin(ri, cp);
				paintChunk(l, data, pts, e.getValue(), cp);
				RoadDiag.end();
				Trees.invalidate(l, cp);
				relight(l, cp);
				done.add(c);
				budget--;
				changed = true;
			}
			if (changed) {
				road.put("Done", new LongArrayTag(done.stream().mapToLong(Long::longValue).toArray()));
				data.changed();
			}
		}
		tidySettlements(l, data, 2);
		if (now % 100 == 35)
			ends(l, data);
		if (now % 20 == 0)
			Inns.tick(l, data);
		if (now % 300 == 0)
			for (ServerPlayer sp : l.players())
				caravan(l, data, sp);
	}

	// ------------------------------------------------------------------ кінці вулиць

	/**
	 * Коли довкола села всі шляхи пораховано: з кожного кінця вулиці, звідки не виходить жоден шлях, — відгалуження до
	 * найближчого шляху між іншими селами (до ~96 блоків, у той бік, куди дивиться вулиця). Якщо такого нема (село на горі
	 * чи над водою, довкола пусто) — з обрубка вулиці за останньою хатою знімається місток і естакада, щоб не висіли в нікуди.
	 */
	private static void ends(ServerLevel l, SettlementData data) {
		ListTag ns = nodes(data), rs = roads(data);
		if (data.global.getInt(PLANNED) != ns.size())
			return;
		boolean changed = false;
		for (int i = 0; i < ns.size(); i++) {
			CompoundTag n = ns.getCompound(i);
			if (n.getBoolean("Legacy") || n.getInt("S") == 0)
				continue;
			Settlement s = data.byId(n.getInt("S") - 1);
			if (s == null)
				continue;
			VNode v = VNode.of(n);
			int[][] ports = v.ports();
			if (!n.getBoolean("Ends")) {
				boolean busy = false;
				for (Tag t : rs) {
					CompoundTag r = (CompoundTag) t;
					if (r.getInt("St") != ST_PLAN || r.getBoolean("Legacy"))
						continue;
					int a = r.getInt("A"), b = r.getInt("B");
					if (a == i || b == i || a < ns.size() && dist2(ns, i, a) < 400 * 400 || b < ns.size() && dist2(ns, i, b) < 400 * 400) {
						busy = true;
						break;
					}
				}
				if (busy)
					continue;
				boolean[] used = new boolean[4];
				for (Tag t : rs) {
					CompoundTag r = (CompoundTag) t;
					if (r.getBoolean("Spur") && r.getInt("A") == i) {
						used[r.getInt("K") & 3] = true;
						continue;
					}
					List<int[]> pts = decode(r);
					if (pts == null || pts.size() < 2 || r.getInt("A") != i && r.getInt("B") != i)
						continue;
					for (int[] e : new int[][] {pts.get(0), pts.get(pts.size() - 1)}) {
						int bk = -1;
						double bd = 48 * 48;
						for (int k = 0; k < 4; k++) {
							double d = Math.pow(e[0] - ports[k][0], 2) + Math.pow(e[1] - ports[k][1], 2);
							if (d < bd) {
								bd = d;
								bk = k;
							}
						}
						if (bk >= 0)
							used[bk] = true;
					}
				}
				List<VNode> vs = new ArrayList<>();
				for (Tag t : ns)
					vs.add(VNode.of((CompoundTag) t));
				int trim = 0;
				// точки шляхів, що вже виходять із цього села: відгалуження не чіпляється біля них (петля з власного ж шляху)
				List<int[]> mine = new ArrayList<>();
				for (Tag t : rs) {
					CompoundTag r = (CompoundTag) t;
					if (r.getInt("A") != i && r.getInt("B") != i)
						continue;
					List<int[]> pts = decode(r);
					if (pts != null)
						for (int j = 0; j < pts.size(); j += 4)
							mine.add(pts.get(j));
				}
				// село, до якого вже веде шлях, відгалужень не дістає (від них — петлі й зайві паралельні дороги біля сіл);
				// село без жодного шляху — одне відгалуження, з найкращого кінця вулиці
				int linked = 0, spurK = -1;
				int[] spurAt = null;
				double spurScore = Double.MAX_VALUE;
				for (Tag t : rs) {
					CompoundTag r = (CompoundTag) t;
					if (!r.getBoolean("Spur") && r.getInt("St") == ST_OK && !r.getBoolean("Legacy") && (r.getInt("A") == i || r.getInt("B") == i))
						linked++;
				}
				for (int k = 0; k < 4; k++) {
					if (used[k])
						continue;
					trim |= 1 << k;
					if (linked > 0)
						continue;
					int[] p = ports[k], best = null;
					double bs = Double.MAX_VALUE;
					for (Tag t : rs) {
						CompoundTag r = (CompoundTag) t;
						if (r.getInt("A") == i || r.getInt("B") == i || r.getBoolean("Legacy"))
							continue;
						List<int[]> pts = decode(r);
						if (pts == null)
							continue;
						for (int j = 0; j < pts.size(); j += 2) {
							int[] q = pts.get(j);
							if (q[3] != 0)
								continue;
							double dx = q[0] - p[0], dz = q[1] - p[1], d = Math.sqrt(dx * dx + dz * dz);
							if (d < 12 || d > 96)
								continue;
							double dot = (dx * p[2] + dz * p[3]) / d;
							if (dot < 0.35)
								continue;
							double score = d * (1.7 - dot);
							if (score >= bs)
								continue;
							boolean inside = false;
							for (VNode o : vs)
								if (o.inside(q[0], q[1])) {
									inside = true;
									break;
								}
							for (int[] o : mine)
								if (!inside && Math.abs(o[0] - q[0]) + Math.abs(o[1] - q[1]) < 24)
									inside = true;
							if (!inside) {
								bs = score;
								best = q;
							}
						}
					}
					if (best != null && bs < spurScore) {
						spurScore = bs;
						spurK = k;
						spurAt = best;
					}
				}
				if (spurAt != null) {
					CompoundTag r = new CompoundTag();
					r.putInt("A", i);
					r.putInt("B", i);
					r.putBoolean("Spur", true);
					r.putInt("K", spurK);
					r.putInt("TX", spurAt[0]);
					r.putInt("TZ", spurAt[1]);
					r.putInt("TY", spurAt[2]);
					r.putInt("St", ST_PLAN);
					r.put("Done", new LongArrayTag(new long[0]));
					rs.add(r);
					trim &= ~(1 << spurK);
				}
				n.putBoolean("Ends", true);
				n.putInt("Trim", trim);
				changed = true;
			}
			int trim = n.getInt("Trim");
			for (int k = 0; k < 4; k++)
				if ((trim & 1 << k) != 0 && trimStub(l, s, v, ports[k])) {
					trim &= ~(1 << k);
					n.putInt("Trim", trim);
					changed = true;
				}
		}
		if (changed) {
			data.global.put(ROADS, rs);
			data.changed();
		}
	}

	/**
	 * Обрубок вулиці за останньою хатою, від якого не йде шлях: зняти дощаний місток над водою, естакаду на палях і
	 * поруччя. Земляна стежка лишається (до неї ще можуть стати нові хати). false — чанки ще не завантажені.
	 */
	private static boolean trimStub(ServerLevel l, Settlement s, VNode v, int[] port) {
		int dx = port[2], dz = port[3];
		int end = Math.abs(dx != 0 ? port[0] - v.x() : port[1] - v.z());
		int last = SettlementStructure.SQUARE_R + 2;
		for (SettlementData.Building b : s.buildings) {
			BoundingBox bb = b.box();
			int a0 = dx != 0 ? (bb.minX() - v.x()) * dx : (bb.minZ() - v.z()) * dz, a1 = dx != 0 ? (bb.maxX() - v.x()) * dx : (bb.maxZ() - v.z()) * dz;
			int l0 = dx != 0 ? bb.minZ() - v.z() : bb.minX() - v.x(), l1 = dx != 0 ? bb.maxZ() - v.z() : bb.maxX() - v.x();
			if (l1 < -16 || l0 > 16 || Math.max(a0, a1) <= 0)
				continue;
			last = Math.max(last, Math.max(a0, a1));
		}
		int from = last + 3;
		if (from >= end)
			return true;
		for (int t = from; t <= end + 1; t += 8)
			if (!l.hasChunkAt(new BlockPos(v.x() + dx * t, 0, v.z() + dz * t)) || !l.hasChunkAt(new BlockPos(v.x() + dx * t + dz * 4, 0, v.z() + dz * t + dx * 4))
					|| !l.hasChunkAt(new BlockPos(v.x() + dx * t - dz * 4, 0, v.z() + dz * t - dx * 4)))
				return false;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		Set<Long> touched = new HashSet<>();
		for (int t = from; t <= end + 1; t++)
			for (int lat = -3; lat <= 3; lat++) {
				int x = v.x() + dx * t + (dx == 0 ? lat : 0), z = v.z() + dz * t + (dz == 0 ? lat : 0);
				int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
				if (Inns.protects(SettlementData.get(l), m.set(x, top, z)))
					continue;
				boolean deck = false;
				for (int y = top; y > top - 48 && y > l.getMinBuildHeight(); y--) {
					BlockState st = l.getBlockState(m.set(x, y, z));
					if (st.isAir())
						continue;
					if (st.getBlock() instanceof net.minecraft.world.level.block.FenceBlock) {
						l.setBlock(m, AIR, 2);
						continue;
					}
					if (st.is(BlockTags.PLANKS)) {
						BlockState below = l.getBlockState(m.set(x, y - 1, z));
						if (below.isAir() || !below.getFluidState().isEmpty() || below.is(BlockTags.LOGS)) {
							l.setBlock(m.set(x, y, z), AIR, 2);
							deck = true;
							continue;
						}
						break;
					}
					if (deck && st.is(Blocks.SPRUCE_LOG)) {
						l.setBlock(m, AIR, 2);
						continue;
					}
					if (!st.getFluidState().isEmpty() && st.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)
						break;
					break;
				}
				if (deck)
					touched.add(ChunkPos.asLong(x >> 4, z >> 4));
			}
		for (long c : touched)
			relight(l, new ChunkPos(c));
		return true;
	}

	/**
	 * Кінці шляху — до справжньої висоти вулиці. Маршрут рахується з природних висот, а село свою вулицю підсипає чи
	 * врізає; коли кінець шляху завантажено, шлях від вулиці плавно (блок на три кроки) сходить до своєї висоти, а там, де
	 * він високо над землею, стає дерев'яною естакадою на палях (а не насипом). Перемальовуються лише змінені чанки.
	 */
	private static boolean anchor(ServerLevel l, CompoundTag road, List<int[]> pts) {
		int n = pts.size();
		if (n < 12 || road.getBoolean("Anc0") && road.getBoolean("Anc1"))
			return false; // обидва кінці вже прив'язані — не копіювати щоразу весь шлях
		boolean changed = false;
		int[] raw = road.getIntArray("P").clone();
		Set<Long> redo = new HashSet<>();
		for (int end = 0; end < 2; end++) {
			String key = "Anc" + end;
			if (road.getBoolean(key))
				continue;
			int k = end == 0 ? 0 : n - 1, step = end == 0 ? 1 : -1;
			int[] p = pts.get(k), q = pts.get(k + step * 6);
			double dx = p[0] - q[0], dz = p[1] - q[1], len = Math.max(1, Math.hypot(dx, dz));
			int sx = p[0] + (int) Math.round(dx / len * 2), sz = p[1] + (int) Math.round(dz / len * 2);
			if (!l.hasChunkAt(new BlockPos(sx, 0, sz)) || !l.hasChunkAt(new BlockPos(p[0], 0, p[1])))
				continue;
			road.putBoolean(key, true);
			int sy = Trees.ground(l, sx, sz);
			if (!l.getFluidState(new BlockPos(sx, sy + 1, sz)).isEmpty() || Math.abs(sy - p[2]) <= 1)
				continue;
			double prev = sy;
			for (int i = k, c = 0; i >= 0 && i < n && c < 240; i += step, c++) {
				int[] o = pts.get(i);
				double want = o[2];
				double now = i == k ? sy : Math.max(prev - 0.5, Math.min(prev + 0.5, want));
				if (o[3] == 1)
					now = Math.max(now, want); // настил мосту — не нижче води
				if (i != k && Math.abs(now - want) < 0.5)
					break;
				int ny = (int) Math.round(now);
				int g = l.hasChunkAt(new BlockPos(o[0], 0, o[1])) ? Trees.ground(l, o[0], o[1]) : o[2];
				int flag = o[3] == 1 ? 1 : o[3] == 4 ? 4 : ny - g > 6 ? 2 : 0;
				raw[i * 4 + 2] = ny;
				raw[i * 4 + 3] = flag;
				for (int ddx = -3; ddx <= 3; ddx += 3)
					for (int ddz = -3; ddz <= 3; ddz += 3)
						redo.add(ChunkPos.asLong((o[0] + ddx) >> 4, (o[1] + ddz) >> 4));
				prev = now;
				changed = true;
			}
		}
		if (!changed)
			return false;
		road.put("P", new IntArrayTag(raw));
		if (!redo.isEmpty()) {
			List<Long> keep = new ArrayList<>();
			for (long c : road.getLongArray("Done"))
				if (!redo.contains(c))
					keep.add(c);
			road.put("Done", new LongArrayTag(keep.stream().mapToLong(Long::longValue).toArray()));
		}
		return true;
	}

	/** Чанки шляхів (з запасом ±15 блоків) — перебудовується не частіше, ніж раз на 10 секунд. */
	private static final Set<Long> BUILT = new HashSet<>();
	private static long builtAt = Long.MIN_VALUE;

	/** Чи мод тут щось будував: село, місто, корчма — чи шлях. Лише такі чанки варто прибирати від обрубків дерев. */
	static boolean built(ServerLevel l, ChunkPos cp) {
		SettlementData data = SettlementData.get(l);
		if (data.near(cp.getMiddleBlockPosition(64), 48) != null)
			return true;
		long now = l.getGameTime();
		if (now - builtAt > 200) {
			builtAt = now;
			BUILT.clear();
			for (Tag t : roads(data)) {
				CompoundTag r = (CompoundTag) t;
				List<int[]> pts = decode(r);
				if (pts != null)
					BUILT.addAll(index(r, pts).keySet());
			}
		}
		return BUILT.contains(cp.toLong());
	}

	/** TIDY як множина — кешується за самим масивом (новий масив з'являється лише після запису). */
	private static long[] tidyArr;
	private static Set<Long> tidySet;

	/** Довкола селищ — прибрати обрубки дерев, що лишилися після будівництва (по чанку, коли довкола все завантажено). */
	private static void tidySettlements(ServerLevel l, SettlementData data, int budget) {
		long[] arr = data.global.getLongArray(TIDY);
		if (arr != tidyArr) {
			tidyArr = arr;
			tidySet = new HashSet<>();
			for (long c : arr)
				tidySet.add(c);
		}
		Set<Long> done = tidySet, seen = new HashSet<>(), area = new HashSet<>();
		List<ChunkPos> candidates = new ArrayList<>();
		// чанки, де щойно щось будували чи прокладали шлях — будь-де
		for (ChunkPos cp : Trees.pending(l))
			if (seen.add(cp.toLong()) && Trees.ready(l, cp) && Trees.settled(l, cp))
				candidates.add(cp);
		for (Settlement s : data.all()) {
			int r = (s.radius + 16) >> 4;
			int ccx = s.center.getX() >> 4, ccz = s.center.getZ() >> 4;
			for (int dx = -r; dx <= r; dx++)
				for (int dz = -r; dz <= r; dz++) {
					long key = ChunkPos.asLong(ccx + dx, ccz + dz);
					area.add(key);
					if (!seen.add(key))
						continue;
					ChunkPos cp = new ChunkPos(key);
					if ((!done.contains(key) || Trees.dirty(l, cp)) && Trees.ready(l, cp) && Trees.settled(l, cp))
						candidates.add(cp);
				}
		}
		candidates.sort(java.util.Comparator.comparingDouble(cp -> {
			double d = Double.MAX_VALUE;
			for (ServerPlayer p : l.players())
				d = Math.min(d, Math.pow(p.getX() - cp.getMiddleBlockX(), 2) + Math.pow(p.getZ() - cp.getMiddleBlockZ(), 2));
			return d;
		}));
		long until = System.nanoTime() + 8_000_000L;
		boolean changed = false;
		for (ChunkPos cp : candidates) {
			// світло й повторне пересилання чанка — лише коли справді щось прибрали
			if (Trees.tidy(l, cp))
				relight(l, cp);
			Trees.cleaned(l, cp);
			if (area.contains(cp.toLong()) && done.add(cp.toLong()))
				changed = true;
			if (--budget <= 0 || System.nanoTime() >= until)
				break;
		}
		if (changed) {
			tidyArr = done.stream().mapToLong(Long::longValue).toArray();
			data.global.put(TIDY, new LongArrayTag(tidyArr));
			data.changed();
		}
	}

	// ------------------------------------------------------------------ полотно шляху

	private static void paintChunk(ServerLevel l, SettlementData data, List<int[]> pts, List<Integer> idx, ChunkPos cp) {
		List<BoundingBox> keep = new ArrayList<>();
		BlockPos mid = cp.getMiddleBlockPosition(l.getSeaLevel());
		for (Settlement s : data.all())
			if (s.center.closerThan(mid.atY(s.center.getY()), s.radius + 48))
				for (SettlementData.Building b : s.buildings)
					keep.add(b.box().inflatedBy(1));
		for (Settlement s : data.inns())
			if (s.center.closerThan(mid.atY(s.center.getY()), s.radius + 48))
				for (SettlementData.Building b : s.buildings)
					keep.add(b.box().inflatedBy(1));
		for (int[] b : roadside(data))
			keep.add(new BoundingBox(b[0] - 1, -64, b[1] - 1, b[2] + 1, 320, b[3] + 1));
		int n = pts.size();
		var bridges = BridgeStyles.spans(l, pts);
		for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++)
			for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
				if (forest(l.getSeed(), x, z, 10)) continue;
				double dl = 1e9, db = 1e9, cx = x + 0.5, cz = z + 0.5;
				int yl = 0, yb = 0, ib = -1, hb = 0;
				boolean ml = false;
				for (int i : idx) {
					int[] p0 = pts.get(i);
					if (Math.abs(x - p0[0]) > 16 || Math.abs(z - p0[1]) > 16)
						continue;
					for (int j : new int[] {Math.min(n - 1, i + 3), Math.max(0, i - 3)}) {
						int[] q = pts.get(j);
						double ax = p0[0] + 0.5, az = p0[1] + 0.5, vx = q[0] - p0[0], vz = q[1] - p0[1], len2 = vx * vx + vz * vz;
						double t = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, ((cx - ax) * vx + (cz - az) * vz) / len2));
						double ex = ax + vx * t - cx, ez = az + vz * t - cz, d = ex * ex + ez * ez;
						int yy = (int) Math.round(p0[2] + (q[2] - p0[2]) * t);
						boolean br = raised(p0[3]) && (raised(q[3]) || t < 0.5);
						if (br) {
							if (d < db) {
								db = d;
								yb = yy;
								ib = t >= .5 && bridges[j] != null ? j : i;
								// над водою настил іде дугою: у півблоках, посередині прольоту вище
								var sp = bridges[i] != null ? bridges[i] : bridges[j];
								hb = (int) Math.round(2 * (p0[2] + (q[2] - p0[2]) * t)) + BridgeStyles.arc(sp, i + (j - i) * t);
							}
						} else if (d < dl) {
							dl = d;
							yl = yy;
							ml = p0[3] == 4 || q[3] == 4;
						}
					}
				}
				if (dl > (ml ? 20.5 : 240.5) && db > 12.5)
					continue;
				boolean kept = false;
				for (BoundingBox b : keep)
					if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) {
						kept = true;
						break;
					}
				if (kept) {
					if (dl <= 12.25 || db <= 12.25)
						RoadDiag.skip("подвір'я/споруда (хата, корчма, ярмарок) — полотно не малюємо", x, yl, z);
					continue;
				}
				// полотно — 5 блоків завширки (розминуться два вози, пройде валка), міст — 5 і поруччя, узбіччя — по блоку,
				// далі — пологі укоси виїмки чи насипу (а не прямовисні стінки траншеї)
				if (db <= 6.25 && db <= dl)
					deck(l, x, z, hb, bridges[ib].style());
				else if (dl <= 6.25)
					road(l, x, z, yl, ml);
				else if (db <= 6.25)
					deck(l, x, z, hb, bridges[ib].style());
				else if (db <= 12.25)
					rail(l, x, z, hb, bridges[ib], ib);
				else if (dl <= 12.25)
					shoulder(l, x, z, yl, ml);
				else if (ml && dl <= 20.25)
					face(l, x, z, yl);
				else if (!ml && dl <= 240.25)
					batter(l, x, z, yl, Math.sqrt(dl) - 3.5);
			}
		// хрести при дорозі
		for (int i : idx) {
			if (bridges[i] != null && bridges[i].center() == i
					&& (pts.get(i)[0] >> 4) == cp.x && (pts.get(i)[1] >> 4) == cp.z)
				BridgeStyles.consider(l, pts, bridges[i]);
			if (i % 180 != 90 || i < 4 || i + 4 >= pts.size())
				continue;
			int[] p = pts.get(i), a = pts.get(i - 4), b = pts.get(i + 4);
			if (p[3] != 0)
				continue;
			double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1, Math.sqrt(dx * dx + dz * dz));
			int kx = p[0] + (int) Math.round(-dz / len * 3), kz = p[1] + (int) Math.round(dx / len * 3);
			if ((kx >> 4) != cp.x || (kz >> 4) != cp.z)
				continue;
			BlockPos k = new BlockPos(kx, Trees.ground(l, kx, kz) + 1, kz);
			if (l.getBlockState(k).canBeReplaced() && l.getBlockState(k.below()).isSolid() && l.getFluidState(k).isEmpty() && l.getFluidState(k.below()).isEmpty()) {
				Direction face = Math.abs(dx) > Math.abs(dz) ? Direction.SOUTH : Direction.EAST;
				l.setBlock(k, DecorBlocks.KHREST.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, face), 2);
			}
		}
	}

	private static final BlockState AIR = Blocks.AIR.defaultBlockState();

	/** Настил над водою чи естакада (на палях) — не земляне полотно. */
	private static boolean raised(int flag) {
		return flag == 1 || flag == 2;
	}

	/** Мур серпантину: польовий камінь, де-не-де мох (старий, як гора). */
	private static BlockState masonry(int x, int y, int z) {
		return Math.floorMod(x * 31 + y * 17 + z * 7, 9) == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : DecorBlocks.FIELDSTONE.defaultBlockState();
	}

	/** Серпантин з боку гори: зріз схилу обкладено каменем (підпірна стінка), вище — природна скеля. */
	private static void face(ServerLevel l, int x, int z, int ty) {
		int g = Trees.ground(l, x, z);
		if (g <= ty + 1 || !wild(l, x, z, ty + 1, Math.min(g, ty + 5)) || !clearTrees(l, x, z, ty + 1, g + 24, g + 3))
			return;
		g = Trees.ground(l, x, z);
		if (g <= ty + 1)
			return;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, ty, z);
		for (int y = ty + 1; y <= Math.min(g, ty + 5); y++)
			l.setBlock(m.setY(y), masonry(x, y, z), 2);
		if (g > ty + 5)
			return;
		// по верху стінки — земля з травою, як була
		BlockState top = l.getBlockState(m.setY(g + 1));
		if (!top.isAir() && top.canBeReplaced())
			l.setBlock(m, AIR, 2);
	}

	/**
	 * Укіс обабіч шляху (d — відстань від краю узбіччя, 0..12): виїмку зрізає під 45° (до 6 блоків від краю), насип обсипає
	 * землею під 45° аж до землі (до 16 блоків заввишки) — щоб полотно не стояло земляною стінкою на «палях», без ям під
	 * ним і без урвища з краю. Дерева, які засипало б, рубаються цілком.
	 */
	private static void batter(ServerLevel l, int x, int z, int ty, double d) {
		if (d <= 8)
			spike(l, x, z);
		int g = Trees.ground(l, x, z);
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, g, z);
		if (l.getBlockState(m).is(Blocks.DIRT_PATH))
			return; // тут полотно іншого шляху
		int r = (int) Math.floor(d + 0.5), cut = ty + 1 + r, fill = ty - 1 - r;
		if (g > cut && d <= 6) {
			if (g - cut > 6) {
				RoadDiag.skip("виїмка глибша за 6 — укіс не зрізано", x, g, z);
				return;
			}
			if (!wild(l, x, z, cut + 1, g + 2) || !clearTrees(l, x, z, cut + 1, g + 24, g + 3))
				return;
			for (int y = cut + 1; y <= g + 2; y++) {
				BlockState s = l.getBlockState(m.setY(y));
				if (!s.isAir() && s.getFluidState().isEmpty())
					l.setBlock(m, AIR, 2);
			}
			if (l.getBlockState(m.setY(cut)).is(BlockTags.DIRT))
				l.setBlock(m, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
		} else if (g < fill) {
			if (fill - g > 16) {
				RoadDiag.skip("насип вищий за 16 — укіс не досипано", x, g, z);
				return;
			}
			if (!l.getFluidState(m.setY(g + 1)).isEmpty()) {
				RoadDiag.skip("укіс сходить у воду", x, g, z);
				return;
			}
			if (!wild(l, x, z, g, fill + 1) || !clearTrees(l, x, z, g + 1, fill + 24, fill + 4))
				return;
			for (int y = g + 1; y < fill; y++)
				l.setBlock(m.setY(y), Blocks.DIRT.defaultBlockState(), 2);
			l.setBlock(m.setY(fill), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			BlockState above = l.getBlockState(m.setY(fill + 1));
			if (!above.isAir() && above.canBeReplaced())
				l.setBlock(m, AIR, 2);
		}
	}

	/**
	 * Дерева в колонці від from до to — рубаються цілком. Листя (чи гриб, лоза), що є тут до висоти canopy, — теж усе
	 * дерево, якому воно належить: шлях не «підстригає» крони й не лишає пеньків чи стовбурів, засипаних насипом.
	 */
	private static boolean clearTrees(ServerLevel l, int x, int z, int from, int to, int canopy) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, from, z);
		for (int y = from; y <= to; y++) {
			BlockState s = l.getBlockState(m.setY(y));
			if (Trees.woody(s)) {
				if (Trees.built(l, m)) {
					RoadDiag.skip("колода належить споруді — колонку не чіпаємо", x, y, z);
					return false;
				}
				Trees.fell(l, m.immutable());
			} else if (y <= canopy && Trees.crown(s)) {
				BlockPos o = Trees.owner(l, m.immutable());
				if ((o == null || Trees.fell(l, o) == 0) && Trees.crown(l.getBlockState(m)))
					l.setBlock(m, AIR, 2);
			}
		}
		return true;
	}

	/** Рослина (квітка, соняшник, латаття, кущ, посів, лоза) — не будова. */
	static boolean plant(BlockState s) {
		return s.getBlock() instanceof net.minecraft.world.level.block.BushBlock || s.getBlock() instanceof net.minecraft.world.level.block.VineBlock
				|| s.is(BlockTags.FLOWERS) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.BIG_DRIPLEAF) || s.is(Blocks.BIG_DRIPLEAF_STEM);
	}

	/** Чи колонка від y0 до y1 — сама природа (а не чиясь будова). */
	private static boolean wild(ServerLevel l, int x, int z, int y0, int y1) {
		return wild(l, x, z, y0, y1, null);
	}

	private static boolean wild(ServerLevel l, int x, int z, int y0, int y1, @org.jetbrains.annotations.Nullable BridgeStyles.Style bridge) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, y0, z);
		for (int y = y0; y <= y1; y++) {
			BlockState s = l.getBlockState(m.setY(y));
			if (s.is(Blocks.FARMLAND) || s.getBlock() instanceof net.minecraft.world.level.block.CropBlock || s.getBlock() instanceof net.minecraft.world.level.block.StemBlock
					|| s.getBlock() instanceof net.minecraft.world.level.block.AttachedStemBlock) {
				RoadDiag.skip("город (рілля, посів) — не чіпаємо", x, y, z);
				return false;
			}
			if (!s.isAir() && !Builder.natural(s) && !Builder.tree(s) && !plant(s) && s.getFluidState().isEmpty() && !s.is(Blocks.DIRT_PATH) && !s.is(Blocks.COARSE_DIRT)
					&& !s.is(Blocks.SPRUCE_PLANKS) && !s.is(Blocks.SPRUCE_FENCE) && !s.is(Blocks.SPRUCE_LOG) && !wildExtra(s)
					&& (bridge == null || !s.is(bridge.deck.getBlock()) && !s.is(bridge.rail.getBlock()) && !s.is(bridge.support.getBlock()))) {
				RoadDiag.skip("не природа: " + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()), x, y, z);
				return false;
			}
		}
		return true;
	}

	/** Природне, чого нема в Builder.natural: мох-килим, гарбузи й кавуни на волі, інші руди, крапельник, коріння мангрів. */
	private static boolean wildExtra(BlockState s) {
		return s.is(Blocks.MOSS_CARPET) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.PUMPKIN) || s.is(Blocks.MELON) || s.is(Blocks.POINTED_DRIPSTONE) || s.is(Blocks.DRIPSTONE_BLOCK) || s.is(Blocks.MUDDY_MANGROVE_ROOTS)
				|| s.is(Blocks.COBWEB) || s.is(BlockTags.GOLD_ORES) || s.is(BlockTags.REDSTONE_ORES) || s.is(BlockTags.LAPIS_ORES) || s.is(BlockTags.EMERALD_ORES) || s.is(BlockTags.DIAMOND_ORES)
				|| s.is(Blocks.MAGMA_BLOCK) || s.is(Blocks.OBSIDIAN) || s.is(Blocks.SMOOTH_BASALT) || s.is(Blocks.SUSPICIOUS_SAND) || s.is(Blocks.SUSPICIOUS_GRAVEL);
	}

	/** Полотно шляху: рівна натоптана земля на висоті ty (зрізати горбок, підсипати ямку). */
	private static void road(ServerLevel l, int x, int z, int ty) {
		road(l, x, z, ty, false);
	}

	/** Крижаний шпиль у колонці (над землею) — розтопити всю брилу, поки не вирахували висоту землі. */
	private static void spike(ServerLevel l, int x, int z) {
		int top = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, top, z);
		for (int y = top; y > top - 3; y--) {
			BlockState s = l.getBlockState(m.setY(y));
			if (Trees.spikeIce(s)) {
				Trees.meltSpike(l, m.immutable());
				return;
			}
			if (!s.isAir() && !s.is(Blocks.SNOW))
				return;
		}
	}

	private static void road(ServerLevel l, int x, int z, int ty, boolean mountain) {
		spike(l, x, z);
		int g = Trees.ground(l, x, z);
		if (l.getBlockState(new BlockPos(x, g, z)).is(Blocks.SPRUCE_PLANKS) && Math.abs(g - ty) <= 2)
			return; // тут уже настил мосту — стежкою не перекривати
		if (!wild(l, x, z, Math.min(g, ty), Math.max(g, ty) + 3) || !clearTrees(l, x, z, Math.min(g, ty) + 1, Math.max(g, ty) + 24, ty + 4))
			return;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, ty, z);
		// вода там, де генератор її не передбачив (ставок-калюжа) — дощаний настил
		int wt = g;
		while (wt < g + 12 && !l.getFluidState(m.setY(wt + 1)).isEmpty())
			wt++;
		if (wt > g) {
			// калюжа — засипати землею (гать); глибша вода (річка, якої генератор не передбачив) — дощаний міст
			// від берега до берега на рівні води, щоб шлях не обривався в річку
			if (wt - g > 4) {
				deck(l, x, z, 2 * Math.max(ty, wt + 1), BridgeStyles.Style.PILES);
				return;
			}
			int top = Math.max(ty, wt + 1);
			if (plant(l.getBlockState(m.setY(wt + 1))))
				l.setBlock(m, AIR, 2);
			for (int y = g + 1; y < top; y++)
				l.setBlock(m.setY(y), Blocks.DIRT.defaultBlockState(), 2);
			l.setBlock(m.setY(top), Blocks.DIRT_PATH.defaultBlockState(), 2);
			for (int y = top + 1; y <= top + 4; y++)
				if (!l.getBlockState(m.setY(y)).isAir())
					l.setBlock(m, AIR, 2);
			return;
		}
		for (int y = ty + 1; y <= Math.max(g, ty) + 5; y++) {
			BlockState s = l.getBlockState(m.setY(y));
			if (!s.isAir() && s.getFluidState().isEmpty())
				l.setBlock(m, AIR, 2);
		}
		if (g < ty && mountain && ty - g <= 18) {
			// серпантин: полотно лежить на кам'яному мурі, що виростає з гори (а не на палях)
			for (int y = g + 1; y < ty; y++)
				l.setBlock(m.setY(y), masonry(x, y, z), 2);
		} else if (g < ty) {
			if (ty - g > 12) {
				RoadDiag.skip("полотно вище за 12 над землею — дерев'яні палі замість насипу", x, g, z);
				l.setBlock(m.setY(ty), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
				if (Math.floorMod(x + z * 3, 4) == 0)
					for (int y = ty - 1; y > g && y > ty - 40; y--)
						l.setBlock(m.setY(y), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
				return;
			}
			for (int y = g + 1; y < ty; y++)
				l.setBlock(m.setY(y), Blocks.DIRT.defaultBlockState(), 2);
		}
		BlockState under = l.getBlockState(m.setY(ty - 1));
		if (under.isAir() || !under.getFluidState().isEmpty())
			l.setBlock(m, Blocks.DIRT.defaultBlockState(), 2);
		l.setBlock(m.setY(ty), Blocks.DIRT_PATH.defaultBlockState(), 2);
	}

	/** Узбіччя: земля плавно сходить до полотна (без уступів і стін обабіч). */
	private static void shoulder(ServerLevel l, int x, int z, int ty) {
		shoulder(l, x, z, ty, false);
	}

	private static void shoulder(ServerLevel l, int x, int z, int ty, boolean mountain) {
		spike(l, x, z);
		int g = Trees.ground(l, x, z);
		if (l.getBlockState(new BlockPos(x, g, z)).is(Blocks.DIRT_PATH) && Math.abs(g - ty) <= 3)
			return; // полотно іншого шляху (перехрестя) — не зрізати й не підсипати
		if (!wild(l, x, z, Math.min(g, ty), Math.max(g, ty) + 2) || !clearTrees(l, x, z, Math.min(g, ty) + 1, Math.max(g, ty) + 24, ty + 3))
			return;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, ty, z);
		if (mountain && g < ty - 1 && ty - g <= 20 && l.getFluidState(m.setY(g + 1)).isEmpty()) {
			// серпантин над урвищем: мур від землі до полотна й низький кам'яний парапет по краю
			for (int y = g + 1; y <= ty; y++)
				l.setBlock(m.setY(y), masonry(x, y, z), 2);
			BlockPos fp = new BlockPos(x, ty + 1, z);
			l.setBlock(fp, Block.updateFromNeighbourShapes(DecorBlocks.FIELDSTONE_WALL.defaultBlockState(), l, fp), 3);
			for (int y = ty + 2; y <= ty + 4; y++)
				if (!l.getBlockState(m.setY(y)).isAir())
					l.setBlock(m, AIR, 2);
			return;
		}
		if (!l.getFluidState(m.setY(g + 1)).isEmpty()) {
			// узбіччя над непередбаченою річкою — поруччя мосту
			int wt = g;
			while (wt < g + 12 && !l.getFluidState(m.setY(wt + 1)).isEmpty())
				wt++;
			if (wt - g > 2)
				rail(l, x, z, Math.max(ty, wt + 1), BridgeStyles.Style.PILES, Math.floorMod(x * 3 + z * 7, 5) == 0 ? 29 : 0);
			return;
		}
		if (g > ty + 1) {
			for (int y = ty + 2; y <= g + 2; y++) {
				BlockState s = l.getBlockState(m.setY(y));
				if (!s.isAir() && s.getFluidState().isEmpty())
					l.setBlock(m, AIR, 2);
			}
			BlockState top = l.getBlockState(m.setY(ty + 1));
			if (top.is(BlockTags.DIRT))
				l.setBlock(m, Blocks.GRASS_BLOCK.defaultBlockState(), 2);
		} else if (g < ty - 1 && ty - 1 - g > 16) {
			RoadDiag.skip("узбіччя вище за 16 над землею — не досипано", x, g, z);
		} else if (g < ty - 1) {
			for (int y = g + 1; y < ty - 1; y++)
				l.setBlock(m.setY(y), Blocks.DIRT.defaultBlockState(), 2);
			l.setBlock(m.setY(ty - 1), Blocks.GRASS_BLOCK.defaultBlockState(), 2);
			BlockState above = l.getBlockState(m.setY(ty));
			if (!above.isAir() && above.canBeReplaced())
				l.setBlock(m, AIR, 2);
		}
	}

	/** Настил мосту. */
	/** Настил на висоті {@code half} у півблоках: непарна — повний блок і плита зверху (пологий підйом дуги). */
	private static void deck(ServerLevel l, int x, int z, int half, BridgeStyles.Style style) {
		int ty = Math.floorDiv(half, 2);
		boolean slab = Math.floorMod(half, 2) == 1;
		int g = Trees.ground(l, x, z);
		if (!wild(l, x, z, Math.min(g, ty), ty + 3, style) || !clearTrees(l, x, z, Math.min(g, ty) + 1, ty + 24, ty + 4))
			return;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, ty, z);
		l.setBlock(m, style.deck, 2);
		if (slab)
			l.setBlock(m.setY(ty + 1), BridgeStyles.slab(style), 2);
		for (int y = ty + (slab ? 2 : 1); y <= ty + 4; y++) {
			BlockState s = l.getBlockState(m.setY(y));
			if (!s.isAir())
				l.setBlock(m, AIR, 2);
		}
	}

	/** Край мосту: дошка й поруччя; кожні кілька кроків — паля до дна. На березі поруччя нема. */
	private static void rail(ServerLevel l, int x, int z, int half, BridgeStyles.Span span, int index) {
		var style = span.style();
		int ty = Math.floorDiv(half, 2);
		int depth = BridgeStyles.supportDepth(span, index);
		if (style == BridgeStyles.Style.PILES && Math.floorMod(x + z, 4) != 0)
			depth = 0;
		if (Math.floorMod(half, 2) == 1) {
			// півблок: під поруччям повний настил на рівень вище, щоб поруччя не висіло
			rail(l, x, z, ty, style, depth);
			BlockPos up = new BlockPos(x, ty + 1, z);
			if (l.getBlockState(up).is(style.rail.getBlock())) {
				l.setBlock(up, style.deck, 2);
				BlockPos fp = up.above();
				if (l.getBlockState(fp).isAir())
					l.setBlock(fp, Block.updateFromNeighbourShapes(style.rail, l, fp), 3);
			}
		} else
			rail(l, x, z, ty, style, depth);
		if (style == BridgeStyles.Style.SUSPENDED) {
			BlockPos pole = new BlockPos(x, ty + 2, z);
			if (l.getBlockState(pole.below()).is(style.rail.getBlock()) && l.isEmptyBlock(pole))
				l.setBlock(pole, BridgeStyles.line(span, index), 2);
		}
	}

	private static void rail(ServerLevel l, int x, int z, int ty, BridgeStyles.Style style, int depth) {
		int g = Trees.ground(l, x, z);
		if (g >= ty || !wild(l, x, z, g, ty + 3, style) || !clearTrees(l, x, z, g + 1, ty + 24, ty + 3))
			return;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, ty, z);
		l.setBlock(m, style.deck, 2);
		BlockPos fp = new BlockPos(x, ty + 1, z);
		l.setBlock(fp, Block.updateFromNeighbourShapes(style.rail, l, fp), 3);
		for (int y = ty + 2; y <= ty + 3; y++)
			if (!l.getBlockState(m.setY(y)).isAir())
				l.setBlock(m, AIR, 2);
		for (int y = ty - 1; y > g && y >= ty - depth; y--)
			l.setBlock(m.setY(y), style.support, 2);
	}

	// ------------------------------------------------------------------ валки на шляху

	private static final Map<java.util.UUID, Long> CARAVAN_SEEN = new HashMap<>();

	/** Інколи гравцеві, що йде шляхом, назустріч трапляється чумацька валка. */
	private static void caravan(ServerLevel l, SettlementData data, ServerPlayer sp) {
		Long last = CARAVAN_SEEN.get(sp.getUUID());
		if (sp.isSpectator() || last != null && l.getGameTime() - last < 2400 || l.random.nextInt(2) != 0)
			return;
		for (Settlement s : data.all())
			if (s.center.closerThan(sp.blockPosition(), s.radius + 24))
				return;
		if (!l.getEntitiesOfClass(CartEntity.class, sp.getBoundingBox().inflate(120)).isEmpty())
			return;
		ListTag ns = nodes(data);
		ListTag rs = roads(data);
		for (int ri = 0; ri < rs.size(); ri++) {
			CompoundTag road = rs.getCompound(ri);
			List<int[]> pts = decode(road);
			if (pts == null)
				continue;
			int ia = road.getInt("A"), ib = road.getInt("B");
			if (ia >= ns.size() || ib >= ns.size() || road.getBoolean("Spur"))
				continue;
			Settlement a = settlementOf(data, ns, ia), b = settlementOf(data, ns, ib);
			if (a == null && b == null)
				continue;
			int best = -1;
			double bd = Double.MAX_VALUE;
			for (int i = 0; i < pts.size(); i += 3) {
				double d = sq(pts.get(i), sp);
				if (d < bd) {
					bd = d;
					best = i;
				}
			}
			if (best < 0 || bd > 40 * 40)
				continue;
			// валка з'являється на шляху за 50–70 кроків від гравця і їде до нього, далі — до відомого селища
			// пробуємо обидва напрямки й кілька відстаней: валка має з'явитися за поворотом, не перед носом
			int first = a == null ? 1 : b == null ? -1 : l.random.nextBoolean() ? 1 : -1;
			for (int dir : new int[] {first, -first}) {
				if (dir > 0 && b == null || dir < 0 && a == null)
					continue;
				for (int back : new int[] {55, 45, 35}) {
					int start = best - dir * back;
					if (start < 8 || start > pts.size() - 8 || pts.get(start)[3] != 0)
						continue;
					int[] sp0 = pts.get(start);
					BlockPos at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(sp0[0], 0, sp0[1]));
					if (!l.isPositionEntityTicking(at) || !l.getFluidState(at.below()).isEmpty() || at.closerThan(sp.blockPosition(), 24))
						continue;
					CartEntity prev = spawnCart(l, pts, dir > 0 ? b : a, ri, start, dir, at, null);
					// валка: здебільшого один віз, інколи два, зрідка три (кроків по дев'ять один від одного)
					int roll = l.random.nextInt(10), more = roll < 6 ? 0 : roll < 9 ? 1 : 2;
					for (int k = 1; k <= more && prev != null; k++) {
						int i2 = start - dir * 9 * k;
						if (i2 < 2 || i2 > pts.size() - 3 || pts.get(i2)[3] != 0)
							break;
						int[] q = pts.get(i2);
						BlockPos at2 = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(q[0], 0, q[1]));
						if (!l.isPositionEntityTicking(at2) || !l.getFluidState(at2.below()).isEmpty() || at2.closerThan(sp.blockPosition(), 24))
							break;
						prev = spawnCart(l, pts, dir > 0 ? b : a, ri, i2, dir, at2, prev.getUUID());
					}
					CARAVAN_SEEN.put(sp.getUUID(), l.getGameTime());
					return;
				}
			}
		}
	}

	private static double sq(int[] p, Player pl) {
		double dx = p[0] + 0.5 - pl.getX(), dz = p[1] + 0.5 - pl.getZ();
		return dx * dx + dz * dz;
	}

	@Nullable
	static CartEntity spawnCart(ServerLevel l, List<int[]> pts, Settlement dest, int road, int idx, int dir, BlockPos p, @Nullable java.util.UUID ahead) {
		CartEntity cart = SettlementContent.cart.create(l);
		SettlerEntity ch = SettlementContent.settler.create(l);
		if (cart == null || ch == null)
			return null;
		RandomSource r = l.random;
		cart.setPair(true);
		cart.cargo().setItem(0, new ItemStack(SettlementContent.salt, 24 + r.nextInt(16)));
		cart.cargo().setItem(1, new ItemStack(SettlementContent.taranya, 8 + r.nextInt(12)));
		int[] nx = pts.get(Math.max(0, Math.min(pts.size() - 1, idx + dir * 4)));
		float yaw = (float) (Math.atan2(nx[1] - p.getZ(), nx[0] - p.getX()) * 180 / Math.PI) - 90F;
		cart.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
		cart.yBodyRot = yaw;
		cart.setRoad(road, idx, dir);
		cart.setAhead(ahead);
		Culture home = dest.culture.ukrainian ? dest.culture : Culture.STEP;
		String name = PeopleNames.full(home, PeopleNames.first(home, false, r), PeopleNames.family(home, r), false);
		double ang = r.nextDouble() * Math.PI * 2;
		BlockPos exit = dest.square().offset((int) (Math.cos(ang) * (dest.radius + 6)), 0, (int) (Math.sin(ang) * (dest.radius + 6)));
		ch.setupWanderer(dest, exit, Village.day(l), cart.getUUID(), name, home);
		ch.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
		cart.setLeader(ch.getUUID());
		l.addFreshEntity(cart);
		l.addFreshEntity(ch);
		ch.startRiding(cart, true);
		return cart;
	}

	/** Чи поруч (за r блоків) селище або чумацький шлях — відьмам там не місце. */
	public static boolean civilised(ServerLevel l, BlockPos p, int r) {
		SettlementData data = SettlementData.get(l);
		if (data.near(p, r) != null)
			return true;
		ListTag ns = nodes(data);
		for (int i = 0; i < ns.size(); i++) {
			VNode v = VNode.of(ns.getCompound(i));
			double dx = v.x() - p.getX(), dz = v.z() - p.getZ(), rr = v.mainLen() + SettlementStructure.RESERVE_ROAD + r;
			if (dx * dx + dz * dz < rr * rr)
				return true;
		}
		for (Tag t : roads(data)) {
			List<int[]> pts = decode((CompoundTag) t);
			if (pts == null)
				continue;
			for (int i = 0; i < pts.size(); i += 4) {
				int[] q = pts.get(i);
				double dx = q[0] - p.getX(), dz = q[1] - p.getZ();
				if (dx * dx + dz * dz < (double) r * r)
					return true;
			}
		}
		return false;
	}

	// ------------------------------------------------------------------ сусіди

	/** Сусіднє село: назва, у який бік, скільки йти, чи веде туди шлях; settlement — якщо гравець уже там бував. */
	public record Neighbour(String name, String dir, int dist, boolean road, @Nullable Settlement settlement, int x, int z, long seed) {
		/** «Вербівка, на північний схід, кроків за 600, шляхом». */
		public String say() {
			return name + " — " + dir + ", кроків за " + dist + (road ? ", чумацьким шляхом" : "");
		}
	}

	/** Найближчі села довкола (спершу ті, куди веде шлях). Порожньо — якщо ще не знаємо жодного. */
	public static List<Neighbour> neighbours(SettlementData data, Settlement s) {
		ListTag ns = nodes(data);
		List<Neighbour> out = new ArrayList<>();
		int me = -1;
		for (int i = 0; i < ns.size(); i++)
			if (ns.getCompound(i).getInt("S") == s.id + 1)
				me = i;
		if (me < 0)
			return out;
		Set<Integer> linked = new HashSet<>();
		for (Tag t : roads(data)) {
			CompoundTag c = (CompoundTag) t;
			if (c.getInt("St") == ST_NONE)
				continue;
			int o = c.getInt("A") == me ? c.getInt("B") : c.getInt("B") == me ? c.getInt("A") : -1;
			if (o >= 0 && o < ns.size())
				linked.add(o);
		}
		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < ns.size(); i++)
			if (i != me)
				order.add(i);
		final int fm = me;
		order.sort((a, b) -> {
			int la = linked.contains(a) ? 0 : 1, lb = linked.contains(b) ? 0 : 1;
			return la != lb ? la - lb : Double.compare(dist2(ns, fm, a), dist2(ns, fm, b));
		});
		for (int i : order) {
			CompoundTag n = ns.getCompound(i);
			Settlement os = settlementOf(data, ns, i);
			String name = os != null ? os.name : n.getString("N");
			if (name.isEmpty())
				continue;
			int x = os != null ? os.center.getX() : n.getInt("X"), z = os != null ? os.center.getZ() : n.getInt("Z");
			double dx = x - s.center.getX(), dz = z - s.center.getZ();
			int dist = (int) Math.round(Math.sqrt(dx * dx + dz * dz) / 50.0) * 50;
			if (dist > 1600 && !linked.contains(i))
				continue;
			out.add(new Neighbour(name, compass(dx, dz), Math.max(50, dist), linked.contains(i), os, x, z, os != null ? os.seed : n.getLong("SD")));
			if (out.size() >= 4)
				break;
		}
		return out;
	}

	/** «на північ», «на південний захід»… (північ — до -Z, схід — до +X). */
	public static String compass(double dx, double dz) {
		double a = Math.toDegrees(Math.atan2(dx, -dz));
		int k = (int) Math.floorMod(Math.round(a / 45.0), 8L);
		return new String[] {"на північ", "на північний схід", "на схід", "на південний схід", "на південь", "на південний захід", "на захід", "на північний захід"}[k];
	}

	/** Куди ведуть шляхи від селища (для дошки/журналу). */
	static String describe(SettlementData data, Settlement s) {
		List<String> to = new ArrayList<>();
		for (Neighbour n : neighbours(data, s))
			if (n.road())
				to.add(n.name() + " (" + n.dir() + ")");
		return to.isEmpty() ? "" : "Шляхи ведуть до: " + String.join(", ", to) + ".";
	}

	static Component hint() {
		return Component.literal("§7Чумацький шлях");
	}
}
