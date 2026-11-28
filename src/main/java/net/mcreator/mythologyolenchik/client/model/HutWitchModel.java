package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;

import net.mcreator.mythologyolenchik.hut.HutWitchEntity;
import net.mcreator.mythologyolenchik.talk.Talk;

/** Відьми з хатинок (4 баби, кожна — бабуся / відьма). ЗГЕНЕРОВАНО скриптом blockbench/witch_gen.py — правте скрипт. */
public class HutWitchModel extends HierarchicalModel<HutWitchEntity> {
	public static final ModelLayerLocation[] LAYERS = {new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_0"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_1"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_2"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "hut_witch_3"), "main")};
	private static final String[][][] WITCH_PARTS = {{{"witch", "right_leg", "w_toe_right"}, {"witch", "left_leg", "w_toe_left"}, {"witch", "skirt", "w_rags"}, {"witch", "body", "w_shawl"}, {"witch", "body", "head", "w_nose"}, {"witch", "body", "head", "w_hair"}, {"witch", "body", "head", "w_hat"}, {"witch", "body", "right_arm", "w_ladle"}}, {{"witch", "right_leg", "w_toe_right"}, {"witch", "left_leg", "w_toe_left"}, {"witch", "skirt", "w_rags"}, {"witch", "body", "w_shawl"}, {"witch", "body", "w_cloak"}, {"witch", "body", "head", "w_nose"}, {"witch", "body", "head", "w_hair"}, {"witch", "body", "head", "w_hat"}, {"witch", "body", "right_arm", "w_staff"}}, {{"witch", "right_leg", "w_toe_right"}, {"witch", "left_leg", "w_toe_left"}, {"witch", "skirt", "w_rags"}, {"witch", "body", "w_shawl"}, {"witch", "body", "w_herbs"}, {"witch", "body", "head", "w_nose"}, {"witch", "body", "head", "w_hair"}, {"witch", "body", "head", "w_hood"}}, {{"witch", "right_leg", "w_toe_right"}, {"witch", "left_leg", "w_toe_left"}, {"witch", "skirt", "w_rags"}, {"witch", "body", "w_shawl"}, {"witch", "body", "w_cloak"}, {"witch", "body", "head", "w_nose"}, {"witch", "body", "head", "w_hair"}, {"witch", "body", "head", "w_hat"}, {"witch", "body", "right_arm", "w_broom"}}};
	private static final String[][][] GRANNY_PARTS = {{{"witch", "skirt", "g_apron"}, {"witch", "body", "g_keptar"}, {"witch", "body", "g_beads"}, {"witch", "body", "head", "jaw", "g_knot"}, {"witch", "body", "head", "g_nose"}, {"witch", "body", "head", "g_kerchief"}, {"witch", "body", "left_arm", "g_spindle"}}, {{"witch", "skirt", "g_apron"}, {"witch", "body", "g_keptar"}, {"witch", "body", "g_beads"}, {"witch", "body", "g_shawl"}, {"witch", "body", "head", "jaw", "g_knot"}, {"witch", "body", "head", "g_nose"}, {"witch", "body", "head", "g_kerchief"}, {"witch", "body", "right_arm", "g_cane"}}, {{"witch", "skirt", "g_apron"}, {"witch", "body", "g_keptar"}, {"witch", "body", "g_beads"}, {"witch", "body", "head", "jaw", "g_knot"}, {"witch", "body", "head", "g_nose"}, {"witch", "body", "head", "g_kerchief"}, {"witch", "body", "left_arm", "g_basket"}}, {{"witch", "skirt", "g_apron"}, {"witch", "body", "g_keptar"}, {"witch", "body", "g_beads"}, {"witch", "body", "g_shawl"}, {"witch", "body", "head", "jaw", "g_knot"}, {"witch", "body", "head", "g_nose"}, {"witch", "body", "head", "g_kerchief"}, {"witch", "body", "right_arm", "g_cane"}}};

	private final ModelPart root, witch, body, head, jaw, lid, skirt, rightArm, leftArm, rightLeg, leftLeg;
	private final ModelPart[] wParts, gParts;

	public HutWitchModel(ModelPart root, int variant) {
		this.root = root;
		this.witch = root.getChild("witch");
		this.body = witch.getChild("body");
		this.head = body.getChild("head");
		this.jaw = head.getChild("jaw");
		this.lid = head.getChild("lid");
		this.skirt = witch.getChild("skirt");
		this.rightArm = body.getChild("right_arm");
		this.leftArm = body.getChild("left_arm");
		this.rightLeg = witch.getChild("right_leg");
		this.leftLeg = witch.getChild("left_leg");
		this.wParts = parts(root, WITCH_PARTS[variant]);
		this.gParts = parts(root, GRANNY_PARTS[variant]);
	}

	private static ModelPart[] parts(ModelPart root, String[][] paths) {
		ModelPart[] out = new ModelPart[paths.length];
		for (int i = 0; i < paths.length; i++) {
			ModelPart p = root;
			for (String s : paths[i])
				p = p.getChild(s);
			out[i] = p;
		}
		return out;
	}

	@Override
	public ModelPart root() {
		return root;
	}

	@Override
	public void setupAnim(HutWitchEntity e, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		boolean w = e.isWitchForm();
		for (ModelPart p : wParts)
			p.visible = w;
		for (ModelPart p : gParts)
			p.visible = !w;
		head.yRot += netHeadYaw * Mth.DEG_TO_RAD * 0.8F;
		head.xRot += headPitch * Mth.DEG_TO_RAD * 0.5F;
		float sw = Mth.clamp(Mth.cos(limbSwing * 0.6662F) * 1.1F * limbSwingAmount, -0.5F, 0.5F); // крок під спідницею
		rightLeg.xRot += sw;
		leftLeg.xRot -= sw;
		rightArm.xRot -= sw * 0.4F;
		leftArm.xRot += sw * 0.4F;
		skirt.zRot += Mth.sin(limbSwing * 0.6662F) * 0.05F * limbSwingAmount;
		body.xRot += Mth.sin(age * 0.05F) * 0.02F; // дихає
		// кліпає: раз на кілька секунд, у кожної баби — свій ритм
		float bl = (age + e.getId() * 37) % 97F;
		lid.visible = bl < 3F;
		// говорить: щелепа за складами з субтитрів; мовчки — ледь жує губами
		float talk = Talk.mouth(e, age - e.tickCount);
		if (talk >= 0) {
			jaw.xRot += talk * 0.42F;
			head.xRot -= talk * 0.05F;
			head.zRot += Mth.sin(age * 0.21F) * 0.04F;
		} else
			jaw.xRot += Math.max(0F, Mth.sin(age * 0.09F)) * 0.04F;
		if (w) {
			// відьма: руки-пазурі вперед, пальці ворушаться
			rightArm.xRot -= 0.35F + Mth.sin(age * 0.15F) * 0.08F;
			leftArm.xRot -= 0.55F + Mth.cos(age * 0.15F) * 0.1F;
			leftArm.zRot -= 0.15F;
			float laugh = e.laughAmount(age);
			if (laugh > 0) {
				head.xRot -= (0.35F + Mth.sin(age * 1.6F) * 0.15F) * laugh;
				jaw.xRot += (0.35F + Mth.sin(age * 1.6F) * 0.2F) * laugh;
				body.zRot += Mth.sin(age * 1.2F) * 0.06F * laugh;
				leftArm.xRot -= 0.6F * laugh;
			}
		} else {
			// бабуся: зрідка кивне сама до себе, руки складені
			head.zRot += Mth.sin(age * 0.031F) * 0.05F;
			rightArm.xRot -= 0.12F;
			leftArm.xRot -= 0.12F;
		}
		float t = e.transformAmount(age);
		if (t > 0) {
			// обертається вихором
			witch.yRot += t * t * Mth.TWO_PI * 2;
			witch.y -= Mth.sin(t * Mth.PI) * 3;
		}
	}

	public static LayerDefinition createBodyLayer0() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_witch = p_root.addOrReplaceChild("witch", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_witch.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(105, 30).addBox(-0.9F, 0F, -0.9F, 1.8F, 7.5F, 1.8F).texOffs(49, 52).addBox(-1.2F, 5.9F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(-1.65F, -7.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_right = p_right_leg.addOrReplaceChild("w_toe_right", CubeListBuilder.create().texOffs(104, 60).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 6.3F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_left_leg = p_witch.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(114, 30).addBox(-0.9F, 0F, -0.9F, 1.8F, 7.5F, 1.8F).texOffs(64, 52).addBox(-1.2F, 5.9F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(1.65F, -7.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_left = p_left_leg.addOrReplaceChild("w_toe_left", CubeListBuilder.create().texOffs(113, 60).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 6.3F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_skirt = p_witch.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(92, 0).addBox(-3.9F, -0.4F, -3.2F, 7.8F, 6.5F, 6.4F).texOffs(57, 0).addBox(-4.4F, -0.8F, -3.7F, 8.8F, 5.3F, 7.4F),
				PartPose.offsetAndRotation(0F, -7.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_apron = p_skirt.addOrReplaceChild("g_apron", CubeListBuilder.create().texOffs(79, 52).addBox(-3F, -0.6F, -3.95F, 6F, 4.7F, 0.25F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_rags = p_skirt.addOrReplaceChild("w_rags", CubeListBuilder.create().texOffs(58, 60).addBox(-3.1F, 4.1F, -3.9F, 1.4F, 2.4F, 0.2F).texOffs(24, 60).addBox(-0.6F, 4.1F, -3.9F, 1.4F, 3.4F, 0.2F).texOffs(65, 60).addBox(1.7F, 4.1F, -3.9F, 1.4F, 2.4F, 0.2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_witch.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 16).addBox(-3.3F, -7F, -2.6F, 6.6F, 7F, 5.2F).texOffs(56, 41).addBox(-3.3F, -1.6F, -2.6F, 6.6F, 1.2F, 5.2F, new CubeDeformation(0.22F)).texOffs(94, 52).addBox(-2.5F, -4F, -3.6F, 5F, 3.6F, 1F),
				PartPose.offsetAndRotation(0F, -7.5F, 0F, 0.12F, 0F, 0F));
		PartDefinition p_g_keptar = p_body.addOrReplaceChild("g_keptar", CubeListBuilder.create().texOffs(27, 16).addBox(-3.3F, -6.6F, -2.6F, 6.6F, 5.2F, 5.2F, new CubeDeformation(0.32F)),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_beads = p_body.addOrReplaceChild("g_beads", CubeListBuilder.create().texOffs(89, 60).addBox(-2.7F, 0.4F, -0.5F, 5.4F, 1.2F, 0.6F, new CubeDeformation(0.1F)),
				PartPose.offsetAndRotation(0F, -7F, -2.6F, 0F, 0F, 0F));
		PartDefinition p_w_shawl = p_body.addOrReplaceChild("w_shawl", CubeListBuilder.create().texOffs(29, 30).addBox(-3.3F, -0.3F, -2.6F, 6.6F, 3.2F, 5.2F, new CubeDeformation(0.5F)),
				PartPose.offsetAndRotation(0F, -7F, 0F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(84, 16).addBox(-3.2F, -6.6F, -3F, 6.4F, 5F, 6F),
				PartPose.offsetAndRotation(0F, -7F, 0F, -0.102F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 52).addBox(-2.85F, 0.02F, -4.68F, 5.7F, 1.6F, 4.6F).texOffs(9, 66).addBox(-0.8F, 0.7F, -5.05F, 1.6F, 1.2F, 0.8F),
				PartPose.offsetAndRotation(0F, -1.6F, 1.8F, 0F, 0F, 0F));
		PartDefinition p_g_knot = p_jaw.addOrReplaceChild("g_knot", CubeListBuilder.create().texOffs(0, 66).addBox(-1F, -0.2F, -0.6F, 2F, 1F, 1.4F).texOffs(37, 66).addBox(-1.4F, 0.6F, -0.4F, 1F, 1.6F, 0.4F).texOffs(42, 66).addBox(0.4F, 0.6F, -0.4F, 1F, 1.4F, 0.4F),
				PartPose.offsetAndRotation(0F, 1.6F, -4.4F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(16, 66).addBox(-2.094F, 0F, -0.14F, 1.5F, 1.4F, 0.12F).texOffs(23, 66).addBox(0.594F, 0F, -0.14F, 1.5F, 1.4F, 0.12F),
				PartPose.offsetAndRotation(0F, -4F, -3F, 0F, 0F, 0F));
		PartDefinition p_g_nose = p_head.addOrReplaceChild("g_nose", CubeListBuilder.create().texOffs(31, 60).addBox(-0.6F, -0.8F, -1.1F, 1.2F, 1.8F, 1.1F),
				PartPose.offsetAndRotation(0F, -2.97F, -3F, 0F, 0F, 0F));
		PartDefinition p_w_nose = p_head.addOrReplaceChild("w_nose", CubeListBuilder.create().texOffs(40, 60).addBox(-1F, -1F, -2F, 2F, 2F, 2F).texOffs(47, 66).addBox(0.4F, -1.5F, -1.8F, 0.9F, 0.9F, 0.9F),
				PartPose.offsetAndRotation(0F, -3.102F, -3F, 0.3F, 0F, 0F));
		PartDefinition p_w_hair = p_head.addOrReplaceChild("w_hair", CubeListBuilder.create().texOffs(75, 30).addBox(-4.8F, -5.6F, -2F, 2F, 5F, 5F).texOffs(90, 30).addBox(2.8F, -5.6F, -2F, 2F, 5F, 5F).texOffs(56, 30).addBox(-3.2F, -5.6F, 2.6F, 6.4F, 7.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_hat = p_head.addOrReplaceChild("w_hat", CubeListBuilder.create().texOffs(0, 0).addBox(-6.7F, -0.8F, -6.7F, 13.4F, 0.8F, 13.4F).texOffs(0, 30).addBox(-3.4F, -3F, -3.4F, 6.8F, 2.2F, 6.8F).texOffs(18, 41).addBox(-3.55F, -1.9F, -3.55F, 7.1F, 1F, 7.1F).texOffs(30, 66).addBox(-0.9F, -2.1F, -3.8F, 1.8F, 1.4F, 0.3F).texOffs(23, 52).addBox(-2.4F, -5F, -2.4F, 4.8F, 2F, 4.8F),
				PartPose.offsetAndRotation(0F, -5.8F, 0F, -0.1F, 0F, 0.06F));
		PartDefinition p_hat_tip = p_w_hat.addOrReplaceChild("hat_tip", CubeListBuilder.create().texOffs(107, 52).addBox(-1.5F, -2F, -1.5F, 3F, 2F, 3F),
				PartPose.offsetAndRotation(0F, -5F, 0F, 0.1F, 0F, 0.35F));
		PartDefinition p_g_kerchief = p_head.addOrReplaceChild("g_kerchief", CubeListBuilder.create().texOffs(100, 41).addBox(-3.2F, -7.4F, -3F, 6.4F, 1F, 6F, new CubeDeformation(0.3F)).texOffs(72, 60).addBox(-3.2F, -6.6F, -3.45F, 6.4F, 1.1F, 1F, new CubeDeformation(0.1F)).texOffs(54, 16).addBox(-4.1F, -6.6F, -3F, 1F, 6F, 6F).texOffs(69, 16).addBox(3.1F, -6.6F, -3F, 1F, 6F, 6F).texOffs(83, 41).addBox(-3.2F, -6.6F, 2.9F, 6.4F, 6.2F, 1F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_kerchief_flap = p_g_kerchief.addOrReplaceChild("kerchief_flap", CubeListBuilder.create().texOffs(13, 60).addBox(-2F, -1F, 0F, 4F, 3.4F, 0.6F),
				PartPose.offsetAndRotation(0F, -1.2F, 3.9F, 0.35F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 41).addBox(-0.9F, -1F, -0.9F, 1.8F, 7.4F, 1.8F),
				PartPose.offsetAndRotation(-4.2F, -6F, 0F, -0.222F, 0F, 0.08F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(9, 41).addBox(-0.9F, -1F, -0.9F, 1.8F, 7.4F, 1.8F),
				PartPose.offsetAndRotation(4.2F, -6F, 0F, -0.222F, 0F, -0.08F));
		PartDefinition p_w_ladle = p_right_arm.addOrReplaceChild("w_ladle", CubeListBuilder.create().texOffs(51, 41).addBox(-0.5F, -1F, -0.5F, 1F, 8F, 1F).texOffs(0, 60).addBox(-1.5F, 7F, -1.5F, 3F, 2F, 3F),
				PartPose.offsetAndRotation(0F, 5.4F, -0.5F, -1.2F, 0F, 0F));
		PartDefinition p_g_spindle = p_left_arm.addOrReplaceChild("g_spindle", CubeListBuilder.create().texOffs(44, 52).addBox(-0.3F, -2F, -0.3F, 0.6F, 6F, 0.6F).texOffs(49, 60).addBox(-0.8F, 0.5F, -0.8F, 1.6F, 2F, 1.6F),
				PartPose.offsetAndRotation(0F, 5.4F, -0.5F, -0.9F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer1() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_witch = p_root.addOrReplaceChild("witch", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_witch.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(30, 23).addBox(-0.9F, 0F, -0.9F, 1.8F, 10.5F, 1.8F).texOffs(19, 58).addBox(-1.2F, 8.9F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(-1.2F, -10.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_right = p_right_leg.addOrReplaceChild("w_toe_right", CubeListBuilder.create().texOffs(37, 65).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 9.3F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_left_leg = p_witch.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(39, 23).addBox(-0.9F, 0F, -0.9F, 1.8F, 10.5F, 1.8F).texOffs(34, 58).addBox(-1.2F, 8.9F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(1.2F, -10.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_left = p_left_leg.addOrReplaceChild("w_toe_left", CubeListBuilder.create().texOffs(46, 65).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 9.3F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_skirt = p_witch.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(68, 0).addBox(-3F, -0.4F, -2.4F, 6F, 9.5F, 4.8F).texOffs(41, 0).addBox(-3.5F, -0.8F, -2.9F, 7F, 8.3F, 5.8F),
				PartPose.offsetAndRotation(0F, -10.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_apron = p_skirt.addOrReplaceChild("g_apron", CubeListBuilder.create().texOffs(66, 37).addBox(-2.1F, -0.6F, -3.15F, 4.2F, 7.7F, 0.25F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_rags = p_skirt.addOrReplaceChild("w_rags", CubeListBuilder.create().texOffs(98, 58).addBox(-2.2F, 7.1F, -3.1F, 1.4F, 2.4F, 0.2F).texOffs(82, 58).addBox(-0.6F, 7.1F, -3.1F, 1.4F, 3.4F, 0.2F).texOffs(105, 58).addBox(0.8F, 7.1F, -3.1F, 1.4F, 2.4F, 0.2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_witch.addOrReplaceChild("body", CubeListBuilder.create().texOffs(91, 0).addBox(-2.4F, -9.4F, -1.8F, 4.8F, 9.4F, 3.6F).texOffs(0, 58).addBox(-2.4F, -1.6F, -1.8F, 4.8F, 1.2F, 3.6F, new CubeDeformation(0.22F)),
				PartPose.offsetAndRotation(0F, -10.5F, 0F, 0.2F, 0F, 0F));
		PartDefinition p_g_keptar = p_body.addOrReplaceChild("g_keptar", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_beads = p_body.addOrReplaceChild("g_beads", CubeListBuilder.create().texOffs(15, 65).addBox(-1.8F, 0.4F, -0.5F, 3.6F, 1.2F, 0.6F, new CubeDeformation(0.1F)),
				PartPose.offsetAndRotation(0F, -9.4F, -1.8F, 0F, 0F, 0F));
		PartDefinition p_g_shawl = p_body.addOrReplaceChild("g_shawl", CubeListBuilder.create().texOffs(108, 37).addBox(-2.4F, -0.2F, -1.8F, 4.8F, 3.6F, 3.6F, new CubeDeformation(0.55F)),
				PartPose.offsetAndRotation(0F, -9.4F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_shawl = p_body.addOrReplaceChild("w_shawl", CubeListBuilder.create().texOffs(0, 49).addBox(-2.4F, -0.3F, -1.8F, 4.8F, 3.2F, 3.6F, new CubeDeformation(0.5F)),
				PartPose.offsetAndRotation(0F, -9.4F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_cloak = p_body.addOrReplaceChild("w_cloak", CubeListBuilder.create().texOffs(5, 0).addBox(-3.4F, 0F, 0F, 6.8F, 17.9F, 1F),
				PartPose.offsetAndRotation(0F, -9.4F, 2F, -0.15F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(48, 23).addBox(-2.8F, -7F, -2.7F, 5.6F, 5.4F, 5.4F),
				PartPose.offsetAndRotation(0F, -9.4F, 0F, -0.17F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(76, 49).addBox(-2.45F, 0.02F, -4.2F, 4.9F, 1.6F, 4.12F).texOffs(64, 65).addBox(-0.8F, 0.7F, -4.57F, 1.6F, 1.2F, 0.8F),
				PartPose.offsetAndRotation(0F, -1.6F, 1.62F, 0F, 0F, 0F));
		PartDefinition p_g_knot = p_jaw.addOrReplaceChild("g_knot", CubeListBuilder.create().texOffs(55, 65).addBox(-1F, -0.2F, -0.6F, 2F, 1F, 1.4F).texOffs(85, 65).addBox(-1.4F, 0.6F, -0.4F, 1F, 1.6F, 0.4F).texOffs(90, 65).addBox(0.4F, 0.6F, -0.4F, 1F, 1.4F, 0.4F),
				PartPose.offsetAndRotation(0F, 1.6F, -3.92F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(71, 65).addBox(-1.926F, 0F, -0.14F, 1.5F, 1.4F, 0.12F).texOffs(78, 65).addBox(0.426F, 0F, -0.14F, 1.5F, 1.4F, 0.12F),
				PartPose.offsetAndRotation(0F, -4.2F, -2.7F, 0F, 0F, 0F));
		PartDefinition p_g_nose = p_head.addOrReplaceChild("g_nose", CubeListBuilder.create().texOffs(89, 58).addBox(-0.6F, -0.8F, -1.1F, 1.2F, 1.8F, 1.1F),
				PartPose.offsetAndRotation(0F, -3.15F, -2.7F, 0F, 0F, 0F));
		PartDefinition p_w_nose = p_head.addOrReplaceChild("w_nose", CubeListBuilder.create().texOffs(97, 49).addBox(-0.55F, -0.55F, -5F, 1.1F, 1.1F, 5F).texOffs(95, 65).addBox(-0.5F, 0.45F, -5F, 1F, 1.1F, 1F),
				PartPose.offsetAndRotation(0F, -3.29F, -2.7F, 0.3F, 0F, 0F));
		PartDefinition p_w_hair = p_head.addOrReplaceChild("w_hair", CubeListBuilder.create().texOffs(22, 0).addBox(-3.1F, -7F, 2.4F, 6.2F, 16F, 1.2F).texOffs(110, 0).addBox(-3.8F, -6F, -1.4F, 1F, 11F, 2.6F).texOffs(119, 0).addBox(2.8F, -6F, -1.4F, 1F, 11F, 2.6F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_hat = p_head.addOrReplaceChild("w_hat", CubeListBuilder.create().texOffs(0, 37).addBox(-5F, -0.8F, -5F, 10F, 0.8F, 10F).texOffs(41, 37).addBox(-3F, -5F, -3F, 6F, 4.2F, 6F).texOffs(79, 37).addBox(-3.15F, -2F, -3.15F, 6.3F, 1F, 6.3F).texOffs(19, 49).addBox(-2F, -9F, -2F, 4F, 4F, 4F),
				PartPose.offsetAndRotation(0F, -6.2F, 0F, -0.1F, 0F, 0F));
		PartDefinition p_hat_tip = p_w_hat.addOrReplaceChild("hat_tip", CubeListBuilder.create().texOffs(112, 49).addBox(-1.5F, -4F, -1.5F, 3F, 4F, 3F),
				PartPose.offsetAndRotation(0F, -9F, 0F, -0.25F, 0F, -0.15F));
		PartDefinition p_hat_tip2 = p_hat_tip.addOrReplaceChild("hat_tip2", CubeListBuilder.create().texOffs(62, 58).addBox(-1F, -4F, -1F, 2F, 4F, 2F),
				PartPose.offsetAndRotation(0F, -4F, 0F, -0.35F, 0F, 0.1F));
		PartDefinition p_hat_tip3 = p_hat_tip2.addOrReplaceChild("hat_tip3", CubeListBuilder.create().texOffs(112, 58).addBox(-0.5F, -3F, -0.5F, 1F, 3F, 1F),
				PartPose.offsetAndRotation(0F, -4F, 0F, -0.5F, 0F, 0F));
		PartDefinition p_g_kerchief = p_head.addOrReplaceChild("g_kerchief", CubeListBuilder.create().texOffs(51, 49).addBox(-2.8F, -7.8F, -2.7F, 5.6F, 1F, 5.4F, new CubeDeformation(0.3F)).texOffs(0, 65).addBox(-2.8F, -7F, -3.15F, 5.6F, 1.1F, 1F, new CubeDeformation(0.1F)).texOffs(0, 23).addBox(-3.7F, -7F, -2.7F, 1F, 6.4F, 5.4F).texOffs(15, 23).addBox(2.7F, -7F, -2.7F, 1F, 6.4F, 5.4F).texOffs(36, 49).addBox(-2.8F, -7F, 2.6F, 5.6F, 6.6F, 1F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_kerchief_flap = p_g_kerchief.addOrReplaceChild("kerchief_flap", CubeListBuilder.create().texOffs(71, 58).addBox(-2F, -1F, 0F, 4F, 3.4F, 0.6F),
				PartPose.offsetAndRotation(0F, -1.2F, 3.6F, 0.35F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(73, 23).addBox(-0.9F, -1F, -0.9F, 1.8F, 9.6F, 1.8F),
				PartPose.offsetAndRotation(-3.3F, -8.4F, 0F, -0.27F, 0F, 0.08F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(82, 23).addBox(-0.9F, -1F, -0.9F, 1.8F, 9.6F, 1.8F),
				PartPose.offsetAndRotation(3.3F, -8.4F, 0F, -0.27F, 0F, -0.08F));
		PartDefinition p_g_cane = p_right_arm.addOrReplaceChild("g_cane", CubeListBuilder.create().texOffs(91, 23).addBox(-0.5F, 0F, -0.5F, 1F, 11F, 1F).texOffs(100, 65).addBox(-0.5F, -1F, -0.5F, 3F, 1F, 1F),
				PartPose.offsetAndRotation(0F, 7.6F, -0.5F, 0.07F, 0F, 0F));
		PartDefinition p_w_staff = p_right_arm.addOrReplaceChild("w_staff", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, -10F, -0.5F, 1F, 21F, 1F).texOffs(49, 58).addBox(-1.5F, -13F, -1.5F, 3F, 3F, 3F).texOffs(26, 65).addBox(-1.2F, -10.2F, -1.6F, 2.4F, 0.8F, 2F),
				PartPose.offsetAndRotation(0F, 7.6F, -0.5F, 0.07F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer2() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_witch = p_root.addOrReplaceChild("witch", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_witch.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(78, 16).addBox(-0.9F, 0F, -0.9F, 1.8F, 9F, 1.8F).texOffs(78, 39).addBox(-1.2F, 7.4F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(-1.35F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_right = p_right_leg.addOrReplaceChild("w_toe_right", CubeListBuilder.create().texOffs(28, 53).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 7.8F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_left_leg = p_witch.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(87, 16).addBox(-0.9F, 0F, -0.9F, 1.8F, 9F, 1.8F).texOffs(93, 39).addBox(-1.2F, 7.4F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(1.35F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_left = p_left_leg.addOrReplaceChild("w_toe_left", CubeListBuilder.create().texOffs(37, 53).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 7.8F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_skirt = p_witch.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(65, 0).addBox(-3.3F, -0.4F, -2.7F, 6.6F, 8F, 5.4F).texOffs(34, 0).addBox(-3.8F, -0.8F, -3.2F, 7.6F, 6.8F, 6.4F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_apron = p_skirt.addOrReplaceChild("g_apron", CubeListBuilder.create().texOffs(69, 29).addBox(-2.4F, -0.6F, -3.45F, 4.8F, 6.2F, 0.25F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_rags = p_skirt.addOrReplaceChild("w_rags", CubeListBuilder.create().texOffs(80, 47).addBox(-2.5F, 5.6F, -3.4F, 1.4F, 2.4F, 0.2F).texOffs(39, 47).addBox(-0.6F, 5.6F, -3.4F, 1.4F, 3.4F, 0.2F).texOffs(87, 47).addBox(1.1F, 5.6F, -3.4F, 1.4F, 2.4F, 0.2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_witch.addOrReplaceChild("body", CubeListBuilder.create().texOffs(92, 0).addBox(-2.7F, -8F, -2.1F, 5.4F, 8F, 4.2F).texOffs(0, 39).addBox(-2.7F, -1.6F, -2.1F, 5.4F, 1.2F, 4.2F, new CubeDeformation(0.22F)),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0.3F, 0F, 0F));
		PartDefinition p_g_keptar = p_body.addOrReplaceChild("g_keptar", CubeListBuilder.create().texOffs(0, 16).addBox(-2.7F, -7.6F, -2.1F, 5.4F, 6.2F, 4.2F, new CubeDeformation(0.32F)),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_beads = p_body.addOrReplaceChild("g_beads", CubeListBuilder.create().texOffs(15, 53).addBox(-2.1F, 0.4F, -0.5F, 4.2F, 1.2F, 0.6F, new CubeDeformation(0.1F)),
				PartPose.offsetAndRotation(0F, -8F, -2.1F, 0F, 0F, 0F));
		PartDefinition p_w_shawl = p_body.addOrReplaceChild("w_shawl", CubeListBuilder.create().texOffs(0, 29).addBox(-2.7F, -0.3F, -2.1F, 5.4F, 3.2F, 4.2F, new CubeDeformation(0.5F)),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_herbs = p_body.addOrReplaceChild("w_herbs", CubeListBuilder.create().texOffs(46, 47).addBox(-2.7F, 0F, -1F, 1.6F, 4F, 1F).texOffs(94, 47).addBox(1.1F, 0F, -1F, 1.6F, 3F, 1F).texOffs(53, 47).addBox(-0.9F, -0.4F, -1.4F, 1.8F, 2F, 1.2F),
				PartPose.offsetAndRotation(0F, -1.2F, -2.1F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(53, 16).addBox(-3F, -6.4F, -2.8F, 6F, 4.8F, 5.6F),
				PartPose.offsetAndRotation(0F, -8F, 0F, -0.255F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(23, 39).addBox(-2.65F, 0.02F, -4.36F, 5.3F, 1.6F, 4.28F).texOffs(73, 53).addBox(-0.8F, 0.7F, -4.73F, 1.6F, 1.2F, 0.8F),
				PartPose.offsetAndRotation(0F, -1.6F, 1.68F, 0F, 0F, 0F));
		PartDefinition p_g_knot = p_jaw.addOrReplaceChild("g_knot", CubeListBuilder.create().texOffs(46, 53).addBox(-1F, -0.2F, -0.6F, 2F, 1F, 1.4F).texOffs(115, 53).addBox(-1.4F, 0.6F, -0.4F, 1F, 1.6F, 0.4F).texOffs(120, 53).addBox(0.4F, 0.6F, -0.4F, 1F, 1.4F, 0.4F),
				PartPose.offsetAndRotation(0F, 1.6F, -4.08F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(80, 53).addBox(-2.01F, 0F, -0.14F, 1.5F, 1.4F, 0.12F).texOffs(87, 53).addBox(0.51F, 0F, -0.14F, 1.5F, 1.4F, 0.12F),
				PartPose.offsetAndRotation(0F, -3.9F, -2.8F, 0F, 0F, 0F));
		PartDefinition p_g_nose = p_head.addOrReplaceChild("g_nose", CubeListBuilder.create().texOffs(62, 47).addBox(-0.6F, -0.8F, -1.1F, 1.2F, 1.8F, 1.1F),
				PartPose.offsetAndRotation(0F, -2.88F, -2.8F, 0F, 0F, 0F));
		PartDefinition p_w_nose = p_head.addOrReplaceChild("w_nose", CubeListBuilder.create().texOffs(17, 47).addBox(-0.6F, -0.6F, -3F, 1.2F, 1.2F, 3F).texOffs(0, 57).addBox(-0.45F, 0.5F, -3F, 0.9F, 1F, 0.9F),
				PartPose.offsetAndRotation(0F, -3.008F, -2.8F, 0.3F, 0F, 0F));
		PartDefinition p_w_hair = p_head.addOrReplaceChild("w_hair", CubeListBuilder.create().texOffs(94, 53).addBox(-3F, -6.4F, -3.8F, 2F, 2F, 1F).texOffs(82, 29).addBox(-5F, -3.4F, -2.8F, 1F, 4.4F, 3F).texOffs(101, 53).addBox(1F, -6.4F, -3.8F, 2F, 2F, 1F).texOffs(91, 29).addBox(4F, -3.4F, -2.8F, 1F, 4.4F, 3F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_hood = p_head.addOrReplaceChild("w_hood", CubeListBuilder.create().texOffs(38, 29).addBox(-4F, -7.4F, -3.3F, 8F, 1F, 6.6F).texOffs(0, 0).addBox(-4F, -6.4F, -3.3F, 1F, 7.4F, 6.6F).texOffs(17, 0).addBox(3F, -6.4F, -3.3F, 1F, 7.4F, 6.6F).texOffs(23, 29).addBox(-3F, -6.4F, 2.8F, 6F, 7.4F, 1F).texOffs(71, 47).addBox(-1F, -5.4F, 3.8F, 2F, 2F, 2F).texOffs(55, 53).addBox(0.5F, -9.4F, -1F, 2F, 1F, 2F).texOffs(5, 57).addBox(1F, -8.4F, -0.5F, 1F, 1F, 1F).texOffs(64, 53).addBox(-3F, -8.4F, 1F, 1.4F, 1F, 1.4F).texOffs(108, 53).addBox(-5F, -4.4F, 0F, 1F, 1F, 2F).texOffs(101, 47).addBox(-4F, -7.8F, -1.8F, 8F, 0.4F, 2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_kerchief = p_head.addOrReplaceChild("g_kerchief", CubeListBuilder.create().texOffs(100, 29).addBox(-3F, -7.2F, -2.8F, 6F, 1F, 5.6F, new CubeDeformation(0.3F)).texOffs(0, 53).addBox(-3F, -6.4F, -3.25F, 6F, 1.1F, 1F, new CubeDeformation(0.1F)).texOffs(23, 16).addBox(-3.9F, -6.4F, -2.8F, 1F, 5.8F, 5.6F).texOffs(38, 16).addBox(2.9F, -6.4F, -2.8F, 1F, 5.8F, 5.6F).texOffs(63, 39).addBox(-3F, -6.4F, 2.7F, 6F, 6F, 1F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_kerchief_flap = p_g_kerchief.addOrReplaceChild("kerchief_flap", CubeListBuilder.create().texOffs(28, 47).addBox(-2F, -1F, 0F, 4F, 3.4F, 0.6F),
				PartPose.offsetAndRotation(0F, -1.2F, 3.7F, 0.35F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(96, 16).addBox(-0.9F, -1F, -0.9F, 1.8F, 8.2F, 1.8F),
				PartPose.offsetAndRotation(-3.6F, -7F, 0F, -0.33F, 0F, 0.08F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(105, 16).addBox(-0.9F, -1F, -0.9F, 1.8F, 8.2F, 1.8F),
				PartPose.offsetAndRotation(3.6F, -7F, 0F, -0.33F, 0F, -0.08F));
		PartDefinition p_g_basket = p_left_arm.addOrReplaceChild("g_basket", CubeListBuilder.create().texOffs(46, 39).addBox(-2F, 1F, -2F, 4F, 3F, 4F).texOffs(108, 39).addBox(-0.5F, -1F, -2F, 1F, 2F, 4F).texOffs(0, 47).addBox(-1.6F, 0.4F, -1.6F, 3.2F, 0.8F, 3.2F),
				PartPose.offsetAndRotation(0F, 6.2F, -0.5F, 0.03F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer3() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_witch = p_root.addOrReplaceChild("witch", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_witch.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(53, 30).addBox(-0.9F, 0F, -0.9F, 1.8F, 8F, 1.8F).texOffs(53, 52).addBox(-1.2F, 6.4F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(-1.35F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_right = p_right_leg.addOrReplaceChild("w_toe_right", CubeListBuilder.create().texOffs(56, 60).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 6.8F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_left_leg = p_witch.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(62, 30).addBox(-0.9F, 0F, -0.9F, 1.8F, 8F, 1.8F).texOffs(68, 52).addBox(-1.2F, 6.4F, -2.2F, 2.4F, 1.6F, 3.2F),
				PartPose.offsetAndRotation(1.35F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_toe_left = p_left_leg.addOrReplaceChild("w_toe_left", CubeListBuilder.create().texOffs(65, 60).addBox(-0.6F, -0.4F, -1.8F, 1.2F, 0.9F, 1.9F),
				PartPose.offsetAndRotation(0F, 6.8F, -2.2F, 0.5F, 0F, 0F));
		PartDefinition p_skirt = p_witch.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 16).addBox(-3.3F, -0.4F, -2.8F, 6.6F, 7F, 5.6F).texOffs(87, 0).addBox(-3.8F, -0.8F, -3.3F, 7.6F, 5.8F, 6.6F),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_apron = p_skirt.addOrReplaceChild("g_apron", CubeListBuilder.create().texOffs(40, 52).addBox(-2.4F, -0.6F, -3.55F, 4.8F, 5.2F, 0.25F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_rags = p_skirt.addOrReplaceChild("w_rags", CubeListBuilder.create().texOffs(9, 60).addBox(-2.5F, 4.6F, -3.5F, 1.4F, 2.4F, 0.2F).texOffs(116, 52).addBox(-0.6F, 4.6F, -3.5F, 1.4F, 3.4F, 0.2F).texOffs(16, 60).addBox(1.1F, 4.6F, -3.5F, 1.4F, 2.4F, 0.2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_witch.addOrReplaceChild("body", CubeListBuilder.create().texOffs(27, 16).addBox(-2.7F, -8F, -2.2F, 5.4F, 8F, 4.4F).texOffs(102, 42).addBox(-2.7F, -1.6F, -2.2F, 5.4F, 1.2F, 4.4F, new CubeDeformation(0.22F)).texOffs(42, 42).addBox(-1.9F, -8F, 2.2F, 3.8F, 5F, 2.2F),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0.72F, 0F, 0F));
		PartDefinition p_g_keptar = p_body.addOrReplaceChild("g_keptar", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_g_beads = p_body.addOrReplaceChild("g_beads", CubeListBuilder.create().texOffs(43, 60).addBox(-2.1F, 0.4F, -0.5F, 4.2F, 1.2F, 0.6F, new CubeDeformation(0.1F)),
				PartPose.offsetAndRotation(0F, -8F, -2.2F, 0F, 0F, 0F));
		PartDefinition p_g_shawl = p_body.addOrReplaceChild("g_shawl", CubeListBuilder.create().texOffs(71, 30).addBox(-2.7F, -0.2F, -2.2F, 5.4F, 3.6F, 4.4F, new CubeDeformation(0.55F)),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_shawl = p_body.addOrReplaceChild("w_shawl", CubeListBuilder.create().texOffs(94, 30).addBox(-2.7F, -0.3F, -2.2F, 5.4F, 3.2F, 4.4F, new CubeDeformation(0.5F)),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_cloak = p_body.addOrReplaceChild("w_cloak", CubeListBuilder.create().texOffs(0, 0).addBox(-3.7F, 0F, 0F, 7.4F, 14F, 1F),
				PartPose.offsetAndRotation(0F, -8F, 4.4F, -0.54F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(94, 16).addBox(-3F, -6.6F, -2.8F, 6F, 5F, 5.6F),
				PartPose.offsetAndRotation(0F, -8F, -0.8F, -0.612F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 52).addBox(-2.65F, 0.02F, -4.36F, 5.3F, 1.6F, 4.28F).texOffs(92, 60).addBox(-0.8F, 0.7F, -4.73F, 1.6F, 1.2F, 0.8F),
				PartPose.offsetAndRotation(0F, -1.6F, 1.68F, 0F, 0F, 0F));
		PartDefinition p_g_knot = p_jaw.addOrReplaceChild("g_knot", CubeListBuilder.create().texOffs(74, 60).addBox(-1F, -0.2F, -0.6F, 2F, 1F, 1.4F).texOffs(113, 60).addBox(-1.4F, 0.6F, -0.4F, 1F, 1.6F, 0.4F).texOffs(118, 60).addBox(0.4F, 0.6F, -0.4F, 1F, 1.4F, 0.4F),
				PartPose.offsetAndRotation(0F, 1.6F, -4.08F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(99, 60).addBox(-2.01F, 0F, -0.14F, 1.5F, 1.4F, 0.12F).texOffs(106, 60).addBox(0.51F, 0F, -0.14F, 1.5F, 1.4F, 0.12F),
				PartPose.offsetAndRotation(0F, -4F, -2.8F, 0F, 0F, 0F));
		PartDefinition p_g_nose = p_head.addOrReplaceChild("g_nose", CubeListBuilder.create().texOffs(0, 60).addBox(-0.6F, -0.8F, -1.1F, 1.2F, 1.8F, 1.1F),
				PartPose.offsetAndRotation(0F, -2.97F, -2.8F, 0F, 0F, 0F));
		PartDefinition p_w_nose = p_head.addOrReplaceChild("w_nose", CubeListBuilder.create().texOffs(83, 52).addBox(-0.9F, -1F, -4F, 1.8F, 1.8F, 4F).texOffs(123, 60).addBox(-0.5F, 0.7F, -4F, 1F, 1.8F, 1F).texOffs(9, 65).addBox(-1.2F, -0.4F, -2.5F, 0.7F, 0.7F, 0.7F),
				PartPose.offsetAndRotation(0F, -3.102F, -2.8F, 0.3F, 0F, 0F));
		PartDefinition p_w_hair = p_head.addOrReplaceChild("w_hair", CubeListBuilder.create().texOffs(19, 0).addBox(-3.3F, -5.6F, 2.5F, 6.6F, 12.6F, 1.2F).texOffs(50, 16).addBox(-4F, -4.6F, -2F, 1F, 10.6F, 2F).texOffs(9, 30).addBox(-4F, -4.6F, 0.6F, 1F, 8.6F, 2F).texOffs(57, 16).addBox(3F, -4.6F, -2F, 1F, 10.6F, 2F).texOffs(16, 30).addBox(3F, -4.6F, 0.6F, 1F, 8.6F, 2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w_hat = p_head.addOrReplaceChild("w_hat", CubeListBuilder.create().texOffs(38, 0).addBox(-6F, -0.8F, -6F, 12F, 0.8F, 12F).texOffs(28, 30).addBox(-3F, -4F, -3F, 6F, 3.2F, 6F).texOffs(13, 42).addBox(-3.15F, -2F, -3.15F, 6.3F, 1F, 6.3F).texOffs(23, 52).addBox(-2F, -7F, -2F, 4F, 3F, 4F),
				PartPose.offsetAndRotation(0F, -5.8F, 0F, -0.1F, 0F, 0F));
		PartDefinition p_hat_tip = p_w_hat.addOrReplaceChild("hat_tip", CubeListBuilder.create().texOffs(107, 52).addBox(-1F, -3F, -1F, 2F, 3F, 2F),
				PartPose.offsetAndRotation(0F, -7F, 0F, -0.5F, 0F, 0.2F));
		PartDefinition p_hat_tip2 = p_hat_tip.addOrReplaceChild("hat_tip2", CubeListBuilder.create().texOffs(23, 60).addBox(-0.5F, -3F, -0.5F, 1F, 3F, 1F),
				PartPose.offsetAndRotation(0F, -3F, 0F, -0.9F, 0F, 0F));
		PartDefinition p_g_kerchief = p_head.addOrReplaceChild("g_kerchief", CubeListBuilder.create().texOffs(77, 42).addBox(-3F, -7.4F, -2.8F, 6F, 1F, 5.6F, new CubeDeformation(0.3F)).texOffs(28, 60).addBox(-3F, -6.6F, -3.25F, 6F, 1.1F, 1F, new CubeDeformation(0.1F)).texOffs(64, 16).addBox(-3.9F, -6.6F, -2.8F, 1F, 6F, 5.6F).texOffs(79, 16).addBox(2.9F, -6.6F, -2.8F, 1F, 6F, 5.6F).texOffs(57, 42).addBox(-3F, -6.6F, 2.7F, 6F, 6.2F, 1F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_kerchief_flap = p_g_kerchief.addOrReplaceChild("kerchief_flap", CubeListBuilder.create().texOffs(96, 52).addBox(-2F, -1F, 0F, 4F, 3.4F, 0.6F),
				PartPose.offsetAndRotation(0F, -1.2F, 3.7F, 0.35F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(119, 16).addBox(-0.9F, -1F, -0.9F, 1.8F, 8.2F, 1.8F),
				PartPose.offsetAndRotation(-3.6F, -7F, 0F, -0.582F, 0F, 0.08F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0, 30).addBox(-0.9F, -1F, -0.9F, 1.8F, 8.2F, 1.8F),
				PartPose.offsetAndRotation(3.6F, -7F, 0F, -0.582F, 0F, -0.08F));
		PartDefinition p_g_cane = p_right_arm.addOrReplaceChild("g_cane", CubeListBuilder.create().texOffs(72, 42).addBox(-0.5F, 0F, -0.5F, 1F, 7F, 1F).texOffs(0, 65).addBox(-0.5F, -1F, -0.5F, 3F, 1F, 1F),
				PartPose.offsetAndRotation(0F, 6.2F, -0.5F, -0.138F, 0F, 0F));
		PartDefinition p_w_broom = p_right_arm.addOrReplaceChild("w_broom", CubeListBuilder.create().texOffs(23, 30).addBox(-0.5F, -8F, -0.5F, 1F, 10F, 1F).texOffs(83, 60).addBox(-1F, 1.4F, -1F, 2F, 0.8F, 2F).texOffs(0, 42).addBox(-1.5F, 2F, -1.5F, 3F, 6F, 3F),
				PartPose.offsetAndRotation(0F, 6.2F, -0.5F, -0.288F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}
}
