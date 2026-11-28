package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.util.RandomSource;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.decor.MillMechanisms;
import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import static net.minecraft.core.Direction.*;

/**
 * Громадські будівлі міста: ратуша з вежею (зала засідань, кабінет війта, канцелярія, архів, скарбниця, стіна оголошень),
 * казарма міської варти з в'язницею (вартівня, спальня, камери за ґратами, тренувальний двір) і склад.
 * Рамка — як у Buildings: (0,0,0) — кут будівлі, z = 0 — фасад.
 */
public final class CityHalls {
	private CityHalls() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	static void shell(Builder b, int w, int d, int E, BlockState ground, BlockState upper, BlockState quoin) {
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
				b.set(x, 0, z, s(Blocks.POLISHED_ANDESITE));
				for (int y = 1; y <= E + 12; y++)
					b.set(x, y, z, Buildings.AIR);
				boolean edge = x == 0 || x == w - 1 || z == 0 || z == d - 1;
				if (!edge)
					continue;
				for (int y = 1; y <= E; y++) {
					boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
					b.set(x, y, z, corner && quoin != null ? quoin : y <= 4 ? ground : upper);
				}
			}
		for (int k = 1; k * 4 <= E; k++)
			for (int x = 1; x < w - 1; x++)
				for (int z = 1; z < d - 1; z++)
					b.set(x, 4 * k, z, s(Blocks.SPRUCE_PLANKS));
	}

	/** Вікна по периметру: на кожному поверсі через блок (крім кутів і dверей). */
	static void windows(Builder b, int w, int d, int floors, boolean tall, int skipX0, int skipX1) {
		for (int k = 0; k < floors; k++) {
			int y = 4 * k + 2;
			for (int x = 2; x < w - 2; x += 2) {
				if (k == 0 && x >= skipX0 && x <= skipX1)
					continue;
				b.set(x, y, 0, s(Blocks.GLASS_PANE));
				b.set(x, y, d - 1, s(Blocks.GLASS_PANE));
				if (tall && k > 0) {
					b.set(x, y + 1, 0, s(Blocks.GLASS_PANE));
					b.set(x, y + 1, d - 1, s(Blocks.GLASS_PANE));
				}
			}
			for (int z = 2; z < d - 2; z += 2) {
				b.set(0, y, z, s(Blocks.GLASS_PANE));
				b.set(w - 1, y, z, s(Blocks.GLASS_PANE));
			}
		}
	}

	static void flight(Builder b, int x, int y0, int z0) {
		for (int i = 0; i < 4; i++) {
			b.set(x, y0 + 1 + i, z0 + i, Builder.stairs(s(Blocks.SPRUCE_STAIRS), SOUTH, false));
			for (int yy = y0 + 2 + i; yy <= y0 + 4 + i && yy <= y0 + 7; yy++)
				b.set(x, yy, z0 + i, Buildings.AIR);
		}
		for (int i = 0; i < 3; i++)
			b.set(x, y0 + 4, z0 + i, Buildings.AIR);
		b.set(x, y0 + 4, z0 + 3, Builder.stairs(s(Blocks.SPRUCE_STAIRS), SOUTH, false));
	}

	static void lamp(Builder b, int x, int y, int z) {
		if (b.get(x, y, z).isAir())
			b.set(x, y, z, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
	}

	// ------------------------------------------------------------------ ратуша

	/** Де працює писар ратуші. */
	static BlockPos clerkDesk(SettlementData.Building b) {
		return b.local(b.hx() + b.w() - 3, 1, b.hz() + 3);
	}

	static void townHall(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8, cx = w / 2;
		boolean ua = c.ukrainian;
		BlockState upper = s(c == Culture.TATAR ? Blocks.SMOOTH_SANDSTONE : Blocks.WHITE_TERRACOTTA);
		shell(b, w, d, E, s(Blocks.STONE_BRICKS), upper, s(Blocks.CHISELED_STONE_BRICKS));
		windows(b, w, d, 2, true, cx - 2, cx + 2);
		// карниз
		for (int x = -1; x <= w; x++) {
			b.set(x, E + 1, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), SOUTH, true));
			b.set(x, E + 1, d, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), NORTH, true));
		}
		for (int z = 0; z < d; z++) {
			b.set(-1, E + 1, z, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), EAST, true));
			b.set(w, E + 1, z, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), WEST, true));
		}
		Buildings.hip(b, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), -1, -1, w, d, E + 2, null);
		// вежа над входом: 3×3, з годинником і дзвоном, шатровий верх
		int T = E + 9;
		for (int y = 1; y <= T; y++)
			for (int x = cx - 1; x <= cx + 1; x++)
				for (int z = 0; z <= 2; z++) {
					boolean wall = x != cx || z != 1;
					if (y <= E && z > 0 && x == cx)
						continue; // унизу — прохід у сіни
					b.set(x, y, z, wall ? (y > E ? s(Blocks.STONE_BRICKS) : b.get(x, y, z).isAir() && z > 0 ? s(Blocks.STONE_BRICKS) : b.get(x, y, z)) : Buildings.AIR);
				}
		// портал і двері
		b.door(cx, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		b.set(cx, 3, 0, s(Blocks.CHISELED_STONE_BRICKS));
		b.set(cx - 1, 3, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), EAST, true));
		b.set(cx + 1, 3, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), WEST, true));
		b.set(cx, 2, 1, Buildings.AIR);
		b.set(cx, 1, 1, Buildings.AIR);
		b.set(cx, 1, 2, Buildings.AIR);
		b.set(cx, 2, 2, Buildings.AIR);
		// годинник (рамка з годинником) і дзвіниця з арками
		CityShops.frame(b, cx, E + 5, -1, NORTH, Items.CLOCK);
		for (int x = cx - 1; x <= cx + 1; x++)
			for (int z = 0; z <= 2; z++)
				if (x == cx || z == 1)
					for (int y = T - 2; y <= T - 1; y++)
						if (x != cx || z != 1)
							b.set(x, y, z, Buildings.AIR);
		b.set(cx, T - 1, 1, s(Blocks.BELL).setValue(BlockStateProperties.BELL_ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING));
		Buildings.hip(b, s(Blocks.DEEPSLATE_TILE_STAIRS), s(Blocks.DEEPSLATE_TILE_SLAB), cx - 2, -1, cx + 2, 3, T + 1, null);
		CityFacades.flagpole(b, cx, T + 4, 1, 3, b.world(0, 0, 0), CityFacades.FLAG, 777); // прапор міста над вежею
		// сходи на другий поверх — уздовж лівої стіни
		flight(b, 1, 0, 2);
		// зала засідань: довгий стіл із лавами, на чолі — крісло війта
		int tz0 = 4, tz1 = d - 4;
		for (int z = tz0; z <= tz1; z++) {
			b.set(cx, 1, z, Builder.facing(s(DecorBlocks.STIL), NORTH));
			b.set(cx - 1, 1, z, Builder.facing(s(DecorBlocks.LAVA), EAST));
			b.set(cx + 1, 1, z, Builder.facing(s(DecorBlocks.LAVA), WEST));
		}
		b.set(cx, 1, tz1 + 1, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), NORTH, false));
		b.set(cx, 1, tz0 - 1, s(Blocks.LECTERN));
		Buildings.carpet(b, cx, 1, 3, s(Blocks.RED_CARPET));
		// архів під задньою стіною, скарбниця за ґратами у правому задньому куті
		for (int x = 2; x <= cx - 2; x++) {
			b.set(x, 1, d - 2, s(Blocks.BOOKSHELF));
			b.set(x, 2, d - 2, s(Blocks.BOOKSHELF));
		}
		int tx = w - 3;
		for (int z = d - 4; z <= d - 2; z++)
			b.set(tx - 1, 1, z, s(Blocks.IRON_BARS));
		b.set(tx - 1, 2, d - 3, s(Blocks.IRON_BARS));
		b.set(tx, 1, d - 4, s(Blocks.IRON_BARS));
		b.set(tx + 1, 1, d - 4, s(Blocks.IRON_BARS));
		b.chest(tx, 1, d - 2, NORTH, "minecraft:chests/village/village_temple");
		b.set(tx + 1, 1, d - 2, s(Blocks.GOLD_BLOCK));
		// стіна оголошень (праворуч від входу) і місце прийому громадян
		for (int z = 3; z <= 5; z++) {
			CityShops.frame(b, w - 2, 2, z, WEST, z == 4 ? Items.MAP : Items.PAPER);
			CityShops.frame(b, w - 2, 3, z, WEST, Items.PAPER);
		}
		b.set(w - 3, 1, 3, Builder.facing(s(DecorBlocks.STIL), WEST)); // канцелярія: стіл писаря
		b.set(w - 3, 1, 2, s(Blocks.BARREL));
		if (ua)
			b.set(cx, 3, d - 2, Buildings.holyIcon(b, cx, 3, d - 2, NORTH));
		// другий поверх: кабінет війта (праворуч) і канцелярія з архівом (ліворуч)
		int y = 5;
		b.set(w - 3, y, d - 3, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(w - 3, y, d - 2, Builder.stairs(s(Blocks.DARK_OAK_STAIRS), NORTH, false));
		b.set(w - 2, y, d - 2, s(Blocks.BOOKSHELF));
		b.set(w - 2, y + 1, d - 2, s(Blocks.BOOKSHELF));
		b.set(w - 4, y, d - 2, s(Blocks.CHISELED_BOOKSHELF));
		Buildings.carpet(b, w - 4, y, d - 4, s(ua ? DecorBlocks.KYLYM : Blocks.RED_CARPET));
		b.set(cx + 2, y, 3, s(Blocks.CARTOGRAPHY_TABLE));
		for (int x = 3; x <= cx - 1; x++)
			for (int z = 3; z <= d - 3; z += 2)
				if (!(x == 3 && z <= 6)) {
					b.set(x, y, z, s(Blocks.BOOKSHELF));
					b.set(x, y + 1, z, s(Blocks.BOOKSHELF));
				}
		b.set(2, y, d - 2, s(Blocks.LECTERN));
		for (int x : new int[] {3, cx, w - 4})
			for (int z : new int[] {3, d - 4}) {
				lamp(b, x, 3, z);
				lamp(b, x, 7, z);
			}
		// міський герб на вежі під годинником, міські прапори на простінках обабіч вежі (барви — від місця міста)
		BlockPos town = b.world(0, 0, 0);
		CityFacades.hang(b, cx, E + 3, town, CityFacades.CITY, 777);
		int lx = (cx - 2) % 2 == 1 ? cx - 2 : cx - 3, rx = (cx + 2) % 2 == 1 ? cx + 2 : cx + 3;
		CityFacades.hang(b, lx, 7, town, CityFacades.FLAG, 777);
		CityFacades.hang(b, rx, 7, town, CityFacades.FLAG, 777);
		// війт (старійшина міста) — на чолі столу
		Buildings.elder(b, cx, 1, tz1);
	}

	// ------------------------------------------------------------------ казарма з в'язницею

	static void barracks(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 8;
		shell(b, w, d, E, s(Blocks.COBBLESTONE), s(Blocks.STONE_BRICKS), s(Blocks.STONE_BRICKS));
		windows(b, w, d, 2, false, 2, 6);
		// дах гребенем уздовж фасаду
		for (int k = 0;; k++) {
			int a = -1 + k, cz = d - k, yy = E + 1 + k;
			if (a > cz)
				break;
			for (int x = -1; x <= w; x++) {
				if (a == cz) {
					b.set(x, yy, a, s(Blocks.DEEPSLATE_TILE_SLAB));
					continue;
				}
				b.set(x, yy, a, Builder.stairs(s(Blocks.DEEPSLATE_TILE_STAIRS), SOUTH, false));
				b.set(x, yy, cz, Builder.stairs(s(Blocks.DEEPSLATE_TILE_STAIRS), NORTH, false));
			}
			for (int z = a + 1; z < cz; z++) {
				b.set(0, yy, z, s(Blocks.STONE_BRICKS));
				b.set(w - 1, yy, z, s(Blocks.STONE_BRICKS));
			}
		}
		int dx = 4;
		b.door(dx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		flight(b, 1, 0, 2);
		// вартівня (ліва половина): стіл, лави, стійки зі зброєю, провіант
		b.set(3, 1, 4, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(3, 1, 3, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		b.set(3, 1, 5, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
		b.set(2, 1, d - 2, s(Blocks.BARREL));
		b.set(3, 1, d - 2, s(Blocks.BARREL));
		b.set(4, 1, d - 2, s(Blocks.SMITHING_TABLE));
		for (int z = 3; z <= 5; z++)
			CityShops.frame(b, 5, 2, z, EAST, z == 4 ? Items.CROSSBOW : Items.IRON_SWORD);
		stand(b, 2, 1, 1, Items.IRON_HELMET, Items.IRON_CHESTPLATE);
		// перегородка і в'язниця (права половина): три камери за ґратами, у кожній — сіно й відро
		int jx = 6;
		for (int z = 1; z < d - 1; z++)
			for (int y = 1; y <= 3; y++)
				b.set(jx, y, z, z == 2 && y <= 2 ? Buildings.AIR : s(Blocks.STONE_BRICKS));
		b.door(jx, 1, 2, s(Blocks.DARK_OAK_DOOR), EAST); // окуті двері до в'язниці (дубові — щоб варта могла завести арештанта)
		int cz0 = 4;
		for (int x = jx + 1; x < w - 1; x++) {
			for (int y = 1; y <= 3; y++)
				b.set(x, y, cz0, (x - jx) % 3 == 0 ? s(Blocks.STONE_BRICKS) : s(Blocks.IRON_BARS));
			if ((x - jx) % 3 == 2)
				b.door(x, 1, cz0, s(Blocks.SPRUCE_DOOR), SOUTH); // ґратчасті двері камери
			if ((x - jx) % 3 == 0)
				for (int z = cz0 + 1; z < d - 1; z++)
					for (int y = 1; y <= 3; y++)
						b.set(x, y, z, s(Blocks.STONE_BRICKS));
			else if ((x - jx) % 3 == 1) {
				b.set(x, 1, d - 2, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.X));
			} else
				b.set(x, 1, d - 2, s(Blocks.CAULDRON));
		}
		lamp(b, 3, 3, 3);
		lamp(b, jx + 2, 3, 2);
		// спальня вартових нагорі: шість ліжок, скрині
		int y = 5;
		for (int x = 3; x <= w - 3; x += 2)
			b.bed(x, y, d - 3, s(Blocks.BLUE_BED), SOUTH);
		for (int x = 3; x <= w - 3; x += 3)
			b.set(x, y, 1, Builder.facing(s(Blocks.CHEST), SOUTH));
		lamp(b, w / 2, 7, d / 2);
		// тренувальний двір перед казармою: опудала з сіна й мішені
		for (int x : new int[] {-1, w}) {
			b.set(x, 1, 1, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
			b.set(x, 2, 1, s(Blocks.TARGET));
			b.set(x, 3, 1, s(Blocks.CARVED_PUMPKIN));
		}
		b.set(w - 2, 1, -1, s(Blocks.TARGET));
		b.set(1, 1, -1, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
	}

	static void stand(Builder b, int x, int y, int z, net.minecraft.world.item.Item head, net.minecraft.world.item.Item chest) {
		if (!b.inChunk(x, y, z))
			return;
		BlockPos p = b.world(x, y, z);
		ArmorStand a = new ArmorStand(b.level.getLevel(), p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
		a.setYRot(b.dir(SOUTH).toYRot());
		a.setItemSlot(EquipmentSlot.HEAD, new ItemStack(head));
		a.setItemSlot(EquipmentSlot.CHEST, new ItemStack(chest));
		CompoundTag t = a.saveWithoutId(new CompoundTag());
		t.putInt("DisabledSlots", 4144959);
		t.putBoolean("Invulnerable", true);
		a.load(t);
		b.level.addFreshEntity(a);
	}

	// ------------------------------------------------------------------ склад

	static void warehouse(Builder b, Culture c, int w, int d, RandomSource r) {
		// у мурах склад — високий, з горищем-коморою під дахом і вікнами нагорі, як міські спіхліри
		int E = Culture.CITY.get() ? 9 : 5;
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
				b.set(x, 0, z, s(Blocks.SPRUCE_PLANKS));
				for (int y = 1; y <= E + 8; y++)
					b.set(x, y, z, Buildings.AIR);
				if (x != 0 && x != w - 1 && z != 0 && z != d - 1)
					continue;
				for (int y = 1; y <= E; y++) {
					boolean post = (x == 0 || x == w - 1 || x % 4 == 0) && (z == 0 || z == d - 1) || (z % 3 == 0 && (x == 0 || x == w - 1));
					b.set(x, y, z, post || y == E ? s(c == Culture.TATAR ? Blocks.CUT_SANDSTONE : Blocks.POLISHED_ANDESITE)
							: s(c == Culture.TATAR ? Blocks.SMOOTH_SANDSTONE : y == 1 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS)); // кам'яний склад
				}
			}
		// гребінь уздовж фасаду, дошки під дахом
		for (int k = 0;; k++) {
			int a = -1 + k, cz = d - k, yy = E + 1 + k;
			if (a > cz)
				break;
			for (int x = -1; x <= w; x++) {
				if (a == cz) {
					b.set(x, yy, a, s(DecorBlocks.CLAY_TILES_SLAB));
					continue;
				}
				b.set(x, yy, a, Builder.stairs(s(DecorBlocks.CLAY_TILES_STAIRS), SOUTH, false));
				b.set(x, yy, cz, Builder.stairs(s(DecorBlocks.CLAY_TILES_STAIRS), NORTH, false));
			}
			for (int z = a + 1; z < cz; z++) {
				b.set(0, yy, z, s(Blocks.STONE_BRICKS));
				b.set(w - 1, yy, z, s(Blocks.STONE_BRICKS));
			}
		}
		if (E > 5) {
			for (int x = 1; x < w - 1; x++)
				for (int z = 1; z < d - 1; z++)
					b.set(x, 5, z, s(Blocks.SPRUCE_PLANKS)); // горище-комора
			for (int x = 2; x < w - 2; x += 2)
				for (int z : new int[] {0, d - 1})
					b.set(x, 7, z, s(Blocks.GLASS_PANE));
		}
		// широкі ворота для возів
		int cx = w / 2;
		for (int x = cx - 1; x <= cx + 1; x++)
			for (int y = 1; y <= 3; y++)
				b.set(x, y, 0, Buildings.AIR);
		b.door(cx - 1, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		b.door(cx + 1, 1, 0, s(Blocks.SPRUCE_DOOR).setValue(BlockStateProperties.DOOR_HINGE, net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT), NORTH);
		b.set(cx, 1, 0, Buildings.AIR);
		// ряди товару: діжки, скрині, сіно, мішки з борошном; прохід посередині
		BlockState[] goods = {s(Blocks.BARREL), s(Blocks.BARREL), s(MillMechanisms.FLOUR_SACK), Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y), s(Blocks.COMPOSTER),
				s(Blocks.CHEST)};
		for (int x = 1; x < w - 1; x++) {
			if (Math.abs(x - cx) <= 1)
				continue;
			for (int z = 2; z < d - 1; z++) {
				int h = 1 + Buildings.noise(x, z, 77) % 3;
				for (int y = 1; y <= h && y < E; y++)
					b.set(x, y, z, goods[Buildings.noise(x, z + y * 7, 78) % goods.length]);
			}
		}
		// стіл комірника з книгою обліку біля воріт
		b.set(cx + 2, 1, 1, Builder.facing(s(DecorBlocks.STIL), NORTH));
		b.set(cx + 3, 1, 1, s(Blocks.LECTERN));
		lamp(b, cx, Math.min(E, 5) - 1, d / 2);
		lamp(b, cx, Math.min(E, 5) - 1, 2);
		// віз перед складом
		b.set(-1, 1, 1, s(Blocks.SPRUCE_TRAPDOOR));
	}

	/** Двосхилий дах гребенем уздовж фасаду; фронтони — з gable. */
	static void ridge(Builder b, int w, int d, int E, BlockState stairs, BlockState slab, BlockState gable) {
		for (int k = 0;; k++) {
			int a = -1 + k, cz = d - k, yy = E + 1 + k;
			if (a > cz)
				break;
			for (int x = -1; x <= w; x++) {
				if (a == cz) {
					b.set(x, yy, a, slab);
					continue;
				}
				b.set(x, yy, a, Builder.stairs(stairs, SOUTH, false));
				b.set(x, yy, cz, Builder.stairs(stairs, NORTH, false));
			}
			for (int z = a + 1; z < cz; z++) {
				b.set(0, yy, z, gable);
				b.set(w - 1, yy, z, gable);
			}
		}
	}

	// ------------------------------------------------------------------ лазня

	/** Лазня: передбанник із лавами й віниками, за перегородкою — парня з кам'янкою, полками й цебрами води. */
	static void bathhouse(Builder b, Culture c, int w, int d, RandomSource r) {
		// у мурах — на два поверхи (нагорі — кімнати для відпочинку), як сусідні кам'яниці; внизу все як було
		int E = Culture.CITY.get() ? 8 : 4, cx = w / 2;
		boolean tatar = c == Culture.TATAR;
		BlockState wall = tatar ? s(Blocks.SMOOTH_SANDSTONE) : s(Blocks.STONE_BRICKS); // міська лазня — мурована
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
				b.set(x, 0, z, z >= 5 ? s(Blocks.STONE_BRICKS) : s(Blocks.SPRUCE_PLANKS));
				for (int y = 1; y <= E + 8; y++)
					b.set(x, y, z, Buildings.AIR);
				if (x != 0 && x != w - 1 && z != 0 && z != d - 1)
					continue;
				for (int y = 1; y <= E; y++) {
					BlockState st = y == 1 ? s(Blocks.COBBLESTONE) : wall;
					if ((x == 0 || x == w - 1) && st.hasProperty(BlockStateProperties.AXIS))
						st = Builder.axis(st, Direction.Axis.Z);
					b.set(x, y, z, st);
				}
			}
		for (int x = 1; x < w - 1; x++)
			for (int z = 1; z < d - 1; z++) {
				b.set(x, E, z, s(Blocks.SPRUCE_PLANKS));
				b.set(x, 4, z, s(Blocks.SPRUCE_PLANKS));
			}
		if (E > 4)
			for (int x = 2; x < w - 2; x += 2)
				for (int z : new int[] {0, d - 1}) {
					b.set(x, 6, z, s(Blocks.GLASS_PANE));
					b.set(x, 4, z, s(Blocks.POLISHED_ANDESITE));
				}
		ridge(b, w, d, E, s(tatar ? Blocks.SANDSTONE_STAIRS : DecorBlocks.CLAY_TILES_STAIRS), s(tatar ? Blocks.SANDSTONE_SLAB : DecorBlocks.CLAY_TILES_SLAB),
				tatar ? s(Blocks.SMOOTH_SANDSTONE) : s(Blocks.STONE_BRICKS));
		b.door(cx, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		for (int x : new int[] {2, w - 3})
			b.set(x, 2, 0, s(Blocks.GLASS_PANE)); // віконця маленькі — тепло тримають
		// передбанник: лави, кілки з рушниками й віниками
		for (int x = 1; x < w - 1; x++)
			if (Math.abs(x - cx) > 1) {
				b.set(x, 1, 3, Builder.facing(s(DecorBlocks.LAVA), NORTH));
				CityShops.frame(b, x, 3, 3, NORTH, x % 2 == 0 ? Items.BIRCH_LEAVES : Items.WHITE_WOOL);
			}
		b.set(1, 1, 1, s(Blocks.BARREL));
		b.set(w - 2, 1, 1, Builder.facing(s(Blocks.CHEST), WEST));
		// перегородка з дверима в парню
		for (int x = 1; x < w - 1; x++)
			for (int y = 1; y < 4; y++)
				b.set(x, y, 4, x == cx && y <= 2 ? Buildings.AIR : s(Blocks.SPRUCE_PLANKS));
		b.door(cx, 1, 4, s(Blocks.SPRUCE_DOOR), NORTH);
		// кам'янка в кутку: топка, каміння, димар крізь дах
		b.set(1, 1, d - 2, Builder.facing(s(Blocks.SMOKER), EAST).setValue(BlockStateProperties.LIT, true));
		b.set(2, 1, d - 2, s(Blocks.COBBLESTONE));
		b.set(1, 1, d - 3, s(Blocks.COBBLESTONE));
		b.set(2, 2, d - 2, s(Blocks.COBBLESTONE_WALL));
		int top = E + d / 2 + 2;
		for (int y = 2; y <= top; y++)
			b.set(1, y, d - 2, s(Blocks.COBBLESTONE));
		b.set(1, top + 1, d - 2, s(Blocks.CAMPFIRE).setValue(BlockStateProperties.LIT, false));
		// полки: нижній і верхній уздовж задньої стіни
		for (int x = 4; x < w - 1; x++) {
			b.set(x, 1, d - 3, Builder.slab(s(Blocks.SPRUCE_SLAB), true));
			b.set(x, 1, d - 2, s(Blocks.SPRUCE_PLANKS));
			b.set(x, 2, d - 2, Builder.slab(s(Blocks.SPRUCE_SLAB), false));
		}
		// вода в цебрах
		b.set(w - 2, 1, 5, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		b.set(w - 3, 1, 5, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		b.set(2, 1, 5, s(Blocks.BARREL));
		lamp(b, cx, 3, 2);
		lamp(b, cx, 3, d - 4);
		// дрова попід стіною надворі
		for (int z = 1; z < d - 1; z += 2)
			b.set(-1, 1, z, Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.Z));
	}

	/** Де стоїть лазник (у передбаннику, біля дверей у парню). */
	static BlockPos bathKeeper(SettlementData.Building b) {
		return b.local(b.hx() + b.w() / 2 + 1, 1, b.hz() + 2);
	}

	/** У парні (куди йдуть митися). */
	static BlockPos steam(SettlementData.Building b, int i) {
		return b.local(b.hx() + 4 + Math.floorMod(i, Math.max(1, b.w() - 6)), 1, b.hz() + b.d() - 4);
	}

	// ------------------------------------------------------------------ стайні

	/** Міські стайні: ворота посередині, прохід уздовж фасаду, стійла з яслами й водою, сіно на горищі, коні. */
	static void stable(Builder b, Culture c, int w, int d, RandomSource r) {
		int E = 5, cx = w / 2;
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
				b.set(x, 0, z, z >= 4 ? s(Blocks.COARSE_DIRT) : s(Blocks.SPRUCE_PLANKS));
				for (int y = 1; y <= E + 8; y++)
					b.set(x, y, z, Buildings.AIR);
				if (x != 0 && x != w - 1 && z != 0 && z != d - 1)
					continue;
				for (int y = 1; y <= E; y++) {
					boolean post = (x == 0 || x == w - 1) || (z == 0 || z == d - 1) && x % 3 == 0;
					b.set(x, y, z, post ? s(Blocks.POLISHED_ANDESITE) : y == 1 ? s(Blocks.COBBLESTONE) : s(Blocks.STONE_BRICKS)); // мурована стайня
				}
			}
		ridge(b, w, d, E, s(DecorBlocks.CLAY_TILES_STAIRS), s(DecorBlocks.CLAY_TILES_SLAB), s(Blocks.STONE_BRICKS));
		// ворота
		portal(b, cx - 1, cx + 1, 0);
		// стійла: перегородки через 3, хвіртки до проходу, ясла (сіно) й вода в глибині
		int z0 = 4;
		for (int x = 1; x < w - 1; x++) {
			int k = (x - 1) % 3;
			if (k == 0 && x > 1)
				for (int z = z0; z < d - 1; z++)
					b.set(x, 1, z, s(Blocks.SPRUCE_FENCE));
			else if (k == 1)
				b.gate(x, 1, z0, s(Blocks.SPRUCE_FENCE_GATE), NORTH);
			else
				b.set(x, 1, z0, s(Blocks.SPRUCE_FENCE));
			if (k == 1)
				b.set(x, 1, d - 2, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.X));
			else if (k == 2)
				b.set(x, 1, d - 2, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
		}
		// горище з сіном над стійлами
		for (int x = 1; x < w - 1; x++)
			for (int z = z0 + 1; z < d - 1; z++) {
				b.set(x, E, z, s(Blocks.SPRUCE_PLANKS));
				if (Buildings.noise(x, z, 91) % 3 != 0)
					b.set(x, E + 1, z, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
			}
		b.set(1, 1, 1, s(Blocks.BARREL));
		b.set(w - 2, 1, 1, Builder.facing(s(Blocks.CHEST), WEST));
		CityShops.frame(b, 1, 3, 2, EAST, Items.SADDLE);
		CityShops.frame(b, 1, 3, 3, EAST, Items.LEAD);
		CityShops.frame(b, w - 2, 3, 2, WEST, Items.LEATHER_HORSE_ARMOR);
		lamp(b, cx, 4, 2);
		lamp(b, 3, 4, 2);
		lamp(b, w - 4, 4, 2);
		// коні в стійлах
		for (int x = 2; x < w - 2; x += 3)
			if (Buildings.noise(x, d, 92) % 3 != 0)
				horse(b, x, 1, d - 3);
	}

	static void horse(Builder b, int x, int y, int z) {
		if (!b.inChunk(x, y, z))
			return;
		BlockPos p = b.world(x, y, z);
		net.minecraft.world.entity.animal.horse.Horse h = net.minecraft.world.entity.EntityType.HORSE.create(b.level.getLevel());
		if (h == null)
			return;
		h.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, b.dir(SOUTH).toYRot(), 0);
		h.setPersistenceRequired();
		h.setVariant(net.minecraft.world.entity.animal.horse.Variant.values()[Buildings.noise(p.getX(), p.getZ(), 93) % 7]);
		b.level.addFreshEntity(h);
	}

	/**
	 * Ворота стайні чи складу (проріз x0..x1 на висоту 3 у стіні z): не голий отвір з хвіртками, а оформлений портал — одвірки з
	 * тесаних колод, перемичка-сволок над прорізом, плечі арки з перевернутих сходинок, низькі хвіртки-половинки, як у стайні.
	 */
	static void portal(Builder b, int x0, int x1, int z) {
		for (int x = x0; x <= x1; x++)
			for (int y = 1; y <= 3; y++)
				b.set(x, y, z, Buildings.AIR);
		for (int y = 1; y <= 4; y++) {
			b.set(x0 - 1, y, z, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.Y));
			b.set(x1 + 1, y, z, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.Y));
		}
		for (int x = x0; x <= x1; x++)
			b.set(x, 4, z, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.X));
		b.set(x0, 3, z, Builder.stairs(s(Blocks.SPRUCE_STAIRS), Direction.WEST, true));
		b.set(x1, 3, z, Builder.stairs(s(Blocks.SPRUCE_STAIRS), Direction.EAST, true));
		for (int x = x0; x <= x1; x++)
			b.gate(x, 1, z, s(Blocks.SPRUCE_FENCE_GATE), NORTH);
	}
}
