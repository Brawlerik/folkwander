package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.BlockPos;

public class RotorBlockEntity extends BlockEntity {
	/** Скільки тіків триває набирання води журавлем: опустити, зачерпнути, витягти. */
	public static final int DRAW = 160;
	private double lastFrame = -1;
	private float phase;
	/** Коли журавель почали тягти по воду (час світу); -1 — стоїть. */
	private long drawStart = -1;

	/** Гальмо зупиняє крила в поточному положенні, без стрибка до нульового кута. */
	public float rotation(float partialTick, float speed) {
		if (level == null)
			return phase;
		double now = level.getGameTime() + (double) partialTick;
		if (lastFrame >= 0)
			phase = (phase + (float) Math.max(0, Math.min(5, now - lastFrame)) * speed) % 360;
		lastFrame = now;
		return phase;
	}

	public RotorBlockEntity(BlockPos pos, BlockState state) {
		this(DecorBlocks.ROTOR_ENTITY, pos, state);
	}

	public RotorBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
	}

	/** Хтось уже тягне цей журавель. */
	public boolean busy(long now) {
		return drawStart >= 0 && now - drawStart < DRAW + 10;
	}

	/** Скільки тіків від початку набирання (або -1, як не тягнуть). */
	public float drawAge(float partial) {
		if (level == null || drawStart < 0)
			return -1;
		float u = level.getGameTime() - drawStart + partial;
		return u >= 0 && u < DRAW ? u : -1;
	}

	/** Почати набирати воду (сервер): журавель опускає відро в криницю й витягає повне. */
	public void draw(long now) {
		drawStart = now;
		setChanged();
		if (level != null)
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		tag.putLong("Draw", drawStart);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		drawStart = tag.contains("Draw") ? tag.getLong("Draw") : -1;
	}

	@Override
	public CompoundTag getUpdateTag() {
		CompoundTag t = super.getUpdateTag();
		t.putLong("Draw", drawStart);
		return t;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public AABB getRenderBoundingBox() {
		return new AABB(worldPosition).inflate(5);
	}
}
