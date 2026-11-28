package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.Level;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.nbt.CompoundTag;

import net.minecraftforge.network.NetworkHooks;

/** Невидиме «сидіння»: житель сідає на лаву, призьбу чи просто на землю. Зникає, щойно на ньому нікого нема. */
public class SeatEntity extends Entity {
	private int empty;
	/** На землі (ноги вперед), а не на лаві чи сходинці. */
	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> FLOOR = net.minecraft.network.syncher.SynchedEntityData.defineId(SeatEntity.class,
			net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

	private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> STAIR = net.minecraft.network.syncher.SynchedEntityData.defineId(SeatEntity.class,
			net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);

	void stair(boolean value) {
		entityData.set(STAIR, value);
	}

	public boolean stair() {
		return entityData.get(STAIR);
	}

	public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
		setInvisible(true);
	}

	public static SeatEntity at(Level level, double x, double y, double z) {
		SeatEntity s = new SeatEntity(SettlementContent.seat, level);
		s.setPos(x, y, z);
		return s;
	}

	/** Сидіння, повернуте в бік yaw (куди дивиться той, хто сидить); floor — на землі. */
	public static SeatEntity at(Level level, double x, double y, double z, float yaw, boolean floor) {
		SeatEntity s = at(level, x, y, z);
		s.setYRot(yaw);
		s.yRotO = yaw;
		s.entityData.set(FLOOR, floor);
		return s;
	}

	public boolean floor() {
		return entityData.get(FLOOR);
	}

	/** Хто сидить, той не крутиться на лаві: тулуб — як сидіння, голова повертається не більше ніж на 80°. */
	private void clamp(Entity p) {
		float yaw = getYRot();
		if (p instanceof net.minecraft.world.entity.LivingEntity le) {
			le.yBodyRot = yaw;
			le.yBodyRotO = yaw;
			float h = net.minecraft.util.Mth.wrapDegrees(le.getYHeadRot() - yaw);
			float hc = net.minecraft.util.Mth.clamp(h, -80, 80);
			le.setYHeadRot(yaw + hc);
			le.yHeadRotO += hc - h;
		}
		float f = net.minecraft.util.Mth.wrapDegrees(p.getYRot() - yaw), g = net.minecraft.util.Mth.clamp(f, -80, 80);
		p.yRotO += g - f;
		p.setYRot(p.getYRot() + g - f);
	}

	@Override
	protected void positionRider(Entity p, Entity.MoveFunction move) {
		super.positionRider(p, move);
		if (!(p instanceof net.minecraft.world.entity.player.Player))
			clamp(p);
	}

	@Override
	public void onPassengerTurned(Entity p) {
		if (!(p instanceof net.minecraft.world.entity.player.Player))
			clamp(p);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide)
			return;
		if (getPassengers().isEmpty()) {
			if (++empty > 2)
				discard();
		} else
			empty = 0;
	}

	/** Устати: на вільне місце поруч (а не лишитися ногами в підлозі чи в сходинці). */
	@Override
	public net.minecraft.world.phys.Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity p) {
		net.minecraft.core.BlockPos base = net.minecraft.core.BlockPos.containing(getX(), getY() + 0.65, getZ());
		net.minecraft.core.BlockPos[] tries = {base, base.north(), base.south(), base.east(), base.west(), base.north().east(), base.north().west(), base.south().east(),
				base.south().west(), base.above()};
		for (net.minecraft.core.BlockPos q : tries) {
			net.minecraft.world.phys.Vec3 v = net.minecraft.world.entity.vehicle.DismountHelper.findSafeDismountLocation(p.getType(), level(), q, true);
			if (v != null)
				return v;
		}
		return new net.minecraft.world.phys.Vec3(getX(), base.getY() + 1, getZ());
	}

	@Override
	public double getPassengersRidingOffset() {
		return 0.0;
	}

	@Override
	protected void defineSynchedData() {
		entityData.define(FLOOR, false);
		entityData.define(STAIR, false);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag t) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag t) {
	}

	@Override
	public boolean shouldBeSaved() {
		return false;
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}
}
