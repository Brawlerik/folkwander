package net.mcreator.mythologyolenchik.sky;

import java.util.List;
import java.util.function.Supplier;

import net.mcreator.mythologyolenchik.settlement.SkyShip;
import net.mcreator.mythologyolenchik.settlement.SkyWorld;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Летючий корабель на ходу (K5, N1): блоки корабля з майстерні несе сутність. Кермує гравець за штурвалом — як човном:
 * рух рахує клієнт керманича, сервер лише перевіряє. W/S — хід, A/D — поворот, пробіл — угору, Ctrl (біг) — униз,
 * Shift — зійти (корабель зависає на місці й чекає).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public class AirShipEntity extends Entity {
	public static EntityType<AirShipEntity> TYPE;
	/** Керування з клієнта: {вперед, вбік, угору, униз}; на сервері — null. */
	public static Supplier<float[]> INPUT;

	private float speed;

	public AirShipEntity(EntityType<? extends AirShipEntity> type, Level level) {
		super(type, level);
		setNoGravity(true);
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.ENTITY_TYPE, h -> h.register(new ResourceLocation("mythology_olenchik", "air_ship"),
				TYPE = EntityType.Builder.<AirShipEntity>of(AirShipEntity::new, MobCategory.MISC).sized(4.5F, 4F).clientTrackingRange(16).updateInterval(1)
						.build("air_ship")));
	}

	public static AirShipEntity spawn(ServerLevel level, Vec3 at, float yaw) {
		if (TYPE == null)
			return null;
		AirShipEntity e = new AirShipEntity(TYPE, level);
		e.moveTo(at.x, at.y, at.z, yaw, 0);
		level.addFreshEntity(e);
		return e;
	}

	public List<SkyShip.Piece> pieces() {
		return SkyShip.ship(5);
	}

	@Override
	protected void defineSynchedData() {
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}

	@Override
	public boolean isPickable() {
		return !isRemoved();
	}

	@Override
	public boolean canBeCollidedWith() {
		return true;
	}

	@Override
	public boolean hurt(DamageSource source, float amount) {
		return false;
	}

	@Override
	public InteractionResult interact(Player player, InteractionHand hand) {
		if (player.isSecondaryUseActive() || isVehicle())
			return InteractionResult.PASS;
		if (!level().isClientSide)
			player.startRiding(this);
		return InteractionResult.sidedSuccess(level().isClientSide);
	}

	@Override
	public LivingEntity getControllingPassenger() {
		return getFirstPassenger() instanceof Player p ? p : null;
	}

	@Override
	protected void positionRider(Entity rider, Entity.MoveFunction move) {
		double r = Math.toRadians(getYRot());
		// біля штурвала на кормі: локальна точка (0, -3), над палубою
		double x = getX() + 3 * Math.sin(r), z = getZ() - 3 * Math.cos(r);
		move.accept(rider, x, getY() + SkyShip.SHIP_Y + 1, z);
	}

	@Override
	public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
		return new Vec3(rider.getX(), getY() + SkyShip.SHIP_Y + 1.1, rider.getZ());
	}

	@Override
	public void tick() {
		super.tick();
		if (isControlledByLocalInstance() && level().isClientSide && INPUT != null && getControllingPassenger() != null) {
			float[] in = INPUT.get();
			speed = Mth.clamp(speed + in[0] * 0.02F, -0.15F, 0.6F);
			if (in[0] == 0)
				speed *= 0.96F;
			setYRot(getYRot() - in[1] * 2.5F);
			double r = Math.toRadians(getYRot());
			double vy = in[2] > 0 ? 0.25 : in[3] > 0 ? -0.25 : 0;
			setDeltaMovement(-Math.sin(r) * speed, vy, Math.cos(r) * speed);
			move(MoverType.SELF, getDeltaMovement());
		} else if (!level().isClientSide && getControllingPassenger() == null) {
			speed = 0;
			setDeltaMovement(Vec3.ZERO);
		}
		if (!level().isClientSide)
			SkyWorld.shipTick(this);
	}

	@Override
	public boolean shouldRiderSit() {
		return false;
	}
}
