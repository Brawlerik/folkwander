package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Світло й піч у хатах. Коли смеркне і хтось удома не спить — запалюють свічки й ліхтар, по одному, підходячи;
 * лягаючи спати — гасять; зранку, поки темно, знову світять. Димар курить, коли топлять піч (і в хаті хтось живе).
 * Перелесник «запалює» хату вдови вночі — тоді світло горить, хоч би й північ.
 */
final class Lights {
	private Lights() {
	}

	/** Свічки й ліхтарі будівлі, димарі. */
	private record Info(List<BlockPos> lamps, List<BlockPos> chimneys, List<BlockPos> shutters, long scanned) {
	}

	private static final Map<Long, Info> CACHE = new HashMap<>();
	/** Примусове світло (будинок → до якого тіку). */
	private static final Map<Long, Long> FORCE = new HashMap<>();

	private static long key(Settlement s, int i) {
		return (long) s.id << 20 | i;
	}

	/** Перелесник у хаті: світло мусить горіти ще кілька секунд (поновлюється щосекунди, поки він там). */
	static void force(ServerLevel l, Settlement s, int home) {
		FORCE.put(key(s, home), l.getGameTime() + 60);
	}

	static boolean hasChimney(ServerLevel l, Settlement s, int i) {
		Info inf = CACHE.get(key(s, i));
		return inf != null && !inf.chimneys.isEmpty();
	}

	/** Перший димар хати (чи null). */
	@Nullable
	static BlockPos chimney(ServerLevel l, Settlement s, int i) {
		Building b = s.building(i);
		if (b == null)
			return null;
		Info inf = info(l, s, i, b, false);
		return inf.chimneys.isEmpty() ? null : inf.chimneys.get(0);
	}

	static boolean lamps(Settlement s, int i) {
		Info inf = CACHE.get(key(s, i));
		return inf != null && !inf.lamps.isEmpty();
	}

	static void tick(ServerLevel l, Settlement s, int sec) {
		int h = Village.hour(l);
		boolean dark = h >= 18 || h < 6;
		boolean cooking = h >= 5 && h < 8 || h >= 11 && h < 13 || h >= 17 && h < 21 || (s.culture == Culture.NORD || Village.winter(l)) && h >= 5 && h < 22;
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			boolean tavern = b.type() == BuildingType.TAVERN;
			// міський дім: лише віконниці й комин (світло в ньому горить завжди — від потвор)
			boolean row = CityHouses.row(b.type());
			if (!Village.isHouse(b.type()) && !tavern && !row && b.type() != BuildingType.SMITHY || b.type() == BuildingType.PUSTKA || b.reserved() || !s.populated.contains(i))
				continue;
			BoundingBox box = b.box();
			if (!l.isLoaded(new BlockPos(box.minX(), box.minY(), box.minZ())) || !l.isLoaded(new BlockPos(box.maxX(), box.minY(), box.maxZ())))
				continue;
			Info inf = info(l, s, i, b, (sec + i) % 300 == 0);
			boolean lived = tavern || lived(s, i);
			// димар
			for (BlockPos c : inf.chimneys) {
				BlockState st = l.getBlockState(c);
				if (!(st.getBlock() instanceof ChimneyBlock))
					continue;
				boolean want = lived && (cooking || b.type() == BuildingType.SMITHY && h >= 7 && h < 18);
				if (st.getValue(ChimneyBlock.LIT) != want)
					l.setBlock(c, st.setValue(ChimneyBlock.LIT, want), 3);
			}
			if (b.type() == BuildingType.SMITHY)
				continue;
			// віконниці: удень відчинені під стіною, на ніч господарі зачиняють їх перед вікнами — по одній за секунду
			boolean shut = lived && (h >= 21 || h < 6);
			for (int k = 0; k < inf.shutters.size(); k++) {
				BlockPos moved = Shutters.toggle(l, inf.shutters.get(k), shut);
				if (moved != null) {
					inf.shutters.set(k, moved);
					break;
				}
			}
			if (row)
				continue;
			SettlerEntity awake = awake(l, s, i, box);
			Long f = FORCE.get(key(s, i));
			boolean forced = f != null && f > l.getGameTime();
			boolean want = forced || lived && dark && (awake != null || tavern && h >= 18 && h < 23);
			// по одній за секунду — видно, як людина ходить і світить
			BlockPos next = null;
			double best = Double.MAX_VALUE;
			for (BlockPos p : inf.lamps) {
				BlockState st = l.getBlockState(p);
				Boolean on = lit(st);
				if (on == null || on == want)
					continue;
				double d = awake == null ? p.distSqr(box.getCenter()) : awake.blockPosition().distSqr(p);
				if (d < best) {
					best = d;
					next = p;
				}
			}
			if (next != null && (sec + i) % 2 == 0) {
				switchLamp(l, next, want);
				if (awake != null && awake.blockPosition().closerThan(next, 6)) {
					awake.getLookControl().setLookAt(next.getX() + 0.5, next.getY() + 0.5, next.getZ() + 0.5);
					awake.gesture(SettlerEntity.G_POINT);
				}
			}
			// давнє невидиме світло під стелею — лише там, де нема ні свічки, ні ліхтаря
			BlockPos lp = Village.inside(b, s.culture).above(2);
			BlockState ls = l.getBlockState(lp);
			boolean fake = inf.lamps.isEmpty() && want;
			if (fake && ls.isAir())
				l.setBlockAndUpdate(lp, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 10));
			else if (!fake && ls.is(Blocks.LIGHT))
				l.setBlockAndUpdate(lp, Blocks.AIR.defaultBlockState());
		}
	}

	private static boolean lived(Settlement s, int home) {
		for (Resident x : s.residents)
			if (x.home == home && !x.dead)
				return true;
		return false;
	}

	/** Хто з господарів зараз у хаті й не спить. */
	@Nullable
	static SettlerEntity awake(ServerLevel l, Settlement s, int home, BoundingBox box) {
		AABB a = new AABB(box.minX(), box.minY(), box.minZ(), box.maxX() + 1, box.maxY() + 1, box.maxZ() + 1);
		for (SettlerEntity e : l.getEntitiesOfClass(SettlerEntity.class, a, e -> e.settlementId() == s.id && e.homeIndex() == home && !e.ghost() && !e.corpse()))
			if (!e.isSleeping() && e.getPose() != Pose.SLEEPING && e.activity() != SettlerEntity.SLEEP)
				return e;
		return null;
	}

	/** null — не світильник. */
	@Nullable
	private static Boolean lit(BlockState st) {
		if (st.getBlock() instanceof CandleBlock)
			return st.getValue(CandleBlock.LIT);
		if (st.is(Blocks.LANTERN))
			return true;
		if (st.getBlock() instanceof DarkLanternBlock)
			return false;
		return null;
	}

	private static void switchLamp(ServerLevel l, BlockPos p, boolean on) {
		BlockState st = l.getBlockState(p);
		if (st.getBlock() instanceof CandleBlock) {
			if (on && st.getValue(CandleBlock.WATERLOGGED))
				return;
			l.setBlock(p, st.setValue(CandleBlock.LIT, on), 3);
		} else
			l.setBlock(p, DarkLanternBlock.swap(st, on), 3);
		l.playSound(null, p, on ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.35F, on ? 1.3F : 1F);
	}

	private static Info info(ServerLevel l, Settlement s, int i, Building b, boolean rescan) {
		long k = key(s, i);
		Info inf = CACHE.get(k);
		if (inf != null && !rescan)
			return inf;
		List<BlockPos> lamps = new ArrayList<>(), chimneys = new ArrayList<>(), shutters = new ArrayList<>();
		BoundingBox box = b.box();
		for (BlockPos p : BlockPos.betweenClosed(box.minX() - 1, box.minY(), box.minZ() - 1, box.maxX() + 1, box.maxY() + 4, box.maxZ() + 1)) {
			BlockState st = l.getBlockState(p);
			if (st.isAir())
				continue;
			boolean inside = box.isInside(p);
			if (Shutters.is(l, p, st))
				shutters.add(p.immutable());
			else if (!inside)
				continue;
			else if (lit(st) != null)
				lamps.add(p.immutable());
			else if (st.getBlock() instanceof ChimneyBlock)
				chimneys.add(p.immutable());
			else if (st.is(Blocks.CAMPFIRE) && p.getY() > box.minY() + 3 && l.canSeeSky(p.above()) && !l.getBlockState(p.below()).isAir()) {
				// старі хати: вогнище на комині міняємо на справжній димар
				BlockState cap = b.type() == BuildingType.SMITHY ? SettlementContent.chimneyBrick.defaultBlockState() : Buildings.chimneyCap(s.culture);
				l.setBlock(p, cap, 3);
				chimneys.add(p.immutable());
			}
		}
		inf = new Info(lamps, chimneys, shutters, l.getGameTime());
		CACHE.put(k, inf);
		return inf;
	}

	/** Хату перебудовано чи покращено — перелічити світильники наново. */
	static void forget(Settlement s, int i) {
		CACHE.remove(key(s, i));
	}
}
