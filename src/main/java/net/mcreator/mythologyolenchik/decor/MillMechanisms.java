package net.mcreator.mythologyolenchik.decor;

import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Жорна і мішки мають справжній вміст; стан переживає вивантаження чанка. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MillMechanisms {
	public static Block STONES, FLOUR_SACK, SAILS, WATER_WHEEL;
	public static BlockEntityType<RotorBlockEntity> ROTORS;
	public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 8);

	private static ResourceLocation id(String name) {
		return new ResourceLocation("mythology_olenchik", name);
	}

	@SubscribeEvent
	public static void tabs(net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS) {
			event.accept(STONES);
			event.accept(FLOUR_SACK);
			event.accept(SAILS);
			event.accept(WATER_WHEEL);
		}
	}

	/** Мірошник бере справжнє зерно зі сховища й складає готове борошно в мішок. */
	public static boolean work(ServerLevel l, BlockPos pos) {
		BlockState state = l.getBlockState(pos);
		if (!state.is(STONES))
			return false;
		int stage = state.getValue(WorkBlock.STAGE);
		if (stage == 0) {
			for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 0, 3))) {
				if (!l.hasChunkAt(p) || !(l.getBlockEntity(p) instanceof net.minecraft.world.Container store))
					continue;
				int wheat = 0;
				for (int i = 0; i < store.getContainerSize(); i++)
					if (store.getItem(i).is(Items.WHEAT))
						wheat += store.getItem(i).getCount();
				if (wheat < 2)
					continue;
				int need = 2;
				for (int i = 0; i < store.getContainerSize() && need > 0; i++)
					if (store.getItem(i).is(Items.WHEAT)) {
						int take = Math.min(need, store.getItem(i).getCount());
						store.removeItem(i, take);
						need -= take;
					}
				store.setChanged();
				l.setBlock(pos, state.setValue(WorkBlock.STAGE, 1), 3);
				l.scheduleTick(pos, STONES, 20);
				return false;
			}
		} else if (stage == 7) {
			for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 0, 3))) {
				BlockState bag = l.getBlockState(p);
				if (bag.is(FLOUR_SACK) && bag.getValue(FILL) <= 5) {
					l.setBlock(p, bag.setValue(FILL, bag.getValue(FILL) + 3), 3);
					l.setBlock(pos, state.setValue(WorkBlock.STAGE, 0), 3);
					return true;
				}
			}
		}
		return false;
	}

	@SubscribeEvent
	public static void register(RegisterEvent e) {
		e.register(Registries.BLOCK, h -> {
			h.register(id("millstones"), STONES = new Stones());
			h.register(id("flour_sack"), FLOUR_SACK = new Sack());
			h.register(id("mill_sails"), SAILS = new Drive(0));
			h.register(id("water_wheel"), WATER_WHEEL = new Drive(2));
		});
		e.register(Registries.ITEM, h -> {
			h.register(id("millstones"), new BlockItem(STONES, new Item.Properties()));
			h.register(id("flour_sack"), new BlockItem(FLOUR_SACK, new Item.Properties()));
			h.register(id("mill_sails"), new BlockItem(SAILS, new Item.Properties()));
			h.register(id("water_wheel"), new BlockItem(WATER_WHEEL, new Item.Properties()));
		});
		e.register(Registries.BLOCK_ENTITY_TYPE, h -> h.register(id("mill_drive"), ROTORS = BlockEntityType.Builder.of((p, s) -> new RotorBlockEntity(ROTORS, p, s), SAILS, WATER_WHEEL).build(null)));
	}

	public static boolean turning(Level l, BlockPos pos, BlockState state) {
		if (state.is(WATER_WHEEL)) {
			for (int dy = -3; dy <= -1; dy++)
				for (Direction d : Direction.Plane.HORIZONTAL)
					if (l.hasChunkAt(pos.relative(d).offset(0, dy, 0)) && l.getFluidState(pos.relative(d).offset(0, dy, 0)).is(net.minecraft.tags.FluidTags.WATER))
						return true;
			return false;
		}
		Direction front = state.getValue(DecorBlock.FACING);
		return !l.hasNeighborSignal(pos) && l.canSeeSky(pos.relative(front, 2));
	}

	private static class Drive extends RotorBlock {
		Drive(int kind) {
			super(BlockBehaviour.Properties.of().strength(2).sound(SoundType.WOOD).noOcclusion().ignitedByLava(), kind, new double[][] {{5, 5, 4, 11, 11, 16}});
		}

		@Override
		public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
			return new RotorBlockEntity(ROTORS, pos, state);
		}
	}

	private static void give(Player p, ItemStack stack) {
		if (!p.getInventory().add(stack))
			p.drop(stack, false);
	}

	private static final class Stones extends WorkBlock {
		Stones() {
			super(BlockBehaviour.Properties.of().strength(3.5F).sound(SoundType.STONE).noOcclusion(), 0, 0, new double[][] {{1, 0, 1, 15, 14, 15}});
		}

		@Override
		public InteractionResult use(BlockState state, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
			if (l.isClientSide)
				return InteractionResult.SUCCESS;
			int stage = state.getValue(STAGE);
			ItemStack held = p.getItemInHand(hand);
			if (stage == 0 && held.is(Items.WHEAT)) {
				if (held.getCount() < 2 && !p.isCreative()) {
					p.displayClientMessage(Component.literal("§7Насип у кіш дві пшениці."), true);
					return InteractionResult.CONSUME;
				}
				if (!p.isCreative())
					held.shrink(2);
				l.setBlock(pos, state.setValue(STAGE, 1), 3);
				l.scheduleTick(pos, this, 20);
			} else if (held.isEmpty() && stage == 7) {
				give(p, new ItemStack(DecorBlocks.BOROSHNO, 3));
				l.setBlock(pos, state.setValue(STAGE, 0), 3);
			} else if (held.isEmpty() && stage > 0) {
				// Ручний помел: кожен рух руків'я — ще один крок, без прихованого таймера.
				l.setBlock(pos, state.setValue(STAGE, stage + 1), 3);
				l.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.6F, 0.7F);
			} else
				p.displayClientMessage(Component.literal(stage == 0 ? "§7Дві пшениці — у кіш. Млин меле сам; без приводу крути жорна порожньою рукою." : "§7Порожньою рукою — крутити жорна або забрати борошно."), true);
			return InteractionResult.CONSUME;
		}

		@Override
		public void tick(BlockState state, ServerLevel l, BlockPos pos, RandomSource r) {
			int stage = state.getValue(STAGE);
			if (stage <= 0 || stage >= 7)
				return;
			boolean drive = false;
			for (BlockPos p : BlockPos.betweenClosed(pos.offset(-8, -2, -8), pos.offset(8, 7, 8))) {
				if (!l.hasChunkAt(p))
					continue;
				BlockState s = l.getBlockState(p);
				if ((s.is(SAILS) || s.is(WATER_WHEEL) || s.is(DecorBlocks.WINDMILL_SAILS)) && turning(l, p, s)) {
					drive = true;
					break;
				}
			}
			if (drive) {
				l.setBlock(pos, state.setValue(STAGE, stage + 1), 3);
				l.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4F, 0.6F);
			}
			l.scheduleTick(pos, this, 20);
		}

		@Override
		public void onPlace(BlockState state, Level l, BlockPos pos, BlockState old, boolean moving) {
			if (!l.isClientSide && state.getValue(STAGE) > 0 && state.getValue(STAGE) < 7)
				l.scheduleTick(pos, this, 20);
		}

		@Override
		public void onRemove(BlockState state, Level l, BlockPos pos, BlockState next, boolean moving) {
			if (!state.is(next.getBlock()) && !l.isClientSide && !moving) {
				int stage = state.getValue(STAGE);
				if (stage > 0)
					Block.popResource(l, pos, stage == 7 ? new ItemStack(DecorBlocks.BOROSHNO, 3) : new ItemStack(Items.WHEAT, 2));
			}
			super.onRemove(state, l, pos, next, moving);
		}
	}

	private static final class Sack extends DecorBlock {
		Sack() {
			super(BlockBehaviour.Properties.of().strength(0.6F).sound(SoundType.WOOL).noOcclusion(), 0, 0, new double[][] {{2, 0, 2, 14, 14, 14}});
			registerDefaultState(defaultBlockState().setValue(FILL, 0));
		}

		@Override
		protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
			super.createBlockStateDefinition(b);
			b.add(FILL);
		}

		@Override
		public InteractionResult use(BlockState state, Level l, BlockPos pos, Player p, InteractionHand hand, BlockHitResult hit) {
			if (l.isClientSide)
				return InteractionResult.SUCCESS;
			int count = state.getValue(FILL);
			ItemStack held = p.getItemInHand(hand);
			if (held.is(DecorBlocks.BOROSHNO) && count < 8) {
				if (!p.isCreative())
					held.shrink(1);
				l.setBlock(pos, state.setValue(FILL, count + 1), 3);
			} else if (held.isEmpty() && count > 0) {
				give(p, new ItemStack(DecorBlocks.BOROSHNO));
				l.setBlock(pos, state.setValue(FILL, count - 1), 3);
			} else
				p.displayClientMessage(Component.literal("§7Борошно: " + count + "/8. Борошном — наповнити, порожньою рукою — взяти."), true);
			l.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.4F, 0.8F);
			return InteractionResult.CONSUME;
		}

		@Override
		public void onRemove(BlockState state, Level l, BlockPos pos, BlockState next, boolean moving) {
			if (!state.is(next.getBlock()) && !l.isClientSide && !moving && state.getValue(FILL) > 0)
				Block.popResource(l, pos, new ItemStack(DecorBlocks.BOROSHNO, state.getValue(FILL)));
			super.onRemove(state, l, pos, next, moving);
		}
	}
}
