package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Обрис міського муру. Мур не квадратний: він огинає квартали — кожну вулицю з її рядом будинків — і там, де
 * квартали коротші, заходить углиб, а вздовж довгих вулиць випинається. Брами — у кінцях головної й поперечної вулиць.
 * <p>
 * Обрис — об'єднання прямокутників (квартали з відступом), «закрите» морфологічно (вузькі щілини між кварталами
 * заливаються), тож мур іде рівними відтинками з уступами, а не зубчастою пилкою. Глибина клітинки — відстань (за
 * Чебишовим) до зовнішнього краю: 1 — зовнішнє лице муру, 2 — внутрішнє. Вежі — на кутах обрису й обабіч брам.
 * Усе обчислюється детерміновано з прямокутників, тож генерація (будь-який чанк) і варта бачать один і той самий мур.
 */
public final class CityWall {
	/** Скільки блоків заливаємо між кварталами (щілини вужчі за 2·CLOSE+1 зникають). */
	static final int CLOSE = 2, MAXD = 9;

	final int cx, cz, x0, z0, sx, sz;
	final byte[] depth; // 0 — поза містом
	final boolean[] tower;
	/** Внутрішнє лице муру на осі вулиці в кожну сторону (+X, -X, +Z, -Z): як колишнє W квадратного муру. */
	final int[] gate = new int[4];
	/** Центри веж (для стрільців на мурах). */
	final List<int[]> towers = new ArrayList<>();
	final int radius;

	private static final Map<Long, CityWall> CACHE = new ConcurrentHashMap<>();

	/** Квадратний мур старих міст (півсторона W): той самий обрис, що й раніше. */
	static int[] square(int cx, int cz, int w) {
		return new int[] {cx - w - 1, cz - w - 1, cx + w + 1, cz + w + 1};
	}

	static CityWall of(int cx, int cz, int[] rects) {
		long k = Arrays.hashCode(rects) * 31L + cx * 73856093L ^ cz * 19349663L;
		CityWall w = CACHE.get(k);
		if (w == null) {
			if (CACHE.size() > 64)
				CACHE.clear();
			w = new CityWall(cx, cz, rects);
			CACHE.put(k, w);
		}
		return w;
	}

	private CityWall(int cx, int cz, int[] r) {
		this.cx = cx;
		this.cz = cz;
		int a = Integer.MAX_VALUE, b = Integer.MAX_VALUE, c = Integer.MIN_VALUE, d = Integer.MIN_VALUE;
		for (int i = 0; i + 3 < r.length; i += 4) {
			a = Math.min(a, r[i]);
			b = Math.min(b, r[i + 1]);
			c = Math.max(c, r[i + 2]);
			d = Math.max(d, r[i + 3]);
		}
		int pad = CLOSE + 2;
		x0 = a - pad;
		z0 = b - pad;
		sx = c - a + 1 + 2 * pad;
		sz = d - b + 1 + 2 * pad;
		boolean[] m = new boolean[sx * sz];
		for (int i = 0; i + 3 < r.length; i += 4)
			for (int x = r[i]; x <= r[i + 2]; x++)
				for (int z = r[i + 1]; z <= r[i + 3]; z++)
					m[(x - x0) * sz + (z - z0)] = true;
		// закриття: розширити на CLOSE, потім стиснути на CLOSE — заливає вузькі щілини, опуклі кути не чіпає
		m = erode(dilate(m));
		fillHoles(m);
		straighten(m);
		depth = new byte[sx * sz];
		// глибина від краю (Чебишов): хвиля з-поза меж
		int[] q = new int[sx * sz];
		int qh = 0, qt = 0;
		for (int x = 0; x < sx; x++)
			for (int z = 0; z < sz; z++) {
				int i = x * sz + z;
				if (!m[i])
					continue;
				boolean edge = false;
				for (int dx = -1; dx <= 1 && !edge; dx++)
					for (int dz = -1; dz <= 1 && !edge; dz++) {
						int nx = x + dx, nz = z + dz;
						edge = nx < 0 || nz < 0 || nx >= sx || nz >= sz || !m[nx * sz + nz];
					}
				if (edge) {
					depth[i] = 1;
					q[qt++] = i;
				}
			}
		while (qh < qt) {
			int i = q[qh++], x = i / sz, z = i % sz, dv = depth[i];
			if (dv >= MAXD)
				continue;
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++) {
					int nx = x + dx, nz = z + dz;
					if (nx < 0 || nz < 0 || nx >= sx || nz >= sz)
						continue;
					int j = nx * sz + nz;
					if (m[j] && depth[j] == 0) {
						depth[j] = (byte) (dv + 1);
						q[qt++] = j;
					}
				}
		}
		for (int i = 0; i < m.length; i++)
			if (m[i] && depth[i] == 0)
				depth[i] = MAXD;
		// брами: від центру по осі вулиці до краю
		for (int s = 0; s < 4; s++) {
			int g = 0;
			while (g < 400 && depthAt(cx + sx(s) * (g + 1), cz + sz(s) * (g + 1)) > 0)
				g++;
			gate[s] = g - 1; // g — зовнішнє лице (глибина 1), g-1 — внутрішнє
		}
		// вежі на кутах: клітинка зовнішнього лиця, у якої назовні — і по x, і по z (опуклий кут), або лише по діагоналі (кут уступу)
		tower = new boolean[sx * sz];
		List<int[]> corners = new ArrayList<>();
		for (int x = 1; x < sx - 1; x++)
			for (int z = 1; z < sz - 1; z++) {
				if (depth[x * sz + z] != 1)
					continue;
				boolean ox = !in(x - 1, z) || !in(x + 1, z), oz = !in(x, z - 1) || !in(x, z + 1);
				boolean diag = !in(x - 1, z - 1) || !in(x + 1, z - 1) || !in(x - 1, z + 1) || !in(x + 1, z + 1);
				boolean convex = ox && oz, concave = !ox && !oz && diag;
				if (!convex && !concave)
					continue;
				// центр вежі — на 2 блоки всередину від кута
				int ix = x + (in(x + 1, z) && !in(x - 1, z) ? 2 : in(x - 1, z) && !in(x + 1, z) ? -2 : 0);
				int iz = z + (in(x, z + 1) && !in(x, z - 1) ? 2 : in(x, z - 1) && !in(x, z + 1) ? -2 : 0);
				if (concave) { // кут уступу: зсередини до діагонального «вирізу» не тягнемось
					ix = x + (!in(x - 1, z - 1) || !in(x - 1, z + 1) ? 2 : -2);
					iz = z + (!in(x - 1, z - 1) || !in(x + 1, z - 1) ? 2 : -2);
				}
				boolean near = false;
				for (int[] t : corners)
					near |= Math.max(Math.abs(t[0] - ix), Math.abs(t[1] - iz)) < (concave ? 14 : 9);
				// біля брами — свої вежі
				for (int s = 0; s < 4 && !near; s++) {
					int gx = cx + sx(s) * (gate[s] + 1) - x0, gz = cz + sz(s) * (gate[s] + 1) - z0;
					near = Math.max(Math.abs(gx - ix), Math.abs(gz - iz)) < 12;
				}
				if (!near)
					corners.add(new int[] {ix, iz});
			}
		for (int[] t : corners) {
			towers.add(new int[] {t[0] + x0, t[1] + z0});
			mark(t[0], t[1]);
		}
		// вежі обабіч брам: на зсуві 3..6 від осі, усю товщу до глибини 5
		for (int s = 0; s < 4; s++)
			for (int l : new int[] {-1, 1}) {
				int[] p = at(s, gate[s] - 1, l * 5);
				mark(p[0] - x0, p[1] - z0);
			}
		int rr = 0;
		for (int g : gate)
			rr = Math.max(rr, g);
		radius = Math.max(rr, Math.max(Math.max(cx - x0, x0 + sx - cx), Math.max(cz - z0, z0 + sz - cz)));
	}

	private void mark(int tx, int tz) {
		for (int x = tx - 2; x <= tx + 2; x++)
			for (int z = tz - 2; z <= tz + 2; z++)
				if (in(x, z) && depth[x * sz + z] <= 3) // лише в товщі муру: мур тепер упритул до домів
					tower[x * sz + z] = true;
	}

	private boolean in(int x, int z) {
		return x >= 0 && z >= 0 && x < sx && z < sz && depth[x * sz + z] > 0;
	}

	private boolean[] dilate(boolean[] m) {
		boolean[] a = new boolean[m.length], b = new boolean[m.length];
		for (int x = 0; x < sx; x++)
			for (int z = 0; z < sz; z++)
				if (m[x * sz + z])
					for (int k = Math.max(0, x - CLOSE); k <= Math.min(sx - 1, x + CLOSE); k++)
						a[k * sz + z] = true;
		for (int x = 0; x < sx; x++)
			for (int z = 0; z < sz; z++)
				if (a[x * sz + z])
					for (int k = Math.max(0, z - CLOSE); k <= Math.min(sz - 1, z + CLOSE); k++)
						b[x * sz + k] = true;
		return b;
	}

	private boolean[] erode(boolean[] m) {
		boolean[] inv = new boolean[m.length];
		for (int i = 0; i < m.length; i++)
			inv[i] = !m[i];
		// краї сітки — «поза містом»
		boolean[] d = dilate(inv);
		boolean[] out = new boolean[m.length];
		for (int x = 0; x < sx; x++)
			for (int z = 0; z < sz; z++)
				out[x * sz + z] = !d[x * sz + z] && x >= CLOSE && z >= CLOSE && x < sx - CLOSE && z < sz - CLOSE;
		return out;
	}

	/**
	 * Залити внутрішні дірки: незабудована латка, оточена кварталами з усіх боків, — це двір міста, а не «поза мурами».
	 * Без цього мур обводив її кільцем із вежами посеред міста.
	 */
	private void fillHoles(boolean[] m) {
		boolean[] out = new boolean[m.length];
		int[] q = new int[m.length];
		int qh = 0, qt = 0;
		for (int x = 0; x < sx; x++)
			for (int z = 0; z < sz; z++)
				if ((x == 0 || z == 0 || x == sx - 1 || z == sz - 1) && !m[x * sz + z] && !out[x * sz + z]) {
					out[x * sz + z] = true;
					q[qt++] = x * sz + z;
				}
		while (qh < qt) {
			int i = q[qh++], x = i / sz, z = i % sz;
			int[][] nb = {{x + 1, z}, {x - 1, z}, {x, z + 1}, {x, z - 1}};
			for (int[] n : nb) {
				if (n[0] < 0 || n[1] < 0 || n[0] >= sx || n[1] >= sz)
					continue;
				int j = n[0] * sz + n[1];
				if (!m[j] && !out[j]) {
					out[j] = true;
					q[qt++] = j;
				}
			}
		}
		for (int i = 0; i < m.length; i++)
			if (!out[i])
				m[i] = true;
	}

	static int sx(int side) {
		return side == 0 ? 1 : side == 1 ? -1 : 0;
	}

	static int sz(int side) {
		return side == 2 ? 1 : side == 3 ? -1 : 0;
	}

	/** Глибина в місті: 0 — поза мурами, 1 — зовнішнє лице муру (зубці), 2–3 — прохід, далі — місто. */
	public int depthAt(int x, int z) {
		int i = x - x0, j = z - z0;
		if (i < 0 || j < 0 || i >= sx || j >= sz)
			return 0;
		return depth[i * sz + j];
	}

	public boolean inside(double x, double z) {
		return depthAt((int) Math.floor(x), (int) Math.floor(z)) > 0;
	}

	public boolean towerAt(int x, int z) {
		int i = x - x0, j = z - z0;
		return i >= 0 && j >= 0 && i < sx && j < sz && tower[i * sz + j];
	}

	/** Чи це тіло муру (з вежами) — його не розібрати. */
	public boolean wallAt(int x, int z) {
		int d = depthAt(x, z);
		return d > 0 && (d <= 3 || d <= 5 && towerAt(x, z));
	}

	/** Точка біля брами: сторона, відстань від центру по осі, зсув уздовж муру. */
	/**
	 * Брама — посеред прямого відтинку муру: у смузі ±GATE_HALF від осі вулиці обрис вирівнюємо до найдальшої точки, тож
	 * брама не лягає в кут чи уступ, а відкривається просто у вулицю (між брамою й кварталами — вимощений передбрамний майдан).
	 */
	static final int GATE_HALF = 11;

	private void straighten(boolean[] m) {
		for (int s = 0; s < 4; s++) {
			int far = 0;
			for (int l = -GATE_HALF; l <= GATE_HALF; l++) {
				int g = 0;
				while (g < 400 && inM(m, s, g + 1, l))
					g++;
				if (l == 0 || g > far && inM(m, s, 0, l))
					far = Math.max(far, g);
			}
			for (int l = -GATE_HALF; l <= GATE_HALF; l++)
				for (int g = 0; g <= far; g++) {
					int x = cx + sx(s) * g + (s <= 1 ? 0 : l) - x0, z = cz + sz(s) * g + (s <= 1 ? l : 0) - z0;
					if (x >= 0 && z >= 0 && x < sx && z < sz)
						m[x * sz + z] = true;
				}
		}
	}

	private boolean inM(boolean[] m, int s, int g, int l) {
		int x = cx + sx(s) * g + (s <= 1 ? 0 : l) - x0, z = cz + sz(s) * g + (s <= 1 ? l : 0) - z0;
		return x >= 0 && z >= 0 && x < sx && z < sz && m[x * sz + z];
	}

	public int[] at(int side, int dist, int l) {
		return switch (side) {
			case 0 -> new int[] {cx + dist, cz + l};
			case 1 -> new int[] {cx - dist, cz + l};
			case 2 -> new int[] {cx + l, cz + dist};
			default -> new int[] {cx + l, cz - dist};
		};
	}

	public boolean near(double x, double z, int margin) {
		return x >= x0 - margin && z >= z0 - margin && x < x0 + sx + margin && z < z0 + sz + margin;
	}
}
