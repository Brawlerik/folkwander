package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

/**
 * Дороговказ — стовп зі стрілками-дошками. Біля шляхів його ставить світ (стрілки вздовж дороги на обидва кінці),
 * поставлений гравцем сам показує на три найближчі села. ПКМ — назви, відстані й сторони світу в чаті.
 */
public class SignpostBlock extends Block implements EntityBlock {
	private static final VoxelShape SHAPE = Block.box(6, 0, 6, 10, 32, 10), COLLISION = Block.box(6, 0, 6, 10, 24, 10);

	public SignpostBlock() {
		super(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2F, 3F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
	}

	@Override
	public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return SHAPE;
	}

	@Override
	public VoxelShape getCollisionShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) {
		return COLLISION;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new SignpostBlockEntity(pos, state);
	}

	@Override
	public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof SignpostBlockEntity be)
			be.setArms(RoadSigns.nearest(sl, pos));
	}

	@Override
	public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		if (level.isClientSide)
			return InteractionResult.SUCCESS;
		if (level.getBlockEntity(pos) instanceof SignpostBlockEntity be) {
			if (be.arms().isEmpty())
				player.displayClientMessage(Component.literal("§7Стрілки порожні: довкола ще не знайдено жодного села."), false);
			for (SignpostBlockEntity.Arm a : be.arms())
				player.displayClientMessage(Component.literal("§6" + a.name() + " §7— " + a.distance() + " кроків, на " + RoadSigns.compass(a.yaw())), false);
		}
		return InteractionResult.CONSUME;
	}
}
