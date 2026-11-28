package net.mcreator.mythologyolenchik.forest;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Пам'ять лісів: що кожен ліс думає про кожного гравця. Ворожість росте від вирубки, убитих
 * звірів і нападів; прихильність — від дарів, порятунку звірів і послуг. Господар головного лісу
 * бачить пам'ять усіх лісів (II.36).
 */
public final class ForestMemory extends SavedData {
	private static final String NAME = "mythology_olenchik_forests";

	/** Прапорці пам'яті. */
	public static final int MET = 1, GIFTED = 2, HELPED_ANIMAL = 4, ATTACKED = 8, DEFEATED_LISOVYK = 16, SAVED_PEASANT = 32, DID_FAVOR = 64, WARNED = 128,
			ANSWERED = 256, GUARD_WARNED = 512, BANISHED = 1024, GOT_GIFT = 2048, REST_TALK = 4096, TASK_GIVEN = 8192, BASKET_OBSERVED = 16384;

	public static final class Mem {
		public float hostility, favor;
		public int flags, visits, logs, kills, gifts;
		public long lastSeen, calmUntil;

		public boolean has(int f) {
			return (flags & f) != 0;
		}

		CompoundTag save() {
			CompoundTag t = new CompoundTag();
			t.putFloat("h", hostility);
			t.putFloat("f", favor);
			t.putInt("fl", flags);
			t.putInt("v", visits);
			t.putInt("lg", logs);
			t.putInt("k", kills);
			t.putInt("g", gifts);
			t.putLong("ls", lastSeen);
			t.putLong("cu", calmUntil);
			return t;
		}

		static Mem load(CompoundTag t) {
			Mem m = new Mem();
			m.hostility = t.getFloat("h");
			m.favor = t.getFloat("f");
			m.flags = t.getInt("fl");
			m.visits = t.getInt("v");
			m.logs = t.getInt("lg");
			m.kills = t.getInt("k");
			m.gifts = t.getInt("g");
			m.lastSeen = t.getLong("ls");
			m.calmUntil = t.getLong("cu");
			return m;
		}
	}

	private final Map<UUID, Map<Long, Mem>> data = new HashMap<>();

	public static ForestMemory get(MinecraftServer server) {
		ServerLevel ow = server.getLevel(Level.OVERWORLD);
		return ow.getDataStorage().computeIfAbsent(ForestMemory::load, ForestMemory::new, NAME);
	}

	public Mem of(UUID player, long forest) {
		setDirty();
		return data.computeIfAbsent(player, k -> new HashMap<>()).computeIfAbsent(forest, k -> new Mem());
	}

	/** Усі ліси, які пам'ятають гравця (для розмови з Господарем). */
	public Map<Long, Mem> all(UUID player) {
		return data.getOrDefault(player, Map.of());
	}

	public void hostility(UUID p, long forest, float d) {
		Mem m = of(p, forest);
		m.hostility = Math.max(0, Math.min(100, m.hostility + d));
	}

	public void favor(UUID p, long forest, float d) {
		Mem m = of(p, forest);
		m.favor = Math.max(0, Math.min(100, m.favor + d));
		if (d > 0)
			m.hostility = Math.max(0, m.hostility - d * 0.6F);
	}

	@Override
	public CompoundTag save(CompoundTag tag) {
		ListTag players = new ListTag();
		data.forEach((uuid, forests) -> {
			CompoundTag p = new CompoundTag();
			p.putUUID("id", uuid);
			ListTag fl = new ListTag();
			forests.forEach((k, m) -> {
				CompoundTag t = m.save();
				t.putLong("key", k);
				fl.add(t);
			});
			p.put("f", fl);
			players.add(p);
		});
		tag.put("players", players);
		return tag;
	}

	private static ForestMemory load(CompoundTag tag) {
		ForestMemory fm = new ForestMemory();
		for (Tag pt : tag.getList("players", Tag.TAG_COMPOUND)) {
			CompoundTag p = (CompoundTag) pt;
			Map<Long, Mem> forests = new HashMap<>();
			for (Tag ft : p.getList("f", Tag.TAG_COMPOUND)) {
				CompoundTag t = (CompoundTag) ft;
				forests.put(t.getLong("key"), Mem.load(t));
			}
			fm.data.put(p.getUUID("id"), forests);
		}
		return fm;
	}
}
