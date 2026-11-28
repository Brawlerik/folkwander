package net.mcreator.mythologyolenchik.decor;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Килим: один предмет у меню. ПКМ у повітря — інший узор (12), Shift+ПКМ — інший розмір (від 1×1 до 3×5), ПКМ по
 * підлозі — розстелити: довжиною від гравця вперед, шириною — посередині. Килим складається з блоків rug — кусків
 * одного полотна (кут, край, середина, смуга, кінець, одинак) з облямівкою лише по краю всього килима. Зламати будь-який
 * кусок — згортається весь килим і повертається той самий килим того самого розміру. Текстури — blockbench/rugs_gen.py.
 * Старі «Килим» і синій килим з меню прибрано (блоки лишились — щоб старі світи не втратили їх).
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class RugBlocks {
	private RugBlocks() {
	}

	public static final int PATTERNS = 12;
	/** Розміри {ширина, довжина} за площею. */
	public static final int[][] SIZES = {{1, 1}, {1, 2}, {1, 3}, {2, 2}, {1, 4}, {1, 5}, {2, 3}, {2, 4}, {3, 3}, {2, 5}, {3, 4}, {3, 5}};
	/** Кусок полотна: облямівка (у стані facing=north) — single NESW, end NEW, strip EW, corner NW, edge N, center —. */
	public static final int SINGLE = 0, END = 1, STRIP = 2, CORNER = 3, EDGE = 4, CENTER = 5;
	private static final String[] BORDERS = {"NESW", "NEW", "EW", "NW", "N", ""};

	public static Block RUG;
	public static Item RUG_ITEM;

	private static ResourceLocation id(String p) {
		return new ResourceLocation("mythology_olenchik", p);
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> h.register(id("rug"),
				RUG = new RugBlock(Properties.of().mapColor(MapColor.COLOR_RED).strength(0.3F).sound(SoundType.WOOL).ignitedByLava().noOcclusion())));
		event.register(Registries.ITEM, h -> h.register(id("rug"), RUG_ITEM = new RugItem(new Item.Properties().stacksTo(16))));
	}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public static void tabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS)
			event.accept(RUG_ITEM);
		// один килим у меню: старі килими (червоний і синій) — прибрати з усіх вкладок
		for (Item old : new Item[] {DecorBlocks.KYLYM_ITEM, DecorBlocks.KYLYM_BLUE_ITEM})
			if (old != null)
				try {
					event.getEntries().remove(new ItemStack(old));
				} catch (RuntimeException ignored) {
				}
	}

	public static ItemStack stack(int size, int pattern) {
		ItemStack st = new ItemStack(RUG_ITEM);
		CompoundTag t = st.getOrCreateTag();
		t.putInt("Size", size);
		t.putInt("Pattern", pattern);
		return st;
	}

	static int size(ItemStack st) {
		return st.hasTag() ? Math.floorMod(st.getTag().getInt("Size"), SIZES.length) : 8;
	}

	static int pattern(ItemStack st) {
		return st.hasTag() ? Math.floorMod(st.getTag().getInt("Pattern"), PATTERNS) : 0;
	}

	private static char letter(Direction d) {
		return switch (d) {
			case NORTH -> 'N';
			case EAST -> 'E';
			case SOUTH -> 'S';
			default -> 'W';
		};
	}

	/** Кусок і поворот для клітинки з облямівкою з боків sides: {part, facing}. */
	static Object[] shape(Set<Direction> sides) {
		Direction[] f = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
		for (int part = 0; part < BORDERS.length; part++)
			for (int r = 0; r < 4; r++) {
				Set<Character> got = new HashSet<>();
				for (char c : BORDERS[part].toCharArray())
					got.add(letter(f[(idx(c) + r) % 4]));
				Set<Character> want = new HashSet<>();
				for (Direction d : sides)
					want.add(letter(d));
				if (got.equals(want))
					return new Object[] {part, f[r]};
			}
		return new Object[] {CENTER, Direction.NORTH};
	}

	private static int idx(char c) {
		return "NESW".indexOf(c);
	}

	/** Клітинки килима w×l від start: довжина — у бік forward, ширина — посередині (праворуч від forward — плюс). */
	static BlockPos cell(BlockPos start, Direction forward, int w, int i, int j) {
		Direction right = forward.getClockWise();
		int off = i - (w - 1) / 2;
		return start.relative(forward, j).relative(right, off);
	}

	/** Розстелити килим (і в генерації світу): лише туди, де вільно й під низом тверда підлога. */
	public static boolean lay(LevelAccessor level, BlockPos start, Direction forward, int w, int l, int pattern, boolean check) {
		if (check)
			for (int i = 0; i < w; i++)
				for (int j = 0; j < l; j++) {
					BlockPos p = cell(start, forward, w, i, j);
					if (!level.getBlockState(p).canBeReplaced() || !level.getFluidState(p).isEmpty() || !level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP))
						return false;
				}
		Direction right = forward.getClockWise();
		for (int i = 0; i < w; i++)
			for (int j = 0; j < l; j++) {
				Set<Direction> sides = new HashSet<>();
				if (j == 0)
					sides.add(forward.getOpposite());
				if (j == l - 1)
					sides.add(forward);
				if (i == 0)
					sides.add(right.getOpposite());
				if (i == w - 1)
					sides.add(right);
				Object[] sh = shape(sides);
				level.setBlock(cell(start, forward, w, i, j), RUG.defaultBlockState().setValue(RugBlock.PATTERN, pattern).setValue(RugBlock.PART, (Integer) sh[0])
						.setValue(RugBlock.FACING, (Direction) sh[1]), 3);
			}
		return true;
	}

	public static class RugBlock extends Block {
		public static final IntegerProperty PATTERN = IntegerProperty.create("pattern", 0, PATTERNS - 1);
		public static final IntegerProperty PART = IntegerProperty.create("part", 0, 5);
		public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
		private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 1, 16);

		RugBlock(Properties p) {
			super(p);
			registerDefaultState(stateDefinition.any().setValue(PATTERN, 0).setValue(PART, SINGLE).setValue(FACING, Direction.NORTH));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			b.add(PATTERN, PART, FACING);
		}

		@Override
		public VoxelShape getShape(BlockState s, BlockGetter level, BlockPos pos, CollisionContext ctx) {
			return SHAPE;
		}

		@Override
		public boolean canSurvive(BlockState s, LevelReader level, BlockPos pos) {
			return !level.isEmptyBlock(pos.below());
		}

		@Override
		public BlockState updateShape(BlockState s, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
			return dir == Direction.DOWN && !s.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(s, dir, other, level, pos, otherPos);
		}

		/** Зламав кусок — згортається весь килим (зв'язні куски того самого узору, до 15), назад — килим того ж розміру. */
		@Override
		public void playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
			if (!level.isClientSide) {
				int pat = state.getValue(PATTERN);
				Set<BlockPos> seen = new HashSet<>();
				ArrayDeque<BlockPos> q = new ArrayDeque<>();
				q.add(pos);
				seen.add(pos);
				while (!q.isEmpty() && seen.size() < 15) {
					BlockPos p = q.poll();
					for (Direction d : Direction.Plane.HORIZONTAL) {
						BlockPos n = p.relative(d);
						BlockState ns = level.getBlockState(n);
						if (!seen.contains(n) && ns.is(this) && ns.getValue(PATTERN) == pat && seen.size() < 15) {
							seen.add(n);
							q.add(n);
						}
					}
				}
				int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
				for (BlockPos p : seen) {
					x0 = Math.min(x0, p.getX());
					x1 = Math.max(x1, p.getX());
					z0 = Math.min(z0, p.getZ());
					z1 = Math.max(z1, p.getZ());
					if (!p.equals(pos))
						level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
				}
				int a = x1 - x0 + 1, b = z1 - z0 + 1, w = Math.min(a, b), l = Math.max(a, b), size = 0;
				for (int k = 0; k < SIZES.length; k++)
					if (SIZES[k][0] == w && SIZES[k][1] == l)
						size = k;
				if (!player.getAbilities().instabuild)
					Block.popResource(level, pos, stack(size, pat));
			}
			super.playerWillDestroy(level, pos, state, player);
		}

		@Override
		public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
			return stack(0, state.getValue(PATTERN));
		}
	}

	static class RugItem extends Item {
		RugItem(Properties p) {
			super(p);
		}

		@Override
		public Component getName(ItemStack st) {
			int[] s = SIZES[size(st)];
			return Component.literal("Килим " + s[0] + "×" + s[1]);
		}

		@Override
		public void appendHoverText(ItemStack st, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
			tip.add(Component.literal("§6Узор №" + (pattern(st) + 1) + " з " + PATTERNS));
			tip.add(Component.literal("§7ПКМ по підлозі — розстелити вперед від себе"));
			tip.add(Component.literal("§7ПКМ у повітря — вибір розміру й малюнка"));
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			return DecorPicker.open(level, player, hand);
		}

		@Override
		public InteractionResult useOn(UseOnContext ctx) {
			Level level = ctx.getLevel();
			BlockPos start = level.getBlockState(ctx.getClickedPos()).canBeReplaced() ? ctx.getClickedPos() : ctx.getClickedPos().relative(ctx.getClickedFace());
			Direction forward = ctx.getHorizontalDirection();
			ItemStack st = ctx.getItemInHand();
			int[] s = SIZES[size(st)];
			Player player = ctx.getPlayer();
			if (level.isClientSide)
				return InteractionResult.SUCCESS;
			if (!lay(level, start, forward, s[0], s[1], pattern(st), true)) {
				if (player != null)
					player.displayClientMessage(Component.literal("§7Не вміститься: треба " + s[0] + "×" + s[1] + " вільної рівної підлоги"), true);
				return InteractionResult.FAIL;
			}
			level.playSound(null, start, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
			if (player == null || !player.getAbilities().instabuild)
				st.shrink(1);
			return InteractionResult.CONSUME;
		}
	}
}
