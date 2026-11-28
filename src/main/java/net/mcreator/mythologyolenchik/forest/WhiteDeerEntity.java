package net.mcreator.mythologyolenchik.forest;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Олень. Дві різні істоти в одному класі: <b>білий олень</b> лісовика (провідник, сюжет — {@link #guide}) і
 * <b>звичайний лісовий олень</b> ({@link #wild()}): самці з рогами, самиці, оленята з плямами.
 * <p>
 * Звичайний олень (ТЗ VII.1) живе станами: пасеться й переходить між кормовими місцинами, ходить на водопій, лягає
 * відпочити, чухається, струшує головою, треться рогами об дерево. На підозрілий рух спершу завмирає й прислухається,
 * а тікає, лише коли загроза справжня — і тоді за першим зриваються інші з гурту. Самці частину часу тримаються
 * осторонь, у гін (ігрова версія: 2 дні з кожних 6) ревуть і стикаються рогами — без смерті, переможений відступає;
 * загнаний у кут самець б'є рогами. Роги інколи скидає — ріг лишається на землі. Оленя перші дні лежить у траві,
 * мати навідується; на людину оленя спершу завмирає, тоді біжить до матері; згодом ходить за нею і грається.
 */
public final class WhiteDeerEntity extends PathfinderMob {
	private static final EntityDataAccessor<Boolean> WILD = SynchedEntityData.defineId(WhiteDeerEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(WhiteDeerEntity.class, EntityDataSerializers.INT);
	/** біт 0 — самець, 1 — роги на місці, 2 — оленя. */
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(WhiteDeerEntity.class, EntityDataSerializers.INT);

	public static final int IDLE = 0, GRAZE = 1, ALERT = 2, DRINK = 3, LIE = 4, SCRATCH = 5, SHAKE = 6, ROAR = 7, SPAR = 8, STRIKE = 9, RUB = 10, FLEE = 11,
			STATES = 12;

	// ---- білий олень-провідник
	private UUID follower;
	private BlockPos destination;
	private boolean resting;
	private int fleeing;

	// ---- лісовий олень
	private BlockPos meadow;
	/** Гурт лісового видіння (ForestWildlife): зникає, коли гравець далеко. Природні олені живуть як звичайні тварини. */
	private boolean ambient;
	private int stateT, decideT, fleeT, fleeDelay, fleeRun, alertT;
	@Nullable
	private Vec3 threatAt;
	private double alertStartD;
	@Nullable
	private UUID mother, rival;
	private long born = -1, antlersBack = -1;
	@Nullable
	private BlockPos drinkAt;
	private Vec3 lastPos = Vec3.ZERO;
	private int stuck;

	// ---- клієнт: плавні переходи між станами
	public final float[] blend = new float[STATES], blendO = new float[STATES];

	public WhiteDeerEntity(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 22).add(Attributes.MOVEMENT_SPEED, .27).add(Attributes.FOLLOW_RANGE, 48)
				.add(Attributes.ATTACK_DAMAGE, 4);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(WILD, false);
		entityData.define(STATE, IDLE);
		entityData.define(LOOK, 3);
	}

	public boolean wild() {
		return entityData.get(WILD);
	}

	public int state() {
		return entityData.get(STATE);
	}

	public boolean stag() {
		return (entityData.get(LOOK) & 1) != 0;
	}

	/** Роги видно: білий олень — завжди, лісовий — самець, що ще не скинув їх. */
	public boolean antlers() {
		return !wild() || (entityData.get(LOOK) & 3) == 3 && !fawn();
	}

	public boolean fawn() {
		return (entityData.get(LOOK) & 4) != 0;
	}

	@Override
	public boolean isBaby() {
		return fawn();
	}

	private void look(boolean stag, boolean antlers, boolean fawn) {
		entityData.set(LOOK, (stag ? 1 : 0) | (antlers ? 2 : 0) | (fawn ? 4 : 0));
		refreshDimensions();
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (LOOK.equals(key))
			refreshDimensions();
	}

	private void setState(int s, int ticks) {
		entityData.set(STATE, s);
		stateT = ticks;
	}

	/** Лісовий гурт поруч із гравцем (ForestWildlife): ролі — самець або самиця, самиця, оленя при ній. */
	void graze(BlockPos home) {
		meadow = home.immutable();
		entityData.set(WILD, true);
	}

	static void makeHerd(List<WhiteDeerEntity> herd, boolean ambient) {
		WhiteDeerEntity doe = null;
		for (int i = 0; i < herd.size(); i++) {
			WhiteDeerEntity d = herd.get(i);
			d.ambient = ambient;
			d.born = d.level().getGameTime();
			if (i == 2 && doe != null) {
				d.look(false, false, true);
				d.mother = doe.getUUID();
			} else {
				boolean stag = i == 0 && d.random.nextInt(5) < 2;
				d.look(stag, stag, false);
				if (!stag)
					doe = d;
			}
		}
	}

	public void guide(Player p, BlockPos dest) {
		follower = p.getUUID();
		destination = dest.immutable();
		setPersistenceRequired();
	}

	// ------------------------------------------------------------------ природна поява (ліси, узлісся)

	private static final class Group implements SpawnGroupData {
		int n;
		WhiteDeerEntity doe;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance diff, MobSpawnType type, @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
		SpawnGroupData out = super.finalizeSpawn(l, diff, type, data, tag);
		if (type == MobSpawnType.NATURAL || type == MobSpawnType.CHUNK_GENERATION || type == MobSpawnType.SPAWN_EGG) {
			graze(blockPosition());
			born = level().getGameTime();
			Group g = data instanceof Group gg ? gg : new Group();
			int i = g.n++;
			if (i >= 2 && g.doe != null && random.nextInt(2) == 0) {
				look(false, false, true);
				mother = g.doe.getUUID();
			} else {
				boolean stag = i == 0 ? random.nextInt(3) == 0 : random.nextInt(6) == 0;
				look(stag, stag, false);
				if (!stag && g.doe == null)
					g.doe = this;
			}
			if (type == MobSpawnType.CHUNK_GENERATION)
				setPersistenceRequired();
			return g;
		}
		return out;
	}

	public static boolean canSpawn(EntityType<WhiteDeerEntity> t, ServerLevelAccessor l, MobSpawnType type, BlockPos p, net.minecraft.util.RandomSource r) {
		return l.getBlockState(p.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) && l.getRawBrightness(p, 0) > 8;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return wild() && !ambient && !isPersistenceRequired() && d > 96 * 96;
	}

	// ------------------------------------------------------------------ життя

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			System.arraycopy(blend, 0, blendO, 0, STATES);
			int s = state();
			for (int k = 0; k < STATES; k++) {
				float sp = k == ALERT || k == STRIKE || k == FLEE ? .2F : k == LIE ? .045F : .08F;
				blend[k] = Mth.approach(blend[k], k == s ? 1 : 0, sp);
			}
		}
	}

	public float blend(int k, float pt) {
		return Mth.lerp(pt, blendO[k], blend[k]);
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level))
			return;
		if (meadow != null || wild()) {
			if (meadow == null)
				meadow = blockPosition();
			wildStep(level);
			return;
		}
		if (destination == null)
			return;
		Player p = level.getPlayerByUUID(follower);
		if (p != null && p.isSprinting() && distanceToSqr(p) < 9 * 9 && !resting && fleeing == 0)
			fleeing = 160;
		if (fleeing > 0) {
			--fleeing;
			if (p != null && tickCount % 12 == 0) {
				var away = position().subtract(p.position()).normalize().scale(14);
				walkToward(level, position().add(away), 1.38);
			}
			if (fleeing == 0)
				resting = true;
		} else if (p != null && distanceToSqr(p) <= 72 * 72 && !resting) {
			if (destination.closerToCenterThan(position(), 3)) {
				resting = true;
				getNavigation().stop();
			} else if (distanceToSqr(p) > 11 * 11) {
				getNavigation().stop();
				getLookControl().setLookAt(p);
			} else if (tickCount % 24 == 0) {
				walkToward(level, Vec3.atBottomCenterOf(destination), 1);
			}
		}
		if (fleeing > 0 || resting || tickCount > 2800 || p == null || distanceToSqr(p) > 72 * 72) {
			if (level.players().stream().allMatch(viewer -> viewer.isSpectator() || Deception.unseen(viewer, blockPosition(), Deception.fogFor(viewer))))
				discard();
		}
	}

	/** Гін: два дні з кожних шести (у моді нема пір року — ігрова версія). */
	private boolean rut() {
		return Math.floorMod(level().getDayTime() / 24000L, 6L) >= 4;
	}

	private void wildStep(ServerLevel level) {
		if (ambient) {
			Player nearest = level.getNearestPlayer(this, 48);
			if (nearest == null || tickCount > 4200 && Deception.unseen(nearest, blockPosition(), Deception.fogFor(nearest))) {
				discard();
				return;
			}
		}
		long now = level.getGameTime();
		// оленя підростає за два дні; роги відростають за три
		if (fawn() && born >= 0 && now - born > 48000)
			look(random.nextInt(2) == 0, false, false);
		if (stag() && !antlers() && !fawn() && antlersBack > 0 && now > antlersBack) {
			look(true, true, false);
			antlersBack = -1;
		}
		if (stateT > 0)
			stateT--;
		// --- небезпека: перевірка раз на 10 тіків, не щотика
		if (tickCount % 10 == 0 && state() != FLEE)
			senseDanger(level);
		if (fleeDelay > 0 && --fleeDelay == 0 && threatAt != null)
			startFlee(level, threatAt, false);
		switch (state()) {
			case FLEE -> {
				flee(level);
				return;
			}
			case ALERT -> {
				getNavigation().stop();
				if (threatAt != null)
					getLookControl().setLookAt(threatAt.x, threatAt.y + 1.4, threatAt.z, 20, 20);
				if (stateT <= 0)
					setState(GRAZE, 80 + random.nextInt(120));
				return;
			}
			case SPAR -> {
				spar(level);
				return;
			}
			case STRIKE -> {
				getNavigation().stop();
				if (stateT <= 0)
					startFlee(level, threatAt != null ? threatAt : position(), false);
				return;
			}
			default -> {
			}
		}
		boolean busy = state() != IDLE && stateT > 0;
		if (busy) {
			if (state() == DRINK && drinkAt != null)
				getLookControl().setLookAt(drinkAt.getX() + .5, drinkAt.getY(), drinkAt.getZ() + .5);
			if (state() == ROAR && stateT % 20 == 10)
				level.playSound(null, this, SoundEvents.GOAT_SCREAMING_AMBIENT, SoundSource.NEUTRAL, 1.4F, .5F + random.nextFloat() * .06F);
			if (state() == RUB && stateT % 14 == 0)
				level.playSound(null, this, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, .5F, .8F);
			return;
		}
		// --- іде до місця водопою
		if (drinkAt != null) {
			if (position().distanceToSqr(Vec3.atBottomCenterOf(drinkAt)) < 3.2) {
				getNavigation().stop();
				setState(DRINK, 90 + random.nextInt(80));
				return;
			}
			if (getNavigation().isDone() && tickCount % 20 == 0 && ++stuck > 8)
				drinkAt = null;
			return;
		}
		if (state() != IDLE)
			setState(IDLE, 0);
		if (!getNavigation().isDone())
			return;
		if (--decideT > 0)
			return;
		decideT = 20 + random.nextInt(40);
		decide(level);
	}

	/** Що робити далі, коли спокійно. */
	private void decide(ServerLevel level) {
		WhiteDeerEntity mom = mother == null ? null : level.getEntity(mother) instanceof WhiteDeerEntity m && m.isAlive() ? m : null;
		boolean young = fawn() && born >= 0 && level.getGameTime() - born < 24000;
		if (fawn()) {
			if (mom != null) {
				double d = distanceToSqr(mom);
				// малеча перші дні ховається в траві; згодом ходить за матір'ю і грається
				if (young && d < 20 * 20) {
					setState(LIE, 200 + random.nextInt(300));
					return;
				}
				if (d > 5 * 5) {
					getNavigation().moveTo(mom, d > 14 * 14 ? 1.3 : .9);
					return;
				}
				if (random.nextInt(5) == 0) {
					Vec3 play = position().add(random.nextDouble() * 10 - 5, 0, random.nextDouble() * 10 - 5);
					walkToward(level, play, 1.25);
					return;
				}
			}
			setState(random.nextBoolean() ? GRAZE : IDLE, 60 + random.nextInt(80));
			return;
		}
		int roll = random.nextInt(100);
		boolean stag = stag() && antlers();
		if (stag && rut()) {
			if (roll < 12) {
				setState(ROAR, 50 + random.nextInt(30));
				return;
			}
			if (roll < 20 && tryRival(level))
				return;
		}
		if (stag && !rut() && random.nextInt(150) == 0) {
			shed(level);
			return;
		}
		if (roll < 40) {
			setState(GRAZE, 140 + random.nextInt(200));
		} else if (roll < 66) {
			walkToward(level, feedingSpot(level), .62);
		} else if (roll < 74) {
			if (!findWater(level))
				setState(GRAZE, 120);
		} else if (roll < 84) {
			setState(LIE, 300 + random.nextInt(500));
		} else if (roll < 90) {
			setState(SCRATCH, 40);
		} else if (roll < 95) {
			setState(SHAKE, 24);
		} else if (stag && treeNear(level)) {
			setState(RUB, 70);
		} else
			setState(IDLE, 60);
	}

	/** Куди перейти пастися: біля гурту (самиці) або своїм шляхом (самці частину часу самотні), не далеко від угідь. */
	private Vec3 feedingSpot(ServerLevel level) {
		Vec3 base = Vec3.atBottomCenterOf(meadow);
		boolean loner = stag() && Math.floorMod(getId() + level.getDayTime() / 12000L, 3L) == 0;
		if (!loner) {
			List<WhiteDeerEntity> herd = level.getEntitiesOfClass(WhiteDeerEntity.class, getBoundingBox().inflate(20), d -> d != this && d.wild());
			if (!herd.isEmpty()) {
				Vec3 c = Vec3.ZERO;
				for (WhiteDeerEntity d : herd)
					c = c.add(d.position());
				base = c.scale(1.0 / herd.size());
			}
		}
		// мати не відходить далеко від малого
		for (WhiteDeerEntity f : level.getEntitiesOfClass(WhiteDeerEntity.class, getBoundingBox().inflate(24), d -> d.fawn() && getUUID().equals(d.mother)))
			base = f.position();
		double a = random.nextDouble() * Math.PI * 2, r = 4 + random.nextDouble() * (loner ? 14 : 7);
		Vec3 t = base.add(Math.cos(a) * r, 0, Math.sin(a) * r);
		// від угідь — не більше як на 40 блоків
		Vec3 m = Vec3.atBottomCenterOf(meadow);
		if (t.distanceToSqr(m) > 40 * 40)
			t = m.add(t.subtract(m).normalize().scale(30));
		return t;
	}

	private boolean findWater(ServerLevel level) {
		for (int i = 0; i < 48; i++) {
			int x = getBlockX() + random.nextInt(33) - 16, z = getBlockZ() + random.nextInt(33) - 16;
			if (!level.hasChunk(x >> 4, z >> 4))
				continue;
			int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
			BlockPos w = new BlockPos(x, y, z);
			if (!level.getFluidState(w).is(net.minecraft.tags.FluidTags.WATER))
				continue;
			for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
				BlockPos shore = w.relative(d);
				int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, shore.getX(), shore.getZ());
				BlockPos stand = new BlockPos(shore.getX(), sy, shore.getZ());
				if (Math.abs(sy - (y + 1)) <= 1 && level.getFluidState(stand.below()).isEmpty()) {
					drinkAt = w;
					stuck = 0;
					getNavigation().moveTo(stand.getX() + .5, stand.getY(), stand.getZ() + .5, .7);
					return true;
				}
			}
		}
		return false;
	}

	private boolean treeNear(ServerLevel level) {
		for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL)
			if (level.getBlockState(blockPosition().relative(d).above()).is(BlockTags.LOGS)) {
				getLookControl().setLookAt(Vec3.atCenterOf(blockPosition().relative(d)));
				return true;
			}
		return false;
	}

	private void shed(ServerLevel level) {
		look(true, false, false);
		antlersBack = level.getGameTime() + 72000;
		Vec3 h = position().add(Vec3.directionFromRotation(0, getYRot()).scale(.8));
		ItemEntity e = new ItemEntity(level, h.x, getY() + .3, h.z, new ItemStack(Deer.ANTLER));
		e.setDefaultPickUpDelay();
		level.addFreshEntity(e);
		level.playSound(null, this, SoundEvents.SKELETON_STEP, SoundSource.NEUTRAL, .8F, .6F);
		setState(SHAKE, 24);
	}

	// ------------------------------------------------------------------ небезпека

	private void senseDanger(ServerLevel level) {
		// хижаки: вовк — тікати; ведмідь — тримати дистанцію
		LivingEntity pred = level.getNearestEntity(level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(18),
				e -> e instanceof Wolf w && !w.isTame() || e instanceof PolarBear), net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat(), this, getX(), getY(), getZ());
		if (pred != null) {
			double d = distanceTo(pred);
			if (pred instanceof Wolf && d < 16 || d < 9) {
				startFlee(level, pred.position(), true);
				return;
			}
			alert(pred.position(), d);
			return;
		}
		Player p = level.getNearestPlayer(getX(), getY(), getZ(), 24, e -> !e.isSpectator());
		if (p == null)
			return;
		double d = distanceTo(p);
		boolean sneak = p.isCrouching(), loud = p.isSprinting() || p.isUsingItem() && p.getUseItem().getItem() instanceof net.minecraft.world.item.BowItem;
		double alertR = sneak ? 8 : loud ? 22 : 15, fleeR = sneak ? 3.5 : loud ? 14 : 7;
		if (fawn() && state() == LIE && !loud) {
			// оленя в траві спершу завмирає (притискається), а тоді — до матері
			if (d < 4)
				startFlee(level, p.position(), false);
			return;
		}
		if (d < fleeR) {
			startFlee(level, p.position(), true);
			return;
		}
		if (d < alertR) {
			if (state() == ALERT && alertStartD - d > 2.5) // не зупиняється, підходить — тікати
				startFlee(level, p.position(), true);
			else if (state() != ALERT)
				alert(p.position(), d);
		}
	}

	private void alert(Vec3 at, double d) {
		threatAt = at;
		alertStartD = d;
		getNavigation().stop();
		if (state() == LIE && !fawn()) {
			setState(ALERT, 50 + random.nextInt(40)); // встає
			return;
		}
		if (state() != ALERT)
			setState(ALERT, 50 + random.nextInt(60));
	}

	/** Зірватися з місця. Першим реагує один — інші з гурту за мить слідом (ланцюгом). */
	private void startFlee(ServerLevel level, Vec3 from, boolean warnHerd) {
		threatAt = from;
		setState(FLEE, 0);
		fleeT = 100 + random.nextInt(60);
		fleeRun = 0;
		drinkAt = null;
		if (warnHerd) {
			level.playSound(null, this, SoundEvents.FOX_SCREECH, SoundSource.NEUTRAL, .9F, .55F);
			for (WhiteDeerEntity d : level.getEntitiesOfClass(WhiteDeerEntity.class, getBoundingBox().inflate(16), d -> d != this && d.wild() && d.state() != FLEE && d.fleeDelay == 0)) {
				d.threatAt = from;
				d.fleeDelay = 3 + random.nextInt(12);
			}
		}
		runFrom(level);
	}

	private void runFrom(ServerLevel level) {
		if (threatAt == null)
			return;
		WhiteDeerEntity mom = fawn() && mother != null && level.getEntity(mother) instanceof WhiteDeerEntity m ? m : null;
		Vec3 away = position().subtract(threatAt).multiply(1, 0, 1);
		if (away.lengthSqr() < .01)
			away = Vec3.directionFromRotation(0, getYRot());
		Vec3 goal = mom != null && mom.distanceToSqr(this) > 9 ? mom.position() : position().add(away.normalize().scale(16));
		walkToward(level, goal, 1.0);
	}

	private void flee(ServerLevel level) {
		fleeRun++;
		// плавний розгін: від рисі до повного стрибкового галопу за ~1 с
		getNavigation().setSpeedModifier(Math.min(1.5, 1.0 + fleeRun * .03));
		if (fleeRun % 20 == 0 || getNavigation().isDone())
			runFrom(level);
		// загнаний у кут самець (або оленя, якого не пускають до матері) — оборона
		if (position().distanceToSqr(lastPos) < .002 && fleeRun > 10)
			stuck++;
		else
			stuck = 0;
		lastPos = position();
		if (stuck > 25 && stag() && antlers()) {
			Player p = level.getNearestPlayer(this, 3.2);
			if (p != null) {
				strike(level, p);
				return;
			}
		}
		if (--fleeT <= 0) {
			getNavigation().stop();
			setState(ALERT, 60 + random.nextInt(60));
		}
	}

	private void strike(ServerLevel level, LivingEntity target) {
		setState(STRIKE, 18);
		stuck = 0;
		getLookControl().setLookAt(target);
		target.hurt(damageSources().mobAttack(this), (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
		Vec3 push = target.position().subtract(position()).multiply(1, 0, 1).normalize();
		target.push(push.x * .8, .25, push.z * .8);
		level.playSound(null, this, SoundEvents.GOAT_RAM_IMPACT, SoundSource.NEUTRAL, .9F, .8F);
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		boolean r = super.hurt(src, amount);
		if (r && wild() && level() instanceof ServerLevel level && src.getEntity() instanceof LivingEntity attacker && isAlive()) {
			// самець у гін інколи огризається, решта — тікає (і гурт за ним)
			if (stag() && antlers() && rut() && distanceTo(attacker) < 3 && random.nextInt(3) == 0)
				strike(level, attacker);
			else
				startFlee(level, attacker.position(), true);
		}
		return r;
	}

	// ------------------------------------------------------------------ поєдинок самців

	private boolean tryRival(ServerLevel level) {
		for (WhiteDeerEntity o : level.getEntitiesOfClass(WhiteDeerEntity.class, getBoundingBox().inflate(10),
				d -> d != this && d.wild() && d.stag() && d.antlers() && d.state() != FLEE && d.state() != SPAR)) {
			rival = o.getUUID();
			o.rival = getUUID();
			int t = 100 + random.nextInt(80);
			setState(SPAR, t);
			o.setState(SPAR, t);
			level.playSound(null, this, SoundEvents.GOAT_SCREAMING_AMBIENT, SoundSource.NEUTRAL, 1.2F, .5F);
			return true;
		}
		return false;
	}

	private void spar(ServerLevel level) {
		WhiteDeerEntity o = rival == null ? null : level.getEntity(rival) instanceof WhiteDeerEntity w ? w : null;
		if (o == null || o.state() != SPAR) {
			rival = null;
			setState(IDLE, 0);
			return;
		}
		getLookControl().setLookAt(o, 30, 30);
		double d = distanceTo(o);
		if (d > 2.2)
			getNavigation().moveTo(o, .55);
		else {
			getNavigation().stop();
			// упираються рогами й відтискають один одного
			Vec3 push = o.position().subtract(position()).multiply(1, 0, 1).normalize().scale(.04);
			o.push(push.x, 0, push.z);
			if (stateT % 14 == 0) {
				level.playSound(null, this, SoundEvents.WOOD_HIT, SoundSource.NEUTRAL, 1F, .6F + random.nextFloat() * .2F);
				level.playSound(null, this, SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, .4F, .7F);
			}
		}
		if (stateT <= 0 && getId() < o.getId()) {
			// переможений відступає, без смерті
			WhiteDeerEntity loser = random.nextBoolean() ? this : o, winner = loser == this ? o : this;
			loser.setState(IDLE, 0);
			loser.rival = null;
			loser.walkToward(level, loser.position().add(loser.position().subtract(winner.position()).normalize().scale(12)), 1.1);
			winner.rival = null;
			winner.setState(ROAR, 50);
		}
	}

	// ------------------------------------------------------------------ рух

	private void walkToward(ServerLevel level, Vec3 goal, double speed) {
		var distance = goal.subtract(position());
		if (distance.lengthSqr() < .01)
			return;
		var direct = position().add(distance.normalize().scale(Math.min(distance.length(), 12)));
		var side = new Vec3(-distance.z, 0, distance.x).normalize();
		for (int offset : new int[] {0, -4, 4, -8, 8}) {
			var step = direct.add(side.scale(offset));
			if (!level.isLoaded(BlockPos.containing(step)))
				continue;
			BlockPos ground = Apparitions.ground(level, step.x, step.z);
			if (ground == null)
				continue;
			var path = getNavigation().createPath(ground, 1);
			if (path != null && path.canReach() && getNavigation().moveTo(path, speed))
				return;
		}
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState st) {
		playSound(SoundEvents.HORSE_STEP, .25F, 1.5F);
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.GOAT_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return SoundEvents.GOAT_DEATH;
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return !wild() && super.canBeLeashed(p);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (follower != null)
			tag.putUUID("Follower", follower);
		if (destination != null)
			tag.put("Destination", NbtUtils.writeBlockPos(destination));
		if (meadow != null)
			tag.put("Meadow", NbtUtils.writeBlockPos(meadow));
		tag.putBoolean("Resting", resting);
		tag.putInt("Fleeing", fleeing);
		tag.putBoolean("Ambient", ambient);
		tag.putInt("Look", entityData.get(LOOK));
		tag.putLong("Born", born);
		tag.putLong("AntlersBack", antlersBack);
		if (mother != null)
			tag.putUUID("Mother", mother);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.hasUUID("Follower"))
			follower = tag.getUUID("Follower");
		if (tag.contains("Destination"))
			destination = NbtUtils.readBlockPos(tag.getCompound("Destination"));
		if (tag.contains("Meadow"))
			graze(NbtUtils.readBlockPos(tag.getCompound("Meadow")));
		resting = tag.getBoolean("Resting");
		fleeing = tag.getInt("Fleeing");
		// старі збереження: гурти лісу були лише «видіннями»
		ambient = tag.contains("Ambient") ? tag.getBoolean("Ambient") : true;
		if (tag.contains("Look"))
			entityData.set(LOOK, tag.getInt("Look"));
		else if (wild() && Math.floorMod(getId(), 3) == 0)
			entityData.set(LOOK, 0);
		born = tag.contains("Born") ? tag.getLong("Born") : -1;
		antlersBack = tag.getLong("AntlersBack");
		mother = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
	}
}
