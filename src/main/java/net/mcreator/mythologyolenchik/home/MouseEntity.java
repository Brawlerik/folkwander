package net.mcreator.mythologyolenchik.home;

import java.util.EnumSet;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Ocelot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.client.model.MouseModel;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;

/**
 * Миша. Живе в норі: у стіні хати (MouseHoleBlock) чи в нірці в полі (MouseBurrowBlock) — і пам'ятає свою. Вилазить
 * обережно (спершу визирає, стає стовпчиком, роззирається), бігає короткими перебіжками, зупиняється, нюхає землю, вмивається
 * лапками, їсть зернятко сидячи; польова вдень тримається біля нірки, увечері й уночі шукає зерно по полях і несе в зубах
 * додому. Хатня порпається в скринях і бочках. Помітила небезпеку (кіт, лисиця, лелека, гравець, селянин, копита великої
 * тварини) — завмирає, а тоді щодуху до нори й пірнає в неї; немає нори — тікає геть. Нірка не плодить мишей без кінця: хто
 * зайшов — той і вийде (див. MouseBurrowBlock). Мишоловка з приманкою вабить і клацає (MousetrapBlock).
 */
public class MouseEntity extends PathfinderMob {
	private static final int SEARCH_RADIUS = 10;
	/** Дії (пози моделі); EMERGE — вилазить із нори (сама поза — «стовпчиком»). */
	public static final int ACT_NONE = -1, ACT_EMERGE = 6;
	private static final EntityDataAccessor<ItemStack> DATA_CARRIED = SynchedEntityData.defineId(MouseEntity.class, EntityDataSerializers.ITEM_STACK);
	private static final EntityDataAccessor<Boolean> DATA_RUMMAGING = SynchedEntityData.defineId(MouseEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Integer> DATA_ACT = SynchedEntityData.defineId(MouseEntity.class, EntityDataSerializers.INT);
	/** Нірка в полі (польова миша), а не нора в стіні хати. */
	private static final EntityDataAccessor<Boolean> DATA_BURROW = SynchedEntityData.defineId(MouseEntity.class, EntityDataSerializers.BOOLEAN);
	/** Окрас (див. mouse_gen.py VARIANTS): 0–1 хатні (сіро-бура, темно-сіра), 2–5 польові (лісова, смугаста, жовтогорла, мишка-крихітка). */
	private static final EntityDataAccessor<Integer> DATA_VARIANT = SynchedEntityData.defineId(MouseEntity.class, EntityDataSerializers.INT);
	public static final int VARIANTS = 6;
	private boolean variantSet;
	@Nullable
	private BlockPos hole;
	private boolean fed;
	private int life, emergeT, diveT = -1, idleCd;
	/** Сполохали (селянин махнув, гравець тупнув) — тікає, навіть якщо загроза вже не поруч. */
	private int scared;
	@Nullable
	private Vec3 scaredFrom;

	// клієнт: плавні ваги поз і занурення в нору
	private final float[] blend = new float[MouseModel.POSES], blendO = new float[MouseModel.POSES];
	private float sink, sinkO;
	private boolean sinkInit;

	public MouseEntity(EntityType<? extends MouseEntity> type, Level level) {
		super(type, level);
		this.xpReward = 1;
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_CARRIED, ItemStack.EMPTY);
		entityData.define(DATA_RUMMAGING, false);
		entityData.define(DATA_ACT, ACT_NONE);
		entityData.define(DATA_BURROW, false);
		entityData.define(DATA_VARIANT, 0);
	}

	public int variant() {
		return entityData.get(DATA_VARIANT);
	}

	/** Хатня миша — сіра; польова — одна з диких: у однієї нірки здебільшого одна родина (окрас від місця). */
	private void pickVariant(boolean wild, @Nullable BlockPos at) {
		int v;
		if (!wild)
			v = random.nextInt(4) == 0 ? 1 : 0;
		else if (at != null && random.nextInt(4) != 0)
			v = 2 + Math.floorMod((int) (at.asLong() * 0x9E3779B97F4A7C15L >>> 40), 4);
		else
			v = 2 + random.nextInt(4);
		entityData.set(DATA_VARIANT, v);
		variantSet = true;
	}

	@Override
	public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor w, net.minecraft.world.DifficultyInstance d, net.minecraft.world.entity.MobSpawnType t,
			@Nullable net.minecraft.world.entity.SpawnGroupData g, @Nullable CompoundTag tag) {
		if (!variantSet)
			pickVariant(w.canSeeSky(blockPosition()), null);
		return super.finalizeSpawn(w, d, t, g, tag);
	}

	/** Що несе в зубах. */
	public ItemStack getCarried() {
		return entityData.get(DATA_CARRIED);
	}

	private void setCarried(ItemStack stack) {
		entityData.set(DATA_CARRIED, stack);
	}

	/** Стоїть на задніх лапках і порпається в скрині. */
	public boolean isRummaging() {
		return entityData.get(DATA_RUMMAGING);
	}

	public int act() {
		return entityData.get(DATA_ACT);
	}

	void setAct(int a) {
		if (act() != a)
			entityData.set(DATA_ACT, a);
	}

	@Override
	protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
		super.dropCustomDeathLoot(source, looting, recentlyHit);
		if (!getCarried().isEmpty()) {
			spawnAtLocation(getCarried().copy());
			setCarried(ItemStack.EMPTY);
		}
	}

	public void setHole(BlockPos pos) {
		hole = pos.immutable();
		entityData.set(DATA_BURROW, level().getBlockState(hole).getBlock() instanceof MouseBurrowBlock);
		if (tickCount == 0)
			pickVariant(wild(), hole);
	}

	@Nullable
	public BlockPos hole() {
		return hole;
	}

	/** Щойно вилізла з нори: кілька миттєвостей визирає й роззирається. */
	public void emerge() {
		emergeT = 26 + random.nextInt(20);
		setAct(ACT_EMERGE);
	}

	/** Сполохати (селянин махнув рукою, гравець тупнув): тікає до нори. */
	public void scare(Vec3 from) {
		scared = 60;
		scaredFrom = from;
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 3).add(Attributes.MOVEMENT_SPEED, 0.3).add(Attributes.FOLLOW_RANGE, 16);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(0, new EmergeGoal());
		goalSelector.addGoal(1, new PanicGoal(this, 1.8D) {
			@Override
			public boolean canUse() {
				return diveT < 0 && super.canUse();
			}
		});
		goalSelector.addGoal(2, new FleeGoal());
		goalSelector.addGoal(3, new GoHomeGoal());
		goalSelector.addGoal(4, new StealFoodGoal());
		goalSelector.addGoal(5, new ForageGoal());
		goalSelector.addGoal(6, new MeetGoal());
		goalSelector.addGoal(7, new IdleActGoal());
		goalSelector.addGoal(8, new ScurryGoal());
		goalSelector.addGoal(9, new RandomLookAroundGoal(this));
	}

	// ------------------------------------------------------------------ нора

	boolean holeOk() {
		if (hole == null)
			return false;
		BlockState s = level().getBlockState(hole);
		return s.is(HomeContent.mouseHole) || s.getBlock() instanceof MouseBurrowBlock;
	}

	boolean wild() {
		return entityData.get(DATA_BURROW);
	}

	boolean night() {
		long t = level().getDayTime() % 24000;
		return t > 11800 && t < 23400;
	}

	/**
	 * Точка перед самим входом у нору (ТЗ V.8): туди миша добігає, перш ніж пірнути. У хатній норі вхід — відкритий бік
	 * блока (FACING — від стіни), у польовій нірці — арка горбика з боку FACING.
	 */
	Vec3 mouth() {
		Vec3 c = Vec3.atBottomCenterOf(hole);
		BlockState st = level().getBlockState(hole);
		if (!st.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING))
			return c;
		var f = st.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
		double k = st.getBlock() instanceof MouseBurrowBlock ? 0.55 : 0.2;
		return c.add(f.getStepX() * k, 0, f.getStepZ() * k);
	}

	/** Куди миша зникає: у стіну за норою чи всередину горбика. */
	Vec3 inside() {
		Vec3 c = Vec3.atBottomCenterOf(hole);
		BlockState st = level().getBlockState(hole);
		if (st.getBlock() instanceof MouseBurrowBlock || !st.hasProperty(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING))
			return c;
		var f = st.getValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING);
		return c.add(-f.getStepX() * 0.55, 0, -f.getStepZ() * 0.55);
	}

	/** Біля самого входу? Якщо ні, але вже близько — дорогу добігає напряму (навігація до стіни не веде). */
	boolean atMouth() {
		Vec3 m = mouth();
		double dx = m.x - getX(), dz = m.z - getZ(), d = dx * dx + dz * dz;
		if (d < 0.09 && Math.abs(m.y - getY()) < 0.8)
			return true;
		if (d < 5 && getNavigation().isDone())
			getMoveControl().setWantedPosition(m.x, m.y, m.z, 1.0);
		return false;
	}

	/** Біля нори: пірнає (кілька тіків анімації) і зникає в ній. */
	private void dive() {
		if (diveT >= 0)
			return;
		diveT = 0;
		getNavigation().stop();
		setAct(MouseModel.DIVE);
		if (hole != null) {
			Vec3 h = Vec3.atBottomCenterOf(hole);
			getLookControl().setLookAt(h.x, h.y, h.z);
			float yaw = (float) (Mth.atan2(h.z - getZ(), h.x - getX()) * Mth.RAD_TO_DEG) - 90F;
			if (level().getBlockState(hole).hasProperty(MouseHoleBlock.FACING))
				yaw = level().getBlockState(hole).getValue(MouseHoleBlock.FACING).getOpposite().toYRot();
			setYRot(yaw);
			yBodyRot = yHeadRot = yaw;
		}
	}

	private void finishDive() {
		if (level() instanceof ServerLevel level && hole != null) {
			level.playSound(null, getX(), getY(), getZ(), SoundEvents.SILVERFISH_STEP, SoundSource.NEUTRAL, 0.5f, 1.8f);
			if (wild())
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(hole.below())), getX(), getY() + 0.05, getZ(), 4, 0.1, 0.02, 0.1, 0.02);
			if (!getCarried().isEmpty() && !wild())
				for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(12)))
					p.displayClientMessage(Component.literal("§7Миша затягла " + getCarried().getHoverName().getString() + " у нору..."), true);
			BlockState st = level.getBlockState(hole);
			if (st.getBlock() instanceof MouseBurrowBlock)
				MouseBurrowBlock.enter(level, hole, st);
		}
		discard();
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide()) {
			clientTick();
			return;
		}
		life++;
		if (scared > 0)
			scared--;
		if (diveT >= 0) {
			getNavigation().stop();
			setDeltaMovement(getDeltaMovement().multiply(0.3, 1, 0.3));
			double left = 0;
			if (hole != null && holeOk()) {
				Vec3 in = inside(), d = new Vec3(in.x - getX(), 0, in.z - getZ());
				left = d.length();
				if (left > 0.01) {
					double st = Math.min(left, diveT < 4 ? 0.03 : 0.07);
					noPhysics = true;
					setPos(getX() + d.x / left * st, getY(), getZ() + d.z / left * st);
					left -= st;
				}
			}
			if (++diveT >= 11 && left < 0.05 || diveT > 40)
				finishDive();
			return;
		}
		// нори вже нема, а здобич у зубах — з'їдає її сама
		if (!getCarried().isEmpty() && life % 200 == 0 && !holeOk()) {
			munch(getCarried());
			setCarried(ItemStack.EMPTY);
		}
		// нора зникла (заклали), а миша довго тиняється — тихо зникає, коли ніхто не бачить
		if (life > 2400 && !holeOk() && level().getNearestPlayer(this, 16) == null)
			discard();
	}

	private void clientTick() {
		System.arraycopy(blend, 0, blendO, 0, blend.length);
		int a = act();
		for (int k = 0; k < blend.length; k++) {
			float target = a == k || (k == MouseModel.REAR && (a == ACT_EMERGE || isRummaging())) ? 1 : 0;
			float sp = k == MouseModel.FREEZE || k == MouseModel.DIVE ? 0.3F : 0.12F;
			blend[k] += Mth.clamp(target - blend[k], -sp, sp);
		}
		if (!sinkInit) {
			sinkInit = true;
			// з'явилась, визираючи з нори — спершу її майже не видно
			if (a == ACT_EMERGE)
				sink = sinkO = 1;
		}
		sinkO = sink;
		float st = a == MouseModel.DIVE ? 1 : 0;
		sink += Mth.clamp(st - sink, -0.075F, 0.11F);
	}

	/** Вага пози (клієнт). */
	public float blend(int k, float pt) {
		float v = Mth.lerp(pt, blendO[k], blend[k]);
		return v * v * (3 - 2 * v);
	}

	/** Наскільки занурилась у нору (0 — уся надворі). */
	public float sink(float pt) {
		return Mth.lerp(pt, sinkO, sink);
	}

	public boolean burrowHole() {
		return entityData.get(DATA_BURROW);
	}

	// ------------------------------------------------------------------ небезпека

	/** Хто страшний поруч (або null). */
	@Nullable
	private Entity threat() {
		List<Entity> list = level().getEntities(this, getBoundingBox().inflate(8, 3, 8), e -> e.isAlive() && e != this);
		Entity best = null;
		double bd = Double.MAX_VALUE;
		for (Entity e : list) {
			double d = distanceToSqr(e);
			double r;
			if (e instanceof Player p)
				r = p.isSpectator() || p.isCreative() && p.isShiftKeyDown() ? 0 : p.isShiftKeyDown() ? 1.6 : (p.getDeltaMovement().horizontalDistanceSqr() > 0.01 ? 5 : 3.2);
			else if (e instanceof Cat || e instanceof Ocelot || e instanceof Fox || e instanceof Wolf || e instanceof net.mcreator.mythologyolenchik.settlement.StorkEntity)
				r = 8;
			else if (e instanceof DomovykEntity)
				r = 6;
			else if (e instanceof net.mcreator.mythologyolenchik.settlement.SettlerEntity s)
				r = s.isSleeping() ? 0 : s.getDeltaMovement().horizontalDistanceSqr() > 0.002 ? 3.5 : 2.2;
			else if (e instanceof Animal an && an.getBbWidth() > 0.8F && !an.isBaby())
				r = an.getDeltaMovement().horizontalDistanceSqr() > 0.002 ? 2.4 : 0; // копита
			else
				r = 0;
			if (r > 0 && d < r * r && d < bd) {
				bd = d;
				best = e;
			}
		}
		return best;
	}

	/** Завмирає, потім щодуху до нори (або геть). */
	private class FleeGoal extends Goal {
		private int freeze, t;
		@Nullable
		private Vec3 from;
		private boolean home;

		FleeGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			if (diveT >= 0 || tickCount % 3 != 0 && scared <= 0)
				return false;
			if (scared > 0 && scaredFrom != null) {
				from = scaredFrom;
				return true;
			}
			Entity th = threat();
			if (th == null)
				return false;
			from = th.position();
			return true;
		}

		@Override
		public void start() {
			t = 0;
			// близько — тікає одразу; інакше спершу завмирає (а може, не помітять)
			freeze = scared > 0 || from.distanceToSqr(position()) < 2.2 ? 0 : 6 + random.nextInt(9);
			home = holeOk() && distanceToSqr(Vec3.atBottomCenterOf(hole)) < 22 * 22;
			entityData.set(DATA_RUMMAGING, false);
			if (freeze > 0) {
				getNavigation().stop();
				setAct(MouseModel.FREEZE);
			} else
				run();
		}

		private void run() {
			setAct(ACT_NONE);
			if (random.nextInt(2) == 0)
				playSound(SoundEvents.SILVERFISH_AMBIENT, 0.5F, 2.1F);
			if (home)
				getNavigation().moveTo(hole.getX() + 0.5, hole.getY(), hole.getZ() + 0.5, 1.9D);
			else {
				Vec3 away = DefaultRandomPos.getPosAway(MouseEntity.this, 10, 4, from);
				if (away != null)
					getNavigation().moveTo(away.x, away.y, away.z, 1.8D);
			}
		}

		@Override
		public boolean canContinueToUse() {
			return diveT < 0 && t < 160;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			t++;
			if (freeze > 0) {
				getLookControl().setLookAt(from.x, from.y + 0.5, from.z);
				getNavigation().stop();
				if (--freeze == 0)
					run();
				return;
			}
			if (home) {
				if (!holeOk()) {
					home = false;
					run();
					return;
				}
				if (atMouth()) {
					dive();
					return;
				}
				if (getNavigation().isDone() && distanceToSqr(mouth()) >= 5) {
					Vec3 m = mouth();
					getNavigation().moveTo(m.x, m.y, m.z, 1.9D);
				}
			} else if (getNavigation().isDone()) {
				if (threat() == null && scared <= 0)
					t = 999;
				else
					run();
			}
		}

		@Override
		public void stop() {
			setAct(ACT_NONE);
		}
	}

	/** Визирає з нори: кілька миттєвостей стоїть стовпчиком і роззирається; небезпечно — назад. */
	private class EmergeGoal extends Goal {
		EmergeGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.JUMP));
		}

		@Override
		public boolean canUse() {
			return emergeT > 0 && diveT < 0;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			getNavigation().stop();
			if (--emergeT % 12 == 0)
				getLookControl().setLookAt(getX() + random.nextGaussian() * 3, getEyeY() + 0.5, getZ() + random.nextGaussian() * 3);
			if (threat() != null && holeOk()) {
				dive();
				emergeT = 0;
			}
		}

		@Override
		public void stop() {
			if (diveT < 0)
				setAct(ACT_NONE);
		}
	}

	// ------------------------------------------------------------------ їжа

	private boolean isEdible(ItemStack st) {
		return st.isEdible() || st.is(Items.WHEAT) || st.is(Items.WHEAT_SEEDS) || st.is(Items.BEETROOT_SEEDS) || st.is(Items.PUMPKIN_SEEDS) || st.is(Items.MELON_SEEDS);
	}

	@Nullable
	private static Container containerAt(Level level, BlockPos pos) {
		BlockState s = level.getBlockState(pos);
		if (s.getBlock() instanceof ChestBlock chest)
			return ChestBlock.getContainer(chest, s, level, pos, true);
		return level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel ? barrel : null;
	}

	private void munch(ItemStack eaten) {
		if (!(level() instanceof ServerLevel level))
			return;
		level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, eaten), getX(), getY() + 0.15, getZ(), 6, 0.08, 0.04, 0.08, 0.04);
		level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.4f, 1.9f);
		fed = true;
		if (!wild() && random.nextInt(3) == 0)
			for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(16)))
				p.displayClientMessage(Component.literal("§7Десь у коморі шкрябає й попискує..."), true);
	}

	private static void setLid(Level level, BlockPos pos, boolean open) {
		BlockState s = level.getBlockState(pos);
		if (s.getBlock() instanceof ChestBlock) {
			int viewers = ChestBlockEntity.getOpenCount(level, pos);
			level.blockEvent(pos, s.getBlock(), 1, open ? Math.max(1, viewers + 1) : viewers);
			if (open || viewers == 0)
				level.playSound(null, pos, open ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.25f, 1.6f);
		} else if (s.getBlock() instanceof BarrelBlock && s.getValue(BarrelBlock.OPEN) != open) {
			level.setBlock(pos, s.setValue(BarrelBlock.OPEN, open), 3);
			level.playSound(null, pos, open ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.25f, 1.6f);
		}
	}

	/** Біжить до мишоловки з приманкою, скрині/бочки з їжею (або до їжі на підлозі), порпається й хапає шматок у зуби. */
	private class StealFoodGoal extends Goal {
		private static final int RUMMAGE_TICKS = 40;
		@Nullable
		private BlockPos container, approach, trap;
		@Nullable
		private ItemEntity item;
		private int cooldown, timeout, rummage = -1;

		StealFoodGoal() {
			setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
		}

		private boolean hasFood(BlockPos p) {
			Container c = containerAt(level(), p);
			if (c == null)
				return false;
			for (int i = 0; i < c.getContainerSize(); i++)
				if (isEdible(c.getItem(i)))
					return true;
			return false;
		}

		@Override
		public boolean canUse() {
			if (fed || !getCarried().isEmpty() || --cooldown > 0 || diveT >= 0 || emergeT > 0)
				return false;
			cooldown = 40;
			item = null;
			container = null;
			trap = null;
			BlockPos me = blockPosition();
			// приманка в мишоловці пахне найсмачніше
			for (BlockPos p : BlockPos.betweenClosed(me.offset(-7, -2, -7), me.offset(7, 2, 7)))
				if (MousetrapBlock.armed(level().getBlockState(p))) {
					trap = p.immutable();
					return true;
				}
			for (ItemEntity e : level().getEntitiesOfClass(ItemEntity.class, getBoundingBox().inflate(8), e -> isEdible(e.getItem()))) {
				item = e;
				return true;
			}
			if (wild())
				return false; // польова в скрині не лазить
			double best = Double.MAX_VALUE;
			for (BlockPos p : BlockPos.betweenClosed(me.offset(-SEARCH_RADIUS, -3, -SEARCH_RADIUS), me.offset(SEARCH_RADIUS, 3, SEARCH_RADIUS))) {
				BlockEntity be = level().getBlockEntity(p);
				if (!(be instanceof ChestBlockEntity) && !(be instanceof BarrelBlockEntity))
					continue;
				double d = p.distSqr(me);
				if (d < best && hasFood(p)) {
					best = d;
					container = p.immutable();
				}
			}
			return container != null;
		}

		/** Вільна клітинка поруч зі скринею, до якої можна підбігти (скриня — суцільний блок, в неї не зайдеш). */
		@Nullable
		private BlockPos approachCell(BlockPos c) {
			BlockPos best = null;
			for (Direction d : Direction.Plane.HORIZONTAL) {
				BlockPos n = c.relative(d);
				for (int dy = 0; dy >= -1; dy--) {
					BlockPos q = n.above(dy);
					if (level().getBlockState(q).getCollisionShape(level(), q).isEmpty() && !level().getBlockState(q.below()).getCollisionShape(level(), q.below()).isEmpty()) {
						if (best == null || q.distSqr(blockPosition()) < best.distSqr(blockPosition()))
							best = q;
						break;
					}
				}
			}
			return best;
		}

		@Override
		public void start() {
			timeout = 400;
			rummage = -1;
			approach = container != null ? approachCell(container) : null;
			setAct(ACT_NONE);
			move();
		}

		private void move() {
			if (trap != null)
				getNavigation().moveTo(trap.getX() + 0.5, trap.getY(), trap.getZ() + 0.5, 0.9D);
			else if (item != null)
				getNavigation().moveTo(item, 1.2D);
			else if (approach != null)
				getNavigation().moveTo(approach.getX() + 0.5, approach.getY(), approach.getZ() + 0.5, 1.2D);
			else if (container != null)
				getNavigation().moveTo(container.getX() + 0.5, container.getY(), container.getZ() + 0.5, 1.2D);
		}

		@Override
		public boolean canContinueToUse() {
			if (diveT >= 0)
				return false;
			if (rummage >= 0)
				return container != null;
			if (trap != null)
				return timeout > 0 && MousetrapBlock.armed(level().getBlockState(trap));
			return !fed && getCarried().isEmpty() && timeout > 0 && (item != null ? item.isAlive() : container != null);
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			timeout--;
			if (trap != null) {
				// обережно: принюхується, підходить ближче...
				Vec3 c = Vec3.atBottomCenterOf(trap);
				getLookControl().setLookAt(c.x, c.y, c.z);
				if (distanceToSqr(c) < 0.5)
					MousetrapBlock.snap(level(), trap, MouseEntity.this);
				else if (distanceToSqr(c) < 2.5 && timeout % 40 < 18) {
					getNavigation().stop();
					setAct(MouseModel.SNIFF);
				} else {
					setAct(ACT_NONE);
					if (getNavigation().isDone() || timeout % 30 == 0)
						move();
				}
				return;
			}
			if (item != null) {
				if (distanceToSqr(item) < 0.8D) {
					ItemStack st = item.getItem();
					setCarried(st.copyWithCount(1));
					st.shrink(1);
					item.setItem(st);
					grabbed();
					item = null;
				} else if (getNavigation().isDone() && timeout % 20 == 0) {
					move();
				}
				return;
			}
			if (container == null)
				return;
			Vec3 c = Vec3.atCenterOf(container);
			if (rummage >= 0) {
				// стоїть на задніх лапках під відчиненою кришкою й шарудить
				getNavigation().stop();
				getLookControl().setLookAt(c.x, c.y + 0.3, c.z);
				rummage++;
				if (rummage % 6 == 0 && level() instanceof ServerLevel level) {
					level.playSound(null, container, SoundEvents.SILVERFISH_STEP, SoundSource.NEUTRAL, 0.5f, 1.8f + random.nextFloat() * 0.2f);
					level.sendParticles(ParticleTypes.WHITE_ASH, c.x, c.y + 0.5, c.z, 2, 0.2, 0.1, 0.2, 0.01);
				}
				if (rummage >= RUMMAGE_TICKS) {
					takeFood();
					container = null;
				}
				return;
			}
			getLookControl().setLookAt(c.x, c.y, c.z);
			double dx = c.x - getX(), dz = c.z - getZ();
			if (dx * dx + dz * dz < 1.6D && Math.abs(c.y - getY()) < 1.6D) {
				getNavigation().stop();
				if (!hasFood(container)) {
					container = null;
					return;
				}
				rummage = 0;
				entityData.set(DATA_RUMMAGING, true);
				setLid(level(), container, true);
				return;
			}
			if (getNavigation().isDone() && timeout % 20 == 0)
				move();
		}

		private void takeFood() {
			Container c = containerAt(level(), container);
			if (c != null) {
				for (int i = 0; i < c.getContainerSize(); i++) {
					ItemStack st = c.getItem(i);
					if (isEdible(st)) {
						setCarried(st.copyWithCount(1));
						st.shrink(1);
						c.setItem(i, st);
						c.setChanged();
						grabbed();
						break;
					}
				}
			}
			setLid(level(), container, false);
		}

		@Override
		public void stop() {
			if (rummage >= 0 && container != null)
				setLid(level(), container, false);
			rummage = -1;
			trap = null;
			entityData.set(DATA_RUMMAGING, false);
			getNavigation().stop();
			if (diveT < 0)
				setAct(ACT_NONE);
		}
	}

	/** Схопила їжу в зуби: пискнула — і бігом до нори. */
	private void grabbed() {
		fed = true;
		entityData.set(DATA_RUMMAGING, false);
		level().playSound(null, getX(), getY(), getZ(), SoundEvents.SILVERFISH_AMBIENT, SoundSource.NEUTRAL, 0.5f, 2.0f);
		if (!wild() && random.nextInt(2) == 0)
			for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(16)))
				p.displayClientMessage(Component.literal("§7Миша щось поцупила з комори й шмигнула геть!"), true);
	}

	/** Польова: увечері й уночі шукає зерно — під колоссям, біля снопів; нюхає, сідає погризти, а зернятко несе додому. */
	private class ForageGoal extends Goal {
		@Nullable
		private BlockPos spot;
		private int phase, t, cd;

		ForageGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (fed || !getCarried().isEmpty() || diveT >= 0 || emergeT > 0 || --cd > 0)
				return false;
			cd = 60 + random.nextInt(60);
			if (!night() && random.nextInt(4) != 0)
				return false;
			BlockPos me = blockPosition();
			int r = wild() && !night() ? 5 : 10;
			spot = null;
			double best = Double.MAX_VALUE;
			for (BlockPos p : BlockPos.betweenClosed(me.offset(-r, -2, -r), me.offset(r, 2, r))) {
				BlockState s = level().getBlockState(p);
				boolean food = s.getBlock() instanceof CropBlock c && c.getAge(s) >= c.getMaxAge() / 2 || s.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.STIH)
						|| s.is(net.minecraft.world.level.block.Blocks.HAY_BLOCK);
				if (!food)
					continue;
				double d = p.distSqr(me) + random.nextInt(6);
				if (d < best) {
					best = d;
					spot = p.immutable();
				}
			}
			return spot != null;
		}

		@Override
		public void start() {
			phase = 0;
			t = 0;
			getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.15D);
		}

		@Override
		public boolean canContinueToUse() {
			return diveT < 0 && t < 400 && phase < 3;
		}

		@Override
		public boolean requiresUpdateEveryTick() {
			return true;
		}

		@Override
		public void tick() {
			t++;
			Vec3 c = Vec3.atBottomCenterOf(spot);
			if (phase == 0) {
				if (distanceToSqr(c) < 1.6 || getNavigation().isDone() && distanceToSqr(c) < 4) {
					getNavigation().stop();
					phase = 1;
					t = 0;
					setAct(MouseModel.SNIFF);
				} else if (getNavigation().isDone())
					getNavigation().moveTo(c.x, c.y, c.z, 1.15D);
				return;
			}
			getLookControl().setLookAt(c.x, c.y + 0.2, c.z);
			if (phase == 1 && t > 30) {
				phase = 2;
				t = 0;
				setAct(MouseModel.EAT);
			}
			if (phase == 2) {
				if (t % 10 == 0)
					playSound(SoundEvents.GENERIC_EAT, 0.15F, 2.0F);
				if (t > 40 + random.nextInt(4)) {
					BlockState s = level().getBlockState(spot);
					ItemStack grain = s.getBlock() instanceof CropBlock cb ? new ItemStack(cb.getCloneItemStack(level(), spot, s).getItem()) : new ItemStack(Items.WHEAT_SEEDS);
					if (grain.isEmpty() || !isEdible(grain))
						grain = new ItemStack(Items.WHEAT_SEEDS);
					if (holeOk())
						setCarried(grain.copyWithCount(1));
					fed = true;
					phase = 3;
				}
			}
		}

		@Override
		public void stop() {
			if (diveT < 0)
				setAct(ACT_NONE);
		}
	}

	/** Додому: наїлась, несе здобич, нагулялась (польова вдень — скоро; уночі — довше). */
	private class GoHomeGoal extends Goal {
		GoHomeGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (diveT >= 0 || emergeT > 0 || !holeOk())
				return false;
			int limit = wild() ? (night() ? 3600 : 700) : 1800;
			return fed || !getCarried().isEmpty() || life > limit;
		}

		@Override
		public void start() {
			setAct(ACT_NONE);
			Vec3 m = mouth();
			getNavigation().moveTo(m.x, m.y, m.z, 1.2D);
		}

		@Override
		public boolean canContinueToUse() {
			return diveT < 0 && holeOk();
		}

		@Override
		public void tick() {
			if (atMouth())
				dive();
			else if (getNavigation().isDone() && distanceToSqr(mouth()) >= 5) {
				Vec3 m = mouth();
				getNavigation().moveTo(m.x, m.y, m.z, 1.2D);
			}
		}
	}

	/** Дві миші зустрілись: підбігають, обнюхуються носиками, одна стає стовпчиком. */
	private class MeetGoal extends Goal {
		@Nullable
		private MouseEntity other;
		private int t;

		MeetGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (diveT >= 0 || emergeT > 0 || random.nextInt(260) != 0)
				return false;
			List<MouseEntity> l = level().getEntitiesOfClass(MouseEntity.class, getBoundingBox().inflate(5, 1, 5), m -> m != MouseEntity.this && m.act() == ACT_NONE && m.diveT < 0);
			other = l.isEmpty() ? null : l.get(0);
			return other != null;
		}

		@Override
		public void start() {
			t = 0;
			getNavigation().moveTo(other, 1.0D);
		}

		@Override
		public boolean canContinueToUse() {
			return other != null && other.isAlive() && t < 120 && diveT < 0;
		}

		@Override
		public void tick() {
			t++;
			getLookControl().setLookAt(other, 30, 30);
			if (distanceToSqr(other) < 0.9) {
				getNavigation().stop();
				setAct(t % 60 < 40 ? MouseModel.SNIFF : MouseModel.REAR);
				if (other.act() == ACT_NONE && other.getNavigation().isDone()) {
					other.getLookControl().setLookAt(MouseEntity.this, 30, 30);
					other.setAct(MouseModel.SNIFF);
					other.idleCd = 40;
				}
				if (t % 25 == 0)
					playSound(SoundEvents.SILVERFISH_AMBIENT, 0.25F, 2.2F);
			} else if (getNavigation().isDone())
				getNavigation().moveTo(other, 1.0D);
		}

		@Override
		public void stop() {
			setAct(ACT_NONE);
			if (other != null && other.act() == MouseModel.SNIFF)
				other.setAct(ACT_NONE);
			other = null;
		}
	}

	/** Спокійні заняття: нюхає землю, стає стовпчиком і роззирається, вмивається, гризе зернятко. */
	private class IdleActGoal extends Goal {
		private int t, act;

		IdleActGoal() {
			setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
		}

		@Override
		public boolean canUse() {
			if (idleCd > 0) {
				idleCd--;
				return false;
			}
			return diveT < 0 && emergeT <= 0 && getNavigation().isDone() && random.nextInt(25) == 0;
		}

		@Override
		public void start() {
			int r = random.nextInt(100);
			act = r < 40 ? MouseModel.SNIFF : r < 65 ? MouseModel.REAR : r < 90 ? MouseModel.GROOM : MouseModel.EAT;
			t = act == MouseModel.GROOM ? 60 + random.nextInt(50) : 30 + random.nextInt(50);
			setAct(act);
			getNavigation().stop();
		}

		@Override
		public boolean canContinueToUse() {
			return t > 0 && diveT < 0;
		}

		@Override
		public void tick() {
			t--;
			if (act == MouseModel.REAR && t % 15 == 0)
				getLookControl().setLookAt(getX() + random.nextGaussian() * 4, getEyeY() + 0.3, getZ() + random.nextGaussian() * 4);
			if (act == MouseModel.EAT && t % 12 == 0)
				playSound(SoundEvents.GENERIC_EAT, 0.1F, 2.1F);
		}

		@Override
		public void stop() {
			setAct(ACT_NONE);
			idleCd = 20 + random.nextInt(40);
		}
	}

	/** Перебіжка: коротко й швидко кудись поруч (польова вдень — біля нірки), тоді зупинка. */
	private class ScurryGoal extends Goal {
		private int t;

		ScurryGoal() {
			setFlags(EnumSet.of(Flag.MOVE));
		}

		@Override
		public boolean canUse() {
			if (diveT >= 0 || emergeT > 0 || random.nextInt(30) != 0)
				return false;
			Vec3 to = target();
			if (to == null)
				return false;
			t = 0;
			return getNavigation().moveTo(to.x, to.y, to.z, 1.25D + random.nextDouble() * 0.3D);
		}

		@Nullable
		private Vec3 target() {
			boolean tight = holeOk() && wild() && !night();
			for (int i = 0; i < 6; i++) {
				Vec3 v = DefaultRandomPos.getPos(MouseEntity.this, 5, 2);
				if (v == null)
					continue;
				if (tight && v.distanceToSqr(Vec3.atBottomCenterOf(hole)) > 36)
					continue;
				if (holeOk() && v.distanceToSqr(Vec3.atBottomCenterOf(hole)) > 24 * 24)
					continue;
				return v;
			}
			return null;
		}

		@Override
		public boolean canContinueToUse() {
			return !getNavigation().isDone() && ++t < 80;
		}

		@Override
		public void stop() {
			getNavigation().stop();
		}
	}

	// ------------------------------------------------------------------ збереження й звуки

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		if (hole != null)
			tag.put("Hole", NbtUtils.writeBlockPos(hole));
		tag.putBoolean("Fed", fed);
		tag.putBoolean("Burrow", wild());
		if (!getCarried().isEmpty())
			tag.put("Carried", getCarried().save(new CompoundTag()));
		tag.putInt("Life", life);
		tag.putInt("Variant", variant());
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		if (tag.contains("Hole"))
			hole = NbtUtils.readBlockPos(tag.getCompound("Hole"));
		fed = tag.getBoolean("Fed");
		entityData.set(DATA_BURROW, tag.getBoolean("Burrow"));
		if (tag.contains("Carried"))
			setCarried(ItemStack.of(tag.getCompound("Carried")));
		life = tag.getInt("Life");
		if (tag.contains("Variant")) {
			entityData.set(DATA_VARIANT, Math.floorMod(tag.getInt("Variant"), VARIANTS));
			variantSet = true;
		}
	}

	@Override
	public boolean removeWhenFarAway(double distance) {
		return false;
	}

	@Override
	protected SoundEvent getAmbientSound() {
		return SoundEvents.SILVERFISH_AMBIENT;
	}

	@Override
	protected SoundEvent getHurtSound(DamageSource source) {
		return SoundEvents.SILVERFISH_HURT;
	}

	@Override
	protected SoundEvent getDeathSound() {
		return SoundEvents.SILVERFISH_DEATH;
	}

	@Override
	public float getVoicePitch() {
		return 1.9F + random.nextFloat() * 0.2F;
	}

	@Override
	protected float getSoundVolume() {
		return 0.4F;
	}

	@Override
	public int getAmbientSoundInterval() {
		return 200;
	}

	@Override
	public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
		return false;
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		if (src.getEntity() instanceof LivingEntity le)
			scare(le.position());
		return super.hurt(src, amount);
	}
}
