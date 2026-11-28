package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.client.model.PerelesnykModel;
import net.mcreator.mythologyolenchik.settlement.PerelesnykEntity;

/** Перелесник світиться сам (повна яскравість), хвіст тягнеться проти руху, у комині — тане. */
public class PerelesnykRenderer extends EntityRenderer<PerelesnykEntity> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("mythology_olenchik:textures/entities/perelesnyk.png");
	private final PerelesnykModel model;

	public PerelesnykRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		this.model = new PerelesnykModel(ctx.bakeLayer(PerelesnykModel.LAYER_LOCATION));
		this.shadowRadius = 0;
	}

	@Override
	public void render(PerelesnykEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		float alpha = 1 - e.fade(pt);
		if (alpha <= 0.02F)
			return;
		float age = e.tickCount + pt;
		Vec3 v = e.getDeltaMovement();
		double h = Math.sqrt(v.x * v.x + v.z * v.z);
		float pitch = h + Math.abs(v.y) < 0.01 ? 0 : (float) (Mth.atan2(v.y, h) * Mth.RAD_TO_DEG);
		pose.pushPose();
		pose.translate(0, e.getBbHeight() / 2, 0);
		pose.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, e.yRotO, e.getYRot())));
		pose.mulPose(Axis.XP.rotationDegrees(-pitch));
		pose.scale(-1, -1, 1);
		float s = 1.25F * (0.6F + 0.4F * alpha);
		pose.scale(s, s, s);
		model.setupAnim(e, 0, 0, age, 0, 0);
		model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE)), 0xF000F0, OverlayTexture.NO_OVERLAY, 1, 1, 1, alpha);
		pose.popPose();
		super.render(e, yaw, pt, pose, buffers, light);
	}

	@Override
	protected int getBlockLightLevel(PerelesnykEntity e, net.minecraft.core.BlockPos p) {
		return 15;
	}

	@Override
	public ResourceLocation getTextureLocation(PerelesnykEntity e) {
		return TEXTURE;
	}
}
