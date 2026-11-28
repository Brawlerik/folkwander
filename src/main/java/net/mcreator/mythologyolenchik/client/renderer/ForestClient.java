package net.mcreator.mythologyolenchik.client.renderer;

import net.mcreator.mythologyolenchik.client.model.LisovykModel;
import net.mcreator.mythologyolenchik.client.model.WhiteDeerModel;
import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.ForestItems;
import net.mcreator.mythologyolenchik.forest.ForestMap;
import net.mcreator.mythologyolenchik.forest.WhiteDeerEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterColorHandlersEvent;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.world.level.FoliageColor;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ForestClient {
    private static final ResourceLocation MAP_FRAME = ForestContent.id("textures/gui/forest_map.png");
    private static final ResourceLocation SIGILS = ForestContent.id("textures/gui/forest_sigils.png");
    private static float inkFade;
    private static ForestMap.MapData chart;
    private static Level chartLevel;
    private static int receivedAt;

    private ForestClient() {}

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LisovykModel.LAYER_LOCATION, LisovykModel::createBodyLayer);
        event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.LisovykSpirits.OLD, net.mcreator.mythologyolenchik.client.model.LisovykSpirits::old);
        event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.LisovykSpirits.PRANK, net.mcreator.mythologyolenchik.client.model.LisovykSpirits::prank);
        event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.LisovykSpirits.GUARD, net.mcreator.mythologyolenchik.client.model.LisovykSpirits::guard);
        event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.LisovykSpirits.MASTER, net.mcreator.mythologyolenchik.client.model.LisovykSpirits::master);
        event.registerLayerDefinition(WhiteDeerModel.LAYER, WhiteDeerModel::layer);
        event.registerLayerDefinition(ForestBirdRenderer.LAYER, ForestBirdRenderer::layer);
        event.registerLayerDefinition(WildOwlRenderer.OWL, WildOwlRenderer::layer);
        event.registerLayerDefinition(WildOwlRenderer.OWLET, WildOwlRenderer::owletLayer);
        event.registerLayerDefinition(RootsRenderer.LAYER, RootsRenderer::layer);
        event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.GuardianModel.LAYER, net.mcreator.mythologyolenchik.client.model.GuardianModel::layer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ForestContent.lisovyk, LisovykRenderer::new);
        event.registerEntityRenderer(ForestContent.whiteDeer, DeerRenderer::new);
        event.registerEntityRenderer(ForestContent.ent, EntRenderer::new);
        event.registerEntityRenderer(ForestContent.guardian, GuardianRenderer::new);
        event.registerEntityRenderer(ForestContent.bird, ForestBirdRenderer::new);
        event.registerEntityRenderer(ForestContent.wildOwl, WildOwlRenderer::new);
        event.registerEntityRenderer(ForestContent.roots, RootsRenderer::new);
        event.registerEntityRenderer(ForestContent.face, FaceRenderer::new);
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Block event) {
        event.register((state, world, pos, index) -> switch (state.getValue(net.mcreator.mythologyolenchik.forest.ForestEnt.WOOD)) {
            case 1 -> FoliageColor.getBirchColor();
            default -> world != null && pos != null ? BiomeColors.getAverageFoliageColor(world, pos) : FoliageColor.getDefaultColor();
        }, ForestItems.entCrown);
    }

    @SubscribeEvent
    public static void overlays(RegisterGuiOverlaysEvent event) {
        event.registerAboveAll("forest_map", (gui, graphics, partial, width, height) -> draw(graphics, width));
    }

    public static void map(ForestMap.MapData data) {
        Minecraft mc = Minecraft.getInstance();
        if (chartLevel != mc.level) inkFade = 0;
        chart = data;
        chartLevel = mc.level;
        receivedAt = mc.player == null ? 0 : mc.player.tickCount;
    }

    private static void draw(GuiGraphics g, int width) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.level != chartLevel || chart == null
                || mc.player.tickCount - receivedAt > 25 || mc.screen != null || mc.options.hideGui
                || mc.level.dimension() != Level.OVERWORLD
                || !mc.player.getMainHandItem().is(ForestItems.forestMap) && !mc.player.getOffhandItem().is(ForestItems.forestMap))
            return;
        int left = width - 133, top = 8, cx = left + 62, cz = top + 53;
        g.blit(MAP_FRAME, left, top, 0, 0, 124, 108, 128, 128);
        g.enableScissor(left + 6, top + 7, left + 118, top + 93);
        boolean wavering = chart.mode() == ForestMap.WAVERING;
        boolean silent = chart.mode() == ForestMap.SILENT;
        int shift = wavering ? (int)(Math.sin(mc.level.getGameTime() * .17) * 3) : 0;
        inkFade += ((wavering ? 1 : 0) - inkFade) * Math.min(.2F, .09F * mc.getDeltaFrameTime());
        int fade = (int)(inkFade * 65);
        int ink = (0xff << 24) | (102 + fade) << 16 | (81 + fade) << 8 | (57 + fade);
        for (ForestMap.Stroke s : chart.lines()) {
            int x0 = s.ax() / 2, z0 = s.az() / 2, x1 = s.bx() / 2, z1 = s.bz() / 2;
            if ((x0 < -57 && x1 < -57) || (x0 > 57 && x1 > 57) || (z0 < -48 && z1 < -48) || (z0 > 42 && z1 > 42))
                continue;
            line(g, cx + x0 + shift, cz + z0, cx + x1 + shift, cz + z1, ink);
        }
        for (ForestMap.Mark m : chart.marks()) {
            int x = cx + m.x() / 2 + shift, y = cz + m.z() / 2;
            int kind = m.kind();
            if (kind >= 16 && kind <= 19) {
                g.blit(SIGILS, x - 4, y - 4, (kind - 16) * 8, 0, 8, 8, 32, 8);
            } else if (kind == 65) {
                g.fill(x - 3, y - 1, x + 4, y + 2, 0xff843e36);
                g.fill(x - 1, y - 3, x + 2, y + 4, 0xff843e36);
                g.fill(x, y, x + 1, y + 1, 0xfff5d479);
            } else if (kind >= 20) {
                g.fill(x - 2, y - 2, x + 3, y + 3, 0xff675036);
                g.fill(x - 1, y - 1, x + 2, y + 2, 0xffd4af68);
            } else if (kind == 9) {
                g.fill(x - 3, y - 1, x + 4, y + 2, 0xff79542c);
                g.fill(x - 1, y - 3, x + 2, y + 4, 0xff79542c);
                g.fill(x, y, x + 1, y + 1, 0xffdec578);
            } else {
                g.fill(x - 1, y - 1, x + 2, y + 2, 0xff425b34);
            }
        }
        if (!silent) g.fill(cx - 1, cz - 1, cx + 2, cz + 2, 0xff983b32);
        if (!silent && Float.isFinite(chart.bearing())) {
            int x = cx + (int)(Math.sin(chart.bearing()) * 27);
            int y = cz - (int)(Math.cos(chart.bearing()) * 27);
            int tailX = cx + (int)(Math.sin(chart.bearing()) * 10);
            int tailY = cz - (int)(Math.cos(chart.bearing()) * 10);
            line(g, tailX, tailY, x, y, 0xff435a35);
            for (double angle : new double[]{chart.bearing() - .52, chart.bearing() + .52})
                line(g, x, y, x - (int)(Math.sin(angle) * 8), y + (int)(Math.cos(angle) * 8), 0xff435a35);
        }
        g.disableScissor();
        String title = switch (chart.mode()) {
            case ForestMap.SEARCHING -> "bearing";
            case ForestMap.WAVERING -> "wavering";
            case ForestMap.SILENT -> "silent";
            default -> "trails";
        };
        Component label = Component.translatable("forest.mythology_olenchik.map." + title);
        g.drawString(mc.font, label, cx - mc.font.width(label) / 2, top + 94, 0xff493219, false);
    }

    private static void line(GuiGraphics g, int x, int y, int endX, int endY, int color) {
        int dx = Math.abs(endX - x), dy = -Math.abs(endY - y);
        int sx = x < endX ? 1 : -1, sy = y < endY ? 1 : -1, error = dx + dy;
        while (true) {
            g.fill(x, y, x + 1, y + 1, color);
            if (x == endX && y == endY) return;
            int step = 2 * error;
            if (step >= dy) { error += dy; x += sx; }
            if (step <= dx) { error += dx; y += sy; }
        }
    }

    private static final class DeerRenderer extends MobRenderer<WhiteDeerEntity, WhiteDeerModel> {
        private static final ResourceLocation TEXTURE = ForestContent.id("textures/entities/white_deer.png");
        private static final ResourceLocation WILD = ForestContent.id("textures/entities/woodland_deer.png");

        DeerRenderer(EntityRendererProvider.Context context) {
            super(context, new WhiteDeerModel(context.bakeLayer(WhiteDeerModel.LAYER)), .48F);
        }

        private static final ResourceLocation FAWN = ForestContent.id("textures/entities/woodland_fawn.png");

        @Override public ResourceLocation getTextureLocation(WhiteDeerEntity deer) { return deer.fawn() ? FAWN : deer.wild() ? WILD : TEXTURE; }

        /** Оленя — дрібне й плямисте; самиці трохи менші за самців. */
        @Override protected void scale(WhiteDeerEntity deer, com.mojang.blaze3d.vertex.PoseStack pose, float pt) {
            float k = deer.fawn() ? .55F : deer.wild() && !deer.stag() ? .9F : 1F;
            if (k != 1F) pose.scale(k, k, k);
        }
    }
}
