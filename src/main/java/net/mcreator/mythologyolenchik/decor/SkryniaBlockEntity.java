package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.ContainerHelper;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.NonNullList;
import net.minecraft.core.BlockPos;

/**
 * Сховище скрині (27 місць) і мисника (9 місць). Скриня: кришка плавно відкривається, поки хтось у ній порпається (ТЗ
 * IV.36). Мисник: вміст видно на трьох полицях (ТЗ IV.35), тож клієнт знає, що лежить усередині.
 */
public class SkryniaBlockEntity extends RandomizableContainerBlockEntity {
	private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
	/** Скільки гравців тримають відкритою (сервер) / чи відкрита (клієнт). */
	private int openers;
	/** Кут кришки 0..1 — лише на клієнті. */
	public float lid, lidO;
	/** Мисник із генерації — ще не розставлений посуд. Поставлений гравцем — порожній. */
	boolean fresh = true;

	public SkryniaBlockEntity(BlockPos pos, BlockState state) {
		super(DecorBlocks.SKRYNIA_ENTITY, pos, state);
	}

	public boolean shelf() {
		return getBlockState().getBlock() instanceof MysnykBlock;
	}

	@Override
	protected NonNullList<ItemStack> getItems() {
		return items;
	}

	@Override
	protected void setItems(NonNullList<ItemStack> list) {
		items = list;
	}

	/** Те, що видно на полиці (перші 9 місць). */
	public ItemStack shown(int i) {
		return items.get(i);
	}

	@Override
	protected Component getDefaultName() {
		return shelf() ? Component.translatable("block.mythology_olenchik.mysnyk") : Component.translatable("block.mythology_olenchik.skrynia");
	}

	@Override
	protected AbstractContainerMenu createMenu(int id, Inventory inv) {
		if (shelf())
			return new ChestMenu(net.minecraft.world.inventory.MenuType.GENERIC_9x1, id, inv, this, 1);
		return ChestMenu.threeRows(id, inv, this);
	}

	@Override
	public int getContainerSize() {
		return 27;
	}

	// ------------------------------------------------------------------ кришка
	@Override
	public void startOpen(Player p) {
		if (p.isSpectator() || level == null)
			return;
		if (openers++ == 0 && !shelf())
			level.playSound(null, worldPosition, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, .6F, .8F);
		level.blockEvent(worldPosition, getBlockState().getBlock(), 1, openers);
	}

	@Override
	public void stopOpen(Player p) {
		if (p.isSpectator() || level == null)
			return;
		openers = Math.max(0, openers - 1);
		if (openers == 0 && !shelf())
			level.playSound(null, worldPosition, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, .6F, .8F);
		level.blockEvent(worldPosition, getBlockState().getBlock(), 1, openers);
	}

	@Override
	public boolean triggerEvent(int id, int param) {
		if (id == 1) {
			openers = param;
			return true;
		}
		return super.triggerEvent(id, param);
	}

	public static void clientTick(Level level, BlockPos pos, BlockState st, SkryniaBlockEntity be) {
		be.lidO = be.lid;
		float to = be.openers > 0 ? 1 : 0;
		be.lid += Math.signum(to - be.lid) * Math.min(Math.abs(to - be.lid), .1F);
	}

	public static void serverTick(Level level, BlockPos pos, BlockState st, SkryniaBlockEntity be) {
		if (!be.fresh)
			return;
		be.fresh = false;
		if (be.shelf() && be.isEmpty() && be.lootTable == null) {
			var r = level.random;
			ItemStack[] pick = {new ItemStack(Items.BOWL), new ItemStack(Items.BOWL, 2), new ItemStack(Items.FLOWER_POT), new ItemStack(Items.DECORATED_POT), new ItemStack(Items.GLASS_BOTTLE),
					new ItemStack(Items.HONEY_BOTTLE), new ItemStack(Items.BREAD), new ItemStack(Items.WOODEN_SHOVEL)};
			for (int i = 0; i < 9; i++)
				if (r.nextInt(3) != 0)
					be.items.set(i, pick[r.nextInt(pick.length)].copy());
		}
		be.setChanged();
	}

	@Override
	public void setChanged() {
		super.setChanged();
		if (level != null && !level.isClientSide && shelf())
			level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
	}

	@Override
	public CompoundTag getUpdateTag() {
		CompoundTag t = new CompoundTag();
		if (shelf()) {
			NonNullList<ItemStack> l = NonNullList.withSize(27, ItemStack.EMPTY);
			for (int i = 0; i < 9; i++)
				l.set(i, items.get(i));
			ContainerHelper.saveAllItems(t, l, true);
		}
		return t;
	}

	@Override
	public Packet<ClientGamePacketListener> getUpdatePacket() {
		return ClientboundBlockEntityDataPacket.create(this);
	}

	@Override
	public void load(CompoundTag tag) {
		super.load(tag);
		items = NonNullList.withSize(27, ItemStack.EMPTY);
		if (!tryLoadLootTable(tag))
			ContainerHelper.loadAllItems(tag, items);
		fresh = !tag.contains("Fresh") || tag.getBoolean("Fresh");
		if (level != null && level.isClientSide)
			fresh = false;
	}

	@Override
	protected void saveAdditional(CompoundTag tag) {
		super.saveAdditional(tag);
		if (!trySaveLootTable(tag))
			ContainerHelper.saveAllItems(tag, items);
		tag.putBoolean("Fresh", fresh);
	}

	/** Поставлений гравцем — без чужого посуду. */
	public void placed() {
		fresh = false;
	}
}
