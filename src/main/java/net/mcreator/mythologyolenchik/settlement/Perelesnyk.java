package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractGlassBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * «Вогняний гість». До вдови щоночі опівночі прилітає перелесник: вогняна куля з-за лісу, кружляє над дахом і пірнає
 * в комин — а в хаті біля печі вже сидить «чоловік». Вдова встає, світить світло, і крізь вікно видно, як вони
 * розмовляють. Перед світанком він вилітає комином геть. Вдова сохне.
 *
 * Гравець збирає докази (що бачили сусіди, побачити самому, могила ціла, порада знахарки — обов'язково), а тоді
 * говорить із вдовою: прямо («то перелесник!» — без доказів образиться), щиро (треба знахарку й ще два докази) або
 * «живи, як знаєш» (тоді вона зляже й може згаснути, хоча врятувати її ще можна). Згодилась — священник посвячує мак,
 * ним обсипають поріг, вікна й піч, і до світанку стережуть: змій б'ється то в одне, то в друге, мак вигоряє — треба
 * підсипати. Встояли — змій із зойком злітає й гасне.
 *
 * Стадії: 0 — розслідування й розмова з вдовою; 1 — вдова згодна, обряд; SOLVED.
 */
final class Perelesnyk {
	private Perelesnyk() {
	}

	static final int FIRST = 210, ABOUT = 210, BLUNT = 211, GENTLE = 212, LEAVE = 213, HERB = 214, BLESS = 215, PACT = 216, SAW = 217;
	private static final int ASK_ABOUT = 1, ASK_SAW = 2;
	static final int E_NEIGH = 1, E_SEEN = 2, E_GRAVE = 4, E_HERB = 8;
	private static final int FLY = 0, INSIDE = 1, GONE = 2, SIEGE = 3;
	private static final int FULL = 4;
	private static final String[] WARD = {"поріг", "вікно", "піч"};

	private static final class Visit {
		final int sid;
		UUID fire, husband;
		int phase, attack = -1, burst, rest = 4, line, last = -1;
		BlockPos stove, chimney, husbandAt, widowAt, peek;
		Vec3 edge;
		long siegeEnd, since;
		final List<UUID> watchers = new ArrayList<>();
		final Map<UUID, Long> watchSince = new HashMap<>();

		Visit(int sid) {
			this.sid = sid;
		}
	}

	private static final Map<Integer, Visit> VISITS = new HashMap<>();

	static CompoundTag pe(Settlement s) {
		if (!s.extra.contains("Pe", Tag.TAG_COMPOUND))
			s.extra.put("Pe", new CompoundTag());
		return s.extra.getCompound("Pe");
	}

	static void reset(ServerLevel l, Settlement s) {
		end(l, s.id);
		s.extra.remove("Pe");
	}

	private static void end(ServerLevel l, int sid) {
		Visit v = VISITS.remove(sid);
		if (v == null)
			return;
		if (v.fire != null && l.getEntity(v.fire) instanceof PerelesnykEntity f)
			f.discard();
		if (v.husband != null && l.getEntity(v.husband) instanceof SettlerEntity h)
			vanish(l, h);
		for (UUID u : v.watchers)
			if (l.getEntity(u) instanceof SettlerEntity w)
				w.replanNow();
	}

	// ------------------------------------------------------------------ самотня вдова (Growth)

	/** Чи заселити цю хату самотньою вдовою: у селі з «вогняним гостем» — першу ж, деінде — зрідка. */
	static boolean loneWidowHere(Settlement s, RandomSource r) {
		if (s.mystery == Mystery.PERELESNYK && !pe(s).hasUUID("W"))
			return true;
		// одна самотня вдова на село — нечасто, але й не дивина
		return s.extra.getList("LoneW", Tag.TAG_COMPOUND).isEmpty() && r.nextInt(5) == 0;
	}

	static void markLone(Settlement s, int home, @Nullable UUID w, String husband) {
		if (w == null)
			return;
		CompoundTag t = new CompoundTag();
		t.putInt("H", home);
		t.putUUID("U", w);
		t.putString("N", husband);
		ListTag lst = s.extra.getList("LoneW", Tag.TAG_COMPOUND);
		lst.add(t);
		s.extra.put("LoneW", lst);
		CompoundTag p = pe(s);
		if (s.mystery == Mystery.PERELESNYK && !p.hasUUID("W"))
			widow(p, home, w, husband, null);
	}

	private static void widow(CompoundTag p, int home, UUID w, String husband, @Nullable BlockPos grave) {
		p.putUUID("W", w);
		p.putInt("WH", home);
		p.putString("HN", husband);
		p.putInt("HV", Math.floorMod(husband.hashCode(), SettlerEntity.FACE_VARIANTS));
		if (grave != null)
			p.putLong("G", grave.asLong());
	}

	// ------------------------------------------------------------------ хто вдова

	static void locate(ServerLevel l, Settlement s) {
		CompoundTag p = pe(s);
		RandomSource r = RandomSource.create(s.seed ^ 0x9E7EL);
		Resident cur = p.hasUUID("W") ? s.resident(p.getUUID("W")) : null;
		if (cur == null || cur.dead) {
			p.remove("W");
			// 1) самотня вдова, заселена окремо
			for (Tag t0 : s.extra.getList("LoneW", Tag.TAG_COMPOUND)) {
				CompoundTag t = (CompoundTag) t0;
				Resident x = s.resident(t.getUUID("U"));
				if (x != null && !x.dead) {
					widow(p, x.home, x.uuid, t.getString("N"), null);
					break;
				}
			}
			// 2) справжня вдова: у хаті помер чоловік
			outer:
			if (!p.hasUUID("W"))
				for (Resident x : s.residents)
					if (!x.dead && x.female && !x.child)
						for (Resident y : s.residents)
							if (y.dead && !y.female && !y.child && y.home == x.home) {
								widow(p, x.home, x.uuid, y.name, y.buried ? y.grave : null);
								break outer;
							}
			// 3) жінка, з якою в хаті не живе жоден чоловік
			if (!p.hasUUID("W")) {
				List<Resident> c = new ArrayList<>();
				for (Resident x : s.residents) {
					if (x.dead || !x.female || x.child)
						continue;
					boolean man = false;
					for (Resident y : s.residents)
						if (!y.dead && !y.female && !y.child && y.home == x.home)
							man = true;
					if (!man)
						c.add(x);
				}
				if (!c.isEmpty()) {
					Resident x = c.get(r.nextInt(c.size()));
					widow(p, x.home, x.uuid, PeopleNames.full(s.culture, PeopleNames.first(s.culture, false, r), Ancestors.surname(s, x.home, r), false), null);
				}
			}
			if (!p.hasUUID("W")) {
				if (s.populated.isEmpty())
					return;
				s.mystery = Mystery.TREASURE;
				return;
			}
		}
		Building b = s.building(p.getInt("WH"));
		if (b == null) {
			s.mystery = Mystery.TREASURE;
			return;
		}
		s.mysteryPos = Village.inside(b, s.culture);
	}

	/** Могила чоловіка: справжня, а як нема — давній хрест «переписуємо» на нього (табличка — свіжа). */
	private static void grave(ServerLevel l, Settlement s, CompoundTag p) {
		List<Ancestors.Anc> anc = Ancestors.list(s);
		if (anc.isEmpty())
			return;
		int pick = -1;
		for (int i = 0; i < anc.size(); i++)
			if (anc.get(i).home() == p.getInt("WH"))
				pick = i;
		if (pick < 0)
			pick = l.random.nextInt(anc.size());
		BlockPos cross = anc.get(pick).pos();
		if (!l.isLoaded(cross))
			return;
		CompoundTag t = (CompoundTag) s.extra.getList("Anc", Tag.TAG_COMPOUND).get(pick);
		t.putString("N", p.getString("HN"));
		t.putInt("H", p.getInt("WH"));
		t.putBoolean("F", false);
		for (Direction d : Direction.Plane.HORIZONTAL)
			if (l.getBlockEntity(cross.relative(d)) instanceof SignBlockEntity) {
				Ancestors.sign(l, cross.relative(d), Ancestors.toward(cross, s.center), p.getString("HN"), false, 1 + l.random.nextInt(3));
				break;
			}
		p.putLong("G", cross.asLong());
	}

	// ------------------------------------------------------------------ щосекундний тік

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		CompoundTag p = pe(s);
		Resident w = p.hasUUID("W") ? s.resident(p.getUUID("W")) : null;
		if (w == null || w.dead) {
			if (w != null)
				died(l, s, w);
			else
				s.mysteryPos = null;
			return;
		}
		Building b = s.building(p.getInt("WH"));
		if (b == null)
			return;
		long sec = l.getGameTime() / 20;
		if (!p.contains("G") && sec % 30 == 0)
			grave(l, s, p);
		evidence(l, s, p);
		leaveBranch(l, s, data, p, w);
		if (w.dead)
			return;
		Visit v = VISITS.get(s.id);
		int h = Village.hour(l), m = Omens.minute(l);
		if (v == null) {
			boolean window = h == 23 && m >= 30 || h < 2;
			long night = Omens.night(l);
			if (window && p.getLong("Came") != night + 1)
				start(l, s, data, p, b, w, night);
			return;
		}
		run(l, s, data, p, b, v, w);
	}

	/** Гравець, що знає таємницю, — біля могили: вона ціла. */
	private static void evidence(ServerLevel l, Settlement s, CompoundTag p) {
		if (!p.contains("G") || (p.getInt("Ev") & E_GRAVE) != 0 || Mystery.solved(s))
			return;
		BlockPos g = BlockPos.of(p.getLong("G"));
		for (ServerPlayer sp : l.players())
			if (s.mysteryKnown.contains(sp.getUUID()) && sp.blockPosition().closerThan(g, 3.5)) {
				add(p, E_GRAVE);
				sp.displayClientMessage(Component.literal("§7Могила " + p.getString("HN") + " ціла: земля злежана, трава непорушна. Він лежить, де лежав, — отже, ночами приходить не він."), false);
				VillageNet.syncJournal(sp);
				return;
			}
	}

	private static void add(CompoundTag p, int e) {
		p.putInt("Ev", p.getInt("Ev") | e);
	}

	/** Після відмови вдова слабне, поки гравець не запропонує допомогу. */
	private static void leaveBranch(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Resident w) {
		if (!p.getBoolean("Leave") || Mystery.solved(s))
			return;
		long day = Village.day(l);
		if (p.getLong("LChk") == day + 1)
			return;
		p.putLong("LChk", day + 1);
		long days = day - p.getLong("LeaveDay");
		if (days < 2)
			return;
		if (!p.getBoolean("LSick")) {
			p.putBoolean("LSick", true);
			Growth.announce(l, s, "§7Вдова " + w.name + " з " + s.kindOf() + " " + s.name + " змарніла й рідше виходить до людей. Сусіди знову чули голос із її хати.");
		}
		data.changed();
	}

	// ------------------------------------------------------------------ приліт

	private static void start(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Building b, Resident w, long night) {
		if (!(l.getEntity(w.uuid) instanceof SettlerEntity we) || !we.blockPosition().closerThan(b.door(), 24))
			return;
		BlockPos door = b.door();
		if (l.getNearestPlayer(door.getX(), door.getY(), door.getZ(), 96, false) == null || !l.isPositionEntityTicking(door))
			return;
		Visit v = new Visit(s.id);
		BlockPos chim = Lights.chimney(l, s, p.getInt("WH"));
		BoundingBox box = b.box();
		v.chimney = chim != null ? chim : new BlockPos((box.minX() + box.maxX()) / 2, box.maxY() + 1, (box.minZ() + box.maxZ()) / 2);
		v.stove = stove(l, s, b);
		v.husbandAt = front(l, s, b, v.stove, null);
		v.widowAt = front(l, s, b, v.husbandAt, v.stove);
		v.peek = peek(l, s, b);
		v.edge = edge(l, s, b);
		v.since = l.getGameTime();
		boolean siege = s.mysteryStage == 1 && p.getLong("Warded") == night + 1 && warded(p);
		if (!siege && s.mysteryStage == 1 && anyWard(p)) {
			// обсипали не цієї ночі — мак розвіявся
			for (Tag t : p.getList("Wd", Tag.TAG_COMPOUND))
				((CompoundTag) t).putInt("S", 0);
			tell(l, s, door, 64, "§8Мак, що ти сипав, розвіявся. Обсипати треба тієї ж ночі, увечері.");
		}
		PerelesnykEntity f = SettlementContent.perelesnyk.create(l);
		if (f == null)
			return;
		f.moveTo(v.edge.x, v.edge.y, v.edge.z, 0, 0);
		f.bind(s.id);
		Vec3 top = Vec3.atCenterOf(v.chimney);
		f.arrive(top.add(0, 2.5, 0), top.add(0, 0.2, 0), Vec3.atCenterOf(v.husbandAt), siege);
		if (!l.addFreshEntity(f))
			return;
		v.fire = f.getUUID();
		v.phase = siege ? SIEGE : FLY;
		if (siege) {
			v.siegeEnd = l.getGameTime() + 3600;
			tell(l, s, door, 64, "§6З-за лісу летить вогняна куля... Стережи обсипане до світанку — де загориться, підсипай маку!");
		}
		VISITS.put(s.id, v);
		p.putLong("Came", night + 1);
		data.changed();
	}

	/** Перелесник пройшов комином до печі: біля неї — «чоловік». */
	static void dived(ServerLevel l, int sid, PerelesnykEntity fire) {
		Visit v = VISITS.get(sid);
		Settlement s = SettlementData.get(l).byId(sid);
		if (v == null || s == null || s.mystery != Mystery.PERELESNYK)
			return;
		CompoundTag p = pe(s);
		v.fire = null;
		v.phase = INSIDE;
		v.line = 0;
		SettlerEntity h = SettlementContent.settler.create(l);
		if (h == null) {
			VISITS.remove(sid);
			return;
		}
		h.setupFiery(s, p.getString("HN"), p.getInt("HV"));
		h.moveTo(v.husbandAt.getX() + 0.5, v.husbandAt.getY(), v.husbandAt.getZ() + 0.5, 0, 0);
		if (!l.addFreshEntity(h)) {
			VISITS.remove(sid);
			return;
		}
		v.husband = h.getUUID();
		l.sendParticles(ParticleTypes.FLAME, h.getX(), h.getY() + 1, h.getZ(), 25, 0.3, 0.6, 0.3, 0.03);
		Lights.force(l, s, p.getInt("WH"));
		if (l.getEntity(p.getUUID("W")) instanceof SettlerEntity we)
			we.replanNow();
		// хто бачив, як пірнуло в комин
		for (ServerPlayer sp : l.players())
			if (s.mysteryKnown.contains(sp.getUUID()) && sp.blockPosition().closerThan(v.chimney, 44) && (p.getInt("Ev") & E_SEEN) == 0 && !Mystery.solved(s)) {
				add(p, E_SEEN);
				sp.displayClientMessage(Component.literal("§6Ти бачив на власні очі: вогняна куля пірнула в комин хати вдови — і в хаті засвітилось."), false);
				VillageNet.syncJournal(sp);
			}
		Resident w = s.resident(p.getUUID("W"));
		Gossip.witness(l, Vec3.atCenterOf(v.chimney), 40, "pere:" + sid + ":" + Omens.night(l),
				"Опівночі над хатою " + (w == null ? "вдови" : w.name) + " знов летіла вогняна куля — і в комин! А тоді в хаті світло й голоси...", Gossip.SHOCK);
		// цікаві сусіди підкрадаються до тину
		BlockPos door = s.building(p.getInt("WH")).door();
		int n = 0;
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(door).inflate(64, 12, 64),
				x -> x.settlementId() == sid && !x.child() && !x.ghost() && !x.corpse() && x.homeIndex() != p.getInt("WH")
						&& (Folk.has(x, Folk.GOSSIP) || Folk.has(x, Folk.SUPERSTITIOUS)))) {
			if (n >= 2 || l.random.nextInt(3) == 0)
				continue;
			v.watchers.add(e.getUUID());
			e.replanNow();
			n++;
		}
		SettlementData.get(l).changed();
	}

	private static void run(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Building b, Visit v, Resident w) {
		PerelesnykEntity f = v.fire != null && l.getEntity(v.fire) instanceof PerelesnykEntity x && x.isAlive() ? x : null;
		int h = Village.hour(l);
		switch (v.phase) {
			case FLY -> {
				if (f == null)
					VISITS.remove(s.id); // зник (чанк вивантажився) — цієї ночі вже не буде
			}
			case GONE -> {
				if (f == null)
					VISITS.remove(s.id);
			}
			case SIEGE -> {
				if (f == null) {
					VISITS.remove(s.id);
					return;
				}
				Lights.force(l, s, p.getInt("WH"));
				if (f.mode() == PerelesnykEntity.CIRCLE || f.mode() == PerelesnykEntity.HOVER)
					siege(l, s, data, p, b, v, f, h);
			}
			case INSIDE -> {
				SettlerEntity hu = v.husband != null && l.getEntity(v.husband) instanceof SettlerEntity x ? x : null;
				if (hu == null) {
					VISITS.remove(s.id);
					return;
				}
				Lights.force(l, s, p.getInt("WH"));
				SettlerEntity we = l.getEntity(w.uuid) instanceof SettlerEntity x ? x : null;
				if (we != null) {
					face(hu, we);
					we.lookAtFor(hu, 60);
				}
				ServerPlayer in = intruder(l, b);
				if (in != null) {
					scared(l, s, data, p, v, hu, we, in);
					return;
				}
				if (p.hasUUID("Farewell") && we != null && v.line >= 2) {
					farewell(l, s, data, p, v, hu, we);
					return;
				}
				talk(l, p, v, hu, we);
				watchers(l, s, v);
				if (h >= 4 && h < 12)
					depart(l, s, p, v, hu, we, false);
			}
			default -> {
			}
		}
	}

	private static void face(SettlerEntity a, SettlerEntity b) {
		Vec3 d = b.position().subtract(a.position());
		float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
		a.setYRot(yaw);
		a.setYHeadRot(yaw);
		a.yBodyRot = yaw;
	}

	private static final String[] HUSBAND = {"Добрий вечір, серденько. Скучала?", "Я ж казав, що вернуся. Я завжди вертаюся.", "Не плач. Я тут, біля тебе, біля печі.",
			"Нікому не кажи, що я приходжу. Люди позаздрять.", "Чого ти така бліда? Їж, їж... мені не треба.", "Скоро півні. Мені пора, а завтра знову прийду."};
	private static final String[] WIDOW = {"Прийшов!.. А я вже й не ждала.", "Сідай, я тобі вареників наліпила, як ти любиш.", "Люди шепочуться... кажуть, ти не ти.",
			"Руки в тебе гарячі, як жар у печі.", "Не йди ще, посидь трохи.", "Я без тебе сохну... а з тобою — ще більше."};

	private static void talk(ServerLevel l, CompoundTag p, Visit v, SettlerEntity hu, @Nullable SettlerEntity we) {
		long t = (l.getGameTime() - v.since) / 20;
		if (t % 8 != 0)
			return;
		int i = v.line++;
		if (i % 2 == 0) {
			hu.say(HUSBAND[(i / 2) % HUSBAND.length]);
			hu.gesture(i % 4 == 0 ? SettlerEntity.G_NOD : SettlerEntity.G_HEART);
			l.sendParticles(ParticleTypes.SMALL_FLAME, hu.getX(), hu.getEyeY(), hu.getZ(), 3, 0.15, 0.1, 0.15, 0.01);
		} else if (we != null) {
			we.say(WIDOW[(i / 2) % WIDOW.length]);
			if (i % 3 == 0)
				we.feel(Emotions.JOY, 120);
		}
	}

	private static void watchers(ServerLevel l, Settlement s, Visit v) {
		long now = l.getGameTime();
		for (UUID u : new ArrayList<>(v.watchers)) {
			if (!(l.getEntity(u) instanceof SettlerEntity e)) {
				v.watchers.remove(u);
				continue;
			}
			if (!e.blockPosition().closerThan(v.peek, 3)) {
				if (now - v.since > 20 * 150) {
					v.watchers.remove(u);
					e.replanNow();
				}
				continue;
			}
			Long since = v.watchSince.putIfAbsent(u, now);
			if (since == null || now - since < 20 * 40 - l.random.nextInt(200))
				continue;
			e.say(Omens.pick(l.random, "Свят-свят-свят! Він там, біля печі — а очі як жар!", "Господи, то ж покійний... Тікаймо!", "Ой, мамо рідна! Не дивись туди!"));
			e.gesture(SettlerEntity.G_CROSS);
			e.scare(400);
			v.watchers.remove(u);
			e.replanNow();
			Gossip.witness(l, e.position(), 16, "perepeek:" + s.id + ":" + Omens.night(l), e.personName() + " уночі підгледів" + (e.female() ? "ла" : "")
					+ " у вікно вдови: біля печі сидить її покійний чоловік, а очі в нього — як жар!", Gossip.SHOCK);
		}
	}

	/** Вдова сама віддає поминальне й проганяє його словом — тихий кінець без облоги. */
	private static void farewell(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Visit v, SettlerEntity hu, SettlerEntity we) {
		long t = (l.getGameTime() - v.since) / 20;
		int step = p.getInt("FwStep");
		if (t % 6 != 0)
			return;
		switch (step) {
			case 0 -> {
				we.say("Ось тобі кутя й мед — поминальне. Їж і йди з Богом. Більше не приходь до мене.");
				we.gesture(SettlerEntity.G_CROSS);
			}
			case 1 -> {
				hu.say("...Пом'янула. Не кликатимеш — не прийду.");
				l.sendParticles(ParticleTypes.SMALL_FLAME, hu.getX(), hu.getEyeY(), hu.getZ(), 12, 0.2, 0.2, 0.2, 0.01);
			}
			default -> {
				p.remove("FwStep");
				UUID by = p.getUUID("Farewell");
				p.remove("Farewell");
				depart(l, s, p, v, hu, we, true);
				we.say("Прощавай...");
				we.feel(Emotions.CRY, 1200);
				if (v.fire != null && l.getEntity(v.fire) instanceof PerelesnykEntity f) {
					f.flee();
					f.bind(-2);
				}
				VISITS.remove(s.id);
				long day = Village.day(l);
				Resident w = s.resident(p.getUUID("W"));
				if (w != null)
					w.sick = -1;
				p.putLong("SolvedDay", day);
				p.putLong("Off", day + 2);
				p.putBoolean("Leave", false);
				Gossip.witness(l, Vec3.atCenterOf(v.chimney), 40, "perefw:" + s.id, "Кажуть, вдова сама попрощалася з тим нічним гостем — віддала поминальне. Вогонь над її хатою більше не літає.", Gossip.SAD);
				if (l.getPlayerByUUID(by) instanceof ServerPlayer hero)
					Mystery.finish(hero, s, data, "Вдова сама віддала поминальне й попрощалася. Перелесник пішов і більше не вертався до комина.");
				else {
					s.mysteryStage = Mystery.SOLVED;
					data.changed();
				}
				return;
			}
		}
		p.putInt("FwStep", step + 1);
	}

	@Nullable
	private static ServerPlayer intruder(ServerLevel l, Building b) {
		BoundingBox box = b.box();
		for (ServerPlayer sp : l.players())
			if (!sp.isSpectator() && box.isInside(sp.blockPosition()))
				return sp;
		return null;
	}

	/** Чужий переступив поріг: «чоловік» спалахує і вогнем шугає в комин. Цієї ночі він уже не вернеться. */
	private static void scared(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Visit v, SettlerEntity hu, @Nullable SettlerEntity we, ServerPlayer in) {
		l.playSound(null, hu.blockPosition(), SoundEvents.BLAZE_HURT, SoundSource.HOSTILE, 1.2F, 0.5F);
		if (s.mysteryKnown.contains(in.getUUID()) && !Mystery.solved(s)) {
			boolean first = (p.getInt("Ev") & E_SEEN) == 0;
			add(p, E_SEEN);
			in.displayClientMessage(Component.literal("§6Тільки-но ти переступив поріг — «" + hn(p) + "» спалахнув і вогняним клубком шугнув у піч, у комин. Біля печі лиш теплий попіл."
					+ (first ? " Ти бачив це на власні очі." : "")), false);
			VillageNet.syncJournal(in);
		}
		depart(l, s, p, v, hu, we, true);
		if (we != null) {
			we.say("Нащо ти зайшов?! Ти його сполохав!..");
			we.feel(Emotions.CRY, 400);
		}
		data.changed();
	}

	private static void depart(ServerLevel l, Settlement s, CompoundTag p, Visit v, SettlerEntity hu, @Nullable SettlerEntity we, boolean scared) {
		if (we != null && !scared)
			we.say("Іди вже... До завтра. Я ждатиму.");
		vanish(l, hu);
		v.husband = null;
		PerelesnykEntity f = SettlementContent.perelesnyk.create(l);
		Vec3 top = Vec3.atCenterOf(v.chimney);
		v.phase = GONE;
		if (f != null) {
			f.moveTo(top.x, top.y + 0.3, top.z, 0, 0);
			f.bind(s.id);
			f.leave(top, v.edge);
			if (l.addFreshEntity(f))
				v.fire = f.getUUID();
			l.playSound(null, v.chimney, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.2F, 0.5F);
			l.sendParticles(ParticleTypes.LARGE_SMOKE, top.x, top.y + 0.5, top.z, 15, 0.2, 0.4, 0.2, 0.04);
		}
		if (we != null)
			we.replanNow();
		for (UUID u : v.watchers)
			if (l.getEntity(u) instanceof SettlerEntity e)
				e.replanNow();
		v.watchers.clear();
	}

	private static void vanish(ServerLevel l, SettlerEntity h) {
		l.sendParticles(ParticleTypes.FLAME, h.getX(), h.getY() + 1, h.getZ(), 30, 0.3, 0.7, 0.3, 0.04);
		l.sendParticles(ParticleTypes.LARGE_SMOKE, h.getX(), h.getY() + 1, h.getZ(), 8, 0.3, 0.6, 0.3, 0.02);
		l.playSound(null, h.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.8F, 0.6F);
		h.discard();
	}

	// ------------------------------------------------------------------ облога

	private static void siege(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Building b, Visit v, PerelesnykEntity f, int h) {
		ListTag wd = p.getList("Wd", Tag.TAG_COMPOUND);
		if (wd.isEmpty()) {
			VISITS.remove(s.id);
			return;
		}
		if (l.getGameTime() >= v.siegeEnd || h >= 4 && h < 12) {
			won(l, s, data, p, v, f);
			return;
		}
		if (v.attack < 0) {
			if (v.rest-- > 0)
				return;
			int i = l.random.nextInt(wd.size());
			if (i == v.last && wd.size() > 1)
				i = (i + 1) % wd.size();
			v.attack = v.last = i;
			v.burst = 3 + l.random.nextInt(4);
			CompoundTag w = wd.getCompound(i);
			f.attack(Vec3.atCenterOf(BlockPos.of(w.getLong("A"))));
			l.playSound(null, BlockPos.of(w.getLong("A")), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 1.2F, 0.6F);
			return;
		}
		CompoundTag w = wd.getCompound(v.attack);
		BlockPos at = BlockPos.of(w.getLong("P")), out = BlockPos.of(w.getLong("A"));
		int kind = w.getInt("K");
		int st = w.getInt("S") - 1;
		w.putInt("S", st);
		l.sendParticles(ParticleTypes.FLAME, out.getX() + 0.5, out.getY() + 0.5, out.getZ() + 0.5, 16, 0.4, 0.5, 0.4, 0.04);
		l.sendParticles(ParticleTypes.LAVA, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 2, 0.2, 0.2, 0.2, 0);
		switch (kind) {
			case 0 -> l.playSound(null, at, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1F, 0.7F);
			case 1 -> {
				l.playSound(null, at, st % 2 == 0 ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.HOSTILE, 1.2F, 0.7F);
				l.playSound(null, at, SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 0.8F, 0.6F);
			}
			default -> l.playSound(null, at, l.random.nextBoolean() ? SoundEvents.FIRECHARGE_USE : SoundEvents.BLAZE_BURN, SoundSource.HOSTILE, 1F, 0.6F);
		}
		String bar = "▮".repeat(Math.max(0, st)) + "§8" + "▯".repeat(Math.max(0, FULL - Math.max(0, st)));
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(at, 40))
				sp.displayClientMessage(Component.literal("§c🔥 Змій б'ється в " + WARD[kind] + "! §6" + bar + " §7— підсип свяченого маку!"), true);
		if (st <= 0) {
			breach(l, s, data, p, v, f, w);
			return;
		}
		if (--v.burst <= 0) {
			v.attack = -1;
			v.rest = 3 + l.random.nextInt(4);
			f.circle();
		}
	}

	private static void breach(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Visit v, PerelesnykEntity f, CompoundTag w) {
		for (Tag t : p.getList("Wd", Tag.TAG_COMPOUND))
			((CompoundTag) t).putInt("S", 0);
		p.remove("Warded");
		p.putInt("Fails", p.getInt("Fails") + 1);
		v.attack = -1;
		v.phase = FLY;
		f.breach(Vec3.atCenterOf(BlockPos.of(w.getLong("P"))), Vec3.atCenterOf(v.husbandAt));
		tell(l, s, BlockPos.of(w.getLong("P")), 64, "§cЗмій прорвався крізь " + WARD[w.getInt("K")] + "!.. Цієї ночі він знову з нею. Наступної — обсип усе заново й стережи пильніше.");
		data.changed();
	}

	private static void won(ServerLevel l, Settlement s, SettlementData data, CompoundTag p, Visit v, PerelesnykEntity f) {
		l.playSound(null, f.blockPosition(), SoundEvents.GHAST_SCREAM, SoundSource.HOSTILE, 2F, 0.5F);
		l.playSound(null, f.blockPosition(), SoundEvents.BLAZE_DEATH, SoundSource.HOSTILE, 1.5F, 0.6F);
		l.sendParticles(ParticleTypes.FLAME, f.getX(), f.getY() + 0.4, f.getZ(), 60, 0.6, 0.6, 0.6, 0.12);
		f.flee();
		f.bind(-2);
		VISITS.remove(s.id);
		ServerPlayer hero = p.hasUUID("By") && l.getPlayerByUUID(p.getUUID("By")) instanceof ServerPlayer x ? x : null;
		if (hero == null)
			for (ServerPlayer sp : l.players())
				if (s.mysteryKnown.contains(sp.getUUID()) && sp.blockPosition().closerThan(v.chimney, 80))
					hero = sp;
		Resident w = s.resident(p.getUUID("W"));
		long day = Village.day(l);
		if (w != null) {
			w.sick = -1;
			if (l.getEntity(w.uuid) instanceof SettlerEntity we) {
				we.feel(Emotions.CRY, 1200);
				we.say("Ой... Пішов. Пішов назавжди...");
				we.replanNow();
			}
		}
		p.putLong("Off", day + 1 + l.random.nextInt(2));
		p.putBoolean("Leave", false);
		p.putLong("SolvedDay", day);
		Gossip.witness(l, Vec3.atCenterOf(v.chimney), 48, "peregone:" + s.id, "Уночі над хатою вдови щось страшно завило — і вогняна куля злетіла вгору й розсипалась іскрами. Кажуть, відігнали змія свяченим маком!",
				Gossip.SHOCK);
		if (hero != null) {
			Economy.award(hero, 100);
			drop(l, hero.blockPosition(), new ItemStack(Items.GOLD_INGOT, 2));
			Mystery.finish(hero, s, data, "Перелесник розсипався іскрами над хатою. Свячений мак протримався до світанку.", Economy.format(100) + " · 2 золоті злитки");
		} else {
			s.mysteryStage = Mystery.SOLVED;
			data.changed();
		}
	}

	private static void drop(ServerLevel l, BlockPos p, ItemStack st) {
		ItemEntity e = new ItemEntity(l, p.getX() + 0.5, p.getY() + 0.8, p.getZ() + 0.5, st);
		e.setDefaultPickUpDelay();
		l.addFreshEntity(e);
	}

	private static boolean warded(CompoundTag p) {
		ListTag wd = p.getList("Wd", Tag.TAG_COMPOUND);
		if (wd.isEmpty())
			return false;
		for (Tag t : wd)
			if (((CompoundTag) t).getInt("S") <= 0)
				return false;
		return true;
	}

	private static boolean anyWard(CompoundTag p) {
		for (Tag t : p.getList("Wd", Tag.TAG_COMPOUND))
			if (((CompoundTag) t).getInt("S") > 0)
				return true;
		return false;
	}

	private static void tell(ServerLevel l, Settlement s, BlockPos at, int r, String text) {
		for (ServerPlayer sp : l.players())
			if (s.mysteryKnown.contains(sp.getUUID()) && sp.blockPosition().closerThan(at, r))
				sp.displayClientMessage(Component.literal(text), false);
	}

	// ------------------------------------------------------------------ місця в хаті

	private static boolean window(BlockState st) {
		return st.getBlock() instanceof IronBarsBlock && !st.is(Blocks.IRON_BARS) || st.getBlock() instanceof AbstractGlassBlock;
	}

	private static BlockPos stove(ServerLevel l, Settlement s, Building b) {
		BoundingBox box = b.box();
		for (BlockPos q : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY() + 3, box.maxZ()))
			if (l.getBlockState(q).is(DecorBlocks.PICH_CHELO))
				return q.immutable();
		for (BlockPos q : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), box.minY() + 3, box.maxZ()))
			if (l.getBlockState(q).is(DecorBlocks.PICH) || l.getBlockState(q).is(Blocks.FURNACE) || l.getBlockState(q).is(Blocks.SMOKER))
				return q.immutable();
		return Village.inside(b, s.culture);
	}

	private static boolean standable(ServerLevel l, BlockPos q) {
		return l.getBlockState(q).getCollisionShape(l, q).isEmpty() && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty()
				&& !l.getBlockState(q.below()).getCollisionShape(l, q.below()).isEmpty();
	}

	/** Вільна клітинка поруч із from (до хати ближче), не там, де not. */
	private static BlockPos front(ServerLevel l, Settlement s, Building b, BlockPos from, @Nullable BlockPos not) {
		BlockPos in = Village.inside(b, s.culture), best = null;
		double bd = Double.MAX_VALUE;
		for (int dy = -1; dy <= 1; dy++)
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos q = from.relative(d).above(dy);
				if (q.equals(not) || !standable(l, q))
					continue;
				double dd = q.distSqr(in);
				if (dd < bd) {
					bd = dd;
					best = q;
				}
			}
		return best != null ? best : in;
	}

	/** Звідки цікаві підглядають: за три кроки від вікна (або від дверей). */
	private static BlockPos peek(ServerLevel l, Settlement s, Building b) {
		BoundingBox box = b.box();
		BlockPos in = Village.inside(b, s.culture);
		for (BlockPos q : BlockPos.betweenClosed(box.minX() - 1, box.minY() + 1, box.minZ() - 1, box.maxX() + 1, box.minY() + 4, box.maxZ() + 1))
			if (window(l.getBlockState(q))) {
				Direction out = outward(l, q, in);
				if (out != null)
					return l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.relative(out, 3));
			}
		Direction d = outward(l, b.door(), in);
		return l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.door().relative(d == null ? b.facing() : d, 5));
	}

	@Nullable
	private static Direction outward(ServerLevel l, BlockPos q, BlockPos in) {
		Direction best = null;
		double bd = -1;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos o = q.relative(d);
			if (!l.getBlockState(o).getCollisionShape(l, o).isEmpty() && !(l.getBlockState(o).getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock))
				continue;
			double dd = o.distSqr(in);
			if (dd > bd) {
				bd = dd;
				best = d;
			}
		}
		return best;
	}

	private static Vec3 edge(ServerLevel l, Settlement s, Building b) {
		Vec3 d = Vec3.atCenterOf(b.door()).subtract(Vec3.atCenterOf(s.center));
		d = new Vec3(d.x, 0, d.z);
		if (d.lengthSqr() < 1)
			d = new Vec3(1, 0, 0.3);
		d = d.normalize().scale(s.radius + 26);
		BlockPos g = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, s.center.offset((int) d.x, 0, (int) d.z));
		return new Vec3(g.getX() + 0.5, Math.max(g.getY(), b.door().getY()) + 12, g.getZ() + 0.5);
	}

	/** Обереги: поріг, вікна (до чотирьох), піч (змій ломиться комином). */
	private static void wards(ServerLevel l, Settlement s, CompoundTag p, Building b) {
		ListTag wd = new ListTag();
		BlockPos in = Village.inside(b, s.culture);
		BlockPos door = b.door();
		Direction dout = outward(l, door, in);
		ward(wd, door, 0, door.relative(dout == null ? b.facing() : dout, 2).above());
		BoundingBox box = b.box();
		List<BlockPos> wins = new ArrayList<>();
		for (BlockPos q : BlockPos.betweenClosed(box.minX() - 1, box.minY() + 1, box.minZ() - 1, box.maxX() + 1, box.minY() + 5, box.maxZ() + 1)) {
			if (wins.size() >= 4 || !window(l.getBlockState(q)))
				continue;
			boolean near = false;
			for (BlockPos o : wins)
				if (Math.abs(o.getX() - q.getX()) + Math.abs(o.getZ() - q.getZ()) <= 2)
					near = true;
			Direction out = outward(l, q, in);
			if (near || out == null)
				continue;
			wins.add(q.immutable());
			ward(wd, q.immutable(), 1, q.relative(out, 2));
		}
		BlockPos stove = stove(l, s, b);
		BlockPos chim = Lights.chimney(l, s, p.getInt("WH"));
		ward(wd, stove, 2, chim != null ? chim.above(2) : new BlockPos(stove.getX(), box.maxY() + 2, stove.getZ()));
		p.put("Wd", wd);
	}

	private static void ward(ListTag wd, BlockPos at, int kind, BlockPos attack) {
		CompoundTag t = new CompoundTag();
		t.putLong("P", at.asLong());
		t.putLong("A", attack.asLong());
		t.putInt("K", kind);
		t.putInt("S", 0);
		wd.add(t);
	}

	/** Свячений мак: обсипати оберіг. true — зерно витрачено. */
	static boolean sprinkle(ServerPlayer sp, BlockPos at, ItemStack st) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(at, 32);
		if (s == null || s.mystery != Mystery.PERELESNYK || Mystery.solved(s)) {
			sp.displayClientMessage(Component.literal("§8Свячений мак — оберіг. Ним обсипають поріг, вікна й піч, коли до хати повадилась нечисть."), true);
			return false;
		}
		CompoundTag p = pe(s);
		if (s.mysteryStage < 1) {
			sp.displayClientMessage(Component.literal("§8Вдова ще не дала згоди. Без неї — що сип, що не сип: сама йому відчинить."), true);
			return false;
		}
		ListTag wd = p.getList("Wd", Tag.TAG_COMPOUND);
		int best = -1;
		double bd = 2.6 * 2.6;
		for (int i = 0; i < wd.size(); i++) {
			double d = BlockPos.of(wd.getCompound(i).getLong("P")).distSqr(at);
			if (d <= bd) {
				bd = d;
				best = i;
			}
		}
		if (best < 0) {
			sp.displayClientMessage(Component.literal("§8Сип мак на поріг, на вікна й на піч у хаті вдови (" + wd.size() + " місць)."), true);
			return false;
		}
		CompoundTag w = wd.getCompound(best);
		if (w.getInt("S") >= FULL) {
			sp.displayClientMessage(Component.literal("§8Тут уже густо обсипано."), true);
			return false;
		}
		w.putInt("S", FULL);
		p.putUUID("By", sp.getUUID());
		if (!sp.isCreative())
			st.shrink(1);
		BlockPos q = BlockPos.of(w.getLong("P"));
		l.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(DecorBlocks.POPPY_SEEDS)), q.getX() + 0.5, q.getY() + 0.3, q.getZ() + 0.5, 14, 0.35, 0.1, 0.35, 0.05);
		l.sendParticles(ParticleTypes.ENCHANT, q.getX() + 0.5, q.getY() + 0.8, q.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.3);
		l.playSound(null, q, SoundEvents.SAND_PLACE, SoundSource.PLAYERS, 0.8F, 1.5F);
		l.playSound(null, q, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.2F);
		Visit v = VISITS.get(s.id);
		if (v != null && v.phase == SIEGE)
			sp.displayClientMessage(Component.literal("§aОберіг відновлено: " + WARD[w.getInt("K")] + "."), true);
		else {
			int left = 0;
			for (Tag t : wd)
				if (((CompoundTag) t).getInt("S") <= 0)
					left++;
			int h = Village.hour(l);
			if (left == 0 && (h >= 18 || h < 4)) {
				p.putLong("Warded", Omens.night(l) + 1);
				sp.displayClientMessage(Component.literal("§6Усе обсипано: поріг, вікна, піч. Тепер стережи до світанку — опівночі він прилетить."), false);
			} else if (left == 0)
				sp.displayClientMessage(Component.literal("§7Усе обсипано, та до ночі мак вивітриться. Обсипати треба ввечері, після шостої."), false);
			else
				sp.displayClientMessage(Component.literal("§7Обсипано: " + WARD[w.getInt("K")] + ". Лишилось місць: " + left + "."), true);
		}
		data.changed();
		return true;
	}

	// ------------------------------------------------------------------ план дня жителів

	@Nullable
	static SettlerEntity.Plan adjust(ServerLevel l, SettlerEntity e, Settlement s, @Nullable SettlerEntity.Plan p) {
		Visit v = VISITS.get(s.id);
		if (v == null)
			return p;
		CompoundTag pe = pe(s);
		if (pe.hasUUID("W") && e.getUUID().equals(pe.getUUID("W")) && (v.phase == INSIDE || v.phase == SIEGE))
			return new SettlerEntity.Plan(v.widowAt, v.phase == INSIDE ? SettlerEntity.TALK : SettlerEntity.PRAY, 0.6F, Items.AIR, v.phase == INSIDE, false);
		if (v.watchers.contains(e.getUUID()) && v.phase == INSIDE)
			return new SettlerEntity.Plan(v.peek, SettlerEntity.WINDOW, 0.7F, Items.AIR, false, false);
		return p;
	}

	// ------------------------------------------------------------------ «чоловік» біля печі

	static boolean isHusband(SettlerEntity e) {
		for (Visit v : VISITS.values())
			if (e.getUUID().equals(v.husband))
				return true;
		return false;
	}

	static void tickHusband(SettlerEntity e) {
		if (!(e.level() instanceof ServerLevel l))
			return;
		if (e.tickCount % 20 == 5 && !isHusband(e)) {
			vanish(l, e);
			return;
		}
		if (e.tickCount % 6 == 0)
			l.sendParticles(ParticleTypes.SMALL_FLAME, e.getX() + (l.random.nextDouble() - 0.5) * 0.6, e.getY() + 0.1 + l.random.nextDouble() * 1.6,
					e.getZ() + (l.random.nextDouble() - 0.5) * 0.6, 1, 0, 0.02, 0, 0.005);
	}

	static InteractionResult interactHusband(SettlerEntity e, Player player) {
		if (player instanceof ServerPlayer sp) net.mcreator.mythologyolenchik.quest.JournalDiscoveries.observe(sp, e, false);
		e.sayTo(player.getUUID(), Omens.pick(e.getRandom(), "Чого тобі, чужинцю? Іди, звідки прийшов.", "Це моя хата і моя жінка. Не лізь.",
				"Не дивись на мене так. Я — " + e.personName() + ". Хіба не впізнаєш?"));
		e.gesture(SettlerEntity.G_DISMISS);
		if (e.level() instanceof ServerLevel l)
			l.sendParticles(ParticleTypes.FLAME, e.getX(), e.getEyeY(), e.getZ(), 10, 0.2, 0.2, 0.2, 0.02);
		return InteractionResult.CONSUME;
	}

	// ------------------------------------------------------------------ розмови

	/** Вдова сама — частина історії: загальна кнопка «Про завдання» в розмові з нею не потрібна. */
	static boolean quiet(SettlerEntity e, Settlement s) {
		return s.mystery == Mystery.PERELESNYK && !Mystery.solved(s) && isWidow(s, e);
	}

	private static boolean isWidow(Settlement s, SettlerEntity e) {
		CompoundTag p = pe(s);
		return p.hasUUID("W") && e.getUUID().equals(p.getUUID("W"));
	}

	private static String hn(CompoundTag p) {
		return p.getString("HN").split(" ")[0];
	}

	static void options(ServerLevel l, ServerPlayer sp, SettlerEntity e, Settlement es, Settlement s, ListTag opts) {
		CompoundTag p = pe(s);
		if (p.getBoolean("Died") || Mystery.solved(s))
			return;
		if ((p.getInt("Ev") & E_HERB) == 0 && Znakharka.is(l, s, e))
			Services.opt(opts, "Про вогняного гостя вдови" + (es == s ? "" : " " + s.kindIn() + " " + s.name), HERB);
		if (e.profession() == Profession.PRIEST && !e.isWanderer() && (p.getInt("Ev") & E_HERB) != 0)
			Services.opt(opts, "Посвятити мак (від перелесника)", BLESS);
		if (es == s && isWidow(s, e)) {
			int asked = p.getInt("Ask" + sp.getUUID());
			if ((p.getInt("Ev") & E_SEEN) != 0 && (asked & ASK_SAW) == 0) {
				// побачене — перше, з чого починаєш
				Services.opt(opts, "Я все бачив: що то до тебе прилітає вночі?", SAW);
				opts.add(0, opts.remove(opts.size() - 1));
			} else if ((asked & (ASK_ABOUT | ASK_SAW)) == 0)
				Services.opt(opts, "Розкажи про чоловіка", ABOUT);
			if (s.mysteryStage == 1)
				Services.opt(opts, "Попрощатися з ним миром (кутя й мед)", PACT);
			if (s.mysteryStage == 0) {
				Services.opt(opts, "Це не він — це перелесник!", BLUNT);
				Services.opt(opts, "Поговорити щиро: що з тобою діється?", GENTLE);
				if (!p.getBoolean("Leave"))
					Services.opt(opts, "Живи, як знаєш", LEAVE);
			}
		}
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		for (Settlement s : data.all()) {
			if (s.mystery != Mystery.PERELESNYK || Mystery.solved(s) || !s.mysteryKnown.contains(sp.getUUID()))
				continue;
			CompoundTag p = pe(s);
			int ev = p.getInt("Ev");
			if (a == HERB && (ev & E_HERB) == 0 && Znakharka.is(l, s, e)) {
				add(p, E_HERB);
				data.changed();
				VillageNet.syncJournal(sp);
				Dialogue.open(sp, e, "Вогняний змій до вдови? То перелесник, нечистий. Бере подобу покійного, бо вона за ним тужить, — і п'є з неї життя."
						+ " Мертві з могил не встають: сходи на цвинтар, глянь — могила ціла. Вдову силою не відірвеш, тільки серцем: розпитай сусідів, сам подивись опівночі, — тоді й говори з нею."
						+ " А як згодиться — є два шляхи. Силою: принеси священникові маку (червоних квіток із поля чи макового зерна з городу), хай посвятить; свяченим маком обсип поріг, вікна й піч і стережи до світанку — змій битиметься, а ти підсипай, де горить."
						+ " Або миром: якщо вона сама відпустить його, хай опівночі віддасть йому поминальне — кутю й мед, як покійним дають, — і скаже не приходити. Тоді й мак не треба.");
				return;
			}
			if (a == BLESS && (ev & E_HERB) != 0 && e.profession() == Profession.PRIEST) {
				int seeds = Math.min(32, BoardQuests.count(sp.getInventory(), DecorBlocks.POPPY_SEEDS));
				int flowers = Math.min(32 - seeds, BoardQuests.count(sp.getInventory(), Items.POPPY));
				int n = seeds + flowers;
				if (n <= 0) {
					Dialogue.open(sp, e, "Що ж мені святити? Принеси маку: червоні квітки маку ростуть по полях і луках, а макове зерно — на городах. Із кожної квітки чи жмені зерна посвячу жменю.");
					return;
				}
				if (seeds > 0)
					BoardQuests.take(sp.getInventory(), DecorBlocks.POPPY_SEEDS, seeds);
				if (flowers > 0)
					BoardQuests.take(sp.getInventory(), Items.POPPY, flowers);
				ItemStack out = new ItemStack(SettlementContent.blessedPoppy, n);
				if (!sp.getInventory().add(out))
					sp.drop(out, false);
				e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
				e.gesture(SettlerEntity.G_CROSS);
				l.sendParticles(ParticleTypes.SPLASH, sp.getX(), sp.getY() + 1.2, sp.getZ(), 20, 0.3, 0.2, 0.3, 0.1);
				l.playSound(null, e.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL, 1F, 1F);
				Dialogue.open(sp, e, "Господи, благослови... (кропить святою водою) Ось, бери. Тримай у руці й натискай на поріг, на вікна, на піч — так і обсиплеш. Увечері, не раніше шостої, і не спи до півнів.");
				return;
			}
			if (e.settlementId() != s.id || !isWidow(s, e))
				continue;
			Resident w = s.resident(e.getUUID());
			long day = Village.day(l);
			if (a == PACT && s.mysteryStage == 1) {
				if (p.hasUUID("Farewell")) {
					Dialogue.open(sp, e, "Кутя й мед у мене. Опівночі сама йому віддам. Прийди подивитися, тільки до хати не заходь, бо втече, а я не встигну попрощатися.");
					return;
				}
				var inv = sp.getInventory();
				if (BoardQuests.count(inv, DecorBlocks.KUTIA) < 1 || BoardQuests.count(inv, Items.HONEY_BOTTLE) < 1) {
					Dialogue.open(sp, e, "Я сама з ним попрощаюся. Принеси мені миску куті й пляшечку меду: мертвим дають поминальне. Опівночі віддам йому й скажу, щоб більше не приходив.");
					return;
				}
				BoardQuests.take(inv, DecorBlocks.KUTIA, 1);
				BoardQuests.take(inv, Items.HONEY_BOTTLE, 1);
				BoardQuests.give(sp, new ItemStack(Items.GLASS_BOTTLE));
				p.putUUID("Farewell", sp.getUUID());
				data.changed();
				VillageNet.syncJournal(sp);
				Dialogue.open(sp, e, "(бере миску обома руками) Опівночі віддам йому сама. Ти тільки будь поруч, за вікном.");
				return;
			}
			if (a == SAW || a == ABOUT) {
				p.putInt("Ask" + sp.getUUID(), p.getInt("Ask" + sp.getUUID()) | (a == SAW ? ASK_SAW : ASK_ABOUT));
				data.changed();
			}
			if (a == SAW) {
				e.feel(Emotions.CRY, 200);
				Dialogue.open(sp, e, s.mysteryStage >= 1 ? "Бачив... То й ти знаєш, що воно таке. Мені страшно, але я вже вирішила. Не відступай тепер."
						: "(блідне) Бачив?.. Так. Він прилітає вогнем і падає в комин — а тоді вже сидить біля печі, мій " + hn(p) + ". Я знаю, як це виглядає. Та коли він поруч, мені тепло. Нікому не кажи.");
				return;
			}
			if (a == ABOUT) {
				Dialogue.open(sp, e, s.mysteryStage >= 1 ? "Сьогодні вночі... Я боюся. І його боюся, і без нього боюся. Ти ж будеш поруч?"
						: "Мій " + hn(p) + "... Він повернувся до мене. Приходить ночами, сидить біля печі, як колись. Руки в нього теплі-теплі... Ти не віриш? А я щаслива.");
				e.feel(Emotions.JOY, 100);
				return;
			}
			if (p.getLong("Grudge") > day) {
				Dialogue.open(sp, e, "Не хочу я з тобою про це говорити. Іди.");
				return;
			}
			boolean enough = (ev & E_HERB) != 0 && Integer.bitCount(ev & ~E_HERB) >= 2;
			if (a == BLUNT) {
				if (!enough) {
					int rep = s.addRep(sp.getUUID(), -5);
					p.putLong("Grudge", day + 1);
					data.changed();
					e.feel(Emotions.ANGER, 300);
					e.gesture(SettlerEntity.G_FIST);
					Dialogue.open(sp, e, "Геть із моєї хати! Мій " + hn(p) + " — то мій " + hn(p) + ", а не нечисть! Хто тобі таке наплів?! §8(" + SettlementData.repTitle(rep) + ")");
					return;
				}
				agree(l, sp, e, s, data, p, w, "(плаче) Знаю... Знаю я. Сама бачу, що сохну. Тільки не кажи так про нього... Роби, що знахарка радить.");
				return;
			}
			if (a == GENTLE) {
				if (!enough) {
					sp.displayClientMessage(Component.literal("§8Бракує: " + missing(p) + "."), false);
					Dialogue.open(sp, e, "Люди всяке плетуть... А ти ж і сам нічого не знаєш. Не треба мені твоєї жалості.");
					return;
				}
				agree(l, sp, e, s, data, p, w, "(довго мовчить) ...Знахарка, кажеш? І могила ціла?.. Я й сама бачу, що сохну. Добре. Роби, що треба. Тільки... не кривдь його.");
				return;
			}
			if (a == LEAVE && !p.getBoolean("Leave")) {
				p.putBoolean("Leave", true);
				p.putLong("LeaveDay", day);
				data.changed();
				VillageNet.syncJournal(sp);
				sp.displayClientMessage(Component.literal("§8Ти вирішив не втручатися. Та чи надовго їй вистачить сил?.."), false);
				Dialogue.open(sp, e, "Дякую тобі. Він мій, і я його нікому не віддам.");
				return;
			}
		}
		Dialogue.open(sp, e, "Про що ти? Не розумію.");
	}

	private static String missing(CompoundTag p) {
		int ev = p.getInt("Ev");
		List<String> m = new ArrayList<>();
		if ((ev & E_HERB) == 0)
			m.add("поради знахарки (обов'язково)");
		if ((ev & E_NEIGH) == 0)
			m.add("свідчень сусідів удови");
		if ((ev & E_SEEN) == 0)
			m.add("побачити самому, як воно прилітає опівночі");
		if ((ev & E_GRAVE) == 0 && p.contains("G"))
			m.add("глянути на могилу її чоловіка");
		return String.join(", ", m) + " (треба знахарку й ще два докази)";
	}

	private static void agree(ServerLevel l, ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data, CompoundTag p, @Nullable Resident w, String text) {
		s.mysteryStage = 1;
		p.putBoolean("Leave", false);
		Building b = s.building(p.getInt("WH"));
		if (b != null)
			wards(l, s, p, b);
		e.feel(Emotions.CRY, 400);
		data.changed();
		VillageNet.syncJournal(sp);
		sp.displayClientMessage(Component.literal("§6Вдова згодилась. Або прогнати його: посвяти мак у священника, увечері обсип поріг, вікна й піч ("
				+ p.getList("Wd", Tag.TAG_COMPOUND).size() + " місць) і стережи до світанку. Або хай вона сама попрощається: кутя й мед, опівночі, коли він у хаті."), false);
		Dialogue.open(sp, e, text);
	}

	@Nullable
	static String talk(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		CompoundTag p = pe(s);
		long day = Village.day(sp.level());
		if (isWidow(s, e)) {
			if (Mystery.solved(s)) {
				if (p.getLong("Off") > day) {
					e.feel(Emotions.CRY, 200);
					return "(плаче) Знаю, ти мене врятував. Та він же був мій... хоч і з того світу. Дай мені побути самій.";
				}
				if (!p.getBoolean("Gift") && sp.getUUID().equals(s.mysteryHero)) {
					p.putBoolean("Gift", true);
					data.changed();
					ItemStack[] gifts = {new ItemStack(Economy.silver, 2), new ItemStack(DecorBlocks.MAKIVNYK, 2), new ItemStack(Items.HONEY_BOTTLE, 2)};
					for (ItemStack g : gifts)
						if (!sp.getInventory().add(g))
							sp.drop(g, false);
					e.gesture(SettlerEntity.G_HEART);
					e.feel(Emotions.JOY, 300);
					return "Прости мені ті слова. Я тепер знову сплю вночі, і хліб мені смакує. Ось, візьми — маківника напекла. Хай Бог тобі віддячить.";
				}
				return "Сплю тепер уночі. А на могилку до " + hn(p) + " ходжу вдень — як годиться.";
			}
			Mystery.learn(sp, s, data);
			return s.mysteryStage >= 1 ? "Ти ж прийдеш увечері? Обсиплеш?.. Ой, страшно мені." : "Нічого в мене не діється. Живу собі, як усі. А що бліда — то від туги.";
		}
		if (Mystery.solved(s))
			return null;
		Mystery.learn(sp, s, data);
		Building wb = s.building(p.getInt("WH"));
		Building hb = s.building(e.homeIndex());
		if (wb != null && hb != null && !e.child() && e.homeIndex() != p.getInt("WH") && hb.door().closerThan(wb.door(), 40)) {
			if ((p.getInt("Ev") & E_NEIGH) == 0) {
				add(p, E_NEIGH);
				data.changed();
				VillageNet.syncJournal(sp);
				sp.displayClientMessage(Component.literal("§7✎ Свідчення сусіда записано."), false);
			}
			Resident w = p.hasUUID("W") ? s.resident(p.getUUID("W")) : null;
			String wn = w == null ? "вдови" : w.name;
			e.gesture(SettlerEntity.G_WHISPER);
			return Omens.pick(e.getRandom(), "Я сам" + (e.female() ? "а" : "") + " бачив" + (e.female() ? "ла" : "") + ": опівночі над хатою " + wn
					+ " — вогняна куля. Покружляла — і шусть у комин! А тоді в хаті світло, і хтось балакає. А " + hn(p) + " ж її — на цвинтарі!",
					"У " + wn + " щоночі світиться до півнів. А зранку вона біла, як стіна, і ноги ледве носять. Не к добру це, ой не к добру.",
					"Чути було: чоловічий голос у неї в хаті. А чоловіка ж поховали! Я вікно зачинив" + (e.female() ? "ла" : "") + " і молитву прочитав" + (e.female() ? "ла" : "") + ".");
		}
		return null;
	}

	static void gossip(SettlerEntity e, Settlement s, List<String> lines, RandomSource r) {
		CompoundTag p = pe(s);
		if (isWidow(s, e)) {
			if (Mystery.solved(s) || p.getBoolean("Died"))
				return;
			lines.add(s.mysteryStage >= 1 ? "Ночі тепер довгі... Я все думаю, чи правильно роблю." : Omens.pick(r, "Люди кажуть, що я сохну. А я просто не сплю — чекаю.", "Не слухай, що про мене плещуть. Мені добре."));
			return;
		}
		boolean sup = Omens.superstitious(e);
		long day = Village.day(e.level());
		String line;
		if (p.getBoolean("Died"))
			line = sup ? "Згасла вдова... Казали ж — змій її висушив. Не вберегли." : "Тужила жінка за чоловіком — та й пішла за ним. Таке буває.";
		else if (Mystery.solved(s)) {
			if (!p.contains("SolvedDay") || day - p.getLong("SolvedDay") > 7)
				return;
			line = sup ? "Кажуть, змія від удови відігнали! Я сама бачила, як іскри летіли над її хатою." : "Хтось там уночі маком сипав, а тепер кажуть — змія вигнали. Ну, жінка хоч спить.";
		} else
			line = sup ? Omens.pick(r, "Вдова наша сохне, а ночами в неї світло. Перелесник, кажу тобі. Мак треба свячений.", "Не дивіться вночі на небо над її хатою — бо й до вас прилетить.")
					: Omens.pick(r, "Тужить жінка за чоловіком, от і не спить. А ви — змій, змій...", "Жар із комина вилетів — от вам і змій. Дурне базікання.");
		lines.add(line);
		lines.add(line);
	}

	/** Вдова згасла своєю смертю — таємниця закінчилась без героя. */
	static void died(ServerLevel l, Settlement s, Resident x) {
		CompoundTag p = pe(s);
		if (!p.hasUUID("W") || !x.uuid.equals(p.getUUID("W")) || p.getBoolean("Died") || Mystery.solved(s))
			return;
		p.putBoolean("Died", true);
		s.mysteryStage = Mystery.SOLVED;
		s.mysteryHero = null;
		end(l, s.id);
		Building b = s.building(x.home);
		if (b != null)
			Gossip.witness(l, Vec3.atCenterOf(b.door()), 48, "peredied:" + s.id, "Згасла вдова " + x.name + "... Люди кажуть — змій висушив. Більше над її хатою вогню не видно.", Gossip.SAD);
		for (ServerPlayer sp : l.players())
			if (s.mysteryKnown.contains(sp.getUUID()))
				VillageNet.syncJournal(sp);
	}

	// ------------------------------------------------------------------ записник

	static void steps(Settlement s, Consumer<String> add) {
		CompoundTag p = pe(s);
		if (p.getBoolean("Died")) {
			add.accept("Вдова згасла. Перелесник більше не прилітає — нема до кого.");
			return;
		}
		if (s.mysteryStage >= Mystery.SOLVED)
			return;
		int ev = p.getInt("Ev");
		List<String> known = new ArrayList<>();
		if ((ev & E_NEIGH) != 0)
			known.add("сусіди бачили вогняну кулю над її комином");
		if ((ev & E_SEEN) != 0)
			known.add("ти сам бачив, як вогонь пірнає в комин і в хаті з'являється «чоловік»");
		if ((ev & E_GRAVE) != 0)
			known.add("могила " + p.getString("HN") + " ціла");
		if ((ev & E_HERB) != 0)
			known.add("знахарка каже: це перелесник, нечистий у подобі покійного");
		if (!known.isEmpty())
			add.accept("Що відомо: " + String.join("; ", known) + ".");
		if (s.mysteryStage == 0) {
			int other = Integer.bitCount(ev & ~E_HERB);
			if ((ev & E_HERB) == 0)
				add.accept("Хто ж до неї приходить? Може, порадить хтось, хто знається на нечисті.");
			else if (other < 2)
				add.accept("Вдова не повірить на слово. Треба ще " + (2 - other) + " свідч.: сусіди, побачити опівночі самому" + (p.contains("G") ? ", могила чоловіка" : "") + ".");
			else
				add.accept("Доказів досить. Поговори з вдовою щиро — не з докорами.");
			if (p.getBoolean("Leave"))
				add.accept("Ти сказав їй «живи, як знаєш». Вона сохне — та ще не пізно передумати.");
		}
		if (s.mysteryStage == 1)
			add.accept(p.hasUUID("Farewell") ? "Вдова взяла кутю й мед і опівночі сама попрощається з ним. Дивись крізь вікно — до хати не заходь, бо втече."
					: "Вдова згодна. Два шляхи: свячений мак (посвятити у священника; увечері, тримаючи в руці, натискати на поріг, вікна й піч і стерегти до світанку) або мирне прощання — принести їй кутю й мед.");
	}

	static String journal(Settlement s) {
		CompoundTag p = pe(s);
		if (s.mysteryStage == 1)
			return "Вдова згодна: прогнати гостя свяченим маком або допомогти їй попрощатися миром.";
		return s.mystery.task + (p.contains("G") && (p.getInt("Ev") & E_HERB) != 0 ? " Могила чоловіка (" + p.getString("HN") + ") — біля " + BlockPos.of(p.getLong("G")).getX() + ", " + BlockPos.of(p.getLong("G")).getZ() + "." : "");
	}
}
