package net.mcreator.mythologyolenchik.item;

import java.util.List;
import java.util.function.Consumer;
import net.mcreator.mythologyolenchik.mortar.MortarClient;
import net.mcreator.mythologyolenchik.mortar.MortarContent;
import net.mcreator.mythologyolenchik.mortar.MortarStation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

public class StupaItem extends BlockItem {
    public StupaItem() {
        super(MortarContent.BLOCK, new Properties().stacksTo(1));
    }

    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("mortar.mythology_olenchik.use").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("mortar.mythology_olenchik.place").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) MortarStation.openHand(server, hand);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isShiftKeyDown()) return super.useOn(context);
        return use(context.getLevel(), player, context.getHand()).getResult();
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return MortarClient.itemRenderer();
            }
        });
    }
}
