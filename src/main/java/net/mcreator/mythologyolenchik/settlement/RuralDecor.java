package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.MillMechanisms;
import net.mcreator.mythologyolenchik.decor.RuralProps;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.minecraft.core.Direction.*;
import static net.mcreator.mythologyolenchik.settlement.RuralBuildings.state;

final class RuralDecor {
	private RuralDecor() {}

	static void plot(Builder b, Culture c, BuildingType type, int w, int d, int h, int pw, int pd, int hx, int hz, int door) {
		var p = c.palette();
		long hash = b.world(0, 0, 0).asLong() * 31;
		if (type == BuildingType.PUSTKA) {
			for (int z = 2; z < pd - 1; z += 3)
				put(b, pw - 2, 1, z, state(Blocks.FERN));
			return;
		}
		if (Village.isHouse(type) && Buildings.wideYard(type, d, pd)) {
			yard(b, c, p, type, w, d, h, pw, pd, hx, hz, hash);
			return;
		}
		switch (type) {
			case SMITHY -> {
				put(b, pw - 2, 1, 1, state(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
				put(b, 1, 1, hz + 2, state(Blocks.BARREL));
				put(b, pw - 2, 1, hz + 1, state(Blocks.RAW_IRON_BLOCK));
				put(b, pw - 2, 1, hz + 2, state(Blocks.COAL_BLOCK));
			}
			case MILL -> {
				if (w >= 13 && h == 7)
					return; // eastern side is reserved for the waterwheel
				put(b, 1, 1, hz + 2, state(Blocks.BARREL));
				put(b, 1, 1, hz + 3, state(MillMechanisms.FLOUR_SACK));
			}
			default -> { }
		}
	}

	private static void yard(Builder b, Culture c, Palette p, BuildingType type, int w, int d, int h, int pw, int pd, int hx, int hz, long hash) {
		int back = hz + d;
		
		put(b, 1, 1, hz + 3, state(Blocks.BARREL));
		put(b, 1, 2, hz + 3, state(Blocks.FLOWER_POT));
		put(b, pw - 2, 1, hz - 1, state(Blocks.POTTED_OXEYE_DAISY));
		
		if (c.ukrainian) {
			put(b, hx - 1, Math.max(2, h - 1), hz + 2, net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.HERBS, WEST));
			put(b, pw - 4, 1, back + 1, VesselBlock.of(PotteryForm.MAKITRA));
		}
		if ((hash >>> 21 & 3) != 0 && back + 3 < pd - 1)
			clothesline(b, pw - 2, back + 2, pd);
		cellar(b, p, d, pw, pd);
	}

	static void manor(Builder b, Culture c, int pw, int pd, int hz, int door) {
		var p = c.palette();
		for (int x : new int[] {door - 3, door + 3}) {
			for (int y = 1; y <= 3; y++)
				put(b, x, y, 0, Builder.axis(p.post, Axis.Y));
			put(b, x, 4, 0, Builder.slab(p.roofSlab, false));
			put(b, x, 1, 1, state(Blocks.LANTERN));
		}
		for (int x = door - 2; x <= door + 2; x++)
			put(b, x, 3, 0, Builder.axis(p.log, Axis.X));
		put(b, 1, 1, 2, Builder.facing(state(DecorBlocks.LAVA), EAST));
		put(b, pw - 2, 1, 2, VesselBlock.of(PotteryForm.JUG));
		put(b, pw - 2, 1, hz, Builder.facing(state(net.mcreator.mythologyolenchik.home.HomeContent.leaningBroom), WEST));
		if (pd - hz - ViyManor.D >= 10) {
			int back = hz + ViyManor.D + 2;
			Builder annex = b.shift(1, 0, back);
			annex.air(0, 1, 0, 5, 5, 4);
			Buildings.box(annex, 0, 0, 5, 4, 3, p.planks, p.post, p.planks);
			Buildings.roof(annex, p, Culture.Roof.GABLE, -1, 0, 6, 4, 4, true, null);
			annex.door(5, 1, 2, p.door, EAST);
			annex.set(3, 2, 4, p.window);
			annex.bed(1, 1, 2, state(Blocks.BROWN_BED), NORTH);
			annex.set(2, 1, 3, state(Blocks.BARREL));
			annex.set(3, 1, 3, Builder.facing(state(DecorBlocks.LAVA), NORTH));
			annex.set(2, 3, 2, state(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
			// Connect the annex door to the side lane without blocking the vegetable path.
			for (int x = 7; x <= pw / 2 + 1; x++) {
				b.set(x, 0, back + 2, p.path);
				b.air(x, 1, back + 2, x, 2, back + 2);
			}
		}
	}

	private static void clothesline(Builder b, int x, int z, int pd) {
		if (z + 3 >= pd - 1)
			return;
		for (int end : new int[] {z, z + 3})
			for (int y = 1; y <= 3; y++)
				b.set(x, y, end, state(Blocks.SPRUCE_FENCE));
		for (int dz = 1; dz <= 2; dz++)
			b.set(x, 3, z + dz, Builder.facing(state(RuralProps.laundry), EAST)
					.setValue(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.LEFT, dz == 1)
					.setValue(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.RIGHT, dz == 2));
	}

	static void cellar(Builder plot, Palette p, int depth, int pw, int pd) {
		if (pd - depth != 25 || pw < 15)
			return;

		// Вхід — у задній частині двору, одразу за городом (город закінчується на pd - 15).
		// Двері дивляться на північ, сходи йдуть ПРЯМО на південь і виводять просто в комору (без повороту).
		int x = 5, z = pd - 12;
		Builder b = plot.shift(x, 0, z);
		BlockState stone = state(Blocks.STONE_BRICKS), rubble = state(Blocks.COBBLESTONE);
		BlockState moss = state(Blocks.MOSSY_STONE_BRICKS);
		BlockState beam = Builder.axis(state(Blocks.STRIPPED_SPRUCE_LOG), Axis.X);
		BlockState post = Builder.axis(state(Blocks.STRIPPED_SPRUCE_LOG), Axis.Y);
		BlockState boards = state(Blocks.SPRUCE_PLANKS);
		BlockState dirt = state(Blocks.DIRT), grass = state(Blocks.GRASS_BLOCK);
		BlockState step = Builder.stairs(state(Blocks.STONE_BRICK_STAIRS), NORTH, false);
		String stock = "mythology_olenchik:chests/cellar_food";

		// ---- комора: внутрішність x = -2..3, z = 5..9, підлога y = -5, повітря -4..-2, стеля -1
		b.fill(-3, -6, 4, 4, -1, 10, stone);
		b.air(-2, -4, 5, 3, -2, 9);
		for (int col = -2; col <= 3; col++)
			for (int row = 5; row <= 9; row++)
				b.set(col, -5, row, (col == 0 || col == 1) ? state(Blocks.PACKED_MUD) : (col + row) % 3 == 0 ? stone : state(Blocks.COARSE_DIRT));
		for (int row = 5; row <= 9; row++) {
			b.set(-3, -3, row, row % 2 == 0 ? moss : rubble);
			b.set(4, -3, row, row % 3 == 0 ? moss : rubble);
		}
		for (int row : new int[] {6, 8})
			b.fill(-2, -1, row, 3, -1, row, beam);

		// ---- сходи: 5 сходинок прямо вниз; стеля спускається разом зі сходами, тож над ними насипано горб
		for (int row = 0; row <= 4; row++) {
			int y = -row;
			b.fill(-1, Math.min(-5, y - 1), row, 2, y + 3, row, row == 4 ? stone : rubble);
			b.fill(-1, y, row, -1, y + 2, row, moss);
			b.fill(2, y, row, 2, y + 2, row, stone);
			b.fill(0, y, row, 1, y, row, step);
			b.air(0, y + 1, row, 1, y + 2, row);
			b.fill(-1, y + 3, row, 2, y + 3, row, row == 0 ? beam : rubble);
		}
		// горб над сходами: схил від 4 блоків над дверима до рівня двору над коморою
		for (int row = 0; row <= 3; row++) {
			int top = 4 - row;
			for (int col = -2; col <= 3; col++) {
				boolean side = col == -2 || col == 3;
				int t = side ? top - 1 : top;
				int from = side ? 1 : 4 - row;
				for (int y = from; y < t; y++)
					b.set(col, y, row, dirt);
				if (t >= 1)
					b.set(col, t, row, grass);
			}
		}

		// ---- портал: стовпи, двійні двері, балка й дашок із плит
		for (int col : new int[] {-1, 2})
			b.fill(col, 1, -1, col, 2, -1, post);
		b.air(0, 1, -1, 1, 2, -1);
		b.door(0, 1, -1, state(Blocks.SPRUCE_DOOR), NORTH);
		b.door(1, 1, -1, state(Blocks.SPRUCE_DOOR), NORTH);
		b.fill(-1, 3, -1, 2, 3, -1, beam);
		b.fill(-2, 4, -1, 3, 4, -1, Builder.slab(state(Blocks.SPRUCE_SLAB), false));
		b.set(-1, 2, -2, CityDecorBlocks.wallLamp(NORTH));

		// ТЗ II.12: різні льохи — за місцем ділянки (однаково в усіх чанках). Середній прохід x = 0..1 вільний.
		long hash = plot.world(0, 0, 0).asLong() * 0x9E3779B97F4A7C15L;
		int kind = (int) Math.floorMod(hash >>> 17, 4);
		switch (kind) {
			case 0 -> {
				// комора: діжки з харчами, полиці з посудом, ящики
				for (int row : new int[] {5, 7, 9})
					b.container(-2, -4, row, Builder.facing(state(Blocks.BARREL), EAST), stock);
				for (int row : new int[] {6, 8}) {
					b.set(-2, -4, row, boards);
					b.set(-2, -3, row, row == 6 ? VesselBlock.of(PotteryForm.POT) : VesselBlock.of(PotteryForm.JUG));
				}
				b.set(3, -4, 5, CityDecorBlocks.crate(2));
				b.set(3, -4, 6, CityDecorBlocks.crate(0));
				b.set(3, -3, 5, CityDecorBlocks.crate(1));
				for (int row = 7; row <= 9; row++) {
					b.set(3, -4, row, boards);
					b.set(3, -3, row, row == 8 ? VesselBlock.of(PotteryForm.MAKITRA) : VesselBlock.of(PotteryForm.JAR));
				}
			}
			case 1 -> {
				// соління й квас: діжки обабіч, банки на них, у кінці — лава
				for (int row = 5; row <= 9; row += 2)
					for (int col : new int[] {-2, 3}) {
						b.container(col, -4, row, Builder.facing(state(Blocks.BARREL), col < 0 ? EAST : WEST), stock);
						b.set(col, -3, row, VesselBlock.of(PotteryForm.JAR));
					}
				b.set(0, -4, 9, Builder.facing(state(DecorBlocks.LAVA), NORTH));
			}
			case 2 -> {
				// овочевий льох: засіки й ящики ліворуч, мішки й сіно праворуч, на задній стіні — сушене зілля
				for (int row = 5; row <= 9; row++)
					b.set(-2, -4, row, row % 2 == 0 ? state(Blocks.COMPOSTER).setValue(ComposterBlock.LEVEL, 6) : CityDecorBlocks.crate(row % 3));
				b.set(3, -4, 5, state(CityDecorBlocks.SACK));
				b.set(3, -4, 6, state(CityDecorBlocks.SACK));
				b.set(3, -3, 5, state(CityDecorBlocks.SACK));
				b.container(3, -4, 7, Builder.facing(state(Blocks.BARREL), WEST), stock);
				b.set(3, -4, 9, state(Blocks.HAY_BLOCK));
				b.set(-1, -2, 9, net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.HERBS, NORTH));
				b.set(2, -2, 9, net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.HERBS, NORTH));
			}
			default -> {
				// льодовня: стіни обкладено кригою, під нею — риба й м'ясо на холоді
				for (int row = 5; row <= 9; row++) {
					b.set(-3, -3, row, state(Blocks.PACKED_ICE));
					b.set(4, -3, row, state(Blocks.PACKED_ICE));
					b.set(-2, -5, row, state(Blocks.PACKED_ICE));
					b.set(3, -5, row, state(Blocks.PACKED_ICE));
				}
				b.container(-2, -4, 5, Builder.facing(state(Blocks.BARREL), EAST), stock);
				b.container(-2, -4, 7, Builder.facing(state(Blocks.BARREL), EAST), stock);
				b.set(-2, -4, 9, state(Blocks.SNOW_BLOCK));
				b.set(3, -4, 5, state(Blocks.SNOW_BLOCK));
				b.set(3, -4, 8, state(Blocks.POWDER_SNOW_CAULDRON));
				b.set(3, -4, 9, state(Blocks.PACKED_ICE));
			}
		}
		// схованка: у кожному четвертому льосі одна цеглина задньої стіни — мохова, за нею ніша зі скринькою
		if ((hash >>> 41 & 3) == 0) {
			b.set(1, -3, 10, moss);
			b.container(1, -3, 11, Builder.facing(state(Blocks.CHEST), NORTH), "minecraft:chests/simple_dungeon");
			b.set(1, -2, 11, stone);
			b.set(1, -4, 11, stone);
		}
		// світло — настінні ліхтарі над полицями, не на рівні голови в проході
		b.set(-2, -2, 6, CityDecorBlocks.wallLamp(EAST));
		b.set(3, -2, 8, CityDecorBlocks.wallLamp(WEST));
		// вхід: поріг перед дверима — рівна стежка, над нею нічого; стежка поперек двору сполучає льох із городньою доріжкою
		for (int col = 0; col <= 1; col++) {
			b.set(col, 0, -2, p.path);
			b.air(col, 1, -2, col, 3, -2);
		}
		for (int col = x; col <= pw - 3; col++) {
			plot.set(col, 0, z - 2, p.path);
			plot.air(col, 1, z - 2, col, 3, z - 2);
		}
	}

	/** Deliberately outside the main work surface, and tied to the actual resident roster. */
	static void workyard(ServerLevel l, Building b, List<Profession> professions) {
		if (!Buildings.wideYard(b.type(), b.d(), b.pd()) || b.pw() < 14)
			return;
		int z = b.hz() + b.d();
		if (professions.contains(Profession.POTTER)) {
			put(l, b.local(1, 2, 0), VesselBlock.of(PotteryForm.JUG));
			put(l, b.local(1, 2, 1), VesselBlock.of(PotteryForm.CUP));
		}
		if (professions.contains(Profession.WEAVER)) {
			put(l, b.local(1, 1, z + 1), state(CityDecorBlocks.CLOTH_BOLTS));
			put(l, b.local(2, 1, z + 1), net.mcreator.mythologyolenchik.decor.Retired.basket());
		}
		if (professions.contains(Profession.BEEKEEPER)) {
			put(l, b.local(b.pw() - 2, 1, z + 2), state(DecorBlocks.VULYK));
			put(l, b.local(b.pw() - 2, 1, z + 3), state(Blocks.POPPY));
		}
		if (professions.contains(Profession.CARPENTER) || professions.contains(Profession.COOPER)) {
			put(l, b.local(1, 1, z + 2), state(net.mcreator.mythologyolenchik.home.HomeContent.leaningBroom));
			put(l, b.local(2, 1, z + 2), state(Blocks.OAK_PLANKS));
		}
		if (professions.contains(Profession.HERBALIST)) {
			put(l, b.local(1, 1, z + 1), state(Blocks.BARREL));
			put(l, b.local(1, 2, z + 1), net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.HERBS, NORTH));
		}
	}

	static SettlerEntity.Plan laundryPlan(ServerLevel level, SettlerEntity resident, Building home, int hour) {
		if (level.isRaining() || resident.child() || hour != 11 || !Buildings.wideYard(home.type(), home.d(), home.pd())
				|| (resident.homeIndex() + Village.day(level)) % 3 != 0)
			return null;
		int z = home.hz() + home.d() + 3;
		BlockPos line = home.local(home.pw() - 4, 3, z);
		if (!level.isLoaded(line) || !net.mcreator.mythologyolenchik.decor.YardItems.vacant(level, line))
			return null;
		return new SettlerEntity.Plan(home.local(home.pw() - 3, 1, z), SettlerEntity.WASH, .8F,
				net.mcreator.mythologyolenchik.decor.YardItems.shirt, false, false);
	}

	private static void put(Builder b, int x, int y, int z, BlockState state) {
		if (b.inChunk(x, y, z) && b.get(x, y, z).isAir())
			b.set(x, y, z, state);
	}

	private static void put(ServerLevel l, BlockPos p, BlockState state) {
		if (l.isLoaded(p) && l.isEmptyBlock(p))
			l.setBlock(p, state, 3);
	}
}

