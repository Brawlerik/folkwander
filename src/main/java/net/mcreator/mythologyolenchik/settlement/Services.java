package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

import javax.annotation.Nullable;

import java.util.UUID;
import java.util.List;
import java.util.Iterator;
import java.util.Comparator;
import java.util.ArrayList;

/**
 * Дорожні послуги. Конюх при шинку: найняти коня на добу, купити коня, або — дорожче — щоб тебе домчали до вже знайомого
 * селища. Чумак: підвезти до наступного селища на возі — або проспати дорогу на мішках із сіллю (прокинешся біля села
 * разом із ним), або їхати поруч і слухати його бувальщини.
 */
public final class Services {
	private Services() {
	}

	public static final int RENT = 100, BUY = 101, HITCH_SLEEP = 102, HITCH_RIDE = 103, HEAL = 104, TRAVEL = 110;
	static final int RENT_PRICE = 3, BUY_PRICE = 14;
	/** Коваль лагодить поламаний віз, підкочений до кузні. */
	static final int CART_FIX = 133, CART_FIX_PRICE = 3;

	// ------------------------------------------------------------------ відкладені справи (затемнення перед дорогою)

	private record Task(long due, Runnable run) {
	}

	private static final List<Task> TASKS = new ArrayList<>();

	static void later(ServerLevel l, int ticks, Runnable r) {
		TASKS.add(new Task(l.getGameTime() + ticks, r));
	}

	static void tick(ServerLevel l) {
		long now = l.getGameTime();
		if (!TASKS.isEmpty()) {
			List<Task> due = new ArrayList<>();
			for (Iterator<Task> it = TASKS.iterator(); it.hasNext();) {
				Task t = it.next();
				if (t.due <= now) {
					due.add(t);
					it.remove();
				}
			}
			for (Task t : due)
				t.run.run();
		}
		if (now % 100 == 0)
			rentals(l);
	}

	// ------------------------------------------------------------------ кнопки в розмові

	static void opt(ListTag opts, String label, int action) {
		opt(opts, label, action, 0);
	}

	static void opt(ListTag opts, String label, int action, int argument) {
		CompoundTag o = new CompoundTag();
		o.putString("L", label);
		o.putInt("A", action);
		if (argument != 0)
			o.putInt("Arg", argument);
		opts.add(o);
	}

	/** Знайомі гравцеві селища (крім цього), найближчі спершу — до чотирьох. */
	static List<Settlement> known(SettlementData data, Settlement s, UUID p) {
		List<Settlement> out = new ArrayList<>();
		for (Settlement o : data.all())
			if (o != s && (o.visitors.contains(p) || o.mysteryKnown.contains(p)))
				out.add(o);
		out.sort(Comparator.comparingDouble(o -> o.center.distSqr(s.center)));
		return out.size() > 4 ? out.subList(0, 4) : out;
	}

	static int travelPrice(Settlement a, Settlement b) {
		return 2 + (int) Math.sqrt(a.center.distSqr(b.center)) / 150;
	}

	private static boolean camping(SettlerEntity e, Settlement s) {
		return e.blockPosition().closerThan(s.center, s.radius + 20);
	}

	@Nullable
	private static Settlement chumakDest(SettlementData data, SettlerEntity e, Settlement s) {
		if (!camping(e, s))
			return s; // уже в дорозі — їде саме сюди
		return Caravans.nextStop(data, s, e.getPersistentData().getInt("MOFrom") - 1);
	}

	private static int hitchPrice(SettlementData data, ServerPlayer sp, Settlement s) {
		return 2;
	}

	static int copperPrice(int tier) {
		return Math.max(0, tier) * 8;
	}

	static String price(int tier) {
		return tier == 0 ? "задарма" : Economy.format(copperPrice(tier));
	}

	static void options(ServerPlayer sp, SettlerEntity e, @Nullable Settlement s, int rep, CompoundTag t) {
		if (Ships.isCrew(e)) {
			ListTag so = new ListTag();
			Ships.options(sp, e, so);
			if (!so.isEmpty())
				t.put("Opts", so);
			return;
		}
		if (Bandits.involved(e)) {
			ListTag bo = new ListTag();
			Bandits.options(sp, e, bo);
			if (!bo.isEmpty())
				t.put("Opts", bo);
			return;
		}
		if (Fairs.isFairgoer(e) && Fairs.dealsIn(e)) {
			ListTag fo = new ListTag();
			Fairs.options(sp, e, fo);
			if (!fo.isEmpty())
				t.put("Opts", fo);
			return;
		}
		if (PostStations.isKeeper(e)) {
			ListTag po = new ListTag();
			PostStations.options(sp, e, po);
			if (!po.isEmpty())
				t.put("Opts", po);
			return;
		}
		if (s == null || rep <= -20 || e.child())
			return;
		SettlementData data = SettlementData.get(sp.serverLevel());
		ListTag opts = new ListTag();
		if (e.profession() == Profession.SMITH && !e.isWanderer())
			HorseShoes.options(sp, e, opts);
		if ((e.profession() == Profession.SMITH || RuralServices.wheelwright(s, e)) && !e.isWanderer() && brokenCart(e) != null)
			opt(opts, "Полагодь віз — " + price(CART_FIX_PRICE), CART_FIX);
		if (e.profession() == Profession.HOSTLER && !e.isWanderer() && !offended(e, sp)) {
			opt(opts, "Найняти коня на добу — " + price(RENT_PRICE), RENT);
			opt(opts, "Купити коня — " + price(BUY_PRICE), BUY);
			List<Settlement> k = known(data, s, sp.getUUID());
			if (!e.getPersistentData().hasUUID("MOTrip"))
				for (int i = 0; i < k.size(); i++)
					opt(opts, (Roads.roadBetween(data, s, k.get(i), e.blockPosition()) != null ? "Верхи з конюхом до " : "Домчати до селища ") + k.get(i).name + " — "
							+ price(travelPrice(s, k.get(i))), TRAVEL + i);
		}
		Ghosts.options(sp, e, s, opts);
		Omens.options(sp, e, s, opts);
		if (s != null)
			Upyr.options(sp, e, s, opts);
		WitchHunt.options(sp, e, opts);
		if (e.profession() == Profession.HERBALIST && !e.isWanderer())
			opt(opts, "Полікуватися — " + price(healPrice(s, sp)), HEAL);
		if (s.rep(sp.getUUID()) > -20)
			WindLesson.options(sp, e, opts);
		Story.options(sp, e, s, opts);
		if (s.inn() && e.profession() == Profession.INNKEEPER && !e.isWanderer())
		{
			Inns.options(sp, e, s, opts);
			Mill.options(sp, e, s, opts);
		}
		if (e.profession() == Profession.CHUMAK && e.isWanderer() && !sp.isPassenger() && !offended(e, sp)) {
			Settlement to = chumakDest(data, e, s);
			if (to != null) {
				int pr = hitchPrice(data, sp, s);
				opt(opts, "Підвези до " + to.name + ": поспати на возі (" + price(pr) + ")", HITCH_SLEEP);
				if (!camping(e, s) || Roads.roadBetween(data, s, to, e.blockPosition()) != null)
					opt(opts, "Їхати з тобою до " + to.name + " (" + price(pr) + ")", HITCH_RIDE);
			}
		}
		if (!opts.isEmpty())
			t.put("Opts", opts);
	}

	/** Цей чумак ображений на гравця (вдарив його) — до кінця гостювання. */
	static boolean offended(SettlerEntity e, Player p) {
		CompoundTag d = e.getPersistentData();
		return d.hasUUID("MOOffender") && d.getUUID("MOOffender").equals(p.getUUID());
	}

	private static int healPrice(Settlement s, ServerPlayer sp) {
		return s.rep(sp.getUUID()) >= 40 ? 0 : 2;
	}

	/** Знахарка: зняти все лихе (отруту, слабкість, голод…), загоїти рани й дати відвару на дорогу. */
	private static void heal(ServerPlayer sp, SettlerEntity e, Settlement s) {
		boolean bad = sp.getHealth() < sp.getMaxHealth();
		for (var fx : sp.getActiveEffects())
			if (fx.getEffect().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL)
				bad = true;
		if (!bad) {
			Dialogue.open(sp, e, "Та ти ж здоровий, як дуб! Іди з Богом, нема тут чого лікувати.");
			return;
		}
		int pr = healPrice(s, sp);
		if (!pay(sp, pr)) {
			Dialogue.open(sp, e, "Трави самі себе не збирають. " + price(pr) + " — і поставлю на ноги.");
			return;
		}
		java.util.List<net.minecraft.world.effect.MobEffect> off = new java.util.ArrayList<>();
		for (var fx : sp.getActiveEffects())
			if (fx.getEffect().getCategory() == net.minecraft.world.effect.MobEffectCategory.HARMFUL)
				off.add(fx.getEffect());
		for (var fx : off)
			sp.removeEffect(fx);
		sp.setHealth(sp.getMaxHealth());
		sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 200, 0));
		e.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
		sp.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, sp.getX(), sp.getY() + 1, sp.getZ(), 12, 0.4, 0.5, 0.4, 0);
		sp.serverLevel().playSound(null, sp.blockPosition(), net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW, net.minecraft.sounds.SoundSource.NEUTRAL, 0.7F, 1.2F);
		Dialogue.open(sp, e, "Ось, випий відвару з звіробою й ромашки, а рани я змажу живокостом. Завтра й не згадаєш.");
	}

	static boolean pay(ServerPlayer sp, int n) {
		return n <= 0 || sp.getAbilities().instabuild || Economy.pay(sp, copperPrice(n));
	}

	/** Поламаний віз біля коваля, якого ще ніхто не лагодить. */
	@Nullable
	static CartEntity brokenCart(SettlerEntity smith) {
		for (CartEntity c : smith.level().getEntitiesOfClass(CartEntity.class, smith.getBoundingBox().inflate(14, 4, 14)))
			if (c.broken() > 0 && !c.repairing())
				return c;
		return null;
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		if (Ships.isCrew(e)) {
			Ships.action(sp, e, a);
			return;
		}
		if (Bandits.involved(e)) {
			Bandits.action(sp, e, a);
			return;
		}
		if (PostStations.isKeeper(e)) {
			PostStations.action(sp, e, a);
			return;
		}
		if ((a == Fairs.BUY_HORSE || Fairs.playAction(a)) && Fairs.isFairgoer(e)) {
			Fairs.action(sp, e, a);
			return;
		}
		if (a == Ghosts.RITUAL || a == Ghosts.HOLY) {
			Ghosts.action(sp, e, a);
			return;
		}
		if (WitchHunt.owns(a)) {
			WitchHunt.action(sp, e, a);
			return;
		}
		if (Upyr.owns(a)) {
			Upyr.action(sp, e, a);
			return;
		}
		if (Omens.owns(a)) {
			Omens.action(sp, e, a);
			return;
		}
		ServerLevel l = sp.serverLevel();
		SettlementData data = SettlementData.get(l);
		Settlement s = data.byId(e.settlementId());
		if (s == null)
			return;
		if (a == HorseShoes.OWN || a == HorseShoes.KIT) {
			if (e.profession() == Profession.SMITH && !e.isWanderer() && !e.child() && s.rep(sp.getUUID()) > -20)
				HorseShoes.smith(sp, e, a == HorseShoes.KIT);
			return;
		}
		if (a == CART_FIX && (e.profession() == Profession.SMITH || RuralServices.wheelwright(s, e))) {
			CartEntity cart = brokenCart(e);
			if (cart == null)
				Dialogue.open(sp, e, "Котрий віз? Підкотіть його ближче до майстерні, щоб я оглянув вісь і колеса.");
			else if (!pay(sp, CART_FIX_PRICE))
				Dialogue.open(sp, e, "Шина й цвяхи обійдуться в " + price(CART_FIX_PRICE) + ".");
			else {
				cart.startRepair(e);
				Dialogue.open(sp, e, "Ох, і вісь тріснула, і спиці повибивало... Нічого, насаджу нове колесо — зачекайте трохи.");
			}
			return;
		}
		if (WindLesson.handles(a)) {
			WindLesson.action(sp, e, a);
			return;
		}
		if (Story.action(sp, e, a))
			return;
		if (a == HEAL && e.profession() == Profession.HERBALIST) {
			heal(sp, e, s);
			return;
		}
		if (s.inn() && a == Mill.ASK && e.profession() == Profession.INNKEEPER && !e.isWanderer() && !e.child() && s.rep(sp.getUUID()) > -20) {
			Mill.ask(sp, e, s);
			return;
		}
		if (s.inn() && a >= Inns.ROOM && a <= Inns.KEY_BACK && e.profession() == Profession.INNKEEPER
				&& !e.isWanderer() && !e.child() && s.rep(sp.getUUID()) > -20) {
			Inns.action(sp, e, s, a);
			return;
		}
		if (e.profession() == Profession.HOSTLER) {
			if (offended(e, sp)) {
				Dialogue.open(sp, e, "Після того, що ти утнув? Іди пішки.");
				return;
			}
			if (a == RENT || a == BUY) {
				int pr = a == RENT ? RENT_PRICE : BUY_PRICE;
				// кінь — свій, із загону; нема в загоні — нема й чого продавати
				PostHorseEntity own = null;
				for (PostHorseEntity ph : l.getEntitiesOfClass(PostHorseEntity.class, e.getBoundingBox().inflate(48, 12, 48), x -> x.homeId() == s.id && x.home()))
					if (own == null || ph.distanceToSqr(e) < own.distanceToSqr(e))
						own = ph;
				int tvi = s.find(BuildingType.TAVERN);
				if (own == null && tvi >= 0 && Village.newTavern(s.buildings.get(tvi))) {
					Dialogue.open(sp, e, "Обидва мої коні зараз у дорозі. Приходь згодом — як вернуться, буде тобі кінь.");
					return;
				}
				if (!pay(sp, pr)) {
					Dialogue.open(sp, e, "Кінь — не цуценя, задарма не віддам. " + price(pr) + " — і він твій" + (a == RENT ? " до завтра." : "."));
					return;
				}
				String nm = own != null && own.hasCustomName() ? own.getCustomName().getString() : null;
				Horse h = horse(l, e, sp, own, s);
				if (h == null) {
					if (!sp.isCreative())
						Economy.award(sp, copperPrice(pr));
					Dialogue.open(sp, e, "Кінь зараз недоступний. Плату повернув.");
					return;
				}
				if (own != null)
					sp.displayClientMessage(Component.literal("§7" + (nm != null ? nm : "Кінь") + " чекає в загоні за шинком — відчини ворота й забирай."), false);
				if (a == RENT) {
					h.getPersistentData().putLong("MORentUntil", l.getGameTime() + 24000);
					ListTag rented = data.global.getList("Rented", Tag.TAG_COMPOUND);
					CompoundTag r = new CompoundTag();
					r.putUUID("U", h.getUUID());
					r.putUUID("P", sp.getUUID());
					r.putLong("T", l.getGameTime() + 24000);
					rented.add(r);
					data.global.put("Rented", rented);
					data.changed();
					Dialogue.open(sp, e, "Ось тобі " + (nm != null ? nm : "гнідий") + " — смирний, слухняний. До завтра він твій, а тоді сам прибіжить додому, він дорогу знає.");
				} else
					Dialogue.open(sp, e, "Добрий кінь, не пожалкуєш. Годуй його вчасно, не заганяй — і він тебе хоч на край світу довезе.");
				return;
			}
			if (a >= TRAVEL && a < TRAVEL + 4) {
				List<Settlement> k = known(data, s, sp.getUUID());
				if (a - TRAVEL >= k.size())
					return;
				Settlement to = k.get(a - TRAVEL);
				int pr = travelPrice(s, to);
				if (e.getPersistentData().hasUUID("MOTrip")) {
					Dialogue.open(sp, e, "Я саме в дорозі, зачекай.");
					return;
				}
				boolean ride = Roads.roadBetween(data, s, to, e.blockPosition()) != null;
				PostHorseEntity own = null;
				if (ride) {
					for (PostHorseEntity h : l.getEntitiesOfClass(PostHorseEntity.class, e.getBoundingBox().inflate(40, 12, 40), h -> h.homeId() == s.id && h.home()))
						if (own == null || h.distanceToSqr(e) < own.distanceToSqr(e))
							own = h;
					int ti = s.find(BuildingType.TAVERN);
					if (own == null && ti >= 0 && Village.newTavern(s.buildings.get(ti))) {
						Dialogue.open(sp, e, "Коні мої ще не вернулися з пасовиська. Приходь згодом.");
						return;
					}
				}
				if (!pay(sp, pr)) {
					Dialogue.open(sp, e, "До " + to.name + " — " + price(pr) + ". Коней ганяти — не за спасибі.");
					return;
				}
				e.stopTalking();
				sp.closeContainer();
				if (ride) {
					// по-справжньому: конюх виводить свого коня з загону, сідає, гість — позаду, і їдуть шляхом
					PostHorseEntity ph = own;
					if (ph == null) {
						// старий шинок без загону: кінь стоїть прив'язаний на вулиці перед шинком
						ph = SettlementContent.postHorse.create(l);
						int ti = s.find(BuildingType.TAVERN);
						BlockPos at = ti >= 0 ? s.buildings.get(ti).local(s.buildings.get(ti).pw() - 2, 1, 1) : null;
						if (ph != null && at != null) {
							ph.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, e.getYRot(), 0);
							ph.stable(s, l.random.nextInt(8));
							l.addFreshEntity(ph);
						} else
							ph = null;
					}
					if (ph != null) {
						ph.setup(s, to, e, sp, sp.getAbilities().instabuild ? 0 : copperPrice(pr));
						e.getPersistentData().putUUID("MOTrip", ph.getUUID());
						l.playSound(null, ph.blockPosition(), SoundEvents.HORSE_AMBIENT, SoundSource.NEUTRAL, 1F, 1F);
						String nm = ph.hasCustomName() ? "коня — " + ph.getCustomName().getString() : "коня";
						sp.displayClientMessage(Component.literal("§6" + e.personName() + "§f: «Зараз виведу з загону " + nm + "...  Я сяду, а ти — за мною, тримайся за пояс.» §7(підійди до воріт загону; натисни на коня, коли конюх сяде)"), false);
						return;
					}
				}
				int dist = (int) Math.sqrt(s.center.distSqr(to.center));
				sp.displayClientMessage(Component.literal("§6" + e.personName() + "§f: «Сідай, тримайся міцно — помчали!»"), false);
				l.playSound(null, sp.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL, 1F, 1F);
				journey(sp, dist * 20 / 9, "Кінь виніс тебе до " + to.kindOf() + " " + to.name, () -> {
					BlockPos at = edge(l, to, s);
					sp.teleportTo(l, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, sp.getYRot(), sp.getXRot());
				});
			}
			return;
		}
		if (e.profession() != Profession.CHUMAK || !e.isWanderer())
			return;
		if (offended(e, sp)) {
			Dialogue.open(sp, e, "Після того, як ти на мене руку підняв? Іди пішки, добродію.");
			return;
		}
		Settlement to = chumakDest(data, e, s);
		if (to == null)
			return;
		int pr = hitchPrice(data, sp, s);
		if (!pay(sp, pr)) {
			Dialogue.open(sp, e, "Воли й так тягнуть важко. За " + price(pr) + " підвезу.");
			return;
		}
		boolean onRoad = !camping(e, s);
		CartEntity cart = e.cartId() != null && l.getEntity(e.cartId()) instanceof CartEntity c ? c : null;
		e.stopTalking();
		sp.closeContainer();
		if (a == HITCH_RIDE) {
			if (cart == null) {
				sp.displayClientMessage(Component.literal("§7Воза поруч не видно."), true);
				return;
			}
			if (!onRoad) {
				int[] rd = Roads.roadBetween(data, s, to, cart.blockPosition());
				if (rd == null)
					return;
				e.hitchTo(to, s, Village.day(l));
				cart.setRoad(rd[0], rd[1], rd[2]);
			}
			if (e.getVehicle() != cart)
				e.startRiding(cart, true);
			sp.startRiding(cart, true);
			cart.setGuest(sp.getUUID());
			cart.getPersistentData().putLong("MOStory", l.getGameTime() + 300);
			sp.displayClientMessage(Component.literal("§6" + e.personName() + "§f: «Сідай скраю, на мішки. Гей, сірі, рушай! До " + to.name + " — як Бог дасть, до вечора.»"), false);
			return;
		}
		// поспати: затемнення, прокидаєшся біля села разом із чумаком і возом
		if (cart != null && !sp.isPassenger())
			sp.startRiding(cart, true);
		sp.displayClientMessage(Component.literal("§6" + e.personName() + "§f: «Лягай на мішки, укрийся свиткою. Я розбуджу, як приїдемо.»"), false);
		int dist = onRoad ? 120 : (int) Math.sqrt(s.center.distSqr(to.center));
		Settlement from = onRoad ? null : s;
		journey(sp, Math.min(36000, dist * 20 / 3), "Ти прокинувся біля " + to.kindOf() + " " + to.name, () -> {
			BlockPos at = edge(l, to, from);
			sp.stopRiding();
			e.stopRiding();
			if (cart != null) {
				cart.ejectPassengers();
				cart.setRoad(-1, 0, 1);
				cart.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
			}
			e.teleportTo(at.getX() + 1.8, at.getY(), at.getZ() + 0.5);
			sp.teleportTo(l, at.getX() + 0.5, at.getY(), at.getZ() + 2.2, sp.getYRot(), sp.getXRot());
		});
		later(l, 42, () -> {
			if (from != null && e.isAlive())
				e.hitchTo(to, from, Village.day(l));
			sp.displayClientMessage(Component.literal("§6" + e.personName() + "§f: «Гей, вставай, приїхали! Он уже й " + to.name + " видно.»"), false);
		});
	}

	/** Затемнення, переїзд, плин часу, напис. */
	private static void journey(ServerPlayer sp, int ticks, String title, Runnable move) {
		ServerLevel l = sp.serverLevel();
		sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 90, 0, false, false, false));
		later(l, 40, () -> {
			if (!sp.isAlive())
				return;
			move.run();
			ServerLevel ow = sp.server.overworld();
			ow.setDayTime(ow.getDayTime() + Math.max(1000, ticks));
			int hours = Math.max(1, Math.round(Math.max(1000, ticks) / 1000F));
			sp.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
			sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("§7минуло " + hours + " год.")));
			sp.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§6" + title)));
		});
	}

	/** Край селища з боку, звідки їдуть, — суходіл, не вода. */
	static BlockPos edge(ServerLevel l, Settlement to, @Nullable Settlement from) {
		double a = from != null ? Math.atan2(from.center.getZ() - to.center.getZ(), from.center.getX() - to.center.getX()) : l.random.nextDouble() * Math.PI * 2;
		int r = to.radius + 5;
		for (int k = 0; k < 10; k++) {
			double b = a + (k % 2 == 0 ? 1 : -1) * (k / 2) * 0.35;
			BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.square().offset((int) (Math.cos(b) * r), 0, (int) (Math.sin(b) * r)));
			if (l.getFluidState(p).isEmpty() && l.getFluidState(p.below()).isEmpty() && !l.getBlockState(p.below()).isAir())
				return p;
		}
		return l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.square().offset(6, 0, 3));
	}

	// ------------------------------------------------------------------ коні

	@Nullable
	private static Horse horse(ServerLevel l, SettlerEntity hostler, Player owner, @Nullable PostHorseEntity own, Settlement s) {
		Horse h = EntityType.HORSE.create(l);
		if (h == null)
			return null;
		BlockPos p;
		if (own != null) {
			// той самий кінь (масть, ім'я) — тепер уже звичайний, гравців
			CompoundTag t = new CompoundTag();
			own.saveWithoutId(t);
			t.remove("UUID");
			t.remove("Leash");
			h.load(t);
			p = own.blockPosition();
			h.moveTo(own.getX(), own.getY(), own.getZ(), own.getYRot(), 0);
			own.discard();
		} else {
			int ti = s.find(BuildingType.TAVERN);
			// старий шинок без загону: кінь прив'язаний на вулиці перед шинком
			p = ti >= 0 ? s.buildings.get(ti).local(s.buildings.get(ti).pw() - 2, 1, 1) : hostler.freeSpotNear(hostler.blockPosition(), 3);
			if (p == null)
				p = hostler.blockPosition();
			h.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, hostler.getYRot(), 0);
			h.finalizeSpawn(l, l.getCurrentDifficultyAt(p), MobSpawnType.MOB_SUMMONED, null, null);
		}
		h.setAge(0);
		h.setTamed(true);
		h.setOwnerUUID(owner.getUUID());
		h.equipSaddle(null);
		h.setPersistenceRequired();
		l.addFreshEntity(h);
		l.playSound(null, p, SoundEvents.HORSE_AMBIENT, SoundSource.NEUTRAL, 1F, 1F);
		return h;
	}

	/** Коні в загорді позаду нового шинку. */
	/**
	 * Загін при шинку: тин цілий (що повалилося — конюх полагодив, поки ніхто не бачив), і в ньому двоє своїх коней
	 * з іменами. Нові коні з'являються лише тоді, коли поруч нікого.
	 */
	static void stableHorses(ServerLevel l, Settlement s, Building b) {
		if (!Village.newTavern(b))
			return;
		int z0 = Village.paddockZ0(b), z1 = b.pd() - 2, x0 = 1, x1 = b.pw() - 2;
		BlockPos c = b.local(b.pw() / 2, 1, (z0 + z1) / 2);
		if (!l.isPositionEntityTicking(c) || l.getNearestPlayer(c.getX(), c.getY(), c.getZ(), 24, false) != null)
			return;
		// старий загін стояв впритул до шинку (прохід в один блок — кінь не пролазив): прибрати старий тин і сіно з проходу
		for (int x = x0; x <= x1; x++)
			for (int z = 2 + b.d(); z < z0; z++) {
				BlockPos q = b.local(x, 1, z);
				BlockState st = l.getBlockState(q);
				if (st.getBlock() instanceof net.minecraft.world.level.block.FenceBlock || st.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock || st.is(Blocks.HAY_BLOCK))
					l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
			}
		// вузька ділянка старого зразка: розгородити бік уздовж шинку, щоб кінь вийшов на вулицю
		if (b.pw() < 19)
			for (int z = 0; z < z0; z++)
				for (int x : z == 0 ? new int[] {b.pw() - 2, b.pw() - 1} : new int[] {b.pw() - 1}) {
					BlockPos q = b.local(x, 1, z);
					BlockState st = l.getBlockState(q);
					if (st.getBlock() instanceof net.minecraft.world.level.block.FenceBlock || st.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock
							|| st.getBlock() instanceof net.minecraft.world.level.block.WallBlock)
						l.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
				}
		BlockState fence = Blocks.SPRUCE_FENCE.defaultBlockState();
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				if (x != x0 && x != x1 && z != z0 && z != z1)
					continue;
				BlockPos q = b.local(x, 1, z);
				BlockState st = l.getBlockState(q);
				if (z == z0 && (x == Village.PADDOCK_GATE || x == Village.PADDOCK_GATE + 1)) {
					if (!(st.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock) && (st.canBeReplaced() || st.getBlock() instanceof net.minecraft.world.level.block.FenceBlock))
						l.setBlock(q, Blocks.SPRUCE_FENCE_GATE.defaultBlockState().setValue(net.minecraft.world.level.block.FenceGateBlock.FACING, b.facing()), 3);
					continue;
				}
				if (st.canBeReplaced() && !l.getBlockState(q.below()).canBeReplaced())
					l.setBlock(q, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(fence, l, q), 3);
			}
		List<PostHorseEntity> mine = l.getEntitiesOfClass(PostHorseEntity.class, new net.minecraft.world.phys.AABB(c).inflate(48, 16, 48), h -> h.homeId() == s.id);
		boolean inn = Inns.is(b);
		for (int k = mine.size(); k < (inn ? 5 : 2); k++) {
			PostHorseEntity h = SettlementContent.postHorse.create(l);
			if (h == null)
				return;
			BlockPos p = inn ? b.local(4 + k * 4, 1, z0 + 2) : b.local(10 + k * 3, 1, z0 + 2);
			h.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, l.random.nextFloat() * 360, 0);
			h.stable(s, k + mine.size() * 2);
			l.addFreshEntity(h);
		}
		// коні, що стоять у старому проході чи за тином, — назад у загін
		for (PostHorseEntity h : mine)
			h.checkHome();
	}

	/** Найняті коні: добу минуло і ніхто не сидить верхи — кінь сам біжить додому (зникає). */
	private static void rentals(ServerLevel l) {
		SettlementData data = SettlementData.get(l);
		if (!data.global.contains("Rented"))
			return;
		ListTag rented = data.global.getList("Rented", Tag.TAG_COMPOUND);
		long now = l.getGameTime();
		boolean ch = false;
		for (int i = rented.size() - 1; i >= 0; i--) {
			CompoundTag r = rented.getCompound(i);
			if (now < r.getLong("T"))
				continue;
			Entity h = l.getEntity(r.getUUID("U"));
			if (h == null) {
				if (now - r.getLong("T") > 72000) {
					rented.remove(i);
					ch = true;
				}
				continue;
			}
			if (h.isVehicle())
				continue;
			if (l.getPlayerByUUID(r.getUUID("P")) instanceof ServerPlayer sp && sp.distanceToSqr(h) < 64 * 64)
				sp.displayClientMessage(Component.literal("§7Найнятий кінь заіржав і побіг додому, до своєї конюшні."), false);
			l.playSound(null, h.blockPosition(), SoundEvents.HORSE_GALLOP, SoundSource.NEUTRAL, 1F, 1F);
			h.discard();
			rented.remove(i);
			ch = true;
		}
		if (ch) {
			data.global.put("Rented", rented);
			data.changed();
		}
	}

	// ------------------------------------------------------------------ дорога з чумаком

	private static final String[] STORIES = {"Отож їхали ми раз із дідом через Дике поле — а там трава коневі по шию, і вовки виють, наче з-під землі...",
			"У Криму сіль просто з озера ламають, біла-біла, аж очі ріже. А як дощ — то все озеро рожеве стає, їй-богу!",
			"Колесо треба дьогтем мазати щодня, бо як зарипить — то й харцизи почують за версту.",
			"Мій батько чумакував сорок років. Казав: «Не та сіль солона, що в мішку, а та, що в поті».",
			"Бачиш ту зорю? То наш Чумацький шлях. Кажуть, то сіль із воза розсипалась, як віл спіткнувся на небі.",
			"Раз у степу нас застала буря — то ми вози в коло поставили, волів усередину, і так до ранку молилися.",
			"У Бахчисараї базар — що й не розкажеш: і килими, і кава, і фрукти, яких ти зроду не бачив.",
			"Тарань найкраща — з Дону, весняна. На сонці висушена, з пивом — то вже й пан не треба.",
			"Як вертаєшся додому — то вся родина виходить назустріч, а діти біжать: «Тату, а що привіз?»",
			"Вола не підганяй батогом — він і так знає дорогу. Віл — він мудріший за багатьох людей.",
			"Кажуть, у кургані за Дніпром козацький скарб закопано. Та хто шукав — той назад не вертався...",
			"Співаймо, бо дорога довша, як мовчиш: «Ой у полі криниченька...» — ну, підтягуй!"};

	/** Раз на 20 тіків: якщо на чумацькому возі сидить гравець — чумак розповідає бувальщини, а приїхавши — кличе злазити. */
	static void cartTick(CartEntity c, UUID leader) {
		if (!(c.level() instanceof ServerLevel l))
			return;
		ServerPlayer sp = null;
		for (Entity p : c.getPassengers())
			if (p instanceof ServerPlayer x)
				sp = x;
		if (sp == null)
			return;
		Entity ld = l.getEntity(leader);
		boolean aboard = ld != null && ld.getVehicle() == c;
		CompoundTag d = c.getPersistentData();
		if (aboard) {
			d.putBoolean("MOAboard", true);
			long next = d.getLong("MOStory");
			if (l.getGameTime() >= next) {
				d.putLong("MOStory", l.getGameTime() + 600 + l.random.nextInt(200));
				sp.displayClientMessage(Component.literal("§6" + ld.getName().getString() + "§f: «" + STORIES[l.random.nextInt(STORIES.length)] + "»"), false);
			}
		} else if (d.getBoolean("MOAboard") && ld != null) {
			d.putBoolean("MOAboard", false);
			c.setGuest(null);
			sp.displayClientMessage(Component.literal("§6" + ld.getName().getString() + "§f: «Ну от і приїхали. Злазь, мандрівнику, — хай тобі щастить!» §7(Shift — злізти)"), false);
		}
	}
}
