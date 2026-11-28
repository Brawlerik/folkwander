package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.minecraft.core.Direction.*;

/**
 * Міський собор (а не сільська церква): 17×21, хрещатий план — притвор між двома дзвіницями, нава, широкий трансепт і
 * вівтарна апсида; над середохрестям — велика баня на восьмигранному барабані з вікнами, мідні зелені дахи, контрфорси,
 * портал з іконою над дверима й кругле вікно-розета. Усередині — стовпи середохрестя, мозаїчна підлога, високий іконостас.
 * Фасад — на півночі (z = 0), двері посередині (x = 8).
 */
final class CityCathedral {
	static final int W = 17, D = 21, DOOR = 8;

	private CityCathedral() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	/** Мури собору: свій камінь міста, але не дерево (у місті собор мурований). */
	private static BlockState wall(Palette p) {
		BlockState w = p.shrineWall;
		return w == null || w.hasProperty(BlockStateProperties.AXIS) || w.ignitedByLava() ? s(Blocks.CALCITE) : w;
	}

	static void build(Builder b, Culture c, RandomSource r) {
		Palette p = c.palette();
		BlockState Wl = wall(p), C = s(Blocks.QUARTZ_PILLAR), F = s(Blocks.POLISHED_ANDESITE), SB = s(Blocks.STONE_BRICKS);
		BlockState dome = p.dome == null ? s(Blocks.GOLD_BLOCK) : p.dome;
		for (int x = 0; x < W; x++)
			for (int z = 0; z < D; z++)
				b.foundation(x, -1, z, p.foundation);
		// об'єми: дзвіниці, притвор, трансепт, нава, апсида
		Buildings.box(b, 0, 0, 4, 4, 18, Wl, C, F);
		Buildings.box(b, 12, 0, 16, 4, 18, Wl, C, F);
		Buildings.box(b, 4, 0, 12, 5, 13, Wl, C, F);
		Buildings.box(b, 0, 9, 16, 15, 11, Wl, C, F);
		Buildings.box(b, 2, 5, 14, 18, 11, Wl, C, F);
		Buildings.box(b, 4, 18, 12, 20, 9, Wl, C, F);
		// цоколь із сірого каменю по всьому обводу
		for (int x = 0; x < W; x++)
			for (int z = 0; z < D; z++)
				if (!outside(x, z) && (outside(x - 1, z) || outside(x + 1, z) || outside(x, z - 1) || outside(x, z + 1)) && b.inChunk(x, 1, z)
						&& b.get(x, 1, z).isSolid() && !b.get(x, 1, z).is(Blocks.QUARTZ_PILLAR))
					b.set(x, 1, z, SB);
		// перегородки між об'ємами — геть: одна велика зала
		b.air(3, 1, 6, 13, 10, 17);
		b.air(1, 1, 10, 15, 10, 14);
		b.air(5, 1, 19, 11, 8, 19);
		b.air(5, 1, 18, 11, 8, 18);
		b.air(6, 1, 5, 10, 7, 5); // арка з притвору в наву
		b.air(5, 1, 1, 11, 12, 4);
		for (int z = 2; z <= 3; z++) { // проходи з притвору в дзвіниці
			b.air(4, 1, z, 4, 3, z);
			b.air(12, 1, z, 12, 3, z);
		}
		// стелі
		Buildings.plate(b, 2, 5, 14, 18, 12, Wl);
		Buildings.plate(b, 0, 9, 16, 15, 12, Wl);
		Buildings.plate(b, 4, 0, 12, 5, 14, Wl);
		Buildings.plate(b, 4, 18, 12, 20, 10, Wl);
		Buildings.plate(b, 0, 0, 4, 4, 19, Wl);
		Buildings.plate(b, 12, 0, 16, 4, 19, Wl);
		// мідні дахи: нава вздовж z, трансепт — упоперек, над притвором — фронтон
		Palette roof = new Palette();
		roof.roofStairs = s(Blocks.WAXED_OXIDIZED_CUT_COPPER_STAIRS);
		roof.roofSlab = s(Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB);
		roof.roofFull = s(Blocks.WAXED_OXIDIZED_CUT_COPPER);
		roof.gable = Wl;
		Buildings.gable(b, roof, 1, 4, 15, 19, 13, false, false, null);
		Buildings.gable(b, roof, -1, 8, 17, 16, 13, true, false, null);
		Buildings.gable(b, roof, 3, -1, 13, 5, 15, false, false, null);
		Buildings.hip(b, roof.roofStairs, roof.roofSlab, 3, 17, 13, 21, 11, null);
		// дзвіниці: аркові прорізи, дзвони, карниз, маківки з хрестами
		for (int tx : new int[] {2, 14}) {
			for (int y = 12; y <= 18; y++) // дах нави не лізе на мури дзвіниць
				for (int x = tx - 2; x <= tx + 2; x++)
					for (int z = 0; z <= 4; z++)
						if (x == tx - 2 || x == tx + 2 || z == 0 || z == 4)
							b.set(x, y, z, (x == tx - 2 || x == tx + 2) && (z == 0 || z == 4) ? C : Wl);
			for (int y = 15; y <= 17; y++) {
				b.set(tx, y, 0, Buildings.AIR);
				b.set(tx, y, 4, Buildings.AIR);
				b.set(tx - 2, y, 2, Buildings.AIR);
				b.set(tx + 2, y, 2, Buildings.AIR);
			}
			b.air(tx - 1, 13, 1, tx + 1, 18, 3);
			Buildings.plate(b, tx - 1, 1, tx + 1, 3, 12, Wl);
			b.set(tx, 18, 2, s(Blocks.BELL).setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING).setValue(BellBlock.FACING, NORTH));
			for (int y : new int[] {6, 7, 10, 11})
				b.set(tx, y, 0, s(Blocks.GLASS_PANE));
			for (int x = tx - 3; x <= tx + 3; x++)
				for (int z = -1; z <= 5; z++)
					if ((x == tx - 3 || x == tx + 3 || z == -1 || z == 5) && b.inChunk(x, 19, z) && b.get(x, 19, z).isAir())
						b.set(x, 19, z, Builder.slab(s(Blocks.SMOOTH_QUARTZ_SLAB), true));
			for (int x : new int[] {tx - 2, tx + 2})
				for (int z : new int[] {0, 4})
					b.set(x, 20, z, s(Blocks.QUARTZ_PILLAR));
			Buildings.cross(b, tx, Buildings.dome(b, tx, 20, 2, Wl, dome, false, 2), 2);
		}
		// баня над середохрестям: восьмигранний барабан з вікнами, золотий пояс, велика баня
		int cx = 8, cz = 12;
		for (int y = 12; y <= 18; y++)
			for (int dx = -3; dx <= 3; dx++)
				for (int dz = -3; dz <= 3; dz++) {
					if (!octa(dx, dz, 3))
						continue;
					boolean rim = !octa(dx, dz, 2);
					boolean win = rim && y >= 14 && y <= 16 && (dx == 0 || dz == 0 || Math.abs(dx) == Math.abs(dz));
					b.set(cx + dx, y, cz + dz, rim ? (y == 18 ? s(Blocks.GOLD_BLOCK) : win ? s(Blocks.GLASS_PANE) : Wl) : Buildings.AIR);
				}
		int[] rad = {4, 4, 4, 4, 3, 3, 2, 1};
		for (int i = 0; i < rad.length; i++)
			for (int dx = -rad[i]; dx <= rad[i]; dx++)
				for (int dz = -rad[i]; dz <= rad[i]; dz++)
					if (dx * dx + dz * dz <= rad[i] * rad[i] + 1)
						b.set(cx + dx, 19 + i, cz + dz, dome);
		b.set(cx, 27, cz, s(Blocks.GOLD_BLOCK));
		Buildings.cross(b, cx, 28, cz);
		// панікадило під банею
		for (int y = 12; y <= 18; y++)
			b.set(cx, y, cz, s(Blocks.CHAIN));
		b.set(cx, 11, cz, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		// контрфорси: сходинками під торцями трансепту й за навою
		for (int[] bt : new int[][] {{-1, 9, 0}, {-1, 15, 0}, {17, 9, 1}, {17, 15, 1}, {1, 18, 0}, {15, 18, 1}})
			buttress(b, bt[0], bt[1], bt[2] == 0 ? WEST : EAST, SB);
		// портал: стовпи, замковий камінь, ікона над дверима, два ліхтарі
		b.air(7, 1, 0, 9, 3, 0);
		b.door(DOOR, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		b.door(DOOR - 1, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		b.door(DOOR + 1, 1, 0, s(Blocks.DARK_OAK_DOOR).setValue(BlockStateProperties.DOOR_HINGE, net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT), NORTH);
		for (int y = 1; y <= 4; y++) {
			b.set(6, y, -1, Builder.axis(s(Blocks.QUARTZ_PILLAR), Direction.Axis.Y));
			b.set(10, y, -1, Builder.axis(s(Blocks.QUARTZ_PILLAR), Direction.Axis.Y));
		}
		// перемичка порталу — з того ж каменю, що й арка (а не золотий блок серед різьблених): посередині замковий камінь
		for (int x = 6; x <= 10; x++)
			b.set(x, 4, 0, x == DOOR ? s(Blocks.CHISELED_STONE_BRICKS) : SB);
		for (int x = 6; x <= 10; x++)
			b.set(x, 5, -1, Builder.slab(s(Blocks.SMOOTH_QUARTZ_SLAB), false));
		b.set(DOOR, 6, -1, Buildings.holyIcon(0, NORTH)); // храмова ікона над порталом — Вседержитель
		// над подвійними дверима (вони у два блоки, проріз — у три) — тимпан: кам'яна арка, посередині різьблений камінь
		// плечі арки — перевернуті сходинки тесаного каменю (той самий камінь, що й перемичка), посередині — ікона в тимпані
		b.set(DOOR - 1, 3, 0, Builder.facing(s(Blocks.STONE_BRICK_STAIRS), WEST).setValue(BlockStateProperties.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		b.set(DOOR + 1, 3, 0, Builder.facing(s(Blocks.STONE_BRICK_STAIRS), EAST).setValue(BlockStateProperties.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		b.set(DOOR, 3, 0, SB);
		b.set(DOOR, 3, -1, Buildings.holyIcon(1, NORTH));
		b.set(5, 3, -1, s(Blocks.LANTERN));
		b.set(11, 3, -1, s(Blocks.LANTERN));
		b.set(5, 2, -1, s(Blocks.STONE_BRICK_WALL));
		b.set(11, 2, -1, s(Blocks.STONE_BRICK_WALL));
		b.set(5, 1, -1, s(Blocks.STONE_BRICK_WALL));
		b.set(11, 1, -1, s(Blocks.STONE_BRICK_WALL));
		// розета над порталом
		for (int dx = -3; dx <= 3; dx++)
			for (int dy = -3; dy <= 3; dy++) {
				int q = dx * dx + dy * dy;
				if (q > 10)
					continue;
				b.set(DOOR + dx, 10 + dy, 0, q <= 1 ? s(Blocks.YELLOW_STAINED_GLASS_PANE) : q <= 5 ? s(Blocks.LIGHT_BLUE_STAINED_GLASS_PANE) : s(Blocks.CHISELED_QUARTZ_BLOCK));
			}
		// високі вікна: нава, торці трансепту, апсида
		for (int z : new int[] {7, 17})
			for (int x : new int[] {2, 14})
				arched(b, x, z, 3, 9, x == 2 ? WEST : EAST);
		for (int x : new int[] {0, 16})
			for (int z : new int[] {11, 12, 13})
				arched(b, x, z, 3, z == 12 ? 9 : 8, x == 0 ? WEST : EAST);
		for (int x : new int[] {6, 8, 10})
			arched(b, x, 20, 3, 7, SOUTH);
		// стовпи середохрестя й нави
		for (int[] pc : new int[][] {{5, 10}, {11, 10}, {5, 14}, {11, 14}, {5, 7}, {11, 7}})
			for (int y = 1; y <= 11; y++)
				b.set(pc[0], y, pc[1], Builder.axis(s(Blocks.QUARTZ_PILLAR), Direction.Axis.Y));
		// мозаїчна підлога: смуга-доріжка, коло під банею
		for (int x = 1; x < W - 1; x++)
			for (int z = 1; z < D - 1; z++) {
				if (!b.inChunk(x, 0, z) || !b.get(x, 0, z).is(Blocks.POLISHED_ANDESITE) || !b.get(x, 1, z).isAir())
					continue;
				int ddx = x - cx, ddz = z - cz;
				BlockState fl = octa(ddx, ddz, 2) ? (octa(ddx, ddz, 0) ? s(Blocks.GOLD_BLOCK) : s(Blocks.POLISHED_DIORITE))
						: Math.abs(x - cx) == 1 ? s(Blocks.SMOOTH_STONE) : (x + z) % 2 == 0 ? s(Blocks.CALCITE) : s(Blocks.POLISHED_DEEPSLATE);
				b.set(x, 0, z, fl);
			}
		// іконостас, престол у апсиді
		Buildings.iconostasis(b, 3, 13, 17, 8);
		for (int x = 7; x <= 9; x++)
			b.set(x, 1, 19, Builder.slab(s(Blocks.QUARTZ_SLAB), true));
		b.set(8, 2, 19, Builder.facing(s(DecorBlocks.ZOLOTYI_KHREST), NORTH));
		b.set(7, 2, 19, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
		b.set(9, 2, 19, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
		// хори над входом у притворі: галерея на y 6 з балюстрадою
		for (int x = 5; x <= 11; x++)
			for (int z = 1; z <= 4; z++)
				b.set(x, 6, z, s(Blocks.DARK_OAK_PLANKS));
		for (int x = 6; x <= 10; x++)
			b.set(x, 7, 4, s(Blocks.DARK_OAK_FENCE));
		for (int y = 1; y <= 5; y++)
			b.set(5, y, 4, Builder.axis(s(Blocks.DARK_OAK_LOG), Direction.Axis.Y));
		// свічники-канони попід стовпами середохрестя
		for (int[] pc : new int[][] {{6, 10}, {10, 10}, {6, 14}, {10, 14}}) {
			b.set(pc[0], 1, pc[1], s(Blocks.SPRUCE_FENCE));
			b.set(pc[0], 2, pc[1], s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 4));
		}
		Buildings.churchDecor(b, p, W, D, DOOR);
	}

	/** Чи клітинка поза зовнішнім обводом собору (на рівні першого ярусу). */
	private static boolean outside(int x, int z) {
		if (x < 0 || x >= W || z < 0 || z >= D)
			return true;
		boolean tower = z <= 4 && (x <= 4 || x >= 12);
		boolean narthex = z <= 5 && x >= 4 && x <= 12;
		boolean nave = z >= 5 && z <= 18 && x >= 2 && x <= 14;
		boolean transept = z >= 9 && z <= 15;
		boolean apse = z >= 18 && x >= 4 && x <= 12;
		return !(tower || narthex || nave || transept || apse);
	}

	static boolean octa(int dx, int dz, int r) {
		return Math.max(Math.abs(dx), Math.abs(dz)) <= r && Math.abs(dx) + Math.abs(dz) <= r + (r + 1) / 2;
	}

	/** Контрфорс: стовп під стіною, що східцями сходить до землі. */
	private static void buttress(Builder b, int x, int z, Direction out, BlockState st) {
		for (int y = 1; y <= 7; y++)
			b.set(x, y, z, st);
		b.set(x, 8, z, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), out.getOpposite(), false));
		int ox = x + out.getStepX(), oz = z + out.getStepZ();
		for (int y = 1; y <= 3; y++)
			b.set(ox, y, oz, st);
		b.set(ox, 4, oz, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), out.getOpposite(), false));
	}

	/** Високе вікно зі стрілчастим верхом: скло y0..y1, над ним — замковий камінь і підвіконня назовні. */
	private static void arched(Builder b, int x, int z, int y0, int y1, Direction out) {
		for (int y = y0; y <= y1; y++)
			b.set(x, y, z, s(Blocks.GLASS_PANE));
		b.set(x, y1 + 1, z, s(Blocks.CHISELED_QUARTZ_BLOCK));
		int ox = x + out.getStepX(), oz = z + out.getStepZ();
		if (b.inChunk(ox, y0 - 1, oz) && b.get(ox, y0 - 1, oz).isAir())
			b.set(ox, y0 - 1, oz, Builder.slab(s(Blocks.SMOOTH_QUARTZ_SLAB), true));
	}
}
