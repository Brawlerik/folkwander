package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Лава під хатою: при стіні, обіч дверей, сидінням на вулицю. Ставиться раз на хату, коли та завантажена, лише туди, де
 * вільно й рівно; де вже є лава — нічого не чіпає. Опрацьовані хати — бітами в s.extra.
 */
final class Benches {
	private Benches() {
	}

	static void ensure(ServerLevel l, Settlement s, SettlementData data) {
		long[] done = s.extra.getLongArray("BenchDone");
		int words = (s.buildings.size() + 63) / 64;
		if (done.length < words)
			done = java.util.Arrays.copyOf(done, words);
		boolean changed = false;
		int work = 0;
		for (int i = 0; i < s.buildings.size() && work < 3; i++) {
			if ((done[i >> 6] >>> (i & 63) & 1) != 0)
				continue;
			Building b = s.buildings.get(i);
			if (!Village.isHouse(b.type()) || b.type() == BuildingType.PUSTKA || b.w() <= 0) {
				done[i >> 6] |= 1L << (i & 63);
				changed = true;
				continue;
			}
			BlockPos porch = Village.porch(b, s.culture);
			if (!l.isPositionEntityTicking(porch))
				continue;
			work++;
			done[i >> 6] |= 1L << (i & 63);
			changed = true;
			if (Leisure.porchBench(l, s, b) != null || Math.floorMod(b.seed(), 10) < 2)
				continue;
			place(l, s, b);
			Leisure.forget(b);
		}
		if (changed) {
			s.extra.putLongArray("BenchDone", done);
			data.changed();
		}
	}

	/** Дві спроби з кожного боку дверей: 2 і 3 блоки вбік, впритул до стіни. */
	static void place(ServerLevel l, Settlement s, Building b) {
		int dx = b.hx() + Buildings.doorX(b, s.culture), z = b.hz() - 1;
		BlockPos o = b.local(0, 0, 0), out = b.local(0, 0, -1);
		Direction street = Direction.getNearest(out.getX() - o.getX(), 0, out.getZ() - o.getZ());
		int side = Math.floorMod(b.seed() >> 4, 2) == 0 ? 1 : -1;
		for (int k : new int[] {2 * side, 3 * side, -2 * side, -3 * side}) {
			BlockPos q = b.local(dx + k, 1, z);
			BlockPos wall = b.local(dx + k, 1, z + 1);
			if (!l.getBlockState(q).isAir() || !l.getBlockState(q.above()).isAir() || !l.getBlockState(q.below()).isFaceSturdy(l, q.below(), Direction.UP)
					|| l.getBlockState(wall).isAir() || !l.getBlockState(b.local(dx + k, 1, z - 1)).isAir())
				continue;
			l.setBlockAndUpdate(q, Builder.facing(DecorBlocks.LAVA.defaultBlockState(), street));
			return;
		}
	}
}
