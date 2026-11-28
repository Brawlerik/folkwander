package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayDeque;
import java.util.Random;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;

import static net.mcreator.mythologyolenchik.forest.ForestBuild.*;
import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

/**
 * Великі пам'ятні місця (план III і XIII). Переписано (Claude) — збережено все, на що спирається інший код:
 * вода в центрі озера, колода в корені дуплистого велетня й корінь-затичка (x, y+1, z+3), дерево угоди (x+6, z+4),
 * записки-докази в поглинутому хуторі, святині й на помості Вартового.
 */
final class ForestLandmarks {
    private ForestLandmarks() {}

    private static BlockState crown(HiddenForests.Forest f, int wood) {
        return f.master && wood == DARK ? ForestItems.crownLeaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true) : leaf(wood);
    }

    private static BlockState gloam(boolean master) {
        return (master ? ForestItems.crownLeaves : ForestItems.gloamLeaves).defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
    }

    // ------------------------------------------------------------------ галявина поєдинку

    static void arena(ForestSites.Sink s, int x, int y, int z) {
        for (int dx = -13; dx <= 13; dx++)
            for (int dz = -13; dz <= 13; dz++) {
                double radius = Math.hypot(dx, dz);
                if (radius > 13.2 || !s.contains(x + dx, z + dz)) continue;
                s.floor(x + dx, y, z + dz, Blocks.ROOTED_DIRT, 7);
                s.block(x + dx, y, z + dz, radius < 2.5 || radius > 11.8 ? Blocks.MOSSY_COBBLESTONE
                        : (dx * 3 + dz) % 5 == 0 ? Blocks.MOSS_BLOCK : roll(x + dx, 0, z + dz, 4) == 0 ? Blocks.PODZOL : Blocks.ROOTED_DIRT);
                // по колу — низька стіна коріння з проходами на чотири сторони світу
                boolean gap = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
                if (radius > 12.2 && !gap) {
                    int h = 1 + roll(x + dx, 1, z + dz, 3);
                    for (int k = 1; k <= h; k++)
                        s.state(x + dx, y + k, z + dz, k == h && roll(x + dx, k, z + dz, 3) == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : bark(DARK));
                }
            }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int wx = x + d.getStepX() * 10, wz = z + d.getStepZ() * 10;
            s.block(wx, y, wz, Blocks.CHISELED_STONE_BRICKS);
            if (d == Direction.SOUTH) continue;
            s.block(wx, y + 1, wz, Blocks.MOSSY_COBBLESTONE);
            s.state(wx, y + 2, wz, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
            s.state(wx, y + 3, wz, Blocks.SOUL_LANTERN.defaultBlockState());
        }
        // чотири стародавні дерева-вартові на межі галявини
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            tree(s, x + (int) Math.round(Math.cos(a) * 15), z + (int) Math.round(Math.sin(a) * 15), DARK, 9,
                    ForestItems.crownLeaves.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
        }
    }

    static void build(ForestSites.Sink s, HiddenForests.Forest f, int x, int z, int type) {
        int y = s.ground(x, z);
        switch (type) {
            case P_RAVINE -> ravine(s, f, x, z);
            case P_LABYRINTH -> maze(s, f, x, y, z);
            case P_BOWED -> bowed(s, f, x, z);
            case P_REFLECTION -> lake(s, f, x, y, z);
            case P_HOLLOW_TOWER -> hollow(s, f, x, y, z);
            case P_OLD_HAMLET -> oldHamlet(s, f, x, z);
            case P_COVENANT -> covenant(s, f, x, y, z);
            case P_WATCHPOST -> platform(s, f, x, y, z);
            case P_OLD_CAMP -> camp(s, f, x, y, z);
            case P_ROOT_HIDE -> hideout(s, f, x, y, z);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ 16. кореневий міст над яром

    private static void ravine(ForestSites.Sink s, HiddenForests.Forest f, int x, int z) {
        var axis = ravineAlong((wx, wz, water) -> water ? s.ground(wx, wz) : s.solidGround(wx, wz), x, z);
        if (axis == null) return;
        Direction along = axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
        Direction side = along.getClockWise();
        int start = s.ground(x - along.getStepX() * 7, z - along.getStepZ() * 7);
        int end = s.ground(x + along.getStepX() * 7, z + along.getStepZ() * 7);
        for (int n = -8; n <= 8; n++) {
            double t = (n + 8) / 16.0;
            int y = (int) Math.round(start + (end - start) * t - Math.sin(t * Math.PI) * 1.2); // міст трохи провисає
            for (int width = -2; width <= 2; width++) {
                int wx = x + along.getStepX() * n + side.getStepX() * width;
                int wz = z + along.getStepZ() * n + side.getStepZ() * width;
                if (!s.contains(wx, wz) || s.solidGround(wx, wz) > y + 1) continue;
                boolean deck = Math.abs(width) <= 1;
                if (deck) s.state(wx, y, wz, roll(wx, y, wz, 4) == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : log(DARK, axis));
                else if ((n + width) % 2 == 0) {
                    // поручні — корені, що звиваються над краєм
                    s.state(wx, y + 1, wz, log(DARK, axis));
                    if (n % 4 == 0) s.state(wx, y + 2, wz, Blocks.MANGROVE_ROOTS.defaultBlockState());
                }
                if (deck && Math.abs(n) < 6 && roll(wx, 1, wz, 3) == 0) soft(s, wx, y + 1, wz, Blocks.MOSS_CARPET.defaultBlockState());
                if (Math.abs(n) < 6 && roll(wx, 2, wz, 3) == 0)
                    for (int h = 1; h <= 1 + roll(wx, 3, wz, 3); h++) soft(s, wx, y - h, wz, Blocks.HANGING_ROOTS.defaultBlockState());
                // на берегах корені вростають у схили
                if (Math.abs(n) >= 5)
                    for (int h = Math.max(s.solidGround(wx, wz) + 1, y - 5); h < y; h++) s.state(wx, h, wz, bark(DARK));
            }
        }
        // на дні яру — старий людський місток, що впав: дошки, опори, обірвана мотузка
        int bottom = s.solidGround(x, z);
        if (s.ground(x, z) == bottom) {
            for (int n = -3; n <= 3; n++) {
                if (n == 0) continue;
                int wx = x + along.getStepX() * n, wz = z + along.getStepZ() * n;
                int g = s.ground(wx, wz);
                if (g > bottom + 2) continue;
                s.state(wx, g + 1, wz, slab(SPRUCE, false));
                if (Math.abs(n) == 3) {
                    s.state(wx + side.getStepX(), g + 1, wz + side.getStepZ(), fence(SPRUCE));
                    s.state(wx + side.getStepX(), g + 2, wz + side.getStepZ(), fence(SPRUCE));
                }
            }
            s.state(x + side.getStepX(), bottom + 1, z + side.getStepZ(), log(SPRUCE, side.getAxis()));
            s.block(x - side.getStepX(), bottom + 1, z - side.getStepZ(), Blocks.MOSSY_COBBLESTONE);
            cover(s, x, z, 4, 30, COVER_DAMP, 0);
        }
        // схованка під корінням на дальньому березі
        int cx = x + along.getStepX() * 7 + side.getStepX() * 3, cz = z + along.getStepZ() * 7 + side.getStepZ() * 3;
        if (dry(s, cx, cz)) {
            int g = s.ground(cx, cz);
            s.state(cx, g + 2, cz, bark(DARK));
            s.state(cx + side.getStepX(), g + 1, cz + side.getStepZ(), bark(DARK));
            ForestScenery.stash(s, cx, g + 1, cz, new ItemStack(Items.STRING, 2), "Під корінням мосту",
                    "Людський міст обірвався під возом, а корені вже тоді тримали яр. Не ходи низом після дощу.", 0);
        }
        tree(s, x - along.getStepX() * 10 + side.getStepX() * 4, z - along.getStepZ() * 10 + side.getStepZ() * 4, DARK, 7, crown(f, DARK));
        tree(s, x + along.getStepX() * 10 - side.getStepX() * 4, z + along.getStepZ() * 10 - side.getStepZ() * 4, OAK, 6, leaf(OAK));
    }

    // ------------------------------------------------------------------ лабіринт коріння

    private static final int MAZE = 10; // клітинок на бік; сітка 21×21 блоків

    /**
     * Живий лабіринт із коріння й кори. Справжній шлях до середини позначено хрестиками з гілок («не звертай»),
     * глухі кути — кружалом («тут водить колом»). Посередині камінь і записка; вихід — під кореневою аркою на півночі.
     */
    private static void maze(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        int size = MAZE * 2 + 1;
        boolean[][] open = new boolean[size][size];
        Random random = new Random(f.key * 31 + x * 341873128712L + z * 132897987541L);
        boolean[][] seen = new boolean[MAZE][MAZE];
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        stack.push(new int[]{MAZE / 2, MAZE - 1});
        seen[MAZE / 2][MAZE - 1] = true;
        open[MAZE / 2 * 2 + 1][(MAZE - 1) * 2 + 1] = true;
        while (!stack.isEmpty()) {
            int[] c = stack.peek();
            int[] order = {0, 1, 2, 3};
            for (int i = 3; i > 0; i--) {
                int j = random.nextInt(i + 1), t = order[i];
                order[i] = order[j];
                order[j] = t;
            }
            boolean moved = false;
            for (int k : order) {
                int nx = c[0] + steps[k][0], nz = c[1] + steps[k][1];
                if (nx < 0 || nz < 0 || nx >= MAZE || nz >= MAZE || seen[nx][nz]) continue;
                seen[nx][nz] = true;
                open[c[0] * 2 + 1 + steps[k][0]][c[1] * 2 + 1 + steps[k][1]] = true;
                open[nx * 2 + 1][nz * 2 + 1] = true;
                stack.push(new int[]{nx, nz});
                moved = true;
                break;
            }
            if (!moved) stack.pop();
        }
        int mid = MAZE; // середина сітки
        for (int gx = mid - 2; gx <= mid + 2; gx++)
            for (int gz = mid - 2; gz <= mid + 2; gz++) open[gx][gz] = true;
        open[mid][size - 1] = true; // вхід з півдня
        open[mid][0] = true;        // вихід під коренем на півночі
        // справжній шлях: пошук у ширину від входу до середини
        int[][] from = new int[size * size][];
        boolean[][] onPath = new boolean[size][size];
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{mid, size - 1});
        from[mid + (size - 1) * size] = new int[]{-1, -1};
        while (!queue.isEmpty()) {
            int[] c = queue.poll();
            if (c[0] == mid && c[1] == mid) {
                for (int[] p = c; p[0] >= 0; p = from[p[0] + p[1] * size]) onPath[p[0]][p[1]] = true;
                break;
            }
            for (int[] st : steps) {
                int nx = c[0] + st[0], nz = c[1] + st[1];
                if (nx < 0 || nz < 0 || nx >= size || nz >= size || !open[nx][nz] || from[nx + nz * size] != null) continue;
                from[nx + nz * size] = c;
                queue.add(new int[]{nx, nz});
            }
        }
        BlockState top = gloam(f.master);
        int pathStep = 0;
        for (int gz = size - 1; gz >= 0; gz--)
            for (int gx = 0; gx < size; gx++) {
                int wx = x - mid + gx, wz = z - mid + gz;
                if (!s.contains(wx, wz)) continue;
                if (!dry(s, wx, wz)) continue;
                s.floor(wx, y, wz, Blocks.ROOTED_DIRT, 6);
                int pick = roll(wx, 0, wz, 6);
                s.block(wx, y, wz, pick == 0 ? Blocks.MOSS_BLOCK : pick == 1 ? Blocks.PODZOL : Blocks.ROOTED_DIRT);
                if (open[gx][gz]) {
                    if (pick == 2 && !onPath[gx][gz]) soft(s, wx, y + 1, wz, Blocks.MOSS_CARPET.defaultBlockState());
                    // склепіння: де коридор між двома стінами, зверху іноді перекинуто корінь
                    boolean betweenX = gx > 0 && gx < size - 1 && !open[gx - 1][gz] && !open[gx + 1][gz];
                    boolean betweenZ = gz > 0 && gz < size - 1 && !open[gx][gz - 1] && !open[gx][gz + 1];
                    if ((betweenX || betweenZ) && roll(wx, 5, wz, 6) == 0) {
                        s.state(wx, y + 4, wz, log(DARK, betweenX ? Direction.Axis.X : Direction.Axis.Z));
                        s.state(wx, y + 3, wz, Blocks.HANGING_ROOTS.defaultBlockState());
                    }
                    continue;
                }
                int h = 3 + roll(wx, 1, wz, 2);
                for (int k = 1; k <= h; k++)
                    s.state(wx, y + k, wz, k == 1 && roll(wx, k, wz, 3) == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState()
                            : roll(wx, k, wz, 7) == 0 ? stripped(DARK, Direction.Axis.Y) : bark(DARK));
                if (roll(wx, 2, wz, 3) > 0) s.state(wx, y + h + 1, wz, top);
            }
        // знаки на стінах: уздовж справжнього шляху — хрестики, у глухих кутах — кружала
        for (int gz = 1; gz < size - 1; gz++)
            for (int gx = 1; gx < size - 1; gx++) {
                if (!open[gx][gz] || Math.abs(gx - mid) <= 2 && Math.abs(gz - mid) <= 2) continue;
                int walls = 0;
                Direction wall = null;
                for (Direction d : SIDES)
                    if (!open[gx + d.getStepX()][gz + d.getStepZ()]) {
                        walls++;
                        if (wall == null || roll(gx, d.get2DDataValue(), gz, 2) == 0) wall = d;
                    }
                if (wall == null) continue;
                boolean deadEnd = walls == 3 && !onPath[gx][gz];
                boolean mark = onPath[gx][gz] && walls >= 1 && (gx * 7 + gz * 3) % 5 == 0;
                if (!deadEnd && !mark) continue;
                int wx = x - mid + gx, wz = z - mid + gz;
                charm(s, wx + wall.getStepX(), y + 2, wz + wall.getStepZ(), wall.getOpposite(), deadEnd ? 3 : 1);
            }
        // вихідна арка під коренем: прохід у два блоки, зверху товстий корінь і холодна пара (павутина в кутах)
        int ex = x, ez = z - mid;
        s.state(ex, y + 3, ez, log(DARK, Direction.Axis.X));
        s.state(ex, y + 4, ez, bark(DARK));
        soft(s, ex, y + 2, ez - 1, Blocks.HANGING_ROOTS.defaultBlockState());
        // середина: старий камінь із кружалом, записка
        s.block(x, y + 1, z - 1, Blocks.MOSSY_COBBLESTONE);
        s.block(x, y + 2, z - 1, Blocks.CHISELED_STONE_BRICKS);
        charm(s, x, y + 2, z - 1, Direction.SOUTH, 3);
        s.state(x - 2, y + 1, z + 2, log(DARK, Direction.Axis.X));
        soft(s, x + 2, y + 1, z + 1, Blocks.FERN.defaultBlockState());
        ForestScenery.stash(s, x, y + 1, z, ForestItems.resin.getDefaultInstance(), "Зарубка на корені",
                "За третім колом я залишив смолу. Вихід там, де під коренем тягне холодом.", 0);
    }

    // ------------------------------------------------------------------ гай уклінних дерев

    private static void bowed(ForestSites.Sink s, HiddenForests.Forest f, int x, int z) {
        Direction heart = Direction.getNearest(f.cx - x, 0, f.cz - z);
        for (Direction other : Direction.Plane.HORIZONTAL) {
            int sx = x + other.getStepX() * 8, sz = z + other.getStepZ() * 8;
            if (s.solidGround(sx, sz) != s.ground(sx, sz)) continue;
            Direction inward = heart;
            Direction side = other.getClockWise();
            int y = s.ground(sx, sz);
            for (int h = 1; h <= 22; h++) {
                int shift = Math.max(0, (h - 3) / 3);
                int wx = sx + inward.getStepX() * shift, wz = sz + inward.getStepZ() * shift;
                s.state(wx, y + h, wz, h % 5 == 2 && roll(wx, h, wz, 2) == 0 ? stripped(DARK, Direction.Axis.Y) : bark(DARK));
                if (h <= 7) s.state(wx + side.getStepX(), y + h, wz + side.getStepZ(), bark(DARK));
                if (h <= 4) s.state(wx - side.getStepX(), y + h, wz - side.getStepZ(), bark(DARK));
                if (h > 4 && (h - 3) % 3 == 0) s.state(wx, y + h - 1, wz, bark(DARK));
            }
            for (int branch = -3; branch <= 3; branch++) {
                int wx = sx + inward.getStepX() * 6 + side.getStepX() * branch;
                int wz = sz + inward.getStepZ() * 6 + side.getStepZ() * branch;
                s.state(wx, y + 21 + Math.abs(branch) / 2, wz, log(DARK, side.getAxis()));
                if (Math.abs(branch) >= 2) ForestScenery.leaves(s, wx, y + 24, wz, 4, true);
            }
            // корені розходяться віялом, між ними — дрібні дари: камінці, гриби, свічка
            for (int dir : new int[]{-1, 1})
                for (int k = 1; k <= 5; k++) {
                    int rx = sx + side.getStepX() * k * dir - inward.getStepX() * (k / 3), rz = sz + side.getStepZ() * k * dir - inward.getStepZ() * (k / 3);
                    if (!dry(s, rx, rz)) continue;
                    int g = s.ground(rx, rz);
                    s.state(rx, k <= 2 ? g + 1 : g, rz, log(DARK, side.getAxis()));
                    if (k == 3) soft(s, rx, g + 1, rz, k % 2 == 0 ? Blocks.BROWN_MUSHROOM.defaultBlockState() : pebble());
                }
            int ox = sx - inward.getStepX() * 2, oz = sz - inward.getStepZ() * 2;
            if (dry(s, ox, oz)) soft(s, ox, s.ground(ox, oz) + 1, oz, candle(1 + roll(ox, 0, oz, 3), false));
        }
        int wx = x + heart.getStepX() * 4, wz = z + heart.getStepZ() * 4;
        int y = s.ground(wx, wz);
        s.block(wx, y + 1, wz, Blocks.MOSSY_COBBLESTONE);
        s.block(wx, y + 2, wz, Blocks.CHISELED_STONE_BRICKS);
        charm(s, wx, y + 2, wz, heart.getOpposite(), 0);
        cover(s, x, z, 12, 14, COVER_DARK, 3);
    }

    // ------------------------------------------------------------------ 4. озеро відображень

    private static void lake(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        for (int dx = -10; dx <= 10; dx++)
            for (int dz = -9; dz <= 9; dz++) {
                double distance = dx * dx / 100.0 + dz * dz / 81.0 + (roll(x + dx, 0, z + dz, 5) - 2) * .015;
                int wx = x + dx, wz = z + dz;
                if (!s.contains(wx, wz) || distance > 1) continue;
                s.floor(wx, y - 2, wz, Blocks.CLAY, 6);
                s.block(wx, y - 3, wz, Blocks.CLAY);
                s.block(wx, y - 2, wz, distance < .55 ? Blocks.WATER : Blocks.CLAY);
                s.block(wx, y - 1, wz, distance < .83 ? Blocks.WATER : Blocks.MUD);
                s.block(wx, y, wz, distance < .72 ? Blocks.WATER : roll(wx, 1, wz, 3) == 0 ? Blocks.MUD : Blocks.MOSS_BLOCK);
                if (distance < .72 && distance > .48 && (dx * 3 + dz) % 8 == 0) s.block(wx, y + 1, wz, Blocks.LILY_PAD);
                // очерет і папороть по березі
                if (distance >= .72 && distance < .86 && roll(wx, 2, wz, 3) == 0) {
                    s.block(wx, y + 1, wz, Blocks.SUGAR_CANE);
                    if (roll(wx, 3, wz, 2) == 0) s.block(wx, y + 2, wz, Blocks.SUGAR_CANE);
                } else if (distance >= .86 && roll(wx, 4, wz, 4) == 0) soft(s, wx, y + 1, wz, Blocks.FERN.defaultBlockState());
            }
        // на дні — обриси старої кладки: того, що озеро «пам'ятає»
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -3; dz <= 3; dz++) {
                boolean wall = Math.abs(dx) == 4 || Math.abs(dz) == 3;
                if (!wall || roll(x + dx, 5, z + dz, 3) == 0) continue;
                s.block(x + dx, y - 2, z + dz, roll(x + dx, 6, z + dz, 3) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
            }
        for (int dx = -2; dx <= 2; dx++) if (dx % 2 == 0) s.block(x + dx, y - 3, z - 1, Blocks.SEA_LANTERN);
        // напівзгнилий місток на південному березі
        for (int dz = 5; dz <= 9; dz++) {
            if (dz == 7) continue;
            s.state(x + 5, y + 1, z + dz, slab(SPRUCE, false));
            if (dz % 2 == 1) s.state(x + 6, y, z + dz, log(SPRUCE, Direction.Axis.Y));
        }
        s.block(x, y + 1, z - 8, Blocks.MOSSY_COBBLESTONE);
        s.sign(x, y + 1, z - 7, Direction.SOUTH, "reflection");
        // над водою схилилися верба-дуб і стара береза
        tree(s, x - 9, z + 5, OAK, 6, leaf(OAK));
        dead(s, x + 10, z - 3, BIRCH, 7);
        boulder(s, x - 7, z - 7, 1);
        ForestScenery.stash(s, x + 3, y + 1, z - 7, ForestItems.healingMoss.getDefaultInstance(), "Потойбічний берег",
                "Світла кладка під водою вказує на берег, де ми колись тримали ліки. Навіть коли згаснуть ліхтарі, озеро пам'ятатиме.", 0);
    }

    // ------------------------------------------------------------------ 5. дуплистий велетень

    private static void hollow(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        Block bark = f.master ? Blocks.DARK_OAK_WOOD : Blocks.SPRUCE_WOOD;
        int wood = f.master ? DARK : SPRUCE;
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                if (!s.contains(x + dx, z + dz) || dx * dx + dz * dz > 24) continue;
                int wx = x + dx, wz = z + dz;
                s.floor(wx, y, wz, Blocks.ROOTED_DIRT, 8);
                s.block(wx, y, wz, bark);
                for (int h = 1; h <= 18; h++) {
                    boolean chamber = Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && h < 16;
                    boolean entry = dx == 0 && dz > 0 && h <= 2;
                    boolean window = dx == 0 && dz < -2 && h >= 12 && h <= 13;
                    boolean knot = dz == 0 && Math.abs(dx) > 2 && h == 7;
                    s.block(wx, y + h, wz, chamber || entry || window || knot ? Blocks.AIR
                            : (dx - dz + h) % 9 == 0 ? Blocks.STRIPPED_DARK_OAK_WOOD : bark);
                }
            }
        // корінь-затичка у вході (його прибирають, коли звільняють того, хто всередині)
        s.block(x, y + 1, z + 3, Blocks.MANGROVE_ROOTS);
        // розлогі корені
        for (Direction d : SIDES)
            for (int side = -1; side <= 1; side += 2)
                for (int k = 5; k <= 8; k++) {
                    int rx = x + d.getStepX() * k + d.getClockWise().getStepX() * side * (k / 3);
                    int rz = z + d.getStepZ() * k + d.getClockWise().getStepZ() * side * (k / 3);
                    if (!dry(s, rx, rz)) continue;
                    int g = s.ground(rx, rz);
                    s.state(rx, k <= 6 ? g + 1 : g, rz, log(wood, d.getAxis()));
                    if (k == 5) s.state(rx, g + 2, rz, log(wood, d.getAxis()));
                }
        int[][] ring = {{-2, 2}, {-2, 1}, {-2, 0}, {-2, -1}, {-2, -2}, {-1, -2}, {0, -2}, {1, -2},
                {2, -2}, {2, -1}, {2, 0}, {2, 1}, {2, 2}, {1, 2}, {0, 2}, {-1, 2}};
        for (int step = 0; step < 24; step++) {
            int[] p = ring[step % ring.length];
            var slab = (f.master ? Blocks.DARK_OAK_SLAB : Blocks.SPRUCE_SLAB).defaultBlockState()
                    .setValue(BlockStateProperties.SLAB_TYPE, step % 2 == 0 ? SlabType.BOTTOM : SlabType.TOP);
            s.state(x + p[0], y + 1 + step / 2, z + p[1], slab);
        }
        // середній ярус: гніздо лісового кота; горішній — поміст із ліхтарем і віконцем
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) s.block(x + dx, y + 6, z + dz, dx == 0 && dz == 0 ? Blocks.AIR : Blocks.HAY_BLOCK);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -2; dz <= 0; dz++) s.block(x + dx, y + 12, z + dz, Blocks.DARK_OAK_PLANKS);
        s.block(x + 1, y + 13, z - 2, Blocks.LANTERN);
        s.block(x - 1, y + 13, z, Blocks.BROWN_CARPET);
        s.block(x - 1, y + 1, z - 1, Blocks.BROWN_MUSHROOM);
        s.state(x + 1, y + 1, z + 1, net.mcreator.mythologyolenchik.decor.Retired.jug());
        ForestScenery.stash(s, x - 1, y + 13, z - 2, ForestItems.resin.getDefaultInstance(), "Під кроною",
                "Лісовий кіт облюбував середній виток. Я сховав смолу під самою верхівкою, де йому важче дістатися.", 0);
        // гілки й крона
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            for (int k = 3; k <= 6; k++)
                s.state(x + direction.getStepX() * k, y + 16 + k / 2, z + direction.getStepZ() * k, log(wood, direction.getAxis()));
            ForestScenery.leaves(s, x + direction.getStepX() * 5, y + 19, z + direction.getStepZ() * 5, 5, f.master);
        }
        ForestScenery.leaves(s, x, y + 21, z, 5, f.master);
        cover(s, x, z, 10, 22, COVER_DARK, 6);
    }

    // ------------------------------------------------------------------ 14. поглинутий лісом хутір

    private static void oldHamlet(ForestSites.Sink s, HiddenForests.Forest f, int x, int z) {
        int[][] houses = {{-9, -4}, {8, -5}, {3, 9}};
        Direction[] fronts = {Direction.SOUTH, Direction.WEST, Direction.NORTH};
        for (int i = 0; i < houses.length; i++) {
            int wx = x + houses[i][0], wz = z + houses[i][1], y = s.ground(wx, wz);
            if (y != s.solidGround(wx, wz)) continue;
            hut(s, new Frame(wx, y, wz, fronts[i]), 3, 2, i == 1 ? ABANDONED : RUINED, OAK);
            // стовбур проріс крізь хату
            if (i != 1) tree(s, wx + 1, wz - 1, i == 0 ? DARK : OAK, 10, crown(f, i == 0 ? DARK : OAK));
            else {
                for (int h = 1; h <= 9; h++) s.state(wx + 3, y + h, wz + 2, bark(DARK)); // дуб розсунув стіну
                ForestScenery.leaves(s, wx + 3, y + 10, wz + 2, 4, true);
            }
            if (i == 0)
                ForestScenery.stash(s, wx - 2, y + 1, wz - 1, new ItemStack(Items.BREAD), "Слова лісоруба",
                        "Я зрубав дуб після пожежі, щоб було чим накрити дах. Старий сторож бачив сокиру. Він не бачив дітей під дощем.",
                        ForestEvidence.WOODCUTTER);
        }
        // зруйнований колодязь посередині з повалений журавлем
        int y = s.ground(x, z);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                s.floor(x + dx, y, z + dz, Blocks.COBBLESTONE, 4);
                boolean edge = dx != 0 || dz != 0;
                s.block(x + dx, y, z + dz, edge ? Blocks.COBBLESTONE : Blocks.WATER);
                s.block(x + dx, y - 1, z + dz, edge ? Blocks.COBBLESTONE : Blocks.WATER);
                s.block(x + dx, y - 2, z + dz, Blocks.COBBLESTONE);
                if (edge && roll(x + dx, 1, z + dz, 3) > 0) s.block(x + dx, y + 1, z + dz, Blocks.MOSSY_COBBLESTONE);
            }
        s.block(x + 2, y + 1, z, Blocks.SPRUCE_FENCE);
        s.block(x + 2, y + 2, z, Blocks.SPRUCE_FENCE);
        for (int k = 3; k <= 6; k++) s.state(x + k, s.ground(x + k, z + 1) + 1, z + 1, log(SPRUCE, Direction.Axis.X));
        // зарослий город: гряди, гарбузи, бур'ян; обвалений пліт
        for (int dx = -6; dx <= -1; dx++)
            for (int dz = 3; dz <= 8; dz++) {
                int wx = x + dx, wz = z + dz;
                if (!dry(s, wx, wz)) continue;
                int g = s.ground(wx, wz);
                s.block(wx, g, wz, dz % 2 == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
                int pick = roll(wx, 2, wz, 9);
                if (pick == 0) s.block(wx, g + 1, wz, Blocks.PUMPKIN);
                else if (pick < 4) tall(s, wx, g + 1, wz, Blocks.TALL_GRASS);
                else if (pick == 4) soft(s, wx, g + 1, wz, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(BlockStateProperties.AGE_3, 1));
                if ((dx == -6 || dz == 8) && roll(wx, 3, wz, 3) > 0) s.block(wx, g + 1, wz, DecorBlocks.POLE_FENCE);
            }
        s.state(x - 3, s.ground(x - 3, z + 8) + 1, z + 8, facing(DecorBlocks.PERELAZ, Direction.SOUTH));
        // дорога, що колись вела сюди: колії під травою
        for (int dz = 12; dz <= 21; dz++) {
            int g = s.ground(x, z + dz);
            if (soilAt(s, x, g, z + dz) && roll(x, 4, z + dz, 3) > 0) s.block(x, g, z + dz, Blocks.DIRT_PATH);
            if (soilAt(s, x + 2, s.ground(x + 2, z + dz), z + dz) && roll(x + 2, 4, z + dz, 3) > 0) s.block(x + 2, s.ground(x + 2, z + dz), z + dz, Blocks.DIRT_PATH);
        }
        tree(s, x + 13, z + 7, DARK, 8, crown(f, DARK));
        tree(s, x - 14, z + 6, OAK, 7, leaf(OAK));
        fallen(s, x - 4, z - 12, Direction.EAST, 6, OAK);
        cover(s, x, z, 20, 16, COVER_FOREST, 3);
    }

    // ------------------------------------------------------------------ 18. святиня угоди

    private static void covenant(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        ForestShrine.place(s, x, z);
        for (int dx = -4; dx <= 4; dx++)
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz > 19) continue;
                s.floor(x + dx, y, z + dz, Blocks.ROOTED_DIRT, 4);
                s.block(x + dx, y, z + dz, (dx + dz) % 3 == 0 ? Blocks.MOSS_BLOCK : roll(x + dx, 0, z + dz, 4) == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.MOSSY_STONE_BRICKS);
            }
        // старий камінь: два блоки завширшки, з вибитою насічкою
        for (int h = 1; h <= 5; h++) {
            s.block(x, y + h, z, h == 4 ? Blocks.CHISELED_STONE_BRICKS : Blocks.MOSSY_COBBLESTONE);
            if (h <= 3) s.block(x + 1, y + h, z, h == 2 ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
        }
        s.state(x, y + 6, z, Blocks.MOSS_CARPET.defaultBlockState());
        charm(s, x, y + 3, z, Direction.SOUTH, 2);
        charm(s, x, y + 3, z, Direction.NORTH, 2);
        // дари людей: глечики з медом, кошики, свічки, вінок із квітів, дерев'яні мисочки
        s.block(x + 2, y + 1, z, Blocks.FLOWER_POT);
        s.block(x - 2, y + 1, z, ForestItems.woodlandBasket);
        s.state(x + 1, y + 1, z + 2, candle(3, false));
        s.state(x - 1, y + 1, z + 2, candle(1, false));
        s.state(x + 2, y + 1, z - 2, net.mcreator.mythologyolenchik.decor.Retired.jug());
        s.state(x - 2, y + 1, z - 2, net.mcreator.mythologyolenchik.decor.Retired.makitra());
        soft(s, x - 1, y + 1, z - 3, Blocks.LILY_OF_THE_VALLEY.defaultBlockState());
        soft(s, x + 1, y + 1, z - 3, Blocks.CORNFLOWER.defaultBlockState());
        soft(s, x, y + 1, z + 3, Blocks.POPPY.defaultBlockState());
        // памятні таблички людей — на гілці старого дуба, що схилився над каменем
        for (int k = 0; k <= 4; k++) s.state(x - 4 + k, y + 6 + (k < 2 ? 0 : 1), z - 4, log(OAK, Direction.Axis.X));
        for (int h = 1; h <= 6; h++) s.state(x - 5, y + h, z - 4, log(OAK, Direction.Axis.Y));
        ForestScenery.leaves(s, x - 3, y + 8, z - 4, 3, f.master);
        hanging(s, x - 3, y + 5, z - 4, OAK, 0, 6);
        hanging(s, x - 1, y + 6, z - 4, OAK, 4, 7);
        tree(s, x - 8, z + 5, OAK, 6, leaf(OAK));
        cover(s, x, z, 9, 14, COVER_MEADOW, 5);
        ForestScenery.stash(s, x - 3, y + 1, z - 1, ForestItems.wildHoney.getDefaultInstance(), "Запис про угоду",
                "Живі дуби не чіпатимемо. Ліс дасть нам укриття й сухе дерево. Якщо прийде біда, спершу прийдемо по слово, тоді вже по сокиру.",
                ForestEvidence.COVENANT);
    }

    // ------------------------------------------------------------------ 3. занедбана спостережна вежа / поміст Вартового

    private static void platform(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        boolean master = f.master;
        for (int dx : new int[]{-2, 2})
            for (int dz : new int[]{-2, 2}) {
                int ground = s.ground(x + dx, z + dz);
                if (ground != s.solidGround(x + dx, z + dz)) return;
            }
        int wood = master ? DARK : SPRUCE;
        // вежа похилилася: до п'ятого ярусу стовпи прямі, вище — зсунуті на блок на схід
        for (int dx : new int[]{-2, 2})
            for (int dz : new int[]{-2, 2}) {
                for (int h = s.ground(x + dx, z + dz) + 1; h <= y + 4; h++) s.state(x + dx, h, z + dz, log(wood, Direction.Axis.Y));
                for (int h = y + 5; h <= y + 11; h++) s.state(x + dx + 1, h, z + dz, log(wood, Direction.Axis.Y)); // до самого даху
                s.state(x + dx + (dx > 0 ? 0 : 1), y + 5, z + dz, log(wood, Direction.Axis.X));
            }
        // перехресні в'язі між стовпами
        for (int dx = -1; dx <= 1; dx++) {
            s.state(x + dx, y + 2 + (dx + 1) / 2, z - 2, log(wood, Direction.Axis.X));
            s.state(x + dx + 1, y + 7, z + 2, log(wood, Direction.Axis.X));
        }
        // поміст на восьмому ярусі, з поручнями, де двох прогонів уже нема
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                int px = x + dx + 1;
                if (!(dx == -2 && dz == 2) && !(dx == 1 && dz == -1)) s.state(px, y + 8, z + dz, planks(wood));
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                if (edge && !(dx == -2 && dz == 2) && roll(px, 9, z + dz, 5) > 0 && (Math.abs(dx) != 2 || Math.abs(dz) != 2))
                    s.state(px, y + 9, z + dz, fence(wood));
            }
        // дах: гонтовий шатро-пірамідою просто на верхівках стовпів (y+10) — нижній вінець на y+11, далі сходинками до гребеня;
        // скати — сходинки гонту гребенем до середини, на кутах — цілий гонт. З південного боку кілька гонтин обвалилось.
        int cx = x + 1;
        for (int u = -3; u <= 3; u++)
            for (int v = -3; v <= 3; v++) {
                int d = Math.max(Math.abs(u), Math.abs(v));
                int wx = cx + u, wz = z + v, h = y + 11 + (3 - d);
                if (d > 0 && d < 3 && v > 0 && roll(wx, 2, wz, 3) == 0) continue;
                BlockState st;
                if (d == 0)
                    st = DecorBlocks.SHINGLES.defaultBlockState();
                else if (Math.abs(u) == Math.abs(v))
                    st = DecorBlocks.SHINGLES.defaultBlockState();
                else {
                    Direction in = Math.abs(u) > Math.abs(v) ? (u > 0 ? Direction.WEST : Direction.EAST) : (v > 0 ? Direction.NORTH : Direction.SOUTH);
                    st = DecorBlocks.SHINGLES_STAIRS.defaultBlockState().setValue(net.minecraft.world.level.block.StairBlock.FACING, in);
                }
                s.state(wx, h, wz, st);
            }
        s.state(cx, y + 15, z, DecorBlocks.SHINGLES_SLAB.defaultBlockState());
        // драбина: внизу бракує щабля, на п'ятому ярусі — приступка, далі — уздовж похиленого стовпа
        for (int h = s.ground(x - 2, z + 3) + 1; h <= y + 4; h++)
            if (h != y + 2) s.state(x - 2, h, z + 3, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        s.state(x - 1, y + 4, z + 3, slab(wood, true));
        for (int h = y + 5; h <= y + 8; h++)
            s.state(x - 1, h, z + 3, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        s.state(x - 1, y + 8, z + 2, Blocks.AIR.defaultBlockState());
        // на помості: пень-ослін, скриня, ліхтар, записка з напрямком
        s.state(x, y + 9, z, Blocks.LANTERN.defaultBlockState());
        s.state(x + 2, y + 9, z + 1, log(wood, Direction.Axis.Y));
        s.state(x + 3, y + 9, z - 1, facing(DecorBlocks.SKRYNIA, Direction.WEST));
        // уламки внизу: щаблі, дошки
        s.state(x + 3, s.ground(x + 3, z + 4) + 1, z + 4, slab(wood, false));
        s.state(x - 4, s.ground(x - 4, z + 2) + 1, z + 2, log(wood, Direction.Axis.Z));
        cover(s, x, z, 8, 20, COVER_FOREST, 3);
        ForestScenery.stash(s, x + 2, y + 9, z - 1, new ItemStack(Items.COMPASS),
                master ? "Свідчення Вартового" : "З обхідного помосту",
                master ? "Я наказав їм скласти сокири. Деякі послухалися. Потім Господар закрив стежку для всіх, і винних, і тих, хто просто шукав дому."
                        : "На світанку видно верхівки. Якщо мітки ведуть колом, я звіряю напрямок за сухими соснами.", master ? ForestEvidence.WARDEN : 0);
    }

    // ------------------------------------------------------------------ 4. покинутий табір лісорубів

    private static void camp(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        pad(s, x, y, z, 5, Blocks.COARSE_DIRT, Blocks.PODZOL, 35, 6);
        // навіс із колод: дві розсохи, прогін і похилий дах із жердин
        for (int dx : new int[]{-2, 2}) {
            for (int h = 1; h <= 3; h++) s.state(x + dx, y + h, z - 2, log(SPRUCE, Direction.Axis.Y));
            s.state(x + dx, y + 1, z, fence(SPRUCE));
        }
        for (int dx = -3; dx <= 3; dx++) {
            s.state(x + dx, y + 4, z - 2, log(SPRUCE, Direction.Axis.X));
            s.state(x + dx, y + 3, z - 1, stairs(SPRUCE, Direction.NORTH, false));
            if (roll(x + dx, 1, z, 4) > 0) s.state(x + dx, y + 2, z, stairs(SPRUCE, Direction.NORTH, false));
        }
        // під навісом: козли з колодою, верстак, обірвані мотузки, бочка
        s.block(x - 1, y + 1, z - 2, Blocks.CRAFTING_TABLE);
        s.state(x + 1, y + 1, z - 2, facing(DecorBlocks.STIL, Direction.SOUTH));
        s.block(x + 1, y + 2, z - 2, Blocks.CHAIN);
        s.block(x, y + 1, z - 2, Blocks.BARREL);
        s.state(x, y + 3, z - 1, Blocks.TRIPWIRE_HOOK.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        s.state(x + 4, y + 1, z + 1, fence(OAK));
        s.state(x + 4, y + 1, z + 3, fence(OAK));
        s.state(x + 4, y + 2, z + 1, log(OAK, Direction.Axis.Z));
        s.state(x + 4, y + 2, z + 2, log(OAK, Direction.Axis.Z));
        s.state(x + 4, y + 2, z + 3, log(OAK, Direction.Axis.Z));
        // дровітня
        for (int dz = 1; dz <= 3; dz++)
            for (int h = 1; h <= 2; h++) s.state(x - 4, y + h, z + dz, log(OAK, Direction.Axis.X));
        s.state(x, y + 1, z + 2, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        // пні довкола й недорубаний дуб із застряглою сокирою (держак — важіль у зарубці)
        stump(s, x - 7, z - 3, OAK, true);
        stump(s, x + 7, z - 4, OAK, true);
        stump(s, x + 6, z + 6, SPRUCE, true);
        int tx = x - 6, tz = z + 6;
        if (dry(s, tx, tz)) {
            int g = s.ground(tx, tz);
            tree(s, tx, tz, OAK, 7, leaf(OAK));
            s.state(tx, g + 2, tz, stripped(OAK, Direction.Axis.Y));
            s.state(tx + 1, g + 2, tz, Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
                    .setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL));
            for (int k = 1; k <= 3; k++) soft(s, tx + k, s.ground(tx + k, tz) + 1, tz, Blocks.OAK_BUTTON.defaultBlockState()
                    .setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR)); // тріски
        }
        // сліди ведуть від табору до старого дерева з обличчям-сторожем
        int gx = x + 9, gz = z + 8;
        if (dry(s, gx, gz)) {
            int g = s.ground(gx, gz);
            for (int h = 1; h <= 9; h++) s.state(gx, g + h, gz, h == 3 ? ForestItems.barkFace.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH).setValue(ForestItems.BarkFaceBlock.KIND, ForestTrees.Kind.GUARD) : bark(DARK));
            for (int h = 1; h <= 5; h++) s.state(gx + 1, g + h, gz, bark(DARK));
            ForestScenery.leaves(s, gx, g + 10, gz, 3, f.master);
        }
        footprints(s, x + 1, z + 3, gx - 1, gz - 2, ForestItems.forestTracks);
        cover(s, x, z, 9, 20, COVER_CAMP, 4);
        ForestScenery.stash(s, x - 2, y + 1, z - 1, new ItemStack(Items.STONE_AXE), "Уривок із табору",
                "Друга сокира так і лишилася в дубі. Йосип пішов за покликом. Коли той поклик пролунав удруге, я вже знав, що то не Йосип.", 0);
    }

    // ------------------------------------------------------------------ 2. притулок під корінням

    private static void hideout(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z) {
        int wood = f.master ? DARK : OAK;
        pad(s, x, y, z, 4, Blocks.ROOTED_DIRT, Blocks.PODZOL, 30, 5);
        // велетенське дерево позаду, його корені аркою виходять уперед і тримають накриття
        int tz = z - 4;
        for (int h = 1; h <= 12; h++)
            for (int dx = -1; dx <= 1; dx++)
                for (int dz = -1; dz <= 1; dz++)
                    if (Math.abs(dx) + Math.abs(dz) <= (h <= 4 ? 2 : 1)) s.state(x + dx, y + h, tz + dz, bark(wood));
        ForestScenery.leaves(s, x, y + 13, tz, 5, f.master);
        ForestScenery.leaves(s, x + 3, y + 11, tz + 1, 3, f.master);
        for (int side : new int[]{-3, 3})
            for (int dz = -2; dz <= 2; dz++) {
                int h = dz <= 0 ? 3 : 2 - dz / 2;
                for (int k = 1; k <= h; k++) s.state(x + side, y + k, z + dz, k == h ? log(wood, Direction.Axis.Z) : bark(wood));
            }
        // накриття з дощок і гілля
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -2; dz <= 1; dz++) {
                int h = dz <= 0 ? 4 : 3;
                s.state(x + dx, y + h, z + dz, dz == 1 ? slab(SPRUCE, true) : roll(x + dx, 3, z + dz, 3) == 0 ? leaf(wood) : planks(SPRUCE));
            }
        for (int dx = -2; dx <= 2; dx++) soft(s, x + dx, y + 5, z - 1, roll(x + dx, 5, z, 2) == 0 ? leaf(wood) : Blocks.MOSS_CARPET.defaultBlockState());
        // слід короткої ночівлі: згасле багаття, глечик, сухі трави, підстилка
        s.state(x + 1, y + 1, z + 1, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        s.state(x - 2, y + 1, z - 2, net.mcreator.mythologyolenchik.decor.Retired.jug());
        s.block(x - 2, y + 1, z, Blocks.BROWN_CARPET);
        s.block(x - 1, y + 1, z, Blocks.BROWN_CARPET);
        s.state(x + 2, y + 1, z - 2, facing(DecorBlocks.SUSHYLKA, Direction.WEST));
        s.block(x + 2, y + 1, z - 1, Blocks.POTTED_FERN);
        cover(s, x, z, 7, 22, COVER_DAMP, 4);
        ForestScenery.stash(s, x, y + 1, z - 2, ForestItems.healingMoss.getDefaultInstance(), "Під корчем",
                "З ночі тягне холодом, але під корчем сухо. Хто знайде, випий води й лиши глечик наступному.", 0);
    }
}
