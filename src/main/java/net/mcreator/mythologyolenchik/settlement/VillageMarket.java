package net.mcreator.mythologyolenchik.settlement;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.quest.Quests;

public final class VillageMarket {
	public static final int EXIT = 0, TRADE = 1, GRIND = 2, REPAIR = 3, DEPOSIT = 4, WITHDRAW = 5, SERVICE = 6;
	private static final int DAILY_BUDGET = 36, DAILY_LOTS = 2;
	private static final Map<ServerPlayer, Session> SESSIONS = new WeakHashMap<>();
	private record Session(int token, java.util.UUID entity, int slot) {
	}

	private VillageMarket() {
	}

	public static void register(SimpleChannel channel) {
		channel.messageBuilder(View.class, 8, NetworkDirection.PLAY_TO_CLIENT)
				.encoder(View::encode).decoder(View::decode).consumerMainThread(View::receive).add();
		channel.messageBuilder(Action.class, 9, NetworkDirection.PLAY_TO_SERVER)
				.encoder(Action::encode).decoder(Action::decode).consumerMainThread(Action::receive).add();
	}

	public record View(CompoundTag data) {
		static void encode(View message, FriendlyByteBuf buffer) { buffer.writeNbt(message.data); }
		static View decode(FriendlyByteBuf buffer) { return new View(buffer.readNbt()); }
		static void receive(View message, Supplier<NetworkEvent.Context> context) {
			DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> net.mcreator.mythologyolenchik.client.gui.VillageMarketScreen.open(message.data));
			context.get().setPacketHandled(true);
		}
	}

	public record Action(int token, int kind, int argument) {
		static void encode(Action message, FriendlyByteBuf buffer) {
			buffer.writeInt(message.token);
			buffer.writeVarInt(message.kind);
			buffer.writeVarInt(message.argument);
		}
		static Action decode(FriendlyByteBuf buffer) { return new Action(buffer.readInt(), buffer.readVarInt(), buffer.readVarInt()); }
		static void receive(Action message, Supplier<NetworkEvent.Context> context) {
			ServerPlayer player = context.get().getSender();
			if (player != null)
				handle(player, message);
			context.get().setPacketHandled(true);
		}
	}

	static void open(ServerPlayer player, SettlerEntity merchant) {
		if (!mayTrade(player, merchant))
			return;
		Session session = new Session(player.getRandom().nextInt(), merchant.getUUID(), -1);
		SESSIONS.put(player, session);
		show(player, session, merchant, "");
	}

	public static void openPurse(ServerPlayer player, InteractionHand hand) {
		int slot = hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : player.getInventory().getContainerSize() - 1;
		Session session = new Session(player.getRandom().nextInt(), null, slot);
		SESSIONS.put(player, session);
		show(player, session, null, "");
	}

	private static boolean mayTrade(ServerPlayer player, SettlerEntity merchant) {
		var settlement = merchant.settlement();
		return player.isAlive() && merchant.isAlive() && player.distanceToSqr(merchant) <= 64 && Dialogue.tradesNow(merchant)
				&& !Kibitky.foe(merchant, player) && (settlement == null || settlement.rep(player.getUUID()) >= -59);
	}

	static void produced(SettlerEntity merchant) {
		if (merchant.isWanderer())
			return;
		CompoundTag data = merchant.getPersistentData();
		long day = Village.day(merchant.level());
		if (data.contains("MarketProduction") && data.getLong("MarketProduction") >= day)
			return;
		data.putLong("MarketProduction", day);
	}

	private static void refresh(SettlerEntity merchant) {
		CompoundTag data = merchant.getPersistentData();
		long day = Village.day(merchant.level());
		if (!data.contains("MarketDay") || data.getLong("MarketDay") < day) {
			data.putLong("MarketDay", day);
			data.putInt("MarketCash", DAILY_BUDGET);
			data.putInt("MarketLots", 0);
		}
		if (data.getLong("MarketProduction") == day && data.contains("MarketProduction")
				&& (!data.contains("MarketStockDay") || data.getLong("MarketStockDay") < day)
				&& !merchant.isWanderer() && !Fairs.isFairgoer(merchant) && !Ships.isCrew(merchant)) {
			for (MerchantOffer offer : merchant.getOffers())
				offer.resetUses();
			data.putLong("MarketStockDay", day);
		}
	}

	private static int unitFloor(ItemStack goods) {
		return goods.getMaxStackSize() == 1 ? 6 : 2;
	}

	private record Lot(boolean buying, ItemStack goods, int copper) {
	}

	private static Lot lot(MerchantOffer offer) {
		if (!offer.getCostB().isEmpty())
			return null;
		ItemStack first = offer.getBaseCostA();
		ItemStack result = offer.getResult();
		if (first.is(Items.EMERALD) && !result.is(Items.EMERALD))
			return new Lot(true, result, Math.max(first.getCount() * 8, unitFloor(result) * result.getCount()));
		if (result.is(Items.EMERALD) && !first.is(Items.EMERALD))
			return new Lot(false, first, Math.min(result.getCount() * 4, unitFloor(first) * first.getCount() / 2));
		return null;
	}

	private static int available(SettlerEntity merchant, MerchantOffer offer, Lot lot) {
		int stock = Math.max(0, offer.getMaxUses() - offer.getUses());
		if (RuralServices.bakery(merchant) != null) {
			if (lot.buying && lot.goods.is(Items.BREAD))
				return Math.min(stock, RuralFarm.count(RuralServices.bakeryStock(merchant, true), Items.BREAD) / lot.goods.getCount());
			if (!lot.buying && lot.goods.is(Items.WHEAT))
				stock = Math.min(stock, RuralFarm.space(RuralServices.bakeryStock(merchant, false), lot.goods) / lot.goods.getCount());
		}
		if (lot.buying)
			return stock;
		CompoundTag data = merchant.getPersistentData();
		return Math.max(0, Math.min(stock, Math.min(DAILY_LOTS - data.getInt("MarketLots"), data.getInt("MarketCash") / lot.copper)));
	}

	private static boolean mill(SettlerEntity merchant) {
		var village = merchant.settlement();
		return merchant.profession() == Profession.MILLER && village != null && !village.inn() && village.find(BuildingType.MILL) >= 0;
	}

	private static int repairPrice(ItemStack tool) {
		return tool.isDamaged() && tool.isDamageableItem() ? 10 + Math.min(15, tool.getDamageValue() * 15 / tool.getMaxDamage()) : 0;
	}

	private static ListTag serviceOptions(ServerPlayer player, SettlerEntity merchant) {
		CompoundTag talk = new CompoundTag();
		var village = merchant.settlement();
		Services.options(player, merchant, village, village == null ? 0 : village.rep(player.getUUID()), talk);
		ListTag services = new ListTag();
		for (var entry : talk.getList("Opts", 10)) {
			CompoundTag option = (CompoundTag) entry;
			int action = option.getInt("A");
			if (action == Services.HEAL || action == Services.CART_FIX || action == HorseShoes.OWN || action == HorseShoes.KIT || action == Services.RENT || action == Services.BUY
					|| action == Services.HITCH_SLEEP || action == Services.HITCH_RIDE
					|| action >= Services.TRAVEL && action < Services.TRAVEL + 4
					|| action >= Inns.ROOM && action <= Inns.KEY_BACK || action == Ghosts.HOLY
					|| action >= Ships.PASSAGE && action < Ships.PASSAGE + 4)
				services.add(option);
		}
		return services;
	}

	private static void show(ServerPlayer player, Session session, SettlerEntity merchant, String message) {
		CompoundTag data = new CompoundTag();
		data.putInt("Token", session.token);
		data.putInt("Balance", Economy.balance(player.getInventory()));
		data.putString("Message", message);
		if (merchant == null) {
			data.putBoolean("Wallet", true);
			data.putInt("Cash", Economy.contents(player.getInventory().getItem(session.slot)));
		} else {
			refresh(merchant);
			data.putString("Name", merchant.personName());
			data.putString("Title", merchant.title());
			data.putBoolean("Mill", mill(merchant));
			data.put("Services", serviceOptions(player, merchant));
			data.putInt("Repair", merchant.profession() == Profession.SMITH ? repairPrice(player.getMainHandItem()) : 0);
			ListTag lots = new ListTag();
			for (int i = 0; i < merchant.getOffers().size(); i++) {
				MerchantOffer offer = merchant.getOffers().get(i);
				Lot lot = lot(offer);
				if (lot == null)
					continue;
				CompoundTag row = new CompoundTag();
				row.putInt("Id", i);
				row.putBoolean("Buy", lot.buying);
				row.put("Goods", lot.goods.save(new CompoundTag()));
				row.putInt("Price", lot.copper);
				row.putInt("Stock", available(merchant, offer, lot));
				lots.add(row);
			}
			data.put("Lots", lots);
		}
		Quests.CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new View(data));
	}

	private static void handle(ServerPlayer player, Action action) {
		Session session = SESSIONS.get(player);
		if (session == null || session.token != action.token)
			return;
		if (action.kind == EXIT || !player.isAlive()) {
			SESSIONS.remove(player);
			return;
		}
		if (session.slot >= 0) {
			if (!player.getInventory().getItem(session.slot).is(Economy.purse)) {
				SESSIONS.remove(player);
				return;
			}
			if (action.kind == DEPOSIT)
				Economy.deposit(player.getInventory(), session.slot);
			boolean failed = action.kind == WITHDRAW && !Economy.withdraw(player.getInventory(), session.slot, action.argument);
			show(player, session, null, failed ? "Бракує монет або місця." : "");
			return;
		}
		if (!(player.serverLevel().getEntity(session.entity) instanceof SettlerEntity merchant) || !mayTrade(player, merchant)) {
			SESSIONS.remove(player);
			player.displayClientMessage(Component.literal("Торговець зараз недоступний."), true);
			return;
		}
		refresh(merchant);
		if (action.kind == SERVICE) {
			for (var value : serviceOptions(player, merchant))
				if (((CompoundTag) value).getInt("A") == action.argument) {
					SESSIONS.remove(player);
					Dialogue.action(player, merchant, action.argument, 0);
					return;
				}
			show(player, session, merchant, "Ця послуга зараз недоступна.");
			return;
		}
		String message = switch (action.kind) {
			case TRADE -> trade(player, merchant, action.argument);
			case GRIND -> mill(merchant) && Economy.transact(player.getInventory(), -6, new ItemStack(Items.WHEAT, 4), new ItemStack(DecorBlocks.BOROSHNO, 3))
					? "Помел готовий." : "Потрібні чотири пшениці, шість мідяків і місце для борошна.";
			case REPAIR -> repair(player, merchant);
			default -> "";
		};
		show(player, session, merchant, message);
	}

	private static String trade(ServerPlayer player, SettlerEntity merchant, int slot) {
		var offers = merchant.getOffers();
		if (slot < 0 || slot >= offers.size())
			return "Цієї пропозиції більше немає.";
		MerchantOffer offer = offers.get(slot);
		Lot lot = lot(offer);
		if (lot == null || available(merchant, offer, lot) == 0)
			return "Ця партія закінчилася.";
		if (!Economy.transact(player.getInventory(), lot.buying ? -lot.copper : lot.copper,
				lot.buying ? ItemStack.EMPTY : lot.goods, lot.buying ? lot.goods : ItemStack.EMPTY))
			return "Бракує монет, товару або місця в інвентарі.";
		if (RuralServices.bakery(merchant) != null) {
			if (lot.buying && lot.goods.is(Items.BREAD))
				RuralFarm.take(RuralServices.bakeryStock(merchant, true), Items.BREAD, lot.goods.getCount());
			if (!lot.buying && lot.goods.is(Items.WHEAT))
				RuralFarm.add(RuralServices.bakeryStock(merchant, false), lot.goods.copy());
		}
		if (!lot.buying) {
			CompoundTag data = merchant.getPersistentData();
			data.putInt("MarketCash", data.getInt("MarketCash") - lot.copper);
			data.putInt("MarketLots", data.getInt("MarketLots") + 1);
		}
		merchant.notifyTrade(offer);
		return lot.buying ? "Товар передано." : "Партію прийнято.";
	}

	private static String repair(ServerPlayer player, SettlerEntity merchant) {
		ItemStack tool = player.getMainHandItem();
		int price = repairPrice(tool);
		if (merchant.profession() != Profession.SMITH || price == 0)
			return "Візьми пошкоджений інструмент у головну руку.";
		ItemStack repaired = tool.copy();
		repaired.setDamageValue(Math.max(0, tool.getDamageValue() - Math.max(1, tool.getMaxDamage() / 4)));
		return Economy.transact(player.getInventory(), -price, tool, repaired) ? "Інструмент полагоджено." : "Бракує монет або місця в інвентарі.";
	}
}
