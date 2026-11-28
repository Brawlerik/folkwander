package net.mcreator.mythologyolenchik.hut;

import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/**
 * Серце хатинки на курячих ніжках — дошка в центрі підлоги. Поки серце на місці, хата — звичайна будівля.
 * KIND — який це вид хати (від нього розмір шаблону, ноги, поведінка).
 */
public class HutHeartBlock extends HorizontalDirectionalBlock implements EntityBlock {
	public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
	public static final EnumProperty<HutKind> KIND = EnumProperty.create("kind", HutKind.class);

	public HutHeartBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(2.0F, 1200.0F).sound(SoundType.WOOD));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(KIND, HutKind.MEDIUM));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, KIND);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	/** Поставити хату цілком: серце в heart, двері дивляться в facing. */
	public static boolean build(ServerLevel level, BlockPos heart, Direction facing, HutKind kind, String template) {
		return level.getStructureManager().get(new ResourceLocation("mythology_olenchik", template)).map(t -> {
			BlockPos origin = HutEntity.worldPos(heart, facing, kind.minX(), 0, kind.minZ());
			t.placeInWorld(level, origin, origin, new StructurePlaceSettings().setRotation(HutEntity.rotationFor(facing)), level.random, Block.UPDATE_CLIENTS);
			return true;
		}).orElse(false);
	}

	@Nullable
	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new HutHeartBlockEntity(pos, state);
	}

	@Nullable
	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
		if (level.isClientSide || type != HutContent.heartEntity)
			return null;
		return (BlockEntityTicker<T>) (BlockEntityTicker<HutHeartBlockEntity>) HutHeartBlockEntity::serverTick;
	}
}
