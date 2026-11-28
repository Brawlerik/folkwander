package net.mcreator.mythologyolenchik.mortar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = MortarContent.MOD, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MortarContent {
    public static final String MOD = "mythology_olenchik";
    public static final ResourceLocation ID = new ResourceLocation(MOD, "mushroom_mortar");
    static final ResourceLocation HANDHELD = new ResourceLocation(MOD, "handheld_mortar");
    public static Block BLOCK;
    static Block ANCHOR;
    static BlockEntityType<MortarEntity> ENTITY;

    private MortarContent() {}

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(ForgeRegistries.Keys.BLOCKS, registry -> {
            registry.register(ID, BLOCK = new MortarBlock(false));
            registry.register(HANDHELD, ANCHOR = new MortarBlock(true));
        });
        event.register(ForgeRegistries.Keys.BLOCK_ENTITY_TYPES, registry ->
                registry.register(ID, ENTITY = BlockEntityType.Builder.of(MortarEntity::new, BLOCK, ANCHOR).build(null)));
    }

    private static final class MortarBlock extends BaseEntityBlock implements SimpleWaterloggedBlock {
        private static final VoxelShape SHAPE = Block.box(4.2, 0, 4.2, 11.8, 4.3, 11.8);
        private final boolean portable;

        MortarBlock(boolean portable) {
            super(portable ? Properties.of().noCollission().noOcclusion().replaceable().noLootTable().strength(-1)
                    : Properties.of().strength(.8F).sound(SoundType.DECORATED_POT).noOcclusion());
            this.portable = portable;
            registerDefaultState(stateDefinition.any().setValue(BlockStateProperties.WATERLOGGED, false)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(BlockStateProperties.WATERLOGGED, BlockStateProperties.HORIZONTAL_FACING);
        }

        @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
            return defaultBlockState().setValue(BlockStateProperties.WATERLOGGED,
                    context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER)
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
        }

        @Override public BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
            return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }

        @Override public BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
            return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
        }

        @Override public FluidState getFluidState(BlockState state) {
            return state.getValue(BlockStateProperties.WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
        }

        @Override
        public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos other) {
            if (state.getValue(BlockStateProperties.WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
            return super.updateShape(state, direction, neighbor, level, pos, other);
        }

        @Override public RenderShape getRenderShape(BlockState state) {
            return portable ? RenderShape.INVISIBLE : RenderShape.ENTITYBLOCK_ANIMATED;
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return portable ? Shapes.empty() : SHAPE;
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new MortarEntity(pos, state);
        }

        @Override
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
            if (!portable || level.isClientSide) return null;
            return createTickerHelper(type, ENTITY, (world, pos, block, anchor) -> anchor.checkAnchor());
        }
    }
}
