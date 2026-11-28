package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.mcreator.mythologyolenchik.client.model.UpyrModel;
import net.mcreator.mythologyolenchik.settlement.GraveContent;
import net.mcreator.mythologyolenchik.settlement.UpyrEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Упир: у труні лежить горілиць; очі тліють червоним у темряві. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class UpyrRenderer extends MobRenderer<UpyrEntity, UpyrModel> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("mythology_olenchik", "textures/entities/upyr.png");
	private static final RenderType EYES = RenderType.eyes(new ResourceLocation("mythology_olenchik", "textures/entities/upyr_eyes.png"));

	public UpyrRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new UpyrModel(ctx.bakeLayer(UpyrModel.LAYER)), 0.45F);
		addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}

			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, UpyrEntity e, float a, float b, float c, float d, float e2, float f) {
				if (e.state() != UpyrEntity.SLEEP)
					super.render(pose, buffers, light, e, a, b, c, d, e2, f);
			}
		});
	}

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(UpyrModel.LAYER, UpyrModel::createBodyLayer);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(GraveContent.upyr, UpyrRenderer::new);
	}

	@Override
	protected void setupRotations(UpyrEntity e, PoseStack pose, float bob, float yaw, float partial) {
		super.setupRotations(e, pose, bob, yaw, partial);
		if (e.state() == UpyrEntity.SLEEP) {
			// горілиць: голова до узголів'я, тіло над дном труни
			pose.translate(0, 0.42, 0);
			pose.mulPose(Axis.XP.rotationDegrees(-90));
			pose.translate(0, -0.95, 0);
		}
	}

	@Override
	public ResourceLocation getTextureLocation(UpyrEntity e) {
		return TEXTURE;
	}
}
