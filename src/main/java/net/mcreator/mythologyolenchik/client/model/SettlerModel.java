package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.world.entity.HumanoidArm;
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
import net.minecraft.client.model.ArmedModel;
import com.mojang.blaze3d.vertex.PoseStack;

import net.mcreator.mythologyolenchik.settlement.SettlerEntity;
import net.mcreator.mythologyolenchik.settlement.Profession;
import net.mcreator.mythologyolenchik.settlement.Culture;
import net.mcreator.mythologyolenchik.settlement.Emotions;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.WheelEntity;

/**
 * Житель селища: людина з кожухом/свитою, у жінок — довга спідниця, у чоловіків — капелюх, смушева шапка,
 * крисаня, фес чи хутряна шапка (за народом). Верх тіла згинається в попереку — для поклонів, роботи, намазу.
 * Анімації за діяльністю (SettlerEntity.IDLE...BUILD) і ремеслом.
 */
public class SettlerModel extends HierarchicalModel<SettlerEntity> implements ArmedModel {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "settler"), "main");
	private final ModelPart root, upper, body, head, hair, brim, crown, cap, coat, rightArm, leftArm, rightLeg, leftLeg, skirt, skirtFront, skirtBack, handBrim, handCrown, handCap;
	/** «Шарніри» ліктів: те, що в руці (предмет, знята шапка), іде за передпліччям. */
	private final ModelPart rightFore, rightForeIn, leftFore, leftForeIn, leftBrim, leftCrown, leftCap;
	/** Руки й ноги, що гнуться в лікті й коліні (той самий брусок і текстура, але плавно). */
	private final BendyLimb rArm = new BendyLimb(40, 16, -3, -2, -2, 4, 12, 4, false, 64, 80, 4, 4), lArm = new BendyLimb(40, 16, -1, -2, -2, 4, 12, 4, true, 64, 80, 4, 4),
			rLeg = new BendyLimb(0, 16, -2, 0, -2, 4, 12, 4, false, 64, 80, 6, 4), lLeg = new BendyLimb(0, 16, -2, 0, -2, 4, 12, 4, true, 64, 80, 6, 4);
	/** Згин ліктів (від'ємний — уперед) і колін (додатний — назад), радіани. */
	private float rightElbow, leftElbow, rightKnee, leftKnee;
	/** Текстура жителя (для міміки) — ставить рендерер перед малюванням. */
	public ResourceLocation faceTexture;
	private final SettlerFace.Expr face = new SettlerFace.Expr();
	private boolean riding;
	/** Як сидить: верхи на коні, на землі (ноги вперед), за столом (у корчмі, в хаті); sitVar — своя звичка сидіти. */
	private boolean horse, floorSeat, atTable;
	private int sitVar;
	/** Дід іде з ціпком у правій руці: нахил (xRot, zRot у системі кисті) і довжина від долоні до землі — для CaneLayer. */
	public boolean cane;
	public float caneRx, caneRz, caneLen = 14;
	/** Священник читає: розгорнута книга на лівій долоні (PriestBookLayer) і як далеко перегорнута сторінка (0..1). */
	public boolean book;
	public float bookFlip;
	private float canePhase, caneWalk;
	/** Частини, що плавно перетікають з пози в позу (порядок — як у SettlerAnim). */
	private final ModelPart[] blendParts;
	/** Скільки триває кування (−1 — не кує біля ковадла). */
	private float smithAge = -1;
	/** Чий це рух (id сутності — той самий, що й на сервері: корчмар іде одним циклом із сервером). */
	private int entId;
	/** Наскільки розлітається спідниця (кружляє в танці). */
	private float skirtFlare;
	/** Жест цього кадру — для міміки (0 — нема) і його вага та час. */
	private int gestureNow;
	private float gestureW, gestureT;

	public SettlerModel(ModelPart root) {
		this.root = root;
		this.upper = root.getChild("upper");
		this.body = upper.getChild("body");
		this.coat = body.getChild("coat");
		this.head = upper.getChild("head");
		this.hair = head.getChild("hair");
		this.brim = head.getChild("brim");
		this.crown = head.getChild("crown");
		this.cap = head.getChild("cap");
		this.rightArm = upper.getChild("right_arm");
		this.rightFore = rightArm.getChild("right_fore");
		this.rightForeIn = rightFore.getChild("in");
		this.handBrim = rightForeIn.getChild("hand_brim");
		this.handCrown = rightForeIn.getChild("hand_crown");
		this.handCap = rightForeIn.getChild("hand_cap");
		this.leftArm = upper.getChild("left_arm");
		this.leftFore = leftArm.getChild("left_fore");
		this.leftForeIn = leftFore.getChild("in");
		this.leftBrim = leftForeIn.getChild("hand_brim");
		this.leftCrown = leftForeIn.getChild("hand_crown");
		this.leftCap = leftForeIn.getChild("hand_cap");
		this.rightLeg = root.getChild("right_leg");
		this.leftLeg = root.getChild("left_leg");
		this.skirt = root.getChild("skirt");
		this.skirtFront = root.getChild("skirt_front");
		this.skirtBack = root.getChild("skirt_back");
		// руки й ноги малює BendyLimb (зі згином), ModelPart лишає тільки те, що до них прикріплено
		rightArm.skipDraw = leftArm.skipDraw = rightLeg.skipDraw = leftLeg.skipDraw = true;
		blendParts = new ModelPart[] {root, upper, head, rightArm, leftArm, rightLeg, leftLeg, skirt, skirtFront, skirtBack};
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition r = mesh.getRoot();
		PartDefinition upper = r.addOrReplaceChild("upper", CubeListBuilder.create(), PartPose.offset(0, 12, 0));
		PartDefinition body = upper.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16).addBox(-4, 0, -2, 8, 12, 4), PartPose.offset(0, -12, 0));
		body.addOrReplaceChild("coat", CubeListBuilder.create().texOffs(16, 32).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(0.3F)), PartPose.ZERO);
		PartDefinition head = upper.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8).texOffs(24, 0).addBox(-1, -4, -5, 2, 2, 1),
				PartPose.offset(0, -12, 0));
		head.addOrReplaceChild("hair", CubeListBuilder.create().texOffs(32, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.4F)), PartPose.ZERO);
		head.addOrReplaceChild("brim", CubeListBuilder.create().texOffs(26, 48).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9, new CubeDeformation(0.6F)), PartPose.ZERO);
		head.addOrReplaceChild("crown", CubeListBuilder.create().texOffs(40, 32).addBox(-3, -11.5F, -3, 6, 3, 6, new CubeDeformation(0.5F)), PartPose.ZERO);
		head.addOrReplaceChild("cap", CubeListBuilder.create().texOffs(0, 64).addBox(-4, -10, -4, 8, 3, 8, new CubeDeformation(0.7F)), PartPose.ZERO);
		PartDefinition rightArm = upper.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4), PartPose.offset(-5, -10, 0));
		PartDefinition leftArm = upper.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4), PartPose.offset(5, -10, 0));
		// лікоть: «шарнір» (кінець зони згину, y = 6) і назад у систему руки — за ним іде все, що в долоні
		PartDefinition rightIn = rightArm.addOrReplaceChild("right_fore", CubeListBuilder.create(), PartPose.offset(0, 6, 0)).addOrReplaceChild("in", CubeListBuilder.create(),
				PartPose.offset(0, -6, 0));
		PartDefinition leftIn = leftArm.addOrReplaceChild("left_fore", CubeListBuilder.create(), PartPose.offset(0, 6, 0)).addOrReplaceChild("in", CubeListBuilder.create(),
				PartPose.offset(0, -6, 0));
		// знята шапка в руці (під час привітання): та сама шапка, — криси біля долоні, денце від неї; у тій руці, що вільна
		for (int side = 0; side < 2; side++) {
			PartDefinition in = side == 0 ? rightIn : leftIn;
			PartPose inHand = PartPose.offsetAndRotation(side == 0 ? -1 : 1, 2.5F, 0, (float) Math.PI, 0, 0);
			in.addOrReplaceChild("hand_brim", CubeListBuilder.create().texOffs(26, 48).addBox(-4.5F, -8.6F, -4.5F, 9, 1, 9, new CubeDeformation(0.6F)), inHand);
			in.addOrReplaceChild("hand_crown", CubeListBuilder.create().texOffs(40, 32).addBox(-3, -11.5F, -3, 6, 3, 6, new CubeDeformation(0.5F)), inHand);
			in.addOrReplaceChild("hand_cap", CubeListBuilder.create().texOffs(0, 64).addBox(-4, -10, -4, 8, 3, 8, new CubeDeformation(0.7F)), inHand);
		}
		r.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 16).addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(-1.9F, 12, 0));
		r.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 16).mirror().addBox(-2, 0, -2, 4, 12, 4), PartPose.offset(1.9F, 12, 0));
		r.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(0, 48).addBox(-4, -2, -2.5F, 8, 11, 5, new CubeDeformation(0.35F)), PartPose.offset(0, 12, 0));
		// поли спідниці: та сама тканина, трохи ширші шари — передня йде за ногою, що попереду, задня — за тією, що позаду.
		// Поли починаються від кульші (вісь обертання), тож при кроці їхній верх не випинається з-за пояса; текстура
		// зсунута на два рядки — на полах той самий нижній вишитий поділ.
		r.addOrReplaceChild("skirt_front", CubeListBuilder.create().texOffs(0, 50).addBox(-4, 0, -2.5F, 8, 9, 5, new CubeDeformation(0.45F)), PartPose.offset(0, 12, 0));
		r.addOrReplaceChild("skirt_back", CubeListBuilder.create().texOffs(0, 50).addBox(-4, 0, -2.5F, 8, 9, 5, new CubeDeformation(0.55F)), PartPose.offset(0, 12, 0));
		return LayerDefinition.create(mesh, 64, 80);
	}

	@Override
	public ModelPart root() {
		return root;
	}
	public void translateToUpper(PoseStack pose) { root.translateAndRotate(pose);upper.translateAndRotate(pose); }

	@Override
	public void prepareMobModel(SettlerEntity e, float limbSwing, float amount, float pt) {
		riding = e.isPassenger() && e.getPose() != net.minecraft.world.entity.Pose.SLEEPING && !(e.getVehicle() instanceof net.mcreator.mythologyolenchik.settlement.ShipEntity);
		net.minecraft.world.entity.Entity v = e.getVehicle();
		horse = riding && v instanceof net.minecraft.world.entity.animal.horse.AbstractHorse;
		floorSeat = riding && v instanceof net.mcreator.mythologyolenchik.settlement.SeatEntity se && se.floor();
		atTable = riding && v instanceof net.mcreator.mythologyolenchik.settlement.SeatEntity && tableAhead(e);
		sitVar = Math.floorMod(e.getUUID().hashCode() >> 3, 4);
	}

	/** Перед тим, хто сидить, — стіл (корчма, хата): тоді лікті на стіл, а не на коліна. */
	private static boolean tableAhead(SettlerEntity e) {
		net.minecraft.core.BlockPos b = net.minecraft.core.BlockPos.containing(e.getX(), e.getY() + 0.4, e.getZ());
		net.minecraft.core.Direction f = net.minecraft.core.Direction.fromYRot(e.yBodyRot);
		for (net.minecraft.core.BlockPos q : new net.minecraft.core.BlockPos[] {b.relative(f), b.relative(f).below()}) {
			net.minecraft.world.level.block.Block k = e.level().getBlockState(q).getBlock();
			if (k == DecorBlocks.STIL || k == DecorBlocks.SOFRA)
				return true;
		}
		return false;
	}

	private static float smooth(float u) {
		u = Mth.clamp(u, 0, 1);
		return u * u * (3 - 2 * u);
	}

	/**
	 * Підйом тіла (STOOP): присідає на одне коліно біля пояса, підводить руки під спину — і випростується з ношею.
	 * Опускання (LAY): з ношею на руках присідає, кладе — і встає. Поступ іде з сервера (тривалість нахилу).
	 */
	private void stoop(SettlerEntity e, boolean lay, float partial) {
		float k = e.stoopProgress(partial);
		float down = lay ? (k < 0.8F ? smooth(k / 0.8F) : 1 - smooth((k - 0.8F) / 0.2F)) : (k < 0.3F ? smooth(k / 0.3F) : 1 - smooth((k - 0.3F) / 0.7F));
		boolean hold = lay ? k < 0.8F : k >= 0.3F;
		float bend = 1.15F * down;
		upper.xRot = bend - (hold ? 0.12F * (1 - down) : 0);
		upper.y += 3 * down;
		rightLeg.y += 3 * down;
		leftLeg.y += 3 * down;
		skirt.y += 3 * down;
		rightLeg.xRot = -1.1F * down;
		leftLeg.xRot = 0.85F * down;
		skirt.xRot = 0.35F * down;
		head.xRot = 0.4F + 0.1F * down;
		// руки: з ношею — під нею (від «нести» до «опустити до землі»); без неї — тягнуться донизу до пояса тіла
		float reach = -bend - 0.2F;
		float arm = hold ? Mth.lerp(down, -1.0F, reach) : Mth.lerp(down, -0.6F, reach);
		rightArm.xRot = arm;
		leftArm.xRot = arm;
		rightArm.yRot = -0.3F;
		leftArm.yRot = 0.3F;
		rightArm.zRot = 0.06F;
		leftArm.zRot = -0.06F;
	}

	/** Відтінок і прозорість (душа покійного — бліда, синювата, напівпрозора). */
	public float tintR = 1, tintG = 1, tintB = 1, tintA = 1;

	@Override
	public void renderToBuffer(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer v, int light, int overlay, float r, float g, float b, float a) {
		r *= tintR;
		g *= tintG;
		b *= tintB;
		a *= tintA;
		super.renderToBuffer(pose, v, light, overlay, r, g, b, a);
		if (!root.visible)
			return;
		pose.pushPose();
		root.translateAndRotate(pose);
		limb(pose, v, rightLeg, rLeg, rightKnee, light, overlay, r, g, b, a);
		limb(pose, v, leftLeg, lLeg, leftKnee, light, overlay, r, g, b, a);
		if (upper.visible) {
			upper.translateAndRotate(pose);
			limb(pose, v, rightArm, rArm, rightElbow, light, overlay, r, g, b, a);
			limb(pose, v, leftArm, lArm, leftElbow, light, overlay, r, g, b, a);
			if (head.visible && faceTexture != null) {
				head.translateAndRotate(pose);
				SettlerFace.render(faceTexture, face, pose.last(), v, light, overlay, r, g, b, a);
			}
		}
		pose.popPose();
	}

	private static void limb(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer v, ModelPart part, BendyLimb limb, float bend, int light, int overlay, float r, float g,
			float b, float a) {
		if (!part.visible)
			return;
		pose.pushPose();
		part.translateAndRotate(pose);
		limb.render(pose.last(), v, light, overlay, r, g, b, a, bend);
		pose.popPose();
	}

	/** Поставити «шарнір» ліктя так, щоб те, що в долоні, ішло за зігнутим передпліччям. */
	private static void elbow(ModelPart fore, BendyLimb limb, float bend) {
		float[] p = limb.lowerPivot(bend);
		fore.y = p[0];
		fore.z = p[1];
		fore.xRot = bend;
	}

	@Override
	public void setupAnim(SettlerEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		SettlerAnim st = SettlerAnim.of(e);
		float dt = st.step(age, amount);
		gestureNow = 0;
		cane = false;
		book = false;
		bookFlip = 0;
		smithAge = -1;
		entId = e.getId();
		skirtFlare = 0;
		rightElbow = leftElbow = -0.12F;
		rightKnee = leftKnee = 0;
		face.clear();
		Culture c = e.culture();
		Profession p = e.profession();
		boolean female = e.female(), child = e.child();
		int act = e.activity();
		// одяг за народом і статтю
		skirt.visible = female || p == Profession.PRIEST && c != Culture.TATAR;
		boolean hat = !female && !child;
		handBrim.visible = handCrown.visible = handCap.visible = false;
		leftBrim.visible = leftCrown.visible = leftCap.visible = false;
		brim.visible = hat && p != Profession.PRIEST && (c == Culture.HUTSUL || e.variant() == 0 && c != Culture.TATAR && c != Culture.NORD);
		crown.visible = hat && p != Profession.PRIEST && (brim.visible || c == Culture.TATAR);
		cap.visible = hat && !crown.visible && !brim.visible && c != Culture.TATAR || p == Profession.PRIEST && !female;
		if (e.variant() >= 2 && hat && p != Profession.PRIEST) {
			int style = Math.floorMod(e.variant(), 4);
			brim.visible = style == 0 || style == 1 && c == Culture.HUTSUL;
			crown.visible = brim.visible || c == Culture.TATAR && style != 2;
			cap.visible = !brim.visible && !crown.visible && style != 2;
		}
		if (TownLook.on(e)) { // міщани: капелюхи й кучми за станом, довгі поли жупана
			int v = Math.floorMod(e.variant(), SettlerEntity.FACE_VARIANTS);
			boolean[] hs = TownLook.hats(e, v);
			brim.visible = hat && hs[0];
			crown.visible = hat && hs[1];
			cap.visible = hat && hs[2];
			skirt.visible = female || TownLook.longCoat(e, v);
		}
		hair.visible = true;

		if (e.corpse()) {
			head.yRot = 0;
			head.xRot = 0;
			face.lid = 1;
			applyJoints();
			return;
		}
		head.yRot = headYaw * Mth.DEG_TO_RAD;
		head.xRot = headPitch * Mth.DEG_TO_RAD;
		// хода: свій ритм (нога виноситься швидше, ніж стоїть), вага переходить з ноги на ногу, руки — маятники, що
		// тягнуться за кроком і ще гойдаються після зупинки; на розгоні й зупинці корпус «доганяє» тіло
		float phase = limbSwing * 0.6662F, stride = Math.min(1, amount);
		float pr = phase + 0.3F * (1 - Mth.cos(phase)), pl = phase + Mth.PI;
		pl += 0.3F * (1 - Mth.cos(pl));
		float walk = Mth.cos(pr) * 1.15F * amount, walkL = Mth.cos(pl) * 1.15F * amount;
		// у довгій спідниці ступають дрібніше — і нога лишається під полою
		boolean longSkirt = skirt.visible && !riding;
		if (longSkirt) {
			walk = Mth.clamp(walk * 0.75F, -SKIRT_STEP, SKIRT_STEP);
			walkL = Mth.clamp(walkL * 0.75F, -SKIRT_STEP, SKIRT_STEP);
		}
		rightLeg.xRot = walk;
		leftLeg.xRot = walkL;
		float kneeScale = (longSkirt ? 0.55F : 1F) * stride;
		rightKnee = knee(pr) * kneeScale;
		leftKnee = knee(pl) * kneeScale;
		float armT = -Mth.cos(phase) * 0.95F * amount;
		rightArm.xRot = st.armR.update(armT, dt, 0.95F, 0.38F);
		leftArm.xRot = st.armL.update(-armT, dt, 0.95F, 0.38F);
		// лікоть: рука, що йде вперед, згинається сильніше; назад — майже пряма
		rightElbow = -0.14F - 0.5F * Math.max(0, -rightArm.xRot) - 0.1F * stride;
		leftElbow = -0.14F - 0.5F * Math.max(0, -leftArm.xRot) - 0.1F * stride;
		float run = riding ? 0 : PoseBlend.smooth((amount - 0.6F) / 0.3F);
		if (!riding) {
			// нижче, коли обидві ноги на землі; вище — над опорною
			root.y += (0.55F + 0.35F * run) * stride * Math.abs(Mth.cos(phase));
			// стегна — над опорною ногою (ступні лишаються на місці), плечі — назустріч стегнам
			float shift = 0.38F * Mth.sin(pr) * stride * (1 - run);
			root.x += shift;
			rightLeg.zRot += shift / 12;
			leftLeg.zRot += shift / 12;
			upper.zRot += 0.05F * Mth.sin(pr) * stride;
			upper.yRot = Mth.cos(phase) * 0.1F * amount;
			head.yRot -= upper.yRot;
			head.zRot -= upper.zRot * 0.8F;
			float lean = st.lean.update(0.06F * st.speed + Mth.clamp(Math.abs(st.accel) * 2.2F, 0, 0.22F), dt, 0.45F, 0.42F);
			upper.xRot += lean;
			head.xRot -= lean * 0.7F;
			// на повороті хилиться всередину
			float yawRate = Mth.wrapDegrees(e.yBodyRot - e.yBodyRotO);
			float roll = st.turn.update(Mth.clamp(-yawRate * 0.008F, -0.14F, 0.14F) * stride, dt, 0.6F, 0.7F);
			upper.zRot += roll;
			head.zRot -= roll * 0.6F;
		}
		float breathe = Mth.sin(age * 0.067F) * 0.04F;
		rightArm.zRot = breathe + 0.05F + 0.07F * stride;
		leftArm.zRot = -breathe - 0.05F - 0.07F * stride;
		skirt.xRot = Math.abs(walk) * 0.15F;
		// біг (плавно з квапливої ходи): нахил уперед, руки ширше й зігнуті, коліна вище
		if (run > 0) {
			upper.xRot += 0.2F * run;
			rightArm.xRot *= 1 + 0.4F * run;
			leftArm.xRot *= 1 + 0.4F * run;
			rightElbow = Mth.lerp(run, rightElbow, -1.0F - 0.35F * Math.max(0, -rightArm.xRot));
			leftElbow = Mth.lerp(run, leftElbow, -1.0F - 0.35F * Math.max(0, -leftArm.xRot));
			rightKnee *= 1 + 0.5F * run;
			leftKnee *= 1 + 0.5F * run;
		}
		boolean old = e.elder();

		if (riding && horse) {
			// верхи: ноги обабіч коня, гомілки вздовж боків, руки — на поводах
			rightLeg.xRot = -1.35F;
			leftLeg.xRot = -1.35F;
			rightLeg.yRot = 0.36F;
			leftLeg.yRot = -0.36F;
			rightLeg.zRot = 0.1F;
			leftLeg.zRot = -0.1F;
			rightKnee = leftKnee = 0.55F + 0.04F * Mth.sin(age * 0.2F);
			skirt.xRot = -1.0F;
			skirt.z = -1;
			rightArm.xRot = leftArm.xRot = -0.6F;
			rightArm.yRot = -0.12F;
			leftArm.yRot = 0.12F;
			rightElbow = leftElbow = -0.75F;
			upper.xRot += 0.08F;
		} else if (riding && floorSeat) {
			// на землі: ноги вперед по траві (а не гомілки в землю); дехто підтягнув одне коліно
			rightLeg.xRot = leftLeg.xRot = -1.52F;
			rightLeg.yRot = 0.16F;
			leftLeg.yRot = -0.16F;
			rightKnee = leftKnee = 0.06F;
			if ((sitVar & 1) == 1) {
				rightLeg.xRot = -2.15F;
				rightKnee = 2.3F;
			}
			skirt.xRot = -1.45F;
			skirt.z = -1;
			// руками спирається позаду себе
			rightArm.xRot = leftArm.xRot = 0.55F;
			rightArm.zRot = 0.3F;
			leftArm.zRot = -0.3F;
			rightElbow = leftElbow = -0.05F;
			upper.xRot -= 0.12F;
		} else if (riding) {
			// на лаві, сходинці, возі: кожен сидить по-своєму
			rightLeg.xRot = leftLeg.xRot = -1.45F;
			rightLeg.yRot = 0.12F;
			leftLeg.yRot = -0.12F;
			rightKnee = leftKnee = 1.4F;
			skirt.xRot = -1.2F;
			skirt.z = -1;
			rightArm.xRot = leftArm.xRot = -0.55F;
			rightElbow = leftElbow = -0.5F;
			boolean stairSeat = e.getVehicle() instanceof net.mcreator.mythologyolenchik.settlement.SeatEntity seat && seat.stair();
			if (stairSeat) {
				rightLeg.xRot = leftLeg.xRot = -1.58F;
				rightKnee = leftKnee = 1.35F;
			}
			if (!child && !atTable && !stairSeat)
				switch (sitVar) {
					case 1 -> { // нога на ногу
						rightLeg.xRot = -1.7F;
						rightLeg.yRot = -0.32F;
						rightLeg.zRot = 0.12F;
						rightKnee = 1.15F;
						leftLeg.xRot = -1.4F;
					}
					case 2 -> { // ноги витягнув, розвалився
						rightLeg.xRot = leftLeg.xRot = -1.25F;
						rightLeg.yRot = 0.25F;
						leftLeg.yRot = -0.25F;
						rightKnee = leftKnee = 0.75F;
						upper.xRot -= 0.1F;
					}
					case 3 -> { // ноги підібрав під лаву
						rightLeg.xRot = -1.5F;
						leftLeg.xRot = -1.55F;
						rightKnee = 1.85F;
						leftKnee = 1.95F;
					}
					default -> {
					}
				}
			if (atTable) {
				// за столом: руки на стільниці
				rightArm.xRot = leftArm.xRot = -1.15F;
				rightArm.yRot = -0.25F;
				leftArm.yRot = 0.25F;
				rightElbow = leftElbow = -0.7F;
			}
		}

		float t = age;
		// свій ритм у кожного — сусіди не махають сапами в такт
		float tt = t + Math.floorMod(e.getId() * 17, 500);
		switch (act) {
			case SettlerEntity.WORK, SettlerEntity.BUILD -> {
				smithAge = act == SettlerEntity.WORK ? e.actAge(age) : -1;
				if (p == Profession.POTTER && act == SettlerEntity.WORK) pottery(e, age - e.tickCount);
				else work(act == SettlerEntity.BUILD ? Profession.SMITH : p, c, act == SettlerEntity.BUILD ? t : tt, female);
			}
			case SettlerEntity.PRAY -> pray(c, t, e.getId());
			case SettlerEntity.TALK -> {
				rightArm.xRot = -0.4F + Mth.sin(t * 0.18F) * 0.25F;
				rightArm.zRot = 0.15F + Mth.sin(t * 0.11F) * 0.15F;
				rightElbow = -0.75F + Mth.sin(t * 0.23F + 0.5F) * 0.35F;
				leftArm.xRot = riding ? -0.55F : -0.15F + Mth.sin(t * 0.13F + 1) * 0.2F;
				leftElbow = -0.3F + Mth.sin(t * 0.17F) * 0.15F;
				head.xRot += Mth.sin(t * 0.25F) * 0.08F;
			}
			case SettlerEntity.DANCE -> dance(e, female, c, tt);
			case SettlerEntity.SING -> sing(e, female, e.level().getGameTime() % 24000 + (age - (int) age)); // гурт — в один такт
			case SettlerEntity.FEAR -> { // затуляється руками, присів, тремтить
				rightArm.xRot = -2.5F + Mth.sin(t * 1.3F) * 0.15F;
				leftArm.xRot = -2.45F + Mth.cos(t * 1.3F) * 0.15F;
				rightArm.zRot = 0.3F;
				leftArm.zRot = -0.3F;
				rightElbow = -1.3F + Mth.sin(t * 1.7F) * 0.1F;
				leftElbow = -1.3F + Mth.cos(t * 1.9F) * 0.1F;
				squat(0.22F + 0.03F * Mth.sin(t * 2.1F));
				upper.xRot += 0.1F;
				head.xRot -= 0.1F;
			}
			case SettlerEntity.CHORES -> {
				float s = Mth.sin(tt * 0.3F);
				rightArm.xRot = -0.85F;
				leftArm.xRot = -0.65F;
				rightArm.yRot = s * 0.45F;
				leftArm.yRot = s * 0.45F;
				rightElbow = -0.65F + 0.2F * s;
				leftElbow = -0.75F - 0.2F * s;
				upper.xRot = 0.3F;
				upper.yRot = s * 0.15F;
				head.xRot += 0.25F;
				squat(0.1F);
				weight(0.3F * s);
			}
			case SettlerEntity.GREET -> greet(e, c, old, female, age, t);
			case SettlerEntity.CHOP, SettlerEntity.THRESH -> { // рубає дрова: повільний замах з-за голови (відхиляється назад) — швидкий удар з присіданням
				float k = effort(tt / 40F, 0.2F);
				rightArm.xRot = L(-0.7F, -2.95F, k);
				leftArm.xRot = L(-0.75F, -2.8F, k);
				rightArm.yRot = -0.15F;
				leftArm.yRot = 0.3F;
				rightElbow = L(-0.2F, -1.2F, k);
				leftElbow = L(-0.3F, -1.25F, k);
				upper.xRot = L(0.55F, -0.12F, k);
				squat(0.18F * (1 - k));
				head.xRot = L(0.25F, 0.1F, k);
				rightLeg.xRot -= 0.15F;
				leftLeg.xRot += 0.12F;
			}
			case SettlerEntity.MOW -> { // косить: робочий мах справа наліво корпусом, швидше назад; вага переходить з ноги на ногу
				float u = tt / 48F % 1;
				float s = u < 0.6F ? -Mth.cos(u / 0.6F * Mth.PI) : Mth.cos((u - 0.6F) / 0.4F * Mth.PI);
				rightArm.xRot = -0.85F;
				leftArm.xRot = -1.1F;
				rightArm.yRot = s * 0.45F;
				leftArm.yRot = 0.3F + s * 0.45F;
				rightElbow = -0.5F;
				leftElbow = -0.25F;
				upper.yRot = s * 0.6F;
				upper.xRot = 0.35F;
				head.yRot -= s * 0.3F;
				head.xRot = 0.25F;
				squat(0.15F);
				weight(-0.5F * s);
				rightLeg.xRot -= 0.3F;
				leftLeg.xRot += 0.2F;
			}
			case SettlerEntity.DRAW -> { // тягне журавель по воду: руками за жердину — вниз, перехоплює, тримає; тоді відпускає вгору
				float u = e.actAge(age);
				float down = u < 50 ? PoseBlend.smooth(u / 50F) : u < 80 ? 1 : 1 - PoseBlend.smooth((u - 80) / 70F);
				float hand = Mth.sin(u * 0.25F) * (u < 50 || u > 80 && u < 150 ? 1 : 0);
				rightArm.xRot = L(-2.75F, -1.55F, down) + 0.18F * hand;
				leftArm.xRot = L(-2.6F, -1.4F, down) - 0.18F * hand;
				rightArm.yRot = -0.12F;
				leftArm.yRot = 0.12F;
				rightElbow = L(-0.25F, -0.7F, down);
				leftElbow = L(-0.3F, -0.75F, down);
				upper.xRot = 0.12F + 0.22F * down;
				head.xRot = L(-0.35F, 0.25F, down);
				squat(0.18F * down);
				weight(0.25F * hand);
			}
			case SettlerEntity.PLOUGH -> { // оре: обома руками тримає чепіги плуга, налягає вперед; на кожен крок плуг смикає руки
				float step = Mth.sin(limbSwing * 0.6662F * 2), jerk = Mth.sin(t * 0.9F) * 0.04F * Math.min(1, amount * 3);
				rightArm.xRot = -0.95F + step * 0.06F + jerk;
				leftArm.xRot = -0.95F - step * 0.06F - jerk;
				rightArm.yRot = 0.18F;
				leftArm.yRot = -0.18F;
				rightArm.zRot = -0.12F;
				leftArm.zRot = 0.12F;
				rightElbow = -0.55F + step * 0.08F;
				leftElbow = -0.55F - step * 0.08F;
				upper.xRot = 0.32F + Math.abs(step) * 0.04F;
				upper.zRot = Mth.sin(limbSwing * 0.6662F) * 0.05F;
				head.xRot = Math.min(head.xRot, 0.1F) + 0.12F;
				squat(0.06F);
			}
			case SettlerEntity.LEAD -> { // веде вола за налигач: права рука назад-убік тримає мотузку, сам іде трохи боком, озирається
				float look = Mth.sin(t * 0.045F + e.getId());
				rightArm.xRot = 0.35F + Mth.sin(limbSwing * 0.6662F) * 0.1F;
				rightArm.zRot = 0.32F;
				rightElbow = -0.45F;
				leftArm.xRot = Mth.cos(limbSwing * 0.6662F) * 0.5F * Math.min(1, amount);
				upper.yRot = 0.22F;
				head.yRot += 0.35F + Math.max(0, look) * 0.9F;
				upper.xRot = -0.04F;
			}
			case SettlerEntity.YOKE -> { // кладе ярмо: присів, підняв з землі — вище голови — опустив волам на шию, тоді заганяє занози й зав'язує
				float u = e.actAge(age);
				float lift = u < 24 ? 0 : u < 46 ? PoseBlend.smooth((u - 24) / 22F) : u < 66 ? 1 : 1 - 0.45F * PoseBlend.smooth((u - 66) / 16F);
				float bend = u < 24 ? PoseBlend.smooth(u / 24F) : u < 40 ? 1 - PoseBlend.smooth((u - 24) / 16F) : 0;
				float tie = u > 84 ? Mth.sin(u * 0.55F) : 0;
				rightArm.xRot = L(-0.9F, -2.75F, lift) + (u > 84 ? -0.15F * tie : 0);
				leftArm.xRot = L(-0.9F, -2.6F, lift) + (u > 84 ? 0.15F * tie : 0);
				rightArm.yRot = -0.15F;
				leftArm.yRot = 0.15F;
				rightElbow = L(-0.3F, -0.55F, lift) - (u > 84 ? 0.5F + 0.3F * tie : 0);
				leftElbow = L(-0.3F, -0.6F, lift) - (u > 84 ? 0.5F - 0.3F * tie : 0);
				if (u > 84) {
					rightArm.xRot = -1.45F - 0.15F * tie;
					leftArm.xRot = -1.4F + 0.15F * tie;
				}
				upper.xRot = 0.55F * bend - 0.12F * lift * (u < 66 ? 1 : 0) + (u > 84 ? 0.18F : 0);
				head.xRot = 0.45F * bend - 0.3F * lift * (u < 66 ? 1 : 0) + (u > 84 ? 0.35F : 0);
				squat(0.24F * bend);
				weight(u > 84 ? 0.15F * tie : 0);
			}
			case SettlerEntity.PULL -> { // тягне ручний візок: стоїть між ручками, руки трохи вперед униз — тримають голоблі, налягає вперед;
				// на кожен крок плечі ходять, руки смикає візок на вибоїнах, голова — вперед, на дорогу
				float step = Mth.sin(limbSwing * 0.6662F), move = Math.min(1F, amount * 2.5F);
				float jolt = Mth.sin(limbSwing * 1.9F) * 0.035F * move;
				rightArm.xRot = -0.32F + step * 0.07F * move + jolt;
				leftArm.xRot = -0.32F - step * 0.07F * move + jolt;
				rightArm.yRot = 0.08F;
				leftArm.yRot = -0.08F;
				rightArm.zRot = 0.1F;
				leftArm.zRot = -0.1F;
				rightElbow = -0.38F - jolt * 2;
				leftElbow = -0.38F - jolt * 2;
				upper.xRot = 0.08F + 0.24F * move + Math.abs(step) * 0.03F * move;
				upper.yRot = step * 0.06F * move;
				head.xRot = Math.min(head.xRot, 0.05F) - 0.18F * move;
				squat(0.04F * move);
			}
			case SettlerEntity.LOAD -> { // кидає сніп на віз: нахилився, підхопив — і через плече нагору, з розмаху
				float u = (tt % 46) / 46F;
				float down = u < 0.4F ? PoseBlend.smooth(u / 0.4F) : 1 - PoseBlend.smooth((u - 0.4F) / 0.3F);
				float up = u < 0.45F ? 0 : u < 0.75F ? PoseBlend.smooth((u - 0.45F) / 0.3F) : 1 - PoseBlend.smooth((u - 0.75F) / 0.25F);
				rightArm.xRot = L(L(-0.5F, -1.2F, down), -2.8F, up);
				leftArm.xRot = L(L(-0.5F, -1.15F, down), -2.7F, up);
				rightArm.yRot = -0.2F;
				leftArm.yRot = 0.2F;
				rightElbow = leftElbow = L(-0.4F, -0.2F, up);
				upper.xRot = 0.6F * down - 0.2F * up;
				upper.yRot = 0.25F * up;
				head.xRot = 0.4F * down - 0.35F * up;
				squat(0.28F * down);
			}
			case SettlerEntity.CARRY -> { // коромисло на плечах
				rightArm.xRot = -0.25F;
				leftArm.xRot = -0.25F;
				rightArm.zRot = 2.2F;
				leftArm.zRot = -2.2F;
				upper.zRot = Mth.sin(limbSwing * 0.6662F) * 0.05F;
			}
			case SettlerEntity.WINDOW -> { // визирає у вікно: сперся ліктями на підвіконня, підборіддя на долоні, роздивляється
				float look = Mth.sin(t * 0.021F + e.getId()) * 0.5F;
				upper.xRot = 0.32F;
				rightArm.xRot = leftArm.xRot = -1.45F;
				rightArm.yRot = -0.45F;
				leftArm.yRot = 0.45F;
				rightArm.zRot = 0.05F;
				leftArm.zRot = -0.05F;
				int pose = (int) ((t + e.getId() * 37) / 400) % 3;
				if (pose == 0) {
					// підперла щоку
					rightElbow = -2.2F;
					leftElbow = -1.2F;
					head.zRot = -0.12F;
				} else
					rightElbow = leftElbow = -1.25F;
				head.xRot = -0.15F;
				head.yRot = look;
			}
			case SettlerEntity.EMBROIDER -> { // вишиває на колінах: ліва тримає полотно, права з голкою смикає нитку вгору
				float pull = Math.max(0, Mth.sin(t * 0.22F + e.getId()));
				leftArm.xRot = -0.75F;
				leftArm.yRot = 0.35F;
				leftElbow = -0.9F;
				rightArm.xRot = -0.8F - pull * 0.55F;
				rightArm.yRot = -0.3F;
				rightArm.zRot = pull * 0.18F;
				rightElbow = -1.0F - pull * 0.5F;
				head.xRot = 0.48F;
				upper.xRot += 0.08F;
			}
			case SettlerEntity.COOK -> { // варить біля печі: рогачем горщик посуває, тоді помішує в мисці
				float ck = (t + e.getId() * 13) % 240;
				if (ck < 120) {
					float stir = Mth.sin(t * 0.18F);
					rightArm.xRot = -1.05F + stir * 0.12F;
					leftArm.xRot = -1.0F - stir * 0.12F;
					rightArm.yRot = -0.15F;
					leftArm.yRot = 0.15F;
					rightElbow = leftElbow = -0.35F;
					upper.xRot = 0.18F + stir * 0.06F;
					root.z += stir * 0.5F;
				} else {
					float wv = t * 0.4F;
					leftArm.xRot = -0.8F;
					leftArm.yRot = 0.55F;
					leftElbow = -1.2F;
					rightArm.xRot = -0.85F + Mth.sin(wv) * 0.1F;
					rightArm.yRot = -0.25F + Mth.cos(wv) * 0.2F;
					rightElbow = -1.1F;
					upper.xRot = 0.12F;
				}
				head.xRot = 0.32F;
			}
			case SettlerEntity.SPIN -> { // пряде: веретено в правій, кужіль у лівій
				rightArm.xRot = -0.9F;
				rightArm.yRot = -0.3F + Mth.sin(t * 0.9F) * 0.12F;
				rightArm.zRot = Mth.cos(t * 0.9F) * 0.1F;
				leftArm.xRot = -1.6F;
				leftArm.yRot = 0.4F;
				head.xRot = 0.35F;
			}
			case SettlerEntity.MILK -> { // доїть: присіла, руки по черзі
				float s = Mth.sin(t * 0.6F);
				upper.xRot = 0.65F;
				rightArm.xRot = -0.9F + s * 0.25F;
				leftArm.xRot = -0.9F - s * 0.25F;
				rightLeg.xRot = -1.2F;
				leftLeg.xRot = -1.2F;
				rightLeg.yRot = 0.3F;
				leftLeg.yRot = -0.3F;
				rightKnee = leftKnee = 1.9F;
				rightElbow = -0.5F + s * 0.2F;
				leftElbow = -0.5F - s * 0.2F;
				head.xRot = 0.3F;
			}
			case SettlerEntity.FISH -> { // вудить: вудка вперед, часом підсікає
				float p2 = ((t + e.getId() * 11) % 120) / 120F;
				float jerk = p2 > 0.92F ? Mth.sin((p2 - 0.92F) / 0.08F * Mth.PI) : 0;
				rightArm.xRot = -0.95F - jerk * 1.1F + Mth.sin(t * 0.05F) * 0.04F;
				leftArm.xRot = -0.7F;
				leftArm.yRot = 0.45F;
				head.xRot = 0.15F;
			}
			case SettlerEntity.BAKE -> { // місить тісто: тисне вагою тіла, руки по черзі випрямляються
				float s = Mth.sin(tt * 0.35F);
				upper.xRot = 0.42F + 0.12F * Math.abs(s);
				rightArm.xRot = -1.1F + Math.max(0, s) * 0.35F;
				leftArm.xRot = -1.1F + Math.max(0, -s) * 0.35F;
				rightArm.yRot = -0.25F;
				leftArm.yRot = 0.25F;
				rightElbow = -1.0F + 0.8F * Math.max(0, s);
				leftElbow = -1.0F + 0.8F * Math.max(0, -s);
				head.xRot = 0.35F;
				weight(0.25F * s);
			}
			case SettlerEntity.MUSIC -> music(e, t);
			case SettlerEntity.LEARN -> { // за партою: читає, часом тягне руку
				float p2 = ((t + e.getId() * 17) % 300) / 300F;
				rightArm.xRot = p2 > 0.85F ? -2.9F : -0.95F;
				leftArm.xRot = -0.95F;
				rightArm.yRot = p2 > 0.85F ? 0 : -0.35F;
				leftArm.yRot = 0.35F;
				head.xRot = p2 > 0.85F ? -0.1F : 0.5F;
			}
			case SettlerEntity.EAT -> {
				rightArm.xRot = -0.85F + Mth.sin(t * 0.45F) * 0.12F;
				rightArm.yRot = -0.45F;
				rightElbow = -1.75F + Mth.sin(t * 0.45F) * 0.3F;
				head.xRot = 0.15F;
			}
			case SettlerEntity.PLAY -> play(e, amount, tt);
			case SettlerEntity.SIT -> { // долоні на колінах, часом спирається ліктями й підпирає щоку
				if (riding && (horse || floorSeat))
					break;
				if (riding && atTable) { // за столом: лікті на стільниці, часом підпирає щоку
					float lean = win(tt % 420 - 200, 140, 25);
					rightArm.xRot = -1.15F - 0.35F * lean;
					rightElbow = L(-0.7F, -2.2F, lean);
					head.zRot += 0.15F * lean;
					head.xRot += 0.1F;
					upper.xRot += 0.12F;
					break;
				}
				if (riding && !child && sitVar != 0) {
					if (sitVar == 1) { // руки на коліні
						rightArm.xRot = leftArm.xRot = -0.85F;
						rightArm.yRot = -0.35F;
						leftArm.yRot = 0.2F;
						rightElbow = leftElbow = -0.55F;
					} else if (sitVar == 2) { // руки на лаві, відкинувся
						rightArm.xRot = leftArm.xRot = 0.3F;
						rightArm.zRot = 0.28F;
						leftArm.zRot = -0.28F;
						rightElbow = leftElbow = -0.1F;
						head.xRot -= 0.08F;
					} else { // руки схрестив
						rightArm.xRot = -0.75F;
						leftArm.xRot = -0.7F;
						rightArm.yRot = -0.85F;
						leftArm.yRot = 0.85F;
						rightArm.zRot = 0.1F;
						leftArm.zRot = -0.1F;
						rightElbow = leftElbow = -1.9F;
					}
					head.xRot += Mth.sin(tt * 0.03F) * 0.05F;
					break;
				}
				float lean = win(tt % 500 - 300, 160, 25);
				rightArm.xRot = L(-0.7F, -0.95F, lean);
				leftArm.xRot = -0.7F;
				rightArm.yRot = L(0, -0.3F, lean);
				rightElbow = L(-0.3F, -2.1F, lean);
				leftElbow = -0.3F;
				rightArm.zRot = 0.05F;
				leftArm.zRot = -0.05F;
				upper.xRot += 0.08F + 0.2F * lean;
				head.xRot += 0.1F - 0.15F * lean;
				head.zRot += 0.2F * lean;
			}
			case SettlerEntity.DRINK -> { // п'є: чарка до рота, голову назад; часом — вгору, «будьмо!»
				float p2 = ((t + e.getId() * 13) % 90) / 90F;
				if (p2 < 0.25F) {
					rightArm.xRot = -2.0F - Mth.sin(p2 / 0.25F * Mth.PI) * 0.35F;
					rightArm.yRot = -0.55F;
					head.xRot = -0.35F * Mth.sin(p2 / 0.25F * Mth.PI);
				} else if (p2 > 0.85F) {
					rightArm.xRot = -2.9F;
					rightArm.zRot = 0.15F;
				} else {
					rightArm.xRot = -0.85F + Mth.sin(t * 0.07F) * 0.05F;
					rightArm.yRot = -0.2F;
				}
				leftArm.xRot = riding ? -0.6F : -0.2F;
			}
			case SettlerEntity.DRUNK -> { // спить, розкинувши руки
				rightArm.zRot = 1.1F;
				leftArm.zRot = -0.4F;
				rightLeg.yRot = 0.3F;
				leftLeg.zRot = -0.25F;
				head.yRot = 0.6F;
			}
			case SettlerEntity.SICK -> { // хворий: кашляє в кулак, зігнувся
				float k = Math.max(0, Mth.sin(t * 0.25F)) * (((int) (t / 40 + e.getId()) % 3 == 0) ? 1 : 0);
				rightArm.xRot = -0.8F;
				rightArm.yRot = -0.5F;
				rightElbow = -1.85F;
				upper.xRot = 0.15F + k * 0.3F;
				head.xRot = 0.3F + k * 0.25F;
				leftArm.xRot = -0.5F;
				leftArm.yRot = 0.6F;
			}
			case SettlerEntity.WATER -> { // поливає з відра: нахил, відро вперед і вниз
				float s = Mth.sin(tt * 0.08F);
				rightArm.xRot = -1.2F + s * 0.15F;
				leftArm.xRot = -1.05F + s * 0.15F;
				rightArm.yRot = -0.15F;
				leftArm.yRot = 0.3F;
				rightElbow = -0.3F;
				leftElbow = -0.55F;
				upper.xRot = 0.35F;
				upper.yRot = s * 0.25F;
				head.xRot = 0.5F;
				squat(0.1F);
				weight(0.3F * s);
			}
			case SettlerEntity.SWEEP -> { // мете: обидві руки на держаку, мах з боку в бік, вага за мітлою
				float s = Mth.sin(tt * 0.35F);
				rightArm.xRot = -0.75F;
				leftArm.xRot = -0.95F;
				rightArm.yRot = -0.3F + s * 0.55F;
				leftArm.yRot = 0.2F + s * 0.55F;
				rightElbow = -0.45F;
				leftElbow = -0.65F;
				upper.yRot = s * 0.3F;
				upper.xRot = 0.25F;
				head.xRot = 0.35F;
				squat(0.1F);
				weight(-0.35F * s);
			}
			case SettlerEntity.WASH, SettlerEntity.WINNOW, SettlerEntity.SHEAR_FLOCK -> { // пере: присіла, зігнулась, тре полотно руками
				float s = Mth.sin(tt * 0.5F);
				upper.xRot = 0.5F;
				rightArm.xRot = -1.0F + s * 0.3F;
				leftArm.xRot = -1.0F - s * 0.3F;
				rightArm.yRot = -0.25F;
				leftArm.yRot = 0.25F;
				rightElbow = -0.6F - 0.3F * s;
				leftElbow = -0.6F + 0.3F * s;
				head.xRot = 0.3F;
				squat(0.3F);
				weight(0.15F * s);
			}
			case SettlerEntity.SELL -> { // за прилавком: спирається на нього, показує товар, кличе рукою
				float u = tt % 240, show = win(u - 10, 60, 12), call = win(u - 90, 55, 10);
				rightArm.xRot = L(-0.85F, -1.25F + Mth.sin(t * 0.12F) * 0.08F, show);
				rightArm.yRot = L(-0.15F, -0.3F, show);
				rightElbow = L(-0.15F, -0.9F, show);
				leftArm.xRot = L(-0.85F, -1.5F, call);
				leftArm.yRot = L(0.15F, 0.1F, call);
				leftArm.zRot = -0.25F * Mth.sin(t * 0.6F) * call;
				leftElbow = L(-0.15F, -0.4F - 0.7F * Math.max(0, Mth.sin(t * 0.6F)), call);
				upper.xRot = 0.2F - 0.1F * call;
				head.xRot += Mth.sin(t * 0.2F) * 0.06F;
				// поправляє крам на прилавку: нахилився, обидві руки до речей, переставляє то ліворуч, то праворуч
				float fix = win(u - 165, 65, 12), side = Mth.sin((u - 165) * 0.1F);
				if (fix > 0) {
					rightArm.xRot = L(rightArm.xRot, -1.05F, fix);
					leftArm.xRot = L(leftArm.xRot, -1.05F, fix);
					rightArm.yRot = L(rightArm.yRot, -0.1F + 0.35F * side, fix);
					leftArm.yRot = L(leftArm.yRot, 0.1F + 0.35F * side, fix);
					rightElbow = L(rightElbow, -0.5F, fix);
					leftElbow = L(leftElbow, -0.5F, fix);
					upper.xRot = L(upper.xRot, 0.42F, fix);
					upper.yRot += 0.12F * side * fix;
					head.xRot = L(head.xRot, 0.55F, fix);
				}
			}
			case SettlerEntity.GIVE -> { // ступає назустріч і простягає гостинець обома руками
				rightArm.xRot = -1.3F;
				leftArm.xRot = -1.3F;
				rightArm.yRot = -0.2F;
				leftArm.yRot = 0.2F;
				rightElbow = leftElbow = -0.35F;
				upper.xRot = 0.22F;
				head.xRot = 0.15F;
				rightLeg.xRot -= 0.3F;
				leftLeg.xRot += 0.15F;
			}
			case SettlerEntity.MOURN -> { // голова низько, руки складені, ледь погойдується
				head.xRot = 0.75F;
				upper.xRot = 0.15F + Mth.sin(t * 0.05F) * 0.04F;
				rightArm.xRot = -0.55F;
				leftArm.xRot = -0.55F;
				rightArm.yRot = -0.35F;
				leftArm.yRot = 0.35F;
				rightElbow = leftElbow = -1.2F;
				if (female && (int) (tt / 60) % 2 == 0) { // голосить: долоні до обличчя, хитається
					rightArm.xRot = -1.0F;
					leftArm.xRot = -1.0F;
					rightArm.yRot = -0.35F;
					leftArm.yRot = 0.35F;
					rightElbow = leftElbow = -2.15F;
					upper.xRot = 0.3F + Mth.sin(t * 0.2F) * 0.08F;
					upper.zRot = Mth.sin(t * 0.1F) * 0.06F;
				}
			}
			case SettlerEntity.DIG -> { // копає: ногою вганяє заступ, відважує, відкидає землю вбік
				float u = tt / 36F % 1;
				float push = win(u, 0.32F, 0.08F), lever = win(u - 0.28F, 0.35F, 0.08F), toss = win(u - 0.6F, 0.4F, 0.1F);
				rightArm.xRot = -0.9F + 0.4F * lever - 0.5F * toss;
				leftArm.xRot = -1.1F - 0.2F * lever - 0.3F * toss;
				rightArm.yRot = -0.2F;
				leftArm.yRot = 0.3F + 0.3F * toss;
				rightElbow = -0.5F;
				leftElbow = -0.4F;
				upper.xRot = 0.45F + 0.15F * push - 0.35F * lever;
				upper.yRot = -0.55F * toss;
				head.xRot = 0.3F;
				rightLeg.xRot -= 0.55F * push;
				rightKnee += 0.9F * push;
				squat(0.2F * lever);
			}
			case SettlerEntity.FEED -> { // сипле зерно курам: рука розмахом убік
				float p2 = ((t + e.getId() * 5) % 40) / 40F;
				leftArm.xRot = -0.8F;
				leftArm.yRot = 0.4F;
				rightArm.xRot = -0.7F - Mth.sin(p2 * Mth.PI) * 0.6F;
				rightArm.yRot = -0.8F + p2 * 1.2F;
				head.xRot = 0.4F;
			}
			case SettlerEntity.ARGUE -> { // свариться: трусить кулаком, то наступає, то відхиляється
				float push = Mth.sin(tt * 0.07F);
				rightArm.xRot = -1.5F + Mth.sin(t * 0.9F) * 0.3F;
				rightArm.zRot = 0.2F + Mth.sin(t * 0.3F) * 0.2F;
				rightElbow = -1.2F + Mth.sin(t * 0.9F) * 0.3F;
				leftArm.xRot = -0.9F + Mth.cos(t * 0.37F) * 0.5F;
				leftArm.zRot = -0.4F;
				leftElbow = -0.5F;
				upper.xRot = 0.15F + 0.12F * push;
				head.xRot += Mth.sin(t * 0.5F) * 0.12F - 0.1F * push;
				rightLeg.xRot -= 0.2F * Math.max(0, push);
				if (female) { // руки в боки
					leftArm.xRot = 0.15F;
					leftArm.yRot = 1.5F;
					leftArm.zRot = -0.62F;
					leftElbow = -1.1F;
				}
			}
			case SettlerEntity.SEEDS -> { // лузає насіння: рука до рота й назад
				float p2 = ((t + e.getId() * 9) % 50) / 50F;
				rightArm.xRot = p2 < 0.3F ? -0.85F : -0.5F;
				rightArm.yRot = -0.5F;
				rightElbow = p2 < 0.3F ? -1.85F : -0.6F;
				leftArm.xRot = -0.6F;
				leftArm.yRot = 0.5F;
				head.xRot += p2 < 0.3F ? -0.1F : 0.1F;
			}
			case SettlerEntity.BEAR -> { // несе тіло на руках, під спину й коліна: руки вперед і докупи, корпус відхилений назад від ваги
				float sway = Mth.sin(limbSwing * 0.6662F) * 0.04F;
				rightArm.xRot = -1.0F + sway;
				leftArm.xRot = -1.0F - sway;
				rightArm.yRot = -0.32F;
				leftArm.yRot = 0.32F;
				rightArm.zRot = 0.08F;
				leftArm.zRot = -0.08F;
				upper.xRot = -0.16F;
				upper.zRot = sway * 0.6F;
				head.xRot = 0.5F;
				rightLeg.xRot *= 0.55F;
				leftLeg.xRot *= 0.55F;
			}
			case SettlerEntity.STOOP, SettlerEntity.LAY -> stoop(e, act == SettlerEntity.LAY, age - e.tickCount);
			case SettlerEntity.CLIMB -> {
				// лізе на піч: руки на черені, підтягується, коліно нагору то одне, то друге
				float cy = Mth.sin(age * 0.32F);
				rightArm.xRot = -2.35F + 0.3F * cy;
				leftArm.xRot = -2.35F - 0.3F * cy;
				rightArm.zRot = 0.08F;
				leftArm.zRot = -0.08F;
				rightElbow = -0.7F - 0.3F * Math.max(0, cy);
				leftElbow = -0.7F - 0.3F * Math.max(0, -cy);
				rightLeg.xRot = -1.15F * Math.max(0, cy);
				leftLeg.xRot = -1.15F * Math.max(0, -cy);
				rightKnee = 1.6F * Math.max(0, cy);
				leftKnee = 1.6F * Math.max(0, -cy);
				upper.xRot += 0.45F;
				head.xRot -= 0.35F;
			}
			case SettlerEntity.IDLE -> {
				if (!riding && !child)
					stand(e, female, amount, tt);
			}
			default -> {
			}
		}
		// старі: згорблені, ступають помалу, спираються на ціпок
		if (old && !riding && act != SettlerEntity.SLEEP && act != SettlerEntity.PRAY && act != SettlerEntity.SIT && act != SettlerEntity.LEARN && act != SettlerEntity.DRUNK
				&& act != SettlerEntity.SICK && act != SettlerEntity.SEEDS) {
			upper.xRot += 0.3F;
			head.xRot -= 0.25F;
			rightLeg.xRot *= 0.55F;
			leftLeg.xRot *= 0.55F;
			cane = !female && !child && e.getMainHandItem().isEmpty() && e.getPose() != net.minecraft.world.entity.Pose.SLEEPING && e.lieAmount(age - e.tickCount) <= 0
					&& (act == SettlerEntity.IDLE || act == SettlerEntity.TALK || act == SettlerEntity.GREET || act == SettlerEntity.ARGUE || act == SettlerEntity.FEAR);
			if (cane) {
				// дід із ціпком: ціпок іде вперед разом із лівою ногою, стає на землю, дід на нього спирається
				float a = Math.min(1, amount * 3), sw = Mth.cos(phase) * a;
				canePhase = phase;
				caneWalk = a;
				rightArm.xRot = -0.5F - 0.3F * sw;
				rightArm.yRot = -0.08F;
				rightArm.zRot = 0.12F;
				rightElbow = -0.45F + 0.12F * sw;
				// друга рука в ході — за спиною
				leftArm.xRot = Mth.lerp(a, leftArm.xRot, 0.45F);
				leftArm.yRot = Mth.lerp(a, leftArm.yRot, -0.5F);
				leftArm.zRot = Mth.lerp(a, leftArm.zRot, -0.05F);
				leftElbow = Mth.lerp(a, leftElbow, -0.02F);
				// коли ціпок упирається — плечі осідають на праву руку, голова кивне в такт
				float lean = Math.max(0, sw);
				upper.zRot += 0.06F * lean;
				upper.xRot += 0.05F * lean;
				head.xRot += 0.04F * lean;
			} else if (e.getMainHandItem().isEmpty() && (act == SettlerEntity.IDLE || act == SettlerEntity.TALK) && amount > 0.05F) {
				// баба в дорозі: руки за спиною, а не простягнуті вперед
				float a = Math.min(1, amount * 3);
				rightArm.xRot = Mth.lerp(a, rightArm.xRot, 0.45F);
				rightArm.yRot = Mth.lerp(a, rightArm.yRot, 0.5F);
				leftArm.xRot = Mth.lerp(a, leftArm.xRot, 0.45F);
				leftArm.yRot = Mth.lerp(a, leftArm.yRot, -0.5F);
				rightElbow = Mth.lerp(a, rightElbow, -0.02F);
				leftElbow = Mth.lerp(a, leftElbow, -0.02F);
			}
		}
		// напідпитку: хитається, голова набік
		if (e.tipsy() && act != SettlerEntity.DRUNK && act != SettlerEntity.SLEEP) {
			upper.zRot += Mth.sin(t * 0.09F) * 0.14F;
			head.zRot = Mth.sin(t * 0.07F + 1) * 0.2F;
		}
		// хворий: згорблений, кашляє
		if (e.ill() && act != SettlerEntity.SICK && act != SettlerEntity.SLEEP) {
			upper.xRot += 0.25F;
			head.xRot += 0.2F;
		}
		emotion(e.emotion(), act, t);
		if (e.ghost()) {
			// душа не ступає — пливе: ноги разом, ледь хилитається
			rightLeg.xRot = 0.08F;
			leftLeg.xRot = 0.08F;
			upper.zRot += Mth.sin(t * 0.05F + e.getId()) * 0.05F;
		}
		// лягає / встає: присідає, сідає, відкидається на спину (поворот тіла — у рендерері)
		float lie = e.lieAmount(age - e.tickCount);
		if (lie > 0 && lie < 1 && !e.corpse())
			lieDown(lie, act == SettlerEntity.DRUNK || e.tipsy(), age);
		// за руку з кимось: рука опущена й трохи відведена вбік, до сусіда, не махає
		int hold = e.handHold();
		if (hold >= 0 && !riding && lie <= 0) {
			float sw = Mth.cos(limbSwing * 0.6662F) * 0.06F * amount;
			if ((hold & 1) == 1) {
				rightArm.xRot = -0.16F + sw;
				rightArm.yRot = 0;
				rightArm.zRot = 0.36F;
				rightElbow = -0.2F;
			} else {
				leftArm.xRot = -0.16F - sw;
				leftArm.yRot = 0;
				leftArm.zRot = -0.36F;
				leftElbow = -0.2F;
			}
		}
		gestures(e, st, act, amount, age, lie);
		if (female && !skirt.visible)
			skirt.visible = true;
		// спідниця йде за ногами, коли нахиляється вперед
		if (upper.xRot > 0.6F && !riding)
			skirt.xRot = Math.max(skirt.xRot, upper.xRot * 0.4F);
		skirtFolds(limbSwing, amount);
		mimic(e, act, age);
		gestureFace();
		// плавний перехід з попередньої пози, коли змінився стан
		long key = act | (long) e.emotion() << 6 | (riding ? 1L : 0) << 12 | (e.getPose() == net.minecraft.world.entity.Pose.SLEEPING ? 1L : 0) << 13
				| (e.tipsy() ? 1L : 0) << 14 | (e.ill() ? 1L : 0) << 15 | (e.ghost() ? 1L : 0) << 16 | (cane ? 1L : 0) << 17
				| (horse ? 1L : 0) << 18 | (floorSeat ? 1L : 0) << 19 | (atTable ? 1L : 0) << 20 | (hold >= 0 ? 1L : 0) << 21 | (hold & 1L) << 22;
		float open = face.open, round = face.round;
		pack(st.extras);
		st.blend.apply(key, age, act == SettlerEntity.GREET ? 5 : 9, blendParts, st.extras);
		unpack(st.extras);
		face.open = open;
		face.round = round;
		applyJoints();
		if (cane)
			caneAim();
	}

	/**
	 * Куди дивиться ціпок: рахуємо, де долоня (від стегон через плече й лікоть, у площині кроку), і ставимо кінчик на
	 * землю трохи попереду; у ході кінчик іде вперед разом із рукою, а коли рука вертається — ціпок трохи відривається.
	 */
	private void caneAim() {
		float u = upper.xRot, cu = Mth.cos(u), su = Mth.sin(u);
		float hy = root.y + upper.y, hz = root.z + upper.z;
		float sy = hy + rightArm.y * cu - rightArm.z * su, sz = hz + rightArm.y * su + rightArm.z * cu;
		float a = u + rightArm.xRot, ca = Mth.cos(a), sa = Mth.sin(a);
		float ey = sy + rightFore.y * ca - rightFore.z * sa, ez = sz + rightFore.y * sa + rightFore.z * ca;
		float b = a + rightElbow;
		float gy = ey + 3 * Mth.cos(b), gz = ez + 3 * Mth.sin(b);
		float lift = 1.6F * Math.max(0, -Mth.sin(canePhase)) * caneWalk;
		float ty = 24 - lift, tz = gz - (2.2F + 2.8F * Mth.cos(canePhase) * caneWalk);
		float vy = ty - gy, vz = tz - gz;
		caneLen = Mth.clamp(Mth.sqrt(vy * vy + vz * vz), 8, 20);
		caneRx = (float) Math.atan2(vz, vy) - b;
		caneRz = -(rightArm.zRot + upper.zRot);
	}

	private void pack(float[] ex) {
		ex[0] = rightElbow;
		ex[1] = leftElbow;
		ex[2] = rightKnee;
		ex[3] = leftKnee;
		ex[4] = face.lid;
		ex[5] = face.squint;
		ex[6] = face.browUp;
		ex[7] = face.browTilt;
		ex[8] = face.smile;
		ex[9] = face.tears;
		ex[10] = face.open;
		ex[11] = face.round;
	}

	private void unpack(float[] ex) {
		rightElbow = ex[0];
		leftElbow = ex[1];
		rightKnee = ex[2];
		leftKnee = ex[3];
		face.lid = ex[4];
		face.squint = ex[5];
		face.browUp = ex[6];
		face.browTilt = ex[7];
		face.smile = ex[8];
		face.tears = ex[9];
		face.open = ex[10];
		face.round = ex[11];
	}

	/** Згин коліна за фазою кроку: у махові — сильно (найбільше на початку), після удару п'ятою — ледь пружинить. */
	private static float knee(float psi) {
		psi %= Mth.TWO_PI;
		if (psi < 0)
			psi += Mth.TWO_PI;
		if (psi < Mth.PI)
			return 1.05F * Mth.sin(Mth.PI * (float) Math.pow(psi / Mth.PI, 0.75));
		float u = (psi - Mth.PI) / Mth.PI;
		return u < 0.4F ? 0.22F * Mth.sin(u / 0.4F * Mth.PI) : 0;
	}

	/**
	 * Лягання (u: 0 — стоїть, 1 — лежить; вставання — те саме назад). До 0.45 присідає й сідає, впираючись руками позаду
	 * (ноги вперед), далі відкидається на спину, і ноги випростуються. П'яний при цьому хитається.
	 */
	private void lieDown(float u, boolean drunk, float age) {
		boolean sitting = u < 0.45F;
		float a = PoseBlend.smooth(u / 0.45F), b = PoseBlend.smooth((u - 0.45F) / 0.55F);
		float thigh = sitting ? -1.45F * a : -1.45F * (1 - b);
		float knee = sitting ? 1.9F * Mth.sin(a * Mth.PI) * (1 - 0.5F * a) + 0.35F * a : 0.35F * (1 - b);
		float base = sitting ? 0 : b, support = sitting ? a : 1 - b;
		rightLeg.xRot = thigh + rightLeg.xRot * base;
		leftLeg.xRot = thigh + leftLeg.xRot * base;
		rightLeg.yRot = 0.08F * support + rightLeg.yRot * base;
		leftLeg.yRot = -0.08F * support + leftLeg.yRot * base;
		rightLeg.zRot *= base;
		leftLeg.zRot *= base;
		rightKnee = Math.max(knee, rightKnee * base);
		leftKnee = Math.max(knee, leftKnee * base);
		// руки: упираються в землю позаду, потім — як лежить
		rightArm.xRot = Mth.lerp(support, rightArm.xRot * base, 0.55F);
		leftArm.xRot = Mth.lerp(support, leftArm.xRot * base, 0.55F);
		rightArm.zRot = Mth.lerp(support, rightArm.zRot, 0.3F);
		leftArm.zRot = Mth.lerp(support, leftArm.zRot, -0.3F);
		rightArm.yRot *= base;
		leftArm.yRot *= base;
		rightElbow = Mth.lerp(support, rightElbow, -0.15F);
		leftElbow = Mth.lerp(support, leftElbow, -0.15F);
		upper.xRot = sitting ? 0.45F * Mth.sin(a * Mth.PI) : upper.xRot * b - 0.2F * Mth.sin(b * Mth.PI);
		head.xRot += sitting ? 0.15F * a : 0.35F * Mth.sin(b * Mth.PI);
		skirt.xRot = thigh * 0.85F;
		if (drunk) {
			upper.zRot += (1 - b) * 0.12F * Mth.sin(age * 0.35F);
			head.zRot += (1 - b) * 0.15F * Mth.sin(age * 0.3F + 1);
		}
	}

	/** Яка рука вільна для жесту: права, якщо в ній нічого нема (або обидві зайняті). */
	private static boolean leftFree(SettlerEntity e) {
		HumanoidArm main = e.getMainArm();
		boolean rightBusy = !e.getItemInHand(main == HumanoidArm.RIGHT ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND).isEmpty();
		boolean leftBusy = !e.getItemInHand(main == HumanoidArm.LEFT ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND).isEmpty();
		return rightBusy && !leftBusy;
	}

	/**
	 * Жест поверх того, що житель робить: кивнути, торкнутися шапки, помахати, знизати плечима, посміятися, показати,
	 * почухати потилицю, руку до серця, перехреститися, погрозити кулаком, відмахнутися, ляснути себе по коліну,
	 * потягнутися, приставити долоню до очей, ахнути. Плавно входить і виходить. Коли стоїть без діла — сам собою
	 * часом почухається, потягнеться, переступить з ноги на ногу, роздивиться навкруги.
	 */
	private void gestures(SettlerEntity e, SettlerAnim st, int act, float amount, float age, float lie) {
		int g = e.gestureId();
		float ga = e.gestureAge(age);
		int[] len = SettlerEntity.GESTURE_LEN;
		if (g <= 0 || g >= len.length || ga < 0 || ga > len[g]) {
			g = 0;
			if (act == SettlerEntity.IDLE && amount < 0.05F && !riding && lie <= 0 && !e.ghost()) {
				int id = e.getId();
				float c = (age + id * 97) % 640;
				int[] fid = {SettlerEntity.G_SCRATCH, SettlerEntity.G_SHIFT, SettlerEntity.G_LOOK, SettlerEntity.G_STRETCH, SettlerEntity.G_SHIFT};
				int f = fid[Math.floorMod((int) ((age + id * 97) / 640) + id, fid.length)];
				if (c < len[f]) {
					g = f;
					ga = c;
				}
			}
			if (g == 0)
				return;
		}
		float n = len[g];
		float w = PoseBlend.smooth(ga / 6) * (1 - PoseBlend.smooth((ga - (n - 9)) / 9));
		if (w <= 0)
			return;
		pack(st.extras);
		PoseBlend.read(blendParts, st.extras, st.tmpA);
		boolean left = cane || leftFree(e);
		ModelPart arm = left ? leftArm : rightArm;
		float cx = rightArm.xRot, cy = rightArm.yRot, cz = rightArm.zRot, cpy = rightArm.y, ce = rightElbow;
		float side = left ? -1 : 1;
		boolean hatOn = brim.visible || crown.visible || cap.visible;
		float env = Mth.sin(Mth.clamp(ga / n, 0, 1) * Mth.PI);
		switch (g) {
			case SettlerEntity.G_NOD -> head.xRot += 0.32F * Math.max(0, Mth.sin(ga * 0.55F));
			case SettlerEntity.G_HAT -> {
				float tip = Math.max(0, Mth.sin((ga - 5) * 0.2F));
				if (hatOn) {
					arm.xRot = -2.7F - 0.12F * tip;
					arm.yRot = 0.05F * side;
					arm.zRot = 0.18F * side;
					setElbow(left, -1.05F);
				}
				head.xRot += 0.24F * tip;
				upper.xRot += 0.08F * tip;
			}
			case SettlerEntity.G_WAVE -> {
				arm.xRot = -2.55F;
				arm.yRot = 0;
				arm.zRot = -0.3F * side;
				setElbow(left, -0.6F + Mth.sin(ga * 0.75F) * 0.45F);
			}
			case SettlerEntity.G_SHRUG -> {
				// «а хто його знає»: лікті при боках, долоні розведені в боки, плечі вгору, голова набік
				rightArm.xRot = leftArm.xRot = -0.1F;
				rightArm.yRot = 1.0F;
				leftArm.yRot = -1.0F;
				rightArm.zRot = 0.22F;
				leftArm.zRot = -0.22F;
				rightElbow = leftElbow = -1.2F;
				rightArm.y -= 1.4F * env;
				leftArm.y -= 1.4F * env;
				head.zRot += 0.22F;
				head.xRot -= 0.05F;
			}
			case SettlerEntity.G_LAUGH -> {
				// регоче, тримаючись за живіт: зігнувся, руки на череві, трясеться
				float sh = Mth.sin(ga * 1.5F);
				upper.xRot += 0.22F * env + 0.05F * sh;
				head.xRot -= 0.35F;
				rightArm.xRot = -0.2F + 0.04F * sh;
				leftArm.xRot = -0.2F - 0.04F * sh;
				rightArm.yRot = -0.75F;
				leftArm.yRot = 0.75F;
				rightArm.zRot = 0.1F;
				leftArm.zRot = -0.1F;
				rightElbow = leftElbow = -1.75F;
				root.y += 0.25F * Math.abs(sh);
			}
			case SettlerEntity.G_POINT -> {
				// «он там, бачиш?» — показує вбік і сам туди дивиться
				float u = PoseBlend.smooth(ga / 8F);
				arm.xRot = -1.35F;
				arm.yRot = 0.85F * side * u;
				arm.zRot = 0;
				setElbow(left, -0.12F);
				head.yRot = head.yRot * (1 - u) + 0.7F * side * u;
				upper.yRot += 0.15F * side * u;
			}
			case SettlerEntity.G_WHISPER -> {
				// плітка «по секрету»: нахилився, долоня біля рота
				arm.xRot = -0.85F;
				arm.yRot = -0.85F * side;
				arm.zRot = 0.1F * side;
				setElbow(left, -2.25F);
				upper.xRot += 0.2F * env;
				head.xRot += 0.12F * env;
				head.zRot += 0.18F * side * env;
			}
			case SettlerEntity.G_SCRATCH -> {
				arm.xRot = -2.85F;
				arm.yRot = -0.2F * side;
				arm.zRot = 0.45F * side;
				setElbow(left, -1.85F + Mth.sin(ga * 1.4F) * 0.18F);
				head.xRot += 0.12F;
				head.zRot -= 0.15F * side;
			}
			case SettlerEntity.G_HEART -> {
				arm.xRot = -0.55F;
				arm.yRot = -0.75F * side;
				arm.zRot = 0.1F * side;
				setElbow(left, -1.45F);
				upper.xRot += 0.3F * env;
				head.xRot += 0.25F * env;
			}
			case SettlerEntity.G_CROSS -> cross(e.culture() == Culture.TATAR ? arm : rightArm, false, ga);
			case SettlerEntity.G_FIST -> {
				// погрожує кулаком угору біля голови, друга рука в бік
				ModelPart o = left ? rightArm : leftArm;
				arm.xRot = -2.0F + 0.18F * Mth.sin(ga * 1.1F);
				arm.yRot = 0;
				arm.zRot = -0.35F * side;
				setElbow(left, -1.55F);
				o.xRot = 0.15F;
				o.zRot = 0.75F * -side;
				o.yRot = 0.5F * side;
				setElbow(!left, -1.3F);
				upper.xRot += 0.08F;
				head.xRot += 0.08F;
			}
			case SettlerEntity.G_DISMISS -> {
				// «та ну тебе!» — махнув рукою донизу й убік, відвернувся
				float u = PoseBlend.smooth((ga - 6) / 6F);
				arm.xRot = -0.75F + 0.65F * u;
				arm.yRot = -0.35F * side * (1 - u);
				arm.zRot = 0.55F * side * u;
				setElbow(left, -1.7F + 1.5F * u);
				head.yRot += 0.45F * -side * u;
				head.xRot -= 0.15F * u;
				head.zRot += 0.1F * -side * u;
			}
			case SettlerEntity.G_SLAP -> {
				// від сміху ляскає себе по коліну: зігнувся, рука б'є по стегну
				float hit = Math.abs(Mth.sin(ga * 0.42F));
				arm.xRot = -0.25F - 0.55F * hit;
				arm.yRot = -0.15F * side;
				arm.zRot = 0.05F * side;
				setElbow(left, -0.2F - 0.9F * hit);
				upper.xRot += 0.38F * env;
				head.xRot -= 0.3F;
				root.y += 0.2F * hit;
			}
			case SettlerEntity.G_STRETCH -> {
				rightArm.xRot = leftArm.xRot = -2.95F;
				rightArm.yRot = leftArm.yRot = 0;
				rightArm.zRot = -0.3F;
				leftArm.zRot = 0.3F;
				rightElbow = leftElbow = -0.35F;
				upper.xRot -= 0.18F;
				head.xRot -= 0.35F;
				root.y -= 0.4F * env;
			}
			case SettlerEntity.G_LOOK -> {
				arm.xRot = -2.35F;
				arm.yRot = -0.3F * side;
				arm.zRot = 0.5F * side;
				setElbow(left, -1.7F);
				head.xRot -= 0.12F;
				head.yRot += 0.55F * Mth.sin(ga * 0.07F);
			}
			case SettlerEntity.G_SHIFT -> {
				// переступив з ноги на ногу: вага на одну, друга розслаблена в коліні
				float s2 = (e.getId() + (int) (age / 640)) % 2 == 0 ? 1 : -1, dx = 0.7F * s2;
				root.x += dx;
				rightLeg.zRot += dx / 12;
				leftLeg.zRot += dx / 12;
				upper.zRot -= 0.06F * s2;
				head.zRot += 0.05F * s2;
				if (s2 > 0) {
					leftKnee = Math.max(leftKnee, 0.32F);
					leftLeg.xRot -= 0.1F;
				} else {
					rightKnee = Math.max(rightKnee, 0.32F);
					rightLeg.xRot -= 0.1F;
				}
			}
			case SettlerEntity.G_GASP -> {
				// «ой лишенько!» — сахнувся назад, долоні до щік
				rightArm.xRot = leftArm.xRot = -0.55F;
				rightArm.yRot = -0.55F;
				leftArm.yRot = 0.55F;
				rightArm.zRot = 0.08F;
				leftArm.zRot = -0.08F;
				rightElbow = leftElbow = -2.3F;
				head.xRot -= 0.1F;
				upper.xRot -= 0.12F * env;
				root.z += 0.8F * env;
			}
			case SettlerEntity.G_HUG -> {
				// обійми: обидві руки вперед і всередину, обхопити; трохи нахилився до того, кого обіймає
				rightArm.xRot = leftArm.xRot = -1.42F;
				rightArm.yRot = -0.62F;
				leftArm.yRot = 0.62F;
				rightArm.zRot = 0.12F;
				leftArm.zRot = -0.12F;
				rightElbow = leftElbow = -0.95F - 0.15F * env;
				upper.xRot += 0.12F * env;
				head.xRot += 0.1F * env;
				head.zRot += 0.15F * env;
			}
			case SettlerEntity.G_KNOCK -> {
				// стукає в двері кісточками: рука перед собою на рівні голови, лікоть смикається
				arm.xRot = -1.75F;
				arm.yRot = -0.15F * side;
				arm.zRot = 0;
				setElbow(left, -1.25F + 0.55F * Math.abs(Mth.sin(ga * 0.9F)));
				head.xRot -= 0.05F;
			}
			case SettlerEntity.G_SHOVE -> {
				// штурхнув обома руками в груди: руки з ліктів різко вперед, корпус услід
				float u = PoseBlend.smooth(ga / 6F);
				rightArm.xRot = leftArm.xRot = -0.7F - 0.8F * u;
				rightArm.yRot = -0.2F;
				leftArm.yRot = 0.2F;
				rightArm.zRot = leftArm.zRot = 0;
				rightElbow = leftElbow = -1.6F + 1.45F * u;
				upper.xRot += 0.22F * u;
				root.z -= 0.6F * u;
			}
			case SettlerEntity.G_SCOLD -> {
				// сварить пальцем: рука вгору перед собою, палець хитається, друга — в бік
				ModelPart o = left ? rightArm : leftArm;
				arm.xRot = -1.95F;
				arm.yRot = -0.1F * side;
				arm.zRot = 0.22F * side * Mth.sin(ga * 0.8F);
				setElbow(left, -1.35F);
				o.xRot = 0.15F;
				o.zRot = 0.75F * -side;
				o.yRot = 0.5F * side;
				setElbow(!left, -1.3F);
				head.xRot += 0.06F;
				head.zRot += 0.08F * Mth.sin(ga * 0.8F);
			}
			case SettlerEntity.G_COUNT -> {
				// жмуриться (піжмурки): долоні на очах, голова схилена, ледь погойдується в лад рахунку
				rightArm.xRot = leftArm.xRot = -1.05F;
				rightArm.yRot = -0.62F;
				leftArm.yRot = 0.62F;
				rightArm.zRot = 0.05F;
				leftArm.zRot = -0.05F;
				rightElbow = leftElbow = -2.35F;
				head.xRot += 0.3F;
				upper.xRot += 0.12F + 0.04F * Mth.sin(ga * 0.3F);
			}
			case SettlerEntity.G_TAG -> {
				// «квач!» — рука блискавично вперед, торкнутися
				float u = Mth.sin(Mth.clamp(ga / 16F, 0, 1) * Mth.PI);
				arm.xRot = -1.5F * u;
				arm.yRot = -0.2F * side * u;
				arm.zRot = 0;
				setElbow(left, -0.1F);
				upper.xRot += 0.18F * u;
			}
			default -> {
			}
		}
		if (cane) {
			rightArm.xRot = cx;
			rightArm.yRot = cy;
			rightArm.zRot = cz;
			rightArm.y = cpy;
			rightElbow = ce;
		}
		pack(st.extras);
		PoseBlend.read(blendParts, st.extras, st.tmpB);
		for (int i = 0; i < st.tmpA.length; i++)
			st.tmpB[i] = st.tmpA[i] + (st.tmpB[i] - st.tmpA[i]) * w;
		PoseBlend.write(st.tmpB, blendParts, st.extras);
		unpack(st.extras);
		gestureNow = g;
		gestureW = w;
		gestureT = ga;
	}

	/** Хреститься правою рукою: чоло, живіт, праве плече, ліве — і вклоняється. */
	private void cross(ModelPart arm, boolean left, float ga) {
		float[][] k = {{0, -0.4F, -0.2F, -0.6F}, {7, -1.3F, -0.35F, -2.2F}, {13, -0.6F, -0.45F, -1.5F}, {19, -0.85F, -0.15F, -2.05F}, {25, -0.85F, -0.8F, -2.1F},
				{32, -0.55F, -0.5F, -1.4F}};
		int i = 0;
		while (i < k.length - 2 && ga > k[i + 1][0])
			i++;
		float u = PoseBlend.smooth((ga - k[i][0]) / (k[i + 1][0] - k[i][0]));
		arm.xRot = Mth.lerp(u, k[i][1], k[i + 1][1]);
		arm.yRot = Mth.lerp(u, k[i][2], k[i + 1][2]);
		arm.zRot = 0.05F;
		setElbow(left, Mth.lerp(u, k[i][3], k[i + 1][3]));
		float bow = ga > 26 ? Mth.sin(Mth.clamp((ga - 26) / 18F, 0, 1) * Mth.PI) : 0;
		upper.xRot += 0.4F * bow;
		head.xRot += 0.3F * bow;
	}

	/** Обличчя до жесту (сміх, гнів, подив, позіхання...) — з тією ж вагою, що й рух. */
	private void gestureFace() {
		if (gestureNow == 0)
			return;
		float w = gestureW, ga = gestureT;
		switch (gestureNow) {
			case SettlerEntity.G_LAUGH, SettlerEntity.G_SLAP -> {
				face.smile = Mth.lerp(w, face.smile, 1);
				face.squint = Mth.lerp(w, face.squint, 0.7F);
				face.open = Math.max(face.open, w * (0.35F + 0.3F * Math.abs(Mth.sin(ga * 1.5F))));
			}
			case SettlerEntity.G_FIST -> {
				face.browTilt = Mth.lerp(w, face.browTilt, 0.9F);
				face.browUp = Mth.lerp(w, face.browUp, -0.3F);
				face.smile = Mth.lerp(w, face.smile, -0.6F);
			}
			case SettlerEntity.G_GASP -> {
				face.browUp = Mth.lerp(w, face.browUp, 0.9F);
				face.open = Math.max(face.open, 0.6F * w);
				face.round = Math.max(face.round, w);
			}
			case SettlerEntity.G_CROSS, SettlerEntity.G_HEART -> {
				face.lid = Math.max(face.lid, 0.4F * w);
				face.browTilt = Mth.lerp(w, face.browTilt, -0.4F);
			}
			case SettlerEntity.G_STRETCH -> {
				float y = w * Mth.sin(Mth.clamp(ga / 52F, 0, 1) * Mth.PI);
				face.open = Math.max(face.open, 0.8F * y);
				face.round = Math.max(face.round, 0.7F * y);
				face.lid = Math.max(face.lid, 0.6F * y);
			}
			case SettlerEntity.G_SHRUG -> {
				face.browUp = Mth.lerp(w, face.browUp, 0.6F);
				face.smile = Mth.lerp(w, face.smile, -0.25F);
			}
			case SettlerEntity.G_HAT, SettlerEntity.G_WAVE, SettlerEntity.G_NOD -> face.smile = Mth.lerp(w, face.smile, 0.5F);
			case SettlerEntity.G_DISMISS -> {
				face.smile = Mth.lerp(w, face.smile, -0.3F);
				face.browUp = Mth.lerp(w, face.browUp, 0.3F);
			}
			case SettlerEntity.G_SCRATCH -> face.browTilt = Mth.lerp(w, face.browTilt, -0.3F);
			case SettlerEntity.G_WHISPER -> {
				face.squint = Mth.lerp(w, face.squint, 0.45F);
				face.smile = Mth.lerp(w, face.smile, 0.3F);
				face.browUp = Mth.lerp(w, face.browUp, 0.35F);
			}
			case SettlerEntity.G_POINT -> face.browUp = Mth.lerp(w, face.browUp, 0.4F);
			case SettlerEntity.G_LOOK -> face.squint = Mth.lerp(w, face.squint, 0.6F);
			case SettlerEntity.G_HUG, SettlerEntity.G_TAG -> {
				face.smile = Mth.lerp(w, face.smile, 0.9F);
				face.squint = Mth.lerp(w, face.squint, 0.4F);
			}
			case SettlerEntity.G_SHOVE, SettlerEntity.G_SCOLD -> {
				face.browTilt = Mth.lerp(w, face.browTilt, 0.9F);
				face.smile = Mth.lerp(w, face.smile, -0.5F);
			}
			case SettlerEntity.G_COUNT -> face.lid = Math.max(face.lid, w);
			case SettlerEntity.G_KNOCK -> face.browUp = Mth.lerp(w, face.browUp, 0.3F);
			default -> {
			}
		}
	}

	/**
	 * Міміка: кліпає (кожен у своєму ритмі), спить із заплющеними очима, говорить — рот за звуками репліки (голосні —
	 * відкритий, о/у — округлий, м/б/п — стулений), співає, жує; радість — усмішка й примружені очі, гнів — брови до
	 * носа, журба й плач — брови вгору до носа, кутики вниз, сльози; переляк — брови вгору, рот відкритий.
	 */
	private void mimic(SettlerEntity e, int act, float age) {
		int id = e.getId();
		int period = 70 + Math.floorMod(id * 37, 60);
		float bp = (age + id * 13) % period;
		if (bp < 3)
			face.lid = Math.max(face.lid, bp < 1 || bp >= 2 ? 0.6F : 1F);
		boolean asleep = act == SettlerEntity.SLEEP || act == SettlerEntity.DRUNK || e.getPose() == net.minecraft.world.entity.Pose.SLEEPING;
		// вдача: веселі ледь усміхаються, похмурі хмурять брови
		float cheer = e.cheer();
		face.smile = (cheer - 0.5F) * 0.5F;
		if (cheer < 0.22F)
			face.browTilt = 0.25F;
		if (asleep)
			face.lid = 1;
		else if (e.tipsy())
			face.lid = Math.max(face.lid, 0.45F);
		switch (act) {
			case SettlerEntity.SING -> {
				face.open = 0.45F + 0.4F * Math.abs(Mth.sin(age * 0.21F));
				face.round = 0.3F + 0.3F * Mth.sin(age * 0.13F);
				face.browUp = 0.3F;
				face.lid = Math.max(face.lid, 0.3F);
			}
			case SettlerEntity.EAT, SettlerEntity.SEEDS -> face.open = Math.max(0, Mth.sin(age * 0.6F)) * 0.35F;
			case SettlerEntity.FEAR -> {
				face.browUp = 0.8F;
				face.open = 0.6F;
				face.round = 0.8F;
			}
			case SettlerEntity.ARGUE -> {
				face.browTilt = 0.9F;
				face.browUp = -0.3F;
				face.smile = -0.7F;
				face.open = 0.25F + 0.35F * Math.abs(Mth.sin(age * 0.5F));
			}
			case SettlerEntity.MOURN, SettlerEntity.SICK -> {
				face.browTilt = -0.8F;
				face.smile = -0.6F;
				face.lid = Math.max(face.lid, 0.35F);
			}
			case SettlerEntity.PRAY -> face.lid = Math.max(face.lid, 0.7F);
			case SettlerEntity.DANCE, SettlerEntity.PLAY -> {
				face.smile = 0.8F;
				face.squint = 0.4F;
			}
			default -> {
			}
		}
		switch (e.emotion()) {
			case Emotions.JOY -> {
				face.smile = 1;
				face.squint = 0.6F;
				face.browUp = 0.3F;
			}
			case Emotions.ANGER -> {
				face.browTilt = 1;
				face.browUp = -0.35F;
				face.smile = -0.8F;
			}
			case Emotions.CRY -> {
				face.browTilt = -1;
				face.smile = -1;
				face.lid = Math.max(face.lid, 0.4F);
				face.tears = 0.3F + 0.7F * ((age * 0.03F) % 1);
			}
			default -> {
			}
		}
		// говорить: рот за звуками
		float mouth = e.mouthAt(age);
		if (mouth >= 0) {
			face.open = Math.max(face.open * 0.5F, mouth);
			face.round = e.mouthRound(age);
			face.browUp += 0.15F * mouth;
		}
	}

	private static final float SKIRT_STEP = 0.6F;

	/**
	 * Привітання — тією рукою, що вільна (у правій вила чи кошик — шапку знімає лівою; обидві зайняті — лише кланяється).
	 * Чоловік у шапці: тягнеться до шапки, знімає, відводить убік з поклоном, тримає, надіває назад — і знову, якщо
	 * вітається довше. Жінки, старі й татари — рука до серця з поклоном; без шапки — махає з ліктя.
	 */
	private void greet(SettlerEntity e, Culture c, boolean old, boolean female, float age, float t) {
		HumanoidArm main = e.getMainArm();
		boolean rightBusy = !e.getItemInHand(main == HumanoidArm.RIGHT ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND).isEmpty();
		boolean leftBusy = !e.getItemInHand(main == HumanoidArm.LEFT ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND).isEmpty();
		boolean useLeft = rightBusy && !leftBusy, bothBusy = rightBusy && leftBusy;
		ModelPart arm = useLeft ? leftArm : rightArm;
		float side = useLeft ? -1 : 1;
		float g = e.actAge(age) % 160;
		boolean hatOn = brim.visible || crown.visible || cap.visible;
		face.smile = 0.6F;
		if (c == Culture.TATAR || old || female || bothBusy) {
			// поклін: рука до серця (якщо вільна)
			float b = Math.min(1F, (Mth.sin(t * 0.12F) + 1F) * 0.8F);
			upper.xRot = 0.45F * b;
			head.xRot += 0.25F * b;
			if (!bothBusy) {
				arm.xRot = -0.55F;
				arm.yRot = -0.75F * side;
				arm.zRot = 0.1F * side;
				setElbow(useLeft, -1.45F);
			}
			return;
		}
		if (!hatOn) {
			// махає рукою — з ліктя
			arm.xRot = -2.5F;
			arm.zRot = -0.25F * side;
			setElbow(useLeft, -0.55F + Mth.sin(t * 0.7F) * 0.45F);
			upper.xRot = 0.05F;
			face.browUp = 0.4F;
			return;
		}
		// ключові пози: 0 — спокій, 8 — рука на шапці, 18 — шапку відведено, 40 — ще тримає, 50 — знову на голові, 60 — спокій
		float rest = arm.xRot, sx, sy, sz, el, bow;
		boolean inHand;
		if (g < 8) {
			float s = smooth(g / 8);
			sx = Mth.lerp(s, rest, -2.75F);
			sy = 0;
			sz = Mth.lerp(s, 0.05F, 0.15F);
			el = Mth.lerp(s, -0.12F, -1.0F);
			bow = 0;
			inHand = false;
		} else if (g < 18) {
			float s = smooth((g - 8) / 10);
			sx = Mth.lerp(s, -2.75F, -1.75F);
			sy = Mth.lerp(s, 0, 0.55F);
			sz = Mth.lerp(s, 0.15F, -0.6F);
			el = Mth.lerp(s, -1.0F, -0.55F);
			bow = s;
			inHand = true;
		} else if (g < 40) {
			sx = -1.75F + Mth.sin(t * 0.15F) * 0.04F;
			sy = 0.55F;
			sz = -0.6F;
			el = -0.55F;
			bow = 1;
			inHand = true;
		} else if (g < 50) {
			float s = smooth((g - 40) / 10);
			sx = Mth.lerp(s, -1.75F, -2.75F);
			sy = Mth.lerp(s, 0.55F, 0);
			sz = Mth.lerp(s, -0.6F, 0.15F);
			el = Mth.lerp(s, -0.55F, -1.0F);
			bow = 1 - s;
			inHand = true;
		} else if (g < 60) {
			float s = smooth((g - 50) / 10);
			sx = Mth.lerp(s, -2.75F, rest);
			sy = 0;
			sz = Mth.lerp(s, 0.15F, 0.05F);
			el = Mth.lerp(s, -1.0F, -0.12F);
			bow = 0;
			inHand = false;
		} else
			return;
		arm.xRot = sx;
		arm.yRot = sy * side;
		arm.zRot = sz * side;
		setElbow(useLeft, el);
		upper.xRot = 0.28F * bow;
		head.xRot += 0.2F * bow;
		if (inHand) {
			(useLeft ? leftBrim : handBrim).visible = brim.visible;
			(useLeft ? leftCrown : handCrown).visible = crown.visible;
			(useLeft ? leftCap : handCap).visible = cap.visible;
			brim.visible = crown.visible = cap.visible = false;
		}
	}

	private void setElbow(boolean left, float bend) {
		if (left)
			leftElbow = bend;
		else
			rightElbow = bend;
	}

	/** Поставити шарніри ліктів після всіх поз (згин обмежено, щоб передпліччя не входило в плече). */
	private void applyJoints() {
		rightElbow = Mth.clamp(rightElbow, -2.3F, 1.6F);
		leftElbow = Mth.clamp(leftElbow, -2.3F, 1.6F);
		rightKnee = Mth.clamp(rightKnee, -0.05F, 2.3F);
		leftKnee = Mth.clamp(leftKnee, -0.05F, 2.3F);
		elbow(rightFore, rArm, rightElbow);
		elbow(leftFore, lArm, leftElbow);
	}

	/**
	 * Спідниця за ногами, з мінімальною «фізикою». Кожна нога завжди всередині своєї поли: передня пола повернута так
	 * само або більше вперед, ніж передня нога (тому ногу ніколи не видно крізь тканину спереду), задня — назад за задньою;
	 * середній шар закриває бік, коли поли розходяться. Тканина трохи запізнюється: коли нога вже йде назад, пола ще
	 * летить уперед (беремо крок «на мить раніше»), а на бігу задня пола віється.
	 */
	private void skirtFolds(float limbSwing, float amount) {
		skirtFront.visible = skirtBack.visible = skirt.visible;
		if (!skirt.visible)
			return;
		float lag = 0;
		if (!riding && amount > 0.01F)
			lag = Mth.clamp(Math.abs(Mth.cos(limbSwing * 0.6662F - 0.55F) * 1.2F * amount * 0.75F), 0, SKIRT_STEP);
		float fwd = Math.min(Math.min(rightLeg.xRot, leftLeg.xRot), skirt.xRot), back = Math.max(Math.max(rightLeg.xRot, leftLeg.xRot), skirt.xRot);
		fwd = Math.min(fwd, -lag) - skirtFlare;
		back = Math.max(back, lag) + (amount > 0.75F && !riding ? 0.1F : 0) + skirtFlare;
		float sway = Mth.sin(limbSwing * 0.6662F) * 0.035F * amount;
		for (ModelPart fold : new ModelPart[] {skirtFront, skirtBack}) {
			fold.x = skirt.x;
			fold.y = skirt.y;
			fold.z = skirt.z;
			fold.yRot = skirt.yRot;
		}
		skirtFront.xRot = fwd;
		skirtBack.xRot = back;
		skirtFront.zRot = skirt.zRot + sway;
		skirtBack.zRot = skirt.zRot - sway;
		skirt.xRot = (fwd + back) * 0.5F;
	}

	private static float L(float a, float b, float w) {
		return a + (b - a) * w;
	}

	/** Вага руху у вікні [0, len]: плавно входить і виходить за `in`. */
	private static float win(float u, float len, float in) {
		if (u <= 0 || u >= len)
			return 0;
		return PoseBlend.smooth(Math.min(u, len - u) / in);
	}

	/** Ритм зусилля: повільний замах (1 — угорі), швидкий удар (0 — внизу). u — фаза в циклах. */
	private static float effort(float u, float strike) {
		u -= Mth.floor(u);
		float up = 1 - strike;
		return u < up ? PoseBlend.smooth(u / up) : 1 - PoseBlend.smooth((u - up) / strike);
	}

	/**
	 * Корчмар за шинквасом — той самий цикл, що на сервері (BarWork): наливає з бочки, ставить пляшку, протирає,
	 * переставляє, ховає за спину, бере нові з-під шинквасу, натирає порожню чи пригублює.
	 */
	private void bar(float t) {
		int ph = net.mcreator.mythologyolenchik.settlement.BarWork.phase(entId, smithAge);
		float u = net.mcreator.mythologyolenchik.settlement.BarWork.local(smithAge), n = net.mcreator.mythologyolenchik.settlement.BarWork.length(ph);
		float in = win(u, n, 14);
		switch (ph) {
			case net.mcreator.mythologyolenchik.settlement.BarWork.FILL -> {
				// права тримає пляшку під краном, ліва крутить чіп; дивиться, як ллється
				float pour = win(u - 70, 90, 12);
				rightArm.xRot = L(-0.3F, -0.85F, in);
				rightArm.yRot = L(0, -0.15F, in);
				rightElbow = L(-0.12F, -0.75F, in);
				leftArm.xRot = L(-0.3F, -1.25F, in);
				leftArm.yRot = L(0, 0.3F, in);
				leftElbow = L(-0.12F, -0.5F, in);
				leftArm.zRot = -0.25F * pour + 0.05F * Mth.sin(u * 0.4F) * pour;
				upper.xRot = 0.22F * in;
				head.xRot = L(0, 0.55F, in);
				rightArm.xRot -= 0.06F * pour * Mth.sin(u * 0.2F);
			}
			case net.mcreator.mythologyolenchik.settlement.BarWork.PLACE -> {
				// нахиляється й ставить пляшку на шинквас; рука повертається порожня
				float reach = win(u, 80, 22);
				rightArm.xRot = L(-0.85F, -1.2F, reach);
				rightArm.yRot = -0.1F;
				rightElbow = L(-0.9F, -0.12F, reach);
				upper.xRot = 0.1F + 0.3F * reach;
				head.xRot = 0.35F + 0.15F * reach;
				leftArm.xRot = -0.25F;
			}
			case net.mcreator.mythologyolenchik.settlement.BarWork.WIPE, net.mcreator.mythologyolenchik.settlement.BarWork.POLISH -> {
				boolean polish = ph == net.mcreator.mythologyolenchik.settlement.BarWork.POLISH;
				float mug = polish ? in : 0, a = t * 0.3F, w = polish ? 1 : in;
				rightArm.xRot = L(-0.3F, L(-0.95F + Mth.cos(a) * 0.18F, -0.8F, mug), w);
				rightArm.yRot = L(0, L(-0.15F + Mth.sin(a) * 0.3F, -0.45F, mug), w);
				rightElbow = L(-0.12F, L(-0.55F + 0.25F * Mth.sin(a), -1.6F + 0.2F * Mth.sin(t * 0.9F), mug), w);
				leftArm.xRot = L(-0.3F, L(-0.7F, -0.8F, mug), w);
				leftArm.yRot = L(0, L(0.15F, 0.45F, mug), w);
				leftElbow = L(-0.12F, L(-0.05F, -1.6F, mug), w);
				upper.xRot = L(0, L(0.38F, 0.05F, mug), w);
				upper.yRot = 0.08F * Mth.sin(a) * (1 - mug) * w;
				head.xRot = L(0, L(0.2F, 0.35F, mug), w);
				weight(0.3F * Mth.sin(a) * (1 - mug) * w);
			}
			case net.mcreator.mythologyolenchik.settlement.BarWork.SWAP -> {
				// бере, підносить до очей проти світла, крутить — і ставить в інше місце
				float take = win(u, 45, 14), look = win(u - 40, 65, 14), back = win(u - 95, 25, 8);
				rightArm.xRot = -1.15F * take + -1.55F * look + -1.15F * back;
				rightArm.yRot = -0.35F * back + 0.2F * look;
				rightElbow = -0.2F * take - 1.75F * look - 0.25F * back;
				rightArm.zRot = 0.12F * look * Mth.sin(u * 0.35F);
				head.xRot = 0.4F * (take + back) - 0.15F * look;
				head.yRot += 0.15F * look;
				upper.xRot = 0.25F * (take + back);
			}
			case net.mcreator.mythologyolenchik.settlement.BarWork.HIDE -> {
				// пляшку за спину, сам — ніби нічого: роззирається
				float hide = win(u, n, 18);
				rightArm.xRot = L(-0.3F, 0.75F, hide);
				rightArm.zRot = 0.35F * hide;
				rightElbow = L(-0.12F, -0.9F, hide);
				upper.yRot = -0.12F * hide;
				head.yRot += 0.55F * Mth.sin(u * 0.045F) * hide;
				head.xRot = -0.08F * hide;
				leftArm.xRot = -0.15F * hide;
			}
			case net.mcreator.mythologyolenchik.settlement.BarWork.TAKE -> {
				// присідає під шинквас і дістає нові пляшки
				float down = win(u, n, 26);
				squat(0.7F * down);
				upper.xRot += 0.35F * down;
				upper.yRot = 0.35F * down;
				rightArm.xRot = -0.75F * down - 0.25F * win(u - 60, 30, 8);
				rightElbow = -0.3F * down;
				leftArm.xRot = -0.4F * down;
				head.xRot = 0.5F * down;
			}
			case net.mcreator.mythologyolenchik.settlement.BarWork.DRINK -> {
				// озирнувся — і ковток, ще ковток; тоді витирає вуса рукавом
				float glance = win(u, 50, 12), sip = win(u - 45, 150, 16), wipe = win(u - 195, 55, 12);
				head.yRot += 0.6F * glance * Mth.sin(u * 0.12F);
				rightArm.xRot = L(-0.85F, -2.05F, sip) * (1 - glance * 0.3F);
				rightArm.yRot = -0.45F * sip;
				rightElbow = L(-0.9F, -1.95F, sip);
				head.xRot = L(0.1F, -0.5F, sip) - 0.05F * sip * Mth.sin(u * 0.25F);
				upper.xRot = -0.08F * sip;
				leftArm.xRot = L(-0.2F, -1.55F, wipe);
				leftArm.yRot = 0.6F * wipe;
				leftElbow = L(-0.12F, -1.9F, wipe);
				leftArm.zRot = -0.1F * wipe * Mth.sin(u * 0.5F);
			}
			default -> {
			}
		}
	}

	/** Присісти: стегна вперед, коліна вдвічі більше, тіло нижче — ступні лишаються на місці. */
	private void squat(float a) {
		if (riding || a <= 0)
			return;
		rightLeg.xRot -= a;
		leftLeg.xRot -= a;
		rightKnee += 2 * a;
		leftKnee += 2 * a;
		root.y += 12 * (1 - Mth.cos(a));
		upper.xRot += a * 0.5F;
	}

	/** Перенести вагу вбік (dx у пікселях): стегна зсуваються, ступні на місці, плечі — назустріч. */
	private void weight(float dx) {
		if (riding)
			return;
		root.x += dx;
		rightLeg.zRot += dx / 12;
		leftLeg.zRot += dx / 12;
		upper.zRot -= dx * 0.06F;
	}

	/**
	 * Робота за ремеслом. Кожна — з ритмом зусилля (замах повільніший за удар), ліктями й колінами, перенесенням ваги
	 * і перепочинками: хлібороб випростується й витирає чоло, мельник зав'язує мішок і закидає на плече, священник
	 * перегортає сторінки й благословляє, шинкар протирає стіл і чарки, знахарка нахиляється по зілля й розглядає його.
	 */
	private void pottery(SettlerEntity potter, float partial) {
		WheelEntity wheel = null;
		var feet = potter.blockPosition();
		for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			if (potter.level().getBlockEntity(feet.relative(direction)) instanceof WheelEntity nearby
					&& nearby.beingWorkedBy(potter.getUUID())) {
				wheel = nearby;
				break;
			}
		}
		if (wheel == null) return;
		float age = wheel.npcAge(partial);
		float[] profile = wheel.npcProfile(age);
		float shaping = PotteryForm.clamp((age - WheelEntity.NPC_CLAY) / (WheelEntity.NPC_SHAPE - WheelEntity.NPC_CLAY), 0, 1);
		float press = PotteryForm.ease((age - 4) / 17);
		float withdraw = PotteryForm.ease((age - WheelEntity.NPC_POLISH) / 31);
		float rim = PotteryForm.ease((age - WheelEntity.NPC_SHAPE) / 23);
		float handLevel = PotteryForm.ease(shaping) * profile[0] / 14.6F;
		float width = PotteryForm.radius(profile, shaping) / 7.35F;
		float sway = Mth.sin(age * .25F) * .075F * (1 - withdraw);
		float reach = press * (1 - withdraw);
		rightArm.xRot = -.27F - reach * (.52F + .48F * handLevel) + sway;
		leftArm.xRot = -.28F - reach * (.49F + .46F * handLevel) - sway - rim * reach * .15F;
		rightArm.yRot = -reach * (.44F - .29F * width);
		leftArm.yRot = reach * (.44F - .29F * width);
		rightArm.zRot = .13F + reach * .04F;
		leftArm.zRot = -.13F - reach * .04F;
		rightElbow = -.45F - reach * (.6F - .28F * handLevel);
		leftElbow = -.45F - reach * (.56F - .20F * handLevel + rim * .16F);
		head.xRot = .28F + .22F * reach - .13F * handLevel;
		upper.xRot = .17F + reach * (.18F - .2F * handLevel);
		squat(.22F);
	}

	private void work(Profession p, Culture c, float t, boolean female) {
		switch (p) {
			case FARMER -> { // сапає: замах — удар — підтягнути землю; часом випростується й витирає чоло
				float rest = win(t % 420 - 340, 70, 14), u = t / 34F % 1;
				float k = effort(u, 0.22F), pull = u < 0.2F ? Mth.sin(u / 0.2F * Mth.PI) : 0;
				rightArm.xRot = L(L(-0.75F, -2.15F, k) + 0.25F * pull, -2.1F, rest);
				rightArm.yRot = L(-0.1F, -0.45F + 0.25F * Mth.sin(t * 0.3F), rest);
				rightElbow = L(L(-0.25F, -1.1F, k) - 0.3F * pull, -2.0F, rest);
				leftArm.xRot = L(L(-0.6F, -1.85F, k) + 0.25F * pull, -0.5F, rest);
				leftArm.yRot = 0.3F;
				leftElbow = L(L(-0.35F, -1.2F, k) - 0.3F * pull, -0.6F, rest);
				upper.xRot = L(L(0.5F, 0.12F, k), -0.08F, rest);
				head.xRot = L(0.15F + 0.1F * k, -0.15F, rest);
				squat(0.12F * (1 - k) * (1 - rest));
				rightLeg.xRot -= 0.25F;
				leftLeg.xRot += 0.2F;
			}
			case SMITH, GYPSY -> {
				if (p == Profession.GYPSY && female) { // ворожить по долоні: ліва тримає чужу руку, права водить по лініях
					leftArm.xRot = -1.15F;
					leftArm.yRot = 0.2F;
					leftElbow = -0.5F;
					rightArm.xRot = -1.0F + 0.05F * Mth.sin(t * 0.6F);
					rightArm.yRot = -0.15F + 0.12F * Mth.sin(t * 0.21F);
					rightElbow = -0.85F;
					head.xRot = 0.5F;
					head.zRot = 0.1F * Mth.sin(t * 0.04F);
					upper.xRot = 0.15F;
				} else if (smithAge < 0) {
					float k = Math.abs(Mth.sin(t * 0.32F));
					rightArm.xRot = -2.5F + k * 1.7F;
					rightArm.zRot = 0.05F;
					rightElbow = -0.25F - 0.9F * (1 - k);
					leftArm.xRot = -0.65F;
					leftArm.yRot = 0.3F;
					leftElbow = -0.5F;
					upper.xRot = 0.18F + k * 0.1F;
					head.xRot = 0.4F;
				} else if (smithAge < SettlerAnim.PLACE) {
					// бере заготовку й кладе на ковадло, молот піднімає
					float u = PoseBlend.smooth(smithAge / SettlerAnim.PLACE);
					leftArm.xRot = Mth.lerp(u, -0.2F, -0.78F) - 0.35F * Mth.sin(u * Mth.PI);
					leftArm.yRot = 0.3F * u;
					leftElbow = -0.5F - 0.6F * Mth.sin(u * Mth.PI);
					rightArm.xRot = Mth.lerp(u, -0.35F, -2.075F);
					rightElbow = Mth.lerp(u, -0.3F, -1.0F);
					upper.xRot = 0.1F + 0.15F * u;
					head.xRot = 0.45F;
				} else {
					// замах (лікоть зігнутий) — удар (рука пряма), ліва тримає заготовку і ледь здригається
					float k = SettlerAnim.hammer(smithAge);
					rightArm.xRot = -2.5F + k * 1.7F;
					rightArm.zRot = 0.05F;
					rightElbow = -0.25F - 0.9F * (1 - k);
					leftArm.xRot = -0.78F + 0.04F * k;
					leftArm.yRot = 0.3F;
					leftElbow = -0.5F;
					upper.xRot = 0.18F + k * 0.12F;
					upper.yRot = -0.06F * k;
					head.xRot = 0.45F;
					rightKnee = leftKnee = 0.12F * k;
					root.y += 0.3F * k;
				}
			}
			case MILLER -> { // нахилившись, зав'язує мішок — тоді закидає його на праве плече, хилячись від ваги
				float u = t % 300, lift = win(u - 150, 150, 25), tie = 1 - lift, s = Mth.sin(t * 0.45F);
				rightArm.xRot = L(-0.55F, -2.7F, lift);
				rightArm.yRot = L(-0.25F + 0.2F * s, -0.2F, lift);
				rightElbow = L(-0.8F, -2.1F, lift);
				leftArm.xRot = L(-0.55F, -0.35F, lift);
				leftArm.yRot = L(0.25F + 0.2F * s, 0, lift);
				leftElbow = L(-0.8F, -0.2F, lift);
				upper.xRot = L(0.7F, 0.05F, lift);
				upper.zRot = 0.1F * lift;
				head.xRot = L(0.2F, -0.05F, lift);
				head.zRot = 0.12F * lift;
				squat(0.25F * tie);
				weight(0.5F * lift);
			}
			case WEAVER -> { // вишиває: ліва тримає п'яльці, права коле голкою й витягує нитку широким рухом
				float u = t / 40F % 1, pull = u > 0.5F ? Mth.sin((u - 0.5F) / 0.5F * Mth.PI) : 0, push = u < 0.5F ? Mth.sin(u / 0.5F * Mth.PI) : 0;
				leftArm.xRot = -1.0F;
				leftArm.yRot = 0.35F;
				leftElbow = -1.05F;
				rightArm.xRot = -1.0F - 0.55F * pull + 0.1F * push;
				rightArm.yRot = -0.35F + 0.55F * pull;
				rightElbow = -1.1F + 0.75F * pull - 0.15F * push;
				head.xRot = 0.45F - 0.15F * pull;
				head.yRot += 0.15F * pull;
				upper.xRot = 0.12F;
			}
			case PRIEST -> { // читає: книга на лівій долоні, очі по рядках; перегортає сторінки; часом благословляє
				float u = t % 420;
				leftArm.xRot = -0.95F;
				leftArm.yRot = 0.4F;
				leftElbow = -1.25F;
				rightArm.xRot = -0.85F;
				rightArm.yRot = -0.3F;
				rightElbow = -1.1F;
				head.xRot = 0.45F;
				head.yRot += 0.12F * Mth.sin(t * 0.12F);
				float pg = win(u % 140 - 110, 25, 6);
				book = c != Culture.TATAR;
				bookFlip = Mth.clamp((u % 140 - 112) / 20F, 0, 1);
				rightArm.yRot += 0.5F * pg;
				rightArm.xRot -= 0.15F * pg;
				float bl = win(u - 300, 90, 15);
				if (bl > 0 && c != Culture.TATAR) {
					float q = (u - 300) / 90F;
					float x = q < 0.5F ? -1.55F - 0.35F * Mth.cos(q / 0.5F * Mth.PI) : -1.4F;
					float y = q < 0.5F ? -0.05F : -0.025F + 0.33F * Mth.cos((q - 0.5F) / 0.5F * Mth.PI);
					rightArm.xRot = L(rightArm.xRot, x, bl);
					rightArm.yRot = L(rightArm.yRot, y, bl);
					rightElbow = L(rightElbow, -0.6F, bl);
					head.xRot = L(head.xRot, 0.05F, bl);
				}
			}
			case INNKEEPER -> {
				if (smithAge >= 0 && c != Culture.TATAR) {
					bar(t);
					break;
				}
				// протирає стіл колами, спершись лівою; часом протирає чарку біля грудей
				float mug = win(t % 360 - 250, 100, 15), a = t * 0.3F;
				rightArm.xRot = L(-0.95F + Mth.cos(a) * 0.18F, -0.8F, mug);
				rightArm.yRot = L(-0.15F + Mth.sin(a) * 0.3F, -0.45F, mug);
				rightElbow = L(-0.55F + 0.25F * Mth.sin(a), -1.6F + 0.2F * Mth.sin(t * 0.9F), mug);
				leftArm.xRot = L(-0.7F, -0.8F, mug);
				leftArm.yRot = L(0.15F, 0.45F, mug);
				leftElbow = L(-0.05F, -1.6F, mug);
				upper.xRot = L(0.38F, 0.05F, mug);
				upper.yRot = 0.08F * Mth.sin(a) * (1 - mug);
				head.xRot = L(0.2F, 0.35F, mug);
				weight(0.3F * Mth.sin(a) * (1 - mug));
			}
			case BEEKEEPER, HERBALIST -> { // нахиляється по зілля (по рамку), а тоді розглядає зблизька
				float u = t % 200, bend = win(u, 70, 18), look = win(u - 60, 80, 15);
				rightArm.xRot = L(L(-0.3F, -0.75F + 0.12F * Mth.sin(u * 0.4F), bend), -1.15F, look);
				rightArm.yRot = L(0, -0.35F, look);
				rightElbow = L(L(-0.15F, -0.2F, bend), -1.7F, look);
				leftArm.xRot = -0.55F;
				leftArm.yRot = 0.3F;
				leftElbow = -0.9F;
				squat(0.35F * bend);
				upper.xRot += 0.55F * bend;
				head.xRot = L(0.2F + 0.2F * bend, 0.25F, look);
				head.yRot -= 0.15F * look;
			}
			case FISHER -> { // лагодить сітку: в'яже вузлики, часом рвучко затягує
				float u = t / 50F % 1, tight = u > 0.85F ? Mth.sin((u - 0.85F) / 0.15F * Mth.PI) : 0, knot = Mth.sin(t * 0.8F);
				rightArm.xRot = -0.95F + 0.08F * knot;
				rightArm.yRot = -0.3F + 0.1F * Mth.cos(t * 0.8F) + 0.35F * tight;
				leftArm.xRot = -0.95F;
				leftArm.yRot = 0.3F - 0.3F * tight;
				rightElbow = leftElbow = -1.05F + 0.4F * tight;
				head.xRot = 0.45F;
				upper.xRot = 0.12F;
			}
			case COOPER -> { // набиває обручі: ліва тримає набійку, права б'є; переступає довкола бочки
				float k = effort(t / 26F, 0.25F);
				upper.xRot = 0.5F + 0.12F * (1 - k);
				rightArm.xRot = L(-0.6F, -2.0F, k);
				rightArm.yRot = -0.1F;
				rightElbow = L(-0.3F, -1.35F, k);
				leftArm.xRot = -0.9F;
				leftArm.yRot = 0.3F;
				leftElbow = -0.55F;
				head.xRot = 0.2F;
				squat(0.15F);
				weight(0.4F * Mth.sin(t / 156F * Mth.TWO_PI));
			}
			case SHOEMAKER -> { // шиє чобіт: коле шилом, витягує дратву високо вгору
				float u = t / 30F % 1, pull = u > 0.55F ? Mth.sin((u - 0.55F) / 0.45F * Mth.PI) : 0, stab = u < 0.3F ? Mth.sin(u / 0.3F * Mth.PI) : 0;
				leftArm.xRot = -0.9F;
				leftArm.yRot = 0.35F;
				leftElbow = -1.3F;
				rightArm.xRot = -0.85F - 0.85F * pull + 0.1F * stab;
				rightArm.yRot = -0.25F + 0.5F * pull;
				rightElbow = -1.25F + 0.95F * pull;
				head.xRot = 0.5F - 0.1F * pull;
				upper.xRot = 0.2F;
			}
			case CARPENTER -> { // стругає рубанком: обидві руки на рубанку, довгий поштовх від себе всім тілом, повернути назад; часом здуває стружку й міряє оком дошку
				float u = t / 32F % 1, push = u < 0.6F ? Mth.sin(u / 0.6F * Mth.HALF_PI) : 1 - (u - 0.6F) / 0.4F, look = win(t % 360 - 290, 60, 12);
				push = Mth.clamp(push, 0, 1);
				float reach = L(push, 0.3F, look);
				upper.xRot = L(0.35F, 0.12F, look) + 0.25F * reach;
				rightArm.xRot = -0.75F - 0.55F * reach;
				leftArm.xRot = -0.85F - 0.55F * reach;
				rightArm.yRot = -0.15F;
				leftArm.yRot = 0.2F;
				rightElbow = -0.9F + 0.6F * reach;
				leftElbow = -0.95F + 0.6F * reach;
				head.xRot = L(0.45F, 0.05F, look);
				head.yRot += 0.35F * look * Mth.sin(t * 0.05F);
				weight(0.6F * reach - 0.3F);
			}
			case TAILOR -> { // кроїть і шиє: ліва притримує полотно, права то веде ножицями, то коле голкою й тягне нитку вбік
				float phase = t % 400, cut = win(phase - 0, 140, 14), u = t / 26F % 1;
				float pull = u > 0.5F ? Mth.sin((u - 0.5F) / 0.5F * Mth.PI) : 0, snip = Mth.sin(t * 0.9F) * 0.5F + 0.5F;
				leftArm.xRot = -0.8F;
				leftArm.yRot = 0.3F;
				leftElbow = -1.1F;
				rightArm.xRot = L(-0.85F - 0.35F * pull, -0.95F, cut);
				rightArm.yRot = L(-0.2F - 0.55F * pull, -0.05F + 0.25F * (phase % 140 / 140F), cut);
				rightElbow = L(-1.2F + 0.7F * pull, -0.7F - 0.12F * snip, cut);
				head.xRot = 0.55F;
				head.yRot += L(-0.15F * pull, 0.1F, cut);
				upper.xRot = 0.25F;
			}
			case BASKETMAKER -> { // плете кошик: присів, кошик між колін, руки по черзі проводять лозину довкола — вгору, вниз, тугенько притягти
				float u = t / 22F % 1, w = Mth.sin(u * Mth.TWO_PI), tug = win(t % 180 - 150, 26, 6);
				squat(0.55F);
				upper.xRot = 0.45F;
				rightArm.xRot = -0.65F + 0.25F * w - 0.3F * tug;
				leftArm.xRot = -0.65F - 0.25F * w - 0.3F * tug;
				rightArm.yRot = -0.25F + 0.2F * Mth.cos(u * Mth.TWO_PI);
				leftArm.yRot = 0.25F + 0.2F * Mth.cos(u * Mth.TWO_PI);
				rightElbow = -1.0F + 0.2F * w + 0.4F * tug;
				leftElbow = -1.0F - 0.2F * w + 0.4F * tug;
				head.xRot = 0.6F;
			}
			case TEACHER -> { // книга в лівій, права жестикулює; часом показує пальцем на дошку
				float u = t % 240, point = win(u - 120, 90, 14);
				leftArm.xRot = -0.95F;
				leftArm.yRot = 0.4F;
				leftElbow = -1.2F;
				rightArm.xRot = L(-0.6F + 0.2F * Mth.sin(t * 0.15F), -1.65F + 0.1F * Mth.sin(u * 0.3F), point);
				rightArm.yRot = L(0, 0.65F, point);
				rightArm.zRot = L(0.15F, 0, point);
				rightElbow = L(-0.9F + 0.3F * Mth.sin(t * 0.2F), -0.05F, point);
				head.xRot = 0.1F + 0.05F * Mth.sin(t * 0.25F);
				head.yRot += 0.45F * point;
			}
			case SHEPHERD, CHUMAK -> { // руки складені на ціпку, погляд блукає, переступає; часом свисне в пальці
				float whistle = win(t % 360 - 260, 60, 10);
				rightArm.xRot = L(-0.85F, -1.1F, whistle);
				rightArm.yRot = L(-0.35F, -0.5F, whistle);
				rightElbow = L(-1.4F, -2.15F, whistle);
				leftArm.xRot = -0.85F;
				leftArm.yRot = 0.35F;
				leftElbow = -1.4F;
				head.yRot += Mth.sin(t * 0.03F) * 0.6F * (1 - whistle);
				head.xRot = L(head.xRot, -0.15F, whistle);
				weight(0.5F * Mth.sin(t * 0.012F));
			}
			case HOSTLER -> { // чистить коня: ліва на кінському боці, права — довгими махами щіткою
				float u = t / 30F % 1, s = u < 0.65F ? PoseBlend.smooth(u / 0.65F) : 1 - PoseBlend.smooth((u - 0.65F) / 0.35F);
				leftArm.xRot = -1.2F;
				leftArm.yRot = 0.25F;
				leftElbow = -0.3F;
				rightArm.xRot = -1.3F + 0.15F * s;
				rightArm.yRot = -0.1F + 0.5F * s;
				rightElbow = -1.2F + 0.9F * s;
				upper.yRot = 0.15F * s;
				upper.xRot = 0.1F;
				head.xRot = 0.15F;
				weight(0.35F * s);
			}
			default -> { // руки за спиною
				rightArm.xRot = 0.35F;
				leftArm.xRot = 0.35F;
				rightArm.zRot = -0.25F;
				leftArm.zRot = 0.25F;
			}
		}
	}

	/** Гра на інструменті: кобза чи бандура поперек грудей, скрипка під бородою, трембіта вгору, ліра з корбою. */
	private void music(SettlerEntity e, float t) {
		var item = e.getMainHandItem().getItem();
		if (item == DecorBlocks.SKRYPKA) {
			leftArm.xRot = -1.9F;
			leftArm.yRot = 0.55F;
			rightArm.xRot = -1.3F;
			rightArm.yRot = -0.3F + Mth.sin(t * 0.3F) * 0.45F;
			head.zRot = 0.3F;
			head.xRot = 0.15F;
		} else if (item == DecorBlocks.TREMBITA) {
			rightArm.xRot = -1.75F;
			leftArm.xRot = -1.75F;
			rightArm.yRot = -0.2F;
			leftArm.yRot = 0.2F;
			head.xRot = -0.45F;
			upper.xRot = -0.12F;
		} else if (item == DecorBlocks.LIRA) {
			leftArm.xRot = -0.85F;
			leftArm.yRot = 0.35F;
			leftArm.zRot = -Mth.sin(t * 0.5F) * 0.06F;
			rightArm.xRot = -0.9F + Mth.sin(t * 0.4F) * 0.3F;
			rightArm.zRot = Mth.cos(t * 0.4F) * 0.3F;
			head.xRot = 0.25F;
		} else {
			// кобза: ліва тримає гриф, права перебирає струни
			leftArm.xRot = -1.15F;
			leftArm.yRot = 0.75F;
			rightArm.xRot = -0.75F + Mth.sin(t * 0.8F) * 0.12F;
			rightArm.yRot = -0.45F;
			head.xRot = 0.2F;
			head.yRot += Mth.sin(t * 0.04F) * 0.3F;
		}
	}

	/** Радість — підскакує, гнів — руки в боки й хитає головою, плач — затуляє обличчя. */
	private void emotion(int em, int act, float t) {
		if (em == Emotions.NONE || act == SettlerEntity.SLEEP || act == SettlerEntity.PRAY || act == SettlerEntity.MUSIC || act == SettlerEntity.DANCE)
			return;
		boolean free = act == SettlerEntity.IDLE || act == SettlerEntity.TALK || act == SettlerEntity.GREET || act == SettlerEntity.SIT || act == SettlerEntity.FEAR;
		switch (em) {
			case Emotions.JOY -> {
				upper.y -= Math.abs(Mth.sin(t * 0.45F)) * 0.9F;
				head.xRot -= 0.15F;
				if (free) {
					rightArm.xRot = -2.5F + Mth.sin(t * 0.45F) * 0.3F;
					rightArm.zRot = 0.35F;
				}
			}
			case Emotions.ANGER -> {
				head.yRot += Mth.sin(t * 0.9F) * 0.35F;
				if (free) {
					rightArm.xRot = -0.35F;
					leftArm.xRot = -0.35F;
					rightArm.zRot = 0.95F;
					leftArm.zRot = -0.95F;
					upper.xRot = -0.08F;
				}
			}
			case Emotions.CRY -> {
				head.xRot = 0.55F;
				upper.xRot = Math.max(upper.xRot, 0.25F);
				upper.zRot += Mth.sin(t * 1.1F) * 0.025F;
				if (free) {
					rightArm.xRot = -2.2F;
					rightArm.yRot = -0.55F;
					leftArm.xRot = -2.0F;
					leftArm.yRot = 0.55F;
				}
			}
			default -> {
			}
		}
	}

	private void pray(Culture c, float t, int id) {
		if (c == Culture.TATAR) {
			// намаз: стоїть — поклін — знову стоїть
			float phase = ((t + id * 13) % 200) / 200F;
			float bow = phase < 0.25F ? 0 : phase < 0.45F ? (phase - 0.25F) / 0.2F : phase < 0.7F ? 1 : phase < 0.9F ? 1 - (phase - 0.7F) / 0.2F : 0;
			upper.xRot = bow * 1.35F;
			rightArm.xRot = -0.3F - bow * 0.9F;
			leftArm.xRot = -0.3F - bow * 0.9F;
			rightArm.yRot = -0.2F;
			leftArm.yRot = 0.2F;
			head.xRot = 0.2F;
			return;
		}
		// складені руки, голова схилена; зрідка хреститься й кланяється
		rightArm.xRot = -0.6F;
		leftArm.xRot = -0.6F;
		rightElbow = leftElbow = -1.1F;
		rightArm.yRot = -0.5F;
		leftArm.yRot = 0.5F;
		head.xRot = 0.4F;
		float p = ((t + id * 7) % 160) / 160F;
		if (p > 0.8F) {
			float b = Mth.sin((p - 0.8F) / 0.2F * Mth.PI);
			upper.xRot = b * 0.55F;
			rightArm.xRot = -0.9F - b * 0.3F;
			rightElbow = -1.5F;
			rightArm.yRot = -0.2F;
		}
	}

	private void arms(float w, float rx, float ry, float rz, float re, float lx, float ly, float lz, float le) {
		rightArm.xRot = L(rightArm.xRot, rx, w);
		rightArm.yRot = L(rightArm.yRot, ry, w);
		rightArm.zRot = L(rightArm.zRot, rz, w);
		rightElbow = L(rightElbow, re, w);
		leftArm.xRot = L(leftArm.xRot, lx, w);
		leftArm.yRot = L(leftArm.yRot, ly, w);
		leftArm.zRot = L(leftArm.zRot, lz, w);
		leftElbow = L(leftElbow, le, w);
	}

	/** Руки в боки. */
	private void akimbo(float w) {
		arms(w, 0.15F, -1.5F, 0.62F, -1.1F, 0.15F, 1.5F, -0.62F, -1.1F);
	}

	/** Руки за спиною, долоня в долоню (лікті назад). */
	private void behindBack(float w) {
		arms(w, 0.6F, 1.0F, 0.52F, 1.4F, 0.6F, -1.0F, -0.52F, 1.4F);
	}

	/**
	 * Стоїть без діла — кожен по-своєму: чоловіки здебільшого закладають руки за спину чи схрещують на грудях, хтось
	 * бере руки в боки; жінки складають руки на поясі чи під грудьми. Вага помалу переходить з ноги на ногу. Коли рушає —
	 * руки плавно відпускає.
	 */
	private void stand(SettlerEntity e, boolean female, float amount, float t) {
		float w = 1 - PoseBlend.smooth(amount / 0.15F);
		if (w <= 0)
			return;
		int style = Math.floorMod(e.getId() * 7 + (int) (t / 2400), 4);
		if (female)
			switch (style) {
				case 0, 1 -> arms(w, -0.42F, -0.32F, 0.05F, -1.15F, -0.42F, 0.32F, -0.05F, -1.15F);
				case 2 -> arms(w, -0.55F, -0.7F, 0.1F, -1.75F, -0.5F, 0.7F, -0.1F, -1.75F);
				default -> akimbo(w);
			}
		else
			switch (style) {
				case 0, 1 -> behindBack(w);
				case 2 -> arms(w, -0.75F, -0.85F, 0.1F, -1.9F, -0.7F, 0.85F, -0.1F, -1.9F);
				default -> akimbo(w);
			}
		weight(0.35F * Mth.sin(t * 0.013F) * w);
	}

	/**
	 * Спів. Колядник — зі смолоскипом (зіркою) високо в руці; дівчата — рука на грудях, друга розкрита; чоловіки — руки
	 * в боки, часом рука вгору. Гурт гойдається в такт разом (від спільного часу, а не кожен свого).
	 */
	private void sing(SettlerEntity e, boolean female, float age) {
		float sway = Mth.sin(age * 0.06F);
		if (e.getMainHandItem().is(net.minecraft.world.item.Items.TORCH)) {
			arms(1, -2.5F + 0.1F * sway, 0, 0.1F * Mth.sin(age * 0.2F), -0.35F, -0.5F, 0.4F, 0, -1.3F);
		} else if (female) {
			arms(1, -0.55F, -0.75F, 0.1F, -1.45F, -0.6F + 0.15F * sway, -0.4F, -0.3F, -0.4F);
		} else {
			akimbo(1);
			float up = win((age + e.getId() * 31) % 240 - 150, 80, 15);
			arms(up, -2.3F + 0.15F * sway, 0.2F, 0.2F, -0.4F, leftArm.xRot, leftArm.yRot, leftArm.zRot, leftElbow);
		}
		upper.zRot += sway * 0.07F;
		head.zRot += sway * 0.12F;
		head.xRot -= 0.25F;
		weight(0.4F * sway);
	}

	/** Діти граються: класики на одній нозі, ладушки, або носяться й підстрибують. */
	private void play(SettlerEntity e, float amount, float t) {
		float still = 1 - PoseBlend.smooth(amount / 0.3F);
		int game = Math.floorMod(e.getId() + (int) (t / 1200), 3);
		if (game == 2 || still <= 0) {
			float s = Mth.cos(t * 0.6F);
			arms(1, s * 1.4F - 0.5F, 0, 0.4F, -0.5F, -s * 1.4F - 0.5F, 0, -0.4F, -0.5F);
			root.y -= 1.5F * Math.abs(Mth.sin(t * 0.6F)) * still;
			return;
		}
		if (game == 0) { // класики: стрибає на одній нозі, руки для рівноваги
			float hop = Math.max(0, Mth.sin(t * 0.3F));
			arms(still, -0.3F, 0, 0.7F, -0.4F, -0.3F, 0, -0.7F, -0.4F);
			rightLeg.xRot = L(rightLeg.xRot, 0.15F, still);
			rightKnee = L(rightKnee, 1.4F, still);
			leftKnee = L(leftKnee, 0.4F * (1 - hop), still);
			root.y -= 2.2F * hop * still;
			upper.xRot += 0.1F * still;
		} else { // ладушки: плесь у долоні, підгинає коліна
			float c = 0.5F + 0.5F * Mth.sin(t * 0.5F);
			arms(still, -1.3F, -0.1F - 0.4F * c, 0, -1.0F, -1.3F, 0.1F + 0.4F * c, 0, -1.0F);
			squat(0.1F * (1 - c) * still);
			head.zRot += 0.1F * Mth.sin(t * 0.25F) * still;
		}
	}

	/**
	 * Танці. Українці-чоловіки — гопак: присядки з викиданням ніг, руки на грудях чи врозліт, потім стрибки-розніжки.
	 * Жінки — коломийка (дрібний крок, хусткою над головою, рука в боці, кружляє — аж спідниця розлітається) чи хоровод
	 * (руки в сторони — «за руки з сусідками», крок убік). Татари — хайтарма: руки в сторони, одна вища, кисті грають,
	 * повільно повертається. Нордійці — кільце з притупуванням. Діти — підстрибують і плескають.
	 */
	private void dance(SettlerEntity e, boolean female, Culture c, float t) {
		int style = Math.floorMod(e.getId(), 3);
		if (e.child()) {
			float c2 = 0.5F + 0.5F * Mth.sin(t * 0.8F);
			arms(1, -1.3F, -0.1F - 0.35F * c2, 0, -0.9F, -1.3F, 0.1F + 0.35F * c2, 0, -0.9F);
			root.y -= 2.0F * Math.abs(Mth.sin(t * 0.4F));
			rightKnee = leftKnee = 0.5F * Math.abs(Mth.cos(t * 0.4F));
			return;
		}
		if (c == Culture.TATAR) {
			float sw = PoseBlend.smooth(0.5F + 0.5F * Mth.sin(t * 0.05F) * 2), wr = Mth.sin(t * 0.5F);
			arms(1, -0.4F, 0, L(1.0F, 1.6F, sw) + 0.08F * wr, -0.6F, -0.4F, 0, -L(1.6F, 1.0F, sw) - 0.08F * wr, -0.6F);
			rightLeg.xRot += 0.25F * Mth.sin(t * 0.7F);
			leftLeg.xRot -= 0.25F * Mth.sin(t * 0.7F);
			root.yRot = 0.6F * Mth.sin(t * 0.03F);
			if (!female)
				squat(0.2F);
			skirtFlare = female ? 0.15F : 0;
			head.zRot += 0.1F * Mth.sin(t * 0.05F);
			return;
		}
		if (c == Culture.NORD) {
			float s = Mth.sin(t * 0.3F);
			arms(1, -0.25F, 0, 1.25F, -0.9F, -0.25F, 0, -1.25F, -0.9F);
			rightLeg.zRot += 0.45F * Math.max(0, s);
			leftLeg.zRot -= 0.45F * Math.max(0, -s);
			root.y -= 1.2F * Math.abs(s);
			weight(0.6F * s);
			return;
		}
		if (!female && c.ukrainian && style != 2) {
			// гопак
			float u = t % 220, beat = t * 0.32F, s = Mth.sin(beat);
			float prys = win(u + 30, 170, 25), jump = win(u - 140, 80, 12);
			if (style == 0)
				arms(1, -0.75F, -0.85F, 0.1F, -1.9F, -0.7F, 0.85F, -0.1F, -1.9F);
			else
				arms(1, -0.2F, 0, 1.35F, -0.2F, -0.2F, 0, -1.35F, -0.2F);
			if (prys > 0) {
				float kr = Math.max(0, s), kl = Math.max(0, -s);
				squat(0.55F * prys);
				rightLeg.xRot -= 0.9F * kr * prys;
				rightKnee -= 1.1F * kr * prys;
				leftLeg.xRot -= 0.9F * kl * prys;
				leftKnee -= 1.1F * kl * prys;
				root.y += 0.6F * Math.abs(Mth.cos(beat)) * prys;
				upper.xRot -= 0.3F * prys;
			}
			if (jump > 0) {
				float q = ((u - 140) % 40) / 40F, h = Mth.sin(q * Mth.PI);
				root.y -= 4.5F * h * jump;
				rightLeg.zRot += 0.85F * h * jump;
				leftLeg.zRot -= 0.85F * h * jump;
				rightLeg.xRot -= 0.5F * h * jump;
				leftLeg.xRot -= 0.5F * h * jump;
				arms(h * jump, -0.3F, 0, 2.5F, -0.2F, -0.3F, 0, -2.5F, -0.2F);
			}
			head.xRot -= 0.1F;
			return;
		}
		if (style == 2 || e.getMainHandItem().is(net.mcreator.mythologyolenchik.settlement.SettlementContent.wreath)) {
			// хоровод: руки в сторони — «за руки з сусідами», крок убік і приставити
			float s = Mth.sin(t * 0.15F);
			arms(1, -0.25F, 0, 0.95F, -0.25F, -0.25F, 0, -0.95F, -0.25F);
			rightLeg.zRot += 0.2F * Math.max(0, s);
			leftLeg.zRot -= 0.2F * Math.max(0, -s);
			weight(0.6F * s);
			head.zRot += 0.1F * s;
			return;
		}
		// коломийка: хусточкою над головою, друга рука в боці, дрібний крок; кружляє раз на кілька тактів
		float u = t % 240, spin = PoseBlend.smooth((u - 150) / 60F);
		akimbo(1);
		arms(1, -2.6F, 0, 0.3F + 0.3F * Mth.sin(t * 0.4F), -0.5F, leftArm.xRot, leftArm.yRot, leftArm.zRot, leftElbow);
		float st = Mth.sin(t * 0.6F);
		rightLeg.xRot += 0.35F * st;
		leftLeg.xRot -= 0.35F * st;
		rightKnee += 0.4F * Math.max(0, st);
		leftKnee += 0.4F * Math.max(0, -st);
		root.y += 0.5F * Math.abs(Mth.cos(t * 0.6F));
		if (u > 150 && u < 210) {
			root.yRot = Mth.TWO_PI * spin;
			float sp = Mth.sin((u - 150) / 60F * Mth.PI);
			skirtFlare = 0.45F * sp;
			arms(sp, -2.6F, 0, 0.3F, -0.4F, -2.6F, 0, -0.3F, -0.4F);
		}
		upper.zRot += 0.06F * st;
	}

	@Override
	public void translateToHand(HumanoidArm arm, PoseStack pose) {
		root.translateAndRotate(pose);
		upper.translateAndRotate(pose);
		boolean left = arm == HumanoidArm.LEFT;
		(left ? leftArm : rightArm).translateAndRotate(pose);
		(left ? leftFore : rightFore).translateAndRotate(pose);
		(left ? leftForeIn : rightForeIn).translateAndRotate(pose);
	}
}
