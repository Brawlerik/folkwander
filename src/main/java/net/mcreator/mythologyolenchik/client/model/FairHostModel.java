package net.mcreator.mythologyolenchik.client.model;

import java.util.Map;
import java.util.WeakHashMap;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import net.mcreator.mythologyolenchik.settlement.FairHostEntity;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/**
 * Ярмаркові господарі шатер — кожен зі своїм одягом, силуетом і своєю «виставою». Руки гнуться в лікті (BendyLimb).
 * Ворожка водить руками над кулею, прикладає пальці до скроні, кличе пальцем і тасує карти; силач стоїть руки в боки,
 * грає біцепсами, тисне над головою невидиму штангу, б'є себе в груди й розминає шию; наперсточник тасує наперстки й
 * зиркає навсібіч; господар колеса показує на колесо й крутить його; крамар оберегів показує амулет і лічить гроші;
 * кондитерка пропонує таці й витирає руки об фартух. Усе — з плавним входом і виходом, а ходьба — зі своєю вдачею.
 */
public final class FairHostModel extends HumanoidModel<FairHostEntity> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "fair_host"), "main");
	private final ModelPart veil, shawl, skirt, skirtFront, skirtBack, brim, crown, chef, pendant;
	/** Найбільший крок у довгій спідниці (рад): так нога ніколи не виходить з-під поли. */
	private static final float STEP = .45F;
	private final BendyLimb rArm = new BendyLimb(40, 16, -3, -2, -2, 4, 12, 4, false, 128, 128, 4, 4),
			lArm = new BendyLimb(40, 16, -1, -2, -2, 4, 12, 4, true, 128, 128, 4, 4);
	/** Згин ліктів (від'ємний — уперед). */
	private float rightElbow, leftElbow;
	/** Вага поточного руху (для mix/rot). */
	private float w;
	private final ModelPart[] blendParts;
	private final float[] ex = new float[2];

	/** Стан однієї істоти: перехід між позами й плавна «розмова». */
	private static final class State {
		final PoseBlend blend = new PoseBlend(6, 2);
		float talk, lastAge = -1e9F;
	}

	private static final Map<FairHostEntity, State> STATES = new WeakHashMap<>();

	public FairHostModel(ModelPart root) {
		super(root);
		veil = head.getChild("veil");
		shawl = body.getChild("shawl");
		skirt = body.getChild("skirt");
		skirtFront = body.getChild("skirt_front");
		skirtBack = body.getChild("skirt_back");
		brim = head.getChild("fair_brim");
		crown = head.getChild("fair_crown");
		chef = head.getChild("chef");
		pendant = body.getChild("pendant");
		// руки малює BendyLimb (зі згином у лікті)
		rightArm.skipDraw = leftArm.skipDraw = true;
		blendParts = new ModelPart[] {head, body, rightArm, leftArm, rightLeg, leftLeg};
	}

	public static LayerDefinition layer() {
		MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
		PartDefinition head = mesh.getRoot().getChild("head"), body = mesh.getRoot().getChild("body");
		// хустка: облягає всю голову (обличчя відкрите — прозорі пікселі), зав'язана на потилиці вузлом із двома
		// короткими кінцями; кінці не нижчі за плечі й позаду тулуба, тож крізь тіло не проходять
		head.addOrReplaceChild("veil", CubeListBuilder.create().texOffs(64, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(.45F)).texOffs(96, 0).addBox(-1.5F, -3.2F, 4.3F, 3, 2.5F, 1.5F)
				.texOffs(96, 6).addBox(-2.5F, -1.2F, 4.35F, 5, 1.5F, .6F).texOffs(96, 10).addBox(-1.8F, .3F, 4.35F, 1.4F, 1.6F, .6F).texOffs(96, 13).addBox(.4F, .3F, 4.35F, 1.4F, 1.2F, .6F),
				PartPose.ZERO);
		body.addOrReplaceChild("shawl", CubeListBuilder.create().texOffs(64, 24).addBox(-5.5F, -.2F, -2.6F, 11, 4, 5.2F), PartPose.ZERO);
		// спідниця від пояса до землі з трьох шарів (вісь — у кульшах, як у ніг): середній, передня й задня поли
		body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(64, 40).addBox(-4.5F, -2, -3, 9, 14, 6), PartPose.offset(0, 12, 0));
		body.addOrReplaceChild("skirt_front", CubeListBuilder.create().texOffs(64, 42).addBox(-4.5F, 0, -3, 9, 12, 6, new CubeDeformation(.12F)), PartPose.offset(0, 12, 0));
		body.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(64, 42).addBox(-4.5F, 0, -3, 9, 12, 6, new CubeDeformation(.24F)), PartPose.offset(0, 12, 0));
		body.addOrReplaceChild("pendant", CubeListBuilder.create().texOffs(112, 0).addBox(-.7F, 4.1F, -2.9F, 1.4F, 2.2F, .4F), PartPose.ZERO);
		head.addOrReplaceChild("fair_brim", CubeListBuilder.create().texOffs(0, 80).addBox(-5, -8.5F, -5, 10, 1, 10), PartPose.ZERO);
		head.addOrReplaceChild("fair_crown", CubeListBuilder.create().texOffs(0, 96).addBox(-3.6F, -11.4F, -3.6F, 7.2F, 3.4F, 7.2F), PartPose.ZERO);
		head.addOrReplaceChild("chef", CubeListBuilder.create().texOffs(32, 80).addBox(-4.5F, -11, -4.5F, 9, 3.5F, 9), PartPose.ZERO);
		return LayerDefinition.create(mesh, 128, 128);
	}

	// ---------------------------------------------------------------- допоміжне

	/** Вага руху в його вікні [0, len]: плавно входить і виходить за `in` тіків. */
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

	/** Поворот плечей навколо вертикалі (тулуб і руки разом). */
	private void twist(float a) {
		body.yRot += a;
		float c = Mth.cos(a), s = Mth.sin(a);
		for (ModelPart arm : new ModelPart[] {rightArm, leftArm}) {
			float x = arm == rightArm ? -5 : 5;
			arm.x = x * c;
			arm.z = -x * s;
			arm.yRot += a;
		}
	}

	/** Руки в боки (вага w). */
	private void akimbo(boolean right, boolean left) {
		if (right) {
			rot(rightArm, 0.15F, -1.5F, 0.62F);
			rightElbow = mix(rightElbow, -1.1F);
		}
		if (left) {
			rot(leftArm, 0.15F, 1.5F, -0.62F);
			leftElbow = mix(leftElbow, -1.1F);
		}
	}

	/** Руки складені спереду на поясі. */
	private void folded() {
		rot(rightArm, -0.42F, -0.32F, 0.05F);
		rot(leftArm, -0.42F, 0.32F, -0.05F);
		rightElbow = mix(rightElbow, -1.15F);
		leftElbow = mix(leftElbow, -1.15F);
	}

	// ---------------------------------------------------------------- анімація

	@Override
	public void setupAnim(FairHostEntity e, float swing, float amount, float age, float yaw, float pitch) {
		// модель спільна для всіх господарів — скинути те, чого ванільна анімація не скидає (масштаби, нахили, зсуви)
		for (ModelPart p : blendParts)
			p.resetPose();
		hat.resetPose();
		super.setupAnim(e, swing, amount, age, yaw, pitch);
		int role = e.fairRole();
		hat.visible = false;
		veil.visible = role == 0;
		shawl.visible = role == 0;
		skirt.visible = role == 0 || role == 5;
		brim.visible = role >= 2 && role <= 4;
		crown.visible = brim.visible;
		chef.visible = role == 5;
		pendant.visible = role == 0 || role == 4;
		body.xScale = role == 1 ? 1.17F : 1;
		rightArm.xScale = leftArm.xScale = role == 1 ? 1.4F : 1;
		State st = STATES.computeIfAbsent(e, k -> new State());
		float dt = Mth.clamp(age - st.lastAge, 0, 5);
		st.lastAge = age;
		boolean talking = e.mouthAt(age) >= 0;
		st.talk += ((talking ? 1 : 0) - st.talk) * Math.min(1, dt * 0.12F);
		float t = age + Math.floorMod(e.getId() * 131, 997);
		amount = Math.min(1, amount);

		// --- ходьба: лікті трохи зігнуті й гойдаються, тіло присідає на кроці; силач — врозвалку
		float ph = swing * 0.6662F;
		rightElbow = -0.15F - 0.35F * Math.max(0, -rightArm.xRot) * amount;
		leftElbow = -0.15F - 0.35F * Math.max(0, -leftArm.xRot) * amount;
		float bob = 0.6F * amount * Math.abs(Mth.cos(ph));
		head.y += bob;
		body.y += bob;
		rightArm.y += bob;
		leftArm.y += bob;
		if (role == 1) {
			rightArm.zRot += 0.28F * amount;
			leftArm.zRot -= 0.28F * amount;
			twist(0.16F * Mth.sin(ph) * amount);
			head.zRot += 0.06F * Mth.sin(ph) * amount;
		} else if (role == 0) {
			// ворожка «пливе»: руки майже не махають, тримає їх перед собою
			rightArm.xRot = rightArm.xRot * 0.35F - 0.3F * amount;
			leftArm.xRot = leftArm.xRot * 0.35F - 0.3F * amount;
			rightElbow -= 0.6F * amount;
			leftElbow -= 0.6F * amount;
		} else
			twist(0.06F * Mth.sin(ph) * amount);

		// --- стоїть: своя вистава (зникає, коли йде)
		float idle = 1 - PoseBlend.smooth((amount - 0.04F) / 0.3F);
		if (idle > 0.001F && !e.isPassenger()) {
			switch (role) {
				case 0 -> seer(t, idle, st.talk);
				case 1 -> strongman(t, idle, st.talk);
				case 2 -> shell(t, idle, st.talk);
				case 3 -> wheel(t, idle, st.talk);
				case 4 -> charms(t, idle, st.talk);
				default -> sweets(t, idle, st.talk);
			}
		}
		gesture(e, age);

		// --- плавний перехід між станами (дія, верхи)
		long key = e.activity() | (e.isPassenger() ? 1L << 8 : 0);
		ex[0] = rightElbow;
		ex[1] = leftElbow;
		st.blend.apply(key, age, 10, blendParts, ex);
		rightElbow = Mth.clamp(ex[0], -2.4F, 0.05F);
		leftElbow = Mth.clamp(ex[1], -2.4F, 0.05F);

		// вузол хустки не заходить у плечі: ворожка повертає голову не більше ніж на 40°
		if (role == 0)
			head.yRot = Mth.clamp(head.yRot, -.7F, .7F);
		hat.copyFrom(head);
		skirtFront.visible = skirtBack.visible = skirt.visible;
		if (skirt.visible) {
			// дрібний крок під довгою спідницею, поли — за ногами (див. SettlerModel.skirtFolds), тканина трохи запізнюється
			rightLeg.xRot = Mth.clamp(rightLeg.xRot * .6F, -STEP, STEP);
			leftLeg.xRot = Mth.clamp(leftLeg.xRot * .6F, -STEP, STEP);
			float lag = amount > .01F ? Mth.clamp(Math.abs(Mth.cos(swing * .6662F - .55F) * 1.4F * amount * .6F), 0, STEP) : 0;
			float fwd = Math.min(Math.min(rightLeg.xRot, leftLeg.xRot), -lag), back = Math.max(Math.max(rightLeg.xRot, leftLeg.xRot), lag);
			float sway = Mth.sin(swing * .6662F) * .03F * amount;
			skirt.xRot = (fwd + back) * .5F;
			skirtFront.xRot = fwd;
			skirtBack.xRot = back;
			skirtFront.zRot = sway;
			skirtBack.zRot = -sway;
		}
	}

	/** Ворожка: руки складені, ледь погойдується; над кулею, видіння, кличе пальцем, тасує карти. */
	private void seer(float t, float idle, float talk) {
		w = idle;
		folded();
		head.zRot = mix(head.zRot, 0.08F * Mth.sin(t * 0.045F));
		rightArm.zRot += 0.04F * Mth.sin(t * 0.045F) * idle;
		leftArm.zRot += 0.04F * Mth.sin(t * 0.045F) * idle;
		float u = t % 660;
		// над кришталевою кулею: долоні кружляють назустріч одна одній, погляд донизу
		w = idle * env(u - 20, 180, 22) * (1 - talk);
		if (w > 0) {
			float a = u * 0.11F;
			rot(rightArm, -0.95F + 0.12F * Mth.cos(a), -0.22F + 0.24F * Mth.sin(a), 0);
			rot(leftArm, -0.95F - 0.12F * Mth.cos(a), 0.22F + 0.24F * Mth.sin(a), 0);
			rightElbow = mix(rightElbow, -0.55F);
			leftElbow = mix(leftElbow, -0.55F);
			head.xRot = mix(head.xRot, 0.5F);
			head.yRot = mix(head.yRot, head.yRot * 0.2F);
		}
		// видіння: пальці до скроні, друга долоня вперед і тремтить, очі вгору
		w = idle * env(u - 230, 105, 16) * (1 - talk);
		if (w > 0) {
			rot(rightArm, -1.6F, 0.55F, 0);
			rightElbow = mix(rightElbow, -2.1F);
			rot(leftArm, -1.4F + 0.03F * Mth.sin(t * 1.9F), -0.35F, 0);
			leftElbow = mix(leftElbow, -0.2F);
			head.xRot = mix(head.xRot, -0.25F);
			head.zRot = mix(head.zRot, 0.25F);
		}
		// кличе до шатра: рука вперед, пальцем «ходи-но сюди»
		w = idle * env(u - 360, 85, 14);
		if (w > 0) {
			rot(rightArm, -1.25F, 0.15F, 0);
			rightElbow = mix(rightElbow, -0.35F - 0.75F * Math.max(0, Mth.sin((u - 360) * 0.28F)));
			head.zRot = mix(head.zRot, 0.18F);
		}
		// тасує карти: руки низько попереду, права перекидає колоду
		w = idle * env(u - 480, 140, 18) * (1 - talk);
		if (w > 0) {
			rot(rightArm, -0.85F, -0.3F + 0.14F * Mth.sin(u * 0.9F), 0);
			rot(leftArm, -0.85F, 0.3F, 0);
			rightElbow = mix(rightElbow, -0.9F - 0.25F * Mth.sin(u * 0.9F));
			leftElbow = mix(leftElbow, -0.9F);
			head.xRot = mix(head.xRot, 0.4F);
		}
		// говорить: повільні таємничі помахи розкритою долонею
		w = idle * talk;
		if (w > 0) {
			rot(rightArm, -1.0F + 0.2F * Mth.sin(t * 0.12F), 0.45F + 0.2F * Mth.sin(t * 0.09F), 0);
			rightElbow = mix(rightElbow, -0.6F);
			rot(leftArm, -0.8F, -0.3F, 0);
			leftElbow = mix(leftElbow, -0.7F);
		}
	}

	/** Силач: руки в боки, груди колесом; біцепси, шия, удари в груди, штанга над головою. */
	private void strongman(float t, float idle, float talk) {
		w = idle;
		akimbo(true, true);
		float breath = Mth.sin(t * 0.08F);
		body.zScale = mix(1, 1.1F + 0.03F * breath);
		rightArm.y -= 0.25F * breath * idle;
		leftArm.y -= 0.25F * breath * idle;
		head.xRot -= 0.12F * idle;
		rightLeg.zRot = mix(rightLeg.zRot, 0.09F);
		leftLeg.zRot = mix(leftLeg.zRot, -0.09F);
		float u = t % 640;
		// подвійний біцепс: руки в сторони, кулаки вгору, м'язи «грають» поштовхами, дивиться то на одну, то на другу
		w = idle * env(u - 30, 105, 16) * (1 - talk);
		if (w > 0) {
			float pulse = Mth.square(Math.max(0, Mth.sin((u - 30) * 0.35F)));
			float shake = 0.025F * Mth.sin(t * 2.1F);
			rot(rightArm, -1.57F + shake, 1.35F, 0);
			rot(leftArm, -1.57F - shake, -1.35F, 0);
			rightElbow = mix(rightElbow, -1.95F - 0.2F * pulse);
			leftElbow = mix(leftElbow, -1.95F - 0.2F * pulse);
			body.zScale = mix(body.zScale, 1.16F + 0.03F * pulse);
			head.yRot = mix(head.yRot, 0.6F * Mth.sin((u - 30) * 0.06F));
			head.xRot = mix(head.xRot, -0.15F);
		}
		// розминає шию й плечі
		w = idle * env(u - 175, 70, 12) * (1 - talk);
		if (w > 0) {
			head.zRot = mix(head.zRot, 0.45F * Mth.sin((u - 175) * 0.09F));
			float shrug = Math.max(0, Mth.sin((u - 175) * 0.18F)) * 0.9F * w;
			rightArm.y -= shrug;
			leftArm.y -= shrug;
		}
		// б'є себе в груди — по черзі кулаками
		w = idle * env(u - 280, 80, 12) * (1 - talk);
		if (w > 0) {
			float s = Mth.sin((u - 280) * 0.42F), bR = Math.max(0, s), bL = Math.max(0, -s);
			rot(rightArm, -0.55F - 0.4F * (1 - bR), -0.75F, 0.1F);
			rot(leftArm, -0.55F - 0.4F * (1 - bL), 0.75F, -0.1F);
			rightElbow = mix(rightElbow, -1.45F - 0.3F * (1 - bR));
			leftElbow = mix(leftElbow, -1.45F - 0.3F * (1 - bL));
			head.xRot = mix(head.xRot, -0.3F);
		}
		// жме над головою невидиму штангу: тричі вгору, на верху тремтить
		w = idle * env(u - 390, 140, 20) * (1 - talk);
		if (w > 0) {
			float p = 0.5F - 0.5F * Mth.cos((u - 390) * 0.12F);
			float shake = 0.03F * Mth.sin(t * 2.3F) * p;
			rot(rightArm, Mth.lerp(p, -2.5F, -3.05F) + shake, 0, Mth.lerp(p, -0.35F, 0.1F));
			rot(leftArm, Mth.lerp(p, -2.5F, -3.05F) - shake, 0, Mth.lerp(p, 0.35F, -0.1F));
			rightElbow = mix(rightElbow, Mth.lerp(p, -1.7F, -0.05F));
			leftElbow = mix(leftElbow, Mth.lerp(p, -1.7F, -0.05F));
			head.xRot = mix(head.xRot, -0.35F);
			body.zScale = mix(body.zScale, 1.15F);
		}
		// кличе силою помірятися: права вперед, «ану-ну, підходь»
		w = idle * Math.max(env(u - 560, 70, 12), talk);
		if (w > 0) {
			float k = talk > 0.5F ? Mth.sin(t * 0.15F) : Math.max(0, Mth.sin((u - 560) * 0.3F));
			rot(rightArm, -1.3F + 0.15F * k, 0.4F + 0.2F * Mth.sin(t * 0.11F), 0);
			rightElbow = mix(rightElbow, -0.3F - 0.8F * Math.max(0, k));
		}
	}

	/** Наперсточник: згорбився над столиком, тасує наперстки; у паузах зиркає навсібіч і підманює. */
	private void shell(float t, float idle, float talk) {
		w = idle;
		rot(rightArm, -0.95F, -0.2F, 0);
		rot(leftArm, -0.95F, 0.2F, 0);
		rightElbow = mix(rightElbow, -0.7F);
		leftElbow = mix(leftElbow, -0.7F);
		float u = t % 170;
		float s = env(u, 95, 10) * (1 - talk);
		rightArm.yRot += 0.32F * Mth.sin(u * 0.55F) * s * idle;
		leftArm.yRot += 0.32F * Mth.sin(u * 0.55F + Mth.PI) * s * idle;
		rightArm.xRot += 0.08F * Mth.sin(u * 1.1F) * s * idle;
		head.xRot = mix(head.xRot, Mth.lerp(s, head.xRot, 0.5F));
		w = idle * env(u - 100, 70, 10);
		if (w > 0) {
			head.yRot = mix(head.yRot, 0.55F * Mth.sin((u - 100) * 0.09F));
			rot(rightArm, -1.2F, 0.25F, 0);
			rightElbow = mix(rightElbow, -0.3F - 0.7F * Math.max(0, Mth.sin((u - 100) * 0.3F)));
		}
	}

	/** Господар колеса фортуни: ліва в бік; показує на колесо широким жестом, часом крутить його. */
	private void wheel(float t, float idle, float talk) {
		w = idle;
		akimbo(false, true);
		rot(rightArm, -0.2F, 0, 0.08F);
		float u = t % 330;
		w = idle * Math.max(env(u - 20, 100, 16), talk);
		if (w > 0) {
			float a = talk > 0.5F ? 0.5F + 0.5F * Mth.sin(t * 0.1F) : PoseBlend.smooth((u - 20) / 60F);
			rot(rightArm, -1.4F, Mth.lerp(a, 0.15F, 1.1F), 0);
			rightElbow = mix(rightElbow, -0.2F);
			head.yRot = mix(head.yRot, Mth.lerp(a, 0, -0.6F) + head.yRot * 0.3F);
		}
		w = idle * env(u - 170, 80, 12) * (1 - talk);
		if (w > 0) {
			float a = (u - 170) * 0.3F;
			rot(rightArm, -1.7F + 0.8F * Mth.sin(a), 0.3F, 0.35F * Mth.cos(a));
			rightElbow = mix(rightElbow, -0.3F);
		}
	}

	/** Крамар оберегів і книжок: руки складені; показує амулет, лічить гроші на долоні. */
	private void charms(float t, float idle, float talk) {
		w = idle;
		folded();
		float u = t % 380;
		w = idle * Math.max(env(u - 30, 110, 16), talk);
		if (w > 0) {
			rot(rightArm, -1.3F, -0.1F, 0);
			rightElbow = mix(rightElbow, -1.0F + 0.15F * Mth.sin(t * 0.2F));
			head.zRot = mix(head.zRot, 0.12F);
		}
		w = idle * env(u - 200, 90, 14) * (1 - talk);
		if (w > 0) {
			rot(leftArm, -0.8F, 0.2F, 0);
			leftElbow = mix(leftElbow, -0.9F);
			rot(rightArm, -0.9F + 0.1F * Mth.sin(u * 0.6F), -0.35F, 0);
			rightElbow = mix(rightElbow, -0.95F);
			head.xRot = mix(head.xRot, 0.45F);
		}
	}

	/** Кондитерка: руки на фартусі; простягає тацю з ласощами, витирає руки. */
	private void sweets(float t, float idle, float talk) {
		w = idle;
		folded();
		float u = t % 300;
		w = idle * Math.max(env(u - 20, 95, 16), talk);
		if (w > 0) {
			rot(rightArm, -1.1F, -0.1F, 0);
			rot(leftArm, -1.1F, 0.1F, 0);
			rightElbow = mix(rightElbow, -0.5F);
			leftElbow = mix(leftElbow, -0.5F);
			head.xRot = mix(head.xRot, 0.1F);
		}
		w = idle * env(u - 180, 65, 12) * (1 - talk);
		if (w > 0) {
			float s = Mth.sin((u - 180) * 0.5F);
			rot(rightArm, -0.5F, -0.35F + 0.15F * s, 0);
			rot(leftArm, -0.5F, 0.35F + 0.15F * s, 0);
			rightElbow = mix(rightElbow, -1.2F);
			leftElbow = mix(leftElbow, -1.2F);
			head.xRot = mix(head.xRot, 0.35F);
		}
	}

	/** Жести з розмов (ті самі, що в жителів): кивок, помах, знизати плечима, сміх, показати. */
	private void gesture(FairHostEntity e, float age) {
		int g = e.gestureId();
		if (g <= 0 || g >= SettlerEntity.GESTURE_LEN.length)
			return;
		float ga = e.gestureAge(age), len = SettlerEntity.GESTURE_LEN[g];
		w = env(ga, len, 6);
		if (w <= 0)
			return;
		switch (g) {
			case SettlerEntity.G_NOD -> head.xRot += 0.32F * Math.max(0, Mth.sin(ga * 0.55F)) * w;
			case SettlerEntity.G_HAT, SettlerEntity.G_WAVE -> {
				rot(rightArm, -2.6F, 0, 0.35F * Mth.sin(ga * 0.5F));
				rightElbow = mix(rightElbow, -0.6F);
			}
			case SettlerEntity.G_SHRUG -> {
				rot(rightArm, -0.35F, 0, 0.45F);
				rot(leftArm, -0.35F, 0, -0.45F);
				rightElbow = mix(rightElbow, -1.0F);
				leftElbow = mix(leftElbow, -1.0F);
				head.zRot = mix(head.zRot, 0.2F);
			}
			case SettlerEntity.G_LAUGH, SettlerEntity.G_SLAP -> {
				head.xRot = mix(head.xRot, -0.3F);
				float k = Math.abs(Mth.sin(ga * 0.7F)) * 0.6F * w;
				rightArm.y -= k;
				leftArm.y -= k;
				head.y += 0.3F * k;
			}
			case SettlerEntity.G_POINT -> {
				rot(rightArm, -1.55F, 0.2F, 0);
				rightElbow = mix(rightElbow, -0.05F);
			}
			case SettlerEntity.G_HEART -> {
				rot(rightArm, -0.55F, -0.75F, 0.1F);
				rightElbow = mix(rightElbow, -1.45F);
				head.xRot = mix(head.xRot, head.xRot + 0.25F);
			}
			default -> {
			}
		}
	}

	// ---------------------------------------------------------------- малювання

	@Override
	public void renderToBuffer(PoseStack pose, VertexConsumer v, int light, int overlay, float r, float g, float b, float a) {
		super.renderToBuffer(pose, v, light, overlay, r, g, b, a);
		limb(pose, v, rightArm, rArm, rightElbow, light, overlay, r, g, b, a);
		limb(pose, v, leftArm, lArm, leftElbow, light, overlay, r, g, b, a);
	}

	private static void limb(PoseStack pose, VertexConsumer v, ModelPart part, BendyLimb limb, float bend, int light, int overlay, float r, float g, float b, float a) {
		if (!part.visible)
			return;
		pose.pushPose();
		part.translateAndRotate(pose);
		limb.render(pose.last(), v, light, overlay, r, g, b, a, bend);
		pose.popPose();
	}

	/** Предмет у руці — за зігнутим передпліччям. */
	@Override
	public void translateToHand(HumanoidArm side, PoseStack pose) {
		getArm(side).translateAndRotate(pose);
		if (side == HumanoidArm.RIGHT)
			rArm.toLower(pose, rightElbow);
		else
			lArm.toLower(pose, leftElbow);
	}
}
