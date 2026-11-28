package net.mcreator.mythologyolenchik.settlement;

import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * Спільний кеш висот генератора (дно й верх землі чи води) за колонкою. getBaseHeight щоразу наново рахує шум колонки —
 * а вулиці, мури й планування поселень питають ті самі сусідні точки сотні разів (кожен стовпчик дивиться на 10–30
 * сусідів, і сусідні чанки — знову на ті ж). Генерація детермінована, тож однакові колонки рахуємо один раз; кеш —
 * для всіх потоків генерації, з межею розміру.
 */
final class WgHeight {
	private WgHeight() {
	}

	private static final int MAX = 300_000;
	private static final ConcurrentHashMap<Long, Long> CACHE = new ConcurrentHashMap<>();
	private static volatile RandomState owner;

	private static long both(ChunkGenerator gen, LevelHeightAccessor h, RandomState rs, int x, int z) {
		if (owner != rs) {
			CACHE.clear();
			owner = rs;
		}
		long k = ((long) x << 32) ^ (z & 0xffffffffL);
		Long v = CACHE.get(k);
		if (v == null) {
			int f = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, h, rs), s = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, h, rs);
			v = ((long) f << 32) | (s & 0xffffffffL);
			if (CACHE.size() > MAX)
				CACHE.clear();
			CACHE.put(k, v);
		}
		return v;
	}

	/** Як getBaseHeight(OCEAN_FLOOR_WG): перший блок над дном. */
	static int floor(ChunkGenerator gen, LevelHeightAccessor h, RandomState rs, int x, int z) {
		return (int) (both(gen, h, rs, x, z) >> 32);
	}

	/** Як getBaseHeight(WORLD_SURFACE_WG): перший блок над землею чи водою. */
	static int surface(ChunkGenerator gen, LevelHeightAccessor h, RandomState rs, int x, int z) {
		return (int) both(gen, h, rs, x, z);
	}
}
