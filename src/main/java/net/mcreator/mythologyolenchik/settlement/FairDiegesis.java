package net.mcreator.mythologyolenchik.settlement;

import com.pockyl.diegesis.api.Diegesis;
import com.pockyl.diegesis.api.station.*;
import com.pockyl.diegesis.api.state.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Diegesis owns camera/picking. The physical block entity remains the single authoritative game. Кнопок нема: гру оплачують
 * у розмові з володарем шатра, а в сцені клацають по самому молоту чи кухлю.
 */
@Mod.EventBusSubscriber(modid="mythology_olenchik",bus=Mod.EventBusSubscriber.Bus.MOD)
public final class FairDiegesis {
    public static final String[] NAMES={"fair_fortune","fair_strongman","fair_cups","fair_wheel"};
    private static boolean registered;
    @SubscribeEvent public static void setup(FMLCommonSetupEvent event){event.enqueueWork(FairDiegesis::register);}
    public static void register() {
        if(registered)return;registered=true;
        for(int kind=0;kind<4;kind++) {
            final int selected=kind;
            Diegesis.station(new ResourceLocation("mythology_olenchik",NAMES[kind])).block(()->SettlementContent.fairAttraction)
                .when(state->state.getValue(FairAttractionBlock.KIND)==selected)
                .schema(StationSchema.builder().build())
                .exclusive().reach(16).logic(station->new Logic()).register();
        }
    }
    public static boolean open(ServerPlayer player,BlockPos pos){return Diegesis.open(player,pos);}
    public static void close(ServerPlayer player){Diegesis.close(player);}
    private static final class Logic implements StationLogic {
        private CompoundTag last=new CompoundTag();
        private FairAttractionEntity game(StationContext station){return station.blockEntity() instanceof FairAttractionEntity game?game:null;}
        @Override public void onCustomAction(StationContext station,Player player,String action,CompoundTag data) {
            if(!(player instanceof ServerPlayer sp))return;FairAttractionEntity game=game(station);if(game==null)return;
            if(action.equals("hit")){game.strike(sp,data.contains("T")?data.getDouble("T"):-1);return;}
            if(action.matches("cup[0-2]"))game.choose(sp,action.charAt(3)-'0');
        }
        @Override public void tick(StationContext station) {
            FairAttractionEntity game=game(station);if(game==null)return;
            CompoundTag data=game.getUpdateTag();
            if(!data.equals(last)){last=data.copy();station.state().setData(data);}
            // гра скінчилась і результат показано — камера сама повертається до гравця (у ворожки — довше, щоб дочитати)
            if(game.phase==3&&station.level().getGameTime()-game.resultAt==(game.kind()==FairGameRules.FORTUNE?170:100)) {
                List<Player> users=new ArrayList<>(station.users());
                for(Player user:users)if(user instanceof ServerPlayer sp)Diegesis.close(sp);
            }
        }
    }
    private FairDiegesis() {}
}
