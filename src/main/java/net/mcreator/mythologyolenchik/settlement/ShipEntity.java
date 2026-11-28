package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Корабель на ходу: справжні блоки корабля (ShipShapes) несе сутність, як хату на курячих ніжках. На борту — екіпаж
 * (живі SettlerEntity) і гравці-пасажири, кожен на своєму місці палуби. Рухом керує Ships (з тіку світу); біля
 * причалу чи на якорі блоки ставляться у світ, а сутність зникає — і навпаки, коли корабель відчалює.
 */
public class ShipEntity extends Entity implements IEntityAdditionalSpawnData {
	/** Блок корабля в локальних координатах (ніс — +z, y=0 — верхній шар води). */
	public record Piece(int x, int y, int z, BlockState state, @Nullable CompoundTag tag) {
	}

	private static final List<Piece>[] SHAPES = new List[2];

	private int kind;
	private String shipId = "";
	/** Тік, коли Ships востаннє вів корабель (на сервері): без керманича — зникає. */
	int driven;
	// плавний рух на клієнті
	private int lerpSteps;
	private double lx, ly, lz;
	private float lyaw;
	/** Швидкість на клієнті (для гойдання на хвилях). */
	public float speed, speedO;

	public ShipEntity(EntityType<? extends ShipEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	static ShipEntity create(Level l, int kind, String id, Vec3 at, float yaw) {
		ShipEntity e = new ShipEntity(SettlementContent.ship, l);
		e.kind = kind;
		e.shipId = id;
		e.moveTo(at.x, at.y, at.z, yaw, 0);
		e.driven = 0;
		return e;
	}

	public static List<Piece> shape(int kind) {
		int k = kind == ShipShapes.PIRATE ? 1 : 0;
		if (SHAPES[k] == null)
			SHAPES[k] = ShipShapes.build(k);
		return SHAPES[k];
	}

	public List<Piece> pieces() {
		return shape(kind);
	}

	public int kind() {
		return kind;
	}

	String shipId() {
		return shipId;
	}

	/** Поворот шаблону для напрямку носа (ніс шаблону — на південь, +z). */
	static Rotation rotationFor(Direction facing) {
		return switch (facing) {
			case WEST -> Rotation.CLOCKWISE_90;
			case NORTH -> Rotation.CLOCKWISE_180;
			case EAST -> Rotation.COUNTERCLOCKWISE_90;
			default -> Rotation.NONE;
		};
	}

	static BlockPos worldPos(BlockPos heart, Direction facing, int x, int y, int z) {
		return heart.offset(new BlockPos(x, y, z).rotate(rotationFor(facing)));
	}

	/** Точка палуби (локальні x, z) у світі для корабля в (cx, cz) з курсом yaw. */
	static Vec3 local(double cx, double y, double cz, float yaw, double x, double z) {
		double r = Math.toRadians(yaw), c = Math.cos(r), s = Math.sin(r);
		return new Vec3(cx + x * c - z * s, y, cz + x * s + z * c);
	}

	@Override
	public void tick() {
		super.tick();
		if (level().isClientSide) {
			speedO = speed;
			double ox = getX(), oz = getZ();
			if (lerpSteps > 0) {
				double nx = getX() + (lx - getX()) / lerpSteps, ny = getY() + (ly - getY()) / lerpSteps, nz = getZ() + (lz - getZ()) / lerpSteps;
				float ny2 = getYRot() + Mth.wrapDegrees(lyaw - getYRot()) / lerpSteps;
				lerpSteps--;
				setPos(nx, ny, nz);
				setYRot(ny2);
			}
			double v = Math.sqrt((getX() - ox) * (getX() - ox) + (getZ() - oz) * (getZ() - oz));
			speed += ((float) v - speed) * 0.1F;
			return;
		}
		if (driven == 0)
			driven = tickCount;
		if (tickCount - driven > 100)
			discard();
	}

	@Override
	public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
		lx = x;
		ly = y;
		lz = z;
		lyaw = yaw;
		lerpSteps = steps + 2;
	}

	// ------------------------------------------------------------------ люди на палубі

	@Override
	protected boolean canAddPassenger(Entity p) {
		return getPassengers().size() < 14;
	}

	@Override
	public boolean shouldRiderSit() {
		return false;
	}

	/** Місце на палубі: матроси — за списком ShipShapes.SLOTS, гравці — біля каюти. */
	int[] slotOf(Entity p) {
		int crew = 0, guests = 0;
		for (Entity q : getPassengers()) {
			if (q == p)
				break;
			if (q instanceof Player)
				guests++;
			else
				crew++;
		}
		return p instanceof Player ? ShipShapes.GUEST_SLOTS[guests % ShipShapes.GUEST_SLOTS.length] : ShipShapes.SLOTS[crew % ShipShapes.SLOTS.length];
	}

	@Override
	protected void positionRider(Entity p, Entity.MoveFunction f) {
		if (!hasPassenger(p))
			return;
		int[] s = slotOf(p);
		Vec3 at = local(getX(), getY() + ShipShapes.DECK_Y, getZ(), getYRot(), s[0], s[1]);
		f.accept(p, at.x, at.y, at.z);
		if (!(p instanceof Player) && p instanceof LivingEntity le) {
			float yaw = getYRot() + s[2];
			le.setYRot(yaw);
			le.setYBodyRot(yaw);
			if (!le.isSleeping())
				le.setYHeadRot(yaw);
		}
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity p) {
		return p.position();
	}

	@Override
	public double getPassengersRidingOffset() {
		return ShipShapes.DECK_Y;
	}

	// ------------------------------------------------------------------ не заважає

	@Override
	public boolean isPickable() {
		return false;
	}

	@Override
	public boolean isPushable() {
		return false;
	}

	@Override
	public boolean canBeCollidedWith() {
		return false;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public boolean isOnFire() {
		return false;
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return new AABB(getX() - 12, getY() - 2, getZ() - 12, getX() + 12, getY() + 19, getZ() + 12);
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double d) {
		return d < 256 * 256;
	}

	@Override
	protected void defineSynchedData() {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag t) {
		t.putInt("Kind", kind);
		t.putString("Ship", shipId);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag t) {
		kind = t.getInt("Kind");
		shipId = t.getString("Ship");
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}

	@Override
	public void writeSpawnData(FriendlyByteBuf buf) {
		buf.writeByte(kind);
		buf.writeFloat(getYRot());
	}

	@Override
	public void readSpawnData(FriendlyByteBuf buf) {
		kind = buf.readByte();
		float y = buf.readFloat();
		setYRot(y);
		yRotO = y;
		lyaw = y;
	}
}
