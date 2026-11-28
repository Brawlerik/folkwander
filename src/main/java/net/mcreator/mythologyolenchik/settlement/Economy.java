package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Economy {
	public static final int COPPER = 1, SILVER = 10, GOLD = 100;
	public static final int PURSE_LIMIT = 6399;
	private static final String CASH = "Cash";
	public static Item copper, silver, gold, purse;

	private Economy() {
	}

	public static final class PurseItem extends Item {
		public PurseItem() {
			super(new Properties().stacksTo(1));
		}

		@Override
		public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
			if (player instanceof ServerPlayer server)
				VillageMarket.openPurse(server, hand);
			return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide());
		}
	}

	static int worth(ItemStack stack) {
		if (stack.is(copper))
			return COPPER;
		if (stack.is(silver))
			return SILVER;
		return stack.is(gold) ? GOLD : 0;
	}

	static Item coin(int denomination) {
		return switch (denomination) {
			case GOLD -> gold;
			case SILVER -> silver;
			default -> copper;
		};
	}

	static int contents(ItemStack stack) {
		CompoundTag tag = stack.getTag();
		return stack.is(purse) && tag != null ? Math.max(0, Math.min(PURSE_LIMIT, tag.getInt(CASH))) : 0;
	}

	private static void setContents(ItemStack stack, int amount) {
		if (amount != 0 || stack.hasTag())
			stack.getOrCreateTag().putInt(CASH, amount);
	}

	public static int balance(Inventory inventory) {
		int balance = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			balance += contents(stack) + worth(stack) * stack.getCount();
		}
		return balance;
	}

	public static String format(int amount) {
		if (amount <= 0)
			return "0 мідяків";
		List<String> parts = new ArrayList<>(3);
		int[] counts = {amount / GOLD, amount / SILVER % 10, amount % 10};
		String[][] names = {{"золотий", "золотих", "золотих"}, {"срібняк", "срібняки", "срібняків"}, {"мідяк", "мідяки", "мідяків"}};
		for (int i = 0; i < counts.length; i++) {
			int n = counts[i], last = n % 10;
			if (n > 0)
				parts.add(n + " " + names[i][n % 100 >= 11 && n % 100 <= 14 ? 2 : last == 1 ? 0 : last >= 2 && last <= 4 ? 1 : 2]);
		}
		return String.join(" ", parts);
	}

	public static boolean pay(ServerPlayer player, int amount) {
		return amount >= 0 && transact(player.getInventory(), -amount, ItemStack.EMPTY, ItemStack.EMPTY);
	}

	public static void award(ServerPlayer player, int amount) {
		if (amount <= 0 || transact(player.getInventory(), amount, ItemStack.EMPTY, ItemStack.EMPTY))
			return;
		for (int unit : new int[] {GOLD, SILVER, COPPER}) {
			int count = amount / unit;
			amount %= unit;
			while (count > 0) {
				int stack = Math.min(count, 64);
				player.drop(new ItemStack(coin(unit), stack), false);
				count -= stack;
			}
		}
	}

	public static void refund(ServerLevel level, UUID player, int amount) {
		if (amount <= 0)
			return;
		ServerPlayer online = level.getServer().getPlayerList().getPlayer(player);
		if (online != null) {
			award(online, amount);
			online.displayClientMessage(net.minecraft.network.chat.Component.literal("Плату повернуто: " + format(amount) + "."), false);
			return;
		}
		SettlementData data = SettlementData.get(level);
		CompoundTag refunds = data.global.getCompound("CoinRefunds");
		String key = player.toString();
		refunds.putInt(key, refunds.getInt(key) + amount);
		data.global.put("CoinRefunds", refunds);
		data.changed();
	}

	@SubscribeEvent
	public static void deliverRefund(PlayerEvent.PlayerLoggedInEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer player))
			return;
		SettlementData data = SettlementData.get(player.serverLevel());
		CompoundTag refunds = data.global.getCompound("CoinRefunds");
		String key = player.getUUID().toString();
		int amount = refunds.getInt(key);
		if (amount > 0) {
			refunds.remove(key);
			data.changed();
			award(player, amount);
			player.displayClientMessage(net.minecraft.network.chat.Component.literal("Плату повернуто: " + format(amount) + "."), false);
		}
	}

	/** Plan the transfer against a copy and commit only when the goods and exact change fit. */
	static boolean transact(Inventory inventory, int delta, ItemStack required, ItemStack received) {
		if (delta < 0 && balance(inventory) < -delta)
			return false;
		if (delta == 0 && required.isEmpty() && received.isEmpty())
			return true;
		List<ItemStack> slots = copy(inventory);
		int main = inventory.items.size();
		if (!remove(slots, required))
			return false;
		int cash = delta;
		for (int i = 0; i < slots.size(); i++) {
			ItemStack stack = slots.get(i);
			int denomination = worth(stack);
			if (denomination != 0) {
				cash += denomination * stack.getCount();
				slots.set(i, ItemStack.EMPTY);
			}
			cash += contents(stack);
		}
		if (cash < 0 || !insert(slots, main, received.copy()))
			return false;
		for (ItemStack stack : slots)
			if (stack.is(purse)) {
				int deposit = Math.min(PURSE_LIMIT, cash);
				setContents(stack, deposit);
				cash -= deposit;
			}
		for (int denomination : new int[] {GOLD, SILVER, COPPER})
			if (!insert(slots, main, new ItemStack(coin(denomination), cash / denomination)))
				return false;
			else
				cash %= denomination;
		commit(inventory, slots);
		return true;
	}

	static boolean withdraw(Inventory inv, int slot, int denomination) {
		ItemStack wallet = inv.getItem(slot);
		if (!wallet.is(purse) || contents(wallet) < denomination || denomination != GOLD && denomination != SILVER && denomination != COPPER)
			return false;
		List<ItemStack> slots = copy(inv);
		if (!insert(slots, inv.items.size(), new ItemStack(coin(denomination))))
			return false;
		ItemStack copy = slots.get(slot);
		setContents(copy, contents(copy) - denomination);
		commit(inv, slots);
		return true;
	}

	static void deposit(Inventory inv, int slot) {
		ItemStack wallet = inv.getItem(slot);
		if (!wallet.is(purse))
			return;
		int value = contents(wallet);
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack stack = inv.getItem(i);
			int unit = worth(stack);
			if (unit == 0)
				continue;
			int n = Math.min(stack.getCount(), (PURSE_LIMIT - value) / unit);
			stack.shrink(n);
			value += n * unit;
		}
		setContents(wallet, value);
		inv.setChanged();
	}

	private static List<ItemStack> copy(Inventory inventory) {
		List<ItemStack> slots = new ArrayList<>(inventory.getContainerSize());
		for (int i = 0; i < inventory.getContainerSize(); i++)
			slots.add(inventory.getItem(i).copy());
		return slots;
	}

	private static void commit(Inventory inventory, List<ItemStack> slots) {
		for (int i = 0; i < slots.size(); i++)
			inventory.setItem(i, slots.get(i));
		inventory.setChanged();
	}

	private static boolean remove(List<ItemStack> slots, ItemStack wanted) {
		int remaining = wanted.getCount();
		for (ItemStack stack : slots) {
			if (remaining == 0)
				break;
			if (!ItemStack.isSameItemSameTags(stack, wanted))
				continue;
			int count = Math.min(stack.getCount(), remaining);
			stack.shrink(count);
			remaining -= count;
		}
		return remaining == 0;
	}

	private static boolean insert(List<ItemStack> slots, int main, ItemStack incoming) {
		if (incoming.isEmpty())
			return true;
		for (int slot = 0; slot < main && !incoming.isEmpty(); slot++) {
			ItemStack stack = slots.get(slot);
			if (!ItemStack.isSameItemSameTags(stack, incoming))
				continue;
			int count = Math.min(incoming.getCount(), stack.getMaxStackSize() - stack.getCount());
			if (count > 0) {
				stack.grow(count);
				incoming.shrink(count);
			}
		}
		for (int slot = 0; slot < main && !incoming.isEmpty(); slot++)
			if (slots.get(slot).isEmpty())
				slots.set(slot, incoming.split(incoming.getMaxStackSize()));
		return incoming.isEmpty();
	}

	@SubscribeEvent
	public static void collectCoins(EntityItemPickupEvent event) {
		Inventory inv = event.getEntity().getInventory();
		ItemStack coins = event.getItem().getItem();
		int unit = worth(coins);
		if (!(event.getEntity() instanceof ServerPlayer player) || unit == 0 || event.getItem().hasPickUpDelay())
			return;
		CompoundTag entity = new CompoundTag();
		event.getItem().addAdditionalSaveData(entity);
		if (entity.hasUUID("Owner") && !entity.getUUID("Owner").equals(player.getUUID())
				&& entity.getInt("Lifespan") - entity.getShort("Age") > 200)
			return;
		int oldCount = coins.getCount();
		for (int i = 0; i < inv.getContainerSize() && !coins.isEmpty(); i++) {
			ItemStack wallet = inv.getItem(i);
			if (!wallet.is(purse))
				continue;
			int value = contents(wallet);
			int count = Math.min(coins.getCount(), (PURSE_LIMIT - value) / unit);
			if (count == 0)
				continue;
			setContents(wallet, value + count * unit);
			coins.shrink(count);
			inv.setChanged();
		}
		if (coins.isEmpty()) {
			player.take(event.getItem(), oldCount);
			event.getItem().discard();
			event.setCanceled(true);
		}
	}
}
