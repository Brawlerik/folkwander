package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/** Скриня — розписна скриня для посагу, справжнє сховище на 27 місць. */
public class SkryniaBlock extends HorizontalDirectionalBlock implements EntityBlock {
	private static final VoxelShape NS = Block.box(1, 0, 3, 15, 11, 13), EW = Block.box(3, 0, 1, 13, 11, 15);

	public SkryniaBlock(BlockBehaviour.Properties props) {
		super(props);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NS : EW;
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SkryniaBlockEntity(pos, state);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof SkryniaBlockEntity be) {
			player.openMenu(be);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
		if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof SkryniaBlockEntity be) {
			Containers.dropContents(level, pos, be);
			level.updateNeighbourForOutputSignal(pos, this);
		}
		super.onRemove(state, level, pos, next, moving);
	}

	@Override
	public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
		return s.setValue(FACING, r.rotate(s.getValue(FACING)));
	}

	@Override
	public BlockState mirror(BlockState s, net.minecraft.world.level.block.Mirror m) {
		return s.rotate(m.getRotation(s.getValue(FACING)));
	}
	@Override
	public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState st, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
		if (type != DecorBlocks.SKRYNIA_ENTITY)
			return null;
		return level.isClientSide ? (l, p, s, be) -> SkryniaBlockEntity.clientTick(l, p, s, (SkryniaBlockEntity) be) : (l, p, s, be) -> SkryniaBlockEntity.serverTick(l, p, s, (SkryniaBlockEntity) be);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState st, net.minecraft.world.entity.LivingEntity who, net.minecraft.world.item.ItemStack stack) {
		super.setPlacedBy(level, pos, st, who, stack);
		if (level.getBlockEntity(pos) instanceof SkryniaBlockEntity be)
			be.placed();
	}
	@Override
	public boolean triggerEvent(BlockState st, Level level, BlockPos pos, int id, int param) {
		super.triggerEvent(st, level, pos, id, param);
		BlockEntity be = level.getBlockEntity(pos);
		return be != null && be.triggerEvent(id, param);
	}
}
