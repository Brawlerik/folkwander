package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.quest.Adventurer;
import net.mcreator.mythologyolenchik.quest.Adventurer.Spell;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * Короткі уроки ступеня I для всіх п'яти шкіл (документ «Прогресія», III.1). Одна сцена — два кроки розмови:
 * «попросити науки» → вчитель пояснює (і, де треба, просить принести дрібницю); «зробити за ним» → замовляння вивчено.
 * Джерела не єдині — у кожної школи два різні вчителі (знахарка / мельник / коваль / ткач), Зрушення ще й дає
 * розбуджений велетень. Слова замовлянь — ігрова версія, не етнографічний запис.
 */
final class WindLesson {
	static final int BASE = 290;
	private static final String KEY = "MOLesson", AT = "MOLessonAt", WHICH = "MOLessonSpell";

	private record Lesson(Spell spell, Profession[] teachers, String askLabel, String doLabel, Item need, int count, String ask, String done) {}

	private static final Lesson[] LESSONS = {
		new Lesson(Spell.WIND, new Profession[] {Profession.HERBALIST, Profession.MILLER}, "Попросити науки: слово, яке слухає вітер", "Промовити слово за ним",
				null, 0,
				"Вітер — він не слуга, він сусід. Його не кличуть, до нього озиваються. Стань рівно, видихни все, що в грудях, і скажи тихо, як дитині: "
						+ "«Вітре-братику, не ламай, а розвій — дмухни, куди я гляну». Скажеш від серця — послухає. Скажеш зі злом — і пір'їнки не зрушить. Ну, повторюй.",
				"Чуєш, як потягнуло по ногах? Це він тобі відповів. Знай міру: вітер втомлюється, і ти з ним. Вогонь ним приб'єш, курку з городу зженеш, "
						+ "а людину без діла не чіпай. Як підростеш у мандрах — навчишся й сам на ньому підстрибувати."),
		new Lesson(Spell.EMBER, new Profession[] {Profession.HERBALIST, Profession.SMITH}, "Попросити науки: жаринка в долоні", "Подмухати на жарину",
				Items.CANDLE, 1,
				"Вогонь сидить у всьому сухому, тільки спить. Принеси свічку — на ній і вчитимемось. Зложи долоні човником, наче несеш жарину з сусідської печі, "
						+ "і шепни: «Жаринко-сестрице, прокинься, та не розгорайся понад міру». Свічка — то початок, стріху так не палять.",
				"Бач, ґнотик зайнявся, а ти й кресала не торкнувся. Тепер знаєш, як будити жар: свічку, багаття. Більшого навчишся потім — і лід розтопиш, "
						+ "і павутину спалиш. Але як серце гаряче — спершу остудись, а тоді вже жар клич."),
		new Lesson(Spell.BIND, new Profession[] {Profession.WEAVER, Profession.HERBALIST}, "Попросити науки: вузлик-путо", "Зав'язати вузол за ним",
				Items.STRING, 3,
				"Путо — не мотузка, а слово, зав'язане вузлом. Дай три нитки — сплетемо. Вузол такий: раз — за себе, два — за того, кого спиняєш, "
						+ "три — щоб відпустити, як прийде час. Без третього вузла не в'яжи ніколи, бо путо й тебе прив'яже.",
				"Ось так, затягнуто. Тепер, як кинеш цей вузлик поглядом — звір чи лиха людина стане, наче в смолі. Ненадовго. Підростеш — і двері, "
						+ "й важіль притримаєш. Та пам'ятай третій вузол."),
		new Lesson(Spell.SHIFT, new Profession[] {Profession.MILLER, Profession.SMITH}, "Попросити науки: як зрушити вагу", "Штовхнути, як він показав",
				null, 0,
				"Жорно важить, як віл, а я його сам перевертаю. Не силою — вагу треба вмовити. Стань боком, впрись не руками, а думкою, "
						+ "і скажи: «Не тобі лежати, а мені йти». Камінь не любить, як його змушують, а як просять — іде.",
				"Відчув, як воно під долонею зрушило? Тепер ти легке штовхнеш — віз, човен, вагонетку, річ, що закотилась. Важке потім, як навчишся бачити, "
						+ "де в камені опора."),
		new Lesson(Spell.WARD, new Profession[] {Profession.HERBALIST, Profession.PRIEST}, "Попросити науки: обережне коло", "Обійти коло зі свічками",
				Items.CANDLE, 3,
				"Коло — найстаріший захист. Принеси три свічки. Обійдеш за сонцем тричі, не оглядаючись, і щоразу кажи: «Що за колом — те не моє, "
						+ "що в колі — те не твоє». Нечисть кола не переступає, поки свічки не дотліють у твоїй пам'яті.",
				"Замкнулося. Тепер, де б ти не став на ночівлю, можеш обвести себе. Звичайна нечисть не зайде, а велике лихо — то вже інша розмова. "
						+ "З часом і поріг хати так замкнеш."),
	};

	private WindLesson() {
	}

	private static Lesson offered(ServerPlayer sp, SettlerEntity e) {
		for (Lesson l : LESSONS)
			if (Adventurer.tier(sp, l.spell) <= 0)
				for (Profession t : l.teachers)
					if (e.profession() == t)
						return l;
		return null;
	}

	/** Додає пункт розмови, якщо цей NPC може чогось навчити. */
	static void options(ServerPlayer sp, SettlerEntity e, ListTag opts) {
		if (e.isWanderer() || e.child())
			return;
		Lesson l = offered(sp, e);
		if (l == null)
			return;
		boolean started = started(sp, e, l);
		Services.opt(opts, started ? l.doLabel : l.askLabel, BASE + l.spell.ordinal() * 2 + (started ? 1 : 0));
	}

	static boolean handles(int a) {
		return a >= BASE && a < BASE + LESSONS.length * 2;
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		Lesson l = LESSONS[(a - BASE) / 2];
		if (e.isWanderer() || e.child() || Adventurer.tier(sp, l.spell) > 0 || offered(sp, e) != l)
			return;
		if ((a - BASE) % 2 == 0)
			ask(sp, e, l);
		else if (started(sp, e, l))
			finish(sp, e, l);
	}

	private static boolean started(ServerPlayer sp, SettlerEntity e, Lesson l) {
		var t = sp.getPersistentData();
		return t.hasUUID(KEY) && t.getUUID(KEY).equals(e.getUUID()) && t.getInt(WHICH) == l.spell.ordinal()
				&& sp.level().getGameTime() - t.getLong(AT) < 12000;
	}

	private static void ask(ServerPlayer sp, SettlerEntity e, Lesson l) {
		var t = sp.getPersistentData();
		t.putUUID(KEY, e.getUUID());
		t.putLong(AT, sp.level().getGameTime());
		t.putInt(WHICH, l.spell.ordinal());
		Dialogue.open(sp, e, l.ask);
	}

	private static void finish(ServerPlayer sp, SettlerEntity e, Lesson l) {
		if (l.need != null && !sp.isCreative()) {
			if (sp.getInventory().countItem(l.need) < l.count) {
				Dialogue.open(sp, e, "Без того, що я просив, не вийде. Принеси: " + new ItemStack(l.need).getHoverName().getString() + " ×" + l.count + ".");
				return;
			}
			int left = l.count;
			for (int i = 0; i < sp.getInventory().getContainerSize() && left > 0; i++) {
				ItemStack st = sp.getInventory().getItem(i);
				if (st.is(l.need)) {
					int take = Math.min(left, st.getCount());
					st.shrink(take);
					left -= take;
				}
			}
		}
		var t = sp.getPersistentData();
		t.remove(KEY);
		t.remove(AT);
		t.remove(WHICH);
		scene(sp, l.spell);
		Adventurer.learn(sp, l.spell);
		Adventurer.award(sp, "lesson_" + l.spell.id, 60);
		Dialogue.open(sp, e, l.done);
		sp.sendSystemMessage(Component.literal("§7Клавіші (Налаштування → Керування): §fG§7 — обрати замовляння, §fR§7 — промовити. Опис ступенів — у записнику, «Замовляння»."));
	}

	/** Те саме вивчення без розмови — для інших джерел (розбуджений велетень, рукописи). */
	static void teach(ServerPlayer sp, Spell spell, String why) {
		if (Adventurer.tier(sp, spell) > 0)
			return;
		scene(sp, spell);
		Adventurer.learn(sp, spell);
		Adventurer.award(sp, "lesson_" + spell.id, 60);
		sp.sendSystemMessage(Component.literal("§7" + why));
	}

	private static void scene(ServerPlayer sp, Spell spell) {
		ServerLevel level = sp.serverLevel();
		Vec3 c = sp.position();
		ParticleOptions fx = switch (spell) {
			case EMBER -> ParticleTypes.FLAME;
			case BIND, WARD -> ParticleTypes.ENCHANT;
			case SHIFT -> ParticleTypes.CRIT;
			default -> ParticleTypes.CLOUD;
		};
		for (int i = 0; i < 28; i++) {
			double a = i * Math.PI * 2 / 14, r = 1.2 + (i % 3) * .35, y = i * .07;
			level.sendParticles(fx, c.x + Math.cos(a) * r, c.y + .2 + y, c.z + Math.sin(a) * r, 1, 0, .02, 0, .02);
		}
		level.playSound(null, sp.blockPosition(), spell == Spell.EMBER ? SoundEvents.FIRECHARGE_USE : spell == Spell.WIND ? SoundEvents.ENDER_DRAGON_FLAP
				: SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, .5F, 1.4F);
		level.playSound(null, sp.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, .8F, .7F);
	}
}
