package net.mcreator.mythologyolenchik.home;

import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.List;

/**
 * Віник. Тримаєш праву кнопку, наведену на пил чи павутиння, — і метеш (анімація як у щітки археолога).
 * За SWEEP_TICKS змітає пил 3×3 довкола й павутиння, на яке дивишся. Пил прибрати можна ЛИШЕ віником.
 */
public class BroomItem extends Item {
	private static final int SWEEP_TICKS = 20;
	private static final double REACH = 5.0D;

	public BroomItem() {
		super(new Item.Properties().durability(64));
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Player player = context.getPlayer();
		// присівши, клацнути по стіні — приставити віник
		if (player != null && player.isShiftKeyDown() && context.getClickedFace().getAxis().isHorizontal()) {
			Level level = context.getLevel();
			BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
			net.minecraft.world.level.block.state.BlockState lean = LeaningBroomBlock.leaningAt(level, pos, context.getClickedFace().getOpposite());
			if (lean == null)
				return InteractionResult.FAIL;
			if (!level.isClientSide()) {
				level.setBlock(pos, LeaningBroomBlock.withWear(lean, context.getItemInHand()), 3);
				level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 0.7f, 1.2f);
				if (!player.getAbilities().instabuild)
					context.getItemInHand().shrink(1);
			}
			return InteractionResult.sidedSuccess(level.isClientSide());
		}
		if (player != null && findTarget(player) != null) {
			player.startUsingItem(context.getHand());
			return InteractionResult.CONSUME;
		}
		return InteractionResult.PASS;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.BRUSH;
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 200;
	}

	/** Що саме метемо: пил / павутиння, на яке дивимося, або пил, що лежить на блоці, на який дивимося. */
	@Nullable
	private static BlockPos findTarget(LivingEntity user) {
		// OUTLINE, а не COLLIDER: у пилу й павутиння немає колізії, але є контур
		Vec3 eye = user.getEyePosition();
		Vec3 end = eye.add(user.getViewVector(1.0F).scale(REACH));
		HitResult hit = user.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, user));
		if (!(hit instanceof BlockHitResult bhr) || hit.getType() != HitResult.Type.BLOCK)
			return null;
		BlockPos pos = bhr.getBlockPos();
		if (isSweepable(user.level().getBlockState(pos)))
			return pos;
		if (isSweepable(user.level().getBlockState(pos.above())))
			return pos.above();
		return null;
	}

	private static boolean isSweepable(BlockState state) {
		return state.is(HouseDecay.dust()) || state.is(Blocks.COBWEB);
	}

	@Override
	public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
		BlockPos target = findTarget(user);
		if (target == null) {
			user.releaseUsingItem();
			return;
		}
		int used = getUseDuration(stack) - remaining;
		BlockState state = level.getBlockState(target);
		if (used % 5 == 0) {
			// шурх-шурх: хмарка пилу при кожному помаху
			if (level.isClientSide()) {
				for (int i = 0; i < 4; i++)
					level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), target.getX() + level.random.nextDouble(), target.getY() + 0.1,
							target.getZ() + level.random.nextDouble(), (level.random.nextDouble() - 0.5) * 0.1, 0.05, (level.random.nextDouble() - 0.5) * 0.1);
			} else {
				level.playSound(null, target, SoundEvents.BRUSH_GENERIC, SoundSource.PLAYERS, 0.8f, 0.9f + level.random.nextFloat() * 0.2f);
			}
		}
		if (used > 0 && used % SWEEP_TICKS == 0 && level instanceof ServerLevel server) {
			int swept = sweep(server, target);
			if (swept > 0 && user instanceof Player player)
				stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(p.getUsedItemHand()));
		}
	}

	/** Змітає пил 3×3 довкола цілі (на тому ж рівні) і павутиння в самій цілі. */
	private static int sweep(ServerLevel level, BlockPos target) {
		int swept = 0;
		if (level.getBlockState(target).is(Blocks.COBWEB)) {
			level.destroyBlock(target, false);
			if (level.random.nextBoolean())
				level.addFreshEntity(new ItemEntity(level, target.getX() + 0.5, target.getY() + 0.3, target.getZ() + 0.5, new ItemStack(Items.STRING)));
			swept++;
		}
		for (BlockPos p : BlockPos.betweenClosed(target.offset(-1, 0, -1), target.offset(1, 0, 1))) {
			BlockState s = level.getBlockState(p);
			if (s.is(HouseDecay.dust())) {
				level.removeBlock(p, false);
				level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.1, p.getZ() + 0.5, 6, 0.3, 0.05, 0.3, 0.02);
				swept++;
			}
		}
		if (swept > 0)
			level.playSound(null, target, SoundEvents.BRUSH_SAND_COMPLETED, SoundSource.PLAYERS, 0.7f, 1.2f);
		return swept;
	}

	@Override
	public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
		tooltip.add(Component.literal("§7Затисніть ПКМ на пилу чи павутинні, щоб підмести"));
		tooltip.add(Component.literal("§7Присядьте й клацніть по стіні, щоб приставити віник"));
	}
}
