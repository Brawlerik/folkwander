package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LevelRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.mcreator.mythologyolenchik.settlement.SettlementContent;
import net.mcreator.mythologyolenchik.settlement.Thimbles;
import net.mcreator.mythologyolenchik.settlement.MillGuestEntity;
import net.mcreator.mythologyolenchik.settlement.MillEntity;
import net.mcreator.mythologyolenchik.client.model.MillGuestModel;

/** Млин, що встає на центральній палі, і нечисть корчми «Млин». */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class MillRenderers {
	private static final String[] KINDS = {"boots", "scarecrow", "crow", "witch", "broom", "cyclops", "piglet", "pig", "black", "shaggy", "host", "dulia", "round",
			"shuler", "troll"};
	private static final ResourceLocation[] TEX = new ResourceLocation[KINDS.length];
	/** Три різні відьми: текстура за id. */
	private static final ResourceLocation[] WITCH_TEX = {new ResourceLocation("mythology_olenchik", "textures/entities/mill_guest_witch.png"),
			new ResourceLocation("mythology_olenchik", "textures/entities/mill_guest_witch_1.png"),
			new ResourceLocation("mythology_olenchik", "textures/entities/mill_guest_witch_2.png")};
	private static final ResourceLocation THIMBLE_TEX = new ResourceLocation("mythology_olenchik", "textures/entities/mill_thimble.png");
	static {
		for (int i = 0; i < KINDS.length; i++)
			TEX[i] = new ResourceLocation("mythology_olenchik", "textures/entities/mill_guest_" + KINDS[i] + ".png");
	}

	@SubscribeEvent
	public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
		event.registerLayerDefinition(MillGuestModel.LAYERS[0], MillGuestModel::createBodyLayer0);
		event.registerLayerDefinition(MillGuestModel.LAYERS[1], MillGuestModel::createBodyLayer1);
		event.registerLayerDefinition(MillGuestModel.LAYERS[2], MillGuestModel::createBodyLayer2);
		event.registerLayerDefinition(MillGuestModel.LAYERS[3], MillGuestModel::createBodyLayer3);
		event.registerLayerDefinition(MillGuestModel.LAYERS[4], MillGuestModel::createBodyLayer4);
		event.registerLayerDefinition(MillGuestModel.LAYERS[5], MillGuestModel::createBodyLayer5);
		event.registerLayerDefinition(MillGuestModel.LAYERS[6], MillGuestModel::createBodyLayer6);
		event.registerLayerDefinition(MillGuestModel.LAYERS[7], MillGuestModel::createBodyLayer7);
		event.registerLayerDefinition(MillGuestModel.LAYERS[8], MillGuestModel::createBodyLayer8);
		event.registerLayerDefinition(MillGuestModel.LAYERS[9], MillGuestModel::createBodyLayer9);
		event.registerLayerDefinition(MillGuestModel.LAYERS[10], MillGuestModel::createBodyLayer10);
		event.registerLayerDefinition(MillGuestModel.LAYERS[11], MillGuestModel::createBodyLayer11);
		event.registerLayerDefinition(MillGuestModel.LAYERS[12], MillGuestModel::createBodyLayer12);
		event.registerLayerDefinition(MillGuestModel.LAYERS[13], MillGuestModel::createBodyLayer13);
		event.registerLayerDefinition(MillGuestModel.LAYERS[MillGuestEntity.TROLL], MillGuestModel::createBodyLayerTroll);
		event.registerLayerDefinition(MillGuestModel.THIMBLE, MillGuestModel::createBodyLayer14);
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(SettlementContent.millGuest, GuestRenderer::new);
		event.registerBlockEntityRenderer(SettlementContent.scarecrowFigure, context -> {
			ModelPart figure = context.bakeLayer(MillGuestModel.LAYERS[MillGuestEntity.SCARECROW]);
			ModelPart all = figure.getChild("all");
			ModelPart forearm = all.getChild("body").getChild("right_arm").getChild("right_fore");
			forearm.getChild("mug").visible = false;
			forearm.getChild("dice").visible = false;
			all.getChild("body").getChild("head").getChild("lid").visible = false;
			return (block, partial, pose, buffers, light, overlay) -> {
				float yaw = block.getBlockState().getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot();
				pose.pushPose();
				pose.translate(.5, 0, .5);
				pose.mulPose(Axis.YP.rotationDegrees(180 - yaw));
				pose.scale(-1, -1, 1);
				pose.translate(0, -1.5, 0);
				figure.render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEX[MillGuestEntity.SCARECROW])), light, overlay);
				pose.popPose();
			};
		});
		event.registerEntityRenderer(SettlementContent.mill, MillRenderer::new);
		event.registerEntityRenderer(SettlementContent.ship, ShipRenderer::new);
	}

	static class GuestRenderer extends MobRenderer<MillGuestEntity, MillGuestModel> {
		private final MillGuestModel[] models = new MillGuestModel[KINDS.length];
		private final ModelPart cup, ball;
		private final float[] cups = new float[10];

		GuestRenderer(EntityRendererProvider.Context ctx) {
			super(ctx, new MillGuestModel(ctx.bakeLayer(MillGuestModel.LAYERS[0]), 0), 0.4F);
			models[0] = model;
			for (int i = 1; i < KINDS.length; i++)
				models[i] = new MillGuestModel(ctx.bakeLayer(MillGuestModel.LAYERS[i]), i);
			ModelPart th = ctx.bakeLayer(MillGuestModel.THIMBLE);
			cup = th.getChild("cup");
			ball = th.getChild("ball");
		}

		@Override
		public void render(MillGuestEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
			int k = Math.floorMod(e.kind(), KINDS.length);
			model = models[k];
			shadowRadius = k == MillGuestEntity.CROW ? 0.15F : k == MillGuestEntity.BROOM ? 0F : k == MillGuestEntity.TROLL ? 0.8F : k == MillGuestEntity.ROUND || k == MillGuestEntity.PIG ? 0.5F : 0.35F;
			super.render(e, yaw, pt, pose, buffers, light);
			if (k == MillGuestEntity.SHULER && e.table() != null)
				thimbles(e, pt, pose, buffers);
		}

		/** Три ковпачки й кулька на бочці — у світових координатах бочки, відносно поточного місця біса. */
		private void thimbles(MillGuestEntity e, float pt, PoseStack pose, MultiBufferSource buffers) {
			BlockPos table = e.table();
			Vec3 top = Thimbles.top(table), r = Thimbles.right(e, table), f = Thimbles.forward(e, table);
			double ex = Mth.lerp(pt, e.xo, e.getX()), ey = Mth.lerp(pt, e.yo, e.getY()), ez = Mth.lerp(pt, e.zo, e.getZ());
			Thimbles.cups(e, Thimbles.phaseTime(e, e.tickCount + pt), cups);
			int light = LevelRenderer.getLightColor(e.level(), table.above());
			VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(THIMBLE_TEX));
			float yawDeg = (float) (Mth.atan2(f.x, f.z) * Mth.RAD_TO_DEG);
			for (int c = 0; c < 4; c++) {
				boolean isBall = c == 3;
				if (isBall && cups[9] < 0)
					continue;
				double along = isBall ? (cups[9] - 1) * Thimbles.SPACING : cups[c * 3] * Thimbles.SPACING;
				double fw = isBall ? 0 : cups[c * 3 + 1] * Thimbles.SPACING * 0.5;
				double up = isBall ? 0 : cups[c * 3 + 2];
				Vec3 p = top.add(r.scale(along)).add(f.scale(fw)).add(0, up, 0);
				pose.pushPose();
				pose.translate(p.x - ex, p.y - ey, p.z - ez);
				pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
				// шар зроблено як модель істоти (низ на y=24, вісь y донизу) — перевернути й опустити
				pose.scale(-1, -1, 1);
				pose.translate(0, -1.5, 0);
				(isBall ? ball : cup).render(pose, vc, light, OverlayTexture.NO_OVERLAY);
				pose.popPose();
			}
		}

		@Override
		protected void scale(MillGuestEntity e, PoseStack pose, float pt) {
			float s = switch (e.kind()) {
				case MillGuestEntity.CROW -> 1.3F;
				case MillGuestEntity.BOOTS -> 1.0F;
				case MillGuestEntity.TROLL -> 1.5F;
				default -> 1.0F;
			};
			pose.scale(s, s, s);
		}

		@Override
		public ResourceLocation getTextureLocation(MillGuestEntity e) {
			if (e.kind() == MillGuestEntity.WITCH)
				return WITCH_TEX[Math.floorMod(e.getId(), 3)];
			return TEX[Math.floorMod(e.kind(), KINDS.length)];
		}

		@Override
		protected boolean shouldShowName(MillGuestEntity e) {
			return false;
		}
	}

	/** Млин у повітрі: ті самі блоки, що стояли у світі, — на одній палі, з обертом довкола себе й колесом, що крутиться. */
	static class MillRenderer extends EntityRenderer<MillEntity> {
		MillRenderer(EntityRendererProvider.Context ctx) {
			super(ctx);
			shadowRadius = 0;
		}

		@Override
		public void render(MillEntity e, float yaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
			BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
			float t = e.age() + pt, lift = MillEntity.lift(t), spin = MillEntity.spin(t), wheel = t * 4F;
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(switch (e.facing()) {
				case EAST -> -90F;
				case SOUTH -> 180F;
				case WEST -> 90F;
				default -> 0F;
			}));
			// Одна нерухома центральна паля: від землі рівно до низу підлоги.
			if (lift > 0) {
				pose.pushPose();
				pose.translate(4.5, 0, 3.5);
				pose.scale(1F, lift, 1F);
				blocks.renderSingleBlock(Blocks.DARK_OAK_LOG.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
				pose.popPose();
			}
			// оберт довкола середини хати (x 0..10, z 0..8 → середина 5.5, 4.5 у клітинках; мінус пів блока — початок у центрі блока)
			pose.translate(5.0, lift, 4.0);
			pose.mulPose(Axis.YP.rotationDegrees(-spin));
			pose.translate(-5.0, 0, -4.0);
			for (MillEntity.Piece p : e.pieces()) {
				pose.pushPose();
				if (p.x() == 12) {
					// колесо крутиться довкола осі (центр — блок y=1, z=4)
					pose.translate(0, 1.5, 4.0);
					pose.mulPose(Axis.XP.rotationDegrees(wheel));
					pose.translate(0, -1.5, -4.0);
				}
				pose.translate(p.x() - 0.5, p.y(), p.z() - 0.5);
				blocks.renderSingleBlock(p.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
				pose.popPose();
			}
			pose.popPose();
			super.render(e, yaw, pt, pose, buffers, light);
		}

		@Override
		public ResourceLocation getTextureLocation(MillEntity e) {
			return InventoryMenu.BLOCK_ATLAS;
		}
	}
}
