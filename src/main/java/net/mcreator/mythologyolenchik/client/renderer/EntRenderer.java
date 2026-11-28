package net.mcreator.mythologyolenchik.client.renderer;

import org.joml.Matrix3f;
import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import net.mcreator.mythologyolenchik.forest.ForestEnt;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

/**
 * Ент — це справжнє дерево з блоків: ті самі колоди й листя, що стояли в лісі (сервер передає форму дерева),
 * а з-під стовбура виростають дерев'яні ноги, з боків — руки-гілки. Коли ент завмирає «деревом», ноги втягуються,
 * стовбур сідає на землю, руки ховаються в крону, а саме дерево стає по сітці світу — і від звичайного його не відрізнити.
 * Блоки малюються як падаючий блок: зі світовим освітленням і кольором листя біоному.
 */
public class EntRenderer extends EntityRenderer<ForestEnt> {
	private static final ResourceLocation FACE = new ResourceLocation("mythology_olenchik", "textures/entities/forest_ent_face.png");
	private static final ResourceLocation MOUTH = new ResourceLocation("mythology_olenchik", "textures/entities/forest_ent_mouth.png");
	private static final ResourceLocation EYES = new ResourceLocation("mythology_olenchik", "textures/entities/forest_ent_eyes.png");
	private static final float LEG = 1.3F;

	private final BlockRenderDispatcher blocks;

	public EntRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		blocks = ctx.getBlockRenderDispatcher();
		shadowRadius = 0.8F;
	}

	@Override
	public ResourceLocation getTextureLocation(ForestEnt e) {
		return TextureAtlas.LOCATION_BLOCKS;
	}

	@Override
	public void render(ForestEnt e, float yaw, float pt, PoseStack pose, MultiBufferSource buf, int light) {
		ForestEnt.Shape shape = e.shape();
		float t = Mth.clamp(Mth.lerp(pt, e.treeO, e.tree), 0, 1);
		float ease = t * t * (3 - 2 * t);
		float sink = Mth.lerp(pt, e.sinkO, e.sink);
		float eyes = Mth.lerp(pt, e.eyesO, e.eyes);
		float age = e.tickCount + pt;
		float walkAmt = Math.min(1, e.walkAnimation.speed(pt)) * (1 - ease);
		float phase = e.walkAnimation.position(pt) * 0.6F;
		float bodyYaw = Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot);
		// стаючи деревом, крона доповертається до сітки світу
		float geoYaw = bodyYaw + Mth.wrapDegrees(ForestEnt.quarter(bodyYaw) - bodyYaw) * ease;
		// удари: замах гілкою над головою, різкий удар униз, відновлення (ForestEnt.STRIKE / SLAM / STOMP)
		int act = e.actKind();
		float p = e.actProgress(pt);
		float armL = 0, armR = 0, pitch = 0, hop = 0;
		if (act == ForestEnt.STRIKE) {
			armR = swing(p, 0.5F);
			armL = -0.15F * Mth.sin(p * Mth.PI);
			pitch = lean(p, 0.5F) * 0.5F;
		} else if (act == ForestEnt.SLAM) {
			armL = armR = swing(p, 0.58F);
			pitch = lean(p, 0.58F);
		} else if (act == ForestEnt.STOMP) {
			armL = armR = 0.3F * Mth.sin(p * Mth.PI);
			// підскакує всім тілом і всією вагою б'є в землю
			hop = p < 0.4F ? 0.3F * smooth(p / 0.4F) : p < 0.55F ? 0.3F * (1 - sq((p - 0.4F) / 0.15F)) : 0;
			pitch = lean(p, 0.55F) * 0.5F;
		}
		float slam = Math.max(0, Math.max(armL, armR)) / 1.25F;
		float shake = sink * (1 - sink) * 4 + (e.wakeTicks() > 0 ? 0.7F : 0) + e.hurtTime / 10F * 0.5F;
		float jx = Mth.sin(age * 2.3F) * 0.035F * shake, jz = Mth.cos(age * 2.9F) * 0.035F * shake;
		float legLen = LEG * (1 - ease);
		float bob = -Math.abs(Mth.cos(phase)) * 0.07F * walkAmt;
		float hip = Math.max(0, legLen + bob);
		double x = Mth.lerp(pt, e.xo, e.getX()), z = Mth.lerp(pt, e.zo, e.getZ());
		float sx = (float) ((Mth.floor(x) + 0.5 - x) * ease), sz = (float) ((Mth.floor(z) + 0.5 - z) * ease);
		float fall = e.deathTime > 0 ? Math.min(1, Mth.sqrt((e.deathTime + pt - 1) / 20F * 1.6F)) : 0;
		RandomSource rand = RandomSource.create();
		BlockPos at = e.blockPosition();

		pose.pushPose();
		pose.translate(sx + jx, hop * (1 - ease), sz + jz);
		if (fall > 0) {
			pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
			pose.mulPose(Axis.XP.rotationDegrees(-fall * 88));
			pose.mulPose(Axis.YP.rotationDegrees(bodyYaw));
		}

		// ---------- ноги (у рамці тіла)
		if (ease < 0.97F) {
			pose.pushPose();
			pose.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
			for (int side = -1; side <= 1; side += 2)
				leg(pose, buf, e, shape, at, rand, side, hip, legLen, phase + (side > 0 ? 0 : Mth.PI), walkAmt, ease);
			pose.popPose();
		}

		// ---------- стовбур із кроною (у рамці дерева)
		pose.pushPose();
		pose.translate(0, hip, 0);
		pose.mulPose(Axis.YP.rotationDegrees(-geoYaw));
		pose.mulPose(Axis.ZP.rotation(Mth.sin(phase) * 0.05F * walkAmt));
		pose.mulPose(Axis.XP.rotation(0.07F * walkAmt + pitch * (1 - ease)));
		float armY = Mth.clamp(shape.crown - 0.55F, 1.3F, 2.6F);
		if (ease < 0.97F)
			for (int side = -1; side <= 1; side += 2)
				arm(pose, buf, e, shape, at, rand, side, armY, phase + (side > 0 ? Mth.PI : 0), walkAmt, ease, side > 0 ? armR : armL, age);
		if (eyes > 0.02F)
			face(pose, buf, Mth.clamp(shape.crown - 1, 1, 2), eyes, slam, e, age, light);

		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(shape.rest));
		float swayX = (Mth.sin(age * 0.05F + e.getId()) * 0.012F - 0.05F * walkAmt) * (1 - ease);
		float swayZ = Mth.cos(age * 0.043F + e.getId() * 0.7F) * 0.012F * (1 - ease) + Mth.sin(phase) * 0.03F * walkAmt;
		for (int pass = 0; pass < 2; pass++) {
			pose.pushPose();
			if (pass == 1) {
				pose.translate(0, shape.crown, 0);
				pose.mulPose(Axis.XP.rotation(swayX));
				pose.mulPose(Axis.ZP.rotation(swayZ));
				pose.translate(0, -shape.crown, 0);
			}
			for (int i = 0; i < shape.states.length; i++) {
				if ((shape.y[i] >= shape.crown) != (pass == 1))
					continue;
				pose.pushPose();
				pose.translate(shape.x[i] - 0.5F, shape.y[i], shape.z[i] - 0.5F);
				block(pose, buf, e, shape.states[i], at.offset(shape.x[i], shape.y[i] + Math.round(hip), shape.z[i]), rand);
				pose.popPose();
			}
			pose.popPose();
		}
		pose.popPose();
		pose.popPose();
		pose.popPose();
		shadowRadius = 0.8F * (1 - ease);
		super.render(e, yaw, pt, pose, buf, light);
	}

	/** 0 → замах (1.25 — гілка над головою) → різкий удар униз (0.3 у мить удару) → спокій. */
	private static float swing(float p, float hit) {
		float wind = hit - 0.16F;
		if (p <= 0 || p >= 1)
			return 0;
		if (p < wind)
			return 1.25F * smooth(p / wind);
		if (p < hit)
			return 1.25F - 0.95F * sq((p - wind) / (hit - wind));
		return 0.3F * (1 - smooth((p - hit) / (1 - hit)));
	}

	/** Нахил корпусу: відхиляється назад на замаху, падає вперед разом з ударом. */
	private static float lean(float p, float hit) {
		float wind = hit - 0.16F;
		if (p <= 0 || p >= 1)
			return 0;
		if (p < wind)
			return -0.12F * p / wind;
		if (p < hit)
			return -0.12F + 0.42F * sq((p - wind) / (hit - wind));
		return 0.3F * (1 - smooth((p - hit) / (1 - hit)));
	}

	private static float smooth(float k) {
		return k * k * (3 - 2 * k);
	}

	private static float sq(float k) {
		return k * k;
	}

	private void leg(PoseStack pose, MultiBufferSource buf, ForestEnt e, ForestEnt.Shape shape, BlockPos at, RandomSource rand, int side, float hip,
			float legLen, float ph, float walk, float ease) {
		float bend = 0.22F;
		float foot = 0.18F * (1 - ease);
		float seg = Math.max(0.01F, (legLen - foot) / (2 * Mth.cos(bend)));
		float swing = Mth.sin(ph) * 0.5F * walk;
		float lift = Math.max(0, Mth.cos(ph)) * 0.75F * walk;
		float thigh = -(bend + swing) - lift * 0.35F;
		float knee = 2 * bend + lift;
		float w = 0.44F * (1 - ease * 0.5F);
		pose.pushPose();
		pose.translate(side * 0.25F, hip, 0);
		pose.mulPose(Axis.XP.rotation(thigh));
		box(pose, buf, e, shape.log, at, rand, w, seg, w);
		pose.translate(0, -seg, 0);
		pose.mulPose(Axis.XP.rotation(knee));
		box(pose, buf, e, shape.log, at, rand, w * 0.86F, seg + 0.04F, w * 0.86F);
		pose.translate(0, -seg, 0);
		// ступня — корч, що тримається рівно над землею; пальці — короткі корені
		pose.mulPose(Axis.XP.rotation(-(thigh + knee) - Math.max(0, Mth.sin(ph)) * 0.3F * walk));
		pose.pushPose();
		pose.translate(-w * 0.55F, -foot, -0.2F);
		pose.scale(w * 1.1F, foot + 0.02F, 0.62F);
		block(pose, buf, e, shape.lying(), at, rand);
		pose.popPose();
		for (int toe = -1; toe <= 1; toe += 2) {
			pose.pushPose();
			pose.translate(toe * 0.12F, -foot * 0.55F, 0.4F);
			pose.mulPose(Axis.YP.rotation(toe * 0.35F));
			pose.mulPose(Axis.XP.rotation(0.45F));
			pose.translate(-0.05F, -0.05F, 0);
			pose.scale(0.1F, 0.1F, 0.3F * (1 - ease));
			block(pose, buf, e, shape.lying(), at, rand);
			pose.popPose();
		}
		pose.popPose();
	}

	private void arm(PoseStack pose, MultiBufferSource buf, ForestEnt e, ForestEnt.Shape shape, BlockPos at, RandomSource rand, int side, float y,
			float ph, float walk, float ease, float slam, float age) {
		float grow = 1 - ease;
		float sway = Mth.sin(age * 0.06F + side) * 0.05F;
		pose.pushPose();
		pose.translate(side * 0.47F, y, 0);
		// у позі дерева руки здіймаються в крону, як звичайні гілки
		pose.mulPose(Axis.ZP.rotation(side * (0.38F + sway + ease * 2.3F)));
		pose.mulPose(Axis.XP.rotation(-Mth.sin(ph) * 0.45F * walk - slam * 2.1F));
		float upper = 0.85F * grow;
		box(pose, buf, e, shape.log, at, rand, 0.3F, upper, 0.3F);
		pose.translate(0, -upper, 0);
		pose.mulPose(Axis.XP.rotation(-0.55F - Math.max(0, Math.min(1, slam)) * 0.5F));
		float lower = 0.72F * grow;
		box(pose, buf, e, shape.log, at, rand, 0.24F, lower, 0.24F);
		pose.translate(0, -lower, 0);
		// пальці-сучки
		for (int f = -1; f <= 1; f++) {
			pose.pushPose();
			pose.mulPose(Axis.ZP.rotation(f * 0.45F));
			pose.mulPose(Axis.XP.rotation(-0.25F + Math.abs(f) * 0.15F + slam * 0.4F));
			box(pose, buf, e, shape.log, at, rand, 0.09F, 0.42F * grow, 0.09F);
			pose.popPose();
		}
		// жмут листя на зап'ясті
		pose.pushPose();
		pose.translate(-0.3F * grow, -0.05F, -0.3F * grow);
		pose.scale(0.6F * grow, 0.45F * grow, 0.6F * grow);
		block(pose, buf, e, shape.leaves, at, rand);
		pose.popPose();
		pose.popPose();
	}

	/** Колода, що звисає з точки кріплення: x/z від -w/2 до w/2, y від -len до 0. */
	private void box(PoseStack pose, MultiBufferSource buf, ForestEnt e, BlockState st, BlockPos at, RandomSource rand, float w, float len, float d) {
		if (len <= 0.01F)
			return;
		pose.pushPose();
		pose.translate(-w / 2, -len, -d / 2);
		pose.scale(w, len, d);
		block(pose, buf, e, st, at, rand);
		pose.popPose();
	}

	private void block(PoseStack pose, MultiBufferSource buf, ForestEnt e, BlockState st, BlockPos pos, RandomSource rand) {
		var model = blocks.getBlockModel(st);
		long seed = st.getSeed(pos);
		for (RenderType rt : model.getRenderTypes(st, RandomSource.create(seed), ModelData.EMPTY))
			blocks.getModelRenderer().tesselateBlock(e.level(), model, st, pos, pose, buf.getBuffer(rt), false, rand, seed, OverlayTexture.NO_OVERLAY,
					ModelData.EMPTY, rt);
	}

	/** Обличчя, вирізане в корі: брови й западини очей, щілина рота, що розкривається при ударі; очі світяться. */
	private void face(PoseStack pose, MultiBufferSource buf, int fy, float eyes, float slam, ForestEnt e, float age, int light) {
		float a = Mth.clamp(eyes * 1.6F, 0, 1);
		float zf = 0.5F + 0.004F;
		quad(pose, buf.getBuffer(RenderType.entityTranslucent(FACE)), -0.5F, fy, 0.5F, fy + 1, zf, 1, 1, 1, a, light);
		float open = Mth.clamp(slam * 1.4F + (e.wakeTicks() > 0 ? 0.55F + 0.35F * Mth.sin(age * 0.9F) : 0) + e.hurtTime / 10F * 0.7F, 0, 1);
		float mh = 0.07F + 0.2F * open;
		float my = fy + 0.27F;
		quad(pose, buf.getBuffer(RenderType.entityTranslucent(MOUTH)), -0.3F, my - mh / 2, 0.3F, my + mh / 2, zf + 0.001F, 1, 1, 1, a, light);
		float k = eyes * (0.85F + 0.15F * Mth.sin(age * 0.31F)) * (e.hurtTime > 0 ? 1.3F : 1);
		quad(pose, buf.getBuffer(RenderType.eyes(EYES)), -0.5F, fy, 0.5F, fy + 1, zf + 0.002F, k, k, k, 1, 0xF000F0);
	}

	private static void quad(PoseStack pose, VertexConsumer vc, float x0, float y0, float x1, float y1, float z, float r, float g, float b, float a, int light) {
		Matrix4f m = pose.last().pose();
		Matrix3f n = pose.last().normal();
		vc.vertex(m, x0, y0, z).color(r, g, b, a).uv(0, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
		vc.vertex(m, x1, y0, z).color(r, g, b, a).uv(1, 1).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
		vc.vertex(m, x1, y1, z).color(r, g, b, a).uv(1, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
		vc.vertex(m, x0, y1, z).color(r, g, b, a).uv(0, 0).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 0, 1).endVertex();
	}
}
