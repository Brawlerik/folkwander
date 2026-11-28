package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Інструмент розробника: перепис міста без Minecraft-світу — той самий код розстановки, що й генератор. Скільки громадських
 * будівель, крамниць (за видами), житлових домів (за типами, достатком, поверхами) і скільки людей у них живе й працює
 * (за правилами Growth.populate: родина, урізана до числа ліжок + 1).
 * <p>
 * Запуск: java -cp ... CityCensus <перший seed> <скільки міст>
 */
public class CityCensus {
	public static void main(String[] args) throws Exception {
		java.lang.reflect.Field bf = net.minecraft.server.Bootstrap.class.getDeclaredField("isBootstrapped");
		bf.setAccessible(true);
		bf.setBoolean(null, true);
		net.minecraft.SharedConstants.tryDetectVersion();
		long first = args.length > 0 ? Long.parseLong(args[0]) : 1;
		int count = args.length > 1 ? Integer.parseInt(args[1]) : 1;
		if (args.length > 3) {
			SettlementStructure.CITY_L = Integer.parseInt(args[2]);
			SettlementStructure.CITY_PL = Integer.parseInt(args[3]);
		}
		for (long seed = first; seed < first + count; seed++)
			System.out.println(census(seed) + "Не стали: " + SettlementStructure.LAST_MISSING + "\n");
		System.exit(0);
	}

	static String census(long seed) {
		java.util.function.IntBinaryOperator hills = (x, z) -> 64 + (int) Math.round(5 * Math.sin((x + seed * 37) / 19.0) + 4 * Math.cos((z - seed * 11) / 23.0) + 2 * Math.sin((x + z) / 9.0));
		int[][][] r = SettlementStructure.offlineCity(seed, Culture.PODILLIA, hills);
		BuildingType[] types = BuildingType.values();
		Map<String, Integer> pub = new TreeMap<>(), shops = new TreeMap<>(), houseTypes = new TreeMap<>(), jobs = new TreeMap<>();
		List<CityPeople.Site> sites = new ArrayList<>();
		int homes = 0, shopN = 0, beds = 0, pubN = 0;
		int[] tiers = new int[3];
		for (int[] p : r[0]) {
			BuildingType t = types[p[4]];
			BlockPos o = new BlockPos(p[7], p[8], p[9]);
			sites.add(new CityPeople.Site(t, o, p[5], p[6]));
			if (!CityHouses.row(t)) {
				pub.merge(t.title, 1, Integer::sum);
				pubN++;
				continue;
			}
			CityHouses.Geo g = CityHouses.geo(o, p[5], p[6]);
			beds += CityPeople.room(sites.get(sites.size() - 1));
			tiers[g.tier()]++;
			if (g.kind() > 0) {
				shopN++;
				shops.merge(CityShops.Kind.values()[g.kind() - 1].title, 1, Integer::sum);
			} else {
				homes++;
				houseTypes.merge(CityHouses.TYPE[g.type()], 1, Integer::sum);
			}
		}
		List<String> unfilled = new ArrayList<>();
		List<List<CityPeople.Who>> ros = CityPeople.roster(sites, unfilled);
		int pop = 0, adults = 0, kids = 0, elders = 0, emp = 0, idle = 0, over = 0, innBeds = 0;
		for (int i = 0; i < sites.size(); i++) {
			List<CityPeople.Who> w = ros.get(i);
			CityPeople.Site st = sites.get(i);
			if (CityHouses.row(st.type()) && w.size() > CityPeople.room(st))
				over += w.size() - CityPeople.room(st);
			if (st.type() == BuildingType.INN)
				innBeds += w.size(); // при дворі — свої постелі
			if (st.type() == BuildingType.MAYOR_HOUSE)
				innBeds += w.size() + 1;
			for (CityPeople.Who x : w) {
				pop++;
				if (x.child())
					kids++;
				else if (x.elder())
					elders++;
				else {
					adults++;
					if (CityPeople.employed(x)) {
						emp++;
						jobs.merge(x.p().title(Culture.PODILLIA, x.female()) + " — " + x.job(), 1, Integer::sum);
					} else
						idle++;
				}
			}
		}
		// війт (живе в домі війта, служить у ратуші)
		pop++;
		adults++;
		emp++;
		jobs.merge("Війт — ратуша", 1, Integer::sum);
		int guards = CityWatch.GATE_GUARDS + CityWatch.WALL_GUARDS;
		StringBuilder s = new StringBuilder("=== seed " + seed + ": ділянок " + r[0].length + ", мур " + CityWall.of(0, 0, r[2][0]).sx + "x" + CityWall.of(0, 0, r[2][0]).sz + "\n");
		s.append("Будівлі: житлові " + homes + ", крамниці " + shopN + ", громадські " + pubN + "\n");
		s.append("  громадські: " + pub + "\n  крамниці: " + shops + "\n  житлові: " + houseTypes + "\n");
		s.append("  достаток (бідні/середні/заможні): " + tiers[0] + "/" + tiers[1] + "/" + tiers[2] + "\n");
		s.append("Населення " + pop + ": дорослих " + adults + ", дітей " + kids + ", старих " + elders + " (+ варта " + guards + ", не мешканці)\n");
		s.append(String.format("Зайняті %d, без роботи працездатних %d; %% від усіх %.0f%%, від працездатних %.0f%%%n", emp, idle, 100.0 * emp / pop, 100.0 * emp / adults));
		s.append("Спальних місць: у домах " + beds + " + при заїжджому дворі й домі війта " + innBeds + "; без місця " + over + "\n");
		s.append("Робочі місця:\n");
		jobs.forEach((k, v) -> s.append("  " + k + ": " + v + "\n"));
		if (!unfilled.isEmpty())
			s.append("НЕЗАЙНЯТІ ПОСАДИ: " + unfilled + "\n");
		List<String> fail = new ArrayList<>();
		if (100.0 * emp / pop < 70)
			fail.add("зайнятих < 70%");
		if (100.0 * emp / adults < 95)
			fail.add("зайнятих працездатних < 95%");
		if (over > 0)
			fail.add("без ліжка " + over);
		if (!unfilled.isEmpty())
			fail.add("незайняті посади");
		if (!SettlementStructure.LAST_MISSING.isEmpty())
			fail.add("не стали будівлі");
		s.append(fail.isEmpty() ? "ПЕРЕВІРКА: усе гаразд\n" : "ПЕРЕВІРКА: НЕ ВИКОНАНО — " + fail + "\n");
		return s.toString();
	}
}
