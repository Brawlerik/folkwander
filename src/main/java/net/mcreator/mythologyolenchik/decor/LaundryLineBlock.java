package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Мотузка для сушіння — одна на все: білизна, тараня, трави (колишні окремі «тараня на мотузці» й «сушені трави»).
 * На одному блоці мотузки — два гачки. ПКМ річчю — повісити (сира риба в'ялиться на тараню, свіжі трави й квіти
 * сохнуть у пучок зілля, на сонці й без дощу); ПКМ порожньою рукою — зняти найближче. Вміст у {@link DryingLine}.
 * PRESET — що повісити на свіжозгенерованій мотузці (заповнюється при першому оновленні блока у світі).
 */
public final class LaundryLineBlock extends DecorBlock implements EntityBlock {
	public static final BooleanProperty LEFT = BooleanProperty.create("left");
	public static final BooleanProperty RIGHT = BooleanProperty.create("right");
	public static final int NONE = 0, FISH = 1, HERBS = 2, LINEN = 3;
	public static final IntegerProperty PRESET = IntegerProperty.create("preset", 0, 3);

	LaundryLineBlock(Properties props) {
		super(props, 0, 0, new double[][] {{0, 13, 7, 16, 15, 9}});
		registerDefaultState(defaultBlockState().setValue(LEFT, false).setValue(RIGHT, false).setValue(PRESET, NONE));
	}

	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LEFT, RIGHT, PRESET);
	}

	@Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return ends(super.getStateForPlacement(ctx), ctx.getLevel(), ctx.getClickedPos());
	}

	@Override public BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor l, BlockPos here, BlockPos there) {
		return dir.getAxis().isHorizontal() ? ends(state, l, here) : state;
	}

	private static BlockState ends(BlockState state, BlockGetter level, BlockPos p) {
		Direction d = state.getValue(FACING);
		return state.setValue(LEFT, level.getBlockState(p.relative(d.getCounterClockWise())).getBlock() instanceof FenceBlock)
				.setValue(RIGHT, level.getBlockState(p.relative(d.getClockWise())).getBlock() instanceof FenceBlock);
	}

	@Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DryingLine(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		return level.isClientSide || type != DryingLine.TYPE ? null : (l, p, s, be) -> ((DryingLine) be).serverTick();
	}

	@Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof DryingLine line))
			return InteractionResult.PASS;
		return line.use(player, hand, hit) ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
	}

	@Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof DryingLine line)
			line.dropAll();
		super.onRemove(state, level, pos, next, moved);
	}
}
