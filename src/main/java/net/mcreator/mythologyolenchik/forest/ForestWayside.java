package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.mcreator.mythologyolenchik.forest.ForestBuild.*;
import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

/**
 * Дрібниці пущі обабіч стежок — між великими місцями, щоб дорога від брами до серця не була порожньою:
 * дерево зі стрічками, бортне дерево, мурашник, купа каменів зі свічкою, криничка, кістки, курінь мисливця,
 * повалена колода з грибами. Ставляться за сідом стежки кожні ~30 блоків, збоку, далеко від великих місць.
 */
final class ForestWayside {
    private ForestWayside() {}

    static void decorate(ForestSites.Sink s, HiddenForests.Forest f) {
        for (Seg seg : f.trails().segs) {
            if (seg.maxX + 8 < s.x0 || seg.minX - 8 > s.x0 + 15 || seg.maxZ + 8 < s.z0 || seg.minZ - 8 > s.z0 + 15) continue;
            double walked = 0, next = 14 + Math.floorMod(seg.id * 7, 11);
            for (int i = 0; i + 1 < seg.xs.length; i++) {
                double dx = seg.xs[i + 1] - seg.xs[i], dz = seg.zs[i + 1] - seg.zs[i], span = Math.hypot(dx, dz);
                if (span < 1e-3) continue;
                while (walked + span >= next) {
                    double t = (next - walked) / span;
                    int px = seg.xs[i] + (int) Math.round(dx * t), pz = seg.zs[i] + (int) Math.round(dz * t);
                    int stop = (int) next;
                    next += 26 + roll(px, seg.id, pz, 12);
                    if (roll(px, 7, pz, 5) == 0) continue; // інколи — нічого, щоб ритм не був рівним
                    Direction heading = Direction.getNearest(dx, 0, dz);
                    Direction side = roll(px, stop, pz, 2) == 0 ? heading.getClockWise() : heading.getCounterClockWise();
                    int off = seg.width / 2 + 3 + roll(pz, stop, px, 2);
                    int x = px + side.getStepX() * off, z = pz + side.getStepZ() * off;
                    if (!s.touches(x, z, 3) || nearSite(f, x, z)) continue;
                    if (!s.contains(x, z) || !dry(s, x, z) || !s.dry(x, z, 2, 2)) continue;
                    place(s, f, x, s.ground(x, z), z, side.getOpposite(), (int) Math.floorMod(HiddenForests.mix(f.key ^ (x * 31L + z)), 8L));
                }
                walked += span;
            }
        }
    }

    private static boolean nearSite(HiddenForests.Forest f, int x, int z) {
        for (int[] site : f.trails().places)
            if (Math.hypot(x - site[0], z - site[1]) < ForestSites.radius(site[2]) + 6) return true;
        return false;
    }

    private static void place(ForestSites.Sink s, HiddenForests.Forest f, int x, int y, int z, Direction toTrail, int kind) {
        Direction across = toTrail.getClockWise();
        switch (kind) {
            case 0 -> { // дерево з пов'язаними стрічками — так дякують за дорогу
                for (int h = 1; h <= 6; h++) s.state(x, y + h, z, h <= 2 ? bark(BIRCH) : log(BIRCH, Direction.Axis.Y));
                blob(s, x, y + 7, z, 2, leaf(BIRCH));
                s.ribbon(x + toTrail.getStepX(), y + 3, z + toTrail.getStepZ(), toTrail);
                s.ribbon(x + across.getStepX(), y + 4, z + across.getStepZ(), across);
                soft(s, x + toTrail.getStepX() * 2, s.ground(x + toTrail.getStepX() * 2, z + toTrail.getStepZ() * 2) + 1,
                        z + toTrail.getStepZ() * 2, Blocks.CORNFLOWER.defaultBlockState());
            }
            case 1 -> { // бортне дерево: старий дуб із вирізаною бортю й льотком
                for (int h = 1; h <= 9; h++) s.state(x, y + h, z, h <= 3 ? bark(OAK) : log(OAK, Direction.Axis.Y));
                s.state(x + toTrail.getStepX(), y + 4, z + toTrail.getStepZ(), facing(Blocks.BEE_NEST, toTrail));
                s.state(x + across.getStepX(), y + 6, z + across.getStepZ(), log(OAK, across.getAxis()));
                blob(s, x, y + 10, z, 3, leaf(OAK));
                // зарубки-сходинки для бортника
                for (int h = 1; h <= 3; h++) charm(s, x, y + h, z, toTrail, 3);
            }
            case 2 -> { // мурашник: горбик із хвої й землі біля пня
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++) {
                        if (!dry(s, x + dx, z + dz)) continue;
                        int g = s.ground(x + dx, z + dz);
                        s.block(x + dx, g + 1, z + dz, dx == 0 && dz == 0 ? Blocks.ROOTED_DIRT : Blocks.PODZOL);
                        if (dx == 0 && dz == 0) s.block(x, g + 2, z, Blocks.COARSE_DIRT);
                    }
                soft(s, x, y + 3, z, Blocks.SPRUCE_BUTTON.defaultBlockState()
                        .setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
                stump(s, x - across.getStepX() * 2, z - across.getStepZ() * 2, SPRUCE, true);
            }
            case 3 -> { // купа каменів-обітниць зі свічкою: кожен прохожий кладе камінь
                s.block(x, y + 1, z, Blocks.MOSSY_COBBLESTONE);
                s.block(x + across.getStepX(), y + 1, z + across.getStepZ(), Blocks.COBBLESTONE);
                s.block(x, y + 2, z, Blocks.MOSSY_COBBLESTONE);
                soft(s, x, y + 3, z, Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, 2));
                soft(s, x - across.getStepX(), s.ground(x - across.getStepX(), z - across.getStepZ()) + 1, z - across.getStepZ(), pebble());
            }
            case 4 -> { // криничка: обкладена каменем вода з корцем
                for (int dx = -1; dx <= 1; dx++)
                    for (int dz = -1; dz <= 1; dz++)
                        s.block(x + dx, y, z + dz, dx == 0 && dz == 0 ? Blocks.WATER : Blocks.MOSSY_COBBLESTONE);
                s.block(x, y - 1, z, Blocks.CLAY);
                for (Direction d : SIDES)
                    soft(s, x + d.getStepX() * 2, s.ground(x + d.getStepX() * 2, z + d.getStepZ() * 2) + 1, z + d.getStepZ() * 2,
                            d == toTrail ? Blocks.FERN.defaultBlockState() : Blocks.MOSS_CARPET.defaultBlockState());
                s.state(x - toTrail.getStepX(), y + 1, z - toTrail.getStepZ(), fence(SPRUCE));
            }
            case 5 -> { // кістки звіра, якого не дограв вовк, і роги на гілці
                s.state(x, y + 1, z, Blocks.BONE_BLOCK.defaultBlockState().setValue(BlockStateProperties.AXIS, across.getAxis()));
                soft(s, x + across.getStepX(), s.ground(x + across.getStepX(), z + across.getStepZ()) + 1, z + across.getStepZ(),
                        Blocks.DEAD_BUSH.defaultBlockState());
                dead(s, x - toTrail.getStepX() * 2, z - toTrail.getStepZ() * 2, SPRUCE, 5);
            }
            case 6 -> { // курінь мисливця: жердини навскіс, укриті ялиною
                for (int k = -1; k <= 1; k++) {
                    int wx = x + across.getStepX() * k, wz = z + across.getStepZ() * k;
                    s.state(wx, y + 1, wz, fence(SPRUCE));
                    s.state(wx - toTrail.getStepX(), y + 1, wz - toTrail.getStepZ(), fence(SPRUCE));
                    s.state(wx - toTrail.getStepX(), y + 2, wz - toTrail.getStepZ(), slab(SPRUCE, false));
                    s.state(wx, y + 2, wz, leaf(SPRUCE));
                }
                s.state(x + toTrail.getStepX(), y + 1, z + toTrail.getStepZ(), Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
            }
            default -> fallen(s, x, z, across, 5, f.master ? DARK : OAK);
        }
    }
}
