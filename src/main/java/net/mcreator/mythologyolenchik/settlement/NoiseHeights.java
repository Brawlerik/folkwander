package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Ті самі колонки, що getBaseHeight, але сусідні точки використовують спільні зрізи шуму. */
final class NoiseHeights extends NoiseChunk {
	private static final DensityFunctions.BeardifierOrMarker EMPTY = new DensityFunctions.BeardifierOrMarker() {
		public double compute(net.minecraft.world.level.levelgen.DensityFunction.FunctionContext context) { return 0; }
		public double minValue() { return 0; }
		public double maxValue() { return 0; }
	};
	private NoiseHeights(int cells, RandomState random, int x, int z, NoiseSettings noise, NoiseGeneratorSettings settings) {
		super(cells, random, x, z, noise, EMPTY, settings, fluids(settings), Blender.empty());
	}

	private static Aquifer.FluidPicker fluids(NoiseGeneratorSettings settings) {
		Aquifer.FluidStatus lava = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
		Aquifer.FluidStatus water = new Aquifer.FluidStatus(settings.seaLevel(), settings.defaultFluid());
		return (x, y, z) -> y < Math.min(-54, settings.seaLevel()) ? lava : water;
	}

	static int[][] sample(RandomState random, int x0, int z0, NoiseGeneratorSettings settings, LevelHeightAccessor height) {
		NoiseSettings noise = settings.noiseSettings().clampToHeightAccessor(height);
		int width = noise.getCellWidth(), cellHeight = noise.getCellHeight(), cells = 16 / width;
		NoiseHeights sampler = new NoiseHeights(cells, random, x0, z0, noise, settings);
		int[][] out = new int[16][];
		sampler.initializeForFirstCellX();
		try {
			for (int cx = 0; cx < cells; cx++) {
				sampler.advanceCellX(cx);
				for (int cz = 0; cz < cells; cz++) {
					int x = x0 + cx * width, z = z0 + cz * width;
					int floor = noise.minY() - 1, surface = floor;
					boolean foundSurface = false, foundFloor = false;
					for (int cy = noise.height() / cellHeight - 1; cy >= 0 && !foundFloor; cy--) {
						sampler.selectCellYZ(cy, cz);
						for (int dy = cellHeight - 1; dy >= 0; dy--) {
							int y = noise.minY() + cy * cellHeight + dy;
							sampler.updateForY(y, dy / (double) cellHeight);
							sampler.updateForX(x, 0);
							sampler.updateForZ(z, 0);
							BlockState block = sampler.getInterpolatedState();
							if (block == null)
								block = settings.defaultBlock();
							if (!foundSurface && Heightmap.Types.WORLD_SURFACE_WG.isOpaque().test(block)) {
								surface = y;
								foundSurface = true;
							}
							if (Heightmap.Types.OCEAN_FLOOR_WG.isOpaque().test(block)) {
								floor = y;
								foundFloor = true;
								break;
							}
						}
					}
					out[cx + cz * 4] = new int[] {floor, Math.max(floor, surface)};
				}
				sampler.swapSlices();
			}
		} finally {
			sampler.stopInterpolation();
		}
		return out;
	}
}
