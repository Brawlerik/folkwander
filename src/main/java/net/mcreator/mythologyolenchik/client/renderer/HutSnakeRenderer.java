package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import com.mojang.blaze3d.vertex.PoseStack;

import net.mcreator.mythologyolenchik.hut.HutSnakeEntity;
import net.mcreator.mythologyolenchik.client.model.HutSnakeModel;

/** Хатній вуж — трохи менший за модель, щоб був завдовжки з метр. */
public class HutSnakeRenderer extends MobRenderer<HutSnakeEntity, HutSnakeModel> {
	private static final ResourceLocation TEX = new ResourceLocation("mythology_olenchik", "textures/entities/hut_snake.png");

	public HutSnakeRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HutSnakeModel(ctx.bakeLayer(HutSnakeModel.LAYER)), 0.2F);
	}

	@Override
	protected void scale(HutSnakeEntity e, PoseStack pose, float partialTicks) {
		pose.scale(0.8F, 0.8F, 0.8F);
	}

	/** Удавана смерть: вуж перевертається черевом догори (і назад) — поворот довкола хребта, а не стрибок. */
	@Override
	protected void setupRotations(HutSnakeEntity e, PoseStack pose, float bob, float yaw, float pt) {
		super.setupRotations(e, pose, bob, yaw, pt);
		float f = e.blend(HutSnakeEntity.FEIGN, pt);
		if (f > 0 && e.deathTime == 0) {
			pose.translate(0, 0.13F * f, 0);
			pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(180F * f));
		}
		// пливе — тіло лежить на поверхні, пірнає — йде під воду
		if (e.isInWater())
			pose.translate(0, -0.25F * e.blend(HutSnakeEntity.DIVE, pt), 0);
	}

	@Override
	protected float getFlipDegrees(HutSnakeEntity e) {
		return 180F; // мертвий вуж перевертається черевцем догори
	}

	@Override
	public ResourceLocation getTextureLocation(HutSnakeEntity e) {
		return TEX;
	}
}
