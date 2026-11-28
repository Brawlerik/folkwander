package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Стіл, що зростається з сусідніми столами (ТЗ IV.32): стільниця суцільна, а ніжки, царги й перемички між сусідами
 * зникають — кілька блоків виглядають як один довгий (чи широкий) стіл. Ніжка в куті лишається, лише коли з обох
 * боків цього кута стола нема.
 */
public class TableBlock extends WorkBlock {
	public static final BooleanProperty NORTH = BlockStateProperties.NORTH, EAST = BlockStateProperties.EAST, SOUTH = BlockStateProperties.SOUTH,
			WEST = BlockStateProperties.WEST;

	public TableBlock(BlockBehaviour.Properties props, double[][] boxes) {
		super(props.randomTicks(), 0, 0, boxes);
		registerDefaultState(defaultBlockState().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		super.createBlockStateDefinition(b);
		b.add(NORTH, EAST, SOUTH, WEST);
	}

	static BooleanProperty prop(Direction d) {
		return switch (d) {
			case EAST -> EAST;
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			default -> NORTH;
		};
	}

	BlockState joined(BlockState s, LevelAccessor level, BlockPos pos) {
		for (Direction d : Direction.Plane.HORIZONTAL)
			s = s.setValue(prop(d), level.getBlockState(pos.relative(d)).getBlock() instanceof TableBlock);
		return s;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return joined(super.getStateForPlacement(ctx), ctx.getLevel(), ctx.getClickedPos());
	}

	@Override
	public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos np) {
		s = super.updateShape(s, d, n, level, pos, np);
		return d.getAxis().isHorizontal() && s.getBlock() == this ? s.setValue(prop(d), n.getBlock() instanceof TableBlock) : s;
	}

	/** Столи з генерації ставляться без сусідських оновлень — підправляємо з'єднання згодом. */
	@Override
	public void randomTick(BlockState s, ServerLevel level, BlockPos pos, RandomSource r) {
		BlockState j = joined(s, level, pos);
		if (j != s)
			level.setBlock(pos, j, 2);
	}
}
