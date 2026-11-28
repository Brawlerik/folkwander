package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Кілька речей в одному блоці, як свічки (ТЗ IV.28, IV.30): банки (до 4, кожну можна наповнити водою, медом чи зіллям —
 * пляшкою; порожньою пляшкою — набрати назад) і сувої тканини (до 4, з тих самих полотен, що й ярмаркове «Полотно»).
 * Ще одна така сама річ у руці по блоку — додає до гурту; Shift + порожня рука — забрати одну.
 */
public final class Clusters {
	private Clusters() {}

	public static final IntegerProperty COUNT = IntegerProperty.create("count", 1, 4);
	public static BlockEntityType<Jars> JARS;

	/** Центри банок (пікселі north-моделі) для 1..4 банок. */
	public static final float[][][] JAR_AT = {{{8, 8}}, {{5, 8}, {11, 8}}, {{4.5F, 5}, {11.5F, 5}, {8, 11}}, {{4.5F, 4.5F}, {11.5F, 4.5F}, {4.5F, 11.5F}, {11.5F, 11.5F}}};

	/** Точка клацання в пікселях north-моделі (x, z). */
	static float[] local(BlockState st, BlockPos pos, Vec3 hit) {
		Direction f = st.getValue(DecorBlock.FACING), along = f.getClockWise();
		double dx = hit.x - pos.getX() - .5, dz = hit.z - pos.getZ() - .5;
		double a = dx * along.getStepX() + dz * along.getStepZ();
		double d = dx * f.getStepX() + dz * f.getStepZ();
		return new float[] {(float) (8 + a * 16), (float) (8 - d * 16)};
	}

	/** Блок-гурт: COUNT 1..4, нова річ тієї ж породи додається. */
	public static class Cluster extends DecorBlock {
		final double[][][] boxes;
		final VoxelShape[][] byCount = new VoxelShape[4][4];

		public Cluster(BlockBehaviour.Properties props, double[][][] boxes) {
			super(props, 0, 0, boxes[3]);
			this.boxes = boxes;
			registerDefaultState(defaultBlockState().setValue(COUNT, 3));
			for (int n = 0; n < 4; n++)
				for (Direction d : Direction.Plane.HORIZONTAL) {
					VoxelShape s = net.minecraft.world.phys.shapes.Shapes.empty();
					for (double[] b : boxes[n])
						s = net.minecraft.world.phys.shapes.Shapes.or(s, rotate(b, d));
					byCount[n][d.get2DDataValue()] = s.optimize();
				}
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			super.createBlockStateDefinition(b);
			b.add(COUNT);
		}

		@Override
		public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return byCount[s.getValue(COUNT) - 1][s.getValue(FACING).get2DDataValue()];
		}

		@Override
		public BlockState getStateForPlacement(BlockPlaceContext ctx) {
			BlockState old = ctx.getLevel().getBlockState(ctx.getClickedPos());
			if (old.is(this))
				return old.setValue(COUNT, Math.min(4, old.getValue(COUNT) + 1));
			return super.getStateForPlacement(ctx).setValue(COUNT, 1);
		}

		@Override
		public boolean canBeReplaced(BlockState s, BlockPlaceContext ctx) {
			return !ctx.isSecondaryUseActive() && ctx.getItemInHand().is(asItem()) && s.getValue(COUNT) < 4 || super.canBeReplaced(s, ctx);
		}

		@Override
		public java.util.List<ItemStack> getDrops(BlockState s, net.minecraft.world.level.storage.loot.LootParams.Builder b) {
			return java.util.List.of(new ItemStack(this, s.getValue(COUNT)));
		}

		/** Shift + порожня рука — забрати одну річ із гурту. */
		InteractionResult takeOne(BlockState st, Level level, BlockPos pos, Player p) {
			if (!level.isClientSide) {
				int n = st.getValue(COUNT);
				if (n <= 1)
					level.destroyBlock(pos, false);
				else
					level.setBlock(pos, st.setValue(COUNT, n - 1), 3);
				ItemStack it = new ItemStack(this);
				if (!p.getInventory().add(it))
					p.drop(it, false);
				level.playSound(null, pos, getSoundType(st).getBreakSound(), SoundSource.BLOCKS, .8F, 1.1F);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}

		@Override
		public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
			if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty())
				return takeOne(st, level, pos, p);
			return InteractionResult.PASS;
		}
	}

	// ================================================================== банки
	public static boolean fillable(ItemStack s) {
		return s.is(Items.POTION) || s.is(Items.HONEY_BOTTLE);
	}

	public static final class Jars extends Holds.Hold {
		public Jars(BlockPos pos, BlockState st) {
			super(JARS, pos, st, 4);
		}

		public int count() {
			return getBlockState().getValue(COUNT);
		}

		@Override
		void populate() {
			var r = level.random;
			for (int i = 0; i < count(); i++)
				switch (r.nextInt(5)) {
					case 0 -> items[i] = new ItemStack(Items.HONEY_BOTTLE);
					case 1 -> items[i] = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER);
					case 2 -> items[i] = PotionUtils.setPotion(new ItemStack(Items.POTION), r.nextBoolean() ? Potions.HEALING : Potions.REGENERATION);
					default -> {}
				}
		}

		int nearest(Vec3 hit, boolean full) {
			float[] at = local(getBlockState(), worldPosition, hit);
			float[][] c = JAR_AT[count() - 1];
			int best = -1;
			float bd = 1e9F;
			for (int i = 0; i < c.length; i++) {
				if (items[i].isEmpty() == full)
					continue;
				float d = (c[i][0] - at[0]) * (c[i][0] - at[0]) + (c[i][1] - at[1]) * (c[i][1] - at[1]);
				if (d < bd) {
					bd = d;
					best = i;
				}
			}
			return best;
		}

		@Override
		boolean use(Player p, ItemStack held, BlockHitResult hit) {
			boolean server = !level.isClientSide;
			if (fillable(held)) {
				int i = nearest(hit.getLocation(), false);
				if (i < 0)
					return false;
				if (server) {
					items[i] = held.copyWithCount(1);
					if (!p.getAbilities().instabuild) {
						held.shrink(1);
						give(p, new ItemStack(Items.GLASS_BOTTLE));
					}
					level.playSound(null, worldPosition, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, .8F, 1);
					sync();
				}
				return true;
			}
			if (held.is(Items.GLASS_BOTTLE)) {
				int i = nearest(hit.getLocation(), true);
				if (i < 0)
					return false;
				if (server) {
					ItemStack got = items[i];
					items[i] = ItemStack.EMPTY;
					if (!p.getAbilities().instabuild)
						held.shrink(1);
					give(p, got);
					level.playSound(null, worldPosition, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, .8F, 1);
					sync();
				}
				return true;
			}
			if (held.isEmpty()) {
				int i = nearest(hit.getLocation(), true);
				if (server)
					Holds.say(p, i < 0 ? "§7Банки порожні — налий пляшкою води, меду чи зілля." : "§7У банці: " + items[i].getHoverName().getString() + "  §8(порожня пляшка — набрати)");
				return true;
			}
			return false;
		}

		/** Банку забрали — її вміст лишається в руках у гравця. */
		void dropLast(Player p) {
			int n = count() - 1;
			if (!items[n].isEmpty()) {
				give(p, items[n]);
				items[n] = ItemStack.EMPTY;
				sync();
			}
		}
	}

	public static final class JarsBlock extends Cluster implements EntityBlock {
		public JarsBlock(BlockBehaviour.Properties props) {
			super(props, jarBoxes());
		}

		static double[][][] jarBoxes() {
			double[][][] r = new double[4][][];
			for (int n = 0; n < 4; n++) {
				r[n] = new double[n + 1][];
				for (int i = 0; i <= n; i++) {
					float[] c = JAR_AT[n][i];
					r[n][i] = new double[] {c[0] - 2.5, 0, c[1] - 2.5, c[0] + 2.5, 8, c[1] + 2.5};
				}
			}
			return r;
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Jars(pos, st);
		}

		@Override
		public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState st, BlockEntityType<T> type) {
			return Holds.ticker(level);
		}

		@Override
		public void setPlacedBy(Level level, BlockPos pos, BlockState st, LivingEntity who, ItemStack stack) {
			Holds.placed(level, pos);
		}

		@Override
		public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
			if (level.getBlockEntity(pos) instanceof Jars j) {
				if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) {
					if (!level.isClientSide)
						j.dropLast(p);
					return takeOne(st, level, pos, p);
				}
				if (j.use(p, p.getItemInHand(hand), hit))
					return InteractionResult.sidedSuccess(level.isClientSide);
			}
			return InteractionResult.PASS;
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			if (!st.is(next.getBlock()) && level.getBlockEntity(pos) instanceof Holds.Hold h)
				h.dropAll();
			super.onRemove(st, level, pos, next, moving);
		}
	}

	// ================================================================== сувої
	static final double[][] BOLT = {{0, 0, 2, 16, 4, 6}, {0, 0, 8, 16, 4, 12}, {0, 4, 3.5, 16, 8, 7.5}, {0, 4, 8.5, 16, 8, 12.5}};

	public static Cluster bolts(BlockBehaviour.Properties props) {
		double[][][] r = new double[4][][];
		for (int n = 0; n < 4; n++)
			r[n] = java.util.Arrays.copyOf(BOLT, n + 1);
		return new Cluster(props, r);
	}
}
