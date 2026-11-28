package net.mcreator.mythologyolenchik.home;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Мишача нірка в полі — як нора в хаті, тільки в землі: невеличкий горбик вигорнутої землі з темною аркою-входом
 * (FACING — куди дивиться вхід), розсипана земля перед ним, без порожнин під ним. MICE — скільки мишей
 * зараз усередині: вилазить лише та, що там є, і повертається туди ж — нескінченного спавну нема. Удень виходять рідко й
 * ненадовго, увечері й уночі — частіше. Порожня нірка зрідка знову заселяється.
 */
public class MouseBurrowBlock extends net.minecraft.world.level.block.HorizontalDirectionalBlock {
	public static final IntegerProperty MICE = IntegerProperty.create("mice", 0, 3);
	private static final VoxelShape[] SHAPES = {Block.box(3, 0, 1, 13, 5, 11), Block.box(5, 0, 3, 15, 5, 13), Block.box(3, 0, 5, 13, 5, 15), Block.box(1, 0, 3, 11, 5, 13)};

	public MouseBurrowBlock() {
		super(BlockBehaviour.Properties.of().sound(SoundType.ROOTED_DIRT).strength(0.3F).noCollission().noOcclusion().noLootTable().randomTicks().pushReaction(PushReaction.DESTROY)
				.replaceable());
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MICE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		b.add(FACING, MICE);
	}

	@Override
	public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
		return SHAPES[state.getValue(FACING).get2DDataValue()];
	}

	static boolean soil(BlockState s) {
		return s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.PODZOL) || s.is(Blocks.ROOTED_DIRT) || s.is(BlockTags.DIRT);
	}

	@Override
	public boolean canSurvive(BlockState state, LevelReader world, BlockPos pos) {
		BlockState b = world.getBlockState(pos.below());
		return soil(b) && b.isFaceSturdy(world, pos.below(), Direction.UP);
	}

	@Override
	public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
		return d == Direction.DOWN && !canSurvive(s, l, p) ? Blocks.AIR.defaultBlockState() : s;
	}

	/** Миша зайшла додому. */
	static void enter(Level l, BlockPos p, BlockState s) {
		l.setBlock(p, s.setValue(MICE, Math.min(3, s.getValue(MICE) + 1)), 2);
	}

	@Override
	public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int n = state.getValue(MICE);
		if (n == 0) {
			// покинута нірка: зрідка знову заселяється
			if (random.nextInt(160) == 0)
				level.setBlock(pos, state.setValue(MICE, 1), 2);
			return;
		}
		if (level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 48, false) == null || level.getNearestPlayer(pos.getX(), pos.getY(), pos.getZ(), 3, false) != null)
			return;
		long t = level.getDayTime() % 24000;
		boolean night = t > 11800 && t < 23400;
		if (random.nextFloat() > (night ? 0.55F : 0.12F))
			return;
		AABB a = new AABB(pos).inflate(7);
		if (!level.getEntitiesOfClass(Cat.class, a).isEmpty() || !level.getEntitiesOfClass(Fox.class, a).isEmpty())
			return;
		if (level.getEntitiesOfClass(MouseEntity.class, new AABB(pos).inflate(20), m -> pos.equals(m.hole())).size() >= 3)
			return;
		spawnFrom(level, pos, state);
	}

	/** Миша вилазить (обережно визирає). */
	static void spawnFrom(ServerLevel level, BlockPos pos, BlockState state) {
		MouseEntity m = HomeContent.mouse.create(level);
		if (m == null)
			return;
		Direction f = state.getValue(FACING);
		m.moveTo(pos.getX() + 0.5 + f.getStepX() * 0.3, pos.getY(), pos.getZ() + 0.5 + f.getStepZ() * 0.3, f.toYRot(), 0);
		m.setYHeadRot(f.toYRot());
		m.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.SPAWNER, null, null);
		level.setBlock(pos, state.setValue(MICE, Math.max(0, state.getValue(MICE) - 1)), 2);
		m.setHole(pos);
		m.emerge();
		level.addFreshEntity(m);
		level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(pos.below())), pos.getX() + 0.5, pos.getY() + 0.05, pos.getZ() + 0.5, 3, 0.1, 0.02, 0.1, 0.02);
	}
}
