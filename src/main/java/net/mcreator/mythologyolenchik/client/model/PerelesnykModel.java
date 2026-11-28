package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import net.mcreator.mythologyolenchik.settlement.PerelesnykEntity;

/**
 * Перелесник — вогняна куля з хвостом, що звивається. Ядро біло-жовте, довкола пульсує жар, із боків рвуться язики
 * полум'я, хвіст — чотири ланки, що тоншають і темніють до червоного. Центр моделі — у (0,0,0).
 */
public class PerelesnykModel extends HierarchicalModel<PerelesnykEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "perelesnyk"), "main");
	private final ModelPart root, core, glow, t1, t2, t3, t4;
	private final ModelPart[] tongues = new ModelPart[4];

	public PerelesnykModel(ModelPart root) {
		this.root = root;
		this.core = root.getChild("core");
		this.glow = root.getChild("glow");
		this.t1 = root.getChild("t1");
		this.t2 = t1.getChild("t2");
		this.t3 = t2.getChild("t3");
		this.t4 = t3.getChild("t4");
		for (int i = 0; i < 4; i++)
			tongues[i] = root.getChild("tongue" + i);
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition r = mesh.getRoot();
		r.addOrReplaceChild("core", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -3, 6, 6, 6), PartPose.ZERO);
		r.addOrReplaceChild("glow", CubeListBuilder.create().texOffs(0, 12).addBox(-4, -4, -4, 8, 8, 8), PartPose.ZERO);
		PartDefinition a = r.addOrReplaceChild("t1", CubeListBuilder.create().texOffs(24, 0).addBox(-2.5F, -2.5F, 0, 5, 5, 5), PartPose.offset(0, 0, 2.5F));
		PartDefinition b = a.addOrReplaceChild("t2", CubeListBuilder.create().texOffs(44, 0).addBox(-2, -2, 0, 4, 4, 4), PartPose.offset(0, 0, 4.2F));
		PartDefinition c = b.addOrReplaceChild("t3", CubeListBuilder.create().texOffs(32, 12).addBox(-1.5F, -1.5F, 0, 3, 3, 3), PartPose.offset(0, 0, 3.4F));
		c.addOrReplaceChild("t4", CubeListBuilder.create().texOffs(44, 12).addBox(-1, -1, 0, 2, 2, 2), PartPose.offset(0, 0, 2.6F));
		for (int i = 0; i < 4; i++)
			r.addOrReplaceChild("tongue" + i, CubeListBuilder.create().texOffs(32, 20).addBox(-2, -6, 0, 4, 6, 0),
					PartPose.offsetAndRotation(0, -2, 0, 0, i * Mth.HALF_PI + Mth.HALF_PI / 2, 0));
		return LayerDefinition.create(mesh, 64, 32);
	}

	@Override
	public ModelPart root() {
		return root;
	}

	@Override
	public void setupAnim(PerelesnykEntity e, float limbSwing, float limbSwingAmount, float age, float netHeadYaw, float headPitch) {
		root.getAllParts().forEach(ModelPart::resetPose);
		// ядро крутиться, жар дихає нерівно
		core.yRot = age * 0.35F;
		core.xRot = age * 0.21F;
		float pulse = 1 + 0.12F * Mth.sin(age * 0.9F) + 0.06F * Mth.sin(age * 2.3F + 1);
		glow.xScale = glow.yScale = glow.zScale = pulse;
		glow.yRot = -age * 0.18F;
		glow.zRot = age * 0.11F;
		// хвіст: хвиля біжить від голови до кінчика, сильніше — на кінці
		float w = age * 0.55F;
		ModelPart[] tail = {t1, t2, t3, t4};
		for (int i = 0; i < 4; i++) {
			tail[i].yRot = Mth.sin(w - i * 0.9F) * (0.18F + i * 0.1F);
			tail[i].xRot = Mth.cos(w * 0.8F - i * 0.7F) * (0.1F + i * 0.06F);
			float sc = 1 + 0.1F * Mth.sin(age * 1.3F + i * 1.7F);
			tail[i].xScale = tail[i].yScale = sc;
		}
		// язики полум'я: смикаються й міняють висоту кожен у своєму ритмі
		for (int i = 0; i < 4; i++) {
			ModelPart t = tongues[i];
			t.yRot += age * 0.25F;
			t.xRot = -0.35F + 0.25F * Mth.sin(age * 1.7F + i * 2.1F);
			t.yScale = 0.8F + 0.45F * Mth.abs(Mth.sin(age * 0.8F + i * 1.3F));
			t.xScale = 0.9F + 0.2F * Mth.sin(age * 2.9F + i);
		}
	}
}
