package net.mcreator.mythologyolenchik.hut;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

/** Драбина, що спускається з ґанку хати на ногах. Висить у повітрі, зламати не можна — хата сама її забирає. */
public class HutLadderBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape[] SHAPES = {Block.box(0, 0, 0, 16, 16, 3), Block.box(13, 0, 0, 16, 16, 16), Block.box(0, 0, 13, 16, 16, 16), Block.box(0, 0, 0, 3, 16, 16)};

	public HutLadderBlock() {
		super(BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).sound(SoundType.LADDER).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		// як у звичайної драбини: дощечка біля «стіни» за спиною (FACING — від стіни)
		return switch (state.getValue(FACING)) {
			case SOUTH -> SHAPES[0];
			case WEST -> SHAPES[1];
			case NORTH -> SHAPES[2];
			default -> SHAPES[3];
		};
	}

	@Override
	public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity) {
		return true;
	}
}
