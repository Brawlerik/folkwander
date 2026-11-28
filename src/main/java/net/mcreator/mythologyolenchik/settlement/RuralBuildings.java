package net.mcreator.mythologyolenchik.settlement;

import java.util.List;
import java.util.Set;

import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.MillMechanisms;
import net.mcreator.mythologyolenchik.decor.RuralProps;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import static net.minecraft.core.Direction.*;

final class RuralBuildings {
	private RuralBuildings() {}

	static boolean applies(BuildingType type) {
		return type == BuildingType.GRANARY || type == BuildingType.BAKERY || type == BuildingType.WHEELWRIGHT || type == BuildingType.BATHHOUSE;
	}

	static BuildingType choose(Culture culture, int roll, int size, Set<BuildingType> built) {
		if (size < 5)
			return null;
		if (roll < 43 && !built.contains(BuildingType.GRANARY))
			return BuildingType.GRANARY;
		if (size >= 6 && roll >= 20 && roll < 70 && !built.contains(BuildingType.BAKERY))
			return BuildingType.BAKERY;
		if (size >= 7 && roll >= 43 && roll < 86 && !built.contains(BuildingType.WHEELWRIGHT))
			return BuildingType.WHEELWRIGHT;
		if (size >= 8 && roll >= (culture == Culture.POLISSIA || culture == Culture.NORD || culture == Culture.HUTSUL ? 67 : 76)
				&& !built.contains(BuildingType.BATHHOUSE))
			return BuildingType.BATHHOUSE;
		return null;
	}

	static int[] size(BuildingType type) {
		return switch (type) {
			case GRANARY -> new int[] {9, 7, 4};
			case BAKERY -> new int[] {11, 8, 4};
			case WHEELWRIGHT -> new int[] {11, 8, 4};
			case BATHHOUSE -> new int[] {9, 8, 4};
			default -> throw new IllegalArgumentException(type.name());
		};
	}

	static void build(Builder plot, Culture culture, BuildingType type, int w, int d, int h) {
		var p = culture.palette();
		Builder b = plot.shift(2, 0, 2);
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++)
				b.foundation(x, -1, z, p.foundation);
		int entrance = w / 2;
		for (int z = 0; z <= 1; z++)
			for (int x = entrance + 1; x <= entrance + 3; x++)
				plot.set(x, 0, z, p.path);
		switch (type) {
			case GRANARY -> {
				granaryExterior(b, culture, p, w, d, h);
				granary(b, p, w, d, h);
			}
			case BAKERY -> {
				bakeryExterior(b, culture, p, w, d, h);
				bakery(b, p, w, d, h);
			}
			case WHEELWRIGHT -> {
				workshopExterior(b, culture, p, w, d, h);
				workshop(b, p, w, d, h);
			}
			case BATHHOUSE -> {
				bathhouseExterior(b, culture, p, w, d, h);
				bathhouse(b, p, w, d, h);
			}
			default -> throw new IllegalArgumentException(type.name());
		}
		b.door(entrance, 1, 0, p.door, NORTH);
		b.set(entrance, h, 2, hanging());
	}

	private static void granaryExterior(Builder b, Culture culture, Culture.Palette p, int w, int d, int h) {
		BlockState timber = culture == Culture.TATAR ? p.wall : state(Blocks.STRIPPED_SPRUCE_LOG);
		BlockState column = Builder.axis(p.log, Axis.Y);
		BlockState stone = culture == Culture.TATAR ? p.foundation : state(Blocks.COBBLESTONE);
		Buildings.box(b, 0, 0, w - 1, d - 1, h + 1, timber, timber, p.planks);
		Buildings.plate(b, 0, 0, w - 1, d - 1, h + 1, p.planks);
		b.fill(0, 0, -2, w - 1, 0, -1, p.planks);
		b.fill(0, h + 1, -2, w - 1, h + 1, -1, Builder.axis(p.log, Axis.X));
		for (int x : new int[] {0, 2, w - 3, w - 1}) {
			b.foundation(x, -1, -2, stone);
			b.fill(x, 1, -2, x, h, -2, column);
			b.set(x, 1, -2, state(Blocks.CHISELED_STONE_BRICKS));
		}
		for (int x : new int[] {1, w - 2}) {
			b.set(x, h, -2, Builder.stairs(p.planksStairs, x == 1 ? WEST : EAST, true));
			b.set(x, 1, -1, state(MillMechanisms.FLOUR_SACK));
		}
		for (int x = w / 2 - 1; x <= w / 2 + 1; x++)
			b.set(x, 0, -2, Builder.stairs(p.planksStairs, SOUTH, false));
		for (int x : new int[] {2, w - 3}) {
			b.set(x, 3, 0, state(Blocks.IRON_BARS));
			b.set(x, 3, d - 1, state(Blocks.IRON_BARS));
			b.set(x, 4, -1, hanging());
		}
		Buildings.hip(b, state(Blocks.POLISHED_ANDESITE_STAIRS), state(Blocks.POLISHED_ANDESITE_SLAB), -1, -2, w, d, h + 2, null);
	}

	private static void bakeryExterior(Builder b, Culture culture, Culture.Palette p, int w, int d, int h) {
		int door = w / 2;
		BlockState wall = culture == Culture.TATAR ? p.wall : state(DecorBlocks.MAZANKA);
		BlockState brick = state(Blocks.BRICKS);
		BlockState beam = Builder.axis(state(Blocks.STRIPPED_OAK_LOG), Axis.X);
		Buildings.box(b, 0, 0, w - 1, d - 1, h, wall, wall, p.planks);
		b.walls(0, 0, 0, w - 1, 0, d - 1, brick);
		b.walls(0, 1, 0, w - 1, 1, d - 1, culture == Culture.TATAR ? p.stripe : state(Blocks.LIGHT_BLUE_TERRACOTTA));
		b.set(door, 0, 0, p.planks);
		Buildings.plate(b, 0, 0, w - 1, d - 1, h + 1, p.planks);
		Buildings.hip(b, state(DecorBlocks.CLAY_TILES_STAIRS), state(DecorBlocks.CLAY_TILES_SLAB), -1, -1, w, d, h + 1, null);

		b.fill(door - 1, 3, 0, door + 1, 3, 0, beam);
		b.fill(door - 1, 3, -1, door + 1, 3, -1, Builder.slab(state(DecorBlocks.CLAY_TILES_SLAB), true));
		b.set(door - 1, 2, -1, Builder.stairs(p.planksStairs, SOUTH, true));
		b.set(door + 1, 2, -1, Builder.stairs(p.planksStairs, SOUTH, true));
		b.fill(w - 4, 1, 0, w - 2, 1, 0, beam);
		b.fill(w - 4, 2, 0, w - 2, 2, 0, p.window);
		b.fill(w - 4, 3, 0, w - 2, 3, 0, brick);
		b.fill(w - 4, 1, -1, w - 2, 1, -1, Builder.slab(p.planksSlab, true));
		b.set(2, 2, 0, p.window);
		b.set(2, 3, 0, brick);
		b.set(2, 1, -1, Builder.slab(state(Blocks.BRICK_SLAB), true));
		b.set(0, 2, 3, p.window);
		b.set(w - 1, 2, 5, p.window);
		b.set(door - 2, 1, -1, state(MillMechanisms.FLOUR_SACK));
	}

	private static void workshopExterior(Builder b, Culture culture, Culture.Palette p, int w, int d, int h) {
		int bay = w - 4;
		BlockState frame = Builder.axis(state(Blocks.DARK_OAK_LOG), Axis.Y);
		BlockState planks = state(Blocks.SPRUCE_PLANKS);
		BlockState wall = culture == Culture.TATAR ? p.wall : planks;
		Buildings.box(b, 0, 0, w - 1, d - 1, h, wall, frame, p.planks);
		Buildings.plate(b, 0, 0, bay - 1, d - 1, h + 1, planks);
		var roof = p.copy();
		roof.roofStairs = state(DecorBlocks.SHINGLES_STAIRS);
		roof.roofSlab = state(DecorBlocks.SHINGLES_SLAB);
		roof.gable = planks;
		Buildings.gable(b, roof, -1, -1, bay, d, h + 1, false, false, null);

		b.air(bay, 1, 0, w - 2, h - 1, 0);
		b.air(w - 1, 1, 1, w - 1, h - 1, 3);
		b.fill(w - 1, 1, 4, w - 1, h, 4, frame);
		b.fill(bay, 1, 0, bay, h, 0, frame);
		b.fill(bay, h, 0, w - 1, h, 0, Builder.axis(frame, Axis.X));
		b.fill(bay, 0, 0, w - 1, 0, 3, state(Blocks.PACKED_MUD));
		for (int x = bay; x <= w; x++) {
			int height = h + (x <= bay + 1 ? 1 : 0);
			b.fill(x, height, -1, x, height, d, Builder.slab(roof.roofSlab, x == bay || x == bay + 2));
		}
		b.set(w - 2, 3, 0, Builder.stairs(state(Blocks.DARK_OAK_STAIRS), EAST, true));
		b.set(w - 1, 3, 1, Builder.stairs(state(Blocks.DARK_OAK_STAIRS), NORTH, true));
		b.set(w - 1, 3, 3, Builder.stairs(state(Blocks.DARK_OAK_STAIRS), SOUTH, true));
		b.set(2, 2, 0, p.window);
		b.set(3, h + 2, 0, state(Blocks.OAK_FENCE));
		b.set(0, 2, 4, p.window);
		b.set(0, 2, 5, p.window);
		b.set(1, 1, -1, Builder.axis(state(Blocks.STRIPPED_OAK_LOG), Axis.X));
		b.set(2, 1, -1, Builder.axis(state(Blocks.STRIPPED_OAK_LOG), Axis.X));
		b.set(w - 1, 1, 2, Builder.axis(p.log, Axis.Z));
	}

	private static void bathhouseExterior(Builder b, Culture culture, Culture.Palette p, int w, int d, int h) {
		int door = w / 2;
		BlockState logs = state(Blocks.SPRUCE_LOG);
		BlockState wall = culture == Culture.TATAR ? p.wall : logs;
		BlockState stone = state(Blocks.COBBLESTONE);
		Buildings.box(b, 0, 0, w - 1, d - 1, h, wall, logs, p.planks);
		b.walls(0, 0, 0, w - 1, 0, d - 1, stone);
		b.set(door, 0, 0, p.planks);
		for (int x : new int[] {0, w - 1})
			for (int y : new int[] {1, 3})
				b.set(x, y, -1, Builder.axis(logs, Axis.Z));
		b.set(2, 3, 0, p.window);
		b.set(w - 3, 3, 0, p.window);
		b.set(w - 1, 3, d - 3, p.window);
		b.fill(door - 1, 3, 0, door + 1, 3, 0, Builder.axis(state(Blocks.STRIPPED_SPRUCE_LOG), Axis.X));
		b.fill(door - 1, 0, -1, door + 1, 0, -1, state(Blocks.MOSSY_COBBLESTONE));
		Buildings.plate(b, 0, 0, w - 1, d - 1, h + 1, p.planks);
		BlockState shingles = state(DecorBlocks.SHINGLES_SLAB);
		for (int z = -1; z <= d; z++) {
			int inset = Math.min(z + 1, d - z);
			b.fill(-1, h + 1 + inset / 2, z, w, h + 1 + inset / 2, z, Builder.slab(shingles, inset % 2 == 1));
		}
		for (int z = 1; z < d - 1; z++) {
			int inset = Math.min(z + 1, d - z);
			int roofHeight = h + 1 + inset / 2;
			b.fill(0, h + 1, z, 0, roofHeight - 1, z, wall);
			b.fill(w - 1, h + 1, z, w - 1, roofHeight - 1, z, wall);
			if (inset % 2 == 1) {
				var closedEdge = shingles.setValue(BlockStateProperties.SLAB_TYPE, SlabType.DOUBLE);
				b.set(0, roofHeight, z, closedEdge);
				b.set(w - 1, roofHeight, z, closedEdge);
			}
		}
		b.fill(w, 1, d - 4, w, 1, d - 2, Builder.axis(logs, Axis.X));
		b.set(w, 2, d - 3, Builder.axis(logs, Axis.X));
		b.set(w, 1, 1, state(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		b.set(w, 1, 2, Builder.facing(state(DecorBlocks.BALIA), NORTH));
	}

	private static void granary(Builder b, Culture.Palette p, int w, int d, int h) {
		int back = d - 2;
		BlockState storage = Builder.facing(state(Blocks.BARREL), UP);
		BlockState sacks = state(MillMechanisms.FLOUR_SACK);
		BlockState post = Builder.axis(p.log, Axis.Y);
		String stock = "mythology_olenchik:chests/granary_stock";
		b.fill(1, 0, 1, w - 2, 0, back, p.planks);
		b.fill(3, 0, 1, w - 4, 0, back, state(Blocks.STRIPPED_SPRUCE_WOOD));
		for (int x : new int[] {1, w - 2}) {
			b.fill(x, 1, back, x, 3, back, post);
			b.fill(x, 3, 2, x, 3, back - 1, p.planks);
			b.container(x, 1, 2, storage, stock);
			b.container(x, 1, 3, storage, stock);
			b.set(x, 2, 3, sacks);
			b.set(x, 1, back - 1, state(CityDecorBlocks.SACK));
		}
		b.container(2, 1, back, storage, stock);
		b.container(3, 1, back, storage, stock);
		b.set(2, 2, back, sacks);
		b.set(3, 2, back, state(CityDecorBlocks.SACK));
		b.set(w - 3, 1, back, state(net.mcreator.mythologyolenchik.decor.DecorBlocks.STIH));
		b.set(w - 4, 1, back, state(Blocks.HAY_BLOCK));
		b.set(1, 1, 1, Builder.facing(state(Blocks.LECTERN), EAST));
		b.set(w - 2, 1, 1, Builder.facing(state(DecorBlocks.LAVA), WEST));
		b.set(w / 2, h, back - 1, hanging());
	}

	private static void bakery(Builder b, Culture.Palette p, int w, int d, int h) {
		int ovenRow = d - 2, right = w - 2;
		BlockState brick = state(Blocks.BRICKS), clay = state(DecorBlocks.PICH);
		b.fill(1, 0, 3, right, 0, ovenRow, state(Blocks.PACKED_MUD));
		b.fill(1, 0, ovenRow - 1, 4, 0, ovenRow, brick);
		b.fill(1, 1, ovenRow, 3, 2, ovenRow, clay);
		b.fill(1, 3, ovenRow, 3, 3, ovenRow, brick);
		b.set(2, 1, ovenRow, Builder.facing(state(DecorBlocks.PICH_CHELO), NORTH));
		b.fill(1, 4, ovenRow, 2, h + 2, ovenRow + 1, brick);
		b.fill(1, h + 3, ovenRow, 2, h + 5, ovenRow, brick);
		b.fill(1, h + 6, ovenRow, 2, h + 6, ovenRow, Builder.slab(state(Blocks.BRICK_SLAB), false));
		b.set(4, 1, ovenRow, p.planks);
		b.set(4, 2, ovenRow, VesselBlock.of(PotteryForm.MAKITRA));
		b.set(1, 1, 3, state(MillMechanisms.FLOUR_SACK));
		b.container(1, 1, 4, state(Blocks.BARREL), "mythology_olenchik:chests/bakery_grain");
		b.set(1, 2, 4, VesselBlock.of(PotteryForm.JUG));
		b.set(right, 1, 4, Builder.facing(state(DecorBlocks.BALIA), WEST));
		b.fill(right - 1, 1, 1, right, 1, 2, p.planks);
		b.set(right, 2, 2, state(CityDecorBlocks.BREAD_TRAY));
		b.set(right - 1, 2, 1, state(CityDecorBlocks.BREAD_TRAY));
		b.container(right, 1, ovenRow, state(Blocks.BARREL), "mythology_olenchik:chests/bakery_bread");
		b.fill(right - 2, 1, ovenRow, right - 1, 1, ovenRow, p.planks);
		b.set(right - 2, 2, ovenRow, VesselBlock.of(PotteryForm.CUP));
		b.set(right - 1, 2, ovenRow, state(CityDecorBlocks.BREAD_TRAY));
		b.set(right - 2, h, ovenRow - 1, hanging());
	}

	private static void workshop(Builder b, Culture.Palette p, int w, int d, int h) {
		int right = w - 2, back = d - 2;
		BlockState beam = Builder.axis(p.log, Axis.X);
		b.fill(1, 0, 2, 3, 0, back, state(Blocks.PACKED_MUD));
		b.fill(1, h, 4, right, h, 4, beam);
		b.set(w / 2, h - 1, 4, hanging());
		b.set(1, 1, 2, state(Blocks.CRAFTING_TABLE));
		b.set(1, 1, 3, Builder.facing(state(Blocks.STONECUTTER), EAST));
		b.set(1, 1, 4, Builder.facing(state(Blocks.BARREL), EAST));
		b.set(1, 1, 5, p.planks);
		b.set(1, 2, 5, Builder.facing(state(net.mcreator.mythologyolenchik.home.HomeContent.leaningBroom), EAST));
		b.set(right, 1, 2, Builder.facing(state(Blocks.GRINDSTONE), WEST));
		b.set(right, 1, 3, p.planks);
		b.set(right, 2, 3, Builder.facing(state(CityDecorBlocks.STOOL), WEST));
		b.fill(right - 3, 1, back, right, 1, back, beam);
		b.set(right - 1, 2, back, Builder.axis(state(Blocks.STRIPPED_OAK_LOG), Axis.X));
		b.set(right, 2, back, Builder.axis(p.log, Axis.X));
		b.set(2, 1, back, Builder.facing(state(Blocks.SMITHING_TABLE), NORTH));
		CityShops.frame(b, 1, 2, 2, EAST, Items.IRON_AXE);
		CityShops.frame(b, 1, 2, 3, EAST, Items.IRON_SHOVEL);
	}

	private static void bathhouse(Builder b, Culture.Palette p, int w, int d, int h) {
		int entrance = w / 2, partition = 3, back = d - 2;
		BlockState beam = Builder.axis(p.log, Axis.X), boards = p.planks;
		BlockState wet = state(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3);
		b.fill(1, 1, partition, w - 2, h, partition, boards);
		b.fill(1, h, partition, w - 2, h, partition, beam);
		b.air(entrance, 1, partition, entrance, 2, partition);
		b.door(entrance, 1, partition, p.door, NORTH);
		b.fill(1, 0, partition + 1, w - 2, 0, back, state(Blocks.STONE_BRICKS));
		for (int x = 4; x < w - 1; x++) {
			b.set(x, 1, back, boards);
			b.set(x, 2, back, Builder.slab(p.planksSlab, false));
			b.set(x, 1, back - 1, Builder.stairs(p.planksStairs, SOUTH, false));
		}
		b.set(1, 1, back, Builder.facing(state(Blocks.SMOKER), EAST));
		b.set(1, 1, back - 1, state(Blocks.COBBLESTONE));
		b.set(2, 1, back, state(Blocks.COBBLESTONE));
		b.fill(1, 2, back, 1, h + 4, back, state(Blocks.COBBLESTONE));
		b.set(2, 2, back, state(Blocks.COBBLESTONE_WALL));
		b.set(w - 2, 1, partition + 1, wet);
		b.set(w - 3, 1, partition + 1, Builder.facing(state(DecorBlocks.BALIA), WEST));
		b.set(1, 1, 1, Builder.facing(state(DecorBlocks.LAVA), EAST));
		b.set(w - 2, 1, 1, state(Blocks.BARREL));
		b.set(w - 2, 2, 1, VesselBlock.of(PotteryForm.JUG));
		if (p.towel >= 0)
			b.set(w - 2, 2, 2, Builder.facing(state(HomeContent.towels[p.towel]), WEST));
		b.set(entrance, h, partition + 1, hanging());
	}

	static BlockPos local(Building b, int x, int y, int z) {
		return b.local(b.hx() + x, y, b.hz() + z);
	}

	static BlockPos work(Building b) {
		int x = b.w() / 2;
		return switch (b.type()) {
			case BAKERY -> local(b, 2, 1, b.d() - 3);
			case WHEELWRIGHT -> local(b, 2, 1, 3);
			case BATHHOUSE -> local(b, x, 1, 2);
			default -> local(b, 3, 1, b.d() - 2);
		};
	}

	static List<BlockPos> storage(Building b) {
		return List.of(local(b, 2, 1, b.d() - 2), local(b, 1, 1, 2), local(b, b.w() - 2, 1, 2));
	}

	static BlockState state(Block b) { return b.defaultBlockState(); }

	private static BlockState hanging() {
		return state(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true);
	}
}

