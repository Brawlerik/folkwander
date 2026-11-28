package net.mcreator.mythologyolenchik.forest;

import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.List;

/** Ознаки світогенерації прихованих лісів: стежки, прадавні дуби, повалені дерева й пні. */
public final class ForestFeatures {
	private ForestFeatures() {
	}

	static boolean soil(BlockState s) {
		return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.PODZOL) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.MOSS_BLOCK) || s.is(Blocks.ROOTED_DIRT) || s.is(Blocks.MYCELIUM);
	}

	static boolean soft(BlockState s) {
		return s.isAir() || s.canBeReplaced() || s.is(BlockTags.LEAVES) || s.is(Blocks.MOSS_CARPET) || s.is(BlockTags.FLOWERS) || s.is(BlockTags.SAPLINGS) || s.is(Blocks.SWEET_BERRY_BUSH);
	}

	static long h(long x, long y, long z) {
		return HiddenForests.mix(x * 0x9E3779B97F4A7C15L ^ y * 0xBF58476D1CE4E5B9L ^ z * 0x94D049BB133111EBL);
	}

	static double h01(long x, long y, long z) {
		return (h(x, y, z) >>> 11) * 0x1.0p-53;
	}

	// ================================================================ стежки

	static int terrain(FeaturePlaceContext<NoneFeatureConfiguration> ctx, int x, int z, Heightmap.Types type) {
		return ctx.chunkGenerator().getBaseHeight(x, z, type, ctx.level(),
				ctx.level().getLevel().getChunkSource().randomState()) - 1;
	}

	static boolean dryGround(FeaturePlaceContext<NoneFeatureConfiguration> ctx, int x, int z) {
		return terrain(ctx, x, z, Heightmap.Types.OCEAN_FLOOR_WG) == terrain(ctx, x, z, Heightmap.Types.WORLD_SURFACE_WG);
	}

	/** Малює справжній граф стежок у межах свого чанка. Дерева не ростуть на втоптаній землі. */
	public static final class Trail extends Feature<NoneFeatureConfiguration> {
		public Trail() {
			super(NoneFeatureConfiguration.CODEC);
		}

		@Override
		public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
			HiddenForests layout = HiddenForests.get();
			if (layout == null || layout.seed != ctx.level().getSeed())
				return false;
			WorldGenLevel level = ctx.level();
			int x0 = (ctx.origin().getX() >> 4) << 4, z0 = (ctx.origin().getZ() >> 4) << 4;
			if (!layout.blocksRoad(x0 + 8, z0 + 8, 34)) return false;
			boolean any = false;
			HiddenForests.Forest[] forests = {layout.cell(Math.floorDiv(x0 + 8, HiddenForests.CELL), Math.floorDiv(z0 + 8, HiddenForests.CELL)), layout.master()};
			for (HiddenForests.Forest f : forests) {
				if (f == null)
					continue;
				List<HiddenForests.Trails.Seg> segs = f.trails().touching(x0 - 3, z0 - 3, x0 + 18, z0 + 18);
				for (HiddenForests.Trails.Seg s : segs)
					any |= paint(level, f, s, x0, z0);
			}
			return any;
		}

		private static boolean paint(WorldGenLevel level, HiddenForests.Forest f, HiddenForests.Trails.Seg s, int x0, int z0) {
			BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
			boolean any = false;
			double half = s.width == 1 ? 0.6 : s.width == 2 ? 1.05 : 1.55;
			double soft = half + 0.6;
			int n = s.xs.length;
			for (int dx = 0; dx < 16; dx++)
				for (int dz = 0; dz < 16; dz++) {
					int x = x0 + dx, z = z0 + dz;
					if (x < s.minX || x > s.maxX || z < s.minZ || z > s.maxZ)
						continue;
					double best = Double.MAX_VALUE, along = 0;
					for (int i = 0; i + 1 < n; i++) {
						double d = HiddenForests.Trails.segDist(x + 0.5, z + 0.5, s.xs[i], s.zs[i], s.xs[i + 1], s.zs[i + 1]);
						if (d < best) {
							best = d;
							along = (i + 0.5) / (n - 1);
						}
					}
					double d = Math.sqrt(best);
					if (d > soft)
						continue;
					double keep = d <= half ? 1.0 : 0.55;
					if (s.kind == HiddenForests.Trails.FORK && along > 0.6)
						keep *= 1 - (along - 0.6) / 0.45; // глухе відгалуження поступово зникає
					if (s.kind == HiddenForests.Trails.OLD_ROAD)
						keep *= 0.55; // стара, заросла дорога
					if (s.kind == HiddenForests.Trails.ANIMAL)
						keep *= 0.81;
					if (h01(x, s.id, z) >= keep)
						continue;
					int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
					p.set(x, y, z);
					BlockState g = level.getBlockState(p);
					if (!soil(g) && !g.is(Blocks.DIRT_PATH))
						continue;
					if (!level.getFluidState(p.above()).isEmpty())
						continue;
					BlockState above = level.getBlockState(p.above());
					if (!above.isAir() && !above.canBeReplaced())
						continue;
					if (!above.isAir())
						level.setBlock(p.above(), Blocks.AIR.defaultBlockState(), 2);
					// Persistent differences in wear make alternate routes readable on the ground.
					double wear = h01(x, f.key, z);
					Block tread = s.kind == HiddenForests.Trails.OLD_ROAD && wear < .35 ? Blocks.MOSSY_COBBLESTONE
							: s.kind == HiddenForests.Trails.FORK && wear < .28 ? Blocks.PODZOL
							: s.kind == HiddenForests.Trails.LOOP && wear < .24 ? Blocks.COARSE_DIRT
							: s.kind == HiddenForests.Trails.ANIMAL && wear < .63 ? Blocks.COARSE_DIRT
							: Blocks.DIRT_PATH;
					if (!g.is(Blocks.DIRT_PATH) || tread == Blocks.DIRT_PATH) level.setBlock(p, tread.defaultBlockState(), 2);
					any = true;
				}
			return any;
		}
	}

	// ================================================================ прадавній дуб

	/** Велетенське старе дерево головного лісу: розлогий корінь, товстий стовбур, важкі гілки. */
	public static final class AncientOak extends Feature<NoneFeatureConfiguration> {
		public AncientOak() {
			super(NoneFeatureConfiguration.CODEC);
		}

		@Override
		public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
			WorldGenLevel level = ctx.level();
			RandomSource r = ctx.random();
			BlockPos origin = ctx.origin();
			int x0 = origin.getX(), z0 = origin.getZ();
			if (!dryGround(ctx, x0, z0)) return false;
			BlockPos o = origin.atY(terrain(ctx, x0, z0, Heightmap.Types.OCEAN_FLOOR_WG) + 1);
			if (!soil(level.getBlockState(o.below())) || !soft(level.getBlockState(o))) return false;
			HiddenForests layout = HiddenForests.get();
			if (layout != null) {
				HiddenForests.Forest f = layout.at(o.getX(), o.getZ());
				if (f != null && f.trails().distance(o.getX(), o.getZ(), null) < 7)
					return false; // не перегороджувати стежку
			}
			double tr = 1.6 + r.nextDouble() * 0.8;
			int hgt = 16 + r.nextInt(9);
			// ґрунт має бути рівним під усім стовбуром
			for (int i = 0; i < 8; i++) {
				double a = i * Math.PI / 4;
				int x = o.getX() + (int) Math.round(Math.cos(a) * (tr + 1)), z = o.getZ() + (int) Math.round(Math.sin(a) * (tr + 1));
				int floor = terrain(ctx, x, z, Heightmap.Types.OCEAN_FLOOR_WG);
				if (Math.abs(floor + 1 - o.getY()) > 2 || !dryGround(ctx, x, z)) return false;
			}
			BlockState log = Blocks.DARK_OAK_LOG.defaultBlockState();
			BlockState wood = Blocks.DARK_OAK_WOOD.defaultBlockState();
			BlockState leaves = ForestItems.crownLeaves.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
			// стовбур із розширеною основою
			for (int y = -2; y < hgt; y++) {
				double t = Math.max(0, y) / (double) hgt;
				double flare = Math.max(0, 1 - Math.max(0, y) / 4.0);
				double rr = tr * (1 + 0.7 * flare * flare) * (1 - 0.3 * t);
				int ri = (int) Math.ceil(rr);
				for (int dx = -ri; dx <= ri; dx++)
					for (int dz = -ri; dz <= ri; dz++) {
						double d = Math.sqrt(dx * dx + dz * dz);
						double wob = 0.25 * Math.sin(Math.atan2(dz, dx) * 5 + y * 0.4);
						if (d > rr + wob)
							continue;
						BlockPos p = o.offset(dx, y, dz);
						if (y < 0 || soft(level.getBlockState(p)) || soil(level.getBlockState(p))
								|| level.getBlockState(p).is(BlockTags.LOGS))
							level.setBlock(p, d > rr - 1.1 && y < 3 ? wood : log, 2);
					}
			}
			// коріння, що розповзається по землі
			int roots = 5 + r.nextInt(3);
			double ra0 = r.nextDouble() * Math.PI * 2;
			for (int i = 0; i < roots; i++) {
				double a = ra0 + i * Math.PI * 2 / roots + (r.nextDouble() - 0.5) * 0.5;
				int len = 4 + r.nextInt(4);
				for (int s = 0; s <= len; s++) {
					double dd = tr * 1.4 + s;
					int x = (int) Math.round(Math.cos(a) * dd), z = (int) Math.round(Math.sin(a) * dd);
					int floor = terrain(ctx, o.getX() + x, o.getZ() + z, Heightmap.Types.OCEAN_FLOOR_WG);
					if (Math.abs(floor - o.getY()) > 6 || !dryGround(ctx, o.getX() + x, o.getZ() + z)) break;
					BlockPos p = o.offset(x, 0, z).atY(floor + 1);
					Direction.Axis ax = Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? Direction.Axis.X : Direction.Axis.Z;
					BlockState st = s < 2 ? wood : log.setValue(RotatedPillarBlock.AXIS, ax);
					BlockState here = level.getBlockState(p);
					if (soft(here) || soil(here))
						level.setBlock(p, st, 2);
				}
			}
			// гілки й крона
			int branches = 4 + r.nextInt(3);
			double ba0 = r.nextDouble() * Math.PI * 2;
			for (int i = 0; i < branches; i++) {
				double a = ba0 + i * Math.PI * 2 / branches + (r.nextDouble() - 0.5) * 0.6;
				int by = (int) (hgt * (0.5 + r.nextDouble() * 0.38));
				int len = 4 + r.nextInt(4);
				double rise = 0.35 + r.nextDouble() * 0.35;
				double x = 0, y = by, z = 0;
				BlockPos previous = o.above(by);
				for (int s = 0; s <= len + (int) tr; s++) {
					x = Math.cos(a) * s;
					z = Math.sin(a) * s;
					y = by + s * rise;
					Direction.Axis ax = rise > 0.9 ? Direction.Axis.Y : Math.abs(Math.cos(a)) > Math.abs(Math.sin(a)) ? Direction.Axis.X : Direction.Axis.Z;
					BlockPos p = o.offset((int) Math.round(x), (int) Math.round(y), (int) Math.round(z));
					BlockState branch = log.setValue(RotatedPillarBlock.AXIS, ax);
					BlockPos elbow = new BlockPos(p.getX(), previous.getY(), previous.getZ());
					for (BlockPos part : new BlockPos[]{elbow, elbow.atY(p.getY()), p})
						if (soft(level.getBlockState(part))) level.setBlock(part, branch, 2);
					previous = p;
				}
				blob(level, o.offset((int) Math.round(x), (int) Math.round(y) + 1, (int) Math.round(z)), 3.0 + r.nextDouble(), leaves, r);
			}
			blob(level, o.above(hgt), 4.0 + r.nextDouble() * 0.6, leaves, r);
			// лози на стовбурі
			for (int i = 0; i < 18; i++) {
				double a = r.nextDouble() * Math.PI * 2;
				int y = 2 + r.nextInt(Math.max(1, hgt - 4));
				Direction face = Direction.fromYRot(Math.toDegrees(a));
				int d = (int) Math.ceil(tr * (1 - 0.3 * y / (double) hgt)) + 1;
				BlockPos p = o.offset(face.getStepX() * d, y, face.getStepZ() * d);
				for (int k = 0; k < 2 + r.nextInt(5) && level.getBlockState(p).isAir(); k++) {
					BlockPos back = p.relative(face.getOpposite());
					if (!level.getBlockState(back).is(BlockTags.LOGS))
						break;
					level.setBlock(p, Blocks.VINE.defaultBlockState().setValue(VineBlock.getPropertyForFace(face.getOpposite()), true), 2);
					p = p.below();
				}
			}
			return true;
		}

		private static void blob(WorldGenLevel level, BlockPos c, double rad, BlockState leaves, RandomSource r) {
			int ri = (int) Math.ceil(rad);
			for (int dx = -ri; dx <= ri; dx++)
				for (int dy = -ri + 1; dy <= ri - 1; dy++)
					for (int dz = -ri; dz <= ri; dz++) {
						double d = Math.sqrt(dx * dx + dy * dy * 1.9 + dz * dz);
						double n = (h01(c.getX() + dx, c.getY() + dy, c.getZ() + dz) - 0.5) * 1.2;
						if (d > rad + n)
							continue;
						BlockPos p = c.offset(dx, dy, dz);
						BlockState s = level.getBlockState(p);
						if (s.isAir() || s.canBeReplaced())
							level.setBlock(p, leaves, 2);
					}
		}
	}

	// ================================================================ повалене дерево й пень

	/** Повалений мохнатий стовбур або старий пень — орієнтири, які ліс любить повторювати. */
	public static final class FallenLog extends Feature<NoneFeatureConfiguration> {
		public FallenLog() {
			super(NoneFeatureConfiguration.CODEC);
		}

		@Override
		public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
			WorldGenLevel level = ctx.level();
			RandomSource r = ctx.random();
			BlockPos o = ctx.origin();
			BlockState ground = level.getBlockState(o.below());
			if (!soil(ground) || !soft(level.getBlockState(o)))
				return false;
			Block[] kinds = {Blocks.OAK_LOG, Blocks.OAK_LOG, Blocks.DARK_OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG};
			BlockState log = kinds[r.nextInt(kinds.length)].defaultBlockState();
			if (r.nextInt(10) < 3) {
				// пень
				int hh = 1 + r.nextInt(2);
				for (int y = 0; y < hh; y++)
					level.setBlock(o.above(y), log, 2);
				if (r.nextBoolean())
					level.setBlock(o.above(hh), Blocks.MOSS_CARPET.defaultBlockState(), 2);
				else if (r.nextBoolean())
					level.setBlock(o.above(hh), Blocks.BROWN_MUSHROOM.defaultBlockState(), 2);
				return true;
			}
			Direction dir = r.nextBoolean() ? Direction.EAST : Direction.SOUTH;
			int len = 4 + r.nextInt(4);
			for (int i = 0; i < len; i++) {
				BlockPos p = o.relative(dir, i);
				BlockState below = level.getBlockState(p.below());
				if (!soft(level.getBlockState(p)) || !(soil(below) || below.is(BlockTags.LOGS)))
					return false;
			}
			BlockState lying = log.setValue(BlockStateProperties.AXIS, dir.getAxis());
			for (int i = 0; i < len; i++) {
				BlockPos p = o.relative(dir, i);
				level.setBlock(p, lying, 2);
				BlockPos top = p.above();
				if (level.getBlockState(top).isAir() || level.getBlockState(top).canBeReplaced()) {
					int k = r.nextInt(10);
					if (k < 5)
						level.setBlock(top, Blocks.MOSS_CARPET.defaultBlockState(), 2);
					else if (k < 6)
						level.setBlock(top, (r.nextBoolean() ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState(), 2);
					else
						level.setBlock(top, Blocks.AIR.defaultBlockState(), 2);
				}
			}
			// вивернутий корінь на одному кінці
			if (r.nextBoolean()) {
				BlockPos end = o.relative(dir.getOpposite());
				if (soft(level.getBlockState(end)))
					level.setBlock(end, Blocks.ROOTED_DIRT.defaultBlockState(), 2);
				if (soft(level.getBlockState(end.above())))
					level.setBlock(end.above(), Blocks.ROOTED_DIRT.defaultBlockState(), 2);
			}
			return true;
		}
	}
}
