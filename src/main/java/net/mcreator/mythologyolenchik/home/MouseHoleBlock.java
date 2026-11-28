package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.util.RandomSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.entity.DomovykEntity;

/**
 * Мишача нора: прогризена дірка внизу дерев'яної стіни (сам блок стоїть у повітрі перед стіною,
 * FACING — куди нора дивиться, стіна позаду). З неї вилазять миші.
 * Зламати нору не можна — її закладають блоком того ж матеріалу, що й стіна (клацнути ним по норі),
 * або її замазує задобрений Домовик. Зламати стіну теж можна — нора зникне. Але в хаті без задобреного
 * Домовика миші згодом прогризуть нову (HouseDecay).
 */
public class MouseHoleBlock extends HorizontalDirectionalBlock {
	private static final VoxelShape NORTH = Block.box(3, 0, 13, 13, 7, 16);
	private static final VoxelShape SOUTH = Block.box(3, 0, 0, 13, 7, 3);
	private static final VoxelShape WEST = Block.box(13, 0, 3, 16, 7, 13);
	private static final VoxelShape EAST = Block.box(0, 0, 3, 3, 7, 13);
	/** Найбільше мишей довкола однієї нори. */
	public static final int MAX_MICE = 2;

	public MouseHoleBlock() {
		super(BlockBehaviour.Properties.of().sound(SoundType.WOOD).strength(-1.0F, 3600000.0F).noCollission().noOcclusion().noLootTable().randomTicks().pushReaction(PushReaction.DESTROY));
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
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

	/** Дерев'яна суцільна стіна: дошки або колоди. */
	public static boolean isWoodenWall(BlockGetter world, BlockPos pos) {
		BlockState s = world.getBlockState(pos);
		boolean clay = s.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.MAZANKA) || s.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.MAZANKA_BLUE)
				|| s.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.SAMAN) || s.is(net.mcreator.mythologyolenchik.decor.DecorBlocks.PAINTED_WALL);
		return (s.is(BlockTags.PLANKS) || s.is(BlockTags.LOGS) || clay) && s.isCollisionShapeFullBlock(world, pos);
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
		return isWoodenWall(world, pos.relative(state.getValue(FACING).getOpposite()));
	}

	/** Закласти нору: клацнути по ній блоком такого ж матеріалу, як стіна позаду. */
	@Override
	public InteractionResult use(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		ItemStack stack = player.getItemInHand(hand);
		Block wall = world.getBlockState(pos.relative(state.getValue(FACING).getOpposite())).getBlock();
		if (!(stack.getItem() instanceof BlockItem bi) || bi.getBlock() != wall) {
			if (!stack.isEmpty() && stack.getItem() instanceof BlockItem && world.isClientSide())
				player.displayClientMessage(Component.literal("§7Цю нору треба закласти тим самим, з чого стіна: " + wall.getName().getString()), true);
			return stack.getItem() instanceof BlockItem ? InteractionResult.sidedSuccess(world.isClientSide()) : InteractionResult.PASS;
		}
		if (!world.isClientSide()) {
			if (!player.getAbilities().instabuild)
				stack.shrink(1);
			world.removeBlock(pos, false);
			world.playSound(null, pos, wall.defaultBlockState().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0f, 0.9f);
			if (world instanceof ServerLevel server)
				server.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5, 5, 0.2, 0.1, 0.2, 0.01);
			player.displayClientMessage(Component.literal("§7Ти заклав мишачу нору."), true);
		}
		return InteractionResult.sidedSuccess(world.isClientSide());
	}

	@Override
	public void neighborChanged(BlockState state, Level world, BlockPos pos, Block block, BlockPos fromPos, boolean moving) {
		if (!canSurvive(state, world, pos))
			world.destroyBlock(pos, false);
	}

	/** Час від часу з нори вилазить миша — якщо в хаті немає задобреного Домовика. */
	@Override
	public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		if (random.nextFloat() > 0.6F || level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 48, false) == null)
			return;
		if (isGuarded(level, pos))
			return;
		if (level.getEntitiesOfClass(MouseEntity.class, new AABB(pos).inflate(16)).size() >= MAX_MICE)
			return;
		MouseEntity mouse = HomeContent.mouse.create(level);
		if (mouse == null)
			return;
		Direction f = state.getValue(FACING);
		mouse.moveTo(pos.getX() + 0.5 + f.getStepX() * 0.2, pos.getY(), pos.getZ() + 0.5 + f.getStepZ() * 0.2, f.toYRot(), 0);
		mouse.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.SPAWNER, null, null);
		mouse.setHole(pos);
		mouse.emerge();
		level.addFreshEntity(mouse);
	}

	/** Задобрений Домовик не пускає мишей у свою хату. */
	public static boolean isGuarded(ServerLevel level, BlockPos pos) {
		// кіт біля нори — миші не вилазять
		if (!level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cat.class, new AABB(pos).inflate(3)).isEmpty())
			return true;
		return !level.getEntitiesOfClass(DomovykEntity.class, new AABB(pos).inflate(24), d -> d.getQuestStage() == DomovykEntity.STAGE_APPEASED && d.isInsideHome(pos)).isEmpty();
	}

	@Override
	public void animateTick(BlockState state, Level world, BlockPos pos, RandomSource random) {
		if (random.nextInt(12) == 0) {
			Direction f = state.getValue(FACING);
			world.addParticle(ParticleTypes.ASH, pos.getX() + 0.5 + f.getStepX() * 0.3, pos.getY() + 0.15, pos.getZ() + 0.5 + f.getStepZ() * 0.3, 0, 0, 0);
		}
	}
}
