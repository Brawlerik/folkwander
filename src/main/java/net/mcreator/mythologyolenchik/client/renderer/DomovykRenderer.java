
package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.RenderType;

import net.mcreator.mythologyolenchik.entity.DomovykEntity;
import net.mcreator.mythologyolenchik.client.model.DomovykModel;

/** Домовик: власна модель діда з анімаціями (client/model) і жовті очі, що світяться в темряві. */
public class DomovykRenderer extends MobRenderer<DomovykEntity, DomovykModel> {
	private static final ResourceLocation[] SHIRTS = new ResourceLocation[5];
	static {
		for (int i = 0; i < SHIRTS.length; i++)
			SHIRTS[i] = new ResourceLocation("mythology_olenchik:textures/entities/domovyk_" + i + ".png");
	}
	private static final ResourceLocation ANGRY = new ResourceLocation("mythology_olenchik:textures/entities/domovyk_angry.png");
	private static final RenderType EYES = RenderType.eyes(new ResourceLocation("mythology_olenchik:textures/entities/domovyk_eyes.png"));
	private static final RenderType ANGRY_EYES = RenderType.eyes(new ResourceLocation("mythology_olenchik:textures/entities/domovyk_angry_eyes.png"));

	public DomovykRenderer(EntityRendererProvider.Context context) {
		super(context, new DomovykModel(context.bakeLayer(DomovykModel.LAYER_LOCATION)), 0.3f);
		this.addLayer(new EyesLayer<>(this) {
			@Override
			public RenderType renderType() {
				return EYES;
			}

			@Override
			public void render(com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buf, int light, DomovykEntity e, float limb, float limbAmount, float partial, float age, float yaw, float pitch) {
				com.mojang.blaze3d.vertex.VertexConsumer vc = buf.getBuffer(e.isAngry() ? ANGRY_EYES : EYES);
				getParentModel().renderToBuffer(pose, vc, 15728640, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 1f, 1f, 1f, 1f);
			}
		});
	}

	@Override
	public ResourceLocation getTextureLocation(DomovykEntity entity) {
		if (entity.isAngry())
			return ANGRY;
		int shirt = entity.getIdentity().shirt;
		return SHIRTS[Math.floorMod(shirt, SHIRTS.length)];
	}

	/** Розлючений дід росте на очах (плавно). */
	@Override
	protected void scale(DomovykEntity entity, com.mojang.blaze3d.vertex.PoseStack pose, float partial) {
		float s = net.minecraft.util.Mth.lerp(partial, entity.angryScaleO, entity.angryScale);
		if (s > 1.001f)
			pose.scale(s, s, s);
	}

	/** Реєстрація шару моделі тут, бо файли init/* MCreator перегенеровує. */
	@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
	public static class Layers {
		@SubscribeEvent
		public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
			event.registerLayerDefinition(DomovykModel.LAYER_LOCATION, DomovykModel::createBodyLayer);
		}
	}
}
