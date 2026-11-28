package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.Level;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.Set;
import java.util.List;
import java.util.HashSet;
import java.util.Deque;
import java.util.Collections;
import java.util.ArrayList;
import java.util.ArrayDeque;

/**
 * Як гра розуміє, що таке "дім".
 *
 * Від стартової точки (піч Домовика або ліжко гравця) обходимо все повітря, над яким є дах,
 * і зупиняємося на стінах та там, де над головою небо. Двері, люки й хвіртки пропускаємо — тож усі кімнати,
 * з'єднані дверима, теж дім. Килими, плити, ліжка, свічки, смолоскипи стінами не вважаються.
 * Розмір обмежено MAX_RADIUS / MAX_HEIGHT / MAX_CELLS. Якщо даху немає — дім лише клаптик OUTDOOR_RADIUS довкола.
 */
public final class HomeScanner {
	public static final int MAX_RADIUS = 16;
	public static final int MAX_HEIGHT = 8;
	public static final int MAX_CELLS = 3000;
	public static final int OUTDOOR_RADIUS = 4;

	private HomeScanner() {
	}

	public static final class Home {
		public final BlockPos origin;
		/** Повітря всередині хати. */
		public final Set<BlockPos> cells;
		/** Клітинки хати + усе, що до них прилягає (стіни, скрині, свічки, двері). */
		public final Set<BlockPos> blocks;
		/** Клітинки, де можна стояти (є підлога). */
		public final List<BlockPos> standCells;
		public final boolean outdoors;
		public final boolean truncated;
		public final AABB bounds;
		/** Найдальша клітинка від origin — для restrictTo. */
		public final int radius;

		Home(BlockPos origin, Set<BlockPos> cells, Set<BlockPos> blocks, List<BlockPos> standCells, boolean outdoors, boolean truncated, AABB bounds, int radius) {
			this.origin = origin;
			this.cells = Collections.unmodifiableSet(cells);
			this.blocks = Collections.unmodifiableSet(blocks);
			this.standCells = Collections.unmodifiableList(standCells);
			this.outdoors = outdoors;
			this.truncated = truncated;
			this.bounds = bounds;
			this.radius = radius;
		}

		public boolean contains(BlockPos pos) {
			return cells.contains(pos);
		}
	}

	/** Чи є над клітинкою дах: будь-який блок (крім листя) не вище 12 блоків. Скло теж рахується. */
	public static boolean hasRoof(Level level, BlockPos pos) {
		BlockPos.MutableBlockPos m = pos.mutable();
		for (int dy = 1; dy <= 12; dy++) {
			BlockState st = level.getBlockState(m.move(Direction.UP));
			if (!st.isAir() && !st.is(BlockTags.LEAVES))
				return true;
		}
		return false;
	}

	/** Чи можна крізь клітинку пройти: повітря, двері, люки, хвіртки, а також низькі блоки — килими, плити, ліжка, пил. */
	public static boolean isPassable(Level level, BlockPos pos) {
		BlockState st = level.getBlockState(pos);
		if (st.getBlock() instanceof DoorBlock || st.getBlock() instanceof TrapDoorBlock || st.getBlock() instanceof FenceGateBlock)
			return true;
		if (!st.getFluidState().isEmpty())
			return false;
		VoxelShape shape = st.getCollisionShape(level, pos);
		return shape.isEmpty() || shape.max(Direction.Axis.Y) <= 0.6D;
	}

	public static Home scan(Level level, BlockPos origin) {
		Set<BlockPos> cells = new HashSet<>();
		boolean truncated = false;
		BlockPos start = isPassable(level, origin) ? origin : origin.above();
		if (isPassable(level, start) && hasRoof(level, start)) {
			Deque<BlockPos> queue = new ArrayDeque<>();
			Set<BlockPos> visited = new HashSet<>();
			queue.add(start);
			visited.add(start);
			cells.add(start);
			while (!queue.isEmpty()) {
				BlockPos p = queue.poll();
				for (Direction dir : Direction.values()) {
					BlockPos n = p.relative(dir);
					if (!visited.add(n))
						continue;
					boolean inside = isPassable(level, n) && hasRoof(level, n);
					if (!withinLimits(origin, n) || cells.size() >= MAX_CELLS) {
						if (inside)
							truncated = true;
						continue;
					}
					if (inside) {
						cells.add(n);
						queue.add(n);
					}
				}
			}
		}
		boolean outdoors = cells.size() < 6;
		if (outdoors) {
			cells.clear();
			for (BlockPos p : BlockPos.betweenClosed(origin.offset(-OUTDOOR_RADIUS, -1, -OUTDOOR_RADIUS), origin.offset(OUTDOOR_RADIUS, 3, OUTDOOR_RADIUS)))
				if (isPassable(level, p))
					cells.add(p.immutable());
		}
		Set<BlockPos> blocks = new HashSet<>();
		List<BlockPos> stand = new ArrayList<>();
		double maxDist = 3;
		int minX = origin.getX(), minY = origin.getY(), minZ = origin.getZ(), maxX = minX, maxY = minY, maxZ = minZ;
		for (BlockPos c : cells) {
			blocks.add(c);
			for (Direction dir : Direction.values())
				blocks.add(c.relative(dir));
			if (!isPassable(level, c.below()) || !level.getBlockState(c).getCollisionShape(level, c).isEmpty())
				stand.add(c);
			maxDist = Math.max(maxDist, Math.sqrt(c.distSqr(origin)));
			minX = Math.min(minX, c.getX());
			minY = Math.min(minY, c.getY());
			minZ = Math.min(minZ, c.getZ());
			maxX = Math.max(maxX, c.getX());
			maxY = Math.max(maxY, c.getY());
			maxZ = Math.max(maxZ, c.getZ());
		}
		AABB bounds = new AABB(minX, minY, minZ, maxX + 1, maxY + 1, maxZ + 1).inflate(1);
		return new Home(origin.immutable(), cells, blocks, stand, outdoors, truncated, bounds, (int) Math.ceil(maxDist) + 1);
	}

	private static boolean withinLimits(BlockPos origin, BlockPos p) {
		return Math.abs(p.getX() - origin.getX()) <= MAX_RADIUS && Math.abs(p.getZ() - origin.getZ()) <= MAX_RADIUS && Math.abs(p.getY() - origin.getY()) <= MAX_HEIGHT;
	}
}
