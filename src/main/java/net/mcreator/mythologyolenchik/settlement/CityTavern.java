package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.util.RandomSource;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import static net.minecraft.core.Direction.*;

/**
 * Шинок у мурах: двоповерхова кам'яниця врівень із сусідами (раніше — сільська хата з колод посеред кам'яної вулиці).
 * Унизу — та сама зала, що й у сільському шинку (Buildings.tavernInside: шинквас на x = 8, столи й лави на місцях
 * Village.TAV_SEATS), тож шинкар, гості й робота за шинквасом не змінюються. Нагорі — житло шинкаря й комора.
 * Рамка — будівля (w × d, двері на w / 2).
 */
final class CityTavern {
	private CityTavern() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	static void build(Builder b, Culture c, Culture.Palette p, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		BlockState plaster = s(c == Culture.TATAR ? Blocks.SMOOTH_SANDSTONE : Blocks.YELLOW_TERRACOTTA);
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), plaster, s(Blocks.POLISHED_ANDESITE));
		CityHalls.windows(b, w, d, 2, true, cx - 1, cx + 1);
		// стійка шинквасу стоїть під вікнами бічної стіни праворуч — там глухо
		for (int z = 1; z < d - 1; z++)
			b.set(w - 1, 2, z, s(Blocks.STONE_BRICKS));
		for (int x = 0; x < w; x++) { // міжповерховий пояс і цоколь
			b.set(x, 4, 0, s(Blocks.POLISHED_ANDESITE));
			b.set(x, 4, d - 1, s(Blocks.POLISHED_ANDESITE));
		}
		// вхід: дубові двері в кам'яному порталі, над ними — карниз
		b.set(cx, 3, 0, s(Blocks.CHISELED_STONE_BRICKS));
		b.door(cx, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		b.set(cx - 1, 3, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), EAST, true));
		b.set(cx + 1, 3, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), WEST, true));
		// двоє великих вікон зали — ліхтарі над ними, щоб увечері було видно, що шинок відчинений
		for (int x : new int[] {2, w - 3})
			b.set(x, 3, -1, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(NORTH));
		CityShops.sign(b, cx + 2, 3, -1, "Шинок");
		// зала — як у сільському шинку (стеля на y = 4, ліхтарі — на y = 3)
		Buildings.tavernInside(b, c, p, w, d, 3, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
		// сходи нагору — уздовж лівої стіни, за столами
		CityHalls.flight(b, 1, 0, 3); // x = 1 у залі вільний (лави — з x = 2)
		// нагорі: ліжко шинкаря, скриня, стіл і комора з діжками
		int y = 5;
		b.bed(w - 3, y, d - 3, p.bed, SOUTH);
		if (c.ukrainian)
			b.set(w - 4, y, d - 2, Builder.facing(s(DecorBlocks.SKRYNIA), NORTH));
		else
			b.chest(w - 4, y, d - 2, NORTH, "minecraft:chests/village/village_plains_house");
		b.set(cx, y, d - 2, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(cx - 1, y, d - 2, Builder.facing(s(DecorBlocks.LAVA), EAST));
		for (int z = 2; z <= 4; z++) {
			b.set(w - 2, y, z, Builder.facing(s(Blocks.BARREL), WEST));
			if (z != 3)
				b.set(w - 2, y + 1, z, Builder.facing(s(Blocks.BARREL), WEST));
		}
		b.set(cx + 1, y, 2, Builder.axis(s(Blocks.HAY_BLOCK), net.minecraft.core.Direction.Axis.Y));
		CityHalls.lamp(b, cx, E - 1, d / 2);
		CityHalls.lamp(b, 3, E - 1, 3);
		// дах — черепиця гребенем уздовж вулиці, комин над кухнею (позаду шинквасу)
		CityHalls.ridge(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), plaster);
		CityHouses.chimney(b, w - 4 - (w % 2 == 0 ? 1 : 0), d - 1, E + d / 2 + 2); // у задній стіні, між вікнами
	}
}
