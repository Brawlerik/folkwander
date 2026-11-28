package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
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

import net.mcreator.mythologyolenchik.settlement.SkyShip;
import net.mcreator.mythologyolenchik.sky.AirShipEntity;

/** Летючий корабель: ті самі блоки, що стояли в майстерні; у повітрі поволі гойдається. Також — керування з клавіатури. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class AirShipRenderer extends EntityRenderer<AirShipEntity> {
	public AirShipRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		shadowRadius = 2;
	}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerEntityRenderer(AirShipEntity.TYPE, AirShipRenderer::new);
	}

	@SubscribeEvent
	public static void setup(FMLClientSetupEvent event) {
		AirShipEntity.INPUT = () -> {
			LocalPlayer p = Minecraft.getInstance().player;
			if (p == null)
				return new float[4];
			return new float[] {p.input.forwardImpulse, p.input.leftImpulse, p.input.jumping ? 1 : 0, Minecraft.getInstance().options.keySprint.isDown() ? 1 : 0};
		};
	}

	@Override
	public void render(AirShipEntity e, float entityYaw, float pt, PoseStack pose, MultiBufferSource buffers, int light) {
		BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
		float yaw = e.yRotO + Mth.wrapDegrees(e.getYRot() - e.yRotO) * pt, t = e.tickCount + pt;
		pose.pushPose();
		pose.mulPose(Axis.YP.rotationDegrees(-yaw));
		pose.translate(0, Mth.sin(t * 0.05F) * 0.08F, 0);
		pose.mulPose(Axis.ZP.rotationDegrees(Mth.sin(t * 0.035F) * 1.2F));
		for (SkyShip.Piece p : e.pieces()) {
			pose.pushPose();
			pose.translate(p.x() - 0.5, p.y(), p.z() - 0.5);
			blocks.renderSingleBlock(p.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
			pose.popPose();
		}
		pose.popPose();
		super.render(e, entityYaw, pt, pose, buffers, light);
	}

	@Override
	public boolean shouldRender(AirShipEntity e, net.minecraft.client.renderer.culling.Frustum f, double x, double y, double z) {
		return e.distanceToSqr(x, y, z) < 256 * 256;
	}

	@Override
	public ResourceLocation getTextureLocation(AirShipEntity e) {
		return InventoryMenu.BLOCK_ATLAS;
	}
}
