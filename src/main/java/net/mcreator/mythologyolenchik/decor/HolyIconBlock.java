package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import net.mcreator.mythologyolenchik.home.WallDecorBlock;

import javax.annotation.Nullable;

/**
 * Ікона храмового письма. Це один блок із шістнадцятьма сюжетами, як картина: коли ставиш, випадає один із них;
 * присядь і натисни порожньою рукою — буде наступний. Сюжети: Вседержитель, Одигітрія, Миколай, Юрій, Михаїл,
 * Трійця, Розп'яття, Різдво, Воскресіння, Покрова, Іван Хреститель, Петро, Варвара, Благовіщення, Ілля,
 * Спас Нерукотворний. Помолитися можна так само, як перед хатньою іконою.
 */
public class HolyIconBlock extends WallDecorBlock {
	public static final int VARIANTS = 16;
	public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, VARIANTS - 1);
	public static final String[] TITLES = {"Христос Вседержитель", "Богородиця Одигітрія", "Святий Миколай", "Святий Юрій Змієборець", "Архангел Михаїл", "Трійця",
			"Розп'яття", "Різдво Христове", "Воскресіння", "Покрова", "Іван Хреститель", "Апостол Петро", "Свята Варвара", "Благовіщення", "Пророк Ілля",
			"Спас Нерукотворний"};

	public HolyIconBlock(BlockBehaviour.Properties props) {
		super(props, 1, 1, 15, 15);
		registerDefaultState(defaultBlockState().setValue(VARIANT, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(VARIANT);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockState s = super.getStateForPlacement(ctx);
		return s == null ? null : s.setValue(VARIANT, ctx.getLevel().random.nextInt(VARIANTS));
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()) {
			if (!level.isClientSide) {
				BlockState next = state.setValue(VARIANT, (state.getValue(VARIANT) + 1) % VARIANTS);
				level.setBlock(pos, next, 3);
				player.displayClientMessage(net.minecraft.network.chat.Component.literal("§6" + TITLES[next.getValue(VARIANT)]), true);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		return DecorUse.use(CityDecorBlocks.HOLY_ICON, state, level, pos, player, hand, hit);
	}
}
