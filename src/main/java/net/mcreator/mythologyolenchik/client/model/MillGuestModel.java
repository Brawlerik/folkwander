package net.mcreator.mythologyolenchik.client.model;

import java.util.Map;
import java.util.List;
import java.util.WeakHashMap;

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

import net.mcreator.mythologyolenchik.settlement.MillGuestEntity;
import net.mcreator.mythologyolenchik.settlement.Thimbles;

/**
 * Нечисть корчми «Млин». ЗГЕНЕРОВАНО скриптом blockbench/mill_gen.py — правте скрипт.
 * Кожен вид має свій скелет із суглобами; ролі (тіло, щелепа, лікті, коліна, хвіст...) шукаються за шляхом,
 * яких у виду немає — порожні частини. Пози дій плавно перетікають одна в одну (PoseBlend), поверх — неперервне
 * життя: дихання, кліпання, вуха, хвіст хвилею, балачки щелепою.
 */
public class MillGuestModel extends HierarchicalModel<MillGuestEntity> {
	public static final ModelLayerLocation[] LAYERS = {new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_boots"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_scarecrow"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_crow"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_witch"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_broom"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_cyclops"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_piglet"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_pig"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_black"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_shaggy"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_host"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_dulia"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_round"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_shuler"), "main"),
			new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_guest_troll"), "main")};
	/** Наперстки шулера: ковпачок (cup) і кулька (ball) — шар createBodyLayer14, текстура mill_thimble.png. */
	public static final ModelLayerLocation THIMBLE = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "mill_thimble"), "main");
	static final String[] ROLE_NAMES = {"all", "body", "head", "jaw", "right_arm", "right_fore", "left_arm", "left_fore", "right_leg", "right_shin", "left_leg", "left_shin", "tail", "tail2", "tail3", "ear_r", "ear_l", "lid", "mug", "dice", "hat", "extra", "skirt", "w0_root", "w0_head", "w0_rarm", "w0_larm", "w0_hat", "w1_root", "w1_head", "w1_rarm", "w1_larm", "w1_hat", "w2_root", "w2_head", "w2_rarm", "w2_larm", "w2_hat"};
	static final String[][] PATHS = {
		{"all", "all/body", null, null, null, null, null, null, "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", null, null, null, null, null, null, "all/right_leg/mug", "all/right_leg/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", null, "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/body/right_leg", null, "all/body/left_leg", null, null, null, null, "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", null, null, null, null, null, "all/body/head/mug", "all/body/head/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", null, null, null, null, null, "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", "all/body/head/hat", null, "all/body/skirt", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, "all/body/extra", null, "all/body/extra/w0_root", "all/body/extra/w0_root/w0_body/w0_head", "all/body/extra/w0_root/w0_body/w0_rarm", "all/body/extra/w0_root/w0_body/w0_larm", "all/body/extra/w0_root/w0_body/w0_head/w0_hat", "all/body/extra/w1_root", "all/body/extra/w1_root/w1_body/w1_head", "all/body/extra/w1_root/w1_body/w1_rarm", "all/body/extra/w1_root/w1_body/w1_larm", "all/body/extra/w1_root/w1_body/w1_head/w1_hat", "all/body/extra/w2_root", "all/body/extra/w2_root/w2_body/w2_head", "all/body/extra/w2_root/w2_body/w2_rarm", "all/body/extra/w2_root/w2_body/w2_larm", "all/body/extra/w2_root/w2_body/w2_head/w2_hat"},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", null, null, "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", null, null, null, null, null, "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", "all/body/tail", "all/body/tail/tail2", "all/body/tail/tail2/tail3", "all/body/head/ear_r", "all/body/head/ear_l", "all/body/head/lid", "all/body/right_arm/right_fore/mug", "all/body/right_arm/right_fore/dice", "all/body/head/hat", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null},
		{"all", "all/body", "all/body/head", "all/body/head/jaw", "all/body/right_arm", "all/body/right_arm/right_fore", "all/body/left_arm", "all/body/left_arm/left_fore", "all/right_leg", "all/right_leg/right_shin", "all/left_leg", "all/left_leg/left_shin", null, null, null, "all/body/head/ear_r", "all/body/head/ear_l", null, null, null, null, null, "all/body/skirt", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null}
	};
	static final int ALL = 0;
	static final int BODY = 1;
	static final int HEAD = 2;
	static final int JAW = 3;
	static final int RIGHT_ARM = 4;
	static final int RIGHT_FORE = 5;
	static final int LEFT_ARM = 6;
	static final int LEFT_FORE = 7;
	static final int RIGHT_LEG = 8;
	static final int RIGHT_SHIN = 9;
	static final int LEFT_LEG = 10;
	static final int LEFT_SHIN = 11;
	static final int TAIL = 12;
	static final int TAIL2 = 13;
	static final int TAIL3 = 14;
	static final int EAR_R = 15;
	static final int EAR_L = 16;
	static final int LID = 17;
	static final int MUG = 18;
	static final int DICE = 19;
	static final int HAT = 20;
	static final int EXTRA = 21;
	static final int SKIRT = 22;
	static final int W0_ROOT = 23;
	static final int W0_HEAD = 24;
	static final int W0_RARM = 25;
	static final int W0_LARM = 26;
	static final int W0_HAT = 27;
	static final int W1_ROOT = 28;
	static final int W1_HEAD = 29;
	static final int W1_RARM = 30;
	static final int W1_LARM = 31;
	static final int W1_HAT = 32;
	static final int W2_ROOT = 33;
	static final int W2_HEAD = 34;
	static final int W2_RARM = 35;
	static final int W2_LARM = 36;
	static final int W2_HAT = 37;

	private static final class St {
		final PoseBlend blend = new PoseBlend(38, 0);
		final PoseBlend.Spring tailS = new PoseBlend.Spring(), armR = new PoseBlend.Spring(), armL = new PoseBlend.Spring(), legR = new PoseBlend.Spring(),
				legL = new PoseBlend.Spring(), lean = new PoseBlend.Spring();
		float lastAge = -1, prevYaw;
	}

	private static final Map<MillGuestEntity, St> STATES = new WeakHashMap<>();
	private final ModelPart root;
	private final ModelPart[] P = new ModelPart[38];
	private final boolean[] real = new boolean[38];
	private final int kind;

	public MillGuestModel(ModelPart root, int kind) {
		this.root = root;
		this.kind = kind;
		String[] paths = PATHS[kind];
		for (int i = 0; i < P.length; i++) {
			ModelPart p = null;
			if (paths[i] != null) {
				p = root;
				for (String s : paths[i].split("/"))
					p = p.getChild(s);
			}
			real[i] = p != null;
			P[i] = p != null ? p : new ModelPart(List.of(), Map.of());
		}
	}

	@Override
	public ModelPart root() {
		return root;
	}

	private static float sm(float u) {
		return PoseBlend.smooth(u);
	}

	/** Плавне вікно: 0 до a, 1 між b і c, 0 після d. */
	private static float win(float t, float a, float b, float c, float d) {
		if (t <= a || t >= d)
			return 0;
		if (t < b)
			return sm((t - a) / (b - a));
		if (t > c)
			return sm((d - t) / (d - c));
		return 1;
	}

	private static float noise(float x, float s) {
		return Mth.sin(x + s) * 0.55F + Mth.sin(x * 2.13F + s * 1.7F) * 0.3F + Mth.sin(x * 4.37F + s * 0.3F) * 0.15F;
	}

	private boolean biped() {
		return kind != MillGuestEntity.BOOTS && kind != MillGuestEntity.SCARECROW && kind != MillGuestEntity.CROW && kind != MillGuestEntity.BROOM;
	}

	@Override
	public void setupAnim(MillGuestEntity e, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		St st = STATES.computeIfAbsent(e, x -> new St());
		float dt = st.lastAge < 0 ? 0 : Mth.clamp(age - st.lastAge, 0, 4);
		st.lastAge = age;
		int act = e.act();
		if (act == MillGuestEntity.POST)
			return; // опудало на городі — як справжнє: стоїть на палі й не ворушиться
		float seed = e.getId() * 1.37F;
		float t = age + e.getId() * 17;
		float a = Mth.clamp(limbSwingAmount * 1.8F, 0, 1);
		boolean moving = a > 0.15F;
		P[MUG].visible = act == MillGuestEntity.DRINK;
		P[DICE].visible = act == MillGuestEntity.DICE;

		// ------------------------------------------------------------- 1. ціль: поза дії
		switch (act) {
			case MillGuestEntity.DRINK -> drink(t);
			case MillGuestEntity.DICE -> dice(t, e.getId());
			case MillGuestEntity.SING -> sing(t);
			case MillGuestEntity.DANCE -> dance(t);
			case MillGuestEntity.LAUGH -> laugh(t);
			case MillGuestEntity.FLY -> fly(t);
			case MillGuestEntity.SHUFFLE -> shuffle(e, age);
			case MillGuestEntity.SIT -> sit(t, seed);
			case MillGuestEntity.CLIMB -> climb((float) e.getY(), e.getDeltaMovement().y, t, seed);
			default -> idle(t, seed);
		}
		// ------------------------------------------------------------- 2. хода поверх
		if (act != MillGuestEntity.DANCE && act != MillGuestEntity.SHUFFLE && act != MillGuestEntity.SIT && act != MillGuestEntity.CLIMB)
			walk(limbSwing, a, t);
		// ------------------------------------------------------------- 3. плавний перехід між діями
		st.blend.apply(act * 2L + (moving ? 1 : 0), age, act == MillGuestEntity.DANCE ? 10 : 7, P, null);
		// ------------------------------------------------------------- 4. неперервне життя
		life(e, st, t, dt, a, act, netHeadYaw, headPitch);
	}

	// ================================================================= хода
	private void walk(float ls, float a, float t) {
		if (a < 0.01F)
			return;
		switch (kind) {
			case MillGuestEntity.BOOTS -> {
				// чоботи: кожен крок — підскок, носок відштовхується, халява хитається
				float w = ls * 0.75F;
				for (int i = 0; i < 2; i++) {
					float s = Mth.sin(w + i * Mth.PI), c = Mth.cos(w + i * Mth.PI);
					ModelPart lg = P[i == 0 ? RIGHT_LEG : LEFT_LEG], sh = P[i == 0 ? RIGHT_SHIN : LEFT_SHIN];
					lg.xRot += c * 0.55F * a;
					lg.y -= Math.max(0, s) * 2.5F * a;
					sh.xRot += (Math.max(0, s) * 0.6F - Math.max(0, -c) * 0.3F) * a;
				}
				P[ALL].y -= Math.abs(Mth.sin(w)) * 1.4F * a;
				P[ALL].zRot += Mth.sin(w) * 0.05F * a;
			}
			case MillGuestEntity.SCARECROW -> {
				// опудало скаче на палі: присів — підстрибнув — завис — гуп
				float w = ls * 0.45F, h = Math.abs(Mth.sin(w));
				P[ALL].y -= Mth.sqrt(h) * 6F * a;
				P[BODY].zRot += Mth.sin(w) * 0.1F * a;
				P[BODY].xRot += (0.12F - h * 0.15F) * a;
				P[RIGHT_ARM].zRot += (h * 0.5F - 0.2F) * a;
				P[LEFT_ARM].zRot -= (h * 0.5F - 0.2F) * a;
			}
			case MillGuestEntity.CROW -> {
				float w = ls * 0.9F, h = Math.abs(Mth.sin(w));
				P[ALL].y -= h * 1.6F * a;
				P[BODY].xRot += Mth.sin(w * 2) * 0.08F * a;
				P[RIGHT_ARM].zRot += h * 0.4F * a;
				P[LEFT_ARM].zRot -= h * 0.4F * a;
				P[RIGHT_LEG].xRot += Mth.cos(w) * 0.5F * a;
				P[LEFT_LEG].xRot += Mth.cos(w) * 0.5F * a;
				P[HEAD].z -= Math.max(0, Mth.cos(w * 2)) * 0.8F * a; // голова «киває» вперед-назад
			}
			case MillGuestEntity.BROOM -> {
			}
			default -> {
				// двоногі: коліна, лікті, перенос ваги, поворот стегон; у кожного свій норов
				float k = switch (kind) {
					case MillGuestEntity.PIG, MillGuestEntity.HOST -> 0.55F;
					case MillGuestEntity.PIGLET -> 0.95F;
					case MillGuestEntity.BLACK, MillGuestEntity.SHULER -> 0.6F;
					case MillGuestEntity.ROUND -> 0.8F;
					default -> 0.7F;
				};
				float swing = switch (kind) {
					case MillGuestEntity.PIG, MillGuestEntity.ROUND -> 0.45F;
					case MillGuestEntity.BLACK, MillGuestEntity.SHULER -> 0.95F;
					case MillGuestEntity.HOST -> 0.6F;
					default -> 0.8F;
				};
				float w = ls * k;
				float s = Mth.sin(w), c = Mth.cos(w);
				P[RIGHT_LEG].xRot += c * swing * a;
				P[LEFT_LEG].xRot -= c * swing * a;
				P[RIGHT_SHIN].xRot += Math.max(0, s) * swing * 1.3F * a;
				P[LEFT_SHIN].xRot += Math.max(0, -s) * swing * 1.3F * a;
				P[RIGHT_ARM].xRot -= c * swing * 0.7F * a;
				P[LEFT_ARM].xRot += c * swing * 0.7F * a;
				P[RIGHT_FORE].xRot -= (0.25F + Math.max(0, c) * 0.4F) * a;
				P[LEFT_FORE].xRot -= (0.25F + Math.max(0, -c) * 0.4F) * a;
				float bob = switch (kind) {
					case MillGuestEntity.PIGLET, MillGuestEntity.CYCLOPS, MillGuestEntity.SHAGGY -> 1.4F; // пружинять на ратицях
					case MillGuestEntity.PIG, MillGuestEntity.ROUND -> 0.8F;
					default -> 1.0F;
				};
				P[ALL].y -= Math.abs(s) * bob * a;
				float sway = kind == MillGuestEntity.PIG || kind == MillGuestEntity.ROUND || kind == MillGuestEntity.HOST ? 0.12F : 0.05F; // перевальцем
				P[BODY].zRot += s * sway * a;
				P[BODY].yRot += c * 0.12F * a;
				P[HEAD].yRot -= c * 0.1F * a;
				P[HEAD].zRot -= s * sway * 0.6F * a;
				P[BODY].xRot += (kind == MillGuestEntity.BLACK || kind == MillGuestEntity.SHAGGY ? 0.18F : 0.06F) * a;
				if (kind == MillGuestEntity.SHULER)
					P[BODY].xRot -= 0.06F * a; // ходить, задерши носа
				P[SKIRT].xRot += Math.abs(c) * 0.08F * a;
			}
		}
	}

	// ================================================================= дії
	private void idle(float t, float seed) {
		// переступає з ноги на ногу
		float ws = Mth.clamp(noise(t * 0.008F, seed) * 1.6F, -1, 1);
		if (biped()) {
			P[BODY].zRot += ws * 0.04F;
			P[ALL].x += ws * 0.4F;
			ModelPart free = ws > 0 ? P[RIGHT_SHIN] : P[LEFT_SHIN];
			free.xRot += Math.abs(ws) * 0.25F;
			(ws > 0 ? P[RIGHT_LEG] : P[LEFT_LEG]).xRot -= Math.abs(ws) * 0.12F;
			P[RIGHT_FORE].xRot -= 0.15F;
			P[LEFT_FORE].xRot -= 0.15F;
			P[RIGHT_ARM].zRot += 0.06F;
			P[LEFT_ARM].zRot -= 0.06F;
		}
		// звички: хтось чухає потилицю, хтось руки в боки, корчмар протирає кухоль
		float cyc = (t + seed * 40) % 520F;
		if (kind == MillGuestEntity.HOST) {
			float w = win(cyc, 0, 30, 220, 260);
			P[RIGHT_ARM].xRot -= 1.0F * w;
			P[RIGHT_FORE].xRot -= 0.9F * w;
			P[RIGHT_ARM].zRot += Mth.sin(t * 0.35F) * 0.25F * w; // кругами витирає
			P[LEFT_ARM].xRot -= 0.8F * w;
			P[LEFT_FORE].xRot -= 1.0F * w;
			P[HEAD].xRot += 0.25F * w;
		} else if (biped() && kind != MillGuestEntity.DULIA) {
			float w = win(cyc, 0, 18, 70, 90);
			P[RIGHT_ARM].xRot -= 2.4F * w; // чухає за вухом
			P[RIGHT_ARM].zRot -= 0.5F * w;
			P[RIGHT_FORE].xRot -= 1.2F * w + Mth.sin(t * 1.6F) * 0.15F * w;
			P[HEAD].zRot += 0.2F * w;
			float hb = win(cyc, 200, 225, 330, 355); // руки в боки
			P[RIGHT_ARM].zRot += 0.7F * hb;
			P[LEFT_ARM].zRot -= 0.7F * hb;
			P[RIGHT_FORE].xRot -= 1.3F * hb;
			P[LEFT_FORE].xRot -= 1.3F * hb;
			P[RIGHT_FORE].yRot -= 0.9F * hb;
			P[LEFT_FORE].yRot += 0.9F * hb;
			P[BODY].xRot -= 0.06F * hb;
		}
		if (kind == MillGuestEntity.CROW) {
			float pk = (t + seed * 40) % 90F;
			P[HEAD].xRot += pk < 12 ? Mth.sin(pk / 12F * Mth.PI) * 0.9F : 0; // дзьобає
			P[BODY].xRot += pk < 12 ? Mth.sin(pk / 12F * Mth.PI) * 0.25F : 0;
		}
		if (kind == MillGuestEntity.BOOTS) {
			float tap = (t + seed * 40) % 120F;
			P[RIGHT_SHIN].xRot -= tap < 30 ? Math.max(0, Mth.sin(tap * 0.6F)) * 0.35F : 0; // притупує носком
		}
		if (kind == MillGuestEntity.SCARECROW) {
			P[BODY].zRot += Mth.sin(t * 0.05F) * 0.06F;
			P[RIGHT_ARM].zRot += Mth.sin(t * 0.07F) * 0.08F;
			P[LEFT_ARM].zRot -= Mth.sin(t * 0.07F + 1) * 0.08F;
		}
	}

	/** Сидить на краю, ноги звисають і ліниво гойдаються; лікті на колінах, голова набік — роздивляється гостя. */
	/**
	 * Лазіння: фаза береться з висоти тіла, тож кожен ривок угору — це справді руки, що тягнуть,
	 * а нога, протилежна до верхньої руки, підтягується шукати опору. Корпус притиснутий до стіни.
	 */
	private void climb(float y, double vy, float t, float seed) {
		float c = y / 1.4F * Mth.TWO_PI, s = Mth.sin(c), k = Mth.cos(c);
		P[BODY].xRot += 0.32F;
		P[BODY].zRot += s * 0.07F;
		P[HEAD].xRot -= 0.45F;
		P[HEAD].yRot += Mth.sin(t * 0.07F + seed) * 0.12F;
		P[RIGHT_ARM].xRot -= 2.45F + s * 0.55F;
		P[LEFT_ARM].xRot -= 2.45F - s * 0.55F;
		P[RIGHT_ARM].zRot += 0.25F;
		P[LEFT_ARM].zRot -= 0.25F;
		P[RIGHT_FORE].xRot -= 0.35F + Math.max(0, -s) * 0.9F;
		P[LEFT_FORE].xRot -= 0.35F + Math.max(0, s) * 0.9F;
		P[RIGHT_LEG].xRot -= 0.35F + Math.max(0, s) * 0.85F;
		P[LEFT_LEG].xRot -= 0.35F + Math.max(0, -s) * 0.85F;
		P[RIGHT_SHIN].xRot += 0.5F + Math.max(0, s) * 0.9F;
		P[LEFT_SHIN].xRot += 0.5F + Math.max(0, -s) * 0.9F;
		P[RIGHT_LEG].zRot += 0.12F + k * 0.05F;
		P[LEFT_LEG].zRot -= 0.12F - k * 0.05F;
		P[JAW].xRot += 0.12F + Math.abs(s) * 0.1F; // сопе з натуги
		P[TAIL].yRot += Mth.sin(t * 0.2F + seed) * 0.4F;
	}

	private void sit(float t, float seed) {
		float sw = Mth.sin(t * 0.11F + seed), sw2 = Mth.sin(t * 0.11F + seed + 2.1F);
		P[RIGHT_LEG].xRot -= 1.45F;
		P[LEFT_LEG].xRot -= 1.45F;
		P[RIGHT_LEG].yRot += 0.12F;
		P[LEFT_LEG].yRot -= 0.12F;
		P[RIGHT_SHIN].xRot += 1.4F + sw * 0.28F;
		P[LEFT_SHIN].xRot += 1.4F + sw2 * 0.28F;
		P[BODY].xRot += 0.18F;
		P[RIGHT_ARM].xRot -= 0.55F;
		P[LEFT_ARM].xRot -= 0.55F;
		P[RIGHT_FORE].xRot -= 0.5F;
		P[LEFT_FORE].xRot -= 0.5F;
		P[HEAD].zRot += 0.12F + Mth.sin(t * 0.045F + seed) * 0.08F;
		P[TAIL].yRot += Mth.sin(t * 0.17F + seed) * 0.5F;
	}

	private void drink(float t) {
		// тримає кухоль — підносить — п'є, закинувши голову — стук об стіл — утирається
		float c = t % 110F;
		float hold = 1, up = win(c, 20, 32, 58, 70), wipe = win(c, 78, 86, 98, 106);
		P[RIGHT_ARM].xRot -= 0.5F * hold + 1.25F * up;
		P[RIGHT_ARM].yRot += 0.25F * up;
		P[RIGHT_FORE].xRot -= 1.0F * hold + 0.6F * up;
		P[HEAD].xRot -= 0.55F * win(c, 26, 36, 56, 66);
		P[BODY].xRot -= 0.12F * up;
		P[JAW].xRot += 0.25F * win(c, 30, 34, 54, 58) * (0.6F + 0.4F * Mth.sin(t * 1.2F));
		float slam = win(c, 70, 72, 74, 78);
		P[RIGHT_ARM].xRot += 0.3F * slam;
		P[LEFT_ARM].xRot -= 1.2F * wipe;
		P[LEFT_FORE].xRot -= 1.5F * wipe;
		P[LEFT_ARM].yRot -= (0.4F + Mth.sin(t * 0.7F) * 0.3F) * wipe;
		P[HEAD].zRot += 0.15F * wipe;
		if (kind == MillGuestEntity.CROW || kind == MillGuestEntity.BOOTS) {
			P[HEAD].xRot += 0.6F * up;
		}
	}

	private void dice(float t, int id) {
		// трусить кості біля вуха — кидає — дивиться — радіє або хапається за голову
		float c = t % 80F;
		boolean win = ((int) (t / 80F) + id) % 3 == 0;
		float shake = win(c, 0, 6, 26, 32), toss = win(c, 30, 34, 38, 46), look = win(c, 36, 44, 56, 62), react = win(c, 56, 60, 72, 78);
		P[RIGHT_ARM].xRot -= 2.0F * shake + 0.6F * toss + 0.9F * look;
		P[RIGHT_ARM].zRot -= 0.3F * shake;
		P[RIGHT_FORE].xRot -= (1.2F + Mth.sin(t * 2.2F) * 0.3F) * shake + 0.2F * toss;
		P[BODY].xRot += 0.3F * look + 0.15F * toss;
		P[HEAD].xRot += 0.4F * look;
		if (win) {
			P[RIGHT_ARM].xRot -= 2.6F * react;
			P[LEFT_ARM].xRot -= 2.6F * react;
			P[RIGHT_ARM].zRot += 0.4F * react;
			P[LEFT_ARM].zRot -= 0.4F * react;
			P[JAW].xRot += 0.5F * react;
			P[ALL].y -= Math.abs(Mth.sin(t * 0.6F)) * 2F * react;
		} else {
			P[LEFT_ARM].xRot -= 2.6F * react;
			P[LEFT_FORE].xRot -= 1.4F * react;
			P[HEAD].xRot += 0.3F * react;
			P[HEAD].yRot += Mth.sin(t * 0.5F) * 0.3F * react;
		}
	}

	private void sing(float t) {
		float beat = Mth.sin(t * 0.32F);
		P[JAW].xRot += 0.2F + Math.max(0, beat) * 0.35F;
		P[HEAD].xRot -= 0.3F + Mth.sin(t * 0.16F) * 0.1F;
		P[HEAD].zRot += Mth.sin(t * 0.08F) * 0.15F;
		P[BODY].zRot += Mth.sin(t * 0.08F) * 0.08F;
		P[RIGHT_ARM].xRot -= 1.2F + Mth.sin(t * 0.16F) * 0.2F; // рука вперед, як у справжнього співака
		P[RIGHT_ARM].zRot += 0.6F;
		P[RIGHT_FORE].xRot -= 0.4F;
		P[LEFT_ARM].xRot -= 0.6F;
		P[LEFT_FORE].xRot -= 1.4F;
		P[LEFT_FORE].yRot += 0.8F; // друга — до грудей
		P[ALL].y -= Math.max(0, Mth.sin(t * 0.16F)) * 0.5F;
		if (kind == MillGuestEntity.CROW) {
			P[RIGHT_ARM].zRot += 0.5F;
			P[LEFT_ARM].zRot -= 0.5F;
		}
	}

	private void dance(float t) {
		float b = t * 0.38F;
		float s = Mth.sin(b), c = Mth.cos(b);
		switch (kind) {
			case MillGuestEntity.BOOTS, MillGuestEntity.ROUND -> {
				// підскок і стук закаблуками в повітрі
				float h = Math.abs(s);
				P[ALL].y -= h * 4F;
				float click = Math.max(0, h - 0.7F) * 3.3F;
				P[RIGHT_LEG].zRot -= 0.25F * click;
				P[LEFT_LEG].zRot += 0.25F * click;
				P[RIGHT_SHIN].xRot += 0.3F * h;
				P[LEFT_SHIN].xRot += 0.3F * h;
				P[BODY].zRot += c * 0.12F;
				P[RIGHT_ARM].zRot += 1.6F + s * 0.4F;
				P[LEFT_ARM].zRot -= 1.6F - s * 0.4F;
			}
			case MillGuestEntity.SCARECROW -> {
				P[BODY].yRot += t * 0.25F; // кружляє на палі
				P[ALL].y -= Math.abs(s) * 3F;
				P[RIGHT_ARM].zRot += s * 0.5F;
				P[LEFT_ARM].zRot -= c * 0.5F;
				P[RIGHT_LEG].xRot += s * 0.8F;
				P[LEFT_LEG].xRot -= s * 0.8F;
			}
			case MillGuestEntity.CROW -> {
				P[ALL].y -= Math.abs(s) * 2F;
				P[BODY].yRot += Mth.sin(t * 0.1F) * 0.8F;
				P[RIGHT_ARM].zRot += 0.8F + s * 0.6F;
				P[LEFT_ARM].zRot -= 0.8F + s * 0.6F;
			}
			case MillGuestEntity.WITCH -> {
				// кружляє, спідниця летить, руки в боки й угору
				P[BODY].yRot += t * 0.2F;
				P[SKIRT].xScale = P[SKIRT].zScale = 1.12F + Math.abs(s) * 0.08F;
				P[SKIRT].yScale = 0.92F;
				P[RIGHT_ARM].zRot += 2.2F + s * 0.3F;
				P[LEFT_ARM].zRot -= 0.8F;
				P[LEFT_FORE].xRot -= 1.2F;
				P[ALL].y -= Math.abs(s) * 1.5F;
				P[RIGHT_LEG].xRot += s * 0.5F;
				P[LEFT_LEG].xRot -= s * 0.5F;
				P[RIGHT_SHIN].xRot += Math.max(0, s) * 0.8F;
				P[LEFT_SHIN].xRot += Math.max(0, -s) * 0.8F;
			}
			case MillGuestEntity.HOST -> {
				// корчмар плеще в долоні й притупує
				float clap = Math.abs(Mth.sin(t * 0.5F));
				P[RIGHT_ARM].xRot -= 1.3F;
				P[LEFT_ARM].xRot -= 1.3F;
				P[RIGHT_ARM].yRot -= 0.6F * (1 - clap);
				P[LEFT_ARM].yRot += 0.6F * (1 - clap);
				P[RIGHT_FORE].xRot -= 0.5F;
				P[LEFT_FORE].xRot -= 0.5F;
				P[RIGHT_LEG].xRot -= Math.max(0, s) * 0.5F;
				P[RIGHT_SHIN].xRot += Math.max(0, s) * 0.8F;
				P[ALL].y -= Math.abs(c) * 0.8F;
				P[BODY].zRot += s * 0.06F;
				P[JAW].xRot += 0.15F;
			}
			case MillGuestEntity.SHAGGY -> {
				// дикі стрибки, руки вгору, голова трясеться
				P[ALL].y -= Math.abs(s) * 5F;
				P[RIGHT_ARM].xRot -= 2.8F + s * 0.4F;
				P[LEFT_ARM].xRot -= 2.8F - s * 0.4F;
				P[RIGHT_LEG].xRot -= Math.abs(s) * 0.8F;
				P[LEFT_LEG].xRot -= Math.abs(s) * 0.8F;
				P[RIGHT_SHIN].xRot += Math.abs(s) * 1.4F;
				P[LEFT_SHIN].xRot += Math.abs(s) * 1.4F;
				P[HEAD].zRot += Mth.sin(t * 0.9F) * 0.25F;
				P[JAW].xRot += 0.4F;
			}
			default -> {
				// гопак: присідки з викидом ніг, руки схрещені на грудях
				float sq = 0.6F + 0.4F * Math.abs(c);
				P[ALL].y += 5F * sq - 1F;
				boolean right = s > 0;
				float kick = Math.abs(s);
				ModelPart kl = right ? P[RIGHT_LEG] : P[LEFT_LEG], ks = right ? P[RIGHT_SHIN] : P[LEFT_SHIN];
				ModelPart bl = right ? P[LEFT_LEG] : P[RIGHT_LEG], bs = right ? P[LEFT_SHIN] : P[RIGHT_SHIN];
				bl.xRot -= 1.5F * sq;
				bs.xRot += 2.4F * sq;
				kl.xRot -= (1.5F * sq) * (1 - kick) + 1.35F * kick;
				ks.xRot += 2.4F * sq * (1 - kick);
				P[BODY].xRot -= 0.1F;
				P[RIGHT_ARM].xRot -= 1.45F;
				P[LEFT_ARM].xRot -= 1.45F;
				P[RIGHT_ARM].yRot -= 0.6F;
				P[LEFT_ARM].yRot += 0.6F;
				P[RIGHT_FORE].yRot -= 1.3F;
				P[LEFT_FORE].yRot += 1.3F;
				P[RIGHT_FORE].xRot -= 0.3F;
				P[LEFT_FORE].xRot -= 0.3F;
				P[HEAD].xRot -= 0.15F;
				P[JAW].xRot += 0.2F;
			}
		}
	}

	private void laugh(float t) {
		// регоче: відкидається назад, ляскає по коліну, плечі трусяться
		float sh = Mth.sin(t * 1.6F);
		P[BODY].xRot -= 0.25F + sh * 0.03F;
		P[HEAD].xRot -= 0.35F;
		P[JAW].xRot += 0.45F + sh * 0.12F;
		P[ALL].y += Math.abs(sh) * 0.4F;
		float slap = Math.max(0, Mth.sin(t * 0.4F));
		P[RIGHT_ARM].xRot -= 0.2F + slap * 0.8F;
		P[RIGHT_FORE].xRot -= slap * 0.6F;
		P[LEFT_ARM].xRot -= 0.9F;
		P[LEFT_FORE].xRot -= 1.4F;
		P[LEFT_FORE].yRot += 0.6F; // тримається за живіт
		P[RIGHT_LEG].xRot -= slap * 0.3F;
		P[RIGHT_SHIN].xRot += slap * 0.4F;
	}

	private void fly(float t) {
		if (kind == MillGuestEntity.CROW) {
			float f = Mth.sin(t * 1.2F);
			P[RIGHT_ARM].zRot += 1.1F + f * 1.0F;
			P[LEFT_ARM].zRot -= 1.1F + f * 1.0F;
			P[RIGHT_FORE].zRot += Mth.sin(t * 1.2F - 0.8F) * 0.6F; // кінчики крил запізнюються
			P[LEFT_FORE].zRot -= Mth.sin(t * 1.2F - 0.8F) * 0.6F;
			P[RIGHT_ARM].xRot -= 0.3F;
			P[LEFT_ARM].xRot -= 0.3F;
			P[BODY].xRot += 0.6F;
			P[HEAD].xRot -= 0.5F;
			P[RIGHT_LEG].xRot += 1.2F;
			P[LEFT_LEG].xRot += 1.2F;
			P[TAIL].xRot -= 0.3F;
			P[ALL].y += f * 0.8F;
		}
	}

	/** Наперстки: руки ведуть ковпачки, що міняються місцями; потім чекає, показує, манить. */
	private void shuffle(MillGuestEntity e, float age) {
		float[] h = Thimbles.hands(e, age);
		// h: {праворуч_x, праворуч_підйом, ліворуч_x, ліворуч_підйом, нахил, манить}
		P[BODY].xRot += 0.35F + h[4] * 0.1F;
		P[HEAD].xRot += 0.35F;
		for (int i = 0; i < 2; i++) {
			ModelPart ar = P[i == 0 ? RIGHT_ARM : LEFT_ARM], fo = P[i == 0 ? RIGHT_FORE : LEFT_FORE];
			float x = h[i * 2], lift = h[i * 2 + 1];
			ar.xRot -= 1.05F + lift * 0.35F;
			fo.xRot -= 0.55F - lift * 0.2F;
			ar.yRot += x * 0.75F;
			ar.zRot += x * 0.15F;
		}
		float beck = h[5];
		if (beck > 0) {
			P[BODY].xRot -= 0.3F * beck;
			P[RIGHT_ARM].xRot -= 0.5F * beck;
			P[RIGHT_FORE].xRot -= (0.8F + Math.max(0, Mth.sin(age * 0.5F)) * 0.7F) * beck; // «ходи-но сюди»
			P[HEAD].zRot += 0.2F * beck;
			P[JAW].xRot += 0.15F * beck * Math.max(0, Mth.sin(age * 0.4F));
		}
	}

	// ================================================================= неперервне
	private void life(MillGuestEntity e, St st, float t, float dt, float a, int act, float yaw, float pitch) {
		// голова стежить за гравцем
		if (act != MillGuestEntity.SHUFFLE && act != MillGuestEntity.DANCE) {
			P[HEAD].yRot += Mth.clamp(yaw, -60, 60) * Mth.DEG_TO_RAD * 0.65F;
			P[HEAD].xRot += Mth.clamp(pitch, -30, 30) * Mth.DEG_TO_RAD * 0.5F;
		}
		// дихає
		P[BODY].y += Mth.sin(t * 0.07F) * 0.25F;
		P[HEAD].xRot += Mth.sin(t * 0.07F + 0.5F) * 0.02F;
		// кліпає
		float bc = (t * 1.0F + e.getId() * 53) % 97F;
		float blink = bc < 5 ? Mth.sin(bc / 5F * Mth.PI) : 0;
		if (((int) (t / 97F) + e.getId()) % 4 == 0 && bc > 9 && bc < 14)
			blink = Math.max(blink, Mth.sin((bc - 9) / 5F * Mth.PI)); // подвійне
		P[LID].visible = blink > 0.05F;
		P[LID].yScale = Math.max(0.05F, blink);
		// балачки
		if (act == MillGuestEntity.IDLE || act == MillGuestEntity.DICE) {
			float tc = (t + e.getId() * 31) % 300F;
			if (tc < 60)
				P[JAW].xRot += Math.max(0, Mth.sin(tc * 0.7F) * Mth.sin(tc * 0.23F)) * 0.3F;
		}
		// вуха сіпаються
		float ec = (t + e.getId() * 71) % 150F;
		if (ec < 8) {
			float f = Mth.sin(ec / 8F * Mth.PI) * 0.4F;
			P[EAR_R].zRot -= f;
			P[EAR_L].zRot += f * 0.6F;
		}
		// хвіст хвилею з інерцією: на ходу й у танці — швидше
		float spd = act == MillGuestEntity.DANCE ? 0.35F : 0.12F + a * 0.15F;
		float amp = act == MillGuestEntity.DANCE ? 0.7F : 0.35F + a * 0.2F;
		float lag = st.tailS.update(P[BODY].yRot, dt, 0.25F, 0.4F) - P[BODY].yRot;
		P[TAIL].yRot += Mth.sin(t * spd) * amp - lag * 0.8F;
		P[TAIL2].yRot += Mth.sin(t * spd - 0.9F) * amp * 0.9F;
		P[TAIL3].yRot += Mth.sin(t * spd - 1.8F) * amp * 0.9F;
		P[TAIL].xRot += Mth.sin(t * spd * 0.7F) * 0.1F;
		// руки й ноги доходять з інерцією
		float rx = P[RIGHT_FORE].xRot, lx = P[LEFT_FORE].xRot;
		P[RIGHT_FORE].xRot = st.armR.update(rx, dt, 0.7F, 0.55F);
		P[LEFT_FORE].xRot = st.armL.update(lx, dt, 0.7F, 0.55F);
		if (kind == MillGuestEntity.SCARECROW) {
			// ноги-холоші й руки-солом'янки теліпаються
			P[RIGHT_LEG].xRot = st.legR.update(P[RIGHT_LEG].xRot - P[ALL].y * 0.06F, dt, 0.35F, 0.2F);
			P[LEFT_LEG].xRot = st.legL.update(P[LEFT_LEG].xRot + P[ALL].y * 0.05F, dt, 0.3F, 0.2F);
			P[RIGHT_FORE].zRot += Mth.sin(t * 0.2F) * 0.15F;
			P[LEFT_FORE].zRot -= Mth.sin(t * 0.23F) * 0.15F;
		}
		// капелюх і зачіска підстрибують
		P[HAT].xRot += Mth.sin(t * 0.09F) * 0.03F;
		if (kind == MillGuestEntity.BROOM) {
			// мітла: гойдається, кожна відьма сидить по-своєму й теревенить
			P[ALL].zRot += Mth.sin(t * 0.13F) * 0.12F;
			P[ALL].xRot += Mth.sin(t * 0.1F) * 0.06F;
			P[ALL].y += Mth.sin(t * 0.2F) * 1.5F;
			for (int i = 0; i < 3; i++) {
				int base = W0_ROOT + i * 5;
				float ph = i * 2.1F;
				P[base].y += Mth.sin(t * 0.25F + ph) * 0.4F;
				P[base].zRot += Mth.sin(t * 0.13F + ph) * 0.06F;
				P[base + 1].yRot += noise(t * 0.03F, ph) * 0.6F;
				P[base + 1].xRot += Mth.sin(t * 0.4F + ph) * 0.05F;
				P[base + 2].xRot += Mth.sin(t * 0.3F + ph) * 0.12F;
				P[base + 3].xRot += Mth.sin(t * 0.27F + ph + 1) * 0.12F;
				P[base + 4].xRot += Mth.sin(t * 0.5F + ph) * 0.1F; // капелюх лопоче
				P[base + 4].zRot += Mth.sin(t * 0.37F + ph) * 0.08F;
			}
		}
	}

	public static LayerDefinition createBodyLayer0() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(80, 0).addBox(-2.2F, -0.6F, -2.2F, 4.4F, 2.2F, 4.4F).texOffs(0, 0).addBox(-1.7F, 1.6F, -1.7F, 3.4F, 6.6F, 3.4F).texOffs(123, 12).addBox(-2.5F, 0.6F, -0.4F, 0.6F, 2.6F, 0.8F),
				PartPose.offsetAndRotation(-2.2F, -12.2F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(38, 12).addBox(-1.7F, 0F, -1.9F, 3.4F, 2.2F, 3.4F).texOffs(0, 12).addBox(-1.6F, 1.6F, -4.6F, 3.2F, 2.2F, 4.2F).texOffs(5, 21).addBox(-1.5F, 3.4F, 0.2F, 3F, 0.4F, 1.4F).texOffs(34, 0).addBox(-1.7F, 3.6F, -4.8F, 3.4F, 0.4F, 6.4F),
				PartPose.offsetAndRotation(0F, 8.2F, 0.3F, 0F, 0F, 0F));
		PartDefinition p_right_toe = p_right_shin.addOrReplaceChild("right_toe", CubeListBuilder.create().texOffs(92, 12).addBox(-1.2F, -1.2F, -1.8F, 2.4F, 1.6F, 1.9F),
				PartPose.offsetAndRotation(0F, 3F, -4.4F, -0.5F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(101, 0).addBox(-2.2F, -0.6F, -2.2F, 4.4F, 2.2F, 4.4F).texOffs(17, 0).addBox(-1.7F, 1.6F, -1.7F, 3.4F, 6.6F, 3.4F).texOffs(0, 21).addBox(1.9F, 0.6F, -0.4F, 0.6F, 2.6F, 0.8F),
				PartPose.offsetAndRotation(2.2F, -12.2F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(55, 12).addBox(-1.7F, 0F, -1.9F, 3.4F, 2.2F, 3.4F).texOffs(19, 12).addBox(-1.6F, 1.6F, -4.6F, 3.2F, 2.2F, 4.2F).texOffs(16, 21).addBox(-1.5F, 3.4F, 0.2F, 3F, 0.4F, 1.4F).texOffs(57, 0).addBox(-1.7F, 3.6F, -4.8F, 3.4F, 0.4F, 6.4F),
				PartPose.offsetAndRotation(0F, 8.2F, 0.3F, 0F, 0F, 0F));
		PartDefinition p_left_toe = p_left_shin.addOrReplaceChild("left_toe", CubeListBuilder.create().texOffs(103, 12).addBox(-1.2F, -1.2F, -1.8F, 2.4F, 1.6F, 1.9F),
				PartPose.offsetAndRotation(0F, 3F, -4.4F, -0.5F, 0F, 0F));
		PartDefinition p_mug = p_right_leg.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(72, 12).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(85, 12).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 2F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_leg.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(114, 12).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 2F, -0.5F, 0F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer1() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(33, 0).addBox(-0.6F, -1F, -0.6F, 1.2F, 14F, 1.2F).texOffs(42, 0).addBox(-4F, -9F, -2.2F, 8F, 9F, 4.4F).texOffs(0, 36).addBox(-4.2F, -2.6F, -2.4F, 8.4F, 0.9F, 4.8F).texOffs(21, 27).addBox(-3.5F, -1.8F, -1.8F, 7F, 2.6F, 3.6F).texOffs(54, 36).addBox(1F, -7.5F, -2.45F, 2.4F, 2.4F, 0.3F),
				PartPose.offsetAndRotation(0F, -13F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(55, 17).addBox(-9F, -1.3F, -1.6F, 9F, 3.2F, 3.2F).texOffs(104, 36).addBox(-12F, -0.4F, -0.5F, 3F, 1F, 1F),
				PartPose.offsetAndRotation(-4F, -8F, 0F, 0F, 0F, -0.12F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(44, 27).addBox(-1.2F, -0.6F, -1.2F, 2.4F, 3.6F, 2.4F),
				PartPose.offsetAndRotation(-10F, 0.4F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_body.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(29, 17).addBox(-1.5F, 0F, -1.5F, 3F, 5.5F, 3F).texOffs(63, 36).addBox(-1F, 5F, -1F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(-1.6F, 0.4F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(82, 17).addBox(0F, -1.3F, -1.6F, 9F, 3.2F, 3.2F).texOffs(113, 36).addBox(9F, -0.4F, -0.5F, 3F, 1F, 1F),
				PartPose.offsetAndRotation(4F, -8F, 0F, 0F, 0F, 0.12F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(57, 27).addBox(-1.2F, -0.6F, -1.2F, 2.4F, 3.6F, 2.4F),
				PartPose.offsetAndRotation(10F, 0.4F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_body.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(42, 17).addBox(-1.5F, 0F, -1.5F, 3F, 5.5F, 3F).texOffs(72, 36).addBox(-1F, 5F, -1F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(1.6F, 0.4F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(70, 27).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(47, 36).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 2.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(81, 36).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 2.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 27).addBox(-2.5F, -1.6F, -2.5F, 5F, 2.4F, 5F).texOffs(0, 17).addBox(-3.3F, -0.9F, -3.3F, 6.6F, 1.2F, 6.6F).texOffs(0, 0).addBox(-3.6F, -8.4F, -3.6F, 7.2F, 7.2F, 7.2F).texOffs(69, 0).addBox(-4.1F, -9.2F, -4.1F, 8.2F, 1F, 8.2F).texOffs(83, 27).addBox(-5.2F, -3.4F, -1F, 1.3F, 3.2F, 2.2F).texOffs(94, 27).addBox(3.9F, -3.4F, -1F, 1.3F, 3.2F, 2.2F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(29, 36).addBox(-1.2F, -1.5F, -0.6F, 1.2F, 3F, 1.2F),
				PartPose.offsetAndRotation(-3.6F, -5.52F, 0F, 0F, 0F, 0F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(38, 36).addBox(0F, -1.5F, -0.6F, 1.2F, 3F, 1.2F),
				PartPose.offsetAndRotation(3.6F, -5.52F, 0F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(90, 36).addBox(-2.8F, 0F, -0.18F, 2F, 1.5F, 0.16F).texOffs(97, 36).addBox(0.8F, 0F, -0.18F, 2F, 1.5F, 0.16F),
				PartPose.offsetAndRotation(0F, -6.7F, -3.6F, 0F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer2() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-1.8F, -3.4F, -3F, 3.6F, 3.6F, 3.8F).texOffs(112, 0).addBox(-1.6F, -3.6F, 0.6F, 3.2F, 3F, 2.8F),
				PartPose.offsetAndRotation(0F, -3.2F, 0F, -0.25F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(27, 9).addBox(-0.35F, 0F, -0.35F, 0.7F, 2.6F, 0.7F),
				PartPose.offsetAndRotation(-0.9F, -3.2F, 0.3F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(37, 9).addBox(-0.9F, 0.2F, -1.6F, 1.8F, 0.4F, 2F).texOffs(69, 9).addBox(-0.2F, 0.2F, 0.3F, 0.4F, 0.4F, 1F),
				PartPose.offsetAndRotation(0F, 2.6F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(17, 0).addBox(-0.6F, 0F, -0.4F, 0.8F, 3F, 4.6F),
				PartPose.offsetAndRotation(-1.8F, -3F, -1.6F, 0.15F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(71, 0).addBox(-0.6F, -0.4F, 0F, 0.8F, 2.2F, 3.4F),
				PartPose.offsetAndRotation(0F, 0.6F, 4F, 0.2F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(32, 9).addBox(-0.35F, 0F, -0.35F, 0.7F, 2.6F, 0.7F),
				PartPose.offsetAndRotation(0.9F, -3.2F, 0.3F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(46, 9).addBox(-0.9F, 0.2F, -1.6F, 1.8F, 0.4F, 2F).texOffs(74, 9).addBox(-0.2F, 0.2F, 0.3F, 0.4F, 0.4F, 1F),
				PartPose.offsetAndRotation(0F, 2.6F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(30, 0).addBox(-0.2F, 0F, -0.4F, 0.8F, 3F, 4.6F),
				PartPose.offsetAndRotation(1.8F, -3F, -1.6F, 0.15F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(82, 0).addBox(-0.2F, -0.4F, 0F, 0.8F, 2.2F, 3.4F),
				PartPose.offsetAndRotation(0F, 0.6F, 4F, 0.2F, 0F, 0F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(93, 0).addBox(-1.6F, -0.3F, 0F, 3.2F, 0.6F, 4.2F),
				PartPose.offsetAndRotation(0F, -2.2F, 3.2F, -0.35F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(43, 0).addBox(-1.5F, -3F, -1.6F, 3F, 3F, 3.2F).texOffs(7, 9).addBox(-0.6F, -2F, -3.6F, 1.2F, 0.9F, 2.1F).texOffs(55, 9).addBox(-0.5F, -3.6F, -0.6F, 1F, 0.6F, 1.8F),
				PartPose.offsetAndRotation(0F, -3F, -2.6F, 0.25F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(62, 9).addBox(-0.5F, 0F, -2F, 1F, 0.5F, 1.9F),
				PartPose.offsetAndRotation(0F, -1.1F, -1.4F, 0F, 0F, 0F));
		PartDefinition p_mug = p_head.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(58, 0).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(0, 9).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, -1F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_head.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(18, 9).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, -1F, -0.5F, 0F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer3() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(103, 0).addBox(-2.7F, -9F, -2F, 5.4F, 9F, 4F).texOffs(99, 17).addBox(-3.2F, -9.3F, -2.5F, 6.4F, 3.2F, 5F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(113, 30).addBox(-1F, -0.5F, -1F, 2F, 5F, 2F),
				PartPose.offsetAndRotation(-1.3F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(78, 39).addBox(-0.8F, 0F, -0.8F, 1.6F, 2.9F, 1.6F).texOffs(9, 39).addBox(-1.1F, 2.9F, -2.3F, 2.2F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(0F, 4.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 39).addBox(-1F, -0.5F, -1F, 2F, 5F, 2F),
				PartPose.offsetAndRotation(1.3F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(87, 39).addBox(-0.8F, 0F, -0.8F, 1.6F, 2.9F, 1.6F).texOffs(24, 39).addBox(-1.1F, 2.9F, -2.3F, 2.2F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(0F, 4.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_skirt = p_body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(76, 0).addBox(-3.3F, -0.5F, -2.6F, 6.6F, 7.5F, 5.2F).texOffs(45, 0).addBox(-3.8F, -1F, -3.1F, 7.6F, 6.4F, 6.2F).texOffs(87, 30).addBox(-2.3F, -0.8F, -3.35F, 4.6F, 5.8F, 0.2F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(46, 30).addBox(-2F, -1F, -1F, 2F, 5.5F, 2F),
				PartPose.offsetAndRotation(-2.7F, -7.6F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(96, 39).addBox(-0.95F, 0F, -0.95F, 1.9F, 2.9F, 1.9F).texOffs(52, 39).addBox(-1.25F, 1.7F, -1.25F, 2.5F, 1.2F, 2.5F).texOffs(7, 47).addBox(-0.9F, 2.9F, -0.9F, 1.8F, 1.6F, 1.8F).texOffs(16, 47).addBox(-0.85F, 4.5F, -0.85F, 1.7F, 1.6F, 1.1F),
				PartPose.offsetAndRotation(-1F, 4.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(55, 30).addBox(0F, -1F, -1F, 2F, 5.5F, 2F),
				PartPose.offsetAndRotation(2.7F, -7.6F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(105, 39).addBox(-0.95F, 0F, -0.95F, 1.9F, 2.9F, 1.9F).texOffs(65, 39).addBox(-1.25F, 1.7F, -1.25F, 2.5F, 1.2F, 2.5F).texOffs(25, 47).addBox(-0.9F, 2.9F, -0.9F, 1.8F, 1.6F, 1.8F).texOffs(34, 47).addBox(-0.85F, 4.5F, -0.85F, 1.7F, 1.6F, 1.1F),
				PartPose.offsetAndRotation(1F, 4.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(100, 30).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(0, 47).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 4.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(43, 47).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 4.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(45, 17).addBox(-3F, -7F, -3F, 6F, 5.4F, 6F).texOffs(26, 0).addBox(-3.5F, -6.5F, 2.4F, 7F, 13F, 1.2F).texOffs(0, 0).addBox(-3.9F, -6.5F, -1.5F, 1F, 10.5F, 4.6F).texOffs(13, 0).addBox(2.9F, -6.5F, -1.5F, 1F, 10.5F, 4.6F),
				PartPose.offsetAndRotation(0F, -9F, 0F, -0.05F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(64, 30).addBox(-2.6F, 0.04F, -4.65F, 5.2F, 1.6F, 4.6F).texOffs(52, 47).addBox(-0.8F, 0.8F, -5.3F, 1.6F, 1.4F, 1.2F),
				PartPose.offsetAndRotation(0F, -1.6F, 1.8F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(61, 47).addBox(-2.3F, 0F, -0.18F, 1.8F, 1.6F, 0.16F).texOffs(68, 47).addBox(0.5F, 0F, -0.18F, 1.8F, 1.6F, 0.16F),
				PartPose.offsetAndRotation(0F, -4.7F, -3F, 0F, 0F, 0F));
		PartDefinition p_nose = p_head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(39, 39).addBox(-0.6F, -0.6F, -3.4F, 1.2F, 1.2F, 3.6F).texOffs(82, 47).addBox(-0.5F, 0.4F, -3.4F, 1F, 1.4F, 0.9F),
				PartPose.offsetAndRotation(0F, -3.15F, -3F, 0.3F, 0F, 0F));
		PartDefinition p_hat = p_head.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(0, 17).addBox(-5.2F, -0.8F, -5.2F, 10.4F, 0.8F, 10.4F).texOffs(70, 17).addBox(-3.2F, -4.6F, -3.2F, 6.4F, 3.9F, 6.4F).texOffs(0, 30).addBox(-3.35F, -1.9F, -3.35F, 6.7F, 1F, 6.7F).texOffs(75, 47).addBox(-0.9F, -2.1F, -3.6F, 1.8F, 1.4F, 0.3F),
				PartPose.offsetAndRotation(0F, -6.6F, 0F, -0.14F, 0F, 0.1F));
		PartDefinition p_hat_tip = p_hat.addOrReplaceChild("hat_tip", CubeListBuilder.create().texOffs(29, 30).addBox(-2F, -3.4F, -2F, 4F, 3.6F, 4F),
				PartPose.offsetAndRotation(0F, -4.5F, 0.3F, -0.4F, 0F, 0.15F));
		PartDefinition p_hat_tip2 = p_hat_tip.addOrReplaceChild("hat_tip2", CubeListBuilder.create().texOffs(114, 39).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F),
				PartPose.offsetAndRotation(0F, -3.3F, 0.5F, -0.7F, 0F, 0.2F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer4() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, -14F, 0F, 0F, 0F, 0F));
		PartDefinition p_extra = p_body.addOrReplaceChild("extra", CubeListBuilder.create().texOffs(0, 0).addBox(-0.6F, -0.6F, -19F, 1.2F, 1.2F, 31F).texOffs(81, 138).addBox(-0.8F, -0.8F, -19.5F, 1.6F, 1.6F, 1.4F).texOffs(75, 131).addBox(-1.6F, -1.6F, 11F, 3.2F, 3.2F, 1.2F).texOffs(67, 0).addBox(-2.6F, -2.6F, 12F, 5.2F, 5.2F, 8F).texOffs(96, 0).addBox(-3.2F, -3.2F, 15F, 6.4F, 6.4F, 6F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0F, 0F, 0F));
		PartDefinition p_w0_root = p_extra.addOrReplaceChild("w0_root", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, -0.6F, -11F, 0F, 0F, 0F));
		PartDefinition p_w0_body = p_w0_root.addOrReplaceChild("w0_body", CubeListBuilder.create().texOffs(45, 62).addBox(-3.7F, -1.2F, -6F, 7.4F, 2.4F, 9F).texOffs(0, 34).addBox(-2.7F, -9F, -2F, 5.4F, 9F, 4F).texOffs(73, 100).addBox(-3.2F, -9.3F, -2.5F, 6.4F, 3.2F, 5F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0.12F, 0F, 0F));
		PartDefinition p_w0_rleg = p_w0_root.addOrReplaceChild("w0_rleg", CubeListBuilder.create().texOffs(25, 112).addBox(-1F, 0F, -1F, 2F, 7F, 2F).texOffs(109, 122).addBox(-1.3F, 6.5F, -2.4F, 2.6F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(-1.3F, -0.5F, -0.5F, -1.35F, 0.15F, 0F));
		PartDefinition p_w0_lleg = p_w0_root.addOrReplaceChild("w0_lleg", CubeListBuilder.create().texOffs(34, 112).addBox(-1F, 0F, -1F, 2F, 7F, 2F).texOffs(0, 131).addBox(-1.3F, 6.5F, -2.4F, 2.6F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(1.3F, -0.5F, -0.5F, -1.35F, -0.15F, 0F));
		PartDefinition p_w0_rarm = p_w0_body.addOrReplaceChild("w0_rarm", CubeListBuilder.create().texOffs(19, 100).addBox(-2F, -1F, -1F, 2F, 7.5F, 2F).texOffs(0, 138).addBox(-1.9F, 6.5F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(-2.7F, -7.6F, 0F, -1.1F, 0F, 0.15F));
		PartDefinition p_w0_larm = p_w0_body.addOrReplaceChild("w0_larm", CubeListBuilder.create().texOffs(28, 100).addBox(0F, -1F, -1F, 2F, 7.5F, 2F).texOffs(9, 138).addBox(0.1F, 6.5F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(2.7F, -7.6F, 0F, -1.1F, 0F, -0.15F));
		PartDefinition p_w0_head = p_w0_body.addOrReplaceChild("w0_head", CubeListBuilder.create().texOffs(35, 75).addBox(-3F, -7F, -3F, 6F, 5.4F, 6F).texOffs(90, 138).addBox(-0.8F, -1F, -3.5F, 1.6F, 1.4F, 1F).texOffs(87, 88).addBox(-3.5F, -6.5F, 2.4F, 7F, 9F, 1.2F).texOffs(63, 34).addBox(-3.9F, -6.5F, -1.5F, 1F, 8F, 4.6F).texOffs(76, 34).addBox(2.9F, -6.5F, -1.5F, 1F, 8F, 4.6F),
				PartPose.offsetAndRotation(0F, -9F, 0F, -0.05F, 0F, 0F));
		PartDefinition p_w0_nose = p_w0_head.addOrReplaceChild("w0_nose", CubeListBuilder.create().texOffs(88, 131).addBox(-0.6F, -0.6F, -3.4F, 1.2F, 1.2F, 3.6F).texOffs(7, 144).addBox(-0.5F, 0.4F, -3.4F, 1F, 1.4F, 0.9F),
				PartPose.offsetAndRotation(0F, -3.15F, -3F, 0.3F, 0F, 0F));
		PartDefinition p_w0_hat = p_w0_head.addOrReplaceChild("w0_hat", CubeListBuilder.create().texOffs(13, 48).addBox(-5.2F, -0.8F, -5.2F, 10.4F, 0.8F, 10.4F).texOffs(0, 88).addBox(-3.2F, -4.6F, -3.2F, 6.4F, 3.9F, 6.4F).texOffs(79, 112).addBox(-3.35F, -1.9F, -3.35F, 6.7F, 1F, 6.7F).texOffs(97, 138).addBox(-0.9F, -2.1F, -3.6F, 1.8F, 1.4F, 0.3F),
				PartPose.offsetAndRotation(0F, -6.6F, 0F, -0.14F, 0F, -0.1F));
		PartDefinition p_w0_hat_tip = p_w0_hat.addOrReplaceChild("w0_hat_tip", CubeListBuilder.create().texOffs(58, 122).addBox(-2F, -3.4F, -2F, 4F, 3.6F, 4F),
				PartPose.offsetAndRotation(0F, -4.5F, 0.3F, -0.4F, 0F, 0.15F));
		PartDefinition p_w0_hat_tip2 = p_w0_hat_tip.addOrReplaceChild("w0_hat_tip2", CubeListBuilder.create().texOffs(18, 138).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F),
				PartPose.offsetAndRotation(0F, -3.3F, 0.5F, -0.7F, 0F, 0.2F));
		PartDefinition p_w1_root = p_extra.addOrReplaceChild("w1_root", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, -0.6F, -3F, 0F, 0F, 0F));
		PartDefinition p_w1_body = p_w1_root.addOrReplaceChild("w1_body", CubeListBuilder.create().texOffs(80, 62).addBox(-3.7F, -1.2F, -6F, 7.4F, 2.4F, 9F).texOffs(21, 34).addBox(-2.7F, -9F, -2F, 5.4F, 9F, 4F).texOffs(98, 100).addBox(-3.2F, -9.3F, -2.5F, 6.4F, 3.2F, 5F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0.12F, 0F, 0F));
		PartDefinition p_w1_rleg = p_w1_root.addOrReplaceChild("w1_rleg", CubeListBuilder.create().texOffs(43, 112).addBox(-1F, 0F, -1F, 2F, 7F, 2F).texOffs(15, 131).addBox(-1.3F, 6.5F, -2.4F, 2.6F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(-1.3F, -0.5F, -0.5F, -1.35F, 0.15F, 0F));
		PartDefinition p_w1_lleg = p_w1_root.addOrReplaceChild("w1_lleg", CubeListBuilder.create().texOffs(52, 112).addBox(-1F, 0F, -1F, 2F, 7F, 2F).texOffs(30, 131).addBox(-1.3F, 6.5F, -2.4F, 2.6F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(1.3F, -0.5F, -0.5F, -1.35F, -0.15F, 0F));
		PartDefinition p_w1_rarm = p_w1_body.addOrReplaceChild("w1_rarm", CubeListBuilder.create().texOffs(37, 100).addBox(-2F, -1F, -1F, 2F, 7.5F, 2F).texOffs(27, 138).addBox(-1.9F, 6.5F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(-2.7F, -7.6F, 0F, -1.1F, 0F, 0.15F));
		PartDefinition p_w1_larm = p_w1_body.addOrReplaceChild("w1_larm", CubeListBuilder.create().texOffs(46, 100).addBox(0F, -1F, -1F, 2F, 7.5F, 2F).texOffs(36, 138).addBox(0.1F, 6.5F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(2.7F, -7.6F, 0F, -1.1F, 0F, -0.15F));
		PartDefinition p_w1_head = p_w1_body.addOrReplaceChild("w1_head", CubeListBuilder.create().texOffs(60, 75).addBox(-3F, -7F, -3F, 6F, 5.4F, 6F).texOffs(104, 138).addBox(-0.8F, -1F, -3.5F, 1.6F, 1.4F, 1F).texOffs(106, 88).addBox(-3.5F, -6.5F, 2.4F, 7F, 9F, 1.2F).texOffs(89, 34).addBox(-3.9F, -6.5F, -1.5F, 1F, 8F, 4.6F).texOffs(102, 34).addBox(2.9F, -6.5F, -1.5F, 1F, 8F, 4.6F),
				PartPose.offsetAndRotation(0F, -9F, 0F, -0.05F, 0F, 0F));
		PartDefinition p_w1_nose = p_w1_head.addOrReplaceChild("w1_nose", CubeListBuilder.create().texOffs(101, 131).addBox(-0.6F, -0.6F, -3.4F, 1.2F, 1.2F, 3.6F).texOffs(12, 144).addBox(-0.5F, 0.4F, -3.4F, 1F, 1.4F, 0.9F),
				PartPose.offsetAndRotation(0F, -3.15F, -3F, 0.3F, 0F, 0F));
		PartDefinition p_w1_hat = p_w1_head.addOrReplaceChild("w1_hat", CubeListBuilder.create().texOffs(58, 48).addBox(-5.2F, -0.8F, -5.2F, 10.4F, 0.8F, 10.4F).texOffs(29, 88).addBox(-3.2F, -4.6F, -3.2F, 6.4F, 3.9F, 6.4F).texOffs(0, 122).addBox(-3.35F, -1.9F, -3.35F, 6.7F, 1F, 6.7F).texOffs(111, 138).addBox(-0.9F, -2.1F, -3.6F, 1.8F, 1.4F, 0.3F),
				PartPose.offsetAndRotation(0F, -6.6F, 0F, -0.14F, 0F, -0.1F));
		PartDefinition p_w1_hat_tip = p_w1_hat.addOrReplaceChild("w1_hat_tip", CubeListBuilder.create().texOffs(75, 122).addBox(-2F, -3.4F, -2F, 4F, 3.6F, 4F),
				PartPose.offsetAndRotation(0F, -4.5F, 0.3F, -0.4F, 0F, 0.15F));
		PartDefinition p_w1_hat_tip2 = p_w1_hat_tip.addOrReplaceChild("w1_hat_tip2", CubeListBuilder.create().texOffs(45, 138).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F),
				PartPose.offsetAndRotation(0F, -3.3F, 0.5F, -0.7F, 0F, 0.2F));
		PartDefinition p_w2_root = p_extra.addOrReplaceChild("w2_root", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, -0.6F, 5F, 0F, 0F, 0F));
		PartDefinition p_w2_body = p_w2_root.addOrReplaceChild("w2_body", CubeListBuilder.create().texOffs(0, 75).addBox(-3.7F, -1.2F, -6F, 7.4F, 2.4F, 9F).texOffs(42, 34).addBox(-2.7F, -9F, -2F, 5.4F, 9F, 4F).texOffs(0, 112).addBox(-3.2F, -9.3F, -2.5F, 6.4F, 3.2F, 5F),
				PartPose.offsetAndRotation(0F, 0F, 0F, 0.12F, 0F, 0F));
		PartDefinition p_w2_rleg = p_w2_root.addOrReplaceChild("w2_rleg", CubeListBuilder.create().texOffs(61, 112).addBox(-1F, 0F, -1F, 2F, 7F, 2F).texOffs(45, 131).addBox(-1.3F, 6.5F, -2.4F, 2.6F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(-1.3F, -0.5F, -0.5F, -1.35F, 0.15F, 0F));
		PartDefinition p_w2_lleg = p_w2_root.addOrReplaceChild("w2_lleg", CubeListBuilder.create().texOffs(70, 112).addBox(-1F, 0F, -1F, 2F, 7F, 2F).texOffs(60, 131).addBox(-1.3F, 6.5F, -2.4F, 2.6F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(1.3F, -0.5F, -0.5F, -1.35F, -0.15F, 0F));
		PartDefinition p_w2_rarm = p_w2_body.addOrReplaceChild("w2_rarm", CubeListBuilder.create().texOffs(55, 100).addBox(-2F, -1F, -1F, 2F, 7.5F, 2F).texOffs(54, 138).addBox(-1.9F, 6.5F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(-2.7F, -7.6F, 0F, -1.1F, 0F, 0.15F));
		PartDefinition p_w2_larm = p_w2_body.addOrReplaceChild("w2_larm", CubeListBuilder.create().texOffs(64, 100).addBox(0F, -1F, -1F, 2F, 7.5F, 2F).texOffs(63, 138).addBox(0.1F, 6.5F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(2.7F, -7.6F, 0F, -1.1F, 0F, -0.15F));
		PartDefinition p_w2_head = p_w2_body.addOrReplaceChild("w2_head", CubeListBuilder.create().texOffs(85, 75).addBox(-3F, -7F, -3F, 6F, 5.4F, 6F).texOffs(118, 138).addBox(-0.8F, -1F, -3.5F, 1.6F, 1.4F, 1F).texOffs(0, 100).addBox(-3.5F, -6.5F, 2.4F, 7F, 9F, 1.2F).texOffs(115, 34).addBox(-3.9F, -6.5F, -1.5F, 1F, 8F, 4.6F).texOffs(0, 48).addBox(2.9F, -6.5F, -1.5F, 1F, 8F, 4.6F),
				PartPose.offsetAndRotation(0F, -9F, 0F, -0.05F, 0F, 0F));
		PartDefinition p_w2_nose = p_w2_head.addOrReplaceChild("w2_nose", CubeListBuilder.create().texOffs(114, 131).addBox(-0.6F, -0.6F, -3.4F, 1.2F, 1.2F, 3.6F).texOffs(17, 144).addBox(-0.5F, 0.4F, -3.4F, 1F, 1.4F, 0.9F),
				PartPose.offsetAndRotation(0F, -3.15F, -3F, 0.3F, 0F, 0F));
		PartDefinition p_w2_hat = p_w2_head.addOrReplaceChild("w2_hat", CubeListBuilder.create().texOffs(0, 62).addBox(-5.2F, -0.8F, -5.2F, 10.4F, 0.8F, 10.4F).texOffs(58, 88).addBox(-3.2F, -4.6F, -3.2F, 6.4F, 3.9F, 6.4F).texOffs(29, 122).addBox(-3.35F, -1.9F, -3.35F, 6.7F, 1F, 6.7F).texOffs(0, 144).addBox(-0.9F, -2.1F, -3.6F, 1.8F, 1.4F, 0.3F),
				PartPose.offsetAndRotation(0F, -6.6F, 0F, -0.14F, 0F, -0.1F));
		PartDefinition p_w2_hat_tip = p_w2_hat.addOrReplaceChild("w2_hat_tip", CubeListBuilder.create().texOffs(92, 122).addBox(-2F, -3.4F, -2F, 4F, 3.6F, 4F),
				PartPose.offsetAndRotation(0F, -4.5F, 0.3F, -0.4F, 0F, 0.15F));
		PartDefinition p_w2_hat_tip2 = p_w2_hat_tip.addOrReplaceChild("w2_hat_tip2", CubeListBuilder.create().texOffs(72, 138).addBox(-1F, -2.8F, -1F, 2F, 3F, 2F),
				PartPose.offsetAndRotation(0F, -3.3F, 0.5F, -0.7F, 0F, 0.2F));
		return LayerDefinition.create(mesh, 128, 192);
	}

	public static LayerDefinition createBodyLayer5() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4F, -8F, -3F, 8F, 8F, 6F).texOffs(26, 15).addBox(-3.7F, -1.2F, -2.8F, 7.4F, 1.8F, 5.6F).texOffs(55, 15).addBox(-3F, -6F, -4.2F, 6F, 5.5F, 1.2F),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(89, 0).addBox(-1.6F, -0.5F, -1.6F, 3.2F, 4.5F, 3.2F),
				PartPose.offsetAndRotation(-2F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(17, 25).addBox(-1.4F, 0F, -1.4F, 2.8F, 2.4F, 2.8F).texOffs(111, 15).addBox(-1.6F, 2.4F, -2F, 3.2F, 1.6F, 3.6F),
				PartPose.offsetAndRotation(0F, 4F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(106, 0).addBox(-1.6F, -0.5F, -1.6F, 3.2F, 4.5F, 3.2F),
				PartPose.offsetAndRotation(2F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(30, 25).addBox(-1.4F, 0F, -1.4F, 2.8F, 2.4F, 2.8F).texOffs(0, 25).addBox(-1.6F, 2.4F, -2F, 3.2F, 1.6F, 3.6F),
				PartPose.offsetAndRotation(0F, 4F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(0, 15).addBox(-2.6F, -1F, -1.3F, 2.6F, 6F, 2.6F),
				PartPose.offsetAndRotation(-4F, -6.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(72, 15).addBox(-1.25F, 0F, -1.25F, 2.5F, 3.4F, 2.5F).texOffs(43, 25).addBox(-1.2F, 3.4F, -1.2F, 2.4F, 1.6F, 2.4F).texOffs(27, 32).addBox(-1.15F, 5F, -1.15F, 2.3F, 0.6F, 1.3F),
				PartPose.offsetAndRotation(-1.3F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(13, 15).addBox(0F, -1F, -1.3F, 2.6F, 6F, 2.6F),
				PartPose.offsetAndRotation(4F, -6.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(85, 15).addBox(-1.25F, 0F, -1.25F, 2.5F, 3.4F, 2.5F).texOffs(56, 25).addBox(-1.2F, 3.4F, -1.2F, 2.4F, 1.6F, 2.4F).texOffs(38, 32).addBox(-1.15F, 5F, -1.15F, 2.3F, 0.6F, 1.3F),
				PartPose.offsetAndRotation(1.3F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(98, 15).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(98, 25).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(116, 25).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(29, 0).addBox(-4F, -8F, -3.5F, 8F, 5.4F, 7F),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(60, 0).addBox(-3.6F, 0.04F, -5.45F, 7.2F, 2.6F, 5.4F),
				PartPose.offsetAndRotation(0F, -2.6F, 2.1F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(105, 25).addBox(-1.785F, 0F, -0.18F, 3.57F, 2.89F, 0.16F),
				PartPose.offsetAndRotation(0F, -6.745F, -3.5F, 0F, 0F, 0F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(80, 25).addBox(-0.8F, -2.2F, -0.8F, 1.6F, 2.2F, 1.6F).texOffs(67, 32).addBox(-0.4F, -3.2F, -0.4F, 0.8F, 1F, 0.8F),
				PartPose.offsetAndRotation(-2.8F, -7.5F, -0.5F, 0.3F, 0F, -0.3F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(89, 25).addBox(-0.8F, -2.2F, -0.8F, 1.6F, 2.2F, 1.6F).texOffs(72, 32).addBox(-0.4F, -3.2F, -0.4F, 0.8F, 1F, 0.8F),
				PartPose.offsetAndRotation(2.8F, -7.5F, -0.5F, 0.3F, 0F, 0.3F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(49, 32).addBox(-2.6F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(77, 32).addBox(-3.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(-4F, -4.4F, 0.5F, 0F, 0.3F, -0.35F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(58, 32).addBox(0F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(82, 32).addBox(2.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(4F, -4.4F, 0.5F, 0F, -0.3F, 0.35F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(0, 32).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 2.5333F),
				PartPose.offsetAndRotation(0F, -1.5F, 3F, 0.7F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(9, 32).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 2.5333F),
				PartPose.offsetAndRotation(0F, 0F, 2.3333F, -0.3F, 0F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(18, 32).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 2.5333F).texOffs(69, 25).addBox(-1F, -1F, 2.0333F, 2F, 2F, 2.2F),
				PartPose.offsetAndRotation(0F, 0F, 2.3333F, -0.3F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer6() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(27, 0).addBox(-3F, -5F, -2.5F, 6F, 5F, 5F).texOffs(75, 0).addBox(-2.7F, -1.2F, -2.3F, 5.4F, 1.8F, 4.6F).texOffs(31, 12).addBox(-2F, -3F, -3.7F, 4F, 2.5F, 1.2F),
				PartPose.offsetAndRotation(0F, -5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(111, 0).addBox(-1.2F, -0.5F, -1.2F, 2.4F, 3F, 2.4F),
				PartPose.offsetAndRotation(-1.5F, -5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(63, 19).addBox(-1F, 0F, -1F, 2F, 0.9F, 2F).texOffs(44, 12).addBox(-1.2F, 0.9F, -1.6F, 2.4F, 1.6F, 2.8F),
				PartPose.offsetAndRotation(0F, 2.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 12).addBox(-1.2F, -0.5F, -1.2F, 2.4F, 3F, 2.4F),
				PartPose.offsetAndRotation(1.5F, -5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(72, 19).addBox(-1F, 0F, -1F, 2F, 0.9F, 2F).texOffs(57, 12).addBox(-1.2F, 0.9F, -1.6F, 2.4F, 1.6F, 2.8F),
				PartPose.offsetAndRotation(0F, 2.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(13, 12).addBox(-2F, -1F, -1F, 2F, 3.75F, 2F),
				PartPose.offsetAndRotation(-3F, -3.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(0, 19).addBox(-0.95F, 0F, -0.95F, 1.9F, 1.15F, 1.9F).texOffs(9, 19).addBox(-0.9F, 1.15F, -0.9F, 1.8F, 1.6F, 1.8F).texOffs(116, 19).addBox(-0.85F, 2.75F, -0.85F, 1.7F, 0.6F, 1F),
				PartPose.offsetAndRotation(-1F, 2.75F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(22, 12).addBox(0F, -1F, -1F, 2F, 3.75F, 2F),
				PartPose.offsetAndRotation(3F, -3.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(18, 19).addBox(-0.95F, 0F, -0.95F, 1.9F, 1.15F, 1.9F).texOffs(27, 19).addBox(-0.9F, 1.15F, -0.9F, 1.8F, 1.6F, 1.8F).texOffs(0, 24).addBox(-0.85F, 2.75F, -0.85F, 1.7F, 0.6F, 1F),
				PartPose.offsetAndRotation(1F, 2.75F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(98, 0).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(94, 12).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 2.75F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(36, 19).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 2.75F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3.5F, -6.5F, -3F, 7F, 4.9F, 6F).texOffs(70, 12).addBox(-1.7F, -3.5F, -4.6F, 3.4F, 2.2F, 1.6F),
				PartPose.offsetAndRotation(0F, -5F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(50, 0).addBox(-3.1F, 0.04F, -4.65F, 6.2F, 1.6F, 4.6F),
				PartPose.offsetAndRotation(0F, -1.6F, 1.8F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(81, 19).addBox(-2.2875F, 0F, -0.18F, 1.575F, 1.275F, 0.16F).texOffs(88, 19).addBox(0.7125F, 0F, -0.18F, 1.575F, 1.275F, 0.16F),
				PartPose.offsetAndRotation(0F, -5.1375F, -3F, 0F, 0F, 0F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(45, 19).addBox(-0.6F, -1.2F, -0.6F, 1.2F, 1.2F, 1.2F),
				PartPose.offsetAndRotation(-2.2F, -6.5F, -0.5F, 0.2F, 0F, -0.35F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(54, 19).addBox(-0.6F, -1.2F, -0.6F, 1.2F, 1.2F, 1.2F),
				PartPose.offsetAndRotation(2.2F, -6.5F, -0.5F, 0.2F, 0F, 0.35F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(101, 12).addBox(-1.2F, -0.2F, -1.6F, 2.4F, 0.6F, 3F),
				PartPose.offsetAndRotation(-3F, -5.5F, -0.5F, -0.5F, 0F, -0.9F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(114, 12).addBox(-1.2F, -0.2F, -1.6F, 2.4F, 0.6F, 3F),
				PartPose.offsetAndRotation(3F, -5.5F, -0.5F, -0.5F, 0F, 0.9F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(95, 19).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 1.8667F),
				PartPose.offsetAndRotation(0F, -1.5F, 2.5F, 0.5F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(102, 19).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 1.8667F),
				PartPose.offsetAndRotation(0F, 0F, 1.6667F, 0F, 0.9F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(109, 19).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 1.8667F).texOffs(83, 12).addBox(-1F, -1F, 1.3667F, 2F, 2F, 2.2F),
				PartPose.offsetAndRotation(0F, 0F, 1.6667F, 0F, 1.1F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer7() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -9F, -4F, 10F, 9F, 8F).texOffs(68, 0).addBox(-4.7F, -1.2F, -3.8F, 9.4F, 1.8F, 7.6F).texOffs(105, 0).addBox(-4F, -7F, -5.2F, 8F, 6.5F, 1.2F).texOffs(102, 18).addBox(-3.5F, -8.5F, -5.35F, 7F, 5F, 0.15F),
				PartPose.offsetAndRotation(0F, -6F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(29, 18).addBox(-1.8F, -0.5F, -1.8F, 3.6F, 3.5F, 3.6F),
				PartPose.offsetAndRotation(-2.5F, -6F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(0, 27).addBox(-1.6F, 0F, -1.6F, 3.2F, 1.4F, 3.2F).texOffs(17, 27).addBox(-1.8F, 1.4F, -2.2F, 3.6F, 1.6F, 4F),
				PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(46, 18).addBox(-1.8F, -0.5F, -1.8F, 3.6F, 3.5F, 3.6F),
				PartPose.offsetAndRotation(2.5F, -6F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(34, 27).addBox(-1.6F, 0F, -1.6F, 3.2F, 1.4F, 3.2F).texOffs(51, 27).addBox(-1.8F, 1.4F, -2.2F, 3.6F, 1.6F, 4F),
				PartPose.offsetAndRotation(0F, 3F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(63, 18).addBox(-3F, -1F, -1.5F, 3F, 5F, 3F),
				PartPose.offsetAndRotation(-5F, -7.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(68, 27).addBox(-1.45F, 0F, -1.45F, 2.9F, 2.4F, 2.9F).texOffs(109, 27).addBox(-1.4F, 2.4F, -1.4F, 2.8F, 1.6F, 2.8F).texOffs(111, 34).addBox(-1.35F, 4F, -1.35F, 2.7F, 0.6F, 1.5F),
				PartPose.offsetAndRotation(-1.5F, 4F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(76, 18).addBox(0F, -1F, -1.5F, 3F, 5F, 3F),
				PartPose.offsetAndRotation(5F, -7.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(81, 27).addBox(-1.45F, 0F, -1.45F, 2.9F, 2.4F, 2.9F).texOffs(0, 34).addBox(-1.4F, 2.4F, -1.4F, 2.8F, 1.6F, 2.8F).texOffs(0, 40).addBox(-1.35F, 4F, -1.35F, 2.7F, 0.6F, 1.5F),
				PartPose.offsetAndRotation(1.5F, 4F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(89, 18).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(24, 34).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 4F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(57, 34).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 4F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(37, 0).addBox(-4F, -7F, -3.5F, 8F, 5F, 7F).texOffs(94, 27).addBox(-2.1F, -4.7F, -5.5F, 4.2F, 3F, 2F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 18).addBox(-3.6F, 0.04F, -5.45F, 7.2F, 2F, 5.4F),
				PartPose.offsetAndRotation(0F, -2F, 2.1F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(11, 40).addBox(-2.54F, 0F, -0.18F, 1.68F, 1.36F, 0.16F).texOffs(18, 40).addBox(0.86F, 0F, -0.18F, 1.68F, 1.36F, 0.16F),
				PartPose.offsetAndRotation(0F, -5.58F, -3.5F, 0F, 0F, 0F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(66, 34).addBox(-0.6F, -1.5F, -0.6F, 1.2F, 1.5F, 1.2F),
				PartPose.offsetAndRotation(-2.7F, -7F, -0.5F, 0.2F, 0F, -0.35F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(75, 34).addBox(-0.6F, -1.5F, -0.6F, 1.2F, 1.5F, 1.2F),
				PartPose.offsetAndRotation(2.7F, -7F, -0.5F, 0.2F, 0F, 0.35F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(31, 34).addBox(-1.2F, -0.2F, -1.6F, 2.4F, 0.6F, 3F),
				PartPose.offsetAndRotation(-3.5F, -6F, -0.5F, -0.5F, 0F, -0.9F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(44, 34).addBox(-1.2F, -0.2F, -1.6F, 2.4F, 0.6F, 3F),
				PartPose.offsetAndRotation(3.5F, -6F, -0.5F, -0.5F, 0F, 0.9F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(84, 34).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 2.2F),
				PartPose.offsetAndRotation(0F, -1.5F, 4F, 0.5F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(93, 34).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 2.2F),
				PartPose.offsetAndRotation(0F, 0F, 2F, 0F, 0.9F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(102, 34).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 2.2F).texOffs(13, 34).addBox(-1F, -1F, 1.7F, 2F, 2F, 2.2F),
				PartPose.offsetAndRotation(0F, 0F, 2F, 0F, 1.1F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer8() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -8F, -2F, 6F, 8F, 4F).texOffs(36, 13).addBox(-2.7F, -1.2F, -1.8F, 5.4F, 1.8F, 3.6F).texOffs(107, 21).addBox(-0.5F, -7F, 1.8F, 1F, 1F, 1.2F).texOffs(114, 21).addBox(-0.5F, -4.7F, 1.8F, 1F, 1F, 1.2F).texOffs(121, 21).addBox(-0.5F, -2.4F, 1.8F, 1F, 1F, 1.2F),
				PartPose.offsetAndRotation(0F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(46, 0).addBox(-1.25F, -0.5F, -1.25F, 2.5F, 6.5F, 2.5F),
				PartPose.offsetAndRotation(-1.5F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(90, 0).addBox(-1.05F, 0F, -1.05F, 2.1F, 4.4F, 2.1F).texOffs(75, 13).addBox(-1.25F, 4.4F, -1.65F, 2.5F, 1.6F, 2.9F),
				PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(59, 0).addBox(-1.25F, -0.5F, -1.25F, 2.5F, 6.5F, 2.5F),
				PartPose.offsetAndRotation(1.5F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(103, 0).addBox(-1.05F, 0F, -1.05F, 2.1F, 4.4F, 2.1F).texOffs(88, 13).addBox(-1.25F, 4.4F, -1.65F, 2.5F, 1.6F, 2.9F),
				PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(72, 0).addBox(-2F, -1F, -1F, 2F, 6.5F, 2F),
				PartPose.offsetAndRotation(-3F, -6.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(57, 13).addBox(-0.95F, 0F, -0.95F, 1.9F, 3.9F, 1.9F).texOffs(36, 21).addBox(-0.9F, 3.9F, -0.9F, 1.8F, 1.6F, 1.8F).texOffs(14, 27).addBox(-0.85F, 5.5F, -0.85F, 1.7F, 0.6F, 1F),
				PartPose.offsetAndRotation(-1F, 5.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(81, 0).addBox(0F, -1F, -1F, 2F, 6.5F, 2F),
				PartPose.offsetAndRotation(3F, -6.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(66, 13).addBox(-0.95F, 0F, -0.95F, 1.9F, 3.9F, 1.9F).texOffs(45, 21).addBox(-0.9F, 3.9F, -0.9F, 1.8F, 1.6F, 1.8F).texOffs(21, 27).addBox(-0.85F, 5.5F, -0.85F, 1.7F, 0.6F, 1F),
				PartPose.offsetAndRotation(1F, 5.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(23, 13).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(29, 21).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 5.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(54, 21).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 5.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(21, 0).addBox(-3F, -7F, -3F, 6F, 5F, 6F),
				PartPose.offsetAndRotation(0F, -8F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 13).addBox(-2.6F, 0.04F, -4.65F, 5.2F, 2F, 4.6F).texOffs(63, 21).addBox(-0.8F, 1.8F, -4.5F, 1.6F, 3F, 1F),
				PartPose.offsetAndRotation(0F, -2F, 1.8F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 27).addBox(-2.0925F, 0F, -0.18F, 1.785F, 1.445F, 0.16F).texOffs(7, 27).addBox(0.3075F, 0F, -0.18F, 1.785F, 1.445F, 0.16F),
				PartPose.offsetAndRotation(0F, -5.0225F, -3F, 0F, 0F, 0F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(11, 21).addBox(-0.7F, -2.75F, -0.7F, 1.4F, 2.75F, 1.4F),
				PartPose.offsetAndRotation(-1.8F, -6.5F, 0F, -0.3F, 0F, -0.25F));
		PartDefinition p_horn2_r = p_horn_r.addOrReplaceChild("horn2_r", CubeListBuilder.create().texOffs(70, 21).addBox(-0.45F, -2.5F, -0.45F, 0.9F, 2.5F, 0.9F),
				PartPose.offsetAndRotation(0F, -2.75F, 0F, -0.6F, 0F, 0.2F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(20, 21).addBox(-0.7F, -2.75F, -0.7F, 1.4F, 2.75F, 1.4F),
				PartPose.offsetAndRotation(1.8F, -6.5F, 0F, -0.3F, 0F, 0.25F));
		PartDefinition p_horn2_l = p_horn_l.addOrReplaceChild("horn2_l", CubeListBuilder.create().texOffs(75, 21).addBox(-0.45F, -2.5F, -0.45F, 0.9F, 2.5F, 0.9F),
				PartPose.offsetAndRotation(0F, -2.75F, 0F, -0.6F, 0F, -0.2F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(80, 21).addBox(-2.6F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(28, 27).addBox(-3.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(-3F, -3.85F, 0.5F, 0F, 0.3F, -0.35F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(89, 21).addBox(0F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(33, 27).addBox(2.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(3F, -3.85F, 0.5F, 0F, -0.3F, 0.35F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(101, 13).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 3.8667F),
				PartPose.offsetAndRotation(0F, -1.5F, 2F, 0.9F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(112, 13).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 3.8667F),
				PartPose.offsetAndRotation(0F, 0F, 3.6667F, -0.5F, 0F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(0, 21).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 3.8667F),
				PartPose.offsetAndRotation(0F, 0F, 3.6667F, -0.4F, 0F, 0F));
		PartDefinition p_tail_tip = p_tail3.addOrReplaceChild("tail_tip", CubeListBuilder.create().texOffs(98, 21).addBox(-1F, -0.3F, -1F, 2F, 0.6F, 2F),
				PartPose.offsetAndRotation(0F, 0F, 4.2667F, 0F, 0.785F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer9() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(33, 0).addBox(-4F, -9F, -3F, 8F, 9F, 6F).texOffs(87, 19).addBox(-3.7F, -1.2F, -2.8F, 7.4F, 1.8F, 5.6F).texOffs(0, 0).addBox(-4.5F, -9.3F, -3.5F, 9F, 10.6F, 7F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(27, 19).addBox(-1.6F, -0.5F, -1.6F, 3.2F, 5F, 3.2F),
				PartPose.offsetAndRotation(-2F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(90, 29).addBox(-1.4F, 0F, -1.4F, 2.8F, 2.9F, 2.8F).texOffs(39, 29).addBox(-1.6F, 2.9F, -2F, 3.2F, 1.6F, 3.6F),
				PartPose.offsetAndRotation(0F, 4.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(44, 19).addBox(-1.6F, -0.5F, -1.6F, 3.2F, 5F, 3.2F),
				PartPose.offsetAndRotation(2F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(103, 29).addBox(-1.4F, 0F, -1.4F, 2.8F, 2.9F, 2.8F).texOffs(56, 29).addBox(-1.6F, 2.9F, -2F, 3.2F, 1.6F, 3.6F),
				PartPose.offsetAndRotation(0F, 4.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(61, 19).addBox(-2.6F, -1F, -1.3F, 2.6F, 6F, 2.6F),
				PartPose.offsetAndRotation(-4F, -7.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(0, 29).addBox(-1.25F, 0F, -1.25F, 2.5F, 3.4F, 2.5F).texOffs(0, 37).addBox(-1.2F, 3.4F, -1.2F, 2.4F, 1.6F, 2.4F).texOffs(9, 43).addBox(-1.15F, 5F, -1.15F, 2.3F, 0.6F, 1.3F),
				PartPose.offsetAndRotation(-1.3F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(74, 19).addBox(0F, -1F, -1.3F, 2.6F, 6F, 2.6F),
				PartPose.offsetAndRotation(4F, -7.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(13, 29).addBox(-1.25F, 0F, -1.25F, 2.5F, 3.4F, 2.5F).texOffs(13, 37).addBox(-1.2F, 3.4F, -1.2F, 2.4F, 1.6F, 2.4F).texOffs(20, 43).addBox(-1.15F, 5F, -1.15F, 2.3F, 0.6F, 1.3F),
				PartPose.offsetAndRotation(1.3F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(26, 29).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(73, 37).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(80, 37).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(62, 0).addBox(-3.5F, -7.5F, -3.5F, 7F, 5F, 7F).texOffs(63, 43).addBox(-3.7F, -6.1F, -4F, 7.4F, 0.9F, 0.6F).texOffs(91, 0).addBox(-3.9F, -8.1F, -2.5F, 7.8F, 3F, 6.6F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 19).addBox(-3.1F, 0.04F, -5.45F, 6.2F, 2.5F, 5.4F).texOffs(73, 29).addBox(-2.7F, 1.9F, -5.5F, 5.4F, 3.5F, 1.6F),
				PartPose.offsetAndRotation(0F, -2.5F, 2.1F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(49, 43).addBox(-2.34F, 0F, -0.18F, 1.68F, 1.36F, 0.16F).texOffs(56, 43).addBox(0.66F, 0F, -0.18F, 1.68F, 1.36F, 0.16F),
				PartPose.offsetAndRotation(0F, -5.28F, -3.5F, 0F, 0F, 0F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(37, 37).addBox(-0.9F, -2.2F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(-3F, -6.5F, 0.5F, 0F, 0F, -1.2F));
		PartDefinition p_horn2_r = p_horn_r.addOrReplaceChild("horn2_r", CubeListBuilder.create().texOffs(46, 37).addBox(-0.8F, -2.2F, -0.8F, 1.6F, 2.2F, 1.6F),
				PartPose.offsetAndRotation(0F, -2.2F, 0F, 0F, 0F, -1.4F));
		PartDefinition p_horn3_r = p_horn2_r.addOrReplaceChild("horn3_r", CubeListBuilder.create().texOffs(89, 37).addBox(-0.6F, -1.76F, -0.6F, 1.2F, 1.76F, 1.2F),
				PartPose.offsetAndRotation(0F, -2.2F, 0F, 0.4F, 0F, -1.3F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(55, 37).addBox(-0.9F, -2.2F, -0.9F, 1.8F, 2.2F, 1.8F),
				PartPose.offsetAndRotation(3F, -6.5F, 0.5F, 0F, 0F, 1.2F));
		PartDefinition p_horn2_l = p_horn_l.addOrReplaceChild("horn2_l", CubeListBuilder.create().texOffs(64, 37).addBox(-0.8F, -2.2F, -0.8F, 1.6F, 2.2F, 1.6F),
				PartPose.offsetAndRotation(0F, -2.2F, 0F, 0F, 0F, 1.4F));
		PartDefinition p_horn3_l = p_horn2_l.addOrReplaceChild("horn3_l", CubeListBuilder.create().texOffs(98, 37).addBox(-0.6F, -1.76F, -0.6F, 1.2F, 1.76F, 1.2F),
				PartPose.offsetAndRotation(0F, -2.2F, 0F, 0.4F, 0F, 1.3F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(31, 43).addBox(-2.6F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(82, 43).addBox(-3.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(-3.5F, -4.125F, 0.5F, 0F, 0.3F, -0.35F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(40, 43).addBox(0F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(87, 43).addBox(2.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(3.5F, -4.125F, 0.5F, 0F, -0.3F, 0.35F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(107, 37).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 2.8667F),
				PartPose.offsetAndRotation(0F, -1.5F, 3F, 0.7F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(116, 37).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 2.8667F),
				PartPose.offsetAndRotation(0F, 0F, 2.6667F, -0.3F, 0F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(0, 43).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 2.8667F).texOffs(26, 37).addBox(-1F, -1F, 2.3667F, 2F, 2F, 2.2F),
				PartPose.offsetAndRotation(0F, 0F, 2.6667F, -0.3F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer10() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-4.75F, -10F, -3F, 9.5F, 10F, 6F).texOffs(0, 29).addBox(-3.95F, -7F, -4.4F, 7.9F, 6.5F, 1.4F).texOffs(87, 0).addBox(-3.75F, -5.8F, -4.6F, 7.5F, 10.5F, 0.2F).texOffs(21, 17).addBox(-4.9F, -3.3F, -4.55F, 9.8F, 1.6F, 7.7F).texOffs(90, 39).addBox(2.75F, -2F, -4.8F, 1.4F, 4.5F, 0.3F).texOffs(66, 0).addBox(2.15F, -10.4F, -3.5F, 2.4F, 6.5F, 7F),
				PartPose.offsetAndRotation(0F, -10F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(106, 0).addBox(-2.3F, -0.5F, -2.3F, 4.6F, 5.5F, 4.6F),
				PartPose.offsetAndRotation(-2.3F, -10F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(73, 29).addBox(-1.6F, 0F, -1.6F, 3.2F, 3.4F, 3.2F).texOffs(107, 29).addBox(-1.9F, 2F, -1.9F, 3.8F, 3F, 3.8F).texOffs(65, 47).addBox(-1.9F, 3.72F, -3.4F, 3.8F, 1.28F, 1.5F),
				PartPose.offsetAndRotation(0F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 17).addBox(-2.3F, -0.5F, -2.3F, 4.6F, 5.5F, 4.6F),
				PartPose.offsetAndRotation(2.3F, -10F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(90, 29).addBox(-1.6F, 0F, -1.6F, 3.2F, 3.4F, 3.2F).texOffs(0, 39).addBox(-1.9F, 2F, -1.9F, 3.8F, 3F, 3.8F).texOffs(78, 47).addBox(-1.9F, 3.72F, -3.4F, 3.8F, 1.28F, 1.5F),
				PartPose.offsetAndRotation(0F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(21, 29).addBox(-3F, -1F, -1.5F, 3F, 6F, 3F),
				PartPose.offsetAndRotation(-4.75F, -8.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(17, 39).addBox(-1.45F, 0F, -1.45F, 2.9F, 3.4F, 2.9F).texOffs(56, 39).addBox(-1.75F, 2.2F, -1.75F, 3.5F, 1.2F, 3.5F).texOffs(112, 39).addBox(-1.4F, 3.4F, -1.4F, 2.8F, 1.6F, 2.8F),
				PartPose.offsetAndRotation(-1.5F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(34, 29).addBox(0F, -1F, -1.5F, 3F, 6F, 3F),
				PartPose.offsetAndRotation(4.75F, -8.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(30, 39).addBox(-1.45F, 0F, -1.45F, 2.9F, 3.4F, 2.9F).texOffs(73, 39).addBox(-1.75F, 2.2F, -1.75F, 3.5F, 1.2F, 3.5F).texOffs(0, 47).addBox(-1.4F, 3.4F, -1.4F, 2.8F, 1.6F, 2.8F),
				PartPose.offsetAndRotation(1.5F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(43, 39).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(35, 47).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(91, 47).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(33, 0).addBox(-4F, -8F, -4F, 8F, 5.6F, 8F).texOffs(47, 29).addBox(-4.5F, -4.6F, -3F, 0.6F, 3.6F, 4.6F).texOffs(60, 29).addBox(3.9F, -4.6F, -3F, 0.6F, 3.6F, 4.6F).texOffs(13, 47).addBox(-1.1F, -4.6F, -5.1F, 2.2F, 2.2F, 1.2F).texOffs(14, 53).addBox(-3.4F, -6.3F, -4.4F, 6.8F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(0F, -10F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(58, 17).addBox(-3.6F, 0.04F, -6.2F, 7.2F, 2.4F, 6.2F).texOffs(89, 17).addBox(-4.2F, -0.6F, -6.9F, 8.4F, 6.5F, 2.6F).texOffs(97, 39).addBox(-2.4F, 5.6F, -6.6F, 4.8F, 3F, 1.8F),
				PartPose.offsetAndRotation(0F, -2.4F, 2.4F, 0F, 0F, 0F));
		PartDefinition p_moustache = p_head.addOrReplaceChild("moustache", CubeListBuilder.create().texOffs(42, 47).addBox(-4.2F, -0.6F, -0.9F, 8.4F, 1.3F, 1.1F),
				PartPose.offsetAndRotation(0F, -3F, -4.2F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 53).addBox(-2.9F, 0F, -0.18F, 2F, 1.6F, 0.16F).texOffs(7, 53).addBox(0.9F, 0F, -0.18F, 2F, 1.6F, 0.16F),
				PartPose.offsetAndRotation(0F, -6F, -4F, 0F, 0F, 0F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(31, 53).addBox(-0.5F, -0.9F, -0.5F, 1F, 1F, 1F),
				PartPose.offsetAndRotation(-2.2F, -8F, -0.5F, 0.2F, 0F, -0.3F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(36, 53).addBox(-0.5F, -0.9F, -0.5F, 1F, 1F, 1F),
				PartPose.offsetAndRotation(2.2F, -8F, -0.5F, 0.2F, 0F, 0.3F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(100, 47).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 2.5333F),
				PartPose.offsetAndRotation(0F, -1F, 3F, 0.7F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(109, 47).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 2.5333F),
				PartPose.offsetAndRotation(0F, 0F, 2.3333F, -0.3F, 0F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(118, 47).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 2.5333F).texOffs(24, 47).addBox(-1F, -1F, 2.0333F, 2F, 2F, 2.2F),
				PartPose.offsetAndRotation(0F, 0F, 2.3333F, -0.3F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer11() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(87, 0).addBox(-3F, -11F, -2.4F, 6F, 4.2F, 4.8F).texOffs(60, 0).addBox(-3.5F, -7F, -2.9F, 7F, 3.6F, 5.8F).texOffs(0, 0).addBox(-4F, -3.5F, -3.4F, 8F, 6.7F, 6.8F).texOffs(11, 15).addBox(-2.5F, -12.4F, -2.3F, 5F, 1.9F, 4.6F).texOffs(110, 15).addBox(0.6F, -11.2F, -2.75F, 1.3F, 4.6F, 0.4F).texOffs(9, 24).addBox(-0.9F, -11F, -2.65F, 1.2F, 3.4F, 0.4F),
				PartPose.offsetAndRotation(0F, -4F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(117, 15).addBox(-1F, -0.5F, -1F, 2F, 2.5F, 2F),
				PartPose.offsetAndRotation(-1.2F, -4F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(18, 30).addBox(-0.8F, 0F, -0.8F, 1.6F, 0.4F, 1.6F).texOffs(80, 15).addBox(-1.1F, 0.4F, -2.3F, 2.2F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(0F, 2F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 24).addBox(-1F, -0.5F, -1F, 2F, 2.5F, 2F),
				PartPose.offsetAndRotation(1.2F, -4F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(27, 30).addBox(-0.8F, 0F, -0.8F, 1.6F, 0.4F, 1.6F).texOffs(95, 15).addBox(-1.1F, 0.4F, -2.3F, 2.2F, 1.6F, 3.4F),
				PartPose.offsetAndRotation(0F, 2F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(62, 15).addBox(-1.8F, -1F, -0.9F, 1.8F, 4.5F, 1.8F),
				PartPose.offsetAndRotation(-3F, -10.2F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(97, 24).addBox(-0.85F, 0F, -0.85F, 1.7F, 1.9F, 1.7F).texOffs(106, 24).addBox(-0.8F, 1.9F, -0.8F, 1.6F, 1.6F, 1.6F),
				PartPose.offsetAndRotation(-0.9F, 3.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(71, 15).addBox(0F, -1F, -0.9F, 1.8F, 4.5F, 1.8F),
				PartPose.offsetAndRotation(3F, -10.2F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(115, 24).addBox(-0.85F, 0F, -0.85F, 1.7F, 1.9F, 1.7F).texOffs(0, 30).addBox(-0.8F, 1.9F, -0.8F, 1.6F, 1.6F, 1.6F),
				PartPose.offsetAndRotation(0.9F, 3.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(49, 15).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(16, 24).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 3.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(9, 30).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 3.5F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(32, 15).addBox(-1.9F, -1.8F, -1.9F, 3.8F, 2.2F, 3.8F).texOffs(31, 0).addBox(-3.6F, -8.6F, -2.4F, 7.2F, 7.2F, 5.6F).texOffs(0, 15).addBox(-4.5F, -5.8F, -2.6F, 1F, 3.6F, 3.8F).texOffs(23, 24).addBox(-3.5F, -6.1F, -4.2F, 6.6F, 1.45F, 1.9F).texOffs(42, 24).addBox(-3.5F, -4.6F, -4.2F, 7F, 1.45F, 1.9F).texOffs(61, 24).addBox(-3.5F, -3.1F, -4.2F, 6.6F, 1.45F, 1.9F).texOffs(80, 24).addBox(-3.5F, -1.6F, -4F, 5.6F, 1.45F, 1.9F),
				PartPose.offsetAndRotation(0F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(110, 0).addBox(-1.4F, -1.3F, -4.6F, 2.8F, 2.6F, 5F),
				PartPose.offsetAndRotation(0.2F, -4.6F, -3.6F, -0.3F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(36, 30).addBox(-2.7F, 0F, -0.18F, 2F, 1.6F, 0.16F).texOffs(43, 30).addBox(0.7F, 0F, -0.18F, 2F, 1.6F, 0.16F),
				PartPose.offsetAndRotation(0F, -8.1F, -2.4F, 0F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer12() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -5F, -4.5F, 10F, 5.4F, 9F).texOffs(43, 16).addBox(-4.8F, -1.2F, -4.3F, 9.6F, 1.8F, 8.6F).texOffs(0, 16).addBox(-5.2F, -2.2F, -4.7F, 10.4F, 1.2F, 9.4F).texOffs(83, 43).addBox(-1F, -2.5F, -4.95F, 2F, 1.8F, 0.3F).texOffs(74, 0).addBox(-5F, -9F, -4.5F, 10F, 4.1F, 9F),
				PartPose.offsetAndRotation(0F, -5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(72, 29).addBox(-1.3F, -0.5F, -1.3F, 2.6F, 3F, 2.6F),
				PartPose.offsetAndRotation(-2.2F, -5F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(75, 37).addBox(-1.1F, 0F, -1.1F, 2.2F, 0.9F, 2.2F).texOffs(85, 29).addBox(-1.4F, -0.5F, -1.4F, 2.8F, 3F, 2.8F).texOffs(101, 37).addBox(-1.4F, 1.22F, -2.9F, 2.8F, 1.28F, 1.5F),
				PartPose.offsetAndRotation(0F, 2.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(98, 29).addBox(-1.3F, -0.5F, -1.3F, 2.6F, 3F, 2.6F),
				PartPose.offsetAndRotation(2.2F, -5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(88, 37).addBox(-1.1F, 0F, -1.1F, 2.2F, 0.9F, 2.2F).texOffs(111, 29).addBox(-1.4F, -0.5F, -1.4F, 2.8F, 3F, 2.8F).texOffs(112, 37).addBox(-1.4F, 1.22F, -2.9F, 2.8F, 1.28F, 1.5F),
				PartPose.offsetAndRotation(0F, 2.5F, 0F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(39, 0).addBox(-4.5F, -6F, -4F, 9F, 6.1F, 8F).texOffs(82, 16).addBox(-3.4F, -7.6F, -3F, 6.8F, 1.7F, 6F).texOffs(0, 37).addBox(-1.8F, -8.5F, -1.8F, 3.6F, 1F, 3.6F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(55, 43).addBox(-3.8F, 0F, -2.45F, 7.6F, 1.3F, 0.5F),
				PartPose.offsetAndRotation(0F, 0.1F, -2.2F, 0F, 0F, 0F));
		PartDefinition p_nose = p_head.addOrReplaceChild("nose", CubeListBuilder.create().texOffs(0, 29).addBox(-1.1F, -1.1F, -3F, 2.2F, 2.2F, 3.2F),
				PartPose.offsetAndRotation(0.8F, -3F, -4F, 0.6F, 0.3F, -0.2F));
		PartDefinition p_nose_tip = p_nose.addOrReplaceChild("nose_tip", CubeListBuilder.create().texOffs(109, 16).addBox(-1.8F, -1F, -3.4F, 3.6F, 3.4F, 3.6F),
				PartPose.offsetAndRotation(0F, 0F, -2.8F, 0.7F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(0, 43).addBox(-3.35F, 0F, -0.18F, 2.9F, 2.4F, 0.16F).texOffs(9, 43).addBox(0.45F, 0F, -0.18F, 2.9F, 2.4F, 0.16F),
				PartPose.offsetAndRotation(0F, -5.1475F, -4F, 0F, 0F, 0F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(15, 29).addBox(-4.6F, -3.2F, -0.3F, 4.6F, 5.2F, 0.6F).texOffs(90, 43).addBox(-5.2F, -4.4F, -0.25F, 1.4F, 1.4F, 0.5F),
				PartPose.offsetAndRotation(-4.3F, -4F, 0.4F, 0F, 0.35F, 0.55F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(45, 43).addBox(-0.5F, -2.2F, -0.5F, 1F, 2.2F, 1F),
				PartPose.offsetAndRotation(-1.8F, -7.4F, -0.4F, 0.15F, 0F, -0.35F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(28, 29).addBox(0F, -3.2F, -0.3F, 4.6F, 5.2F, 0.6F).texOffs(97, 43).addBox(3.8F, -4.4F, -0.25F, 1.4F, 1.4F, 0.5F).texOffs(104, 43).addBox(0.8F, 1.6F, -0.45F, 1.2F, 1.6F, 0.9F),
				PartPose.offsetAndRotation(4.3F, -4F, 0.4F, 0F, -0.35F, -0.55F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(50, 43).addBox(-0.5F, -2.2F, -0.5F, 1F, 2.2F, 1F),
				PartPose.offsetAndRotation(1.8F, -7.4F, -0.4F, 0.15F, 0F, 0.35F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(54, 29).addBox(-1.3F, -1F, -0.65F, 1.3F, 5F, 1.3F),
				PartPose.offsetAndRotation(-5F, -8.2F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(50, 37).addBox(-0.6F, 0F, -0.6F, 1.2F, 2.4F, 1.2F).texOffs(18, 43).addBox(-0.55F, 2.4F, -0.55F, 1.1F, 1.6F, 1.1F).texOffs(111, 43).addBox(-0.5F, 4F, -0.5F, 1F, 1.4F, 0.715F),
				PartPose.offsetAndRotation(-0.65F, 4F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(63, 29).addBox(0F, -1F, -0.65F, 1.3F, 5F, 1.3F),
				PartPose.offsetAndRotation(5F, -8.2F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(59, 37).addBox(-0.6F, 0F, -0.6F, 1.2F, 2.4F, 1.2F).texOffs(27, 43).addBox(-0.55F, 2.4F, -0.55F, 1.1F, 1.6F, 1.1F).texOffs(116, 43).addBox(-0.5F, 4F, -0.5F, 1F, 1.4F, 0.715F),
				PartPose.offsetAndRotation(0.65F, 4F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(41, 29).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(68, 37).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 4F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(36, 43).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 4F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(17, 37).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 3.2F),
				PartPose.offsetAndRotation(0F, -2.5F, 4.4F, 0.9F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(28, 37).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 3.2F),
				PartPose.offsetAndRotation(0F, 0F, 3F, -0.5F, 0F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(39, 37).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 3.2F),
				PartPose.offsetAndRotation(0F, 0F, 3F, -0.4F, 0F, 0F));
		PartDefinition p_tail_tip = p_tail3.addOrReplaceChild("tail_tip", CubeListBuilder.create().texOffs(74, 43).addBox(-1F, -0.3F, -1F, 2F, 0.6F, 2F),
				PartPose.offsetAndRotation(0F, 0F, 3.6F, 0F, 0.785F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer13() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(25, 0).addBox(-3F, -9F, -2F, 6F, 9F, 4F).texOffs(0, 24).addBox(-2.7F, -1.2F, -1.8F, 5.4F, 1.8F, 3.6F).texOffs(0, 0).addBox(-3.2F, -9.1F, -2.2F, 6.4F, 7.8F, 4.4F).texOffs(117, 31).addBox(-0.6F, -8.8F, -2.45F, 1.2F, 1F, 0.25F),
				PartPose.offsetAndRotation(0F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(100, 0).addBox(-1.15F, -0.5F, -1.15F, 2.3F, 6.5F, 2.3F),
				PartPose.offsetAndRotation(-1.5F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(87, 14).addBox(-0.95F, 0F, -0.95F, 1.9F, 4.4F, 1.9F).texOffs(21, 24).addBox(-1.15F, 4.4F, -1.55F, 2.3F, 1.6F, 2.7F),
				PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(113, 0).addBox(-1.15F, -0.5F, -1.15F, 2.3F, 6.5F, 2.3F),
				PartPose.offsetAndRotation(1.5F, -12F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(96, 14).addBox(-0.95F, 0F, -0.95F, 1.9F, 4.4F, 1.9F).texOffs(34, 24).addBox(-1.15F, 4.4F, -1.55F, 2.3F, 1.6F, 2.7F),
				PartPose.offsetAndRotation(0F, 6F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(33, 14).addBox(-1.8F, -1F, -0.9F, 1.8F, 7F, 1.8F),
				PartPose.offsetAndRotation(-3F, -7.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(105, 14).addBox(-0.85F, 0F, -0.85F, 1.7F, 4.4F, 1.7F).texOffs(47, 24).addBox(-1.15F, 3.2F, -1.15F, 2.3F, 1.2F, 2.3F).texOffs(26, 31).addBox(-0.8F, 4.4F, -0.8F, 1.6F, 1.6F, 1.6F).texOffs(89, 31).addBox(-0.75F, 6F, -0.75F, 1.5F, 1.6F, 0.99F),
				PartPose.offsetAndRotation(-0.9F, 6F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(42, 14).addBox(0F, -1F, -0.9F, 1.8F, 7F, 1.8F),
				PartPose.offsetAndRotation(3F, -7.8F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(114, 14).addBox(-0.85F, 0F, -0.85F, 1.7F, 4.4F, 1.7F).texOffs(60, 24).addBox(-1.15F, 3.2F, -1.15F, 2.3F, 1.2F, 2.3F).texOffs(35, 31).addBox(-0.8F, 4.4F, -0.8F, 1.6F, 1.6F, 1.6F).texOffs(96, 31).addBox(-0.75F, 6F, -0.75F, 1.5F, 1.6F, 0.99F),
				PartPose.offsetAndRotation(0.9F, 6F, 0F, 0F, 0F, 0F));
		PartDefinition p_mug = p_right_fore.addOrReplaceChild("mug", CubeListBuilder.create().texOffs(74, 14).addBox(-1.5F, -1F, -3.6F, 3F, 4F, 3F).texOffs(0, 31).addBox(-0.5F, -0.4F, -0.9F, 1F, 2.6F, 1.2F),
				PartPose.offsetAndRotation(0F, 6F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_dice = p_right_fore.addOrReplaceChild("dice", CubeListBuilder.create().texOffs(44, 31).addBox(-1F, 0.2F, -2.4F, 2F, 2F, 2F),
				PartPose.offsetAndRotation(0F, 6F, -0.5F, 0F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(46, 0).addBox(-3F, -7F, -3F, 6F, 5.2F, 6F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(51, 14).addBox(-2.6F, 0.04F, -4.65F, 5.2F, 1.8F, 4.6F),
				PartPose.offsetAndRotation(0F, -1.8F, 1.8F, 0F, 0F, 0F));
		PartDefinition p_lid = p_head.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(103, 31).addBox(-1.9875F, 0F, -0.18F, 1.575F, 1.275F, 0.16F).texOffs(110, 31).addBox(0.4125F, 0F, -0.18F, 1.575F, 1.275F, 0.16F),
				PartPose.offsetAndRotation(0F, -4.6375F, -3F, 0F, 0F, 0F));
		PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(106, 24).addBox(-0.6F, -3F, -0.6F, 1.2F, 3F, 1.2F),
				PartPose.offsetAndRotation(-1.7F, -7F, -0.5F, 0.2F, 0F, -0.4F));
		PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(115, 24).addBox(-0.6F, -3F, -0.6F, 1.2F, 3F, 1.2F),
				PartPose.offsetAndRotation(1.7F, -7F, -0.5F, 0.2F, 0F, 0.4F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(62, 31).addBox(-2.6F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(0, 37).addBox(-3.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(-3F, -3.85F, 0.5F, 0F, 0.3F, -0.35F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(71, 31).addBox(0F, -0.8F, -0.6F, 2.6F, 1.6F, 0.6F).texOffs(5, 37).addBox(2.4F, -0.4F, -0.5F, 1F, 0.8F, 0.5F),
				PartPose.offsetAndRotation(3F, -3.85F, 0.5F, 0F, -0.3F, 0.35F));
		PartDefinition p_hat = p_head.addOrReplaceChild("hat", CubeListBuilder.create().texOffs(71, 0).addBox(-3.4F, -2.2F, -3.4F, 6.8F, 2.4F, 6.8F).texOffs(0, 14).addBox(-3.8F, -2.8F, -3.6F, 7.6F, 0.7F, 7.4F).texOffs(7, 31).addBox(-2.7F, -0.4F, -5.4F, 5.4F, 0.5F, 2.2F).texOffs(53, 31).addBox(2.6F, -1.8F, -3.2F, 1.2F, 1.2F, 1.2F),
				PartPose.offsetAndRotation(0F, -7F, 0F, -0.12F, 0F, 0.05F));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(73, 24).addBox(-0.45F, -0.45F, 0F, 0.9F, 0.9F, 3.5333F),
				PartPose.offsetAndRotation(0F, -1.5F, 2F, 0.9F, 0F, 0F));
		PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(84, 24).addBox(-0.375F, -0.375F, 0F, 0.75F, 0.75F, 3.5333F),
				PartPose.offsetAndRotation(0F, 0F, 3.3333F, -0.5F, 0F, 0F));
		PartDefinition p_tail3 = p_tail2.addOrReplaceChild("tail3", CubeListBuilder.create().texOffs(95, 24).addBox(-0.3F, -0.3F, 0F, 0.6F, 0.6F, 3.5333F),
				PartPose.offsetAndRotation(0F, 0F, 3.3333F, -0.4F, 0F, 0F));
		PartDefinition p_tail_tip = p_tail3.addOrReplaceChild("tail_tip", CubeListBuilder.create().texOffs(80, 31).addBox(-1F, -0.3F, -1F, 2F, 0.6F, 2F),
				PartPose.offsetAndRotation(0F, 0F, 3.9333F, 0F, 0.785F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	/** Мостовий троль — згенеровано troll_gen.py: горбатий, довгорукий, з носом-гулею, іклами й мохом на тімені. */
	public static LayerDefinition createBodyLayerTroll() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_all = p_root.addOrReplaceChild("all", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_body = p_all.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-5F, -10F, -3.5F, 10F, 10F, 7F).texOffs(34, 18).addBox(-4.5F, -11.5F, 0.5F, 9F, 5F, 4F).texOffs(55, 30).addBox(-4F, -6F, -4.3F, 8F, 5F, 1F),
				PartPose.offsetAndRotation(0F, -9F, 0F, 0.38F, 0F, 0F));
		PartDefinition p_skirt = p_body.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(79, 0).addBox(-5.2F, 0F, -3.8F, 10.4F, 4F, 7.6F),
				PartPose.offsetAndRotation(0F, -0.5F, 0F, -0.38F, 0F, 0F));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(35, 0).addBox(-3.5F, -6F, -4F, 7F, 6F, 6F).texOffs(97, 30).addBox(-3.7F, -5F, -4.8F, 7.4F, 1.2F, 1F).texOffs(74, 30).addBox(-1F, -4.6F, -6.6F, 2F, 3.2F, 2.6F).texOffs(86, 18).addBox(-3.2F, -7.6F, -3.2F, 6.4F, 2F, 5.4F),
				PartPose.offsetAndRotation(0F, -9.5F, -2.5F, -0.38F, 0F, 0F));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(61, 18).addBox(-3.3F, 0F, -4.7F, 6.6F, 2.4F, 5.2F).texOffs(92, 30).addBox(-2.7F, -1.6F, -4.9F, 0.8F, 1.6F, 0.8F).texOffs(92, 30).mirror().addBox(1.9F, -1.6F, -4.9F, 0.8F, 1.6F, 0.8F).mirror(false),
				PartPose.offsetAndRotation(0F, -1.6F, 0F, 0F, 0F, 0F));
		PartDefinition p_ear_r = p_head.addOrReplaceChild("ear_r", CubeListBuilder.create().texOffs(85, 30).addBox(-2.2F, -1F, -0.4F, 2.2F, 2F, 0.8F),
				PartPose.offsetAndRotation(-3.5F, -3.6F, -1F, 0F, 0.4F, -0.3F));
		PartDefinition p_ear_l = p_head.addOrReplaceChild("ear_l", CubeListBuilder.create().texOffs(85, 30).mirror().addBox(0F, -1F, -0.4F, 2.2F, 2F, 0.8F).mirror(false),
				PartPose.offsetAndRotation(3.5F, -3.6F, -1F, 0F, -0.4F, 0.3F));
		PartDefinition p_right_arm = p_body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(62, 0).addBox(-3.5F, -1F, -1.9F, 3.8F, 8F, 3.8F),
				PartPose.offsetAndRotation(-5F, -8.5F, 0F, 0F, 0F, 0.12F));
		PartDefinition p_right_fore = p_right_arm.addOrReplaceChild("right_fore", CubeListBuilder.create().texOffs(0, 18).addBox(-1.8F, 0F, -1.8F, 3.6F, 7F, 3.6F).texOffs(0, 30).addBox(-2.1F, 7F, -2.1F, 4.2F, 3F, 4.2F),
				PartPose.offsetAndRotation(-1.6F, 7F, 0F, -0.38F, 0F, 0F));
		PartDefinition p_left_arm = p_body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(62, 0).mirror().addBox(-0.3F, -1F, -1.9F, 3.8F, 8F, 3.8F).mirror(false),
				PartPose.offsetAndRotation(5F, -8.5F, 0F, 0F, 0F, -0.12F));
		PartDefinition p_left_fore = p_left_arm.addOrReplaceChild("left_fore", CubeListBuilder.create().texOffs(0, 18).mirror().addBox(-1.8F, 0F, -1.8F, 3.6F, 7F, 3.6F).mirror(false).texOffs(0, 30).mirror().addBox(-2.1F, 7F, -2.1F, 4.2F, 3F, 4.2F).mirror(false),
				PartPose.offsetAndRotation(1.6F, 7F, 0F, -0.38F, 0F, 0F));
		PartDefinition p_right_leg = p_all.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(16, 18).addBox(-2.1F, 0F, -2.1F, 4.2F, 5F, 4.2F),
				PartPose.offsetAndRotation(-2.6F, -9F, 0.5F, 0F, 0F, 0F));
		PartDefinition p_right_shin = p_right_leg.addOrReplaceChild("right_shin", CubeListBuilder.create().texOffs(18, 30).addBox(-1.8F, 0F, -1.8F, 3.6F, 3F, 3.6F).texOffs(34, 30).addBox(-2.2F, 3F, -3.4F, 4.4F, 1F, 5.2F),
				PartPose.offsetAndRotation(0F, 5F, 0F, 0F, 0F, 0F));
		PartDefinition p_left_leg = p_all.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(16, 18).mirror().addBox(-2.1F, 0F, -2.1F, 4.2F, 5F, 4.2F).mirror(false),
				PartPose.offsetAndRotation(2.6F, -9F, 0.5F, 0F, 0F, 0F));
		PartDefinition p_left_shin = p_left_leg.addOrReplaceChild("left_shin", CubeListBuilder.create().texOffs(18, 30).mirror().addBox(-1.8F, 0F, -1.8F, 3.6F, 3F, 3.6F).mirror(false).texOffs(34, 30).mirror().addBox(-2.2F, 3F, -3.4F, 4.4F, 1F, 5.2F).mirror(false),
				PartPose.offsetAndRotation(0F, 5F, 0F, 0F, 0F, 0F));
		return LayerDefinition.create(mesh, 128, 128);
	}

	public static LayerDefinition createBodyLayer14() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_cup = p_root.addOrReplaceChild("cup", CubeListBuilder.create().texOffs(0, 0).addBox(-1.8F, -4.4F, -1.8F, 3.6F, 4F, 3.6F).texOffs(0, 9).addBox(-2.2F, -0.6F, -2.2F, 4.4F, 0.6F, 4.4F).texOffs(0, 16).addBox(-0.7F, -5.2F, -0.7F, 1.4F, 0.8F, 1.4F),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition p_ball = p_root.addOrReplaceChild("ball", CubeListBuilder.create().texOffs(21, 9).addBox(-0.8F, -1.6F, -0.8F, 1.6F, 1.6F, 1.6F),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		return LayerDefinition.create(mesh, 32, 32);
	}
}
