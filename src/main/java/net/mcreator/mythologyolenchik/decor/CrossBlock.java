package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/**
 * Хрест, що стоїть на будь-чому: на півплиті, сходинці чи шапці бані він опускається до її верху (LOW), а не висить
 * у повітрі на пів блока.
 */
public class CrossBlock extends DecorBlock {
	public static final BooleanProperty LOW = BooleanProperty.create("low");

	public CrossBlock(Properties props, double[][] boxes) {
		super(props, 0, 0, boxes);
		registerDefaultState(defaultBlockState().setValue(LOW, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LOW);
	}

	static boolean low(BlockGetter l, BlockPos pos) {
		BlockPos b = pos.below();
		VoxelShape sh = l.getBlockState(b).getCollisionShape(l, b);
		return !sh.isEmpty() && sh.max(Direction.Axis.Y) <= 0.55;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return super.getStateForPlacement(ctx).setValue(LOW, low(ctx.getLevel(), ctx.getClickedPos()));
	}

	@Override
	public BlockState updateShape(BlockState st, Direction d, BlockState n, LevelAccessor l, BlockPos pos, BlockPos np) {
		return d == Direction.DOWN ? st.setValue(LOW, low(l, pos)) : st;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		// Опущена модель не повинна блокувати встановлення через зіткнення з опорною півплитою.
		return net.minecraft.world.phys.shapes.Shapes.empty();
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		VoxelShape s = super.getShape(state, level, pos, ctx);
		return state.getValue(LOW) ? s.move(0, -0.5, 0) : s;
	}
}
