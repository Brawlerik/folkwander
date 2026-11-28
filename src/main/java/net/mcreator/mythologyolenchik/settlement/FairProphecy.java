package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.effect.*;
import net.mcreator.mythologyolenchik.quest.*;

/** A vision names a real place, creates a journal quest and rewards the evening visit. */
final class FairProphecy {
    static boolean claimOrRepeat(ServerPlayer player) {
        if(Quests.isActive(player,Quest.FAIR_OMEN)) {
            if(Quests.step(player,Quest.FAIR_OMEN)==1){Quests.complete(player,Quest.FAIR_OMEN);FairRewards.give(player,new ItemStack(SettlementContent.seerCharm));player.sendSystemMessage(Component.literal("§dВорожка: «Ти почув знак. Носи цей оберіг — він розвіє нічну темряву»."));}
            else {BlockPos target=Quests.home(player,Quest.FAIR_OMEN);player.sendSystemMessage(Component.literal("§dЗнак чекає на заході сонця: "+(target==null?"дивися записник":target.getX()+", "+target.getY()+", "+target.getZ())+". Повторно платити не треба."));}
            return true;
        }return false;
    }
    static void prepare(ServerPlayer player,FairAttractionEntity game) {
        var data=SettlementData.get(player.serverLevel());BlockPos best=null;double distance=Double.MAX_VALUE;int type=0;
        for(var tag:data.global.getList("Waysides",10)) {
            var record=(net.minecraft.nbt.CompoundTag)tag;BlockPos p=BlockPos.of(record.getLong("Pray"));double d=p.distSqr(game.getBlockPos());
            if(d>64*64&&d<distance){best=p;distance=d;type=1;}
        }
        if(best==null)for(var village:data.all()){BlockPos p=village.square();double d=p.distSqr(game.getBlockPos());if(d>64*64&&d<distance){best=p;distance=d;type=0;}}
        game.vision=type;game.visionPos=best==null?game.getBlockPos():best;
    }
    static String reveal(ServerPlayer player,BlockPos origin) {
        if(Quests.isDone(player,Quest.FAIR_OMEN)){player.addEffect(new MobEffectInstance(MobEffects.LUCK,12000,0));return "Зорі прихильні · удача на день";}
        FairAttractionEntity game=player.serverLevel().getBlockEntity(origin) instanceof FairAttractionEntity g?g:null;
        if(game==null)return "Куля мовчить";
        if(game.visionPos==null||game.visionPos.equals(origin)){game.refundVision(player);return "Куля мовчить · плату повернуто";}
        Quests.start(player,Quest.FAIR_OMEN);Quests.setHome(player,Quest.FAIR_OMEN,game.visionPos);
        player.sendSystemMessage(Component.literal("§dВорожка: «Бачу "+(game.vision==1?"придорожню святиню":"сільський майдан")+". Коли сонце сідатиме, стань там і прислухайся. Потім повернися до мене». Координати записано в записник."));
        return "Пророцтво записане · знак на заході сонця";
    }
    static void tick(ServerPlayer player) {
        FairRewards.collect(player);
        if(player.level().dimension()!=net.minecraft.world.level.Level.OVERWORLD)return;
        if(!Quests.isActive(player,Quest.FAIR_OMEN)||Quests.step(player,Quest.FAIR_OMEN)!=0)return;
        BlockPos p=Quests.home(player,Quest.FAIR_OMEN);int hour=Village.hour(player.serverLevel());
        if(p!=null&&hour>=18&&hour<21&&player.blockPosition().closerThan(p,5)) {
            Quests.reach(player,Quest.FAIR_OMEN,1);player.serverLevel().sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,p.getX()+.5,p.getY()+1,p.getZ()+.5,28,1.5,1.2,1.5,.015);
            player.playNotifySound(net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,.8F,.7F);
        }
    }
}
