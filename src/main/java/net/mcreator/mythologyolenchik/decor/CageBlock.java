package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Клітка (ТЗ IV.25): рівно блок, сусідні клітки зливаються в одну (між ними нема ґрат). Усередині можна тримати папугу,
 * зайця чи мишу: підведи тварину на поводі й клацни поводом по клітці. Shift + порожня рука — відчинити й випустити.
 * Стінки — справжні: всередині тварина ходить, але не вибереться.
 */
public class CageBlock extends Block {
	public static final BooleanProperty NORTH = BlockStateProperties.NORTH, EAST = BlockStateProperties.EAST, SOUTH = BlockStateProperties.SOUTH,
			WEST = BlockStateProperties.WEST;
	private static final VoxelShape FLOOR = Block.box(0, 0, 0, 16, 1, 16), ROOF = Block.box(0, 15, 0, 16, 16, 16);
	private static final VoxelShape[] SIDE = {Block.box(0, 0, 0, 16, 16, .75), Block.box(15.25, 0, 0, 16, 16, 16), Block.box(0, 0, 15.25, 16, 16, 16), Block.box(0, 0, 0, .75, 16, 16)};

	public CageBlock(BlockBehaviour.Properties props) {
		super(props.noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
		registerDefaultState(stateDefinition.any().setValue(NORTH, false).setValue(EAST, false).setValue(SOUTH, false).setValue(WEST, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(NORTH, EAST, SOUTH, WEST);
	}

	static BooleanProperty prop(Direction d) {
		return switch (d) {
			case EAST -> EAST;
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			default -> NORTH;
		};
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockState s = defaultBlockState();
		for (Direction d : Direction.Plane.HORIZONTAL)
			s = s.setValue(prop(d), ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d)).is(this));
		return s;
	}

	@Override
	public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor level, BlockPos pos, BlockPos np) {
		return d.getAxis().isHorizontal() ? s.setValue(prop(d), n.is(this)) : s;
	}

	@Override
	public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		return Shapes.block();
	}

	@Override
	public VoxelShape getCollisionShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
		VoxelShape v = Shapes.or(FLOOR, ROOF);
		int i = 0;
		for (Direction d : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST})
			if (!s.getValue(prop(d)))
				v = Shapes.or(v, SIDE[i++]);
			else
				i++;
		return v;
	}

	static boolean caged(net.minecraft.world.entity.Entity e) {
		return e instanceof Parrot || e instanceof Rabbit || e instanceof net.mcreator.mythologyolenchik.home.MouseEntity;
	}

	@Override
	public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
		var held = p.getItemInHand(hand);
		AABB in = new AABB(pos).deflate(.05);
		if (held.is(Items.LEAD)) {
			var led = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(10), m -> m.getLeashHolder() == p && caged(m));
			if (led.isEmpty()) {
				if (!level.isClientSide)
					p.displayClientMessage(Component.literal("§7Підведи на поводі папугу, зайця чи мишу."), true);
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
			if (!level.getEntitiesOfClass(Mob.class, in).isEmpty()) {
				if (!level.isClientSide)
					p.displayClientMessage(Component.literal("§7Клітка вже зайнята."), true);
				return InteractionResult.sidedSuccess(level.isClientSide);
			}
			if (!level.isClientSide) {
				Mob m = led.get(0);
				m.dropLeash(true, !p.getAbilities().instabuild);
				m.moveTo(pos.getX() + .5, pos.getY() + 1 / 16.0, pos.getZ() + .5, m.getYRot(), 0);
				m.getNavigation().stop();
				m.setPersistenceRequired();
				level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .8F, 1.3F);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		if (held.isEmpty() && p.isShiftKeyDown()) {
			var inside = level.getEntitiesOfClass(Mob.class, in, CageBlock::caged);
			if (inside.isEmpty())
				return InteractionResult.PASS;
			if (!level.isClientSide) {
				// дверцята — з боку гравця
				Direction d = Direction.getNearest(p.getX() - (pos.getX() + .5), 0, p.getZ() - (pos.getZ() + .5));
				BlockPos out = pos.relative(d);
				if (!level.getBlockState(out).getCollisionShape(level, out).isEmpty())
					out = pos.above();
				Mob m = inside.get(0);
				m.moveTo(out.getX() + .5, out.getY(), out.getZ() + .5, d.toYRot(), 0);
				level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, .6F, 1.4F);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		return InteractionResult.PASS;
	}
}
