package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Переносне сховище (ТЗ V.1): мішок і плетений кошик. 9 місць. Розбитий чи піднятий (Shift + порожня рука) — стає
 * предметом разом із вмістом (BlockEntityTag, як у скрині шалкерів), поставлений — вміст на місці. Мішок у мішок (і
 * кошик у мішок чи кошик) класти не можна — не дає ані клацання, ані Shift-перенесення.
 */
public final class Portable {
	private Portable() {}

	public static BlockEntityType<Store> TYPE;

	/** Чи це переносне сховище (у будь-якому стані). */
	public static boolean portable(ItemStack s) {
		return s.getItem() instanceof BlockItem bi && bi.getBlock() instanceof Host;
	}

	/** Позначка для блоків, що мають {@link Store}. */
	public interface Host extends net.minecraft.world.level.block.EntityBlock {
		@Override
		default BlockEntity newBlockEntity(BlockPos pos, BlockState st) {
			return new Store(pos, st);
		}
	}

	public static final class Store extends BlockEntity {
		final SimpleContainer box = new SimpleContainer(9) {
			@Override
			public void setChanged() {
				super.setChanged();
				Store.this.setChanged();
			}

			@Override
			public boolean canPlaceItem(int slot, ItemStack s) {
				return !portable(s);
			}
		};
		/** Уже піднятий гравцем разом із вмістом — нічого не розсипати. */
		boolean taken;

		public Store(BlockPos pos, BlockState st) {
			super(TYPE, pos, st);
		}

		public boolean empty() {
			return box.isEmpty();
		}

		@Override
		protected void saveAdditional(CompoundTag tag) {
			super.saveAdditional(tag);
			NonNullList<ItemStack> l = NonNullList.withSize(9, ItemStack.EMPTY);
			for (int i = 0; i < 9; i++)
				l.set(i, box.getItem(i));
			ContainerHelper.saveAllItems(tag, l, false);
		}

		@Override
		public void load(CompoundTag tag) {
			super.load(tag);
			NonNullList<ItemStack> l = NonNullList.withSize(9, ItemStack.EMPTY);
			ContainerHelper.loadAllItems(tag, l);
			for (int i = 0; i < 9; i++)
				box.setItem(i, l.get(i));
		}
	}

	/** Звичайне меню на 9 місць, але сервер не пускає мішки й кошики всередину. */
	static final class Menu extends ChestMenu {
		Menu(int id, Inventory inv, SimpleContainer box) {
			super(MenuType.GENERIC_9x1, id, inv, box, 1);
		}

		@Override
		public void clicked(int slot, int button, ClickType type, Player p) {
			boolean into = slot >= 0 && slot < 9;
			if (into && (type == ClickType.PICKUP || type == ClickType.QUICK_CRAFT) && portable(getCarried())
					|| into && type == ClickType.SWAP && button >= 0 && button < 9 && portable(p.getInventory().getItem(button))
					|| into && type == ClickType.SWAP && button == 40 && portable(p.getOffhandItem())
					|| !into && slot >= 0 && type == ClickType.QUICK_MOVE && portable(getSlot(slot).getItem())
					|| type == ClickType.QUICK_CRAFT && portable(getCarried())) {
				p.displayClientMessage(Component.literal("§7Мішок у мішок (чи кошик) не кладуть."), true);
				sendAllDataToRemote();
				return;
			}
			super.clicked(slot, button, type, p);
		}
	}

	/** ПКМ по блоку. Shift + порожня рука — підняти з усім вмістом; інакше — відкрити. */
	public static InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, String title) {
		if (!(level.getBlockEntity(pos) instanceof Store s))
			return InteractionResult.PASS;
		if (p.isShiftKeyDown() && p.getMainHandItem().isEmpty()) {
			if (!level.isClientSide) {
				ItemStack it = pack(st, s);
				s.taken = true;
				level.removeBlock(pos, false);
				if (!p.getInventory().add(it))
					p.drop(it, false);
				level.playSound(null, pos, SoundEvents.BUNDLE_INSERT, SoundSource.PLAYERS, 1, .8F);
			}
			return InteractionResult.sidedSuccess(level.isClientSide);
		}
		if (p instanceof ServerPlayer sp) {
			sp.openMenu(new SimpleMenuProvider((id, inv, who) -> new Menu(id, inv, s.box), Component.literal(title)));
			level.playSound(null, pos, SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.BLOCKS, .6F, 1.1F);
		}
		return InteractionResult.sidedSuccess(level.isClientSide);
	}

	/** Предмет блока з вмістом усередині. */
	static ItemStack pack(BlockState st, Store s) {
		ItemStack it = new ItemStack(st.getBlock());
		if (!s.empty())
			s.saveToItem(it);
		return it;
	}

	/** Гравець ламає: віддати предмет із вмістом (навіть у творчому, якщо всередині щось є). */
	public static void playerWillDestroy(Level level, BlockPos pos, BlockState st, Player p) {
		if (level.isClientSide || !(level.getBlockEntity(pos) instanceof Store s))
			return;
		if (s.empty() && !p.getAbilities().instabuild)
			return; // звичайна здобич (порожній мішок) — з таблиці
		if (!s.empty()) {
			Block.popResource(level, pos, pack(st, s));
			s.taken = true;
		}
	}

	/** Блок зник без гравця (вибух, вогонь) — вміст розсипається. */
	public static void onRemove(Level level, BlockPos pos, BlockState st, BlockState next) {
		if (st.is(next.getBlock()) || level.isClientSide || !(level.getBlockEntity(pos) instanceof Store s))
			return;
		if (!s.taken)
			for (int i = 0; i < 9; i++)
				Block.popResource(level, pos, s.box.getItem(i));
		s.box.clearContent();
	}

	/** Піднятий з умістом — таблиця здобичі не дає ще одного порожнього. */
	public static boolean taken(Level level, BlockPos pos) {
		return level.getBlockEntity(pos) instanceof Store s && s.taken;
	}
	/** Здобич блока: порожньо, якщо його вже підняли з умістом. */
	public static java.util.List<ItemStack> drops(java.util.List<ItemStack> normal, net.minecraft.world.level.storage.loot.LootParams.Builder b) {
		BlockEntity be = b.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
		return be instanceof Store s && s.taken ? java.util.List.of() : normal;
	}

	/** Полотняний мішок — декор міста, що став переносним сховищем. */
	public static final class SackBlock extends DecorBlock implements Host {
		public SackBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties props, double[][] boxes) {
			super(props, 0, 0, boxes);
		}

		@Override
		public InteractionResult use(BlockState st, Level level, BlockPos pos, Player p, net.minecraft.world.InteractionHand hand, net.minecraft.world.phys.BlockHitResult hit) {
			return Portable.use(st, level, pos, p, "Мішок");
		}

		@Override
		public void playerWillDestroy(Level level, BlockPos pos, BlockState st, Player p) {
			Portable.playerWillDestroy(level, pos, st, p);
			super.playerWillDestroy(level, pos, st, p);
		}

		@Override
		public void onRemove(BlockState st, Level level, BlockPos pos, BlockState next, boolean moving) {
			Portable.onRemove(level, pos, st, next);
			super.onRemove(st, level, pos, next, moving);
		}

		@Override
		public java.util.List<ItemStack> getDrops(BlockState st, net.minecraft.world.level.storage.loot.LootParams.Builder b) {
			return drops(super.getDrops(st, b), b);
		}
	}
}
