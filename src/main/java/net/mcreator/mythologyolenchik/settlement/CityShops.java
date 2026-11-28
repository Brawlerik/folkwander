package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.decor.MillMechanisms;
import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import static net.minecraft.core.Direction.*;

/**
 * Крамниці на першому поверсі міських домів. Вісім видів (пекарня, аптека, крамниця загальних товарів, м'ясна лавка,
 * кравецька, гончарня, столярня, книгарня); у кожної — вітрина, смугастий навіс, вивіска з назвою, прилавок, полиці з
 * товаром за спиною крамаря й свої робочі речі (піч, ступка, верстат…). Господар стоїть за прилавком, а живе нагорі.
 * <p>
 * Поверх: z = 1 — для покупців; z = 2 — прилавок (x = 2..w-3, ліворуч прохід x = 1 за прилавок і до задніх дверей);
 * z = 3..d-2 — за прилавком, полиці — під задньою стіною; права колонка x = w-2 — сходи нагору.
 */
public final class CityShops {
	private CityShops() {
	}

	public enum Kind {
		BAKERY("Пекарня", Profession.BAKER, Blocks.BAMBOO_TRAPDOOR),
		APOTHECARY("Аптека", Profession.HERBALIST, Blocks.WARPED_TRAPDOOR),
		GENERAL("Крамниця", Profession.GROCER, Blocks.ACACIA_TRAPDOOR),
		BUTCHER("М'ясна лавка", Profession.BUTCHER, Blocks.MANGROVE_TRAPDOOR),
		TAILOR("Кравецька", Profession.TAILOR, Blocks.CHERRY_TRAPDOOR),
		POTTERY("Гончарня", Profession.POTTER, Blocks.CRIMSON_TRAPDOOR),
		CARPENTRY("Столярня", Profession.CARPENTER, Blocks.BIRCH_TRAPDOOR),
		BOOKSHOP("Книгарня", Profession.SCRIBE, Blocks.DARK_OAK_TRAPDOOR),
		FISH("Рибна крамниця", Profession.FISHMONGER, Blocks.JUNGLE_TRAPDOOR),
		GREENGROCER("Зеленна лавка", Profession.GREENGROCER, Blocks.OAK_TRAPDOOR),
		CLOTH("Тканини", Profession.CLOTHIER, Blocks.CHERRY_TRAPDOOR),
		SHOEMAKER("Швецька", Profession.SHOEMAKER, Blocks.MANGROVE_TRAPDOOR),
		ARMORY("Зброярня", Profession.ARMORER, Blocks.IRON_TRAPDOOR),
		JEWELER("Золотар", Profession.JEWELER, Blocks.WARPED_TRAPDOOR),
		COOPERY("Бондарня", Profession.COOPER, Blocks.BIRCH_TRAPDOOR),
		SADDLERY("Шорна майстерня", Profession.SADDLER, Blocks.ACACIA_TRAPDOOR);

		public final String title;
		public final Profession keeper;
		final Block awning;

		Kind(String title, Profession keeper, Block awning) {
			this.title = title;
			this.keeper = keeper;
			this.awning = awning;
		}
	}

	/** Вид крамниці за місцем ділянки — запасний, коли планування його не записало. */
	public static Kind kind(BlockPos origin) {
		return Kind.values()[CityHouses.hash(origin, 53) % Kind.values().length];
	}

	/** Вид крамниці: планування міста записує його в h ділянки (вид + 1), бо крамниці добирають за районом міста. */
	public static Kind kind(SettlementData.Building b) {
		return of(b.h(), b.origin());
	}

	static Kind of(int h, BlockPos origin) {
		h &= 31; // вище — клас вулиці й відкриті боки дому (CityHouses)
		return h >= 1 && h <= Kind.values().length ? Kind.values()[h - 1] : kind(origin);
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	/** Де стоїть крамар (за прилавком) і де — покупець (перед прилавком). */
	public static BlockPos keeperSpot(SettlementData.Building b) {
		return b.local(Math.max(2, Math.min(b.w() - 3, b.w() / 2)), 1, 3 + CityHouses.front(b));
	}

	public static BlockPos customerSpot(SettlementData.Building b, int i) {
		int x = 1 + Math.floorMod(i, Math.max(1, b.w() - 3));
		return b.local(Math.min(x, b.w() - 3), 1, 1 + CityHouses.front(b));
	}

	/** Де пекар (чи майстер) працює в задній кімнаті — біля печі чи верстата. */
	public static BlockPos workSpot(SettlementData.Building b) {
		int f = CityHouses.front(b), d = b.d() - f;
		return d >= 9 ? b.local(2, 1, f + d - 3) : keeperSpot(b);
	}

	/**
	 * Крамниця на першому поверсі. Спереду — торгова зала: покупці біля вітрини (z = 1), прилавок (z = 2), крамар за ним
	 * (z = 3), робочий ряд під перегородкою. За перегородкою з дверима — комора (у пекарні — пекарня з піччю й діжею).
	 * Вільні проходи: ряд покупців, лівий стовпчик (x = 1) від прилавка до дверей комори, ряд перед полицями комори, правий
	 * стовпчик — сходи нагору (x = w-2).
	 */
	static void shop(Builder b, Culture c, Kind k, int w, int d, int dx, boolean jetty, int fh, RandomSource r) {
		// вітрина: великі шибки обабіч дверей, над дверима — фрамуга
		for (int x = 1; x < w - 1; x++) {
			if (x == dx)
				continue;
			b.set(x, 1, 0, s(Blocks.GLASS_PANE));
			b.set(x, 2, 0, s(Blocks.GLASS_PANE));
		}
		b.door(dx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		b.set(dx, 3, 0, s(Blocks.GLASS_PANE));
		// навіс: смуги кольору крамниці й ялини
		if (!jetty)
			for (int x = 0; x < w; x++)
				b.set(x, 3, -1, s(x % 2 == 0 ? k.awning : Blocks.SPRUCE_TRAPDOOR).setValue(BlockStateProperties.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
		// вивіска з назвою над тротуаром
		int sx = dx >= 2 ? dx - 1 : dx + 1;
		sign(b, sx, 3, -1, k.title);
		// прилавок (лівий край — прохід за прилавок)
		for (int x = 2; x <= w - 3; x++)
			b.set(x, 1, 2, counter(k));
		int mid = Math.max(2, Math.min(w - 3, dx));
		b.set(mid, 2, 2, onCounter(k));
		if (w - 3 > 2)
			b.set(w - 3, 2, 2, k == Kind.BOOKSHOP ? s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true) : s(Blocks.LANTERN));
		boolean store = d >= 9;
		int zp = d - 4, zw = store ? zp - 1 : d - 2; // перегородка, робочий ряд
		BlockState[] shelf = shelves(k);
		if (store) {
			// перегородка з дверима до комори; на ній — полиці з товаром у рамках
			for (int x = 1; x <= w - 3; x++)
				for (int y = 1; y < fh; y++)
					b.set(x, y, zp, x == 1 && y <= 2 ? Buildings.AIR : s(Blocks.SPRUCE_PLANKS));
			b.door(1, 1, zp, s(Blocks.SPRUCE_DOOR), NORTH);
			for (int x = 2; x <= w - 3; x++)
				b.set(x, 3, zp, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.X));
			storeRoom(b, k, w, d, zp, r);
		}
		// робочий ряд: полиці й знаряддя під перегородкою (чи під задньою стіною в мілкій крамниці)
		for (int x = 2; x <= w - 3; x++) {
			b.set(x, 1, zw, shelf[x % shelf.length]);
			if (!store)
				b.set(x, 2, zw, shelf[(x + 1) % shelf.length]);
		}
		work(b, c, k, w, zw);
		Item[] goods = goods(k);
		for (int x = 2; x <= w - 3; x++) {
			int fz = store ? zp - 1 : zw - 1;
			if (b.get(x, store ? 2 : 3, fz).isAir() && b.get(x, store ? 2 : 3, fz + 1).isSolid())
				frame(b, x, store ? 2 : 3, fz, NORTH, goods[(x + r.nextInt(goods.length)) % goods.length]);
		}
		// товар напоказ — на прилавку через один (ряд біля вітрини лишається покупцям)
		if (w >= 7)
			for (int x = 2; x <= w - 3; x += 2)
				if (b.get(x, 2, 2).isAir())
					b.set(x, 2, 2, display(k, x));
	}

	/** Комора за перегородкою: запаси під задньою стіною, прохід перед ними. У пекарні — піч, діжа, борошно. */
	private static void storeRoom(Builder b, Kind k, int w, int d, int zp, RandomSource r) {
		int z = d - 2;
		if (k == Kind.BAKERY) {
			BlockState brick = s(Blocks.BRICKS);
			b.fill(1, 0, zp + 1, w - 3, 0, z, brick);
			b.set(1, 1, z, Builder.facing(s(DecorBlocks.PICH_CHELO), NORTH));
			b.set(2, 1, z, s(DecorBlocks.PICH));
			b.fill(1, 2, z, 2, 2, z, brick);
			b.set(1, 3, z, brick);
			b.set(3, 1, z, s(Blocks.SPRUCE_PLANKS));
			b.set(3, 2, z, net.mcreator.mythologyolenchik.pottery.VesselBlock.of(net.mcreator.mythologyolenchik.pottery.PotteryForm.MAKITRA));
			if (w >= 8) {
				b.container(w - 3, 1, z, s(Blocks.BARREL), "mythology_olenchik:chests/bakery_grain");
				b.set(w - 3, 2, z, s(MillMechanisms.FLOUR_SACK));
				b.set(w - 4, 1, z, s(Blocks.SPRUCE_PLANKS));
				b.set(w - 4, 2, z, s(CityDecorBlocks.BREAD_TRAY));
			}
			return;
		}
		if (k == Kind.CARPENTRY || k == Kind.COOPERY) {
			b.set(1, 1, z, s(Blocks.CRAFTING_TABLE));
			b.set(2, 1, z, Builder.facing(s(Blocks.STONECUTTER), NORTH));
			for (int x = 3; x <= w - 3; x++) {
				b.set(x, 1, z, Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.X));
				if (x % 2 != 0)
					b.set(x, 2, z, Builder.axis(s(Blocks.SPRUCE_LOG), Direction.Axis.X));
			}
			return;
		}
		BlockState[] st = switch (k) {
			case GREENGROCER -> new BlockState[] {s(Blocks.BARREL), s(Blocks.HAY_BLOCK), s(Blocks.PUMPKIN), s(Blocks.BARREL)};
			case FISH -> new BlockState[] {s(Blocks.BARREL), s(Blocks.PACKED_ICE), s(Blocks.BARREL)};
			case TAILOR, CLOTH -> new BlockState[] {s(Blocks.WHITE_WOOL), s(Blocks.CHEST), s(Blocks.BROWN_WOOL)};
			case JEWELER, APOTHECARY, BOOKSHOP -> new BlockState[] {s(Blocks.CHEST), s(Blocks.BARREL), s(Blocks.BOOKSHELF)};
			default -> new BlockState[] {s(Blocks.BARREL), s(Blocks.CHEST), s(Blocks.BARREL), s(Blocks.HAY_BLOCK)};
		};
		for (int x = 1; x <= w - 3; x++) {
			b.set(x, 1, z, st[(x + r.nextInt(2)) % st.length]);
			if (x % 2 == 0)
				b.set(x, 2, z, s(Blocks.BARREL));
		}
	}

	private static BlockState counter(Kind k) {
		return switch (k) {
			case BAKERY, BOOKSHOP, TAILOR -> s(Blocks.SPRUCE_PLANKS);
			case BUTCHER -> Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.X);
			case APOTHECARY -> s(Blocks.DARK_OAK_PLANKS);
			case POTTERY -> s(Blocks.BRICKS);
			case FISH -> s(Blocks.PACKED_ICE);
			case JEWELER -> s(Blocks.POLISHED_DEEPSLATE);
			case ARMORY -> s(Blocks.SMOOTH_STONE);
			case CLOTH, SHOEMAKER, SADDLERY -> s(Blocks.DARK_OAK_PLANKS);
			default -> s(Blocks.BARREL);
		};
	}

	private static BlockState[] shelves(Kind k) {
		return switch (k) {
			case BAKERY -> new BlockState[] {s(Blocks.BARREL), s(MillMechanisms.FLOUR_SACK), s(Blocks.HAY_BLOCK)};
			case APOTHECARY -> new BlockState[] {s(Blocks.BOOKSHELF), s(Blocks.BARREL), net.mcreator.mythologyolenchik.decor.Retired.jug()};
			case GENERAL -> new BlockState[] {s(Blocks.BARREL), s(Blocks.CHEST), s(Blocks.COMPOSTER), s(Blocks.HAY_BLOCK)};
			case BUTCHER -> new BlockState[] {s(Blocks.BARREL), s(Blocks.SMOKER), s(Blocks.BARREL)};
			case TAILOR -> new BlockState[] {s(Blocks.RED_WOOL), s(Blocks.WHITE_WOOL), s(Blocks.BLUE_WOOL), s(Blocks.YELLOW_WOOL), s(Blocks.GREEN_WOOL)};
			case POTTERY -> new BlockState[] {s(Blocks.DECORATED_POT), net.mcreator.mythologyolenchik.decor.Retired.makitra(), s(Blocks.DECORATED_POT), net.mcreator.mythologyolenchik.decor.Retired.jug()};
			case CARPENTRY -> new BlockState[] {Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.X), s(Blocks.SPRUCE_PLANKS), Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.X)};
			case BOOKSHOP -> new BlockState[] {s(Blocks.BOOKSHELF), s(Blocks.CHISELED_BOOKSHELF), s(Blocks.BOOKSHELF)};
			case FISH -> new BlockState[] {s(Blocks.BARREL), s(Blocks.PACKED_ICE), s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3)};
			case GREENGROCER -> new BlockState[] {s(Blocks.MELON), s(Blocks.PUMPKIN), s(Blocks.COMPOSTER), s(Blocks.HAY_BLOCK), s(Blocks.BARREL)};
			case CLOTH -> new BlockState[] {s(Blocks.WHITE_WOOL), s(Blocks.LIGHT_GRAY_WOOL), s(Blocks.BROWN_WOOL), s(Blocks.BLACK_WOOL), s(Blocks.RED_WOOL)};
			case SHOEMAKER -> new BlockState[] {s(Blocks.BARREL), s(Blocks.SPRUCE_PLANKS), s(Blocks.CHEST)};
			case ARMORY -> new BlockState[] {s(Blocks.SMITHING_TABLE), s(Blocks.IRON_BLOCK), s(Blocks.BARREL)};
			case JEWELER -> new BlockState[] {s(Blocks.CHISELED_BOOKSHELF), s(Blocks.DARK_OAK_PLANKS), s(Blocks.AMETHYST_BLOCK)};
			case COOPERY -> new BlockState[] {s(Blocks.BARREL), s(Blocks.BARREL), Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.Y)};
			case SADDLERY -> new BlockState[] {s(Blocks.BARREL), s(Blocks.HAY_BLOCK), s(Blocks.CHEST)};
		};
	}

	private static Item[] goods(Kind k) {
		return switch (k) {
			case BAKERY -> new Item[] {Items.BREAD, Items.COOKIE, Items.PUMPKIN_PIE, Items.CAKE};
			case APOTHECARY -> new Item[] {Items.GLASS_BOTTLE, Items.HONEY_BOTTLE, Items.SWEET_BERRIES, Items.POPPY, Items.CORNFLOWER};
			case GENERAL -> new Item[] {Items.TORCH, Items.LEAD, Items.CANDLE, Items.IRON_SHOVEL, Items.BUCKET};
			case BUTCHER -> new Item[] {Items.PORKCHOP, Items.BEEF, Items.MUTTON, Items.CHICKEN, Items.RABBIT};
			case TAILOR -> new Item[] {Items.SHEARS, Items.STRING, Items.LEATHER_HELMET, Items.WHITE_BANNER};
			case POTTERY -> new Item[] {Items.CLAY_BALL, Items.BRICK, Items.FLOWER_POT};
			case CARPENTRY -> new Item[] {Items.IRON_AXE, Items.STICK, Items.OAK_BOAT, Items.SPRUCE_DOOR};
			case BOOKSHOP -> new Item[] {Items.BOOK, Items.WRITABLE_BOOK, Items.MAP, Items.FEATHER, Items.INK_SAC};
			case FISH -> new Item[] {Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.DRIED_KELP};
			case GREENGROCER -> new Item[] {Items.CARROT, Items.BEETROOT, Items.APPLE, Items.BROWN_MUSHROOM, Items.SWEET_BERRIES, Items.POTATO};
			case CLOTH -> new Item[] {Items.WHITE_WOOL, Items.STRING, Items.RED_DYE, Items.BLUE_DYE, Items.YELLOW_DYE};
			case SHOEMAKER -> new Item[] {Items.LEATHER_BOOTS, Items.LEATHER, Items.STRING, Items.RABBIT_HIDE};
			case ARMORY -> new Item[] {Items.IRON_SWORD, Items.SHIELD, Items.CROSSBOW, Items.IRON_HELMET, Items.CHAINMAIL_CHESTPLATE};
			case JEWELER -> new Item[] {Items.GOLD_NUGGET, Items.AMETHYST_SHARD, Items.EMERALD, Items.GOLD_INGOT, Items.LAPIS_LAZULI};
			case COOPERY -> new Item[] {Items.BARREL, Items.BUCKET, Items.IRON_AXE, Items.STICK};
			case SADDLERY -> new Item[] {Items.SADDLE, Items.LEAD, Items.LEATHER_HORSE_ARMOR, Items.LEATHER};
		};
	}

	private static BlockState onCounter(Kind k) {
		return switch (k) {
			case BAKERY -> s(Blocks.CAKE);
			case APOTHECARY -> s(Blocks.BREWING_STAND);
			case GENERAL -> s(Blocks.LANTERN);
			case BUTCHER -> s(Blocks.STONECUTTER);
			case TAILOR -> s(Blocks.WHITE_CARPET);
			case POTTERY -> s(Blocks.FLOWER_POT);
			case CARPENTRY -> s(Blocks.OAK_PRESSURE_PLATE);
			case BOOKSHOP -> Builder.facing(s(Blocks.LECTERN), NORTH);
			case FISH -> s(Blocks.BARREL);
			case GREENGROCER -> s(Blocks.MELON);
			case CLOTH -> s(Blocks.RED_CARPET);
			case SHOEMAKER -> s(Blocks.BROWN_CARPET);
			case ARMORY -> s(Blocks.ANVIL);
			case JEWELER -> s(Blocks.AMETHYST_CLUSTER);
			case COOPERY -> s(Blocks.BARREL);
			case SADDLERY -> s(Blocks.BROWN_CARPET);
		};
	}

	private static BlockState display(Kind k, int x) {
		return switch (k) {
			case BAKERY -> x % 2 == 0 ? s(Blocks.CAKE) : s(MillMechanisms.FLOUR_SACK);
			case APOTHECARY -> x % 2 == 0 ? s(Blocks.POTTED_FERN) : s(Blocks.POTTED_ALLIUM);
			case GENERAL -> x % 2 == 0 ? s(Blocks.BARREL) : s(Blocks.HAY_BLOCK);
			case BUTCHER -> s(Blocks.BARREL);
			case TAILOR -> x % 2 == 0 ? s(Blocks.RED_WOOL) : s(Blocks.YELLOW_WOOL);
			case POTTERY -> x % 2 == 0 ? s(Blocks.DECORATED_POT) : net.mcreator.mythologyolenchik.decor.Retired.makitra();
			case CARPENTRY -> Builder.facing(s(DecorBlocks.SKRYNIA), NORTH);
			case BOOKSHOP -> s(Blocks.BOOKSHELF);
			case FISH -> x % 2 == 0 ? s(Blocks.BARREL) : s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3);
			case GREENGROCER -> x % 3 == 0 ? s(Blocks.PUMPKIN) : x % 3 == 1 ? s(Blocks.MELON) : s(Blocks.HAY_BLOCK);
			case CLOTH -> x % 2 == 0 ? s(Blocks.BLUE_WOOL) : s(Blocks.WHITE_WOOL);
			case SHOEMAKER, SADDLERY -> Builder.facing(s(DecorBlocks.SKRYNIA), NORTH);
			case ARMORY -> s(Blocks.SMITHING_TABLE);
			case JEWELER -> s(Blocks.AMETHYST_BLOCK);
			case COOPERY -> s(Blocks.BARREL);
		};
	}

	/** Робоче місце крамаря за прилавком (ліва половина, біля задніх дверей лишаємо прохід). */
	private static void work(Builder b, Culture c, Kind k, int w, int z) {
		int x = 2, d = z + 2;
		if (z <= 3)
			return;
		switch (k) {
			case BAKERY -> {
				// стіл, де ліплять хліб (піч — у пекарні за перегородкою)
				b.set(x, 1, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
				b.set(x, 2, z, s(MillMechanisms.FLOUR_SACK));
			}
			case APOTHECARY -> {
				b.set(x, 1, z, Builder.facing(s(DecorBlocks.STUPA_DEREVIANA), NORTH));
				b.set(2, 3, d - 2, Builder.facing(s(DecorBlocks.SUSHYLKA), NORTH));
				if (w >= 6)
					b.set(3, 1, z, s(Blocks.WATER_CAULDRON).setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 2));
			}
			case GENERAL -> b.set(x, 1, z, s(Blocks.BARREL));
			case BUTCHER -> {
				b.set(x, 1, z, Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.Y));
				for (int xx = 2; xx <= w - 3; xx++)
					b.set(xx, 3, 3, s(Blocks.CHAIN));
			}
			case TAILOR -> {
				b.set(x, 1, z, Builder.facing(s(Blocks.LOOM), NORTH));
				if (w >= 6)
					b.set(3, 1, z, Builder.facing(s(DecorBlocks.KROSNA), NORTH));
				if (w >= 7)
				{
					b.set(w - 3, 1, z, Buildings.AIR);
					b.set(w - 3, 2, z, Buildings.AIR);
					mannequin(b, w - 3, 1, z);
				}
			}
			case POTTERY -> {
				b.set(x, 1, z, s(Blocks.STONECUTTER)); // гончарний круг
				if (w >= 6)
					b.set(3, 1, z, Builder.facing(s(Blocks.FURNACE), NORTH));
			}
			case CARPENTRY -> {
				b.set(x, 1, z, s(Blocks.CRAFTING_TABLE));
				if (w >= 6)
					b.set(3, 1, z, s(Blocks.GRINDSTONE));
			}
			case BOOKSHOP -> {
				b.set(x, 1, z, s(Blocks.CARTOGRAPHY_TABLE));
				if (w >= 6)
					b.set(3, 1, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
			}
			case FISH -> {
				b.set(x, 1, z, Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.Y)); // колода, де чистять рибу
				if (w >= 6)
					b.set(3, 1, z, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
			}
			case GREENGROCER -> b.set(x, 1, z, s(Blocks.COMPOSTER));
			case CLOTH -> {
				b.set(x, 1, z, Builder.facing(s(Blocks.LOOM), NORTH));
				if (w >= 6)
					b.set(3, 1, z, s(Blocks.CAULDRON)); // фарбувальний чан
			}
			case SHOEMAKER, SADDLERY -> {
				b.set(x, 1, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
				if (w >= 6)
					b.set(3, 1, z, Builder.facing(s(DecorBlocks.LAVA), NORTH));
			}
			case ARMORY -> {
				b.set(x, 1, z, s(Blocks.ANVIL));
				if (w >= 6)
					b.set(3, 1, z, s(Blocks.GRINDSTONE));
				if (w >= 7)
				{
					b.set(w - 3, 1, z, Buildings.AIR);
					b.set(w - 3, 2, z, Buildings.AIR);
					CityHalls.stand(b, w - 3, 1, z, Items.IRON_HELMET, Items.IRON_CHESTPLATE);
				}
			}
			case JEWELER -> {
				b.set(x, 1, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
				b.set(x, 2, z, s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
				if (w >= 6)
					b.set(3, 1, z, s(Blocks.BLAST_FURNACE));
			}
			case COOPERY -> {
				b.set(x, 1, z, s(Blocks.FLETCHING_TABLE));
				if (w >= 6)
					b.set(3, 1, z, s(Blocks.BARREL));
			}
		}
	}

	/** Вивіска (висяча табличка) з назвою крамниці — з обох боків. */
	static void sign(Builder b, int x, int y, int z, String text) {
		if (!b.inChunk(x, y, z))
			return;
		b.set(x, y, z, s(Blocks.SPRUCE_WALL_HANGING_SIGN).setValue(WallHangingSignBlock.FACING, EAST));
		// символ ремесла на стіні над вивіскою (або під нею, якщо згори навіс)
		Item sym = CityDecor.symbol(text);
		if (sym != Items.AIR && Culture.CITY.get())
			frame(b, x, b.inChunk(x, y + 1, z) && b.get(x, y + 1, z).isAir() ? y + 1 : y - 1, z, NORTH, sym);
		BlockPos p = b.world(x, y, z);
		if (b.level.getBlockEntity(p) instanceof SignBlockEntity be) {
			SignText t = new SignText().setMessage(1, Component.literal(text));
			if (be.hasLevel()) {
				be.setText(t, true);
				be.setText(t, false);
				be.setWaxed(true);
				return;
			}
			// під час генерації чанка в табличці ще немає світу: setText викликав би оновлення блока й падіння — пишемо через NBT
			CompoundTag tag = be.saveWithoutMetadata();
			SignText.DIRECT_CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, t).result().ifPresent(n -> {
				tag.put("front_text", n);
				tag.put("back_text", n.copy());
			});
			tag.putBoolean("is_waxed", true);
			be.load(tag);
		}
	}

	/** Рамка з товаром на стіні (закріплена: з неї не знімеш). */
	static void frame(Builder b, int x, int y, int z, Direction face, Item item) {
		if (!b.inChunk(x, y, z) || item == Items.AIR || !b.get(x, y, z).isAir())
			return;
		BlockPos p = b.world(x, y, z);
		ItemFrame f = new ItemFrame(b.level.getLevel(), p, b.dir(face));
		f.setItem(new ItemStack(item), false);
		CompoundTag t = f.saveWithoutId(new CompoundTag());
		t.putBoolean("Fixed", true);
		t.putBoolean("Invulnerable", true);
		f.load(t);
		b.level.addFreshEntity(f);
	}

	/** Кравецький манекен у фарбованому каптані. */
	private static void mannequin(Builder b, int x, int y, int z) {
		if (!b.inChunk(x, y, z))
			return;
		BlockPos p = b.world(x, y, z);
		ArmorStand a = new ArmorStand(b.level.getLevel(), p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		a.setYRot(b.dir(NORTH).toYRot());
		ItemStack coat = new ItemStack(Items.LEATHER_CHESTPLATE);
		((DyeableLeatherItem) Items.LEATHER_CHESTPLATE).setColor(coat, 0x8E2A2A);
		a.setItemSlot(EquipmentSlot.CHEST, coat);
		CompoundTag t = a.saveWithoutId(new CompoundTag());
		t.putInt("DisabledSlots", 4144959);
		t.putBoolean("Invulnerable", true);
		a.load(t);
		b.level.addFreshEntity(a);
	}
}
