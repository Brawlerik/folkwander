package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Хто в місті живе й де працює — спершу робочі місця, тоді люди під них, тоді житло. Один і той самий розрахунок для гри
 * (Growth.populate) і для перепису без світу (CityCensus), тож цифри перепису — це те, що з'явиться в грі.
 * <ul>
 * <li>Громадські заклади (ратуша, святиня, кузня, склад, шпиталь, лазня…) своїх людей не мають: їхні служителі — міщани,
 * живуть по кам'яницях і ходять на службу. Дім при закладі — лише заїжджий двір (господарі, конюх, поштар) і дім війта.</li>
 * <li>Крамниця — подружжя одного фаху: один за прилавком, другий у майстерні за перегородкою (печe, кроїть, точить).</li>
 * <li>Кам'яниця — двоє дорослих; спершу розбирають посади міста (суддя, писар, коваль, комірник, вуличні служби), решта —
 * ремесло вдома, за справжнім робочим місцем (верстат, кроїльний стіл, прядка, колода тесляра, діжка бондаря).</li>
 * <li>Діти й старі — не більше чверті від дорослих, щоб місто жило роботою.</li>
 * </ul>
 */
public final class CityPeople {
	private CityPeople() {
	}

	public record Who(Profession p, boolean female, boolean child, boolean elder, String job) {
	}

	/** Ділянка міста: тип, початок, ширина, h-код (вид крамниці, клас дому). */
	public record Site(BuildingType type, BlockPos origin, int w, int h) {
	}

	/** Посада, яку обіймає міщанин поза домом. maleOnly — лише чоловік (коваль, вантажник). */
	private record Job(Profession p, boolean maleOnly, String where) {
	}

	/** Профспілка ролей, які рахуємо зайнятими: професія + де саме працює. */
	public static boolean employed(Who w) {
		return !w.child && !w.elder && w.job != null;
	}

	// ------------------------------------------------------------------ ремесла вдома

	/** Домашнє ремесло кам'яниці (чоловіче): майстерня на першому поверсі — тесля, бондар, швець; інакше — ткач чи кравець. */
	static Profession homeCraft(BlockPos o, CityHouses.Geo g) {
		int k = CityHouses.hash(o, 77);
		if (g.ground() == CityHouses.G_WORKSHOP)
			return new Profession[] {Profession.CARPENTER, Profession.COOPER, Profession.SHOEMAKER}[k % 3];
		return new Profession[] {Profession.WEAVER, Profession.TAILOR, Profession.SHOEMAKER, Profession.BASKETMAKER}[k / 3 % 4];
	}

	/** Робочий блок ремесла вдома. */
	@Nullable
	static Block station(Profession p, boolean female) {
		return switch (p) {
			case WEAVER -> female ? DecorBlocks.PRYADKA : DecorBlocks.KROSNA;
			case TAILOR -> Blocks.CARTOGRAPHY_TABLE; // кроїльний стіл: крейда, лекала, ножиці
			case CARPENTER -> Blocks.STRIPPED_SPRUCE_LOG;
			case COOPER -> Blocks.SMITHING_TABLE;
			case SHOEMAKER -> Blocks.CRAFTING_TABLE;
			case BASKETMAKER -> Blocks.COMPOSTER; // плетений кошик з лозою
			default -> null;
		};
	}

	static String stationName(Profession p) {
		return switch (p) {
			case WEAVER -> "ткацький верстат";
			case TAILOR -> "кроїльний стіл";
			case CARPENTER -> "колода тесляра";
			case COOPER -> "бондарський верстак";
			case SHOEMAKER -> "шевський верстак";
			case BASKETMAKER -> "кошик з лозою";
			default -> "?";
		};
	}

	private static final Map<Long, BlockPos> STATIONS = new HashMap<>();

	/** Де стати біля свого робочого блока вдома (перший поверх кам'яниці); null — нема. Кешується. */
	@Nullable
	static BlockPos stationSpot(Level l, Building hb, Profession p, boolean female) {
		Block st = station(p, female);
		if (st == null || hb.type() != BuildingType.TOWNHOUSE)
			return null;
		long key = hb.origin().asLong() * 31 + st.hashCode();
		if (STATIONS.containsKey(key))
			return STATIONS.get(key);
		if (!l.isLoaded(hb.local(hb.w() / 2, 1, hb.d() / 2)))
			return null;
		BlockPos found = null;
		search:
		for (int x = 0; x < hb.w(); x++)
			for (int z = 0; z < hb.d(); z++) {
				BlockPos q = hb.local(x, 1, z);
				if (l.getBlockState(q).getBlock() != st)
					continue;
				for (Direction d : Direction.Plane.HORIZONTAL) {
					BlockPos n = q.relative(d);
					if (l.getBlockState(n).isAir() && l.getBlockState(n.above()).isAir() && l.getBlockState(n.below()).isSolid()) {
						found = n.immutable();
						break search;
					}
				}
			}
		STATIONS.put(key, found);
		return found;
	}

	// ------------------------------------------------------------------ посади

	/** Посади міста за складом будівель — у порядку важливості. */
	private static List<Job> jobs(Set<BuildingType> have) {
		List<Job> j = new ArrayList<>();
		if (have.contains(BuildingType.ELDER)) {
			j.add(new Job(Profession.SCRIBE, false, "ратуша"));
			if (!have.contains(BuildingType.COURTHOUSE))
				j.add(new Job(Profession.JUDGE, true, "ратуша (суд)"));
		}
		if (have.contains(BuildingType.COURTHOUSE))
			j.add(new Job(Profession.JUDGE, true, "суд"));
		if (have.contains(BuildingType.SHRINE)) {
			j.add(new Job(Profession.PRIEST, true, "святиня"));
			j.add(new Job(Profession.TEACHER, false, "святиня (школа)"));
		}
		if (have.contains(BuildingType.SMITHY))
			j.add(new Job(Profession.SMITH, true, "кузня"));
		if (have.contains(BuildingType.TAVERN)) {
			j.add(new Job(Profession.INNKEEPER, true, "шинок"));
			j.add(new Job(Profession.HOSTLER, true, "шинок (стайня)"));
		}
		if (have.contains(BuildingType.WAREHOUSE))
			j.add(new Job(Profession.STOREKEEPER, false, "склад"));
		if (have.contains(BuildingType.TRADING_HOUSE))
			j.add(new Job(Profession.MERCHANT, false, "торговий дім"));
		if (have.contains(BuildingType.HOSPITAL))
			j.add(new Job(Profession.DOCTOR, false, "шпиталь"));
		if (have.contains(BuildingType.LIBRARY))
			j.add(new Job(Profession.LIBRARIAN, false, "книгозбірня"));
		if (have.contains(BuildingType.BATHHOUSE))
			j.add(new Job(Profession.BATHKEEPER, false, "лазня"));
		if (have.contains(BuildingType.THEATRE))
			j.add(new Job(Profession.PUPPETEER, false, "театр"));
		if (have.contains(BuildingType.GAMEHOUSE))
			j.add(new Job(Profession.GAMESMASTER, true, "дім ігор"));
		if (have.contains(BuildingType.POST_OFFICE))
			j.add(new Job(Profession.POSTMASTER, false, "пошта"));
		if (have.contains(BuildingType.STABLE))
			j.add(new Job(Profession.HOSTLER, true, "стайня"));
		if (have.contains(BuildingType.CEMETERY))
			j.add(new Job(Profession.GRAVEDIGGER, true, "цвинтар"));
		// вулиці
		j.add(new Job(Profession.SWEEPER, false, "вулиці"));
		j.add(new Job(Profession.LAMPLIGHTER, true, "вулиці (ліхтарі)"));
		j.add(new Job(Profession.PORTER, true, "склад ↔ крамниці"));
		j.add(new Job(Profession.SWEEPER, false, "вулиці"));
		if (have.contains(BuildingType.WAREHOUSE))
			j.add(new Job(Profession.PORTER, true, "склад ↔ крамниці"));
		return j;
	}

	/** Чи стать господаря крамниці — жінка (другий з подружжя — у майстерні). */
	public static boolean keeperFemale(BlockPos o, CityShops.Kind k) {
		int r = CityHouses.hash(o, 83) % 12;
		return k == CityShops.Kind.APOTHECARY || k == CityShops.Kind.TAILOR || k == CityShops.Kind.CLOTH || k == CityShops.Kind.GREENGROCER ? r < 8 : r < 3;
	}

	/** Ліжок у міському домі (за кресленням). */
	public static int beds(BlockPos o, int w, int h) {
		CityHouses.Geo g = CityHouses.geo(o, w, h);
		int n = 0;
		for (int k = 1; k < g.floors(); k++)
			n += CityHouses.bedXs(g, w, SettlementStructure.ROW_D, k, g.floors()).size();
		return n;
	}

	/** Скільки людей уміщає дім: ліжка + один піл. */
	public static int room(Site s) {
		return Math.max(2, beds(s.origin, s.w, s.h) + 1);
	}

	/** Розклад усього міста: для кожної ділянки — хто там живе. Незайняті посади — у unfilled (може бути null). */
	public static List<List<Who>> roster(List<Site> sites, @Nullable List<String> unfilled) {
		Set<BuildingType> have = EnumSet.noneOf(BuildingType.class);
		for (Site s : sites)
			have.add(s.type);
		List<Job> open = jobs(have);
		List<List<Who>> out = new ArrayList<>();
		for (int i = 0; i < sites.size(); i++)
			out.add(new ArrayList<>());
		// 1) крамниці: подружжя одного фаху
		for (int i = 0; i < sites.size(); i++) {
			Site s = sites.get(i);
			if (s.type != BuildingType.SHOP)
				continue;
			CityShops.Kind k = CityShops.of(s.h, s.origin);
			boolean f = keeperFemale(s.origin, k);
			out.get(i).add(new Who(k.keeper, f, false, false, k.title + " (прилавок)"));
			out.get(i).add(new Who(k.keeper, !f, false, false, k.title + " (майстерня)"));
		}
		// 2) заїжджий двір: господарі, конюх, поштар (пошта — при дворі)
		for (int i = 0; i < sites.size(); i++)
			if (sites.get(i).type == BuildingType.INN) {
				List<Who> w = out.get(i);
				w.add(new Who(Profession.INNKEEPER, false, false, false, "заїжджий двір"));
				w.add(new Who(Profession.INNKEEPER, true, false, false, "заїжджий двір (кухня)"));
				w.add(new Who(Profession.HOSTLER, false, false, false, "заїжджий двір (стайня)"));
				if (!have.contains(BuildingType.POST_OFFICE))
					w.add(new Who(Profession.POSTMASTER, CityHouses.hash(sites.get(i).origin, 5) % 3 == 0, false, false, "заїжджий двір (пошта)"));
			}
		// 3) кам'яниці — у сталому порядку (за місцем), щоб посади не перескакували від порядку завантаження
		List<Integer> homes = new ArrayList<>();
		for (int i = 0; i < sites.size(); i++)
			if (sites.get(i).type == BuildingType.TOWNHOUSE)
				homes.add(i);
		homes.sort(Comparator.comparingInt((Integer i) -> sites.get(i).origin.getX()).thenComparingInt(i -> sites.get(i).origin.getZ()));
		for (int i : homes) {
			Site s = sites.get(i);
			CityHouses.Geo g = CityHouses.geo(s.origin, s.w, s.h);
			Job man = take(open, true), wife = take(open, false);
			Profession craft = homeCraft(s.origin, g);
			out.get(i).add(man != null ? new Who(man.p, false, false, false, man.where) : new Who(craft, false, false, false, "удома: " + stationName(craft)));
			// господиня: посада, або — коли чоловік служить поза домом, а верстат вільний — кравчиня за кроїльним столом, інакше пряля
			Who home = man != null && craft == Profession.TAILOR ? new Who(Profession.TAILOR, true, false, false, "удома: " + stationName(craft))
					: new Who(Profession.WEAVER, true, false, false, "удома: прядка");
			out.get(i).add(wife != null ? new Who(wife.p, true, false, false, wife.where) : home);
		}
		// 4) дім війта: дружина (господиня), діти — нижче
		int adults = 0;
		for (List<Who> l : out)
			adults += l.size();
		// 5) діти й старі — не більше чверті від дорослих; спершу ті доми, де їм найбільше місця
		int cap = adults / 4, deps = 0;
		for (int i = 0; i < sites.size(); i++)
			if (sites.get(i).type == BuildingType.MAYOR_HOUSE) {
				out.get(i).add(new Who(Profession.WEAVER, true, false, false, null));
				out.get(i).add(new Who(Profession.CHILD, CityHouses.hash(sites.get(i).origin, 9) % 2 == 0, true, false, null));
				deps++;
			}
		List<Integer> fam = new ArrayList<>();
		for (int i = 0; i < sites.size(); i++)
			if (sites.get(i).type == BuildingType.TOWNHOUSE || sites.get(i).type == BuildingType.SHOP)
				fam.add(i);
		fam.sort(Comparator.comparingInt(i -> CityHouses.hash(sites.get(i).origin, 41)));
		for (int pass = 0; pass < 2 && deps < cap; pass++)
			for (int i : fam) {
				if (deps >= cap)
					break;
				Site s = sites.get(i);
				List<Who> w = out.get(i);
				if (w.size() >= room(s))
					continue;
				int hh = CityHouses.hash(s.origin, 43 + pass);
				if (pass == 0 && hh % 2 == 0 || pass == 1 && hh % 3 == 0) {
					w.add(new Who(Profession.CHILD, hh / 7 % 2 == 0, true, false, null));
					deps++;
				}
			}
		for (int i : fam) {
			if (deps >= cap)
				break;
			Site s = sites.get(i);
			if (out.get(i).size() < room(s) && CityHouses.hash(s.origin, 47) % 5 == 0) {
				out.get(i).add(new Who(s.type == BuildingType.SHOP ? CityShops.of(s.h, s.origin).keeper : Profession.WEAVER, CityHouses.hash(s.origin, 48) % 3 > 0, false, true, null));
				deps++;
			}
		}
		if (unfilled != null)
			for (Job j : open)
				unfilled.add(j.p.title(Culture.PODILLIA, false) + " (" + j.where + ")");
		return out;
	}

	@Nullable
	private static Job take(List<Job> open, boolean male) {
		for (int k = 0; k < open.size(); k++)
			if (male || !open.get(k).maleOnly)
				return open.remove(k);
		return null;
	}

	// ------------------------------------------------------------------ для гри

	private static final Map<Integer, Object[]> CACHE = new HashMap<>();

	/** Чи жителів цієї будівлі розписує міський реєстр (а не сільський розклад). */
	static boolean handles(Settlement s, Building b) {
		return CityLife.city(s) && b.type() != BuildingType.HOUSE && b.type() != BuildingType.RICH_HOUSE && b.type() != BuildingType.PUSTKA && b.type() != BuildingType.MILL
				&& b.type() != BuildingType.BARN;
	}

	/** Хто живе в будівлі i міста s. */
	static List<Who> of(Settlement s, int i) {
		Object[] c = CACHE.get(s.id);
		if (c == null || (int) c[0] != s.buildings.size()) {
			List<Site> sites = new ArrayList<>();
			for (Building b : s.buildings)
				sites.add(new Site(b.type(), b.origin(), b.w(), b.h()));
			c = new Object[] {s.buildings.size(), roster(sites, null)};
			CACHE.put(s.id, c);
		}
		@SuppressWarnings("unchecked")
		List<List<Who>> r = (List<List<Who>>) c[1];
		return i < r.size() ? r.get(i) : List.of();
	}
}
