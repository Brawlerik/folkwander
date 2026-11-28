package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

/**
 * Нічний галас у дворі (ТЗ VII.4 «гуси-сторожі»): найближчий сплячий господар прокидається й іде глянути, що там.
 * Лише один, і лише якщо справді спав, — щоб гуси не підіймали все село.
 */
final class SettlementNoise {
	private SettlementNoise() {}

	static void alarm(ServerLevel l, BlockPos at, LivingEntity stranger) {
		LivingEntity host = null;
		for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(at).inflate(24), x -> x.isSleeping() && !(x instanceof Player)))
			if (host == null || e.distanceToSqr(at.getX(), at.getY(), at.getZ()) < host.distanceToSqr(at.getX(), at.getY(), at.getZ()))
				host = e;
		if (host == null)
			return;
		host.stopSleeping();
		if (host instanceof PathfinderMob m)
			m.getNavigation().moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, .7);
	}
}
