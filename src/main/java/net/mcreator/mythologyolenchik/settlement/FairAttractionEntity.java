package net.mcreator.mythologyolenchik.settlement;

import java.util.UUID;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;

/**
 * World-space games. Плату бере володар шатра в розмові ({@link #start}); у сцені гравець лише грає — клацає по молоту чи
 * кухлю. Сервер вирішує ставку, час і виграш.
 */
public final class FairAttractionEntity extends BlockEntity {
    public int phase,stake=1,ball,score,choice=-1;
    public long started,seed,resultAt;
    public int vision;public BlockPos visionPos;
    public String result="",fair="";
    private UUID owner;
    private int paid, till;
    private boolean paidInCoins;
    private long tillDay = Long.MIN_VALUE;
    public FairAttractionEntity(BlockPos pos,BlockState state){super(SettlementContent.fairAttractionEntity,pos,state);}
    public int kind(){return getBlockState().getValue(FairAttractionBlock.KIND);}
    public String hostTitle(){return FairPavilions.TITLES[kind()].toLowerCase();}
    public boolean ownedBy(UUID player){return player!=null&&player.equals(owner);}

    // ---------------------------------------------------------------- годинник
    // Клієнтський час гри раз на секунду підправляє сервер — від цього анімація смикалася («підпінговувала»).
    // На клієнті рахуємо від моменту, коли побачили початок, власним рівним годинником; з сервером звіряємося лише при
    // великому розходженні (пауза, справжній лаг).
    private final long[] anchorKey={Long.MIN_VALUE,Long.MIN_VALUE},anchorNanos=new long[2];private final double[] anchorValue=new double[2];
    public double elapsed(float partial){return since(started,partial,0);}
    public double sinceResult(float partial){return since(resultAt,partial,1);}
    private double since(long from,float partial,int slot) {
        if(level==null)return 0;
        double raw=Math.max(0,level.getGameTime()+partial-from);
        if(!level.isClientSide)return raw;
        long now=System.nanoTime();
        if(anchorKey[slot]!=from){anchorKey[slot]=from;anchorValue[slot]=raw;anchorNanos[slot]=now;return raw;}
        double smooth=anchorValue[slot]+(now-anchorNanos[slot])/5.0E7;
        if(Math.abs(smooth-raw)>20){anchorValue[slot]=raw;anchorNanos[slot]=now;return raw;}
        return smooth;
    }

    public void changed(){setChanged();if(level!=null&&!level.isClientSide)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3);}
    private void tell(ServerPlayer player,String text){player.displayClientMessage(Component.literal(text),true);}
    public static int cost(int kind,int stake){return kind==FairGameRules.CUPS?stake:kind==FairGameRules.FORTUNE?3:2;}

    private boolean canFund(ServerLevel level, int prize) {
        long day = Village.day(level);
        if (tillDay != day) {
            till = 60;
            tillDay = day;
        }
        return till >= prize;
    }

    private void payPrize(ServerPlayer player, int units) {
        if (paidInCoins) {
            int amount = FairRewards.price(units);
            till = Math.max(0, till - amount);
            Economy.award(player, amount);
        } else {
            FairRewards.give(player, new ItemStack(Items.EMERALD, units));
        }
    }

    String prizeLabel(int units) {
        return paidInCoins ? Economy.format(FairRewards.price(units)) : units + " смарагдів";
    }

    void refundVision(ServerPlayer player) {
        if (paidInCoins) {
            till = Math.max(0, till - paid);
            Economy.award(player, paid);
        } else {
            FairRewards.give(player, new ItemStack(Items.EMERALD, paid));
        }
    }

    /**
     * Гравець заплатив володареві шатра. Повертає null, якщо гра почалася (або вже йде в цього гравця), інакше — що скаже
     * володар.
     */
    public String start(ServerPlayer player,int wanted) {
        if(!(level instanceof ServerLevel server))return "Не зараз.";
        if(player.distanceToSqr(Vec3.atCenterOf(worldPosition))>14*14)return "Підійди ближче до шатра.";
        FairRewards.collect(player);
        if(!fair.isEmpty()&&!Fairs.active(server,fair))return "Ярмарок зачинено — приходь, як знову відкриємось.";
        if(phase==1||phase==2) {
            if(ownedBy(player.getUUID()))return null; // уже заплачено — просто повертається до гри
            return "Зараз грає інший відвідувач. Почекай трохи — подивися.";
        }
        if(kind()==FairGameRules.FORTUNE&&FairProphecy.claimOrRepeat(player))return "Знак тобі вже дано — іди за ним. Повторно платити не треба.";
        if(kind()==FairGameRules.CUPS)stake=wanted==3||wanted==5?wanted:1;
        int cost = FairRewards.price(cost(kind(), stake));
        int maxPrize = switch (kind()) {
            case FairGameRules.CUPS -> FairRewards.price(stake * 2);
            case FairGameRules.STRONGMAN -> FairRewards.price(4);
            case FairGameRules.WHEEL -> FairRewards.price(6);
            default -> 0;
        };
        if (!canFund(server, maxPrize))
            return "Каса наразі порожня. Приходь завтра.";
        if (!Economy.pay(player, cost))
            return "Для гри потрібно " + Economy.format(cost) + ".";
        till = Math.min(120, till + cost);
        paidInCoins = true;
        owner=player.getUUID();paid=cost;phase=1;started=server.getGameTime();seed=server.random.nextLong();ball=server.random.nextInt(3);choice=-1;score=0;result="";
        if(kind()==FairGameRules.FORTUNE)FairProphecy.prepare(player,this);
        changed();server.playSound(null,worldPosition,SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.BLOCKS,.6F,.8F);
        return null;
    }

    /** Блок атракціону напряму: грати можна лише після оплати в розмові. */
    public void interact(ServerPlayer player,Vec3 hit) {
        if(player.distanceToSqr(Vec3.atCenterOf(worldPosition))>36)return;
        if(phase==0||phase==3){tell(player,"§6Плату за гру бере "+FairPavilions.TITLES[kind()].toLowerCase()+" — поговори з ним біля шатра.");return;}
        if(!ownedBy(player.getUUID())){tell(player,"§7Зараз грає інший відвідувач. Можеш подивитися.");return;}
        if(kind()==FairGameRules.STRONGMAN&&phase==1){strike(player,-1);return;}
        if(kind()==FairGameRules.CUPS&&phase==2){
            Direction facing=getBlockState().getValue(HorizontalDirectionalBlock.FACING),right=facing.getCounterClockWise();Vec3 center=Vec3.atCenterOf(worldPosition);
            double side=(hit.x-center.x)*right.getStepX()+(hit.z-center.z)*right.getStepZ();choose(player,Math.max(0,Math.min(2,(int)Math.floor((side+.5)*3))));
        }
    }

    /** Удар молотом. {@code seen} — мить, яку бачив гравець на своєму екрані (якщо правдоподібна), інакше серверний час. */
    public void strike(ServerPlayer player,double seen) {
        if(kind()!=FairGameRules.STRONGMAN||phase!=1||!ownedBy(player.getUUID()))return;
        double now=elapsed(0),at=seen>=0&&seen<=now+3&&seen>=now-25?seen:now;
        score=(int)Math.round(FairGameRules.power(at));paid=0;
        if(score>=92){FairRewards.give(player,new ItemStack(SettlementContent.fairMedal));payPrize(player, score >= 99 ? 4 : 2);}
        else if(score>=70)FairRewards.give(player,new ItemStack(Items.COOKIE,4));
        result="Сила: "+score+" / 100 · "+(score>=92?"ПЕРЕМОГА!":score>=70?"Добрий удар!":"Спробуй влучити в пік");
        sound(score>=92?SoundEvents.BELL_BLOCK:SoundEvents.ANVIL_LAND);finish();
    }

    /** Гравець обрав кухоль на місці {@code position} (0..2). */
    public void choose(ServerPlayer player,int position) {
        if(kind()!=FairGameRules.CUPS||phase!=2||!ownedBy(player.getUUID()))return;
        choice=Math.max(0,Math.min(2,position));
        int answer=FairGameRules.ballPosition(seed,stake,ball);paid=0;
        if(choice==answer){payPrize(player, stake * 2);result="Вгадав! Виграш: " + prizeLabel(stake * 2);sound(SoundEvents.PLAYER_LEVELUP);}
        else {result="Горошина була під іншим кухлем. Цього разу не вгадав.";sound(SoundEvents.WOODEN_BUTTON_CLICK_ON);}
        finish();
    }
    private void sound(SoundEvent event){if(level!=null)level.playSound(null,worldPosition,event,SoundSource.BLOCKS,.7F,1);}
    private void finish(){phase=3;resultAt=level.getGameTime();changed();}
    public void cancel() {
        if (!(level instanceof ServerLevel server) || paid <= 0)
            return;
        if (paidInCoins && owner != null) {
            till = Math.max(0, till - paid);
            Economy.refund(server, owner, paid);
        } else {
            FairRewards.refund(server, owner, paid);
        }
        paid = 0;
        phase = 0;
        changed();
    }
    public static void tick(Level level,BlockPos pos,BlockState state,FairAttractionEntity game) {
        if(!(level instanceof ServerLevel server)||game.phase==0)return;
        long elapsed=server.getGameTime()-game.started;
        if(game.phase==3){if(server.getGameTime()-game.resultAt>200){game.phase=0;game.changed();}return;}
        ServerPlayer player=game.owner==null?null:server.getServer().getPlayerList().getPlayer(game.owner);
        if(player==null||player.serverLevel()!=server||player.distanceToSqr(Vec3.atCenterOf(pos))>24*24||elapsed>2400){game.cancel();return;}
        if(game.kind()==FairGameRules.CUPS&&game.phase==1&&elapsed>=FairGameRules.cupsEnd(game.stake)){game.phase=2;game.changed();game.sound(SoundEvents.WOODEN_BUTTON_CLICK_ON);}
        else if(game.kind()==FairGameRules.WHEEL&&elapsed>=FairGameRules.WHEEL_TIME) {
            int sector=FairGameRules.wheelSector(game.seed),prize=FairGameRules.WHEEL_PRIZES[sector];game.paid=0;
            if(prize>0)game.payPrize(player, prize);if(prize==6)FairRewards.give(player,new ItemStack(SettlementContent.fairMedal));
            game.result=prize>0?"Виграш: " + game.prizeLabel(prize)+(prize==6?" і медаль!":"!"):"Цього разу порожній сектор";game.sound(prize>0?SoundEvents.PLAYER_LEVELUP:SoundEvents.WOODEN_BUTTON_CLICK_ON);game.finish();
        } else if(game.kind()==FairGameRules.FORTUNE&&elapsed>=100){game.result=FairProphecy.reveal(player,pos);game.paid=0;game.finish();}
    }
    @Override protected void saveAdditional(CompoundTag tag){super.saveAdditional(tag);tag.putInt("Vision",vision);if(visionPos!=null)tag.putLong("VisionPos",visionPos.asLong());tag.putInt("Phase",phase);tag.putInt("Stake",stake);tag.putInt("Ball",ball);tag.putInt("Score",score);tag.putInt("Choice",choice);tag.putLong("Start",started);tag.putLong("Seed",seed);tag.putLong("ResultAt",resultAt);tag.putString("Result",result);tag.putString("Fair",fair);tag.putInt("Paid",paid);tag.putBoolean("PaidInCoins",paidInCoins);tag.putInt("Till",till);tag.putLong("TillDay",tillDay);if(owner!=null)tag.putUUID("Owner",owner);}
    @Override public void load(CompoundTag tag){super.load(tag);vision=tag.getInt("Vision");visionPos=tag.contains("VisionPos")?BlockPos.of(tag.getLong("VisionPos")):null;phase=tag.getInt("Phase");stake=Math.max(1,tag.getInt("Stake"));ball=tag.getInt("Ball");score=tag.getInt("Score");choice=tag.getInt("Choice");started=tag.getLong("Start");seed=tag.getLong("Seed");resultAt=tag.getLong("ResultAt");result=tag.getString("Result");fair=tag.getString("Fair");paid=tag.getInt("Paid");paidInCoins=tag.getBoolean("PaidInCoins");till=tag.getInt("Till");tillDay=tag.contains("TillDay")?tag.getLong("TillDay"):Long.MIN_VALUE;owner=tag.hasUUID("Owner")?tag.getUUID("Owner"):null;}
    @Override public CompoundTag getUpdateTag(){return saveWithoutMetadata();}
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}
    @Override public AABB getRenderBoundingBox(){return new AABB(worldPosition).inflate(2,5,2);}
}
