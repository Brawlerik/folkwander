package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Comparator;
import java.util.ArrayList;

/**
 * Млин, що встає: на час дива блоки млина забрано зі світу й малюються тут — він підіймається на центральній палі, обертається
 * довкола себе, а колесо крутиться; потім сідає назад, і блоки повертаються на місце.
 */
public class MillEntity extends Entity implements IEntityAdditionalSpawnData {
	public static final int RISE = 60, SPIN = 180, LAND = 240;
	public static final float LIFT = 2F;

	/** Блок млина в локальних координатах (як у Builder: x до води, z=0 — фасад). */
	public record Piece(int x, int y, int z, BlockState state) {
	}

	private List<Piece> pieces = new ArrayList<>();
	private Direction facing = Direction.NORTH;
	private BlockPos origin = BlockPos.ZERO;
	private int age;

	public MillEntity(EntityType<? extends MillEntity> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Забрати блоки млина зі світу й почати диво. */
	static MillEntity start(ServerLevel l, BlockPos origin, Direction facing, int waterY) {
		MillEntity e = new MillEntity(SettlementContent.mill, l);
		e.origin = origin;
		e.facing = facing;
		e.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
		Rotation inv = inverse(Builder.rotationFor(facing));
		List<BlockPos> taken = new ArrayList<>();
		List<Boolean> wet = new ArrayList<>();
		for (int y = -3; y <= 13; y++)
			for (int z = -1; z <= 9; z++)
				for (int x = -1; x <= 13; x++) {
					if (!Mill.part(x, y, z))
						continue;
					BlockPos wp = Builder.toWorld(origin, facing, x, y, z);
					BlockState st = l.getBlockState(wp);
					if (st.isAir() || !st.getFluidState().isEmpty() && st.getBlock() == Blocks.WATER || st.getDestroySpeed(l, wp) < 0 || l.getBlockEntity(wp) != null)
						continue;
					e.pieces.add(new Piece(x, y, z, st.rotate(inv)));
					taken.add(wp);
					wet.add(x >= 11 && wp.getY() <= waterY);
				}
		for (int i = taken.size() - 1; i >= 0; i--)
			l.setBlock(taken.get(i), wet.get(i) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState(),
					Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
		l.addFreshEntity(e);
		l.playSound(null, origin, SoundEvents.WOOD_BREAK, SoundSource.AMBIENT, 2F, 0.5F);
		return e;
	}

	static Rotation inverse(Rotation r) {
		return switch (r) {
			case CLOCKWISE_90 -> Rotation.COUNTERCLOCKWISE_90;
			case COUNTERCLOCKWISE_90 -> Rotation.CLOCKWISE_90;
			default -> r;
		};
	}

	public List<Piece> pieces() {
		return pieces;
	}

	public Direction facing() {
		return facing;
	}

	public int age() {
		return age;
	}

	/** Висота підйому (блоки) і кут обертання (градуси) в момент t (тіки). */
	public static float lift(float t) {
		if (t < RISE)
			return LIFT * ease(t / RISE);
		if (t < SPIN)
			return LIFT;
		return LIFT * (1 - ease(Math.min(1, (t - SPIN) / (LAND - SPIN))));
	}

	public static float spin(float t) {
		if (t < RISE)
			return 0;
		if (t < SPIN)
			return 360F * ease((t - RISE) / (SPIN - RISE));
		return 360F;
	}

	private static float ease(float x) {
		return x * x * (3 - 2 * x);
	}

	@Override
	public void tick() {
		super.tick();
		age++;
		if (!(level() instanceof ServerLevel l))
			return;
		if (age % 20 == 0 && age < LAND) {
			l.playSound(null, blockPosition(), age < RISE || age > SPIN ? SoundEvents.WOOD_STEP : SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.AMBIENT, 1.2F,
					0.4F + random.nextFloat() * 0.2F);
			if (age == RISE || age == LAND - 20)
				l.playSound(null, blockPosition(), SoundEvents.CHICKEN_HURT, SoundSource.AMBIENT, 1.5F, 0.3F);
		}
		if (age >= LAND) {
			put(l);
			discard();
			Mill.landed(l);
		}
	}

	/** Повернути блоки у світ (знизу вгору). */
	private void put(ServerLevel l) {
		Rotation r = Builder.rotationFor(facing);
		List<Piece> sorted = new ArrayList<>(pieces);
		sorted.sort(Comparator.comparingInt(Piece::y));
		for (Piece p : sorted) {
			BlockPos wp = Builder.toWorld(origin, facing, p.x(), p.y(), p.z());
			BlockState cur = l.getBlockState(wp);
			if (cur.getDestroySpeed(l, wp) < 0 || l.getBlockEntity(wp) != null)
				continue;
			l.setBlock(wp, p.state().rotate(r), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		l.playSound(null, origin, SoundEvents.ANVIL_LAND, SoundSource.AMBIENT, 0.6F, 0.4F);
	}

	@Override
	public AABB getBoundingBoxForCulling() {
		return new AABB(getX() - 16, getY() - 4, getZ() - 16, getX() + 16, getY() + 22, getZ() + 16);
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
		t.putInt("Age", age);
		t.putInt("F", facing.get2DDataValue());
		t.put("O", NbtUtils.writeBlockPos(origin));
		ListTag list = new ListTag();
		for (Piece p : pieces) {
			CompoundTag c = new CompoundTag();
			c.putByte("x", (byte) p.x());
			c.putByte("y", (byte) p.y());
			c.putByte("z", (byte) p.z());
			c.put("s", NbtUtils.writeBlockState(p.state()));
			list.add(c);
		}
		t.put("Pieces", list);
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag t) {
		age = t.getInt("Age");
		facing = Direction.from2DDataValue(t.getInt("F"));
		origin = NbtUtils.readBlockPos(t.getCompound("O"));
		pieces = new ArrayList<>();
		for (Tag x : t.getList("Pieces", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) x;
			pieces.add(new Piece(c.getByte("x"), c.getByte("y"), c.getByte("z"), NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), c.getCompound("s"))));
		}
	}

	@Override
	public Packet<ClientGamePacketListener> getAddEntityPacket() {
		return NetworkHooks.getEntitySpawningPacket(this);
	}

	@Override
	public void writeSpawnData(FriendlyByteBuf buf) {
		buf.writeVarInt(age);
		buf.writeByte(facing.get2DDataValue());
		buf.writeVarInt(pieces.size());
		for (Piece p : pieces) {
			buf.writeByte(p.x());
			buf.writeByte(p.y());
			buf.writeByte(p.z());
			buf.writeVarInt(Block.getId(p.state()));
		}
	}

	@Override
	public void readSpawnData(FriendlyByteBuf buf) {
		age = buf.readVarInt();
		facing = Direction.from2DDataValue(buf.readByte());
		int n = buf.readVarInt();
		List<Piece> list = new ArrayList<>(n);
		for (int i = 0; i < n; i++)
			list.add(new Piece(buf.readByte(), buf.readByte(), buf.readByte(), Block.stateById(buf.readVarInt())));
		pieces = list;
	}
}
