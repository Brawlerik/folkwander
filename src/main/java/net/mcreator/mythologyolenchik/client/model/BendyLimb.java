package net.mcreator.mythologyolenchik.client.model;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

/**
 * Кінцівка, що гнеться в лікті чи коліні плавно, а не двома брусками зі щілиною. Той самий брусок, що й у ModelPart
 * (та сама розгортка текстури — шкіри не перемальовуються), але бічні грані нарізані поперек на смужки; у зоні згину
 * кожна смужка повернута на свою частку кута, а середня лінія кінцівки йде дугою. Вище зони — плече (стегно) як було,
 * нижче — передпліччя (гомілка) повернуте на весь кут. Згин — навколо осі X кінцівки: від'ємний — уперед (лікоть),
 * додатний — назад (коліно).
 */
public final class BendyLimb {
	/** Смужок у зоні згину. */
	private static final int BANDS = 6;
	private final float minY, maxY, centreZ, zoneStart, zone;
	/** Грані: 4 вершини × (x, y, z, u, v) і нормаль. */
	private final float[][] faces = new float[6][];
	private final float[][] normals = new float[6][];

	/**
	 * @param u,v       texOffs бруска
	 * @param x,y,z,w,h,d брусок, як в addBox
	 * @param joint     де згин (y у координатах частини), @param zone довжина зони згину
	 */
	public BendyLimb(int u, int v, float x, float y, float z, float w, float h, float d, boolean mirror, float texW, float texH, float joint, float zone) {
		this.minY = y;
		this.maxY = y + h;
		this.centreZ = z + d / 2;
		this.zone = zone;
		this.zoneStart = joint - zone / 2;
		float x0 = x, x1 = x + w, y0 = y, y1 = y + h, z0 = z, z1 = z + d;
		if (mirror) {
			float t = x1;
			x1 = x0;
			x0 = t;
		}
		// вершини — як у ModelPart.Cube
		float[] p7 = {x0, y0, z0}, p0 = {x1, y0, z0}, p1 = {x1, y1, z0}, p2 = {x0, y1, z0}, p3 = {x0, y0, z1}, p4 = {x1, y0, z1}, p5 = {x1, y1, z1}, p6 = {x0, y1, z1};
		float f4 = u, f5 = u + d, f6 = u + d + w, f7 = u + d + w + w, f8 = u + d + w + d, f9 = u + d + w + d + w;
		float f10 = v, f11 = v + d, f12 = v + d + h;
		face(0, new float[][] {p4, p3, p7, p0}, f5, f10, f6, f11, texW, texH, mirror, 0, -1, 0);
		face(1, new float[][] {p1, p2, p6, p5}, f6, f11, f7, f10, texW, texH, mirror, 0, 1, 0);
		face(2, new float[][] {p7, p3, p6, p2}, f4, f11, f5, f12, texW, texH, mirror, -1, 0, 0);
		face(3, new float[][] {p0, p7, p2, p1}, f5, f11, f6, f12, texW, texH, mirror, 0, 0, -1);
		face(4, new float[][] {p4, p0, p1, p5}, f6, f11, f8, f12, texW, texH, mirror, 1, 0, 0);
		face(5, new float[][] {p3, p4, p5, p6}, f8, f11, f9, f12, texW, texH, mirror, 0, 0, 1);
	}

	private void face(int i, float[][] p, float u0, float v0, float u1, float v1, float tw, float th, boolean mirror, float nx, float ny, float nz) {
		float[][] uv = {{u1 / tw, v0 / th}, {u0 / tw, v0 / th}, {u0 / tw, v1 / th}, {u1 / tw, v1 / th}};
		float[] out = new float[20];
		for (int k = 0; k < 4; k++) {
			int s = mirror ? 3 - k : k;
			out[k * 5] = p[s][0];
			out[k * 5 + 1] = p[s][1];
			out[k * 5 + 2] = p[s][2];
			out[k * 5 + 3] = uv[s][0];
			out[k * 5 + 4] = uv[s][1];
		}
		faces[i] = out;
		normals[i] = new float[] {mirror ? -nx : nx, ny, nz};
	}

	// ---------------------------------------------------------------- геометрія згину

	/** Кут повороту перерізу на висоті y. */
	private float angle(float y, float bend) {
		float t = (y - zoneStart) / zone;
		return bend * (t <= 0 ? 0 : t >= 1 ? 1 : t);
	}

	/** Точка середньої лінії на висоті y: [y, z] (відносно centreZ). */
	private void centre(float y, float bend, float[] out) {
		float s = y - zoneStart;
		if (s <= 0 || Math.abs(bend) < 1e-4F) {
			out[0] = y;
			out[1] = 0;
			return;
		}
		float k = bend / zone, a = Math.min(s, zone);
		float cy = zoneStart + (float) Math.sin(k * a) / k, cz = (1 - (float) Math.cos(k * a)) / k;
		if (s > zone) {
			cy += (s - zone) * (float) Math.cos(bend);
			cz += (s - zone) * (float) Math.sin(bend);
		}
		out[0] = cy;
		out[1] = cz;
	}

	/**
	 * Перехід у систему нижньої частини (передпліччя, гомілки): те, що там намальовано в координатах цілої кінцівки
	 * (предмет у руці, знята шапка), іде за нею.
	 */
	public void toLower(PoseStack pose, float bend) {
		float[] c = new float[2];
		float end = zoneStart + zone;
		centre(end, bend, c);
		pose.translate(0, c[0] / 16F, (centreZ + c[1]) / 16F);
		pose.mulPose(Axis.XP.rotation(bend));
		pose.translate(0, -end / 16F, -centreZ / 16F);
	}

	/** Для ModelPart-«шарніра»: [y, z] точки, куди переходить кінець зони згину. */
	public float[] lowerPivot(float bend) {
		float[] c = new float[2];
		centre(zoneStart + zone, bend, c);
		return new float[] {c[0], centreZ + c[1], zoneStart + zone, centreZ};
	}

	private final float[] c = new float[2];
	private final Vector4f pos = new Vector4f();
	private final Vector3f nrm = new Vector3f();

	public void render(PoseStack.Pose pose, VertexConsumer vc, int light, int overlay, float r, float g, float b, float a, float bend) {
		Matrix4f m = pose.pose();
		Matrix3f n = pose.normal();
		boolean straight = Math.abs(bend) < 0.01F;
		// межі смужок
		float[] cuts = new float[BANDS + 3];
		int count = 0;
		cuts[count++] = minY;
		if (!straight)
			for (int i = 0; i <= BANDS; i++) {
				float y = zoneStart + zone * i / BANDS;
				if (y > minY + 1e-3F && y < maxY - 1e-3F)
					cuts[count++] = y;
			}
		cuts[count++] = maxY;
		for (int f = 0; f < 6; f++) {
			float[] q = faces[f], nn = normals[f];
			if (nn[1] != 0) {
				// торець: усі вершини на одній висоті
				emit(m, n, vc, q, 0, 0, bend, nn, light, overlay, r, g, b, a, true);
				continue;
			}
			for (int i = 0; i + 1 < count; i++) {
				float ya = cuts[i], yb = cuts[i + 1];
				emit(m, n, vc, q, ya, yb, bend, nn, light, overlay, r, g, b, a, false);
			}
		}
	}

	/** Одна смужка бічної грані (від ya до yb) або торець (cap). */
	private void emit(Matrix4f m, Matrix3f n, VertexConsumer vc, float[] q, float ya, float yb, float bend, float[] nn, int light, int overlay, float r, float g, float b,
			float a, boolean cap) {
		for (int k = 0; k < 4; k++) {
			float x = q[k * 5], y = q[k * 5 + 1], z = q[k * 5 + 2], u = q[k * 5 + 3], v = q[k * 5 + 4];
			if (!cap) {
				// вершина зверху (у плеча) — до ya, знизу — до yb; v — відповідно вздовж грані
				float ty = Math.abs(y - minY) < 1e-4F ? ya : yb;
				float vTop = vAt(q, k, true), vBot = vAt(q, k, false);
				v = vTop + (vBot - vTop) * (ty - minY) / (maxY - minY);
				y = ty;
			}
			float ang = angle(y, bend);
			// поворот перерізу і зсув на середню лінію
			float dz = z - centreZ;
			centre(y, bend, c);
			float sin = (float) Math.sin(ang), cos = (float) Math.cos(ang);
			float py = c[0] - dz * sin, pz = centreZ + c[1] + dz * cos;
			m.transform(pos.set(x / 16F, py / 16F, pz / 16F, 1));
			nrm.set(nn[0], nn[1] * cos - nn[2] * sin, nn[1] * sin + nn[2] * cos);
			n.transform(nrm);
			vc.vertex(pos.x(), pos.y(), pos.z(), r, g, b, a, u, v, overlay, light, nrm.x(), nrm.y(), nrm.z());
		}
	}

	/** v-координата тієї вершини пари (верхньої чи нижньої), що має ті самі x, z, що й вершина k. */
	private float vAt(float[] q, int k, boolean wantTop) {
		float x = q[k * 5], z = q[k * 5 + 2];
		for (int j = 0; j < 4; j++)
			if (Math.abs(q[j * 5] - x) < 1e-4F && Math.abs(q[j * 5 + 2] - z) < 1e-4F && (Math.abs(q[j * 5 + 1] - minY) < 1e-4F) == wantTop)
				return q[j * 5 + 4];
		return q[k * 5 + 4];
	}
}
