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

import net.mcreator.mythologyolenchik.entity.DomovykEntity;

/**
 * Модель Домовика: згорблений сивий дід у вишитій сорочці, з поясом, у личаках, з люлькою.
 * ЗГЕНЕРОВАНО скриптом blockbench/domovyk_gen.py (там же domovyk.bbmodel для Blockbench).
 */
public class DomovykModel extends HierarchicalModel<DomovykEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "domovyk"), "main");

	private final ModelPart root;
	private final ModelPart body, head, beard, rightArm, leftArm, rightLeg, leftLeg, pipe, broom;

	public DomovykModel(ModelPart root) {
		this.root = root;
		ModelPart domovyk = root.getChild("domovyk");
		this.body = domovyk.getChild("body");
		this.head = body.getChild("head");
		this.beard = head.getChild("beard");
		this.rightArm = body.getChild("right_arm");
		this.leftArm = body.getChild("left_arm");
		this.pipe = rightArm.getChild("pipe");
		this.broom = rightArm.getChild("broom");
		this.rightLeg = domovyk.getChild("right_leg");
		this.leftLeg = domovyk.getChild("left_leg");
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition meshdefinition = new MeshDefinition();
		PartDefinition partdefinition = meshdefinition.getRoot();
		PartDefinition domovyk = partdefinition.addOrReplaceChild("domovyk", CubeListBuilder.create(),
				PartPose.offsetAndRotation(0F, 24F, 0F, 0F, 0F, 0F));
		PartDefinition right_leg = domovyk.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0, 22).addBox(-1F, 0F, -1F, 2F, 4F, 2F, new CubeDeformation(0F)).texOffs(8, 22).addBox(-1F, 3F, -2F, 2F, 1F, 3F, new CubeDeformation(0.02F)),
				PartPose.offsetAndRotation(-1F, -4F, 0F, 0F, 0F, 0F));
		PartDefinition left_leg = domovyk.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(0, 22).mirror().addBox(-1F, 0F, -1F, 2F, 4F, 2F, new CubeDeformation(0F)).mirror(false).texOffs(8, 22).mirror().addBox(-1F, 3F, -2F, 2F, 1F, 3F, new CubeDeformation(0.02F)).mirror(false),
				PartPose.offsetAndRotation(1F, -4F, 0F, 0F, 0F, 0F));
		PartDefinition body = domovyk.addOrReplaceChild("body", CubeListBuilder.create().texOffs(14, 12).addBox(-3F, -6F, -2F, 6F, 6F, 4F, new CubeDeformation(0F)).texOffs(34, 12).addBox(-3F, -2F, -2F, 6F, 1F, 4F, new CubeDeformation(0.45F)).texOffs(34, 22).addBox(-3F, -1F, -2F, 6F, 2F, 4F, new CubeDeformation(0.3F)),
				PartPose.offsetAndRotation(0F, -4F, 0F, 0.35F, 0F, 0F));
		PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-3F, -6F, -3F, 6F, 6F, 6F, new CubeDeformation(0F)).texOffs(24, 0).addBox(-3F, -6F, -3F, 6F, 6F, 6F, new CubeDeformation(0.5F)).texOffs(48, 0).addBox(-3F, -5F, -4F, 6F, 1F, 1F, new CubeDeformation(0F)).texOffs(48, 2).addBox(-1F, -4F, -4F, 2F, 2F, 1F, new CubeDeformation(0F)).texOffs(48, 5).addBox(-3F, 0F, 2F, 6F, 3F, 1F, new CubeDeformation(0F)),
				PartPose.offsetAndRotation(0F, -6F, 0F, -0.35F, 0F, 0F));
		PartDefinition beard = head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(0, 12).addBox(-3F, 0F, -1.2F, 6F, 6F, 1F, new CubeDeformation(0F)),
				PartPose.offsetAndRotation(0F, -2F, -3F, 0.12F, 0F, 0F));
		PartDefinition right_arm = body.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(54, 12).addBox(-1F, -1F, -1F, 2F, 7F, 2F, new CubeDeformation(0F)),
				PartPose.offsetAndRotation(-4F, -5F, 0F, -0.35F, 0F, 0.06F));
		PartDefinition pipe = right_arm.addOrReplaceChild("pipe", CubeListBuilder.create().texOffs(26, 22).addBox(-1F, -1F, -1F, 2F, 2F, 2F, new CubeDeformation(0F)).texOffs(18, 22).addBox(-0.5F, -0.5F, -4F, 1F, 1F, 3F, new CubeDeformation(0F)),
				PartPose.offsetAndRotation(0F, 5.2F, -1.4F, -1.31F, 0F, 0F));
		PartDefinition broom = right_arm.addOrReplaceChild("broom", CubeListBuilder.create().texOffs(0, 28).addBox(-6F, -0.5F, -0.5F, 8F, 1F, 1F, new CubeDeformation(0F)).texOffs(20, 28).addBox(2F, -1.5F, -0.5F, 4F, 3F, 1F, new CubeDeformation(0.15F)),
				PartPose.offsetAndRotation(0F, 5.5F, -0.5F, 0F, 0.6F, 1.5708F));
		PartDefinition left_arm = body.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(54, 12).mirror().addBox(-1F, -1F, -1F, 2F, 7F, 2F, new CubeDeformation(0F)).mirror(false),
				PartPose.offsetAndRotation(4F, -5F, 0F, -0.35F, 0F, -0.06F));
		return LayerDefinition.create(meshdefinition, 64, 32);
	}

	@Override
	public ModelPart root() {
		return root;
	}

	@Override
	public void setupAnim(DomovykEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
		this.root().getAllParts().forEach(ModelPart::resetPose);
		float deg = Mth.DEG_TO_RAD;
		// голова стежить за ціллю
		head.yRot += netHeadYaw * deg;
		head.xRot += headPitch * deg * 0.6F;
		// ходьба: дрібні старечі кроки, руки теліпаються, борода маяє
		float walk = limbSwing * 0.9F;
		float amount = Math.min(limbSwingAmount, 1.0F);
		rightLeg.xRot += Mth.cos(walk) * 1.2F * amount;
		leftLeg.xRot += Mth.cos(walk + Mth.PI) * 1.2F * amount;
		rightArm.xRot += Mth.cos(walk + Mth.PI) * 0.9F * amount;
		leftArm.xRot += Mth.cos(walk) * 0.9F * amount;
		body.y -= Math.abs(Mth.cos(walk)) * 0.6F * amount;
		body.zRot += Mth.cos(walk) * 0.06F * amount;
		beard.xRot -= amount * 0.45F;
		// дихання / погойдування бороди у спокої
		body.xRot += Mth.cos(ageInTicks * 0.07F) * 0.025F;
		beard.xRot += Mth.cos(ageInTicks * 0.09F) * 0.05F;
		beard.zRot += Mth.sin(ageInTicks * 0.05F) * 0.03F;
		rightArm.zRot += Mth.cos(ageInTicks * 0.08F) * 0.03F;
		leftArm.zRot -= Mth.cos(ageInTicks * 0.08F) * 0.03F;
		// люльку носить задобрений Домовик
		boolean hasPipe = entity.getQuestStage() == DomovykEntity.STAGE_APPEASED || entity.smokeState.isStarted();
		boolean broomInHand = entity.isHoldingBroom();
		this.animate(entity.swapState, DomovykAnimations.SWAP, ageInTicks);
		if (entity.swapState.isStarted() && entity.swapState.getAccumulatedTime() < 350L)
			broomInHand = !broomInHand; // першу половину помаху в руці ще те, що було
		pipe.visible = hasPipe && !broomInHand && !entity.isAngry();
		broom.visible = broomInHand || entity.isAngry(); // злий хапає віник як палицю
		if (entity.isSitting() || entity.isSeatedActivity() || entity.getActivity() == DomovykEntity.ACT_SLEEP) { // сидячи / лежачи не перебирає ногами
			rightLeg.xRot = 0;
			leftLeg.xRot = 0;
		}

		this.animate(entity.talkState, DomovykAnimations.TALK, ageInTicks);
		this.animate(entity.smokeState, DomovykAnimations.SMOKE, ageInTicks);
		this.animate(entity.rummageState, DomovykAnimations.RUMMAGE, ageInTicks);
		this.animate(entity.eatState, DomovykAnimations.EAT, ageInTicks);
		this.animate(entity.blowState, DomovykAnimations.BLOW, ageInTicks);
		this.animate(entity.shoveState, DomovykAnimations.SHOVE, ageInTicks);
		this.animate(entity.teleportOutState, DomovykAnimations.TELEPORT_OUT, ageInTicks);
		this.animate(entity.teleportInState, DomovykAnimations.TELEPORT_IN, ageInTicks);
		this.animate(entity.sweepState, DomovykAnimations.SWEEP, ageInTicks);
		this.animate(entity.sitState, DomovykAnimations.SIT, ageInTicks);
		this.animate(entity.dozeState, DomovykAnimations.DOZE, ageInTicks);
		for (int i = 1; i < DomovykAnimations.ACTIVITY.length && i < entity.activityStates.length; i++)
			this.animate(entity.activityStates[i], DomovykAnimations.ACTIVITY[i], ageInTicks);
		for (int i = 0; i < DomovykAnimations.EXTRA.length; i++)
			this.animate(entity.extraState(i), DomovykAnimations.EXTRA[i], ageInTicks);
		// жива пластика й плавні переходи (рукописне, client/model/DomovykMotion.java)
		DomovykMotion.apply(entity, limbSwing, limbSwingAmount, ageInTicks, body, head, beard, rightArm, leftArm, rightLeg, leftLeg, pipe, broom);
	}
}
