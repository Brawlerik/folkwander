package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/** Керується сценою. Після зупинки сцена відновить потрібні фігури зі свого стану. */
public final class ViyActorEntity extends Entity {
	public static final int VIY = 0, SERVANT = 1, PANNOCHKA = 2;
	public static final int IDLE = 0, WALK = 1, LIFT = 2, GAZE = 3, WINDUP = 4, SLAM = 5, RETREAT = 6, FLOAT = 7;
	private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(ViyActorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(ViyActorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> ACTION_START = SynchedEntityData.defineId(ViyActorEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(ViyActorEntity.class, EntityDataSerializers.INT);
	/** Ролі слуг: гасить свічки, стирає крейду, повертає Хомі голову, тримає повіки. */
	public static final int SNUFFER = 0, SCRAPER = 1, TURNER = 2, BEARER = 3;
	private long renewed;
	private int interpolation;
	private Vec3 destination = Vec3.ZERO;
	private float targetYaw;

	public ViyActorEntity(EntityType<? extends ViyActorEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		setInvulnerable(true);
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(ROLE, VIY);
		entityData.define(ACTION, IDLE);
		entityData.define(ACTION_START, 0);
		entityData.define(KIND, BEARER);
	}

	public int kind() { return entityData.get(KIND); }

	@Override
	public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
		return switch (role()) {
			case SERVANT -> net.minecraft.world.entity.EntityDimensions.scalable(.8F, 1.3F);
			case PANNOCHKA -> net.minecraft.world.entity.EntityDimensions.scalable(.6F, 1.7F);
			default -> net.minecraft.world.entity.EntityDimensions.scalable(2.4F, 2.6F);
		};
	}

	@Override
	public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
		super.onSyncedDataUpdated(key);
		if (ROLE.equals(key))
			refreshDimensions();
	}

	void kind(int kind) {
		if (kind != kind())
			entityData.set(KIND, kind);
	}

	@Override
	public boolean isPickable() { return role() != PANNOCHKA && isAlive(); }

	@Override
	public boolean isAttackable() { return role() == SERVANT; }

	@Override
	public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
		if (!level().isClientSide && source.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
			ViyFight.struck(this, player);
		return role() == SERVANT;
	}

	@Override
	public net.minecraft.world.InteractionResult interact(net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
		if (hand != net.minecraft.world.InteractionHand.MAIN_HAND)
			return net.minecraft.world.InteractionResult.PASS;
		if (!level().isClientSide && player instanceof net.minecraft.server.level.ServerPlayer sp)
			ViyFight.touched(this, sp);
		return net.minecraft.world.InteractionResult.sidedSuccess(level().isClientSide);
	}

	public int role() { return entityData.get(ROLE); }
	public int action() { return entityData.get(ACTION); }
	public float actionAge(float partial) { return Math.max(0, (int) level().getGameTime() - entityData.get(ACTION_START) + partial); }

	void direct(int role, int action, Vec3 position, float yaw) {
		renewed = level().getGameTime();
		if (role != role()) {
			entityData.set(ROLE, role);
			refreshDimensions();
		}
		if (action != action()) {
			entityData.set(ACTION, action);
			entityData.set(ACTION_START, (int) level().getGameTime());
		}
		moveTo(position.x, position.y, position.z, yaw, 0);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			if (interpolation > 0) {
				Vec3 next = position().lerp(destination, 1.0 / interpolation);
				setPos(next.x, next.y, next.z);
				setYRot(Mth.rotLerp(1F / interpolation, getYRot(), targetYaw));
				interpolation--;
			}
		} else if (level().getGameTime() - renewed > 65) {
			discard();
		}
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
		destination = new Vec3(x, y, z);
		targetYaw = yaw;
		interpolation = teleport || position().distanceToSqr(destination) > 49 ? 1 : 12;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) { }

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) { }

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}
}
