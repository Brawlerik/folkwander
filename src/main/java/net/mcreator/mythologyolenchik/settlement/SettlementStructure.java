package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.util.RandomSource;
import net.minecraft.nbt.ListTag;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import com.mojang.serialization.Codec;

import java.util.Optional;
import java.util.List;
import java.util.ArrayList;

/**
 * Процедурне селище: майдан із криницею й дошкою оголошень, головна й поперечна вулиці, обабіч — ділянки.
 * Найважливіші будівлі (святиня, хата старійшини, шинок, кузня) стають найближче до майдану.
 * Народ — за біомом у центрі. Землю під кожною ділянкою вирівнюємо самі (terrain_adaptation: none).
 */
public class SettlementStructure extends Structure {
	public static final Codec<SettlementStructure> CODEC = simpleCodec(SettlementStructure::new);
	public static final int SQUARE_R = 9, RESERVE_ROAD = 16;
	/** Міський майдан — ширший за сільський. */
	public static final int CITY_R = 13;

	static int squareR(boolean city) {
		return city ? CITY_R : SQUARE_R;
	}
	/** Глибина міського дому (без двору): два ряди спина до спини між паралельними вулицями. */
	static final int ROW_D = 9;
	/** Довжина головної вулиці від майдану та на скільки коротші паралельні (розмір міста). */
	static int CITY_L = 58, CITY_PL = 14;


	public SettlementStructure(StructureSettings settings) {
		super(settings);
	}

	@Override
	public StructureType<?> type() {
		return SettlementContent.structureType;
	}

	/** Вулиця від майдану: off — зсув осі вбік (паралельні вулиці міста), floor — висота вулиці там, де вона перетинає поперечну. */
	private record Lane(boolean alongX, int dir, int side, int length, int off, int floor, int hw) {
		Lane(boolean alongX, int dir, int side, int length, int floor) {
			this(alongX, dir, side, length, 0, floor, 4);
		}

		Lane(boolean alongX, int dir, int side, int length, int off, int floor) {
			this(alongX, dir, side, length, off, floor, 4);
		}

		/** Клас вулиці для бруківки й забудови (за шириною між фасадами 2·hw − 1). */
		int cls() {
			return Buildings.streetClass(2 * hw - 1);
		}
	}

	/** Запланована ділянка. */
	private record Planned(BuildingType type, BlockPos origin, Direction facing, int w, int d, int h, int pw, int pd, boolean garden, boolean fenced, boolean reserved) {
	}

	private static final class Ctx {
		final GenerationContext g;
		final int cx, cz, cy;
		final List<int[]> taken = new ArrayList<>();
		final java.util.Map<Long, Integer> heights = new java.util.HashMap<>();

		Ctx(GenerationContext g, int cx, int cy, int cz) {
			this.g = g;
			this.cx = cx;
			this.cy = cy;
			this.cz = cz;
		}

		/** Без світу (CityPlanTool): висота землі з функції, води нема. */
		java.util.function.IntBinaryOperator flat;

		int floor(int x, int z) {
			if (flat != null)
				return flat.applyAsInt(x, z);
			return heights.computeIfAbsent(((long) x << 32) ^ (z & 0xffffffffL), k ->
					WgHeight.floor(g.chunkGenerator(), g.heightAccessor(), g.randomState(), x, z) - 1);
		}

		final java.util.Map<Long, Integer> surfaces = new java.util.HashMap<>();

		/** Верх землі чи води (профіль вулиці через річку йде по воді, а не по дну). */
		int surface(int x, int z) {
			if (flat != null)
				return flat.applyAsInt(x, z);
			return surfaces.computeIfAbsent(((long) x << 32) ^ (z & 0xffffffffL), k ->
					WgHeight.surface(g.chunkGenerator(), g.heightAccessor(), g.randomState(), x, z) - 1);
		}

		boolean water(int x, int z) {
			if (flat != null)
				return false;
			int floor = floor(x, z);
			return surface(x, z) > floor; // з кешу, а не новий прорахунок шуму щоразу
		}

		boolean free(int x0, int z0, int x1, int z1) {
			return free(x0, z0, x1, z1, 1);
		}

		/** gap 0 — ділянки можуть стикатися (міські ряди «стіна до стіни»), 1 — щонайменше блок між ними. */
		boolean free(int x0, int z0, int x1, int z1, int gap) {
			for (int[] t : taken)
				if (x0 <= t[2] + gap && x1 >= t[0] - gap && z0 <= t[3] + gap && z1 >= t[1] - gap)
					return false;
			return true;
		}
	}

	private record Selection(Ctx ctx, Culture culture, long seed, Layout layout) {
		Preview preview() {
			// для доріг між поселеннями — найдальша точка муру, а не брами: місто прямокутне й з виступами, і шлях,
			// що вважав його квадратом за брамою, ліз на мур збоку
			int reach = layout.wall;
			if (layout.wall > 0 && layout.rects != null)
				for (int i = 0; i + 3 < layout.rects.length; i += 4)
					reach = Math.max(reach, Math.max(Math.max(Math.abs(layout.rects[i] - ctx.cx), Math.abs(layout.rects[i + 2] - ctx.cx)),
							Math.max(Math.abs(layout.rects[i + 1] - ctx.cz), Math.abs(layout.rects[i + 3] - ctx.cz))) + 10);
			return new Preview(ctx.cx, ctx.cy, ctx.cz, culture, seed, layout.mainX, layout.mainLen, layout.crossLen, reach);
		}
	}

	private record PlanKey(net.minecraft.world.level.levelgen.RandomState state, long seed, long chunk) {
	}

	private static final java.util.Map<PlanKey, Optional<Selection>> PLANS = new java.util.concurrent.ConcurrentHashMap<>();

	static void clearPlans() {
		PLANS.clear();
	}

	private static Optional<Selection> select(GenerationContext g) {
		if (PLANS.size() > 512)
			PLANS.clear();
		return PLANS.computeIfAbsent(new PlanKey(g.randomState(), g.seed(), g.chunkPos().toLong()), k -> choose(g));
	}

	/** Чи в межах села (до 80 блоків від центру) є мангрове болото. */
	private static boolean mangroves(GenerationContext g, int x, int y, int z) {
		for (int r : new int[] {0, 40, 80})
			for (int k = 0; k < (r == 0 ? 1 : 8); k++) {
				double a = k * Math.PI / 4;
				int px = x + (int) Math.round(Math.cos(a) * r), pz = z + (int) Math.round(Math.sin(a) * r);
				if (g.biomeSource().getNoiseBiome(QuartPos.fromBlock(px), QuartPos.fromBlock(y), QuartPos.fromBlock(pz), g.randomState().sampler())
						.is(net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP))
					return true;
			}
		return false;
	}

	/** Не відкидаємо весь регіон через одну калюжу чи схил у початковій точці. */
	private static Optional<Selection> choose(GenerationContext g) {
		int cx = g.chunkPos().getMiddleBlockX(), cz = g.chunkPos().getMiddleBlockZ();
		for (int[] shift : new int[][] {{0, 0}, {24, 0}, {-24, 0}, {0, 24}, {0, -24}, {24, 24}, {-24, 24}, {24, -24}, {-24, -24}}) {
			if (Thread.currentThread().isInterrupted())
				throw new java.util.concurrent.CancellationException();
			Ctx c = new Ctx(g, cx + shift[0], 0, cz + shift[1]);
			if (net.mcreator.mythologyolenchik.forest.HiddenForests.reservesRoad(g.seed(), c.cx, c.cz, 60))
				continue;
			int cy = c.floor(c.cx, c.cz);
			if (cy < g.chunkGenerator().getSeaLevel() - 2 || c.water(c.cx, c.cz))
				continue;
			Holder<Biome> biome = g.biomeSource().getNoiseBiome(QuartPos.fromBlock(c.cx), QuartPos.fromBlock(cy), QuartPos.fromBlock(c.cz), g.randomState().sampler());
			Culture culture = Culture.forBiome(biome);
			if (culture == null || !g.validBiome().test(biome))
				continue;
			// мангрові болота довкола — там ні хат поставити, ні дерев вирубати (корені у воді): не тут
			if (mangroves(g, c.cx, cy, c.cz))
				continue;
			boolean dry = true;
			for (int[] o : new int[][] {{7, 0}, {-7, 0}, {0, 7}, {0, -7}})
				if (c.water(c.cx + o[0], c.cz + o[1]) || Math.abs(c.floor(c.cx + o[0], c.cz + o[1]) - cy) > 4) {
					dry = false;
					break;
				}
			if (!dry)
				continue;
			Ctx site = new Ctx(g, c.cx, cy, c.cz);
			site.heights.putAll(c.heights);
			// Свіжий однаковий потік для кожної спроби й для передбачення доріг.
			net.minecraft.world.level.levelgen.WorldgenRandom rng = new net.minecraft.world.level.levelgen.WorldgenRandom(new net.minecraft.world.level.levelgen.LegacyRandomSource(0));
			rng.setLargeFeatureSeed(g.seed(), g.chunkPos().x, g.chunkPos().z);
			long seed = rng.nextLong();
			// місто — утричі рідше за все поселення (тобто вдвічі рідше за села); окремий потік випадковості, щоб села лишились, як були
			if (cityRoll(g, c.cx, c.cz) && cityGround(site)) {
				net.minecraft.world.level.levelgen.WorldgenRandom crng = new net.minecraft.world.level.levelgen.WorldgenRandom(new net.minecraft.world.level.levelgen.LegacyRandomSource(0));
				crng.setLargeFeatureSeed(g.seed() ^ 0x43495459L, g.chunkPos().x, g.chunkPos().z);
				Ctx cs = new Ctx(g, c.cx, cityLevel(site), c.cz);
				cs.heights.putAll(site.heights);
				Layout city = cityLayout(cs, culture, crng);
				if (city.plots.size() >= 16)
					return Optional.of(new Selection(cs, culture, seed, city));
				net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.info("[olenchik city] {} {}: замало ділянок під місто ({})", c.cx, c.cz, city.plots.size());
			}
			Layout layout = layout(site, culture, rng);
			if (layout.plots.stream().filter(p -> !p.reserved).count() >= 5)
				return Optional.of(new Selection(site, culture, seed, layout));
		}
		return Optional.empty();
	}

	@Override
	protected Optional<GenerationStub> findGenerationPoint(GenerationContext g) {
		return select(g).map(s -> new GenerationStub(new BlockPos(s.ctx.cx, s.ctx.cy, s.ctx.cz), b -> emit(b, s.ctx, s.culture, s.seed, s.layout)));
	}

	/** wall — півсторона міської стіни (0 — село без стіни); gates — висота вулиці в чотирьох брамах (+X, -X, +Z, -Z). */
	private record Layout(List<Planned> plots, List<int[]> roads, boolean mainX, int mainLen, int crossLen, int wall, int[] gates, int[] rects) {
		Layout(List<Planned> plots, List<int[]> roads, boolean mainX, int mainLen, int crossLen) {
			this(plots, roads, mainX, mainLen, crossLen, 0, new int[0], new int[0]);
		}
	}

	/** Передбачення використовує той самий перевірений майдан і розклад, що й справжня генерація. */
	public record Preview(int x, int y, int z, @javax.annotation.Nullable Culture culture, long seed, boolean mainX, int mainLen, int crossLen, int wall) {
	}

	@javax.annotation.Nullable
	public static Preview preview(GenerationContext g) {
		return select(g).map(Selection::preview).orElse(null);
	}

	private static Layout layout(Ctx c, Culture culture, RandomSource rng) {
		int R = SQUARE_R;
		c.taken.add(new int[] {c.cx - R, c.cz - R, c.cx + R, c.cz + R});
		boolean mainX = rng.nextBoolean();
		int mainLen = 58 + rng.nextInt(20), crossLen = 46 + rng.nextInt(14);
		List<Lane> lanes = new ArrayList<>();
		List<int[]> roads = new ArrayList<>();
		for (int dir : new int[] {1, -1}) {
			lanes.add(new Lane(mainX, dir, 1, mainLen, c.cy));
			lanes.add(new Lane(mainX, dir, -1, mainLen, c.cy));
			lanes.add(new Lane(!mainX, dir, 1, crossLen, c.cy));
			lanes.add(new Lane(!mainX, dir, -1, crossLen, c.cy));
		}
		// вулиці займають місце першими
		for (int i = 0; i < lanes.size(); i += 2) {
			Lane l = lanes.get(i);
			int a = R + 1, b = l.length + (l.alongX == mainX ? RESERVE_ROAD : 0);
			int[] rect = l.alongX ? new int[] {c.cx + l.dir * a, c.cz - 2, c.cx + l.dir * b, c.cz + 2} : new int[] {c.cx - 2, c.cz + l.dir * a, c.cx + 2, c.cz + l.dir * b};
			int[] norm = {Math.min(rect[0], rect[2]), Math.min(rect[1], rect[3]), Math.max(rect[0], rect[2]), Math.max(rect[1], rect[3])};
			roads.add(norm);
			// середня лінія вулиці: ділянки стоять за 2 блоки від неї
			c.taken.add(l.alongX ? new int[] {norm[0], c.cz, norm[2], c.cz} : new int[] {c.cx, norm[1], c.cx, norm[3]});
		}
		// село Вія (наддніпрянське, 1 з 3 за місцем): велика церква з нішами й заслоною та сотницький маєток одразу після шинку
		boolean viy = culture.shrine == Culture.Shrine.BAROQUE && culture.ukrainian && Math.floorMod(c.cx * 341873128712L + c.cz * 132897987541L >> 7, 3) == 0;
		BuildingType[] first = viy ? new BuildingType[] {BuildingType.SHRINE, BuildingType.ELDER, BuildingType.TAVERN, BuildingType.RICH_HOUSE, BuildingType.SMITHY}
				: new BuildingType[] {BuildingType.SHRINE, BuildingType.ELDER, BuildingType.TAVERN, BuildingType.SMITHY};
		boolean manorPlaced = false;
		var rural = java.util.EnumSet.noneOf(BuildingType.class);
		int next = 0;
		int[] cursor = new int[lanes.size()];
		boolean[] done = new boolean[lanes.size()];
		boolean[] endPlaced = new boolean[lanes.size()];
		List<Planned> plots = new ArrayList<>();
		for (int i = 0; i < cursor.length; i++)
			cursor[i] = R + 2 + rng.nextInt(2);
		boolean any = true;
		while (any) {
			any = false;
			for (int li = 0; li < lanes.size(); li++) {
				if (done[li])
					continue;
				any = true;
				Lane l = lanes.get(li);
				boolean main = l.alongX == mainX;
				// що ставимо
				BuildingType type;
				boolean garden = false;
				int roll = rng.nextInt(100);
				boolean end = l.length - cursor[li] < 16 && !endPlaced[li] && l.side == 1;
				if (next < first.length)
					type = first[next];
				else if (end)
					type = main ? (millCulture(culture) ? BuildingType.MILL : BuildingType.BARN) : BuildingType.PUSTKA;
				else
					// дехто давно виїхав — хата стоїть пусткою (її можна відбудувати, або приїде нова родина)
					type = roll < 15 ? BuildingType.RICH_HOUSE : roll < 23 ? BuildingType.PUSTKA : BuildingType.HOUSE;
				if (next >= first.length && !end) {
					BuildingType service = RuralBuildings.choose(culture, roll, plots.size(), rural);
					if (service != null && rural.size() < Math.min(4, (plots.size() - 2) / 3)) {
						int[] dim = RuralBuildings.size(service);
						int t = cursor[li];
						int pw = dim[0] + 4, pd = dim[1] + 5;
						Planned servicePlot = t + pw <= l.length + 3
								? tryPlot(c, culture, l, t, service, dim[0], dim[1], dim[2], pw, pd, false, false) : null;
						if (servicePlot != null) {
							plots.add(servicePlot);
							rural.add(service);
							cursor[li] = t + pw + 3;
							continue;
						}
					}
				}
				int[] size = size(type, culture, rng);
				if (type == BuildingType.SHRINE && viy)
					size = new int[] {ViyChurch.W, ViyChurch.D, ViyChurch.H};
				else if (type == BuildingType.RICH_HOUSE && culture.ukrainian && !manorPlaced
						&& (viy && next < first.length || Math.floorMod((c.cx * 31L + c.cz * 17L + li * 7L + cursor[li] * 13L) >> 1, 9) == 0))
					size = new int[] {ViyManor.W, ViyManor.D, ViyManor.H}; // маєток сотника; у звичайному селі — без загадок
				int w = size[0], d = size[1], h = size[2];
				if (type == BuildingType.HOUSE || type == BuildingType.RICH_HOUSE || type == BuildingType.ELDER)
					garden = rng.nextInt(100) < 45;
				boolean home = Village.isHouse(type);
				if (type == BuildingType.RICH_HOUSE && w == ViyManor.W)
					garden = true;
				int pw = w + (home ? 10 : 4) + (type == BuildingType.TAVERN ? 2 : 0);
				boolean cellar = type == BuildingType.RICH_HOUSE && w == ViyManor.W
						|| (type == BuildingType.HOUSE || type == BuildingType.RICH_HOUSE)
						&& Math.floorMod(c.cx * 31L + c.cz * 17L + li * 11L + cursor[li], 5) == 0;
				int pd = d + (home ? cellar ? 25 : garden ? 19 : 10 : 5)
						+ (type == BuildingType.SHRINE && culture.shrine != Culture.Shrine.MOSQUE ? 7 : 0) + (type == BuildingType.TAVERN ? 8 : 0);
				int t = cursor[li];
				if (t + pw - (home ? 2 : 0) - 1 > l.length + 2) {
					done[li] = true;
					continue;
				}
				Planned p = t + pw - 1 <= l.length + 2 ? tryPlot(c, culture, l, t, type, w, d, h, pw, pd, garden, home) : null;
				if (p == null && cellar && t + pw - 1 <= l.length + 2)
					p = tryPlot(c, culture, l, t, type, w, d, h, pw, d + 19, garden, true);
				if (p == null && home)
					p = tryPlot(c, culture, l, t, type, w, d, h, pw - 2, d + 10, false, true);
				if (p == null) {
					cursor[li] += 2;
					continue;
				}
				plots.add(p);
				if (w == ViyManor.W && type == BuildingType.RICH_HOUSE)
					manorPlaced = true;
				if (next < first.length)
					next++;
				else if (end)
					endPlaced[li] = true;
				cursor[li] = t + p.pw + 2 + rng.nextInt(3);
			}
		}
		// ділянки під майбутні хати (нові жителі будуватимуться тут): продовження головної вулиці
		int reserved = 0;
		for (int li = 0; li < lanes.size() && reserved < 4; li++) {
			Lane l = lanes.get(li);
			if (l.alongX != mainX)
				continue;
			for (int t = Math.max(cursor[li], l.length - 6); t < l.length + RESERVE_ROAD - 8 && reserved < 4; t += 2) {
				Planned p = tryPlot(c, culture, l, t, BuildingType.HOUSE, 11, 6, 3, 19, 16, false, true);
				if (p != null) {
					plots.add(new Planned(p.type, p.origin, p.facing, p.w, p.d, p.h, p.pw, p.pd, false, true, true));
					reserved++;
					t += p.pw + 3;
				}
			}
		}
		return new Layout(plots, roads, mainX, mainLen, crossLen);
	}

	// ------------------------------------------------------------------ місто
	/** Розмір регіону поселень у чанках — як spacing у structure_set/settlements.json. */
	public static final int REGION = 26;

	/** Місто — посередині кожного гурту 3×3 регіонів: довкола нього вісім сіл, і шляхи від них сходяться до міста. */
	public static boolean cityRegion(int rx, int rz) {
		return Math.floorMod(rx, 3) == 1 && Math.floorMod(rz, 3) == 1;
	}

	private static boolean cityRoll(GenerationContext g, int x, int z) {
		return cityRegion(Math.floorDiv(g.chunkPos().x, REGION), Math.floorDiv(g.chunkPos().z, REGION));
	}

	/**
	 * Рівень міста: медіана землі в межах кварталів (7×7 точок через 22 блоки), а не висота однієї точки в центрі —
	 * тоді рівні вулиці найменше врізаються в горби й найменше висять над низинами.
	 */
	private static int cityLevel(Ctx c) {
		int[] ys = new int[49];
		int n = 0;
		for (int i = -3; i <= 3; i++)
			for (int j = -3; j <= 3; j++)
				ys[n++] = c.floor(c.cx + i * 22, c.cz + j * 22);
		java.util.Arrays.sort(ys);
		return Math.max(ys[24], c.g.chunkGenerator().getSeaLevel());
	}

	/**
	 * Під місто — суха земля без великих перепадів. Перепад рахуємо в межах кварталів (7×7 точок) і без крайніх 10 %
	 * знизу й згори: окремий горб чи яр на краю не відкидає місто (саме так 2026-11-22 відкинуло всі міста —
	 * повний перепад на 176 блоків майже ніде не буває меншим за 18). Вода — на ширшому колі 9×9.
	 */
	private static boolean cityGround(Ctx c) {
		int wet = 0;
		for (int i = -4; i <= 4; i++)
			for (int j = -4; j <= 4; j++)
				if (c.water(c.cx + i * 22, c.cz + j * 22))
					wet++;
		int[] ys = new int[49];
		int n = 0;
		for (int i = -3; i <= 3; i++)
			for (int j = -3; j <= 3; j++)
				ys[n++] = c.floor(c.cx + i * 22, c.cz + j * 22);
		java.util.Arrays.sort(ys);
		int spread = ys[44] - ys[4];
		boolean ok = wet <= 24 && spread <= 26;
		if (!ok)
			net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.info("[olenchik city] {} {}: земля не годиться під місто (вода {}/81, перепад без крайніх {}, повний {})", c.cx, c.cz, wet,
					spread, ys[48] - ys[0]);
		return ok;
	}

	/** Висота поперечної вулиці в точці, де її перетинає паралельна (щоб перехрестя були рівні). */
	private static int crossGrade(Ctx c, boolean mainX, int off) {
		return StreetGrade.height((mainX ? c.cz : c.cx) + off, mainX ? c.cz : c.cx, c.cy, StreetGrade.CITY_FLAT, s -> mainX ? c.surface(c.cx, s) : c.surface(s, c.cz));
	}

	/** Висота головної / поперечної вулиці в брамі (так само, як її рахує сама вулиця). */
	private static int gateGrade(Ctx c, boolean alongX, int at) {
		return StreetGrade.height((alongX ? c.cx : c.cz) + at, alongX ? c.cx : c.cz, c.cy, StreetGrade.CITY_FLAT, s -> alongX ? c.surface(s, c.cz) : c.surface(c.cx, s));
	}

	/**
	 * Місто: майдан, головна й поперечна вулиці, дві паралельні. Уздовж вулиць — суцільні ряди міщанських домів і крамниць
	 * «стіна до стіни» по 3–6 домів, між рядами — провулки. Громадські будівлі (храм, ратуша, корчми, кузня, казарма з
	 * в'язницею, склад, стайні) — окремими дворами. Мур не квадратний: він огинає квартали (див. CityWall), брами — на кінцях
	 * головної й поперечної вулиць, там, де закінчуються квартали.
	 */
	/**
	 * Розстановка міста без Minecraft-світу (див. CityPlanTool): центр у (0, 0), земля — height(x, z). Повертає
	 * {ділянки {x0, z0, x1, z1, тип, ширина дому}, вулиці {x0, z0, x1, z1}, {прямокутники обрису під мур}}.
	 */
	static final java.util.Map<String, Integer> OFFLINE_MISS = new java.util.LinkedHashMap<>();

	static int[][][] offlineCity(long seed, Culture culture, java.util.function.IntBinaryOperator height) {
		Ctx c = new Ctx(null, 0, height.applyAsInt(0, 0), 0);
		c.flat = height;
		net.minecraft.world.level.levelgen.WorldgenRandom crng = new net.minecraft.world.level.levelgen.WorldgenRandom(new net.minecraft.world.level.levelgen.LegacyRandomSource(0));
		crng.setLargeFeatureSeed(seed ^ 0x43495459L, 0, 0);
		Layout l = cityLayout(c, culture, crng);
		int[][] plots = new int[l.plots.size()][];
		for (int i = 0; i < plots.length; i++) {
			Planned p = l.plots.get(i);
			int[] pr = plotRect(p);
			plots[i] = new int[] {pr[0], pr[1], pr[2], pr[3], p.type.ordinal(), p.w, p.h, p.origin.getX(), p.origin.getY(), p.origin.getZ()};
		}
		int[][] roads = new int[l.roads.size()][];
		for (int i = 0; i < roads.length; i++)
			roads[i] = java.util.Arrays.copyOf(l.roads.get(i), 4);
		return new int[][][] {plots, roads, {l.rects}};
	}

	/** Ділянка у світі разом із тротуаром перед нею (z = −1): {x0, z0, x1, z1}. */
	private static int[] plotRect(Planned p) {
		BlockPos a = Builder.toWorld(p.origin, p.facing, 0, 0, -1), b = Builder.toWorld(p.origin, p.facing, p.pw - 1, 0, p.pd - 1);
		return new int[] {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())};
	}

	/** Обов'язкові заклади міста — у порядку важливості; поруч — район, де кожному найкраще (див. district). */
	static final BuildingType[] MUST = {BuildingType.ELDER, BuildingType.INN, BuildingType.BARRACKS, BuildingType.HOSPITAL, BuildingType.SHRINE, BuildingType.LIBRARY,
			BuildingType.BATHHOUSE, BuildingType.WAREHOUSE, BuildingType.THEATRE, BuildingType.SMITHY, BuildingType.TRADING_HOUSE, BuildingType.TAVERN,
			BuildingType.MAYOR_HOUSE, BuildingType.GAMEHOUSE, BuildingType.GUILD_HALL};
	private static final int[] MUST_DISTRICT = {0, 2, 4, 3, 3, 0, 1, 2, 0, 1, 0, 2, 2, 4, 1};

	/** Влада — біля майдану (ратуша, дім бургомістра, цехова управа) і собор на майдані; решту закладів розкидано містом. */
	static boolean civic(BuildingType t) {
		return t == BuildingType.ELDER || t == BuildingType.MAYOR_HOUSE || t == BuildingType.GUILD_HALL || t == BuildingType.SHRINE;
	}

	/** Бажані, та не конче: як не влізли — місто не вважається неповним. */
	private static boolean optional(BuildingType t) {
		return t == BuildingType.GUILD_HALL;
	}
	/** Що з обов'язкового не влізло в останнє розплановане місто (для перепису й журналу). */
	static final List<BuildingType> LAST_MISSING = new ArrayList<>();

	/**
	 * Місто: кілька спроб розпланування, доки не стануть усі обов'язкові заклади (ратуша, заїжджий двір, казарма, шпиталь,
	 * святиня...). Лишається найкраща спроба.
	 */
	private static Layout cityLayout(Ctx c, Culture culture, RandomSource rng) {
		int base = c.taken.size();
		Layout best = null;
		List<int[]> bestTaken = null;
		List<BuildingType> bestMiss = null;
		for (int attempt = 0; attempt < 6; attempt++) {
			while (c.taken.size() > base)
				c.taken.remove(c.taken.size() - 1);
			List<BuildingType> miss = new ArrayList<>();
			Layout l = cityLayoutOnce(c, culture, rng, miss);
			if (best == null || miss.size() < bestMiss.size()) {
				best = l;
				bestMiss = miss;
				bestTaken = new ArrayList<>(c.taken);
			}
			if (miss.isEmpty())
				break;
		}
		c.taken.clear();
		c.taken.addAll(bestTaken);
		LAST_MISSING.clear();
		LAST_MISSING.addAll(bestMiss);
		if (!bestMiss.isEmpty() && c.flat == null)
			net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.warn("[olenchik city] {} {}: не стали {}", c.cx, c.cz, bestMiss);
		return best;
	}

	/** Район ряду li: 0 — головна (+), 1 — поперечна (+), 2 — головна (−), 3 — поперечна (−), 4 — ближні паралельні, 5 — решта. */
	private static int district(int li, int mainLanes) {
		return li < mainLanes ? li / 2 : li < mainLanes + 4 ? 4 : 5;
	}

	/** Розміри громадської будівлі й ділянки під неї на цьому ряді: {w, d, h, pw, pd}. */
	private static int[] pubPlot(BuildingType type, Lane l, boolean mainX, Culture culture, RandomSource rng, int spec) {
		int D = ROW_D;
		int[] size = switch (type) {
			case ELDER -> new int[] {15, 11, 8};
			case BARRACKS -> new int[] {13, 9, 8};
			case WAREHOUSE -> new int[] {11, 8, 5};
			case BATHHOUSE -> new int[] {11, 9, 4};
			case STABLE -> new int[] {13, 9, 5};
			case COURTHOUSE -> new int[] {13, 11, 18};
			case POST_OFFICE -> new int[] {9, 8, 10};
			case INN -> new int[] {15, 11, 17};
			case HOSPITAL -> new int[] {13, 9, 11};
			case LIBRARY -> new int[] {13, 11, 18};
			case CEMETERY -> new int[] {15, 13, 10};
			case MAYOR_HOUSE -> new int[] {13, 10, 18};
			case TRADING_HOUSE -> new int[] {13, 10, 16};
			case GAMEHOUSE -> new int[] {11, 9, 10};
			case THEATRE -> new int[] {13, 11, 7};
			case PARK -> new int[] {15, 13, 9};
			case CITY_WELL -> new int[] {5, 5, 5};
			case GUILD_HALL -> new int[] {13, 10, 14};
			case SHRINE -> culture.shrine == Culture.Shrine.MOSQUE ? size(type, culture, rng) : new int[] {CityCathedral.W, CityCathedral.D, 20};
			default -> size(type, culture, rng);
		};
		int w = size[0], d = size[1];
		int h = size[2] + (type == BuildingType.ELDER ? (spec == 3 ? 13 : 10) : 0);
		int pw = w + 4 + (type == BuildingType.TAVERN ? 2 : 0) + (type == BuildingType.BARRACKS || type == BuildingType.INN ? 2 : 0);
		int pd = d + 5; // собор у місті — без цвинтаря за ним
		if (l.alongX == mainX && pd <= 2 * D + 1)
			pd = pd <= D ? D : 2 * D; // на весь квартал аж до тротуару паралельної вулиці
		return new int[] {w, d, h, pw, pd};
	}

	/** Крамниці міста: кожна своя (без повторів) — щоденні потреби, ремесла й хист міста. */
	private static List<CityShops.Kind> shopList(int spec, RandomSource rng) {
		List<CityShops.Kind> k = new ArrayList<>(List.of(CityShops.Kind.BAKERY, CityShops.Kind.BUTCHER, CityShops.Kind.GREENGROCER, CityShops.Kind.GENERAL,
				CityShops.Kind.CLOTH, CityShops.Kind.POTTERY, CityShops.Kind.TAILOR, CityShops.Kind.SHOEMAKER, CityShops.Kind.APOTHECARY));
		CityShops.Kind[] favored = {CityShops.Kind.ARMORY, CityShops.Kind.GENERAL, CityShops.Kind.POTTERY, CityShops.Kind.BOOKSHOP};
		if (!k.contains(favored[spec]))
			k.add(favored[spec]);
		CityShops.Kind[] extra = {CityShops.Kind.BOOKSHOP, CityShops.Kind.JEWELER, CityShops.Kind.FISH, CityShops.Kind.COOPERY, CityShops.Kind.SADDLERY, CityShops.Kind.CARPENTRY};
		for (int i = 0; i < 6; i++) {
			CityShops.Kind e = extra[rng.nextInt(extra.length)];
			if (!k.contains(e)) {
				k.add(e);
				break;
			}
		}
		return k;
	}

	private static Layout cityLayoutOnce(Ctx c, Culture culture, RandomSource rng, List<BuildingType> missing) {
		int R = CITY_R;
		c.taken.add(new int[] {c.cx - R, c.cz - R, c.cx + R, c.cz + R});
		boolean mainX = rng.nextBoolean();
		// Квартали «спина до спини»: між двома вулицями вміщаються рівно два ряди домів глибиною D, які стоять задніми стінами
		// впритул. Вулиці різної ширини (між фасадами 2·hw − 1): головна 15, поперечна 13, паралельні 11, крайні 9 — з тротуарами,
		// на які вміщається декор (ліхтарі, лави, вози, ящики).
		int D = ROW_D, HM = 8, HC = 7, HP = 6, HO = 5;
		int OFF = HM + HP + 2 * D - 1, OFF2 = OFF + HP + HO + 2 * D - 1;
		// місто невелике: людей стільки, скільки є роботи (близько 55–65 ділянок), — мур стискається разом із кварталами
		int L = CITY_L + rng.nextInt(8), C = OFF2 + 12 + rng.nextInt(6), PL = L - CITY_PL;
		List<Lane> lanes = new ArrayList<>();
		int[] par = {crossGrade(c, mainX, OFF), crossGrade(c, mainX, -OFF), crossGrade(c, mainX, OFF2), crossGrade(c, mainX, -OFF2)};
		// Кінець кварталів уздовж головної: band[бік][напрям] — до нього доходять усі ряди (і на головній), далі —
		// провулок уздовж муру, а за ним ряд домів спиною до муру (вулиці впираються в доми, провулком — на іншу вулицю).
		int[][] band = new int[2][2];
		for (int sg = 0; sg < 2; sg++)
			for (int di = 0; di < 2; di++)
				band[sg][di] = PL - 10 - rng.nextInt(10);
		// на кожному кінці кварталу — або провулок під муром із рядом домів за ним, або вулиці просто впираються в доми
		boolean[][] alley = new boolean[2][2];
		for (int sg = 0; sg < 2; sg++)
			for (int di = 0; di < 2; di++)
				alley[sg][di] = rng.nextInt(2) == 0; // навпіл: провулок під муром чи глухий кінець вулиці
		for (int dir : new int[] {1, -1}) {
			lanes.add(new Lane(mainX, dir, 1, band[0][dir > 0 ? 0 : 1], 0, c.cy, HM));
			lanes.add(new Lane(mainX, dir, -1, band[1][dir > 0 ? 0 : 1], 0, c.cy, HM));
			lanes.add(new Lane(!mainX, dir, 1, C - rng.nextInt(14), 0, c.cy, HC));
			lanes.add(new Lane(!mainX, dir, -1, C - rng.nextInt(14), 0, c.cy, HC));
		}
		int mainLanes = lanes.size();
		int[] offs = {OFF, -OFF, OFF2, -OFF2}, hws = {HP, HP, HO, HO};
		// Ряди, що стоять спиною один до одного (і крайній ряд під муром), — однакової довжини: інакше там, де один ряд
		// довший, між його кінцем і муром лишається пустка. band[знак][напрям]: зовнішні квартали з боку +OFF і −OFF.
		// провулок уздовж муру: від кінця кварталу band + 3 до band + 9 (ширина 7), ряд домів — від band + 10 на ROW_D
		int LANE0 = 3, LANE1 = 3 + 2 * (HO - 1), WROW = LANE1 + 1;
		boolean[] extRow = new boolean[mainLanes + offs.length * 4];
		for (int k = 0; k < offs.length; k++)
			for (int dir : new int[] {1, -1}) {
				int sg = offs[k] > 0 ? 0 : 1, di = dir > 0 ? 0 : 1, out = offs[k] > 0 ? 1 : -1;
				for (int side : new int[] {1, -1}) {
					// крайній ряд (спиною до бічного муру) тягнеться за провулок до тилу ряду під муром: провулок упирається в його
					// бік, а не в мур
					boolean wallRow = k >= 2 && side == out && alley[sg][di];
					extRow[lanes.size()] = wallRow;
					lanes.add(new Lane(mainX, dir, side, wallRow ? band[sg][di] + WROW + D - 3 : band[sg][di], offs[k], par[k], hws[k]));
				}
			}
		// осі вулиць — щоб ділянки не лягли на бруківку
		int far = Math.max(L, C) + 30;
		for (boolean ax : new boolean[] {true, false}) {
			int a = (ax == mainX ? HM : HC) - 1;
			c.taken.add(ax ? new int[] {c.cx - far, c.cz - a, c.cx + far, c.cz + a} : new int[] {c.cx - a, c.cz - far, c.cx + a, c.cz + far});
		}
		for (int k = 0; k < offs.length; k++) {
			int off = offs[k], a = hws[k] - 1, sg = off > 0 ? 0 : 1, e0 = band[sg][1] + LANE0, e1 = band[sg][0] + LANE0;
			c.taken.add(mainX ? new int[] {c.cx - e0, c.cz + off - a, c.cx + e1, c.cz + off + a} : new int[] {c.cx + off - a, c.cz - e0, c.cx + off + a, c.cz + e1});
		}
		// райони: смуги вулиць 0–1 — центр, 2–3 — ремісничий квартал, 4–5 — торгово-транспортний (до брами), 6–7 — храм і
		// цвинтар зі шпиталем, паралельні 8–11 — адміністративно-військовий, 12–15 — житловий з криницями й садом.
		// Кожне місто ще й має свій хист: ковальство, торгівлю, гончарство чи владу.
		int spec = rng.nextInt(4); // 0 ковалі, 1 купці, 2 гончарі, 3 адміністративне
		CityShops.Kind[][] pools = {
				{CityShops.Kind.BOOKSHOP, CityShops.Kind.JEWELER, CityShops.Kind.CLOTH, CityShops.Kind.TAILOR, CityShops.Kind.APOTHECARY, CityShops.Kind.GENERAL, CityShops.Kind.BAKERY},
				{CityShops.Kind.POTTERY, CityShops.Kind.CARPENTRY, CityShops.Kind.COOPERY, CityShops.Kind.SHOEMAKER, CityShops.Kind.SADDLERY, CityShops.Kind.BAKERY, CityShops.Kind.ARMORY},
				{CityShops.Kind.GENERAL, CityShops.Kind.SADDLERY, CityShops.Kind.BUTCHER, CityShops.Kind.FISH, CityShops.Kind.COOPERY},
				{CityShops.Kind.APOTHECARY, CityShops.Kind.GREENGROCER, CityShops.Kind.BAKERY, CityShops.Kind.BOOKSHOP},
				{CityShops.Kind.ARMORY, CityShops.Kind.SHOEMAKER, CityShops.Kind.TAILOR, CityShops.Kind.GENERAL},
				{CityShops.Kind.BAKERY, CityShops.Kind.BUTCHER, CityShops.Kind.GREENGROCER, CityShops.Kind.FISH, CityShops.Kind.GENERAL, CityShops.Kind.CLOTH}};
		List<CityShops.Kind> want = shopList(spec, rng);
		int[] cursor = new int[lanes.size()], seg = new int[lanes.size()], len = new int[lanes.size()], last = new int[lanes.size()];
		boolean[] done = new boolean[lanes.size()], fill = new boolean[lanes.size()];
		int[][] box = new int[lanes.size()][];
		List<Planned> plots = new ArrayList<>();
		for (int i = 0; i < cursor.length; i++) {
			cursor[i] = i < mainLanes ? R + 1 : 3; // паралельні ряди — одразу від бруківки поперечної вулиці
			len[i] = lanes.get(i).length;
		}
		// Спершу — обов'язкові заклади (вони важливіші за житло): кожен шукає місце у своєму районі, тоді на будь-якому ряді.
		// Ряди домів потім обходять їх самі.
		// Влада — першою й біля майдану (від початку ряду, у своєму районі). Решта закладів — у випадковому місці
		// випадкового ряду (і під муром теж): житло й крамниці тоді стоять і на центральних вулицях, поміж закладами.
		List<int[]> pubRects = new ArrayList<>();
		// частина закладів (бібліотека, торговий дім, лазня...) — у ряду під муром, за провулком: там ряд глибшає, а мур
		// обходить будівлю. Скільки — випадково, не більше, ніж провулків.
		List<BuildingType> wallPubs = new ArrayList<>();
		int alleys = 0;
		for (boolean[] al : alley)
			for (boolean a : al)
				alleys += a ? 1 : 0;
		int wantWall = Math.min(alleys, rng.nextInt(4));
		List<BuildingType> pool = new ArrayList<>();
		for (BuildingType t : MUST)
			if (!civic(t) && !optional(t))
				pool.add(t);
		while (wallPubs.size() < wantWall && !pool.isEmpty())
			wallPubs.add(pool.remove(rng.nextInt(pool.size())));
		Integer[] order = new Integer[MUST.length];
		for (int j = 0; j < order.length; j++)
			order[j] = j;
		java.util.Arrays.sort(order, (a, b2) -> Boolean.compare(!civic(MUST[a]), !civic(MUST[b2])));
		for (int j : order) {
			BuildingType type = MUST[j];
			if (wallPubs.contains(type))
				continue;
			boolean civ = civic(type);
			Planned got = null;
			int gotLi = -1;
			List<Integer> pick = new ArrayList<>();
			for (int li = 0; li < lanes.size(); li++)
				pick.add(li);
			if (!civ)
				for (int i = pick.size() - 1; i > 0; i--)
					java.util.Collections.swap(pick, i, rng.nextInt(i + 1));
			for (int round = 0; round < 2 && got == null; round++)
				for (int li : pick) {
					if (got != null)
						break;
					if (civ && (district(li, mainLanes) == MUST_DISTRICT[j]) != (round == 0))
						continue;
					Lane l = lanes.get(li);
					int[] z = pubPlot(type, l, mainX, culture, rng, spec);
					int span = len[li] + 3 - z[3] - cursor[li];
					if (span < 0)
						continue;
					// випадковий зсув уздовж ряду, далі — по колу; не впритул до майдану (там — влада) і не поряд з іншим
					// закладом (між ними — житло й крамниці), а як інакше не влазить — то вже будь-де
					int t0 = civ ? 0 : rng.nextInt(span + 1);
					// перший обхід усіх рядів — лише місця, далекі від інших закладів; другий — будь-які
					for (int strict = civ || round == 1 ? 0 : 1, once = 0; once < 1; once++)
						for (int k = 0; k <= span && got == null; k++) {
							int t = cursor[li] + (civ ? k : (t0 + k) % (span + 1));
							if (strict == 1 && li < mainLanes && t < R + 9)
								continue;
							got = tryPlot(c, culture, l, t, type, z[0], z[1], z[2], z[3], z[4], false, false, 0);
							if (got != null && strict == 1) {
								int[] r = c.taken.get(c.taken.size() - 1);
								for (int[] q : pubRects)
									if (r[0] <= q[2] + 6 && r[2] >= q[0] - 6 && r[1] <= q[3] + 6 && r[3] >= q[1] - 6) {
										c.taken.remove(c.taken.size() - 1);
										got = null;
										break;
									}
							}
						}
					gotLi = li;
				}
			if (got == null) {
				if (!optional(type))
					missing.add(type);
				continue;
			}
			plots.add(got);
			int[] r = c.taken.get(c.taken.size() - 1);
			pubRects.add(r);
			box[gotLi] = box[gotLi] == null ? r.clone() : new int[] {Math.min(box[gotLi][0], r[0]), Math.min(box[gotLi][1], r[1]), Math.max(box[gotLi][2], r[2]), Math.max(box[gotLi][3], r[3])};
		}
		for (int pass = 0; pass < 2; pass++) {
		if (pass == 1)
			// Другий прохід: обидва боки вулиці мають закінчуватись разом. Коротший бік дотягуємо рядовими домами до кінця
			// довшого — інакше між кінцем ряду й муром лишається пустка.
			for (int a = 0; a + 1 < lanes.size(); a += 2) {
				if (a + 1 < extRow.length && (extRow[a] || extRow[a + 1]))
					continue; // ряд під бічним муром довший за сусіда навмисно
				int end = Math.max(last[a], last[a + 1]);
				for (int x = a; x <= a + 1; x++)
					if (last[x] > 0 && last[x] < end - 4) {
						cursor[x] = last[x];
						len[x] = end - 3;
						done[x] = false;
						fill[x] = true;
					}
			}
		boolean any = true;
		while (any) {
			any = false;
			for (int li = 0; li < lanes.size(); li++) {
				if (done[li])
					continue;
				any = true;
				Lane l = lanes.get(li);
				boolean main = li < mainLanes;
				int roll = rng.nextInt(100);
				int district = district(li, mainLanes);
				BuildingType type = rng.nextInt(100) < (want.isEmpty() ? 0 : main ? 75 : 40) ? BuildingType.SHOP : BuildingType.TOWNHOUSE;
				int shopKind = -1;
				if (type == BuildingType.SHOP) {
					// крамниця свого кварталу (якщо такої ще нема), інакше — перша з тих, яких місту ще бракує
					CityShops.Kind pick = want.get(0);
					for (CityShops.Kind k : pools[district])
						if (want.contains(k)) {
							pick = k;
							break;
						}
					shopKind = pick.ordinal();
				}
				boolean row = CityHouses.row(type);
				int w, d, h, pw, pd;
				if (row) {
					// на головній — широкі багаті кам'яниці, на бічних — вузькі міщанські й ремісничі доми
					w = switch (l.cls()) {
						case 0 -> 9 + rng.nextInt(5);
						case 1 -> 7 + rng.nextInt(5);
						default -> 5 + rng.nextInt(5);
					};
					d = D; // без заднього двору: дім стоїть спиною до дому з сусідньої вулиці
					// у міських рядах h — код дому: вид крамниці, клас вулиці (а відкриті боки допише cityExposure)
					h = (shopKind >= 0 ? shopKind + 1 : 0) | l.cls() << CityHouses.CLS_SHIFT;
					pw = w;
					pd = D;
				} else {
					int[] z = pubPlot(type, l, mainX, culture, rng, spec);
					w = z[0];
					d = z[1];
					h = z[2];
					pw = z[3];
					pd = z[4];
				}
				int t = cursor[li];
				if (row && t + pw - 1 > len[li] + 2 && len[li] + 3 - t >= 5)
					w = pw = len[li] + 3 - t; // останній дім ряду — вужчий, аби ряд дійшов до кінця кварталу без щілини
				int rest = len[li] + 3 - (t + pw);
				if (row && rest > 0 && rest < 5)
					w = pw = pw + rest; // до кінця ряду лишається менше за дім — цей дім ширший, щоб не було щілини до муру
				if (t + pw - 1 > len[li] + 2) {
					done[li] = true;
					continue;
				}
				Planned p = tryPlot(c, culture, l, t, type, w, d, h, pw, pd, false, false, 0);
				// широкий дім не ліг (сусід, схил) — пробуємо вужчий на тому ж місці, щоб не лишати щілин між домами
				for (int ww = w - 1; p == null && row && ww >= 5; ww--) {
					p = tryPlot(c, culture, l, t, type, ww, d, h, ww, pd, false, false, 0);
					if (p != null)
						w = pw = ww;
				}
				if (p == null) {
					cursor[li] += 1;
					seg[li] = 0; // ряд урвався — далі новий
					continue;
				}
				if (shopKind >= 0)
					want.remove(CityShops.Kind.values()[shopKind]);
				plots.add(p);
				last[li] = t + pw;
				int[] r = c.taken.get(c.taken.size() - 1);
				box[li] = box[li] == null ? r.clone() : new int[] {Math.min(box[li][0], r[0]), Math.min(box[li][1], r[1]), Math.max(box[li][2], r[2]), Math.max(box[li][3], r[3])};
				if (!row) {
					cursor[li] = t + pw;
					seg[li] = 0;
				} else {
					if (seg[li] == 0)
						seg[li] = 5 + rng.nextInt(5);
					cursor[li] = t + pw;
					--seg[li]; // ряди йдуть суцільно: провулків між домами нема, лише вулиці
				}
			}
		}
		}
		// обрис міста: квартали з відступом під мур, майдан і вулиці
		List<int[]> rects = new ArrayList<>();
		// Мур — упритул до задніх і бічних стін крайніх домів: обрис складається з самих ділянок (з тротуаром), розширених
		// на товщину муру (3), тож між муром і домами нема ні смуги, ні пустки.
		int PAD = 3;
		rects.add(new int[] {c.cx - R - 4, c.cz - R - 4, c.cx + R + 4, c.cz + R + 4});
		for (Planned p : plots) {
			int[] pr = plotRect(p);
			rects.add(new int[] {pr[0] - PAD, pr[1] - PAD, pr[2] + PAD, pr[3] + PAD});
		}
		// головна й поперечна вулиці — до кінця своїх кварталів
		for (int li = 0; li < mainLanes; li += 2) {
			Lane l = lanes.get(li);
			int ext = R + 4;
			for (int j = li; j <= li + 1; j++)
				if (box[j] != null)
					ext = Math.max(ext, l.alongX ? (l.dir > 0 ? box[j][2] - c.cx : c.cx - box[j][0]) : (l.dir > 0 ? box[j][3] - c.cz : c.cz - box[j][1]));
			int hl = l.hw + 4;
			rects.add(l.alongX ? new int[] {Math.min(c.cx, c.cx + l.dir * ext), c.cz - hl, Math.max(c.cx, c.cx + l.dir * ext), c.cz + hl}
					: new int[] {c.cx - hl, Math.min(c.cz, c.cz + l.dir * ext), c.cx + hl, Math.max(c.cz, c.cz + l.dir * ext)});
		}
		List<int[]> roads = new ArrayList<>();
		// паралельні вулиці — лише вздовж своїх домів (і завжди до поперечної)
		for (int k = 0; k < offs.length; k++) {
			int off = offs[k], lo = -2, hi = 2, a = hws[k] - 1;
			boolean anyPlot = false;
			for (int li = mainLanes + 4 * k; li < mainLanes + 4 * k + 4; li++)
				if (box[li] != null && !extRow[li]) {
					anyPlot = true;
					lo = Math.min(lo, (mainX ? box[li][0] - c.cx : box[li][1] - c.cz) - 2);
					hi = Math.max(hi, (mainX ? box[li][2] - c.cx : box[li][3] - c.cz) + 2);
				}
			if (!anyPlot)
				continue;
			int sg = off > 0 ? 0 : 1;
			if (alley[sg][1])
				lo = Math.min(lo, -(band[sg][1] + LANE0)); // до провулка під муром
			if (alley[sg][0])
				hi = Math.max(hi, band[sg][0] + LANE0);
			int[] rect = mainX ? new int[] {c.cx + lo, c.cz + off - a, c.cx + hi, c.cz + off + a} : new int[] {c.cx + off - a, c.cz + lo, c.cx + off + a, c.cz + hi};
			roads.add(new int[] {rect[0], rect[1], rect[2], rect[3], par[k]});
			rects.add(new int[] {rect[0] - PAD, rect[1] - PAD, rect[2] + PAD, rect[3] + PAD});
			// без провулка — глухий кінець вулиці: дім упоперек, фасадом до вулиці, вулиця веде до нього
			for (int end = -1; end <= 1; end += 2) {
				if (alley[sg][end > 0 ? 0 : 1])
					continue;
				Planned tp = terminal(c, mainX, off, a, end < 0 ? lo : hi, end, par[k], lanes.get(mainLanes + 4 * k).cls());
				if (tp == null)
					continue;
				plots.add(tp);
				int[] pr = plotRect(tp);
				rects.add(new int[] {pr[0] - PAD, pr[1] - PAD, pr[2] + PAD, pr[3] + PAD});
			}
		}
		// провулки вздовж муру на кінцях кварталів і ряди домів за ними, спиною до муру; головна йде крізь ряд до брами
		int latOut = OFF2 + HO - 1;
		for (int di = 0; di < 2; di++)
			for (int sg = 0; sg < 2; sg++) {
				if (!alley[sg][di])
					continue;
				int dir = di == 0 ? 1 : -1, sgn = sg == 0 ? 1 : -1, E = band[sg][di];
				int laneC = dir * (E + (LANE0 + LANE1) / 2), laneY = gateGrade(c, mainX, laneC);
				int a0 = Math.min(dir * (E + LANE0), dir * (E + LANE1)), a1 = Math.max(dir * (E + LANE0), dir * (E + LANE1));
				int b0 = sgn > 0 ? 0 : -latOut, b1 = sgn > 0 ? latOut : 0;
				int[] rect = mainX ? new int[] {c.cx + a0, c.cz + b0, c.cx + a1, c.cz + b1} : new int[] {c.cx + b0, c.cz + a0, c.cx + b1, c.cz + a1};
				roads.add(new int[] {rect[0], rect[1], rect[2], rect[3], laneY});
				rects.add(new int[] {rect[0] - PAD, rect[1] - PAD, rect[2] + PAD, rect[3] + PAD});
				int facade = (mainX ? c.cx : c.cz) + dir * (E + WROW), base = mainX ? c.cz : c.cx;
				int lineA = (mainX ? c.cx : c.cz) + laneC;
				BuildingType wp = wallPubs.isEmpty() ? null : wallPubs.remove(0);
				int[] wz = wp == null ? null : pubPlot(wp, lanes.get(2), mainX, culture, rng, spec);
				int wpAt = wp == null ? Integer.MAX_VALUE : HM + rng.nextInt(Math.max(1, latOut - HM - wz[3] - 4));
				for (int lat = HM; lat <= latOut;) {
					if (wp != null && lat >= wpAt && latOut - (lat + wz[3] - 1) >= 0) {
						// заклад у ряду під муром: ширший і глибший за міщанський дім
						int l0 = base + (sgn > 0 ? lat : -(lat + wz[3] - 1)), l1 = l0 + wz[3] - 1, lc = (l0 + l1) / 2;
						int y = StreetGrade.height(lc, base, laneY, StreetGrade.CITY_FLAT, s -> mainX ? c.surface(lineA, s) : c.surface(s, lineA));
						Planned p = wallPlot(c, mainX, l0, l1, facade, dir, y, wp, wz[0], wz[1], wz[2], wz[4]);
						if (p != null) {
							plots.add(p);
							int[] pr = plotRect(p);
							rects.add(new int[] {pr[0] - PAD, pr[1] - PAD, pr[2] + PAD, pr[3] + PAD});
							lat += wz[3];
							wp = null;
							continue;
						}
						wpAt = lat + 3; // не ліг (вода, сусід) — трохи далі
					}
					int w = 5 + rng.nextInt(5);
					if (wp != null && lat < wpAt && lat + w > wpAt && wpAt - lat >= 5)
						w = wpAt - lat; // дім до самого закладу, без щілини
					if (latOut - (lat + w - 1) < 5)
						w = latOut - lat + 1;
					int l0 = base + (sgn > 0 ? lat : -(lat + w - 1)), l1 = l0 + w - 1, lc = (l0 + l1) / 2;
					int y = StreetGrade.height(lc, base, laneY, StreetGrade.CITY_FLAT, s -> mainX ? c.surface(lineA, s) : c.surface(s, lineA));
					Planned p = wallHouse(c, mainX, l0, l1, facade, dir, y, Buildings.streetClass(2 * HO - 1));
					if (p != null) {
						plots.add(p);
						int[] pr = plotRect(p);
						rects.add(new int[] {pr[0] - PAD, pr[1] - PAD, pr[2] + PAD, pr[3] + PAD});
					}
					lat += w;
				}
				if (wp != null)
					wallPubs.add(wp);
			}
		// заклади, що не лягли під мур (на тому боці глухий кінець чи вода), — у звичайних рядах, як інші
		for (BuildingType wp : wallPubs) {
			Planned got = null;
			for (int li = 0; li < lanes.size() && got == null; li++) {
				int[] z = pubPlot(wp, lanes.get(li), mainX, culture, rng, spec);
				for (int t = R + 1; t + z[3] - 1 <= lanes.get(li).length + 2 && got == null; t++)
					got = tryPlot(c, culture, lanes.get(li), t, wp, z[0], z[1], z[2], z[3], z[4], false, false, 0);
			}
			if (got != null)
				plots.add(got);
			else
				missing.add(wp);
		}
		cityExposure(plots);
		int[] flat = new int[rects.size() * 4];
		for (int i = 0; i < rects.size(); i++)
			System.arraycopy(rects.get(i), 0, flat, i * 4, 4);
		CityWall wall = CityWall.of(c.cx, c.cz, flat);
		int W = 0;
		for (int g : wall.gate)
			W = Math.max(W, g);
		// головна й поперечна — крізь брами і далі до кінця шляху (до W + 6 з кожного боку: там починаються шляхи до сіл)
		// у мурах — на всю ширину між фасадами, у брамі й за нею — шлях на п'ять блоків
		for (int i = 0; i < mainLanes; i += 2) {
			Lane l = lanes.get(i);
			int gs = l.alongX ? (l.dir > 0 ? 0 : 1) : (l.dir > 0 ? 2 : 3);
			int a = R + 1, b = W + 6, in = Math.max(a, wall.gate[gs] - 5), hw = l.hw - 1;
			int[][] rs = {l.alongX ? new int[] {c.cx + l.dir * a, c.cz - hw, c.cx + l.dir * in, c.cz + hw} : new int[] {c.cx - hw, c.cz + l.dir * a, c.cx + hw, c.cz + l.dir * in},
					l.alongX ? new int[] {c.cx + l.dir * a, c.cz - 2, c.cx + l.dir * b, c.cz + 2} : new int[] {c.cx - 2, c.cz + l.dir * a, c.cx + 2, c.cz + l.dir * b}};
			for (int[] rect : rs)
				roads.add(0, new int[] {Math.min(rect[0], rect[2]), Math.min(rect[1], rect[3]), Math.max(rect[0], rect[2]), Math.max(rect[1], rect[3])});
		}
		// ділянки, що налазять одна на одну (дім «впечатаний» у кут сусіднього, зламаний фасад), — лишаємо першу (важливіші
		// заклади ставляться раніше), решту відкидаємо; дотик стіна до стіни — не налазіння
		java.util.List<int[]> kept = new java.util.ArrayList<>();
		for (java.util.Iterator<Planned> it = plots.iterator(); it.hasNext();) {
			Planned p = it.next();
			int[] pr = plotRect(p);
			boolean hit = false;
			for (int[] q : kept)
				hit |= Math.min(pr[2], q[2]) - Math.max(pr[0], q[0]) >= 1 && Math.min(pr[3], q[3]) - Math.max(pr[1], q[1]) >= 1; // спільний ряд (спільна стіна) — не налазіння
			if (hit && !p.reserved)
				it.remove();
			else
				kept.add(pr);
		}
		int[] g = wall.gate;
		int[] gates = {gateGrade(c, true, g[0] + 1), gateGrade(c, true, -g[1] - 1), gateGrade(c, false, g[2] + 1), gateGrade(c, false, -g[3] - 1)};
		if (c.flat == null)
			net.mcreator.mythologyolenchik.MythologyOlenchikMod.LOGGER.info("[olenchik city] {} {}: {} ділянок, мур {}×{}, брами {}/{}/{}/{}", c.cx, c.cz, plots.size(), wall.sx, wall.sz, g[0], g[1], g[2], g[3]);
		// для доріг між поселеннями: кінці вулиць — за брамами (mainLen + RESERVE_ROAD = W + 5)
		return new Layout(plots, roads, mainX, W + 5 - RESERVE_ROAD, W + 5, W, gates, flat);
	}

	/**
	 * Відкриті стіни міських домів: як високо сусід закриває лівий бік, правий бік і тил (у блоках над підлогою цього дому).
	 * Що вище — видно з вулиці, і там дім має вікна, пояси й кути, як на фасаді; спільну з сусідом стіну лишаємо глухою.
	 */
	/**
	 * Дім у торці вулиці: стоїть упоперек за її кінцем (ширина — як вулиця), фасадом до неї. along — кінець вулиці
	 * (відносно центру), end — бік (+1 — у бік більших координат), off — зсув осі вулиці, a — пів ширини без осі.
	 */
	/** Дім ряду під муром: поперек ряду від l0 до l1, лінія фасаду axis, end — бік (фасадом назад, до центру). */
	private static Planned wallHouse(Ctx c, boolean mainX, int l0, int l1, int axis, int end, int y, int cls) {
		return wallPlot(c, mainX, l0, l1, axis, end, y, BuildingType.TOWNHOUSE, l1 - l0 + 1, ROW_D, cls << CityHouses.CLS_SHIFT, ROW_D);
	}

	/** Ділянка в ряду під муром: фасадом до провулка, глибиною pd до муру (дім чи заклад). */
	private static Planned wallPlot(Ctx c, boolean mainX, int l0, int l1, int axis, int end, int y, BuildingType type, int bw, int bd, int bh, int pd) {
		int w = l1 - l0 + 1;
		Direction facing;
		BlockPos origin;
		if (mainX) {
			facing = end > 0 ? Direction.WEST : Direction.EAST;
			origin = end > 0 ? new BlockPos(axis, y, l1) : new BlockPos(axis, y, l0);
		} else {
			facing = end > 0 ? Direction.NORTH : Direction.SOUTH;
			origin = end > 0 ? new BlockPos(l0, y, axis) : new BlockPos(l1, y, axis);
		}
		Planned p = new Planned(type, origin, facing, bw, bd, bh, w, pd, false, false, false);
		BlockPos q0 = Builder.toWorld(origin, facing, 0, 0, -1), q1 = Builder.toWorld(origin, facing, w - 1, 0, pd - 1);
		int x0 = Math.min(q0.getX(), q1.getX()), z0 = Math.min(q0.getZ(), q1.getZ()), x1 = Math.max(q0.getX(), q1.getX()), z1 = Math.max(q0.getZ(), q1.getZ());
		for (int[] tk : c.taken)
			if (x0 <= tk[2] && x1 >= tk[0] && z0 <= tk[3] && z1 >= tk[1])
				return null;
		for (int[] pt : new int[][] {{x0, z0}, {x1, z1}, {(x0 + x1) / 2, (z0 + z1) / 2}})
			if (c.water(pt[0], pt[1]) && c.surface(pt[0], pt[1]) - c.floor(pt[0], pt[1]) > 4)
				return null;
		c.taken.add(new int[] {x0, z0, x1, z1});
		return p;
	}

	private static Planned terminal(Ctx c, boolean mainX, int off, int a, int along, int end, int floor, int cls) {
		int w = 2 * a + 1, axis = (mainX ? c.cx : c.cz) + along + end; // лінія фасаду — одразу за кінцем вулиці
		int lat = (mainX ? c.cz : c.cx) + off, l0 = lat - a, l1 = lat + a;
		int y = StreetGrade.height(axis - end, mainX ? c.cx : c.cz, floor, StreetGrade.CITY_FLAT, sample -> mainX ? c.surface(sample, lat) : c.surface(lat, sample));
		Direction facing;
		BlockPos origin;
		if (mainX) {
			facing = end > 0 ? Direction.WEST : Direction.EAST;
			origin = end > 0 ? new BlockPos(axis, y, l1) : new BlockPos(axis, y, l0);
		} else {
			facing = end > 0 ? Direction.NORTH : Direction.SOUTH;
			origin = end > 0 ? new BlockPos(l0, y, axis) : new BlockPos(l1, y, axis);
		}
		Planned p = new Planned(BuildingType.TOWNHOUSE, origin, facing, w, ROW_D, cls << CityHouses.CLS_SHIFT, w, ROW_D, false, false, false);
		// без тротуарного ряду (він на вулиці): лише сам дім
		BlockPos q0 = Builder.toWorld(origin, facing, 0, 0, 0), q1 = Builder.toWorld(origin, facing, w - 1, 0, ROW_D - 1);
		int x0 = Math.min(q0.getX(), q1.getX()), z0 = Math.min(q0.getZ(), q1.getZ()), x1 = Math.max(q0.getX(), q1.getX()), z1 = Math.max(q0.getZ(), q1.getZ());
		// зайнято іншим домом? (запас під саму цю вулицю на всю її можливу довжину — не перешкода: далі кінця вулиці нема)
		for (int[] tk : c.taken) {
			boolean ownStreet = mainX ? tk[1] == l0 && tk[3] == l1 : tk[0] == l0 && tk[2] == l1;
			if (!ownStreet && x0 <= tk[2] && x1 >= tk[0] && z0 <= tk[3] && z1 >= tk[1])
				return null;
		}
		for (int[] pt : new int[][] {{x0, z0}, {x1, z1}, {(x0 + x1) / 2, (z0 + z1) / 2}})
			if (c.water(pt[0], pt[1]) && c.surface(pt[0], pt[1]) - c.floor(pt[0], pt[1]) > 4)
				return null;
		c.taken.add(new int[] {x0, z0, x1, z1});
		return p;
	}

	private static void cityExposure(List<Planned> plots) {
		int n = plots.size();
		int[][] foot = new int[n][];
		for (int i = 0; i < n; i++) {
			Planned p = plots.get(i);
			BlockPos a = Builder.toWorld(p.origin, p.facing, 0, 0, 0), b = Builder.toWorld(p.origin, p.facing, p.pw - 1, 0, p.pd - 1);
			foot[i] = new int[] {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())};
		}
		for (int i = 0; i < n; i++) {
			Planned p = plots.get(i);
			if (!CityHouses.row(p.type))
				continue;
			int[][][] probes = {{{-1, 1}, {-1, p.d - 2}}, {{p.w, 1}, {p.w, p.d - 2}}, {{1, p.d}, {p.w / 2, p.d}, {p.w - 2, p.d}}};
			int code = p.h & ((1 << CityHouses.EXPO_SHIFT) - 1) | p.h & (3 << CityHouses.CLS_SHIFT);
			for (int side = 0; side < 3; side++) {
				int cover = 63;
				for (int[] pr : probes[side]) {
					BlockPos q = Builder.toWorld(p.origin, p.facing, pr[0], 0, pr[1]);
					int c = 0;
					for (int j = 0; j < n; j++)
						if (j != i && q.getX() >= foot[j][0] && q.getX() <= foot[j][2] && q.getZ() >= foot[j][1] && q.getZ() <= foot[j][3]) {
							Planned o = plots.get(j);
							c = CityHouses.row(o.type) ? Math.max(1, o.origin.getY() + CityHouses.cover(o.origin, o.w, o.h) - p.origin.getY()) : 1; // громадська будівля — вікна, але без виступів
							break;
						}
					cover = Math.min(cover, c);
				}
				code |= Math.max(0, Math.min(63, cover)) << CityHouses.EXPO_SHIFT + 6 * side;
			}
			plots.set(i, new Planned(p.type, p.origin, p.facing, p.w, p.d, code, p.pw, p.pd, p.garden, p.fenced, p.reserved));
		}
	}

	private static boolean millCulture(Culture c) {
		return c != Culture.TATAR;
	}

	/** {ширина, глибина, висота стін}. */
	static int[] size(BuildingType t, Culture c, RandomSource rng) {
		return switch (t) {
			case HOUSE -> rng.nextBoolean() ? new int[] {11, 6, 3} : new int[] {12, 7, 3};
			case RICH_HOUSE -> new int[] {14, 7, 4};
			case ELDER -> new int[] {13, 7, 4};
			case PUSTKA -> new int[] {10, 6, 3};
			case TAVERN -> new int[] {13, 8, 4};
			case SMITHY -> new int[] {8, 7, 4};
			case MILL -> new int[] {13, 11, 10};
			case BARN -> new int[] {9, 7, 4};
			case SHRINE -> {
				int[] s = Buildings.shrineSize(c);
				yield new int[] {s[0], s[1], 8};
			}
			default -> new int[] {5, 5, 3};
		};
	}

	private static Planned tryPlot(Ctx c, Culture culture, Lane l, int t, BuildingType type, int w, int d, int h, int pw, int pd, boolean garden, boolean fenced) {
		return tryPlot(c, culture, l, t, type, w, d, h, pw, pd, garden, fenced, 1);
	}

	private static Planned tryPlot(Ctx c, Culture culture, Lane l, int t, BuildingType type, int w, int d, int h, int pw, int pd, boolean garden, boolean fenced, int gap) {
		int a = l.dir > 0 ? t : -(t + pw - 1);
		// прямокутник ділянки у світі
		int s0 = l.side > 0 ? l.hw : -(pd + l.hw - 1), s1 = l.side > 0 ? pd + l.hw - 1 : -l.hw;
		int lx = c.cx + (l.alongX ? 0 : l.off), lz = c.cz + (l.alongX ? l.off : 0); // вісь цієї вулиці
		int x0, z0, x1, z1;
		if (l.alongX) {
			x0 = c.cx + a;
			x1 = c.cx + a + pw - 1;
			z0 = lz + s0;
			z1 = lz + s1;
		} else {
			z0 = c.cz + a;
			z1 = c.cz + a + pw - 1;
			x0 = lx + s0;
			x1 = lx + s1;
		}
		if (!c.free(x0, z0, x1, z1, gap)) {
			if (c.flat != null && !CityHouses.row(type))
				for (int[] tk : c.taken)
					if (x0 <= tk[2] + gap && x1 >= tk[0] - gap && z0 <= tk[3] + gap && z1 >= tk[1] - gap) {
						OFFLINE_MISS.merge(type.title + " t=" + t + " plot " + x0 + "," + z0 + ".." + x1 + "," + z1 + " vs " + java.util.Arrays.toString(tk), 1, Integer::sum);
						break;
					}
			return null;
		}
		// земля: медіана 9 точок, без води, не надто крута
		boolean city = gap == 0; // у місті землю під рядом однаково зрівнюємо — схил не причина рвати ряд
		int[] hs = new int[9];
		int k = 0;
		for (int i = 0; i < 3; i++)
			for (int j = 0; j < 3; j++) {
				int x = x0 + (x1 - x0) * i / 2, z = z0 + (z1 - z0) * j / 2;
				if (c.water(x, z)) {
					// у мурах мілку воду (затоку, край ставка) засипають під дім: інакше ряд рвався, а мур заходив углиб міста
					if (!city || c.surface(x, z) - c.floor(x, z) > 4)
						return null;
					hs[k++] = c.surface(x, z) + 1;
					continue;
				}
				hs[k++] = c.floor(x, z);
			}
		java.util.Arrays.sort(hs);
		if (hs[8] - hs[0] > 6 && !city)
			return null;
		int y = hs[4];
		if (Math.abs(y - l.floor) > 12 && !city)
			return null;
		Direction facing;
		BlockPos origin;
		if (l.alongX) {
			if (l.side > 0) {
				facing = Direction.NORTH;
				origin = new BlockPos(c.cx + a, y, lz + l.hw);
			} else {
				facing = Direction.SOUTH;
				origin = new BlockPos(c.cx + a + pw - 1, y, lz - l.hw);
			}
		} else {
			if (l.side > 0) {
				facing = Direction.WEST;
				origin = new BlockPos(lx + l.hw, y, c.cz + a + pw - 1);
			} else {
				facing = Direction.EAST;
				origin = new BlockPos(lx - l.hw, y, c.cz + a);
			}
		}
		// Хвіртка й вулиця мають один рівень. Незалежна медіана двору давала уступ навіть після згладжування дороги.
		BlockPos gate=Builder.toWorld(origin,facing,Buildings.hx(type,d,pd)+Buildings.doorX(type,culture,w),0,0);
		int gateFloor=StreetGrade.height(l.alongX?gate.getX():gate.getZ(),l.alongX?c.cx:c.cz,l.floor,city?StreetGrade.CITY_FLAT:squareR(gap==0)+2,
				sample->l.alongX?c.surface(sample,lz):c.surface(lx,sample)); // як і вулиця — по поверхні води, не по дну
		// Двір — за власною землею ділянки, а не за віссю вулиці: на косогорі вулиця йде серединою схилу, і двір на її рівні
		// з горішнього боку опинявся в ямі з уступами по боках. Тепер двір до двох блоків вищий за хвіртку (до вулиці —
		// пологий укіс), а де задня частина ділянки здіймається над двором більш як на чотири блоки — хати там не ставимо.
		// у місті поріг — урівень із вулицею (двері не висять над тротуаром), у селі двір до двох блоків вищий за хвіртку
		int yard=city?gateFloor:gateFloor+Math.max(0,Math.min(2,y-gateFloor-1));
		if(hs[8]-yard>4&&!city)
			return null;
		origin=new BlockPos(origin.getX(),yard,origin.getZ());
		c.taken.add(new int[] {x0, z0, x1, z1});
		if (type == BuildingType.MILL && waterMill(c, origin, facing, pw))
			h = 7;
		else if (type == BuildingType.MILL)
			h = switch (Math.floorMod(origin.asLong(), 3)) { case 1 -> 11; case 2 -> 12; default -> 10; };
		return new Planned(type, origin, facing, w, d, h, pw, pd, garden, fenced, false);
	}

	/** Будівля на сухому березі, лише колесо за краєм ділянки — у справжній воді. */
	private static boolean waterMill(Ctx c, BlockPos origin, Direction facing, int pw) {
		for (int x = 2; x <= 14; x++)
			for (int z : new int[] {4, 7, 10}) {
				BlockPos p = Builder.toWorld(origin, facing, x, 0, z);
				if (c.water(p.getX(), p.getZ()))
					return false;
			}
		for (int x = pw; x <= pw + 1; x++)
			for (int z = 5; z <= 9; z++) {
				BlockPos p = Builder.toWorld(origin, facing, x, 0, z);
				int floor = c.floor(p.getX(), p.getZ());
				int surface = c.surface(p.getX(), p.getZ());
				if (surface <= floor || surface < origin.getY() - 1 || surface > origin.getY() || surface - floor < 2)
					return false;
			}
		return true;
	}

	private static void emit(StructurePiecesBuilder b, Ctx c, Culture culture, long seed, Layout layout) {
		int R = squareR(layout.wall > 0);
		List<SettlementData.Building> list = new ArrayList<>();
		int radius = R + 8;
		BlockPos sqOrigin = new BlockPos(c.cx - R, c.cy, c.cz - R);
		list.add(new SettlementData.Building(BuildingType.SQUARE, new BlockPos(c.cx, c.cy + 1, c.cz - 4), Direction.NORTH,
				new BoundingBox(c.cx - R, c.cy - 2, c.cz - R, c.cx + R, c.cy + 8, c.cz + R)));
		for (Planned p : layout.plots) {
			boolean rowHouse = CityHouses.row(p.type);
			int dx = rowHouse ? CityHouses.doorX(p.origin, p.w, p.h) : Buildings.hx(p.type,p.d,p.pd) + Buildings.doorX(p.type, culture, p.w);
			BlockPos door = Builder.toWorld(p.origin, p.facing, dx, 1, rowHouse ? CityHouses.geo(p.origin, p.w, p.h).front() : Buildings.hz(p.type,p.d,p.pd));
			if (p.type == BuildingType.MILL)
				door = p.w >= 13 && p.h == 7 ? Builder.toWorld(p.origin, p.facing, 6, 1, 4)
						: Builder.toWorld(p.origin, p.facing, 2 + 3, p.w >= 13 ? 4 : 1, 2 + (p.w >= 13 ? 5 : 2));
			int top = CityHouses.row(p.type) ? CityHouses.top(p.origin, p.w, p.h) : p.h; // у міських домах h — вид крамниці
			BoundingBox box = BoundingBox.fromCorners(Builder.toWorld(p.origin, p.facing, 0, -1, 0), Builder.toWorld(p.origin, p.facing, p.type == BuildingType.MILL && p.h == 7 ? p.pw + 1 : p.pw - 1, top + 12, p.pd - 1));
			list.add(new SettlementData.Building(p.type, door, p.facing, box, p.origin, p.w, p.d, p.h, p.pw, p.pd, p.garden, seed ^ p.origin.asLong(), p.reserved));
			int far = (int) Math.ceil(Math.sqrt(Math.pow(box.getCenter().getX() - c.cx, 2) + Math.pow(box.getCenter().getZ() - c.cz, 2))) + Math.max(p.pw, p.pd);
			radius = Math.max(radius, far);
		}
		if (layout.wall > 0)
			radius = Math.max(radius, layout.wall + 6);
		ListTag board = SettlementData.Building.saveList(list);
		if (layout.wall > 0) {
			net.minecraft.nbt.CompoundTag city = new net.minecraft.nbt.CompoundTag();
			int[] g = layout.gates;
			int[] arr = new int[9 + layout.rects.length];
			int[] head = {c.cx, c.cz, layout.wall, c.cy, g[0], g[1], g[2], g[3], layout.mainX ? 1 : 0};
			System.arraycopy(head, 0, arr, 0, 9);
			System.arraycopy(layout.rects, 0, arr, 9, layout.rects.length);
			city.putIntArray("City", arr); // з 9-го — прямокутники обрису муру (CityWall)
			board.add(city);
		}
		for (int[] r : layout.roads) {
			net.minecraft.nbt.CompoundTag st = new net.minecraft.nbt.CompoundTag();
			st.putIntArray("Street", new int[] {Math.min(r[0], r[2]), Math.min(r[1], r[3]), Math.max(r[0], r[2]), Math.max(r[1], r[3])});
			board.add(st);
		}
		long s = seed;
		// спершу вся земля, потім будівлі, потім вулиці (fenced у майдану = місто: кам'яне мощення)
		b.addPiece(new SettlementPieces.Plot(BuildingType.SQUARE, culture, sqOrigin, Direction.NORTH, 2 * R + 1, 2 * R + 1, 4, 2 * R + 1, 2 * R + 1, false, layout.wall > 0, s, 0, radius, new ListTag()));
		boolean city = layout.wall > 0;
		// ділянки (з тротуаром) і майдан — для муру: земля між ними рівняється за висотою їхніх дворів і вулиць
		int np = layout.plots.size();
		int[] plotRects = new int[(np + 1) * 4], plotY = new int[np + 1];
		for (int i = 0; i < np; i++) {
			Planned p = layout.plots.get(i);
			BlockPos a = Builder.toWorld(p.origin, p.facing, 0, 0, -1), e = Builder.toWorld(p.origin, p.facing, p.pw - 1, 0, p.pd - 1);
			plotRects[i * 4] = Math.min(a.getX(), e.getX());
			plotRects[i * 4 + 1] = Math.min(a.getZ(), e.getZ());
			plotRects[i * 4 + 2] = Math.max(a.getX(), e.getX());
			plotRects[i * 4 + 3] = Math.max(a.getZ(), e.getZ());
			plotY[i] = p.origin.getY();
		}
		plotRects[np * 4] = c.cx - R;
		plotRects[np * 4 + 1] = c.cz - R;
		plotRects[np * 4 + 2] = c.cx + R;
		plotRects[np * 4 + 3] = c.cz + R;
		plotY[np] = c.cy;
		int[] streets = new int[layout.roads.size() * 5];
		for (int i = 0; i < layout.roads.size(); i++) {
			int[] r = layout.roads.get(i);
			streets[i * 5] = Math.min(r[0], r[2]);
			streets[i * 5 + 1] = Math.min(r[1], r[3]);
			streets[i * 5 + 2] = Math.max(r[0], r[2]);
			streets[i * 5 + 3] = Math.max(r[1], r[3]);
			streets[i * 5 + 4] = r.length > 4 ? r[4] : c.cy;
		}
		for (Planned p : layout.plots)
			if (!p.reserved)
				{
				var ground = piece(p, culture, s ^ p.origin.asLong(), 0, city);
				ground.occupied = plotRects;
				b.addPiece(ground);
			}
		// вулиці (і вирубка дерев обабіч) — після землі, але до будівель, щоб не зачепити зрубів і садків
		for (int[] r : layout.roads) {
			var road = new SettlementPieces.Road(culture, r[0], r[1], r[2], r[3], r.length > 4 ? r[4] : c.cy, c.cx, c.cz, layout.wall > 0, streets);
			road.occupied = plotRects;
			b.addPiece(road);
		}
		SettlementPieces.Wall wallPiece = null;
		if (layout.wall > 0) // стіна — після вулиць: у брамах земля вже на рівні бруківки
			b.addPiece(wallPiece = new SettlementPieces.Wall(culture, c.cx, c.cz, c.cy, layout.wall, layout.gates, layout.rects, plotRects, plotY, streets));
		b.addPiece(new SettlementPieces.Plot(BuildingType.SQUARE, culture, sqOrigin, Direction.NORTH, 2 * R + 1, 2 * R + 1, 4, 2 * R + 1, 2 * R + 1, false, layout.wall > 0, s, 1, radius, board));
		for (Planned p : layout.plots)
			if (!p.reserved)
				b.addPiece(piece(p, culture, s ^ p.origin.asLong(), 1, city));
		if (wallPiece != null) // гірлянди — останніми, коли доми вже стоять: від стіни до стіни, нічим не обірвані
			b.addPiece(wallPiece.late());
	}

	private static SettlementPieces.Plot piece(Planned p, Culture culture, long seed, int phase, boolean city) {
		SettlementPieces.Plot pl = new SettlementPieces.Plot(p.type, culture, p.origin, p.facing, p.w, p.d, p.h, p.pw, p.pd, p.garden, p.fenced, seed, phase, 0, new ListTag());
		pl.city = city;
		return pl;
	}

	static void atlasSettlement(net.minecraft.server.level.ServerLevel level, BlockPos center, Culture culture, boolean city) {
		var terrain = new Ctx(null, center.getX(), center.getY(), center.getZ());
		terrain.flat = (x, z) -> center.getY();
		long seed = 42L ^ center.asLong();
		var layout = city ? cityLayout(terrain, culture, RandomSource.create(seed)) : layout(terrain, culture, RandomSource.create(seed));
		var builder = new StructurePiecesBuilder();
		emit(builder, terrain, culture, seed, layout);
		var generator = level.getChunkSource().getGenerator();
		for (var piece : builder.build().pieces()) {
			var bounds = piece.getBoundingBox();
			for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++)
				for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
					level.getChunk(x, z);
					var chunk = new net.minecraft.world.level.ChunkPos(x, z);
					var section = new BoundingBox(chunk.getMinBlockX(), level.getMinBuildHeight(), chunk.getMinBlockZ(),
							chunk.getMaxBlockX(), level.getMaxBuildHeight() - 1, chunk.getMaxBlockZ());
					piece.postProcess(level, level.structureManager(), generator, RandomSource.create(seed), section, chunk, center);
				}
		}
	}

	static int[] atlasCitySize(BuildingType type) {
		if (type == BuildingType.TOWNHOUSE || type == BuildingType.SHOP)
			return new int[] {11, 12, type == BuildingType.SHOP ? 1 : 0, 12, 15};
		return pubPlot(type, new Lane(true, 1, 1, 32, 0, 63, 3), false, Culture.NADDNIPRO, RandomSource.create(42), 0);
	}

}
