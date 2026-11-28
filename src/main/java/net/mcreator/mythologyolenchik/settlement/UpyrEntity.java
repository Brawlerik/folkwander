package net.mcreator.mythologyolenchik.settlement;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Упир. Сцену веде {@link Upyr}: уночі він виповзає з просілої могили, бреде своїм же брудним слідом до вікна рідної хати
 * й стукає; на світанку повертається й іде в землю, а вдень лежить у труні в склепі. Звичайна зброя його не бере — лише
 * осиковий кілок. Вогонь у руці гравця чи запалена свічка на вікні його відганяють.
 */
public class UpyrEntity extends Monster {
	public static final int WALK = 0, KNOCK = 1, SLEEP = 2, RECOIL = 3, RISE = 4, SINK = 5, REST = 6;
	private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(UpyrEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> STATE_START = SynchedEntityData.defineId(UpyrEntity.class, EntityDataSerializers.INT);

	int settlement = -1;
	@Nullable BlockPos grave, window;
	private int knocks, recoilCooldown;
	private Vec3 anchor = Vec3.ZERO;

	public UpyrEntity(EntityType<? extends UpyrEntity> type, Level level) {
		super(type, level);
		xpReward = 10;
		setPersistenceRequired();
	}

	public static AttributeSupplier.Builder createAttributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.24)
				.add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 24).add(Attributes.ARMOR, 2)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6);
	}

	@Override
	protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(STATE, WALK);
		entityData.define(STATE_START, 0);
	}

	@Override
	protected void registerGoals() {
		goalSelector.addGoal(0, new FloatGoal(this));
		goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, false) {
			@Override
			public boolean canUse() { return state() == WALK && super.canUse(); }

			@Override
			public boolean canContinueToUse() { return state() == WALK && super.canContinueToUse(); }
		});
		targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
				p -> Upyr.huntable(this, p)));
	}

	public int state() { return entityData.get(STATE); }

	public float stateAge(float partial) {
		return Math.max(0, (int) level().getGameTime() - entityData.get(STATE_START) + partial);
	}

	void setState(int state) {
		if (state == state())
			return;
		entityData.set(STATE, state);
		entityData.set(STATE_START, (int) level().getGameTime());
		boolean still = state == SLEEP || state == RISE || state == SINK || state == REST;
		noPhysics = still;
		setNoGravity(still);
		if (still) {
			getNavigation().stop();
			setTarget(null);
			setDeltaMovement(Vec3.ZERO);
			anchor = position();
		}
	}

	/** Покласти в труну: голова до узголів'я. */
	void lieIn(Vec3 at, float yaw) {
		moveTo(at.x, at.y, at.z, yaw, 0);
		setYHeadRot(yaw);
		yBodyRot = yaw;
		setState(SLEEP);
		anchor = at;
	}

	@Override
	public boolean isPushable() { return state() == WALK || state() == KNOCK; }

	@Override
	protected void doPush(net.minecraft.world.entity.Entity e) {
		if (isPushable())
			super.doPush(e);
	}

	@Override
	public boolean removeWhenFarAway(double distance) { return false; }

	@Override
	protected boolean isSunBurnTick() { return false; }

	@Override
	public void aiStep() {
		int s = state();
		if (s == SLEEP || s == REST || s == RISE || s == SINK) {
			setDeltaMovement(Vec3.ZERO);
			if (!level().isClientSide) {
				float k = Math.min(1, stateAge(0) / 40F);
				double y = s == RISE ? anchor.y - 1.7 * (1 - k) : s == SINK ? anchor.y - 1.7 * k : anchor.y;
				setPos(anchor.x, y, anchor.z);
				if ((s == RISE || s == SINK) && tickCount % 3 == 0)
					((ServerLevel) level()).sendParticles(ParticleTypes.MYCELIUM, getX(), anchor.y + 0.1, getZ(), 6, 0.4, 0.05, 0.4, 0);
				if (s == RISE && k >= 1)
					setState(WALK);
				if (s == SINK && k >= 1)
					discard();
				if (s == REST) {
					if (tickCount % 4 == 0)
						((ServerLevel) level()).sendParticles(ParticleTypes.SOUL, getX(), getY() + 1, getZ(), 1, 0.3, 0.4, 0.3, 0.01);
					if (stateAge(0) > 90) {
						((ServerLevel) level()).sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1, getZ(), 24, 0.3, 0.6, 0.3, 0.02);
						level().playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.HOSTILE, 1F, 0.8F);
						discard();
					}
				}
			}
			updateSwingTime();
			return;
		}
		super.aiStep();
		if (level().isClientSide)
			return;
		if (recoilCooldown > 0)
			recoilCooldown--;
		Player fire = level().getNearestPlayer(this, 4.5);
		if (fire != null && holdsFire(fire) && recoilCooldown == 0) {
			setState(RECOIL);
			setTarget(null);
			Vec3 away = position().subtract(fire.position()).normalize().scale(5);
			getNavigation().moveTo(getX() + away.x, getY(), getZ() + away.z, 1.2);
			playSound(SoundEvents.CAT_HISS, 1F, 0.45F);
			recoilCooldown = 60;
			return;
		}
		if (s == RECOIL) {
			if (stateAge(0) > 40)
				setState(WALK);
			return;
		}
		if (getTarget() != null) {
			if (s == KNOCK)
				setState(WALK);
			return;
		}
		Upyr.wander(this);
	}

	/** До вікна; біля шибки стукає. Повертає true, якщо вікно під захистом (свічка). */
	void goKnock() {
		if (window == null)
			return;
		Vec3 at = Vec3.atBottomCenterOf(window);
		if (state() != KNOCK) {
			if (position().distanceToSqr(at) > 2.2) {
				if (getNavigation().isDone() || tickCount % 40 == 0)
					getNavigation().moveTo(at.x, at.y, at.z, 0.8);
				return;
			}
			if (Upyr.guarded(level(), window)) {
				setState(RECOIL);
				playSound(SoundEvents.CAT_HISS, 1F, 0.5F);
				Upyr.warded(this);
				return;
			}
			getNavigation().stop();
			setState(KNOCK);
			knocks = 0;
		}
		BlockPos glass = Upyr.glassOf(level(), window);
		if (glass != null)
			getLookControl().setLookAt(Vec3.atCenterOf(glass));
		int t = (int) stateAge(0) % 50;
		if (t == 2 || t == 9 || t == 16) {
			level().playSound(null, glass != null ? glass : window, GraveContent.upyrKnock, SoundSource.HOSTILE, 1.1F, 0.9F + random.nextFloat() * 0.1F);
			if (t == 16)
				Upyr.knocked(this, ++knocks);
		}
		if (Upyr.guarded(level(), window)) {
			setState(RECOIL);
			Upyr.warded(this);
		}
	}

	static boolean holdsFire(Player p) {
		return isFire(p.getMainHandItem()) || isFire(p.getOffhandItem());
	}

	private static boolean isFire(ItemStack st) {
		return st.is(Items.TORCH) || st.is(Items.SOUL_TORCH) || st.is(Items.LANTERN) || st.is(Items.SOUL_LANTERN);
	}

	static boolean litCandle(BlockState st) {
		return st.is(net.minecraft.tags.BlockTags.CANDLES) && st.getValue(AbstractCandleBlock.LIT);
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
			return super.hurt(source, amount);
		if (!(source.getEntity() instanceof Player player) || source.getDirectEntity() != player) {
			return false;
		}
		if (!player.getMainHandItem().is(SettlementContent.aspenStake)) {
			if (player instanceof ServerPlayer sp)
				sp.displayClientMessage(Component.literal("§4Удар відскакує, мов від мокрої колоди. Тут потрібен осиковий кілок."), true);
			playSound(SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 0.5F, 0.5F);
			return false;
		}
		if (state() == SLEEP) {
			Upyr.stakedAsleep(this, player);
			return super.hurt(level().damageSources().playerAttack(player), Float.MAX_VALUE);
		}
		if (state() == RISE || state() == SINK || state() == REST)
			return false;
		return super.hurt(source, Math.max(amount, 7));
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (level() instanceof ServerLevel l) {
			l.sendParticles(ParticleTypes.WHITE_ASH, getX(), getY() + 1, getZ(), 80, 0.4, 0.8, 0.4, 0.02);
			l.sendParticles(ParticleTypes.LARGE_SMOKE, getX(), getY() + 1, getZ(), 20, 0.3, 0.6, 0.3, 0.02);
			l.playSound(null, blockPosition(), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.2F, 0.6F);
			Upyr.died(this, source.getEntity() instanceof ServerPlayer sp ? sp : null);
		}
	}

	@Override
	protected void tickDeath() {
		// розсипається на попіл одразу, без перекидання
		if (!level().isClientSide && !isRemoved())
			remove(RemovalReason.KILLED);
	}

	@Override
	protected SoundEvent getAmbientSound() { return state() == SLEEP ? null : GraveContent.upyrGroan; }

	@Override
	protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.ZOMBIE_VILLAGER_HURT; }

	@Override
	protected SoundEvent getDeathSound() { return SoundEvents.ZOMBIE_VILLAGER_DEATH; }

	@Override
	protected void playStepSound(BlockPos pos, BlockState st) { playSound(SoundEvents.MUD_STEP, 0.4F, 0.8F); }

	@Override
	public int getAmbientSoundInterval() { return 220; }

	@Override
	public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
		boolean hit = super.doHurtTarget(target);
		if (hit && target instanceof LivingEntity living)
			living.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS, 100, 0));
		return hit;
	}

	@Override
	public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("Settlement", settlement);
		tag.putInt("State", state());
		if (grave != null)
			tag.put("Grave", NbtUtils.writeBlockPos(grave));
		if (window != null)
			tag.put("Window", NbtUtils.writeBlockPos(window));
		tag.putDouble("AX", anchor.x);
		tag.putDouble("AY", anchor.y);
		tag.putDouble("AZ", anchor.z);
	}

	@Override
	public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		settlement = tag.getInt("Settlement");
		grave = tag.contains("Grave") ? NbtUtils.readBlockPos(tag.getCompound("Grave")) : null;
		window = tag.contains("Window") ? NbtUtils.readBlockPos(tag.getCompound("Window")) : null;
		setState(tag.getInt("State"));
		anchor = new Vec3(tag.getDouble("AX"), tag.getDouble("AY"), tag.getDouble("AZ"));
	}

	static float yawTo(Vec3 from, Vec3 to) {
		return (float) (Mth.atan2(to.z - from.z, to.x - from.x) * Mth.RAD_TO_DEG) - 90;
	}
}
