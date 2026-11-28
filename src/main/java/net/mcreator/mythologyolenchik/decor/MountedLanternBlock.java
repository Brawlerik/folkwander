package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

final class MountedLanternBlock extends DecorBlock {
	private static final EnumProperty<AttachFace> MOUNT = EnumProperty.create("mount", AttachFace.class);
	private static final VoxelShape HANGING = Block.box(4.5, 1, 4.5, 11.5, 16, 11.5);
	/** Кронштейн до стіни: модель wall_lantern (5,1,4)-(11,15,16) для півночі, повернута для інших боків. */
	private static final VoxelShape[] WALL_SHAPES = new VoxelShape[4];
	static {
		for (Direction d : Direction.Plane.HORIZONTAL)
			WALL_SHAPES[d.get2DDataValue()] = DecorBlock.rotate(new double[] {5, 1, 4, 11, 15, 16}, d);
	}

	static BlockState wall(Direction facing) {
		return CityDecorBlocks.LAMP_HEAD.defaultBlockState().setValue(MOUNT, AttachFace.WALL).setValue(FACING, facing);
	}

	MountedLanternBlock(Properties properties) {
		super(properties, 0, 0, new double[][] {{4.5, 0, 4.5, 11.5, 13, 11.5}});
		registerDefaultState(defaultBlockState().setValue(MOUNT, AttachFace.FLOOR));
	}

	@Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(MOUNT);
	}

	@Override public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction face = context.getClickedFace();
		return super.getStateForPlacement(context)
				.setValue(MOUNT, face == Direction.DOWN ? AttachFace.CEILING : face == Direction.UP ? AttachFace.FLOOR : AttachFace.WALL)
				.setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
	}

	@Override public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(MOUNT)) {
			case WALL -> WALL_SHAPES[state.getValue(FACING).get2DDataValue()];
			case CEILING -> HANGING;
			case FLOOR -> super.getShape(state, world, pos, context);
		};
	}
}
