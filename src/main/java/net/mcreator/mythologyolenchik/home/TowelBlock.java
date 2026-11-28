package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;

import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.entity.DomovykIdentity;

import javax.annotation.Nullable;

/**
 * Вишитий рушник на покутті — оберіг роду.
 *  - Без рушника в хаті сирота-домовик з пустки не піде жити (хата для нього «чужа»).
 *  - З рушником дід добріє швидше (прихильність +50%), а коли вишивка така сама, як на його сорочці, — щодня тішиться ще більше.
 * П'ять кольорів вишивки: червона, чорна, синя, зелена, золота (з барвника при шитті).
 * ПКМ порожньою рукою — інакше пов'язати: STYLE 0 звисає, 1 перекинутий через кілок (два кінці, як над іконою), 2 складений вузлом.
 * Рушник можна постелити на стіл (див. DecorUse.stil).
 */
public class TowelBlock extends WallDecorBlock {
	public static final String[] IDS = {"towel_red", "towel_black", "towel_blue", "towel_green", "towel_gold"};
	public static final IntegerProperty STYLE = IntegerProperty.create("style", 0, 2);
	public final int color;

	public TowelBlock(int color) {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).sound(SoundType.WOOL).strength(0.4F), 4, 0, 12, 16);
		this.color = color;
		registerDefaultState(defaultBlockState().setValue(STYLE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(STYLE);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!player.getItemInHand(hand).isEmpty())
			return InteractionResult.PASS;
		if (!level.isClientSide) {
			level.setBlock(pos, state.cycle(STYLE), 3);
			level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.8F, 1.1F);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		if (level.isClientSide() || !(placer instanceof Player p))
			return;
		if (Quests.isActive(p, Quest.TOWEL))
			Quests.complete(p, Quest.TOWEL);
		p.displayClientMessage(Component.literal("§7Рушник з " + DomovykIdentity.SHIRTS_INSTR[color] + " вишивкою прикрасив стіну."), true);
	}
}
