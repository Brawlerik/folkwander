package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.settlement.Farms.Farm;
import net.mcreator.mythologyolenchik.settlement.Farms.Field;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;

import static net.mcreator.mythologyolenchik.settlement.Farms.*;

final class Farmyard {
	private Farmyard() {
	}

	enum Style {
		SMALL("малий наділ", 6, 13, false),
		FAMILY("родинний наділ", 9, 19, true),
		FALLOW("занедбаний наділ", 8, 17, false),
		LARGE("заможне господарство", 11, 24, true);

		final String title;
		final int width, length;
		final boolean secondGarden;

		Style(String title, int width, int length, boolean secondGarden) {
			this.title = title;
			this.width = width;
			this.length = length;
			this.secondGarden = secondGarden;
		}

		static Style forVillage(Settlement village, RandomSource random) {
			return switch (random.nextInt(6)) {
				case 0 -> FALLOW;
				case 1 -> village.buildings.size() < 6 ? SMALL : FAMILY;
				case 2 -> village.buildings.size() >= 8 ? LARGE : FAMILY;
				default -> FAMILY;
			};
		}
	}

	static Farm plan(Style style, BlockPos origin, Direction out, long seed) {
		Farm farm = new Farm();
		farm.layoutVersion = 2;
		farm.o = origin;
		farm.out = out;
		Field field = new Field();
		field.a0 = 2;
		field.a1 = field.a0 + style.width - 1;
		field.b0 = 7;
		field.b1 = field.b0 + style.length - 1;
		field.trim = style == Style.FALLOW ? new int[] {4, 0, 0, 6} : new int[] {0, 3, 4, 1};
		field.state = SOWN;
		field.crop = style == Style.LARGE && (seed & 1) == 0 ? "corn" : "wheat";
		farm.fields.add(field);
		farm.fw = field.a1 + 3;
		farm.bEnd = Math.max(field.b1 + 4, style == Style.SMALL ? 26 : 28);
		return farm;
	}

	/** Only reserve land used by the yard, crops, marks or working turnarounds. */
	private static boolean uses(Farm farm, Style style, int a, int b) {
		Field field = farm.fields.get(0);
		return RuralFarm.barnArea(style, a, b) || track(farm, a, b)
				|| a >= -14 && a <= -3 && b >= 1 && b <= 14
				|| a >= field.a0 && a <= field.a1 + 2 && b >= field.b0 && b <= field.b1 + 4
				|| a >= -11 && a <= -4 && b >= 15 && b <= farm.bEnd - 1
				|| (style == Style.LARGE || style == Style.FAMILY) && a >= -13 && a <= -12 && b >= 15 && b <= 19;
	}

	// The wide parts are working headlands; the rest of the yard connects to one spine.
	private static boolean track(Farm farm, int a, int b) {
		Field field = farm.fields.get(0);
		return a >= -2 && a <= 0 && b >= 0 && b <= field.b1 + 4
				|| a >= 1 && a <= field.a1 && (b == field.b0 - 3 || b >= field.b1 + 2 && b <= field.b1 + 3)
				|| a >= -12 && a <= -3 && (b == 12 || b == 20)
				|| a == -7 && b >= 13 && b <= 19
				|| a == -11 && b >= 2 && b <= 4 || a >= -4 && a <= -3 && b == 3;
	}

	/** 0 dry and usable, 1 obstructed, 2 watched by a player, 3 unloaded. */
	static int validate(ServerLevel level, Settlement village, SettlementData data, Farm farm, Style style) {
		var area = farm.area();
		if (RuralOutskirts.occupies(village, area) || WaysideSites.occupies(data, area))
			return 1;
		for (int x = (int) area.minX >> 4; x <= ((int) area.maxX - 1) >> 4; x++)
			for (int z = (int) area.minZ >> 4; z <= ((int) area.maxZ - 1) >> 4; z++)
				if (!level.getChunkSource().hasChunk(x, z))
					return 3;
		BlockPos center = farm.cell(-6, M + 4);
		int outskirts = Math.max(15, village.radius - 27);
		for (Settlement neighbor : data.all())
			if (neighbor != village && horizontalDistance(center, neighbor.center) < (neighbor.radius + 36) * (neighbor.radius + 36))
				return 1;
		int penY = ground(level, center).getY();
		int[][] heights = new int[farm.fw + 16][farm.bEnd + 1];
		int barnY = RuralFarm.hasBarn(style) ? ground(level, farm.cell(-12, 3)).getY() : 0;
		for (int a = -16; a < farm.fw; a++)
			for (int b = 0; b <= farm.bEnd; b++) {
				if (!uses(farm, style, a, b))
					continue;
				BlockPos surface = ground(level, farm.cell(a, b));
				if (inBuilding(village, surface, 1) || horizontalDistance(surface, village.center) < outskirts * outskirts)
					return 1;
				BlockState soil = level.getBlockState(surface);
				if (!naturalSoil(soil) || !clear(level, surface, 2))
					return 1;
				int y = surface.getY();
				boolean pen = a >= -11 && a <= -3 && b >= M + 1 && b <= M + 7;
				if (pen && (Math.abs(y - penY) > 1 || !clear(level, surface, 4)))
					return 1;
				boolean barn = RuralFarm.barnArea(style, a, b);
				if (barn && (Math.abs(y - barnY) > 1 || !clear(level, surface, 5)))
					return 1;
				int placedY = pen ? penY : barn ? barnY : y;
				heights[a + 16][b] = placedY;
				if (a > -16 && uses(farm, style, a - 1, b) && Math.abs(placedY - heights[a + 15][b]) > 1
						|| b > 0 && uses(farm, style, a, b - 1) && Math.abs(placedY - heights[a + 16][b - 1]) > 1)
					return 1;
				if (style == Style.LARGE && a >= -13 && a <= -9 && b >= 2 && b <= 4 && !clear(level, surface, 4))
					return 1;
			}
		for (var player : level.players())
			if (horizontalDistance(center, player.blockPosition()) < 30 * 30)
				return 2;
		return 0;
	}

	private static boolean naturalSoil(BlockState state) {
		return state.is(net.minecraft.tags.BlockTags.DIRT) && !state.is(Blocks.MUD)
				&& !state.is(Blocks.MUDDY_MANGROVE_ROOTS);
	}

	private static boolean clear(ServerLevel level, BlockPos ground, int height) {
		if (!level.getFluidState(ground).isEmpty())
			return false;
		for (int y = 1; y <= height; y++) {
			BlockState above = level.getBlockState(ground.above(y));
			if (!above.canBeReplaced() || !above.getFluidState().isEmpty())
				return false;
		}
		return true;
	}

	private static boolean inBuilding(Settlement village, BlockPos pos, int pad) {
		for (var building : village.buildings) {
			var box = building.box();
			if (pos.getX() >= box.minX() - pad && pos.getX() <= box.maxX() + pad
					&& pos.getZ() >= box.minZ() - pad && pos.getZ() <= box.maxZ() + pad)
				return true;
		}
		return false;
	}

	private static int horizontalDistance(BlockPos a, BlockPos b) {
		int x = a.getX() - b.getX(), z = a.getZ() - b.getZ();
		return x * x + z * z;
	}

	private record Route(BlockPos pos, Route previous, int length, int priority) {
	}

	/** Finds a walkable dry spur and stops at an existing village street. */
	static List<BlockPos> approach(ServerLevel level, Settlement village, Farm farm) {
		BlockPos start = ground(level, farm.cell(-1, 0));
		Block road = village.culture.palette().path.getBlock();
		int[] streets = village.extra.getIntArray("Streets");
		var frontier = new PriorityQueue<>(Comparator.comparingInt(Route::priority));
		Map<Long, Integer> steps = new HashMap<>();
		frontier.add(new Route(start, null, 0, 0));
		steps.put(start.asLong(), 0);
		while (!frontier.isEmpty() && steps.size() < 3600) {
			Route current = frontier.remove();
			BlockPos pos = current.pos();
			if (steps.get(pos.asLong()) != current.length())
				continue;
			if (current.length() > 0 && street(level.getBlockState(pos), road, pos, streets)
					&& horizontalDistance(pos, village.center) <= (village.radius + 4) * (village.radius + 4)) {
				List<BlockPos> result = new ArrayList<>();
				for (Route part = current.previous(); part != null; part = part.previous())
					result.add(part.pos());
				return result;
			}
			if (current.length() >= 100)
				continue;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos column = pos.relative(d);
				double[] local = farm.local(net.minecraft.world.phys.Vec3.atCenterOf(column));
				if (local[1] >= 0 || !level.getChunkSource().hasChunk(column.getX() >> 4, column.getZ() >> 4))
					continue;
				BlockPos next = ground(level, column);
				BlockState surface = level.getBlockState(next);
				if (Math.abs(next.getY() - pos.getY()) > 1 || horizontalDistance(next, start) > 92 * 92
						|| inBuilding(village, next, 0) || !clear(level, next, 2)
						|| !(naturalSoil(surface) || street(surface, road, next, streets)))
					continue;
				long key = next.asLong();
				int length = current.length() + 1;
				if (length >= steps.getOrDefault(key, Integer.MAX_VALUE))
					continue;
				steps.put(key, length);
				int remaining = Math.abs(next.getX() - village.center.getX()) + Math.abs(next.getZ() - village.center.getZ());
				frontier.add(new Route(next, current, length, length + remaining));
			}
		}
		return List.of();
	}

	private static boolean street(BlockState surface, Block localRoad, BlockPos pos, int[] streets) {
		if (surface.is(Blocks.DIRT_PATH))
			return true;
		if (!surface.is(localRoad))
			return false;
		for (int i = 0; i + 3 < streets.length; i += 4)
			if (pos.getX() >= streets[i] && pos.getX() <= streets[i + 2] && pos.getZ() >= streets[i + 1] && pos.getZ() <= streets[i + 3])
				return true;
		return streets.length == 0 && localRoad != Blocks.COARSE_DIRT;
	}

	static void buildPaths(ServerLevel level, Farm farm, List<BlockPos> approach) {
		int offset = 0;
		for (BlockPos surface : approach)
			path(level, surface, ++offset % 7 == 0);
		for (int a = -12; a < farm.fw; a++)
			for (int b = 0; b <= farm.bEnd; b++)
				if (track(farm, a, b))
					path(level, ground(level, farm.cell(a, b)), a < -2 && (a + b) % 5 == 0);
	}

	private static void path(ServerLevel level, BlockPos surface, boolean worn) {
		clearAbove(level, surface);
		level.setBlock(surface, (worn ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH).defaultBlockState(), 3);
	}

	static void plots(ServerLevel level, Farm farm, Style style, RandomSource random) {
		// Low vegetable rows behind the pen, with a water runnel between each pair.
		garden(level, farm, -6, Blocks.BEETROOTS, random);
		if (style.secondGarden)
			garden(level, farm, -11, style == Style.LARGE ? Blocks.CARROTS : Blocks.POTATOES, random);
		else {
			place(level, farm, -10, 16, Blocks.PUMPKIN.defaultBlockState());
			place(level, farm, -9, 18, Blocks.PUMPKIN.defaultBlockState());
		}
		for (int a = -11; a <= -4; a++)
			for (int b = 21; b < farm.bEnd; b++) {
				if (a == -11 && b <= 22 || a >= -5 && b >= farm.bEnd - 2)
					continue;
				BlockPos g = ground(level, farm.cell(a, b));
				clearAbove(level, g);
				boolean rough = random.nextInt(4) != 0;
				Block dirt = style == Style.FALLOW && rough ? Blocks.ROOTED_DIRT : rough ? Blocks.COARSE_DIRT : Blocks.DIRT;
				level.setBlock(g, dirt.defaultBlockState(), 3);
				if (b == 21 && a >= -6 && a <= -4 && style != Style.FALLOW)
					till(level, g);
				else if (style != Style.FALLOW && b >= farm.bEnd - (a == -10 ? 3 : 5) && a >= -10 && a <= -7 && (a != -7 || b % 2 == 0))
					; // скошена смуга: блок «стерня» прибрано (ТЗ VI.13), лишається гола земля
				else if (random.nextInt(style == Style.FALLOW ? 2 : 6) == 0)
					put(level, g.above(), (random.nextBoolean() ? Blocks.GRASS : Blocks.DEAD_BUSH).defaultBlockState());
			}
		Field field = farm.fields.get(0);
		int edge = field.a1 + 2;
		for (int b = field.b0 + 1; b <= field.b1 - 2; b++) {
			if (b < field.b0 + (style == Style.FALLOW ? 4 : 7) || style == Style.LARGE && b >= field.b1 - 5)
				place(level, farm, edge, b, DecorBlocks.POLE_FENCE.defaultBlockState());
			else if ((b + edge) % 3 == 0)
				place(level, farm, edge, b, (random.nextBoolean() ? Blocks.GRASS : Blocks.FERN).defaultBlockState());
		}
		place(level, farm, edge - 1, field.b1 - 4, Builder.facing(SettlementContent.scarecrow.defaultBlockState(), farm.out.getOpposite()));
		place(level, farm, 1, field.b0 + 2, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
		if (style != Style.SMALL)
			place(level, farm, edge, field.b0, Builder.facing(DecorBlocks.KHREST.defaultBlockState(), farm.out.getOpposite()));
	}

	private static void garden(ServerLevel level, Farm farm, int a, Block block, RandomSource random) {
		CropBlock crop = (CropBlock) block;
		for (int b = 15; b <= 19; b++) {
			BlockPos channel = ground(level, farm.cell(a + 1, b));
			clearAbove(level, channel);
			if (b == 17)
				level.setBlock(channel, Blocks.WATER.defaultBlockState(), 3);
			else
				level.setBlock(channel, Blocks.DIRT_PATH.defaultBlockState(), 3);
			for (int row : new int[] {a, a + 2}) {
				if (row == a + 2 && b == 19)
					continue;
				BlockPos g = ground(level, farm.cell(row, b));
				clearAbove(level, g);
				till(level, g);
				put(level, g.above(), crop.getStateForAge(2 + random.nextInt(crop.getMaxAge() - 1)));
			}
		}
	}

	static void supplyCorner(ServerLevel level, Farm farm, Style style) {
		place(level, farm, -3, 2, Blocks.BARREL.defaultBlockState());
		place(level, farm, -8, 1, CityDecorBlocks.SACK.defaultBlockState());
		place(level, farm, -4, 1, CityDecorBlocks.crate(2));
		place(level, farm, -13, 13, Blocks.WATER_CAULDRON.defaultBlockState());
		if (style != Style.LARGE)
			place(level, farm, -12, 13, DecorBlocks.BALIA.defaultBlockState());
		place(level, farm, -9, 13, Blocks.COMPOSTER.defaultBlockState());
		RuralFarm.barn(level, farm, style);
		RuralFarm.hayShelter(level, farm, style);
	}

	private static void place(ServerLevel level, Farm farm, int a, int b, BlockState state) {
		BlockPos g = ground(level, farm.cell(a, b));
		clearAbove(level, g);
		put(level, g.above(), state);
	}
}

