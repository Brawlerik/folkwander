package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Громада: у кожного своя вдача (кілька рис, що разом визначають поведінку), до кожного сусіда — своє ставлення
 * (симпатія, кохання, образа, заздрість, страх), пам'ять про те, що між людьми сталося, і спільні справи, які люди самі
 * собі призначають на день: гостини, прогулянки, побачення, сварки й примирення, похід на цвинтар чи до хворого.
 * <p>
 * Ставлення змінюється поволі — від справжніх подій, а не навмання. Далеко від гравця справи не розігруються, а лише
 * завершуються з наслідками (хто з ким побув, хто посварився), тож село живе й без нього. Пам'ять скромна: лише змінені
 * стосунки, кілька десятків останніх подій (забуваються за тиждень) і справи на сьогодні.
 */
public final class Folk {
	// ================================================================== вдача

	public static final int SOCIABLE = 1, RESERVED = 1 << 1, DILIGENT = 1 << 2, LAZY = 1 << 3, KIND = 1 << 4, HOTHEAD = 1 << 5, ENVIOUS = 1 << 6, GOSSIP = 1 << 7,
			ROMANTIC = 1 << 8, COWARD = 1 << 9, PIOUS = 1 << 10, SUPERSTITIOUS = 1 << 11, TAVERN = 1 << 12, LONER = 1 << 13;
	private static final int TRAITS = 14;
	private static final String[][] TRAIT = {{"товариський", "товариська"}, {"замкнутий", "замкнута"}, {"працьовитий", "працьовита"}, {"ледачий", "ледача"},
			{"доброзичливий", "доброзичлива"}, {"запальний", "запальна"}, {"заздрісний", "заздрісна"}, {"пліткар", "пліткарка"}, {"романтичний", "романтична"},
			{"боязкий", "боязка"}, {"побожний", "побожна"}, {"забобонний", "забобонна"}, {"любитель корчми", "любителька корчми"}, {"самітник", "самітниця"}};
	/** Риси, що не бувають разом. */
	private static final int[] CLASH = {SOCIABLE | RESERVED, SOCIABLE | LONER, DILIGENT | LAZY, HOTHEAD | COWARD, LONER | GOSSIP, RESERVED | GOSSIP, LONER | TAVERN,
			KIND | ENVIOUS};
	/** Дитячі риси (без корчми й кохання). */
	private static final int CHILD_MASK = ~(TAVERN | ROMANTIC);

	static long mix(long z) {
		z += 0x9E3779B97F4A7C15L;
		z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
		z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
		return z ^ z >>> 31;
	}

	private static final Map<UUID, Integer> TRAIT_CACHE = new HashMap<>();

	/** Риси людини — сталі, з UUID: дві-три, без суперечностей. */
	public static int traits(UUID u) {
		Integer c = TRAIT_CACHE.get(u);
		if (c != null)
			return c;
		long h = mix(u.getMostSignificantBits() * 31 + u.getLeastSignificantBits());
		int n = 2 + (int) (h >>> 62 & 1);
		int t = 0;
		for (int guard = 0; Integer.bitCount(t) < n && guard < 60; guard++) {
			h = mix(h);
			int nt = t | 1 << (int) Math.floorMod(h, (long) TRAITS);
			boolean bad = false;
			for (int x : CLASH)
				if ((nt & x) == x)
					bad = true;
			if (!bad)
				t = nt;
		}
		if (TRAIT_CACHE.size() > 4000)
			TRAIT_CACHE.clear();
		TRAIT_CACHE.put(u, t);
		return t;
	}

	public static int traits(SettlerEntity e) {
		return e.child() ? traits(e.getUUID()) & CHILD_MASK : traits(e.getUUID());
	}

	public static boolean has(SettlerEntity e, int f) {
		return (traits(e) & f) != 0;
	}

	public static boolean has(Resident r, int f) {
		return ((r.child ? traits(r.uuid) & CHILD_MASK : traits(r.uuid)) & f) != 0;
	}

	/** «товариський, запальний» — для гравця. */
	public static String describe(UUID u, boolean female, boolean child) {
		int t = child ? traits(u) & CHILD_MASK : traits(u);
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < TRAITS; i++)
			if ((t & 1 << i) != 0) {
				if (b.length() > 0)
					b.append(", ");
				b.append(TRAIT[i][female ? 1 : 0]);
			}
		return b.toString();
	}

	// ================================================================== стосунки

	/** Ставлення одного до другого (спрямоване). */
	public static final class Bond {
		/** Симпатія й довіра −100..100; кохання 0..100; образа 0..100 (минає); заздрість і страх 0..100; скільки разів були разом. */
		public int like, love, grudge, envy, fear, together;
		/** Остання причина зміни (подія) і день; день останньої зустрічі. */
		public int cause;
		public long causeDay = -100, met = -100;
		/** Борг: що позичено (і коли мали віддати). */
		public String debt = "";
		public long debtDay;
		boolean touched;

		CompoundTag save(UUID from, UUID to) {
			CompoundTag t = new CompoundTag();
			t.putUUID("F", from);
			t.putUUID("T", to);
			t.putIntArray("V", new int[] {like, love, grudge, envy, fear, together, cause});
			t.putLong("CD", causeDay);
			t.putLong("M", met);
			if (!debt.isEmpty()) {
				t.putString("Db", debt);
				t.putLong("DD", debtDay);
			}
			return t;
		}

		static Bond load(CompoundTag t) {
			Bond b = new Bond();
			int[] v = t.getIntArray("V");
			if (v.length >= 7) {
				b.like = v[0];
				b.love = v[1];
				b.grudge = v[2];
				b.envy = v[3];
				b.fear = v[4];
				b.together = v[5];
				b.cause = v[6];
			}
			b.causeDay = t.getLong("CD");
			b.met = t.getLong("M");
			b.debt = t.getString("Db");
			b.debtDay = t.getLong("DD");
			b.touched = true;
			return b;
		}
	}

	public static final int STRANGER = 0, SPOUSE = 1, PARENT = 2, CHILD = 3, SIBLING = 4, GRAND = 5, GRANDCHILD = 6;

	final Map<UUID, Map<UUID, Bond>> bonds = new HashMap<>();
	/** Подружжя, що побралися вже в грі (решта — з хати: господар і господиня). */
	final Map<UUID, UUID> spouses = new HashMap<>();

	@Nullable
	public UUID spouseOf(Settlement s, Resident a) {
		UUID sp = spouses.get(a.uuid);
		if (sp != null)
			return sp;
		if (a.child)
			return null;
		Building h = s.building(a.home);
		if (h == null || !Village.isHouse(h.type()))
			return null;
		// у хаті: перший дорослий і перша доросла одного віку — подружжя (якщо жоден не одружений з кимось іншим)
		Resident man = null, wife = null;
		for (Resident x : s.residents)
			if (x.home == a.home && !x.child && x.elder == a.elder && !spouses.containsKey(x.uuid)) {
				if (!x.female && man == null)
					man = x;
				if (x.female && wife == null)
					wife = x;
			}
		if (man == null || wife == null)
			return null;
		return man == a ? wife.uuid : wife == a ? man.uuid : null;
	}

	/** Хто кому b: SPOUSE, PARENT (a — батько чи мати b), CHILD, SIBLING, GRAND, GRANDCHILD або STRANGER. */
	public int kin(Settlement s, Resident a, Resident b) {
		UUID sp = spouseOf(s, a);
		if (sp != null && sp.equals(b.uuid))
			return SPOUSE;
		if (a.home != b.home || a == b)
			return STRANGER;
		Building h = s.building(a.home);
		if (h == null || !Village.isHouse(h.type()))
			return STRANGER;
		if (a.child && b.child)
			return SIBLING;
		if (a.elder && b.child)
			return GRAND;
		if (a.child && b.elder)
			return GRANDCHILD;
		if (!a.child && b.child)
			return PARENT;
		if (a.child)
			return CHILD;
		if (a.elder && !b.elder)
			return PARENT;
		if (!a.elder && b.elder)
			return CHILD;
		return SIBLING;
	}

	public static boolean family(int kin) {
		return kin != STRANGER;
	}

	@Nullable
	static Resident res(Settlement s, @Nullable UUID u) {
		return u == null ? null : s.resident(u);
	}

	/** Ставлення a до b (з початковим, коли ще нічого між ними не було). */
	public Bond bond(Settlement s, UUID a, UUID b) {
		Map<UUID, Bond> m = bonds.computeIfAbsent(a, k -> new HashMap<>());
		Bond x = m.get(b);
		if (x == null) {
			x = base(s, a, b);
			m.put(b, x);
		}
		return x;
	}

	/** Початкове ставлення: родина — близькі, сусіди — приязніші, решта — як склалося (з пари UUID), плюс вдача. */
	private Bond base(Settlement s, UUID ua, UUID ub) {
		Bond x = new Bond();
		Resident a = s.resident(ua), b = s.resident(ub);
		if (a == null || b == null)
			return x;
		long sym = mix(ua.getMostSignificantBits() ^ ub.getMostSignificantBits() ^ ua.getLeastSignificantBits() ^ ub.getLeastSignificantBits());
		long dir = mix(ua.getLeastSignificantBits() * 31 + ub.getLeastSignificantBits());
		int h = (int) Math.floorMod(sym, 100L), d = (int) Math.floorMod(dir, 20L);
		x.like = -22 + h * 62 / 100 + d / 2;
		int k = kin(s, a, b);
		if (k != STRANGER) {
			x.like = 55 + h / 4;
			if (k == SPOUSE)
				x.love = 50 + h / 3;
		} else {
			Building ha = s.building(a.home), hb = s.building(b.home);
			if (ha != null && hb != null && ha.door().closerThan(hb.door(), 26))
				x.like += 8;
			// закоханість (не взаємна, кожен сам по собі): неодружені дорослі, хлопець і дівчина
			if (!a.child && !b.child && !a.elder && !b.elder && a.female != b.female && spouseOf(s, a) == null && spouseOf(s, b) == null && d < 3 + (has(a, ROMANTIC) ? 3 : 0))
				x.love = 12 + d * 3;
			if (has(a, ENVIOUS) && hb != null && hb.type() == BuildingType.RICH_HOUSE)
				x.envy = 35;
			if (a.child && has(b, HOTHEAD) && !b.child)
				x.fear = 25;
		}
		if (b.elder || b.profession == Profession.PRIEST || b.profession == Profession.TEACHER || b.profession == Profession.HERBALIST)
			x.like += 8; // повага
		if (has(a, KIND))
			x.like += 8;
		if (has(a, HOTHEAD))
			x.like -= 5;
		if (has(a, LONER) && k == STRANGER)
			x.like = x.like * 2 / 3;
		x.like = clamp(x.like, -100, 100);
		return x;
	}

	@Nullable
	Bond peek(UUID a, UUID b) {
		Map<UUID, Bond> m = bonds.get(a);
		return m == null ? null : m.get(b);
	}

	static int clamp(int v, int lo, int hi) {
		return v < lo ? lo : v > hi ? hi : v;
	}

	/** Змінити ставлення a до b (і, як mutual, — b до a). */
	public void affect(Settlement s, UUID a, UUID b, int like, int love, int grudge, int cause, long day, boolean mutual) {
		if (a.equals(b))
			return;
		Bond x = bond(s, a, b);
		x.like = clamp(x.like + like, -100, 100);
		x.love = clamp(x.love + love, 0, 100);
		x.grudge = clamp(x.grudge + grudge, 0, 100);
		if (cause != 0) {
			x.cause = cause;
			x.causeDay = day;
		}
		x.touched = true;
		if (mutual)
			affect(s, b, a, like, love, grudge, cause, day, false);
	}

	public int like(Settlement s, UUID a, UUID b) {
		return bond(s, a, b).like;
	}

	/** Не терплять одне одного: образа чи неприязнь. */
	public boolean enemies(Settlement s, UUID a, UUID b) {
		Bond x = bond(s, a, b);
		return x.grudge >= 45 || x.like <= -35;
	}

	public boolean friends(Settlement s, UUID a, UUID b) {
		Bond x = bond(s, a, b);
		return x.like >= 45 && x.grudge < 30;
	}

	/** Закохані (взаємно) або подружжя. */
	public boolean lovers(Settlement s, UUID a, UUID b) {
		Resident ra = s.resident(a), rb = s.resident(b);
		if (ra == null || rb == null)
			return false;
		if (kin(s, ra, rb) == SPOUSE)
			return bond(s, a, b).grudge < 50;
		return bond(s, a, b).love >= 50 && bond(s, b, a).love >= 40;
	}

	public boolean married(Settlement s, Resident r) {
		return spouseOf(s, r) != null;
	}

	// ================================================================== пам'ять

	public static final int E_QUARREL = 1, E_BRAWL = 2, E_MAKEUP = 3, E_GIFT = 4, E_VISIT = 5, E_HELP = 6, E_SICK = 7, E_DEBT = 8, E_COURT = 9, E_JEALOUS = 10,
			E_WALK = 11, E_ENGAGED = 12, E_REFUSE = 13, E_RETURN = 14, E_TAVERN = 15;

	/** Подія: хто (a), з ким (b), коли, настрій для пліток і як про неї кажуть. */
	public record Event(int id, int kind, UUID a, @Nullable UUID b, long day, int mood, String text) {
	}

	final List<Event> events = new ArrayList<>();
	int nextId = 1;

	/** Записати подію; хто поруч (at) — бачив сам, решта дізнається з пліток. */
	public Event event(@Nullable ServerLevel l, Settlement s, int kind, UUID a, @Nullable UUID b, int mood, String text, @Nullable Vec3 at) {
		long day = l == null ? lastDay : Village.day(l);
		Event e = new Event(nextId++, kind, a, b, day, mood, text);
		events.add(e);
		while (events.size() > 32)
			events.remove(0);
		if (l != null && at != null)
			Gossip.witness(l, at, 14, "ev:" + e.id, text, mood);
		return e;
	}

	@Nullable
	Event eventById(int id) {
		for (Event e : events)
			if (e.id == id)
				return e;
		return null;
	}

	/**
	 * Почув плітку від когось: про сварку чи борг — повірить тому, кому довіряє (і гірше думатиме про кривдника); про
	 * добро — краще думатиме про того, хто зробив. Друг обмовленого — образиться на пліткаря.
	 */
	public void hearsay(Settlement s, UUID listener, UUID teller, String topic, long day) {
		if (!topic.startsWith("ev:"))
			return;
		Event e;
		try {
			e = eventById(Integer.parseInt(topic.substring(3)));
		} catch (NumberFormatException ex) {
			return;
		}
		if (e == null || e.b == null)
			return;
		int trust = bond(s, listener, teller).like;
		switch (e.kind) {
			case E_QUARREL, E_BRAWL, E_DEBT, E_JEALOUS, E_REFUSE -> {
				UUID offender = teller.equals(e.a) ? e.b : teller.equals(e.b) ? e.a : null;
				if (offender == null || offender.equals(listener))
					return;
				if (trust > 20)
					affect(s, listener, offender, -Math.min(8, trust / 10), 0, 0, 0, day, false);
				if (bond(s, listener, offender).like >= 50 && s.resident(teller) != null && has(s.resident(teller), GOSSIP))
					affect(s, listener, teller, -3, 0, 2, E_QUARREL, day, false);
			}
			case E_GIFT, E_HELP, E_SICK, E_MAKEUP, E_RETURN -> {
				if (!e.a.equals(listener))
					affect(s, listener, e.a, 2, 0, 0, 0, day, false);
			}
			default -> {
			}
		}
	}

	// ================================================================== спільні справи

	public static final int M_VISIT = 1, M_WALK = 2, M_TAVERN = 3, M_WELL = 4, M_GRAVE = 5, M_SICK = 6, M_CONSOLE = 7, M_HELP = 8, M_LEND = 9, M_RETURN = 10,
			M_QUARREL = 11, M_MAKEUP = 12, M_DATE = 13, M_CHAT = 14, M_KIDS = 15, M_COMPANY = 16, M_FETCH = 17, M_TEACH = 18, M_CHURCH = 19;
	/** Ігри дітей. */
	public static final int G_TAG = 0, G_HIDE = 1, G_RACE = 2, G_TOYS = 3;
	/** Прапорці справи. */
	public static final int F_HANDS = 1, F_MEETFIRST = 2, F_GIVEN = 4, F_REFUSED = 8, F_SHOVE = 16, F_BRAWL = 32, F_STOPPED = 64, F_HOST = 128, F_FORGET = 256;

	public static final class Meet {
		public int id, kind, stage, arg, flags;
		public UUID a;
		@Nullable
		public UUID b;
		public final List<UUID> more = new ArrayList<>();
		/** Де (основне місце), маршрут (для прогулянки, сховки для піжмурок), час (dayTime), мітка стадії (gameTime). */
		public long pos;
		public long[] route = new long[0];
		public long from, until, stageAt;
		/** Що несуть / позичають (id предмета). */
		public String item = "";
		/** Чи справді зустрілися (бачили одне одного) і чи вже скінчено. */
		public boolean seen, done;

		public BlockPos at() {
			return BlockPos.of(pos);
		}

		public boolean has(UUID u) {
			return u.equals(a) || u.equals(b) || more.contains(u);
		}

		public boolean flag(int f) {
			return (flags & f) != 0;
		}

		/** Номер учасника: 0 — a, 1 — b, далі — more. */
		public int index(UUID u) {
			if (u.equals(a))
				return 0;
			if (u.equals(b))
				return 1;
			int i = more.indexOf(u);
			return i < 0 ? -1 : 2 + i;
		}

		@Nullable
		public UUID member(int i) {
			return i == 0 ? a : i == 1 ? b : i - 2 < more.size() && i >= 2 ? more.get(i - 2) : null;
		}

		public int size() {
			return (b == null ? 1 : 2) + more.size();
		}

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putIntArray("I", new int[] {id, kind, stage, arg, flags});
			t.putUUID("A", a);
			if (b != null)
				t.putUUID("B", b);
			ListTag m = new ListTag();
			for (UUID u : more) {
				CompoundTag c = new CompoundTag();
				c.putUUID("U", u);
				m.add(c);
			}
			t.put("More", m);
			t.putLong("P", pos);
			t.putLongArray("R", route);
			t.putLong("From", from);
			t.putLong("Until", until);
			t.putString("Item", item);
			t.putBoolean("Seen", seen);
			t.putBoolean("Done", done);
			return t;
		}

		static Meet load(CompoundTag t) {
			Meet m = new Meet();
			int[] i = t.getIntArray("I");
			if (i.length >= 5) {
				m.id = i[0];
				m.kind = i[1];
				m.stage = i[2];
				m.arg = i[3];
				m.flags = i[4];
			}
			m.a = t.getUUID("A");
			m.b = t.hasUUID("B") ? t.getUUID("B") : null;
			for (Tag x : t.getList("More", Tag.TAG_COMPOUND))
				m.more.add(((CompoundTag) x).getUUID("U"));
			m.pos = t.getLong("P");
			m.route = t.getLongArray("R");
			m.from = t.getLong("From");
			m.until = t.getLong("Until");
			m.item = t.getString("Item");
			m.seen = t.getBoolean("Seen");
			m.done = t.getBoolean("Done");
			return m;
		}
	}

	final List<Meet> meets = new ArrayList<>();
	long lastDay = -1;

	/** Справа, в якій людина саме зараз (now — dayTime). */
	@Nullable
	public Meet active(UUID u, long now) {
		for (Meet m : meets)
			if (!m.done && m.from <= now && now < m.until && m.has(u))
				return m;
		return null;
	}

	/** Чи вільна людина в цей проміжок (жодна справа не накладається). */
	public boolean free(UUID u, long from, long until) {
		for (Meet m : meets)
			if (!m.done && m.has(u) && m.from < until && from < m.until)
				return false;
		return true;
	}

	/** Чи мають сьогодні щось удвох (щоб не призначати знов). */
	private boolean pairedToday(UUID a, UUID b, long dayStart) {
		for (Meet m : meets)
			if (m.from >= dayStart && m.has(a) && m.has(b))
				return true;
		return false;
	}

	public Meet add(int kind, UUID a, @Nullable UUID b, BlockPos pos, long from, long until) {
		Meet m = new Meet();
		m.id = nextId++;
		m.kind = kind;
		m.a = a;
		m.b = b;
		m.pos = pos.asLong();
		m.from = from;
		m.until = until;
		meets.add(m);
		return m;
	}

	/** dayTime години h дня day (день починається о 6:00). */
	static long at(long day, int h, int min) {
		return day * 24000L + Math.floorMod(h - 6, 24) * 1000L + min * 1000L / 60;
	}

	// ================================================================== щодня

	/** Раз на 5 секунд, поки гравець біля села: новий день, завершення справ, що минули. */
	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		Folk f = s.folk;
		Ancestors.ensure(l, s, data);
		Bonfire.tick(l, s, data);
		Benches.ensure(l, s, data);
		long day = Village.day(l), now = l.getDayTime();
		int h = Village.hour(l);
		if (f.lastDay < day && h >= 6) {
			// пропущені дні (гравця не було): лише плин часу — образи минають, закохані сумують, борги прострочуються
			for (long d = Math.max(f.lastDay + 1, day - 6); d < day; d++)
				f.drift(l, s, d);
			f.drift(l, s, day);
			f.lastDay = day;
			f.planDay(l, s, day);
			data.changed();
		}
		boolean changed = false;
		for (Meet m : new ArrayList<>(f.meets))
			if (!m.done && now >= m.until) {
				boolean near = loaded(l, m.a) || m.b != null && loaded(l, m.b);
				f.finish(l, s, m, m.seen || !near, day);
				changed = true;
			}
		if (f.meets.removeIf(m -> m.done && now - m.until > 24000L) || changed)
			data.changed();
	}

	static boolean loaded(ServerLevel l, @Nullable UUID u) {
		return u != null && l.getEntity(u) instanceof SettlerEntity e && e.isAlive();
	}

	/** Плин дня: образа минає (у запальних — повільніше), страх слабне, неповернений борг ображає, кохання росте чи в'яне. */
	void drift(ServerLevel l, Settlement s, long day) {
		for (Map.Entry<UUID, Map<UUID, Bond>> e : bonds.entrySet()) {
			Resident a = s.resident(e.getKey());
			for (Map.Entry<UUID, Bond> f : e.getValue().entrySet()) {
				Bond x = f.getValue();
				if (!x.touched)
					continue;
				if (x.grudge > 0)
					x.grudge = Math.max(0, x.grudge - (a != null && has(a, KIND) ? 10 : a != null && has(a, HOTHEAD) ? 3 : 6));
				if (x.fear > 0)
					x.fear = Math.max(0, x.fear - 4);
				if (!x.debt.isEmpty() && day > x.debtDay) {
					// не віддав — образа (і тепер є з чого сваритися)
					Resident b = s.resident(f.getKey());
					x.grudge = clamp(x.grudge + 25, 0, 100);
					x.like = clamp(x.like - 10, -100, 100);
					x.cause = E_DEBT;
					x.causeDay = day;
					if (a != null && b != null)
						event(null, s, E_DEBT, a.uuid, b.uuid, Gossip.SHOCK, b.name + " досі не вернув" + (b.female ? "ла" : "") + " " + itemName(x.debt) + ", що позичав" + (b.female ? "ла" : "")
								+ " у " + a.name + ". Отакі нині сусіди!", null);
					x.debt = "";
				}
				// закоханість без зустрічей помалу минає; з частими — росте (у planDay/finish)
				if (x.love > 0 && x.love < 50 && day - x.met > 3)
					x.love = Math.max(0, x.love - 1);
			}
		}
		// заручини: взаємне сильне кохання неодружених
		for (Resident a : s.residents) {
			if (a.dead || a.child || a.female || a.elder || married(s, a))
				continue;
			for (Resident b : s.residents) {
				if (b.dead || b.child || !b.female || b.elder || married(s, b))
					continue;
				Bond ab = peek(a.uuid, b.uuid), ba = peek(b.uuid, a.uuid);
				if (ab != null && ba != null && ab.love >= 75 && ba.love >= 70 && !s.extra.hasUUID("EngA")) {
					s.extra.putUUID("EngA", a.uuid);
					s.extra.putUUID("EngB", b.uuid);
					s.extra.putLong("EngDay", day);
					event(null, s, E_ENGAGED, a.uuid, b.uuid, Gossip.GLAD, a.name + " засватав " + b.name + "! Скоро, кажуть, і весілля гулятимуть.", null);
				}
			}
		}
		events.removeIf(e -> day - e.day > 7);
		// мертвих і тих, хто виїхав, — у ставленні лишаємо (пам'ять), але не тих, кого вже нема в записах
		Set<UUID> known = new HashSet<>();
		for (Resident r : s.residents)
			known.add(r.uuid);
		bonds.keySet().removeIf(u -> !known.contains(u));
		for (Map<UUID, Bond> m : bonds.values())
			m.keySet().removeIf(u -> !known.contains(u));
	}

	static String itemName(String id) {
		return switch (id) {
			case "minecraft:iron_axe" -> "сокиру";
			case "minecraft:iron_hoe" -> "сапу";
			case "minecraft:shears" -> "ножиці";
			case "minecraft:bucket" -> "відро";
			case "minecraft:iron_shovel" -> "заступ";
			case "minecraft:fishing_rod" -> "вудку";
			default -> "позичене";
		};
	}

	static final String[] LEND = {"minecraft:iron_axe", "minecraft:iron_hoe", "minecraft:shears", "minecraft:bucket", "minecraft:iron_shovel", "minecraft:fishing_rod"};

	/** Що робити після справи (наслідки для стосунків і для пліток). ok — справді зустрілися (або далеко від гравця). */
	void finish(@Nullable ServerLevel l, Settlement s, Meet m, boolean ok, long day) {
		m.done = true;
		Resident a = s.resident(m.a), b = res(s, m.b);
		if (a == null || a.dead)
			return;
		if (b != null && b.dead)
			return;
		if (b != null && ok) {
			bond(s, a.uuid, b.uuid).met = day;
			bond(s, b.uuid, a.uuid).met = day;
		}
		String an = a.name, bn = b == null ? "" : b.name;
		String wa = a.female ? "ла" : "в";
		switch (m.kind) {
			case M_VISIT, M_CONSOLE -> {
				if (!ok || b == null)
					return;
				affect(s, a.uuid, b.uuid, m.kind == M_CONSOLE ? 8 : 5, 0, 0, E_VISIT, day, true);
				together(s, a, b);
				if (m.kind == M_VISIT && bond(s, a.uuid, b.uuid).love >= 20 && !married(s, a))
					court(s, a, b, day, 5);
			}
			case M_WALK, M_DATE -> {
				if (!ok || b == null)
					return;
				together(s, a, b);
				if (lovers(s, a.uuid, b.uuid) || bond(s, a.uuid, b.uuid).love >= 20) {
					court(s, a, b, day, has(a, ROMANTIC) || has(b, ROMANTIC) ? 8 : 6);
					if (kin(s, a, b) != SPOUSE) {
						event(l, s, E_WALK, a.uuid, b.uuid, Gossip.GLAD, an + " з " + bn + " знов гуляли допізна... Чи не до весілля йде?", null);
						jealousy(s, a, b, day);
					}
				} else
					affect(s, a.uuid, b.uuid, 4, 0, 0, 0, day, true);
			}
			case M_TAVERN, M_COMPANY, M_WELL, M_CHAT -> {
				if (!ok || b == null)
					return;
				affect(s, a.uuid, b.uuid, 3, 0, 0, 0, day, true);
				together(s, a, b);
				for (UUID u : m.more) {
					affect(s, a.uuid, u, 2, 0, 0, 0, day, true);
					if (b != null)
						affect(s, b.uuid, u, 2, 0, 0, 0, day, true);
				}
			}
			case M_SICK -> {
				if (!ok || b == null)
					return;
				affect(s, b.uuid, a.uuid, 12, 0, 0, E_SICK, day, false);
				affect(s, a.uuid, b.uuid, 4, 0, 0, 0, day, false);
				event(l, s, E_SICK, a.uuid, b.uuid, Gossip.GLAD, an + " провіда" + wa + " хвор" + (b.female ? "у " : "ого ") + bn + ", гостинця прині" + (a.female ? "сла" : "с") + ". Добра душа!", null);
			}
			case M_HELP -> {
				if (!ok || b == null)
					return;
				affect(s, b.uuid, a.uuid, 7, 0, 0, E_HELP, day, false);
				affect(s, a.uuid, b.uuid, 3, 0, 0, 0, day, false);
				event(l, s, E_HELP, a.uuid, b.uuid, Gossip.GLAD, an + " допомага" + (a.female ? "ла " : "в ") + bn + " по господарству. От би всі так!", null);
			}
			case M_LEND -> {
				if (b == null)
					return;
				boolean give = m.flag(F_GIVEN) || !m.flag(F_REFUSED) && !ok && bond(s, b.uuid, a.uuid).like >= 10;
				if (give) {
					Bond owed = bond(s, b.uuid, a.uuid);
					owed.touched = true;
					boolean forget = m.flag(F_FORGET);
					owed.debt = m.item;
					owed.debtDay = day + 2;
					if (!forget) {
						Meet r = add(M_RETURN, a.uuid, b.uuid, m.at(), at(day + 1, 17, 10), at(day + 1, 17, 50));
						r.item = m.item;
					}
				} else {
					affect(s, a.uuid, b.uuid, -5, 0, 4, E_REFUSE, day, false);
					event(l, s, E_REFUSE, a.uuid, b.uuid, Gossip.CALM, bn + " не позичи" + (b.female ? "ла " : "в ") + an + " " + itemName(m.item) + ". Шкода їм, бач.", null);
				}
			}
			case M_RETURN -> {
				if (b == null)
					return;
				Bond owed = bond(s, b.uuid, a.uuid);
				owed.debt = "";
				owed.touched = true;
				affect(s, b.uuid, a.uuid, 4, 0, 0, E_RETURN, day, false);
			}
			case M_QUARREL -> {
				if (b == null || !ok && loaded(l, m.a))
					return;
				boolean brawl = m.flag(F_BRAWL);
				affect(s, a.uuid, b.uuid, brawl ? -20 : -8, 0, brawl ? 55 : 30, brawl ? E_BRAWL : E_QUARREL, day, true);
				if (brawl && has(b, COWARD))
					bond(s, b.uuid, a.uuid).fear = 40;
				String why = whyQuarrel(s, a, b);
				event(l, s, brawl ? E_BRAWL : E_QUARREL, a.uuid, b.uuid, Gossip.SHOCK,
						brawl ? an + " з " + bn + " побилися" + why + "! Ледве розборонили." : an + " з " + bn + " посварилися" + why + " — аж на всю вулицю чути!", null);
			}
			case M_MAKEUP -> {
				if (b == null)
					return;
				boolean yes = m.flag(F_GIVEN) || !m.flag(F_REFUSED) && !ok && bond(s, b.uuid, a.uuid).grudge < 50;
				if (yes) {
					bond(s, a.uuid, b.uuid).grudge = 0;
					bond(s, b.uuid, a.uuid).grudge = 0;
					affect(s, a.uuid, b.uuid, 10, 0, 0, E_MAKEUP, day, true);
					event(l, s, E_MAKEUP, a.uuid, b.uuid, Gossip.GLAD, an + " з " + bn + " помирилися! Отак би й зразу.", null);
				} else
					affect(s, a.uuid, b.uuid, -4, 0, 5, E_REFUSE, day, false);
			}
			case M_KIDS -> {
				if (!ok || b == null)
					return;
				List<UUID> all = new ArrayList<>(m.more);
				all.add(a.uuid);
				all.add(b.uuid);
				for (UUID x : all)
					for (UUID y : all)
						if (!x.equals(y))
							affect(s, x, y, 2, 0, 0, 0, day, false);
			}
			case M_FETCH, M_TEACH, M_CHURCH -> {
				if (ok && b != null)
					affect(s, a.uuid, b.uuid, 2, 0, 0, 0, day, true);
			}
			default -> {
			}
		}
	}

	private void together(Settlement s, Resident a, Resident b) {
		Bond x = bond(s, a.uuid, b.uuid), y = bond(s, b.uuid, a.uuid);
		x.together++;
		y.together++;
		x.touched = y.touched = true;
	}

	/** Залицяння: кохання росте в обох (у того, хто байдужий, — повільніше); симпатія теж. */
	private void court(Settlement s, Resident a, Resident b, long day, int step) {
		Bond ab = bond(s, a.uuid, b.uuid), ba = bond(s, b.uuid, a.uuid);
		if (a.female == b.female || a.child || b.child)
			return;
		ab.love = clamp(ab.love + step, 0, 100);
		ba.love = clamp(ba.love + (ba.love >= 15 || ba.like >= 40 ? step : step / 2), 0, 100);
		ab.like = clamp(ab.like + 2, -100, 100);
		ba.like = clamp(ba.like + 2, -100, 100);
		ab.touched = ba.touched = true;
	}

	/** Хто кохає a чи b (а вони гуляють з іншим) — ревнує до суперника. */
	private void jealousy(Settlement s, Resident a, Resident b, long day) {
		for (Resident c : s.residents) {
			if (c.dead || c.child || c == a || c == b)
				continue;
			for (Resident[] pr : new Resident[][] {{a, b}, {b, a}}) {
				Bond cl = peek(c.uuid, pr[0].uuid);
				if (cl != null && cl.love >= 40 && c.female != pr[0].female) {
					Bond rival = bond(s, c.uuid, pr[1].uuid);
					if (rival.cause == E_JEALOUS && day - rival.causeDay < 2)
						continue;
					rival.grudge = clamp(rival.grudge + 20, 0, 100);
					rival.like = clamp(rival.like - 8, -100, 100);
					rival.cause = E_JEALOUS;
					rival.causeDay = day;
					rival.touched = true;
					cl.love = Math.max(0, cl.love - 5);
					event(null, s, E_JEALOUS, c.uuid, pr[1].uuid, Gossip.SHOCK, c.name + " ревнує " + pr[0].name + " до " + pr[1].name + " — ходить, як хмара.", null);
				}
			}
		}
	}

	/** Чого посварилися (за останньою причиною). */
	String whyQuarrel(Settlement s, Resident a, Resident b) {
		Bond x = bond(s, a.uuid, b.uuid);
		return switch (x.cause) {
			case E_DEBT -> " через неповернене";
			case E_JEALOUS -> " через дівчину";
			case E_BRAWL, E_QUARREL -> " знов, за старе";
			default -> x.envy >= 40 ? " — заздрість заїла" : " через межу та худобу";
		};
	}

	// ================================================================== розклад справ на день

	private record Cand(int kind, Resident with, int weight, int anc) {
		Cand(int kind, Resident with, int weight) {
			this(kind, with, weight, -1);
		}
	}

	/**
	 * Хто з ким що сьогодні робитиме: кожен (товариський — частіше, самітник — рідко) вибирає за стосунками й обставинами —
	 * провідати хворого, втішити осиротілих, піти на могилу, до друга в гості, на побачення, помиритися чи (коли образа
	 * велика й вдача запальна) — посваритися. Діти збираються гратися. Не більше однієї-двох справ на людину.
	 */
	void planDay(ServerLevel l, Settlement s, long day) {
		meets.removeIf(m -> m.done || m.until < at(day, 6, 0));
		RandomSource r = RandomSource.create(mix(s.seed ^ day * 0x9E3779B97F4A7C15L));
		boolean holy = Village.isHoly(l, s.culture);
		boolean winter = Village.winter(l);
		List<Resident> adults = new ArrayList<>(), kids = new ArrayList<>();
		for (Resident x : s.residents)
			if (!x.dead && x.sick < 0)
				(x.child ? kids : adults).add(x);
		Collections.shuffle(adults, new java.util.Random(r.nextLong()));
		int cap = Math.max(2, adults.size() * 2 / 3), made = 0, quarrels = 0;
		for (Resident a : adults) {
			if (made >= cap)
				break;
			if (a.profession == Profession.HOSTLER || a.profession == Profession.CHUMAK)
				continue;
			int want = has(a, SOCIABLE) ? 2 : has(a, LONER) || has(a, RESERVED) ? (r.nextInt(3) == 0 ? 1 : 0) : 1;
			for (int k = 0; k < want; k++) {
				List<Cand> c = candidates(l, s, a, day, holy, winter, quarrels);
				int sum = 0;
				for (Cand x : c)
					sum += x.weight;
				if (sum <= 0 || r.nextInt(100) >= 75)
					continue;
				int pick = r.nextInt(sum);
				for (Cand x : c) {
					pick -= x.weight;
					if (pick < 0) {
						if (schedule(l, s, a, x, day, holy, r)) {
							made++;
							if (x.kind == M_QUARREL)
								quarrels++;
						}
						break;
					}
				}
			}
		}
		// діти після школи — гуртом гратися (у квача, у піжмурки, наввипередки, з іграшками)
		Collections.shuffle(kids, new java.util.Random(r.nextLong()));
		for (int g = 0; g + 1 < kids.size() && g < 10; g += 2 + r.nextInt(3)) {
			int n = Math.min(kids.size() - g, 2 + r.nextInt(4));
			Resident lead = kids.get(g);
			BlockPos where = Village.squareSpot(s, (int) day * 7 + g);
			int h0 = holy ? 13 : 14 + r.nextInt(2);
			long from = at(day, h0, r.nextInt(30)), until = from + 1500 + r.nextInt(800);
			boolean freeAll = true;
			for (int i = 0; i < n; i++)
				freeAll &= free(kids.get(g + i).uuid, from, until);
			if (!freeAll || winter && r.nextBoolean())
				continue;
			Meet m = add(M_KIDS, lead.uuid, kids.get(g + 1).uuid, where, from, until);
			for (int i = 2; i < n; i++)
				m.more.add(kids.get(g + i).uuid);
			m.arg = r.nextInt(4);
			if (m.arg == G_HIDE) {
				m.route = new long[m.size()];
				for (int i = 0; i < m.route.length; i++)
					m.route[i] = hideSpot(s, where, r).asLong();
			} else if (m.arg == G_RACE) {
				double ang = r.nextDouble() * Math.PI * 2;
				m.route = new long[] {where.offset((int) (Math.cos(ang) * 14), 0, (int) (Math.sin(ang) * 14)).asLong()};
			}
		}
		// ярмарок: родини — гуртом, малих за руку, між рядами; закохані — удвох, з гостинцями
		if (Community.fairDay(l, s) && !holy) {
			List<BlockPos> stalls = new ArrayList<>();
			for (int k = 0; k < 6; k++) {
				BlockPos st = Community.stall(s, k);
				if (st != null && !stalls.contains(st))
					stalls.add(st);
			}
			if (!stalls.isEmpty()) {
				for (Resident k : kids) {
					Resident parent = null;
					for (Resident x : adults)
						if (x.home == k.home && kin(s, x, k) == PARENT && (parent == null || x.female))
							parent = x;
					Building hb = parent == null ? null : s.building(parent.home);
					if (hb == null || r.nextInt(3) == 0)
						continue;
					long from = at(day, 8, 10 + r.nextInt(70)), until = from + 2600;
					if (!free(parent.uuid, from, until) || !free(k.uuid, from, until))
						continue;
					Meet m = add(M_WALK, parent.uuid, k.uuid, Village.porch(hb, s.culture), from, until);
					m.arg = 1;
					m.flags |= F_HANDS | F_MEETFIRST;
					m.route = fairRoute(stalls, Village.porch(hb, s.culture), r);
				}
				for (Resident a : adults) {
					if (a.female || a.elder)
						continue;
					for (Resident b : adults) {
						if (!b.female || b.elder || !lovers(s, a.uuid, b.uuid) || kin(s, a, b) == SPOUSE && r.nextBoolean())
							continue;
						Building hb = s.building(b.home);
						long from = at(day, 9, r.nextInt(60)), until = from + 2400;
						if (hb == null || !free(a.uuid, from, until) || !free(b.uuid, from, until))
							continue;
						Meet m = add(M_DATE, a.uuid, b.uuid, stalls.get(0).offset(0, 0, -3), from, until);
						m.arg = 1;
						m.flags |= F_HANDS | F_MEETFIRST;
						m.route = fairRoute(stalls, Village.porch(hb, s.culture), r);
						break;
					}
				}
			}
		}
		// у святий день батьки ведуть малих до церкви за руку
		int shrine = s.find(BuildingType.SHRINE);
		if (holy && shrine >= 0) {
			Building sb = s.buildings.get(shrine);
			for (Resident k : kids) {
				Resident parent = null;
				for (Resident x : adults)
					if (x.home == k.home && !x.elder && kin(s, x, k) == PARENT && (parent == null || x.female))
						parent = x;
				if (parent == null || r.nextInt(3) == 0)
					continue;
				long from = at(day, 6, 25 + r.nextInt(10)), until = at(day, 7, 5);
				if (!free(parent.uuid, from, until) || !free(k.uuid, from, until))
					continue;
				Meet m = add(M_CHURCH, parent.uuid, k.uuid, Village.congregation(sb, s.culture, Village.hash(k.uuid)), from, until);
				m.flags |= F_HANDS;
				m.route = new long[] {sb.door().asLong(), m.pos};
			}
		}
	}

	private List<Cand> candidates(ServerLevel l, Settlement s, Resident a, long day, boolean holy, boolean winter, int quarrels) {
		List<Cand> c = new ArrayList<>();
		long dayStart = at(day, 6, 0);
		boolean kind = has(a, KIND), sociable = has(a, SOCIABLE);
		for (Resident b : s.residents) {
			if (b == a || b.child && !a.elder && kin(s, a, b) == STRANGER)
				continue;
			int k = kin(s, a, b);
			Bond ab = bond(s, a.uuid, b.uuid), ba = bond(s, b.uuid, a.uuid);
			if (b.dead) {
				// на могилу — до рідних і друзів (перший тиждень — часто, далі — у неділю)
				if (b.buried && b.grave != null && (k != STRANGER || ab.like >= 45)) {
					long ago = day - b.diedDay;
					int w = ago <= 7 ? 30 : holy ? 14 : 3;
					if (has(a, PIOUS))
						w += 8;
					if (has(a, SUPERSTITIOUS) && !holy)
						w /= 2;
					c.add(new Cand(M_GRAVE, b, w));
				}
				// осиротілих утішити
				if (day - b.diedDay <= 4 && k == STRANGER && ab.like >= 30)
					for (Resident fam : s.residents)
						if (!fam.dead && fam.home == b.home && fam != a && !fam.child && fam.home != a.home) {
							c.add(new Cand(M_CONSOLE, fam, kind ? 30 : 15));
							break;
						}
				continue;
			}
			if (pairedToday(a.uuid, b.uuid, dayStart))
				continue;
			if (b.sick >= 0 && b.home != a.home && (k != STRANGER || ab.like >= 35))
				c.add(new Cand(M_SICK, b, kind ? 45 : 25));
			if (b.child)
				continue;
			boolean same = a.home == b.home;
			// помиритися: образа вже вщухає, а сварка — не вчора
			if (ab.grudge > 8 && ab.grudge < 45 && day - ab.causeDay >= 2 && (kind || ab.like > -10))
				c.add(new Cand(M_MAKEUP, b, kind ? 30 : 12));
			// посваритися: велика образа чи заздрість + гаряча вдача (не частіше разу на день по селу)
			if (quarrels == 0 && !same && (ab.grudge >= 50 || ab.envy >= 55 && has(a, ENVIOUS) || ab.like <= -40) && (has(a, HOTHEAD) || ab.grudge >= 70))
				c.add(new Cand(M_QUARREL, b, 18));
			if (lovers(s, a.uuid, b.uuid) && !a.elder)
				c.add(new Cand(M_DATE, b, has(a, ROMANTIC) ? 45 : 25));
			else if (ab.love >= 25 && !married(s, a) && !married(s, b) && a.female != b.female)
				c.add(new Cand(ba.love >= 15 || ba.like >= 35 ? M_WALK : M_VISIT, b, has(a, ROMANTIC) ? 25 : 12));
			if (same)
				continue;
			if (ab.like >= 40 && ab.grudge < 25) {
				c.add(new Cand(M_VISIT, b, sociable ? 25 : 14));
				c.add(new Cand(M_COMPANY, b, sociable ? 16 : 8));
				if (!a.female && !b.female || has(a, TAVERN) && has(b, TAVERN))
					c.add(new Cand(M_TAVERN, b, (has(a, TAVERN) ? 25 : 8) - (has(a, PIOUS) ? 6 : 0)));
				if (kind && !holy)
					c.add(new Cand(M_HELP, b, 12));
			}
			if (ab.like >= 5 && ab.grudge < 25 && !holy) {
				Building ha = s.building(a.home), hb = s.building(b.home);
				if (ha != null && hb != null && ha.door().closerThan(hb.door(), 40)) {
					c.add(new Cand(M_WELL, b, a.female ? 12 : 5));
					if (!has(a, DILIGENT) && ab.debt.isEmpty() && bond(s, b.uuid, a.uuid).debt.isEmpty())
						c.add(new Cand(M_LEND, b, 4));
				}
			}
		}
		// до предків на могилки (свої родинні хрести): у неділю частіше, побожні — частіше
		if (!a.child) {
			List<Ancestors.Anc> anc = Ancestors.list(s);
			for (int i = 0; i < anc.size(); i++)
				if (anc.get(i).home() == a.home)
					c.add(new Cand(M_GRAVE, a, (holy ? 6 : 1) + (has(a, PIOUS) ? 4 : 0) + (a.elder ? 3 : 0), i));
		}
		return c;
	}

	private boolean schedule(ServerLevel l, Settlement s, Resident a, Cand c, long day, boolean holy, RandomSource r) {
		Resident b = c.with;
		Building ha = s.building(a.home), hb = s.building(b.home);
		long from, until;
		BlockPos pos;
		Meet m;
		switch (c.kind) {
			case M_GRAVE -> {
				from = holy ? at(day, 10, 20 + r.nextInt(40)) : at(day, 17, r.nextInt(25));
				until = from + 700 + r.nextInt(500);
				Ancestors.Anc an = c.anc >= 0 ? Ancestors.get(s, c.anc) : null;
				pos = an != null ? an.pos() : b.grave;
				if (pos == null || !free(a.uuid, from, until))
					return false;
				m = add(M_GRAVE, a.uuid, null, pos, from, until);
				m.item = an != null ? "anc:" + c.anc : b.uuid.toString();
				if (an != null)
					return true;
				// з рідною людиною — удвох
				for (Resident x : s.residents)
					if (!x.dead && x != a && x.home == a.home && !x.child && kin(s, x, b) != STRANGER && free(x.uuid, from, until) && r.nextBoolean()) {
						m.b = x.uuid;
						break;
					}
				return true;
			}
			case M_SICK -> {
				from = has(a, KIND) && !holy && r.nextBoolean() ? at(day, 10, r.nextInt(40)) : at(day, 17, 10 + r.nextInt(30));
				until = from + 600 + r.nextInt(300);
				if (hb == null || !free(a.uuid, from, until))
					return false;
				m = add(M_SICK, a.uuid, b.uuid, Village.inside(Village.table(s, b.home, 0), s.culture), from, until);
				m.item = r.nextBoolean() ? "minecraft:honey_bottle" : "minecraft:bread";
				return true;
			}
			case M_CONSOLE -> {
				from = at(day, 18, r.nextInt(30));
				until = from + 900;
				if (hb == null || !free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				m = add(M_CONSOLE, a.uuid, b.uuid, Village.porch(hb, s.culture), from, until);
				return true;
			}
			case M_QUARREL -> {
				from = at(day, 14 + r.nextInt(3), r.nextInt(40));
				until = from + 900;
				if (hb == null || !free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				m = add(M_QUARREL, a.uuid, b.uuid, Village.porch(hb, s.culture), from, until);
				return true;
			}
			case M_MAKEUP -> {
				from = at(day, 17, 20 + r.nextInt(30));
				until = from + 700;
				if (hb == null || !free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				m = add(M_MAKEUP, a.uuid, b.uuid, Village.porch(hb, s.culture), from, until);
				m.item = r.nextBoolean() ? "minecraft:honey_bottle" : "minecraft:bread";
				return true;
			}
			case M_DATE, M_WALK -> {
				from = holy ? at(day, 14 + r.nextInt(3), r.nextInt(30)) : at(day, 19, r.nextInt(30));
				until = from + 1500 + r.nextInt(600);
				if (!free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				List<BlockPos> route = route(s, r, a, b);
				m = add(c.kind, a.uuid, b.uuid, route.get(0), from, until);
				m.route = route.stream().mapToLong(BlockPos::asLong).toArray();
				if (lovers(s, a.uuid, b.uuid))
					m.flags |= F_HANDS;
				m.flags |= F_MEETFIRST;
				return true;
			}
			case M_VISIT -> {
				from = holy ? at(day, 13 + r.nextInt(3), r.nextInt(40)) : at(day, 18, r.nextInt(50));
				until = from + 1300 + r.nextInt(500);
				if (hb == null || !Village.isHouse(hb.type()) || !free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				m = add(M_VISIT, a.uuid, b.uuid, Village.porch(hb, s.culture), from, until);
				return true;
			}
			case M_COMPANY -> {
				from = holy ? at(day, 15, r.nextInt(50)) : at(day, 19, r.nextInt(40));
				until = from + 1300;
				if (!free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				boolean home = ha != null && Village.isHouse(ha.type()) && r.nextBoolean();
				m = add(M_COMPANY, a.uuid, b.uuid, home ? Village.porch(ha, s.culture) : Village.squareSeat(s, (int) day + a.home), from, until);
				// ще хтось із друзів — до гурту (2–4 людини, не більше)
				for (Resident x : s.residents)
					if (m.size() < 2 + r.nextInt(3) && !x.dead && !x.child && x != a && x != b && x.sick < 0 && friends(s, a.uuid, x.uuid) && !enemies(s, b.uuid, x.uuid)
							&& free(x.uuid, from, until))
						m.more.add(x.uuid);
				return true;
			}
			case M_TAVERN -> {
				if (s.find(BuildingType.TAVERN) < 0 || hb == null)
					return false;
				from = at(day, 18, 20 + r.nextInt(40));
				until = at(day, 21, 0);
				if (!free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				m = add(M_TAVERN, a.uuid, b.uuid, Village.porch(hb, s.culture), from, until);
				BlockPos seat = Village.tavernSeat(s, Village.hash(a.uuid) + (int) day);
				m.route = new long[] {(seat != null ? seat : s.square()).asLong()};
				return true;
			}
			case M_HELP -> {
				if (hb == null || !Village.isHouse(hb.type()))
					return false;
				from = at(day, 17, 0);
				until = at(day, 17, 55);
				if (!free(a.uuid, from, until))
					return false;
				m = add(M_HELP, a.uuid, b.uuid, Village.yard(hb), from, until);
				m.arg = Village.winter(l) ? SettlerEntity.CHOP : r.nextBoolean() ? SettlerEntity.CHORES : SettlerEntity.BUILD;
				return true;
			}
			case M_WELL -> {
				BlockPos well = Community.well(s);
				from = at(day, 6, r.nextInt(20));
				until = from + 600 + r.nextInt(300);
				if (!free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				m = add(M_WELL, a.uuid, b.uuid, well != null ? well : s.square(), from, until);
				return true;
			}
			case M_LEND -> {
				if (hb == null || !Village.isHouse(hb.type()))
					return false;
				from = at(day, 6, 10 + r.nextInt(30));
				until = from + 700;
				if (!free(a.uuid, from, until) || !free(b.uuid, from, until))
					return false;
				m = add(M_LEND, a.uuid, b.uuid, Village.porch(hb, s.culture), from, until);
				m.item = LEND[r.nextInt(LEND.length)];
				if (has(a, LAZY) ? r.nextInt(2) == 0 : r.nextInt(7) == 0)
					m.flags |= F_FORGET;
				return true;
			}
			default -> {
				return false;
			}
		}
	}

	/** Між ятками (дві-три, біля кожної — постояти), а тоді додому. */
	static long[] fairRoute(List<BlockPos> stalls, BlockPos home, RandomSource r) {
		List<BlockPos> st = new ArrayList<>(stalls);
		Collections.shuffle(st, new java.util.Random(r.nextLong()));
		int n = Math.min(st.size(), 2 + r.nextInt(2));
		long[] out = new long[n + 1];
		for (int i = 0; i < n; i++)
			out[i] = st.get(i).offset(0, 0, -2).asLong();
		out[n] = home.asLong();
		return out;
	}

	/** Маршрут прогулянки: місце зустрічі, тоді кілька гарних місць села (криниця, церква, майдан, край села), наостанок — до хати. */
	private List<BlockPos> route(Settlement s, RandomSource r, Resident a, Resident b) {
		List<BlockPos> out = new ArrayList<>();
		BlockPos well = Community.well(s);
		out.add(well != null && r.nextBoolean() ? well.offset(2, 0, 1) : Village.squareSeat(s, Village.hash(a.uuid) + r.nextInt(5)));
		int shrine = s.find(BuildingType.SHRINE);
		List<BlockPos> sights = new ArrayList<>();
		if (shrine >= 0)
			sights.add(s.buildings.get(shrine).door().relative(s.buildings.get(shrine).facing(), 3));
		sights.add(Village.squareSpot(s, r.nextInt(30)));
		double ang = r.nextDouble() * Math.PI * 2;
		sights.add(s.square().offset((int) (Math.cos(ang) * (s.radius - 6)), 0, (int) (Math.sin(ang) * (s.radius - 6))));
		Collections.shuffle(sights, new java.util.Random(r.nextLong()));
		for (int i = 0; i < Math.min(2, sights.size()); i++)
			out.add(sights.get(i));
		Building hb = s.building(b.home);
		if (hb != null && Village.isHouse(hb.type()))
			out.add(Village.porch(hb, s.culture));
		return out;
	}

	/** Де сховатися: за рогом котроїсь хати недалеко від майданчика. */
	private static BlockPos hideSpot(Settlement s, BlockPos center, RandomSource r) {
		List<Building> near = new ArrayList<>();
		for (Building b : s.buildings)
			if (Village.isHouse(b.type()) && b.door().closerThan(center, 34))
				near.add(b);
		if (near.isEmpty())
			return center.offset(r.nextInt(17) - 8, 0, r.nextInt(17) - 8);
		Building b = near.get(r.nextInt(near.size()));
		BoundingBox box = b.box();
		int x = r.nextBoolean() ? box.minX() - 1 : box.maxX() + 1, z = r.nextBoolean() ? box.minZ() - 1 : box.maxZ() + 1;
		return new BlockPos(x, b.door().getY(), z);
	}

	// ================================================================== збереження

	CompoundTag save() {
		CompoundTag t = new CompoundTag();
		ListTag bl = new ListTag();
		bonds.forEach((a, m) -> m.forEach((b, x) -> {
			if (x.touched)
				bl.add(x.save(a, b));
		}));
		t.put("Bonds", bl);
		ListTag sp = new ListTag();
		spouses.forEach((a, b) -> {
			CompoundTag c = new CompoundTag();
			c.putUUID("A", a);
			c.putUUID("B", b);
			sp.add(c);
		});
		t.put("Spouses", sp);
		ListTag ev = new ListTag();
		for (Event e : events) {
			CompoundTag c = new CompoundTag();
			c.putIntArray("I", new int[] {e.id, e.kind, e.mood});
			c.putUUID("A", e.a);
			if (e.b != null)
				c.putUUID("B", e.b);
			c.putLong("D", e.day);
			c.putString("T", e.text);
			ev.add(c);
		}
		t.put("Events", ev);
		ListTag ml = new ListTag();
		for (Meet m : meets)
			ml.add(m.save());
		t.put("Meets", ml);
		t.putInt("Next", nextId);
		t.putLong("Day", lastDay);
		return t;
	}

	static Folk load(CompoundTag t) {
		Folk f = new Folk();
		for (Tag x : t.getList("Bonds", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			if (c.hasUUID("F") && c.hasUUID("T"))
				f.bonds.computeIfAbsent(c.getUUID("F"), k -> new HashMap<>()).put(c.getUUID("T"), Bond.load(c));
		}
		for (Tag x : t.getList("Spouses", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			f.spouses.put(c.getUUID("A"), c.getUUID("B"));
		}
		for (Tag x : t.getList("Events", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			int[] i = c.getIntArray("I");
			if (i.length >= 3)
				f.events.add(new Event(i[0], i[1], c.getUUID("A"), c.hasUUID("B") ? c.getUUID("B") : null, c.getLong("D"), i[2], c.getString("T")));
		}
		for (Tag x : t.getList("Meets", Tag.TAG_COMPOUND))
			f.meets.add(Meet.load((CompoundTag) x));
		f.nextId = Math.max(1, t.getInt("Next"));
		f.lastDay = t.contains("Day") ? t.getLong("Day") : -1;
		return f;
	}
}
