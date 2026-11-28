package net.mcreator.mythologyolenchik.settlement;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Variant;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Плітка (беклог #33): гніда кобила стоїть на даху корчми з переднього боку — як вона туди вилізла, не знає ніхто.
 * Поклич її на ім'я (напиши в чаті «Плітка») — зістрибне з нижнього карниза й прийде до тебе; осідлана, можна їхати.
 * На дах її ставлять лише тоді, коли туди ніхто не дивиться; на очах — не з'являється й не переноситься.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Plitka {
	private Plitka() {
	}

	static final String TAG = "OlenchikPlitka";
	/** Стрибок із даху: звідки, куди, з якого тіку, хто кликав. */
	private record Jump(UUID horse, Vec3 from, Vec3 to, long start, @Nullable UUID caller) {
	}

	private static final int JUMP = 22;
	private static final Map<UUID, Jump> JUMPS = new HashMap<>();
	private static final Set<UUID> HINTED = new HashSet<>();

	/** Раз на 10 секунд із VillageLife: поставити Плітку на дах, якщо в цьому селі вона є й її ще не ставили; підказати гравцеві. */
	static void tick(ServerLevel l, Settlement s, SettlementData data, boolean force) {
		int ti = s.find(BuildingType.TAVERN);
		Building tb = s.building(ti);
		if (tb == null)
			return;
		if (!s.extra.getBoolean("Plitka")) {
			// не в кожному селі: десь у половині корчем
			if (!force && Math.floorMod(Long.hashCode(s.seed) * 7 + 3, 2) != 0)
				return;
			Vec3 at = roofSpot(l, tb);
			if (at == null)
				return;
			for (ServerPlayer sp : l.players())
				if (sp.distanceToSqr(at) < 24 * 24 && !force)
					return;
			Horse h = EntityType.HORSE.create(l);
			if (h == null)
				return;
			float yaw = tb.facing().toYRot();
			h.moveTo(at.x, at.y, at.z, yaw, 0);
			h.setYHeadRot(yaw);
			h.setYBodyRot(yaw);
			if (!l.noCollision(h))
				return;
			h.setVariant(Variant.CHESTNUT);
			h.setCustomName(Component.literal("Плітка"));
			h.setTamed(true);
			h.setAge(0);
			h.equipSaddle(null);
			h.setPersistenceRequired();
			h.setInvulnerable(true);
			h.setNoAi(true);
			h.getPersistentData().putBoolean(TAG, true);
			l.addFreshEntity(h);
			s.extra.putBoolean("Plitka", true);
			data.setDirty();
			return;
		}
		// підказка: хто вперше побачив коня на даху
		for (ServerPlayer sp : l.players()) {
			if (HINTED.contains(sp.getUUID()) || !sp.blockPosition().closerThan(tb.door(), 24))
				continue;
			for (Horse h : l.getEntitiesOfClass(Horse.class, sp.getBoundingBox().inflate(24), x -> x.getPersistentData().getBoolean(TAG) && x.isNoAi()))
				if (sp.hasLineOfSight(h) && sp.getViewVector(1F).dot(h.position().subtract(sp.getEyePosition()).normalize()) > 0.9) {
					HINTED.add(sp.getUUID());
					sp.displayClientMessage(Component.literal("§7Кінь... на даху корчми? Може, покликати її на ім'я?"), true);
				}
		}
	}

	/** Місце на даху корчми спереду: край нижнього карниза, де під ногами дах, а попереду — пусто до землі. */
	@Nullable
	static Vec3 roofSpot(ServerLevel l, Building tb) {
		Direction f = tb.facing(), side = f.getClockWise();
		BlockPos door = tb.door();
		int base = door.getY();
		Vec3 best = null;
		double score = Double.MAX_VALUE;
		for (int along = -6; along <= 6; along++)
			for (int back = -1; back <= 4; back++) {
				BlockPos col = door.relative(side, along).relative(f, -back);
				BlockPos fr = col.relative(f);
				if (!l.isLoaded(col) || !l.isLoaded(fr.relative(f, 3)))
					continue;
				int top = l.getHeight(Heightmap.Types.MOTION_BLOCKING, col.getX(), col.getZ());
				int front = l.getHeight(Heightmap.Types.MOTION_BLOCKING, fr.getX(), fr.getZ());
				if (top - base < 3 || top - front < 2 || top - base > 9)
					continue;
				// не на гребені: позаду — дах вищий (схил), а не провалля
				int behind = l.getHeight(Heightmap.Types.MOTION_BLOCKING, col.relative(f, -1).getX(), col.relative(f, -1).getZ());
				if (behind < top)
					continue;
				double sc = top + Math.abs(along) * 0.4 + Math.max(0, back) * 0.5;
				if (sc < score) {
					score = sc;
					best = new Vec3(col.getX() + 0.5, top, col.getZ() + 0.5);
				}
			}
		return best;
	}

	@SubscribeEvent
	public static void chat(ServerChatEvent e) {
		String m = e.getRawText().toLowerCase(java.util.Locale.ROOT);
		if (!m.contains("плітк") && !m.contains("plitk") && !m.contains("roach"))
			return;
		ServerPlayer sp = e.getPlayer();
		ServerLevel l = sp.serverLevel();
		for (Horse h : l.getEntitiesOfClass(Horse.class, sp.getBoundingBox().inflate(40, 20, 40), x -> x.getPersistentData().getBoolean(TAG))) {
			if (h.isNoAi() && !JUMPS.containsKey(h.getUUID())) {
				Vec3 to = landing(l, h);
				if (to == null)
					continue;
				JUMPS.put(h.getUUID(), new Jump(h.getUUID(), h.position(), to, l.getGameTime(), sp.getUUID()));
				l.playSound(null, h.blockPosition(), SoundEvents.HORSE_ANGRY, SoundSource.NEUTRAL, 1F, 1F);
			} else if (!h.isNoAi() && !h.isVehicle()) {
				// уже внизу — просто біжить до того, хто кличе
				h.getNavigation().moveTo(sp, 1.4);
				l.playSound(null, h.blockPosition(), SoundEvents.HORSE_AMBIENT, SoundSource.NEUTRAL, 1F, 1F);
			}
		}
	}

	/** Куди зістрибне: на землю перед карнизом, за два-три блоки. */
	@Nullable
	private static Vec3 landing(ServerLevel l, Horse h) {
		Direction f = Direction.fromYRot(h.getYRot());
		for (int d = 3; d >= 2; d--) {
			BlockPos p = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, h.blockPosition().relative(f, d));
			if (h.getY() - p.getY() < 2 || h.getY() - p.getY() > 10 || !l.getFluidState(p.below()).isEmpty())
				continue;
			AABB bb = h.getBoundingBox().move(p.getX() + 0.5 - h.getX(), p.getY() - h.getY(), p.getZ() + 0.5 - h.getZ());
			if (l.noCollision(h, bb))
				return new Vec3(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		}
		return null;
	}

	@SubscribeEvent
	public static void tick(TickEvent.LevelTickEvent e) {
		if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || JUMPS.isEmpty())
			return;
		long now = l.getGameTime();
		for (Iterator<Jump> it = JUMPS.values().iterator(); it.hasNext();) {
			Jump j = it.next();
			if (!(l.getEntity(j.horse()) instanceof Horse h) || !h.isAlive()) {
				if (now - j.start() > 200)
					it.remove();
				continue;
			}
			long t = now - j.start();
			if (t < 8)
				continue; // присіла, підібралась — і стрибок
			float u = Math.min(1F, (t - 8) / (float) JUMP);
			Vec3 p = j.from().lerp(j.to(), u).add(0, 4 * 1.3 * u * (1 - u), 0);
			h.setPos(p.x, p.y, p.z);
			if (t == 8)
				l.playSound(null, h.blockPosition(), SoundEvents.HORSE_JUMP, SoundSource.NEUTRAL, 1F, 1F);
			if (u >= 1F) {
				it.remove();
				h.setNoAi(false);
				h.setOnGround(true);
				h.fallDistance = 0;
				l.playSound(null, h.blockPosition(), SoundEvents.HORSE_LAND, SoundSource.NEUTRAL, 1F, 1F);
				if (j.caller() != null && l.getPlayerByUUID(j.caller()) instanceof ServerPlayer sp)
					h.getNavigation().moveTo(sp, 1.3);
			}
		}
	}
}
