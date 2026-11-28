package net.mcreator.mythologyolenchik.client.model;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;

import net.mcreator.mythologyolenchik.village.ElderEntity;

/**
 * Мудрий старець — та сама модель, що й у жителів селищ (SettlerModel), з текстурою старого наддніпрянця. Згорблений,
 * коліна вже не випростовуються; ходить повільно, човгаючи, руки заклавши за спину. Стоїть, склавши руки на животі:
 * гладить вуса, приставляє долоню до очей і вдивляється вдалину, випростовує натруджену спину, глибоко зітхає. Коли
 * розповідає — піднімає палець («ото ж бо!»), розводить долонею, киває; кліпає й ворушить губами.
 */
public class ElderModel extends HierarchicalModel<ElderEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "elder"), "main");
	public static final ResourceLocation TEXTURE = new ResourceLocation("mythology_olenchik:textures/entities/settler/naddnipro_m_old.png");
	private final ModelPart root, upper, head, brim, crown, cap, skirt, skirtFront, skirtBack, rightArm, leftArm, rightLeg, leftLeg;
	private final BendyLimb rArm = new BendyLimb(40, 16, -3, -2, -2, 4, 12, 4, false, 64, 80, 4, 4), lArm = new BendyLimb(40, 16, -1, -2, -2, 4, 12, 4, true, 64, 80, 4, 4),
			rLeg = new BendyLimb(0, 16, -2, 0, -2, 4, 12, 4, false, 64, 80, 6, 4), lLeg = new BendyLimb(0, 16, -2, 0, -2, 4, 12, 4, true, 64, 80, 6, 4);
	private float rightElbow, leftElbow, rightKnee, leftKnee, w;
	private final SettlerFace.Expr face = new SettlerFace.Expr();
	private final ModelPart[] blendParts;
	private final float[] ex = new float[4];

	private static final class State {
		final PoseBlend blend = new PoseBlend(6, 4);
		float talk, lastAge = -1e9F;
	}

	private static final Map<ElderEntity, State> STATES = new WeakHashMap<>();

	public ElderModel(ModelPart root) {
		this.root = root;
		this.upper = root.getChild("upper");
		this.head = upper.getChild("head");
		this.brim = head.getChild("brim");
		this.crown = head.getChild("crown");
		this.cap = head.getChild("cap");
		this.rightArm = upper.getChild("right_arm");
		this.leftArm = upper.getChild("left_arm");
		// шапки «в руці» зі спільної моделі жителя — у старця їх нема
		for (String fore : new String[] {"right_fore", "left_fore"}) {
			ModelPart arm = fore.startsWith("right") ? rightArm : leftArm;
			arm.getChild(fore).getChild("in").getAllParts().forEach(p -> p.visible = false);
		}
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
		this.skirt = root.getChild("skirt");
		this.skirtFront = root.getChild("skirt_front");
		this.skirtBack = root.getChild("skirt_back");
		// руки й ноги малює BendyLimb (згин у лікті й коліні)
		rightArm.skipDraw = leftArm.skipDraw = rightLeg.skipDraw = leftLeg.skipDraw = true;
		blendParts = new ModelPart[] {upper, head, rightArm, leftArm, rightLeg, leftLeg};
	}

	public static LayerDefinition createBodyLayer() {
		return SettlerModel.createBodyLayer();
	}

	@Override
	public ModelPart root() {
		return root;
	}

	private static float env(float u, float len, float in) {
		if (u <= 0 || u >= len)
			return 0;
		return PoseBlend.smooth(Math.min(u, len - u) / in);
	}

	private float mix(float a, float b) {
		return a + (b - a) * w;
	}

	private void rot(ModelPart p, float x, float y, float z) {
		p.xRot = mix(p.xRot, x);
		p.yRot = mix(p.yRot, y);
		p.zRot = mix(p.zRot, z);
	}

	@Override
	public void setupAnim(ElderEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		skirt.visible = skirtFront.visible = skirtBack.visible = false;
		brim.visible = false;
		crown.visible = false;
		cap.visible = true;
		face.clear();
		State st = STATES.computeIfAbsent(e, k -> new State());
		float dt = Mth.clamp(age - st.lastAge, 0, 5);
		st.lastAge = age;
		boolean talking = e.isTalking();
		st.talk += ((talking ? 1 : 0) - st.talk) * Math.min(1, dt * 0.1F);
		float talk = st.talk;
		float t = age + Math.floorMod(e.getId() * 131, 997);
		amount = Math.min(1, amount);
		float breath = Mth.sin(t * 0.055F);

		// постава: згорблений, коліна трохи зігнуті, голова витягнута вперед, щоб дивитися перед собою
		upper.xRot = 0.2F + 0.015F * breath;
		upper.y += 0.25F;
		rightKnee = leftKnee = 0.14F;
		rightLeg.xRot = leftLeg.xRot = -0.07F;
		head.yRot = headYaw * Mth.DEG_TO_RAD;
		head.xRot = headPitch * Mth.DEG_TO_RAD - 0.16F;
		head.z -= 0.6F;
		rightElbow = leftElbow = -0.15F;

		// хода: повільна, човгає дрібними кроками, з ноги на ногу переважується
		float ph = limbSwing * 0.6662F;
		float stepR = Mth.cos(ph) * 0.6F * amount, stepL = -stepR;
		rightLeg.xRot += stepR;
		leftLeg.xRot += stepL;
		rightKnee += 0.55F * Math.max(0, Mth.sin(ph)) * amount;
		leftKnee += 0.55F * Math.max(0, -Mth.sin(ph)) * amount;
		root.y += 0.35F * amount * Math.abs(Mth.cos(ph));
		upper.zRot = 0.07F * Mth.sin(ph) * amount;
		upper.yRot = 0.06F * Mth.sin(ph) * amount;
		head.zRot -= 0.05F * Mth.sin(ph) * amount;
		// у ході руки за спиною, стоячи — складені на животі
		float walking = PoseBlend.smooth((amount - 0.04F) / 0.25F), idle = 1 - walking;
		w = walking;
		rot(rightArm, 0.45F, 0.5F, 0.05F);
		rot(leftArm, 0.45F, -0.5F, -0.05F);
		rightElbow = mix(rightElbow, -0.02F);
		leftElbow = mix(leftElbow, -0.02F);
		rightArm.xRot += 0.05F * Mth.sin(ph) * amount;
		leftArm.xRot -= 0.05F * Mth.sin(ph) * amount;
		w = idle;
		rot(rightArm, -0.45F + 0.02F * breath, -0.34F, 0.05F);
		rot(leftArm, -0.45F + 0.02F * breath, 0.34F, -0.05F);
		rightElbow = mix(rightElbow, -1.15F);
		leftElbow = mix(leftElbow, -1.15F);

		float u = t % 720;
		// гладить вуса
		w = idle * env(u - 40, 100, 16) * (1 - talk);
		if (w > 0) {
			rot(rightArm, -0.95F, -0.45F, 0);
			rightElbow = mix(rightElbow, -2.05F + 0.18F * Mth.sin((u - 40) * 0.32F));
			head.xRot = mix(head.xRot, head.xRot - 0.08F);
			face.lid = Math.max(face.lid, 0.3F * w);
		}
		// долоню до очей — вдивляється вдалину, повільно водить головою
		w = idle * env(u - 220, 95, 16) * (1 - talk);
		if (w > 0) {
			rot(rightArm, -2.05F, -0.3F, 0);
			rightElbow = mix(rightElbow, -1.85F);
			head.yRot = mix(head.yRot, 0.55F * Mth.sin((u - 220) * 0.05F));
			head.xRot = mix(head.xRot, -0.12F);
			face.squint = Math.max(face.squint, 0.7F * w);
		}
		// випростовує спину: долоні на поперек, відхиляється назад
		w = idle * env(u - 400, 70, 14) * (1 - talk);
		if (w > 0) {
			upper.xRot = mix(upper.xRot, -0.1F);
			rot(rightArm, 0.35F, 0.45F, 0.15F);
			rot(leftArm, 0.35F, -0.45F, -0.15F);
			rightElbow = mix(rightElbow, -0.35F);
			leftElbow = mix(leftElbow, -0.35F);
			head.xRot = mix(head.xRot, -0.2F);
			face.lid = Math.max(face.lid, 0.5F * w);
		}
		// глибоко зітхає: плечі вгору й униз
		w = idle * env(u - 560, 60, 14);
		if (w > 0) {
			float s = Mth.sin((u - 560) / 60F * Mth.PI) * w;
			rightArm.y -= 0.7F * s;
			leftArm.y -= 0.7F * s;
			upper.xRot -= 0.08F * s;
		}

		// розповідає: то палець угору («ото ж бо!»), то розкрита долоня; кивує в такт
		w = talk;
		if (w > 0) {
			float k = PoseBlend.smooth(0.5F + 0.5F * Mth.sin(t * 0.035F) * 2.5F);
			float beat = Mth.sin(t * 0.3F);
			float fx = Mth.lerp(k, -1.0F + 0.15F * Mth.sin(t * 0.13F), -1.45F + 0.1F * beat);
			float fy = Mth.lerp(k, 0.45F + 0.15F * Mth.sin(t * 0.09F), -0.1F);
			rot(rightArm, fx, fy, 0);
			rightElbow = mix(rightElbow, Mth.lerp(k, -0.55F, -1.6F));
			head.xRot += 0.07F * beat * w;
			face.browUp = Math.max(face.browUp, 0.6F * k * w);
			face.open = Math.max(0, Mth.sin(age * 0.85F) * 0.5F + Mth.sin(age * 0.37F) * 0.2F) * w;
		}

		// кліпає (повільніше, ніж молоді), добра усмішка
		float bp = (age + e.getId() * 13) % 95;
		if (bp < 3.5F)
			face.lid = Math.max(face.lid, bp < 1 || bp >= 2.5F ? 0.6F : 1F);
		face.smile = 0.15F;
		float mouth = net.mcreator.mythologyolenchik.talk.Talk.mouth(e, age - e.tickCount);
		if (mouth >= 0) {
			face.open = Math.max(face.open, mouth * 0.75F); // говорить із гравцем субтитрами
			head.xRot += mouth * 0.03F;
		}

		// плавні переходи (розмова починається й закінчується без ривка)
		ex[0] = rightElbow;
		ex[1] = leftElbow;
		ex[2] = rightKnee;
		ex[3] = leftKnee;
		st.blend.apply(talking ? 1 : 0, age, 10, blendParts, ex);
		float plant = Mth.cos(ph) * walking;
		rightArm.xRot = -.24F - .23F * plant;
		rightArm.yRot = -.03F;
		rightArm.zRot = .10F;
		ex[0] = -.64F + .12F * plant;
		rightElbow = Mth.clamp(ex[0], -2.3F, 0.05F);
		leftElbow = Mth.clamp(ex[1], -2.3F, 0.05F);
		rightKnee = Mth.clamp(ex[2], -0.05F, 2.3F);
		leftKnee = Mth.clamp(ex[3], -0.05F, 2.3F);
	}

	public void caneGrip(PoseStack pose) {
		root.translateAndRotate(pose);
		upper.translateAndRotate(pose);
		rightArm.translateAndRotate(pose);
		pose.translate(0, .17, 0);
		pose.mulPose(com.mojang.math.Axis.XP.rotation(rightElbow));
		pose.translate(-.0625, .37, 0);
		pose.mulPose(com.mojang.math.Axis.ZP.rotation(-rightArm.zRot - upper.zRot));
		pose.mulPose(com.mojang.math.Axis.XP.rotation(-rightArm.xRot - rightElbow - upper.xRot + .07F));
	}

	@Override
	public void renderToBuffer(PoseStack pose, VertexConsumer v, int light, int overlay, float r, float g, float b, float a) {
		super.renderToBuffer(pose, v, light, overlay, r, g, b, a);
		if (!root.visible)
			return;
		pose.pushPose();
		root.translateAndRotate(pose);
		limb(pose, v, rightLeg, rLeg, rightKnee, light, overlay, r, g, b, a);
		limb(pose, v, leftLeg, lLeg, leftKnee, light, overlay, r, g, b, a);
		upper.translateAndRotate(pose);
		limb(pose, v, rightArm, rArm, rightElbow, light, overlay, r, g, b, a);
		limb(pose, v, leftArm, lArm, leftElbow, light, overlay, r, g, b, a);
		head.translateAndRotate(pose);
		SettlerFace.render(TEXTURE, face, pose.last(), v, light, overlay, r, g, b, a);
		pose.popPose();
	}

	private static void limb(PoseStack pose, VertexConsumer v, ModelPart part, BendyLimb limb, float bend, int light, int overlay, float r, float g, float b, float a) {
		if (!part.visible)
			return;
		pose.pushPose();
		part.translateAndRotate(pose);
		limb.render(pose.last(), v, light, overlay, r, g, b, a, bend);
		pose.popPose();
	}
}
