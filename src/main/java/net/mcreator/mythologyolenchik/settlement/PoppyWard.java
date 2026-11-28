package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Зі свяченим маком у руці двері не відчиняються, а піч не відкривається: ПКМ по порогу, вікну чи печі — це обсипання.
 * Блок не реагує, а предмет (useOn) — так.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class PoppyWard {
	private PoppyWard() {
	}

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void click(PlayerInteractEvent.RightClickBlock event) {
		if (SettlementContent.blessedPoppy != null && event.getItemStack().is(SettlementContent.blessedPoppy)) {
			event.setUseBlock(Event.Result.DENY);
			event.setUseItem(Event.Result.ALLOW);
		}
	}
}
