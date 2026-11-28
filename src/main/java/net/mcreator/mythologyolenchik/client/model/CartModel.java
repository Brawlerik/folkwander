package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.HierarchicalModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.mcreator.mythologyolenchik.settlement.CartEntity;

/** Чумацька мажа: дощаний кузов на чотирьох колесах, купа солі, дишло з ярмом спереду (-z). */
public class CartModel extends HierarchicalModel<CartEntity> {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "chumak_cart"), "main");
	private final ModelPart root, salt, shaft, yokePair, back, sideL, sideR, sacks, sacksBack, bale, fish, barrel;
	private final ModelPart[] wheels = new ModelPart[4];

	public CartModel(ModelPart root) {
		this.root = root;
		this.salt = root.getChild("salt");
		this.sacks = root.getChild("sacks");
		this.sacksBack = root.getChild("sacks_back");
		this.bale = root.getChild("bale");
		this.fish = root.getChild("fish");
		this.barrel = root.getChild("barrel");
		this.shaft = root.getChild("shaft");
		this.yokePair = shaft.getChild("yoke_pair");
		this.back = root.getChild("back");
		this.sideL = root.getChild("side_l");
		this.sideR = root.getChild("side_r");
		for (int i = 0; i < 4; i++)
			wheels[i] = root.getChild("wheel" + i);
	}

	// GEN-BEGIN (cart_gen.py)
	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition p_root = mesh.getRoot();
		PartDefinition p_floor = p_root.addOrReplaceChild("floor", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-8, 0, -14, 16, 2, 28), PartPose.offsetAndRotation(0, 12, 0, 0, 0, 0));
		PartDefinition p_side_l = p_root.addOrReplaceChild("side_l", CubeListBuilder.create().texOffs(0, 30).mirror(false).addBox(-0.5F, -6, -14, 1, 6, 28), PartPose.offsetAndRotation(8, 12, 0, 0, 0, 0));
		PartDefinition p_side_r = p_root.addOrReplaceChild("side_r", CubeListBuilder.create().texOffs(0, 30).mirror(true).addBox(-0.5F, -6, -14, 1, 6, 28), PartPose.offsetAndRotation(-8, 12, 0, 0, 0, 0));
		PartDefinition p_front = p_root.addOrReplaceChild("front", CubeListBuilder.create().texOffs(88, 0).mirror(false).addBox(-8, -6, -0.5F, 16, 6, 1), PartPose.offsetAndRotation(0, 12, -14, 0, 0, 0));
		PartDefinition p_back = p_root.addOrReplaceChild("back", CubeListBuilder.create().texOffs(88, 0).mirror(false).addBox(-8, -6, -0.5F, 16, 6, 1), PartPose.offsetAndRotation(0, 12, 14, 0, 0, 0));
		PartDefinition p_salt = p_root.addOrReplaceChild("salt", CubeListBuilder.create().texOffs(60, 30).mirror(false).addBox(-5.7F, -4.1F, -8.8F, 11.4F, 4, 17.6F).texOffs(60, 30).mirror(false).addBox(-3.9F, -6.05F, -6.9F, 7.8F, 2, 13.8F), PartPose.offsetAndRotation(0, 12, 3.5F, 0, 0, 0));
		PartDefinition p_sacks = p_root.addOrReplaceChild("sacks", CubeListBuilder.create().texOffs(0, 96).mirror(false).addBox(-6.8F, -4, -13.3F, 5, 4, 7).texOffs(0, 96).mirror(false).addBox(1.6F, -4.2F, -13, 5, 4, 7), PartPose.offsetAndRotation(0, 12, 0, 0, 0, 0));
		PartDefinition p_sacks_back = p_root.addOrReplaceChild("sacks_back", CubeListBuilder.create().texOffs(0, 96).mirror(false).addBox(-6.6F, -4.05F, -5.4F, 4.7F, 4, 7).texOffs(0, 96).mirror(false).addBox(1.9F, -4.2F, -5.15F, 4.7F, 4, 7).texOffs(0, 96).mirror(false).addBox(-2.6F, -8.1F, -9.45F, 5.1F, 4, 7), PartPose.offsetAndRotation(0, 12, 0, 0, 0, 0));
		PartDefinition p_bale = p_root.addOrReplaceChild("bale", CubeListBuilder.create().texOffs(26, 96).mirror(false).addBox(-5.5F, -4.5F, 3, 10, 4.5F, 6).texOffs(26, 96).mirror(false).addBox(-4.5F, -8.5F, 4, 8, 4, 5), PartPose.offsetAndRotation(0, 12, 0, 0, 0, 0));
		PartDefinition p_fish = p_root.addOrReplaceChild("fish", CubeListBuilder.create().texOffs(60, 96).mirror(false).addBox(8.55F, -5, -11, 0.5F, 4, 10).texOffs(60, 96).mirror(true).addBox(-9.05F, -5, -11, 0.5F, 4, 10).texOffs(60, 96).mirror(false).addBox(8.55F, -5, 1, 0.5F, 4, 10).texOffs(60, 96).mirror(true).addBox(-9.05F, -5, 1, 0.5F, 4, 10), PartPose.offsetAndRotation(0, 12, 0, 0, 0, 0));
		PartDefinition p_barrel = p_root.addOrReplaceChild("barrel", CubeListBuilder.create().texOffs(84, 96).mirror(false).addBox(-2, 0.6F, -1.5F, 4, 5, 4).texOffs(100, 96).mirror(false).addBox(-0.5F, -0.4F, 0, 1, 1.2F, 1), PartPose.offsetAndRotation(0, 14.2F, 15.5F, 0, 0, 0));
		PartDefinition p_shaft = p_root.addOrReplaceChild("shaft", CubeListBuilder.create().texOffs(0, 64).mirror(false).addBox(-1, -1, -18, 2, 2, 18), PartPose.offsetAndRotation(0, 15, -14, 0, 0, 0));
		PartDefinition p_single_yoke = p_shaft.addOrReplaceChild("single_yoke", CubeListBuilder.create().texOffs(44, 64).mirror(false).addBox(-10, -2, -18, 20, 2, 2), PartPose.offsetAndRotation(0, 0, 0, 0, 0, 0));
		PartDefinition p_yoke_pair = p_shaft.addOrReplaceChild("yoke_pair", CubeListBuilder.create().texOffs(44, 64).mirror(false).addBox(-17, -1, -1, 34, 2, 2), PartPose.offsetAndRotation(0, -1, -17, 0, 0, 0));
		PartDefinition p_bench = p_root.addOrReplaceChild("bench", CubeListBuilder.create().texOffs(0, 0).mirror(false).addBox(-7.5F, 0, -2, 15, 1.5F, 4).texOffs(0, 30).mirror(false).addBox(-6.5F, 1.5F, -1, 1, 4.5F, 1).texOffs(0, 30).mirror(false).addBox(5.5F, 1.5F, -1, 1, 4.5F, 1), PartPose.offsetAndRotation(0, 6, -11.5F, 0, 0, 0));
		PartDefinition p_axle0 = p_root.addOrReplaceChild("axle0", CubeListBuilder.create().texOffs(0, 86).mirror(false).addBox(-9, -1, -1, 18, 2, 2), PartPose.offsetAndRotation(0, 19, -9, 0, 0, 0));
		PartDefinition p_axle1 = p_root.addOrReplaceChild("axle1", CubeListBuilder.create().texOffs(0, 86).mirror(false).addBox(-9, -1, -1, 18, 2, 2), PartPose.offsetAndRotation(0, 18, 9, 0, 0, 0));
		PartDefinition p_wheel0 = p_root.addOrReplaceChild("wheel0", CubeListBuilder.create().texOffs(88, 8).mirror(false).addBox(-1, -5, -5, 2, 10, 10).texOffs(114, 8).mirror(false).addBox(-1, -1.5F, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(9, 19, -9, 0, 0, 0));
		PartDefinition p_wheel1 = p_root.addOrReplaceChild("wheel1", CubeListBuilder.create().texOffs(88, 8).mirror(true).addBox(-1, -5, -5, 2, 10, 10).texOffs(114, 8).mirror(true).addBox(-2, -1.5F, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(-9, 19, -9, 0, 0, 0));
		PartDefinition p_wheel2 = p_root.addOrReplaceChild("wheel2", CubeListBuilder.create().texOffs(88, 70).mirror(false).addBox(-1, -6, -6, 2, 12, 12).texOffs(114, 8).mirror(false).addBox(-1, -1.5F, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(9, 18, 9, 0, 0, 0));
		PartDefinition p_wheel3 = p_root.addOrReplaceChild("wheel3", CubeListBuilder.create().texOffs(88, 70).mirror(true).addBox(-1, -6, -6, 2, 12, 12).texOffs(114, 8).mirror(true).addBox(-2, -1.5F, -1.5F, 3, 3, 3), PartPose.offsetAndRotation(-9, 18, 9, 0, 0, 0));
		return LayerDefinition.create(mesh, 128, 128);
	}
	// GEN-END

	@Override
	public ModelPart root() {
		return root;
	}

	/** Кузов, колеса й вантаж — трохи більші (від землі вгору); дишло й лава — як були, щоб ярмо лягало волам на шию, а візник сидів на лаві. */
	public static final float GROW = 1.08F;

	@Override
	public void renderToBuffer(PoseStack pose, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
		ModelPart bench = root.getChild("bench");
		boolean sv = shaft.visible, bv = bench.visible;
		shaft.visible = false;
		bench.visible = false;
		pose.pushPose();
		pose.translate(0, 1.5F, 0);
		pose.scale(GROW, GROW, GROW);
		pose.translate(0, -1.5F, 0);
		root.render(pose, vc, light, overlay, r, g, b, a);
		pose.popPose();
		shaft.visible = sv;
		bench.visible = bv;
		shaft.render(pose, vc, light, overlay, r, g, b, a);
		bench.render(pose, vc, light, overlay, r, g, b, a);
	}

	@Override
	public void prepareMobModel(CartEntity e, float limbSwing, float amount, float pt) {
		// дишло повертає разом із волом
		shaft.yRot = e.oxBend(pt) * ((float) Math.PI / 180F);
		shaft.xRot=e.hasOx()?e.hitchPitch(pt)*((float)Math.PI/180F):.25F;
	}

	@Override
	public void setupAnim(CartEntity e, float limbSwing, float amount, float age, float headYaw, float headPitch) {
		int broken = e.broken();
		// кибитка — окрема велика модель (CoverModel): від воза лишається тільки дишло, пересунуте до її передка
		boolean k = e.kibitka();
		for (String part : new String[] {"floor", "side_l", "side_r", "front", "back", "bench", "axle0", "axle1"})
			root.getChild(part).visible = !k;
		shaft.z = k ? CoverModel.FRONT : -14;
		for (int i = 0; i < 4; i++) {
			wheels[i].xRot = limbSwing * 0.9F;
			wheels[i].visible = !k && broken != i + 1;
		}
		// поламаний: задня дошка звисає на одному завісі, полудрабок з боку відпалого колеса відхилився
		boolean left = broken == 1 || broken == 3, right = broken == 2 || broken == 4;
		back.xRot = broken > 0 ? -2.2F : 0;
		back.zRot = broken > 0 ? 0.25F : 0;
		sideL.zRot = left ? 0.45F : 0;
		sideR.zRot = right ? -0.45F : 0;
		// вантаж: з Криму — сіль, в'язки тарані по боках, пара мішків спереду; у Крим — мішки з зерном і тюк шкур на продаж;
		// мазниця з дьогтем гойдається під задком завжди
		boolean home = e.loaded();
		salt.visible = home && !k;
		fish.visible = home && !k;
		sacks.visible = !k;
		sacksBack.visible = !home && !k;
		bale.visible = !home && !k;
		barrel.visible = !k;
		barrel.xRot = Mth.sin(limbSwing * 0.7F) * 0.18F * Math.min(1F, amount * 3F);
		barrel.zRot = Mth.cos(limbSwing * 0.55F) * 0.08F * Math.min(1F, amount * 3F);
		yokePair.visible = e.pair() && !e.kibitka();
		shaft.getChild("single_yoke").visible=!k&&!e.pair();
	}
}
