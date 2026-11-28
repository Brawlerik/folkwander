package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import net.mcreator.mythologyolenchik.client.model.StorkModel;
import net.mcreator.mythologyolenchik.settlement.StorkEntity;

/** Лелека: у польоті тіло нахиляється за набором висоти й кренится на поворотах; пташенята — сірі й менші. */
public class StorkRenderer extends MobRenderer<StorkEntity, StorkModel> {
	private static final ResourceLocation TEX = new ResourceLocation("mythology_olenchik:textures/entities/stork.png");
	private static final ResourceLocation CHICK = new ResourceLocation("mythology_olenchik:textures/entities/stork_chick.png");

	public StorkRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new StorkModel(ctx.bakeLayer(StorkModel.LAYER_LOCATION)), 0.4F);
	}

	@Override
	protected void scale(StorkEntity e, PoseStack pose, float pt) {
		float s = e.isBaby() ? 0.42F + 0.5F * e.growth() : 1.0F;
		pose.scale(s, s, s);
		shadowRadius = 0.4F * s;
	}

	@Override
	protected void setupRotations(StorkEntity e, PoseStack pose, float age, float yaw, float pt) {
		super.setupRotations(e, pose, age, yaw, pt);
		float air = e.blend(StorkModel.FLY, pt);
		if (air > 0.001F) {
			// центр маси — на рівні тіла, а не ніг
			pose.translate(0, 0.72, 0);
			pose.mulPose(Axis.ZP.rotation(e.bank(pt) * air));
			pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot()) * 0.8F * air));
			pose.translate(0, -0.72, 0);
		}
	}

	@Override
	public ResourceLocation getTextureLocation(StorkEntity e) {
		return e.isBaby() && e.growth() < 0.7F ? CHICK : TEX;
	}
}
