package net.mcreator.mythologyolenchik.settlement;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;

import net.mcreator.mythologyolenchik.settlement.Folk.Meet;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity.Plan;

/**
 * Дитячі ігри гуртом: квач (той, хто квач, наздоганяє, решта тікає, торкнувся — «Квач!» — і тепер той ловить), піжмурки
 * (один рахує, відвернувшись, решта ховається за рогом хати, тоді шукає), наввипередки (на старт — і до мети, хто
 * перший — хвалиться), з іграшками (сидять колом на траві, бавляться, часом дражняться й миряться).
 */
final class Kids {
	private Kids() {
	}

	/** Хто квач / хто шукає (номер учасника) — у m.item; знайдені — біти flags від 16. */
	static int it(Meet m) {
		try {
			return m.item.isEmpty() ? 0 : Integer.parseInt(m.item);
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	static boolean found(Meet m, int i) {
		return (m.flags >>> 16 & 1 << i) != 0;
	}

	static Plan plan(SettlerEntity e, Settlement s, ServerLevel l, Meet m, int me) {
		BlockPos c = m.at();
		int n = m.size();
		if (m.stage == 0)
			return Meets.p(Meets.ring(c, me, n, 1.6), SettlerEntity.IDLE, 0.9F, Items.AIR, false);
		switch (m.arg) {
			case Folk.G_HIDE -> {
				int seeker = it(m);
				if (me == seeker)
					return Meets.p(c, m.stage == 1 ? SettlerEntity.PLAY : SettlerEntity.IDLE, 0.8F, Items.AIR, false);
				if (found(m, me) || m.route.length <= me)
					return Meets.p(Meets.ring(c, me, n, 2), SettlerEntity.PLAY, 0.9F, Items.AIR, false);
				return Meets.p(BlockPos.of(m.route[me]), SettlerEntity.SIT, 1.1F, Items.AIR, true);
			}
			case Folk.G_RACE -> {
				BlockPos goal = m.route.length > 0 ? BlockPos.of(m.route[0]) : c;
				return switch (m.stage) {
					case 2 -> new Plan(Meets.ring(goal, me, n, 1.2), SettlerEntity.IDLE, 1.25F, Items.AIR, false, false);
					case 3 -> Meets.p(Meets.ring(goal, me, n, 1.6), SettlerEntity.PLAY, 0.7F, Items.AIR, false);
					default -> Meets.p(c.offset(me - n / 2, 0, 0), SettlerEntity.IDLE, 0.8F, Items.AIR, false);
				};
			}
			case Folk.G_TOYS -> {
				return Meets.p(Meets.ring(c, me, n, 1.3), SettlerEntity.PLAY, 0.8F, me % 2 == 0 ? Items.STICK : Items.BOWL, true);
			}
			default -> {
				return Meets.p(Meets.ring(c, me, n, 2), SettlerEntity.PLAY, 1.0F, Items.AIR, false);
			}
		}
	}

	static void tick(SettlerEntity lead, Settlement s, ServerLevel l, Meet m, long gt, long in) {
		BlockPos c = m.at();
		int n = m.size();
		if (m.stage == 0) {
			int here = 0;
			for (int i = 0; i < n; i++) {
				SettlerEntity x = Meets.ent(l, m.member(i));
				if (x != null && x.blockPosition().closerThan(c, 5))
					here++;
			}
			if (here >= 2 || in > 900) {
				m.seen = here >= 2;
				int who = Math.floorMod((int) (gt / 7), n);
				m.item = Integer.toString(who);
				SettlerEntity w = Meets.ent(l, m.member(who));
				switch (m.arg) {
					case Folk.G_TAG -> {
						lead.speak(Meets.pick(lead, "Граймося в квача! Чур, я не квач!", "Хто останній — той квач!"));
						if (w != null)
							w.later(30, SettlerEntity.G_SHRUG, "Ну от, знов я...");
					}
					case Folk.G_HIDE -> {
						lead.speak("Граймося в піжмурки!");
						if (w != null)
							w.later(30, SettlerEntity.G_COUNT, "Я жмурюся! Раз, два, три, чотири...");
					}
					case Folk.G_RACE -> lead.speak(Meets.pick(lead, "Хто швидше до тієї хати? Наввипередки!", "Біжимо наввипередки! Хто програв — той лошак!"));
					default -> lead.speak(Meets.pick(lead, "Дивіться, що мені тато вистругав!", "А в мене коник дерев'яний!"));
				}
				Meets.stage(m, 1, gt, l, s);
			}
			return;
		}
		switch (m.arg) {
			case Folk.G_TAG -> {
				// діти часом сперечаються, чи чесно заквачили
				if (in > 0 && in % 400 < 10 && lead.getRandom().nextInt(3) == 0) {
					SettlerEntity x = Meets.ent(l, m.member(lead.getRandom().nextInt(n)));
					if (x != null)
						x.speak(Meets.pick(x, "Не чесно! Я в хатці був!", "Ти мене не заквачив, не заквачив!", "Ха-ха, не впіймаєш!"));
				}
			}
			case Folk.G_HIDE -> {
				int seeker = it(m);
				SettlerEntity w = Meets.ent(l, m.member(seeker));
				if (m.stage == 1 && in > 240) {
					if (w != null)
						w.speak("...дев'ять, десять! Хто не сховався — я не винуватий!");
					m.flags = m.flags & 0xFFFF | 1 << seeker + 16;
					Meets.stage(m, 2, gt, l, s);
				} else if (m.stage == 2 && w != null) {
					for (int i = 0; i < n; i++) {
						if (found(m, i) || i >= m.route.length)
							continue;
						SettlerEntity h = Meets.ent(l, m.member(i));
						if (h != null && w.distanceToSqr(h) < 5) {
							m.flags |= 1 << i + 16;
							w.speak(Meets.pick(w, "Знайшов! Тук-тук за " + h.getName().getString() + "!", "Ага, ось ти де!"));
							w.gesture(SettlerEntity.G_POINT);
							h.later(20, SettlerEntity.G_LAUGH, Meets.pick(h, "Ех, знайшов...", "Ой, ну як ти мене побачив?"));
							h.replanNow();
						}
					}
					boolean all = true;
					for (int i = 0; i < Math.min(n, m.route.length); i++)
						all &= found(m, i);
					if (all || in > 1400) {
						// нова гра: шукає той, кого знайшли першим (або наступний)
						m.item = Integer.toString((seeker + 1) % n);
						m.flags &= 0xFFFF;
						SettlerEntity nw = Meets.ent(l, m.member((seeker + 1) % n));
						if (nw != null)
							nw.later(20, SettlerEntity.G_COUNT, "Тепер я жмурюся! Раз, два...");
						Meets.stage(m, 1, gt, l, s);
					}
				}
			}
			case Folk.G_RACE -> {
				BlockPos goal = m.route.length > 0 ? BlockPos.of(m.route[0]) : c;
				if (m.stage == 1 && in > 60) {
					lead.speak("На старт... Руш!");
					Meets.stage(m, 2, gt, l, s);
				} else if (m.stage == 2) {
					for (int i = 0; i < n; i++) {
						SettlerEntity x = Meets.ent(l, m.member(i));
						if (x != null && x.blockPosition().closerThan(goal, 2.5)) {
							x.speak(Meets.pick(x, "Я перший! Я перший!", "Ха! Обігнав{/ла}!").replace("{/ла}", x.female() ? "ла" : ""));
							x.gesture(SettlerEntity.G_LAUGH);
							x.feel(Emotions.JOY, 100);
							Meets.stage(m, 3, gt, l, s);
							break;
						}
					}
					if (in > 600)
						Meets.stage(m, 3, gt, l, s);
				} else if (m.stage == 3 && in > 260)
					Meets.stage(m, 1, gt, l, s);
			}
			default -> {
				// з іграшками: балачки, дражнилки, наслідують дорослих, миряться
				if (in % 300 < 10 && in > 0) {
					SettlerEntity x = Meets.ent(l, m.member(lead.getRandom().nextInt(n)));
					if (x != null) {
						x.speak(Meets.pick(x, "А мій коник швидший!", "Я буду ковалем — дзень-дзень!", "Ябеда-корябеда!", "Давай, ніби я мама, а ти — гість!", "Та добре, мир!",
								"А я, як виросту, чумаком буду!"));
						x.gesture(SettlerEntity.G_LAUGH);
					}
				}
			}
		}
	}

	/** Квач: той, хто ловить, біжить за найближчим, решта тікають; торкнувся — передав. true — рух задано. */
	static boolean steer(SettlerEntity e, Settlement s, ServerLevel l, Meet m, Plan plan) {
		if (m.arg != Folk.G_TAG || m.stage < 1)
			return false;
		int me = m.index(e.getUUID()), itI = it(m), n = m.size();
		BlockPos c = m.at();
		SettlerEntity tagger = Meets.ent(l, m.member(itI));
		if (tagger == null)
			return false;
		long gt = l.getGameTime();
		if (me == itI) {
			if (gt - m.stageAt < 40) {
				e.getNavigation().stop();
				e.act(SettlerEntity.PLAY);
				return true;
			}
			SettlerEntity best = null;
			double bd = 120;
			for (int i = 0; i < n; i++) {
				SettlerEntity x = i == me ? null : Meets.ent(l, m.member(i));
				if (x != null && x.distanceToSqr(e) < bd) {
					bd = x.distanceToSqr(e);
					best = x;
				}
			}
			if (best == null) {
				e.act(SettlerEntity.PLAY);
				return true;
			}
			if (bd < 1.7) {
				m.item = Integer.toString(m.index(best.getUUID()));
				m.stageAt = gt;
				e.gesture(SettlerEntity.G_TAG);
				e.speak("Квач!");
				best.later(10, SettlerEntity.G_LAUGH, Meets.pick(best, "Ой!", "Ну стривай же!", "Ах ти ж!"));
				best.getNavigation().stop();
				return true;
			}
			if (e.tickCount % 8 == 0)
				e.getNavigation().moveTo(best, 1.05);
			e.act(SettlerEntity.IDLE);
			return true;
		}
		double d2 = e.distanceToSqr(tagger);
		if (d2 < 36) {
			if (e.tickCount % 8 == 0) {
				double dx = e.getX() - tagger.getX(), dz = e.getZ() - tagger.getZ(), len = Math.max(0.3, Math.sqrt(dx * dx + dz * dz));
				double tx = e.getX() + dx / len * 5, tz = e.getZ() + dz / len * 5;
				// не тікати далеко від майданчика: як край — бігти вбік
				if ((tx - c.getX()) * (tx - c.getX()) + (tz - c.getZ()) * (tz - c.getZ()) > 110) {
					tx = e.getX() - dz / len * 5;
					tz = e.getZ() + dx / len * 5;
					if ((tx - c.getX()) * (tx - c.getX()) + (tz - c.getZ()) * (tz - c.getZ()) > 110) {
						tx = e.getX() + dz / len * 5;
						tz = e.getZ() - dx / len * 5;
					}
				}
				e.getNavigation().moveTo(tx, e.getY(), tz, 1.1);
			}
			e.act(SettlerEntity.IDLE);
			return true;
		}
		if (!e.blockPosition().closerThan(c, 11))
			return false; // ще не на майданчику — хай іде звичайно
		if (e.getNavigation().isDone())
			e.act(SettlerEntity.PLAY);
		return true;
	}

	@Nullable
	static UUID who(Meet m, int i) {
		return m.member(i);
	}
}
