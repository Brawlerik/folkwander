package net.mcreator.mythologyolenchik.client.model;

import com.mojang.blaze3d.vertex.PoseStack;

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

import net.mcreator.mythologyolenchik.home.MouseEntity;

/**
 * Польова миша (геометрія, текстура 2× і пози — blockbench/mouse_gen.py): округле тільце з ширшим задом, гостра мордочка
 * з рожевим носиком і вусами, великі круглі вуха, передні лапки-«ручки», задні лапи з довгими ступнями, хвіст із трьох ланок.
 * Пози (стовпчиком, вмивається, їсть, нюхає, завмерла, пірнає в нору) змішуються вагами, що плавно наростають на клієнті;
 * зверху — процедурні рухи: дрібочучий біг стрибками, хвіст хвилею, ворушіння носика й вусів, посмикування вух, дихання.
 */
public class MouseModel extends HierarchicalModel<MouseEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mouse"), "main");
	private static final int BODY = 0, HEAD = 1, SNOUT = 2, WHISK_L = 3, WHISK_R = 4, EAR_L = 5, EAR_R = 6, ARM_L = 7, ARM_R = 8, TAIL1 = 9, TAIL2 = 10, TAIL3 = 11,
			LEG_L = 12, LEG_R = 13;
	private final ModelPart root;
	private final ModelPart[] p;

	public MouseModel(ModelPart root) {
		this.root = root;
		this.p = lookup(root);
		if (p.length != PART_NAMES.length || !"leg_r".equals(PART_NAMES[LEG_R]))
			throw new IllegalStateException("MouseModel: частини не збігаються з mouse_gen.py");
	}

	@Override
	public ModelPart root() {
		return root;
	}

	@Override
	public void setupAnim(MouseEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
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
		float rear = e.blend(REAR, pt), groom = e.blend(GROOM, pt), eat = e.blend(EAT, pt), sniff = e.blend(SNIFF, pt), freeze = e.blend(FREEZE, pt),
				dive = e.blend(DIVE, pt);
		float sit = Math.min(1, rear + groom + eat);
		float calm = (1 - freeze) * (1 - dive);
		int id = e.getId();

		// біг: миша дрібочить — задні лапи разом штовхають, передні перебирають; тулуб пружинить стрибками
		float a = Math.min(1F, amount * 1.8F) * (1 - sit);
		float ph = limbSwing * 2.2F;
		float push = Mth.sin(ph);
		p[LEG_L].xRot += push * 1.0F * a;
		p[LEG_R].xRot += Mth.sin(ph + 0.35F) * 1.0F * a;
		p[ARM_L].xRot += Mth.sin(ph + Mth.PI) * 1.1F * a;
		p[ARM_R].xRot += Mth.sin(ph + Mth.PI + 0.35F) * 1.1F * a;
		p[BODY].y -= Math.max(0, push) * 0.55F * a;
		p[BODY].xRot += push * 0.12F * a;
		p[HEAD].xRot -= push * 0.1F * a;

		// дихання (завмерла — ледве-ледве)
		float br = Mth.sin(age * 0.45F + id) * (1 - freeze * 0.85F);
		p[BODY].y += br * 0.06F;

		// голова — куди дивиться (менше, коли вмивається чи їсть)
		float look = (1 - groom) * (1 - eat) * (1 - dive);
		p[HEAD].yRot += headYaw * Mth.DEG_TO_RAD * 0.7F * look;
		p[HEAD].xRot += headPitch * Mth.DEG_TO_RAD * 0.5F * look;

		// носик і вуса ворушаться весь час; нюхає — частіше
		float tw = Mth.sin(age * (1.6F + sniff * 1.4F) + id);
		p[SNOUT].xRot += tw * 0.05F * calm;
		p[WHISK_L].yRot += tw * 0.12F * calm;
		p[WHISK_R].yRot -= tw * 0.12F * calm;
		p[WHISK_L].zRot += Mth.sin(age * 0.9F + id) * 0.08F * calm;
		p[WHISK_R].zRot -= Mth.sin(age * 0.9F + id + 1) * 0.08F * calm;

		// вуха: зрідка посмикуються, кожне саме по собі
		float fl = Mth.sin(age * 0.23F + id * 3), fr = Mth.sin(age * 0.19F + id * 7 + 2);
		p[EAR_L].zRot += (fl > 0.93F ? (fl - 0.93F) * 4F : 0) * calm;
		p[EAR_R].zRot -= (fr > 0.93F ? (fr - 0.93F) * 4F : 0) * calm;

		// хвіст: хвиля від кореня до кінчика (на бігу — швидша й ширша), завмерла — нерухомий
		float tf = 0.18F + a * 0.35F, tsp = 0.22F + a * 0.6F;
		float tc = calm * (1 - sit * 0.5F);
		p[TAIL1].yRot += Mth.sin(age * tsp + id) * tf * tc;
		p[TAIL2].yRot += Mth.sin(age * tsp + id - 0.9F) * tf * 1.2F * tc;
		p[TAIL3].yRot += Mth.sin(age * tsp + id - 1.8F) * tf * 1.5F * tc;
		p[TAIL1].xRot += a * 0.25F;

		// стовпчиком: роззирається то вліво, то вправо, носом угору
		if (rear > 0) {
			float s = Mth.sin(age * 0.11F + id);
			p[HEAD].yRot += (s > 0.3F ? 0.6F : s < -0.3F ? -0.6F : s * 2F) * rear;
			p[HEAD].xRot -= (Mth.sin(age * 0.07F) * 0.5F + 0.5F) * 0.25F * rear;
			p[ARM_L].xRot += Mth.sin(age * 0.5F) * 0.05F * rear;
			p[ARM_R].xRot += Mth.sin(age * 0.5F + 0.4F) * 0.05F * rear;
		}
		// вмивається: лапки труть мордочку згори вниз, по черзі; голова хилиться в такт
		if (groom > 0) {
			float g = Mth.sin(age * 0.85F);
			p[ARM_L].xRot += g * 0.35F * groom;
			p[ARM_R].xRot -= g * 0.35F * groom;
			p[ARM_L].zRot += Mth.cos(age * 0.85F) * 0.15F * groom;
			p[ARM_R].zRot += Mth.cos(age * 0.85F) * 0.15F * groom;
			p[HEAD].xRot += Math.abs(g) * 0.15F * groom;
			p[HEAD].zRot += Mth.sin(age * 0.3F) * 0.25F * groom;
			p[EAR_L].xRot -= Math.max(0, g) * 0.3F * groom;
			p[EAR_R].xRot -= Math.max(0, -g) * 0.3F * groom;
		}
		// їсть: лапки підносять зернятко, мордочка дрібно жує
		if (eat > 0) {
			float c = Mth.sin(age * 2.1F);
			p[SNOUT].xRot += (c * 0.5F + 0.5F) * 0.12F * eat;
			p[HEAD].xRot += c * 0.03F * eat;
			p[ARM_L].xRot += Mth.sin(age * 0.6F) * 0.08F * eat;
			p[ARM_R].xRot += Mth.sin(age * 0.6F) * 0.08F * eat;
			p[HEAD].yRot += Mth.sin(age * 0.13F) * 0.2F * eat;
		}
		// нюхає землю: носом нишпорить уліво-вправо, передні лапки переступають
		if (sniff > 0) {
			p[HEAD].yRot += Mth.sin(age * 0.27F + id) * 0.4F * sniff;
			p[HEAD].xRot += Mth.sin(age * 0.6F) * 0.06F * sniff;
			p[ARM_L].xRot += Math.max(0, Mth.sin(age * 0.2F)) * 0.3F * sniff;
			p[ARM_R].xRot += Math.max(0, Mth.sin(age * 0.2F + Mth.PI)) * 0.3F * sniff;
		}
		// пірнає: передні лапки гребуть, задні штовхають
		if (dive > 0) {
			p[ARM_L].xRot += Mth.sin(age * 1.6F) * 0.6F * dive;
			p[ARM_R].xRot += Mth.sin(age * 1.6F + Mth.PI) * 0.6F * dive;
			p[LEG_L].xRot += Mth.sin(age * 1.6F + 1) * 0.4F * dive;
			p[LEG_R].xRot += Mth.sin(age * 1.6F + 1 + Mth.PI) * 0.4F * dive;
			p[TAIL2].xRot += Mth.sin(age * 0.8F) * 0.3F * dive;
		}
	}

	/** Переносить систему координат у пащу (для їжі в зубах). */
	public void translateToMouth(PoseStack pose) {
		p[BODY].translateAndRotate(pose);
		p[HEAD].translateAndRotate(pose);
		p[SNOUT].translateAndRotate(pose);
		pose.translate(0, 0.6F / 16F, -1.7F / 16F);
	}

	// GEN-BEGIN (mouse_gen.py)
	public static final int REAR = 0;
	public static final int GROOM = 1;
	public static final int EAT = 2;
	public static final int SNIFF = 3;
	public static final int FREEZE = 4;
	public static final int DIVE = 5;
	public static final int POSES = 6;
	static final String[] PART_NAMES = {"body", "head", "snout", "whisk_l", "whisk_r", "ear_l", "ear_r", "arm_l", "arm_r", "tail1", "tail2", "tail3", "leg_l", "leg_r"};
	/** Різниця кожної пози від спокою: [поза][частина*3 + вісь]. */
	static final float[][] POSE_ROT = {
			{-1.05F, 0, 0, 0.87F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.85F, 0, -0.15F, 0.85F, 0, 0.15F, 1.12F, 0, 0, -0.07F, 0, 0, 0, 0, 0, -0.35F, 0, 0, -0.35F, 0, 0},
			{-0.85F, 0, 0, 0.97F, 0, 0, 0.2F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1.75F, -0.25F, -0.25F, 1.75F, 0.25F, 0.25F, 1.12F, 0, 0, -0.07F, 0, 0, 0, 0, 0, -0.35F, 0, 0, -0.35F, 0, 0},
			{-0.8F, 0, 0, 1.07F, 0, 0, 0.25F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1.45F, -0.2F, -0.1F, 1.45F, 0.2F, 0.1F, 1.12F, 0, 0, -0.07F, 0, 0, 0, 0, 0, -0.35F, 0, 0, -0.35F, 0, 0},
			{0.12F, 0, 0, 0.47F, 0, 0, 0.15F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.12F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0.05F, 0, 0, -0.13F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.4F, -0.25F, -0.2F, -0.4F, 0.25F, 0.2F, -0.5F, 0, 0, -0.5F, 0, 0, -0.08F, 0, 0, -0.14F, 0, 0, -0.2F, 0, 0, 0.25F, 0, 0, 0.25F, 0, 0},
			{0.6F, 0, 0, 0.27F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.45F, -0.15F, -0.25F, -0.45F, 0.15F, 0.25F, -0.9F, 0, 0, -0.9F, 0, 0, 0.82F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};
	static final float[][] POSE_POS = {
			{0, -0.2F, 1.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.2F, 0.3F, 0, 0.2F, 0.3F},
			{0, -0.2F, 1.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.2F, 0.3F, 0, 0.2F, 0.3F},
			{0, -0.2F, 1.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.2F, 0.3F, 0, 0.2F, 0.3F},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0.6F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.3F, 0, 0, 0.3F, 0},
			{0, 0.4F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};

	static ModelPart[] lookup(ModelPart root) {
		return new ModelPart[] {
			root.getChild("body"),
			root.getChild("body").getChild("head"),
			root.getChild("body").getChild("head").getChild("snout"),
			root.getChild("body").getChild("head").getChild("snout").getChild("whisk_l"),
			root.getChild("body").getChild("head").getChild("snout").getChild("whisk_r"),
			root.getChild("body").getChild("head").getChild("ear_l"),
			root.getChild("body").getChild("head").getChild("ear_r"),
			root.getChild("body").getChild("arm_l"),
			root.getChild("body").getChild("arm_r"),
			root.getChild("body").getChild("tail1"),
			root.getChild("body").getChild("tail1").getChild("tail2"),
			root.getChild("body").getChild("tail1").getChild("tail2").getChild("tail3"),
			root.getChild("leg_l"),
			root.getChild("leg_r")};
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-1.75F, -1.75F, -2.75F, 3.5F, 3.5F, 5.5F).texOffs(0, 10).mirror(false).addBox(-2, -1.5F, 0.25F, 4, 3, 2.5F), PartPose.offsetAndRotation(0, 21.6F, 0.3F, 0, 0, 0));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(18, 0).mirror(false).addBox(-1.25F, -1.5F, -2.2F, 2.5F, 2.5F, 2.5F).texOffs(8, 24).mirror(false).addBox(1, -1, -1.95F, 0.5F, 1, 1).texOffs(8, 24).mirror(true).addBox(-1.5F, -1, -1.95F, 0.5F, 1, 1), PartPose.offsetAndRotation(0, -0.5F, -2.6F, 0.08F, 0, 0));
		PartDefinition p_snout = p_head.addOrReplaceChild("snout", CubeListBuilder.create().texOffs(18, 6).mirror(false).addBox(-0.75F, -0.75F, -1.5F, 1.5F, 1.5F, 1.5F).texOffs(25, 6).mirror(false).addBox(-0.5F, -0.5F, -2, 1, 0.5F, 0.5F), PartPose.offsetAndRotation(0, -0.25F, -2, 0.1F, 0, 0));
		PartDefinition p_whisk_l = p_snout.addOrReplaceChild("whisk_l", CubeListBuilder.create().texOffs(20, 10).mirror(false).addBox(0, -0.75F, 0, 3, 1.5F, 0), PartPose.offsetAndRotation(0.7F, 0, -1.1F, 0, -0.45F, 0.12F));
		PartDefinition p_whisk_r = p_snout.addOrReplaceChild("whisk_r", CubeListBuilder.create().texOffs(20, 10).mirror(true).addBox(-3, -0.75F, 0, 3, 1.5F, 0), PartPose.offsetAndRotation(-0.7F, 0, -1.1F, 0, 0.45F, -0.12F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(14, 10).mirror(false).addBox(-0.5F, -1.9F, -0.25F, 2, 2, 0.5F), PartPose.offsetAndRotation(0.85F, -1.3F, -0.6F, -0.15F, -0.35F, 0.35F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(14, 10).mirror(true).addBox(-1.5F, -1.9F, -0.25F, 2, 2, 0.5F), PartPose.offsetAndRotation(-0.85F, -1.3F, -0.6F, -0.15F, 0.35F, -0.35F));
		PartDefinition p_arm_l = p_body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(26, 10).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 2, 1), PartPose.offsetAndRotation(0.95F, 0.4F, -1.9F, 0, 0, 0));
		PartDefinition p_arm_r = p_body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(26, 10).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 2, 1), PartPose.offsetAndRotation(-0.95F, 0.4F, -1.9F, 0, 0, 0));
		PartDefinition p_tail1 = p_body.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(15, 16).mirror(false).addBox(-0.5F, -0.5F, 0, 1, 1, 2.5F, new CubeDeformation(-0.12F)), PartPose.offsetAndRotation(0, 0.7F, 2.7F, -0.42F, 0, 0));
		PartDefinition p_tail2 = p_tail1.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(23, 16).mirror(false).addBox(-0.5F, -0.5F, 0, 1, 1, 2.5F, new CubeDeformation(-0.22F)), PartPose.offsetAndRotation(0, 0, 2.35F, 0.22F, 0, 0));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(0, 21).mirror(false).addBox(-0.25F, -0.25F, 0, 0.5F, 0.5F, 2.5F), PartPose.offsetAndRotation(0, 0, 2.3F, 0.2F, 0, 0));
		PartDefinition p_leg_l = p_root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(0, 16).mirror(false).addBox(-0.75F, -0.5F, -1, 1.5F, 2, 2).texOffs(8, 16).mirror(false).addBox(-0.5F, 1.5F, -1.8F, 1, 0.5F, 2), PartPose.offsetAndRotation(1.35F, 22, 1.7F, 0, 0, 0));
		PartDefinition p_leg_r = p_root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(0, 16).mirror(true).addBox(-0.75F, -0.5F, -1, 1.5F, 2, 2).texOffs(8, 16).mirror(true).addBox(-0.5F, 1.5F, -1.8F, 1, 0.5F, 2), PartPose.offsetAndRotation(-1.35F, 22, 1.7F, 0, 0, 0));
		return LayerDefinition.create(mesh, 32, 32);
	}
	// GEN-END
}
