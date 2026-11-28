package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.minecraft.core.Direction.*;

/**
 * Сотницький маєток (17×11, два поверхи): білений мурований низ, гонтовий високий дах на чотири схили, ґанок із
 * двома стовпами. Унизу — сіни зі сходами, світлиця з кахляною піччю-лежанкою (гріє і сіни), спальня господаря.
 * Нагорі — кабінет із письмовим столом і полицями та світлиця доньки зі скринею. Інколи стоїть і в звичайних селах
 * (там стіл і скриня — звичайні, без загадок).
 * Фасад — z = 0, двері x = 8.
 */
final class ViyManor {
	static final int W = 17, D = 11, DOOR = 8, H = 9;
	static final int DESK_X = 3, DESK_Y = 6, DESK_Z = 2, CHEST_X = 15, CHEST_Y = 6, CHEST_Z = 6;

	private ViyManor() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	static void build(Builder b, Culture c) {
		Palette p = c.palette();
		BlockState Wl = p.wall == null || p.wall.hasProperty(BlockStateProperties.AXIS) ? s(DecorBlocks.MAZANKA) : p.wall;
		BlockState post = s(Blocks.STRIPPED_DARK_OAK_LOG), floor = s(Blocks.SPRUCE_PLANKS), base = s(Blocks.STONE_BRICKS);
		for (int x = 0; x < W; x++)
			for (int z = 0; z < D; z++)
				b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
		Buildings.box(b, 0, 0, W - 1, D - 1, 9, Wl, post, s(Blocks.DARK_OAK_PLANKS));
		// цоколь
		for (int x = 0; x < W; x++)
			for (int z = 0; z < D; z++)
				if ((x == 0 || x == W - 1) != (z == 0 || z == D - 1))
					b.set(x, 1, z, base);
		// міжповерхове перекриття і пояс-карниз між поверхами
		Buildings.plate(b, 1, 1, W - 2, D - 2, 5, floor);
		for (int x = 0; x < W; x++)
			for (int z = 0; z < D; z++)
				if ((x == 0 || x == W - 1) != (z == 0 || z == D - 1))
					b.set(x, 5, z, s(Blocks.DARK_OAK_PLANKS));
		// внутрішні стіни нижнього поверху (x = 5 і x = 11) з дверима
		for (int y = 1; y <= 4; y++)
			for (int z = 1; z < D - 1; z++) {
				b.set(5, y, z, Wl);
				b.set(11, y, z, Wl);
			}
		b.door(5, 1, 5, s(Blocks.SPRUCE_DOOR), EAST);
		b.door(11, 1, 5, s(Blocks.SPRUCE_DOOR), WEST);
		// Сходи в сінях спираються на тятиву й виходять на вільний майданчик.
		for (int i = 0; i < 4; i++) {
			if (i > 0)
				b.fill(10, 1, 3 + i, 10, i, 3 + i, s(Blocks.SPRUCE_PLANKS));
			b.set(10, 1 + i, 3 + i, Builder.stairs(s(Blocks.SPRUCE_STAIRS), SOUTH, false));
		}
		b.air(10, 5, 3, 10, 5, 6);
		for (int z = 3; z <= 6; z++) {
			b.set(9, 6, z, s(Blocks.SPRUCE_FENCE));
			b.set(11, 6, z, s(Blocks.SPRUCE_FENCE));
		}
		b.set(10, 6, 2, s(Blocks.SPRUCE_FENCE));
		// верхній поверх: стіни x = 8 (кабінет) і x = 12 (світлиця доньки)
		for (int y = 6; y <= 9; y++)
			for (int z = 1; z < D - 1; z++) {
				b.set(8, y, z, Wl);
				b.set(12, y, z, Wl);
			}
		b.door(8, 6, 8, s(Blocks.SPRUCE_DOOR), EAST);
		b.door(12, 6, 8, s(Blocks.SPRUCE_DOOR), WEST);
		Buildings.plate(b, 1, 1, W - 2, D - 2, 10, floor);
		// дах на чотири схили з гонти
		BlockState rs = s(DecorBlocks.SHINGLES_STAIRS), rl = s(DecorBlocks.SHINGLES_SLAB);
		Buildings.hip(b, rs, rl, -1, -1, W, D, 10, null);
		stove(b);
		// Кожен проріз відкривається в кімнату. Уникаємо осей перегородок і комина.
		for (int x : new int[] {2, 4, 13, 15})
			window(b, p, x, 0, 2, NORTH);
		for (int x : new int[] {2, 5, 10, 14})
			window(b, p, x, 0, 7, NORTH);
		for (int x : new int[] {3, 10, 14})
			window(b, p, x, D - 1, 7, SOUTH);
		for (int x : new int[] {2, 13})
			window(b, p, x, D - 1, 2, SOUTH);
		for (int z : new int[] {3, 6}) {
			window(b, p, 0, z, 2, WEST);
			window(b, p, W - 1, z, 2, EAST);
			window(b, p, 0, z, 7, WEST);
			window(b, p, W - 1, z, 7, EAST);
		}
		// двері й ґанок
		b.door(DOOR, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		for (int x = DOOR - 2; x <= DOOR + 2; x++) {
			b.set(x, 0, -1, s(Blocks.STONE_BRICKS));
			b.set(x, 5, -1, Builder.slab(s(DecorBlocks.SHINGLES_SLAB), false));
		}
		for (int x : new int[] {DOOR - 2, DOOR + 2})
			for (int y = 1; y <= 4; y++)
				b.set(x, y, -1, s(Blocks.STRIPPED_DARK_OAK_LOG));
		b.set(DOOR, 4, -1, s(Blocks.CHAIN));
		b.set(DOOR, 3, -1, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(DOOR, 4, 0, Buildings.holyIcon(11, NORTH));
		// ---- низ: світлиця (захід)
		b.set(2, 1, 2, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(1, 1, 2, Builder.facing(s(DecorBlocks.LAVA), EAST));
		b.set(3, 1, 2, Builder.facing(s(DecorBlocks.LAVA), WEST));
		b.set(1, 1, 5, Builder.facing(s(DecorBlocks.LAVA), EAST));
		b.set(1, 1, 6, Builder.facing(s(DecorBlocks.LAVA), EAST));
		b.set(1, 3, 8, Buildings.holyIcon(3, EAST));
		b.set(2, 1, 5, s(DecorBlocks.KYLYM));
		b.set(2, 2, 2, VesselBlock.of(PotteryForm.JUG));
		b.set(1, 1, 8, Builder.slab(s(Blocks.DARK_OAK_SLAB), true));
		b.set(1, 2, 8, VesselBlock.of(PotteryForm.MAKITRA));
		b.set(1, 2, 9, Builder.facing(s(DecorBlocks.MYSNYK), EAST));
		// ---- низ: сіни
		b.set(6, 1, 9, Builder.facing(s(DecorBlocks.SKRYNIA), EAST));
		b.set(7, 4, 9, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		for (int z = 2; z <= 7; z++)
			b.set(8, 1, z, s(Blocks.BROWN_CARPET));
		b.set(9, 2, 9, Builder.facing(s(DecorBlocks.KOROMYSLO), NORTH));
		// ---- низ: спальня господаря (схід)
		b.bed(15, 1, 8, s(Blocks.RED_BED), SOUTH);
		b.set(12, 1, 9, Builder.facing(s(DecorBlocks.SKRYNIA), EAST));
		b.set(15, 1, 2, s(Blocks.BOOKSHELF));
		b.set(14, 1, 2, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		b.set(15, 3, 5, Builder.facing(s(DecorBlocks.SHCHYT), WEST));
		b.set(13, 1, 6, s(DecorBlocks.KYLYM_BLUE));
		b.set(12, 1, 3, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
		b.set(12, 2, 3, VesselBlock.of(PotteryForm.CUP));
		// ---- верх: кабінет
		b.set(DESK_X, DESK_Y, DESK_Z, Builder.facing(s(GraveContent.desk), SOUTH));
		b.set(DESK_X, DESK_Y, DESK_Z + 1, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		for (int x = 1; x <= 2; x++)
			for (int y = 6; y <= 7; y++)
				b.set(x, y, 9, s(Blocks.BOOKSHELF));
		b.set(1, 6, 6, Builder.facing(s(Blocks.LECTERN), EAST));
		b.set(7, 8, 1, Builder.facing(s(DecorBlocks.SHCHYT), SOUTH));
		b.set(5, 6, 9, Builder.facing(s(DecorBlocks.SKRYNIA), NORTH));
		b.set(6, 6, 2, Builder.slab(s(Blocks.DARK_OAK_SLAB), true));
		b.set(6, 7, 2, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true));
		if (p.towel >= 0)
			b.set(7, 7, 4, Builder.facing(s(HomeContent.towels[p.towel]), WEST));
		b.set(4, 6, 5, s(DecorBlocks.KYLYM));
		b.set(2, 9, 5, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		// ---- верх: сходовий майданчик
		b.set(10, 9, 8, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(10, 6, 8, s(Blocks.BROWN_CARPET));
		// ---- верх: світлиця доньки
		b.bed(14, 6, 2, s(Blocks.WHITE_BED), NORTH);
		b.container(CHEST_X, CHEST_Y, CHEST_Z, Builder.facing(s(DecorBlocks.SKRYNIA), WEST), Buildings.loot(c));
		b.set(13, 6, 9, Builder.facing(s(DecorBlocks.PRYADKA), EAST));
		b.set(15, 8, 9, Buildings.holyIcon(1, NORTH));
		b.set(14, 6, 6, s(DecorBlocks.KYLYM_BLUE));
		b.set(15, 9, 4, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(13, 6, 4, Builder.slab(s(Blocks.DARK_OAK_SLAB), true));
		b.set(13, 7, 4, VesselBlock.of(PotteryForm.JUG));
		if (p.towel >= 0)
			b.set(13, 8, 2, Builder.facing(s(HomeContent.towels[(p.towel + 1) % HomeContent.towels.length]), EAST));
		furnish(b, p);
	}

	private static void furnish(Builder b, Palette palette) {
		BlockState ledgerShelf = Builder.slab(s(Blocks.DARK_OAK_SLAB), true);
		// Їдальня — посуд на столі, скриня й невелика полиця біля печі.
		b.set(2, 1, 3, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		b.set(2, 1, 4, Builder.facing(s(DecorBlocks.STIL), EAST));
		b.set(2, 2, 4, VesselBlock.of(PotteryForm.CUP));
		b.set(1, 1, 7, Builder.facing(s(DecorBlocks.SKRYNIA), EAST));
		b.set(2, 3, 9, ledgerShelf);
		b.set(2, 4, 9, VesselBlock.of(PotteryForm.POT));
		b.set(2, 4, 4, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));

		// Сіни й спальня: одяг біля входу, письмовий куточок уздовж глухої стіни.
		b.set(6, 1, 1, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
		b.set(6, 2, 1, s(Blocks.POTTED_FERN));
		b.set(6, 2, 8, Builder.facing(s(DecorBlocks.KOROMYSLO), EAST));
		b.set(15, 1, 6, ledgerShelf);
		b.set(15, 2, 6, VesselBlock.of(PotteryForm.CUP));
		b.set(13, 1, 9, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		b.set(13, 2, 9, s(Blocks.POTTED_FERN));
		b.set(13, 8, 1, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON), SOUTH));

		// Кабінет і світлиця: відкриті полиці й тканини, доступ до квестових столу та скрині.
		b.set(6, 6, 1, s(Blocks.BOOKSHELF));
		b.set(6, 7, 1, s(Blocks.BOOKSHELF));
		b.set(2, 6, 7, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
		b.set(2, 7, 9, s(Blocks.BOOKSHELF));
		b.set(3, 6, 9, ledgerShelf);
		b.set(3, 7, 9, s(Blocks.POTTED_FERN));
		b.set(13, 6, 1, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
		b.set(15, 6, 8, ledgerShelf);
		b.set(15, 7, 8, VesselBlock.of(PotteryForm.CUP));
		b.set(14, 6, 7, s(Blocks.RED_CARPET));
		if (palette.towel >= 0)
			b.set(1, 3, 7, Builder.facing(s(HomeContent.towels[palette.towel]), EAST));
	}

	private static void stove(Builder b) {
		BlockState body = s(DecorBlocks.PICH);
		b.fill(3, 1, 8, 4, 2, 9, body);
		b.set(4, 1, 8, Builder.facing(s(DecorBlocks.PICH_CHELO), NORTH));
		b.set(4, 2, 8, Builder.facing(s(Blocks.WHITE_GLAZED_TERRACOTTA), NORTH));
		b.set(3, 3, 9, Builder.slab(s(Blocks.SMOOTH_QUARTZ_SLAB), false));
		int top = Buildings.roofTop(Culture.Roof.HIP, 4, 9, W, D, 10, true);
		b.fill(4, 3, 9, 4, 9, 9, body);
		b.fill(4, 10, 9, 4, top + 1, 9, s(Blocks.BRICKS));
		b.set(4, top + 2, 9, Builder.slab(s(Blocks.BRICK_SLAB), false));
	}

	private static void window(Builder b, Palette p, int x, int z, int y, Direction out) {
		for (int yy = y; yy <= y + 1; yy++)
			b.set(x, yy, z, s(Blocks.GLASS_PANE));
		int ox = x + out.getStepX(), oz = z + out.getStepZ();
		b.set(ox, y - 1, oz, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
		b.set(ox, y + 2, oz, Builder.stairs(s(Blocks.SPRUCE_STAIRS), out.getOpposite(), true));
		if (p.shutter != null) {
			Direction side = out.getClockWise();
			for (int offset : new int[] {-1, 1})
				for (int yy = y; yy <= y + 1; yy++)
					b.shutter(ox + side.getStepX() * offset, yy, oz + side.getStepZ() * offset, p.shutter, out.getOpposite());
		}
	}

	// ================================================================== точки

	static boolean is(Building b) {
		return b != null && b.type() == BuildingType.RICH_HOUSE && b.w() == W && b.d() == D;
	}

	static BlockPos at(Building manor, int x, int y, int z) {
		return manor.local(manor.hx() + x, y, manor.hz() + z);
	}

	static BlockPos desk(Building manor) { return at(manor, DESK_X, DESK_Y, DESK_Z); }

	static BlockPos chest(Building manor) { return at(manor, CHEST_X, CHEST_Y, CHEST_Z); }
}
