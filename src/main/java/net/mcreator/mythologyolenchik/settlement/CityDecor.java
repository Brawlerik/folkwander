package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.CityDecorBlocks;

/**
 * Вуличний декор міста в мурах — те, що робить вулицю жилою: ліхтарі на кованих стовпах біля рогів ділянок, квіти у
 * скриньках під вікнами горішніх поверхів, вазони обабіч входу громадських будівель, тумби біля брам, крам перед
 * майстернями. Ставиться після будівлі (фаза 1 ділянки), лише в порожнє повітря на тротуарі й на стіні.
 * Рамка — ділянка: z = 0 — лінія тротуару, z = -1 — тротуар, фасад — з (hx, hz).
 */
final class CityDecor {
	private CityDecor() {
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private static final Block[] FLOWERS = {Blocks.POTTED_RED_TULIP, Blocks.POTTED_POPPY, Blocks.POTTED_CORNFLOWER, Blocks.POTTED_AZURE_BLUET, Blocks.POTTED_OXEYE_DAISY,
			Blocks.POTTED_WHITE_TULIP, Blocks.POTTED_ALLIUM, Blocks.POTTED_ORANGE_TULIP, Blocks.POTTED_PINK_TULIP};

	static void apply(Builder b, Culture c, BuildingType t, int w, int d, int h, int pw, int pd, BlockPos origin) {
		if (t == BuildingType.PARK || t == BuildingType.CEMETERY || t == BuildingType.SQUARE || t == BuildingType.MILL || t == BuildingType.BARN)
			return;
		int hx = Buildings.hx(t, d, pd), hz = Buildings.hz(t, d, pd);
		int n = Buildings.noise(origin.getX(), origin.getZ(), 4021) & 0x7fffffff;
		if (n % 5 == 0)
			lampPost(b, n);
		if (n % 5 < 3) // три доми з п'яти — з квітами на вікнах
			flowerBoxes(b, pw, n);
		// гірлянди тепер ставить мур після домів (SettlementPieces.Wall.bunting) — тут нічого не доплітаємо
		int dx = door(b, hx, hx + w - 1, hz);
		if (dx < 0)
			return;
		doorway(b, dx, hz);
		boolean market = t == BuildingType.SHOP || t == BuildingType.INN || t == BuildingType.TAVERN || t == BuildingType.TRADING_HOUSE;
		if (market || n % 4 == 0)
			awnings(b, hx, hx + w - 1, hz, n);
		int cls = h >>> CityHouses.CLS_SHIFT & 3;
		CityShops.Kind kind = t == BuildingType.SHOP ? CityShops.of(h, origin) : null;
		boolean food = kind != null && (kind.name().equals("GREENGROCER") || kind.name().equals("BAKERY") || kind.name().equals("BUTCHER") || kind.name().equals("FISH"));
		if (food && n / 3 % 3 != 0 || t == BuildingType.TOWNHOUSE && cls <= 1 && n / 3 % 3 == 0)
			stall(b, hx, hx + w - 1, dx, hz, n);
		guide(b, t, hx, hx + w - 1, dx, hz, d, n, t == BuildingType.SHOP ? CityShops.of(h, origin) : null);
		if (t == BuildingType.SHOP)
			wares(b, CityShops.of(h, origin), hx, hx + w - 1, dx, hz);
		else if (!CityHouses.row(t)) {
			pots(b, dx, hz, n);
			benches(b, hx, hx + w - 1, dx, hz);
		}
	}

	/**
	 * Дрібний декор за довідником (на 10 домів: 6–7 з оздобою фасаду, 3–4 з вивіскою чи крамом, 2–3 з бочками й ящиками,
	 * 1–2 з лавою, один — з чимось рідкісним), без симетрії й без «вазон під кожним вікном». Порожні місця: голий кут —
	 * одна річ; довга глуха стіна — ґрати, ринва, афіша, ніша, ліхтар чи ящик; біля дверей — табличка, дашок, ліхтар.
	 */
	private static void guide(Builder b, BuildingType t, int x0, int x1, int dx, int hz, int d, int n, CityShops.Kind shop) {
		int z = hz - 1;
		boolean trade = shop != null || t == BuildingType.TAVERN || t == BuildingType.INN || t == BuildingType.SMITHY || t == BuildingType.TRADING_HOUSE
				|| t == BuildingType.WAREHOUSE;
		int r1 = n % 20, r2 = n / 20 % 20, r3 = n / 400 % 20, r4 = n / 8000 % 10;
		// постійний дрібний декор фасаду
		if (r1 < 13) {
			grilles(b, x0, x1, hz, n);
			if (n / 3 % 2 == 0)
				drainpipe(b, n / 5 % 2 == 0 ? x0 : x1, hz);
			if (n / 13 % 3 == 0 && free(b, dx, 3, z) && solid(b, dx, 3, hz))
				b.set(dx, 3, z, Builder.facing(s(CityDecorBlocks.DOOR_CANOPY), Direction.NORTH));
		}
		// вивіска ремесла на кронштейні й крам ремесла
		if (trade || r2 < 7) {
			Block sign = signOf(t, shop);
			if (sign != null)
				for (int x : new int[] {dx - 2, dx + 2, dx - 1, dx + 1})
					if (x >= x0 && x <= x1 && free(b, x, 4, z) && free(b, x, 3, z) && solid(b, x, 4, hz)) {
						b.set(x, 4, z, Builder.facing(s(sign), Direction.NORTH));
						break;
					}
			Block ware = shop == null ? null : switch (shop) {
				case BAKERY -> CityDecorBlocks.BREAD_TRAY;
				case APOTHECARY -> CityDecorBlocks.APOTHECARY_JARS;
				default -> null;
			};
			if (ware != null)
				ground(b, x0, x1, dx, z, s(ware));
		}
		// бочки, ящики, мішки — біля крамниць, шинків, складів, і зрідка біля жител
		if (trade ? r3 < 12 : r3 < 4) {
			BlockState[] stuff = {Builder.facing(s(Blocks.BARREL), Direction.UP), CityDecorBlocks.crate(n / 3), s(CityDecorBlocks.SACK), s(Blocks.BARREL)};
			int x = (n / 17 % 2 == 0) ? x0 : x1;
			int step = x == x0 ? 1 : -1;
			for (int i = 0; i < 1 + n / 19 % 3; i++)
				if (Math.abs(x + i * step - dx) > 1)
					put(b, x + i * step, 1, z, hz, stuff[(n / 23 + i) % stuff.length]);
		}
		// лава чи ослінчик під стіною
		if (r2 >= 17) {
			int x = dx + (n / 29 % 2 == 0 ? 3 : -3);
			if (x > x0 && x < x1)
				put(b, x, 1, z, hz, r2 == 19 ? CityDecorBlocks.STOOL : CityDecorBlocks.STONE_BENCH);
		}
		// рідкісне (а біля шинку й заїжджого двору — завжди коновʼязь)
		if (r4 == 0 || t == BuildingType.INN || t == BuildingType.TAVERN) {
			// коновʼязь — лише біля шинку й заїжджого двору (деінде це був «невідомий стовп»); афішна тумба — не на тротуар
			int k = t == BuildingType.INN || t == BuildingType.TAVERN ? 0 : 1 + n / 31 % 3;
			int x = dx + (n / 37 % 2 == 0 ? 4 : -4);
			if (x <= x0 || x >= x1)
				x = dx + (n / 37 % 2 == 0 ? -4 : 4);
			if (x > x0 && x < x1)
				switch (k) {
					case 0 -> put(b, x, 1, z, hz, CityDecorBlocks.HITCHING_POST);
					case 1 -> put(b, x, 2, z, hz, CityDecorBlocks.WALL_NICHE);
					case 2 -> put(b, x, 1, z, hz, CityDecorBlocks.WALL_FOUNTAIN);
					case 3 -> put(b, x, 1, z, hz, CityDecorBlocks.BIRD_CAGE);
					default -> put(b, x, 2, z, hz, CityDecorBlocks.POSTERS[Math.floorMod(n / 41, CityDecorBlocks.POSTERS.length)]);
				}
		}
		blankWalls(b, x0, x1, hz, n);
		sideWalls(b, x0, x1, hz, d, n);
	}

	/** Вивіска ремесла (знак, який упізнають і неписьменні) або null. */
	private static Block signOf(BuildingType t, CityShops.Kind shop) {
		int i = -1;
		if (t == BuildingType.TAVERN || t == BuildingType.INN)
			i = 2;
		else if (t == BuildingType.SMITHY)
			i = 7;
		else if (shop != null)
			i = switch (shop) {
				case BAKERY -> 0;
				case SHOEMAKER, SADDLERY -> 1;
				case APOTHECARY -> 3;
				case TAILOR, CLOTH -> 4;
				case POTTERY, GENERAL, GREENGROCER, COOPERY -> 5;
				case BOOKSHOP -> 6;
				case ARMORY, JEWELER, CARPENTRY -> 7;
				default -> -1;
			};
		return i < 0 ? null : CityDecorBlocks.SIGNS[i];
	}

	/** Ставить декор у клітинку перед стіною (стіна — у hz), якщо там порожньо, стіна ціла, а під ним — опора. */
	private static void put(Builder b, int x, int y, int z, int hz, Block blk) {
		put(b, x, y, z, hz, Builder.facing(s(blk), Direction.NORTH));
	}

	private static void put(Builder b, int x, int y, int z, int hz, BlockState st) {
		if (free(b, x, y, z) && solid(b, x, y, hz) && (y > 1 || solid(b, x, 0, z)) && b.inChunk(x, 1, hz) && !(b.get(x, 1, hz).getBlock() instanceof DoorBlock))
			b.set(x, y, z, st);
	}

	/** Крам ремесла на тротуарі обабіч дверей (лоток, слоїки, сувої, чоботи). */
	private static void ground(Builder b, int x0, int x1, int dx, int z, BlockState st) {
		for (int x : new int[] {dx + 1, dx - 1, dx + 2, dx - 2})
			if (x >= x0 && x <= x1 && free(b, x, 1, z) && solid(b, x, 0, z) && b.inChunk(x, 1, z + 1) && !(b.get(x, 1, z + 1).getBlock() instanceof DoorBlock)) {
				b.set(x, 1, z, Builder.facing(st, Direction.NORTH));
				return;
			}
	}

	/** Ґрати на вікнах партеру — у половини домів, лише на частині вікон (не скрізь однаково). */
	private static void grilles(Builder b, int x0, int x1, int hz, int n) {
		if (n / 41 % 2 != 0)
			return;
		for (int x = x0; x <= x1; x++)
			for (int y = 1; y <= 2; y++) {
				BlockState g = b.inChunk(x, y, hz) ? b.get(x, y, hz) : Buildings.AIR;
				if ((g.is(Blocks.GLASS_PANE) || g.is(Blocks.GLASS)) && free(b, x, y, hz - 1) && (x + n) % 3 != 0)
					b.set(x, y, hz - 1, Builder.facing(s(CityDecorBlocks.WINDOW_GRILLE), Direction.NORTH));
			}
	}

	/** Ринва від даху до тротуару на краю фасаду; внизу — коліно на тротуар. */
	private static void drainpipe(Builder b, int x, int hz) {
		int z = hz - 1, top = 1;
		while (top < 20 && free(b, x, top + 1, z)) {
			BlockState wall = b.get(x, top + 1, hz);
			if (wall.getBlock() instanceof net.minecraft.world.level.block.DoorBlock || wall.is(Blocks.GLASS)
					|| wall.is(net.minecraft.tags.BlockTags.IMPERMEABLE) || wall.getBlock() instanceof net.minecraft.world.level.block.IronBarsBlock)
				return;
			if (!solid(b, x, top + 1, hz))
				break;
			top++;
		}
		if (top < 4 || !free(b, x, 1, z) || !solid(b, x, 1, hz) || !solid(b, x, 0, z))
			return;
		b.set(x, 1, z, Builder.facing(s(CityDecorBlocks.DRAINPIPE_SHOE), Direction.NORTH));
		for (int y = 2; y <= top; y++)
			b.set(x, y, z, Builder.facing(s(CityDecorBlocks.DRAINPIPE), Direction.NORTH));
	}

	/** Довга глуха стіна (3+ блоки без вікон і дверей): на середину — одна з речей, щоб стіна не була порожня. */
	private static void blankWalls(Builder b, int x0, int x1, int hz, int n) {
		int run = 0;
		for (int x = x0; x <= x1 + 1; x++) {
			boolean blank = x <= x1 && solid(b, x, 1, hz) && solid(b, x, 2, hz) && solid(b, x, 3, hz) && free(b, x, 2, hz - 1) && free(b, x, 1, hz - 1);
			if (blank) {
				run++;
				continue;
			}
			if (run >= 3)
				dress(b, x - 1 - run / 2, hz - 1, hz, n + x * 7);
			run = 0;
		}
	}

	/** Відкриті бічні стіни (торець ряду на перехресті): афіші, ліхтар, ніша — по одній речі на кілька блоків. */
	private static void sideWalls(Builder b, int x0, int x1, int hz, int d, int n) {
		for (int side = 0; side < 2; side++) {
			int wx = side == 0 ? x0 : x1, cx = side == 0 ? x0 - 1 : x1 + 1;
			Direction f = side == 0 ? Direction.WEST : Direction.EAST;
			for (int z = hz + 1; z < hz + d - 1; z += 3) {
				if (!b.inChunk(cx, 2, z) || !b.get(cx, 2, z).isAir() || !b.get(cx, 1, z).isAir() || !solid(b, wx, 2, z) || !solid(b, cx, 0, z))
					continue;
				int h = n + z * 13 + side;
				BlockState st = switch (Math.floorMod(h, 9)) {
					case 0, 1, 2 -> Builder.facing(s(CityDecorBlocks.POSTERS[Math.floorMod(h / 9, CityDecorBlocks.POSTERS.length)]), f);
					case 3 -> net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(f);
					case 4 -> Builder.facing(s(CityDecorBlocks.WALL_NICHE), f);
					default -> null;
				};
				if (st != null)
					b.set(cx, 2, z, st);
			}
		}
	}

	/** Одна річ на глуху стіну фасаду (у клітинці z перед стіною hz). */
	private static void dress(Builder b, int x, int z, int hz, int h) {
		Direction f = Direction.NORTH;
		switch (Math.floorMod(h, 8)) {
			case 0, 1 -> b.set(x, 2, z, Builder.facing(s(CityDecorBlocks.POSTERS[Math.floorMod(h / 8, CityDecorBlocks.POSTERS.length)]), f));
			case 2 -> b.set(x, 2, z, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(f));
			case 3 -> b.set(x, 2, z, Builder.facing(s(CityDecorBlocks.WALL_NICHE), f));
			case 4 -> drainpipe(b, x, hz);
			case 5 -> {
				if (solid(b, x, 0, z))
					b.set(x, 1, z, CityDecorBlocks.crate(h / 8));
			}
			case 6 -> { }
			default -> {
				if (solid(b, x, 0, z))
					b.set(x, 1, z, Builder.facing(s(CityDecorBlocks.STONE_BENCH), f));
			}
		}
	}

	private static boolean free(Builder b, int x, int y, int z) {
		return b.inChunk(x, y, z) && b.get(x, y, z).isAir();
	}

	private static boolean solid(Builder b, int x, int y, int z) {
		return b.inChunk(x, y, z) && b.get(x, y, z).isSolidRender(b.level, b.world(x, y, z));
	}

	/** Ліхтар на кованому стовпі на розі ділянки, біля стіни (кожна третя ділянка — вздовж вулиці крок 15–20 блоків). */
	private static void lampPost(Builder b, int n) {
		if (n / 7 % 3 != 0)
			return;
		int x = 0, z = -1;
		if (!solid(b, x, 0, z))
			return;
		for (int y = 1; y <= 4; y++)
			if (!free(b, x, y, z))
				return;
		b.set(x, 1, z, Builder.facing(s(CityDecorBlocks.LAMP_BASE), Direction.NORTH));
		b.set(x, 2, z, Builder.facing(s(CityDecorBlocks.LAMP_POST), Direction.NORTH));
		b.set(x, 3, z, Builder.facing(s(CityDecorBlocks.LAMP_POST), Direction.NORTH));
		b.set(x, 4, z, Builder.facing(s(CityDecorBlocks.LAMP_HEAD), Direction.NORTH));
	}

	/**
	 * Квіти у скриньках під вікнами горішніх поверхів: на підвіконні — вазон, під ним — дощечка-полиця. Лише там, де перед
	 * вікном порожньо (не балкон, не еркер), і лише нижнє скло вікна.
	 */
	private static void flowerBoxes(Builder b, int pw, int n) {
		Block f1 = FLOWERS[n % FLOWERS.length], f2 = FLOWERS[n / 11 % FLOWERS.length];
		BlockState shelf = s(Blocks.SPRUCE_TRAPDOOR).setValue(BlockStateProperties.HALF, Half.TOP);
		for (int x = 0; x < pw; x++)
			for (int y = 5; y <= 14; y++)
				for (int z = 0; z <= 3; z++) {
					if (!b.inChunk(x, y, z) || !b.get(x, y, z).is(Blocks.GLASS_PANE))
						continue;
					if (b.get(x, y - 1, z).is(Blocks.GLASS_PANE) || !solid(b, x, y - 1, z))
						break;
					if (free(b, x, y, z - 1) && free(b, x, y - 1, z - 1) && free(b, x, y - 2, z - 1)) {
						b.set(x, y - 1, z - 1, s((x + y) % 2 == 0 ? f1 : f2));
						b.set(x, y - 2, z - 1, shelf);
					}
					break;
				}
	}

	/**
	 * Гірлянда через вулицю (її ставить вулиця, CityHouses.build розчищає тротуар) — доплести до самого фасаду й прив'язати
	 * до стіни: якщо на її висоті у фасаді вікно — ця клітинка стає стіною (гак у мурі, а не мотузка до шибки); якщо дому
	 * тут нема (прохід між домами, дім нижчий) — кінець гірлянди не висить у повітрі, а знімається.
	 */
	private static void buntingEnds(Builder b, int pw, int x0, int x1, int hz) {
		for (int x = 0; x < pw; x++)
			for (int y = 5; y <= 14; y++) {
				if (!b.inChunk(x, y, -2) || !b.get(x, y, -2).is(CityDecorBlocks.BUNTING))
					continue;
				BlockState st = b.get(x, y, -2);
				BlockState face = x >= x0 && x <= x1 && b.inChunk(x, y, hz) ? b.get(x, y, hz) : Buildings.AIR;
				BlockState wall = null;
				for (int dx : new int[] {-1, 1, -2, 2})
					if (wall == null && b.inChunk(x + dx, y, hz) && x + dx >= x0 && x + dx <= x1) {
						BlockState w = b.get(x + dx, y, hz);
						if (w.isSolidRender(b.level, b.world(x + dx, y, hz)) && w.isCollisionShapeFullBlock(b.level, b.world(x + dx, y, hz)))
							wall = w;
					}
				boolean pane = face.is(Blocks.GLASS_PANE) || face.is(Blocks.GLASS) || face.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock
						|| face.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock || face.is(Blocks.IRON_BARS);
				boolean anchored = face.isSolidRender(b.level, b.world(x, y, hz)) && !pane;
				if (!anchored && pane && wall != null) {
					b.set(x, y, hz, wall);
					anchored = true;
				}
				if (!anchored) {
					for (int z = -1; z >= -16; z--) // уся гірлянда до протилежного фасаду (вулиця до 15)
						if (b.inChunk(x, y, z) && b.get(x, y, z).is(CityDecorBlocks.BUNTING))
							b.set(x, y, z, Buildings.AIR);
					continue;
				}
				for (int z = -1; z < hz; z++)
					if (free(b, x, y, z))
						b.set(x, y, z, st);
			}
	}

	/**
	 * Смугасті маркізи над вітринами й вікнами партеру (у сусідів — різні барви): полотно ярмарку схилом від стіни, суцільною
	 * смугою над кожним рядом вікон (на клітинку ширше з боків), верхнім краєм упритул до стіни — не висить у повітрі й не
	 * плоска планка. Смуги чергуються: барва — біла.
	 */
	private static void awnings(Builder b, int x0, int x1, int hz, int n) {
		DyeColor[] cols = {DyeColor.RED, DyeColor.GREEN, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.BROWN, DyeColor.CYAN, DyeColor.PURPLE};
		DyeColor dye = cols[n / 5 % cols.length];
		boolean[] want = new boolean[x1 - x0 + 1];
		for (int x = x0; x <= x1; x++) {
			boolean glass = false;
			for (int y = 1; y <= 3; y++) {
				BlockState g = b.inChunk(x, y, hz) ? b.get(x, y, hz) : Buildings.AIR;
				glass |= g.is(Blocks.GLASS_PANE) || g.is(Blocks.GLASS) || g.is(Blocks.IRON_BARS) || g.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock;
			}
			if (glass)
				for (int k = Math.max(x0, x - 1); k <= Math.min(x1, x + 1); k++)
					want[k - x0] = true;
		}
		for (int x = x0; x <= x1; x++) {
			if (!want[x - x0] || !b.inChunk(x, 3, hz - 1))
				continue;
			// полотно лише під суцільною стіною (верхній край кріпиться до неї) і над вільним тротуаром
			if (!solid(b, x, 4, hz) || !free(b, x, 3, hz - 1) || !free(b, x, 2, hz - 1))
				continue;
			// не над дверима (поріг і перемичка) — там маркіза перекрила б вхід: двері мають бути видно
			BlockState d = b.get(x, 1, hz);
			if (d.getBlock() instanceof DoorBlock)
				continue;
			b.set(x, 3, hz - 1, cloth(Math.floorMod(x, 2) == 0 ? dye : DyeColor.WHITE, FairCanvasBlock.SLOPE));
		}
	}

	/**
	 * Ятка під стіною дому, як на ринкових вулицях: смугасте полотно з ярмарку схилом від стіни на дві жердини, під ним
	 * прилавок із ящиків зі справжньою городиною (їх можна відкрити), біля стіни — ще ящики, бочка чи мішок на бочці.
	 * Займає дві клітинки тротуару від фасаду, решта лишається проходом.
	 */
	private static void stall(Builder b, int x0, int x1, int dx, int hz, int n) {
		int dir = n % 2 == 0 ? 1 : -1, len = 4;
		int a = dx + dir * 2, e = dx + dir * (1 + len);
		int lo = Math.min(a, e), hi = Math.max(a, e);
		if (lo <= x0 || hi >= x1)
			return;
		for (int x = lo; x <= hi; x++) {
			if (!solid(b, x, 1, hz) || !solid(b, x, 4, hz))
				return;
			for (int z = hz - 3; z < hz; z++) {
				if (!solid(b, x, 0, z))
					return;
				for (int y = 1; y <= 4; y++)
					if (!free(b, x, y, z))
						return;
			}
		}
		DyeColor[] cols = {DyeColor.RED, DyeColor.GREEN, DyeColor.BLUE, DyeColor.YELLOW, DyeColor.ORANGE, DyeColor.BROWN};
		DyeColor dye = cols[n / 13 % cols.length];
		BlockState post = s(Blocks.SPRUCE_FENCE);
		for (int x = lo; x <= hi; x++) {
			DyeColor c = (x - lo) % 2 == 1 ? DyeColor.WHITE : dye;
			boolean end = x == lo || x == hi;
			// полотно: нижній край над жердинами, вище — під стіну
			b.set(x, 3, hz - 2, cloth(c, end ? FairCanvasBlock.POST_CAP : FairCanvasBlock.SLOPE));
			b.set(x, 4, hz - 1, cloth(c, FairCanvasBlock.SLOPE));
			if (end) {
				b.set(x, 1, hz - 2, post);
				b.set(x, 2, hz - 2, post);
			} else
				b.set(x, 1, hz - 2, Builder.facing(CityDecorBlocks.crate(n / 11 + x), Direction.NORTH));
			int k = Math.floorMod(n / 5 + x * 7, 5);
			if (k == 0)
				b.set(x, 1, hz - 1, Builder.facing(s(Blocks.BARREL), Direction.UP));
			else if (k == 1 && !end) {
				b.set(x, 1, hz - 1, Builder.facing(s(Blocks.BARREL), Direction.UP));
				b.set(x, 2, hz - 1, s(CityDecorBlocks.SACK));
			} else
				b.set(x, 1, hz - 1, Builder.facing(CityDecorBlocks.crate(n / 3 + x), Direction.NORTH));
		}
	}

	/** Смуга ярмаркового полотна, схилом угору до стіни (у кадрі дому стіна — на півдні). */
	private static BlockState cloth(DyeColor c, int form) {
		return SettlementContent.fairCanvas.defaultBlockState().setValue(FairCanvasBlock.COLOR, c).setValue(FairCanvasBlock.FORM, form).setValue(FairCanvasBlock.FACING,
				Direction.SOUTH);
	}

	/**
	 * Вхід: перед дверима нічого не стоїть (ліхтар вулиці чи рогу ділянки, що опинився навпроти дверей, — прибрати цілим
	 * стовпом), під дверима — поріг, обабіч і над ними — одвірки й перемичка з матеріалу стіни, а не вікно чи порожнеча.
	 */
	private static void doorway(Builder b, int dx, int hz) {
		int dz = hz;
		while (dz <= hz + 2 && !(b.inChunk(dx, 1, dz) && b.get(dx, 1, dz).getBlock() instanceof DoorBlock))
			dz++;
		if (dz > hz + 2)
			return;
		for (int x = dx - 1; x <= dx + 1; x++)
			for (int z = dz - 5; z < dz; z++)
				if (b.inChunk(x, 1, z) && b.get(x, 1, z).is(CityDecorBlocks.LAMP_BASE))
					for (int y = 1; y <= 4; y++)
						if (b.inChunk(x, y, z) && (b.get(x, y, z).is(CityDecorBlocks.LAMP_BASE) || b.get(x, y, z).is(CityDecorBlocks.LAMP_POST)
								|| b.get(x, y, z).is(CityDecorBlocks.LAMP_HEAD)))
							b.set(x, y, z, Buildings.AIR);
		// матеріал стіни — з сусідньої глухої клітинки фасаду
		BlockState wall = null;
		for (int x : new int[] {dx - 2, dx + 2, dx - 3, dx + 3})
			if (wall == null && solid(b, x, 1, dz) && b.get(x, 1, dz).isCollisionShapeFullBlock(b.level, b.world(x, 1, dz)) && !(b.get(x, 1, dz).getBlock() instanceof net.minecraft.world.level.block.EntityBlock))
				wall = b.get(x, 1, dz);
		if (wall == null)
			wall = s(Blocks.STONE_BRICKS);
		BlockState jamb = s(Blocks.STRIPPED_SPRUCE_LOG);
		int top = b.inChunk(dx, 2, dz) && b.get(dx, 2, dz).getBlock() instanceof DoorBlock ? 3 : 2;
		for (int x : new int[] {dx - 1, dx + 1})
			for (int y = 1; y < top; y++)
				if (b.inChunk(x, y, dz) && !(b.get(x, y, dz).getBlock() instanceof DoorBlock) && !solid(b, x, y, dz))
					b.set(x, y, dz, jamb);
		for (int x = dx - 1; x <= dx + 1; x++)
			if (b.inChunk(x, top, dz) && !solid(b, x, top, dz) && !(b.get(x, top, dz).getBlock() instanceof DoorBlock))
				b.set(x, top, dz, x == dx ? wall : jamb);
		if (b.inChunk(dx, 0, dz) && !solid(b, dx, 0, dz))
			b.set(dx, 0, dz, s(Blocks.POLISHED_ANDESITE));
	}

	/** Перші двері фасаду (лінія hz чи трохи глибше, якщо партер відступає) — x, або -1. */
	private static int door(Builder b, int x0, int x1, int hz) {
		for (int z = hz; z <= hz + 2; z++)
			for (int x = x0; x <= x1; x++)
				if (b.inChunk(x, 1, z) && b.get(x, 1, z).getBlock() instanceof DoorBlock)
					return x;
		return -1;
	}

	/** Вазони з кущиками обабіч входу громадської будівлі. */
	private static void pots(Builder b, int dx, int hz, int n) {
		BlockState pot = s(n % 2 == 0 ? Blocks.POTTED_AZALEA : Blocks.POTTED_FLOWERING_AZALEA);
		for (int x : new int[] {dx - 1, dx + 1}) {
			int z = hz - 1;
			if (free(b, x, 1, z) && solid(b, x, 0, z) && solid(b, x, 1, hz))
				b.set(x, 1, z, pot);
		}
	}

	/** Кам'яні лави під фасадом громадської будівлі — по одній обабіч входу, за вазонами (сидять лицем до вулиці). */
	private static void benches(Builder b, int x0, int x1, int dx, int hz) {
		for (int x : new int[] {dx - 3, dx + 3})
			if (x > x0 && x < x1 && free(b, x, 1, hz - 1) && solid(b, x, 0, hz - 1) && solid(b, x, 1, hz)
					&& !(b.get(x, 1, hz).getBlock() instanceof DoorBlock))
				b.set(x, 1, hz - 1, Builder.facing(s(CityDecorBlocks.STONE_BENCH), Direction.NORTH));
	}

	/** Відбійні тумби обабіч брам у дворі громадської будівлі (бічні смуги з аркою, див. CityYards.side). */
	private static void bollards(Builder b, int bx0, int bx1, int pw, int hz) {
		for (int[] span : new int[][] {{0, bx0 - 1}, {bx1 + 1, pw - 1}}) {
			if (span[1] - span[0] + 1 < 5)
				continue;
			for (int x : new int[] {span[0] + 1, span[1] - 1})
				if (free(b, x, 1, hz - 1) && solid(b, x, 0, hz - 1))
					b.set(x, 1, hz - 1, Builder.facing(s(CityDecorBlocks.KERB), Direction.NORTH)); // відбійні тумби прибрано (ТЗ VI.2)
		}
	}

	/** Крам перед майстернею на тротуарі — обабіч дверей, щоб ремесло було видно без вивіски. */
	private static void wares(Builder b, CityShops.Kind k, int x0, int x1, int dx, int hz) {
		BlockState[] w = switch (k) {
			case GREENGROCER -> new BlockState[] {CityDecorBlocks.crate(0), CityDecorBlocks.crate(3)};
			case COOPERY, FISH -> new BlockState[] {s(Blocks.BARREL), s(Blocks.BARREL)};
			case POTTERY -> new BlockState[] {net.mcreator.mythologyolenchik.decor.Retired.jug(), net.mcreator.mythologyolenchik.decor.Retired.makitra()};
			case CARPENTRY -> new BlockState[] {Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.X), s(Blocks.SPRUCE_PLANKS)};
			case GENERAL -> new BlockState[] {s(Blocks.BARREL), s(Blocks.COMPOSTER)};
			case SADDLERY -> new BlockState[] {Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y), s(Blocks.BARREL)};
			default -> null;
		};
		if (w == null)
			return;
		int i = 0;
		for (int x : new int[] {dx - 2, dx + 2}) {
			int z = hz - 1;
			if (x > x0 && x < x1 && free(b, x, 1, z) && solid(b, x, 0, z) && !(b.get(x, 1, hz).getBlock() instanceof DoorBlock))
				b.set(x, 1, z, w[i]);
			i++;
		}
	}

	/** Символ ремесла над вивіскою крамниці: те, що впізнають і неписьменні. */
	static Item symbol(CityShops.Kind k) {
		return switch (k) {
			case BAKERY -> Items.BREAD;
			case APOTHECARY -> Items.BREWING_STAND;
			case GENERAL -> Items.LANTERN;
			case BUTCHER -> Items.BEEF;
			case TAILOR -> Items.SHEARS;
			case POTTERY -> Items.DECORATED_POT;
			case CARPENTRY -> Items.IRON_AXE;
			case BOOKSHOP -> Items.BOOK;
			case FISH -> Items.COD;
			case GREENGROCER -> Items.CARROT;
			case CLOTH -> Items.WHITE_WOOL;
			case SHOEMAKER -> Items.LEATHER_BOOTS;
			case ARMORY -> Items.IRON_SWORD;
			case JEWELER -> Items.GOLD_INGOT;
			case COOPERY -> Items.BARREL;
			case SADDLERY -> Items.SADDLE;
		};
	}

	/** Символ громадської будівлі за її назвою на вивісці (або AIR). */
	static Item symbol(String title) {
		return switch (title) {
			case "Пошта" -> Items.GOAT_HORN;
			case "Заїжджий двір" -> Items.LEATHER_HORSE_ARMOR;
			case "Шпиталь" -> Items.GLISTERING_MELON_SLICE;
			case "Книгозбірня" -> Items.WRITABLE_BOOK;
			case "Торговий дім" -> Items.GOLD_INGOT;
			case "Дім ігор" -> Items.PAPER;
			case "Судова палата" -> Items.IRON_BARS;
			case "Вертеп" -> Items.NETHER_STAR;
			case "Шинок" -> DecorBlocks.MEDOVUKHA;
			default -> {
				for (CityShops.Kind k : CityShops.Kind.values())
					if (k.title.equals(title))
						yield symbol(k);
				yield Items.AIR;
			}
		};
	}
}
