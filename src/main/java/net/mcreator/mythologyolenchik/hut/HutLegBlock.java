package net.mcreator.mythologyolenchik.hut;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;

/**
 * Невидима «тверда» частина ноги: коли хата стоїть на ногах як будівля, ноги — сутність, а крізь сутність можна пройти.
 * Тож уздовж ніг ставимо ці блоки — невидимі, незламні, без дропу. Хата прибирає їх, коли рушає.
 */
public class HutLegBlock extends Block {
	public HutLegBlock() {
		super(BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK).isViewBlocking((s, l, p) -> false)
				.isSuffocating((s, l, p) -> false));
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	public boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
		return true;
	}

	@Override
	public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
		return 1.0F;
	}
}
