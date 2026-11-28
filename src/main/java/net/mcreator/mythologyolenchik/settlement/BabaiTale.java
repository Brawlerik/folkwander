package net.mcreator.mythologyolenchik.settlement;

import static net.minecraft.world.level.block.Blocks.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import net.mcreator.mythologyolenchik.forest.ForestEdits;
import net.mcreator.mythologyolenchik.forest.ForestItems;
import net.mcreator.mythologyolenchik.quest.Adventurer;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * B. «Останній стукіт» (Квестова біблія B1–B4). Бабай — не агресивний моб: режисер нічних сцен вибирає одну велику сцену за ніч
 * на місцевість (20 у селах, 22 біля дому гравця, 5 у дорозі), не повторює ту саму поспіль, зважає на темряву, вікна/двері,
 * NPC, бій і чи не в шахті гравець. Стани: невідоме страхіття → спостерігач → надокучливий гість (знайшов справжній дім —
 * ліжко, у якому гравець спав кілька разів біля будівлі) → переслідувач (якщо його часто проганяють). Бабай з'являється й
 * зникає лише поза поглядом, нічого не ламає й не краде. Великий квест — шість актів: чутки й зачіпки → одне контрольоване
 * зникнення дитини → засідка → лісова хатина → нутро торби (ізольована кімната) → «останній стукіт» і фіксований фінал:
 * душі затягують Бабая в його ж торбу. Після цього всі його появи у світі вимикаються. Тіло — тимчасове (ендермен із торбою).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class BabaiTale {
	static final WaysideSites.Site HUT = WaysideSites.Site.BABAI_BARN;
	static final int VILLAGE = 0, HOME = 1, ROAD = 2;
	static final int UNKNOWN = 0, WATCHER = 1, GUEST = 2, STALKER = 3;

	private BabaiTale() {
	}

	static void wire() {
		Story.BUILDERS.put(HUT.id, BabaiTale::hut);
		Story.TALKERS.put("babai", BabaiTale::talk);
		Story.SOLVED.put(HUT.id, BabaiTale::childFound);
		Story.STEPPED.put(HUT.id, (l, s, step, p) -> {
			if (step == 1)
				bridge(l, s);
		});
		Story.WATCHERS.add(BabaiTale::watch);
		Story.SERVICES.add(new Story.Service() {
			@Override
			public void options(ServerPlayer sp, SettlerEntity e, SettlementData.Settlement s, ListTag opts) {
				if (s == null || s.city())
					return;
				if (gone(sp.serverLevel()))
					Services.opt(opts, "Пам'ятаєте старого з торбою?", 339);
				else if (!Quests.isDone(sp, Quest.BABAI) && (data(sp).getInt("Enc") >= 2 || Quests.isActive(sp, Quest.BABAI) && Quests.step(sp, Quest.BABAI) == 0))
					Services.opt(opts, "Чи не бачили вночі старого з торбою?", 330);
			}

			@Override
			public boolean action(ServerPlayer sp, SettlerEntity e, int a) {
				if (a == 330) {
					witness(sp, e);
					return true;
				}
				if (a == 339) {
					String[] memory = {"Кажуть, торба його осипалась пилом, а душі пішли вгору. Онука тепер спить спокійно.",
							"Ото було! Цілу осінь у шибки шкрябав. А тепер — тиша, аж дивно.",
							"Мати лякала: «Не будеш спати — Бабай забере». Тепер дітей лякати нічим, хіба вовком."};
					Dialogue.open(sp, e, memory[Math.floorMod(e.getUUID().hashCode(), memory.length)]);
					return true;
				}
				return false;
			}
		});
	}

	static CompoundTag data(ServerPlayer p) {
		return Story.data(p, "MOBabai");
	}

	static boolean gone(ServerLevel level) {
		return SettlementData.get(level.getServer().overworld()).global.getBoolean("BabaiGone");
	}

	static int stage(ServerPlayer p) {
		CompoundTag d = data(p);
		if (d.getInt("Chased") >= 3)
			return STALKER;
		if (d.contains("Home") && d.getInt("Enc") >= 4)
			return GUEST;
		return d.getInt("Enc") >= 2 ? WATCHER : UNKNOWN;
	}

	// ================================================================ істота: тіло, мозок, кроки сцени

	/** Один крок сцени: дійти, постояти (дивлячись), зробити, піти. */
	private interface Beat {
		/** true — крок виконано. */
		boolean tick(Act a, EnderMan b, ServerLevel level);
	}

	static final class Act {
		final UUID body, player;
		final Deque<Beat> beats = new ArrayDeque<>();
		final String scene, role;
		int age, waited, seenFor, hits;
		boolean leaving;
		BlockPos away;
		Runnable onEnd;

		Act(UUID body, UUID player, String scene, String role) {
			this.body = body;
			this.player = player;
			this.scene = scene;
			this.role = role;
		}

		Act go(BlockPos to, double speed) {
			beats.add((a, b, l) -> {
				if (b.distanceToSqr(Vec3.atBottomCenterOf(to)) < 1.8 || a.waited++ > 400) {
					a.waited = 0;
					b.getNavigation().stop();
					return true;
				}
				if (b.tickCount % 10 == 0)
					b.getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, speed);
				return false;
			});
			return this;
		}

		Act hold(int ticks, BlockPos look) {
			beats.add((a, b, l) -> {
				b.getNavigation().stop();
				if (look != null)
					b.getLookControl().setLookAt(look.getX() + .5, look.getY() + .5, look.getZ() + .5);
				return a.waited++ >= ticks && reset(a);
			});
			return this;
		}

		Act watchPlayer(int ticks) {
			beats.add((a, b, l) -> {
				ServerPlayer p = l.getServer().getPlayerList().getPlayer(a.player);
				if (p != null)
					b.getLookControl().setLookAt(p, 10, 10);
				return a.waited++ >= ticks && reset(a);
			});
			return this;
		}

		Act run(Runnable r) {
			beats.add((a, b, l) -> {
				r.run();
				return true;
			});
			return this;
		}

		Act then(int ticks, Runnable r) {
			hold(ticks, null);
			return run(r);
		}

		Act leave() {
			beats.add((a, b, l) -> {
				a.leaving = true;
				return false;
			});
			return this;
		}

		private static boolean reset(Act a) {
			a.waited = 0;
			return true;
		}
	}

	private static final Map<UUID, Act> ACTS = new HashMap<>();

	static Act spawn(ServerLevel level, ServerPlayer p, BlockPos near, int min, int max, String scene, String role) {
		if (gone(level))
			return null;
		for (Act a : ACTS.values())
			if (a.player.equals(p.getUUID()) && !a.role.equals("pocket"))
				return null;
		BlockPos at = StoryTales.hiddenSpot(level, near, min, max, 3);
		if (at == null)
			return null;
		EnderMan b = StoryTales.spawnTale(level, EntityType.ENDERMAN, "babai", "Бабай", Vec3.atBottomCenterOf(at));
		if (b == null)
			return null;
		b.setCarriedBlock(BROWN_WOOL.defaultBlockState());
		b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(.22);
		b.setSilent(true);
		Act a = new Act(b.getUUID(), p.getUUID(), scene, role);
		ACTS.put(b.getUUID(), a);
		CompoundTag d = data(p);
		d.putInt("Enc", d.getInt("Enc") + 1);
		return a;
	}

	@SubscribeEvent
	public static void brain(TickEvent.LevelTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || ACTS.isEmpty())
			return;
		for (Act a : new ArrayList<>(ACTS.values())) {
			Entity e = level.getEntity(a.body);
			if (!(e instanceof EnderMan b)) {
				if (level.dimension() == net.minecraft.world.level.Level.OVERWORLD && a.age++ > 40)
					end(a, null);
				continue;
			}
			a.age++;
			ServerPlayer p = level.getServer().getPlayerList().getPlayer(a.player);
			if (p == null || p.level() != level || p.distanceToSqr(b) > 120 * 120) {
				end(a, b);
				continue;
			}
			if (!a.role.equals("pocket") && react(a, b, p, level))
				continue;
			if (a.role.equals("pocket")) {
				resew(a, b, p, level);
				continue;
			}
			if (a.leaving) {
				leaveTick(a, b, level);
				continue;
			}
			Beat beat = a.beats.peek();
			if (beat == null)
				a.leaving = true;
			else if (beat.tick(a, b, level))
				a.beats.poll();
			if (a.age > 3000)
				a.leaving = true;
		}
	}

	private static void leaveTick(Act a, EnderMan b, ServerLevel level) {
		if (a.away == null) {
			a.away = StoryTales.hiddenSpot(level, b.blockPosition(), 14, 26, 3);
			if (a.away == null)
				a.away = b.blockPosition().offset(level.random.nextInt(31) - 15, 0, level.random.nextInt(31) - 15);
		}
		if (b.tickCount % 10 == 0)
			b.getNavigation().moveTo(a.away.getX() + .5, a.away.getY(), a.away.getZ() + .5, .9);
		boolean unseen = !StoryTales.seenByAnyone(level, b.position()) && !StoryTales.seenByAnyone(level, b.position().add(0, 2.4, 0));
		if (unseen && (b.distanceToSqr(Vec3.atBottomCenterOf(a.away)) < 4 || a.age % 400 == 0 || nearestPlayer(level, b) > 18))
			end(a, b);
	}

	private static double nearestPlayer(ServerLevel level, Entity b) {
		double best = 999;
		for (ServerPlayer p : level.players())
			best = Math.min(best, p.distanceTo(b));
		return best;
	}

	private static void end(Act a, EnderMan b) {
		ACTS.remove(a.body);
		if (b != null)
			b.discard();
		if (a.onEnd != null)
			a.onEnd.run();
	}

	/** Загальні реакції поза сценарієм: світло, погляд у відповідь, переслідування, близький підхід зі зброєю. */
	private static boolean react(Act a, EnderMan b, ServerPlayer p, ServerLevel level) {
		double dist = p.distanceTo(b);
		boolean seen = StoryTales.seen(p, b.position().add(0, 2.2, 0)) || StoryTales.seen(p, b.position().add(0, 1, 0));
		a.seenFor = seen ? a.seenFor + 1 : Math.max(0, a.seenFor - 2);
		int st = stage(p);
		// невідоме страхіття не дає себе роздивитися
		if (st == UNKNOWN && seen && dist < 22 && !a.leaving && !a.role.equals("ambush")) {
			a.leaving = true;
			return false;
		}
		// світло проганяє: прикриває обличчя й відступає, але не стає безсилим
		if (dist < 6.5 && !a.leaving && lightIn(p)) {
			level.playSound(null, b.blockPosition(), SoundEvents.WOOL_HIT, SoundSource.HOSTILE, .8F, .5F);
			b.getLookControl().setLookAt(b.getX() - (p.getX() - b.getX()), b.getEyeY(), b.getZ() - (p.getZ() - b.getZ()));
			Story.hint(p, "Він прикрив обличчя довгими пальцями від світла й повільно відступив.");
			a.leaving = true;
			if (a.role.equals("ambush"))
				ambushOutcome(p, "scared");
			return false;
		}
		// гравець бачить його довго — помічає, що на нього дивляться: схиляє голову й відходить
		if (a.seenFor > 60 && !a.leaving && !a.role.equals("ambush")) {
			b.getLookControl().setLookAt(p, 30, 30);
			if (a.seenFor == 61)
				Story.hint(p, "Він помітив, що ти дивишся. Повільно схилив голову набік...");
			if (a.seenFor > 90)
				a.leaving = true;
			return true;
		}
		// раптовий неприродний випад, коли гравець зі зброєю впритул
		if (dist < 3 && p.getMainHandItem().getItem() instanceof SwordItem && b.tickCount % 20 == 0) {
			Vec3 side = new Vec3(b.getZ() - p.getZ(), 0, p.getX() - b.getX()).normalize().scale(1.1);
			b.setDeltaMovement(side.x, .25, side.z);
			b.hurtMarked = true;
			level.playSound(null, b.blockPosition(), SoundEvents.WOOL_STEP, SoundSource.HOSTILE, 1.5F, .4F);
		}
		// переслідування: гравець біжить за ним
		if (a.leaving && p.isSprinting() && dist < 14 && b.tickCount % 40 == 0) {
			CompoundTag d = data(p);
			if (!d.getBoolean("ChaseNow" + a.body.hashCode())) {
				d.putBoolean("ChaseNow" + a.body.hashCode(), true);
				d.putInt("Chased", d.getInt("Chased") + 1);
			}
		}
		return false;
	}

	static boolean lightIn(ServerPlayer p) {
		for (InteractionHand h : InteractionHand.values()) {
			ItemStack s = p.getItemInHand(h);
			if (s.is(Items.LANTERN) || s.is(Items.SOUL_LANTERN) || s.is(Items.TORCH) || s.is(Items.SOUL_TORCH) || s.is(Items.GLOWSTONE) || s.is(Items.SHROOMLIGHT))
				return true;
		}
		return false;
	}

	@SubscribeEvent
	public static void noTeleport(EntityTeleportEvent.EnderEntity event) {
		if (StoryTales.isTale(event.getEntity(), "babai"))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void noTarget(LivingChangeTargetEvent event) {
		if (StoryTales.isTale(event.getEntity(), "babai"))
			event.setCanceled(true);
	}

	/** Меч його не вбиває: ухиляється або відштовхує; утретє — розсіюється й повертається іншої ночі. */
	@SubscribeEvent
	public static void hurt(LivingHurtEvent event) {
		Entity e = event.getEntity();
		if (!StoryTales.isTale(e, "babai") || !(e instanceof EnderMan b))
			return;
		event.setCanceled(true);
		Act a = ACTS.get(b.getUUID());
		if (!(event.getSource().getEntity() instanceof ServerPlayer p) || a == null)
			return;
		ServerLevel level = p.serverLevel();
		a.hits++;
		Vec3 push = p.position().subtract(b.position()).normalize().scale(.9);
		p.setDeltaMovement(push.x, .3, push.z);
		p.hurtMarked = true;
		level.playSound(null, b.blockPosition(), SoundEvents.WOOL_HIT, SoundSource.HOSTILE, 1.5F, .4F);
		if (a.role.equals("pocket"))
			return;
		if (a.role.equals("ambush"))
			ambushOutcome(p, "held");
		if (a.hits >= 3) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, b.getX(), b.getY() + 1.4, b.getZ(), 50, .4, 1.2, .4, .02);
			level.playSound(null, b.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 1.5F, .5F);
			CompoundTag d = data(p);
			d.putInt("Chased", d.getInt("Chased") + 1);
			Story.hint(p, "Він розсипався сірим димом... але щось підказує: він повернеться.");
			end(a, b);
		} else {
			Story.hint(p, a.hits == 1 ? "Ухилився з неприродною швидкістю." : "Відштовхнув тебе торбою — і навіть не озирнувся.");
			a.leaving = true;
		}
	}

	// ================================================================ режисер нічних сцен

	private interface SceneFn {
		boolean run(Ctx c);
	}

	private record Scene(String id, int where, boolean big, int minStage, SceneFn fn) {
	}

	static final class Ctx {
		final ServerPlayer p;
		final ServerLevel level;
		final SettlementData.Settlement s;
		final BlockPos home;
		final CompoundTag d;

		Ctx(ServerPlayer p, SettlementData.Settlement s, BlockPos home) {
			this.p = p;
			this.level = p.serverLevel();
			this.s = s;
			this.home = home;
			this.d = data(p);
		}

		void hear(BlockPos at, String text) {
			if (p.blockPosition().distSqr(at) < 26 * 26)
				Story.hint(p, text);
		}
	}

	private static final List<Scene> SCENES = new ArrayList<>();

	private static void scene(String id, int where, boolean big, int minStage, SceneFn fn) {
		SCENES.add(new Scene(id, where, big, minStage, fn));
	}

	private static void watch(ServerPlayer p) {
		if (!Story.overworld(p) || p.isSpectator())
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag d = data(p);
		quest(p, level, d);
		if (gone(level) || p.tickCount % 40 != 3 || !StoryTales.night(level))
			return;
		// не в бою, не в шахті
		if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 400)
			return;
		if (p.getY() < level.getSeaLevel() - 10 && level.getBrightness(LightLayer.SKY, p.blockPosition()) == 0)
			return;
		if (!StoryTales.pocket(p).isEmpty() || p.isSleeping())
			return;
		long night = StoryTales.nightId(level);
		if (d.getLong("PlanNight") != night) {
			d.putLong("PlanNight", night);
			int roll = level.random.nextInt(100);
			d.putInt("Plan", roll < 45 ? 2 : roll < 80 ? 1 : 0); // 2 — велика сцена, 1 — лише звук чи тінь, 0 — тиша
			d.putInt("Small", 0);
		}
		int plan = d.getInt("Plan");
		if (plan == 0)
			return;
		BlockPos home = d.contains("Home") ? BlockPos.of(d.getLong("Home")) : null;
		SettlementData.Settlement s = StoryTales.villageAt(p, 4);
		int where = home != null && Story.hdist(p, home) < 26 ? HOME : s != null ? VILLAGE : ROAD;
		if (where == ROAD && (stage(p) < WATCHER || level.random.nextInt(4) != 0))
			return;
		boolean big = plan == 2 && d.getLong("BigNight") != night && !areaUsed(level, p.blockPosition(), night) && level.random.nextInt(where == ROAD ? 90 : 45) == 0;
		boolean small = !big && d.getInt("Small") < 2 && level.random.nextInt(110) == 0;
		if (!big && !small)
			return;
		if (SCENES.isEmpty())
			register();
		Ctx c = new Ctx(p, s, home);
		List<Scene> pool = new ArrayList<>();
		String last = d.getString("Last"), last2 = d.getString("Last2");
		for (Scene sc : SCENES)
			if (sc.where == where && sc.big == big && stage(p) >= sc.minStage && !sc.id.equals(last) && !sc.id.equals(last2))
				pool.add(sc);
		java.util.Collections.shuffle(pool, new java.util.Random(level.random.nextLong()));
		for (int i = 0; i < Math.min(5, pool.size()); i++) {
			Scene sc = pool.get(i);
			if (sc.fn.run(c)) {
				d.putString("Last2", last);
				d.putString("Last", sc.id);
				if (big) {
					d.putLong("BigNight", night);
					markArea(level, p.blockPosition(), night);
				} else
					d.putInt("Small", d.getInt("Small") + 1);
				return;
			}
		}
	}

	private static boolean areaUsed(ServerLevel level, BlockPos at, long night) {
		CompoundTag g = SettlementData.get(level).global.getCompound("BabaiAreas");
		return g.getLong((at.getX() >> 7) + "_" + (at.getZ() >> 7)) == night;
	}

	private static void markArea(ServerLevel level, BlockPos at, long night) {
		SettlementData data = SettlementData.get(level);
		CompoundTag g = data.global.getCompound("BabaiAreas");
		g.putLong((at.getX() >> 7) + "_" + (at.getZ() >> 7), night);
		data.global.put("BabaiAreas", g);
		data.changed();
	}

	// ------------------------------------------------------------------ геометрія: вікна, двері, NPC

	record Window(BlockPos glass, Direction out, BlockPos stand, BlockPos inside) {
	}

	static boolean glass(BlockState s) {
		return s.is(Tags.Blocks.GLASS_PANES) || s.is(Tags.Blocks.GLASS);
	}

	/** Вікно будівлі: скло в стіні, з точкою стояння надворі (без телепорту в полі зору). */
	static Window window(ServerLevel level, SettlementData.Building b, int pick) {
		var box = b.box();
		List<Window> found = new ArrayList<>();
		for (int y = b.door().getY(); y <= b.door().getY() + 5; y++)
			for (int x = box.minX(); x <= box.maxX(); x++)
				for (int z = box.minZ(); z <= box.maxZ(); z++) {
					BlockPos q = new BlockPos(x, y, z);
					if (!glass(level.getBlockState(q)))
						continue;
					Window w = windowAt(level, q, box.getCenter());
					if (w != null)
						found.add(w);
				}
		return found.isEmpty() ? null : found.get(Math.floorMod(pick, found.size()));
	}

	static Window windowAt(ServerLevel level, BlockPos q, net.minecraft.core.Vec3i center) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos o = q.relative(d), in = q.relative(d.getOpposite());
			if (!level.getBlockState(o).isAir() || level.getBlockState(in).isSolid())
				continue;
			if (o.distSqr(center) < in.distSqr(center))
				continue;
			for (int k = 0; k <= 3; k++) {
				BlockPos st = o.below(k);
				if (StoryTales.standable(level, st, 3) || StoryTales.standable(level, st, 2))
					return new Window(q, d, st, in);
			}
		}
		return null;
	}

	/** Вікна навколо дому гравця (без даних про будівлю): скло з повітрям з обох боків, «надвір» — далі від ліжка. */
	static List<Window> homeWindows(ServerLevel level, BlockPos home) {
		List<Window> out = new ArrayList<>();
		for (BlockPos q : BlockPos.betweenClosed(home.offset(-9, -2, -9), home.offset(9, 6, 9)))
			if (glass(level.getBlockState(q))) {
				Window w = windowAt(level, q.immutable(), home);
				if (w != null)
					out.add(w);
			}
		return out;
	}

	static BlockPos doorNear(ServerLevel level, BlockPos at, int r) {
		BlockPos best = null;
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-r, -2, -r), at.offset(r, 3, r))) {
			BlockState s = level.getBlockState(q);
			if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER && (best == null || q.distSqr(at) < best.distSqr(at)))
				best = q.immutable();
		}
		return best;
	}

	/** Точка надворі перед дверима (той бік, де нема стелі). */
	static BlockPos outsideDoor(ServerLevel level, BlockPos door) {
		BlockState s = level.getBlockState(door);
		Direction f = s.hasProperty(DoorBlock.FACING) ? s.getValue(DoorBlock.FACING) : Direction.NORTH;
		for (Direction d : new Direction[] {f, f.getOpposite()}) {
			BlockPos q = door.relative(d, 2);
			if (level.canSeeSky(q.above(3)) && StoryTales.standable(level, q, 2))
				return q;
		}
		return door.relative(f, 2);
	}

	static List<SettlerEntity> settlers(ServerLevel level, BlockPos at, double r, Predicate<SettlerEntity> ok) {
		return level.getEntitiesOfClass(SettlerEntity.class, new AABB(at).inflate(r), e -> e.isAlive() && !Story.owns(e) && ok.test(e));
	}

	static SettlementData.Building near(Ctx c, double max, Predicate<SettlementData.Building> ok) {
		if (c.s == null)
			return null;
		SettlementData.Building best = null;
		double bd = max * max;
		for (SettlementData.Building b : c.s.buildings) {
			if (b.door() == null || !ok.test(b))
				continue;
			double d = b.door().distSqr(c.p.blockPosition());
			if (d < bd && d > 36) {
				bd = d;
				best = b;
			}
		}
		return best;
	}

	static boolean house(SettlementData.Building b) {
		return b.type() == BuildingType.HOUSE || b.type() == BuildingType.RICH_HOUSE || b.type() == BuildingType.ELDER || b.type() == BuildingType.TOWNHOUSE;
	}

	static void sound(ServerLevel level, BlockPos at, SoundEvent e, float v, float pitch) {
		level.playSound(null, at, e, SoundSource.HOSTILE, v, pitch);
	}

	static void scratch(ServerLevel level, BlockPos glass, int times) {
		for (int i = 0; i < times; i++) {
			int k = i;
			StoryTales.later(level, i * 22, () -> sound(level, glass, SoundEvents.GLASS_HIT, .45F, .55F + k * .04F));
		}
	}

	static void knock(ServerLevel level, BlockPos door, int times) {
		for (int i = 0; i < times; i++)
			StoryTales.later(level, i * 18, () -> sound(level, door, SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .22F, .55F));
	}

	/** Тимчасова «тінь» на стіні: проєкція лише в цій сцені, не динамічне світло. */
	static void shadow(ServerLevel level, BlockPos wall, Direction face, int ticks) {
		for (int t = 0; t < ticks; t += 4)
			StoryTales.later(level, t, () -> {
				double x = wall.getX() + .5 + face.getStepX() * .55, z = wall.getZ() + .5 + face.getStepZ() * .55;
				for (int i = 0; i < 14; i++) {
					double h = i / 14.0 * 2.8;
					double w = h > 2.2 ? .18 : h > 1.6 ? .35 : .22;
					level.sendParticles(ParticleTypes.SQUID_INK, x + (face.getAxis() == Direction.Axis.X ? 0 : (level.random.nextDouble() - .5) * w), wall.getY() - .5 + h,
							z + (face.getAxis() == Direction.Axis.Z ? 0 : (level.random.nextDouble() - .5) * w), 1, 0, 0, 0, 0);
				}
			});
	}

	/** Сліди: наявна механіка слідів лісовика (тимчасові відбитки) + пил від волочіння торби. */
	static void trail(ServerLevel level, BlockPos from, BlockPos to) {
		double len = Math.sqrt(from.distSqr(to));
		if (len < 1)
			return;
		Direction facing = Direction.getNearest(to.getX() - from.getX(), 0, to.getZ() - from.getZ());
		for (int i = 0; i < len; i += 2) {
			double t = i / len;
			BlockPos q = new BlockPos((int) Math.round(from.getX() + (to.getX() - from.getX()) * t), from.getY(), (int) Math.round(from.getZ() + (to.getZ() - from.getZ()) * t));
			for (int dy = 2; dy >= -2; dy--) {
				BlockPos g = q.above(dy);
				if (level.getBlockState(g).isAir() && level.getBlockState(g.below()).isSolid()) {
					if (ForestItems.forestTracks != null && !ForestEdits.edited(g))
						ForestEdits.set(level, g, ForestItems.forestTracks.defaultBlockState().setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, facing)
								.setValue(ForestItems.TrackBlock.LEFT, i % 4 == 0), 12000);
					level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, BROWN_WOOL.defaultBlockState()), g.getX() + .5, g.getY() + .1, g.getZ() + .5, 4, .3, 0, .3, 0);
					break;
				}
			}
		}
	}

	/** Позначки на світі: подряпини на шибці, волокна торби на тину (зачіпки для акту 1; подряпину можна протерти). */
	static void mark(ServerLevel level, BlockPos at, String type) {
		SettlementData data = SettlementData.get(level);
		ListTag list = data.global.getList("BabaiMarks", Tag.TAG_COMPOUND);
		while (list.size() > 40)
			list.remove(0);
		CompoundTag m = new CompoundTag();
		m.putLong("P", at.asLong());
		m.putString("T", type);
		m.putLong("Until", level.getGameTime() + 24000);
		list.add(m);
		data.global.put("BabaiMarks", list);
		data.changed();
	}

	static void childHides(ServerLevel level, SettlerEntity c, BlockPos from) {
		Vec3 away = c.position().subtract(Vec3.atCenterOf(from)).normalize().scale(4);
		c.getNavigation().moveTo(c.getX() + away.x, c.getY(), c.getZ() + away.z, 1.1);
		c.say(level.random.nextBoolean() ? "Мамо! Там хтось у вікні!" : "Ма-а-м...");
	}

	static void adultWithLantern(ServerLevel level, SettlerEntity a, BlockPos to, String line) {
		BlockPos back = a.blockPosition();
		ItemStack held = a.getItemInHand(InteractionHand.MAIN_HAND).copy();
		a.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LANTERN));
		a.say(line);
		a.getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, .8);
		StoryTales.later(level, 160, () -> {
			a.say("...Нікого. Мабуть, вітер.");
			a.getNavigation().moveTo(back.getX() + .5, back.getY(), back.getZ() + .5, .9);
		});
		StoryTales.later(level, 320, () -> a.setItemInHand(InteractionHand.MAIN_HAND, held));
	}

	static void candlesOut(ServerLevel level, BlockPos near) {
		for (BlockPos q : BlockPos.betweenClosed(near.offset(-3, -1, -3), near.offset(3, 2, 3))) {
			BlockState s = level.getBlockState(q);
			if (s.getBlock() instanceof CandleBlock && s.getValue(CandleBlock.LIT)) {
				level.setBlock(q, s.setValue(CandleBlock.LIT, false), 3);
				level.sendParticles(ParticleTypes.SMOKE, q.getX() + .5, q.getY() + .6, q.getZ() + .5, 5, .05, .1, .05, .01);
				return;
			}
		}
	}

	// ------------------------------------------------------------------ сцени

	private static void register() {
		// ---------- B2: у селах (20)
		scene("v_fingers", VILLAGE, true, WATCHER, c -> {
			var b = near(c, 40, BabaiTale::house);
			Window w = b == null ? null : window(c.level, b, c.d.getInt("Win" + c.s.id));
			if (w == null || c.level.getBrightness(LightLayer.BLOCK, w.inside) < 6)
				return false;
			c.d.putInt("Win" + c.s.id, c.d.getInt("Win" + c.s.id));
			Act a = spawn(c.level, c.p, w.stand, 14, 26, "v_fingers", "scene");
			if (a == null)
				return false;
			a.go(w.stand, .5).hold(30, w.glass).run(() -> {
				scratch(c.level, w.glass, 5);
				c.hear(w.glass, "За освітленим вікном повільно пройшли п'ять довгих пальців.");
			}).then(70, () -> {
				candlesOut(c.level, w.inside);
				for (SettlerEntity r : settlers(c.level, w.inside, 6, x -> true))
					r.getNavigation().moveTo(r.getX() + (r.getX() - w.glass.getX()) * 2, r.getY(), r.getZ() + (r.getZ() - w.glass.getZ()) * 2, .8);
				mark(c.level, w.glass, "scratch");
			}).hold(40, w.glass).leave();
			return true;
		});
		scene("v_watchman", VILLAGE, true, WATCHER, c -> {
			var shed = near(c, 40, x -> x.type() == BuildingType.BARN || x.type() == BuildingType.GRANARY || x.type() == BuildingType.WAREHOUSE || house(x));
			if (shed == null)
				return false;
			BlockPos wall = shed.door();
			List<SettlerEntity> adults = settlers(c.level, wall, 30, x -> !x.child());
			if (adults.isEmpty())
				return false;
			knock(c.level, wall, 2);
			c.hear(wall, "Глухий стукіт за сараєм.");
			adultWithLantern(c.level, adults.get(0), outsideDoor(c.level, wall), "Хто там? Покажися!");
			Act a = spawn(c.level, c.p, wall, 8, 16, "v_watchman", "scene");
			if (a != null)
				a.hold(60, wall).leave();
			return true;
		});
		scene("v_three_knocks", VILLAGE, true, WATCHER, c -> {
			var b = near(c, 40, BabaiTale::house);
			if (b == null)
				return false;
			BlockPos door = doorNear(c.level, b.door(), 2);
			if (door == null)
				return false;
			BlockPos out = outsideDoor(c.level, door);
			Act a = spawn(c.level, c.p, out, 14, 24, "v_three_knocks", "scene");
			if (a == null)
				return false;
			a.go(out, .5).hold(20, door).run(() -> {
				knock(c.level, door, 3);
				c.hear(door, "Рівно три удари у двері.");
			}).then(70, () -> {
				for (SettlerEntity r : settlers(c.level, door, 8, x -> x.female() && !x.child()))
					r.say("Хто там?..");
			}).then(40, () -> {
				for (int i = 0; i < 8; i++)
					c.level.sendParticles(ParticleTypes.SQUID_INK, door.getX() + .5, door.getY() + .05, door.getZ() + .5, 3, .35, 0, .35, 0);
			}).hold(60, door).leave();
			return true;
		});
		scene("v_child_blanket", VILLAGE, true, WATCHER, c -> {
			List<SettlerEntity> kids = settlers(c.level, c.p.blockPosition(), 40, SettlerEntity::child);
			if (kids.isEmpty())
				return false;
			SettlerEntity kid = kids.get(0);
			SettlementData.Building b = null;
			for (SettlementData.Building x : c.s.buildings)
				if (house(x) && x.box().isInside(kid.blockPosition()))
					b = x;
			Window w = b == null ? null : window(c.level, b, 0);
			if (w == null)
				return false;
			Act a = spawn(c.level, c.p, w.stand, 14, 24, "v_child_blanket", "scene");
			if (a == null)
				return false;
			a.go(w.stand, .5).hold(40, w.glass).run(() -> {
				childHides(c.level, kid, w.glass);
				for (SettlerEntity r : settlers(c.level, kid.blockPosition(), 10, x -> !x.child()))
					r.say("Спи, спи... нікого там нема.");
			}).run(() -> {
				// присідає, щоб бути нижче вікна: відступає на крок униз від рами
				EnderMan e = (EnderMan) c.level.getEntity(a.body);
				if (e != null)
					e.getNavigation().moveTo(w.stand.relative(w.out).getX() + .5, w.stand.getY(), w.stand.relative(w.out).getZ() + .5, .3);
			}).hold(80, w.glass).leave();
			return true;
		});
		scene("v_shutter", VILLAGE, true, WATCHER, c -> {
			var b = near(c, 40, BabaiTale::house);
			Window w = b == null ? null : window(c.level, b, 1);
			if (w == null)
				return false;
			Act a = spawn(c.level, c.p, w.stand, 14, 24, "v_shutter", "scene");
			if (a == null)
				return false;
			a.go(w.stand, .5).hold(20, w.glass).run(() -> {
				boolean shut = false;
				for (BlockPos q : BlockPos.betweenClosed(w.glass.offset(-1, -1, -1), w.glass.offset(1, 1, 1))) {
					BlockState s = c.level.getBlockState(q);
					if (s.getBlock() instanceof TrapDoorBlock && s.getValue(TrapDoorBlock.OPEN)) {
						c.level.setBlock(q, s.setValue(TrapDoorBlock.OPEN, false), 3);
						shut = true;
						break;
					}
				}
				sound(c.level, w.glass, shut ? SoundEvents.WOODEN_TRAPDOOR_CLOSE : SoundEvents.WOOD_HIT, 1F, .7F);
				Vec3 eye = Vec3.atCenterOf(w.glass).add(w.out.getStepX() * .6, .1, w.out.getStepZ() * .6);
				c.level.sendParticles(ParticleTypes.END_ROD, eye.x - .15, eye.y, eye.z, 1, 0, 0, 0, 0);
				c.level.sendParticles(ParticleTypes.END_ROD, eye.x + .15, eye.y, eye.z, 1, 0, 0, 0, 0);
				c.hear(w.glass, "Стулка різко зачинилася — і на мить за нею блиснули очі.");
			}).hold(30, w.glass).leave();
			return true;
		});
		scene("v_threshold", VILLAGE, true, GUEST, c -> {
			var b = near(c, 40, BabaiTale::house);
			BlockPos door = b == null ? null : doorNear(c.level, b.door(), 2);
			if (door == null)
				return false;
			BlockPos out = outsideDoor(c.level, door);
			Act a = spawn(c.level, c.p, out, 14, 24, "v_threshold", "scene");
			if (a == null)
				return false;
			a.go(out, .45).hold(20, door).run(() -> sound(c.level, door, SoundEvents.WOODEN_DOOR_CLOSE, .3F, .6F)).run(() -> {
				boolean open = c.level.getBlockState(door).getValue(DoorBlock.OPEN);
				if (!open)
					c.hear(door, "Хтось тихо пробує клямку. Замкнено — кроки відходять.");
				else {
					a.beats.addFirst((x, e, l) -> {
						if (!settlers(l, door, 5, s -> true).isEmpty() || x.waited++ > 120) {
							x.waited = 0;
							return true;
						}
						e.getNavigation().moveTo(door.getX() + .5 + (door.getX() - out.getX()) * .6, door.getY(), door.getZ() + .5 + (door.getZ() - out.getZ()) * .6, .3);
						return false;
					});
					c.hear(door, "Двері були відчинені... Хтось зайшов на кілька кроків — і завмер.");
				}
			}).hold(40, door).leave();
			return true;
		});
		scene("v_dog", VILLAGE, true, WATCHER, c -> {
			List<Wolf> dogs = c.level.getEntitiesOfClass(Wolf.class, c.p.getBoundingBox().inflate(32));
			if (dogs.isEmpty())
				return false;
			Wolf dog = dogs.get(0);
			Act a = spawn(c.level, c.p, dog.blockPosition(), 7, 12, "v_dog", "scene");
			if (a == null)
				return false;
			a.hold(10, dog.blockPosition()).run(() -> sound(c.level, dog.blockPosition(), SoundEvents.WOLF_GROWL, 1F, .9F)).then(40,
					() -> sound(c.level, dog.blockPosition(), SoundEvents.WOLF_AMBIENT, 1.2F, 1F)).then(30, () -> {
						Vec3 back = dog.position().subtract(c.level.getEntity(a.body).position()).normalize().scale(4);
						dog.getNavigation().moveTo(dog.getX() + back.x, dog.getY(), dog.getZ() + back.z, 1.1);
						c.hear(dog.blockPosition(), "Пес гарчить, тоді гавкає... і задкує від тину.");
					}).hold(120, dog.blockPosition()).leave();
			return true;
		});
		scene("v_roof", VILLAGE, true, WATCHER, c -> {
			var b = near(c, 45, BabaiTale::house);
			if (b == null)
				return false;
			var box = b.box();
			int cx = (box.minX() + box.maxX()) / 2, cz = (box.minZ() + box.maxZ()) / 2;
			BlockPos top = new BlockPos(cx, box.maxY() + 1, cz);
			for (int dy = 2; dy > -4 && !StoryTales.standable(c.level, top, 3); dy--)
				top = top.below();
			if (!StoryTales.standable(c.level, top, 3) || StoryTales.seenByAnyone(c.level, Vec3.atBottomCenterOf(top)))
				return false;
			EnderMan e = StoryTales.spawnTale(c.level, EntityType.ENDERMAN, "babai", "Бабай", Vec3.atBottomCenterOf(top));
			if (e == null)
				return false;
			e.setCarriedBlock(BROWN_WOOL.defaultBlockState());
			Act a = new Act(e.getUUID(), c.p.getUUID(), "v_roof", "scene");
			ACTS.put(e.getUUID(), a);
			data(c.p).putInt("Enc", data(c.p).getInt("Enc") + 1);
			BlockPos tp = top;
			a.hold(100, b.door()).run(() -> sound(c.level, tp, SoundEvents.WOOD_STEP, .8F, .5F)).leave();
			return true;
		});
		scene("v_barn_knock", VILLAGE, false, UNKNOWN, c -> {
			var barn = near(c, 40, x -> x.type() == BuildingType.BARN || x.type() == BuildingType.GRANARY || x.type() == BuildingType.STABLE || house(x));
			if (barn == null)
				return false;
			sound(c.level, barn.door(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, .35F, .5F);
			BlockPos out = outsideDoor(c.level, barn.door());
			trail(c.level, out, out.relative(Direction.getRandom(c.level.random).getAxis() == Direction.Axis.Y ? Direction.NORTH : Direction.Plane.HORIZONTAL.getRandomDirection(c.level.random), 10));
			c.hear(barn.door(), "Удар біля замкненого хліва. Усередині нікого... а надворі — слід, наче волочили торбу.");
			return true;
		});
		scene("v_cat", VILLAGE, true, WATCHER, c -> {
			List<Cat> cats = c.level.getEntitiesOfClass(Cat.class, c.p.getBoundingBox().inflate(32));
			var b = near(c, 40, BabaiTale::house);
			Window w = b == null ? null : window(c.level, b, 2);
			if (w == null)
				return false;
			Act a = spawn(c.level, c.p, w.stand, 12, 22, "v_cat", "scene");
			if (a == null)
				return false;
			if (!cats.isEmpty()) {
				Cat cat = cats.get(0);
				cat.getNavigation().moveTo(w.inside.getX() + .5, w.inside.getY(), w.inside.getZ() + .5, 1);
				StoryTales.later(c.level, 80, () -> sound(c.level, cat.blockPosition(), SoundEvents.CAT_HISS, 1F, 1F));
			}
			a.go(w.stand, .45).hold(260, w.glass).leave();
			return true;
		});
		scene("v_well", VILLAGE, true, WATCHER, c -> {
			var well = near(c, 50, x -> x.type() == BuildingType.WELL);
			if (well == null)
				return false;
			BlockPos behind = well.door().relative(well.facing().getOpposite(), 3);
			Act a = spawn(c.level, c.p, behind, 12, 22, "v_well", "scene");
			if (a == null)
				return false;
			a.go(behind, .5).run(() -> {
				for (int i = 0; i < 4; i++)
					StoryTales.later(c.level, i * 30, () -> sound(c.level, well.door(), SoundEvents.CHAIN_STEP, .8F, .6F));
				c.hear(well.door(), "За колодязним журавлем — величезна постать. Її рука повторює рух довгого важеля.");
			}).hold(140, well.door()).leave();
			return true;
		});
		scene("v_lane", VILLAGE, true, WATCHER, c -> {
			var b = near(c, 40, BabaiTale::house);
			if (b == null)
				return false;
			BlockPos fence = null;
			for (BlockPos q : BlockPos.betweenClosed(b.door().offset(-8, -1, -8), b.door().offset(8, 2, 8)))
				if (c.level.getBlockState(q).is(net.minecraft.tags.BlockTags.FENCES)) {
					fence = q.immutable();
					break;
				}
			if (fence == null)
				return false;
			BlockPos f = fence;
			BlockPos st = f.relative(Direction.Plane.HORIZONTAL.getRandomDirection(c.level.random));
			Act a = spawn(c.level, c.p, st, 12, 22, "v_lane", "scene");
			if (a == null)
				return false;
			a.go(st, .55).run(() -> {
				sound(c.level, f, SoundEvents.WOOL_BREAK, 1F, .6F);
				mark(c.level, f, "fiber");
				c.hear(f, "Між хатами торба зачепилася за тин — тріснула тканина.");
			}).leave();
			return true;
		});
		scene("v_shadow", VILLAGE, false, UNKNOWN, c -> {
			var b = near(c, 30, BabaiTale::house);
			if (b == null)
				return false;
			BlockPos wall = b.door().relative(b.facing().getClockWise(), 2).above(1);
			if (!c.level.getBlockState(wall).isSolid())
				return false;
			shadow(c.level, wall, b.facing(), 120);
			c.hear(wall, "На стіні — тінь сутулого старого. А його самого по цей бік хати нема.");
			return true;
		});
		scene("v_light_edge", VILLAGE, true, WATCHER, c -> {
			BlockPos lamp = null;
			for (BlockPos q : BlockPos.betweenClosed(c.p.blockPosition().offset(-24, -4, -24), c.p.blockPosition().offset(24, 6, 24))) {
				BlockState s = c.level.getBlockState(q);
				if (s.getBlock() instanceof LanternBlock || s.is(TORCH) || s.is(WALL_TORCH)) {
					lamp = q.immutable();
					break;
				}
			}
			if (lamp == null)
				return false;
			BlockPos l = lamp;
			BlockPos edge = StoryTales.hiddenSpot(c.level, l, 5, 7, 3);
			if (edge == null)
				return false;
			Act a = spawn(c.level, c.p, edge, 10, 18, "v_light_edge", "scene");
			if (a == null)
				return false;
			a.go(edge, .4).hold(40, l).run(() -> c.hear(l, "Він зупинився на межі світла, прикрив обличчя — і поволі відступив у темряву.")).leave();
			return true;
		});
		scene("v_neighbors", VILLAGE, true, WATCHER, c -> {
			var b = near(c, 40, BabaiTale::house);
			if (b == null)
				return false;
			List<SettlerEntity> men = settlers(c.level, b.door(), 32, x -> !x.child());
			if (men.size() < 2)
				return false;
			BlockPos wall = outsideDoor(c.level, b.door()).relative(b.facing().getClockWise(), 3);
			Act a = spawn(c.level, c.p, wall, 12, 22, "v_neighbors", "scene");
			if (a == null)
				return false;
			a.go(wall, .5).run(() -> {
				adultWithLantern(c.level, men.get(0), wall.relative(b.facing(), 2), "Хто це там шкрябає хату?");
				adultWithLantern(c.level, men.get(1), wall.relative(b.facing(), 3), "Ходімо глянемо, кумо.");
			}).hold(200, b.door()).leave();
			return true;
		});
		scene("v_dawn", VILLAGE, true, WATCHER, c -> {
			long t = c.level.getDayTime() % 24000;
			if (t < 21500)
				return false;
			Act a = spawn(c.level, c.p, c.p.blockPosition(), 16, 26, "v_dawn", "scene");
			if (a == null)
				return false;
			BlockPos woods = c.s.center.offset((c.s.center.getX() - c.p.getBlockX()) > 0 ? -c.s.radius - 20 : c.s.radius + 20, 0, 0);
			a.go(c.p.blockPosition().offset(6, 0, 6), .6).watchPlayer(25).run(() -> c.hear(c.p.blockPosition(), "Світає. Він прискорив крок, на мить озирнувся — і зник серед дерев."))
					.go(new BlockPos(woods.getX(), Builder.realGround(c.level, woods.getX(), woods.getZ()) + 1, woods.getZ()), 1.1).leave();
			return true;
		});
		scene("v_toy", VILLAGE, true, WATCHER, c -> {
			BlockPos sq = c.s.square();
			BlockPos bench = new BlockPos(sq.getX() + 2, Builder.realGround(c.level, sq.getX() + 2, sq.getZ()) + 1, sq.getZ());
			ItemEntity toy = new ItemEntity(c.level, bench.getX() + .5, bench.getY() + .2, bench.getZ() + .5, new ItemStack(Items.RABBIT_HIDE));
			toy.setNeverPickUp();
			toy.setNoGravity(true);
			toy.setDeltaMovement(Vec3.ZERO);
			c.level.addFreshEntity(toy);
			for (int i = 1; i < 6; i++)
				StoryTales.later(c.level, i * 20, () -> toy.setDeltaMovement(.02 * (c.level.random.nextDouble() - .5), 0, .02 * (c.level.random.nextDouble() - .5)));
			StoryTales.later(c.level, 600, toy::discard);
			BlockPos behind = bench.offset(0, 0, 2);
			Act a = spawn(c.level, c.p, behind, 10, 18, "v_toy", "scene");
			if (a != null)
				a.go(behind, .4).hold(80, bench).run(() -> c.hear(bench, "Іграшка на лавці ледь похитується. За лавкою хтось сидів навпочіпки... і підвівся.")).leave();
			return true;
		});
		scene("v_basket", VILLAGE, true, WATCHER, c -> {
			List<SettlerEntity> who = settlers(c.level, c.p.blockPosition(), 30, x -> !x.child());
			if (who.isEmpty())
				return false;
			SettlerEntity w = who.get(0);
			var b = near(c, 50, BabaiTale::house);
			if (b == null)
				return false;
			w.say("Чую — хтось іде слідом...");
			w.getNavigation().moveTo(b.door().getX() + .5, b.door().getY(), b.door().getZ() + .5, 1.05);
			Act a = spawn(c.level, c.p, w.blockPosition(), 12, 18, "v_basket", "scene");
			if (a == null)
				return false;
			a.beats.add((x, e, l) -> {
				if (w.distanceTo(e) > 9)
					e.getNavigation().moveTo(w, .5);
				else
					e.getNavigation().stop();
				return x.waited++ > 240;
			});
			a.hold(60, b.door()).leave();
			return true;
		});
		scene("v_decoy", VILLAGE, true, WATCHER, c -> {
			var one = near(c, 30, BabaiTale::house);
			var two = near(c, 60, x -> house(x) && one != null && x != one && x.door().distSqr(one.door()) > 400);
			if (one == null || two == null)
				return false;
			knock(c.level, one.door(), 3);
			c.hear(one.door(), "Стукіт — у цій хаті...");
			BlockPos lane = outsideDoor(c.level, two.door());
			Act a = spawn(c.level, c.p, lane, 6, 12, "v_decoy", "scene");
			if (a != null)
				a.go(lane, .5).hold(120, two.door()).leave();
			return true;
		});
		scene("v_whisper", VILLAGE, false, WATCHER, c -> {
			List<SettlerEntity> kids = settlers(c.level, c.p.blockPosition(), 30, SettlerEntity::child);
			List<SettlerEntity> adults = settlers(c.level, c.p.blockPosition(), 30, x -> !x.child());
			if (kids.isEmpty() || adults.size() < 2)
				return false;
			kids.get(0).say("Він знову прийшов...");
			StoryTales.later(c.level, 50, () -> adults.get(0).say("То Бабай, кажу тобі!"));
			StoryTales.later(c.level, 100, () -> adults.get(1).say("Яке там! Наслухалася казок — от і ввижається."));
			return true;
		});

		// ---------- B3: біля дому гравця (22)
		scene("h_first_scratch", HOME, true, UNKNOWN, c -> homeWindow(c, 0, (a, w) -> a.go(w.stand, .5).hold(20, w.glass).run(() -> {
			scratch(c.level, w.glass, 3);
			c.hear(w.glass, "Три повільні подряпини по шибці.");
		}).hold(80, w.glass).leave()));
		scene("h_same_window", HOME, true, GUEST, c -> homeWindow(c, c.d.getInt("HomeWin"), (a, w) -> {
			BlockPos closer = w.glass.relative(w.out);
			a.go(StoryTales.standable(c.level, closer, 3) ? closer : w.stand, .45).hold(160, w.glass).run(() -> c.hear(w.glass, "Він знову біля того самого вікна. Ближче до світла, ніж учора.")).leave();
		}));
		scene("h_three_knocks", HOME, true, WATCHER, c -> homeDoor(c, (a, door, out) -> a.go(out, .5).hold(20, door).run(() -> {
			knock(c.level, door, 3);
			c.hear(door, "Три удари у двері.");
		}).beats.add((x, e, l) -> {
			BlockState s = l.getBlockState(door);
			if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.OPEN)) {
				x.beats.addFirst(new Act(x.body, x.player, "", "").hold(80, door).beats.poll());
				return true;
			}
			return x.waited++ > 300;
		})));
		scene("h_nobody", HOME, true, WATCHER, c -> homeDoor(c, (a, door, out) -> {
			knock(c.level, door, 2);
			c.hear(door, "Стукіт у двері...");
			a.go(out.relative(Direction.Plane.HORIZONTAL.getRandomDirection(c.level.random), 3), .9).leave();
			StoryTales.later(c.level, 40, () -> c.level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, BROWN_WOOL.defaultBlockState()), out.getX() + .5, out.getY() + 1,
					out.getZ() + .5, 20, .8, .5, .8, 0));
		}));
		scene("h_handle", HOME, false, WATCHER, c -> {
			BlockPos door = c.home == null ? null : doorNear(c.level, c.home, 10);
			if (door == null)
				return false;
			for (int i = 0; i < 3; i++)
				StoryTales.later(c.level, i * 25, () -> sound(c.level, door, SoundEvents.WOODEN_DOOR_CLOSE, .15F, 1.6F));
			c.hear(door, "Тихо клацає ручка. Двері ледь коливаються — але не відчиняються.");
			return true;
		});
		scene("h_half_open", HOME, true, GUEST, c -> homeDoor(c, (a, door, out) -> {
			if (!c.level.getBlockState(door).getValue(DoorBlock.OPEN)) {
				a.leave();
				return;
			}
			BlockPos in = door.offset(door.getX() - out.getX(), 0, door.getZ() - out.getZ());
			a.go(out, .5).beats.add((x, e, l) -> {
				ServerPlayer p = l.getServer().getPlayerList().getPlayer(x.player);
				if (p != null && StoryTales.seen(p, e.position().add(0, 2, 0))) {
					e.getNavigation().moveTo(out.getX() + .5, out.getY(), out.getZ() + .5, .6);
					return true;
				}
				e.getNavigation().moveTo(in.getX() + .5, in.getY(), in.getZ() + .5, .3);
				return x.waited++ > 160;
			});
			a.hold(30, door).leave();
		}));
		scene("h_curtain", HOME, true, WATCHER, c -> {
			List<Window> ws = c.home == null ? List.of() : homeWindows(c.level, c.home);
			for (Window w : ws)
				if (c.p.blockPosition().distSqr(w.inside) < 16) {
					BlockPos far = w.glass.relative(w.out, 14);
					far = new BlockPos(far.getX(), Builder.realGround(c.level, far.getX(), far.getZ()) + 1, far.getZ());
					Act a = spawn(c.level, c.p, far, 0, 3, "h_curtain", "scene");
					if (a == null)
						return false;
					a.hold(60, w.glass).leave();
					return true;
				}
			return false;
		});
		scene("h_print", HOME, false, WATCHER, c -> {
			List<Window> ws = c.home == null ? List.of() : homeWindows(c.level, c.home);
			if (ws.isEmpty())
				return false;
			Window w = ws.get(c.level.random.nextInt(ws.size()));
			scratch(c.level, w.glass, 1);
			mark(c.level, w.glass, "scratch");
			c.hear(w.glass, "Звук по склу... Вранці на шибці лишився відбиток долоні з надто довгими пальцями.");
			return true;
		});
		scene("h_upper", HOME, true, GUEST, c -> {
			List<Window> ws = c.home == null ? List.of() : homeWindows(c.level, c.home);
			for (Window w : ws)
				if (w.glass.getY() >= c.home.getY() + 3) {
					BlockPos below = w.stand;
					Act a = spawn(c.level, c.p, below, 12, 22, "h_upper", "scene");
					if (a == null)
						return false;
					a.go(below, .45).run(() -> {
						scratch(c.level, w.glass, 2);
						c.hear(w.glass, "Пальці дотягнулися аж до вікна горища...");
					}).hold(60, w.glass).leave();
					return true;
				}
			return false;
		});
		scene("h_snow_drag", HOME, true, WATCHER, c -> homeWindow(c, 1, (a, w) -> {
			BlockPos from = w.stand.relative(w.out.getClockWise(), 6);
			a.go(w.stand, .5).hold(40, w.glass).run(() -> trail(c.level, from, w.stand)).leave();
		}));
		scene("h_own_dog", HOME, true, WATCHER, c -> {
			List<Wolf> dogs = c.level.getEntitiesOfClass(Wolf.class, c.p.getBoundingBox().inflate(16), x -> x.isTame() && c.p.getUUID().equals(x.getOwnerUUID()));
			List<Window> ws = c.home == null ? List.of() : homeWindows(c.level, c.home);
			if (dogs.isEmpty() || ws.isEmpty())
				return false;
			Window w = ws.get(0);
			dogs.get(0).getLookControl().setLookAt(Vec3.atCenterOf(w.glass));
			sound(c.level, dogs.get(0).blockPosition(), SoundEvents.WOLF_GROWL, .6F, 1F);
			c.hear(dogs.get(0).blockPosition(), "Твій пес дивиться на вікно й тихо гарчить.");
			if (c.level.random.nextBoolean()) {
				Act a = spawn(c.level, c.p, w.stand, 10, 16, "h_own_dog", "scene");
				if (a != null)
					a.go(w.stand, .5).hold(60, w.glass).leave();
			}
			return true;
		});
		scene("h_horse", HOME, true, WATCHER, c -> {
			List<AbstractHorse> horses = c.level.getEntitiesOfClass(AbstractHorse.class, new AABB(c.home == null ? c.p.blockPosition() : c.home).inflate(18));
			if (horses.isEmpty())
				return false;
			AbstractHorse h = horses.get(0);
			sound(c.level, h.blockPosition(), SoundEvents.HORSE_ANGRY, 1F, 1F);
			StoryTales.later(c.level, 30, () -> sound(c.level, h.blockPosition(), SoundEvents.HORSE_STEP, 1F, .8F));
			Act a = spawn(c.level, c.p, h.blockPosition(), 6, 12, "h_horse", "scene");
			if (a != null)
				a.go(h.blockPosition().offset(5, 0, 0), .5).leave();
			c.hear(h.blockPosition(), "Кінь б'є копитом — за парканом хтось проходить.");
			return true;
		});
		scene("h_garden", HOME, true, WATCHER, c -> {
			BlockPos crop = null;
			if (c.home != null)
				for (BlockPos q : BlockPos.betweenClosed(c.home.offset(-16, -3, -16), c.home.offset(16, 3, 16)))
					if (c.level.getBlockState(q).getBlock() instanceof net.minecraft.world.level.block.CropBlock) {
						crop = q.immutable();
						break;
					}
			if (crop == null)
				return false;
			BlockPos cp = crop;
			Act a = spawn(c.level, c.p, cp, 2, 6, "h_garden", "scene");
			if (a == null)
				return false;
			a.beats.add((x, e, l) -> {
				ServerPlayer p = l.getServer().getPlayerList().getPlayer(x.player);
				if (p != null && p.distanceTo(e) < 10) {
					l.playSound(null, e.blockPosition(), SoundEvents.CROP_BREAK, SoundSource.HOSTILE, .4F, .6F);
					return true;
				}
				return x.waited++ > 400;
			});
			a.leave();
			c.hear(cp, "Над городиною видно голову старого. Він пригнувся...");
			return true;
		});
		scene("h_corner", HOME, true, GUEST, c -> homeWindow(c, 2, (a, w) -> a.go(w.stand, .5).beats.add((x, e, l) -> {
			// не біжить крізь стіни: щойно гравець виходить з-за рогу — відходить тим боком, якого не видно
			ServerPlayer p = l.getServer().getPlayerList().getPlayer(x.player);
			if (p != null && p.distanceTo(e) < 12 && StoryTales.seen(p, e.position().add(0, 2, 0)))
				return true;
			return x.waited++ > 500;
		})));
		scene("h_roof", HOME, false, WATCHER, c -> {
			if (c.home == null || Story.hdist(c.p, c.home) > 8)
				return false;
			BlockPos roof = c.home.above(4);
			for (int i = 0; i < 6; i++)
				StoryTales.later(c.level, i * 14, () -> sound(c.level, roof, SoundEvents.WOOD_STEP, .9F, .5F));
			c.hear(roof, "Над стелею — повільні нерівні кроки.");
			return true;
		});
		scene("h_doorway", HOME, true, GUEST, c -> homeDoor(c, (a, door, out) -> a.go(out, .7).hold(30, door).leave()));
		scene("h_sack", HOME, true, WATCHER, c -> {
			BlockPos fence = null;
			if (c.home != null)
				for (BlockPos q : BlockPos.betweenClosed(c.home.offset(-14, -2, -14), c.home.offset(14, 3, 14)))
					if (c.level.getBlockState(q).is(net.minecraft.tags.BlockTags.FENCES)) {
						fence = q.immutable();
						break;
					}
			if (fence == null)
				return false;
			BlockPos f = fence.relative(Direction.Plane.HORIZONTAL.getRandomDirection(c.level.random));
			Act a = spawn(c.level, c.p, f, 10, 18, "h_sack", "scene");
			if (a == null)
				return false;
			a.go(f, .5).hold(40, c.home).run(() -> {
				sound(c.level, f, SoundEvents.WOOL_HIT, 1F, .4F);
				c.hear(f, "Він поправив торбу. З неї — один глухий удар.");
			}).hold(40, c.home).leave();
			return true;
		});
		scene("h_far", HOME, true, WATCHER, c -> {
			if (c.home == null || c.p.getY() < c.home.getY() + 4)
				return false;
			Vec3 look = c.p.getLookAngle();
			BlockPos far = c.home.offset((int) (look.x * 34), 0, (int) (look.z * 34));
			far = new BlockPos(far.getX(), Builder.realGround(c.level, far.getX(), far.getZ()) + 1, far.getZ());
			if (!StoryTales.standable(c.level, far, 3))
				return false;
			BlockPos fp = far;
			EnderMan e = StoryTales.spawnTale(c.level, EntityType.ENDERMAN, "babai", "Бабай", Vec3.atBottomCenterOf(fp));
			if (e == null)
				return false;
			e.setCarriedBlock(BROWN_WOOL.defaultBlockState());
			Act a = new Act(e.getUUID(), c.p.getUUID(), "h_far", "scene");
			ACTS.put(e.getUUID(), a);
			a.hold(200, c.home).leave();
			return true;
		});
		scene("h_dark_wait", HOME, true, WATCHER, c -> homeWindow(c, 3, (a, w) -> a.go(w.stand.relative(w.out, 3), .5).hold(400, w.glass).leave()));
		scene("h_sword", HOME, true, STALKER, c -> homeDoor(c, (a, door, out) -> a.go(out.relative(Direction.NORTH, 4), .5).watchPlayer(400).leave()));
		scene("h_path", HOME, true, WATCHER, c -> {
			long[] path = c.d.getLongArray("Path");
			if (path.length == 0 || Story.hdist(c.p, c.home) < 14)
				return false;
			BlockPos at = BlockPos.of(path[c.level.random.nextInt(path.length)]);
			if (at.distSqr(c.p.blockPosition()) > 40 * 40)
				return false;
			BlockPos side = at.offset(3, 0, 3);
			Act a = spawn(c.level, c.p, side, 2, 6, "h_path", "scene");
			if (a == null)
				return false;
			a.beats.add((x, e, l) -> {
				ServerPlayer p = l.getServer().getPlayerList().getPlayer(x.player);
				if (p != null && p.getDeltaMovement().horizontalDistanceSqr() < .001 && StoryTales.seen(p, e.position().add(0, 2, 0))) {
					e.getLookControl().setLookAt(p, 5, 5);
					return x.waited++ > 60;
				}
				return x.waited++ > 600;
			});
			a.leave();
			return true;
		});
		scene("h_restless", HOME, false, UNKNOWN, c -> {
			if (c.home == null)
				return false;
			BlockPos at = c.home.offset(c.level.random.nextInt(9) - 4, 0, 6);
			sound(c.level, at, SoundEvents.WOOL_PLACE, 1F, .5F);
			c.hear(at, "За стіною щось волочать — наче повну торбу.");
			return true;
		});

		// ---------- зовнішні варіанти (5)
		scene("r_bridge", ROAD, true, WATCHER, c -> {
			BlockPos water = null;
			for (BlockPos q : BlockPos.betweenClosed(c.p.blockPosition().offset(-24, -4, -24), c.p.blockPosition().offset(24, 2, 24)))
				if (c.level.getFluidState(q).is(net.minecraft.tags.FluidTags.WATER) && c.level.getBlockState(q.above()).isAir() && c.level.getBlockState(q.offset(2, 0, 0)).isSolid()) {
					water = q.immutable();
					break;
				}
			if (water == null)
				return false;
			Act a = spawn(c.level, c.p, water, 2, 6, "r_bridge", "scene");
			if (a != null)
				a.watchPlayer(160).leave();
			return a != null;
		});
		scene("r_sack_tree", ROAD, false, WATCHER, c -> {
			for (BlockPos q : BlockPos.betweenClosed(c.p.blockPosition().offset(-12, -2, -12), c.p.blockPosition().offset(12, 4, 12)))
				if (c.level.getBlockState(q).is(net.minecraft.tags.BlockTags.LOGS) && c.level.getBlockState(q.relative(Direction.SOUTH)).isAir()
						&& c.level.getBlockState(q.relative(Direction.SOUTH).below()).isSolid()) {
					BlockPos s = q.relative(Direction.SOUTH).immutable();
					ForestEdits.set(c.level, s, BROWN_WOOL.defaultBlockState(), 1200);
					c.hear(s, "Під стовбуром лежить чиясь торба. Вогка, важка... Краще не чіпати.");
					return true;
				}
			return false;
		});
		scene("r_between", ROAD, true, STALKER, c -> {
			Vec3 look = c.p.getLookAngle();
			BlockPos ahead = c.p.blockPosition().offset((int) (look.x * 30), 0, (int) (look.z * 30));
			Act a = spawn(c.level, c.p, ahead, 0, 8, "r_between", "scene");
			if (a != null)
				a.watchPlayer(200).leave();
			return a != null;
		});
		scene("r_fog", ROAD, true, WATCHER, c -> {
			if (!c.level.isRaining() && !c.level.getBiome(c.p.blockPosition()).is(BiomeTags.IS_FOREST))
				return false;
			Act a = spawn(c.level, c.p, c.p.blockPosition(), 24, 34, "r_fog", "scene");
			if (a == null)
				return false;
			a.run(() -> {
				EnderMan e = (EnderMan) c.level.getEntity(a.body);
				if (e != null)
					c.level.sendParticles(ParticleTypes.WHITE_ASH, e.getX(), e.getY() + 1.5, e.getZ(), 80, 2, 1.5, 2, .01);
			}).watchPlayer(160).leave();
			return true;
		});
		scene("r_moon", ROAD, true, WATCHER, c -> {
			// постать на роздоріжжі закриває місяць: на пагорбі в бік місяця
			boolean west = c.level.getDayTime() % 24000 > 18000;
			BlockPos hill = c.p.blockPosition().offset(west ? -28 : 28, 0, 0);
			hill = new BlockPos(hill.getX(), Builder.realGround(c.level, hill.getX(), hill.getZ()) + 1, hill.getZ());
			if (hill.getY() < c.p.getBlockY() + 2)
				return false;
			Act a = spawn(c.level, c.p, hill, 0, 4, "r_moon", "scene");
			if (a != null)
				a.watchPlayer(200).leave();
			return a != null;
		});
	}

	private interface WindowAct {
		void act(Act a, Window w);
	}

	private interface DoorAct {
		void act(Act a, BlockPos door, BlockPos out);
	}

	private static boolean homeWindow(Ctx c, int pick, WindowAct body) {
		if (c.home == null || Story.hdist(c.p, c.home) > 14)
			return false;
		List<Window> ws = homeWindows(c.level, c.home);
		if (ws.isEmpty())
			return false;
		Window w = ws.get(Math.floorMod(pick, ws.size()));
		c.d.putInt("HomeWin", Math.floorMod(pick, ws.size()));
		Act a = spawn(c.level, c.p, w.stand, 14, 26, "home", "scene");
		if (a == null)
			return false;
		body.act(a, w);
		return true;
	}

	private static boolean homeDoor(Ctx c, DoorAct body) {
		BlockPos door = c.home == null ? null : doorNear(c.level, c.home, 10);
		if (door == null || Story.hdist(c.p, c.home) > 14)
			return false;
		BlockPos out = outsideDoor(c.level, door);
		Act a = spawn(c.level, c.p, out, 14, 26, "home", "scene");
		if (a == null)
			return false;
		body.act(a, door, out);
		return true;
	}

	// ================================================================ дім гравця: ліжко, де спав кілька разів, біля будівлі

	@SubscribeEvent
	public static void woke(PlayerWakeUpEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p))
			return;
		p.getSleepingPos().ifPresent(bed -> {
			if (bed.getY() < p.serverLevel().getSeaLevel() - 8 || !built(p.serverLevel(), bed))
				return;
			CompoundTag d = data(p), beds = d.getCompound("Beds");
			String k = Long.toString(bed.asLong());
			beds.putInt(k, beds.getInt(k) + 1);
			d.put("Beds", beds);
			if (beds.getInt(k) >= 3)
				d.putLong("Home", bed.asLong());
		});
	}

	/** Зупинений сон (дуже рідко): пробудження від подряпин; повторний сон доступний. */
	@SubscribeEvent
	public static void sleep(PlayerSleepInBedEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p) || gone(p.serverLevel()) || stage(p) < GUEST)
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag d = data(p);
		long night = StoryTales.nightId(level);
		if (d.getLong("WakeNight") == night || level.random.nextInt(8) != 0)
			return;
		d.putLong("WakeNight", night);
		StoryTales.later(level, 50, () -> {
			if (p.isSleeping()) {
				p.stopSleepInBed(true, true);
				BlockPos at = p.blockPosition().offset(2, 1, 0);
				scratch(level, at, 3);
				Story.hint(p, "Подряпини по склу розбудили тебе. Тиша... Можна спробувати заснути знову.");
			}
		});
	}

	static boolean built(ServerLevel level, BlockPos at) {
		int n = 0;
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-4, -1, -4), at.offset(4, 4, 4))) {
			BlockState s = level.getBlockState(q);
			if (s.is(net.minecraft.tags.BlockTags.PLANKS) || s.is(net.minecraft.tags.BlockTags.WOODEN_SLABS) || s.is(STONE_BRICKS) || s.is(COBBLESTONE) || s.is(BRICKS)
					|| glass(s) || s.getBlock() instanceof DoorBlock)
				n++;
		}
		return n >= 18;
	}

	// ================================================================ великий квест

	private static void witness(ServerPlayer p, SettlerEntity e) {
		CompoundTag d = data(p);
		if (!Quests.isStarted(p, Quest.BABAI)) {
			Story.step(p, Quest.BABAI, 0, p.blockPosition());
			Story.note(p, "Записник: «Старий із торбою». Збирай помічене — свідчення, подряпини на шибках, волокна мішковини на тинах.");
		}
		int v = Math.floorMod(e.getUUID().hashCode(), 3);
		String[] says = {"Бачила! Високий, як дзвіниця, сутулий, а пальці — до колін. Ішов від криниці до лісу й торбу волочив.",
				"Та де там високий! Згорблений дід, менший за мене. Тільки торба величезна, і в ній щось ворушилося.",
				"Не бачила я його. Чула: три стуки, а за дверима нікого. І пахне потім мокрою мішковиною, як із болота."};
		Dialogue.open(p, e, says[v]);
		if (Quests.isActive(p, Quest.BABAI) && Quests.step(p, Quest.BABAI) == 0)
			clue(p, 1 << v, "свідчення: " + (v == 0 ? "«високий, пальці до колін»" : v == 1 ? "«згорблений, але торба величезна»" : "«три стуки, запах мокрої мішковини»"));
	}

	static void clue(ServerPlayer p, int bit, String what) {
		CompoundTag d = data(p);
		if ((d.getInt("Clues") & bit) != 0)
			return;
		d.putInt("Clues", d.getInt("Clues") | bit);
		Story.note(p, "Записник, зачіпка: " + what + " (" + Integer.bitCount(d.getInt("Clues")) + "/3).");
		if (Integer.bitCount(d.getInt("Clues")) >= 3 && Quests.step(p, Quest.BABAI) == 0) {
			Story.note(p, "Свідчення суперечать одне одному, але все сходиться на одному: старий із торбою приходить до хат, де є діти.");
			d.putBoolean("VanishPending", true);
			d.putLong("VanishAfter", StoryTales.nightId(p.serverLevel()));
			SettlementData.Settlement s = StoryTales.villageAt(p, 300);
			if (s != null)
				d.putInt("Village", s.id);
		}
	}

	private static void quest(ServerPlayer p, ServerLevel level, CompoundTag d) {
		// позначки (подряпини, волокна) світяться ледь помітним пилом
		if (p.tickCount % 40 == 21)
			marks(p, level);
		// стежка додому: де гравець ходить, повертаючись
		if (d.contains("Home") && p.tickCount % 200 == 5) {
			double dh = Story.hdist(p, BlockPos.of(d.getLong("Home")));
			if (dh > 20 && dh < 60) {
				long[] path = d.getLongArray("Path");
				long[] np = new long[Math.min(8, path.length + 1)];
				np[0] = p.blockPosition().asLong();
				System.arraycopy(path, 0, np, 1, np.length - 1);
				d.putLongArray("Path", np);
			}
		}
		if (!Quests.isActive(p, Quest.BABAI))
			return;
		int st = Quests.step(p, Quest.BABAI);
		// акт 2: одне контрольоване зникнення — уранці після збору зачіпок
		if (st == 0 && d.getBoolean("VanishPending") && StoryTales.nightId(level) > d.getLong("VanishAfter") && level.getDayTime() % 24000 < 3000) {
			SettlementData.Settlement s = StoryTales.byId(level, d.getInt("Village"));
			if (s == null) {
				s = StoryTales.villageAt(p, 600);
				if (s != null)
					d.putInt("Village", s.id);
			}
			if (s != null)
				vanish(p, level, s, d);
		}
		if (st == 1 && p.tickCount % 40 == 11)
			for (int i = 0; i < 3; i++)
				if ((d.getInt("Spots") & 1 << i) == 0 && d.contains("Spot" + i)) {
					BlockPos q = BlockPos.of(d.getLong("Spot" + i));
					if (q.distSqr(p.blockPosition()) < 400)
						level.sendParticles(p, ParticleTypes.WHITE_ASH, false, q.getX() + .5, q.getY() + .8, q.getZ() + .5, 6, .2, .2, .2, .01);
				}
		// сусіди шукають дитину: криниця, дорога, поле
		if (st >= 1 && st <= 3 && p.tickCount % 400 == 17) {
			SettlementData.Settlement s = StoryTales.byId(level, d.getInt("Village"));
			if (s != null)
				for (SettlerEntity n : level.getEntitiesOfClass(SettlerEntity.class, new AABB(s.center).inflate(s.radius + 20), x -> Story.owns(x) && Story.role(x).equals("babai_neighbor"))) {
					int r = level.random.nextInt(3);
					BlockPos to = r == 0 ? s.square() : s.center.offset(level.random.nextInt(s.radius * 2) - s.radius, 0, level.random.nextInt(s.radius * 2) - s.radius);
					Story.setHome(n, new BlockPos(to.getX(), Builder.realGround(level, to.getX(), to.getZ()) + 1, to.getZ()));
					n.say(r == 0 ? "Ганнусю-у-у!" : "Може, в полі? Може, до річки пішла?");
				}
		}
		// акт 3: засідка — вогник у вікні, гравець усередині, ніч
		if (st == 2 && d.getBoolean("Agreed") && StoryTales.night(level) && d.getLong("AmbushNight") != StoryTales.nightId(level) && p.tickCount % 40 == 9)
			ambush(p, level, d);
		// акт 4: голос дитини з торби
		if (st == 4 && p.tickCount % 200 == 31) {
			CompoundTag hut = Story.state(level, HUT);
			if (hut != null && hut.contains("Sack") && Story.hdist(p, BlockPos.of(hut.getLong("Sack"))) < 12) {
				level.playSound(null, BlockPos.of(hut.getLong("Sack")), SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, .5F, 1.9F);
				Story.hint(p, "Десь зовсім поруч тихо плаче дитина... Але її ніде не видно. Голос — із великої торби.");
			}
		}
		// акт 5–6: у торбі
		if ("sack".equals(StoryTales.pocket(p)))
			insideSack(p, level, d, st);
		// фінал: дитина йде за гравцем додому
		if (st == 7 && p.tickCount % 20 == 3)
			leadHome(p, level, d);
	}

	private static void marks(ServerPlayer p, ServerLevel level) {
		ListTag list = SettlementData.get(level).global.getList("BabaiMarks", Tag.TAG_COMPOUND);
		long now = level.getGameTime();
		for (int i = 0; i < list.size(); i++) {
			CompoundTag m = list.getCompound(i);
			BlockPos q = BlockPos.of(m.getLong("P"));
			if (m.getLong("Until") < now || q.distSqr(p.blockPosition()) > 18 * 18)
				continue;
			if (m.getString("T").equals("scratch"))
				level.sendParticles(p, ParticleTypes.WHITE_ASH, false, q.getX() + .5, q.getY() + .5, q.getZ() + .5, 3, .25, .3, .25, 0);
			else
				level.sendParticles(p, new BlockParticleOption(ParticleTypes.FALLING_DUST, BROWN_WOOL.defaultBlockState()), false, q.getX() + .5, q.getY() + .9, q.getZ() + .5, 2, .2, .1, .2, 0);
		}
	}

	/** Огляд позначок (подряпини/волокна) і місць у хаті зниклої дитини; подряпину на власному вікні можна протерти. */
	@SubscribeEvent
	public static void inspect(PlayerInteractEvent.RightClickBlock event) {
		if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer p) || !Story.overworld(p))
			return;
		ServerLevel level = p.serverLevel();
		BlockPos at = event.getPos();
		CompoundTag d = data(p);
		// торба в хатині (вхід) і шви всередині
		if (sackClick(p, level, at, d)) {
			event.setCanceled(true);
			return;
		}
		ListTag list = SettlementData.get(level).global.getList("BabaiMarks", Tag.TAG_COMPOUND);
		for (int i = 0; i < list.size(); i++) {
			CompoundTag m = list.getCompound(i);
			BlockPos q = BlockPos.of(m.getLong("P"));
			if (q.distSqr(at) > 2 || m.getLong("Until") < level.getGameTime())
				continue;
			boolean scratch = m.getString("T").equals("scratch");
			if (Quests.isActive(p, Quest.BABAI) && Quests.step(p, Quest.BABAI) == 0)
				clue(p, scratch ? 8 : 16, scratch ? "подряпини на шибці — довгі, наче від нігтів, рівно на висоті двох людей" : "волокна грубої мокрої мішковини на тину");
			else if (scratch && p.getMainHandItem().isEmpty()) {
				list.remove(i);
				SettlementData.get(level).changed();
				Story.hint(p, "Ти протер шибку. Відбиток довгих пальців зник.");
			} else
				Story.hint(p, scratch ? "На шибці — відбиток долоні з надто довгими пальцями." : "На тину — клапоть мокрої мішковини.");
			event.setCanceled(true);
			return;
		}
		if (Quests.isActive(p, Quest.BABAI) && Quests.step(p, Quest.BABAI) == 1)
			for (int i = 0; i < 3; i++)
				if (d.contains("Spot" + i) && BlockPos.of(d.getLong("Spot" + i)).distSqr(at) <= 3 && (d.getInt("Spots") & 1 << i) == 0) {
					d.putInt("Spots", d.getInt("Spots") | 1 << i);
					String[] what = {"Двері замкнені зсередини — ніхто не виходив. А на шибці з того боку — сліди довгих пальців.",
							"На цвяху у вікні — відрізане волокно торби. Не порване — відрізане.", "Під лавою — зім'ята ганчір'яна лялька. Ганнуся без неї не засинала."};
					Story.note(p, what[i]);
					if (Integer.bitCount(d.getInt("Spots")) == 3) {
						Story.step(p, Quest.BABAI, 2, null);
						Story.note(p, "Докази є, а дитини нема. Мати каже: «Він приходить до тих самих вікон». Домовся з нею про засідку.");
					}
					event.setCanceled(true);
					return;
				}
	}

	private static void vanish(ServerPlayer p, ServerLevel level, SettlementData.Settlement s, CompoundTag d) {
		d.remove("VanishPending");
		SettlementData.Building house = null;
		Window w = null;
		for (SettlementData.Building b : s.buildings)
			if (house(b) && b.door() != null && (w = window(level, b, 0)) != null) {
				house = b;
				break;
			}
		if (house == null) {
			d.putBoolean("VanishPending", true);
			d.putLong("VanishAfter", StoryTales.nightId(level));
			return;
		}
		d.putInt("House", s.buildings.indexOf(house));
		BlockPos door = house.door();
		BlockPos inside = door.relative(house.facing().getOpposite(), 2);
		d.putLong("Spot0", w.glass.asLong());
		d.putLong("Spot1", w.inside.asLong());
		d.putLong("Spot2", inside.asLong());
		d.putLong("Window", w.glass.asLong());
		d.putInt("Spots", 0);
		BlockPos out = outsideDoor(level, door);
		Story.actor(level, "babai_mother", "Мати Ганнусі", Profession.WEAVER, true, false, out);
		Story.actor(level, "babai_neighbor", "Сусід Степан", Profession.FARMER, false, false, s.square());
		Story.actor(level, "babai_neighbor", "Кума Одарка", Profession.FARMER, true, false, s.square().east(3));
		Story.step(p, Quest.BABAI, 1, out);
		Story.note(p, "Вдосвіта в селі " + s.name + " мати не знайшла в колисці доньки Ганнусі. Сусіди шукають біля криниці, на дорозі, у полі. Огляни хату сам.");
	}

	private static void ambush(ServerPlayer p, ServerLevel level, CompoundTag d) {
		SettlementData.Settlement s = StoryTales.byId(level, d.getInt("Village"));
		if (s == null || d.getInt("House") >= s.buildings.size())
			return;
		SettlementData.Building b = s.buildings.get(d.getInt("House"));
		BlockPos glass = BlockPos.of(d.getLong("Window"));
		Window w = windowAt(level, glass, b.box().getCenter());
		if (w == null || !b.box().inflatedBy(1).isInside(p.blockPosition()))
			return;
		if (level.getBrightness(LightLayer.BLOCK, w.inside) < 11) {
			if (p.tickCount % 400 == 9)
				Story.hint(p, "Залиш вогник біля вікна — свічку чи ліхтар, — щоб він подумав, що в хаті не сплять.");
			return;
		}
		d.putLong("AmbushNight", StoryTales.nightId(level));
		Act a = spawn(level, p, w.stand, 20, 32, "ambush", "ambush");
		if (a == null) {
			d.remove("AmbushNight");
			return;
		}
		BlockPos door = doorNear(level, b.door(), 2);
		BlockPos out = door == null ? w.stand : outsideDoor(level, door);
		Direction dir = Direction.Plane.HORIZONTAL.getRandomDirection(level.random);
		d.putInt("Dir", dir.get2DDataValue());
		BlockPos woods = s.center.relative(dir, s.radius + 40);
		woods = new BlockPos(woods.getX(), Builder.realGround(level, woods.getX(), woods.getZ()) + 1, woods.getZ());
		BlockPos wd = woods;
		a.go(w.stand, .45).hold(30, w.glass).run(() -> {
			scratch(level, w.glass, 3);
			Story.hint(p, "Він прийшов. Заглядає у вікно... Не ворушись.");
		}).hold(100, w.glass).go(out, .45).run(() -> {
			if (door != null)
				for (int i = 0; i < 3; i++)
					StoryTales.later(level, i * 20, () -> sound(level, door, SoundEvents.WOODEN_DOOR_CLOSE, .2F, 1.5F));
			Story.hint(p, "Тихо клацає клямка... Простеж за ним, сполохай світлом — або спробуй затримати.");
		}).hold(80, door == null ? w.glass : door).run(() -> trail(level, out, wd)).go(wd, .55).run(() -> ambushOutcome(p, "followed"));
		a.onEnd = () -> ambushOutcome(p, "left");
	}

	static void ambushOutcome(ServerPlayer p, String how) {
		if (!Quests.isActive(p, Quest.BABAI) || Quests.step(p, Quest.BABAI) != 2)
			return;
		ServerLevel level = p.serverLevel();
		CompoundTag d = data(p);
		SettlementData.Settlement s = StoryTales.byId(level, d.getInt("Village"));
		Direction dir = Direction.from2DDataValue(d.getInt("Dir"));
		String side = switch (dir) {
			case NORTH -> "на північ";
			case SOUTH -> "на південь";
			case EAST -> "на схід";
			default -> "на захід";
		};
		Story.note(p, switch (how) {
			case "followed" -> "Ти йшов за ним до самого лісу " + side + ". На краю він обернувся — і пропав між стовбурами. Далі — лише волочені сліди.";
			case "scared" -> "Світло сполохало його — він кинувся " + side + ", лишивши на тину нове волокно торби.";
			case "held" -> "Затримати не вдалося — але він кинувся " + side + ", і з торби випала жмутка мокрого моху з далекого гаю.";
			default -> "Уранці під вікном — сліди: довгі кроки й волочена торба, " + side + ", до лісу.";
		});
		BlockPos edge = s == null ? p.blockPosition() : s.center.relative(dir, s.radius + 6);
		edge = new BlockPos(edge.getX(), Builder.realGround(level, edge.getX(), edge.getZ()) + 1, edge.getZ());
		Story.actor(level, "babai_forester", "Старий лісник Мирон", Profession.HERBALIST, false, true, edge);
		Story.step(p, Quest.BABAI, 3, edge);
		Story.note(p, "Сліди ведуть туди, де ходить старий лісник. Розпитай його.");
	}

	// ------------------------------------------------------------------ розмови

	private static void talk(SettlerEntity e, ServerPlayer p, String role) {
		ServerLevel level = p.serverLevel();
		int st = Quests.isActive(p, Quest.BABAI) ? Quests.step(p, Quest.BABAI) : Quests.isDone(p, Quest.BABAI) ? 99 : -1;
		CompoundTag d = data(p);
		switch (role) {
			case "babai_mother" -> {
				if (st == 99) {
					Story.say(p, e, "Ганнуся спить, а я досі прислухаюся до вікна. Та вже нікого. Дякую тобі.", List.of(Story.bye()));
					return;
				}
				if (st == 1) {
					Story.say(p, e, "Двері були замкнені! Я сама засувала... А її нема. Оглянь, благаю: вікно, лаву, все.", List.of(Story.bye()));
					return;
				}
				if (st == 2 && !d.getBoolean("Agreed")) {
					Story.say(p, e, "Він приходить до тих самих вікон, кажуть. То нехай прийде ще раз — і хай побачить, що його чекають.", List.of(Story.opt("Домовимось: я сховаюся в хаті, а ви залиште вогник у вікні", () -> {
						d.putBoolean("Agreed", true);
						Story.note(p, "Засідка: уночі будь у хаті, біля вікна має горіти свічка чи ліхтар. Сховайся за меблями й чекай.");
					}), Story.bye()));
					return;
				}
				Story.say(p, e, st >= 5 ? "Ти знайшов її? Скажи, що знайшов!" : "Чекаю. Вогник горить.", List.of(Story.bye()));
			}
			case "babai_neighbor" -> Story.say(p, e, st == 99 ? "Знайшлася Ганнуся! Ну й ніч була..." : "Шукаємо дитину... Ти б краще в хаті подивився — там щось не так.", List.of(Story.bye()));
			case "babai_forester" -> {
				if (st == 3) {
					Story.say(p, e, "Торба, сліди, мох із гаю... Знаю я те місце. У Вовчому гаю стоїть перекошена хатина — я туди не ходжу і тобі не раджу. "
							+ "Там торби висять на кожному цвяху, а вночі з них хтось шепоче.", List.of(Story.opt("Покажи, де той гай", () -> {
								Direction dir = Direction.from2DDataValue(d.getInt("Dir"));
								BlockPos near = e.blockPosition().relative(dir, 260);
								BlockPos at = Story.anchor(level, HUT, near, 0, 140, b -> b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_TAIGA));
								Story.step(p, Quest.BABAI, 4, at);
								Story.note(p, "Лісник показав напрям: хатина Бабая — " + Math.round(Story.hdist(p, at)) + " кроків звідси.");
							})));
					return;
				}
				Story.say(p, e, st == 99 ? "Кажуть, хатина в гаю тепер порожня. Тиха. Навіть сови вернулися." : "Ліс знає більше, ніж розповідає.", List.of(Story.bye()));
			}
			case "babai_child" -> {
				if (st == 7) {
					Story.say(p, e, "Там було темно й тісно, і хтось співав... А тепер душі пішли на небо, так? Відведи мене до мами!", List.of(Story.opt("Ходімо, тримайся поруч", () -> {
						d.putBoolean("Lead", true);
						Story.hint(p, "Ганнуся йде за тобою. Не біжи — вона мала.");
					})));
					return;
				}
				Story.say(p, e, st == 99 ? "Мама каже, ти — як із казки!" : "Мені страшно...", List.of(Story.bye()));
			}
			default -> Story.say(p, e, "...", List.of(Story.bye()));
		}
	}

	private static void leadHome(ServerPlayer p, ServerLevel level, CompoundTag d) {
		CompoundTag hut = Story.state(level, HUT);
		if (hut == null || !hut.hasUUID("Child") || !(level.getEntity(hut.getUUID("Child")) instanceof SettlerEntity child))
			return;
		SettlerEntity mother = null;
		for (SettlerEntity m : level.getEntitiesOfClass(SettlerEntity.class, child.getBoundingBox().inflate(10), x -> Story.owns(x) && Story.role(x).equals("babai_mother")))
			mother = m;
		if (mother != null) {
			Story.setHome(child, mother.blockPosition());
			child.say("Мамо!");
			mother.say("Ганнусю! Дитино моя!");
			Story.finish(p, Quest.BABAI, "B", 230, "Бабая затягли душі з його ж торби; Ганнусю повернуто матері.");
			Story.note(p, "Нічні стуки в цьому світі стихли назавжди. А в селі ще довго розказуватимуть про старого з торбою.");
			return;
		}
		if (d.getBoolean("Lead") && child.distanceTo(p) < 40) {
			Story.setHome(child, p.blockPosition());
			child.getNavigation().moveTo(p, 1.0);
		}
	}

	// ================================================================ акт 4: хатина в гаю; акт 5–6: нутро торби

	static final int PY = -42; // підлога кишені

	private static void hut(Builder b, CompoundTag state) {
		BlockState plank = DARK_OAK_PLANKS.defaultBlockState(), post = Builder.axis(DARK_OAK_LOG.defaultBlockState(), Direction.Axis.Y);
		for (int x = -9; x <= 9; x++)
			for (int z = -8; z <= 8; z++) {
				b.foundation(x, 0, z, (x * 7 + z * 3 & 3) == 0 ? COARSE_DIRT.defaultBlockState() : PODZOL.defaultBlockState());
				if (Math.abs(x) <= 6 && Math.abs(z) <= 5)
					b.clearNatural(x, 1, 12, z);
			}
		// перекошена хатина: стіни з нахилом, дах уривками
		for (int x = -5; x <= 5; x++)
			for (int z = -4; z <= 4; z++) {
				b.set(x, 0, z, (x + z) % 3 == 0 ? DARK_OAK_PLANKS.defaultBlockState() : COARSE_DIRT.defaultBlockState());
				for (int y = 1; y <= 4; y++) {
					boolean edge = Math.abs(x) == 5 || Math.abs(z) == 4;
					if (!edge)
						continue;
					int lean = y >= 3 && x == 5 ? -1 : 0;
					b.set(x + lean, y, z, Math.abs(x) == 5 && Math.abs(z) == 4 ? post : (x * 5 + y * 3 + z) % 11 == 0 ? AIR.defaultBlockState() : plank);
				}
			}
		for (int x = -6; x <= 6; x++)
			for (int z = -5; z <= 5; z++) {
				int y = 5 + (5 - Math.abs(z)) / 2 - (x > 3 ? 1 : 0);
				if ((x * 3 + z * 7) % 9 != 0)
					b.set(x, y, z, Builder.slab(DARK_OAK_SLAB.defaultBlockState(), false));
			}
		b.air(-1, 1, 4, 0, 3, 4);
		b.set(-5, 2, 0, AIR.defaultBlockState());
		state.putLong("Door", b.world(0, 1, 6).asLong());
		// старі дитячі іграшки, порожні торби на цвяхах, надряпані знаки біля вузлів
		b.set(-4, 1, -3, RED_CARPET.defaultBlockState());
		b.set(-3, 1, -3, YELLOW_CARPET.defaultBlockState());
		b.set(-4, 1, -2, OAK_FENCE.defaultBlockState());
		b.set(-4, 2, -2, Builder.slab(OAK_SLAB.defaultBlockState(), false));
		b.set(3, 1, 3, WHITE_CARPET.defaultBlockState());
		b.set(4, 1, 3, CANDLE.defaultBlockState());
		for (int i = 0; i < 6; i++) {
			int x = -4 + i * 2;
			b.set(x, 4, -3, CHAIN.defaultBlockState());
			b.set(x, 3, -3, i % 2 == 0 ? BROWN_WOOL.defaultBlockState() : BROWN_CARPET.defaultBlockState());
		}
		Story.sign(b, -4, 2, 3, Direction.NORTH, "ᛝ ᛝ ᛝ", "ᛝ  ᛝ", "ᛝ ᛝ ᛝ");
		Story.sign(b, 4, 2, -3, Direction.SOUTH, "три вузли", "і шов", "ᛝ");
		// велика торба з відкритим швом
		for (int x = 1; x <= 3; x++)
			for (int z = -3; z <= -1; z++)
				for (int y = 1; y <= 2; y++)
					b.set(x, y, z, BROWN_WOOL.defaultBlockState());
		b.set(2, 3, -2, BROWN_WOOL.defaultBlockState());
		b.set(2, 2, 0, WHITE_WOOL.defaultBlockState());
		state.putLong("Sack", b.world(2, 2, 0).asLong());
		b.set(0, 4, 0, LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true));
		state.putString("Hint", "Перекошена хатина. Торби на кожному цвяху, у кутку — дитячі іграшки. І одна торба — величезна, зі швом, що розходиться.");
		sack(b, state);
		Treasures.boxAt(b, state, -13, PY - 3, -13, 13, 12, 13);
	}

	/** Нутро торби: компактний текстильний лабіринт — підвішені речі, старі двері, хиткі дошки, три вузли й останній шов. */
	private static void sack(Builder b, CompoundTag state) {
		BlockState brown = BROWN_WOOL.defaultBlockState(), white = WHITE_WOOL.defaultBlockState(), light = LIGHT_GRAY_WOOL.defaultBlockState();
		int y0 = PY;
		for (int x = -12; x <= 12; x++)
			for (int z = -12; z <= 12; z++)
				for (int y = y0 - 2; y <= y0 + 8; y++) {
					boolean shell = Math.abs(x) == 12 || Math.abs(z) == 12 || y <= y0 || y == y0 + 8;
					b.set(x, y, z, shell ? ((x * 3 + y + z * 5) % 7 == 0 ? light : brown) : AIR.defaultBlockState());
				}
		// внутрішні стіни-складки
		int[][] walls = {{-11, -2, -4, -2}, {-11, 2, -4, 2}, {-4, -11, -4, -3}, {-4, 3, -4, 11}, {4, -11, 4, -3}, {4, 3, 4, 11}, {-3, -6, 3, -6}, {-3, 6, 3, 6}, {5, -2, 11, -2},
				{5, 2, 11, 2}};
		for (int[] w : walls)
			for (int x = w[0]; x <= w[2]; x++)
				for (int z = w[1]; z <= w[3]; z++)
					for (int y = y0 + 1; y <= y0 + 6; y++)
						b.set(x, y, z, (x + y + z) % 5 == 0 ? white : brown);
		// проходи зі старими дверима (заслінки: Бабай не відчиняє дверей)
		b.door(-4, y0 + 1, 0, OAK_DOOR.defaultBlockState(), Direction.EAST);
		b.door(4, y0 + 1, 0, SPRUCE_DOOR.defaultBlockState(), Direction.EAST);
		b.air(0, y0 + 1, -6, 0, y0 + 2, -6);
		b.air(0, y0 + 1, 6, 0, y0 + 2, 6);
		b.door(-4, y0 + 1, -7, OAK_DOOR.defaultBlockState(), Direction.EAST);
		b.door(4, y0 + 1, 7, SPRUCE_DOOR.defaultBlockState(), Direction.EAST);
		// яма посередині з хиткими дошками (м'яке сіно внизу), міст з'явиться, коли підтягнеш мотузку
		for (int x = -3; x <= 3; x++)
			for (int z = -3; z <= 3; z++) {
				b.set(x, y0, z, AIR.defaultBlockState());
				b.set(x, y0 - 1, z, HAY_BLOCK.defaultBlockState());
			}
		b.set(-3, y0, -3, SCAFFOLDING.defaultBlockState());
		b.set(-2, y0, -2, SCAFFOLDING.defaultBlockState());
		state.putLong("Bridge", b.world(-3, y0, 0).asLong());
		state.putLong("BridgeEnd", b.world(3, y0, 0).asLong());
		// підвішені речі
		int[][] hang = {{-8, -8}, {-8, 8}, {0, -9}, {8, -8}, {8, 8}, {0, 9}, {-7, 0}, {7, 0}};
		for (int[] h : hang) {
			b.set(h[0], y0 + 7, h[1], CHAIN.defaultBlockState());
			b.set(h[0], y0 + 6, h[1], CHAIN.defaultBlockState());
			b.set(h[0], y0 + 5, h[1], (h[0] + h[1]) % 3 == 0 ? LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : BROWN_CARPET.defaultBlockState());
		}
		b.set(-9, y0 + 1, -9, BARREL.defaultBlockState());
		b.set(-9, y0 + 1, 9, CRAFTING_TABLE.defaultBlockState());
		b.set(9, y0 + 1, -9, RED_CARPET.defaultBlockState());
		b.set(-10, y0 + 1, 5, OAK_FENCE.defaultBlockState());
		b.set(-10, y0 + 2, 5, Builder.slab(OAK_SLAB.defaultBlockState(), false));
		// вхід/вихід — шов у стіні
		state.putLong("Entry", b.world(-10, y0 + 1, 0).asLong());
		b.set(-12, y0 + 2, 0, WHITE_WOOL.defaultBlockState());
		b.set(-12, y0 + 3, 0, WHITE_WOOL.defaultBlockState());
		state.putLong("Exit", b.world(-12, y0 + 2, 0).asLong());
		state.putLong("ExitTop", b.world(-12, y0 + 3, 0).asLong());
		// акт 5: перекрити шлях (засувка), підтягнути мотузку (міст), три кріплення
		b.set(-6, y0 + 2, -1, LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.LeverBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.WALL)
				.setValue(net.minecraft.world.level.block.LeverBlock.FACING, Direction.SOUTH));
		Story.sign(b, -7, y0 + 3, -1, Direction.SOUTH, "засувка:", "перекрити", "шлях до шва");
		Treasures.recvAt(b, state, -6, y0 + 2, -1, 0, "use");
		b.set(-3, y0 + 4, 1, CHAIN.defaultBlockState());
		b.set(-3, y0 + 3, 1, CHAIN.defaultBlockState());
		Treasures.recvAt(b, state, -3, y0 + 3, 1, 1, "line|winch|use");
		int[][] mounts = {{8, -9}, {9, 6}, {-2, 9}};
		for (int i = 0; i < 3; i++) {
			b.set(mounts[i][0], y0 + 2, mounts[i][1], STRIPPED_SPRUCE_LOG.defaultBlockState());
			Treasures.recvGroup(b, state, mounts[i][0], y0 + 2, mounts[i][1], 2 + i, 2, "use");
		}
		// закуток дитини — за складкою, яка відкриється, коли знайдено кріплення
		for (int y = y0 + 1; y <= y0 + 4; y++)
			for (int z = -1; z <= 1; z++)
				b.set(8, y, z, white);
		ListTag gates = new ListTag();
		long[] g = new long[12];
		int k = 0;
		for (int y = y0 + 1; y <= y0 + 4; y++)
			for (int z = -1; z <= 1; z++)
				g[k++] = b.world(8, y, z).asLong();
		state.putLongArray("Gates", g);
		state.putLong("Nook", b.world(10, y0 + 1, 0).asLong());
		// акт 6: три вузли, що тримають душі, і останній шов
		int[][] knots = {{-7, 5, -9}, {7, 5, -9}, {0, 5, 10}};
		for (int i = 0; i < 3; i++) {
			b.set(knots[i][0], y0 + knots[i][1] + 1, knots[i][2], CHAIN.defaultBlockState());
			b.set(knots[i][0], y0 + knots[i][1], knots[i][2], white);
			b.set(knots[i][0], y0 + knots[i][1] - 1, knots[i][2], CHAIN.defaultBlockState());
			state.putLong("Knot" + i, b.world(knots[i][0], y0 + knots[i][1], knots[i][2]).asLong());
			b.set(knots[i][0], y0 + 1, knots[i][2], Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
		}
		for (int y = y0 + 2; y <= y0 + 4; y++)
			for (int z = -1; z <= 1; z++)
				b.set(12, y, z, white);
		state.putLong("Seam", b.world(12, y0 + 3, 0).asLong());
		state.putLong("BabaiIn", b.world(10, y0 + 1, 9).asLong());
		state.putInt("Need", 5);
		state.putString("Msg", "Останнє кріплення відпустило — складка тканини опала. За нею хтось тихо схлипує.");
		state.putBoolean("Free", true);
		state.putString("Quest", "babai:5");
	}

	private static void bridge(ServerLevel level, CompoundTag s) {
		BlockPos a = BlockPos.of(s.getLong("Bridge")), z = BlockPos.of(s.getLong("BridgeEnd"));
		for (BlockPos q : BlockPos.betweenClosed(a, z))
			level.setBlock(q, SPRUCE_PLANKS.defaultBlockState(), 3);
		level.playSound(null, a, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1F, .6F);
	}

	private static void childFound(ServerLevel level, CompoundTag s, ServerPlayer p) {
		BlockPos nook = BlockPos.of(s.getLong("Nook"));
		SettlerEntity c = Story.actor(level, "babai_child", "Мала Ганнуся", Profession.CHILD, true, false, nook);
		if (c != null)
			s.putUUID("Child", c.getUUID());
		SettlementData.get(level).changed();
		Story.note(p, "Жива! Ганнуся сидить у закутку, обійнявши коліна. Відведи її до шва-виходу — вона піде за тобою.");
	}

	static boolean pocketAlive(ServerPlayer p) {
		return Quests.isActive(p, Quest.BABAI) && Quests.step(p, Quest.BABAI) == 5;
	}

	private static boolean sackClick(ServerPlayer p, ServerLevel level, BlockPos at, CompoundTag d) {
		CompoundTag s = Story.anchored(level, HUT) ? Story.state(level, HUT) : null;
		if (s == null || !s.contains("Sack"))
			return false;
		int st = Quests.isActive(p, Quest.BABAI) ? Quests.step(p, Quest.BABAI) : -1;
		if (at.equals(BlockPos.of(s.getLong("Sack")))) {
			if (gone(level)) {
				Story.hint(p, "Тут була торба. Лишився тільки пил.");
				return true;
			}
			if (st == 4 || st == 5 || st == 6) {
				if (st == 4) {
					Story.step(p, Quest.BABAI, 5, null);
					Story.note(p, "Ти торкнувся відкритого шва — і торба втягнула тебе всередину. Тут простір, якого не може бути в мішку.");
				}
				StoryTales.enter(p, "sack", BlockPos.of(s.getLong("Entry")), BlockPos.of(s.getLong("Door")));
				if (st == 6)
					startLastKnock(p, level, s);
			} else
				Story.hint(p, "Величезна вогка торба. Шов розходиться, і звідти тягне холодом.");
			return true;
		}
		if (!"sack".equals(StoryTales.pocket(p)))
			return false;
		if (at.equals(BlockPos.of(s.getLong("Exit"))) || at.equals(BlockPos.of(s.getLong("ExitTop")))) {
			if (st == 6) {
				Story.hint(p, "Шов-вихід затягнувся! Спершу — три вузли й останній шов.");
				return true;
			}
			StoryTales.leave(p, BlockPos.of(s.getLong("Door")));
			return true;
		}
		if (st != 6 || !p.getMainHandItem().is(Items.SHEARS))
			return false;
		int knots = s.getInt("Knots");
		for (int i = 0; i < 3; i++)
			if (at.equals(BlockPos.of(s.getLong("Knot" + i))) && (knots & 1 << i) == 0) {
				s.putInt("Knots", knots | 1 << i);
				level.setBlock(at, AIR.defaultBlockState(), 3);
				level.sendParticles(ParticleTypes.SOUL, at.getX() + .5, at.getY() + .5, at.getZ() + .5, 25, .4, .4, .4, .05);
				level.playSound(null, at, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1F, .6F);
				level.playSound(null, at, SoundEvents.SOUL_ESCAPE, SoundSource.BLOCKS, 1F, 1F);
				Story.hint(p, Integer.bitCount(knots | 1 << i) == 3 ? "Усі три вузли розрізано! Тепер — останній шов у дальній стіні." : "Вузол розпався — з нього вилетіли світлі іскри.");
				SettlementData.get(level).changed();
				return true;
			}
		BlockPos seam = BlockPos.of(s.getLong("Seam"));
		if (at.distSqr(seam) <= 2) {
			if (Integer.bitCount(s.getInt("Knots")) < 3) {
				Story.hint(p, "Шов не піддається, доки його тримають вузли.");
				return true;
			}
			finale(p, level, s);
			return true;
		}
		return false;
	}

	private static void insideSack(ServerPlayer p, ServerLevel level, CompoundTag d, int st) {
		CompoundTag s = Story.state(level, HUT);
		if (s == null)
			return;
		// простір хитається під кроками Бабая
		if (p.tickCount % 220 == 40) {
			level.playSound(null, p.blockPosition().above(6), SoundEvents.WOOD_STEP, SoundSource.HOSTILE, 1F, .45F);
			p.setDeltaMovement(p.getDeltaMovement().add((level.random.nextDouble() - .5) * .3, 0, (level.random.nextDouble() - .5) * .3));
			p.hurtMarked = true;
			Story.hint(p, "Торба хитнулася. Десь угорі — кроки.");
		}
		// дитина йде за гравцем до шва-виходу
		if (st == 5 && s.hasUUID("Child") && level.getEntity(s.getUUID("Child")) instanceof SettlerEntity c) {
			Story.setHome(c, p.blockPosition());
			if (p.tickCount % 10 == 0)
				c.getNavigation().moveTo(p, 1.0);
			BlockPos entry = BlockPos.of(s.getLong("Entry"));
			if (c.blockPosition().distSqr(entry) < 9 && p.blockPosition().distSqr(entry) < 16) {
				// дитина вилазить крізь шов назовні (поза поглядом гравця — він усередині)
				c.discard();
				SettlerEntity out = Story.actor(level, "babai_child", "Мала Ганнуся", Profession.CHILD, true, false, BlockPos.of(s.getLong("Door")));
				if (out != null)
					s.putUUID("Child", out.getUUID());
				Story.step(p, Quest.BABAI, 6, null);
				Story.note(p, "Ганнуся вислизнула крізь шов назовні. І тут торба здригнулася: шов-вихід затягнувся сам собою. Бабай повернувся — зашивати свою торбу!");
				startLastKnock(p, level, s);
			}
		}
	}

	/** Акт 6: Бабай усередині торби відновлює шви; гравець тримає його світлом і дверима, ріже вузли й останній шов. */
	private static void startLastKnock(ServerPlayer p, ServerLevel level, CompoundTag s) {
		for (Act a : ACTS.values())
			if (a.role.equals("pocket") && a.player.equals(p.getUUID()))
				return;
		s.putInt("Knots", 0);
		for (int i = 0; i < 3; i++)
			level.setBlock(BlockPos.of(s.getLong("Knot" + i)), WHITE_WOOL.defaultBlockState(), 3);
		BlockPos in = BlockPos.of(s.getLong("BabaiIn"));
		EnderMan b = StoryTales.spawnTale(level, EntityType.ENDERMAN, "babai", "Бабай", Vec3.atBottomCenterOf(in));
		if (b == null)
			return;
		b.setCarriedBlock(BROWN_WOOL.defaultBlockState());
		b.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(.2);
		Act a = new Act(b.getUUID(), p.getUUID(), "last", "pocket");
		ACTS.put(b.getUUID(), a);
		Story.hint(p, "Він тут. Тримай його світлом, зачиняй двері перед ним — і ріж вузли ножицями!");
	}

	private static void resew(Act a, EnderMan b, ServerPlayer p, ServerLevel level) {
		CompoundTag s = Story.state(level, HUT);
		if (s == null || !"sack".equals(StoryTales.pocket(p))) {
			end(a, b);
			return;
		}
		int knots = s.getInt("Knots");
		// світло тримає на відстані
		if (lightIn(p) && p.distanceTo(b) < 5.5) {
			Vec3 back = b.position().subtract(p.position()).normalize().scale(4);
			b.getNavigation().moveTo(b.getX() + back.x, b.getY(), b.getZ() + back.z, .7);
			if (a.age % 40 == 0)
				level.playSound(null, b.blockPosition(), SoundEvents.WOOL_HIT, SoundSource.HOSTILE, .8F, .4F);
			return;
		}
		// коротка атака й безпечний відступ
		if (p.distanceTo(b) < 2 && a.age - a.waited > 40) {
			a.waited = a.age;
			Vec3 push = p.position().subtract(b.position()).normalize().scale(.8);
			p.setDeltaMovement(push.x, .35, push.z);
			p.hurtMarked = true;
			p.hurt(level.damageSources().mobAttack(b), 2F);
		}
		// іде до найближчого розрізаного вузла й зашиває його
		BlockPos target = null;
		for (int i = 0; i < 3; i++)
			if ((knots & 1 << i) != 0) {
				BlockPos k = BlockPos.of(s.getLong("Knot" + i));
				if (target == null || k.distSqr(b.blockPosition()) < target.distSqr(b.blockPosition()))
					target = k;
			}
		if (target == null) {
			if (a.age % 20 == 0)
				b.getNavigation().moveTo(p, .45);
			return;
		}
		BlockPos ground = new BlockPos(target.getX(), BlockPos.of(s.getLong("Entry")).getY(), target.getZ());
		if (b.blockPosition().distSqr(ground) < 5) {
			for (int i = 0; i < 3; i++)
				if (BlockPos.of(s.getLong("Knot" + i)).equals(target)) {
					s.putInt("Knots", knots & ~(1 << i));
					level.setBlock(target, WHITE_WOOL.defaultBlockState(), 3);
					level.playSound(null, target, SoundEvents.WOOL_PLACE, SoundSource.HOSTILE, 1.2F, .5F);
					Story.hint(p, "Він зашив вузол знову! Не підпускай його до розрізаних вузлів.");
				}
		} else if (a.age % 10 == 0)
			b.getNavigation().moveTo(ground.getX() + .5, ground.getY(), ground.getZ() + .5, .5);
	}

	/** Фіксований фінал: душі з розірваної торби затягують Бабая всередину; торба розпадається пилом. */
	private static void finale(ServerPlayer p, ServerLevel level, CompoundTag s) {
		BlockPos seam = BlockPos.of(s.getLong("Seam"));
		level.setBlock(seam, AIR.defaultBlockState(), 3);
		level.playSound(null, seam, SoundEvents.WOOL_BREAK, SoundSource.BLOCKS, 2F, .4F);
		EnderMan babai = null;
		for (Act a : new ArrayList<>(ACTS.values()))
			if (a.role.equals("pocket") && a.player.equals(p.getUUID()) && level.getEntity(a.body) instanceof EnderMan e) {
				babai = e;
				ACTS.remove(a.body);
			}
		EnderMan b = babai;
		Story.note(p, "Шов розійшовся — і з торби рвонули світлі душі. Десятки. Вони кружляють над Бабаєм, хапають його за довгі руки, одяг, ноги...");
		for (int t = 0; t < 100; t += 5) {
			int k = t;
			StoryTales.later(level, t, () -> {
				if (b != null && b.isAlive()) {
					double a = k * .3;
					for (int i = 0; i < 6; i++)
						level.sendParticles(ParticleTypes.SOUL, b.getX() + Math.cos(a + i) * (2.5 - k / 50.0), b.getY() + 1 + i * .4, b.getZ() + Math.sin(a + i) * (2.5 - k / 50.0), 1, 0, 0, 0, 0);
					if (k == 30) {
						level.playSound(null, b.blockPosition(), SoundEvents.ENDERMAN_SCREAM, SoundSource.HOSTILE, 1.5F, .5F);
						Story.hint(p, "Він уперше закричав — і кинувся тікати. Але його тінь коротшає...");
					}
					if (k > 30)
						b.getNavigation().moveTo(seam.getX() + .5, b.getY(), seam.getZ() + .5, 1.2);
				}
			});
		}
		StoryTales.later(level, 105, () -> {
			if (b != null) {
				level.sendParticles(ParticleTypes.SCULK_SOUL, b.getX(), b.getY() + 1, b.getZ(), 80, .5, 1, .5, .05);
				b.discard();
			}
			Story.note(p, "Душі затягли його всередину торби. Торба склалася — і осипалася пилом.");
			SettlementData data = SettlementData.get(level);
			data.global.putBoolean("BabaiGone", true);
			data.changed();
			BlockPos door = BlockPos.of(s.getLong("Door"));
			StoryTales.leave(p, door);
			BlockPos sack = BlockPos.of(s.getLong("Sack"));
			for (BlockPos q : BlockPos.betweenClosed(sack.offset(-2, -1, -3), sack.offset(2, 2, 0)))
				if (level.getBlockState(q).is(BROWN_WOOL) || level.getBlockState(q).is(WHITE_WOOL))
					level.setBlock(q, AIR.defaultBlockState(), 3);
			for (int t = 0; t < 120; t += 6)
				StoryTales.later(level, t, () -> level.sendParticles(ParticleTypes.SOUL, sack.getX() + .5, sack.getY() + 1 + level.random.nextDouble() * 6, sack.getZ() + .5, 8, 1.5, .5, 1.5, .04));
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, BROWN_WOOL.defaultBlockState()), sack.getX() + .5, sack.getY() + 1, sack.getZ() + .5, 120, 1.5, 1, 1.5, 0);
			Story.step(p, Quest.BABAI, 7, door);
			Story.note(p, "Душі піднялися в небо. Біля хатини чекає Ганнуся — поговори з нею й відведи до матері.");
		});
	}
}
