package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.Minecraft;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.PoseStack;

import net.mcreator.mythologyolenchik.decor.RotorBlockEntity;
import net.mcreator.mythologyolenchik.decor.RotorBlock;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

/** Крила вітряка крутяться, журавель над криницею гойдається. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class DecorRenderers {
	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(DecorBlocks.ROTOR_ENTITY, Rotor::new);
		event.registerBlockEntityRenderer(net.mcreator.mythologyolenchik.settlement.SettlementContent.signpostEntity, SignpostRenderer::new);
		event.registerBlockEntityRenderer(net.mcreator.mythologyolenchik.decor.MillMechanisms.ROTORS, Rotor::new);
	}

	private static final net.minecraft.resources.ResourceLocation POLE = new net.minecraft.resources.ResourceLocation("mythology_olenchik", "block/zhuravel_pole"),
			ROPE = new net.minecraft.resources.ResourceLocation("mythology_olenchik", "block/zhuravel_rope"),
			BUCKET = new net.minecraft.resources.ResourceLocation("mythology_olenchik", "block/zhuravel_bucket");

	/** Частини журавля (див. blockbench/well_gen.py) — окремі моделі, які рендерер складає сам. */
	@SubscribeEvent
	public static void models(net.minecraftforge.client.event.ModelEvent.RegisterAdditional event) {
		event.register(POLE);
		event.register(ROPE);
		event.register(BUCKET);
	}

	private static float smooth(float x) {
		x = Math.max(0, Math.min(1, x));
		return x * x * (3 - 2 * x);
	}

	/**
	 * Журавель: жердина з противагою, на кінці — мотузка з відром, що висить прямо донизу. Спокійно — противага внизу,
	 * відро над цямриною; коли хтось набирає воду — жердину тягнуть, відро йде в криницю, черпає й повільно виходить
	 * назад. true — намальовано (є всі частини).
	 */
	static boolean zhuravel(RotorBlockEntity be, BlockState st, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		var mm = Minecraft.getInstance().getModelManager();
		var pole = mm.getModel(POLE);
		var rope = mm.getModel(ROPE);
		var bucket = mm.getModel(BUCKET);
		if (pole == mm.getMissingModel() || rope == mm.getMissingModel() || bucket == mm.getMissingModel())
			return false;
		float t = be.getLevel().getGameTime() + pt + (be.getBlockPos().asLong() & 255);
		float rest = 24; // ТЗ IV.54: у спокої журавель нерухомий
		float a = rest, u = be.drawAge(pt);
		if (u >= 0) {
			if (u < 50)
				a = rest + (-18 - rest) * smooth(u / 50);
			else if (u < 80)
				a = -18 + 1.5F * (float) Math.sin((u - 50) * 0.4);
			else
				a = -18 + (rest + 18) * smooth((u - 80) / 70);
		}
		Direction f = st.getValue(HorizontalDirectionalBlock.FACING);
		float yaw = switch (f) {
			case EAST -> 90;
			case SOUTH -> 180;
			case WEST -> 270;
			default -> 0;
		};
		var mr = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
		var vc = buf.getBuffer(net.minecraft.client.renderer.RenderType.cutout());
		pose.pushPose();
		pose.translate(0.5, 0, 0.5);
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		pose.translate(-0.5, 0, -0.5);
		// жердина
		pose.pushPose();
		pose.translate(0.5, 1.5, 0.5);
		pose.mulPose(Axis.XP.rotationDegrees(a));
		pose.scale(2, 2, 2);
		pose.translate(-0.5, -1.5, -0.5);
		mr.renderModel(pose.last(), vc, st, pole, 1F, 1F, 1F, light, overlay, ModelData.EMPTY, net.minecraft.client.renderer.RenderType.cutout());
		pose.popPose();
		// кінець жердини, звідки звисає мотузка
		double ar = Math.toRadians(a), y0 = -0.125, z0 = -3.0;
		double tipY = 1.5 + y0 * Math.cos(ar) - z0 * Math.sin(ar), tipZ = 0.5 + y0 * Math.sin(ar) + z0 * Math.cos(ar);
		float ropeLen = 0.98F;
		pose.pushPose();
		pose.translate(0, tipY - ropeLen, tipZ - 0.5);
		pose.scale(1, ropeLen, 1);
		mr.renderModel(pose.last(), vc, st, rope, 1F, 1F, 1F, light, overlay, ModelData.EMPTY, net.minecraft.client.renderer.RenderType.cutout());
		pose.popPose();
		pose.pushPose();
		// відро трохи гойдається, коли його тягнуть
		float sway = u >= 0 ? 4F * (float) Math.sin(u * 0.3) * Math.max(0, 1 - u / 150F) : 0;
		pose.translate(0.5, tipY - ropeLen, tipZ);
		pose.mulPose(Axis.XP.rotationDegrees(sway));
		pose.translate(-0.5, -1, -0.5);
		mr.renderModel(pose.last(), vc, st, bucket, 1F, 1F, 1F, light, overlay, ModelData.EMPTY, net.minecraft.client.renderer.RenderType.cutout());
		pose.popPose();
		pose.popPose();
		return true;
	}

	public static class Rotor implements BlockEntityRenderer<RotorBlockEntity> {
		public Rotor(BlockEntityRendererProvider.Context ctx) {
		}

		@Override
		public void render(RotorBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
			BlockState st = be.getBlockState();
			if (!(st.getBlock() instanceof RotorBlock rb) || be.getLevel() == null)
				return;
			Direction f = st.getValue(HorizontalDirectionalBlock.FACING);
			float t = be.getLevel().getGameTime() + pt + (be.getBlockPos().asLong() & 255);
			pose.pushPose();
			if (rb.kind == 0 || rb.kind == 2) {
				boolean mechanism = st.is(net.mcreator.mythologyolenchik.decor.MillMechanisms.SAILS) || st.is(net.mcreator.mythologyolenchik.decor.MillMechanisms.WATER_WHEEL);
				float speed = rb.kind == 2 ? 0.7F : be.getLevel().isRaining() ? 2.4F : 1.2F;
				if (mechanism && !net.mcreator.mythologyolenchik.decor.MillMechanisms.turning(be.getLevel(), be.getBlockPos(), st))
					speed = 0;
				pose.translate(0.5, 0.5, 0.5);
				pose.mulPose(Axis.of(f.step()).rotationDegrees(mechanism ? be.rotation(pt, speed) : t * speed));
				float size = st.is(net.mcreator.mythologyolenchik.decor.MillMechanisms.SAILS) ? 3F : 2F;
				pose.scale(size, size, size);
				pose.translate(-0.5, -0.5, -0.5);
			} else {
				if (zhuravel(be, st, pt, pose, buf, light, overlay)) {
					pose.popPose();
					return;
				}
				float a = (float) Math.sin(t / 30.0) * 14F;
				pose.translate(0.5, 1.5, 0.5);
				pose.mulPose(Axis.of(f.getClockWise().step()).rotationDegrees(a));
				pose.scale(2, 2, 2);
				pose.translate(-0.5, -1.5, -0.5);
			}
			Minecraft.getInstance().getBlockRenderer().renderSingleBlock(st.setValue(RotorBlock.ROTOR, true), pose, buf, light, overlay, ModelData.EMPTY, null);
			pose.popPose();
		}

		@Override
		public boolean shouldRenderOffScreen(RotorBlockEntity be) {
			return true;
		}

		@Override
		public int getViewDistance() {
			return 128;
		}
	}
}
