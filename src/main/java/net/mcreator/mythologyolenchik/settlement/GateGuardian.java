package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import java.util.EnumSet;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class GateGuardian extends Monster {
	private static final EntityDataAccessor<Integer> ATTACK = SynchedEntityData.defineId(GateGuardian.class, EntityDataSerializers.INT);
	private int index = -1;
	private int elapsed, cooldown, combo;
	private float strikeYaw;
	GateGuardian(EntityType<? extends GateGuardian> type, Level level) { super(type, level); }
	static AttributeSupplier.Builder attributes() {
		return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 120).add(Attributes.ATTACK_DAMAGE, 10)
				.add(Attributes.ARMOR, 8).add(Attributes.MOVEMENT_SPEED, .22).add(Attributes.KNOCKBACK_RESISTANCE, .85);
	}
	void guardIndex(int i) { index = i; }
	@Override protected boolean shouldDespawnInPeaceful() { return false; }
	@Override public MobType getMobType() { return MobType.UNDEFINED; }
	@Override protected void registerGoals() {
		goalSelector.addGoal(2, new Combat());
		goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 16));
		targetSelector.addGoal(1, new HurtByTargetGoal(this, GateGuardian.class).setAlertOthers());
	}
	@Override protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(ATTACK, 0);
	}
	public int attackKind() { return entityData.get(ATTACK) / 64; }
	public int attackFrame() { return entityData.get(ATTACK) % 64; }
	public static int impact(int style) { return style == 2 ? 24 : 17; }

	private final class Combat extends Goal {
		private int pathDelay;

		Combat() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
		@Override public boolean requiresUpdateEveryTick() { return true; }
		@Override public boolean canUse() {
			LivingEntity target = getTarget();
			return isAlive() && target != null && target.isAlive()
					&& (!(target instanceof Player p) || !p.isCreative() && !p.isSpectator());
		}
		@Override public void stop() {
			entityData.set(ATTACK, 0);
			elapsed = 0;
			getNavigation().stop();
		}
		@Override public void tick() {
			LivingEntity target = getTarget();
			if (target == null)
				return;
			int style = attackKind();
			if (style != 0) {
				if (elapsed < 7)
					strikeYaw = direction(target);
				setYRot(strikeYaw);
				setYBodyRot(strikeYaw);
				setYHeadRot(strikeYaw);
				entityData.set(ATTACK, style * 64 + ++elapsed);
				if (elapsed == impact(style))
					strike(style);
				if (elapsed >= impact(style) + (style == 2 ? 18 : 12)) {
					entityData.set(ATTACK, 0);
					cooldown = 16;
				}
				return;
			}
			if (cooldown > 0)
				cooldown--;
			getLookControl().setLookAt(target, 26, 20);
			if (distanceToSqr(target) <= 13 && getSensing().hasLineOfSight(target)) {
				getNavigation().stop();
				if (cooldown > 0)
					return;
				int next = ++combo % 3 == 0 ? 2 : 1;
				elapsed = 0;
				strikeYaw = direction(target);
				entityData.set(ATTACK, 64 * next);
				playSound(SoundEvents.RAVAGER_ROAR, .7F, next == 2 ? .62F : .83F);
			} else if (--pathDelay <= 0) {
				pathDelay = 8;
				getNavigation().moveTo(target, 1.1);
			}
		}
	}

	private float direction(LivingEntity target) {
		return (float)(Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * 180 / Math.PI) - 90;
	}

	private void strike(int style) {
		if (!(level() instanceof ServerLevel level))
			return;
		Vec3 forward = Vec3.directionFromRotation(0, strikeYaw);
		Vec3 center = position().add(forward.scale(style == 2 ? 2.25 : 2.7));
		playSound(style == 2 ? SoundEvents.IRON_GOLEM_ATTACK : SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, .67F);
		level.sendParticles(style == 2 ? ParticleTypes.POOF : ParticleTypes.SWEEP_ATTACK,
				center.x, getY() + (style == 2 ? .35 : 1.4), center.z, style == 2 ? 23 : 2, .55, .18, .55, .02);
		double range = style == 2 ? 4.25 : 4.7;
		for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(range, 1.25, range),
				p -> p.isAlive() && !p.isCreative() && !p.isSpectator())) {
			Vec3 offset = player.position().subtract(position());
			if (Math.abs(offset.y) > 2.1 || offset.horizontalDistanceSqr() > range * range || !hasLineOfSight(player))
				continue;
			Vec3 flat = new Vec3(offset.x, 0, offset.z);
			double threshold = style == 2 ? .30 : .55;
			if (flat.lengthSqr() > .5 && flat.normalize().dot(forward) < threshold)
				continue;
			if (player.hurt(damageSources().mobAttack(this), style == 2 ? 15F : 10F)) {
				double strength = style == 2 ? 1.2 : .74;
				player.knockback(strength, -forward.x, -forward.z);
			}
		}
	}

	@Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (hand != InteractionHand.MAIN_HAND || !isAlive() || getTarget() != null)
			return InteractionResult.PASS;
		if (player instanceof net.minecraft.server.level.ServerPlayer server) {
			var leave = net.mcreator.mythologyolenchik.forest.ForestStory.bye("Відійти");
			var ask = new net.mcreator.mythologyolenchik.forest.ForestStory.Opt("Де ключ від брами?", () ->
					net.mcreator.mythologyolenchik.forest.ForestStory.show(server, this, "Чорт-вартовий",
							"Навіть якби знав, людино, тобі б не сказав.", java.util.List.of(leave)));
			net.mcreator.mythologyolenchik.forest.ForestStory.show(server, this, "Чорт-вартовий", "Хто ступає на поріг нижньої брами?",
					java.util.List.of(ask, leave));
		}
		return InteractionResult.sidedSuccess(level().isClientSide);
	}
	@Override protected void tickDeath() {
		if (++deathTime == 1) {
			getNavigation().stop();
			entityData.set(ATTACK, 0);
			playSound(SoundEvents.WARDEN_HURT, 1F, .65F);
		}
		if (level() instanceof ServerLevel level && deathTime >= 38) {
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1.2, getZ(), 80, .65, 1.2, .65, .17);
			playSound(SoundEvents.ENDERMAN_TELEPORT, 1.2F, .6F);
			DeepGate.defeated(level, this, index);
			discard();
		}
	}
	@Override public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putInt("GateIndex", index);
	}
	@Override public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		index = tag.contains("GateIndex") ? tag.getInt("GateIndex") : -1;
	}
}

