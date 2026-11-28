package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.mcreator.mythologyolenchik.client.model.SettlerModel;
import net.mcreator.mythologyolenchik.client.model.ElderModel;
import net.mcreator.mythologyolenchik.village.ElderEntity;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/**
 * Дідів ціпок: вишневий, із загнутою відполірованою ручкою й залізним наконечником. Тримається в правій кисті, а нахил і
 * довжину до землі рахує модель (SettlerModel.caneAim), тож кінчик упирається в землю, хай як рука ходить.
 */
public final class CaneLayer extends RenderLayer<SettlerEntity, SettlerModel> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(new ResourceLocation("mythology_olenchik", "settler_cane"), "main");
	private static final ResourceLocation TEXTURE = new ResourceLocation("mythology_olenchik", "textures/entities/settler_cane.png");
	/** Довжина держака в моделі, пікселі (від долоні донизу). */
	private static final float SHAFT = 14;
	private final ModelPart handle, shaft;

	public CaneLayer(RenderLayerParent<SettlerEntity, SettlerModel> renderer, ModelPart root) {
		super(renderer);
		handle = root.getChild("handle");
		shaft = root.getChild("shaft");
	}

	public static LayerDefinition createLayer() {
		MeshDefinition mesh = new MeshDefinition();
		// ручка: виходить із кулака вгору й загинається вперед, кінчик звисає
		mesh.getRoot().addOrReplaceChild("handle", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-0.5F, -2.6F, -0.5F, 1, 2.6F, 1)
				.texOffs(4, 4).addBox(-0.5F, -3.6F, -3.6F, 1, 1.1F, 4.1F, new CubeDeformation(0.02F))
				.texOffs(4, 10).addBox(-0.5F, -2.6F, -3.6F, 1, 1.4F, 1), PartPose.ZERO);
		// держак (масштабується до землі) і залізний наконечник
		mesh.getRoot().addOrReplaceChild("shaft", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-0.5F, 0, -0.5F, 1, SHAFT, 1)
				.texOffs(4, 0).addBox(-0.5F, SHAFT - 1.4F, -0.5F, 1, 1.4F, 1, new CubeDeformation(0.08F))
				.texOffs(10, 13).addBox(-0.5F, 3.5F, -0.5F, 1, 1, 1, new CubeDeformation(0.06F)), PartPose.ZERO);
		return LayerDefinition.create(mesh, 16, 16);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, SettlerEntity e, float swing, float amount, float partial, float age, float yaw,
			float pitch) {
		SettlerModel m = getParentModel();
		if (!m.cane || e.isInvisible() || e.corpse())
			return;
		pose.pushPose();
		m.translateToHand(HumanoidArm.RIGHT, pose);
		// середина кулака
		pose.translate(-1 / 16F, 9 / 16F, 0);
		pose.mulPose(Axis.ZP.rotation(m.caneRz));
		pose.mulPose(Axis.XP.rotation(m.caneRx));
		renderCane(handle, shaft, pose, buffers, light, m.caneLen);
		pose.popPose();
	}

	private static void renderCane(ModelPart handle, ModelPart shaft, PoseStack pose, MultiBufferSource buffers, int light, float length) {
		VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));
		handle.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
		pose.scale(1, length / SHAFT, 1);
		shaft.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
	}

	static final class Elder extends RenderLayer<ElderEntity, ElderModel> {
		private final ModelPart handle;
		private final ModelPart shaft;

		Elder(RenderLayerParent<ElderEntity, ElderModel> renderer, ModelPart cane) {
			super(renderer);
			handle = cane.getChild("handle");
			shaft = cane.getChild("shaft");
		}

		@Override
		public void render(PoseStack pose, MultiBufferSource buffers, int light, ElderEntity elder,
				float swing, float amount, float partial, float age, float yaw, float pitch) {
			if (elder.isInvisible())
				return;
			pose.pushPose();
			getParentModel().caneGrip(pose);
			renderCane(handle, shaft, pose, buffers, light, 13);
			pose.popPose();
		}
	}
}
