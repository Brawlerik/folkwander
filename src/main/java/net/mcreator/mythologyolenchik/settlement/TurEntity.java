package net.mcreator.mythologyolenchik.settlement;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.client.model.OxModel;
import net.mcreator.mythologyolenchik.client.model.TurModel;

/**
 * Тур — дикий бик лісостепу (беклог И 45–51). Більший за вола: бик темний зі світлою смугою по хребту, корова рудувата, теля
 * світле. Не приручається, не запрягається, жодних чарів — просто велика й обережна звірина.
 * <p>
 * Стадо — 3–7 корів із телятами, бики частіше ходять поодинці. Пасуться, п'ють гуртом, лежать, чухаються об дерева, у спеку
 * заходять у мілку воду, увечері збиваються докупи. Людину помічають здалеку: до 16 блоків — дивляться, ближче 8 — попереджають
 * (пирхають, голова вниз, гребуть ногою), а якщо підійти ще ближче, вдарити чи підступити до теляти — атакують із сильним
 * відкиданням. Тривога передається всьому стаду; дорослі боронять телят від вовків; бики інколи бодаються лобами.
 */
public class TurEntity extends OxEntity {
	private static final EntityDataAccessor<Boolean> DATA_BULL = SynchedEntityData.defineId(TurEntity.class, EntityDataSerializers.BOOLEAN);
	private static final EntityDataAccessor<Boolean> DATA_RUN = SynchedEntityData.defineId(TurEntity.class, EntityDataSerializers.BOOLEAN);

	private float run, runO;

	// сервер
	/** Кого вже попереджали і коли — повторне наближення означає атаку. */
	@Nullable
	private UUID warned;
	private long warnedAt;
	/** Бійка биків: з ким і скільки ще. */
	@Nullable
	UUID rival;
	int clashT;
	/** Охолоджується у воді. */
	int wadeT;
	private long nextClash;

	public TurEntity(EntityType<? extends TurEntity> type, Level level) {
		super(type, level);
		setMaxUpStep(1.0F);
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 50).add(Attributes.MOVEMENT_SPEED, 0.19).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.ATTACK_KNOCKBACK, 2.0).add(Attributes.FOLLOW_RANGE, 24);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(DATA_BULL, false);
		entityData.define(DATA_RUN, false);
	}

	@Override
	protected void registerGoals() {
		super.registerGoals();
		// дикий: не йде за пшеницею, не розводиться з рук
		goalSelector.removeAllGoals(g -> g instanceof net.minecraft.world.entity.ai.goal.TemptGoal || g instanceof net.minecraft.world.entity.ai.goal.BreedGoal);
	}

	@Override
	protected int poseCount() {
		return TurModel.POSES;
	}

	@Override
	protected float hornDamage() {
		return bull() ? 7F : 5F;
	}

	@Override
	protected double hornKnock() {
		return bull() ? 2.6 : 2.0;
	}

	public boolean bull() {
		return entityData.get(DATA_BULL);
	}

	public void setBull(boolean b) {
		entityData.set(DATA_BULL, b);
	}

	/** 0..1 — біжить в атаку (голова низько, хвіст угору). */
	public float charging(float pt) {
		float v = Mth.lerp(pt, runO, run);
		return v * v * (3 - 2 * v);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			runO = run;
			run += Mth.clamp((entityData.get(DATA_RUN) ? 1 : 0) - run, -0.08F, 0.12F);
			return;
		}
		boolean r = foe != null && threatT <= 0 && chargeT > 0;
		if (entityData.get(DATA_RUN) != r)
			entityData.set(DATA_RUN, r);
		// у бігу з-під копит летить земля
		if (r && tickCount % 3 == 0 && level() instanceof ServerLevel l && onGround())
			l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, getBlockStateOn()), getX(), getY() + 0.1, getZ(), 4, 0.5, 0.05, 0.5, 0.1);
	}

	// ---------------------------------------------------------------- дикі звички

	@Override
	List<OxEntity> herd(double r) {
		// бики — самітники; корови з телятами тримаються одна одної, а не биків
		if (bull())
			return List.of();
		return level().getEntitiesOfClass(OxEntity.class, getBoundingBox().inflate(r, 4, r), o -> o != this && o instanceof TurEntity t && !t.bull() && o.isAlive());
	}

	List<TurEntity> turs(double r) {
		return level().getEntitiesOfClass(TurEntity.class, getBoundingBox().inflate(r, 5, r), o -> o != this && o.isAlive());
	}

	@Override
	protected boolean wild(ServerLevel l, LifeGoal g) {
		// у воді охолоджується — стоїть (сам LifeGoal у воді нічого не робить)
		if (clashT > 0)
			return clash(l, g);
		if (tickCount % 10 == 0) {
			if (!isBaby() && guard(l))
				return true;
			if (isBaby() && calfFlee(l))
				return true;
			if (!isBaby() && watch(l, g))
				return false;
		}
		// власні рішення — коли звичайна дія добігає кінця
		if (g.t <= 1 && g.rise <= 0 && wildDecide(l, g))
			return true;
		return false;
	}

	/** Захист: вовк біля теляти чи людина біля теляти — дорослі атакують. */
	private boolean guard(ServerLevel l) {
		List<TurEntity> calves = level().getEntitiesOfClass(TurEntity.class, getBoundingBox().inflate(16, 5, 16), TurEntity::isBaby);
		if (calves.isEmpty())
			return false;
		for (TurEntity c : calves) {
			for (Wolf w : level().getEntitiesOfClass(Wolf.class, c.getBoundingBox().inflate(9, 3, 9), w -> w.isAlive() && !w.isTame())) {
				attack(w, 8);
				return true;
			}
			Player p = l.getNearestPlayer(c, 4.5);
			if (p != null && !p.isCreative() && !p.isSpectator() && !c.isLeashed()) {
				attack(p, 10);
				return true;
			}
		}
		return false;
	}

	/** Теля від людини — під бік до матері. */
	private boolean calfFlee(ServerLevel l) {
		Player p = l.getNearestPlayer(this, 7);
		if (p == null || p.isCreative() || p.isSpectator())
			return false;
		TurEntity mom = null;
		double best = 1e9;
		for (TurEntity t : turs(20))
			if (!t.isBaby() && !t.bull() && distanceToSqr(t) < best) {
				best = distanceToSqr(t);
				mom = t;
			}
		setLying(false);
		if (mom != null) {
			Vec3 away = mom.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(1.6);
			getNavigation().moveTo(mom.getX() + away.x, mom.getY(), mom.getZ() + away.z, 1.35);
		} else {
			Vec3 away = position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(8);
			getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.4);
		}
		if (random.nextInt(4) == 0)
			playSound(SoundEvents.COW_AMBIENT, 0.6F, 1.5F);
		return true;
	}

	/** Людина: стежать здалеку, попереджають зблизька, атакують, якщо підійти після попередження. */
	private boolean watch(ServerLevel l, LifeGoal g) {
		Player p = l.getNearestPlayer(this, 16);
		if (p == null || p.isCreative() || p.isSpectator())
			return false;
		double d = Math.sqrt(distanceToSqr(p));
		boolean wasWarned = p.getUUID().equals(warned) && l.getGameTime() - warnedAt < 600;
		double warnAt = p.isShiftKeyDown() ? 5.5 : 8;
		if (wasWarned && d < (bull() ? 5.5 : 4.5)) {
			attack(p, 8);
			return true;
		}
		if (d < warnAt && !wasWarned) {
			warn(p);
			return true;
		}
		// стежить: підводиться, повертає голову, насторожено завмирає
		if (g.act != L_ALERT && g.act != L_GO && (d < 12 || random.nextInt(3) == 0)) {
			g.begin(L_ALERT, 40 + random.nextInt(40), OxModel.ALERT);
		}
		if (g.act == L_ALERT)
			getLookControl().setLookAt(p, 20, 20);
		return true;
	}

	private void warn(Player p) {
		warned = p.getUUID();
		warnedAt = level().getGameTime();
		setLying(false);
		foe = p.getUUID();
		threatT = 40 + random.nextInt(20);
		chargeT = -1; // лише загрожує
		// тривога — усім поруч: голови вгору, погляд на чужого
		for (TurEntity t : turs(18)) {
			t.warned = p.getUUID();
			t.warnedAt = warnedAt;
			if (t.isBaby() || t.foe != null)
				continue;
			LifeGoal tg = t.life();
			if (tg != null && t.clashT <= 0) {
				t.setLying(false);
				tg.begin(L_ALERT, 60 + random.nextInt(60), OxModel.ALERT);
			}
		}
	}

	/** Коротко попирхати — і в атаку; сусіди-дорослі підтримують. */
	void attack(LivingEntity t, int paw) {
		setLying(false);
		clashT = 0;
		foe = t.getUUID();
		threatT = paw;
		chargeT = 0;
		for (TurEntity o : turs(14))
			if (!o.isBaby() && o.foe == null && random.nextInt(3) == 0) {
				o.setLying(false);
				o.foe = t.getUUID();
				o.threatT = paw + 10 + random.nextInt(20);
				o.chargeT = t instanceof Wolf ? 0 : -1;
			}
	}

	@Override
	public boolean hurt(DamageSource src, float amount) {
		boolean r = super.hurt(src, amount);
		if (r && !level().isClientSide && !isBaby() && src.getEntity() instanceof LivingEntity le && le != this) {
			// у тура удар — завжди атака
			threatT = 8;
			chargeT = 0;
		}
		if (r && !level().isClientSide && isBaby() && src.getEntity() instanceof LivingEntity le) {
			for (TurEntity o : turs(16))
				if (!o.isBaby() && o.foe == null) {
					o.foe = le.getUUID();
					o.threatT = 6 + random.nextInt(10);
					o.chargeT = 0;
				}
		}
		return r;
	}

	/** Свої рішення поверх звичок вола: бійка биків, купання в спеку, вечірнє гуртування, водопій гуртом, бики окремо. */
	private boolean wildDecide(ServerLevel l, LifeGoal g) {
		int h = Village.hour(l);
		long now = l.getGameTime();
		// бики бодаються: двоє поруч удень, зрідка
		if (bull() && !isBaby() && h >= 7 && h < 19 && now > nextClash && random.nextInt(6) == 0) {
			for (TurEntity o : turs(14))
				if (o.bull() && !o.isBaby() && o.clashT <= 0 && o.foe == null && now > o.nextClash) {
					startClash(o);
					return true;
				}
		}
		// спека — у мілку воду
		boolean heat = h >= 11 && h <= 15 && !l.isRaining();
		if (heat && !isBaby() && random.nextInt(3) == 0) {
			Vec3 w = shallow(l);
			if (w != null) {
				g.walk(w, L_IDLE);
				wadeT = 300 + random.nextInt(300);
				return true;
			}
		}
		// увечері стадо збивається докупи й лягає
		if ((h >= 19 || h < 5) && !bull()) {
			List<OxEntity> hd = herd(24);
			if (!hd.isEmpty()) {
				Vec3 c = position();
				for (OxEntity o : hd)
					c = c.add(o.position());
				c = c.scale(1.0 / (hd.size() + 1));
				if (distanceToSqr(c) > 3.5 * 3.5) {
					g.walk(spotNear(c, 2), L_LIE);
					return true;
				}
			}
		}
		// водопій гуртом: хтось п'є неподалік — і цей іде пити поруч
		if (!lying() && random.nextInt(3) == 0)
			for (TurEntity o : turs(16)) {
				LifeGoal og = o.life();
				if (og != null && og.act == L_DRINK && distanceToSqr(o) > 9) {
					Vec3 w = g.water(l);
					if (w != null && w.distanceToSqr(o.position()) < 10 * 10) {
						g.walk(w, L_DRINK);
						return true;
					}
				}
			}
		// бик блукає сам, широко
		if (bull() && !lying() && random.nextInt(4) == 0) {
			g.walk(spotNear(position(), 20), L_GRAZE);
			return true;
		}
		return false;
	}

	/** Мілке місце: вода над твердим дном, поруч берег. */
	@Nullable
	private Vec3 shallow(ServerLevel l) {
		for (int i = 0; i < 24; i++) {
			BlockPos p = blockPosition().offset(random.nextInt(29) - 14, random.nextInt(5) - 3, random.nextInt(29) - 14);
			if (!l.isLoaded(p) || !l.getFluidState(p).is(FluidTags.WATER) || !l.getBlockState(p.above()).isAir())
				continue;
			if (l.getFluidState(p.below()).is(FluidTags.WATER) || !l.getBlockState(p.below()).isSolid())
				continue;
			return Vec3.atBottomCenterOf(p);
		}
		return null;
	}

	@Override
	protected void customServerAiStep() {
		super.customServerAiStep();
		if (wadeT > 0) {
			wadeT--;
			if (isInWater() && foe == null) {
				// стоїть у воді, зрідка переступає, пирхає
				if (getNavigation().isDone() && random.nextInt(120) == 0)
					getNavigation().moveTo(getX() + random.nextGaussian(), getY(), getZ() + random.nextGaussian(), 0.3);
				if (random.nextInt(200) == 0)
					playSound(SoundEvents.GENERIC_SPLASH, 0.4F, 0.6F);
				if (wadeT == 1) {
					Vec3 out = spotNear(position(), 6);
					getNavigation().moveTo(out.x, out.y, out.z, 0.7);
				}
			}
		}
	}

	// ---------------------------------------------------------------- бійка биків

	void startClash(TurEntity o) {
		long now = level().getGameTime();
		rival = o.getUUID();
		o.rival = getUUID();
		clashT = o.clashT = 160 + random.nextInt(120);
		nextClash = o.nextClash = now + 6000 + random.nextInt(6000);
		setLying(false);
		o.setLying(false);
		snort();
		playSound(SoundEvents.RAVAGER_ROAR, 0.4F, 1.4F);
	}

	private boolean clash(ServerLevel l, LifeGoal g) {
		clashT--;
		TurEntity o = rival != null && l.getEntity(rival) instanceof TurEntity t && t.isAlive() ? t : null;
		if (o == null || foe != null || clashT <= 0) {
			endClash(g);
			return clashT > 0;
		}
		getLookControl().setLookAt(o, 30, 30);
		double d = Math.sqrt(distanceToSqr(o));
		if (d > 3.0) {
			// зближуються: голова вниз, крок важкий
			g.act = L_IDLE;
			setOxPose(OxModel.THREAT);
			if (tickCount % 10 == 0)
				getNavigation().moveTo(o, 0.7);
			return true;
		}
		getNavigation().stop();
		setOxPose(TurModel.CLASH);
		// стати лоб у лоб
		float yaw = (float) (Mth.atan2(o.getZ() - getZ(), o.getX() - getX()) * Mth.RAD_TO_DEG) - 90F;
		g.turnTo(yaw);
		// напирають по черзі: хто сильніше — той пересуває суперника
		if (tickCount % 16 == (getId() & 7)) {
			Vec3 dir = o.position().subtract(position()).multiply(1, 0, 1).normalize();
			o.push(dir.x * 0.12, 0, dir.z * 0.12);
			playSound(SoundEvents.WOOD_HIT, 1F, 0.5F + random.nextFloat() * 0.2F);
			l.sendParticles(ParticleTypes.POOF, (getX() + o.getX()) / 2, getY() + 1.4, (getZ() + o.getZ()) / 2, 2, 0.1, 0.1, 0.1, 0.01);
		}
		if (tickCount % 30 == 0)
			snort();
		if (clashT == 1) {
			// хтось поступився — розходяться
			endClash(g);
			if (random.nextBoolean()) {
				Vec3 away = position().subtract(o.position()).multiply(1, 0, 1).normalize().scale(10);
				g.walk(spotNear(position().add(away), 3), L_GRAZE);
			}
		}
		return true;
	}

	private void endClash(LifeGoal g) {
		clashT = 0;
		rival = null;
		setOxPose(-1);
		g.begin(L_IDLE, 40, -1);
	}

	/** Дебаг/сцена: двоє биків бодаються. */
	public static boolean forceClash(TurEntity a, TurEntity b) {
		a.nextClash = b.nextClash = 0;
		a.startClash(b);
		return true;
	}

	// ---------------------------------------------------------------- дике — не приручається

	@Override
	public boolean isFood(ItemStack st) {
		return false;
	}

	@Override
	public InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player.getItemInHand(hand).isEmpty() && player.isShiftKeyDown() && !level().isClientSide) {
			player.displayClientMessage(Component.literal("§7Дикий тур. Такого не приручиш — краще тримайся віддалік."), true);
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}

	@Override
	public boolean canBeLeashed(Player p) {
		return false;
	}

	@Nullable
	@Override
	public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob other) {
		return SettlementContent.tur.create(level);
	}

	@Override
	public float getVoicePitch() {
		return isBaby() ? 1.2F : bull() ? 0.45F + random.nextFloat() * 0.06F : 0.55F + random.nextFloat() * 0.08F;
	}

	@Override
	public boolean removeWhenFarAway(double d) {
		return false;
	}

	// ---------------------------------------------------------------- поява стадом

	static class Herd extends AgeableMob.AgeableMobGroupData {
		int n;

		Herd() {
			super(false);
		}
	}

	@Nullable
	@Override
	public SpawnGroupData finalizeSpawn(ServerLevelAccessor l, DifficultyInstance diff, MobSpawnType why, @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
		SpawnGroupData r = super.finalizeSpawn(l, diff, why, data, tag);
		if (why == MobSpawnType.BREEDING)
			return r;
		Herd h = data instanceof Herd hd ? hd : new Herd();
		RandomSource rs = l.getRandom();
		// у стаді: перші — корови, далі телята; бик трапляється рідко (частіше бики ходять окремо)
		if (h.n >= 2 && rs.nextInt(5) < 2)
			setAge(-24000);
		else
			setBull(h.n == 0 ? rs.nextInt(5) == 0 : false);
		if (why == MobSpawnType.SPAWN_EGG || why == MobSpawnType.COMMAND)
			setBull(rs.nextInt(3) == 0);
		h.n++;
		return h;
	}

	public static boolean canSpawn(EntityType<TurEntity> type, LevelAccessor l, MobSpawnType why, BlockPos pos, RandomSource rs) {
		return l.getBlockState(pos.below()).is(Blocks.GRASS_BLOCK) && l.getRawBrightness(pos, 0) > 8 && (why != MobSpawnType.NATURAL || rs.nextInt(3) == 0);
	}

	@Override
	public void addAdditionalSaveData(CompoundTag t) {
		super.addAdditionalSaveData(t);
		t.putBoolean("Bull", bull());
		t.putLong("NextClash", nextClash);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag t) {
		super.readAdditionalSaveData(t);
		setBull(t.getBoolean("Bull"));
		nextClash = t.getLong("NextClash");
	}

	/** /olenchik tur stado|byk|bij|vovk|info */
	public static String debug(ServerLevel l, net.minecraft.server.level.ServerPlayer sp, String what) {
		Vec3 f = Vec3.directionFromRotation(0, sp.getYRot());
		Vec3 at = sp.position().add(f.scale(14));
		switch (what) {
			case "stado", "vovk" -> {
				TurEntity calf = null;
				for (int i = 0; i < 6; i++) {
					TurEntity t = SettlementContent.tur.create(l);
					if (t == null)
						continue;
					BlockPos p = l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
							BlockPos.containing(at.x + l.random.nextGaussian() * 3, at.y, at.z + l.random.nextGaussian() * 3));
					t.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, l.random.nextFloat() * 360, 0);
					if (i >= 4) {
						t.setAge(-24000);
						calf = t;
					} else
						t.setBull(i == 0 && "stado".equals(what) && l.random.nextBoolean());
					l.addFreshEntity(t);
				}
				if ("vovk".equals(what) && calf != null) {
					Wolf w = EntityType.WOLF.create(l);
					if (w != null) {
						Vec3 wp = calf.position().add(f.scale(9));
						w.moveTo(wp.x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(wp.x), (int) Math.floor(wp.z)), wp.z, 0, 0);
						l.addFreshEntity(w);
						w.setTarget(calf);
					}
					return "Стадо з телятами, а до теляти скрадається вовк.";
				}
				return "Стадо турів (корови з телятами).";
			}
			case "byk" -> {
				TurEntity t = SettlementContent.tur.create(l);
				if (t == null)
					return "?";
				t.moveTo(at.x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z)), at.z, sp.getYRot() + 180, 0);
				t.setBull(true);
				l.addFreshEntity(t);
				return "Бик-тур.";
			}
			case "bij" -> {
				Vec3 side = new Vec3(-f.z, 0, f.x);
				TurEntity a = null, b = null;
				for (int i = 0; i < 2; i++) {
					TurEntity t = SettlementContent.tur.create(l);
					if (t == null)
						return "?";
					Vec3 p = at.add(side.scale(i == 0 ? -3 : 3));
					t.moveTo(p.x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p.x), (int) Math.floor(p.z)), p.z, 0, 0);
					t.setBull(true);
					l.addFreshEntity(t);
					if (i == 0)
						a = t;
					else
						b = t;
				}
				forceClash(a, b);
				return "Два бики бодаються.";
			}
			default -> {
				StringBuilder sb = new StringBuilder("Тури поруч:");
				for (TurEntity t : l.getEntitiesOfClass(TurEntity.class, sp.getBoundingBox().inflate(48)))
					sb.append("\n ").append((int) Math.sqrt(t.distanceToSqr(sp))).append(" м — ").append(t.info());
				return sb.toString();
			}
		}
	}

	public String info() {
		return (isBaby() ? "теля" : bull() ? "бик" : "корова") + " hp " + (int) getHealth() + (foe != null ? " foe" + (chargeT > 0 ? " charge" : threatT > 0 ? " paw" : "") : "")
				+ (clashT > 0 ? " clash " + clashT : "") + (wadeT > 0 ? " wade " + wadeT : "") + (lying() ? " lying" : "");
	}
}
