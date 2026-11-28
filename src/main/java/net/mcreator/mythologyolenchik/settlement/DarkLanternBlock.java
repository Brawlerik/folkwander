package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Погашений ліхтар: удень і поки в хаті сплять. Запалити — порожньою рукою, кресалом чи свічкою. */
public class DarkLanternBlock extends LanternBlock {
	public DarkLanternBlock() {
		super(BlockBehaviour.Properties.copy(Blocks.LANTERN).lightLevel(s -> 0));
	}

	/** Ліхтар ↔ погашений, зі збереженням того, як висить. */
	public static BlockState swap(BlockState st, boolean lit) {
		BlockState to = (lit ? Blocks.LANTERN : SettlementContent.darkLantern).defaultBlockState();
		return to.setValue(HANGING, st.getValue(HANGING)).setValue(WATERLOGGED, st.getValue(WATERLOGGED));
	}

	@Override
	public InteractionResult use(BlockState st, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
		ItemStack it = p.getItemInHand(hand);
		if (!it.isEmpty() && !it.is(Items.FLINT_AND_STEEL) && !it.is(Items.TORCH))
			return InteractionResult.PASS;
		if (!l.isClientSide) {
			l.setBlockAndUpdate(pos, swap(st, true));
			l.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
		}
		return InteractionResult.sidedSuccess(l.isClientSide);
	}

	@Override
	public ItemStack getCloneItemStack(BlockGetter l, BlockPos pos, BlockState st) {
		return new ItemStack(Items.LANTERN);
	}
}
