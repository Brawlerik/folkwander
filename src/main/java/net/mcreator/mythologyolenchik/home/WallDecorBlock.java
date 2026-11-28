package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/** Те, що вішають на стіну (підкова, рушник): тримається стіни за спиною, FACING — від стіни. */
public abstract class WallDecorBlock extends HorizontalDirectionalBlock {
	private final VoxelShape[] shapes = new VoxelShape[4];

	/** Форма для FACING=north (стіна з півдня, z=16). */
	protected WallDecorBlock(BlockBehaviour.Properties props, double x0, double y0, double x1, double y1) {
		super(props.noCollission().noOcclusion());
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		shapes[Direction.NORTH.get2DDataValue()] = Block.box(x0, y0, 15, x1, y1, 16);
		shapes[Direction.SOUTH.get2DDataValue()] = Block.box(16 - x1, y0, 0, 16 - x0, y1, 1);
		shapes[Direction.WEST.get2DDataValue()] = Block.box(15, y0, 16 - x1, 16, y1, 16 - x0);
		shapes[Direction.EAST.get2DDataValue()] = Block.box(0, y0, x0, 1, y1, x1);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shapes[state.getValue(FACING).get2DDataValue()];
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		Direction facing = state.getValue(FACING);
		BlockPos wall = pos.relative(facing.getOpposite());
		return level.getBlockState(wall).isFaceSturdy(level, wall, facing);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		Direction face = ctx.getClickedFace();
		if (face.getAxis().isVertical())
			face = ctx.getHorizontalDirection().getOpposite();
		BlockState s = defaultBlockState().setValue(FACING, face);
		return s.canSurvive(ctx.getLevel(), ctx.getClickedPos()) ? s : null;
	}

	@Override
	public BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
		return dir == state.getValue(FACING).getOpposite() && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : state;
	}

	@Override
	public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
		return s.setValue(FACING, r.rotate(s.getValue(FACING)));
	}

	@Override
	public BlockState mirror(BlockState s, net.minecraft.world.level.block.Mirror m) {
		return s.rotate(m.getRotation(s.getValue(FACING)));
	}
}
