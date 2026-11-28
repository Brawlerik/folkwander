package net.mcreator.mythologyolenchik.client.renderer;

import com.pockyl.diegesis.api.client.*;
import com.pockyl.diegesis.api.event.SceneEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.mcreator.mythologyolenchik.settlement.*;
import net.mcreator.mythologyolenchik.client.model.FairHostModel;

@Mod.EventBusSubscriber(modid="mythology_olenchik",bus=Mod.EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class FairClient {
    @SubscribeEvent public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event){event.registerLayerDefinition(FairHostModel.LAYER,FairHostModel::layer);}
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event){
        event.registerBlockEntityRenderer(SettlementContent.fairAttractionEntity,FairAttractionRenderer::new);
        event.registerEntityRenderer(SettlementContent.fairHost,FairHostRenderer::new);event.registerEntityRenderer(SettlementContent.fortuneTeller,FairHostRenderer::new);
    }
    @SubscribeEvent public static void setup(FMLClientSetupEvent event){event.enqueueWork(()->{for(String name:FairDiegesis.NAMES)DiegesisClient.registerBehavior(new ResourceLocation("mythology_olenchik",name),view->new Behavior());});}

    /**
     * Гру оплачено в розмові — заходимо в сцену атракціону так само, як при кліку по ньому: закриваємо розмову й даємо
     * Diegesis власний клієнтський вхід (він сам попросить сервер, і той підтвердить).
     */
    public static void enterGame(net.minecraft.core.BlockPos pos) {
        Minecraft mc=Minecraft.getInstance();var player=mc.player;if(player==null||mc.level==null)return;
        if(DiegesisClient.isFocused()&&DiegesisClient.focusedStation().map(v->v.pos().equals(pos)).orElse(false))return;
        if(mc.screen!=null&&!DiegesisClient.isStationScreen(mc.screen))mc.setScreen(null);
        var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),net.minecraft.core.Direction.UP,pos,false);
        var result=com.pockyl.diegesis.impl.client.DiegesisClientRuntime.onUseBlock(player,net.minecraft.world.InteractionHand.MAIN_HAND,hit);
        if(!result.consumesAction())player.displayClientMessage(Component.literal("§6Гра почалася — підійди до атракціону й клацни по ньому."),true);
    }

    /** Чи гравець зараз дивиться на атракціон ярмарку (тоді власного тіла в кадрі не видно). */
    static boolean watchingFair() {
        if(!DiegesisClient.isFocused())return false;
        return DiegesisClient.focusedStation().map(view->view.level().getBlockEntity(view.pos()) instanceof FairAttractionEntity).orElse(false);
    }

    private static final class Behavior implements StationBehavior {
        private boolean closeup;private int lastPhase=-1;
        private FairAttractionEntity game(StationView view){return view.level().getBlockEntity(view.pos()) instanceof FairAttractionEntity g?g:null;}
        private boolean mine(FairAttractionEntity game){var p=Minecraft.getInstance().player;return p!=null&&game.ownedBy(p.getUUID());}
        private String caption(FairAttractionEntity game) {
            if(game.phase==3)return game.result;
            if(game.phase==0)return "Плату бере "+game.hostTitle()+" — поговори з ним біля шатра. Escape — відійти.";
            if(!mine(game))return "Грає інший відвідувач — дивися.";
            return switch(game.kind()) {
                case FairGameRules.FORTUNE->"Дивися в кулю — дорога сама покаже знак…";
                case FairGameRules.STRONGMAN->"Клацни по молоту, коли сила на самому піку (або Пробіл)";
                case FairGameRules.CUPS->game.phase==2?"Клацни по кухлю, під яким горошина":"Стеж за кухлем із горошиною";
                default->"Колесо крутиться… покажчик угорі визначить приз";
            };
        }
        private void hit(StationView view,FairAttractionEntity game) {
            CompoundTag data=new CompoundTag();data.putDouble("T",game.elapsed(Minecraft.getInstance().getFrameTime()));
            view.sendAction("hit",data);
        }
        @Override public void frame(StationView view,float delta) {
            FairAttractionEntity game=game(view);if(game==null)return;
            if(game.kind()==FairGameRules.FORTUNE&&game.phase>=1&&!closeup&&view.isFocused()){view.glance("crystal");closeup=true;}
            if(game.phase==0&&closeup){view.glanceBack();closeup=false;}
            int key=game.phase*10+(mine(game)?1:0);
            if(view.isFocused()&&lastPhase!=key){lastPhase=key;view.showCaption(Component.literal(caption(game)),game.phase==3?7:6);}
            for(int i=0;i<3;i++) {
                int identity=i;
                if(game.kind()==2){double time=game.phase==3?FairGameRules.cupsEnd(game.stake):game.elapsed(Minecraft.getInstance().getFrameTime());double[] p=FairGameRules.cupPose(game.seed,game.stake,i,time,game.phase);view.node("cup"+i).ifPresent(node->node.moveTo((float)(-p[0]*16-(identity==0?5:identity==2?-5:0)),(float)(p[1]*16),(float)(-p[2]*16),0));}
            }
        }
        @Override public void onEvent(StationView view,SceneEvent event) {
            FairAttractionEntity game=game(view);if(game==null||!(event instanceof SceneEvent.Click click)||!view.isFocused()||!mine(game))return;
            String node=click.node();if(node==null)return;
            if(node.equals("hammer")&&game.kind()==FairGameRules.STRONGMAN&&game.phase==1){hit(view,game);return;}
            if(node.matches("cup[0-2]")&&game.kind()==FairGameRules.CUPS&&game.phase==2){int identity=node.charAt(3)-'0',position=FairGameRules.order(game.seed,FairGameRules.swaps(game.stake))[identity];view.sendAction("cup"+position,new CompoundTag());}
        }
        @Override public boolean onKey(StationView view,int key,int scan,int modifiers){FairAttractionEntity game=game(view);if(key==32&&game!=null&&game.kind()==FairGameRules.STRONGMAN&&game.phase==1&&mine(game)){hit(view,game);return true;}return false;}
    }
}
