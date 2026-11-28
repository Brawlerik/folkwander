package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.particles.ParticleTypes;

/**
 * Емоції жителів: радість (музика, подарунок, свято), гнів (крадіжка, удар, звинувачення), плач (смерть рідних, лихо). Емоція живе
 * кілька секунд і показується анімацією та частинками.
 */
public final class Emotions {
	public static final int NONE = 0, JOY = 1, ANGER = 2, CRY = 3;

	private Emotions() {
	}

	/** Гравець грає на інструменті — жителі поруч радіють і пританцьовують. */
	public static void music(Player p) {
		if (!(p.level() instanceof ServerLevel l))
			return;
		for (SettlerEntity s : l.getEntitiesOfClass(SettlerEntity.class, new AABB(p.blockPosition()).inflate(8)))
			s.feel(JOY, 100);
	}

	public static void around(ServerLevel l, net.minecraft.core.BlockPos at, double r, int emotion, int ticks) {
		for (SettlerEntity s : l.getEntitiesOfClass(SettlerEntity.class, new AABB(at).inflate(r)))
			s.feel(emotion, ticks);
	}

	static SimpleParticleType particle(int e) {
		return switch (e) {
			case JOY -> ParticleTypes.HAPPY_VILLAGER;
			case ANGER -> ParticleTypes.ANGRY_VILLAGER;
			case CRY -> ParticleTypes.FALLING_WATER;
			default -> null;
		};
	}
}
