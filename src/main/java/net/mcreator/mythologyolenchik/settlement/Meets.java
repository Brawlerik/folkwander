package net.mcreator.mythologyolenchik.settlement;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.settlement.Folk.Meet;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity.Plan;

/**
 * Як люди справді виконують спільні справи, призначені громадою (Folk): ідуть одне до одного ногами, стукають у двері й
 * чекають, поки господар вийде, сідають разом за стіл, гуляють поруч (закохані — за руку, малих батьки ведуть так само),
 * сваряться й миряться, бавляться в квача й піжмурки. Етапи веде той, хто справу почав (a); інші лише стежать за етапом.
 * Розігрується тільки там, де є гравець, — далеко справа просто доходить свого кінця з наслідками.
 */
public final class Meets {
	private Meets() {
	}

	@Nullable
	static SettlerEntity ent(ServerLevel l, @Nullable UUID u) {
		return u != null && l.getEntity(u) instanceof SettlerEntity e && e.isAlive() ? e : null;
	}

	static Plan p(BlockPos pos, int act, float speed, Item hand, boolean sit) {
		return new Plan(pos, act, speed, hand, sit, false);
	}

	/** Куди стати поруч із кимось (на крок убік від нього, з того боку, де я). */
	static BlockPos beside(SettlerEntity me, SettlerEntity o, double gap) {
		double dx = me.getX() - o.getX(), dz = me.getZ() - o.getZ(), len = Math.sqrt(dx * dx + dz * dz);
		if (len < 0.3) {
			dx = 1;
			dz = 0;
			len = 1;
		}
		return BlockPos.containing(o.getX() + dx / len * gap, o.getY(), o.getZ() + dz / len * gap);
	}

	/** Місце в колі навколо точки (для гурту, роззяв). */
	static BlockPos ring(BlockPos c, int i, int n, double r) {
		double a = Math.PI * 2 * i / Math.max(1, n) + (c.asLong() & 7);
		return c.offset((int) Math.round(Math.cos(a) * r), 0, (int) Math.round(Math.sin(a) * r));
	}

	static String k(SettlerEntity a, SettlerEntity b) {
		return a.kTo(b);
	}

	static String sx(String t, SettlerEntity e) {
		return SmallTalk.sex(t, e.female());
	}

	static String pick(SettlerEntity e, String... o) {
		return o[e.getRandom().nextInt(o.length)];
	}

	static void stage(Meet m, int st, long now, ServerLevel l, Settlement s) {
		m.stage = st;
		m.stageAt = now;
		for (int i = 0; i < m.size(); i++) {
			SettlerEntity x = ent(l, m.member(i));
			if (x != null)
				x.replanNow();
		}
	}

	static void end(ServerLevel l, Settlement s, Meet m, boolean ok) {
		if (m.done)
			return;
		CityEvents.quarrelEnd(m.id);
		s.folk.finish(l, s, m, ok, Village.day(l));
		for (int i = 0; i < m.size(); i++) {
			SettlerEntity x = ent(l, m.member(i));
			if (x != null) {
				x.setHand(-1);
				x.replanNow();
			}
		}
		SettlementData.get(l).changed();
	}

	// ================================================================== план

	/**
	 * Що робить людина в своїй справі зараз (null — справи нема чи ця людина поки чекає своєї черги й живе як жила).
	 */
	@Nullable
	static Plan plan(SettlerEntity e, Settlement s, ServerLevel l, int h) {
		long now = l.getDayTime();
		Meet m = s.folk.active(e.getUUID(), now);
		if (m == null)
			return brawlWatch(e, s, l);
		int me = m.index(e.getUUID());
		SettlerEntity a = ent(l, m.a), b = ent(l, m.b);
		SettlerEntity other = me == 0 ? b : a;
		BlockPos at = m.at();
		switch (m.kind) {
			case Folk.M_VISIT, Folk.M_CONSOLE -> {
				Building hb = s.building(resHome(s, m.b));
				BlockPos table = hb == null ? at : Village.inside(hb, s.culture);
				if (me == 0)
					return switch (m.stage) {
						case 0, 1 -> p(at, SettlerEntity.IDLE, 0.7F, m.kind == Folk.M_CONSOLE ? Items.BREAD : Items.AIR, false);
						case 3 -> p(table, SettlerEntity.EAT, 0.6F, Items.BREAD, true);
						case 4 -> p(at, SettlerEntity.GREET, 0.7F, Items.AIR, false);
						default -> p(table, SettlerEntity.TALK, 0.6F, Items.AIR, true);
					};
				// господар: поки не постукали — своє; тоді — до дверей (між порогом і ґанком), за стіл
				BlockPos door = hb == null ? at : new BlockPos((at.getX() + hb.door().getX()) / 2, at.getY(), (at.getZ() + hb.door().getZ()) / 2);
				return switch (m.stage) {
					case 0 -> null;
					case 1 -> p(door, SettlerEntity.GREET, 0.8F, Items.AIR, false);
					case 4 -> p(door, SettlerEntity.GREET, 0.7F, Items.AIR, false);
					default -> p(table, SettlerEntity.TALK, 0.6F, Items.AIR, true);
				};
			}
			case Folk.M_SICK -> {
				if (me != 0)
					return null; // хворий лежить, як лежав
				BlockPos bed = b != null ? beside(e, b, 1.4) : at;
				return p(bed, m.stage == 0 ? SettlerEntity.IDLE : SettlerEntity.TALK, 0.7F, m.stage == 0 ? itemOf(m.item) : Items.AIR, false);
			}
			case Folk.M_GRAVE -> {
				BlockPos g = me == 0 ? at.offset(0, 0, 1) : at.offset(1, 0, 1);
				return switch (m.stage) {
					case 0 -> p(g, SettlerEntity.IDLE, 0.6F, Items.AIR, false);
					case 1 -> p(g, SettlerEntity.SWEEP, 0.6F, HomeContent.broom, false);
					default -> p(g, Folk.has(e, Folk.PIOUS) || m.stage == 3 ? SettlerEntity.PRAY : SettlerEntity.MOURN, 0.6F, Items.AIR, false);
				};
			}
			case Folk.M_QUARREL, Folk.M_MAKEUP, Folk.M_LEND, Folk.M_RETURN -> {
				if (m.stage == 0) {
					if (me != 0)
						return null; // той, до кого йдуть, — своє робить
					return other != null ? p(beside(e, other, 1.6), SettlerEntity.IDLE, m.kind == Folk.M_QUARREL ? 0.85F : 0.7F,
							m.kind == Folk.M_MAKEUP || m.kind == Folk.M_RETURN ? itemOf(m.item) : Items.AIR, false) : p(at, SettlerEntity.IDLE, 0.7F, Items.AIR, false);
				}
				if (m.stage >= 9)
					return null; // скінчили — розійшлися
				BlockPos here = e.blockPosition();
				int act = m.kind == Folk.M_QUARREL ? SettlerEntity.ARGUE : SettlerEntity.TALK;
				if (m.kind == Folk.M_QUARREL && m.flag(Folk.F_STOPPED))
					act = SettlerEntity.IDLE;
				return p(here, act, 0.6F, Items.AIR, false);
			}
			case Folk.M_HELP -> {
				int act = m.arg == 0 ? SettlerEntity.CHORES : m.arg;
				Item hand = act == SettlerEntity.CHOP ? Items.IRON_AXE : act == SettlerEntity.BUILD ? Items.STICK : HomeContent.broom;
				return p(me == 0 ? at.offset(1, 0, 0) : at.offset(-1, 0, 0), act, 0.75F, hand, false);
			}
			case Folk.M_WELL -> {
				return p(ring(at, me, m.size(), 1.6), m.stage == 0 ? SettlerEntity.IDLE : SettlerEntity.TALK, 0.75F, Items.BUCKET, false);
			}
			case Folk.M_COMPANY, Folk.M_CHAT -> {
				boolean bench = m.kind == Folk.M_COMPANY && m.arg == 1;
				return p(bench ? at : ring(at, me, m.size(), m.size() > 2 ? 1.7 : 1.1), SettlerEntity.TALK, 0.7F, Items.AIR, bench);
			}
			case Folk.M_TAVERN -> {
				if (m.stage == 0)
					return me == 0 ? p(at, SettlerEntity.IDLE, 0.8F, Items.AIR, false) : null;
				if (m.stage == 1)
					return walkPlan(e, m, me, other, BlockPos.of(m.route[0]));
				return p(BlockPos.of(m.route[0]).offset(me, 0, 0), SettlerEntity.DRINK, 0.7F, Items.HONEY_BOTTLE, true);
			}
			case Folk.M_DATE, Folk.M_WALK, Folk.M_CHURCH -> {
				if (m.stage == 0)
					return p(m.kind == Folk.M_CHURCH ? homePorch(s, e) : ring(at, me, 2, 1.0), SettlerEntity.IDLE, 0.75F, Items.AIR, false);
				int leg = Math.min(m.stage - 1, m.route.length - 1);
				BlockPos goal = BlockPos.of(m.route[leg]);
				if (m.flag(Folk.F_STOPPED))
					return p(me == 0 ? goal : beside(e, a != null ? a : e, 1.0), SettlerEntity.TALK, 0.6F, Items.AIR, false);
				return walkPlan(e, m, me, other, goal);
			}
			case Folk.M_KIDS -> {
				return Kids.plan(e, s, l, m, me);
			}
			case Folk.M_FETCH -> {
				if (m.stage == 0)
					return me == 0 && b != null ? p(beside(e, b, 1.3), SettlerEntity.IDLE, 0.95F, Items.AIR, false) : null;
				return walkPlan(e, m, me, other, BlockPos.of(m.route[Math.min(m.stage - 1, m.route.length - 1)]));
			}
			default -> {
				return null;
			}
		}
	}

	/** Іти вдвох: перший (a) — до мети, другий — поруч із ним (кермує companion). */
	static Plan walkPlan(SettlerEntity e, Meet m, int me, @Nullable SettlerEntity other, BlockPos goal) {
		if (me == 0 || other == null)
			return p(goal, SettlerEntity.IDLE, 0.55F, Items.AIR, false);
		return p(other.blockPosition(), SettlerEntity.IDLE, 0.6F, Items.AIR, false);
	}

	static int resHome(Settlement s, @Nullable UUID u) {
		Resident r = Folk.res(s, u);
		return r == null ? -1 : r.home;
	}

	static BlockPos homePorch(Settlement s, SettlerEntity e) {
		Resident r = s.resident(e.getUUID());
		Building b = r == null ? null : s.building(r.home);
		return b == null ? s.square() : Village.porch(b, s.culture);
	}

	static Item itemOf(String id) {
		if (id == null || id.isEmpty())
			return Items.AIR;
		Item it = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(id));
		return it == null ? Items.AIR : it;
	}

	// ================================================================== хід справи (веде a)

	/** Раз на 10 тіків для кожного селянина в справі; етапи міняє лише перший учасник. */
	static void tick(SettlerEntity e, Settlement s, ServerLevel l) {
		long now = l.getDayTime(), gt = l.getGameTime();
		Meet m = s.folk.active(e.getUUID(), now);
		if (m == null || m.index(e.getUUID()) != 0)
			return;
		SettlerEntity b = ent(l, m.b);
		if (m.stageAt == 0)
			m.stageAt = gt;
		long in = gt - m.stageAt;
		switch (m.kind) {
			case Folk.M_VISIT, Folk.M_CONSOLE -> visit(e, b, s, l, m, gt, in);
			case Folk.M_SICK -> {
				if (m.stage == 0 && b != null && e.distanceToSqr(b) < 6) {
					String line = sx(pick(e, "Як ти, {k}? Ось, гостинця тобі прине{с/сла}.", "Одужуй, {k}, ось медку — то й полегшає.",
							"Я на хвилинку, {k}. Чула{/}, нездужаєш?").replace("Чула{/}", e.female() ? "Чула" : "Чув"), e).replace("{k}", k(e, b));
					talk(e, b, line, SettlerEntity.G_NOD, pick(b, "Спасибі тобі, що не забу{в/ла}... Ох.", "Дай Боже здоров'я... Вже краще трохи."), SettlerEntity.G_NONE);
					e.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
					m.seen = true;
					stage(m, 1, gt, l, s);
				} else if (m.stage == 1 && in > 500)
					end(l, s, m, true);
				else if (m.stage == 0 && in > 1400)
					end(l, s, m, false);
			}
			case Folk.M_GRAVE -> grave(e, b, s, l, m, gt, in);
			case Folk.M_QUARREL -> Quarrels.tick(e, b, s, l, m, gt, in);
			case Folk.M_MAKEUP -> makeup(e, b, s, l, m, gt, in);
			case Folk.M_LEND, Folk.M_RETURN -> lend(e, b, s, l, m, gt, in);
			case Folk.M_HELP -> {
				if (m.stage == 0 && e.blockPosition().closerThan(m.at(), 3)) {
					m.seen = b != null && b.distanceToSqr(e) < 64;
					if (b != null && m.seen)
						talk(e, b, pick(e, "Давай-но поможу, {k}!", "А гуртом і батька легше бити — давай удвох!").replace("{k}", k(e, b)), SettlerEntity.G_WAVE,
								pick(b, "Ото спасибі, {k}! Бо сам{/а} не впораюсь.").replace("{k}", k(b, e)).replace("{/а}", b.female() ? "а" : ""), SettlerEntity.G_NOD);
					stage(m, 1, gt, l, s);
				}
			}
			case Folk.M_WELL, Folk.M_COMPANY, Folk.M_CHAT -> {
				if (m.stage == 0 && b != null && e.distanceToSqr(b) < 9) {
					m.seen = true;
					if (m.kind != Folk.M_CHAT)
						talk(e, b, sx(pick(e, "О, {k}, і ти тут! Ходи-но, щось розкажу.", "Здоров був{/а}, {k}! Давно не бачились.", "А я саме тебе виглядаю{/}, {k}!"), b)
								.replace("{/}", "").replace("{k}", k(e, b)), SettlerEntity.G_WAVE, pick(b, "Та й я рада тебе бачити!", "Здоров, здоров!"), SettlerEntity.G_NOD);
					stage(m, 1, gt, l, s);
				}
				if (m.kind == Folk.M_CHAT && m.stage == 1 && in > 700)
					end(l, s, m, true);
			}
			case Folk.M_TAVERN -> {
				if (m.stage == 0 && b != null && e.distanceToSqr(b) < 9) {
					m.seen = true;
					talk(e, b, pick(e, "Ходімо, {k}, по чарочці — день був довгий!", "{K}, а ходім до шинку, поки там гамірно!").replace("{k}", k(e, b)).replace("{K}", cap(k(e, b))),
							SettlerEntity.G_POINT, Folk.has(b, Folk.PIOUS) ? "Хіба по одній, бо жінка свариться..." : pick(b, "А ходім!", "Та можна й по одній."), SettlerEntity.G_NOD);
					stage(m, 1, gt, l, s);
				} else if (m.stage == 0 && in > 900)
					stage(m, 1, gt, l, s);
				else if (m.stage == 1 && e.blockPosition().closerThan(BlockPos.of(m.route[0]), 4))
					stage(m, 2, gt, l, s);
			}
			case Folk.M_DATE, Folk.M_WALK, Folk.M_CHURCH -> walk(e, b, s, l, m, gt, in);
			case Folk.M_FETCH -> {
				if (m.stage == 0) {
					if (b != null && e.distanceToSqr(b) < 6.5) {
						m.seen = true;
						Resident pr = s.resident(e.getUUID());
						talk(e, b, sx(pick(e, "Ось ти де! А ну додому, бо отримаєш!", "Я ж тебе по всьому селу шука{в/ла}! Марш додому!", "Хто тобі дозволив так далеко бігати, га?"), e),
								SettlerEntity.G_SCOLD, pick(b, "Ну ма-а-м, ще трішки...", "Я ж тільки до річки...", "Та я ж нічого не робив!").replace("ма-а-м", pr != null && !pr.female ? "та-а-ту" : "ма-а-м"),
								SettlerEntity.G_SHRUG);
						e.feel(Emotions.ANGER, 120);
						stage(m, 1, gt, l, s);
					} else if (b == null || in > 2400)
						end(l, s, m, false);
				} else
					walk(e, b, s, l, m, gt, in);
			}
			case Folk.M_KIDS -> Kids.tick(e, s, l, m, gt, in);
			default -> {
			}
		}
	}

	static int parseInt(String t) {
		try {
			return Integer.parseInt(t);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	static String cap(String t) {
		return t.isEmpty() ? t : Character.toUpperCase(t.charAt(0)) + t.substring(1);
	}

	/** Сказати й дочекатися відповіді: а говорить, b відповідає, коли той договорить. */
	static void talk(SettlerEntity a, @Nullable SettlerEntity b, String line, int g, @Nullable String reply, int rg) {
		a.speak(line);
		if (g != SettlerEntity.G_NONE)
			a.gesture(g);
		if (b == null)
			return;
		a.lookAtFor(b, 200);
		b.lookAtFor(a, 200);
		if (reply != null)
			b.later(SettlerEntity.talkTicks(line), rg, sx(reply, b));
	}

	// ------------------------------------------------------------------ гостини

	static void visit(SettlerEntity e, @Nullable SettlerEntity host, Settlement s, ServerLevel l, Meet m, long gt, long in) {
		boolean console = m.kind == Folk.M_CONSOLE;
		switch (m.stage) {
			case 0 -> {
				// дійшов до ґанку — постукав
				if (e.blockPosition().closerThan(m.at(), 2.2)) {
					e.gesture(SettlerEntity.G_KNOCK);
					l.playSound(null, m.at(), SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 0.8F, 0.9F);
					e.later(14, SettlerEntity.G_NONE, null);
					e.speak(console ? "Тук-тук... Можна? Я на хвилинку." : pick(e, "Тук-тук! Є хто вдома?", "Господарі! Відчиняйте, гості прийшли!", "Тук-тук... Чи не спите?"));
					stage(m, 1, gt, l, s);
				} else if (in > 1600)
					end(l, s, m, false);
			}
			case 1 -> {
				// господар іде до дверей; як нема — постояти й піти
				if (host != null && host.distanceToSqr(e) < 9) {
					m.seen = true;
					String hi = console ? pick(host, "Заходь, {k}... Спасибі, що прийш{ов/ла}.", "Ох, {k}... Заходь, сідай.")
							: Folk.has(host, Folk.RESERVED) ? pick(host, "А, це ти, {k}. Ну, заходь.") : pick(host, "Заходь, {k}, гостем будеш!", "О, яка радість! Заходь, сідай до столу!", "Прошу до хати, {k}!");
					hi = sx(hi.replace("{k}", k(host, e)).replace("{ов/ла}", e.female() ? "ла" : "ов"), host);
					talk(host, e, hi, SettlerEntity.G_WAVE, console ? "Тримайся, {k}. Ми всі з тобою.".replace("{k}", k(e, host)) : pick(e, "Дякую! Я ненадовго.", "Та я на хвилинку..."), SettlerEntity.G_NOD);
					stage(m, 2, gt, l, s);
				} else if (in > (host == null ? 160 : 520)) {
					e.speak(pick(e, "Нема нікого... Ну, то іншим разом.", "Мабуть, у полі ще. Прийду завтра."));
					e.gesture(SettlerEntity.G_SHRUG);
					end(l, s, m, false);
				} else if (in >= 200 && in < 210)
					e.gesture(SettlerEntity.G_KNOCK);
			}
			case 2 -> {
				// за столом: балачки (смолток сам), згодом господар пригощає
				if (in > 500 && host != null && !console) {
					String treat = pick(host, "Пригощайся, {k}, — вареники ще гарячі!", "Ось борщику з'їж, не соромся.", "Та їж, їж, бо худ{ий/а} як тріска!").replace("{k}", k(host, e))
							.replace("{ий/а}", e.female() ? "а" : "ий");
					talk(host, e, treat, SettlerEntity.G_POINT, pick(e, "Ой, дякую, смакота!", "Та я ж ненадовго... Ну хіба трішки!"), SettlerEntity.G_NOD);
					stage(m, 3, gt, l, s);
				} else if (gt - m.stageAt > 1200)
					stage(m, 4, gt, l, s);
			}
			case 3 -> {
				if (in > 420)
					stage(m, 4, gt, l, s);
			}
			case 4 -> {
				if (!m.flag(Folk.F_GIVEN)) {
					m.flags |= Folk.F_GIVEN;
					if (host != null)
						talk(e, host, pick(e, "Ну, спасибі за хліб-сіль! Піду вже.", "Дякую за гостину, {k}. Заходьте й ви!").replace("{k}", k(e, host)), SettlerEntity.G_HAT,
								pick(host, "Іди здоров, приходь ще!", "З Богом! Не забувай дороги."), SettlerEntity.G_WAVE);
				}
				if (in > 120)
					end(l, s, m, true);
			}
			default -> end(l, s, m, true);
		}
		if (m.stage >= 2 && host == null && in > 200)
			end(l, s, m, true);
	}

	// ------------------------------------------------------------------ цвинтар

	static void grave(SettlerEntity e, @Nullable SettlerEntity b, Settlement s, ServerLevel l, Meet m, long gt, long in) {
		Resident dead = null;
		Ancestors.Anc anc = m.item.startsWith("anc:") ? Ancestors.get(s, parseInt(m.item.substring(4))) : null;
		if (anc == null)
			try {
				dead = s.resident(UUID.fromString(m.item));
			} catch (IllegalArgumentException ignored) {
			}
		switch (m.stage) {
			case 0 -> {
				if (e.blockPosition().closerThan(m.at(), 2.6)) {
					m.seen = true;
					stage(m, 1, gt, l, s);
				} else if (in > 1600)
					end(l, s, m, false);
			}
			case 1 -> {
				if (in > 260) {
					// прибрали — тепер постояти й поговорити з покійним
					String nm = dead == null ? anc == null ? "" : anc.name().split(" ")[0] : dead.name;
					Resident me = s.resident(e.getUUID());
					Resident dr = dead;
					int kin = me != null && dr != null ? s.folk.kin(s, me, dr) : Folk.STRANGER;
					String who = anc != null ? (anc.female() ? "бабусю " : "діду ") + nm : kin == Folk.SPOUSE ? (dr.female ? "голубко моя" : "соколе мій") : kin == Folk.CHILD || kin == Folk.GRANDCHILD ? (dr.female ? "мамо" : "тату")
							: kin == Folk.PARENT ? (dr.female ? "доню" : "синку") : nm;
					String news = newsFor(e, s, l);
					e.speak(sx(pick(e, "Ось і прийш{ов/ла} я до тебе, " + who + "... ", "Здрастуй, " + who + ". Прибра{в/ла} тобі тут... ") + news, e));
					e.feel(Emotions.CRY, 200);
					if (b != null)
						b.later(SettlerEntity.talkTicks(news) + 40, SettlerEntity.G_CROSS, null);
					stage(m, 2, gt, l, s);
				}
			}
			case 2 -> {
				if (in > 380) {
					e.gesture(SettlerEntity.G_CROSS);
					e.speak(pick(e, "Царство тобі небесне... Спи спокійно.", "Земля тобі пухом. Прийду ще."));
					stage(m, 3, gt, l, s);
				}
			}
			default -> {
			}
		}
	}

	/** Що розповісти покійному: справжня свіжа новина села (з того, що сам знає), або про родину. */
	static String newsFor(SettlerEntity e, Settlement s, ServerLevel l) {
		long day = Village.day(l);
		for (Folk.Event ev : s.folk.events)
			if (day - ev.day() <= 3 && (ev.kind() == Folk.E_ENGAGED || ev.kind() == Folk.E_MAKEUP || ev.kind() == Folk.E_HELP))
				return "А в нас новина: " + Character.toLowerCase(ev.text().charAt(0)) + ev.text().substring(1);
		if (!e.news.isEmpty()) {
			Gossip.News n = e.news.get(e.getRandom().nextInt(e.news.size()));
			return "А в селі... " + n.text();
		}
		return pick(e, "Усе в нас по-старому: робота та й робота.", "Онуки ростуть — тебе згадують.", "Хліб цього року вродив, слава Богу.");
	}

	// ------------------------------------------------------------------ примирення, позика

	static void makeup(SettlerEntity e, @Nullable SettlerEntity b, Settlement s, ServerLevel l, Meet m, long gt, long in) {
		if (m.stage == 0) {
			if (b != null && e.distanceToSqr(b) < 6.5) {
				m.seen = true;
				Folk.Bond hurt = s.folk.bond(s, m.b, m.a);
				boolean yes = hurt.grudge < 50 || Folk.has(b, Folk.KIND) || Folk.has(b, Folk.PIOUS) && hurt.grudge < 70;
				String ask = sx(pick(e, "{K}... Прости мені. Погарячку{вав/вала} я тоді.", "Не тримай зла, {k}. Ось, гостинця тобі. Мир?", "Годі нам дутися, {k}. Що було — те минуло."), e)
						.replace("{вав/вала}", e.female() ? " наговорила" : " наговорив").replace("{k}", k(e, b)).replace("{K}", cap(k(e, b)));
				talk(e, b, ask, SettlerEntity.G_NOD, null, 0);
				int t = SettlerEntity.talkTicks(ask);
				if (yes) {
					m.flags |= Folk.F_GIVEN;
					b.later(t, SettlerEntity.G_HUG, sx(pick(b, "Та що там... Мир, {k}!", "Ех, і я не без гріха. Мир!").replace("{k}", k(b, e)), b));
					e.later(t + 6, SettlerEntity.G_HUG, null);
					b.feel(Emotions.JOY, 200);
					e.feel(Emotions.JOY, 200);
					e.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				} else {
					m.flags |= Folk.F_REFUSED;
					b.later(t, SettlerEntity.G_DISMISS, sx(pick(b, "Іди собі. Не забу{в/ла} я.", "Ні вже. Таке не прощають так швидко."), b));
					e.later(t + SettlerEntity.talkTicks("Іди собі. Не забув я."), SettlerEntity.G_SHRUG, null);
				}
				stage(m, 1, gt, l, s);
			} else if (in > 1500)
				end(l, s, m, false);
		} else if (m.stage == 1 && in > 260) {
			end(l, s, m, true);
			m.stage = 9;
		}
	}

	static void lend(SettlerEntity e, @Nullable SettlerEntity b, Settlement s, ServerLevel l, Meet m, long gt, long in) {
		String what = Folk.itemName(m.item);
		if (m.stage == 0) {
			if (b != null && e.distanceToSqr(b) < 6.5) {
				m.seen = true;
				if (m.kind == Folk.M_RETURN) {
					talk(e, b, pick(e, "Ось, вертаю " + what + ". Дякую, {k}, виручи{в/ла}!").replace("{k}", k(e, b)).replace("{в/ла}", b.female() ? "ла" : "в"), SettlerEntity.G_NOD,
							pick(b, "Нема за що! Як треба — приходь.", "От і добре, що не забу{в/ла}."), SettlerEntity.G_NOD);
					e.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
				} else {
					Folk.Bond trust = s.folk.bond(s, m.b, m.a);
					boolean give = trust.like >= 10 && trust.grudge < 30 && !(Folk.has(b, Folk.ENVIOUS) && trust.like < 40);
					String ask = pick(e, "{K}, позич-но " + what + " до завтра, бо мо{є/я} зламалось.", "Виручи, {k}: дай " + what + " на день, верну!").replace("{k}", k(e, b))
							.replace("{K}", cap(k(e, b))).replace("{є/я}", "є");
					talk(e, b, ask, SettlerEntity.G_SCRATCH, null, 0);
					int t = SettlerEntity.talkTicks(ask);
					if (give) {
						m.flags |= Folk.F_GIVEN;
						b.later(t, SettlerEntity.G_NOD, pick(b, "Бери, тільки ж верни!", "Та бери, бери. Завтра щоб було!"));
						Item it = itemOf(m.item);
						e.later(t + 30, SettlerEntity.G_NONE, null);
						e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(it));
					} else {
						m.flags |= Folk.F_REFUSED;
						b.later(t, SettlerEntity.G_SHRUG, pick(b, "Ой, нема, самому треба.", "Та де там, у мене й самого зламане."));
					}
				}
				stage(m, 1, gt, l, s);
			} else if (in > 1500)
				end(l, s, m, false);
		} else if (m.stage == 1 && in > 200) {
			end(l, s, m, true);
			m.stage = 9;
		}
	}

	// ------------------------------------------------------------------ прогулянка, побачення, до церкви за руку

	static void walk(SettlerEntity e, @Nullable SettlerEntity b, Settlement s, ServerLevel l, Meet m, long gt, long in) {
		if (m.stage == 0) {
			if (b != null && e.distanceToSqr(b) < 6.5) {
				m.seen = true;
				if (m.kind == Folk.M_CHURCH)
					talk(e, b, pick(e, "Ходімо до церкви, дитино, дай рученьку.", "Ну, ходи, бо спізнимось. Давай руку."), SettlerEntity.G_NONE, null, 0);
				else if (m.arg == 1 && b.child())
					talk(e, b, pick(e, "Збирайся, підемо на ярмарок! Дай рученьку, бо загубишся.", "Ходімо на ярмарок, глянемо, що там продають."), SettlerEntity.G_WAVE,
							pick(b, "Ура, ярмарок!", "А купиш мені щось?"), SettlerEntity.G_LAUGH);
				else if (s.folk.lovers(s, m.a, m.b)) {
					talk(e, b, pick(e, "Ось і ти, серденько!", "Чекаю, чекаю... Нарешті!"), SettlerEntity.G_HUG, pick(b, "Та я ж бігла{/}!", "А ось і я!").replace("{/}", ""), SettlerEntity.G_HUG);
					e.feel(Emotions.JOY, 300);
					b.feel(Emotions.JOY, 300);
				} else
					talk(e, b, pick(e, "Пройдемось, {k}? Вечір який гарний.", "Підемо, глянемо, що там біля церкви?").replace("{k}", k(e, b)), SettlerEntity.G_WAVE,
							pick(b, "А чого ж, пройдемось.", "Та можна."), SettlerEntity.G_NOD);
				stage(m, 1, gt, l, s);
			} else if (in > 1600 || b == null && in > 200)
				end(l, s, m, false);
			return;
		}
		if (b == null) {
			end(l, s, m, true);
			return;
		}
		int leg = m.stage - 1;
		if (leg >= m.route.length) {
			// дійшли: попрощатися
			if (m.kind != Folk.M_CHURCH && m.kind != Folk.M_FETCH && !m.flag(Folk.F_GIVEN)) {
				m.flags |= Folk.F_GIVEN;
				boolean love = s.folk.lovers(s, m.a, m.b);
				talk(e, b, love ? pick(e, "До завтра, серденько...", "Іди вже, бо мати сваритиметься.") : pick(e, "Ну, бувай здоров{/а}! Гарно погуляли.").replace("{/а}", b.female() ? "а" : ""),
						love ? SettlerEntity.G_HUG : SettlerEntity.G_WAVE, love ? "До завтра..." : "Бувай!", love ? SettlerEntity.G_HUG : SettlerEntity.G_WAVE);
			}
			if (in > 100 || m.kind == Folk.M_CHURCH || m.kind == Folk.M_FETCH)
				end(l, s, m, true);
			return;
		}
		BlockPos goal = BlockPos.of(m.route[leg]);
		if (m.flag(Folk.F_STOPPED)) {
			// постояли біля гарного місця — ідуть далі
			if (in > 300) {
				m.flags &= ~Folk.F_STOPPED;
				stage(m, m.stage + 1, gt, l, s);
			}
			return;
		}
		if (e.blockPosition().closerThan(goal, 2.8)) {
			if (m.kind == Folk.M_CHURCH || m.kind == Folk.M_FETCH || leg == m.route.length - 1)
				stage(m, m.stage + 1, gt, l, s);
			else {
				m.flags |= Folk.F_STOPPED;
				m.stageAt = gt;
				e.setHand(-1);
				b.setHand(-1);
				if (m.arg == 1)
					fairStop(e, b, s, l, m);
				e.replanNow();
				b.replanNow();
			}
		} else if (in > 2400)
			stage(m, m.stage + 1, gt, l, s); // не дійшли за довго — до наступного місця
	}

	/** Біля ятки на ярмарку: мале просить гостинця, хлопець дарує дівчині стрічку чи квітку. */
	static void fairStop(SettlerEntity e, SettlerEntity b, Settlement s, ServerLevel l, Meet m) {
		long day = Village.day(l);
		if (b.child()) {
			String ask = pick(b, "{M}, купи мені півника на паличці!", "{M}, а купи свищика глиняного!", "Ну купи-и, ну будь ласочка!").replace("{M}", e.female() ? "Мамо" : "Тату");
			boolean yes = Folk.has(e, Folk.KIND) || !Folk.has(e, Folk.LAZY) && Math.floorMod(Village.hash(e.getUUID()) + m.stage + (int) day, 3) != 0;
			talk(b, e, ask, SettlerEntity.G_POINT, yes ? pick(e, "Ну добре, тримай. Тільки не замажся!", "На вже, на, щебетухо.") : pick(e, "Не можна, грошей обмаль.", "Досить тобі солодкого!"),
					yes ? SettlerEntity.G_NOD : SettlerEntity.G_SCOLD);
			if (yes) {
				b.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.COOKIE));
				b.later(SettlerEntity.talkTicks(ask) + 40, SettlerEntity.G_LAUGH, "Ура-а!");
				b.feel(Emotions.JOY, 200);
			} else
				b.later(SettlerEntity.talkTicks(ask) + 40, SettlerEntity.G_NONE, null);
			return;
		}
		if ((m.flags & 512) != 0)
			return;
		m.flags |= 512;
		String give = pick(e, "Глянь, яка стрічка — якраз до твоїх кіс!", "Ось тобі, серденько, намисто. Носи на здоров'я.", "А це тобі — пряник, бо ти в мене солодка.");
		talk(e, b, give, SettlerEntity.G_HEART, pick(b, "Ой, та навіщо ж... Дякую!", "Яка краса! Дякую тобі!"), SettlerEntity.G_HUG);
		e.later(SettlerEntity.talkTicks(give) + 6, SettlerEntity.G_HUG, null);
		b.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(give.contains("пряник") ? Items.COOKIE : Items.RED_DYE));
		b.feel(Emotions.JOY, 300);
		s.folk.affect(s, m.a, m.b, 2, 4, 0, Folk.E_GIFT, day, true);
		s.folk.event(l, s, Folk.E_GIFT, m.a, m.b, Gossip.GLAD, e.getName().getString() + " на ярмарку купив " + b.getName().getString() + " гостинця. Ото любов!", e.position());
	}

	// ================================================================== хода поруч (керування щотіку)

	/**
	 * Двоє йдуть разом: перший — своїм шляхом, але чекає, як другий відстав; другий — тримається поруч, тим самим кроком.
	 * Близько — беруться за руки, далеко чи перешкода між ними — руки пускають. true — рух цього тіку вже задано.
	 */
	static boolean companion(SettlerEntity e, Plan plan) {
		if (!(e.level() instanceof ServerLevel l) || e.isPassenger())
			return false;
		Settlement s = e.settlement();
		if (s == null)
			return false;
		Meet m = s.folk.active(e.getUUID(), l.getDayTime());
		if (m == null) {
			e.setHand(-1);
			return false;
		}
		if (m.kind == Folk.M_KIDS)
			return Kids.steer(e, s, l, m, plan);
		boolean moving = (m.kind == Folk.M_DATE || m.kind == Folk.M_WALK || m.kind == Folk.M_CHURCH || m.kind == Folk.M_FETCH) && m.stage >= 1 && !m.flag(Folk.F_STOPPED) && m.stage - 1 < m.route.length
				|| m.kind == Folk.M_TAVERN && m.stage == 1;
		if (!moving || m.b == null) {
			e.setHand(-1);
			return false;
		}
		int me = m.index(e.getUUID());
		SettlerEntity o = ent(l, me == 0 ? m.b : m.a);
		if (o == null) {
			e.setHand(-1);
			return false;
		}
		double d = e.distanceTo(o);
		boolean hands = m.flag(Folk.F_HANDS) && d < 1.9 && Math.abs(e.getY() - o.getY()) < 0.6 && e.hasLineOfSight(o);
		// за руку: сторона — та, де партнер (зліва чи справа від мене за напрямом руху)
		if (hands) {
			float yaw = e.getYRot() * Mth.DEG_TO_RAD;
			double rx = -Math.cos(yaw), rz = -Math.sin(yaw); // праворуч від погляду
			boolean right = (o.getX() - e.getX()) * rx + (o.getZ() - e.getZ()) * rz > 0;
			e.setHand(o.getId() << 1 | (right ? 1 : 0));
		} else
			e.setHand(-1);
		if (me == 0) {
			// провідник: другий відстав — зачекати (повернувшись до нього)
			if (d > 3.2) {
				e.getNavigation().stop();
				e.getLookControl().setLookAt(o, 30F, 30F);
				e.act(SettlerEntity.IDLE);
				return true;
			}
			if (e.getNavigation().isDone() || e.tickCount % 30 == 0) {
				BlockPos g = plan.pos();
				e.getNavigation().moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, hands ? 0.5 : 0.55);
			}
			e.act(SettlerEntity.IDLE);
			return true;
		}
		// той, хто поруч: точка збоку від провідника, на півкроку позаду; тим самим кроком
		if (e.tickCount % 6 == 0) {
			Vec3 look = Vec3.directionFromRotation(0, o.getYRot());
			double sx = -look.z, sz = look.x;
			double side = (e.getX() - o.getX()) * sx + (e.getZ() - o.getZ()) * sz >= 0 ? 1 : -1;
			double tx = o.getX() + sx * side * 0.95 - look.x * 0.15, tz = o.getZ() + sz * side * 0.95 - look.z * 0.15;
			double sp = o.getDeltaMovement().horizontalDistance() > 0.02 ? (d > 2.2 ? 0.75 : 0.55) : 0.4;
			if (d < 1.1 && o.getNavigation().isDone())
				e.getNavigation().stop();
			else
				e.getNavigation().moveTo(tx, o.getY(), tz, sp);
		}
		e.act(SettlerEntity.IDLE);
		return true;
	}

	// ================================================================== батьки шукають малого

	/** Раз на 5 с для дорослих: моя дитина забігла далеко за село (чи вже смеркає, а її нема) — піти й привести за руку. */
	static void parentWatch(SettlerEntity e, Settlement s, ServerLevel l) {
		if (e.child() || e.elder() || e.isPassenger())
			return;
		long now = l.getDayTime();
		int h = Village.hour(l);
		if (h < 6 || h >= 22 || s.folk.active(e.getUUID(), now) != null)
			return;
		Resident me = s.resident(e.getUUID());
		if (me == null)
			return;
		for (Resident k : s.residents) {
			if (!k.child || k.dead || k.home != me.home || s.folk.kin(s, me, k) != Folk.PARENT)
				continue;
			SettlerEntity kid = ent(l, k.uuid);
			if (kid == null || kid.isPassenger() || kid.lostChild() || s.folk.active(k.uuid, now) != null)
				continue;
			boolean far = !kid.blockPosition().closerThan(s.square(), s.radius + 10);
			boolean late = h >= 20 && kid.distanceToSqr(e) > 40 * 40;
			if (!far && !late || !e.blockPosition().closerThan(kid.blockPosition(), 96))
				continue;
			// хто з батьків вільний — той і йде (мати частіше)
			Meet m = s.folk.add(Folk.M_FETCH, e.getUUID(), k.uuid, kid.blockPosition(), now, now + 3000);
			m.flags |= Folk.F_HANDS;
			m.route = new long[] {homePorch(s, e).asLong()};
			e.speak(sx(pick(e, "А де це мала дитина поділась? Піду пошукаю.", "Знов десь утік{/ла}... Ох, я ж тобі!").replace("{/ла}", k.female ? "ла" : ""), e));
			e.replanNow();
			return;
		}
	}

	// ================================================================== бійка: роззяви, хто розбороняє, хто тікає

	/** Не учасник, а поруч б'ються: боязкий — геть, друг одного з них чи староста — розбороняти, решта — дивитися здалеку. */
	@Nullable
	static Plan brawlWatch(SettlerEntity e, Settlement s, ServerLevel l) {
		if (e.child() && !Folk.has(e, Folk.COWARD))
			return null;
		long now = l.getDayTime();
		for (Meet m : s.folk.meets) {
			if (m.kind != Folk.M_QUARREL || m.done || m.stage < 2 || m.stage >= 9 || now >= m.until || m.flag(Folk.F_STOPPED))
				continue;
			BlockPos at = m.at();
			if (!e.blockPosition().closerThan(at, 18))
				continue;
			if (Folk.has(e, Folk.COWARD) || e.child()) {
				Resident r = s.resident(e.getUUID());
				Building hb = r == null ? null : s.building(r.home);
				return hb == null ? null : p(Village.inside(hb, s.culture), SettlerEntity.FEAR, 1.2F, Items.AIR, false);
			}
			if (Quarrels.peacemaker(e, s, m))
				return p(at, SettlerEntity.IDLE, 1.0F, Items.AIR, false);
			int i = Math.floorMod(e.getId(), 8);
			return p(ring(at, i, 8, 4.5), SettlerEntity.IDLE, 0.8F, Items.AIR, false);
		}
		return null;
	}

	// ================================================================== зустріч на вулиці

	/**
	 * Двоє зустрілися на вулиці (раз на день кожна пара): вороги — відвертаються чи зиркнуть; закохані — обіймуться; мала
	 * дитина біжить до матері; приятелі — вітаються тепло, часом спиняються побалакати чи кличуть у гості (і справді
	 * приходять). true — зустріч оброблено (звичайне привітання не потрібне).
	 */
	static boolean encounter(SettlerEntity me, SettlerEntity o, ServerLevel l) {
		Settlement s = me.settlement();
		if (s == null || o.settlement() != s)
			return false;
		Resident rm = s.resident(me.getUUID()), ro = s.resident(o.getUUID());
		if (rm == null || ro == null || rm.dead || ro.dead)
			return false;
		Folk f = s.folk;
		long now = l.getDayTime(), day = Village.day(l);
		Folk.Bond mine = f.bond(s, me.getUUID(), o.getUUID()), theirs = f.bond(s, o.getUUID(), me.getUUID());
		int kin = f.kin(s, rm, ro);
		me.lookAtFor(o, 50);
		// вороги: не вітаються
		if (f.enemies(s, me.getUUID(), o.getUUID())) {
			if (Folk.has(me, Folk.HOTHEAD) && me.getRandom().nextInt(3) == 0) {
				me.gesture(SettlerEntity.G_DISMISS);
				me.speak(pick(me, "Хм.", "Тьху.", "Ходять тут всякі..."));
				me.feel(Emotions.ANGER, 80);
			} else
				me.gesture(SettlerEntity.G_LOOK);
			if (f.enemies(s, o.getUUID(), me.getUUID()))
				o.later(20, SettlerEntity.G_DISMISS, null);
			return true;
		}
		// закохані й подружжя (не вдома за столом) — обійнятися
		if (f.lovers(s, me.getUUID(), o.getUUID()) && !rm.elder && me.activity() != SettlerEntity.WORK) {
			talk(me, o, kin == Folk.SPOUSE ? pick(me, "О, моя{/й} хороша{/ий}!", "А я саме про тебе думав{/ла}!") : pick(me, "Серденько!", "Ой, це ти!"), SettlerEntity.G_HUG,
					pick(o, "Та ось і я!", "Скучив{/ла}?"), SettlerEntity.G_HUG);
			me.feel(Emotions.JOY, 120);
			o.feel(Emotions.JOY, 120);
			fix(me, o);
			return true;
		}
		// мала дитина — до батька чи матері
		if (kin == Folk.CHILD && me.child() || kin == Folk.GRANDCHILD && me.child()) {
			talk(me, o, kin == Folk.CHILD ? (ro.female ? "Мамо! Мамо!" : "Тату! Тату!") : (ro.female ? "Бабусю!" : "Дідусю!"), SettlerEntity.G_HUG,
					pick(o, "Ох ти ж моє сонечко!", "А де ж це ти бігаєш, га?"), SettlerEntity.G_HUG);
			me.feel(Emotions.JOY, 100);
			return true;
		}
		// дитина боїться суворого дорослого — тихенько оминає
		if (me.child() && mine.fear >= 25) {
			me.gesture(SettlerEntity.G_GASP);
			me.feel(Emotions.CRY, 40);
			return true;
		}
		if (me.child() || o.child() || mine.like < 40 || kin != Folk.STRANGER)
			return false;
		// приятелі: тепле слово, часом — спинитися побалакати чи покликати в гості
		Plan cur = me.currentPlan();
		boolean busy = cur != null && (cur.act() == SettlerEntity.WORK || cur.act() == SettlerEntity.BUILD || cur.act() == SettlerEntity.SELL || cur.act() == SettlerEntity.PRAY);
		int h = Village.hour(l);
		int stop = (Folk.has(me, Folk.SOCIABLE) ? 30 : 15) + (Folk.has(me, Folk.LAZY) ? 15 : 0) - (Folk.has(me, Folk.DILIGENT) ? 12 : 0) + (mine.like - 40) / 3;
		if (busy && Folk.has(me, Folk.DILIGENT))
			stop = 0;
		int roll = Math.floorMod(Village.hash(me.getUUID()) ^ Village.hash(o.getUUID()) ^ (int) day * 31, 100);
		if (roll < stop && f.free(me.getUUID(), now, now + 800) && f.free(o.getUUID(), now, now + 800) && f.active(o.getUUID(), now) == null) {
			BlockPos mid = BlockPos.containing((me.getX() + o.getX()) / 2, me.getY(), (me.getZ() + o.getZ()) / 2);
			Meet m = f.add(Folk.M_CHAT, me.getUUID(), o.getUUID(), mid, now, now + 800);
			m.stage = 1;
			m.stageAt = l.getGameTime();
			m.seen = true;
			talk(me, o, sx(pick(me, "О, {n}! Стривай, стривай, щось розкажу!", "{n}! Куди це так поспішаєш?", "Здоров був{/а}, {n}! Як ся маєш?"), o).replace("{n}", ro.name), SettlerEntity.G_WAVE,
					busy && Folk.has(o, Folk.DILIGENT) ? "Та хіба на хвилинку, бо робота стоїть..." : pick(o, "Та потрохи, слава Богу!", "О, здоров! Ну, кажи."), SettlerEntity.G_NOD);
			me.replanNow();
			o.replanNow();
			return true;
		}
		// запрошення в гості — справжнє: призначається на вечір, і гість таки прийде
		if (h < 16 && Folk.has(me, Folk.SOCIABLE) && roll < stop + 12) {
			Building hb = s.building(rm.home);
			long from = Folk.at(day, 18, 20), until = from + 1500;
			if (hb != null && Village.isHouse(hb.type()) && f.free(me.getUUID(), from, until) && f.free(o.getUUID(), from, until)) {
				boolean yes = !Folk.has(o, Folk.RESERVED) && !Folk.has(o, Folk.LONER) && theirs.like >= 25;
				String inv = pick(me, "Заходь увечері до нас, {k}, — вареників наліпимо!", "{K}, приходь сьогодні на вечерю, посидимо!").replace("{k}", k(me, o)).replace("{K}", cap(k(me, o)));
				talk(me, o, inv, SettlerEntity.G_WAVE, yes ? pick(o, "Прийду, дякую!", "О, то я неодмінно!") : pick(o, "Та якось іншим разом, роботи багато.", "Подивимось..."),
						yes ? SettlerEntity.G_NOD : SettlerEntity.G_SHRUG);
				if (yes)
					f.add(Folk.M_VISIT, o.getUUID(), me.getUUID(), Village.porch(hb, s.culture), from, until);
				return true;
			}
		}
		return false;
	}

	/** Обоє зупиняються на мить — повертаються одне до одного. */
	static void fix(SettlerEntity a, SettlerEntity b) {
		a.getNavigation().stop();
		b.getNavigation().stop();
		a.lookAtFor(b, 60);
		b.lookAtFor(a, 60);
	}

	/** Жителі, що в справі разом зі мною (щоб не ставити в розмову з чужими). */
	static boolean together(Settlement s, long now, SettlerEntity a, SettlerEntity b) {
		Meet m = s.folk.active(a.getUUID(), now);
		return m != null && m.has(b.getUUID());
	}

	static List<SettlerEntity> near(ServerLevel l, BlockPos at, double r) {
		return l.getEntitiesOfClass(SettlerEntity.class, new net.minecraft.world.phys.AABB(at).inflate(r), x -> !x.ghost() && !x.corpse());
	}
}
