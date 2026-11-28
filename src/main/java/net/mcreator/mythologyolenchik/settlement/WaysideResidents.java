package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class WaysideResidents {
	private static final String KEY = "WaysideResident";

	private WaysideResidents() {}

	static void add(Builder b, CompoundTag site, String role, String name, int x, int y, int z, int ox, int oy, int oz) {
		if (!(b.level instanceof ServerLevel level))
			return;
		var actor = SettlementContent.settler.create(level);
		if (actor == null)
			return;
		BlockPos home = b.world(x, y, z);
		var identity = new SettlementData.Settlement(-1, name, Culture.POLISSIA, home, 6);
		boolean small = role.startsWith("tiny");
		actor.setup(identity, -1, Profession.FARMER, role.equals("sister") || role.equals("tiny2"), small,
				name, Math.floorMod(name.hashCode(), 5), 0);
		actor.setElder(role.equals("hermit"));
		actor.moveTo(home, 180, 0);
		var tag = new CompoundTag();
		tag.putString("Role", role);
		tag.putLong("Home", home.asLong());
		tag.putLong("Outside", b.world(ox, oy, oz).asLong());
		tag.putLong("Site", site.getLong("At"));
		actor.getPersistentData().put(KEY, tag);
		if (level.addFreshEntity(actor) && role.startsWith("prison"))
			site.putUUID("Prisoner", actor.getUUID());
	}

	static boolean owns(SettlerEntity actor) {
		return actor.getPersistentData().contains(KEY);
	}

	static void released(SettlerEntity actor, BlockPos home, BlockPos outside) {
		var tag = actor.getPersistentData().getCompound(KEY);
		tag.putString("Role", "freed_" + tag.getString("Role"));
		tag.putLong("Home", home.asLong());
		tag.putLong("Outside", outside.asLong());
	}

	static void tick(SettlerEntity actor, ServerLevel level) {
		var tag = actor.getPersistentData().getCompound(KEY);
		String role = tag.getString("Role");
		if (role.startsWith("prison") || actor.tickCount % 80 != 5)
			return;
		BlockPos home = BlockPos.of(tag.getLong("Home")), outside = BlockPos.of(tag.getLong("Outside"));
		long hour = Math.floorMod(level.getDayTime(), 24000);
		boolean indoors = role.startsWith("smuggler") ? hour >= 1000 && hour < 13000 : hour > 12500;
		BlockPos target = indoors ? home : outside;
		if (!level.hasChunkAt(target))
			return;
		if (target.closerToCenterThan(actor.position(), 2)) {
			int dx = actor.getRandom().nextInt(5) - 2, dz = actor.getRandom().nextInt(5) - 2;
			var step = target.offset(dx, 0, dz);
			if (level.getBlockState(step.below()).isSolid() && level.getBlockState(step).isAir() && level.getBlockState(step.above()).isAir())
				target = step;
		}
		actor.getNavigation().moveTo(target.getX() + .5, target.getY(), target.getZ() + .5, .8);
	}

	static void talk(SettlerEntity actor, ServerPlayer player) {
		String role = actor.getPersistentData().getCompound(KEY).getString("Role");
		String name = actor.getName().getString();
		var hello = switch (role) {
			case "hermit" -> "З водою тут сутужно. Вдень ходжу до джерела, а під вечір вертаюся додому.";
			case "brother" -> "Я полагодив сходи. А сестра знову заставила їх своїми горщиками.";
			case "sister" -> "Скажи братові, що його дим іде просто у моє вікно. Два входи зробили, а спокою все одно нема.";
			case "tiny1", "tiny2", "tiny3" -> "Вітаємо! До верхніх кімнат іди пішки й бережи голову. Тут двері нашого розміру.";
			case "prisoner", "prison_thief" -> "Підкинь повідець через ворот! Сам я по слизькому камінню не видеруся.";
			case "freed_prison_thief" -> "Обіцяв віддати тобі половину з того, що мав. Мав один мідяк. Ось він.";
			case "freed_prisoner" -> "Дякую, добрий чоловіче. Перехилився по відро й ноги пішли з-під мене.";
			case "smuggler1", "smuggler2" -> "Побачив нашу печеру? Гаразд. Я продам дещо, якщо тямитимеш тримати язик за зубами.";
			case "thief" -> "Чужі речі не чіпай. Ти й так уже знаєш про потайний хід.";
			default -> "Здоров був. Я тут живу й знаю всі стежки довкола.";
		};
		var opts = new java.util.ArrayList<ForestStory.Opt>();
		if (role.startsWith("smuggler")) {
			opts.add(new ForestStory.Opt("Купити червоний пил за срібняк", () -> {
				if (player.distanceToSqr(actor) > 25 || actor.getPersistentData().getBoolean("WaysideTraded") || !Economy.pay(player, 10))
					return;
				actor.getPersistentData().putBoolean("WaysideTraded", true);
				give(player, new ItemStack(Items.REDSTONE, 8));
			}));
		}
		if (role.startsWith("freed_")) {
			opts.add(new ForestStory.Opt("Спитати про винагороду", () -> {
				if (player.distanceToSqr(actor) > 25 || actor.getPersistentData().getBoolean("WaysideRewarded"))
					return;
				actor.getPersistentData().putBoolean("WaysideRewarded", true);
				Economy.award(player, role.endsWith("thief") ? 1 : 12);
			}));
		}
		if (role.equals("brother") || role.equals("sister")) {
			opts.add(new ForestStory.Opt("Запропонувати спільний порядок", () -> {
				if (player.distanceToSqr(actor) > 25)
					return;
				actor.getPersistentData().putBoolean("WaysidePeace", true);
				ForestStory.show(player, actor, name, "По черзі біля печі, а на сходах нічого не лишаємо? Добре, спробуємо.", List.of(ForestStory.bye("Домовились.")));
			}));
			if (actor.getPersistentData().getBoolean("WaysidePeace"))
				hello = "За новим порядком сходи вже два дні вільні. Дякую, що розсудив нас.";
		}
		opts.add(ForestStory.bye("Бувай."));
		ForestStory.show(player, actor, name, hello, opts);
	}

	static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack))
			player.drop(stack, false);
	}
}
