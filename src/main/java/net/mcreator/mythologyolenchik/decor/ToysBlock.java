package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Дерев'яні іграшки (ТЗ IV.44): коник на колесах, дзиґа, глиняна пташка-свищик, лялька-мотанка. ПКМ — іграшка оживає
 * на мить (коник котиться й кланяється, дзиґа крутиться, пташка свистить і киває, мотанка гойдається). Shift + порожня
 * рука — вибрати іншу іграшку.
 */
public class ToysBlock extends DecorBlock {
	public static final IntegerProperty KIND = IntegerProperty.create("kind", 0, 3), FRAME = IntegerProperty.create("frame", 0, 3);

	public ToysBlock(BlockBehaviour.Properties props) {
		super(props, 0, 0, new double[][] {{3, 0, 3, 13, 11, 13}});
		registerDefaultState(defaultBlockState().setValue(KIND, 0).setValue(FRAME, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		super.createBlockStateDefinition(b);
		b.add(KIND, FRAME);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		BlockPos p = ctx.getClickedPos();
		return super.getStateForPlacement(ctx).setValue(KIND, Math.floorMod(p.getX() * 7 + p.getZ() * 13 + p.getY(), 4));
	}

	@Override
	public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
		if (!p.getItemInHand(hand).isEmpty())
			return InteractionResult.PASS;
		if (!level.isClientSide) {
			if (p.isShiftKeyDown()) {
				level.setBlock(pos, st.setValue(KIND, (st.getValue(KIND) + 1) % 4).setValue(FRAME, 0), 3);
				level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, .6F, 1.4F);
			} else if (st.getValue(FRAME) == 0) {
				level.setBlock(pos, st.setValue(FRAME, 1), 3);
				level.scheduleTick(pos, this, 3);
				var r = level.random;
				switch (st.getValue(KIND)) {
					case 0 -> level.playSound(null, pos, SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.BLOCKS, .7F, .7F + r.nextFloat() * .2F);
					case 1 -> level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, .25F, 1.8F);
					case 2 -> level.playSound(null, pos, SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.BLOCKS, .8F, 1.6F + r.nextFloat() * .3F);
					default -> level.playSound(null, pos, SoundEvents.WOOL_STEP, SoundSource.BLOCKS, .6F, 1.2F);
				}
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	/** Кадри 1 → 2 → 3 → спокій; дзиґа крутиться довше (кілька обертів). */
	@Override
	public void tick(BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
		int f = st.getValue(FRAME);
		if (f == 0)
			return;
		int next = f == 3 ? (st.getValue(KIND) == 1 && r.nextInt(4) != 0 ? 1 : 0) : f + 1;
		level.setBlock(pos, st.setValue(FRAME, next), 3);
		if (next != 0)
			level.scheduleTick(pos, this, st.getValue(KIND) == 1 ? 2 : 3);
	}
}
