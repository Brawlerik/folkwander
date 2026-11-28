package net.mcreator.mythologyolenchik.forest;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.mcreator.mythologyolenchik.forest.ForestBuild.*;
import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

/**
 * Три місця з плану XIII (Claude): галявина повішених знаків (10), дерево-схованка (9), оселя старого сторожа (22).
 */
final class ForestOutposts {
    private ForestOutposts() {}

    static void build(ForestSites.Sink s, HiddenForests.Forest forest, int x, int z, int type) {
        int y = s.ground(x, z);
        if (y != s.solidGround(x, z)) return;
        switch (type) {
            case P_SIGN_GLADE -> signGlade(s, forest, x, y, z);
            case P_CACHE_TREE -> cacheTree(s, forest, x, y, z);
            case P_WARDEN_HOME -> wardenHome(s, forest, x, y, z);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ галявина повішених знаків

    /** Дерева колом, з гілок до середини звисають десятки табличок і стрічок; одні допомагають, інші водять колом. */
    private static void signGlade(ForestSites.Sink s, HiddenForests.Forest forest, int x, int y, int z) {
        pad(s, x, y, z, 5, Blocks.COARSE_DIRT, Blocks.GRASS_BLOCK, 45, 6);
        int count = 7, message = 0;
        int[] pool = {0, 1, 2, 3, 4, 5, 8, 12, 13, 14, 15, 16, 17, 11};
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count + roll(x, y, z, 6) * .1;
            int tx = x + (int) Math.round(Math.cos(a) * 8), tz = z + (int) Math.round(Math.sin(a) * 8);
            int wood = i % 3 == 0 ? BIRCH : OAK;
            if (!dry(s, tx, tz) || !s.touches(tx, tz, 6)) continue;
            int g = s.ground(tx, tz);
            tree(s, tx, tz, wood, 8 + roll(tx, g, tz, 2), leaf(wood));
            // довга гола гілка до середини галявини, з неї звисають таблички
            Direction in = Direction.getNearest(x - tx, 0, z - tz);
            int bh = g + 5 + i % 2;
            for (int k = 1; k <= 4; k++) {
                int bx = tx + in.getStepX() * k, bz = tz + in.getStepZ() * k;
                s.state(bx, bh, bz, log(wood, in.getAxis()));
                if (k >= 2 && free(s, bx, bh - 1, bz)) {
                    hanging(s, bx, bh - 1, bz, wood, roll(bx, bh, bz, 16), pool[(i * 3 + k) % pool.length]);
                    message++;
                }
            }
            // стрічки й насічені дощечки на стовбурі
            Direction out = in.getOpposite();
            s.ribbon(tx + in.getStepX(), g + 3, tz + in.getStepZ(), in);
            s.state(tx + out.getStepX(), g + 2, tz + out.getStepZ(), trapdoor(wood, out, true, false));
            charm(s, tx, g + 4, tz, in.getClockWise(), i);
        }
        // посередині — суха береза, уся в знаках, і купка камінців
        dead(s, x, z, BIRCH, 6);
        for (int k = 0; k < 4; k++) charm(s, x, y + 2 + k, z, SIDES[k], k == 1 ? 1 : 3);
        for (Direction d : SIDES) soft(s, x + d.getStepX() * 2, y + 1, z + d.getStepZ() * 2, pebble());
        // хтось ходив колом: витоптані сліди довкола
        for (int k = 0; k < 8; k++) {
            double a0 = k * Math.PI / 4, a1 = (k + 1) * Math.PI / 4;
            footprints(s, x + (int) Math.round(Math.cos(a0) * 4), z + (int) Math.round(Math.sin(a0) * 4),
                    x + (int) Math.round(Math.cos(a1) * 4), z + (int) Math.round(Math.sin(a1) * 4), ForestItems.forestTracks);
        }
        ForestScenery.stash(s, x + 1, y + 1, z + 2, new ItemStack(Items.STRING, 3), "Свої знаки я в'язав вузлом",
                "Ті таблички, що кажуть повертати праворуч, вішав не чоловік: на них нема ні вузла, ні зарубки. Свої я в'язав вузлом. Іди туди, куди дивляться вузли.");
        cover(s, x, z, 10, 16, COVER_FOREST, 6);
    }

    // ------------------------------------------------------------------ дерево-схованка

    /** Старий товстий дуб із порожниною: вхід прикрито корінням, усередині запас, лист і місце переночувати. */
    private static void cacheTree(ForestSites.Sink s, HiddenForests.Forest forest, int x, int y, int z) {
        Direction door = SIDES[roll(x, y, z, 4)];
        Direction side = door.getClockWise();
        // стовбур 4×4 з порожниною 2×2
        for (int a = -1; a <= 2; a++)
            for (int b = -1; b <= 2; b++) {
                boolean corner = (a == -1 || a == 2) && (b == -1 || b == 2);
                int wx = x + a, wz = z + b;
                s.floor(wx, y, wz, Blocks.ROOTED_DIRT, 0);
                boolean hollow = a >= 0 && a <= 1 && b >= 0 && b <= 1;
                int top = corner ? 9 : 12;
                for (int h = 1; h <= top; h++) {
                    if (hollow && h <= 4) s.state(wx, y + h, wz, Blocks.AIR.defaultBlockState());
                    else s.state(wx, y + h, wz, roll(wx, h, wz, 7) == 0 ? stripped(OAK, Direction.Axis.Y) : bark(OAK));
                }
                if (hollow) s.block(wx, y, wz, Blocks.ROOTED_DIRT);
            }
        // вхід: прогризений отвір з боку door, прикритий завісою з коріння
        int cx = door.getStepX() > 0 || side.getStepX() > 0 ? 1 : 0, cz = door.getStepZ() > 0 || side.getStepZ() > 0 ? 1 : 0;
        int ex = x + (door.getStepX() > 0 ? 2 : door.getStepX() < 0 ? -1 : cx);
        int ez = z + (door.getStepZ() > 0 ? 2 : door.getStepZ() < 0 ? -1 : cz);
        s.block(ex, y + 1, ez, Blocks.AIR);
        s.block(ex, y + 2, ez, Blocks.HANGING_ROOTS);
        soft(s, ex + door.getStepX(), s.ground(ex + door.getStepX(), ez + door.getStepZ()) + 1, ez + door.getStepZ(),
                Blocks.FERN.defaultBlockState());
        tall(s, ex + door.getStepX() + side.getStepX(), s.ground(ex + door.getStepX() + side.getStepX(), ez + door.getStepZ() + side.getStepZ()) + 1,
                ez + door.getStepZ() + side.getStepZ(), Blocks.LARGE_FERN);
        // нутро: сіно-постіль, бочка із запасом, свічка, лист
        int ix = ex - door.getStepX(), iz = ez - door.getStepZ();          // клітинка біля входу
        int bx = ix - door.getStepX(), bz = iz - door.getStepZ();          // дальня клітинка
        s.block(bx, y + 1, bz, Blocks.HAY_BLOCK);
        int ox = bx + side.getStepX(), oz = bz + side.getStepZ();
        if (!(ox >= x && ox <= x + 1 && oz >= z && oz <= z + 1)) {
            ox = bx - side.getStepX();
            oz = bz - side.getStepZ();
        }
        s.block(ox, y + 1, oz, Blocks.BARREL);
        if (s.contains(ox, oz) && s.world.getBlockEntity(new BlockPos(ox, y + 1, oz)) instanceof BarrelBlockEntity barrel) {
            barrel.setItem(4, new ItemStack(Items.BREAD, 3));
            barrel.setItem(13, new ItemStack(Items.DRIED_KELP, 5));
            barrel.setItem(22, new ItemStack(Items.BROWN_MUSHROOM, 4));
        }
        s.state(ox, y + 2, oz, candle(1, false));
        int px = ix + (ox - bx), pz = iz + (oz - bz);
        ForestScenery.stash(s, px, y + 1, pz, new ItemStack(Items.APPLE, 2), "Лист у дуплі",
                "Хто знайде, не бери всього. Я ночував тут три ночі, і ніщо не прийшло. Дуб пам'ятає тих, хто його не рубав. Лишаю хліб для наступного.");
        // гілля й крона
        for (Direction d : SIDES) {
            int lx = x + (d.getStepX() > 0 ? 2 : d.getStepX() < 0 ? -1 : 0), lz = z + (d.getStepZ() > 0 ? 2 : d.getStepZ() < 0 ? -1 : 0);
            int len = 2 + roll(lx, y, lz, 2), by = y + 9 + roll(lx, y + 1, lz, 2);
            for (int k = 1; k <= len; k++) s.state(lx + d.getStepX() * k, by + (k > 1 ? 1 : 0), lz + d.getStepZ() * k, log(OAK, d.getAxis()));
            blob(s, lx + d.getStepX() * len, by + 2, lz + d.getStepZ() * len, 3, leaf(OAK));
        }
        blob(s, x, y + 13, z, 4, leaf(OAK));
        // коріння по землі
        for (Direction d : SIDES)
            for (int k = 1; k <= 2; k++) {
                int rx = x + (d.getStepX() > 0 ? 2 : d.getStepX() < 0 ? -1 : (k == 1 ? 0 : 1)) + d.getStepX() * k;
                int rz = z + (d.getStepZ() > 0 ? 2 : d.getStepZ() < 0 ? -1 : (k == 1 ? 1 : 0)) + d.getStepZ() * k;
                if (d == door || !dry(s, rx, rz)) continue;
                s.state(rx, s.ground(rx, rz) + (k == 1 ? 1 : 0), rz, log(OAK, d.getAxis()));
            }
        cover(s, x, z, 8, 22, COVER_DAMP, 4);
    }

    // ------------------------------------------------------------------ оселя старого сторожа

    /** Сторожка-зруб на межі внутрішньої Пущі, поруч — високе сидіння серед дерев і грот під корінням. */
    private static void wardenHome(ForestSites.Sink s, HiddenForests.Forest forest, int x, int y, int z) {
        Direction front = Direction.getNearest(forest.cx - x, 0, forest.cz - z).getOpposite();
        Frame f = new Frame(x, y, z, front);
        Direction.Axis facade = f.across().getAxis(), sides = front.getAxis();
        // зруб 5×5 (нутро 3×3)
        for (int u = -3; u <= 3; u++)
            for (int v = -3; v <= 3; v++) {
                int wx = f.wx(u, v), wz = f.wz(u, v);
                if (!s.contains(wx, wz)) continue;
                s.floor(wx, y, wz, Blocks.COBBLESTONE, 8);
                s.block(wx, y, wz, Math.abs(u) <= 1 && Math.abs(v) <= 1 ? Blocks.SPRUCE_PLANKS
                        : Math.abs(u) == 3 || Math.abs(v) == 3 ? Blocks.GRASS_BLOCK : Blocks.COBBLESTONE);
            }
        for (int u = -2; u <= 2; u++)
            for (int v = -2; v <= 2; v++) {
                boolean eu = Math.abs(u) == 2, ev = Math.abs(v) == 2;
                if (!eu && !ev) continue;
                for (int h = 1; h <= 3; h++) {
                    boolean doorway = u == 0 && v == 2 && h <= 2;
                    boolean window = h == 2 && (eu && v == 0 || v == -2 && u == 0);
                    if (doorway) continue;
                    BlockState st = eu && ev ? log(SPRUCE, Direction.Axis.Y)
                            : window ? Blocks.SPRUCE_FENCE.defaultBlockState()
                            : log(SPRUCE, ev ? facade : sides);
                    f.put(s, u, h, v, st);
                }
            }
        var door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front)
                .setValue(BlockStateProperties.OPEN, true);
        f.put(s, 0, 1, 2, door);
        f.put(s, 0, 2, 2, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        roof(s, f, 2, 2, 12, false);
        // нутро: піч-кам'янка, лежанка, стіл, скриня з його речами
        f.put(s, -1, 1, -1, DecorBlocks.PICH);
        f.put(s, -1, 2, -1, DecorBlocks.PICH);
        for (int h = 3; h <= 8; h++) f.put(s, -1, h, -1, h >= 8 ? DecorBlocks.FIELDSTONE_WALL.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState());
        f.put(s, 1, 1, -1, slab(SPRUCE, false));
        f.put(s, 1, 1, 0, slab(SPRUCE, false));
        f.put(s, 1, 2, -1, Blocks.BROWN_CARPET);
        f.put(s, -1, 1, 1, facing(DecorBlocks.STIL, front));
        f.put(s, -1, 2, 1, candle(1, false));
        f.put(s, 0, 1, -1, facing(DecorBlocks.SKRYNIA, front));
        f.put(s, 1, 3, 1, Blocks.COBWEB);
        ForestScenery.stash(s, f.wx(0, 0), y + 1, f.wz(0, 0), new ItemStack(Items.SPYGLASS), "Сторож. Останній запис",
                "Сорок літ стеріг межу. Господар не злий і не добрий: він як зима. Я лишаю підзорну трубу тому, хто сяде на моє сидіння й дивитиметься, а не рубатиме.");
        // перед сторожкою: колода-лава, дровітня
        for (int u = -2; u <= -1; u++) f.put(s, u, 1, 4, log(SPRUCE, facade));
        for (int v = -2; v <= 1; v++)
            for (int h = 1; h <= 2; h++) f.put(s, 3, h, v, log(OAK, sides));
        // високе сидіння серед дерев
        int su = -6, sv = -1;
        for (int du : new int[]{0, 1})
            for (int dv : new int[]{0, 1}) {
                int wx = f.wx(su + du, sv + dv), wz = f.wz(su + du, sv + dv);
                if (!dry(s, wx, wz)) continue;
                int g = s.ground(wx, wz);
                for (int h = 1; h <= 5; h++) s.state(wx, g + h, wz, fence(SPRUCE));
            }
        int sg = s.ground(f.wx(su, sv), f.wz(su, sv));
        for (int du = -1; du <= 2; du++)
            for (int dv = -1; dv <= 2; dv++) s.state(f.wx(su + du, sv + dv), sg + 6, f.wz(su + du, sv + dv), slab(SPRUCE, false));
        s.state(f.wx(su, sv + 1), sg + 7, f.wz(su, sv + 1), stairs(SPRUCE, front.getOpposite(), false));
        for (int h = 1; h <= 6; h++)
            s.state(f.wx(su + 1, sv + 3), sg + h, f.wz(su + 1, sv + 3), Blocks.LADDER.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, front));
        for (int h = 1; h <= 6; h++) s.state(f.wx(su + 1, sv + 2), sg + h, f.wz(su + 1, sv + 2), h == 6 ? slab(SPRUCE, false) : fence(SPRUCE));
        tree(s, f.wx(su - 2, sv - 2), f.wz(su - 2, sv - 2), SPRUCE, 11, leaf(SPRUCE));
        tree(s, f.wx(su + 3, sv - 3), f.wz(su + 3, sv - 3), OAK, 9, leaf(OAK));
        // грот під корінням за хатою: там він ховався від негоди
        int gu = 1, gv = -6;
        for (int du = -1; du <= 1; du++)
            for (int h = 1; h <= 3; h++) {
                boolean wall = Math.abs(du) == 1 || h == 3;
                f.put(s, gu + du, h, gv, wall ? (roll(f.wx(gu + du, gv), h, f.wz(gu + du, gv), 3) == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : bark(DARK))
                        : Blocks.AIR.defaultBlockState());
                f.put(s, gu + du, h, gv - 1, bark(DARK));
            }
        f.put(s, gu, 2, gv + 1, Blocks.HANGING_ROOTS);
        f.put(s, gu, 3, gv + 1, bark(DARK));
        f.put(s, gu, 1, gv, Blocks.MOSS_CARPET);
        tree(s, f.wx(gu, gv - 2), f.wz(gu, gv - 2), DARK, 10, leaf(DARK));
        // стежка від дверей і знак сторожа на одвірку
        for (int v = 3; v <= 7; v++) {
            int wx = f.wx(0, v), wz = f.wz(0, v);
            if (soilAt(s, wx, s.ground(wx, wz), wz)) s.block(wx, s.ground(wx, wz), wz, Blocks.DIRT_PATH);
        }
        charm(s, f.wx(1, 2), y + 2, f.wz(1, 2), front, 2);
        cover(s, x, z, 10, 18, COVER_FOREST, 4);
    }
}
