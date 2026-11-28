package net.mcreator.mythologyolenchik.client.model;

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

import net.mcreator.mythologyolenchik.settlement.TurEntity;

/**
 * Тур: та сама будова частин, що й у вола (пастися, пити, лягати, чухатися, загрожувати — з OxModel), більші роги вперед-угору
 * й своя поза — бодатися: голова до землі, зад упирається, тіло ритмічно напирає вперед. Геометрію генерує blockbench/tur_gen.py.
 */
public class TurModel extends OxModel<TurEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "tur"), "main");

	public TurModel(ModelPart root) {
		super(root, POSE_ROT, POSE_POS, LIE_DROP);
	}

	@Override
	public void setupAnim(TurEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		super.setupAnim(e, limbSwing, amount, age, headYaw, headPitch);
		float pt = age - e.tickCount;
		float c = e.blend(CLASH, pt);
		if (c > 0.001F) {
			// напирають лобами: ривок уперед — відступ, роги тремтять від зусилля
			float push = Mth.sin(age * 0.22F + e.getId());
			ModelPart torso = p[P_TORSO], head = p[P_HEAD];
			torso.z += -1.2F * push * c;
			torso.xRot += 0.04F * push * c;
			head.yRot += Mth.sin(age * 0.9F) * 0.05F * c;
			head.zRot += Mth.sin(age * 0.31F) * 0.12F * c;
			p[P_LEG_BL].xRot += 0.15F * push * c;
			p[P_LEG_BR].xRot += 0.15F * push * c;
		}
		// біг (атака): голова низько, хвіст угору
		float run = e.charging(pt);
		if (run > 0.001F) {
			p[P_NECK].xRot += 0.45F * run;
			p[P_HEAD].xRot += 0.3F * run;
			p[P_TAIL].xRot += -0.8F * run;
		}
	}

	// GEN-BEGIN (tur_gen.py)
	public static final int GRAZE = 0;
	public static final int DRINK = 1;
	public static final int THREAT = 2;
	public static final int RUB = 3;
	public static final int ALERT = 4;
	public static final int CLASH = 5;
	public static final int POSES = 6;
	static final float LIE_DROP = 8.8F;
	static final float[][] POSE_ROT = {{0.05F, 0, 0, 0.95F, 0, 0, 0.45F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0.08F, 0, 0, 1.05F, 0, 0, 0.55F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.18F, 0, -0.08F, -0.18F, 0, 0.08F, 0, 0, 0, 0, 0, 0}, {0.06F, 0, 0, 0.5F, 0, 0, 0.35F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.35F, 0, 0, 0, 0, 0, 0, 0, 0, -0.3F, 0, 0, 0, 0, 0, 0.2F, 0, 0, 0.2F, 0, 0}, {0, 0.1F, 0.12F, 0.1F, 0.25F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.12F, 0, 0, 0, 0, 0, -0.12F, 0, 0, 0}, {0, 0, 0, -0.35F, 0, 0, -0.15F, 0, 0, 0, 0.5F, 0.2F, 0, -0.5F, -0.2F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.2F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0.12F, 0, 0, 0.75F, 0, 0, 0.75F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.5F, 0, 0, 0, 0, 0, 0, 0, 0, -0.45F, 0, -0.1F, -0.45F, 0, 0.1F, 0.45F, 0, 0, 0.45F, 0, 0}};
	static final float[][] POSE_POS = {{0, 0.5F, 0, 0, 3.6F, -0.5F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0.8F, 0, 0, 4.2F, -0.8F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0.6F, -0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0.9F, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 1.2F, -0.6F, 0, 2.2F, -0.8F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_torso = p_root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-5.5F, -5.5F, -10, 11, 11, 20).texOffs(62, 0).mirror(false).addBox(-4.5F, -9.5F, -10, 9, 4, 8), PartPose.offsetAndRotation(0, 8, 0, 0, 0, 0));
		PartDefinition p_neck = p_torso.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(96, 0).mirror(false).addBox(-3.5F, -4.5F, -5, 7, 9, 5), PartPose.offsetAndRotation(0, -2, -9, 0, 0, 0));
		PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 32).mirror(false).addBox(-3.5F, -3, -8, 7, 8, 8).texOffs(30, 32).mirror(false).addBox(-2.5F, 1.5F, -11, 5, 4, 3), PartPose.offsetAndRotation(0, -2, -4.5F, 0.45F, 0, 0));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(46, 32).mirror(false).addBox(-3, -1, -0.5F, 3, 2, 1), PartPose.offsetAndRotation(-3.5F, -1.5F, -3, 0, 0, 0));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(46, 32).mirror(true).addBox(0, -1, -0.5F, 3, 2, 1), PartPose.offsetAndRotation(3.5F, -1.5F, -3, 0, 0, 0));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(54, 32).mirror(false).addBox(0, -1, -1, 5, 2, 2), PartPose.offsetAndRotation(3, -2.4F, -5, 0, 0.2F, -0.45F));
		PartDefinition p_horn_mid_l = p_horn_l.addOrReplaceChild("horn_mid_l", CubeListBuilder.create().texOffs(68, 32).mirror(false).addBox(-1, -1, -6, 2, 2, 6, new CubeDeformation(-0.08F)), PartPose.offsetAndRotation(4.6F, 0, 0, -1, 0.25F, 0));
		PartDefinition p_horn_tip_l = p_horn_mid_l.addOrReplaceChild("horn_tip_l", CubeListBuilder.create().texOffs(84, 32).mirror(false).addBox(-1, -3, -1, 2, 3, 2, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(0, 0, -5.6F, 0.3F, 0, -0.5F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(54, 32).mirror(true).addBox(-5, -1, -1, 5, 2, 2), PartPose.offsetAndRotation(-3, -2.4F, -5, 0, -0.2F, 0.45F));
		PartDefinition p_horn_mid_r = p_horn_r.addOrReplaceChild("horn_mid_r", CubeListBuilder.create().texOffs(68, 32).mirror(true).addBox(-1, -1, -6, 2, 2, 6, new CubeDeformation(-0.08F)), PartPose.offsetAndRotation(-4.6F, 0, 0, -1, -0.25F, 0));
		PartDefinition p_horn_tip_r = p_horn_mid_r.addOrReplaceChild("horn_tip_r", CubeListBuilder.create().texOffs(84, 32).mirror(true).addBox(-1, -3, -1, 2, 3, 2, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(0, 0, -5.6F, 0.3F, 0, 0.5F));
		PartDefinition p_tail = p_torso.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(54, 40).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 10, 1), PartPose.offsetAndRotation(0, -4.5F, 10, 0.15F, 0, 0));
		PartDefinition p_tassel = p_tail.addOrReplaceChild("tassel", CubeListBuilder.create().texOffs(58, 40).mirror(false).addBox(-1, 0, -1, 2, 3, 2), PartPose.offsetAndRotation(0, 9, 0, 0, 0, 0));
		PartDefinition p_yoke = p_torso.addOrReplaceChild("yoke", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_leg_fl = p_root.addOrReplaceChild("leg_fl", CubeListBuilder.create().texOffs(100, 32).mirror(false).addBox(-2, 0, -2, 4, 11, 4), PartPose.offsetAndRotation(3.2F, 13, -7, 0, 0, 0));
		PartDefinition p_leg_fr = p_root.addOrReplaceChild("leg_fr", CubeListBuilder.create().texOffs(100, 32).mirror(true).addBox(-2, 0, -2, 4, 11, 4), PartPose.offsetAndRotation(-3.2F, 13, -7, 0, 0, 0));
		PartDefinition p_leg_bl = p_root.addOrReplaceChild("leg_bl", CubeListBuilder.create().texOffs(100, 32).mirror(false).addBox(-2, 0, -2, 4, 11, 4), PartPose.offsetAndRotation(3.2F, 13, 7.5F, 0, 0, 0));
		PartDefinition p_leg_br = p_root.addOrReplaceChild("leg_br", CubeListBuilder.create().texOffs(100, 32).mirror(true).addBox(-2, 0, -2, 4, 11, 4), PartPose.offsetAndRotation(-3.2F, 13, 7.5F, 0, 0, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}
	// GEN-END
}
