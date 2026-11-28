package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.effect.*;

public final class SeerCharmItem extends Item {
    public SeerCharmItem(){super(new Properties().stacksTo(1).rarity(Rarity.UNCOMMON));}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if(!level.isClientSide){player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,1200,0));player.getCooldowns().addCooldown(this,6000);}
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }
}
