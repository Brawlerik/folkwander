package net.mcreator.mythologyolenchik.settlement;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import net.mcreator.mythologyolenchik.decor.StorkNestBlock;

/** Усі лелечі гнізда світу: хто в них живе, коли знесено яйця, коли лелеки відлетіли (щоб повернутись до старого гнізда). */
public class StorkNests extends SavedData {
	public static final class Nest {
		public BlockPos pos;
		@Nullable
		public UUID a, b;
		public long laid = -1;
		public int chicks;
		public long leftDay = -1;
		public int trips;
	}

	final Map<Long, Nest> nests = new HashMap<>();

	public static StorkNests get(ServerLevel l) {
		return l.getServer().overworld().getDataStorage().computeIfAbsent(StorkNests::load, StorkNests::new, "olenchik_stork_nests");
	}

	static StorkNests load(CompoundTag t) {
		StorkNests n = new StorkNests();
		ListTag ls = t.getList("Nests", 10);
		for (int i = 0; i < ls.size(); i++) {
			CompoundTag c = ls.getCompound(i);
			Nest x = new Nest();
			x.pos = BlockPos.of(c.getLong("P"));
			if (c.hasUUID("A"))
				x.a = c.getUUID("A");
			if (c.hasUUID("B"))
				x.b = c.getUUID("B");
			x.laid = c.getLong("Laid");
			x.chicks = c.getInt("Chicks");
			x.leftDay = c.getLong("Left");
			x.trips = c.getInt("Trips");
			n.nests.put(x.pos.asLong(), x);
		}
		return n;
	}

	@Override
	public CompoundTag save(CompoundTag t) {
		ListTag ls = new ListTag();
		for (Nest x : nests.values()) {
			CompoundTag c = new CompoundTag();
			c.putLong("P", x.pos.asLong());
			if (x.a != null)
				c.putUUID("A", x.a);
			if (x.b != null)
				c.putUUID("B", x.b);
			c.putLong("Laid", x.laid);
			c.putInt("Chicks", x.chicks);
			c.putLong("Left", x.leftDay);
			c.putInt("Trips", x.trips);
			ls.add(c);
		}
		t.put("Nests", ls);
		return t;
	}

	@Nullable
	public Nest at(BlockPos p) {
		return nests.get(p.asLong());
	}

	public Nest add(BlockPos p) {
		Nest x = nests.computeIfAbsent(p.asLong(), k -> {
			Nest n = new Nest();
			n.pos = p.immutable();
			return n;
		});
		setDirty();
		return x;
	}

	/** Гніздо зруйноване — забути. */
	public boolean valid(ServerLevel l, Nest n) {
		if (!l.isLoaded(n.pos))
			return true;
		if (l.getBlockState(n.pos).getBlock() instanceof StorkNestBlock && !Storks.onChimney(l, n.pos) && StorkNestBlock.supported(l, n.pos))
			return true;
		nests.remove(n.pos.asLong());
		setDirty();
		return false;
	}

	public boolean free(Nest n) {
		return n.a == null && n.b == null;
	}

	/** Найближче вільне гніздо (не далі за r). */
	@Nullable
	public Nest nearestFree(ServerLevel l, BlockPos from, int r) {
		Nest best = null;
		double bd = (double) r * r;
		for (Nest n : nests.values().toArray(new Nest[0])) {
			if (!free(n))
				continue;
			double d = n.pos.distSqr(from);
			if (d < bd && valid(l, n)) {
				bd = d;
				best = n;
			}
		}
		return best;
	}

	public Iterable<Nest> all() {
		return java.util.List.copyOf(nests.values());
	}
}
