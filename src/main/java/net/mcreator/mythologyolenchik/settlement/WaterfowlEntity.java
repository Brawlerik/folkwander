package net.mcreator.mythologyolenchik.settlement;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * Качки й гуси (ТЗ VII.3–VII.4). Один клас — два види, свійські (є пташник) і дикі.
 * <p>
 * <b>Спокій:</b> пасуться й щипають траву, на воді цідять дзьобом і перекидаються «хвостом угору» (качки), чистять
 * пір'я, після купання вилазять, обтрушуються й махають крильми, гуси відпочивають на одній нозі, уночі сплять,
 * сховавши дзьоб. Гурт тримається разом із природною відстанню; на розсипане зерно сходяться й штовхаються.
 * <b>Молодняк</b> іде за матір'ю вервечкою — кожне за попереднім; відстале пищить, мати зупиняється й чекає.
 * <b>Небезпека:</b> дикі від людини відпливають, а підійдеш ближче — злітають усім гуртом і сідають на воду далі;
 * на лисицю мати веде малих до води (свійські — до пташника) і відволікає хижака. Дикі гурти зрідка перелітають на
 * інші водойми. <b>Гусак</b> біля пташника чи гусенят: витягає шию → шипить → розправляє крила → підходить →
 * короткий випад/щипок → повертається, щойно чужий відступив; далі своєї ділянки не жене. Годування зменшує його
 * сердитість до гравця (але гнізда він боронить завжди). Уночі свійські гуси здіймають галас на чужого чи нечисть.
 */
public final class WaterfowlEntity extends Animal {
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(WaterfowlEntity.class, EntityDataSerializers.INT);
	/** біти 0–1 — забарвлення; 2 — дикий; 3 — самець. */
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(WaterfowlEntity.class, EntityDataSerializers.INT);

	public static final int NONE = 0, FEED = 1, UPEND = 2, PREEN = 3, SHAKE = 4, FLAP = 5, SLEEP = 6, ONELEG = 7, NECK = 8, HISS = 9, WINGS = 10, LUNGE = 11,
			HONK = 12, FLY = 13, STATES = 14;
	/** Забарвлення: качка 0 — біла свійська, 1 — крижень-селезень, 2 — крижень-самиця; гуска 0 — біла, 1 — сіра. */
	public static final int WHITE = 0, DRAKE = 1, HEN = 2, GREY = 1;

	private BlockPos coop, water;
	private BlockPos swimTarget;
	private long nextEgg = -1;
	// ---- поведінка
	private int stateT, decideT, wetT, alarmT, honkCd, guardT, guardCd, migrateCd = 2400;
	@Nullable
	private UUID mother, intruder;
	@Nullable
	private Vec3 flyTo, threat;
	private CompoundTag trust = new CompoundTag();
	/** клієнт: плавні переходи між станами */
	public final float[] blend = new float[STATES], blendO = new float[STATES];

	WaterfowlEntity(EntityType<? extends WaterfowlEntity> type, Level level) {
		super(type, level);
		moveControl = new SmoothSwimmingMoveControl(this, 80, 20, .04F, .13F, true);
		setMaxUpStep(1F);
	}

	static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder attributes() {
		return Animal.createMobAttributes().add(Attributes.MAX_HEALTH, 7).add(Attributes.MOVEMENT_SPEED, .22);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(STATE, NONE);
		entityData.define(LOOK, 0);
	}

	@Override
	protected PathNavigation createNavigation(Level level) {
		return new AmphibiousPathNavigation(this, level);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new PanicGoal(this, 1.35) {
			@Override
			public boolean canUse() {
				return state() != FLY && super.canUse();
			}
		});
		goalSelector.addGoal(0, new Hold());
		goalSelector.addGoal(1, new BreedGoal(this, .96) {
			@Override
			public boolean canUse() {
				return !wild() && super.canUse();
			}
		});
		// дика птиця від однієї зернини не стане ручною
		goalSelector.addGoal(2, new TemptGoal(this, 1, Ingredient.of(Items.WHEAT_SEEDS, Items.WHEAT, Items.BREAD), false) {
			@Override
			public boolean canUse() {
				return !wild() && super.canUse();
			}
		});
		goalSelector.addGoal(3, new Routine());
		goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, .9) {
			@Override
			public boolean canUse() {
				return coop == null && !isBaby() && super.canUse();
			}
		});
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 5));
	}

	/** Поки птах зайнятий позою чи летить — інші цілі його не смикають. */
	private final class Hold extends Goal {
		Hold() {
			setFlags(java.util.EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			int s = state();
			return s != NONE && s != WINGS && s != HONK;
		}

		@Override
		public void tick() {
			if (state() != FLY)
				getNavigation().stop();
		}
	}

	// ------------------------------------------------------------------ вигляд

	public boolean goose() {
		return getType() == SettlementContent.goose;
	}

	public int variant() {
		return entityData.get(LOOK) & 3;
	}

	public boolean wild() {
		return (entityData.get(LOOK) & 4) != 0;
	}

	public boolean male() {
		return (entityData.get(LOOK) & 8) != 0;
	}

	private void look(int variant, boolean wild, boolean male) {
		entityData.set(LOOK, variant & 3 | (wild ? 4 : 0) | (male ? 8 : 0));
	}

	public int state() {
		return entityData.get(STATE);
	}

	private void setState(int s, int t) {
		entityData.set(STATE, s);
		stateT = t;
	}

	public float blend(int k, float pt) {
		return Mth.lerp(pt, blendO[k], blend[k]);
	}

	void home(BlockPos coop, BlockPos water) {
		this.coop = coop.immutable();
		this.water = water.immutable();
		setPersistenceRequired();
		if (entityData.get(LOOK) == 0 && !isBaby()) {
			int v = goose() ? random.nextInt(5) < 3 ? WHITE : GREY : random.nextInt(4) < 2 ? WHITE : random.nextBoolean() ? DRAKE : HEN;
			look(v, false, goose() ? random.nextBoolean() : v == DRAKE);
		}
	}

	// ------------------------------------------------------------------ природна поява диких

	private static final class Flock implements SpawnGroupData {
		int n;
		WaterfowlEntity mom;
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance diff, MobSpawnType type, @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
		SpawnGroupData out = super.finalizeSpawn(l, diff, type, data, tag);
		if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION && type != MobSpawnType.SPAWN_EGG)
			return out;
		Flock f = data instanceof Flock ff ? ff : new Flock();
		int i = f.n++;
		water = waterNear(l, blockPosition(), 8);
		if (goose()) {
			look(GREY, true, i % 2 == 0);
		} else {
			boolean drake = i % 2 == 0;
			look(drake ? DRAKE : HEN, true, drake);
		}
		if (!male() && f.mom == null)
			f.mom = this;
		else if (i >= 2 && f.mom != null && random.nextInt(3) == 0) {
			setAge(-24000);
			mother = f.mom.getUUID();
			look(goose() ? GREY : HEN, true, false);
		}
		return f;
	}

	public static boolean canSpawn(EntityType<WaterfowlEntity> t, ServerLevelAccessor l, MobSpawnType type, BlockPos p, RandomSource r) {
		if (!l.getBlockState(p.below()).is(BlockTags.ANIMALS_SPAWNABLE_ON) || l.getRawBrightness(p, 0) <= 8)
			return false;
		// під час генерації світу доступні лише сусідні чанки — чужі не чіпаємо, інакше краш «chunk out of bound»
		for (BlockPos q : BlockPos.betweenClosed(p.offset(-6, -2, -6), p.offset(6, 1, 6)))
			if (l.hasChunk(q.getX() >> 4, q.getZ() >> 4) && l.getFluidState(q).is(FluidTags.WATER))
				return true;
		return false;
	}

	@Nullable
	private BlockPos waterNear(BlockPos at, int r) {
		return waterNear(level(), at, r);
	}

	// під час генерації чанка — лише через регіон і лише в завантажених чанках (інакше сервер чекає сам на себе й світ зависає)
	@Nullable
	private static BlockPos waterNear(net.minecraft.world.level.LevelReader lv, BlockPos at, int r) {
		BlockPos best = null;
		for (BlockPos q : BlockPos.betweenClosed(at.offset(-r, -2, -r), at.offset(r, 1, r)))
			if (lv.hasChunk(q.getX() >> 4, q.getZ() >> 4) && lv.getFluidState(q).is(FluidTags.WATER) && lv.getBlockState(q.above()).isAir()
					&& (best == null || q.distSqr(at) < best.distSqr(at)))
				best = q.immutable();
		return best;
	}

	// ------------------------------------------------------------------ потомство

	@Override
	public boolean isFood(ItemStack stack) {
		return stack.is(Items.WHEAT_SEEDS);
	}

	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
		WaterfowlEntity chick = (goose() ? SettlementContent.goose : SettlementContent.duck).create(level);
		if (chick != null) {
			WaterfowlEntity mom = male() && partner instanceof WaterfowlEntity w ? w : this;
			chick.mother = mom.getUUID();
			int v = goose() ? mom.variant() : mom.variant() == WHITE ? WHITE : random.nextBoolean() ? DRAKE : HEN;
			chick.look(v, mom.wild(), goose() ? random.nextBoolean() : v == DRAKE);
			if (coop != null)
				chick.home(coop, water);
		}
		return chick;
	}

	@Override
	public InteractionResult mobInteract(Player p, InteractionHand hand) {
		ItemStack st = p.getItemInHand(hand);
		if (!wild() && (st.is(Items.WHEAT_SEEDS) || st.is(Items.WHEAT) || st.is(Items.BREAD)) && !level().isClientSide) {
			// годування з руки: гуси звикають до того, хто годує
			String k = p.getUUID().toString();
			trust.putInt(k, Math.min(10, trust.getInt(k) + 1));
			if (intruder != null && intruder.equals(p.getUUID()) && trust.getInt(k) >= 3)
				calmDown();
			if (!isFood(st)) {
				if (!p.getAbilities().instabuild)
					st.shrink(1);
				setState(FEED, 25);
				return InteractionResult.SUCCESS;
			}
		}
		return super.mobInteract(p, hand);
	}

	private int trustOf(Player p) {
		return trust.getInt(p.getUUID().toString());
	}

	// ------------------------------------------------------------------ звуки

	@Override
	protected SoundEvent getAmbientSound() {
		if (state() == SLEEP || state() == FLY)
			return null;
		if (isBaby())
			return SoundEvents.CHICKEN_AMBIENT;
		return goose() ? SoundEvents.CHICKEN_AMBIENT : SoundEvents.PARROT_AMBIENT;
	}

	@Override
	public float getVoicePitch() {
		if (isBaby())
			return 1.85F + random.nextFloat() * .2F;
		return super.getVoicePitch() * (goose() ? .6F : .62F);
	}

	@Override
	public int getAmbientSoundInterval() {
		return goose() ? 260 : 180;
	}

	@Override
	protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState st) {
		playSound(SoundEvents.CHICKEN_STEP, .1F, 1.2F);
	}

	private void call(ServerLevel l, float vol) {
		if (goose())
			l.playSound(null, this, SoundEvents.CHICKEN_AMBIENT, SoundSource.NEUTRAL, vol, .55F + random.nextFloat() * .1F);
		else
			l.playSound(null, this, SoundEvents.PARROT_AMBIENT, SoundSource.NEUTRAL, vol * .8F, .55F + random.nextFloat() * .1F);
	}

	// ------------------------------------------------------------------ рух

	@Override
	public void travel(Vec3 input) {
		if (state() == FLY && !level().isClientSide) {
			move(MoverType.SELF, getDeltaMovement());
			return;
		}
		if (isEffectiveAi() && isInWater()) {
			moveRelative(.04F, input);
			move(MoverType.SELF, getDeltaMovement());
			setDeltaMovement(getDeltaMovement().scale(.87));
		} else {
			super.travel(input);
		}
	}

	@Override
	public boolean causeFallDamage(float d, float m, DamageSource s) {
		return false; // пурхає — не розбивається
	}

	// ------------------------------------------------------------------ життя

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			System.arraycopy(blend, 0, blendO, 0, STATES);
			int s = state();
			for (int k = 0; k < STATES; k++)
				blend[k] = Mth.approach(blend[k], k == s ? 1 : 0, k == LUNGE || k == SHAKE ? .3F : k == SLEEP || k == UPEND ? .06F : .12F);
		}
	}

	@Override
	public void aiStep() {
		super.aiStep();
		if (!(level() instanceof ServerLevel l))
			return;
		if (!isBaby() && coop != null) {
			if (nextEgg < 0)
				nextEgg = l.getGameTime() + 4800 + random.nextInt(4800);
			if (l.getGameTime() >= nextEgg && !isInWater() && blockPosition().closerThan(coop, 4) && (!male() || !goose())) {
				spawnAtLocation(Items.EGG);
				playSound(SoundEvents.CHICKEN_EGG, .7F, getVoicePitch());
				nextEgg = l.getGameTime() + 7800 + random.nextInt(2400);
			}
		}
		life(l);
	}

	private void life(ServerLevel l) {
		if (stateT > 0)
			stateT--;
		if (honkCd > 0)
			honkCd--;
		if (guardCd > 0)
			guardCd--;
		if (migrateCd > 0)
			migrateCd--;
		// вийшли з води — обтрусилися й змахнули крильми
		if (isInWater())
			wetT = Math.min(200, wetT + 1);
		else if (wetT > 40 && onGround() && state() == NONE) {
			wetT = 0;
			setState(SHAKE, 18);
		} else if (!isInWater())
			wetT = 0;
		if (state() == SHAKE && stateT == 1 && random.nextInt(3) == 0)
			setState(FLAP, 26);
		if (state() == FLAP && stateT % 8 == 0)
			l.playSound(null, this, SoundEvents.PARROT_FLY, SoundSource.NEUTRAL, .4F, .75F);
		if (state() == FLY) {
			fly(l);
			return;
		}
		if (state() == HONK && stateT % 12 == 0)
			call(l, alarmT > 0 ? 1.6F : 1F);
		if (state() == HISS && stateT % 12 == 0)
			l.playSound(null, this, SoundEvents.CAT_HISS, SoundSource.NEUTRAL, .6F, .8F);
		if (tickCount % 10 == 0 && danger(l))
			return;
		if (goose() && tickCount % 10 == 5)
			guardTick(l);
		if (intruder != null)
			return;
		if (state() != NONE && stateT > 0)
			return;
		if (state() != NONE)
			setState(NONE, 0);
		if (isBaby()) {
			followMother(l);
			return;
		}
		waitForYoung(l);
		if (tickCount % 20 == 0 && seeds(l))
			return;
		if (goose() && tickCount % 40 == 0)
			social(l);
		if (wild() && migrateCd == 0 && !isBaby())
			migrate(l);
		if (--decideT > 0 || getNavigation().isInProgress())
			return;
		decideT = 30 + random.nextInt(60);
		decide(l);
	}

	private boolean night(ServerLevel l) {
		int h = Village.hour(l);
		return h >= 21 || h < 5;
	}

	private void decide(ServerLevel l) {
		boolean water = isInWater();
		BlockPos under = blockPosition().below();
		// не стоїть на дорозі: гурт переходить шлях, а не стоїть на ньому
		if (!water && l.getBlockState(under).is(net.minecraft.world.level.block.Blocks.DIRT_PATH)) {
			for (int i = 0; i < 10; i++) {
				BlockPos q = blockPosition().offset(random.nextInt(9) - 4, 0, random.nextInt(9) - 4);
				int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, q.getX(), q.getZ());
				if (l.getBlockState(new BlockPos(q.getX(), y - 1, q.getZ())).is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK)) {
					getNavigation().moveTo(q.getX() + .5, y, q.getZ() + .5, 1);
					return;
				}
			}
		}
		if (night(l) && (coop == null || blockPosition().closerThan(coop, 3) || water)) {
			setState(SLEEP, 400 + random.nextInt(400));
			return;
		}
		int r = random.nextInt(100);
		if (water) {
			if (r < 30)
				setState(FEED, 60 + random.nextInt(80)); // цідить дзьобом
			else if (r < 48 && !goose())
				setState(UPEND, 30 + random.nextInt(40)); // перекидається хвостом угору
			else if (r < 58 && goose())
				setState(UPEND, 25 + random.nextInt(25)); // гуси теж занурюють шию
			else if (r < 70)
				setState(PREEN, 60 + random.nextInt(60));
			else if (r < 76)
				setState(FLAP, 26); // купається: стає дибки й б'є крильми
			else if (wild())
				flockSwim(l);
			return;
		}
		boolean grass = l.getBlockState(under).is(BlockTags.DIRT);
		if (r < 38 && grass)
			setState(FEED, 80 + random.nextInt(140)); // пасеться, щипає траву
		else if (r < 54)
			setState(PREEN, 60 + random.nextInt(60));
		else if (r < 60)
			setState(SHAKE, 18);
		else if (r < 64)
			setState(FLAP, 26);
		else if (r < 76 && goose())
			setState(ONELEG, 200 + random.nextInt(200));
		else if (wild())
			flockSwim(l);
	}

	/** Дикий гурт: кожен тримається центру гурту, але не впритул. */
	private void flockSwim(ServerLevel l) {
		List<WaterfowlEntity> mates = l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(14), w -> w != this && w.getType() == getType());
		Vec3 c = water != null ? Vec3.atCenterOf(water) : position();
		if (!mates.isEmpty()) {
			Vec3 m = Vec3.ZERO;
			for (WaterfowlEntity w : mates)
				m = m.add(w.position());
			c = c.add(m.scale(1.0 / mates.size())).scale(.5);
		}
		Vec3 t = c.add(random.nextDouble() * 6 - 3, 0, random.nextDouble() * 6 - 3);
		getNavigation().moveTo(t.x, t.y, t.z, .8);
	}

	/** Мати зупиняється, якщо хтось із малих відстав. */
	private void waitForYoung(ServerLevel l) {
		if (tickCount % 10 != 0)
			return;
		for (WaterfowlEntity b : l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(16), w -> w.isBaby() && getUUID().equals(w.mother)))
			if (b.distanceToSqr(this) > 6 * 6) {
				getNavigation().stop();
				getLookControl().setLookAt(b);
				if (random.nextInt(4) == 0)
					call(l, .5F);
				return;
			}
	}

	/** Вервечка: перше йде за матір'ю, кожне наступне — за попереднім. */
	private void followMother(ServerLevel l) {
		if (tickCount % 6 != 0)
			return;
		WaterfowlEntity mom = mother == null ? null : l.getEntity(mother) instanceof WaterfowlEntity m && m.isAlive() ? m : null;
		if (mom == null) {
			mom = l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(16), w -> !w.isBaby() && w.getType() == getType() && !w.male()).stream()
					.min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
			if (mom != null)
				mother = mom.getUUID();
			else
				return;
		}
		final UUID m = mother;
		List<WaterfowlEntity> line = l.getEntitiesOfClass(WaterfowlEntity.class, mom.getBoundingBox().inflate(16), w -> w.isBaby() && m.equals(w.mother));
		line.sort(Comparator.comparingInt(Entity::getId));
		int i = line.indexOf(this);
		Entity ahead = i <= 0 ? mom : line.get(i - 1);
		double d = distanceTo(ahead);
		if (d > 7 && random.nextInt(3) == 0)
			l.playSound(null, this, SoundEvents.CHICKEN_AMBIENT, SoundSource.NEUTRAL, .45F, 1.9F + random.nextFloat() * .2F); // пищить — відстало
		if (d > 1.1) {
			if (isInWater())
				steer(ahead.position(), d > 4 ? 1.2 : .9);
			getNavigation().moveTo(ahead, d > 4 ? 1.25 : .95);
		} else
			getNavigation().stop();
		if (state() == NONE && d < 1.6 && mom.state() == FEED && random.nextInt(4) == 0)
			setState(FEED, 30);
	}

	/** Розсипане зерно: свійські (і дикі, коли людини нема поруч) сходяться, клюють і штовхаються. */
	private boolean seeds(ServerLevel l) {
		if (wild() && l.getNearestPlayer(this, 10) != null)
			return false;
		List<ItemEntity> food = l.getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(10),
				e -> e.getItem().is(Items.WHEAT_SEEDS) || e.getItem().is(Items.WHEAT) || e.getItem().is(Items.BREAD) || e.getItem().is(Items.BEETROOT_SEEDS));
		if (food.isEmpty())
			return false;
		ItemEntity e = food.stream().min(Comparator.comparingDouble(this::distanceToSqr)).get();
		if (distanceToSqr(e) < 1.1) {
			e.getItem().shrink(1);
			if (e.getItem().isEmpty())
				e.discard();
			getLookControl().setLookAt(e);
			setState(FEED, 14);
			l.playSound(null, this, SoundEvents.CHICKEN_STEP, SoundSource.NEUTRAL, .3F, 1.6F);
			// штовхаються біля корму
			for (WaterfowlEntity o : l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(.6), w -> w != this))
				o.push((o.getX() - getX()) * .15, 0, (o.getZ() - getZ()) * .15);
		} else
			getNavigation().moveTo(e, 1.15);
		return true;
	}

	/** Гуси гелготять і відгукуються одне одному; відбившись від гурту — кличуть частіше й шукають своїх. */
	private void social(ServerLevel l) {
		if (honkCd > 0 || isBaby())
			return;
		List<WaterfowlEntity> mates = l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(32), w -> w != this && w.goose() && !w.isBaby());
		boolean alone = mates.stream().noneMatch(w -> w.distanceToSqr(this) < 10 * 10);
		if (random.nextInt(alone ? 3 : 25) != 0)
			return;
		setState(HONK, 24);
		honkCd = alone ? 100 : 400 + random.nextInt(600);
		for (WaterfowlEntity w : mates)
			if (w.distanceToSqr(this) < 16 * 16 && w.honkCd == 0 && random.nextInt(3) == 0) {
				w.honkCd = 200;
				w.decideT = 0;
				w.setState(HONK, 20 + random.nextInt(10));
			}
		if (alone && !mates.isEmpty())
			getNavigation().moveTo(mates.stream().min(Comparator.comparingDouble(this::distanceToSqr)).get(), 1.05);
	}

	// ------------------------------------------------------------------ небезпека

	private boolean danger(ServerLevel l) {
		LivingEntity pred = l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(10),
				e -> e instanceof Fox || e instanceof Wolf w && !w.isTame() || e instanceof net.minecraft.world.entity.animal.Ocelot).stream()
				.min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
		Player p = wild() ? l.getNearestPlayer(getX(), getY(), getZ(), 18, e -> !e.isSpectator() && !(e instanceof Player pl && pl.isCreative() && pl.isCrouching())) : null;
		Vec3 from = null;
		boolean close = false;
		if (pred != null) {
			from = pred.position();
			close = distanceTo(pred) < (isBaby() ? 10 : 7);
		} else if (p != null) {
			double d = distanceTo(p), flee = p.isCrouching() ? 4 : p.isSprinting() ? 12 : 7, wary = p.isCrouching() ? 7 : p.isSprinting() ? 18 : 12;
			if (d < wary) {
				from = p.position();
				close = d < flee;
			}
		}
		if (from == null)
			return false;
		threat = from;
		if (state() == SLEEP || state() == ONELEG || state() == UPEND)
			setState(NONE, 0);
		boolean hasYoung = l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(12), w -> w.isBaby() && getUUID().equals(w.mother)).size() > 0;
		if (isBaby()) {
			// малі тікають до матері (вона веде до води чи пташника)
			WaterfowlEntity mom = mother == null ? null : l.getEntity(mother) instanceof WaterfowlEntity m ? m : null;
			if (mom != null)
				getNavigation().moveTo(mom, 1.4);
			return true;
		}
		if (hasYoung) {
			// мати веде малих у безпечне місце: дика — на воду, свійська — до пташника; на хижака — відволікає
			BlockPos safe = coop != null ? coop : water;
			if (safe != null && !isInWater())
				getNavigation().moveTo(safe.getX() + .5, safe.getY() + 1, safe.getZ() + .5, 1.2);
			else if (isInWater())
				steer(position().add(position().subtract(from).normalize().scale(6)), 1.1);
			if (pred != null && close && random.nextInt(4) == 0) {
				setState(FLAP, 24); // «підбите крило» — відвести хижака
				call(l, 1.2F);
			}
			return true;
		}
		if (!wild()) {
			if (pred != null && close && !(goose() && male())) {
				BlockPos safe = coop != null ? coop : water;
				if (safe != null)
					getNavigation().moveTo(safe.getX() + .5, safe.getY(), safe.getZ() + .5, 1.3);
				if (honkCd == 0) {
					call(l, 1.3F);
					honkCd = 60;
				}
				return true;
			}
			return false;
		}
		// дикі: близько — злітають гуртом; далі — відпливають/відходять
		if (close) {
			takeOff(l, from, true);
			return true;
		}
		if (state() == NONE || state() == FEED || state() == PREEN) {
			setState(NONE, 0);
			Vec3 away = position().add(position().subtract(from).multiply(1, 0, 1).normalize().scale(8));
			if (isInWater())
				steer(away, 1);
			getNavigation().moveTo(away.x, away.y, away.z, 1.05);
		}
		return true;
	}

	private void steer(Vec3 to, double k) {
		Vec3 dir = to.subtract(position());
		Vec3 v = getDeltaMovement();
		setDeltaMovement(v.x * .7 + Mth.clamp(dir.x * .05, -.1, .1) * k, v.y, v.z * .7 + Mth.clamp(dir.z * .05, -.1, .1) * k);
		if (dir.horizontalDistanceSqr() > .2) {
			float a = (float) (Mth.atan2(dir.z, dir.x) * 180 / Math.PI) - 90F;
			setYRot(Mth.approachDegrees(getYRot(), a, 10));
			yBodyRot = yHeadRot = getYRot();
		}
	}

	// ------------------------------------------------------------------ політ

	private void takeOff(ServerLevel l, Vec3 from, boolean flock) {
		if (isBaby() || state() == FLY)
			return;
		Vec3 away = position().subtract(from).multiply(1, 0, 1);
		if (away.lengthSqr() < .01)
			away = new Vec3(random.nextDouble() - .5, 0, random.nextDouble() - .5);
		Vec3 base = position().add(away.normalize().scale(22 + random.nextInt(12)));
		BlockPos w = waterAround(l, BlockPos.containing(base), 12);
		startFlight(l, w != null ? Vec3.atBottomCenterOf(w).add(0, .9, 0) : groundAt(l, base));
		if (flock)
			for (WaterfowlEntity o : l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(12), x -> x != this && x.wild() && !x.isBaby() && x.state() != FLY
					&& x.getType() == getType())) {
				Vec3 off = new Vec3(random.nextDouble() * 4 - 2, 0, random.nextDouble() * 4 - 2);
				o.threat = from;
				o.startFlight(l, flyTo.add(off));
			}
	}

	private void startFlight(ServerLevel l, Vec3 to) {
		flyTo = to;
		setNoGravity(true);
		getNavigation().stop();
		setState(FLY, 900);
		setDeltaMovement(getDeltaMovement().add(0, .35, 0));
		l.playSound(null, this, SoundEvents.PARROT_FLY, SoundSource.NEUTRAL, 1F, .7F);
		if (isInWater())
			l.playSound(null, this, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, .5F, 1.3F);
	}

	private Vec3 groundAt(ServerLevel l, Vec3 p) {
		int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(p.x), Mth.floor(p.z));
		return new Vec3(p.x, y, p.z);
	}

	private void fly(ServerLevel l) {
		if (flyTo == null || stateT <= 0) {
			land(l);
			return;
		}
		Vec3 to = flyTo.subtract(position());
		double h = Math.sqrt(to.x * to.x + to.z * to.z);
		double groundY = l.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
		// набирає висоту, тримається над деревами, на підльоті — планує вниз
		double wantY = h > 10 ? Math.max(groundY + 7, flyTo.y + 4) : flyTo.y + h * .35;
		double vy = Mth.clamp((wantY - getY()) * .08, -.18, .22);
		Vec3 dir = h > .01 ? new Vec3(to.x / h, 0, to.z / h) : Vec3.ZERO;
		double sp = h > 6 ? .34 : Math.max(.12, h * .06);
		Vec3 v = getDeltaMovement();
		setDeltaMovement(Mth.lerp(.15, v.x, dir.x * sp), Mth.lerp(.2, v.y, vy), Mth.lerp(.15, v.z, dir.z * sp));
		if (h > .3) {
			float a = (float) (Mth.atan2(to.z, to.x) * 180 / Math.PI) - 90F;
			setYRot(Mth.approachDegrees(getYRot(), a, 8));
			yBodyRot = yHeadRot = getYRot();
		}
		if (tickCount % 9 == 0)
			l.playSound(null, this, SoundEvents.PARROT_FLY, SoundSource.NEUTRAL, .5F, .6F);
		if (h < 1.5 && (isInWater() || onGround() || getY() - flyTo.y < .6) || horizontalCollision && h < 4)
			land(l);
	}

	private void land(ServerLevel l) {
		setNoGravity(false);
		flyTo = null;
		setState(NONE, 0);
		decideT = 40;
		BlockPos w = waterNear(blockPosition(), 3);
		if (w != null) {
			water = w;
			l.playSound(null, this, SoundEvents.GENERIC_SPLASH, SoundSource.NEUTRAL, .5F, 1.2F);
			setState(FLAP, 20);
		}
	}

	@Nullable
	private BlockPos waterAround(ServerLevel l, BlockPos c, int r) {
		for (int i = 0; i < 40; i++) {
			int x = c.getX() + random.nextInt(2 * r + 1) - r, z = c.getZ() + random.nextInt(2 * r + 1) - r;
			if (!l.hasChunk(x >> 4, z >> 4))
				continue;
			int y = l.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
			BlockPos p = new BlockPos(x, y, z);
			if (l.getFluidState(p).is(FluidTags.WATER) && !l.getBiome(p).is(net.minecraft.tags.BiomeTags.IS_OCEAN))
				return p;
		}
		return null;
	}

	/** Дикий гурт зрідка перелітає на іншу водойму (лідер — найстарший за id у гурті; з малими не летять). */
	private void migrate(ServerLevel l) {
		migrateCd = 6000 + random.nextInt(8000);
		if (random.nextInt(3) != 0)
			return;
		List<WaterfowlEntity> flock = l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(16), w -> w.wild() && w.getType() == getType());
		if (flock.stream().anyMatch(w -> w.isBaby()) || flock.stream().anyMatch(w -> w.getId() < getId()))
			return;
		double a = random.nextDouble() * Math.PI * 2;
		BlockPos target = waterAround(l, BlockPos.containing(getX() + Math.cos(a) * 44, getY(), getZ() + Math.sin(a) * 44), 20);
		if (target == null)
			return;
		Vec3 to = Vec3.atBottomCenterOf(target).add(0, .9, 0);
		int i = 0;
		for (WaterfowlEntity w : flock) {
			// клином: кожен трохи позаду й убік від попереднього
			Vec3 off = new Vec3((i % 2 == 0 ? 1 : -1) * (i + 1) / 2 * 1.6, 0, (i + 1) / 2 * 1.6);
			w.migrateCd = migrateCd;
			w.startFlight(l, to.add(off));
			i++;
		}
		call(l, 1.2F);
	}

	// ------------------------------------------------------------------ гусак-захисник і нічна сторожа

	private void guardTick(ServerLevel l) {
		if (isBaby())
			return;
		boolean night = night(l);
		// нічна сторожа: свійські гуси галасують на чужого чи нечисть біля двору
		if (night && coop != null && alarmT == 0) {
			LivingEntity stranger = l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(coop).inflate(10),
					e -> e instanceof Monster || e instanceof Player pl && !pl.isSpectator() && !pl.isCreative() && trustOf(pl) < 5).stream().findFirst().orElse(null);
			if (stranger != null) {
				alarmT = 200;
				setState(HONK, 50);
				for (WaterfowlEntity o : l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(16), w -> w != this && w.goose() && !w.isBaby())) {
					o.alarmT = 200;
					o.setState(HONK, 40 + random.nextInt(20));
				}
				SettlementNoise.alarm(l, coop, stranger);
			}
		}
		if (alarmT > 0)
			alarmT--;
		if (!male() || guardCd > 0)
			return;
		// що бороню: свій двір (пташник) або гусенят поруч
		Vec3 zone = null;
		double r = 7;
		List<WaterfowlEntity> young = l.getEntitiesOfClass(WaterfowlEntity.class, getBoundingBox().inflate(10), w -> w.isBaby() && w.goose());
		if (!young.isEmpty())
			zone = young.get(0).position();
		else if (coop != null && !wild()) {
			zone = Vec3.atCenterOf(coop);
			r = 5;
		}
		if (zone == null) {
			calmDown();
			return;
		}
		final Vec3 z = zone;
		final double rr = r;
		final boolean nest = !young.isEmpty();
		LivingEntity in = intruder == null ? null : l.getEntity(intruder) instanceof LivingEntity le && le.isAlive() ? le : null;
		if (in == null) {
			in = l.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(BlockPos.containing(z)).inflate(rr), e -> e != this && e.position().distanceTo(z) < rr
					&& (e instanceof Player pl && !pl.isSpectator() && !pl.isCreative() && (nest || trustOf(pl) < 3) || e instanceof Fox
							|| e instanceof AbstractVillager v && v.isBaby())).stream().findFirst().orElse(null);
			if (in == null)
				return;
			intruder = in.getUUID();
			guardT = 0;
			setState(NECK, 14);
		}
		guardT += 10;
		double fromZone = in.position().distanceTo(z), me = position().distanceTo(z);
		// чужий відступив, задовго, чи гусак відбіг надто далеко від свого — повертається
		if (fromZone > rr + 5 || guardT > 260 || me > rr + 8) {
			calmDown();
			guardCd = 160;
			getNavigation().moveTo(z.x, z.y, z.z, .9);
			return;
		}
		getLookControl().setLookAt(in, 30, 30);
		int s = state();
		if (s == NECK && stateT <= 0)
			setState(HISS, 22);
		else if (s == HISS && stateT <= 0)
			setState(WINGS, 0);
		else if (s == WINGS || s == NONE) {
			if (s == NONE)
				setState(WINGS, 0);
			if (distanceTo(in) < 1.7) {
				setState(LUNGE, 10);
				// щипок: дитину лише лякає (відштовхує), лисицю — кусає сильніше
				float dmg = in instanceof Fox ? 2F : in instanceof Player ? 1F : 0F;
				if (dmg > 0)
					in.hurt(damageSources().mobAttack(this), dmg);
				Vec3 push = in.position().subtract(position()).multiply(1, 0, 1).normalize();
				in.push(push.x * .5, .15, push.z * .5);
				l.playSound(null, this, SoundEvents.CAT_HISS, SoundSource.NEUTRAL, .8F, .7F);
				l.playSound(null, this, SoundEvents.PARROT_FLY, SoundSource.NEUTRAL, .6F, .8F);
			} else
				getNavigation().moveTo(in, 1.05);
		} else if (s == LUNGE && stateT <= 0)
			setState(WINGS, 0);
	}

	private void calmDown() {
		intruder = null;
		guardT = 0;
		int s = state();
		if (s == NECK || s == HISS || s == WINGS || s == LUNGE)
			setState(NONE, 0);
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		boolean r = super.hurt(src, amount);
		if (r && level() instanceof ServerLevel l && isAlive() && src.getEntity() instanceof LivingEntity a) {
			if (goose() && male() && !isBaby()) {
				intruder = a.getUUID();
				guardT = 0;
				setState(WINGS, 0);
			} else if (wild())
				takeOff(l, a.position(), true);
		}
		return r;
	}

	// ------------------------------------------------------------------ збереження

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (coop != null)
			tag.putLong("Coop", coop.asLong());
		if (water != null)
			tag.putLong("Water", water.asLong());
		tag.putLong("EggAt", nextEgg);
		tag.putInt("Look", entityData.get(LOOK));
		if (mother != null)
			tag.putUUID("Mother", mother);
		tag.put("Trust", trust);
		tag.putInt("Migrate", migrateCd);
		if (flyTo != null) {
			tag.putDouble("FlyX", flyTo.x);
			tag.putDouble("FlyY", flyTo.y);
			tag.putDouble("FlyZ", flyTo.z);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Coop"))
			coop = BlockPos.of(tag.getLong("Coop"));
		if (tag.contains("Water"))
			water = BlockPos.of(tag.getLong("Water"));
		nextEgg = tag.contains("EggAt") ? tag.getLong("EggAt") : -1;
		if (tag.contains("Look"))
			entityData.set(LOOK, tag.getInt("Look"));
		mother = tag.hasUUID("Mother") ? tag.getUUID("Mother") : null;
		trust = tag.getCompound("Trust");
		migrateCd = tag.getInt("Migrate");
		// перерваний політ після перезавантаження — сідає, а не висить у повітрі
		if (tag.contains("FlyX")) {
			setNoGravity(false);
			flyTo = null;
		}
	}

	private final class Routine extends Goal {
		private int delay;

		Routine() {
			setFlags(java.util.EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			return coop != null && water != null && level().isLoaded(coop) && level().isLoaded(water) && intruder == null && !isBaby() && state() == NONE;
		}

		@Override
		public boolean canContinueToUse() {
			return canUse();
		}

		@Override
		public void tick() {
			int hour = Village.hour(level());
			if (hour < 7 || hour >= 17) {
				if (blockPosition().closerThan(coop, 1.8)) {
					getNavigation().stop();
					return;
				}
				moveTowards(coop, .9);
				return;
			}
			if (--delay <= 0 || swimTarget == null) {
				delay = 30 + random.nextInt(65);
				BlockPos q = water.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
				swimTarget = level().getFluidState(q).is(FluidTags.WATER) ? q : water;
			}
			moveTowards(swimTarget, .87);
		}

		private void moveTowards(BlockPos target, double speed) {
			if (blockPosition().closerThan(target, 1.5) && !isInWater())
				return;
			if (isInWater()) {
				Vec3 velocity = getDeltaMovement();
				Vec3 direction = Vec3.atCenterOf(target).subtract(position());
				double y = level().getFluidState(BlockPos.containing(getX(), getY() + .48, getZ())).is(FluidTags.WATER) ? .075 : -.012;
				setDeltaMovement(velocity.x * .7 + Mth.clamp(direction.x * .055, -.105, .105), direction.y > .6 ? .11 : y,
						velocity.z * .7 + Mth.clamp(direction.z * .055, -.105, .105));
				if (direction.horizontalDistanceSqr() > .2) {
					float angle = (float) (Mth.atan2(direction.z, direction.x) * 180 / Math.PI) - 90F;
					setYRot(Mth.approachDegrees(getYRot(), angle, 10));
					yBodyRot = getYRot();
					yHeadRot = getYRot();
				}
			}
			if (tickCount % 12 == 0)
				getNavigation().moveTo(target.getX() + .5, target.getY() + .12, target.getZ() + .5, speed);
		}
	}
}
