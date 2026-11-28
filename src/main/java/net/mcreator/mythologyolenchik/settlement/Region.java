package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.util.RandomSource;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.BoardQuests.Type;

import javax.annotation.Nullable;

import java.util.List;
import java.util.ArrayList;

/**
 * Округа: кожне село має свої клопоти — не всі справи бувають в одному селі. Яке село чим живе, визначає його зерно
 * (тож це відомо й про ще не відвідане село). Люди знають сусідів по шляху й кажуть, де що діється: назву, бік світу
 * й скільки йти.
 */
public final class Region {
	private Region() {
	}

	/** Справи, що бувають не в кожному селі (решта — звичайні: принести, нечисть, оголошення). */
	static final Type[] LOCAL = {Type.LETTER, Type.WATCH, Type.SALT, Type.FENCE, Type.COW, Type.HARVEST, Type.CHILD, Type.TOLOKA};

	/** Чи буває така справа в селі з цим зерном (у кожному селі — 3–5 із восьми «своїх» справ). */
	public static boolean offers(long seed, Type t) {
		int k = -1;
		for (int i = 0; i < LOCAL.length; i++)
			if (LOCAL[i] == t)
				k = i;
		if (k < 0)
			return true;
		RandomSource r = RandomSource.create(seed * 0x9E3779B97F4A7C15L + 1234567L);
		// перетасувати вісім справ, перші n — цього села
		int[] order = {0, 1, 2, 3, 4, 5, 6, 7};
		for (int i = order.length - 1; i > 0; i--) {
			int j = r.nextInt(i + 1), x = order[i];
			order[i] = order[j];
			order[j] = x;
		}
		int n = 3 + r.nextInt(3);
		for (int i = 0; i < n; i++)
			if (order[i] == k)
				return true;
		return false;
	}

	/** Що в тому селі діється (для чуток). */
	static String happening(Type t) {
		return switch (t) {
			case LETTER -> "ждуть вістей від родичів — хто б листа заніс";
			case WATCH -> "ночами нечисть під тинами ходить, шукають, хто б ніч постеріг";
			case SALT -> "шинкар сіль замовляє, бо своєї нема";
			case FENCE -> "буря тини повалила, кози в городах";
			case COW -> "корова зірвалася з прив'язі й пішла в поле";
			case HARVEST -> "жнива, а рук бракує";
			case CHILD -> "дитина в лісі загубилася, вся громада шукає";
			case TOLOKA -> "толоку скликають — будуватимуть";
			case HUNT -> "нечисть під селом лазить";
			default -> "громаді помічник потрібен";
		};
	}

	/** Чутка про сусіднє село: де воно й що там діється; null — сусідів ще не знаємо. */
	@Nullable
	static String rumour(SettlementData data, Settlement s, RandomSource r) {
		List<Roads.Neighbour> ns = Roads.neighbours(data, s);
		if (ns.isEmpty())
			return null;
		Roads.Neighbour n = ns.get(r.nextInt(Math.min(3, ns.size())));
		Type what = null;
		if (n.settlement() != null) {
			// справжнє оголошення з їхньої дошки
			List<Type> open = new ArrayList<>();
			for (BoardQuests.Quest q : n.settlement().quests)
				if (q.taker == null && q.type != Type.NOTICE && q.type != Type.HOUSE && q.type != Type.RESTORE)
					open.add(q.type);
			if (!open.isEmpty())
				what = open.get(r.nextInt(open.size()));
		}
		if (what == null) {
			List<Type> theirs = new ArrayList<>();
			for (Type t : LOCAL)
				if (offers(n.seed(), t) && !offers(s.seed, t))
					theirs.add(t);
			if (theirs.isEmpty())
				for (Type t : LOCAL)
					if (offers(n.seed(), t))
						theirs.add(t);
			what = theirs.isEmpty() ? Type.HUNT : theirs.get(r.nextInt(theirs.size()));
		}
		String where = "у селищі " + n.name() + " (" + n.dir() + ", кроків за " + n.dist() + (n.road() ? ", чумацьким шляхом" : "") + ")";
		return switch (r.nextInt(3)) {
			case 0 -> "Кажуть, " + where + " " + happening(what) + ".";
			case 1 -> "Був я " + where + ": " + happening(what) + ". Може, тобі там знайдеться робота.";
			default -> "Кум переказував, що " + where + " " + happening(what) + ".";
		};
	}

	/** Куди йти: «Вербівка — на схід, кроків за 600, чумацьким шляхом». */
	static String roadsFrom(SettlementData data, Settlement s) {
		List<String> to = new ArrayList<>();
		for (Roads.Neighbour n : Roads.neighbours(data, s))
			if (n.road())
				to.add(n.say());
		return to.isEmpty() ? "" : "Від нас шляхи ведуть: " + String.join("; ", to) + ".";
	}
}
