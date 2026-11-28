package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DeepGateDoorBlock extends Block {
	static final int WIDTH = 9, HEIGHT = 8;
	public static final IntegerProperty PANEL = IntegerProperty.create("panel", 0, WIDTH * HEIGHT - 1);
	private static final VoxelShape LEAF = Block.box(0,0,5,16,16,11);

	DeepGateDoorBlock(Properties properties) {
		super(properties);
		registerDefaultState(stateDefinition.any().setValue(PANEL, 0));
	}

	static BlockState panel(Block door, int x, int bottomRow) {
		return door.defaultBlockState().setValue(PANEL, bottomRow * WIDTH + x + WIDTH / 2);
	}

	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(PANEL);
	}

	@Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return LEAF;
	}

	@Override public InteractionResult use(BlockState state, Level level, BlockPos at, Player player, InteractionHand hand, BlockHitResult hit) {
		if (player instanceof ServerPlayer server)
			DeepGate.openDoor(server, at, hand);
		return InteractionResult.sidedSuccess(level.isClientSide);
	}
}

