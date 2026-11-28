package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.home.HomeContent;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;

/**
 * Щоденне життя села, у якому беруть участь двоє й більше: сусідка несе сусідові глечик молока, двоє сваряться через
 * межу, ввечері на майдані грає музика, на майдані торгують з яток (раз на тиждень — торговий день), у шинку
 * збирається не все село, а хто як захоче. Усе визначається зерном села й днем, тож кожен житель сам знає, чи він у
 * якійсь сценці (без жодної спільної пам'яті).
 */
public final class Scenes {
	private Scenes() {
	}

	public static final int GIVE = 1, ARGUE = 2, MUSIC = 3;

	/** Сценка: хто (a), з ким (b), о котрій годині, де, з чим. */
	public record Scene(int kind, UUID a, @Nullable UUID b, int hour, BlockPos pos, Item item) {
	}

	private record Day(long day, List<Scene> scenes) {
	}

	private static final Map<Integer, Day> CACHE = new HashMap<>();

	/** Детерміноване «кидання кістки» для села, дня й ключа: 0..99. */
	public static int roll(long seed, long day, int key) {
		long h = seed * 0x9E3779B97F4A7C15L ^ day * 0xC2B2AE3D27D4EB4FL ^ key * 0x165667B19E3779F9L;
		h ^= h >>> 31;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 29;
		return (int) Math.floorMod(h, 100L);
	}

	public static int rollFor(UUID u, long day, int key) {
		return roll(u.getMostSignificantBits() ^ u.getLeastSignificantBits(), day, key);
	}

	static List<Resident> adults(Settlement s) {
		List<Resident> out = new ArrayList<>();
		for (Resident r : s.residents)
			if (!r.dead && !r.child && r.sick < 0)
				out.add(r);
		return out;
	}

	/** Що несуть сусідам. */
	private static final Item[] GIFTS = {Items.MILK_BUCKET, Items.EGG, Items.BREAD, Items.APPLE, Items.CARROT, Items.HONEY_BOTTLE, Items.PUMPKIN_PIE, Items.WHEAT};

	public static List<Scene> today(Level l, Settlement s) {
		long day = Village.day(l);
		Day d = CACHE.get(s.id);
		if (d != null && d.day == day)
			return d.scenes;
		List<Scene> out = new ArrayList<>();
		List<Resident> ad = adults(s);
		if (ad.size() >= 2) {
			// сусідські гостинці: 2–3 на день
			int n = 2 + roll(s.seed, day, 1) % 2;
			for (int i = 0; i < n; i++) {
				Resident a = ad.get(roll(s.seed, day, 10 + i) % ad.size()), b = ad.get(roll(s.seed, day, 20 + i) % ad.size());
				Building bh = s.building(b.home);
				// гостинці носять тим, з ким ладять, а не ворогам
				if (a == b || a.home == b.home || bh == null || !Village.isHouse(bh.type()) || s.folk.like(s, a.uuid, b.uuid) < 5)
					continue;
				out.add(new Scene(GIVE, a.uuid, b.uuid, 9 + roll(s.seed, day, 30 + i) % 7, Village.porch(bh, s.culture), GIFTS[roll(s.seed, day, 40 + i) % GIFTS.length]));
			}
			// сварка через межу (не щодня)
			if (roll(s.seed, day, 2) < 40) {
				Resident a = ad.get(roll(s.seed, day, 50) % ad.size()), b = ad.get(roll(s.seed, day, 51) % ad.size());
				Building ah = s.building(a.home), bh = s.building(b.home);
				// за межу сваряться ті, хто й так не ладить (а не випадкові двоє), і не друзі й не рідня
				if (a != b && a.home != b.home && ah != null && bh != null && s.folk.like(s, a.uuid, b.uuid) < 10 && !s.folk.friends(s, a.uuid, b.uuid)
						&& s.folk.kin(s, a, b) == Folk.STRANGER) {
					BlockPos pa = Village.porch(ah, s.culture), pb = Village.porch(bh, s.culture);
					BlockPos mid = pa.distSqr(pb) < 40 * 40 ? new BlockPos((pa.getX() + pb.getX()) / 2, pa.getY(), (pa.getZ() + pb.getZ()) / 2) : pa;
					out.add(new Scene(ARGUE, a.uuid, b.uuid, 14 + roll(s.seed, day, 52) % 3, mid, Items.AIR));
				}
			}
		}
		// вечірня музика на майдані (у звичайні дні; у вихідні — вечорниці й так)
		List<Resident> men = new ArrayList<>();
		for (Resident r : ad)
			if (!r.female)
				men.add(r);
		if (!men.isEmpty() && roll(s.seed, day, 3) < 60) {
			Resident m = men.get(roll(s.seed, day, 60) % men.size());
			for (int h = 19; h <= 20; h++)
				out.add(new Scene(MUSIC, m.uuid, null, h, Village.squareSpot(s, 8), s.culture == Culture.NORD ? net.mcreator.mythologyolenchik.decor.DecorBlocks.LIRA.asItem()
						: roll(s.seed, day, 61) % 2 == 0 ? net.mcreator.mythologyolenchik.decor.DecorBlocks.SKRYPKA.asItem() : net.mcreator.mythologyolenchik.decor.DecorBlocks.KOBZA.asItem()));
		}
		CACHE.put(s.id, new Day(day, out));
		return out;
	}

	/** Сценка, у якій цей житель саме зараз. */
	@Nullable
	public static Scene mine(Level l, Settlement s, UUID me, int hour) {
		for (Scene sc : today(l, s))
			if (sc.hour == hour && (me.equals(sc.a) || me.equals(sc.b)))
				return sc;
		return null;
	}

	// ------------------------------------------------------------------ ятки й торговий день

	/** Торговий день — середа. */
	public static boolean marketDay(Level l) {
		return Village.weekday(l) == 2;
	}

	/** Чи відкрита ятка i зараз. */
	public static boolean stallOpen(Level l, Settlement s, int i, int hour) {
		if (Village.isHoly(l, s.culture) || l.isRaining())
			return false;
		if (marketDay(l))
			return hour >= 8 && hour < 14;
		return hour >= 9 && hour < 13 && roll(s.seed, Village.day(l), 70 + i) < 45;
	}

	private static boolean trades(Profession p) {
		return p != Profession.PRIEST && p != Profession.INNKEEPER && p != Profession.TEACHER && p != Profession.SMITH && p != Profession.HOSTLER && p != Profession.CHUMAK
				&& p != Profession.KOBZAR && p != Profession.LIRNYK && p != Profession.GYPSY;
	}

	/** Хто сьогодні стоїть за яткою i (null — нікого). */
	@Nullable
	public static Resident vendor(Level l, Settlement s, int i) {
		List<Resident> c = new ArrayList<>();
		for (Resident r : adults(s))
			if (trades(r.profession))
				c.add(r);
		if (c.isEmpty())
			return null;
		long day = Village.day(l);
		// чотири різні продавці
		int start = roll(s.seed, day, 80) % c.size();
		return i < c.size() ? c.get((start + i * 7) % c.size()) : null;
	}

	/** Ятка, за якою стоїть цей житель (або -1). */
	public static int myStall(Level l, Settlement s, UUID me) {
		for (int i = 0; i < 4; i++) {
			Resident v = vendor(l, s, i);
			if (v != null && v.uuid.equals(me)) {
				for (int j = 0; j < i; j++) {
					Resident o = vendor(l, s, j);
					if (o != null && o.uuid.equals(me))
						return -1;
				}
				return i;
			}
		}
		return -1;
	}

	/** Товар за ремеслом продавця. */
	public static Item goods(Profession p, int k) {
		return switch (p) {
			case POTTER -> Items.FLOWER_POT;
			case WEAVER -> Items.WHITE_WOOL;
			case BEEKEEPER -> Items.HONEY_BOTTLE;
			case FISHER -> Items.COD;
			case COOPER -> Items.BARREL;
			case SHOEMAKER -> Items.LEATHER_BOOTS;
			case HERBALIST -> HomeContent.herbBundle;
			case MILLER -> Items.WHEAT;
			case SHEPHERD -> Items.WHITE_WOOL;
			default -> new Item[] {Items.BREAD, Items.EGG, Items.CARROT, Items.APPLE, Items.BEETROOT, Items.POTATO}[Math.floorMod(k, 6)];
		};
	}

	/** Що ще гукає продавець, коли покупця нема. */
	static final String[] CALLS = {"Підходьте, не минайте — дивитися не грошей коштує!", "Хто перший — тому дешевше!", "Ось товар — як намальований!",
			"Беріть, бо завтра не буде!", "Купіть, не пожалкуєте — мені ще й подякуєте!", "Ей, молодиці, а гляньте-но сюди!"};
	/** Торг: покупець — продавець. */
	static final String[][] HAGGLE = {{"Почім оце, {k}?", "Та майже задарма — для вас ще й скину."}, {"А дешевше не віддасте?", "Дешевше хіба в сусіда, та в нього й гірше."},
			{"Ох і дорого ж у вас!", "Дорого — бо добре. Гляньте, яке!"}, {"Скиньте трохи — візьму два!", "Ну, як два — то по руках!"},
			{"А воно часом не з вадою?", "Та яка вада! Мені ще мати казала: бери в мене — не прогадаєш."},
			{"Віддасте за півціни?", "За півціни — хіба пів і дам. Ну гаразд, гаразд, скину гріш."}};

	public static String cry(Item it) {
		if (it == Items.BREAD)
			return "Паляниці, ще теплі! Підходьте!";
		if (it == Items.EGG)
			return "Яйця свіжі, сьогоднішні!";
		if (it == Items.HONEY_BOTTLE)
			return "Мед липовий, гречаний — пробуйте!";
		if (it == Items.COD)
			return "Риба з ранку, ще хвостом б'є!";
		if (it == Items.FLOWER_POT)
			return "Глечики, горщики, макітри!";
		if (it == Items.WHITE_WOOL)
			return "Полотно біле, вовна м'яка!";
		if (it == Items.LEATHER_BOOTS)
			return "Чоботи — хоч до Києва дійдеш!";
		if (it == Items.BARREL)
			return "Діжки, барильця — на капусту, на огірки!";
		return "Підходьте, люди добрі, недорого віддам!";
	}

	// ------------------------------------------------------------------ шинок

	/** Чи піде цей житель сьогодні ввечері до шинку, і о котрій. -1 — ні. */
	public static int tavernHour(Level l, UUID me, boolean female, boolean elder) {
		long day = Village.day(l);
		int chance = female ? 10 : elder ? 15 : 33;
		if (Village.weekday(l) == 5 || Village.weekday(l) == 6)
			chance += 12;
		// вдача: любитель корчми — мало не щодня, побожний і самітник — рідко
		int t = Folk.traits(me);
		if ((t & Folk.TAVERN) != 0)
			chance += 35;
		if ((t & (Folk.PIOUS | Folk.LONER)) != 0)
			chance /= 3;
		if (rollFor(me, day, 1) >= chance)
			return -1;
		return 18 + rollFor(me, day, 2) % 3;
	}

	/** Чи нап'ється цей сьогодні. */
	public static boolean drunk(Level l, UUID me) {
		return rollFor(me, Village.day(l), 3) < 35;
	}

	/** Чи засне під тином (з тих, хто нап'ється). */
	public static boolean sleepsOut(Level l, UUID me) {
		return rollFor(me, Village.day(l), 4) < 35;
	}

	public static final String[] TOASTS = {"Будьмо!", "Гей, наливай, шинкарю!", "За здоров'я господарів!", "Щоб у хаті було, і в коморі не переводилось!", "Ну, будьмо — бо вже бували!",
			"За тих, хто в дорозі!"};
	public static final String[] QUARREL = {"Твоя курка знов у моїх грядках!", "А хто межу переорав, га?!", "Віддай мого серпа, що позичав на Петра!", "Та ти ж мені тин повалив!",
			"Не вчи мене жити, куме!"};
	public static final String[] GIFT_SAY = {"Тримай, сусідо, від нашого столу!", "Це вам, кумо, — бо ж ви нас виручили!", "Візьміть, не відмовляйтеся!"};
	public static final String[] THANKS = {"Ой, дякую, хай Бог вам дасть!", "Та нащо ж ви, ну дякую!", "Спасибі, сусідко!"};
}
