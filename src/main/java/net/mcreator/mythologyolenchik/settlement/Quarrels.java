package net.mcreator.mythologyolenchik.settlement;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.Folk.Meet;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Сварка з причиною: той, хто має образу, сам іде до кривдника й висловлює, що наболіло (неповернене, ревнощі, межа,
 * заздрість), той відгризається. Запальні можуть штурхнутися й побитися — без смертей: кулаками й штовханами. Збираються
 * роззяви, боягузи тікають, друзі чи староста розбороняють.
 */
final class Quarrels {
	private Quarrels() {
	}

	private static final String[][] OPEN = {
			// борг
			{"Ти коли вже вернеш, що позичав{/ла}, га?", "Совісті в тебе нема — взя{в/ла} й не віддаєш!"},
			// ревнощі
			{"Чого це ти коло неї крутишся, га?!", "Ще раз побачу тебе з ним{/нею} — пожалкуєш!"},
			// межа, худоба
			{"Твоя худоба знов мені город потолочила!", "Ти тин на мою землю пересунув{/ла}, я все бачу!"},
			// заздрість
			{"Ич, розжи{вся/лася}! А звідки, питається?", "Гордий{/а} став{/ла}, як забагатів{/ла}!"},
			// старе
			{"Знов ти мені на очі лізеш!", "Я тобі ще того не забу{в/ла}!"}};
	private static final String[] BACK = {"Та йди ти!", "Сам{/а} такий{/а}!", "Ото ще, вигадав{/ла}!", "Не кричи на мене посеред вулиці!", "Ти краще на себе подивись!",
			"Чого присікався{/лася}?"};
	private static final String[] HOT = {"Ану повтори!", "Ось я тобі зараз!", "Ах ти ж!..", "Тримайте мене, бо як дам!"};

	static int cause(Settlement s, Meet m) {
		Folk.Bond x = s.folk.bond(s, m.a, m.b);
		return switch (x.cause) {
			case Folk.E_DEBT -> 0;
			case Folk.E_JEALOUS -> 1;
			case Folk.E_BRAWL, Folk.E_QUARREL -> 4;
			default -> x.envy >= 40 ? 3 : 2;
		};
	}

	static void tick(SettlerEntity a, @Nullable SettlerEntity b, Settlement s, ServerLevel l, Meet m, long gt, long in) {
		if (b == null) {
			if (m.stage == 0 && in > 300 || m.stage > 0)
				Meets.end(l, s, m, m.stage > 0);
			return;
		}
		switch (m.stage) {
			case 0 -> {
				if (a.distanceToSqr(b) < 7) {
					m.seen = true;
					m.pos = a.blockPosition().asLong();
					String line = Meets.sx(Meets.pick(a, OPEN[cause(s, m)]), a);
					Meets.talk(a, b, line, SettlerEntity.G_FIST, Meets.sx(Meets.pick(b, BACK), b), SettlerEntity.G_DISMISS);
					a.feel(Emotions.ANGER, 400);
					b.feel(Emotions.ANGER, 400);
					m.arg = 0;
					Meets.stage(m, 1, gt, l, s);
				} else if (in > 1500)
					Meets.end(l, s, m, false);
			}
			case 1 -> {
				// перегризаються по черзі; у місті сходяться роззяви
				if (in % 40 == 0)
					CityEvents.quarrel(l, s, m.id, m.at(), a, b, false);
				if (in / 90 > m.arg && a.speech().isEmpty() && b.speech().isEmpty()) {
					m.arg++;
					boolean mine = (m.arg & 1) == 0;
					SettlerEntity who = mine ? a : b, to = mine ? b : a;
					String line = Meets.sx(Meets.pick(who, m.arg > 2 && hot(s, who, to) ? HOT : mine ? OPEN[cause(s, m)] : BACK), who);
					Meets.talk(who, to, line, mine ? SettlerEntity.G_POINT : SettlerEntity.G_DISMISS, null, 0);
				}
				if (m.arg >= 4 && in > 420) {
					boolean fight = hot(s, a, b) && Math.floorMod(Village.hash(a.getUUID()) + (int) Village.day(l), 100) < 45 && !a.elder() && !b.elder();
					if (fight) {
						a.gesture(SettlerEntity.G_SHOVE);
						push(a, b, 0.45);
						l.playSound(null, b.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 0.7F, 1F);
						m.flags |= Folk.F_BRAWL;
						Gossip.witness(l, a.position(), 16, "brawl" + m.id, a.getName().getString() + " з " + b.getName().getString() + " побилися посеред вулиці!", Gossip.SHOCK);
						Meets.stage(m, 2, gt, l, s);
					} else {
						Meets.talk(a, b, Meets.sx(Meets.pick(a, "Ще побачимо!", "Тьху на тебе!", "Знати тебе не хочу!"), a), SettlerEntity.G_DISMISS, null, 0);
						Meets.stage(m, 9, gt, l, s);
					}
				}
			}
			case 2 -> {
				// бійка: кулаки й штовхани, без каліцтв; хтось розбороняє — розходяться
				if (in % 20 == 0 && !m.flag(Folk.F_STOPPED))
					CityEvents.quarrel(l, s, m.id, m.at(), a, b, true);
				if (m.flag(Folk.F_STOPPED)) {
					if (in > 120)
						Meets.stage(m, 9, gt, l, s);
					return;
				}
				for (SettlerEntity x : Meets.near(l, m.at(), 3.5))
					if (x != a && x != b && peacemaker(x, s, m)) {
						m.flags |= Folk.F_STOPPED;
						m.stageAt = gt;
						x.speak(CityWatch.isGuard(x) ? Meets.pick(x, "Іменем міста — розійдись! Ще раз побачу — обоє в холодну!", "Ану розняли руки! Тут вам не шинок за брамою.")
								: Meets.pick(x, "Годі вам! Розійдіться, люди добрі!", "А ну, розступіться! Що це за неподобство?", "Схаменіться! Сусіди ж!"));
						x.gesture(SettlerEntity.G_SCOLD);
						a.later(40, SettlerEntity.G_DISMISS, Meets.sx("Та він{/вона} перш{ий/а} почав{/ла}!", b).replace("він{/вона}", b.female() ? "вона" : "він"));
						a.replanNow();
						b.replanNow();
						return;
					}
				if (gt % 20 < 10) {
					SettlerEntity hit = (gt / 20 & 1) == 0 ? a : b, got = hit == a ? b : a;
					hit.lookAtFor(got, 40);
					hit.swing(InteractionHand.MAIN_HAND);
					hit.gesture(SettlerEntity.G_FIST);
					if (hit.distanceToSqr(got) < 4.5) {
						push(hit, got, 0.25);
						l.playSound(null, got.blockPosition(), SoundEvents.PLAYER_ATTACK_WEAK, SoundSource.NEUTRAL, 0.6F, 0.9F + l.random.nextFloat() * 0.2F);
					} else
						hit.getNavigation().moveTo(got, 0.9);
				}
				if (in > 320) {
					Meets.talk(a, b, Meets.sx(Meets.pick(a, "Тьху на тебе! Ще пожалкуєш!", "Ну, дістане{ш}... Іди геть!"), a).replace("{ш}", "ш"), SettlerEntity.G_DISMISS, null, 0);
					Meets.stage(m, 9, gt, l, s);
				}
			}
			default -> {
				if (in > 80)
					Meets.end(l, s, m, true);
			}
		}
	}

	/** Чи гаряче: запальна вдача, або образа велика, або хміль. */
	static boolean hot(Settlement s, SettlerEntity a, SettlerEntity b) {
		return Folk.has(a, Folk.HOTHEAD) || a.tipsy() || s.folk.bond(s, a.getUUID(), b.getUUID()).grudge >= 70;
	}

	static void push(SettlerEntity from, SettlerEntity to, double f) {
		Vec3 d = to.position().subtract(from.position()).multiply(1, 0, 1);
		if (d.lengthSqr() < 1e-3)
			d = new Vec3(1, 0, 0);
		d = d.normalize().scale(f);
		to.setDeltaMovement(to.getDeltaMovement().add(d.x, 0.15, d.z));
		to.hurtMarked = true;
	}

	/** Хто розбороняє: друг котрогось (не боягуз), староста, піп. */
	static boolean peacemaker(SettlerEntity x, Settlement s, Meet m) {
		if (x.child() || Folk.has(x, Folk.COWARD) || m.has(x.getUUID()))
			return false;
		if (CityWatch.isGuard(x) && !CityWatch.wallGuard(x))
			return true; // міська варта розбороняє
		if (x.profession() == Profession.PRIEST)
			return true;
		Resident r = s.resident(x.getUUID());
		if (r == null)
			return false;
		Building h = s.building(r.home);
		if (h != null && h.type() == BuildingType.ELDER && !r.female)
			return true;
		return s.folk.friends(s, x.getUUID(), m.a) || m.b != null && s.folk.friends(s, x.getUUID(), m.b);
	}
}
