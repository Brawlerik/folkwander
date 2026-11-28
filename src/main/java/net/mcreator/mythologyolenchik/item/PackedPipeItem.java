package net.mcreator.mythologyolenchik.item;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public class PackedPipeItem extends Item {
	public PackedPipeItem() {
		super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
				.food((new FoodProperties.Builder()).nutrition(0).saturationMod(0f).alwaysEat()
						.effect(() -> new MobEffectInstance(MobEffects.CONFUSION, 200, 0), 1.0f).build()));
	}

	@Override
	public UseAnim getUseAnimation(ItemStack itemstack) {
		return UseAnim.DRINK; // Анімація затягування (як пиття)
	}

	@Override
	public void appendHoverText(ItemStack itemstack, Level world, List<Component> list, TooltipFlag flag) {
		super.appendHoverText(itemstack, world, list, flag);
		list.add(Component.literal("§7Заправлена сушеними грибами."));
		list.add(Component.literal("§cВикликає сильне запаморочення."));
		list.add(Component.literal("§6Домовики від такого не відмовляються."));
	}
}