package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.CompoundTag;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.Set;
import java.util.List;
import java.util.HashSet;
import java.util.ArrayList;

/**
 * Пам'ять світу для старої мапи: де стоять речі, що ставляться генерацією світу (хатки лісників тощо).
 * Генерація йде в робочих потоках, тож вона лише кидає точку в чергу, а сервер раз на секунду переписує її в збереження.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class MapMarks extends SavedData {
	public static final int FORESTER = 0;
	private static final ConcurrentLinkedQueue<int[]> PENDING = new ConcurrentLinkedQueue<>();

	private final List<int[]> marks = new ArrayList<>();
	private final Set<Long> seen = new HashSet<>();

	/** Можна кликати з будь-якого потоку (генерація світу). */
	public static void note(int kind, int x, int z) {
		PENDING.add(new int[] {kind, x, z});
	}

	public static MapMarks get(ServerLevel l) {
		return l.getServer().overworld().getDataStorage().computeIfAbsent(MapMarks::load, MapMarks::new, "mythology_olenchik_map_marks");
	}

	private static MapMarks load(CompoundTag t) {
		MapMarks m = new MapMarks();
		for (Tag e : t.getList("M", Tag.TAG_INT_ARRAY))
			m.put(((IntArrayTag) e).getAsIntArray());
		return m;
	}

	private void put(int[] m) {
		if (m.length == 3 && seen.add(((long) m[0] << 56) ^ ((long) (m[1] >> 3) << 28) ^ (m[2] >> 3 & 0xfffffffL)))
			marks.add(m);
	}

	@Override
	public CompoundTag save(CompoundTag t) {
		ListTag l = new ListTag();
		for (int[] m : marks)
			l.add(new IntArrayTag(m));
		t.put("M", l);
		return t;
	}

	public List<int[]> near(int kind, int x, int z, int r) {
		List<int[]> out = new ArrayList<>();
		for (int[] m : marks)
			if (m[0] == kind && Math.abs(m[1] - x) < r && Math.abs(m[2] - z) < r)
				out.add(new int[] {m[1], m[2]});
		return out;
	}

	@SubscribeEvent
	public static void tick(TickEvent.LevelTickEvent e) {
		if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || l.dimension() != Level.OVERWORLD || PENDING.isEmpty() || l.getGameTime() % 20 != 0)
			return;
		MapMarks m = get(l);
		int[] p;
		while ((p = PENDING.poll()) != null)
			m.put(p);
		m.setDirty();
	}
}
