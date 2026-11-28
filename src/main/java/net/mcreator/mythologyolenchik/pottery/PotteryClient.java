package net.mcreator.mythologyolenchik.pottery;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pockyl.diegesis.api.client.DiegesisClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = PotteryContent.MOD, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PotteryClient {
    private static BlockEntityWithoutLevelRenderer itemRenderer;

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> DiegesisClient.registerBehavior(PotteryContent.id("pottery_wheel"), view -> new PotteryControls()));
    }

    @SubscribeEvent public static void reload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> PotteryModels.reload());
    }

    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(PotteryContent.WHEEL_ENTITY, WheelRenderer::new);
        event.registerBlockEntityRenderer(PotteryContent.VESSEL_ENTITY, VesselRenderer::new);
    }

    public static void openBook() { Minecraft.getInstance().setScreen(new PatternBookScreen()); }

    public static void renderClayBowl(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        PotteryModels.vessel(PotteryForm.CUP, false, pose, buffers, light, overlay);
    }

    static BlockEntityWithoutLevelRenderer itemRenderer() {
        if (itemRenderer == null) {
            Minecraft mc = Minecraft.getInstance();
            itemRenderer = new BlockEntityWithoutLevelRenderer(mc.getBlockEntityRenderDispatcher(), mc.getEntityModels()) {
                @Override public void renderByItem(ItemStack stack, ItemDisplayContext display, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
                    if (stack.is(PotteryContent.BOOK)) {
                        pose.pushPose();
                        pose.translate(.5 - (PotteryLayout.BOOK_X - 8) / 16, .44 - PotteryLayout.BOOK_Y / 16,
                            .5 - (PotteryLayout.BOOK_Z - 8) / 16);
                        PotteryModels.book(0, pose, buffers, light, overlay);
                        pose.popPose();
                        return;
                    }
                    PotteryForm form = PotteryContent.form(stack.getItem());
                    if (form == null) return;
                    pose.pushPose();
                    pose.translate(.5, .28, .5);
                    PotteryModels.vessel(form, PotteryContent.raw(stack.getItem()), pose, buffers, light, overlay);
                    pose.popPose();
                }
            };
        }
        return itemRenderer;
    }

    private static final class WheelRenderer implements BlockEntityRenderer<WheelEntity> {
        WheelRenderer(BlockEntityRendererProvider.Context context) {}
        @Override public void render(WheelEntity wheel, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            boolean npc = wheel.workingNpc();
            int phase = wheel.phase();
            pose.pushPose();
            pose.translate(.5, 0, .5);
            Direction direction = wheel.getBlockState().getValue(WheelBlock.FACING);
            pose.mulPose(Axis.YP.rotationDegrees(180 - direction.toYRot()));
            PotteryModels.book(PotteryControls.bookOpenness(wheel), pose, buffers, light, overlay);
            pose.translate((PotteryLayout.WHEEL_X - 8) / 16, 0, (PotteryLayout.WHEEL_Z - 8) / 16);
            pose.pushPose();
            float age = wheel.npcAge(partial);
            float angle = 0;
            if (phase != WheelEntity.EMPTY || npc) {
                angle = PotteryControls.wheelAngle(wheel, partial);
                pose.mulPose(Axis.YP.rotation(angle));
            }
            PotteryModels.disk(pose, buffers, light, overlay);
            pose.translate(0, PotteryLayout.WORK_Y / 16, 0);
            float clayScale = PotteryLayout.CLAY_SCALE;
            pose.scale(clayScale, clayScale, clayScale);
            if (npc && age >= WheelEntity.NPC_CLAY && age < WheelEntity.NPC_DONE - 8) {
                float polish = PotteryForm.ease((age - WheelEntity.NPC_SHAPE) / (WheelEntity.NPC_POLISH - WheelEntity.NPC_SHAPE));
                PotteryModels.clay(wheel.npcProfile(age), wheel.npcForm(), polish, pose, buffers, light, overlay);
            }
            if (phase != WheelEntity.EMPTY) {
                PotteryForm target = phase == WheelEntity.FINISHING ? PotteryForm.at(wheel.target()) : null;
                PotteryModels.clay(PotteryControls.visibleProfile(wheel), target, wheel.finishProgress(partial), pose, buffers, light, overlay);
            }
            pose.popPose();
            if (PotteryControls.showOutline(wheel)) {
                pose.translate(0, PotteryLayout.WORK_Y / 16, 0);
                pose.scale(clayScale, clayScale, clayScale);
                var pos = wheel.getBlockPos();
                var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                        .subtract(pos.getX() + .5, pos.getY() + PotteryLayout.WORK_Y / 16, pos.getZ() + .5).scale(16);
                float localX = ((float)(direction.getStepX() * eye.z - direction.getStepZ() * eye.x)
                        - (PotteryLayout.WHEEL_X - 8)) / clayScale;
                float localZ = ((float)-(direction.getStepX() * eye.x + direction.getStepZ() * eye.z)
                        - (PotteryLayout.WHEEL_Z - 8)) / clayScale;
                PotteryModels.outline(PotteryForm.at(wheel.target()), angle, localX, (float)eye.y / clayScale, localZ, pose, buffers);
            }
            pose.popPose();
        }
    }

    private static final class VesselRenderer implements BlockEntityRenderer<VesselEntity> {
        VesselRenderer(BlockEntityRendererProvider.Context context) {}
        @Override public void render(VesselEntity vessel, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            PotteryForm form = VesselBlock.form(vessel.getBlockState());
            pose.pushPose();
            pose.translate(.5, 0, .5);
            PotteryModels.vessel(form, false, pose, buffers, light, overlay);
            int color = vessel.food() == 0 ? 0 : VesselCooking.color(form, vessel.food());
            if (color != 0) fill(pose, buffers, light, form, color);
            if (vessel.decoration().getItem() instanceof BlockItem item) {
                var state = item.getBlock().defaultBlockState();
                if (state.getBlock() instanceof CandleBlock) {
                    pose.translate(0, PotteryForm.CANDLE_SEAT_Y / 16, 0);
                    boolean lit = vessel.getBlockState().getValue(BlockStateProperties.LIT);
                    state = state.setValue(BlockStateProperties.LIT, lit);
                    if (lit && vessel.getLevel() != null && vessel.getLevel().random.nextInt(40) == 0) {
                        var at = vessel.getBlockPos();
                        vessel.getLevel().addParticle(ParticleTypes.SMALL_FLAME, at.getX() + .5,
                            at.getY() + (PotteryForm.CANDLE_SEAT_Y + 7) / 16, at.getZ() + .5, 0, .005, 0);
                    }
                } else {
                    pose.translate(0, (form.profile()[0] - 1.3) / 16, 0);
                    pose.scale(.72F, .72F, .72F);
                }
                pose.translate(-.5, 0, -.5);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffers, light, overlay);
            }
            pose.popPose();
        }
    }

    /** Поверхня страви/молока: диск білого пікселя, тонований під вміст, трохи нижче вінця. */
    private static void fill(PoseStack pose, MultiBufferSource buffers, int light, PotteryForm form, int argb) {
        float[] pr = form.profile();
        float t = VesselCooking.level(form);
        float y = pr[0] * t / 16, r = (PotteryForm.radius(pr, t) - .35F) / 16;
        var sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(
            net.minecraft.world.level.block.Blocks.WHITE_CONCRETE.defaultBlockState());
        var vc = buffers.getBuffer(RenderType.cutout());
        var m = pose.last().pose();
        var n = pose.last().normal();
        int a = argb >>> 24, red = argb >> 16 & 255, g = argb >> 8 & 255, b = argb & 255;
        float u = (sprite.getU0() + sprite.getU1()) / 2, v = (sprite.getV0() + sprite.getV1()) / 2;
        int seg = 12;
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
            float x0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r, x1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            // квад-трикутник: центр, центр, край1, край0 (зверху видно)
            vc.vertex(m, 0, y, 0).color(red, g, b, a).uv(u, v).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, 0, y, 0).color(red, g, b, a).uv(u, v).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x1, y, z1).color(red, g, b, a).uv(u, v).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
            vc.vertex(m, x0, y, z0).color(red, g, b, a).uv(u, v).overlayCoords(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
        }
    }

    private PotteryClient() {}
}
