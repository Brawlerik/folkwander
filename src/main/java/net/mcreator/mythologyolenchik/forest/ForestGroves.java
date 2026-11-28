package net.mcreator.mythologyolenchik.forest;

import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

final class ForestGroves extends Feature<NoneFeatureConfiguration> {
    private final boolean mimic;

    ForestGroves(boolean mimic) {
        super(NoneFeatureConfiguration.CODEC);
        this.mimic = mimic;
    }

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        BlockPos spot = context.origin();
        HiddenForests layout = HiddenForests.get();
        if (layout == null || layout.seed != context.level().getSeed()) return false;
        HiddenForests.Forest forest = layout.at(spot.getX(), spot.getZ());
        if (forest == null || forest.trails().distance(spot.getX(), spot.getZ(), null) < (mimic ? 4 : 7))
            return false;
        double depth = forest.norm(spot.getX(), spot.getZ());
        if (!mimic && depth > .95) return false;
        if (!ForestFeatures.dryGround(context, spot.getX(), spot.getZ())) return false;
        BlockPos root = spot.atY(ForestFeatures.terrain(context, spot.getX(), spot.getZ(), Heightmap.Types.OCEAN_FLOOR_WG) + 1);
        if (!ForestFeatures.soil(context.level().getBlockState(root.below()))) return false;
        return mimic ? disguise(context, root) : twisted(context, forest, root, depth);
    }

    private boolean disguise(FeaturePlaceContext<NoneFeatureConfiguration> context, BlockPos root) {
        RandomSource random = context.random();
        WorldGenLevel level = context.level();
        int wood = random.nextInt(3);
        int height = wood == 2 ? 7 : 5 + random.nextInt(3);
        int width = wood == 2 ? 2 : 1;
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        BlockState bark = ForestItems.entTrunk.defaultBlockState().setValue(ForestEnt.WOOD, wood);
        BlockState leaves = ForestItems.entCrown.defaultBlockState().setValue(ForestEnt.WOOD, wood);
        for (int dx = 0; dx < width; dx++)
            for (int dz = 0; dz < width; dz++) {
                BlockPos foot = root.offset(dx, 0, dz);
                if (!ForestFeatures.soil(level.getBlockState(foot.below()))) return false;
                for (int y = 0; y < height; y++) {
                    BlockPos pos = foot.above(y);
                    if (!ForestFeatures.soft(level.getBlockState(pos))) return false;
                    blocks.put(pos, bark);
                }
            }
        for (int h = -2; h <= 1; h++) {
            int radius = h >= 1 ? 1 : wood == 2 ? 3 : 2;
            for (int x = -radius; x <= radius; x++)
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) + Math.abs(z) > radius + (h == 0 ? 0 : 1)) continue;
                    BlockPos pos = root.offset(x, height + h, z);
                    if (ForestFeatures.soft(level.getBlockState(pos))) blocks.putIfAbsent(pos, leaves);
                }
        }
        write(level, blocks);
        return true;
    }

    private boolean twisted(FeaturePlaceContext<NoneFeatureConfiguration> context, HiddenForests.Forest forest, BlockPos root, double depth) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        Direction lean = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Direction side = lean.getClockWise();
        boolean elder = forest.character == HiddenForests.Character.ANCIENT;
        boolean old = depth < (elder ? .80 : .57) || forest.master;
        int patch = (int)(ForestFeatures.h(Math.floorDiv(root.getX(), 30), forest.key, Math.floorDiv(root.getZ(), 30)) & 3);
        if (random.nextInt(4) != 0) patch = switch (forest.character) {
            case TWISTED -> random.nextBoolean() ? 0 : 1;
            case ROTTEN -> 2;
            case MOSSY -> 3;
            case FORGOTTEN -> 1;
            case ANCIENT -> patch;
        };
        int height = forest.master ? 19 + random.nextInt(9) : old ? 11 + random.nextInt(4) + (elder ? 3 : 0) : 7 + random.nextInt(3);
        Block barkBlock = old ? (patch == 1 ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_WOOD) : Blocks.OAK_WOOD;
        BlockState bark = barkBlock.defaultBlockState();
        Map<BlockPos, BlockState> shape = new LinkedHashMap<>();
        BlockPos top = root;
        for (int h = 0; h <= height; h++) {
            int leanBy = h < 3 ? 0 : h < 6 ? 1 : h < 9 ? 2 : 3;
            BlockPos pos = root.above(h).relative(lean, leanBy);
            if (!ForestFeatures.soft(level.getBlockState(pos))) return false;
            if (pos.getX() != top.getX() || pos.getZ() != top.getZ()) {
                if (!ForestFeatures.soft(level.getBlockState(pos.below()))) return false;
                shape.put(pos.below(), bark);
            }
            shape.put(pos, bark);
            if (h <= (forest.master ? 8 : old ? 5 : 3) && ForestFeatures.soft(level.getBlockState(pos.relative(side))))
                shape.put(pos.relative(side), bark);
            if (forest.master && h < 5 && ForestFeatures.soft(level.getBlockState(pos.relative(lean.getOpposite()))))
                shape.put(pos.relative(lean.getOpposite()), bark);
            top = pos;
        }

        // Each old tree uses one crown palette, with bare limbs showing between foliage clusters.
        Block canopy = forest.master ? ForestItems.crownLeaves : ForestItems.gloamLeaves;
        for (Direction branch : new Direction[]{side, side.getOpposite(), lean, lean.getOpposite()}) {
            BlockPos joint = top.below(branch == lean ? 2 : 4);
            for (int distance = 1; distance <= (forest.master ? 7 : 5); distance++) {
                joint = joint.relative(branch);
                if (!ForestFeatures.soft(level.getBlockState(joint))) break;
                shape.put(joint, bark.setValue(BlockStateProperties.AXIS, branch.getAxis()));
                if (distance % 2 == 0) {
                    joint = joint.above();
                    if (!ForestFeatures.soft(level.getBlockState(joint))) break;
                    shape.put(joint, bark);
                }
            }
            if (old && branch == lean.getOpposite() || patch == 1 && branch == side) continue;
            crown(level, shape, joint.above(1), forest.master ? 5 : 3, canopy);
            BlockPos niche = joint.relative(branch);
            if (patch == 2 && old && branch == lean && ForestFeatures.soft(level.getBlockState(niche)))
                shape.put(niche, Blocks.SHROOMLIGHT.defaultBlockState());
        }
        crown(level, shape, top.above(), forest.master ? 5 : 3, canopy);
        for (Direction direction : Direction.Plane.HORIZONTAL)
            for (int n = 1; n <= (forest.master || forest.character == HiddenForests.Character.MOSSY ? 6 : 4); n++) {
                BlockPos column = root.relative(direction, n);
                int floor = ForestFeatures.terrain(context, column.getX(), column.getZ(), Heightmap.Types.OCEAN_FLOOR_WG);
                BlockPos pos = column.atY(floor + 1);
                if (Math.abs(floor + 1 - root.getY()) > 3 || !ForestFeatures.dryGround(context, column.getX(), column.getZ())
                        || !ForestFeatures.soft(level.getBlockState(pos))) break;
                shape.putIfAbsent(pos, bark.setValue(BlockStateProperties.AXIS, direction.getAxis()));
                if ((forest.master || n == 4) && ForestFeatures.soil(level.getBlockState(pos.below())))
                    shape.putIfAbsent(pos.below(), Blocks.ROOTED_DIRT.defaultBlockState());
            }
        write(level, shape);

        for (int i = 0; i < 16; i++) {
            int dx = random.nextInt(15) - 7, dz = random.nextInt(15) - 7;
            BlockPos column = root.offset(dx, 0, dz);
            if (forest.trails().distance(column.getX(), column.getZ(), null) < 3) continue;
            int floor = ForestFeatures.terrain(context, column.getX(), column.getZ(), Heightmap.Types.OCEAN_FLOOR_WG);
            BlockPos at = column.atY(floor + 1);
            if (!level.getBlockState(at).isAir() || !ForestFeatures.soil(level.getBlockState(at.below()))) continue;
            Block plant = switch (patch) {
                case 0 -> i < 5 ? Blocks.SWEET_BERRY_BUSH : Blocks.FERN;
                case 1 -> i < 5 ? Blocks.DEAD_BUSH : Blocks.FERN;
                case 2 -> i < 8 ? (i % 3 == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM) : Blocks.FERN;
                default -> i < 8 ? Blocks.MOSS_CARPET : Blocks.FERN;
            };
            if (plant == Blocks.DEAD_BUSH && !plant.defaultBlockState().canSurvive(level, at)) plant = Blocks.FERN;
            if (plant == Blocks.MOSS_CARPET) level.setBlock(at.below(), Blocks.MOSS_BLOCK.defaultBlockState(), 2);
            level.setBlock(at, plant.defaultBlockState(), 2);
        }
        return true;
    }

    private static void crown(WorldGenLevel level, Map<BlockPos, BlockState> shape, BlockPos center, int radius, Block plant) {
        BlockState state = plant.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++)
                for (int dy = -1; dy <= 1; dy++) {
                    if (dx * dx + dz * dz + 3 * dy * dy > radius * radius + 1) continue;
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (ForestFeatures.soft(level.getBlockState(pos))) shape.putIfAbsent(pos, state);
                }
    }

    private static void write(WorldGenLevel level, Map<BlockPos, BlockState> blocks) {
        for (Map.Entry<BlockPos, BlockState> part : blocks.entrySet()) {
            BlockState previous = level.getBlockState(part.getKey());
            if (previous.is(BlockTags.LOGS) && !part.getValue().is(BlockTags.LOGS)) continue;
            level.setBlock(part.getKey(), part.getValue(), 2);
        }
    }
}
