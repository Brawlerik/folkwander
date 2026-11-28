package net.mcreator.mythologyolenchik.tool;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Гномський клин і похідний ворот (документ «Прогресія», IV.2). Не «супермолот»: працює лише з серверно
 * позначеними рухомими масами — плитами в пазах, противагами, затопленими ящиками на кільцях (приймачі типу
 * wedge/winch у скарбницях і сюжетних локаціях). Звичайні блоки й будівлі не зсуває. Альтернатива — Зрушення II/III.
 * Повноцінно видається гномами в K2; до того — тимчасовий рецепт у кузні.
 */
public final class GnomeWedge extends Item {
	public static Item ITEM;
	/** (гравець, блок, "wedge" | "winch") → true, якщо це рухома маса / ворот. Ставить settlement.Treasures. */
	public static Receiver HOOKS = (p, pos, type) -> false;

	public interface Receiver {
		boolean test(ServerPlayer p, BlockPos pos, String type);
	}

	public GnomeWedge() {
		super(new Item.Properties().durability(128));
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Setup {
		@SubscribeEvent
		public static void register(RegisterEvent event) {
			event.register(Registries.ITEM, h -> h.register(new ResourceLocation("mythology_olenchik", "gnome_wedge"), ITEM = new GnomeWedge()));
		}

		@SubscribeEvent
		public static void tabs(BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
				event.accept(ITEM);
		}
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level level = ctx.getLevel();
		if (level.isClientSide)
			return InteractionResult.SUCCESS;
		if (!(ctx.getPlayer() instanceof ServerPlayer p))
			return InteractionResult.PASS;
		BlockPos pos = ctx.getClickedPos();
		boolean ok = HOOKS.test(p, pos, "wedge") || HOOKS.test(p, pos, "winch");
		ServerLevel sl = (ServerLevel) level;
		if (ok) {
			sl.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, .35F, 1.6F);
			sl.sendParticles(ParticleTypes.CRIT, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 10, .4, .3, .4, .1);
			ctx.getItemInHand().hurtAndBreak(1, p, x -> x.broadcastBreakEvent(ctx.getHand()));
			p.getCooldowns().addCooldown(this, 20);
			return InteractionResult.CONSUME;
		}
		p.displayClientMessage(Component.literal("§7Клину нема за що зачепитися: він бере лише плити в пазах, противаги й вантажні кільця."), true);
		return InteractionResult.FAIL;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
		tip.add(Component.literal("§7ПКМ по плиті в пазах, противазі чи кільцю — підважити / накрутити ворот."));
		tip.add(Component.literal("§8Будівель і звичайних блоків не зсуває."));
	}

	@Override
	public Component getName(ItemStack stack) {
		return Component.literal("Гномський клин і ворот");
	}
}
