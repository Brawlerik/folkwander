package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

/** Refunds survive logout and block removal; a session cannot pay out twice. */
final class FairRewards {
    static int price(int tier) {
        return tier * 5;
    }
    static void give(ServerPlayer player,ItemStack stack){if(!player.getInventory().add(stack))player.drop(stack,false);player.getInventory().setChanged();}
    static void refund(ServerLevel level,UUID owner,int coins) {
        if(owner==null||coins<=0)return;
        var data=SettlementData.get(level);CompoundTag credit=data.global.getCompound("FairRefunds");
        credit.putInt(owner.toString(),credit.getInt(owner.toString())+coins);data.global.put("FairRefunds",credit);data.changed();
    }
    static void collect(ServerPlayer player) {
        var data=SettlementData.get(player.serverLevel());CompoundTag credit=data.global.getCompound("FairRefunds");String key=player.getUUID().toString();int coins=credit.getInt(key);
        if(coins<=0)return;credit.remove(key);data.changed();give(player,new ItemStack(Items.EMERALD,coins));
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal("§6Ярмарок повернув ставку за незавершену гру: "+coins+" смарагдів."));
    }
    static CompoundTag personal(Player player) {
        CompoundTag data=player.getPersistentData();if(!data.contains(Player.PERSISTED_NBT_TAG))data.put(Player.PERSISTED_NBT_TAG,new CompoundTag());
        return data.getCompound(Player.PERSISTED_NBT_TAG);
    }
    private FairRewards() {}
}
