package net.mcreator.mythologyolenchik.client.model;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Плавний перехід між анімаціями: коли змінюється стан (дія, емоція, сидить/лежить...), остання показана поза
 * запам'ятовується і нова «перетікає» з неї за кілька тіків, а не стрибає. Працює для будь-якої моделі: частини
 * (зсув, поворот, масштаб) і довільні додаткові числа (згин ліктів, міміка). Один такий об'єкт — на одну істоту.
 */
public final class PoseBlend {
	private static final int PER_PART = 9;
	private final int parts, extras;
	private final float[] from, last, cur;
	private long key = Long.MIN_VALUE;
	private float start = -1e9F, lastAge = -1e9F, duration = 8;

	public PoseBlend(int parts, int extras) {
		this.parts = parts;
		this.extras = extras;
		int n = parts * PER_PART + extras;
		from = new float[n];
		last = new float[n];
		cur = new float[n];
	}

	public static float smooth(float u) {
		u = Mth.clamp(u, 0, 1);
		return u * u * (3 - 2 * u);
	}

	/** Поточна поза частин і додаткових чисел — у масив (порядок: частини, потім extras). */
	public static void read(ModelPart[] ps, float[] ex, float[] out) {
		int i = 0;
		for (ModelPart p : ps) {
			out[i++] = p.x;
			out[i++] = p.y;
			out[i++] = p.z;
			out[i++] = p.xRot;
			out[i++] = p.yRot;
			out[i++] = p.zRot;
			out[i++] = p.xScale;
			out[i++] = p.yScale;
			out[i++] = p.zScale;
		}
		if (ex != null)
			System.arraycopy(ex, 0, out, i, ex.length);
	}

	public static void write(float[] in, ModelPart[] ps, float[] ex) {
		int i = 0;
		for (ModelPart p : ps) {
			p.x = in[i++];
			p.y = in[i++];
			p.z = in[i++];
			p.xRot = in[i++];
			p.yRot = in[i++];
			p.zRot = in[i++];
			p.xScale = in[i++];
			p.yScale = in[i++];
			p.zScale = in[i++];
		}
		if (ex != null)
			System.arraycopy(in, i, ex, 0, ex.length);
	}

	/**
	 * Застосувати перехід. Цільову позу вже виставлено в частинах (і extras); якщо key змінився — почати перехід
	 * тривалістю dur тіків від того, що було на екрані востаннє (навіть посеред попереднього переходу).
	 */
	public void apply(long newKey, float age, float dur, ModelPart[] ps, float[] ex) {
		read(ps, ex, cur);
		if (age - lastAge > 6 || age < lastAge - 0.01F) {
			// давно не малювали (вийшов з поля зору) — без переходу
			key = newKey;
			start = -1e9F;
		} else if (newKey != key) {
			key = newKey;
			System.arraycopy(last, 0, from, 0, last.length);
			start = age;
			duration = Math.max(1, dur);
		}
		lastAge = age;
		float w = smooth((age - start) / duration);
		if (w < 1) {
			for (int i = 0; i < cur.length; i++)
				cur[i] = from[i] + (cur[i] - from[i]) * w;
			write(cur, ps, ex);
		}
		System.arraycopy(cur, 0, last, 0, cur.length);
	}

	/** Пружина з загасанням — для інерції (руки доходять і хитаються після зупинки, борода маяє). */
	public static final class Spring {
		public float x, v;
		private boolean init;

		public float update(float target, float dt, float omega, float zeta) {
			if (!init || dt > 6) {
				x = target;
				v = 0;
				init = true;
				return x;
			}
			int n = Math.max(1, (int) Math.ceil(dt / 0.25F));
			float h = dt / n;
			for (int i = 0; i < n; i++) {
				float a = omega * omega * (target - x) - 2 * zeta * omega * v;
				v += a * h;
				x += v * h;
			}
			return x;
		}
	}
}
