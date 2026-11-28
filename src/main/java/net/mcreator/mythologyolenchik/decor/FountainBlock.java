package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Настінний фонтанчик (ТЗ IV.53). Із носика безперервно цебенить вода, у чаші видно рівень (0..4). Відро забирає
 * три рівні, пляшка — один; порожня чаша поволі натікає знову (випадковий тик). Безмежної води нема.
 */
public class FountainBlock extends DecorBlock {
	public static final IntegerProperty WATER = IntegerProperty.create("water", 0, 4);

	public FountainBlock(BlockBehaviour.Properties props, double[][] boxes) {
		super(props, 0, 0, boxes);
		registerDefaultState(defaultBlockState().setValue(WATER, 4));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
		super.createBlockStateDefinition(b);
		b.add(WATER);
	}

	@Override
	public boolean isRandomlyTicking(BlockState st) {
		return st.getValue(WATER) < 4;
	}

	@Override
	public void randomTick(BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
		level.setBlock(pos, st.setValue(WATER, st.getValue(WATER) + 1), 3);
	}

	@Override
	public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
		ItemStack held = p.getItemInHand(hand);
		int w = st.getValue(WATER);
		boolean bucket = held.is(Items.BUCKET) || held.is(WoodenBucket.EMPTY), bottle = held.is(Items.GLASS_BOTTLE);
		if (!bucket && !bottle && !held.isEmpty())
			return InteractionResult.PASS;
		int need = bucket ? 3 : 1;
		if (w < need) {
			if (!level.isClientSide)
				p.displayClientMessage(Component.literal(w == 0 ? "§7Чаша порожня — зачекай, поки натече." : "§7Води в чаші замало на відро — зачекай трохи."), true);
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		if (!level.isClientSide) {
			if (held.isEmpty()) {
				// напитись із долонь
				p.getFoodData().eat(0, 0.2F);
				level.playSound(null, pos, SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, .6F, 1.1F);
			} else {
				ItemStack full = bucket ? new ItemStack(held.is(Items.BUCKET) ? Items.WATER_BUCKET : WoodenBucket.WATER)
						: PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
				if (!p.getAbilities().instabuild)
					held.shrink(1);
				if (!p.getInventory().add(full))
					p.drop(full, false);
				level.playSound(null, pos, bucket ? SoundEvents.BUCKET_FILL : SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
			}
			level.setBlock(pos, st.setValue(WATER, w - need), 3);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void animateTick(BlockState st, Level level, BlockPos pos, RandomSource r) {
		Direction f = st.getValue(FACING);
		// носик: у north-моделі x 8, y 10, z 11 (стіна на півдні). Поворот як у blockstate.
		double ox = 8 / 16.0 - .5, oz = 11 / 16.0 - .5;
		double rx, rz;
		switch (f) {
			case EAST -> { rx = -oz; rz = ox; }
			case SOUTH -> { rx = -ox; rz = -oz; }
			case WEST -> { rx = oz; rz = -ox; }
			default -> { rx = ox; rz = oz; }
		}
		double x = pos.getX() + .5 + rx, z = pos.getZ() + .5 + rz;
		level.addParticle(ParticleTypes.FALLING_WATER, x + r.nextGaussian() * .02, pos.getY() + 9.6 / 16, z + r.nextGaussian() * .02, 0, 0, 0);
		int w = st.getValue(WATER);
		if (w > 0 && r.nextInt(3) == 0)
			level.addParticle(ParticleTypes.SPLASH, x, pos.getY() + (2 + w) / 16.0, z, 0, .02, 0);
		if (r.nextInt(16) == 0)
			level.playLocalSound(x, pos.getY() + .4, z, w > 0 ? SoundEvents.WEATHER_RAIN : SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS, .12F, 1.6F, false);
	}
}
