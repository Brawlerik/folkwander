package net.mcreator.mythologyolenchik.settlement;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.levelgen.Heightmap;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Вечірнє вогнище на вигоні: теплими ясними вечорами (не щодня) молодь і балакучі розкладають багаття край майдану, сідають
 * колом, говорять і співають. Ранком від нього нічого не лишається. Стан — дві цифри в s.extra (де і котрого дня).
 */
final class Bonfire {
	private Bonfire() {
	}

	/** Чи сьогодні ввечері палять вогнище. */
	static boolean tonight(ServerLevel l, Settlement s) {
		if (Village.winter(l) || l.isRaining() || s.culture.shrine == Culture.Shrine.MOSQUE && Scenes.roll(s.seed, Village.day(l), 92) % 2 == 0)
			return false;
		Festivals f = Festivals.now(l, s.culture);
		if (f != null)
			return false;
		return Scenes.roll(s.seed, Village.day(l), 91) % 3 == 0;
	}

	/** Де горить зараз (або null). */
	@Nullable
	static BlockPos at(Settlement s) {
		return s.extra.contains("BonP") ? BlockPos.of(s.extra.getLong("BonP")) : null;
	}

	/** Розпалити о 20-й, загасити й прибрати після 23-ї чи в дощ. Викликається раз на 5 с. */
	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		int h = Village.hour(l);
		BlockPos p = at(s);
		boolean burn = h >= 20 && h < 23 && tonight(l, s);
		if (p != null && !burn) {
			if (!l.isLoaded(p))
				return;
			if (l.getBlockState(p).is(Blocks.CAMPFIRE))
				l.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
			s.extra.remove("BonP");
			data.changed();
			return;
		}
		if (p != null || !burn || !l.isLoaded(s.square()))
			return;
		BlockPos sq = s.square();
		int k = Scenes.roll(s.seed, 0, 93);
		for (int i = 0; i < 8; i++) {
			double a = (k + i * 45) / 360.0 * Math.PI * 2;
			int rr = Math.min(12, Math.max(7, s.radius / 3));
			BlockPos g = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sq.offset((int) (Math.cos(a) * rr), 0, (int) (Math.sin(a) * rr)));
			if (Math.abs(g.getY() - sq.getY()) > 3 || !l.getBlockState(g).isAir() || !l.getBlockState(g.below()).isFaceSturdy(l, g.below(), Direction.UP)
					|| !l.getFluidState(g.below()).isEmpty() || s.buildingAt(g) >= 0 || near(l, g))
				continue;
			l.setBlockAndUpdate(g, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true).setValue(CampfireBlock.SIGNAL_FIRE, false));
			s.extra.putLong("BonP", g.asLong());
			data.changed();
			return;
		}
	}

	/** Біля вогнища не має бути ні дерева, ні соломи. */
	static boolean near(ServerLevel l, BlockPos g) {
		for (BlockPos q : BlockPos.betweenClosed(g.offset(-2, 0, -2), g.offset(2, 2, 2)))
			if (!q.equals(g) && !l.getBlockState(q).isAir() && l.getBlockState(q).ignitedByLava())
				return true;
		return false;
	}

	/** Місце в колі біля вогню для цієї людини. */
	static BlockPos seat(BlockPos fire, SettlerEntity e) {
		return Meets.ring(fire, Math.floorMod(Village.hash(e.getUUID()), 9), 9, 2.6);
	}
}
