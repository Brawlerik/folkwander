package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.home.WallDecorBlock;

/** Настінний декор: ікона (молитва), сито (просіює), роги (медовуха), щит, рибальська сітка (ловить рибу), в'ялена риба. */
public class DecorWallBlock extends WallDecorBlock {
	public DecorWallBlock(BlockBehaviour.Properties props, double x0, double y0, double x1, double y1) {
		super(props, x0, y0, x1, y1);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		return DecorUse.use(this, state, level, pos, player, hand, hit);
	}

	@Override
	public boolean isRandomlyTicking(BlockState state) {
		return false; // настінна сітка — прикраса; ловить рибу «rybalska_merezha» у воді
	}

	@Override
	public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource r) {
		DecorUse.randomTick(this, state, level, pos, r);
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource r) {
		DecorUse.animate(this, state, level, pos, r);
	}
}
