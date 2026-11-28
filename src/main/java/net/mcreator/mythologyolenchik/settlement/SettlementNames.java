package net.mcreator.mythologyolenchik.settlement;

import java.util.Set;

/**
 * Назви селищ — у кожного народу свої. Українські мають рід (f — жін., n — сер., m — чол., p — множ.),
 * щоб для повторів додавати «Нова / Нове / Новий / Нові».
 */
public final class SettlementNames {
	private SettlementNames() {
	}

	private static final String[] NADDNIPRO = {"Вербівка:f", "Вишневе:n", "Калинівка:f", "Диканька:f", "Сорочинці:p", "Решетилівка:f", "Опішня:f", "Яблунівка:f",
			"Тополине:n", "Кобеляки:p", "Хорол:m", "Глобине:n", "Гадяч:m", "Козельщина:f", "Маячка:f", "Гусинці:p", "Ковалівка:f", "Чорнухи:p", "Лохвиця:f",
			"Біликі:p", "Шишаки:p", "Яреськи:p", "Кривохатки:p", "Шилівка:f", "Мачухи:p", "Зіньківка:f", "Великі Сорочинці:p", "Соснівка:f", "Зелене:n"};
	private static final String[] POLISSIA = {"Озерне:n", "Ракитне:n", "Березне:n", "Дубровиця:f", "Лугини:p", "Зарічне:n", "Любешів:m", "Шацьк:m", "Олевськ:m",
			"Народичі:p", "Поліське:n", "Борове:n", "Журавлине:n", "Глушиця:f", "Боровиця:f", "Ратне:n", "Висоцьк:m", "Мульчиці:p", "Остки:p", "Кухітська Воля:f",
			"Вільхівка:f", "Сосновка:f", "Мохове:n", "Болотне:n", "Дубчиці:p"};
	private static final String[] HUTSUL = {"Верховина:f", "Криворівня:f", "Ворохта:f", "Яремче:n", "Косів:m", "Кути:p", "Шешори:p", "Жаб'є:n", "Ясіня:f", "Бистрець:m",
			"Дземброня:f", "Красноїлля:n", "Соколівка:f", "Буковець:m", "Річка:f", "Кривопілля:n", "Голови:p", "Буркут:m", "Перехресне:n", "Довгопілля:n",
			"Устеріки:p", "Розтоки:p", "Ільці:p", "Черемошне:n", "Яворів:m"};
	private static final String[] PODILLIA = {"Бакота:f", "Сатанів:m", "Шаргород:m", "Ямпіль:m", "Мурафа:f", "Буша:f", "Лядова:f", "Стіна:f", "Жванець:m", "Кудринці:p",
			"Китайгород:m", "Немирів:m", "Брацлав:m", "Печера:f", "Сокілець:m", "Липовець:m", "Вербка:f", "Струга:f", "Зіньків:m", "Лука-Барська:f",
			"Виноградне:n", "Садове:n", "Кам'янка:f", "Яришів:m"};
	private static final String[] STEP = {"Покровське:n", "Олешки:p", "Великий Луг:m", "Чумацьке:n", "Степове:n", "Ковильне:n", "Тернівка:f", "Новоселиця:f", "Солоне:n",
			"Курганне:n", "Вітрове:n", "Широке:n", "Кринички:p", "Чаплинка:f", "Асканія:f", "Самарка:f", "Вовча Балка:f", "Дике Поле:n", "Козацьке:n",
			"Січове:n", "Таврійське:n", "Кам'яна Могила:f", "Сірогози:p"};
	private static final String[] TATAR = {"Коккоз", "Ускют", "Улу-Узень", "Демерджі", "Кучук-Ламбат", "Арпат", "Туак", "Шума", "Корбекуль", "Бююк-Озенбаш",
			"Кучук-Озенбаш", "Кокташ", "Ташли", "Сарабуз", "Карасу", "Акшеих", "Біюк-Янкой", "Отуз", "Суук-Су", "Таракташ", "Капсихор", "Мангуш", "Бешуй",
			"Коуш", "Улаклі", "Ісар", "Кокей", "Албат"};
	private static final String[] NORD = {"Фьєльвік", "Скогхейм", "Ісдал", "Ульвстад", "Ревнес", "Сноргейм", "Бьорквік", "Гримстад", "Ліндгольм", "Тролльдал",
			"Ейкеланн", "Фроствік", "Стейнвік", "Сольхейм", "Ормсунд", "Кальдбакк", "Гравдаль", "Ярнвік", "Скейде", "Нордгейм", "Ульфсбю", "Хвітстад"};

	private static final String[] PODUNAVYA = {"Вилкове:n", "Кілія:f", "Приморське:n", "Ізмаїл:m", "Рені:n", "Жебріяни:p", "Шевченкове:n", "Лиман:m",
			"Плавні:p", "Очеретянка:f", "Рибальське:n", "Кефалівка:f", "Дунайка:f", "Стара Некрасівка:f", "Мирне:n", "Озерне Гирло:n", "Розкішне:n",
			"Чапля:f", "Сага:f", "Ловецьке:n"};

	private static String[] list(Culture c) {
		return switch (c) {
			case NADDNIPRO -> NADDNIPRO;
			case POLISSIA -> POLISSIA;
			case HUTSUL -> HUTSUL;
			case PODILLIA -> PODILLIA;
			case STEP -> STEP;
			case TATAR -> TATAR;
			case NORD -> NORD;
			case PODUNAVYA -> PODUNAVYA;
		};
	}

	/** Вільна назва: спершу з переліку (починаючи з місця, яке дає seed), потім «Нова …», потім із номером. */
	public static String pick(Culture c, long seed, Set<String> used) {
		String[] names = list(c);
		int start = (int) Math.floorMod(seed, (long) names.length);
		for (int pass = 0; pass < 3; pass++) {
			for (int i = 0; i < names.length; i++) {
				String raw = names[(start + i) % names.length];
				String name = variant(c, raw, pass);
				if (!used.contains(name))
					return name;
			}
		}
		return plain(names[start]) + " " + (used.size() + 1);
	}

	private static String plain(String raw) {
		int i = raw.indexOf(':');
		return i < 0 ? raw : raw.substring(0, i);
	}

	private static String variant(Culture c, String raw, int pass) {
		String name = plain(raw);
		if (pass == 0)
			return name;
		if (c == Culture.TATAR)
			return (pass == 1 ? "Яни-" : "Ескі-") + name;
		if (c == Culture.NORD)
			return (pass == 1 ? "Ню-" : "Нордре-") + name;
		char g = raw.indexOf(':') < 0 ? 'f' : raw.charAt(raw.length() - 1);
		if (pass == 1)
			return (g == 'n' ? "Нове " : g == 'm' ? "Новий " : g == 'p' ? "Нові " : "Нова ") + name;
		return (g == 'n' ? "Мале " : g == 'm' ? "Малий " : g == 'p' ? "Малі " : "Мала ") + name;
	}
}
