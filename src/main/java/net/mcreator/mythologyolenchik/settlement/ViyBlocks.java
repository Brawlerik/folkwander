package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Блоки історії Вія: письмовий стіл сотника, поворотне дзеркало катакомби, ворот залізної заслони. */
public final class ViyBlocks {
	private ViyBlocks() {
	}

	/** Письмовий стіл: у маєтку Вія історія перехоплює ПКМ; деінде — просто папери. */
	public static final class Desk extends GraveBlocks.Shaped {
		public Desk() {
			super(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BROWN).strength(2F, 3F).sound(SoundType.WOOD), Block.box(0, 0, 0, 16, 15, 16));
		}

		@Override
		public InteractionResult use(BlockState st, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
			if (!l.isClientSide)
				pl.displayClientMessage(Component.literal("На столі — реєстри податків, рахунки за сіно і чернетка листа до полкової канцелярії."), true);
			return InteractionResult.sidedSuccess(l.isClientSide);
		}
	}

	/**
	 * Дзеркало на поворотній підставці, поставлене навскіс. Промінь, що летить у бік FACING-а, повертає за годинниковою
	 * стрілкою, а той, що летить у бік FACING.getClockWise()-а з протилежного боку, — проти. ПКМ — повернути на чверть.
	 */
	public static final class Mirror extends HorizontalDirectionalBlock {
		private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

		public Mirror() {
			super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2F, 6F).sound(SoundType.GLASS).noOcclusion());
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
			return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
		}

		@Override
		public InteractionResult use(BlockState st, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
			if (!l.isClientSide) {
				l.setBlock(p, st.setValue(FACING, st.getValue(FACING).getClockWise()), 3);
				l.playSound(null, p, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .35F, 1.6F);
				if (pl instanceof ServerPlayer sp)
					ViyStory.mirrorTurned(sp, p);
			}
			return InteractionResult.sidedSuccess(l.isClientSide);
		}

		/** Куди піде промінь, що летить у напрямку travel; null — дзеркало стоїть до нього спиною чи ребром. */
		public static Direction reflect(BlockState st, Direction travel) {
			Direction f = st.getValue(FACING), cw = f.getClockWise();
			if (travel == f.getOpposite())
				return cw;
			if (travel == cw.getOpposite())
				return f;
			return null;
		}
	}

	/** Ворот залізної заслони: барабан, з якого злетів ланцюг. REPAIRED — ланцюг навитий наново. */
	public static final class Winch extends GraveBlocks.Shaped {
		public static final BooleanProperty REPAIRED = BooleanProperty.create("repaired");

		public Winch() {
			super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3F, 6F).sound(SoundType.METAL), Block.box(1, 0, 3, 15, 14, 13));
			registerDefaultState(defaultBlockState().setValue(REPAIRED, false));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(FACING, REPAIRED);
		}

		@Override
		public InteractionResult use(BlockState st, Level l, BlockPos p, Player pl, InteractionHand hand, BlockHitResult hit) {
			if (!l.isClientSide && pl instanceof ServerPlayer sp && !ViyStory.winch(sp, p, st, hand))
				pl.displayClientMessage(Component.literal(st.getValue(REPAIRED) ? "Ворот заслони. Без потреби його краще не крутити."
						: "Ворот заслони: ланцюг злетів із барабана й десь подівся."), true);
			return InteractionResult.sidedSuccess(l.isClientSide);
		}
	}

	static boolean repaired(BlockState st) {
		return st.getBlock() instanceof Winch && st.getValue(Winch.REPAIRED);
	}

	static BooleanProperty open() { return BlockStateProperties.OPEN; }
}
