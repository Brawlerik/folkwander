package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestBird;
import net.mcreator.mythologyolenchik.forest.ForestContent;
import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class OwlHome {
	private static final String NAME = "Пані Сова";
	private static final String ORIGIN = "OwlHomeOrigin";
	private static final String LETTER = "OwlMissingLetter";
	private static final String BOOK = "OwlNotebook";

	private OwlHome() {}

	static void build(Builder b, CompoundTag site) {
		var bark = Blocks.DARK_OAK_LOG.defaultBlockState();
		var boards = Blocks.DARK_OAK_PLANKS.defaultBlockState();
		var leaves = Blocks.DARK_OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				if (Math.abs(x) + Math.abs(z) > 5)
					continue;
				b.foundation(x, -1, z, Blocks.ROOTED_DIRT.defaultBlockState());
				b.set(x, 0, z, boards);
				boolean wall = Math.abs(x) == 3 || Math.abs(z) == 3 || Math.abs(x) + Math.abs(z) == 5;
				if (wall)
					b.fill(x, 1, z, x, 9, z, bark);
				else
					b.air(x, 1, z, x, 9, z);
				b.set(x, 5, z, boards);
				b.set(x, 9, z, bark);
			}
		}
		GreatTree.crown(b, bark, leaves, 10, 17, b.world(0, 0, 0).asLong() * 31 + 7, 10, GreatTree.BROAD);
		for (Direction side : Direction.Plane.HORIZONTAL) {
			int dx = side.getStepX(), dz = side.getStepZ();
			for (int dist = 4; dist <= 6; dist++) {
				b.foundation(dx * dist, -1, dz * dist, Blocks.ROOTED_DIRT.defaultBlockState());
				b.set(dx * dist, 0, dz * dist, Builder.axis(bark, side.getAxis()));
				if (dist < 6 && side != Direction.NORTH)
					b.set(dx * dist, 1, dz * dist, Builder.axis(bark, side.getAxis()));
			}
		}
		b.door(0, 1, -3, Blocks.SPRUCE_DOOR.defaultBlockState(), Direction.NORTH);
		b.set(-2, 2, -3, Blocks.ORANGE_STAINED_GLASS_PANE.defaultBlockState());
		b.set(2, 2, -3, Blocks.YELLOW_STAINED_GLASS_PANE.defaultBlockState());
		b.set(1, 3, -4, hanging());
		b.set(1, 4, -4, Builder.axis(bark, Direction.Axis.Z));
		b.set(1, 4, -3, bark);
		b.fill(-2, 1, 2, 2, 8, 2, bark);
		b.fill(0, 1, 1, 0, 7, 1, Builder.facing(Blocks.LADDER.defaultBlockState(), Direction.NORTH));
		b.set(-2, 1, 0, Blocks.CRAFTING_TABLE.defaultBlockState());
		b.set(-2, 1, 1, Blocks.BOOKSHELF.defaultBlockState());
		b.set(2, 1, 0, Blocks.FLOWER_POT.defaultBlockState());
		b.set(2, 1, 1, Blocks.BARREL.defaultBlockState());
		b.set(-1, 4, -1, hanging());

		// The hollow above the entrance doubles as the owl's flight opening.
		b.air(0, 6, -3, 0, 7, -2);
		b.fill(-1, 6, -3, 1, 6, -3, Blocks.AIR.defaultBlockState());
		for (int side : new int[] {-1, 1})
			b.set(side, 7, -3, Blocks.BROWN_STAINED_GLASS_PANE.defaultBlockState());
		b.set(0, 8, -3, Builder.stairs(Blocks.DARK_OAK_STAIRS.defaultBlockState(), Direction.SOUTH, true));
		b.set(0, 5, -4, Builder.axis(bark, Direction.Axis.Z));
		b.set(0, 5, -5, Builder.axis(bark, Direction.Axis.Z));
		b.fill(-2, 6, -1, -2, 7, 1, Blocks.BOOKSHELF.defaultBlockState());
		b.set(-1, 6, 0, Builder.facing(Blocks.LECTERN.defaultBlockState(), Direction.EAST));
		b.set(2, 6, -1, Blocks.WHITE_CARPET.defaultBlockState());
		b.set(2, 6, 0, Blocks.WHITE_CARPET.defaultBlockState());
		b.set(1, 6, 1, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
		b.set(1, 8, -1, hanging());
		b.set(2, 6, 1, Builder.facing(Blocks.BARREL.defaultBlockState(), Direction.WEST));
		put(b, 2, 6, 1, souvenir(Items.BOOK, BOOK, "Зошит Пані Сови", b.world(0, 0, 0)));

		b.foundation(5, -1, 3, Blocks.ROOTED_DIRT.defaultBlockState());
		b.set(5, 0, 3, bark);
		b.set(5, 1, 3, Builder.facing(Blocks.BARREL.defaultBlockState(), Direction.UP));
		b.set(5, 2, 3, Blocks.MOSS_CARPET.defaultBlockState());
		put(b, 5, 1, 3, souvenir(Items.PAPER, LETTER, "Загублений лист Пані Сови", b.world(0, 0, 0)));

		if (b.level instanceof ServerLevel level) {
			ForestBird owl = ForestContent.bird.create(level);
			if (owl != null) {
				owl.settle(b.world(0, 0, 0));
				owl.moveTo(b.world(0, 6, -1), 180, 0);
				if (level.addFreshEntity(owl))
					site.putUUID("Actor", owl.getUUID());
			}
		}
	}

	private static void crown(Builder b, int cx, int cy, int cz, int radius, net.minecraft.world.level.block.state.BlockState leaves) {
		for (int x = -radius; x <= radius; x++)
			for (int z = -radius; z <= radius; z++)
				for (int y = -2; y <= 2; y++)
					if (x * x + z * z + 2 * y * y <= radius * radius + 1 && b.inChunk(cx + x, cy + y, cz + z)
							&& b.get(cx + x, cy + y, cz + z).isAir())
						b.set(cx + x, cy + y, cz + z, leaves);
	}

	private static net.minecraft.world.level.block.state.BlockState hanging() {
		return Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
	}

	private static ItemStack souvenir(net.minecraft.world.item.Item item, String flag, String title, BlockPos home) {
		ItemStack stack = new ItemStack(item).setHoverName(Component.literal(title));
		stack.getOrCreateTag().putBoolean(flag, true);
		stack.getOrCreateTag().putLong(ORIGIN, home.asLong());
		return stack;
	}

	private static void put(Builder b, int x, int y, int z, ItemStack stack) {
		if (b.level.getBlockEntity(b.world(x, y, z)) instanceof BarrelBlockEntity barrel)
			barrel.setItem(0, stack);
	}

	private static boolean tagged(ItemStack item, String flag, BlockPos home) {
		return item.hasTag() && item.getTag().getBoolean(flag) && item.getTag().getLong(ORIGIN) == home.asLong();
	}

	private static boolean notebookPresent(ServerLevel level, BlockPos home) {
		if (!(level.getBlockEntity(home.offset(2, 6, 1)) instanceof BarrelBlockEntity barrel))
			return false;
		for (int slot = 0; slot < barrel.getContainerSize(); slot++)
			if (tagged(barrel.getItem(slot), BOOK, home))
				return true;
		return false;
	}

	private static CompoundTag relation(CompoundTag site, ServerPlayer player) {
		if (!(site.get("Relations") instanceof CompoundTag))
			site.put("Relations", new CompoundTag());
		var relations = site.getCompound("Relations");
		String key = player.getUUID().toString();
		if (!relations.contains(key, Tag.TAG_COMPOUND))
			relations.put(key, new CompoundTag());
		return relations.getCompound(key);
	}

	public static void talk(ForestBird owl, ServerPlayer player) {
		BlockPos home = owl.home();
		var level = player.serverLevel();
		var site = WaysideSites.site(level, home, WaysideSites.Site.OWL_HOME);
		if (site == null || !site.hasUUID("Actor") || !site.getUUID("Actor").equals(owl.getUUID()))
			return;
		if (owl.roosting()) {
			owl.wakeBriefly();
			ForestStory.show(player, owl, NAME, "Хто це в таку рань? Сонце ще високо. Зайди, як стемніє.",
					List.of(ForestStory.bye("Пробачте, розбудив.")));
			return;
		}

		var relation = relation(site, player);
		var choices = new ArrayList<ForestStory.Opt>();
		ItemStack held = player.getMainHandItem();
		if (tagged(held, LETTER, home) && !site.getBoolean("LetterReturned"))
			choices.add(new ForestStory.Opt("Повернути загублений лист", () -> {
				if (!tagged(player.getMainHandItem(), LETTER, home) || site.getBoolean("LetterReturned"))
					return;
				player.getMainHandItem().shrink(1);
				site.putBoolean("LetterReturned", true);
				changeTrust(level, relation, 3);
				reply(player, owl, "О, моє листування! Ти вмієш поводитися з чужими паперами. Заходь іще.");
			}));
		else if (!site.getBoolean("LetterReturned"))
			choices.add(new ForestStory.Opt("Ви щось загубили?", () ->
					reply(player, owl, "Вітер вирвав листа з лап. Я бачила, як він упав до моховитого пня збоку від мого дерева. Принеси, якщо знайдеш.")));

		if (tagged(held, BOOK, home))
			choices.add(new ForestStory.Opt("Повернути зошит", () -> {
				if (!tagged(player.getMainHandItem(), BOOK, home)
						|| !(level.getBlockEntity(home.offset(2, 6, 1)) instanceof BarrelBlockEntity barrel)
						|| !barrel.getItem(0).isEmpty())
					return;
				barrel.setItem(0, player.getMainHandItem().split(1));
				relation.remove("Caught");
				changeTrust(level, relation, 1);
				reply(player, owl, "Поклади на місце. Я бачу кожну порожню полицю.");
			}));
		else if (held.is(Items.BOOK) || held.is(Items.WRITTEN_BOOK))
			choices.add(new ForestStory.Opt("Подарувати книжку з руки", () -> {
				var current = player.getMainHandItem();
				if (!current.is(Items.BOOK) && !current.is(Items.WRITTEN_BOOK) || tagged(current, BOOK, home))
					return;
				long day = level.getDayTime() / 24000;
				if (relation.contains("GiftDay") && relation.getLong("GiftDay") == day) {
					reply(player, owl, "На сьогодні досить. Я ще тієї книжки не дочитала.");
					return;
				}
				current.shrink(1);
				relation.putLong("GiftDay", day);
				changeTrust(level, relation, 1);
				reply(player, owl, "Дай-но гляну. Мабуть, поставлю її на верхню полицю.");
			}));

		choices.add(new ForestStory.Opt("Що видно згори?", () -> reply(player, owl, news(level, home))));
		choices.add(ForestStory.bye("Бувайте, пані Сово."));
		boolean taken = !notebookPresent(level, home);
		if (taken && tagged(held, BOOK, home) && !relation.getBoolean("Caught")) {
			relation.putBoolean("Caught", true);
			changeTrust(level, relation, -2);
		}
		String hello = taken ? "Мій зошит зник. Я пам’ятаю, де лишила кожну річ."
				: relation.getInt("Trust") >= 3 ? "Заходь, друже. Нарешті є з ким поговорити." : "Добрий вечір. Не чіпай полиць, там усе стоїть за порядком.";
		ForestStory.show(player, owl, NAME, hello, choices);
	}

	private static void changeTrust(ServerLevel level, CompoundTag relation, int amount) {
		relation.putInt("Trust", Math.max(-3, Math.min(6, relation.getInt("Trust") + amount)));
		SettlementData.get(level).changed();
	}

	private static void reply(ServerPlayer player, ForestBird owl, String text) {
		ForestStory.show(player, owl, NAME, text, List.of(new ForestStory.Opt("Ще одне питання", () -> talk(owl, player)), ForestStory.bye("Дякую.")));
	}

	private static String news(ServerLevel level, BlockPos home) {
		var nearest = SettlementData.get(level).all().stream().filter(s -> s.center.distSqr(home) < 1800 * 1800)
				.min(Comparator.comparingDouble(s -> s.center.distSqr(home))).orElse(null);
		var well = WaysideSites.nearest(level, home, WaysideSites.Site.DEVIL_WELL, 1000, site -> true);
		if (well != null) {
			var at = BlockPos.of(well.getLong("At"));
			return "Є стара криниця " + WaysideSites.direction(home, at) + ". Від мого дерева до неї приблизно "
					+ Math.round(Math.sqrt(home.distSqr(at))) + " кроків. Щось там іноді озивається.";
		}
		if (nearest != null)
			return "Летіла над селом " + nearest.name + ". Від мого дерева воно " + WaysideSites.direction(home, nearest.center)
					+ ", кроків за " + Math.round(Math.sqrt(home.distSqr(nearest.center))) + ".";
		return "Облетіла околиці й бачила самі крони. Щоб оглянути їх згори, вилізь до мого дупла.";
	}

	public static void deliver(ForestBird owl, ServerLevel level) {
		BlockPos home = owl.home();
		var site = WaysideSites.site(level, home, WaysideSites.Site.OWL_HOME);
		if (site == null)
			return;
		long day = level.getDayTime() / 24000;
		for (ServerPlayer player : level.players()) {
			if (player.isSpectator() || player.distanceToSqr(owl) > 100 || !owl.hasLineOfSight(player))
				continue;
			var relation = site.getCompound("Relations").getCompound(player.getUUID().toString());
			if (relation.getInt("Trust") < 3 || relation.contains("PostDay") && day - relation.getLong("PostDay") < 2)
				continue;
			ItemStack letter = new ItemStack(Items.PAPER).setHoverName(Component.literal("Звістка від Пані Сови"));
			String text = news(level, home);
			letter.getOrCreateTagElement("display").put("Lore", new net.minecraft.nbt.ListTag());
			letter.getTagElement("display").getList("Lore", Tag.TAG_STRING)
					.add(net.minecraft.nbt.StringTag.valueOf(Component.Serializer.toJson(Component.literal(text))));
			if (!player.getInventory().add(letter))
				player.drop(letter, false);
			relation.putLong("PostDay", day);
			SettlementData.get(level).changed();
			player.displayClientMessage(Component.literal("Пані Сова зронила тобі звістку."), false);
		}
	}
}
