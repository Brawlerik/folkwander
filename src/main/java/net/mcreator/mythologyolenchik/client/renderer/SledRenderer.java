package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.mcreator.mythologyolenchik.decor.Sleds;

/** Сани-сутність малюються тією самою моделлю, що й поставлений блок: передок полозів — туди, куди їдуть. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class SledRenderer extends EntityRenderer<Sleds.Sled> {
	public SledRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = 0.6F;
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(Sleds.SLED, SledRenderer::new);
		event.registerEntityRenderer(Sleds.BIG_SLED, SledRenderer::new);
	}

	@Override
	public ResourceLocation getTextureLocation(Sleds.Sled e) {
		return new ResourceLocation("textures/block/spruce_planks.png");
	}

	@Override
	public void render(Sleds.Sled e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
		pose.pushPose();
		float y = Mth.rotLerp(pt, e.yRotO, e.getYRot());
		pose.mulPose(Axis.YP.rotationDegrees(180F - y));
		// легенько хитаються, коли їдуть
		double sp = e.getDeltaMovement().horizontalDistance();
		pose.mulPose(Axis.ZP.rotationDegrees((float) (Mth.sin((e.tickCount + pt) * 0.7F) * Math.min(sp, 0.4) * 4)));
		pose.translate(-0.5, 0, -0.5);
		Minecraft.getInstance().getBlockRenderer().renderSingleBlock(e.look(), pose, buf, light, OverlayTexture.NO_OVERLAY);
		pose.popPose();
		super.render(e, yaw, pt, pose, buf, light);
	}
}
