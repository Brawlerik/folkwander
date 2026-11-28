package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

/** Makes an inviting false circuit and conceals the real way out while the visitor is looking elsewhere. */
final class ForestWandering {
    private static final int HOLD = 2400;

    static final class Visit {
        final List<BlockPos> changes = new ArrayList<>();
        Vec3 previous;
        double walked;
        long nextWatch, nextSwitch, quietUntil;
        int chapter;
        final ArrayDeque<Vec3> landmarks = new ArrayDeque<>();
        long lostUntil, nextSample, nextWall, hintAt;
        int repeats, broken, omenBuilt, omenSeenAt;
        final List<BlockPos> walls = new ArrayList<>();
        BlockPos omenAtNow;
        /** Моховик уже приходив вивести заблукалого. */
        boolean mossGuide;

        Visit(Vec3 entrance, long now) {
            previous = entrance;
            nextWatch = now + 90;
            nextSwitch = now + 170;
        }
    }

    private ForestWandering() {}

    /**
     * Заблукання без жодного перенесення гравця. Коли ліс «не відпускає», на шляху назовні, поки гравець
     * дивиться деінде чи стоїть у тумані, виростає вигнута хаща (листя, ожина, коріння), яка заводить уздовж себе
     * назад у глиб; стежка попереду загинається колом; ноги стають важкими лише тоді, коли йдеш до узлісся;
     * а дивна прикмета (суха береза з ліхтарем і череп на кілку) знову постає перед очима — «я тут уже був».
     * Вийти можна: перечекати, прочитати знак, вивернути одяг навиворіт (стара порада) або продертися крізь хащу
     * — тоді ліс розступиться, але запам'ятає.
     */
    static boolean lost(ServerPlayer player, HiddenForests.Forest forest, Deception.Walker walker, long now,
            boolean safe, ForestMemory.Mem memory) {
        Visit visit = walker.visit;
        if (visit == null || safe || now < visit.quietUntil || now < memory.calmUntil || ForestStory.clearSight(player)
                || ForestStory.blessed(player) || ForestStory.permitted(player) && forest.master) {
            if (visit != null && visit.lostUntil != 0) release(player, visit, false);
            return false;
        }
        if (!player.isAlive() || player.isCreative() || player.isSpectator() || player.isPassenger()
                || player.isFallFlying()) return visit.lostUntil > now;
        ServerLevel level = player.serverLevel();
        double depth = forest.norm(player.getX(), player.getZ());
        if (visit.lostUntil == 0 && depth < .72 && depth > .2 && player.onGround()
                && (memory.hostility >= 18 || visit.chapter >= 2 || now - walker.enteredAt >= 1250)) {
            visit.lostUntil = now + 2600;
            visit.repeats = 0;
            visit.broken = 0;
            visit.hintAt = now + 520;
            visit.nextWall = now + 40;
            Deception.play(level, player.position().add(Deception.horizontalLook(player).scale(7)), ForestContent.creak, 1.1F, .62F);
            omen(level, player, visit, true);
        }
        if (visit.lostUntil == 0) return false;
        if (now >= visit.lostUntil) {
            release(player, visit, false);
            visit.quietUntil = now + 1400;
            return false;
        }
        walker.mapUntil = now + 120;
        walker.illusionSpike = Math.max(walker.illusionSpike, .86F);
        walker.spikeUntil = now + 60;
        if (visit.hintAt > 0 && now >= visit.hintAt) {
            visit.hintAt = 0;
            player.displayClientMessage(Component.translatable("forest.mythology_olenchik.lost.hint"), false);
        }
        // моховики виводять заблукалих — якщо гравець не топтав і не дер їхнього моху (так пише й сторінка «Про моховиків»)
        if (!visit.mossGuide && now > visit.lostUntil - 1300 && ForestLogging.mossHarm(player) < 3) {
            visit.mossGuide = true;
            if (Apparitions.mossGuide(player, forest)) {
                release(player, visit, false);
                visit.quietUntil = now + 2400;
                return false;
            }
        }
        if (visit.omenAtNow != null && visit.omenBuilt > 1 && visit.omenSeenAt < visit.omenBuilt
                && visit.omenAtNow.closerToCenterThan(player.position(), 6)) {
            visit.omenSeenAt = visit.omenBuilt;
            player.displayClientMessage(Component.translatable("forest.mythology_olenchik.lost.same_place"), true);
            Deception.play(level, Vec3.atCenterOf(visit.omenAtNow).add(0, 2, 0), ForestContent.laugh, .55F, .7F);
        }
        boolean outward = walker.normTrend > .004;
        if (depth > .78 && outward) {
            // Ноги важчають лише в бік узлісся; назад у ліс іти легко.
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 30, depth > .9 ? 1 : 0, false, false, false));
            if (player.tickCount % 40 == 0) ForestRoots.creep(player, depth > .9 ? 2 : 1);
        }
        if (depth > .74 && outward && now >= visit.nextWall) {
            visit.nextWall = now + 70;
            if (visit.omenBuilt > 0 && visit.omenBuilt < 6 && player.getRandom().nextInt(3) == 0)
                omen(level, player, visit, false);
            if (wall(level, player, forest, visit)) {
                Deception.play(level, player.position().add(Deception.horizontalLook(player).scale(12)), ForestContent.creak, 1.4F, .5F);
                if (player.getRandom().nextInt(3) == 0)
                    Deception.play(level, player.position().add(Deception.horizontalLook(player).scale(-6)), ForestContent.rustle, .9F, .7F);
                visit.nextSwitch = Math.min(visit.nextSwitch, now + 20);
            }
        }
        return true;
    }

    /** Чари спали: хаща в'яне, прикмети зникають, туман рідшає. */
    static void release(ServerPlayer player, Visit visit, boolean wither) {
        ServerLevel level = player.serverLevel();
        visit.lostUntil = 0;
        visit.repeats = 0;
        visit.broken = 0;
        visit.omenBuilt = 0;
        visit.omenSeenAt = 0;
        visit.omenAtNow = null;
        Deception.clearSpike(player, .65F, 240);
        Deception.play(level, player.position(), ForestContent.whistle, .85F, 1.15F);
        if (!wither) return;
        for (BlockPos pos : visit.walls)
            if (level.isLoaded(pos) && ForestEdits.edited(pos)) {
                level.sendParticles(ParticleTypes.FALLING_SPORE_BLOSSOM, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 2, .3, .3, .3, 0);
                ForestEdits.restoreNow(level, pos);
            }
        visit.walls.clear();
    }

    /** Вигнута хаща попереду (на шляху назовні), що стоїть, доки ліс тримає. Кінці загинаються до гравця — уздовж неї йдеш назад. */
    private static boolean wall(ServerLevel level, ServerPlayer player, HiddenForests.Forest f, Visit visit) {
        Vec3 here = player.position();
        Vec3 out = new Vec3(here.x - f.cx, 0, here.z - f.cz);
        if (out.lengthSqr() < 4) return false;
        out = out.normalize();
        Vec3 look = Deception.horizontalLook(player);
        if (look.dot(out) > .2) out = out.add(look).normalize();
        Vec3 side = new Vec3(-out.z, 0, out.x);
        var random = player.getRandom();
        double reach = 11 + random.nextInt(4);
        int placed = 0;
        BlockState leaves = (f.master ? Blocks.DARK_OAK_LEAVES : random.nextBoolean() ? Blocks.OAK_LEAVES : Blocks.SPRUCE_LEAVES)
                .defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true);
        BlockState berry = Blocks.SWEET_BERRY_BUSH.defaultBlockState()
                .setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 3);
        BlockState roots = Blocks.MANGROVE_ROOTS.defaultBlockState();
        for (int lateral = -10; lateral <= 10; lateral++) {
            double bend = lateral * lateral / 16.0;
            for (int layer = 0; layer < 2; layer++) {
                Vec3 at = here.add(out.scale(reach - bend + layer)).add(side.scale(lateral));
                BlockPos g = ground(level, Mth.floor(at.x), Mth.floor(at.z), player.getBlockY() - 1, 6);
                if (g == null) continue;
                int top = 2 + ((lateral * 7 + layer * 3 + (int) reach) & 1) + (Math.abs(lateral) < 5 ? 1 : 0);
                for (int h = 1; h <= top; h++) {
                    BlockPos cell = g.above(h);
                    BlockState now = level.getBlockState(cell);
                    if (!(now.isAir() || now.canBeReplaced()) || !now.getFluidState().isEmpty() || !hidden(level, cell)) continue;
                    BlockState put = h == 1 ? (layer == 0 && (lateral & 1) == 0 ? berry : (lateral % 3 == 0 ? roots : leaves))
                            : h == 2 && Math.floorMod(lateral, 4) == 1 ? roots : leaves;
                    if (ForestEdits.set(level, cell, put, HOLD)) {
                        visit.walls.add(cell.immutable());
                        placed++;
                    }
                }
            }
        }
        if (visit.walls.size() > 900) visit.walls.removeIf(pos -> !ForestEdits.edited(pos));
        return placed >= 12;
    }

    /** Прикмета: суха береза з ліхтарем на гілці, череп на кілку, замшілий камінь і мухомор. */
    private static final int[][] OMEN = {
            {0, 1, 0, 0}, {0, 2, 0, 0}, {0, 3, 0, 0}, {0, 4, 0, 0}, {1, 4, 0, 1}, {2, 4, 0, 1}, {2, 3, 0, 2},
            {-2, 1, 1, 3}, {-2, 2, 1, 4}, {1, 1, 2, 5}, {2, 1, 2, 5}, {1, 2, 2, 6}, {-1, 1, -1, 7}};

    private static BlockState omenBlock(int id) {
        return switch (id) {
            case 0 -> Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
            case 1 -> Blocks.STRIPPED_BIRCH_LOG.defaultBlockState().setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS,
                    net.minecraft.core.Direction.Axis.X);
            case 2 -> Blocks.LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true);
            case 3 -> Blocks.SPRUCE_FENCE.defaultBlockState();
            case 4 -> Blocks.SKELETON_SKULL.defaultBlockState().setValue(net.minecraft.world.level.block.SkullBlock.ROTATION, 4);
            case 5 -> Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case 6 -> Blocks.MOSS_CARPET.defaultBlockState();
            default -> Blocks.RED_MUSHROOM.defaultBlockState();
        };
    }

    /** Ставить прикмету: першу — поруч зі шляхом, наступні — попереду в тумані, щоб гравець «упізнав» місце. */
    private static void omen(ServerLevel level, ServerPlayer player, Visit visit, boolean first) {
        Vec3 look = Deception.horizontalLook(player);
        Vec3 side = new Vec3(-look.z, 0, look.x);
        for (int attempt = 0; attempt < 6; attempt++) {
            double ahead = first ? 9 + attempt : 8 + attempt * .8;
            Vec3 at = player.position().add(look.scale(ahead)).add(side.scale((attempt & 1) == 0 ? 4 : -4));
            BlockPos g = ground(level, Mth.floor(at.x), Mth.floor(at.z), player.getBlockY() - 1, 4);
            if (g == null) continue;
            boolean fits = true;
            for (int[] c : OMEN) {
                BlockPos cell = g.offset(c[0], c[1], c[2]);
                BlockState now = level.getBlockState(cell);
                if (!(now.isAir() || now.canBeReplaced()) || !hidden(level, cell)
                        || c[1] == 1 && !level.getBlockState(cell.below()).isFaceSturdy(level, cell.below(), net.minecraft.core.Direction.UP)) {
                    fits = false;
                    break;
                }
            }
            if (!fits) continue;
            for (int[] c : OMEN) {
                BlockPos cell = g.offset(c[0], c[1], c[2]);
                if (ForestEdits.set(level, cell, omenBlock(c[3]), HOLD)) visit.walls.add(cell.immutable());
            }
            visit.omenAtNow = g;
            visit.omenBuilt++;
            return;
        }
    }

    /** Чи жоден гравець поблизу не бачить цієї клітинки (за спиною, збоку чи в тумані). */
    private static boolean hidden(ServerLevel level, BlockPos pos) {
        for (ServerPlayer viewer : level.players()) {
            if (viewer.isSpectator() || viewer.distanceToSqr(Vec3.atCenterOf(pos)) > 56 * 56) continue;
            if (!Deception.unseen(viewer, pos, Math.min(Deception.fogFor(viewer), 10))
                    && !LisovykEntity.behindTrunk(level, viewer, Vec3.atCenterOf(pos))) return false;
        }
        return true;
    }

    /** Гравець ламає хащу, що виросла на шляху. Після кількох проривів ліс неохоче розступається. */
    static void brokeThicket(ServerPlayer player, BlockPos pos) {
        Deception.Walker walker = Deception.walker(player);
        if (walker == null || walker.visit == null || walker.visit.lostUntil == 0 || !walker.visit.walls.contains(pos)) return;
        Visit visit = walker.visit;
        visit.broken++;
        ServerLevel level = player.serverLevel();
        if (visit.broken % 4 == 0) {
            ForestRoots.creep(player, 2);
            Deception.play(level, Vec3.atCenterOf(pos), ForestContent.growl, .8F, .6F);
        }
        if (visit.broken >= 14) {
            HiddenForests.Forest f = Deception.forestAt(level, pos);
            if (f != null) ForestMemory.get(player.server).hostility(player.getUUID(), f.key, 6);
            player.displayClientMessage(Component.translatable("forest.mythology_olenchik.lost.forced"), true);
            release(player, visit, true);
            visit.quietUntil = level.getGameTime() + 1600;
        }
    }

    /** Стара порада: заблукав — виверни одяг навиворіт. */
    static boolean turnInsideOut(ServerPlayer player) {
        Deception.Walker walker = Deception.walker(player);
        if (walker == null || walker.visit == null || walker.visit.lostUntil == 0) return false;
        Visit visit = walker.visit;
        ServerLevel level = player.serverLevel();
        player.displayClientMessage(Component.translatable("forest.mythology_olenchik.lost.inside_out"), true);
        level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER,
                net.minecraft.sounds.SoundSource.PLAYERS, .9F, .8F);
        release(player, visit, true);
        visit.quietUntil = level.getGameTime() + 2400;
        for (BlockPos pos : visit.changes)
            if (level.isLoaded(pos)) ForestEdits.restoreNow(level, pos);
        visit.changes.clear();
        return true;
    }

    static void tick(ServerPlayer player, HiddenForests.Forest forest, Deception.Walker walker, int zone, long now) {
        Visit visit = walker.visit;
        if (visit == null || player.isPassenger() || player.isFallFlying() || ForestStory.clearSight(player)) return;
        Vec3 here = player.position();
        double moved = Math.hypot(here.x - visit.previous.x, here.z - visit.previous.z);
        visit.previous = here;
        if (moved < 6) visit.walked += moved;
        if (now < visit.quietUntil || forest.norm(here.x, here.z) > .97) return;
        if (now >= visit.nextWatch && visit.walked >= 8) {
            boolean seen = Apparitions.peek(player, forest);
            if (!seen && Apparitions.count(player.serverLevel(), player, LisovykEntity.R_STARE) == 0)
                seen = Apparitions.stare(player, forest);
            visit.nextWatch = now + (seen ? 320 : 45);
            if (seen) {
                Deception.play(player.serverLevel(), here.add(2, 1, -3), ForestContent.twig, .42F, .75F);
                if (zone >= HiddenForests.MIDDLE) Deception.hush(player, 65);
            }
        }
        if (now < visit.nextSwitch || visit.walked < (visit.lostUntil > now ? 7 : 12) || moved < .12) return;
        visit.nextSwitch = now + 45;
        if (!shift(player, forest, visit)) return;
        visit.nextSwitch = now + (visit.lostUntil > now ? 160 : forest.master ? 300 : 360);
        visit.walked = 0;
        visit.chapter++;
        walker.mapUntil = now + 280;
        walker.illusionSpike = .72F;
        walker.spikeUntil = now + 210;
        Deception.play(player.serverLevel(), here.add(Deception.horizontalLook(player).scale(-8)), ForestContent.creak, 1.2F, .64F);
        if (visit.chapter > 1 && (zone >= HiddenForests.MIDDLE || player.serverLevel().isNight())) {
            Deception.play(player.serverLevel(), here.add(0, 1, 0), ForestContent.heartbeat, .72F, .92F);
            if (visit.chapter % 2 == 0) Apparitions.shadow(player, forest, forest.master);
            else if (!Apparitions.treesBlock(player)) Apparitions.scare(player, forest);
        }
    }

    private static boolean shift(ServerPlayer player, HiddenForests.Forest forest, Visit visit) {
        Vec3 here = player.position();
        Seg[] nearby = new Seg[1];
        if (forest.trails().distance(here.x, here.z, nearby) > 12 || nearby[0] == null) return false;
        Seg path = nearby[0];
        if (!path.real() && path.parent >= 0) path = forest.trails().segs.get(path.parent);
        if (path.kind == VILLAGE || path.kind == GATE || path.xs.length < 3) return false;
        int middle = nearest(path, here.x, here.z);
        int a = Math.max(0, middle - 2), b = Math.min(path.xs.length - 1, middle + 2);
        if (b - a < 2) return false;
        Vec3 inward = new Vec3(forest.cx - here.x, 0, forest.cz - here.z);
        if (inward.horizontalDistanceSqr() < 64) inward = Deception.horizontalLook(player);
        inward = inward.normalize();
        ServerLevel level = player.serverLevel();
        List<BlockPos> pathCells = circuit(level, path, a, b, inward, player.getBlockY() - 1);
        if (pathCells.size() < 15) return false;
        int changed = 0;
        for (BlockPos cell : pathCells) {
            if (!canChange(level, cell)) continue;
            if (ForestEdits.set(level, cell, Blocks.DIRT_PATH.defaultBlockState(), HOLD)) {
                visit.changes.add(cell);
                BlockPos surface = cell.above();
                if (!level.getBlockState(surface).isAir() && ForestEdits.set(level, surface, Blocks.AIR.defaultBlockState(), HOLD))
                    visit.changes.add(surface);
                changed++;
            }
        }
        if (changed < 8) return false;

        // Remove the obvious continuation of the original path from behind the visitor, leaving the bend visible.
        Vec3 view = Deception.horizontalLook(player);
        Vec3 wing = new Vec3(-view.z, 0, view.x);
        for (int distance = 5; distance <= 15; distance++) {
            for (int lateral = -4; lateral <= 4; lateral++) {
                Vec3 test = here.subtract(view.scale(distance)).add(wing.scale(lateral));
                BlockPos ground = ground(level, Mth.floor(test.x), Mth.floor(test.z), player.getBlockY() - 1, 5);
                if (ground == null || !level.getBlockState(ground).is(Blocks.DIRT_PATH) || !canChange(level, ground)) continue;
                BlockState cover = (forest.master ? Blocks.MOSS_BLOCK : Blocks.PODZOL).defaultBlockState();
                if (ForestEdits.set(level, ground, cover, HOLD)) visit.changes.add(ground);
                BlockPos above = ground.above();
                if ((distance + lateral) % 4 == 0 && level.getBlockState(above).isAir()
                        && ForestEdits.set(level, above, Blocks.FERN.defaultBlockState(), HOLD)) visit.changes.add(above);
            }
        }

        hideExit(level, player, forest, visit);

        // A branch growing across the old continuation is scenery. There is always room to walk around it.
        if (forest.master || visit.chapter >= 1) for (int side : new int[]{-3, 3}) {
            Vec3 footing = here.subtract(view.scale(9)).add(wing.scale(side));
            BlockPos root = ground(level, Mth.floor(footing.x), Mth.floor(footing.z), player.getBlockY() - 1, 5);
            if (root == null || !canChange(level, root)) continue;
            for (int height = 1; height <= 2; height++) {
                BlockPos part = root.above(height);
                if (level.getBlockState(part).isAir() && ForestEdits.set(level, part, Blocks.MANGROVE_ROOTS.defaultBlockState(), HOLD))
                    visit.changes.add(part);
            }
        }
        if (visit.changes.size() > 360) visit.changes.removeIf(pos -> !ForestEdits.edited(pos));
        return true;
    }

    private static void hideExit(ServerLevel level, ServerPlayer player, HiddenForests.Forest f, Visit visit) {
        Seg closest = null;
        double best = 62 * 62;
        for (Seg entry : f.trails().segs) {
            if (entry.kind != ENTRY || entry.xs.length < 4) continue;
            int n = entry.xs.length - 1;
            double d = HiddenForests.sq(player.getX() - entry.xs[n]) + HiddenForests.sq(player.getZ() - entry.zs[n]);
            if (d < best) {
                closest = entry;
                best = d;
            }
        }
        if (closest == null) return;
        int end = closest.xs.length - 1;
        for (int i = Math.max(0, end - 4); i + 1 < end; i++) {
            int dx = closest.xs[i + 1] - closest.xs[i], dz = closest.zs[i + 1] - closest.zs[i];
            int stride = Math.max(Math.abs(dx), Math.abs(dz));
            for (int j = 0; j < stride; j++) {
                int x = closest.xs[i] + dx * j / stride, z = closest.zs[i] + dz * j / stride;
                if (f.norm(x, z) > .88) continue;
                for (int width = -1; width <= 1; width++) {
                    BlockPos pos = ground(level, x + (Math.abs(dz) > Math.abs(dx) ? width : 0),
                            z + (Math.abs(dx) >= Math.abs(dz) ? width : 0), player.getBlockY() - 1, 11);
                    if (pos != null && level.getBlockState(pos).is(Blocks.DIRT_PATH) && canChange(level, pos)
                            && ForestEdits.set(level, pos, Blocks.PODZOL.defaultBlockState(), HOLD))
                        visit.changes.add(pos);
                }
            }
        }
    }

    private static List<BlockPos> circuit(ServerLevel level, Seg path, int a, int b, Vec3 inward, int height) {
        double x0 = path.xs[a], z0 = path.zs[a], x1 = path.xs[b], z1 = path.zs[b];
        int steps = Math.max(28, (int)Math.hypot(x1 - x0, z1 - z0) * 2);
        LinkedHashSet<BlockPos> out = new LinkedHashSet<>();
        int misses = 0;
        for (int i = 0; i <= steps; i++) {
            double t = (double)i / steps;
            double arc = Math.sin(Math.PI * t) * 14;
            int x = Mth.floor(Mth.lerp(t, x0, x1) + inward.x * arc);
            int z = Mth.floor(Mth.lerp(t, z0, z1) + inward.z * arc);
            BlockPos g = ground(level, x, z, height, 5);
            if (g == null) {
                if (++misses > 4) return List.of();
                continue;
            }
            misses = 0;
            height = g.getY();
            out.add(g);
            int sx = Math.abs(x1 - x0) > Math.abs(z1 - z0) ? 0 : 1;
            BlockPos edge = ground(level, x + sx, z + 1 - sx, height, 1);
            if (edge != null) out.add(edge);
        }
        return List.copyOf(out);
    }

    private static int nearest(Seg path, double x, double z) {
        int result = 0;
        double best = Double.MAX_VALUE;
        for (int i = 0; i < path.xs.length; i++) {
            double dist = HiddenForests.sq(x - path.xs[i]) + HiddenForests.sq(z - path.zs[i]);
            if (dist < best) {
                best = dist;
                result = i;
            }
        }
        return result;
    }

    static BlockPos ground(ServerLevel level, int x, int z, int nearY, int range) {
        BlockPos.MutableBlockPos check = new BlockPos.MutableBlockPos(x, nearY, z);
        if (!level.isLoaded(check)) return null;
        for (int offset = range; offset >= -range; offset--) {
            BlockPos pos = check.setY(nearY + offset);
            BlockState ground = level.getBlockState(pos);
            BlockState above = level.getBlockState(pos.above());
            if ((ForestFeatures.soil(ground) || ground.is(Blocks.DIRT_PATH)) && above.getFluidState().isEmpty()
                    && (above.isAir() || above.canBeReplaced()) && level.getBlockState(pos.above(2)).getCollisionShape(level, pos.above(2)).isEmpty())
                return pos.immutable();
        }
        return null;
    }

    private static boolean canChange(ServerLevel level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        if (!(above.isAir() || above.canBeReplaced()) || !above.getFluidState().isEmpty() || ForestEdits.edited(pos)) return false;
        for (ServerPlayer viewer : level.players()) {
            if (viewer.isSpectator() || viewer.distanceToSqr(Vec3.atCenterOf(pos)) > 56 * 56) continue;
            if (!Deception.unseen(viewer, pos, Deception.fogFor(viewer))
                    && !LisovykEntity.behindTrunk(level, viewer, Vec3.atCenterOf(pos))) return false;
        }
        return true;
    }

    static boolean readMark(ServerPlayer player) {
        Deception.Walker walker = Deception.walker(player);
        if (walker == null || walker.visit == null) return false;
        Visit visit = walker.visit;
        boolean freed = visit.lostUntil > player.serverLevel().getGameTime();
        visit.quietUntil = player.serverLevel().getGameTime() + 1200;
        if (freed) release(player, visit, true);
        visit.lostUntil = 0;
        visit.repeats = 0;
        visit.nextSwitch = visit.quietUntil;
        walker.mapUntil = 0;
        for (BlockPos pos : visit.changes)
            if (player.serverLevel().isLoaded(pos)) ForestEdits.restoreNow(player.serverLevel(), pos);
        visit.changes.clear();
        Deception.clearSpike(player, .55F, 200);
        player.serverLevel().sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, player.getX(), player.getY() + 1, player.getZ(),
                8, 1.2, .5, 1.2, .01);
        return freed;
    }
}
