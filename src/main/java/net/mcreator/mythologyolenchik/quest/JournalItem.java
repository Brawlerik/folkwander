package net.mcreator.mythologyolenchik.quest;

import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.level.Level;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Записник: усі справи гравця — що робити зараз і що вже зроблено. */
public class JournalItem extends Item {
	public JournalItem() {
		super(new Item.Properties().stacksTo(1));
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 1f);
		if (level.isClientSide())
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> net.mcreator.mythologyolenchik.client.gui.JournalScreen::open);
		else if (player instanceof net.minecraft.server.level.ServerPlayer server) {
			Quests.sync(server);
			net.mcreator.mythologyolenchik.settlement.VillageNet.syncJournal(server);
		}
		return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> list, TooltipFlag flag) {
		list.add(Component.literal("§7Справи, відвідані селища й польові нотатки."));
		list.add(Component.literal("§8ПКМ — розгорнути. ПКМ по істоті — занотувати зустріч."));
	}
}
