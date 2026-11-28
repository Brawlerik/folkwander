package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Мандрівні табори: 3–7 кибиток (критих возів, пара коней у кожній), у кожного табору — своя назва, свій баро й ті самі
 * люди (імена, обличчя). Табір живе у світі постійно: кочує шляхами від села до села, навіть коли поруч нікого (тоді — лише
 * запис, де він зараз), а біля гравця стає справжніми возами й людьми. Удень іде валкою, не наїжджаючи одне на одного; під
 * вечір звертає з шляху, вози стають колом, посередині — вогнище: вечеря, музика, танці; на ніч — спати в кибитки; уранці
 * гасять вогонь (лишається попелище) і рушають. Дійшовши до села, стають за околицею на цілий день — торгувати й ворожити, —
 * а тоді кочують далі іншим шляхом. Табір пам'ятає, з ким і де бачився: зустрінеш його деінде — впізнають.
 */
final class Kibitky {
	static final String KEY = "Kibitky", NPC = "Kibitka", ASH = "KibitkyAsh";
	static final int ROAD = 0, CAMP = 1, PACK = 2;
	private static final String[] NAMES = {"Вороні коні", "Срібна підкова", "Зоряний шлях", "Мідний казан", "Перекотиполе", "Вільний вітер", "Дикий мак", "Червона хустка",
			"Сива грива", "Нічне багаття", "Ковальська іскра", "Степова ковила", "Золота серга", "Дальня дорога"};
	private static final String[] MEN = {"Янко", "Михай", "Мірчо", "Стево", "Шандор", "Ромко", "Тодор", "Ґожо", "Бахті", "Яшка", "Дюрі", "Пеца"};
	private static final String[] WOMEN = {"Ружа", "Мірела", "Лала", "Дана", "Рада", "Зора", "Аза", "Ліля", "Папуша", "Шукар", "Тереза", "Мара"};
	private static final String[] FAMILIES = {"Бурлака", "Циганчук", "Мандрика", "Вороненко", "Підкова", "Чорногуз", "Ковальчук", "Мурешан", "Лакатош", "Балог", "Орсос",
			"Стойка"};

	private Kibitky() {
	}

	// ------------------------------------------------------------------ записи

	private static ListTag all(SettlementData data) {
		return data.global.getList(KEY, Tag.TAG_COMPOUND);
	}

	@Nullable
	private static CompoundTag record(SettlementData data, String id) {
		for (Tag t : all(data))
			if (((CompoundTag) t).getString("Id").equals(id))
				return (CompoundTag) t;
		return null;
	}

	static boolean isMember(SettlerEntity e) {
		return e.getPersistentData().contains(NPC, Tag.TAG_COMPOUND);
	}

	private static CompoundTag tag(SettlerEntity e) {
		return e.getPersistentData().getCompound(NPC);
	}

	@Nullable
	private static List<int[]> points(SettlementData data, CompoundTag r) {
		CompoundTag road = Roads.road(data, r.getInt("Road"));
		List<int[]> pts = road == null ? null : Roads.points(data, road);
		return pts == null || pts.size() < 60 ? null : pts;
	}

	private static int clamp(int i, List<int[]> pts) {
		return Math.max(0, Math.min(pts.size() - 1, i));
	}

	@Nullable
	private static Settlement nearestTo(SettlementData data, int x, int z) {
		Settlement best = null;
		double bd = Double.MAX_VALUE;
		for (Settlement s : data.all()) {
			double d = Math.hypot(s.center.getX() - x, s.center.getZ() - z);
			if (d < bd) {
				bd = d;
				best = s;
			}
		}
		return best;
	}

	/** Село на тому кінці шляху, куди їде табір. */
	@Nullable
	private static Settlement endVillage(SettlementData data, List<int[]> pts, int dir) {
		int[] p = pts.get(dir > 0 ? pts.size() - 1 : 0);
		return nearestTo(data, p[0], p[1]);
	}

	/** Остання точка шляху перед селом (за околицею, щоб вози не пхались вулицями). */
	private static int stopIndex(SettlementData data, List<int[]> pts, int dir) {
		Settlement v = endVillage(data, pts, dir);
		if (v == null)
			return dir > 0 ? pts.size() - 30 : 30;
		int from = dir > 0 ? pts.size() - 1 : 0;
		for (int i = from; i >= 0 && i < pts.size(); i -= dir) {
			int[] p = pts.get(i);
			if (Math.hypot(p[0] - v.center.getX(), p[1] - v.center.getZ()) > v.radius + 26)
				return i;
		}
		return pts.size() / 2;
	}

	private static String placeName(SettlementData data, BlockPos at) {
		Settlement s = nearestTo(data, at.getX(), at.getZ());
		if (s == null)
			return "у степу";
		double d = Math.hypot(s.center.getX() - at.getX(), s.center.getZ() - at.getZ());
		return d < s.radius + 80 ? "біля " + s.kindOf() + " " + s.name : "на шляху недалеко від " + s.kindOf() + " " + s.name;
	}

	private static BlockPos where(SettlementData data, CompoundTag r) {
		if (r.getLong("Center") != 0)
			return BlockPos.of(r.getLong("Center"));
		List<int[]> pts = points(data, r);
		if (pts == null)
			return new BlockPos(r.getInt("LX"), 64, r.getInt("LZ"));
		int[] p = pts.get(clamp(r.getInt("Pos"), pts));
		return new BlockPos(p[0], p[2] + 1, p[1]);
	}

	// ------------------------------------------------------------------ новий табір

	@Nullable
	static CompoundTag create(ServerLevel l, SettlementData data, Roads.Connection c, int pos, int dir) {
		RandomSource rnd = l.random;
		List<String> used = new ArrayList<>();
		for (Tag t : all(data))
			used.add(((CompoundTag) t).getString("Name"));
		List<String> free = new ArrayList<>();
		for (String n : NAMES)
			if (!used.contains(n))
				free.add(n);
		if (free.isEmpty())
			return null;
		CompoundTag r = new CompoundTag();
		r.putString("Id", UUID.randomUUID().toString().substring(0, 8));
		r.putString("Name", free.get(rnd.nextInt(free.size())));
		Culture culture = c.from().culture;
		r.putString("Culture", culture.id);
		r.putInt("Road", c.index());
		r.putInt("Pos", pos);
		r.putInt("Dir", dir);
		r.putInt("State", ROAD);
		int size = 3 + rnd.nextInt(5);
		r.putInt("Size", size);
		String family = FAMILIES[rnd.nextInt(FAMILIES.length)];
		ListTag people = new ListTag();
		for (int k = 0; k < size; k++) {
			// у кожній кибитці — візник; у половині ще жінка (ворожка) чи хлопець-музика
			for (int role = 0; role < 2; role++) {
				if (role == 1 && rnd.nextInt(3) == 0)
					continue;
				boolean female = role == 1 && (k == 0 || rnd.nextInt(3) != 0);
				CompoundTag p = new CompoundTag();
				String first = female ? WOMEN[rnd.nextInt(WOMEN.length)] : MEN[rnd.nextInt(MEN.length)];
				String fam = k == 0 || rnd.nextInt(3) != 0 ? family : FAMILIES[rnd.nextInt(FAMILIES.length)];
				p.putString("N", first + " " + fam);
				p.putBoolean("F", female);
				p.putInt("Face", rnd.nextInt(SettlerEntity.FACE_VARIANTS));
				p.putInt("Cart", k);
				p.putInt("Role", role);
				p.putInt("Id", people.size());
				people.add(p);
			}
		}
		r.put("People", people);
		r.putString("Baro", people.getCompound(0).getString("N"));
		ListTag list = all(data);
		list.add(r);
		data.global.put(KEY, list);
		data.changed();
		return r;
	}

	// ------------------------------------------------------------------ світ

	static void tickWorld(ServerLevel l) {
		long now = l.getGameTime();
		if (now % 20 != 7)
			return;
		SettlementData data = SettlementData.get(l);
		ListTag list = all(data);
		if (now % 1200 == 7)
			found(l, data, list);
		if (now % 200 == 7)
			ashes(l, data);
		for (int i = list.size() - 1; i >= 0; i--) {
			CompoundTag r = list.getCompound(i);
			if (r.getInt("Size") <= 0 || r.getList("People", 10).isEmpty()) {
				list.remove(i);
				data.changed();
				continue;
			}
			if (r.getBoolean("Live"))
				live(l, data, r);
			else if (now % 40 == 7) {
				roam(l, data, r);
				materialize(l, data, r);
			}
		}
	}

	/** Нові табори з'являються рідко: не більше одного на п'ять сіл (від одного до чотирьох на світ). */
	private static void found(ServerLevel l, SettlementData data, ListTag list) {
		int villages = data.all().size();
		if (villages < 2 || list.size() >= Math.min(6, 2 + villages / 3) || l.random.nextInt(2) != 0)
			return;
		List<Roads.Connection> cs = new ArrayList<>();
		for (Roads.Connection c : Roads.connections(data))
			if (c.points().size() >= 120)
				cs.add(c);
		if (cs.isEmpty())
			return;
		// не на очах, але й не за тридев'ять земель: на шляху за 220–500 кроків від когось із гравців — тоді табір доїде до нього
		List<int[]> near = new ArrayList<>();
		for (int ci = 0; ci < cs.size(); ci++) {
			List<int[]> pts = cs.get(ci).points();
			for (int i = 40; i < pts.size() - 40; i += 10) {
				int[] q = pts.get(i);
				if (l.getNearestPlayer(q[0] + 0.5, q[2], q[1] + 0.5, 220, false) == null && l.getNearestPlayer(q[0] + 0.5, q[2], q[1] + 0.5, 500, false) != null)
					near.add(new int[] {ci, i});
			}
		}
		Roads.Connection c;
		int pos;
		if (!near.isEmpty()) {
			int[] pick = near.get(l.random.nextInt(near.size()));
			c = cs.get(pick[0]);
			pos = pick[1];
		} else {
			c = cs.get(l.random.nextInt(cs.size()));
			pos = 40 + l.random.nextInt(c.points().size() - 80);
			int[] p = c.points().get(pos);
			if (l.getNearestPlayer(p[0] + 0.5, p[2], p[1] + 0.5, 200, false) != null)
				return;
		}
		create(l, data, c, pos, l.random.nextBoolean() ? 1 : -1);
	}

	/** Табір без людей поруч — лише запис: іде шляхом, ночує, стоїть біля сіл, переходить на інші шляхи. */
	private static void roam(ServerLevel l, SettlementData data, CompoundTag r) {
		List<int[]> pts = points(data, r);
		if (pts == null) {
			reroute(l, data, r, null);
			return;
		}
		int h = Village.hour(l);
		long day = Village.day(l);
		int state = r.getInt("State"), dir = r.getInt("Dir");
		if (state == ROAD) {
			if (h >= 6 && h < 19) {
				int stop = stopIndex(data, pts, dir);
				int pos = r.getInt("Pos") + dir * 6;
				if (dir > 0 ? pos >= stop : pos <= stop) {
					r.putInt("Pos", stop);
					camp(l, data, r, true, day, 0);
				} else
					r.putInt("Pos", clamp(pos, pts));
			} else
				camp(l, data, r, false, h < 7 ? day - 1 : day, 0);
			data.changed();
		} else if (departTime(l, r))
			depart(l, data, r, false);
	}

	private static boolean departTime(ServerLevel l, CompoundTag r) {
		int h = Village.hour(l);
		// табір не стоїть вічно: нічліг — до ранку, біля села — до полудня наступного дня
		return h >= 6 && h < 14 && Village.day(l) > r.getLong("CampDay") + (r.getBoolean("LegEnd") && h < 9 ? 1 : 0);
	}

	private static void camp(ServerLevel l, SettlementData data, CompoundTag r, boolean legEnd, long day, long center) {
		r.putInt("State", CAMP);
		r.putBoolean("LegEnd", legEnd);
		r.putLong("CampDay", day);
		r.putLong("Center", center);
		data.changed();
		if (legEnd) {
			List<int[]> pts = points(data, r);
			Settlement v = pts == null ? null : endVillage(data, pts, r.getInt("Dir"));
			if (v != null) {
				r.putString("Near", v.name);
				Growth.announce(l, v, "§6За околицею селища " + v.name + " стали кибитки — табір «" + r.getString("Name") + "», баро " + r.getString("Baro")
						+ ". Коні, ковані речі, ворожба — до завтрашнього ранку.");
			}
		}
	}

	/** Згорнути табір і рушити: з краю села — іншим шляхом (поки ніхто не бачить) або назад. */
	private static void depart(ServerLevel l, SettlementData data, CompoundTag r, boolean live) {
		ash(l, data, r);
		boolean legEnd = r.getBoolean("LegEnd");
		r.putInt("State", ROAD);
		r.putLong("Center", 0);
		r.putBoolean("LegEnd", false);
		if (legEnd) {
			List<int[]> pts = points(data, r);
			Settlement v = pts == null ? null : endVillage(data, pts, r.getInt("Dir"));
			if (live || !reroute(l, data, r, v))
				r.putInt("Dir", -r.getInt("Dir"));
		}
		data.changed();
	}

	/** Інший шлях від села v (не той, яким прийшли, якщо є вибір). */
	private static boolean reroute(ServerLevel l, SettlementData data, CompoundTag r, @Nullable Settlement v) {
		List<Roads.Connection> from = new ArrayList<>();
		for (Roads.Connection c : Roads.connections(data))
			if (v == null || c.from() == v || c.to() == v)
				from.add(c);
		if (from.size() > 1)
			from.removeIf(c -> c.index() == r.getInt("Road"));
		if (from.isEmpty())
			return false;
		Roads.Connection c = from.get(l.random.nextInt(from.size()));
		List<int[]> pts = c.points();
		int[] a = pts.get(0), b = pts.get(pts.size() - 1);
		boolean atStart = v == null ? l.random.nextBoolean()
				: Math.hypot(a[0] - v.center.getX(), a[1] - v.center.getZ()) < Math.hypot(b[0] - v.center.getX(), b[1] - v.center.getZ());
		int dir = atStart ? 1 : -1;
		r.putInt("Road", c.index());
		r.putInt("Dir", dir);
		r.putInt("Pos", stopIndex(data, pts, -dir));
		data.changed();
		return true;
	}

	// ------------------------------------------------------------------ попелище

	private static void ash(ServerLevel l, SettlementData data, CompoundTag r) {
		long fire = r.getLong("Fire");
		r.putLong("Fire", 0);
		if (fire == 0)
			return;
		BlockPos p = BlockPos.of(fire);
		if (l.isLoaded(p))
			ashAt(l, p);
		else {
			ListTag a = data.global.getList(ASH, Tag.TAG_LONG);
			a.add(LongTag.valueOf(fire));
			data.global.put(ASH, a);
		}
		data.changed();
	}

	private static void ashes(ServerLevel l, SettlementData data) {
		ListTag a = data.global.getList(ASH, Tag.TAG_LONG);
		for (int i = a.size() - 1; i >= 0; i--) {
			BlockPos p = BlockPos.of(((LongTag) a.get(i)).getAsLong());
			if (l.isLoaded(p) && l.getNearestPlayer(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 32, false) == null) {
				ashAt(l, p);
				a.remove(i);
				data.changed();
			}
		}
	}

	/** Від вогнища — коло випаленої землі й сірий попіл. */
	private static void ashAt(ServerLevel l, BlockPos p) {
		if (l.getBlockState(p).is(Blocks.CAMPFIRE))
			l.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
		for (int[] o : SEATS)
			for (int dy = -1; dy <= 1; dy++) {
				BlockPos q = p.offset(o[0], dy, o[1]);
				if (l.getBlockState(q).is(net.mcreator.mythologyolenchik.decor.DecorBlocks.LAVA))
					l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
			}
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos q = p.offset(dx, 0, dz), g = q.below();
				BlockState gs = l.getBlockState(g);
				if (gs.is(Blocks.GRASS_BLOCK) || gs.is(Blocks.DIRT) || gs.is(Blocks.PODZOL))
					l.setBlock(g, Blocks.COARSE_DIRT.defaultBlockState(), 3);
				boolean middle = dx == 0 && dz == 0;
				if ((middle || (dx * 3 + dz * 5 + p.getX()) % 3 == 0) && (l.getBlockState(q).isAir() || l.getBlockState(q).canBeReplaced())
						&& l.getBlockState(g).isFaceSturdy(l, g, net.minecraft.core.Direction.UP))
					l.setBlock(q, (middle ? Blocks.LIGHT_GRAY_CARPET : Blocks.GRAY_CARPET).defaultBlockState(), 3);
			}
	}

	// ------------------------------------------------------------------ стоянка

	/** Місце для табору біля точки шляху idx або трохи назад (dir — куди їдуть); lvl 0 — рівно, 1 — сяк-так, 2 — будь-де сухо. */
	@Nullable
	private static BlockPos siteNear(ServerLevel l, SettlementData data, List<int[]> pts, int idx, int dir, int maxLvl) {
		for (int lvl = 0; lvl <= maxLvl; lvl++)
			for (int k = 0; k <= 6; k++) {
				BlockPos c = site(l, data, pts, clamp(idx - dir * k * 5, pts), lvl);
				if (c != null)
					return c;
			}
		return null;
	}

	private static BlockPos site(ServerLevel l, SettlementData data, List<int[]> pts, int idx) {
		return site(l, data, pts, idx, 0);
	}

	/** Сухе місце збоку від шляху, кроків за 17–23, без чужих будов і далеко від села. */
	@Nullable
	private static BlockPos site(ServerLevel l, SettlementData data, List<int[]> pts, int idx, int lvl) {
		int[] p = pts.get(clamp(idx, pts)), a = pts.get(clamp(idx - 5, pts)), b = pts.get(clamp(idx + 5, pts));
		double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1, Math.hypot(dx, dz));
		for (int off : new int[] {17, 20, 23})
			for (int side : new int[] {1, -1}) {
				BlockPos col = new BlockPos(p[0] + (int) Math.round(-dz / len * off * side), 0, p[1] + (int) Math.round(dx / len * off * side));
				if (!l.isPositionEntityTicking(col))
					continue;
				BlockPos c = col.atY(Trees.ground(l,col.getX(),col.getZ())+1);
				if (flat(l, data, c, pts, idx, lvl))
					return c;
			}
		return null;
	}

	private static boolean flat(ServerLevel l, SettlementData data, BlockPos c, List<int[]> pts, int idx, int lvl) {
		// за околицею, не на вулицях і не біля криниці: село з запасом
		if (data.near(c, 24) != null || Waysides.protects(data, c) || PostStations.protects(data, c) || Fairs.protects(data, c))
			return false;
		if (!l.getFluidState(c.below()).isEmpty() || !l.getFluidState(c).isEmpty())
			return false;
		for (int i = Math.max(0, idx - 40); i < Math.min(pts.size(), idx + 40); i += 2) {
			int[] q = pts.get(i);
			if (Math.hypot(q[0] - c.getX(), q[1] - c.getZ()) < 13.5)
				return false;
		}
		// The relaxed search still checks real soil and obstacles; it never accepts a treetop.
		// великі кибитки стають колом радіусом 9–12: рівно (чи хоч сяк-так) має бути на 12 кроків довкола
		int bad = 0, allow = lvl == 0 ? 0 : 9, tol = lvl == 0 ? 1 : 2;
		for (int x = -12; x <= 12; x += 3)
			for (int z = -12; z <= 12; z += 3) {
				BlockPos column=c.offset(x,0,z);
				BlockPos t=column.atY(Trees.ground(l,column.getX(),column.getZ())+1);
				BlockState g = l.getBlockState(t.below());
				if (!l.getFluidState(t.below()).isEmpty() || g.hasBlockEntity())
					return false;
				if (Math.abs(t.getY() - c.getY()) > tol || Builder.icy(l, t.below()) || !Builder.natural(g)
						|| !l.getBlockState(t).isAir() && !l.getBlockState(t).canBeReplaced())
					if (++bad > allow)
						return false;
			}
		return true;
	}

	private static Vec3[] slots(ServerLevel l, BlockPos center, int n, double base) {
		Vec3[] out = new Vec3[n];
		double rad = n <= 3 ? 9.5 : n <= 5 ? 11 : 12; // кибитка з парою коней — кроків шість: щоб не впиралися одна в одну
		for (int k = 0; k < n; k++) {
			double a = base + Math.PI * 2 * k / n + Math.PI / n;
			BlockPos col = BlockPos.containing(center.getX() + 0.5 + Math.cos(a) * rad, 0, center.getZ() + 0.5 + Math.sin(a) * rad);
			Vec3 place=CartSites.find(l,col.getX()+.5,col.getZ()+.5,slotYaw(k,n,base),true,4,true,null);
			if(place==null)return null;
			for(int j=0;j<k;j++)if(place.distanceToSqr(out[j])<7*7)return null;
			out[k]=place;
		}
		return out;
	}

	/** Вози колом — дишлом за годинниковою стрілкою (по дотичній). */
	private static float slotYaw(int k, int n, double base) {
		return (float) Math.toDegrees(base + Math.PI * 2 * k / n + Math.PI / n);
	}

	private static double base(BlockPos center, int[] roadPoint) {
		return Math.atan2(roadPoint[1] - center.getZ(), roadPoint[0] - center.getX());
	}

	// ------------------------------------------------------------------ з'явитися біля гравця

	private static void materialize(ServerLevel l, SettlementData data, CompoundTag r) {
		List<int[]> pts = points(data, r);
		if (pts == null)
			return;
		BlockPos at = where(data, r);
		if (!l.isPositionEntityTicking(at) || l.getNearestPlayer(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 112, false) == null
				|| l.getNearestPlayer(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 44, false) != null)
			return;
		int state = r.getInt("State"), dir = r.getInt("Dir"), pos = clamp(r.getInt("Pos"), pts), n = r.getInt("Size");
		Settlement target = endVillage(data, pts, dir);
		if (target == null)
			return;
		Vec3[] spots = new Vec3[n];
		float[] yaws = new float[n];
		int[] idx = new int[n];
		BlockPos center = null;
		if (state == ROAD) {
			for (int k = 0; k < n; k++) {
				idx[k] = clamp(pos - dir * k * 12, pts);
				int[] p = pts.get(idx[k]), q = pts.get(clamp(idx[k] + dir * 3, pts));
				BlockPos col = new BlockPos(p[0], 0, p[1]);
				if (!l.isPositionEntityTicking(col) || l.getNearestPlayer(p[0] + 0.5, p[2], p[1] + 0.5, 40, false) != null)
					return;
				yaws[k] = (float) Math.toDegrees(Math.atan2(q[1] - p[1], q[0] - p[0])) - 90F;
				spots[k]=CartSites.find(l,p[0]+.5,p[1]+.5,yaws[k],true,0);
				if(spots[k]==null)return;
			}
		} else {
			center = r.getLong("Center") != 0 ? BlockPos.of(r.getLong("Center")) : siteNear(l, data, pts, pos, r.getInt("Dir"), 2);
			if (center == null)
				return;
			r.putLong("Center", center.asLong());
			double base = base(center, pts.get(pos));
			Vec3[] s = slots(l, center, n, base);
			if(s==null){r.remove("Center");return;}
			for (int k = 0; k < n; k++) {
				spots[k] = s[k];
				yaws[k] = slotYaw(k, n, base);
			}
		}
		for(Vec3 spot:spots)if(l.getNearestPlayer(spot.x,spot.y,spot.z,48,false)!=null)return;
		Culture culture = Culture.byId(r.getString("Culture"));
		int gen = r.getInt("Gen") + 1;
		r.putInt("Gen", gen);
		ListTag carts = new ListTag(), folk = new ListTag();
		CartEntity[] cs = new CartEntity[n];
		UUID prev = null;
		int h = Village.hour(l);
		boolean night = h >= 22 || h < 6;
		ListTag people = r.getList("People", 10);
		for (int k = 0; k < n; k++) {
			CartEntity c = SettlementContent.cart.create(l);
			if (c == null)
				return;
			c.setPair(true);
			c.setKibitka(true);
			c.moveTo(spots[k].x, spots[k].y, spots[k].z, yaws[k], 0);
			c.setYBodyRot(yaws[k]);
			c.setYHeadRot(yaws[k]);
			if (state == ROAD) {
				c.setRoad(r.getInt("Road"), clamp(idx[k] + dir * 2, pts), dir);
				c.setAhead(prev);
			} else
				c.setPark(spots[k], yaws[k], true);
			cs[k] = c;
			prev = c.getUUID();
		}
		for (int k = 0; k < n; k++)
			l.addFreshEntity(cs[k]);
		for (int i = 0; i < people.size(); i++) {
			CompoundTag p = people.getCompound(i);
			int k = p.getInt("Cart");
			if (k >= n)
				continue;
			SettlerEntity e = SettlementContent.settler.create(l);
			if (e == null)
				continue;
			boolean female = p.getBoolean("F");
			e.setupTraveler(target, culture, Profession.GYPSY, female, p.getString("N"), 0);
			e.setFace(p.getInt("Face"));
			CompoundTag j = new CompoundTag();
			j.putString("Id", r.getString("Id"));
			j.putInt("Gen", gen);
			j.putInt("P", p.getInt("Id"));
			j.putInt("K", k);
			j.putInt("Role", p.getInt("Role"));
			j.putUUID("Cart", cs[k].getUUID());
			e.getPersistentData().put(NPC, j);
			Vec3 at2 = spots[k];
			if (center != null && !night) {
				double a = Math.PI * 2 * i / people.size();
				BlockPos col = BlockPos.containing(center.getX() + 0.5 + Math.cos(a) * 3.2, 0, center.getZ() + 0.5 + Math.sin(a) * 3.2);
				at2 = new Vec3(col.getX() + 0.5, l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col).getY(), col.getZ() + 0.5);
			}
			e.moveTo(at2.x, at2.y, at2.z, yaws[k], 0);
			if (!l.addFreshEntity(e))
				continue;
			if (p.getInt("Role") == 0)
				cs[k].setLeader(e.getUUID());
			if (center == null || night) {
				e.startRiding(cs[k], true);
				if (night) {
					e.setPose(Pose.SLEEPING);
					e.travelActivity(SettlerEntity.SLEEP);
				}
			}
			folk.add(net.minecraft.nbt.StringTag.valueOf(e.getUUID().toString()));
		}
		for (CartEntity c : cs)
			carts.add(net.minecraft.nbt.StringTag.valueOf(c.getUUID().toString()));
		r.put("Carts", carts);
		r.put("Folk", folk);
		r.putBoolean("Live", true);
		r.putInt("LX", at.getX());
		r.putInt("LZ", at.getZ());
		if (center != null)
			fire(l, r, center);
		data.changed();
	}

	private static void fire(ServerLevel l, CompoundTag r, BlockPos center) {
		if (r.getLong("Fire") != 0)
			return;
		BlockState here = l.getBlockState(center);
		if (!here.isAir() && !here.canBeReplaced())
			return;
		l.setBlock(center, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, lit(l)).setValue(CampfireBlock.SIGNAL_FIRE, false), 3);
		r.putLong("Fire", center.asLong());
		// лави довкола вогнища — є де сісти; знімають разом із вогнищем
		for (int[] o : SEATS) {
			BlockPos q = center.offset(o[0], 0, o[1]);
			BlockPos t = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q);
			if (Math.abs(t.getY() - center.getY()) > 1 || !(l.getBlockState(t).isAir() || l.getBlockState(t).canBeReplaced())
					|| !l.getBlockState(t.below()).isFaceSturdy(l, t.below(), net.minecraft.core.Direction.UP) || !l.getFluidState(t).isEmpty())
				continue;
			l.setBlock(t, Builder.facing(net.mcreator.mythologyolenchik.decor.DecorBlocks.LAVA.defaultBlockState(),
					net.minecraft.core.Direction.getNearest((float) -o[0], 0F, (float) -o[1])), 3);
		}
	}

	/** Де стоять лави навколо вогнища (зсув від вогнища). */
	private static final int[][] SEATS = {{0, 3}, {0, -3}, {3, 0}, {-3, 0}};

	private static boolean lit(ServerLevel l) {
		int h = Village.hour(l);
		return h >= 17 || h < 8;
	}

	// ------------------------------------------------------------------ живий табір

	private static List<Entity> resolve(ServerLevel l, ListTag ids) {
		List<Entity> out = new ArrayList<>();
		for (Tag t : ids) {
			Entity e = l.getEntity(UUID.fromString(t.getAsString()));
			if (e != null && e.isAlive())
				out.add(e);
		}
		return out;
	}

	private static void live(ServerLevel l, SettlementData data, CompoundTag r) {
		List<Entity> carts = resolve(l, r.getList("Carts", 8)), folk = resolve(l, r.getList("Folk", 8));
		BlockPos last = new BlockPos(r.getInt("LX"), 64, r.getInt("LZ"));
		Entity lead = carts.isEmpty() ? null : carts.get(0);
		Vec3 here = lead != null ? lead.position() : new Vec3(last.getX() + 0.5, 64, last.getZ() + 0.5);
		boolean near = l.getNearestPlayer(here.x, here.y, here.z, 160, false) != null;
		boolean loaded = l.isPositionEntityTicking(BlockPos.containing(here));
		List<int[]> pts = points(data, r);
		if (!near || !loaded || pts == null) {
			// пішли за обрій (чи місцевість вивантажилась) — знову лише запис, де табір
			if (lead instanceof CartEntity lc && lc.road() >= 0)
				r.putInt("Pos", lc.roadPos());
			else if (lead != null && pts != null && r.getInt("State") == ROAD)
				r.putInt("Pos", JourneyPath.nearest(pts, lead.getX(), lead.getZ()));
			if (r.getInt("State") == PACK)
				r.putInt("State", CAMP);
			for (Entity e : carts)
				e.discard();
			for (Entity e : folk)
				e.discard();
			r.putBoolean("Live", false);
			r.putInt("Gen", r.getInt("Gen") + 1);
			data.changed();
			return;
		}
		// хтось загинув чи віз розбили на очах — табір менший (люди не воскресають)
		if (carts.size() < r.getList("Carts", 8).size() || folk.size() < r.getList("Folk", 8).size()) {
			ListTag keepC = new ListTag(), keepF = new ListTag();
			for (Entity e : carts)
				keepC.add(net.minecraft.nbt.StringTag.valueOf(e.getUUID().toString()));
			ListTag people = r.getList("People", 10), alive = new ListTag();
			for (Entity e : folk) {
				keepF.add(net.minecraft.nbt.StringTag.valueOf(e.getUUID().toString()));
				int pid = e instanceof SettlerEntity se ? tag(se).getInt("P") : -1;
				for (Tag t : people)
					if (((CompoundTag) t).getInt("Id") == pid)
						alive.add(t);
			}
			if (folk.size() < r.getList("Folk", 8).size())
				r.put("People", alive);
			r.put("Carts", keepC);
			r.put("Folk", keepF);
			if (carts.size() < r.getInt("Size"))
				r.putInt("Size", carts.size());
			data.changed();
			if (carts.isEmpty() || alive.isEmpty())
				return;
		}
		r.putInt("LX", (int) here.x);
		r.putInt("LZ", (int) here.z);
		int state = r.getInt("State"), dir = r.getInt("Dir"), h = Village.hour(l);
		for(Entity entity:carts)if(entity instanceof CartEntity wagon&&l.getNearestPlayer(wagon,64)==null) {
			int ground=Trees.ground(l,wagon.getBlockX(),wagon.getBlockZ());
			if(wagon.getY()-ground>2||l.getBlockState(wagon.blockPosition().below()).is(net.minecraft.tags.BlockTags.LOGS)) {
				Vec3 spot=CartSites.find(l,wagon.getX(),wagon.getZ(),wagon.getYRot(),true,10,true,wagon);
				if(spot!=null&&l.getNearestPlayer(spot.x,spot.y,spot.z,64,false)==null) {
					wagon.moveTo(spot.x,spot.y,spot.z,wagon.getYRot(),0);wagon.setDeltaMovement(Vec3.ZERO);
					if(state!=ROAD)wagon.setPark(spot,wagon.getYRot(),true);
				}
			}
		}
		long day = Village.day(l);
		if (state == ROAD) {
			if (lead instanceof CartEntity lc && lc.road() >= 0)
				r.putInt("Pos", lc.roadPos());
			int pos = r.getInt("Pos"), stop = stopIndex(data, pts, dir);
			boolean end = dir > 0 ? pos >= stop - 3 : pos <= stop + 3;
			boolean lost = lead instanceof CartEntity lc2 && lc2.road() < 0;
			boolean force = r.getBoolean("ForceCamp");
			if (end || lost || force || h >= 18 || h < 7) {
				boolean must = end || lost || force;
				BlockPos c = siteNear(l, data, pts, pos, dir, must ? 1 : 0);
				if (c == null && must) {
					// далі — село: вози стають на шляху й шукають, де отаборитися, а не їдуть вулицями до криниці
					int tries = r.getInt("NoSite") + 1;
					r.putInt("NoSite", tries);
					if (lead instanceof CartEntity lc0 && !lc0.parked())
						lc0.setPark(lc0.position(), lc0.getYRot(), true);
					if (tries >= 3)
						c = siteNear(l, data, pts, pos, dir, 2);
				}
				if (c == null) {
					data.changed();
					return; // ще трохи проїдуть — пошукають рівніше
				}
				r.remove("NoSite");
				r.remove("ForceCamp");
				int n = carts.size();
				double base = base(c, pts.get(clamp(pos, pts)));
				Vec3[] s = slots(l, c, n, base);
				if(s==null){r.putInt("NoSite",r.getInt("NoSite")+1);data.changed();return;}
				camp(l, data, r, end || lost, h < 7 ? day - 1 : day, c.asLong());
				for (int k = 0; k < n; k++)
					if (carts.get(k) instanceof CartEntity ck)
						ck.setPark(s[k], slotYaw(k, n, base), false);
				if (lead instanceof CartEntity lc3 && lc3.driver() != null)
					lc3.driver().say(end ? "Стій, ромале! Тут і станемо — село близько." : "Сонце сідає — звертай з шляху, ставай колом!");
			}
			data.changed();
			return;
		}
		BlockPos center = BlockPos.of(r.getLong("Center"));
		if (state == CAMP) {
			boolean allParked = true;
			for (Entity e : carts)
				if (e instanceof CartEntity c && !c.parked())
					allParked = false;
			if (allParked)
				fire(l, r, center);
			long fp = r.getLong("Fire");
			if (fp != 0) {
				BlockPos f = BlockPos.of(fp);
				BlockState fs = l.getBlockState(f);
				if (fs.is(Blocks.CAMPFIRE) && fs.getValue(CampfireBlock.LIT) != lit(l))
					l.setBlock(f, fs.setValue(CampfireBlock.LIT, lit(l)), 3);
			}
			if (departTime(l, r) || r.getBoolean("ForcePack")) {
				r.remove("ForcePack");
				r.putInt("State", PACK);
				r.putLong("PackAt", l.getGameTime());
				data.changed();
			}
			return;
		}
		// PACK: рушають, коли візники на місцях (або за дві хвилини — хто не встиг, той наздожене)
		boolean ready = true;
		for (Entity e : carts)
			if (e instanceof CartEntity c && c.driver() == null)
				ready = false;
		if (!ready && l.getGameTime() - r.getLong("PackAt") < 2400)
			return;
		depart(l, data, r, true);
		int ndir = r.getInt("Dir");
		UUID prev = null;
		int join=clamp(r.getInt("Pos"),pts);
		int release=0;
		// хто ближче до шляху в той бік — той і веде
		List<CartEntity> order = new ArrayList<>();
		for (Entity e : carts)
			if (e instanceof CartEntity c)
				order.add(c);
		order.sort((a, b) -> Integer.compare(ndir * JourneyPath.nearest(pts, b.getX(), b.getZ()), ndir * JourneyPath.nearest(pts, a.getX(), a.getZ())));
		ListTag ids = new ListTag();
		for (CartEntity c : order) {
			int ni = join;
			c.setPark(null, 0, false);
			c.setRoad(r.getInt("Road"), ni, ndir);
			c.getPersistentData().putLong("ConvoyRelease",l.getGameTime()+release++*100L);
			c.setAhead(prev);
			prev = c.getUUID();
			ids.add(net.minecraft.nbt.StringTag.valueOf(c.getUUID().toString()));
		}
		r.put("Carts", ids);
		if (!order.isEmpty())
			r.putInt("Pos", JourneyPath.nearest(pts, order.get(0).getX(), order.get(0).getZ()));
		data.changed();
		if (!order.isEmpty() && order.get(0).driver() != null)
			order.get(0).driver().say("Ну, з Богом, ромале! Дорога кличе.");
	}

	// ------------------------------------------------------------------ люди табору

	static void tickNpc(SettlerEntity e) {
		if (!isMember(e) || e.tickCount % 10 != 3 || !(e.level() instanceof ServerLevel l))
			return;
		CompoundTag j = tag(e);
		SettlementData data = SettlementData.get(l);
		CompoundTag r = record(data, j.getString("Id"));
		if (r == null || !r.getBoolean("Live") || r.getInt("Gen") != j.getInt("Gen")) {
			// старий «двійник» із вивантаженої місцевості — табір уже деінде
			if (l.getNearestPlayer(e, 40) == null)
				e.discard();
			return;
		}
		if (e.travelPaused()) {
			e.getNavigation().stop();
			return;
		}
		CartEntity cart = j.hasUUID("Cart") && l.getEntity(j.getUUID("Cart")) instanceof CartEntity c ? c : null;
		int state = r.getInt("State"), h = Village.hour(l);
		boolean night = h >= 22 || h < 6, aboard = cart != null && e.getVehicle() == cart;
		if (!night && e.getPose() == Pose.SLEEPING) {
			e.setPose(Pose.STANDING);
			e.travelActivity(SettlerEntity.IDLE);
		}
		if (state == ROAD || state == PACK) {
			if (aboard || cart == null)
				return;
			// до своєї кибитки — і на передок
			if (e.distanceToSqr(cart) < 9 && cart.getPassengers().size() < 2 && cart.getDeltaMovement().horizontalDistanceSqr() < 0.003) {
				e.getNavigation().stop();
				e.startRiding(cart, true);
				if (j.getInt("Role") == 0)
					cart.setLeader(e.getUUID());
			} else
				e.getNavigation().moveTo(cart, 0.75);
			e.travelActivity(SettlerEntity.IDLE);
			return;
		}
		// табір
		if (night) {
			if (aboard) {
				if (e.getPose() != Pose.SLEEPING) {
					e.setPose(Pose.SLEEPING);
					e.travelActivity(SettlerEntity.SLEEP);
				}
				return;
			}
			if (cart != null && e.distanceToSqr(cart) < 9 && cart.getPassengers().size() < 2) {
				e.getNavigation().stop();
				e.startRiding(cart, true);
				e.setPose(Pose.SLEEPING);
				e.travelActivity(SettlerEntity.SLEEP);
			} else if (cart != null)
				e.getNavigation().moveTo(cart, 0.6);
			return;
		}
		if (aboard) {
			if (cart.parked())
				e.stopRiding();
			return;
		}
		BlockPos center = BlockPos.of(r.getLong("Center"));
		int folk = Math.max(1, r.getList("People", 10).size()), pid = j.getInt("P");
		double a = Math.PI * 2 * pid / folk + (h >= 8 && h < 17 ? (l.getDayTime() / 1200 + pid) % 3 * 0.4 : 0);
		double rad = h >= 8 && h < 17 ? 3.6 + pid % 2 * 1.4 : 3.0;
		BlockPos col = BlockPos.containing(center.getX() + 0.5 + Math.cos(a) * rad, 0, center.getZ() + 0.5 + Math.sin(a) * rad);
		BlockPos spot = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col);
		if (e.distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) > 1.4) {
			if (e.getNavigation().isDone() || e.tickCount % 40 == 3)
				e.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 0.6);
			if (e.activity() != SettlerEntity.IDLE)
				e.travelActivity(SettlerEntity.IDLE);
			return;
		}
		e.getNavigation().stop();
		e.getLookControl().setLookAt(center.getX() + 0.5, center.getY() + 0.6, center.getZ() + 0.5);
		int act;
		if (h >= 18 && h < 22) {
			// вечір біля вогню: вечеря, тоді скрипка й танці
			act = h < 19 ? SettlerEntity.EAT : pid == 1 ? SettlerEntity.MUSIC : pid % 3 == 2 ? SettlerEntity.DANCE : SettlerEntity.SIT;
			if (act == SettlerEntity.MUSIC && l.random.nextInt(5) == 0)
				l.playSound(null, e.blockPosition(), SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.NEUTRAL, 0.7F, 0.7F + l.random.nextInt(9) * 0.1F);
		} else
			act = e.female() ? SettlerEntity.TALK : pid % 2 == 0 ? SettlerEntity.SIT : SettlerEntity.TALK;
		if (e.activity() != act)
			e.travelActivity(act);
		if (l.random.nextInt(40) == 0 && l.getNearestPlayer(e, 9) != null)
			e.say(e.female() ? new String[] {"Позолоти ручку — всю правду скажу, що було й що буде!", "Ой, бачу дорогу далеку й гостя несподіваного...",
					"Дай руку, соколе, не бійся."}[l.random.nextInt(3)]
					: new String[] {"Підкову скуємо, казан залатаємо — недорого!", "Коні в нас — як вітер, підходь, глянь!", "Сідай до вогню, гостем будеш."}[l.random
							.nextInt(3)]);
	}

	// ------------------------------------------------------------------ розмова

	static String title(SettlerEntity e) {
		SettlementData data = e.level() instanceof ServerLevel l ? SettlementData.get(l) : null;
		CompoundTag r = data == null ? null : record(data, tag(e).getString("Id"));
		String camp = r == null ? "" : " — табір «" + r.getString("Name") + "»";
		boolean baro = tag(e).getInt("P") == 0;
		return (baro ? "Баро" : e.female() ? "Ворожка" : "Коваль-конячник") + camp;
	}

	/** Привітання: назва табору, а якщо бачились деінде — згадають де й коли. */
	static String greeting(SettlerEntity e, ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag r = record(data, tag(e).getString("Id"));
		if (r == null)
			return "Ми люди вільні, дорожні.";
		if (foe(e, sp))
			return tag(e).getInt("P") == 0 ? "Ти пролив кров нашого роду. Нема тобі місця біля нашого вогню — іди своєю дорогою, поки цілий."
					: "Не підходь! Ми пам'ятаємо, що ти зробив. Ромале, бережіть коней і дітей!";
		String here = placeName(data, e.blockPosition());
		long day = Village.day(l);
		CompoundTag seen = r.getCompound("Seen");
		String id = sp.getUUID().toString();
		String text;
		if (seen.contains(id)) {
			CompoundTag s = seen.getCompound(id);
			long ago = day - s.getLong("D");
			String place = s.getString("P");
			text = place.equals(here) ? (ago <= 0 ? "Знову ти? Ну, сідай ближче до вогню." : "Ти ще тут? А ми й не виїжджали далеко.")
					: "Ой, знайоме лице! Бачились " + place + (ago <= 1 ? " зовсім недавно" : ", днів " + ago + " тому") + ". Світ тісний для кочового люду!";
		} else
			text = tag(e).getInt("P") == 0 ? "Я — " + r.getString("Baro") + ", баро табору «" + r.getString("Name") + "». Кочуємо від села до села — шукай нас на шляхах."
					: "Ми з табору «" + r.getString("Name") + "», баро в нас — " + r.getString("Baro") + ". Сьогодні тут, а завтра — де вітер поведе.";
		CompoundTag s = new CompoundTag();
		s.putString("P", here);
		s.putLong("D", day);
		seen.put(id, s);
		r.put("Seen", seen);
		data.changed();
		return text;
	}

	// ------------------------------------------------------------------ вороги

	/** Гравець убив когось із табору — табір цього не забуде: ні вогню, ні торгу. */
	static void killed(ServerPlayer sp, SettlerEntity e, SettlementData data) {
		CompoundTag r = record(data, tag(e).getString("Id"));
		if (r == null)
			return;
		ListTag foes = r.getList("Foes", Tag.TAG_STRING);
		String id = sp.getUUID().toString();
		for (Tag t : foes)
			if (t.getAsString().equals(id))
				return;
		foes.add(net.minecraft.nbt.StringTag.valueOf(id));
		r.put("Foes", foes);
		data.changed();
	}

	static boolean foe(SettlerEntity e, ServerPlayer sp) {
		if (!isMember(e))
			return false;
		CompoundTag r = record(SettlementData.get(sp.serverLevel()), tag(e).getString("Id"));
		if (r == null)
			return false;
		String id = sp.getUUID().toString();
		for (Tag t : r.getList("Foes", Tag.TAG_STRING))
			if (t.getAsString().equals(id))
				return true;
		return false;
	}

	// ------------------------------------------------------------------ перевірка

	/** Для перевірки: найближчий живий табір стає колом зараз (camp) або згортається й рушає (pack). */
	static String force(ServerPlayer sp, boolean camp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		CompoundTag best = null;
		double bd = Double.MAX_VALUE;
		for (Tag t : all(data)) {
			CompoundTag r = (CompoundTag) t;
			if (!r.getBoolean("Live"))
				continue;
			double d = where(data, r).distSqr(sp.blockPosition());
			if (d < bd) {
				bd = d;
				best = r;
			}
		}
		if (best == null)
			return "§7Поруч нема табору, що їде чи стоїть на очах. §e/olenchik tabir tut§7 — пустити табір до тебе.";
		int state = best.getInt("State");
		if (camp) {
			if (state != ROAD)
				return "§7Табір «" + best.getString("Name") + "» уже стоїть колом.";
			best.putBoolean("ForceCamp", true);
			data.changed();
			return "§aТабір «" + best.getString("Name") + "» звертає з шляху: вози стануть колом, тоді розпалять вогнище й поставлять лави.";
		}
		if (state != CAMP)
			return "§7Табір «" + best.getString("Name") + "» і так у дорозі.";
		best.putBoolean("ForcePack", true);
		data.changed();
		return "§aТабір «" + best.getString("Name") + "» згортається: люди сідають на передки, вогнище гасять, лави забирають — і валкою на шлях.";
	}

	static String debug(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		ListTag list = all(data);
		if (list.isEmpty())
			return "§7Таборів ще нема (з'являються рідко, далеко від гравців). §e/olenchik tabir tut§7 — пустити табір найближчим шляхом.";
		StringBuilder b = new StringBuilder("§6Таборів: " + list.size());
		String[] st = {"у дорозі", "стоїть табором", "згортається"};
		for (Tag t : list) {
			CompoundTag r = (CompoundTag) t;
			BlockPos w = where(data, r);
			b.append("\n§e«").append(r.getString("Name")).append("»§7 (баро ").append(r.getString("Baro")).append(", кибиток ").append(r.getInt("Size")).append(", людей ")
					.append(r.getList("People", 10).size()).append("): ").append(st[Math.min(2, r.getInt("State"))]).append(", ").append(w.getX()).append(" ")
					.append(w.getZ()).append(" — ").append(placeName(data, w)).append(r.getBoolean("Live") ? " §a(поруч)" : "").append(" §7").append((int) Math.sqrt(
							w.distSqr(sp.blockPosition()))).append(" бл.");
		}
		b.append("\n§e/olenchik tabir stan§7 — найближчий табір стає колом зараз, §e/olenchik tabir rushai§7 — згортається й рушає.");
		return b.toString();
	}

	/** Для перевірки: табір на найближчому шляху, кроків за 100 від гравця, їде до нього. */
	static String spawnNear(ServerPlayer sp) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Roads.Connection best = null;
		int bi = 0;
		double bd = Double.MAX_VALUE;
		for (Roads.Connection c : Roads.connections(data)) {
			int i = JourneyPath.nearest(c.points(), sp.getX(), sp.getZ());
			int[] p = c.points().get(i);
			double d = Math.hypot(p[0] - sp.getX(), p[1] - sp.getZ());
			if (d < bd) {
				bd = d;
				best = c;
				bi = i;
			}
		}
		if (best == null || bd > 64)
			return "§7Стань ближче до шляху між селами (до 64 бл.).";
		int size = best.points().size();
		int dir = bi + 100 < size - 10 ? -1 : 1;
		int pos = Math.max(5, Math.min(size - 6, bi - dir * 100));
		CompoundTag r = create(l, data, best, pos, dir);
		if (r == null)
			return "§7Усі назви таборів уже зайняті.";
		return "§aТабір «" + r.getString("Name") + "» (баро " + r.getString("Baro") + ", кибиток " + r.getInt("Size") + ") їде шляхом до тебе. Удень — валкою, увечері стане колом.";
	}
}
