package net.mcreator.mythologyolenchik.forest;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.mcreator.mythologyolenchik.forest.ForestBuild.*;
import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

/**
 * Малі споруди прихованих лісів (план XIII). Переписано (Claude): кожна — ціла композиція з деревами, підліском,
 * слідами людей і речами, а не голий майданчик. Координати, на які спирається інший код, збережено:
 * вогнище табору (x, y+1, z+1), вівтар проклятого гаю (x, y+1, z) і груба земля довкола нього.
 */
final class ForestStructures {
    private ForestStructures() {}

    static void build(ForestSites.Sink s, HiddenForests.Forest forest, int x, int z, int type) {
        int y = s.ground(x, z);
        if (y != s.solidGround(x, z)) return;
        switch (type) {
            case P_HUNT_CAMP -> camp(s, forest, x, y, z);
            case P_DREAM_GLADE -> glade(s, forest, x, y, z);
            case P_CURSED -> cursed(s, x, y, z);
            case P_ROOT_NEST -> nest(s, forest, x, y, z);
            case P_WRECK -> wagon(s, forest, x, y, z);
            case P_FLOODED_HUT -> flooded(s, forest, x, y, z);
            case P_HEARTH -> fireplace(s, forest, x, y, z);
            case P_WEIR -> crossing(s, forest, x, y, z);
            case P_CELLAR -> cellar(s, forest, x, y, z);
            case P_EXILE -> exile(s, forest, x, y, z);
            case P_HOLLOW_CHAIN -> connectedHollows(s, x, y, z);
            default -> { }
        }
    }

    private static BlockState crown(HiddenForests.Forest f, int wood) {
        return f.master && wood == DARK ? ForestItems.crownLeaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true) : leaf(wood);
    }

    /** Кілька живих дерев по краю — щоб місце стояло в лісі, а не на голій плямі. */
    private static void rim(ForestSites.Sink s, HiddenForests.Forest f, int x, int z, int r, int count, int[] woods) {
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count + roll(x, i, z, 100) * .01;
            int tx = x + (int) Math.round(Math.cos(a) * r), tz = z + (int) Math.round(Math.sin(a) * r);
            int wood = woods[roll(tx, 1, tz, woods.length)];
            tree(s, tx, tz, wood, wood == SPRUCE ? 9 + roll(tx, 2, tz, 4) : 5 + roll(tx, 2, tz, 3), crown(f, wood));
        }
    }

    // ------------------------------------------------------------------ 5. зламаний мисливський табір

    private static void camp(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        pad(s, x, y, z, 6, Blocks.COARSE_DIRT, Blocks.PODZOL, 40, 6);
        rim(s, f, x, z, 9, 5, new int[]{SPRUCE, OAK, SPRUCE, BIRCH});
        // вогнище в кам'яному колі, колоди-сидіння
        s.state(x, y + 1, z + 1, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = 0; dz <= 2; dz++)
                if (dx != 0 || dz != 1) s.state(x + dx, y + 1, z + dz, Blocks.COBBLESTONE_SLAB.defaultBlockState());
        s.state(x - 3, y + 1, z + 1, log(SPRUCE, Direction.Axis.Z));
        s.state(x - 3, y + 1, z + 2, log(SPRUCE, Direction.Axis.Z));
        s.state(x + 1, y + 1, z + 4, log(SPRUCE, Direction.Axis.X));
        s.state(x + 2, y + 1, z + 4, log(SPRUCE, Direction.Axis.X));
        // перший намет — цілий, з постіллю; другий — повалений вітром чи кимось
        tent(s, x - 4, y, z - 3, false);
        tent(s, x + 4, y, z - 3, true);
        // сушарка зі шкурами, бочка, дрова
        s.state(x + 4, y + 1, z + 2, facing(DecorBlocks.SUSHYLKA, Direction.WEST));
        s.block(x + 5, y + 1, z + 3, Blocks.BARREL);
        s.state(x + 5, y + 2, z + 3, facing(DecorBlocks.RIH, Direction.WEST)); // оленячі роги — здобич, яку не забрали
        s.state(x + 5, y + 1, z + 1, log(OAK, Direction.Axis.X));
        s.state(x + 5, y + 2, z + 1, log(OAK, Direction.Axis.X));
        s.block(x + 2, y + 1, z - 1, Blocks.BONE_BLOCK);
        // сильце між двома кілочками на звіриній стежці
        snare(s, x - 6, y, z + 4);
        cover(s, x, z, 7, 22, COVER_CAMP, 3);
        // сліди мисливця, що пішов «за свистом», — від вогнища в хащу
        footprints(s, x + 1, z + 3, x + 8, z + 10, ForestItems.forestTracks);
        ForestScenery.stash(s, x - 3, y + 1, z, new ItemStack(Items.ARROW, 4), "Записка мисливця",
                "Не йти за свистом. Якщо не вернуся, почніть пошук від згаслого вогнища.", 0);
    }

    private static void tent(ForestSites.Sink s, int x, int y, int z, boolean torn) {
        for (int v = 0; v <= 2; v++)
            for (int u = -2; u <= 2; u++) {
                int wx = x + u, wz = z + v;
                if (torn) {
                    if (Math.abs(u) <= 1 && roll(wx, 1, wz, 3) > 0) s.block(wx, y + 1, wz, roll(wx, 2, wz, 2) == 0 ? Blocks.BROWN_CARPET : Blocks.GRAY_CARPET);
                    continue;
                }
                int h = 3 - Math.abs(u);
                if (h >= 1) s.block(wx, y + h, wz, Math.abs(u) == 0 ? Blocks.BROWN_WOOL : Blocks.GRAY_WOOL);
                if (v == 0 && Math.abs(u) <= 1) s.block(wx, y + 1, wz, Blocks.GRAY_WOOL); // задня стінка
            }
        if (torn) {
            s.block(x - 1, y + 1, z + 3, Blocks.SPRUCE_FENCE);
            s.state(x + 1, y + 1, z + 1, log(SPRUCE, Direction.Axis.X)); // зламана жердина
            return;
        }
        s.block(x - 1, y + 1, z + 3, Blocks.SPRUCE_FENCE);
        s.block(x + 1, y + 1, z + 3, Blocks.SPRUCE_FENCE);
        s.block(x, y + 1, z + 1, Blocks.BROWN_CARPET);
        s.block(x, y + 1, z + 2, Blocks.BROWN_CARPET);
    }

    private static void snare(ForestSites.Sink s, int x, int y, int z) {
        int g = s.ground(x, z);
        s.block(x, g + 1, z, Blocks.SPRUCE_FENCE);
        s.block(x, s.ground(x, z + 3) + 1, z + 3, Blocks.SPRUCE_FENCE);
        for (int dz = 1; dz <= 2; dz++)
            soft(s, x, s.ground(x, z + dz) + 1, z + dz, Blocks.TRIPWIRE.defaultBlockState()
                    .setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true));
    }

    // ------------------------------------------------------------------ галявина дивної ночівлі

    private static void glade(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        pad(s, x, y, z, 7, Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, 18, 5);
        rim(s, f, x, z, 10, 6, new int[]{BIRCH, BIRCH, OAK});
        cover(s, x, z, 8, 45, COVER_MEADOW, 2);
        // джерельце між мшистими каменями
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = 0; dz <= 1; dz++) {
                s.block(x + 4 + dx, y - 1, z + 3 + dz, Blocks.CLAY);
                s.block(x + 4 + dx, y, z + 3 + dz, Blocks.WATER);
                s.block(x + 4 + dx, y + 1, z + 3 + dz, Blocks.AIR);
            }
        s.block(x + 6, y + 1, z + 3, Blocks.MOSSY_COBBLESTONE);
        s.block(x + 4, y + 1, z + 5, Blocks.MOSSY_COBBLESTONE);
        // постіль мандрівника: колода-узголів'я і ковдра, трохи осторонь — ніби ліжко хтось відсунув
        s.state(x - 3, y + 1, z, log(SPRUCE, Direction.Axis.Z));
        s.state(x - 3, y + 1, z + 1, log(SPRUCE, Direction.Axis.Z));
        s.block(x - 2, y + 1, z, Blocks.WHITE_CARPET);
        s.block(x - 2, y + 1, z + 1, Blocks.WHITE_CARPET);
        s.state(x - 1, y + 1, z - 2, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        // відьмине коло з грибів навколо постелі й величезні сліди, що обходять її
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI * 2 / 14;
            int wx = x - 2 + (int) Math.round(Math.cos(a) * 4), wz = z + (int) Math.round(Math.sin(a) * 4);
            if (i % 3 != 2) soft(s, wx, s.ground(wx, wz) + 1, wz, (i % 2 == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
        }
        footprints(s, x - 8, z - 6, x - 2, z - 6, ForestItems.giantTracks);
        footprints(s, x + 3, z - 5, x + 3, z + 2, ForestItems.giantTracks);
        ForestScenery.stash(s, x + 4, y + 1, z - 1, new ItemStack(Items.WHITE_WOOL), "Ніч на галявині",
                "Вранці біля ліжка були такі сліди, що я міг би в них лягти. Сьогодні спатиму під дахом.", 0);
    }

    // ------------------------------------------------------------------ проклятий гай

    private static void cursed(ForestSites.Sink s, int x, int y, int z) {
        pad(s, x, y, z, 6, Blocks.COARSE_DIRT, Blocks.COARSE_DIRT, 0, 6);
        // вівтар: плакучий камінь на низькому кам'яному п'єдесталі, довкола — кістки й чорні свічки
        s.block(x, y + 1, z, Blocks.CRYING_OBSIDIAN);
        for (Direction d : SIDES) {
            s.state(x + d.getStepX(), y + 1, z + d.getStepZ(), Blocks.COBBLED_DEEPSLATE_SLAB.defaultBlockState());
            int cx = x + d.getStepX() * 2 + d.getClockWise().getStepX() * 2, cz = z + d.getStepZ() * 2 + d.getClockWise().getStepZ() * 2;
            s.state(cx, y + 1, cz, Blocks.BLACK_CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, 1 + roll(cx, 1, cz, 3)));
        }
        s.state(x + 3, y + 1, z - 1, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 12));
        s.block(x - 2, y + 1, z + 3, Blocks.BONE_BLOCK);
        // три засохлі криві дерева, нахилені до вівтаря, на гілках висять перерізані знаки
        int[][] trees = {{4, -3}, {-4, -3}, {0, 5}};
        for (int[] t : trees) {
            int wx = x + t[0], wz = z + t[1], g = s.ground(wx, wz);
            Direction in = Direction.getNearest(-t[0], 0, -t[1]);
            for (int h = 1; h <= 8; h++) {
                int lean = h / 4;
                s.state(wx + in.getStepX() * lean, g + h, wz + in.getStepZ() * lean, h % 3 == 0 ? stripped(DARK, Direction.Axis.Y) : log(DARK, Direction.Axis.Y));
            }
            int bx = wx + in.getStepX() * 2, bz = wz + in.getStepZ() * 2;
            Direction side = in.getClockWise();
            for (int k = 1; k <= 2; k++)
                s.state(bx + side.getStepX() * k, g + 6 + k / 2, bz + side.getStepZ() * k, log(DARK, side.getAxis()));
            s.state(bx - side.getStepX(), g + 7, bz - side.getStepZ(), fence(DARK));
            hanging(s, bx + side.getStepX() * 2, g + 6, bz + side.getStepZ() * 2, DARK, roll(wx, 0, wz, 16), 9 + roll(wx, 1, wz, 3));
            charm(s, wx, g + 3, wz, in, 3);
            soft(s, wx - in.getStepX(), g + 1, wz - in.getStepZ(), Blocks.DEAD_BUSH.defaultBlockState());
        }
        dead(s, x + 7, z + 4, OAK, 6);
        dead(s, x - 7, z + 3, BIRCH, 5);
        cover(s, x, z, 8, 10, COVER_DARK, 3);
    }

    // ------------------------------------------------------------------ 12. гніздо велетенського коріння

    private static void nest(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        pad(s, x, y, z, 5, Blocks.ROOTED_DIRT, Blocks.PODZOL, 30, 7);
        // коріння аркою сходиться над порожниною; між корінням — кілька вузьких проходів
        for (int i = 0; i < 9; i++) {
            double a = i * Math.PI * 2 / 9 + .2;
            boolean gap = i % 3 == 1;
            for (int k = 6; k >= 1; k--) {
                double r = 1 + k * .9;
                int wx = x + (int) Math.round(Math.cos(a) * r), wz = z + (int) Math.round(Math.sin(a) * r);
                int high = y + 7 - k;
                int floor = Math.min(y, s.ground(wx, wz));
                int from = gap ? high - 1 : k >= 5 ? floor + 1 : high - 1;
                for (int h = from; h <= high; h++)
                    s.state(wx, h, wz, roll(wx, h, wz, 3) == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : bark(DARK));
            }
        }
        s.state(x, y + 7, z, bark(DARK));
        s.state(x, y + 8, z, bark(DARK));
        ForestScenery.leaves(s, x, y + 9, z, 4, f.master);
        for (int h = 6; h >= 4; h--) s.block(x + 1, y + h, z - 1, Blocks.HANGING_ROOTS);
        // лігво: підстилка з сіна й пір'я, обгризені кістки
        s.block(x - 1, y + 1, z - 1, Blocks.HAY_BLOCK);
        s.state(x, y + 1, z - 1, Blocks.HAY_BLOCK.defaultBlockState());
        s.block(x - 1, y + 1, z, Blocks.BROWN_CARPET);
        s.block(x + 1, y + 1, z + 1, Blocks.BONE_BLOCK);
        s.state(x + 2, y + 1, z - 2, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, 5));
        s.block(x - 2, y + 1, z + 2, Blocks.WHITE_CARPET);
        cover(s, x, z, 9, 18, COVER_DARK, 7);
        ForestScenery.stash(s, x + 2, y + 1, z, new ItemStack(Items.FEATHER, 2), "Між корінням",
                "Хто б тут не ночував, він збирає пір’я й приносить його цілими жмутами.", 0);
    }

    // ------------------------------------------------------------------ 6. повалений чумацький віз

    private static void wagon(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        pad(s, x, y, z, 6, Blocks.PODZOL, Blocks.COARSE_DIRT, 35, 5);
        // заросла дорога: колії з утоптаної землі
        for (int dz = -8; dz <= 8; dz++)
            for (int dx : new int[]{-2, 2}) {
                int wx = x + dx + (dz > 4 ? 1 : 0), wz = z + dz, g = s.ground(wx, wz);
                if (soilAt(s, wx, g, wz) && roll(wx, 1, wz, 4) > 0) s.block(wx, g, wz, Blocks.DIRT_PATH);
            }
        // віз перекинувся набік: дно стоїть стіною, борт лежить на землі
        for (int dz = -2; dz <= 2; dz++) {
            s.state(x, y + 1, z + dz, planks(SPRUCE));
            s.state(x, y + 2, z + dz, planks(SPRUCE));
            s.state(x - 1, y + 1, z + dz, slab(SPRUCE, false));
            if (dz != 0) s.state(x + 1, y + 3, z + dz, fence(SPRUCE));
        }
        s.state(x + 1, y + 2, z - 2, log(SPRUCE, Direction.Axis.X));
        s.state(x + 1, y + 2, z + 2, log(SPRUCE, Direction.Axis.X));
        // колеса: одне ще на осі, друге розбите в траві; дишло
        s.state(x + 1, y + 1, z - 3, trapdoor(DARK, Direction.EAST, true, false));
        s.state(x + 1, y + 2, z - 3, trapdoor(DARK, Direction.EAST, true, true));
        s.state(x - 2, y + 1, z + 3, Blocks.SPRUCE_TRAPDOOR.defaultBlockState());
        for (int k = 3; k <= 6; k++) s.state(x, y + 1, z - k, log(OAK, Direction.Axis.Z));
        // розсипаний вантаж: мішки й сіль, бочка, ярмо
        s.block(x - 2, y + 1, z - 1, Blocks.WHITE_WOOL);
        s.block(x - 3, y + 1, z, Blocks.WHITE_CARPET);
        s.block(x + 2, y + 1, z + 1, Blocks.BARREL);
        s.state(x - 2, y + 1, z + 1, Blocks.WHITE_CONCRETE_POWDER.defaultBlockState());
        s.state(x + 3, y + 1, z - 2, Blocks.HAY_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        // сліди волів, що пішли самі, і людські — назад
        footprints(s, x + 1, z - 7, x + 4, z - 14, ForestItems.forestTracks);
        rim(s, f, x, z, 9, 4, new int[]{OAK, BIRCH, DARK});
        fallen(s, x - 7, z - 4, Direction.SOUTH, 5, OAK);
        cover(s, x, z, 8, 25, COVER_FOREST, 4);
        ForestScenery.stash(s, x + 1, y + 1, z + 3, new ItemStack(Items.WHEAT, 3), "Під поламаним возом",
                "Лісовик дозволив повернутися за волами. Від колеса лишилася половина, за ним уже нема чого вертатися.", 0);
    }

    // ------------------------------------------------------------------ 7. затоплена лісова хижа

    private static void flooded(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        // низина довкола: вода, мул, очерет
        for (int dx = -7; dx <= 7; dx++)
            for (int dz = -7; dz <= 7; dz++) {
                int wx = x + dx, wz = z + dz;
                double d = Math.hypot(dx, dz * 1.2) + (roll(wx, 0, wz, 5) - 2) * .3;
                if (!s.contains(wx, wz) || d > 7.5) continue;
                s.floor(wx, y, wz, Blocks.MUD, 6);
                boolean pond = d > 4.6 && d < 6.8 && roll(wx, 1, wz, 3) > 0;
                s.block(wx, y - 1, wz, Blocks.CLAY);
                s.block(wx, y, wz, pond ? Blocks.WATER : roll(wx, 2, wz, 3) == 0 ? Blocks.MUD : Blocks.MOSS_BLOCK);
                if (pond && roll(wx, 3, wz, 7) == 0) s.block(wx, y + 1, wz, Blocks.LILY_PAD);
                if (!pond && d > 4.4 && roll(wx, 4, wz, 4) == 0) tall(s, wx, y + 1, wz, Blocks.TALL_GRASS);
            }
        hut(s, new Frame(x, y, z, Direction.SOUTH), 2, 2, FLOODED, SPRUCE);
        // похилий паркан і кладка до дверей
        for (int k = 3; k <= 6; k++) s.state(x, y + 1, z + k, slab(SPRUCE, false));
        for (int dx = -4; dx <= 4; dx += 2) if (roll(x + dx, 0, z, 3) > 0) s.block(x + dx, y + 1, z - 5, DecorBlocks.POLE_FENCE);
        s.block(x + 3, y + 1, z + 3, DecorBlocks.BALIA);
        dead(s, x - 6, z + 4, BIRCH, 6);
        tree(s, x + 7, z - 3, OAK, 6, leaf(OAK));
        cover(s, x, z, 9, 18, COVER_DAMP, 7);
        s.block(x - 1, y + 1, z - 1, Blocks.BARREL);
        ForestScenery.stash(s, x - 1, y + 2, z - 1, new ItemStack(Items.CLAY_BALL, 3), "Лист гончаря",
                "Після третього дощу вода зайшла в хату. Забираю круг, решта може лишитися пуголовкам.", 0);
    }

    // ------------------------------------------------------------------ 11. стара піч серед лісу

    private static void fireplace(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        pad(s, x, y, z, 5, Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, 35, 6);
        // від хати лишився тільки підмурок, поріг і велика біла піч із комином
        for (int u = -4; u <= 4; u++)
            for (int v = -3; v <= 3; v++) {
                boolean edge = Math.abs(u) == 4 || Math.abs(v) == 3;
                if (!edge || u == 0 && v == 3) continue;
                int wx = x + u, wz = z + v;
                s.block(wx, y, wz, Blocks.COBBLESTONE);
                int h = roll(wx, 0, wz, 3);
                for (int k = 1; k <= h - 1; k++) s.block(wx, y + k, wz, k == 1 ? Blocks.MOSSY_COBBLESTONE : DecorBlocks.MAZANKA);
                if (h == 0) soft(s, wx, y + 1, wz, Blocks.MOSS_CARPET.defaultBlockState());
            }
        s.block(x, y, z + 3, Blocks.SPRUCE_PLANKS); // поріг
        for (int dx = -3; dx <= -1; dx++)
            for (int dz = -2; dz <= -1; dz++)
                for (int h = 1; h <= 2; h++) s.block(x + dx, y + h, z + dz, DecorBlocks.PICH);
        s.state(x - 2, y + 1, z, facing(DecorBlocks.PICH_CHELO, Direction.SOUTH));
        s.block(x - 3, y + 1, z, DecorBlocks.PICH);
        for (int h = 3; h <= 6; h++) s.block(x - 3, y + h, z - 2, h == 6 ? DecorBlocks.FIELDSTONE_WALL : DecorBlocks.PICH);
        // на печі — горщики, біля неї — коцюба (паркан), рогач (жердина), ступа
        s.state(x - 1, y + 3, z - 1, net.mcreator.mythologyolenchik.decor.Retired.pot());
        s.state(x - 2, y + 3, z - 2, net.mcreator.mythologyolenchik.decor.Retired.makitra());
        s.block(x, y + 1, z - 2, DecorBlocks.STUPA_DEREVIANA);
        s.block(x + 1, y + 1, z - 2, Blocks.SPRUCE_FENCE);
        // крізь колишню світлицю проросла береза
        tree(s, x + 2, z + 1, BIRCH, 7, leaf(BIRCH));
        tree(s, x + 7, z - 5, OAK, 6, leaf(OAK));
        tree(s, x - 6, z + 6, SPRUCE, 10, leaf(SPRUCE));
        cover(s, x, z, 7, 25, COVER_FOREST, 0);
        ForestScenery.stash(s, x + 2, y + 1, z - 1, new ItemStack(Items.BREAD), "Біля старої печі",
                "Лишаю хліб і жар. Якщо знову спитає, хто запалює піч, скажи: той, хто не забув, де був його дім.", 0);
    }

    // ------------------------------------------------------------------ 8. заросла переправа

    private static void crossing(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        // потічок упоперек: русло з глиною, береги з мохом і камінням
        for (int dx = -7; dx <= 7; dx++)
            for (int dz = -6; dz <= 6; dz++) {
                int wx = x + dx, wz = z + dz;
                if (!s.contains(wx, wz)) continue;
                int bend = (int) Math.round(Math.sin(dx * .45) * 1.2);
                int off = Math.abs(dz - bend);
                if (off > 5) continue;
                s.floor(wx, y, wz, Blocks.DIRT, 5);
                if (off <= 1) {
                    s.block(wx, y - 2, wz, Blocks.CLAY);
                    s.block(wx, y - 1, wz, roll(wx, 0, wz, 3) == 0 ? Blocks.GRAVEL : Blocks.WATER);
                    s.block(wx, y, wz, Blocks.WATER);
                } else s.block(wx, y, wz, off == 2 ? (roll(wx, 1, wz, 2) == 0 ? Blocks.MUD : Blocks.GRAVEL) : roll(wx, 2, wz, 3) == 0 ? Blocks.MOSS_BLOCK : Blocks.GRASS_BLOCK);
            }
        // кам'яні опори старого містка й одна вціліла колода; друга впала у воду
        for (int dz : new int[]{-2, 2})
            for (int h = 0; h <= 1; h++) {
                s.block(x - 1, y + h, z + dz, Blocks.MOSSY_STONE_BRICKS);
                s.block(x + 1, y + h, z + dz, h == 1 ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
            }
        for (int dz = -3; dz <= 3; dz++) s.state(x + 1, y + 2, z + dz, log(OAK, Direction.Axis.Z));
        for (int dz = -1; dz <= 1; dz++) s.state(x - 1, y, z + dz, log(OAK, Direction.Axis.Z));
        s.block(x - 1, y + 2, z - 2, Blocks.MOSS_CARPET);
        // поряд — переплетене коріння над водою, і обхідна стежка по каменях
        for (int dz = -2; dz <= 2; dz++) s.state(x + 5, y + 1, z + dz, dz == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : log(DARK, Direction.Axis.Z));
        s.block(x - 4, y + 1, z, Blocks.MOSSY_COBBLESTONE);
        s.block(x - 4, y, z + 1, Blocks.MOSSY_COBBLESTONE);
        tree(s, x + 6, z - 4, DARK, 6, crown(f, DARK));
        tree(s, x - 6, z + 4, OAK, 6, leaf(OAK));
        tree(s, x - 5, z - 5, BIRCH, 6, leaf(BIRCH));
        cover(s, x, z, 7, 22, COVER_DAMP, 3);
        // за містком — мала схованка під каменем
        ForestScenery.stash(s, x + 1, y + 1, z + 5, new ItemStack(Items.STRING, 3), "Біля містка",
                "Колоду можна перекласти назад на опори, якщо вдвох. Сам я перейшов по корінню, а мотузку лишив тут.", 0);
    }

    // ------------------------------------------------------------------ 20. підкорене корінням кам'яне сховище

    private static void cellar(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -4; dz <= 3; dz++) {
                int wx = x + dx, wz = z + dz;
                s.block(wx, y - 4, wz, Blocks.MOSSY_STONE_BRICKS);
                for (int h = -3; h <= 0; h++) {
                    boolean wall = Math.abs(dx) == 3 || dz == -4 || dz == 3;
                    boolean door = dz == 3 && Math.abs(dx) <= 1;
                    boolean vault = h == 0;
                    Block stone = roll(wx, h, wz, 4) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS;
                    if (vault) s.block(wx, y, wz, Math.abs(dx) <= 1 && dz >= -1 && dz <= 0 ? Blocks.ROOTED_DIRT : Blocks.GRASS_BLOCK);
                    else if (wall && !door) s.block(wx, y + h, wz, stone);
                    else s.block(wx, y + h, wz, Blocks.AIR);
                }
                if (dz == -2 && (dx == -2 || dx == 2)) s.block(wx, y - 1, wz, Blocks.HANGING_ROOTS);
            }
        // корінь дуба проломив склепіння і спускається до долівки
        for (int h = -3; h <= -1; h++) s.state(x, y + h, z - 1, h == -3 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : log(DARK, Direction.Axis.Y));
        s.state(x + 1, y - 3, z - 1, log(DARK, Direction.Axis.X));
        tree(s, x, z - 1, DARK, 7, crown(f, DARK));
        // вхід: кам'яні сходи вниз і зламані двері-ляда
        for (int step = 0; step < 4; step++) {
            int dz = 6 - step;
            for (int dx = -1; dx <= 1; dx++) {
                s.state(x + dx, y - step, z + dz, dx == 0 ? Blocks.STONE_BRICK_STAIRS.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH) : Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                if (dx == 0) {
                    s.block(x, y + 1 - step, z + dz, Blocks.AIR);
                    s.block(x, y + 2 - step, z + dz, Blocks.AIR);
                }
            }
        }
        s.state(x + 1, y + 1, z + 7, trapdoor(SPRUCE, Direction.NORTH, true, false));
        // нутро: полиці з глеками, скриня з записами, діжки
        for (int dz = -3; dz <= -1; dz++) {
            s.state(x - 2, y - 3, z + dz, slab(SPRUCE, true));
            s.state(x - 2, y - 2, z + dz, dz == -2 ? net.mcreator.mythologyolenchik.decor.Retired.makitra() : net.mcreator.mythologyolenchik.decor.Retired.jug());
        }
        s.block(x + 2, y - 3, z + 2, Blocks.BARREL);
        s.block(x + 2, y - 3, z + 1, Blocks.BARREL);
        s.state(x + 2, y - 3, z - 3, facing(DecorBlocks.SKRYNIA, Direction.WEST));
        s.state(x + 2, y - 2, z - 3, Blocks.LANTERN.defaultBlockState());
        s.block(x - 1, y - 1, z - 3, Blocks.COBWEB);
        cover(s, x, z, 7, 18, COVER_FOREST, 4);
        ForestScenery.stash(s, x - 2, y - 3, z + 1, ForestItems.wildHoney.getDefaultInstance(), "Забута комора",
                "Тримаймо мед для тих, хто не встиг зачинити двері перед пожежею. Пуща пам’ятає, як ми тут разом ночували.", 0);
    }

    // ------------------------------------------------------------------ 21. галявина вигнання

    private static void exile(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        pad(s, x, y, z, 6, Blocks.PODZOL, Blocks.COARSE_DIRT, 40, 7);
        // усі дерева нахилені назовні, ніби їх відштовхнуло від середини
        for (int i = 0; i < 7; i++) {
            double a = i * Math.PI * 2 / 7 + .3;
            int bx = x + (int) Math.round(Math.cos(a) * 5), bz = z + (int) Math.round(Math.sin(a) * 5);
            int g = s.ground(bx, bz);
            double ox = Math.cos(a), oz = Math.sin(a);
            int wood = i % 3 == 0 ? SPRUCE : DARK;
            int top = 0, tx = bx, tz = bz;
            for (int h = 1; h <= 9; h++) {
                double lean = Math.max(0, (h - 2) * .45);
                tx = bx + (int) Math.round(ox * lean);
                tz = bz + (int) Math.round(oz * lean);
                s.state(tx, g + h, tz, log(wood, Direction.Axis.Y));
                top = g + h;
            }
            // коріння з боку середини вивернуте з землі
            int rx = bx - (int) Math.round(ox), rz = bz - (int) Math.round(oz);
            s.state(rx, s.ground(rx, rz) + 1, rz, Blocks.MANGROVE_ROOTS.defaultBlockState());
            blob(s, tx, top + 1, tz, 2, crown(f, wood == SPRUCE ? SPRUCE : DARK));
        }
        // межовий камінь і покинуті речі вигнаних
        s.block(x, y + 1, z, Blocks.MOSSY_COBBLESTONE);
        s.block(x, y + 2, z, Blocks.CHISELED_STONE_BRICKS);
        s.state(x, y + 3, z, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
        s.block(x - 2, y + 1, z + 1, ForestItems.woodlandBasket);
        s.state(x + 2, y + 1, z - 1, Blocks.SPRUCE_TRAPDOOR.defaultBlockState());
        s.block(x + 1, y + 1, z + 2, Blocks.BROWN_CARPET);
        s.state(x - 1, y + 1, z - 2, facing(DecorBlocks.KOROMYSLO, Direction.EAST));
        // сліди, що ведуть тільки назовні
        footprints(s, x, z + 1, x + 1, z + 9, ForestItems.forestTracks);
        footprints(s, x - 1, z, x - 8, z - 3, ForestItems.forestTracks);
        cover(s, x, z, 6, 12, COVER_CAMP, 2);
    }

    // ------------------------------------------------------------------ 17. комплекс велетенських дупел

    private static void connectedHollows(ForestSites.Sink s, int x, int y, int z) {
        pad(s, x, y, z, 11, Blocks.ROOTED_DIRT, Blocks.MOSS_BLOCK, 40, 5);
        for (int offset : new int[]{-7, 7}) {
            int cx = x + offset;
            for (int dx = -4; dx <= 4; dx++)
                for (int dz = -4; dz <= 4; dz++) {
                    int wx = cx + dx, wz = z + dz;
                    double d = Math.hypot(dx, dz);
                    int height = 14 + (offset > 0 ? 3 : 0);
                    if (d > 3.7) {
                        // розлогі корені біля підніжжя
                        if (d < 4.6 && roll(wx, 0, wz, 2) == 0) {
                            int g = s.ground(wx, wz);
                            s.state(wx, g + 1, wz, bark(DARK));
                            if (roll(wx, 1, wz, 2) == 0) soft(s, wx, g + 2, wz, Blocks.MOSS_CARPET.defaultBlockState());
                        }
                        continue;
                    }
                    for (int h = 1; h <= height; h++) {
                        boolean chamber = d < 2.5 && h < height - 2;
                        boolean passage = Math.abs(dz) <= 0 && h <= 3 && (offset < 0 ? dx > 0 : dx < 0);
                        boolean door = dz >= 2 && Math.abs(dx) <= 0 && h <= 3;
                        boolean balcony = dz == 0 && (h == 9 || h == 10) && (offset < 0 ? dx > 0 : dx < 0);
                        boolean window = dz < -2 && Math.abs(dx) <= 0 && (h == 12 || h == 6);
                        s.state(wx, y + h, wz, chamber || passage || door || balcony || window ? Blocks.AIR.defaultBlockState()
                                : h % 7 == 3 && roll(wx, h, wz, 3) == 0 ? stripped(DARK, Direction.Axis.Y).getBlock().defaultBlockState() : bark(DARK));
                    }
                }
            ForestScenery.leaves(s, cx, y + 16 + (offset > 0 ? 3 : 0), z, 5, true);
            blob(s, cx + 3, y + 14, z - 3, 3, ForestItems.crownLeaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
            // природні полиці-гнізда всередині і драбина з лози
            for (int h = 1; h <= 8; h++)
                s.state(cx - 1, y + h, z - 1, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
            s.block(cx - 2, y + 1, z - 1, Blocks.DARK_OAK_WOOD);
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (dx != -1 || dz != -1) s.state(cx + dx, y + 8, z + dz, slab(DARK, true));
            s.block(cx + 1, y + 9, z + 1, Blocks.HAY_BLOCK);
            s.block(cx, y + 9, z + 1, Blocks.WHITE_CARPET);
            s.state(cx + 1, y + 1, z - 1, Blocks.HAY_BLOCK.defaultBlockState());
            s.block(cx - 1, y + 1, z + 1, Blocks.BROWN_MUSHROOM);
        }
        // перехід по гілці між кронами, з поручнем із лози
        for (int dx = -5; dx <= 5; dx++) {
            int sag = Math.abs(dx) <= 1 ? 1 : 0;
            s.state(x + dx, y + 8 - sag, z, log(DARK, Direction.Axis.X));
            if (dx % 2 == 0) s.state(x + dx, y + 9 - sag, z + 1, fence(DARK));
            soft(s, x + dx, y + 7 - sag, z, roll(x + dx, 0, z, 3) == 0 ? Blocks.HANGING_ROOTS.defaultBlockState() : Blocks.AIR.defaultBlockState());
        }
        // прихована кімнатка під корінням між деревами
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                s.block(x + dx, y, z + dz, Blocks.ROOTED_DIRT);
                s.block(x + dx, y - 1, z + dz, Blocks.AIR);
                s.block(x + dx, y - 2, z + dz, Blocks.ROOTED_DIRT);
            }
        s.block(x, y, z, Blocks.MANGROVE_ROOTS);
        s.state(x + 1, y - 1, z, net.mcreator.mythologyolenchik.decor.Retired.jug());
        cover(s, x, z, 13, 15, COVER_DARK, 0);
        ForestScenery.stash(s, x + 8, y + 9, z, ForestItems.resin.getDefaultInstance(), "Два дупла",
                "Якщо знизу вода, переходь по гілці. На ній видно світло навіть із сусідньої крони.", 0);
    }

    // ------------------------------------------------------------------ 23. підступи до Прадерева

    /** Монументальний перехід перед Серцем: дві похилені брами-велетні, стіна коріння, камені з мохом, освітлена просіка. */
    static void approach(ForestSites.Sink s, int x, int z) {
        for (int side : new int[]{-1, 1}) {
            int wx = x + side * 12, wz = z + 13;
            int y = s.ground(wx, wz);
            if (y != s.solidGround(wx, wz)) continue;
            for (int h = 1; h <= 13; h++) {
                int lean = h / 4;
                for (int t = 0; t <= (h <= 6 ? 1 : 0); t++)
                    s.state(wx - side * lean + side * t, y + h, wz, bark(DARK));
            }
            for (int k = 1; k <= 4; k++) s.state(wx - side * (3 + k), y + 12 + k / 2, wz, log(DARK, Direction.Axis.X));
            s.block(wx - 2 * side, y + 13, wz, Blocks.MOSSY_COBBLESTONE);
            ForestScenery.leaves(s, wx - side * 4, y + 14, wz, 5, true);
            ForestScenery.leaves(s, wx - side * 7, y + 15, wz, 4, true);
            // стіна коріння, що відходить від брами вбік
            for (int k = 2; k <= 6; k++) {
                int rx = wx + side * k, g = s.ground(rx, wz);
                for (int h = 1; h <= Math.max(1, 4 - k / 2); h++) s.state(rx, g + h, wz, h == 1 || roll(rx, h, wz, 3) > 0 ? bark(DARK) : Blocks.MANGROVE_ROOTS.defaultBlockState());
            }
            boulder(s, wx + 2 * side, wz + 3, 1);
            charm(s, wx, y + 3, wz, Direction.SOUTH, 0);
            for (int k = 0; k < 3; k++) {
                int lx = wx - side * 3, lz = wz + 3 + k * 4, g = s.ground(lx, lz);
                if (!dry(s, lx, lz)) continue;
                s.block(lx, g + 1, lz, Blocks.MOSSY_COBBLESTONE);
                s.state(lx, g + 2, lz, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
                s.state(lx, g + 3, lz, Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
    }
}
