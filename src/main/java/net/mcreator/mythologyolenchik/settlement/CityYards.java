package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Direction;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import static net.minecraft.core.Direction.*;

/**
 * Двори громадських будівель у мурах. Ділянка громадської будівлі ширша й глибша за саму будівлю: обабіч лишались щілини
 * між сусідами («дім — пустка — дім»), а позаду — порожній брукований двір на півкварталу. Тепер:
 * <ul>
 * <li>бічні смуги — мурована стіна врівень із фасадом і брамою в двір, тож вулиця йде суцільною лінією фасадів;</li>
 * <li>глибокий двір позаду — замкнений флігелем (двоповерхова кам'яниця на всю ширину) з проїздом посередині: з задньої
 * вулиці видно фасад, а не пустку; між будівлею й флігелем — внутрішній двір;</li>
 * <li>мілкий двір — замкнений муром із брамою.</li>
 * </ul>
 * Рамка — ділянка: (0, 0, 0) — передній кут, z = 0 — лінія тротуару, будівля — з (hx, hz), w × d.
 */
final class CityYards {
	private CityYards() {
	}

	/** Без замкненого двору: сад і цвинтар — зелені, криниця — відкрита. */
	static boolean applies(BuildingType t) {
		return !CityHouses.row(t) && t != BuildingType.PARK && t != BuildingType.CEMETERY && t != BuildingType.CITY_WELL && t != BuildingType.SQUARE
				&& t != BuildingType.MILL && t != BuildingType.BARN;
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private static BlockState plaster(Culture c) {
		return s(c == Culture.TATAR ? Blocks.SMOOTH_SANDSTONE : Blocks.WHITE_CONCRETE);
	}

	/** Висота бічної стіни-брами і флігеля (до карниза). */
	static final int SIDE_H = 6, WING_E = 7, WING_D = 5;

	static void close(Builder b, Culture c, BuildingType t, int w, int d, int pw, int pd) {
		int hx = Buildings.hx(t, d, pd), hz = Buildings.hz(t, d, pd);
		int back = hz + d; // перший ряд за будівлею
		int yd = pd - back;
		// --- бічні смуги: стіна врівень із фасадом, брама в двір
		side(b, c, 0, hx - 1, hz);
		side(b, c, hx + w, pw - 1, hz);
		// --- позаду (у шинку з конюшнею двір позаду — загін для коней, його не забудовуємо)
		boolean paddock = t == BuildingType.TAVERN && pd - d >= 13;
		if (paddock)
			yd = 0;
		if (yd >= WING_D + 2)
			wing(b, c, pw, pd - WING_D);
		else if (yd >= 1)
			backWall(b, pw, pd - 1);
		// межі двору з боків (сусід може бути й не забудований): невисокий мур
		int z1 = yd >= WING_D + 2 ? pd - WING_D - 1 : pd - 1;
		for (int z = hz + 1; z <= z1; z++)
			for (int x : new int[] {0, pw - 1})
				if (x < hx || x >= hx + w || z >= back)
					for (int y = 1; y <= 4; y++)
						if (b.inChunk(x, y, z) && (b.get(x, y, z).isAir() || b.get(x, y, z).canBeReplaced()))
							b.set(x, y, z, y == 4 ? Builder.slab(s(Blocks.STONE_BRICK_SLAB), false) : s(Blocks.STONE_BRICKS));
		// внутрішній двір: трохи господарства під стінами, прохід посередині вільний
		if (yd >= 3)
			courtyard(b, pw, back, z1);
	}

	/** Бічна смуга від x0 до x1 (обидва включно) на лінії фасаду z: мурована стіна з брамою (якщо ширша за блок). */
	private static void side(Builder b, Culture c, int x0, int x1, int z) {
		if (x1 < x0)
			return;
		int width = x1 - x0 + 1;
		for (int x = x0; x <= x1; x++) {
			b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
			for (int y = 1; y <= SIDE_H; y++) {
				boolean arch = width >= 2 && y <= 3 && (width <= 3 || x > x0 && x < x1);
				b.set(x, y, z, arch ? Buildings.AIR : y == 4 && width >= 2 ? s(Blocks.POLISHED_ANDESITE) : y <= 3 ? s(Blocks.STONE_BRICKS) : plaster(c));
			}
			b.set(x, SIDE_H + 1, z, Builder.slab(s(Blocks.STONE_BRICK_SLAB), false));
			// за брамою — склепіння на глибину блока, щоб брама читалась як проїзд, а не дірка в стіні
			if (width >= 2)
				b.set(x, 4, z + 1, s(Blocks.STONE_BRICKS));
		}
		if (width < 2)
			return;
		// брама: відкритий арковий проїзд (як у кам'яницях), без дверей — дубові ворота читались як чужі двері в стіні.
		// Проріз на 2–3 блоки, плечі арки — перевернуті сходинки, обабіч — одвірки з цоколем, над ним — замковий камінь,
		// під склепінням — ліхтар на ланцюжку, під ногами — поріг з тесаного каменю.
		int mid = (x0 + x1) / 2, a0, a1;
		if (width >= 5) {
			a0 = mid - 1;
			a1 = mid + 1;
		} else {
			a0 = width <= 2 ? x0 : mid;
			a1 = width <= 2 ? x1 : Math.min(x1, mid + 1);
		}
		for (int x = x0; x <= x1; x++)
			for (int y = 1; y <= 3; y++) {
				boolean open = x >= a0 && x <= a1;
				if (!open)
					b.set(x, y, z, y == 1 && (x == a0 - 1 || x == a1 + 1) ? s(Blocks.POLISHED_ANDESITE) : s(Blocks.STONE_BRICKS));
				else if (y == 3 && (x == a0 || x == a1) && a1 > a0)
					b.set(x, y, z, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), x == a0 ? Direction.WEST : Direction.EAST, true));
				else
					b.set(x, y, z, Buildings.AIR);
			}
		for (int x = a0; x <= a1; x++) {
			b.set(x, 0, z, s(Blocks.POLISHED_ANDESITE)); // поріг брами
			if (b.inChunk(x, 1, z + 1))
				for (int y = 1; y <= 3; y++)
					b.set(x, y, z + 1, Buildings.AIR); // за брамою — прохід, не стіна
			if (b.inChunk(x, 0, z + 1))
				b.set(x, 0, z + 1, s(Blocks.POLISHED_ANDESITE));
		}
		b.set(mid, 4, z, s(Blocks.CHISELED_STONE_BRICKS));
		if (b.inChunk(mid, 3, z + 1))
			b.set(mid, 3, z + 1, s(Blocks.LANTERN).setValue(net.minecraft.world.level.block.LanternBlock.HANGING, true));
	}

	/** Флігель на всю ширину ділянки від z0 (WING_D завглибшки): два поверхи, вікна на обидва боки, проїзд посередині. */
	private static void wing(Builder b, Culture c, int pw, int z0) {
		int z1 = z0 + WING_D - 1, gx = pw / 2;
		for (int x = 0; x < pw; x++)
			for (int z = z0; z <= z1; z++) {
				b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
				boolean pass = Math.abs(x - gx) <= 1;
				b.set(x, 0, z, pass ? s(Blocks.POLISHED_ANDESITE) : s(Blocks.SPRUCE_PLANKS));
				for (int y = 1; y <= WING_E + 6; y++)
					b.set(x, y, z, Buildings.AIR);
				boolean edge = x == 0 || x == pw - 1 || z == z0 || z == z1;
				boolean passWall = Math.abs(x - gx) == 2; // стінки проїзду
				for (int y = 1; y <= WING_E; y++) {
					BlockState st = y <= 3 ? s(Blocks.STONE_BRICKS) : plaster(c);
					if (y == 4)
						st = s(Blocks.SPRUCE_PLANKS); // міжповерхове перекриття
					if (pass && y <= 3)
						continue; // проїзд
					if (pass && y == 4) {
						b.set(x, y, z, s(Blocks.STONE_BRICKS)); // склепіння проїзду
						continue;
					}
					if (edge || passWall && y <= 3 || y == 4)
						b.set(x, y, z, st);
				}
			}
		// вікна: на обидва фасади, обидва поверхи, через блок; кути й стінки проїзду — глухі
		for (int x = 2; x < pw - 2; x += 2) {
			if (Math.abs(x - gx) <= 2)
				continue;
			for (int y : new int[] {2, 6})
				for (int z : new int[] {z0, z1}) {
					b.set(x, y, z, s(Blocks.GLASS_PANE));
					if (y == 6)
						b.set(x, y - 1, z, s(Blocks.GLASS_PANE));
				}
		}
		// двері з двору в обидві половини
		for (int x : new int[] {gx - 4, gx + 4})
			if (x >= 1 && x <= pw - 2)
				b.door(x, 1, z0, s(Blocks.SPRUCE_DOOR), NORTH);
		// дах гребенем уздовж флігеля, щипці — на кінцях; у межах ділянки (сусіда не чіпаємо)
		BlockState stairs = s(c == Culture.TATAR ? Blocks.SANDSTONE_STAIRS : DecorBlocks.CLAY_TILES_STAIRS);
		BlockState slab = s(c == Culture.TATAR ? Blocks.SANDSTONE_SLAB : DecorBlocks.CLAY_TILES_SLAB);
		for (int k = 0;; k++) {
			int a = z0 - 1 + k, cz = z1 + 1 - k, yy = WING_E + 1 + k;
			if (a > cz)
				break;
			for (int x = 0; x < pw; x++) {
				if (a == cz) {
					b.set(x, yy, a, slab);
					continue;
				}
				b.set(x, yy, a, Builder.stairs(stairs, SOUTH, false));
				b.set(x, yy, cz, Builder.stairs(stairs, NORTH, false));
			}
			for (int z = a + 1; z < cz; z++) {
				b.set(0, yy, z, s(Blocks.STONE_BRICKS));
				b.set(pw - 1, yy, z, s(Blocks.STONE_BRICKS));
			}
		}
		// ліхтарі в проїзді
		CityHalls.lamp(b, gx, 3, z0 + 1);
		CityHalls.lamp(b, gx, 3, z1 - 1);
	}

	/** Мілкий двір: мур на задній межі з брамою посередині. */
	private static void backWall(Builder b, int pw, int z) {
		int gx = pw / 2;
		for (int x = 0; x < pw; x++) {
			b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
			boolean gate = Math.abs(x - gx) <= 1;
			for (int y = 1; y <= 4; y++)
				b.set(x, y, z, gate && y <= 3 ? Buildings.AIR : s(Blocks.STONE_BRICKS));
			b.set(x, 5, z, Builder.slab(s(Blocks.STONE_BRICK_SLAB), false));
		}
	}

	/**
	 * Внутрішній двір між z0 і z1: мішана кладка з утоптаною стежкою посередині й упорядковане господарство — не
	 * розсип речей по клітинках, а кілька «сцен» під стінами: дровітня під навісом, комора (бочки, ящики з городиною,
	 * сіно), ручний віз і ліхтарі на мурах. Прохід посередині вільний.
	 */
	private static void courtyard(Builder b, int pw, int z0, int z1) {
		int gx = pw / 2;
		for (int z = z0 + 1; z <= z1; z++)
			for (int x = 1; x <= pw - 2; x++) {
				if (!b.inChunk(x, 0, z) || !b.get(x, 1, z).isAir())
					continue;
				BlockState g = b.get(x, 0, z);
				if (!g.is(Blocks.COBBLESTONE) && !g.is(Blocks.STONE_BRICKS) && !g.is(Blocks.POLISHED_ANDESITE))
					continue;
				int k = Buildings.noise(b.world(x, 0, z).getX(), b.world(x, 0, z).getZ(), 97) % 20;
				BlockState p = Math.abs(x - gx) <= 1 ? s(k < 12 ? Blocks.POLISHED_ANDESITE : k < 17 ? Blocks.STONE : Blocks.ANDESITE)
						: s(k < 9 ? Blocks.STONE_BRICKS : k < 13 ? Blocks.COBBLESTONE : k < 15 ? Blocks.ANDESITE : k < 18 ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
				b.set(x, 0, z, p);
			}
		int len = z1 - z0; // рядів двору
		if (len < 3 || pw < 7)
			return;
		int n = Buildings.noise(b.world(0, 0, z0).getX(), b.world(0, 0, z0).getZ(), 91) & 0x7fffffff;
		boolean flip = n % 2 == 0;
		int west = flip ? pw - 2 : 1, east = flip ? 1 : pw - 2, in = flip ? -1 : 1;
		// дровітня під навісом: поліна в штабелі до муру, дашок із плит на двох жердинах, пеньок-колода біля
		int za = z0 + 2, zb = Math.min(z1 - 1, za + 3);
		if (zb - za >= 1 && free(b, west, za, zb) && free(b, west + in, za, zb)) {
			for (int z = za; z <= zb; z++) {
				b.set(west, 1, z, Builder.axis(s(Blocks.SPRUCE_LOG), Direction.Axis.X));
				b.set(west, 2, z, Builder.axis(s(z % 2 == 0 ? Blocks.OAK_LOG : Blocks.BIRCH_LOG), Direction.Axis.X));
				b.set(west, 3, z, Builder.slab(s(Blocks.SPRUCE_SLAB), false));
				b.set(west + in, 3, z, Builder.slab(s(Blocks.SPRUCE_SLAB), false));
			}
			for (int z : new int[] {za, zb})
				for (int y = 1; y <= 2; y++)
					b.set(west + in, y, z, s(Blocks.SPRUCE_FENCE));
			if (free(b, west + 2 * in, za + 1, za + 1))
				b.set(west + 2 * in, 1, za + 1, Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.Y));
		}
		// комора під протилежним муром: бочки, ящики з городиною (справжні, з харчами), сіно на сіні
		BlockState[] row = {s(Blocks.BARREL), Builder.facing(s(Blocks.BARREL), Direction.UP), net.mcreator.mythologyolenchik.decor.CityDecorBlocks.crate(n / 3),
				net.mcreator.mythologyolenchik.decor.CityDecorBlocks.crate(n / 3 + 1), Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y)};
		int k = 0;
		for (int z = z0 + 2; z <= z1 - 1 && k < row.length; z++) {
			if (!free(b, east, z, z))
				continue;
			BlockState st = Builder.facing(row[k++], flip ? EAST : WEST);
			b.set(east, 1, z, st);
			if ((st.is(Blocks.HAY_BLOCK) || st.is(Blocks.BARREL)) && k % 2 == 1)
				b.set(east, 2, z, st);
		}
		// ручний віз біля комори, дишлом до проїзду
		if (pw >= 9 && free(b, east - in * 2, z1 - 1, z1))
			Buildings.handCart(b, east - in * 2, 1, z1 - 1, flip ? EAST : WEST);
		// ліхтарі на бічних мурах
		for (int z = z0 + 2; z <= z1; z += 4)
			for (int x : new int[] {0, pw - 1})
				if (b.inChunk(x, 3, z) && !b.get(x, 3, z).isAir() && b.inChunk(x + (x == 0 ? 1 : -1), 3, z) && b.get(x + (x == 0 ? 1 : -1), 3, z).isAir())
					b.set(x + (x == 0 ? 1 : -1), 3, z, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(x == 0 ? EAST : WEST));
	}

	/** Клітинки x, z0..z1 на рівні 1–3 порожні, під ними — суцільна підлога. */
	private static boolean free(Builder b, int x, int z0, int z1) {
		for (int z = z0; z <= z1; z++) {
			if (!b.inChunk(x, 1, z) || !b.get(x, 0, z).isSolidRender(b.level, b.world(x, 0, z)))
				return false;
			for (int y = 1; y <= 3; y++)
				if (!b.get(x, y, z).isAir())
					return false;
		}
		return true;
	}
}
