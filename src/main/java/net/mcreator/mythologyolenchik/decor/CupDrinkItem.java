package net.mcreator.mythologyolenchik.decor;

import net.mcreator.mythologyolenchik.pottery.PotteryContent;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Напій у гончарній чашці (какао, чай, узвар, ягідний відвар з мідного посуду). Випив — у руці лишається та сама чашка
 * (чашка чи кухоль, з тією самою якістю). Налитий у пляшку (нема чашки) — повертає пляшку.
 */
public class CupDrinkItem extends Item {
	public CupDrinkItem(FoodProperties food) {
		super(new Item.Properties().stacksTo(8).food(food));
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

	/** Налити в посуд, який тримає гравець: запам'ятати, у що саме. */
	public static ItemStack pour(Item drink, ItemStack vessel) {
		ItemStack out = new ItemStack(drink);
		PotteryForm f = PotteryContent.form(vessel.getItem());
		if (f != null) {
			out.getOrCreateTag().putString("Vessel", f.id());
			out.getOrCreateTag().putInt("Quality", PotteryContent.quality(vessel));
		} else
			out.getOrCreateTag().putString("Vessel", "bottle");
		return out;
	}

	/** Чи годиться посуд, щоб налити напій. */
	public static boolean vessel(ItemStack s) {
		PotteryForm f = PotteryContent.form(s.getItem());
		return f != null && !PotteryContent.raw(s.getItem()) && (f == PotteryForm.CUP || f == PotteryForm.MUG) || s.is(Items.GLASS_BOTTLE);
	}

	static ItemStack empty(ItemStack drink) {
		String v = drink.hasTag() ? drink.getTag().getString("Vessel") : "";
		if (v.equals("bottle"))
			return new ItemStack(Items.GLASS_BOTTLE);
		PotteryForm f = v.equals("mug") ? PotteryForm.MUG : PotteryForm.CUP;
		int q = drink.hasTag() && drink.getTag().contains("Quality") ? drink.getTag().getInt("Quality") : 1;
		return PotteryContent.stack(f, false, q);
	}

	@Override
	public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player p, net.minecraft.world.InteractionHand hand) {
		// чай + мед у другій руці — чай з медом, без меню
		if (this == CopperPot.CHAI && CopperPot.honey(p, level))
			return net.minecraft.world.InteractionResultHolder.sidedSuccess(p.getItemInHand(hand), level.isClientSide);
		return super.use(level, p, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity e) {
		ItemStack back = empty(stack);
		ItemStack r = super.finishUsingItem(stack, level, e);
		if (e instanceof Player p && !p.getAbilities().instabuild) {
			if (r.isEmpty())
				return back;
			if (!p.getInventory().add(back))
				p.drop(back, false);
		}
		return r;
	}
}
