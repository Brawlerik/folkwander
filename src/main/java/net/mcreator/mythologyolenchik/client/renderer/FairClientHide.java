package net.mcreator.mythologyolenchik.client.renderer;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Поки гравець грає на ярмарку, камера дивиться на атракціон — свого тіла («привида» поруч) він не бачить. */
@Mod.EventBusSubscriber(modid="mythology_olenchik",bus=Mod.EventBusSubscriber.Bus.FORGE,value=Dist.CLIENT)
public final class FairClientHide {
    @SubscribeEvent public static void player(RenderPlayerEvent.Pre event) {
        if(event.getEntity()==Minecraft.getInstance().player&&workingAtStation())event.setCanceled(true);
    }
    @SubscribeEvent public static void hand(RenderHandEvent event) {
        if(workingAtStation())event.setCanceled(true);
    }
    private static boolean workingAtStation() {
        return FairClient.watchingFair() || net.mcreator.mythologyolenchik.pottery.PotteryControls.watchingWheel();
    }
    private FairClientHide() {}
}
