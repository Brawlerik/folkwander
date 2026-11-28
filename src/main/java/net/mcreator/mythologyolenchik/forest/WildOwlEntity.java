package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import net.mcreator.mythologyolenchik.home.MouseEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Дика сова (ТЗ VII.5). Вдень спить на гнізді-сідалі, у сутінках прокидається, потягується й чистить пір'я,
 * уночі перелітає між сідалами, крутить головою, ухає (сусідки відповідають), безшумно планує й пірнає на мишу
 * чи полівку в траві, накриває здобич крилами, несе в лапах і їсть на сідалі або годує совенят у гнізді.
 * Людину близько — розкриває крила й клацає дзьобом (біля совенят) або перелітає. Совенята жебрають, а з віком
 * перестрибують на гілки й зрештою відлітають шукати свою ділянку.
 */
public final class WildOwlEntity extends PathfinderMob {
	public static final int PERCH = 0, SLEEP = 1, PREEN = 2, STRETCH = 3, HOOT = 4, FLY = 5, DIVE = 6, GRAB = 7, EAT = 8, FEED = 9, BEG = 10,
			ALARM = 11, HOP = 12, STATES = 13;
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(WildOwlEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(WildOwlEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Boolean> CARRY = SynchedEntityData.defineId(WildOwlEntity.class, EntityDataSerializers.BOOLEAN);
	/** Скільки тиків совеня росте до «гілкаря» і до самостійності. */
	static final int BRANCHER = 36000, FLEDGED = 96000;

	public final float[] blend = new float[STATES], blendO = new float[STATES];
	private BlockPos nest, perch;
	private final List<BlockPos> perches = new ArrayList<>();
	private Vec3 goal;
	private Entity prey;
	private BlockPos vole;
	private int stateTime, idle, nextHoot = 400, catches, night = -1, grow, hunger, scanAt;
	private UUID parent;

	public WildOwlEntity(EntityType<? extends PathfinderMob> type, Level level) {
		super(type, level);
		setNoGravity(true);
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 8).add(Attributes.MOVEMENT_SPEED, .2).add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(STATE, PERCH);
		entityData.define(LOOK, 0);
		entityData.define(CARRY, false);
	}

	public int state() {
		return entityData.get(STATE);
	}

	/** Вухата сова (з пір'яними «вушками» й помаранчевими очима) — інакше сіра неясить. */
	public boolean eared() {
		return (entityData.get(LOOK) & 1) != 0;
	}

	public boolean owlet() {
		return (entityData.get(LOOK) & 2) != 0;
	}

	public boolean carrying() {
		return entityData.get(CARRY);
	}

	@Override
	public boolean isBaby() {
		return owlet();
	}

	public void setup(boolean eared, boolean owlet, BlockPos nest) {
		entityData.set(LOOK, (eared ? 1 : 0) | (owlet ? 2 : 0));
		this.nest = nest == null ? null : nest.immutable();
		refreshDimensions();
	}

	public BlockPos nest() {
		return nest;
	}

	private void state(int s, int time) {
		entityData.set(STATE, s);
		stateTime = time;
	}

	public float blend(int k, float pt) {
		return Mth.lerp(pt, blendO[k], blend[k]);
	}

	@Override
	public EntityDimensions getDimensions(Pose pose) {
		return super.getDimensions(pose).scale(owlet() ? .6F : 1);
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (LOOK.equals(key))
			refreshDimensions();
	}

	/** Сова крутить головою до 135° в обидва боки, не повертаючи тіла. */
	@Override
	public int getMaxHeadYRot() {
		return 135;
	}

	@Override
	protected BodyRotationControl createBodyControl() {
		return new BodyRotationControl(this) {
			@Override
			public void clientTick() {
				if (state() == FLY || state() == DIVE)
					super.clientTick();
			}
		};
	}

	@Override
	public boolean causeFallDamage(float d, float m, DamageSource s) {
		return false;
	}

	@Override
	protected void checkFallDamage(double y, boolean onGround, BlockState st, BlockPos pos) {
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	protected void doPush(Entity e) {
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			int s = state();
			for (int k = 0; k < STATES; k++) {
				blendO[k] = blend[k];
				blend[k] = Mth.approach(blend[k], k == s ? 1 : 0, k == DIVE || k == GRAB ? .25F : .1F);
			}
		}
	}

	private static boolean isNight(ServerLevel level) {
		long t = Math.floorMod(level.getDayTime(), 24000);
		return t > 12800 && t < 23200;
	}

	private static boolean dusk(ServerLevel level) {
		long t = Math.floorMod(level.getDayTime(), 24000);
		return t > 12000 && t <= 12800;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level))
			return;
		if (stateTime > 0)
			stateTime--;
		if (owlet()) {
			owletStep(level);
			return;
		}
		if (nest == null && goal != null && state() == FLY) {
			if (flyTo(level, goal, .3))
				return;
			goal = null;
		}
		if (nest == null || tickCount % 200 == 0 && !perchable(level, nest.below())) {
			nest = findNest(level, blockPosition(), 18);
			if (nest == null) {
				if (tickCount > 600)
					discard();
				return;
			}
		}
		if (perches.isEmpty() || tickCount % 2400 == 1)
			scanPerches(level);
		int day = (int) (level.getDayTime() / 24000);
		if (day != night) {
			night = day;
			catches = 0;
		}
		Player near = level.getNearestPlayer(this, 7);
		if (near != null && !near.isCreative() && !near.isSpectator() && threat(level, near))
			return;
		int s = state();
		// пози, що триматимуться до кінця
		if (stateTime > 0 && (s == PREEN || s == STRETCH || s == HOOT || s == EAT || s == FEED || s == GRAB || s == ALARM)) {
			hold();
			if (s == GRAB && stateTime == 1)
				liftPrey(level);
			if (s == EAT && stateTime % 14 == 0)
				level.sendParticles(ParticleTypes.ITEM_SNOWBALL, getX(), getY() + .1, getZ(), 1, .1, .05, .1, .02);
			if (s == FEED && stateTime == 10)
				feedOwlets(level);
			return;
		}
		if (s == EAT || s == FEED) {
			entityData.set(CARRY, false);
			state(PERCH, 0);
		} else if (s == PREEN || s == STRETCH || s == HOOT || s == ALARM)
			state(PERCH, 0);
		boolean dark = isNight(level);
		if (!dark && !dusk(level) || level.isThundering()) {
			roost(level);
			return;
		}
		if (dusk(level)) {
			if (!atNest())
				roost(level);
			else if (s == SLEEP || s == PERCH && random.nextInt(70) == 0)
				state(random.nextBoolean() ? STRETCH : PREEN, random.nextBoolean() ? 50 : 90);
			else
				hold();
			return;
		}
		nightStep(level);
	}

	/** Людина надто близько: біля совенят — погроза крилами, інакше безшумний переліт на інше сідало. */
	private boolean threat(ServerLevel level, Player p) {
		double d = distanceTo(p);
		boolean careful = p.isShiftKeyDown() && !p.isSprinting();
		double reach = careful ? 2.5 : p.isSprinting() ? 7 : 4.5;
		if (d > reach)
			return false;
		getLookControl().setLookAt(p, 60, 40);
		boolean young = nest != null && atNest() && !level.getEntitiesOfClass(WildOwlEntity.class, getBoundingBox().inflate(3), WildOwlEntity::owlet).isEmpty();
		if (young && state() != FLY) {
			if (state() != ALARM) {
				state(ALARM, 50);
				level.playSound(null, blockPosition(), SoundEvents.CAT_HISS, net.minecraft.sounds.SoundSource.NEUTRAL, .5F, 1.6F);
			}
			hold();
			if (stateTime % 9 == 0)
				level.playSound(null, blockPosition(), SoundEvents.WOODEN_BUTTON_CLICK_ON, net.minecraft.sounds.SoundSource.NEUTRAL, .6F, 1.8F);
			return true;
		}
		if (state() != FLY && state() != DIVE) {
			BlockPos far = perches.stream().max(Comparator.comparingDouble(b -> b.distSqr(p.blockPosition()))).orElse(null);
			if (far != null && far.distSqr(p.blockPosition()) > 36) {
				perch = far;
				goal = Vec3.atBottomCenterOf(far);
				prey = null;
				vole = null;
				state(FLY, 0);
			}
		}
		if (state() == FLY && goal != null) {
			flyTo(level, goal, .32);
			return true;
		}
		return false;
	}

	private boolean atNest() {
		return nest != null && position().distanceToSqr(Vec3.atBottomCenterOf(nest)) < .3;
	}

	private void roost(ServerLevel level) {
		prey = null;
		vole = null;
		Vec3 home = Vec3.atBottomCenterOf(nest);
		if (position().distanceToSqr(home) > .09) {
			if (state() != FLY)
				state(FLY, 0);
			flyTo(level, home, .3);
			return;
		}
		hold();
		int s = state();
		if (s == FLY || s == PERCH)
			state(SLEEP, 0);
		else if (s == SLEEP && random.nextInt(900) == 0)
			state(PREEN, 60);
		else if (s == SLEEP && random.nextInt(260) == 0) {
			// зрідка розплющує око й повертає голову, а тоді знову дрімає
			getLookControl().setLookAt(getX() + random.nextGaussian() * 4, getEyeY(), getZ() + random.nextGaussian() * 4);
		}
		if (entityData.get(CARRY))
			state(EAT, 80);
	}

	private void nightStep(ServerLevel level) {
		int s = state();
		if (s == SLEEP)
			state(PERCH, 0);
		if (entityData.get(CARRY)) {
			// здобич — совенятам у гніздо, якщо вони є й голодні, інакше з'їсти на найближчому сідалі
			boolean young = !level.getEntitiesOfClass(WildOwlEntity.class, new net.minecraft.world.phys.AABB(nest).inflate(4), o -> o.owlet() && o.hunger > 2000).isEmpty();
			BlockPos to = young ? nest : nearestPerch();
			Vec3 at = Vec3.atBottomCenterOf(to);
			if (position().distanceToSqr(at) > .09) {
				state(FLY, 0);
				flyTo(level, at, .26);
			} else {
				hold();
				state(young ? FEED : EAT, young ? 50 : 90);
			}
			return;
		}
		if (s == DIVE || prey != null || vole != null) {
			hunt(level);
			return;
		}
		if (s == FLY && goal != null) {
			if (flyTo(level, goal, .27))
				return;
			state(PERCH, 0);
			goal = null;
		}
		hold();
		idle++;
		// голова «сканує» темряву; іноді кивок для оцінки відстані
		if (tickCount % 35 == 0)
			getLookControl().setLookAt(getX() + random.nextGaussian() * 8, getY() - 2 - random.nextInt(4), getZ() + random.nextGaussian() * 8, 30, 30);
		if (--nextHoot <= 0 && !level.isRaining()) {
			hoot(level, true);
			return;
		}
		if (catches < 2 && tickCount >= scanAt) {
			scanAt = tickCount + 30;
			if (findPrey(level))
				return;
		}
		if (idle > 300 + random.nextInt(400) && !perches.isEmpty()) {
			idle = 0;
			BlockPos next = perches.get(random.nextInt(perches.size()));
			if (!next.equals(perch) && next.distSqr(blockPosition()) > 4) {
				perch = next;
				goal = Vec3.atBottomCenterOf(next);
				state(FLY, 0);
			}
		}
	}

	private void hoot(ServerLevel level, boolean start) {
		state(HOOT, 40);
		nextHoot = 900 + random.nextInt(1400);
		Deception.play(level, position(), ForestContent.call, start ? .9F : .75F, eared() ? .6F : .72F + random.nextFloat() * .05F);
		if (start)
			for (WildOwlEntity o : level.getEntitiesOfClass(WildOwlEntity.class, getBoundingBox().inflate(64), o -> o != this && !o.owlet()))
				o.nextHoot = Math.min(o.nextHoot, 40 + random.nextInt(60)); // сусідка відповідає
	}

	private boolean findPrey(ServerLevel level) {
		Entity best = null;
		double bd = 1e9;
		for (Entity e : level.getEntities(this, getBoundingBox().inflate(20, 12, 20), e -> e.isAlive()
				&& (e instanceof MouseEntity || e instanceof Rabbit r && r.isBaby())))
			if (level.canSeeSky(e.blockPosition()) && hasLineOfSight(e) && distanceToSqr(e) < bd) {
				best = e;
				bd = distanceToSqr(e);
			}
		if (best != null) {
			prey = best;
			state(FLY, 0);
			return true;
		}
		// полівки в траві: сова чує шурхіт і пірнає «наосліп» — не кожна спроба вдала
		if (idle > 160 && random.nextInt(9) == 0) {
			for (int i = 0; i < 8; i++) {
				BlockPos c = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, blockPosition().offset(random.nextInt(25) - 12, 0, random.nextInt(25) - 12));
				BlockState g = level.getBlockState(c.below()), here = level.getBlockState(c);
				if ((g.is(BlockTags.DIRT) || g.is(net.minecraft.world.level.block.Blocks.FARMLAND)) && (here.isAir() || here.canBeReplaced())) {
					vole = c;
					state(FLY, 0);
					return true;
				}
			}
		}
		return false;
	}

	private void hunt(ServerLevel level) {
		idle = 0;
		Vec3 target;
		if (prey != null) {
			if (!prey.isAlive() || distanceToSqr(prey) > 900 || prey instanceof MouseEntity m && !level.canSeeSky(m.blockPosition())) {
				prey = null;
				state(PERCH, 0);
				return;
			}
			target = prey.position();
		} else if (vole != null) {
			target = Vec3.atBottomCenterOf(vole);
		} else {
			state(PERCH, 0);
			return;
		}
		double flat = Math.hypot(target.x - getX(), target.z - getZ());
		if (state() != DIVE) {
			// безшумне планування до точки над здобиччю
			Vec3 over = target.add(0, 3.2, 0);
			flyTo(level, over, .3);
			if (flat < 1.8 || position().distanceToSqr(over) < 1.2) {
				state(DIVE, 0);
			}
			return;
		}
		flyTo(level, target, .42);
		if (position().distanceToSqr(target) < .8 || onGround()) {
			// накриває здобич крилами
			state(GRAB, 22);
			setDeltaMovement(Vec3.ZERO);
			boolean caught;
			if (prey != null) {
				caught = true;
				prey.discard();
			} else {
				caught = random.nextInt(10) < 6;
				level.sendParticles(ParticleTypes.POOF, target.x, target.y + .1, target.z, 3, .2, .05, .2, .01);
			}
			level.playSound(null, blockPosition(), SoundEvents.GRASS_BREAK, net.minecraft.sounds.SoundSource.NEUTRAL, .4F, 1.3F);
			if (caught) {
				catches++;
				entityData.set(CARRY, true);
			}
			prey = null;
			vole = null;
		}
	}

	private void liftPrey(ServerLevel level) {
		setDeltaMovement(0, .25, 0);
		state(FLY, 0);
	}

	private void feedOwlets(ServerLevel level) {
		for (WildOwlEntity o : level.getEntitiesOfClass(WildOwlEntity.class, getBoundingBox().inflate(3), WildOwlEntity::owlet)) {
			o.hunger = 0;
			o.state(PERCH, 0);
			break; // одна здобич — одному совеняті
		}
		entityData.set(CARRY, false);
	}

	private void owletStep(ServerLevel level) {
		hunger++;
		grow++;
		if (grow >= FLEDGED) {
			// виросло: стає дорослою совою й летить шукати свою ділянку
			setup(eared(), false, null);
			Vec3 away = new Vec3(random.nextGaussian(), 0, random.nextGaussian()).normalize().scale(40);
			goal = position().add(away).add(0, 8, 0);
			state(FLY, 0);
			return;
		}
		if (nest == null || !level.getBlockState(nest.below()).isSolidRender(level, nest.below()) && !perchable(level, nest.below())) {
			setNoGravity(false);
			return;
		}
		setNoGravity(true);
		WildOwlEntity mother = parent == null ? null : level.getEntity(parent) instanceof WildOwlEntity w ? w : null;
		if (mother == null && tickCount % 100 == 0) {
			mother = level.getEntitiesOfClass(WildOwlEntity.class, new net.minecraft.world.phys.AABB(nest).inflate(24), o -> !o.owlet()).stream().findFirst().orElse(null);
			if (mother != null)
				parent = mother.getUUID();
		}
		int s = state();
		if (s == HOP && goal != null) {
			if (!flyTo(level, goal, .12)) {
				state(PERCH, 0);
				goal = null;
			}
			return;
		}
		hold();
		boolean night = isNight(level);
		if (!night && s != SLEEP && s != ALARM) {
			Vec3 at = Vec3.atBottomCenterOf(nest);
			if (position().distanceToSqr(at) > .5 && grow > BRANCHER) {
				goal = at;
				state(HOP, 0);
			} else
				state(SLEEP, 0);
			return;
		}
		if (night && s == SLEEP)
			state(PERCH, 0);
		// жебрання: голодне совеня сичить, коли бачить дорослу
		if (night && hunger > 2000 && mother != null && distanceToSqr(mother) < 400) {
			getLookControl().setLookAt(mother, 30, 30);
			if (s != BEG)
				state(BEG, 0);
			if (tickCount % 30 == 0)
				level.playSound(null, blockPosition(), SoundEvents.CAT_HISS, net.minecraft.sounds.SoundSource.NEUTRAL, .25F, 1.9F + random.nextFloat() * .2F);
			return;
		}
		if (s == BEG)
			state(PERCH, 0);
		// «гілкар» перестрибує на найближчі гілки, тримаючись гнізда
		if (night && grow > BRANCHER && random.nextInt(900) == 0) {
			for (int i = 0; i < 6; i++) {
				BlockPos c = nest.offset(random.nextInt(5) - 2, random.nextInt(3) - 1, random.nextInt(5) - 2);
				if (perchable(level, c.below()) && level.getBlockState(c).isAir()) {
					goal = Vec3.atBottomCenterOf(c);
					state(HOP, 0);
					break;
				}
			}
		}
		if (tickCount % 50 == 0)
			getLookControl().setLookAt(getX() + random.nextGaussian() * 5, getEyeY() + random.nextGaussian(), getZ() + random.nextGaussian() * 5, 20, 20);
	}

	private void hold() {
		setDeltaMovement(Vec3.ZERO);
	}

	/** Політ до цілі: повертає false, коли сова вже на місці або далі ніяк. */
	private boolean flyTo(ServerLevel level, Vec3 target, double speed) {
		Vec3 move = target.subtract(position());
		double dist = move.length();
		if (dist < .08 || !level.hasChunkAt(BlockPos.containing(target))) {
			hold();
			return false;
		}
		Vec3 step = move.scale(Math.min(dist, speed) / dist);
		if (!level.noCollision(this, getBoundingBox().move(step))) {
			Vec3 up = new Vec3(step.x * .3, .2, step.z * .3);
			if (dist < 1.2 || !level.noCollision(this, getBoundingBox().move(up))) {
				if (dist < 1.2)
					setPos(target);
				hold();
				return false;
			}
			step = up;
		}
		setDeltaMovement(step);
		if (step.horizontalDistanceSqr() > .002) {
			setYRot((float) (Mth.atan2(step.z, step.x) * Mth.RAD_TO_DEG) - 90);
			yBodyRot = getYRot();
			yHeadRot = getYRot();
		}
		return true;
	}

	private BlockPos nearestPerch() {
		BlockPos best = nest;
		for (BlockPos b : perches)
			if (b.distSqr(blockPosition()) < best.distSqr(blockPosition()))
				best = b;
		return best;
	}

	static boolean perchable(Level level, BlockPos pos) {
		BlockState st = level.getBlockState(pos);
		var id = ForgeRegistries.BLOCKS.getKey(st.getBlock());
		boolean post = id != null && id.getPath().equals("sovyne_sidalo");
		return (post || st.is(BlockTags.LOGS) || st.is(BlockTags.LEAVES) || st.is(BlockTags.FENCES)) && level.getBlockState(pos.above()).isAir()
				&& level.getBlockState(pos.above(2)).isAir();
	}

	private void scanPerches(ServerLevel level) {
		perches.clear();
		perches.add(nest);
		BlockPos c = nest;
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-16, -10, -16), c.offset(16, 6, 16))) {
			if (perches.size() >= 10)
				break;
			var id = ForgeRegistries.BLOCKS.getKey(level.getBlockState(b).getBlock());
			if (id != null && id.getPath().equals("sovyne_sidalo") && perchable(level, b))
				perches.add(b.above().immutable()); // поставлені людьми сідала — найперше
		}
		for (int i = 0; i < 60 && perches.size() < 8; i++) {
			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, c.offset(random.nextInt(33) - 16, 0, random.nextInt(33) - 16));
			if (perchable(level, top.below()) && Math.abs(top.getY() - c.getY()) < 14)
				perches.add(top.immutable());
		}
	}

	/** Гніздо-сідало: верхівка крони або колоди з порожнечею над нею, якомога ближче до центру. */
	public static BlockPos findNest(ServerLevel level, BlockPos around, int radius) {
		BlockPos best = null;
		var rnd = level.random;
		for (int i = 0; i < 40; i++) {
			BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, around.offset(rnd.nextInt(radius * 2 + 1) - radius, 0, rnd.nextInt(radius * 2 + 1) - radius));
			BlockPos under = top.below();
			if (!perchable(level, under) || !(level.getBlockState(under).is(BlockTags.LEAVES) || level.getBlockState(under).is(BlockTags.LOGS)))
				continue;
			boolean trunk = false;
			for (int d = 1; d < 9 && !trunk; d++)
				trunk = level.getBlockState(under.below(d)).is(BlockTags.LOGS);
			if (trunk && (best == null || top.distSqr(around) < best.distSqr(around)))
				best = top.immutable();
		}
		return best;
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		boolean r = super.hurt(src, amount);
		if (r && !owlet() && level() instanceof ServerLevel level && !perches.isEmpty()) {
			entityData.set(CARRY, false);
			perch = perches.get(random.nextInt(perches.size()));
			goal = Vec3.atBottomCenterOf(perch).add(0, 4, 0);
			state(FLY, 0);
		}
		return r;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getHurtSound(DamageSource s) {
		return SoundEvents.PARROT_HURT;
	}

	@Override
	protected net.minecraft.sounds.SoundEvent getDeathSound() {
		return SoundEvents.PARROT_DEATH;
	}

	@Override
	protected float getSoundVolume() {
		return .6F;
	}

	@Override
	public float getVoicePitch() {
		return owlet() ? 1.6F : .7F;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Look", entityData.get(LOOK));
		tag.putBoolean("Carry", carrying());
		tag.putInt("Grow", grow);
		tag.putInt("Hunger", hunger);
		if (nest != null)
			tag.putLong("Nest", nest.asLong());
		if (parent != null)
			tag.putUUID("Parent", parent);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		entityData.set(LOOK, tag.getInt("Look"));
		entityData.set(CARRY, tag.getBoolean("Carry"));
		grow = tag.getInt("Grow");
		hunger = tag.getInt("Hunger");
		if (tag.contains("Nest"))
			nest = BlockPos.of(tag.getLong("Nest"));
		if (tag.hasUUID("Parent"))
			parent = tag.getUUID("Parent");
		refreshDimensions();
	}
}
