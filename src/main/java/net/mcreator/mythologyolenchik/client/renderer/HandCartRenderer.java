package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import net.mcreator.mythologyolenchik.client.model.HandCartModel;
import net.mcreator.mythologyolenchik.settlement.HandCartEntity;

/** Ручний візок: модель плюс поклажа в кузові — 3×3 клітинки; блоки — кубиком, решта — купкою дрібних штук у межах клітинки. */
public class HandCartRenderer extends MobRenderer<HandCartEntity, HandCartModel> {
	private static final ResourceLocation TEXTURE = new ResourceLocation("mythology_olenchik:textures/entities/handcart.png");

	/** Купка в клітинці: {x, z, y} у пікселях моделі — чотири знизу, дві зверху; [6] — одна штука посередині. */
	private static final float[][] PILE = {{-0.8F, -1.1F, 0.7F}, {0.8F, -1.0F, 0.7F}, {-0.7F, 1.1F, 0.7F}, {0.8F, 1.0F, 0.7F}, {0, -0.4F, 1.7F}, {0.1F, 0.6F, 1.8F}, {0, 0, 0.8F}};

	public HandCartRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HandCartModel(ctx.bakeLayer(HandCartModel.LAYER_LOCATION)), 0.6F * HandCartEntity.SCALE);
		addLayer(new RenderLayer<HandCartEntity, HandCartModel>(this) {
			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, HandCartEntity cart, float limbSwing, float amount, float pt, float age, float headYaw,
					float headPitch) {
				pose.pushPose();
				getParentModel().body().translateAndRotate(pose);
				// кузов: усередині x −5..5, z −7..7 (пікселі моделі), дно на y = −2, борти на 4 px вище. Кожна з 9 клітинок —
				// 3.3×4.6 px: поклажа лежить у межах своєї клітинки купкою дрібних штук (не на бортах, не вище за борт)
				for (int i = 0; i < 9; i++) {
					ItemStack s = cart.shown(i);
					if (s.isEmpty())
						continue;
					int col = i % 3, row = i / 3;
					boolean block = s.getItem() instanceof BlockItem;
					pose.pushPose();
					pose.translate((col - 1) * 3.3F / 16F, -2F / 16F, (row - 1) * 4.6F / 16F);
					pose.mulPose(Axis.ZP.rotationDegrees(180)); // модель догори дриґом (y донизу) — назад до «вгору»
					int seed0 = i * 37 + cart.getId() * 101;
					if (block) {
						// гарбуз, кавун, сіно — один кубик на клітинку (3 px), рівно на дні
						pose.pushPose();
						pose.mulPose(Axis.YP.rotationDegrees(Math.floorMod(seed0 * 53, 30) - 15));
						pose.translate(0, 1.5F / 16F, 0);
						pose.scale(0.36F, 0.36F, 0.36F);
						Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, cart.level(), seed0);
						pose.popPose();
					} else {
						int c = s.getCount();
						int n = !s.isStackable() ? 1 : c >= 24 ? 6 : c >= 12 ? 5 : c >= 6 ? 4 : Math.max(1, Math.min(3, c));
						float sc = s.isStackable() ? 0.17F : 0.24F;
						for (int k = 0; k < n; k++) {
							float[] at = PILE[n == 1 ? 6 : k];
							int seed = seed0 + k * 19;
							pose.pushPose();
							pose.translate(at[0] / 16F, at[2] / 16F, at[1] / 16F);
							pose.mulPose(Axis.YP.rotationDegrees(Math.floorMod(seed * 53, 360)));
							// лежить, але не пласко: нахил 55..90° — у купки є об'єм і тінь
							pose.mulPose(Axis.XP.rotationDegrees(90 - Math.floorMod(seed * 29, 36)));
							pose.mulPose(Axis.ZP.rotationDegrees(Math.floorMod(seed * 17, 40) - 20));
							pose.scale(sc, sc, sc);
							Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, cart.level(), seed);
							pose.popPose();
						}
					}
					pose.popPose();
				}
				pose.popPose();
			}
		});
	}

	@Override
	protected void scale(HandCartEntity e, PoseStack pose, float pt) {
		pose.scale(HandCartEntity.SCALE, HandCartEntity.SCALE, HandCartEntity.SCALE);
	}

	@Override
	public ResourceLocation getTextureLocation(HandCartEntity e) {
		return TEXTURE;
	}

	@Override
	protected boolean shouldShowName(HandCartEntity e) {
		return false;
	}
}
