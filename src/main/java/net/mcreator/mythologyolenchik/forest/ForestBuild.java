package net.mcreator.mythologyolenchik.forest;

import net.minecraft.tags.BlockTags;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * Спільні будівельні прийоми для споруд прихованих лісів (Claude).
 * Усе детерміноване (лише хеш від координат), бо кожен чанк добудовує свій шматок споруди окремо.
 */
final class ForestBuild {
    private ForestBuild() {}

    static final int OAK = 0, DARK = 1, SPRUCE = 2, BIRCH = 3;
    private static final Block[] LOG = {Blocks.OAK_LOG, Blocks.DARK_OAK_LOG, Blocks.SPRUCE_LOG, Blocks.BIRCH_LOG};
    private static final Block[] BARK = {Blocks.OAK_WOOD, Blocks.DARK_OAK_WOOD, Blocks.SPRUCE_WOOD, Blocks.BIRCH_WOOD};
    private static final Block[] STRIPPED = {Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_DARK_OAK_LOG, Blocks.STRIPPED_SPRUCE_LOG, Blocks.STRIPPED_BIRCH_LOG};
    private static final Block[] LEAVES = {Blocks.OAK_LEAVES, Blocks.DARK_OAK_LEAVES, Blocks.SPRUCE_LEAVES, Blocks.BIRCH_LEAVES};
    private static final Block[] PLANKS = {Blocks.OAK_PLANKS, Blocks.DARK_OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.BIRCH_PLANKS};
    private static final Block[] SLAB = {Blocks.OAK_SLAB, Blocks.DARK_OAK_SLAB, Blocks.SPRUCE_SLAB, Blocks.BIRCH_SLAB};
    private static final Block[] STAIRS = {Blocks.OAK_STAIRS, Blocks.DARK_OAK_STAIRS, Blocks.SPRUCE_STAIRS, Blocks.BIRCH_STAIRS};
    private static final Block[] FENCE = {Blocks.OAK_FENCE, Blocks.DARK_OAK_FENCE, Blocks.SPRUCE_FENCE, Blocks.BIRCH_FENCE};
    private static final Block[] DOOR = {Blocks.OAK_DOOR, Blocks.DARK_OAK_DOOR, Blocks.SPRUCE_DOOR, Blocks.BIRCH_DOOR};
    private static final Block[] TRAPDOOR = {Blocks.OAK_TRAPDOOR, Blocks.DARK_OAK_TRAPDOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.BIRCH_TRAPDOOR};
    private static final Block[] HANGING = {Blocks.OAK_HANGING_SIGN, Blocks.DARK_OAK_HANGING_SIGN, Blocks.SPRUCE_HANGING_SIGN, Blocks.BIRCH_HANGING_SIGN};
    private static final Block[] WALL_SIGN = {Blocks.OAK_WALL_SIGN, Blocks.DARK_OAK_WALL_SIGN, Blocks.SPRUCE_WALL_SIGN, Blocks.BIRCH_WALL_SIGN};
    static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    // ------------------------------------------------------------------ дрібниці

    /** Стабільне «випадкове» число 0..n-1 для клітинки. */
    static int roll(int x, int y, int z, int n) {
        return (int) Math.floorMod(ForestFeatures.h(x, y * 7919L + 17, z), (long) n);
    }

    static BlockState log(int wood, Direction.Axis axis) { return LOG[wood].defaultBlockState().setValue(BlockStateProperties.AXIS, axis); }
    static BlockState stripped(int wood, Direction.Axis axis) { return STRIPPED[wood].defaultBlockState().setValue(BlockStateProperties.AXIS, axis); }
    static BlockState bark(int wood) { return BARK[wood].defaultBlockState(); }
    static BlockState planks(int wood) { return PLANKS[wood].defaultBlockState(); }
    static BlockState fence(int wood) { return FENCE[wood].defaultBlockState(); }
    static BlockState leaf(int wood) { return LEAVES[wood].defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true); }

    static BlockState slab(int wood, boolean top) {
        return SLAB[wood].defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, top ? SlabType.TOP : SlabType.BOTTOM);
    }

    static BlockState stairs(int wood, Direction facing, boolean upsideDown) {
        return STAIRS[wood].defaultBlockState().setValue(StairBlock.FACING, facing).setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
    }

    static BlockState trapdoor(int wood, Direction facing, boolean open, boolean top) {
        return TRAPDOOR[wood].defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                .setValue(BlockStateProperties.OPEN, open).setValue(BlockStateProperties.HALF, top ? Half.TOP : Half.BOTTOM);
    }

    static BlockState facing(Block block, Direction facing) {
        BlockState s = block.defaultBlockState();
        // не всі блоки мода мають напрямок (піч — ні): ставимо лише той, що є, інакше генерація лісу падала
        if (s.hasProperty(HorizontalDirectionalBlock.FACING))
            return s.setValue(HorizontalDirectionalBlock.FACING, facing);
        if (s.hasProperty(BlockStateProperties.FACING))
            return s.setValue(BlockStateProperties.FACING, facing);
        return s;
    }

    /** Скляна шибка, з'єднана вздовж стіни (у генерації сусіди самі не оновлюються). */
    static BlockState pane(Direction.Axis wall) {
        var p = Blocks.GLASS_PANE.defaultBlockState();
        return wall == Direction.Axis.X ? p.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true)
                : p.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true);
    }

    static boolean dry(ForestSites.Sink s, int x, int z) { return s.solidGround(x, z) == s.ground(x, z); }

    static boolean free(ForestSites.Sink s, int x, int y, int z) {
        return s.contains(x, z) && ForestFeatures.soft(s.world.getBlockState(new BlockPos(x, y, z)));
    }

    static boolean soilAt(ForestSites.Sink s, int x, int y, int z) {
        return s.contains(x, z) && ForestFeatures.soil(s.world.getBlockState(new BlockPos(x, y, z)));
    }

    /** Ставить лише у вільне місце (повітря, трава, листя). */
    static void soft(ForestSites.Sink s, int x, int y, int z, BlockState state) {
        if (free(s, x, y, z)) s.state(x, y, z, state);
    }

    static void tall(ForestSites.Sink s, int x, int y, int z, Block plant) {
        if (!free(s, x, y, z) || !free(s, x, y + 1, z)) return;
        s.state(x, y, z, plant.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        s.state(x, y + 1, z, plant.defaultBlockState().setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
    }

    static BlockState pebble() {
        return Blocks.STONE_BUTTON.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);
    }

    static BlockState candle(int count, boolean lit) {
        return Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, count).setValue(BlockStateProperties.LIT, lit);
    }

    // ------------------------------------------------------------------ земля

    /**
     * Майданчик на висоті y з нерівним краєм: усередині r — рівно, ще два блоки — плавний перехід у рельєф.
     * top і other чергуються плямами (other — приблизно otherPct відсотків).
     */
    static void pad(ForestSites.Sink s, int x, int y, int z, int r, Block top, Block other, int otherPct, int headroom) {
        for (int dx = -r - 2; dx <= r + 2; dx++)
            for (int dz = -r - 2; dz <= r + 2; dz++) {
                int wx = x + dx, wz = z + dz;
                if (!s.contains(wx, wz)) continue;
                double d = Math.hypot(dx, dz) + (roll(wx, 3, wz, 9) - 4) * .18;
                if (d > r + 2) continue;
                int g = s.ground(wx, wz);
                if (s.solidGround(wx, wz) != g) continue;
                int at = d <= r ? y : (int) Math.round(y + (g - y) * Math.min(1, (d - r) / 2.0));
                s.floor(wx, at, wz, Blocks.DIRT, d <= r ? headroom : 3);
                boolean patch = (roll(wx >> 1, 5, wz >> 1, 100) + roll(wx, 6, wz, 30)) < otherPct + 15;
                s.block(wx, at, wz, patch ? other : top);
            }
    }

    static final int COVER_FOREST = 0, COVER_DAMP = 1, COVER_CAMP = 2, COVER_DARK = 3, COVER_MEADOW = 4;

    /** Підлісок і дрібниці на вільній землі: трава, папороть, мох, гриби, камінці. density — відсоток клітинок. */
    static void cover(ForestSites.Sink s, int x, int z, int r, int density, int kind, int keepOut) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                int wx = x + dx, wz = z + dz;
                if (!s.contains(wx, wz) || dx * dx + dz * dz > r * r || dx * dx + dz * dz < keepOut * keepOut) continue;
                if (roll(wx, 11, wz, 100) >= density) continue;
                int g = s.ground(wx, wz);
                if (!soilAt(s, wx, g, wz) || !free(s, wx, g + 1, wz)) continue;
                int pick = roll(wx, 12, wz, 100);
                Block plant = switch (kind) {
                    case COVER_DAMP -> pick < 35 ? Blocks.MOSS_CARPET : pick < 60 ? Blocks.FERN : pick < 72 ? Blocks.BROWN_MUSHROOM
                            : pick < 80 ? Blocks.LARGE_FERN : pick < 90 ? Blocks.GRASS : Blocks.BLUE_ORCHID;
                    case COVER_CAMP -> pick < 40 ? Blocks.GRASS : pick < 55 ? Blocks.DEAD_BUSH : pick < 75 ? Blocks.STONE_BUTTON
                            : pick < 85 ? Blocks.FERN : Blocks.MOSS_CARPET;
                    case COVER_DARK -> pick < 30 ? Blocks.MOSS_CARPET : pick < 50 ? Blocks.FERN : pick < 62 ? Blocks.BROWN_MUSHROOM
                            : pick < 70 ? Blocks.RED_MUSHROOM : pick < 82 ? Blocks.LARGE_FERN : Blocks.DEAD_BUSH;
                    case COVER_MEADOW -> pick < 45 ? Blocks.GRASS : pick < 55 ? Blocks.OXEYE_DAISY : pick < 63 ? Blocks.AZURE_BLUET
                            : pick < 70 ? Blocks.CORNFLOWER : pick < 76 ? Blocks.LILY_OF_THE_VALLEY : pick < 88 ? Blocks.FERN : Blocks.TALL_GRASS;
                    default -> pick < 40 ? Blocks.GRASS : pick < 62 ? Blocks.FERN : pick < 74 ? Blocks.MOSS_CARPET
                            : pick < 80 ? Blocks.BROWN_MUSHROOM : pick < 90 ? Blocks.LARGE_FERN : pick < 95 ? Blocks.SWEET_BERRY_BUSH : Blocks.STONE_BUTTON;
                };
                if (plant == Blocks.LARGE_FERN || plant == Blocks.TALL_GRASS) tall(s, wx, g + 1, wz, plant);
                else if (plant == Blocks.STONE_BUTTON) s.state(wx, g + 1, wz, pebble());
                else if (plant == Blocks.SWEET_BERRY_BUSH) s.state(wx, g + 1, wz, plant.defaultBlockState().setValue(BlockStateProperties.AGE_3, 2));
                else s.block(wx, g + 1, wz, plant);
            }
    }

    // ------------------------------------------------------------------ дерева, колоди, каміння

    /** Купа листя з рваним краєм. */
    static void blob(ForestSites.Sink s, int x, int y, int z, int r, BlockState leaf) {
        double outer = (r + .5) * (r + .5), inner = (r - .8) * (r - .8);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                for (int dy = -1 - r / 2; dy <= 1 + r / 2; dy++) {
                    double d = dx * dx + dz * dz + dy * dy * 2.2;
                    if (d > outer) continue;
                    if (d > inner && roll(x + dx, y + dy, z + dz, 5) < 2) continue;
                    soft(s, x + dx, y + dy, z + dz, leaf);
                }
    }

    /**
     * Природне дерево: корені розходяться по землі, гілки тягнуться вбік і вгору, крона з кількох нерівних куп.
     * Темний дуб — товстий (2×2), ялина — ярусами, береза — тонка.
     */
    static void tree(ForestSites.Sink s, int x, int z, int wood, int height, BlockState leaves) {
        if (!s.touches(x, z, 6) || !dry(s, x, z)) return;
        int y = s.ground(x, z);
        if (wood == SPRUCE) {
            spruce(s, x, y, z, height, leaves);
            return;
        }
        boolean thick = wood == DARK;
        roots(s, x, y, z, wood, thick);
        for (int h = 1; h <= height; h++) {
            s.state(x, y + h, z, log(wood, Direction.Axis.Y));
            if (thick && h <= height - 1) {
                s.state(x + 1, y + h, z, log(wood, Direction.Axis.Y));
                s.state(x, y + h, z + 1, log(wood, Direction.Axis.Y));
                s.state(x + 1, y + h, z + 1, log(wood, Direction.Axis.Y));
            }
        }
        int branches = wood == BIRCH ? 1 : 2 + roll(x, y, z, 2);
        int first = roll(x, y + 1, z, 4);
        for (int b = 0; b < branches; b++) {
            Direction d = SIDES[(first + b * (branches == 3 ? 1 : 2)) % 4];
            int base = height - 2 - b % 2 - (wood == BIRCH ? 1 : 0);
            int len = wood == BIRCH ? 1 : 2 + roll(x + b, y, z, 2);
            int bx = x + (thick && d.getStepX() > 0 ? 1 : 0), bz = z + (thick && d.getStepZ() > 0 ? 1 : 0);
            int by = y + base;
            for (int k = 1; k <= len; k++) {
                bx += d.getStepX();
                bz += d.getStepZ();
                if (k > 1) by++;
                s.state(bx, by, bz, log(wood, d.getAxis()));
            }
            blob(s, bx, by + 1, bz, wood == BIRCH ? 1 : 2, leaves);
        }
        int cx = x + (thick ? 1 : 0), cz = z + (thick ? 1 : 0);
        blob(s, x, y + height + 1, z, wood == BIRCH ? 2 : thick ? 4 : 3, leaves);
        if (thick) blob(s, cx, y + height, cz, 3, leaves);
    }

    private static void roots(ForestSites.Sink s, int x, int y, int z, int wood, boolean thick) {
        for (Direction d : SIDES) {
            int n = roll(x + d.get2DDataValue(), y, z, 3) + (thick ? 1 : 0);
            int ox = x + (thick && d.getStepX() > 0 ? 1 : 0), oz = z + (thick && d.getStepZ() > 0 ? 1 : 0);
            for (int k = 1; k <= n; k++) {
                int rx = ox + d.getStepX() * k, rz = oz + d.getStepZ() * k;
                if (!dry(s, rx, rz)) break;
                int g = s.ground(rx, rz);
                if (k == 1 && g <= y) {
                    s.state(rx, y + 1, rz, log(wood, d.getAxis()));
                    if (thick) s.state(rx, y + 2, rz, bark(wood));
                } else s.state(rx, g, rz, log(wood, d.getAxis()));
                if (soilAt(s, rx + d.getClockWise().getStepX(), g, rz + d.getClockWise().getStepZ()))
                    s.block(rx + d.getClockWise().getStepX(), g, rz + d.getClockWise().getStepZ(), Blocks.ROOTED_DIRT);
            }
        }
    }

    private static void spruce(ForestSites.Sink s, int x, int y, int z, int height, BlockState leaves) {
        roots(s, x, y, z, SPRUCE, false);
        for (int h = 1; h <= height; h++) s.state(x, y + h, z, log(SPRUCE, Direction.Axis.Y));
        soft(s, x, y + height + 1, z, leaves);
        soft(s, x, y + height + 2, z, leaves);
        for (int i = 0; i < height - 2; i++) {
            int ly = y + height - i;
            int r = Math.min(3, 1 + i / 3) - (i % 2 == 1 ? 1 : 0);
            if (r <= 0) continue;
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    int m = Math.abs(dx) + Math.abs(dz);
                    if (m > r + (r > 1 ? 1 : 0) || m == r + 1 && roll(x + dx, ly, z + dz, 3) == 0) continue;
                    soft(s, x + dx, ly, z + dz, leaves);
                }
        }
    }

    /** Мертве дерево: облущений стовбур, обламана верхівка й кілька голих сучків. */
    static void dead(ForestSites.Sink s, int x, int z, int wood, int height) {
        if (!s.touches(x, z, 3) || !dry(s, x, z)) return;
        int y = s.ground(x, z);
        roots(s, x, y, z, wood, false);
        for (int h = 1; h <= height; h++)
            s.state(x, y + h, z, h > height - 2 || roll(x, y + h, z, 3) == 0 ? stripped(wood, Direction.Axis.Y) : log(wood, Direction.Axis.Y));
        for (int b = 0; b < 2; b++) {
            Direction d = SIDES[(roll(x, y, z, 4) + b * 2) % 4];
            int by = y + height - 2 - b * 2;
            s.state(x + d.getStepX(), by, z + d.getStepZ(), log(wood, d.getAxis()));
            if (b == 0) s.state(x + d.getStepX() * 2, by + 1, z + d.getStepZ() * 2, fence(wood));
        }
    }

    /** Повалене дерево: колода лежить на землі, на ній мох і гриби, з одного боку — вивернутий корінь. */
    static void fallen(ForestSites.Sink s, int x, int z, Direction along, int len, int wood) {
        if (!dry(s, x, z)) return;
        int y = s.ground(x, z) + 1;
        Direction across = along.getClockWise();
        for (int k = 0; k < len; k++) {
            int wx = x + along.getStepX() * k, wz = z + along.getStepZ() * k;
            int g = s.ground(wx, wz);
            if (!dry(s, wx, wz) || g + 1 > y || g + 1 < y - 1) break;
            s.state(wx, y, wz, log(wood, along.getAxis()));
            if (g + 1 < y) s.block(wx, g + 1, wz, Blocks.ROOTED_DIRT);
            int pick = roll(wx, y, wz, 9);
            if (pick < 3) soft(s, wx, y + 1, wz, Blocks.MOSS_CARPET.defaultBlockState());
            else if (pick == 3) soft(s, wx, y + 1, wz, Blocks.BROWN_MUSHROOM.defaultBlockState());
            else if (pick == 4 && k > 1) soft(s, wx, y + 1, wz, Blocks.RED_MUSHROOM.defaultBlockState());
        }
        int rx = x - along.getStepX(), rz = z - along.getStepZ();
        for (int a = -1; a <= 1; a++)
            for (int h = 0; h <= 2; h++) {
                if (Math.abs(a) == 1 && h == 2) continue;
                s.block(rx + across.getStepX() * a, y + h - 1, rz + across.getStepZ() * a, h == 2 || a != 0 && h == 1 ? Blocks.MANGROVE_ROOTS : Blocks.ROOTED_DIRT);
            }
        if (s.contains(rx - along.getStepX(), rz - along.getStepZ())) {
            int g = s.ground(rx - along.getStepX(), rz - along.getStepZ());
            s.block(rx - along.getStepX(), g, rz - along.getStepZ(), Blocks.COARSE_DIRT); // яма, звідки вивернуло корінь
        }
    }

    static void stump(ForestSites.Sink s, int x, int z, int wood, boolean cut) {
        if (!s.contains(x, z) || !dry(s, x, z)) return;
        int y = s.ground(x, z);
        s.state(x, y + 1, z, log(wood, Direction.Axis.Y));
        if (!cut && roll(x, y, z, 2) == 0) s.state(x, y + 2, z, stripped(wood, Direction.Axis.Y));
        int top = s.world.getBlockState(new BlockPos(x, y + 2, z)).isAir() ? y + 2 : y + 3;
        int pick = roll(x, y + 3, z, 4);
        if (pick == 0) soft(s, x, top, z, Blocks.MOSS_CARPET.defaultBlockState());
        else if (pick == 1) soft(s, x, top, z, Blocks.BROWN_MUSHROOM.defaultBlockState());
        for (Direction d : SIDES)
            if (roll(x + d.getStepX(), y, z + d.getStepZ(), 3) == 0 && dry(s, x + d.getStepX(), z + d.getStepZ()))
                s.state(x + d.getStepX(), s.ground(x + d.getStepX(), z + d.getStepZ()), z + d.getStepZ(), log(wood, d.getAxis()));
    }

    /** Валун, напівзанурений у землю, порослий мохом. */
    static void boulder(ForestSites.Sink s, int x, int z, int r) {
        if (!s.touches(x, z, r + 1)) return;
        int y = s.ground(x, z);
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                for (int dy = -1; dy <= r; dy++) {
                    double d = dx * dx + dz * dz + dy * dy * 1.6;
                    if (d > (r + .4) * (r + .4) - roll(x + dx, y + dy, z + dz, 3)) continue;
                    int wx = x + dx, wz = z + dz, wy = y + dy;
                    int pick = roll(wx, wy, wz, 10);
                    boolean topSide = dx * dx + dz * dz + (dy + 1) * (dy + 1) * 1.6 > (r + .4) * (r + .4) - 1;
                    Block b = topSide && pick < 5 ? Blocks.MOSS_BLOCK : pick < 4 ? Blocks.MOSSY_COBBLESTONE : pick < 6 ? Blocks.COBBLESTONE
                            : pick < 8 ? Blocks.ANDESITE : Blocks.STONE;
                    if (s.contains(wx, wz)) s.block(wx, wy, wz, b);
                }
        soft(s, x, y + r + 1, z, Blocks.MOSS_CARPET.defaultBlockState());
    }

    // ------------------------------------------------------------------ знаки, сліди, написи

    /**
     * Відьомський знак біля опори (x,y,z) з боку face. Знак висить на нитці: під гілкою чи листям, якщо вони вже є над
     * місцем; інакше з опори виростає сучок (у дерева — гілка на один-два блоки, у каменю чи стовпа — кілок) і знак висить
     * під ним. Лише коли місця зовсім нема — той самий знак на цвяшку в опорі.
     */
    static void charm(ForestSites.Sink s, int x, int y, int z, Direction face, int symbol) {
        int tx = x + face.getStepX(), tz = z + face.getStepZ();
        if (!s.contains(tx, tz)) return;
        BlockState hanging = ForestItems.hangingCharm.defaultBlockState().setValue(ForestItems.HangingCharmBlock.SYMBOL, symbol & 3);
        for (int dy = 0; dy >= -1; dy--)
            if (open(s, tx, y + dy, tz) && ForestItems.HangingCharmBlock.holds(s.world, new BlockPos(tx, y + dy + 1, tz))) {
                s.state(tx, y + dy, tz, hanging);
                return;
            }
        if (open(s, tx, y, tz) && open(s, tx, y - 1, tz)) {
            BlockState support = s.world.getBlockState(new BlockPos(x, y, z));
            if (support.is(BlockTags.LOGS) && support.hasProperty(BlockStateProperties.AXIS)) {
                BlockState branch = support.getBlock().defaultBlockState().setValue(BlockStateProperties.AXIS, face.getAxis());
                int bx = tx + face.getStepX(), bz = tz + face.getStepZ();
                s.state(tx, y, tz, branch);
                if (open(s, bx, y, bz) && open(s, bx, y - 1, bz) && roll(x, y, z, 3) > 0) {
                    s.state(bx, y, bz, branch);
                    soft(s, bx + face.getStepX(), y, bz + face.getStepZ(), Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                    s.state(bx, y - 1, bz, hanging);
                } else s.state(tx, y - 1, tz, hanging);
            } else {
                s.state(tx, y, tz, Blocks.SPRUCE_FENCE.defaultBlockState()
                        .setValue(fenceSide(face.getOpposite()), true));
                s.state(tx, y - 1, tz, hanging);
            }
            return;
        }
        s.state(tx, y, tz, ForestItems.HangingCharmBlock.onWall(face, symbol)); // на цвяшку в опорі
    }

    private static net.minecraft.world.level.block.state.properties.BooleanProperty fenceSide(Direction d) {
        return switch (d) {
            case NORTH -> BlockStateProperties.NORTH;
            case SOUTH -> BlockStateProperties.SOUTH;
            case WEST -> BlockStateProperties.WEST;
            default -> BlockStateProperties.EAST;
        };
    }

    /** Порожньо (не листя й не трава до пояса), щоб знак було видно. */
    private static boolean open(ForestSites.Sink s, int x, int y, int z) {
        if (!free(s, x, y, z)) return false;
        BlockState st = s.world.getBlockState(new BlockPos(x, y, z));
        return !st.is(BlockTags.LEAVES) && !st.is(ForestItems.hangingCharm);
    }

    /** Ланцюжок людських слідів від (x0,z0) до (x1,z1); ліва й права нога чергуються. */
    static void footprints(ForestSites.Sink s, int x0, int z0, int x1, int z1, Block kind) {
        double len = Math.hypot(x1 - x0, z1 - z0);
        if (len < 1) return;
        Direction facing = Direction.getNearest(x1 - x0, 0, z1 - z0);
        double sx = -(z1 - z0) / len, sz = (x1 - x0) / len;
        int n = (int) (len / 1.7);
        for (int i = 0; i <= n; i++) {
            double t = i / (double) Math.max(1, n), side = i % 2 == 0 ? .45 : -.45;
            int wx = (int) Math.floor(x0 + (x1 - x0) * t + sx * side + .5), wz = (int) Math.floor(z0 + (z1 - z0) * t + sz * side + .5);
            if (!s.contains(wx, wz)) continue;
            int g = s.ground(wx, wz);
            if (!soilAt(s, wx, g, wz) || !s.world.getBlockState(new BlockPos(wx, g + 1, wz)).isAir()) continue;
            s.state(wx, g + 1, wz, kind.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, facing)
                    .setValue(ForestItems.TrackBlock.LEFT, i % 2 == 1));
        }
    }

    /** Підвісна табличка під гілкою; текст — два рядки з мовного файлу forest.mythology_olenchik.hang.N.1/2. */
    static void hanging(ForestSites.Sink s, int x, int y, int z, int wood, int rotation, int message) {
        if (!s.contains(x, z)) return;
        s.state(x, y, z, HANGING[wood].defaultBlockState().setValue(BlockStateProperties.ROTATION_16, rotation & 15)
                .setValue(BlockStateProperties.ATTACHED, false));
        text(s, x, y, z, "hang." + message);
    }

    /** Табличка на стіні або на стовбурі: (x,y,z) — сам знак, він дивиться в бік facing. */
    static void wallSign(ForestSites.Sink s, int x, int y, int z, int wood, Direction facing, String key) {
        if (!s.contains(x, z)) return;
        s.state(x, y, z, WALL_SIGN[wood].defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        text(s, x, y, z, key);
    }

    private static void text(ForestSites.Sink s, int x, int y, int z, String key) {
        if (s.world.getBlockEntity(new BlockPos(x, y, z)) instanceof SignBlockEntity sign)
            ForestSites.writeLines(sign, Component.translatable("forest.mythology_olenchik." + key + ".1"),
                    Component.translatable("forest.mythology_olenchik." + key + ".2"));
    }

    // ------------------------------------------------------------------ будівлі

    /** Перетворення локальних координат (u — уздовж фасаду, v — до фасаду) у світові. */
    record Frame(int x, int y, int z, Direction front) {
        Direction across() { return front.getClockWise(); }
        int wx(int u, int v) { return x + across().getStepX() * u + front.getStepX() * v; }
        int wz(int u, int v) { return z + across().getStepZ() * u + front.getStepZ() * v; }
        void put(ForestSites.Sink s, int u, int h, int v, BlockState state) { s.state(wx(u, v), y + h, wz(u, v), state); }
        void put(ForestSites.Sink s, int u, int h, int v, Block block) { put(s, u, h, v, block.defaultBlockState()); }
        boolean free(ForestSites.Sink s, int u, int h, int v) { return ForestBuild.free(s, wx(u, v), y + h, wz(u, v)); }
        /** Напрямок «до осі u = +» у світі. */
        Direction right() { return across(); }
    }

    static final int LIVED = 0, ABANDONED = 1, RUINED = 2, FLOODED = 3;

    /**
     * Хата-мазанка: білені стіни на дерев'яному каркасі, призьба, вікна, піч із комином, покуть з іконою,
     * чотирисхилий очеретяний дах з виносом. Стіни на u = ±w і v = ±d, двері — посередині фасаду.
     */
    static void hut(ForestSites.Sink s, Frame f, int w, int d, int state, int wood) {
        Direction.Axis facadeAxis = f.across().getAxis(), sideAxis = f.front().getAxis();
        // фундамент, долівка, призьба
        for (int u = -w - 1; u <= w + 1; u++)
            for (int v = -d - 1; v <= d + 1; v++) {
                int wx = f.wx(u, v), wz = f.wz(u, v);
                if (!s.contains(wx, wz)) continue;
                s.floor(wx, f.y(), wz, Blocks.COBBLESTONE, 9);
                boolean inside = Math.abs(u) < w && Math.abs(v) < d;
                s.block(wx, f.y(), wz, inside ? (state == FLOODED ? Blocks.MUD : Blocks.PACKED_MUD) : Blocks.COBBLESTONE);
                boolean ledge = (Math.abs(u) == w + 1 || Math.abs(v) == d + 1) && !(u == 0 && v == d + 1);
                if (ledge && state != RUINED && (state != FLOODED || roll(wx, 1, wz, 3) > 0))
                    s.state(wx, f.y() + 1, wz, Blocks.MUD_BRICK_SLAB.defaultBlockState());
                if (state == FLOODED && inside) s.block(wx, f.y() + 1, wz, roll(wx, 2, wz, 5) == 0 ? Blocks.MUD : Blocks.WATER);
            }
        // стіни
        for (int u = -w; u <= w; u++)
            for (int v = -d; v <= d; v++) {
                boolean edgeU = Math.abs(u) == w, edgeV = Math.abs(v) == d;
                if (!edgeU && !edgeV) continue;
                int wx = f.wx(u, v), wz = f.wz(u, v);
                int top = 3;
                if (state == RUINED) top = edgeU && edgeV ? 2 + roll(wx, 0, wz, 2) : roll(wx, 0, wz, 4);
                for (int h = 1; h <= top; h++) {
                    boolean corner = edgeU && edgeV;
                    boolean door = u == 0 && v == d && h <= 2;
                    boolean window = h == 2 && (v == d && Math.abs(u) == Math.max(1, w - 1) && w >= 2 || edgeU && v == 0 && d >= 2);
                    if (door) continue;
                    BlockState wall = corner ? stripped(wood, Direction.Axis.Y)
                            : h == 3 ? stripped(wood, edgeV ? facadeAxis : sideAxis)
                            : state == FLOODED && h == 1 ? Blocks.MUD_BRICKS.defaultBlockState()
                            : (state != LIVED && roll(wx, h, wz, 7) == 0 ? Blocks.PACKED_MUD : DecorBlocks.MAZANKA).defaultBlockState();
                    if (window) wall = state == RUINED || state != LIVED && roll(wx, h, wz, 2) == 0 ? Blocks.AIR.defaultBlockState()
                            : pane(edgeV ? facadeAxis : sideAxis);
                    s.state(wx, f.y() + h, wz, wall);
                }
            }
        // двері
        if (state != RUINED) {
            var door = DOOR[wood].defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f.front())
                    .setValue(BlockStateProperties.OPEN, state != LIVED);
            f.put(s, 0, 1, d, door);
            f.put(s, 0, 2, d, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
            f.put(s, 0, 0, d + 1, planks(wood));
        }
        // нутро
        int pu = -w + 1, pv = -d + 1; // піч — у задньому лівому куті, устям до фасаду
        f.put(s, pu, 1, pv, DecorBlocks.PICH);
        if (w >= 3) f.put(s, pu + 1, 1, pv, DecorBlocks.PICH);
        if (state == LIVED || state == ABANDONED) {
            f.put(s, pu, 2, pv, DecorBlocks.PICH);
            if (d >= 2) f.put(s, pu, 1, pv + 1, facing(state == LIVED ? DecorBlocks.PICH_CHELO : DecorBlocks.PICH, f.front()));
            // покуть: ікона на задній стіні в правому куті, під нею стіл і лави
            BlockState icon = facing(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON, f.front());
            f.put(s, w - 1, 2, -d + 1, icon);
            if (state == LIVED) {
                f.put(s, w - 1, 1, -d + 1 + (d >= 2 ? 1 : 0), facing(DecorBlocks.STIL, f.front()));
                f.put(s, w - 1, 2, -d + 1 + (d >= 2 ? 1 : 0), net.mcreator.mythologyolenchik.decor.Retired.jug());
                if (w >= 3) f.put(s, w - 2, 1, -d + 1, facing(DecorBlocks.LAVA, f.front()));
                if (d >= 2) f.put(s, w - 1, 1, d - 1, facing(DecorBlocks.SKRYNIA, f.across().getOpposite()));
                f.put(s, 0, 1, 0, DecorBlocks.KYLYM);
                if (w >= 2) f.put(s, -w + 1, 1, d - 1, net.mcreator.mythologyolenchik.decor.Retired.makitra());
            } else {
                f.put(s, w - 1, 1, -d + 1 + (d >= 2 ? 1 : 0), facing(DecorBlocks.LAVA, f.across()));
                f.put(s, w - 1, 3, d - 1, Blocks.COBWEB);
                f.put(s, -w + 1, 3, d - 1, Blocks.COBWEB);
                f.put(s, 1, 1, 0, Blocks.MOSS_CARPET);
            }
        }
        if (state == RUINED) {
            for (int u = -w + 1; u < w; u++)
                for (int v = -d + 1; v < d; v++)
                    if (roll(f.wx(u, v), 4, f.wz(u, v), 4) == 0) f.put(s, u, 1, v, roll(f.wx(u, v), 5, f.wz(u, v), 2) == 0 ? Blocks.MOSS_CARPET : Blocks.FERN);
            f.put(s, 1, 3, 0, stripped(wood, facadeAxis));
            return;
        }
        roof(s, f, w, d, state == LIVED ? 0 : state == ABANDONED ? 8 : 4, true);
        // комин над піччю
        int top = roofTop(w, d, pu, pv);
        for (int h = 2; h <= top + 1; h++) f.put(s, pu, h, pv, DecorBlocks.PICH);
    }

    private static int roofTop(int w, int d, int u, int v) {
        return 4 + Math.min(w + 1 - Math.abs(u), d + 1 - Math.abs(v));
    }

    /** Чотирисхилий дах із виносом на блок; holes — відсоток дір (стара стріха). thatch=false — гонт. */
    static void roof(ForestSites.Sink s, Frame f, int w, int d, int holes, boolean thatch) {
        Block full = thatch ? DecorBlocks.REED_THATCH : DecorBlocks.SHINGLES;
        Block stair = thatch ? DecorBlocks.REED_THATCH_STAIRS : DecorBlocks.SHINGLES_STAIRS;
        Block slab = thatch ? DecorBlocks.REED_THATCH_SLAB : DecorBlocks.SHINGLES_SLAB;
        for (int k = 0; ; k++) {
            int um = w + 1 - k, vm = d + 1 - k;
            if (um < 0 || vm < 0) break;
            int h = 4 + k;
            for (int u = -um; u <= um; u++)
                for (int v = -vm; v <= vm; v++) {
                    boolean eu = Math.abs(u) == um, ev = Math.abs(v) == vm;
                    if (!eu && !ev && !(Math.abs(u) == um - 1 || Math.abs(v) == vm - 1)) continue;
                    if (holes > 0 && roll(f.wx(u, v), h, f.wz(u, v), 100) < holes) continue;
                    BlockState st;
                    if (um == 0 || vm == 0) st = slab.defaultBlockState();
                    else if (eu && ev) st = full.defaultBlockState();
                    else if (ev) st = stair.defaultBlockState().setValue(StairBlock.FACING, v > 0 ? f.front().getOpposite() : f.front());
                    else if (eu) st = stair.defaultBlockState().setValue(StairBlock.FACING, u > 0 ? f.across().getOpposite() : f.across());
                    else st = full.defaultBlockState();
                    f.put(s, u, h, v, st);
                }
            if (um == 0 || vm == 0) break;
        }
    }

    /**
     * Землянка під земляним горбом: долівка на блок нижче землі, зруб із колод, накат, дерен і папороть зверху,
     * сходинка вниз до дверей. state: 0 — доглянута (дим, запаси), 1 — давно покинута, 2 — затоплена, 3 — обвалена.
     */
    static void dugout(ForestSites.Sink s, Frame f, int state, int wood) {
        int y = f.y();
        for (int u = -5; u <= 5; u++)
            for (int v = -5; v <= 5; v++) {
                int wx = f.wx(u, v), wz = f.wz(u, v);
                if (!s.contains(wx, wz)) continue;
                boolean room = Math.abs(u) <= 2 && v >= -2 && v <= 1;
                boolean frame = Math.abs(u) <= 3 && v >= -3 && v <= 2;
                int mound = moundAt(u, v);
                if (mound < 0) continue;
                if (state == 3 && room && Math.abs(u) <= 1 && v >= -1 && v <= 0) mound = 1; // накат провалився
                s.floor(wx, y, wz, Blocks.DIRT, frame ? 0 : 4);
                if (mound == 0) {
                    s.block(wx, y, wz, Blocks.GRASS_BLOCK);
                    continue;
                }
                s.block(wx, y, wz, Blocks.DIRT);
                for (int h = 1; h <= mound + 1; h++)
                    s.block(wx, y + h, wz, h <= mound ? Blocks.ROOTED_DIRT : roll(wx, 9, wz, 4) == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
                if (!frame) continue;
                // зруб із колод, долівка на блок нижче землі, накат
                s.block(wx, y - 2, wz, Blocks.DIRT);
                for (int h = -1; h <= 1; h++) {
                    BlockState st = !room ? (Math.abs(u) == 3 ? log(wood, f.front().getAxis()) : log(wood, f.across().getAxis()))
                            : h == -1 ? (state == 2 ? Blocks.MUD.defaultBlockState() : planks(wood)) : Blocks.AIR.defaultBlockState();
                    s.state(wx, y + h, wz, st);
                }
                if (state == 2 && room) s.block(wx, y, wz, Blocks.WATER);
                if (state == 3 && room && Math.abs(u) <= 1 && v >= -1 && v <= 0) {
                    s.block(wx, y + 1, wz, Blocks.ROOTED_DIRT);
                    s.block(wx, y + 2, wz, Blocks.GRASS_BLOCK);
                    s.block(wx, y, wz, roll(wx, 8, wz, 2) == 0 ? Blocks.COARSE_DIRT : Blocks.AIR);
                    if (roll(wx, 7, wz, 2) == 0) s.state(wx, y + 1, wz, log(wood, f.front().getAxis())); // зламана колода накату
                } else s.state(wx, y + 2, wz, log(wood, f.across().getAxis()));
            }
        // вхід: двері у передній стіні, траншея й сходинка
        if (state != 3) {
            var door = DOOR[wood].defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, f.front())
                    .setValue(BlockStateProperties.OPEN, state == 1);
            f.put(s, 0, 0, 2, door);
            f.put(s, 0, 1, 2, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        } else {
            f.put(s, 0, 0, 2, Blocks.AIR);
            f.put(s, 0, 1, 2, Blocks.ROOTED_DIRT);
        }
        for (int v = 3; v <= 4; v++)
            for (int h = 0; h <= 3; h++) f.put(s, 0, h, v, Blocks.AIR);
        f.put(s, 0, -1, 3, state == 2 ? Blocks.MUD : Blocks.PACKED_MUD);
        f.put(s, 0, 0, 4, stairs(wood, f.front(), false));
        f.put(s, 0, 2, 3, log(wood, f.across().getAxis())); // одвірок під горбом
        for (int side : new int[]{-1, 1})
            for (int v = 3; v <= 4; v++)
                for (int h = 0; h <= 2 - (v - 3); h++)
                    f.put(s, side, h, v, h == 2 - (v - 3) ? Blocks.GRASS_BLOCK : Blocks.ROOTED_DIRT);
        // нутро
        if (state == 3) {
            f.put(s, -2, 0, -2, Blocks.SPRUCE_SLAB);
            f.put(s, 2, 0, 1, Blocks.COBWEB);
            return;
        }
        f.put(s, -2, 0, -2, slab(wood, false));
        f.put(s, -2, 0, -1, slab(wood, false));
        if (state == 0) {
            f.put(s, -2, 1, -2, Blocks.BROWN_CARPET);
            f.put(s, -2, 1, -1, Blocks.BROWN_CARPET);
        }
        // пічка з комином
        f.put(s, 2, 0, -2, DecorBlocks.PICH);
        f.put(s, 2, 1, -2, DecorBlocks.PICH);
        if (state == 0) f.put(s, 1, 0, -2, facing(DecorBlocks.PICH_CHELO, f.across().getOpposite()));
        int chimney = moundAt(2, -2) + 2;
        for (int h = 2; h <= chimney; h++) f.put(s, 2, h, -2, h >= chimney - 1 ? DecorBlocks.FIELDSTONE_WALL.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
        // стіл-пень зі свічкою, запаси
        f.put(s, 1, 0, 0, log(wood, Direction.Axis.Y));
        f.put(s, 1, 1, 0, candle(state == 0 ? 2 : 1, state == 0));
        if (state == 0) {
            f.put(s, -1, 0, -2, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
            f.put(s, 2, 0, 1, Blocks.POTTED_BROWN_MUSHROOM);
            f.put(s, -2, 0, 1, net.mcreator.mythologyolenchik.decor.Retired.jug());
        } else {
            f.put(s, -1, 0, -2, Blocks.CAULDRON);
            f.put(s, 2, 1, 1, Blocks.COBWEB);
            f.put(s, -2, 1, -2, Blocks.COBWEB);
            if (state == 1) f.put(s, 0, 0, -1, Blocks.MOSS_CARPET);
        }
        // зарубки днів на колоді над лежанкою
        wallSign(s, f.wx(0, -2), y + 1, f.wz(0, -2), wood, f.front(), "notches." + state % 2);
    }

    /** Висота земляного горба над землянкою (-1 — поза горбом); над зрубом не менше двох, щоб накат був під дерном. */
    static int moundAt(int u, int v) {
        double r = Math.hypot(u * .9, v + .5);
        if (r > 5.2) return -1;
        int m = Math.max(0, (int) Math.round(3.6 - r * .62));
        return Math.abs(u) <= 3 && v >= -3 && v <= 2 ? Math.max(2, m) : m;
    }
}
