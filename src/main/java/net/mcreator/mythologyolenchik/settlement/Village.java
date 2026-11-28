package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.Level;
import net.minecraft.util.RandomSource;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

import javax.annotation.Nullable;

/** Час селища (дні тижня, години) і важливі місця будівель: де жити, спати, працювати, молитися. */
public final class Village {
	private Village() {
	}

	public static final String[] DAYS = {"понеділок", "вівторок", "середа", "четвер", "п'ятниця", "субота", "неділя"};

	public static long day(Level l) {
		return l.getDayTime() / 24000L;
	}

	/** 0 — понеділок ... 6 — неділя. */
	public static int weekday(Level l) {
		return (int) Math.floorMod(day(l), 7L);
	}

	/** Година доби 0..23 (світанок у Minecraft — 6:00). */
	public static int hour(Level l) {
		return (int) ((l.getDayTime() % 24000L) / 1000L + 6) % 24;
	}

	public static int holyDay(Culture c) {
		return c == Culture.TATAR ? 4 : 6;
	}

	public static boolean isHoly(Level l, Culture c) {
		return weekday(l) == holyDay(c) || Festivals.today(l, c) != null;
	}

	/** Година служби: 7–10 у святий день. */
	public static boolean serviceTime(Level l, Culture c) {
		int h = hour(l);
		return isHoly(l, c) && h >= 7 && h < 10;
	}

	/** День року (рік — Festivals.YEAR днів). */
	public static int dayOfYear(net.minecraft.world.level.Level l) {
		return (int) Math.floorMod(day(l) + Festivals.START, (long) Festivals.YEAR);
	}

	/** Зима: останні три й перші три дні року. */
	public static boolean winter(net.minecraft.world.level.Level l) {
		int d = dayOfYear(l);
		return d >= Festivals.YEAR - 3 || d <= 2;
	}

	/** Жнива — кілька днів перед обжинками. */
	public static boolean harvest(net.minecraft.world.level.Level l) {
		int d = dayOfYear(l);
		return d >= 15 && d <= 17;
	}

	/** Де вчаться діти: школа, якщо збудували, інакше біля святині, інакше на майдані. */
	public static BlockPos school(Settlement s, int seed) {
		int i = s.find(BuildingType.SCHOOL);
		if (i >= 0)
			return inside(s.buildings.get(i), s.culture).offset(Math.floorMod(seed, 3) - 1, 0, Math.floorMod(seed >> 3, 2));
		i = s.find(BuildingType.SHRINE);
		if (i >= 0)
			return congregation(s.buildings.get(i), s.culture, seed);
		return squareSpot(s, seed);
	}

	public static BlockPos schoolTeacher(Settlement s) {
		int i = s.find(BuildingType.SCHOOL);
		if (i >= 0)
			return inside(s.buildings.get(i), s.culture).offset(0, 0, -2);
		i = s.find(BuildingType.SHRINE);
		if (i >= 0)
			return priest(s.buildings.get(i), s.culture);
		return s.square();
	}

	/** Берег, де рибалять (шукається один раз). */
	static final java.util.Map<Integer, BlockPos> SHORE = new java.util.HashMap<>();

	static void findShore(net.minecraft.server.level.ServerLevel l, Settlement s) {
		if (SHORE.containsKey(s.id))
			return;
		BlockPos c = s.square();
		for (int rad = 6; rad <= s.radius + 28; rad += 3)
			for (int a = 0; a < 24; a++) {
				double ang = a * Math.PI / 12;
				int x = c.getX() + (int) (Math.cos(ang) * rad), z = c.getZ() + (int) (Math.sin(ang) * rad);
				if (!l.hasChunk(x >> 4, z >> 4))
					continue;
				BlockPos top = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
				if (!l.getFluidState(top.below()).is(net.minecraft.tags.FluidTags.WATER))
					continue;
				for (int k = 1; k <= 4; k++) {
					int bx = c.getX() + (int) (Math.cos(ang) * (rad - k)), bz = c.getZ() + (int) (Math.sin(ang) * (rad - k));
					BlockPos land = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, new BlockPos(bx, 0, bz));
					if (l.getFluidState(land.below()).isEmpty()) {
						SHORE.put(s.id, land);
						return;
					}
				}
			}
		SHORE.put(s.id, null);
	}

	public static String serviceName(Culture c) {
		return switch (c) {
			case TATAR -> "джума-намаз у п'ятницю";
			case NORD -> "служба в неділю";
			default -> "служба Божа в неділю";
		};
	}

	static boolean isHouse(BuildingType t) {
		return t == BuildingType.HOUSE || t == BuildingType.RICH_HOUSE || t == BuildingType.ELDER || t == BuildingType.PUSTKA;
	}

	/** Міська ратуша (дім війта з вежею) — ELDER завширшки від 15. */
	public static boolean townHall(Building b) {
		return b.type() == BuildingType.ELDER && b.w() >= 15;
	}

	/** Житло з ліжками: сільська хата або міський дім (і крамниця, де господарі живуть нагорі). */
	public static boolean isHome(BuildingType t) {
		return isHouse(t) || CityHouses.row(t) || t == BuildingType.MAYOR_HOUSE || t == BuildingType.INN;
	}

	/** Усередині будівлі (на підлозі). */
	public static BlockPos inside(Building b, Culture c) {
		if (b.type() == BuildingType.GRANARY || b.type() == BuildingType.BAKERY || b.type() == BuildingType.WHEELWRIGHT)
			return RuralBuildings.work(b);
		switch (b.type()) {
			case SHOP:
				return CityShops.keeperSpot(b);
			case TOWNHOUSE:
				return CityHouses.inside(b);
			case BARRACKS:
				return b.local(b.hx() + 3, 1, b.hz() + 6);
			case WAREHOUSE:
				return b.local(b.hx() + b.w() / 2, 1, b.hz() + 2);
			case BATHHOUSE:
				return CityHalls.bathKeeper(b);
			case STABLE:
				return b.local(b.hx() + b.w() / 2, 1, b.hz() + 2);
			case COURTHOUSE, INN, MAYOR_HOUSE:
				return b.local(b.hx() + b.w() / 2, 1, b.hz() + 2);
			case POST_OFFICE:
				return CityPublic.postmaster(b);
			case HOSPITAL:
				return CityPublic.doctor(b);
			case LIBRARY:
				return CityPublic.librarian(b);
			case TRADING_HOUSE:
				return CityPublic.merchant(b);
			case GAMEHOUSE:
				return CityPublic.gamesmaster(b);
			case CEMETERY:
				return CityPublic.gravedigger(b);
			case THEATRE:
				return CityPublic.audience(b, 0);
			case PARK:
				return CityPublic.parkSeat(b, 4);
			case CITY_WELL:
				return CityPublic.wellSpot(b, 0);
			default:
		}
		if (townHall(b))
			return b.local(b.hx() + b.w() / 2 + 2, 1, b.hz() + 3);
		// Центр короткої української хати припадає на піч. Місце зустрічі й принесення тіла — у проході від сіней.
		if(isHouse(b.type()) && c.ukrainian && b.w()>=10 && b.d()>=6)
			return b.local(b.hx()+6,1,b.hz()+2);
		return switch (b.type()) {
			case SHRINE -> congregation(b, c, 0);
			case SMITHY -> b.local(2 + 3, 1, 2 + 2);
			case MILL -> b.w() >= 13 ? b.h() == 7 ? b.local(8, 1, 7) : b.local(8, 4, 7) : b.local(6, 1, 3);
			case TAVERN -> b.local(2 + 2, 1, 2 + 2);
			case SQUARE -> b.door().south(4);
			default -> b.local(b.hx() + b.w() / 2 + (Buildings.spacious(b.type(), b.d(), b.pd()) ? 1 : 0), 1, b.hz() + b.d() / 2);
		};
	}

	/** Де спить: 0 — ліжко, 1 — на печі (в українців) або біля ліжка, далі — діти на лаві. */
	public static BlockPos bed(Building b, Culture c, int slot) {
		if (Inns.is(b))
			return Inns.staffBed(b, slot);
		if (CityHouses.row(b.type()))
			return CityHouses.bed(b, slot);
		if (ViyManor.is(b)) {
			if (slot == 0)
				return ViyManor.at(b, 15, 1, 9);
			if (slot == 1)
				return ViyManor.at(b, 14, 6, 1);
			if (slot == 6 && b.pd() - b.hz() - ViyManor.D >= 12)
				return b.local(2, 1, b.hz() + ViyManor.D + 5);
			return ViyManor.at(b, 1, 1, 5 + Math.floorMod(slot, 2));
		}
		if (b.type() == BuildingType.MAYOR_HOUSE)
			return CityPublic.mayorBed(b, slot);
		if (b.type() == BuildingType.INN)
			return b.local(b.hx() + (slot % 2 == 0 ? 7 : 12), 5, b.hz() + 3);
		if (townHall(b)) // у ратуші не ночують — хіба канцелярист задрімає нагорі над паперами
			return b.local(b.hx() + b.w() / 2 + 1 + slot % 3, 5, b.hz() + 5 + slot / 3 % 3);
		if (!isHouse(b.type()))
			return inside(b, c);
		int hx = b.hx(), hz = b.hz();
		boolean khata = c.ukrainian && b.w() >= 10 && b.d() >= 6;
		if (slot == 0)
			return b.local(hx + b.w() - 2, 1, hz + b.d() - 3);
		if (slot == 1)
			return c.ukrainian ? b.local(hx + (khata ? 5 : 1), 3, hz + b.d() - 2) : b.local(hx + b.w() - 3, 1, hz + b.d() - 3);
		return b.local(hx + Math.max(khata ? 6 : 1, b.w() / 2 - (slot - 2)), 1, hz + (khata ? 3 : 1));
	}

	/**
	 * Де ночує житель. Хатні — у своїй хаті; коваль, мірошник, пастух, піп, дяк, шинкар не сплять у кузні чи клуні,
	 * а мають кут (лаву чи піл) у котрійсь хаті селища — як справжні квартиранти.
	 */
	public static BlockPos lodging(Settlement s, int home, Culture c, int slot) {
		Building hb = s.building(home);
		if (hb == null)
			return s.square();
		if (isHome(hb.type()) && hb.type() != BuildingType.PUSTKA && !townHall(hb))
			return bed(hb, c, slot);
		java.util.List<Integer> houses = new java.util.ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			BuildingType t = s.buildings.get(i).type();
			if ((t == BuildingType.HOUSE || t == BuildingType.RICH_HOUSE || t == BuildingType.ELDER && !townHall(s.buildings.get(i)) || t == BuildingType.TOWNHOUSE)
					&& s.populated.contains(i))
				houses.add(i);
		}
		if (houses.isEmpty())
			return bed(hb, c, slot);
		int pick = houses.get(Math.floorMod(home * 7 + slot * 3, houses.size()));
		return bed(s.buildings.get(pick), c, 5 + slot);
	}

	/** Хата, де житель обідає й ночує: своя, а для попа, коваля, шинкаря — хата, де він квартирує. */
	public static Building table(Settlement s, int home, int slot) {
		Building hb = s.building(home);
		if (hb == null || isHome(hb.type()) && hb.type() != BuildingType.PUSTKA && !townHall(hb))
			return hb;
		java.util.List<Integer> houses = new java.util.ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			BuildingType t = s.buildings.get(i).type();
			if ((t == BuildingType.HOUSE || t == BuildingType.RICH_HOUSE || t == BuildingType.ELDER && !townHall(s.buildings.get(i)) || t == BuildingType.TOWNHOUSE)
					&& s.populated.contains(i))
				houses.add(i);
		}
		return houses.isEmpty() ? hb : s.buildings.get(houses.get(Math.floorMod(home * 7 + slot * 3, houses.size())));
	}

	/** Чи це справжнє ліжко (а не піч чи підлога). */
	public static boolean realBed(int slot) {
		return slot == 0;
	}

	/** Перед дверима хати (на ґанку, за два кроки від порога) — куди приходять колядники й гості, а не в самий отвір дверей. */
	public static BlockPos porch(Building b, Culture c) {
		if (CityHouses.row(b.type()))
			return b.local(Buildings.doorX(b, c), 1, -2); // на тротуарі перед дверима
		if (!isHouse(b.type()) || b.w() <= 0)
			return b.door();
		return b.local(b.hx() + Buildings.doorX(b, c), 1, b.hz() - 2);
	}

	public static BlockPos yard(Building b) {
		if (CityHouses.row(b.type())) // тісний задній двір міського дому
			return b.local(Math.max(1, b.w() / 2 - 1), 1, b.d() + 1);
		return b.local(b.pw() / 2, 1, b.hz() + b.d());
	}

	/** Загорода-хлівець у кутку городу (є в хат із городом на широкій ділянці; у старих селах — двір). */
	public static BlockPos pen(Building b) {
		if (isHouse(b.type()) && b.type() != BuildingType.PUSTKA && b.garden() && b.pw() >= 9)
			return b.local(2, 1, b.pd() - (b.pd() - b.d() == 25 ? 11 : 3));
		return yard(b);
	}

	public static BlockPos garden(Building b) {
		return b.local(b.pw() / 2 + 1, 1, b.hz() + b.d() + 3);
	}

	private static final int[][] PRIEST = {{4, 13}, {3, 10}, {6, 10}, {4, 13}, {3, 9}, {6, 10}, {4, 10}};
	private static final int[][] NAVE = {{4, 7}, {3, 5}, {6, 5}, {4, 9}, {3, 4}, {6, 6}, {4, 6}};

	public static BlockPos priest(Building b, Culture c) {
		int[] p = PRIEST[c.shrine.ordinal()];
		return b.local(2 + p[0], 1, 2 + p[1]);
	}

	public static BlockPos congregation(Building b, Culture c, int seed) {
		int[] p = NAVE[c.shrine.ordinal()];
		int dx = Math.floorMod(seed, 3) - 1, dz = Math.floorMod(seed / 3, 3) - 1;
		return b.local(2 + p[0] + dx, 1, 2 + p[1] + dz);
	}

	/** Місце роботи за професією. */
	public static BlockPos work(Settlement s, Building home, Profession p, int seed) {
		if (!s.city() && home != null && RuralBuildings.applies(home.type()))
			return RuralBuildings.work(home);
		// міська крамниця: господар — за прилавком своєї крамниці (пекар, м'ясник, крамар, аптекар, кравець, гончар, столяр, книгар)
		if (home != null && home.type() == BuildingType.SHOP && CityShops.kind(home).keeper == p)
			return CityShops.keeperSpot(home);
		if (p == Profession.HOSTLER && home != null && home.type() == BuildingType.STABLE)
			return inside(home, s.culture); // конюх міських стаєнь — у проході між стійлами
		if (p == Profession.INNKEEPER && home != null && home.type() == BuildingType.INN)
			return CityPublic.innkeeper(home);
		if (p == Profession.SCRIBE)
			for (Building b : s.buildings)
				if (townHall(b))
					return CityHalls.clerkDesk(b);
		// суд — у ратуші, пошта — при заїжджому дворі (окремих будинків місто не ставить)
		if (p == Profession.JUDGE && s.find(BuildingType.COURTHOUSE) < 0)
			for (Building b : s.buildings)
				if (townHall(b))
					return b.local(b.hx() + b.w() / 2 - 2, 1, b.hz() + 4);
		if (p == Profession.POSTMASTER && s.find(BuildingType.POST_OFFICE) < 0 && s.find(BuildingType.INN) >= 0)
			return CityPublic.innSeat(s.buildings.get(s.find(BuildingType.INN)), 3);
		Building wb = null;
		int i = s.find(p.workplace());
		if (i >= 0 && p.workplace() != BuildingType.HOUSE)
			wb = s.buildings.get(i);
		if (p == Profession.MILLER && wb == null && (i = s.find(BuildingType.BARN)) >= 0)
			wb = s.buildings.get(i);
		if (wb != null)
			return switch (wb.type()) {
				case SMITHY -> wb.local(5, 1, 4);
				case SHRINE -> priest(wb, s.culture);
				case COURTHOUSE -> CityPublic.judgeSeat(wb);
				case TAVERN -> p == Profession.HOSTLER ? newTavern(wb) ? wb.local(8, 1, 2 + wb.d()) : wb.local(wb.pw() - 2, 1, 1) : wb.local(wb.hx() + 9, 1, wb.hz() + 4);
				case MILL -> wb.w() >= 13 ? wb.h() == 7 ? wb.local(9, 1, 8) : wb.local(8, 4, 8) : wb.local(6, 1, 3);
				default -> inside(wb, s.culture);
			};
		if (p == Profession.TEACHER)
			return schoolTeacher(s);
		if (p == Profession.FISHER) {
			BlockPos sh = SHORE.get(s.id);
			return sh != null ? sh : yard(home);
		}
		return switch (p) {
			case FARMER -> home.garden() ? garden(home) : yard(home);
			case WEAVER -> inside(home, s.culture);
			case POTTER -> isHouse(home.type()) && home.pw() >= 9 ? Workshops.potter(home) : yard(home);
			case HERBALIST -> isHouse(home.type()) && home.pw() >= 9 ? Workshops.herbalist(home) : yard(home);
			case CARPENTER -> isHouse(home.type()) && home.pw() >= 9 ? Workshops.carpenter(home) : yard(home);
			case BASKETMAKER -> isHouse(home.type()) && home.pw() >= 9 ? Workshops.basket(home) : yard(home);
			case TAILOR -> inside(home, s.culture);
			case SHEPHERD -> pasture(s, seed);
			default -> yard(home);
		};
	}

	public static BlockPos pasture(Settlement s, int seed) {
		BlockPos actual = RuralOutskirts.pasture(s);
		if (actual != null)
			return actual;
		double a = (seed & 0xff) / 255.0 * Math.PI * 2;
		int r = s.radius - 4;
		return s.square().offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
	}

	private static final int[][] SEATS = {{-4, -1}, {-4, 0}, {-4, 1}, {5, 1}, {5, 2}, {5, 3}};
	private static final int[][] SPOTS = {{-2, -3}, {2, -3}, {3, 2}, {-3, 3}, {0, 4}, {-2, 2}, {3, -2}};

	private static final int[][] SEATS9 = {{-4, 2}, {-4, 3}, {-4, 4}, {4, 2}, {4, 3}, {4, 4}, {-4, -2}, {-4, -3}, {-4, -4}, {4, -2}, {4, -3}, {4, -4}};
	private static final int[][] SPOTS9 = {{-2, 6}, {2, 6}, {6, -2}, {6, 2}, {-6, -2}, {-6, 2}, {2, -6}, {-2, -6}, {0, 5}, {5, 0}, {-5, 0}, {2, 2}, {-2, -2}};

	/** Радіус майдану цього села (старі села — 6, нові — 9). */
	public static int squareR(Settlement s) {
		if (s.buildings.isEmpty() || s.buildings.get(0).type() != BuildingType.SQUARE)
			return 0;
		var b = s.buildings.get(0).box();
		return (b.maxX() - b.minX()) / 2;
	}

	/** Ятка на майдані (0..3): {місце продавця, місце покупця}; null — у старому селі яток нема. */
	@Nullable
	public static BlockPos[] stall(Settlement s, int i) {
		// у місті (крім кримського) на майдані фонтан, а не ятки — чумак торгує біля свого возу
		if (squareR(s) < 9 || s.city() && s.culture != Culture.TATAR)
			return null;
		int ix = (i & 1) == 0 ? 1 : -1, iz = (i & 2) == 0 ? 1 : -1;
		BlockPos c = s.square();
		return new BlockPos[] {c.offset(6 * ix, 0, 7 * iz), c.offset(6 * ix, 0, 5 * iz)};
	}

	public static BlockPos squareSeat(Settlement s, int seed) {
		int[] o = squareR(s) >= 9 ? SEATS9[Math.floorMod(seed, SEATS9.length)] : SEATS[Math.floorMod(seed, SEATS.length)];
		return s.square().offset(o[0], 0, o[1]);
	}

	public static BlockPos squareSpot(Settlement s, int seed) {
		int[] o = squareR(s) >= 9 ? SPOTS9[Math.floorMod(seed, SPOTS9.length)] : SPOTS[Math.floorMod(seed, SPOTS.length)];
		return s.square().offset(o[0], 0, o[1]);
	}

	/** Місця за двома столами нового шинку (у координатах хати). */
	private static final int[][] TAV_SEATS = {{2, 2}, {5, 2}, {3, 3}, {4, 3}, {3, 4}, {4, 4}, {5, 5}, {3, 6}, {4, 6}};

	/** Перший ряд тину загону за шинком: між шинком і загоном — прохід у три блоки, щоб кінь розвернувся. */
	public static int paddockZ0(Building t) {
		return 2 + t.d() + 3;
	}

	/** Подвійні ворота загону — на x = 8 і 9 (кінь ширший за блок). */
	public static final int PADDOCK_GATE = 8;

	/** Шинок нової будови (стійка, окремі столи, стайня позаду). */
	public static boolean newTavern(Building t) {
		return t.pd() - t.d() >= 13;
	}

	/** Біля стійки (стоячи, з чаркою). */
	@Nullable
	public static BlockPos tavernStand(Settlement s, int seed) {
		int i = s.find(BuildingType.TAVERN);
		if (i < 0)
			return null;
		Building t = s.buildings.get(i);
		if (!newTavern(t))
			return tavernSeat(s, seed);
		return t.local(2 + 7, 1, 2 + 2 + Math.floorMod(seed, 3));
	}

	/** Під тином біля шинку — там і засинають ті, хто перебрав. */
	@Nullable
	public static BlockPos drunkSpot(Settlement s, int seed) {
		int i = s.find(BuildingType.TAVERN);
		if (i < 0)
			return null;
		Building t = s.buildings.get(i);
		return t.local(2 + 1 + Math.floorMod(seed, Math.max(1, t.w() - 2)), 1, -1);
	}

	/** Лава в шинку. */
	@Nullable
	public static BlockPos tavernSeat(Settlement s, int seed) {
		int i = s.find(BuildingType.TAVERN);
		if (i < 0)
			return null;
		Building t = s.buildings.get(i);
		if (newTavern(t)) {
			int[] o = TAV_SEATS[Math.floorMod(seed, TAV_SEATS.length)];
			return t.local(2 + o[0], 1, 2 + o[1]);
		}
		int mz = t.d() / 2;
		int x = 3 + Math.floorMod(seed, Math.max(1, t.w() - 6));
		return t.local(2 + x, 1, 2 + mz + (Math.floorMod(seed / 7, 2) == 0 ? -1 : 1));
	}

	public static int hash(Object o) {
		return o.hashCode() * 31 + 17;
	}

	public static RandomSource rng(long seed) {
		return RandomSource.create(seed);
	}
}
