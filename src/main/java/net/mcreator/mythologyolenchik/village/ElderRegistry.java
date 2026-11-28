package net.mcreator.mythologyolenchik.village;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;

/**
 * Де живуть мудрі старці (у кожному світі окремо). Потрібно, щоб в одному селищі був лише один старець:
 * сусіда в незавантаженому чанку не видно через getEntities, а тут він записаний.
 */
public class ElderRegistry extends SavedData {
	private static final String NAME = "mythology_olenchik_elders";
	/** Ближче за це — те саме селище. */
	public static final int VILLAGE_RADIUS = 128;

	private final Map<UUID, BlockPos> elders = new HashMap<>();

	public static ElderRegistry get(ServerLevel level) {
		return level.getDataStorage().computeIfAbsent(ElderRegistry::load, ElderRegistry::new, NAME);
	}

	/** Чи вже є інший старець поблизу (у цьому ж селищі). */
	public boolean hasOtherNear(UUID self, BlockPos pos) {
		long r2 = (long) VILLAGE_RADIUS * VILLAGE_RADIUS;
		for (Map.Entry<UUID, BlockPos> e : elders.entrySet()) {
			if (e.getKey().equals(self))
				continue;
			BlockPos p = e.getValue();
			long dx = p.getX() - pos.getX(), dz = p.getZ() - pos.getZ();
			if (dx * dx + dz * dz <= r2)
				return true;
		}
		return false;
	}

	public void register(UUID id, BlockPos pos) {
		BlockPos old = elders.put(id, pos.immutable());
		if (!pos.equals(old))
			setDirty();
	}

	public void unregister(UUID id) {
		if (elders.remove(id) != null)
			setDirty();
	}

	public static ElderRegistry load(CompoundTag tag) {
		ElderRegistry r = new ElderRegistry();
		for (Tag t : tag.getList("Elders", Tag.TAG_COMPOUND)) {
			CompoundTag c = (CompoundTag) t;
			r.elders.put(c.getUUID("Id"), BlockPos.of(c.getLong("Pos")));
		}
		return r;
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		ListTag list = new ListTag();
		elders.forEach((id, pos) -> {
			CompoundTag c = new CompoundTag();
			c.putUUID("Id", id);
			c.putLong("Pos", pos.asLong());
			list.add(c);
		});
		tag.put("Elders", list);
		return tag;
	}
}
