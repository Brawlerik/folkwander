package net.mcreator.mythologyolenchik.client.model;

import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.ForestGuardian;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * Лісовий страж (геометрію пише blockbench/guardian_gen.py між GEN-маркерами, анімацію — тут).
 * Говорить лише жестами: застерігає піднятою долонею, тупає, відштовхує, киває на дар, вклоняється господареві,
 * схиляється доглянути паросток. Коли довго стоїть, руки-гілки поволі здіймаються в крону — і він схожий на дерево.
 */
public final class GuardianModel extends HierarchicalModel<ForestGuardian> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(ForestContent.id("forest_guardian"), "main");
	private final ModelPart root, hips, trunk, chest, head, brow, beard, crown, crownL, crownR;
	private final ModelPart[] arm = new ModelPart[2], fore = new ModelPart[2], twig = new ModelPart[2], leg = new ModelPart[2], shin = new ModelPart[2];
	private final ModelPart[][] finger = new ModelPart[2][3], toe = new ModelPart[2][3];
	public float eyes;

	public GuardianModel(ModelPart root) {
		this.root = root;
		hips = root.getChild("hips");
		trunk = hips.getChild("trunk");
		chest = trunk.getChild("chest");
		head = chest.getChild("head");
		brow = head.getChild("brow");
		beard = head.getChild("beard");
		crown = head.getChild("crown");
		crownL = crown.getChild("crown_l");
		crownR = crown.getChild("crown_r");
		String[] side = {"l", "r"};
		for (int i = 0; i < 2; i++) {
			String n = side[i];
			arm[i] = chest.getChild("arm_" + n);
			twig[i] = arm[i].getChild("twig_" + n);
			fore[i] = arm[i].getChild("forearm_" + n);
			for (int k = 0; k < 3; k++)
				finger[i][k] = fore[i].getChild("finger_" + n + (k + 1));
			leg[i] = root.getChild("leg_" + n);
			shin[i] = leg[i].getChild("shin_" + n);
			toe[i][0] = shin[i].getChild("toe_" + n + "f");
			toe[i][1] = shin[i].getChild("toe_" + n + "o");
			toe[i][2] = shin[i].getChild("toe_" + n + "b");
		}
	}

	// GEN-BEGIN (ent_gen.py)
	public static LayerDefinition layer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_hips = p_root.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-5, -3, -4, 10, 5, 8), PartPose.offsetAndRotation(0, 10, 0, 0, 0, 0));
		PartDefinition p_trunk = p_hips.addOrReplaceChild("trunk", CubeListBuilder.create().texOffs(36, 0).mirror(false).addBox(-5.5F, -20, -4.5F, 11, 20, 9), PartPose.offsetAndRotation(0, -2, 0, 0, 0, 0));
		PartDefinition p_chest = p_trunk.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(76, 0).mirror(false).addBox(-4.5F, -8, -4, 9, 8, 8, new CubeDeformation(0.3F)), PartPose.offsetAndRotation(0, -19, 0, 0.14F, 0, 0));
		PartDefinition p_head = p_chest.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 13).mirror(false).addBox(-4.5F, -9, -4.5F, 9, 9, 8), PartPose.offsetAndRotation(0, -7.5F, -0.5F, -0.1F, 0, 0));
		PartDefinition p_brow = p_head.addOrReplaceChild("brow", CubeListBuilder.create().texOffs(76, 16).mirror(false).addBox(-4.5F, -1, -0.7F, 9, 2, 1), PartPose.offsetAndRotation(0, -7.7F, -4.5F, 0.12F, 0, 0));
		PartDefinition p_nose = p_head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(96, 16).mirror(false).addBox(-1, -1, -1.3F, 2, 3, 1.5F), PartPose.offsetAndRotation(0, -4.2F, -4.6F, -0.15F, 0, 0));
		PartDefinition p_beard = p_head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(110, 0).mirror(false).addBox(-3, 0, -0.5F, 6, 5, 1), PartPose.offsetAndRotation(0, -0.8F, -4.3F, 0.12F, 0, 0));
		PartDefinition p_crown = p_head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(0, 48).mirror(false).addBox(-8, -10, -8, 16, 10, 16), PartPose.offsetAndRotation(0, -8.5F, 2.5F, 0, 0, 0));
		PartDefinition p_crown_l = p_crown.addOrReplaceChild("crown_l", CubeListBuilder.create().texOffs(64, 48).mirror(false).addBox(-5, -7, -5, 10, 7, 10), PartPose.offsetAndRotation(-6.5F, -5, 3, 0.1F, 0, -0.18F));
		PartDefinition p_crown_r = p_crown.addOrReplaceChild("crown_r", CubeListBuilder.create().texOffs(64, 65).mirror(false).addBox(-4, -6, -4, 8, 6, 8), PartPose.offsetAndRotation(6, -7, -2.5F, -0.1F, 0, 0.2F));
		PartDefinition p_bough = p_head.addOrReplaceChild("bough", CubeListBuilder.create().texOffs(110, 29).mirror(false).addBox(-0.75F, -7, -0.75F, 1.5F, 7, 1.5F), PartPose.offsetAndRotation(2.5F, -8, 1, 0.25F, 0, 0.55F));
		PartDefinition p_arm_l = p_chest.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(0, 30).mirror(false).addBox(-1.5F, -1, -1.5F, 3, 13, 3), PartPose.offsetAndRotation(5.6F, -6, 0, 0.05F, 0, -0.3F));
		PartDefinition p_twig_l = p_arm_l.addOrReplaceChild("twig_l", CubeListBuilder.create().texOffs(26, 30).mirror(false).addBox(0, -0.5F, -0.5F, 5, 1, 1), PartPose.offsetAndRotation(1.2F, 4, 0, 0, 0, -0.65F));
		PartDefinition p_tuft_l = p_twig_l.addOrReplaceChild("tuft_l", CubeListBuilder.create().texOffs(96, 48).mirror(false).addBox(-2, -2.5F, -2, 4, 4, 4), PartPose.offsetAndRotation(4.6F, 0, 0, 0, 0, 0));
		PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create().texOffs(12, 30).mirror(false).addBox(-1.25F, 0, -1.25F, 2.5F, 11, 2.5F), PartPose.offsetAndRotation(0, 11.5F, 0, -0.35F, 0, 0.05F));
		PartDefinition p_finger_l1 = p_forearm_l.addOrReplaceChild("finger_l1", CubeListBuilder.create().texOffs(22, 30).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(0, 10.5F, -0.6F, -0.5F, 0, 0.25F));
		PartDefinition p_finger_l2 = p_forearm_l.addOrReplaceChild("finger_l2", CubeListBuilder.create().texOffs(22, 30).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(0.5F, 10.5F, 0.4F, 0.15F, 0, 0.55F));
		PartDefinition p_finger_l3 = p_forearm_l.addOrReplaceChild("finger_l3", CubeListBuilder.create().texOffs(22, 30).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(-0.5F, 10.5F, 0.2F, 0.3F, 0, -0.3F));
		PartDefinition p_leg_l = p_root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(38, 29).mirror(false).addBox(-2.25F, -1, -2.25F, 4.5F, 8, 4.5F), PartPose.offsetAndRotation(3, 10, 0.3F, 0, 0, 0));
		PartDefinition p_shin_l = p_leg_l.addOrReplaceChild("shin_l", CubeListBuilder.create().texOffs(56, 29).mirror(false).addBox(-1.75F, 0, -1.75F, 3.5F, 7, 3.5F), PartPose.offsetAndRotation(0, 7, 0, 0, 0, 0));
		PartDefinition p_toe_lf = p_shin_l.addOrReplaceChild("toe_lf", CubeListBuilder.create().texOffs(70, 29).mirror(false).addBox(-1, -1, -5, 2, 2, 5), PartPose.offsetAndRotation(0.2F, 6.2F, -1.2F, -0.28F, 0.15F, 0));
		PartDefinition p_toe_lo = p_shin_l.addOrReplaceChild("toe_lo", CubeListBuilder.create().texOffs(84, 29).mirror(false).addBox(0, -1, -1, 5, 2, 2), PartPose.offsetAndRotation(1.4F, 6.2F, 0, 0, 0, 0.28F));
		PartDefinition p_toe_lb = p_shin_l.addOrReplaceChild("toe_lb", CubeListBuilder.create().texOffs(98, 29).mirror(false).addBox(-1, -1, 0, 2, 2, 4), PartPose.offsetAndRotation(0, 6.2F, 1.3F, 0.3F, -0.2F, 0));
		PartDefinition p_arm_r = p_chest.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(0, 30).mirror(true).addBox(-1.5F, -1, -1.5F, 3, 13, 3), PartPose.offsetAndRotation(-5.6F, -6, 0, 0.05F, 0, 0.3F));
		PartDefinition p_twig_r = p_arm_r.addOrReplaceChild("twig_r", CubeListBuilder.create().texOffs(26, 30).mirror(true).addBox(-5, -0.5F, -0.5F, 5, 1, 1), PartPose.offsetAndRotation(-1.2F, 4, 0, 0, 0, 0.65F));
		PartDefinition p_tuft_r = p_twig_r.addOrReplaceChild("tuft_r", CubeListBuilder.create().texOffs(96, 48).mirror(true).addBox(-2, -2.5F, -2, 4, 4, 4), PartPose.offsetAndRotation(-4.6F, 0, 0, 0, 0, 0));
		PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create().texOffs(12, 30).mirror(true).addBox(-1.25F, 0, -1.25F, 2.5F, 11, 2.5F), PartPose.offsetAndRotation(0, 11.5F, 0, -0.35F, 0, -0.05F));
		PartDefinition p_finger_r1 = p_forearm_r.addOrReplaceChild("finger_r1", CubeListBuilder.create().texOffs(22, 30).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(0, 10.5F, -0.6F, -0.5F, 0, -0.25F));
		PartDefinition p_finger_r2 = p_forearm_r.addOrReplaceChild("finger_r2", CubeListBuilder.create().texOffs(22, 30).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(-0.5F, 10.5F, 0.4F, 0.15F, 0, -0.55F));
		PartDefinition p_finger_r3 = p_forearm_r.addOrReplaceChild("finger_r3", CubeListBuilder.create().texOffs(22, 30).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(0.5F, 10.5F, 0.2F, 0.3F, 0, 0.3F));
		PartDefinition p_leg_r = p_root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(38, 29).mirror(true).addBox(-2.25F, -1, -2.25F, 4.5F, 8, 4.5F), PartPose.offsetAndRotation(-3, 10, 0.3F, 0, 0, 0));
		PartDefinition p_shin_r = p_leg_r.addOrReplaceChild("shin_r", CubeListBuilder.create().texOffs(56, 29).mirror(true).addBox(-1.75F, 0, -1.75F, 3.5F, 7, 3.5F), PartPose.offsetAndRotation(0, 7, 0, 0, 0, 0));
		PartDefinition p_toe_rf = p_shin_r.addOrReplaceChild("toe_rf", CubeListBuilder.create().texOffs(70, 29).mirror(true).addBox(-1, -1, -5, 2, 2, 5), PartPose.offsetAndRotation(-0.2F, 6.2F, -1.2F, -0.28F, -0.15F, 0));
		PartDefinition p_toe_ro = p_shin_r.addOrReplaceChild("toe_ro", CubeListBuilder.create().texOffs(84, 29).mirror(true).addBox(-5, -1, -1, 5, 2, 2), PartPose.offsetAndRotation(-1.4F, 6.2F, 0, 0, 0, -0.28F));
		PartDefinition p_toe_rb = p_shin_r.addOrReplaceChild("toe_rb", CubeListBuilder.create().texOffs(98, 29).mirror(true).addBox(-1, -1, 0, 2, 2, 4), PartPose.offsetAndRotation(0, 6.2F, 1.3F, 0.3F, 0.2F, 0));
		return LayerDefinition.create(mesh, 128, 80);
	}
	// GEN-END

	@Override
	public ModelPart root() {
		return root;
	}

	private static float smooth(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Обвідна жесту: плавно входить, тримає, плавно виходить. */
	private static float env(float p, float in, float out) {
		return smooth(p / in) * (1 - smooth((p - (1 - out)) / out));
	}

	@Override
	public void setupAnim(ForestGuardian g, float walk, float speed, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		float pt = Mth.frac(age);
		float tree = smooth(Mth.lerp(pt, g.treeO, g.tree));
		eyes = Mth.lerp(pt, g.eyesO, g.eyes);
		float live = 1 - tree;
		float id = (g.getId() % 17) * 1.7F;
		// 0 — лівий бік (+x), 1 — правий
		final int L = 0, R = 1;

		// ---------------------------------------------------------------- дихання / вітер у кроні
		float breath = Mth.sin(age * .045F + id);
		float wind = Mth.sin(age * .021F + id) * .6F + Mth.sin(age * .057F + id * 2) * .4F;
		chest.xRot += breath * .02F * live;
		crown.zRot += wind * .035F;
		crown.xRot += Mth.sin(age * .033F + id) * .02F;
		crownL.zRot += wind * .05F;
		crownR.zRot -= wind * .045F;
		for (int i = 0; i < 2; i++) {
			twig[i].zRot += Mth.sin(age * .07F + i * 2 + id) * .08F;
			for (int k = 0; k < 3; k++)
				finger[i][k].xRot += Mth.sin(age * .05F + k + i * 1.3F + id) * .07F * live;
		}

		// ---------------------------------------------------------------- хода: важка, перевальцем
		float amount = Mth.clamp(speed * 2.2F, 0, 1) * live;
		float ph = walk * .42F;
		float s = Mth.sin(ph), c = Mth.cos(ph);
		for (int i = 0; i < 2; i++) {
			float sw = i == 0 ? s : -s;
			float lift = Math.max(0, i == 0 ? c : -c);
			leg[i].xRot += sw * .55F * amount;
			shin[i].xRot += lift * .55F * amount;
			toe[i][0].xRot += -lift * .35F * amount;
			arm[i].xRot += -sw * .38F * amount;
			fore[i].xRot += -(.15F + lift * .2F) * amount;
		}
		root.y += -Math.abs(c) * 1.1F * amount;
		trunk.zRot += s * .07F * amount;
		trunk.yRot += s * .09F * amount;
		chest.xRot += .1F * amount;
		head.zRot += -s * .05F * amount;

		// ---------------------------------------------------------------- голова стежить
		head.yRot += Mth.clamp(yaw, -50, 50) * Mth.DEG_TO_RAD * .6F * live;
		head.xRot += Mth.clamp(pitch, -30, 30) * Mth.DEG_TO_RAD * .5F * live;
		brow.xRot += Mth.sin(age * .03F + id) * .04F * live;
		beard.xRot += Mth.sin(age * .04F + id) * .05F;
		if (g.isAngry()) {
			brow.xRot += .3F;
			chest.xRot += .12F;
		}

		// ---------------------------------------------------------------- жести
		int k = g.gestureKind();
		float p = g.gestureProgress(pt);
		switch (k) {
			case ForestGuardian.WARN -> {
				// права долоня вперед — «стій»; ледь трусить нею, голова схиляється
				float e = env(p, .2F, .25F);
				arm[R].xRot += -1.55F * e;
				arm[R].zRot += -.15F * e;
				fore[R].xRot += -.85F * e;
				fore[R].zRot += Mth.sin(age * .9F) * .06F * e;
				for (int f = 0; f < 3; f++)
					finger[R][f].xRot += -.5F * e;
				head.xRot += .12F * e;
				chest.xRot += -.06F * e;
			}
			case ForestGuardian.STAMP -> {
				// здіймає праву ногу-корч і всією вагою б'є нею в землю
				float up = p < .45F ? smooth(p / .45F) : 1 - smooth((p - .45F) / .1F);
				float after = p < .55F ? 0 : 1 - smooth((p - .55F) / .45F);
				leg[R].xRot += -.95F * up;
				shin[R].xRot += 1.05F * up;
				toe[R][0].xRot += -.4F * up;
				leg[L].xRot += .1F * up;
				for (int i = 0; i < 2; i++)
					arm[i].zRot += (i == L ? -1 : 1) * (.45F * up + .25F * after);
				chest.xRot += -.12F * up + .22F * after;
				head.xRot += .2F * after;
				root.y += 1.4F * after;
			}
			case ForestGuardian.PUSH -> {
				// обома руками перед себе — відштовхує
				float reach = p < .35F ? smooth(p / .35F) : 0;
				float shove = p < .35F ? 0 : env((p - .35F) / .65F, .15F, .6F);
				for (int i = 0; i < 2; i++) {
					arm[i].xRot += -1.1F * reach - 1.6F * shove;
					arm[i].zRot += (i == L ? 1 : -1) * .2F * (reach + shove);
					fore[i].xRot += -.9F * reach - .1F * shove;
				}
				chest.xRot += -.15F * reach + .35F * shove;
				hips.z += -1.5F * shove;
			}
			case ForestGuardian.NOD -> {
				// рука до грудей і двічі кивнути — дар прийнято
				float e = env(p, .2F, .3F);
				arm[L].xRot += -.95F * e;
				arm[L].zRot += .75F * e;
				fore[L].xRot += -.9F * e;
				head.xRot += (.12F + .25F * Math.max(0, Mth.sin(p * Mth.PI * 4))) * e;
				chest.xRot += .1F * e;
			}
			case ForestGuardian.BOW -> {
				float e = env(p, .3F, .3F);
				chest.xRot += .75F * e;
				trunk.xRot += .2F * e;
				head.xRot += .35F * e;
				for (int i = 0; i < 2; i++) {
					arm[i].xRot += -.35F * e;
					arm[i].zRot += (i == L ? 1 : -1) * .15F * e;
				}
				leg[L].xRot += -.15F * e;
				leg[R].xRot += .1F * e;
			}
			case ForestGuardian.TEND -> {
				// схиляється до землі, підгинає коліна й торкається паростка пальцями-сучками
				float e = env(p, .25F, .25F);
				chest.xRot += .85F * e;
				trunk.xRot += .3F * e;
				head.xRot += .3F * e;
				arm[R].xRot += -1.0F * e;
				fore[R].xRot += -.3F * e + Mth.sin(age * .25F) * .08F * e;
				for (int f = 0; f < 3; f++)
					finger[R][f].xRot += Mth.sin(age * .3F + f) * .25F * e;
				arm[L].zRot += -.3F * e;
				for (int i = 0; i < 2; i++) {
					leg[i].xRot += -.55F * e;
					shin[i].xRot += .95F * e;
				}
				root.y += 3.2F * e;
			}
			case ForestGuardian.POINT -> {
				// права рука вбік — «геть звідси»
				float e = env(p, .2F, .25F);
				arm[R].zRot += 1.25F * e;
				arm[R].xRot += -.3F * e;
				fore[R].xRot += -.1F * e;
				head.yRot += -.45F * e;
				chest.yRot += -.15F * e;
			}
			case ForestGuardian.STRIKE -> {
				// навідліг правою: замах за плече і різко вниз-навскіс
				float up = p < .45F ? smooth(p / .45F) : 1 - smooth((p - .45F) / .15F);
				float down = p < .45F ? 0 : smooth((p - .45F) / .12F) * (1 - smooth((p - .7F) / .3F));
				arm[R].xRot += -2.5F * up - .3F * down;
				arm[R].zRot += -.35F * up + .5F * down;
				fore[R].xRot += -.5F * up + .2F * down;
				chest.yRot += .25F * up - .35F * down;
				chest.xRot += -.15F * up + .3F * down;
			}
			case ForestGuardian.SLAM -> {
				float up = p < .4F ? smooth(p / .4F) : 1 - smooth((p - .4F) / .25F);
				float down = p < .4F ? 0 : smooth((p - .4F) / .2F) * (1 - smooth((p - .75F) / .25F));
				for (int i = 0; i < 2; i++) {
					arm[i].xRot += -2.4F * up - .35F * down;
					arm[i].zRot += (i == L ? 1 : -1) * .12F * up;
					fore[i].xRot += -.5F * up + .3F * down;
				}
				chest.xRot += -.25F * up + .45F * down;
				head.xRot += -.2F * up + .2F * down;
				root.y += 1.2F * down;
			}
			case ForestGuardian.SUMMON -> {
				// темний дуб: обидві руки донизу, пальці в землю — кличе коріння
				float e = env(p, .3F, .25F);
				for (int i = 0; i < 2; i++) {
					arm[i].xRot += -.5F * e;
					arm[i].zRot += (i == L ? -1 : 1) * .5F * e;
					fore[i].xRot += -.2F * e;
					for (int f = 0; f < 3; f++)
						finger[i][f].xRot += (.6F + Mth.sin(age * .5F + f) * .2F) * e;
				}
				chest.xRot += .3F * e;
				head.xRot += -.25F * e;
				root.y += 1.5F * e;
			}
			default -> {}
		}

		// ---------------------------------------------------------------- поза дерева (коли довго стоїть)
		if (tree > 0) {
			for (int i = 0; i < 2; i++) {
				float m = i == 0 ? 1 : -1;
				arm[i].xRot = Mth.lerp(tree, arm[i].xRot, -2.9F + Mth.sin(age * .02F + id + i) * .03F);
				arm[i].zRot += -.75F * m * tree;
				fore[i].xRot = Mth.lerp(tree, fore[i].xRot, .5F);
				fore[i].zRot += -.2F * m * tree;
				for (int f = 0; f < 3; f++)
					finger[i][f].zRot += (f - 1) * .35F * m * tree;
				leg[i].xRot = Mth.lerp(tree, leg[i].xRot, 0);
				shin[i].xRot = Mth.lerp(tree, shin[i].xRot, 0);
				leg[i].zRot += .12F * m * tree;
				toe[i][0].xRot += .25F * tree;
				toe[i][1].zRot += .3F * m * tree;
			}
			head.xRot = Mth.lerp(tree, head.xRot, .18F);
			head.yRot = Mth.lerp(tree, head.yRot, 0);
			chest.xRot += -.1F * tree;
			trunk.zRot *= live;
			root.y *= live;
		}
	}
}
