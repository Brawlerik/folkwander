package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.client.model.GuardianModel;
import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.ForestGuardian;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Лісовий страж: кора за породою, очі світяться (згасають, коли він стоїть деревом); падає ниць, а не на бік. */
public class GuardianRenderer extends MobRenderer<ForestGuardian, GuardianModel> {
	private static final ResourceLocation[] SKINS = {ForestContent.id("textures/entities/forest_guardian_oak.png"),
			ForestContent.id("textures/entities/forest_guardian_birch.png"), ForestContent.id("textures/entities/forest_guardian_dark_oak.png"),
			ForestContent.id("textures/entities/forest_guardian_spruce.png")};
	private static final ResourceLocation EYES = ForestContent.id("textures/entities/forest_guardian_eyes.png");

	public GuardianRenderer(EntityRendererProvider.Context context) {
		super(context, new GuardianModel(context.bakeLayer(GuardianModel.LAYER)), 1.0F);
		addLayer(new Eyes(this));
	}

	@Override
	public ResourceLocation getTextureLocation(ForestGuardian e) {
		return SKINS[Mth.clamp(e.skin(), 0, 3)];
	}

	@Override
	protected RenderType getRenderType(ForestGuardian e, boolean visible, boolean translucent, boolean glowing) {
		// крона з просвітами — cutout
		return visible ? RenderType.entityCutoutNoCull(getTextureLocation(e)) : super.getRenderType(e, visible, translucent, glowing);
	}

	@Override
	protected void setupRotations(ForestGuardian e, PoseStack pose, float bob, float yaw, float pt) {
		pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
		if (e.deathTime > 0) {
			// падає вперед, як зрубане дерево, з прискоренням
			float f = Math.min(1, (e.deathTime + pt - 1) / 18F);
			pose.mulPose(Axis.XP.rotationDegrees(-f * f * 88));
		}
	}

	static final class Eyes extends RenderLayer<ForestGuardian, GuardianModel> {
		Eyes(RenderLayerParent<ForestGuardian, GuardianModel> parent) {
			super(parent);
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buf, int light, ForestGuardian e, float limb, float limbAmt, float pt, float age, float yaw,
				float pitch) {
			float k = getParentModel().eyes * (0.85F + 0.15F * Mth.sin(age * 0.23F));
			if (k <= 0.02F || e.deathTime > 0)
				return;
			getParentModel().renderToBuffer(pose, buf.getBuffer(RenderType.eyes(EYES)), 0xF000F0, OverlayTexture.NO_OVERLAY, k, k, k, 1);
		}
	}
}
