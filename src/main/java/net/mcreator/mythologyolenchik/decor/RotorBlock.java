package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.BlockPos;

/**
 * Блок із рухомою частиною: крила вітряка (kind 0, обертаються) або журавель над криницею (kind 1, гойдається). Нерухома частина —
 * звичайна модель (rotor=false), рухома — модель стану rotor=true, яку малює рендерер блок-сутності.
 */
public class RotorBlock extends DecorBlock implements EntityBlock {
	public static final BooleanProperty ROTOR = BooleanProperty.create("rotor");
	public final int kind;

	public RotorBlock(BlockBehaviour.Properties props, int kind, double[][] boxes) {
		super(props, 0, 0, boxes);
		this.kind = kind;
		registerDefaultState(defaultBlockState().setValue(ROTOR, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(ROTOR);
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new RotorBlockEntity(pos, state);
	}
}
