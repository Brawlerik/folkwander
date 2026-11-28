package net.mcreator.mythologyolenchik.settlement;

import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.village.ElderEntity;
import net.mcreator.mythologyolenchik.settlement.Culture.Palette;
import net.mcreator.mythologyolenchik.home.HomeContent;

import javax.annotation.Nullable;

import java.util.function.Consumer;

import static net.minecraft.core.Direction.*;

/**
 * Процедурні будівлі селищ. Усе в локальних координатах (див. Builder): x — уздовж вулиці, z — углиб, фасад на −z.
 * Ділянка (plot): z=0 — паркан біля вулиці, хата з z=2, за нею подвір'я й город.
 * Важливо: випадкові числа беремо завжди в тому самому порядку, незалежно від того, який чанк зараз будується.
 */
final class Buildings {
	private Buildings() {
	}

	static final BlockState AIR = Blocks.AIR.defaultBlockState();
	private static final int NORMAL = 0, RICH = 1, ELDER = 2, PUSTKA = 3, TAVERN = 4;

	/** Килим (доріжка) — лише не впритул до дверей: на порозі люди мають ступати на голу підлогу. */
	static void carpet(Builder b, int x, int y, int z, BlockState st) {
		if (!b.inChunk(x, y, z) || !b.get(x, y, z).isAir())
			return;
		for (Direction d : Direction.Plane.HORIZONTAL) {
			int qx = x + d.getStepX(), qz = z + d.getStepZ();
			if (b.inChunk(qx, y, qz) && b.get(qx, y, qz).getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
				return;
		}
		b.set(x, y, z, st);
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	/** Хеш-шум без RandomSource — для речей, що залежать лише від позиції. */
	static int noise(int x, int z, int salt) {
		int h = x * 734287 + z * 912931 + salt * 1103515245;
		h ^= h >>> 13;
		h *= 0x5bd1e995;
		h ^= h >>> 15;
		return h & 0x7fffffff;
	}

	/** Ділянки з палісадником, включно зі старими збереженими хатами. */
	static boolean spacious(BuildingType t, int d, int pd) {
		return Village.isHouse(t) && (pd - d == 8 || pd - d == 14 || wideYard(t, d, pd));
	}

	static boolean wideYard(BuildingType type, int depth, int plotDepth) {
		return Village.isHouse(type) && (plotDepth - depth == 10 || plotDepth - depth == 19 || plotDepth - depth == 25);
	}

	static int hx(BuildingType t, int d, int pd) {
		if (CityHouses.row(t))
			return 0; // міський ряд: стіна до стіни, фасад — на тротуарі
		return wideYard(t, d, pd) ? 4 : spacious(t, d, pd) ? 3 : 2;
	}

	static int hz(BuildingType t, int d, int pd) {
		if (CityHouses.row(t))
			return 0;
		return spacious(t, d, pd) ? 5 : 2;
	}

	/** Двері вже поставленого дому (у міських кам'яниць вони залежать від типу дому). */
	static int doorX(SettlementData.Building b, Culture c) {
		return CityHouses.row(b.type()) ? CityHouses.doorX(b) : doorX(b.type(), c, b.w());
	}

	static int doorX(BuildingType t, Culture c, int w) {
		return switch (t) {
			case SHRINE -> w == CityCathedral.W && c.shrine != Culture.Shrine.MOSQUE ? CityCathedral.DOOR : w == ViyChurch.W && c.shrine == Culture.Shrine.BAROQUE ? ViyChurch.DOOR : switch(c.shrine) {
				case LOG, SMALL -> 3;
				case CROSS, MOSQUE -> 6;
				default -> 4;
			};
			case GRANARY, BAKERY, WHEELWRIGHT -> w / 2;
			case SMITHY, BARN, TAVERN, WAREHOUSE, BATHHOUSE, STABLE, COURTHOUSE, POST_OFFICE, INN, HOSPITAL, LIBRARY, MAYOR_HOUSE, GAMEHOUSE,
					CEMETERY, THEATRE, PARK, CITY_WELL, GUILD_HALL -> w / 2;
			case TRADING_HOUSE -> w / 2 + 1;
			case TOWNHOUSE, SHOP -> w / 2; // точніше — doorX(Building, Culture)
			case BARRACKS -> 4;
			case ELDER -> w >= 15 ? w / 2 : c.ukrainian ? 2 : w / 2; // ратуша міста — двері під вежею посередині
			case MILL -> 3;
			case RICH_HOUSE -> w == ViyManor.W ? ViyManor.DOOR : c.ukrainian ? 2 : w / 2;
			default -> c.ukrainian ? 2 : w / 2;
		};
	}

	static String loot(Culture c) {
		return switch (c) {
			case POLISSIA, HUTSUL -> "minecraft:chests/village/village_taiga_house";
			case TATAR -> "minecraft:chests/village/village_desert_house";
			case NORD -> "minecraft:chests/village/village_snowy_house";
			case STEP -> "minecraft:chests/village/village_savanna_house";
			default -> "minecraft:chests/village/village_plains_house";
		};
	}

	// ================================================================== ділянка

	static void plot(Builder b, Culture c, BuildingType t, int w, int d, int h, int pw, int pd, boolean garden, boolean fenced, RandomSource r) {
		Palette p = c.palette();
		if (CityHouses.row(t)) {
			CityHouses.build(b, c, t, w, d, h, pw, pd, r);
			return;
		}
		if (!Culture.CITY.get() && RuralBuildings.applies(t)) {
			RuralBuildings.build(b, c, t, w, d, h);
			return;
		}
		int hx = hx(t, d, pd), hz = hz(t, d, pd);
		Builder hb = b.shift(hx, 0, hz);
		if (t == BuildingType.TAVERN && h < 8 && Culture.CITY.get()) {
			// шинок у мурах — кам'яниця (CityTavern), а не сільська хата; зала всередині та сама
			CityTavern.build(hb, c, p, w, d, r);
			int dx = hx + doorX(t, c, w);
			for (int z = 0; z < hz; z++)
				for (int x = dx - 1; x <= dx + 1; x++)
					b.set(x, 0, z, s(Blocks.POLISHED_ANDESITE));
			if (pd - d >= 13)
				stable(b, c, p, d, pw, pd, r);
			return;
		}
		if (t == BuildingType.SHRINE && w == CityCathedral.W && c.shrine != Culture.Shrine.MOSQUE) {
			// у мурах — собор, а не сільська церква
			CityCathedral.build(hb, c, r);
			int dx = hx + CityCathedral.DOOR;
			for (int z = 0; z < hz; z++)
				for (int x = dx - 3; x <= dx + 3; x++)
					b.set(x, 0, z, s(Math.abs(x - dx) <= 1 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE));
			return;
		}
		if (t == BuildingType.SHRINE && w == ViyChurch.W && c.shrine == Culture.Shrine.BAROQUE) {
			ViyChurch.build(hb, c);
			churchyard(b, c, p, pw, pd, hz, d, hx + ViyChurch.DOOR);
			return;
		}
		if (t == BuildingType.RICH_HOUSE && w == ViyManor.W) {
			ViyManor.build(hb, c);
			int dx = hx + ViyManor.DOOR;
			for (int z = 0; z < hz - 1; z++)
				for (int x = dx - 1; x <= dx + 1; x++)
					b.set(x, 0, z, p.path);
			if (fenced)
				fence(b, c, p, pw, pd, dx, r, false);
			yard(b, c, p, w, d, pw, pd, hz, dx, garden, r, false, true);
			RuralDecor.manor(b, c, pw, pd, hz, dx);
			RuralDecor.cellar(b, p, d, pw, pd);
			return;
		}
				if (CityPublic.is(t)) {
			CityPublic.build(hb, c, t, w, d, r);
			if (!CityPublic.open(t)) {
				int dx = hx + doorX(t, c, w);
				for (int z = 0; z < hz; z++)
					for (int x = dx - 1; x <= dx + 1; x++)
						b.set(x, 0, z, s(Blocks.POLISHED_ANDESITE));
			}
			return;
		}
		if (t == BuildingType.ELDER && w >= 15 || t == BuildingType.BARRACKS || t == BuildingType.WAREHOUSE || t == BuildingType.BATHHOUSE || t == BuildingType.STABLE) {
			if (t == BuildingType.BATHHOUSE)
				CityHalls.bathhouse(hb, c, w, d, r);
			else if (t == BuildingType.STABLE)
				CityHalls.stable(hb, c, w, d, r);
			else if (t == BuildingType.ELDER)
				CityHalls.townHall(hb, c, w, d, r);
			else if (t == BuildingType.BARRACKS)
				CityHalls.barracks(hb, c, w, d, r);
			else
				CityHalls.warehouse(hb, c, w, d, r);
			int dx = hx + doorX(t, c, w);
			for (int z = 0; z < hz; z++)
				for (int x = dx - 1; x <= dx + 1; x++)
					b.set(x, 0, z, s(Blocks.POLISHED_ANDESITE));
			return;
		}
		boolean roomy = spacious(t, d, pd);
		// вид хати — від місця ділянки (у кожному чанку однаковий), не з r: решта села не зсувається
		HouseLooks.Look look = Village.isHouse(t) ? HouseLooks.pick(c, b.world(0, 0, 0)) : null;
		switch (t) {
			case HOUSE -> house(hb, c, w, d, h, r, NORMAL, look, roomy);
			case RICH_HOUSE -> house(hb, c, w, d, h, r, RICH, look, roomy);
			case ELDER -> house(hb, c, w, d, h, r, ELDER, look, roomy);
			case PUSTKA -> house(hb, c, w, d, h, r, PUSTKA, look, roomy);
			case TAVERN -> {
				if (h >= 8)
					Inns.house(hb, c, w, d, r);
				else {
					house(hb, c, w, d, h, r, TAVERN, null, false);
					tavernPorch(hb, p, doorX(t, c, w), w);
				}
			}
			case SMITHY -> smithy(hb, c, w, d, h);
			case MILL -> {
				if (w >= 13 && h == 7)
					VillageMills.water(hb, c);
				else if (w >= 13 && h == 11)
					VillageMills.tower(hb, c);
				else if (w >= 13 && h == 12)
					VillageMills.gallery(hb, c);
				else if (w >= 13)
					VillageMills.wind(hb, c);
				else
					mill(hb, c);
			}
			case BARN -> barn(hb, c, w, d, h, r);
			case SHRINE -> shrine(hb, c, w, d);
			default -> {
			}
		}
		if (look != null && t != BuildingType.PUSTKA) {
			Palette lp = HouseLooks.palette(c, look);
			HouseLooks.dress(hb, c, lp, look, look.roof(), w, d, h, doorX(t, c, w), roomy, r);
		}
		if (Village.isHouse(t) && t != BuildingType.PUSTKA)
			VillageDetails.house(hb, c, look == null ? p : HouseLooks.palette(c, look), w, d, h, doorX(t,c,w));
		int dx = hx + doorX(t, c, w);
		BlockState path = t == BuildingType.PUSTKA ? s(Blocks.COARSE_DIRT) : p.path;
		for (int z = 0; z < hz; z++)
			b.set(dx, 0, z, path);
		if (fenced)
			fence(b, c, p, pw, pd, dx, r, t == BuildingType.PUSTKA);
		if (t == BuildingType.HOUSE || t == BuildingType.RICH_HOUSE || t == BuildingType.ELDER || t == BuildingType.PUSTKA)
			yard(b, c, p, w, d, pw, pd, hz, dx, garden, r, t == BuildingType.PUSTKA, false);
		if (t == BuildingType.SHRINE && c.shrine != Culture.Shrine.MOSQUE)
			{
				graves(b, c, p, pw, hz + d + 1, pd - 2, r);
				churchApproach(b, pw, pd, hz, d, dx);
			}
		if (t == BuildingType.TAVERN && pd - d >= 13)
			stable(b, c, p, d, pw, pd, r);
		if (!Culture.CITY.get())
			RuralDecor.plot(b, c, t, w, d, h, pw, pd, hx, hz, dx);
		// ТЗ II.6/II.9: прохід від вулиці до дверей — вільний (жодних діжок, лав, сіна, кущів на стежці), для шинку — утричі ширший
		corridor(b, dx, hz, t == BuildingType.TAVERN ? 1 : 0);
	}

	/**
	 * ТЗ II.5: задній двір без городу — не голий прямокутник утоптаної землі: спориш і трава з витоптаною стежкою до
	 * повітки, біля тину — кропива й лопухи (папороть), курник із сідалом, колода-рубанка з сокирою (стовп), копичка дров.
	 */
	private static void backyard(Builder b, Culture c, Palette p, int pw, int pd, int by, RandomSource r) {
		if (pd - by < 5 || c == Culture.TATAR)
			return;
		for (int z = by + 1; z < pd - 1; z++)
			for (int x = 1; x < pw - 1; x++) {
				if (!b.inChunk(x, 1, z) || !b.get(x, 1, z).isAir())
					continue;
				BlockState g = b.get(x, 0, z);
				if (!g.is(p.yard.getBlock()) && !g.is(Blocks.COARSE_DIRT) && !g.is(Blocks.DIRT) && !g.is(Blocks.PACKED_MUD))
					continue;
				int n = Math.floorMod(noise(x, z, 5), 10);
				boolean trodden = x == pw / 2; // одна витоптана стежка до повітки, без латок посеред трави
				b.set(x, 0, z, trodden ? p.path : s(Blocks.GRASS_BLOCK));
				boolean edge = x == 1 || x == pw - 2 || z == pd - 2;
				if (!trodden && (edge ? n < 5 : n == 7))
					b.set(x, 1, z, edge && n < 2 ? s(Blocks.FERN) : s(Blocks.GRASS));
			}
		farmstead(b, c, p, pw, pd, by);
		// курник у задньому куті: дощаний, з дахом-півблоками, сідало й гніздо (сіно)
		int cx = pw - 4, cz = pd - 4;
		if (cx > pw / 2 + 1 && cz > by + 2) {
			for (int x = cx; x <= cx + 2; x++)
				for (int z = cz; z <= cz + 2; z++) {
					boolean wall = x == cx || x == cx + 2 || z == cz + 2;
					b.set(x, 0, z, p.path);
					b.set(x, 1, z, wall ? p.planks : AIR);
					b.set(x, 2, z, wall && z == cz + 2 ? p.planks : AIR);
					b.set(x, 3, z, Builder.slab(p.roofSlab, false));
				}
			b.set(cx, 2, cz, p.fence);
			b.set(cx + 2, 2, cz, p.fence);
			b.set(cx + 1, 1, cz + 1, s(Blocks.HAY_BLOCK));
			b.set(cx + 1, 2, cz + 1, Builder.slab(p.planksSlab, true));
		}
	}

	/** Вільна клітинка заднього двору: трава, над нею нічого. */
	private static boolean grassy(Builder b, int x, int z) {
		return b.inChunk(x, 1, z) && b.get(x, 1, z).isAir() && b.get(x, 0, z).is(Blocks.GRASS_BLOCK);
	}

	/**
	 * ТЗ II.5: ліва половина заднього двору — не порожній прямокутник, а господарство: грядки, садок, стіжок із дровами
	 * чи пасіка (вид — за місцем ділянки, тож однаковий у всіх чанках).
	 */
	private static void farmstead(Builder b, Culture c, Palette p, int pw, int pd, int by) {
		int x0 = 2, x1 = pw / 2 - 2, z0 = by + 3, z1 = pd - 3;
		if (x1 - x0 < 2 || z1 - z0 < 3)
			return;
		BlockPos o = b.world(0, 0, 0);
		int kind = Math.floorMod(noise(o.getX(), o.getZ(), 77), 4);
		RandomSource r = RandomSource.create(o.asLong() ^ 0x5DEECE66DL);
		switch (kind) {
			case 0 -> { // грядки: дві-три смуги ріллі з доріжками між ними
				BlockState farm = s(Blocks.FARMLAND).setValue(FarmBlock.MOISTURE, 7);
				for (int z = z0; z <= z1; z++) {
					if ((z - z0) % 3 == 2)
						continue;
					BlockState crop = crop(c, r);
					for (int x = x0; x <= x1; x++) {
						int age = r.nextInt(8);
						if (!grassy(b, x, z))
							continue;
						b.set(x, 0, z, farm);
						if (crop.getBlock() instanceof CropBlock cb)
							b.set(x, 1, z, cb.getStateForAge(Math.min(cb.getMaxAge(), age)));
						else if (age < 3)
							b.set(x, 1, z, crop);
					}
				}
			}
			case 1 -> { // садок: деревця рядком з лунками, під ними трава й квіти
				BlockState log = c == Culture.TATAR ? s(Blocks.ACACIA_LOG) : s(Blocks.OAK_LOG);
				BlockState leaves = c == Culture.NORD ? s(Blocks.SPRUCE_LEAVES) : s(Blocks.CHERRY_LEAVES);
				if (c != Culture.NORD && (o.getX() + o.getZ() & 1) == 0)
					leaves = s(Blocks.OAK_LEAVES);
				for (int z = z0 + 1; z <= z1 - 1; z += 4)
					for (int x = x0 + 1; x <= x1; x += 4)
						if (grassy(b, x, z)) {
							b.set(x, 0, z, s(Blocks.ROOTED_DIRT));
							b.tree(x, 1, z, log, leaves, 4, RandomSource.create(o.asLong() + x * 31L + z));
						}
				for (int z = z0; z <= z1; z++)
					for (int x = x0; x <= x1; x++)
						if (grassy(b, x, z) && noise(x, z, 9) % 7 == 0)
							b.set(x, 1, z, (x + z) % 2 == 0 ? s(Blocks.DANDELION) : s(Blocks.POPPY));
			}
			case 2 -> { // стіжок сіна й поліна, колода-рубанка
				for (int x = x0; x <= Math.min(x1, x0 + 3); x++)
					for (int y = 1; y <= 2; y++)
						if (y == 1 ? grassy(b, x, z1) : b.inChunk(x, y, z1) && b.get(x, y, z1).isAir())
							b.set(x, y, z1, Builder.axis(p.log, Direction.Axis.X));
				int hx = x0 + 1, hz = z0 + 1;
				for (int x = hx; x <= hx + 1; x++)
					for (int z = hz; z <= hz + 1; z++)
						if (grassy(b, x, z))
							b.set(x, 1, z, s(Blocks.HAY_BLOCK));
				if (b.inChunk(hx, 2, hz) && b.get(hx, 1, hz).is(Blocks.HAY_BLOCK))
					b.set(hx, 2, hz, s(Blocks.HAY_BLOCK));
				if (grassy(b, x1, z0 + 2))
					b.set(x1, 1, z0 + 2, s(Blocks.STRIPPED_OAK_LOG));
				if (grassy(b, x1 - 1, z0 + 2))
					b.set(x1 - 1, 1, z0 + 2, s(Blocks.CHAIN));
			}
			default -> { // пасіка: вулики рядком серед квітів
				for (int x = x0; x <= x1; x += 2)
					if (grassy(b, x, z0 + 1))
						b.set(x, 1, z0 + 1, Builder.facing(s(DecorBlocks.VULYK), SOUTH));
				for (int z = z0 + 3; z <= z1; z++)
					for (int x = x0; x <= x1; x++)
						if (grassy(b, x, z) && noise(x, z, 4) % 3 != 0)
							b.set(x, 1, z, switch (Math.floorMod(noise(x, z, 6), 4)) {
								case 0 -> s(Blocks.CORNFLOWER);
								case 1 -> s(Blocks.OXEYE_DAISY);
								case 2 -> s(Blocks.POPPY);
								default -> s(Blocks.ALLIUM);
							});
			}
		}
	}

	/** Прибрати все, що стоїть на стежці від хвіртки до порога (крім дверей, хвіртки, сходинок і ліхтарів над головою). */
	static void corridor(Builder b, int dx, int hz, int half) {
		for (int z = 0; z < hz; z++)
			for (int x = dx - half; x <= dx + half; x++)
				for (int y = 1; y <= 2; y++) {
					if (!b.inChunk(x, y, z))
						continue;
					BlockState st = b.get(x, y, z);
					if (st.isAir() || st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
							|| st.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock
							|| st.getBlock() instanceof net.minecraft.world.level.block.StairBlock
							|| st.getBlock() instanceof net.minecraft.world.level.block.SlabBlock
							|| st.getBlock() instanceof net.minecraft.world.level.block.FenceBlock && z == 0 && x != dx)
						continue;
					// стовпчики огорожі обабіч хвіртки в широкому проході шинку лишаються; на самій стежці — геть
					b.set(x, y, z, Blocks.AIR.defaultBlockState());
				}
	}

	private static void tavernPorch(Builder b, Palette p, int door, int w) {
		int left = Math.max(1, door - 4), right = Math.min(w - 2, door + 4);
		for (int x = left; x <= right; x++) {
			b.set(x, 0, -2, p.floor);
			b.set(x, 0, -1, p.floor);
			b.set(x, 3, -2, Builder.stairs(p.roofStairs, SOUTH, false));
			b.set(x, 4, -1, Builder.slab(p.roofSlab, false));
		}
		for (int x : new int[] {left, right}) {
			b.fill(x, 1, -2, x, 2, -2, s(Blocks.SPRUCE_FENCE));
			b.set(x, 2, -1, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(NORTH));
		}
		b.set(left + 1, 1, -1, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
		b.set(right - 1, 1, -1, Builder.facing(s(Blocks.BARREL), UP));
		b.set(right - 1, 2, -1, VesselBlock.of(PotteryForm.JUG));
		b.set(door + 1, 3, -1, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.SIGNS[2]), NORTH));
	}

	private static void churchyard(Builder b, Culture c, Palette p, int pw, int pd, int hz, int d, int door) {
		graves(b, c, p, pw, hz + d + 1, pd - 2, RandomSource.create(b.world(0,0,0).asLong()));
		churchApproach(b, pw, pd, hz, d, door);
	}

	private static void churchApproach(Builder b, int pw, int pd, int hz, int depth, int door) {
		BlockState approach = s(Blocks.GRAVEL);
		for (int z = 0; z < hz; z++)
			for (int x = door - 1; x <= door + 1; x++)
				b.set(x, 0, z, approach);
		int side = pw - 1;
		for (int z = 1; z <= pd - 2; z++)
			b.set(side, 0, z, approach);
		for (int x = door; x <= side; x++)
			b.set(x, 0, 1, approach);
	}

	/** Конюшня позаду шинку: загорода з ворітьми, під навісом — сіно, корито з водою; стежка вздовж шинку від вулиці. */
	private static void stable(Builder b, Culture c, Palette p, int d, int pw, int pd, RandomSource r) {
		int z0 = 2 + d + 3, z1 = pd - 2, x0 = 1, x1 = pw - 2;
		BlockState fence = s(DecorBlocks.POLE_FENCE), path = p.path;
		// стежка: від вулиці вздовж бічної стіни шинку до воріт — широка, щоб пройшов кінь із вершниками
		for (int z = 1; z <= z0 - 1; z++)
			for (int x = Math.max(7, pw - 4); x <= x1; x++) {
				b.set(x, 0, z, path);
				for (int y = 1; y <= 3; y++)
					b.set(x, y, z, AIR);
			}
		for (int x = 7; x <= x1; x++)
			for (int z = 2 + d; z <= z0 - 1; z++) {
				b.set(x, 0, z, path);
				for (int y = 1; y <= 3; y++)
					b.set(x, y, z, AIR);
			}
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				for (int y = 1; y <= 5; y++)
					b.set(x, y, z, AIR);
				b.set(x, 0, z, r.nextInt(4) == 0 ? s(Blocks.COARSE_DIRT) : r.nextInt(5) == 0 ? s(Blocks.ROOTED_DIRT) : s(Blocks.GRASS_BLOCK));
				boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
				if (!edge)
					continue;
				if (z == z0 && (x == 8 || x == 9))
					b.gate(x, 1, z, s(Blocks.SPRUCE_FENCE_GATE), NORTH);
				else
					b.set(x, 1, z, fence);
			}
		// навіс у глибині: стовпи, задня й бічна стіни, дах
		int sz = z1 - 3;
		for (int y = 1; y <= 3; y++) {
			b.set(x0 + 1, y, sz, Builder.axis(p.log, Direction.Axis.Y));
			b.set(x0 + 5, y, sz, Builder.axis(p.log, Direction.Axis.Y));
			for (int x = x0 + 1; x <= x0 + 5; x++)
				b.set(x, y, z1 - 1, p.planks);
			for (int z = sz + 1; z <= z1 - 2; z++)
				b.set(x0 + 1, y, z, p.planks);
		}
		for (int x = x0; x <= x0 + 6; x++)
			for (int z = sz - 1; z <= z1; z++)
				b.set(x, 4, z, Builder.slab(p.planksSlab, false));
		b.set(x0 + 2, 1, z1 - 2, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.X));
		b.set(x0 + 3, 1, z1 - 2, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.X));
		b.set(x0 + 2, 2, z1 - 2, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Z));
		b.set(x0 + 4, 1, sz + 1, s(Blocks.BARREL));
		b.set(x0 + 4, 2, sz + 1, s(Blocks.LANTERN));
		// корито й сіно біля воріт
		b.set(x1 - 2, 1, z1 - 1, s(Blocks.WATER_CAULDRON).setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
		b.set(x1 - 3, 1, z1 - 1, s(Blocks.WATER_CAULDRON).setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
		b.set(x1 - 1, 1, z1 - 3, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
	}

	/** Вирівняти ділянку на рівні підлоги й плавно звести до неї землю навколо (3 блоки). Окремий прохід — до всіх будівель. */
	static void terraform(Builder b, Palette p, int pw, int pd) {
		terraform(b, p, pw, pd, false);
	}

	static void terraform(Builder b, Palette p, int pw, int pd, boolean shore) {
		terraform(b, p, pw, pd, shore, false);
	}

	/** city — ділянка в мурах: землю довкола неї (між ділянками, вулицями й муром) рівняє мур (SettlementPieces.Wall), без укосів. */
	static void terraform(Builder b, Palette p, int pw, int pd, boolean shore, boolean city) {
		terraform(b, p, pw, pd, shore, city, new int[0]);
	}

	static void terraform(Builder b, Palette p, int pw, int pd, boolean shore, boolean city, int[] occupied) {
		BlockState dirt = s(Blocks.DIRT);
		boolean live = b.level instanceof net.minecraft.world.level.Level;
		// дерева довкола ділянки: стовбур і крона прибираються разом (до 5 блоків від огорожі), щоб не лишалося ні голих
		// стовбурів, ні листя в повітрі; що перейшло через межу чанка — доприбирає Trees.tidy, коли чанки завантажаться
		// ТЗ II.3: дерево, що росте до 8 блоків від огорожі й накриває ділянку кроною, рубаємо цілком (стовбур + крона),
		// а не стрижемо крону по межі ділянки
		for (int x = -8; x <= pw + 7; x++)
			for (int z = -8; z <= pd + 7; z++) {
				if (shore && x >= pw && z >= 3 && z <= 11)
					continue;
				if (!b.inChunk(x, 0, z))
					continue;
				int dist = Math.max(Math.max(-x, x - (pw - 1)), Math.max(-z, z - (pd - 1)));
				BlockPos column = b.world(x, 0, z);
				if (dist > 0 && SettlementPieces.insidePlots(occupied, column.getX(), column.getZ()))
					continue;
				if (dist > 5) {
					if (live)
						continue;
					int gg = b.ground(x, z);
					boolean trunk = false;
					for (int y = gg + 1; y <= gg + 3 && !trunk; y++)
						trunk = b.get(x, y, z).is(net.minecraft.tags.BlockTags.LOGS) && !b.get(x, gg, z).is(net.minecraft.tags.BlockTags.LOGS);
					if (trunk && overhangs(b, x, z, gg, pw, pd))
						b.clearTrees(x, z, gg + 1, 34, true);
					continue;
				}
				if (live && b.level instanceof net.minecraft.server.level.ServerLevel sl) {
					// у живому світі (село розбудовується) — рубаємо дерево цілком
					if (dist <= 1)
						for (int y = -2; y <= 30; y++) {
							BlockPos wp = b.world(x, y, z);
							if (Trees.woody(sl.getBlockState(wp)))
								Trees.fell(sl, wp);
						}
					if (dist <= 0)
						b.clearTrees(x, z, -6, 34, false);
					continue;
				}
				// у світі, що генерується: на самій ділянці — усе дерево; довкола (до 5 блоків) — лише стовбури, що там ростуть
				// (їхню крону, що лишилась без стовбура, доприбирає Trees.tidy). Крони дерев, що ростуть за межею, не стрижемо —
				// інакше біля села стоять дерева з обрізаними наполовину кронами
				if (dist <= 0)
					b.clearTrees(x, z, -6, 34, true);
				else {
					int gg = b.ground(x, z);
					boolean trunk = false;
					for (int y = gg + 1; y <= gg + 3 && !trunk; y++)
						trunk = b.get(x, y, z).is(net.minecraft.tags.BlockTags.LOGS);
					if (trunk)
						b.clearTrees(x, z, gg + 1, 34, true);
					else if (dist <= 1)
						b.clearTrees(x, z, -6, 6, true); // над огорожею — лише низьке гілля
				}
			}
		for (int x = -5; x <= pw + 4; x++)
			for (int z = -5; z <= pd + 4; z++) {
				if (shore && x >= pw && z >= 3 && z <= 11)
					continue;
				if (!b.inChunk(x, 0, z))
					continue;
				int dist = Math.max(Math.max(-x, x - (pw - 1)), Math.max(-z, z - (pd - 1)));
				BlockPos column = b.world(x, 0, z);
				if (dist > 0 && SettlementPieces.insidePlots(occupied, column.getX(), column.getZ()))
					continue;
				int g = b.ground(x, z);
				// лава з печер у дворі чи попід ним — засипати каменем (у місті двір стояв над лавовим озерцем)
				if (dist <= 2)
					for (int y = Math.min(g, 0) - 4; y <= Math.max(g, 1); y++)
						if (b.get(x, y, z).getFluidState().is(net.minecraft.tags.FluidTags.LAVA))
							b.set(x, y, z, y >= 0 && dist > 0 ? p.yard : s(Blocks.STONE));
				// у місті тротуар перед фасадом (z = −1) — частина ділянки: мур його не рівняє
				if (dist <= 0 || city && z == -1 && x >= 0 && x < pw) {
					b.clearNatural(x, 1, Math.max(24, g), z);
					if (g < 0)
						b.foundation(x, -1, z, dirt);
					b.set(x, 0, z, p.yard);
				} else if (city) {
					// укіс від однієї ділянки врізався в двір сусідньої (ями й уступи між домами) — у місті землю довкола рівняє мур
				} else if (g > dist - 1) {
					// укіс починається за крок від огорожі: попід самим парканом — рівна смужка на рівні двору, а не земля впритул
					int h = dist - 1;
					b.clearNatural(x, h + 1, g, z);
					if (Builder.natural(b.get(x, h, z)) && !b.get(x, h, z).isAir())
						b.set(x, h, z, dist <= 2 || Culture.CITY.get() ? p.yard : s(Blocks.GRASS_BLOCK)); // далі від огорожі укіс заростає травою, як природний схил
				} else if (g < -dist) {
					for (int y = g + 1; y < -dist; y++)
						if (b.get(x, y, z).canBeReplaced())
							b.set(x, y, z, dirt);
					if (b.get(x, -dist, z).canBeReplaced())
						b.set(x, -dist, z, dist <= 1 || Culture.CITY.get() ? p.yard : s(Blocks.GRASS_BLOCK));
				}
			}
	}

	private static void fence(Builder b, Culture c, Palette p, int pw, int pd, int gateX, RandomSource r, boolean broken) {
		boolean high = c == Culture.TATAR;
		boolean pots = c.ukrainian && (p.fence.getBlock() == SettlementContent.wattle || p.fence.getBlock() == DecorBlocks.POLE_FENCE);
		// ворота для воза — на два прольоти поряд із хвірткою (тільки на просторих ділянках)
		int cartGate = pw >= 15 ? pw - 4 : -1;
		for (int x = 0; x < pw; x++)
			for (int z = 0; z < pd; z++) {
				if (!(x == 0 || x == pw - 1 || z == 0 || z == pd - 1))
					continue;
				boolean skip = broken && r.nextInt(3) == 0;
				boolean pot = pots && z == 0 && r.nextInt(14) == 0;
				if (z == 0 && (x == cartGate || x == cartGate + 1) && !broken) {
					b.gate(x, 1, z, p.gate, NORTH);
					continue;
				}
				if (z == 0 && x == gateX) {
					if (!broken)
						b.gate(x, 1, z, p.gate.hasProperty(BlockStateProperties.OPEN) ? p.gate.setValue(BlockStateProperties.OPEN, true) : p.gate, NORTH);
					continue;
				}
				if (skip)
					continue;
				if (!broken && pw >= 9 && pd >= 12 && (x == 0 || x == pw - 1) && z == pd - 3) {
					b.gate(x, 1, z, p.gate, x == 0 ? WEST : EAST);
					b.set(x, 0, z, p.path);
					continue;
				}
				b.set(x, 1, z, p.fence);
				if (high)
					b.set(x, 2, z, p.fence);
				else if (pot)
					b.set(x, 2, z, VesselBlock.of(x % 2 == 0 ? PotteryForm.POT : PotteryForm.JUG));
			}
	}

	private static void yard(Builder b, Culture c, Palette p, int w, int d, int pw, int pd, int hz, int dx, boolean garden, RandomSource r, boolean ruin, boolean manor) {
		// палісадник: квіти перед хатою (на просторій ділянці — кілька рядів і вишня)
		int rows = Math.max(1, hz - 2);
		for (int z = 1; z <= rows; z++)
			for (int x = 1; x < pw - 1; x++) {
				int f = r.nextInt(z == rows ? 6 : 9);
				if (x == dx || c == Culture.TATAR || f > 2 || b.inChunk(x, 0, z) && b.get(x, 0, z).is(p.path.getBlock()))
					continue;
				// ґанок (стовпці біля дверей) і все, що вже стоїть, квіти не займають; квітка — лише на твердій землі
				if (Math.abs(x - dx) <= 1 && z >= hz - 2)
					continue;
				if (b.inChunk(x, 1, z) && (!b.get(x, 1, z).isAir() || !b.get(x, 0, z).isSolid() || !b.get(x, 2, z).isAir()))
					continue;
				if (ruin) {
					b.set(x, 1, z, f == 0 ? s(Blocks.DEAD_BUSH) : s(Blocks.GRASS));
					continue;
				}
				BlockState fl = switch (c) {
					case NORD, HUTSUL -> f == 0 ? s(Blocks.FERN) : s(Blocks.OXEYE_DAISY);
					default -> f == 0 ? s(Blocks.POPPY) : f == 1 ? s(Blocks.CORNFLOWER) : s(Blocks.OXEYE_DAISY);
				};
				b.set(x, 1, z, fl);
			}
		if (c.ukrainian && !ruin) {
			b.tall(1, 1, 1, s(Blocks.SUNFLOWER));
			b.tall(pw - 2, 1, 1, s(Blocks.SUNFLOWER));
			// вишня в палісаднику — з того боку, де нема хвіртки
			if (hz >= 5 && p.leaves != null) {
				int tx = pw - 3;
				if (tx - 2 > hx(BuildingType.HOUSE, d, pd) + w)
					b.tree(tx, 1, 2, s(Blocks.CHERRY_LOG), s(Blocks.CHERRY_LEAVES), 5, r);
			}
		}
		int by = hz + d;
		if (ruin) {
			for (int x = 1; x < pw - 1; x++)
				for (int z = by; z < pd - 1; z++)
					if (r.nextInt(3) == 0)
						b.set(x, 1, z, r.nextBoolean() ? s(Blocks.GRASS) : s(Blocks.DEAD_BUSH));
			return;
		}
		boolean roomy = hz == 5 && (pd - d == 10 || pd - d == 19 || pd - d == 25);
		if (roomy)
			yardWalks(b, p, pw, pd, hz, by, garden);
		boolean orchard = roomy && garden && (manor || p.leaves != null && r.nextInt(3) == 0);
		// дрова й сіно на задньому дворі
		int wood = roomy ? pw - 5 : pw - 3;
		b.set(wood, 1, by, Builder.axis(p.log, Direction.Axis.X));
		if (!roomy)
			b.set(wood, 2, by, Builder.axis(p.log, Direction.Axis.X));
		// ТЗ II.4: без городу в куті стоїть дровітня (VillageDetails.yard) — стіг не ховаємо під її дашок
		boolean shed = !garden && pw >= 10 && pd - by >= 3;
		if (c.ukrainian)
			b.set(shed ? Math.max(1, pw / 2 - 2) : 2, 1, shed ? by + 3 : by, Builder.facing(s(DecorBlocks.STIH), NORTH));
		else if (c == Culture.TATAR)
			b.set(2, 1, by, Builder.facing(s(DecorBlocks.MANGAL), SOUTH));
		else if (c == Culture.NORD)
			b.set(2, 1, by, Builder.facing(s(DecorBlocks.SANI), EAST));
		else
			b.set(2, 1, by, s(Blocks.HAY_BLOCK));
		yardDecor(b, c, p, pw, pd, by, garden, r);
		VillageDetails.yard(b,c,p,pw,pd,by,garden);
		if (roomy) {
			b.set(pw - 2, 1, by + 1, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 2));
			b.set(pw - 4, 1, 2, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
			if (manor) {
				carriageShelter(b, p, hz + 2);
			} else if (c.ukrainian && r.nextInt(4) == 0) {
				b.set(1, 1, hz + 1, Builder.facing(s(DecorBlocks.BALIA), EAST));
			}
		}
		if (!garden) {
			if (roomy && pd - by >= 12) {
				int corner = pd - 5;
				if (pd - d == 25) {
					b.set(pw - 6, 1, corner, Builder.facing(s(DecorBlocks.BALIA), WEST));
					b.set(pw - 7, 1, corner + 1, s(Blocks.BARREL));
				}
				for (int z = corner - 2; z <= corner + 1; z++)
					for (int x = pw - 8; x <= pw - 5; x++) {
						if ((x + z) % 3 == 0)
							b.set(x, 1, z, s(Blocks.FERN));
						else if ((x + z) % 3 == 1)
							b.set(x, 1, z, s(Blocks.POPPY));
					}
				b.set(pw - 5, 1, corner, Builder.facing(s(DecorBlocks.LAVA), EAST));
				b.set(pw - 5, 1, corner - 3, Builder.facing(s(Blocks.BEEHIVE), EAST));
			}
			backyard(b, c, p, pw, pd, by, r);
			return;
		}
		if (pd - d == 25 && pw >= 14) {
			// The cellar occupies the far left, with a service yard beyond the path on its right.
			for (int z = pd - 7; z <= pd - 4; z++)
				for (int x = pw - 7; x <= pw - 5; x++)
					b.set(x, 1, z, (z + x) % 3 == 0 ? s(Blocks.POPPY) : s(Blocks.SWEET_BERRY_BUSH).setValue(net.minecraft.world.level.block.SweetBerryBushBlock.AGE, 2));
			b.set(pw - 5, 1, pd - 3, Builder.facing(s(DecorBlocks.LAVA), WEST));
			b.set(pw - 2, 1, pd - 5, Builder.facing(s(DecorBlocks.VULYK), WEST));
		}
		// город
		int z0 = by + 2, z1 = pd - (pd - d == 25 && pw >= 15 ? 15 : pd - d == 25 ? 9 : 2); // льох тепер за городом
		BlockState farm = s(Blocks.FARMLAND).setValue(FarmBlock.MOISTURE, 7);
		for (int z = z0; z <= z1; z++) {
			BlockState crop = crop(c, r);
			for (int x = 1; x < pw - 1; x++) {
				// Дві грядки, суха доріжка посередині й окремі лунки з водою.
				if (x == pw / 2 || x == pw / 2 + 1) {
					b.set(x, 0, z, p.path);
					b.set(x, 1, z, AIR);
					continue;
				}
				if (roomy && (x >= pw - 3 || orchard && x >= pw / 2 + 2))
					continue;
				if ((z - z0) % 8 == Math.min(3, (z1 - z0) % 8) && (x == Math.max(1, pw / 2 - 3) || x == pw / 2 + 3)) {
					b.set(x, -1, z, p.foundation);
					b.set(x, 0, z, s(Blocks.WATER));
					b.set(x, 1, z, AIR);
					continue;
				}
				b.set(x, 0, z, farm);
				int age = r.nextInt(8);
				if (crop.getBlock() == Blocks.PUMPKIN || crop.getBlock() == Blocks.MELON) {
					if (age < 3)
						b.set(x, 1, z, crop);
				} else if (crop.getBlock() instanceof CropBlock cb) {
					b.set(x, 1, z, cb.getStateForAge(Math.min(cb.getMaxAge(), age)));
				}
			}
		}
		if (pw >= 9)
			pen(b, c, p, z1);
		// Дерево має власну земляну лунку, а не стовбур посеред посівів.
		if (orchard) {
			int x = pw - 6;
			b.tree(x, 1, by + 5, s(Blocks.CHERRY_LOG), s(Blocks.CHERRY_LEAVES), 5, r);
			if (z1 - 2 >= by + 10)
				b.tree(x, 1, z1 - 2, p.log, p.leaves == null ? s(Blocks.OAK_LEAVES) : p.leaves, 5, r);
			b.set(pw - 2, 1, by + 5, Builder.facing(s(DecorBlocks.LAVA), WEST));
			b.set(pw - 2, 1, z1, Builder.facing(s(DecorBlocks.VULYK), WEST));
		} else if (p.leaves != null) {
			int x = roomy ? pw - 5 : pw - 3;
			b.set(x, 0, z1, p.yard);
			b.set(x, 1, z1, AIR);
			if (z1 - by >= 5 && pd - z1 >= 3)
				b.tree(x, 1, z1, p.log, p.leaves, 4, r);
		}
	}

	private static void carriageShelter(Builder b, Palette p, int front) {
		// Односхила повітка для колеса й реманенту. Вхід з боку палісадника.
		for (int x = 1; x <= 3; x++)
			for (int z = front; z <= front + 3; z++) {
				b.set(x, 0, z, s(Blocks.PACKED_MUD));
				b.set(x, x == 1 ? 4 : 3, z, Builder.slab(p.roofSlab, x == 2));
			}
		for (int z : new int[] {front, front + 3}) {
			b.fill(1, 1, z, 1, 3, z, Builder.axis(p.log, Direction.Axis.Y));
			b.fill(3, 1, z, 3, 2, z, Builder.axis(p.log, Direction.Axis.Y));
		}
		b.set(2, 1, front + 3, Builder.facing(s(Blocks.BARREL), UP));
		b.set(3, 1, front + 2, s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.SACK));
	}

	private static void yardWalks(Builder b, Palette p, int pw, int pd, int hz, int back, boolean garden) {
		int right = pw - 3;
		for (int x = 2; x <= right; x++)
			b.set(x, 0, hz - 2, p.path);
		for (int z = hz - 2; z <= pd - 3; z++)
			b.set(right, 0, z, p.path);
		for (int x = right; x < pw; x++)
			b.set(x, 0, pd - 3, p.path);
		int link = garden ? back + 1 : back;
		for (int x = pw / 2; x <= right; x++)
			b.set(x, 0, link, p.path);
	}

	/**
	 * Хлівець у кутку городу: загорода з тину на 3×3 з хвірткою, під дашком — солома й гніздо, корито з водою. Тут живуть
	 * свої кури (а в багатих — і свиня): худоба має дім, і хазяїн знає, де його льоха. Village.pen — середина загороди.
	 */
	private static void pen(Builder b, Culture c, Palette p, int z1) {
		int zf = z1 - 3;
		for (int x = 1; x <= 4; x++)
			for (int z = zf; z <= z1; z++) {
				b.set(x, 0, z, x == 4 || z == zf ? p.path : p.yard);
				b.set(x, 1, z, AIR);
				b.set(x, 2, z, AIR);
			}
		for (int z = zf; z <= z1; z++) {
			b.set(1, 1, z, p.fence);
			b.set(4, 1, z, p.fence);
		}
		for (int x = 2; x <= 3; x++) {
			b.set(x, 1, z1, p.fence);
			if (x == 2)
				b.gate(x, 1, zf, p.gate.setValue(net.minecraft.world.level.block.FenceGateBlock.OPEN, false), NORTH);
			else
				b.set(x, 1, zf, p.fence);
		}
		// дашок над задньою половиною на стовпчику
		b.set(3, 1, z1 - 1, Builder.axis(p.log, Direction.Axis.Y));
		for (int x = 1; x <= 3; x++)
			for (int z = z1 - 1; z <= z1; z++)
				b.set(x, 2, z, c == Culture.TATAR ? Builder.slab(p.planksSlab, false) : Builder.slab(p.roofSlab, false));
		b.set(2, 1, z1 - 1, s(Blocks.HAY_BLOCK));
		b.set(3, 1, z1 - 1, s(Blocks.WATER_CAULDRON).setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
	}

	private static BlockState crop(Culture c, RandomSource r) {
		int i = r.nextInt(8);
		return switch (c) {
			case TATAR -> i < 2 ? s(Blocks.WHEAT) : i < 3 ? s(Blocks.MELON) : i < 4 ? s(Blocks.BEETROOTS) : i < 6 ? s(DecorBlocks.GRAPE_CROP) : s(DecorBlocks.TOBACCO_CROP);
			case NORD -> i < 3 ? s(Blocks.POTATOES) : i < 5 ? s(Blocks.BEETROOTS) : i < 7 ? s(Blocks.WHEAT) : s(DecorBlocks.HOPS_CROP);
			default -> switch (i) {
				case 0 -> s(Blocks.POTATOES);
				case 1 -> s(Blocks.BEETROOTS);
				case 2 -> s(Blocks.WHEAT);
				case 3 -> c == Culture.POLISSIA || c == Culture.HUTSUL ? s(DecorBlocks.HOPS_CROP) : s(Blocks.CARROTS);
				case 4 -> s(DecorBlocks.CORN_CROP);
				case 5 -> s(DecorBlocks.SUNFLOWER_CROP);
				case 6 -> c == Culture.STEP || c == Culture.PODILLIA ? s(DecorBlocks.TOBACCO_CROP) : s(DecorBlocks.POPPY_CROP);
				default -> s(Blocks.PUMPKIN);
			};
		};
	}

	/** Сільський декор двору: вулики, сушарка, лелече гніздо на стовпі. */
	private static void yardDecor(Builder b, Culture c, Palette p, int pw, int pd, int by, boolean garden, RandomSource r) {
		if (pw < 7)
			return;
		if ((c.ukrainian || c == Culture.HUTSUL) && garden && r.nextInt(3) == 0)
			b.set(pw - 2, 1, by + 1, Builder.facing(s(DecorBlocks.VULYK), WEST));
		if ((c == Culture.STEP || c == Culture.NADDNIPRO || c == Culture.PODILLIA) && r.nextInt(4) == 0)
			b.set(4, 1, by, Builder.facing(s(DecorBlocks.SUSHYLKA), NORTH));
		if (c.ukrainian && c != Culture.HUTSUL && r.nextInt(5) == 0) {
			for (int y = 1; y <= 4; y++)
				b.set(pw - 2, y, by, Builder.axis(p.log, Direction.Axis.Y));
			b.set(pw - 2, 5, by, Builder.facing(s(DecorBlocks.LELECHE_HNIZDO), r.nextBoolean() ? NORTH : WEST));
		}
		if (c == Culture.NORD && r.nextInt(3) == 0)
			b.set(4, 1, by, Builder.facing(s(DecorBlocks.SUSHYLKA), NORTH));
		if (c == Culture.PODUNAVYA) {
			// рибальське подвір'я: сушарка з рибою, сітки на жердинах
			b.set(4, 1, by, Builder.facing(s(DecorBlocks.SUSHYLKA), NORTH));
			if (pw >= 9) {
				b.set(6, 1, by, Builder.axis(p.log, Direction.Axis.Y));
				b.set(6, 2, by, Builder.axis(p.log, Direction.Axis.Y));
				b.set(6, 2, by + 1, Builder.facing(s(DecorBlocks.RYBALSKA_SITKA), SOUTH));
				b.set(6, 2, by - 1, net.mcreator.mythologyolenchik.decor.Retired.line(net.mcreator.mythologyolenchik.decor.LaundryLineBlock.FISH, NORTH));
			}
		}
	}

	/**
	 * Цвинтар за церквою: насипані могилки рядами, дерев'яні хрести (часом з рушником чи піддашшям-«голубцем»),
	 * лампадки, бузок і калина між рядами, стежка посередині.
	 */
	/**
	 * Цвинтар за церквою: своя огорожа з хвірткою від церкви, доріжки (уздовж і поперек), ряди могил із різними
	 * хрестами — дерев'яний (decor), високий, «голубець» під дашком, березовий, кам'яний; дві-три свіжі могили з
	 * квітами й свічками, лавка біля хвіртки, старе дерево й кущ калини. Ряди могил — z0+1 і z0+4 (хрест, далі горбик);
	 * решта місця вільна для нових поховань (Fate.pickGrave).
	 */
	private static void graves(Builder b, Culture c, Palette p, int pw, int z0, int z1, RandomSource r) {
		int mid=pw/2, front=z0-1, back=z1+1, right=pw-2;
		boolean stone=c==Culture.PODILLIA || c==Culture.NORD;
		BlockState wall=stone?s(Blocks.MOSSY_COBBLESTONE_WALL):p.fence;
		for(int x=0;x<=right;x++) {
			if(Math.abs(x-mid)>1)b.set(x,1,front,wall);
			b.set(x,1,back,wall);
		}
		for(int z=front;z<=back;z++) {
			b.set(0,1,z,wall); b.set(right,1,z,wall);
		}
		// Enter the graveyard from the side passage beside the shrine.
		for (int edge : new int[] {0, right}) {
			b.set(edge, 1, z1, AIR);
			b.set(edge, 2, z1, AIR);
			b.set(edge, 0, z1, s(Blocks.GRAVEL));
		}
		for (int x = mid - 1; x <= mid + 1; x++)
			b.set(x, 1, back, AIR);

		for(int z=front;z<=z1;z++)for(int x=mid-1;x<=mid+1;x++) b.set(x,0,z,s(Blocks.GRAVEL));
		for(int x=1;x<pw-1;x++)for(int z:new int[]{z0,z1}) b.set(x,0,z,s(Blocks.GRAVEL));
		for(int x:new int[]{1,right-1}) {
			b.set(x,1,z0,Builder.facing(s(DecorBlocks.LAVA),NORTH));
			b.set(x,1,front,wall); b.set(x,2,front,s(Blocks.LANTERN));
		}
		// ТЗ II.11: рядами впоперек цвинтаря, між рядами — стежка (рядок z0 + 4k); у кожного поховання — хрест чи надгробок
		// на узголів'ї, горбик на два блоки, квіти/свічка. Частина старих — похилені хрести й розбиті надгробки.
		// Головна алея (mid±1), бічні проходи (x = 1, right-1) і задня смуга (z1-1..z1, для поховань Fate) — вільні.
		for (int row = z0 + 1; row + 2 <= z1 - 2; row += 4) {
			// стежка між рядами — гравій під ногами, нічого не ставимо
			if (row + 3 < z1 - 1)
				for (int x = 2; x < right - 1; x++)
					if (Math.abs(x - mid) > 1)
						b.set(x, 0, row + 3, s(Blocks.GRAVEL));
			for (int x = 2; x < right - 1; x++) {
				if (Math.abs(x - mid) <= 1 || Math.abs(x - mid) % 2 == 0)
					continue;
				int kind = r.nextInt(10);
				if (kind == 9)
					continue; // прогалина — місце для майбутнього поховання
				BlockState marker = kind <= 4 ? Builder.facing(s(DecorBlocks.KHREST), NORTH)
						: kind <= 6 ? GraveContent.leaningCross.defaultBlockState().setValue(GraveBlocks.Shaped.FACING, r.nextBoolean() ? NORTH : r.nextBoolean() ? EAST : WEST)
						: kind == 7 ? GraveContent.brokenTomb.defaultBlockState().setValue(GraveBlocks.Shaped.FACING, NORTH)
						: stone ? s(Blocks.MOSSY_STONE_BRICK_WALL) : Builder.facing(s(DecorBlocks.KHREST), NORTH);
				b.set(x, 1, row, marker);
				boolean old = kind >= 5;
				b.set(x, 0, row + 1, s(old ? Blocks.GRASS_BLOCK : Blocks.ROOTED_DIRT));
				b.set(x, 0, row + 2, s(old ? Blocks.GRASS_BLOCK : Blocks.COARSE_DIRT));
				b.set(x, 1, row + 1, s(old ? Blocks.MOSS_CARPET : Blocks.BROWN_CARPET));
				int f = r.nextInt(5);
				b.set(x, 1, row + 2, f == 0 ? s(Blocks.LILY_OF_THE_VALLEY) : f == 1 ? s(Blocks.CORNFLOWER) : f == 2 && !old ? s(Blocks.POPPY) : old ? s(Blocks.GRASS) : AIR);
				if (!old && r.nextInt(3) == 0)
					b.set(x, 1, row + 1, s(Blocks.CANDLE).setValue(CandleBlock.CANDLES, 1 + r.nextInt(2)).setValue(CandleBlock.LIT, r.nextBoolean()));
				if (stone && kind <= 4)
					b.set(x, 0, row, s(Blocks.CHISELED_STONE_BRICKS));
			}
		}
		for (int x : new int[] {1, right - 1})
			b.tall(x, 1, z1 - 1, s(Blocks.LILAC));
	}

	// ================================================================== хата

	private static void house(Builder b, Culture c, int w, int d, int h, RandomSource r, int kind, @Nullable HouseLooks.Look look, boolean roomy) {
		if (c.ukrainian && kind != TAVERN && w >= 10 && d >= 6) {
			khata(b, c, w, d, h, r, kind, look, roomy);
			return;
		}
		Palette p = look == null ? c.palette() : HouseLooks.palette(c, look);
		Culture.Roof rf = look == null ? c.roof : look.roof();
		boolean ruin = kind == PUSTKA;
		// шинок: двері посередині — там, куди веде стежка, ганок і широкий прохід (doorX(TAVERN) = w / 2)
		int dx = kind == TAVERN ? w / 2 : c.ukrainian ? 2 : w / 2;
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, p.foundation);
				b.set(x, 0, z, ruin && r.nextInt(4) == 0 ? s(Blocks.COARSE_DIRT) : p.floor);
			}
		b.air(0, 1, 0, w - 1, h + 12, d - 1);
		// стіни
		for (int y = 1; y <= h; y++)
			for (int x = 0; x < w; x++)
				for (int z = 0; z < d; z++) {
					if (!(x == 0 || x == w - 1 || z == 0 || z == d - 1))
						continue;
					boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
					BlockState st;
					if (corner)
						st = Builder.axis(p.post, Direction.Axis.Y);
					else if (y == 1 && p.stripe != null)
						st = p.stripe;
					else
						st = p.logWalls ? Builder.axis(p.wall, z == 0 || z == d - 1 ? Direction.Axis.X : Direction.Axis.Z) : p.wall;
					if (ruin) {
						float f = r.nextFloat();
						if (y == h && f < 0.3F)
							continue;
						if (f < 0.4F)
							st = p.foundation;
					}
					b.set(x, y, z, st);
				}
		// стеля й дах
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++)
				if (!ruin || r.nextInt(5) < 3)
					b.set(x, h + 1, z, p.planks);
		roof(b, p, rf, -1, -1, w, d, h + 1, true, ruin ? r : null);
		// двері
		if (ruin)
			b.air(dx, 1, 0, dx, 2, 0);
		else
			b.door(dx, 1, 0, p.door, NORTH);
		// вікна
		int top = h >= 4 ? 3 : 2;
		for (int x = dx + 2; x <= w - 2; x += 3)
			window(b, p, x, top, 0, SOUTH, ruin, r);
		if (dx >= 3)
			window(b, p, dx - 2, top, 0, SOUTH, ruin, r);
		window(b, p, w / 2 + 1, top, d - 1, NORTH, ruin, r);
		window(b, p, w - 1, top, d / 2, WEST, ruin, r);
		if (d - 3 > 1)
			window(b, p, 0, top, 1, EAST, ruin, r);
		// призьба
		if (p.prizba != null && !ruin) {
			BlockState sl = Builder.slab(p.prizba, false);
			for (int x = -1; x <= w; x++)
				if (x != dx && !(kind == TAVERN && Math.abs(x - dx) <= 4)) // під ганком шинку призьби нема — там вхід
					b.set(x, 1, -1, sl);
			for (int z = 0; z < d; z++) {
				b.set(-1, 1, z, sl);
				b.set(w, 1, z, sl);
			}
		}
		// піч і комин
		int sz = d - 2;
		BlockState chimney = c.ukrainian ? p.stove : c == Culture.HUTSUL ? s(Blocks.BRICKS) : p.foundation;
		int from;
		if (c.ukrainian) {
			b.set(1, 1, sz - 1, p.stove);
			b.set(1, 1, sz, p.stove);
			b.set(2, 1, sz - 1, p.stove);
			b.set(2, 1, sz, Builder.facing(s(ruin ? Blocks.FURNACE : DecorBlocks.PICH_CHELO), EAST));
			b.fill(1, 2, sz - 1, 2, 2, sz, p.stove);
			if (ruin)
				b.set(2, 2, sz, Builder.facing(s(HomeContent.oldLapot), EAST));
			from = 3;
		} else {
			b.set(1, 1, sz, Builder.facing(s(c == Culture.TATAR && !ruin ? Blocks.SMOKER : Blocks.FURNACE), EAST));
			b.set(1, 1, sz - 1, chimney);
			if (ruin)
				b.set(1, 2, sz, Builder.facing(s(HomeContent.oldLapot), EAST));
			else
				b.set(1, 2, sz, chimney);
			from = 3;
		}
		int rt = roofTop(rf, 1, sz, w, d, h + 1, true);
		b.fill(1, from, sz, 1, rt + 1, sz, chimney);
		if (!ruin)
			b.set(1, rt + 2, sz, chimneyCap(c));
		if (ruin) {
			ruinInside(b, w, d, h, r);
			return;
		}
		// усередині
		BlockState lantern = s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true);
		if (kind == TAVERN) {
			tavernInside(b, c, p, w, d, h, lantern);
		} else {
			b.bed(w - 2, 1, d - 3, p.bed, SOUTH);
			if (c.ukrainian)
				b.container(w - 3, 1, d - 2, Builder.facing(s(DecorBlocks.SKRYNIA), NORTH), loot(c));
			else
				b.chest(w - 3, 1, d - 2, NORTH, loot(c));
			furniture(b, c, p, w, d, h, dx, kind, r);
			for (int x = w - 4; x <= w - 3; x++)
				if (x != dx)
					b.set(x, 1, 1, Builder.stairs(p.planksStairs, NORTH, false));
			b.set(w - 3, 1, 2, Builder.slab(p.planksSlab, true));
			b.set(w - 3, 2, 2, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2));
			if (p.towel >= 0)
				b.set(w - 2, 2, 1, Builder.facing(s(HomeContent.towels[p.towel]), WEST));
			b.set(w / 2, h, d / 2, lantern);
			if (kind == RICH && w >= 10 && d >= 6) {
				if (d >= 8) {
					b.set(w - 2, 1, 4, Builder.slab(p.planksSlab, true));
					b.set(w - 2, 2, 4, VesselBlock.of(PotteryForm.CUP));
				}
				b.set(1, 1, 1, s(Blocks.BARREL));
				b.set(1, 2, 1, s(Blocks.POTTED_FERN));
				b.set(2, 1, 2, Builder.slab(p.planksSlab, true));
				b.set(2, 2, 2, VesselBlock.of(c == Culture.TATAR ? PotteryForm.JAR : PotteryForm.JUG));
				b.set(3, 1, 2, Builder.facing(s(DecorBlocks.LAVA), NORTH));
			}
			if (kind == RICH || kind == ELDER) {
				b.set(3, 1, d - 2, Builder.facing(s(Blocks.BARREL), UP));
				b.set(w - 2, 1, 1, c.ukrainian ? Builder.facing(s(DecorBlocks.KROSNA), WEST) : Builder.facing(s(Blocks.LOOM), WEST));
				if (p.towel >= 0 && w >= 9)
					b.set(3, 2, d - 2, Builder.facing(s(HomeContent.towels[(p.towel + 1) % HomeContent.towels.length]), NORTH));
			}
			if (kind == ELDER) {
				for (int x = 4; x <= w - 4; x++)
					b.fill(x, 1, d - 2, x, 2, d - 2, s(Blocks.BOOKSHELF));
				b.set(3, 1, 2, Builder.facing(s(Blocks.LECTERN), EAST));
				elder(b, w / 2, 1, 2);
			}
		}
		// килими: у татар — увесь поділ, в українців — доріжка від дверей
		if (c == Culture.TATAR) {
			for (int x = 1; x < w - 1; x++)
				for (int z = 1; z < d - 1; z++)
					carpet(b, x, 1, z, Builder.facing(s(DecorBlocks.KYLYM), NORTH));
		} else if (c == Culture.NORD) {
			for (int x = 1; x < w - 1; x++)
				for (int z = 1; z < d - 1; z++)
					carpet(b, x, 1, z, p.carpet);
		} else {
			for (int z = 2; z < d - 2; z++)
				carpet(b, dx, 1, z, p.carpet);
		}
	}

	/**
	 * Українська хата за народною схемою «комора – сіни – хата»: вхід із вулиці в сіни (x 1..3), з сіней двері
	 * в хату (x 5..w-2) і в комору (задня частина сіней). У хаті піч біля входу, покуть (ікона, стіл, лави) по
	 * діагоналі від печі, ліжко й скриня біля задньої стіни. Знадвору — підведена фарбою смуга внизу стін, без
	 * полублоків-призьби; над дверима — піддашшя на двох стовпцях (ґанок).
	 */
	private static void khata(Builder b, Culture c, int w, int d, int h, RandomSource r, int kind, @Nullable HouseLooks.Look look, boolean roomy) {
		Palette p = look == null ? c.palette() : HouseLooks.palette(c, look);
		Culture.Roof rf = look == null ? c.roof : look.roof();
		boolean ruin = kind == PUSTKA;
		int dx = 2, part = 4, k0 = part + 1;
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, p.foundation);
				b.set(x, 0, z, ruin && r.nextInt(4) == 0 ? s(Blocks.COARSE_DIRT) : x < part ? s(Blocks.PACKED_MUD) : p.floor);
			}
		b.air(0, 1, 0, w - 1, h + 12, d - 1);
		// зовнішні стіни
		for (int y = 1; y <= h; y++)
			for (int x = 0; x < w; x++)
				for (int z = 0; z < d; z++) {
					boolean edge = x == 0 || x == w - 1 || z == 0 || z == d - 1;
					boolean wallIn = x == part && z > 0 && z < d - 1;
					if (!edge && !wallIn)
						continue;
					boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
					BlockState st;
					if (corner)
						st = Builder.axis(p.post, Direction.Axis.Y);
					else if (y == 1 && p.stripe != null && edge)
						st = p.stripe;
					else
						st = p.logWalls ? Builder.axis(p.wall, z == 0 || z == d - 1 ? Direction.Axis.X : Direction.Axis.Z) : p.wall;
					if (ruin) {
						float f = r.nextFloat();
						if (y == h && f < 0.3F)
							continue;
						if (f < 0.4F)
							st = p.foundation;
					}
					b.set(x, y, z, st);
				}
		// комора в задній частині сіней
		int kz = Math.max(3, d - 3);
		for (int y = 1; y <= h; y++)
			for (int x = 1; x < part; x++)
				b.set(x, y, kz, p.planks);
		// стеля (над сінями — горище з лядою) і дах
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++)
				if (!ruin || r.nextInt(5) < 3)
					b.set(x, h + 1, z, p.planks);
		roof(b, p, rf, -1, -1, w, d, h + 1, true, ruin ? r : null);
		// двері: з вулиці в сіни, із сіней у хату й у комору
		if (ruin) {
			b.air(dx, 1, 0, dx, 2, 0);
			b.air(part, 1, 2, part, 2, 2);
		} else {
			b.door(dx, 1, 0, p.door, NORTH);
			b.door(part, 1, 2, p.door, WEST);
			b.door(2, 1, kz, p.door, NORTH);
		}
		// ґанок: піддашшя на двох стовпцях перед дверима
		if (!ruin && !HouseLooks.ownPorch(look, roomy)) {
			for (int y = 1; y <= h; y++) {
				b.set(dx - 1, y, -2, s(Blocks.SPRUCE_FENCE));
				b.set(dx + 1, y, -2, s(Blocks.SPRUCE_FENCE));
			}
			for (int x = dx - 1; x <= dx + 1; x++)
				for (int z = -2; z <= -1; z++)
					if (b.inChunk(x, h + 1, z) && b.get(x, h + 1, z).isAir())
						b.set(x, h + 1, z, Builder.slab(p.roofSlab, false));
			b.set(dx, 0, -1, p.path);
			b.set(dx, 0, -2, p.path);
		}
		// вікна: у хаті на вулицю (з віконницями), бокове й заднє; у сінях — маленьке над дверима нема
		int top = h >= 4 ? 3 : 2;
		for (int x = k0 + 1; x <= w - 2; x += 3)
			window(b, p, x, top, 0, SOUTH, ruin, r);
		window(b, p, w - 1, top, d / 2, WEST, ruin, r);
		window(b, p, (k0 + w - 1) / 2, top, d - 1, NORTH, ruin, r);
		// піч біля входу в хату: черінь дивиться в хату, комин крізь дах
		int sz = d - 2;
		b.set(k0, 1, sz - 1, p.stove);
		b.set(k0, 1, sz, p.stove);
		b.set(k0 + 1, 1, sz - 1, p.stove);
		b.set(k0 + 1, 1, sz, Builder.facing(s(ruin ? Blocks.FURNACE : DecorBlocks.PICH_CHELO), EAST));
		b.fill(k0, 2, sz - 1, k0 + 1, 2, sz, p.stove);
		if (ruin)
			b.set(k0 + 1, 2, sz, Builder.facing(s(HomeContent.oldLapot), EAST));
		int rt = roofTop(rf, k0, sz, w, d, h + 1, true);
		b.fill(k0, 3, sz, k0, rt + 1, sz, p.stove);
		if (!ruin)
			b.set(k0, rt + 2, sz, chimneyCap(c));
		if (ruin) {
			ruinInside(b, w, d, h, r);
			return;
		}
		BlockState lantern = s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true);
		// сіни: коромисло й сито на стіні, балія, віник; драбина на горище
		b.set(1, 1, 1, Builder.facing(s(DecorBlocks.BALIA), EAST));
		if (h >= 3)
			b.set(3, 2, 1, Builder.facing(s(DecorBlocks.KOROMYSLO), WEST));
		if(kz+1<d-1)b.set(1,2,kz+1,net.mcreator.mythologyolenchik.decor.Retired.jug());
		b.set(1, 1, kz - 1, s(Blocks.LADDER).setValue(BlockStateProperties.HORIZONTAL_FACING, NORTH));
		for (int y = 2; y <= h; y++)
			b.set(1, y, kz - 1, s(Blocks.LADDER).setValue(BlockStateProperties.HORIZONTAL_FACING, NORTH));
		b.set(1, h + 1, kz - 1, s(Blocks.SPRUCE_TRAPDOOR));
		// комора: діжки, мішки, скриня з добром, глечики
		for (int z = kz + 1; z < d - 1; z++) {
			b.set(1, 1, z, Builder.facing(s(Blocks.BARREL), UP));
			b.set(3, 1, z, net.mcreator.mythologyolenchik.decor.Retired.pot());
		}
		b.container(2, 1, d - 2, Builder.facing(s(DecorBlocks.SKRYNIA), NORTH), loot(c));
		// хата: покуть у протилежному від печі куті
		int px = w - 2;
		b.set(px, 2, 1, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON), SOUTH));
		if (p.towel >= 0) {
			b.set(px - 1, 2, 1, Builder.facing(s(HomeContent.towels[p.towel]), SOUTH));
			b.set(px, 2, 2, Builder.facing(s(HomeContent.towels[p.towel]), WEST));
		}
		b.set(px - 1, 1, 2, Builder.slab(p.planksSlab, true));
		b.set(px - 1, 2, 2, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2));
		for (int x = px - 3; x <= px; x++)
			b.set(x, 1, 1, Builder.stairs(p.planksStairs, NORTH, false));
		for (int z = 2; z <= 3 && z < d - 3; z++)
			b.set(px, 1, z, Builder.stairs(p.planksStairs, EAST, false));
		// лава вздовж перегородки, мисник над нею
		b.set(k0, 1, 1, Builder.facing(s(DecorBlocks.LAVA), EAST));
		if (h >= 3)
			b.set(k0, 2, 1, Builder.facing(s(DecorBlocks.MYSNYK), EAST));
		// ліжко й скриня-віно біля задньої стіни
		b.bed(px, 1, d - 3, p.bed, SOUTH);
		b.container(px - 1, 1, d - 2, Builder.facing(s(DecorBlocks.SKRYNIA), NORTH), loot(c));
		BlockState pot = VesselBlock.of(r.nextBoolean() ? PotteryForm.JUG : PotteryForm.MAKITRA);
		if (kind == RICH) {
			b.set(w - 2, 2, d - 3, Builder.facing(s(DecorBlocks.MYSNYK), WEST));
			if (w >= 11 && d >= 8) {
				b.set(w - 3, 1, 4, Builder.slab(p.planksSlab, true));
				b.set(w - 3, 2, 4, VesselBlock.of(PotteryForm.CUP));
				b.set(w - 2, 1, 4, Builder.facing(s(DecorBlocks.LAVA), WEST));
			}
			b.set(w - 4, 1, 3, Builder.facing(s(DecorBlocks.STIL), SOUTH));
			b.set(w - 4, 2, 3, pot);
			b.set(k0, 2, sz - 1, s(Blocks.WHITE_GLAZED_TERRACOTTA));
			b.set(k0 + 1, 2, sz, s(Blocks.WHITE_GLAZED_TERRACOTTA));
			if (d >= 7 && p.towel >= 0)
				b.set(k0, 2, 3, Builder.facing(s(HomeContent.towels[p.towel]), EAST));
		} else {
			b.set(k0 + 2, 1, sz, Builder.facing(pot, NORTH));
		}
		if (kind == NORMAL && w >= 11)
			b.set(k0 + 3, 1, d - 2, Builder.facing(s(DecorBlocks.PRYADKA), NORTH));
		if (kind == RICH || kind == ELDER) {
			b.set(k0 + 3, 1, d - 2, Builder.facing(s(DecorBlocks.KROSNA), NORTH));
			if (w >= 12)
				b.set(k0 + 2, 1, 2, Builder.facing(s(DecorBlocks.KOLYSKA), EAST));
		}
		if (kind == ELDER) {
			b.set(k0 + 4, 1, d - 2, s(Blocks.BOOKSHELF));
			b.set(k0 + 2, 1, 1, Builder.facing(s(Blocks.LECTERN), SOUTH));
			elder(b, (k0 + w) / 2, 1, d / 2);
		}
		if (c == Culture.PODUNAVYA)
			b.set(w - 2, 2, d / 2 + 1, Builder.facing(s(DecorBlocks.RYBALSKA_SITKA), WEST));
		b.set((k0 + w - 1) / 2, h, d / 2, lantern);
		b.set(2, h, 2, lantern);
		// доріжка від дверей до покуті
		for (int x = k0 + 1; x < px - 1; x++)
			carpet(b, x, 1, 2, p.carpet);
	}

	/** Хатнє начиння за народом: ікона на покуті, мисник, лава, прядка, колиска; софра й мідь; щит і роги. */
	private static void furniture(Builder b, Culture c, Palette p, int w, int d, int h, int dx, int kind, RandomSource r) {
		if (c.ukrainian) {
			// покуть: ікона в рушнику на передній стіні (якщо там двері — на крок далі) і храмова ікона на бічній, кутом
			int ix = w - 3 != dx ? w - 3 : w - 4;
			if (h >= 3 && ix != dx && ix > 1)
				b.set(ix, 2, 1, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON), SOUTH));
			if (h >= 3 && d >= 5 && blindWall(b, w - 1, 2) && b.inChunk(w - 2, 2, 2) && b.get(w - 2, 2, 2).isAir())
				b.set(w - 2, 2, 2, holyIcon(b, w - 2, 2, 2, WEST));
			if (3 != dx && w >= 7)
				b.set(3, 2, 1, Builder.facing(s(DecorBlocks.MYSNYK), SOUTH));
			if (d >= 6)
				b.set(1, 1, 2, Builder.facing(s(DecorBlocks.LAVA), EAST));
			b.set(w - 3, 2, 2, Builder.facing(VesselBlock.of(r.nextBoolean() ? PotteryForm.JUG : PotteryForm.MAKITRA), NORTH));
			if (kind == NORMAL && d >= 7 && w >= 7)
				b.set(w - 2, 1, 2, Builder.facing(s(DecorBlocks.PRYADKA), WEST));
			if (kind == NORMAL && w >= 7)
				b.set(3, 1, d - 2, r.nextBoolean() ? net.mcreator.mythologyolenchik.decor.Retired.pot() : Builder.facing(s(DecorBlocks.BALIA), NORTH));
			if (kind == RICH && w >= 8)
				b.set(4, 1, d - 3, Builder.facing(s(DecorBlocks.KOLYSKA), EAST));
			if (h >= 4 && 1 != dx)
				b.set(1, 3, 1, Builder.facing(s(DecorBlocks.KOROMYSLO), SOUTH));
			if (c == Culture.PODUNAVYA)
				b.set(1, 2, d / 2, Builder.facing(s(DecorBlocks.RYBALSKA_SITKA), EAST));
		} else if (c == Culture.TATAR) {
			b.set(w / 2, 1, d / 2, Builder.facing(s(DecorBlocks.SOFRA), NORTH));
			b.set(w - 2, 1, 2, Builder.facing(s(DecorBlocks.MIDNYI_POSUD), WEST));
		} else if (c == Culture.NORD) {
			if (w / 2 != dx)
				b.set(w / 2, 2, 1, Builder.facing(s(DecorBlocks.SHCHYT), SOUTH));
			b.set(1, 2, d / 2, Builder.facing(s(DecorBlocks.RIH), EAST));
			if (d >= 6) {
				b.set(1, 1, 2, Builder.facing(s(DecorBlocks.LAVA), EAST));
				b.set(1, 1, 3, Builder.slab(p.planksSlab, true));
				b.set(1, 2, 3, VesselBlock.of(PotteryForm.CUP));
				if (w >= 7) {
					b.set(w - 2, 1, 3, s(Blocks.BARREL).setValue(BlockStateProperties.FACING, UP));
					b.set(w - 2, 2, 3, VesselBlock.of(PotteryForm.JUG));
				}
			}
			if (d >= 8 && w >= 8) {
				b.set(3, 1, d - 2, Builder.facing(s(DecorBlocks.LAVA), NORTH));
				b.set(3, 2, d - 2, Builder.slab(p.planksSlab, true));
				b.set(3, 3, d - 2, s(Blocks.POTTED_SPRUCE_SAPLING));
				b.set(2, 1, d - 2, s(Blocks.SMITHING_TABLE));
			}
		}
	}

	static void window(Builder b, Palette p, int x, int top, int z, Direction inward, boolean ruin, RandomSource r) {
		boolean web = ruin && r.nextInt(3) == 0;
		for (int y = 2; y <= top; y++)
			b.set(x, y, z, ruin ? (web ? s(Blocks.COBWEB) : AIR) : p.window);
		if (p.shutter == null || ruin)
			return;
		// віконниці ззовні, по обидва боки вікна
		Direction out = inward.getOpposite();
		int ox = x + out.getStepX(), oz = z + out.getStepZ();
		Direction side = inward.getClockWise();
		for (int y = 2; y <= top; y++) {
			b.shutter(ox + side.getStepX(), y, oz + side.getStepZ(), p.shutter, inward);
			b.shutter(ox - side.getStepX(), y, oz - side.getStepZ(), p.shutter, inward);
		}
	}

	/** Пустка всередині: павутиння, пил, перекинута лава, порожня діжка. */
	private static void ruinInside(Builder b, int w, int d, int h, RandomSource r) {
		for (int x = 1; x < w - 1; x++)
			for (int z = 1; z < d - 1; z++) {
				int f = r.nextInt(10);
				if (f < 3 && b.inChunk(x, 1, z) && b.get(x, 1, z).isAir())
					b.set(x, 1, z, s(HomeContent.dust));
				if (f == 9 && b.inChunk(x, h, z) && b.get(x, h, z).isAir())
					b.set(x, h, z, s(Blocks.COBWEB));
			}
		b.set(w - 2, 1, 1, Builder.facing(s(Blocks.BARREL), UP).setValue(BlockStateProperties.OPEN, true));
		b.set(w - 3, 1, d - 2, s(Blocks.FLOWER_POT));
		b.set(w - 2, 1, d - 2, Builder.slab(s(Blocks.OAK_SLAB), false));
	}

	/** Справжній ручний візок (з їжею в кузові), що стоїть ручками в бік toward — замість возів, складених із блоків. */
	static void handCart(Builder b, int x, int y, int z, Direction toward) {
		if (!b.inChunk(x, y, z) || !b.get(x, y, z).isAir() || !b.get(x, y + 1, z).isAir())
			return;
		BlockPos pos = b.world(x, y, z);
		HandCartEntity.park(b.level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, b.dir(toward).toYRot(), noise(pos.getX(), pos.getZ(), 4441));
	}

	static void elder(Builder b, int x, int y, int z) {
		if (!b.inChunk(x, y, z) || HomeContent.elder == null)
			return;
		BlockPos pos = b.world(x, y, z);
		ElderEntity e = HomeContent.elder.create(b.level.getLevel());
		if (e == null)
			return;
		e.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, b.dir(SOUTH).toYRot(), 0);
		e.markFromVillage();
		b.level.addFreshEntity(e);
	}

	// ================================================================== дахи

	/** Дах над прямокутником (x0..x1, z0..z1) із нижнім рядом на y. alongX — гребінь уздовж x. */
	static void roof(Builder b, Palette p, Culture.Roof type, int x0, int z0, int x1, int z1, int y, boolean alongX, @Nullable RandomSource ruin) {
		switch (type) {
			case HIP -> hip(b, p.roofStairs, p.roofSlab, x0, z0, x1, z1, y, ruin);
			case STEEP -> steep(b, p, x0, z0, x1, z1, y, ruin);
			case GABLE -> gable(b, p, x0, z0, x1, z1, y, alongX, false, ruin);
			case TURF -> gable(b, p, x0, z0, x1, z1, y, alongX, true, ruin);
			case FLAT -> {
				for (int x = x0; x <= x1; x++)
					for (int z = z0; z <= z1; z++) {
						put(b, x, y, z, p.roofFull, ruin);
						if (x == x0 || x == x1 || z == z0 || z == z1)
							put(b, x, y + 1, z, Builder.slab(p.roofSlab, false), ruin);
					}
			}
		}
	}

	/** Димар із ковпаком на комин: мазаний над українською піччю, цегляний — деінде. */
	static BlockState chimneyCap(Culture c) {
		return s(c.ukrainian ? SettlementContent.chimney : SettlementContent.chimneyBrick);
	}

	/** Висота даху над колонкою (x, z) для комина; дах як у house(). */
	static int roofTop(Culture.Roof type, int x, int z, int w, int d, int y, boolean alongX) {
		int kx = Math.min(x + 1, w - x), kz = Math.min(z + 1, d - z);
		return switch (type) {
			case HIP -> y + Math.min(kx, kz);
			case STEEP -> y + 1 + 2 * Math.min(kx, kz);
			case GABLE, TURF -> y + (alongX ? kz : kx);
			case FLAT -> y + 1;
		};
	}

	private static void put(Builder b, int x, int y, int z, BlockState s, @Nullable RandomSource ruin) {
		if (ruin != null && ruin.nextFloat() < 0.35F)
			return;
		b.set(x, y, z, s);
	}

	static void hip(Builder b, BlockState stairs, BlockState slab, int x0, int z0, int x1, int z1, int y, @Nullable RandomSource ruin) {
		for (int k = 0;; k++) {
			int ax = x0 + k, bx = x1 - k, az = z0 + k, bz = z1 - k, yy = y + k;
			if (ax > bx || az > bz)
				return;
			if (ax == bx || az == bz) {
				for (int x = ax; x <= bx; x++)
					for (int z = az; z <= bz; z++)
						put(b, x, yy, z, Builder.slab(slab, false), ruin);
				return;
			}
			for (int x = ax; x <= bx; x++) {
				put(b, x, yy, az, Builder.stairs(stairs, SOUTH, false), ruin);
				put(b, x, yy, bz, Builder.stairs(stairs, NORTH, false), ruin);
			}
			for (int z = az + 1; z < bz; z++) {
				put(b, ax, yy, z, Builder.stairs(stairs, EAST, false), ruin);
				put(b, bx, yy, z, Builder.stairs(stairs, WEST, false), ruin);
			}
		}
	}

	private static void steep(Builder b, Palette p, int x0, int z0, int x1, int z1, int y, @Nullable RandomSource ruin) {
		for (int k = 0;; k++) {
			int ax = x0 + k, bx = x1 - k, az = z0 + k, bz = z1 - k, yy = y + 2 * k;
			if (ax > bx || az > bz)
				return;
			if (ax == bx || az == bz) {
				for (int x = ax; x <= bx; x++)
					for (int z = az; z <= bz; z++) {
						put(b, x, yy, z, p.roofFull, ruin);
						put(b, x, yy + 1, z, Builder.slab(p.roofSlab, false), ruin);
					}
				return;
			}
			for (int x = ax; x <= bx; x++)
				for (int z = az; z <= bz; z++)
					if (x == ax || x == bx || z == az || z == bz)
						put(b, x, yy, z, p.roofFull, ruin);
			for (int x = ax; x <= bx; x++) {
				put(b, x, yy + 1, az, Builder.stairs(p.roofStairs, SOUTH, false), ruin);
				put(b, x, yy + 1, bz, Builder.stairs(p.roofStairs, NORTH, false), ruin);
			}
			for (int z = az + 1; z < bz; z++) {
				put(b, ax, yy + 1, z, Builder.stairs(p.roofStairs, EAST, false), ruin);
				put(b, bx, yy + 1, z, Builder.stairs(p.roofStairs, WEST, false), ruin);
			}
		}
	}

	static void gable(Builder b, Palette p, int x0, int z0, int x1, int z1, int y, boolean alongX, boolean turf, @Nullable RandomSource ruin) {
		for (int k = 0;; k++) {
			int a = (alongX ? z0 : x0) + k, c = (alongX ? z1 : x1) - k, yy = y + k;
			int t0 = alongX ? x0 : z0, t1 = alongX ? x1 : z1;
			if (a > c)
				return;
			if (a == c) {
				for (int t = t0; t <= t1; t++)
					put(b, alongX ? t : a, yy, alongX ? a : t, turf ? p.roofFull : Builder.slab(p.roofSlab, false), ruin);
				return;
			}
			for (int t = t0; t <= t1; t++) {
				if (alongX) {
					put(b, t, yy, a, turf ? p.roofFull : Builder.stairs(p.roofStairs, SOUTH, false), ruin);
					put(b, t, yy, c, turf ? p.roofFull : Builder.stairs(p.roofStairs, NORTH, false), ruin);
				} else {
					put(b, a, yy, t, turf ? p.roofFull : Builder.stairs(p.roofStairs, EAST, false), ruin);
					put(b, c, yy, t, turf ? p.roofFull : Builder.stairs(p.roofStairs, WEST, false), ruin);
				}
			}
			if (k >= 1)
				for (int u = a + 1; u < c; u++) {
					if (alongX) {
						b.set(t0 + 1, yy, u, p.gable);
						b.set(t1 - 1, yy, u, p.gable);
					} else {
						b.set(u, yy, t0 + 1, p.gable);
						b.set(u, yy, t1 - 1, p.gable);
					}
				}
		}
	}

	// ================================================================== ремесла

	/**
	 * Сільська кузня: кам'яні стіни з трьох боків, фасад відкритий на навіс на стовпах (там кують коней і лагодять
	 * вози). Усередині горно — цегляне вогнище з жаром і витяжкою, комин крізь дах; поруч міх, ковадло на місці
	 * коваля (3, 2) — ковадло (3, 3), діжка з водою гартувати, на задній стіні підкови, вугілля, точило.
	 */
	private static void smithy(Builder b, Culture c, int w, int d, int h) {
		Palette p = c.palette();
		BlockState stone = c == Culture.TATAR ? s(Blocks.SANDSTONE) : c.ukrainian ? s(DecorBlocks.FIELDSTONE) : s(Blocks.COBBLESTONE);
		BlockState brick = s(Blocks.BRICKS);
		for (int x = 0; x < w; x++)
			for (int z = -2; z < d; z++) {
				if (z >= 0)
					b.foundation(x, -1, z, p.foundation);
				b.set(x, 0, z, z < 0 ? s(Blocks.COARSE_DIRT) : x % 3 == 0 && z % 2 == 0 ? s(Blocks.GRAVEL) : s(Blocks.PACKED_MUD));
			}
		b.air(0, 1, -2, w - 1, h + 10, d - 1);
		// стіни: задня й бокові, фасад відкритий (лише кутові стовпи)
		for (int y = 1; y <= h; y++) {
			for (int x = 0; x < w; x++)
				b.set(x, y, d - 1, stone);
			for (int z = 1; z < d - 1; z++) {
				b.set(0, y, z, stone);
				b.set(w - 1, y, z, stone);
			}
			b.set(0, y, 0, Builder.axis(p.log, Direction.Axis.Y));
			b.set(w - 1, y, 0, Builder.axis(p.log, Direction.Axis.Y));
			// стовпи навісу
			b.set(0, y, -2, Builder.axis(p.log, Direction.Axis.Y));
			b.set(w - 1, y, -2, Builder.axis(p.log, Direction.Axis.Y));
		}
		// сволок над відкритим фасадом
		for (int x = 1; x < w - 1; x++)
			b.set(x, h, 0, Builder.axis(p.log, Direction.Axis.X));
		for (int x = 0; x < w; x++)
			for (int z = -2; z < d; z++)
				b.set(x, h + 1, z, p.planks);
		Culture.Roof rf = c.roof == Culture.Roof.FLAT ? Culture.Roof.FLAT : c.roof == Culture.Roof.STEEP ? Culture.Roof.GABLE : c.roof;
		roof(b, p, rf, -1, -3, w, d, h + 1, true, null);
		window(b, p, w - 1, 2, 2, WEST, false, null);
		// горно: цегляний поміст, жар, витяжка-ковпак, комин
		int fz = d - 2;
		b.fill(1, 1, fz - 1, 2, 1, fz, brick);
		b.set(1, 2, fz, s(Blocks.CAMPFIRE).setValue(BlockStateProperties.SIGNAL_FIRE, false));
		b.set(2, 2, fz, Builder.slab(s(Blocks.BRICK_SLAB), false));
		b.set(1, 2, fz - 1, Builder.slab(s(Blocks.BRICK_SLAB), false));
		b.set(2, 2, fz - 1, s(Blocks.COAL_BLOCK));
		b.set(2, 3, fz, Builder.stairs(s(Blocks.BRICK_STAIRS), WEST, true));
		b.set(1, 3, fz - 1, Builder.stairs(s(Blocks.BRICK_STAIRS), SOUTH, true));
		b.set(2, 3, fz - 1, Builder.stairs(s(Blocks.BRICK_STAIRS), WEST, true));
		int rt = roofTop(rf, 1, fz + 2, w, d + 2, h + 1, true);
		b.fill(1, 4, fz, 1, rt + 1, fz, brick);
		b.set(1, rt + 2, fz, s(SettlementContent.chimneyBrick));
		// міх біля горна: шкіряний мішок під дошкою
		b.set(3, 1, fz, s(Blocks.BROWN_WOOL));
		b.set(3, 2, fz, s(Blocks.SPRUCE_TRAPDOOR).setValue(BlockStateProperties.HORIZONTAL_FACING, WEST));
		// ковадло на пні, діжка з водою, коваль стоїть на (3, 2)
		b.set(3, 1, 3, Builder.facing(s(Blocks.ANVIL), EAST));
		b.set(4, 1, 3, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
		b.set(2, 1, 2, Builder.axis(s(Blocks.OAK_LOG), Direction.Axis.Y));
		// уздовж задньої стіни: скриня, точило, кувальний стіл; підкови на стіні
		b.chest(4, 1, fz, NORTH, "minecraft:chests/village/village_weaponsmith");
		b.set(5, 1, fz, s(Blocks.GRINDSTONE).setValue(BlockStateProperties.ATTACH_FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR).setValue(BlockStateProperties.HORIZONTAL_FACING, EAST));
		if (w >= 8)
			b.set(w - 2, 1, fz, s(Blocks.SMITHING_TABLE));
		for (int x = 4; x <= Math.min(5, w - 2); x++)
			for (int y = 2; y <= Math.min(3, h - 1); y++)
				b.set(x, y, fz, Builder.facing(s(HomeContent.horseshoe), NORTH));
		b.set(w - 2, 1, 1, Builder.facing(s(Blocks.BARREL), UP));
		b.set(w - 2, 2, 1, s(Blocks.COAL_BLOCK));
		// під навісом: станок для кування коней, сіно, діжка
		for (int y = 1; y <= 2; y++) {
			b.set(w - 3, y, -2, s(Blocks.SPRUCE_FENCE));
			b.set(w - 2, y, -2, s(Blocks.SPRUCE_FENCE));
		}
		b.set(w - 3, 3, -2, Builder.axis(p.log, Direction.Axis.X));
		b.set(w - 2, 3, -2, Builder.axis(p.log, Direction.Axis.X));
		b.set(1, 1, -2, s(Blocks.HAY_BLOCK));
		b.set(1, 1, -1, s(Blocks.WATER_CAULDRON).setValue(LayeredCauldronBlock.LEVEL, 3));
		b.set(w / 2, h, d / 2, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(w / 2, h, -1, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
	}

	/** Вітряк: дерев'яна вежа з крилами на фасаді. */
	private static void mill(Builder b, Culture c) {
		Palette p = c.palette();
		int x0 = 3, x1 = 7, z0 = 0, z1 = 4, h = 8;
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++) {
				b.foundation(x, -1, z, s(Blocks.COBBLESTONE));
				b.set(x, 0, z, s(Blocks.COBBLESTONE));
			}
		b.air(x0, 1, z0, x1, h + 8, z1);
		BlockState plank = s(Blocks.SPRUCE_PLANKS);
		for (int y = 1; y <= h; y++)
			for (int x = x0; x <= x1; x++)
				for (int z = z0; z <= z1; z++)
					if (x == x0 || x == x1 || z == z0 || z == z1)
						b.set(x, y, z, y == 1 ? s(Blocks.COBBLESTONE) : (x == x0 || x == x1) && (z == z0 || z == z1) ? Builder.axis(s(Blocks.SPRUCE_LOG), Direction.Axis.Y) : plank);
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++)
				b.set(x, h + 1, z, plank);
		Palette wood = new Palette();
		wood.roofStairs = s(Blocks.SPRUCE_STAIRS);
		wood.roofSlab = s(Blocks.SPRUCE_SLAB);
		wood.roofFull = plank;
		wood.gable = plank;
		gable(b, wood, x0 - 1, z0 - 1, x1 + 1, z1 + 1, h + 1, false, false, null);
		b.door(x0, 1, 2, s(Blocks.SPRUCE_DOOR), WEST);
		b.set(x1, 5, 2, p.window);
		b.set(5, 5, z1, p.window);
		b.set(5, 1, 2, s(Blocks.GRINDSTONE));
		b.set(6, 1, 3, s(Blocks.HAY_BLOCK));
		b.set(6, 2, 3, s(Blocks.HAY_BLOCK));
		b.chest(4, 1, 3, EAST, "minecraft:chests/village/village_plains_house");
		// крила (крутяться — рендерер блок-сутності)
		int hx = 5, hy = 6, hz = -1;
		b.set(hx, hy, hz, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.Z));
		b.set(hx, hy, hz - 1, Builder.facing(s(DecorBlocks.WINDMILL_SAILS), NORTH));
	}

	/** Клуня: хлів із сіном. */
	private static void barn(Builder b, Culture c, int w, int d, int h, RandomSource r) {
		Palette p = c.palette();
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++) {
				b.foundation(x, -1, z, p.foundation);
				b.set(x, 0, z, s(Blocks.COARSE_DIRT));
			}
		b.air(0, 1, 0, w - 1, h + 10, d - 1);
		for (int y = 1; y <= h; y++)
			for (int x = 0; x < w; x++)
				for (int z = 0; z < d; z++) {
					if (!(x == 0 || x == w - 1 || z == 0 || z == d - 1))
						continue;
					boolean corner = (x == 0 || x == w - 1) && (z == 0 || z == d - 1);
					b.set(x, y, z, corner ? Builder.axis(p.post, Direction.Axis.Y)
							: p.logWalls ? Builder.axis(p.wall, z == 0 || z == d - 1 ? Direction.Axis.X : Direction.Axis.Z) : p.planks);
				}
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++)
				b.set(x, h + 1, z, p.planks);
		roof(b, p, c.roof == Culture.Roof.FLAT ? Culture.Roof.GABLE : c.roof, -1, -1, w, d, h + 1, true, null);
		b.air(w / 2 - 1, 1, 0, w / 2 + 1, 3, 0);
		for (int x = 1; x < w - 1; x++)
			for (int z = 2; z < d - 1; z++)
				if (r.nextInt(3) > 0) {
					b.set(x, 1, z, s(Blocks.HAY_BLOCK));
					if (r.nextBoolean())
						b.set(x, 2, z, s(Blocks.HAY_BLOCK));
				}
		b.set(1, 1, 1, s(Blocks.COMPOSTER));
	}

	// ================================================================== святині

	/** Розмір святині (ширина, глибина) за народом. */
	static int[] shrineSize(Culture c) {
		return switch (c.shrine) {
			case BAROQUE -> new int[] {9, 17};
			case LOG -> new int[] {11, 13};
			case CROSS -> new int[] {13, 13};
			case STONE -> new int[] {9, 15};
			case SMALL -> new int[] {7, 11};
			case MOSQUE -> new int[] {17, 13};
			case STAVE -> new int[] {9, 13};
		};
	}

	private static void shrine(Builder b, Culture c, int w, int d) {
		Palette p = c.palette();
		for (int x = 0; x < w; x++)
			for (int z = 0; z < d; z++)
				b.foundation(x, -1, z, p.foundation);
		switch (c.shrine) {
			case BAROQUE -> baroque(b, p);
			case LOG -> logChurch(b, p);
			case CROSS -> hutsulChurch(b, p);
			case STONE -> stoneChurch(b, p);
			case SMALL -> smallChurch(b, p);
			case MOSQUE -> mosque(b, p);
			case STAVE -> stave(b, p);
		}
		ChurchDetails.exterior(b,c);
		if (c.shrine != Culture.Shrine.MOSQUE)
			ChurchDetails.entrance(b, c, doorX(BuildingType.SHRINE, c, w));
		if (c.shrine != Culture.Shrine.MOSQUE)
			churchDecor(b, p, w, d, doorX(BuildingType.SHRINE,c,w));
		ChurchInterior.decorate(b, c, w, d);
	}

	/**
	 * Оздоба церкви всередині: ікони з рушниками на стінах, свічники-канони, панікадило під банею, доріжка
	 * від входу до іконостасу. Ставимо лише в порожні клітинки біля суцільних стін, тож пасує до будь-якого стилю.
	 */
	/** Глуха стіна на висоті ікони й рушника (y 2–3): не скло, не шибка, не ґрати. */
	private static boolean blindWall(Builder b, int x, int z) {
		for (int y = 2; y <= 3; y++) {
			if (!b.inChunk(x, y, z))
				return false;
			BlockState st = b.get(x, y, z);
			if (!st.isSolid() || st.is(net.minecraftforge.common.Tags.Blocks.GLASS) || st.is(net.minecraftforge.common.Tags.Blocks.GLASS_PANES)
					|| st.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock || st.getBlock() instanceof net.minecraft.world.level.block.DoorBlock)
				return false;
		}
		return true;
	}

	/** Храмова ікона заданого сюжету (0..15, див. HolyIconBlock.TITLES), лицем у бік face. */
	static BlockState holyIcon(int variant, Direction face) {
		return Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON)
				.setValue(net.mcreator.mythologyolenchik.decor.HolyIconBlock.VARIANT, Math.floorMod(variant, net.mcreator.mythologyolenchik.decor.HolyIconBlock.VARIANTS)), face);
	}

	/** Храмова ікона, сюжет — за місцем у світі (сусідні різні). */
	static BlockState holyIcon(Builder b, int x, int y, int z, Direction face) {
		BlockPos w = b.world(x, y, z);
		return holyIcon(noise(w.getX(), w.getZ(), 7717) + y * 5, face);
	}

	/** Ряди іконостаса: місцевий (Христос праворуч від царських врат, Богородиця ліворуч, далі святі) і святковий. */
	private static final int[] ICON_LOW = {0, 1, 10, 2, 4, 3, 11, 12}, ICON_HIGH = {13, 7, 6, 8, 5, 9, 14, 3};

	static void churchDecor(Builder b, Palette p, int w, int d, int cx) {
		// ікони на бічних стінах: через три блоки, кожна — свій сюжет (раніше — однакові через крок, «мільйон ікон»)
		int seq = 0;
		for (int z = 3; z < d - 3; z += 4)
			for (int x = 1; x < w - 1; x++) {
				boolean leftWall = blindWall(b, x - 1, z);
				boolean rightWall = blindWall(b, x + 1, z);
				if (!b.inChunk(x, 2, z) || !b.get(x, 2, z).isAir() || leftWall == rightWall)
					continue;
				Direction look = leftWall ? EAST : WEST;
				b.set(x, 2, z, holyIcon(new int[] {2, 3, 4, 10, 11, 12, 9, 14}[seq++ % 8], look));
				if (b.inChunk(x, 3, z) && b.get(x, 3, z).isAir() && p.towel >= 0)
					b.set(x, 3, z, Builder.facing(s(HomeContent.towels[p.towel]), look));
				if (b.inChunk(x, 1, z) && b.get(x, 1, z).isAir())
					b.set(x, 1, z, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
				break;
			}
		// лави під стінами біля входу (між іконами)
		for (int z = 3; z < Math.min(d - 4, 8); z += 2)
			for (int x : new int[] {1, w - 2}) {
				int wx = x == 1 ? 0 : w - 1;
				if (b.inChunk(x, 1, z) && b.get(x, 1, z).isAir() && b.get(x, 0, z).isSolid() && b.inChunk(wx, 1, z) && b.get(wx, 1, z).isSolid())
					b.set(x, 1, z, Builder.facing(s(DecorBlocks.LAVA), x == 1 ? EAST : WEST));
			}
		// доріжка від дверей
		for (int z = 2; z < d - 2; z++)
					if (b.inChunk(cx, 1, z) && b.get(cx, 0, z).isSolid())
						carpet(b, cx, 1, z, s(Blocks.RED_CARPET));
		// канони (свічники) обабіч доріжки
		for (int dz : new int[] {d / 2 - 1, d / 2 + 2})
			for (int dx : new int[] {-2, 2}) {
				int x = cx + dx;
				if (b.inChunk(x, 1, dz) && b.get(x, 1, dz).isAir() && b.get(x, 0, dz).isSolid()) {
					b.set(x, 1, dz, s(Blocks.SPRUCE_FENCE));
					b.set(x, 2, dz, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 4));
				}
			}
		// панікадило: шукаємо стелю над центром
		int mz = d / 2;
		for (int y = 4; y < 22; y++) {
			if (!b.inChunk(cx, y, mz))
				break;
			if (!b.get(cx, y, mz).isAir()) {
				if (y >= 6) {
					for (int k = y - 1; k > y - 3; k--)
						b.set(cx, k, mz, s(Blocks.CHAIN));
					b.set(cx, y - 3, mz, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
				}
				break;
			}
		}
	}

	/** Коробка: підлога, порожнеча всередині, стіни з кутами. */
	static void box(Builder b, int x0, int z0, int x1, int z1, int h, BlockState wall, BlockState corner, BlockState floor) {
		for (int x = x0; x <= x1; x++)
			for (int z = z0; z <= z1; z++)
				b.set(x, 0, z, floor);
		b.air(x0 + 1, 1, z0 + 1, x1 - 1, h, z1 - 1);
		boolean log = wall.hasProperty(BlockStateProperties.AXIS);
		for (int y = 1; y <= h; y++)
			for (int x = x0; x <= x1; x++)
				for (int z = z0; z <= z1; z++) {
					if (!(x == x0 || x == x1 || z == z0 || z == z1))
						continue;
					boolean cor = (x == x0 || x == x1) && (z == z0 || z == z1);
					b.set(x, y, z, cor ? Builder.axis(corner, Direction.Axis.Y) : log ? Builder.axis(wall, z == z0 || z == z1 ? Direction.Axis.X : Direction.Axis.Z) : wall);
				}
	}

	static void plate(Builder b, int x0, int z0, int x1, int z1, int y, BlockState s) {
		b.fill(x0, y, z0, x1, y, z1, s);
	}

	/**
	 * Барабан 3×3 з вікнами й карнизом і баня-цибулина (ширша за барабан, з перехватом-шийкою і золотою маківкою);
	 * повертає висоту, де ставити хрест.
	 */
	static int dome(Builder b, int cx, int y, int cz, BlockState wall, BlockState dome, boolean big, int drum) {
		for (int dy = 0; dy < drum; dy++)
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++)
					b.set(cx + dx, y + dy, cz + dz, dx == 0 && dz == 0 ? wall : (dx == 0 || dz == 0) && dy == drum - 1 && drum >= 2 ? s(Blocks.GLASS_PANE) : wall);
		y += drum;
		BlockState gold = s(Blocks.GOLD_BLOCK);
		if (big) {
			// карниз барабана — золотий пояс
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++)
					b.set(cx + dx, y, cz + dz, dx == 0 && dz == 0 ? wall : gold);
			y++;
			// цибулина: розширюється до 5×5 (без кутів), тоді звужується
			for (int l = 0; l < 2; l++)
				for (int dx = -2; dx <= 2; dx++)
					for (int dz = -2; dz <= 2; dz++)
						if (Math.abs(dx) + Math.abs(dz) < 4)
							b.set(cx + dx, y + l, cz + dz, dome);
			b.fill(cx - 1, y + 2, cz - 1, cx + 1, y + 2, cz + 1, dome);
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++)
					if (dx == 0 || dz == 0)
						b.set(cx + dx, y + 3, cz + dz, dome);
			b.set(cx, y + 4, cz, dome);
			b.set(cx, y + 5, cz, gold);
			return y + 6;
		}
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				b.set(cx + dx, y, cz + dz, dome);
		for (int dx = -1; dx <= 1; dx++)
			for (int dz = -1; dz <= 1; dz++)
				if (dx == 0 || dz == 0)
					b.set(cx + dx, y + 1, cz + dz, dome);
		b.set(cx, y + 2, cz, dome);
		b.set(cx, y + 3, cz, gold);
		return y + 4;
	}

	/** Справжній золотий восьмикінечний хрест (окремий блок мода) — лицем до входу. */
	static void cross(Builder b, int x, int y, int z) {
		b.set(x, y, z, Builder.facing(s(DecorBlocks.ZOLOTYI_KHREST), NORTH));
		b.set(x, y + 1, z, AIR);
	}

	static void bell(Builder b, int x, int y, int z) {
		b.set(x, y, z, s(Blocks.BELL).setValue(BellBlock.ATTACHMENT, BellAttachType.CEILING).setValue(BellBlock.FACING, NORTH));
	}

	/** Іконостас: золотава стіна з царськими вратами посередині. */
	static void iconostasis(Builder b, int x0, int x1, int z, int h) {
		int cx=(x0+x1)/2;
		for(int x=x0;x<=x1;x++)for(int y=1;y<=h;y++) {
			boolean door=Math.abs(x-cx)<=1 && y<=3;
			boolean cornice=y==h || y==h-1 && (x-cx)%2==0;
			BlockState material=cornice?s(Blocks.CHISELED_SANDSTONE):
					x==x0 || x==x1?Builder.axis(s(Blocks.STRIPPED_OAK_LOG),Direction.Axis.Y):s(Blocks.DARK_OAK_PLANKS);
			b.set(x,y,z,door?AIR:material);
		}
		for(int x=x0;x<=x1;x++) {
			if(Math.abs(x-cx)<=1)continue;
			// праворуч від врат (для того, хто стоїть лицем до вівтаря, це менший x) — Христос, ліворуч — Богородиця
			int k=(Math.abs(x-cx)-2)*2+(x<cx?0:1);
			b.set(x,2,z-1,holyIcon(ICON_LOW[k%ICON_LOW.length]+k/ICON_LOW.length*5,NORTH));
			if(h>=5)b.set(x,4,z-1,holyIcon(ICON_HIGH[k%ICON_HIGH.length]+k/ICON_HIGH.length*5,NORTH));
		}
		if(h>=5)b.set(cx,4,z-1,holyIcon(15,NORTH)); // Спас Нерукотворний над царськими вратами
		// Позолота акцентами, різьблений карниз, свічники й аналой обабіч проходу.
		b.set(cx,h,z,s(Blocks.GOLD_BLOCK));
		for(int x:new int[]{x0,x1}) {
			b.set(x,1,z-1,s(Blocks.RED_BANNER).setValue(net.minecraft.world.level.block.BannerBlock.ROTATION,8));
			b.set(x,1,z-2,s(Blocks.SPRUCE_FENCE));
			b.set(x,2,z-2,s(Blocks.CANDLE).setValue(CandleBlock.LIT,true).setValue(CandleBlock.CANDLES,3));
		}
		b.set(cx-2,1,z-3,Builder.facing(s(Blocks.LECTERN),SOUTH));
	}

	static void tallWindow(Builder b, int x, int z, int y0, int y1) {
		for (int y = y0; y <= y1; y++)
			b.set(x, y, z, s(Blocks.GLASS_PANE));
	}

	/** Наддніпрянська: біла, три бані (козацьке бароко). */
	private static void baroque(Builder b, Palette p) {
		BlockState W = p.shrineWall, C = s(Blocks.SMOOTH_QUARTZ), F = s(Blocks.POLISHED_ANDESITE);
		box(b, 1, 0, 7, 4, 6, W, C, F);
		box(b, 0, 4, 8, 12, 8, W, C, F);
		box(b, 1, 12, 7, 16, 6, W, C, F);
		b.air(3, 1, 4, 5, 3, 4);
		plate(b, 1, 0, 7, 4, 7, W);
		plate(b, 0, 4, 8, 12, 9, W);
		plate(b, 1, 12, 7, 16, 7, W);
		cross(b, 4, dome(b, 4, 8, 2, W, p.dome, false, 2), 2);
		cross(b, 4, dome(b, 4, 10, 8, W, p.dome, true, 2), 8);
		cross(b, 4, dome(b, 4, 8, 14, W, p.dome, false, 2), 14);
		iconostasis(b, 1, 7, 12, 5);
		b.door(4, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		for (int z : new int[] {7, 10}) {
			tallWindow(b, 0, z, 2, 5);
			tallWindow(b, 8, z, 2, 5);
		}
		tallWindow(b, 1, 2, 2, 3);
		tallWindow(b, 7, 2, 2, 3);
		tallWindow(b, 4, 16, 2, 4);
		b.set(4, 1, 14, Builder.facing(s(Blocks.LECTERN), NORTH));
		b.set(4, 8, 8, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		bell(b, 4, 6, 2);
	}

	/** Поліська: зрубна, одна баня, окрема дзвіниця. */
	private static void logChurch(Builder b, Palette p) {
		BlockState F = s(Blocks.SPRUCE_PLANKS), D = s(Blocks.DARK_OAK_PLANKS);
		box(b, 0, 0, 6, 12, 5, p.shrineWall, s(Blocks.STRIPPED_OAK_LOG), F);
		plate(b, 0, 0, 6, 12, 6, F);
		Palette roof = new Palette();
		roof.roofStairs = s(Blocks.DARK_OAK_STAIRS);
		roof.roofSlab = s(Blocks.DARK_OAK_SLAB);
		roof.roofFull = D;
		roof.gable = D;
		gable(b, roof, -1, -1, 7, 13, 6, false, false, null);
		cross(b, 3, dome(b, 3, 10, 6, D, D, false, 2), 6);
		iconostasis(b, 1, 5, 9, 4);
		b.door(3, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		for (int z : new int[] {4, 7}) {
			tallWindow(b, 0, z, 2, 3);
			tallWindow(b, 6, z, 2, 3);
		}
		b.set(3, 5, 5, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		// дзвіниця
		for (int y = 1; y <= 7; y++)
			for (int x : new int[] {8, 10})
				for (int z : new int[] {1, 3})
					b.set(x, y, z, Builder.axis(s(Blocks.OAK_LOG), Direction.Axis.Y));
		plate(b, 8, 1, 10, 3, 0, F);
		plate(b, 8, 1, 10, 3, 4, F);
		plate(b, 8, 1, 10, 3, 7, F);
		hip(b, s(Blocks.DARK_OAK_STAIRS), s(Blocks.DARK_OAK_SLAB), 7, 0, 11, 4, 8, null);
		bell(b, 9, 6, 2);
		cross(b, 9, 11, 2);
	}

	/** Гуцульська: хрестова, п'ять зрубів, бані на середньому. */
	private static void hutsulChurch(Builder b, Palette p) {
		BlockState W = p.shrineWall, L = s(Blocks.SPRUCE_LOG), F = s(Blocks.SPRUCE_PLANKS);
		int[][] arms = {{4, 0, 8, 3}, {4, 9, 8, 12}, {0, 4, 3, 8}, {9, 4, 12, 8}};
		for (int[] a : arms) {
			box(b, a[0], a[1], a[2], a[3], 5, W, L, F);
			plate(b, a[0], a[1], a[2], a[3], 6, F);
			steep(b, p, a[0] - 1, a[1] - 1, a[2] + 1, a[3] + 1, 6, null);
		}
		box(b, 3, 3, 9, 9, 8, W, L, F);
		b.air(5, 1, 3, 7, 3, 3);
		b.air(3, 1, 5, 3, 3, 7);
		b.air(9, 1, 5, 9, 3, 7);
		plate(b, 3, 3, 9, 9, 9, F);
		steep(b, p, 2, 2, 10, 10, 9, null);
		int top = 9 + 1 + 2 * 4;
		cross(b, 6, dome(b, 6, top, 6, F, p.dome, false, 2), 6);
		iconostasis(b, 5, 7, 9, 4);
		b.door(6, 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
		tallWindow(b, 0, 6, 2, 3);
		tallWindow(b, 12, 6, 2, 3);
		b.set(6, 8, 6, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
	}

	/** Подільська: кам'яна, велика баня, дзвіниця над входом. */
	private static void stoneChurch(Builder b, Palette p) {
		BlockState W = p.shrineWall, C = s(Blocks.STONE_BRICKS), F = s(Blocks.POLISHED_ANDESITE);
		box(b, 0, 4, 8, 14, 7, W, C, F);
		box(b, 2, 0, 6, 4, 10, W, C, F);
		b.air(3, 1, 4, 5, 3, 4);
		plate(b, 0, 4, 8, 14, 8, W);
		plate(b, 2, 0, 6, 4, 11, W);
		cross(b, 4, dome(b, 4, 9, 9, W, p.dome, true, 2), 9);
		cross(b, 4, dome(b, 4, 12, 2, W, p.dome, false, 1), 2);
		iconostasis(b, 1, 7, 12, 5);
		b.door(4, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		for (int z : new int[] {7, 10}) {
			tallWindow(b, 0, z, 2, 5);
			tallWindow(b, 8, z, 2, 5);
		}
		tallWindow(b, 4, 0, 6, 8);
		b.set(4, 7, 9, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		bell(b, 4, 10, 2);
	}

	/** Степова: невелика біла, одна блакитна баня, дзвіночок над входом. */
	private static void smallChurch(Builder b, Palette p) {
		BlockState W = p.shrineWall, C = s(Blocks.SMOOTH_QUARTZ), F = s(Blocks.POLISHED_ANDESITE);
		box(b, 0, 0, 6, 10, 6, W, C, F);
		plate(b, 0, 0, 6, 10, 7, W);
		cross(b, 3, dome(b, 3, 8, 6, W, p.dome, true, 2), 6);
		b.set(2, 8, 1, W);
		b.set(4, 8, 1, W);
		b.set(2, 9, 1, W);
		b.set(4, 9, 1, W);
		plate(b, 2, 1, 4, 1, 10, W);
		bell(b, 3, 9, 1);
		cross(b, 3, 11, 1);
		iconostasis(b, 1, 5, 8, 4);
		b.door(3, 1, 0, s(Blocks.OAK_DOOR), NORTH);
		for (int z : new int[] {3, 6}) {
			tallWindow(b, 0, z, 2, 4);
			tallWindow(b, 6, z, 2, 4);
		}
		b.set(3, 6, 5, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
	}

	/** Джамі: зала з банею, мінарет, килими, міхраб. */
	private static void mosque(Builder b, Palette p) {
		BlockState W = p.shrineWall, C = s(Blocks.SMOOTH_SANDSTONE), Q = s(Blocks.SMOOTH_QUARTZ);
		box(b, 0, 0, 12, 12, 6, W, C, s(Blocks.DARK_OAK_PLANKS));
		for (int x = -1; x <= 13; x++)
			for (int z = -1; z <= 13; z++) {
				b.set(x, 7, z, C);
				if (x == -1 || x == 13 || z == -1 || z == 13)
					b.set(x, 8, z, Builder.slab(s(Blocks.SMOOTH_SANDSTONE_SLAB), false));
			}
		for (int dy = 0; dy <= 3; dy++) {
			double r2 = 3.6 * 3.6 - dy * dy * 1.3;
			for (int dx = -3; dx <= 3; dx++)
				for (int dz = -3; dz <= 3; dz++)
					if (dx * dx + dz * dz <= r2)
						b.set(6 + dx, 8 + dy, 6 + dz, p.dome);
		}
		b.set(6, 12, 6, s(Blocks.LIGHTNING_ROD));
		// мінарет
		for (int y = 0; y <= 15; y++)
			b.fill(14, y, 1, 16, y, 3, Q);
		for (int x = 13; x <= 17; x++)
			for (int z = 0; z <= 4; z++)
				if (x == 13 || x == 17 || z == 0 || z == 4) {
					b.set(x, 12, z, Builder.slab(s(Blocks.SMOOTH_QUARTZ_SLAB), true));
					b.set(x, 13, z, s(Blocks.SANDSTONE_WALL));
				}
		b.fill(14, 16, 1, 16, 16, 3, p.dome);
		b.set(15, 17, 2, p.dome);
		b.set(15, 18, 2, s(Blocks.LIGHTNING_ROD));
		// міхраб і всередині
		b.fill(6, 1, 12, 6, 3, 12, s(Blocks.CHISELED_SANDSTONE));
		b.set(5, 2, 11, s(Blocks.LANTERN));
		b.set(7, 2, 11, s(Blocks.LANTERN));
		b.door(6, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		for (int x : new int[] {2, 4, 8, 10})
			tallWindow(b, x, 0, 2, 4);
		for (int z : new int[] {3, 6, 9}) {
			tallWindow(b, 0, z, 2, 4);
			tallWindow(b, 12, z, 2, 4);
		}
		b.set(4, 6, 6, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		b.set(8, 6, 6, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
		for (int x = 1; x < 12; x++)
			for (int z = 1; z < 12; z++)
				carpet(b, x, 1, z, (x + z) % 4 == 0 ? s(Blocks.ORANGE_CARPET) : s(Blocks.RED_CARPET));
	}

	/** Ставкірка: три яруси двосхилих дахів і шпиль. */
	private static void stave(Builder b, Palette p) {
		BlockState W = p.shrineWall, L = s(Blocks.DARK_OAK_LOG), F = s(Blocks.SPRUCE_PLANKS);
		Palette roof = new Palette();
		roof.roofStairs = s(Blocks.DARK_OAK_STAIRS);
		roof.roofSlab = s(Blocks.DARK_OAK_SLAB);
		roof.roofFull = W;
		roof.gable = W;
		box(b, 0, 0, 8, 12, 4, W, L, F);
		plate(b, 0, 0, 8, 12, 5, W);
		gable(b, roof, -1, -1, 9, 13, 5, false, false, null);
		for (int y = 6; y <= 10; y++)
			for (int x = 2; x <= 6; x++)
				for (int z = 3; z <= 9; z++)
					if (x == 2 || x == 6 || z == 3 || z == 9)
						b.set(x, y, z, W);
		plate(b, 2, 3, 6, 9, 11, W);
		gable(b, roof, 1, 2, 7, 10, 11, false, false, null);
		for (int y = 12; y <= 15; y++)
			for (int x = 3; x <= 5; x++)
				for (int z = 5; z <= 7; z++)
					if (x != 4 || z != 6)
						b.set(x, y, z, W);
		hip(b, roof.roofStairs, roof.roofSlab, 2, 4, 6, 8, 16, null);
		b.set(4, 18, 6, W);
		cross(b, 4, 19, 6);
		b.door(4, 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
		for (int z : new int[] {4, 8}) {
			b.set(0, 2, z, s(Blocks.GLASS_PANE));
			b.set(8, 2, z, s(Blocks.GLASS_PANE));
		}
		b.set(4, 1, 11, s(Blocks.SMOOTH_STONE));
		iconostasis(b,1,7,9,4);
		b.set(4, 2, 11, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 4));
		b.set(4, 4, 6, s(Blocks.LANTERN).setValue(LanternBlock.HANGING, true));
	}

	// ================================================================== майдан

	/**
	 * Шинок усередині: праворуч — стійка, за нею шинкар і бочки з пивом і горілкою; ліворуч — два окремі столи з лавами
	 * (за першим четверо, за другим п'ятеро), біля стійки стоять ті, хто зайшов на чарку.
	 */
	static void tavernInside(Builder b, Culture c, Palette p, int w, int d, int h, BlockState lantern) {
		BlockState top = Builder.slab(p.planksSlab, true);
		// стійка: x = 8, z 1..4, прохід за стійку — z 5
		for (int z = 1; z <= 4; z++)
			b.set(8, 1, z, z == 1 || z == 4 ? Builder.axis(p.log, Direction.Axis.Y) : p.planks);
		for (int z = 1; z <= 4; z++)
			b.set(8, 2, z, top);
		b.set(8, 3, 2, AIR);
		b.set(8, 2, 2, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 2));
		b.set(8, 2, 3, s(Blocks.DECORATED_POT));
		// за стійкою: бочки в два яруси, полиця з пляшками
		for (int z = 1; z <= d - 2; z++) {
			b.set(w - 2, 1, z, Builder.facing(s(Blocks.BARREL), WEST));
			if (z <= 4)
				b.set(w - 2, 2, z, Builder.facing(s(Blocks.BARREL), WEST));
		}
		b.set(w - 2, 3, 2, Builder.slab(p.planksSlab, false));
		b.set(w - 2, 3, 3, s(Blocks.BREWING_STAND));
		b.chest(9, 1, d - 2, NORTH, loot(c));
		// два столи (свої, різьблені) і лави довкола — місця збігаються з Village.TAV_SEATS
		BlockState stil = s(DecorBlocks.STIL);
		for (int x = 3; x <= 4; x++) {
			b.set(x, 1, 2, stil);
			b.set(x, 1, 5, stil);
			b.set(x, 1, 3, Builder.facing(s(DecorBlocks.LAVA), NORTH));
			b.set(x, 1, 4, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
			b.set(x, 1, 6, Builder.facing(s(DecorBlocks.LAVA), NORTH));
		}
		b.set(2, 1, 2, Builder.facing(s(DecorBlocks.LAVA), EAST));
		b.set(5, 1, 2, Builder.facing(s(DecorBlocks.LAVA), WEST));
		b.set(5, 1, 5, Builder.facing(s(DecorBlocks.LAVA), WEST));
		// на столах — свічка, хліб у мисці
		b.set(3, 2, 2, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 3));
		b.set(4, 2, 5, s(Blocks.CANDLE).setValue(CandleBlock.LIT, true).setValue(CandleBlock.CANDLES, 1));
		b.set(4, 2, 2, s(Blocks.FLOWER_POT));
		// світло
		b.set(3, h, 3, lantern);
		b.set(4, h, 5, lantern);
		b.set(9, h, 3, lantern);
		b.set(6, h, 2, lantern);
	}

	/** Майдан радіуса R з центром у (R, R): криниця, дошка оголошень, лави, ліхтарі. */
	/** На скільки блоків довкола майдану сягає укіс (блок на блок): майдан на схилі не стоїть на прямовисній стіні. */
	static final int SQUARE_BERM = 10;

	static void squareTerrain(Builder b, Culture c, int R) {
		squareTerrain(b, c, R, false);
	}

	/** Двір, закуток між домами: стара бруківка без жолоба (у місті — мощення проїзду). */
	static BlockState street(Culture c, int x, int z, boolean curb, boolean gutter) {
		return c == Culture.TATAR ? street(c, x, z, 3, 2, false) : cityPave(c, x, z, 3, x + z, 9, 0);
	}

	/** Ширина тротуару з кожного боку за шириною вулиці: 11–13 і 9 — два, 7 — один, вужчі — без тротуару. */
	static int sidewalk(int width) {
		return width >= 15 ? 4 : width >= 13 ? 3 : width >= 9 ? 2 : width >= 7 ? 1 : 0;
	}

	/** Те саме за класом вулиці (CityHouses знає лише клас). */
	static int sidewalkOf(int cls) {
		return cls == 0 ? 3 : cls <= 2 ? 2 : 0;
	}

	/**
	 * Міське мощення з тротуарами. edge — ряд від краю вулиці (0 — під фасадами), sw — ширина тротуару, along — координата
	 * вздовж вулиці (кладка рядами впоперек). Ряди edge &lt; sw — тротуар з великих плит; ряд edge == sw — ринва під бордюром;
	 * далі — проїзд: кам'яна цегла, моховита й потріскана, чистий камінь, андезит, булиги — дрібка; кожен шостий ряд — суцільна
	 * смуга з цегли, щоб читалася кладка.
	 */
	static BlockState cityPave(Culture c, int x, int z, int cls, int along, int edge, int sw) {
		if (c == Culture.TATAR)
			return street(c, x, z, cls, edge, false);
		int n = noise(x, z, 43) % 20;
		if (edge < sw) {
			int plate = noise(x >> 1, z >> 1, 41) % 20; // плити 2×2
			if (edge == 0 && n == 0)
				return s(Blocks.MOSSY_STONE_BRICKS);
			if (n == 1)
				return s(Blocks.CRACKED_STONE_BRICKS);
			return s(plate < 9 ? Blocks.SMOOTH_STONE : plate < 15 ? Blocks.POLISHED_ANDESITE : plate < 18 ? Blocks.STONE : Blocks.STONE_BRICKS);
		}
		if (edge == sw && sw > 0) // ринва під бордюром: вода тече тут, тож і мох
			return s(n < 13 ? Blocks.STONE_BRICKS : n < 17 ? Blocks.SMOOTH_STONE : Blocks.MOSSY_STONE_BRICKS);
		if (Math.floorMod(along, 6) == 0)
			return s(n < 16 ? Blocks.STONE_BRICKS : Blocks.CRACKED_STONE_BRICKS);
		int k = noise(x, z, 45) % 100;
		boolean mid = edge - sw >= 3; // посередині проїзду мох витоптано
		if (k < 34)
			return s(Blocks.STONE_BRICKS);
		if (k < 46)
			return s(mid && k >= 40 ? Blocks.STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
		if (k < 56)
			return s(Blocks.CRACKED_STONE_BRICKS);
		if (k < 71)
			return s(Blocks.STONE);
		if (k < 86)
			return s(Blocks.ANDESITE);
		if (k < 94)
			return s(Blocks.POLISHED_ANDESITE);
		if (k < 97)
			return s(Blocks.COBBLESTONE);
		return s(mid ? Blocks.STONE : Blocks.MOSSY_COBBLESTONE);
	}

	/** Клас вулиці за її шириною (бруківка між фасадами): 0 — головна, 1 — звичайна, 2 — бічна, 3 — завулок, двір, шлях за брамою. */
	static int streetClass(int width) {
		return width >= 13 ? 0 : width >= 11 ? 1 : width >= 9 ? 2 : 3;
	}

	/**
	 * Стара бруківка без сучасних бордюрів і тротуарів. Кожен клас вулиці має свою кладку: головна — тесані плити й великі
	 * «коцюби» з жолобом посередині, звичайна — дрібний камінь з жолобом, бічна — нерівний бут, завулок — бут, витоптана земля
	 * й мох. Скрізь — латки ремонту (смугами, бо камінь клали шматками), біля стін темніше й мохом поросло.
	 * edge — відстань від краю вулиці (0 — під стінами домів), centre — середня смуга (жолоб).
	 */
	static BlockState street(Culture c, int x, int z, int cls, int edge, boolean centre) {
		int n = noise(x, z, 21) % 20, patch = noise(x >> 2, z >> 2, 23) % 12, rough = noise(x >> 1, z >> 1, 25) % 9;
		if (c == Culture.TATAR) {
			if (centre && cls <= 1)
				return s(Blocks.SMOOTH_SANDSTONE);
			if (patch == 0)
				return s(Blocks.COBBLESTONE);
			return s(n < 9 ? Blocks.SANDSTONE : n < 14 ? Blocks.CUT_SANDSTONE : n < 18 ? Blocks.SMOOTH_SANDSTONE : Blocks.COBBLESTONE);
		}
		if (centre && cls <= 1) // жолоб: тесаний камінь, подекуди вже вибитий
			return s(n < 15 ? Blocks.SMOOTH_STONE : n < 18 ? Blocks.STONE : Blocks.COBBLESTONE);
		boolean wall = edge == 0; // під стінами: сиро, мох
		switch (cls) {
			case 0 -> {
				if (patch == 0) // латка — перекладено старою цеглою з тесаним каменем
					return s(n < 12 ? Blocks.STONE_BRICKS : n < 17 ? Blocks.CRACKED_STONE_BRICKS : Blocks.ANDESITE);
				if (patch == 1)
					return s(n < 14 ? Blocks.COBBLESTONE : Blocks.ANDESITE);
				if (wall && n >= 17)
					return s(Blocks.MOSSY_COBBLESTONE);
				return s(n < 6 ? Blocks.POLISHED_ANDESITE : n < 11 ? Blocks.ANDESITE : n < 15 ? Blocks.STONE : n < 18 ? Blocks.COBBLESTONE : Blocks.TUFF);
			}
			case 1 -> {
				if (patch == 0)
					return s(n < 10 ? Blocks.ANDESITE : Blocks.STONE);
				if (wall && n >= 16)
					return s(Blocks.MOSSY_COBBLESTONE);
				return s(n < 10 ? Blocks.COBBLESTONE : n < 14 ? Blocks.ANDESITE : n < 17 ? Blocks.STONE : n < 19 ? Blocks.TUFF : Blocks.MOSSY_COBBLESTONE);
			}
			case 2 -> {
				if (rough == 0 && !wall) // витоптано до землі
					return s(n < 12 ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD);
				if (wall && n >= 14)
					return s(Blocks.MOSSY_COBBLESTONE);
				return s(n < 11 ? Blocks.COBBLESTONE : n < 15 ? Blocks.ANDESITE : n < 18 ? Blocks.MOSSY_COBBLESTONE : Blocks.TUFF);
			}
			default -> {
				if (rough <= 1)
					return s(n < 10 ? Blocks.COARSE_DIRT : Blocks.PACKED_MUD);
				return s(n < 9 ? Blocks.COBBLESTONE : n < 13 ? Blocks.MOSSY_COBBLESTONE : n < 17 ? Blocks.ANDESITE : Blocks.TUFF);
			}
		}
	}

	/** Міський майдан: бруківка, кільця й промені з тесаного каменю від криниці. */
	private static BlockState cityPlaza(Culture c, int dx, int dz, double dist, int R) {
		boolean sand = c == Culture.TATAR;
		// майдан — найрівніший: тесані плити, кільце й промені навколо фонтана
		if (dist <= 2.6 || dist >= 5.5 && dist <= 6.5 || R > 10 && dist >= R - 2.5 && dist <= R - 1.5)
			return s(sand ? Blocks.CUT_SANDSTONE : Blocks.STONE_BRICKS);
		if (dx == 0 || dz == 0)
			return s(sand ? Blocks.SMOOTH_SANDSTONE : Blocks.SMOOTH_STONE);
		if (sand)
			return street(c, dx, dz, 0, 3, false);
		int n = noise(dx, dz, 27) % 20;
		return s(n < 8 ? Blocks.POLISHED_ANDESITE : n < 13 ? Blocks.STONE_BRICKS : n < 17 ? Blocks.ANDESITE : n < 19 ? Blocks.SMOOTH_STONE : Blocks.CRACKED_STONE_BRICKS);
	}

	static void squareTerrain(Builder b, Culture c, int R, boolean city) {
		Palette p = c.palette();
		for (int x = -SQUARE_BERM; x <= 2 * R + SQUARE_BERM; x++)
			for (int z = -SQUARE_BERM; z <= 2 * R + SQUARE_BERM; z++) {
				if (!b.inChunk(x, 0, z))
					continue;
				double dist = Math.sqrt((x - R) * (x - R) + (z - R) * (z - R));
				// рівняємо цілий квадрат (і кути, де торгові місця), а не лише коло — нічого не висне над схилом
				double sq = Math.max(Math.abs(x - R), Math.abs(z - R));
				int g = b.ground(x, z);
				if (sq <= R) {
					b.clearNatural(x, 1, Math.max(24, g), z);
					if (g < 0)
						b.foundation(x, -1, z, s(Blocks.DIRT));
					b.set(x, 0, z, city ? cityPlaza(c, x - R, z - R, dist, R) : plaza(c, p, x - R, z - R, dist, R));
				} else {
					int ring = (int) Math.ceil(sq - R);
					// виїмка — до 3 блоків (як було); насип — укосом блок на блок аж до землі, вкритим травою
					if (g > ring && ring <= 3)
						b.clearNatural(x, ring + 1, g, z);
					else if (g < -ring)
						for (int y = g + 1; y <= -ring; y++)
							if (b.get(x, y, z).canBeReplaced() && b.get(x, y, z).getFluidState().isEmpty())
								b.set(x, y, z, y < -ring ? s(Blocks.DIRT) : ring <= 2 ? p.yard : s(Blocks.GRASS_BLOCK));
				}
			}
	}

	/**
	 * Покриття майдану: в українських селах — не грязюка, а толока (трава) зі стежками-променями від криниці, стежкою
	 * колом і бруківкою довкола криниці; в інших — своє (гравій, камінь, пісок), з латками стежок.
	 */
	private static BlockState plaza(Culture c, Palette p, int dx, int dz, double dist, int R) {
		boolean mud = p.plaza.is(Blocks.COARSE_DIRT);
		if (!mud || R < 9)
			return noise(dx, dz, 7) % 5 == 0 ? p.path : p.plaza;
		int n = noise(dx, dz, 11) % 9;
		if (dist <= 2.6)
			return n == 0 ? s(Blocks.MOSSY_COBBLESTONE) : s(Blocks.COBBLESTONE);
		boolean spoke = Math.abs(dx) <= 1 || Math.abs(dz) <= 1;
		boolean ring = dist >= 5.4 && dist <= 6.6;
		if (spoke || ring)
			return n == 0 ? s(Blocks.COARSE_DIRT) : p.path;
		// біля стежок трава витоптана латками
		return n == 0 ? s(Blocks.COARSE_DIRT) : s(Blocks.GRASS_BLOCK);
	}

	/**
	 * Ятка на майдані — справжня торгова будка: прилавок (верхні півблоки) перед продавцем, по кутах стовпці,
	 * смугасте полотняне піддашшя над продавцем і покупцем, позаду — бочка й кошик. Поки ятка закрита, прилавок
	 * накрито рядном; крам і вивіску-символ на піддашші ставить Stalls за ремеслом того, хто сьогодні торгує.
	 * Місця: продавець (6, 7), прилавок z = 6, покупець (6, 5) — див. Village.stall.
	 */
	private static void stall(Builder b, Culture c, int R, int i) {
		Palette p = c.palette();
		int ix = (i & 1) == 0 ? 1 : -1, iz = (i & 2) == 0 ? 1 : -1;
		// місця — як у Village.stall (продавець 6/7, прилавок 6, покупець 5)
		int so = 6, sx = R + so * ix, sz = R + so * iz, back = sz + iz, front = sz - iz;
		// піддашшя — натягнуте рядно (домоткане полотно: біле, сіре чи буре), а не міська маркіза
		net.minecraft.world.item.DyeColor[] ryadno = {net.minecraft.world.item.DyeColor.WHITE, net.minecraft.world.item.DyeColor.LIGHT_GRAY,
				net.minecraft.world.item.DyeColor.BROWN, net.minecraft.world.item.DyeColor.WHITE};
		BlockState roof = SettlementContent.fairCanvas.defaultBlockState().setValue(FairCanvasBlock.COLOR, ryadno[i % 4])
				.setValue(FairCanvasBlock.FORM, FairCanvasBlock.FLAT);
		for (int x = sx - 2; x <= sx + 2; x++) {
			for (int z = Math.min(front, back); z <= Math.max(front, back); z++) {
				for (int y = 1; y <= 5; y++)
					if (b.inChunk(x, y, z) && !b.get(x, y, z).isAir() && !b.get(x, y, z).is(Blocks.LANTERN) && !(b.get(x, y, z).getBlock() instanceof net.minecraft.world.level.block.FenceBlock))
						b.set(x, y, z, AIR);
				if (z != front)
					b.set(x, 0, z, p.path);
				b.set(x, 4, z, roof);
			}
		}
		// прилавок і рядно на ньому
		for (int x = sx - 1; x <= sx + 1; x++) {
			b.set(x, 1, sz, Builder.slab(p.planksSlab, true));
			b.set(x, 2, sz, Stalls.CLOTH[i]);
		}
		// стовпці: по боках прилавка й позаду продавця
		for (int x : new int[] {sx - 2, sx + 2})
			for (int z : new int[] {sz, back})
				for (int y = 1; y <= 3; y++)
					b.set(x, y, z, s(Blocks.SPRUCE_FENCE));
		// бочка й кошик обабіч продавця
		b.set(sx - 1, 1, back, Builder.facing(s(Blocks.BARREL), UP));
		b.set(sx + 1, 1, back, s(Blocks.COMPOSTER));
	}

	static void square(Builder b, Culture c, int R, Consumer<BlockPos> boardPlaced) {
		square(b, c, R, false, false, boardPlaced);
	}

	static void square(Builder b, Culture c, int R, boolean city, Consumer<BlockPos> boardPlaced) {
		square(b, c, R, city, false, boardPlaced);
	}

	/** Міський майдан (не кримський): фонтан, кам'яні лави, ковані ліхтарі, поміст для оголошень. */
	/** Восьмикутник фонтанної чаші радіуса 3. */
	private static boolean octa(int dx, int dz) {
		return octa(dx, dz, 3);
	}

	/** Восьмикутник радіуса r (зрізані кути). */
	private static boolean octa(int dx, int dz, int r) {
		return Math.max(Math.abs(dx), Math.abs(dz)) <= r && Math.abs(dx) + Math.abs(dz) <= r + (r + 1) / 2;
	}

	private static void citySquare(Builder b, Culture c, int R, boolean big) {
		BlockState bricks = s(Blocks.STONE_BRICKS);
		// на великому майдані (R ≥ 12) чаша ширша — радіус 5, і все довкола відсунуте на k
		int fr = R >= 12 ? 5 : 3, k = fr - 3;
		if (k > 0) {
			// бруківка майдану: два кільця довкола чаші й рамка з гладкого каменю, від неї — промені до вулиць
			for (int dx = -R; dx <= R; dx++)
				for (int dz = -R; dz <= R; dz++) {
					int ch = Math.max(Math.abs(dx), Math.abs(dz));
					boolean ring1 = octa(dx, dz, fr + 1) && !octa(dx, dz, fr), ring2 = octa(dx, dz, fr + 3) && !octa(dx, dz, fr + 2);
					boolean frame = ch == R - 3, ray = (dx == 0 || dz == 0) && ch > fr + 3 && ch < R - 3;
					if (ring1 || ray)
						b.set(R + dx, 0, R + dz, s(Blocks.POLISHED_ANDESITE));
					else if (ring2 || frame)
						b.set(R + dx, 0, R + dz, s(Blocks.SMOOTH_STONE));
				}
		}
		// фонтан: восьмикутна чаша 7×7 із кам'яним бортом, вода врівень із бруківкою; посередині — двоярусний фонтан:
		// стовп, на ньому верхня чаша, з неї вода стікає на чотири боки в нижню (у великих містах — колона зі скульптурою)
		for (int dx = -fr; dx <= fr; dx++)
			for (int dz = -fr; dz <= fr; dz++) {
				if (!octa(dx, dz, fr))
					continue;
				boolean rim = !octa(dx + 1, dz, fr) || !octa(dx - 1, dz, fr) || !octa(dx, dz + 1, fr) || !octa(dx, dz - 1, fr);
				if (rim) {
					b.set(R + dx, -1, R + dz, bricks);
					b.set(R + dx, 0, R + dz, bricks);
					b.set(R + dx, 1, R + dz, Builder.slab(s(Blocks.SMOOTH_STONE_SLAB), false));
					for (int y = 2; y <= 5; y++)
						b.set(R + dx, y, R + dz, AIR);
				} else {
					b.set(R + dx, -2, R + dz, bricks);
					boolean mid = dx == 0 && dz == 0;
					b.set(R + dx, -1, R + dz, mid ? bricks : s(Blocks.WATER));
					b.set(R + dx, 0, R + dz, mid ? bricks : s(Blocks.WATER));
					for (int y = 1; y <= 6; y++)
						b.set(R + dx, y, R + dz, AIR);
				}
			}
		if (k > 0)
			// широка чаша: чотири малі струмені — кам'яні тумби з водою, що б'є вгору й падає в чашу
			for (Direction dd : Direction.Plane.HORIZONTAL) {
				int jx = R + dd.getStepX() * 3, jz = R + dd.getStepZ() * 3;
				b.set(jx, 0, jz, s(Blocks.CHISELED_STONE_BRICKS));
				b.set(jx, 1, jz, s(Blocks.STONE_BRICK_WALL));
				b.set(jx, 2, jz, s(Blocks.WATER));
			}
		if (big) {
			// велике місто: посеред чаші — колона на постаменті, на капітелі — позолочена фігура покровителя
			b.set(R, 1, R, s(Blocks.CHISELED_STONE_BRICKS));
			b.set(R, 2, R, s(Blocks.POLISHED_ANDESITE));
			for (int y = 3; y <= 6; y++)
				b.set(R, y, R, s(Blocks.STONE_BRICK_WALL));
			b.set(R, 7, R, s(Blocks.CHISELED_STONE_BRICKS));
			for (Direction dd : Direction.Plane.HORIZONTAL)
				b.set(R + dd.getStepX(), 1, R + dd.getStepZ(), Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), dd.getOpposite(), false));
			// позолочений архангел із мечем і щитом (не стійка для броні в шоломі)
			b.set(R, 8, R, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.FOUNTAIN_STATUE), SOUTH));
			b.set(R, 9, R, AIR);
		} else {
			b.set(R, 1, R, s(Blocks.CHISELED_STONE_BRICKS));
			b.set(R, 2, R, s(Blocks.STONE_BRICK_WALL));
			// верхня чаша: посередині плита, по боках — перевернуті сходи, кути — плити
			b.set(R, 3, R, s(Blocks.POLISHED_ANDESITE));
			for (Direction dd : Direction.Plane.HORIZONTAL)
				b.set(R + dd.getStepX(), 3, R + dd.getStepZ(), Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), dd.getOpposite(), true));
			for (int sx = -1; sx <= 1; sx += 2)
				for (int sz = -1; sz <= 1; sz += 2)
					b.set(R + sx, 3, R + sz, Builder.slab(s(Blocks.STONE_BRICK_SLAB), true));
			b.set(R, 4, R, s(Blocks.WATER)); // б'є з верхньої чаші й стікає в нижню
		}
		// поміст для оголошень — ліворуч від дошки: два кроки вгору, поручні з кам'яної огорожі
		for (int x = R - 3; x <= R - 2; x++)
			for (int z = R - 5 - k; z <= R - 4 - k; z++) {
				b.set(x, 1, z, s(Blocks.POLISHED_ANDESITE));
				b.set(x, 2, z, AIR);
			}
		b.set(R - 1, 1, R - 5 - k, Builder.stairs(s(Blocks.POLISHED_ANDESITE_STAIRS), WEST, false));
		for (int[] w : new int[][] {{R - 3, R - 5 - k}, {R - 2, R - 5 - k}, {R - 3, R - 4 - k}})
			b.set(w[0], 2, w[1], s(Blocks.STONE_BRICK_WALL));
		// кам'яні лави між стежками, ковані ліхтарі
		for (int dz = 2; dz <= 4; dz++)
			for (int sgn = -1; sgn <= 1; sgn += 2) {
				b.set(R - 4 - k, 1, R + sgn * dz, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.STONE_BENCH), WEST));
				b.set(R + 4, 1, R + sgn * dz, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.STONE_BENCH), EAST));
			}
		for (int sx : new int[] {-3, 3})
			for (int sz : new int[] {-6 - k, 6 + k}) {
				b.set(R + sx, 1, R + sz, s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_BASE));
				b.set(R + sx, 2, R + sz, s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_POST));
				b.set(R + sx, 3, R + sz, s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_POST));
				b.set(R + sx, 4, R + sz, s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.LAMP_HEAD));
			}
	}

	static void square(Builder b, Culture c, int R, boolean city, boolean big, Consumer<BlockPos> boardPlaced) {
		Palette p = c.palette();
		city &= c != Culture.TATAR && R >= 9; // кримське місто лишає чешме
		if (!city) {
			VillageDetails.square(b,c,R);
		}
		if (city) {
			citySquare(b, c, R, big);
			int bz = R - 4 - (R >= 12 ? 2 : 0);
			b.set(R, 1, bz, Builder.facing(s(SettlementContent.noticeBoard), NORTH));
			if (b.inChunk(R, 1, bz))
				boardPlaced.accept(b.world(R, 1, bz));
			
			return;
		}
		// криниця
		if (c == Culture.TATAR) {
			// чешме: стіна з краном і кам'яна чаша
			b.fill(R - 1, 1, R + 1, R + 1, 3, R + 1, s(Blocks.CUT_SANDSTONE));
			b.set(R, 2, R + 1, s(Blocks.CHISELED_SANDSTONE));
			b.set(R, 4, R + 1, Builder.slab(s(Blocks.SMOOTH_SANDSTONE_SLAB), false));
			b.fill(R - 2, 0, R - 1, R + 2, 0, R, s(Blocks.SANDSTONE));
			b.fill(R - 2, 1, R - 1, R + 2, 1, R - 1, s(Blocks.SANDSTONE_WALL));
			b.set(R - 2, 1, R, s(Blocks.SANDSTONE_WALL));
			b.set(R + 2, 1, R, s(Blocks.SANDSTONE_WALL));
			b.fill(R - 1, 1, R, R + 1, 1, R, s(Blocks.WATER));
		} else {
			b.set(R, -3, R, s(Blocks.COBBLESTONE));
			b.fill(R, -2, R, R, 0, R, s(Blocks.WATER));
			b.set(R, 1, R, AIR);
			boolean wood = c.ukrainian;
			for (int dx = -1; dx <= 1; dx++)
				for (int dz = -1; dz <= 1; dz++)
					if (dx != 0 || dz != 0)
						b.set(R + dx, 1, R + dz, wood ? Builder.axis(p.log, dx == 0 ? Direction.Axis.X : dz == 0 ? Direction.Axis.Z : Direction.Axis.Y) : s(Blocks.COBBLESTONE));
			if (wood) {
				// журавель: стовп із рухомою жердиною (гойдається — рендерер блок-сутності)
				b.set(R + 3, 1, R, Builder.facing(s(DecorBlocks.ZHURAVEL), WEST));
			} else {
				b.set(R - 1, 2, R, p.fence);
				b.set(R - 1, 3, R, p.fence);
				b.set(R + 1, 2, R, p.fence);
				b.set(R + 1, 3, R, p.fence);
				for (int x = R - 2; x <= R + 2; x++) {
					b.set(x, 4, R - 1, Builder.stairs(p.planksStairs, SOUTH, false));
					b.set(x, 4, R + 1, Builder.stairs(p.planksStairs, NORTH, false));
					b.set(x, 4, R, p.planks);
					b.set(x, 5, R, Builder.slab(p.planksSlab, false));
				}
			}
		}
		// дошка оголошень
		b.set(R, 1, R - 4, Builder.facing(s(SettlementContent.noticeBoard), NORTH));
		if (b.inChunk(R, 1, R - 4))
			boardPlaced.accept(b.world(R, 1, R - 4));
		if (R >= 9) {
			b.set(R - 5, 1, R + 5, Builder.facing(s(DecorBlocks.LAVA), SOUTH));
			b.set(R - 6, 1, R + 5, Builder.stairs(p.planksStairs, SOUTH, false));
			for (int sx : new int[] {-3, 3})
				for (int sz : new int[] {-6, 6}) {
					b.set(R + sx, 1, R + sz, p.fence);
					b.set(R + sx, 2, R + sz, s(Blocks.LANTERN));
				}
			
			// ятки по кутах майдану (ТЗ II.10: повернуто)
			for (int i = 0; i < 4; i++)
				stall(b, c, R, i);
			// кілька кущиків і квітів на толоці
			for (int[] f : new int[][] {{-7, 3}, {7, -3}, {3, -8}, {-3, 8}, {-8, -4}, {8, 4}})
				if (b.get(R + f[0], 0, R + f[1]).is(Blocks.GRASS_BLOCK))
					b.set(R + f[0], 1, R + f[1], (f[0] + f[1]) % 3 == 0 ? s(Blocks.POPPY) : s(Blocks.CORNFLOWER));
			return;
		}
		for (int sx : new int[] {-4, 4})
			for (int sz : new int[] {-4, 4}) {
				b.set(R + sx, 1, R + sz, s(Blocks.SPRUCE_FENCE));
				b.set(R + sx, 2, R + sz, s(Blocks.LANTERN));
			}
	}

	/** Чи сягає крона дерева зі стовбуром у (x,z) над ділянку (листя на 4–8 блоків угору в бік ділянки). */
	private static boolean overhangs(Builder b, int x, int z, int gg, int pw, int pd) {
		int sx = x < 0 ? 1 : x >= pw ? -1 : 0, sz = z < 0 ? 1 : z >= pd ? -1 : 0;
		for (int k = 1; k <= 6; k++) {
			int cx = x + sx * k, cz = z + sz * k;
			if (cx < 0 || cx >= pw || cz < 0 || cz >= pd)
				continue;
			if (!b.inChunk(cx, 0, cz))
				return false;
			for (int y = gg + 3; y <= gg + 12; y++)
				if (b.get(cx, y, cz).is(net.minecraft.tags.BlockTags.LEAVES))
					return true;
		}
		return false;
	}
}
