package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/** Незмінний знімок завантажених висот; фонова задача ніколи не читає живі чанки. */
final class RoadTerrain {
	private static final Map<RandomState, Map<Long, int[]>> CACHES = new WeakHashMap<>();
	private final Map<Long, int[]> loaded = new HashMap<>();
	private final Map<Long, int[]> generated;
	private final ChunkGenerator generator;
	private final RandomState random;
	private final LevelHeightAccessor height;
	private final int sea;
	private final DensityFunction guide;
	private final int minY, maxY;

	RoadTerrain(ChunkGenerator generator, RandomState random, LevelHeightAccessor height) {
		this.generator = generator;
		this.random = random;
		this.height = height;
		sea = generator.getSeaLevel();
		generated = CACHES.computeIfAbsent(random, k -> new ConcurrentHashMap<>());
		if (generated.size() > 100_000)
			generated.clear();
		if (generator instanceof NoiseBasedChunkGenerator noise) {
			guide = random.router().initialDensityWithoutJaggedness();
			minY = noise.generatorSettings().value().noiseSettings().minY();
			maxY = minY + noise.generatorSettings().value().noiseSettings().height();
		} else {
			guide = null;
			minY = height.getMinBuildHeight();
			maxY = height.getMaxBuildHeight();
		}
	}

	RoadTerrain(ServerLevel l, int x0, int z0, int x1, int z1) {
		this(l.getChunkSource().getGenerator(), l.getChunkSource().randomState(), LevelHeightAccessor.create(l.getMinBuildHeight(), l.getHeight()));
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int cx = x0 >> 4; cx <= x1 >> 4; cx++)
			for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
				LevelChunk chunk = l.getChunkSource().getChunkNow(cx, cz);
				if (chunk == null)
					continue;
				for (int dx = 0; dx < 16; dx += 4)
					for (int dz = 0; dz < 16; dz += 4) {
						int x = (cx << 4) + dx, z = (cz << 4) + dz;
						int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, dx, dz);
						int ground = top, water = Integer.MIN_VALUE;
						boolean spike = false;
						for (int y = top; y >= Math.max(minY, top - 80); y--) {
							BlockState s = chunk.getBlockState(p.set(x, y, z));
							if (s.is(net.minecraft.world.level.block.Blocks.PACKED_ICE) || s.is(net.minecraft.world.level.block.Blocks.BLUE_ICE)) {
								spike = true; // крижаний шпиль: його розтопить сама дорога, висота — з генератора
								break;
							}
							if (!s.getFluidState().isEmpty() || s.is(net.minecraft.tags.BlockTags.ICE))
								water = Math.max(water, y);
							if (s.is(net.minecraft.tags.BlockTags.ICE))
								continue; // замерзла вода — теж вода: дорога її обходить або йде мостом
							if (s.isAir() || Builder.tree(s) || !s.getFluidState().isEmpty() || s.canBeReplaced())
								continue;
							ground = y;
							break;
						}
						if (!spike)
							loaded.put(key(x, z), new int[] {ground, Math.max(ground, water)});
					}
			}
	}

	static void clear() {
		CACHES.clear();
	}

	private static long key(int x, int z) {
		return ((long) x << 32) ^ (z & 0xffffffffL);
	}

	/** Дешевий рельєф для пошуку коридору; точний генератор викликається лише вздовж знайденої дороги. */
	int[] guide(int x, int z) {
		int[] known = loaded.get(key(x, z));
		if (known == null)
			known = generated.get(key(x, z));
		if (known != null)
			return known;
		if (guide == null)
			return exact(x, z);
		int lo = minY, hi = maxY;
		while (lo < hi) {
			int mid = (lo + hi) >> 1;
			if (guide.compute(new DensityFunction.SinglePointContext(x, mid, z)) > 0)
				lo = mid + 1;
			else
				hi = mid;
		}
		int floor = lo + 5;
		return new int[] {floor, Math.max(floor, sea - 1)};
	}

	/** Крок 4 блоки з повторним використанням між дорогами; жодного примусового створення чанків. */
	int[] surface(int x,int z) {
		int x0=Math.floorDiv(x,4)*4,z0=Math.floorDiv(z,4)*4;
		double fx=(x-x0)/4.0,fz=(z-z0)/4.0;
		int[] a=exact(x0,z0),b=exact(x0+4,z0),c=exact(x0,z0+4),d=exact(x0+4,z0+4);
		int floor=(int)Math.round(a[0]*(1-fx)*(1-fz)+b[0]*fx*(1-fz)+c[0]*(1-fx)*fz+d[0]*fx*fz);
		int top=(int)Math.round(a[1]*(1-fx)*(1-fz)+b[1]*fx*(1-fz)+c[1]*(1-fx)*fz+d[1]*fx*fz);
		return new int[]{floor,Math.max(floor,top)};
	}

	int[] exact(int x, int z) {
		int sx = Math.floorDiv(x + 2, 4) * 4, sz = Math.floorDiv(z + 2, 4) * 4;
		long key = key(sx, sz);
		int[] live = loaded.get(key);
		if (live != null)
			return live;
		int[] cached = generated.get(key);
		if (cached != null)
			return cached;
		if (Thread.currentThread().isInterrupted())
			throw new java.util.concurrent.CancellationException();
		if (generator instanceof NoiseBasedChunkGenerator noise && noise.generatorSettings().value().noiseSettings().getCellWidth() == 4) {
			int x0 = Math.floorDiv(sx, 16) * 16, z0 = Math.floorDiv(sz, 16) * 16;
			int[][] tile = NoiseHeights.sample(random, x0, z0, noise.generatorSettings().value(), height);
			for (int dx = 0; dx < 4; dx++)
				for (int dz = 0; dz < 4; dz++)
					generated.putIfAbsent(key(x0 + dx * 4, z0 + dz * 4), tile[dx + dz * 4]);
			return generated.get(key);
		}
		int floor = generator.getBaseHeight(sx, sz, Heightmap.Types.OCEAN_FLOOR_WG, height, random) - 1;
		int surface = generator.getBaseHeight(sx, sz, Heightmap.Types.WORLD_SURFACE_WG, height, random) - 1;
		int[] result = new int[] {floor, Math.max(floor, surface)};
		generated.put(key, result);
		return result;
	}
}
