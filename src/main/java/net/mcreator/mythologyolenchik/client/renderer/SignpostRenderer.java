package net.mcreator.mythologyolenchik.client.renderer;

import org.joml.Matrix4f;
import org.joml.Matrix3f;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.gui.Font;
import com.mojang.math.Axis;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack;

import net.mcreator.mythologyolenchik.settlement.SignpostBlockEntity;

/** Стрілки дороговказу: дошка з гострим кінцем у бік села, з обох боків — назва й відстань. */
public class SignpostRenderer implements BlockEntityRenderer<SignpostBlockEntity> {
	private static final ResourceLocation BOARD = new ResourceLocation("mythology_olenchik", "textures/block/decor/signboard.png");
	private static final float X0 = 0.09F, TIP = 1.12F, XR = 0.92F, H = 0.135F, T = 0.032F;
	private final Font font;

	public SignpostRenderer(BlockEntityRendererProvider.Context ctx) {
		font = ctx.getFont();
	}

	@Override
	public void render(SignpostBlockEntity be, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		var arms = be.arms();
		for (int i = 0; i < arms.size(); i++) {
			SignpostBlockEntity.Arm a = arms.get(i);
			pose.pushPose();
			pose.translate(0.5, 1.72 - i * 0.31, 0.5);
			pose.mulPose(Axis.YP.rotationDegrees(a.yaw()));
			// дошки прибиті не ідеально рівно — ледь помітний нахил, у кожної свій
			pose.mulPose(Axis.XP.rotationDegrees(((be.getBlockPos().hashCode() >> (i * 3)) & 7) - 3.5F));
			board(pose, buf.getBuffer(RenderType.entityCutoutNoCull(BOARD)), light, overlay);
			String dist = a.distance() + " кроків";
			for (int side = 0; side < 2; side++) {
				pose.pushPose();
				pose.translate((X0 + XR) / 2, 0, side == 0 ? T + 0.003 : -T - 0.003);
				if (side == 1)
					pose.mulPose(Axis.YP.rotationDegrees(180));
				float w = Math.max(font.width(a.name()), font.width(dist));
				float s = Math.min(0.0115F, (XR - X0 - 0.08F) / Math.max(1, w));
				pose.scale(s, -s, s);
				Matrix4f m = pose.last().pose();
				font.drawInBatch(a.name(), -font.width(a.name()) / 2F, -9F, 0x2A1C10, false, m, buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
				font.drawInBatch(dist, -font.width(dist) / 2F, 1F, 0x4A3420, false, m, buf, Font.DisplayMode.POLYGON_OFFSET, 0, light);
				pose.popPose();
			}
			pose.popPose();
		}
	}

	private static void board(PoseStack pose, VertexConsumer vc, int light, int overlay) {
		Matrix4f m = pose.last().pose();
		Matrix3f n = pose.last().normal();
		for (float z : new float[] {T, -T}) {
			float nz = Math.signum(z);
			quad(vc, m, n, light, overlay, 0, 0, nz, X0, -H, z, XR, -H, z, XR, H, z, X0, H, z);
			quad(vc, m, n, light, overlay, 0, 0, nz, XR, -H, z, TIP, 0, z, TIP, 0, z, XR, H, z);
		}
		quad(vc, m, n, light, overlay, 0, 1, 0, X0, H, -T, X0, H, T, XR, H, T, XR, H, -T);
		quad(vc, m, n, light, overlay, 0, -1, 0, X0, -H, -T, XR, -H, -T, XR, -H, T, X0, -H, T);
		quad(vc, m, n, light, overlay, 0.56F, 0.83F, 0, XR, H, -T, XR, H, T, TIP, 0, T, TIP, 0, -T);
		quad(vc, m, n, light, overlay, 0.56F, -0.83F, 0, XR, -H, -T, TIP, 0, -T, TIP, 0, T, XR, -H, T);
	}

	private static void quad(VertexConsumer vc, Matrix4f m, Matrix3f n, int light, int overlay, float nx, float ny, float nz, float... p) {
		for (int k = 0; k < 4; k++) {
			float x = p[k * 3], y = p[k * 3 + 1], z = p[k * 3 + 2];
			float u = (x - X0) / (TIP - X0), v = (H - y) / (2 * H);
			if (ny != 0 && nz == 0 && Math.abs(nx) < 0.1F)
				v = (z + T) / (2 * T) * 0.12F; // торці — смужка облямівки
			vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(overlay).uv2(light).normal(n, nx, ny, nz).endVertex();
		}
	}

	@Override
	public boolean shouldRenderOffScreen(SignpostBlockEntity be) {
		return true;
	}

	@Override
	public int getViewDistance() {
		return 96;
	}
}
