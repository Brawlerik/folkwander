package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

/**
 * Мандрівні вози й чумацькі табори, що живуть у світі постійно.
 * <p>
 * Віз — один чумацький віз із волом і візником. Удень іде шляхом від села до села (і тоді, коли поруч нікого: лише запис, де він зараз),
 * під вечір звертає на узбіччя, розпалює невелике вогнище й ночує, уранці рушає далі. У селі стоїть кілька годин і бере інший шлях.
 * Біля гравця (до ~110 кроків) запис стає справжнім возом, що їде сам; гравець пішов — віз знов стає записом.
 * <p>
 * Табір — 2–4 вози, що стали півколом при шляху довкола вогнища (стоять від вечора до ранку або в полудень на спочинок).
 * Уранці табір розходиться: кожен віз їде своєю дорогою — табори не стоять вічно.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Wagons {
	private Wagons() {
	}

	static final String KEY = "Wagons", TAG = "MOWagon";
	static final int ROAD = 0, REST = 1, TOWN = 2, CAMP = 3;
	private static final int SEE = 112, LOSE = 160;

	private static ListTag all(SettlementData data) {
		return data.global.getList(KEY, Tag.TAG_COMPOUND);
	}

	/** Табори для старої мапи: {x, z}. */
	static List<int[]> campsForMap(ServerLevel l) {
		List<int[]> out = new ArrayList<>();
		for (Tag t : all(SettlementData.get(l))) {
			CompoundTag r = (CompoundTag) t;
			if (r.getInt("State") == CAMP && r.contains("Center")) {
				BlockPos c = BlockPos.of(r.getLong("Center"));
				out.add(new int[] {c.getX(), c.getZ()});
			}
		}
		return out;
	}

	@Nullable
	private static List<int[]> points(SettlementData data, CompoundTag r) {
		CompoundTag road = Roads.road(data, r.getInt("Road"));
		List<int[]> pts = road == null ? null : Roads.points(data, road);
		return pts == null || pts.size() < 48 ? null : pts;
	}

	@Nullable
	private static Roads.Connection connection(SettlementData data, int road) {
		for (Roads.Connection c : Roads.connections(data))
			if (c.index() == road)
				return c;
		return null;
	}

	// ------------------------------------------------------------------ світ

	static void tickWorld(ServerLevel l) {
		long now = l.getGameTime();
		if (now % 40 != 13)
			return;
		SettlementData data = SettlementData.get(l);
		ListTag list = all(data);
		if (now % 1200 == 13)
			found(l, data, list);
		if (now % 600 == 413)
			camps(l, data, list);
		boolean dirty = false;
		for (int i = list.size() - 1; i >= 0; i--) {
			CompoundTag r = list.getCompound(i);
			if (r.getBoolean("Gone")) {
				list.remove(i);
				dirty = true;
				continue;
			}
			if (r.getInt("State") == CAMP)
				camp(l, data, list, r);
			else if (r.getBoolean("Live"))
				live(l, data, r);
			else {
				roam(l, data, r);
				materialize(l, data, r);
			}
			dirty = true;
		}
		data.global.put(KEY, list);
		if (dirty)
			data.changed();
	}

	/** Скільки возів у світі: по одному на два села, щонайбільше вісім. */
	private static void found(ServerLevel l, SettlementData data, ListTag list) {
		int wagons = 0;
		for (Tag t : list)
			if (((CompoundTag) t).getInt("State") != CAMP)
				wagons++;
		int villages = data.all().size();
		if (villages < 2 || wagons >= Math.min(8, 1 + villages / 2))
			return;
		List<Roads.Connection> cs = Roads.connections(data);
		if (cs.isEmpty())
			return;
		Roads.Connection c = cs.get(l.random.nextInt(cs.size()));
		int pos = 30 + l.random.nextInt(Math.max(1, c.points().size() - 60));
		int[] p = c.points().get(pos);
		if (l.getNearestPlayer(p[0] + 0.5, p[2], p[1] + 0.5, LOSE, false) != null)
			return; // не на очах
		list.add(wagon(c.index(), pos, l.random.nextBoolean() ? 1 : -1));
	}

	private static CompoundTag wagon(int road, int pos, int dir) {
		CompoundTag r = new CompoundTag();
		r.putString("Id", UUID.randomUUID().toString().substring(0, 8));
		r.putInt("Road", road);
		r.putInt("Pos", pos);
		r.putInt("Dir", dir);
		r.putInt("State", ROAD);
		return r;
	}

	/** Віз без людей поруч: їде (≈2 кроки на секунду), ночує, стоїть у селі, бере новий шлях. */
	private static void roam(ServerLevel l, SettlementData data, CompoundTag r) {
		List<int[]> pts = points(data, r);
		if (pts == null) {
			r.putBoolean("Gone", true);
			return;
		}
		int h = Village.hour(l);
		long now = l.getGameTime();
		int state = r.getInt("State");
		if (state == TOWN) {
			if (now >= r.getLong("Until"))
				reroute(l, data, r, pts);
			return;
		}
		boolean day = h >= 6 && h < 19;
		if (state == REST) {
			if (day)
				r.putInt("State", ROAD);
			return;
		}
		if (!day) {
			r.putInt("State", REST);
			return;
		}
		int dir = r.getInt("Dir"), pos = r.getInt("Pos") + dir * 4;
		if (pos <= 12 || pos >= pts.size() - 12) {
			r.putInt("Pos", Math.max(0, Math.min(pts.size() - 1, pos)));
			r.putInt("State", TOWN);
			r.putLong("Until", now + 2400 + l.random.nextInt(3600));
			return;
		}
		r.putInt("Pos", pos);
	}

	/** Зі села — іншим шляхом, якщо є, інакше назад. */
	private static void reroute(ServerLevel l, SettlementData data, CompoundTag r, List<int[]> pts) {
		Roads.Connection c = connection(data, r.getInt("Road"));
		r.putInt("State", ROAD);
		if (c == null) {
			r.putInt("Dir", -r.getInt("Dir"));
			return;
		}
		Settlement here = r.getInt("Dir") > 0 ? c.to() : c.from();
		List<Roads.Connection> next = new ArrayList<>();
		for (Roads.Connection o : Roads.connections(data))
			if (o.index() != c.index() && (o.from() == here || o.to() == here))
				next.add(o);
		if (next.isEmpty()) {
			r.putInt("Dir", -r.getInt("Dir"));
			return;
		}
		Roads.Connection o = next.get(l.random.nextInt(next.size()));
		boolean fromHere = o.from() == here;
		r.putInt("Road", o.index());
		r.putInt("Dir", fromHere ? 1 : -1);
		r.putInt("Pos", fromHere ? 14 : o.points().size() - 15);
	}

	// ------------------------------------------------------------------ живий віз

	private static void materialize(ServerLevel l, SettlementData data, CompoundTag r) {
		if (r.getInt("State") == TOWN)
			return;
		List<int[]> pts = points(data, r);
		Roads.Connection c = connection(data, r.getInt("Road"));
		if (pts == null || c == null)
			return;
		int pos = r.getInt("Pos"), dir = r.getInt("Dir");
		int[] q = pts.get(Math.max(0, Math.min(pts.size() - 1, pos)));
		if (q[3] != 0 || l.getNearestPlayer(q[0] + 0.5, q[2], q[1] + 0.5, SEE, false) == null)
			return;
		BlockPos at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(q[0], 0, q[1]));
		if (!l.isPositionEntityTicking(at) || !l.getFluidState(at.below()).isEmpty())
			return;
		// не з'являтися перед носом: якщо гравець ближче 28 кроків — віз «ще за поворотом»
		if (l.getNearestPlayer(q[0] + 0.5, q[2], q[1] + 0.5, 28, false) != null)
			return;
		Settlement dest = dir > 0 ? c.to() : c.from();
		CartEntity cart = Roads.spawnCart(l, pts, dest, c.index(), pos, dir, at, null);
		if (cart == null)
			return;
		Entity driver = cart.getFirstPassenger();
		cart.getPersistentData().putString(TAG, r.getString("Id"));
		if (driver != null) {
			driver.getPersistentData().putString(TAG, r.getString("Id"));
			r.putUUID("Driver", driver.getUUID());
		}
		r.putUUID("Cart", cart.getUUID());
		r.putBoolean("Live", true);
		r.putInt("Lost", 0);
		if (r.getInt("State") == REST)
			rest(l, r, cart, pts, pos, dir);
	}

	private static void live(ServerLevel l, SettlementData data, CompoundTag r) {
		Entity e = r.hasUUID("Cart") ? l.getEntity(r.getUUID("Cart")) : null;
		if (!(e instanceof CartEntity cart) || !cart.isAlive()) {
			// розбили, загубили, вивантажився чанк — віз знову лише запис (а як розбили — вже не поїде)
			int lost = r.getInt("Lost") + 1;
			r.putInt("Lost", lost);
			if (lost > 3) {
				r.putBoolean("Live", false);
				if (e != null && !e.isAlive())
					r.putBoolean("Gone", true);
			}
			return;
		}
		r.putInt("Lost", 0);
		if (cart.road() >= 0) {
			r.putInt("Road", cart.road());
			r.putInt("Pos", cart.roadPos());
		}
		List<int[]> pts = points(data, r);
		int h = Village.hour(l);
		boolean day = h >= 6 && h < 19;
		int state = r.getInt("State");
		if (pts != null) {
			int pos = r.getInt("Pos");
			if (state == ROAD && (pos <= 10 || pos >= pts.size() - 10)) {
				// доїхав до села — далі віз живе за звичаями села (стає, візник іде на майдан); запис бере новий шлях пізніше
				release(l, r, false);
				r.putInt("State", TOWN);
				r.putLong("Until", l.getGameTime() + 6000);
				return;
			}
			if (state == ROAD && !day)
				rest(l, r, cart, pts, pos, r.getInt("Dir"));
			else if (state == REST && day) {
				unrest(l, r);
				cart.setPark(null, 0, false);
				cart.setRoad(r.getInt("Road"), pos, r.getInt("Dir"));
				r.putInt("State", ROAD);
			}
		}
		if (l.getNearestPlayer(cart, LOSE) == null)
			release(l, r, true);
	}

	/** Звернути на узбіччя на ніч: віз стає збоку шляху, поруч — невелике вогнище. */
	private static void rest(ServerLevel l, CompoundTag r, CartEntity cart, List<int[]> pts, int pos, int dir) {
		int[] a = pts.get(Math.max(0, Math.min(pts.size() - 1, pos))), b = pts.get(Math.max(0, Math.min(pts.size() - 1, pos + dir * 4)));
		double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1, Math.hypot(dx, dz));
		dx /= len;
		dz /= len;
		double sx = -dz, sz = dx;
		Vec3 spot = new Vec3(a[0] + 0.5 + sx * 5, a[2], a[1] + 0.5 + sz * 5);
		float yaw = (float) (Math.atan2(dz, dx) * 180 / Math.PI) - 90F;
		cart.setPark(spot, yaw, false);
		r.putInt("State", REST);
		BlockPos fire = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(spot.x + sx * 3 + dx * 1.5, 0, spot.z + sz * 3 + dz * 1.5));
		if (l.getBlockState(fire).isAir() && l.getBlockState(fire.below()).isFaceSturdy(l, fire.below(), net.minecraft.core.Direction.UP) && l.getFluidState(fire.below()).isEmpty()) {
			l.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
			r.putLong("Fire", fire.asLong());
		}
	}

	/** Погасити вогнище, якщо воно ще наше. */
	private static void unrest(ServerLevel l, CompoundTag r) {
		if (!r.contains("Fire"))
			return;
		BlockPos f = BlockPos.of(r.getLong("Fire"));
		if (l.isLoaded(f) && l.getBlockState(f).is(Blocks.CAMPFIRE))
			l.setBlock(f, Blocks.AIR.defaultBlockState(), 3);
		r.remove("Fire");
	}

	/** Віз знов стає записом. despawn — прибрати сутності (гравець далеко). */
	private static void release(ServerLevel l, CompoundTag r, boolean despawn) {
		if (despawn) {
			for (String k : new String[] {"Driver", "Cart"})
				if (r.hasUUID(k)) {
					Entity e = l.getEntity(r.getUUID(k));
					if (e != null) {
						e.ejectPassengers();
						e.discard();
					}
				}
			unrest(l, r);
		} else {
			for (String k : new String[] {"Driver", "Cart"})
				if (r.hasUUID(k)) {
					Entity e = l.getEntity(r.getUUID(k));
					if (e != null)
						e.getPersistentData().remove(TAG);
				}
		}
		r.remove("Driver");
		r.remove("Cart");
		r.putBoolean("Live", false);
	}

	/** Сутність воза, що прокинулася з диска, а запис уже її не чекає (дубль) — геть. */
	@SubscribeEvent
	public static void join(EntityJoinLevelEvent event) {
		if (!(event.getLevel() instanceof ServerLevel l) || event.loadedFromDisk() == false)
			return;
		Entity e = event.getEntity();
		if (!e.getPersistentData().contains(TAG))
			return;
		String id = e.getPersistentData().getString(TAG);
		for (Tag t : all(SettlementData.get(l))) {
			CompoundTag r = (CompoundTag) t;
			if (r.getString("Id").equals(id) && r.getBoolean("Live") && (r.hasUUID("Cart") && r.getUUID("Cart").equals(e.getUUID())
					|| r.hasUUID("Driver") && r.getUUID("Driver").equals(e.getUUID())))
				return;
			if (r.getString("Id").equals(id) && r.getInt("State") == CAMP && r.getList("Members", Tag.TAG_INT_ARRAY).stream()
					.anyMatch(m -> net.minecraft.nbt.NbtUtils.loadUUID(m).equals(e.getUUID())))
				return;
		}
		event.setCanceled(true);
	}

	// ------------------------------------------------------------------ табори

	/** Під вечір (чи в полудень) на шляху попереду гравця може стояти чумацький табір. */
	private static void camps(ServerLevel l, SettlementData data, ListTag list) {
		int h = Village.hour(l);
		boolean evening = h >= 17 && h <= 22, noon = h >= 11 && h <= 13;
		if (!evening && !noon)
			return;
		int camps = 0;
		for (Tag t : list)
			if (((CompoundTag) t).getInt("State") == CAMP)
				camps++;
		if (camps >= 2 || l.random.nextInt(evening ? 3 : 6) != 0)
			return;
		for (var sp : l.players()) {
			if (sp.isSpectator() || data.near(sp.blockPosition(), 48) != null)
				continue;
			for (Roads.Connection c : Roads.connections(data)) {
				List<int[]> pts = c.points();
				int best = -1;
				double bd = 40 * 40;
				for (int i = 0; i < pts.size(); i += 3) {
					double dx = pts.get(i)[0] - sp.getX(), dz = pts.get(i)[1] - sp.getZ();
					if (dx * dx + dz * dz < bd) {
						bd = dx * dx + dz * dz;
						best = i;
					}
				}
				if (best < 0)
					continue;
				// попереду за поворотом: 70–100 точок шляху в бік, куди гравець дивиться
				for (int dir : new int[] {1, -1}) {
					int idx = best + dir * (70 + l.random.nextInt(30));
					if (idx < 30 || idx > pts.size() - 30)
						continue;
					int[] q = pts.get(idx);
					if (q[3] != 0 || l.getNearestPlayer(q[0] + 0.5, q[2], q[1] + 0.5, 50, false) != null)
						continue;
					BlockPos at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(q[0], 0, q[1]));
					if (!l.isPositionEntityTicking(at))
						continue;
					CompoundTag camp = new CompoundTag();
					camp.putString("Id", UUID.randomUUID().toString().substring(0, 8));
					camp.putInt("State", CAMP);
					camp.putInt("Road", c.index());
					camp.putInt("Pos", idx);
					camp.putInt("Dir", dir);
					camp.putInt("Size", 2 + l.random.nextInt(3));
					camp.putLong("Until", l.getGameTime() + (evening ? 24000 - (Village.hour(l) - 6) * 1000L : 2400));
					if (pitch(l, camp, pts, c)) {
						list.add(camp);
						return;
					}
				}
			}
		}
	}

	/** Поставити табір: вози півколом при шляху, посередині — вогнище з казанком. */
	private static boolean pitch(ServerLevel l, CompoundTag camp, List<int[]> pts, Roads.Connection c) {
		int idx = camp.getInt("Pos"), dir = camp.getInt("Dir");
		int[] a = pts.get(idx), b = pts.get(Math.max(0, Math.min(pts.size() - 1, idx + 4)));
		double dx = b[0] - a[0], dz = b[1] - a[1], len = Math.max(1, Math.hypot(dx, dz));
		dx /= len;
		dz /= len;
		double sx = -dz, sz = dx;
		Vec3 center = new Vec3(a[0] + 0.5 + sx * 10, a[2], a[1] + 0.5 + sz * 10);
		BlockPos fire = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(center));
		if (!l.getFluidState(fire.below()).isEmpty() || !l.getBlockState(fire).isAir())
			return false;
		int n = camp.getInt("Size");
		ListTag members = new ListTag();
		Settlement dest = dir > 0 ? c.to() : c.from();
		for (int k = 0; k < n; k++) {
			// півколо, відкрите до шляху
			double ang = Math.atan2(sz, sx) + Math.PI * (0.25 + 0.5 * k / Math.max(1, n - 1)) * 2 - Math.PI;
			Vec3 slot = center.add(Math.cos(ang) * 6.5, 0, Math.sin(ang) * 6.5);
			BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(slot));
			if (!l.getFluidState(p.below()).isEmpty())
				continue;
			CartEntity cart = Roads.spawnCart(l, pts, dest, c.index(), idx, dir, p, null);
			if (cart == null)
				continue;
			// віз боком до вогнища
			float yaw = (float) (Math.toDegrees(ang) + 180);
			cart.setPark(new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5), yaw, true);
			cart.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
			cart.getPersistentData().putString(TAG, camp.getString("Id"));
			members.add(net.minecraft.nbt.NbtUtils.createUUID(cart.getUUID()));
			Entity d = cart.getFirstPassenger();
			if (d != null) {
				d.getPersistentData().putString(TAG, camp.getString("Id"));
				members.add(net.minecraft.nbt.NbtUtils.createUUID(d.getUUID()));
			}
		}
		if (members.isEmpty())
			return false;
		l.setBlock(fire, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
		camp.putLong("Fire", fire.asLong());
		camp.putLong("Center", fire.asLong());
		camp.put("Members", members);
		return true;
	}

	/** Табір стоїть до ранку (чи до кінця полудневого спочинку), тоді розходиться: кожен віз — у свою дорогу. */
	private static void camp(ServerLevel l, SettlementData data, ListTag list, CompoundTag camp) {
		long now = l.getGameTime();
		BlockPos center = BlockPos.of(camp.getLong("Center"));
		boolean seen = l.getNearestPlayer(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, LOSE, false) != null;
		if (!seen) {
			// ніхто не бачить — прибрати сутності, табір лишається лише записом до свого часу
			for (Tag t : camp.getList("Members", Tag.TAG_INT_ARRAY)) {
				Entity e = l.getEntity(net.minecraft.nbt.NbtUtils.loadUUID(t));
				if (e != null) {
					e.ejectPassengers();
					e.discard();
				}
			}
			camp.put("Members", new ListTag());
			unrest(l, camp);
		} else if (camp.getList("Members", Tag.TAG_INT_ARRAY).isEmpty() && now < camp.getLong("Until")) {
			// гравець повернувся до табору, що стояв лише записом, — ставимо його знову (поки ще не видно зблизька)
			List<int[]> pts = points(data, camp);
			Roads.Connection c = connection(data, camp.getInt("Road"));
			if (pts != null && c != null && l.isPositionEntityTicking(center) && l.getNearestPlayer(center.getX() + 0.5, center.getY(), center.getZ() + 0.5, 40, false) == null
					&& !pitch(l, camp, pts, c))
				camp.putBoolean("Gone", true);
			return;
		}
		if (now < camp.getLong("Until") || Village.hour(l) < 6 && !seen)
			return;
		// розходяться: живі вози їдуть далі як мандрівні вози, решта — записами на тому ж шляху
		List<int[]> pts = points(data, camp);
		int k = 0;
		for (Tag t : camp.getList("Members", Tag.TAG_INT_ARRAY)) {
			Entity e = l.getEntity(net.minecraft.nbt.NbtUtils.loadUUID(t));
			if (e instanceof CartEntity cart && pts != null) {
				int dir = k % 2 == 0 ? camp.getInt("Dir") : -camp.getInt("Dir");
				cart.setPark(null, 0, false);
				cart.setRoad(camp.getInt("Road"), camp.getInt("Pos"), dir);
				CompoundTag w = wagon(camp.getInt("Road"), camp.getInt("Pos"), dir);
				w.putBoolean("Live", true);
				w.putUUID("Cart", cart.getUUID());
				Entity d = cart.getFirstPassenger();
				if (d != null) {
					w.putUUID("Driver", d.getUUID());
					d.getPersistentData().putString(TAG, w.getString("Id"));
				}
				cart.getPersistentData().putString(TAG, w.getString("Id"));
				list.add(w);
				k++;
			}
		}
		if (k == 0 && pts != null && list.size() < 12)
			list.add(wagon(camp.getInt("Road"), camp.getInt("Pos"), camp.getInt("Dir")));
		unrest(l, camp);
		camp.putBoolean("Gone", true);
	}
}
