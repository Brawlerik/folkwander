package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.decor.CopperPot;
import net.mcreator.mythologyolenchik.decor.DecorBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Рідина в мідному посуді: у джезві, поки вариться чи є готове, і в чашечках — скільки порцій лишилось. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class CopperPotRenderer implements BlockEntityRenderer<CopperPot> {
	public CopperPotRenderer(BlockEntityRendererProvider.Context context) {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(CopperPot.TYPE, CopperPotRenderer::new);
	}

	@Override
	public void render(CopperPot pot, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		int d = pot.drink();
		if (d < 0 || pot.portions() <= 0)
			return;
		int rgb = CopperPot.COLOR[d];
		pose.pushPose();
		pose.translate(.5, 0, .5);
		pose.mulPose(Axis.YP.rotationDegrees(-pot.getBlockState().getValue(DecorBlock.FACING).toYRot()));
		pose.translate(-.5, 0, -.5);
		disc(pose, buf, light, 8, 7.32F, 8, 1.25F, rgb);
		if (!pot.brewing()) {
			int n = pot.portions();
			if (n >= 2)
				disc(pose, buf, light, 4.5F, 3.08F, 4.5F, .98F, rgb);
			if (n >= 1)
				disc(pose, buf, light, 11.5F, 3.08F, 11.5F, .98F, rgb);
		}
		pose.popPose();
	}

	/** Плаский тонований круг (у пікселях моделі). */
	static void disc(PoseStack pose, MultiBufferSource buffers, int light, float cx, float y, float cz, float r, int rgb) {
		var sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(Blocks.WHITE_CONCRETE.defaultBlockState());
		var vc = buffers.getBuffer(RenderType.cutout());
		var m = pose.last().pose();
		var n = pose.last().normal();
		int red = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		float u = (sprite.getU0() + sprite.getU1()) / 2, v = (sprite.getV0() + sprite.getV1()) / 2;
		float X = cx / 16, Y = y / 16, Z = cz / 16, R = r / 16;
		int seg = 10;
		for (int i = 0; i < seg; i++) {
			double a0 = Math.PI * 2 * i / seg, a1 = Math.PI * 2 * (i + 1) / seg;
			float x0 = X + (float) Math.cos(a0) * R, z0 = Z + (float) Math.sin(a0) * R, x1 = X + (float) Math.cos(a1) * R, z1 = Z + (float) Math.sin(a1) * R;
			for (float[] q : new float[][] {{X, Z}, {X, Z}, {x1, z1}, {x0, z0}})
				vc.vertex(m, q[0], Y, q[1]).color(red, g, b, 255).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(n, 0, 1, 0).endVertex();
		}
	}
}
