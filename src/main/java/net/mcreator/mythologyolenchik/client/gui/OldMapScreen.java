package net.mcreator.mythologyolenchik.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.math.Axis;

import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.settlement.OldMap;

import java.util.Random;
import java.util.List;
import java.util.ArrayList;

/**
 * Стара мапа краю: пергамент, чорнило, штриховане море, звивисті річки, пунктир шляхів, деревця лісів,
 * значки селищ, корчем, пошт, млина, ярмарків і таборів із підписами. Усе нерухоме малюється раз у картинку,
 * щокадру — лише сама картинка, значки й підписи. Коліщатко — наблизити, тягнути мишею — гортати.
 */
public class OldMapScreen extends Screen {
	private static final ResourceLocation ICONS = new ResourceLocation("mythology_olenchik", "textures/gui/old_map_icons.png");
	/** Пікселів картинки на клітинку місцевості (16 блоків). */
	private static final int PX = 4;
	private static final int INK = 0xFF3A2614, INK_SOFT = 0xFF6B4A2A, GREEN_INK = 0xFF2E4A22;

	private final OldMap.View v;
	private final int size = OldMap.N * PX;
	private DynamicTexture texture;
	private ResourceLocation id;
	private float zoom = 1, panX, panY;
	private boolean dragging;
	/** Географічні підписи: моря, озера, затоки, річки, гори, болота, пустелі, сніги, бори й ліси — з назвами, сталими для місця. */
	private final List<Geo> geo = new ArrayList<>();

	private record Geo(String name, float x, float y, byte kind, float scale) {
	}

	public OldMapScreen(OldMap.View v) {
		super(Component.literal("Стара мапа краю"));
		this.v = v;
	}

	public static void open(OldMap.View v) {
		Minecraft.getInstance().setScreen(new OldMapScreen(v));
	}

	// ------------------------------------------------------------------ картинка

	/** Світові координати → пікселі картинки. */
	private float ix(double x) {
		return (float) ((x - v.ox()) / OldMap.STEP * PX);
	}

	private float iz(double z) {
		return (float) ((z - v.oz()) / OldMap.STEP * PX);
	}

	private void bake() {
		NativeImage img = new NativeImage(size, size, false);
		Random r = new Random(v.ox() * 31L + v.oz());
		byte[] c = v.cells();
		int n = OldMap.N;
		// пергамент: тепла основа, плями, волокна, темніші краї
		for (int x = 0; x < size; x++)
			for (int y = 0; y < size; y++) {
				double ex = Math.min(x, size - 1 - x) / (double) size, ey = Math.min(y, size - 1 - y) / (double) size;
				double edge = Math.min(1, Math.min(ex, ey) * 7);
				double blot = Math.sin(x * 0.027 + Math.sin(y * 0.016) * 3) * Math.cos(y * 0.022 + Math.sin(x * 0.013) * 2);
				double fiber = Math.sin(x * 0.9 + y * 0.07) * Math.sin(y * 1.3 - x * 0.05);
				int base = (int) (196 + 30 * Math.sqrt(edge) + 7 * blot + 2 * fiber + r.nextInt(4));
				set(img, x, y, Mth.clamp(base + 20, 0, 255), Mth.clamp(base + 3, 0, 255), Mth.clamp(base - 44, 0, 255));
			}
		// підмальовки місцевості: ліси зеленуваті, болота оливкові, гори брунатні — м'які, без клітинок
		for (int x = 0; x < size; x++)
			for (int y = 0; y < size; y++) {
				float wood = field(c, x, y, OldMap.WOOD), swamp = field(c, x, y, OldMap.SWAMP), hill = field(c, x, y, OldMap.HILL);
				float desert = field(c, x, y, OldMap.DESERT), savanna = field(c, x, y, OldMap.SAVANNA);
				float taiga = field(c, x, y, OldMap.TAIGA), snow = field(c, x, y, OldMap.SNOW);
				if (desert > 0) blend(img, x, y, 0xE8, 0xB5, 0x52, desert * 0.66F);
				if (savanna > 0) blend(img, x, y, 0x9D, 0xA6, 0x42, savanna * 0.64F);
				if (taiga > 0) blend(img, x, y, 0x52, 0x79, 0x71, taiga * 0.70F);
				if (snow > 0) blend(img, x, y, 0xEA, 0xF1, 0xF3, snow * 0.81F);
				if (wood > 0.05F)
					blend(img, x, y, 0x8E, 0xA6, 0x66, wood * 0.30F);
				if (swamp > 0.05F)
					blend(img, x, y, 0x7E, 0x8E, 0x62, swamp * 0.32F);
				if (hill > 0.05F)
					blend(img, x, y, 0xB0, 0x8A, 0x58, hill * 0.26F);
			}
		// вода: море й річки одним стилем — плавний берег, чорнильна берегова лінія, брижі, штрихування
		boolean[] water = new boolean[size * size];
		for (int x = 0; x < size; x++)
			for (int y = 0; y < size; y++) {
				double noise = 0.10 * Math.sin(x * 0.31 + y * 0.17) * Math.sin(y * 0.23 - x * 0.11);
				water[x + y * size] = field(c, x, y, OldMap.SEA) + field(c, x, y, OldMap.RIVER) + noise > 0.5;
			}
		for (int i = 0; i < n; i++)
			for (int j = 0; j < n; j++) {
				if (c[i + j * n] != OldMap.RIVER)
					continue;
				for (int[] d : new int[][] {{1, 0}, {0, 1}, {1, 1}, {1, -1}}) {
					int a = i + d[0], b = j + d[1];
					if (a < 0 || b < 0 || a >= n || b >= n || c[a + b * n] != OldMap.RIVER && c[a + b * n] != OldMap.SEA)
						continue;
					stroke(water, i * PX + PX / 2, j * PX + PX / 2, a * PX + PX / 2, b * PX + PX / 2);
				}
			}
		int[] wd = distance(water, true, 16), ld = distance(water, false, 3);
		for (int x = 0; x < size; x++)
			for (int y = 0; y < size; y++) {
				int k = x + y * size;
				if (water[k]) {
					int d = wd[k];
					blend(img, x, y, 0x7A, 0xA4, 0xBE, 0.6F);
					if (d >= 6)
						blend(img, x, y, 0x70, 0x94, 0xA4, Math.min(0.3F, (d - 5) * 0.04F));
					if (d == 1)
						blend(img, x, y, 0x5E, 0x84, 0x96, 0.5F);
					else if (d == 3 || d == 6)
						blend(img, x, y, 0x4C, 0x6E, 0x80, d == 3 ? 0.42F : 0.22F);
					else if (d >= 8 && (y + (int) Math.round(Math.sin(x * 0.42) * 1.4)) % 4 == 0 && ((x / 9 + y / 4) % 3 != 0))
						blend(img, x, y, 0x50, 0x70, 0x82, 0.38F);
				} else if (ld[k] == 1)
					blend(img, x, y, 0x2C, 0x3C, 0x46, 0.85F);
				else if (ld[k] == 2)
					blend(img, x, y, 0x6A, 0x7A, 0x6A, 0.15F);
			}
		// значки місцевості: розсипом, без смуг; нижні перекривають верхні
		for (int j = 0; j < n; j++)
			for (int i = 0; i < n; i++) {
				byte k = c[i + j * n];
				int h = hash(i, j);
				int x = i * PX + 1 + (h & 3) - 1, y = j * PX + 2 + (h >> 2 & 3) - 1;
				if (nearWater(water, ld, x, y, 2))
					continue;
				float roll = (h >>> 8 & 1023) / 1024F;
				if (k == OldMap.WOOD && roll < 0.42F) {
					if ((h >> 4 & 1) == 0)
						tree(img, x, y, 0x46, 0x68, 0x32, 0.9F);
					else
						spruce(img, x, y, 0x34, 0x5A, 0x3C, 0.9F);
				} else if (k == OldMap.HILL && roll < 0.22F)
					hill(img, x, y, (h >> 5 & 1) == 0 ? 3 : 4);
				else if (k == OldMap.SWAMP && roll < 0.30F)
					reeds(img, x, y);
				else if (k == OldMap.TAIGA && roll < 0.40F)
					spruce(img, x, y, 0x26, 0x4A, 0x36, 0.9F);
				else if (k == OldMap.SNOW && roll < 0.20F) {
					if ((h >> 4 & 3) == 0)
						drift(img, x, y);
					else
						snowySpruce(img, x, y);
				} else if (k == OldMap.DESERT && roll < 0.20F) {
					if ((h >> 4 & 3) == 0)
						cactus(img, x, y);
					else
						dune(img, x, y);
				} else if (k == OldMap.SAVANNA && roll < 0.10F) {
					if ((h >> 4 & 1) == 0)
						acacia(img, x, y);
					else
						grass(img, x, y);
				}
				else if (k == OldMap.LAND && roll < 0.012F)
					tree(img, x, y, 0x58, 0x72, 0x3A, 0.75F);
			}
		// ліси лісовиків: густі темні деревця по колу й пунктирна межа
		for (OldMap.Mark m : v.marks())
			if (m.kind() == OldMap.FOREST || m.kind() == OldMap.MASTER_FOREST) {
				int rad = radius(m);
				float fx = ix(m.x()), fz = iz(m.z()), pr = rad / (float) OldMap.STEP * PX;
				Random fr = new Random(m.x() * 7919L + m.z());
				boolean dark = m.kind() == OldMap.MASTER_FOREST;
				int count = (int) (pr * pr * 0.07F);
				List<int[]> pts = new ArrayList<>();
				for (int t = 0; t < count; t++) {
					double a = fr.nextDouble() * Math.PI * 2, d = Math.sqrt(fr.nextDouble()) * pr;
					pts.add(new int[] {(int) (fx + Math.cos(a) * d), (int) (fz + Math.sin(a) * d), fr.nextInt(2)});
				}
				pts.sort((p1, p2) -> Integer.compare(p1[1], p2[1]));
				for (int[] p : pts) {
					if (p[0] < 0 || p[1] < 0 || p[0] >= size || p[1] >= size || water[p[0] + p[1] * size])
						continue;
					if (p[2] == 0)
						tree(img, p[0], p[1], dark ? 0x22 : 0x30, dark ? 0x3E : 0x50, dark ? 0x1E : 0x26, 0.95F);
					else
						spruce(img, p[0], p[1], dark ? 0x1C : 0x26, dark ? 0x36 : 0x46, dark ? 0x22 : 0x2C, 0.95F);
				}
				int steps = (int) (pr * 2 * Math.PI / 2);
				for (int t = 0; t < steps; t++)
					if (t % 4 < 2) {
						double a = t * Math.PI * 2 / steps;
						blend(img, (int) (fx + Math.cos(a) * (pr + 2)), (int) (fz + Math.sin(a) * (pr + 2)), 0x2E, 0x4A, 0x22, 0.6F);
					}
			}
		// шляхи: темна смуга з блідою серединкою, щоб кидалися в очі
		for (int pass = 0; pass < 2; pass++)
			for (int[] road : v.roads()) {
				float phase = 0;
				for (int p = 0; p + 3 < road.length; p += 2) {
					float ax = road[p] / (float) OldMap.STEP * PX, ay = road[p + 1] / (float) OldMap.STEP * PX;
					float bx = road[p + 2] / (float) OldMap.STEP * PX, by = road[p + 3] / (float) OldMap.STEP * PX;
					float len = (float) Math.hypot(bx - ax, by - ay);
					for (float st = 0; st < len; st += 0.4F) {
						phase += 0.4F;
						float t = len == 0 ? 0 : st / len;
						int x = Math.round(ax + (bx - ax) * t), y = Math.round(ay + (by - ay) * t);
						if (pass == 0) {
							for (int dx = -1; dx <= 1; dx++)
								for (int dy = -1; dy <= 1; dy++)
									blend(img, x + dx, y + dy, 0x5A, 0x36, 0x18, dx == 0 || dy == 0 ? 0.55F : 0.3F);
						} else if (phase % 6 < 3.5F)
							blend(img, x, y, 0xE8, 0xD2, 0x9A, 0.75F);
					}
				}
			}
		// кораблик-другий у відкритому морі
		int ships = 0;
		for (int y = 40; y < size - 40 && ships < 3; y += 37)
			for (int x = 40; x < size - 40 && ships < 3; x += 53)
				if (wd[x + y * size] >= 12 && (hash(x, y) & 7) == 0) {
					ship(img, x, y);
					ships++;
				}
		// рамка: подвійна лінія з «градусною» смугою та наріжниками
		int band = 9;
		for (int t = 0; t < size; t++) {
			boolean seg = (t / 22) % 2 == 0;
			for (int e = 0; e <= band; e++)
				for (int[] p : new int[][] {{t, e}, {t, size - 1 - e}, {e, t}, {size - 1 - e, t}}) {
					if (e == 1 || e == band)
						blend(img, p[0], p[1], 0x3A, 0x26, 0x14, 0.95F);
					else if (e >= 3 && e <= band - 2 && seg)
						blend(img, p[0], p[1], 0x3A, 0x26, 0x14, 0.75F);
					else if (e >= 2)
						blend(img, p[0], p[1], 0xEE, 0xDC, 0xB0, 0.6F);
				}
			for (int[] p : new int[][] {{t, band + 3}, {t, size - 4 - band}, {band + 3, t}, {size - 4 - band, t}})
				blend(img, p[0], p[1], 0x3A, 0x26, 0x14, 0.5F);
		}
		for (int[] corner : new int[][] {{0, 0}, {size - band - 1, 0}, {0, size - band - 1}, {size - band - 1, size - band - 1}})
			for (int dx = 0; dx <= band; dx++)
				for (int dy = 0; dy <= band; dy++)
					blend(img, corner[0] + dx, corner[1] + dy, 0x7A, 0x2A, 0x18, (dx + dy) % 3 == 0 ? 0.95F : 0.8F);
		rose(img, size - 52, 54, 30);
		texture = new DynamicTexture(img);
		id = Minecraft.getInstance().getTextureManager().register("mythology_olenchik_old_map", texture);
	}

	/** Частка клітинок виду k довкола пікселя — білінійно, щоб межі були плавні. */
	private float field(byte[] c, int x, int y, byte k) {
		float fx = (x + 0.5F) / PX - 0.5F, fy = (y + 0.5F) / PX - 0.5F;
		int i0 = (int) Math.floor(fx), j0 = (int) Math.floor(fy);
		float tx = fx - i0, ty = fy - j0;
		float a = is(c, i0, j0, k), b = is(c, i0 + 1, j0, k), d = is(c, i0, j0 + 1, k), e = is(c, i0 + 1, j0 + 1, k);
		return (a * (1 - tx) + b * tx) * (1 - ty) + (d * (1 - tx) + e * tx) * ty;
	}

	private static float is(byte[] c, int i, int j, byte k) {
		int n = OldMap.N;
		i = Mth.clamp(i, 0, n - 1);
		j = Mth.clamp(j, 0, n - 1);
		return c[i + j * n] == k ? 1 : 0;
	}

	private void stroke(boolean[] m, int x0, int y0, int x1, int y1) {
		int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) * 2 + 1;
		for (int s = 0; s <= steps; s++) {
			float t = s / (float) steps;
			int x = Math.round(x0 + (x1 - x0) * t), y = Math.round(y0 + (y1 - y0) * t);
			for (int dx = 0; dx <= 1; dx++)
				for (int dy = 0; dy <= 1; dy++)
					if (x + dx >= 0 && y + dy >= 0 && x + dx < size && y + dy < size)
						m[x + dx + (y + dy) * size] = true;
		}
	}

	/** Відстань (у пікселях, 4-сусідство) від клітинок виду inside до протилежного виду, обрізана до cap. */
	private int[] distance(boolean[] m, boolean inside, int cap) {
		int[] d = new int[size * size];
		java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
		for (int k = 0; k < d.length; k++)
			if (m[k] != inside)
				q.add(k);
			else
				d[k] = cap + 1;
		while (!q.isEmpty()) {
			int k = q.poll(), x = k % size, y = k / size;
			if (d[k] >= cap)
				continue;
			for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
				int nx = x + o[0], ny = y + o[1];
				if (nx < 0 || ny < 0 || nx >= size || ny >= size)
					continue;
				int nk = nx + ny * size;
				if (d[nk] > d[k] + 1) {
					d[nk] = d[k] + 1;
					q.add(nk);
				}
			}
		}
		return d;
	}

	private boolean nearWater(boolean[] water, int[] ld, int x, int y, int r) {
		if (x < 0 || y < 0 || x >= size || y >= size)
			return true;
		int k = x + y * size;
		return water[k] || ld[k] <= r;
	}

	private static String spaced(String t) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < t.length(); i++) {
			if (i > 0)
				b.append(' ');
			b.append(t.charAt(i));
		}
		return b.toString();
	}

	private static int hash(int i, int j) {
		int h = i * 0x27D4EB2D ^ j * 0x165667B1;
		h ^= h >>> 15;
		h *= 0x2C1B3C6D;
		h ^= h >>> 12;
		return h;
	}

	/** Пагорб: чорнильний «дашок» з тінню на правому схилі. */
	private void hill(NativeImage img, int x, int y, int h) {
		for (int k = 0; k <= h; k++) {
			blend(img, x - k, y - h + k, 0x5A, 0x3C, 0x22, 0.85F);
			blend(img, x + k, y - h + k, 0x5A, 0x3C, 0x22, 0.85F);
			for (int f = 1; f < k; f++)
				if ((f + k) % 2 == 0)
					blend(img, x + f, y - h + k, 0x7A, 0x58, 0x34, 0.45F);
		}
	}

	/** Очерет: три стебельця й рисочки води під ними. */
	private void reeds(NativeImage img, int x, int y) {
		for (int dx = -2; dx <= 2; dx += 2) {
			int hgt = dx == 0 ? 3 : 2;
			for (int k = 1; k <= hgt; k++)
				blend(img, x + dx, y - k, 0x3E, 0x52, 0x30, 0.8F);
		}
		for (int dx = -2; dx <= 2; dx++)
			if (dx != 0)
				blend(img, x + dx, y + 1, 0x5E, 0x7E, 0x8A, 0.6F);
	}

	/** Ялинка: верхівка, два яруси, стовбур; правий бік у тіні. */
	private void spruce(NativeImage img, int x, int y, int r, int g, int b, float a) {
		blend(img, x, y - 3, r, g, b, a);
		for (int dx = -1; dx <= 1; dx++)
			blend(img, x + dx, y - 2, r, g, b, a);
		for (int dx = -2; dx <= 2; dx++)
			blend(img, x + dx, y - 1, dx > 0 ? r * 3 / 4 : r, dx > 0 ? g * 3 / 4 : g, dx > 0 ? b * 3 / 4 : b, a);
		blend(img, x, y, 0x5A, 0x40, 0x26, a * 0.9F);
	}

	/** Засніжена ялинка: темна хвоя з білими шапками снігу на ярусах. */
	private void snowySpruce(NativeImage img, int x, int y) {
		spruce(img, x, y, 0x2E, 0x48, 0x40, 0.9F);
		blend(img, x, y - 3, 0xFA, 0xFA, 0xFF, 0.9F);
		blend(img, x - 1, y - 2, 0xFA, 0xFA, 0xFF, 0.85F);
		blend(img, x - 2, y - 1, 0xFA, 0xFA, 0xFF, 0.85F);
		blend(img, x - 1, y - 1, 0xEE, 0xF2, 0xFA, 0.7F);
	}

	/** Замет: пологий білий горбик із блакитною тінню знизу. */
	private void drift(NativeImage img, int x, int y) {
		for (int dx = -3; dx <= 3; dx++)
			blend(img, x + dx, y, 0x9A, 0xB0, 0xC4, 0.6F);
		for (int dx = -2; dx <= 2; dx++)
			blend(img, x + dx, y - 1, 0xFC, 0xFC, 0xFF, 0.85F);
		blend(img, x, y - 2, 0xFC, 0xFC, 0xFF, 0.8F);
	}

	/** Дюна: дуга з освітленим лівим і затіненим правим схилом. */
	private void dune(NativeImage img, int x, int y) {
		for (int dx = -4; dx <= 4; dx++) {
			int top = y - (2 - Math.abs(dx) / 2);
			blend(img, x + dx, top, dx <= 0 ? 0xA8 : 0x8A, dx <= 0 ? 0x80 : 0x62, dx <= 0 ? 0x40 : 0x30, 0.75F);
			if (dx > 0 && top < y)
				blend(img, x + dx, top + 1, 0xB8, 0x92, 0x56, 0.35F);
		}
	}

	/** Кактус: стовбур і два відростки. */
	private void cactus(NativeImage img, int x, int y) {
		for (int k = 0; k <= 4; k++)
			blend(img, x, y - k, 0x3A, 0x6A, 0x30, 0.9F);
		blend(img, x - 1, y - 2, 0x3A, 0x6A, 0x30, 0.9F);
		blend(img, x - 2, y - 2, 0x3A, 0x6A, 0x30, 0.9F);
		blend(img, x - 2, y - 3, 0x3A, 0x6A, 0x30, 0.9F);
		blend(img, x + 1, y - 1, 0x2C, 0x52, 0x26, 0.9F);
		blend(img, x + 2, y - 1, 0x2C, 0x52, 0x26, 0.9F);
		blend(img, x + 2, y - 2, 0x2C, 0x52, 0x26, 0.9F);
		for (int dx = -2; dx <= 2; dx++)
			blend(img, x + dx, y + 1, 0x8A, 0x66, 0x36, 0.4F);
	}

	/** Акація: плаский «парасольковий» верх на тонкому стовбурі. */
	private void acacia(NativeImage img, int x, int y) {
		for (int dx = -3; dx <= 3; dx++)
			blend(img, x + dx, y - 3, dx > 1 ? 0x4C : 0x62, dx > 1 ? 0x56 : 0x6E, 0x2C, 0.85F);
		for (int dx = -2; dx <= 2; dx++)
			blend(img, x + dx, y - 4, 0x6A, 0x76, 0x32, 0.85F);
		for (int k = 0; k <= 2; k++)
			blend(img, x, y - k, 0x5A, 0x40, 0x26, 0.85F);
	}

	/** Кущик степової трави. */
	private void grass(NativeImage img, int x, int y) {
		blend(img, x - 1, y - 1, 0x7A, 0x74, 0x3A, 0.75F);
		blend(img, x, y - 2, 0x7A, 0x74, 0x3A, 0.75F);
		blend(img, x + 1, y - 1, 0x7A, 0x74, 0x3A, 0.75F);
		blend(img, x, y - 1, 0x6A, 0x62, 0x30, 0.75F);
	}

	/** Кораблик під вітрилом. */
	private void ship(NativeImage img, int x, int y) {
		for (int dx = -4; dx <= 4; dx++)
			blend(img, x + dx, y + 1, 0x5A, 0x3A, 0x1E, 0.9F);
		for (int dx = -3; dx <= 3; dx++)
			blend(img, x + dx, y + 2, 0x5A, 0x3A, 0x1E, 0.9F);
		for (int k = 0; k <= 6; k++)
			blend(img, x, y - k, 0x3A, 0x26, 0x14, 0.9F);
		for (int k = 1; k <= 5; k++)
			for (int dx = 1; dx <= 6 - k; dx++)
				blend(img, x + dx, y - k, 0xF4, 0xEA, 0xD0, 0.9F);
		blend(img, x + 1, y - 6, 0xA0, 0x24, 0x18, 0.9F);
		blend(img, x + 2, y - 6, 0xA0, 0x24, 0x18, 0.9F);
		for (int dx = -6; dx <= 6; dx += 3)
			blend(img, x + dx, y + 4, 0x4C, 0x6E, 0x80, 0.5F);
	}

	/** Компасна рожа: вісім променів, кожен — світла й темна половинки; північ червона. */
	private void rose(NativeImage img, int cx, int cy, int R) {
		for (int t = 0; t < 720; t++) {
			double a = Math.toRadians(t / 2.0);
			blend(img, (int) Math.round(cx + Math.cos(a) * R * 0.72), (int) Math.round(cy + Math.sin(a) * R * 0.72), 0x3A, 0x26, 0x14, 0.6F);
			blend(img, (int) Math.round(cx + Math.cos(a) * R * 0.80), (int) Math.round(cy + Math.sin(a) * R * 0.80), 0x3A, 0x26, 0x14, 0.3F);
		}
		for (int p = 0; p < 8; p++) {
			double a = -Math.PI / 2 + p * Math.PI / 4;
			double len = p % 2 == 0 ? R : R * 0.58, w = p % 2 == 0 ? R * 0.16 : R * 0.12;
			int tx = (int) Math.round(cx + Math.cos(a) * len), ty = (int) Math.round(cy + Math.sin(a) * len);
			int lx = (int) Math.round(cx + Math.cos(a - Math.PI / 2) * w), ly = (int) Math.round(cy + Math.sin(a - Math.PI / 2) * w);
			int rx = (int) Math.round(cx + Math.cos(a + Math.PI / 2) * w), ry = (int) Math.round(cy + Math.sin(a + Math.PI / 2) * w);
			boolean north = p == 0;
			tri(img, cx, cy, tx, ty, lx, ly, north ? 0xC0 : 0xEE, north ? 0x40 : 0xDE, north ? 0x30 : 0xB4, 0.95F);
			tri(img, cx, cy, tx, ty, rx, ry, north ? 0x80 : 0x3A, north ? 0x20 : 0x26, north ? 0x18 : 0x14, 0.95F);
		}
		for (int dx = -1; dx <= 1; dx++)
			for (int dy = -1; dy <= 1; dy++)
				blend(img, cx + dx, cy + dy, 0xC8, 0x9A, 0x30, 1F);
	}

	private void tri(NativeImage img, int ax, int ay, int bx, int by, int cx, int cy, int r, int g, int b, float a) {
		int x0 = Math.min(ax, Math.min(bx, cx)), x1 = Math.max(ax, Math.max(bx, cx));
		int y0 = Math.min(ay, Math.min(by, cy)), y1 = Math.max(ay, Math.max(by, cy));
		float den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy);
		if (den == 0)
			return;
		for (int x = x0; x <= x1; x++)
			for (int y = y0; y <= y1; y++) {
				float px = x + 0.5F, py = y + 0.5F;
				float l1 = ((by - cy) * (px - cx) + (cx - bx) * (py - cy)) / den;
				float l2 = ((cy - ay) * (px - cx) + (ax - cx) * (py - cy)) / den;
				if (l1 >= -0.02F && l2 >= -0.02F && 1 - l1 - l2 >= -0.02F)
					blend(img, x, y, r, g, b, a);
			}
	}

	private static boolean land(byte[] c, int i, int j) {
		int n = OldMap.N;
		return i >= 0 && j >= 0 && i < n && j < n && c[i + j * n] != OldMap.SEA && c[i + j * n] != OldMap.RIVER;
	}

	private static int radius(OldMap.Mark m) {
		int bar = m.name().indexOf('|');
		try {
			return bar < 0 ? 200 : Integer.parseInt(m.name().substring(bar + 1));
		} catch (NumberFormatException e) {
			return 200;
		}
	}

	private static String label(OldMap.Mark m) {
		int bar = m.name().indexOf('|');
		return bar < 0 ? m.name() : m.name().substring(0, bar);
	}

	/** Листяне деревце: кругла крона з тінню праворуч і стовбур. */
	private void tree(NativeImage img, int x, int y, int r, int g, int b, float a) {
		int sr = r * 3 / 4, sg = g * 3 / 4, sb = b * 3 / 4;
		blend(img, x, y - 3, r, g, b, a);
		blend(img, x + 1, y - 3, sr, sg, sb, a);
		for (int dx = -1; dx <= 2; dx++)
			blend(img, x + dx, y - 2, dx > 0 ? sr : r, dx > 0 ? sg : g, dx > 0 ? sb : b, a);
		for (int dx = -1; dx <= 2; dx++)
			blend(img, x + dx, y - 1, dx > 0 ? sr : r, dx > 0 ? sg : g, dx > 0 ? sb : b, a);
		blend(img, x, y, 0x5A, 0x40, 0x26, a * 0.9F);
	}

	private void line(NativeImage img, int x0, int y0, int x1, int y1, int r, int g, int b, float a, int w) {
		int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)) * 2 + 1;
		for (int s = 0; s <= steps; s++) {
			float t = s / (float) steps;
			int x = Math.round(x0 + (x1 - x0) * t), y = Math.round(y0 + (y1 - y0) * t);
			blend(img, x, y, r, g, b, a);
			if (w > 1)
				blend(img, x + 1, y, r, g, b, a * 0.5F);
		}
	}

	private void set(NativeImage img, int x, int y, int r, int g, int b) {
		if (x >= 0 && y >= 0 && x < size && y < size)
			img.setPixelRGBA(x, y, 0xFF000000 | b << 16 | g << 8 | r);
	}

	private void blend(NativeImage img, int x, int y, int r, int g, int b, float a) {
		if (x < 0 || y < 0 || x >= size || y >= size)
			return;
		int c = img.getPixelRGBA(x, y);
		int cr = c & 0xFF, cg = c >> 8 & 0xFF, cb = c >> 16 & 0xFF;
		set(img, x, y, (int) (cr + (r - cr) * a), (int) (cg + (g - cg) * a), (int) (cb + (b - cb) * a));
	}

	// ------------------------------------------------------------------ екран

	@Override
	protected void init() {
		if (texture == null) {
			bake();
			geography();
		}
	}

	// Назви: основа прикметника + іменник з родом (m -ий, f -а, n -е, p -і). Сотні поєднань на кожен край (ігрова версія).
	private static final String[] COMMON = {"Тих", "Глух", "Стар", "Велик", "Далек", "Забут", "Чорн", "Біл", "Сив", "Ясн", "Довг", "Широк", "Вовч", "Ведмеж", "Лисич",
			"Орлин", "Совин", "Вороняч", "Журавлин", "Зміїн", "Козач", "Чумацьк", "Княж", "Відьмин", "Русалчин", "Мавчин", "Чортов", "Сонн", "Дзвінк", "Срібн", "Золот",
			"Мідн", "Кам'ян", "Туманн", "Вітрян", "Холодн", "Дик", "Свят", "Проклят", "Покинут"};
	private static final String[] W_SEA = {"Буремн", "Солон", "Хвилест", "Бездонн", "Пінист", "Чайчин", "Китов", "Штормов"};
	private static final String[] W_LAKE = {"Глибок", "Чист", "Лебедин", "Світл", "Кругл", "Риб'яч", "Очеретян", "Качин", "Гусяч", "Дзеркальн"};
	private static final String[] W_HILL = {"Крут", "Висок", "Хмарн", "Гострозуб", "Скелист", "Гранітн", "Голодн", "Орлов", "Стрімк", "Кремнист"};
	private static final String[] W_SNOW = {"Морозн", "Крижан", "Сніжн", "Хуртовинн", "Мерзл", "Студен", "Інеєв", "Заметен", "Полярн", "Безмовн"};
	private static final String[] W_DESERT = {"Сух", "Руд", "Жовт", "Безводн", "Палюч", "Спраглив", "Сипуч", "Золотав", "Мертв", "Спекотн"};
	private static final String[] W_STEPPE = {"Ковилов", "Полинов", "Гаряч", "Рівн", "Курганн", "Татарськ", "Половецьк", "Жайворонков", "Дроф'яч", "Вітролом"};
	private static final String[] W_SWAMP = {"Гнил", "Мокр", "Жаб'яч", "Куличин", "Трясовинн", "Багнист", "Чаплин", "Мохов", "Іржав", "Комарин"};
	private static final String[] W_TAIGA = {"Темн", "Смереков", "Ялинов", "Соснов", "Модринов", "Смолист", "Рисяч", "Глухарин", "Мохов", "Ялицев"};
	private static final String[] W_WOOD = {"Дубов", "Буков", "Березов", "Грабов", "Кленов", "Зелен", "Липов", "Горіхов", "Ясенев", "Солов'їн"};
	private static final String[] N_SEA = {"n:море", "f:вода", "m:простір"};
	private static final String[] N_LAKE = {"n:озеро", "m:став", "n:плесо", "n:озерце"};
	private static final String[] N_BAY = {"f:затока", "f:гавань", "f:бухта", "f:заводь"};
	private static final String[] N_HILL = {"p:гори", "p:верхи", "p:скелі", "p:горби", "p:кручі", "m:хребет", "f:полонина", "m:кряж"};
	private static final String[] N_SNOW = {"p:пустки", "p:поля", "m:край", "f:рівнина", "p:простори", "p:замети"};
	private static final String[] N_DESERT = {"p:піски", "p:дюни", "f:пустеля", "m:край", "p:бархани"};
	private static final String[] N_STEPPE = {"m:степ", "n:поле", "f:рівнина", "p:лани", "p:поля"};
	private static final String[] N_SWAMP = {"n:болото", "f:драговина", "p:плавні", "f:трясовина", "p:мочари", "p:багна"};
	private static final String[] N_TAIGA = {"p:бори", "p:нетрі", "f:пуща", "p:хащі", "m:бір"};
	private static final String[] N_WOOD = {"m:ліс", "m:гай", "f:діброва", "f:пуща", "p:ліси", "m:праліс"};
	// річки — власні назви: корінь + наросток
	private static final String[] R_ROOT = {"Бистр", "Смол", "Верб", "Берез", "Студ", "Ряс", "Срібл", "Глиб", "Кам'ян", "Лоз", "Вільх", "Дуб", "Бук", "Яв", "Тис", "Лип", "Осик",
			"Чорн", "Біл", "Руд", "Сол", "Мох", "Піщ", "Глин", "Тур", "Вовч", "Лис", "Бобр", "Ворон", "Лебед", "Ясн", "Тих", "Звен", "Крем", "Сок", "Яблун", "Кал", "Гнил",
			"Жовт", "Мал"};
	private static final String[] R_SUFFIX = {"иця", "янка", "івка", "ава", "ець", "уша", "иха", "инка", "ова", "ичка"};

	/** Сталий вибір назви з хешу; прикметник узгоджується з родом іменника. */
	private static String compose(int h, String[] special, String[] nouns) {
		h = h & 0x7FFFFFFF;
		String noun = nouns[h % nouns.length];
		int k = h / nouns.length;
		String[] pool = (k & 1) == 0 ? special : COMMON;
		String stem = pool[(k >> 1) % pool.length];
		String end = switch (noun.charAt(0)) {
			case 'f' -> "а";
			case 'n' -> "е";
			case 'p' -> "і";
			default -> "ий";
		};
		return stem + end + " " + noun.substring(2);
	}

	private static String river(int h) {
		h = h & 0x7FFFFFFF;
		return "р. " + R_ROOT[h % R_ROOT.length] + R_SUFFIX[h / R_ROOT.length % R_SUFFIX.length];
	}

	/** Зв'язні плями однакової місцевості → підпис у «серці» плями, подалі від значків. Назва — від сталої точки світу. */
	private void geography() {
		java.util.Set<String> used = new java.util.HashSet<>();
		byte[] c = v.cells();
		int n = OldMap.N;
		boolean[] seen = new boolean[n * n];
		java.util.ArrayDeque<Integer> q = new java.util.ArrayDeque<>();
		for (int start = 0; start < n * n; start++) {
			byte k = c[start];
			if (seen[start] || k == OldMap.LAND)
				continue;
			List<Integer> cells = new ArrayList<>();
			boolean edge = false;
			q.add(start);
			seen[start] = true;
			while (!q.isEmpty()) {
				int a = q.poll(), i = a % n, j = a / n;
				cells.add(a);
				edge |= i == 0 || j == 0 || i == n - 1 || j == n - 1;
				for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
					int x = i + o[0], y = j + o[1];
					if (x < 0 || y < 0 || x >= n || y >= n)
						continue;
					int b = x + y * n;
					if (!seen[b] && c[b] == k) {
						seen[b] = true;
						q.add(b);
					}
				}
			}
			int count = cells.size();
			String[] special = null, nouns = null;
			float scale = 0.55F;
			if (k == OldMap.SEA) {
				if (count >= 60) {
					special = W_SEA;
					nouns = N_SEA;
					scale = 0.75F;
				} else if (count >= 6)
					{
					special = W_LAKE;
					nouns = edge ? N_BAY : N_LAKE;
				}
				else
					continue;
			} else if (k == OldMap.RIVER) {
				if (count < 14)
					continue;
				special = null;
			} else if (k == OldMap.HILL && count >= 24)
				{ special = W_HILL; nouns = N_HILL; }
			else if (k == OldMap.SNOW && count >= 24)
				{ special = W_SNOW; nouns = N_SNOW; }
			else if (k == OldMap.DESERT && count >= 24)
				{ special = W_DESERT; nouns = N_DESERT; }
			else if (k == OldMap.SAVANNA && count >= 30)
				{ special = W_STEPPE; nouns = N_STEPPE; }
			else if (k == OldMap.SWAMP && count >= 10)
				{ special = W_SWAMP; nouns = N_SWAMP; }
			else if (k == OldMap.TAIGA && count >= 40)
				{ special = W_TAIGA; nouns = N_TAIGA; }
			else if (k == OldMap.WOOD && count >= 70)
				{ special = W_WOOD; nouns = N_WOOD; }
			else
				continue;
			// стала «якірна» клітинка: найбільший хеш світової сітки по 64 блоки серед клітинок плями
			int best = Integer.MIN_VALUE;
			double cx = 0, cy = 0;
			for (int a : cells) {
				int i = a % n, j = a / n;
				cx += i;
				cy += j;
				best = Math.max(best, hash(Math.floorDiv(v.ox() + i * OldMap.STEP, 64), Math.floorDiv(v.oz() + j * OldMap.STEP, 64) + k * 7919));
			}
			cx /= count;
			cy /= count;
			String name = nouns == null ? river(best) : compose(best, special, nouns);
			// на одній мапі назви не повторюються
			for (int salt = 1; salt < 40 && used.contains(name); salt++)
				name = nouns == null ? river(hash(best, salt)) : compose(hash(best, salt), special, nouns);
			used.add(name);
			// місце підпису: клітинка плями, найближча до її середини, не ближче 6 клітинок до значків і інших підписів
			int at = -1;
			double bestScore = Double.MAX_VALUE;
			for (int a : cells) {
				int i = a % n, j = a / n;
				double score = (i - cx) * (i - cx) + (j - cy) * (j - cy);
				for (OldMap.Mark m : v.marks()) {
					double mi = (m.x() - v.ox()) / (double) OldMap.STEP, mj = (m.z() - v.oz()) / (double) OldMap.STEP;
					if ((mi - i) * (mi - i) + (mj - j) * (mj - j) < 36)
						score += 4000;
				}
				for (Geo o : geo)
					if (Math.abs(o.x() / PX - i) < 12 && Math.abs(o.y() / PX - j) < 3)
						score += 4000;
				if (i < 4 || j < 4 || i > n - 5 || j > n - 5)
					score += 2000;
				if (score < bestScore) {
					bestScore = score;
					at = a;
				}
			}
			if (at >= 0 && bestScore < 4000)
				geo.add(new Geo(name, (at % n) * PX + PX / 2F, (at / n) * PX + PX / 2F, k, scale));
		}
	}

	/** Підпис чорнилом з паперовим ореолом — читається поверх лісу й води. */
	private void ink(GuiGraphics g, String text, float x, float y, float k, int color) {
		g.pose().pushPose();
		g.pose().translate(x, y, 0);
		g.pose().scale(k, k, 1);
		int w = font.width(text), tx = -w / 2;
		for (int[] o : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {-1, -1}, {1, -1}, {-1, 1}})
			g.drawString(font, text, tx + o[0], o[1], 0xFFEDE0BC, false);
		g.drawString(font, text, tx, 0, color, false);
		g.pose().popPose();
	}

	private float scale() {
		return Math.min(width - 24, height - 24) / (float) size * zoom;
	}

	private float sx(double x) {
		return width / 2F + panX + (ix(x) - size / 2F) * scale();
	}

	private float sy(double z) {
		return height / 2F + panY + (iz(z) - size / 2F) * scale();
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
		renderBackground(g);
		float s = scale();
		float x0 = width / 2F + panX - size / 2F * s, y0 = height / 2F + panY - size / 2F * s;
		g.enableScissor(0, 0, width, height);
		g.pose().pushPose();
		g.pose().translate(x0, y0, 0);
		g.pose().scale(s, s, 1);
		g.blit(id, 0, 0, 0, 0, size, size, size, size);
		g.pose().popPose();
		// географічні підписи — під значками, курсивом
		for (Geo gl : geo) {
			float gx = x0 + gl.x() * s, gy = y0 + gl.y() * s;
			if (gx < -80 || gy < -20 || gx > width + 80 || gy > height + 20)
				continue;
			boolean water = gl.kind() == OldMap.SEA || gl.kind() == OldMap.RIVER;
			int color = water ? 0xFF2C4C66 : gl.kind() == OldMap.WOOD || gl.kind() == OldMap.TAIGA || gl.kind() == OldMap.SWAMP ? GREEN_INK : INK_SOFT;
			String text = gl.kind() == OldMap.SEA && gl.scale() > 0.7F ? spaced(gl.name().toUpperCase()) : gl.name();
			ink(g, "\u00a7o" + text, gx, gy - 4, gl.scale() * Math.min(1.15F, 1 + (zoom - 1) * 0.05F), color);
		}
		// значки й підписи: не зникають при наближенні, лише трохи ростуть
		OldMap.Mark hover = null;
		float hoverDistance = Float.MAX_VALUE;
		float grow = Math.min(1.35F, 1 + (zoom - 1) * 0.1F);
		for (OldMap.Mark m : v.marks()) {
			float mx = sx(m.x()), my = sy(m.z());
			boolean away = false;
			if (m.kind() == OldMap.HOME) {
				// дім поза мапою — значок на краю з відстанню
				float lx = Math.max(x0 + 14, 8), hx = Math.min(x0 + size * s - 14, width - 8);
				float ly = Math.max(y0 + 14, 8), hy = Math.min(y0 + size * s - 14, height - 20);
				float cmx = Mth.clamp(mx, lx, hx), cmy = Mth.clamp(my, ly, hy);
				away = cmx != mx || cmy != my;
				mx = cmx;
				my = cmy;
			}
			if (mx < -60 || my < -60 || mx > width + 60 || my > height + 60)
				continue;
			boolean forest = m.kind() == OldMap.FOREST || m.kind() == OldMap.MASTER_FOREST;
			int icon = Math.min(9, m.kind());
			float iconSize = grow * switch (m.kind()) {
				case OldMap.CITY, OldMap.MASTER_FOREST, OldMap.HOME -> 18;
				case OldMap.VILLAGE, OldMap.FOREST -> 13;
				default -> 11;
			};
			g.pose().pushPose();
			g.pose().translate(mx - iconSize / 2F, my - iconSize / 2F, 0);
			float k = iconSize / 32F;
			g.pose().scale(k, k, 1);
			if (m.kind() == OldMap.HOME) {
				// хатка з червоним дахом, димарем і віконцем
				for (int row = 0; row < 10; row++)
					g.fill(16 - row - 3, 4 + row, 16 + row + 3, 5 + row, row == 0 || row == 9 ? 0xff3a2614 : 0xffb0321e);
				g.fill(22, 2, 25, 9, 0xff3a2614);
				g.fill(7, 14, 25, 30, 0xff3a2614);
				g.fill(9, 15, 23, 29, 0xfff0e2c0);
				g.fill(12, 20, 17, 29, 0xff6b4a2a);
				g.fill(19, 17, 22, 21, 0xff2c4c66);
			} else if (m.kind() == OldMap.DEEP_GATE) {
				g.fill(2, 4, 30, 29, 0xff321d36);
				g.fill(6, 8, 26, 29, 0xff734c79);
				g.fill(11, 12, 21, 29, 0xff183e3e);
				g.fill(14, 13, 18, 26, 0xff47b59c);
			} else {
				g.blit(ICONS, 0, 0, icon * 32, 0, 32, 32, 320, 32);
			}
			g.pose().popPose();
			String name = label(m);
			if (away) {
				int dist = (int) Math.round(Math.hypot(m.x() - v.px(), m.z() - v.pz()));
				name = name + " → " + (dist >= 1000 ? String.format(java.util.Locale.ROOT, "%.1f тис. бл.", dist / 1000F) : dist + " бл.");
			}
			boolean always = m.kind() == OldMap.HOME || m.kind() == OldMap.VILLAGE || m.kind() == OldMap.CITY || forest || m.kind() == OldMap.INN || m.kind() == OldMap.MILL || m.kind() == OldMap.DEEP_GATE;
			float nameScale = (forest ? 0.85F : m.kind() == OldMap.CITY ? 1F : 0.75F) * Math.min(1.3F, grow);
			float dx = mouseX - mx, dy = mouseY - my;
			boolean onIcon = Math.abs(dx) <= iconSize / 2F + 1 && Math.abs(dy) <= iconSize / 2F + 1;
			boolean onVillageName = m.kind() == OldMap.VILLAGE && dy >= iconSize / 2F && dy <= iconSize / 2F + 9 * nameScale
					&& Math.abs(dx) <= font.width(name) * nameScale / 2F;
			float distance = dx * dx + dy * dy;
			if ((onIcon || onVillageName) && distance < hoverDistance) {
				hover = m;
				hoverDistance = distance;
			}
			if (always || zoom >= 2) {
				String text = forest ? "\u00a7o" + name : m.kind() == OldMap.CITY ? "\u00a7l" + name : name;
				ink(g, m.kind() == OldMap.HOME ? "\u00a7l" + text : text, mx, my + iconSize / 2F + 1, nameScale,
						forest ? GREEN_INK : m.kind() == OldMap.CITY || m.kind() == OldMap.HOME ? 0xFF5A1C10 : INK);
			}
		}
		// гравець: червона стрілка з чорнильним обрисом
		float px = sx(v.px()), py = sy(v.pz());
		g.pose().pushPose();
		g.pose().translate(px, py, 0);
		g.pose().mulPose(Axis.ZP.rotationDegrees(v.yaw() + 180));
		g.fill(-2, -6, 2, 4, INK);
		g.fill(-4, -4, 4, -1, INK);
		g.fill(-1, -5, 1, 3, 0xFFC02A1A);
		g.fill(-3, -3, 3, -2, 0xFFC02A1A);
		g.fill(-2, -4, 2, -3, 0xFFC02A1A);
		g.pose().popPose();
		// літера «П» над рожею (сама рожа намальована в картинці)
		float rx = x0 + (size - 52) * s, ry = y0 + (54 - 30) * s - 10;
		ink(g, "\u00a7lП", rx, ry - 2, 1F, 0xFF7A1C10);
		// масштабна лінійка: 500 блоків
		float bar = 500F / OldMap.STEP * PX * s;
		int bx = 12, by = height - 26;
		g.fill(bx - 3, by - 12, (int) (bx + bar) + 4, by + 6, 0xD8E9DDBF);
		for (int seg = 0; seg < 5; seg++)
			g.fill((int) (bx + bar * seg / 5), by, (int) (bx + bar * (seg + 1) / 5), by + 3, seg % 2 == 0 ? INK : 0xFFE9DDBF);
		g.fill(bx, by - 1, (int) (bx + bar), by, INK);
		g.fill(bx, by + 3, (int) (bx + bar), by + 4, INK);
		g.drawString(font, "0", bx - 2, by - 10, INK, false);
		g.drawString(font, "500 бл.", (int) (bx + bar) - font.width("500 бл.") + 3, by - 10, INK, false);
		// заголовок-картуш
		String title = "Мапа краю";
		int tw = font.width(title) + 16, tx = width / 2 - tw / 2, ty = Math.max(2, (int) y0 + 10);
		g.fill(tx, ty, tx + tw, ty + 13, 0xE0E9DDBF);
		g.fill(tx, ty + 12, tx + tw, ty + 13, INK_SOFT);
		g.drawString(font, "§l" + title, width / 2 - font.width("§l" + title) / 2, ty + 3, INK, false);
		g.disableScissor();
		if (hover != null) {
			var name = Component.literal(label(hover) + " §7(" + hover.x() + ", " + hover.z() + ")");
			if (hover.culture() == null)
				g.renderTooltip(font, name, mouseX, mouseY);
			else
				g.renderComponentTooltip(font, List.of(name, Component.literal(hover.culture().title).withStyle(net.minecraft.ChatFormatting.GOLD)), mouseX, mouseY);
		}
		g.drawString(font, "§8коліщатко — ближче/далі · тягни — гортати", 6, height - 11, 0xFFFFFFFF, true);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double delta) {
		float before = zoom;
		zoom = Mth.clamp(zoom * (delta > 0 ? 1.25F : 0.8F), 1, 6);
		// наближати туди, де курсор
		float k = zoom / before;
		panX = (float) ((panX - (mx - width / 2F)) * k + (mx - width / 2F));
		panY = (float) ((panY - (my - height / 2F)) * k + (my - height / 2F));
		if (zoom == 1)
			panX = panY = 0;
		return true;
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (zoom > 1) {
			panX += (float) dx;
			panY += (float) dy;
		}
		return true;
	}

	@Override
	public void removed() {
		if (texture != null) {
			Minecraft.getInstance().getTextureManager().release(id);
			texture = null;
		}
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
