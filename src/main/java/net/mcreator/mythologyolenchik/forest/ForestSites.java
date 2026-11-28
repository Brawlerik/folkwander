package net.mcreator.mythologyolenchik.forest;

import com.mojang.serialization.Codec;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.pottery.PotteryContent;
import net.mcreator.mythologyolenchik.forest.ForestBuild.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.placement.PlacementContext;
import net.minecraft.world.level.levelgen.placement.PlacementFilter;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;
import static net.mcreator.mythologyolenchik.forest.ForestBuild.*;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestSites {
    private static final String TRAP = "ForestBasket";
    private static final Map<UUID, Basket> OPEN_BASKETS = new HashMap<>();
    private record Basket(BarrelBlockEntity barrel, long forest, int count) {}
    private ForestSites() {}

    static int radius(int site) {
        return switch (site) {
            case P_ENTRANCE -> 13;
            case P_VILLAGE -> 28;
            case P_SIGN -> 7;
            case P_HEART -> 31;
            case P_HAMLET, P_SAFE_GLADE -> 16;
            case P_RUINS, P_REST_GLADE, P_GATE -> 10;
            default -> site >= P_FACES ? HiddenForests.Trails.landmarkRadius(site) : 4;
        };
    }

    public static final class NotInSite extends PlacementFilter {
        public static final Codec<NotInSite> CODEC = Codec.unit(new NotInSite());

        @Override protected boolean shouldPlace(PlacementContext context, RandomSource random, BlockPos pos) {
            HiddenForests layout = HiddenForests.get();
            if (layout == null) return true;
            var forest = layout.nearest(pos.getX(), pos.getZ(), Math.max(560, layout.masterRadius * 3 / 2), true);
            if (forest == null) return true;
            for (int[] site : forest.trails().places)
                if (Math.hypot(pos.getX() - site[0], pos.getZ() - site[1]) < radius(site[2]) + 3) return false;
            return true;
        }

        @Override public PlacementModifierType<?> type() { return ForestContent.notInSite; }
    }

    public static final class Sites extends Feature<NoneFeatureConfiguration> {
        public Sites() { super(NoneFeatureConfiguration.CODEC); }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
            HiddenForests layout = HiddenForests.get();
            if (layout == null || layout.seed != ctx.level().getSeed()) return false;
            Sink sink = new Sink(ctx);
            var forest = layout.nearest(sink.x0 + 8, sink.z0 + 8, Math.max(560, layout.masterRadius * 3 / 2), true);
            if (forest == null || forest.norm(sink.x0 + 8, sink.z0 + 8) > 1.32) return false;
            for (int[] site : forest.trails().places) {
                int r = radius(site[2]);
                if (sink.touches(site[0], site[1], r))
                    build(sink, forest, site);
            }
            for (Seg seg : forest.trails().segs)
                if (seg.parent >= 0 && (seg.kind == FORK || seg.kind == LOOP)) postPair(sink, forest, seg);
            if (!forest.master) basket(sink, forest);
            else ForestWayside.decorate(sink, forest);
            return sink.changed;
        }
    }

    public static final class Forester extends Feature<NoneFeatureConfiguration> {
        public Forester() { super(NoneFeatureConfiguration.CODEC); }

        @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
            Sink sink = new Sink(ctx);
            int x = sink.x0 + 7, z = sink.z0 + 7;
            // одна хата на район 512×512 блоків (і то не завжди): район обирає свій чанк за сідом
            int rx = Math.floorDiv(sink.x0, 512), rz = Math.floorDiv(sink.z0, 512);
            long h = sink.world.getSeed() ^ (rx * 341873128712L + rz * 132897987541L) ^ 0x6F72657374L;
            h = (h ^ (h >>> 31)) * 0x9E3779B97F4A7C15L;
            h ^= h >>> 29;
            if (Math.floorMod(h, 3L) == 0) return false;
            int cx = (int) Math.floorMod(h >>> 8, 32L), cz = (int) Math.floorMod(h >>> 16, 32L);
            if (Math.floorMod(sink.x0 >> 4, 32) != cx || Math.floorMod(sink.z0 >> 4, 32) != cz) return false;
            if (ForestClimate.isForest(sink.world.getBiome(new BlockPos(x, sink.world.getSeaLevel(), z)))) return false;
            int y = sink.ground(x, z);
            if (HiddenForests.reservesRoad(sink.world.getSeed(), x, z, 14) || !sink.dry(x, z, 5, 4)) return false;
            house(sink, x, y, z, 3, -1);
            net.mcreator.mythologyolenchik.settlement.MapMarks.note(net.mcreator.mythologyolenchik.settlement.MapMarks.FORESTER, x, z);
            sink.actor(x + 1, sink.ground(x + 1, z + 5) + 1, z + 5, LisovykEntity.R_FORESTER, LisovykModel.LOOK_HUNTER, 0, null, "forester", 0);
            return sink.changed;
        }
    }

    static final class Sink {
        final FeaturePlaceContext<NoneFeatureConfiguration> ctx;
        final WorldGenLevel world;
        final int x0, z0;
        boolean changed;

        Sink(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
            this.ctx = ctx;
            world = ctx.level();
            x0 = ctx.origin().getX() & ~15;
            z0 = ctx.origin().getZ() & ~15;
        }

        boolean contains(int x, int z) { return x >= x0 && x <= x0 + 15 && z >= z0 && z <= z0 + 15; }
        boolean touches(int x, int z, int r) { return x + r >= x0 && x - r <= x0 + 15 && z + r >= z0 && z - r <= z0 + 15; }

        int ground(int x, int z) {
            return ctx.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, world,
                    world.getLevel().getChunkSource().randomState()) - 1;
        }

        int solidGround(int x, int z) {
            return ctx.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, world,
                    world.getLevel().getChunkSource().randomState()) - 1;
        }

        boolean dry(int x, int z, int radius, int relief) {
            int low = ground(x, z), high = low;
            for (int dx = -radius; dx <= radius; dx++)
                for (int dz = -radius; dz <= radius; dz++) {
                    if (dx * dx + dz * dz > radius * radius) continue;
                    int surface = ground(x + dx, z + dz);
                    if (solidGround(x + dx, z + dz) != surface) return false;
                    low = Math.min(low, surface);
                    high = Math.max(high, surface);
                    if (high - low > relief) return false;
                }
            return true;
        }

        void block(int x, int y, int z, Block block) { state(x, y, z, block.defaultBlockState()); }

        void state(int x, int y, int z, BlockState state) {
            if (contains(x, z) && y >= world.getMinBuildHeight() && y < world.getMaxBuildHeight()) {
                world.setBlock(new BlockPos(x, y, z), state, 2);
                changed = true;
            }
        }

        void floor(int x, int y, int z, Block fill, int headroom) {
            if (!contains(x, z)) return;
            int base = Math.min(y, solidGround(x, z));
            for (int h = y - 1; h > Math.max(base, y - 24); h--)
                block(x, h, z, fill);
            for (int h = 1; h <= headroom; h++)
                block(x, y + h, z, Blocks.AIR);
        }

        void ribbon(int x, int y, int z, Direction facing) {
            state(x, y, z, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
        }

        void sign(int x, int y, int z, Direction facing, String key) {
            if (!contains(x, z)) return;
            state(x, y, z, Blocks.SPRUCE_WALL_SIGN.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, facing));
            if (world.getBlockEntity(new BlockPos(x, y, z)) instanceof SignBlockEntity sign)
                writeSign(sign, Component.translatable("forest.mythology_olenchik.sign." + key));
        }

        void actor(int x, int y, int z, int role, int look, int variant, HiddenForests.Forest forest, String site, float scale) {
            if (!contains(x, z)) return;
            LisovykEntity npc = ForestContent.lisovyk.create(world.getLevel());
            if (npc == null) return;
            npc.moveTo(x + .5, y, z + .5, 0, 0);
            npc.setRole(role);
            npc.setLook(look);
            npc.variant = variant;
            npc.site = site;
            npc.anchor = new BlockPos(x, y, z);
            if (forest != null) npc.forestKey = forest.key;
            if (scale > 0) npc.setSize(scale);
            if (role == LisovykEntity.R_CRAFTER)
                npc.setCustomName(Component.translatable("forest.mythology_olenchik.crafter." + variant));
            world.addFreshEntity(npc);
            changed = true;
        }
    }

    private static void writeSign(SignBlockEntity sign, Component message) {
        writeLines(sign, message);
    }

    /** Рядки починаючи з другого (як у старих табличках); обидва боки однакові — підвісну табличку видно з двох боків. */
    static void writeLines(SignBlockEntity sign, Component... lines) {
        SignText front = sign.getFrontText();
        for (int i = 0; i < lines.length && i < 3; i++) front = front.setMessage(i + 1, lines[i]);
        if (sign.hasLevel()) {
            sign.setText(front, true);
            sign.setText(front, false);
            return;
        }

        // The structure is still in a proto-chunk. Loading its saved text avoids a live-level block update.
        SignText.DIRECT_CODEC.encodeStart(NbtOps.INSTANCE, front).result().ifPresent(encoded -> {
            CompoundTag data = sign.saveWithoutMetadata();
            data.put("front_text", encoded);
            data.put("back_text", encoded.copy());
            sign.load(data);
        });
    }

    private static void build(Sink s, HiddenForests.Forest f, int[] site) {
        int x = site[0], z = site[1], y = s.ground(x, z);
        int look = Apparitions.lookFor(f);
        switch (site[2]) {
            case P_ENTRANCE -> entrance(s, f, x, z);
            case P_REST_GLADE, P_SAFE_GLADE -> {
                if (s.solidGround(x, z) != y) break;
                glade(s, f, x, y, z, site[2] == P_SAFE_GLADE);
                int seatY = s.ground(x, z - 2) + 1;
                for (int i = -2; i <= 2; i++) {
                    s.floor(x + i, seatY - 1, z - 2, Blocks.ROOTED_DIRT, 3);
                    s.block(x + i, seatY - 1, z - 2, Blocks.GRASS_BLOCK);
                    s.state(x + i, seatY, z - 2,
                            Blocks.SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.X));
                }
                // колода-лава: по краях пеньки-підлокітники, перед нею витоптано
                for (int i : new int[]{-3, 3})
                    if (s.contains(x + i, z - 2) && s.solidGround(x + i, z - 2) == seatY - 1) {
                        s.state(x + i, seatY, z - 2, log(SPRUCE, Direction.Axis.Y));
                        soft(s, x + i, seatY + 1, z - 2, Blocks.MOSS_CARPET.defaultBlockState());
                    }
                if (s.solidGround(x, z - 2) == seatY - 1)
                    s.actor(x, seatY + 1, z - 2, LisovykEntity.R_REST, look, 0, f, "rest", 0);
                if (site[2] == P_SAFE_GLADE && s.dry(x - 6, z + 3, 4, 5))
                    spring(s, x - 6, s.ground(x - 6, z + 3) - 1, z + 3);
                cover(s, x, z, site[2] == P_SAFE_GLADE ? 12 : 8, 26, COVER_MEADOW, 3);
            }
            case P_SIGN -> boundary(s, f, x, y, z);
            case P_LANDMARK -> landmark(s, f, x, y, z);
            case P_GATE -> gate(s, f, x, y, z);
            case P_VILLAGE -> village(s, f, x, y, z);
            case P_HAMLET -> hamlet(s, f, x, y, z);
            case P_RUINS -> ruins(s, x, y, z);
            case P_HEART -> heart(s, f, x, y, z);
            case P_FACES, P_FUNGUS, P_HOLLOW, P_BOG, P_STONE, P_SHELTER, P_HERBALIST, P_ASSEMBLY ->
                    ForestScenery.build(s, f, x, z, site[2]);
            case P_RAVINE, P_LABYRINTH, P_BOWED, P_REFLECTION, P_HOLLOW_TOWER, P_OLD_HAMLET, P_COVENANT,
                    P_WATCHPOST, P_OLD_CAMP, P_ROOT_HIDE -> ForestLandmarks.build(s, f, x, z, site[2]);
            case P_ARENA -> ForestLandmarks.arena(s, x, y, z);
            case P_HUNT_CAMP, P_DREAM_GLADE, P_CURSED, P_ROOT_NEST, P_WRECK, P_FLOODED_HUT, P_HEARTH,
                    P_WEIR, P_CELLAR, P_EXILE, P_HOLLOW_CHAIN -> ForestStructures.build(s, f, x, z, site[2]);
            case P_SIGN_GLADE, P_WARDEN_HOME, P_CACHE_TREE -> ForestOutposts.build(s, f, x, z, site[2]);
        }
    }

    private static void pool(Sink s, int x, int y, int z, int r) {
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++) {
                double d = Math.hypot(dx, dz);
                if (d >= r + .5) continue;
                s.block(x + dx, y - 1, z + dz, Blocks.CLAY);
                s.block(x + dx, y, z + dz, d < r - .35 ? Blocks.WATER : Blocks.MOSS_BLOCK);
                s.block(x + dx, y + 1, z + dz, d < r - .35 && (dx + dz) % 3 == 0 ? Blocks.LILY_PAD : Blocks.AIR);
            }
    }

    static int symbol(HiddenForests.Forest f, Seg seg) { return (int) (HiddenForests.mix(f.key ^ seg.id) & 3); }


    private static void postPair(Sink s, HiddenForests.Forest f, Seg fork) {
        int x0 = fork.xs[0], z0 = fork.zs[0];
        if (!s.touches(x0, z0, 19)) return;
        if (fork.parent < 0) return;
        Seg real = f.trails().segs.get(fork.parent);
        int i = 0;
        while (i + 1 < real.xs.length && (real.xs[i] != x0 || real.zs[i] != z0)) i++;
        if (i == real.xs.length - 1 && (real.xs[i] != x0 || real.zs[i] != z0)) return;
        Vec2 next = stepAlong(real, i, 6);
        Vec2 after = stepAlong(real, i, 11);
        if (next == null || after == null) return;
        Direction heading = Direction.getNearest(next.x - x0, 0, next.z - z0);
        Direction side = heading.getClockWise();
        int sigil = symbol(f, fork);
        for (int offset : new int[]{-3, 3}) {
            int x = next.x + side.getStepX() * offset, z = next.z + side.getStepZ() * offset;
            Direction face = heading.getOpposite();
            if (!s.contains(x, z) && !s.contains(x + face.getStepX(), z + face.getStepZ())) continue;
            int y = s.ground(x, z);
            BlockPos pos = new BlockPos(x, y + 1, z);
            if (s.solidGround(x, z) != y) continue;
            if (s.contains(x, z) && !ForestFeatures.soft(s.world.getBlockState(pos))
                    && !s.world.getBlockState(pos).is(Blocks.MOSSY_COBBLESTONE)) continue;
            s.block(x, y + 1, z, Blocks.MOSSY_COBBLESTONE);
            s.block(x, y + 2, z, offset < 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.SPRUCE_LOG);
            charm(s, x, y + 2, z, face, sigil);
            if (offset > 0) {
                int dx = heading.getStepX(), dz = heading.getStepZ();
                if (s.contains(x + dx, z + dz) && ForestFeatures.soft(s.world.getBlockState(pos.offset(dx, 0, dz))))
                    s.state(x + dx, y + 1, z + dz, Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
            }
        }
        int bx = after.x + side.getStepX() * 4, bz = after.z + side.getStepZ() * 4;
        int ground = s.ground(bx, bz);
        for (int h = 1; h <= 4; h++)
            if (s.contains(bx, bz) && ForestFeatures.soft(s.world.getBlockState(new BlockPos(bx, ground + h, bz))))
                s.block(bx, ground + h, bz, Blocks.BIRCH_LOG);
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (s.contains(bx + dx, bz + dz)
                        && ForestFeatures.soft(s.world.getBlockState(new BlockPos(bx + dx, ground + 5, bz + dz))))
                    s.state(bx + dx, ground + 5, bz + dz, Blocks.BIRCH_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
    }

    private record Vec2(int x, int z) {}

    private static Vec2 stepAlong(Seg seg, int from, int distance) {
        for (int i = from; i + 1 < seg.xs.length; i++) {
            double dx = seg.xs[i + 1] - seg.xs[i], dz = seg.zs[i + 1] - seg.zs[i];
            double span = Math.hypot(dx, dz);
            if (span >= distance)
                return new Vec2(seg.xs[i] + (int)Math.round(dx * distance / span), seg.zs[i] + (int)Math.round(dz * distance / span));
            distance -= (int)span;
        }
        return null;
    }

    private static Direction gateSide(HiddenForests.Forest f, int x, int z) {
        return Direction.getNearest(f.cx - x, 0, f.cz - z).getClockWise();
    }

    private static void gate(Sink s, HiddenForests.Forest f, int x, int y, int z) {
        Direction side = gateSide(f, x, z), in = side.getCounterClockWise(), out = in.getOpposite();
        int sx = side.getStepX(), sz = side.getStepZ(), ix = in.getStepX(), iz = in.getStepZ();
        Direction.Axis along = side.getAxis();
        // поріг і завіса з коріння (openGate прибирає коріння на k=-2..2, h=1..4)
        for (int k = -4; k <= 4; k++) {
            int ax = x + sx * k, az = z + sz * k;
            s.floor(ax, y, az, Blocks.ROOTED_DIRT, 9);
            s.block(ax, y, az, Blocks.DIRT_PATH);
            if (Math.abs(k) <= 2) {
                for (int h = 1; h <= 4; h++) s.block(ax, y + h, az, h == 4 ? Blocks.HANGING_ROOTS : Blocks.MANGROVE_ROOTS);
                s.state(ax, y + 5, az, log(DARK, along));
            }
        }
        // одвірки — два старі темні дуби 2×2, що схилились один до одного
        for (int sgn : new int[]{-1, 1}) {
            for (int k = 3; k <= 4; k++)
                for (int t = 0; t <= 1; t++) {
                    int px = x + sx * k * sgn + ix * t, pz = z + sz * k * sgn + iz * t;
                    if (t == 1) s.floor(px, y, pz, Blocks.ROOTED_DIRT, 0);
                    int top = 7 + (k == 4 ? 0 : 1);
                    for (int h = 1; h <= top; h++) s.state(px, y + h, pz, bark(DARK));
                }
            for (int h = 6; h <= 7; h++) {
                int lx = x + sx * (h == 6 ? 3 : 2) * sgn, lz = z + sz * (h == 6 ? 3 : 2) * sgn;
                s.state(lx, y + h, lz, log(DARK, along));
                s.state(lx + ix, y + h, lz + iz, log(DARK, along));
            }
            // коріння розповзається від стовбура
            for (int k = 5; k <= 6; k++)
                for (int t = -1; t <= 2; t++) {
                    int rx = x + sx * k * sgn + ix * t, rz = z + sz * k * sgn + iz * t;
                    if (!dry(s, rx, rz) || (k == 6 && (t == -1 || t == 2))) continue;
                    s.state(rx, s.ground(rx, rz) + (k == 5 && t >= 0 && t <= 1 ? 1 : 0), rz, log(DARK, along));
                }
            for (int t : new int[]{-1, 2}) {
                int rx = x + sx * 4 * sgn + ix * t, rz = z + sz * 4 * sgn + iz * t;
                if (dry(s, rx, rz)) s.state(rx, s.ground(rx, rz) + 1, rz, log(DARK, in.getAxis()));
            }
            // хащі обабіч брами — коріння й листя, щоб її не обійти просто так
            for (int k = 7; k <= 10; k++)
                for (int t = -1; t <= 1; t++) {
                    int hx = x + sx * k * sgn + ix * t, hz = z + sz * k * sgn + iz * t;
                    if (!dry(s, hx, hz) || (t != 0 && roll(hx, 2, hz, 3) == 0)) continue;
                    int g = s.ground(hx, hz), top = 4 - (k - 7) / 2 - Math.abs(t);
                    for (int h = 1; h <= top; h++)
                        s.state(hx, g + h, hz, roll(hx, g + h, hz, 3) == 0 ? leaf(DARK) : Blocks.MANGROVE_ROOTS.defaultBlockState());
                }
            // знаки на зовнішньому боці одвірків
            charm(s, x + sx * 3 * sgn, y + 3, z + sz * 3 * sgn, out, 1);
            charm(s, x + sx * 4 * sgn, y + 2, z + sz * 4 * sgn, out, sgn < 0 ? 0 : 3);
            blob(s, x + sx * 4 * sgn + ix, y + 9, z + sz * 4 * sgn + iz, 3, leaf(DARK));
        }
        blob(s, x + ix, y + 9, z + iz, 3, Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
        // стежка крізь браму
        for (int t = -4; t <= 4; t++)
            for (int k = -1; k <= 1; k++) {
                int px = x + sx * k + ix * t, pz = z + sz * k + iz * t;
                if (t != 0 && soilAt(s, px, s.ground(px, pz), pz) && (Math.abs(t) < 4 || k == 0))
                    s.block(px, s.ground(px, pz), pz, Blocks.DIRT_PATH);
            }
    }

    static void openGate(ServerLevel level, HiddenForests.Forest f, ServerPlayer p) {
        var at = f.trails().place(P_GATE);
        if (at == null || Math.hypot(p.getX() - at[0], p.getZ() - at[1]) > 14) return;
        int y = level.getChunkSource().getGenerator().getBaseHeight(at[0], at[1], Heightmap.Types.WORLD_SURFACE_WG,
                level, level.getChunkSource().randomState()) - 1;
        Direction side = gateSide(f, at[0], at[1]);
        for (int i = -2; i <= 2; i++)
            for (int h = 1; h <= 4; h++) {
                BlockPos pos = new BlockPos(at[0] + side.getStepX() * i, y + h, at[1] + side.getStepZ() * i);
                if (level.isLoaded(pos) && (level.getBlockState(pos).is(Blocks.HANGING_ROOTS) || level.getBlockState(pos).is(Blocks.MANGROVE_ROOTS)))
                    ForestEdits.set(level, pos, Blocks.AIR.defaultBlockState(), 1800);
            }
    }

    static boolean silentCircle(HiddenForests.Forest f, int x, int z) {
        for (int[] at : f.trails().places)
            if ((at[2] == P_RUINS || at[2] == P_REST_GLADE)
                    && (HiddenForests.mix(f.key ^ at[0] ^ at[1]) & 3) < 2
                    && Math.hypot(x - at[0], z - at[1]) <= 8)
                return true;
        return false;
    }

    private static void house(Sink s, int cx, int y, int cz, int r, int trade) {
        for (int x = -r; x <= r; x++)
            for (int z = -r; z <= r; z++) {
                s.floor(cx + x, y, cz + z, Blocks.COBBLESTONE, 8);
                s.block(cx + x, y, cz + z, Blocks.SPRUCE_PLANKS);
                boolean edge = Math.abs(x) == r || Math.abs(z) == r;
                if (edge) for (int h = 1; h <= 3; h++) {
                    boolean corner = Math.abs(x) == r && Math.abs(z) == r;
                    boolean window = Math.abs(z) == r && Math.abs(x) == r - 1 && h == 2;
                    Direction.Axis axis = corner ? Direction.Axis.Y : Math.abs(x) == r ? Direction.Axis.Z : Direction.Axis.X;
                    s.state(cx + x, y + h, cz + z, window ? Blocks.GLASS_PANE.defaultBlockState()
                            : Blocks.STRIPPED_SPRUCE_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, axis));
                }
                if (Math.abs(z) == r)
                    for (int h = 4; h < 4 + r - Math.abs(x); h++)
                        s.block(cx + x, y + h, cz + z, Blocks.SPRUCE_PLANKS);
            }
        for (int x = -r - 1; x <= r + 1; x++)
            for (int z = -r - 1; z <= r + 1; z++) {
                int h = 3 + r + 1 - Math.abs(x);
                var roof = DecorBlocks.SHINGLES_STAIRS.defaultBlockState();
                s.state(cx + x, y + h, cz + z, x == 0 ? DecorBlocks.SHINGLES_SLAB.defaultBlockState()
                        : roof.setValue(StairBlock.FACING, x > 0 ? Direction.WEST : Direction.EAST));
            }
        var door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        s.state(cx, y + 1, cz + r, door);
        s.state(cx, y + 2, cz + r, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        s.block(cx, y, cz + r + 1, Blocks.SPRUCE_PLANKS);
        s.block(cx, y + 3, cz + r + 1, Blocks.SPRUCE_PLANKS);
        s.state(cx, y + 2, cz + r + 1, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
        Block work = switch (trade) {
            case 0 -> Blocks.STONECUTTER;
            case 1 -> Blocks.BARREL;
            case 2 -> PotteryContent.WHEEL;
            case 3 -> Blocks.BEEHIVE;
            case 4 -> Blocks.LOOM;
            case 5 -> Blocks.BREWING_STAND;
            default -> Blocks.CARTOGRAPHY_TABLE;
        };
        s.block(cx - 2, y + 1, cz - 1, Blocks.BARREL);
        s.block(cx + 2, y + 1, cz - 1, work);
        s.block(cx + 2, y + 1, cz - 2, Blocks.OAK_SLAB);
        s.block(cx - 2, y + 1, cz + 1, Blocks.CHEST);
        s.block(cx + 1, y + 1, cz + r + 3, trade == 3 ? Blocks.BEEHIVE : Blocks.FLOWER_POT);
        s.block(cx - 1, y + 1, cz + r + 3, trade == 5 ? Blocks.POTTED_FERN : Blocks.SPRUCE_FENCE);
    }

    // ------------------------------------------------------------------ село майстрів

    /** Садиба майстра i: мазанка фасадом до вулиці. Спільне з ForestResidents (там шукають робочі місця). */
    static Frame craftHome(int[] village, int i, int y) {
        int ax = village[0] + (i % 3 - 1) * 14, az = village[1] + (i < 3 ? -11 : 9);
        return new Frame(ax, y, az, i < 3 ? Direction.SOUTH : Direction.NORTH);
    }

    /** Майстерня праворуч від хати (u > 0), а в середній південній садибі — ліворуч, бо праворуч сельське вогнище. */
    static int craftSide(int i) { return i == 4 ? -1 : 1; }

    static BlockPos craftCell(Frame f, int u, int v) { return new BlockPos(f.wx(u, v), f.y() + 1, f.wz(u, v)); }

    private static void village(Sink s, HiddenForests.Forest f, int x, int y, int z) {
        int[] at = {x, z};
        for (int i = 0; i < 6; i++) {
            int ax = x + (i % 3 - 1) * 14, az = z + (i < 3 ? -11 : 9);
            if (!s.touches(ax, az, 11)) continue;
            Frame home = craftHome(at, i, s.ground(ax, az));
            homestead(s, home, i);
            BlockPos anchor = craftCell(home, 1, 0);
            s.actor(anchor.getX(), anchor.getY(), anchor.getZ(), LisovykEntity.R_CRAFTER, LisovykModel.LOOK_PEASANT, i, f, "crafter", 0);
        }
        well(s, x, y, z);
        int hearth = s.ground(x + 6, z + 3);
        if (hearth == s.solidGround(x + 6, z + 3)) {
            s.block(x + 6, hearth, z + 3, Blocks.COBBLESTONE);
            s.block(x + 6, hearth + 1, z + 3, Blocks.CAMPFIRE);
            for (Direction d : SIDES) {
                int px = x + 6 + d.getStepX() + d.getClockWise().getStepX(), pz = z + 3 + d.getStepZ() + d.getClockWise().getStepZ();
                soft(s, px, s.ground(px, pz) + 1, pz, pebble());
            }
        }
        for (int dx = -18; dx <= 18; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (Math.abs(dx) > 3 && s.contains(x + dx, z + dz)) villagePath(s, x + dx, z + dz);
        for (int dx : new int[]{-14, 0, 14})
            for (int dz = -6; dz < 7; dz++)
                if (dx != 0 || dz < -3 || dz > 3) villagePath(s, x + dx, z + dz);
    }

    /** Мазанка з призьбою, двір із тином, майстерня під піддашшям, город або вулики, дровітня й вишня за хатою. */
    private static void homestead(Sink s, Frame f, int i) {
        int m = craftSide(i), y = f.y();
        // садиба на одному рівні з хатою
        for (int u = -5; u <= 5; u++)
            for (int v = -6; v <= 7; v++) {
                if (Math.abs(u) <= 4 && Math.abs(v) <= 3) continue;
                int wx = f.wx(u, v), wz = f.wz(u, v);
                if (!s.contains(wx, wz)) continue;
                s.floor(wx, y, wz, Blocks.DIRT, 4);
                s.block(wx, y, wz, u == 0 && v >= 4 ? Blocks.DIRT_PATH : roll(wx, 1, wz, 5) == 0 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
            }
        hut(s, f, 3, 2, LIVED, SPRUCE);
        // піддашшя майстерні
        for (int u : new int[]{2 * m, 4 * m}) {
            f.put(s, u, 1, 5, fence(SPRUCE));
            f.put(s, u, 2, 5, fence(SPRUCE));
        }
        for (int u = 2; u <= 4; u++)
            for (int v = 3; v <= 5; v++) f.put(s, u * m, 3, v, slab(SPRUCE, false));
        BlockState work = switch (i) {
            case 0 -> log(OAK, Direction.Axis.Y);                                   // колода-плаха теслі
            case 1 -> Blocks.BARREL.defaultBlockState();                            // бондар
            case 2 -> facing(PotteryContent.WHEEL, f.front());                  // гончар
            case 3 -> net.mcreator.mythologyolenchik.decor.Retired.makitra();                       // пасічник
            case 4 -> facing(DecorBlocks.KROSNA, f.front());                        // ткаля
            default -> facing(DecorBlocks.SUSHYLKA, f.front());                     // травниця
        };
        f.put(s, 3 * m, 1, 4, work);
        BlockState spare = switch (i) {
            case 0 -> log(OAK, f.across().getAxis());
            case 1 -> Blocks.BARREL.defaultBlockState();
            case 2 -> Blocks.CLAY.defaultBlockState();
            case 3 -> net.mcreator.mythologyolenchik.decor.Retired.jug();
            case 4 -> facing(DecorBlocks.PRYADKA, f.front());
            default -> Blocks.BREWING_STAND.defaultBlockState();
        };
        f.put(s, 4 * m, 1, 4, spare);
        if (i == 0) f.put(s, 4 * m, 2, 4, log(OAK, f.across().getAxis()));
        // город або вулики
        if (i != 4)
            for (int u = 2; u <= 4; u++)
                for (int v = 5; v <= 6; v++) {
                    int gu = -u * m;
                    if (i == 3) {
                        f.put(s, gu, 0, v, Blocks.GRASS_BLOCK);
                        if (v == 5 && u != 3) f.put(s, gu, 1, v, facing(DecorBlocks.VULYK, f.front().getOpposite()));
                        else f.put(s, gu, 1, v, roll(f.wx(gu, v), 3, f.wz(gu, v), 2) == 0 ? Blocks.CORNFLOWER : Blocks.OXEYE_DAISY);
                    } else if (i == 5) {
                        f.put(s, gu, 0, v, Blocks.GRASS_BLOCK);
                        Block[] herbs = {Blocks.FERN, Blocks.ALLIUM, Blocks.LILY_OF_THE_VALLEY, Blocks.CORNFLOWER};
                        f.put(s, gu, 1, v, herbs[roll(f.wx(gu, v), 4, f.wz(gu, v), 4)]);
                    } else {
                        f.put(s, gu, 0, v, Blocks.FARMLAND.defaultBlockState().setValue(BlockStateProperties.MOISTURE, 7));
                        Block crop = new Block[]{Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS}[(i + v) % 4];
                        int age = crop == Blocks.BEETROOTS ? 2 + roll(f.wx(gu, v), 5, f.wz(gu, v), 2) : 4 + roll(f.wx(gu, v), 5, f.wz(gu, v), 4);
                        f.put(s, gu, 1, v, crop == Blocks.BEETROOTS ? crop.defaultBlockState().setValue(BlockStateProperties.AGE_3, age)
                                : crop.defaultBlockState().setValue(BlockStateProperties.AGE_7, age));
                    }
                }
        // тин навколо двору, на кілках — глечики
        java.util.Set<Long> tyn = new java.util.HashSet<>();
        for (int u = -5; u <= 5; u++)
            if (u != 0) tyn.add(BlockPos.asLong(f.wx(u, 7), 0, f.wz(u, 7)));
        for (int v = 3; v <= 6; v++) {
            tyn.add(BlockPos.asLong(f.wx(-5, v), 0, f.wz(-5, v)));
            if (i != 4) tyn.add(BlockPos.asLong(f.wx(5, v), 0, f.wz(5, v)));
        }
        if (i == 4) // бік до сільського вогнища лишається відкритим
            for (int u = 3; u <= 5; u++) tyn.remove(BlockPos.asLong(f.wx(u, 7), 0, f.wz(u, 7)));
        for (long p : tyn) {
            int wx = BlockPos.getX(p), wz = BlockPos.getZ(p);
            BlockState post = DecorBlocks.POLE_FENCE.defaultBlockState();
            for (Direction d : SIDES)
                if (tyn.contains(BlockPos.asLong(wx + d.getStepX(), 0, wz + d.getStepZ())))
                    post = post.setValue(switch (d) {
                        case NORTH -> BlockStateProperties.NORTH;
                        case EAST -> BlockStateProperties.EAST;
                        case SOUTH -> BlockStateProperties.SOUTH;
                        default -> BlockStateProperties.WEST;
                    }, true);
            s.state(wx, y + 1, wz, post);
        }
        f.put(s, -3, 2, 7, net.mcreator.mythologyolenchik.decor.Retired.jug());
        if (i != 4) f.put(s, 3 * m, 2, 7, net.mcreator.mythologyolenchik.decor.Retired.makitra());
        // за хатою: дровітня, стіжок, вишня
        for (int u = 1; u <= 3; u++)
            for (int h = 1; h <= (u == 3 ? 1 : 2); h++) f.put(s, u * m, h, -4, log(OAK, f.across().getAxis()));
        f.put(s, -3 * m, 1, -5, facing(DecorBlocks.STIH, f.front()));
        int cu = 4 * m, cv = -5;
        for (int h = 1; h <= 3; h++) f.put(s, cu, h, cv, Blocks.CHERRY_LOG);
        blob(s, f.wx(cu, cv), y + 4, f.wz(cu, cv), 2, Blocks.CHERRY_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
    }

    private static void villagePath(Sink s, int x, int z) {
        if (!s.contains(x, z)) return;
        int ground = s.ground(x, z);
        BlockPos position = new BlockPos(x, ground, z);
        if (!ForestFeatures.soil(s.world.getBlockState(position))) return;
        s.block(x, ground, z, Blocks.DIRT_PATH);
        if (ForestFeatures.soft(s.world.getBlockState(position.above()))) s.block(x, ground + 1, z, Blocks.AIR);
    }

    /** Криниця-зруб на роздоріжжі, поруч журавель і корито. */
    private static void well(Sink s, int x, int y, int z) {
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= 2; dz++) {
                int ax = x + dx, az = z + dz;
                s.floor(ax, y, az, Blocks.COBBLESTONE, 5);
                s.block(ax, y, az, roll(ax, 0, az, 3) == 0 ? Blocks.MOSSY_COBBLESTONE : DecorBlocks.FIELDSTONE);
                if (Math.abs(dx) > 1 || Math.abs(dz) > 1 || dx == 0 && dz == 0) continue;
                boolean corner = Math.abs(dx) == 1 && Math.abs(dz) == 1;
                for (int h = 1; h <= 2; h++)
                    s.state(ax, y + h, az, corner ? log(SPRUCE, Direction.Axis.Y)
                            : h == 1 ? log(SPRUCE, dx == 0 ? Direction.Axis.X : Direction.Axis.Z)
                            : stripped(SPRUCE, dx == 0 ? Direction.Axis.X : Direction.Axis.Z));
            }
        for (int h = -3; h <= 1; h++) s.block(x, y + h, z, h == -3 ? Blocks.CLAY : Blocks.WATER);
        s.block(x, y + 2, z, Blocks.AIR);
        s.state(x + 2, y + 1, z - 2, facing(DecorBlocks.ZHURAVEL, Direction.WEST));
        s.state(x - 2, y + 1, z + 2, facing(DecorBlocks.KORYTO, Direction.EAST));
        s.state(x - 2, y + 1, z - 2, facing(DecorBlocks.BALIA, Direction.SOUTH));
    }

    // ------------------------------------------------------------------ хутір моховиків

    private static final int[][] MOSS_HOMES = {{-7, -4}, {6, -2}, {0, 7}}, MOSS_PATCHES = {{-2, -3}, {7, 4}, {-6, 5}};

    /** Грибна грядка, куди ходить моховик із хатки, біля якої стоїть (anchor = хатка + (0,1,2)). */
    static BlockPos mossPatch(int[] hamlet, BlockPos anchor) {
        for (int i = 0; i < MOSS_HOMES.length; i++)
            if (anchor.getX() == hamlet[0] + MOSS_HOMES[i][0] && anchor.getZ() == hamlet[1] + MOSS_HOMES[i][1] + 2)
                return new BlockPos(hamlet[0] + MOSS_PATCHES[i][0], anchor.getY(), hamlet[1] + MOSS_PATCHES[i][1]);
        return null;
    }

    private static void hamlet(Sink s, HiddenForests.Forest f, int x, int y, int z) {
        // стежинки від хаток до пенька посередині
        for (int[] home : MOSS_HOMES) mossTrail(s, x + home[0], z + home[1] + 4, x, z + 1);
        stump(s, x, z + 1, OAK, true);
        for (int[] patch : MOSS_PATCHES)
            for (int a = -1; a <= 1; a++)
                for (int b = -1; b <= 1; b++) {
                    int px = x + patch[0] + a, pz = z + patch[1] + b;
                    if (!dry(s, px, pz)) continue;
                    int g = s.ground(px, pz);
                    s.block(px, g, pz, (a + b) % 2 == 0 ? Blocks.PODZOL : Blocks.MYCELIUM);
                    if (free(s, px, g + 1, pz) && roll(px, g, pz, 3) > 0)
                        s.block(px, g + 1, pz, roll(px, g + 1, pz, 3) == 0 ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM);
                }
        // великий гриб, під яким моховики ховаються від дощу
        int mx = x + 3, mz = z + 3;
        if (dry(s, mx, mz)) {
            int g = s.ground(mx, mz);
            for (int h = 1; h <= 3; h++) s.block(mx, g + h, mz, Blocks.MUSHROOM_STEM);
            for (int a = -1; a <= 1; a++)
                for (int b = -1; b <= 1; b++) s.block(mx + a, g + 4, mz + b, Blocks.RED_MUSHROOM_BLOCK);
            for (Direction d : SIDES) s.block(mx + d.getStepX() * 2, g + 3, mz + d.getStepZ() * 2, Blocks.RED_MUSHROOM_BLOCK);
        }
        for (int[] site : MOSS_HOMES) {
            int ax = x + site[0], az = z + site[1];
            if (!s.touches(ax, az, 5)) continue;
            int h = s.ground(ax, az);
            for (int a = -3; a <= 3; a++)
                for (int b = -3; b <= 3; b++) {
                    double d = Math.hypot(a, b);
                    if (d > 3.35) continue;
                    s.floor(ax + a, h, az + b, Blocks.ROOTED_DIRT, 5);
                    s.block(ax + a, h, az + b, d < 2.55 && roll(ax + a, h, az + b, 3) == 0 ? Blocks.ROOTED_DIRT : Blocks.MOSS_BLOCK);
                    boolean door = a == 0 && b == 3;
                    int roof = h + (d < 2 ? 4 : d < 3 ? 3 : 2);
                    if (!door) s.block(ax + a, roof, az + b, d < 1.2 ? Blocks.SHROOMLIGHT : DecorBlocks.TURF_ROOF);
                    if (d > 2.55 && !door)
                        for (int k = 1; k <= 2; k++)
                            s.block(ax + a, h + k, az + b, roll(ax + a, h + k, az + b, 4) == 0 ? Blocks.MANGROVE_ROOTS
                                    : k == 1 ? Blocks.ROOTED_DIRT : Blocks.MOSS_BLOCK);
                    // на дерні — папороть і гриби, на маківці — грибна шапка
                    if (d >= 2 && d <= 3 && !door && roll(ax + a, roof, az + b, 4) == 0)
                        soft(s, ax + a, roof + 1, az + b, (roll(ax, roof, az + b, 2) == 0 ? Blocks.FERN : Blocks.BROWN_MUSHROOM).defaultBlockState());
                    if (Math.abs(a) + Math.abs(b) == 1) s.block(ax + a, h + 5, az + b, Blocks.BROWN_MUSHROOM_BLOCK);
                }
            s.block(ax, h + 5, az, Blocks.BROWN_MUSHROOM_BLOCK);
            // вхід: завіса з коріння
            s.block(ax, h + 3, az + 3, Blocks.ROOTED_DIRT);
            s.block(ax, h + 2, az + 3, Blocks.HANGING_ROOTS);
            // нутро: мохове ложе, грибок-світильник, гриб біля порога
            s.block(ax - 1, h + 1, az - 1, Blocks.MOSS_CARPET);
            s.block(ax - 2, h + 1, az, Blocks.MOSS_CARPET);
            s.block(ax - 1, h + 1, az, Blocks.MOSS_CARPET);
            s.block(ax + 1, h + 1, az - 1, Blocks.MUSHROOM_STEM);
            s.block(ax + 1, h + 2, az - 1, Blocks.RED_MUSHROOM);
            s.block(ax + 1, h + 1, az + 1, Blocks.BROWN_MUSHROOM);
            s.block(ax, h + 1, az + 4, Blocks.RED_MUSHROOM);
            s.actor(ax, h + 1, az + 2, LisovykEntity.R_MOKHOVYK, LisovykModel.LOOK_MOKHOVYK, 0, f, "hamlet", .55F);
        }
        cover(s, x, z, 14, 14, COVER_DAMP, 0);
    }

    private static void mossTrail(Sink s, int x0, int z0, int x1, int z1) {
        int n = (int) Math.ceil(Math.hypot(x1 - x0, z1 - z0));
        for (int i = 0; i <= n; i++) {
            int px = x0 + Math.round((x1 - x0) * i / (float) Math.max(1, n)), pz = z0 + Math.round((z1 - z0) * i / (float) Math.max(1, n));
            if (!s.contains(px, pz) || roll(px, 0, pz, 4) == 0) continue;
            int g = s.ground(px, pz);
            if (soilAt(s, px, g, pz)) s.block(px, g, pz, roll(px, 1, pz, 2) == 0 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT);
        }
    }

    // ------------------------------------------------------------------ руїни

    /** Руїни кам'яниці: обвалені стіни, комин, проросле дерево, льох із запискою, рештки бруківки до дверей. */
    private static void ruins(Sink s, int x, int y, int z) {
        for (int a = -5; a <= 5; a++)
            for (int b = -4; b <= 4; b++) {
                int wx = x + a, wz = z + b;
                if (!s.contains(wx, wz)) continue;
                boolean edge = Math.abs(a) == 5 || Math.abs(b) == 4;
                s.floor(wx, y, wz, Blocks.COBBLESTONE, edge ? 0 : 4);
                if (!edge) {
                    int pick = roll(wx, y, wz, 10);
                    s.block(wx, y, wz, pick < 3 ? Blocks.CRACKED_STONE_BRICKS : pick < 5 ? Blocks.MOSSY_STONE_BRICKS
                            : pick < 7 ? Blocks.MOSS_BLOCK : pick < 9 ? Blocks.COARSE_DIRT : Blocks.COBBLESTONE);
                    if (pick >= 5 && pick < 9 && roll(wx, y + 1, wz, 3) == 0) soft(s, wx, y + 1, wz, (pick < 7 ? Blocks.FERN : Blocks.MOSS_CARPET).defaultBlockState());
                    continue;
                }
                s.block(wx, y, wz, Blocks.MOSSY_COBBLESTONE);
                if (a == 0 && b == 4) continue;
                boolean corner = Math.abs(a) == 5 && Math.abs(b) == 4;
                int top = corner ? 3 + roll(wx, 0, wz, 2) : roll(wx, 0, wz, 4) + (b == -4 ? 1 : 0);
                for (int h = 1; h <= top; h++) {
                    int pick = roll(wx, y + h, wz, 6);
                    Block b0 = h == 1 ? (pick < 3 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE)
                            : pick < 2 ? Blocks.CRACKED_STONE_BRICKS : pick < 4 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS;
                    s.block(wx, y + h, wz, b0);
                }
                if (top > 0 && !corner && roll(wx, 7, wz, 3) == 0) s.state(wx, y + top + 1, wz, Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState());
                else if (top > 0) soft(s, wx, y + top + 1, wz, Blocks.MOSS_CARPET.defaultBlockState());
            }
        // одвірок і віконце в задній стіні
        s.block(x - 1, y + 3, z + 4, Blocks.MOSSY_STONE_BRICKS);
        s.block(x + 1, y + 3, z + 4, Blocks.MOSSY_STONE_BRICKS);
        s.state(x, y + 3, z + 4, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH)
                .setValue(StairBlock.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
        for (int h = 1; h <= 2; h++) {
            s.block(x - 1, y + h, z + 4, Blocks.MOSSY_STONE_BRICKS);
            s.block(x + 1, y + h, z + 4, Blocks.STONE_BRICKS);
        }
        s.block(x + 2, y + 2, z - 4, Blocks.AIR);
        // обвалений комин і купа каміння під ним
        for (int h = 1; h <= 5; h++) s.block(x - 4, y + h, z - 3, h >= 4 ? Blocks.MOSSY_COBBLESTONE : DecorBlocks.FIELDSTONE);
        s.block(x - 3, y + 1, z - 3, Blocks.COBBLESTONE);
        s.state(x - 3, y + 1, z - 2, Blocks.COBBLESTONE_SLAB.defaultBlockState());
        s.state(x - 2, y + 1, z - 3, Blocks.MOSSY_COBBLESTONE_SLAB.defaultBlockState());
        // упала сволокова балка
        for (int a = -2; a <= 1; a++) s.state(x + a, y + 1 + (a == -2 ? 1 : 0), z + 1, stripped(SPRUCE, Direction.Axis.X));
        s.block(x + 3, y + 1, z - 2, Blocks.COBWEB);
        // льох під лядою
        for (int a = 1; a <= 4; a++)
            for (int b = -3; b <= 0; b++)
                for (int h = -3; h <= -1; h++) {
                    boolean wall = a == 1 || a == 4 || b == -3 || b == 0 || h == -3;
                    s.block(x + a, y + h, z + b, wall ? Blocks.COBBLESTONE : Blocks.AIR);
                }
        s.state(x + 2, y, z - 1, trapdoor(SPRUCE, Direction.SOUTH, true, false));
        for (int h = -2; h <= -1; h++)
            s.state(x + 2, y + h, z - 1, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        s.block(x + 2, y - 1, z, Blocks.COBBLESTONE);
        s.block(x + 3, y - 2, z - 2, Blocks.BARREL);
        s.block(x + 3, y - 1, z - 2, Blocks.COBWEB);
        ForestScenery.stash(s, x + 2, y - 2, z - 2, new ItemStack(Items.HONEY_BOTTLE), "Запис у льоху",
                "Ми рубали тут без дозволу. Першої зими стежки почали водити нас по колу, а другої в хату прийшло коріння.");
        // крізь руїну проросло старе дерево, довкола — валуни й повалена колода
        tree(s, x - 3, z + 1, OAK, 9 + roll(x, y, z, 3), leaf(OAK));
        boulder(s, x + 7, z - 3, 1);
        boulder(s, x - 7, z + 5, 1);
        fallen(s, x + 2, z + 6, Direction.EAST, 5, OAK);
        // рештки бруківки, що колись вела до дверей
        for (int b = 5; b <= 10; b++)
            for (int a = -1; a <= 1; a++) {
                int wx = x + a, wz = z + b;
                if (!s.contains(wx, wz) || roll(wx, 3, wz, 3) == 0) continue;
                int g = s.ground(wx, wz);
                if (soilAt(s, wx, g, wz)) s.block(wx, g, wz, roll(wx, 4, wz, 3) == 0 ? Blocks.GRAVEL : Blocks.MOSSY_COBBLESTONE);
            }
        cover(s, x, z, 10, 18, COVER_DARK, 6);
    }

    // ------------------------------------------------------------------ Прадерево

    private static void heart(Sink s, HiddenForests.Forest f, int x, int y, int z) {
        ForestStructures.approach(s, x, z);
        for (int dx = -13; dx <= 13; dx++)
            for (int dz = -13; dz <= 13; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 13 || !s.contains(x + dx, z + dz)) continue;
                int floor = d <= 4 ? y : s.ground(x + dx, z + dz);
                s.floor(x + dx, floor, z + dz, Blocks.ROOTED_DIRT, 6);
                s.block(x + dx, floor, z + dz, (ForestFeatures.h(dx, y, dz) & 3) < 2 ? Blocks.MOSS_BLOCK : Blocks.ROOTED_DIRT);
                if (d > 6 && ForestFeatures.h(dx, f.key, dz) % 11 == 0)
                    s.block(x + dx, floor + 1, z + dz, Blocks.FERN);
            }

        // стовбур із палатою всередині (|dx|,|dz| <= 2, до y+11), двері на південь
        for (int dx = -3; dx <= 3; dx++)
            for (int dz = -3; dz <= 3; dz++) {
                double d = Math.hypot(dx, dz);
                if (d > 4.1) continue;
                int h = 25 + (int)(ForestFeatures.h(dx, f.key, dz) & 3);
                for (int j = 1; j <= h; j++) {
                    boolean chamber = Math.abs(dx) <= 2 && Math.abs(dz) <= 2 && j < 12;
                    boolean door = Math.abs(dx) <= 1 && dz >= 1 && j <= 4;
                    boolean window = dx == 0 && dz == -3 && (j == 8 || j == 9);
                    if (chamber || door || window) s.block(x + dx, y + j, z + dz, Blocks.AIR);
                    else s.block(x + dx, y + j, z + dz, j % 6 == 2 && (dx + dz) % 3 == 0
                            ? Blocks.STRIPPED_DARK_OAK_WOOD : Blocks.DARK_OAK_WOOD);
                }
            }

        // The crown rests on crooked limbs extending from the solid part above the chamber.
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            Direction bend = direction.getClockWise();
            for (int reach = 3; reach <= 15; reach++) {
                int shift = (reach - 3) / 3;
                int ax = x + direction.getStepX() * reach + bend.getStepX() * shift;
                int az = z + direction.getStepZ() * reach + bend.getStepZ() * shift;
                int h = y + 23 + reach / 3;
                s.state(ax, h, az, Blocks.DARK_OAK_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, direction.getAxis()));
                if (reach % 3 == 0) {
                    s.block(ax - bend.getStepX(), h - 1, az - bend.getStepZ(), Blocks.DARK_OAK_WOOD);
                    s.block(ax, h - 1, az, Blocks.DARK_OAK_WOOD);
                }
            }
        }
        for (int dx = -15; dx <= 15; dx++)
            for (int dz = -15; dz <= 15; dz++) {
                double d = Math.hypot(dx * .97, dz * 1.12);
                if (d > 15 || !s.contains(x + dx, z + dz)) continue;
                int h = 20 + (int)Math.round((15 - d) * .7);
                for (int j = -1; j <= 1; j++)
                    if (ForestFeatures.h(dx, j, dz) % 5 != 0
                            && !s.world.getBlockState(new BlockPos(x + dx, y + h + j, z + dz)).is(BlockTags.LOGS))
                            s.state(x + dx, y + h + j, z + dz, ForestItems.crownLeaves
                                .defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true));
                if (d >= 4 && d <= 8 && ForestFeatures.h(dx, f.key, dz) % 11 == 0) {
                    s.state(x + dx, y + h - 1, z + dz, ForestItems.crownLeaves.defaultBlockState()
                            .setValue(BlockStateProperties.PERSISTENT, true));
                    s.state(x + dx, y + h - 2, z + dz, Blocks.CAVE_VINES_PLANT.defaultBlockState()
                            .setValue(BlockStateProperties.BERRIES, true));
                    s.state(x + dx, y + h - 3, z + dz, Blocks.CAVE_VINES.defaultBlockState()
                            .setValue(BlockStateProperties.BERRIES, true));
                }
            }

        // коріння: на північ, схід і захід — кореневі світлиці, на південь — два валки обабіч стежки
        int room = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL)
            if (dir != Direction.SOUTH) rootRoom(s, x, z, dir, room++);
        for (int sgn : new int[]{-1, 1})
            for (int i = 4; i <= 10; i++) {
                int rx = x + 3 * sgn, rz = z + i;
                if (!dry(s, rx, rz)) continue;
                int g = s.ground(rx, rz);
                s.state(rx, g + 1, rz, log(DARK, Direction.Axis.Z));
                if (i <= 6) s.state(rx, g + 2, rz, bark(DARK));
            }

        // палата: поміст і трон Господаря (сам Господар стоїть на помості, x, y+2, z)
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 0; dz++) s.state(x + dx, y + 1, z + dz, planks(DARK));
        s.state(x, y + 1, z + 1, stairs(DARK, Direction.NORTH, false));
        s.state(x, y + 2, z - 1, stairs(DARK, Direction.NORTH, false));
        for (int dx : new int[]{-1, 1}) {
            s.state(x + dx, y + 2, z - 1, stripped(DARK, Direction.Axis.Z));
            for (int h = 1; h <= 5; h++) s.state(x + dx, y + h, z - 2, bark(DARK));
        }
        for (int h = 1; h <= 5; h++) s.state(x, y + h, z - 2, h == 4 ? Blocks.STRIPPED_DARK_OAK_WOOD.defaultBlockState() : bark(DARK));
        s.block(x, y + 6, z - 2, Blocks.SHROOMLIGHT);
        charm(s, x, y + 4, z - 2, Direction.SOUTH, 0);
        // сходи вздовж східної стіни на галерею
        for (int k = 1; k <= 5; k++) {
            int sz = z + 3 - k;
            for (int h = 1; h < k; h++) s.state(x + 2, y + h, sz, bark(DARK));
            s.state(x + 2, y + k, sz, k == 5 ? bark(DARK) : stairs(DARK, Direction.NORTH, false));
        }
        s.state(x + 1, y + 6, z - 2, stairs(DARK, Direction.WEST, false));
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = -2; dz <= -1; dz++)
                if (!(dz == -2 && dx >= 1)) s.state(x + dx, y + 7, z + dz, planks(DARK));
        s.state(x - 1, y + 8, z - 2, Blocks.LANTERN.defaultBlockState());
        ForestScenery.stash(s, x - 2, y + 8, z - 1, ForestItems.resin.getDefaultInstance(), "Під кроною Прадерева",
                "Звідси видно всю Пущу. Господар не править лісом, він його пам'ятає: кожне дерево, кожну стежку й кожного, хто йшов нею.");
        // світло: грибні лампи в стінах, ягідні лози зі стелі
        s.block(x - 3, y + 3, z, Blocks.SHROOMLIGHT);
        s.block(x + 3, y + 3, z - 1, Blocks.SHROOMLIGHT);
        s.block(x - 3, y + 9, z - 1, Blocks.SHROOMLIGHT);
        s.state(x - 1, y + 11, z + 1, Blocks.CAVE_VINES_PLANT.defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
        s.state(x - 1, y + 10, z + 1, Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, true));
        s.state(x + 1, y + 11, z + 2, Blocks.CAVE_VINES.defaultBlockState().setValue(BlockStateProperties.BERRIES, true));

        // сходини перед дверима: моховий круг і пеньки-сидіння
        for (int dx = -2; dx <= 2; dx++)
            for (int dz = 7; dz <= 11; dz++)
                if (Math.hypot(dx, dz - 9) <= 2.3 && dry(s, x + dx, z + dz))
                    s.block(x + dx, s.ground(x + dx, z + dz), z + dz, Blocks.MOSS_BLOCK);
        for (int[] seat : new int[][]{{-4, 9}, {4, 9}, {-2, 12}, {2, 12}})
            if (dry(s, x + seat[0], z + seat[1]) && s.contains(x + seat[0], z + seat[1])) {
                int g = s.ground(x + seat[0], z + seat[1]);
                s.state(x + seat[0], g + 1, z + seat[1], log(OAK, Direction.Axis.Y));
                soft(s, x + seat[0], g + 2, z + seat[1], Blocks.MOSS_CARPET.defaultBlockState());
            }

        // кам'яні баби колом — давні сторожі, обличчям до Прадерева
        for (int k = 0; k < 8; k++) {
            double a = Math.PI / 8 + k * Math.PI / 4;
            int px = x + (int) Math.round(Math.cos(a) * 11), pz = z + (int) Math.round(Math.sin(a) * 11);
            if (!s.contains(px, pz) || !dry(s, px, pz)) continue;
            int g = s.ground(px, pz);
            Direction toward = Direction.getNearest(x - px, 0, z - pz);
            s.block(px, g + 1, pz, DecorBlocks.FIELDSTONE);
            s.state(px, g + 2, pz, facing(DecorBlocks.KAMIANA_BABA, toward));
            charm(s, px, g + 2, pz, toward, k);
            soft(s, px + toward.getClockWise().getStepX(), g + 1, pz + toward.getClockWise().getStepZ(), Blocks.MOSS_CARPET.defaultBlockState());
        }
        if (s.dry(x + 7, z + 7, 4, 6))
            pool(s, x + 7, s.ground(x + 7, z + 7) - 1, z + 7, 3);
        s.actor(x, y + 2, z, LisovykEntity.R_MASTER, LisovykModel.LOOK_MASTER, 0, f, "heart", 1.6F);
    }

    /** Склепіння з коріння, що відходить від стовбура: низька світлиця, де збираються духи лісу. */
    private static void rootRoom(Sink s, int x, int z, Direction dir, int kind) {
        Direction across = dir.getClockWise();
        for (int i = 4; i <= 11; i++) {
            int t = i <= 9 ? 3 : 2;
            for (int c = -2; c <= 2; c++) {
                int wx = x + dir.getStepX() * i + across.getStepX() * c, wz = z + dir.getStepZ() * i + across.getStepZ() * c;
                if (!s.contains(wx, wz) || Math.hypot(i, c) <= 4.1) continue;
                int g = s.ground(wx, wz);
                boolean wall = Math.abs(c) == 2 || i == 4;
                for (int h = 1; h <= t + 1; h++) {
                    BlockState st = h == t + 1 || wall
                            ? (roll(wx, h, wz, 3) == 0 ? Blocks.MANGROVE_ROOTS.defaultBlockState() : bark(DARK))
                            : Blocks.AIR.defaultBlockState();
                    s.state(wx, g + h, wz, st);
                }
                if (!wall) {
                    s.block(wx, g, wz, Blocks.MOSS_BLOCK);
                    if (roll(wx, g, wz, 3) == 0) soft(s, wx, g + t + 2, wz, Blocks.MOSS_CARPET.defaultBlockState());
                    if (c == 0 && i == 11) s.state(wx, g + t, wz, Blocks.HANGING_ROOTS.defaultBlockState());
                }
            }
        }
        int ix = x + dir.getStepX() * 6, iz = z + dir.getStepZ() * 6;
        int ax = ix + across.getStepX(), az = iz + across.getStepZ();
        if (!s.contains(ax, az)) return;
        int g = s.ground(ax, az);
        switch (kind) {
            case 0 -> { // свічки на пеньку
                s.state(ax, g + 1, az, log(OAK, Direction.Axis.Y));
                s.state(ax, g + 2, az, candle(3, true));
            }
            case 1 -> { // мохове ложе й глечик
                s.block(ax, g + 1, az, Blocks.MOSS_CARPET);
                s.block(ix, g + 1, iz, Blocks.MOSS_CARPET);
                s.state(ix - across.getStepX(), g + 1, iz - across.getStepZ(), net.mcreator.mythologyolenchik.decor.Retired.jug());
            }
            default -> { // маленька кам'яна баба з огарками
                s.state(ax, g + 1, az, facing(DecorBlocks.KAMIANA_BABA, dir));
                soft(s, ix, g + 1, iz, candle(2, false));
            }
        }
    }

    // ------------------------------------------------------------------ вхід, галявини, межа, орієнтири

    /** Вхід: межа з дерев-воріт, пень для дарів (на x+2 — його шукають Deception і ForestLocalStories), стовп-оберіг. */
    private static void entrance(Sink s, HiddenForests.Forest f, int x, int z) {
        ForestScenery.border(s, f, x, z);
        int stumpY = s.ground(x + 2, z);
        if (s.contains(x + 2, z)) {
            s.block(x + 2, stumpY + 1, z, Blocks.OAK_LOG);
            if (ForestFeatures.h(x, f.key, z) % 3 == 0)
                s.block(x + 2, stumpY + 2, z, Blocks.BROWN_MUSHROOM);
        }
        // коріння пня розходиться по землі
        for (Direction d : SIDES) {
            int rx = x + 2 + d.getStepX(), rz = z + d.getStepZ();
            if (d == Direction.EAST || roll(rx, stumpY, rz, 3) == 0 || !dry(s, rx, rz)) continue;
            if (soilAt(s, rx, s.ground(rx, rz), rz)) s.state(rx, s.ground(rx, rz), rz, log(OAK, d.getAxis()));
        }
        // старі дари біля пня: камінці, огарок, жмуток ягід
        soft(s, x + 1, s.ground(x + 1, z + 1) + 1, z + 1, pebble());
        soft(s, x + 3, s.ground(x + 3, z - 1) + 1, z - 1, candle(1, false));
        soft(s, x + 2, s.ground(x + 2, z + 2) + 1, z + 2, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(BlockStateProperties.AGE_3, 2));
        // стовп-оберіг: тесаний, під гонтовим дашком, з червоними стрічками
        int postY = s.ground(x - 2, z);
        for (int h = 1; h <= 5; h++) s.state(x - 2, postY + h, z, h == 5 ? log(OAK, Direction.Axis.Y) : stripped(OAK, Direction.Axis.Y));
        s.block(x - 2, postY + 6, z, DecorBlocks.SHINGLES_SLAB);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int mx = x - 2 + side.getStepX(), mz = z + side.getStepZ();
            s.ribbon(mx, postY + 4, mz, side);
            s.sign(mx, postY + 2, mz, side, "entrance");
            s.state(mx, postY + 6, mz, DecorBlocks.SHINGLES_STAIRS.defaultBlockState().setValue(StairBlock.FACING, side.getOpposite()));
        }
        // під гонтовим дашком з чотирьох боків висять знаки «тут ходить Господар»
        for (Direction side : Direction.Plane.HORIZONTAL) charm(s, x - 2, postY + 5, z, side, 0);
        if (s.ground(x + 3, z) <= stumpY)
            s.sign(x + 3, stumpY + 1, z, Direction.EAST, "offering");
        // купка камінців, яку складають ті, хто входить
        int cx = x - 4, cz = z + 3;
        if (dry(s, cx, cz)) {
            int g = s.ground(cx, cz);
            s.block(cx, g + 1, cz, Blocks.MOSSY_COBBLESTONE);
            s.state(cx, g + 2, cz, Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
            for (Direction d : SIDES) soft(s, cx + d.getStepX(), g + 1, cz + d.getStepZ(), pebble());
        }
        cover(s, x, z, 10, 18, COVER_FOREST, 4);
    }

    /** Галявина: рівна трава з плямами моху, по краю — береза й старий дуб, кілька каменів. */
    private static void glade(Sink s, HiddenForests.Forest f, int x, int y, int z, boolean safe) {
        pad(s, x, y, z, safe ? 8 : 6, Blocks.GRASS_BLOCK, Blocks.MOSS_BLOCK, 10, 4);
        int r = safe ? 12 : 9;
        tree(s, x + r - 2, z - r + 3, OAK, 8 + roll(x, y, z, 3), leaf(OAK));
        tree(s, x - r + 2, z - r + 4, BIRCH, 7, leaf(BIRCH));
        if (safe) {
            tree(s, x + r - 1, z + 4, BIRCH, 8, leaf(BIRCH));
            tree(s, x + 2, z + r - 1, BIRCH, 7, leaf(BIRCH));
            boulder(s, x + 5, z + 7, 1);
        }
        boulder(s, x - r + 1, z + 2, 1);
        // кружечок камінців там, де Лісовик відпочиває
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            int px = x + (int) Math.round(Math.cos(a) * 4), pz = z + 1 + (int) Math.round(Math.sin(a) * 3);
            if (pz == z - 2) continue;
            soft(s, px, s.ground(px, pz) + 1, pz, pebble());
        }
    }

    /** Джерело на безпечній галявині: чиста вода в камінні, латаття, очерет, жолоб. */
    private static void spring(Sink s, int x, int y, int z) {
        pool(s, x, y, z, 3);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            int px = x + (int) Math.round(Math.cos(a) * 4), pz = z + (int) Math.round(Math.sin(a) * 4);
            if (!dry(s, px, pz)) continue;
            int g = s.ground(px, pz);
            if (i % 3 == 0) s.block(px, g + 1, pz, i % 2 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE);
            else if (i % 3 == 1) tall(s, px, g + 1, pz, Blocks.TALL_GRASS);
            else soft(s, px, g + 1, pz, Blocks.FERN.defaultBlockState());
        }
        // з-під каменя б'є струмок у дерев'яний жолоб
        s.block(x + 4, y + 1, z, Blocks.MOSSY_COBBLESTONE);
        s.block(x + 4, y + 2, z, Blocks.MOSSY_COBBLESTONE);
        s.state(x + 3, y + 2, z, facing(DecorBlocks.KORYTO, Direction.WEST));
        for (int dz = -1; dz <= 1; dz++) s.block(x + 3, y + 1, z + dz, Blocks.MOSS_BLOCK);
    }

    /** Межа Пущі: старий дуб з табличкою й знаком (знак на x,y+3,z+1), дерево з обличчям на x+3,z+3, страж на x+2. */
    private static void boundary(Sink s, HiddenForests.Forest f, int x, int y, int z) {
        if (dry(s, x, z)) tree(s, x, z, OAK, 7, leaf(OAK));
        for (int h = 1; h <= 4; h++)
            if (h == 1 || free(s, x, y + h, z)) s.state(x, y + h, z, h <= 2 ? bark(OAK) : log(OAK, Direction.Axis.Y));
        s.sign(x, y + 2, z + 1, Direction.SOUTH, "guard");
        charm(s, x, y + 4, z, Direction.SOUTH, 2);
        // дві глибокі зарубки на корі — межа, яку не переступають з сокирою
        charm(s, x, y + 4, z, Direction.WEST, 3);
        charm(s, x, y + 4, z, Direction.EAST, 3);
        if (s.contains(x + 3, z + 3)) {
            int gy = s.ground(x + 3, z + 3);
            for (int h = 1; h <= 7; h++) s.state(x + 3, gy + h, z + 3, h <= 2 ? bark(OAK) : log(OAK, Direction.Axis.Y));
            s.state(x + 3, gy + 3, z + 3, ForestItems.barkFace.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
            s.state(x + 4, gy + 5, z + 3, log(OAK, Direction.Axis.X));
            s.state(x + 2, gy + 6, z + 3, log(OAK, Direction.Axis.X));
        }
        int gy = s.ground(x + 3, z + 3);
        for (int dx = 1; dx <= 5; dx++)
            for (int dz = 1; dz <= 5; dz++)
                if (Math.abs(dx - 3) + Math.abs(dz - 3) < 4 && roll(x + dx, gy, z + dz, 6) > 0)
                    soft(s, x + dx, gy + 7 + (Math.abs(dx - 3) + Math.abs(dz - 3) < 2 ? 1 : 0), z + dz, leaf(OAK));
        int cx = x - 3, cz = z + 2;
        if (dry(s, cx, cz)) {
            int g = s.ground(cx, cz);
            s.block(cx, g + 1, cz, Blocks.MOSSY_COBBLESTONE);
            soft(s, cx, g + 2, cz, pebble());
        }
        cover(s, x, z, 7, 20, COVER_FOREST, 2);
        s.actor(x + 2, s.ground(x + 2, z) + 1, z, LisovykEntity.R_GUARD, LisovykModel.LOOK_GUARD, 0, f, "guard", 0);
    }

    /** Орієнтир «замкненого кола»: щоразу інший, щоб людина впізнала, що вже тут проходила. */
    private static void landmark(Sink s, HiddenForests.Forest f, int x, int y, int z) {
        switch (dry(s, x, z) ? roll(x, (int) f.key, z, 4) : 0) {
            case 0 -> {
                for (int h = 1; h <= 4; h++) s.block(x, y + h, z, h == 1 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE);
                charm(s, x, y + 3, z, Direction.SOUTH, 2);
                soft(s, x + 1, s.ground(x + 1, z) + 1, z, pebble());
            }
            case 1 -> {
                dead(s, x, z, OAK, 6);
                charm(s, x, y + 3, z, Direction.SOUTH, 2);
            }
            case 2 -> {
                boulder(s, x, z, 1);
                s.block(x, y + 1, z, Blocks.MOSSY_COBBLESTONE);
                s.block(x, y + 2, z, Blocks.MOSSY_COBBLESTONE);
                charm(s, x, y + 2, z, Direction.SOUTH, 2);
            }
            default -> {
                // відьомська жердина: тесаний стовп з поперечиною, з якої звисають знаки
                for (int h = 1; h <= 4; h++) s.state(x, y + h, z, stripped(OAK, Direction.Axis.Y));
                s.state(x, y + 5, z, Blocks.SPRUCE_FENCE.defaultBlockState());
                for (int k : new int[]{-1, 1}) soft(s, x + k, y + 4, z, log(OAK, Direction.Axis.X));
                charm(s, x, y + 3, z, Direction.EAST, 2);
                charm(s, x, y + 3, z, Direction.WEST, 2);
                for (int k = 1; k <= 3; k++) soft(s, x - 1 - k / 2, s.ground(x - 1 - k / 2, z + k - 2) + 1, z + k - 2, pebble());
            }
        }
    }

    private static void basket(Sink s, HiddenForests.Forest f) {
        var ref = f.trails().place(P_REST_GLADE);
        if (ref == null) return;
        int x = ref[0] + 6, z = ref[1] + 4;
        if (!s.contains(x, z)) return;
        int y = s.ground(x, z) + 1;
        if (s.solidGround(x, z) == y - 1)
            s.state(x, y, z, ForestItems.woodlandBasket.defaultBlockState().setValue(ForestItems.BasketBlock.BAIT, true));
    }

    static void inspectBasket(ServerPlayer player, BlockPos pos, BlockState state) {
        var forest = Deception.forestAt(player.serverLevel(), pos);
        if (forest == null) return;
        if (player.isShiftKeyDown()) {
            var memory = ForestMemory.get(player.server);
            var visit = memory.of(player.getUUID(), forest.key);
            if (!visit.has(ForestMemory.BASKET_OBSERVED)) {
                visit.flags |= ForestMemory.BASKET_OBSERVED;
                memory.favor(player.getUUID(), forest.key, 6F);
            }
            player.displayClientMessage(Component.translatable("forest.mythology_olenchik.basket_observed"), true);
            return;
        }
        player.serverLevel().setBlock(pos, state.setValue(ForestItems.BasketBlock.BAIT, false), 3);
        player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.SPORE_BLOSSOM_AIR,
                pos.getX() + .5, pos.getY() + .45, pos.getZ() + .5, 18, .25, .2, .25, .03);
        basketTheft(player, forest.key);
    }

    @SubscribeEvent
    public static void basketOpened(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || p.isShiftKeyDown() || !(p.serverLevel().getBlockEntity(event.getPos()) instanceof BarrelBlockEntity barrel))
            return;
        ItemStack bait = barrel.getItem(13);
        if (bait.getTag() != null && bait.getTag().contains(TRAP))
            OPEN_BASKETS.put(p.getUUID(), new Basket(barrel, bait.getTag().getLong(TRAP), bait.getCount()));
    }

    @SubscribeEvent
    public static void basketClosed(PlayerContainerEvent.Close event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        Basket basket = OPEN_BASKETS.remove(p.getUUID());
        if (basket == null) return;
        int left = 0;
        for (int i = 0; i < basket.barrel.getContainerSize(); i++) {
            ItemStack stack = basket.barrel.getItem(i);
            if (stack.getTag() != null && stack.getTag().contains(TRAP)) left += stack.getCount();
        }
        boolean robbed = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (stack.getTag() != null && stack.getTag().contains(TRAP)) {
                p.getInventory().setItem(i, new ItemStack(Items.OAK_LEAVES, stack.getCount()));
                robbed = true;
            }
        }
        ForestMemory memory = ForestMemory.get(p.server);
        if (robbed) {
            basketTheft(p, basket.forest);
        } else if (left >= basket.count) {
            var mem = memory.of(p.getUUID(), basket.forest);
            if (!mem.has(ForestMemory.BASKET_OBSERVED)) {
                mem.flags |= ForestMemory.BASKET_OBSERVED;
                memory.favor(p.getUUID(), basket.forest, 6F);
                p.displayClientMessage(Component.translatable("forest.mythology_olenchik.basket_observed"), true);
            }
        }
    }

    @SubscribeEvent
    public static void tossedBait(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;
        ItemStack stack = event.getEntity().getItem();
        if (stack.getTag() == null || !stack.getTag().contains(TRAP)) return;
        event.getEntity().setItem(new ItemStack(Items.OAK_LEAVES, stack.getCount()));
        basketTheft(player, stack.getTag().getLong(TRAP));
    }

    private static void basketTheft(ServerPlayer player, long forest) {
        ForestMemory.get(player.server).hostility(player.getUUID(), forest, 12F);
        player.displayClientMessage(Component.translatable("forest.mythology_olenchik.basket_illusion"), true);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        OPEN_BASKETS.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { OPEN_BASKETS.clear(); }

    public static int[] atlasSites() {
        return new int[] {P_ENTRANCE, P_REST_GLADE, P_SIGN, P_GATE, P_VILLAGE, P_HAMLET, P_SAFE_GLADE, P_RUINS, P_LANDMARK, P_HEART,
                P_FACES, P_FUNGUS, P_HOLLOW, P_BOG, P_STONE, P_SHELTER, P_HERBALIST, P_ASSEMBLY,
                P_RAVINE, P_LABYRINTH, P_BOWED, P_REFLECTION, P_HOLLOW_TOWER, P_OLD_HAMLET, P_COVENANT, P_WATCHPOST, P_OLD_CAMP, P_ROOT_HIDE,
                P_ARENA, P_HUNT_CAMP, P_DREAM_GLADE, P_CURSED, P_ROOT_NEST, P_WRECK, P_FLOODED_HUT, P_HEARTH, P_WEIR, P_CELLAR,
                P_EXILE, P_HOLLOW_CHAIN, P_SIGN_GLADE, P_WARDEN_HOME, P_CACHE_TREE};
    }

    public static String atlasName(int site) {
        String[] names = {"Вхід до лісу", "Галявина відпочинку", "Межовий знак", "Брама", "Село лісничих", "Хутір моховиків", "Тиха галявина",
                "Руїни", "Орієнтир", "Дерево господаря", "Обличчя в корі", "Гриб", "Дупло", "Болото", "Камінь", "Прихисток", "Хата знахарки",
                "Місце збору", "Яр", "Лабіринт", "Похилений гай", "Відбиття", "Вежа в дуплі", "Старий хутір", "Місце угоди",
                "Сторожка", "Старий табір", "Схованка під коренями", "Арена", "Мисливський табір", "Галявина снів", "Прокляте місце",
                "Гніздо в корінні", "Уламки воза", "Затоплена хата", "Вогнище", "Гатка", "Льох", "Прихисток вигнанця", "Ланцюг дупел",
                "Галявина знаків", "Дім вартового", "Дерево-схованка"};
        var sites = atlasSites();
        for (int i = 0; i < sites.length; i++)
            if (sites[i] == site)
                return names[i];
        return "Лісове місце";
    }

    public static void atlasPlace(ServerLevel level, BlockPos center, int type) {
        int x = center.getX(), z = center.getZ();
        var forest = new HiddenForests.Forest(center.asLong(), 42L, x, z, 100, type == P_HEART, 1, 0, true);
        var generator = level.getChunkSource().getGenerator();
        int r = Math.max(32, radius(type));
        for (int cx = (x - r) >> 4; cx <= (x + r) >> 4; cx++)
            for (int cz = (z - r) >> 4; cz <= (z + r) >> 4; cz++) {
                var context = new FeaturePlaceContext<NoneFeatureConfiguration>(java.util.Optional.empty(), level, generator,
                        RandomSource.create(42), new BlockPos(cx << 4, center.getY(), cz << 4), NoneFeatureConfiguration.INSTANCE);
                build(new Sink(context), forest, new int[] {x, z, type});
            }
    }

}
