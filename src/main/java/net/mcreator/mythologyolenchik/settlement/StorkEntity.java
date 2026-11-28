package net.mcreator.mythologyolenchik.settlement;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.client.model.StorkModel;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.StorkNestBlock;
import net.mcreator.mythologyolenchik.home.MouseEntity;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Білий лелека (беклог #34, З 40–44). Живе біля води, луків, полів і сіл. Більшу частину дня ходить і шукає їжу, полює на
 * жаб і мишей, чистить пір'я, стоїть на одній нозі, сідає на дахи; літає не безперервно — злітає, махає, планерує, сідає.
 * <p>
 * Пара знаходить старе гніздо чи місце на даху сільської хати (лише на сільських будівлях і лише там, де досить місця),
 * поступово зносить гілочки, висиджує яйця, годує пташенят; молоді ростуть, вчаться, відлітають. Згодом відлітає й пара —
 * а гніздо лишається, і до нього повертаються.
 * <p>
 * Тілом керує власний «мозок» (стани з таймерами), а не цілі: так політ і пози переходять плавно. Анімація — у StorkModel.
 */
public class StorkEntity extends Animal {
	public static final int CARRY_NONE = 0, CARRY_TWIG = 1, CARRY_PREY = 2;
	private static final EntityDataAccessor<Integer> DATA_POSE = SynchedEntityData.defineId(StorkEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Byte> DATA_AIR = SynchedEntityData.defineId(StorkEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Byte> DATA_CARRY = SynchedEntityData.defineId(StorkEntity.class, EntityDataSerializers.BYTE);
	private static final EntityDataAccessor<Float> DATA_GROW = SynchedEntityData.defineId(StorkEntity.class, EntityDataSerializers.FLOAT);
	/** Пташеня росте два дні; літати вчиться з 3/4. */
	public static final int CHICK_AGE = -48000;

	// ---------------------------------------------------------------- клієнт: плавні ваги поз
	private final float[] blend = new float[StorkModel.POSES], blendO = new float[StorkModel.POSES];
	private float flap, flapO, phase, phaseO, bank, bankO;

	// ---------------------------------------------------------------- сервер: стан
	private static final int A_IDLE = 0, A_WANDER = 1, A_FORAGE = 2, A_PREEN = 3, A_ONELEG = 4, A_CLATTER = 5, A_HUNT = 6, A_STRIKE = 7, A_SWALLOW = 8, A_FLY = 9,
			A_NEST_SIT = 10, A_NEST_STAND = 11, A_BUILD = 12, A_FEED = 13, A_PICK = 14, A_BEG = 15, A_ALERT = 16, A_PERCH = 17;
	private static final int ON_NONE = 0, ON_GROUND = 1, ON_PERCH = 2, ON_NEST = 3, ON_LEAVE = 4;
	private int act = A_IDLE, actT = 20;
	@Nullable
	private Vec3 flyTo;
	private int onArrive = ON_NONE, flightT, stuckT, burstT;
	private double lastH;
	@Nullable
	private BlockPos nest, perch;
	private int reroutes;
	@Nullable
	private UUID mate, huntId;
	private boolean migrant, chick, leaving, sitter;
	private int hunger, reactCd, clatterSnd;
	@Nullable
	private Vec3 home;

	public StorkEntity(EntityType<? extends StorkEntity> type, Level level) {
		super(type, level);
		setMaxUpStep(0.6F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 10).add(Attributes.MOVEMENT_SPEED, 0.2).add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_POSE, -1);
		entityData.define(DATA_AIR, (byte) 0);
		entityData.define(DATA_CARRY, (byte) 0);
		entityData.define(DATA_GROW, 1F);
	}

	@Override
	protected void registerGoals() {
		// керує «мозок» у customServerAiStep
	}

	// ---------------------------------------------------------------- для моделі

	public float blend(int k, float pt) {
		float v = Mth.lerp(pt, blendO[k], blend[k]);
		return v * v * (3 - 2 * v);
	}

	public float flap(float pt) {
		float v = Mth.lerp(pt, flapO, flap);
		return v * v * (3 - 2 * v);
	}

	public float flapPhase(float pt) {
		return Mth.lerp(pt, phaseO, phase);
	}

	public float bank(float pt) {
		return Mth.lerp(pt, bankO, bank);
	}

	public int carry() {
		return entityData.get(DATA_CARRY);
	}

	public boolean flying() {
		return entityData.get(DATA_AIR) != 0;
	}

	/** 0 — щойно вилупилось, 1 — дорослий. */
	public float growth() {
		return entityData.get(DATA_GROW);
	}

	private void setPose(int pose) {
		if (entityData.get(DATA_POSE) != pose)
			entityData.set(DATA_POSE, pose);
	}

	private void setAir(int a) {
		if (entityData.get(DATA_AIR) != a)
			entityData.set(DATA_AIR, (byte) a);
	}

	private void setCarry(int c) {
		entityData.set(DATA_CARRY, (byte) c);
	}

	// ---------------------------------------------------------------- тік

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide)
			clientAnim();
	}

	private void clientAnim() {
		System.arraycopy(blend, 0, blendO, 0, blend.length);
		int pose = entityData.get(DATA_POSE);
		int air = entityData.get(DATA_AIR);
		for (int k = 0; k < blend.length; k++) {
			float target = k == StorkModel.FLY ? (air != 0 ? 1 : 0) : air != 0 ? 0 : k == pose ? 1 : 0;
			float sp = k == StorkModel.FLY ? 0.07F : k == StorkModel.SIT ? 0.05F : 0.085F;
			blend[k] += Mth.clamp(target - blend[k], -sp, sp);
		}
		flapO = flap;
		flap += Mth.clamp((air == 1 ? 1F : 0F) - flap, -0.05F, 0.06F);
		phaseO = phase;
		phase += 0.36F * (0.35F + 0.65F * flap);
		if (phase > Mth.TWO_PI * 64) {
			phase -= Mth.TWO_PI * 64;
			phaseO -= Mth.TWO_PI * 64;
		}
		bankO = bank;
		float turn = Mth.wrapDegrees(getYRot() - yRotO);
		float tb = air != 0 ? Mth.clamp(turn * 0.07F, -0.55F, 0.55F) : 0;
		bank += (tb - bank) * 0.12F;
		// пір'їнка, коли махає низько над землею
		if (air == 1 && random.nextInt(60) == 0)
			level().addParticle(ParticleTypes.WHITE_ASH, getX(), getY() + 0.6, getZ(), 0, -0.02, 0);
	}

	@Override
	public void travel(Vec3 in) {
		if (flying()) {
			move(MoverType.SELF, getDeltaMovement());
			calculateEntityAnimation(false);
			return;
		}
		super.travel(in);
	}

	@Override
	public boolean causeFallDamage(float d, float m, DamageSource s) {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	protected void pushEntities() {
	}

	@Override
	public boolean isFood(ItemStack st) {
		return false;
	}

	@Nullable
	@Override
	public AgeableMob getBreedOffspring(ServerLevel l, AgeableMob other) {
		return null;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return migrant && d > 128 * 128;
	}

	// ---------------------------------------------------------------- мозок

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel l))
			return;
		if (tickCount % 100 == 0)
			entityData.set(DATA_GROW, isBaby() ? Mth.clamp(1F + getAge() / (float) -CHICK_AGE, 0F, 1F) : 1F);
		if (reactCd > 0)
			reactCd--;
		if (flying())
			fly(l);
		else
			ground(l);
		if (act == A_CLATTER && clatterSnd-- <= 0) {
			clatterSnd = 2;
			l.playSound(null, blockPosition(), SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.NEUTRAL, 0.45F, 1.6F + random.nextFloat() * 0.5F);
		}
		if (tickCount % 40 == 13)
			village(l);
	}

	private void ground(ServerLevel l) {
		if (isInWater() && !chick) {
			takeOff(position().add(random.nextGaussian() * 6, 3, random.nextGaussian() * 6), ON_GROUND);
			return;
		}
		// застрягла на кроні дерева (не гніздо, не дах) — злітає вгору й униз, на луг
		if (!chick && tickCount % 10 == 0 && act != A_PERCH && !atNest()) {
			BlockState under = l.getBlockState(BlockPos.containing(getX(), getY() - 0.2, getZ()));
			if (under.is(BlockTags.LEAVES) || under.is(BlockTags.LOGS) && !onGround() || l.getBlockState(blockPosition()).is(BlockTags.LEAVES)) {
				Vec3 g = groundNear(l, blockPosition(), 16);
				takeOff(g != null ? g : meadow(l), ON_GROUND);
				setDeltaMovement(0, 0.3, 0);
				return;
			}
		}
		// на даху чи в гнізді — тримається місця (не сходить із краю)
		if ((act == A_NEST_SIT || act == A_NEST_STAND || act == A_BUILD || act == A_FEED || act == A_BEG || act == A_PERCH) && home != null && distanceToSqr(home) < 2.5) {
			getNavigation().stop();
			setDeltaMovement(getDeltaMovement().multiply(0, 1, 0));
			if (distanceToSqr(home) > 0.02)
				setPos(Mth.lerp(0.25, getX(), home.x), getY(), Mth.lerp(0.25, getZ(), home.z));
		}
		if (act == A_HUNT)
			hunt(l);
		else if (act == A_FORAGE && getNavigation().isDone() && random.nextInt(25) == 0)
			step(2.5, 0.45);
		else if (act == A_WANDER && getNavigation().isDone())
			actT = Math.min(actT, 5);
		if (act == A_ALERT) {
			Player p = l.getNearestPlayer(this, 12);
			if (p != null)
				getLookControl().setLookAt(p, 20, 20);
		}
		if (--actT > 0)
			return;
		finish(l);
		decide(l);
	}

	private void step(double r, double speed) {
		Vec3 t = position().add(random.nextGaussian() * r, 0, random.nextGaussian() * r);
		getNavigation().moveTo(t.x, t.y, t.z, speed);
	}

	/** Дія скінчилась — наслідки (принесена гілочка, нагодовані пташенята…). */
	private void finish(ServerLevel l) {
		switch (act) {
			case A_PICK -> {
				setCarry(CARRY_TWIG);
				l.playSound(null, blockPosition(), SoundEvents.BAMBOO_SAPLING_BREAK, SoundSource.NEUTRAL, 0.5F, 1.2F);
			}
			case A_BUILD -> {
				setCarry(CARRY_NONE);
				if (nest != null && l.getBlockState(nest).getBlock() instanceof StorkNestBlock) {
					BlockState st = l.getBlockState(nest);
					int s = st.getValue(StorkNestBlock.STAGE);
					StorkNests.Nest n = StorkNests.get(l).at(nest);
					if (s < 3)
						l.setBlock(nest, st.setValue(StorkNestBlock.STAGE, s + 1), 3);
					else if (n != null)
						n.trips++;
					l.playSound(null, nest, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 0.8F, 0.8F);
					l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.OAK_LEAVES.defaultBlockState()), nest.getX() + 0.5, nest.getY() + 0.3, nest.getZ() + 0.5, 6, 0.3,
							0.1, 0.3, 0.02);
					StorkNests.get(l).setDirty();
				}
			}
			case A_FEED -> {
				setCarry(CARRY_NONE);
				for (StorkEntity c : chicks(l)) {
					c.hunger = 0;
					c.ageUp(60, false);
				}
			}
			case A_STRIKE -> eat(l);
			default -> {
			}
		}
	}

	private void decide(ServerLevel l) {
		int h = Village.hour(l);
		boolean night = h >= 20 || h < 5;
		if (migrant) {
			if (flyTo == null)
				discard();
			return;
		}
		if (chick) {
			chickLife(l);
			return;
		}
		if (leaving) {
			Vec3 away = position().add(Math.cos(getId()) * 220, 30, Math.sin(getId()) * 220);
			migrant = true;
			takeOff(away, ON_LEAVE);
			return;
		}
		pairUp(l);
		StorkNests.Nest n = nest == null ? null : StorkNests.get(l).at(nest);
		if (nest != null && (n == null || !StorkNests.get(l).valid(l, n) || !(l.getBlockState(nest).getBlock() instanceof StorkNestBlock))) {
			nest = null;
			n = null;
		}
		if (nest == null && mate != null && !night)
			findNest(l);
		n = nest == null ? null : StorkNests.get(l).at(nest);
		// приніс щось — до гнізда
		if (carry() == CARRY_TWIG && nest != null) {
			if (!atNest())
				goNest(l);
			else
				start(A_BUILD, 50, StorkModel.BOW);
			return;
		}
		if (carry() == CARRY_PREY) {
			if (nest != null && !chicks(l).isEmpty()) {
				if (!atNest())
					goNest(l);
				else {
					start(A_FEED, 60, StorkModel.BOW);
					for (StorkEntity c : chicks(l))
						c.start(A_BEG, 60, StorkModel.BEG);
				}
			} else {
				setCarry(CARRY_NONE);
				start(A_SWALLOW, 25, StorkModel.ALERT);
			}
			return;
		}
		if (n != null) {
			nestLife(l, n, night);
			return;
		}
		if (night) {
			// ночує на даху в селі або стоїть на одній нозі на мілині
			if (perch == null && random.nextInt(2) == 0)
				perch = roof(l);
			if (perch != null && !onPerch()) {
				takeOff(Vec3.atBottomCenterOf(perch), ON_PERCH);
				return;
			}
			start(onPerch() ? A_PERCH : A_ONELEG, 400, StorkModel.ONELEG);
			return;
		}
		perch = null;
		dayLife(l);
	}

	private void dayLife(ServerLevel l) {
		if (onPerch()) {
			// з даху — злітає на луг
			int r = random.nextInt(10);
			if (r < 4) {
				start(A_PERCH, 120 + random.nextInt(200), r < 2 ? StorkModel.ONELEG : StorkModel.PREEN);
				return;
			}
			takeOff(meadow(l), ON_GROUND);
			return;
		}
		Vec3 m = home;
		if (m != null && distanceToSqr(m) > 40 * 40) {
			takeOff(meadow(l), ON_GROUND);
			return;
		}
		Entity prey = preyNear(l, 10);
		if (prey != null && random.nextInt(3) == 0) {
			huntId = prey.getUUID();
			start(A_HUNT, 200, StorkModel.ALERT);
			return;
		}
		Player p = l.getNearestPlayer(this, 7);
		if (p != null && !p.isShiftKeyDown() && !p.isSpectator()) {
			if (p.distanceToSqr(this) < 9) {
				takeOff(position().add(position().subtract(p.position()).normalize().scale(14)).add(0, 2, 0), ON_GROUND);
				return;
			}
			start(A_ALERT, 40, StorkModel.ALERT);
			return;
		}
		int r = random.nextInt(100);
		if (r < 42) {
			start(A_FORAGE, 160 + random.nextInt(240), StorkModel.FORAGE);
			step(3, 0.45);
		} else if (r < 56) {
			start(A_WANDER, 100, -1);
			step(8, 0.6);
		} else if (r < 68)
			start(A_PREEN, 80 + random.nextInt(120), StorkModel.PREEN);
		else if (r < 77)
			start(A_ONELEG, 200 + random.nextInt(300), StorkModel.ONELEG);
		else if (r < 85)
			start(A_IDLE, 40 + random.nextInt(60), -1);
		else if (r < 88)
			start(A_CLATTER, 30, StorkModel.CLATTER);
		else if (r < 94) {
			BlockPos roof = roof(l);
			if (roof != null) {
				perch = roof;
				takeOff(Vec3.atBottomCenterOf(roof), ON_PERCH);
			} else
				takeOff(meadow(l), ON_GROUND);
		} else
			takeOff(meadow(l), ON_GROUND);
	}

	/** Життя біля свого гнізда: будувати, висиджувати, годувати, ночувати. */
	private void nestLife(ServerLevel l, StorkNests.Nest n, boolean night) {
		BlockState st = l.getBlockState(nest);
		int stage = st.getValue(StorkNestBlock.STAGE);
		long now = l.getGameTime();
		List<StorkEntity> chicks = chicks(l);
		StorkEntity m = mateEntity(l);
		// яйця: коли гніздо готове й обоє поруч зранку
		if (stage == 3 && n.laid < 0 && chicks.isEmpty() && n.leftDay < 0 && n.trips >= 0 && sitter && atNest() && !night && st.getValue(StorkNestBlock.EGGS) == 0
				&& random.nextInt(3) == 0) {
			int eggs = 2 + random.nextInt(3);
			l.setBlock(nest, st.setValue(StorkNestBlock.EGGS, eggs), 3);
			n.laid = now;
			StorkNests.get(l).setDirty();
		}
		// вилуплення через добу
		st = l.getBlockState(nest);
		if (n.laid >= 0 && now - n.laid > 24000 && st.getValue(StorkNestBlock.EGGS) > 0) {
			int k = st.getValue(StorkNestBlock.EGGS);
			l.setBlock(nest, st.setValue(StorkNestBlock.EGGS, 0), 3);
			for (int i = 0; i < k - (random.nextInt(3) == 0 ? 1 : 0); i++) {
				StorkEntity c = SettlementContent.stork.create(l);
				if (c == null)
					continue;
				c.setAge(CHICK_AGE);
				c.chick = true;
				c.nest = nest;
				c.home = nestSpot(nest, i + 2);
				c.moveTo(c.home.x, c.home.y, c.home.z, random.nextFloat() * 360, 0);
				c.setPersistenceRequired();
				c.start(A_NEST_SIT, 100, StorkModel.SIT);
				l.addFreshEntity(c);
			}
			l.playSound(null, nest, SoundEvents.TURTLE_EGG_HATCH, SoundSource.NEUTRAL, 0.7F, 1.4F);
			n.laid = -1;
			n.chicks = k;
			StorkNests.get(l).setDirty();
			chicks = chicks(l);
		}
		// пташенята виросли й полетіли — сезон скінчився: гніздо лишається, пара відлітає
		if (n.chicks > 0 && chicks.isEmpty() && n.laid < 0) {
			n.chicks = 0;
			n.leftDay = Village.day(l);
			n.a = n.b = null;
			StorkNests.get(l).setDirty();
			leaving = true;
			if (m != null)
				m.leaving = true;
			start(A_CLATTER, 30, StorkModel.CLATTER);
			return;
		}
		boolean eggs = st.getValue(StorkNestBlock.EGGS) > 0;
		boolean mateHome = m != null && m.atNest() && !m.flying();
		if (night) {
			if (!atNest()) {
				goNest(l);
				return;
			}
			start(eggs || !chicks.isEmpty() ? (sitter ? A_NEST_SIT : A_NEST_STAND) : A_NEST_STAND, 300, eggs && sitter || !chicks.isEmpty() && sitter ? StorkModel.SIT : StorkModel.ONELEG);
			return;
		}
		// будує: носить гілочки, доки гніздо не готове (і ще кілька — підновити старе)
		if (stage < 3 || n.trips < 2 && n.laid < 0 && chicks.isEmpty() && n.chicks == 0) {
			if (atNest() && random.nextInt(4) == 0) {
				start(A_NEST_STAND, 60, mateHome && random.nextInt(2) == 0 ? StorkModel.CLATTER : StorkModel.PREEN);
				if (mateHome && entityData.get(DATA_POSE) == StorkModel.CLATTER)
					act = A_CLATTER;
				return;
			}
			Vec3 g = groundNear(l, nest, 22);
			if (distanceToSqr(g) > 9)
				takeOff(g, ON_GROUND);
			else {
				start(A_PICK, 50 + random.nextInt(40), StorkModel.FORAGE);
			}
			return;
		}
		// висиджує: один сидить, другий годується; часом міняються (з клекотом)
		if (eggs || !chicks.isEmpty()) {
			boolean hungry = false;
			for (StorkEntity c : chicks)
				hungry |= c.hunger > 600;
			boolean stay = sitter && (!mateHome || random.nextInt(5) != 0) || mate == null && eggs;
			if (stay && !(hungry && !mateHome && !chicks.isEmpty() && random.nextInt(3) == 0)) {
				if (!atNest()) {
					goNest(l);
					return;
				}
				start(chicks.isEmpty() ? A_NEST_SIT : A_NEST_STAND, 200 + random.nextInt(200), chicks.isEmpty() ? StorkModel.SIT : random.nextInt(3) == 0 ? StorkModel.PREEN : -1);
				return;
			}
			if (atNest() && mateHome && random.nextInt(3) == 0) {
				// зміна варти: обоє клекочуть
				start(A_CLATTER, 40, StorkModel.CLATTER);
				m.start(A_CLATTER, 40, StorkModel.CLATTER);
				if (sitter && m.mate != null) {
					sitter = false;
					m.sitter = true;
				}
				return;
			}
			// по їжу для малих
			if (!chicks.isEmpty() && hungry) {
				Entity prey = preyNear(l, 14);
				if (prey != null && !flying() && distanceToSqr(prey) < 14 * 14) {
					huntId = prey.getUUID();
					start(A_HUNT, 220, StorkModel.ALERT);
					return;
				}
				Vec3 g = groundNear(l, nest, 26);
				if (distanceToSqr(g) > 25) {
					takeOff(g, ON_GROUND);
					return;
				}
				start(A_PICK, 60 + random.nextInt(60), StorkModel.FORAGE);
				// у траві — коник, хробак, жабеня: несе малим
				act = A_FORAGE;
				actT = 80;
				setCarry(random.nextInt(2) == 0 ? CARRY_PREY : CARRY_NONE);
				return;
			}
		}
		// звичайний день біля гнізда
		if (atNest() && random.nextInt(3) == 0) {
			start(A_NEST_STAND, 100 + random.nextInt(140), random.nextInt(3) == 0 ? StorkModel.ONELEG : StorkModel.PREEN);
			return;
		}
		if (!atNest() && distanceToSqr(Vec3.atCenterOf(nest)) > 48 * 48) {
			goNest(l);
			return;
		}
		home = null;
		dayLife(l);
		home = Vec3.atCenterOf(nest);
	}

	private void chickLife(ServerLevel l) {
		hunger += actT <= 0 ? 100 : 0;
		if (nest == null || !(l.getBlockState(nest).getBlock() instanceof StorkNestBlock)) {
			chick = false;
			return;
		}
		float g = growth();
		if (getAge() >= 0) {
			// виросло: відлітає своїм шляхом
			chick = false;
			migrant = true;
			takeOff(position().add(random.nextGaussian() * 200, 30, random.nextGaussian() * 200), ON_LEAVE);
			return;
		}
		if (home == null)
			home = nestSpot(nest, 2 + (getId() & 3));
		if (g > 0.75F && random.nextInt(4) == 0) {
			// вчиться: стоїть на краю гнізда й махає крилами
			start(A_BEG, 40, StorkModel.BEG);
			l.playSound(null, blockPosition(), SoundEvents.PARROT_FLY, SoundSource.NEUTRAL, 0.3F, 1.3F);
			return;
		}
		if (hunger > 600 && random.nextInt(2) == 0) {
			start(A_BEG, 40, StorkModel.BEG);
			return;
		}
		start(A_NEST_SIT, 100 + random.nextInt(100), g > 0.45F && random.nextInt(2) == 0 ? -1 : StorkModel.SIT);
		act = A_NEST_SIT;
	}

	void start(int a, int t, int pose) {
		act = a;
		actT = t;
		setPose(pose);
		if (a != A_WANDER && a != A_FORAGE && a != A_HUNT)
			getNavigation().stop();
	}

	// ---------------------------------------------------------------- полювання

	@Nullable
	private Entity preyNear(ServerLevel l, double r) {
		List<LivingEntity> ls = l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r, 3, r),
				e -> e.isAlive() && (e instanceof Frog f && !f.isBaby() || e instanceof MouseEntity || e instanceof net.mcreator.mythologyolenchik.hut.HutSnakeEntity sn && sn.wild()) && hasLineOfSight(e) && !e.isInWater());
		LivingEntity best = null;
		for (LivingEntity e : ls)
			if (best == null || e.distanceToSqr(this) < best.distanceToSqr(this))
				best = e;
		return best;
	}

	private void hunt(ServerLevel l) {
		Entity t = huntId == null ? null : l.getEntity(huntId);
		if (t == null || !t.isAlive() || t.distanceToSqr(this) > 18 * 18) {
			// сховалась — лелека ще трохи вдивляється й іде собі
			huntId = null;
			start(A_IDLE, 30, StorkModel.ALERT);
			return;
		}
		getLookControl().setLookAt(t, 30, 30);
		double d = t.distanceToSqr(this);
		if (d < 2.6) {
			start(A_STRIKE, 8, StorkModel.BOW);
			return;
		}
		// підкрадається повільно, потім — швидкий крок
		if (tickCount % 10 == 0)
			getNavigation().moveTo(t, d < 16 ? 0.9 : 0.5);
	}

	private void eat(ServerLevel l) {
		Entity t = huntId == null ? null : l.getEntity(huntId);
		huntId = null;
		if (t == null || !t.isAlive() || t.distanceToSqr(this) > 4.5) {
			start(A_IDLE, 20, StorkModel.ALERT);
			return;
		}
		l.sendParticles(ParticleTypes.POOF, t.getX(), t.getY() + 0.1, t.getZ(), 3, 0.1, 0.05, 0.1, 0.01);
		l.playSound(null, t.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.5F, 1.4F);
		t.discard();
		boolean chicks = nest != null && !chicks(l).isEmpty();
		if (chicks && random.nextInt(4) != 0) {
			setCarry(CARRY_PREY);
			start(A_IDLE, 10, StorkModel.ALERT);
		} else
			start(A_SWALLOW, 25, StorkModel.ALERT);
	}

	// ---------------------------------------------------------------- політ

	/** Злітає (короткий розгін, сильні махи) і летить до цілі. */
	void takeOff(Vec3 to, int arrive) {
		getNavigation().stop();
		flyTo = to;
		onArrive = arrive;
		flightT = 0;
		stuckT = 0;
		reroutes = 0;
		burstT = 40;
		lastH = Double.MAX_VALUE;
		setNoGravity(true);
		setAir(1);
		setPose(-1);
		act = A_FLY;
		home = null;
		Vec3 dir = to.subtract(position()).multiply(1, 0, 1);
		dir = dir.lengthSqr() < 1e-3 ? Vec3.ZERO : dir.normalize();
		setDeltaMovement(dir.scale(0.08).add(0, 0.28, 0));
		playSound(SoundEvents.PARROT_FLY, 0.7F, 0.55F);
	}

	private void fly(ServerLevel l) {
		flightT++;
		if (flyTo == null) {
			land(l);
			return;
		}
		Vec3 pos = position();
		double dx = flyTo.x - pos.x, dz = flyTo.z - pos.z;
		double h = Math.sqrt(dx * dx + dz * dz);
		Vec3 dir = h < 1e-3 ? Vec3.ZERO : new Vec3(dx / h, 0, dz / h);
		double gHere = top(l, pos.x, pos.z), gAhead = gHere, near = gHere;
		// дивиться вперед: дерево чи хата на шляху — набирає висоту завчасно
		for (double s : new double[]{1.5, 3, 5, 7, 10}) {
			if (s > h + 1.5)
				break;
			double g = top(l, pos.x + dir.x * s, pos.z + dir.z * s);
			gAhead = Math.max(gAhead, g);
			if (s <= 5)
				near = Math.max(near, g);
		}
		boolean wall = near > pos.y - 0.3 && h > 1.5; // перешкода прямо перед дзьобом
		double cruise = Math.max(gHere, gAhead) + (migrant ? 24 : 9);
		double wantY;
		if (onArrive == ON_LEAVE)
			wantY = cruise;
		else if (h > 16)
			wantY = Math.max(cruise, flyTo.y + 3);
		else
			wantY = Math.max(flyTo.y + h * 0.42, h > 2.5 ? Math.max(gHere, gAhead) + 1.6 : flyTo.y);
		if (wall)
			wantY = Math.max(wantY, near + 1.8);
		double vy = Mth.clamp((wantY - pos.y) * 0.07, -0.16, wall ? 0.3 : 0.2);
		double speed = h > 8 ? (migrant ? 0.42 : 0.36) : Math.max(0.06, h * 0.045);
		if (wall)
			speed *= 0.3; // пригальмовує й здіймається, а не таранить крону
		Vec3 want = dir.scale(speed).add(0, vy, 0);
		Vec3 v = getDeltaMovement();
		v = v.add(want.subtract(v).scale(wall ? 0.25 : h > 8 ? 0.06 : 0.14));
		if (horizontalCollision) {
			// уперлася: відступає назад і вгору, а не б'ється об гілля
			v = new Vec3(-dir.x * 0.08, 0.22, -dir.z * 0.08);
			stuckT += 4;
			burstT = Math.max(burstT, 20);
		}
		if (verticalCollision && v.y > 0 && !onGround()) {
			// над головою листя — виходить убік, на відкрите
			v = new Vec3(-dir.x * 0.15 + (random.nextFloat() - 0.5) * 0.2, -0.05, -dir.z * 0.15 + (random.nextFloat() - 0.5) * 0.2);
			stuckT += 2;
		}
		setDeltaMovement(v);
		// поворот плавний, як у великого птаха
		if (v.horizontalDistanceSqr() > 1e-4) {
			float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90F;
			float ny = Mth.approachDegrees(getYRot(), yaw, 6F);
			setYRot(ny);
			yBodyRot = ny;
			yHeadRot = ny;
		}
		setXRot((float) Mth.clamp(-v.y * 90, -20, 20));
		// махає на розгоні, наборі висоти й посадці; на рівному й зниженні — планерує
		boolean flapNow = burstT > 0 || v.y > 0.03 || h < 5 || speed - v.horizontalDistance() > 0.08;
		if (burstT > 0)
			burstT--;
		else if (!flapNow && random.nextInt(160) == 0)
			burstT = 25 + random.nextInt(20);
		setAir(flapNow ? 1 : 2);
		if (flapNow && tickCount % 17 == 0)
			playSound(SoundEvents.PARROT_FLY, 0.35F, 0.5F);
		if (stuckT > 60 && onArrive != ON_LEAVE && onArrive != ON_NEST && reroutes < 3) {
			// ціль за деревами недосяжна — шукає інше відкрите місце
			reroutes++;
			stuckT = 0;
			Vec3 alt = groundNear(l, BlockPos.containing(flyTo), 18);
			flyTo = alt != null ? alt : position().add(-dir.x * 12, 6, -dir.z * 12);
			return;
		}
		if (h < 0.7 && Math.abs(pos.y - flyTo.y) < 0.8 || flightT > 1600 || stuckT > 80) {
			if (onArrive == ON_LEAVE) {
				discard();
				return;
			}
			land(l);
			return;
		}
		if (h > lastH - 0.01 && h < 3)
			stuckT++;
		lastH = h;
	}

	private double top(ServerLevel l, double x, double z) {
		BlockPos p = BlockPos.containing(x, 0, z);
		if (!l.isLoaded(p))
			return getY();
		return l.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX(), p.getZ());
	}

	private void land(ServerLevel l) {
		Vec3 t = flyTo;
		int arrive = onArrive;
		flyTo = null;
		setNoGravity(false);
		setAir(0);
		setXRot(0);
		setDeltaMovement(Vec3.ZERO);
		if (t != null && distanceToSqr(t) < 1.5) {
			Vec3 old = position();
			setPos(t.x, t.y, t.z);
			if (!l.noCollision(this))
				setPos(old.x, old.y, old.z);
		}
		playSound(SoundEvents.PARROT_FLY, 0.5F, 0.7F);
		switch (arrive) {
			case ON_NEST -> {
				home = nest != null ? nestSpot(nest, sitter ? 0 : 1) : null;
				StorkEntity m = mateEntity(l);
				if (m != null && m.atNest()) {
					// зустріч у гнізді: обоє закидають голови й клекочуть
					start(A_CLATTER, 45, StorkModel.CLATTER);
					m.start(A_CLATTER, 45, StorkModel.CLATTER);
				} else
					start(A_NEST_STAND, 20, -1);
			}
			case ON_PERCH -> {
				home = position();
				start(A_PERCH, 40, -1);
			}
			default -> {
				home = null;
				start(A_IDLE, 15 + random.nextInt(20), -1);
			}
		}
	}

	// ---------------------------------------------------------------- гніздо й пара

	private boolean atNest() {
		return nest != null && !flying() && Math.abs(getX() - (nest.getX() + 0.5)) < 1.1 && Math.abs(getZ() - (nest.getZ() + 0.5)) < 1.1
				&& Math.abs(getY() - nest.getY()) < 1.2;
	}

	private boolean onPerch() {
		return perch != null && !flying() && distanceToSqr(Vec3.atBottomCenterOf(perch)) < 2.5;
	}

	private void goNest(ServerLevel l) {
		if (nest == null)
			return;
		takeOff(nestSpot(nest, sitter ? 0 : 1), ON_NEST);
	}

	/** Де стоїть у гнізді: перший — ближче до середини, другий — збоку, пташенята — кружечком. */
	Vec3 nestSpot(BlockPos n, int slot) {
		BlockState ns = level().getBlockState(n);
		double y = n.getY() + 0.22 - (ns.getBlock() instanceof StorkNestBlock && ns.getValue(StorkNestBlock.LOW) ? 0.5 : 0);
		return switch (slot) {
			case 0 -> new Vec3(n.getX() + 0.45, y, n.getZ() + 0.55);
			case 1 -> new Vec3(n.getX() + 0.7, y, n.getZ() + 0.3);
			case 2 -> new Vec3(n.getX() + 0.35, y, n.getZ() + 0.35);
			case 3 -> new Vec3(n.getX() + 0.65, y, n.getZ() + 0.4);
			case 4 -> new Vec3(n.getX() + 0.4, y, n.getZ() + 0.68);
			default -> new Vec3(n.getX() + 0.62, y, n.getZ() + 0.66);
		};
	}

	@Nullable
	private StorkEntity mateEntity(ServerLevel l) {
		return mate != null && l.getEntity(mate) instanceof StorkEntity s && s.isAlive() ? s : null;
	}

	private List<StorkEntity> chicks(ServerLevel l) {
		if (nest == null)
			return List.of();
		BlockPos n = nest;
		return l.getEntitiesOfClass(StorkEntity.class, new AABB(n).inflate(3, 2, 3), s -> s.chick && n.equals(s.nest) && s.isAlive());
	}

	/** Самотній дорослий шукає пару неподалік. */
	private void pairUp(ServerLevel l) {
		if (mate != null) {
			if (mateEntity(l) == null && tickCount > 1200 && random.nextInt(20) == 0 && l.isLoaded(blockPosition())) {
				// пара зникла (відлетіла) — колись знайде іншу
				mate = null;
			}
			return;
		}
		if (isBaby() || migrant || tickCount % 3 != 0)
			return;
		for (StorkEntity o : l.getEntitiesOfClass(StorkEntity.class, getBoundingBox().inflate(28, 10, 28),
				s -> s != this && s.mate == null && !s.isBaby() && !s.chick && !s.migrant && !s.leaving)) {
			mate = o.getUUID();
			o.mate = getUUID();
			sitter = true;
			o.sitter = false;
			if (o.nest != null)
				nest = o.nest;
			else if (nest != null)
				o.nest = nest;
			setPersistenceRequired();
			o.setPersistenceRequired();
			return;
		}
	}

	/** Пара шукає гніздо: старе вільне, наявне в селі, або місце на даху сільської хати. */
	private void findNest(ServerLevel l) {
		StorkNests reg = StorkNests.get(l);
		StorkNests.Nest free = reg.nearestFree(l, blockPosition(), 96);
		BlockPos site = free != null ? free.pos : null;
		if (site == null) {
			SettlementData data = SettlementData.get(l);
			Settlement s = data.near(blockPosition(), 96);
			if (s != null)
				site = Storks.site(l, s, reg, random);
		}
		if (site == null)
			return;
		StorkNests.Nest n = reg.add(site);
		n.a = getUUID();
		n.b = mate;
		n.leftDay = -1;
		n.trips = l.getBlockState(site).getBlock() instanceof StorkNestBlock && l.getBlockState(site).getValue(StorkNestBlock.STAGE) == 3 ? 0 : 2;
		reg.setDirty();
		nest = site;
		StorkEntity m = mateEntity(l);
		if (m != null)
			m.nest = site;
		if (!(l.getBlockState(site).getBlock() instanceof StorkNestBlock))
			l.setBlock(site, DecorBlocks.LELECHE_HNIZDO.defaultBlockState().setValue(StorkNestBlock.STAGE, 0)
					.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)), 3);
	}

	/** Над місцем — небо, і довкола (±2) немає крон вище за 3 блоки: велика птаха сідає лише на простір. */
	private static boolean openSky(ServerLevel l, BlockPos p) {
		if (!l.canSeeSky(p))
			return false;
		for (int dx = -2; dx <= 2; dx += 2)
			for (int dz = -2; dz <= 2; dz += 2)
				if (l.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getX() + dx, p.getZ() + dz) > p.getY() + 3)
					return false;
		return true;
	}

	/** Луг, поле чи берег поблизу (де є трава або мілина). */
	private Vec3 meadow(ServerLevel l) {
		BlockPos c = nest != null ? nest : blockPosition();
		for (int i = 0; i < 12; i++) {
			int r = 10 + random.nextInt(26);
			double a = random.nextDouble() * Mth.TWO_PI;
			BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r)));
			if (!l.isLoaded(p))
				continue;
			BlockState below = l.getBlockState(p.below());
			if ((below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.DIRT) || below.is(Blocks.FARMLAND)) && l.getBlockState(p).canBeReplaced() && l.getFluidState(p).isEmpty()
					&& openSky(l, p)) {
				SettlementData data = SettlementData.get(l);
				Settlement s = data.at(p);
				if (s != null && s.buildingAt(p) >= 0)
					continue;
				return Vec3.atBottomCenterOf(p);
			}
		}
		return position().add(random.nextGaussian() * 8, 0, random.nextGaussian() * 8);
	}

	private Vec3 groundNear(ServerLevel l, BlockPos c, int r) {
		Vec3 best = null;
		for (int i = 0; i < 10 && best == null; i++) {
			BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.offset(random.nextInt(r * 2 + 1) - r, 0, random.nextInt(r * 2 + 1) - r));
			if (!l.isLoaded(p) || p.distSqr(c) < 36)
				continue;
			BlockState below = l.getBlockState(p.below());
			if ((below.is(Blocks.GRASS_BLOCK) || below.is(BlockTags.DIRT)) && l.getFluidState(p).isEmpty() && l.getBlockState(p).canBeReplaced() && openSky(l, p)) {
				SettlementData data = SettlementData.get(l);
				Settlement s = data.at(p);
				if (s == null || s.buildingAt(p) < 0)
					best = Vec3.atBottomCenterOf(p);
			}
		}
		return best != null ? best : meadow(l);
	}

	/** Гребінь даху сільської хати поблизу — посидіти. */
	@Nullable
	private BlockPos roof(ServerLevel l) {
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(blockPosition(), 48);
		if (s == null || s.buildings.isEmpty())
			return null;
		for (int i = 0; i < 4; i++) {
			Building b = s.buildings.get(random.nextInt(s.buildings.size()));
			if (!Village.isHouse(b.type()))
				continue;
			BlockPos r = Storks.ridge(l, b);
			if (r != null && l.getEntitiesOfClass(StorkEntity.class, new AABB(r).inflate(1.5), x -> x != this).isEmpty())
				return r;
		}
		return null;
	}

	// ---------------------------------------------------------------- село

	/** Селяни помічають лелек: дивляться на проліт, діти — на гніздо. */
	private void village(ServerLevel l) {
		if (reactCd > 0 || chick)
			return;
		boolean show = flying() && getY() - top(l, getX(), getZ()) < 22 || atNest();
		if (!show)
			return;
		List<SettlerEntity> ss = l.getEntitiesOfClass(SettlerEntity.class, getBoundingBox().inflate(22, 24, 22),
				x -> !x.ghost() && !x.corpse() && !x.isSleeping() && x.isAlive() && x.hasLineOfSight(this));
		if (ss.isEmpty())
			return;
		reactCd = flying() ? 200 : 500;
		int n = 0;
		for (SettlerEntity s : ss) {
			if (random.nextInt(3) != 0 || n >= 3)
				continue;
			n++;
			s.lookAtFor(this, 50 + random.nextInt(40));
			if (random.nextInt(3) != 0)
				continue;
			if (s.child()) {
				s.gesture(SettlerEntity.G_POINT);
				s.say(atNest() ? pick(random, "Дивіться, лелека в гнізді!", "А в лелеки там маленькі є?", "Лелеко, принеси мені братика!")
						: pick(random, "Лелека летить! Лелека!", "Дивіться, дивіться — лелека!"));
			} else
				s.say(atNest() ? pick(random, "Лелека на хаті — щастя в хаті.", "Вернулися наші лелеки, слава Богу.")
						: pick(random, "Лелеки летять — до тепла.", "О, лелека. Добрий знак.", "Гарно летить, мов пливе."));
		}
	}

	private static String pick(RandomSource r, String... v) {
		return v[r.nextInt(v.length)];
	}

	// ---------------------------------------------------------------- для подій

	/** Зграя чи пара, що прилітає здалеку. */
	void arrive(Vec3 to, boolean flock) {
		migrant = flock;
		setPersistenceRequired();
		takeOff(to, flock ? ON_LEAVE : ON_GROUND);
		setDeltaMovement(to.subtract(position()).multiply(1, 0, 1).normalize().scale(0.35));
	}

	void returnTo(BlockPos n, @Nullable UUID mate, boolean sitter) {
		this.nest = n;
		this.mate = mate;
		this.sitter = sitter;
		setPersistenceRequired();
		takeOff(nestSpot(n, sitter ? 0 : 1), ON_NEST);
		setDeltaMovement(Vec3.atCenterOf(n).subtract(position()).multiply(1, 0, 1).normalize().scale(0.35));
	}

	boolean hasNest() {
		return nest != null;
	}

	String info() {
		return (chick ? "пташеня " : migrant ? "у перельоті " : "") + "дія " + act + (nest != null ? ", гніздо " + nest.toShortString() : "") + (mate != null ? ", у парі" : "")
				+ (sitter ? ", висиджує" : "") + ", ріст " + Math.round(growth() * 100) + "%";
	}

	// ---------------------------------------------------------------- звуки, NBT, спавн

	@Override
	protected SoundEvent getAmbientSound() {
		return null;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.PARROT_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.PARROT_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 0.5F;
	}

	@Override
	protected void playStepSound(BlockPos pos, BlockState st) {
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		boolean r = super.hurt(src, amount);
		if (r && !level().isClientSide && !chick && !flying() && isAlive() && level() instanceof ServerLevel)
			takeOff(position().add(random.nextGaussian() * 20, 6, random.nextGaussian() * 20), ON_GROUND);
		return r;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		if (nest != null)
			t.putLong("Nest", nest.asLong());
		if (mate != null)
			t.putUUID("Mate", mate);
		t.putBoolean("Migrant", migrant);
		t.putBoolean("Chick", chick);
		t.putBoolean("Leaving", leaving);
		t.putBoolean("Sitter", sitter);
		t.putInt("Hunger", hunger);
		t.putInt("Carry", carry());
		if (flyTo != null && !migrant) {
			t.putDouble("FX", flyTo.x);
			t.putDouble("FY", flyTo.y);
			t.putDouble("FZ", flyTo.z);
			t.putInt("FA", onArrive);
		}
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		nest = t.contains("Nest") ? BlockPos.of(t.getLong("Nest")) : null;
		mate = t.hasUUID("Mate") ? t.getUUID("Mate") : null;
		migrant = t.getBoolean("Migrant");
		chick = t.getBoolean("Chick");
		leaving = t.getBoolean("Leaving");
		sitter = t.getBoolean("Sitter");
		hunger = t.getInt("Hunger");
		setCarry(t.getInt("Carry"));
		if (t.contains("FX")) {
			flyTo = new Vec3(t.getDouble("FX"), t.getDouble("FY"), t.getDouble("FZ"));
			onArrive = t.getInt("FA");
			setNoGravity(true);
			setAir(1);
			act = A_FLY;
		}
		if (chick && nest != null)
			home = nestSpot(nest, 2 + (getId() & 3));
	}

	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance d, MobSpawnType reason, @Nullable SpawnGroupData g, @Nullable CompoundTag tag) {
		SpawnGroupData r = super.finalizeSpawn(l, d, reason, g, tag);
		setAge(0);
		return r;
	}

	/** Природний спавн: трава під ногами й вода чи село неподалік. */
	public static boolean canSpawn(EntityType<StorkEntity> type, LevelAccessor l, MobSpawnType reason, BlockPos pos, RandomSource r) {
		if (reason == MobSpawnType.SPAWN_EGG || reason == MobSpawnType.COMMAND)
			return true;
		BlockState below = l.getBlockState(pos.below());
		if (!below.is(Blocks.GRASS_BLOCK) || l.getRawBrightness(pos, 0) < 8)
			return false;
		for (int i = 0; i < 24; i++) {
			BlockPos p = pos.offset(r.nextInt(25) - 12, r.nextInt(5) - 3, r.nextInt(25) - 12);
			// під час генерації світу доступні лише сусідні чанки — за їхні межі не дивимося (інакше падіння сервера)
			if (!l.hasChunkAt(p))
				continue;
			if (l.getFluidState(p).is(FluidTags.WATER))
				return true;
		}
		// біля села (лише під час звичайного спавну; під час генерації світу дані сіл не чіпаємо)
		return l instanceof ServerLevel s && SettlementData.get(s).near(pos, 64) != null;
	}
}
