package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.EnchantTableRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.HumanoidArm;
import net.mcreator.mythologyolenchik.client.model.SettlerModel;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity;

/**
 * Книга священника: справжня розгорнута книга (дві обкладинки, стоси сторінок під кутом) лежить корінцем на лівій
 * долоні, розворотом до обличчя. Коли права рука тягнеться перегорнути, сторінка (SettlerModel.bookFlip) переходить
 * з правого боку на лівий.
 */
public final class PriestBookLayer extends RenderLayer<SettlerEntity, SettlerModel> {
	private final BookModel book;

	public PriestBookLayer(RenderLayerParent<SettlerEntity, SettlerModel> parent, ModelPart bookRoot) {
		super(parent);
		book = new BookModel(bookRoot);
	}

	@Override
	public void render(PoseStack pose, MultiBufferSource buffers, int light, SettlerEntity e, float limb, float amount, float pt, float age, float yaw, float pitch) {
		SettlerModel m = getParentModel();
		if (!m.book || e.isInvisible() || e.corpse())
			return;
		pose.pushPose();
		m.translateToHand(HumanoidArm.LEFT, pose);
		// корінець — уздовж кисті на долоні, розворот дивиться вгору, до очей
		pose.translate(1 / 16F, 10 / 16F, -2.2F / 16F);
		pose.mulPose(Axis.YP.rotationDegrees(90));
		pose.scale(0.8F, 0.8F, 0.8F);
		float f = m.bookFlip;
		book.setupAnim(age, f, Math.max(0, f - 0.12F) / 0.88F, 0.92F);
		VertexConsumer vc = EnchantTableRenderer.BOOK_LOCATION.buffer(buffers, RenderType::entityCutoutNoCull);
		book.renderToBuffer(pose, vc, light, OverlayTexture.NO_OVERLAY, 1, 1, 1, 1);
		pose.popPose();
	}
}
