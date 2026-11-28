package net.mcreator.mythologyolenchik.hut;

import java.util.function.Consumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.List;

/** Предмет для креативу: ставить цілу хатинку свого виду (стиль — випадковий) дверима до гравця. */
public class HutPlacerItem extends Item {
	private final HutKind kind;

	public HutPlacerItem(HutKind kind) {
		super(new Item.Properties().stacksTo(16).rarity(kind == HutKind.BOSS ? Rarity.EPIC : Rarity.UNCOMMON));
		this.kind = kind;
	}

	public HutKind kind() {
		return kind;
	}

	@Override
	public void initializeClient(Consumer<IClientItemExtensions> consumer) {
		consumer.accept(new IClientItemExtensions() {
			@Override
			public BlockEntityWithoutLevelRenderer getCustomRenderer() {
				return net.mcreator.mythologyolenchik.client.renderer.HutItemRenderer.get();
			}
		});
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		if (!(ctx.getLevel() instanceof ServerLevel level))
			return InteractionResult.SUCCESS;
		BlockPos heart = ctx.getClickedPos().relative(ctx.getClickedFace());
		if (ctx.getClickedFace() != Direction.UP)
			heart = ctx.getClickedPos().above();
		Direction facing = ctx.getHorizontalDirection().getOpposite();
		String[] t = kind.templates();
		if (!HutHeartBlock.build(level, heart, facing, kind, t[level.random.nextInt(t.length)]))
			return InteractionResult.FAIL;
		if (ctx.getPlayer() != null && !ctx.getPlayer().getAbilities().instabuild)
			ctx.getItemInHand().shrink(1);
		return InteractionResult.CONSUME;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.literal(kind == HutKind.BOSS ? "§5Головна хата з болота. Обережно — б'ється!" : "§7Ставить хатинку, що вміє вставати й ходити"));
	}
}
