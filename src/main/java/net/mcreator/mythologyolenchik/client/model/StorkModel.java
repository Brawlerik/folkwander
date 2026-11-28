package net.mcreator.mythologyolenchik.client.model;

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

import net.mcreator.mythologyolenchik.settlement.StorkEntity;

/**
 * Білий лелека. Пози (політ, пошук їжі, чищення пір'я, на одній нозі, клекіт, сидіння в гнізді, прохання пташеняти,
 * годування, насторога) описано в blockbench/stork_gen.py і змішуються вагами, які плавно наростають на клієнті —
 * тож переходи між ними без ривків. Зверху — процедурні рухи: хода з кивками шиї, махи крил із запізненням кінчиків,
 * тремтіння дзьоба під час клекоту, клювання.
 */
public class StorkModel extends HierarchicalModel<StorkEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "stork"), "main");
	private static final int BODY = 0, TAIL = 1, NECK1 = 2, NECK2 = 3, HEAD = 4, BEAK_UP = 5, BEAK_LO = 6, TWIG = 7, PREY = 8, WING_L = 9, WING_L2 = 10, WING_R = 11,
			WING_R2 = 12, LEG_L = 13, SHIN_L = 14, FOOT_L = 15, LEG_R = 16, SHIN_R = 17, FOOT_R = 18;
	private final ModelPart root;
	private final ModelPart[] p;

	public StorkModel(ModelPart root) {
		this.root = root;
		this.p = lookup(root);
		if (p.length != PART_NAMES.length || !"foot_r".equals(PART_NAMES[FOOT_R]))
			throw new IllegalStateException("StorkModel: частини не збігаються з stork_gen.py");
	}

	@Override
	public ModelPart root() {
		return root;
	}

	@Override
	public void setupAnim(StorkEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		float pt = Mth.clamp(age - e.tickCount, 0F, 1F);
		for (int k = 0; k < POSES; k++) {
			float w = e.blend(k, pt);
			if (w < 0.002F)
				continue;
			float[] r = POSE_ROT[k], q = POSE_POS[k];
			for (int i = 0; i < p.length; i++) {
				p[i].xRot += r[i * 3] * w;
				p[i].yRot += r[i * 3 + 1] * w;
				p[i].zRot += r[i * 3 + 2] * w;
				p[i].x += q[i * 3] * w;
				p[i].y += q[i * 3 + 1] * w;
				p[i].z += q[i * 3 + 2] * w;
			}
		}
		float air = e.blend(FLY, pt), sit = e.blend(SIT, pt), ground = (1 - air) * (1 - sit);
		float forage = e.blend(FORAGE, pt), clatter = e.blend(CLATTER, pt), preen = e.blend(PREEN, pt), beg = e.blend(BEG, pt), bow = e.blend(BOW, pt);

		// хода: лелека ставить ногу високо, цівка згинається назад, шия киває в такт
		float a = Math.min(amount, 1F) * ground;
		float ph = limbSwing * 0.85F;
		walkLeg(LEG_L, SHIN_L, FOOT_L, ph, a);
		walkLeg(LEG_R, SHIN_R, FOOT_R, ph + Mth.PI, a);
		p[BODY].y -= Math.abs(Mth.sin(ph)) * 0.35F * a;
		p[NECK1].xRot += Mth.sin(ph * 2) * 0.13F * a;
		p[HEAD].xRot -= Mth.sin(ph * 2) * 0.1F * a;

		// дихання й хвіст
		p[BODY].xRot += Mth.sin(age * 0.07F) * 0.015F;
		p[TAIL].xRot += Mth.sin(age * 0.11F) * 0.04F * (1 - air);

		// голова повертається за поглядом (на землі)
		float look = ground * (1 - forage) * (1 - preen) * (1 - bow);
		p[NECK2].yRot += headYaw * Mth.DEG_TO_RAD * 0.45F * look;
		p[HEAD].yRot += headYaw * Mth.DEG_TO_RAD * 0.35F * look;
		p[HEAD].xRot += headPitch * Mth.DEG_TO_RAD * 0.4F * look;

		// пошук їжі: дзьоб нишпорить у траві й час від часу різко б'є вниз
		if (forage > 0) {
			float jab = Mth.sin(age * 0.33F + e.getId());
			jab = jab > 0.86F ? (jab - 0.86F) / 0.14F : 0;
			// дзьоб уже біля трави: нишпорить, ледь піднімаючись, і коротко встромляється в землю
			p[NECK1].xRot += (jab * 0.1F - Math.abs(Mth.sin(age * 0.21F)) * 0.08F) * forage;
			p[HEAD].xRot += jab * 0.12F * forage;
			p[HEAD].yRot += Mth.sin(age * 0.17F) * 0.22F * forage;
			p[NECK2].yRot += Mth.sin(age * 0.17F - 0.6F) * 0.1F * forage;
		}
		// удар дзьобом / годування: короткий кивок
		if (bow > 0) {
			p[NECK1].xRot += Mth.sin(age * 0.9F) * 0.12F * bow;
			p[BEAK_LO].xRot += (Mth.sin(age * 1.4F) * 0.5F + 0.5F) * 0.15F * bow;
		}
		// клекіт: нижня щелепа дрібно-дрібно стукає, голова ледь хитається
		if (clatter > 0) {
			p[BEAK_LO].xRot += (Mth.sin(age * 2.9F) * 0.5F + 0.5F) * 0.42F * clatter;
			p[HEAD].xRot += Mth.sin(age * 0.5F) * 0.08F * clatter;
			p[NECK2].xRot += Mth.sin(age * 0.5F + 1) * 0.06F * clatter;
		}
		// чищення пір'я: дзьоб перебирає пір'я
		if (preen > 0) {
			p[HEAD].yRot += Mth.sin(age * 0.55F) * 0.28F * preen;
			p[HEAD].xRot += Mth.sin(age * 0.8F) * 0.12F * preen;
			p[NECK2].xRot += Mth.sin(age * 0.37F) * 0.08F * preen;
		}
		// пташеня просить: шия тягнеться вгору поштовхами, дзьоб клацає, крильця тріпочуть
		if (beg > 0) {
			float b = Mth.sin(age * 0.7F);
			p[NECK1].xRot -= Math.max(0, b) * 0.2F * beg;
			p[BEAK_LO].xRot += (Mth.sin(age * 1.6F) * 0.5F + 0.5F) * 0.25F * beg;
			p[WING_L].zRot -= (Mth.sin(age * 1.9F) * 0.5F + 0.5F) * 0.3F * beg;
			p[WING_R].zRot += (Mth.sin(age * 1.9F) * 0.5F + 0.5F) * 0.3F * beg;
		}

		// політ: глибокі повільні махи; кінчики крил запізнюються, тулуб ледь ходить угору-вниз; у планеруванні — нерухомо
		if (air > 0) {
			float flap = e.flap(pt) * air;
			float wp = e.flapPhase(pt);
			float s1 = Mth.sin(wp), s2 = Mth.sin(wp - 0.75F);
			p[WING_L].zRot += (s1 * 0.85F + 0.05F) * flap;
			p[WING_R].zRot -= (s1 * 0.85F + 0.05F) * flap;
			p[WING_L2].zRot += s2 * 0.42F * flap;
			p[WING_R2].zRot -= s2 * 0.42F * flap;
			// на підйомі крила злегка складаються назад
			p[WING_L].yRot += Math.max(0, -Mth.cos(wp)) * 0.14F * flap;
			p[WING_R].yRot -= Math.max(0, -Mth.cos(wp)) * 0.14F * flap;
			p[BODY].y += s1 * 0.45F * flap;
			// у планеруванні — ледь помітне погойдування пір'я на кінцях
			float glide = air - flap;
			p[WING_L2].zRot += Mth.sin(age * 0.23F) * 0.04F * glide;
			p[WING_R2].zRot -= Mth.sin(age * 0.23F + 0.4F) * 0.04F * glide;
			p[TAIL].xRot += Mth.sin(age * 0.19F) * 0.06F * glide;
		}

		// що несе в дзьобі
		int carry = e.carry();
		p[TWIG].visible = carry == StorkEntity.CARRY_TWIG;
		p[PREY].visible = carry == StorkEntity.CARRY_PREY;

		// пташеня: більша голова, коротший темний дзьоб
		if (e.isBaby()) {
			float g = e.growth();
			float hs = Mth.lerp(g, 1.45F, 1.05F);
			p[HEAD].xScale = p[HEAD].yScale = p[HEAD].zScale = hs;
			p[BEAK_UP].zScale = p[BEAK_LO].zScale = Mth.lerp(g, 0.45F, 0.85F);
			float ws = Mth.lerp(g, 0.55F, 1F);
			p[WING_L2].xScale = p[WING_R2].xScale = ws;
		}
	}

	private void walkLeg(int leg, int shin, int foot, float ph, float a) {
		float s = Mth.sin(ph), c = Mth.cos(ph);
		p[leg].xRot += -s * 0.42F * a;
		p[shin].xRot += Math.max(0, c) * 0.85F * a;
		p[foot].xRot += Math.max(0, c) * 0.5F * a - Math.max(0, -c) * 0.15F * a;
	}

	// GEN-BEGIN (stork_gen.py)
	public static final int FLY = 0;
	public static final int FORAGE = 1;
	public static final int PREEN = 2;
	public static final int ONELEG = 3;
	public static final int CLATTER = 4;
	public static final int SIT = 5;
	public static final int BEG = 6;
	public static final int BOW = 7;
	public static final int ALERT = 8;
	public static final int POSES = 9;
	static final String[] PART_NAMES = {"body", "tail", "neck1", "neck2", "head", "beak_up", "beak_lo", "twig", "prey", "wing_l", "wing_l2", "wing_r", "wing_r2", "leg_l", "shin_l", "foot_l", "leg_r", "shin_r", "foot_r"};
	/** Різниця кожної пози від спокою: [поза][частина*3 + вісь]. */
	static final float[][] POSE_ROT = {
			{0.1F, 0, 0, -0.17F, 0, 0, 0.9F, 0, 0, 0.54F, 0, 0, -1.58F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1.5708F, 1.5708F, -0.08F, 0, 0.06F, -0.04F, 1.5708F, -1.5708F, 0.08F, 0, -0.06F, 0.04F, 1.35F, 0, 0, 0.15F, 0, 0, 0.9F, 0, 0, 1.35F, 0, 0, 0.15F, 0, 0, 0.9F, 0, 0},
			{0.68F, 0, 0, -0.42F, 0, 0, 0.72F, 0, 0, 0.62F, 0, 0, -0.48F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, -0.27F, 0.9F, 0.25F, 0.97F, 1.05F, 0, 0.67F, 0.4F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.25F, 0.25F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, -0.37F, 0, 0, 0.47F, 0, 0, 0.57F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.06F, 0, 0, 0, 0, 0, 0, -0.9F, 0, 0, 2.35F, 0, 0, -0.5F, 0, 0},
			{0, 0, 0, -0.47F, 0, 0, -0.62F, 0, 0, -0.53F, 0, 0, -1.23F, 0, 0, 0, 0, 0, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0.15F, 0, -0.25F, 0, 0, 0, 0.15F, 0, 0.25F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0.1F, 0, 0, 0, 0, 0, -0.22F, 0, 0, 0.32F, 0, 0, 0.07F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1.45F, 0, 0, 2.9F, 0, 0, 0, 0, 0, -1.45F, 0, 0, 2.9F, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, -0.52F, 0, 0, 0.17F, 0, 0, -1.03F, 0, 0, 0, 0, 0, 0.42F, 0, 0, 0, 0, 0, 0, 0, 0, 0.4F, 0.3F, -0.35F, 0, 0, 0, 0.4F, -0.3F, 0.35F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0.45F, 0, 0, 0, 0, 0, 0.88F, 0, 0, 0.87F, 0, 0, 0.07F, 0, 0, 0, 0, 0, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{-0.1F, 0, 0, 0, 0, 0, -0.32F, 0, 0, 0.32F, 0, 0, -0.16F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};
	static final float[][] POSE_POS = {
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0.35F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1.4F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 7.2F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 7.2F, 0, 0, 0, 0, 0, 0, 0, 0, 7.2F, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};

	static ModelPart[] lookup(ModelPart root) {
		return new ModelPart[] {
			root.getChild("body"),
			root.getChild("body").getChild("tail"),
			root.getChild("body").getChild("neck1"),
			root.getChild("body").getChild("neck1").getChild("neck2"),
			root.getChild("body").getChild("neck1").getChild("neck2").getChild("head"),
			root.getChild("body").getChild("neck1").getChild("neck2").getChild("head").getChild("beak_up"),
			root.getChild("body").getChild("neck1").getChild("neck2").getChild("head").getChild("beak_lo"),
			root.getChild("body").getChild("neck1").getChild("neck2").getChild("head").getChild("beak_up").getChild("twig"),
			root.getChild("body").getChild("neck1").getChild("neck2").getChild("head").getChild("beak_up").getChild("prey"),
			root.getChild("body").getChild("wing_l"),
			root.getChild("body").getChild("wing_l").getChild("wing_l2"),
			root.getChild("body").getChild("wing_r"),
			root.getChild("body").getChild("wing_r").getChild("wing_r2"),
			root.getChild("leg_l"),
			root.getChild("leg_l").getChild("shin_l"),
			root.getChild("leg_l").getChild("shin_l").getChild("foot_l"),
			root.getChild("leg_r"),
			root.getChild("leg_r").getChild("shin_r"),
			root.getChild("leg_r").getChild("shin_r").getChild("foot_r")};
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-2.5F, -2.5F, -4.5F, 5, 5, 9), PartPose.offsetAndRotation(0, 12.5F, 0, -0.1F, 0, 0));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 14).mirror(false).addBox(-2, -0.5F, 0, 4, 1, 3.5F), PartPose.offsetAndRotation(0, -1.2F, 4.3F, 0.22F, 0, 0));
		PartDefinition p_neck1 = p_body.addOrReplaceChild("neck1", CubeListBuilder.create().texOffs(28, 0).mirror(false).addBox(-1, -4.5F, -1, 2, 4.5F, 2), PartPose.offsetAndRotation(0, -1.5F, -3.6F, 0.32F, 0, 0));
		PartDefinition p_neck2 = p_neck1.addOrReplaceChild("neck2", CubeListBuilder.create().texOffs(36, 0).mirror(false).addBox(-1, -4, -1, 2, 4, 2), PartPose.offsetAndRotation(0, -4.2F, 0, -0.42F, 0, 0));
		PartDefinition p_head = p_neck2.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 19).mirror(false).addBox(-1.5F, -2.5F, -2.5F, 3, 2.5F, 3.5F), PartPose.offsetAndRotation(0, -4, -0.2F, 0.28F, 0, 0));
		PartDefinition p_beak_up = p_head.addOrReplaceChild("beak_up", CubeListBuilder.create().texOffs(22, 19).mirror(false).addBox(-0.5F, -0.5F, -6, 1, 1, 6), PartPose.offsetAndRotation(0, -1.25F, -2.5F, 0, 0, 0));
		PartDefinition p_beak_lo = p_head.addOrReplaceChild("beak_lo", CubeListBuilder.create().texOffs(22, 27).mirror(false).addBox(-0.5F, 0, -5.4F, 1, 0.5F, 5.4F), PartPose.offsetAndRotation(0, -0.25F, -2.3F, 0, 0, 0));
		PartDefinition p_twig = p_beak_up.addOrReplaceChild("twig", CubeListBuilder.create().texOffs(40, 14).mirror(false).addBox(-4, -0.5F, -0.5F, 8, 1, 1), PartPose.offsetAndRotation(0, 0.3F, -4.5F, 0, 0.5F, 0));
		PartDefinition p_prey = p_beak_up.addOrReplaceChild("prey", CubeListBuilder.create().texOffs(40, 18).mirror(false).addBox(-1, -0.5F, -1, 2, 1.5F, 2.5F).texOffs(50, 18).mirror(false).addBox(-0.25F, 0, 1.4F, 0.5F, 0.5F, 2.5F), PartPose.offsetAndRotation(0, 0.4F, -5.2F, 0, 0, 0));
		PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(0, 32).mirror(false).addBox(0, -0.5F, 0, 4.5F, 1, 4.5F), PartPose.offsetAndRotation(2.4F, -2.1F, -3.2F, -1.5708F, -1.5708F, 0));
		PartDefinition p_wing_l2 = p_wing_l.addOrReplaceChild("wing_l2", CubeListBuilder.create().texOffs(0, 42).mirror(false).addBox(0, -0.5F, 0, 6.5F, 1, 4.5F), PartPose.offsetAndRotation(4.5F, 0, 0, 0, 0, 0));
		PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(0, 32).mirror(true).addBox(-4.5F, -0.5F, 0, 4.5F, 1, 4.5F), PartPose.offsetAndRotation(-2.4F, -2.1F, -3.2F, -1.5708F, 1.5708F, 0));
		PartDefinition p_wing_r2 = p_wing_r.addOrReplaceChild("wing_r2", CubeListBuilder.create().texOffs(0, 42).mirror(true).addBox(-6.5F, -0.5F, 0, 6.5F, 1, 4.5F), PartPose.offsetAndRotation(-4.5F, 0, 0, 0, 0, 0));
		PartDefinition p_leg_l = p_root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(44, 0).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 4.5F, 1), PartPose.offsetAndRotation(1.2F, 14.5F, 0.6F, 0, 0, 0));
		PartDefinition p_shin_l = p_leg_l.addOrReplaceChild("shin_l", CubeListBuilder.create().texOffs(48, 0).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(0, 4.5F, 0, 0, 0, 0));
		PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(44, 8).mirror(false).addBox(-1, -0.5F, -2, 2, 0.5F, 3), PartPose.offsetAndRotation(0, 5, 0, 0, 0, 0));
		PartDefinition p_leg_r = p_root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(44, 0).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 4.5F, 1), PartPose.offsetAndRotation(-1.2F, 14.5F, 0.6F, 0, 0, 0));
		PartDefinition p_shin_r = p_leg_r.addOrReplaceChild("shin_r", CubeListBuilder.create().texOffs(48, 0).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 5, 1), PartPose.offsetAndRotation(0, 4.5F, 0, 0, 0, 0));
		PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(44, 8).mirror(true).addBox(-1, -0.5F, -2, 2, 0.5F, 3), PartPose.offsetAndRotation(0, 5, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}
	// GEN-END
}
