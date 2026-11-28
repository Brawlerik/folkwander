package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.Containers;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.BlockPos;

/** Мисник — полиця для посуду, справжнє сховище на 9 місць (миски, горщики, ложки...). */
public class MysnykBlock extends DecorWallBlock implements EntityBlock {
	public MysnykBlock(BlockBehaviour.Properties props, double x0, double y0, double x1, double y1) {
		super(props, x0, y0, x1, y1);
	}

	@Override
	public RenderShape getRenderShape(BlockState state) {
		return RenderShape.MODEL;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SkryniaBlockEntity(pos, state);
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (!level.isClientSide && level.getBlockEntity(pos) instanceof SkryniaBlockEntity be) {
			player.openMenu(be);
			level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 1.3F);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
		if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof SkryniaBlockEntity be)
			Containers.dropContents(level, pos, be);
		super.onRemove(state, level, pos, next, moving);
	}
	@Override
	public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState st, net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
		if (type != DecorBlocks.SKRYNIA_ENTITY)
			return null;
		return level.isClientSide ? (l, p, s, be) -> SkryniaBlockEntity.clientTick(l, p, s, (SkryniaBlockEntity) be) : (l, p, s, be) -> SkryniaBlockEntity.serverTick(l, p, s, (SkryniaBlockEntity) be);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState st, net.minecraft.world.entity.LivingEntity who, net.minecraft.world.item.ItemStack stack) {
		super.setPlacedBy(level, pos, st, who, stack);
		if (level.getBlockEntity(pos) instanceof SkryniaBlockEntity be)
			be.placed();
	}
	@Override
	public boolean triggerEvent(BlockState st, Level level, BlockPos pos, int id, int param) {
		super.triggerEvent(st, level, pos, id, param);
		BlockEntity be = level.getBlockEntity(pos);
		return be != null && be.triggerEvent(id, param);
	}
}
