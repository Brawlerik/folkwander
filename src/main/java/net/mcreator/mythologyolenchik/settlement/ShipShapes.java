package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Корабель зі справжніх блоків (локально: ніс — +z, y=0 — верхній шар води). Корпус із темного дуба на три шари під
 * палубою (кіль, ватерлінія, борт зі смугою), палуба з ялини, фальшборт-поручні, на кормі — каюта з дверима, вікнами,
 * скринею й ліхтарями; грот-щогла й фок-щогла з реями та прямими вітрилами, бушприт, вимпел на топі. Купецький —
 * біле вітрило з червоною смугою й синьо-жовтий вимпел; піратський — чорні вітрила й чорно-червоний вимпел.
 */
public final class ShipShapes {
	public static final int TRADE = 0, PIRATE = 1;
	/** Корпус по z (без бушприта): -8..8; півширина — від 0 до 2. */
	public static final int HULL_MIN_Z = -8, HULL_MAX_Z = 8, DECK_Y = 3;
	/** Місця на палубі (x, z, поворот голови): 0 — капітан біля каюти, далі матроси, 5 — дозорець на носі. */
	public static final int[][] SLOTS = {{1, -4, 0}, {0, 0, 90}, {-1, 2, -90}, {1, 6, 0}, {-1, -2, 180}, {0, 7, 0}, {-1, -4, 0}, {0, -3, 0}, {1, -1, 0}};
	/** Місця для гравців-пасажирів (біля каюти). */
	public static final int[][] GUEST_SLOTS = {{-1, -3, 0}, {1, -3, 0}, {0, -1, 0}};
	/** Скриня в каюті. */
	public static final int[] CHEST = {-1, 3, -7};

	private ShipShapes() {
	}

	public static int half(int z) {
		return z >= 8 ? 0 : z == 7 ? 1 : z <= -8 ? 1 : 2;
	}

	public static boolean inHull(int x, int z) {
		return z >= HULL_MIN_Z && z <= HULL_MAX_Z && Math.abs(x) <= half(z);
	}

	private static long key(int x, int y, int z) {
		return ((long) (x + 64) << 20) | ((long) (y + 64) << 10) | (z + 64);
	}

	public static List<ShipEntity.Piece> build(int kind) {
		Map<Long, int[]> pos = new LinkedHashMap<>();
		Map<Long, BlockState> m = new LinkedHashMap<>();
		BlockState hull = Blocks.DARK_OAK_PLANKS.defaultBlockState(), strake = Blocks.SPRUCE_PLANKS.defaultBlockState(), deck = Blocks.SPRUCE_PLANKS.defaultBlockState(),
				rail = Blocks.DARK_OAK_FENCE.defaultBlockState(), wall = Blocks.SPRUCE_PLANKS.defaultBlockState(),
				post = Blocks.DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
		BlockState sail = (kind == PIRATE ? Blocks.BLACK_WOOL : Blocks.WHITE_WOOL).defaultBlockState(),
				stripe = (kind == PIRATE ? Blocks.BLACK_WOOL : Blocks.RED_WOOL).defaultBlockState();
		class Put {
			void at(int x, int y, int z, BlockState s) {
				long k = key(x, y, z);
				m.put(k, s);
				pos.put(k, new int[] {x, y, z});
			}
		}
		Put p = new Put();
		for (int z = HULL_MIN_Z; z <= HULL_MAX_Z; z++) {
			int h = half(z);
			for (int x = -h; x <= h; x++) {
				boolean edge = Math.abs(x) == h || z == HULL_MIN_Z || z == HULL_MAX_Z;
				if (Math.abs(x) <= Math.max(0, h - 1) && z > HULL_MIN_Z && z < HULL_MAX_Z)
					p.at(x, -1, z, hull); // кіль
				p.at(x, 0, z, hull);
				p.at(x, 1, z, edge ? strake : hull);
				p.at(x, 2, z, edge ? hull : deck);
			}
		}
		// фальшборт: поручні від каюти до носа
		for (int z = -4; z <= HULL_MAX_Z; z++) {
			int h = half(z);
			for (int x = -h; x <= h; x++)
				if ((Math.abs(x) == h || z == HULL_MAX_Z) && !(Math.abs(x) == 2 && (z == -1 || z == 0)))
					p.at(x, 3, z, rail);
		}
		// трап-вхід у фальшборті з обох бортів, а на правому — мотузяна драбина з води
		for (int z = -1; z <= 0; z++)
			for (int y = 0; y <= 2; y++)
				p.at(3, y, z, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST).setValue(BlockStateProperties.WATERLOGGED, y <= 0));
		// каюта на кормі: z -8..-5, x -2..2, стіни y 3..5, дах y 6
		for (int z = -8; z <= -5; z++)
			for (int x = -half(z); x <= half(z); x++) {
				boolean side = Math.abs(x) == half(z) || z == -8 || z == -5;
				for (int y = 3; y <= 5; y++)
					if (side)
						p.at(x, y, z, (Math.abs(x) == half(z) && (z == -8 || z == -5)) ? post : wall);
				p.at(x, 6, z, Blocks.DARK_OAK_PLANKS.defaultBlockState());
			}
		// вікна з боків і спереду
		for (int z : new int[] {-7, -6}) {
			p.at(-2, 4, z, Blocks.GLASS_PANE.defaultBlockState());
			p.at(2, 4, z, Blocks.GLASS_PANE.defaultBlockState());
		}
		p.at(-1, 4, -5, Blocks.GLASS_PANE.defaultBlockState());
		p.at(1, 4, -5, Blocks.GLASS_PANE.defaultBlockState());
		// двері каюти
		BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HINGE, DoorHingeSide.LEFT)
				.setValue(DoorBlock.OPEN, false);
		p.at(0, 3, -5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
		p.at(0, 4, -5, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		// усередині: скриня капітана, барило, ліхтар під стелею
		p.at(CHEST[0], CHEST[1], CHEST[2], Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
		p.at(1, 3, -7, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		p.at(0, 5, -6, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		// на даху каюти: поручні й кормові ліхтарі
		for (int x = -1; x <= 1; x++)
			p.at(x, 7, -8, rail);
		p.at(-2, 7, -8, Blocks.LANTERN.defaultBlockState());
		p.at(2, 7, -8, Blocks.LANTERN.defaultBlockState());
		// вантаж на палубі
		p.at(-1, 3, 3, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		p.at(-1, 3, 4, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		p.at(1, 3, -2, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		p.at(-1, 4, 3, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP));
		// грот-щогла
		BlockState mast = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y),
				yard = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
		for (int y = 3; y <= 16; y++)
			p.at(0, y, 1, mast);
		for (int x = -4; x <= 4; x++)
			if (x != 0)
				p.at(x, 7, 1, yard);
		for (int x = -3; x <= 3; x++)
			if (x != 0)
				p.at(x, 15, 1, yard);
		for (int y = 8; y <= 14; y++) {
			int w = y <= 9 ? 4 : 3;
			for (int x = -w; x <= w; x++)
				p.at(x, y, 2, y == 11 || y == 12 ? stripe : sail);
		}
		// фок-щогла
		for (int y = 3; y <= 11; y++)
			p.at(0, y, 5, mast);
		for (int x = -3; x <= 3; x++)
			if (x != 0)
				p.at(x, 6, 5, yard);
		for (int x = -2; x <= 2; x++)
			if (x != 0)
				p.at(x, 10, 5, yard);
		for (int y = 7; y <= 9; y++)
			for (int x = -3 + (y == 9 ? 1 : 0); x <= 3 - (y == 9 ? 1 : 0); x++)
				p.at(x, y, 6, y == 8 && kind != PIRATE ? stripe : sail);
		// бушприт
		BlockState sprit = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z);
		p.at(0, 3, 9, sprit);
		p.at(0, 4, 10, sprit);
		// вимпел на топі
		p.at(1, 16, 1, (kind == PIRATE ? Blocks.BLACK_WOOL : Blocks.BLUE_WOOL).defaultBlockState());
		p.at(2, 16, 1, (kind == PIRATE ? Blocks.RED_WOOL : Blocks.YELLOW_WOOL).defaultBlockState());
		// з'єднання поручнів і шибок із сусідами
		for (Map.Entry<Long, BlockState> en : m.entrySet()) {
			BlockState s = en.getValue();
			if (!(s.getBlock() instanceof CrossCollisionBlock))
				continue;
			int[] c = pos.get(en.getKey());
			s = s.setValue(CrossCollisionBlock.NORTH, joins(m, c[0], c[1], c[2] - 1)).setValue(CrossCollisionBlock.SOUTH, joins(m, c[0], c[1], c[2] + 1))
					.setValue(CrossCollisionBlock.EAST, joins(m, c[0] + 1, c[1], c[2])).setValue(CrossCollisionBlock.WEST, joins(m, c[0] - 1, c[1], c[2]));
			en.setValue(s);
		}
		List<ShipEntity.Piece> out = new ArrayList<>(m.size());
		for (Map.Entry<Long, BlockState> en : m.entrySet()) {
			int[] c = pos.get(en.getKey());
			out.add(new ShipEntity.Piece(c[0], c[1], c[2], en.getValue(), null));
		}
		return out;
	}

	private static boolean joins(Map<Long, BlockState> m, int x, int y, int z) {
		BlockState s = m.get(key(x, y, z));
		if (s == null)
			return false;
		Block b = s.getBlock();
		return b instanceof CrossCollisionBlock || b == Blocks.DARK_OAK_PLANKS || b == Blocks.SPRUCE_PLANKS || b == Blocks.DARK_OAK_LOG || b == Blocks.SPRUCE_LOG;
	}
}
