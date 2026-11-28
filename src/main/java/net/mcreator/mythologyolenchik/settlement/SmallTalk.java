package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Розмови сусідів: не окремі фрази навмання, а обмін — один починає, другий відповідає саме на це, часом перший ще
 * докине слово. І лише про те, що справді є в селі: про поросят — коли є свині, про шинок — коли є шинок.
 */
final class SmallTalk {
	private SmallTalk() {
	}

	static final int PIG = 1, COW = 2, SHEEP = 4, HEN = 8, HORSE = 16, TAVERN = 32, MILL = 64, SMITHY = 128, CHURCH = 256, FAIR = 512, SCHOOL = 1024, RAIN = 2048,
			MORNING = 4096, EVENING = 8192, UKR = 16384, DRY = 32768, WELL = 65536;

	/** Початок розмови й відповіді на нього: кожна відповідь — {що каже другий} або {що каже другий, що докидає перший}. */
	record Exchange(int need, String opener, String[][] replies) {
	}

	/** Вибрана розмова: три репліки (третьої може й не бути). */
	record Lines(String opener, String reply, @Nullable String closer) {
	}

	private static final List<Exchange> ALL = new ArrayList<>();

	private static void x(int need, String opener, String[]... replies) {
		ALL.add(new Exchange(need, opener, replies));
	}

	private static String[] r(String reply) {
		return new String[] {reply};
	}

	private static String[] r(String reply, String closer) {
		return new String[] {reply, closer};
	}

	static {
		x(PIG, "Моя льоха знов опоросилася, {k}! Восьмеро рожевеньких.", r("Ото добре! На Різдво буде ковбаса.", "Еге ж, як вигодую."),
				r("Гляди, щоб не поприщемлювала, вона в тебе важка.", "Та вже соломки свіжої {підстелив/підстелила}."));
		x(PIG, "Свиня мені знов город підрила, бодай їй!", r("Кільце їй у п'ятак вставити треба, {k}.", "От завтра й вставлю."), r("Ха-ха! То вона по картоплю ходила."));
		x(COW, "Корова наша щось молока мало дає...", r("А ти їй буряка дай, {k}, та води теплої.", "Спробую, спасибі за раду."),
				r("Може, трава не та. Жени на луку за річку."), r("Чи не наврочив хто? Свяченою водою покропи.", "Та вже {кропив/кропила}..."));
		x(COW, "Наша Зірка вчора отелилася — бичок, рудий-рудий!", r("Хай росте здоровий! Буде віл на всю околицю.", "Дай Боже."), r("Могорич з тебе, {k}!", "Ха-ха! Буде, буде."));
		x(HEN, "Кури несуться — щодня по кошику яєць!", r("Ото б мені так! Мої десь у кропиві ховають."), r("Продай мені десяток на паску.", "Приходь, {k}, відкладу."));
		x(HEN, "Сусідка знов курей через межу пустила.", r("А ти тин вищий постав."), r("Свари її, {k}, бо вигребуть грядки.", "Та вже {сварився/сварилася}, а толку..."));
		x(SHEEP, "Пора вже овець стригти — вовни наберемо на свитки.", r("Кличте мене, я ножиці {наточив/наточила}.", "От і добре, вдвох швидше."), r("Еге ж, бо зима не за горами."));
		x(HORSE | SMITHY, "Кінь у мене кульгає, треба до коваля вести.", r("Веди, наш коваль підкує так, що й до Києва дійде.", "Завтра зранку й поведу."),
				r("Глянь, чи не цвях у копито вліз."));
		x(HORSE, "Бачили, {k}, які коні в людей у нас? Як змії!", r("Еге ж, вороний особливо — аж вилискує."), r("Де нам ті коні... Я й на волах доїду.", "Ха-ха! Волами повільніше, та певніше."));
		x(TAVERN, "Ходімо ввечері до шинку, {k}? Кажуть, корчмар свіжу медовуху виставив.", r("Ой, мене жінка не пустить...", "Ну, як {знаєш/знаєш}."),
				r("А чом би й ні! Тільки ненадовго.", "Ото й домовились."));
		x(TAVERN, "Учора в шинку такого {наслухався/наслухалася} — і сміх, і гріх.", r("Ну-ну, розказуй, {k}!", "Та потім, як людей менше буде."), r("Менше б ти туди ходив."));
		x(MILL, "{Возив/Возила} учора зерно на вітряк — мірошник змолов, як пух.", r("Бо в нього жорна нові."), r("А з мене мірки взяв більше, ніж треба!", "Та він такий, своє не впустить."));
		x(SMITHY, "Коваль мені сокиру нагострив — аж волосину ріже!", r("Добрий у нас коваль, що й казати."), r("Скажи, хай і мені серп поправить.", "Скажу, {k}."));
		x(CHURCH | UKR, "Батюшка в неділю так казав, що аж баби плакали.", r("Еге ж, я теж сльозу {пустив/пустила}."), r("А я {задрімав, грішний/задрімала, грішна}...", "Ха-ха! Гляди, щоб піп не побачив!"));
		x(FAIR, "Кажуть, на ярмарку силач гирю одною рукою тримав!", r("Бреше, мабуть.", "{Сам бачив/Сама бачила}, от тобі хрест!"), r("Треба й собі піти поглянути."));
		x(FAIR, "А ціни на ярмарку — не підступишся!", r("Еге ж, за горщик як за корову правлять."), r("Торгуйся, {k}, — то й скинуть.", "Та я вже й так {торгувався/торгувалася} до хрипоти."));
		x(SCHOOL, "Мій малий уже в школі букви вчить.", r("Ото розумака буде! Писарем стане.", "Дай Боже."), r("Аби не бешкетував там.", "Та де там, він тихий."));
		x(WELL, "Вода в криниці цього року — як сльоза!", r("Бо весною чистили, усім кутком."), r("А в нашій щось мулом відгонить.", "То треба й вашу почистити."));
		x(RAIN, "Ото ж ллє — хоч би сіно не погнило.", r("Та я своє вчора під повітку {склав/склала}."), r("Дощ — то й добре, городина піде."));
		x(DRY, "Дощу б треба, {k}, бо город посох.", r("Носимо воду відрами, аж плечі болять."), r("Бабця казала — на тім тижні буде.", "Дай Боже, щоб не збрехала."));
		x(MORNING, "Доброго ранку, {k}! Рано ж ви сьогодні.", r("Хто рано встає, тому Бог дає!"), r("Та півень розбудив, горлає ж!", "Ха-ха! То він у вас за годинника."));
		x(EVENING, "Вечоріє... Ох і {натомився/натомилася} я сьогодні.", r("Сідай, {k}, перепочинь.", "Та й сяду."), r("Завтра ще більше роботи буде."));
		x(0, "Треба б тин полатати, та руки ніяк не дійдуть.", r("Кличте, {k}, поможу.", "Спасибі, за мною не пропаде!"), r("Отак і в мене — роботи на трьох."));
		x(0, "Ой, {k}, у нас домовик завівся — то ложку сховає, то борщ пересолить!", r("Ти йому молочка постав на ніч, і вгомониться.", "Поставлю, спасибі."),
				r("Ха-ха! То, мабуть, твій чоловік борщ солив."));
		x(0, "Чи чули, {k}? Кажуть, баба-яга знов у лісі хату переставила!", r("Господи, не кажи на ніч!"), r("Бабині казки. Я в тім лісі щодня буваю.", "Гляди, щоб не вскочив до неї."));
		x(0, "Тиждень уже кум до мене не заходить — чи не образився?", r("Та він, мабуть, у полі з ранку до ночі."), r("Піди {сам/сама} до нього з глечиком — і помиритесь.", "А й правда, піду."));
		x(0, "Як там ваша бабуся, {k}? Чи вже не хворіє?", r("Слава Богу, вже по хаті ходить.", "Ото добре."), r("Та кашляє ще... травами напуваємо.", "Хай одужує."));
		x(0, "Чумаки, кажуть, скоро сіль привезуть.", r("От і добре, бо в мене вже зовсім мало."), r("Аби не задорого правили.", "Еге ж, торік аж зуби скрипіли."));
		x(0, "А ви чули, хто на Миколу сватів засилає?", r("Ну-ну, кажи, хто?", "Не скажу, бо то ще секрет!"), r("Знаю, знаю, та мовчу.", "Ха-ха! Ото {хитрий/хитра}!"));
		x(0, "Цього року жито вродило — аж колосся гнеться.", r("Аби погода до жнив дотримала."), r("Еге ж, буде хліба вдосталь.", "Дай Боже."));
	}

	/** Що є довкола цього жителя (тварини, будівлі, погода, пора дня). */
	static int context(SettlerEntity e, ServerLevel l, @Nullable Settlement s) {
		int m = 0;
		// про худобу — лише про свою: «моя льоха» каже той, у чиєму дворі (чи в чиїй частці череди) вона є
		int home = e.homeIndex();
		for (Animal a : l.getEntitiesOfClass(Animal.class, e.getBoundingBox().inflate(64, 16, 64))) {
			if (s == null || home < 0 || Atmosphere.owner(a, s) != home)
				continue;
			if (a instanceof Pig)
				m |= PIG;
			else if (a instanceof Cow)
				m |= COW;
			else if (a instanceof Sheep)
				m |= SHEEP;
			else if (a instanceof Chicken)
				m |= HEN;
			else if (a instanceof AbstractHorse)
				m |= HORSE;
		}
		if (s != null)
			for (Building b : s.buildings)
				m |= switch (b.type()) {
					case TAVERN -> TAVERN;
					case MILL -> MILL;
					case SMITHY -> SMITHY;
					case SHRINE, BELFRY -> CHURCH;
					case FAIR -> FAIR;
					case SCHOOL -> SCHOOL;
					case WELL -> WELL;
					default -> 0;
				};
		m |= l.isRaining() ? RAIN : DRY;
		long t = l.getDayTime() % 24000;
		if (t < 2500)
			m |= MORNING;
		if (t > 11000 && t < 13500)
			m |= EVENING;
		if (e.culture().ukrainian)
			m |= UKR;
		return m;
	}

	/** Вибрати розмову: спершу ті, що про справжнє довкола (з умовою), часом — загальні. */
	static Lines pick(int ctx, RandomSource r, String kToPartner, String kToMe, boolean meFemale, boolean partnerFemale) {
		List<Exchange> special = new ArrayList<>(), plain = new ArrayList<>();
		for (Exchange x : ALL)
			if ((x.need() & ctx) == x.need())
				(x.need() == 0 ? plain : special).add(x);
		List<Exchange> from = !special.isEmpty() && (plain.isEmpty() || r.nextInt(3) != 0) ? special : plain;
		Exchange x = from.get(r.nextInt(from.size()));
		String[] rep = x.replies()[r.nextInt(x.replies().length)];
		return new Lines(sex(x.opener().replace("{k}", kToPartner), meFemale), sex(rep[0].replace("{k}", kToMe), partnerFemale),
				rep.length > 1 ? sex(rep[1].replace("{k}", kToPartner), meFemale) : null);
	}

	private static final java.util.regex.Pattern SEX = java.util.regex.Pattern.compile("\\{([^/{}]*)/([^/{}]*)\\}");

	/** {чоловіче/жіноче} — за тим, хто каже. */
	static String sex(String s, boolean female) {
		return SEX.matcher(s).replaceAll(m -> java.util.regex.Matcher.quoteReplacement(female ? m.group(2) : m.group(1)));
	}
}
