package net.mcreator.mythologyolenchik.quest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.brigadier.arguments.IntegerArgumentType;

import net.mcreator.mythologyolenchik.init.MythologyOlenchikModItems;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * Рівень мандрівника (документ «Прогресія», розд. II, VII, XI.1): окрема від ванільної шкала XP за квести,
 * 30 рівнів; кожен новий рівень дає 1 очко вдосконалення й 1 сувій із ще не відомим рецептом.
 * Очки витрачаються на ступені II–IV вивчених замовлянь (ступінь I — лише навчання у світі).
 *
 * Дані — у persisted NBT гравця (не губляться після смерті):
 * mythology_olenchik_adventurer = {Xp, Pts, Rewards:{id:xp}, Scrolls:[рівні], Last, Pending:[рецепти], Tiers:{spell:1..4}}
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Adventurer {
	public static final String TAG = "mythology_olenchik_adventurer", SNAPSHOT = "Adventurer";
	public static final int MAX = 30;
	private static final long[] XP = {0, 0, 100, 230, 390, 580, 800, 1050, 1330, 1650, 2010, 2410, 2850, 3340, 3880, 4470, 5110, 5810, 6580,
			7420, 8340, 9300, 10310, 11370, 12480, 13640, 14850, 16110, 17420, 18780, 20190};
	/** Рівень, з якого можна освоїти ступінь, і його ціна в очках (індекс — ступінь). */
	public static final int[] TIER_LEVEL = {0, 1, 4, 8, 13}, TIER_COST = {0, 0, 2, 3, 4};

	public enum Spell {
		WIND("wind", "Вітровій", "Порив", "Підскок", "М'яке приземлення", "Повітряний ривок"),
		EMBER("ember", "Жаринка", "Іскра", "Жар у долоні", "Вогняне коло", "Палахкотіння"),
		BIND("bind", "Путування", "Зачіп", "Пута", "Тягло", "Сіть"),
		SHIFT("shift", "Зрушення", "Поштовх", "Зрушити вагу", "Підняти камінь", "Обвал"),
		WARD("ward", "Обережне коло", "Коло на порозі", "Оберіг оселі", "Коло в дорозі", "Нерушиме коло");

		public final String id, title;
		public final String[] tiers;

		Spell(String id, String title, String... tiers) {
			this.id = id;
			this.title = title;
			this.tiers = tiers;
		}
	}

	/** Корисні несюжетні рецепти, що вже є в моді; по етапах. Жоден квест не вимагає цих речей. */
	static final String[] EARLY = {"sack", "woodland_basket", "derev_iane_vidro", "koromyslo", "rybalska_sitka", "rybalska_merezha", "sushylka",
			"balia", "vyla", "handcart", "stil", "lava"};
	static final String[] MID = {"skrynia", "sofra", "mangal", "midnyi_posud", "kolyska", "pryadka", "krosna", "linen_shirt", "kylym", "vulyk",
			"smith_hammer", "zhuravel", "sani"};
	static final String[] LATE = {"velyki_sani", "vorit", "kobza", "lira", "skrypka", "trembita", "leleche_hnizdo", "sovyne_sidalo", "kamiana_baba",
			"mysnyk", "kylym_blue"};

	public static final String[] EARLY_IDS = EARLY, MID_IDS = MID, LATE_IDS = LATE;

	public static boolean levelRecipe(String id) {
		for (String[] pool : new String[][] {EARLY, MID, LATE})
			for (String s : pool)
				if (s.equals(id))
					return true;
		return false;
	}

	private Adventurer() {
	}

	// ------------------------------------------------------------------ числа

	public static int levelFor(long xp) {
		int level = 1;
		while (level < MAX && xp >= XP[level + 1])
			level++;
		return level;
	}

	public static long threshold(int level) {
		return XP[Math.max(1, Math.min(MAX, level))];
	}

	// ------------------------------------------------------------------ дані

	static CompoundTag data(Player p) {
		CompoundTag per = Quests.persisted(p);
		if (!per.contains(TAG))
			per.put(TAG, new CompoundTag());
		return per.getCompound(TAG);
	}

	/** На клієнті — знімок з останньої синхронізації. */
	public static CompoundTag client() {
		return ClientQuests.data.getCompound(SNAPSHOT);
	}

	public static int tier(CompoundTag data, Spell spell) {
		return data.getCompound("Tiers").getInt(spell.id);
	}

	/** Рівень мандрівника на сервері. */
	public static int level(ServerPlayer p) {
		return levelFor(data(p).getLong("Xp"));
	}

	/** Ступінь на сервері (для діалогів і квестів інших пакетів). */
	public static int tier(ServerPlayer p, Spell spell) {
		return tier(data(p), spell);
	}

	// ------------------------------------------------------------------ досвід

	/** Нараховує XP один раз за reward id (стабільний, не назва). Повертає нараховане (0 — вже було). */
	public static int award(ServerPlayer p, String id, int xp) {
		CompoundTag d = data(p);
		CompoundTag rewards = d.getCompound("Rewards");
		if (xp <= 0 || rewards.contains(id))
			return 0;
		rewards.putInt(id, xp);
		d.put("Rewards", rewards);
		gain(p, xp);
		return xp;
	}

	/** Скільки винагород із таким префіксом уже отримано (ліміти G01: 3, W01: 2). */
	public static int count(ServerPlayer p, String prefix) {
		int n = 0;
		for (String key : data(p).getCompound("Rewards").getAllKeys())
			if (key.startsWith(prefix))
				n++;
		return n;
	}

	private static void gain(ServerPlayer p, int xp) {
		CompoundTag d = data(p);
		long before = d.getLong("Xp");
		int from = levelFor(before);
		d.putLong("Xp", before + xp);
		int to = levelFor(before + xp);
		p.displayClientMessage(Component.literal("§6✦ Досвід мандрівника +" + xp), true);
		if (to > from) {
			int scrolls = 0;
			for (int level = from + 1; level <= to; level++) {
				d.putInt("Pts", d.getInt("Pts") + 1);
				scrolls += grantScroll(p, level);
			}
			int levels = to - from;
			String title = levels == 1 ? "Рівень мандрівника · " + to : "Рівень " + from + " → " + to;
			String detail = "+" + levels + (levels == 1 ? " очко вдосконалення" : " очки вдосконалення") + ", +" + scrolls
					+ (scrolls == 1 ? " сувій рецепта" : " сувої рецептів") + " · Записник → Розвиток";
			QuestPresentation.show(p, QuestPresentation.LEVEL, title, detail);
			p.sendSystemMessage(Component.literal("§6✦ " + title + ". §7" + detail));
			p.level().playSound(null, p.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1F, .8F);
		}
		Quests.sync(p);
	}

	/** Одна видача сувою на кожен рівень 2..30 (стабільний ключ — номер рівня). Повертає 1, якщо видано зараз. */
	static int grantScroll(ServerPlayer p, int level) {
		CompoundTag d = data(p);
		int[] given = d.getIntArray("Scrolls");
		for (int g : given)
			if (g == level)
				return 0;
		String recipe = chooseRecipe(p, level);
		int[] next = java.util.Arrays.copyOf(given, given.length + 1);
		next[given.length] = level;
		d.putIntArray("Scrolls", next);
		if (recipe == null)
			return 0;
		d.putString("Last", recipe);
		ListTag pending = d.getList("Pending", Tag.TAG_STRING);
		pending.add(StringTag.valueOf(recipe));
		d.put("Pending", pending);
		deliver(p);
		return 1;
	}

	/** Ще не відомий і ще не виданий рецепт: спершу з пулу свого етапу, далі — з будь-якого. Детерміновано для гравця й рівня. */
	private static String chooseRecipe(ServerPlayer p, int level) {
		String[][] order = level <= 10 ? new String[][] {EARLY, MID, LATE} : level <= 20 ? new String[][] {MID, EARLY, LATE} : new String[][] {LATE, MID, EARLY};
		CompoundTag d = data(p);
		ListTag pending = d.getList("Pending", Tag.TAG_STRING);
		CompoundTag issued = d.getCompound("Issued");
		var random = RandomSource.create(p.getUUID().getLeastSignificantBits() ^ level * 0x9E3779B97F4A7C15L);
		for (String[] pool : order) {
			List<String> free = new ArrayList<>();
			for (String id : pool) {
				var rl = new ResourceLocation("mythology_olenchik", id);
				if (issued.contains(id) || p.getRecipeBook().contains(rl) || pending.contains(StringTag.valueOf(id))
						|| p.server.getRecipeManager().byKey(rl).isEmpty())
					continue;
				free.add(id);
			}
			if (!free.isEmpty()) {
				String id = free.get(random.nextInt(free.size()));
				issued.putBoolean(id, true);
				d.put("Issued", issued);
				return id;
			}
		}
		return null;
	}

	/** Сувої з черги — у торбу, коли є місце (повний інвентар нічого не губить і не дублює). */
	static void deliver(ServerPlayer p) {
		CompoundTag d = data(p);
		ListTag pending = d.getList("Pending", Tag.TAG_STRING);
		boolean changed = false;
		while (!pending.isEmpty()) {
			ItemStack scroll = scroll(pending.getString(0));
			if (p.getInventory().getFreeSlot() < 0 || !p.getInventory().add(scroll))
				break;
			pending.remove(0);
			changed = true;
		}
		d.put("Pending", pending);
		if (changed)
			Quests.sync(p);
	}

	public static ItemStack scroll(String recipe) {
		ItemStack stack = new ItemStack(MythologyOlenchikModItems.DOMOVYK_NOTES.get());
		stack.getOrCreateTag().putString("Recipe", recipe);
		stack.getOrCreateTag().putBoolean("LevelScroll", true);
		return stack;
	}

	// ------------------------------------------------------------------ замовляння

	/** Ступінь I — лише навчання у світі (наставник, рукопис). Повертає true, якщо вперше. */
	public static boolean learn(ServerPlayer p, Spell spell) {
		CompoundTag d = data(p);
		CompoundTag tiers = d.getCompound("Tiers");
		if (tiers.getInt(spell.id) >= 1)
			return false;
		tiers.putInt(spell.id, 1);
		d.put("Tiers", tiers);
		p.sendSystemMessage(Component.literal("§b✦ Вивчено замовляння: " + spell.title + " — " + spell.tiers[0]));
		Quests.sync(p);
		return true;
	}

	/** Причина, чому не можна поліпшити, або null — можна. Спільна для сервера й екрана. */
	public static String blocked(CompoundTag d, Spell spell) {
		int tier = tier(d, spell);
		if (tier <= 0)
			return "Спершу вивчіть основу";
		if (tier >= 4)
			return "Освоєно повністю";
		int next = tier + 1, level = levelFor(d.getLong("Xp"));
		if (level < TIER_LEVEL[next])
			return "Потрібен рівень " + TIER_LEVEL[next];
		if (d.getInt("Pts") < TIER_COST[next])
			return "Замало очок — " + d.getInt("Pts") + "/" + TIER_COST[next];
		return null;
	}

	static void upgrade(ServerPlayer p, Spell spell) {
		CompoundTag d = data(p);
		if (blocked(d, spell) != null)
			return;
		int next = tier(d, spell) + 1;
		d.putInt("Pts", d.getInt("Pts") - TIER_COST[next]);
		CompoundTag tiers = d.getCompound("Tiers");
		tiers.putInt(spell.id, next);
		d.put("Tiers", tiers);
		p.sendSystemMessage(Component.literal("§b✦ " + spell.title + " " + roman(next) + ": " + spell.tiers[next - 1]));
		p.level().playSound(null, p.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, .7F, 1.3F);
		Quests.sync(p);
	}

	public static String roman(int tier) {
		return switch (tier) { case 1 -> "I"; case 2 -> "II"; case 3 -> "III"; case 4 -> "IV"; default -> "—"; };
	}

	// ------------------------------------------------------------------ події

	@SubscribeEvent
	public static void login(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer p)
			deliver(p);
	}

	@SubscribeEvent
	public static void tick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer p && p.tickCount % 200 == 0
				&& !data(p).getList("Pending", Tag.TAG_STRING).isEmpty())
			deliver(p);
	}

	@SubscribeEvent
	public static void commands(RegisterCommandsEvent event) {
		var root = Commands.literal("mandrivnyk").requires(s -> s.hasPermission(2));
		root.then(Commands.literal("dosvid").then(Commands.argument("xp", IntegerArgumentType.integer(1, 25000)).executes(ctx -> {
			ServerPlayer p = ctx.getSource().getPlayerOrException();
			int xp = IntegerArgumentType.getInteger(ctx, "xp");
			gain(p, xp);
			return 1;
		})));
		for (Spell spell : Spell.values())
			root.then(Commands.literal("vchyty").then(Commands.literal(spell.id).executes(ctx -> {
				learn(ctx.getSource().getPlayerOrException(), spell);
				return 1;
			})));
		root.then(Commands.literal("skynuty").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
			ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
			Quests.persisted(p).remove(TAG);
			Quests.sync(p);
			ctx.getSource().sendSuccess(() -> Component.literal("Розвиток мандрівника скинуто."), true);
			return 1;
		})));
		event.getDispatcher().register(Commands.literal("olenchik").then(root));
	}

	// ------------------------------------------------------------------ мережа: «Вдосконалити» (клієнт -> сервер)

	public static void register(SimpleChannel channel) {
		channel.messageBuilder(Upgrade.class, 20, NetworkDirection.PLAY_TO_SERVER)
				.encoder(Upgrade::encode).decoder(Upgrade::decode).consumerMainThread(Upgrade::handle).add();
	}

	public static void requestUpgrade(Spell spell) {
		Quests.CHANNEL.sendToServer(new Upgrade(spell.ordinal()));
	}

	public record Upgrade(int spell) {
		static void encode(Upgrade m, FriendlyByteBuf buf) {
			buf.writeVarInt(m.spell);
		}

		static Upgrade decode(FriendlyByteBuf buf) {
			return new Upgrade(buf.readVarInt());
		}

		static void handle(Upgrade m, Supplier<NetworkEvent.Context> ctx) {
			ServerPlayer p = ctx.get().getSender();
			if (p != null && m.spell >= 0 && m.spell < Spell.values().length)
				upgrade(p, Spell.values()[m.spell]);
			ctx.get().setPacketHandled(true);
		}
	}
}
