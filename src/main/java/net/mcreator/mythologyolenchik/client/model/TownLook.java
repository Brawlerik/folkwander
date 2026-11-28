package net.mcreator.mythologyolenchik.client.model;

import net.mcreator.mythologyolenchik.settlement.SettlerEntity;
import net.mcreator.mythologyolenchik.settlement.Profession;
import net.mcreator.mythologyolenchik.settlement.Culture;

/**
 * Міське вбрання (скіни city_*, blockbench/city_skins_gen.py): стан за ремеслом, які шапки видно й чи довгі поли.
 * Має збігатися з CityPerson.hats() / longcoat у генераторі.
 */
public final class TownLook {
	private TownLook() {
	}

	/** Чи вдягнений житель по-міському (священник і кримські міста — у своєму). */
	public static boolean on(SettlerEntity e) {
		return e.town() && e.culture() != Culture.TATAR && e.profession() != Profession.PRIEST;
	}

	public static String group(Profession p) {
		return switch (p) {
			case SMITH, POTTER, COOPER, SHOEMAKER, CARPENTER, TAILOR, BASKETMAKER, BAKER, BUTCHER, ARMORER, SADDLER, WEAVER, MILLER, FISHER -> "craft";
			case INNKEEPER, GROCER, STOREKEEPER, FISHMONGER, GREENGROCER, CLOTHIER, GAMESMASTER, PUPPETEER, CHUMAK -> "trade";
			case JEWELER, MERCHANT, JUDGE -> "rich";
			case SCRIBE, TEACHER, DOCTOR, LIBRARIAN, POSTMASTER, HERBALIST -> "learned";
			default -> "labor";
		};
	}

	/** Ключ скіна (без теки й .png). */
	public static String key(SettlerEntity e, int variant) {
		String sx = e.female() ? "f" : "m";
		if (e.elder())
			return "city_" + sx + "_old" + variant;
		if (e.child())
			return "city_" + sx + "_kid" + variant;
		return "city_" + group(e.profession()) + "_" + sx + "_" + variant;
	}

	/** Поли довгого жупана / сурдута (куб спідниці) у чоловіків. */
	public static boolean longCoat(SettlerEntity e, int variant) {
		if (e.female() || e.child())
			return false;
		if (e.elder())
			return true;
		String g = group(e.profession());
		return g.equals("learned") || g.equals("rich") || g.equals("trade") && variant % 2 == 0;
	}

	/** {brim, crown, cap} для дорослих чоловіків. */
	public static boolean[] hats(SettlerEntity e, int variant) {
		int st = Math.floorMod(variant, 4);
		if (e.elder())
			return new boolean[] {st == 0, st == 0, st == 1 || st == 3};
		return switch (group(e.profession())) {
			case "rich" -> new boolean[] {false, false, st != 2};
			case "learned" -> new boolean[] {st <= 1, st <= 1, false};
			default -> new boolean[] {st == 0 || st == 3, st == 0 || st == 3, st == 1};
		};
	}
}
