package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.util.RandomSource;

/** Імена й прізвища жителів кожного народу. */
public final class PeopleNames {
	private PeopleNames() {
	}

	private static final String[] UA_M = {"Остап", "Тарас", "Микола", "Петро", "Іван", "Василь", "Грицько", "Омелько", "Степан", "Данило", "Андрій", "Семен", "Охрім", "Панас",
			"Явтух", "Марко", "Ничипір", "Левко", "Карпо", "Опанас", "Федір", "Корній", "Захар", "Трохим"};
	private static final String[] UA_F = {"Оксана", "Солоха", "Параска", "Одарка", "Ганна", "Мотря", "Христя", "Катерина", "Марина", "Ївга", "Горпина", "Килина", "Явдоха",
			"Настя", "Уляна", "Галя", "Марічка", "Дарина", "Олеся", "Ярина", "Хівря", "Палажка", "Текля", "Орися"};
	private static final String[] UA_S = {"Шевченко", "Коваленко", "Бондаренко", "Ткаченко", "Кравченко", "Мельник", "Олійник", "Гончаренко", "Довгань", "Нечипоренко", "Сорока",
			"Вовк", "Гребінка", "Перебийніс", "Козак", "Бублик", "Галушко", "Дзюба", "Чумак", "Лисенко", "Ripa", "Зозуля", "Голуб", "Кобзар", "Сірко", "Деркач"};
	private static final String[] HU_M = {"Іванко", "Юра", "Дмитро", "Микола", "Палій", "Олекса", "Михайло", "Петро", "Василь", "Штефан", "Андрій", "Миколай"};
	private static final String[] HU_F = {"Марічка", "Параска", "Палагна", "Анна", "Марія", "Олена", "Василина", "Катерина", "Юстина", "Ганя", "Докія", "Розалія"};
	private static final String[] HU_S = {"Палійчук", "Гутенюк", "Шкрібляк", "Мойсюк", "Кузьмак", "Кощук", "Петрук", "Миронюк", "Грицюк", "Бойчук", "Гуцуляк", "Довбуш"};
	private static final String[] TA_M = {"Мустафа", "Решат", "Ельдар", "Сейтумер", "Ісмаїл", "Асан", "Абдулла", "Нариман", "Енвер", "Ремзі", "Ілмі", "Бекір", "Ахмет", "Сеїт"};
	private static final String[] TA_F = {"Джеміле", "Ленуре", "Айше", "Мерьєм", "Зера", "Ельмаз", "Сафіє", "Шефіка", "Фатьма", "Есма", "Алие", "Гульнара", "Зейнеп", "Ніяра"};
	private static final String[] TA_S = {"огли", "кизи"};
	private static final String[] NO_M = {"Ейнар", "Бйорн", "Харальд", "Ульф", "Сігурд", "Торстейн", "Гуннар", "Ліф", "Рагнар", "Свен", "Арне", "Ойвінд", "Ерік", "Трюгве"};
	private static final String[] NO_F = {"Сігрід", "Інгрід", "Астрід", "Гудрун", "Фрея", "Хельга", "Сольвейг", "Ранвейг", "Тора", "Гейрід", "Ліва", "Ібен", "Кая", "Рагнхільд"};

	private static String pick(String[] a, RandomSource r) {
		return a[r.nextInt(a.length)];
	}

	public static String first(Culture c, boolean female, RandomSource r) {
		return switch (c) {
			case HUTSUL -> pick(female ? HU_F : HU_M, r);
			case TATAR -> pick(female ? TA_F : TA_M, r);
			case NORD -> pick(female ? NO_F : NO_M, r);
			default -> pick(female ? UA_F : UA_M, r);
		};
	}

	/** Прізвище родини (для татар — ім'я батька, для північан — по батькові). */
	public static String family(Culture c, RandomSource r) {
		return switch (c) {
			case HUTSUL -> pick(HU_S, r);
			case TATAR -> pick(TA_M, r);
			case NORD -> pick(NO_M, r);
			default -> {
				String s = pick(UA_S, r);
				yield s.equals("Ripa") ? "Ріпа" : s;
			}
		};
	}

	public static String full(Culture c, String first, String family, boolean female) {
		return switch (c) {
			case TATAR -> first + " " + family + (female ? " кизи" : " огли");
			case NORD -> first + " " + family + (female ? "сдоттір" : "сон");
			default -> {
				if (female && family.endsWith("ий"))
					yield first + " " + family.substring(0, family.length() - 2) + "а";
				yield first + " " + family;
			}
		};
	}
}
