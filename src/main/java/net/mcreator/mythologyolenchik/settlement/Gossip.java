package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Плітки: житель пам'ятає, що бачив сам (хтось помер, хтось гостинця приніс, нова родина приїхала, сусіди
 * посварилися) і що йому розказали. У розмові ділиться тим, чого співрозмовник ще не знає, — і той уже переказує
 * далі «кажуть, ...». Новина забувається за три дні. Слухач реагує за настроєм новини: сміється, хреститься,
 * ахає, киває.
 */
public final class Gossip {
	private Gossip() {
	}

	public static final int CALM = 0, GLAD = 1, SAD = 2, SHOCK = 3;
	/** Скільки пам'ятає новину (тіки) — три доби. */
	static final long FORGET = 72000;
	private static final int MAX = 10;

	/** Новина: про що (щоб не дублювати), текст, коли сталася, настрій, чи чув від інших (а не бачив сам). */
	public record News(String topic, String text, long time, int mood, boolean heard) {
	}

	/** Усі жителі поруч (в радіусі r) бачили подію. */
	public static void witness(ServerLevel l, Vec3 at, double r, String topic, String text, int mood) {
		long now = l.getGameTime();
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(r),
				x -> !x.ghost() && !x.corpse() && x.distanceToSqr(at) < r * r))
			learn(e, new News(topic, text, now, mood, false));
	}

	static void learn(SettlerEntity e, News n) {
		List<News> m = e.news;
		for (int i = 0; i < m.size(); i++)
			if (m.get(i).topic().equals(n.topic())) {
				if (!m.get(i).heard() || n.heard())
					return; // уже знає (і краще — бачив сам)
				m.set(i, n);
				return;
			}
		m.add(n);
		if (m.size() > MAX)
			m.remove(0);
	}

	static boolean knows(SettlerEntity e, String topic) {
		for (News n : e.news)
			if (n.topic().equals(topic))
				return true;
		return false;
	}

	static void forget(SettlerEntity e, long now) {
		e.news.removeIf(n -> now - n.time() > FORGET);
	}

	/** Що розказати сусідові: свіже, чого він не знає. Якщо своїх новин нема — щось про село (з даних селища). */
	@Nullable
	static News share(SettlerEntity me, SettlerEntity to, @Nullable Settlement s, long now, RandomSource r) {
		forget(me, now);
		List<News> fresh = new ArrayList<>();
		for (News n : me.news)
			if (!knows(to, n.topic()))
				fresh.add(n);
		if (!fresh.isEmpty())
			return fresh.get(fresh.size() - 1 - r.nextInt(Math.min(2, fresh.size())));
		News v = s == null ? null : village(me, to, s, now, r);
		if (v != null && !knows(to, v.topic())) {
			learn(me, v);
			return v;
		}
		return null;
	}

	/** Переказати: своє — «Чули?», чуже — «Кажуть...». */
	static String tell(News n, String k, boolean female, RandomSource r) {
		String a = female ? "ла" : "в";
		if (n.heard())
			return pick(r, "Кажуть, " + low(n.text()), "Мені казали, що " + low(n.text()), "Чу" + a + " я, " + k + ", " + low(n.text()));
		return pick(r, "Чули, " + k + "? " + n.text(), "Ой, " + k + ", що я бачи" + a + "! " + n.text(), "Ви ще не знаєте? " + n.text());
	}

	/** Відповідь слухача — за настроєм новини. */
	static String react(int mood, String k, RandomSource r) {
		return switch (mood) {
			case GLAD -> pick(r, "Ото добре! Аж на душі полегшало.", "Ха-ха! Ото молодці!", "Дай Боже кожному так, " + k + ".");
			case SAD -> pick(r, "Ох, Господи... Царство небесне.", "Ой лишенько... Шкода, " + k + ".", "Біда, та й годі. Треба б провідати.");
			case SHOCK -> pick(r, "Овва! Та не може бути!", "Свят-свят-свят!", "Отакої! Хто б подумав, " + k + "?");
			default -> pick(r, "Еге ж, чула й я щось таке.", "Ну, то й добре.", "Та й правда, " + k + ".");
		};
	}

	/** Жест слухача на новину. */
	static int reactGesture(int mood, Culture c, RandomSource r) {
		return switch (mood) {
			case GLAD -> r.nextBoolean() ? SettlerEntity.G_LAUGH : SettlerEntity.G_SLAP;
			case SAD -> c == Culture.TATAR || r.nextBoolean() ? SettlerEntity.G_HEART : SettlerEntity.G_CROSS;
			case SHOCK -> r.nextInt(3) == 0 && c != Culture.TATAR ? SettlerEntity.G_CROSS : SettlerEntity.G_GASP;
			default -> SettlerEntity.G_NOD;
		};
	}

	/** Новина про село — з того, що відомо селищу: сусіди, сварки й гостинці дня, хто помер, кому потрібна допомога. */
	@Nullable
	private static News village(SettlerEntity me, SettlerEntity to, Settlement s, long now, RandomSource r) {
		List<News> opts = new ArrayList<>();
		ServerLevel l = (ServerLevel) me.level();
		for (Scenes.Scene sc : Scenes.today(l, s)) {
			Resident a = res(s, sc.a()), b = sc.b() == null ? null : res(s, sc.b());
			if (a == null || a.uuid.equals(me.getUUID()) || a.uuid.equals(to.getUUID()))
				continue;
			String day = "sc" + Village.day(l) + ":" + sc.kind() + ":" + a.uuid;
			if (sc.kind() == Scenes.ARGUE && b != null)
				opts.add(new News(day, a.name + " з " + b.name + " знов посварилися — аж на всю вулицю чути!", now, SHOCK, true));
			else if (sc.kind() == Scenes.GIVE && b != null)
				opts.add(new News(day, a.name + " " + b.name + " гостинця " + (a.female ? "понесла" : "поніс") + ". Чи не свататись надумали?", now, GLAD, true));
			else if (sc.kind() == Scenes.MUSIC)
				opts.add(new News(day, a.name + " увечері гратиме на майдані. Ото буде весело!", now, GLAD, true));
		}
		// що сталося в селі за останні дні (сварки, бійки, заручини, гостинці, примирення) — переказують, хоч і не бачили
		long today = Village.day(l);
		for (Folk.Event ev : s.folk.events) {
			if (today - ev.day() > 3 || ev.a().equals(to.getUUID()) || to.getUUID().equals(ev.b()) || ev.text() == null || ev.text().isEmpty())
				continue;
			boolean mine = ev.a().equals(me.getUUID()) || me.getUUID().equals(ev.b());
			if (mine && ev.mood() != GLAD)
				continue; // про власні сварки не розпатякують
			opts.add(new News("ev:" + ev.id(), ev.text(), now, ev.mood(), true));
			opts.add(new News("ev:" + ev.id(), ev.text(), now, ev.mood(), true));
		}
		for (Resident x : s.residents) {
			if (x.uuid.equals(me.getUUID()) || x.uuid.equals(to.getUUID()))
				continue;
			if (x.dead)
				opts.add(new News("dead:" + x.uuid, "Досі не віриться, що " + x.name + " нема між нами...", now, SAD, true));
			else if (x.reqKind != 0 && x.reqTaker == null)
				opts.add(new News("req:" + x.uuid, x.name + " щось журиться — ходить " + (x.female ? "сама не своя" : "сам не свій") + ". Помогти б треба.", now, SAD, true));
		}
		if (!Mystery.solved(s) && s.mystery != Mystery.NONE && r.nextInt(3) == 0)
			opts.add(new News("mystery", s.mystery.rumor, now, SHOCK, true));
		String ghost = Ghosts.gossip(s, r);
		if (ghost != null)
			opts.add(new News("ghost", ghost, now, SHOCK, true));
		String rumour = Region.rumour(SettlementData.get(l), s, r);
		if (rumour != null)
			opts.add(new News("region:" + rumour.hashCode(), rumour, now, CALM, true));
		return opts.isEmpty() ? null : opts.get(r.nextInt(opts.size()));
	}

	@Nullable
	private static Resident res(Settlement s, UUID u) {
		for (Resident x : s.residents)
			if (x.uuid.equals(u))
				return x;
		return null;
	}

	private static String low(String t) {
		return t.isEmpty() ? t : Character.toLowerCase(t.charAt(0)) + t.substring(1);
	}

	private static String pick(RandomSource r, String... v) {
		return v[r.nextInt(v.length)];
	}

	static ListTag save(List<News> m) {
		ListTag l = new ListTag();
		for (News n : m) {
			CompoundTag t = new CompoundTag();
			t.putString("Topic", n.topic());
			t.putString("Text", n.text());
			t.putLong("Time", n.time());
			t.putInt("Mood", n.mood());
			t.putBoolean("Heard", n.heard());
			l.add(t);
		}
		return l;
	}

	static void load(List<News> m, CompoundTag tag) {
		m.clear();
		for (Tag x : tag.getList("News", Tag.TAG_COMPOUND))
			if (x instanceof CompoundTag t)
				m.add(new News(t.getString("Topic"), t.getString("Text"), t.getLong("Time"), t.getInt("Mood"), t.getBoolean("Heard")));
	}
}
