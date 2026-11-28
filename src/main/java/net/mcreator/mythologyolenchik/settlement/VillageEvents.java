package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Випадкові пригоди в селі (беклог #26–30): п'яничка падає посеред вулиці й сусіди його піднімають; відьма на мітлі з
 * реготом пролітає низько над хатами; відьми кружляють над майданом — люди тікають до церкви; чорт заглядає у вікна
 * корчми й хат; опудало на городі оживає й переходить на інший город, перестрибуючи тин.
 *
 * Події (крім опудал) живуть лише в пам'яті сервера й тривають хвилину-дві; гості-нечисть, що лишились після
 * перезапуску, розвіюються самі. Опудала — постійні: де стоять і куди пішли, пам'ятають самі (persistent data).
 */
public final class VillageEvents {
	private VillageEvents() {
	}

	/** Мітка гостя (MillGuestEntity), яким керують ці події, а не корчма «Млин». */
	public static final String TAG = "OlenchikEvent";
	static final int DRUNK = 1, PASS = 2, CIRCLE = 3, CHORT = 4;
	/** Найменша перерва між подіями в одному селі (тіки). */
	private static final long COOLDOWN = 3600;

	private static final class Ev {
		final int type;
		final long start;
		long until, phaseAt;
		int phase, falls, seen, building = -1, church = -1;
		@Nullable
		UUID drunk;
		@Nullable
		BlockPos fall, stagger, glass;
		final List<UUID> helpers = new ArrayList<>();
		final List<BlockPos> spots = new ArrayList<>();
		final List<UUID> guests = new ArrayList<>();
		final Set<UUID> scared = new HashSet<>();

		Ev(int type, long now, long len) {
			this.type = type;
			start = now;
			until = now + len;
			phaseAt = now;
		}
	}

	private static final Map<Integer, Ev> ACTIVE = new HashMap<>();
	private static final Map<Integer, Long> NEXT = new HashMap<>();

	// ================================================================== щосекунди (з VillageLife, коли поруч гравець)

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		long now = l.getGameTime();
		Ev ev = ACTIVE.get(s.id);
		if (ev != null) {
			if (now > ev.until || ev.start > now)
				end(l, s, ev);
			else
				step(l, s, ev, now);
		}
		if (sec % 10 == 3)
			scarecrows(l, s, data);
		if (ACTIVE.containsKey(s.id) || sec % 20 != 11)
			return;
		Long next = NEXT.get(s.id);
		if (next == null || next - now > COOLDOWN * 4) {
			NEXT.put(s.id, now + 2400);
			return;
		}
		if (now < next)
			return;
		RandomSource r = l.random;
		int h = Village.hour(l);
		Ev n = null;
		if (h >= 19 && h <= 23 && r.nextInt(5) == 0)
			n = drunk(l, s, now, false);
		if (n == null && h >= 17 && h < 20 && r.nextInt(70) == 0)
			n = circle(l, s, now);
		if (n == null && h >= 18 && h < 22 && r.nextInt(35) == 0)
			n = pass(l, s, now);
		if (n == null && (h >= 21 || h < 3) && r.nextInt(25) == 0)
			n = chort(l, s, now);
		if (n != null)
			ACTIVE.put(s.id, n);
	}

	/** /olenchik podiia … — запустити подію тут і зараз (для перевірки). */
	static String force(ServerPlayer sp, @Nullable Settlement s, String what) {
		if (s == null)
			return "§7Поруч нема селища.";
		ServerLevel l = sp.serverLevel();
		long now = l.getGameTime();
		Ev old = ACTIVE.get(s.id);
		if (old != null)
			end(l, s, old);
		if (what.equals("plitka")) {
			s.extra.remove("Plitka");
			Plitka.tick(l, s, SettlementData.get(l), true);
			return s.extra.getBoolean("Plitka") ? "§eПлітка стоїть на даху корчми. Поклич її в чаті." : "§7Не знайшов місця на даху корчми (або корчми нема).";
		}
		if (what.equals("opudalo"))
			return wakeAny(l, s) ? "§eОпудало ожило (дивись на городах — і не дивись на нього прямо)." : "§7Опудал поруч нема або всі вже ходять.";
		Ev n = switch (what) {
			case "pyanychka" -> drunk(l, s, now, true);
			case "vidma" -> pass(l, s, now);
			case "vidmy" -> circle(l, s, now);
			case "chort" -> chort(l, s, now);
			default -> null;
		};
		if (n == null)
			return "§7Не вийшло: " + switch (what) {
				case "pyanychka" -> "нема дорослого на вулиці.";
				case "chort" -> "не знайшов вікна, під яким стати.";
				default -> "подія невідома (pyanychka, vidma, vidmy, chort, opudalo).";
			};
		ACTIVE.put(s.id, n);
		return "§eПодія: " + what;
	}

	private static void step(ServerLevel l, Settlement s, Ev ev, long now) {
		switch (ev.type) {
			case DRUNK -> stepDrunk(l, s, ev, now);
			case PASS -> stepPass(l, s, ev, now);
			case CIRCLE -> stepCircle(l, s, ev, now);
			case CHORT -> stepChort(l, s, ev, now);
			default -> end(l, s, ev);
		}
	}

	private static void end(ServerLevel l, Settlement s, Ev ev) {
		ACTIVE.remove(s.id);
		NEXT.put(s.id, l.getGameTime() + COOLDOWN + l.random.nextInt(2400));
		for (UUID u : ev.guests)
			if (l.getEntity(u) instanceof MillGuestEntity g && g.isAlive())
				g.poof();
		if (ev.type == CIRCLE) {
			for (SettlerEntity e : settlers(l, s))
				e.replanNow();
			return;
		}
		List<UUID> who = new ArrayList<>(ev.helpers);
		if (ev.drunk != null)
			who.add(ev.drunk);
		for (UUID u : who)
			if (l.getEntity(u) instanceof SettlerEntity e)
				e.replanNow();
	}

	// ================================================================== план жителя (з SettlerEntity.plan)

	/** Підправити план: п'яничка лежить, сусіди біжать піднімати; під відьмами — до церкви. */
	@Nullable
	static SettlerEntity.Plan adjust(SettlerEntity e, @Nullable SettlerEntity.Plan p) {
		if (p == null || ACTIVE.isEmpty() || !(e.level() instanceof ServerLevel l) || e.settlementId() < 0)
			return p;
		Ev ev = ACTIVE.get(e.settlementId());
		if (ev == null || l.getGameTime() > ev.until)
			return p;
		if (ev.type == DRUNK) {
			if (e.getUUID().equals(ev.drunk)) {
				if (ev.phase <= 1 && ev.fall != null)
					return new SettlerEntity.Plan(ev.fall, SettlerEntity.DRUNK, 0.6F, Items.AIR, false, true);
				if (ev.stagger != null)
					return new SettlerEntity.Plan(ev.stagger, SettlerEntity.IDLE, 0.55F, Items.AIR, false, false);
				return p;
			}
			int i = ev.helpers.indexOf(e.getUUID());
			if (i >= 0 && i < ev.spots.size())
				return new SettlerEntity.Plan(ev.spots.get(i), ev.phase <= 1 ? SettlerEntity.GIVE : SettlerEntity.TALK, ev.phase == 0 ? 1.1F : 0.6F, Items.AIR, false, false);
			return p;
		}
		if (ev.type == CIRCLE && churchGoer(e, ev) && !p.sleep() && !e.isPassenger()) {
			Settlement s = e.settlement();
			Building ch = s == null ? null : s.building(ev.church);
			if (ch != null)
				return new SettlerEntity.Plan(Village.congregation(ch, s.culture, e.getUUID().hashCode()), SettlerEntity.PRAY, 1.35F, Items.AIR, false, false);
		}
		return p;
	}

	private static boolean churchGoer(SettlerEntity e, Ev ev) {
		return ev.church >= 0 && Math.floorMod(e.getUUID().hashCode(), 5) != 0;
	}

	// ================================================================== #26 п'яничка

	@Nullable
	private static Ev drunk(ServerLevel l, Settlement s, long now, boolean any) {
		SettlerEntity d = null;
		for (SettlerEntity e : settlers(l, s))
			if ((e.tipsy() || any) && !e.child() && awake(e) && e.onGround() && l.canSeeSky(e.blockPosition().above()) && e.activity() != SettlerEntity.DRUNK
					&& playerNear(l, e.blockPosition(), 48)) {
				d = e;
				break;
			}
		if (d == null)
			return null;
		Ev ev = new Ev(DRUNK, now, 2400);
		ev.drunk = d.getUUID();
		fall(l, ev, d, now);
		return ev;
	}

	private static void fall(ServerLevel l, Ev ev, SettlerEntity d, long now) {
		ev.fall = d.blockPosition();
		ev.phase = 0;
		ev.phaseAt = now;
		ev.stagger = null;
		ev.spots.clear();
		d.getNavigation().stop();
		d.replanNow();
		l.playSound(null, ev.fall, SoundEvents.WOOL_FALL, SoundSource.NEUTRAL, 1F, 0.6F);
		d.say(ev.falls == 0 ? pick(l, "Ой... земля чогось крутиться...", "Ик! Хто тут дорогу... перекопав?", "Тр-римайте мене, люди... ой!")
				: pick(l, "Ой... знову...", "Та хто ж це землю... хитає?", "Ик... я тільки приляжу..."));
	}

	private static void stepDrunk(ServerLevel l, Settlement s, Ev ev, long now) {
		SettlerEntity d = ev.drunk != null && l.getEntity(ev.drunk) instanceof SettlerEntity x && x.isAlive() ? x : null;
		if (d == null || ev.fall == null) {
			end(l, s, ev);
			return;
		}
		long t = now - ev.phaseAt;
		switch (ev.phase) {
			case 0 -> {
				if (ev.helpers.isEmpty() && t >= 60)
					helpers(l, s, ev, d);
				if (ev.spots.isEmpty() && !ev.helpers.isEmpty()) {
					for (int i = 0; i < ev.helpers.size(); i++) {
						BlockPos b = beside(l, ev.fall, ev.spots);
						ev.spots.add(b != null ? b : ev.fall);
					}
					for (UUID u : ev.helpers)
						if (l.getEntity(u) instanceof SettlerEntity h)
							h.replanNow();
				}
				boolean near = false;
				for (UUID u : ev.helpers)
					if (l.getEntity(u) instanceof SettlerEntity h && h.distanceToSqr(Vec3.atBottomCenterOf(ev.fall)) < 6.5)
						near = true;
				if (near || t > (ev.helpers.isEmpty() ? 400 : 600)) {
					ev.phase = 1;
					ev.phaseAt = now;
					boolean first = true;
					for (UUID u : ev.helpers)
						if (l.getEntity(u) instanceof SettlerEntity h) {
							h.getLookControl().setLookAt(d);
							if (first)
								h.say(pick(l, "Ану, гоп! Вставай, кумочку.", "Давай руку. Отак, потихеньку...", "Раз-два — і на ноги!"));
							first = false;
						}
				}
			}
			case 1 -> {
				if (t >= 60) {
					ev.phase = 2;
					ev.phaseAt = now;
					ev.stagger = stagger(l, s, d);
					d.replanNow();
					d.say(ev.helpers.isEmpty() ? pick(l, "Сам... сам устану... ик!", "Ніхто й не бачив... ик.")
							: pick(l, "Та я... я сам дійду... дякую, люди добрі!", "Ото добрі люди... ик... я вам чарку поставлю!"));
				}
			}
			default -> {
				boolean there = ev.stagger == null || d.blockPosition().distSqr(ev.stagger) < 3;
				if (t > 60 && (there || t > 240)) {
					if (ev.falls < 2 && l.random.nextInt(3) != 0) {
						ev.falls++;
						fall(l, ev, d, now);
						for (UUID u : ev.helpers)
							if (l.getEntity(u) instanceof SettlerEntity h) {
								h.say(pick(l, "Та тримайся ж ти!", "Ой, горе ти наше...", "Знову?! Ну ти й набрався..."));
								break;
							}
					} else {
						d.say(pick(l, "Додому... додому, Галю...", "Ик... вже йду, вже йду..."));
						for (UUID u : ev.helpers)
							if (l.getEntity(u) instanceof SettlerEntity h) {
								h.say(pick(l, "Іди вже, горе ти наше.", "Ну й набрався ж сьогодні..."));
								break;
							}
						end(l, s, ev);
					}
				}
			}
		}
	}

	private static void helpers(ServerLevel l, Settlement s, Ev ev, SettlerEntity d) {
		List<SettlerEntity> c = new ArrayList<>();
		for (SettlerEntity e : settlers(l, s))
			if (e != d && !e.child() && !e.tipsy() && awake(e) && !e.isWanderer() && e.distanceToSqr(d) < 24 * 24)
				c.add(e);
		c.sort(Comparator.comparingDouble(e -> e.distanceToSqr(d)));
		for (int i = 0; i < Math.min(2, c.size()); i++)
			ev.helpers.add(c.get(i).getUUID());
		if (!c.isEmpty())
			c.get(0).say(ev.falls == 0 ? pick(l, "Ой, лишенько, " + d.personName() + " упав!", "Куме, ти чого на землі?", "Гей, люди, поможіть підняти!")
					: pick(l, "Та він знову!", "Тримайте його, бо знову впаде!"));
	}

	/** Вільне місце поруч (не там, де вже хтось став). */
	@Nullable
	private static BlockPos beside(ServerLevel l, BlockPos c, List<BlockPos> taken) {
		for (Direction dir : Direction.Plane.HORIZONTAL)
			for (int dy = 1; dy >= -1; dy--) {
				BlockPos q = c.relative(dir).above(dy);
				if (!taken.contains(q) && free(l, q) && free(l, q.above()) && solid(l, q.below()))
					return q;
			}
		return null;
	}

	/** Куди п'яничка встигне дочвалати, поки знову не впаде: кілька кроків до хати. */
	@Nullable
	private static BlockPos stagger(ServerLevel l, Settlement s, SettlerEntity d) {
		Building hb = s.building(d.homeIndex());
		Vec3 to = hb != null ? Vec3.atBottomCenterOf(hb.door()) : Vec3.atBottomCenterOf(s.square());
		Vec3 dir = to.subtract(d.position()).multiply(1, 0, 1);
		if (dir.lengthSqr() < 4)
			return null;
		dir = dir.normalize().scale(4 + l.random.nextInt(3));
		BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(d.position().add(dir)));
		return Math.abs(p.getY() - d.getBlockY()) <= 2 ? p : null;
	}

	// ================================================================== #27 відьма пролітає

	@Nullable
	private static Ev pass(ServerLevel l, Settlement s, long now) {
		if (!playerNear(l, s.center, s.radius + 40))
			return null;
		double a = l.random.nextDouble() * Math.PI * 2, r = s.radius + 40;
		Vec3 c = Vec3.atBottomCenterOf(s.center);
		Vec3 from = c.add(Math.cos(a) * r, 0, Math.sin(a) * r), to = c.add(-Math.cos(a) * r, 0, -Math.sin(a) * r);
		List<Vec3> w = line(l, from, to, 3.5);
		MillGuestEntity g = guest(l, MillGuestEntity.BROOM, w.get(0), now + 2400);
		g.glideSpeed(0.34F);
		g.route(w.subList(1, w.size()), MillGuestEntity.FLY, null, true);
		Ev ev = new Ev(PASS, now, (long) (2 * r / 0.34) + 400);
		ev.guests.add(g.getUUID());
		return ev;
	}

	private static void stepPass(ServerLevel l, Settlement s, Ev ev, long now) {
		MillGuestEntity g = guestOf(l, ev, 0);
		if (g == null || g.arrived()) {
			end(l, s, ev);
			return;
		}
		witchFx(l, g, 3);
		for (SettlerEntity e : settlers(l, s))
			if (!ev.scared.contains(e.getUUID()) && awake(e) && e.distanceToSqr(g) < 36 * 36 && (e.hasLineOfSight(g) || l.canSeeSky(e.blockPosition().above()))) {
				ev.scared.add(e.getUUID());
				e.scare(500);
				if (l.random.nextInt(3) == 0)
					e.say(pick(l, "Відьма! Ховайтеся!", "Свят-свят-свят! На мітлі летить!", "Діти, до хати! Хутко!", "Тьху на тебе, нечиста сило!"));
			}
	}

	private static void witchFx(ServerLevel l, MillGuestEntity g, int laughEvery) {
		l.sendParticles(ParticleTypes.WITCH, g.getX(), g.getY() + 0.6, g.getZ(), 3, 0.4, 0.3, 0.4, 0);
		if (l.random.nextInt(laughEvery) == 0)
			l.playSound(null, g.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 2.5F, 0.85F + l.random.nextFloat() * 0.3F);
	}

	/** Політ над селом: невисоко над дахами, плавно набирає висоту перед хатою й опускається за нею. */
	private static List<Vec3> line(ServerLevel l, Vec3 a, Vec3 b, double over) {
		int n = Math.max(2, (int) (a.distanceTo(b) / 5));
		Vec3 d = b.subtract(a).normalize(), perp = new Vec3(-d.z, 0, d.x);
		double[] ys = new double[n + 1];
		for (int i = 0; i <= n; i++) {
			Vec3 p = a.lerp(b, i / (double) n);
			ys[i] = top(l, p.x, p.z, a.y) + over;
		}
		for (int i = 1; i <= n; i++)
			ys[i] = Math.max(ys[i], ys[i - 1] - 1.2);
		for (int i = n - 1; i >= 0; i--)
			ys[i] = Math.max(ys[i], ys[i + 1] - 1.2);
		List<Vec3> w = new ArrayList<>();
		for (int i = 0; i <= n; i++) {
			Vec3 p = a.lerp(b, i / (double) n);
			double side = Math.sin(i * 0.8) * 1.5;
			w.add(new Vec3(p.x + perp.x * side, ys[i] + Math.sin(i * 1.3) * 0.5, p.z + perp.z * side));
		}
		return w;
	}

	/** Найвищий блок (з деревами) навколо точки; незавантажене — як земля посеред села. */
	private static double top(ServerLevel l, double x, double z, double fallback) {
		int best = Integer.MIN_VALUE;
		for (int dx = -2; dx <= 2; dx += 2)
			for (int dz = -2; dz <= 2; dz += 2) {
				int bx = Mth.floor(x) + dx, bz = Mth.floor(z) + dz;
				if (l.hasChunk(bx >> 4, bz >> 4))
					best = Math.max(best, l.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz));
			}
		return best == Integer.MIN_VALUE ? fallback + 6 : best;
	}

	// ================================================================== #28 відьми кружляють над майданом

	@Nullable
	private static Ev circle(ServerLevel l, Settlement s, long now) {
		if (!playerNear(l, s.center, s.radius + 40))
			return null;
		RandomSource r = l.random;
		Vec3 c = Vec3.atBottomCenterOf(s.square());
		int k = 2 + r.nextInt(2), laps = 3, n = 16;
		Ev ev = new Ev(CIRCLE, now, 1500);
		ev.church = s.find(BuildingType.SHRINE);
		for (int j = 0; j < k; j++) {
			double rad = 10 + j * 3.5 + r.nextDouble() * 2, ph = j * Math.PI * 2 / k, dir = (j & 1) == 0 ? 1 : -1, base = c.y;
			for (int i = 0; i < n; i++) {
				double an = i * Math.PI * 2 / n;
				base = Math.max(base, top(l, c.x + Math.cos(an) * rad, c.z + Math.sin(an) * rad, c.y));
			}
			base += 3 + j * 1.5;
			List<Vec3> w = new ArrayList<>();
			for (int i = 0; i <= n * laps; i++) {
				double an = ph + dir * i * Math.PI * 2 / n;
				w.add(new Vec3(c.x + Math.cos(an) * rad, base + Math.sin(i * 0.7 + j) * 1.2, c.z + Math.sin(an) * rad));
			}
			double out = ph + dir * 0.6, in = ph - dir * 0.8, far = s.radius + 45;
			w.add(new Vec3(c.x + Math.cos(out) * far, base + 8, c.z + Math.sin(out) * far));
			MillGuestEntity g = guest(l, MillGuestEntity.BROOM, new Vec3(c.x + Math.cos(in) * far, base + 6, c.z + Math.sin(in) * far), now + 2400);
			g.glideSpeed(0.36F);
			g.route(w, MillGuestEntity.FLY, null, true);
			ev.guests.add(g.getUUID());
		}
		int said = 0;
		for (SettlerEntity e : settlers(l, s)) {
			if (churchGoer(e, ev))
				e.replanNow();
			else
				e.scare(1300);
			if (said < 3 && awake(e) && r.nextInt(3) == 0) {
				said++;
				e.say(ev.church >= 0 ? pick(r, "Відьми! До церкви, люди!", "Рятуйтеся! До церкви біжіть!", "Господи, рятуй! Відьми злетілися!")
						: pick(r, "Відьми! Ховайтеся по хатах!", "Зачиняйте двері, відьми летять!"));
			}
		}
		l.playSound(null, BlockPos.containing(c), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 4F, 0.8F);
		return ev;
	}

	private static void stepCircle(ServerLevel l, Settlement s, Ev ev, long now) {
		boolean any = false;
		for (int i = 0; i < ev.guests.size(); i++) {
			MillGuestEntity g = guestOf(l, ev, i);
			if (g == null)
				continue;
			if (g.arrived()) {
				g.poof();
				continue;
			}
			any = true;
			witchFx(l, g, 4);
			if (l.random.nextInt(6) == 0)
				l.playSound(null, g.blockPosition(), SoundEvents.WITCH_AMBIENT, SoundSource.HOSTILE, 2F, 1.2F);
		}
		if (!any && now - ev.start > 100) {
			for (SettlerEntity e : settlers(l, s))
				if (churchGoer(e, ev) && l.random.nextInt(6) == 0) {
					e.say(pick(l, "Ху... відлетіли, слава Богу.", "Можна виходити? Чи ще повернуться?", "Свят-свят... пронесло."));
					break;
				}
			end(l, s, ev);
		}
	}

	// ================================================================== #29 чорт у вікні

	@Nullable
	private static Ev chort(ServerLevel l, Settlement s, long now) {
		List<Integer> cand = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (!b.reserved() && b.w() > 0 && (b.type() == BuildingType.TAVERN || Village.isHouse(b.type()) && b.type() != BuildingType.PUSTKA) && playerNear(l, b.door(), 64))
				cand.add(i);
		}
		Collections.shuffle(cand, new java.util.Random(l.random.nextLong()));
		if (l.random.nextBoolean())
			cand.sort(Comparator.comparingInt(i -> s.building(i).type() == BuildingType.TAVERN ? 0 : 1));
		for (int bi : cand) {
			Building b = s.building(bi);
			BlockPos[] w = window(l, b);
			if (w == null)
				continue;
			BlockPos glass = w[0], o = w[1];
			Direction out = Direction.getNearest(o.getX() - glass.getX(), 0, o.getZ() - glass.getZ());
			Vec3 stand = new Vec3(o.getX() + 0.5 - out.getStepX() * 0.2, o.getY() - 1, o.getZ() + 0.5 - out.getStepZ() * 0.2);
			BlockPos st = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o.relative(out, 9).relative(out.getClockWise(), l.random.nextInt(7) - 3));
			if (playerNear(l, st, 14) || Math.abs(st.getY() - stand.y) > 4)
				continue;
			MillGuestEntity g = guest(l, MillGuestEntity.BLACK, Vec3.atBottomCenterOf(st), now + 2400);
			g.setSilent(true);
			g.route(List.of(stand), MillGuestEntity.IDLE, Vec3.atCenterOf(glass), false);
			Ev ev = new Ev(CHORT, now, 1600);
			ev.guests.add(g.getUUID());
			ev.glass = glass;
			ev.building = bi;
			return ev;
		}
		return null;
	}

	/** Вікно хати: скло в стіні, знадвору під ним — земля, на якій можна стати й зазирнути. {скло, знадвору, ноги}. */
	@Nullable
	private static BlockPos[] window(ServerLevel l, Building b) {
		BlockPos c1 = b.local(b.hx(), 1, b.hz()), c2 = b.local(b.hx() + b.w() - 1, 1, b.hz() + b.d() - 1);
		int x0 = Math.min(c1.getX(), c2.getX()), x1 = Math.max(c1.getX(), c2.getX()), z0 = Math.min(c1.getZ(), c2.getZ()), z1 = Math.max(c1.getZ(), c2.getZ());
		int y0 = c1.getY();
		List<BlockPos[]> found = new ArrayList<>();
		for (int y = y0; y <= y0 + 2; y++)
			for (int x = x0; x <= x1; x++)
				for (int z = z0; z <= z1; z++) {
					if (x != x0 && x != x1 && z != z0 && z != z1)
						continue;
					BlockPos g = new BlockPos(x, y, z);
					if (!l.isLoaded(g) || !glass(l.getBlockState(g)))
						continue;
					for (Direction d : Direction.Plane.HORIZONTAL) {
						BlockPos o = g.relative(d), in = g.relative(d.getOpposite());
						boolean oIn = o.getX() >= x0 && o.getX() <= x1 && o.getZ() >= z0 && o.getZ() <= z1;
						boolean iIn = in.getX() >= x0 && in.getX() <= x1 && in.getZ() >= z0 && in.getZ() <= z1;
						BlockPos feet = o.below();
						if (oIn || !iIn || !free(l, o) || !free(l, in) || !free(l, feet) || !solid(l, feet.below()))
							continue;
						found.add(new BlockPos[] {g, o, feet});
						break;
					}
				}
		return found.isEmpty() ? null : found.get(l.random.nextInt(found.size()));
	}

	private static boolean glass(BlockState st) {
		return st.getBlock() instanceof AbstractGlassBlock || st.getBlock() instanceof IronBarsBlock && !st.is(Blocks.IRON_BARS);
	}

	private static void stepChort(ServerLevel l, Settlement s, Ev ev, long now) {
		MillGuestEntity g = guestOf(l, ev, 0);
		if (g == null || ev.glass == null) {
			end(l, s, ev);
			return;
		}
		if (!g.arrived())
			return;
		if (ev.phase == 0) {
			ev.phase = 1;
			ev.phaseAt = now;
		}
		// гримаси: то шкіриться й трясеться від сміху, то завмирає й витріщається
		int k = (int) ((now - ev.phaseAt) / 20) % 5;
		g.setAct(k == 1 || k == 3 ? MillGuestEntity.LAUGH : MillGuestEntity.IDLE);
		Vec3 eye = g.getEyePosition();
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, g.getBoundingBox().inflate(10, 3, 10), x -> x.isAlive() && !x.ghost() && !x.corpse())) {
			if (!awake(e) || l.random.nextInt(3) != 0 || !looks(e, eye, 0.3, true) || !through(l, e, eye, ev.glass))
				continue;
			e.scare(300);
			e.say(pick(l, "Чорт! Чорт у вікні!", "Свят-свят-свят! Хто там у вікні?!", "Ой, мамо! Рогатий заглядає!", "Господи помилуй! Ти бачив?! Там морда!"));
			l.playSound(null, e.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.NEUTRAL, 0.6F, 0.8F);
			vanish(l, s, ev, g);
			return;
		}
		for (ServerPlayer sp : l.players()) {
			double d2 = sp.distanceToSqr(g);
			if (d2 > 40 * 40)
				continue;
			boolean clear = clear(l, sp, eye);
			// вийшов надвір подивитися — і нема нікого
			if (d2 < 7 * 7 || d2 < 16 * 16 && clear) {
				vanish(l, s, ev, g);
				return;
			}
			if (looks(sp, eye, 0.97, false) && (clear || through(l, sp, eye, ev.glass)) && ++ev.seen >= 3) {
				vanish(l, s, ev, g);
				return;
			}
		}
	}

	private static void vanish(ServerLevel l, Settlement s, Ev ev, MillGuestEntity g) {
		l.playSound(null, g.blockPosition(), SoundEvents.PIGLIN_AMBIENT, SoundSource.HOSTILE, 0.5F, 0.6F);
		g.poof();
		end(l, s, ev);
	}

	// ================================================================== #30 опудала на городах

	/** Городи, де може стояти опудало: індекси хат із городом, досить широким і глибоким. */
	private static List<Integer> gardens(Settlement s) {
		List<Integer> out = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (b.garden() && Village.isHouse(b.type()) && b.type() != BuildingType.PUSTKA && !b.reserved() && b.pw() >= 9 && b.pd() - 2 - (b.hz() + b.d() + 2) >= 2)
				out.add(i);
		}
		return out;
	}

	/** Чи на цьому городі від початку стоїть опудало (не на кожному — десь на третині). */
	private static boolean slot(Building b, int bi) {
		return Math.floorMod(Long.hashCode(b.seed()) * 31 + bi, 3) == 0;
	}

	/** Де стоїть опудало: на правій грядці, посередині городу. */
	private static BlockPos spot(Building b) {
		int z0 = b.hz() + b.d() + 2, z1 = b.pd() - 2, mid = (z0 + z1) / 2;
		return b.local(b.pw() / 2 + 3, 1, mid - 1);
	}

	private static Vec3 street(Building b) {
		return Vec3.atCenterOf(b.local(b.pw() / 2 + 3, 1, 0));
	}

	private static void scarecrows(ServerLevel l, Settlement s, SettlementData data) {
		if (!s.culture.ukrainian && s.culture != Culture.HUTSUL)
			return;
		List<Integer> gardens = gardens(s);
		if (gardens.isEmpty())
			return;
		List<MillGuestEntity> all = crows(l, s);
		Set<Integer> done = new HashSet<>();
		for (int v : s.extra.getIntArray("ScSlots"))
			done.add(v);
		boolean dirty = false;
		for (int bi : gardens) {
			Building b = s.building(bi);
			BlockPos at = spot(b);
			if (done.contains(bi) || !slot(b, bi) || !l.isLoaded(at)
					|| !l.getBlockState(at.below()).is(Blocks.FARMLAND) || playerNear(l, at, 16)
					|| all.stream().anyMatch(g -> g.getPersistentData().getInt("ScAt") == bi))
				continue;
			if (plantScarecrow(l, b)) {
				done.add(bi);
				dirty = true;
			}
		}
		if (dirty) {
			s.extra.putIntArray("ScSlots", done.stream().mapToInt(Integer::intValue).toArray());
			data.setDirty();
		}
		int h = Village.hour(l);
		if ((h >= 20 || h < 5) && l.random.nextInt(75) == 0)
			wakeBlock(l, s, gardens, all, false);
	}

	private static boolean plantScarecrow(ServerLevel level, Building plot) {
		BlockPos at = spot(plot);
		if (!level.isLoaded(at) || !free(level, at) || !free(level, at.above()))
			return false;
		return level.setBlockAndUpdate(at, SettlementContent.scarecrow.defaultBlockState()
				.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, plot.facing()));
	}

	private static boolean wakeBlock(ServerLevel level, Settlement s, List<Integer> gardens, List<MillGuestEntity> all, boolean forced) {
		for (int bi : gardens) {
			Building plot = s.building(bi);
			BlockPos at = spot(plot);
			if (!level.isLoaded(at) || !level.getBlockState(at).is(SettlementContent.scarecrow) || exit(level, plot) == null)
				continue;
			Vec3 face = Vec3.atCenterOf(at.above());
			if (!forced && level.players().stream().anyMatch(player -> !player.isSpectator()
					&& at.closerToCenterThan(player.position(), 24) && looks(player, face, .7, false) && through(level, player, face, at)))
				continue;
			BlockState post = level.getBlockState(at);
			float yaw = post.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING).toYRot();
			level.removeBlock(at, false);
			MillGuestEntity g = guest(level, MillGuestEntity.SCARECROW, Vec3.atBottomCenterOf(at), 0);
			g.moveTo(g.getX(), g.getY(), g.getZ(), yaw, 0);
			g.setYBodyRot(yaw);
			g.setYHeadRot(yaw);
			CompoundTag tag = g.getPersistentData();
			tag.putInt("ScSet", s.id + 1);
			tag.putInt("ScSlot", bi);
			tag.putInt("ScAt", bi);
			tag.putInt("ScIn", bi);
			if (wake(level, s, g, gardens, all))
				return true;
			g.discard();
			level.setBlockAndUpdate(at, post);
		}
		return false;
	}

	private static List<MillGuestEntity> crows(ServerLevel l, Settlement s) {
		return new ArrayList<>(l.getEntitiesOfClass(MillGuestEntity.class, new AABB(s.center).inflate(s.radius + 40, 40, s.radius + 40),
				g -> g.isAlive() && g.getPersistentData().getInt("ScSet") == s.id + 1));
	}

	private static boolean wakeAny(ServerLevel l, Settlement s) {
		return wakeBlock(l, s, gardens(s), crows(l, s), true);
	}

	private static boolean wake(ServerLevel l, Settlement s, MillGuestEntity g, List<Integer> gardens, List<MillGuestEntity> all) {
		CompoundTag t = g.getPersistentData();
		int at = t.getInt("ScAt");
		Building home = s.building(at);
		if (home == null)
			return false;
		Vec3[] ex = exit(l, home);
		if (ex == null)
			return false;
		Set<Integer> busy = new HashSet<>();
		for (MillGuestEntity o : all) {
			busy.add(o.getPersistentData().getInt("ScAt"));
			if (o.getPersistentData().getBoolean("ScAwake"))
				busy.add(o.getPersistentData().getInt("ScTo"));
		}
		List<Integer> free = new ArrayList<>();
		for (int bi : gardens) {
			Building plot = s.building(bi);
			if (!busy.contains(bi) && plot != null && l.isLoaded(spot(plot)) && free(l, spot(plot))
					&& free(l, spot(plot).above()) && exit(l, plot) != null)
				free.add(bi);
		}
		RandomSource r = l.random;
		int to = at;
		if (!free.isEmpty() && r.nextInt(3) != 0) {
			// не далі за кілька дворів
			free.sort(Comparator.comparingDouble(bi -> s.building(bi).door().distSqr(home.door())));
			to = free.get(r.nextInt(Math.min(3, free.size())));
		} else {
			// погуляти за тином і вернутися
			Vec3 d = ex[2].subtract(ex[0]).multiply(1, 0, 1).normalize();
			Vec3 p = ex[2].add(d.scale(5 + r.nextInt(5))).add(-d.z * (r.nextInt(7) - 3), 0, d.x * (r.nextInt(7) - 3));
			BlockPos gp = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, BlockPos.containing(p));
			if (Math.abs(gp.getY() - ex[2].y) <= 3)
				t.putLong("ScDetour", gp.asLong());
		}
		t.putBoolean("ScAwake", true);
		t.putBoolean("ScRush", false);
		t.putInt("ScTo", to);
		t.putInt("ScIn", at);
		t.putInt("ScLegs", 0);
		t.putLong("ScSince", l.getGameTime());
		g.pace(1F);
		g.setAct(MillGuestEntity.IDLE);
		g.route(List.of(), MillGuestEntity.IDLE, null, false);
		l.playSound(null, g.blockPosition(), SoundEvents.GRASS_BREAK, SoundSource.NEUTRAL, 0.8F, 0.6F);
		return true;
	}

	/**
	 * Вихід із городу через тин: {на городі, над тином, знадвору}. Спершу задній тин, далі бічні; знадвору має бути
	 * рівна земля (не чужий тин, не вода, не дах).
	 */
	@Nullable
	private static Vec3[] exit(ServerLevel l, Building b) {
		int pw = b.pw(), pd = b.pd(), mid = (b.hz() + b.d() + 2 + pd - 2) / 2;
		int[][] c = {{pw / 2, pd - 2, pw / 2, pd - 1, pw / 2, pd}, {1, mid + 1, 0, mid + 1, -1, mid + 1}, {pw - 2, mid + 1, pw - 1, mid + 1, pw, mid + 1}};
		for (int[] e : c) {
			BlockPos a = b.local(e[0], 1, e[1]), f = b.local(e[2], 1, e[3]), o = b.local(e[4], 1, e[5]);
			if (!l.isLoaded(o) || !free(l, a) || !free(l, a.above()))
				continue;
			BlockPos og = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o);
			if (Math.abs(og.getY() - a.getY()) > 2)
				continue;
			BlockState under = l.getBlockState(og.below());
			if (under.getBlock() instanceof FenceBlock || under.getBlock() instanceof WallBlock || under.getBlock() instanceof FenceGateBlock || !l.getFluidState(og.below()).isEmpty()
					|| !free(l, og) || !free(l, og.above()))
				continue;
			return new Vec3[] {Vec3.atBottomCenterOf(a), Vec3.atBottomCenterOf(f), Vec3.atBottomCenterOf(og)};
		}
		return null;
	}

	/** Кожен тік опудала, що ходить (з MillGuestEntity.tick): куди далі, чи не помітили. */
	private static void scarecrowTick(MillGuestEntity g, ServerLevel l, CompoundTag t) {
		if (g.tickCount % 5 != 0)
			return;
		Settlement s = SettlementData.get(l).byId(t.getInt("ScSet") - 1);
		if (s == null) {
			g.poof();
			return;
		}
		int hour = Village.hour(l);
		if (!t.getBoolean("ScAwake") || hour >= 5 && hour < 20 && !t.getBoolean("ScHop")) {
			Building home = s.building(t.getInt("ScAt"));
			if (home != null && plantScarecrow(l, home))
				g.discard();
			return;
		}
		// помітили — кидається назад на своє місце
		if (!t.getBoolean("ScRush") && g.tickCount % 20 == 0) {
			if (watcher(l, g, 16, 0.85) != null)
				rush(g, t);
			else
				for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, g.getBoundingBox().inflate(10, 3, 10), x -> x.isAlive() && !x.ghost() && !x.corpse()))
					if (awake(e) && l.random.nextInt(4) == 0 && e.hasLineOfSight(g)) {
						e.scare(300);
						e.say(pick(l, "Ой, мамо! Опудало ходить!", "Господи, опудало з городу втекло!", "Ти бачив?! Воно ворухнулося!"));
						rush(g, t);
						break;
					}
		}
		// заблукало надовго — коли ніхто не бачить, опиняється вдома
		if (l.getGameTime() - t.getLong("ScSince") > 6000 && !t.getBoolean("ScHop") && watcher(l, g, 32, -1) == null) {
			Building hb = s.building(t.getInt("ScAt"));
			if (hb != null) {
				Vec3 sp = Vec3.atBottomCenterOf(spot(hb));
				g.moveTo(sp.x, sp.y, sp.z, g.getYRot(), 0);
			}
			settle(g, t, t.getInt("ScAt"));
			return;
		}
		if (!g.arrived())
			return;
		if (t.getBoolean("ScHop")) {
			t.putBoolean("ScHop", false);
			g.land();
			t.putInt("ScIn", t.getInt("ScHopTo"));
		}
		int legs = t.getInt("ScLegs") + 1;
		t.putInt("ScLegs", legs);
		int in = t.getInt("ScIn"), to = t.getInt("ScTo");
		Building tb = s.building(to);
		if (tb == null || legs > 40) {
			t.putLong("ScSince", 0);
			return;
		}
		if (in == to && !t.contains("ScDetour")) {
			Vec3 sp = Vec3.atBottomCenterOf(spot(tb));
			if (flat(g.position(), sp) < 1.0)
				settle(g, t, to);
			else
				g.route(List.of(sp), MillGuestEntity.POST, street(tb), false);
			return;
		}
		if (in >= 0) {
			Building ib = s.building(in);
			Vec3[] ex = ib == null ? null : exit(l, ib);
			if (ex == null) {
				t.putInt("ScTo", in);
				return;
			}
			if (flat(g.position(), ex[0]) < 1.0)
				hop(g, t, ex[0], ex[1], ex[2], -1);
			else
				g.route(List.of(ex[0]), MillGuestEntity.IDLE, null, false);
			return;
		}
		if (t.contains("ScDetour")) {
			Vec3 d = Vec3.atBottomCenterOf(BlockPos.of(t.getLong("ScDetour")));
			if (flat(g.position(), d) < 1.5)
				t.remove("ScDetour");
			else {
				g.route(List.of(d), MillGuestEntity.IDLE, null, false);
				return;
			}
		}
		Vec3[] ex = exit(l, tb);
		if (ex == null) {
			// туди вже не перелізти — назад додому
			t.putInt("ScTo", t.getInt("ScAt"));
			return;
		}
		if (flat(g.position(), ex[2]) < 1.0)
			hop(g, t, ex[2], ex[1], ex[0], to);
		else
			g.route(List.of(ex[2]), MillGuestEntity.IDLE, null, false);
	}

	private static double flat(Vec3 a, Vec3 b) {
		double dx = a.x - b.x, dz = a.z - b.z;
		return Math.sqrt(dx * dx + dz * dz);
	}

	/** Стрибок через тин: присів — злетів над тином — гуп по той бік. */
	private static void hop(MillGuestEntity g, CompoundTag t, Vec3 from, Vec3 over, Vec3 to, int landIn) {
		double top = Math.max(from.y, to.y) + 1.9;
		Vec3 a = from.lerp(over, 0.55), b = over.lerp(to, 0.45);
		g.glideSpeed(t.getBoolean("ScRush") ? 0.3F : 0.2F);
		g.route(List.of(new Vec3(a.x, from.y + 1.2, a.z), new Vec3(over.x, top, over.z), new Vec3(b.x, to.y + 1.2, b.z), to), MillGuestEntity.IDLE, null, true);
		t.putBoolean("ScHop", true);
		t.putInt("ScHopTo", landIn);
		g.level().playSound(null, g.blockPosition(), SoundEvents.GRASS_STEP, SoundSource.NEUTRAL, 0.8F, 0.7F);
	}

	private static void rush(MillGuestEntity g, CompoundTag t) {
		t.putBoolean("ScRush", true);
		t.putInt("ScTo", t.getInt("ScAt"));
		t.remove("ScDetour");
		t.putInt("ScLegs", 0);
		g.pace(1.9F);
		if (!t.getBoolean("ScHop"))
			g.route(List.of(), MillGuestEntity.IDLE, null, false);
		g.level().playSound(null, g.blockPosition(), SoundEvents.CROP_BREAK, SoundSource.NEUTRAL, 1F, 1.4F);
	}

	private static void settle(MillGuestEntity g, CompoundTag t, int at) {
		if (g.level() instanceof ServerLevel level) {
			Settlement s = SettlementData.get(level).byId(t.getInt("ScSet") - 1);
			Building plot = s == null ? null : s.building(at);
			if (plot != null && plantScarecrow(level, plot)) {
				g.discard();
				return;
			}
		}
		t.putBoolean("ScAwake", false);
		t.putBoolean("ScRush", false);
		t.putBoolean("ScHop", false);
		t.putInt("ScAt", at);
		t.putInt("ScIn", at);
		t.remove("ScDetour");
		t.putInt("ScLegs", 0);
		g.land();
		g.pace(1F);
		g.getNavigation().stop();
		g.setAct(MillGuestEntity.POST);
	}

	// ================================================================== гості-нечисть (виклики з MillGuestEntity)

	static void guestTick(MillGuestEntity g, ServerLevel l) {
		CompoundTag t = g.getPersistentData();
		if (t.contains("ScSet")) {
			scarecrowTick(g, l, t);
			return;
		}
		if (t.contains("EvUntil") && l.getGameTime() > t.getLong("EvUntil") || g.tickCount % 40 == 0 && !owned(g)) {
			g.poof();
		}
	}

	private static boolean owned(MillGuestEntity g) {
		for (Ev ev : ACTIVE.values())
			if (ev.guests.contains(g.getUUID()))
				return true;
		return false;
	}

	/** Розмова з гостем події. true — відповів сам. */
	static boolean talk(MillGuestEntity g, ServerPlayer sp) {
		CompoundTag t = g.getPersistentData();
		ServerLevel l = sp.serverLevel();
		String line;
		if (t.contains("ScSet")) {
			if (!t.getBoolean("ScAwake"))
				line = l.random.nextInt(3) == 0 ? "...Не подобається мені тут..." : "(Опудало стоїть нерухомо. Тільки солома шелестить.)";
			else {
				line = pick(l, "Не подобається мені тут.", "Ворони тут нахабні, а капуста кисла. Піду до сусідів.", "Тс-с! Я на хвилинку. Не кажи господареві.",
						"Ну чого витріщився? Опудала не бачив?");
				rush(g, t);
			}
		} else if (g.kind() == MillGuestEntity.BLACK) {
			line = "Ге-ге-ге...";
			g.poof();
		} else
			line = "Хі-хі-хі-хі!";
		String nm = Component.translatable("entity.mythology_olenchik.mill_guest." + g.kind()).getString();
		sp.displayClientMessage(Component.literal("§5" + nm + "§7: §f" + line), true);
		return true;
	}

	/** Гравець ударив: опудало кидається на місце, чорт щезає. */
	static void hit(MillGuestEntity g) {
		CompoundTag t = g.getPersistentData();
		if (t.contains("ScSet")) {
			if (t.getBoolean("ScAwake") && !t.getBoolean("ScRush"))
				rush(g, t);
		} else if (g.kind() == MillGuestEntity.BLACK)
			g.poof();
	}

	// ================================================================== спільне

	private static MillGuestEntity guest(ServerLevel l, int kind, Vec3 at, long until) {
		MillGuestEntity g = new MillGuestEntity(SettlementContent.millGuest, l);
		g.setKind(kind);
		g.moveTo(at.x, at.y, at.z, 0, 0);
		g.getPersistentData().putBoolean(TAG, true);
		if (until > 0)
			g.getPersistentData().putLong("EvUntil", until);
		l.addFreshEntity(g);
		return g;
	}

	@Nullable
	private static MillGuestEntity guestOf(ServerLevel l, Ev ev, int i) {
		return i < ev.guests.size() && l.getEntity(ev.guests.get(i)) instanceof MillGuestEntity g && g.isAlive() ? g : null;
	}

	static List<SettlerEntity> settlers(ServerLevel l, Settlement s) {
		return l.getEntitiesOfClass(SettlerEntity.class, new AABB(s.center).inflate(s.radius + 24, 40, s.radius + 24),
				e -> e.settlementId() == s.id && e.isAlive() && !e.ghost() && !e.corpse());
	}

	private static boolean awake(SettlerEntity e) {
		return !e.isSleeping() && e.getPose() != Pose.SLEEPING && !e.isPassenger();
	}

	private static boolean playerNear(ServerLevel l, BlockPos p, double r) {
		return l.getNearestPlayer(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r, false) != null;
	}

	/** Гравець, що дивиться на гостя (cos — наскільки прямо; -1 — аби бачив). */
	@Nullable
	private static ServerPlayer watcher(ServerLevel l, MillGuestEntity g, double r, double cos) {
		for (ServerPlayer sp : l.players())
			if (!sp.isSpectator() && sp.distanceToSqr(g) < r * r && sp.hasLineOfSight(g) && (cos < -0.5 || looks(sp, g.getEyePosition(), cos, false)))
				return sp;
		return null;
	}

	private static boolean looks(LivingEntity v, Vec3 target, double cos, boolean flat) {
		Vec3 look = v.getViewVector(1F), d = target.subtract(v.getEyePosition());
		if (flat) {
			look = new Vec3(look.x, 0, look.z);
			d = new Vec3(d.x, 0, d.z);
		}
		if (look.lengthSqr() < 1e-6 || d.lengthSqr() < 1e-6)
			return false;
		return look.normalize().dot(d.normalize()) > cos;
	}

	/** Видно крізь це вікно: між очима й ціллю — лише це скло. */
	private static boolean through(ServerLevel l, LivingEntity v, Vec3 target, BlockPos glass) {
		BlockHitResult h = l.clip(new ClipContext(v.getEyePosition(), target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, v));
		return h.getType() == HitResult.Type.MISS || h.getBlockPos().equals(glass);
	}

	private static boolean clear(ServerLevel l, LivingEntity v, Vec3 target) {
		return l.clip(new ClipContext(v.getEyePosition(), target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, v)).getType() == HitResult.Type.MISS;
	}

	private static boolean free(ServerLevel l, BlockPos p) {
		return l.getBlockState(p).getCollisionShape(l, p).isEmpty() && l.getFluidState(p).isEmpty();
	}

	private static boolean solid(ServerLevel l, BlockPos p) {
		return !l.getBlockState(p).getCollisionShape(l, p).isEmpty();
	}

	private static String pick(ServerLevel l, String... v) {
		return v[l.random.nextInt(v.length)];
	}

	private static String pick(RandomSource r, String... v) {
		return v[r.nextInt(v.length)];
	}
}
