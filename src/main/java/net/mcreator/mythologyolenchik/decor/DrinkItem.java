package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundEvent;

/** Напій у пляшці (кава, медовуха, ряжанка): п'ється, повертає порожню пляшку. */
public class DrinkItem extends Item {
	public DrinkItem(Item.Properties props) {
		super(props.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.DRINK;
	}

	@Override
	public SoundEvent getDrinkingSound() {
		return SoundEvents.GENERIC_DRINK;
	}

	@Override
	public SoundEvent getEatingSound() {
		return SoundEvents.GENERIC_DRINK;
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
		ItemStack r = super.finishUsingItem(stack, level, e);
		if (e instanceof Player p && !p.getAbilities().instabuild) {
			if (r.isEmpty())
				return new ItemStack(Items.GLASS_BOTTLE);
			if (!p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE)))
				p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
		}
		return r;
	}
}
