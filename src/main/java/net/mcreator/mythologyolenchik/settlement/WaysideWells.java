package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;

final class WaysideWells {
	private WaysideWells() {}

	static void build(Builder b, CompoundTag data, WaysideSites.Site kind) {
		var wall = switch (kind) {
			case DOUBLE_BOTTOM, OLD_WINCH -> STONE_BRICKS;
			case TUG_WELL -> DARK_OAK_LOG;
			case SWINDLER_WELL -> ANDESITE;
			case DRY_WELL -> MOSSY_COBBLESTONE;
			default -> COBBLESTONE;
		};
		int bottom = kind == WaysideSites.Site.DRY_WELL ? -9 : -7;
		b.fill(-2, bottom - 1, -2, 2, bottom - 1, 2, wall.defaultBlockState());
		b.walls(-2, bottom, -2, 2, 1, 2, wall.defaultBlockState());
		b.air(-1, bottom, -1, 1, 2, 1);
		b.fill(1, bottom, 0, 1, 1, 0, Builder.facing(LADDER.defaultBlockState(), WEST));
		if (kind != WaysideSites.Site.DRY_WELL) {
			for (int x : new int[] {-2, 2})
				b.fill(x, 2, 0, x, 4, 0, (kind == WaysideSites.Site.SWINDLER_WELL ? OAK_LOG : SPRUCE_LOG).defaultBlockState());
			b.fill(-2, 3, 0, 2, 3, 0, Builder.axis(STRIPPED_SPRUCE_LOG.defaultBlockState(), Axis.X));
			b.set(0, 2, 0, CHAIN.defaultBlockState());
			if (kind == WaysideSites.Site.OLD_WINCH) {
				b.fill(-3, 4, -2, 3, 4, 2, DARK_OAK_PLANKS.defaultBlockState());
				b.set(2, 2, -1, LEVER.defaultBlockState());
				b.set(2, 2, 1, LIGHTNING_ROD.defaultBlockState().setValue(BlockStateProperties.FACING, SOUTH));
			} else {
				var material = kind == WaysideSites.Site.SWINDLER_WELL ? OAK_STAIRS : SPRUCE_STAIRS;
				for (int x = -3; x <= 3; x++) {
					for (int z : new int[] {-2, 2})
						b.set(x, 4, z, Builder.stairs(material.defaultBlockState(), z < 0 ? SOUTH : NORTH, false));
					b.set(x, 5, -1, Builder.stairs(material.defaultBlockState(), SOUTH, false));
					b.set(x, 5, 1, Builder.stairs(material.defaultBlockState(), NORTH, false));
					b.set(x, 6, 0, Builder.slab(SPRUCE_SLAB.defaultBlockState(), false));
				}
			}
		}
		b.set(0, 0, -3, wall.defaultBlockState());
		b.set(0, 1, -3, Builder.facing(GRINDSTONE.defaultBlockState(), NORTH));
		data.putLong("Control", b.world(0, 1, -3).asLong());
		switch (kind) {
			case DOUBLE_BOTTOM -> {
				b.set(0, bottom - 1, 0, Builder.facing(DARK_OAK_TRAPDOOR.defaultBlockState(), NORTH));
				b.fill(1, -12, 0, 1, bottom - 1, 0, Builder.facing(LADDER.defaultBlockState(), WEST));
				b.fill(2, -12, 0, 2, bottom - 1, 0, wall.defaultBlockState());
				b.air(0, -11, -1, 0, -9, 1);
				room(b, 0, -13, -1, 3, -10, -5);
				cache(b, 2, -12, -5, new ItemStack(Economy.silver, 2), new ItemStack(Items.COMPASS));
			}
			case PRISONER_WELL -> {
				boolean thief = Math.floorMod(data.getLong("At"), 4) == 0;
				WaysideResidents.add(b, data, thief ? "prison_thief" : "prisoner", thief ? "Втікач Левко" : "Мандрівник Павло", 0, -7, -1, 0, 1, -4);
				b.set(-1, bottom, 0, WATER.defaultBlockState());
			}
			case SWINDLER_WELL -> {
				b.air(-2, -7, 0, -2, -6, 0);
				b.set(-2, -6, 0, DARK_OAK_TRAPDOOR.defaultBlockState().setValue(BlockStateProperties.OPEN, true)
						.setValue(BlockStateProperties.HORIZONTAL_FACING, SOUTH));
				room(b, -3, -8, -1, -6, -5, 2);
				cache(b, -5, -7, 1, new ItemStack(Economy.copper, 24), new ItemStack(Items.PAPER).setHoverName(Component.literal("Список чужих підношень")));
				b.set(-5, -6, 1, LANTERN.defaultBlockState());
				WaysideResidents.add(b, data, "thief", "Лукавий Омелько", -4, -7, 0, -5, -7, 2);
				data.putLong("Secret", b.world(-5, -7, 1).asLong());
			}
			case DRY_WELL -> {
				b.door(0, -9, 2, SPRUCE_DOOR.defaultBlockState(), NORTH);
				room(b, -3, -10, 3, 3, -6, 7);
				cache(b, 2, -9, 6, new ItemStack(Items.POTATO, 7), new ItemStack(Items.DRIED_KELP, 4));
				b.set(-2, -9, 5, MOSS_BLOCK.defaultBlockState());
			}
			case OLD_WINCH -> {
				b.set(0, -7, 0, SPRUCE_PLANKS.defaultBlockState());
				cache(b, -1, -7, 0, new ItemStack(Items.IRON_INGOT, 4), new ItemStack(Items.CHAIN, 2));
				data.putInt("Platform", -7);
			}
			case TUG_WELL -> b.set(-1, bottom, -1, WATER.defaultBlockState());
			default -> throw new IllegalArgumentException(kind.id);
		}
	}

	private static void room(Builder b, int x1, int y1, int z1, int x2, int y2, int z2) {
		b.air(x1, y1 + 1, z1, x2, y2, z2);
		b.fill(x1, y1, z1, x2, y1, z2, TUFF.defaultBlockState());
		b.set(x2, y2 - 1, z2, WALL_TORCH.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, NORTH));
	}

	static void cache(Builder b, int x, int y, int z, ItemStack... contents) {
		b.set(x, y, z, BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, UP));
		if (b.level.getBlockEntity(b.world(x, y, z)) instanceof BarrelBlockEntity barrel)
			for (int i = 0; i < contents.length; i++)
				barrel.setItem(i, contents[i]);
	}

	static void use(ServerPlayer player, CompoundTag data, WaysideSites.Site kind, BlockPos control) {
		var level = player.serverLevel();
		var at = BlockPos.of(data.getLong("At"));
		switch (kind) {
			case DOUBLE_BOTTOM -> say(player, kind, "Відро б’ється об дерев’яне дно. У шахті є драбина. Що ж прикриває потемніла дошка?");
			case DRY_WELL -> say(player, kind, "Ланцюг бряжчить, а води нема. На дні видно двері.");
			case PRISONER_WELL -> ForestStory.show(player, null, kind.title, data.getBoolean("Freed") ? "Знизу вже тихо." : "Угорі хтось є? Зачепи повідець за ворот!",
					data.getBoolean("Freed") ? List.of(ForestStory.bye("Відійти.")) : List.of(new ForestStory.Opt("Опустити повідець", () -> {
						if (!near(player, control) || data.getBoolean("Freed") || !data.hasUUID("Prisoner")
								|| !(level.getEntity(data.getUUID("Prisoner")) instanceof SettlerEntity prisoner))
							return;
						if (!player.isHolding(Items.LEAD)) {
							say(player, kind, "У руці має бути повідець. У мене більше нічого немає.");
							return;
						}
						var exit = WaysideSites.stand(level, at.getX(), at.getZ() - 4);
						if (exit == null)
							return;
						prisoner.moveTo(exit, 0, 0);
						WaysideResidents.released(prisoner, exit, exit.north(2));
						data.putBoolean("Freed", true);
						SettlementData.get(level).changed();
						say(player, kind, "Ланцюг підіймається. Людина вже стоїть біля криниці.");
					}), ForestStory.bye("Піти по мотузку.")));
			case SWINDLER_WELL -> {
				long day = level.getDayTime() / 24000;
				var stash = level.getBlockEntity(BlockPos.of(data.getLong("Secret")));
				if (!(stash instanceof BarrelBlockEntity barrel)) {
					say(player, kind, "Тепер відро порожнє. Знизу видно лаз.");
					return;
				}
				if ((!data.contains("CoinDay") || data.getLong("CoinDay") != day) && barrel.getItem(0).is(Economy.copper)) {
					data.putLong("CoinDay", day);
					WaysideResidents.give(player, barrel.removeItem(0, 1));
					SettlementData.get(level).changed();
					say(player, kind, "У відрі мідяк. Придивися до бічних стін шахти.");
				} else say(player, kind, "Краєм ока бачиш, як у бічному лазі ворушиться гак.");
			}
			case OLD_WINCH -> winch(player, data, kind, control, at);
			case TUG_WELL -> tug(player, data, kind, control, at, 0);
			default -> {}
		}
	}

	private static void winch(ServerPlayer player, CompoundTag data, WaysideSites.Site site, BlockPos control, BlockPos at) {
		var level = player.serverLevel();
		if (!data.getBoolean("Repaired")) {
			ForestStory.show(player, null, site.title, "Вісь заіржавіла. Сміливо підклади залізо під підшипник.", List.of(
					new ForestStory.Opt("Полагодити залізним зливком", () -> {
						if (!near(player, control) || data.getBoolean("Repaired") || !player.getMainHandItem().is(Items.IRON_INGOT))
							return;
						player.getMainHandItem().shrink(1);
						data.putBoolean("Repaired", true);
						SettlementData.get(level).changed();
						level.playSound(null, control, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, .65F, .98F);
					}), ForestStory.bye("Повернуся з залізом.")));
			return;
		}
		int old = data.getInt("Platform");
		int next = old == -7 ? -1 : -7;
		BlockPos platform = at.offset(0, old, 0), destination = at.offset(0, next, 0);
		if (!level.getBlockState(platform).is(SPRUCE_PLANKS) || !level.isEmptyBlock(destination)) {
			say(player, site, "Платформа заклинила. Перевір шахту.");
			return;
		}
		level.setBlockAndUpdate(platform, AIR.defaultBlockState());
		level.setBlockAndUpdate(destination, SPRUCE_PLANKS.defaultBlockState());
		data.putInt("Platform", next);
		if (next == -1 && !data.getBoolean("RaisedLoad") && level.getBlockEntity(at.offset(-1, -7, 0)) instanceof BarrelBlockEntity barrel) {
			for (int i = 0; i < barrel.getContainerSize(); i++)
				if (!barrel.getItem(i).isEmpty())
					WaysideResidents.give(player, barrel.removeItem(i, barrel.getItem(i).getCount()));
			data.putBoolean("RaisedLoad", true);
		}
		SettlementData.get(level).changed();
		level.playSound(null, control, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .8F, .76F);
	}

	private static void tug(ServerPlayer player, CompoundTag data, WaysideSites.Site site, BlockPos control, BlockPos at, int round) {
		if (data.getBoolean("Pulled")) {
			say(player, site, "Цього разу мотузка йде легко.");
			return;
		}
		boolean slack = ((data.getLong("At") >>> round) & 1) != 0;
		ForestStory.show(player, null, site.title, slack ? "Внизу мотузка раптом ослабла." : "Мотузка напнулася. Щось завмерло внизу.",
				List.of(new ForestStory.Opt("Тягнути", () -> pull(player, data, site, control, at, round, slack)),
						new ForestStory.Opt("Послабити", () -> pull(player, data, site, control, at, round, !slack)),
						ForestStory.bye("Відпустити мотузку.")));
	}

	private static void pull(ServerPlayer player, CompoundTag data, WaysideSites.Site site, BlockPos control, BlockPos at, int round, boolean right) {
		if (!near(player, control) || data.getBoolean("Pulled"))
			return;
		var level = player.serverLevel();
		if (!right) {
			var floor = at.below(7).north();
			if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()
					&& level.getBlockState(floor.above()).getCollisionShape(level, floor.above()).isEmpty())
				player.teleportTo(floor.getX() + .5, floor.getY(), floor.getZ() + .5);
			player.displayClientMessage(Component.literal("Мотузка смикнулася. Шукайте драбину на східній стіні."), false);
			return;
		}
		if (round < 2) {
			tug(player, data, site, control, at, round + 1);
			return;
		}
		data.putBoolean("Pulled", true);
		SettlementData.get(level).changed();
		if ((at.asLong() & 1) == 0) {
			WaysideResidents.give(player, new ItemStack(Items.CLOCK).setHoverName(Component.literal("Годинник із криниці")));
			say(player, site, "З відра викотився загублений годинник.");
		} else {
			var frog = EntityType.FROG.create(level);
			var exit = WaysideSites.stand(level, at.getX(), at.getZ() - 4);
			if (frog != null && exit != null) {
				frog.moveTo(exit, 0, 0);
				level.addFreshEntity(frog);
			}
			say(player, site, "У відрі відсапується велика жаба.");
		}
	}

	static boolean near(ServerPlayer player, BlockPos pos) {
		return player.level().dimension() == net.minecraft.world.level.Level.OVERWORLD && pos.closerToCenterThan(player.position(), 5);
	}

	static void say(ServerPlayer player, WaysideSites.Site site, String text) {
		ForestStory.show(player, null, site.title, text, List.of(ForestStory.bye("Гаразд.")));
	}
}
