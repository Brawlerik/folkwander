package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.RandomSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SeatEntity;

/** Хатнє начиння й декор: повертається передом до гравця, форма з коробок моделі; за прапорцями — сидіння, дим, вогник. */
public class DecorBlock extends HorizontalDirectionalBlock {
	public static final int SEAT = 1, SMOKE = 2, FLAME = 4;
	protected final VoxelShape[] shapes = new VoxelShape[4];
	protected final int flags;
	protected final double seatY;

	/** Висота сидіння (для лави), або -1, коли це не сидіння. */
	public double seatHeight() {
		return (flags & SEAT) == 0 ? -1 : seatY;
	}

	/** boxes — у пікселях для FACING=north (перед — на півночі). */
	public DecorBlock(BlockBehaviour.Properties props, int flags, double seatY, double[][] boxes) {
		super(props);
		this.flags = flags;
		this.seatY = seatY;
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
		for (Direction d : Direction.Plane.HORIZONTAL) {
			VoxelShape s = Shapes.empty();
			for (double[] b : boxes)
				s = Shapes.or(s, rotate(b, d));
			shapes[d.get2DDataValue()] = s.isEmpty() ? Shapes.block() : s.optimize();
		}
	}

	/** Поворот коробки з північної орієнтації (як y-поворот у blockstate). */
	static VoxelShape rotate(double[] b, Direction d) {
		double x0 = b[0], z0 = b[2], x1 = b[3], z1 = b[5];
		double[] r = switch (d) {
			case EAST -> new double[]{16 - z1, x0, 16 - z0, x1};
			case SOUTH -> new double[]{16 - x1, 16 - z1, 16 - x0, 16 - z0};
			case WEST -> new double[]{z0, 16 - x1, z1, 16 - x0};
			default -> new double[]{x0, z0, x1, z1};
		};
		return Block.box(clamp(r[0]), clamp(b[1]), clamp(r[1]), clamp(r[2]), clamp(b[4]), clamp(r[3]));
	}

	private static double clamp(double v) {
		return Math.max(0, Math.min(16, v));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return shapes[state.getValue(FACING).get2DDataValue()];
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		InteractionResult r = DecorUse.use(this, state, level, pos, player, hand, hit);
		if (r != InteractionResult.PASS)
			return r;
		if ((flags & SEAT) == 0 || player.isPassenger() || player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty())
			return InteractionResult.PASS;
		if (!level.isClientSide) {
			if (!level.getEntitiesOfClass(SeatEntity.class, new net.minecraft.world.phys.AABB(pos)).isEmpty())
				return InteractionResult.CONSUME;
			SeatEntity seat = SeatEntity.at(level, pos.getX() + 0.5, pos.getY() + seatY, pos.getZ() + 0.5);
			level.addFreshEntity(seat);
			player.startRiding(seat);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
		if ((flags & SMOKE) != 0 && r.nextInt(3) == 0)
			level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 0.8, pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.04, 0);
		if ((flags & FLAME) != 0 && r.nextInt(4) == 0)
			level.addParticle(r.nextBoolean() ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME, pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 0.65,
					pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.01, 0);
	}

	@Override
	public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
		return s.setValue(FACING, r.rotate(s.getValue(FACING)));
	}

	@Override
	public BlockState mirror(BlockState s, net.minecraft.world.level.block.Mirror m) {
		return s.rotate(m.getRotation(s.getValue(FACING)));
	}
}
