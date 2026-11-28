package net.mcreator.mythologyolenchik.client;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.mcreator.mythologyolenchik.settlement.CartEntity;
import net.mcreator.mythologyolenchik.client.renderer.SettlementRenderers;

/** Гравець на возі (видно збоку чи від третьої особи) нахиляється разом із возом, як і селяни. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CartRiderTilt {
	// найнижчий пріоритет: якщо інший мод скасує малювання, сюди не дійде — і зайвого push не буде
	@SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
	public static void pre(RenderPlayerEvent.Pre e) {
		e.getPoseStack().pushPose();
		if (e.getEntity().getVehicle() instanceof CartEntity cart)
			SettlementRenderers.tiltWith(cart, e.getPoseStack(), e.getPartialTick());
	}

	@SubscribeEvent
	public static void post(RenderPlayerEvent.Post e) {
		e.getPoseStack().popPose();
	}
}
