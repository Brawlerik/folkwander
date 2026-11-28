package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.advancements.CriteriaTriggers;

import javax.annotation.Nullable;

import java.util.List;

/** Зіпсована їжа з хати без господаря: кисле молоко й цвілий хліб. */
public final class SpoiledFood {
	private SpoiledFood() {
	}

	/** Цвілий хліб: їсти можна, але краще не треба. */
	public static class MoldyBread extends Item {
		public MoldyBread() {
			super(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.1F)
					.effect(() -> new MobEffectInstance(MobEffects.HUNGER, 600, 0), 0.8F)
					.effect(() -> new MobEffectInstance(MobEffects.POISON, 80, 0), 0.3F).build()));
		}

		@Override
		public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.literal("§7Зацвів у скрині, поки ніхто не доглядав хату"));
		}
	}

	/** Кисле молоко: п'ється як молоко, але ефектів не знімає, а нудить. Відро лишається. */
	public static class SourMilk extends Item {
		public SourMilk() {
			super(new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));
		}

		@Override
		public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
			if (entity instanceof ServerPlayer sp) {
				CriteriaTriggers.CONSUME_ITEM.trigger(sp, stack);
			}
			if (!level.isClientSide()) {
				entity.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
				entity.addEffect(new MobEffectInstance(MobEffects.HUNGER, 200, 0));
			}
			if (entity instanceof Player p && p.getAbilities().instabuild)
				return stack;
			stack.shrink(1);
			return stack.isEmpty() ? new ItemStack(Items.BUCKET) : stack;
		}

		@Override
		public int getUseDuration(ItemStack stack) {
			return 32;
		}

		@Override
		public UseAnim getUseAnimation(ItemStack stack) {
			return UseAnim.DRINK;
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			return ItemUtils.startUsingInstantly(level, player, hand);
		}

		@Override
		public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
			tooltip.add(Component.literal("§7Скисло в скрині. Пахне... сумнівно"));
		}
	}
}
