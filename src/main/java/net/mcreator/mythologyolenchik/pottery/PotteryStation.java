package net.mcreator.mythologyolenchik.pottery;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.state.StationSchema;
import com.pockyl.diegesis.api.station.StationContext;
import com.pockyl.diegesis.api.station.StationLogic;
import com.pockyl.diegesis.api.station.StationType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod.EventBusSubscriber(modid = PotteryContent.MOD, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class PotteryStation {
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> Diegesis.station(PotteryContent.id("pottery_wheel"))
            .block(() -> PotteryContent.WHEEL).exclusive().reach(5)
            .openWhen((player, pos, state) -> StationType.OpenCondition.DEFAULT.test(player, pos, state)
                && (!(player.level().getBlockEntity(pos) instanceof WheelEntity wheel) || !wheel.workingNpc()))
            .schema(StationSchema.builder().build()).logic(station -> new Logic()).register());
    }

    private static final class Logic implements StationLogic {
        @Override public void onOpen(StationContext context, Player player) {
            if (!(player instanceof ServerPlayer sp) || !(context.blockEntity() instanceof WheelEntity wheel)) return;
            if (!wheel.open(sp)) Diegesis.close(sp);
        }

        @Override public void onClose(StationContext context, Player player) {
            if (context.blockEntity() instanceof WheelEntity wheel) wheel.close(player.getUUID());
        }

        @Override public void onCustomAction(StationContext context, Player player, String action, CompoundTag data) {
            if (!(player instanceof ServerPlayer sp) || !context.users().contains(player)
                    || !(context.blockEntity() instanceof WheelEntity wheel) || wheel.workingNpc()
                    || !player.blockPosition().closerThan(wheel.getBlockPos(), 6)) return;
            switch (action) {
                case "pattern" -> { if (data.contains("Form", 3)) wheel.choosePattern(sp, data.getInt("Form")); }
                case "sculpt" -> wheel.sculpt(sp, data);
                case "finish" -> { if (data.contains("Form", 3)) wheel.finish(sp, data.getInt("Form")); }
                case "smooth" -> wheel.smooth(sp);
                case "reclaim" -> wheel.reclaim(sp);
            }
        }
    }

    private PotteryStation() {}
}
