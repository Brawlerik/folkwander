package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;

/** Згенеровано owl_gen.py — не правити руками. Доросла сова й совеня. */
final class OwlGeo {
	private OwlGeo() {}

	static LayerDefinition owl() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-3, -8, -2.5F, 6, 8, 5), PartPose.offsetAndRotation(0, 22, 0, 0.15F, 0, 0));
		PartDefinition p_belly = p_body.addOrReplaceChild("belly", CubeListBuilder.create().texOffs(10, 13).mirror(false).addBox(-2.5F, -7, -3, 5, 6, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(22, 0).mirror(false).addBox(-3.5F, -6, -3, 7, 6, 6), PartPose.offsetAndRotation(0, -8, -0.3F, -0.15F, 0, 0));
		PartDefinition p_disc = p_head.addOrReplaceChild("disc", CubeListBuilder.create().texOffs(22, 13).mirror(false).addBox(-3, -5.5F, -3.6F, 6, 5, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_beak = p_head.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(28, 21).mirror(false).addBox(-0.5F, -3, -4.4F, 1, 2, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_lid_l = p_head.addOrReplaceChild("lid_l", CubeListBuilder.create().texOffs(32, 21).mirror(false).addBox(0.5F, -4.5F, -4.2F, 2, 2, 1, new CubeDeformation(0, 0, -0.4F)), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_lid_r = p_head.addOrReplaceChild("lid_r", CubeListBuilder.create().texOffs(32, 21).mirror(true).addBox(-2.5F, -4.5F, -4.2F, 2, 2, 1, new CubeDeformation(0, 0, -0.4F)), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_tufts = p_head.addOrReplaceChild("tufts", CubeListBuilder.create().texOffs(46, 13).mirror(false).addBox(1.5F, -8.5F, -1.5F, 1, 3, 1).texOffs(46, 13).mirror(true).addBox(-2.5F, -8.5F, -1.5F, 1, 3, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(48, 0).mirror(false).addBox(-1, 0, 0, 1, 7, 5, new CubeDeformation(0.05F)), PartPose.offsetAndRotation(3, -7.5F, -1.5F, 0, 0, 0));
		PartDefinition p_tip_l = p_wing_l.addOrReplaceChild("tip_l", CubeListBuilder.create().texOffs(0, 13).mirror(false).addBox(-1, 0, -1, 1, 4, 4), PartPose.offsetAndRotation(0, 5, 3, 0.35F, 0, 0));
		PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(48, 0).mirror(true).addBox(0, 0, 0, 1, 7, 5, new CubeDeformation(0.05F)), PartPose.offsetAndRotation(-3, -7.5F, -1.5F, 0, 0, 0));
		PartDefinition p_tip_r = p_wing_r.addOrReplaceChild("tip_r", CubeListBuilder.create().texOffs(0, 13).mirror(true).addBox(0, 0, -1, 1, 4, 4), PartPose.offsetAndRotation(0, 5, 3, 0.35F, 0, 0));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(36, 13).mirror(false).addBox(-2, 0, -0.5F, 4, 4, 1), PartPose.offsetAndRotation(0, -0.8F, 2, 0.45F, 0, 0));
		PartDefinition p_leg_l = root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(50, 13).mirror(false).addBox(-1, 0, -1, 2, 2, 2, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(1.3F, 22, -0.5F, 0, 0, 0));
		PartDefinition p_foot_l = p_leg_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(0, 21).mirror(false).addBox(-1, -0.75F, -2, 2, 1, 3, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(0, 2, 0, 0, 0, 0));
		PartDefinition p_leg_r = root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(50, 13).mirror(true).addBox(-1, 0, -1, 2, 2, 2, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(-1.3F, 22, -0.5F, 0, 0, 0));
		PartDefinition p_foot_r = p_leg_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(0, 21).mirror(true).addBox(-1, -0.75F, -2, 2, 1, 3, new CubeDeformation(-0.2F)), PartPose.offsetAndRotation(0, 2, 0, 0, 0, 0));
		PartDefinition p_prey = root.addOrReplaceChild("prey", CubeListBuilder.create().texOffs(10, 21).mirror(false).addBox(-1, -0.6F, -1.5F, 2, 1, 3, new CubeDeformation(-0.15F)).texOffs(20, 21).mirror(false).addBox(-0.5F, -0.4F, 1.4F, 1, 1, 3, new CubeDeformation(-0.35F, -0.35F, 0)), PartPose.offsetAndRotation(0, 23.4F, -1.5F, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	static LayerDefinition owlet() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();
		PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-2.5F, -5, -2, 5, 5, 4, new CubeDeformation(0.35F)), PartPose.offsetAndRotation(0, 23, 0, 0.1F, 0, 0));
		PartDefinition p_belly = p_body.addOrReplaceChild("belly", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_head = p_body.addOrReplaceChild("head", CubeListBuilder.create().texOffs(18, 0).mirror(false).addBox(-2.5F, -4, -2, 5, 4, 4, new CubeDeformation(0.35F)), PartPose.offsetAndRotation(0, -5, -0.2F, 0, 0, 0));
		PartDefinition p_disc = p_head.addOrReplaceChild("disc", CubeListBuilder.create().texOffs(44, 0).mirror(false).addBox(-2, -3.6F, -2.7F, 4, 3, 1, new CubeDeformation(-0.05F)), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_beak = p_head.addOrReplaceChild("beak", CubeListBuilder.create().texOffs(0, 9).mirror(false).addBox(-0.5F, -2, -3.2F, 1, 1, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_lid_l = p_head.addOrReplaceChild("lid_l", CubeListBuilder.create().texOffs(4, 9).mirror(false).addBox(0.2F, -3.2F, -3.2F, 1, 1, 1, new CubeDeformation(0.1F, 0.1F, -0.4F)), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_lid_r = p_head.addOrReplaceChild("lid_r", CubeListBuilder.create().texOffs(4, 9).mirror(true).addBox(-1.2F, -3.2F, -3.2F, 1, 1, 1, new CubeDeformation(0.1F, 0.1F, -0.4F)), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_tufts = p_head.addOrReplaceChild("tufts", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_wing_l = p_body.addOrReplaceChild("wing_l", CubeListBuilder.create().texOffs(36, 0).mirror(false).addBox(-1, 0, 0, 1, 3, 3, new CubeDeformation(0.1F)), PartPose.offsetAndRotation(2.6F, -4.5F, -1, 0, 0, 0));
		PartDefinition p_tip_l = p_wing_l.addOrReplaceChild("tip_l", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 3, 3, 0, 0, 0));
		PartDefinition p_wing_r = p_body.addOrReplaceChild("wing_r", CubeListBuilder.create().texOffs(36, 0).mirror(true).addBox(0, 0, 0, 1, 3, 3, new CubeDeformation(0.1F)), PartPose.offsetAndRotation(-2.6F, -4.5F, -1, 0, 0, 0));
		PartDefinition p_tip_r = p_wing_r.addOrReplaceChild("tip_r", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 3, 3, 0, 0, 0));
		PartDefinition p_tail = p_body.addOrReplaceChild("tail", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 0, 2, 0, 0, 0));
		PartDefinition p_leg_l = root.addOrReplaceChild("leg_l", CubeListBuilder.create().texOffs(8, 9).mirror(false).addBox(-0.5F, 0, -0.5F, 1, 1, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(1, 23, -0.3F, 0, 0, 0));
		PartDefinition p_foot_l = p_leg_l.addOrReplaceChild("foot_l", CubeListBuilder.create().texOffs(54, 0).mirror(false).addBox(-1, -0.75F, -1.6F, 2, 1, 2, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 1, 0, 0, 0, 0));
		PartDefinition p_leg_r = root.addOrReplaceChild("leg_r", CubeListBuilder.create().texOffs(8, 9).mirror(true).addBox(-0.5F, 0, -0.5F, 1, 1, 1, new CubeDeformation(-0.1F)), PartPose.offsetAndRotation(-1, 23, -0.3F, 0, 0, 0));
		PartDefinition p_foot_r = p_leg_r.addOrReplaceChild("foot_r", CubeListBuilder.create().texOffs(54, 0).mirror(true).addBox(-1, -0.75F, -1.6F, 2, 1, 2, new CubeDeformation(-0.25F)), PartPose.offsetAndRotation(0, 1, 0, 0, 0, 0));
		PartDefinition p_prey = root.addOrReplaceChild("prey", CubeListBuilder.create(), PartPose.offsetAndRotation(0, 24, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

}
