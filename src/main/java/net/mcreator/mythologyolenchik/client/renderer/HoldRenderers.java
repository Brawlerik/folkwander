package net.mcreator.mythologyolenchik.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.mcreator.mythologyolenchik.decor.DecorBlock;
import net.mcreator.mythologyolenchik.decor.Holds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Вміст начиння з {@link Holds}: відра на коромислі, вода й корм у кориті, шампури на мангалі (м'ясо поступово
 * рум'яниться, потім чорніє), улов у сіті.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class HoldRenderers {
	private HoldRenderers() {}

	@SubscribeEvent
	public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
		event.registerBlockEntityRenderer(Holds.YOKE, c -> HoldRenderers::yoke);
		event.registerBlockEntityRenderer(Holds.TROUGH, c -> HoldRenderers::trough);
		event.registerBlockEntityRenderer(Holds.GRILL, c -> HoldRenderers::grill);
		event.registerBlockEntityRenderer(Holds.NET, c -> HoldRenderers::net);
		event.registerBlockEntityRenderer(Holds.DISPLAY, c -> HoldRenderers::display);
		event.registerBlockEntityRenderer(net.mcreator.mythologyolenchik.decor.Clusters.JARS, c -> HoldRenderers::jars);
	}

	// ------------------------------------------------------------------ піднос, софра, трофей, щит
	static void display(Holds.Display d, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		Holds.Show sh = d.show();
		for (int i = 0; i < sh.slots; i++) {
			ItemStack s = d.item(i);
			if (s.isEmpty())
				continue;
			pose.pushPose();
			face(pose, d);
			switch (sh) {
				case TRAY, SOFRA -> {
					float y = sh == Holds.Show.TRAY ? 1.55F : 6.25F;
					pose.translate((i % 2 == 0 ? 4.5 : 11.5) / 16, y / 16, (i < 2 ? 5 : 11) / 16.0);
					pose.mulPose(Axis.YP.rotationDegrees(i * 37 + 15));
					pose.mulPose(Axis.XP.rotationDegrees(90));
					pose.scale(.42F, .42F, .42F);
				}
				case TROPHY -> {
					pose.translate(.5, 7 / 16.0, 14.6 / 16);
					pose.scale(.75F, .75F, .75F);
				}
				case SHIELD -> {
					pose.translate(.5, .5, 14.4 / 16);
					pose.mulPose(Axis.YP.rotationDegrees(180));
					pose.scale(.95F, .95F, .95F);
				}
			}
			item(pose, buf, d, s, light, overlay, i);
			pose.popPose();
		}
	}

	/** Повернути pose так, як blockstate повертає north-модель. */
	static void face(PoseStack pose, BlockEntity be) {
		pose.translate(.5, 0, .5);
		pose.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(DecorBlock.FACING).toYRot()));
		pose.translate(-.5, 0, -.5);
	}

	static void item(PoseStack pose, MultiBufferSource buf, BlockEntity be, ItemStack s, int light, int overlay, int seed) {
		Minecraft.getInstance().getItemRenderer().renderStatic(s, ItemDisplayContext.FIXED, light, overlay, pose, buf, be.getLevel(), seed);
	}

	// ------------------------------------------------------------------ банки
	static final float[] JAR_H = {7, 6, 7.5F, 6.5F};

	static void jars(net.mcreator.mythologyolenchik.decor.Clusters.Jars j, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		int n = j.count();
		float[][] at = net.mcreator.mythologyolenchik.decor.Clusters.JAR_AT[n - 1];
		pose.pushPose();
		face(pose, j);
		for (int i = 0; i < n; i++) {
			ItemStack s = j.item(i);
			if (s.isEmpty())
				continue;
			int rgb = s.is(Items.HONEY_BOTTLE) ? 0xE8961A : net.minecraft.world.item.alchemy.PotionUtils.getColor(s);
			float cx = at[i][0], cz = at[i][1];
			box(pose, buf, light, cx - 2.2F, .3F, cz - 2.2F, cx + 2.2F, JAR_H[i] - 1.2F, cz + 2.2F, rgb, s.is(Items.HONEY_BOTTLE) ? 235 : 190);
		}
		pose.popPose();
	}

	// ------------------------------------------------------------------ коромисло
	static void yoke(Holds.Yoke y, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		for (int i = 0; i < 2; i++) {
			ItemStack s = y.item(i);
			if (s.isEmpty())
				continue;
			pose.pushPose();
			face(pose, y);
			// гачок на кінці мотузки (модель: x 2.5 / 13.5, низ мотузки y 7, біля стіни z 14)
			pose.translate((i == 0 ? 2.5 : 13.5) / 16, 4.6 / 16, 14 / 16.0);
			pose.scale(.42F, .42F, .42F);
			item(pose, buf, y, s, light, overlay, i);
			pose.popPose();
		}
	}

	// ------------------------------------------------------------------ корито
	static void trough(Holds.Trough t, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		pose.pushPose();
		face(pose, t);
		if (t.water() > 0)
			box(pose, buf, light, 2, 2 + t.water() * .8F, 5, 14, 2.02F + t.water() * .8F, 11, 0x3F6FB8, 200);
		ItemStack feed = t.item(0);
		if (!feed.isEmpty()) {
			int n = Math.min(4, 1 + feed.getCount() / 6);
			float y = 2.3F + Math.max(0, t.water() * .8F);
			for (int k = 0; k < n; k++) {
				pose.pushPose();
				pose.translate((3.5 + k * 3) / 16, y / 16, (8 + (k % 2 == 0 ? -.8 : .8)) / 16);
				pose.mulPose(Axis.XP.rotationDegrees(90));
				pose.mulPose(Axis.ZP.rotationDegrees(k * 47));
				pose.scale(.32F, .32F, .32F);
				item(pose, buf, t, feed, light, overlay, k);
				pose.popPose();
			}
		}
		pose.popPose();
	}

	// ------------------------------------------------------------------ мангал
	/** Сирий колір кожного продукту (для шматочків на шампурі). */
	static int rawColor(ItemStack s) {
		if (s.is(Items.CHICKEN) || s.is(Items.RABBIT))
			return 0xE8B0A0;
		if (s.is(Items.PORKCHOP))
			return 0xE89A92;
		if (s.is(Items.COD) || s.is(Items.SALMON))
			return s.is(Items.SALMON) ? 0xE07D5A : 0xC8C2B0;
		if (s.is(Items.POTATO))
			return 0xC9A45C;
		if (s.is(Items.BROWN_MUSHROOM))
			return 0x9A7454;
		if (s.is(Items.RED_MUSHROOM))
			return 0xB23A30;
		return 0xB2302C; // яловичина, баранина
	}

	static int mix(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int r = (int) ((a >> 16 & 255) * (1 - t) + (b >> 16 & 255) * t), g = (int) ((a >> 8 & 255) * (1 - t) + (b >> 8 & 255) * t),
				bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
		return r << 16 | g << 8 | bl;
	}

	static void grill(Holds.Grill g, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		pose.pushPose();
		face(pose, g);
		boolean lit = g.lit();
		for (int i = 0; i < 4; i++) {
			float z = 5 + i * 2.1F;
			// шампур — тонкий залізний прут
			box(pose, buf, light, 1, 11, z - .2F, 15, 11.4F, z + .2F, 0x8A8A8A, 255);
			box(pose, buf, light, .4F, 10.6F, z - .5F, 1.2F, 11.8F, z + .5F, 0x6E5A3A, 255);
			ItemStack s = g.item(i);
			if (s.isEmpty())
				continue;
			int c = g.cook(i);
			int col = c < Holds.Grill.DONE ? mix(rawColor(s), 0x8A4A22, (float) c / Holds.Grill.DONE)
					: mix(0x8A4A22, 0x1E1410, (float) (c - Holds.Grill.DONE) / (Holds.Grill.BURN - Holds.Grill.DONE));
			int light2 = lit ? Math.max(light, 0xB000B0) : light;
			for (int k = 0; k < 3; k++) {
				float x = 4 + k * 3;
				box(pose, buf, light2, x, 10.4F, z - .9F, x + 2, 12.1F, z + .9F, col, 255);
				// між шматками м'яса — кружальце цибулі
				if (k < 2 && !s.is(Items.POTATO))
					box(pose, buf, light2, x + 2.1F, 10.7F, z - .7F, x + 2.9F, 11.8F, z + .7F, mix(0xE8E0C0, 0x5A4020, c / (float) Holds.Grill.BURN), 255);
			}
		}
		pose.popPose();
	}

	// ------------------------------------------------------------------ сіть
	static void net(Holds.Net n, float pt, PoseStack pose, MultiBufferSource buf, int light, int overlay) {
		float t = n.getLevel() == null ? 0 : n.getLevel().getGameTime() + pt;
		for (int i = 0; i < 4; i++) {
			ItemStack s = n.item(i);
			if (s.isEmpty())
				continue;
			pose.pushPose();
			face(pose, n);
			pose.translate((3.5 + i * 3) / 16, (4 + (i % 2) * 5) / 16.0, 8 / 16.0);
			// риба тріпочеться в сіті
			pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t * .3 + i * 2) * 8 - 30 + i * 20));
			pose.scale(.38F, .38F, .38F);
			item(pose, buf, n, s, light, overlay, i);
			pose.popPose();
		}
	}

	// ------------------------------------------------------------------ тонований брусок
	static void box(PoseStack pose, MultiBufferSource buffers, int light, float x0, float y0, float z0, float x1, float y1, float z1, int rgb, int alpha) {
		var sprite = Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(Blocks.WHITE_CONCRETE.defaultBlockState());
		VertexConsumer vc = buffers.getBuffer(alpha < 255 ? RenderType.translucent() : RenderType.cutout());
		var m = pose.last().pose();
		var nm = pose.last().normal();
		int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
		float u = (sprite.getU0() + sprite.getU1()) / 2, v = (sprite.getV0() + sprite.getV1()) / 2;
		float X0 = x0 / 16, Y0 = y0 / 16, Z0 = z0 / 16, X1 = x1 / 16, Y1 = y1 / 16, Z1 = z1 / 16;
		float[][][] faces = {
				{{X0, Y1, Z0}, {X0, Y1, Z1}, {X1, Y1, Z1}, {X1, Y1, Z0}, {0, 1, 0}},
				{{X0, Y0, Z0}, {X1, Y0, Z0}, {X1, Y0, Z1}, {X0, Y0, Z1}, {0, -1, 0}},
				{{X0, Y0, Z0}, {X0, Y1, Z0}, {X1, Y1, Z0}, {X1, Y0, Z0}, {0, 0, -1}},
				{{X0, Y0, Z1}, {X1, Y0, Z1}, {X1, Y1, Z1}, {X0, Y1, Z1}, {0, 0, 1}},
				{{X0, Y0, Z0}, {X0, Y0, Z1}, {X0, Y1, Z1}, {X0, Y1, Z0}, {-1, 0, 0}},
				{{X1, Y0, Z0}, {X1, Y1, Z0}, {X1, Y1, Z1}, {X1, Y0, Z1}, {1, 0, 0}}};
		for (float[][] f : faces) {
			float shade = f[4][1] > 0 ? 1 : f[4][1] < 0 ? .5F : f[4][0] != 0 ? .6F : .8F;
			for (int k = 0; k < 4; k++)
				vc.vertex(m, f[k][0], f[k][1], f[k][2]).color((int) (r * shade), (int) (g * shade), (int) (b * shade), alpha).uv(u, v)
						.overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(nm, f[4][0], f[4][1], f[4][2]).endVertex();
		}
	}
}
