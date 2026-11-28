package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

final class ForestWildlife {
    private ForestWildlife() {}

    static void tick(ServerPlayer p, HiddenForests.Forest forest, Deception.Walker visit) {
        if (p.isSpectator()) return;
        var level = p.serverLevel();
        long now = level.getGameTime();
        if (now >= visit.nextWildlife) {
            boolean spawned = birds(p);
            visit.nextWildlife = now + (spawned ? 1100 : 240);
            if (!level.isNight() && p.getRandom().nextInt(3) == 0) woodpecker(p);
        }
        if (visit.nextScene == 0) visit.nextScene = now + 600 + p.getRandom().nextInt(900);
        if (now >= visit.nextScene) {
            visit.nextScene = now + 900 + p.getRandom().nextInt(1500);
            if (p.getRandom().nextInt(3) == 0 && !level.isNight() && !level.isRaining()) butterfly(p, forest);
            else if (!bough(p)) visit.nextScene = now + 200;
        }
        if (now >= visit.nextHerd && !level.isNight()
                && (Deception.nearPlace(forest, P_DREAM_GLADE, p, 24) || Deception.nearPlace(forest, P_SAFE_GLADE, p, 24))) {
            visit.nextHerd = now + (herd(p, forest) ? 3600 : 550);
        }
        if (now >= visit.nextSpore && Deception.nearPlace(forest, P_FUNGUS, p, 7)) {
            int[] fungus = forest.trails().place(P_FUNGUS);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                int x = fungus[0] + direction.getStepX() * 3, z = fungus[1] + direction.getStepZ() * 3;
                BlockPos cap = ForestStory.generatedSurface(level, x, z).above();
                if (!cap.closerToCenterThan(p.position(), 1.8) || !level.getBlockState(cap).is(Blocks.BROWN_MUSHROOM)) continue;
                level.sendParticles(ParticleTypes.MYCELIUM, x + .5, cap.getY() + .35, z + .5, 20, .42, .2, .42, .01);
                if (!p.isCreative()) ForestEdits.set(level, cap, Blocks.AIR.defaultBlockState(), 160);
                visit.nextSpore = now + 220;
                break;
            }
        }
    }

    private static boolean herd(ServerPlayer p, HiddenForests.Forest forest) {
        var level = p.serverLevel();
        if (!level.getEntitiesOfClass(WhiteDeerEntity.class, p.getBoundingBox().inflate(52), WhiteDeerEntity::wild).isEmpty())
            return true;
        int[] place = forest.trails().place(Deception.nearPlace(forest, P_DREAM_GLADE, p, 24) ? P_DREAM_GLADE : P_SAFE_GLADE);
        if (place == null || Math.hypot(p.getX() - place[0], p.getZ() - place[1]) < 9) return false;
        var herd = new java.util.ArrayList<WhiteDeerEntity>();
        for (int[] offset : new int[][]{{-4, 1}, {1, 4}, {4, 1}}) {
            BlockPos pos = Apparitions.ground(level, place[0] + offset[0], place[1] + offset[1]);
            if (pos == null) continue;
            WhiteDeerEntity deer = ForestContent.whiteDeer.create(level);
            if (deer == null) continue;
            deer.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, p.getRandom().nextInt(360), 0);
            deer.graze(pos);
            herd.add(deer);
        }
        WhiteDeerEntity.makeHerd(herd, true); // ролі: самець або самиця, самиця, оленя
        herd.removeIf(d -> !level.addFreshEntity(d));
        return !herd.isEmpty();
    }

    private static boolean birds(ServerPlayer p) {
        var level = p.serverLevel();
        if (!level.getEntitiesOfClass(ForestBird.class, p.getBoundingBox().inflate(44)).isEmpty()) return true;
        boolean owl = level.isNight();
        int count = owl ? 1 : 2 + p.getRandom().nextInt(2), found = 0;
        Vec3 face = Deception.horizontalLook(p);
        Vec3 side = new Vec3(-face.z, 0, face.x);
        for (int i = 0; i < 26 && found < count; i++) {
            Vec3 at = p.position().add(face.scale(8 + p.getRandom().nextInt(14))).add(side.scale(p.getRandom().nextInt(22) - 11));
            int x = (int)Math.floor(at.x), z = (int)Math.floor(at.z);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            BlockPos perch = new BlockPos(x, y, z);
            var footing = level.getBlockState(perch.below());
            if (y - p.getY() < 4 || y - p.getY() > 18 || !level.getBlockState(perch).isAir()
                    || !footing.is(BlockTags.LOGS) && !footing.is(BlockTags.LEAVES)) continue;
            if (!level.getEntitiesOfClass(ForestBird.class, new net.minecraft.world.phys.AABB(perch).inflate(2)).isEmpty()) continue;
            ForestBird bird = ForestContent.bird.create(level);
            if (bird == null) continue;
            bird.owl(owl);
            bird.moveTo(x + .5, y, z + .5, p.getRandom().nextInt(360), 0);
            if (level.addFreshEntity(bird)) found++;
        }
        return found > 0;
    }

    private static void woodpecker(ServerPlayer p) {
        var level = p.serverLevel();
        BlockPos trunk = Apparitions.trunkNear(level, p, 8, 18);
        if (trunk == null) return;
        Vec3 at = Vec3.atCenterOf(trunk.above(2));
        BlockState bark = level.getBlockState(trunk);
        // стукіт видно: з кори летять тріски (сам птах за стовбуром, з того боку, де гравця нема)
        Vec3 away = at.subtract(p.getEyePosition()).multiply(1, 0, 1).normalize().scale(.55);
        for (int j = 0; j < 5; j++)
            Deception.schedule(p, j * 4, () -> {
                if (p.serverLevel() != level || p.distanceToSqr(at) > 28 * 28) return;
                Deception.play(level, at, SoundEvents.WOOD_HIT, .52F, 1.24F);
                if (bark.is(BlockTags.LOGS))
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, bark), at.x + away.x, at.y, at.z + away.z, 3, .08, .08, .08, .06);
            });
    }

    // ------------------------------------------------------------------ метелик-провідник

    /** Метелик виринає перед гравцем і летить до найближчої галявини чи виходу; відстав гравець — пурхає на місці й чекає. */
    private static void butterfly(ServerPlayer p, HiddenForests.Forest forest) {
        var level = p.serverLevel();
        int[] target = null;
        double best = 150;
        for (int id : new int[]{P_SAFE_GLADE, P_REST_GLADE, P_ENTRANCE}) {
            int[] place = forest.trails().place(id);
            if (place == null) continue;
            double d = Math.hypot(p.getX() - place[0], p.getZ() - place[1]);
            if (d > 14 && d < best) {
                best = d;
                target = place;
            }
        }
        if (target == null) return;
        Vec3 start = p.getEyePosition().add(Deception.horizontalLook(p).scale(3)).add(0, -.2, 0);
        float[][] colors = {{.95F, .88F, .32F}, {.96F, .94F, .88F}, {.5F, .66F, .92F}, {.92F, .55F, .22F}};
        float[] c = colors[p.getRandom().nextInt(colors.length)];
        fly(p, level, start, new Vec3(target[0] + .5, 0, target[1] + .5), 0, 0, new DustParticleOptions(new Vector3f(c[0], c[1], c[2]), .55F));
    }

    private static void fly(ServerPlayer p, ServerLevel level, Vec3 at, Vec3 goal, int step, int waited, DustParticleOptions dust) {
        if (step > 1200 || waited > 300 || p.isRemoved() || p.serverLevel() != level || at.distanceToSqr(p.position()) > 48 * 48) return;
        Vec3 flat = new Vec3(goal.x - at.x, 0, goal.z - at.z);
        if (flat.lengthSqr() < 9) {
            level.sendParticles(dust, at.x, at.y, at.z, 6, .3, .3, .3, 0);
            return;
        }
        Vec3 dir = flat.normalize(), side = new Vec3(-dir.z, 0, dir.x);
        Vec3 next;
        int wait = waited;
        if (at.distanceTo(p.position()) < 7) {
            wait = 0;
            next = at.add(dir.scale(.3)).add(side.scale(Math.sin(step * .31) * .09));
            BlockPos g = Apparitions.ground(level, next.x, next.z);
            double want = g == null ? at.y : g.getY() + 1.5 + Math.sin(step * .17) * .35;
            double y = at.y + (want - at.y) * .15;
            if (!level.getBlockState(BlockPos.containing(next.x, y, next.z)).isAir()) y = at.y + .25;
            next = new Vec3(next.x, y, next.z);
        } else {
            wait++;
            next = at.add(Math.sin(step * .5) * .06, Math.sin(step * .23) * .04, Math.cos(step * .45) * .06);
        }
        // два крильця, що змахують
        double flap = step % 4 < 2 ? .13 : .04, lift = flap > .1 ? .03 : 0;
        level.sendParticles(dust, next.x + side.x * flap, next.y + lift, next.z + side.z * flap, 1, 0, 0, 0, 0);
        level.sendParticles(dust, next.x - side.x * flap, next.y + lift, next.z - side.z * flap, 1, 0, 0, 0, 0);
        Vec3 n = next;
        int s = step + 1, w = wait;
        Deception.schedule(p, 2, () -> fly(p, level, n, goal, s, w, dust));
    }

    // ------------------------------------------------------------------ гілка, що сама опускається

    /** Край крони над стежкою повільно схиляється донизу, ніби хтось пройшов під нею, — і за мить підводиться. */
    private static boolean bough(ServerPlayer p) {
        var level = p.serverLevel();
        Vec3 face = Deception.horizontalLook(p), side = new Vec3(-face.z, 0, face.x);
        for (int k = 0; k < 24; k++) {
            Vec3 at = p.position().add(face.scale(6 + p.getRandom().nextInt(9))).add(side.scale(p.getRandom().nextInt(11) - 5));
            int x = (int) Math.floor(at.x), z = (int) Math.floor(at.z);
            for (int y = p.getBlockY() + 3; y <= p.getBlockY() + 8; y++) {
                BlockPos leaf = new BlockPos(x, y, z);
                if (!edge(level, leaf)) continue;
                List<BlockPos> branch = new ArrayList<>();
                branch.add(leaf);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos n = leaf.relative(d);
                    if (branch.size() < 4 && edge(level, n)) branch.add(n);
                }
                if (branch.size() < 2) continue;
                List<BlockState> was = new ArrayList<>();
                for (BlockPos b : branch) was.add(level.getBlockState(b));
                for (int i = 0; i < branch.size(); i++) {
                    BlockState moved = was.get(i).hasProperty(LeavesBlock.PERSISTENT) ? was.get(i).setValue(LeavesBlock.PERSISTENT, true) : was.get(i);
                    level.setBlock(branch.get(i).below(), moved, 2);
                    level.setBlock(branch.get(i), Blocks.AIR.defaultBlockState(), 2);
                    level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was.get(i)), branch.get(i).getX() + .5, y, branch.get(i).getZ() + .5,
                            4, .4, .2, .4, .02);
                }
                Deception.play(level, Vec3.atCenterOf(leaf), ForestContent.rustle, 1F, .8F);
                Deception.schedule(p, 50 + p.getRandom().nextInt(30), () -> {
                    for (int i = 0; i < branch.size(); i++) {
                        BlockPos b = branch.get(i);
                        if (!level.getBlockState(b.below()).is(was.get(i).getBlock()) || !level.getBlockState(b).isAir()) continue;
                        level.setBlock(b.below(), Blocks.AIR.defaultBlockState(), 2);
                        level.setBlock(b, was.get(i), 2);
                    }
                    Deception.play(level, Vec3.atCenterOf(leaf), ForestContent.rustle, .8F, 1F);
                });
                return true;
            }
        }
        return false;
    }

    /** Нижній край крони: листя з порожнечею під собою, якого ліс зараз не змінює. */
    private static boolean edge(ServerLevel level, BlockPos leaf) {
        return level.getBlockState(leaf).is(BlockTags.LEAVES) && level.getBlockState(leaf.below()).isAir() && level.getBlockState(leaf.below(2)).isAir()
                && !ForestEdits.edited(leaf) && !ForestEdits.edited(leaf.below());
    }


    static void startle(ServerLevel level, Vec3 at) {
        for (ForestBird bird : level.getEntitiesOfClass(ForestBird.class, net.minecraft.world.phys.AABB.ofSize(at, 32, 34, 32)))
            bird.takeFlight(at);
    }
}
