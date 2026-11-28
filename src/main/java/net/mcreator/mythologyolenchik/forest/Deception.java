package net.mcreator.mythologyolenchik.forest;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Mth;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Рушій лісової омани — спільний для всіх прихованих лісів (IV). Що робить ліс, залежить від
 * рівня (1 плутанина, 2 вигнання, 3 заборона), зони, характеру лісовика й пам'яті лісу про гравця.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Deception {
	private Deception() {
	}

	/** Стан гравця в лісі (лише в пам'яті сервера). */
	static final class Walker {
		long forest = Long.MIN_VALUE;
		double lastNorm = 2, normTrend;
		int cooldown = 200, soundChain, soundKind;
		float illusion, illusionSpike, sentIllusion = -1;
		long spikeUntil, enteredAt, clearUntil, mapUntil;
		long treeWarningUntil, lastForestCut, lakeEchoAt;
		long nextWildlife, nextSpore, nextHerd, nextScene;
		float clearSpike, sentClear = -1F;
		int landmark = -1;
		BlockPos landmarkAt;
		boolean landmarkRepeated;
		List<Wolf> wolves = new ArrayList<>();
		long wolvesUntil, hushUntil;
		boolean sentHush;
		Vec3 soundDir;
		ForestWandering.Visit visit;
		final EnumSet<Trick> seen = EnumSet.noneOf(Trick.class);
		int discovery;
	}

	private static final Map<UUID, Walker> WALKERS = new HashMap<>();
	private static final List<Gift> GIFTS = new ArrayList<>();

	record Gift(ItemEntity item, UUID player, long forest, long at) {
	}

	public static HiddenForests.Forest forestAt(Level level, BlockPos pos) {
		HiddenForests h = HiddenForests.get();
		if (h == null || level.dimension() != Level.OVERWORLD)
			return null;
		return h.at(pos.getX(), pos.getZ());
	}

	/** Чи має гравець право на прохід до серця (квест Господаря). Заповнює сюжет. */
	public static boolean permitted(Player p) {
		return ForestStory.permitted(p);
	}

	// ================================================================ щохвилинне

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent e) {
		if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 5 != 0)
			return;
		ServerLevel level = p.serverLevel();
		if (level.dimension() == Level.OVERWORLD && p.tickCount % 20 == 0)
			Apparitions.tickFace(p);
		Walker w = WALKERS.computeIfAbsent(p.getUUID(), k -> new Walker());
		HiddenForests.Forest f = level.dimension() == Level.OVERWORLD && !p.isSpectator() ? forestAt(level, p.blockPosition()) : null;
		if (f == null) {
			leave(p, w);
			return;
		}
		ForestMemory mem = ForestMemory.get(p.server);
		ForestMemory.Mem m = mem.of(p.getUUID(), f.key);
		long now = level.getGameTime();
		if (w.forest != f.key || w.visit == null) {
			w.forest = f.key;
			w.enteredAt = now;
			w.cooldown = 45 + p.getRandom().nextInt(35);
			w.visit = new ForestWandering.Visit(p.position(), now);
			w.seen.clear();
			w.landmark = -1;
			w.landmarkAt = null;
			w.landmarkRepeated = false;
			w.lakeEchoAt = 0;
			w.discovery = p.getRandom().nextInt(16);
			w.lastNorm = f.norm(p.getX(), p.getZ());
			if (now - m.lastSeen > 24000)
				m.visits++;
		}
		if (p.tickCount % 20 == 0) {
			ForestScenery.observe(p, f);
			ForestTrees.populate(p, f);
			ForestPages.tick(p, f);
			ForestEnt.tick(p, f);
			ForestGuardian.tick(p, f);
			ForestEvidence.tick(p, f, w);
			ForestCouncil.tick(p, f);
			ForestResidents.tick(p, f);
			ForestShrine.tick(p, f);
			ForestLocalStories.tick(p, f);
			ForestWildlife.tick(p, f, w);
			ForestAftermath.tick(p, f);
		}
		if (f.master) ForestDuel.enter(p, f, now);
		m.lastSeen = now;
		double n = f.norm(p.getX(), p.getZ());
		w.normTrend = w.normTrend * 0.9 + (n - w.lastNorm) * 10;
		w.lastNorm = n;
		int zone = f.zone(p.getX(), p.getZ());
		boolean retreat = w.normTrend > 0.04 || (zone == HiddenForests.EDGE && n > 0.85);
		boolean safe = nearPlace(f, HiddenForests.Trails.P_SAFE_GLADE, p, 14);
		boolean lost = ForestWandering.lost(p, f, w, now, safe, m);
		float pressure = safe ? 0 : pressure(f, zone, m, retreat && !lost, p);

		// туман і чари
		float target = Math.min(1, pressure * 0.75F);
		if (!safe && now < w.spikeUntil)
			target = Math.max(target, w.illusionSpike);
		w.illusion += (target - w.illusion) * .15F;
		float clear = safe || ForestStory.clearSight(p) ? 1F : now < w.clearUntil ? w.clearSpike : 0;
		if (!p.isCreative() && !p.isSpectator() && !safe && !ForestStory.blessed(p))
			ForestWandering.tick(p, f, w, zone, now);

		boolean hush = !safe && now < w.hushUntil;
		if (Math.abs(w.illusion - w.sentIllusion) > .03F || clear != w.sentClear || hush != w.sentHush) {
			w.sentIllusion = w.illusion;
			w.sentClear = clear;
			w.sentHush = hush;
			ForestNet.send(p, new ForestNet.State(w.illusion, clear, hush));
		}
		if (safe) {
			tickWolves(p, w, true);
			w.soundChain = 0;
			return;
		}
		if (retreat && (w.visit == null || w.visit.changes.isEmpty()))
			ForestEdits.hurry(level, p.blockPosition(), 40);

		tickWolves(p, w, retreat || ForestStory.blessed(p) || questTrail(p, f));
		BlockPos foot = p.blockPosition().below();
		if (level.getBlockState(foot).is(Blocks.MUD) && ForestEdits.edited(foot))
			p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 0, false, false));
		if (!hush) tickSoundChain(p, w, f);

		// прийоми
		if (--w.cooldown > 0)
			return;
		w.cooldown = (int) Mth.lerp(pressure, 47, 22) + p.getRandom().nextInt(14); // у 5-тикових кроках
		if (pressure < 0.055F || now < m.calmUntil || p.isCreative())
			return;
		trick(p, w, f, zone, m, pressure, retreat);
	}

	/** Наскільки ліс тисне на гравця тут і тепер, 0..1. */
	static float pressure(HiddenForests.Forest f, int zone, ForestMemory.Mem m, boolean retreat, Player p) {
		float[][] base = {
				{0.12F, 0.35F, 0.55F, 0.55F},   // рівень 1 — плутанина
				{0.2F, 0.5F, 0.78F, 0.78F},     // рівень 2 — вигнання
				{0.22F, 0.55F, 0.85F, 1.0F}};   // рівень 3 — заборона
		float v = base[Mth.clamp(f.level - 1, 0, 2)][zone];
		v += m.hostility / 100F * 0.45F - m.favor / 100F * 0.45F;
		if (!m.has(ForestMemory.WARNED) && m.hostility < 10)
			v *= 0.8F; // I.9: спокійному гостеві ліс довше лише показує себе
		if (f.personality == HiddenForests.PRANKSTER)
			v *= 1.1F;
		if (retreat)
			v *= 0.35F;
		if (f.master && ForestStory.blessed(p))
			v *= 0.15F; // II.38 — безпечний прохід
		else if (!f.master && ForestStory.blessed(p))
			v *= .4F;
		else if (f.master && permitted(p))
			v *= 0.6F;
		if (ForestStory.angry(p)) v += .25F;
		if (f.master && p instanceof ServerPlayer player) v *= ForestDuel.pressure(player);
		return Mth.clamp(v, 0, 1);
	}

	private static void leave(ServerPlayer p, Walker w) {
		if (w.forest != Long.MIN_VALUE) {
			w.forest = Long.MIN_VALUE;
			w.mapUntil = 0;
			w.visit = null;
			ForestEdits.hurry(p.serverLevel(), p.blockPosition(), 64);
		}
		w.illusion *= 0.85F;
		if (w.sentHush || w.sentClear > 0 || w.sentIllusion != 0 && w.illusion < .01F) {
			w.illusion = 0;
			w.sentIllusion = 0;
			w.sentClear = 0;
			w.sentHush = false;
			w.hushUntil = 0;
			ForestNet.send(p, new ForestNet.State(0, 0, false));
		}
		tickWolves(p, w, true);
	}

	// ================================================================ вибір прийому

	enum Trick {
		VANISH, FORK, LANDMARK, SIDE_SOUNDS, HUSH, CALL, FOG, ANIMALS, ROOTS, WOLVES, HORSE, MASTER_VOICE, VOICE_ALL, CREAK,
		PEEK, SHADOW, STARE, SCARE, CHASE, BLOCK, TRAVELER, BEAST, HOST, HELPER, LOST, RIVALS, FAMILIAR_VOICE, FOOTPRINTS, WRONG_SOUNDS, FALSE_EXIT, LURE, CHUMAK, PUNISHED, SELF, MEMORY, WATCH, FALSE_INVITE, SILENT_GUIDE, GIANT_STEPS, PEACE_ANIMALS, FACE, TREES_BLOCK, MASTER_SHADOW, MASTER_WALK, DEER, EYES, WOUNDED,
		CAMPFIRE, CARVED, LANTERN, BELL, THROWN, WREATH
	}

	private static final Trick[] LESSER_DISCOVERIES = {Trick.EYES, Trick.WOUNDED, Trick.FOOTPRINTS, Trick.ANIMALS, Trick.TRAVELER,
			Trick.CALL, Trick.WRONG_SOUNDS, Trick.RIVALS, Trick.BEAST, Trick.LANDMARK, Trick.FALSE_EXIT, Trick.CHUMAK,
			Trick.ROOTS, Trick.WOLVES, Trick.LURE, Trick.PUNISHED, Trick.SCARE, Trick.BLOCK, Trick.CHASE, Trick.FAMILIAR_VOICE,
			Trick.CAMPFIRE, Trick.CARVED, Trick.LANTERN, Trick.BELL, Trick.THROWN, Trick.WREATH};
	private static final Trick[] MASTER_DISCOVERIES = {Trick.EYES, Trick.FACE, Trick.DEER, Trick.PEACE_ANIMALS, Trick.WATCH,
			Trick.MEMORY, Trick.FALSE_INVITE, Trick.SELF, Trick.SILENT_GUIDE, Trick.GIANT_STEPS, Trick.TREES_BLOCK, Trick.MASTER_SHADOW,
			Trick.WOUNDED, Trick.CALL, Trick.LANDMARK};

	static Map<Trick, Float> sceneWeights(ServerPlayer p, HiddenForests.Forest f, int zone, ForestMemory.Mem m, float pr, boolean retreat) {
		Map<Trick, Float> wt = new java.util.EnumMap<>(Trick.class);
		boolean onTrail = trailNear(p.serverLevel(), p.blockPosition(), 2) != null;
		boolean deep = zone >= HiddenForests.DEEP, mid = zone >= HiddenForests.MIDDLE;
		int pers = f.personality;
		wt.put(Trick.EYES, 2.5F);
		wt.put(Trick.WOUNDED, mid && m.favor < 30 ? 1.8F : .65F);
		if (!f.master) {
			wt.put(Trick.SIDE_SOUNDS, pers == HiddenForests.PRANKSTER ? 5F : 3F);
			wt.put(Trick.VANISH, onTrail ? 4F : 0F);
			wt.put(Trick.HUSH, pers == HiddenForests.SILENT_GUARD ? 3F : 1.2F);
			wt.put(Trick.ANIMALS, 1.6F);
			wt.put(Trick.CALL, zone == HiddenForests.EDGE ? 1.2F : 2F);
			wt.put(Trick.FOG, 1.5F);
			if (mid) {
				wt.put(Trick.FORK, onTrail ? 3.5F : 0F);
				wt.put(Trick.LANDMARK, 3F);
			}
			if (deep && !retreat) {
				wt.put(Trick.ROOTS, f.level >= 2 ? 2F : 0.8F);
				wt.put(Trick.WOLVES, f.level >= 2 || m.hostility > 40 ? (pers == HiddenForests.ANGRY_OLD ? 3F : 1.8F) : 0.4F);
			}
			if (p.getVehicle() instanceof AbstractHorse && mid)
				wt.put(Trick.HORSE, 4F);
		} else {
			// II: тиша, повільність, присутність
			wt.put(Trick.CREAK, 3F);
			wt.put(Trick.HUSH, 2F);
			wt.put(Trick.VANISH, onTrail ? 2.5F : 0F); // повільно, мохом
			wt.put(Trick.MASTER_VOICE, zone == HiddenForests.EDGE ? 0.25F : 0.8F); // II.7 — дуже рідко
			if (mid) {
				wt.put(Trick.FORK, onTrail ? 3.5F : 0F);
				wt.put(Trick.LANDMARK, 3F);
				wt.put(Trick.CALL, 1.5F); // II.12 — голоси загублених
				wt.put(Trick.FOG, 2F);
			}
			if (deep) {
				wt.put(Trick.VOICE_ALL, 1.5F); // II.25
				wt.put(Trick.WOLVES, permitted(p) ? 0F : 1F);
				wt.put(Trick.ROOTS, 1F);
			}
			if (p.getVehicle() instanceof AbstractHorse && mid)
				wt.put(Trick.HORSE, 3F);
		}
		if (f.master) {
			wt.put(Trick.MASTER_SHADOW, 1.6F);
			wt.put(Trick.WATCH, 2F);
			wt.put(Trick.PEACE_ANIMALS, .9F);
			wt.put(Trick.DEER, .55F);
			wt.put(Trick.SILENT_GUIDE, retreat ? 2F : .6F);
			if (ForestDuel.terms(p) == 2 || ForestDuel.terms(p) == 3 || ForestCouncil.trialsComplete(p))
				wt.merge(Trick.SILENT_GUIDE, 2.1F, Float::sum);
			if (mid) {
				wt.put(Trick.SELF, 1.2F);
				wt.put(Trick.MEMORY, 1F);
				wt.put(Trick.FALSE_INVITE, 1.2F);
				wt.put(Trick.LOST, .8F);
				wt.put(Trick.FACE, 1.4F);
			}
			if (deep) {
				wt.put(Trick.GIANT_STEPS, 1.5F);
				wt.put(Trick.TREES_BLOCK, retreat ? 0F : 1.6F);
				wt.put(Trick.MASTER_WALK, .7F);
			}
		} else {
			wt.put(Trick.PEEK, 2.8F);
			wt.put(Trick.SHADOW, 1.6F);
			wt.put(Trick.STARE, pers == HiddenForests.SILENT_GUARD ? 3.8F : 1.8F);
			wt.put(Trick.SCARE, pers == HiddenForests.PRANKSTER ? 3.3F : .9F);
			wt.put(Trick.TRAVELER, 1F);
			wt.put(Trick.WRONG_SOUNDS, 1.4F);
			wt.put(Trick.FOOTPRINTS, 1F);
			wt.put(Trick.FAMILIAR_VOICE, .8F);
			wt.put(Trick.HELPER, m.favor >= 40 ? 2F : 0F);
			wt.put(Trick.BELL, 1.1F);
			wt.put(Trick.THROWN, pers == HiddenForests.PRANKSTER ? 2.4F : .7F);
			wt.put(Trick.WREATH, onTrail ? (pers == HiddenForests.PRANKSTER ? 1.6F : .9F) : 0F);
			wt.put(Trick.LANTERN, p.serverLevel().isDay() ? 0F : 2F);
			if (mid) {
				wt.put(Trick.HOST, 1.35F);
				wt.put(Trick.BEAST, 1F);
				wt.put(Trick.LOST, 1.25F);
				wt.put(Trick.RIVALS, .9F);
				wt.put(Trick.FALSE_EXIT, 1.1F);
				wt.put(Trick.CHUMAK, .5F);
				wt.put(Trick.CAMPFIRE, 1.2F);
				wt.put(Trick.CARVED, pers == HiddenForests.ANGRY_OLD ? .6F : 1.1F);
			}
			if (deep && !retreat) {
				wt.put(Trick.CHASE, pr > .6F ? 2.2F : .5F);
				wt.put(Trick.BLOCK, pers == HiddenForests.ANGRY_OLD ? 3.5F : 1.5F);
				wt.put(Trick.LURE, 1.25F);
				wt.put(Trick.PUNISHED, .6F);
			}
		}
		if (f.master && ForestStory.questStep(p) >= 0 && ForestStory.questStep(p) < 99) {
			wt.merge(Trick.STARE, 3F, Float::sum);
			wt.merge(Trick.WATCH, 2F, Float::sum);
			if (zone < HiddenForests.HEART) wt.merge(Trick.HOST, 1.4F, Float::sum);
			for (Trick hostile : new Trick[]{Trick.SCARE, Trick.BLOCK, Trick.CHASE, Trick.TREES_BLOCK})
				wt.computeIfPresent(hostile, (t, weight) -> weight * .35F);
		}
		if (ForestStory.blessed(p) || questTrail(p, f)) wt.remove(Trick.WOLVES);
		if (!f.master) {
			Trick[] favorites = switch (f.character) {
				case TWISTED -> new Trick[]{Trick.PEEK, Trick.EYES, Trick.FAMILIAR_VOICE};
				case ROTTEN -> new Trick[]{Trick.LURE, Trick.FOOTPRINTS, Trick.WRONG_SOUNDS};
				case MOSSY -> new Trick[]{Trick.ANIMALS, Trick.ROOTS, Trick.WOUNDED};
				case FORGOTTEN -> new Trick[]{Trick.LANDMARK, Trick.FALSE_EXIT, Trick.FORK};
				case ANCIENT -> new Trick[]{Trick.HELPER, Trick.CREAK, Trick.HOST};
			};
			for (Trick favorite : favorites) wt.computeIfPresent(favorite, (t, weight) -> weight * 1.7F);
		}
		return wt;
	}

	private static void trick(ServerPlayer p, Walker w, HiddenForests.Forest f, int zone, ForestMemory.Mem m, float pr, boolean retreat) {
		RandomSource r = p.getRandom();
		Map<Trick, Float> wt = sceneWeights(p, f, zone, m, pr, retreat);
		// Prefer a visible discovery over repeatedly selecting background sounds.
		Trick[] discoveries = f.master ? MASTER_DISCOVERIES : LESSER_DISCOVERIES;
		boolean crowded = Apparitions.crowded(p.serverLevel(), p);
		if (!crowded) {
			int tried = 0;
			for (int i = 0; i < discoveries.length; i++) {
				Trick candidate = discoveries[Math.floorMod(w.discovery++, discoveries.length)];
				if (wt.getOrDefault(candidate, 0F) <= 0 || w.seen.contains(candidate)
						&& !(candidate == Trick.LANDMARK && w.landmarkAt != null && !w.landmarkRepeated)) continue;
				if (run(candidate, p, w, f, zone, m, pr)) {
					w.seen.add(candidate);
					m.flags |= ForestMemory.WARNED;
					return;
				}
				if (++tried == 3) break;
			}
		}
		if (crowded) return;
		float sum = 0;
		for (float v : wt.values())
			sum += v;
		if (sum <= 0)
			return;
		for (int attempt = 0; attempt < 3; attempt++) {
			float x = r.nextFloat() * sum;
			Trick pick = null;
			for (Map.Entry<Trick, Float> en : wt.entrySet()) {
				x -= en.getValue();
				if (x <= 0) {
					pick = en.getKey();
					break;
				}
			}
			if (pick != null && run(pick, p, w, f, zone, m, pr)) {
				w.seen.add(pick);
				if (!m.has(ForestMemory.WARNED))
					m.flags |= ForestMemory.WARNED;
				return;
			}
		}
	}

	static boolean run(Trick t, ServerPlayer p, Walker w, HiddenForests.Forest f, int zone, ForestMemory.Mem m, float pr) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		return switch (t) {
			case VANISH -> vanishBehind(p, f.master);
			case FORK -> fork(p, f);
			case PEEK -> Apparitions.peek(p, f);
			case SHADOW -> Apparitions.shadow(p, f, false);
			case STARE -> Apparitions.stare(p, f);
			case SCARE -> Apparitions.scare(p, f);
			case CHASE -> Apparitions.chase(p, f);
			case BLOCK -> Apparitions.block(p, f);
			case TRAVELER -> Apparitions.traveler(p, f);
			case BEAST -> Apparitions.beast(p, f);
			case HOST -> Apparitions.host(p, f);
			case HELPER -> Apparitions.helper(p, f);
			case LOST -> Apparitions.lost(p, f);
			case RIVALS -> Apparitions.rivals(p, f);
			case FAMILIAR_VOICE -> Apparitions.familiarVoice(p);
			case FOOTPRINTS -> Apparitions.footprints(p);
			case WRONG_SOUNDS -> Apparitions.wrongSounds(p, f);
			case FALSE_EXIT -> {
				boolean success = Apparitions.falseExit(p, f);
				if (success) w.mapUntil = level.getGameTime() + 360;
				yield success;
			}
			case LURE -> Apparitions.lure(p, f);
			case CHUMAK -> Apparitions.chumak(p, f);
			case PUNISHED -> Apparitions.punished(p, f);
			case SELF -> Apparitions.self(p);
			case MEMORY -> Apparitions.memory(p, f);
			case WATCH -> Apparitions.watch(p, f);
			case FALSE_INVITE -> Apparitions.falseInvite(p, f);
			case SILENT_GUIDE -> Apparitions.silentGuide(p, f, true);
			case GIANT_STEPS -> Apparitions.giantSteps(p);
			case PEACE_ANIMALS -> Apparitions.peaceAnimals(p);
			case FACE -> Apparitions.face(p);
			case TREES_BLOCK -> Apparitions.treesBlock(p);
			case MASTER_SHADOW -> Apparitions.shadow(p, f, true);
			case MASTER_WALK -> Apparitions.masterWalk(p);
			case DEER -> Apparitions.deer(p, f);
			case EYES -> Apparitions.eyes(level, p, 2);
			case WOUNDED -> Apparitions.wounded(p);
			case CAMPFIRE -> ForestOmens.campfire(p, f);
			case CARVED -> ForestOmens.carved(p, f);
			case LANTERN -> ForestOmens.lantern(p, f);
			case BELL -> ForestOmens.bell(p, f);
			case THROWN -> ForestOmens.thrown(p, f);
			case WREATH -> ForestOmens.wreath(p, f);
			case LANDMARK -> landmark(p, w, f);
			case SIDE_SOUNDS -> {
				w.soundChain = 2 + r.nextInt(3);
				w.soundKind = r.nextInt(3);
				w.soundDir = sideDir(p, r);
				yield true;
			}
			case HUSH -> {
				hush(p, 120);
				play(level, p.position(), ForestContent.hush, 0.5F, 1F);
				schedule(p, 60 + r.nextInt(40), () -> play(level, around(p, r, 26, 34), f.master ? ForestContent.creak : ForestContent.steps, 1.2F, 0.85F + r.nextFloat() * 0.15F));
				yield true;
			}
			case CALL -> {
				Vec3 at = around(p, r, 11, 19);
				if (f.master || p.getRandom().nextBoolean())
					at = p.position().add(awayFromTrail(p, r).subtract(p.position()).scale(.55));
				play(level, at, ForestContent.call, 2F, 0.9F + r.nextFloat() * 0.2F);
				mapVoiceClue(p);
				yield true;
			}
			case FOG -> {
				w.illusionSpike = 0.85F + r.nextFloat() * 0.15F;
				w.spikeUntil = level.getGameTime() + 160 + r.nextInt(240);
				play(level, p.position().add(0, 1, 0), ForestContent.rustle, 0.4F, 0.6F);
				yield true;
			}
			case ANIMALS -> scaredAnimal(p, r);
			case ROOTS -> {
				Apparitions.treesBlock(p);
				BlockPos trunk = Apparitions.trunkNear(level, p, 2, 7);
				ForestRoots.grip(p, 70 + r.nextInt(40), f.level >= 2 ? 1 : 0, trunk == null ? null : Vec3.atBottomCenterOf(trunk));
				if (trunk != null && ForestRoots.lashesNear(level, p.position(), 10) < 2) {
					BlockPos g = surface(level, trunk.getX() + r.nextInt(3) - 1, trunk.getZ() + r.nextInt(3) - 1);
					if (g != null) ForestRoots.lash(level, g, f.level, 220);
				}
				play(level, p.position(), ForestContent.rustle, 0.9F, 0.7F);
				yield true;
			}
			case WOLVES -> wolves(p, w, f);
			case HORSE -> horse(p, m);
			case MASTER_VOICE -> {
				play(level, around(p, r, 24, 40), ForestContent.masterVoice, 2.2F, 1F);
				yield true;
			}
			case VOICE_ALL -> {
				for (int i = 0; i < 4; i++) {
					double a = i * Math.PI / 2 + r.nextDouble() * 0.4;
					play(level, p.position().add(Math.cos(a) * 14, 2, Math.sin(a) * 14), ForestContent.masterVoice, 1.3F, 1F);
				}
				w.illusionSpike = 1F;
				w.spikeUntil = level.getGameTime() + 160;
				yield true;
			}
			case CREAK -> {
				play(level, around(p, r, 8, 20), ForestContent.creak, 1.0F, 0.8F + r.nextFloat() * 0.3F);
				yield true;
			}
		};
	}

	// ================================================================ звуки

	static void play(ServerLevel level, Vec3 at, SoundEvent e, float vol, float pitch) {
		level.playSound(null, at.x, at.y, at.z, e, SoundSource.AMBIENT, vol, pitch);
	}

	static Vec3 around(Player p, RandomSource r, double min, double max) {
		double a = r.nextDouble() * Math.PI * 2, d = min + r.nextDouble() * (max - min);
		return p.position().add(Math.cos(a) * d, 1.5, Math.sin(a) * d);
	}

	static Vec3 sideDir(Player p, RandomSource r) {
		Vec3 look = horizontalLook(p);
		double a = (r.nextBoolean() ? 1 : -1) * (Math.PI / 2 + (r.nextDouble() - 0.5) * 0.8) + (r.nextInt(4) == 0 ? Math.PI / 2 : 0);
		return new Vec3(look.x * Math.cos(a) - look.z * Math.sin(a), 0, look.x * Math.sin(a) + look.z * Math.cos(a));
	}

	/** I.3: свист ліворуч, регіт праворуч, тріск позаду — і звуки йдуть разом із гравцем. */
	private static void tickSoundChain(ServerPlayer p, Walker w, HiddenForests.Forest f) {
		if (w.soundChain <= 0 || p.tickCount % 25 != 0)
			return;
		RandomSource r = p.getRandom();
		w.soundChain--;
		Vec3 dir = w.soundDir;
		if (r.nextInt(3) == 0)
			dir = new Vec3(-dir.x, 0, -dir.z); // перекинулось на другий бік
		Vec3 at = p.position().add(dir.scale(10 + r.nextDouble() * 8)).add(0, 1.4, 0);
		SoundEvent e = switch ((w.soundKind + w.soundChain) % 4) {
			case 0 -> ForestContent.whistle;
			case 1 -> f.personality == HiddenForests.SILENT_GUARD ? ForestContent.twig : ForestContent.laugh;
			case 2 -> ForestContent.twig;
			default -> ForestContent.rustle;
		};
		play(p.serverLevel(), at, e, 1.1F, 0.9F + r.nextFloat() * 0.2F);
	}

	private static final List<Object[]> SCHEDULE = new ArrayList<>();

	static void schedule(ServerPlayer p, int ticks, Runnable r) {
		SCHEDULE.add(new Object[]{p.serverLevel().getGameTime() + ticks, r});
	}

	@SubscribeEvent
	public static void serverTick(TickEvent.ServerTickEvent e) {
		if (e.phase != TickEvent.Phase.END)
			return;
		ServerLevel ow = e.getServer().getLevel(Level.OVERWORLD);
		if (ow == null)
			return;
		long now = ow.getGameTime();
		ForestDuel.tick(ow);
		Apparitions.serverTick(ow);
		for (Iterator<Object[]> it = SCHEDULE.iterator(); it.hasNext(); ) {
			Object[] s = it.next();
			if ((long) s[0] <= now) {
				it.remove();
				((Runnable) s[1]).run();
				break; // список міг змінитися
			}
		}
		if (now % 40 == 0)
			ForestEdits.tick(ow, false);
		if (now % 20 == 0)
			tickGifts(ow);
	}

	@SubscribeEvent
	public static void stopping(ServerStoppingEvent e) {
		ServerLevel ow = e.getServer().getLevel(Level.OVERWORLD);
		if (ow != null) {
			ForestDuel.finish(ow);
			ForestEdits.tick(ow, true);
		}
		WALKERS.clear();
		Apparitions.clear();
		SCHEDULE.clear();
		GIFTS.clear();
	}

	// ================================================================ стежки

	static Vec3 horizontalLook(Player p) {
		Vec3 l = p.getLookAngle();
		Vec3 h = new Vec3(l.x, 0, l.z);
		return h.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : h.normalize();
	}

	/** Чи не бачить гравець цієї точки: позаду, збоку за краєм зору або в густому тумані. */
	static boolean unseen(Player p, BlockPos b, double fogFar) {
		Vec3 d = Vec3.atCenterOf(b).subtract(p.getEyePosition());
		double dist = d.length();
		if (dist > fogFar)
			return true;
		if (dist < 5)
			return false;
		Vec3 h = new Vec3(d.x, 0, d.z).normalize();
		return h.dot(horizontalLook(p)) < 0.05;
	}

	static boolean nearPlace(HiddenForests.Forest f, int kind, Player p, double radius) {
		int[] at = f.trails().place(kind);
		return at != null && Math.hypot(p.getX() - at[0], p.getZ() - at[1]) < radius;
	}

	static double fogFor(Player p) {
		var f = forestAt(p.level(), p.blockPosition());
		return f == null ? 200 : fogFar(WALKERS.get(p.getUUID()), f);
	}

	static void hush(ServerPlayer p, int ticks) {
		var walker = WALKERS.computeIfAbsent(p.getUUID(), key -> new Walker());
		walker.hushUntil = Math.max(walker.hushUntil, p.level().getGameTime() + ticks);
	}

	static void clearSpike(ServerPlayer p, float clear, int ticks) {
		var w = WALKERS.computeIfAbsent(p.getUUID(), id -> new Walker());
		w.clearUntil = p.serverLevel().getGameTime() + ticks;
		w.clearSpike = clear;
	}

	static Walker walker(ServerPlayer player) {
		return WALKERS.get(player.getUUID());
	}

	static boolean mapWavers(ServerPlayer p) {
		var w = WALKERS.get(p.getUUID());
		return w != null && w.mapUntil > p.serverLevel().getGameTime();
	}

	static boolean fork(ServerPlayer p, HiddenForests.Forest f) {
		boolean worked = fakeFork(p, f);
		if (worked) WALKERS.computeIfAbsent(p.getUUID(), id -> new Walker()).mapUntil = p.serverLevel().getGameTime() + 400;
		return worked;
	}

	static double fogFar(Walker w, HiddenForests.Forest f) {
		return Mth.lerp(w == null ? 0F : w.illusion, f.master ? 25 : 35, 11);
	}

	/** Блок стежки поряд або null. */
	static BlockPos trailNear(ServerLevel level, BlockPos c, int r) {
		for (int dx = -r; dx <= r; dx++)
			for (int dz = -r; dz <= r; dz++) {
				BlockPos q = surface(level, c.getX() + dx, c.getZ() + dz);
				if (level.getBlockState(q).is(Blocks.DIRT_PATH))
					return q;
			}
		return null;
	}

	static BlockPos surface(ServerLevel level, int x, int z) {
		return new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
	}

	/** I.1 / II.2: стежка позаду заростає — травою або, в головному лісі, мохом. */
	private static boolean vanishBehind(ServerPlayer p, boolean moss) {
		ServerLevel level = p.serverLevel();
		Vec3 back = horizontalLook(p).reverse();
		int done = 0;
		int limit = moss ? 10 : 24;
		BlockPos c = p.blockPosition();
		for (int ring = 6; ring <= 20 && done < limit; ring++)
			for (int i = 0; i < ring * 6 && done < limit; i++) {
				double a = i * Math.PI * 2 / (ring * 6);
				int x = c.getX() + (int) Math.round(Math.cos(a) * ring), z = c.getZ() + (int) Math.round(Math.sin(a) * ring);
				Vec3 d = new Vec3(x - p.getX(), 0, z - p.getZ()).normalize();
				if (d.dot(back) < 0.55)
					continue;
				BlockPos q = surface(level, x, z);
				if (!level.getBlockState(q).is(Blocks.DIRT_PATH) || !unseen(p, q, 999))
					continue;
				BlockState to = moss ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState();
				if (ForestEdits.set(level, q, to, 2400 + p.getRandom().nextInt(2400))) {
					done++;
					BlockPos up = q.above();
					if (level.getBlockState(up).isAir() && p.getRandom().nextInt(moss ? 2 : 3) == 0)
						ForestEdits.set(level, up, moss ? Blocks.MOSS_CARPET.defaultBlockState() : Blocks.GRASS.defaultBlockState(), 2400);
				}
			}
		return done > 3;
	}

	/** I.11 / I.13 / II.10: позаду на стежці з'являється хибне відгалуження, а справжній прохід ховається. */
	private static boolean fakeFork(ServerPlayer p, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		Vec3 back = horizontalLook(p).reverse();
		BlockPos c = p.blockPosition();
		BlockPos start = null;
		for (int k = 0; k < 30 && start == null; k++) {
			double a = Math.atan2(back.z, back.x) + (r.nextDouble() - 0.5) * 1.2;
			double d = 10 + r.nextDouble() * 10;
			BlockPos q = surface(level, c.getX() + (int) (Math.cos(a) * d), c.getZ() + (int) (Math.sin(a) * d));
			if (level.getBlockState(q).is(Blocks.DIRT_PATH) && unseen(p, q, 999))
				start = q;
		}
		if (start == null)
			return false;
		// напрямок хибної стежки — убік від справжньої, із вигином, що повертає назад (замкнене коло)
		double a0 = Math.atan2(back.z, back.x) + (r.nextBoolean() ? 1 : -1) * (0.9 + r.nextDouble() * 0.6);
		double bend = (r.nextBoolean() ? 1 : -1) * (0.05 + r.nextDouble() * 0.05);
		double x = start.getX() + 0.5, z = start.getZ() + 0.5, a = a0;
		int len = 16 + r.nextInt(14), placed = 0;
		for (int i = 0; i < len; i++) {
			a += bend;
			x += Math.cos(a);
			z += Math.sin(a);
			for (int wdx = 0; wdx <= 1; wdx++) {
				BlockPos q = surface(level, (int) Math.floor(x) + wdx * (Math.abs(Math.sin(a)) > 0.7 ? 1 : 0), (int) Math.floor(z) + wdx * (Math.abs(Math.sin(a)) > 0.7 ? 0 : 1));
				BlockState s = level.getBlockState(q);
				if (!ForestFeatures.soil(s) || !unseen(p, q, fogFar(WALKERS.get(p.getUUID()), f)))
					continue;
				BlockState above = level.getBlockState(q.above());
				if (!above.isAir() && !above.canBeReplaced())
					continue;
				if (!above.isAir())
					ForestEdits.set(level, q.above(), Blocks.AIR.defaultBlockState(), 3600);
				if (ForestEdits.set(level, q, Blocks.DIRT_PATH.defaultBlockState(), 3600))
					placed++;
			}
		}
		// сховати кілька блоків справжньої стежки за розвилкою
		vanishAround(level, p, start, 4, f.master);
		return placed > 6;
	}

	private static void vanishAround(ServerLevel level, ServerPlayer p, BlockPos at, int r, boolean moss) {
		for (int dx = -r; dx <= r; dx++)
			for (int dz = -r; dz <= r; dz++) {
				if (dx * dx + dz * dz > r * r || (dx == 0 && dz == 0))
					continue;
				BlockPos q = surface(level, at.getX() + dx, at.getZ() + dz);
				if (level.getBlockState(q).is(Blocks.DIRT_PATH) && !ForestEdits.edited(q) && unseen(p, q, 999) && p.getRandom().nextInt(3) > 0)
					ForestEdits.set(level, q, moss ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.GRASS_BLOCK.defaultBlockState(), 3600);
			}
	}

	// ================================================================ орієнтири

	/**
	 * I.12 / I.18 / II.15: орієнтир-«якір». Спершу ліс ставить примітний орієнтир біля гравця,
	 * а згодом — такий самий попереду в тумані. Гравцеві здається, що він ходить колом.
	 */
	private static boolean landmark(ServerPlayer p, Walker w, HiddenForests.Forest f) {
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		boolean first = w.landmark < 0 || w.landmarkAt == null || !w.landmarkAt.closerThan(p.blockPosition(), 300);
		Vec3 look = horizontalLook(p);
		BlockPos at = null;
		double fog = fogFar(w, f);
		for (int k = 0; k < 24 && at == null; k++) {
			double a, d;
			if (first) { // збоку, поза поглядом, близько до стежки
				a = Math.atan2(look.z, look.x) + (r.nextBoolean() ? 1 : -1) * (1.6 + r.nextDouble() * 0.6);
				d = 6 + r.nextDouble() * 5;
			} else { // попереду, за межею туману
				a = Math.atan2(look.z, look.x) + (r.nextDouble() - 0.5) * 0.5;
				d = fog + 3 + r.nextDouble() * 6;
			}
			BlockPos q = surface(level, p.getBlockX() + (int) (Math.cos(a) * d), p.getBlockZ() + (int) (Math.sin(a) * d)).above();
			if (unseen(p, q, fog) && ForestFeatures.soil(level.getBlockState(q.below())) && fits(level, q))
				at = q;
		}
		if (at == null)
			return false;
		int kind = first ? r.nextInt(f.master ? 4 : 5) : w.landmark;
		if (kind == 4 && !first) {
			Vec3 side = new Vec3(-look.z, 0, look.x);
			for (int along = 4; along <= 9; along++)
				for (int row : new int[]{-2, 2}) {
					Vec3 pos = Vec3.atCenterOf(at).subtract(look.scale(along)).add(side.scale(row));
					BlockPos edge = surface(level, Mth.floor(pos.x), Mth.floor(pos.z)).above();
					if (unseen(p, edge, fog) && ForestFeatures.soft(level.getBlockState(edge))) {
						ForestEdits.set(level, edge, Blocks.MANGROVE_ROOTS.defaultBlockState(), 2600);
						if (level.getBlockState(edge.above()).isAir() && (along + row) % 3 == 0)
							ForestEdits.set(level, edge.above(), Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(), 2600);
					}
				}
		}
		// у головному лісі орієнтир щоразу трохи інший (II.15)
		boolean variant = f.master && !first;
		build(level, at, kind, variant, r);
		if (first) {
			w.landmark = kind;
			w.landmarkAt = at;
		} else {
			w.landmarkRepeated = true;
		}
		return true;
	}

	private static boolean fits(ServerLevel level, BlockPos q) {
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++) {
				BlockState s = level.getBlockState(q.offset(dx, 0, dz));
				if (!s.isAir() && !s.canBeReplaced())
					return false;
			}
		return true;
	}

	private static void build(ServerLevel level, BlockPos at, int kind, boolean variant, RandomSource r) {
		int hold = 6000;
		switch (kind) {
			case 0 -> { // мохнатий пень із червоним грибом
				ForestEdits.set(level, at, Blocks.OAK_LOG.defaultBlockState(), hold);
				ForestEdits.set(level, at.above(), variant ? Blocks.BROWN_MUSHROOM.defaultBlockState() : Blocks.RED_MUSHROOM.defaultBlockState(), hold);
			}
			case 1 -> { // замшілий камінь
				ForestEdits.set(level, at, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), hold);
				ForestEdits.set(level, at.east(), Blocks.COBBLESTONE.defaultBlockState(), hold);
				ForestEdits.set(level, at.above(), variant ? Blocks.MOSS_CARPET.defaultBlockState() : Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState(), hold);
			}
			case 2 -> { // повалена береза
				for (int i = 0; i < 4; i++) {
					BlockPos q = at.east(i);
					BlockState s = level.getBlockState(q);
					if (s.isAir() || s.canBeReplaced())
						ForestEdits.set(level, q, Blocks.BIRCH_LOG.defaultBlockState().setValue(BlockStateProperties.AXIS, net.minecraft.core.Direction.Axis.X), hold);
				}
				ForestEdits.set(level, at.east(1).above(), variant ? Blocks.RED_MUSHROOM.defaultBlockState() : Blocks.MOSS_CARPET.defaultBlockState(), hold);
			}
			case 4 -> {
				ForestEdits.set(level, at, Blocks.OAK_LOG.defaultBlockState(), hold);
				ForestEdits.set(level, at.above(), Blocks.MOSS_CARPET.defaultBlockState(), hold);
				for (int dx = -4; dx <= 4; dx++)
					for (int dz = -4; dz <= 4; dz++) {
						int d2 = dx * dx + dz * dz;
						if (d2 == 0 || d2 > 20) continue;
						BlockPos ground = surface(level, at.getX() + dx, at.getZ() + dz);
						BlockPos top = ground.above();
						if (!ForestFeatures.soil(level.getBlockState(ground)) || !ForestFeatures.soft(level.getBlockState(top))) continue;
						var plants = d2 < 8 ? Blocks.MOSS_CARPET : (dx + dz) % 3 == 0 ? Blocks.OXEYE_DAISY : Blocks.AZURE_BLUET;
						ForestEdits.set(level, top, plants.defaultBlockState(), hold);
					}
			}
			default -> { // стовпчик із черепом-попередженням
				ForestEdits.set(level, at, Blocks.SPRUCE_FENCE.defaultBlockState(), hold);
				ForestEdits.set(level, at.above(), variant ? Blocks.CARVED_PUMPKIN.defaultBlockState() : Blocks.SKELETON_SKULL.defaultBlockState(), hold);
			}
		}
	}

	// ================================================================ звірі

	/** I.6: заєць чи лис вибігає з хащів, ніби від когось тікає; інколи завмирає й дивиться. */
	private static boolean scaredAnimal(ServerPlayer p, RandomSource r) {
		ServerLevel level = p.serverLevel();
		Vec3 side = sideDir(p, r);
		Vec3 crossing = p.position().add(horizontalLook(p).scale(7));
		Vec3 from = crossing.add(side.scale(6));
		BlockPos at = Apparitions.ground(level, from.x, from.z);
		if (at == null)
			return false;
		EntityType<? extends PathfinderMob> type = r.nextInt(3) == 0 ? EntityType.FOX : EntityType.RABBIT;
		PathfinderMob a = type.create(level);
		if (a == null)
			return false;
		a.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360, 0);
		a.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
		level.addFreshEntity(a);
		Vec3 to = crossing.add(side.scale(-13));
		if (r.nextInt(3) == 0) {
			a.getLookControl().setLookAt(p, 30, 30);
			schedule(p, 50, () -> a.getNavigation().moveTo(to.x, to.y, to.z, 2.2));
		} else
			a.getNavigation().moveTo(to.x, to.y, to.z, 2.2);
		play(level, from.add(0, 1, 0), ForestContent.rustle, 1F, 1.1F);
		return true;
	}

	/** I.26: вовки перекривають стежку, гарчать, але не нападають, доки гравець не підійде впритул. */
	private static boolean wolves(ServerPlayer p, Walker w, HiddenForests.Forest f) {
		if (!w.wolves.isEmpty())
			return false;
		ServerLevel level = p.serverLevel();
		RandomSource r = p.getRandom();
		Vec3 look = horizontalLook(p);
		BlockPos crossing = Apparitions.aheadInFog(level, p, true);
		if (crossing == null) return false;
		Vec3 center = Vec3.atBottomCenterOf(crossing);
		int n = 2 + r.nextInt(2);
		for (int i = 0; i < n; i++) {
			Vec3 at = center.add(-look.z * (i - (n - 1) / 2.0) * 1.5, 0, look.x * (i - (n - 1) / 2.0) * 1.5);
			BlockPos b = Apparitions.ground(level, at.x, at.z);
			if (b == null)
				continue;
			Wolf wolf = EntityType.WOLF.create(level);
			if (wolf == null)
				continue;
			wolf.moveTo(b.getX() + 0.5, b.getY(), b.getZ() + 0.5, 0, 0);
			wolf.addTag("mythology_olenchik_forest_guard");
			wolf.setPersistenceRequired();
			level.addFreshEntity(wolf);
			w.wolves.add(wolf);
		}
		w.wolvesUntil = level.getGameTime() + 900;
		if (!w.wolves.isEmpty()) play(level, center, ForestContent.growl, 1.5F, .7F);
		return !w.wolves.isEmpty();
	}

	static boolean questTrail(ServerPlayer p, HiddenForests.Forest f) {
		int step = ForestStory.questStep(p);
		if (step < 0 || step >= 99) return false;
		var path = new HiddenForests.Trails.Seg[1];
		return f.trails().distance(p.getX(), p.getZ(), path) < 3 && path[0] != null && path[0].real();
	}

	static void mapVoiceClue(ServerPlayer p) {
		int step = ForestStory.questStep(p);
		if (step >= 0 && step < 99 && p.getInventory().contains(new ItemStack(ForestItems.forestMap)))
			p.displayClientMessage(Component.translatable("forest.mythology_olenchik.map.voice"), true);
	}
	
	private static void tickWolves(ServerPlayer p, Walker w, boolean retreat) {
		if (w.wolves.isEmpty())
			return;
		ServerLevel level = p.serverLevel();
		long now = level.getGameTime();
		boolean done = now > w.wolvesUntil || retreat;
		for (Iterator<Wolf> it = w.wolves.iterator(); it.hasNext(); ) {
			Wolf wolf = it.next();
			if (!wolf.isAlive()) {
				it.remove();
				continue;
			}
			double d = wolf.distanceTo(p);
			if (retreat && wolf.getTarget() == p) {
				wolf.setTarget(null);
				wolf.stopBeingAngry();
			}
			if (done && wolf.getTarget() == null) {
				// розходяться в хащі; зникають лише тоді, коли гравець не бачить
				Vec3 away = wolf.position().add(wolf.position().subtract(p.position()).normalize().scale(12));
				wolf.getNavigation().moveTo(away.x, away.y, away.z, 1.1);
				if (d > 26 || unseen(p, wolf.blockPosition(), 999)) {
					wolf.discard();
					it.remove();
				}
				continue;
			}
			if (wolf.getTarget() != null)
				continue;
			wolf.getNavigation().stop();
			wolf.getLookControl().setLookAt(p, 30, 30);
			if (p.tickCount % 40 == 0 && p.getRandom().nextInt(2) == 0)
				play(level, wolf.position().add(0, 0.6, 0), ForestContent.growl, 0.9F, 0.9F + p.getRandom().nextFloat() * 0.2F);
			if (d < 4.5 && !p.isCreative()) {
				wolf.setTarget(p);
				wolf.setRemainingPersistentAngerTime(400);
			}
		}
	}

	/** I.28: кінь фиркає, стає дибки, спиняється; у ворожому лісі може скинути вершника. */
	private static boolean horse(ServerPlayer p, ForestMemory.Mem m) {
		if (!(p.getVehicle() instanceof AbstractHorse h))
			return false;
		h.makeMad();
		h.setDeltaMovement(Vec3.ZERO);
		h.playSound(SoundEvents.HORSE_ANGRY, 1F, 0.9F);
		p.displayClientMessage(Component.literal("Кінь лякається чогось у хащах — заспокой його або спішся."), true);
		if (m.hostility > 50 && p.getRandom().nextInt(3) == 0)
			h.ejectPassengers();
		return true;
	}

	// ================================================================ стежка до хащі

	/** Точка в хащі, подалі від стежок (звідти лунає голос, що кличе зі стежки). */
	private static Vec3 awayFromTrail(ServerPlayer p, RandomSource r) {
		HiddenForests.Forest f = forestAt(p.level(), p.blockPosition());
		Vec3 best = around(p, r, 24, 36);
		if (f == null)
			return best;
		double bd = -1;
		for (int i = 0; i < 6; i++) {
			Vec3 c = around(p, r, 24, 36);
			double d = f.trails().distance(c.x, c.z, null);
			if (d > bd) {
				bd = d;
				best = c;
			}
		}
		return best;
	}

	// ================================================================ поведінка гравця (I.9, IV)

	@SubscribeEvent
	public static void blockBroken(BlockEvent.BreakEvent e) {
		if (!(e.getLevel() instanceof ServerLevel level) || !(e.getPlayer() instanceof ServerPlayer p) || !e.getState().is(BlockTags.LOGS))
			return;
		HiddenForests.Forest f = forestAt(level, e.getPos());
		ForestStory.onLog(p, f);
		if (f == null)
			return;
		ForestLogging.cut(p, f, e.getPos(), e.getState());
		var walker = WALKERS.get(p.getUUID());
		if (walker != null) walker.lastForestCut = level.getGameTime();
		ForestMemory mem = ForestMemory.get(p.server);
		ForestMemory.Mem m = mem.of(p.getUUID(), f.key);
		m.logs++;
		mem.hostility(p.getUUID(), f.key, f.master ? 4F : 3F);
		RandomSource r = p.getRandom();
		if (m.logs % 4 == 0)
			play(level, around(p, r, 12, 20), f.master ? ForestContent.creak : ForestContent.growl, 1.2F, 0.8F);
		if (m.logs == 6)
			p.displayClientMessage(Component.literal(f.master ? "Ліс завмер. Хтось запам'ятав кожен удар сокири." : "У хащах невдоволено зашелестіло."), true);
	}

	@SubscribeEvent
	public static void death(LivingDeathEvent e) {
		LivingEntity dead = e.getEntity();
		if (!(e.getSource().getEntity() instanceof ServerPlayer p) || !(dead.level() instanceof ServerLevel level))
			return;
		HiddenForests.Forest f = forestAt(level, dead.blockPosition());
		if (f == null)
			return;
		ForestMemory mem = ForestMemory.get(p.server);
		if (dead instanceof Animal) {
			mem.of(p.getUUID(), f.key).kills++;
			mem.hostility(p.getUUID(), f.key, dead instanceof Wolf ? 10F : 6F);
			play(level, around(p, p.getRandom(), 14, 22), ForestContent.laugh, 0.9F, 0.7F);
		}
	}

	/** I.36: нагодувати пораненого звіра — лісовик бачить і стає прихильнішим. */
	@SubscribeEvent
	public static void feed(PlayerInteractEvent.EntityInteract e) {
		if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getTarget() instanceof Animal a) || !(p.level() instanceof ServerLevel level))
			return;
		HiddenForests.Forest f = forestAt(level, a.blockPosition());
		if (f == null || a.getHealth() >= a.getMaxHealth() || !a.isFood(e.getItemStack()))
			return;
		ForestMemory mem = ForestMemory.get(p.server);
		ForestMemory.Mem m = mem.of(p.getUUID(), f.key);
		if (!p.getAbilities().instabuild) e.getItemStack().shrink(1);
		boolean treated = a.removeTag("mythology_olenchik_wounded");
		a.heal(treated ? a.getMaxHealth() : 4);
		if (treated) a.setNoAi(false);
		level.sendParticles(ParticleTypes.HEART, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 5, .22, .2, .22, .02);
		e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
		e.setCanceled(true);
		if (!m.has(ForestMemory.HELPED_ANIMAL)) {
			m.flags |= ForestMemory.HELPED_ANIMAL;
			mem.favor(p.getUUID(), f.key, 15);
			m.calmUntil = level.getGameTime() + 2400; // перестає переслідувати
			schedule(p, 30, () -> play(level, around(p, p.getRandom(), 10, 16), ForestContent.whistle, 0.7F, 1.2F));
			p.displayClientMessage(Component.literal("Десь поруч тихо, схвально свиснули."), true);
		} else
			mem.favor(p.getUUID(), f.key, 3);
	}

	// ================================================================ дари (I.21)

	@SubscribeEvent
	public static void stumpOffering(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
		if (!(event.getEntity() instanceof ServerPlayer player)) return;
		ServerLevel level = player.serverLevel();
		BlockPos pos = event.getPos();
		HiddenForests.Forest forest = forestAt(level, pos);
		if (forest == null && HiddenForests.get() != null && level.dimension() == Level.OVERWORLD)
			forest = HiddenForests.get().nearest(pos.getX(), pos.getZ(), 425, true);
		ItemStack hand = event.getItemStack();
		if (forest == null || !isOffering(hand) || !level.getBlockState(pos).is(Blocks.OAK_LOG)) return;
		boolean stump = forest.trails().places.stream().anyMatch(place -> place[2] == HiddenForests.Trails.P_ENTRANCE
				&& place[0] + 2 == pos.getX() && place[1] == pos.getZ());
		if (!stump || !ForestFeatures.soft(level.getBlockState(pos.above()))) return;
		if (GIFTS.stream().anyMatch(gift -> gift.item().isAlive() && gift.item().blockPosition().equals(pos.above()))) return;
		ItemEntity offering = new ItemEntity(level, pos.getX() + .5, pos.getY() + 1.03, pos.getZ() + .5, hand.copyWithCount(1));
		offering.setDeltaMovement(Vec3.ZERO);
		offering.setPickUpDelay(25);
		if (!level.addFreshEntity(offering)) return;
		if (!player.getAbilities().instabuild) hand.shrink(1);
		GIFTS.add(new Gift(offering, player.getUUID(), forest.key, level.getGameTime()));
		event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
		event.setCanceled(true);
	}

	private static boolean isOffering(ItemStack stack) {
		return stack.isEdible() || stack.is(net.minecraft.world.item.Items.HONEY_BOTTLE)
				|| stack.is(net.minecraft.world.item.Items.EGG) || stack.is(net.minecraft.world.item.Items.WHEAT);
	}

	@SubscribeEvent
	public static void removeOldScenes(net.minecraftforge.event.entity.EntityJoinLevelEvent event) {
		if (!event.getLevel().isClientSide && event.loadedFromDisk()
				&& (event.getEntity().getTags().contains("mythology_olenchik_forest_scene")
				|| event.getEntity().getTags().contains("mythology_olenchik_forest_guard")))
			event.setCanceled(true);
	}

	@SubscribeEvent
	public static void toss(ItemTossEvent e) {
		if (!(e.getPlayer() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level))
			return;
		HiddenForests.Forest f = forestAt(level, p.blockPosition());
		if (f == null)
			return;
		ItemStack st = e.getEntity().getItem();
		if (isOffering(st))
			GIFTS.add(new Gift(e.getEntity(), p.getUUID(), f.key, level.getGameTime()));
	}

	private static void tickGifts(ServerLevel level) {
		long now = level.getGameTime();
		for (Iterator<Gift> it = GIFTS.iterator(); it.hasNext(); ) {
			Gift g = it.next();
			ItemEntity ie = g.item();
			if (!ie.isAlive()) {
				it.remove();
				continue;
			}
			if (now - g.at() < 140 || !ie.onGround())
				continue;
			Player owner = level.getPlayerByUUID(g.player());
			// лісовик забирає дар, коли ніхто не дивиться
			if (level.players().stream().anyMatch(viewer -> !viewer.isSpectator() && viewer.distanceTo(ie) < 24
					&& !unseen(viewer, ie.blockPosition(), 999)))
				continue;
			it.remove();
			ForestMemory mem = ForestMemory.get(level.getServer());
			ForestMemory.Mem m = mem.of(g.player(), g.forest());
			int count = ie.getItem().getCount();
			boolean accepted = level.random.nextFloat() < 0.75F - m.hostility / 200F;
			level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, ie.getX(), ie.getY() + 0.3, ie.getZ(), 12, 0.3, 0.3, 0.3, 0.01);
			ie.discard();
			if (accepted) {
				m.gifts++;
				m.flags |= ForestMemory.GIFTED;
				mem.favor(g.player(), g.forest(), Math.min(14, 4 + count));
				m.calmUntil = Math.max(m.calmUntil, now + 1200 + count * 120L);
				play(level, ie.position(), ForestContent.laugh, 0.5F, 1.3F);
				if (owner != null)
					owner.displayClientMessage(Component.literal("Дар зник. Ліс ненадовго притих."), true);
			} else {
				play(level, ie.position(), ForestContent.rustle, 0.8F, 0.7F);
				if (owner != null)
					owner.displayClientMessage(Component.literal("Дар зник… але ліс не притих."), true);
			}
		}
	}

	/** Для налагодження: що ліс думає про гравця. */
	public static String describe(ServerPlayer p) {
		HiddenForests.Forest f = forestAt(p.level(), p.blockPosition());
		if (f == null)
			return "не в прихованому лісі";
		ForestMemory.Mem m = ForestMemory.get(p.server).of(p.getUUID(), f.key);
		return (f.master ? "Пуща Господаря" : "прихований ліс рівня " + f.level) + ", " + f.zoneName(f.zone(p.getX(), p.getZ())) + ", ворожість " + (int) m.hostility + ", прихильність " + (int) m.favor;
	}

	static Entity unused;
}
