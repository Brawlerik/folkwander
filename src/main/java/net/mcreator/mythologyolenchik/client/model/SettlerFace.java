package net.mcreator.mythologyolenchik.client.model;

import java.util.HashMap;
import java.util.Map;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * Міміка жителя поверх намальованого обличчя: повіки (кліпає, мружиться, спить), брови (вгору — подив, донизу до
 * носа — гнів, вгору до носа — журба), рот (говорить, співає, жує, усміхається, кривиться) і сльози. Усе малюється
 * пікселями з тієї самої текстури — шкіра, брови, губи беруться зі свого ж обличчя, тож пасує до кожного жителя. Де
 * на текстурі очі, брови й рот, визначається один раз із самої картинки.
 */
public final class SettlerFace {
	/** Вираз обличчя на цей кадр. */
	public static final class Expr {
		/** Верхні повіки 0..1 (1 — заплющені), нижні — примруження 0..1. */
		public float lid, squint;
		/** Брови: зсув угору в пікселях; нахил: + — внутрішні кінці донизу (гнів), − — вгору (журба). */
		public float browUp, browTilt;
		/** Рот: відкритий 0..1, округлий 0..1 (о, у), усмішка −1..1 (−1 — кутики донизу). */
		public float open, round, smile;
		/** Сльози 0..1. */
		public float tears;

		public void clear() {
			lid = squint = browUp = browTilt = open = round = smile = tears = 0;
		}

		boolean neutral() {
			return lid < 0.05F && squint < 0.05F && Math.abs(browUp) < 0.05F && Math.abs(browTilt) < 0.03F && open < 0.04F && Math.abs(smile) < 0.05F && tears <= 0;
		}
	}

	/** Де що на обличчі (у клітинках 8×8 лицевої грані голови) і з яких пікселів брати кольори. */
	private record Face(int eyeRow, boolean brows, int mouthRow, int skinX, int skinY, int browX, int browY, int whiteX, int whiteY, int lipX, int lipY) {
	}

	private static final Map<ResourceLocation, Face> FACES = new HashMap<>();
	private static final Face DEFAULT = new Face(3, true, 6, 11, 11, 9, 10, 9, 11, 11, 14);
	private static final float TEX_W = 64, TEX_H = 80;

	private SettlerFace() {
	}

	private static Face face(ResourceLocation tex) {
		Face f = FACES.get(tex);
		if (f != null)
			return f;
		f = DEFAULT;
		try {
			var res = Minecraft.getInstance().getResourceManager().getResource(tex);
			if (res.isPresent())
				try (var in = res.get().open(); NativeImage img = NativeImage.read(in)) {
					f = analyse(img);
				}
		} catch (Exception ignored) {
		}
		FACES.put(tex, f);
		return f;
	}

	/** Щільність текстури: 1 — ванільна 64×80, 2 — удвічі детальніша (координати лишаються в клітинках 64×80). */
	private static int k = 1;

	private static int[] rgb(NativeImage img, int x, int y) {
		int c = img.getPixelRGBA(x * k + k / 2, y * k + k / 2);
		return new int[] {c & 255, c >> 8 & 255, c >> 16 & 255, c >>> 24};
	}

	private static float lum(int[] c) {
		return 0.3F * c[0] + 0.59F * c[1] + 0.11F * c[2];
	}

	private static int white(int[] c) {
		int lo = Math.min(c[0], Math.min(c[1], c[2])), hi = Math.max(c[0], Math.max(c[1], c[2]));
		return c[3] > 128 && lo >= 160 && hi - lo < 60 ? lo : 0;
	}

	private static float red(int[] c) {
		return c[0] - (c[1] + c[2]) / 2F;
	}

	/** Обличчя — клітинки (8..15, 8..15) текстури; стовпці 1–2 і 5–6 — очі. */
	private static Face analyse(NativeImage img) {
		if (img.getWidth() < 64 || img.getHeight() < 16)
			return DEFAULT;
		k = Math.max(1, img.getWidth() / 64);
		int eyeRow = 3, best = 0, whiteCol = 1;
		for (int r = 1; r <= 5; r++)
			for (int pair = 0; pair < 2; pair++) {
				int a = pair == 0 ? 1 : 2, b = 7 - a;
				int wa = white(rgb(img, 8 + a, 8 + r)), wb = white(rgb(img, 8 + b, 8 + r));
				if (wa > 0 && wb > 0 && wa + wb > best) {
					best = wa + wb;
					eyeRow = r;
					whiteCol = a;
				}
			}
		int skinX = 8 + 3, skinY = 8 + eyeRow;
		int[] skin = rgb(img, skinX, skinY);
		if (white(skin) > 0 || lum(skin) < 60) {
			skinX = 8;
			skinY = 8 + Math.min(7, eyeRow + 1);
			skin = rgb(img, skinX, skinY);
		}
		float ls = lum(skin);
		int[] b1 = rgb(img, 9, 8 + eyeRow - 1), b2 = rgb(img, 14, 8 + eyeRow - 1), mid = rgb(img, 11, 8 + eyeRow - 1);
		boolean brows = eyeRow >= 1 && lum(b1) < ls * 0.78F && lum(b2) < ls * 0.78F && Math.abs(lum(mid) - ls) < ls * 0.18F;
		int mouthRow = Math.min(7, eyeRow + 3);
		float bestRed = 12;
		for (int r = eyeRow + 2; r <= 7; r++) {
			float d = (red(rgb(img, 11, 8 + r)) + red(rgb(img, 12, 8 + r))) / 2 - red(skin);
			if (d > bestRed) {
				bestRed = d;
				mouthRow = r;
			}
		}
		return new Face(eyeRow, brows, mouthRow, skinX, skinY, 9, 8 + eyeRow - 1, 8 + whiteCol, 8 + eyeRow, 11, 8 + mouthRow);
	}

	// ---------------------------------------------------------------- малювання

	private static final Vector4f POS = new Vector4f();
	private static final Vector3f NORMAL = new Vector3f();

	/** Малює вираз; pose — у системі голови (як після head.translateAndRotate). */
	public static void render(ResourceLocation tex, Expr ex, PoseStack.Pose pose, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a) {
		if (tex == null || ex.neutral())
			return;
		Face f = face(tex);
		Matrix4f m = pose.pose();
		NORMAL.set(0, 0, -1);
		pose.normal().transform(NORMAL);
		float eyeTop = -8 + f.eyeRow(), eyeBot = eyeTop + 1;
		float lash = 0.4F;
		// повіки
		if (ex.lid > 0.05F) {
			float h = Math.min(1, ex.lid);
			for (float x0 : new float[] {-3, 1}) {
				quad(m, vc, f.skinX(), f.skinY(), x0, eyeTop, x0 + 2, eyeTop + h, 0.06F, 0, light, overlay, r * 0.95F, g * 0.92F, b * 0.9F, a);
				if (h > 0.3F)
					px(m, vc, f, true, x0, eyeTop + h - 0.22F, x0 + 2, eyeTop + h, 0.1F, light, overlay, r * lash, g * lash, b * lash, a);
			}
		}
		if (ex.squint > 0.05F)
			for (float x0 : new float[] {-3, 1})
				quad(m, vc, f.skinX(), f.skinY(), x0, eyeBot - 0.45F * ex.squint, x0 + 2, eyeBot, 0.06F, 0, light, overlay, r * 0.97F, g * 0.94F, b * 0.92F, a);
		// брови
		if (f.brows() && (Math.abs(ex.browUp) > 0.05F || Math.abs(ex.browTilt) > 0.03F)) {
			float by = eyeTop - 1;
			for (float x0 : new float[] {-3, 1})
				quad(m, vc, f.skinX(), f.skinY(), x0 - 0.05F, by, x0 + 2.05F, by + 1, 0.05F, 0, light, overlay, r, g, b, a);
			float y0 = by - ex.browUp + 0.1F;
			quad(m, vc, f.browX(), f.browY(), -3, y0, -1, y0 + 0.8F, 0.1F, ex.browTilt * 0.45F, light, overlay, r, g, b, a);
			quad(m, vc, f.browX(), f.browY(), 1, y0, 3, y0 + 0.8F, 0.1F, -ex.browTilt * 0.45F, light, overlay, r, g, b, a);
		}
		// рот
		float mt = -8 + f.mouthRow();
		if (ex.open > 0.04F) {
			float w = 1 - 0.3F * ex.round, h = 0.35F + 1.25F * ex.open;
			quad(m, vc, f.skinX(), f.skinY(), -w, mt + 0.05F, w, mt + 0.05F + h, 0.1F, 0, light, overlay, r * 0.34F, g * 0.15F, b * 0.14F, a);
			if (ex.open > 0.45F && ex.round < 0.5F)
				quad(m, vc, f.whiteX(), f.whiteY(), -w + 0.2F, mt + 0.05F, w - 0.2F, mt + 0.3F, 0.12F, 0, light, overlay, r * 0.95F, g * 0.93F, b * 0.88F, a);
		}
		if (Math.abs(ex.smile) > 0.05F) {
			float cy = mt + 0.25F - 0.65F * ex.smile;
			quad(m, vc, f.lipX(), f.lipY(), -1.9F, cy, -0.95F, cy + 0.55F, 0.1F, 0, light, overlay, r, g, b, a);
			quad(m, vc, f.lipX(), f.lipY(), 0.95F, cy, 1.9F, cy + 0.55F, 0.1F, 0, light, overlay, r, g, b, a);
		}
		// сльози
		if (ex.tears > 0) {
			float len = 0.5F + 1.6F * ex.tears;
			quad(m, vc, f.whiteX(), f.whiteY(), -1.75F, eyeBot, -1.3F, eyeBot + len, 0.1F, 0, light, overlay, r * 0.6F, g * 0.8F, b, a);
			quad(m, vc, f.whiteX(), f.whiteY(), 1.3F, eyeBot, 1.75F, eyeBot + len, 0.1F, 0, light, overlay, r * 0.6F, g * 0.8F, b, a);
		}
	}

	private static void px(Matrix4f m, VertexConsumer vc, Face f, boolean brow, float x0, float y0, float x1, float y1, float lift, int light, int overlay, float r, float g,
			float b, float a) {
		if (f.brows())
			quad(m, vc, f.browX(), f.browY(), x0, y0, x1, y1, lift, 0, light, overlay, 1, 1, 1, a);
		else
			quad(m, vc, f.skinX(), f.skinY(), x0, y0, x1, y1, lift, 0, light, overlay, r, g, b, a);
	}

	/**
	 * Прямокутник на лицевій грані (z = −4, трохи попереду на lift пікселя), одним кольором — пікселем (tx, ty) текстури,
	 * помноженим на r, g, b. Кут — поворот у площині обличчя навколо центру.
	 */
	private static void quad(Matrix4f m, VertexConsumer vc, int tx, int ty, float x0, float y0, float x1, float y1, float lift, float angle, int light, int overlay, float r,
			float g, float b, float a) {
		float u = (tx + 0.5F) / TEX_W, v = (ty + 0.5F) / TEX_H, z = (-4 - lift) / 16F;
		float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2, cos = (float) Math.cos(angle), sin = (float) Math.sin(angle);
		float[][] corners = {{x1, y0}, {x0, y0}, {x0, y1}, {x1, y1}};
		for (float[] c : corners) {
			float dx = c[0] - cx, dy = c[1] - cy;
			float x = cx + dx * cos - dy * sin, y = cy + dx * sin + dy * cos;
			m.transform(POS.set(x / 16F, y / 16F, z, 1));
			vc.vertex(POS.x(), POS.y(), POS.z(), r, g, b, a, u, v, overlay, light, NORMAL.x(), NORMAL.y(), NORMAL.z());
		}
	}
}
