package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Вміст ящика для харчів: 9 гнізд, лише їжа. Клієнт отримує вміст, щоб показати його моделями в ящику. */
public class FoodCrateBlockEntity extends BaseContainerBlockEntity {
	private static final net.minecraft.tags.TagKey<Item> CROPS = net.minecraft.tags.ItemTags.create(new net.minecraft.resources.ResourceLocation("forge", "crops"));
	private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
	/** Ящик міста вже наповнено (раз, коли вперше завантажився у світ). */
	private boolean stocked;

	public FoodCrateBlockEntity(BlockPos pos, BlockState state) {
		super(CityDecorBlocks.FOOD_CRATE_ENTITY, pos, state);
	}

	/** Їжа й городина: усе, що їдять, і сире з поля (пшениця, гарбуз, кавун, яйця, какао, гриби, насіння). */
	public static boolean food(ItemStack s) {
		if (s.isEmpty())
			return false;
		if (s.isEdible() || s.is(CROPS))
			return true;
		Item i = s.getItem();
		return i == Items.WHEAT || i == Items.PUMPKIN || i == Items.MELON || i == Items.EGG || i == Items.COCOA_BEANS || i == Items.SUGAR_CANE || i == Items.SUGAR
				|| i == Items.BROWN_MUSHROOM || i == Items.RED_MUSHROOM || i == Items.WHEAT_SEEDS || i == Items.BEETROOT_SEEDS || i == Items.PUMPKIN_SEEDS
				|| i == Items.MELON_SEEDS || i == Items.HONEYCOMB;
	}

	/** Докласти стос: спершу до такого самого, тоді в порожнє гніздо. Повертає те, що не влізло. */
	ItemStack insert(ItemStack s) {
		for (int pass = 0; pass < 2 && !s.isEmpty(); pass++)
			for (int i = 0; i < 9 && !s.isEmpty(); i++) {
				ItemStack in = items.get(i);
				if (pass == 0 && !in.isEmpty() && ItemStack.isSameItemSameTags(in, s) && in.getCount() < in.getMaxStackSize()) {
					int n = Math.min(s.getCount(), in.getMaxStackSize() - in.getCount());
					in.grow(n);
					s.shrink(n);
				} else if (pass == 1 && in.isEmpty())
					items.set(i, s.split(s.getCount()));
			}
		setChanged();
		return s;
	}

	/** Те, що показує рендер. */
	public ItemStack shown(int i) {
		return items.get(i);
	}

	@Override
	protected Component getDefaultName() {
		return Component.literal("Ящик для харчів");
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inv) {
		// вікно роздавача (3×3), але гнізда пускають лише їжу
		DispenserMenu m = new DispenserMenu(id, inv, this);
		for (int i = 0; i < 9; i++) {
			Slot old = m.slots.get(i);
			Slot s = new Slot(this, i, old.x, old.y) {
				@Override
				public boolean mayPlace(ItemStack st) {
					return food(st);
				}
			};
			s.index = i;
			m.slots.set(i, s);
		}
		return m;
	}

	@Override
	public int getContainerSize() {
		return 9;
	}

	@Override
	public boolean isEmpty() {
		for (ItemStack s : items)
			if (!s.isEmpty())
				return false;
		return true;
	}

	@Override
	public ItemStack getItem(int i) {
		return items.get(i);
	}

	@Override
	public ItemStack removeItem(int i, int n) {
		ItemStack s = ContainerHelper.removeItem(items, i, n);
		if (!s.isEmpty())
			setChanged();
		return s;
	}

	@Override
	public ItemStack removeItemNoUpdate(int i) {
		return ContainerHelper.takeItem(items, i);
	}

	@Override
	public void setItem(int i, ItemStack s) {
		items.set(i, s);
		if (s.getCount() > getMaxStackSize())
			s.setCount(getMaxStackSize());
		setChanged();
	}

	@Override
	public boolean canPlaceItem(int i, ItemStack s) {
		return food(s);
	}

	@Override
	public boolean stillValid(Player p) {
		return Container.stillValidBlockEntity(this, p);
	}

	@Override
	public void clearContent() {
		items.clear();
		setChanged();
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (level != null && !level.isClientSide)
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	public void load(CompoundTag t) {
		super.load(t);
		items = NonNullList.withSize(9, ItemStack.EMPTY);
		ContainerHelper.loadAllItems(t, items);
		stocked = t.getBoolean("Stocked") || stocked;
	}

	@Override
	protected void saveAdditional(CompoundTag t) {
		super.saveAdditional(t);
		ContainerHelper.saveAllItems(t, items, true);
		t.putBoolean("Stocked", stocked);
	}

	@Override
	public CompoundTag getUpdateTag() {
		CompoundTag t = new CompoundTag();
		ContainerHelper.saveAllItems(t, items, true);
		return t;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	/** Ящик, поставлений містом (GOODS > 0), при першому завантаженні наповнюється своєю городиною. */
	@Override
	public void onLoad() {
		super.onLoad();
		if (level == null || level.isClientSide || stocked)
			return;
		stocked = true;
		int g = getBlockState().hasProperty(FoodCrateBlock.GOODS) ? getBlockState().getValue(FoodCrateBlock.GOODS) : 0;
		if (g == 0 || !isEmpty())
			return;
		Item[][] kinds = {{Items.APPLE}, {Items.CARROT}, {Items.BEETROOT, Items.POTATO}, {Items.BREAD, Items.PUMPKIN, Items.MELON_SLICE, Items.EGG, Items.SWEET_BERRIES}};
		Item[] k = kinds[g - 1];
		long h = worldPosition.asLong() * 0x9E3779B97F4A7C15L;
		int n = 5 + (int) Math.floorMod(h >>> 7, 5L);
		for (int i = 0; i < n; i++) {
			int slot = (int) Math.floorMod((h >>> 13) + i * 4L, 9L);
			Item it = k[(int) Math.floorMod((h >>> 21) + i, (long) k.length)];
			items.set(slot, new ItemStack(it, 3 + (int) Math.floorMod((h >>> (i % 40)) + i * 11L, 38L)));
		}
		setChanged();
	}

	/** Наповнити під час генерації міста (без розсилки: світу ще нема). */
	public void fill(ItemStack... goods) {
		for (int i = 0; i < goods.length && i < 9; i++)
			items.set(i, goods[i]);
		super.setChanged();
	}
}
