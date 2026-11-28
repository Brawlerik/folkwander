package net.mcreator.mythologyolenchik.settlement;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Блоки для цвинтарних історій: домовина, що відчиняється, брудні сліди, похилений хрест, розбитий надгробок. */
public final class GraveBlocks {
	private GraveBlocks() {
	}

	/** Домовина 1×2. Узголів'я (HEAD) — у бік FACING. ПКМ піднімає або кладе віко; історії можуть перехопити. */
	public static final class Coffin extends HorizontalDirectionalBlock {
		public static final EnumProperty<BedPart> PART = BlockStateProperties.BED_PART;
		public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
		private static final VoxelShape CLOSED = Block.box(1.5, 0, 0, 14.5, 12, 16);
		private static final VoxelShape CLOSED_X = Block.box(0, 0, 1.5, 16, 12, 14.5);
		private static final VoxelShape OPENED = Block.box(1.5, 0, 0, 14.5, 9, 16);
		private static final VoxelShape OPENED_X = Block.box(0, 0, 1.5, 16, 9, 14.5);

		public Coffin() {
			super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2F, 3F).sound(SoundType.WOOD).noOcclusion());
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, BedPart.FOOT).setValue(OPEN, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(FACING, PART, OPEN);
		}

		@Override
		public VoxelShape getShape(BlockState st, BlockGetter l, BlockPos p, CollisionContext c) {
			boolean x = st.getValue(FACING).getAxis() == Direction.Axis.X;
			return st.getValue(OPEN) ? (x ? OPENED_X : OPENED) : (x ? CLOSED_X : CLOSED);
		}

		public static Direction toOther(BlockState st) {
			return st.getValue(PART) == BedPart.FOOT ? st.getValue(FACING) : st.getValue(FACING).getOpposite();
		}

		public static BlockPos head(BlockState st, BlockPos p) {
			return st.getValue(PART) == BedPart.HEAD ? p : p.relative(st.getValue(FACING));
		}

		@Override
		@Nullable
		public BlockState getStateForPlacement(BlockPlaceContext ctx) {
			Direction d = ctx.getHorizontalDirection();
			BlockPos head = ctx.getClickedPos().relative(d);
			return ctx.getLevel().getBlockState(head).canBeReplaced(ctx) && ctx.getLevel().getWorldBorder().isWithinBounds(head)
					? defaultBlockState().setValue(FACING, d) : null;
		}

		@Override
		public void setPlacedBy(Level l, BlockPos p, BlockState st, @Nullable LivingEntity who, ItemStack stack) {
			if (!l.isClientSide)
				l.setBlock(p.relative(st.getValue(FACING)), st.setValue(PART, BedPart.HEAD), 3);
		}

		/** Поставити домовину кодом (узголів'я в head, ногами в бік від facing). */
		public static void place(Level l, BlockPos head, Direction facing, boolean open) {
			BlockState st = GraveContent.coffin.defaultBlockState().setValue(FACING, facing).setValue(OPEN, open);
			l.setBlock(head, st.setValue(PART, BedPart.HEAD), 2);
			l.setBlock(head.relative(facing.getOpposite()), st.setValue(PART, BedPart.FOOT), 2);
		}

		public static void setOpen(Level l, BlockPos p, boolean open) {
			BlockState st = l.getBlockState(p);
			if (!(st.getBlock() instanceof Coffin))
				return;
			BlockPos other = p.relative(toOther(st));
			l.setBlock(p, st.setValue(OPEN, open), 3);
			BlockState o = l.getBlockState(other);
			if (o.getBlock() instanceof Coffin)
				l.setBlock(other, o.setValue(OPEN, open), 3);
			l.playSound(null, p, open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.9F, 0.55F);
		}

		@Override
		public BlockState updateShape(BlockState st, Direction dir, BlockState other, LevelAccessor l, BlockPos p, BlockPos op) {
			if (dir == toOther(st))
				return other.is(this) && other.getValue(PART) != st.getValue(PART) ? st.setValue(OPEN, other.getValue(OPEN)) : Blocks.AIR.defaultBlockState();
			return super.updateShape(st, dir, other, l, p, op);
		}

		@Override
		public InteractionResult use(BlockState st, Level l, BlockPos p, Player player, InteractionHand hand, BlockHitResult hit) {
			if (l.isClientSide)
				return InteractionResult.SUCCESS;
			BlockPos head = head(st, p);
			if (player instanceof ServerPlayer sp && (Upyr.coffin(sp, head, st.getValue(OPEN)) || ViyStory.coffin(sp, head, st.getValue(OPEN))))
				return InteractionResult.CONSUME;
			setOpen(l, p, !st.getValue(OPEN));
			return InteractionResult.CONSUME;
		}

		@Override
		public boolean isPathfindable(BlockState st, BlockGetter l, BlockPos p, net.minecraft.world.level.pathfinder.PathComputationType t) {
			return false;
		}
	}

	/** Брудні сліди босих ніг — тонкий шар, як килимок; лежать уздовж FACING (носками туди). */
	public static final class Tracks extends HorizontalDirectionalBlock {
		private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 0.5, 16);

		public Tracks() {
			super(BlockBehaviour.Properties.of().mapColor(MapColor.DIRT).strength(0.1F).sound(SoundType.MUD).noCollission().noOcclusion());
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(FACING);
		}

		@Override
		public VoxelShape getShape(BlockState st, BlockGetter l, BlockPos p, CollisionContext c) {
			return SHAPE;
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext ctx) {
			return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
		}

		@Override
		public boolean canSurvive(BlockState st, LevelReader l, BlockPos p) {
			return l.getBlockState(p.below()).isFaceSturdy(l, p.below(), Direction.UP);
		}

		@Override
		public BlockState updateShape(BlockState st, Direction dir, BlockState other, LevelAccessor l, BlockPos p, BlockPos op) {
			return dir == Direction.DOWN && !canSurvive(st, l, p) ? Blocks.AIR.defaultBlockState() : st;
		}
	}

	/** Простий декоративний блок із напрямком і власною формою (похилений хрест, розбитий надгробок). */
	public static class Shaped extends HorizontalDirectionalBlock {
		private final VoxelShape shape;

		public Shaped(BlockBehaviour.Properties props, VoxelShape shape) {
			super(props.noOcclusion());
			this.shape = shape;
			registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(FACING);
		}

		@Override
		public VoxelShape getShape(BlockState st, BlockGetter l, BlockPos p, CollisionContext c) {
			return shape;
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext ctx) {
			return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
		}
	}
}
