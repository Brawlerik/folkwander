package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.util.RandomSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import static net.minecraft.core.Direction.*;

/**
 * Решта громадських місць міста (за планом автора): судова палата, поштова станція, заїжджий двір із кімнатами, шпиталь,
 * книгозбірня з галереєю, цвинтар із каплицею, дім війта, торговий дім, дім ігор, ляльковий театр (вертеп), міський сад і
 * криниця. Рамка — як у Buildings: (0,0,0) — кут будівлі, z = 0 — фасад, вулиця — при z &lt; 0.
 */
public final class CityPublic {
	private CityPublic() {
	}

	static boolean is(BuildingType t) {
		return switch (t) {
			case COURTHOUSE, POST_OFFICE, INN, HOSPITAL, LIBRARY, CEMETERY, MAYOR_HOUSE, TRADING_HOUSE, GAMEHOUSE, THEATRE, PARK, CITY_WELL, GUILD_HALL -> true;
			default -> false;
		};
	}

	/** Відкриті ділянки (без стін і дверей). */
	static boolean open(BuildingType t) {
		return t == BuildingType.CEMETERY || t == BuildingType.THEATRE || t == BuildingType.PARK || t == BuildingType.CITY_WELL;
	}

	static void build(Builder b, Culture c, BuildingType t, int w, int d, RandomSource r) {
		switch (t) {
			case COURTHOUSE -> courthouse(b, c, w, d, r);
			case POST_OFFICE -> postOffice(b, c, w, d, r);
			case INN -> inn(b, c, w, d, r);
			case HOSPITAL -> hospital(b, c, w, d, r);
			case LIBRARY -> library(b, c, w, d, r);
			case CEMETERY -> cemetery(b, c, w, d, r);
			case MAYOR_HOUSE -> mayorHouse(b, c, w, d, r);
			case TRADING_HOUSE -> tradingHouse(b, c, w, d, r);
			case GAMEHOUSE -> gameHouse(b, c, w, d, r);
			case THEATRE -> theatre(b, c, w, d, r);
			case PARK -> park(b, c, w, d, r);
			case CITY_WELL -> well(b, c, w, d, r);
			case GUILD_HALL -> guildHall(b, c, w, d, r);
			default -> {
			}
		}
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private static BlockState plaster(Culture c) {
		return s(c == Culture.TATAR ? Blocks.SMOOTH_SANDSTONE : Blocks.WHITE_TERRACOTTA);
	}

	/** Карниз і вальмовий дах над коробкою w×d з верхом стін E. */
	private static void hipRoof(Builder b, int w, int d, int E, BlockState stairs, BlockState slab) {
		for (int x = -1; x <= w; x++) {
			b.set(x, E + 1, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), SOUTH, true));
			b.set(x, E + 1, d, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), NORTH, true));
		}
		for (int z = 0; z < d; z++) {
			b.set(-1, E + 1, z, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), EAST, true));
			b.set(w, E + 1, z, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), WEST, true));
		}
		Buildings.hip(b, stairs, slab, -1, -1, w, d, E + 2, null);
	}

	/** Відкрита ділянка: вирівняти, прибрати все над землею. */
	private static void ground(Builder b, int w, int d, BlockState top, int clear) {
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, s(Blocks.DIRT));
				b.set(x, 0, z, top);
				for (int y = 1; y <= clear; y++)
					b.set(x, y, z, Buildings.AIR);
			}
	}

	private static void table(Builder b, int x, int y, int z, Direction chairs) {
		b.set(x, y, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
		if (chairs != null) {
			b.set(x + chairs.getStepX(), y, z + chairs.getStepZ(), Builder.facing(s(DecorBlocks.LAVA), chairs.getAxis() == Direction.Axis.X ? NORTH : EAST));
			b.set(x - chairs.getStepX(), y, z - chairs.getStepZ(), Builder.facing(s(DecorBlocks.LAVA), chairs.getAxis() == Direction.Axis.X ? NORTH : EAST));
		}
	}

	// ------------------------------------------------------------------ судова палата

	static void courthouse(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), plaster(c), s(Blocks.POLISHED_ANDESITE));
		CityHalls.windows(b, w, d, 2, true, cx - 1, cx + 1);
		hipRoof(b, w, d, E, s(Blocks.DEEPSLATE_TILE_STAIRS), s(Blocks.DEEPSLATE_TILE_SLAB));
		// портик: чотири колони й фронтон над входом
		for (int x : new int[] {cx - 3, cx - 1, cx + 1, cx + 3})
			for (int y = 1; y <= 3; y++)
				b.set(x, y, -2, s(Blocks.QUARTZ_PILLAR));
		for (int x = cx - 4; x <= cx + 4; x++) {
			b.set(x, 4, -2, s(Blocks.SMOOTH_QUARTZ_SLAB).setValue(BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
			b.set(x, 4, -1, s(Blocks.SMOOTH_QUARTZ_SLAB).setValue(BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
			b.set(x, 0, -2, s(Blocks.POLISHED_ANDESITE));
		}
		b.door(cx, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		CityShops.sign(b, cx + 2, 3, -1, "Судова палата");
		// поміст судді під задньою стіною, крісло й стіл, обабіч — лава свідків і лава підсудного за ґратами
		for (int x = cx - 2; x <= cx + 2; x++)
			for (int z = d - 3; z <= d - 2; z++)
				b.set(x, 1, z, Builder.slab(s(Blocks.DARK_OAK_SLAB), true));
		b.set(cx, 2, d - 2, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), NORTH, false));
		b.set(cx, 2, d - 3, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(cx - 1, 3, d - 3, s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
		if (c.ukrainian)
			b.set(cx, 3, d - 2, Buildings.holyIcon(b, cx, 3, d - 2, NORTH));
		b.set(cx - 4, 1, d - 4, Builder.facing(s(Blocks.LECTERN), EAST)); // свідок
		for (int z = d - 6; z <= d - 4; z++) {
			b.set(cx + 3, 1, z, s(Blocks.IRON_BARS));
			b.set(cx + 5, 1, z, s(Blocks.IRON_BARS));
		}
		b.set(cx + 4, 1, d - 6, s(Blocks.IRON_BARS));
		b.set(cx + 4, 1, d - 5, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		// писар суду
		b.set(2, 1, d - 3, Builder.facing(s(DecorBlocks.STIL), EAST));
		b.set(2, 1, d - 2, s(Blocks.BOOKSHELF));
		// лави для люду, прохід посередині
		for (int z = 2; z <= d - 7; z += 2)
			for (int x = 2; x < w - 2; x++)
				if (Math.abs(x - cx) > 1)
					b.set(x, 1, z, Builder.facing(s(DecorBlocks.LAVA), EAST));
		CityHalls.flight(b, w - 2, 0, 2);
		// нагорі — кімната судді й архів справ
		b.set(3, 5, d - 3, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(3, 5, d - 2, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), NORTH, false));
		for (int x = 1; x < w - 3; x++) {
			b.set(x, 5, 1, s(Blocks.BOOKSHELF));
			b.set(x, 6, 1, s(Blocks.CHISELED_BOOKSHELF));
		}
		b.chest(w - 4, 5, d - 2, NORTH, "minecraft:chests/village/village_cartographer");
		Buildings.carpet(b, cx, 5, cx, s(Blocks.RED_CARPET));
		for (int x : new int[] {3, cx, w - 4}) {
			CityHalls.lamp(b, x, 3, d / 2);
			CityHalls.lamp(b, x, 7, d / 2);
		}
	}

	static BlockPos judgeSeat(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2, 2, b.hz() + b.d() - 2);
	}

	/** Місця для люду на суді (лави). */
	static BlockPos courtSeat(SettlementData.Building b, int i) {
		int cx = b.w() / 2, rows = Math.max(1, (b.d() - 8) / 2 + 1);
		int x = 2 + Math.floorMod(i, b.w() - 4);
		if (Math.abs(x - cx) <= 1)
			x = cx + 2;
		return b.local(b.hx() + x, 1, b.hz() + 2 + 2 * (Math.floorMod(i / 7, rows)));
	}

	/** Де стоїть підсудний (за ґратами). */
	static BlockPos dock(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2 + 4, 1, b.hz() + b.d() - 5);
	}

	// ------------------------------------------------------------------ поштова станція

	static void postOffice(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 4, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.COBBLESTONE), plaster(c), Builder.axis(s(Blocks.SPRUCE_LOG), Direction.Axis.Y));
		CityHalls.windows(b, w, d, 1, false, cx - 1, cx + 1);
		CityHalls.ridge(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), plaster(c));
		b.door(cx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		CityShops.sign(b, cx + 1, 3, -1, "Пошта");
		// прилавок, дзвіночок, за ним — ячейки для листів і посилки
		for (int x = 1; x < w - 1; x++)
			if (x != w - 2)
				b.set(x, 1, 3, s(Blocks.SPRUCE_PLANKS));
		b.set(2, 2, 3, s(Blocks.BELL).setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.FLOOR));
		b.set(cx, 2, 3, s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
		for (int x = 1; x < w - 1; x++) {
			b.set(x, 1, d - 2, x % 2 == 0 ? s(Blocks.CHISELED_BOOKSHELF) : s(Blocks.BARREL));
			b.set(x, 2, d - 2, s(Blocks.CHISELED_BOOKSHELF));
		}
		b.set(1, 1, d - 3, s(Blocks.CHEST));
		CityShops.frame(b, 1, 2, 2, EAST, Items.GOAT_HORN);
		CityShops.frame(b, w - 2, 2, 2, WEST, Items.MAP);
		CityHalls.lamp(b, cx, 3, 2);
		CityHalls.lamp(b, cx, 3, d - 3);
		// коновʼязь збоку, при ній — кінь гінця
		for (int z = 0; z <= 3; z++)
			b.set(w + 1, 1, z, s(Blocks.SPRUCE_FENCE));
		CityHalls.horse(b, w, 1, 2);
	}

	static BlockPos postmaster(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2, 1, b.hz() + 4);
	}

	// ------------------------------------------------------------------ заїжджий двір

	static void inn(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.COBBLESTONE), s(Blocks.SPRUCE_PLANKS), Builder.axis(s(Blocks.DARK_OAK_LOG), Direction.Axis.Y));
		CityHalls.windows(b, w, d, 2, false, cx - 1, cx + 1);
		CityHalls.ridge(b, w, d, E, s(DecorBlocks.SHINGLES_STAIRS), s(DecorBlocks.SHINGLES_SLAB), s(Blocks.SPRUCE_PLANKS));
		b.door(cx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		CityShops.sign(b, cx + 1, 3, -1, "Заїжджий двір");
		// зала: столи з лавами, шинквас із діжками, камін
		for (int x = 3; x <= w - 5; x += 4)
			for (int z = 3; z <= d - 4; z += 3)
				if (Math.abs(x - cx) > 1)
					table(b, x, 1, z, EAST);
		for (int z = d - 4; z <= d - 2; z++)
			b.set(w - 4, 1, z, z == d - 4 ? s(Blocks.SPRUCE_PLANKS) : s(Blocks.BARREL));
		for (int x = w - 4; x <= w - 2; x++)
			b.set(x, 1, d - 5, s(Blocks.SPRUCE_PLANKS));
		b.set(w - 2, 1, d - 2, s(Blocks.BARREL));
		b.set(w - 3, 2, d - 5, s(Blocks.LANTERN));
		b.set(w - 2, 2, d - 5, Items.GLASS_BOTTLE == null ? Buildings.AIR : s(Blocks.FLOWER_POT));
		b.set(1, 1, d - 4, s(Blocks.CAMPFIRE));
		b.set(1, 1, d - 5, s(Blocks.COBBLESTONE));
		b.set(1, 1, d - 3, s(Blocks.COBBLESTONE));
		for (int y = 2; y <= E + d / 2 + 2; y++)
			b.set(1, y, d - 4, s(Blocks.COBBLESTONE));
		b.set(2, 1, d - 2, Builder.facing(s(Blocks.SMOKER), NORTH));
		CityHalls.flight(b, 1, 0, 2);
		// нагорі — коридор і кімнати для подорожніх
		int y = 5;
		for (int x = 1; x < w - 1; x++)
			for (int yy = y; yy < E; yy++) {
				b.set(x, yy, 5, s(Blocks.SPRUCE_PLANKS));
				b.set(x, yy, 7, s(Blocks.SPRUCE_PLANKS));
			}
		for (int xw : new int[] {5, 10})
			if (xw < w - 1)
				for (int yy = y; yy < E; yy++) {
					for (int z = 1; z <= 4; z++)
						b.set(xw, yy, z, s(Blocks.SPRUCE_PLANKS));
					for (int z = 8; z < d - 1; z++)
						b.set(xw, yy, z, s(Blocks.SPRUCE_PLANKS));
				}
		// прохід від сходів у коридор
		b.set(1, y, 5, Buildings.AIR);
		b.set(1, y + 1, 5, Buildings.AIR);
		int[] rooms = {7, 12};
		for (int rx : rooms)
			if (rx < w - 1) {
				b.door(rx, y, 5, s(Blocks.SPRUCE_DOOR), SOUTH);
				b.bed(rx, y, 3, s(Blocks.RED_BED), NORTH);
				b.set(rx + 1, y, 1, Builder.facing(s(Blocks.CHEST), SOUTH));
			}
		for (int rx : new int[] {2, 7, 12})
			if (rx < w - 1) {
				b.door(rx + 1, y, 7, s(Blocks.SPRUCE_DOOR), NORTH);
				b.bed(rx, y, d - 2, s(Blocks.BROWN_BED), EAST);
			}
		for (int x = 2; x < w - 1; x += 4)
			CityHalls.lamp(b, x, 7, 6);
		CityHalls.lamp(b, cx, 3, 4);
		CityHalls.lamp(b, cx, 3, d - 3);
		// коновʼязь і поїлка перед двором
		for (int x = w; x <= w + 2; x++)
			b.set(x, 1, 1, s(Blocks.SPRUCE_FENCE));
		b.set(w + 1, 1, 3, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
	}

	static BlockPos innkeeper(SettlementData.Building b) {
		return b.local(b.hx() + b.w() - 3, 1, b.hz() + b.d() - 3);
	}

	/** Місце за столом у залі. */
	static BlockPos innSeat(SettlementData.Building b, int i) {
		int k = Math.floorMod(i, 4);
		return b.local(b.hx() + 3 + (k % 2) * 8 + 1, 1, b.hz() + 3 + (k / 2) * 3);
	}

	// ------------------------------------------------------------------ шпиталь

	static void hospital(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 4, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), plaster(c), s(Blocks.STONE_BRICKS));
		CityHalls.windows(b, w, d, 1, false, cx - 1, cx + 1);
		CityHalls.ridge(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), plaster(c));
		b.door(cx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		CityShops.sign(b, cx + 1, 3, -1, "Шпиталь");
		// палата: ліжка під задньою стіною, між ними — скрині з полотном
		for (int x = 1; x < w - 1; x += 2)
			if (x != cx)
				b.bed(x, 1, d - 3, s(Blocks.WHITE_BED), SOUTH);
		// лікарський кут: стіл, варильна стійка, казанок, трави сушаться
		b.set(w - 2, 1, 1, Builder.facing(s(DecorBlocks.STIL), WEST));
		b.set(w - 2, 2, 1, s(Blocks.BREWING_STAND));
		b.set(w - 3, 1, 1, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		b.set(1, 1, 1, Builder.facing(s(DecorBlocks.STUPA_DEREVIANA), EAST));
		b.set(1, 1, 2, s(Blocks.BARREL));
		b.set(1, 3, 2, Builder.facing(s(DecorBlocks.SUSHYLKA), EAST));
		CityShops.frame(b, w - 2, 3, 2, WEST, Items.GLASS_BOTTLE);
		CityShops.frame(b, w - 2, 3, 3, WEST, Items.HONEY_BOTTLE);
		if (c.ukrainian)
			b.set(cx, 3, d - 2, Buildings.holyIcon(b, cx, 3, d - 2, NORTH));
		CityHalls.lamp(b, cx - 3, 3, d / 2);
		CityHalls.lamp(b, cx + 3, 3, d / 2);
	}

	static BlockPos doctor(SettlementData.Building b) {
		return b.local(b.hx() + b.w() - 3, 1, b.hz() + 2);
	}

	/** Ліжко хворого в шпиталі. */
	static BlockPos ward(SettlementData.Building b, int i) {
		int n = Math.max(1, (b.w() - 2) / 2);
		int x = 1 + 2 * Math.floorMod(i, n);
		if (x == b.w() / 2)
			x += 2;
		return b.local(b.hx() + Math.min(x, b.w() - 2), 1, b.hz() + b.d() - 2);
	}

	// ------------------------------------------------------------------ книгозбірня

	static void library(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), plaster(c), s(Blocks.CHISELED_STONE_BRICKS));
		CityHalls.windows(b, w, d, 2, true, cx - 1, cx + 1);
		hipRoof(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB));
		b.door(cx, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		CityShops.sign(b, cx + 1, 3, -1, "Книгозбірня");
		// галерея на рівні другого поверху лише вздовж стін (3 завширшки), середина — висока зала
		for (int x = 1; x < w - 1; x++)
			for (int z = 1; z < d - 1; z++) {
				boolean gal = x <= 3 || x >= w - 4 || z >= d - 4;
				if (!gal) {
					b.set(x, 4, z, Buildings.AIR);
					continue;
				}
				boolean edge = (x == 3 || x == w - 4) && z < d - 4 || z == d - 4 && x > 3 && x < w - 4;
				if (edge)
					b.set(x, 5, z, s(Blocks.DARK_OAK_FENCE));
			}
		// полиці: унизу й на галереї попід стінами
		for (int z = 2; z < d - 1; z++) {
			for (int y : new int[] {1, 2, 5, 6}) {
				if (!(y <= 2 && z <= 5))
					b.set(w - 2, y, z, s(Blocks.BOOKSHELF));
				b.set(1, y, z, s(Blocks.BOOKSHELF));
			}
		}
		for (int x = 2; x < w - 2; x++)
			for (int y : new int[] {1, 2, 5, 6})
				b.set(x, y, d - 2, y == 2 || y == 6 ? s(Blocks.CHISELED_BOOKSHELF) : s(Blocks.BOOKSHELF));
		CityHalls.flight(b, w - 3, 0, 2);
		// читальня: столи, пюпітри, стіл з картами, свічки
		for (int z = 3; z <= d - 5; z += 2) {
			b.set(cx - 1, 1, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
			b.set(cx - 1, 2, z, s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
			b.set(cx - 2, 1, z, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		}
		b.set(cx + 1, 1, d - 5, s(Blocks.CARTOGRAPHY_TABLE));
		b.set(cx + 1, 1, 3, Builder.facing(s(Blocks.LECTERN), NORTH));
		b.set(2, 5, d - 3, Builder.facing(s(Blocks.LECTERN), EAST));
		for (int y = 6; y <= 7; y++)
			b.set(cx, y, d / 2, s(Blocks.CHAIN));
		b.set(cx, 5, d / 2, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
		CityHalls.lamp(b, 2, 7, 3);
		CityHalls.lamp(b, w - 3, 7, d - 3);
	}

	static BlockPos librarian(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2 + 1, 1, b.hz() + 4);
	}

	static BlockPos reader(SettlementData.Building b, int i) {
		int rows = Math.max(1, (b.d() - 7) / 2 + 1);
		return b.local(b.hx() + b.w() / 2 - 2, 1, b.hz() + 3 + 2 * Math.floorMod(i, rows));
	}

	// ------------------------------------------------------------------ цвинтар із каплицею

	static void cemetery(Builder b, Culture c, int w, int d, RandomSource r) {
		ground(b, w, d, s(Blocks.GRASS_BLOCK), 8);
		int cx = w / 2;
		boolean stone = c == Culture.PODILLIA || c == Culture.NORD || c == Culture.TATAR;
		// огорожа й брама
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				boolean edge = x == 0 || x == w - 1 || z == 0 || z == d - 1;
				if (!edge)
					continue;
				if (z == 0 && Math.abs(x - cx) <= 0)
					b.gate(x, 1, z, s(Blocks.SPRUCE_FENCE_GATE), NORTH);
				else
					b.set(x, 1, z, stone ? s(Blocks.MOSSY_COBBLESTONE_WALL) : s(Blocks.SPRUCE_FENCE));
			}
		// стежка до каплиці
		int cz0 = d - 7;
		for (int z = 0; z < cz0; z++)
			b.set(cx, 0, z, s(Blocks.GRAVEL));
		// могили рядами обабіч стежки
		for (int x = 2; x < w - 2; x += 2) {
			if (Math.abs(x - cx) <= 1)
				continue;
			for (int z = 2; z < d - 2; z += 3) {
				if (z >= cz0 - 1 && Math.abs(x - cx) <= 4)
					continue;
				if (Buildings.noise(x, z, 401) % 5 == 0)
					continue;
				b.set(x, 0, z, s(Blocks.PODZOL));
				b.set(x, 0, z + 1, s(Blocks.COARSE_DIRT));
				BlockState mark = c == Culture.TATAR ? s(Blocks.COBBLESTONE_WALL)
						: Buildings.noise(x, z, 402) % 3 == 0 ? s(Blocks.MOSSY_COBBLESTONE_WALL) : s(DecorBlocks.KHREST);
				b.set(x, 1, z, mark);
				if (Buildings.noise(x, z, 403) % 4 == 0)
					b.set(x, 1, z + 1, s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
				else if (Buildings.noise(x, z, 404) % 3 == 0)
					b.set(x, 1, z + 1, s(Blocks.POPPY));
			}
		}
		// каплиця: 5×6 кам'яна, з дзвіночком над входом і хрестом
		int x0 = cx - 2, x1 = cx + 2, z1 = d - 2;
		for (int x = x0; x <= x1; x++)
			for (int z = cz0; z <= z1; z++) {
				b.set(x, 0, z, s(Blocks.STONE_BRICKS));
				boolean edge = x == x0 || x == x1 || z == cz0 || z == z1;
				for (int y = 1; y <= 4; y++)
					b.set(x, y, z, edge ? (y == 1 ? s(Blocks.COBBLESTONE) : plaster(c)) : Buildings.AIR);
			}
		b.door(cx, 1, cz0, s(Blocks.SPRUCE_DOOR), NORTH);
		b.set(x0, 2, cz0 + 2, s(Blocks.GLASS_PANE));
		b.set(x1, 2, cz0 + 2, s(Blocks.GLASS_PANE));
		Buildings.hip(b, s(DecorBlocks.SHINGLES_STAIRS), s(DecorBlocks.SHINGLES_SLAB), x0 - 1, cz0 - 1, x1 + 1, z1 + 1, 5, null);
		b.set(cx, 4, cz0 - 1, s(Blocks.BELL).setValue(BlockStateProperties.BELL_ATTACHMENT, BellAttachType.SINGLE_WALL)
				.setValue(BlockStateProperties.HORIZONTAL_FACING, NORTH));
		if (c != Culture.TATAR) {
			b.set(cx, 9, (cz0 + z1) / 2, s(DecorBlocks.ZOLOTYI_KHREST));
			if (c.ukrainian)
				b.set(cx, 3, z1 - 1, Buildings.holyIcon(b, cx, 3, z1 - 1, NORTH));
		}
		b.set(cx, 1, z1 - 1, Builder.facing(s(Blocks.LECTERN), NORTH));
		b.set(cx - 1, 1, z1 - 1, s(Blocks.CANDLE).setValue(BlockStateProperties.CANDLES, 3).setValue(BlockStateProperties.LIT, true));
		b.set(cx + 1, 1, z1 - 1, s(Blocks.CANDLE).setValue(BlockStateProperties.CANDLES, 3).setValue(BlockStateProperties.LIT, true));
		// хата гробаря — повітка з лопатою й лавою
		b.set(1, 1, d - 2, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		b.set(2, 1, d - 2, s(Blocks.BARREL));
		b.set(1, 2, d - 2, Buildings.AIR);
		// дерева-верби в кутах
		tree(b, 2, 1, 1 + 1, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
		tree(b, w - 3, 1, 2, Blocks.SPRUCE_LOG, Blocks.SPRUCE_LEAVES);
	}

	static BlockPos gravedigger(SettlementData.Building b) {
		return b.local(b.hx() + 2, 1, b.hz() + b.d() - 3);
	}

	/** Біля могили (відвідати, прибрати). */
	static BlockPos grave(SettlementData.Building b, int i) {
		int n = Math.max(1, (b.w() - 4) / 2);
		int x = 2 + 2 * Math.floorMod(i, n);
		if (Math.abs(x - b.w() / 2) <= 1)
			x += 3;
		return b.local(b.hx() + Math.min(x, b.w() - 3) + 1, 1, b.hz() + 3 + 3 * Math.floorMod(i / n, Math.max(1, (b.d() - 9) / 3)));
	}

	static void tree(Builder b, int x, int y, int z, Block log, Block leaves) {
		BlockState lv = s(leaves).setValue(BlockStateProperties.PERSISTENT, true);
		for (int k = 0; k < 4; k++)
			b.set(x, y + k, z, s(log));
		for (int dx = -2; dx <= 2; dx++)
			for (int dz = -2; dz <= 2; dz++)
				for (int dy = 2; dy <= 5; dy++) {
					int rr = dy >= 5 ? 1 : 2;
					if (Math.abs(dx) > rr || Math.abs(dz) > rr || Math.abs(dx) == 2 && Math.abs(dz) == 2)
						continue;
					if (dx == 0 && dz == 0 && dy < 4)
						continue;
					if (b.get(x + dx, y + dy, z + dz).isAir())
						b.set(x + dx, y + dy, z + dz, lv);
				}
	}

	// ------------------------------------------------------------------ дім війта

	static void mayorHouse(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		boolean ua = c.ukrainian;
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), plaster(c), s(Blocks.CHISELED_STONE_BRICKS));
		CityHalls.windows(b, w, d, 2, true, cx - 1, cx + 1);
		hipRoof(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB));
		// ґанок з колонами й балконом над ним
		for (int x : new int[] {cx - 2, cx + 2})
			for (int y = 1; y <= 3; y++)
				b.set(x, y, -2, s(Blocks.STONE_BRICK_WALL));
		for (int x = cx - 2; x <= cx + 2; x++) {
			b.set(x, 4, -1, s(Blocks.STONE_BRICK_SLAB).setValue(BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
			b.set(x, 4, -2, s(Blocks.STONE_BRICK_SLAB).setValue(BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
			b.set(x, 5, -2, s(Blocks.DARK_OAK_FENCE));
		}
		b.door(cx, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		b.door(cx, 5, 0, s(Blocks.DARK_OAK_DOOR), NORTH); // вихід на балкон
		// світлиця: довгий стіл, мисник, кахляна піч
		for (int x = cx - 2; x <= cx + 2; x++) {
			b.set(x, 1, d / 2, Builder.facing(s(DecorBlocks.STIL), NORTH));
			b.set(x, 1, d / 2 - 1, Builder.facing(s(DecorBlocks.LAVA), EAST));
			b.set(x, 1, d / 2 + 1, Builder.facing(s(DecorBlocks.LAVA), EAST));
		}
		Buildings.carpet(b, cx, 1, 2, s(ua ? DecorBlocks.KYLYM : Blocks.RED_CARPET));
		b.set(2, 1, d - 2, Builder.facing(s(DecorBlocks.MYSNYK), NORTH));
		b.set(w - 3, 1, d - 2, Builder.facing(s(Blocks.SMOKER), NORTH));
		b.set(w - 2, 1, d - 2, s(Blocks.BARREL));
		if (ua)
			b.set(cx, 3, d - 2, Buildings.holyIcon(b, cx, 3, d - 2, NORTH));
		CityHalls.flight(b, 1, 0, 2);
		// нагорі: спальня господарів, дитяча, кабінет
		int y = 5;
		b.bed(w - 3, y, d - 3, s(Blocks.RED_BED), SOUTH);
		b.bed(w - 4, y, d - 3, s(Blocks.RED_BED), SOUTH);
		b.bed(4, y, d - 3, s(Blocks.YELLOW_BED), SOUTH);
		b.bed(6, y, d - 3, s(Blocks.LIGHT_BLUE_BED), SOUTH);
		b.set(w - 2, y, 1, Builder.facing(s(DecorBlocks.SKRYNIA), WEST));
		b.set(w - 3, y, 2, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(w - 2, y, 3, s(Blocks.BOOKSHELF));
		b.set(w - 2, y + 1, 3, s(Blocks.BOOKSHELF));
		if (ua)
			b.set(5, y, d - 2, Builder.facing(s(DecorBlocks.KOLYSKA), NORTH));
		Buildings.carpet(b, cx, y, d / 2, s(ua ? DecorBlocks.KYLYM : Blocks.RED_CARPET));
		for (int x : new int[] {3, w - 4}) {
			CityHalls.lamp(b, x, 3, d / 2);
			CityHalls.lamp(b, x, 7, d / 2);
		}
		// садочок позаду — кілька кущів і лава
		for (int x = 1; x < w - 1; x += 3)
			b.set(x, 1, d + 1, s(Blocks.AZALEA));
		b.set(cx, 1, d + 1, Builder.facing(s(DecorBlocks.LAVA), EAST));
	}

	/** Ліжка в домі війта: 0, 1 — господарі, далі — діти. */
	static BlockPos mayorBed(SettlementData.Building b, int slot) {
		int[] xs = {b.w() - 3, b.w() - 4, 4, 6};
		return b.local(b.hx() + xs[Math.floorMod(slot, xs.length)], 5, b.hz() + b.d() - 2);
	}

	// ------------------------------------------------------------------ торговий дім

	static void tradingHouse(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), s(Blocks.BRICKS), s(Blocks.STONE_BRICKS));
		CityHalls.windows(b, w, d, 2, false, 2, cx + 1);
		CityHalls.ridge(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), s(Blocks.BRICKS));
		// широкі ворота для розвантаження
		CityHalls.portal(b, 2, 4, 0);
		b.door(cx + 1, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		CityShops.sign(b, cx + 2, 3, -1, "Торговий дім");
		// підйомник: балка з ланцюгом і діжкою над воротами
		b.set(3, E, -1, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), SOUTH, true));
		for (int y = E - 2; y < E; y++)
			b.set(3, y, -1, s(Blocks.CHAIN));
		b.set(3, E - 3, -1, s(Blocks.BARREL));
		b.door(3, 5, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		// склад ліворуч, контора праворуч
		for (int x = 1; x <= cx - 1; x++)
			for (int z = 3; z < d - 1; z++)
				if (x != 3)
					for (int y = 1; y <= 1 + Buildings.noise(x, z, 501) % 2; y++)
						b.set(x, y, z, Buildings.noise(x, z + y, 502) % 3 == 0 ? s(Blocks.CHEST) : Buildings.noise(x, z, 503) % 2 == 0 ? s(Blocks.BARREL) : Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
		b.set(cx + 2, 1, 3, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(cx + 2, 1, 4, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), NORTH, false));
		b.set(cx + 3, 1, 3, Builder.facing(s(Blocks.LECTERN), NORTH));
		b.set(cx + 1, 1, 2, s(Blocks.ANVIL)); // ваги — важать товар
		b.chest(w - 2, 1, d - 2, NORTH, "minecraft:chests/village/village_cartographer");
		CityHalls.flight(b, w - 2, 0, 2);
		// нагорі — кімната купця й склад цінного
		b.set(cx, 5, d - 3, s(Blocks.CARTOGRAPHY_TABLE));
		for (int x = 1; x < cx; x++)
			b.set(x, 5, d - 2, s(Blocks.BARREL));
		b.bed(cx + 2, 5, d - 3, s(Blocks.GREEN_BED), SOUTH);
		CityHalls.lamp(b, cx, 3, d / 2);
		CityHalls.lamp(b, 3, 3, d / 2);
		CityHalls.lamp(b, cx, 7, d / 2);
		// цехові полотнища купецьких братств на простінках другого поверху (непарні x — між вікнами)
		BlockPos o = b.world(0, 0, 0);
		int hung = 0;
		for (int x = w - 3; x >= 5 && hung < 2; x--)
			if (x % 2 == 1 && CityFacades.hang(b, x, 7, o, CityFacades.GUILD, 400 + x))
				hung++;
	}

	// ------------------------------------------------------------------ цеховий дім

	/**
	 * Цеховий дім: тут сходяться майстри цехів. На фасаді — полотнища цехів на простінках другого поверху, над входом —
	 * вивіска. Унизу — зала сходин: довгий стіл, крісло цехмістра, цехова скриня, статут на пюпітрі, на стіні — знаки
	 * ремесел у рамках. Нагорі — архів і скарбниця цехів.
	 */
	static void guildHall(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), s(c == Culture.TATAR ? Blocks.SMOOTH_SANDSTONE : Blocks.YELLOW_TERRACOTTA), s(Blocks.CHISELED_STONE_BRICKS));
		CityHalls.windows(b, w, d, 2, true, cx - 1, cx + 1);
		hipRoof(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB));
		// вхід у кам'яному порталі
		b.door(cx, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		b.set(cx, 3, 0, s(Blocks.CHISELED_STONE_BRICKS));
		b.set(cx - 1, 3, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), EAST, true));
		b.set(cx + 1, 3, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), WEST, true));
		CityShops.sign(b, cx + 2, 3, -1, "Цеховий дім");
		for (int x : new int[] {1, w - 2})
			b.set(x, 3, -1, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(NORTH));
		// цехові полотнища на простінках другого поверху (непарні x між вікнами), у кожного цеху свої барви
		BlockPos o = b.world(0, 0, 0);
		for (int x = 3; x <= w - 4; x += 2)
			CityFacades.hang(b, x, 7, o, CityFacades.GUILD, 410 + x);
		// зала сходин: довгий стіл із лавами, на чолі — крісло цехмістра, за ним — скриня й два полотнища
		int tz0 = 3, tz1 = d - 4;
		for (int z = tz0; z <= tz1; z++) {
			b.set(cx, 1, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
			b.set(cx - 1, 1, z, Builder.facing(s(DecorBlocks.LAVA), EAST));
			b.set(cx + 1, 1, z, Builder.facing(s(DecorBlocks.LAVA), WEST));
			if ((z - tz0) % 2 == 0)
				b.set(cx, 2, z, s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
		}
		b.set(cx, 1, tz1 + 1, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), NORTH, false));
		b.chest(cx - 1, 1, d - 2, NORTH, "minecraft:chests/village/village_weaponsmith");
		if (c.ukrainian)
			b.set(cx + 1, 1, d - 2, Builder.facing(s(DecorBlocks.SKRYNIA), NORTH));
		CityFacades.hangIn(b, cx - 2, 3, d - 2, NORTH, o, CityFacades.GUILD, 433);
		CityFacades.hangIn(b, cx + 2, 3, d - 2, NORTH, o, CityFacades.GUILD, 434);
		// статут цеху на пюпітрі біля входу
		b.set(cx - 3, 1, 2, Builder.facing(s(Blocks.LECTERN), EAST));
		// знаки ремесел у рамках на лівій стіні
		net.minecraft.world.item.Item[] crafts = {Items.SHEARS, Items.IRON_AXE, Items.LEATHER, Items.BRICK, Items.BREAD, Items.IRON_INGOT, Items.GOLD_NUGGET, Items.CLAY_BALL};
		int k = Math.floorMod(Buildings.noise(w, d, 611), crafts.length);
		for (int z = 2; z < d - 1; z++, k++)
			CityShops.frame(b, 1, 3, z, EAST, crafts[k % crafts.length]);
		CityHalls.flight(b, w - 2, 0, 2);
		// нагорі: архів цехових книг, стіл писаря, скарбниця
		int y = 5;
		for (int x = 1; x < w - 3; x++) {
			b.set(x, y, d - 2, x % 3 == 0 ? s(Blocks.CHISELED_BOOKSHELF) : s(Blocks.BOOKSHELF));
			b.set(x, y + 1, d - 2, s(Blocks.BOOKSHELF));
		}
		b.set(cx, y, 3, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(cx, y, 4, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), NORTH, false));
		b.set(cx - 1, y, 3, s(Blocks.LECTERN));
		b.chest(2, y, 2, SOUTH, "minecraft:chests/village/village_toolsmith");
		b.set(3, y, 2, s(Blocks.BARREL));
		CityHalls.lamp(b, cx, 3, d / 2);
		CityHalls.lamp(b, 3, 3, d / 2);
		CityHalls.lamp(b, w - 4, 3, d / 2);
		CityHalls.lamp(b, cx, 7, d / 2);
	}

	static BlockPos merchant(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2 + 2, 1, b.hz() + 4);
	}

	/** Де розвантажують вози (перед воротами). */
	static BlockPos unload(SettlementData.Building b) {
		return b.local(b.hx() + 3, 1, b.hz() - 1);
	}

	// ------------------------------------------------------------------ дім ігор

	static void gameHouse(Builder b, Culture c, int w, int d, RandomSource r) {
		// міська кам'яниця на два поверхи (раніше — сільська хата з колод, що випадала з вулиці): унизу зала з
		// гральними столами, нагорі — кімнати господаря
		int E = 8, cx = w / 2;
		CityHalls.shell(b, w, d, E, s(Blocks.STONE_BRICKS), plaster(c), s(Blocks.POLISHED_ANDESITE));
		CityHalls.windows(b, w, d, 2, true, cx - 1, cx + 1);
		for (int x = 0; x < w; x++) { // міжповерховий пояс
			b.set(x, 4, 0, s(Blocks.POLISHED_ANDESITE));
			b.set(x, 4, d - 1, s(Blocks.POLISHED_ANDESITE));
		}
		CityHalls.ridge(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), plaster(c));
		b.door(cx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		CityShops.sign(b, cx + 1, 3, -1, "Дім ігор");
		// столи з дошками: шахи (чорно-білі клітинки), «млин», кості; гравці — на лавах обабіч
		int[][] tables = {{2, 3}, {w - 3, 3}, {2, d - 3}, {w - 3, d - 3}};
		for (int i = 0; i < tables.length; i++) {
			int tx = tables[i][0], tz = tables[i][1];
			b.set(tx, 1, tz, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
			b.set(tx, 2, tz, s(i == 1 ? Blocks.GREEN_CARPET : (tx + tz) % 2 == 0 ? Blocks.BLACK_CARPET : Blocks.WHITE_CARPET));
			b.set(tx, 1, tz - 1, Builder.facing(s(DecorBlocks.LAVA), EAST));
			b.set(tx, 1, tz + 1, Builder.facing(s(DecorBlocks.LAVA), EAST));
		}
		// шинквас господаря
		for (int x = cx - 1; x <= cx + 1; x++)
			b.set(x, 1, d - 2, s(Blocks.BARREL));
		b.set(cx, 2, d - 2, s(Blocks.LANTERN));
		CityShops.frame(b, 1, 2, d / 2, EAST, Items.PAPER);
		CityShops.frame(b, w - 2, 2, d / 2, WEST, Items.BONE);
		CityHalls.lamp(b, 3, 3, d / 2);
		CityHalls.lamp(b, w - 4, 3, d / 2);
	}

	static BlockPos gamesmaster(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2, 1, b.hz() + b.d() - 3);
	}

	/** Місце гравця біля столу (двоє — один навпроти одного). */
	static BlockPos player(SettlementData.Building b, int i) {
		int[][] tables = {{2, 3}, {b.w() - 3, 3}, {2, b.d() - 3}, {b.w() - 3, b.d() - 3}};
		int[] t = tables[Math.floorMod(i / 2, 4)];
		return b.local(b.hx() + t[0], 1, b.hz() + t[1] + (i % 2 == 0 ? -1 : 1));
	}

	// ------------------------------------------------------------------ ляльковий театр (вертеп)

	static void theatre(Builder b, Culture c, int w, int d, RandomSource r) {
		boolean town = Culture.CITY.get();
		ground(b, w, d, town ? s(Blocks.POLISHED_ANDESITE) : s(Blocks.GRASS_BLOCK), 8);
		int cx = w / 2;
		// поміст і навіс над ним
		int z0 = d - 5;
		for (int x = 1; x < w - 1; x++)
			for (int z = z0; z < d - 1; z++)
				b.set(x, 1, z, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
		for (int x : new int[] {1, w - 2})
			for (int z : new int[] {z0, d - 2})
				for (int y = 2; y <= 5; y++)
					b.set(x, y, z, Builder.axis(s(Blocks.SPRUCE_LOG), Direction.Axis.Y));
		for (int x = 0; x < w; x++)
			for (int z = z0 - 1; z < d; z++)
				b.set(x, 6, z, Builder.slab(s(Blocks.RED_WOOL == null ? Blocks.SPRUCE_SLAB : Blocks.SPRUCE_SLAB), false));
		// скринька-вертеп: два яруси, завіси з червоного сукна, у віконці — ляльки
		for (int x = cx - 2; x <= cx + 2; x++)
			for (int y = 2; y <= 5; y++) {
				boolean side = x == cx - 2 || x == cx + 2;
				boolean hole = !side && (y == 3 || y == 5);
				b.set(x, y, d - 3, hole ? Buildings.AIR : side && (y == 3 || y == 5) ? s(Blocks.RED_WOOL) : s(Blocks.DARK_OAK_PLANKS));
			}
		b.set(cx, 2, d - 4, s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
		puppet(b, cx - 1, 3, d - 3, 0x2E4E9C);
		puppet(b, cx + 1, 3, d - 3, 0x9C2E2E);
		puppet(b, cx, 5, d - 3, 0xE0C060);
		// лави для глядачів
		for (int z = 2; z < z0 - 1; z += 2)
			for (int x = 2; x < w - 2; x++)
				if (x != cx)
					b.set(x, 1, z, Builder.facing(s(DecorBlocks.LAVA), EAST));
		if (!town)
			b.set(0, 0, 0, s(Blocks.GRASS_BLOCK));
		else
			theatreHall(b, c, w, d);
		CityShops.sign(b, 1, 2, -1, "Вертеп");
		b.set(1, 1, -1, s(Blocks.SPRUCE_FENCE));
		CityHalls.lamp(b, cx - 3, 5, z0);
		CityHalls.lamp(b, cx + 3, 5, z0);
	}

	/** Вертеп у мурах — під дахом: мурована зала на всю ділянку будівлі, двері посередині фасаду, вікна згори. */
	private static void theatreHall(Builder b, Culture c, int w, int d) {
		int E = 8, cx = w / 2;
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				if (!(x == 0 || x == w - 1 || z == 0 || z == d - 1))
					continue;
				b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
				for (int y = 1; y <= E; y++) {
					boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
					boolean window = y == 6 && !corner && (z == 0 || z == d - 1 ? x % 2 == 0 : z % 2 == 0);
					b.set(x, y, z, window ? s(Blocks.GLASS_PANE) : corner ? s(Blocks.POLISHED_ANDESITE) : y <= 4 ? s(Blocks.STONE_BRICKS) : plaster(c));
				}
			}
		// вхід: подвійні двері посередині фасаду
		b.set(cx, 1, 0, Buildings.AIR);
		b.set(cx, 2, 0, Buildings.AIR);
		b.door(cx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		CityHalls.ridge(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), plaster(c));
		CityHalls.lamp(b, 3, E - 1, d / 2);
		CityHalls.lamp(b, w - 4, E - 1, d / 2);
	}

	private static void puppet(Builder b, int x, int y, int z, int color) {
		if (!b.inChunk(x, y, z))
			return;
		BlockPos p = b.world(x, y, z);
		ArmorStand a = new ArmorStand(b.level.getLevel(), p.getX() + 0.5, p.getY() - 0.5, p.getZ() + 0.5);
		a.setYRot(b.dir(NORTH).toYRot());
		ItemStack coat = new ItemStack(Items.LEATHER_CHESTPLATE);
		((DyeableLeatherItem) Items.LEATHER_CHESTPLATE).setColor(coat, color);
		a.setItemSlot(EquipmentSlot.CHEST, coat);
		ItemStack hat = new ItemStack(Items.LEATHER_HELMET);
		((DyeableLeatherItem) Items.LEATHER_HELMET).setColor(hat, color ^ 0x404040);
		a.setItemSlot(EquipmentSlot.HEAD, hat);
		CompoundTag t = a.saveWithoutId(new CompoundTag());
		t.putBoolean("Small", true);
		t.putBoolean("NoBasePlate", true);
		t.putBoolean("ShowArms", true);
		t.putBoolean("NoGravity", true);
		t.putInt("DisabledSlots", 4144959);
		t.putBoolean("Invulnerable", true);
		a.load(t);
		b.level.addFreshEntity(a);
	}

	static BlockPos puppeteer(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2, 2, b.hz() + b.d() - 2);
	}

	static BlockPos audience(SettlementData.Building b, int i) {
		int n = Math.max(1, b.w() - 4), rows = Math.max(1, (b.d() - 8) / 2 + 1);
		int x = 2 + Math.floorMod(i, n);
		if (x == b.w() / 2)
			x++;
		return b.local(b.hx() + x, 1, b.hz() + 2 + 2 * Math.floorMod(i / n, rows));
	}

	// ------------------------------------------------------------------ міський сад

	static void park(Builder b, Culture c, int w, int d, RandomSource r) {
		ground(b, w, d, s(Blocks.GRASS_BLOCK), 9);
		int cx = w / 2, cz = d / 2;
		// живопліт довкола, входи з вулиці
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				boolean edge = x == 0 || x == w - 1 || z == d - 1 || z == 0;
				if (edge && !(z == 0 && Math.abs(x - cx) <= 1))
					b.set(x, 1, z, s(Blocks.AZALEA_LEAVES).setValue(BlockStateProperties.PERSISTENT, true));
			}
		// доріжки хрестом і по колу
		for (int z = 0; z < d - 1; z++)
			b.set(cx, 0, z, s(Blocks.GRAVEL));
		for (int x = 1; x < w - 1; x++)
			b.set(x, 0, cz, s(Blocks.GRAVEL));
		// альтанка посередині
		for (int x = cx - 1; x <= cx + 1; x++)
			for (int z = cz - 1; z <= cz + 1; z++) {
				b.set(x, 0, z, s(Blocks.SPRUCE_PLANKS));
				if (Math.abs(x - cx) == 1 && Math.abs(z - cz) == 1)
					for (int y = 1; y <= 3; y++)
						b.set(x, y, z, s(Blocks.SPRUCE_FENCE));
			}
		Buildings.hip(b, s(Blocks.SPRUCE_STAIRS), s(Blocks.SPRUCE_SLAB), cx - 2, cz - 2, cx + 2, cz + 2, 4, null);
		b.set(cx, 1, cz + 1, Builder.facing(s(DecorBlocks.LAVA), EAST));
		b.set(cx, 1, cz - 1, Buildings.AIR);
		// дерева, квіткові клумби, лави вздовж доріжок, ставочок
		int[][] trees = {{2, 2}, {w - 3, 2}, {2, d - 3}, {w - 3, d - 3}};
		Block[][] kinds = {{Blocks.OAK_LOG, Blocks.OAK_LEAVES}, {Blocks.BIRCH_LOG, Blocks.BIRCH_LEAVES}, {Blocks.CHERRY_LOG, Blocks.CHERRY_LEAVES}};
		for (int i = 0; i < trees.length; i++) {
			Block[] k = kinds[(i + Buildings.noise(w, d, 601)) % kinds.length];
			tree(b, trees[i][0], 1, trees[i][1], k[0], k[1]);
		}
		Block[] flowers = {Blocks.POPPY, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.ALLIUM, Blocks.DANDELION, Blocks.AZURE_BLUET};
		for (int x = 1; x < w - 1; x++)
			for (int z = 1; z < d - 1; z++) {
				if (x == cx || z == cz || Math.abs(x - cx) <= 2 && Math.abs(z - cz) <= 2 || !b.get(x, 1, z).isAir())
					continue;
				int n = Buildings.noise(x, z, 602);
				if (n % 4 == 0)
					b.set(x, 1, z, s(flowers[n / 4 % flowers.length]));
			}
		for (int z : new int[] {2, d - 3})
			for (int dx : new int[] {-1, 1})
				b.set(cx + dx, 1, z, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		for (int x = w - 5; x <= w - 4; x++)
			for (int z = cz + 2; z <= cz + 3; z++)
				b.set(x, 0, z, s(Blocks.WATER));
		b.set(w - 5, 1, cz + 2, s(Blocks.LILY_PAD));
		CityHalls.lamp(b, cx, 3, cz);
		for (int z : new int[] {1, d - 2})
			b.set(cx + 2, 1, z, s(Blocks.LANTERN));
	}

	/** Лава в саду (посидіти вдвох, погомоніти). */
	static BlockPos parkSeat(SettlementData.Building b, int i) {
		int cx = b.w() / 2;
		int[][] at = {{cx - 1, 2}, {cx + 1, 2}, {cx - 1, b.d() - 3}, {cx + 1, b.d() - 3}, {cx, b.d() / 2 + 1}};
		int[] p = at[Math.floorMod(i, at.length)];
		return b.local(b.hx() + p[0], 1, b.hz() + p[1]);
	}

	// ------------------------------------------------------------------ міська криниця

	static void well(Builder b, Culture c, int w, int d, RandomSource r) {
		ground(b, w, d, s(Blocks.COBBLESTONE), 6);
		int cx = w / 2, cz = d / 2;
		for (int x = cx - 1; x <= cx + 1; x++)
			for (int z = cz - 1; z <= cz + 1; z++) {
				boolean mid = x == cx && z == cz;
				for (int y = -3; y <= 0; y++)
					b.set(x, y, z, mid ? s(Blocks.WATER) : s(Blocks.STONE_BRICKS));
				if (!mid)
					b.set(x, 1, z, s(Blocks.STONE_BRICK_WALL));
			}
		for (int x : new int[] {cx - 1, cx + 1})
			for (int y = 2; y <= 3; y++)
				b.set(x, y, cz, s(Blocks.SPRUCE_FENCE));
		for (int x = cx - 2; x <= cx + 2; x++)
			for (int z = cz - 1; z <= cz + 1; z++)
				b.set(x, 4, z, z == cz ? Builder.slab(s(Blocks.SPRUCE_SLAB), false) : Builder.stairs(s(Blocks.SPRUCE_STAIRS), z < cz ? SOUTH : NORTH, false));
		b.set(cx, 3, cz, s(Blocks.CHAIN));
		b.set(cx, 2, cz, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
		b.set(cx - 2, 1, cz + 2, Builder.facing(s(DecorBlocks.LAVA), EAST));
		b.set(cx + 2, 1, cz - 2, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
	}

	/** Біля криниці — по воду й поговорити. */
	static BlockPos wellSpot(SettlementData.Building b, int i) {
		int cx = b.w() / 2, cz = b.d() / 2;
		int[][] at = {{cx, cz - 2}, {cx - 2, cz}, {cx + 2, cz}, {cx, cz + 2}};
		int[] p = at[Math.floorMod(i, at.length)];
		return b.local(b.hx() + p[0], 1, b.hz() + p[1]);
	}
}
