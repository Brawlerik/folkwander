package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

import static net.minecraft.core.Direction.*;

/**
 * Велика барокова церква (15×25), де читають над панночкою. Товсті мури з бічними нішами, два ряди стовпів,
 * залізна заслона в пазах між першою парою стовпів, дерев'яні перегородки клиросів, високий іконостас, а за
 * престолом — дощана перегородка й службовий хід із паламарськими дверима надвір і люком у катакомби.
 * Хрещатий план з окремими об’ємами притвору, нави та службового ходу. Фасад — z = 0, двері — x = 7.
 */
final class ViyChurch {
	static final int W = 15, D = 25, DOOR = 7, H = 12;
	/** Місце читання (коло крейдою), домовина, свічки, заслона, механізм, двері, люк — у координатах будівлі. */
	static final int RING_X = 7, RING_Z = 12, SHUTTER_Z = 8, COFFIN_FOOT_Z = 14;
	static final int[][] CANDLES = {{6, 11}, {8, 11}, {6, 13}, {8, 13}};
	static final int[][] PARTITIONS = {{2, 9}, {11, 9}, {2, 15}, {11, 15}};
	static final int[] NICHE_Z = {10, 14, 18};

	private ViyChurch() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private static final BlockState STONE = s(Blocks.POLISHED_ANDESITE);
	private static final BlockState TRIM = s(Blocks.SMOOTH_QUARTZ);
	private static final BlockState PILASTER = s(Blocks.QUARTZ_PILLAR);
	private static final BlockState QUARTZ_STAIRS = s(Blocks.SMOOTH_QUARTZ_STAIRS);
	private static final BlockState QUARTZ_SLAB = s(Blocks.SMOOTH_QUARTZ_SLAB);
	private static final BlockState COPPER = s(Blocks.WAXED_OXIDIZED_CUT_COPPER);
	private static final BlockState COPPER_STAIRS = s(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS);
	private static final BlockState COPPER_SLAB = s(Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB);
	private static final BlockState SEAM = s(Blocks.WAXED_WEATHERED_CUT_COPPER);
	private static final BlockState GLASS = s(Blocks.LIGHT_GRAY_STAINED_GLASS_PANE);

	static void build(Builder b, Culture c) {
		Palette palette = c.palette();
		BlockState wall = palette.shrineWall;
		shell(b, palette.foundation, wall);
		for (int z : NICHE_Z)
			for (int side : new int[] {-1, 1}) {
				int boundary = side < 0 ? west(z) : east(z);
				int recess = boundary - side;
				b.air(recess, 1, z, recess, 2, z);
				b.set(recess, 3, z, Builder.stairs(QUARTZ_STAIRS, side < 0 ? EAST : WEST, true));
				b.set(recess, 2, z, Buildings.holyIcon(z % 7, side < 0 ? EAST : WEST));
			}
		for (int z : new int[] {2, 7, 12, 17, 20}) {
			window(b, west(z), z, WEST);
			window(b, east(z), z, EAST);
		}
		for (int z : new int[] {1, 5, 9, 14, 16, 21, 24}) {
			pilaster(b, west(z), z, WEST);
			pilaster(b, east(z), z, EAST);
		}
		// притвор і арка в наву
		for (int x = 2; x <= W - 3; x++)
			for (int y = 1; y <= 9; y++)
				b.set(x, y, 5, wall);
		b.air(5, 1, 5, 9, 5, 5);
		b.set(5, 6, 5, Builder.stairs(s(Blocks.SMOOTH_QUARTZ_STAIRS), EAST, true));
		b.set(9, 6, 5, Builder.stairs(s(Blocks.SMOOTH_QUARTZ_STAIRS), WEST, true));
		b.air(4, 1, 2, 4, 2, 3);
		b.air(10, 1, 2, 10, 2, 3);
		// Стовпи та верхні арки лишають відкритим прохід через наву.
		for (int z : new int[] {SHUTTER_Z, RING_Z, 16}) {
			for (int x : new int[] {4, 10})
				for (int y = 1; y <= 9; y++)
					b.set(x, y, z, y == 1 || y == 6 ? TRIM : PILASTER);
			if (z != SHUTTER_Z) {
				b.set(5, 7, z, Builder.stairs(QUARTZ_STAIRS, EAST, true));
				b.set(9, 7, z, Builder.stairs(QUARTZ_STAIRS, WEST, true));
				for (int x = 5; x <= 9; x++)
					b.set(x, 8, z, x == RING_X ? s(Blocks.CHISELED_QUARTZ_BLOCK) : TRIM);
			}
		}
		// залізна заслона піднята під склепінням (у пазах між першою парою стовпів)
		for (int x = 5; x <= 9; x++) {
			for (int y = 7; y <= 9; y++)
				b.set(x, y, SHUTTER_Z, s(Blocks.IRON_BLOCK));
		}
		for (int x : new int[] {4, 10})
			b.set(x, 6, SHUTTER_Z, s(Blocks.CHAIN));
		// механізм заслони біля правого стовпа (з боку місця читання)
		b.set(10, 1, SHUTTER_Z + 1, Builder.facing(s(GraveContent.mechanism), SOUTH));
		// дерев'яні перегородки клиросів — укриття за ними можна сховатися
		for (int[] pt : PARTITIONS)
			for (int dx = 0; dx <= 1; dx++)
				for (int y = 1; y <= 2; y++)
					b.set(pt[0] + dx, y, pt[1], y == 2 ? s(Blocks.DARK_OAK_TRAPDOOR).setValue(TrapDoorBlock.HALF, Half.BOTTOM).setValue(TrapDoorBlock.OPEN, true)
							.setValue(TrapDoorBlock.FACING, NORTH) : s(Blocks.DARK_OAK_PLANKS));
		// місце читання: позначки в підлозі під свічками
		for (int[] cd : CANDLES) {
			b.set(cd[0], 0, cd[1], s(Blocks.CHISELED_QUARTZ_BLOCK));
			b.set(cd[0], 1, cd[1], s(Blocks.CANDLE).setValue(CandleBlock.LIT, false));
		}
		// катафалк під домовину (саму домовину ставить історія)
		b.set(RING_X, 0, COFFIN_FOOT_Z, s(Blocks.POLISHED_BLACKSTONE));
		b.set(RING_X, 0, COFFIN_FOOT_Z + 1, s(Blocks.POLISHED_BLACKSTONE));
		// іконостас і святилище
		Buildings.iconostasis(b, 2, W - 3, 19, 7);
		b.set(RING_X, 1, 21, s(Blocks.CHISELED_QUARTZ_BLOCK));
		b.set(RING_X, 2, 21, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
		b.set(RING_X - 1, 1, 21, s(Blocks.SMOOTH_QUARTZ_SLAB));
		b.set(RING_X + 1, 1, 21, s(Blocks.SMOOTH_QUARTZ_SLAB));
		// дощана перегородка за престолом і службовий хід
		for (int x = 2; x <= W - 3; x++)
			for (int y = 1; y <= 4; y++)
				b.set(x, y, 22, s(Blocks.SPRUCE_PLANKS));
		b.door(W - 3, 1, 22, s(Blocks.SPRUCE_DOOR), SOUTH);
		b.air(2, 1, 23, W - 3, 3, 23);
		b.fill(2, 4, 23, W - 3, 5, 23, wall);
		b.set(W - 2, 1, 23, Buildings.AIR);
		b.set(W - 2, 2, 23, Buildings.AIR);
		b.door(W - 1, 1, 23, s(Blocks.IRON_DOOR), EAST);
		b.set(6, 3, 23, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		// люк у катакомби в західному кінці ходу
		b.set(2, 0, 23, s(Blocks.DARK_OAK_TRAPDOOR).setValue(TrapDoorBlock.HALF, Half.TOP).setValue(TrapDoorBlock.FACING, EAST));
		portal(b);
		roof(b, wall);
		belfry(b, wall);
		drum(b, RING_X, RING_Z, 14, 3, 5, wall, true);
		drum(b, 1, RING_Z, 14, 1, 2, wall, false);
		drum(b, W - 2, RING_Z, 14, 1, 2, wall, false);
		drum(b, RING_X, 19, 14, 2, 3, wall, false);
		// Панікадило під відкритим барабаном і тепле світло в притворі та вівтарі.
		for (int y = 9; y <= 18; y++)
			b.set(RING_X, y, RING_Z, s(Blocks.CHAIN));
		b.set(RING_X, 8, RING_Z, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(RING_X, 6, 3, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(RING_X, 8, 20, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(4, 1, 2, Builder.facing(s(Blocks.LECTERN), SOUTH));
		b.set(10, 1, 2, s(Blocks.SPRUCE_FENCE));
		b.set(10, 2, 2, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2));
		b.set(2, 1, 6, Builder.facing(s(DecorBlocks.LAVA), EAST));
		b.set(W - 3, 1, 6, Builder.facing(s(DecorBlocks.LAVA), WEST));
	}

	private static int west(int z) {
		if (z <= 4)
			return 3;
		if (z <= 8)
			return 2;
		return z <= 15 ? 0 : 1;
	}

	private static int east(int z) {
		return z >= 22 ? W - 1 : W - 1 - west(z);
	}

	private static int eaves(int z) {
		return z <= 4 ? 7 : z <= 21 ? 9 : 5;
	}

	private static boolean inside(int x, int y, int z) {
		return z >= 0 && z < D && x >= west(z) && x <= east(z) && y <= eaves(z);
	}

	private static void shell(Builder b, BlockState foundation, BlockState wall) {
		for (int z = 0; z < D; z++) {
			for (int x = west(z); x <= east(z); x++) {
				b.foundation(x, -1, z, foundation);
				int distance = Math.abs(x - RING_X);
				BlockState floor = switch (distance) {
					case 0 -> z % 4 == 0 ? s(Blocks.POLISHED_DIORITE) : STONE;
					case 1 -> s(Blocks.SMOOTH_STONE);
					case 2 -> s(Blocks.POLISHED_DIORITE);
					default -> STONE;
				};
				b.set(x, 0, z, floor);
				for (int y = 1; y <= eaves(z); y++) {
					boolean side = !inside(x - 1, y, z) || !inside(x + 1, y, z);
					boolean end = !inside(x, y, z - 1) || !inside(x, y, z + 1);
					BlockState state = Buildings.AIR;
					if (side || end)
						state = y == 1 ? s(Blocks.STONE_BRICKS) : y == eaves(z) ? TRIM : side && end ? PILASTER : wall;
					b.set(x, y, z, state);
				}
			}
		}
	}

	private static void pilaster(Builder b, int x, int z, Direction outward) {
		int outer = x + outward.getStepX();
		b.foundation(outer, -1, z, s(Blocks.STONE_BRICKS));
		b.set(outer, 0, z, s(Blocks.STONE_BRICKS));
		b.set(outer, 1, z, STONE);
		b.set(outer, 2, z, s(Blocks.CHISELED_QUARTZ_BLOCK));
		for (int y = 3; y < eaves(z) - 1; y++)
			b.set(outer, y, z, PILASTER);
		b.set(outer, eaves(z) - 1, z, Builder.stairs(QUARTZ_STAIRS, outward.getOpposite(), true));
		b.set(outer, eaves(z), z, Builder.slab(QUARTZ_SLAB, false));
	}

	private static void window(Builder b, int x, int z, Direction outward) {
		int top = eaves(z) - 2;
		int outer = x + outward.getStepX();
		for (int y = 4; y <= top; y++) {
			b.set(x, y, z, GLASS);
			b.set(x, y, z - 1, TRIM);
			b.set(x, y, z + 1, TRIM);
		}
		b.set(x, top + 1, z, Builder.stairs(QUARTZ_STAIRS, outward.getOpposite(), true));
		b.set(x, top + 1, z - 1, Builder.stairs(QUARTZ_STAIRS, SOUTH, true));
		b.set(x, top + 1, z + 1, Builder.stairs(QUARTZ_STAIRS, NORTH, true));
		b.set(outer, top + 1, z, s(Blocks.CHISELED_QUARTZ_BLOCK));
		for (int dz = -1; dz <= 1; dz++)
			b.set(outer, 3, z + dz, Builder.slab(QUARTZ_SLAB, true));
	}

	private static void portal(Builder b) {
		b.door(DOOR, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		for (int x : new int[] {DOOR - 2, DOOR + 2}) {
			b.set(x, 0, -1, STONE);
			b.set(x, 1, -1, s(Blocks.CHISELED_QUARTZ_BLOCK));
			for (int y = 2; y <= 4; y++)
				b.set(x, y, -1, PILASTER);
			b.set(x, 5, -1, Builder.stairs(QUARTZ_STAIRS, x < DOOR ? EAST : WEST, true));
		}
		for (int x = DOOR - 1; x <= DOOR + 1; x++)
			b.set(x, 5, -1, TRIM);
		b.set(DOOR, 4, 0, Buildings.holyIcon(15, NORTH));
		for (int x = DOOR - 2; x <= DOOR + 2; x++)
			b.set(x, 6, -1, Builder.stairs(COPPER_STAIRS, SOUTH, false));
		for (int x : new int[] {DOOR - 3, DOOR + 3}) {
			b.set(x, 0, -1, STONE);
			b.set(x, 1, -1, s(Blocks.STONE_BRICK_WALL));
			b.set(x, 2, -1, s(Blocks.LANTERN));
		}
	}

	private record Roof(int height, Direction uphill) { }

	private static Roof roofAt(int x, int z) {
		Roof best = null;
		int dx = x - RING_X;
		if (z >= -1 && z <= 5 && Math.abs(dx) <= 5)
			best = new Roof(8 + (5 - Math.abs(dx)) / 2, dx == 0 ? null : dx < 0 ? EAST : WEST);
		if (z >= 5 && z <= 21 && x >= west(z) - 1 && x <= east(z) + 1)
			best = higher(best, new Roof(10 + Math.max(0, 7 - Math.abs(dx)) * 2 / 3, dx == 0 ? null : dx < 0 ? EAST : WEST));
		if (z >= 8 && z <= 16 && x >= -1 && x <= W) {
			int dz = z - RING_Z;
			best = higher(best, new Roof(10 + 4 - Math.abs(dz), dz == 0 ? null : dz < 0 ? SOUTH : NORTH));
		}
		if (z >= 21 && z <= 25 && x >= 0 && x <= W) {
			int side = Math.min(x, W - x);
			int slope = Math.min(side, 25 - z);
			best = higher(best, new Roof(6 + Math.min(2, slope), slope >= 2 ? null : side == slope ? x < RING_X ? EAST : WEST : NORTH));
		}
		return best;
	}

	private static Roof higher(Roof current, Roof next) {
		return current == null || next.height > current.height ? next : current;
	}

	private static void roof(Builder b, BlockState wall) {
		for (int z = -1; z <= 25; z++)
			for (int x = -1; x <= W; x++) {
				Roof roof = roofAt(x, z);
				if (roof == null)
					continue;
				int lowest = roof.height - 1;
				for (Direction side : Direction.Plane.HORIZONTAL) {
					Roof edge = roofAt(x + side.getStepX(), z + side.getStepZ());
					if (edge != null)
						lowest = Math.min(lowest, edge.height);
				}
				// Закриваємо вертикальні переходи між двома дахами, лишаючи звіси тонкими.
				for (int y = lowest; y < roof.height; y++)
					b.set(x, y, z, y == roof.height - 1 ? COPPER : wall);
				b.set(x, roof.height, z, roof.uphill == null ? Builder.slab(COPPER_SLAB, false)
						: Builder.stairs(COPPER_STAIRS, roof.uphill, false));
			}
	}

	private static void belfry(Builder b, BlockState wall) {
		for (int y = 7; y <= 16; y++)
			for (int x = 5; x <= 9; x++)
				for (int z = 0; z <= 4; z++) {
					int dx = Math.abs(x - 7), dz = Math.abs(z - 2);
					if (y <= 10 && z != 0)
						continue;
					boolean edge = dx == 2 || dz == 2;
					boolean opening = edge && (dx == 0 || dz == 0) && y >= 12 && y <= 15;
					BlockState block = y == 11 || y == 16 ? TRIM : !edge || opening ? Buildings.AIR : dx == 2 && dz == 2 ? PILASTER : wall;
					b.set(x, y, z, block);
				}
		for (int x : new int[] {6, 8}) {
			b.set(x, 15, 0, Builder.stairs(QUARTZ_STAIRS, x < DOOR ? EAST : WEST, true));
			b.set(x, 15, 4, Builder.stairs(QUARTZ_STAIRS, x < DOOR ? EAST : WEST, true));
		}
		for (int x : new int[] {5, 9})
			for (int z : new int[] {1, 3})
				b.set(x, 15, z, Builder.stairs(QUARTZ_STAIRS, z < 2 ? SOUTH : NORTH, true));
		b.set(DOOR, 8, 0, GLASS);
		b.set(DOOR, 9, 0, GLASS);
		Buildings.bell(b, 7, 15, 2);
		cupola(b, 7, 2, 17, new int[] {2, 3, 3, 2, 1, 0});
	}

	private static boolean octagon(int dx, int dz, int radius) {
		return Math.max(Math.abs(dx), Math.abs(dz)) <= radius && Math.abs(dx) + Math.abs(dz) <= radius + (radius + 1) / 2;
	}

	private static void drum(Builder b, int x, int z, int base, int radius, int height, BlockState wall, boolean openVault) {
		if (openVault)
			for (int dx = 1 - radius; dx < radius; dx++)
				for (int dz = 1 - radius; dz < radius; dz++)
					if (octagon(dx, dz, radius - 1))
						b.air(x + dx, 10, z + dz, x + dx, base - 1, z + dz);
		for (int y = base; y < base + height; y++)
			for (int dx = -radius; dx <= radius; dx++)
				for (int dz = -radius; dz <= radius; dz++) {
					if (!octagon(dx, dz, radius))
						continue;
					boolean rim = !octagon(dx, dz, radius - 1);
					boolean window = (dx == 0 || dz == 0) && y > base && y < base + height - 1;
					BlockState part = rim ? y == base || y == base + height - 1 ? TRIM : window ? GLASS : wall : Buildings.AIR;
					b.set(x + dx, y, z + dz, part);
				}
		cupola(b, x, z, base + height, openVault ? new int[] {3, 4, 4, 3, 2, 1, 0}
				: radius == 2 ? new int[] {2, 3, 3, 2, 1, 0} : new int[] {1, 2, 2, 1, 0});
	}

	private static void cupola(Builder b, int x, int z, int base, int[] radii) {
		for (int tier = 0; tier < radii.length; tier++) {
			int radius = radii[tier];
			for (int dx = -radius; dx <= radius; dx++)
				for (int dz = -radius; dz <= radius; dz++) {
					if (!octagon(dx, dz, radius))
						continue;
					boolean rib = (dx == 0 || dz == 0) && !octagon(dx, dz, radius - 1);
					b.set(x + dx, base + tier, z + dz, (tier == 0 || rib) ? SEAM : COPPER);
				}
		}
		int crown = base + radii.length;
		b.set(x, crown, z, s(Blocks.GOLD_BLOCK));
		Buildings.cross(b, x, crown + 1, z);
	}

	// ================================================================== точки для історії

	static boolean is(Building b) {
		return b != null && b.type() == BuildingType.SHRINE && b.w() == W && b.d() == D;
	}

	static BlockPos at(Building church, int x, int y, int z) {
		return church.local(church.hx() + x, y, church.hz() + z);
	}

	static BlockPos ring(Building church) { return at(church, RING_X, 1, RING_Z); }

	static BlockPos candle(Building church, int i) { return at(church, CANDLES[i][0], 1, CANDLES[i][1]); }

	static BlockPos coffinFoot(Building church) { return at(church, RING_X, 1, COFFIN_FOOT_Z); }

	static BlockPos coffinHead(Building church) { return at(church, RING_X, 1, COFFIN_FOOT_Z + 1); }

	static BlockPos mechanism(Building church) { return at(church, 10, 1, SHUTTER_Z + 1); }

	static BlockPos bell(Building church) { return at(church, 7, 15, 2); }

	static BlockPos hatch(Building church) { return at(church, 2, 0, 23); }

	static BlockPos serviceDoor(Building church) { return at(church, W - 1, 1, 23); }

	/** Вхід Вія — з притвору; звідти він іде до заслони. */
	static BlockPos entrance(Building church) { return at(church, RING_X, 1, 2); }

	static BlockPos viyStand(Building church) { return at(church, RING_X, 1, 6); }

	/** Напрям «углиб церкви» (від дверей до вівтаря) у світі. */
	static Direction inward(Building church) { return church.facing().getOpposite(); }

	/** Опустити (true) чи підняти заслону. Повертає false, якщо щось заважає. */
	static boolean shutter(net.minecraft.server.level.ServerLevel level, Building church, boolean down) {
		for (int x = 5; x <= 9; x++)
			for (int y = 1; y <= 3; y++) {
				BlockPos cell = at(church, x, y, SHUTTER_Z);
				if (down && !level.isEmptyBlock(cell) && !level.getBlockState(cell).is(Blocks.IRON_BLOCK))
					return false;
			}
		for (int x = 5; x <= 9; x++) {
			for (int y = 1; y <= 3; y++)
				level.setBlockAndUpdate(at(church, x, y, SHUTTER_Z), down ? s(Blocks.IRON_BLOCK) : Buildings.AIR);
			for (int y = 7; y <= 9; y++)
				level.setBlockAndUpdate(at(church, x, y, SHUTTER_Z), down ? Buildings.AIR : s(Blocks.IRON_BLOCK));
		}
		return true;
	}

	static boolean shutterDown(net.minecraft.server.level.ServerLevel level, Building church) {
		return level.getBlockState(at(church, RING_X, 2, SHUTTER_Z)).is(Blocks.IRON_BLOCK);
	}

	/** Відновити перегородку клиросу (після ночі або в наслідках). */
	static void partition(net.minecraft.server.level.ServerLevel level, Building church, int i, boolean whole) {
		int[] pt = PARTITIONS[i];
		for (int dx = 0; dx <= 1; dx++)
			for (int y = 1; y <= 2; y++) {
				BlockPos at = at(church, pt[0] + dx, y, pt[1]);
				if (!whole) {
					level.destroyBlock(at, false);
					continue;
				}
				if (!level.isEmptyBlock(at))
					continue;
				level.setBlockAndUpdate(at, y == 2 ? s(Blocks.DARK_OAK_TRAPDOOR).setValue(TrapDoorBlock.HALF, Half.BOTTOM).setValue(TrapDoorBlock.OPEN, true)
						.setValue(TrapDoorBlock.FACING, church.facing()) : s(Blocks.DARK_OAK_PLANKS));
			}
	}

	static BlockPos partitionCenter(Building church, int i) {
		return at(church, PARTITIONS[i][0], 1, PARTITIONS[i][1]);
	}
}
