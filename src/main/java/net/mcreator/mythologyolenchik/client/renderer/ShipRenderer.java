package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.client.model.data.ModelData;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.mcreator.mythologyolenchik.settlement.ShipEntity;

/** Корабель на ходу: ті самі блоки, що стануть у світі біля причалу; на хвилі злегка гойдається й кренеться. */
public class ShipRenderer extends EntityRenderer<ShipEntity> {
	public ShipRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = 0;
	}

	@Override
	public void render(ShipEntity e, float entityYaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
		float yaw = e.yRotO + Mth.wrapDegrees(e.getYRot() - e.yRotO) * pt;
		float t = e.tickCount + pt, sway = Mth.clamp(Mth.lerp(pt, e.speedO, e.speed) / 0.2F, 0, 1);
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		// хвиля: поволі підіймає й кренить корпус (лише на ходу — біля причалу стоїть рівно, як блоки)
		pose.translate(0, Mth.sin(t * 0.07F) * 0.05F * sway, 0);
		pose.translate(0, 2, 0);
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.045F) * 1.6F * sway));
		pose.mulPose(Axis.XP.rotationDegrees(Mth.sin(t * 0.06F + 1F) * 0.6F * sway));
		pose.translate(0, -2, 0);
		for (ShipEntity.Piece p : e.pieces()) {
			pose.pushPose();
			pose.translate(p.x() - 0.5, p.y(), p.z() - 0.5);
			blocks.renderSingleBlock(p.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
			pose.popPose();
		}
		pose.popPose();
		super.render(e, entityYaw, pt, pose, buffers, light);
	}

	@Override
	public ResourceLocation getTextureLocation(ShipEntity e) {
		return InventoryMenu.BLOCK_ATLAS;
	}
}
