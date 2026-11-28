package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;

import net.mcreator.mythologyolenchik.settlement.HandCartEntity;

/**
 * Двоколісний ручний візок: дощаний кузов із полудрабками, дві ручки з перекладиною спереду (-z). Кузов разом із ручками
 * гойдається навколо осі: покинутий — ручками на землі, задок угору; коли тягнуть — рівно, ручки на висоті долонь.
 */
public class HandCartModel extends HierarchicalModel<HandCartEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "handcart"), "main");
	private final ModelPart root, body, wheelL, wheelR;

	public HandCartModel(ModelPart root) {
		this.root = root;
		this.body = root.getChild("body");
		this.wheelL = root.getChild("wheel_l");
		this.wheelR = root.getChild("wheel_r");
	}

	// GEN-BEGIN (handcart_gen.py)
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_body = p_root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-6, -2, -8, 12, 1, 16).texOffs(0, 40).mirror(false).addBox(-7.5F, -0.5F, -0.5F, 15, 1, 1), PartPose.offsetAndRotation(0, 19, 0, 0, 0, 0));
		PartDefinition p_side_l = p_body.addOrReplaceChild("side_l", CubeListBuilder.create().texOffs(0, 17).mirror(false).addBox(5, -6, -8, 1, 4, 16), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_side_r = p_body.addOrReplaceChild("side_r", CubeListBuilder.create().texOffs(0, 17).mirror(true).addBox(-6, -6, -8, 1, 4, 16), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_board_f = p_body.addOrReplaceChild("board_f", CubeListBuilder.create().texOffs(36, 17).mirror(false).addBox(-5, -5, -8, 10, 3, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_board_b = p_body.addOrReplaceChild("board_b", CubeListBuilder.create().texOffs(36, 17).mirror(false).addBox(-5, -5, 7, 10, 3, 1), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_shafts = p_body.addOrReplaceChild("shafts", CubeListBuilder.create().texOffs(0, 44).mirror(false).addBox(4.5F, -0.5F, -15, 1, 1, 15).texOffs(0, 44).mirror(true).addBox(-5.5F, -0.5F, -15, 1, 1, 15).texOffs(36, 26).mirror(false).addBox(-5.5F, -0.5F, -16, 11, 1, 1), PartPose.offsetAndRotation(0, -1.5F, -8, -0.45F, 0, 0));
		PartDefinition p_wheel_l = p_root.addOrReplaceChild("wheel_l", CubeListBuilder.create().texOffs(36, 30).mirror(false).addBox(0, -5, -5, 1, 10, 10).texOffs(36, 52).mirror(false).addBox(0.5F, -1, -1, 1.5F, 2, 2), PartPose.offsetAndRotation(7, 19, 0, 0, 0, 0));
		PartDefinition p_wheel_r = p_root.addOrReplaceChild("wheel_r", CubeListBuilder.create().texOffs(36, 30).mirror(true).addBox(-1, -5, -5, 1, 10, 10).texOffs(36, 52).mirror(true).addBox(-2, -1, -1, 1.5F, 2, 2), PartPose.offsetAndRotation(-7, 19, 0, 0, 0, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}
	// GEN-END

	@Override
	public ModelPart root() {
		return root;
	}

	public ModelPart body() {
		return body;
	}

	@Override
	public void setupAnim(HandCartEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		float pt = age - e.tickCount;
		float roll = e.wheelRot(pt);
		wheelL.xRot = roll;
		wheelR.xRot = roll;
		// на кожному оберті колеса — легке підстрибування кузова на вибоїнах
		float bump = Mth.sin(roll * 3F) * 0.012F * Math.min(1F, e.speed(pt) * 8F);
		body.xRot = e.tilt(pt) + bump;
	}
}
