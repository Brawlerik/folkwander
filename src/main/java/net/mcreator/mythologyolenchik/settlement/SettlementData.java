package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.Set;
import java.util.Map;
import java.util.List;
import java.util.HashSet;
import java.util.HashMap;
import java.util.ArrayList;

/**
 * Усі селища світу: назва, народ, центр (дошка оголошень), будівлі, жителі, репутація кожного гравця,
 * завдання дошки, таємниця, добробут і будівництво. Селище з'являється тут, коли його дошка вперше «прокидається».
 */
public class SettlementData extends SavedData {
	private static final String NAME = "mythology_olenchik_settlements";
	public static final int MIN_REP = -100, MAX_REP = 100;
	/** Спільне для всіх селищ: чумацькі валки в дорозі, чумацька слава гравців. */
	public CompoundTag global = new CompoundTag();

	private final List<Settlement> settlements = new ArrayList<>();
	private int nextId = 1;

	public static SettlementData get(ServerLevel level) {
		return level.getServer().overworld().getDataStorage().computeIfAbsent(SettlementData::load, SettlementData::new, NAME);
	}

	/** Села (без корчем при шляху). */
	public List<Settlement> all() {
		List<Settlement> r = new ArrayList<>(settlements.size());
		for (Settlement s : settlements)
			if (!s.inn())
				r.add(s);
		return r;
	}

	/** Усе разом: села й корчми. */
	public List<Settlement> everything() {
		return java.util.Collections.unmodifiableList(settlements);
	}

	/** Корчми при шляху. */
	public List<Settlement> inns() {
		List<Settlement> r = new ArrayList<>();
		for (Settlement s : settlements)
			if (s.inn())
				r.add(s)
		;
		return r;
	}

	/** Корчма — як маленьке «селище» без дошки й без села довкола. */
	public Settlement registerInn(BlockPos center, Culture culture, long seed, int radius, List<Building> buildings, String name) {
		Settlement s = new Settlement(nextId++, name, culture, center.immutable(), radius);
		s.buildings.addAll(buildings);
		s.seed = seed;
		s.extra.putBoolean("Inn", true);
		settlements.add(s);
		setDirty();
		return s;
	}

	@Nullable
	public Settlement byId(int id) {
		for (Settlement s : settlements)
			if (s.id == id)
				return s;
		return null;
	}

	/** Селище, в межах якого стоїть pos (найближче, якщо кілька). */
	@Nullable
	public Settlement at(BlockPos pos) {
		return near(pos, 0);
	}

	@Nullable
	public Settlement near(BlockPos pos, int extra) {
		Settlement best = null;
		long bestD = Long.MAX_VALUE;
		for (Settlement s : settlements) {
			long dx = s.center.getX() - pos.getX(), dz = s.center.getZ() - pos.getZ();
			long d = dx * dx + dz * dz;
			long r = s.radius + extra;
			if (d <= r * r && d < bestD) {
				best = s;
				bestD = d;
			}
		}
		return best;
	}

	/** Зареєструвати селище з дошкою в center (або повернути вже зареєстроване). */
	public Settlement register(BlockPos center, Culture culture, long seed, int radius, List<Building> buildings) {
		for (Settlement s : settlements)
			if (s.center.equals(center))
				return s;
		Set<String> used = new HashSet<>();
		for (Settlement s : settlements)
			used.add(s.name);
		// назва, яку селищу вже дали наперед (чутки й шляхи згадували його ще до того, як гравець прийшов)
		String reserved = Roads.reservedName(this, center);
		Settlement s = new Settlement(nextId++, reserved != null && !used.contains(reserved) ? reserved : SettlementNames.pick(culture, seed, used), culture, center.immutable(), radius);
		s.buildings.addAll(buildings);
		s.seed = seed;
		s.mystery = Mystery.pick(s, seed);
		settlements.add(s);
		setDirty();
		return s;
	}

	public void changed() {
		setDirty();
	}

	public static String repTitle(int rep) {
		if (rep <= -60)
			return "Ворожі";
		if (rep <= -15)
			return "Насторожені";
		if (rep < 15)
			return "Нейтральні";
		if (rep < 70)
			return "Приязні";
		return "Довіряють";
	}

	public static String repColor(int rep) {
		return rep <= -60 ? "§c" : rep <= -15 ? "§6" : rep < 15 ? "§7" : rep < 70 ? "§a" : "§2";
	}

	/**
	 * Будівля селища: що це, де двері, куди дивляться, що займає, і з чого її можна перебудувати
	 * (початок ділянки, розміри, город, зерно). reserved — ділянка під майбутню хату (поки порожня).
	 */
	public record Building(BuildingType type, BlockPos door, Direction facing, BoundingBox box, BlockPos origin, int w, int d, int h, int pw, int pd, boolean garden,
			long seed, boolean reserved) {
		public Building(BuildingType type, BlockPos door, Direction facing, BoundingBox box) {
			this(type, door, facing, box, door, 0, 0, 0, 0, 0, false, 0, false);
		}

		/** Світова точка в координатах ділянки (x уздовж вулиці, z углиб, y від підлоги). */
		public BlockPos local(int x, int y, int z) {
			return Builder.toWorld(origin, facing, x, y, z);
		}

		/** Відступ будівлі від лівого краю ділянки (нові хати з палісадником — 3). */
		public int hx() {
			return Buildings.hx(type, d, pd);
		}

		/** Відступ будівлі від вулиці (нові хати з палісадником — 5). */
		public int hz() {
			return Buildings.hz(type, d, pd);
		}

		public Building withType(BuildingType t, boolean reserved) {
			return new Building(t, door, facing, box, origin, w, d, h, pw, pd, garden, seed, reserved);
		}

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putString("Type", type.name());
			t.putLong("Door", door.asLong());
			t.putInt("Facing", facing.get2DDataValue());
			t.putIntArray("Box", new int[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()});
			t.putLong("O", origin.asLong());
			t.putIntArray("Dim", new int[] {w, d, h, pw, pd});
			t.putBoolean("G", garden);
			t.putLong("S", seed);
			t.putBoolean("Res", reserved);
			return t;
		}

		static Building load(CompoundTag t) {
			int[] b = t.getIntArray("Box");
			BlockPos door = BlockPos.of(t.getLong("Door"));
			BoundingBox box = b.length == 6 ? new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]) : new BoundingBox(door);
			int[] dim = t.getIntArray("Dim");
			if (dim.length != 5)
				dim = new int[5];
			return new Building(BuildingType.byName(t.getString("Type")), door, Direction.from2DDataValue(t.getInt("Facing")), box,
					t.contains("O") ? BlockPos.of(t.getLong("O")) : door, dim[0], dim[1], dim[2], dim[3], dim[4], t.getBoolean("G"), t.getLong("S"), t.getBoolean("Res"));
		}

		/** Вулиці селища з переліку дошки: по 4 числа (x0 z0 x1 z1) підряд. */
		public static int[] streets(ListTag l) {
			List<Integer> out = new ArrayList<>();
			for (Tag t : l)
				if (t instanceof CompoundTag c && c.contains("Street"))
					for (int v : c.getIntArray("Street"))
						out.add(v);
			return out.stream().mapToInt(Integer::intValue).toArray();
		}

		public static ListTag saveList(List<Building> list) {
			ListTag l = new ListTag();
			for (Building b : list)
				l.add(b.save());
			return l;
		}

		public static List<Building> loadList(ListTag l) {
			List<Building> out = new ArrayList<>();
			for (Tag t : l)
				if (!((CompoundTag) t).contains("Street") && !((CompoundTag) t).contains("City"))
					out.add(load((CompoundTag) t));
			return out;
		}
	}

	/** Житель селища (для пліток, записника й особистих прохань, навіть коли його чанк не завантажено). */
	public static final class Resident {
		public UUID uuid;
		public String name;
		public Profession profession;
		public boolean female, child, dead;
		public int home;
		/** Особисте прохання: предмет (id), скільки, нагорода (смарагди); kind — 0 нема, 1 принести, 2 покращити хату. */
		public int reqKind;
		public String reqItem = "";
		public int reqCount, reqReward;
		@Nullable
		public UUID reqTaker;
		public long reqDay;
		/** Хворіє з цього дня (-1 — здоровий); помер цього дня (-1); похований; старий. */
		public long sick = -1, diedDay = -1;
		public boolean buried, elder;
		/** Хрест на цвинтарі (де поховали). */
		@Nullable
		public BlockPos grave;

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putUUID("U", uuid);
			t.putString("N", name);
			t.putString("P", profession.name());
			t.putBoolean("F", female);
			t.putBoolean("C", child);
			t.putBoolean("D", dead);
			t.putInt("H", home);
			t.putInt("RK", reqKind);
			t.putString("RI", reqItem);
			t.putInt("RC", reqCount);
			t.putInt("RR", reqReward);
			if (reqTaker != null)
				t.putUUID("RT", reqTaker);
			t.putLong("RD", reqDay);
			t.putLong("SK", sick);
			t.putLong("DD", diedDay);
			t.putBoolean("BU", buried);
			t.putBoolean("EL", elder);
			if (grave != null)
				t.putLong("GR", grave.asLong());
			return t;
		}

		static Resident load(CompoundTag t) {
			Resident r = new Resident();
			r.uuid = t.getUUID("U");
			r.name = t.getString("N");
			r.profession = Profession.byName(t.getString("P"));
			r.female = t.getBoolean("F");
			r.child = t.getBoolean("C");
			r.dead = t.getBoolean("D");
			r.home = t.getInt("H");
			r.reqKind = t.getInt("RK");
			r.reqItem = t.getString("RI");
			r.reqCount = t.getInt("RC");
			r.reqReward = t.getInt("RR");
			r.reqTaker = t.hasUUID("RT") ? t.getUUID("RT") : null;
			r.reqDay = t.getLong("RD");
			r.sick = t.contains("SK") ? t.getLong("SK") : -1;
			r.diedDay = t.contains("DD") ? t.getLong("DD") : -1;
			r.buried = t.getBoolean("BU");
			r.elder = t.getBoolean("EL");
			r.grave = t.contains("GR") ? BlockPos.of(t.getLong("GR")) : null;
			return r;
		}
	}

	public static final class Settlement {
		public final int id;
		public final String name;
		public final Culture culture;
		public final BlockPos center;
		public int radius;
		public long seed;
		public final List<Building> buildings = new ArrayList<>();
		public final List<Resident> residents = new ArrayList<>();
		private final Map<UUID, Integer> reputation = new HashMap<>();
		/** Будівлі, де вже оселили жителів. */
		public final Set<Integer> populated = new HashSet<>();
		public final Set<UUID> visitors = new HashSet<>();
		/** Добробут 0..100: росте від виконаних справ; від нього приїжджають нові жителі. */
		public int prosperity = 10;
		/** Рівень покращення будівель (індекс → рівень). */
		public final Map<Integer, Integer> upgrades = new HashMap<>();
		/** Будівництво нової хати: індекс ділянки (-1 — нема), етап, день наступного етапу. */
		public int building = -1, buildStage;
		public long buildDay;
		public final List<BoardQuests.Quest> quests = new ArrayList<>();
		public long questDay = -100;
		public int nextQuestId = 1;
		public Mystery mystery = Mystery.NONE;
		public int mysteryStage;
		@Nullable
		public BlockPos mysteryPos;
		@Nullable
		public UUID mysteryHero;
		public final Set<UUID> mysteryKnown = new HashSet<>();
		public long chumakDay = -1, serviceDay = -1;
		/** Хто з гравців уже отримав репутацію за службу цього тижня. */
		public final Set<UUID> attended = new HashSet<>();
		/** Свято: день, коли його оголосили, тимчасові святкові блоки (вогнище, дідух), гості, що вже отримали репутацію. */
		/** Народження й хрестини: коли перевіряли, у якій хаті немовля, коли народилося. */
		public long birthDay = -1, christenDay = -100;
		public int christenHome = -1;
		/** Стан громадських справ (толока, весілля, куми, власні хати гравців, замовлення чумакам) — див. Community і Caravans. */
		public CompoundTag extra = new CompoundTag();
		/** Громада: вдача, стосунки, пам'ять, спільні справи. */
		public Folk folk = new Folk();
		public long festivalDay = -1;
		public final List<BlockPos> festivalBlocks = new ArrayList<>();
		public final Set<UUID> festivalGuests = new HashSet<>();

		Settlement(int id, String name, Culture culture, BlockPos center, int radius) {
			this.id = id;
			this.name = name;
			this.culture = culture;
			this.center = center;
			this.radius = radius;
		}

		public int rep(UUID player) {
			return reputation.getOrDefault(player, 0);
		}

		/** Змінити репутацію; повертає нове значення. Не забути SettlementData.changed(). */
		public int addRep(UUID player, int delta) {
			int v = Math.max(MIN_REP, Math.min(MAX_REP, rep(player) + delta));
			reputation.put(player, v);
			return v;
		}

		public int trust(UUID player, int delta, String reason) {
			int value = addRep(player, delta);
			if (delta == 0 || reason.isBlank())
				return value;
			CompoundTag trustLog = extra.getCompound("TrustLog");
			String key = player.toString();
			ListTag recent = trustLog.getList(key, Tag.TAG_STRING);
			for (int i = recent.size() - 1; i >= 0; i--)
				if (recent.getString(i).equals(reason))
					recent.remove(i);
			recent.add(StringTag.valueOf(reason));
			while (recent.size() > 4)
				recent.remove(0);
			trustLog.put(key, recent);
			extra.put("TrustLog", trustLog);
			return value;
		}

		public ListTag trustReasons(UUID player) {
			return extra.getCompound("TrustLog").getList(player.toString(), Tag.TAG_STRING);
		}

		@Nullable
		public Resident resident(UUID u) {
			for (Resident r : residents)
				if (r.uuid.equals(u))
					return r;
			return null;
		}

		@Nullable
		public Building building(int i) {
			return i >= 0 && i < buildings.size() ? buildings.get(i) : null;
		}

		public int find(BuildingType t) {
			for (int i = 0; i < buildings.size(); i++)
				if (buildings.get(i).type() == t && !buildings.get(i).reserved())
					return i;
			return -1;
		}

		/** Центр майдану (на рівні ніг). */
		public boolean inn() {
			return extra.getBoolean("Inn");
		}

		/** Місто в мурах (а не село): так позначає дошка, коли знаходить план міста. */
		public boolean city() {
			return extra.getBoolean("City");
		}

		/** Як звати поселення в написах: «місто» / «село» / «корчма» (у називному відмінку). */
		public String kind() {
			return inn() ? "корчма" : city() ? "місто" : "село";
		}

		/** З великої: «Місто» / «Село» / «Корчма». */
		public String Kind() {
			String k = kind();
			return Character.toUpperCase(k.charAt(0)) + k.substring(1);
		}

		/** Те саме в родовому відмінку: «міста» / «села» / «корчми». */
		public String kindOf() {
			return inn() ? "корчми" : city() ? "міста" : "села";
		}

		/** Місцевий відмінок: «у місті» / «у селі» / «у корчмі». */
		public String kindIn() {
			return inn() ? "у корчмі" : city() ? "у місті" : "у селі";
		}

		public BlockPos square() {
			Building sq = buildings.isEmpty() ? null : buildings.get(0);
			return sq != null && sq.type() == BuildingType.SQUARE ? center.south(4) : center.south(2);
		}

		/** Індекс будівлі, в межах якої pos (або -1). */
		public int buildingAt(BlockPos pos) {
			for (int i = 0; i < buildings.size(); i++) {
				Building b = buildings.get(i);
				if (b.type() != BuildingType.SQUARE && !b.reserved() && b.box().isInside(pos))
					return i;
			}
			return -1;
		}

		public int upgrade(int i) {
			return upgrades.getOrDefault(i, 0);
		}

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putInt("Id", id);
			t.putString("Name", name);
			t.putString("Culture", culture.id);
			t.putLong("Center", center.asLong());
			t.putInt("Radius", radius);
			t.putLong("Seed", seed);
			t.put("Buildings", Building.saveList(buildings));
			ListTag res = new ListTag();
			for (Resident r : residents)
				res.add(r.save());
			t.put("Residents", res);
			ListTag rep = new ListTag();
			reputation.forEach((u, v) -> {
				CompoundTag r = new CompoundTag();
				r.putUUID("P", u);
				r.putInt("V", v);
				rep.add(r);
			});
			t.put("Rep", rep);
			t.putIntArray("Populated", populated.stream().mapToInt(Integer::intValue).toArray());
			t.put("Visitors", uuids(visitors));
			t.putInt("Prosperity", prosperity);
			CompoundTag up = new CompoundTag();
			upgrades.forEach((k, v) -> up.putInt(Integer.toString(k), v));
			t.put("Upgrades", up);
			t.putInt("Build", building);
			t.putInt("BuildStage", buildStage);
			t.putLong("BuildDay", buildDay);
			ListTag q = new ListTag();
			for (BoardQuests.Quest x : quests)
				q.add(x.save());
			t.put("Quests", q);
			t.putLong("QuestDay", questDay);
			t.putInt("NextQuest", nextQuestId);
			t.putString("Mystery", mystery.name());
			t.putInt("MysteryStage", mysteryStage);
			if (mysteryPos != null)
				t.putLong("MysteryPos", mysteryPos.asLong());
			if (mysteryHero != null)
				t.putUUID("MysteryHero", mysteryHero);
			t.put("MysteryKnown", uuids(mysteryKnown));
			t.putLong("ChumakDay", chumakDay);
			t.putLong("ServiceDay", serviceDay);
			t.put("Attended", uuids(attended));
			t.putLong("FestivalDay", festivalDay);
			t.putLongArray("FestivalBlocks", festivalBlocks.stream().mapToLong(BlockPos::asLong).toArray());
			t.put("FestivalGuests", uuids(festivalGuests));
			t.put("Extra", extra);
			t.put("Folk", folk.save());
			return t;
		}

		private static ListTag uuids(Set<UUID> set) {
			ListTag l = new ListTag();
			for (UUID u : set) {
				CompoundTag c = new CompoundTag();
				c.putUUID("U", u);
				l.add(c);
			}
			return l;
		}

		private static void readUuids(ListTag l, Set<UUID> out) {
			for (Tag x : l)
				out.add(((CompoundTag) x).getUUID("U"));
		}

		static Settlement load(CompoundTag t) {
			Settlement s = new Settlement(t.getInt("Id"), t.getString("Name"), Culture.byId(t.getString("Culture")), BlockPos.of(t.getLong("Center")), t.getInt("Radius"));
			s.seed = t.getLong("Seed");
			s.buildings.addAll(Building.loadList(t.getList("Buildings", Tag.TAG_COMPOUND)));
			for (Tag x : t.getList("Residents", Tag.TAG_COMPOUND))
				s.residents.add(Resident.load((CompoundTag) x));
			for (Tag x : t.getList("Rep", Tag.TAG_COMPOUND)) {
				CompoundTag r = (CompoundTag) x;
				s.reputation.put(r.getUUID("P"), r.getInt("V"));
			}
			for (int i : t.getIntArray("Populated"))
				s.populated.add(i);
			readUuids(t.getList("Visitors", Tag.TAG_COMPOUND), s.visitors);
			s.prosperity = t.contains("Prosperity") ? t.getInt("Prosperity") : 10;
			CompoundTag up = t.getCompound("Upgrades");
			for (String k : up.getAllKeys())
				s.upgrades.put(Integer.parseInt(k), up.getInt(k));
			s.building = t.contains("Build") ? t.getInt("Build") : -1;
			s.buildStage = t.getInt("BuildStage");
			s.buildDay = t.getLong("BuildDay");
			for (Tag x : t.getList("Quests", Tag.TAG_COMPOUND))
				s.quests.add(BoardQuests.Quest.load((CompoundTag) x));
			s.questDay = t.contains("QuestDay") ? t.getLong("QuestDay") : -100;
			s.nextQuestId = Math.max(1, t.getInt("NextQuest"));
			s.mystery = Mystery.byName(t.getString("Mystery"));
			s.mysteryStage = t.getInt("MysteryStage");
			s.mysteryPos = t.contains("MysteryPos") ? BlockPos.of(t.getLong("MysteryPos")) : null;
			s.mysteryHero = t.hasUUID("MysteryHero") ? t.getUUID("MysteryHero") : null;
			readUuids(t.getList("MysteryKnown", Tag.TAG_COMPOUND), s.mysteryKnown);
			s.chumakDay = t.contains("ChumakDay") ? t.getLong("ChumakDay") : -1;
			s.serviceDay = t.contains("ServiceDay") ? t.getLong("ServiceDay") : -1;
			readUuids(t.getList("Attended", Tag.TAG_COMPOUND), s.attended);
			s.festivalDay = t.contains("FestivalDay") ? t.getLong("FestivalDay") : -1;
			for (long x : t.getLongArray("FestivalBlocks"))
				s.festivalBlocks.add(BlockPos.of(x));
			readUuids(t.getList("FestivalGuests", Tag.TAG_COMPOUND), s.festivalGuests);
			s.extra = t.getCompound("Extra");
			s.folk = Folk.load(t.getCompound("Folk"));
			Mystery.migrate(s);
			return s;
		}
	}

	public static SettlementData load(CompoundTag tag) {
		SettlementData d = new SettlementData();
		d.nextId = Math.max(1, tag.getInt("NextId"));
		for (Tag t : tag.getList("Settlements", Tag.TAG_COMPOUND))
			d.settlements.add(Settlement.load((CompoundTag) t));
		for (Settlement s : d.settlements)
			d.nextId = Math.max(d.nextId, s.id + 1);
		d.global = tag.getCompound("Global");
		return d;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		tag.putInt("NextId", nextId);
		ListTag list = new ListTag();
		for (Settlement s : settlements)
			list.add(s.save());
		tag.put("Settlements", list);
		tag.put("Global", global);
		return tag;
	}
}
