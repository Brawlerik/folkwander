package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.decor.RuralProps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;

final class VillagePonds {
	static final int PROFILE = 2;
	private VillagePonds() {}

	// Width, length and shoreline geometry are part of the template, in blocks.
	enum Shape {
		ROUND(5, 6, 0), OVAL(5, 10, 0), LONG(4, 14, 1), PEAR(6, 11, 1),
		KIDNEY(7, 13, 2), TWIN(6, 15, 3), BROAD(8, 8, 0), BENT(5, 14, 2),
		CRESCENT(8, 12, 4), LAGOON(9, 16, 3), NARROW(3, 11, 2), INLET(9, 14, 4);

		final int half, length;
		private final boolean[][] water;

		Shape(int half, int length, int kind) {
			this.length = length * 5;
			int limit = half * 7;
			int max = half * 5 + 2;
			for (int z = 0; z < this.length; z++)
				for (int x = -limit; x <= limit; x++)
					if (outline(x, z, half, kind))
						max = Math.max(max, Math.abs(x));
			this.half = max;
			water = new boolean[2 * this.half + 1][this.length];
			for (int x = -this.half; x <= this.half; x++)
				for (int z = 0; z < this.length; z++)
					water[x + this.half][z] = outline(x, z, half, kind);
		}

		boolean water(int a, int b) {
			return a >= -half && a <= half && b >= 0 && b < length && water[a + half][b];
		}

		private boolean outline(double a, int b, int templateHalf, int kind) {
			double z = (b + .5) / length;
			if (z < 0 || z > 1)
				return false;
			double t = z * 2 - 1;
			double width = Math.sqrt(1 - t * t) * templateHalf * 5;
			double center = 0;
			switch (kind) {
				case 1 -> width *= .73 + .38 * z;
				case 2 -> center = Math.sin(z * Math.PI * 1.3) * templateHalf * 2.1 - templateHalf * .85;
				case 3 -> width *= .57 + .43 * Math.abs(Math.cos(Math.PI * (2 * z - .43)));
				case 4 -> {
					center = Math.sin(Math.PI * z) * templateHalf * 2.25;
					width *= 1 - .52 * Math.sin(z * Math.PI);
				}
				default -> { }
			}
			double ripple = Math.sin(b * .19 + kind * 1.3) * .8 + Math.sin(b * .47) * .35;
			return Math.abs(a - center - ripple) < Math.max(.8, width);
		}
	}

	static boolean eligible(ServerLevel l, SettlementData.Settlement village) {
		return eligible(l.getBiome(village.center), village.culture);
	}

	static boolean eligible(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome, Culture culture) {
		return biome.is(Biomes.FOREST) || biome.is(Biomes.BIRCH_FOREST) || biome.is(Biomes.OLD_GROWTH_BIRCH_FOREST)
				|| biome.is(Biomes.DARK_FOREST) || culture == Culture.NADDNIPRO && (biome.is(Biomes.PLAINS) || biome.is(Biomes.SUNFLOWER_PLAINS));
	}

	static boolean selected(long seed) {
		return RandomSource.create(seed ^ 0x504F4E444CL).nextInt(10) < 3;
	}

	static boolean bank(Shape shape, int a, int b) {
		return shape.water(a - 1, b) || shape.water(a + 1, b) || shape.water(a, b - 1) || shape.water(a, b + 1);
	}

	// Trees are permitted within the basin. Sample the terrain beneath them.
	static BlockPos ground(ServerLevel level, BlockPos column) {
		int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ()) - 1;
		int bottom = Math.max(level.getMinBuildHeight(), y - 32);
		BlockPos p = column.atY(y);
		while (p.getY() > bottom) {
			var state = level.getBlockState(p);
			if (!state.isAir() && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)
					&& !(state.canBeReplaced() && state.getFluidState().isEmpty()))
				break;
			p = p.below();
		}
		return p;
	}

	static void build(ServerLevel level, BlockPos mouth, Direction out, Shape shape, RandomSource random) {
		long seed = random.nextLong();
		int cursor = 0;
		while (cursor >= 0) {
			int next = buildSlice(level, mouth, out, shape, seed, cursor);
			if (next == cursor)
				throw new IllegalStateException("Unloaded pond footprint");
			cursor = next;
		}
	}

	// Finish the retaining banks first, then fill interior columns over several ticks.
	static int buildSlice(ServerLevel level, BlockPos mouth, Direction out, Shape shape, long seed, int cursor) {
		int width = shape.half * 2 + 3;
		int columns = width * (shape.length + 2);
		int budget = 512;
		for (; cursor < columns * 2 && budget > 0; cursor++) {
			int cell = cursor % columns;
			int a = cell % width - shape.half - 1, b = cell / width - 1;
			boolean water = shape.water(a, b);
			if ((cursor >= columns) != water || !water && !bank(shape, a, b))
				continue;
			BlockPos p = mouth.relative(out, b).relative(out.getClockWise(), a);
			if (!level.getChunkSource().hasChunk(p.getX() >> 4, p.getZ() >> 4))
				return cursor;
			budget--;
			RandomSource r = RandomSource.create(seed ^ p.asLong());
			buildColumn(level, p, out, shape, a, b, water, r);
		}
		return cursor == columns * 2 ? -1 : cursor;
	}

	private static void buildColumn(ServerLevel level, BlockPos p, Direction out, Shape shape, int a, int b,
			boolean water, RandomSource r) {
		BlockPos top = ground(level, p);
		if (water) {
			int canopy = level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ());
			for (int y = Math.max(top.getY() + 1, p.getY() + 1); y <= canopy + 2; y++) {
				BlockPos at = p.atY(y);
				var state = level.getBlockState(at);
				if (state.is(BlockTags.LOGS))
					level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
				else if (!state.isAir() && (state.is(BlockTags.LEAVES) || state.canBeReplaced()))
					level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
			}
			boolean inner = shape.water(a - 3, b) && shape.water(a + 3, b)
					&& shape.water(a, b - 3) && shape.water(a, b + 3);
			int depth = inner ? 3 : 1;
			level.setBlock(p.below(depth), Blocks.CLAY.defaultBlockState(), 2);
			for (int y = p.getY() - depth + 1; y <= p.getY(); y++)
				level.setBlock(p.atY(y), Blocks.WATER.defaultBlockState(), 2);
			for (int y = p.getY() + 1; y <= top.getY(); y++)
				level.setBlock(p.atY(y), Blocks.AIR.defaultBlockState(), 2);
			if (b > 3 && r.nextInt(inner ? 55 : 12) == 0) {
				if (inner)
					Farms.put(level, p.above(), Blocks.LILY_PAD.defaultBlockState());
				else
					level.setBlock(p, Blocks.SEAGRASS.defaultBlockState(), 2);
			}
			return;
		}
		int deck = Math.max(p.getY(), top.getY());
		for (int y = Math.min(top.getY(), p.getY() - 1); y < deck; y++) {
			BlockPos at = p.atY(y);
			if (level.getBlockState(at).canBeReplaced())
				level.setBlock(at, Blocks.PACKED_MUD.defaultBlockState(), 2);
		}
		p = p.atY(deck);
		if (level.getBlockState(p).is(BlockTags.LOGS))
			return;
		Farms.clearAbove(level, p);
		int roll = r.nextInt(11);
		var surface = roll >= 8 ? Blocks.SAND : Blocks.GRASS_BLOCK;
		level.setBlock(p, surface.defaultBlockState(), 2);
		if (b <= 1 && a >= -4 && a <= 3)
			return;
		if (roll < 3)
			Farms.put(level, p.above(), Builder.facing(RuralProps.reeds.defaultBlockState(), out));
		else if (roll < 6 && level.getBlockState(p.above()).canBeReplaced() && level.getBlockState(p.above(2)).canBeReplaced())
			DoublePlantBlock.placeAt(level, Blocks.TALL_GRASS.defaultBlockState(), p.above(), 2);
		else if (roll == 6)
			Farms.put(level, p.above(), Blocks.FERN.defaultBlockState());
		else if (roll == 7)
			Farms.put(level, p.above(), Blocks.BLUE_ORCHID.defaultBlockState());
	}
}
