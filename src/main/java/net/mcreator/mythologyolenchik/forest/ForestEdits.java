package net.mcreator.mythologyolenchik.forest;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Тимчасові зміни лісу: сховані відрізки стежок, хибні відгалуження, повторені орієнтири.
 * Ліс повертає все як було, коли поруч нікого немає і минув час, — тож чари не псують світ.
 */
public final class ForestEdits {
	private ForestEdits() {
	}

	record Edit(BlockPos pos, BlockState original, BlockState placed, long restoreAt) {
	}

	private static final Map<Long, Edit> EDITS = new HashMap<>();

	public static synchronized boolean set(ServerLevel level, BlockPos pos, BlockState to, int holdTicks) {
		BlockState cur = level.getBlockState(pos);
		if (cur == to)
			return false;
		long key = pos.asLong();
		if (EDITS.containsKey(key)) return false;
		EDITS.put(key, new Edit(pos.immutable(), cur, to, level.getGameTime() + holdTicks));
		if (level.setBlock(pos, to, 2)) return true;
		EDITS.remove(key);
		return false;
	}

	public static synchronized boolean edited(BlockPos pos) {
		return EDITS.containsKey(pos.asLong());
	}

	/** Повернути все, що визріло, коли гравців поруч немає. */
	public static synchronized void tick(ServerLevel level, boolean force) {
		long now = level.getGameTime();
		Iterator<Edit> it = EDITS.values().iterator();
		while (it.hasNext()) {
			Edit e = it.next();
			if (!force) {
				if (now < e.restoreAt || !level.isLoaded(e.pos))
					continue;
				Player p = level.getNearestPlayer(e.pos.getX() + 0.5, e.pos.getY(), e.pos.getZ() + 0.5, 22, false);
				if (p != null)
					continue;
			}
			if (level.getBlockState(e.pos) == e.placed)
				level.setBlock(e.pos, e.original, 2);
			it.remove();
		}
	}

	/** Гравець відступив до узлісся — чари довкола нього слабнуть швидше (I.10). */
	public static synchronized void hurry(ServerLevel level, BlockPos near, int radius) {
		long now = level.getGameTime();
		EDITS.replaceAll((key, e) -> e.pos.closerThan(near, radius) && e.restoreAt > now + 200
				? new Edit(e.pos, e.original, e.placed, now + 200) : e);
	}

	/** Повернути один блок одразу (коли чари переходять деінде, а гравець не бачить). */
	public static synchronized void restoreNow(ServerLevel level, BlockPos pos) {
		Iterator<Edit> it = EDITS.values().iterator();
		while (it.hasNext()) {
			Edit e = it.next();
			if (!e.pos.equals(pos))
				continue;
			if (level.getBlockState(e.pos) == e.placed)
				level.setBlock(e.pos, e.original, 2);
			it.remove();
		}
	}

	public static synchronized int count() {
		return EDITS.size();
	}
}
