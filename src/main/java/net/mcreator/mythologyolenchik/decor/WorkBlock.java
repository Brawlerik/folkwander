package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

/**
 * Хатнє начиння, яке щось робить: ступа товче зерно, макітра тре мак, горщики варять борщ, глечик квасить молоко,
 * прядка пряде, кросна тчуть, колиска гойдається... Стан STAGE (0..7) — що всередині й кадр «анімації»
 * (кожна стадія — своя модель). Поведінку описує {@link DecorUse}.
 */
public class WorkBlock extends DecorBlock {
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 7);

	public WorkBlock(BlockBehaviour.Properties props, int flags, double seatY, double[][] boxes) {
		super(props, flags, seatY, boxes);
		registerDefaultState(defaultBlockState().setValue(STAGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(STAGE);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return super.use(state, level, pos, player, hand, hit);
	}

	@Override
	public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
		DecorUse.tick(this, state, level, pos, r);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
		if (!state.is(next.getBlock()) && !level.isClientSide)
			DecorUse.dropContents(this, state, level, pos);
		super.onRemove(state, level, pos, next, moving);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
		super.animateTick(state, level, pos, r);
		DecorUse.animate(this, state, level, pos, r);
	}

	@Override
	public void fallOn(Level level, BlockState state, BlockPos pos, Entity e, float dist) {
		if ("stih".equals(DecorUse.id(this)))
			e.causeFallDamage(dist, 0.2F, level.damageSources().fall());
		else
			super.fallOn(level, state, pos, e, dist);
	}
}
