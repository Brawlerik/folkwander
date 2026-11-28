package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;

import net.mcreator.mythologyolenchik.hut.HutWitchEntity;
import net.mcreator.mythologyolenchik.client.model.HutWitchModel;

/** Хазяйки хатинок: своя модель на кожну бабу, текстура бабусі або відьми, у відьми світяться очі. */
public class HutWitchRenderer extends MobRenderer<HutWitchEntity, HutWitchModel> {
	private static final ResourceLocation[] GRANNY = new ResourceLocation[4], WITCH = new ResourceLocation[4], EYES = new ResourceLocation[4];
	static {
		for (int i = 0; i < 4; i++) {
			GRANNY[i] = new ResourceLocation("mythology_olenchik", "textures/entities/hut_witch_" + i + "_granny.png");
			WITCH[i] = new ResourceLocation("mythology_olenchik", "textures/entities/hut_witch_" + i + "_witch.png");
			EYES[i] = new ResourceLocation("mythology_olenchik", "textures/entities/hut_witch_" + i + "_eyes.png");
		}
	}

	private final HutWitchModel[] models = new HutWitchModel[4];

	public HutWitchRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HutWitchModel(ctx.bakeLayer(HutWitchModel.LAYERS[0]), 0), 0.45F);
		models[0] = model;
		for (int i = 1; i < 4; i++)
			models[i] = new HutWitchModel(ctx.bakeLayer(HutWitchModel.LAYERS[i]), i);
		addLayer(new RenderLayer<HutWitchEntity, HutWitchModel>(this) {
			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, HutWitchEntity e, float limbSwing, float limbSwingAmount, float partialTicks, float age,
					float headYaw, float headPitch) {
				if (!e.isWitchForm() || e.isInvisible())
					return;
				getParentModel().renderToBuffer(pose, buffers.getBuffer(RenderType.eyes(EYES[e.variant()])), 0xF00000, OverlayTexture.NO_OVERLAY, 1F, 1F, 1F, 1F);
			}
		});
	}

	@Override
	public void render(HutWitchEntity e, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
		model = models[e.variant()];
		super.render(e, yaw, partialTicks, pose, buffers, light);
	}

	/** У хаті на ходу її малює сама хата (разом із блоками), тут — ні. */
	@Override
	public boolean shouldRender(HutWitchEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
		return !e.inWalkingHut() && super.shouldRender(e, f, x, y, z);
	}

	@Override
	public ResourceLocation getTextureLocation(HutWitchEntity e) {
		return (e.isWitchForm() ? WITCH : GRANNY)[e.variant()];
	}
}
