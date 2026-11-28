package net.mcreator.mythologyolenchik.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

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

import net.mcreator.mythologyolenchik.forest.LisovykEntity;

/**
 * Лісовик і всі, хто має його будову (Господар, старий-мандрівник, селяни, моховик). Пози (визирає, ховається, регоче,
 * «повертайся», показує дорогу, нависає велетнем, сидить, дивиться, замах, простягає дар, звір на чотирьох, біг, уклін,
 * заблукалий, рубає) описано в blockbench/lisovyk_gen.py; їх ваги плавно наростають на клієнті. Зверху — процедурні рухи:
 * хода з колінами й відставанням передпліч, борода й грива, що гойдаються із запізненням, дихання, тремтіння від сміху,
 * помах «іди геть», рубання, біг на чотирьох.
 */
public class LisovykModel extends HierarchicalModel<LisovykEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "lisovyk"), "main");
	private final ModelPart root;
	private final ModelPart[] p;
	/** Барва всього тіла (тінь, примара, лише очі); шар очей малює без неї. */
	private float tr = 1, tg = 1, tb = 1, ta = 1;
	public boolean eyesPass;
	/** -1 — спільна модель (люди, моховик); 0..3 — окрема подоба лісовика з LisovykSpirits (LOOK_OLD..LOOK_MASTER). */
	private final int spirit;
	/** Довгий одяг (Старий, Господар) — крок коротший; ноги Пустуна коротші — зсуви поз менші. */
	private static final float[] STRIDE = {0.55F, 0.8F, 0.85F, 0.5F}, POS_K = {1F, 1F, 1F, 1.12F},
			// сидячи стегна лежать рівно, тож таз опускається на довжину стегна; присідаючи — менше
			SIT_K = {1.15F, 1.15F, 1.15F, 1.35F}, HIDE_K = {0.95F, 0.95F, 0.95F, 1.08F};

	public LisovykModel(ModelPart root) {
		this(root, -1);
	}

	public LisovykModel(ModelPart root, int spirit) {
		this.spirit = spirit;
		this.root = root;
		this.p = lookup(root);
		if (p.length != PART_NAMES.length || !"foot_l".equals(PART_NAMES[P_FOOT_L]))
			throw new IllegalStateException("LisovykModel: частини не збігаються з lisovyk_gen.py");
	}

	@Override
	public ModelPart root() {
		return root;
	}

	public void tint(float r, float g, float b, float a) {
		tr = r;
		tg = g;
		tb = b;
		ta = a;
	}

	@Override
	public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
		if (eyesPass)
			super.renderToBuffer(pose, vc, light, overlay, r, g, b, a);
		else if (ta > 0.003F)
			super.renderToBuffer(pose, vc, light, overlay, r * tr, g * tg, b * tb, a * ta);
	}

	private void add(int i, float x, float y, float z) {
		p[i].xRot += x;
		p[i].yRot += y;
		p[i].zRot += z;
	}

	@Override
	public void setupAnim(LisovykEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		// масштаб resetPose не скидає, а модель спільна для всіх подоб
		for (ModelPart q : p)
			q.xScale = q.yScale = q.zScale = 1;
		float pt = Mth.clamp(age - e.tickCount, 0F, 1F);
		if (e.frozen()) {
			// II.23: завмирає посеред руху — час для нього зупиняється
			age = e.frozenAge();
			amount = 0;
		}
		for (int k = 0; k < POSES; k++) {
			float w = e.blend(k, pt);
			if (w < 0.002F)
				continue;
			float[] r = POSE_ROT[k], q = POSE_POS[k];
			float wq = w * (spirit < 0 ? 1F : k == SIT ? SIT_K[spirit] : k == HIDE ? HIDE_K[spirit] : POS_K[spirit]);
			for (int i = 0; i < p.length; i++) {
				p[i].xRot += r[i * 3] * w;
				p[i].yRot += r[i * 3 + 1] * w;
				p[i].zRot += r[i * 3 + 2] * w;
				p[i].x += q[i * 3] * wq;
				p[i].y += q[i * 3 + 1] * wq;
				p[i].z += q[i * 3 + 2] * wq;
			}
		}
		float peek = e.blend(PEEK, pt), hide = e.blend(HIDE, pt), laugh = e.blend(LAUGH, pt), warn = e.blend(WARN, pt), loom = e.blend(LOOM, pt);
		float sit = e.blend(SIT, pt), stare = e.blend(STARE, pt), beast = e.blend(BEAST, pt), run = e.blend(RUN, pt), bow = e.blend(BOW, pt);
		float lost = e.blend(LOST, pt), chop = e.blend(CHOP, pt), offer = e.blend(OFFER, pt), point = e.blend(POINT, pt), swing = e.blend(SWING, pt);

		// ---------------- хода (на двох): довгий крок, коліно згинається на винесенні ноги, руки відстають
		float a = Math.min(amount, 1F) * (1 - sit) * (1 - hide * 0.7F);
		float biped = a * (1 - beast);
		float ph = limbSwing * (0.62F + run * 0.12F);
		float stride = (0.75F + run * 0.35F) * (spirit >= 0 ? STRIDE[spirit] : 1F);
		walkLeg(P_LEG_R, P_SHIN_R, P_FOOT_R, ph, biped * stride);
		walkLeg(P_LEG_L, P_SHIN_L, P_FOOT_L, ph + Mth.PI, biped * stride);
		float armFree = 1 - Math.max(Math.max(warn, point), Math.max(offer, Math.max(chop, Math.max(laugh, lost))));
		swingArm(P_ARM_R, P_FOREARM_R, ph + Mth.PI, biped * armFree * (0.55F + run * 0.5F));
		swingArm(P_ARM_L, P_FOREARM_L, ph, biped * (1 - Math.max(offer, Math.max(chop, Math.max(laugh, lost)))) * (0.55F + run * 0.5F));
		p[P_HIPS].y -= Math.abs(Mth.cos(ph)) * 0.6F * biped;
		p[P_HIPS].yRot += Mth.cos(ph) * 0.1F * biped;
		p[P_BODY].yRot -= Mth.cos(ph) * 0.16F * biped;
		p[P_BODY].zRot += Mth.cos(ph) * 0.035F * biped;
		p[P_SKIRT].xRot += (Math.abs(Mth.sin(ph)) * 0.18F + run * 0.15F) * biped;

		// ---------------- звір на чотирьох: передні й задні лапи навхрест, спина хвилею
		if (beast > 0) {
			float b = a * beast;
			float gp = limbSwing * 0.9F;
			add(P_ARM_R, Mth.cos(gp) * 0.7F * b, 0, 0);
			add(P_ARM_L, Mth.cos(gp + Mth.PI) * 0.7F * b, 0, 0);
			add(P_LEG_R, Mth.cos(gp + Mth.PI) * 0.6F * b, 0, 0);
			add(P_LEG_L, Mth.cos(gp) * 0.6F * b, 0, 0);
			add(P_BODY, Mth.sin(gp * 2) * 0.06F * b, 0, 0);
			add(P_HEAD, -Mth.sin(gp * 2) * 0.08F * b, 0, 0);
			p[P_HIPS].y -= Math.abs(Mth.sin(gp)) * 0.8F * b;
		}

		// ---------------- дихання, борода й грива (гойдаються за тілом із запізненням)
		float breath = Mth.sin(age * 0.065F);
		add(P_BODY, breath * (0.018F + loom * 0.04F), 0, 0);
		add(P_MANTLE, -breath * 0.02F, 0, 0);
		float lag = Mth.sin(ph - 0.9F) * biped;
		add(P_BEARD, -a * 0.12F - Mth.sin(age * 0.07F) * 0.03F + lag * 0.05F, Mth.sin(age * 0.05F) * 0.03F, Mth.sin(age * 0.045F) * 0.03F);
		add(P_BEARD_TIP, -a * 0.1F - Mth.sin(age * 0.07F - 0.8F) * 0.05F + lag * 0.06F, 0, Mth.sin(age * 0.045F - 0.7F) * 0.05F);
		// говорить із гравцем: борода ходить за щелепою, голова ледь кивує в такт словам
		float mouth = net.mcreator.mythologyolenchik.talk.Talk.mouth(e, pt);
		if (mouth >= 0) {
			add(P_BEARD, -mouth * 0.16F, 0, 0);
			add(P_BEARD_TIP, mouth * 0.06F, 0, 0);
			add(P_HEAD, mouth * 0.04F, 0, 0);
		}
		add(P_MANE, a * 0.25F + run * 0.25F + Mth.sin(age * 0.06F) * 0.035F, 0, Mth.sin(age * 0.04F) * 0.03F);
		add(P_TWIG_L, 0, 0, Mth.sin(age * 0.05F) * 0.03F);
		add(P_TWIG_R, 0, 0, -Mth.sin(age * 0.05F + 1) * 0.03F);

		// ---------------- погляд
		float look = (1 - beast) * (1 - bow) * (1 - laugh * 0.8F) * (1 - lost) * (1 - chop);
		add(P_HEAD, headPitch * Mth.DEG_TO_RAD * 0.75F * look, headYaw * Mth.DEG_TO_RAD * 0.7F * look, 0);
		add(P_BODY, 0, headYaw * Mth.DEG_TO_RAD * 0.2F * look, 0);

		// ---------------- визирає: ледь-ледь висувається й ховається назад
		if (peek > 0) {
			float s = Mth.sin(age * 0.045F + e.getId());
			add(P_BODY, 0, 0, -Math.max(0, s) * 0.12F * peek);
			add(P_HEAD, 0, 0, Math.max(0, s) * 0.1F * peek);
			p[P_HIPS].x += Math.max(0, s) * 0.6F * peek;
		}
		// ховається: дрібно тремтить
		if (hide > 0)
			add(P_HEAD, Mth.sin(age * 0.9F) * 0.02F * hide, Mth.sin(age * 0.3F) * 0.3F * hide, 0);
		// регіт: плечі й голова трясуться, борода підскакує
		if (laugh > 0) {
			float s = Mth.sin(age * 1.7F);
			p[P_BODY].y += s * 0.45F * laugh;
			add(P_HEAD, s * 0.1F * laugh, 0, Mth.sin(age * 0.37F) * 0.08F * laugh);
			add(P_BEARD, -Math.abs(s) * 0.15F * laugh, 0, 0);
			add(P_ARM_R, s * 0.06F * laugh, 0, 0);
			add(P_ARM_L, s * 0.06F * laugh, 0, 0);
		}
		// «повертайся»: рука змахує від себе — іди геть
		if (warn > 0) {
			float s = Mth.sin(age * 0.32F);
			add(P_FOREARM_R, s * 0.35F * warn, 0, 0);
			add(P_HAND_R, s * 0.45F * warn, 0, 0);
			add(P_ARM_R, 0, s * 0.12F * warn, 0);
		}
		// показує дорогу: рука ледь погойдується, наче веде вздовж стежки
		if (point > 0)
			add(P_ARM_R, Mth.sin(age * 0.08F) * 0.05F * point, Mth.sin(age * 0.06F) * 0.12F * point, 0);
		// велетень нависає: важке дихання, пальці ворушаться
		if (loom > 0) {
			add(P_ARM_R, Mth.sin(age * 0.09F) * 0.08F * loom, 0, Mth.sin(age * 0.07F) * 0.06F * loom);
			add(P_ARM_L, Mth.sin(age * 0.09F + 0.5F) * 0.08F * loom, 0, -Mth.sin(age * 0.07F + 0.5F) * 0.06F * loom);
			add(P_HAND_R, Mth.sin(age * 0.5F) * 0.2F * loom, 0, 0);
			add(P_HAND_L, Mth.sin(age * 0.5F + 1) * 0.2F * loom, 0, 0);
		}
		// мовчки дивиться: голова дуже повільно схиляється
		if (stare > 0)
			add(P_HEAD, 0, 0, Mth.sin(age * 0.02F) * 0.08F * stare);
		// заблукалий: роззирається на всі боки
		if (lost > 0)
			add(P_HEAD, Mth.sin(age * 0.07F) * 0.08F * lost, Mth.sin(age * 0.035F) * 0.75F * lost, 0);
		// рубає: обидві руки опускаються разом, тіло нахиляється за ударом
		if (chop > 0) {
			float c = Mth.sin(age * 0.21F);
			float hit = c > 0 ? c * c : 0;
			add(P_ARM_R, hit * 1.9F * chop, 0, 0);
			add(P_ARM_L, hit * 1.9F * chop, 0, 0);
			add(P_BODY, hit * 0.35F * chop, 0, 0);
		}
		// дар у руках: долоні ледь тремтять
		if (offer > 0)
			add(P_HAND_R, Mth.sin(age * 0.6F) * 0.04F * offer, 0, 0);
		// сидить: руки на колінах, голова то нахиляється, то підводиться
		if (sit > 0)
			add(P_HEAD, Mth.sin(age * 0.03F) * 0.12F * sit, Mth.sin(age * 0.02F) * 0.25F * sit, 0);
		// удар: замах ціпком і різке опускання
		float atk = e.getAttackAnim(pt);
		if (atk > 0) {
			float s = Mth.sin(atk * Mth.PI);
			add(P_ARM_R, -s * 1.6F + Mth.sin(Mth.sqrt(atk) * Mth.PI) * -0.6F, 0, 0);
			add(P_BODY, 0, -s * 0.3F, 0);
		}
		if (swing > 0)
			add(P_ARM_R, Mth.sin(age * 0.12F) * 0.08F * swing, 0, 0);

		if (spirit >= 0) {
			spiritAnim(e, limbSwing, amount, age);
			return;
		}
		// ---------------- що видно в кого
		int look2 = e.look();
		boolean spirit = look2 == LOOK_OLD || look2 == LOOK_PRANK || look2 == LOOK_GUARD || look2 == LOOK_MASTER;
		p[P_TWIG_L].visible = p[P_TWIG_R].visible = spirit && look2 != LOOK_MASTER;
		p[P_STAFF].visible = e.hasStaff();
		boolean prank = look2 == LOOK_PRANK, old = look2 == LOOK_OLD, guard = look2 == LOOK_GUARD, master = look2 == LOOK_MASTER, mokh = look2 == LOOK_MOKHOVYK;
		p[P_EAR_L].visible = p[P_EAR_R].visible = prank;
		p[P_HUMP].visible = p[P_COLLAR].visible = p[P_FRINGE].visible = old;
		p[P_PAULDRON_L].visible = p[P_PAULDRON_R].visible = p[P_SNAG].visible = p[P_FUNGUS].visible = guard;
		p[P_ANTLER_L].visible = p[P_ANTLER_R].visible = p[P_WREATH].visible = p[P_CLOAK].visible = master;
		p[P_CAP].visible = mokh;
		float walkA = Math.min(amount, 1F);
		if (old) {
			// сердитий старий: згорблений, голова вперед і вгору, руки звисають нижче
			add(P_BODY, 0.28F, 0, 0);
			add(P_HEAD, -0.22F, 0, 0);
			add(P_ARM_R, 0.12F, 0, 0);
			add(P_ARM_L, 0.12F, 0, 0);
			p[P_FRINGE].xRot += Mth.sin(limbSwing * 0.62F) * 0.12F * walkA;
		} else if (prank) {
			// пустун: тонкий, вертлявий, вуха живуть своїм життям
			for (int i : new int[]{P_ARM_R, P_ARM_L, P_FOREARM_R, P_FOREARM_L, P_LEG_R, P_LEG_L, P_SHIN_R, P_SHIN_L}) {
				p[i].xScale = 0.8F;
				p[i].zScale = 0.8F;
			}
			p[P_BODY].xScale = 0.88F;
			float twitch = Mth.sin(age * 0.9F) * Mth.clamp(Mth.sin(age * 0.07F + e.getId()) * 4 - 3, 0, 1);
			add(P_EAR_L, 0, 0, -0.25F * twitch);
			add(P_EAR_R, 0, 0, 0.25F * Mth.sin(age * 0.9F + 1) * Mth.clamp(Mth.sin(age * 0.05F + e.getId()) * 4 - 3, 0, 1));
			add(P_HEAD, 0, 0, Mth.sin(age * 0.05F) * 0.08F);
		} else if (guard) {
			// охоронець: широкий, кремезний, як старий дуб
			p[P_BODY].xScale = 1.22F;
			p[P_BODY].zScale = 1.15F;
			p[P_HIPS].xScale = 1.15F;
			p[P_ARM_R].x -= 1.1F;
			p[P_ARM_L].x += 1.1F;
			for (int i : new int[]{P_ARM_R, P_ARM_L, P_FOREARM_R, P_FOREARM_L, P_HAND_R, P_HAND_L, P_LEG_R, P_LEG_L, P_SHIN_R, P_SHIN_L}) {
				p[i].xScale = 1.25F;
				p[i].zScale = 1.25F;
			}
			add(P_HEAD, 0.08F, 0, 0);
		} else if (master) {
			// Господар: величний, випростаний, плащ хвилює хода, роги ледь колишуться
			add(P_BODY, -0.1F, 0, 0);
			add(P_HEAD, 0.06F, 0, 0);
			p[P_CLOAK].xRot += walkA * 0.35F + Mth.sin(age * 0.05F) * 0.03F + Math.max(0, -p[P_BODY].xRot) * 0.6F;
			p[P_CLOAK].zRot += Mth.sin(limbSwing * 0.31F) * 0.05F * walkA;
			add(P_ANTLER_L, 0, 0, Mth.sin(age * 0.04F) * 0.015F);
			add(P_ANTLER_R, 0, 0, -Mth.sin(age * 0.04F) * 0.015F);
		} else if (mokh) {
			p[P_HEAD].xScale = p[P_HEAD].yScale = p[P_HEAD].zScale = 1.15F;
			add(P_CAP, Mth.sin(age * 0.06F) * 0.03F, 0, Mth.sin(limbSwing * 0.62F) * 0.06F * walkA);
		}
	}

	/** Окремі подоби: усе своє вже в геометрії, тут лише характер руху. */
	private void spiritAnim(LisovykEntity e, float limbSwing, float amount, float age) {
		float walkA = Math.min(amount, 1F);
		p[P_STAFF].visible = e.hasStaff() || spirit == LOOK_OLD;
		// поли свити тепер сидять на стегнах і гомілках, тож самі лягають на коліна; плащ Господаря, коли той сідає чи
		// присідає, відкидається назад і стелиться за спиною, а не встромляється в землю
		if (spirit == LOOK_MASTER) {
			float pt = Mth.clamp(age - e.tickCount, 0F, 1F);
			p[P_CLOAK].xRot += e.blend(SIT, pt) * 0.55F + e.blend(HIDE, pt) * 0.45F;
		}
		switch (spirit) {
			case LOOK_OLD -> {
				// старий: ледь згорблений, хутряна накидка гойдається за ходою
				add(P_BODY, 0.12F, 0, 0);
				add(P_HEAD, -0.1F, 0, 0);
				p[P_HUMP].xRot += walkA * 0.18F + Mth.sin(limbSwing * 0.62F) * 0.05F * walkA - Math.max(0, p[P_BODY].xRot) * 0.4F;
				p[P_COLLAR].yRot += Mth.sin(limbSwing * 0.31F) * 0.03F * walkA;
			}
			case LOOK_PRANK -> {
				// пустун: вертлявий, голова то туди, то сюди, гілочки-ріжки смикаються
				add(P_HEAD, 0, Mth.sin(age * 0.11F + e.getId()) * 0.12F, Mth.sin(age * 0.05F) * 0.1F);
				float twitch = Mth.sin(age * 0.9F) * Mth.clamp(Mth.sin(age * 0.07F + e.getId()) * 4 - 3, 0, 1);
				add(P_TWIG_L, 0, 0, -0.15F * twitch);
				add(P_TWIG_R, 0, 0, 0.15F * twitch);
				p[P_HIPS].y -= Math.abs(Mth.sin(limbSwing * 0.62F)) * 0.5F * walkA;
				add(P_MANE, walkA * 0.2F, 0, 0);
			}
			case LOOK_GUARD -> {
				// страж: важкий, ступає вперевалку
				add(P_HEAD, 0.06F, 0, 0);
				add(P_BODY, 0, 0, Mth.sin(limbSwing * 0.62F) * 0.06F * walkA);
				add(P_MANTLE, walkA * 0.08F, 0, 0);
			}
			case LOOK_MASTER -> {
				// Господар: величний, плащ хвилює хода, роги ледь колишуться
				add(P_BODY, -0.05F, 0, 0);
				p[P_CLOAK].xRot += walkA * 0.3F + Mth.sin(age * 0.05F) * 0.03F + Math.max(0, -p[P_BODY].xRot) * 0.6F;
				p[P_CLOAK].zRot += Mth.sin(limbSwing * 0.31F) * 0.04F * walkA;
				p[P_FRINGE].xRot += Mth.sin(limbSwing * 0.62F) * 0.06F * walkA;
				add(P_ANTLER_L, 0, 0, Mth.sin(age * 0.04F) * 0.015F);
				add(P_ANTLER_R, 0, 0, -Mth.sin(age * 0.04F) * 0.015F);
			}
			default -> {
			}
		}
	}

	private void walkLeg(int leg, int shin, int foot, float ph, float a) {
		float s = Mth.sin(ph), c = Mth.cos(ph);
		p[leg].xRot += c * 0.85F * a;
		// коліно згинається, поки нога йде вперед у повітрі
		p[shin].xRot += Math.max(0, s) * 1.05F * a;
		p[foot].xRot += -Math.max(0, s) * 0.25F * a + Math.max(0, -c) * 0.12F * a;
	}

	private void swingArm(int arm, int fore, float ph, float a) {
		p[arm].xRot += Mth.cos(ph) * 0.7F * a;
		// передпліччя запізнюється й ледь зігнуте
		p[fore].xRot -= (0.18F + Math.max(0, Mth.cos(ph - 0.7F)) * 0.4F) * a;
	}

	// GEN-BEGIN (lisovyk_gen.py)
	public static final int PEEK = 0;
	public static final int HIDE = 1;
	public static final int LAUGH = 2;
	public static final int WARN = 3;
	public static final int POINT = 4;
	public static final int LOOM = 5;
	public static final int SIT = 6;
	public static final int STARE = 7;
	public static final int SWING = 8;
	public static final int OFFER = 9;
	public static final int BEAST = 10;
	public static final int RUN = 11;
	public static final int BOW = 12;
	public static final int LOST = 13;
	public static final int CHOP = 14;
	public static final int POSES = 15;
	static final int P_HIPS = 0;
	static final int P_BODY = 1;
	static final int P_MANTLE = 2;
	static final int P_SKIRT = 3;
	static final int P_HEAD = 4;
	static final int P_NOSE = 5;
	static final int P_BROW = 6;
	static final int P_HAIR = 7;
	static final int P_MANE = 8;
	static final int P_BEARD = 9;
	static final int P_BEARD_TIP = 10;
	static final int P_TWIG_L = 11;
	static final int P_TWIG_L2 = 12;
	static final int P_TWIG_R = 13;
	static final int P_TWIG_R2 = 14;
	static final int P_ARM_R = 15;
	static final int P_FOREARM_R = 16;
	static final int P_HAND_R = 17;
	static final int P_STAFF = 18;
	static final int P_ARM_L = 19;
	static final int P_FOREARM_L = 20;
	static final int P_HAND_L = 21;
	static final int P_LEG_R = 22;
	static final int P_SHIN_R = 23;
	static final int P_FOOT_R = 24;
	static final int P_LEG_L = 25;
	static final int P_SHIN_L = 26;
	static final int P_FOOT_L = 27;
	static final int P_EAR_L = 28;
	static final int P_EAR_R = 29;
	static final int P_HUMP = 30;
	static final int P_COLLAR = 31;
	static final int P_FRINGE = 32;
	static final int P_PAULDRON_L = 33;
	static final int P_PAULDRON_R = 34;
	static final int P_SNAG = 35;
	static final int P_FUNGUS = 36;
	static final int P_ANTLER_L = 37;
	static final int P_ANTLER_L2 = 38;
	static final int P_TINE_L1 = 39;
	static final int P_TINE_L2 = 40;
	static final int P_TINE_L3 = 41;
	static final int P_ANTLER_R = 42;
	static final int P_ANTLER_R2 = 43;
	static final int P_TINE_R1 = 44;
	static final int P_TINE_R2 = 45;
	static final int P_TINE_R3 = 46;
	static final int P_WREATH = 47;
	static final int P_CLOAK = 48;
	static final int P_CAP = 49;
	public static final int LOOK_OLD = 0;
	public static final int LOOK_PRANK = 1;
	public static final int LOOK_GUARD = 2;
	public static final int LOOK_MASTER = 3;
	public static final int LOOK_OLDMAN = 4;
	public static final int LOOK_PEASANT = 5;
	public static final int LOOK_HUNTER = 6;
	public static final int LOOK_POACHER = 7;
	public static final int LOOK_MOKHOVYK = 8;
	public static final String[] LOOK_NAMES = {"old", "prank", "guard", "master", "oldman", "peasant", "hunter", "poacher", "mokhovyk"};
	static final String[] PART_NAMES = {"hips", "body", "mantle", "skirt", "head", "nose", "brow", "hair", "mane", "beard", "beard_tip", "twig_l", "twig_l2", "twig_r", "twig_r2", "arm_r", "forearm_r", "hand_r", "staff", "arm_l", "forearm_l", "hand_l", "leg_r", "shin_r", "foot_r", "leg_l", "shin_l", "foot_l", "ear_l", "ear_r", "hump", "collar", "fringe", "pauldron_l", "pauldron_r", "snag", "fungus", "antler_l", "antler_l2", "tine_l1", "tine_l2", "tine_l3", "antler_r", "antler_r2", "tine_r1", "tine_r2", "tine_r3", "wreath", "cloak", "cap"};
	/** Різниця кожної пози від спокою: [поза][частина*3 + вісь]. */
	static final float[][] POSE_ROT = {
			{0, 0, 0, 0.04F, 0.35F, -0.42F, 0, 0, 0, 0, 0, 0, 0.06F, 0.25F, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.1F, 0, 0.17F, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1.75F, -0.35F, -0.12F, -0.38F, 0, 0, 0, 0, 0, 0.2F, 0, 0.15F, 0, 0, 0, 0, 0, 0, -0.15F, 0, -0.12F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0.39F, 0, 0, 0, 0, 0, 0, 0, 0, 0.26F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.5F, 0, 0.12F, -0.78F, 0, 0, 0, 0, 0, 0, 0, 0, -0.5F, 0, -0.12F, -0.78F, 0, 0, 0, 0, 0, -1.05F, 0.1F, 0, 1.6F, 0, 0, -0.55F, 0, 0, -1.05F, -0.1F, 0, 1.6F, 0, 0, -0.55F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, -0.28F, 0, 0, 0, 0, 0, 0, 0, 0, -0.44F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.45F, 0, 0.04F, -1.13F, -0.7F, 0, 0, 0, 0, 0, 0, 0, -0.45F, 0, -0.04F, -1.13F, 0.7F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, -0.11F, 0, 0, 0, 0, 0, 0, 0, 0, 0.21F, 0, 0, 0, 0, 0, 0.25F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1.75F, 0.15F, -0.03F, -0.23F, 0, 0, -0.6F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, -0.06F, -0.25F, 0, 0, 0, 0, 0, 0, 0, 0.11F, -0.35F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1.45F, 0.55F, -0.08F, 0.02F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0.26F, 0, 0, 0, 0, 0, 0, 0, 0, -0.24F, 0, 0, 0, 0, 0, 0.3F, 0, 0, 0, 0, 0, 0.33F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1, 0, 0.87F, -0.48F, 0, 0, 0, 0, 0, 0, 0, 0, -1, 0, -0.87F, -0.48F, 0, 0, 0, 0, 0, -0.25F, 0, 0.1F, 0, 0, 0, 0, 0, 0, 0.3F, 0, -0.1F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0.14F, 0, 0, 0, 0, 0, 0, 0, 0, 0.06F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.85F, 0, 0.02F, -0.23F, 0, 0, 0, 0, 0, 0, 0, 0, -0.85F, 0, -0.02F, -0.23F, 0, 0, 0, 0, 0, -1.45F, 0.12F, 0, 1.45F, 0, 0, 0, 0, 0, -1.45F, -0.12F, 0, 1.45F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0.08F, 0, 0, 0, 0, 0, 0, 0, 0, 0.21F, 0, 0.22F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.05F, 0, -0.06F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.05F, 0, 0.06F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, -0.16F, 0.45F, 0, 0, 0, 0, 0, 0, 0, 0.06F, -0.35F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -2.75F, 0.2F, 0.12F, -0.28F, 0, 0, 0, 0, 0, 0, 0, 0, -0.4F, 0, -0.22F, 0, 0, 0, 0, 0, 0, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, -0.35F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0.04F, 0, 0, 0, 0, 0, 0, 0, 0, 0.31F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1.05F, -0.25F, -0.08F, -0.33F, 0, 0, -0.4F, 0, 0, 0, 0, 0, -1.05F, 0.25F, 0.08F, -0.33F, 0, 0, -0.4F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0.25F, 0, 0, 1.14F, 0, 0, 0, 0, 0, 0, 0, 0, -1.09F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.72F, 0, 0, -0.4F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1.3F, 0, 0.04F, -0.13F, 0, 0, -0.2F, 0, 0, 0, 0, 0, -1.3F, 0, -0.04F, -0.13F, 0, 0, -0.2F, 0, 0, -0.75F, 0, 0, 1.1F, 0, 0, -0.2F, 0, 0, -0.75F, 0, 0, 1.1F, 0, 0, -0.2F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0.44F, 0, 0, 0, 0, 0, 0, 0, 0, -0.34F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.18F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.2F, 0, 0.17F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0.2F, 0, -0.17F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0.69F, 0, 0, 0, 0, 0, 0, 0, 0, 0.51F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.35F, 0, -0.03F, -0.08F, 0, 0, 0, 0, 0, 0, 0, 0, -0.35F, 0, 0.03F, -0.08F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, -0.04F, 0, 0, 0, 0, 0, 0, 0, 0, 0.01F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -0.8F, -0.3F, -0.03F, -1.18F, -0.9F, 0, 0, 0, 0, 0, 0, 0, -0.8F, 0.3F, 0.03F, -1.18F, 0.9F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, -0.01F, 0.3F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -2.6F, 0.3F, 0.12F, -0.18F, 0, 0, 0, 0, 0, 0, 0, 0, -2.5F, -0.1F, -0.07F, -0.38F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};
	static final float[][] POSE_POS = {
			{1.2F, 0.6F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 4, 0.5F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 5.2F, 1.2F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 5.5F, 2.5F, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
			{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}};

	static ModelPart[] lookup(ModelPart root) {
		return new ModelPart[] {
			root.getChild("hips"),
			root.getChild("hips").getChild("body"),
			root.getChild("hips").getChild("body").getChild("mantle"),
			root.getChild("hips").getChild("skirt"),
			root.getChild("hips").getChild("body").getChild("head"),
			root.getChild("hips").getChild("body").getChild("head").getChild("nose"),
			root.getChild("hips").getChild("body").getChild("head").getChild("brow"),
			root.getChild("hips").getChild("body").getChild("head").getChild("hair"),
			root.getChild("hips").getChild("body").getChild("head").getChild("mane"),
			root.getChild("hips").getChild("body").getChild("head").getChild("beard"),
			root.getChild("hips").getChild("body").getChild("head").getChild("beard").getChild("beard_tip"),
			root.getChild("hips").getChild("body").getChild("head").getChild("twig_l"),
			root.getChild("hips").getChild("body").getChild("head").getChild("twig_l").getChild("twig_l2"),
			root.getChild("hips").getChild("body").getChild("head").getChild("twig_r"),
			root.getChild("hips").getChild("body").getChild("head").getChild("twig_r").getChild("twig_r2"),
			root.getChild("hips").getChild("body").getChild("arm_r"),
			root.getChild("hips").getChild("body").getChild("arm_r").getChild("forearm_r"),
			root.getChild("hips").getChild("body").getChild("arm_r").getChild("forearm_r").getChild("hand_r"),
			root.getChild("hips").getChild("body").getChild("arm_r").getChild("forearm_r").getChild("hand_r").getChild("staff"),
			root.getChild("hips").getChild("body").getChild("arm_l"),
			root.getChild("hips").getChild("body").getChild("arm_l").getChild("forearm_l"),
			root.getChild("hips").getChild("body").getChild("arm_l").getChild("forearm_l").getChild("hand_l"),
			root.getChild("leg_r"),
			root.getChild("leg_r").getChild("shin_r"),
			root.getChild("leg_r").getChild("shin_r").getChild("foot_r"),
			root.getChild("leg_l"),
			root.getChild("leg_l").getChild("shin_l"),
			root.getChild("leg_l").getChild("shin_l").getChild("foot_l"),
			root.getChild("hips").getChild("body").getChild("head").getChild("ear_l"),
			root.getChild("hips").getChild("body").getChild("head").getChild("ear_r"),
			root.getChild("hips").getChild("body").getChild("hump"),
			root.getChild("hips").getChild("body").getChild("collar"),
			root.getChild("hips").getChild("skirt").getChild("fringe"),
			root.getChild("hips").getChild("body").getChild("arm_l").getChild("pauldron_l"),
			root.getChild("hips").getChild("body").getChild("arm_r").getChild("pauldron_r"),
			root.getChild("hips").getChild("body").getChild("head").getChild("snag"),
			root.getChild("hips").getChild("body").getChild("fungus"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_l"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_l").getChild("antler_l2"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_l").getChild("tine_l1"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_l").getChild("antler_l2").getChild("tine_l2"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_l").getChild("antler_l2").getChild("tine_l3"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_r"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_r").getChild("antler_r2"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_r").getChild("tine_r1"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_r").getChild("antler_r2").getChild("tine_r2"),
			root.getChild("hips").getChild("body").getChild("head").getChild("antler_r").getChild("antler_r2").getChild("tine_r3"),
			root.getChild("hips").getChild("body").getChild("head").getChild("wreath"),
			root.getChild("hips").getChild("body").getChild("cloak"),
			root.getChild("hips").getChild("body").getChild("head").getChild("cap")};
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_hips = p_root.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-4.5F, -2, -2.5F, 9, 4, 5), PartPose.offsetAndRotation(0, 11, 0, 0, 0, 0));
		PartDefinition p_body = p_hips.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 9).mirror(false).addBox(-4.5F, -11, -2.5F, 9, 11, 5), PartPose.offsetAndRotation(0, -2, 0, 0.16F, 0, 0));
		PartDefinition p_mantle = p_body.addOrReplaceChild("mantle", CubeListBuilder.create().texOffs(32, 30).mirror(false).addBox(-5, -0.5F, -3, 10, 3, 6), PartPose.offsetAndRotation(0, -11, 0, 0, 0, 0));
		PartDefinition p_skirt = p_hips.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 25).mirror(false).addBox(-5, 0, -3, 10, 6, 6), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(32, 0).mirror(false).addBox(-4, -8, -4, 8, 8, 8), PartPose.offsetAndRotation(0, -11, -0.5F, -0.16F, 0, 0));
		PartDefinition p_nose = p_head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(64, 0).mirror(false).addBox(-1, -1.5F, -1.5F, 2, 3, 1.5F), PartPose.offsetAndRotation(0, -3.5F, -4, 0, 0, 0));
		PartDefinition p_brow = p_head.addOrReplaceChild("brow", CubeListBuilder.create().texOffs(64, 12).mirror(false).addBox(-3.5F, -1, -1, 7, 1.5F, 1), PartPose.offsetAndRotation(0, -5.5F, -4, 0, 0, 0));
		PartDefinition p_hair = p_head.addOrReplaceChild("hair", CubeListBuilder.create().texOffs(32, 16).mirror(false).addBox(-4.5F, -0.5F, -4.5F, 9, 5, 9), PartPose.offsetAndRotation(0, -8, 0, 0, 0, 0));
		PartDefinition p_mane = p_head.addOrReplaceChild("mane", CubeListBuilder.create().texOffs(72, 0).mirror(false).addBox(-4.5F, 0, -1, 9, 10, 2), PartPose.offsetAndRotation(0, -6, 4, 0.12F, 0, 0));
		PartDefinition p_beard = p_head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(94, 0).mirror(false).addBox(-3.5F, 0, -1.6F, 7, 8, 2), PartPose.offsetAndRotation(0, -1.5F, -4, 0, 0, 0));
		PartDefinition p_beard_tip = p_beard.addOrReplaceChild("beard_tip", CubeListBuilder.create().texOffs(112, 0).mirror(false).addBox(-2.5F, 0, -1, 5, 6, 2), PartPose.offsetAndRotation(0, 8, -0.6F, 0, 0, 0));
		PartDefinition p_twig_l = p_head.addOrReplaceChild("twig_l", CubeListBuilder.create().texOffs(64, 6).mirror(false).addBox(-0.5F, -4, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(2.8F, -8, -0.5F, 0, 0, -0.45F));
		PartDefinition p_twig_l2 = p_twig_l.addOrReplaceChild("twig_l2", CubeListBuilder.create().texOffs(68, 6).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0, -3.5F, 0, 0.2F, 0, 0.7F));
		PartDefinition p_twig_r = p_head.addOrReplaceChild("twig_r", CubeListBuilder.create().texOffs(64, 6).mirror(true).addBox(-0.5F, -4, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(-2.8F, -8, -0.5F, 0, 0, 0.45F));
		PartDefinition p_twig_r2 = p_twig_r.addOrReplaceChild("twig_r2", CubeListBuilder.create().texOffs(68, 6).mirror(true).addBox(-0.5F, -3, -0.5F, 1, 3, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0, -3.5F, 0, 0.2F, 0, -0.7F));
		PartDefinition p_arm_r = p_body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(72, 12).mirror(false).addBox(-1.5F, -1, -1.5F, 3, 8, 3), PartPose.offsetAndRotation(-5.5F, -9.5F, 0, 0, 0, 0.08F));
		PartDefinition p_forearm_r = p_arm_r.addOrReplaceChild("forearm_r", CubeListBuilder.create().texOffs(84, 12).mirror(false).addBox(-1.5F, 0, -1.5F, 3, 7, 3, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, 7, 0, -0.12F, 0, 0));
		PartDefinition p_hand_r = p_forearm_r.addOrReplaceChild("hand_r", CubeListBuilder.create().texOffs(96, 12).mirror(false).addBox(-1.5F, 0, -1.5F, 3, 2.5F, 3).texOffs(108, 12).mirror(false).addBox(-1.5F, 2.5F, -1.5F, 3, 2, 3), PartPose.offsetAndRotation(0, 7, 0, 0, 0, 0));
		PartDefinition p_staff = p_hand_r.addOrReplaceChild("staff", CubeListBuilder.create().texOffs(0, 40).mirror(false).addBox(-0.5F, -12, -0.5F, 1, 22, 1), PartPose.offsetAndRotation(0, 1.5F, 0, 0.1F, 0, 0));
		PartDefinition p_arm_l = p_body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(72, 12).mirror(true).addBox(-1.5F, -1, -1.5F, 3, 8, 3), PartPose.offsetAndRotation(5.5F, -9.5F, 0, 0, 0, -0.08F));
		PartDefinition p_forearm_l = p_arm_l.addOrReplaceChild("forearm_l", CubeListBuilder.create().texOffs(84, 12).mirror(true).addBox(-1.5F, 0, -1.5F, 3, 7, 3, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, 7, 0, -0.12F, 0, 0));
		PartDefinition p_hand_l = p_forearm_l.addOrReplaceChild("hand_l", CubeListBuilder.create().texOffs(96, 12).mirror(true).addBox(-1.5F, 0, -1.5F, 3, 2.5F, 3).texOffs(108, 12).mirror(true).addBox(-1.5F, 2.5F, -1.5F, 3, 2, 3), PartPose.offsetAndRotation(0, 7, 0, 0, 0, 0));
		PartDefinition p_leg_r = p_root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(96, 24).mirror(false).addBox(-1.75F, 0, -1.75F, 3.5F, 6, 3.5F), PartPose.offsetAndRotation(-2.2F, 11, 0, 0, 0, 0));
		PartDefinition p_shin_r = p_leg_r.addOrReplaceChild("shin_r", CubeListBuilder.create().texOffs(112, 24).mirror(false).addBox(-1.75F, 0, -1.75F, 3.5F, 5.5F, 3.5F, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_foot_r = p_shin_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(72, 24).mirror(false).addBox(-2, 0, -3, 4, 1.5F, 5), PartPose.offsetAndRotation(0, 5.5F, 0, 0, 0, 0));
		PartDefinition p_leg_l = p_root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(96, 24).mirror(true).addBox(-1.75F, 0, -1.75F, 3.5F, 6, 3.5F), PartPose.offsetAndRotation(2.2F, 11, 0, 0, 0, 0));
		PartDefinition p_shin_l = p_leg_l.addOrReplaceChild("shin_l", CubeListBuilder.create().texOffs(112, 24).mirror(true).addBox(-1.75F, 0, -1.75F, 3.5F, 5.5F, 3.5F, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, 6, 0, 0, 0, 0));
		PartDefinition p_foot_l = p_shin_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(72, 24).mirror(true).addBox(-2, 0, -3, 4, 1.5F, 5), PartPose.offsetAndRotation(0, 5.5F, 0, 0, 0, 0));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(104, 90).mirror(false).addBox(0, -1, -0.5F, 4, 2, 1), PartPose.offsetAndRotation(4, -4.5F, 0.5F, 0, -0.35F, -0.35F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(104, 90).mirror(true).addBox(-4, -1, -0.5F, 4, 2, 1), PartPose.offsetAndRotation(-4, -4.5F, 0.5F, 0, 0.35F, 0.35F));
		PartDefinition p_hump = p_body.addOrReplaceChild("hump", CubeListBuilder.create().texOffs(40, 90).mirror(false).addBox(-4, -1, -1, 8, 7, 3), PartPose.offsetAndRotation(0, -9, 2.2F, 0.15F, 0, 0));
		PartDefinition p_collar = p_body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(64, 90).mirror(false).addBox(-5.5F, -1.5F, -3.5F, 11, 3, 7), PartPose.offsetAndRotation(0, -11, 0, 0, 0, 0));
		PartDefinition p_fringe = p_skirt.addOrReplaceChild("fringe", CubeListBuilder.create().texOffs(0, 100).mirror(false).addBox(-5.5F, 0, -3.5F, 11, 3, 7), PartPose.offsetAndRotation(0, 5, 0, 0, 0, 0));
		PartDefinition p_pauldron_l = p_arm_l.addOrReplaceChild("pauldron_l", CubeListBuilder.create().texOffs(40, 100).mirror(false).addBox(-2, -2, -3, 5, 2.5F, 6), PartPose.offsetAndRotation(0.5F, -1, 0, 0, 0, -0.2F));
		PartDefinition p_pauldron_r = p_arm_r.addOrReplaceChild("pauldron_r", CubeListBuilder.create().texOffs(40, 100).mirror(true).addBox(-3, -2, -3, 5, 2.5F, 6), PartPose.offsetAndRotation(-0.5F, -1, 0, 0, 0, 0.2F));
		PartDefinition p_snag = p_head.addOrReplaceChild("snag", CubeListBuilder.create().texOffs(116, 64).mirror(false).addBox(-0.75F, -5, -0.75F, 1.5F, 5, 1.5F), PartPose.offsetAndRotation(1.5F, -7, -3.2F, -0.5F, 0, 0.3F));
		PartDefinition p_fungus = p_body.addOrReplaceChild("fungus", CubeListBuilder.create().texOffs(64, 100).mirror(false).addBox(0, -1, -1.5F, 4, 1, 3), PartPose.offsetAndRotation(4.4F, -5, 0, 0, 0, 0));
		PartDefinition p_antler_l = p_head.addOrReplaceChild("antler_l", CubeListBuilder.create().texOffs(88, 64).mirror(false).addBox(-0.75F, -7, -0.75F, 1.5F, 7, 1.5F), PartPose.offsetAndRotation(2.5F, -7.5F, -0.5F, -0.15F, 0, 0.6F));
		PartDefinition p_antler_l2 = p_antler_l.addOrReplaceChild("antler_l2", CubeListBuilder.create().texOffs(108, 64).mirror(false).addBox(-0.6F, -6, -0.6F, 1.2F, 6, 1.2F), PartPose.offsetAndRotation(0, -6.5F, 0, 0.1F, 0, -0.45F));
		PartDefinition p_tine_l1 = p_antler_l.addOrReplaceChild("tine_l1", CubeListBuilder.create().texOffs(96, 64).mirror(false).addBox(-0.5F, -4, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(0, -3, 0, -0.9F, 0, -0.35F));
		PartDefinition p_tine_l2 = p_antler_l2.addOrReplaceChild("tine_l2", CubeListBuilder.create().texOffs(102, 64).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, -2.5F, 0, -0.6F, 0, -0.6F));
		PartDefinition p_tine_l3 = p_antler_l2.addOrReplaceChild("tine_l3", CubeListBuilder.create().texOffs(102, 64).mirror(false).addBox(-0.5F, -3, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, -5.5F, 0, 0.5F, 0, 0.5F));
		PartDefinition p_antler_r = p_head.addOrReplaceChild("antler_r", CubeListBuilder.create().texOffs(88, 64).mirror(true).addBox(-0.75F, -7, -0.75F, 1.5F, 7, 1.5F), PartPose.offsetAndRotation(-2.5F, -7.5F, -0.5F, -0.15F, 0, -0.6F));
		PartDefinition p_antler_r2 = p_antler_r.addOrReplaceChild("antler_r2", CubeListBuilder.create().texOffs(108, 64).mirror(true).addBox(-0.6F, -6, -0.6F, 1.2F, 6, 1.2F), PartPose.offsetAndRotation(0, -6.5F, 0, 0.1F, 0, 0.45F));
		PartDefinition p_tine_r1 = p_antler_r.addOrReplaceChild("tine_r1", CubeListBuilder.create().texOffs(96, 64).mirror(true).addBox(-0.5F, -4, -0.5F, 1, 4, 1), PartPose.offsetAndRotation(0, -3, 0, -0.9F, 0, 0.35F));
		PartDefinition p_tine_r2 = p_antler_r2.addOrReplaceChild("tine_r2", CubeListBuilder.create().texOffs(102, 64).mirror(true).addBox(-0.5F, -3, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, -2.5F, 0, -0.6F, 0, 0.6F));
		PartDefinition p_tine_r3 = p_antler_r2.addOrReplaceChild("tine_r3", CubeListBuilder.create().texOffs(102, 64).mirror(true).addBox(-0.5F, -3, -0.5F, 1, 3, 1), PartPose.offsetAndRotation(0, -5.5F, 0, 0.5F, 0, -0.5F));
		PartDefinition p_wreath = p_head.addOrReplaceChild("wreath", CubeListBuilder.create().texOffs(0, 84).mirror(false).addBox(-4.75F, -1, -4.75F, 9.5F, 2, 9.5F), PartPose.offsetAndRotation(0, -6.5F, 0, 0, 0, 0));
		PartDefinition p_cloak = p_body.addOrReplaceChild("cloak", CubeListBuilder.create().texOffs(60, 64).mirror(false).addBox(-5.5F, 0, 0, 11, 22, 1.5F), PartPose.offsetAndRotation(0, -10.5F, 2.6F, 0.12F, 0, 0));
		PartDefinition p_cap = p_head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 64).mirror(false).addBox(-6, -2.5F, -6, 12, 2.5F, 12).texOffs(0, 110).mirror(false).addBox(-4, -4.5F, -4, 8, 2, 8), PartPose.offsetAndRotation(0, -7.5F, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 128, 128);
	}
	// GEN-END
}
