package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.mcreator.mythologyolenchik.village.ElderEntity;
import net.mcreator.mythologyolenchik.home.MouseEntity;
import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.client.model.MouseModel;
import net.mcreator.mythologyolenchik.client.model.ElderModel;

/** Рендерери миші й мудрого старця (зареєстровані тут, бо init/* MCreator перегенеровує). */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class HomeContentRenderers {
	private static final ResourceLocation[] MOUSE_TEXTURES = new ResourceLocation[] {new ResourceLocation("mythology_olenchik:textures/entities/mouse.png"),
			new ResourceLocation("mythology_olenchik:textures/entities/mouse_dark.png"), new ResourceLocation("mythology_olenchik:textures/entities/mouse_wood.png"),
			new ResourceLocation("mythology_olenchik:textures/entities/mouse_striped.png"), new ResourceLocation("mythology_olenchik:textures/entities/mouse_yellownecked.png"),
			new ResourceLocation("mythology_olenchik:textures/entities/mouse_harvest.png")};
	private static final ResourceLocation ELDER_TEXTURE = new ResourceLocation("mythology_olenchik:textures/entities/settler/naddnipro_m_old.png");

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(MouseModel.LAYER_LOCATION, MouseModel::createBodyLayer);
		event.registerLayerDefinition(ElderModel.LAYER_LOCATION, ElderModel::createBodyLayer);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(HomeContent.mouse, ctx -> new MobRenderer<MouseEntity, MouseModel>(ctx, new MouseModel(ctx.bakeLayer(MouseModel.LAYER_LOCATION)), 0.15F) {
			{
				// що миша несе в зубах
				addLayer(new RenderLayer<MouseEntity, MouseModel>(this) {
					@Override
					public void render(PoseStack pose, MultiBufferSource buffers, int light, MouseEntity mouse, float limbSwing, float limbSwingAmount, float partialTicks, float age,
							float headYaw, float headPitch) {
						ItemStack carried = mouse.getCarried();
						if (carried.isEmpty())
							return;
						pose.pushPose();
						getParentModel().translateToMouth(pose);
						pose.mulPose(Axis.XP.rotationDegrees(90));
						pose.scale(0.42F, 0.42F, 0.42F);
						ctx.getItemInHandRenderer().renderItem(mouse, carried, ItemDisplayContext.GROUND, false, pose, buffers, light);
						pose.popPose();
					}
				});
			}

			@Override
			protected void scale(MouseEntity m, PoseStack pose, float pt) {
				// пірнає в нору / визирає з неї; меншає, ніби ховається в темряву
				float s = m.sink(pt);
				if (s <= 0.001F)
					return;
				float k = s * s * (3 - 2 * s);
				// і в стіну хати, і в земляний горбик нірки — уперед, у темну арку (у нірку — ще трохи вниз)
				pose.translate(0, k * (m.burrowHole() ? 0.1F : 0.04F), -k * 0.32F);
				float sc = 1 - 0.75F * k;
				pose.scale(sc, sc, sc);
			}

			@Override
			public ResourceLocation getTextureLocation(MouseEntity entity) {
				return MOUSE_TEXTURES[Math.floorMod(entity.variant(), MOUSE_TEXTURES.length)];
			}
		});
		event.registerEntityRenderer(HomeContent.thrownHouseItem, net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
		event.registerEntityRenderer(HomeContent.elder, ctx -> new MobRenderer<ElderEntity, ElderModel>(ctx, new ElderModel(ctx.bakeLayer(ElderModel.LAYER_LOCATION)), 0.5F) {
			{
				addLayer(new CaneLayer.Elder(this, ctx.bakeLayer(CaneLayer.LAYER)));
			}

			@Override
			public ResourceLocation getTextureLocation(ElderEntity entity) {
				return ELDER_TEXTURE;
			}
		});
	}
}
