package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Direction;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.mcreator.mythologyolenchik.hut.HutShapes;
import net.mcreator.mythologyolenchik.hut.HutLadderBlock;
import net.mcreator.mythologyolenchik.hut.HutKind;
import net.mcreator.mythologyolenchik.hut.HutEntity;
import net.mcreator.mythologyolenchik.hut.HutWitchEntity;
import net.mcreator.mythologyolenchik.hut.HutContent;
import net.mcreator.mythologyolenchik.client.model.HutModelTwo;
import net.mcreator.mythologyolenchik.client.model.HutModelOne;
import net.mcreator.mythologyolenchik.client.model.HutModelFour;
import net.mcreator.mythologyolenchik.client.model.HutModelBoss;
import net.mcreator.mythologyolenchik.client.model.HutModelBase;

/**
 * Хатинка на ніжках: модель дає лише ноги (своя для кожного виду), а хату малюємо тими самими блоками,
 * що стояли у світі, — прив'язаними до кістки body. Коли хата стоїть на ногах будівлею, блоки вже у світі,
 * а тут малюються тільки ноги й драбина, що спускається / підіймається.
 */
public class HutRenderer extends MobRenderer<HutEntity, HutModelBase> {
	private static final String[] MODEL_KEY = {"one", "two", "four", "boss"};
	private static final String[] COLORS = {"yellow", "grey", "black", "rust"};
	private static final float[] SHADOW = {1.2F, 1.8F, 2.8F, 2.4F};
	private static final ResourceLocation[][] TEXTURES = new ResourceLocation[4][4];
	static {
		for (int k = 0; k < 4; k++)
			for (int c = 0; c < 4; c++)
				TEXTURES[k][c] = new ResourceLocation("mythology_olenchik",
						"textures/entities/chicken_hut_" + MODEL_KEY[k] + "_" + (k == HutKind.BOSS.ordinal() ? "swamp" : COLORS[c]) + ".png");
	}

	private final HutModelBase[] models;

	public HutRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new HutModelTwo(ctx.bakeLayer(HutModelTwo.LAYER_LOCATION)), 2.0F);
		models = new HutModelBase[] {new HutModelOne(ctx.bakeLayer(HutModelOne.LAYER_LOCATION)), model, new HutModelFour(ctx.bakeLayer(HutModelFour.LAYER_LOCATION)),
				new HutModelBoss(ctx.bakeLayer(HutModelBoss.LAYER_LOCATION))};
		addLayer(new RenderLayer<HutEntity, HutModelBase>(this) {
			@Override
			public void render(PoseStack pose, MultiBufferSource buffers, int light, HutEntity hut, float limbSwing, float limbSwingAmount, float partialTicks, float age,
					float headYaw, float headPitch) {
				HutModelBase m = getParentModel();
				BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
				pose.pushPose();
				m.root().translateAndRotate(pose);
				m.hutPart().translateAndRotate(pose);
				m.bodyPart().translateAndRotate(pose);
				// простір моделі перевернутий (y донизу) — повертаємо до світового: y догори, перед хати (двері) = +z
				pose.mulPose(Axis.XP.rotationDegrees(180));
				if (hut.carriesBlocks()) {
					for (HutEntity.Piece p : hut.pieces()) {
						pose.pushPose();
						pose.translate(p.x() - 0.5, p.y(), p.z() - 0.5);
						blocks.renderSingleBlock(p.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
						pose.popPose();
					}
					// бабуся їде в хаті — на своєму місці, гойдається разом із хатою
					for (HutWitchEntity w : hut.riders()) {
						org.joml.Vector3f st = w.seat();
						float sy = w.seatYaw();
						float br = w.yBodyRot, bro = w.yBodyRotO, hr = w.yHeadRot, hro = w.yHeadRotO, yr = w.getYRot(), yro = w.yRotO;
						w.yBodyRot = w.yBodyRotO = w.yHeadRot = w.yHeadRotO = w.yRotO = sy;
						w.setYRot(sy);
						pose.pushPose();
						pose.translate(st.x(), st.y(), st.z());
						Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(w).render(w, sy, partialTicks, pose, buffers, light);
						pose.popPose();
						w.yBodyRot = br;
						w.yBodyRotO = bro;
						w.yHeadRot = hr;
						w.yHeadRotO = hro;
						w.yRotO = yro;
						w.setYRot(yr);
					}
				} else if (hut.getState() != HutEntity.PERCHED) {
					// драбина розмотується з ґанку донизу (або змотується назад)
					HutKind k = hut.kind();
					int[] l = HutShapes.LADDER[k.ordinal()];
					int len = k.legBlocks();
					float shift = (1F - hut.ladderProgress()) * (len + 1);
					BlockState ladder = HutContent.ladder.defaultBlockState().setValue(HutLadderBlock.FACING, Direction.SOUTH);
					for (int i = 0; i <= len; i++) {
						float y = -i + shift;
						if (y > 0.01F)
							continue;
						pose.pushPose();
						pose.translate(l[0] - 0.5, y, l[1] - 0.5);
						blocks.renderSingleBlock(ladder, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
						pose.popPose();
					}
				}
				pose.popPose();
			}
		});
	}

	@Override
	public void render(HutEntity hut, float yaw, float partialTicks, PoseStack pose, MultiBufferSource buffers, int light) {
		int k = hut.kind().ordinal();
		model = models[k];
		shadowRadius = SHADOW[k];
		super.render(hut, yaw, partialTicks, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(HutEntity hut) {
		return legTexture(hut.kind(), hut.legColor());
	}

	static ResourceLocation legTexture(HutKind kind, int color) {
		return TEXTURES[kind.ordinal()][Math.floorMod(color, 4)];
	}

	@Override
	protected float getFlipDegrees(HutEntity entity) {
		return 0; // хата не перекидається
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
	public static class Registration {
		@SubscribeEvent
		public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
			event.registerLayerDefinition(HutModelOne.LAYER_LOCATION, HutModelOne::createBodyLayer);
			event.registerLayerDefinition(HutModelTwo.LAYER_LOCATION, HutModelTwo::createBodyLayer);
			event.registerLayerDefinition(HutModelFour.LAYER_LOCATION, HutModelFour::createBodyLayer);
			event.registerLayerDefinition(HutModelBoss.LAYER_LOCATION, HutModelBoss::createBodyLayer);
			event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.HutWitchModel.LAYERS[0], net.mcreator.mythologyolenchik.client.model.HutWitchModel::createBodyLayer0);
			event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.HutWitchModel.LAYERS[1], net.mcreator.mythologyolenchik.client.model.HutWitchModel::createBodyLayer1);
			event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.HutWitchModel.LAYERS[2], net.mcreator.mythologyolenchik.client.model.HutWitchModel::createBodyLayer2);
			event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.HutWitchModel.LAYERS[3], net.mcreator.mythologyolenchik.client.model.HutWitchModel::createBodyLayer3);
			event.registerLayerDefinition(net.mcreator.mythologyolenchik.client.model.HutSnakeModel.LAYER, net.mcreator.mythologyolenchik.client.model.HutSnakeModel::createBodyLayer);
		}

		@SubscribeEvent
		public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
			event.registerEntityRenderer(HutContent.chickenHut, HutRenderer::new);
			event.registerEntityRenderer(HutContent.witch, HutWitchRenderer::new);
			event.registerEntityRenderer(HutContent.snake, HutSnakeRenderer::new);
		}
	}
}
