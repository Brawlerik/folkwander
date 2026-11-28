package net.mcreator.mythologyolenchik.client.model;

import javax.annotation.Nullable;

import net.mcreator.mythologyolenchik.settlement.ViyActorEntity;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Вій (присадкуватий, земляний, руки-корені, залізне обличчя, повіки до землі) і слуги (один кістяк, деталі за роллю).
 * Сітки генерує blockbench/viy_gen.py; анімація — тут.
 */
public final class ViyModel extends HierarchicalModel<ViyActorEntity> {
	public static final ModelLayerLocation BOSS = layer("viy");
	public static final ModelLayerLocation SERVANT = layer("viy_servant");
	public static final ModelLayerLocation PANNOCHKA = layer("viy_pannochka");

	private final ModelPart root, body, head, armL, armR, legL, legR;
	private final @Nullable ModelPart foreL, foreR, handL, handR;
	private final boolean boss, servant;
	private final @Nullable ModelPart snuff, clawL, clawR, pawL, pawR, hornL, hornR, hump;

	public ViyModel(ModelPart root) {
		this.root = root;
		boss = find(root, "left_lid") != null;
		servant = !boss && find(root, "snuff") != null;
		body = find(root, "body");
		head = find(root, "head");
		armL = req(root, "arm_l", "left_arm");
		armR = req(root, "arm_r", "right_arm");
		legL = find(root, "leg_l") != null ? find(root, "leg_l") : find(root, "left_leg") != null ? find(root, "left_leg") : body;
		legR = find(root, "leg_r") != null ? find(root, "leg_r") : find(root, "right_leg") != null ? find(root, "right_leg") : body;
		foreL = find(root, "fore_l");
		foreR = find(root, "fore_r");
		handL = find(root, "hand_l");
		handR = find(root, "hand_r");
		snuff = find(root, "snuff");
		clawL = find(root, "claw_l");
		clawR = find(root, "claw_r");
		pawL = find(root, "paw_l");
		pawR = find(root, "paw_r");
		hornL = find(root, "horn_l");
		hornR = find(root, "horn_r");
		hump = find(root, "hump");
	}

	private static @Nullable ModelPart find(ModelPart part, String name) {
		if (part.hasChild(name))
			return part.getChild(name);
		for (ModelPart child : part.getAllParts().toList())
			if (child != part && child.hasChild(name))
				return child.getChild(name);
		return null;
	}

	private static ModelPart req(ModelPart root, String a, String b) {
		ModelPart p = find(root, a);
		return p != null ? p : find(root, b);
	}

	private static ModelLayerLocation layer(String id) {
		return new ModelLayerLocation(new ResourceLocation("mythology_olenchik", id), "main");
	}

	@Override
	public ModelPart root() {
		return root;
	}

	/** Деталі слуги за роллю. */
	public void kind(int kind) {
		if (!servant)
			return;
		boolean snuffer = kind == ViyActorEntity.SNUFFER, scraper = kind == ViyActorEntity.SCRAPER, turner = kind == ViyActorEntity.TURNER,
				bearer = kind == ViyActorEntity.BEARER;
		show(snuff, snuffer);
		show(clawL, scraper);
		show(clawR, scraper);
		show(pawL, turner);
		show(pawR, turner);
		show(hornL, turner || bearer);
		show(hornR, turner || bearer);
		show(hump, bearer);
	}

	private static void show(@Nullable ModelPart p, boolean visible) {
		if (p != null)
			p.visible = visible;
	}

	@Override
	public void setupAnim(ViyActorEntity actor, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		float time = actor.actionAge(age - actor.tickCount);
		float breath = Mth.sin(age * .095F);
		body.y += .12F * breath;
		if (actor.role() == ViyActorEntity.PANNOCHKA) {
			body.y += .5F * breath;
			body.zRot = Mth.sin(age * .071F) * .075F;
			armL.xRot = -.87F - .24F * breath;
			armR.xRot = -.87F + .24F * breath;
			return;
		}
		if (boss)
			boss(actor, age, time, breath);
		else
			servant(actor, age, time, breath);
	}

	// ------------------------------------------------------------------ Вій

	private void boss(ViyActorEntity actor, float age, float time, float breath) {
		head.xRot = .035F * breath;
		// щелепа ледь ворушиться, наче щось жує; повіки погойдуються
		head.getChild("jaw").xRot = .05F + Math.max(0, Mth.sin(age * .07F)) * .06F;
		head.getChild("left_lid").xRot = Mth.sin(age * .05F) * .02F;
		head.getChild("right_lid").xRot = Mth.sin(age * .05F + 1.3F) * .02F;
		switch (actor.action()) {
			case ViyActorEntity.WALK, ViyActorEntity.RETREAT -> {
				float step = Mth.sin(age * .17F) * .23F;
				body.y -= Math.abs(step) * 2.5F;
				body.zRot = step * .18F;
				legL.xRot = step;
				legR.xRot = -step;
				armL.xRot = -step * .73F;
				armR.xRot = step * .73F;
			}
			case ViyActorEntity.LIFT, ViyActorEntity.GAZE -> {
				float open = actor.action() == ViyActorEntity.GAZE ? 1 : ease(time / 66);
				head.xRot = -open * .09F;
				head.getChild("jaw").xRot = .38F * open + (actor.action() == ViyActorEntity.GAZE ? Mth.sin(age * .9F) * .04F : 0);
				foldLid(head.getChild("left_lid"), open, 1);
				foldLid(head.getChild("right_lid"), open, -1);
				armL.zRot = .12F * open;
				armR.zRot = -.12F * open;
			}
			case ViyActorEntity.WINDUP -> {
				float raise = ease(time / 48);
				armL.xRot = -2.39F * raise;
				armR.xRot = -2.5F * raise;
				body.xRot = -.14F * raise;
				head.xRot = -.12F * raise;
			}
			case ViyActorEntity.SLAM -> {
				float hit = ease(time / 6);
				float recover = ease((time - 7) / 13);
				armL.xRot = Mth.lerp(hit, -2.39F, -.51F) + .51F * recover;
				armR.xRot = Mth.lerp(hit, -2.5F, -.49F) + .49F * recover;
				body.xRot = Mth.lerp(hit, -.14F, .24F) * (1 - recover);
				body.y += hit * (1 - recover) * 1.9F;
			}
			default -> {
				if (time < 14) {
					float closing = 1 - ease(time / 14);
					foldLid(head.getChild("left_lid"), closing, 1);
					foldLid(head.getChild("right_lid"), closing, -1);
				}
			}
		}
	}

	private static void foldLid(ModelPart lid, float open, int side) {
		String p = side > 0 ? "left_" : "right_";
		lid.y -= open * 1.65F;
		lid.xRot = -1.49F * open;
		lid.zRot = .045F * side * (1 - open);
		ModelPart middle = lid.getChild(p + "mid");
		middle.xRot = -1.25F * open;
		ModelPart drop = middle.getChild(p + "drop");
		drop.xRot = -1.66F * open;
		drop.getChild(p + "tip").xRot = -1.5F * open;
	}

	// ------------------------------------------------------------------ слуги

	private void servant(ViyActorEntity actor, float age, float time, float breath) {
		head.xRot += .05F * breath;
		switch (actor.action()) {
			case ViyActorEntity.WALK, ViyActorEntity.RETREAT -> {
				// дрібна підскочна хода, згорблені, руки майже до землі
				float step = Mth.sin(age * .45F);
				legL.xRot = step * .7F;
				legR.xRot = -step * .7F;
				armL.xRot = -step * .5F + .2F;
				armR.xRot = step * .5F + .2F;
				body.y -= Math.abs(step) * .8F;
				head.zRot = step * .08F;
			}
			case ViyActorEntity.LIFT, ViyActorEntity.GAZE -> {
				// тримають щось угорі обома руками (повіки Вія, голову Хоми)
				float open = actor.action() == ViyActorEntity.GAZE ? 1 : ease(time / 50);
				armL.xRot = armR.xRot = -2.1F * open - .4F;
				armL.zRot = .25F;
				armR.zRot = -.25F;
				body.xRot -= .3F * open;
				legL.xRot = .15F;
				legR.xRot = -.1F;
			}
			case ViyActorEntity.WINDUP -> {
				// гасить свічку / шкребе крейду: присідає, рука працює
				float work = Mth.sin(age * .7F);
				body.xRot += .4F;
				body.y += 2F;
				legL.xRot = -.9F;
				legR.xRot = -.9F;
				armR.xRot = -.8F + work * .45F;
				armL.xRot = -.6F - work * .3F;
				if (snuff != null && snuff.visible)
					armR.xRot = -.3F + work * .15F;
			}
			case ViyActorEntity.SLAM -> {
				float hit = ease(time / 4);
				armL.xRot = armR.xRot = Mth.lerp(hit, -2.6F, -.3F);
				body.xRot += .25F * hit;
			}
			default -> {
				armL.xRot = .1F * breath;
				armR.xRot = -.1F * breath;
				head.yRot = Mth.sin(age * .08F) * .4F; // озирається
			}
		}
	}

	private static float ease(float x) {
		float t = Mth.clamp(x, 0, 1);
		return t * t * (3 - 2 * t);
	}

	// GEN BOSS
	public static LayerDefinition bossMesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-11, -3, -5, 22, 10, 12).texOffs(122, 0).mirror(false).addBox(-12, -4, -6, 24, 3, 13).texOffs(112, 62).mirror(false).addBox(-10, 3, -6, 20, 3, 2).texOffs(157, 62).mirror(false).addBox(-8, 4, -7, 16, 3, 2).texOffs(0, 69).mirror(false).addBox(-2, 4, -8, 4, 3, 1).texOffs(197, 0).mirror(false).addBox(-10, -10, 2, 20, 9, 7).texOffs(95, 52).mirror(false).addBox(-8, -11, 7, 16, 4, 3).texOffs(67, 74).mirror(false).addBox(-9, -1, -5.5F, 18, 1, 0.5F).texOffs(105, 74).mirror(false).addBox(-8, 1, -5.5F, 16, 1, 0.5F).texOffs(194, 62).mirror(false).addBox(-1, -13, 3, 2, 3, 2).texOffs(203, 62).mirror(false).addBox(-1, -13.5F, 6, 2, 3, 2).texOffs(135, 69).mirror(false).addBox(-5, -12, 4, 1.5F, 2, 1.5F).texOffs(142, 69).mirror(false).addBox(3.5F, -12, 4, 1.5F, 2, 1.5F).texOffs(224, 52).mirror(false).addBox(-0.5F, 7, -5, 1, 5, 1).texOffs(134, 52).mirror(false).addBox(1.5F, 6, -3, 1, 6, 1).texOffs(229, 52).mirror(false).addBox(-11.5F, 6, -2, 1, 5, 1).texOffs(139, 52).mirror(false).addBox(10.5F, 6, 0, 1, 6, 1), PartPose.offsetAndRotation(0, 12, 0, 0, 0, 0));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(69, 0).mirror(false).addBox(-8, -6, -6, 16, 11, 10).texOffs(163, 38).mirror(false).addBox(-7, -7, -5, 14, 2, 8).texOffs(11, 69).mirror(false).addBox(-8, -5, -7, 16, 2, 2).texOffs(0, 62).mirror(false).addBox(-7, 0, -7, 14, 4, 2).texOffs(0, 52).mirror(false).addBox(-3, -3, -8, 6, 6, 3).texOffs(48, 69).mirror(false).addBox(-2, -1, -9, 4, 3, 1).texOffs(59, 69).mirror(false).addBox(-6, -3, -7.2F, 4, 3, 1).texOffs(70, 69).mirror(false).addBox(2, -3, -7.2F, 4, 3, 1).texOffs(149, 69).mirror(false).addBox(-6, 2, -9, 3, 2, 1).texOffs(158, 69).mirror(false).addBox(3, 2, -9, 3, 2, 1).texOffs(217, 69).mirror(false).addBox(-5, 4, -8, 10, 1, 1).texOffs(212, 62).mirror(false).addBox(-6, -10, -2, 1, 4, 1).texOffs(251, 62).mirror(false).addBox(5, -9.5F, -1, 1, 3.5F, 1).texOffs(217, 62).mirror(false).addBox(-1, -10.5F, 0, 1, 4, 1).texOffs(132, 38).mirror(false).addBox(-7, -4, 4, 14, 10, 1), PartPose.offsetAndRotation(0, -10, -3, 0, 0, 0));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(33, 62).mirror(false).addBox(-7, 0, -3, 14, 3, 3).texOffs(197, 69).mirror(false).addBox(-5, -1.5F, -3.2F, 1, 1.5F, 1).texOffs(202, 69).mirror(false).addBox(-2, -1.5F, -3.2F, 1, 1.5F, 1).texOffs(207, 69).mirror(false).addBox(1, -1.5F, -3.2F, 1, 1.5F, 1).texOffs(212, 69).mirror(false).addBox(4, -1.5F, -3.2F, 1, 1.5F, 1).texOffs(222, 62).mirror(false).addBox(-6, 3, -2, 12, 3, 2), PartPose.offsetAndRotation(0, 4, -5, 0, 0, 0));
		PartDefinition p_left_lid = p_head.addOrReplaceChild("left_lid", CubeListBuilder.create().texOffs(19, 52).mirror(false).addBox(-3, 0, -2, 6, 6, 3).texOffs(240, 69).mirror(false).addBox(-3, 4, -3, 6, 1, 1), PartPose.offsetAndRotation(-4, -4, -7, 0, 0, 0));
		PartDefinition p_left_mid = p_left_lid.addOrReplaceChild("left_mid", CubeListBuilder.create().texOffs(38, 52).mirror(false).addBox(-3, 0, -2, 6, 6, 3).texOffs(0, 74).mirror(false).addBox(-3, 4, -3, 6, 1, 1), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_left_drop = p_left_mid.addOrReplaceChild("left_drop", CubeListBuilder.create().texOffs(208, 38).mirror(false).addBox(-3, 0, -2, 6, 7, 3).texOffs(167, 69).mirror(false).addBox(-3, 4, -3, 6, 2, 1), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_left_tip = p_left_drop.addOrReplaceChild("left_tip", CubeListBuilder.create().texOffs(144, 52).mirror(false).addBox(-3, 0, -2, 6, 4, 3).texOffs(68, 62).mirror(false).addBox(-2, 4, -2, 4, 3, 3).texOffs(15, 74).mirror(false).addBox(-2, 6, -3, 4, 1, 1), PartPose.offsetAndRotation(0, 7, 0, 0, 0, 0));
		PartDefinition p_right_lid = p_head.addOrReplaceChild("right_lid", CubeListBuilder.create().texOffs(57, 52).mirror(true).addBox(-3, 0, -2, 6, 6, 3).texOffs(26, 74).mirror(true).addBox(-3, 4, -3, 6, 1, 1), PartPose.offsetAndRotation(4, -4, -7, 0, 0, 0));
		PartDefinition p_right_mid = p_right_lid.addOrReplaceChild("right_mid", CubeListBuilder.create().texOffs(76, 52).mirror(true).addBox(-3, 0, -2, 6, 6, 3).texOffs(41, 74).mirror(true).addBox(-3, 4, -3, 6, 1, 1), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_right_drop = p_right_mid.addOrReplaceChild("right_drop", CubeListBuilder.create().texOffs(227, 38).mirror(true).addBox(-3, 0, -2, 6, 7, 3).texOffs(182, 69).mirror(true).addBox(-3, 4, -3, 6, 2, 1), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_right_tip = p_right_drop.addOrReplaceChild("right_tip", CubeListBuilder.create().texOffs(163, 52).mirror(true).addBox(-3, 0, -2, 6, 4, 3).texOffs(83, 62).mirror(true).addBox(-2, 4, -2, 4, 3, 3).texOffs(56, 74).mirror(true).addBox(-2, 6, -3, 4, 1, 1), PartPose.offsetAndRotation(0, 7, 0, 0, 0, 0));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(116, 23).mirror(false).addBox(-6, -2, -5, 7, 4, 9).texOffs(0, 23).mirror(false).addBox(-5, 1, -4, 6, 7, 7).texOffs(27, 23).mirror(false).addBox(-6, 6, -5, 7, 6, 8).texOffs(70, 38).mirror(false).addBox(-6, 9, -6, 7, 4, 8).texOffs(196, 52).mirror(false).addBox(-6, 12, -6.5F, 1.5F, 5, 1.5F).texOffs(182, 52).mirror(false).addBox(-4, 12, -6.5F, 1.5F, 5.5F, 1.5F).texOffs(203, 52).mirror(false).addBox(-2, 12, -6.5F, 1.5F, 5, 1.5F).texOffs(98, 62).mirror(false).addBox(-6, 12, 0.5F, 1.5F, 4, 1.5F), PartPose.offsetAndRotation(-12, -5, 0, 0, 0, 0));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(149, 23).mirror(true).addBox(-1, -2, -5, 7, 4, 9).texOffs(58, 23).mirror(true).addBox(-1, 1, -4, 6, 7, 7).texOffs(85, 23).mirror(true).addBox(-1, 6, -5, 7, 6, 8).texOffs(101, 38).mirror(true).addBox(-1, 9, -6, 7, 4, 8).texOffs(210, 52).mirror(false).addBox(4.5F, 12, -6.5F, 1.5F, 5, 1.5F).texOffs(189, 52).mirror(false).addBox(2.5F, 12, -6.5F, 1.5F, 5.5F, 1.5F).texOffs(217, 52).mirror(false).addBox(0.5F, 12, -6.5F, 1.5F, 5, 1.5F).texOffs(105, 62).mirror(false).addBox(4.5F, 12, 0.5F, 1.5F, 4, 1.5F), PartPose.offsetAndRotation(12, -5, 0, 0, 0, 0));
		PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(182, 23).mirror(false).addBox(-4, 0, -4, 8, 5, 8).texOffs(215, 23).mirror(false).addBox(-4, 4, -6, 8, 3, 10).texOffs(81, 69).mirror(false).addBox(-4, 5, -7.5F, 2, 2, 2).texOffs(90, 69).mirror(false).addBox(-1, 5, -7.5F, 2, 2, 2).texOffs(99, 69).mirror(false).addBox(2, 5, -7.5F, 2, 2, 2), PartPose.offsetAndRotation(-6, 5, 1, 0, 0, 0));
		PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 38).mirror(true).addBox(-4, 0, -4, 8, 5, 8).texOffs(33, 38).mirror(true).addBox(-4, 4, -6, 8, 3, 10).texOffs(108, 69).mirror(false).addBox(-4, 5, -7.5F, 2, 2, 2).texOffs(117, 69).mirror(false).addBox(-1, 5, -7.5F, 2, 2, 2).texOffs(126, 69).mirror(false).addBox(2, 5, -7.5F, 2, 2, 2), PartPose.offsetAndRotation(6, 5, 1, 0, 0, 0));
		return LayerDefinition.create(mesh, 256, 80);
	}
	// END BOSS

	// GEN SERVANT
	public static LayerDefinition servantMesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(5, 0).mirror(false).addBox(-4, -8, -2.5F, 8, 9, 5).texOffs(0, 30).mirror(false).addBox(-4.5F, -1, -3, 9, 4, 6), PartPose.offsetAndRotation(0, 13, 0, 0.38F, 0, 0));
		PartDefinition p_hump = p_body.addOrReplaceChild("hump", CubeListBuilder.create().texOffs(31, 30).mirror(false).addBox(-4.5F, -2, -1.5F, 9, 4, 5), PartPose.offsetAndRotation(0, -8, 1, 0, 0, 0));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(32, 0).mirror(false).addBox(-3, -6, -4, 6, 6, 6).texOffs(42, 41).mirror(false).addBox(-3.5F, -6.5F, -1, 7, 4, 3.5F), PartPose.offsetAndRotation(0, -8, -1, -0.3F, 0, 0));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(28, 58).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(-2.5F, -6, -2, 0, 0, -0.35F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(33, 58).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(2.5F, -6, -2, 0, 0, 0.35F));
		PartDefinition p_arm_l = p_body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(18, 17).mirror(false).addBox(-1.5F, 0, -1, 2, 9, 2).texOffs(13, 51).mirror(false).addBox(-2, 8.5F, -1.5F, 3, 2, 3), PartPose.offsetAndRotation(-4.5F, -7, 0, 0, 0, 0.1F));
		PartDefinition p_arm_r = p_body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(27, 17).mirror(true).addBox(-0.5F, 0, -1, 2, 9, 2).texOffs(26, 51).mirror(true).addBox(-1, 8.5F, -1.5F, 3, 2, 3), PartPose.offsetAndRotation(4.5F, -7, 0, 0, 0, -0.1F));
		PartDefinition p_claw_l = p_arm_l.addOrReplaceChild("claw_l", CubeListBuilder.create().texOffs(39, 51).mirror(false).addBox(-1.5F, 0, -1.5F, 3, 4, 0.5F).texOffs(38, 58).mirror(false).addBox(-1.5F, 0, 0, 3, 3, 0.5F), PartPose.offsetAndRotation(-0.5F, 10.5F, 0, 0, 0, 0));
		PartDefinition p_claw_r = p_arm_r.addOrReplaceChild("claw_r", CubeListBuilder.create().texOffs(47, 51).mirror(false).addBox(-1.5F, 0, -1.5F, 3, 4, 0.5F).texOffs(46, 58).mirror(false).addBox(-1.5F, 0, 0, 3, 3, 0.5F), PartPose.offsetAndRotation(0.5F, 10.5F, 0, 0, 0, 0));
		PartDefinition p_paw_l = p_arm_l.addOrReplaceChild("paw_l", CubeListBuilder.create().texOffs(0, 41).mirror(false).addBox(-2.5F, 0, -2.5F, 5, 4, 5), PartPose.offsetAndRotation(-0.5F, 8, 0, 0, 0, 0));
		PartDefinition p_paw_r = p_arm_r.addOrReplaceChild("paw_r", CubeListBuilder.create().texOffs(21, 41).mirror(true).addBox(-2.5F, 0, -2.5F, 5, 4, 5), PartPose.offsetAndRotation(0.5F, 8, 0, 0, 0, 0));
		PartDefinition p_snuff = p_arm_r.addOrReplaceChild("snuff", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-0.5F, -12, -0.5F, 1, 15, 1).texOffs(0, 51).mirror(false).addBox(-1.5F, -15, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(0.5F, 9.5F, -2, -0.2F, 0, 0));
		PartDefinition p_leg_l = p_root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(0, 17).mirror(false).addBox(-1, 0, -1, 2, 9.5F, 2).texOffs(0, 58).mirror(false).addBox(-1.5F, 9, -2.5F, 3, 1, 3.5F), PartPose.offsetAndRotation(-2, 14, 0.5F, 0, 0, 0));
		PartDefinition p_leg_r = p_root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(9, 17).mirror(true).addBox(-1, 0, -1, 2, 9.5F, 2).texOffs(14, 58).mirror(true).addBox(-1.5F, 9, -2.5F, 3, 1, 3.5F), PartPose.offsetAndRotation(2, 14, 0.5F, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}
	// END SERVANT

	public static LayerDefinition pannochkaMesh() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
			.texOffs(0, 0).addBox(-4, -5, -2, 8, 8, 4)
			.texOffs(25, 0).addBox(-4, 1, -3, 8, 2, 6)
			.texOffs(54, 0).addBox(-5, 3, -3, 10, 5, 6)
			.texOffs(87, 0).addBox(-6, 8, -4, 12, 3, 8)
			.texOffs(128, 0).addBox(-5, 8, -5, 10, 1, 1), PartPose.offset(0, 13, 0));
		body.addOrReplaceChild("head", CubeListBuilder.create()
			.texOffs(151, 0).addBox(-4, -7, -4, 8, 7, 7)
			.texOffs(182, 0).addBox(-5, -8, -3, 10, 2, 7)
			.texOffs(217, 0).addBox(-5, -7, 1, 10, 10, 3)
			.texOffs(0, 15).addBox(-5, -7, -3, 2, 8, 4)
			.texOffs(13, 15).addBox(3, -7, -3, 2, 8, 4)
			.texOffs(26, 15).addBox(-3, -5, -5, 2, 1, 1)
			.texOffs(33, 15).addBox(1, -5, -5, 2, 1, 1)
			.texOffs(40, 15).addBox(-1, -2, -5, 2, 1, 1)
			.texOffs(47, 15).addBox(-4, -8, -4, 8, 1, 6), PartPose.offset(0, -6, 0));
		body.addOrReplaceChild("left_arm", CubeListBuilder.create()
			.texOffs(76, 15).addBox(-3, -1, -2, 3, 7, 4)
			.texOffs(91, 15).addBox(-3, 4, -2, 3, 1, 4)
			.texOffs(106, 15).addBox(-3, 6, -1, 3, 2, 2), PartPose.offset(-4, -4, 0));
		body.addOrReplaceChild("right_arm", CubeListBuilder.create()
			.texOffs(117, 15).addBox(0, -1, -2, 3, 7, 4)
			.texOffs(132, 15).addBox(0, 4, -2, 3, 1, 4)
			.texOffs(147, 15).addBox(0, 6, -1, 3, 2, 2), PartPose.offset(4, -4, 0));
		return LayerDefinition.create(mesh, 256, 128);
	}

	@SuppressWarnings("unused")
	private static CubeDeformation grow(float g) { return new CubeDeformation(g); }
}
