package net.mcreator.mythologyolenchik.forest;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.mcreator.mythologyolenchik.forest.ForestBuild.*;
import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

/**
 * Дрібні місця лісу: арка на межі, дерева з обличчями, грибне коло, дупласта колода, болітце, камені з насічками,
 * землянка (чотири стани), покинута хата травниці, коло ради. Переписано (Claude): обличчя дерев лишаються на висоті
 * землі + 3 (на це спирається {@link #observe}), брунатні гриби — за три блоки від середини грибного кола.
 */
final class ForestScenery {
    private static final int[][] FACE_TREES = {{-5, -3}, {4, -5}, {5, 3}, {-4, 4}};
    private static final int[][] COUNCIL_TREES = {{-5, -4}, {5, -4}, {-5, 4}, {5, 4}};
    private static final int[][] BOG_TREE = {{7, 0}};
    private static final int[][] STONE_TREE = {{0, -6}};
    private ForestScenery() {}

    // ------------------------------------------------------------------ 13. ворота з дерев на межі

    /** Два старі дерева, гілки яких зрослися аркою; під аркою завіса з коріння, на ній знак «не звертай зі стежки». */
    static void border(ForestSites.Sink s, HiddenForests.Forest forest, int x, int z) {
        if (!s.touches(x, z, 13) || !s.dry(x, z, 6, 6)) return;
        Direction toward = Direction.getNearest(forest.cx - x, 0, forest.cz - z);
        Direction across = toward.getClockWise();
        int span = forest.master ? 5 : 4;
        int wood = forest.master ? DARK : SPRUCE;
        int base = s.ground(x, z);
        int crown = base + (forest.master ? 11 : 8);
        var leaves = (forest.master ? ForestItems.crownLeaves : ForestItems.gloamLeaves).defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int side : new int[]{-1, 1}) {
            int tx = x + across.getStepX() * span * side, tz = z + across.getStepZ() * span * side;
            if (!dry(s, tx, tz)) continue;
            int g = s.ground(tx, tz);
            // стовбур, трохи схилений до проходу
            for (int h = 1; h <= crown - g + 1; h++) {
                int lean = h > (crown - g) * 2 / 3 ? 1 : 0;
                int wx = tx - across.getStepX() * side * lean, wz = tz - across.getStepZ() * side * lean;
                s.state(wx, g + h, wz, h % 6 == 4 && roll(wx, h, wz, 2) == 0 ? stripped(wood, Direction.Axis.Y) : bark(wood));
                if (h <= 3) s.state(wx + across.getStepX() * side, g + h, wz + across.getStepZ() * side, bark(wood));
                if (h <= 2) s.state(wx - toward.getStepX(), g + h, wz - toward.getStepZ(), bark(wood));
            }
            // корені розходяться вбік від стежки
            for (int k = 1; k <= 4; k++) {
                int rx = tx + across.getStepX() * side * (k + 1), rz = tz + across.getStepZ() * side * (k + 1);
                if (!dry(s, rx, rz)) continue;
                int rg = s.ground(rx, rz);
                s.state(rx, k <= 2 ? rg + 1 : rg, rz, log(wood, across.getAxis()));
            }
            blob(s, tx + across.getStepX() * side * 2, crown + 1, tz + across.getStepZ() * side * 2, 3, leaves);
        }
        // арка: гілки сходяться над стежкою дугою
        for (int u = -span + 1; u <= span - 1; u++) {
            int wx = x + across.getStepX() * u, wz = z + across.getStepZ() * u;
            int h = crown - (u * u) / (span + 1) + 1;
            s.state(wx, h, wz, log(wood, across.getAxis()));
            if (Math.abs(u) >= span - 2) s.state(wx, h - 1, wz, bark(wood));
            soft(s, wx, h + 1, wz, leaves);
            // завіса з тонкого коріння, посередині — прохід
            if (Math.abs(u) >= 2)
                for (int k = 1; k <= 1 + roll(wx, 3, wz, 3); k++) soft(s, wx, h - k, wz, Blocks.HANGING_ROOTS.defaultBlockState());
        }
        blob(s, x, crown + 2, z, forest.master ? 4 : 3, leaves);
        // знак під аркою — з боку, звідки приходить людина
        charm(s, x, crown + 1, z, toward.getOpposite(), 1);
        // перед воротами дві купки каменів-оберегів
        for (int side : new int[]{-1, 1}) {
            int wx = x + across.getStepX() * 2 * side - toward.getStepX() * 2, wz = z + across.getStepZ() * 2 * side - toward.getStepZ() * 2;
            if (!dry(s, wx, wz)) continue;
            int g = s.ground(wx, wz);
            s.block(wx, g + 1, wz, Blocks.MOSSY_COBBLESTONE);
            soft(s, wx, g + 2, wz, side < 0 ? pebble() : Blocks.MOSS_CARPET.defaultBlockState());
        }
    }

    static void build(ForestSites.Sink s, HiddenForests.Forest forest, int x, int z, int type) {
        int y = s.ground(x, z);
        if (!s.dry(x, z, 7, 6)) return;
        switch (type) {
            case P_FACES -> {
                for (int i = 0; i < FACE_TREES.length; i++) {
                    int[] offset = FACE_TREES[i];
                    var kind = switch (i) {
                        case 0 -> ForestTrees.Kind.OBSERVER;
                        case 1 -> ForestTrees.Kind.WHISPER;
                        case 2 -> ForestFeatures.h(x, forest.key, z) % 5 == 0 ? ForestTrees.Kind.MANY : ForestTrees.Kind.OBSERVER;
                        default -> ForestFeatures.h(z, forest.key, x) % 3 == 0 ? ForestTrees.Kind.SCREAM : ForestTrees.Kind.OBSERVER;
                    };
                    sentinel(s, x + offset[0], z + offset[1], Direction.getNearest(-offset[0], 0, -offset[1]), forest.master, 9, kind);
                }
                // посередині — те, на що вони дивляться: витоптане коло й чийсь кинутий кошик
                for (int dx = -2; dx <= 2; dx++)
                    for (int dz = -2; dz <= 2; dz++)
                        if (dx * dx + dz * dz <= 5 && soilAt(s, x + dx, s.ground(x + dx, z + dz), z + dz))
                            s.block(x + dx, s.ground(x + dx, z + dz), z + dz, roll(x + dx, 0, z + dz, 3) == 0 ? Blocks.PODZOL : Blocks.COARSE_DIRT);
                soft(s, x, y + 1, z, ForestItems.woodlandBasket.defaultBlockState());
                footprints(s, x + 1, z + 1, x + 6, z + 7, ForestItems.forestTracks);
                cover(s, x, z, 9, 18, COVER_DARK, 3);
            }
            case P_FUNGUS -> fungus(s, x, z);
            case P_HOLLOW -> hollow(s, x, y, z, forest.master);
            case P_BOG -> {
                bog(s, x, y, z);
                sentinel(s, x + BOG_TREE[0][0], z + BOG_TREE[0][1], Direction.WEST, forest.master, 10, ForestTrees.Kind.WEEP);
            }
            case P_STONE -> {
                stones(s, forest, x, z);
                sentinel(s, x + STONE_TREE[0][0], z + STONE_TREE[0][1], Direction.SOUTH, forest.master, 11, ForestTrees.Kind.GUARD);
            }
            case P_SHELTER -> shelter(s, forest, x, y, z);
            case P_HERBALIST -> herbalist(s, forest, x, y, z);
            case P_ASSEMBLY -> {
                stones(s, forest, x, z);
                var council = new ForestTrees.Kind[]{ForestTrees.Kind.MANY, ForestTrees.Kind.GUARD, ForestTrees.Kind.SCREAM, ForestTrees.Kind.OBSERVER};
                for (int i = 0; i < COUNCIL_TREES.length; i++) {
                    int[] offset = COUNCIL_TREES[i];
                    sentinel(s, x + offset[0], z + offset[1], Direction.getNearest(-offset[0], 0, -offset[1]), true, 13, council[i]);
                }
                s.block(x, y + 1, z, Blocks.CHISELED_STONE_BRICKS);
                s.state(x, y + 2, z, Blocks.MOSS_CARPET.defaultBlockState());
                // кореневі лави між деревами ради
                for (Direction d : SIDES)
                    for (int k = -1; k <= 1; k++) {
                        int wx = x + d.getStepX() * 3 + d.getClockWise().getStepX() * k, wz = z + d.getStepZ() * 3 + d.getClockWise().getStepZ() * k;
                        if (dry(s, wx, wz)) s.state(wx, s.ground(wx, wz) + 1, wz, log(DARK, d.getClockWise().getAxis()));
                    }
            }
            default -> { }
        }
    }

    static void observe(ServerPlayer player, HiddenForests.Forest forest) {
        var level = player.serverLevel();
        for (int[] place : forest.trails().places) {
            if (Math.hypot(player.getX() - place[0], player.getZ() - place[1]) > 28) continue;
            int[][] trees = switch (place[2]) {
                case P_FACES -> FACE_TREES;
                case P_ASSEMBLY -> COUNCIL_TREES;
                case P_BOG -> BOG_TREE;
                case P_STONE -> STONE_TREE;
                default -> null;
            };
            if (trees == null) continue;
            for (int[] tree : trees) {
                int x = place[0] + tree[0], z = place[1] + tree[1];
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int height = level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG,
                        level, level.getChunkSource().randomState());
                BlockPos pos = new BlockPos(x, height + 2, z);
                var state = level.getBlockState(pos);
                if (!state.is(ForestItems.barkFace)) continue;
                ForestTrees.observe(player, pos, state);
            }
        }
    }

    /** Старе дерево з обличчям: товстий комель, корені віялом, кілька гілок і нерівна крона. Обличчя — на третьому блоці. */
    private static void sentinel(ForestSites.Sink s, int x, int z, Direction facing, boolean master, int height, ForestTrees.Kind kind) {
        int y = s.ground(x, z);
        if (s.solidGround(x, z) != y) return;
        Direction across = facing.getClockWise();
        int wood = master ? DARK : SPRUCE;
        var leafState = (master ? ForestItems.crownLeaves : ForestItems.gloamLeaves).defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
        for (int h = 1; h <= height; h++) {
            var state = h == 3 ? ForestItems.barkFace.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                    .setValue(ForestItems.BarkFaceBlock.KIND, kind)
                    : h % 5 == 0 && roll(x, h, z, 2) == 0 ? stripped(wood, Direction.Axis.Y) : bark(wood);
            s.state(x, y + h, z, state);
            if (h < height - 3) {
                s.state(x + across.getStepX(), y + h, z + across.getStepZ(), bark(wood));
                s.state(x - facing.getStepX(), y + h, z - facing.getStepZ(), bark(wood));
            }
            if (h <= 2) s.state(x - across.getStepX(), y + h, z - across.getStepZ(), bark(wood));
        }
        // корені: по два на бік, кожен спершу над землею, далі пірнає
        for (Direction d : SIDES) {
            if (d == facing) continue;
            for (int k = 2; k <= 4; k++) {
                int rx = x + d.getStepX() * k + (d == facing.getOpposite() ? across.getStepX() : 0), rz = z + d.getStepZ() * k + (d == facing.getOpposite() ? across.getStepZ() : 0);
                if (!dry(s, rx, rz)) break;
                int g = s.ground(rx, rz);
                s.state(rx, k <= 2 ? g + 1 : g, rz, log(wood, d.getAxis()));
                if (k == 4 && roll(rx, g, rz, 2) == 0) soft(s, rx, g + 1, rz, Blocks.MOSS_CARPET.defaultBlockState());
            }
        }
        // гілки
        for (int direction : new int[]{-1, 1}) {
            int by = y + height - 3 - (direction > 0 ? 1 : 0);
            for (int n = 1; n <= 4; n++) {
                int rx = x + across.getStepX() * n * direction, rz = z + across.getStepZ() * n * direction;
                s.state(rx, by + n / 2, rz, log(wood, across.getAxis()));
            }
            blob(s, x + across.getStepX() * 4 * direction, by + 3, z + across.getStepZ() * 4 * direction, 2, leafState);
        }
        int bx = x - facing.getStepX() * 3, bz = z - facing.getStepZ() * 3;
        for (int n = 1; n <= 3; n++) s.state(x - facing.getStepX() * n, y + height - 1 + n / 2, z - facing.getStepZ() * n, log(wood, facing.getAxis()));
        blob(s, bx, y + height + 2, bz, 2, leafState);
        blob(s, x, y + height + 2, z, 3, leafState);
        // те, що росте перед обличчям
        int fx = x + facing.getStepX(), fz = z + facing.getStepZ();
        if (kind != ForestTrees.Kind.OBSERVER && s.ground(fx, fz) == s.solidGround(fx, fz)
                && Math.abs(s.ground(fx, fz) - y) <= 1) {
            s.floor(fx, y, fz, Blocks.ROOTED_DIRT, 3);
            s.block(fx, y, fz, Blocks.ROOTED_DIRT);
            s.block(fx, y + 1, fz, Blocks.MANGROVE_ROOTS);
            if (kind == ForestTrees.Kind.SCREAM) s.block(fx, y + 2, fz, Blocks.IRON_BARS);
            if (kind == ForestTrees.Kind.WHISPER) {
                int mx = x - across.getStepX(), mz = z - across.getStepZ();
                s.state(mx, y + 1, mz, bark(wood));
                charm(s, x, y + 4, z, across.getOpposite(), 0);
            }
            if (kind == ForestTrees.Kind.WEEP)
                for (int k = 1; k <= 2; k++) soft(s, fx, y + 4 - k + 1, fz, Blocks.HANGING_ROOTS.defaultBlockState());
        } else if (s.ground(fx, fz) == s.solidGround(fx, fz)) soft(s, fx, s.ground(fx, fz) + 1, fz, Blocks.FERN.defaultBlockState());
    }

    static void leaves(ForestSites.Sink s, int x, int y, int z, int radius, boolean master) {
        var leaf = (master ? ForestItems.crownLeaves : ForestItems.gloamLeaves).defaultBlockState()
                .setValue(BlockStateProperties.PERSISTENT, true);
        for (int dx = -radius; dx <= radius; dx++)
            for (int dz = -radius; dz <= radius; dz++)
                for (int dy = -1; dy <= 1; dy++) {
                    if (!s.contains(x + dx, z + dz) || dx * dx + dz * dz + dy * dy * 3 > radius * radius) continue;
                    BlockPos p = new BlockPos(x + dx, y + dy, z + dz);
                    if (ForestFeatures.soft(s.world.getBlockState(p))) s.state(p.getX(), p.getY(), p.getZ(), leaf);
                }
    }

    // ------------------------------------------------------------------ грибне коло

    private static void fungus(ForestSites.Sink s, int x, int z) {
        // земля під грибницею: підзол, темні плями, тут і там мох
        for (int dx = -7; dx <= 7; dx++)
            for (int dz = -7; dz <= 7; dz++) {
                int wx = x + dx, wz = z + dz;
                if (!s.contains(wx, wz) || dx * dx + dz * dz > 49 - roll(wx, 0, wz, 8)) continue;
                int g = s.ground(wx, wz);
                if (!soilAt(s, wx, g, wz)) continue;
                int pick = roll(wx, 1, wz, 6);
                s.block(wx, g, wz, pick < 3 ? Blocks.PODZOL : pick < 5 ? Blocks.ROOTED_DIRT : Blocks.MOSS_BLOCK);
            }
        // три великі гриби: червоні з куполом і звислим краєм, брунатний — пласкою шапкою
        for (int[] p : new int[][]{{-4, -3, 5}, {3, 4, 4}, {4, -5, 6}}) {
            int wx = x + p[0], wz = z + p[1], floor = s.ground(wx, wz);
            boolean brown = p[2] == 4;
            for (int h = 1; h <= p[2]; h++) s.block(wx, floor + h, wz, Blocks.MUSHROOM_STEM);
            int cap = floor + p[2] + 1;
            Block capBlock = brown ? Blocks.BROWN_MUSHROOM_BLOCK : Blocks.RED_MUSHROOM_BLOCK;
            for (int dx = -3; dx <= 3; dx++)
                for (int dz = -3; dz <= 3; dz++) {
                    int a = Math.abs(dx), b = Math.abs(dz);
                    if (brown) {
                        if (a + b <= 4 && !(a == 3 && b == 3)) s.block(wx + dx, cap, wz + dz, capBlock);
                    } else {
                        if (a <= 1 && b <= 1) s.block(wx + dx, cap, wz + dz, capBlock);
                        if ((a == 2 && b <= 1 || b == 2 && a <= 1)) {
                            s.block(wx + dx, cap - 1, wz + dz, capBlock);
                            if (roll(wx + dx, cap, wz + dz, 3) == 0) s.block(wx + dx, cap - 2, wz + dz, capBlock);
                        }
                    }
                }
            s.block(wx + 1, cap - 1, wz, Blocks.SHROOMLIGHT);
            // під шапкою — дрібні грибочки
            for (Direction d : SIDES) {
                int gx = wx + d.getStepX() * 2, gz = wz + d.getStepZ() * 2;
                if (roll(gx, 2, gz, 2) == 0 && dry(s, gx, gz)) soft(s, gx, s.ground(gx, gz) + 1, gz, (brown ? Blocks.BROWN_MUSHROOM : Blocks.RED_MUSHROOM).defaultBlockState());
            }
        }
        // відьмине коло — брунатні гриби по колу; за три блоки від середини на чотири сторони вони є завжди
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            int wx = x + (int) Math.round(Math.cos(a) * 3), wz = z + (int) Math.round(Math.sin(a) * 3);
            if (i % 4 != 0 && roll(wx, 3, wz, 3) == 0) continue;
            int g = s.ground(wx, wz);
            if (soilAt(s, wx, g, wz) || i % 4 == 0) s.block(wx, g + 1, wz, Blocks.BROWN_MUSHROOM);
        }
        // трухлява колода з лишайником і грибами
        fallen(s, x - 3, z + 6, Direction.EAST, 5, OAK);
        int lx = x + 6, lz = z + 1;
        if (dry(s, lx, lz)) {
            s.state(lx, s.ground(lx, lz) + 1, lz, Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.DOWN, true));
        }
        cover(s, x, z, 9, 18, COVER_DARK, 4);
    }

    // ------------------------------------------------------------------ дупласта колода

    /** Повалений велетень, усередині порожній: можна пролізти, сховатися від дощу, знайти смолу. */
    private static void hollow(ForestSites.Sink s, int x, int y, int z, boolean master) {
        int wood = master ? DARK : SPRUCE;
        for (int dz = -6; dz <= 6; dz++)
            for (int dx = -2; dx <= 2; dx++)
                for (int dy = 0; dy <= 4; dy++) {
                    int wx = x + dx, wz = z + dz;
                    if (!s.contains(wx, wz)) continue;
                    double r = Math.hypot(dx, dy - 2);
                    if (dy == 0 && Math.abs(dx) <= 1) s.floor(wx, y, wz, Blocks.ROOTED_DIRT, 0);
                    if (r > 2.6) continue;
                    // зламаний кінець на півдні — рваний; згори кілька дір, де кора обсипалася
                    boolean broken = dz == 6 && roll(wx, dy, wz, 3) == 0 || dz == 5 && dy == 4 && dx == 0;
                    boolean hole = dy == 4 && dx == 0 && (dz == -2 || dz == 2) && roll(wx, 7, wz, 2) == 0;
                    if (r <= 1.5 || broken || hole) {
                        if (dy > 0) s.block(wx, y + dy, wz, Blocks.AIR);
                        continue;
                    }
                    s.state(wx, y + dy, wz, roll(wx, dy, wz, 8) == 0 ? stripped(wood, Direction.Axis.Z) : log(wood, Direction.Axis.Z));
                    if (dy == 4 && roll(wx, 5, wz, 3) > 0) soft(s, wx, y + 5, wz, Blocks.MOSS_CARPET.defaultBlockState());
                }
        // вивернутий корінь на північному кінці
        for (int dx = -3; dx <= 3; dx++)
            for (int dy = 0; dy <= 5; dy++) {
                if (Math.hypot(dx, dy - 2.5) > 3.3) continue;
                int wx = x + dx, wz = z - 7;
                s.block(wx, y + dy, wz, Math.hypot(dx, dy - 2.5) > 2.4 ? Blocks.MANGROVE_ROOTS : Blocks.ROOTED_DIRT);
            }
        s.block(x, y, z - 8, Blocks.COARSE_DIRT);
        s.block(x + 1, y, z - 8, Blocks.MUD);
        // обламаний сук
        s.state(x + 3, y + 3, z - 1, log(wood, Direction.Axis.X));
        s.state(x + 4, y + 4, z - 1, log(wood, Direction.Axis.X));
        // всередині
        s.block(x + 1, y + 1, z - 3, Blocks.BROWN_MUSHROOM);
        s.state(x - 1, y + 2, z + 2, Blocks.GLOW_LICHEN.defaultBlockState().setValue(BlockStateProperties.WEST, true));
        s.state(x, y + 1, z - 1, Blocks.MOSS_CARPET.defaultBlockState());
        stash(s, x + 1, y + 1, z + 3, ForestItems.resin.getDefaultInstance(),
                "Дупло", "Лишаю смолу тут, під колодою. Якщо повернуся до тієї ж розвилки втретє, торкнуся мітки на камені.");
        cover(s, x, z, 9, 22, COVER_DAMP, 0);
    }

    // ------------------------------------------------------------------ болітце

    private static void bog(ForestSites.Sink s, int x, int y, int z) {
        for (int dx = -6; dx <= 6; dx++)
            for (int dz = -6; dz <= 6; dz++) {
                if (!s.contains(x + dx, z + dz)) continue;
                int d = dx * dx + dz * dz + roll(x + dx, 0, z + dz, 5) - 2;
                if (d > 36) continue;
                int wx = x + dx, wz = z + dz;
                boolean water = d < 26 && Math.abs(dx) > 1;
                s.floor(wx, y - 1, wz, Blocks.CLAY, 6);
                s.block(wx, y - 2, wz, Blocks.CLAY);
                s.block(wx, y - 1, wz, Blocks.MUD);
                s.block(wx, y, wz, water ? Blocks.WATER : Blocks.MUD);
                if (water && roll(wx, 1, wz, 6) == 0) s.block(wx, y + 1, wz, Blocks.LILY_PAD);
                else if (!water && Math.abs(dx) > 1 && roll(wx, 2, wz, 3) == 0) {
                    s.block(wx, y + 1, wz, Blocks.SUGAR_CANE);
                    if (roll(wx, 3, wz, 2) == 0) s.block(wx, y + 2, wz, Blocks.SUGAR_CANE);
                } else if (!water && Math.abs(dx) > 1 && roll(wx, 4, wz, 4) == 0) soft(s, wx, y + 1, wz, Blocks.FERN.defaultBlockState());
                // кладка з колод посередині: ті, що вціліли, і ті, що вже сіли в багно
                if (Math.abs(dx) <= 1) {
                    if (dx == 0) s.state(wx, y, wz, roll(wx, 5, wz, 4) == 0 ? Blocks.MUD.defaultBlockState() : log(SPRUCE, Direction.Axis.Z));
                    else if (dz % 3 == 0) s.state(wx, y, wz, log(SPRUCE, Direction.Axis.X));
                }
            }
        // мертві дерева, мох і повалений стовбур, що сповз у воду
        dead(s, x - 6, z + 4, BIRCH, 6);
        dead(s, x + 3, z - 7, OAK, 5);
        for (int k = 2; k <= 4; k++) s.state(x - k, y, z - 3, log(OAK, Direction.Axis.X));
        soft(s, x - 3, y + 1, z - 3, Blocks.MOSS_CARPET.defaultBlockState());
        cover(s, x, z, 10, 26, COVER_DAMP, 7);
    }

    // ------------------------------------------------------------------ камені з насічками

    private static void stones(ForestSites.Sink s, HiddenForests.Forest forest, int x, int z) {
        for (int[] p : new int[][]{{-4, -3, 3}, {5, -2, 4}, {-3, 4, 2}, {3, 4, 3}}) {
            int wx = x + p[0], wz = z + p[1], floor = s.ground(wx, wz);
            int glyph = (int) (ForestFeatures.h(wx, forest.key, wz) & 3);
            // камінь трохи заглиблений, з п'ятою з бруківки й мохом на маківці
            s.block(wx, floor, wz, Blocks.COBBLESTONE);
            for (int h = 1; h <= p[2]; h++)
                s.block(wx, floor + h, wz, h == p[2] ? Blocks.MOSSY_STONE_BRICKS : roll(wx, h, wz, 3) == 0 ? Blocks.ANDESITE : Blocks.MOSSY_COBBLESTONE);
            if (p[2] >= 3) s.block(wx - 1, floor + 1, wz, Blocks.MOSSY_COBBLESTONE);
            soft(s, wx, floor + p[2] + 1, wz, Blocks.MOSS_CARPET.defaultBlockState());
            charm(s, wx, floor + p[2] - 1, wz, Direction.SOUTH, glyph);
            // біля підніжжя — дрібні камінці, які хтось склав
            int ox = wx + 1, oz = wz + 1;
            if (dry(s, ox, oz)) soft(s, ox, s.ground(ox, oz) + 1, oz, pebble());
        }
        s.block(x, s.ground(x, z) + 1, z, Blocks.CHISELED_STONE_BRICKS);
        for (Direction d : SIDES) {
            int wx = x + d.getStepX(), wz = z + d.getStepZ();
            if (dry(s, wx, wz) && soilAt(s, wx, s.ground(wx, wz), wz)) s.block(wx, s.ground(wx, wz), wz, Blocks.MOSSY_COBBLESTONE);
        }
        cover(s, x, z, 9, 16, COVER_FOREST, 2);
    }

    // ------------------------------------------------------------------ 1. землянка

    /** Землянка в одному з чотирьох станів: доглянута, давно покинута, затоплена, обвалена. */
    private static void shelter(ForestSites.Sink s, HiddenForests.Forest forest, int x, int y, int z) {
        int state = roll(x, (int) forest.key, z, 4);
        Direction front = Direction.getNearest(forest.cx - x, 0, forest.cz - z).getOpposite();
        Frame f = new Frame(x, y, z, front);
        dugout(s, f, state, forest.master ? DARK : SPRUCE);
        // навколо — дрова, стежка, згасле вогнище перед входом
        if (state == 0) {
            for (int v = -1; v <= 1; v++) f.put(s, 5, 1, v, log(SPRUCE, front.getAxis()));
            f.put(s, 2, 1, 6, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
            f.put(s, 3, 1, 6, log(OAK, front.getClockWise().getAxis()));
        } else {
            stump(s, f.wx(-4, 5), f.wz(-4, 5), SPRUCE, true);
            fallen(s, f.wx(4, 4), f.wz(4, 4), front, 4, SPRUCE);
        }
        int gx = state == 2 ? f.wx(0, 3) : f.wx(-2, 0), gz = state == 2 ? f.wz(0, 3) : f.wz(-2, 0);
        stash(s, gx, y, gz, ForestItems.wildHoney.getDefaultInstance(), "Щоденник мандрівника",
                state == 0 ? "Хтось тут живе: піч тепла, вода свіжа. Я лишив мед і не брав нічого. Увечері знову вийшов до червоної стрічки."
                        : "Увечері знову вийшов до червоної стрічки. Завтра піду по мітках. На другому стовпчику такий самий знак.");
        cover(s, x, z, 9, 16, state == 0 ? COVER_CAMP : COVER_DAMP, 6);
    }

    // ------------------------------------------------------------------ хата травниці

    private static void herbalist(ForestSites.Sink s, HiddenForests.Forest forest, int x, int y, int z) {
        Direction front = SIDES[roll(x, 1, z, 4)];
        Frame f = new Frame(x, y, z, front);
        hut(s, f, 2, 2, ABANDONED, SPRUCE);
        // всередині: сушарка з травами, глечики, зілля в кутку
        f.put(s, 0, 1, -1, facing(DecorBlocks.SUSHYLKA, front));
        f.put(s, -1, 1, 1, net.mcreator.mythologyolenchik.decor.Retired.makitra());
        f.put(s, 1, 2, 1, Blocks.COBWEB);
        // під стріхою пучки трав — гілочки з листям
        for (int u : new int[]{-2, 2}) f.put(s, u, 3, 3, Blocks.HANGING_ROOTS);
        // город травниці перед хатою: гряди з квітами й травами, пліт, перелаз
        for (int u = -6; u <= -4; u++)
            for (int v = -2; v <= 3; v++) {
                int wx = f.wx(u, v), wz = f.wz(u, v);
                if (!dry(s, wx, wz)) continue;
                int g = s.ground(wx, wz);
                boolean edge = u == -6 || v == -2 || v == 3;
                if (edge) {
                    if (!(u == -5 && v == 3)) s.block(wx, g + 1, wz, DecorBlocks.POLE_FENCE);
                    continue;
                }
                s.block(wx, g, wz, v % 2 == 0 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT);
                Block herb = switch (roll(wx, 2, wz, 6)) {
                    case 0 -> Blocks.CORNFLOWER;
                    case 1 -> Blocks.LILY_OF_THE_VALLEY;
                    case 2 -> Blocks.AZURE_BLUET;
                    case 3 -> Blocks.FERN;
                    case 4 -> Blocks.BROWN_MUSHROOM;
                    default -> Blocks.OXEYE_DAISY;
                };
                soft(s, wx, g + 1, wz, herb.defaultBlockState());
            }
        f.put(s, -5, 1, 3, facing(DecorBlocks.PERELAZ, front));
        // біля стіни — колода-ослін і бочка з дощовою водою
        f.put(s, 3, 1, 1, log(SPRUCE, front.getAxis()));
        f.put(s, 3, 1, 3, Blocks.WATER_CAULDRON.defaultBlockState().setValue(BlockStateProperties.LEVEL_CAULDRON, 2));
        stash(s, f.wx(1, 1), y + 1, f.wz(1, 1), ForestItems.healingMoss.getDefaultInstance(), "Нотатка травниці",
                "Біля каменів з однаковими насічками стежка виводить далі. Я залишила тут трохи моху, може, комусь знадобиться.");
        tree(s, f.wx(5, -4), f.wz(5, -4), BIRCH, 7, leaf(BIRCH));
        cover(s, x, z, 9, 20, COVER_MEADOW, 4);
    }

    static void stash(ForestSites.Sink s, int x, int y, int z, ItemStack gift, String title, String page) {
        stash(s, x, y, z, gift, title, page, 0);
    }

    /** Колись — бочка з книжкою; тепер аркуш на підлозі, а подарунок загорнуто в нього. */
    static void stash(ForestSites.Sink s, int x, int y, int z, ItemStack gift, String title, String page, int clue) {
        ForestPages.worldgen(s, x, y, z, gift, title, page, clue);
    }
}
