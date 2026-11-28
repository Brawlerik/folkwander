package net.mcreator.mythologyolenchik.quest;

import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;
import net.mcreator.mythologyolenchik.home.HouseDecay;
import net.mcreator.mythologyolenchik.home.HomeScanner;
import net.mcreator.mythologyolenchik.home.HomeContent;

import javax.annotation.Nullable;

import java.util.function.Supplier;

/**
 * Квести гравця: що розпочато, на якому кроці, що виконано. Зберігається в persisted NBT гравця
 * (не губиться після смерті) і після кожної зміни надсилається клієнтові — для записника й діалогів.
 *
 * Формат: mythology_olenchik_quests = { <id>: {S: 1 — триває / 2 — виконано, P: крок, T: коли розпочато, H: позиція хати} }
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Quests {
	public static final String TAG = "mythology_olenchik_quests";
	private static final String JOURNAL_GIVEN_TAG = "mythology_olenchik_journal_given";
	public static final int NONE = 0, ACTIVE = 1, DONE = 2;

	private Quests() {
	}

	// ------------------------------------------------------------------ дані

	public static CompoundTag persisted(Player p) {
		CompoundTag data = p.getPersistentData();
		if (!data.contains(Player.PERSISTED_NBT_TAG))
			data.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
		return data.getCompound(Player.PERSISTED_NBT_TAG);
	}

	private static CompoundTag all(Player p) {
		CompoundTag per = persisted(p);
		if (!per.contains(TAG))
			per.put(TAG, new CompoundTag());
		return per.getCompound(TAG);
	}

	private static CompoundTag entry(Player p, Quest q) {
		CompoundTag all = all(p);
		if (!all.contains(q.id))
			all.put(q.id, new CompoundTag());
		return all.getCompound(q.id);
	}

	/** На клієнті — з останньої синхронізації (ClientQuests), на сервері — з NBT гравця. */
	private static CompoundTag read(Player p, Quest q) {
		CompoundTag all = p.level().isClientSide() ? ClientQuests.data : persisted(p).getCompound(TAG);
		return all.getCompound(q.id);
	}

	public static int state(Player p, Quest q) {
		return read(p, q).getInt("S");
	}

	public static int step(Player p, Quest q) {
		return read(p, q).getInt("P");
	}

	public static boolean isActive(Player p, Quest q) {
		return state(p, q) == ACTIVE;
	}

	public static boolean isDone(Player p, Quest q) {
		return state(p, q) == DONE;
	}

	public static boolean isStarted(Player p, Quest q) {
		return state(p, q) != NONE;
	}

	@Nullable
	public static BlockPos home(Player p, Quest q) {
		CompoundTag e = read(p, q);
		return e.contains("H") ? BlockPos.of(e.getLong("H")) : null;
	}

	public static void setHome(Player p, Quest q, BlockPos pos) {
		entry(p, q).putLong("H", pos.asLong());
		sync(p);
	}

	// ------------------------------------------------------------------ зміни

	/** Розпочинає квест (якщо ще не розпочатий). Повертає true, якщо це вперше. */
	public static boolean start(Player p, Quest q) {
		if (p.level().isClientSide() || isStarted(p, q))
			return false;
		CompoundTag e = entry(p, q);
		e.putInt("S", ACTIVE);
		e.putInt("P", 0);
		e.putLong("T", p.level().getGameTime());
		p.sendSystemMessage(Component.literal("§6[Новий квест] §e").append(q.titleText()));
		p.sendSystemMessage(Component.literal("§7").append(q.stepText(0)));
		if (p instanceof ServerPlayer sp)
			QuestPresentation.show(sp, QuestPresentation.START, q.titleText().getString(), "Записано до хроніки.");
		sync(p);
		return true;
	}

	/** Переводить квест на крок step (якщо він ще не там). Крок за останнім — квест виконано. */
	public static void reach(Player p, Quest q, int step) {
		if (p.level().isClientSide() || !isActive(p, q))
			return;
		CompoundTag e = entry(p, q);
		if (step <= e.getInt("P"))
			return;
		if (step >= q.steps.length) {
			complete(p, q);
			return;
		}
		e.putInt("P", step);
		p.sendSystemMessage(Component.literal("§6[").append(q.titleText()).append("] §7").append(q.stepText(step)));
		if (p instanceof ServerPlayer sp)
			QuestPresentation.show(sp, QuestPresentation.CLUE, q.titleText().getString(), q.stepText(step).getString());
		sync(p);
	}

	public static void complete(Player p, Quest q) {
		complete(p, q, q.giverText().getString(), "Завдання виконано.", "");
	}

	public static void complete(Player p, Quest q, String source, String result, String reward) {
		if (p.level().isClientSide() || isDone(p, q))
			return;
		CompoundTag e = entry(p, q);
		if (e.getInt("S") == NONE)
			e.putLong("T", p.level().getGameTime());
		e.putInt("S", DONE);
		e.putInt("P", q.steps.length);
		p.sendSystemMessage(Component.literal("§a[Квест виконано] §f").append(q.titleText()));
		if (p instanceof ServerPlayer sp) {
			QuestPresentation.record(sp, source, q.titleText().getString(), result, reward);
			QuestPresentation.show(sp, QuestPresentation.FINISH, q.titleText().getString(), reward.isEmpty() ? "Хроніку оновлено." : reward);
			net.mcreator.mythologyolenchik.settlement.VillageNet.syncJournal(sp);
			Adventurer.award(sp, "quest/" + q.id, xp(q));
		}
		sync(p);
	}

	/** Досвід мандрівника за квест (док. II.3; домашні доручення — клас «коротке завдання», ігрова версія). */
	static int xp(Quest q) {
		return switch (q) {
			case VIY -> 260;
			case ZNAKHARKA -> 125;
			case FOREST_MASTER -> 145;
			case MILL, BANISHED, WITCH -> 25;
			case END_EYE -> 40;
			case HELL_ROAD -> 185;
			case SHIP_K0 -> 40;
			case SHIP_K1 -> 120;
			case SHIP_K2 -> 140;
			case SHIP_K3 -> 165;
			case SHIP_K4 -> 145;
			case SHIP_K5 -> 180;
			case SKY_N1 -> 155;
			case BURGOMASTER -> 185;
			case FOUR_SISTERS -> 45;
			case FIRST_STOVE -> 250;
			case KEY_TOWER -> 170;
			case BABAI -> 230;
			case CATFISH -> 175;
			case MITTEN -> 145;
			case SERPENT -> 250;
			default -> 15;
		};
	}

	/** Скидає квест (щоб його можна було пройти знову: наприклад, ще раз запросити домовика). */
	public static void reset(Player p, Quest q) {
		if (p.level().isClientSide())
			return;
		all(p).remove(q.id);
		sync(p);
	}

	/** Старець віддає гравцеві свій записник (один раз): туди він записує справи, щоб гравець не забув. */
	public static void giveJournal(Player p) {
		CompoundTag per = persisted(p);
		if (per.getBoolean(JOURNAL_GIVEN_TAG) || HomeContent.journal == null)
			return;
		per.putBoolean(JOURNAL_GIVEN_TAG, true);
		ItemStack book = new ItemStack(HomeContent.journal);
		if (!p.getInventory().add(book))
			p.drop(book, false);
		p.sendSystemMessage(Component.literal("§6Мудрий старець: §f«Ось, тримай мій записник. Я запишу туди, що тобі робити, — щоб ти не забув.»"));
		p.sendSystemMessage(Component.literal("§8(Ви дістали записник старця — у ньому всі ваші справи. ПКМ, щоб розгорнути.)"));
		p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1f, 0.7f);
	}

	// ------------------------------------------------------------------ кроки, що залежать від речей у торбі

	private static boolean has(Player p, Item item) {
		return item != null && p.getInventory().contains(new ItemStack(item));
	}

	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 40 != 0)
			return;
		if (isActive(p, Quest.SHOW) && step(p, Quest.SHOW) == 0 && has(p, MythologyOlenchikModItems.RITUAL_OBJECT.get()))
			reach(p, Quest.SHOW, 1);
		if (isActive(p, Quest.PIPE)) {
			if (has(p, MythologyOlenchikModItems.PACKED_PIPE.get()))
				reach(p, Quest.PIPE, 2);
			else if (has(p, MythologyOlenchikModItems.GROUND_MUSHROOM.get()))
				reach(p, Quest.PIPE, 1);
		}
		if (isActive(p, Quest.HORSESHOE) && step(p, Quest.HORSESHOE) == 0 && has(p, HomeContent.horseshoeItem))
			reach(p, Quest.HORSESHOE, 1);
		if (isActive(p, Quest.TOWEL) && step(p, Quest.TOWEL) == 0)
			for (Item towel : HomeContent.towelItems)
				if (has(p, towel)) {
					reach(p, Quest.TOWEL, 1);
					break;
				}
		// прокляту хату прибрано?
		if (isActive(p, Quest.BANISHED) && step(p, Quest.BANISHED) == 0 && p.tickCount % 200 == 0) {
			BlockPos h = home(p, Quest.BANISHED);
			ServerLevel level = p.serverLevel();
			if (h != null && level.isLoaded(h) && p.blockPosition().closerThan(h, 48)) {
				HomeScanner.Home home = HomeScanner.scan(level, h);
				if (!home.outdoors && HouseDecay.findMess(level, home).isEmpty())
					reach(p, Quest.BANISHED, 1);
			}
		}
	}

	@SubscribeEvent
	public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
		sync(event.getEntity());
	}

	@SubscribeEvent
	public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
		sync(event.getEntity());
	}

	@SubscribeEvent
	public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
		sync(event.getEntity());
	}

	// ------------------------------------------------------------------ мережа: квести -> клієнт

	private static final String PROTOCOL = "2";
	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation("mythology_olenchik", "quests"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

	public static void sync(Player p) {
		if (p instanceof ServerPlayer sp && sp.connection != null) {
			CompoundTag snapshot = persisted(sp).getCompound(TAG).copy();
			snapshot.put(JournalDiscoveries.SNAPSHOT, JournalDiscoveries.snapshot(sp));
			snapshot.put(Adventurer.SNAPSHOT, Adventurer.data(sp).copy());
			CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new SyncMessage(snapshot));
		}
	}

	public record SyncMessage(CompoundTag data) {
		static void encode(SyncMessage m, FriendlyByteBuf buf) {
			buf.writeNbt(m.data);
		}

		static SyncMessage decode(FriendlyByteBuf buf) {
			CompoundTag t = buf.readNbt();
			return new SyncMessage(t == null ? new CompoundTag() : t);
		}

		static void handle(SyncMessage m, Supplier<NetworkEvent.Context> ctx) {
			ctx.get().enqueueWork(() -> {
				ClientQuests.data = m.data;
				ClientQuests.version++;
			});
			ctx.get().setPacketHandled(true);
		}
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Setup {
		@SubscribeEvent
		public static void init(FMLCommonSetupEvent event) {
			CHANNEL.registerMessage(0, SyncMessage.class, SyncMessage::encode, SyncMessage::decode, SyncMessage::handle);
			CHANNEL.registerMessage(1, net.mcreator.mythologyolenchik.hut.HutWitchEntity.TradeMessage.class, net.mcreator.mythologyolenchik.hut.HutWitchEntity.TradeMessage::encode,
					net.mcreator.mythologyolenchik.hut.HutWitchEntity.TradeMessage::decode, net.mcreator.mythologyolenchik.hut.HutWitchEntity.TradeMessage::handle);
			CHANNEL.registerMessage(2, net.mcreator.mythologyolenchik.settlement.BoardMessage.class, net.mcreator.mythologyolenchik.settlement.BoardMessage::encode,
					net.mcreator.mythologyolenchik.settlement.BoardMessage::decode, net.mcreator.mythologyolenchik.settlement.BoardMessage::handle);
			net.mcreator.mythologyolenchik.settlement.VillageNet.register(CHANNEL, 3);
			net.mcreator.mythologyolenchik.settlement.VillageMarket.register(CHANNEL);
			QuestPresentation.register(CHANNEL);
			Adventurer.register(CHANNEL);
			Spells.register(CHANNEL);
			net.mcreator.mythologyolenchik.tool.SpiderLine.register(CHANNEL);
			net.mcreator.mythologyolenchik.decor.DecorPicker.network(CHANNEL);
			CHANNEL.registerMessage(7, net.mcreator.mythologyolenchik.talk.Talk.End.class, net.mcreator.mythologyolenchik.talk.Talk.End::encode,
					net.mcreator.mythologyolenchik.talk.Talk.End::decode, net.mcreator.mythologyolenchik.talk.Talk.End::handle);
		}
	}
}
