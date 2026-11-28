package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * Ящик для харчів на ринку: дев'ять гнізд (3×3), лише їжа й городина. Що поклав, те й лежить у ящику справжньою
 * моделлю, у своєму гнізді: одне яблуко — одне гніздо з яблуком, повний стос — купка. ПКМ із їжею в руці — докласти,
 * порожньою рукою (чи присівши) — відкрити.
 */
public class FoodCrateBlock extends BaseEntityBlock {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	/** Що в ящику на ринку від початку (ставить місто): 0 — порожній (поставив гравець), 1 яблука, 2 морква, 3 буряк і картопля, 4 усячина. */
	public static final net.minecraft.world.level.block.state.properties.IntegerProperty GOODS = net.minecraft.world.level.block.state.properties.IntegerProperty.create("goods", 0, 4);
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 9, 15);

	public FoodCrateBlock(BlockBehaviour.Properties p) {
		super(p);
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(GOODS, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, GOODS);
	}

	@Nullable
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	public BlockState rotate(BlockState s, Rotation r) {
		return s.setValue(FACING, r.rotate(s.getValue(FACING)));
	}

	@Override
	public BlockState mirror(BlockState s, Mirror m) {
		return s.rotate(m.getRotation(s.getValue(FACING)));
	}

	@Override
	public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return SHAPE;
	}

	@Override
	public RenderShape getRenderShape(BlockState s) {
		return RenderShape.MODEL;
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new FoodCrateBlockEntity(pos, state);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!(level.getBlockEntity(pos) instanceof FoodCrateBlockEntity crate))
			return InteractionResult.PASS;
		if (level.isClientSide)
			return InteractionResult.SUCCESS;
		ItemStack held = player.getItemInHand(hand);
		if (!held.isEmpty() && FoodCrateBlockEntity.food(held) && !player.isShiftKeyDown()) {
			ItemStack rest = crate.insert(held.copy());
			if (rest.getCount() != held.getCount()) {
				player.setItemInHand(hand, rest);
				level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM, net.minecraft.sounds.SoundSource.BLOCKS, 0.6F, 1.1F);
				return InteractionResult.CONSUME;
			}
		}
		player.openMenu(crate);
		return InteractionResult.CONSUME;
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
		if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof FoodCrateBlockEntity crate) {
			Containers.dropContents(level, pos, crate);
			level.updateNeighbourForOutputSignal(pos, this);
		}
		super.onRemove(state, level, pos, next, moved);
	}

	@Override
	public boolean hasAnalogOutputSignal(BlockState s) {
		return true;
	}

	@Override
	public int getAnalogOutputSignal(BlockState s, Level l, BlockPos p) {
		return net.minecraft.world.inventory.AbstractContainerMenu.getRedstoneSignalFromBlockEntity(l.getBlockEntity(p));
	}
}
