package net.mcreator.mythologyolenchik.client.model;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** Гарба (двоколісний господарський віз) і дишло плуга для волової упряжки на полі. Геометрію пише blockbench/farm_gen.py. */
public class FarmWagonModel {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "farm_wagon"), "main");
	private final ModelPart root, wheelL, wheelR, bed, axle, pole, ppole, handles;
	public static final int PLOUGH = 0, OX_WAGON = 1, HAND_CART = 2;

	public FarmWagonModel(ModelPart root) {
		this.root = root;
		bed = root.getChild("bed");
		axle = root.getChild("axle");
		wheelL = root.getChild("wheel_l");
		wheelR = root.getChild("wheel_r");
		pole = root.getChild("pole");
		ppole = root.getChild("ppole");
		handles = root.getChild("handles");
	}

	/** mode: PLOUGH — лише дишло плуга; OX_WAGON — гарба з дишлом для волів; HAND_CART — ручний віз із двома ручками. roll — поворот коліс. */
	public void setup(int mode, float roll) {
		boolean wagon = mode != PLOUGH;
		bed.visible = axle.visible = wheelL.visible = wheelR.visible = wagon;
		pole.visible = mode == OX_WAGON;
		handles.visible = mode == HAND_CART;
		ppole.visible = mode == PLOUGH;
		wheelL.xRot = wheelR.xRot = roll;
	}

	public void render(PoseStack pose, VertexConsumer vc, int light, int overlay) {
		root.render(pose, vc, light, overlay);
	}

	// GEN-BEGIN (farm_gen.py)
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_bed = p_root.addOrReplaceChild("bed", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-7, -1, -10, 14, 2, 20), PartPose.offsetAndRotation(0, 15, 0, 0, 0, 0));
		PartDefinition p_rail_l = p_bed.addOrReplaceChild("rail_l", CubeListBuilder.create().texOffs(0, 24).mirror(false).addBox(6, -5, -10, 1, 4, 20), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_rail_r = p_bed.addOrReplaceChild("rail_r", CubeListBuilder.create().texOffs(0, 24).mirror(true).addBox(-7, -5, -10, 1, 4, 20), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_board_f = p_bed.addOrReplaceChild("board_f", CubeListBuilder.create().texOffs(0, 50).mirror(false).addBox(-6, -4, -10, 12, 3, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_board_b = p_bed.addOrReplaceChild("board_b", CubeListBuilder.create().texOffs(28, 50).mirror(false).addBox(-6, -4, 9, 12, 3, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_axle = p_root.addOrReplaceChild("axle", CubeListBuilder.create().texOffs(70, 0).mirror(false).addBox(-9, -1, -1, 18, 2, 2), PartPose.offsetAndRotation(0, 17, 0, 0, 0, 0));
		PartDefinition p_wheel_l = p_root.addOrReplaceChild("wheel_l", CubeListBuilder.create().texOffs(70, 8).mirror(false).addBox(-1, -7, -7, 2, 14, 14).texOffs(104, 8).mirror(false).addBox(-1, -1.5F, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(8.5F, 17, 0, 0, 0, 0));
		PartDefinition p_wheel_r = p_root.addOrReplaceChild("wheel_r", CubeListBuilder.create().texOffs(70, 8).mirror(true).addBox(-1, -7, -7, 2, 14, 14).texOffs(104, 8).mirror(true).addBox(-2, -1.5F, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(-8.5F, 17, 0, 0, 0, 0));
		PartDefinition p_pole = p_root.addOrReplaceChild("pole", CubeListBuilder.create().texOffs(60, 40).mirror(false).addBox(-0.5F, -0.5F, -24, 1, 1, 24), PartPose.offsetAndRotation(0, 15.5F, -10, -0.1F, 0, 0));
		PartDefinition p_ppole = p_root.addOrReplaceChild("ppole", CubeListBuilder.create().texOffs(60, 40).mirror(false).addBox(-0.5F, -0.5F, -24, 1, 1, 24), PartPose.offsetAndRotation(0, 17, 0, -0.22F, 0, 0));
		PartDefinition p_handles = p_root.addOrReplaceChild("handles", CubeListBuilder.create().texOffs(60, 66).mirror(false).addBox(-5.5F, -0.5F, -18, 1, 1, 18).texOffs(60, 66).mirror(true).addBox(4.5F, -0.5F, -18, 1, 1, 18).texOffs(0, 58).mirror(false).addBox(-4.5F, -0.5F, -17, 9, 1, 1), PartPose.offsetAndRotation(0, 15, -10, -0.15F, 0, 0));
		return LayerDefinition.create(mesh, 128, 96);
	}
	// GEN-END
}
