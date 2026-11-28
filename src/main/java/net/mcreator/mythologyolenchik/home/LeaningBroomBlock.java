package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import java.util.List;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/**
 * Віник, приставлений до стіни (присядь і клацни віником по стіні). FACING — від стіни в кімнату.
 * Клацнути порожньою рукою — забрати. Знос віника (WEAR) зберігається в блоці, тож поставити й забрати — не «полагодити».
 * Клацнути порожньою рукою — забрати. Задобрений Домовик бере його, щоб помести, і ставить назад.
 */
public class LeaningBroomBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape NORTH = Block.box(4.5, 0, 5, 11.5, 16, 16);
	private static final VoxelShape SOUTH = Block.box(4.5, 0, 0, 11.5, 16, 11);
	private static final VoxelShape WEST = Block.box(5, 0, 4.5, 16, 16, 11.5);
	private static final VoxelShape EAST = Block.box(0, 0, 4.5, 11, 16, 11.5);

	/** Скільки віник уже зношений (як пошкодження предмета). */
	public static final IntegerProperty WEAR = IntegerProperty.create("wear", 0, 63);

	public LeaningBroomBlock() {
		super(BlockBehaviour.Properties.of().sound(SoundType.WOOD).strength(0.2F).noCollission().noOcclusion().pushReaction(PushReaction.DESTROY));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(WEAR, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING, WEAR);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		return switch (state.getValue(FACING)) {
			case SOUTH -> SOUTH;
			case WEST -> WEST;
			case EAST -> EAST;
			default -> NORTH;
		};
	}

	/** Стан віника, приставленого до стіни з боку wallSide від pos (або null, якщо там не стане). */
	@Nullable
	public static BlockState leaningAt(LevelReader level, BlockPos pos, Direction wallSide) {
		BlockState s = HomeContent.leaningBroom.defaultBlockState().setValue(FACING, wallSide.getOpposite());
		return level.getBlockState(pos).isAir() && s.canSurvive(level, pos) ? s : null;
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
		Direction wall = state.getValue(FACING).getOpposite();
		BlockPos w = pos.relative(wall);
		return world.getBlockState(w).isFaceSturdy(world, w, wall.getOpposite()) && world.getBlockState(pos.below()).isFaceSturdy(world, pos.below(), Direction.UP);
	}

	@Override
	public void neighborChanged(BlockState state, Level world, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
		if (!canSurvive(state, world, pos))
			world.destroyBlock(pos, true);
	}

	@Override
	public InteractionResult use(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!player.getItemInHand(hand).isEmpty())
			return InteractionResult.PASS;
		if (!world.isClientSide()) {
			world.removeBlock(pos, false);
			player.setItemInHand(hand, stackOf(state));
			world.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.5f, 1.0f);
		}
		return InteractionResult.sidedSuccess(world.isClientSide());
	}

	/** Віник-предмет з тим самим зносом, що й у блоці. */
	public static ItemStack stackOf(BlockState state) {
		ItemStack st = new ItemStack(HomeContent.broom);
		st.setDamageValue(state.getValue(WEAR));
		return st;
	}

	public static BlockState withWear(BlockState state, ItemStack stack) {
		return state.setValue(WEAR, Math.max(0, Math.min(63, stack.getDamageValue())));
	}

	@Override
	public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
		return List.of(stackOf(state));
	}

	@Override
	public ItemStack getCloneItemStack(BlockGetter world, BlockPos pos, BlockState state) {
		return new ItemStack(HomeContent.broom);
	}
}
