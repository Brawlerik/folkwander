package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity.Plan;

/**
 * Міські події (план автора, розд. V і VII): пожежа (дим із дому, люди носять відра від криниці, вартовий керує), крадіжка
 * (злодій тікає з крамниці провулками, крамар кричить і біжить слідом, вартові женуться, перехожі показують, куди побіг;
 * гравець теж може перехопити), затримання (вартовий веде зв'язаного до в'язниці при казармі), суд (у найближчу середу —
 * на лаві підсудних, суддя виносить присуд, після того відпускають), вулична вистава на майдані, нічна тривога (дзвін у
 * ратуші, варта біжить до брами, люди виходять на ґанки з ліхтарями) і прибуття важливого гостя (вартові зустрічають
 * біля брами й супроводжують до ратуші, містяни стають обабіч вулиці). Пропажа дитини — квест громади (Community), а в
 * місті батьки й сусіди ще й самі шукають маля, гукаючи його.
 *
 * Події живуть у пам'яті сервера. Злодій у в'язниці — у s.extra «Jail» (uuid → день суду), бо це вже стан міста.
 * Учасниками, що мають бігти чи вести (злодій, крамар, вартові, гість), кермує tickNpc, решта — через план (adjust).
 */
public final class CityEvents {
	private CityEvents() {
	}

	static final int FIRE = 1, THEFT = 2, SHOW = 3, ALARM = 4, GUEST = 5;
	private static final long COOLDOWN = 4800;

	private static final class Ev {
		final int type;
		final long start;
		long until, phaseAt;
		int phase, building = -1, leg, side = -1;
		@Nullable
		UUID main, keeper;
		@Nullable
		BlockPos at, to, cell;
		final List<UUID> helpers = new ArrayList<>(), crowd = new ArrayList<>();
		final List<BlockPos> spots = new ArrayList<>(), route = new ArrayList<>();
		final List<Integer> guards = new ArrayList<>();

		Ev(int type, long now, long len) {
			this.type = type;
			start = now;
			until = now + len;
			phaseAt = now;
		}
	}

	/** Кого веде подія напряму: ціль (точка або сутність), швидкість. */
	private record Drive(@Nullable BlockPos to, int follow, double speed) {
	}

	private static final Map<Integer, Ev> ACTIVE = new HashMap<>();
	private static final Map<Integer, Long> NEXT = new HashMap<>();
	private static final Map<Integer, Drive> DRIVE = new HashMap<>();
	/** Гості, що відбули своє: прибрати, щойно ніхто не бачить. */
	private static final List<UUID> LEAVING = new ArrayList<>();

	// ================================================================== щосекунди (з VillageLife)

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		if (!CityLife.city(s))
			return;
		long now = l.getGameTime();
		if (sec % 2 == 0)
			cleanup(l);
		if (sec % 5 == 0)
			jail(l, s, data);
		if (sec % 2 == 1)
			CityQuests.tick(l, s, data);
		Ev ev = ACTIVE.get(s.id);
		if (ev != null) {
			if (now > ev.until || ev.start > now)
				end(l, s, ev);
			else
				step(l, s, data, ev, now);
		}
		if (ACTIVE.containsKey(s.id) || sec % 20 != 13)
			return;
		Long next = NEXT.get(s.id);
		if (next == null || next - now > COOLDOWN * 4) {
			NEXT.put(s.id, now + 2400);
			return;
		}
		if (now < next)
			return;
		RandomSource r = l.random;
		int h = Village.hour(l), wd = Village.weekday(l);
		Ev n = null;
		if (h >= 9 && h <= 16 && r.nextInt(14) == 0)
			n = theft(l, s, now);
		if (n == null && (wd == 6 || wd == 0) && h >= 13 && h <= 17 && r.nextInt(6) == 0)
			n = show(l, s, now);
		if (n == null && h >= 10 && h <= 14 && r.nextInt(40) == 0)
			n = guest(l, s, now);
		if (n == null && h >= 9 && h <= 18 && r.nextInt(70) == 0)
			n = fire(l, s, now);
		if (n == null && (h >= 22 || h < 4) && r.nextInt(45) == 0)
			n = alarm(l, s, now);
		if (n != null)
			ACTIVE.put(s.id, n);
	}

	/** /olenchik podiia pozhezha|kradizhka|vystava|tryvoha|gist — для перевірки. null — не міська подія. */
	@Nullable
	static String force(ServerPlayer sp, @Nullable Settlement s, String what) {
		if (!List.of("pozhezha", "kradizhka", "vystava", "tryvoha", "gist").contains(what))
			return null;
		if (s == null || !CityLife.city(s))
			return "§7Поруч нема міста.";
		ServerLevel l = sp.serverLevel();
		long now = l.getGameTime();
		Ev old = ACTIVE.get(s.id);
		if (old != null)
			end(l, s, old);
		Ev n = switch (what) {
			case "pozhezha" -> fire(l, s, now);
			case "kradizhka" -> theft(l, s, now);
			case "vystava" -> show(l, s, now);
			case "tryvoha" -> alarm(l, s, now);
			default -> guest(l, s, now);
		};
		if (n == null)
			return "§7Не вийшло: бракує учасників або місця поруч (підійди ближче до кварталів).";
		ACTIVE.put(s.id, n);
		return "§eМіська подія: " + what;
	}

	private static void step(ServerLevel l, Settlement s, SettlementData data, Ev ev, long now) {
		switch (ev.type) {
			case FIRE -> stepFire(l, s, ev, now);
			case THEFT -> stepTheft(l, s, data, ev, now);
			case SHOW -> stepShow(l, s, ev, now);
			case ALARM -> stepAlarm(l, s, ev, now);
			case GUEST -> stepGuest(l, s, ev, now);
			default -> end(l, s, ev);
		}
	}

	private static void end(ServerLevel l, Settlement s, Ev ev) {
		ACTIVE.remove(s.id);
		NEXT.put(s.id, l.getGameTime() + COOLDOWN + l.random.nextInt(3600));
		for (int id : ev.guards)
			DRIVE.remove(id);
		List<UUID> who = new ArrayList<>(ev.helpers);
		who.addAll(ev.crowd);
		if (ev.main != null)
			who.add(ev.main);
		if (ev.keeper != null)
			who.add(ev.keeper);
		for (UUID u : who)
			if (l.getEntity(u) instanceof SettlerEntity e) {
				DRIVE.remove(e.getId());
				if (e.getMainHandItem().is(Items.LEAD) || e.getMainHandItem().is(Items.GOLD_NUGGET))
					e.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				e.replanNow();
			}
		if (ev.type == GUEST && ev.main != null)
			LEAVING.add(ev.main);
	}

	// ================================================================== керування учасниками

	/** Подія сама веде цього (злодій, крамар у погоні, вартові, гість) — звичайний розклад і варта не втручаються. */
	public static boolean driven(SettlerEntity e) {
		return DRIVE.containsKey(e.getId());
	}

	static void tickNpc(SettlerEntity e) {
		if (e.tickCount % 5 != 0 || !(e.level() instanceof ServerLevel l))
			return;
		Drive d = DRIVE.get(e.getId());
		if (d == null)
			return;
		BlockPos to = d.to;
		Entity f = d.follow >= 0 ? l.getEntity(d.follow) : null;
		if (d.follow >= 0) {
			if (f == null || !f.isAlive()) {
				DRIVE.remove(e.getId());
				return;
			}
			to = f.blockPosition();
		}
		if (to == null)
			return;
		double d2 = e.distanceToSqr(to.getX() + 0.5, to.getY(), to.getZ() + 0.5);
		if (d2 > (f != null ? 4.0 : 1.6)) {
			if (e.getNavigation().isDone() || e.tickCount % 20 == 0)
				e.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, d.speed);
		} else {
			e.getNavigation().stop();
			if (f != null)
				e.getLookControl().setLookAt(f, 30, 30);
		}
	}

	private static void drive(SettlerEntity e, @Nullable BlockPos to, double speed) {
		DRIVE.put(e.getId(), new Drive(to, -1, speed));
	}

	private static void follow(SettlerEntity e, Entity who, double speed) {
		DRIVE.put(e.getId(), new Drive(null, who.getId(), speed));
	}

	/** Підправити план: помічники на пожежі, глядачі, натовп, люди на ґанках, батьки, що шукають маля, в'язні. */
	@Nullable
	static Plan adjust(SettlerEntity e, @Nullable Plan p) {
		if (!(e.level() instanceof ServerLevel l) || e.settlementId() < 0)
			return p;
		Settlement s = e.settlement();
		if (s == null)
			return p;
		Plan jailed = jailPlan(l, s, e);
		if (jailed != null)
			return jailed;
		Plan search = searchPlan(l, s, e, p);
		if (search != null)
			return search;
		Ev ev = ACTIVE.get(s.id);
		if (ev == null || l.getGameTime() > ev.until || p == null)
			return p;
		int i = ev.helpers.indexOf(e.getUUID());
		int c = ev.crowd.indexOf(e.getUUID());
		switch (ev.type) {
			case FIRE -> {
				if (i >= 0 && ev.at != null && ev.to != null) {
					boolean toFire = (ev.phase + i) % 2 == 1;
					BlockPos at = toFire ? ev.spots.get(i % ev.spots.size()) : ev.to.offset(i % 3 - 1, 0, i / 3 % 2);
					return new Plan(at, toFire ? SettlerEntity.WATER : SettlerEntity.CARRY, 1.2F, toFire ? Items.WATER_BUCKET : Items.BUCKET, false, false);
				}
				if (c >= 0 && ev.at != null)
					return new Plan(ev.spots.get((c + 3) % ev.spots.size()), SettlerEntity.FEAR, 1.0F, Items.AIR, false, false);
			}
			case THEFT -> {
				if (c >= 0 && c < ev.spots.size())
					return new Plan(ev.spots.get(c), SettlerEntity.TALK, 0.9F, Items.AIR, false, false);
			}
			case SHOW -> {
				if (i >= 0 && i < ev.spots.size())
					return new Plan(ev.spots.get(i), i == 2 ? SettlerEntity.DANCE : SettlerEntity.MUSIC, 0.9F,
							i == 0 ? DecorBlocks.SKRYPKA : i == 1 ? (s.culture == Culture.NORD ? DecorBlocks.LIRA : DecorBlocks.KOBZA) : Items.AIR, false, false);
				if (c >= 0 && c + 3 < ev.spots.size())
					return new Plan(ev.spots.get(c + 3), e.child() || c % 4 == 0 ? SettlerEntity.DANCE : SettlerEntity.TALK, 0.9F, Items.AIR, false, false);
			}
			case ALARM -> {
				if (c >= 0 && c < ev.spots.size())
					return new Plan(ev.spots.get(c), SettlerEntity.TALK, 1.0F, Items.LANTERN, false, false);
			}
			case GUEST -> {
				if (c >= 0 && c < ev.spots.size())
					return new Plan(ev.spots.get(c), ev.phase >= 1 ? SettlerEntity.GREET : SettlerEntity.TALK, 0.9F, Items.AIR, false, false);
			}
			default -> {
			}
		}
		return p;
	}

	// ================================================================== вулична сварка (з Quarrels)

	/** Хто біля сварки: id сварки → сутності, яких ведемо (роззяви, вартовий). */
	private static final Map<Integer, List<Integer>> QUARREL = new HashMap<>();
	private static final String[] GAWK = {"Ой, люди, гляньте, що робиться!", "Знову ці двоє...", "Ото зчепилися!", "Хтось би покликав варту.", "Та розборонить їх хто?"};

	/** Сварка на міській вулиці: роззяви стають колом, а як дійшло до бійки — найближчий вартовий іде розбороняти. */
	static void quarrel(ServerLevel l, Settlement s, int id, BlockPos at, SettlerEntity a, SettlerEntity b, boolean brawl) {
		if (!CityLife.city(s) || ACTIVE.containsKey(s.id))
			return;
		List<Integer> ids = QUARREL.computeIfAbsent(id, k -> new ArrayList<>());
		ids.removeIf(i -> l.getEntity(i) == null);
		if (ids.size() < 6) {
			List<BlockPos> spots = new ArrayList<>();
			ring(l, spots, at, 3.5, 8, id);
			for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new AABB(at).inflate(14, 4, 14), x -> x != a && x != b && free(x))) {
				if (ids.size() >= 6)
					break;
				drive(e, spots.get(ids.size() % spots.size()), 0.8);
				ids.add(e.getId());
				if (l.random.nextInt(3) == 0)
					e.say(GAWK[l.random.nextInt(GAWK.length)]);
			}
		}
		if (brawl && ids.stream().noneMatch(i -> l.getEntity(i) instanceof SettlerEntity g && CityWatch.isGuard(g))) {
			List<SettlerEntity> g = guards(l, s, at, 40, 1);
			if (!g.isEmpty()) {
				follow(g.get(0), a, 1.25);
				ids.add(g.get(0).getId());
				g.get(0).say("Що тут коїться? Стояти!");
			}
		}
	}

	/** Сварка скінчилась — відпускаємо роззяв і вартового до звичних справ. */
	static void quarrelEnd(int id) {
		List<Integer> ids = QUARREL.remove(id);
		if (ids != null)
			for (int i : ids)
				DRIVE.remove(i);
	}

	// ================================================================== допоміжне

	private static boolean free(SettlerEntity e) {
		return e.isAlive() && !e.child() && !e.isSleeping() && e.activity() != SettlerEntity.SLEEP && !CityWatch.isGuard(e) && !driven(e) && !e.isPassenger()
				&& e.homeIndex() >= 0 && !e.lostChild();
	}

	private static boolean playerNear(ServerLevel l, BlockPos p, double r) {
		return l.getNearestPlayer(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r, false) != null;
	}

	private static void tell(ServerLevel l, BlockPos p, double r, String msg) {
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(p, r))
				sp.displayClientMessage(Component.literal(msg), true);
	}

	private static BlockPos ground(ServerLevel l, BlockPos p) {
		return l.isLoaded(p) ? l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p) : p;
	}

	/** Вартові міста поблизу точки (воротарі; стрільців на мурах не чіпаємо). */
	private static List<SettlerEntity> guards(ServerLevel l, Settlement s, BlockPos near, double r, int max) {
		List<SettlerEntity> out = new ArrayList<>(l.getEntitiesOfClass(SettlerEntity.class, new AABB(near).inflate(r, 24, r),
				e -> e.isAlive() && CityWatch.isGuard(e) && !CityWatch.wallGuard(e) && e.getPersistentData().getInt(CityWatch.GUARD) == s.id && !driven(e)));
		out.sort((a, b) -> Double.compare(a.distanceToSqr(near.getX(), near.getY(), near.getZ()), b.distanceToSqr(near.getX(), near.getY(), near.getZ())));
		return out.size() > max ? out.subList(0, max) : out;
	}

	@Nullable
	private static Building townHall(Settlement s) {
		for (Building b : s.buildings)
			if (Village.townHall(b))
				return b;
		return null;
	}

	private static List<Building> of(Settlement s, BuildingType t) {
		List<Building> out = new ArrayList<>();
		for (Building b : s.buildings)
			if (b.type() == t)
				out.add(b);
		return out;
	}

	/** Кільце точок довкола центру (для натовпу). */
	private static void ring(ServerLevel l, List<BlockPos> out, BlockPos c, double r, int n, int salt) {
		for (int k = 0; k < n; k++) {
			double a = (k + salt * 0.37) * Math.PI * 2 / n;
			out.add(ground(l, c.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r))));
		}
	}

	private static void cleanup(ServerLevel l) {
		DRIVE.keySet().removeIf(id -> l.getEntity(id) == null);
		LEAVING.removeIf(u -> {
			Entity g = l.getEntity(u);
			if (g == null || !g.isAlive())
				return true;
			if (l.getNearestPlayer(g, 28) == null) {
				g.discard();
				return true;
			}
			return false;
		});
	}

	// ================================================================== пожежа

	@Nullable
	private static Ev fire(ServerLevel l, Settlement s, long now) {
		List<Integer> pick = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (b.type() == BuildingType.TOWNHOUSE && s.populated.contains(i) && l.isLoaded(b.door()) && playerNear(l, b.door(), 56) && !playerNear(l, b.door(), 10))
				pick.add(i);
		}
		if (pick.isEmpty())
			return null;
		int bi = pick.get(l.random.nextInt(pick.size()));
		Building b = s.buildings.get(bi);
		Ev ev = new Ev(FIRE, now, 1800);
		ev.building = bi;
		ev.at = b.local(b.hx() + b.w() / 2, CityHouses.eaveOf(b) + 1, b.hz() + b.d() / 2);
		BlockPos porch = Village.porch(b, s.culture);
		// вода: найближча міська криниця, а нема — майдан (там криниця-журавель)
		BlockPos water = s.square();
		double best = Double.MAX_VALUE;
		for (Building w : of(s, BuildingType.CITY_WELL)) {
			BlockPos q = CityPublic.wellSpot(w, 0);
			if (q.distSqr(porch) < best) {
				best = q.distSqr(porch);
				water = q;
			}
		}
		ev.to = water;
		ring(l, ev.spots, porch, 2.5, 6, bi);
		for (SettlerEntity e : VillageEvents.settlers(l, s))
			if (free(e) && e.distanceToSqr(porch.getX(), porch.getY(), porch.getZ()) < 48 * 48) {
				if (e.homeIndex() == bi)
					ev.crowd.add(e.getUUID());
				else if (ev.helpers.size() < 7)
					ev.helpers.add(e.getUUID());
			}
		if (ev.helpers.size() < 2)
			return null;
		for (SettlerEntity g : guards(l, s, porch, 96, 1)) {
			ev.guards.add(g.getId());
			drive(g, ground(l, porch.offset(0, 0, -2)), 1.15);
		}
		for (UUID u : ev.helpers)
			if (l.getEntity(u) instanceof SettlerEntity e)
				e.replanNow();
		if (l.getEntity(ev.helpers.get(0)) instanceof SettlerEntity first)
			first.say("Горить! Води! Ставайте з відрами!");
		tell(l, porch, 80, "§6Пожежа! З міщанського дому валить дим — люди біжать із відрами.");
		return ev;
	}

	private static void stepFire(ServerLevel l, Settlement s, Ev ev, long now) {
		if (ev.at == null)
			return;
		float left = (ev.until - now) / 1800F;
		int n = (int) (2 + 8 * left);
		l.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, ev.at.getX() + 0.5, ev.at.getY() + 1, ev.at.getZ() + 0.5, n / 2 + 1, 1.2, 0.4, 1.2, 0.01);
		l.sendParticles(ParticleTypes.LARGE_SMOKE, ev.at.getX() + 0.5, ev.at.getY(), ev.at.getZ() + 0.5, n, 1.5, 0.6, 1.5, 0.02);
		if (left > 0.5)
			l.sendParticles(ParticleTypes.FLAME, ev.at.getX() + 0.5, ev.at.getY() - 1, ev.at.getZ() + 0.5, 3, 1.0, 0.5, 1.0, 0.01);
		if (now % 60 < 20)
			l.playSound(null, ev.at, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1.5F, 0.8F);
		// хто з відром — вилляв, біжить по нове; так щокілька секунд
		if (now - ev.phaseAt >= 120) {
			ev.phase++;
			ev.phaseAt = now;
			for (UUID u : ev.helpers)
				if (l.getEntity(u) instanceof SettlerEntity e) {
					e.replanNow();
					if ((ev.phase + ev.helpers.indexOf(u)) % 2 == 1)
						l.playSound(null, e.blockPosition(), SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.8F, 1F);
				}
			if (ev.phase == 3 && !ev.guards.isEmpty() && l.getEntity(ev.guards.get(0)) instanceof SettlerEntity g)
				g.say("Ланцюгом, ланцюгом! Відра з рук у руки!");
		}
		if (ev.until - now < 25) {
			l.playSound(null, ev.at, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.2F, 1F);
			tell(l, ev.at, 80, "§aВогонь загасили. Дім цілий — лише закіптюжений.");
		}
	}

	// ================================================================== крадіжка, погоня, затримання

	@Nullable
	private static Ev theft(ServerLevel l, Settlement s, long now) {
		List<SettlerEntity> all = VillageEvents.settlers(l, s);
		Building shop = null;
		SettlerEntity keeper = null;
		int si = -1;
		for (int i = 0; i < s.buildings.size() && keeper == null; i++) {
			Building b = s.buildings.get(i);
			if (b.type() != BuildingType.SHOP || !l.isLoaded(b.door()) || !playerNear(l, b.door(), 48))
				continue;
			BlockPos k = CityShops.keeperSpot(b);
			for (SettlerEntity e : all)
				if (e.homeIndex() == i && e.profession() == CityShops.kind(b).keeper && free(e) && e.blockPosition().closerThan(k, 8)) {
					keeper = e;
					shop = b;
					si = i;
					break;
				}
		}
		if (keeper == null)
			return null;
		BlockPos front = CityShops.customerSpot(shop, 0);
		SettlerEntity thief = null;
		double bd = Double.MAX_VALUE;
		for (SettlerEntity e : all)
			if (free(e) && !e.female() && !e.elder() && e.homeIndex() != si && e.profession() != Profession.PRIEST) {
				double d = e.distanceToSqr(front.getX(), front.getY(), front.getZ());
				if (d < bd && d < 40 * 40) {
					bd = d;
					thief = e;
				}
			}
		if (thief == null)
			return null;
		Ev ev = new Ev(THEFT, now, 3600);
		ev.building = si;
		ev.main = thief.getUUID();
		ev.keeper = keeper.getUUID();
		ev.at = front;
		// втікає трьома-чотирма провулками: від ґанку до ґанку дедалі далі від крамниці
		List<Building> homes = of(s, BuildingType.TOWNHOUSE);
		BlockPos last = front;
		for (int k = 0; k < 4 && !homes.isEmpty(); k++) {
			Building best = null;
			double score = -1;
			for (int t = 0; t < 12; t++) {
				Building h = homes.get(l.random.nextInt(homes.size()));
				double dl = Math.sqrt(Village.porch(h, s.culture).distSqr(last)), df = Math.sqrt(Village.porch(h, s.culture).distSqr(front));
				if (dl < 12 || dl > 30)
					continue;
				double sc = df - dl * 0.3;
				if (sc > score) {
					score = sc;
					best = h;
				}
			}
			if (best == null)
				break;
			last = Village.porch(best, s.culture);
			ev.route.add(last);
		}
		if (ev.route.isEmpty())
			return null;
		drive(thief, front, 0.9);
		return ev;
	}

	private static void stepTheft(ServerLevel l, Settlement s, SettlementData data, Ev ev, long now) {
		SettlerEntity thief = ev.main == null ? null : l.getEntity(ev.main) instanceof SettlerEntity t ? t : null;
		SettlerEntity keeper = ev.keeper == null ? null : l.getEntity(ev.keeper) instanceof SettlerEntity k ? k : null;
		if (thief == null || !thief.isAlive()) {
			end(l, s, ev);
			return;
		}
		switch (ev.phase) {
			case 0 -> { // підходить до прилавка, «приглядається»
				if (thief.blockPosition().closerThan(ev.at, 2.5) || now - ev.phaseAt > 1200) {
					if (!thief.blockPosition().closerThan(ev.at, 6)) {
						end(l, s, ev);
						return;
					}
					ev.phase = 1;
					ev.phaseAt = now;
					thief.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLD_NUGGET));
					drive(thief, ev.route.get(0), 1.25);
					if (keeper != null) {
						keeper.say("Злодій! Тримайте злодія! Гаманця вхопив!");
						follow(keeper, thief, 1.1);
					}
					List<SettlerEntity> gs = guards(l, s, thief.blockPosition(), 96, 2);
					for (SettlerEntity g : gs) {
						ev.guards.add(g.getId());
						follow(g, thief, 1.3);
					}
					tell(l, thief.blockPosition(), 64, "§6«Тримайте злодія!» — з крамниці вибіг чоловік, крамар біжить слідом" + (gs.isEmpty() ? "." : ", варта кинулась навздогін."));
				}
			}
			case 1 -> { // погоня
				if (ev.leg < ev.route.size() && thief.blockPosition().closerThan(ev.route.get(ev.leg), 2.5)) {
					ev.leg++;
					if (ev.leg < ev.route.size())
						drive(thief, ev.route.get(ev.leg), ev.leg % 2 == 0 ? 1.2 : 1.3);
				}
				// перехожі показують, куди побіг
				if (now % 40 == 0)
					for (SettlerEntity e : VillageEvents.settlers(l, s))
						if (free(e) && e != keeper && ev.crowd.size() < 8 && !ev.crowd.contains(e.getUUID()) && e.distanceToSqr(thief) < 100) {
							ev.crowd.add(e.getUUID());
							ev.spots.add(e.blockPosition());
							e.replanNow();
							if (ev.crowd.size() % 3 == 1)
								e.say(l.random.nextBoolean() ? "Он він, побіг провулком!" : "Ловіть його!");
						}
				ServerPlayer hero = l.getNearestPlayer(thief, 1.8) instanceof ServerPlayer sp ? sp : null;
				SettlerEntity caught = null;
				for (int id : ev.guards)
					if (l.getEntity(id) instanceof SettlerEntity g && g.distanceToSqr(thief) < 3.2)
						caught = g;
				if (hero != null && caught == null) {
					// гравець перехопив — варта, що біжить, забирає
					for (int id : ev.guards)
						if (l.getEntity(id) instanceof SettlerEntity g)
							caught = g;
					s.addRep(hero.getUUID(), 6);
					data.changed();
					hero.displayClientMessage(Component.literal("§aТи перехопив злодія! Громада цього не забуде."), false);
					if (caught == null) { // варти нема — сам і віддав крамареві
						thief.say("Пусти! Віддам, віддам…");
						end(l, s, ev);
						return;
					}
				}
				if (caught != null) {
					arrest(l, s, ev, thief, caught, now);
					return;
				}
				if (ev.leg >= ev.route.size() && now - ev.phaseAt > 400 || now - ev.phaseAt > 2400) {
					if (keeper != null)
						keeper.say("Утік, гаспид… Шукай тепер вітра в полі.");
					tell(l, thief.blockPosition(), 64, "§7Злодій загубився в провулках.");
					end(l, s, ev);
				}
			}
			case 2 -> { // ведуть до в'язниці
				SettlerEntity g = ev.guards.isEmpty() ? null : l.getEntity(ev.guards.get(0)) instanceof SettlerEntity x ? x : null;
				if (g == null || ev.cell == null) {
					end(l, s, ev);
					return;
				}
				if (g.blockPosition().closerThan(ev.cell, 3) || thief.blockPosition().closerThan(ev.cell, 2)) {
					CompoundTag jail = s.extra.getCompound("Jail");
					jail.putLong(thief.getUUID().toString(), trialDay(l, s));
					s.extra.put("Jail", jail);
					data.changed();
					g.say("Посидиш до суду.");
					end(l, s, ev);
				}
			}
			default -> end(l, s, ev);
		}
	}

	private static void arrest(ServerLevel l, Settlement s, Ev ev, SettlerEntity thief, SettlerEntity guard, long now) {
		ev.phase = 2;
		ev.phaseAt = now;
		ev.until = Math.max(ev.until, now + 3000);
		ev.cell = cell(s);
		thief.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.LEAD));
		thief.say("Та я ж не хотів…");
		guard.say("Стій! Іменем міста — затримано.");
		guard.swing(InteractionHand.MAIN_HAND);
		for (int id : ev.guards)
			DRIVE.remove(id);
		ev.guards.clear();
		ev.guards.add(guard.getId());
		if (ev.keeper != null && l.getEntity(ev.keeper) instanceof SettlerEntity k) {
			DRIVE.remove(k.getId());
			k.say("Слава Богу, впіймали!");
			k.replanNow();
		}
		if (ev.cell != null) {
			drive(guard, ev.cell, 0.75);
			follow(thief, guard, 0.8);
		}
		tell(l, thief.blockPosition(), 64, "§eВартовий веде зв'язаного злодія до в'язниці.");
	}

	/** Місце в камері в'язниці при казармі (друга камера), а нема казарми — біля ратуші. */
	@Nullable
	private static BlockPos cell(Settlement s) {
		for (Building b : s.buildings)
			if (b.type() == BuildingType.BARRACKS)
				return b.local(b.hx() + 8, 1, b.hz() + 5);
		Building th = townHall(s);
		return th == null ? null : Village.inside(th, s.culture);
	}

	/** День суду: найближча середа (є судова палата) або післязавтра. */
	private static long trialDay(ServerLevel l, Settlement s) {
		long today = Village.day(l);
		if (s.find(BuildingType.COURTHOUSE) < 0)
			return today + 2;
		int wd = Village.weekday(l);
		int add = Math.floorMod(3 - wd, 7);
		return today + (add == 0 ? 7 : add);
	}

	@Nullable
	private static Plan jailPlan(ServerLevel l, Settlement s, SettlerEntity e) {
		CompoundTag jail = s.extra.getCompound("Jail");
		if (jail.isEmpty() || !jail.contains(e.getUUID().toString()))
			return null;
		long day = jail.getLong(e.getUUID().toString());
		long today = Village.day(l);
		int h = Village.hour(l);
		Building court = s.find(BuildingType.COURTHOUSE) >= 0 ? s.buildings.get(s.find(BuildingType.COURTHOUSE)) : null;
		if (today == day && court != null && h >= 9 && h <= 11)
			return new Plan(CityPublic.dock(court), SettlerEntity.IDLE, 0.7F, Items.AIR, false, false);
		BlockPos c = cell(s);
		if (c == null || today > day || today == day && h >= 12)
			return null;
		return new Plan(c, h >= 21 || h < 6 ? SettlerEntity.SIT : SettlerEntity.IDLE, 0.7F, Items.AIR, h >= 21 || h < 6, false);
	}

	/** Суд: у день суду о 11-й суддя виносить присуд; опівдні засудженого відпускають (заплатив пеню й повернув крадене). */
	private static void jail(ServerLevel l, Settlement s, SettlementData data) {
		CompoundTag jail = s.extra.getCompound("Jail");
		if (jail.isEmpty())
			return;
		long today = Village.day(l);
		int h = Village.hour(l);
		boolean changed = false;
		for (String k : new ArrayList<>(jail.getAllKeys())) {
			long day = jail.getLong(k);
			if (today > day || today == day && h >= 12) {
				jail.remove(k);
				changed = true;
				continue;
			}
			if (today == day && h == 11 && !s.extra.getCompound("Verdict").contains(k)) {
				int ci = s.find(BuildingType.COURTHOUSE);
				if (ci < 0)
					continue;
				Building court = s.buildings.get(ci);
				for (SettlerEntity j : l.getEntitiesOfClass(SettlerEntity.class, new AABB(CityPublic.judgeSeat(court)).inflate(8, 4, 8), x -> x.profession() == Profession.JUDGE)) {
					j.say("Винен у крадіжці. Повернути крадене, заплатити пеню на місто — і щоб більше тебе тут не бачили з чужим.");
					tell(l, j.blockPosition(), 24, "§eСуд: злодія визнано винним — пеня, повернення краденого і відпущення.");
					break;
				}
				CompoundTag v = s.extra.getCompound("Verdict");
				v.putLong(k, today);
				s.extra.put("Verdict", v);
				changed = true;
			}
		}
		if (changed) {
			s.extra.put("Jail", jail);
			CompoundTag v = s.extra.getCompound("Verdict");
			for (String k : new ArrayList<>(v.getAllKeys()))
				if (v.getLong(k) < today - 1)
					v.remove(k);
			data.changed();
		}
	}

	// ================================================================== пропажа дитини (до квесту громади)

	@Nullable
	private static Plan searchPlan(ServerLevel l, Settlement s, SettlerEntity e, @Nullable Plan p) {
		if (e.child() || e.homeIndex() < 0 || p == null || p.sleep())
			return null;
		int h = Village.hour(l);
		if (h < 7 || h > 20 || !CityLife.city(s))
			return null;
		// чиє маля загубилось: свої шукають; сусіди з того ж ряду — деякі
		for (SettlerEntity kid : l.getEntitiesOfClass(SettlerEntity.class, new AABB(s.center).inflate(s.radius + 48, 40, s.radius + 48), x -> x.isAlive() && x.lostChild())) {
			int kh = kid.homeIndex();
			boolean own = kh == e.homeIndex();
			boolean neighbour = !own && Math.abs(kh - e.homeIndex()) <= 2 && Math.floorMod(e.getUUID().hashCode(), 3) == 0;
			if (!own && !neighbour)
				continue;
			long slot = l.getGameTime() / 600;
			List<Building> homes = of(s, BuildingType.TOWNHOUSE);
			BlockPos to = homes.isEmpty() ? Village.squareSpot(s, (int) slot) : Village.porch(homes.get(Math.floorMod((int) slot * 7 + e.getUUID().hashCode(), homes.size())), s.culture);
			if (l.getGameTime() % 600 < 20)
				e.say(kid.getName().getString() + "! Де ти, дитино?");
			return new Plan(to, SettlerEntity.TALK, 1.0F, Items.AIR, false, false);
		}
		return null;
	}

	// ================================================================== вулична вистава

	@Nullable
	private static Ev show(ServerLevel l, Settlement s, long now) {
		BlockPos sq = s.square();
		if (!l.isLoaded(sq) || !playerNear(l, sq, 64) || l.isRaining())
			return null;
		Ev ev = new Ev(SHOW, now, 2400);
		ev.spots.add(ground(l, sq.offset(-2, 0, 3)));
		ev.spots.add(ground(l, sq.offset(2, 0, 3)));
		ev.spots.add(ground(l, sq.offset(0, 0, 4)));
		ring(l, ev.spots, sq.offset(0, 0, 4), 4.5, 12, (int) (now % 7));
		for (SettlerEntity e : VillageEvents.settlers(l, s)) {
			if (!e.isAlive() || CityWatch.isGuard(e) || driven(e) || e.isSleeping() || e.lostChild() || e.homeIndex() < 0)
				continue;
			if (e.distanceToSqr(sq.getX(), sq.getY(), sq.getZ()) > 56 * 56)
				continue;
			if (ev.helpers.size() < 3 && !e.child())
				ev.helpers.add(e.getUUID());
			else if (ev.crowd.size() < 12 && (e.child() || l.random.nextInt(3) > 0))
				ev.crowd.add(e.getUUID());
		}
		if (ev.helpers.size() < 3)
			return null;
		for (UUID u : ev.helpers)
			if (l.getEntity(u) instanceof SettlerEntity e)
				e.replanNow();
		for (UUID u : ev.crowd)
			if (l.getEntity(u) instanceof SettlerEntity e)
				e.replanNow();
		if (l.getEntity(ev.helpers.get(2)) instanceof SettlerEntity a)
			a.say("Гей, люди добрі! Ставайте в коло — буде вам і пісня, і жарт!");
		tell(l, sq, 72, "§eНа майдані вулична вистава: музики грають, збираються глядачі.");
		return ev;
	}

	private static void stepShow(ServerLevel l, Settlement s, Ev ev, long now) {
		if (now - ev.phaseAt >= 600) {
			ev.phase++;
			ev.phaseAt = now;
			if (l.getEntity(ev.helpers.get(2)) instanceof SettlerEntity a)
				a.say(switch (ev.phase % 3) {
					case 0 -> "А тепер — про кума, що з чортом у карти грав!";
					case 1 -> "Хто дасть мідяка — тому заграємо його улюбленої!";
					default -> "Дякуємо, люди добрі, за ласку!";
				});
		}
		if (now % 100 == 0)
			l.sendParticles(ParticleTypes.NOTE, ev.spots.get(0).getX() + 0.5, ev.spots.get(0).getY() + 2.3, ev.spots.get(0).getZ() + 0.5, 2, 1.5, 0.2, 0.2, 0.5);
	}

	// ================================================================== нічна тривога

	@Nullable
	private static Ev alarm(ServerLevel l, Settlement s, long now) {
		CityWatch.City city = null;
		for (CityWatch.City c : CityWatch.cities(l))
			if (c.s() == s)
				city = c;
		if (city == null)
			return null;
		int side = l.random.nextInt(4);
		BlockPos gate = city.at(side, city.g(side) - 3, 0, city.gates()[side] + 1);
		if (!l.isLoaded(gate) || !playerNear(l, new BlockPos(city.cx(), city.cy(), city.cz()), city.w().radius + 32))
			return null;
		Ev ev = new Ev(ALARM, now, 1400);
		ev.side = side;
		ev.at = gate;
		for (SettlerEntity g : guards(l, s, gate, 160, 6)) {
			ev.guards.add(g.getId());
			drive(g, ground(l, gate.offset(l.random.nextInt(5) - 2, 0, l.random.nextInt(5) - 2)), 1.25);
		}
		// люди виходять на ґанки з ліхтарями (не всі — хтось і не прокинувся)
		for (SettlerEntity e : VillageEvents.settlers(l, s)) {
			if (e.child() || !e.isAlive() || CityWatch.isGuard(e) || e.homeIndex() < 0 || ev.crowd.size() >= 14 || l.random.nextInt(5) < 2)
				continue;
			Building hb = s.building(e.homeIndex());
			if (hb == null || !Village.isHome(hb.type()))
				continue;
			ev.crowd.add(e.getUUID());
			ev.spots.add(Village.porch(hb, s.culture));
			e.replanNow();
		}
		Building th = townHall(s);
		ev.to = th == null ? s.square() : th.door();
		tell(l, ev.to, 160, "§cНічна тривога! Б'ють у дзвін, варта біжить до брами.");
		return ev;
	}

	private static void stepAlarm(ServerLevel l, Settlement s, Ev ev, long now) {
		if (now - ev.start < 400 && now % 30 == 0 && ev.to != null)
			l.playSound(null, ev.to, SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3.0F, 0.9F);
		if (ev.phase == 0 && now - ev.start > 600) {
			ev.phase = 1;
			String[] why = {"Хибна тривога: за муром вили вовки, а стрільцеві привиділась ватага.", "За ровом хтось блукав із вогником і щез — варта до ранку не спатиме.",
					"Чумацький віз загрузнув біля брами — вартові допомогли й відчинили.", "На мурі зірвалась драбина — тільки й того. Розходьтесь спати."};
			tell(l, ev.at == null ? s.square() : ev.at, 160, "§7" + why[l.random.nextInt(why.length)]);
			if (!ev.guards.isEmpty() && l.getEntity(ev.guards.get(0)) instanceof SettlerEntity g)
				g.say("Відбій! Розходьтеся по хатах.");
		}
	}

	// ================================================================== важливий гість

	@Nullable
	private static Ev guest(ServerLevel l, Settlement s, long now) {
		Building th = townHall(s);
		CityWatch.City city = null;
		for (CityWatch.City c : CityWatch.cities(l))
			if (c.s() == s)
				city = c;
		if (th == null || city == null)
			return null;
		int side = -1;
		for (int k = 0; k < 4; k++) {
			BlockPos out = city.at(k, city.g(k) + 16, 0, city.gates()[k] + 1);
			if (l.isLoaded(out) && !playerNear(l, out, 22)) {
				side = k;
				break;
			}
		}
		if (side < 0)
			return null;
		BlockPos spawn = ground(l, city.at(side, city.g(side) + 16, 0, city.gates()[side] + 1));
		SettlerEntity g = SettlementContent.settler.create(l);
		if (g == null)
			return null;
		String[] titles = {"Повітовий суддя", "Посланець від сотника", "Купець першої гільдії", "Ревізор зі столиці"};
		String title = titles[l.random.nextInt(titles.length)];
		String name = PeopleNames.full(s.culture, PeopleNames.first(s.culture, false, l.random), PeopleNames.family(s.culture, l.random), false);
		g.setupTraveler(s, s.culture, Profession.MERCHANT, false, name, 0);
		g.setTravelLook(0);
		g.setCustomName(Component.literal(title + " " + name));
		g.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
		g.setDropChance(EquipmentSlot.HEAD, 0);
		g.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0, 0);
		g.setPersistenceRequired();
		l.addFreshEntity(g);
		Ev ev = new Ev(GUEST, now, 4800);
		ev.main = g.getUUID();
		ev.side = side;
		// дорога: від брами — головною вулицею на майдан, далі до ратуші й усередину
		for (int d = city.g(side) + 4; d > 4; d -= 10)
			ev.route.add(ground(l, city.at(side, d, 0, city.gates()[side] + 1)));
		ev.route.add(th.door().relative(th.facing().getOpposite(), 2));
		ev.route.add(Village.inside(th, s.culture));
		drive(g, ev.route.get(0), 0.7);
		// варта брами зустрічає й супроводжує
		for (SettlerEntity gd : guards(l, s, city.at(side, city.g(side), 0, city.gates()[side] + 1), 40, 2)) {
			ev.guards.add(gd.getId());
			follow(gd, g, 0.8);
		}
		// містяни стають обабіч вулиці
		int k = 0;
		for (SettlerEntity e : VillageEvents.settlers(l, s)) {
			if (!e.isAlive() || CityWatch.isGuard(e) || e.homeIndex() < 0 || e.isSleeping() || driven(e) || l.random.nextInt(3) == 0 || ev.crowd.size() >= 14)
				continue;
			int d = Math.max(SettlementStructure.CITY_R + 4, city.g(side) - 8 - (k / 2) * 5);
			int lat = (k % 2 == 0 ? 3 : -3);
			ev.crowd.add(e.getUUID());
			ev.spots.add(ground(l, city.at(side, d, lat, city.gates()[side] + 1)));
			e.replanNow();
			k++;
		}
		tell(l, spawn, 200, "§eДо міста прибуває " + title.toLowerCase() + " — варта зустрічає біля брами, люди виходять на вулицю.");
		return ev;
	}

	private static void stepGuest(ServerLevel l, Settlement s, Ev ev, long now) {
		SettlerEntity g = ev.main != null && l.getEntity(ev.main) instanceof SettlerEntity x ? x : null;
		if (g == null || !g.isAlive()) {
			end(l, s, ev);
			return;
		}
		if (ev.leg < ev.route.size() && g.blockPosition().closerThan(ev.route.get(ev.leg), 2.5)) {
			ev.leg++;
			if (ev.leg == 1) {
				ev.phase = 1;
				for (UUID u : ev.crowd)
					if (l.getEntity(u) instanceof SettlerEntity e)
						e.replanNow();
				g.say("Мир вашому місту!");
			}
			if (ev.leg < ev.route.size())
				drive(g, ev.route.get(ev.leg), 0.7);
			else {
				// у ратуші: гостя приймає війт
				ev.phase = 2;
				ev.until = Math.min(ev.until, now + 900);
				g.say("Маю справу до пана війта.");
				for (int id : ev.guards)
					DRIVE.remove(id);
				tell(l, g.blockPosition(), 48, "§7Гість у ратуші — війт приймає його в кабінеті.");
			}
		}
		if (ev.phase == 1 && now % 80 == 0)
			for (UUID u : ev.crowd)
				if (l.getEntity(u) instanceof SettlerEntity e && e.distanceToSqr(g) < 25 && l.random.nextInt(4) == 0)
					e.gesture(1);
	}

	/** Хто з жителів зараз у ролі події (щоб розмова з ним не збивала її). */
	static boolean busy(SettlerEntity e) {
		return driven(e);
	}

	/** Чи житель зараз у в'язниці (для розмов і квестів). */
	static boolean jailed(Settlement s, UUID u) {
		return s.extra.getCompound("Jail").contains(u.toString());
	}

	/** Скільки в'язнів у місті (для квестів ратуші). */
	static int prisoners(Settlement s) {
		return s.extra.getCompound("Jail").size();
	}

	static List<Resident> residentsOf(Settlement s, Profession p) {
		List<Resident> out = new ArrayList<>();
		for (Resident r : s.residents)
			if (!r.dead && r.profession == p)
				out.add(r);
		return out;
	}
}
