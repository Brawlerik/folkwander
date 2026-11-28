package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;

import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.ArrayList;

/**
 * Рідкісна сценка в селі: у хаті, де саме нікого нема (господарі в полі, на ярмарку, в гостях), порається домовик —
 * мете підлогу. Його можна підгледіти у вікно; хто зайде до хати чи підійде впритул — того він помітить, завмре, гляне
 * й розтане клубком диму. Не частіше раз на день у селі, лише коли гравець поруч, але не в самій хаті.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HouseSpirits {
	private HouseSpirits() {
	}

	/** Коли востаннє в селі була сценка (за днем гри). */
	private static final Map<Integer, Long> LAST = new HashMap<>();

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp) || sp.tickCount % 400 != 77 || sp.isSpectator())
			return;
		ServerLevel l = sp.serverLevel();
		if (l.dimension() != Level.OVERWORLD || l.random.nextInt(8) != 0)
			return;
		SettlementData data = SettlementData.get(l);
		Settlement s = data.near(sp.blockPosition(), 0);
		if (s == null || s.inn())
			return;
		long day = Village.day(l);
		Long last = LAST.get(s.id);
		if (last != null && last >= day)
			return;
		List<Integer> houses = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (b.type() != BuildingType.HOUSE && b.type() != BuildingType.RICH_HOUSE)
				continue;
			BlockPos c = b.box().getCenter();
			double d = Math.sqrt(c.distSqr(sp.blockPosition()));
			if (d < 8 || d > 36 || b.box().isInside(sp.blockPosition()) || !l.isPositionEntityTicking(c) || !emptyHouse(l, s, i, b.box()))
				continue;
			houses.add(i);
		}
		if (houses.isEmpty())
			return;
		int idx = houses.get(l.random.nextInt(houses.size()));
		BoundingBox box = s.buildings.get(idx).box();
		BlockPos spot = floor(l, box);
		if (spot == null)
			return;
		if (DomovykEntity.sceneAt(l, spot, box) != null)
			LAST.put(s.id, day);
	}

	/** Нікого з господарів у хаті нема, і жоден гравець туди не зайшов. */
	private static boolean emptyHouse(ServerLevel l, Settlement s, int index, BoundingBox box) {
		for (Resident r : s.residents) {
			if (r.home != index || r.dead)
				continue;
			Entity e = l.getEntity(r.uuid);
			if (e != null && box.inflatedBy(1).isInside(e.blockPosition()))
				return false;
		}
		for (ServerPlayer p : l.players())
			if (box.inflatedBy(1).isInside(p.blockPosition()))
				return false;
		return !l.getEntitiesOfClass(DomovykEntity.class, net.minecraft.world.phys.AABB.of(box).inflate(2)).iterator().hasNext();
	}

	/** Вільна підлога в хаті — ближче до середини, з двома блоками повітря над нею. */
	private static BlockPos floor(ServerLevel l, BoundingBox box) {
		BlockPos c = box.getCenter();
		BlockPos best = null;
		double bd = Double.MAX_VALUE;
		for (int x = box.minX() + 1; x < box.maxX(); x++)
			for (int z = box.minZ() + 1; z < box.maxZ(); z++)
				for (int y = box.minY(); y < Math.min(box.maxY(), box.minY() + 5); y++) {
					BlockPos p = new BlockPos(x, y, z);
					if (!l.getBlockState(p).getCollisionShape(l, p).isEmpty() || !l.getBlockState(p.above()).getCollisionShape(l, p.above()).isEmpty()
							|| l.getBlockState(p.below()).getCollisionShape(l, p.below()).isEmpty() || !l.getFluidState(p).isEmpty())
						continue;
					double d = p.distSqr(c) + l.random.nextDouble() * 4;
					if (d < bd) {
						bd = d;
						best = p;
					}
					break;
				}
		return best;
	}
}
