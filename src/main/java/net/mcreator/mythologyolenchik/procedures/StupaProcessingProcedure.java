package net.mcreator.mythologyolenchik.procedures;

import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;
import net.mcreator.mythologyolenchik.mortar.MortarStation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LevelAccessor;

public class StupaProcessingProcedure {
    public static void execute(LevelAccessor world, double x, double y, double z, Entity entity) {
        if (entity instanceof ServerPlayer player) {
            InteractionHand hand = player.getMainHandItem().is(MythologyOlenchikModItems.STUPA.get())
                    ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            MortarStation.openHand(player, hand);
        }
    }
}
