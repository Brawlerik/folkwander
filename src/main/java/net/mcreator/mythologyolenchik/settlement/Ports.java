package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Порти: приморське селище (берег — справжнє море, не закрите озеро) отримує дерев'яну пристань — палі з колод, настил
 * на три дошки, Т-подібна голова з тумбами, ліхтарями й бочками, сходи на берег і стежка до села. Біля голови — місце
 * причалу корабля. Між портами одного моря заздалегідь (у фоні) прокладаються морські шляхи по глибокій воді.
 */
final class Ports {
	static final String KEY = "Ports", ROUTES = "SeaRoutes", TRIED = "PortTried", ROUTE_TRIED = "SeaTried";
	/** Найбільша відстань між портами, які з'єднують шляхом. */
	static final int MAX_ROUTE = 2600;
	private static final int GRID = 8;
	private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "olenchik-sea");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	@Nullable
	private static Future<int[]> job;
	private static String jobKey = "";
	@Nullable
	private static SettlementData jobData;

	private Ports() {
	}

	static ListTag ports(SettlementData data) {
		if (!data.global.contains(KEY, Tag.TAG_LIST))
			data.global.put(KEY, new ListTag());
		return data.global.getList(KEY, Tag.TAG_COMPOUND);
	}

	static ListTag routes(SettlementData data) {
		if (!data.global.contains(ROUTES, Tag.TAG_LIST))
			data.global.put(ROUTES, new ListTag());
		return data.global.getList(ROUTES, Tag.TAG_COMPOUND);
	}

	@Nullable
	static CompoundTag port(SettlementData data, int sid) {
		for (Tag t : ports(data))
			if (((CompoundTag) t).getInt("S") == sid)
				return (CompoundTag) t;
		return null;
	}

	@Nullable
	static CompoundTag route(SettlementData data, String key) {
		for (Tag t : routes(data))
			if (((CompoundTag) t).getString("K").equals(key))
				return (CompoundTag) t;
		return null;
	}

	static String name(SettlementData data, int sid) {
		Settlement s = data.byId(sid);
		return s == null ? "далекий порт" : s.name;
	}

	static BlockPos pos(CompoundTag p, String k) {
		return BlockPos.of(p.getLong(k));
	}

	static Direction dir(CompoundTag p) {
		return Direction.from2DDataValue(p.getInt("D"));
	}

	/** Напрямок носа корабля біля причалу (уздовж берега). */
	static Direction berthFacing(CompoundTag p) {
		return dir(p).getClockWise();
	}

	// ------------------------------------------------------------------ щосекунди

	static void tick(ServerLevel l, SettlementData data) {
		if (l.getGameTime() % 40 != 7)
			return;
		search(l, data);
		build(l, data);
		plan(l, data);
	}

	// ------------------------------------------------------------------ де стати пристані

	/** Одне селище за раз, лише коли довкола нього вже завантажено місцевість (гравець поруч) — живі блоки, без генерації. */
	private static void search(ServerLevel l, SettlementData data) {
		CompoundTag tried = data.global.getCompound(TRIED);
		for (Settlement s : data.all()) {
			if (s.inn() || tried.getInt("s" + s.id) < 0 || port(data, s.id) != null)
				continue;
			if (l.getNearestPlayer(s.center.getX() + 0.5, s.center.getY(), s.center.getZ() + 0.5, 128, false) == null)
				continue;
			int[] res = new int[1];
			CompoundTag p = find(l, s, res);
			if (p != null) {
				ports(data).add(p);
				tried.putInt("s" + s.id, -1);
				net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.info("[olenchik sea] port for {} at {}", s.name, pos(p, "B"));
			} else if (res[0] == 0 || tried.getInt("s" + s.id) > 200)
				tried.putInt("s" + s.id, -1); // моря поруч нема
			else
				tried.putInt("s" + s.id, tried.getInt("s" + s.id) + 1); // ще не все завантажено
			data.global.put(TRIED, tried);
			data.changed();
			return;
		}
	}

	@Nullable
	private static LevelChunk chunk(ServerLevel l, int x, int z) {
		return l.getChunkSource().getChunkNow(x >> 4, z >> 4);
	}

	/** {верх, дно}: верхній блок колонки й дно під водою; null — не завантажено. */
	@Nullable
	private static int[] column(ServerLevel l, int x, int z) {
		LevelChunk c = chunk(l, x, z);
		if (c == null)
			return null;
		return new int[] {c.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15), c.getHeight(Heightmap.Types.OCEAN_FLOOR, x & 15, z & 15)};
	}

	/** Море тут: поверхня — вода на рівні моря, глибина не менша за depth; null — не завантажено. */
	@Nullable
	static Boolean sea(ServerLevel l, int x, int z, int w, int depth) {
		int[] c = column(l, x, z);
		if (c == null)
			return null;
		if (c[0] != w || !l.getFluidState(new BlockPos(x, w, z)).is(FluidTags.WATER))
			return false;
		return w - c[1] >= depth;
	}

	@Nullable
	private static CompoundTag find(ServerLevel l, Settlement s, int[] unloaded) {
		int w = l.getSeaLevel() - 1;
		CompoundTag best = null;
		double bestScore = 1e9;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			Direction side = d.getClockWise();
			for (int off = -16; off <= 16; off += 4) {
				int x0 = s.center.getX() + side.getStepX() * off, z0 = s.center.getZ() + side.getStepZ() * off;
				int lastDry = -1;
				for (int t = 4; t <= s.radius + 70; t++) {
					int x = x0 + d.getStepX() * t, z = z0 + d.getStepZ() * t;
					int[] c = column(l, x, z);
					if (c == null) {
						unloaded[0] = 1;
						break;
					}
					boolean water = c[0] == w && l.getFluidState(new BlockPos(x, w, z)).is(FluidTags.WATER);
					if (!water) {
						lastDry = c[1] >= w && c[1] <= w + 3 ? t : -1;
						if (c[1] < w)
							break;
						continue;
					}
					if (lastDry != t - 1)
						break;
					BlockPos root = new BlockPos(x0 + d.getStepX() * lastDry, w, z0 + d.getStepZ() * lastDry);
					CompoundTag p = pier(l, s, root, d, w, unloaded);
					if (p != null) {
						double score = p.getInt("L") + Math.abs(off) * 0.4 + t * 0.05;
						if (score < bestScore) {
							bestScore = score;
							best = p;
						}
					}
					break;
				}
			}
		}
		return best;
	}

	/** Від сухого берега root у напрямку d: де настил дійде до глибини, і чи вміщається там корабель і підхід до нього. */
	@Nullable
	private static CompoundTag pier(ServerLevel l, Settlement s, BlockPos root, Direction d, int w, int[] unloaded) {
		int len = -1;
		for (int t = 1; t <= 26; t++) {
			Boolean deep = sea(l, root.getX() + d.getStepX() * t, root.getZ() + d.getStepZ() * t, w, 4);
			if (deep == null) {
				unloaded[0] = 1;
				return null;
			}
			int[] c = column(l, root.getX() + d.getStepX() * t, root.getZ() + d.getStepZ() * t);
			if (c[0] != w)
				return null; // острівець чи скеля на дорозі
			if (deep && t >= 3) {
				len = t;
				break;
			}
		}
		if (len < 0)
			return null;
		BlockPos end = root.relative(d, len), berth = end.relative(d, 3);
		Direction f = d.getClockWise();
		if (!l.getBiome(berth).is(BiomeTags.IS_OCEAN))
			return null; // озеро чи болото, а не море
		// місце корабля: 7 у ширину, 23 у довжину — глибоко
		for (int a = -2; a <= 3; a++)
			for (int b = -10; b <= 11; b++) {
				BlockPos q = berth.relative(d, a).relative(f, b);
				Boolean ok = sea(l, q.getX(), q.getZ(), w, 3);
				if (ok == null) {
					unloaded[0] = 1;
					return null;
				}
				if (!ok)
					return null;
			}
		// підхід і відхід уздовж берега та відкрите море попереду
		BlockPos out = berth.relative(d, 10), qIn = out.relative(f, -20), qOut = out.relative(f, 20);
		List<BlockPos> check = new ArrayList<>();
		for (int k = 0; k <= 48; k += 4)
			check.add(berth.relative(d, k));
		for (int k = -20; k <= 20; k += 4)
			check.add(out.relative(f, k));
		for (int k = 0; k <= 10; k += 2) {
			check.add(berth.relative(f, -20 + 2 * k).relative(d, k));
			check.add(berth.relative(f, 20 - 2 * k).relative(d, k));
		}
		for (BlockPos q : check) {
			Boolean ok = sea(l, q.getX(), q.getZ(), w, 3);
			if (ok == null) {
				unloaded[0] = 1;
				return null;
			}
			if (!ok)
				return null;
		}
		CompoundTag p = new CompoundTag();
		p.putInt("S", s.id);
		p.putInt("D", d.get2DDataValue());
		p.putLong("Root", root.asLong());
		p.putLong("E", end.asLong());
		p.putInt("L", len);
		p.putLong("B", berth.asLong());
		p.putLong("O", out.asLong());
		p.putLong("Q", qIn.asLong());
		p.putLong("R", qOut.asLong());
		p.putInt("W", w);
		p.putBoolean("Built", false);
		return p;
	}

	// ------------------------------------------------------------------ пристань

	private static void build(ServerLevel l, SettlementData data) {
		for (Tag t : ports(data)) {
			CompoundTag p = (CompoundTag) t;
			if (p.getBoolean("Built"))
				continue;
			BlockPos root = pos(p, "Root"), end = pos(p, "E");
			Vec3 mid = new Vec3((root.getX() + end.getX()) / 2.0 + 0.5, p.getInt("W") + 2, (root.getZ() + end.getZ()) / 2.0 + 0.5);
			if (!loaded(l, root, 14) || !loaded(l, end, 6) || !Ships.unseen(l, mid, 40))
				continue;
			buildPier(l, p);
			p.putBoolean("Built", true);
			data.changed();
			return;
		}
	}

	static boolean loaded(ServerLevel l, BlockPos c, int r) {
		for (int dx = -r; dx <= r; dx += Math.max(1, r))
			for (int dz = -r; dz <= r; dz += Math.max(1, r))
				if (!l.isPositionEntityTicking(c.offset(dx, 0, dz)))
					return false;
		return true;
	}

	private static final int FLAGS = Block.UPDATE_CLIENTS;

	private static void set(ServerLevel l, BlockPos p, BlockState s) {
		BlockState cur = l.getBlockState(p);
		if (cur.getDestroySpeed(l, p) < 0 || l.getBlockEntity(p) != null && !(s.getBlock() == Blocks.BARREL))
			return;
		l.setBlock(p, s, FLAGS);
	}

	/** Палі до дна, настил на три дошки, Т-голова з тумбами й ліхтарями, сходи на берег, стежка до села. */
	static void buildPier(ServerLevel l, CompoundTag p) {
		Direction d = dir(p), side = d.getClockWise();
		BlockPos root = pos(p, "Root");
		int w = p.getInt("W"), deck = w + 2, len = p.getInt("L");
		BlockState plank = Blocks.SPRUCE_PLANKS.defaultBlockState(), log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y),
				fence = Blocks.SPRUCE_FENCE.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
		List<BlockPos> fences = new ArrayList<>();
		for (int t = 1; t <= len; t++) {
			boolean head = t >= len - 2;
			int wide = head ? 3 : 1;
			for (int s = -wide; s <= wide; s++) {
				BlockPos c = root.relative(d, t).relative(side, s).atY(deck);
				set(l, c, plank);
				for (int y = 1; y <= 3; y++)
					if (!l.getBlockState(c.above(y)).isAir())
						set(l, c.above(y), air);
				// палі: по краях кожні три кроки і на кутах голови
				boolean pile = (Math.abs(s) == wide) && (t % 3 == 0 || t == len || t == len - 2 || t == 1);
				if (pile) {
					for (int y = deck - 1; y > deck - 40; y--) {
						BlockPos q = c.atY(y);
						BlockState st = l.getBlockState(q);
						if (!st.isAir() && st.getFluidState().isEmpty() && !st.canBeReplaced())
							break;
						set(l, q, log);
					}
					// тумба над палею
					if (t % 6 == 0 && !head || head && (t == len || t == len - 2) && Math.abs(s) == 3) {
						set(l, c.above(), fence);
						fences.add(c.above());
						if (t % 12 == 0 || head && t == len - 2)
							set(l, c.above(2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
					}
				}
			}
		}
		// бочки й ящик на голові пристані — товар чекає корабля
		BlockPos headMid = root.relative(d, len - 1).atY(deck + 1);
		set(l, headMid.relative(side, -3).relative(d, 0), Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		set(l, headMid.relative(side, -2).relative(d, -1), Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		set(l, headMid.relative(side, -3).relative(d, -1), Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, d));
		// сходи на берег
		int[] gc = column(l, root.getX(), root.getZ());
		int ground = gc != null ? gc[1] : w;
		for (int s = -1; s <= 1; s++) {
			BlockPos r = root.relative(side, s);
			if (ground < deck - 1) {
				set(l, r.atY(ground + 1), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d));
				for (int y = ground + 2; y <= ground + 3; y++)
					if (!l.getBlockState(r.atY(y)).isAir())
						set(l, r.atY(y), air);
			} else if (ground >= deck) {
				for (int y = deck + 1; y <= ground + 2; y++)
					set(l, r.relative(d, 1).atY(y), air);
				if (ground > deck)
					set(l, r.atY(ground), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d.getOpposite()));
			}
		}
		// стежка до села
		for (int k = 1; k <= 12; k++) {
			BlockPos c = root.relative(d, -k);
			int[] col = column(l, c.getX(), c.getZ());
			if (col == null)
				break;
			BlockPos top = c.atY(col[0]);
			if (l.getBlockState(top).is(Blocks.GRASS_BLOCK) || l.getBlockState(top).is(Blocks.DIRT)) {
				if (!l.getBlockState(top.above()).isAir() && l.getBlockState(top.above()).canBeReplaced())
					l.setBlock(top.above(), air, FLAGS);
				l.setBlock(top, Blocks.DIRT_PATH.defaultBlockState(), FLAGS);
			}
		}
		for (BlockPos f : fences)
			l.setBlock(f, Block.updateFromNeighbourShapes(l.getBlockState(f), l, f), FLAGS);
	}

	// ------------------------------------------------------------------ морські шляхи

	/** Пара портів без шляху — у фоні шукаємо шлях по глибокій воді (A* по сітці 8 блоків). */
	private static void plan(ServerLevel l, SettlementData data) {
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
				res = null;
			}
			job = null;
			String[] ab = jobKey.split(":");
			if (res != null && res.length >= 4) {
				CompoundTag r = new CompoundTag();
				r.putString("K", jobKey);
				r.putInt("A", Integer.parseInt(ab[0]));
				r.putInt("B", Integer.parseInt(ab[1]));
				r.put("P", new IntArrayTag(res));
				routes(data).add(r);
				Ships.routesChanged();
				net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.info("[olenchik sea] route {} — {} points", jobKey, res.length / 2);
			} else
				net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.info("[olenchik sea] no sea route {}", jobKey);
			data.changed();
			return;
		}
		ListTag tried = data.global.getList(ROUTE_TRIED, Tag.TAG_STRING);
		ListTag ps = ports(data);
		for (int i = 0; i < ps.size(); i++)
			for (int j = i + 1; j < ps.size(); j++) {
				CompoundTag a = ps.getCompound(i), b = ps.getCompound(j);
				int sa = Math.min(a.getInt("S"), b.getInt("S")), sb = Math.max(a.getInt("S"), b.getInt("S"));
				String key = sa + ":" + sb;
				if (tried.contains(StringTag.valueOf(key)))
					continue;
				tried.add(StringTag.valueOf(key));
				data.global.put(ROUTE_TRIED, tried);
				data.changed();
				CompoundTag pa = a.getInt("S") == sa ? a : b, pb = pa == a ? b : a;
				BlockPos oa = pos(pa, "O"), ob = pos(pb, "O");
				if (oa.distSqr(ob) > (double) MAX_ROUTE * MAX_ROUTE)
					continue;
				int m = 320;
				int x0 = Math.min(oa.getX(), ob.getX()) - m, z0 = Math.min(oa.getZ(), ob.getZ()) - m, x1 = Math.max(oa.getX(), ob.getX()) + m,
						z1 = Math.max(oa.getZ(), ob.getZ()) + m;
				RoadTerrain terrain = new RoadTerrain(l, x0, z0, x1, z1);
				BiomeSource biomes = l.getChunkSource().getGenerator().getBiomeSource();
				RandomState rs = l.getChunkSource().randomState();
				int sea = l.getSeaLevel();
				jobKey = key;
				jobData = data;
				job = EXEC.submit(() -> astar(terrain, biomes, rs, sea, oa, ob, x0, z0, x1, z1));
				return;
			}
	}

	private static long key(int gx, int gz) {
		return ((long) gx << 32) ^ (gz & 0xffffffffL);
	}

	/** Шлях від виходу з одного порту до входу в інший: лише глибока відкрита вода, подалі від мілин; згладжений. */
	@Nullable
	private static int[] astar(RoadTerrain t, BiomeSource biomes, RandomState rs, int sea, BlockPos a, BlockPos b, int x0, int z0, int x1, int z1) {
		Map<Long, Integer> depthCache = new HashMap<>();
		java.util.function.ToIntBiFunction<Integer, Integer> depth = (gx, gz) -> depthCache.computeIfAbsent(key(gx, gz), k -> {
			int x = gx * GRID, z = gz * GRID;
			if (x < x0 || x > x1 || z < z0 || z > z1)
				return -1;
			int[] c = t.guide(x, z);
			if (c[1] <= c[0] || c[1] < sea - 2)
				return -1;
			var biome = biomes.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(sea), QuartPos.fromBlock(z), rs.sampler());
			if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_BEACH)) // річками (хоч і широкими) кораблі не ходять
				return -1;
			return c[1] - c[0];
		});
		int ax = Math.floorDiv(a.getX(), GRID), az = Math.floorDiv(a.getZ(), GRID), bx = Math.floorDiv(b.getX(), GRID), bz = Math.floorDiv(b.getZ(), GRID);
		Map<Long, Double> g = new HashMap<>();
		Map<Long, Long> from = new HashMap<>();
		PriorityQueue<double[]> open = new PriorityQueue<>((p, q) -> Double.compare(p[0], q[0]));
		g.put(key(ax, az), 0.0);
		open.add(new double[] {Math.hypot(bx - ax, bz - az), ax, az});
		int expanded = 0;
		long goal = key(bx, bz);
		boolean found = false;
		while (!open.isEmpty()) {
			if (Thread.currentThread().isInterrupted())
				return null;
			double[] cur = open.poll();
			int cx = (int) cur[1], cz = (int) cur[2];
			long ck = key(cx, cz);
			double cg = g.get(ck);
			if (cur[0] - Math.hypot(bx - cx, bz - cz) * 1.0 > cg + 1e-6)
				continue;
			if (ck == goal || Math.abs(cx - bx) <= 1 && Math.abs(cz - bz) <= 1) {
				if (ck != goal)
					from.put(goal, ck);
				found = true;
				break;
			}
			if (++expanded > 260_000)
				return null;
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dz == 0)
						continue;
					int nx = cx + dx, nz = cz + dz;
					int dep = depth.applyAsInt(nx, nz);
					boolean nearEnd = Math.abs(nx - ax) + Math.abs(nz - az) <= 2 || Math.abs(nx - bx) + Math.abs(nz - bz) <= 2;
					if (dep < 3 && !nearEnd)
						continue;
					// не різати кут через сушу
					if (dx != 0 && dz != 0 && (depth.applyAsInt(cx + dx, cz) < 3 || depth.applyAsInt(cx, cz + dz) < 3) && !nearEnd)
						continue;
					double step = dx != 0 && dz != 0 ? 1.4142 : 1;
					double cost = step * (1 + (dep < 6 ? 1.5 : 0) + (dep < 9 ? 0.4 : 0));
					long nk = key(nx, nz);
					double ng = cg + cost;
					Double old = g.get(nk);
					if (old != null && old <= ng)
						continue;
					g.put(nk, ng);
					from.put(nk, ck);
					open.add(new double[] {ng + Math.hypot(bx - nx, bz - nz), nx, nz});
				}
		}
		if (!found)
			return null;
		List<int[]> cells = new ArrayList<>();
		for (Long k = goal; k != null; k = from.get(k)) {
			cells.add(0, new int[] {(int) (k >> 32), (int) (long) k});
			if (k == key(ax, az))
				break;
		}
		// натягнута нитка: прямі відрізки там, де вся вода глибока
		List<double[]> pts = new ArrayList<>();
		pts.add(new double[] {a.getX() + 0.5, a.getZ() + 0.5});
		int i = 0;
		while (i < cells.size() - 1) {
			int j = cells.size() - 1;
			while (j > i + 1 && !clear(depth, cells.get(i), cells.get(j)))
				j--;
			int[] c = cells.get(j);
			pts.add(new double[] {c[0] * GRID + GRID / 2.0, c[1] * GRID + GRID / 2.0});
			i = j;
		}
		pts.set(pts.size() - 1, new double[] {b.getX() + 0.5, b.getZ() + 0.5});
		// згладити кути (Чайкін), щоб корабель ішов дугою
		for (int it = 0; it < 2; it++) {
			List<double[]> sm = new ArrayList<>();
			sm.add(pts.get(0));
			for (int k = 0; k < pts.size() - 1; k++) {
				double[] p = pts.get(k), q = pts.get(k + 1);
				sm.add(new double[] {p[0] * 0.75 + q[0] * 0.25, p[1] * 0.75 + q[1] * 0.25});
				sm.add(new double[] {p[0] * 0.25 + q[0] * 0.75, p[1] * 0.25 + q[1] * 0.75});
			}
			sm.add(pts.get(pts.size() - 1));
			pts = sm;
		}
		int[] out = new int[pts.size() * 2];
		for (int k = 0; k < pts.size(); k++) {
			out[k * 2] = (int) Math.floor(pts.get(k)[0]);
			out[k * 2 + 1] = (int) Math.floor(pts.get(k)[1]);
		}
		return out;
	}

	private static boolean clear(java.util.function.ToIntBiFunction<Integer, Integer> depth, int[] p, int[] q) {
		int n = Math.max(Math.abs(q[0] - p[0]), Math.abs(q[1] - p[1])) * 2;
		for (int k = 1; k < n; k++) {
			double f = (double) k / n;
			int gx = (int) Math.round(p[0] + (q[0] - p[0]) * f), gz = (int) Math.round(p[1] + (q[1] - p[1]) * f);
			if (depth.applyAsInt(gx, gz) < 4)
				return false;
		}
		return true;
	}

	// ------------------------------------------------------------------ перевірка

	static String debug(ServerPlayer sp) {
		SettlementData data = SettlementData.get(sp.serverLevel());
		StringBuilder b = new StringBuilder("§6Порти:");
		ListTag ps = ports(data);
		if (ps.isEmpty())
			b.append(" §7жодного (порт з'являється, коли гравець біля приморського селища з морем — не озером)");
		for (Tag t : ps) {
			CompoundTag p = (CompoundTag) t;
			BlockPos root = pos(p, "Root");
			b.append("\n§e ").append(name(data, p.getInt("S"))).append("§7 — пристань ").append(root.getX()).append(" ").append(root.getZ()).append(", довжина ").append(p.getInt("L"))
					.append(p.getBoolean("Built") ? ", збудована" : ", ще не збудована").append(", ").append((int) Math.sqrt(root.distSqr(sp.blockPosition()))).append(" бл.");
		}
		b.append("\n§6Морські шляхи:");
		for (Tag t : routes(data)) {
			CompoundTag r = (CompoundTag) t;
			b.append("\n§e ").append(name(data, r.getInt("A"))).append(" — ").append(name(data, r.getInt("B"))).append("§7, точок ").append(r.getIntArray("P").length / 2);
		}
		if (job != null && !job.isDone())
			b.append("\n§7 (прокладається шлях ").append(jobKey).append(")");
		return b.toString();
	}

	/** Для перевірки: шукати порт біля найближчого селища зараз і одразу збудувати пристань. */
	static String forceNear(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement best = null;
		for (Settlement s : data.all())
			if (!s.inn() && (best == null || s.center.distSqr(sp.blockPosition()) < best.center.distSqr(sp.blockPosition())))
				best = s;
		if (best == null)
			return "§cПоруч нема селища.";
		CompoundTag p = port(data, best.id);
		if (p == null) {
			int[] res = new int[1];
			p = find(l, best, res);
			if (p == null)
				return "§c" + best.name + ": моря поруч нема" + (res[0] != 0 ? " (або ще не все завантажено — підійди ближче до берега)" : "") + ".";
			ports(data).add(p);
		}
		if (!p.getBoolean("Built")) {
			buildPier(l, p);
			p.putBoolean("Built", true);
		}
		data.changed();
		BlockPos root = pos(p, "Root");
		return "§aПорт " + best.name + ": пристань від " + root.getX() + " " + root.getY() + " " + root.getZ() + " на " + dir(p).getName() + ", довжина " + p.getInt("L") + ".";
	}
}
