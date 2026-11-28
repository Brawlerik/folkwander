package net.mcreator.mythologyolenchik.forest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkEvent;

import static net.mcreator.mythologyolenchik.forest.HiddenForests.Trails.*;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class ForestMap {
    private ForestMap() {}

    public static final int SEARCHING = 0, CLEAR = 1, WAVERING = 2, SILENT = 3;
    public record Stroke(int ax, int az, int bx, int bz) {}
    public record Mark(int x, int z, int kind) {}
    public record MapData(int mode, float bearing, List<Stroke> lines, List<Mark> marks) {
        void encode(FriendlyByteBuf buf) {
            buf.writeByte(mode);
            buf.writeFloat(bearing);
            buf.writeCollection(lines, (b, s) -> { b.writeShort(s.ax); b.writeShort(s.az); b.writeShort(s.bx); b.writeShort(s.bz); });
            buf.writeCollection(marks, (b, m) -> { b.writeShort(m.x); b.writeShort(m.z); b.writeByte(m.kind); });
        }
        static MapData decode(FriendlyByteBuf buf) {
            return new MapData(buf.readUnsignedByte(), buf.readFloat(),
                    buf.readList(b -> new Stroke(b.readShort(), b.readShort(), b.readShort(), b.readShort())),
                    buf.readList(b -> new Mark(b.readShort(), b.readShort(), b.readUnsignedByte())));
        }
        void handle(Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> net.mcreator.mythologyolenchik.client.renderer.ForestClient.map(this)));
            ctx.get().setPacketHandled(true);
        }
    }

    @SubscribeEvent
    public static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 10 != 0)
            return;
        ItemStack stack = p.getMainHandItem().is(ForestItems.forestMap) ? p.getMainHandItem() : p.getOffhandItem();
        HiddenForests layout = HiddenForests.get();
        if (p.level().dimension() == Level.OVERWORLD && stack.is(ForestItems.forestMap) && layout != null)
            ForestNet.sendMap(p, snapshot(p, stack, layout));
    }

    static MapData snapshot(ServerPlayer p, ItemStack stack, HiddenForests layout) {
        int x = p.getBlockX(), z = p.getBlockZ();
        HiddenForests.Forest forest = layout.at(x, z);
        if (forest == null) {
            var master = layout.master();
            return new MapData(SEARCHING, (float)Math.atan2(master.cx - x, -(master.cz - z)), List.of(), List.of());
        }
        var trails = forest.trails();
        var at = new Seg[1];
        double distance = trails.distance(x, z, at);
        var tag = stack.getOrCreateTag();
        String key = "Paths_" + forest.key;
        var seen = new HashSet<Integer>();
        Arrays.stream(tag.getIntArray(key)).forEach(seen::add);
        Seg local = at[0];
        boolean near = local != null && distance < 5;
        if (near && local.real() && visible(p, forest, local)) {
            boolean changed = seen.add(local.id);
            for (Seg neighbor : trails.segs)
                if (neighbor != local && neighbor.real() && visible(p, forest, neighbor) && joined(local, neighbor))
                    changed |= seen.add(neighbor.id);
            if (changed) tag.putIntArray(key, seen.stream().mapToInt(Integer::intValue).sorted().toArray());
        }
        boolean met = forest.master && ForestStory.metMaster(p);
        boolean silent = !met && (forest.master && forest.zone(x, z) >= HiddenForests.DEEP && !ForestStory.permitted(p)
                || ForestSites.silentCircle(forest, x, z));
        int mode = silent ? SILENT : (near && !local.real() || Deception.mapWavers(p)) ? WAVERING : CLEAR;
        List<Stroke> lines = new ArrayList<>();
        List<Mark> marks = new ArrayList<>();
        int[] objective = mode == SILENT ? null : ForestLocalStories.mapTarget(p, forest);
        if (objective == null && mode != SILENT) objective = ForestResidents.mapTarget(p, forest);
        if (mode != SILENT) {
            for (Seg seg : trails.segs) {
                boolean heartRoute = met && (seg.kind == GATE || seg.kind == CORE);
                if ((!seen.contains(seg.id) && !heartRoute) || !visible(p, forest, seg) && !heartRoute)
                    continue;
                for (int n = 0; n + 1 < seg.xs.length; n++)
                    lines.add(new Stroke(seg.xs[n] - x, seg.zs[n] - z, seg.xs[n + 1] - x, seg.zs[n + 1] - z));
            }
            for (int[] place : trails.places) {
                if (place[2] == P_VILLAGE && !ForestStory.villageOpen(p)
                        || (place[2] == P_GATE || place[2] == P_HEART) && !ForestStory.permitted(p) && !met)
                    continue;
                double d = Math.hypot(place[0] - x, place[1] - z);
                if (d < 66 || met && place[2] == P_HEART)
                    marks.add(new Mark(place[0] - x, place[1] - z, place[2]));
            }
            for (Seg seg : trails.segs) {
                if ((seg.kind == FORK || seg.kind == LOOP) && seg.parent >= 0
                        && Math.hypot(seg.xs[0] - x, seg.zs[0] - z) < 68)
                    marks.add(new Mark(seg.xs[0] - x, seg.zs[0] - z, 16 + ForestSites.symbol(forest, seg)));
            }
            if (objective != null) marks.add(new Mark(objective[0] - x, objective[1] - z, 65));
        }
        var heart = trails.place(P_HEART);
        int[] target = objective != null ? objective : met ? heart : null;
        float bearing = target == null ? Float.NaN : (float)Math.atan2(target[0] - x, -(target[1] - z));
        return new MapData(mode, bearing, lines, marks);
    }

    static boolean visible(ServerPlayer p, HiddenForests.Forest f, Seg s) {
        return !(s.kind == VILLAGE && f.master && !ForestStory.villageOpen(p))
                && !(s.kind == GATE && !ForestStory.permitted(p));
    }

    static boolean joined(Seg a, Seg b) {
        if (a.maxX + 6 < b.minX || b.maxX + 6 < a.minX || a.maxZ + 6 < b.minZ || b.maxZ + 6 < a.minZ)
            return false;
        for (int i = 0; i < a.xs.length; i++)
            for (int j = 0; j < b.xs.length; j++)
                if (Math.hypot(a.xs[i] - b.xs[j], a.zs[i] - b.zs[j]) <= 6)
                    return true;
        return false;
    }
}
