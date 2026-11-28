package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * Велика кибитка — окрема від простого воза модель (віз ховає свій кузов, лишає тільки дишло).
 * Координати ті самі, що в CartModel: земля на y=24, перед — до -z. Текстура: blockbench/kibitka_gen.py (512x256).
 * Розмір у світі (з масштабом воза 1,35): поміст ~6,2 бл. завдовжки, полотно ~2,7 бл. завширшки, верх ~3,7 бл. від землі.
 */
public class CoverModel {
	public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "kibitka_cover"), "main");
	/** Де дишло чіпляється до передка (пікселі моделі, -z). */
	public static final float FRONT = -38;
	private final ModelPart root;
	private final ModelPart[] wheels = new ModelPart[4];

	public CoverModel(ModelPart root) {
		this.root = root;
		for (int i = 0; i < 4; i++)
			wheels[i] = root.getChild("wheel" + i);
	}

	public static LayerDefinition createBodyLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition r = mesh.getRoot();
		// поміст (y 8..10) і мальовані борти по краях (y 4..8)
		r.addOrReplaceChild("floor", CubeListBuilder.create().texOffs(200, 0).addBox(-14, 0, -38, 28, 2, 74), PartPose.offset(0, 8, 0));
		r.addOrReplaceChild("board_l", CubeListBuilder.create().texOffs(200, 80).addBox(-0.5F, -4, -36, 1, 4, 72), PartPose.offset(14, 8, 0));
		r.addOrReplaceChild("board_r", CubeListBuilder.create().texOffs(200, 80).mirror().addBox(-0.5F, -4, -36, 1, 4, 72), PartPose.offset(-14, 8, 0));
		r.addOrReplaceChild("board_f", CubeListBuilder.create().texOffs(350, 80).addBox(-14, -4, -0.5F, 28, 4, 1), PartPose.offset(0, 8, -30.5F));
		r.addOrReplaceChild("board_b", CubeListBuilder.create().texOffs(350, 80).addBox(-14, -4, -0.5F, 28, 4, 1), PartPose.offset(0, 8, 35.5F));
		// полотняна буда: три яруси, щоб верх був округлий; спереду лишається помістець для візника
		r.addOrReplaceChild("cover", CubeListBuilder.create().texOffs(0, 0).addBox(-16, -18, -30, 32, 18, 64), PartPose.offset(0, 4, 0));
		r.addOrReplaceChild("cover2", CubeListBuilder.create().texOffs(0, 84).addBox(-12, -4, -30, 24, 4, 64), PartPose.offset(0, -14, 0));
		r.addOrReplaceChild("cover3", CubeListBuilder.create().texOffs(0, 154).addBox(-7, -2, -30, 14, 2, 64), PartPose.offset(0, -18, 0));
		// гнуті обручі, що випирають з-під полотна — сходинками по ярусах
		PartDefinition hoops = r.addOrReplaceChild("hoops", CubeListBuilder.create(), PartPose.ZERO);
		for (int i = 0; i < 6; i++) {
			CubeListBuilder h = CubeListBuilder.create();
			for (int s = -1; s <= 1; s += 2) {
				h.texOffs(404, 0).addBox(s * 16.1F - 0.6F, -14.6F, -0.6F, 1.2F, 18.6F, 1.2F); // боковина
				h.texOffs(404, 24).addBox(s > 0 ? 11.5F : -16.7F, -14.6F, -0.6F, 5.2F, 1.2F, 1.2F); // плече
				h.texOffs(420, 0).addBox(s * 12.1F - 0.6F, -18.6F, -0.6F, 1.2F, 4.2F, 1.2F);
				h.texOffs(404, 30).addBox(s > 0 ? 6.5F : -12.7F, -18.6F, -0.6F, 6.2F, 1.2F, 1.2F);
				h.texOffs(430, 0).addBox(s * 7.1F - 0.6F, -20.6F, -0.6F, 1.2F, 2.2F, 1.2F);
			}
			h.texOffs(404, 36).addBox(-7.7F, -20.6F, -0.6F, 15.4F, 1.2F, 1.2F); // гребінь
			hoops.addOrReplaceChild("hoop" + i, h, PartPose.offset(0, 4, -27 + i * 11.6F));
		}
		// лава візника на передку, підніжка, ліхтар на гаку
		r.addOrReplaceChild("bench", CubeListBuilder.create().texOffs(404, 42).addBox(-12, 0, -2.5F, 24, 1.5F, 5).texOffs(440, 0).addBox(-11, 1.5F, -1, 1.5F, 2.5F, 1.5F)
				.texOffs(440, 0).addBox(9.5F, 1.5F, -1, 1.5F, 2.5F, 1.5F), PartPose.offset(0, 4, -34));
		r.addOrReplaceChild("footboard", CubeListBuilder.create().texOffs(404, 50).addBox(-10, 0, -1, 20, 1, 2), PartPose.offset(0, 10, -38.5F));
		r.addOrReplaceChild("lamp", CubeListBuilder.create().texOffs(450, 0).addBox(-0.4F, -6, -0.4F, 0.8F, 6, 0.8F).texOffs(430, 90).addBox(-1, 0, -1, 2, 3, 2),
				PartPose.offset(13.5F, -2, -30.5F));
		// ззаду — приставні сходи й відро під помостом
		r.addOrReplaceChild("steps", CubeListBuilder.create().texOffs(404, 56).addBox(-5, 0, 0, 10, 1, 3).texOffs(404, 56).addBox(-5, 4, 1.5F, 10, 1, 3)
				.texOffs(440, 0).addBox(-6, -1, 0, 1, 7, 1).texOffs(440, 0).addBox(5, -1, 0, 1, 7, 1), PartPose.offset(0, 11, 36));
		r.addOrReplaceChild("bucket", CubeListBuilder.create().texOffs(404, 62).addBox(-2, 0, -2, 4, 4, 4), PartPose.offset(-9, 11, 30));
		// ходова: дві поворотні подушки, осі й колеса (передні менші — як у справжніх возів)
		r.addOrReplaceChild("bolster_f", CubeListBuilder.create().texOffs(404, 68).addBox(-12, 0, -2, 24, 2, 4), PartPose.offset(0, 10, -24));
		r.addOrReplaceChild("bolster_b", CubeListBuilder.create().texOffs(404, 68).addBox(-12, 0, -2, 24, 2, 4), PartPose.offset(0, 10, 24));
		r.addOrReplaceChild("axle_f", CubeListBuilder.create().texOffs(404, 74).addBox(-16, -1, -1, 32, 2, 2), PartPose.offset(0, 17.5F, -24));
		r.addOrReplaceChild("axle_b", CubeListBuilder.create().texOffs(404, 74).addBox(-16, -1, -1, 32, 2, 2), PartPose.offset(0, 16, 24));
		float[][] at = {{15.5F, -24}, {-15.5F, -24}, {15.5F, 24}, {-15.5F, 24}};
		for (int i = 0; i < 4; i++) {
			boolean front = i < 2;
			CubeListBuilder w = front ? CubeListBuilder.create().texOffs(390, 90).addBox(-1.5F, -6.5F, -6.5F, 3, 13, 13)
					: CubeListBuilder.create().texOffs(350, 90).addBox(-1.5F, -8, -8, 3, 16, 16);
			r.addOrReplaceChild("wheel" + i, w, PartPose.offset(at[i][0], front ? 17.5F : 16, at[i][1]));
		}
		return LayerDefinition.create(mesh, 512, 256);
	}

	/** Колеса крутяться (менші — швидше); відпале колесо не видно. */
	public void setup(float limbSwing, int broken) {
		for (int i = 0; i < 4; i++) {
			wheels[i].xRot = limbSwing * (i < 2 ? 0.69F : 0.56F);
			wheels[i].visible = broken != i + 1;
		}
	}

	public void render(PoseStack pose, VertexConsumer v, int light, int overlay) {
		root.render(pose, v, light, overlay);
	}
}
