package net.mcreator.mythologyolenchik.client.model;

import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.WhiteDeerEntity;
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
 * Олень лісу (геометрію пише blockbench/deer_gen.py між GEN-маркерами, анімацію — тут).
 * Хода — діагональними парами з колінами, що підгинаються; при втечі — стрибковий галоп. Сам по собі пасеться,
 * між тим насторожено підводить голову, стриже вухами, змахує хвостом. Лісові самиці — без рогів.
 */
public final class WhiteDeerModel extends HierarchicalModel<WhiteDeerEntity> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(ForestContent.id("white_deer"), "main");
	private final ModelPart root, body, neck, head, earL, earR, tail;
	private final ModelPart[] legs, lower, antlers;

	public WhiteDeerModel(ModelPart root) {
		this.root = root;
		body = root.getChild("body");
		neck = body.getChild("neck");
		head = neck.getChild("head");
		earL = head.getChild("ear_l");
		earR = head.getChild("ear_r");
		tail = body.getChild("tail");
		legs = new ModelPart[]{root.getChild("leg_fl"), root.getChild("leg_fr"), root.getChild("leg_bl"), root.getChild("leg_br")};
		lower = new ModelPart[]{legs[0].getChild("shin_fl"), legs[1].getChild("shin_fr"), legs[2].getChild("shin_bl"), legs[3].getChild("shin_br")};
		antlers = new ModelPart[]{head.getChild("antler_l"), head.getChild("antler_r")};
	}

	// GEN-BEGIN (deer_gen.py)
	public static LayerDefinition layer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-3.5F, -4, -8, 7, 8, 16), PartPose.offsetAndRotation(0, 8, 0, -0.04F, 0, 0));
		PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(46, 0).mirror(false).addBox(-3.5F, -3.6F, -2.6F, 7, 8, 3, new CubeDeformation(0.15F)), PartPose.offsetAndRotation(0, 0, -7, 0, 0, 0));
		PartDefinition p_rump = p_body.addOrReplaceChild("rump", CubeListBuilder.create().texOffs(66, 0).mirror(false).addBox(-3.5F, -3.6F, -1, 7, 7, 4, new CubeDeformation(0.2F)), PartPose.offsetAndRotation(0, -1, 6, 0, 0, 0));
		PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(88, 0).mirror(false).addBox(-2, -9, -2.6F, 4, 10, 5), PartPose.offsetAndRotation(0, -1.5F, -8.5F, 0.5F, 0, 0));
		PartDefinition p_ruff = p_neck.addOrReplaceChild("ruff", CubeListBuilder.create().texOffs(102, 15).mirror(false).addBox(-1.5F, -2, -1, 3, 6, 2), PartPose.offsetAndRotation(0, -3, -2.4F, 0, 0, 0));
		PartDefinition p_head = p_neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(106, 0).mirror(false).addBox(-2.5F, -3.2F, -3.2F, 5, 5, 5).texOffs(46, 11).mirror(false).addBox(-1.5F, -1.6F, -7, 3, 3, 4, new CubeDeformation(0.05F)).texOffs(60, 11).mirror(false).addBox(-1, -1.1F, -7.6F, 2, 2, 1), PartPose.offsetAndRotation(0, -8.6F, -0.4F, -0.38F, 0, 0));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(66, 12).mirror(false).addBox(-4, -1, -0.5F, 4, 2, 1), PartPose.offsetAndRotation(-2.1F, -2.6F, -0.4F, 0, 0.25F, 0.55F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(66, 12).mirror(true).addBox(0, -1, -0.5F, 4, 2, 1), PartPose.offsetAndRotation(2.1F, -2.6F, -0.4F, 0, -0.25F, -0.55F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(76, 12).mirror(false).addBox(-1, 0, -0.3F, 2, 3, 1), PartPose.offsetAndRotation(0, -3.4F, 8, 0.55F, 0, 0));
		PartDefinition p_antler_l = p_head.addOrReplaceChild("antler_l", CubeListBuilder.create().texOffs(90, 15).mirror(false).addBox(-0.5F, -7, -0.5F, 1, 7, 1), PartPose.offsetAndRotation(1.3F, -3, -0.6F, -0.28F, 0, 0.42F));
		PartDefinition p_brow_l = p_antler_l.addOrReplaceChild("brow_l", CubeListBuilder.create().texOffs(94, 15).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, -1.5F, 0, -1.25F, 0, -0.1F));
		PartDefinition p_tine_l = p_antler_l.addOrReplaceChild("tine_l", CubeListBuilder.create().texOffs(98, 15).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, -4.2F, 0, -0.9F, 0, -0.25F));
		PartDefinition p_beam_l = p_antler_l.addOrReplaceChild("beam_l", CubeListBuilder.create().texOffs(90, 24).mirror(false).addBox(-0.5F, -5, -0.5F, 1, 5, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, -6.6F, 0, 0.55F, 0, 0.32F));
		PartDefinition p_fork_l = p_beam_l.addOrReplaceChild("fork_l", CubeListBuilder.create().texOffs(94, 24).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0, -3.6F, 0, -0.85F, 0, -0.35F));
		PartDefinition p_crown_l = p_beam_l.addOrReplaceChild("crown_l", CubeListBuilder.create().texOffs(98, 24).mirror(false).addBox(-0.5F, -2.5F, -0.5F, 1, 3, 1, new CubeDeformation(-0.15F)), PartPose.offsetAndRotation(0, -4.6F, 0, 0.2F, 0, 0.5F));
		PartDefinition p_antler_r = p_head.addOrReplaceChild("antler_r", CubeListBuilder.create().texOffs(90, 15).mirror(true).addBox(-0.5F, -7, -0.5F, 1, 7, 1), PartPose.offsetAndRotation(-1.3F, -3, -0.6F, -0.28F, 0, -0.42F));
		PartDefinition p_brow_r = p_antler_r.addOrReplaceChild("brow_r", CubeListBuilder.create().texOffs(94, 15).mirror(true).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, -1.5F, 0, -1.25F, 0, 0.1F));
		PartDefinition p_tine_r = p_antler_r.addOrReplaceChild("tine_r", CubeListBuilder.create().texOffs(98, 15).mirror(true).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, -4.2F, 0, -0.9F, 0, 0.25F));
		PartDefinition p_beam_r = p_antler_r.addOrReplaceChild("beam_r", CubeListBuilder.create().texOffs(90, 24).mirror(true).addBox(-0.5F, -5, -0.5F, 1, 5, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, -6.6F, 0, 0.55F, 0, -0.32F));
		PartDefinition p_fork_r = p_beam_r.addOrReplaceChild("fork_r", CubeListBuilder.create().texOffs(94, 24).mirror(true).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0, -3.6F, 0, -0.85F, 0, 0.35F));
		PartDefinition p_crown_r = p_beam_r.addOrReplaceChild("crown_r", CubeListBuilder.create().texOffs(98, 24).mirror(true).addBox(-0.5F, -2.5F, -0.5F, 1, 3, 1, new CubeDeformation(-0.15F)), PartPose.offsetAndRotation(0, -4.6F, 0, 0.2F, 0, -0.5F));
		PartDefinition p_leg_fl = p_root.addOrReplaceChild("leg_fl", CubeListBuilder.create().texOffs(0, 24).mirror(false).addBox(-1.25F, -1, -1.25F, 2.5F, 7, 2.5F), PartPose.offsetAndRotation(1.9F, 11, -6, 0, 0, 0));
		PartDefinition p_shin_fl = p_leg_fl.addOrReplaceChild("shin_fl", CubeListBuilder.create().texOffs(10, 24).mirror(false).addBox(-0.75F, 0, -0.75F, 1.5F, 6, 1.5F).texOffs(16, 24).mirror(false).addBox(-1, 6, -1.1F, 2, 1, 2), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_leg_fr = p_root.addOrReplaceChild("leg_fr", CubeListBuilder.create().texOffs(0, 24).mirror(true).addBox(-1.25F, -1, -1.25F, 2.5F, 7, 2.5F), PartPose.offsetAndRotation(-1.9F, 11, -6, 0, 0, 0));
		PartDefinition p_shin_fr = p_leg_fr.addOrReplaceChild("shin_fr", CubeListBuilder.create().texOffs(10, 24).mirror(true).addBox(-0.75F, 0, -0.75F, 1.5F, 6, 1.5F).texOffs(16, 24).mirror(true).addBox(-1, 6, -1.1F, 2, 1, 2), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_leg_bl = p_root.addOrReplaceChild("leg_bl", CubeListBuilder.create().texOffs(24, 24).mirror(false).addBox(-1.5F, -1, -2, 3, 7, 4), PartPose.offsetAndRotation(2.1F, 9.5F, 6, 0, 0, 0));
		PartDefinition p_shin_bl = p_leg_bl.addOrReplaceChild("shin_bl", CubeListBuilder.create().texOffs(38, 24).mirror(false).addBox(-0.75F, 0, -0.75F, 1.5F, 4, 1.5F), PartPose.offsetAndRotation(0, 5.6F, 0.8F, 0.32F, 0, 0));
		PartDefinition p_cannon_bl = p_shin_bl.addOrReplaceChild("cannon_bl", CubeListBuilder.create().texOffs(44, 24).mirror(false).addBox(-0.75F, 0, -0.75F, 1.5F, 5.4F, 1.5F).texOffs(16, 24).mirror(false).addBox(-1, 5.2F, -1.1F, 2, 1, 2), PartPose.offsetAndRotation(0, 3.8F, 0, -0.32F, 0, 0));
		PartDefinition p_leg_br = p_root.addOrReplaceChild("leg_br", CubeListBuilder.create().texOffs(24, 24).mirror(true).addBox(-1.5F, -1, -2, 3, 7, 4), PartPose.offsetAndRotation(-2.1F, 9.5F, 6, 0, 0, 0));
		PartDefinition p_shin_br = p_leg_br.addOrReplaceChild("shin_br", CubeListBuilder.create().texOffs(38, 24).mirror(true).addBox(-0.75F, 0, -0.75F, 1.5F, 4, 1.5F), PartPose.offsetAndRotation(0, 5.6F, 0.8F, 0.32F, 0, 0));
		PartDefinition p_cannon_br = p_shin_br.addOrReplaceChild("cannon_br", CubeListBuilder.create().texOffs(44, 24).mirror(true).addBox(-0.75F, 0, -0.75F, 1.5F, 5.4F, 1.5F).texOffs(16, 24).mirror(true).addBox(-1, 5.2F, -1.1F, 2, 1, 2), PartPose.offsetAndRotation(0, 3.8F, 0, -0.32F, 0, 0));
		return LayerDefinition.create(mesh, 128, 64);
	}
	// GEN-END

	@Override public ModelPart root() { return root; }

	private static float smooth(float t) {
		t = Mth.clamp(t, 0, 1);
		return t * t * (3 - 2 * t);
	}

	/** Вікно 0..1 з плавними краями: у циклі довжиною len стан триває on тіків, ramp — тривалість переходу. */
	private static float window(float time, float len, float on, float ramp) {
		float t = time % len;
		return smooth(t / ramp) * smooth((on - t) / ramp);
	}

	@Override
	public void setupAnim(WhiteDeerEntity deer, float walk, float speed, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		int id = deer.getId();
		for (ModelPart a : antlers) a.visible = deer.antlers();
		float pt = age - deer.tickCount;
		boolean wild = deer.wild();

		float amount = Mth.clamp(speed * 1.6F, 0, 1);
		boolean gallop = speed > .62F;
		float phase = walk * (gallop ? .48F : .62F);

		if (gallop) {
			// стрибок: передні разом, задні разом у протифазі, спина вигинається
			float f = Mth.sin(phase), b = Mth.sin(phase + Mth.PI * .85F);
			legs[0].xRot = legs[1].xRot = f * .95F;
			legs[1].xRot += .08F;
			legs[2].xRot = legs[3].xRot = b * .85F;
			legs[3].xRot += .08F;
			lower[0].xRot = lower[1].xRot = Math.max(0, -Mth.cos(phase)) * 1.3F;
			lower[2].xRot = lower[3].xRot = .32F - Math.max(0, Mth.cos(phase + Mth.PI * .85F)) * .9F;
			body.xRot += Mth.sin(phase - .6F) * .12F;
			body.y -= Math.max(0, Mth.sin(phase + .4F)) * 1.6F;
			for (ModelPart l : legs) l.y -= Math.max(0, Mth.sin(phase + .4F)) * 1.6F;
			neck.xRot += -.35F + Mth.sin(phase) * .12F;
			tail.xRot -= .9F;
		} else {
			// хода: діагональні пари, коліно згинається, коли нога йде вперед
			float[] offsets = {0, Mth.PI, Mth.PI, 0};
			for (int i = 0; i < 4; i++) {
				float p = phase + offsets[i] + (i >= 2 ? .5F : 0);
				legs[i].xRot = Mth.sin(p) * .55F * amount;
				float lift = Math.max(0, Mth.cos(p)) * amount;
				if (i < 2) lower[i].xRot = lift * .95F;
				else lower[i].xRot = .32F - lift * .55F;
			}
			body.y += Math.abs(Mth.sin(phase)) * -.45F * amount;
			neck.xRot += Mth.sin(phase * 2) * .05F * amount;
		}

		float still = 1 - amount;
		float graze, alert, drink = 0, lie = 0, scratch = 0, shake = 0, roar = 0, spar = 0, strike = 0, rub = 0, flee = 0;
		if (wild) {
			// лісовий олень: пози йдуть зі стану, який шле сервер, з плавним переходом
			graze = deer.blend(WhiteDeerEntity.GRAZE, pt) * still;
			alert = deer.blend(WhiteDeerEntity.ALERT, pt);
			drink = deer.blend(WhiteDeerEntity.DRINK, pt) * still;
			lie = smooth(deer.blend(WhiteDeerEntity.LIE, pt));
			scratch = deer.blend(WhiteDeerEntity.SCRATCH, pt) * still;
			shake = deer.blend(WhiteDeerEntity.SHAKE, pt);
			roar = deer.blend(WhiteDeerEntity.ROAR, pt) * still;
			spar = deer.blend(WhiteDeerEntity.SPAR, pt);
			strike = deer.blend(WhiteDeerEntity.STRIKE, pt);
			rub = deer.blend(WhiteDeerEntity.RUB, pt) * still;
			flee = deer.blend(WhiteDeerEntity.FLEE, pt);
		} else {
			// білий олень лісовика: давній ритм пасіння й настороги
			graze = window(age + id * 37, 420, 230, 26) * still;
			alert = window(age + id * 37 + 200, 420, 120, 14) * still * (1 - graze);
		}
		// пастися — голова до трави, жує
		neck.xRot += graze * 1.2F - alert * .3F;
		head.xRot += graze * .45F + alert * .1F + graze * Mth.sin(age * .9F) * .05F;
		body.xRot += graze * .06F;
		// водопій — шия до самої води, рівні ковтки
		neck.xRot += drink * 1.5F;
		head.xRot += drink * (.55F + Mth.sin(age * .7F) * .06F);
		body.xRot += drink * .1F;
		legs[0].xRot -= drink * .18F;
		legs[1].xRot -= drink * .18F;
		// відпочинок — лягає: тіло до землі, ноги складені під себе, голова спершу піднята, згодом дрімає на боці
		if (lie > 0) {
			float down = lie * 7.2F;
			body.y += down;
			for (ModelPart l : legs) l.y += down;
			legs[0].xRot = Mth.lerp(lie, legs[0].xRot, -1.45F);
			legs[1].xRot = Mth.lerp(lie, legs[1].xRot, -1.35F);
			lower[0].xRot = Mth.lerp(lie, lower[0].xRot, 2.7F);
			lower[1].xRot = Mth.lerp(lie, lower[1].xRot, 2.6F);
			legs[2].xRot = Mth.lerp(lie, legs[2].xRot, -1.25F);
			legs[3].xRot = Mth.lerp(lie, legs[3].xRot, -1.3F);
			lower[2].xRot = Mth.lerp(lie, lower[2].xRot, 1.9F);
			lower[3].xRot = Mth.lerp(lie, lower[3].xRot, 1.9F);
			legs[2].zRot += lie * .35F;
			legs[3].zRot -= lie * .2F;
			float doze = window(age + id * 13, 600, 300, 40);
			neck.xRot += lie * (-.15F + doze * .9F);
			neck.yRot += lie * doze * .9F;
			head.xRot += lie * doze * .3F;
		}
		// чухається — повертає голову до боку й скубе шерсть
		neck.yRot += scratch * (1.25F + Mth.sin(age * 1.6F) * .12F);
		neck.xRot += scratch * .55F;
		head.xRot += scratch * (.4F + Mth.sin(age * 2.4F) * .15F);
		// струшує головою — від мух
		neck.zRot += shake * Mth.sin(age * 2.3F) * .35F;
		head.yRot += shake * Mth.sin(age * 2.3F + .8F) * .45F;
		// рев у гін — шию витягнуто вперед, морду вгору, боки ходять
		neck.xRot += roar * .75F;
		head.xRot -= roar * (.95F + Mth.sin(age * .5F) * .08F);
		body.y += roar * Mth.sin(age * .8F) * .25F;
		tail.xRot -= roar * .5F;
		// поєдинок — голови низько, роги вперед, ноги впираються, тиснуть і розкачуються
		neck.xRot += spar * 1.05F;
		head.xRot += spar * .7F;
		neck.yRot += spar * Mth.sin(age * .45F) * .2F;
		body.z -= spar * (1 + Mth.sin(age * .45F)) * .6F;
		legs[0].xRot -= spar * .35F;
		legs[1].xRot -= spar * .3F;
		legs[2].xRot += spar * .4F;
		legs[3].xRot += spar * .35F;
		// удар — різкий випад рогами
		float lunge = strike * Mth.sin(Math.min(1, strike) * Mth.PI);
		neck.xRot += strike * .9F;
		head.xRot += strike * .5F;
		body.z -= lunge * 2.5F;
		legs[2].xRot += strike * .5F;
		legs[3].xRot += strike * .5F;
		// треться рогами об дерево — голова ходить боком
		neck.xRot += rub * .55F;
		head.yRot += rub * Mth.sin(age * .55F) * .5F;
		neck.yRot += rub * Mth.sin(age * .55F) * .2F;
		// дивиться на гравця, коли не зайнятий
		float look = 1 - Math.min(1, graze + drink + scratch + shake + spar + strike + rub + roar);
		neck.yRot += yaw * Mth.DEG_TO_RAD * .35F * look;
		head.yRot += yaw * Mth.DEG_TO_RAD * .3F * look;
		head.xRot += pitch * Mth.DEG_TO_RAD * .35F * look;

		// вуха: насторожені — вперед; на втечі — притиснуті назад; інколи стрижуть
		float flickL = window(age + id * 11, 61, 5, 2), flickR = window(age + id * 7 + 23, 73, 5, 2);
		float earsDown = graze + drink;
		earL.yRot += -alert * .7F + flickL * .6F + flee * .6F;
		earL.zRot += alert * .35F + earsDown * .3F + flickL * .25F - flee * .3F + shake * Mth.sin(age * 2.3F) * .4F;
		earR.yRot += alert * .7F - flickR * .6F - flee * .6F;
		earR.zRot += -alert * .35F - earsDown * .3F - flickR * .25F + flee * .3F - shake * Mth.sin(age * 2.3F) * .4F;
		// хвіст: дрібні змахи; на тривогу й утечу — угору (біле «дзеркало», знак гурту)
		tail.xRot += -Math.max(alert, flee) * 1.1F + window(age + id * 5, 47, 8, 3) * Mth.sin(age * 1.7F) * .25F;
		tail.yRot += Mth.sin(age * .21F + id) * .06F;
		// дихання; після втечі важче
		body.y += Mth.sin(age * .1F) * .12F * still;
	}
}
