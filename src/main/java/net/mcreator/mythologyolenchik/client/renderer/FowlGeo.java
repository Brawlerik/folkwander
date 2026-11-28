package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Згенеровано fowl_gen.py — не правити руками. Качка, гуска, каченя, гусеня: однакові назви частин, різна будова. */
final class FowlGeo {
	private FowlGeo() {}

	static LayerDefinition duck() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-3, -5, -4.5F, 6, 5, 9), PartPose.offsetAndRotation(0, 21, 0, -0.05F, 0, 0));
		PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(10, 14).mirror(false).addBox(-2.5F, -4, -1.5F, 5, 4, 2), PartPose.offsetAndRotation(0, -0.5F, -4.5F, 0, 0, 0));
		PartDefinition p_belly = p_body.addOrReplaceChild("belly", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(24, 14).mirror(false).addBox(-2, -1, -0.5F, 4, 2, 3), PartPose.offsetAndRotation(0, -4, 4.5F, -0.4F, 0, 0));
		PartDefinition p_curl = p_tail.addOrReplaceChild("curl", CubeListBuilder.create().texOffs(26, 21).mirror(false).addBox(-0.5F, -1.5F, -0.5F, 1, 2, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0, -1, 1.8F, -0.7F, 0, 0));
		PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(38, 14).mirror(false).addBox(-1, -2.5F, -1, 2, 3, 2, new CubeDeformation(0.35F)), PartPose.offsetAndRotation(0, -4, -4.5F, 0.12F, 0, 0));
		PartDefinition p_neck2 = p_neck.addOrReplaceChild("neck2", CubeListBuilder.create().texOffs(46, 14).mirror(false).addBox(-1, -1.5F, -1, 2, 2, 2, new CubeDeformation(0.3F)), PartPose.offsetAndRotation(0, -2.5F, 0, 0, 0, 0));
		PartDefinition p_head = p_neck2.addOrReplaceChild("head", CubeListBuilder.create().texOffs(44, 0).mirror(false).addBox(-1.5F, -3.2F, -2.2F, 3, 3, 4, new CubeDeformation(0.3F)).texOffs(54, 14).mirror(false).addBox(-1, -1.3F, -5.3F, 2, 1, 3, new CubeDeformation(0.1F)), PartPose.offsetAndRotation(0, -1.5F, 0, -0.12F, 0, 0));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 21).mirror(false).addBox(-1, 0, -3, 2, 1, 3, new CubeDeformation(-0.3F)), PartPose.offsetAndRotation(0, -0.3F, -2.3F, 0, 0, 0));
		PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(30, 0).mirror(false).addBox(-1, 0, 0, 1, 4, 6, new CubeDeformation(0.05F)), PartPose.offsetAndRotation(3, -4.6F, -3.2F, 0, 0, 0));
		PartDefinition p_tip_l = p_wing_l.addOrReplaceChild("tip_l", CubeListBuilder.create().texOffs(0, 14).mirror(false).addBox(-1, 0, -0.5F, 1, 3, 4), PartPose.offsetAndRotation(0, 0.3F, 6, -0.18F, 0, 0));
		PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(30, 0).mirror(true).addBox(0, 0, 0, 1, 4, 6, new CubeDeformation(0.05F)), PartPose.offsetAndRotation(-3, -4.6F, -3.2F, 0, 0, 0));
		PartDefinition p_tip_r = p_wing_r.addOrReplaceChild("tip_r", CubeListBuilder.create().texOffs(0, 14).mirror(true).addBox(0, 0, -0.5F, 1, 3, 4), PartPose.offsetAndRotation(0, 0.3F, 6, -0.18F, 0, 0));
		PartDefinition p_leg_l = root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(10, 21).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 3, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(1.4F, 21, 0.8F, 0, 0, 0));
		PartDefinition p_foot_l = p_leg_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(14, 21).mirror(false).addBox(-1.5F, -0.75F, -2.5F, 3, 1, 3, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 3, 0, 0, 0, 0));
		PartDefinition p_leg_r = root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(10, 21).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 3, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(-1.4F, 21, 0.8F, 0, 0, 0));
		PartDefinition p_foot_r = p_leg_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(14, 21).mirror(true).addBox(-1.5F, -0.75F, -2.5F, 3, 1, 3, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 3, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	static LayerDefinition goose() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-4, -6, -6, 8, 6, 12), PartPose.offsetAndRotation(0, 20, 0, -0.08F, 0, 0));
		PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(0, 27).mirror(false).addBox(-3, -5, -1.5F, 6, 5, 2), PartPose.offsetAndRotation(0, -0.5F, -6, 0, 0, 0));
		PartDefinition p_belly = p_body.addOrReplaceChild("belly", CubeListBuilder.create().texOffs(0, 18).mirror(false).addBox(-3, -1, -3.5F, 6, 2, 7, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0, 0, 1, 0, 0, 0));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(38, 27).mirror(false).addBox(-2.5F, -1, -0.5F, 5, 2, 3), PartPose.offsetAndRotation(0, -5, 6, -0.35F, 0, 0));
		PartDefinition p_curl = p_tail.addOrReplaceChild("curl", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(38, 18).mirror(false).addBox(-1.5F, -5, -1.5F, 3, 5, 3, new CubeDeformation(0.1F)), PartPose.offsetAndRotation(0, -5, -6.5F, 0.25F, 0, 0));
		PartDefinition p_neck2 = p_neck.addOrReplaceChild("neck2", CubeListBuilder.create().texOffs(16, 27).mirror(false).addBox(-1, -5, -1, 2, 5, 2, new CubeDeformation(0.3F)), PartPose.offsetAndRotation(0, -4.8F, 0, -0.3F, 0, 0));
		PartDefinition p_head = p_neck2.addOrReplaceChild("head", CubeListBuilder.create().texOffs(24, 27).mirror(false).addBox(-1.5F, -3, -2.5F, 3, 3, 4, new CubeDeformation(0.25F)).texOffs(54, 27).mirror(false).addBox(-1, -1.6F, -5.5F, 2, 2, 3, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, -5, 0, 0.05F, 0, 0));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(20, 34).mirror(false).addBox(-1, -0.5F, -2.8F, 2, 1, 3, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(0, 0.1F, -2.5F, 0, 0, 0));
		PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(40, 0).mirror(false).addBox(-1, 0, 0, 1, 5, 8, new CubeDeformation(0.05F)), PartPose.offsetAndRotation(4, -5.6F, -4.5F, 0, 0, 0));
		PartDefinition p_tip_l = p_wing_l.addOrReplaceChild("tip_l", CubeListBuilder.create().texOffs(26, 18).mirror(false).addBox(-1, 0, -0.5F, 1, 4, 5), PartPose.offsetAndRotation(0, 0.4F, 8, -0.15F, 0, 0));
		PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(40, 0).mirror(true).addBox(0, 0, 0, 1, 5, 8, new CubeDeformation(0.05F)), PartPose.offsetAndRotation(-4, -5.6F, -4.5F, 0, 0, 0));
		PartDefinition p_tip_r = p_wing_r.addOrReplaceChild("tip_r", CubeListBuilder.create().texOffs(26, 18).mirror(true).addBox(0, 0, -0.5F, 1, 4, 5), PartPose.offsetAndRotation(0, 0.4F, 8, -0.15F, 0, 0));
		PartDefinition p_leg_l = root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(0, 34).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 4, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(1.9F, 20, 1.2F, 0, 0, 0));
		PartDefinition p_foot_l = p_leg_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(4, 34).mirror(false).addBox(-2, -0.75F, -3.2F, 4, 1, 4, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 4, 0, 0, 0, 0));
		PartDefinition p_leg_r = root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(0, 34).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 4, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(-1.9F, 20, 1.2F, 0, 0, 0));
		PartDefinition p_foot_r = p_leg_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(4, 34).mirror(true).addBox(-2, -0.75F, -3.2F, 4, 1, 4, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 4, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	static LayerDefinition duckling() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-2, -3.5F, -2.5F, 4, 3, 5, new CubeDeformation(0.35F)), PartPose.offsetAndRotation(0, 22.5F, 0, 0, 0, 0));
		PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(46, 0).mirror(false).addBox(-1.5F, -2.8F, -1, 3, 2, 1, new CubeDeformation(0.3F)), PartPose.offsetAndRotation(0, -0.3F, -2.5F, 0, 0, 0));
		PartDefinition p_belly = p_body.addOrReplaceChild("belly", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(20, 8).mirror(false).addBox(-1, -0.5F, -0.3F, 2, 1, 1, new CubeDeformation(0.1F)), PartPose.offsetAndRotation(0, -3, 2.6F, -0.5F, 0, 0));
		PartDefinition p_curl = p_tail.addOrReplaceChild("curl", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(38, 0).mirror(false).addBox(-1, -1.5F, -1, 2, 2, 2, new CubeDeformation(0.2F)), PartPose.offsetAndRotation(0, -3, -2, 0, 0, 0));
		PartDefinition p_neck2 = p_neck.addOrReplaceChild("neck2", CubeListBuilder.create(), PartPose.offsetAndRotation(0, -1.5F, 0, 0, 0, 0));
		PartDefinition p_head = p_neck2.addOrReplaceChild("head", CubeListBuilder.create().texOffs(18, 0).mirror(false).addBox(-1.5F, -3, -1.8F, 3, 3, 3, new CubeDeformation(0.3F)).texOffs(54, 0).mirror(false).addBox(-1, -1.2F, -3.8F, 2, 1, 2, new CubeDeformation(-0.15F)), PartPose.offsetAndRotation(0, -0.5F, 0, 0, 0, 0));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(0, 8).mirror(false).addBox(-1, 0, -2, 2, 1, 2, new CubeDeformation(-0.35F)), PartPose.offsetAndRotation(0, -0.2F, -1.8F, 0, 0, 0));
		PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(30, 0).mirror(false).addBox(-1, 0, 0, 1, 2, 3), PartPose.offsetAndRotation(2.2F, -3.2F, -1.2F, 0, 0, 0));
		PartDefinition p_tip_l = p_wing_l.addOrReplaceChild("tip_l", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 3, 0, 0, 0));
		PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(30, 0).mirror(true).addBox(0, 0, 0, 1, 2, 3), PartPose.offsetAndRotation(-2.2F, -3.2F, -1.2F, 0, 0, 0));
		PartDefinition p_tip_r = p_wing_r.addOrReplaceChild("tip_r", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 3, 0, 0, 0));
		PartDefinition p_leg_l = root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(8, 8).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 2, 1, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(1, 22.5F, 0.3F, 0, 0, 0));
		PartDefinition p_foot_l = p_leg_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(12, 8).mirror(false).addBox(-1, -0.75F, -1.8F, 2, 1, 2, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 1.5F, 0, 0, 0, 0));
		PartDefinition p_leg_r = root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(8, 8).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 2, 1, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(-1, 22.5F, 0.3F, 0, 0, 0));
		PartDefinition p_foot_r = p_leg_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(12, 8).mirror(true).addBox(-1, -0.75F, -1.8F, 2, 1, 2, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 1.5F, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	static LayerDefinition gosling() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-2.5F, -4, -3, 5, 4, 6, new CubeDeformation(0.35F)), PartPose.offsetAndRotation(0, 22, 0, 0, 0, 0));
		PartDefinition p_chest = p_body.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(44, 0).mirror(false).addBox(-2, -3.2F, -1, 4, 3, 1, new CubeDeformation(0.3F)), PartPose.offsetAndRotation(0, -0.4F, -3, 0, 0, 0));
		PartDefinition p_belly = p_body.addOrReplaceChild("belly", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(36, 10).mirror(false).addBox(-1, -0.5F, -0.3F, 2, 1, 1, new CubeDeformation(0.1F)), PartPose.offsetAndRotation(0, -3.5F, 3, -0.4F, 0, 0));
		PartDefinition p_curl = p_tail.addOrReplaceChild("curl", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_neck = p_body.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(54, 0).mirror(false).addBox(-1, -2, -1, 2, 2, 2, new CubeDeformation(0.25F)), PartPose.offsetAndRotation(0, -3.5F, -2.5F, 0.1F, 0, 0));
		PartDefinition p_neck2 = p_neck.addOrReplaceChild("neck2", CubeListBuilder.create().texOffs(0, 10).mirror(false).addBox(-1, -1.5F, -1, 2, 2, 2, new CubeDeformation(0.2F)), PartPose.offsetAndRotation(0, -2, 0, 0, 0, 0));
		PartDefinition p_head = p_neck2.addOrReplaceChild("head", CubeListBuilder.create().texOffs(22, 0).mirror(false).addBox(-1.5F, -3, -2, 3, 3, 3, new CubeDeformation(0.35F)).texOffs(8, 10).mirror(false).addBox(-1, -1.3F, -4, 2, 1, 2), PartPose.offsetAndRotation(0, -1.5F, 0, 0, 0, 0));
		PartDefinition p_jaw = p_head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(16, 10).mirror(false).addBox(-1, 0, -2, 2, 1, 2, new CubeDeformation(-0.35F)), PartPose.offsetAndRotation(0, -0.3F, -2, 0, 0, 0));
		PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(34, 0).mirror(false).addBox(-1, 0, 0, 1, 2, 4), PartPose.offsetAndRotation(2.7F, -3.6F, -1.5F, 0, 0, 0));
		PartDefinition p_tip_l = p_wing_l.addOrReplaceChild("tip_l", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 4, 0, 0, 0));
		PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(34, 0).mirror(true).addBox(0, 0, 0, 1, 2, 4), PartPose.offsetAndRotation(-2.7F, -3.6F, -1.5F, 0, 0, 0));
		PartDefinition p_tip_r = p_wing_r.addOrReplaceChild("tip_r", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 4, 0, 0, 0));
		PartDefinition p_leg_l = root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(24, 10).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 2, 1, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(1.2F, 22, 0.4F, 0, 0, 0));
		PartDefinition p_foot_l = p_leg_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(28, 10).mirror(false).addBox(-1, -0.75F, -1.8F, 2, 1, 2, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 2, 0, 0, 0, 0));
		PartDefinition p_leg_r = root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(24, 10).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 2, 1, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(-1.2F, 22, 0.4F, 0, 0, 0));
		PartDefinition p_foot_r = p_leg_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(28, 10).mirror(true).addBox(-1, -0.75F, -1.8F, 2, 1, 2, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 2, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

}
