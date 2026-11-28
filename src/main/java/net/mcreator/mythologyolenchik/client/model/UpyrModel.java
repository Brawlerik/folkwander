package net.mcreator.mythologyolenchik.client.model;

import net.mcreator.mythologyolenchik.settlement.UpyrEntity;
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

/** Упир: шкандибає, тягнеться руками, стукає кісточками у шибку, лежить у труні, сахається від вогню. Сітку дає upyr_gen.py. */
public final class UpyrModel extends HierarchicalModel<UpyrEntity> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "upyr"), "main");
	private final ModelPart root, body, hem, head, jaw, armL, foreL, armR, foreR, legL, legR;

	public UpyrModel(ModelPart root) {
		this.root = root;
		body = root.getChild("body");
		hem = body.getChild("hem");
		head = body.getChild("head");
		jaw = head.getChild("jaw");
		armL = body.getChild("arm_l");
		foreL = armL.getChild("fore_l");
		armR = body.getChild("arm_r");
		foreR = armR.getChild("fore_r");
		legL = root.getChild("leg_l");
		legR = root.getChild("leg_r");
	}

	@Override
	public ModelPart root() {
		return root;
	}

	@Override
	public void setupAnim(UpyrEntity e, float swing, float amount, float age, float yaw, float pitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		float breath = Mth.sin(age * 0.05F);
		float t = e.stateAge(age - e.tickCount);
		head.yRot = yaw * Mth.DEG_TO_RAD * 0.6F;
		head.xRot += pitch * Mth.DEG_TO_RAD * 0.4F;
		// дрібне смикання голови — мертвому важко тримати її рівно
		head.zRot = Mth.sin(age * 0.31F) * Mth.sin(age * 0.07F) * 0.06F;
		jaw.xRot = 0.05F + Math.max(0, Mth.sin(age * 0.09F)) * 0.06F;
		switch (e.state()) {
			case UpyrEntity.SLEEP -> {
				armL.xRot = armR.xRot = -0.1F;
				armL.zRot = -0.35F;
				armR.zRot = 0.35F;
				foreL.xRot = foreR.xRot = -1.35F;
				foreL.yRot = 0.6F;
				foreR.yRot = -0.6F;
				body.xRot = 0;
				head.xRot = 0;
				head.yRot = 0;
				head.zRot = 0;
				jaw.xRot = 0;
				return;
			}
			case UpyrEntity.KNOCK -> {
				// права рука піднята до шибки, кісточки б'ють тричі, пауза
				float cycle = (t % 50) / 50F;
				float tap = cycle < 0.45F ? Math.abs(Mth.sin(cycle / 0.45F * Mth.PI * 3)) : 0;
				armR.xRot = -2.05F - tap * 0.18F;
				armR.zRot = 0.12F;
				foreR.xRot = -0.55F + tap * 0.35F;
				armL.xRot = -0.35F;
				foreL.xRot = -0.4F;
				head.xRot = -0.1F;
				body.xRot = 0.08F;
				jaw.xRot = 0.08F + (cycle > 0.55F ? Mth.sin((cycle - 0.55F) * 12) * 0.18F : 0);
				legs(swing, amount);
				return;
			}
			case UpyrEntity.RECOIL -> {
				float k = Math.min(1, t / 6F);
				armL.xRot = armR.xRot = -2.2F * k;
				armL.zRot = -0.5F * k;
				armR.zRot = 0.5F * k;
				foreL.xRot = foreR.xRot = -1.2F * k;
				body.xRot = -0.25F * k;
				head.xRot = 0.4F * k;
				head.yRot = 0.4F * k;
				jaw.xRot = 0.55F * k;
				legs(swing, amount);
				return;
			}
			case UpyrEntity.RISE, UpyrEntity.SINK -> {
				float k = e.state() == UpyrEntity.RISE ? Math.min(1, t / 40F) : 1 - Math.min(1, t / 40F);
				armL.xRot = -2.8F + k * 1.6F;
				armR.xRot = -2.9F + k * 1.7F;
				foreL.xRot = foreR.xRot = -0.3F - Mth.sin(age * 0.5F) * 0.2F;
				body.xRot = 0.5F - 0.3F * k;
				head.xRot = -0.5F + 0.6F * k;
				jaw.xRot = 0.35F;
				return;
			}
			case UpyrEntity.REST -> {
				float k = Math.min(1, t / 30F);
				body.xRot = 0.55F * k;
				head.xRot = 0.5F * k;
				armL.xRot = armR.xRot = -0.9F * k;
				armL.yRot = -0.6F * k;
				armR.yRot = 0.6F * k;
				foreL.xRot = foreR.xRot = -0.9F * k;
				legL.xRot = -1.45F * k;
				legR.xRot = 0.2F * k;
				legL.y += 3.5F * k;
				legR.y += 5F * k;
				body.y += 6F * k;
				jaw.xRot = 0;
				return;
			}
			default -> {
			}
		}
		// шкандибає: ліва нога волочиться, тулуб перехиляється
		float step = Mth.cos(swing * 0.6F);
		legs(swing, amount);
		body.zRot = step * 0.12F * amount;
		body.xRot += 0.04F * breath;
		hem.xRot = -Math.abs(step) * 0.12F * amount;
		float reach = e.isAggressive() ? 1 : 0.25F;
		armL.xRot = -1.35F * reach + Mth.sin(age * 0.11F) * 0.06F - step * 0.2F * amount * (1 - reach);
		armR.xRot = -1.45F * reach + Mth.sin(age * 0.11F + 1) * 0.06F + step * 0.2F * amount * (1 - reach);
		armL.zRot = -0.08F;
		armR.zRot = 0.08F;
		foreL.xRot = -0.35F * reach - 0.15F;
		foreR.xRot = -0.25F * reach - 0.15F;
		if (this.attackTime > 0) {
			float a = Mth.sin(this.attackTime * Mth.PI);
			armR.xRot -= a * 0.9F;
			armL.xRot -= a * 0.6F;
			jaw.xRot = 0.5F * a;
			head.xRot -= 0.2F * a;
		}
	}

	private void legs(float swing, float amount) {
		float step = Mth.cos(swing * 0.6F);
		legL.xRot = step * 0.7F * amount;
		legR.xRot = -step * 0.45F * amount;
		legL.zRot = -0.03F;
		legR.zRot = 0.03F;
	}

	// GEN LAYER
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-4, -11, -2, 8, 11, 4).texOffs(12, 54).mirror(false).addBox(-4, -3.5F, -2, 8, 1, 4, new CubeDeformation(0.3F)), PartPose.offsetAndRotation(0, 12, 0, 0.2F, 0, 0));
		PartDefinition p_hem = p_body.addOrReplaceChild("hem", CubeListBuilder.create().texOffs(0, 32).mirror(false).addBox(-4.5F, -1, -2.5F, 9, 6, 5), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 16).mirror(false).addBox(-4, -8, -4, 8, 6.5F, 8).texOffs(33, 16).mirror(false).addBox(-4.25F, -8.25F, -0.5F, 8.5F, 9.5F, 4.75F).texOffs(37, 54).mirror(false).addBox(-1, -9, -1.5F, 2, 1, 2), PartPose.offsetAndRotation(0, -11, -0.5F, 0.28F, 0, 0));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 44).mirror(false).addBox(-3.5F, 0, -3.5F, 7, 2, 7), PartPose.offsetAndRotation(0, -1.5F, -0.5F, 0, 0, 0));
		PartDefinition p_arm_l = p_body.addOrReplaceChild("arm_l", CubeListBuilder.create().texOffs(29, 32).mirror(false).addBox(-1, -1, -1.5F, 3, 7, 3), PartPose.offsetAndRotation(5, -10, 0, 0, 0, 0));
		PartDefinition p_fore_l = p_arm_l.addOrReplaceChild("fore_l", CubeListBuilder.create().texOffs(29, 44).mirror(false).addBox(-1.25F, 0, -1.25F, 2.5F, 6, 2.5F).texOffs(51, 44).mirror(false).addBox(-1.25F, 6, -1.5F, 2.5F, 2.5F, 2.75F), PartPose.offsetAndRotation(0.5F, 6, 0, 0, 0, 0));
		PartDefinition p_arm_r = p_body.addOrReplaceChild("arm_r", CubeListBuilder.create().texOffs(42, 32).mirror(true).addBox(-2, -1, -1.5F, 3, 7, 3), PartPose.offsetAndRotation(-5, -10, 0, 0, 0, 0));
		PartDefinition p_fore_r = p_arm_r.addOrReplaceChild("fore_r", CubeListBuilder.create().texOffs(40, 44).mirror(true).addBox(-1.25F, 0, -1.25F, 2.5F, 6, 2.5F).texOffs(0, 54).mirror(true).addBox(-1.25F, 6, -1.5F, 2.5F, 2.5F, 2.75F), PartPose.offsetAndRotation(-0.5F, 6, 0, 0, 0, 0));
		PartDefinition p_leg_l = p_root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(25, 0).mirror(false).addBox(-1.5F, 0, -1.5F, 3, 12, 3), PartPose.offsetAndRotation(2, 12, 0.5F, 0, 0, 0));
		PartDefinition p_leg_r = p_root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(38, 0).mirror(true).addBox(-1.5F, 0, -1.5F, 3, 12, 3), PartPose.offsetAndRotation(-2, 12, 0.5F, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}
	// END LAYER
}
