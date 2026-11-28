package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.ArrayList;

/** Дороговказ: кожна стрілка — назва села, точний напрямок (кут) і відстань. */
public class SignpostBlockEntity extends BlockEntity {
	/** yaw — кут у градусах, як для повороту довкола осі Y: 0 — на схід, 90 — на північ. */
	public record Arm(String name, float yaw, int distance) {
	}

	private final List<Arm> arms = new ArrayList<>();

	public SignpostBlockEntity(BlockPos pos, BlockState state) {
		super(SettlementContent.signpostEntity, pos, state);
	}

	public List<Arm> arms() {
		return arms;
	}

	void setArms(List<Arm> list) {
		arms.clear();
		arms.addAll(list.subList(0, Math.min(4, list.size())));
		setChanged();
		if (level != null)
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		arms.clear();
		for (var t : tag.getList("Arms", 10)) {
			CompoundTag a = (CompoundTag) t;
			arms.add(new Arm(a.getString("Name"), a.getFloat("Yaw"), a.getInt("Dist")));
		}
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		ListTag list = new ListTag();
		for (Arm a : arms) {
			CompoundTag t = new CompoundTag();
			t.putString("Name", a.name());
			t.putFloat("Yaw", a.yaw());
			t.putInt("Dist", a.distance());
			list.add(t);
		}
		tag.put("Arms", list);
	}

	@Override
	public CompoundTag getUpdateTag() {
		return saveWithoutMetadata();
	}

	@Override
	public ClientboundBlockEntityDataPacket getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public AABB getRenderBoundingBox() {
		return new AABB(worldPosition).inflate(1.4, 0, 1.4).expandTowards(0, 1.2, 0);
	}
}
