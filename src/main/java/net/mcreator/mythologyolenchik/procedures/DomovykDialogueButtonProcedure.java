package net.mcreator.mythologyolenchik.procedures;

import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;

import net.mcreator.mythologyolenchik.network.MythologyOlenchikModVariables;
import net.mcreator.mythologyolenchik.entity.DomovykEntity;

/**
 * Кнопки діалогу з Домовиком. buttonID 1 — права кнопка ("далі"), 0 — ліва ("геть"/"закрити").
 * Крок розмови зберігається у змінній гравця domovyk_chant_count (синхронізується з клієнтом).
 */
public class DomovykDialogueButtonProcedure {
	public static void execute(LevelAccessor world, Entity domovyk, Entity entity, int buttonID) {
		if (!(entity instanceof Player player))
			return;
		if (!(domovyk instanceof DomovykEntity dom) || !dom.isAlive()) {
			setStep(player, 0);
			player.closeContainer();
			return;
		}
		double step = player.getCapability(MythologyOlenchikModVariables.PLAYER_VARIABLES_CAPABILITY, null).orElse(new MythologyOlenchikModVariables.PlayerVariables()).domovyk_chant_count;
		int stage = dom.getQuestStage();

		// у гравця вже є набита люлька — «Тримай, діду»: віддає її просто з розмови
		if (buttonID == 1 && DomovykEntity.hasPipeInInventory(player) && (stage == DomovykEntity.STAGE_QUEST || (stage == DomovykEntity.STAGE_SUMMONED && step >= 2))) {
			dom.takePipeFrom(player);
			setStep(player, 0);
			player.closeContainer();
			return;
		}
		if (stage == DomovykEntity.STAGE_APPEASED) {
			// «Чим допомогти, діду?» — дід дає хатню справу й розповідає про неї
			if (buttonID == 1 && step == 0 && dom.nextChore(player) != null) {
				dom.offerChore(player);
				setStep(player, 1);
				return;
			}
		}
		if (stage == DomovykEntity.STAGE_SUMMONED) {
			if (buttonID == 1) {
				if (step < 2) {
					setStep(player, step + 1);
					if (step + 1 >= 2) // Домовик показує, як зробити ступу й люльку
						net.mcreator.mythologyolenchik.home.RecipeLocks.learnPipe(player);
					return;
				}
				// гравець пообіцяв принести люльку
				dom.setQuestStage(DomovykEntity.STAGE_QUEST);
				net.mcreator.mythologyolenchik.quest.Quests.start(player, net.mcreator.mythologyolenchik.quest.Quest.PIPE);
				player.displayClientMessage(Component.literal("§8(Порада: перетри лісові гриби у ступі й набий ними дерев'яну люльку.)"), false);
			} else if (step == 0) {
				// "Йди геть!" — ображається і йде з дому
				player.displayClientMessage(Component.literal("§6Домовик: §fНехай буде по-твоєму..."), false);
				// прогнав господаря — хата проклята, нового треба шукати
				setStep(player, 0);
				player.closeContainer();
				dom.banish(player);
				return;
			}
		}
		setStep(player, 0);
		player.closeContainer();
	}

	private static void setStep(Player player, double value) {
		player.getCapability(MythologyOlenchikModVariables.PLAYER_VARIABLES_CAPABILITY, null).ifPresent(cap -> {
			cap.domovyk_chant_count = value;
			cap.syncPlayerVariables(player);
		});
	}
}
