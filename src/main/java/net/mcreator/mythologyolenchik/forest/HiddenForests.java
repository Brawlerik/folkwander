package net.mcreator.mythologyolenchik.forest;

import net.minecraft.world.level.levelgen.DensityFunction;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Розкладка прихованих лісів світу. Усе виводиться із зерна, тож будь-яка частина коду
 * (генерація, омана, карта) знає, де ліс, його зони й справжні стежки, не читаючи блоків.
 *
 * Світ поділено на клітини {@link #CELL}×{@link #CELL}. Приблизно в половині клітин стоїть
 * звичайний прихований ліс нижчого лісовика. Головний ліс Господаря один на світ.
 */
public final class HiddenForests {
	public static final int CELL = 1280;
	public static final int MASTER_R = 310;

	/** Зони звичайного лісу: 0 окраїна, 1 середина, 2 глибина. Головного: 0..2 і 3 — серце. */
	public static final int EDGE = 0, MIDDLE = 1, DEEP = 2, HEART = 3;
	/** Характер лісовика (п. 42). */
	public static final int ANGRY_OLD = 0, PRANKSTER = 1, SILENT_GUARD = 2;

	public enum Character {
		TWISTED("Ліс кривих дерев"), ROTTEN("Гнилий ліс"), MOSSY("Моховий ліс"),
		FORGOTTEN("Ліс забутих шляхів"), ANCIENT("Прадавній гай");

		public final String label;
		Character(String label) { this.label = label; }
	}

	private static volatile HiddenForests current;

	/** Розкладка поточного верхнього світу на сервері (null поза світом або до завантаження). */
	public static HiddenForests get() {
		return current;
	}

	static void install(HiddenForests h) {
		current = h;
	}

	public final long seed;
	final int masterRadius;
	private final DensityFunction continents, erosion;
	private final SiteTerrain terrain;

	@FunctionalInterface
	interface SiteTerrain {
		int height(int x, int z, boolean waterSurface);
	}
	private final ConcurrentHashMap<Long, Optional<Forest>> cells = new ConcurrentHashMap<>();
	private volatile Forest master;

	HiddenForests(long seed, DensityFunction continents, DensityFunction erosion) {
		this(seed, continents, erosion, null);
	}

	HiddenForests(long seed, DensityFunction continents, DensityFunction erosion, SiteTerrain terrain) {
		this(seed, continents, erosion, terrain, MASTER_R);
	}

	HiddenForests(long seed, DensityFunction continents, DensityFunction erosion, SiteTerrain terrain, int masterRadius) {
		this.seed = seed;
		this.masterRadius = masterRadius;
		this.continents = continents;
		this.erosion = erosion;
		this.terrain = terrain;
	}

	// ---------------------------------------------------------------- ліс

	public static final class Forest {
		public final long key, fseed;
		public final int cx, cz, radius, level, personality;
		public final boolean master, hamlet;
		public final Character character;
		private final double p3, p7, p13;
		private volatile Trails trails;
		private SiteTerrain terrain;

		Forest(long key, long fseed, int cx, int cz, int radius, boolean master, int level, int personality, boolean hamlet) {
			this.key = key;
			this.fseed = fseed;
			this.cx = cx;
			this.cz = cz;
			this.radius = radius;
			this.master = master;
			this.level = level;
			this.personality = personality;
			this.hamlet = hamlet;
			var characters = Character.values();
			character = master ? Character.ANCIENT : characters[Math.floorMod(mix(fseed ^ 0x50F17EL), characters.length)];
			Random r = new Random(fseed ^ 0x51EDL);
			p3 = r.nextDouble() * Math.PI * 2;
			p7 = r.nextDouble() * Math.PI * 2;
			p13 = r.nextDouble() * Math.PI * 2;
		}

		/** Множник радіуса в напрямку кута: нерівний, живий край лісу. */
		public double edge(double ang) {
			return 1 + 0.12 * Math.sin(3 * ang + p3) + 0.07 * Math.sin(7 * ang + p7) + 0.04 * Math.sin(13 * ang + p13);
		}

		/** 0 у центрі, 1 на межі лісу, більше — поза ним. */
		public double norm(double x, double z) {
			double dx = x - cx, dz = z - cz;
			double d = Math.sqrt(dx * dx + dz * dz);
			if (d < 1e-3)
				return 0;
			return d / (radius * edge(Math.atan2(dz, dx)));
		}

		public boolean contains(double x, double z) {
			return norm(x, z) < 1;
		}

		public int zone(double x, double z) {
			double n = norm(x, z);
			if (master) {
				if (n < heartNorm())
					return HEART;
				if (n < 0.40)
					return DEEP;
				if (n < 0.72)
					return MIDDLE;
				return EDGE;
			}
			if (n < 0.34)
				return DEEP;
			if (n < 0.67)
				return MIDDLE;
			return EDGE;
		}

		public double heartNorm() {
			return 45.0 / radius;
		}

		/** Точка за кутом і відносною відстанню від центру (з урахуванням нерівного краю). */
		public int[] at(double ang, double n) {
			double rr = radius * edge(ang) * n;
			return new int[]{(int) Math.round(cx + Math.cos(ang) * rr), (int) Math.round(cz + Math.sin(ang) * rr)};
		}

		public Trails trails() {
			Trails t = trails;
			if (t == null) {
				synchronized (this) {
					if (trails == null) trails = Trails.build(this);
					t = trails;
				}
			}
			return t;
		}

		/** Імена зон для журналу й налагодження. */
		public String zoneName(int zone) {
			return switch (zone) {
				case EDGE -> "окраїна";
				case MIDDLE -> "середина";
				case DEEP -> master ? "внутрішні володіння" : "глибина";
				default -> "серце";
			};
		}
	}

	// ---------------------------------------------------------------- пошук

	/** Ліс, у якому стоїть точка, або null. Швидке: викликається для кожної чверті чанка. */
	public Forest at(int x, int z) {
		Forest m = master();
		if (m != null) {
			long dx = x - m.cx, dz = z - m.cz;
			long lim = (long) (m.radius * 1.25);
			if (dx * dx + dz * dz < lim * lim && m.contains(x, z))
				return m;
		}
		Forest f = cell(Math.floorDiv(x, CELL), Math.floorDiv(z, CELL));
		return f != null && f.contains(x, z) ? f : null;
	}

	/** Outer forest footprint, including a clearance for the width of public roads. */
	public static boolean reservesRoad(long seed, int x, int z, int clearance) {
		HiddenForests layout = current;
		return layout != null && layout.seed == seed && layout.blocksRoad(x, z, clearance);
	}

	public boolean blocksRoad(int x, int z, int clearance) {
		Forest main = master();
		if (within(main, x, z, clearance)) return true;
		int gx = Math.floorDiv(x, CELL), gz = Math.floorDiv(z, CELL);
		Forest local = cell(gx, gz);
		if (local != null && within(local, x, z, clearance)) return true;
		int fringe = Math.max(0, clearance - 46);
		if (fringe == 0) return false;
		for (int cx = Math.floorDiv(x - fringe, CELL); cx <= Math.floorDiv(x + fringe, CELL); cx++)
			for (int cz = Math.floorDiv(z - fringe, CELL); cz <= Math.floorDiv(z + fringe, CELL); cz++) {
				if (cx == gx && cz == gz) continue;
				Forest neighbor = cell(cx, cz);
				if (neighbor != null && within(neighbor, x, z, clearance)) return true;
			}
		return false;
	}

	private static boolean within(Forest f, int x, int z, int clearance) {
		double limit = f.radius * 1.24 + clearance;
		return sq(x - f.cx) + sq(z - f.cz) <= limit * limit
				&& f.norm(x, z) <= 1 + (double)clearance / f.radius;
	}

	/** Найближчий ліс (за центром) у межах maxDist блоків. */
	public Forest nearest(int x, int z, int maxDist, boolean withMaster) {
		Forest best = null;
		double bd = (double) maxDist * maxDist;
		int gx = Math.floorDiv(x, CELL), gz = Math.floorDiv(z, CELL);
		int span = maxDist / CELL + 1;
		for (int i = -span; i <= span; i++)
			for (int j = -span; j <= span; j++) {
				Forest f = cell(gx + i, gz + j);
				if (f == null)
					continue;
				double d = sq(f.cx - x) + sq(f.cz - z);
				if (d < bd) {
					bd = d;
					best = f;
				}
			}
		if (withMaster) {
			Forest m = master();
			if (m != null && sq(m.cx - x) + sq(m.cz - z) < bd)
				best = m;
		}
		return best;
	}

	public Forest master() {
		Forest m = master;
		if (m == null) {
			synchronized (this) {
				if (master == null)
					master = findMaster();
				m = master;
			}
		}
		return m;
	}

	/** Звичайний ліс клітини або null. */
	public Forest cell(int gx, int gz) {
		long k = ((long) gx << 32) ^ (gz & 0xffffffffL);
		return cells.computeIfAbsent(k, kk -> Optional.ofNullable(makeLesser(gx, gz))).orElse(null);
	}

	private Forest makeLesser(int gx, int gz) {
		long h = hash(seed, gx, gz, 0x7EA5L);
		Random r = new Random(h);
		if (r.nextInt(100) >= 50)
			return null;
		Forest m = master();
		for (int tries = 0; tries < 4; tries++) {
			int cx = gx * CELL + 260 + r.nextInt(760);
			int cz = gz * CELL + 260 + r.nextInt(760);
			int rad = 110 + r.nextInt(61);
			if (sq(cx) + sq(cz) < sq(rad + 320))
				continue; // не біля точки появи
			if (m != null && sq(cx - m.cx) + sq(cz - m.cz) < sq(m.radius + rad + 420))
				return null; // головний ліс тримає простір довкола себе
			if (!land(cx, cz, rad, 8))
				continue;
			int pers = r.nextInt(3);
			int level = pers == PRANKSTER ? 1 : pers == ANGRY_OLD ? 2 : 1 + r.nextInt(2);
			boolean hamlet = r.nextInt(3) == 0;
			Forest f = new Forest(h, hash(h, cx, cz, 0xF0E5L), cx, cz, rad, false, level, pers, hamlet);
			f.terrain = terrain;
			return f;
		}
		return null;
	}

	private Forest findMaster() {
		Random r = new Random(hash(seed, 0, 0, 0xC0A5L));
		double a0 = r.nextDouble() * Math.PI * 2;
		int[] first = null;
		for (int i = 0; i < 64; i++) {
			double a = a0 + i * 2.39996; // золотий кут — рівномірно обходимо коло
			int d = 1800 + (int) (((i * 0.618034) % 1.0) * 800);
			int cx = (int) Math.round(Math.cos(a) * d), cz = (int) Math.round(Math.sin(a) * d);
			if (first == null)
				first = new int[]{cx, cz};
			if (land(cx, cz, masterRadius, 16))
				return mainForest(cx, cz);
		}
		return mainForest(first[0], first[1]);
	}

	private Forest mainForest(int x, int z) {
		Forest f = new Forest(-1, hash(seed, x, z, 0xA57EL), x, z, masterRadius, true, 3, SILENT_GUARD, false);
		f.terrain = terrain;
		return f;
	}

	/** Чи стоїть ліс на суші: центр углибині материка й не на гірських піках, край — не в морі. */
	private boolean land(int cx, int cz, int rad, int ring) {
		if (cont(cx, cz) < 0.03 || ero(cx, cz) < -0.38)
			return false;
		for (int i = 0; i < ring; i++) {
			double a = i * Math.PI * 2 / ring;
			int x = (int) (cx + Math.cos(a) * rad * 0.9), z = (int) (cz + Math.sin(a) * rad * 0.9);
			if (cont(x, z) < -0.11)
				return false;
		}
		return true;
	}

	private double cont(int x, int z) {
		return continents.compute(new DensityFunction.SinglePointContext(x, 64, z));
	}

	private double ero(int x, int z) {
		return erosion.compute(new DensityFunction.SinglePointContext(x, 64, z));
	}

	static double sq(double v) {
		return v * v;
	}

	static long mix(long z) {
		z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
		z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
		return z ^ (z >>> 33);
	}

	static long hash(long seed, long a, long b, long salt) {
		return mix(seed ^ mix(a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + salt));
	}

	// ---------------------------------------------------------------- стежки

	/**
	 * Справжній граф стежок лісу. Генерація малює його в землі; омана потім ховає, перекладає
	 * й підміняє окремі відрізки, а жива карта знає, котрі з них справжні.
	 */
	public static final class Trails {
		/** Види відрізків. */
		public static final int ENTRY = 0, RING = 1, FORK = 2, CORE = 3, VILLAGE = 4, GATE = 5, OLD_ROAD = 6, LOOP = 7, ANIMAL = 8;

		public static final class Seg {
			public final int id, kind, width;
			int parent = -1;
			public final int[] xs, zs;
			public final int minX, minZ, maxX, maxZ;

			Seg(int id, int kind, int width, List<int[]> pts) {
				this.id = id;
				this.kind = kind;
				this.width = width;
				xs = new int[pts.size()];
				zs = new int[pts.size()];
				int a = Integer.MAX_VALUE, b = Integer.MAX_VALUE, c = Integer.MIN_VALUE, d = Integer.MIN_VALUE;
				for (int i = 0; i < pts.size(); i++) {
					xs[i] = pts.get(i)[0];
					zs[i] = pts.get(i)[1];
					a = Math.min(a, xs[i]);
					b = Math.min(b, zs[i]);
					c = Math.max(c, xs[i]);
					d = Math.max(d, zs[i]);
				}
				minX = a - 3;
				minZ = b - 3;
				maxX = c + 3;
				maxZ = d + 3;
			}

			/** Чи «справжня» це стежка (веде кудись), а не глухий відгалуження. */
			public boolean real() {
				return kind != FORK && kind != LOOP;
			}
		}

		public final List<Seg> segs = new ArrayList<>();
		/** Особливі місця: [x, z, тип]. */
		public final List<int[]> places = new ArrayList<>();
		public static final int P_ENTRANCE = 0, P_REST_GLADE = 1, P_SIGN = 2, P_GATE = 3, P_VILLAGE = 4, P_HAMLET = 5, P_SAFE_GLADE = 6, P_RUINS = 7, P_LANDMARK = 8, P_HEART = 9;
		public static final int P_FACES = 20, P_FUNGUS = 21, P_HOLLOW = 22, P_BOG = 23,
				P_STONE = 24, P_SHELTER = 25, P_HERBALIST = 26, P_ASSEMBLY = 27;
		public static final int P_RAVINE = 28, P_LABYRINTH = 29, P_BOWED = 30, P_REFLECTION = 31,
				P_HOLLOW_TOWER = 32, P_OLD_HAMLET = 33, P_COVENANT = 34, P_WATCHPOST = 35,
				P_OLD_CAMP = 36, P_ROOT_HIDE = 37, P_ARENA = 38;
		public static final int P_HUNT_CAMP = 39, P_DREAM_GLADE = 40, P_CURSED = 41, P_ROOT_NEST = 42,
				P_WRECK = 43, P_FLOODED_HUT = 44, P_HEARTH = 45, P_WEIR = 46, P_CELLAR = 47, P_EXILE = 48, P_HOLLOW_CHAIN = 49;
		/** План XIII: галявина повішених знаків (10), оселя старого сторожа (22), дерево-схованка (9). */
		public static final int P_SIGN_GLADE = 50, P_WARDEN_HOME = 51, P_CACHE_TREE = 52;

		private static int[] siteOnLand(Forest forest, int[] target, int footprint, int spread, int relief) {
			SiteTerrain terrain = forest.terrain;
			if (terrain == null) return target;
			if (suitable(terrain, target[0], target[1], footprint, relief)) return target;
			for (int distance = 6; distance <= spread; distance += 6) {
				for (int i = 0; i < 12; i++) {
					double angle = Math.PI * 2 * i / 12;
					int x = target[0] + (int)Math.round(Math.cos(angle) * distance);
					int z = target[1] + (int)Math.round(Math.sin(angle) * distance);
					if (forest.norm(x, z) < .93 && suitable(terrain, x, z, footprint, relief)) return new int[]{x, z};
				}
			}
			return target;
		}

		private static boolean suitable(SiteTerrain terrain, int x, int z, int radius, int relief) {
			int low = terrain.height(x, z, false), high = low;
			if (terrain.height(x, z, true) > low) return false;
			for (int i = 0; i < 8; i++) {
				double angle = i * Math.PI / 4;
				int px = x + (int)Math.round(Math.cos(angle) * radius);
				int pz = z + (int)Math.round(Math.sin(angle) * radius);
				int floor = terrain.height(px, pz, false);
				if (terrain.height(px, pz, true) > floor) return false;
				low = Math.min(low, floor);
				high = Math.max(high, floor);
				if (high - low > relief) return false;
			}
			return true;
		}

		private static Trails build(Forest f) {
			Trails t = new Trails();
			Random r = new Random(f.fseed ^ 0x7A11L);
			int entries = f.master ? 5 + (f.radius - MASTER_R) / 95 : 3 + r.nextInt(2);
			double a0 = r.nextDouble() * Math.PI * 2;
			double ringN = f.master ? 0.80 : 0.46;
			// вхідні стежки
			double[] entryAng = new double[entries];
			for (int i = 0; i < entries; i++) {
				entryAng[i] = a0 + i * Math.PI * 2 / entries + (r.nextDouble() - 0.5) * 0.6;
				int[] out = f.at(entryAng[i], 1.08);
				double ringA = entryAng[i] + (r.nextDouble() - 0.5) * 0.5;
				t.add(f, r, ENTRY, 2, out, f.at(ringA, ringN), 0.9);
				t.places.add(new int[]{f.at(entryAng[i], 1.0)[0], f.at(entryAng[i], 1.0)[1], P_ENTRANCE});
			}
			// кільце, що водить колами
			Seg outer = t.ring(f, r, RING, 2, ringN, a0);
			for (int i = 0; i < entries; i++) t.connect(i, true, outer);
			if (f.master) {
				// друге, внутрішнє кільце й шлях углиб: знак межі, брама, серце
				Seg inner = t.ring(f, r, RING, 2, 0.55, a0 + 0.4);
				double sa = a0 + r.nextDouble() * Math.PI * 2;
				int approach = t.segs.size();
				t.add(f, r, CORE, 2, f.at(sa, 0.80), f.at(sa + 0.25, 0.55), 0.8);
				t.connect(approach, false, outer);
				t.connect(approach, true, inner);
				int[] sign = f.at(sa + 0.4, 0.41);
				t.add(f, r, CORE, 2, f.at(sa + 0.3, 0.55), sign, 0.6);
				t.connect(t.segs.size() - 1, false, inner);
				t.places.add(new int[]{sign[0], sign[1], P_SIGN});
				int[] gate = f.at(sa + 0.5, f.heartNorm() + 0.02);
				t.add(f, r, GATE, 3, sign, gate, 0.5);
				t.places.add(new int[]{gate[0], gate[1], P_GATE});
				int[] heart = siteOnLand(f, new int[]{f.cx, f.cz}, 11, 42, 9);
				t.add(f, r, GATE, 2, gate, heart, .3);
				t.places.add(new int[]{heart[0], heart[1], P_HEART});
				// ізольоване лісове село в середній зоні, між кільцями
				double va = sa + Math.PI + (r.nextDouble() - 0.5) * 0.8;
				int[] vil = siteOnLand(f, f.at(va, 0.66), 20, 42, 10);
				t.places.add(new int[]{vil[0], vil[1], P_VILLAGE});
				t.add(f, r, VILLAGE, 2, f.at(va + 0.12, 0.80), vil, 0.5);
				t.connect(t.segs.size() - 1, false, outer);
				t.add(f, r, VILLAGE, 2, vil, f.at(va - 0.1, 0.55), 0.5);
				t.connect(t.segs.size() - 1, true, inner);
				// дорога з минулого (II.13) до руїн
				double oa = va + Math.PI * 0.5 + r.nextDouble();
				int[] ruins = f.at(oa, 0.62);
				t.add(f, r, OLD_ROAD, 1, f.at(oa - 0.3, 0.80), ruins, 1.0);
				t.connect(t.segs.size() - 1, false, outer);
				t.places.add(new int[]{ruins[0], ruins[1], P_RUINS});
				// безпечна галявина (II.22)
				int[] safe = siteOnLand(f, f.at(oa + 1.7, 0.68), 8, 54, 6);
				t.places.add(new int[]{safe[0], safe[1], P_SAFE_GLADE});
			} else {
				// стежка в глибину до місця відпочинку лісовика (I.37)
				double da = a0 + r.nextDouble() * Math.PI * 2;
				int[] glade = siteOnLand(f, f.at(da + 0.6, 0.12 + r.nextDouble() * 0.1), 8, 54, 6);
				t.add(f, r, CORE, 2, f.at(da, ringN), glade, 0.7);
				t.connect(t.segs.size() - 1, false, outer);
				t.places.add(new int[]{glade[0], glade[1], P_REST_GLADE});
				if (f.hamlet) {
					double ha = da + Math.PI + (r.nextDouble() - 0.5);
					int[] ham = f.at(ha, 0.62);
					t.add(f, r, VILLAGE, 1, f.at(ha + 0.3, ringN), ham, 0.6);
					t.connect(t.segs.size() - 1, false, outer);
					t.places.add(new int[]{ham[0], ham[1], P_HAMLET});
				}
			}
			// глухі відгалуження — двійники справжніх стежок
			int forks = f.master ? 14 + (f.radius - MASTER_R) / 20 : 5 + r.nextInt(3);
			List<Seg> base = new ArrayList<>(t.segs);
			for (int i = 0; i < forks; i++) {
				Seg s = base.get(r.nextInt(base.size()));
				int k = 1 + r.nextInt(Math.max(1, s.xs.length - 2));
				int[] from = {s.xs[k], s.zs[k]};
				double dir = Math.atan2(s.zs[Math.min(k + 1, s.xs.length - 1)] - s.zs[k - 1], s.xs[Math.min(k + 1, s.xs.length - 1)] - s.xs[k - 1]);
				double off = (r.nextBoolean() ? 1 : -1) * (0.35 + r.nextDouble() * 0.5);
				double len = 18 + r.nextInt(f.master ? 40 : 28);
				int[] to = {(int) (from[0] + Math.cos(dir + off) * len), (int) (from[1] + Math.sin(dir + off) * len)};
				if (f.norm(to[0], to[1]) > 0.97)
					continue;
				t.add(f, r, FORK, s.width, from, to, 1.0);
				t.segs.get(t.segs.size() - 1).parent = s.id;
			}
			// орієнтири для «замкненого кола»: пні, камені, повалені дерева біля кільця
			int signs = f.master ? 10 + (f.radius - MASTER_R) / 17 : 5;
			for (int i = 0; i < signs; i++) {
				int[] p = f.at(a0 + i * Math.PI * 2 / signs + 0.3, ringN + (r.nextDouble() - 0.5) * 0.08);
				t.places.add(new int[]{p[0] + 3, p[1] + 3, P_LANDMARK});
			}
			// Seeded junctions are already present the first time a visitor enters a chunk.
			for (int i = 0; i < entries; i++) {
				Seg entry = t.segs.get(i);
				int from = entry.xs.length / 2;
				int[] bend = f.at(entryAng[i] + (i % 2 == 0 ? .28 : -.28), f.master ? .92 : .69);
				int[] end = f.at(entryAng[i] + (i % 2 == 0 ? .47 : -.47), ringN);
				int id = t.segs.size();
				t.add(f, r, LOOP, 2, new int[]{entry.xs[from], entry.zs[from]}, bend, .5);
				t.segs.get(id).parent = entry.id;
				t.add(f, r, LOOP, 2, bend, end, .5);
				t.connect(id + 1, true, outer);
			}
			t.scenery(f, r, outer, a0);
			t.landmarks(f, outer, a0);
			t.smallSites(f, outer, a0);
			return t;
		}

		private void smallSites(Forest forest, Seg ring, double base) {
			int[] types = forest.master ? new int[]{P_CELLAR, P_EXILE, P_HOLLOW_CHAIN, P_ROOT_NEST, P_HUNT_CAMP,
					P_DREAM_GLADE, P_CURSED, P_FLOODED_HUT, P_WEIR, P_HEARTH, P_WRECK, P_WARDEN_HOME, P_SIGN_GLADE, P_CACHE_TREE}
					: switch (forest.character) {
						case TWISTED -> new int[]{P_CURSED, P_HEARTH, P_ROOT_NEST, P_DREAM_GLADE, P_SIGN_GLADE};
						case ROTTEN -> new int[]{P_FLOODED_HUT, P_HUNT_CAMP, P_WEIR, P_CURSED, P_CACHE_TREE};
						case MOSSY -> new int[]{P_ROOT_NEST, P_DREAM_GLADE, P_FLOODED_HUT, P_WEIR, P_CACHE_TREE};
						case FORGOTTEN -> new int[]{P_HUNT_CAMP, P_WRECK, P_HEARTH, P_DREAM_GLADE, P_SIGN_GLADE};
						case ANCIENT -> new int[]{P_ROOT_NEST, P_HUNT_CAMP, P_CURSED, P_WRECK, P_CACHE_TREE};
					};
			Random random = new Random(forest.fseed ^ 0xA290D7L);
			for (int i = 0; i < types.length; i++) {
				int type = types[i], footprint = landmarkRadius(type);
				double heading = base + (i + .35) * 2 * Math.PI / types.length;
				for (int attempt = 0; attempt < 42; attempt++) {
					double depth = .29 + .15 * (attempt % 5);
					int[] point = forest.at(heading + attempt * 2.39996, depth);
					if (distance(point[0], point[1], null) < footprint + 2 || !supportsLandmark(forest, point, type, footprint))
						continue;
					boolean room = true;
					for (int[] place : places) {
						int clearance = place[2] == P_HEART || place[2] == P_VILLAGE ? 30
								: place[2] == P_LANDMARK ? 3 : landmarkRadius(place[2]);
						if (Math.hypot(point[0] - place[0], point[1] - place[1]) < clearance + footprint + 2) {
							room = false;
							break;
						}
					}
					if (!room) continue;
					places.add(new int[]{point[0], point[1], type});
					int[] start = forest.at(heading + attempt * 2.39996, forest.master ? .80 : .46);
					int id = segs.size();
					boolean gameTrail = type == P_HUNT_CAMP || type == P_ROOT_NEST || type == P_DREAM_GLADE;
					add(forest, random, gameTrail ? ANIMAL : OLD_ROAD, 1, start, point, .24);
					connect(id, false, ring);
					break;
				}
			}
		}

		private void landmarks(Forest forest, Seg ring, double base) {
			if (forest.master) {
				for (int turn = 0; turn < 24; turn++) {
					int[] arena = forest.at(base + turn * Math.PI / 12, Math.min(.29, 99.0 / forest.radius));
					if (distance(arena[0], arena[1], null) > 19 && supportsLandmark(forest, arena, P_ARENA, 16)) {
						places.add(new int[]{arena[0], arena[1], P_ARENA});
						break;
					}
				}
			}
			int[] types = forest.master && forest.radius >= 500
					? new int[]{P_OLD_HAMLET, P_COVENANT, P_WATCHPOST, P_LABYRINTH, P_BOWED, P_REFLECTION, P_HOLLOW_TOWER,
							P_RAVINE, P_OLD_CAMP, P_ROOT_HIDE, P_FACES, P_FUNGUS, P_BOG, P_STONE, P_HOLLOW, P_SHELTER}
					: forest.master
					? new int[]{P_OLD_HAMLET, P_COVENANT, P_WATCHPOST, P_LABYRINTH, P_BOWED, P_REFLECTION, P_HOLLOW_TOWER, P_RAVINE}
					: switch (forest.character) {
						case TWISTED -> new int[]{P_FACES, P_ROOT_HIDE};
						case ROTTEN -> new int[]{P_FUNGUS, P_RAVINE, P_HOLLOW};
						case MOSSY -> new int[]{P_ROOT_HIDE, P_BOG};
						case FORGOTTEN -> new int[]{P_OLD_CAMP, P_WATCHPOST};
						case ANCIENT -> new int[]{P_HOLLOW_TOWER, P_RAVINE, P_HOLLOW};
					};
			Random random = new Random(forest.fseed ^ 0x76C1L);
			double[] masterDepths = {.43, .62, .89, .49, .72};
			for (int i = 0; i < types.length; i++) {
				int type = types[i];
				double heading = base + Math.PI * 2 * (i + .5) / types.length;
				boolean needsEvidence = forest.master && (type == P_OLD_HAMLET || type == P_COVENANT || type == P_WATCHPOST);
				for (int attempt = 0; attempt < (needsEvidence ? 60 : 18); attempt++) {
					double angle = heading + attempt * 2.39996;
					double depth = forest.master ? masterDepths[attempt % masterDepths.length]
							: .70 + (attempt % 2) * .11;
					int[] point = forest.at(angle, depth);
					int footprint = landmarkRadius(type);
					if (forest.norm(point[0], point[1]) > .94 || distance(point[0], point[1], null) < footprint + 3)
						continue;
					boolean spaced = true;
					for (int[] place : places) {
						double required = footprint + switch (place[2]) {
							case P_HEART, P_VILLAGE -> 31;
							case P_LANDMARK -> 3;
							default -> landmarkRadius(place[2]);
						};
						if (Math.hypot(point[0] - place[0], point[1] - place[1]) < required + 4) {
							spaced = false;
							break;
						}
					}
					if (!spaced || !supportsLandmark(forest, point, type, footprint)) continue;
					places.add(new int[]{point[0], point[1], type});
					var nearest = new Seg[1];
					distance(point[0], point[1], nearest);
					Seg from = nearest[0] != null && (nearest[0].kind == CORE || nearest[0].kind == RING) ? nearest[0] : ring;
					int fromIndex = 0;
					double closest = Double.POSITIVE_INFINITY;
					for (int node = 0; node < from.xs.length; node++) {
						double distance = sq(point[0] - from.xs[node]) + sq(point[1] - from.zs[node]);
						if (distance < closest) {
							closest = distance;
							fromIndex = node;
						}
					}
					int id = segs.size();
					int[] start = {from.xs[fromIndex], from.zs[fromIndex]};
					add(forest, random, OLD_ROAD, 2, start, point, .25);
					connect(id, false, from);
					break;
				}
			}
		}

		private static boolean supportsLandmark(Forest f, int[] p, int type, int radius) {
			if (f.terrain == null) return type != P_RAVINE;
			if (type == P_RAVINE) return ravineAlong(f.terrain, p[0], p[1]) != null;
			int relief = type == P_OLD_HAMLET || type == P_WATCHPOST ? 8 : type == P_ARENA ? 5 : 4;
			return suitable(f.terrain, p[0], p[1], radius - 2, relief);
		}

		static int landmarkRadius(int type) {
			return switch (type) {
				case P_OLD_HAMLET -> 22;
				case P_ARENA -> 17;
				case P_BOWED, P_REFLECTION, P_LABYRINTH, P_RAVINE -> 13;
				case P_HOLLOW_TOWER, P_COVENANT, P_WATCHPOST, P_OLD_CAMP, P_ROOT_HIDE -> 10;
				case P_HOLLOW_CHAIN -> 14;
				case P_SIGN_GLADE, P_WARDEN_HOME -> 12;
				case P_CACHE_TREE -> 8;
				case P_HUNT_CAMP, P_DREAM_GLADE, P_CURSED, P_ROOT_NEST, P_WRECK, P_FLOODED_HUT, P_HEARTH,
						P_WEIR, P_CELLAR, P_EXILE -> 8;
				default -> 11;
			};
		}

		static net.minecraft.core.Direction.Axis ravineAlong(SiteTerrain terrain, int x, int z) {
			int center = terrain.height(x, z, false);
			for (net.minecraft.core.Direction.Axis axis : new net.minecraft.core.Direction.Axis[]{net.minecraft.core.Direction.Axis.X,
					net.minecraft.core.Direction.Axis.Z}) {
				int dx = axis == net.minecraft.core.Direction.Axis.X ? 7 : 0, dz = 7 - dx;
				int a = terrain.height(x - dx, z - dz, false), b = terrain.height(x + dx, z + dz, false);
				if (Math.abs(a - b) <= 2 && center <= Math.min(a, b) - 4
						&& terrain.height(x - dx, z - dz, true) == a && terrain.height(x + dx, z + dz, true) == b) return axis;
			}
			return null;
		}

		private void scenery(Forest forest, Random random, Seg ring, double base) {
			int[] choices = forest.master
					? new int[]{P_ASSEMBLY, P_BOG, P_STONE, P_SHELTER, P_FACES, P_HOLLOW}
					: new int[]{P_FACES, P_FUNGUS, P_HOLLOW, P_BOG, P_STONE, P_SHELTER, P_HERBALIST};
			for (int i = choices.length - 1; i > 0; i--) {
				int at = random.nextInt(i + 1), saved = choices[at];
				choices[at] = choices[i];
				choices[i] = saved;
			}
			int count = forest.master ? choices.length : 4;
			for (int i = 0; i < count; i++) {
				double angle = base + Math.PI * 2 * i / count + .19;
				for (int attempt = 0; attempt < 10; attempt++) {
					int[] point = forest.at(angle + attempt * .18, forest.master ? .65 : .67);
					boolean near = distance(point[0], point[1], null) < 12;
					for (int[] place : places) {
						double spacing = place[2] == P_VILLAGE || place[2] == P_HEART ? 42 : 24;
						near |= Math.hypot(point[0] - place[0], point[1] - place[1]) < spacing;
					}
					if (near || forest.terrain != null && !suitable(forest.terrain, point[0], point[1], 7, 4)) continue;
					places.add(new int[]{point[0], point[1], choices[i]});
					int id = segs.size();
					add(forest, random, OLD_ROAD, 2, forest.at(angle + attempt * .18, forest.master ? .80 : .46), point, .3);
					connect(id, false, ring);
					break;
				}
			}
		}

		private Seg ring(Forest f, Random r, int kind, int width, double n, double a0) {
			int steps = Math.max(18, (int) (f.radius * n * Math.PI * 2 / 9));
			List<int[]> pts = new ArrayList<>();
			double ph = r.nextDouble() * 6;
			for (int i = 0; i <= steps; i++) {
				double a = a0 + i * Math.PI * 2 / steps;
				double wob = 0.035 * Math.sin(a * 5 + ph) + 0.02 * Math.sin(a * 11 + ph * 2);
				pts.add(f.at(a, n + wob));
			}
			Seg ring = new Seg(segs.size(), kind, width, pts);
			segs.add(ring);
			return ring;
		}

		private void connect(int id, boolean end, Seg ring) {
			Seg path = segs.get(id);
			int endpoint = end ? path.xs.length - 1 : 0;
			int x = path.xs[endpoint], z = path.zs[endpoint], attachment = 0;
			double distance = Double.MAX_VALUE;
			for (int i = 0; i < ring.xs.length; i++) {
				double d = sq(x - ring.xs[i]) + sq(z - ring.zs[i]);
				if (d < distance) {
					attachment = i;
					distance = d;
				}
			}
			if (distance == 0) return;
			int[] join = {ring.xs[attachment], ring.zs[attachment]};
			List<int[]> points = new ArrayList<>(path.xs.length + 1);
			if (!end) points.add(join);
			for (int i = 0; i < path.xs.length; i++)
				points.add(new int[]{path.xs[i], path.zs[i]});
			if (end) points.add(join);
			segs.set(id, new Seg(id, path.kind, path.width, points));
		}

		/** Звивиста лінія між двома точками. */
		private void add(Forest f, Random r, int kind, int width, int[] a, int[] b, double wiggle) {
			double dx = b[0] - a[0], dz = b[1] - a[1];
			double len = Math.sqrt(dx * dx + dz * dz);
			int steps = Math.max(2, (int) (len / 7));
			double nx = -dz / Math.max(1, len), nz = dx / Math.max(1, len);
			double ph = r.nextDouble() * 6, amp = Math.min(14, len * 0.12) * wiggle;
			List<int[]> pts = new ArrayList<>();
			for (int i = 0; i <= steps; i++) {
				double t = (double) i / steps;
				double env = Math.sin(t * Math.PI);
				double off = (Math.sin(t * 7.0 + ph) * 0.65 + Math.sin(t * 15.0 + ph * 1.7) * 0.35) * amp * env;
				pts.add(new int[]{(int) Math.round(a[0] + dx * t + nx * off), (int) Math.round(a[1] + dz * t + nz * off)});
			}
			segs.add(new Seg(segs.size(), kind, width, pts));
		}

		/** Відрізки, що зачіпають прямокутник. */
		public List<Seg> touching(int x0, int z0, int x1, int z1) {
			List<Seg> out = new ArrayList<>();
			for (Seg s : segs)
				if (s.maxX >= x0 && s.minX <= x1 && s.maxZ >= z0 && s.minZ <= z1)
					out.add(s);
			return out;
		}

		/** Відстань від точки до найближчої стежки та її відрізок (у out[0]). */
		public double distance(double x, double z, Seg[] out) {
			double best = Double.MAX_VALUE;
			for (Seg s : segs) {
				if (x < s.minX - 64 || x > s.maxX + 64 || z < s.minZ - 64 || z > s.maxZ + 64)
					continue;
				for (int i = 0; i + 1 < s.xs.length; i++) {
					double d = segDist(x, z, s.xs[i], s.zs[i], s.xs[i + 1], s.zs[i + 1]);
					if (d < best) {
						best = d;
						if (out != null)
							out[0] = s;
					}
				}
			}
			return Math.sqrt(best);
		}

		/** Квадрат відстані від точки до відрізка. */
		public static double segDist(double px, double pz, double ax, double az, double bx, double bz) {
			double vx = bx - ax, vz = bz - az;
			double l = vx * vx + vz * vz;
			double t = l < 1e-6 ? 0 : Math.max(0, Math.min(1, ((px - ax) * vx + (pz - az) * vz) / l));
			double qx = ax + vx * t - px, qz = az + vz * t - pz;
			return qx * qx + qz * qz;
		}

		public int[] place(int type) {
			for (int[] p : places)
				if (p[2] == type)
					return p;
			return null;
		}
	}
}
