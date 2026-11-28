package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Лелече гніздо. Лелеки будують його поступово (STAGE 0 — кілька гілочок, 3 — готове гніздо) і кладуть яйця (EGGS).
 * Поставлене гравцем чи селом — одразу готове й порожнє; лелеки знаходять такі гнізда й повертаються до них.
 * LOW — під гніздом нижній півблок (гребінь даху, приступка): гніздо осідає на нього, а не висить у повітрі.
 */
public class StorkNestBlock extends DecorBlock {
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
	public static final IntegerProperty EGGS = IntegerProperty.create("eggs", 0, 4);
	public static final BooleanProperty LOW = BooleanProperty.create("low");
	private final VoxelShape[] lowShapes = new VoxelShape[4];

	public StorkNestBlock(Properties props, double[][] boxes) {
		super(props, 0, 0, boxes);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAGE, 3).setValue(EGGS, 0).setValue(LOW, false));
		for (int i = 0; i < 4; i++)
			lowShapes[i] = shapes[i].move(0, -0.5, 0);
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, STAGE, EGGS, LOW);
	}

	/** Чи нижче — опора лише до половини висоти (нижній півблок, низька приступка). */
	public static boolean lowBelow(BlockGetter l, BlockPos pos) {
		BlockState b = l.getBlockState(pos.below());
		if (b.isAir() || b.getBlock() instanceof StorkNestBlock)
			return false;
		VoxelShape s = b.getCollisionShape(l, pos.below());
		if (s.isEmpty())
			return false;
		double top = s.max(Direction.Axis.Y);
		return top > 0.3 && top <= 0.55;
	}

	public static boolean supported(BlockGetter level, BlockPos pos) {
		BlockPos below = pos.below();
		BlockState block = level.getBlockState(below);
		return !block.getCollisionShape(level, below).isEmpty() && (block.isSolidRender(level, below)
				|| block.is(BlockTags.LOGS) || block.getBlock() instanceof SlabBlock || block.getBlock() instanceof StairBlock);
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
		return supported(level, pos);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return super.getStateForPlacement(ctx).setValue(STAGE, 3).setValue(EGGS, 0).setValue(LOW, lowBelow(ctx.getLevel(), ctx.getClickedPos()));
	}

	@Override
	public void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
		super.onPlace(state, level, pos, old, moving);
		// поставлене кодом (лелеки, село) — теж осідає на півблок
		boolean low = lowBelow(level, pos);
		if (!level.isClientSide && state.getValue(LOW) != low)
			level.setBlock(pos, state.setValue(LOW, low), 2);
	}

	@Override
	public BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
		if (dir == Direction.DOWN)
			return supported(level, pos) ? state.setValue(LOW, lowBelow(level, pos)) : Blocks.AIR.defaultBlockState();
		return super.updateShape(state, dir, other, level, pos, otherPos);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		int i = state.getValue(FACING).get2DDataValue();
		return state.getValue(LOW) ? lowShapes[i] : shapes[i];
	}
}
