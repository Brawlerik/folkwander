package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import net.mcreator.mythologyolenchik.decor.DecorBlock;

/**
 * Верх комина: димар із ковпаком (мазаний — над українською піччю, цегляний — над кузнею й у горах). Коли в хаті
 * топлять піч (LIT), з-під ковпака валить дим — уранці й увечері густий, узимку ще густіший; вночі ледь курить.
 */
public class ChimneyBlock extends DecorBlock {
	public static final BooleanProperty LIT = BlockStateProperties.LIT;

	public ChimneyBlock(BlockBehaviour.Properties props) {
		super(props, 0, 0, new double[][] {{2, 0, 2, 14, 7, 14}, {1, 10, 1, 15, 13, 15}, {2, 7, 2, 4, 10, 4}, {12, 7, 2, 14, 10, 4}, {2, 7, 12, 4, 10, 14}, {12, 7, 12, 14, 10, 14}});
		registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(LIT);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
		if (!state.getValue(LIT))
			return;
		long t = level.getDayTime() % 24000L;
		int h = (int) ((t / 1000 + 6) % 24);
		boolean thick = h >= 5 && h < 9 || h >= 16 && h < 21 || level.getBiome(pos).value().coldEnoughToSnow(pos);
		int puffs = thick ? 2 : r.nextInt(3) == 0 ? 1 : 0;
		for (int i = 0; i < puffs; i++) {
			// дим виходить між стовпчиками під ковпаком і тягнеться вгору
			double a = r.nextDouble() * Math.PI * 2;
			double x = pos.getX() + 0.5 + Math.cos(a) * 0.3, z = pos.getZ() + 0.5 + Math.sin(a) * 0.3;
			level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, x, pos.getY() + 0.55, z, Math.cos(a) * 0.01, 0.05 + r.nextDouble() * 0.03, Math.sin(a) * 0.01);
		}
		if (r.nextInt(5) == 0)
			level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.3 + r.nextDouble() * 0.4, pos.getY() + 0.5, pos.getZ() + 0.3 + r.nextDouble() * 0.4, 0, 0.02, 0);
	}
}
