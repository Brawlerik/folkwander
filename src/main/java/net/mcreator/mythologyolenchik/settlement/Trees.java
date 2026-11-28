package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.forest.HiddenForests;

import java.util.Set;
import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.ArrayDeque;
import java.util.function.Predicate;

/**
 * Дерева рубаються цілком: увесь стовбур (з гілками) і лише та крона, що трималася саме за нього — листя сусідніх дерев
 * лишається. Окремо — прибирання чанка: голі стовбури без крони й листя, що висить без стовбура.
 */
@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Trees {
	private static final Map<ServerLevel, Map<Long, Long>> DIRTY = new WeakHashMap<>();

	/** Сусідній чанк міг завершити ділянку пізніше й зрізати стовбур уже перевіреної крони. */
	@net.minecraftforge.eventbus.api.SubscribeEvent
	public static void loaded(net.minecraftforge.event.level.ChunkEvent.Load event) {
		// лише там, де мод щось будував (села, міста, корчми, шляхи): дикий ліс деревами не «прибирають» —
		// інакше кожен новий чанк тягнув за собою 9 обходів, перерахунок світла й повторне пересилання гравцеві
		if (event.getLevel() instanceof ServerLevel l) {
			ChunkPos cp = event.getChunk().getPos();
			l.getServer().execute(() -> {
				if (Roads.built(l, cp))
					invalidate(l, cp);
			});
		}
	}

	static void invalidate(ServerLevel l, ChunkPos cp) {
		// раніше — лише біля сіл, і шляхи між селами та корчми при них не прибирались ніколи: колоди над виїмкою
		// й листя без стовбура так і висіли в повітрі
		Map<Long, Long> pending = DIRTY.computeIfAbsent(l, k -> new HashMap<>());
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				pending.put(ChunkPos.asLong(cp.x + dx, cp.z + dz), l.getGameTime() + 60);
	}

	/** Чанки, що чекають прибирання (будь-де, не лише в селах). */
	static List<ChunkPos> pending(ServerLevel l) {
		List<ChunkPos> out = new ArrayList<>();
		for (long k : DIRTY.getOrDefault(l, Map.of()).keySet())
			out.add(new ChunkPos(k));
		return out;
	}

	static boolean dirty(ServerLevel l, ChunkPos cp) {
		return DIRTY.getOrDefault(l, Map.of()).containsKey(cp.toLong());
	}

	static boolean settled(ServerLevel l, ChunkPos cp) {
		return DIRTY.getOrDefault(l, Map.of()).getOrDefault(cp.toLong(), 0L) <= l.getGameTime();
	}

	static void cleaned(ServerLevel l, ChunkPos cp) {
		Map<Long, Long> pending = DIRTY.get(l);
		if (pending != null)
			pending.remove(cp.toLong());
	}
	private Trees() {
	}

	/** Скільки блоків прибрано (щоб перераховувати світло й пересилати чанк лише тоді, коли щось змінилось). */
	private static int changes;

	private static void put(net.minecraft.world.level.LevelAccessor l, BlockPos p, BlockState s, int flags) {
		if (l.setBlock(p, s, flags))
			changes++;
	}

	static boolean woody(BlockState s) {
		return s.is(BlockTags.LOGS) || s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.MANGROVE_ROOTS);
	}

	/** Природне листя (не поставлене гравцем). */
	static boolean leaf(BlockState s) {
		return s.is(BlockTags.LEAVES) && !(s.hasProperty(BlockStateProperties.PERSISTENT) && s.getValue(BlockStateProperties.PERSISTENT));
	}

	/** Крона: листя, шапки грибів і те, що на ній росте. */
	static boolean crown(BlockState s) {
		return leaf(s) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK) || s.is(Blocks.VINE) || s.is(Blocks.COCOA) || s.is(Blocks.BEE_NEST);
	}

	/** Рід: 1 — гриб (ніжка й шапки), 2 — дерево (колоди, листя й те, що на них росте). Гриб не тримається за дубове листя. */
	static int kind(BlockState s) {
		return s.is(Blocks.MUSHROOM_STEM) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK) ? 1 : 2;
	}

	/** Чи це частина будови (селища, хати відьми, будь-якої структури) — такого не рубаємо. */
	static boolean built(ServerLevel l, BlockPos p) {
		return built(l, p, true);
	}

	/** Захищене не ділянкою села, а іншою спорудою (придорожня святиня, пошта, ярмарок, чужа структура). */
	static boolean structure(ServerLevel l, BlockPos p) {
		if (HiddenForests.reservesRoad(l.getSeed(), p.getX(), p.getZ(), 12)) return true;
		SettlementData data = SettlementData.get(l);
		if (Inns.protects(data, p) || Waysides.protects(data,p) || PostStations.protects(data,p) || Fairs.protects(data,p)) return true;
		for (net.minecraft.world.level.levelgen.structure.Structure st : l.structureManager().getAllStructuresAt(p).keySet())
			if (!(st instanceof SettlementStructure) && l.structureManager().getStructureWithPieceAt(p, st).isValid())
				return true;
		return false;
	}

	static boolean built(ServerLevel l, BlockPos p, boolean fairs) {
		if (HiddenForests.reservesRoad(l.getSeed(), p.getX(), p.getZ(), 12)) return true;
		SettlementData data = SettlementData.get(l);
		if(Waysides.protects(data,p)||PostStations.protects(data,p)||fairs&&Fairs.protects(data,p))return true;
		// усі села й корчми, що сягають сюди (не лише найближче: корчма біля села теж своя споруда)
		for (Settlement s : data.everything()) {
			long dx = s.center.getX() - p.getX(), dz = s.center.getZ() - p.getZ(), r = s.radius + 24;
			if (dx * dx + dz * dz > r * r)
				continue;
			for (SettlementData.Building b : s.buildings)
				if (b.box().inflatedBy(1).isInside(p))
					return true;
		}
		for (net.minecraft.world.level.levelgen.structure.Structure st : l.structureManager().getAllStructuresAt(p).keySet())
			if (!(st instanceof SettlementStructure) && l.structureManager().getStructureWithPieceAt(p, st).isValid())
				return true;
		return false;
	}

	/** Зрубати дерево, до якого належить колода start. Повертає кількість зрубаних колод (0 — це не дерево або будова). */
	static int fell(ServerLevel l, BlockPos start) {
		return fell(l,start,p->built(l,p));
	}

	/** Зрубати дерево на полі ярмарку: поле в рамці ярмарку — звичайний луг, захищені лише справжні будови. */
	static int fellOnFair(ServerLevel l, BlockPos start) {
		return fell(l,start,p->built(l,p,false));
	}

	private static int fell(ServerLevel l,BlockPos start,Predicate<BlockPos> protectedWood) {
		if (!woody(l.getBlockState(start)) || protectedWood.test(start))
			return 0;
		Set<Long> logs = new HashSet<>(), seen = new HashSet<>();
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		q.add(start);
		int minX = start.getX(), maxX = minX, minY = start.getY(), maxY = minY, minZ = start.getZ(), maxZ = minZ;
		while (!q.isEmpty() && logs.size() < 420) {
			BlockPos p = q.poll();
			if (!seen.add(p.asLong()) || Math.abs(p.getX() - start.getX()) > 8 || Math.abs(p.getZ() - start.getZ()) > 8 || !l.isLoaded(p))
				continue;
			if (!woody(l.getBlockState(p)))
				continue;
			if (protectedWood.test(p))
				continue;
			logs.add(p.asLong());
			minX = Math.min(minX, p.getX());
			maxX = Math.max(maxX, p.getX());
			minY = Math.min(minY, p.getY());
			maxY = Math.max(maxY, p.getY());
			minZ = Math.min(minZ, p.getZ());
			maxZ = Math.max(maxZ, p.getZ());
			for (int dx = -1; dx <= 1; dx++)
				for (int dy = -1; dy <= 1; dy++)
					for (int dz = -1; dz <= 1; dz++)
						if (dx != 0 || dy != 0 || dz != 0)
							q.add(p.offset(dx, dy, dz));
		}
		if (logs.isEmpty())
			return 0;
		Map<Long, Integer> logKind = new HashMap<>();
		for (long c : logs)
			logKind.put(c, kind(l.getBlockState(BlockPos.of(c))));
		for (long c : logs)
			put(l, BlockPos.of(c), Blocks.AIR.defaultBlockState(), 2);
		// крона, що трималася за ці колоди (до 6 кроків листям, як у грі), — лише свого роду: шапка гриба чи листя
		Map<Long, Integer> cand = new HashMap<>();
		ArrayDeque<long[]> lq = new ArrayDeque<>();
		for (long c : logs)
			lq.add(new long[] {c, 0, logKind.get(c)});
		Set<Long> visited = new HashSet<>(logs);
		while (!lq.isEmpty()) {
			long[] e = lq.poll();
			if (e[1] >= 6)
				continue;
			BlockPos p = BlockPos.of(e[0]);
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				long k = n.asLong();
				if (visited.contains(k) || !l.isLoaded(n))
					continue;
				BlockState ns = l.getBlockState(n);
				if (!crown(ns) || kind(ns) != e[2])
					continue;
				visited.add(k);
				cand.put(k, (int) e[1] + 1);
				lq.add(new long[] {k, e[1] + 1, e[2]});
			}
		}
		if (cand.isEmpty())
			return logs.size();
		// листя, яке тримає інше (вціліле) дерево — лишається
		Set<Long> held = new HashSet<>();
		ArrayDeque<long[]> hq = new ArrayDeque<>();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = minX - 7; x <= maxX + 7; x++)
			for (int z = minZ - 7; z <= maxZ + 7; z++)
				for (int y = minY - 2; y <= maxY + 7; y++) {
					m.set(x, y, z);
					if (!l.isLoaded(m))
						break;
					BlockState ws = l.getBlockState(m);
					if (woody(ws) && rooted(l, m)) {
						held.add(m.asLong());
						hq.add(new long[] {m.asLong(), 0, kind(ws)});
					}
				}
		while (!hq.isEmpty()) {
			long[] e = hq.poll();
			if (e[1] >= 6)
				continue;
			BlockPos p = BlockPos.of(e[0]);
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				long k = n.asLong();
				if (held.contains(k) || !l.isLoaded(n))
					continue;
				BlockState ns = l.getBlockState(n);
				if (!crown(ns) || kind(ns) != e[2])
					continue;
				held.add(k);
				hq.add(new long[] {k, e[1] + 1, e[2]});
			}
		}
		for (long k : cand.keySet())
			if (!held.contains(k))
				put(l, BlockPos.of(k), Blocks.AIR.defaultBlockState(), 2);
		return logs.size();
	}

	/** Справжня земля в колонці (живий світ): перший згори твердий блок, що не дерево, не рослина й не рідина. */
	static int ground(ServerLevel l, int x, int z) {
		int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, top, z);
		for (int y = top; y > top - 64 && y > l.getMinBuildHeight(); y--) {
			BlockState s = l.getBlockState(m.setY(y));
			if (s.isAir() || Builder.tree(s) || !s.getFluidState().isEmpty() || s.canBeReplaced() && !s.is(Blocks.SNOW) || Roads.plant(s))
				continue;
			return y;
		}
		return top;
	}

	/** Чанк і всі сусідні завантажені (прибирання зазирає на 8 блоків за межу). */
	static boolean ready(ServerLevel l, ChunkPos cp) {
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				if (!l.hasChunk(cp.x + dx, cp.z + dz))
					return false;
		return true;
	}

	/**
	 * Прибрати в чанку обрубки: стовбур, у якого майже не лишилося крони, рубається цілком; листя, що висить без жодного
	 * стовбура поруч (за 6 кроків листям), зникає.
	 */
	/** Прибрати обрубки в чанку; true — щось змінилося. */
	static boolean tidy(ServerLevel l, ChunkPos cp) {
		int before = changes;
		tidy0(l, cp);
		return changes != before;
	}

	private static void tidy0(ServerLevel l, ChunkPos cp) {
		if (HiddenForests.reservesRoad(l.getSeed(), cp.getMiddleBlockX(), cp.getMiddleBlockZ(), 14)) return;
		int x0 = cp.getMinBlockX(), z0 = cp.getMinBlockZ();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		// у селі й садове (поставлене) листя без стовбура — геть: його лишає сусідня ділянка, що зрізала стовбур
		Settlement vil = SettlementData.get(l).near(cp.getMiddleBlockPosition(64), 40);
		boolean village = vil != null;
		if(village){clearSquareTrees(l,cp,vil);clearStreetTrees(l,cp,vil);iceSpikes(l,cp);}
		overRoad(l, x0, z0);
		// модні (лісові) гриби біля хат не ростуть: у селі витоптано
		if (village)
			for (int x = x0; x < x0 + 16; x++)
				for (int z = z0; z < z0 + 16; z++) {
					int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
					for (int y = top - 3; y <= top + 1; y++) {
						m.set(x, y, z);
						if (l.getBlockState(m).is(net.mcreator.mythologyolenchik.init.MythologyOlenchikModBlocks.FOREST_MUSHROOM.get()))
							put(l, m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
					}
				}
		Set<Long> seen = new HashSet<>();
		for (int x = x0; x < x0 + 16; x++)
			for (int z = z0; z < z0 + 16; z++) {
				int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				int g = scanFloor(l, x, z);
				for (int y = g + 1; y < top; y++) {
					m.set(x, y, z);
					if (seen.contains(m.asLong()) || !woody(l.getBlockState(m)))
						continue;
					BlockPos start = m.immutable();
					if (built(l, start)) {
						if(village && yardDebris(vil,start,l.getBlockState(start)))
							fell(l,start,p->built(l,p)&&!yardDebris(vil,p,l.getBlockState(p),true));
						else if (village && !structure(l, start)) {
							// у межах ділянки: пеньок (без крони) чи колода в повітрі, що не торкається жодної будови, — сміття
							Set<Long> junk = component(l, start);
							seen.addAll(junk);
							if (debris(l, junk))
								fell(l, start, p -> structure(l, p));
						}
						continue;
					}
					Set<Long> comp = component(l, start);
					seen.addAll(comp);
					boolean stands = false;
					for (long c : comp)
						if (rooted(l, BlockPos.of(c))) {
							stands = true;
							break;
						}
					// мангри стоять корінням у воді — їх не чіпаємо
					if (!stands && !touchesBuilt(l, comp) && !l.getBlockState(start).is(Blocks.MANGROVE_LOG) && !l.getBlockState(start).is(Blocks.MANGROVE_ROOTS)) {
						fell(l, start);
						continue;
					}
					// у селі: пеньок, зрізаний стовбур, гриб без шапки — рубається, хоч би й стояв під чужою кроною (темнодубовий ліс)
					if (village && topped(l, comp) && !touchesBuilt(l, comp)) {
						fell(l, start);
						continue;
					}
					if (comp.size() < 2 && crownAround(l, comp, 2) > 0)
						continue;
					if (crownAround(l, comp, 4) < Math.max(5, comp.size()) && !touchesBuilt(l, comp))
						fell(l, start);
				}
			}
		// трава, квіти, кущі, що висять у повітрі (під ними зрізали землю чи прибрали дошку) — геть
		for (int x = x0; x < x0 + 16; x++)
			for (int z = z0; z < z0 + 16; z++) {
				int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				for (int y = Math.max(l.getMinBuildHeight() + 1, top - 24); y <= top; y++) {
					m.set(x, y, z);
					BlockState s = l.getBlockState(m);
					if (!(s.getBlock() instanceof net.minecraft.world.level.block.BushBlock) || s.getBlock() instanceof net.minecraft.world.level.block.WaterlilyBlock)
						continue;
					BlockState below = l.getBlockState(m.below());
					boolean upperHalf = s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)
							&& s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER;
					if (upperHalf ? !below.is(s.getBlock()) : below.isAir() || !s.canSurvive(l, m))
						put(l, m, Blocks.AIR.defaultBlockState(), 2 | 16);
				}
			}
		// листя без стовбура
		Set<Long> held = new HashSet<>();
		ArrayDeque<long[]> q = new ArrayDeque<>();
		for (int x = x0 - 7; x < x0 + 23; x++)
			for (int z = z0 - 7; z < z0 + 23; z++) {
				int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				int g = scanFloor(l, x, z);
				for (int y = g - 1; y < top; y++) {
					m.set(x, y, z);
					BlockState ws = l.getBlockState(m);
					if (woody(ws) && rooted(l, m)) {
						held.add(m.asLong());
						q.add(new long[] {m.asLong(), 0, kind(ws)});
					}
				}
			}
		while (!q.isEmpty()) {
			long[] e = q.poll();
			if (e[1] >= 6)
				continue;
			BlockPos p = BlockPos.of(e[0]);
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				long k = n.asLong();
				if (held.contains(k) || !l.isLoaded(n))
					continue;
				BlockState ns = l.getBlockState(n);
				if (woody(ns) && woody(l.getBlockState(p))) {
					// гілка, що росте зі стовбура (вишня, акація, темний дуб): її листя — не обрубок
					held.add(k);
					q.add(new long[] {k, 0, kind(ns)});
					continue;
				}
				if (!crown(ns) && !(village && ns.is(BlockTags.LEAVES)))
					continue;
				if (kind(ns) != e[2])
					continue;
				held.add(k);
				q.add(new long[] {k, e[1] + 1, e[2]});
			}
		}
		for (int x = x0; x < x0 + 16; x++)
			for (int z = z0; z < z0 + 16; z++) {
				int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
				int g = scanFloor(l, x, z);
				for (int y = g + 1; y < top; y++) {
					m.set(x, y, z);
					BlockState s = l.getBlockState(m);
					if (held.contains(m.asLong()))
						continue;
					if (leaf(s) || (s.is(Blocks.VINE) || s.is(Blocks.BEE_NEST) || s.is(Blocks.COCOA) || s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)) && !built(l, m))
						put(l, m, Blocks.AIR.defaultBlockState(), 2);
					else if (village && s.is(BlockTags.LEAVES) && !touchesHeld(l, m, held))
						put(l, m, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}

	/**
	 * Обрубок: дерево, якому зрізали верх (до його колод майже не торкається листя), чи гриб без шапки. Чужа крона над
	 * ним (густий темнодубовий ліс) не рахується — лише та, що торкається цих колод.
	 */
	private static boolean topped(ServerLevel l, Set<Long> comp) {
		int top = Integer.MIN_VALUE, k = 2;
		BlockPos tip = null;
		for (long c : comp) {
			BlockPos p = BlockPos.of(c);
			if (p.getY() > top) {
				top = p.getY();
				tip = p;
				k = kind(l.getBlockState(p));
			}
		}
		if (tip == null)
			return false;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		if (k == 1) {
			// шапка гриба — над ніжкою й довкола верху
			int caps = 0;
			for (int dx = -3; dx <= 3; dx++)
				for (int dy = -2; dy <= 2; dy++)
					for (int dz = -3; dz <= 3; dz++) {
						BlockState s = l.getBlockState(m.set(tip.getX() + dx, tip.getY() + dy, tip.getZ() + dz));
						if ((s.is(Blocks.BROWN_MUSHROOM_BLOCK) || s.is(Blocks.RED_MUSHROOM_BLOCK)) && ++caps >= 6)
							return false;
					}
			return true;
		}
		int touching = 0;
		for (long c : comp) {
			BlockPos p = BlockPos.of(c);
			for (Direction d : Direction.values()) {
				BlockState s = l.getBlockState(m.setWithOffset(p, d));
				if (leaf(s) && ++touching >= 3)
					return false;
			}
		}
		return true;
	}

	/** Чи колоди торкаються чогось збудованого (дошки, паркан, сходинки, дах, бруківка). */
	private static boolean touchesBuilt(ServerLevel l, Set<Long> comp) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (long c : comp)
			for (Direction d : Direction.values()) {
				BlockState s = l.getBlockState(m.setWithOffset(BlockPos.of(c), d));
				if (!(s.isAir() || woody(s) || crown(s) || Roads.plant(s) || Builder.natural(s) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND)))
					return true;
			}
		return false;
	}

	/** Колоди в межах ділянки, що не торкаються жодної будови й висять у повітрі або стоять голим пеньком. */
	private static boolean debris(ServerLevel l, Set<Long> comp) {
		if (comp.isEmpty() || comp.size() > 40)
			return false;
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		boolean supported = false, upright = true;
		for (long c : comp) {
			BlockPos p = BlockPos.of(c);
			for (Direction d : Direction.values()) {
				BlockState s = l.getBlockState(m.setWithOffset(p, d));
				if (s.isAir() || woody(s) || crown(s) || Roads.plant(s) || s.is(Blocks.SNOW))
					continue;
				if (d == Direction.DOWN && (Builder.natural(s) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND))) {
					supported = true;
					continue;
				}
				// торкається будь-чого збудованого (дошки, паркан, сходинки, дах) — частина будови, не чіпати
				if (!Builder.natural(s) || s.is(BlockTags.LOGS))
					return false;
			}
			BlockState here = l.getBlockState(p);
			if (here.hasProperty(BlockStateProperties.AXIS) && here.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y)
				upright = false;
		}
		// у повітрі (нічим не підперта) — сміття; на землі — лише голий вертикальний пеньок (лежачі колоди — дрова)
		return !supported || upright && topped(l, comp);
	}

	/** Крижані шпилі (бурульки льодових полів) у селі — розібрати до землі. */
	private static void iceSpikes(ServerLevel l, ChunkPos cp) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = cp.getMinBlockX(); x <= cp.getMaxBlockX(); x++)
			for (int z = cp.getMinBlockZ(); z <= cp.getMaxBlockZ(); z++) {
				int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
				for (int y = top; y > top - 3; y--) {
					BlockState s = l.getBlockState(m.set(x, y, z));
					if (spikeIce(s)) {
						meltSpike(l, m.immutable());
						break;
					}
					if (!s.isAir() && !s.is(Blocks.SNOW))
						break;
				}
			}
	}

	static boolean spikeIce(BlockState s) {
		return s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE);
	}

	/** Природна висота землі в колонці (з генератора: без шпилів, дерев і наших перебудов). */
	static int naturalGround(ServerLevel l, int x, int z) {
		return l.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, l, l.getChunkSource().randomState()) - 1;
	}

	/**
	 * Крижаний шпиль: прибрати лише те, що стирчить над природною землею (уся зв'язана брила, а не зріз по колонці), а
	 * основу, що сидить у землі, лишити й прикрити снігом — без ям на місці шпиля. Повертає, скільки льоду прибрано.
	 */
	static int meltSpike(ServerLevel l, BlockPos start) {
		if (!spikeIce(l.getBlockState(start)))
			return 0;
		Map<Long, Integer> ground = new HashMap<>();
		Set<Long> seen = new HashSet<>(), opened = new HashSet<>();
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		q.add(start);
		seen.add(start.asLong());
		int removed = 0;
		while (!q.isEmpty() && seen.size() < 4000) {
			BlockPos p = q.poll();
			if (Math.abs(p.getX() - start.getX()) > 14 || Math.abs(p.getZ() - start.getZ()) > 14)
				continue;
			int g = ground.computeIfAbsent(ChunkPos.asLong(p.getX(), p.getZ()), k -> naturalGround(l, p.getX(), p.getZ()));
			if (p.getY() <= g)
				continue; // основа в землі — лишається (і далі вниз не йдемо)
			put(l, p, Blocks.AIR.defaultBlockState(), 2);
			removed++;
			opened.add(ChunkPos.asLong(p.getX(), p.getZ()));
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				if (seen.add(n.asLong()) && l.isLoaded(n) && spikeIce(l.getBlockState(n)))
					q.add(n);
			}
		}
		// де лід прибрано — верх основи (лід на рівні землі) стає снігом, а ямку (якщо колона стояла нижче землі) — засипати
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (long k : opened) {
			int x = ChunkPos.getX(k), z = ChunkPos.getZ(k), g = ground.get(k);
			for (int y = g; y > g - 4; y--) {
				BlockState s = l.getBlockState(m.set(x, y, z));
				if (s.isAir() || spikeIce(s))
					put(l, m, y == g ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.PACKED_ICE.defaultBlockState(), 2);
				else
					break;
			}
		}
		return removed;
	}

	/** Захист ділянки не повинен зберігати дикі стовбури на вільному подвір'ї. Сад і конструктивне дерево лишаються. */
	private static boolean yardDebris(Settlement village,BlockPos pos,BlockState state) {
		return yardDebris(village,pos,state,false);
	}
	private static boolean yardDebris(Settlement village,BlockPos pos,BlockState state,boolean branch) {
		if(!state.is(BlockTags.LOGS))return false;
		if(!branch&&state.hasProperty(BlockStateProperties.AXIS)&&state.getValue(BlockStateProperties.AXIS)!=Direction.Axis.Y)return false;
		for(SettlementData.Building b:village.buildings) {
			if(!Village.isHouse(b.type())||!b.box().isInside(pos))continue;
			int dx=pos.getX()-b.origin().getX(),dz=pos.getZ()-b.origin().getZ();
			int x=switch(b.facing()){case EAST->dz;case SOUTH->-dx;case WEST->-dz;default->dx;};
			int z=switch(b.facing()){case EAST->-dx;case SOUTH->-dz;case WEST->dx;default->dz;};
			if(x>=b.hx()-2&&x<=b.hx()+b.w()+1&&z>=b.hz()-2&&z<=b.hz()+b.d()+1)return false;
			int door=b.hx()+Buildings.doorX(b,village.culture);
			int frontTree=door<b.pw()/2?b.pw()-3:2;
			if(village.culture.ukrainian&&b.type()!=BuildingType.PUSTKA&&b.hz()>=5&&x==frontTree&&z==2)return false;
			if(b.garden()&&x==b.pw()-3&&z==b.pd()-2)return false;
			return x>0&&x<b.pw()-1&&z>0&&z<b.pd()-1;
		}
		return false;
	}

	/** Майдан не є лісом: захист усієї його ділянки раніше зберігав навіть природні пеньки над ятками. */
	private static void clearSquareTrees(ServerLevel level,ChunkPos chunk,Settlement village) {
		if(village.find(BuildingType.SQUARE)<0)return;
		int radius=SettlementStructure.SQUARE_R;
		BlockPos center=village.square().below();
		BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
		for(int x=Math.max(chunk.getMinBlockX(),center.getX()-radius);x<=Math.min(chunk.getMaxBlockX(),center.getX()+radius);x++)
			for(int z=Math.max(chunk.getMinBlockZ(),center.getZ()-radius);z<=Math.min(chunk.getMaxBlockZ(),center.getZ()+radius);z++) {
				int top=level.getHeight(Heightmap.Types.WORLD_SURFACE,x,z);
				for(int y=center.getY()+1;y<top;y++) {
					BlockState state=level.getBlockState(pos.set(x,y,z));
					// Дерев'яний зруб криниці — єдині колоди у кресленні майдану.
					boolean well=y==center.getY()+1 && Math.abs(x-center.getX())<=1 && Math.abs(z-center.getZ())<=1;
					if (((woody(state) && !well) || crown(state)) && !Inns.protects(SettlementData.get(level), pos))
						put(level, pos, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}

	/**
	 * Вулиці від майдану: дерева виростають уже після того, як вулицю прокладено (і там, де вона здіймається схилом
	 * чи сходами, — просто на траві посеред неї). Будь-яке природне дерево, чий стовбур стоїть на вулиці чи за 2 блоки
	 * від неї, рубається цілком; природна крона над вулицею (до висоти воза) — геть.
	 */
	private static void clearStreetTrees(ServerLevel level, ChunkPos chunk, Settlement village) {
		int[] st = village.extra.getIntArray("Streets");
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = 0; i + 3 < st.length; i += 4) {
			int ax = st[i] - 2, az = st[i + 1] - 2, bx = st[i + 2] + 2, bz = st[i + 3] + 2;
			for (int x = Math.max(chunk.getMinBlockX(), ax); x <= Math.min(chunk.getMaxBlockX(), bx); x++)
				for (int z = Math.max(chunk.getMinBlockZ(), az); z <= Math.min(chunk.getMaxBlockZ(), bz); z++) {
					boolean onStreet = x >= ax + 2 && x <= bx - 2 && z >= az + 2 && z <= bz - 2;
					int g = scanFloor(level, x, z);
					for (int y = g + 1; y <= g + 4; y++) {
						BlockState s = level.getBlockState(pos.set(x, y, z));
						if (woody(s)) {
							BlockPos p = pos.immutable();
							// на ділянці (зруб, садок) — не чіпати; решту дерева рубати, крім колод самих будов і чужих споруд
							if (!inPlot(village, p))
								fell(level, p, q -> inPlot(village, q) || structure(level, q));
							break;
						}
					}
					if (onStreet)
						for (int y = g + 1; y <= g + 6; y++) {
							BlockState s = level.getBlockState(pos.set(x, y, z));
							if (s.is(BlockTags.LEAVES) && !leaf(s))
								put(level, pos, Blocks.AIR.defaultBlockState(), 2);
						}
				}
		}
	}

	private static boolean inPlot(Settlement village, BlockPos p) {
		for (SettlementData.Building b : village.buildings)
			if (b.type() != BuildingType.SQUARE && b.box().isInside(p))
				return true;
		return false;
	}

	/** Для крони потрібна висота ґрунту під будівлями, а не верх даху чи ятки. */
	private static int scanFloor(ServerLevel l, int x, int z) {
		int top = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top, z);
		for (int y = top; y >= Math.max(l.getMinBuildHeight(), top - 96); y--) {
			BlockState state = l.getBlockState(p.setY(y));
			if (state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(BlockTags.BASE_STONE_OVERWORLD)
					|| state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY) || state.is(Blocks.FARMLAND) || state.is(Blocks.DIRT_PATH))
				return y;
		}
		return Math.max(l.getMinBuildHeight(), top - 96);
	}

	private static boolean structuralTrunk(ServerLevel l, BlockPos p) {
		Settlement settlement = SettlementData.get(l).near(p, 24);
		if (settlement == null) return false;
		for (SettlementData.Building b : settlement.buildings) {
			BlockPos a = b.local(b.hx()-1, 0, b.hz()-1), z = b.local(b.hx()+b.w(), 0, b.hz()+b.d());
			if (p.getX() >= Math.min(a.getX(),z.getX()) && p.getX() <= Math.max(a.getX(),z.getX())
					&& p.getZ() >= Math.min(a.getZ(),z.getZ()) && p.getZ() <= Math.max(a.getZ(),z.getZ()))
				return true;
		}
		return false;
	}

	/** Колода будинку чи дрова не підтримують крону; потрібен вертикальний стовбур, що доходить до ґрунту. */
	private static boolean rooted(ServerLevel l, BlockPos p) {
		if (structuralTrunk(l, p)) return false;
		BlockState state = l.getBlockState(p);
		if (state.hasProperty(BlockStateProperties.AXIS) && state.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y)
			return false;
		BlockPos.MutableBlockPos q = p.mutable();
		for (int y = p.getY(); y >= Math.max(l.getMinBuildHeight(), p.getY() - 64); y--) {
			BlockState s = l.getBlockState(q.setY(y));
			if (woody(s))
				continue;
			return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY) || s.is(Blocks.MUD) || s.is(BlockTags.BASE_STONE_OVERWORLD)
					|| s.is(BlockTags.TERRACOTTA) || s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH);
		}
		return false;
	}

	private static boolean touchesHeld(ServerLevel l, BlockPos p, Set<Long> held) {
		for (Direction d : Direction.values())
			if (held.contains(p.relative(d).asLong()))
				return true;
		return false;
	}

	/**
	 * Крони над дорогою (стежка, гравій, натоптана земля): дикі дерева, що звисають над шляхом, рубаються цілком; садове
	 * листя над вулицею обрізається.
	 */
	private static void overRoad(ServerLevel l, int x0, int z0) {
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int x = x0; x < x0 + 16; x++)
			for (int z = z0; z < z0 + 16; z++) {
				int g = ground(l, x, z);
				BlockState gs = l.getBlockState(m.set(x, g, z));
				if (!gs.is(Blocks.DIRT_PATH) && !gs.is(Blocks.GRAVEL))
					continue;
				for (int y = g + 1; y <= g + 10; y++) {
					BlockState s = l.getBlockState(m.setY(y));
					if (!s.is(BlockTags.LEAVES))
						continue;
					if (!leaf(s)) {
						put(l, m, Blocks.AIR.defaultBlockState(), 2);
						continue;
					}
					BlockPos log = owner(l, m.immutable());
					if (log == null || fell(l, log) == 0)
						put(l, m, Blocks.AIR.defaultBlockState(), 2);
				}
			}
	}

	/** Колода, що тримає цей лист (до 6 кроків листям); null — нема. */
	@javax.annotation.Nullable
	static BlockPos owner(ServerLevel l, BlockPos leaf) {
		ArrayDeque<long[]> q = new ArrayDeque<>();
		Set<Long> seen = new HashSet<>();
		q.add(new long[] {leaf.asLong(), 0});
		seen.add(leaf.asLong());
		while (!q.isEmpty()) {
			long[] e = q.poll();
			BlockPos p = BlockPos.of(e[0]);
			for (Direction d : Direction.values()) {
				BlockPos n = p.relative(d);
				if (!seen.add(n.asLong()) || !l.isLoaded(n))
					continue;
				BlockState s = l.getBlockState(n);
				if (woody(s))
					return n;
				if (e[1] < 6 && crown(s))
					q.add(new long[] {n.asLong(), e[1] + 1});
			}
		}
		return null;
	}

	private static Set<Long> component(ServerLevel l, BlockPos start) {
		Set<Long> comp = new HashSet<>(), seen = new HashSet<>();
		ArrayDeque<BlockPos> q = new ArrayDeque<>();
		q.add(start);
		while (!q.isEmpty() && comp.size() < 420) {
			BlockPos p = q.poll();
			if (!seen.add(p.asLong()) || Math.abs(p.getX() - start.getX()) > 8 || Math.abs(p.getZ() - start.getZ()) > 8 || !l.isLoaded(p))
				continue;
			if (!woody(l.getBlockState(p)))
				continue;
			comp.add(p.asLong());
			for (int dx = -1; dx <= 1; dx++)
				for (int dy = -1; dy <= 1; dy++)
					for (int dz = -1; dz <= 1; dz++)
						if (dx != 0 || dy != 0 || dz != 0)
							q.add(p.offset(dx, dy, dz));
		}
		return comp;
	}

	/** Скільки блоків крони в межах r від колод (рахуємо до 400). */
	private static int crownAround(ServerLevel l, Set<Long> comp, int r) {
		Set<Long> counted = new HashSet<>();
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (long c : comp) {
			BlockPos p = BlockPos.of(c);
			for (int dx = -r; dx <= r; dx++)
				for (int dy = -1; dy <= r; dy++)
					for (int dz = -r; dz <= r; dz++) {
						m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz);
						if (counted.contains(m.asLong()))
							continue;
						if (l.isLoaded(m) && crown(l.getBlockState(m))) {
							counted.add(m.asLong());
							if (counted.size() >= 400)
								return counted.size();
						}
					}
		}
		return counted.size();
	}
}
