package net.mcreator.mythologyolenchik.talk;

import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.living.LivingEvent;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;

import java.util.function.Supplier;
import java.util.UUID;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Спільна основа всіх розмов. Поки гравець говорить із кимось (житель, старець, домовик, лісовик, відьма...),
 * співрозмовник завмирає на місці, повертається до гравця й дивиться йому в обличчя. Відпускає, коли гравець
 * закрив розмову, відійшов далі ніж на 9 блоків або розмова затягнулася (2 хв без нових реплік).
 * Рот під час мовлення рухає клієнт (Subtitles) — сюди він підставляє свою функцію {@link #clientMouth}.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Talk {
	private Talk() {
	}

	private record Hold(UUID player, long until) {
	}

	private static final Map<UUID, Hold> HELD = new ConcurrentHashMap<>();

	/** Клієнтський рот: скільки відкритий рот у цієї істоти зараз (0..1), або −1, якщо вона з гравцем не говорить. */
	public static volatile MouthHook clientMouth = (e, pt) -> -1;

	public interface MouthHook {
		float mouth(Entity e, float pt);
	}

	/** Рот для моделей (клієнт): −1 — не говорить у розмові з гравцем. */
	public static float mouth(Entity e, float pt) {
		return clientMouth.mouth(e, pt);
	}

	/** Співрозмовник завмирає й дивиться на гравця. Кожна нова репліка продовжує розмову. */
	public static void hold(Entity e, ServerPlayer p) {
		if (e == null || p == null || e == p)
			return;
		HELD.put(e.getUUID(), new Hold(p.getUUID(), p.serverLevel().getGameTime() + 2400));
		if (e instanceof Mob m)
			m.getNavigation().stop();
	}

	public static void release(Entity e) {
		if (e != null)
			HELD.remove(e.getUUID());
	}

	public static boolean held(Entity e) {
		return HELD.containsKey(e.getUUID());
	}

	@SubscribeEvent
	public static void tick(LivingEvent.LivingTickEvent event) {
		LivingEntity e = event.getEntity();
		if (e.level().isClientSide || HELD.isEmpty())
			return;
		Hold h = HELD.get(e.getUUID());
		if (h == null)
			return;
		var p = e.level().getPlayerByUUID(h.player());
		if (p == null || !p.isAlive() || p.distanceToSqr(e) > 81 || e.level().getGameTime() > h.until() || !e.isAlive()) {
			HELD.remove(e.getUUID());
			return;
		}
		if (e instanceof Mob m) {
			m.getNavigation().stop();
			m.getLookControl().setLookAt(p, 30, 30);
			// тіло плавно розвертається до гравця, а не лише голова
			Vec3 d = p.position().subtract(e.position());
			float want = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90;
			m.setYRot(Mth.approachDegrees(m.getYRot(), want, 12));
			m.yBodyRot = Mth.approachDegrees(m.yBodyRot, want, 12);
		}
		Vec3 v = e.getDeltaMovement();
		e.setDeltaMovement(0, Math.min(v.y, 0), 0);
	}

	// ------------------------------------------------------------------ мережа: клієнт закрив розмову

	public record End(int entity) {
		public static void encode(End m, FriendlyByteBuf b) {
			b.writeVarInt(m.entity);
		}

		public static End decode(FriendlyByteBuf b) {
			return new End(b.readVarInt());
		}

		public static void handle(End m, Supplier<NetworkEvent.Context> ctx) {
			ServerPlayer sp = ctx.get().getSender();
			ctx.get().enqueueWork(() -> {
				if (sp == null)
					return;
				Entity e = sp.serverLevel().getEntity(m.entity);
				if (e != null) {
					Hold h = HELD.get(e.getUUID());
					if (h != null && h.player().equals(sp.getUUID()))
						HELD.remove(e.getUUID());
				}
			});
			ctx.get().setPacketHandled(true);
		}
	}
}
