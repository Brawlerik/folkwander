package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Вулик-дуплянка (ТЗ V.2). Бджоли вилітають лише вдень і без дощу; що більше квітів довкола (до 7 блоків), то швидше
 * набирається мед (HONEY 0..3, видно стільники в бортяному вічку). Дорогою бджоли запилюють посіви поруч.
 * Брати мед — пляшкою (мед) чи ножицями (стільники) — з рівня 1 і вище; без диму від багаття під дуплянкою бджоли
 * жалять. Порожню дуплянку, яку змайстрував господар (BEES=false), згодом заселяє рій — якщо довкола досить квітів.
 */
public class HiveBlock extends DecorBlock {
	public static final IntegerProperty HONEY = IntegerProperty.create("honey", 0, 3);
	public static final BooleanProperty BEES = BooleanProperty.create("bees");

	public HiveBlock(BlockBehaviour.Properties props, int flags, double seatY, double[][] boxes) {
		super(props.randomTicks(), flags, seatY, boxes);
		registerDefaultState(defaultBlockState().setValue(HONEY, 1).setValue(BEES, true));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(HONEY, BEES);
	}

	/** Поставлена гравцем — порожня, без роя. */
	@Override
	public BlockState getStateForPlacement(BlockPlaceContext ctx) {
		return super.getStateForPlacement(ctx).setValue(HONEY, 0).setValue(BEES, false);
	}

	static boolean flying(Level level, BlockPos pos) {
		return level.isDay() && !level.isRainingAt(pos.above());
	}

	/** Квіти й майже дозрілі посіви довкола. */
	static int flowers(Level level, BlockPos pos) {
		int n = 0;
		for (BlockPos q : BlockPos.betweenClosed(pos.offset(-7, -2, -7), pos.offset(7, 3, 7))) {
			BlockState s = level.getBlockState(q);
			if (s.is(BlockTags.FLOWERS))
				n++;
			else if (s.getBlock() instanceof CropBlock c && c.getAge(s) >= c.getMaxAge() - 2)
				n++;
		}
		return n;
	}

	/** Дим від запаленого багаття під дуплянкою (до 5 блоків униз) заспокоює бджіл. */
	public static boolean smoked(Level level, BlockPos pos) {
		for (int i = 1; i <= 5; i++) {
			BlockState s = level.getBlockState(pos.below(i));
			if (CampfireBlock.isLitCampfire(s))
				return true;
			if (i > 1 && !s.isAir() && !s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS))
				break;
		}
		return CampfireBlock.isSmokeyPos(level, pos);
	}

	@Override
	public void randomTick(BlockState st, ServerLevel level, BlockPos pos, RandomSource r) {
		if (!flying(level, pos))
			return;
		int fl = flowers(level, pos);
		if (!st.getValue(BEES)) {
			// рій шукає житло
			if (fl >= 4 && r.nextInt(30) == 0) {
				level.setBlock(pos, st.setValue(BEES, true), 3);
				level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + .5, pos.getY() + .8, pos.getZ() + .5, 25, .8, .6, .8, .05);
				level.playSound(null, pos, SoundEvents.BEEHIVE_ENTER, SoundSource.BLOCKS, 1, .9F);
			}
			return;
		}
		int h = st.getValue(HONEY);
		// без квітів мед ледь іде; 12+ квітів — найшвидше
		if (h < 3 && r.nextInt(14) < 1 + Math.min(12, fl) && r.nextInt(3) == 0)
			level.setBlock(pos, st.setValue(HONEY, h + 1), 3);
		// запилення: якась рослина поруч підростає
		if (fl > 0 && r.nextInt(3) == 0) {
			BlockPos q = pos.offset(r.nextInt(13) - 6, r.nextInt(4) - 2, r.nextInt(13) - 6);
			BlockState s = level.getBlockState(q);
			if (s.getBlock() instanceof CropBlock c && !c.isMaxAge(s) || s.getBlock() instanceof BonemealableBlock && s.is(BlockTags.SAPLINGS))
				s.randomTick(level, q, r);
		}
	}

	@Override
	public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
		ItemStack held = p.getItemInHand(hand);
		boolean shears = held.is(Items.SHEARS), bottle = held.is(Items.GLASS_BOTTLE);
		if (!shears && !bottle) {
			if (held.isEmpty() && !level.isClientSide)
				p.displayClientMessage(Component.literal(!st.getValue(BEES) ? "§7Дуплянка порожня — рій заселиться, якщо довкола досить квітів."
						: st.getValue(HONEY) == 0 ? "§7Бджоли ще тільки носять нектар."
								: "§7Стільники: " + "▮".repeat(st.getValue(HONEY)) + (smoked(level, pos) ? "  §8(дим — бджоли спокійні)" : "")), true);
			return held.isEmpty() ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
		}
		int h = st.getValue(HONEY);
		if (h == 0) {
			if (!level.isClientSide)
				p.displayClientMessage(Component.literal("§7Меду ще нема."), true);
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		if (!level.isClientSide) {
			ItemStack out = shears ? new ItemStack(Items.HONEYCOMB, h == 3 ? 3 : 1) : new ItemStack(Items.HONEY_BOTTLE);
			if (bottle && !p.getAbilities().instabuild)
				held.shrink(1);
			else if (shears)
				held.hurtAndBreak(1, p, e -> e.broadcastBreakEvent(hand));
			if (!p.addItem(out))
				p.drop(out, false);
			level.playSound(null, pos, shears ? SoundEvents.BEEHIVE_SHEAR : SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 1F);
			level.setBlock(pos, st.setValue(HONEY, shears ? 0 : h - 1), 3);
			if (st.getValue(BEES) && !smoked(level, pos) && !p.getAbilities().instabuild) {
				// бджоли жалять — коротко, не смертельно
				p.hurt(level.damageSources().sting(null), 2);
				p.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
				level.playSound(null, pos, SoundEvents.BEE_STING, SoundSource.HOSTILE, 1, 1);
				((ServerLevel) level).sendParticles(ParticleTypes.ANGRY_VILLAGER, p.getX(), p.getEyeY(), p.getZ(), 3, .3, .2, .3, 0);
				p.displayClientMessage(Component.literal("§cБджоли жалять! §7Розклади багаття під дуплянкою — дим їх заспокоїть."), true);
			}
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	@Override
	public void animateTick(BlockState st, Level level, BlockPos pos, RandomSource r) {
		int h = st.getValue(HONEY);
		Direction f = st.getValue(FACING);
		// льоток спереду моделі (north-модель: z 2.5, y 5)
		Direction front = f.getOpposite();
		double lx = pos.getX() + .5 + front.getStepX() * .36, lz = pos.getZ() + .5 + front.getStepZ() * .36, ly = pos.getY() + 5 / 16.0;
		if (h == 3 && r.nextInt(6) == 0)
			level.addParticle(ParticleTypes.FALLING_HONEY, lx + r.nextGaussian() * .05, ly - .05, lz + r.nextGaussian() * .05, 0, 0, 0);
		if (!st.getValue(BEES))
			return;
		if (flying(level, pos)) {
			// бджоли вилітають з льотка й повертаються
			if (r.nextInt(3) == 0) {
				double vx = (front.getStepX() * .6 + r.nextGaussian() * .5) * .06, vz = (front.getStepZ() * .6 + r.nextGaussian() * .5) * .06, vy = (r.nextDouble() - .3) * .03;
				if (r.nextBoolean())
					level.addParticle(ParticleTypes.WAX_OFF, lx, ly, lz, vx, vy, vz);
				else
					level.addParticle(ParticleTypes.WAX_ON, lx + vx * 20, ly + vy * 20, lz + vz * 20, -vx, -vy, -vz);
			}
			if (r.nextInt(6) == 0)
				level.playLocalSound(lx, ly, lz, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, .5F, 1F, false);
		} else if (r.nextInt(30) == 0)
			level.playLocalSound(lx, ly, lz, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, .25F, .8F, false);
	}
}
