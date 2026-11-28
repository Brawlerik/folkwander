package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.forest.ForestStory;

import java.util.UUID;
import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;

/**
 * Міська варта: мури й брами не руйнуються (ні киркою, ні вибухом, ні підкопом), брами вдень відчинені, на ніч
 * зачиняються (зсередини вийти можна завжди). Біля кожної брами — двоє воротарів із ратищами, на мурах — стрільці
 * з самострілами. Чужого без перепустки до міста не пускають, а того, хто переліз через мур, ввічливо проводжають до брами.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class CityWatch {
	private CityWatch() {
	}

	static final String GUARD = "CityGuard", POST = "GuardPost";
	/** Брами відчинені між цими годинами доби (тіки dayTime). */
	static final int OPEN_FROM = 1000, OPEN_TILL = 12500;
	static final int GATE_GUARDS = 8, WALL_GUARDS = 4;

	/** Стрільців на мурах: більше, коли гравець своїми рішеннями в ратуші посилив варту (CityQuests.watch). */
	static int wallGuards(Settlement s) {
		return WALL_GUARDS + 2 * Math.max(0, Math.min(2, CityQuests.watch(s)));
	}

	/** Місто: центр, півсторона стіни, висоти вулиці в брамах (+X, -X, +Z, -Z). */
	record City(Settlement s, int cx, int cz, int wall, int cy, int[] gates, CityWall w) {
		/** Внутрішнє лице муру на осі цієї брами (у квадратного муру — однакове для всіх, у нового — своє). */
		int g(int side) {
			return w.gate[side];
		}

		boolean inside(double x, double z) {
			return w.inside(x, z);
		}

		/** Глибина в місті: 0 — поза мурами, 1–2 — на мурі, далі — усередині. */
		int depth(double x, double z) {
			return w.depthAt((int) Math.floor(x), (int) Math.floor(z));
		}

		int side(double x, double z) {
			return SettlementPieces.Wall.side((int) Math.floor(x) - cx, (int) Math.floor(z) - cz);
		}

		/** Точка на кільці: сторона, відстань від центру, зсув уздовж стіни, висота. */
		BlockPos at(int side, int d, int l, int y) {
			return switch (side) {
				case 0 -> new BlockPos(cx + d, y, cz + l);
				case 1 -> new BlockPos(cx - d, y, cz + l);
				case 2 -> new BlockPos(cx + l, y, cz + d);
				default -> new BlockPos(cx + l, y, cz - d);
			};
		}

		int lateral(int side, double x, double z) {
			return side <= 1 ? (int) Math.floor(z) - cz : (int) Math.floor(x) - cx;
		}
	}

	private static List<City> cache;
	private static ServerLevel cacheLevel;
	/** Брама, відчинена поза часом (місто:сторона → до якого тіку). */
	private static final Map<Long, Long> override = new HashMap<>();
	private static final Map<UUID, long[]> escort = new HashMap<>(); // гравець → {id міста, id вартового, до тіку}
	private static final Map<UUID, Long> warned = new HashMap<>();

	/** Перелік міст скинути (нове місто зареєстроване). */
	public static void forget() {
		cache = null;
	}

	static List<City> cities(Level level) {
		if (!(level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD)
			return List.of();
		if (cache == null || cacheLevel != sl) {
			cacheLevel = sl;
			override.clear();
			escort.clear();
			List<City> out = new ArrayList<>();
			for (Settlement s : SettlementData.get(sl).all()) {
				int[] w = s.extra.getIntArray("Wall");
				if (w.length >= 8) {
					// з 10-го числа — прямокутники кварталів, за якими йде мур (старі міста — квадрат)
					int[] rects = w.length > 10 ? java.util.Arrays.copyOfRange(w, 9, w.length) : CityWall.square(w[0], w[1], w[2]);
					out.add(new City(s, w[0], w[1], w[2], w[3], new int[] {w[4], w[5], w[6], w[7]}, CityWall.of(w[0], w[1], rects)));
				}
			}
			cache = out;
		}
		return cache;
	}

	@javax.annotation.Nullable
	static City of(Level level, Settlement s) {
		for (City c : cities(level))
			if (c.s == s)
				return c;
		return null;
	}

	/** Точка на дорозі за брамою, що дивиться в бік кута a (для валок, що в'їжджають у місто). */
	static BlockPos beyondGate(City c, double a, int out) {
		double dx = Math.cos(a), dz = Math.sin(a);
		int side = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? 0 : 1) : (dz >= 0 ? 2 : 3);
		return c.at(side, c.g(side) + out, 0, c.gates[side] + 1);
	}

	static City cityAt(Level level, double x, double z, int margin) {
		for (City c : cities(level))
			if (c.w.near(x, z, margin))
				return c;
		return null;
	}

	/** Блок мурів (усе кільце від глибокого фундаменту до неба — щоб і не підкопатись). */
	static boolean guarded(Level level, BlockPos p) {
		for (City c : cities(level)) {
			if (c.w.wallAt(p.getX(), p.getZ()) && p.getY() >= c.cy - 48)
				return true;
		}
		return false;
	}

	// ------------------------------------------------------------------ захист мурів

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void breakBlock(BlockEvent.BreakEvent ev) {
		if (ev.getPlayer() != null && ev.getPlayer().getAbilities().instabuild)
			return;
		if (ev.getLevel() instanceof Level l && guarded(l, ev.getPos())) {
			ev.setCanceled(true);
			if (ev.getPlayer() != null)
				ev.getPlayer().displayClientMessage(Component.literal("§7Міський мур класти не на день — і розібрати його не дадуть."), true);
		}
	}

	@SubscribeEvent
	public static void explode(ExplosionEvent.Detonate ev) {
		if (!ev.getLevel().isClientSide())
			ev.getAffectedBlocks().removeIf(p -> guarded(ev.getLevel(), p));
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void place(BlockEvent.EntityPlaceEvent ev) {
		// у брамі нічого не ставимо: ні щоб підперти стулку, ні щоб перелізти
		if (!(ev.getLevel() instanceof Level l) || ev.getEntity() instanceof ServerPlayer sp && sp.getAbilities().instabuild)
			return;
		for (City c : cities(l)) {
			int d = c.depth(ev.getPos().getX(), ev.getPos().getZ());
			if (d > 0 && d <= 3 && ev.getPos().getY() >= c.cy - 48) {
				ev.setCanceled(true);
				return;
			}
		}
	}

	// ------------------------------------------------------------------ брами

	static boolean dayOpen(Level l) {
		long t = l.getDayTime() % 24000L;
		return t >= OPEN_FROM && t < OPEN_TILL;
	}

	private static long key(City c, int side) {
		return (long) c.s.id * 8 + side;
	}

	static boolean shouldOpen(ServerLevel l, City c, int side) {
		Long until = override.get(key(c, side));
		return dayOpen(l) || until != null && until > l.getGameTime();
	}

	static void setGate(ServerLevel l, City c, int side, boolean open) {
		int gg = c.gates[side], W = c.g(side);
		Direction out = SettlementPieces.Wall.outward(side), ccw = out.getCounterClockWise();
		int leftL = 2 * (side <= 1 ? ccw.getStepZ() : ccw.getStepX());
		BlockPos centre = c.at(side, W + 1, 0, gg + 1);
		if (!l.isLoaded(centre) || !l.isLoaded(c.at(side, W + 1, 2, gg + 1)) || !l.isLoaded(c.at(side, W + 1, -2, gg + 1)))
			return;
		BlockState cur = l.getBlockState(centre);
		if (!(cur.getBlock() instanceof CityGateBlock) && !cur.isAir())
			return; // брами нема (стару стіну перебудовано) — не чіпаємо
		boolean isOpen = !(cur.getBlock() instanceof CityGateBlock);
		if (isOpen == open)
			return;
		for (int y = gg + 1; y <= gg + 5; y++)
			for (int l2 = -2; l2 <= 2; l2++) {
				BlockState outer, inner;
				if (!open) {
					outer = CityGateBlock.state(out, CityGateBlock.Shape.CLOSED);
					inner = Blocks.AIR.defaultBlockState();
				} else if (l2 == leftL) {
					outer = CityGateBlock.state(out, CityGateBlock.Shape.OPEN_LEFT);
					inner = CityGateBlock.state(out, CityGateBlock.Shape.HALF_LEFT);
				} else if (l2 == -leftL) {
					outer = CityGateBlock.state(out, CityGateBlock.Shape.OPEN_RIGHT);
					inner = CityGateBlock.state(out, CityGateBlock.Shape.HALF_RIGHT);
				} else {
					outer = inner = Blocks.AIR.defaultBlockState();
				}
				put(l, c.at(side, W + 1, l2, y), outer);
				put(l, c.at(side, W, l2, y), inner);
			}
		l.playSound(null, centre, open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.BLOCKS, 1.4F, 0.55F);
		l.playSound(null, centre, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.0F, 0.6F);
	}

	private static void put(ServerLevel l, BlockPos p, BlockState s) {
		BlockState was = l.getBlockState(p);
		if (was.isAir() || was.getBlock() instanceof CityGateBlock)
			l.setBlock(p, s, 3);
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void gateClick(PlayerInteractEvent.RightClickBlock ev) {
		if (!(ev.getLevel() instanceof ServerLevel l) || !(ev.getEntity() instanceof ServerPlayer sp) || !(l.getBlockState(ev.getPos()).getBlock() instanceof CityGateBlock))
			return;
		City c = cityAt(l, ev.getPos().getX(), ev.getPos().getZ(), 3);
		if (c == null || ev.getHand() != InteractionHand.MAIN_HAND)
			return;
		ev.setCanceled(true);
		ev.setCancellationResult(InteractionResult.SUCCESS);
		int side = c.side(ev.getPos().getX(), ev.getPos().getZ());
		boolean inside = c.depth(sp.getX(), sp.getZ()) >= 2;
		if (inside || hasPass(l, c.s, sp)) {
			override.put(key(c, side), l.getGameTime() + 200);
			setGate(l, c, side, true);
			sp.displayClientMessage(Component.literal(inside ? "§7Вартовий відсуває засув: «Виходь, доброї дороги.»" : "§7Вартовий глянув на перепустку й прочинив браму."), true);
		} else {
			l.playSound(null, ev.getPos(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1.0F, 0.6F);
			sp.displayClientMessage(Component.literal("§7Брама на засуві. Згори гукають: «Уночі не відчиняємо! Приходь удосвіта.»"), true);
		}
	}

	// ------------------------------------------------------------------ перепустки

	static long today(Level l) {
		return Village.day(l);
	}

	static boolean hasPass(Level l, Settlement s, ServerPlayer p) {
		CompoundTag t = s.extra.getCompound("Passes");
		String k = p.getUUID().toString();
		if (!t.contains(k))
			return false;
		long v = t.getLong(k);
		return v < 0 || v >= today(l);
	}

	private static void givePass(ServerLevel l, Settlement s, ServerPlayer p, long until) {
		CompoundTag t = s.extra.getCompound("Passes");
		t.putLong(p.getUUID().toString(), until);
		s.extra.put("Passes", t);
		SettlementData.get(l).changed();
	}

	private static int emeralds(ServerPlayer p) {
		return p.getInventory().clearOrCountMatchingItems(st -> st.is(Items.EMERALD), 0, p.inventoryMenu.getCraftSlots());
	}

	private static boolean pay(ServerPlayer p, int n) {
		if (p.getAbilities().instabuild)
			return true;
		if (emeralds(p) < n)
			return false;
		p.getInventory().clearOrCountMatchingItems(st -> st.is(Items.EMERALD), n, p.inventoryMenu.getCraftSlots());
		return true;
	}

	// ------------------------------------------------------------------ вартові

	public static boolean isGuard(SettlerEntity e) {
		return e.getPersistentData().contains(GUARD);
	}

	static boolean wallGuard(SettlerEntity e) {
		return e.getPersistentData().getInt(POST) >= GATE_GUARDS;
	}

	public static String title(SettlerEntity e) {
		return wallGuard(e) ? "Стрілець на мурах" : "Воротар";
	}

	static City city(SettlerEntity e) {
		int id = e.getPersistentData().getInt(GUARD);
		for (City c : cities(e.level()))
			if (c.s.id == id)
				return c;
		return null;
	}

	/** Місце вартового: воротарі вдень — перед брамою, увечері — за нею; стрільці — на мурі. */
	static BlockPos post(ServerLevel l, City c, int i) {
		if (i < GATE_GUARDS) {
			int side = i / 2, l2 = i % 2 == 0 ? -3 : 3;
			long t = l.getDayTime() % 24000L;
			boolean out = t >= OPEN_FROM && t < OPEN_TILL - 600;
			return c.at(side, out ? c.g(side) + 4 : c.g(side) - 4, l2, c.gates[side] + 1);
		}
		// стрільці — на вежах (кутових, а як їх нема — біля брам)
		int k = i - GATE_GUARDS;
		BlockPos col;
		if (!c.w.towers.isEmpty()) {
			int[] t = c.w.towers.get((k * c.w.towers.size() / wallGuards(c.s)) % c.w.towers.size());
			col = new BlockPos(t[0], 0, t[1]);
		} else
			col = c.at(k, c.g(k), 5, 0);
		int y = l.isLoaded(col) ? l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, col.getX(), col.getZ()) : c.cy + 8;
		return col.atY(y);
	}

	private static void spawnGuards(ServerLevel l, City c) {
		BlockPos centre = new BlockPos(c.cx, c.cy, c.cz);
		if (l.getNearestPlayer(c.cx + 0.5, c.cy, c.cz + 0.5, c.w.radius + 64, false) == null)
			return;
		for (int i = 0; i < GATE_GUARDS + wallGuards(c.s); i++) {
			BlockPos p = post(l, c, i);
			if (!l.isPositionEntityTicking(p) || l.getNearestPlayer(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 40, false) != null)
				continue;
			final int idx = i;
			boolean present = !l.getEntitiesOfClass(SettlerEntity.class, new AABB(p).inflate(64, 32, 64),
					e -> e.isAlive() && e.getPersistentData().getInt(GUARD) == c.s.id && e.getPersistentData().contains(GUARD) && e.getPersistentData().getInt(POST) == idx).isEmpty();
			if (present)
				continue;
			// убитого вартового заступає новий не раніше, ніж за день
			CompoundTag dead = c.s.extra.getCompound("GuardDead");
			if (dead.getLong("p" + i) > 0 && dead.getLong("p" + i) >= today(l))
				continue;
			SettlerEntity e = SettlementContent.settler.create(l);
			if (e == null)
				return;
			boolean fem = false;
			String name = PeopleNames.full(c.s.culture, PeopleNames.first(c.s.culture, fem, l.random), PeopleNames.family(c.s.culture, l.random), fem);
			e.setupTraveler(c.s, c.s.culture, Profession.FARMER, fem, name, 0);
			e.setTravelLook(0);
			e.getPersistentData().putInt(GUARD, c.s.id);
			e.getPersistentData().putInt(POST, i);
			boolean wallG = i >= GATE_GUARDS;
			e.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(wallG ? Items.CROSSBOW : Items.TRIDENT));
			e.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
			e.setDropChance(EquipmentSlot.MAINHAND, 0);
			e.setDropChance(EquipmentSlot.HEAD, 0);
			e.setPersistenceRequired();
			e.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, l.random.nextFloat() * 360, 0);
			l.addFreshEntity(e);
		}
	}

	/** Убитий вартовий: позначити, щоб новий прийшов лише завтра. */
	static void died(SettlerEntity e) {
		City c = city(e);
		if (c == null || !(e.level() instanceof ServerLevel l))
			return;
		CompoundTag dead = c.s.extra.getCompound("GuardDead");
		dead.putLong("p" + e.getPersistentData().getInt(POST), today(l) + 1);
		c.s.extra.put("GuardDead", dead);
		SettlementData.get(l).changed();
	}

	public static void tickNpc(SettlerEntity e) {
		if (!isGuard(e) || !(e.level() instanceof ServerLevel l) || e.tickCount % 10 != 0 || CityEvents.driven(e))
			return;
		if (!e.isAlive()) {
			return;
		}
		// вартові швидші за міщан: доганяють порушника, а не плентаються за ним
		net.minecraft.world.entity.ai.attributes.AttributeInstance spd = e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
		if (spd != null && spd.getBaseValue() < 0.34)
			spd.setBaseValue(0.34);
		City c = city(e);
		if (c == null)
			return;
		boolean wallG = wallGuard(e);
		// провадить порушника — тим займається обхід (tick міста)
		for (long[] es : escort.values())
			if (es[1] == e.getId())
				return;
		Monster m = l.getEntitiesOfClass(Monster.class, e.getBoundingBox().inflate(wallG ? 24 : 12, 8, wallG ? 24 : 12), x -> x.isAlive() && e.hasLineOfSight(x)).stream()
				.min((a, b) -> Double.compare(a.distanceToSqr(e), b.distanceToSqr(e))).orElse(null);
		if (m != null) {
			e.getLookControl().setLookAt(m, 30, 30);
			if (wallG) {
				if (e.tickCount % 30 == 0) {
					Arrow a = new Arrow(l, e);
					double dx = m.getX() - e.getX(), dz = m.getZ() - e.getZ(), dy = m.getY(0.4) - a.getY();
					a.shoot(dx, dy + Math.sqrt(dx * dx + dz * dz) * 0.12, dz, 2.2F, 2.0F);
					a.pickup = AbstractArrow.Pickup.DISALLOWED;
					a.setBaseDamage(4.0);
					l.addFreshEntity(a);
					e.swing(InteractionHand.MAIN_HAND);
					l.playSound(null, e.blockPosition(), SoundEvents.CROSSBOW_SHOOT, SoundSource.NEUTRAL, 1.0F, 1.0F);
				}
				return;
			}
			if (e.distanceToSqr(m) > 6.25) {
				e.getNavigation().moveTo(m, 0.9);
			} else if (e.tickCount % 20 == 0) {
				e.swing(InteractionHand.MAIN_HAND);
				m.hurt(e.damageSources().mobAttack(e), 7.0F);
				m.knockback(0.5, e.getX() - m.getX(), e.getZ() - m.getZ());
			}
			return;
		}
		int idx = e.getPersistentData().getInt(POST);
		BlockPos p = post(l, c, idx);
		if (wallG) {
			// обхід: туди-сюди вздовж муру
			// обхід: від своєї вежі до сусідньої й назад
			long phase = (l.getGameTime() / 400 + idx) % 2;
			BlockPos to = p;
			if (phase == 1 && c.w.towers.size() > 1) {
				int[] best = null;
				double bd = Double.MAX_VALUE;
				for (int[] t : c.w.towers) {
					double dd = Math.pow(t[0] - p.getX(), 2) + Math.pow(t[1] - p.getZ(), 2);
					if (dd > 4 && dd < bd) {
						bd = dd;
						best = t;
					}
				}
				if (best != null && bd < 60 * 60)
					to = new BlockPos(best[0], p.getY(), best[1]);
			}
			to = to.atY(l.isLoaded(to) ? l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, to.getX(), to.getZ()) : p.getY());
			if (e.getNavigation().isDone() && e.blockPosition().distSqr(to) > 4)
				e.getNavigation().moveTo(to.getX() + 0.5, to.getY(), to.getZ() + 0.5, 0.5);
			return;
		}
		double d2 = e.blockPosition().distSqr(p);
		if (d2 > 3) {
			if (e.getNavigation().isDone())
				e.getNavigation().moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, 0.6);
			// заблукав далеко — повертаємо на пост, лише коли ніхто не бачить
			if (d2 > 48 * 48 && l.getNearestPlayer(e, 48) == null && l.getNearestPlayer(p.getX(), p.getY(), p.getZ(), 48, false) == null)
				e.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		} else {
			Direction out = SettlementPieces.Wall.outward(idx / 2);
			e.getLookControl().setLookAt(e.getX() + out.getStepX() * 6, e.getEyeY(), e.getZ() + out.getStepZ() * 6);
		}
	}

	// ------------------------------------------------------------------ розмова з вартовим

	public static boolean interact(ServerPlayer sp, SettlerEntity e) {
		if (!isGuard(e))
			return false;
		City c = city(e);
		if (c == null)
			return false;
		ServerLevel l = sp.serverLevel();
		Settlement s = c.s;
		String speaker = e.getName().getString() + " · " + title(e);
		boolean pass = hasPass(l, s, sp);
		long v = s.extra.getCompound("Passes").getLong(sp.getUUID().toString());
		boolean permanent = pass && v < 0;
		int price = CityQuests.mood(s) <= -2 ? 4 : 2; // місто сердите на чужих — дорожче
		String text = permanent ? "Ти свій, тебе тут знають. Проходь, тільки не бешкетуй."
				: pass ? "Перепустка є, до дня " + v + ". Проходь." : "Стій. До міста " + s.name + " без перепустки не пускаємо. На три дні — " + (price == 2 ? "два смарагди" : "чотири смарагди: після всього, що було, місто чужим не довіряє") + ". Хто місту прислужився, тому й постійну дамо.";
		List<ForestStory.Opt> opts = new ArrayList<>();
		if (!permanent) {
			opts.add(new ForestStory.Opt("Перепустка на три дні (" + price + " смарагди)", () -> {
				if (!pay(sp, price)) {
					ForestStory.show(sp, e, speaker, "Без смарагдів — ніяк. Такий звичай.", List.of(ForestStory.bye("Зрозумів")));
					return;
				}
				givePass(l, s, sp, today(l) + 3);
				ForestStory.show(sp, e, speaker, "Ось, бери. Три дні ходиш вільно — і вдень, і вночі гукни варту, відчинимо.", List.of(ForestStory.bye("Дякую")));
			}));
			int rep = s.rep(sp.getUUID()) + (CityQuests.mood(s) >= 2 ? 30 : 0); // місто вдячне — і варта знає
			opts.add(new ForestStory.Opt(rep >= 30 ? "Постійна перепустка (мене тут знають)" : "Постійна перепустка (20 смарагдів)", () -> {
				if (rep < 30 && !pay(sp, 20)) {
					ForestStory.show(sp, e, speaker, "Двадцять смарагдів або добре слово від громади. Поки ні того, ні того.", List.of(ForestStory.bye("Шкода")));
					return;
				}
				givePass(l, s, sp, -1);
				ForestStory.show(sp, e, speaker, rep >= 30 ? "Про тебе говорять добре. Відтепер ти тут свій." : "Ну, гроші — теж слово. Відтепер ти тут свій.", List.of(ForestStory.bye("Дякую")));
			}));
		}
		opts.add(new ForestStory.Opt("Коли відчиняєте браму?", () -> ForestStory.show(sp, e, speaker,
				"Удосвіта відчиняємо, на смерканні зачиняємо. Хто всередині — того завжди випустимо. А мур не чіпай: його ні кайлом, ні порохом не взяти.",
				List.of(ForestStory.bye("Ясно")))));
		opts.add(ForestStory.bye("Бувай"));
		ForestStory.show(sp, e, speaker, text, opts);
		e.getLookControl().setLookAt(sp);
		return true;
	}

	// ------------------------------------------------------------------ обхід: брами, пости, порушники

	/** Де зупинилось прочісування муру від дерев (місто → рядок сітки). */
	private static final Map<Integer, Integer> CLEAN = new HashMap<>();

	/**
	 * Дерева із сусідніх чанків виростають уже після муру й пускають колоди та листя в зубці й прохід. Мур і смугу під ним
	 * (до 8 блоків углиб) потроху прочісуємо: кілька рядків сітки за раз, лише в завантажених чанках.
	 */
	static void clearTrees(ServerLevel l, City c) {
		CityWall w = c.w;
		int row = CLEAN.getOrDefault(c.s.id, 0);
		BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
		for (int i = 0; i < 6; i++, row++) {
			if (row >= w.sx)
				row = 0;
			int x = w.x0 + row;
			for (int z = w.z0; z < w.z0 + w.sz; z++) {
				int d = w.depthAt(x, z);
				if (d == 0 || d > 8 || !l.isLoaded(m.set(x, c.cy, z)))
					continue;
				for (int y = c.cy - 12; y <= c.cy + 40; y++) {
					net.minecraft.world.level.block.state.BlockState s = l.getBlockState(m.setY(y));
					if (s.is(net.minecraft.tags.BlockTags.LOGS) || s.is(net.minecraft.tags.BlockTags.LEAVES))
						l.setBlock(m, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2);
				}
			}
		}
		CLEAN.put(c.s.id, row);
	}

	@SubscribeEvent
	public static void tick(TickEvent.LevelTickEvent ev) {
		if (ev.phase != TickEvent.Phase.END || !(ev.level instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || l.getGameTime() % 20 != 0)
			return;
		List<City> cs = cities(l);
		if (cs.isEmpty())
			return;
		long now = l.getGameTime();
		override.values().removeIf(t -> t < now);
		for (City c : cs) {
			if (l.getNearestPlayer(c.cx + 0.5, c.cy, c.cz + 0.5, c.w.radius + 96, false) == null)
				continue;
			for (int side = 0; side < 4; side++)
				setGate(l, c, side, shouldOpen(l, c, side));
			if (now % 200 == 0)
				spawnGuards(l, c);
			if (now % 100 == 0)
				clearTrees(l, c);
			for (ServerPlayer sp : l.players())
				watchPlayer(l, c, sp, now);
		}
		escort.entrySet().removeIf(en -> en.getValue()[2] < now || l.getPlayerByUUID(en.getKey()) == null);
	}

	private static SettlerEntity nearestGuard(ServerLevel l, City c, net.minecraft.world.entity.Entity near, double r, boolean gateOnly) {
		return l.getEntitiesOfClass(SettlerEntity.class, near.getBoundingBox().inflate(r, 16, r),
				e -> e.isAlive() && isGuard(e) && e.getPersistentData().getInt(GUARD) == c.s.id && (!gateOnly || !wallGuard(e))).stream()
				.min((a, b) -> Double.compare(a.distanceToSqr(near), b.distanceToSqr(near))).orElse(null);
	}

	private static void watchPlayer(ServerLevel l, City c, ServerPlayer sp, long now) {
		if (sp.isSpectator() || sp.getAbilities().instabuild)
			return;
		if (!c.w.near(sp.getX(), sp.getZ(), 6))
			return;
		int d = c.depth(sp.getX(), sp.getZ());
		boolean pass = hasPass(l, c.s, sp);
		int side = c.side(sp.getX(), sp.getZ());
		int lat = c.lateral(side, sp.getX(), sp.getZ());
		int along = (int) Math.floor(side <= 1 ? (sp.getX() - c.cx) * (side == 0 ? 1 : -1) : (sp.getZ() - c.cz) * (side == 2 ? 1 : -1));
		Direction out = SettlementPieces.Wall.outward(side);
		// перед брамою без перепустки — воротар зупиняє
		if (!pass && along >= c.g(side) && along <= c.g(side) + 4 && Math.abs(lat) <= 3) {
			SettlerEntity g = nearestGuard(l, c, sp, 14, true);
			if (g != null) {
				sp.setDeltaMovement(out.getStepX() * 0.55, 0.12, out.getStepZ() * 0.55);
				sp.hurtMarked = true;
				g.getLookControl().setLookAt(sp);
				Long w = warned.get(sp.getUUID());
				if (w == null || now - w > 100) {
					warned.put(sp.getUUID(), now);
					sp.displayClientMessage(Component.literal("§6" + g.getName().getString() + ": §fСтій! Без перепустки не можна. Поговори зі мною."), false);
				}
			}
			return;
		}
		// переліз через мур — вартовий хапає й тягне до брами і геть за неї. Відпускає лише за мурами: раніше вів до брами
		// й відпускав ще в місті, а біля самого муру (глибина ≤3) переставав тягти зовсім.
		long[] es = escort.get(sp.getUUID());
		if (es == null) {
			if (pass || d <= 3)
				return;
			SettlerEntity g = nearestGuard(l, c, sp, 96, true);
			if (g == null)
				return;
			es = new long[] {c.s.id, g.getId(), now + 2400};
			escort.put(sp.getUUID(), es);
			sp.displayClientMessage(Component.literal("§6" + g.getName().getString() + ": §fГей, ти як сюди потрапив?! А ну геть з міста!"), false);
		}
		if (es[0] != c.s.id)
			return;
		if (!(l.getEntity((int) es[1]) instanceof SettlerEntity g) || !g.isAlive()) {
			escort.remove(sp.getUUID());
			return;
		}
		// найближча брама
		int best = 0;
		double bd = Double.MAX_VALUE;
		for (int s2 = 0; s2 < 4; s2++) {
			BlockPos gp = c.at(s2, c.g(s2), 0, c.gates[s2]);
			double dd = gp.distSqr(sp.blockPosition());
			if (dd < bd) {
				bd = dd;
				best = s2;
			}
		}
		BlockPos exit = c.at(best, c.g(best) + 8, 0, c.gates[best] + 1);
		// за мурами й далеко від брами — відпустив
		if (d == 0 && sp.blockPosition().distSqr(exit) < 5 * 5 || d == 0 && bd > 20 * 20) {
			escort.remove(sp.getUUID());
			sp.displayClientMessage(Component.literal("§6" + g.getName().getString() + ": §fІ щоб я тебе тут більше не бачив! Захочеш назад — купи перепустку, як усі люди."), false);
			return;
		}
		double gd = g.distanceToSqr(sp);
		if (gd > 4 * 4) { // біжить навздогін
			g.getNavigation().moveTo(sp, 1.45);
			g.setSprinting(true);
			if (gd > 9 * 9)
				return;
		}
		// схопив: тягне за собою — спершу до брами по осі вулиці, тоді крізь браму геть; гравець ледве опирається
		g.getLookControl().setLookAt(sp);
		int ga = (int) Math.floor(best <= 1 ? (sp.getX() - c.cx) * (best == 0 ? 1 : -1) : (sp.getZ() - c.cz) * (best == 2 ? 1 : -1));
		int gl = c.lateral(best, sp.getX(), sp.getZ());
		// вартовий іде вулицями (навігація), гравця тягне за ним; на осі брами — просто крізь браму геть
		BlockPos aim = Math.abs(gl) > 1 && ga < c.g(best) - 1 ? c.at(best, c.g(best) - 2, 0, c.gates[best] + 1) : exit;
		g.getNavigation().moveTo(aim.getX() + 0.5, aim.getY(), aim.getZ() + 0.5, 1.25);
		sp.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 3, false, false));
		Vec3 toG = g.position().subtract(sp.position()).multiply(1, 0, 1);
		Vec3 v = toG.lengthSqr() > 1.8 * 1.8 ? toG.normalize().scale(0.34) : g.getDeltaMovement().multiply(1, 0, 1).scale(1.15);
		if (toG.lengthSqr() <= 1.8 * 1.8 && v.lengthSqr() < 0.01) // вартовий стоїть — штовхаємо просто до мети
			v = Vec3.atCenterOf(aim).subtract(sp.position()).multiply(1, 0, 1).normalize().scale(0.28);
		sp.setDeltaMovement(v.x, sp.onGround() && sp.horizontalCollision ? 0.42 : sp.getDeltaMovement().y, v.z);
		sp.hurtMarked = true;
		if (now % 40 == 0)
			sp.hurt(l.damageSources().mobAttack(g), 0.5F); // штурхає
		if (bd < 14 * 14) {
			override.put(key(c, best), now + 200);
			setGate(l, c, best, true);
		}
	}
}
