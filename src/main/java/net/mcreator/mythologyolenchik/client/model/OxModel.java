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
import net.minecraft.world.entity.Entity;

import net.mcreator.mythologyolenchik.settlement.CartEntity;
import net.mcreator.mythologyolenchik.settlement.OxEntity;

/**
 * Сірий український віл: важкий перед із загривком і підгруддям, ліроподібні роги, ярмо (видно, коли запряжений).
 * <p>
 * Пози (пастися, пити, загрожувати, чухатися, насторожитись) змішуються плавно з вагами від OxEntity; лягає віл по-справжньому:
 * спершу на передні коліна, потім опускає зад (встає навпаки — спершу зад). Поверх — хода, дихання, жування, хвіст від мух,
 * вуха. Ієрархію частин генерує blockbench/ox_anim_gen.py (секція GEN).
 */
public class OxModel<T extends Entity> extends HierarchicalModel<T> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "ox"), "main");
	private final ModelPart root;
	protected final ModelPart[] p;
	private final float[][] poseRot, posePos;
	/** Наскільки опускається тулуб, коли тварина лягає (довжина ніг). */
	private final float lieDrop;
	private boolean harnessed;

	public OxModel(ModelPart root) {
		this(root, POSE_ROT, POSE_POS, 8.1F);
	}

	/** Для схожої тварини (тур): ті самі назви частин, свої пози й довжина ніг. */
	protected OxModel(ModelPart root, float[][] rot, float[][] pos, float lieDrop) {
		this.root = root;
		this.p = lookup(root);
		this.poseRot = rot;
		this.posePos = pos;
		this.lieDrop = lieDrop;
	}

	public OxModel<T> harnessed(boolean h) {
		harnessed = h;
		return this;
	}

	@Override
	public ModelPart root() {
		return root;
	}

	private static float ss(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	@Override
	public void setupAnim(T e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		float a = Math.min(amount, 1F);
		float pt = age - e.tickCount;
		float sway = Mth.cos(limbSwing * 0.6662F);
		ModelPart torso = p[P_TORSO], neck = p[P_NECK], head = p[P_HEAD], tail = p[P_TAIL], tassel = p[P_TASSEL];
		ModelPart fl = p[P_LEG_FL], fr = p[P_LEG_FR], bl = p[P_LEG_BL], br = p[P_LEG_BR];
		p[P_YOKE].visible = harnessed;
		// дихання й важка хода: бік злегка перекочується, голова кивує в такт
		torso.y += Mth.sin(age * 0.07F) * 0.12F;
		torso.zRot += sway * 0.03F * a;
		head.xRot += Mth.sin(limbSwing * 0.6662F * 2) * 0.05F * a;
		if (harnessed) {
			float balk = e instanceof CartEntity c ? c.oxBalk(pt) : 0;
			// відпочинок біля криниці чи в степу: голова до землі, скубе траву (у ярмі — трохи менше)
			float rest = e instanceof CartEntity c2 ? c2.oxRest(pt) * 0.85F : e instanceof net.mcreator.mythologyolenchik.settlement.FarmTeamEntity f ? f.rest(pt) * 0.8F : 0;
			if (e instanceof net.mcreator.mythologyolenchik.settlement.FarmTeamEntity f2) {
				// плуг важкий: голови нижче, шия вперед, ступають натужно
				float st = f2.strain(pt);
				neck.xRot += 0.22F * st;
				head.xRot += 0.18F * st;
				torso.xRot += 0.04F * st;
			}
			if (rest > 0.001F) {
				apply(GRAZE, rest);
				head.yRot += Mth.sin(age * 0.45F) * 0.035F * rest;
			}
			legs(fl, fr, bl, br, sway * 1.1F * a);
			head.yRot += Mth.sin(age * 0.05F) * 0.08F + Mth.sin(age * 0.55F) * 0.32F * balk;
			head.xRot += 0.15F - 0.25F * balk;
			neck.xRot += 0.05F;
			// впертий віл: упирається передніми ногами
			fl.xRot += -0.35F * balk;
			fr.xRot += -0.35F * balk;
			tail.zRot += Mth.sin(age * 0.09F) * 0.12F + Mth.sin(age * 0.8F) * 0.6F * balk;
			tail.xRot += a * 0.15F;
			tassel.zRot += Mth.sin(age * 0.09F - 0.7F) * 0.1F;
			return;
		}
		if (!(e instanceof OxEntity o)) {
			legs(fl, fr, bl, br, sway * 1.1F * a);
			return;
		}
		// пози зі змішуванням
		float[] w = new float[poseRot.length];
		for (int k = 0; k < w.length; k++) {
			w[k] = o.blend(k, pt);
			if (w[k] <= 0.001F)
				continue;
			float[] r = poseRot[k], q = posePos[k];
			for (int i = 0; i < p.length; i++) {
				p[i].xRot += r[i * 3] * w[k];
				p[i].yRot += r[i * 3 + 1] * w[k];
				p[i].zRot += r[i * 3 + 2] * w[k];
				p[i].x += q[i * 3] * w[k];
				p[i].y += q[i * 3 + 1] * w[k];
				p[i].z += q[i * 3 + 2] * w[k];
			}
		}
		float lie = o.lie(pt);
		float up = 1 - ss(lie * 3);
		legs(fl, fr, bl, br, sway * 1.1F * a * up);
		if (lie > 0.001F) {
			// лягає: передні коліна, потім зад
			float f = ss(lie * 1.6F), b = ss(lie * 1.6F - 0.6F);
			float dropF = (lieDrop + 0.1F) * f, dropB = (lieDrop - 0.1F) * b;
			torso.y += (dropF + dropB) / 2;
			torso.xRot += (float) Math.atan2(dropF - dropB, 15);
			fl.xRot += 1.5F * f;
			fr.xRot += 1.5F * f;
			fl.y += dropF - 1.4F * f;
			fr.y += dropF - 1.4F * f;
			fl.z += 1.5F * f;
			fr.z += 1.5F * f;
			bl.xRot += -1.45F * b;
			br.xRot += -1.45F * b;
			bl.zRot += -0.35F * b;
			br.zRot += 0.35F * b;
			bl.x += 0.6F * b;
			br.x -= 0.6F * b;
			bl.y += dropB - 1.5F * b;
			br.y += dropB - 1.5F * b;
			bl.z -= 1.5F * b;
			br.z -= 1.5F * b;
			// лежить і жує жуйку, голову повертає вбік
			float rest = o.restHead(pt) * ss(lie * 2 - 1);
			neck.yRot += 0.45F * rest;
			neck.xRot += 0.1F * rest;
			head.yRot += 0.35F * rest;
			head.zRot += 0.15F * rest;
		}
		float graze = w[GRAZE] + w[DRINK];
		// жує (і на пасовищі, і лежачи)
		float chew = Math.max(graze, lie * 0.8F);
		head.yRot += Mth.sin(age * 0.45F) * 0.035F * chew;
		head.xRot += Math.abs(Mth.sin(age * 0.45F)) * 0.03F * chew;
		// дивиться, куди хоче, коли не пасеться
		float look = (1 - graze) * (1 - lie);
		neck.yRot += headYaw * Mth.DEG_TO_RAD * 0.35F * look;
		head.yRot += headYaw * Mth.DEG_TO_RAD * 0.45F * look;
		head.xRot += headPitch * Mth.DEG_TO_RAD * 0.4F * look;
		// чухається боком об дерево чи тин
		float rub = w[RUB];
		if (rub > 0.001F) {
			float s = Mth.sin(age * 0.16F);
			torso.x += s * 0.8F * rub;
			torso.zRot += s * 0.05F * rub;
			torso.yRot += Mth.sin(age * 0.08F) * 0.05F * rub;
			head.xRot += -0.15F * rub * (0.5F + 0.5F * Mth.sin(age * 0.16F));
		}
		// погроза: голова вниз, трясе рогами, гребе землю передньою ногою
		float thr = w[THREAT];
		if (thr > 0.001F) {
			head.yRot += Mth.sin(age * 0.33F) * 0.14F * thr;
			float paw = o.pawing(pt);
			float c = Mth.sin(age * 0.5F);
			fr.xRot += (-0.55F + 0.5F * c) * paw * thr;
			fr.y += -1.2F * Math.max(0, -c) * paw * thr;
		}
		// хвіст: ліниво гойдається, а від мух — різко б'є то в один, то в другий бік
		float sw = o.swish(pt);
		tail.zRot += Mth.sin(age * 0.09F) * 0.1F + Mth.sin(age * 0.75F) * 0.65F * sw;
		tail.xRot += a * 0.15F * up + 0.08F * sw;
		tail.yRot += Mth.cos(age * 0.75F) * 0.15F * sw;
		tassel.zRot += Mth.sin(age * 0.09F - 0.7F) * 0.12F + Mth.sin(age * 0.75F - 0.9F) * 0.45F * sw;
		// вуха: стригуть то одне, то друге
		float el = o.ear(0, pt), er = o.ear(1, pt);
		p[P_EAR_L].yRot += -0.55F * el;
		p[P_EAR_L].zRot += -0.3F * el;
		p[P_EAR_R].yRot += 0.55F * er;
		p[P_EAR_R].zRot += 0.3F * er;
		p[P_EAR_L].zRot += 0.18F * graze;
		p[P_EAR_R].zRot -= 0.18F * graze;
		if (o.isBaby()) {
			// теля: голова більша відносно тіла, без рогів
			head.xScale = head.yScale = head.zScale = 1.25F;
			for (int i : new int[] {P_HORN_L, P_HORN_R})
				p[i].visible = false;
		}
	}

	protected void apply(int k, float w) {
		float[] r = poseRot[k], q = posePos[k];
		for (int i = 0; i < p.length; i++) {
			p[i].xRot += r[i * 3] * w;
			p[i].yRot += r[i * 3 + 1] * w;
			p[i].zRot += r[i * 3 + 2] * w;
			p[i].x += q[i * 3] * w;
			p[i].y += q[i * 3 + 1] * w;
			p[i].z += q[i * 3 + 2] * w;
		}
	}

	private static void legs(ModelPart fl, ModelPart fr, ModelPart bl, ModelPart br, float swing) {
		fl.xRot += swing;
		br.xRot += swing;
		fr.xRot -= swing;
		bl.xRot -= swing;
	}

	// GEN-BEGIN (ox_anim_gen.py)
	public static final int GRAZE = 0;
	public static final int DRINK = 1;
	public static final int THREAT = 2;
	public static final int RUB = 3;
	public static final int ALERT = 4;
	public static final int POSES = 5;
	static final int P_TORSO = 0;
	static final int P_NECK = 1;
	static final int P_HEAD = 2;
	static final int P_EAR_R = 3;
	static final int P_EAR_L = 4;
	static final int P_HORN_L = 5;
	static final int P_HORN_MID_L = 6;
	static final int P_HORN_TIP_L = 7;
	static final int P_HORN_R = 8;
	static final int P_HORN_MID_R = 9;
	static final int P_HORN_TIP_R = 10;
	static final int P_TAIL = 11;
	static final int P_TASSEL = 12;
	static final int P_YOKE = 13;
	static final int P_LEG_FL = 14;
	static final int P_LEG_FR = 15;
	static final int P_LEG_BL = 16;
	static final int P_LEG_BR = 17;
	static final float[][] POSE_ROT = {{0.05F, 0, 0, 0.95F, 0, 0, 0.5F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0.08F, 0, 0, 1.05F, 0, 0, 0.6F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.18F, 0, -0.08F, -0.18F, 0, 0.08F, 0, 0, 0, 0, 0, 0}, {0.05F, 0, 0, 0.42F, 0, 0, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.3F, 0, 0, 0, 0, 0, 0.18F, 0, 0, 0.18F, 0, 0}, {0, 0.1F, 0.12F, 0.1F, 0.25F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.12F, 0, 0, 0, 0, 0, -0.12F, 0, 0, 0}, {0, 0, 0, -0.3F, 0, 0, -0.12F, 0, 0, 0, 0.5F, 0.2F, 0, -0.5F, -0.2F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};
	static final float[][] POSE_POS = {{0, 0.5F, 0, 0, 3.2F, -0.5F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0.8F, 0, 0, 3.8F, -0.8F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0.5F, -0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0.9F, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};
	static ModelPart[] lookup(ModelPart root) {
		return new ModelPart[] {
			root.getChild("torso"),
			root.getChild("torso").getChild("neck"),
			root.getChild("torso").getChild("neck").getChild("head"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("ear_r"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("ear_l"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("horn_l"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("horn_l").getChild("horn_mid_l"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("horn_l").getChild("horn_mid_l").getChild("horn_tip_l"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("horn_r"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("horn_r").getChild("horn_mid_r"),
			root.getChild("torso").getChild("neck").getChild("head").getChild("horn_r").getChild("horn_mid_r").getChild("horn_tip_r"),
			root.getChild("torso").getChild("tail"),
			root.getChild("torso").getChild("tail").getChild("tassel"),
			root.getChild("torso").getChild("yoke"),
			root.getChild("leg_fl"),
			root.getChild("leg_fr"),
			root.getChild("leg_bl"),
			root.getChild("leg_br")};
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_torso = p_root.addOrReplaceChild("torso", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-5, -5, -9, 10, 10, 18).texOffs(60, 0).mirror(false).addBox(-4, -8, -9, 8, 3, 6), PartPose.offsetAndRotation(0, 9, 0, 0, 0, 0));
		PartDefinition p_neck = p_torso.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(100, 0).mirror(false).addBox(-3, -4, -5, 6, 8, 4).texOffs(30, 40).mirror(false).addBox(-1, 3, -6, 2, 6, 7), PartPose.offsetAndRotation(0, -2, -8, 0, 0, 0));
		PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 30).mirror(false).addBox(-3.5F, -3, -7, 7, 8, 7).texOffs(30, 30).mirror(false).addBox(-2.5F, 1, -10, 5, 4, 3), PartPose.offsetAndRotation(0, -2, -4, 0.35F, 0, 0));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(50, 30).mirror(false).addBox(-3, -1, -0.5F, 3, 2, 1), PartPose.offsetAndRotation(-3.5F, -1, -3.5F, 0, 0, 0));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(50, 30).mirror(true).addBox(0, -1, -0.5F, 3, 2, 1), PartPose.offsetAndRotation(3.5F, -1, -3.5F, 0, 0, 0));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(60, 12).mirror(false).addBox(0, -1, -1, 4, 2, 2), PartPose.offsetAndRotation(3.5F, -2.5F, -4, 0, 0, 0));
		PartDefinition p_horn_mid_l = p_horn_l.addOrReplaceChild("horn_mid_l", CubeListBuilder.create().texOffs(74, 12).mirror(false).addBox(-1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(3.2F, 0, 0, -0.25F, 0, 0.45F));
		PartDefinition p_horn_tip_l = p_horn_mid_l.addOrReplaceChild("horn_tip_l", CubeListBuilder.create().texOffs(84, 12).mirror(false).addBox(-1, -3, -1, 2, 3, 2), PartPose.offsetAndRotation(0, -4.6F, 0, -0.2F, 0, -0.9F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(60, 12).mirror(true).addBox(-4, -1, -1, 4, 2, 2), PartPose.offsetAndRotation(-3.5F, -2.5F, -4, 0, 0, 0));
		PartDefinition p_horn_mid_r = p_horn_r.addOrReplaceChild("horn_mid_r", CubeListBuilder.create().texOffs(74, 12).mirror(false).addBox(-1, -5, -1, 2, 5, 2), PartPose.offsetAndRotation(-3.2F, 0, 0, -0.25F, 0, -0.45F));
		PartDefinition p_horn_tip_r = p_horn_mid_r.addOrReplaceChild("horn_tip_r", CubeListBuilder.create().texOffs(84, 12).mirror(false).addBox(-1, -3, -1, 2, 3, 2), PartPose.offsetAndRotation(0, -4.6F, 0, -0.2F, 0, 0.9F));
		PartDefinition p_tail = p_torso.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(82, 30).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 9, 1), PartPose.offsetAndRotation(0, -4, 9, 0.12F, 0, 0));
		PartDefinition p_tassel = p_tail.addOrReplaceChild("tassel", CubeListBuilder.create().texOffs(88, 30).mirror(false).addBox(-1, 0, -1, 2, 3, 2), PartPose.offsetAndRotation(0, 8, 0, 0, 0, 0));
		PartDefinition p_yoke = p_torso.addOrReplaceChild("yoke", CubeListBuilder.create().texOffs(0, 48).mirror(false).addBox(-9, -1, -1, 18, 2, 2).texOffs(100, 14).mirror(false).addBox(-4.5F, 0, -0.5F, 1, 7, 1).texOffs(100, 14).mirror(false).addBox(3.5F, 0, -0.5F, 1, 7, 1).texOffs(110, 14).mirror(false).addBox(-1.5F, -3, -1.5F, 3, 2, 3), PartPose.offsetAndRotation(0, -7, -10.5F, 0, 0, 0));
		PartDefinition p_leg_fl = p_root.addOrReplaceChild("leg_fl", CubeListBuilder.create().texOffs(64, 30).mirror(false).addBox(-2, 0, -2, 4, 10, 4), PartPose.offsetAndRotation(3, 14, -6, 0, 0, 0));
		PartDefinition p_leg_fr = p_root.addOrReplaceChild("leg_fr", CubeListBuilder.create().texOffs(64, 30).mirror(true).addBox(-2, 0, -2, 4, 10, 4), PartPose.offsetAndRotation(-3, 14, -6, 0, 0, 0));
		PartDefinition p_leg_bl = p_root.addOrReplaceChild("leg_bl", CubeListBuilder.create().texOffs(64, 30).mirror(false).addBox(-2, 0, -2, 4, 10, 4), PartPose.offsetAndRotation(3, 14, 7, 0, 0, 0));
		PartDefinition p_leg_br = p_root.addOrReplaceChild("leg_br", CubeListBuilder.create().texOffs(64, 30).mirror(true).addBox(-2, 0, -2, 4, 10, 4), PartPose.offsetAndRotation(-3, 14, 7, 0, 0, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}
	// GEN-END
}
