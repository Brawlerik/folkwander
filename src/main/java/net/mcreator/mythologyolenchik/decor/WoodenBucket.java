package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.registries.RegisterEvent;

/**
 * Дерев'яне відро (ТЗ IV.55): набирає воду й виливає її, як залізне; лаву не втримає — згорає в руках.
 * Підходить до журавля, криниці, корита й коромисла.
 */
public final class WoodenBucket {
	public static Item EMPTY, WATER;

	private WoodenBucket() {}

	public static void items(RegisterEvent.RegisterHelper<Item> h) {
		h.register(new net.minecraft.resources.ResourceLocation("mythology_olenchik", "derev_iane_vidro"), EMPTY = new Empty());
		h.register(new net.minecraft.resources.ResourceLocation("mythology_olenchik", "derev_iane_vidro_z_vodoiu"), WATER = new Full());
	}

	static final class Empty extends Item {
		Empty() {
			super(new Item.Properties().stacksTo(16));
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
			ItemStack held = p.getItemInHand(hand);
			BlockHitResult hit = getPlayerPOVHitResult(level, p, ClipContext.Fluid.SOURCE_ONLY);
			if (hit.getType() != HitResult.Type.BLOCK)
				return InteractionResultHolder.pass(held);
			BlockPos pos = hit.getBlockPos();
			if (!level.mayInteract(p, pos))
				return InteractionResultHolder.fail(held);
			var fluid = level.getFluidState(pos);
			if (fluid.is(FluidTags.LAVA)) {
				// дерево в лаві — згоріло
				level.playSound(null, p.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 1, 1);
				if (level instanceof ServerLevel sl)
					sl.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5, 8, .2, .2, .2, .02);
				if (!p.getAbilities().instabuild)
					held.shrink(1);
				return InteractionResultHolder.sidedSuccess(held, level.isClientSide);
			}
			BlockState st = level.getBlockState(pos);
			if (fluid.is(FluidTags.WATER) && st.getBlock() instanceof BucketPickup pick) {
				ItemStack got = pick.pickupBlock(level, pos, st);
				if (got.isEmpty())
					return InteractionResultHolder.fail(held);
				level.playSound(null, p.blockPosition(), SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 1, .85F);
				return InteractionResultHolder.sidedSuccess(ItemUtils.createFilledResult(held, p, new ItemStack(WATER)), level.isClientSide);
			}
			return InteractionResultHolder.pass(held);
		}
	}

	static final class Full extends BucketItem {
		Full() {
			super(() -> Fluids.WATER, new Item.Properties().stacksTo(1).craftRemainder(EMPTY));
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
			InteractionResultHolder<ItemStack> r = super.use(level, p, hand);
			if (r.getObject().is(net.minecraft.world.item.Items.BUCKET))
				return new InteractionResultHolder<>(r.getResult(), new ItemStack(EMPTY));
			return r;
		}
	}
}
