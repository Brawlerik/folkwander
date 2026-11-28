package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class WalkingGiant extends PathfinderMob {
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(WalkingGiant.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(WalkingGiant.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> BROTHER = SynchedEntityData.defineId(WalkingGiant.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<BlockPos> BED = SynchedEntityData.defineId(WalkingGiant.class, EntityDataSerializers.BLOCK_POS);
	private static final EntityDataAccessor<Integer> PALETTE = SynchedEntityData.defineId(WalkingGiant.class, EntityDataSerializers.INT);
	/** Скільки тіків триває підйом з пагорба (і зворотне вкладання). */
	public static final int RISE = 110;
	private BlockPos origin = BlockPos.ZERO;
	private int angry;
	private Vec3 direction;
	private int steps;
	/** Велетень іде на своє лежбище й лягає назад тим самим рухом, яким вставав, а тоді знову стає пагорбом. */
	private boolean bedding;

	public WalkingGiant(EntityType<? extends WalkingGiant> type, Level level) {
		super(type, level);
		setPersistenceRequired();
		setMaxUpStep(1.5F);
	}

	static AttributeSupplier.Builder attributes() {
		return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 150)
				.add(Attributes.MOVEMENT_SPEED, .2).add(Attributes.ATTACK_DAMAGE, 10)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 48);
	}

	@Override protected void defineSynchedData() {
		super.defineSynchedData();
		entityData.define(KIND, 0);
		entityData.define(AGE, 0);
		entityData.define(BROTHER, 0);
		entityData.define(BED, BlockPos.ZERO);
		entityData.define(PALETTE, 0);
	}

	public int variant() { return entityData.get(KIND); }
	public int wakeTicks() { return entityData.get(AGE); }
	public int part() { return entityData.get(BROTHER); }
	/** Центр лежбища — з нього (і виду) будується тіло з блоків, однакове на сервері й у клієнті. */
	public BlockPos bed() { return entityData.get(BED); }
	void bed(BlockPos at, int ground) {
		entityData.set(BED, at.immutable());
		entityData.set(PALETTE, ground);
	}
	public GiantBody body() { return GiantBody.of(variant(), part(), bed().asLong(), entityData.get(PALETTE)); }
	public BlockPos origin() { return origin; }
	public boolean bedding() { return bedding; }
	void toBed() { bedding = true; steps = 0; }

	void begin(BlockPos at, int sibling, int type, boolean hostile) {
		origin = at.immutable();
		entityData.set(BROTHER, sibling);
		entityData.set(KIND, Math.max(0, Math.min(5, type)));
		angry = hostile ? 120 : 0;
		setCustomName(Component.literal(type == 5 ? sibling == 0 ? "Старший брат" : "Молодший брат"
				: WaysideSites.Site.values()[WaysideSites.Site.FOREST_GIANT.ordinal() + variant()].title));
	}

	@Override protected void customServerAiStep() {
		super.customServerAiStep();
		if (!(level() instanceof ServerLevel level))
			return;
		if (bedding) {
			bedStep(level);
			return;
		}
		if (wakeTicks() < RISE) {
			entityData.set(AGE, wakeTicks() + 1);
			if (wakeTicks() % 16 == 0) {
				playSound(SoundEvents.RAVAGER_STEP, 2.1F, .43F);
				level.sendParticles(ParticleTypes.POOF, getX(), getY() + .3, getZ(), 28, 2, .4, 2, .01);
			}
			return;
		}
		if (angry > 0 && --angry % 40 == 8) {
			playSound(SoundEvents.RAVAGER_ROAR, 2, .53F);
			for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, getBoundingBox().inflate(3, 0, 3)))
				if (!player.isCreative() && !player.isSpectator() && Math.abs(player.getY() - getY()) < 3)
					player.knockback(1.15, getX() - player.getX(), getZ() - player.getZ());
		}
		if (getBlockY() < level.getMinBuildHeight() + 3)
			return;
		if (steps <= 0 && tickCount % 130 == 15) {
			if (level.getNearestPlayer(getX(), getY(), getZ(), 22, false) != null)
				return;
			Vec3 home = Vec3.atCenterOf(origin);
			Vec3 toward = home.subtract(position()).multiply(1, 0, 1);
			direction = toward.horizontalDistanceSqr() > 196 ? toward.normalize()
					: new Vec3(random.nextDouble() - .5, 0, random.nextDouble() - .5).normalize();
			steps = 32 + random.nextInt(50);
		}
		if (steps > 0 && direction != null) {
			Vec3 shift = direction.scale(.14);
			BlockPos down = BlockPos.containing(position().add(shift.scale(4)).add(0, -.2, 0));
			if (!level.hasChunkAt(down) || !level.getBlockState(down).blocksMotion() || !level.noCollision(this, getBoundingBox().move(shift))) {
				steps = 0;
				return;
			}
			steps--;
			setDeltaMovement(shift.x, getDeltaMovement().y, shift.z);
			float yaw = (float)Math.toDegrees(Math.atan2(-shift.x, shift.z));
			setYRot(yaw);
			yBodyRot = yaw;
			if (tickCount % 13 == 0)
				playSound(SoundEvents.RAVAGER_STEP, 1.9F, .5F);
		}
	}

	@Override public AABB getBoundingBoxForCulling() {
		return super.getBoundingBoxForCulling().inflate(22, 10, 28);
	}

	@Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer server && hand == InteractionHand.MAIN_HAND)
			SleepingGiants.talk(this, server);
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	private void bedStep(ServerLevel level) {
		BlockPos bed = SleepingGiants.bedOf(this, level);
		if (bed == null) {
			bedding = false;
			return;
		}
		Vec3 target = Vec3.atBottomCenterOf(bed.offset(body().standCell()));
		Vec3 to = target.subtract(position()).multiply(1, 0, 1);
		if (wakeTicks() >= RISE && to.horizontalDistanceSqr() > .0004) {
			// крок за кроком до лежбища — без жодних перескоків
			Vec3 shift = to.horizontalDistanceSqr() < .0196 ? to : to.normalize().scale(.14);
			if (!level.noCollision(this, getBoundingBox().move(shift))) {
				bedding = false;
				return;
			}
			setDeltaMovement(shift.x, getDeltaMovement().y, shift.z);
			if (shift.horizontalDistanceSqr() > .001) {
				float yaw = (float) Math.toDegrees(Math.atan2(-shift.x, shift.z));
				setYRot(yaw);
				yBodyRot = yaw;
			}
			if (tickCount % 13 == 0)
				playSound(SoundEvents.RAVAGER_STEP, 1.9F, .5F);
			return;
		}
		setDeltaMovement(0, getDeltaMovement().y, 0);
		// розвертається так, як лежав, і поволі опускається — зворотний рух підйому
		float diff = net.minecraft.util.Mth.wrapDegrees(-getYRot());
		if (wakeTicks() >= RISE && Math.abs(diff) > 2) {
			setYRot(getYRot() + net.minecraft.util.Mth.clamp(diff, -3, 3));
			yBodyRot = getYRot();
			yHeadRot = getYRot();
			return;
		}
		setYRot(0);
		yBodyRot = yHeadRot = 0;
		if (wakeTicks() > 0) {
			entityData.set(AGE, wakeTicks() - 1);
			if (wakeTicks() % 16 == 0) {
				playSound(SoundEvents.RAVAGER_STEP, 2.1F, .4F);
				level.sendParticles(ParticleTypes.POOF, getX(), getY() + .3, getZ(), 24, 2.5, .4, 2.5, .01);
			}
			return;
		}
		int r = tickCount % 20 == 0 ? SleepingGiants.settle(this, level) : 1;
		if (r == 2)
			bedding = false; // лежбище чимось завалене — встає знову
	}

	@Override public void addAdditionalSaveData(CompoundTag tag) {
		super.addAdditionalSaveData(tag);
		tag.putLong("RestSite", origin.asLong());
		tag.putInt("Brother", part());
		tag.putLong("Bed", bed().asLong());
		tag.putInt("Palette", entityData.get(PALETTE));
		tag.putInt("Variant", variant());
		tag.putInt("Rise", wakeTicks());
		tag.putInt("Angry", angry);
		tag.putBoolean("Bedding", bedding);
	}

	@Override public void readAdditionalSaveData(CompoundTag tag) {
		super.readAdditionalSaveData(tag);
		begin(BlockPos.of(tag.getLong("RestSite")), tag.getInt("Brother"), tag.getInt("Variant"), false);
		entityData.set(AGE, tag.getInt("Rise"));
		bed(BlockPos.of(tag.getLong("Bed")), tag.getInt("Palette"));
		angry = tag.getInt("Angry");
		bedding = tag.getBoolean("Bedding");
	}
}
