package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.util.RandomSource;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;
import net.mcreator.mythologyolenchik.decor.MillMechanisms;

import java.util.ArrayList;
import java.util.List;

import static net.minecraft.core.Direction.*;

/**
 * Міська забудова «стіна до стіни» в дусі старого Львова: кам'яниці різних типів, які розрізняються не кольором, а
 * будовою — кількістю й висотою поверхів, дахом (щипець на вулицю, стрімкий, ступінчастий, волютовий, двосхилий уздовж
 * вулиці, низький, вальмовий, мансарда, аттик), партером (портал, вітрина, підсіння-аркада, проїзна брама, майстерня),
 * обрамленням вікон (без нього, тиньк, цегла, камінь, барокове ліплення) і заможністю. На головній вулиці — купецькі
 * кам'яниці й палаци, на бічних — вузькі міщанські, ремісничі й старі перебудовані доми.
 * <p>
 * Код дому (h ділянки): біти 0–4 — вид крамниці (0 — житло), 5–22 — як високо сусіди закривають лівий бік, правий бік і
 * тил (по 6 біт; 0 — відкрито на вулицю), 23–24 — клас вулиці. Видимі бічні й задні стіни мають вікна, пояси й кути, як
 * фасад; спільна з вищим сусідом стіна — глуха.
 * <p>
 * Локальна рамка: x 0..w-1 уздовж вулиці, z = 0 — фасад, z = d-1 — задня стіна; z = -1 — тротуар (над ним лише те, що
 * виступає, вище голови перехожих). Поверх k: підлога на y = fh·k. Сходи — марші по fh сходинок: з парних поверхів
 * уздовж правої стіни (x = w-2), з непарних — уздовж лівої (x = 1).
 */
public final class CityHouses {
	private CityHouses() {
	}

	/** Найбільша висота поверху. */
	public static final int FH = 5;
	/** Вище за це над підлогою жоден міський дім не сягає. */
	public static final int MAX_TOP = 44;
	static final int EXPO_SHIFT = 5, CLS_SHIFT = 23;

	public static final int NARROW = 0, MERCHANT = 1, STEPPED = 2, PITCHED = 3, ARCADE = 4, GATEWAY = 5, CRAFT = 6, PALACE = 7, OLD = 8, VOLUTE = 9, BALCONY = 10;
	public static final String[] TYPE = {"Вузька міщанська кам'яниця", "Купецька кам'яниця", "Кам'яниця зі ступінчастим щипцем", "Проста кам'яниця під двосхилим дахом",
			"Кам'яниця з підсінням", "Кам'яниця з проїзною брамою", "Ремісничий дім з майстернею", "Палац з пілястрами", "Перебудована стара кам'яниця",
			"Кам'яниця з волютовим щипцем", "Кам'яниця з балкончиками"};

	static final int R_FRONT = 0, R_STEEP = 1, R_SIDE = 2, R_LOW = 3, R_HIP = 4, R_MANSARD = 5, R_ATTIC = 6, R_STEPPED = 7, R_VOLUTE = 8, R_PEDIMENT = 9;
	static final int F_NONE = 0, F_STUCCO = 1, F_BRICK = 2, F_STONE = 3, F_BAROQUE = 4;
	static final int G_DOOR = 0, G_SHOP = 1, G_ARCADE = 2, G_GATE = 3, G_WORKSHOP = 4;

	static boolean row(BuildingType t) {
		return t == BuildingType.TOWNHOUSE || t == BuildingType.SHOP;
	}

	static int hash(BlockPos o, int salt) {
		return Buildings.noise(o.getX(), o.getZ(), salt);
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	// ------------------------------------------------------------------ будова дому

	/**
	 * Будова дому: тип, поверхи, висота поверху, дах, обрамлення, заможність (0 — бідний, 2 — багатий), двері, партер,
	 * front — на скільки партер відступає від фасаду (підсіння), gateX — де проїзна брама.
	 */
	record Geo(int type, int floors, int fh, int roof, int frame, int tier, int door, int ground, int front, int gateX, int cls, int kind) {
		int eave() {
			return fh * floors;
		}

		/** Звідки починається марш з поверху k. */
		int flightZ(int k) {
			return k == 0 ? Math.max(2, front + 1) : 2;
		}
	}

	private static boolean craftKind(CityShops.Kind k) {
		return k == CityShops.Kind.POTTERY || k == CityShops.Kind.CARPENTRY || k == CityShops.Kind.COOPERY || k == CityShops.Kind.SHOEMAKER || k == CityShops.Kind.SADDLERY
				|| k == CityShops.Kind.ARMORY;
	}

	private static boolean fits(int t, int w, boolean shop, boolean craft) {
		return switch (t) {
			case NARROW -> w <= 8;
			case MERCHANT -> w >= 10;
			case PALACE -> w >= 11;
			case ARCADE, BALCONY -> w >= 8;
			case GATEWAY -> w >= 9 && !shop;
			case VOLUTE -> w >= 7;
			case STEPPED, OLD -> w >= 6;
			case CRAFT -> w >= 6 && (!shop || craft);
			default -> true;
		};
	}

	private static int pick(BlockPos o, int w, int cls, boolean shop, boolean craft) {
		if (craft && w >= 6 && (cls >= 1 || hash(o, 43) % 2 == 0))
			return CRAFT;
		int[] pool = switch (cls) {
			case 0 -> new int[] {MERCHANT, PALACE, ARCADE, VOLUTE, BALCONY, GATEWAY, STEPPED, ARCADE, MERCHANT, VOLUTE, BALCONY};
			case 1 -> new int[] {STEPPED, VOLUTE, BALCONY, GATEWAY, OLD, PITCHED, NARROW, STEPPED, OLD, BALCONY, CRAFT, PITCHED};
			default -> new int[] {NARROW, PITCHED, OLD, STEPPED, NARROW, PITCHED, CRAFT, OLD};
		};
		for (int i = 0; i < 16; i++) {
			int t = pool[hash(o, 47 + i) % pool.length];
			if (fits(t, w, shop, craft))
				return t;
		}
		return w <= 8 ? NARROW : PITCHED;
	}

	static Geo geo(BlockPos o, int w, int h) {
		int kind = h & 31, cls = h >>> CLS_SHIFT & 3;
		CityShops.Kind[] ks = CityShops.Kind.values();
		boolean shop = kind >= 1 && kind <= ks.length;
		boolean craft = shop && craftKind(ks[kind - 1]);
		if (!shop)
			kind = 0;
		int t = pick(o, w, cls, shop, craft);
		int H = hash(o, 61), H2 = hash(o, 62);
		int F, fh, roof, frame, tier;
		switch (t) {
			case NARROW -> {
				F = H % 3 == 0 ? 3 : 2;
				fh = H2 % 2 == 0 ? 4 : 5;
				roof = switch (H2 % 5) {
					case 0, 1 -> R_STEEP;
					case 2 -> R_STEPPED;
					default -> R_FRONT;
				};
				frame = new int[] {F_BRICK, F_STUCCO, F_NONE, F_STONE}[(H >> 3) % 4];
				tier = cls <= 1 ? 1 : 0;
			}
			case MERCHANT -> {
				F = w >= 11 && H % 3 != 0 ? 4 : 3;
				fh = 5;
				roof = new int[] {R_ATTIC, R_HIP, R_PEDIMENT}[H2 % 3];
				frame = H % 2 == 0 ? F_BAROQUE : F_STONE;
				tier = 2;
			}
			case STEPPED -> {
				F = 3;
				fh = H2 % 2 == 0 ? 4 : 5;
				roof = R_STEPPED;
				frame = H % 3 == 0 ? F_STONE : F_BRICK;
				tier = 1;
			}
			case PITCHED -> {
				F = H % 2 == 0 ? 3 : 2;
				fh = 4;
				roof = new int[] {R_LOW, R_SIDE, R_HIP}[H2 % 3];
				frame = new int[] {F_NONE, F_STUCCO, F_BRICK}[(H >> 3) % 3];
				tier = cls == 0 ? 1 : 0;
			}
			case ARCADE -> {
				F = 3;
				fh = 5;
				roof = H2 % 2 == 0 ? R_HIP : R_SIDE;
				frame = H % 2 == 0 ? F_STONE : F_BAROQUE;
				tier = cls == 0 ? 2 : 1;
			}
			case GATEWAY -> {
				F = 3;
				fh = 5;
				roof = new int[] {R_MANSARD, R_SIDE, R_FRONT}[H2 % 3];
				frame = H % 2 == 0 ? F_STONE : F_STUCCO;
				tier = 1;
			}
			case CRAFT -> {
				F = H % 3 == 0 ? 3 : 2;
				fh = 4;
				roof = H2 % 2 == 0 ? R_STEEP : R_FRONT;
				frame = H % 2 == 0 ? F_NONE : F_BRICK;
				tier = 0;
			}
			case PALACE -> {
				F = cls == 0 && H % 2 == 0 ? 4 : 3;
				fh = 5;
				roof = H2 % 2 == 0 ? R_MANSARD : R_ATTIC;
				frame = F_BAROQUE;
				tier = 2;
			}
			case OLD -> {
				F = 3;
				fh = 4;
				roof = H2 % 2 == 0 ? R_STEEP : R_SIDE;
				frame = F_STONE;
				tier = 1;
			}
			case VOLUTE -> {
				F = 3;
				fh = 5;
				roof = R_VOLUTE;
				frame = H % 3 == 0 ? F_STUCCO : F_BAROQUE;
				tier = cls == 0 ? 2 : 1;
			}
			default -> { // BALCONY
				F = 3;
				fh = 5;
				roof = H2 % 2 == 0 ? R_MANSARD : R_HIP;
				frame = H % 2 == 0 ? F_BAROQUE : F_STUCCO;
				tier = 1;
			}
		}
		// середній і заможний дім без жодного обрамлення виглядав як бідний: йому — принаймні тиньковані лиштви й одвірки
		if (tier >= 1 && frame == F_NONE)
			frame = F_STUCCO;
		// цегла на кольоровому тиньку строката: на тиньку цегляне обрамлення лише зрідка й на світлій стіні, інакше — камінь
		if (frame == F_BRICK && !brickWall(t, o) && !(whitish(o) && hash(o, 78) % 2 == 0))
			frame = F_STONE;
		int ground = t == ARCADE ? G_ARCADE : t == CRAFT ? G_WORKSHOP : shop ? G_SHOP : t == GATEWAY ? G_GATE : G_DOOR;
		int front = ground == G_ARCADE ? 2 : 0, gateX = ground == G_GATE ? 1 : -1;
		int door = switch (t) {
			case NARROW -> (H >> 5) % 2 == 0 ? 1 : w - 2; // вхід збоку
			case OLD -> w >= 7 ? w / 2 + ((H >> 5) % 2 == 0 ? -1 : 1) : w / 2;
			case GATEWAY -> (gateX + 3 + w - 2) / 2;
			default -> w / 2;
		};
		if (ground == G_SHOP || ground == G_WORKSHOP)
			door = Math.max(2, Math.min(w - 3, door)); // крамниці — двері між прилавком і вітринами
		return new Geo(t, F, fh, roof, frame, tier, door, ground, front, gateX, cls, kind);
	}

	static Geo geo(SettlementData.Building b) {
		return geo(b.origin(), b.w(), b.h());
	}

	/** Висота стін над підлогою (до карниза). */
	static int eave(BlockPos o, int w, int h) {
		return geo(o, w, h).eave();
	}

	/** Як високо дім закриває стіну сусіда своїм краєм (стіна й дах біля межі ділянки). */
	static int cover(BlockPos o, int w, int h) {
		Geo g = geo(o, w, h);
		int rise = switch (g.roof) {
			case R_STEEP -> 2;
			case R_SIDE, R_ATTIC -> (SettlementStructure.ROW_D - 1) / 2 + 2;
			case R_LOW -> 3;
			case R_MANSARD -> 7;
			default -> 1;
		};
		return g.eave() + rise;
	}

	/** Найвища точка дому над підлогою (для меж ділянки). */
	static int top(BlockPos o, int w, int h) {
		return Math.min(MAX_TOP, eave(o, w, h) + w + 8);
	}

	static int doorX(BlockPos o, int w, int h) {
		return geo(o, w, h).door;
	}

	static int doorX(SettlementData.Building b) {
		return geo(b).door;
	}

	/** На скільки партер відступає від фасаду (у домах з підсінням — 2). */
	static int front(SettlementData.Building b) {
		return geo(b).front;
	}

	public static String typeName(SettlementData.Building b) {
		return TYPE[geo(b).type];
	}

	public static int typeOf(SettlementData.Building b) {
		return geo(b).type;
	}

	/** Скільки блоків між фасадами вулиці, на яку дивиться дім. */
	public static int streetGap(SettlementData.Building b) {
		return new int[] {13, 11, 9, 7}[b.h() >>> CLS_SHIFT & 3];
	}

	public static int frontOf(SettlementData.Building b) {
		return geo(b).front;
	}

	public static int floorHeight(SettlementData.Building b) {
		return geo(b).fh;
	}

	public static int eaveHeight(SettlementData.Building b) {
		return geo(b).eave();
	}

	// ------------------------------------------------------------------ матеріали

	/** Тиньк: вохра, крем, біль, рожевий, блакитний, зелений; найлюбіші — частіше. */
	private static final Block[] STUCCO = {Blocks.YELLOW_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.WHITE_TERRACOTTA, Blocks.CALCITE, Blocks.PINK_TERRACOTTA,
			Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.SMOOTH_RED_SANDSTONE, Blocks.WHITE_TERRACOTTA, Blocks.SMOOTH_SANDSTONE, Blocks.LIME_TERRACOTTA,
			Blocks.PINK_TERRACOTTA, Blocks.LIGHT_GRAY_TERRACOTTA};
	private static final Block[] FLOWERS = {Blocks.POTTED_RED_TULIP, Blocks.POTTED_FLOWERING_AZALEA, Blocks.POTTED_PINK_TULIP, Blocks.POTTED_POPPY,
			Blocks.POTTED_ORANGE_TULIP, Blocks.POTTED_AZURE_BLUET, Blocks.POTTED_CORNFLOWER};

	/** Набір матеріалів і прикрас одного дому. */
	static final class M {
		BlockState wall, gable, frame, frameStairs, frameSlab, keystone, trim, trimStairs, trimSlab, pillar, plinth, rust1, rust2, baluster, quoin, stone;
		BlockState roofStairs, roofSlab, roofFull, floor, door, pane, shutter, flower, chimney;
		/** Карниз: 0 профільований, 1 подвійний, 2 з модульйонами, 3 цегляний зубчик, 4 дах звисає над вулицею. */
		int cornice;
		boolean brickWall, shutters, flowers, pilasters, quoins, bands, bars, balcony, erker, triangles, deep, aged, rusticated, firewall;
	}

	private static boolean brickWall(int t, BlockPos o) {
		return (t == NARROW || t == CRAFT) && hash(o, 71) % 3 == 0 || t == STEPPED && hash(o, 71) % 3 != 2;
	}

	/** Чи тиньк світлий (на ньому цегляне обрамлення не строкате). */
	private static boolean whitish(BlockPos o) {
		Block st = STUCCO[hash(o, 3) % STUCCO.length];
		return st == Blocks.CALCITE || st == Blocks.WHITE_TERRACOTTA || st == Blocks.SMOOTH_SANDSTONE || st == Blocks.LIGHT_GRAY_TERRACOTTA;
	}

	static M materials(Geo g, BlockPos o, Culture c) {
		M m = new M();
		int t = g.type;
		m.brickWall = brickWall(t, o);
		Block st = STUCCO[hash(o, 3) % STUCCO.length];
		m.wall = m.brickWall ? s(Blocks.BRICKS) : s(st);
		m.gable = m.wall;
		boolean whitish = whitish(o);
		// барокове ліплення: білий камінь у багатих, пісковик у решти
		boolean sandTrim = g.tier < 2 && hash(o, 4) % 2 == 0 || st == Blocks.CALCITE;
		if (sandTrim) {
			m.trim = s(st == Blocks.SMOOTH_SANDSTONE ? Blocks.CUT_SANDSTONE : Blocks.SMOOTH_SANDSTONE);
			m.trimStairs = s(Blocks.SMOOTH_SANDSTONE_STAIRS);
			m.trimSlab = s(Blocks.SMOOTH_SANDSTONE_SLAB);
			m.keystone = s(Blocks.SMOOTH_SANDSTONE); // не різьблений: на ньому морда кріпера
			m.pillar = s(Blocks.CUT_SANDSTONE);
			m.baluster = s(Blocks.SANDSTONE_WALL);
		} else {
			m.trim = s(Blocks.SMOOTH_QUARTZ);
			m.trimStairs = s(Blocks.SMOOTH_QUARTZ_STAIRS);
			m.trimSlab = s(Blocks.SMOOTH_QUARTZ_SLAB);
			m.keystone = s(Blocks.CHISELED_QUARTZ_BLOCK);
			m.pillar = s(Blocks.QUARTZ_PILLAR);
			m.baluster = s(Blocks.DIORITE_WALL);
		}
		// камінь для обрамлення, кутів і старих стін
		switch (hash(o, 72) % 3) {
			case 0 -> {
				m.stone = s(Blocks.STONE_BRICKS);
				m.frameStairs = s(Blocks.STONE_BRICK_STAIRS);
				m.frameSlab = s(Blocks.STONE_BRICK_SLAB);
			}
			case 1 -> {
				m.stone = s(Blocks.POLISHED_ANDESITE);
				m.frameStairs = s(Blocks.POLISHED_ANDESITE_STAIRS);
				m.frameSlab = s(Blocks.POLISHED_ANDESITE_SLAB);
			}
			default -> {
				m.stone = s(Blocks.CUT_SANDSTONE);
				m.frameStairs = s(Blocks.SMOOTH_SANDSTONE_STAIRS);
				m.frameSlab = s(Blocks.CUT_SANDSTONE_SLAB);
			}
		}
		if (m.brickWall && m.stone.is(Blocks.CUT_SANDSTONE) && hash(o, 73) % 2 == 0) {
			m.stone = s(Blocks.STONE_BRICKS);
			m.frameStairs = s(Blocks.STONE_BRICK_STAIRS);
			m.frameSlab = s(Blocks.STONE_BRICK_SLAB);
		}
		switch (g.frame) {
			case F_BRICK -> {
				if (m.brickWall) { // цегляна стіна — обрамлення з каменю
					m.frame = m.stone;
				} else {
					m.frame = s(Blocks.BRICKS);
					m.frameStairs = s(Blocks.BRICK_STAIRS);
					m.frameSlab = s(Blocks.BRICK_SLAB);
				}
				m.keystone = m.frame;
			}
			case F_STONE -> {
				m.frame = m.stone;
				m.keystone = m.stone.is(Blocks.STONE_BRICKS) ? s(Blocks.CHISELED_STONE_BRICKS) : m.stone.is(Blocks.CUT_SANDSTONE) ? s(Blocks.SMOOTH_SANDSTONE) : s(Blocks.STONE_BRICKS);
			}
			case F_STUCCO -> {
				// тонка тинькова рамка іншого кольору
				m.frame = m.brickWall ? s(Blocks.CALCITE) : whitish ? s(st == Blocks.SMOOTH_SANDSTONE ? Blocks.WHITE_TERRACOTTA : Blocks.SMOOTH_SANDSTONE) : s(Blocks.CALCITE);
				m.frameStairs = m.trimStairs;
				m.frameSlab = m.trimSlab;
				m.keystone = m.frame;
			}
			case F_BAROQUE -> {
				m.frame = m.trim;
				m.frameStairs = m.trimStairs;
				m.frameSlab = m.trimSlab;
			}
			default -> {
				m.frame = m.wall;
				m.keystone = m.wall;
			}
		}
		// кути: камінь, цегла чи ліплення — обрис дому
		m.quoins = g.frame == F_NONE ? hash(o, 15) % 5 < 2 : hash(o, 15) % 3 != 0;
		m.quoin = g.frame == F_NONE ? s(Blocks.POLISHED_ANDESITE) : g.frame == F_STUCCO ? m.frame : g.frame == F_BAROQUE ? m.trim : m.frame;
		if (m.brickWall && m.quoin.is(Blocks.BRICKS))
			m.quoin = m.stone;
		// цоколь: темніший унизу
		m.plinth = switch (g.tier) {
			case 2 -> s(hash(o, 74) % 2 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
			case 1 -> s(hash(o, 74) % 2 == 0 ? Blocks.STONE_BRICKS : Blocks.ANDESITE);
			default -> s(hash(o, 74) % 2 == 0 ? Blocks.COBBLESTONE : Blocks.MOSSY_COBBLESTONE);
		};
		m.rusticated = g.tier >= 1 && g.fh == 5 && (t == MERCHANT || t == PALACE || t == ARCADE || t == VOLUTE || t == BALCONY || t == GATEWAY) && hash(o, 6) % 4 != 0;
		switch (hash(o, 6) % 3) {
			case 0 -> {
				m.rust1 = s(Blocks.SMOOTH_STONE);
				m.rust2 = s(Blocks.POLISHED_ANDESITE);
			}
			case 1 -> {
				m.rust1 = s(Blocks.CUT_SANDSTONE);
				m.rust2 = s(Blocks.SMOOTH_SANDSTONE);
			}
			default -> {
				m.rust1 = s(Blocks.STONE_BRICKS);
				m.rust2 = s(Blocks.POLISHED_ANDESITE);
			}
		}
		if (st == Blocks.SMOOTH_SANDSTONE && m.rust1.is(Blocks.CUT_SANDSTONE)) {
			m.rust1 = s(Blocks.SMOOTH_STONE);
			m.rust2 = s(Blocks.POLISHED_ANDESITE);
		}
		m.pane = s(Blocks.GLASS_PANE);
		m.floor = s(g.tier == 2 ? Blocks.DARK_OAK_PLANKS : g.tier == 1 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS);
		int wood = hash(o, 5) % 3;
		m.door = s(g.tier == 2 ? Blocks.DARK_OAK_DOOR : wood == 0 ? Blocks.SPRUCE_DOOR : wood == 1 ? Blocks.DARK_OAK_DOOR : Blocks.OAK_DOOR);
		m.shutter = s(hash(o, 8) % 3 == 0 ? Blocks.DARK_OAK_TRAPDOOR : hash(o, 8) % 3 == 1 ? Blocks.SPRUCE_TRAPDOOR : Blocks.WARPED_TRAPDOOR);
		m.flower = s(FLOWERS[hash(o, 10) % FLOWERS.length]);
		// дах: черепиця найчастіше; мідь — лише в багатих, ґонт — у бідних
		int rf = hash(o, 9) % 10;
		Block[] roof;
		if (g.tier == 2 && (rf < 3 || g.roof == R_MANSARD && rf < 6))
			roof = new Block[] {Blocks.OXIDIZED_CUT_COPPER_STAIRS, Blocks.OXIDIZED_CUT_COPPER_SLAB, Blocks.OXIDIZED_CUT_COPPER};
		else if (rf < 2 || g.roof == R_MANSARD && rf < 5 || t == OLD && rf < 5)
			roof = new Block[] {Blocks.DEEPSLATE_TILE_STAIRS, Blocks.DEEPSLATE_TILE_SLAB, Blocks.DEEPSLATE_TILES};
		else if (g.tier == 0 && rf >= 7)
			roof = new Block[] {Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB, Blocks.SPRUCE_PLANKS};
		else if (g.tier < 2 && rf == 6)
			roof = new Block[] {Blocks.BRICK_STAIRS, Blocks.BRICK_SLAB, Blocks.BRICKS};
		else
			roof = new Block[] {DecorBlocks.CLAY_TILES_STAIRS, DecorBlocks.CLAY_TILES_SLAB, DecorBlocks.CLAY_TILES};
		m.roofStairs = s(roof[0]);
		m.roofSlab = s(roof[1]);
		m.roofFull = s(roof[2]);
		m.chimney = s(g.tier == 2 && hash(o, 75) % 2 == 0 ? Blocks.STONE_BRICKS : Blocks.BRICKS);
		m.cornice = switch (g.tier) {
			case 2 -> hash(o, 76) % 3;
			case 1 -> g.frame == F_BRICK ? 3 : hash(o, 76) % 2 == 0 ? 0 : 3;
			default -> hash(o, 76) % 3 == 0 ? 3 : 4;
		};
		if (m.cornice == 4 && !(g.roof == R_SIDE || g.roof == R_LOW || g.roof == R_HIP || g.roof == R_FRONT || g.roof == R_STEEP))
			m.cornice = 3;
		m.bands = g.frame == F_BAROQUE || g.frame == F_STONE ? hash(o, 16) % 2 == 0 : hash(o, 16) % 4 == 0;
		// ковані решітки на вікнах партеру: там, де є що красти (золотар, аптека, зброяр), у заможних — часто, у бідних — зрідка
		CityShops.Kind[] ks = CityShops.Kind.values();
		CityShops.Kind sk = g.kind >= 1 && g.kind <= ks.length ? ks[g.kind - 1] : null;
		m.bars = sk == CityShops.Kind.JEWELER || sk == CityShops.Kind.APOTHECARY || sk == CityShops.Kind.ARMORY
				|| (g.tier == 2 ? hash(o, 18) % 2 == 0 : g.tier == 1 ? hash(o, 18) % 3 == 0 : hash(o, 18) % 6 == 0);
		m.deep = g.frame != F_BAROQUE && hash(o, 77) % 2 == 0 || t == OLD;
		// віконниці: у бідних — майже скрізь, у середніх — у кожного третього, у заможних — ні (там сандрики й лиштви)
		m.shutters = !m.deep && (g.tier == 0 ? hash(o, 12) % 3 != 0 : g.tier == 1 && hash(o, 12) % 3 == 0);
		if (m.shutters && g.tier == 0) // бідним — простіші, нефарбовані
			m.shutter = s(hash(o, 8) % 2 == 0 ? Blocks.SPRUCE_TRAPDOOR : Blocks.OAK_TRAPDOOR);
		m.flowers = !m.shutters && g.tier == 1 && hash(o, 13) % 4 == 0;
		m.pilasters = t == PALACE || t == MERCHANT && hash(o, 14) % 2 == 0;
		m.balcony = t == PALACE || t == MERCHANT && hash(o, 20) % 3 == 0 || t == VOLUTE && hash(o, 20) % 3 == 0;
		m.erker = !m.balcony && (t == MERCHANT || t == VOLUTE) && g.floors >= 3 && hash(o, 22) % 3 == 0;
		m.triangles = hash(o, 21) % 2 == 0;
		m.aged = g.tier < 2 && hash(o, 23) % 3 != 0 || t == OLD;
		m.firewall = g.frame != F_NONE && hash(o, 24) % 2 == 0;
		if (c == Culture.TATAR) { // кримське місто: ракушняк
			m.wall = m.gable = s(Blocks.SMOOTH_SANDSTONE);
			m.trim = s(Blocks.CUT_SANDSTONE);
			m.trimStairs = s(Blocks.SANDSTONE_STAIRS);
			m.trimSlab = s(Blocks.CUT_SANDSTONE_SLAB);
			m.keystone = s(Blocks.SMOOTH_SANDSTONE); // не різьблений: на ньому морда кріпера
			m.pillar = s(Blocks.CUT_SANDSTONE);
			m.rust1 = s(Blocks.CUT_SANDSTONE);
			m.rust2 = s(Blocks.SANDSTONE);
			if (g.frame != F_NONE) {
				m.frame = m.quoin = s(Blocks.CUT_SANDSTONE);
				m.frameStairs = s(Blocks.SANDSTONE_STAIRS);
				m.frameSlab = s(Blocks.CUT_SANDSTONE_SLAB);
			}
		}
		return m;
	}

	/** Осі вікон фасаду: {початок, ширина}, симетрично відносно середини, по краях — простінки. */
	static int[][] bays(int w) {
		return switch (w) {
			case 5 -> new int[][] {{2, 1}};
			case 6 -> new int[][] {{2, 2}};
			case 7 -> new int[][] {{2, 1}, {4, 1}};
			case 8 -> new int[][] {{2, 1}, {5, 1}};
			case 9 -> new int[][] {{2, 1}, {4, 1}, {6, 1}};
			case 10 -> new int[][] {{2, 1}, {4, 2}, {7, 1}};
			case 11 -> new int[][] {{2, 1}, {5, 1}, {8, 1}};
			case 12 -> new int[][] {{2, 1}, {5, 2}, {9, 1}};
			case 13 -> new int[][] {{2, 1}, {5, 1}, {7, 1}, {10, 1}};
			case 14 -> new int[][] {{2, 1}, {5, 1}, {8, 1}, {11, 1}};
			default -> {
				if (w < 5)
					yield new int[][] {{w / 2, 1}};
				int n = (w - 1) / 3, x0 = (w - (3 * n - 2)) / 2;
				int[][] r = new int[n][];
				for (int i = 0; i < n; i++)
					r[i] = new int[] {x0 + 3 * i, 1};
				yield r;
			}
		};
	}

	/** Вікна поверху k: у перебудованому домі надбудова має свою, зсунуту сітку вікон. */
	private static int[][] bays(Geo g, int w, int k) {
		int[][] b = bays(w);
		if (g.type == OLD && k >= 2) {
			int[][] r = new int[b.length][];
			for (int i = 0; i < b.length; i++)
				r[i] = new int[] {b[i][0] + b[i][1] <= w - 3 ? b[i][0] + 1 : b[i][0], b[i][1]};
			return r;
		}
		return b;
	}

	/** Головна (середня) вісь фасаду. */
	private static int centerBay(int[][] bays, int w) {
		int best = 0;
		double c = (w - 1) / 2.0, bd = 1e9;
		for (int i = 0; i < bays.length; i++) {
			double m = bays[i][0] + (bays[i][1] - 1) / 2.0, dd = Math.abs(m - c);
			if (dd < bd) {
				bd = dd;
				best = i;
			}
		}
		return best;
	}

	private static boolean isWin(int[][] bays, int u) {
		for (int[] b : bays)
			if (u >= b[0] && u < b[0] + b[1])
				return true;
		return false;
	}

	/** Рядки вікон поверху k (від підлоги поверху). */
	private static int[] rows(Geo g, int k) {
		if (g.fh == 4)
			return new int[] {1, 2};
		return k == 1 && g.tier >= 1 ? new int[] {1, 3} : new int[] {2, 3};
	}

	/** Чим мурований фасад у точці (x, y). */
	private static BlockState facadeAt(M m, Geo g, int x, int y, int w) {
		int fh = g.fh, E = g.eave();
		if (y == 1)
			return m.plinth;
		if (g.type == OLD && y <= 2 * fh)
			return old(x, y);
		if (y < fh)
			return m.rusticated ? y % 2 == 0 ? m.rust1 : m.rust2 : m.wall;
		if (m.quoins && (x == 0 || x == w - 1 || (x == 1 || x == w - 2) && (y / 2) % 2 == 0))
			return m.quoin;
		if (y == fh && (g.tier >= 1 || m.rusticated) || y == E && g.tier >= 1)
			return g.frame == F_NONE ? m.wall : m.frame;
		if (m.bands && y % fh == 0)
			return g.frame == F_NONE ? m.stone : m.frame;
		return m.wall;
	}

	/** Стара кладка: тесаний камінь, тріснутий і порослий мохом. */
	private static BlockState old(int x, int y) {
		int n = Buildings.noise(x * 7 + y, y * 3 - x, 29) % 10;
		return s(n < 6 ? Blocks.STONE_BRICKS : n < 8 ? Blocks.CRACKED_STONE_BRICKS : Blocks.MOSSY_STONE_BRICKS);
	}

	// ------------------------------------------------------------------ стіна з вікнами

	/** Стіна дому: u — уздовж стіни, y — висота, depth — 0 сама стіна, -1 назовні, 1 усередині. */
	static final class Face {
		final int kind, w, d; // 0 фасад, 1 лівий бік, 2 правий бік, 3 тил

		Face(int kind, int w, int d) {
			this.kind = kind;
			this.w = w;
			this.d = d;
		}

		int len() {
			return kind == 1 || kind == 2 ? d : w;
		}

		int[] at(int u, int y, int depth) {
			return switch (kind) {
				case 0 -> new int[] {u, y, depth};
				case 1 -> new int[] {depth, y, u};
				case 2 -> new int[] {w - 1 - depth, y, u};
				default -> new int[] {u, y, d - 1 - depth};
			};
		}

		void put(Builder b, int u, int y, int depth, BlockState s) {
			int[] p = at(u, y, depth);
			b.set(p[0], p[1], p[2], s);
		}

		BlockState get(Builder b, int u, int y) {
			int[] p = at(u, y, 0);
			return b.get(p[0], p[1], p[2]);
		}

		void shutter(Builder b, int u, int y, BlockState s) {
			int[] p = at(u, y, -1);
			b.shutter(p[0], p[1], p[2], s, toWall());
		}

		/** Куди дивиться сходинка, щоб її повна частина лягла на стіну. */
		Direction toWall() {
			return switch (kind) {
				case 0 -> SOUTH;
				case 1 -> EAST;
				case 2 -> WEST;
				default -> NORTH;
			};
		}

		Direction plusU() {
			return kind == 1 || kind == 2 ? SOUTH : EAST;
		}
	}

	/**
	 * Вікна поверху k на стіні f — лише вище за from (нижче стіну закриває сусід); project — чи можна ставити те, що
	 * виступає (підвіконня, сандрики, віконниці): лише над вулицею.
	 */
	private static void windows(Builder b, M m, Geo g, Face f, int[][] bays, int k, int from, boolean project, int cb) {
		int y0 = g.fh * k;
		int[] rw = rows(g, k);
		int ys = y0 + rw[0], ye = y0 + rw[1], len = f.len();
		if (ys <= from)
			return;
		boolean noble = k == 1 && g.tier >= 1 && g.fh == 5, last = k == g.floors - 1;
		Direction tw = f.toWall(), pu = f.plusU(), mu = pu.getOpposite();
		for (int i = 0; i < bays.length; i++) {
			int bx = bays[i][0], bw = bays[i][1];
			// у перебудованому домі одне вікно колись заклали цеглою
			boolean bricked = g.type == OLD && k == 1 && f.kind == 0 && bays.length >= 2 && i == bays.length - 1;
			for (int u = bx; u < bx + bw; u++)
				for (int y = ys; y <= ye; y++) {
					if (bricked)
						f.put(b, u, y, 0, s(Blocks.BRICKS));
					else // шибка в площині стіни: «глибоке» вікно в глибині стіни затирало внутрішнє планування — лишалися діри
						f.put(b, u, y, 0, m.pane);
				}
			boolean jl = bx - 1 >= 1 && !isWin(bays, bx - 1), jr = bx + bw <= len - 2 && !isWin(bays, bx + bw);
			switch (g.frame) {
				case F_STUCCO, F_STONE, F_BRICK -> {
					for (int y = ys; y <= ye; y++) {
						if (jl)
							f.put(b, bx - 1, y, 0, m.frame);
						if (jr)
							f.put(b, bx + bw, y, 0, m.frame);
					}
					for (int u = jl ? bx - 1 : bx; u <= (jr ? bx + bw : bx + bw - 1); u++)
						f.put(b, u, ye + 1, 0, m.frame); // надвіконня
					for (int u = bx; u < bx + bw; u++)
						f.put(b, u, ys - 1, 0, m.frame); // підвіконня
					if (g.frame == F_STONE || g.frame == F_BRICK && bw == 1)
						f.put(b, bx + (bw - 1) / 2, ye + 1, 0, m.keystone);
					if (project && g.frame != F_STUCCO)
						for (int u = bx; u < bx + bw; u++)
							f.put(b, u, ys - 1, -1, Builder.stairs(m.frameStairs, tw, true));
				}
				case F_BAROQUE -> {
					for (int u = bx; u < bx + bw; u++)
						f.put(b, u, ye + 1, 0, m.trim);
					if (!project)
						break;
					if (noble) {
						// сандрик: трикутний фронтончик або прямий карнизик (головна вісь — завжди фронтончик)
						if ((m.triangles || i == cb) && f.kind == 0) {
							f.put(b, bx - 1, ye + 1, -1, Builder.stairs(m.trimStairs, pu, false));
							f.put(b, bx + bw, ye + 1, -1, Builder.stairs(m.trimStairs, mu, false));
							for (int u = bx; u < bx + bw; u++)
								f.put(b, u, ye + 1, -1, m.keystone);
							if (bw == 1)
								f.put(b, bx, ye + 2, -1, Builder.slab(m.trimSlab, false));
							else {
								f.put(b, bx, ye + 2, -1, Builder.stairs(m.trimStairs, pu, false));
								f.put(b, bx + 1, ye + 2, -1, Builder.stairs(m.trimStairs, mu, false));
							}
						} else
							for (int u = bx - 1; u <= bx + bw; u++)
								f.put(b, u, ye + 1, -1, Builder.stairs(m.trimStairs, tw, true));
					} else {
						for (int u = bx; u < bx + bw; u++)
							f.put(b, u, ys - 1, -1, Builder.stairs(m.trimStairs, tw, true)); // підвіконня
						if (!last)
							for (int u = bx; u < bx + bw; u++)
								f.put(b, u, ye + 1, -1, Builder.slab(m.trimSlab, false)); // прямий сандрик-полиця
					}
				}
				default -> {
					if (project && !m.shutters && f.kind == 0)
						for (int u = bx; u < bx + bw; u++)
							f.put(b, u, ys - 1, -1, Builder.slab(m.frameSlab == null ? s(Blocks.STONE_SLAB) : m.frameSlab, true));
				}
			}
			if (bricked || !project)
				continue;
			if (m.shutters && !(noble && m.balcony && i == cb))
				for (int y = ys; y <= ye; y++) {
					if (bx - 1 >= 1)
						f.shutter(b, bx - 1, y, m.shutter);
					if (bx + bw <= len - 2)
						f.shutter(b, bx + bw, y, m.shutter);
				}
			if (m.flowers && f.kind == 0 && !(noble && m.balcony))
				for (int u = bx; u < bx + bw; u++)
					f.put(b, u, ys, -1, m.flower);
		}
	}

	/** Старість: тиньк подекуди обсипався до цегли (латки 2–3 блоки). */
	private static void age(Builder b, M m, Face f, int y0, int y1, int salt, BlockPos o) {
		if (!m.aged || m.brickWall || y1 <= y0 + 2)
			return;
		int len = f.len(), n = 1 + hash(o, salt) % 2;
		for (int p = 0; p < n; p++) {
			int cu = 1 + hash(o, salt + 1 + p) % Math.max(1, len - 2), cy = y0 + 1 + hash(o, salt + 5 + p) % Math.max(1, y1 - y0 - 2);
			int du = 1 + hash(o, salt + 9 + p) % 2;
			for (int u = cu - du; u <= cu + du; u++)
				for (int y = cy; y <= cy + 1; y++)
					if (u >= 0 && u < len && (Math.abs(u - cu) < du || y == cy) && f.get(b, u, y).is(m.wall.getBlock()))
						f.put(b, u, y, 0, s(Blocks.BRICKS));
		}
	}

	// ------------------------------------------------------------------ побудова

	static void build(Builder b, Culture c, BuildingType t, int w, int d, int h, int pw, int pd, RandomSource r) {
		BlockPos o = b.world(0, 0, 0);
		Geo g = geo(o, w, h);
		M m = materials(g, o, c);
		boolean shop = t == BuildingType.SHOP;
		CityShops.Kind kind = shop ? CityShops.of(h, o) : null;
		int F = g.floors, fh = g.fh, E = g.eave(), dx = g.door, clear = Math.min(MAX_TOP, E + w + 8);
		int[] cover = {h >>> EXPO_SHIFT & 63, h >>> EXPO_SHIFT + 6 & 63, h >>> EXPO_SHIFT + 12 & 63};
		int[][] bays = bays(w);
		int cb = centerBay(bays, w);
		// фундамент, підлога, тротуар — тією ж бруківкою, що й вулиця
		for (int x = 0; x < w; x++)
			for (int z = -1; z < pd; z++) {
				b.foundation(x, -1, z, s(Blocks.STONE_BRICKS));
				boolean in = z >= 0 && z < d;
				BlockState fl;
				if (z < 0) {
					BlockPos p = b.world(x, 0, z);
					fl = Buildings.cityPave(c, p.getX(), p.getZ(), g.cls, 0, 0, Buildings.sidewalkOf(g.cls)); // тротуар перед фасадом
				} else if (z < g.front)
					fl = Buildings.noise(o.getX() + x, o.getZ() + z, 31) % 3 == 0 ? s(Blocks.STONE_BRICKS) : s(Blocks.POLISHED_ANDESITE);
				else
					fl = in ? (shop ? s(Blocks.POLISHED_ANDESITE) : m.floor) : s(Blocks.COBBLESTONE);
				b.set(x, 0, z, fl);
				for (int y = 1; y <= (in || z < 0 ? clear : 4); y++)
					if (z >= 0 || !b.get(x, y, z).is(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.BUNTING)) // гірлянду вулиці лишаємо
						b.set(x, y, z, Buildings.AIR);
			}
		// шов між тротуаром дому й тротуаром вулиці: де вулиця на блок нижча чи вища — плита, півкроку замість уступу
		for (int x = 0; x < w; x++) {
			if (!b.inChunk(x, 0, -2))
				continue;
			BlockState st0 = b.get(x, 0, -2), st1 = b.get(x, 1, -2);
			if (st0.isAir() && b.get(x, -1, -2).isSolidRender(b.level, b.world(x, -1, -2)))
				b.set(x, 0, -2, s(Blocks.SMOOTH_STONE_SLAB));
			else if (st1.isSolidRender(b.level, b.world(x, 1, -2)) && b.get(x, 2, -2).isAir() && b.get(x, 1, -1).isAir() && x != dx)
				b.set(x, 1, -1, s(Blocks.SMOOTH_STONE_SLAB));
		}
		// стіни: фасад — за будовою дому, бічні (спільні з сусідами) і тил — тиньк над цоколем
		for (int y = 1; y <= E; y++)
			for (int x = 0; x < w; x++)
				for (int z = 0; z < d; z++)
					if (x == 0 || x == w - 1 || z == 0 || z == d - 1)
						b.set(x, y, z, z == 0 ? facadeAt(m, g, x, y, w) : y == 1 ? m.plinth : g.type == OLD && y <= 2 * fh ? old(x + z, y) : m.wall);
		// перекриття
		for (int k = 1; k <= F; k++)
			for (int x = 1; x < w - 1; x++)
				for (int z = 1; z < d - 1; z++)
					b.set(x, fh * k, z, m.floor);
		Face front = new Face(0, w, d);
		for (int k = 1; k < F; k++)
			windows(b, m, g, front, bays(g, w, k), k, 0, true, cb);
		// партер
		if (g.ground == G_ARCADE)
			arcade(b, m, g, w, d, dx, bays, kind != null);
		if (shop)
			CityShops.shop(g.front > 0 ? b.shift(0, 0, g.front) : b, c, kind, w, d - g.front, dx, g.front > 0 || g.ground == G_WORKSHOP, fh, r);
		switch (g.ground) {
			case G_SHOP -> {
				if (kind != null)
					shopFront(b, m, g, w, dx, kind);
				else {
					portal(b, m, g, w, dx, 0);
					groundWindows(b, m, g, w, bays, dx, 0, 0);
				}
			}
			case G_GATE -> {
				gate(b, m, g, w, d);
				portal(b, m, g, w, dx, 0);
				groundWindows(b, m, g, w, bays, dx, 0, g.gateX + 2);
			}
			case G_WORKSHOP -> workshop(b, m, g, w, dx, bays);
			case G_ARCADE -> {
			}
			default -> {
				portal(b, m, g, w, dx, 0);
				groundWindows(b, m, g, w, bays, dx, -9, -9);
			}
		}
		// пояс над партером і головний карниз — на тротуар
		if (g.tier >= 1 || m.rusticated)
			for (int x = 0; x < w; x++)
				b.set(x, fh, -1, Builder.stairs(g.frame == F_NONE || g.frame == F_STUCCO ? m.trimStairs : m.frameStairs, SOUTH, true));
		if (g.type == OLD) // стара кладка закінчується карнизиком, вище — надбудова
			for (int x = 0; x < w; x++)
				b.set(x, 2 * fh, -1, Builder.stairs(s(Blocks.STONE_BRICK_STAIRS), SOUTH, true));
		cornice(b, m, g, front, 0, w - 1, E);
		ornaments(b, m, g, w, bays, cb);
		CityFacades.dress(b, g, w, bays, cb, o);
		age(b, m, front, fh, E, 80, o);
		// відкриті бічні стіни: ріг кварталу — другий фасад; над нижчим сусідом — вікна, пояси й кути
		for (int side = 0; side < 2; side++)
			if (cover[side] < E + 4)
				side(b, m, g, w, d, side, cover[side], o);
		// тил: вікна лише там, де стіну видно
		Face back = new Face(3, w, d);
		if (cover[2] < E) {
			for (int k = 0; k < F; k++)
				windows(b, m, g, back, bays, k, Math.max(cover[2], k == 0 ? 0 : -1), false, cb);
			if (cover[2] == 0)
				age(b, m, back, 1, E, 90, o);
		}
		// дах
		int top = roof(b, m, g, w, d, E, bays, cb, cover);
		// ліхтар на кованому кронштейні біля кута (кожен другий дім), під поясом
		if (hash(o, 17) % 2 == 0 && g.front == 0) {
			int lx = hash(o, 19) % 2 == 0 ? 0 : w - 1;
			b.set(lx, fh - 1, -1, net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(NORTH));
		}
		// сходи
		for (int k = 0; k + 1 < F; k++)
			flight(b, up(w, k), fh * k, g.flightZ(k), fh);
		// комини
		chimneys(b, m, g, w, d, top, shop, o);
		// оселя
		if (!shop)
			groundHome(b, c, g, w, d, F, dx, r, CityPeople.homeCraft(o, g));
		for (int k = 1; k < F; k++)
			upstairs(b, c, g, w, d, k, F, r);
		// світло на кожному поверсі (щоб у хаті не заводились потвори)
		for (int k = 0; k < F; k++) {
			int lx = w / 2, lz = Math.max(d / 2, g.front + 2);
			if (b.get(lx, fh * k + fh - 1, lz).isAir())
				b.set(lx, fh * k + fh - 1, lz, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
		}
		backyard(b, c, w, d, pd, o, r);
	}

	/** Карниз на стіні f від u0 до u1 на висоті E. */
	private static void cornice(Builder b, M m, Geo g, Face f, int u0, int u1, int E) {
		// цегляний карниз — лише на цегляній стіні чи при цегляному обрамленні; на тиньку — камінь або ліплення
		boolean brick = m.brickWall || g.frame == F_BRICK;
		BlockState cs = brick ? s(Blocks.BRICK_STAIRS) : g.frame == F_STONE ? m.frameStairs : m.trimStairs;
		BlockState sl = brick ? s(Blocks.BRICK_SLAB) : g.frame == F_STONE ? m.frameSlab : m.trimSlab;
		int kind = m.cornice == 3 && !brick ? 1 : m.cornice; // зубчик без цегли — суцільний подвійний карниз
		Direction tw = f.toWall();
		for (int u = u0; u <= u1; u++)
			switch (kind) {
				case 0 -> f.put(b, u, E, -1, Builder.stairs(cs, tw, true));
				case 1 -> {
					f.put(b, u, E, -1, Builder.stairs(cs, tw, true));
					f.put(b, u, E - 1, -1, Builder.slab(sl, true));
				}
				case 2 -> {
					f.put(b, u, E, -1, Builder.stairs(cs, tw, true));
					if (u % 2 == 1 && u > u0 && u < u1)
						f.put(b, u, E - 1, -1, Builder.stairs(cs, tw, true)); // модульйони
				}
				case 3 -> {
					f.put(b, u, E, -1, Builder.stairs(cs, tw, true));
					if (u % 2 == 0)
						f.put(b, u, E - 1, -1, Builder.slab(sl, true)); // цегляний зубчик
				}
				default -> {
				} // дах сам звисає над вулицею
			}
	}

	/** Бічна стіна, яку видно: вікна, пояси, кути, а на розі кварталу — ще й карниз і пояс над вулицею. */
	private static void side(Builder b, M m, Geo g, int w, int d, int side, int cover, BlockPos o) {
		Face f = new Face(side == 0 ? 1 : 2, w, d);
		boolean open = cover == 0;
		int E = g.eave(), fh = g.fh;
		int[][] zb = bays(d);
		for (int k = open ? 0 : 1; k < g.floors; k++) {
			if (k == 0) {
				// партер на розі: вікна з ґратами, бо тротуар
				for (int[] bay : zb)
					for (int y = 2; y <= 3; y++)
						f.put(b, bay[0], y, 0, m.bars ? s(Blocks.IRON_BARS) : m.pane);
				continue;
			}
			windows(b, m, g, f, zb, k, cover, open, 1);
		}
		for (int y = Math.max(2, cover + 1); y <= E; y++) {
			// кути — від фасаду й від тилу
			if (m.quoins)
				for (int u : new int[] {0, 1, d - 2, d - 1})
					if ((u == 0 || u == d - 1 || (y / 2) % 2 == 0) && !isWin(zb, u))
						f.put(b, u, y, 0, m.quoin);
			if ((m.bands || g.tier >= 1) && y % fh == 0 && y < E)
				for (int u = 1; u < d - 1; u++)
					if (f.get(b, u, y).is(m.wall.getBlock()))
						f.put(b, u, y, 0, g.frame == F_NONE ? m.stone : m.frame);
		}
		if (open) {
			if (g.tier >= 1 || m.rusticated)
				for (int u = -1; u < d; u++)
					f.put(b, u, fh, -1, Builder.stairs(g.frame == F_NONE || g.frame == F_STUCCO ? m.trimStairs : m.frameStairs, f.toWall(), true));
			cornice(b, m, g, f, -1, d - 1, E);
		}
		age(b, m, f, Math.max(1, cover), E, 100 + side * 10, o);
	}

	/** Балкони, еркер, пілястри — те, що виступає з фасаду над тротуаром. */
	private static void ornaments(Builder b, M m, Geo g, int w, int[][] bays, int cb) {
		int fh = g.fh, F = g.floors, E = g.eave();
		// пілястри між вікнами — від пояса до карниза
		if (m.pilasters)
			for (int x = 1; x < w - 1; x++) {
				if (isWin(bays, x))
					continue;
				for (int y = fh + 1; y < E - 1; y++)
					if (b.get(x, y, 0).is(m.wall.getBlock()) || b.get(x, y, 0).is(m.frame.getBlock()))
						b.set(x, y, 0, Builder.axis(m.pillar, Direction.Axis.Y));
			}
		// кований балкон на бельетажі: плита — підлога, ґратки, двері з кімнати
		if (m.balcony && fh == 5) {
			int a, c;
			if (g.type == PALACE) {
				a = bays[0][0] - 1;
				c = bays[bays.length - 1][0] + bays[bays.length - 1][1];
			} else {
				a = bays[cb][0] - 1;
				c = bays[cb][0] + bays[cb][1];
			}
			a = Math.max(1, a);
			c = Math.min(w - 2, c);
			balcony(b, m, a, c, fh);
			int bx = bays[cb][0];
			if (bays[cb][1] == 1) {
				b.door(bx, fh + 1, 0, s(Blocks.DARK_OAK_DOOR), NORTH);
				b.set(bx, fh + 3, 0, m.pane);
				b.set(bx, fh + 1, 1, Buildings.AIR);
				b.set(bx, fh + 2, 1, Buildings.AIR);
			}
		}
		// малі балкончики перед кожним вікном другого поверху, на третьому — лише посередині
		if (g.type == BALCONY && fh == 5) {
			for (int i = 0; i < bays.length; i++) {
				int bx = bays[i][0], bw = bays[i][1];
				balcony(b, m, bx - 1 >= 1 ? bx - 1 : bx, Math.min(w - 2, bx + bw), fh);
				if (bw == 1) {
					b.door(bx, fh + 1, 0, s(Blocks.SPRUCE_DOOR), NORTH);
					b.set(bx, fh + 3, 0, m.pane);
					b.set(bx, fh + 1, 1, Buildings.AIR);
					b.set(bx, fh + 2, 1, Buildings.AIR);
				}
			}
			if (F >= 4 || F >= 3 && bays[cb][1] == 1)
				balcony(b, m, bays[cb][0], bays[cb][0] + bays[cb][1] - 1, 2 * fh);
		}
		// еркер на двох поверхах над головною віссю, на консолях; дах — мідь
		if (m.erker && fh == 5 && F >= 3) {
			int a = bays[cb][0] - 1, c = bays[cb][0] + bays[cb][1];
			int y1 = fh + 1, y2 = fh * 3 - 1;
			for (int x = a; x <= c; x++) {
				b.set(x, fh, -1, m.trim);
				b.set(x, fh - 1, -1, Builder.stairs(m.trimStairs, SOUTH, true));
				for (int y = y1; y <= y2; y++) {
					boolean edge = x == a || x == c;
					boolean glass = !edge && (y >= y1 && y <= y1 + 2 || y >= fh * 2 + 2 && y <= fh * 2 + 3);
					b.set(x, y, -1, y == fh * 2 ? m.trim : glass ? m.pane : edge ? m.trim : m.wall);
					if (!edge && y != fh * 2) {
						b.set(x, y, 0, Buildings.AIR);
						b.set(x, y, 1, Buildings.AIR);
					}
				}
				b.set(x, fh * 2, 0, m.floor);
				b.set(x, y2 + 1, -1, Builder.stairs(s(Blocks.OXIDIZED_CUT_COPPER_STAIRS), SOUTH, false));
			}
			b.set(a, y2 + 1, -1, Builder.stairs(s(Blocks.OXIDIZED_CUT_COPPER_STAIRS), EAST, false));
			b.set(c, y2 + 1, -1, Builder.stairs(s(Blocks.OXIDIZED_CUT_COPPER_STAIRS), WEST, false));
		}
	}

	private static void balcony(Builder b, M m, int a, int c, int y) {
		for (int x = a; x <= c; x++) {
			b.set(x, y, -1, Builder.slab(m.trimSlab, true));
			b.set(x, y + 1, -1, s(Blocks.IRON_BARS));
		}
		for (int x : new int[] {a, c})
			b.set(x, y - 1, -1, Builder.stairs(m.trimStairs, SOUTH, true)); // консолі
	}

	// ------------------------------------------------------------------ партер

	private static void doubleDoor(Builder b, int x, int y, int z, BlockState door) {
		BlockState d = door.setValue(DoorBlock.FACING, NORTH).setValue(DoorBlock.OPEN, false);
		for (int i = 0; i < 2; i++) {
			BlockState di = d.setValue(DoorBlock.HINGE, i == 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
			b.set(x + i, y, z, di.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
			b.set(x + i, y + 1, z, di.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
		}
	}

	/** Вхідні двері з порталом, що відповідає обрамленню дому. z — у якій стіні (0 — фасад, 2 — за підсінням). */
	private static void portal(Builder b, M m, Geo g, int w, int dx, int z) {
		int fh = g.fh, ct = fh == 5 ? 3 : 2; // верх одвірків
		boolean dbl = g.tier == 2 && g.frame == F_BAROQUE && w % 2 == 0 && g.ground == G_DOOR;
		int pL = dbl ? dx - 2 : dx - 1, pR = dx + 1;
		if (dbl) {
			doubleDoor(b, dx - 1, 1, z, m.door);
			b.set(dx - 1, 3, z, Builder.stairs(m.trimStairs, WEST, true));
			b.set(dx, 3, z, Builder.stairs(m.trimStairs, EAST, true));
			if (fh == 5) {
				b.set(dx - 1, 4, z, m.keystone);
				b.set(dx, 4, z, m.keystone);
			}
		} else {
			b.door(dx, 1, z, m.door, NORTH);
			if (fh == 5) {
				b.set(dx, 3, z, m.pane); // фрамуга
				b.set(dx, 4, z, g.frame == F_NONE ? m.wall : m.keystone);
			} else
				b.set(dx, 3, z, g.frame == F_NONE ? m.wall : m.keystone);
		}
		switch (g.frame) {
			case F_BAROQUE -> {
				// портал: колони на тротуарі, над ними — фронтончик під поясом
				for (int px : new int[] {pL, pR})
					for (int y = 1; y <= ct; y++) {
						b.set(px, y, z - 1, Builder.axis(m.pillar, Direction.Axis.Y));
						b.set(px, y, z, m.trim);
					}
				b.set(pL, ct + 1, z - 1, Builder.stairs(m.trimStairs, EAST, false));
				b.set(pR, ct + 1, z - 1, Builder.stairs(m.trimStairs, WEST, false));
				for (int x = pL + 1; x < pR; x++)
					b.set(x, ct + 1, z - 1, m.keystone);
			}
			case F_STONE, F_BRICK, F_STUCCO -> {
				// одвірки й надпоріг з каменю (цегли, тиньку)
				for (int px : new int[] {pL, pR})
					for (int y = 1; y <= fh - 1; y++)
						b.set(px, y, z, m.frame);
				for (int x = pL; x <= pR; x++)
					if (!b.get(x, fh - 1, z).is(m.pane.getBlock()) && !(b.get(x, fh - 1, z).getBlock() instanceof DoorBlock))
						b.set(x, fh - 1, z, x == dx ? m.keystone : m.frame);
				if (g.frame == F_STONE && g.type == OLD) { // готичний стрілчастий портал
					b.set(pL, ct + 1, z - 1, Builder.stairs(m.frameStairs, EAST, false));
					b.set(pR, ct + 1, z - 1, Builder.stairs(m.frameStairs, WEST, false));
					b.set(dx, ct + 1, z - 1, m.keystone);
				} else
					doorSurround(b, m, g, dx, pL, pR, ct, z);
			}
			default -> doorSurround(b, m, g, dx, pL, pR, ct, z);
		}
	}

	/**
	 * Обрамлення входу, що виступає з площини стіни: кам'яні одвірки на тротуарі й карниз-дашок над дверима — щоб жоден
	 * вхід не був голою дірою в стіні. Бідніші — з простого каменю, решта — з обрамлення дому.
	 */
	private static void doorSurround(Builder b, M m, Geo g, int dx, int pL, int pR, int ct, int z) {
		boolean plain = g.frame == F_NONE || m.frame == null;
		BlockState jamb = plain ? s(Blocks.STONE_BRICKS) : m.frame;
		BlockState st = plain || m.frameStairs == null ? s(Blocks.STONE_BRICK_STAIRS) : m.frameStairs;
		for (int px : new int[] {pL, pR})
			for (int y = 1; y <= ct; y++)
				if (b.get(px, y, z - 1).isAir())
					b.set(px, y, z - 1, jamb);
		b.set(pL, ct + 1, z - 1, Builder.stairs(st, EAST, false));
		b.set(pR, ct + 1, z - 1, Builder.stairs(st, WEST, false));
		for (int x = pL + 1; x < pR; x++)
			b.set(x, ct + 1, z - 1, Builder.stairs(st, SOUTH, true)); // карниз над дверима
	}

	/** Вікна партеру — оминаючи двері й проміжок [skipA, skipB]. */
	private static void groundWindows(Builder b, M m, Geo g, int w, int[][] bays, int dx, int skipA, int skipB) {
		for (int[] bay : bays) {
			if (bay[0] + bay[1] - 1 >= dx - 2 && bay[0] <= dx + 1)
				continue;
			if (bay[0] + bay[1] - 1 >= skipA && bay[0] <= skipB)
				continue;
			for (int x = bay[0]; x < bay[0] + bay[1]; x++) {
				b.set(x, 2, 0, m.bars ? s(Blocks.IRON_BARS) : m.pane);
				b.set(x, 3, 0, m.pane);
				if (g.fh == 5)
					b.set(x, 4, 0, g.frame == F_NONE ? m.wall : m.keystone);
			}
		}
	}

	/** Крамниця: аркові вітрини між простінками, навіси, двері в порталі з колонами. */
	private static void shopFront(Builder b, M m, Geo g, int w, int dx, CityShops.Kind kind) {
		int fh = g.fh, tr = fh - 1;
		int pL = dx - 1, pR = dx + 1;
		for (int x = 0; x < w; x++)
			for (int y = 1; y < fh; y++) {
				if (x != dx)
					b.set(x, y, 0, facadeAt(m, g, x, y, w));
				if (!(y == 3 && (x == dx - 1 || x == dx + 1)))
					b.set(x, y, -1, Buildings.AIR);
			}
		b.door(dx, 1, 0, m.door, NORTH);
		b.set(dx, 3, 0, m.pane);
		if (fh == 5)
			b.set(dx, 4, 0, m.keystone);
		for (int[] span : new int[][] {{1, pL - 1}, {pR + 1, w - 2}})
			for (int[] a : split(span[0], span[1])) {
				int L = a[1] - a[0] + 1;
				if (L <= 0)
					continue;
				for (int x = a[0]; x <= a[1]; x++) {
					for (int y = 2; y <= tr; y++)
						b.set(x, y, 0, m.pane);
					if (L == 1 && fh == 5)
						b.set(x, tr, 0, m.keystone);
					if (!b.get(x, tr, -1).is(Blocks.SPRUCE_WALL_HANGING_SIGN))
						b.set(x, tr, -1, s(kind.awning).setValue(BlockStateProperties.HALF, net.minecraft.world.level.block.state.properties.Half.TOP));
				}
				if (L >= 2) {
					b.set(a[0], tr, 0, Builder.stairs(m.trimStairs, WEST, true));
					b.set(a[1], tr, 0, Builder.stairs(m.trimStairs, EAST, true));
				}
				if (L >= 3 && L % 2 == 1)
					b.set((a[0] + a[1]) / 2, fh, 0, m.keystone);
			}
		BlockState col = g.frame == F_BAROQUE ? Builder.axis(m.pillar, Direction.Axis.Y) : g.frame == F_NONE ? m.plinth : m.frame;
		for (int px : new int[] {pL, pR})
			for (int y = 1; y < fh; y++)
				b.set(px, y, 0, col);
	}

	/** Підсіння: партер відступає на два блоки, на фасаді — стовпи з арками, під ними — галерея для перехожих. */
	private static void arcade(Builder b, M m, Geo g, int w, int d, int dx, int[][] bays, boolean shop) {
		int fh = g.fh, F = g.front;
		BlockState pier = g.frame == F_BAROQUE ? m.trim : m.frame;
		for (int x = 0; x < w; x++)
			for (int y = 1; y < fh; y++) {
				for (int z = 0; z < F; z++) {
					boolean p = x == 0 || x == w - 1 || z == 0 && x % 3 == 0 && x > 0 && x < w - 1 && x < w - 2;
					b.set(x, y, z, p ? (y == 1 ? m.plinth : pier) : Buildings.AIR);
				}
				b.set(x, y, F, facadeAt(m, g, x, y, w)); // стіна партеру в глибині
			}
		// арки між стовпами
		int prev = 0;
		for (int x = 1; x < w; x++) {
			boolean p = x == w - 1 || x % 3 == 0 && x < w - 2;
			if (!p)
				continue;
			int a = prev + 1, c = x - 1, L = c - a + 1;
			if (L == 1)
				b.set(a, fh - 1, 0, m.keystone);
			else if (L >= 2) {
				b.set(a, fh - 1, 0, Builder.stairs(pier.is(Blocks.SMOOTH_QUARTZ) ? m.trimStairs : m.frameStairs, WEST, true));
				b.set(c, fh - 1, 0, Builder.stairs(pier.is(Blocks.SMOOTH_QUARTZ) ? m.trimStairs : m.frameStairs, EAST, true));
				for (int xx = a + 1; xx < c; xx++)
					b.set(xx, fh - 1, 0, m.keystone);
			}
			prev = x;
		}
		b.set(w / 2, fh - 1, 1, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
		if (!shop) {
			b.door(dx, 1, F, m.door, NORTH);
			b.set(dx, 3, F, m.pane);
			for (int[] bay : bays) {
				if (bay[0] + bay[1] - 1 >= dx - 1 && bay[0] <= dx + 1)
					continue;
				for (int x = bay[0]; x < bay[0] + bay[1]; x++) {
					b.set(x, 2, F, m.pane);
					b.set(x, 3, F, m.pane);
				}
			}
		}
	}

	/** Проїзна брама: подвійні ворота в кам'яній арці, за ними — склепінчастий проїзд у сіни. */
	private static void gate(Builder b, M m, Geo g, int w, int d) {
		int fh = g.fh, gx = g.gateX;
		for (int z = 1; z <= 3; z++)
			for (int x = gx; x <= gx + 1; x++) {
				b.set(x, 0, z, s(Blocks.STONE_BRICKS));
				for (int y = 1; y < fh; y++)
					b.set(x, y, z, Buildings.AIR);
			}
		for (int z = 1; z <= 3; z++)
			for (int y = 1; y < fh; y++)
				b.set(gx + 2, y, z, m.wall); // стіна проїзду
		for (int x = gx; x <= gx + 1; x++)
			for (int y = 1; y < fh; y++)
				b.set(x, y, 4, m.wall);
		b.door(gx, 1, 4, s(Blocks.SPRUCE_DOOR), NORTH); // з проїзду — у сіни
		doubleDoor(b, gx, 1, 0, s(Blocks.DARK_OAK_DOOR));
		b.set(gx, 3, 0, Builder.stairs(m.frameStairs == null ? m.trimStairs : m.frameStairs, WEST, true));
		b.set(gx + 1, 3, 0, Builder.stairs(m.frameStairs == null ? m.trimStairs : m.frameStairs, EAST, true));
		b.set(gx, 4, 0, m.keystone);
		b.set(gx + 1, 4, 0, m.keystone);
		for (int y = 1; y < fh; y++) {
			b.set(gx - 1, y, 0, y % 2 == 0 ? m.rust1 : m.stone);
			b.set(gx + 2, y, 0, y % 2 == 0 ? m.rust1 : m.stone);
		}
		b.set(gx, 1, 2, s(Blocks.HAY_BLOCK));
		b.set(gx + 1, fh - 1, 2, s(Blocks.LANTERN).setValue(BlockStateProperties.HANGING, true));
	}

	/** Майстерня: широкі подвійні двері в дерев'яному одвірку, малі вікна з ґратами. */
	private static void workshop(Builder b, M m, Geo g, int w, int dx, int[][] bays) {
		int fh = g.fh;
		for (int x = 0; x < w; x++)
			for (int y = 1; y < fh; y++) {
				b.set(x, y, 0, facadeAt(m, g, x, y, w));
				if (!b.get(x, y, -1).is(Blocks.SPRUCE_WALL_HANGING_SIGN))
					b.set(x, y, -1, Buildings.AIR);
			}
		doubleDoor(b, dx - 1, 1, 0, s(Blocks.SPRUCE_DOOR));
		for (int x = dx - 2; x <= dx + 1; x++)
			b.set(x, 3, 0, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.X));
		for (int y = 1; y <= 2; y++) {
			b.set(dx - 2, y, 0, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.Y));
			b.set(dx + 1, y, 0, Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.Y));
		}
		for (int[] bay : bays) {
			if (bay[0] + bay[1] - 1 >= dx - 3 && bay[0] <= dx + 2)
				continue;
			for (int x = bay[0]; x < bay[0] + bay[1]; x++)
				b.set(x, 2, 0, s(Blocks.IRON_BARS));
		}
	}

	/** Проліт вітрини довший за 5 — ділимо простінком навпіл. */
	private static int[][] split(int a, int c) {
		int L = c - a + 1;
		if (L <= 5)
			return new int[][] {{a, c}};
		int mid = (a + c) / 2;
		return new int[][] {{a, mid - 1}, {mid + 1, c}};
	}

	// ------------------------------------------------------------------ комини, сходи

	private static void chimneys(Builder b, M m, Geo g, int w, int d, int top, boolean shop, BlockPos o) {
		int v = hash(o, 81) % 4, zc = d / 2 + 1;
		List<int[]> at = new ArrayList<>();
		switch (v) {
			case 0 -> at.add(new int[] {1, d - 1});
			case 1 -> at.add(new int[] {0, zc}); // на брандмауері
			case 2 -> at.add(new int[] {w - 2, d - 1});
			default -> {
				at.add(new int[] {0, zc});
				at.add(new int[] {w - 1, zc});
			}
		}
		// кухонний комин — над вогнищем (у пекарні — над хлібною піччю), уздовж задньої стіни
		int hx = hearthX(g, d);
		if (hx > 0 && at.stream().noneMatch(p -> p[0] == hx && p[1] == d - 1))
			at.add(new int[] {hx, d - 1});
		// комин — на два блоки над дахом у своєму місці, а не до гребеня (інакше стирчать вежі)
		for (int[] p : at) {
			int ry = g.eave();
			for (int y = top + 4; y > g.eave(); y--)
				if (!b.get(p[0], y, p[1]).isAir()) {
					ry = y;
					break;
				}
			chimney(b, m.chimney, p[0], p[1], ry + 1);
		}
	}

	/** Де кухонне вогнище (x під задньою стіною): у пекарні — хлібна піч; у крамниці без пекарні — нема. */
	private static int hearthX(Geo g, int d) {
		CityShops.Kind[] ks = CityShops.Kind.values();
		if (g.kind > 0)
			return ks[g.kind - 1] == CityShops.Kind.BAKERY && d - g.front >= 9 ? 1 : -1;
		return g.ground == G_GATE ? g.gateX + 3 : 1;
	}

	static void chimney(Builder b, int x, int z, int top) {
		chimney(b, s(Blocks.BRICKS), x, z, top);
	}

	private static void chimney(Builder b, BlockState mat, int x, int z, int top) {
		for (int y = 1; y <= top; y++)
			b.set(x, y, z, mat);
		b.set(x, top + 1, z, s(SettlementContent.chimneyBrick));
	}

	/** Колонка маршу з поверху k (парні — праворуч, непарні — ліворуч). */
	static int up(int w, int k) {
		return k % 2 == 0 ? w - 2 : 1;
	}

	/** Марш на fh сходинок від y0+1 до y0+fh у колонці x, від z0 углиб; остання сходинка — урівень з підлогою вгорі. */
	private static void flight(Builder b, int x, int y0, int z0, int fh) {
		for (int i = 0; i < fh; i++) {
			int z = z0 + i, y = y0 + 1 + i;
			b.set(x, y, z, Builder.stairs(s(Blocks.SPRUCE_STAIRS), SOUTH, false));
			for (int yy = y + 1; yy <= y + 3; yy++)
				b.set(x, yy, z, Buildings.AIR);
		}
		for (int i = 0; i < fh - 1; i++)
			b.set(x, y0 + fh, z0 + i, Buildings.AIR); // отвір у підлозі над маршем
	}

	// ------------------------------------------------------------------ дахи

	/** Дах і завершення фасаду; повертає найвищу точку (для комина). */
	private static int roof(Builder b, M m, Geo g, int w, int d, int E, int[][] bays, int cb, int[] cover) {
		int y = E + 1;
		boolean over = m.cornice == 4;
		int top;
		switch (g.roof) {
			case R_FRONT, R_STEEP -> {
				int step = g.roof == R_STEEP ? 2 : 1;
				top = frontRoof(b, m, w, d, y, step);
				verge(b, m, g, w, d, y, step, over);
				// віконце горища у щипці
				int half = (w - 1) / 2;
				if (half >= 2) {
					b.set(half, y + 1, 0, m.pane);
					if (w % 2 == 0)
						b.set(half + 1, y + 1, 0, m.pane);
				}
				if (g.type == CRAFT && half >= 2)
					hoist(b, w, y);
			}
			case R_STEPPED -> {
				top = Math.max(frontRoof(b, m, w, d, y, 1), steppedGable(b, m, g, w, E, bays));
			}
			case R_VOLUTE -> top = Math.max(frontRoof(b, m, w, d, y, 2), voluteGable(b, m, w, E, bays));
			case R_PEDIMENT -> {
				top = frontRoof(b, m, w, d, y, 1);
				pediment(b, m, w, y);
			}
			case R_ATTIC -> {
				attic(b, m, w, E, bays);
				top = sideGable(b, m, w, d, 1, d - 1, y, false);
			}
			case R_MANSARD -> top = mansard(b, m, w, d, E, bays);
			case R_LOW -> top = lowRoof(b, m, w, d, y, over);
			case R_HIP -> {
				top = hipRoof(b, m, w, d, y, over);
				if (g.tier >= 1)
					dormers(b, m, w, E, bays, cb);
			}
			default -> { // R_SIDE
				top = sideGable(b, m, w, d, 0, d - 1, y, over);
				if (g.tier >= 1)
					dormers(b, m, w, E, bays, cb);
				// брандмауер: стіна між домами вища за дах, з покриттям — видно, де кінчається дім
				if (m.firewall)
					for (int x : new int[] {0, w - 1})
						for (int k = 0;; k++) {
							int a = k, c = d - 1 - k, yy = y + k;
							if (a > c)
								break;
							b.set(x, yy, a, m.gable);
							b.set(x, yy, c, m.gable);
							if (a == c)
								b.set(x, yy + 1, a, Builder.slab(m.frameSlab == null ? m.trimSlab : m.frameSlab, false));
							else {
								b.set(x, yy + 1, a, Builder.stairs(m.frameStairs == null ? m.trimStairs : m.frameStairs, SOUTH, false));
								b.set(x, yy + 1, c, Builder.stairs(m.frameStairs == null ? m.trimStairs : m.frameStairs, NORTH, false));
							}
						}
				// віконце в щипці, що дивиться на вулицю
				for (int side = 0; side < 2; side++)
					if (cover[side] == 0)
						b.set(side == 0 ? 0 : w - 1, y + 1, d / 2, m.pane);
				top += m.firewall ? 1 : 0;
			}
		}
		return top;
	}

	/** Дах щипцем на вулицю (гребінь углиб), від z = 1 до тилу; щипець на фасаді — стіна дому. */
	private static int frontRoof(Builder b, M m, int w, int d, int y, int step) {
		int top = y;
		for (int k = 0;; k++) {
			int a = k, c = w - 1 - k, yy = y + step * k;
			if (a > c)
				return top;
			for (int z = 1; z <= d - 1; z++) {
				if (a == c) {
					b.set(a, yy, z, m.roofFull);
					b.set(a, yy + 1, z, Builder.slab(m.roofSlab, false));
					continue;
				}
				if (step == 2) {
					b.set(a, yy, z, m.roofFull);
					b.set(c, yy, z, m.roofFull);
					b.set(a, yy + 1, z, Builder.stairs(m.roofStairs, EAST, false));
					b.set(c, yy + 1, z, Builder.stairs(m.roofStairs, WEST, false));
				} else {
					b.set(a, yy, z, Builder.stairs(m.roofStairs, EAST, false));
					b.set(c, yy, z, Builder.stairs(m.roofStairs, WEST, false));
				}
			}
			for (int x = a + 1; x < c; x++)
				for (int dy = 0; dy < step; dy++) {
					b.set(x, yy + dy, 0, m.gable);
					b.set(x, yy + dy, d - 1, m.gable);
				}
			top = yy + step;
		}
	}

	/** Край щипця: каменем (обрис) або дахом, що звисає над вулицею. */
	private static void verge(Builder b, M m, Geo g, int w, int d, int y, int step, boolean over) {
		BlockState cs = over ? m.roofStairs : g.frame == F_NONE ? m.roofStairs : g.frame == F_BAROQUE || g.frame == F_STUCCO ? m.trimStairs : m.frameStairs;
		BlockState full = over ? m.roofFull : g.frame == F_NONE ? m.roofFull : g.frame == F_BAROQUE || g.frame == F_STUCCO ? m.trim : m.frame;
		BlockState slab = over ? m.roofSlab : g.frame == F_NONE ? m.roofSlab : g.frame == F_BAROQUE || g.frame == F_STUCCO ? m.trimSlab : m.frameSlab;
		for (int zz : over ? new int[] {0, -1} : new int[] {0})
			for (int k = 0;; k++) {
				int a = k, c = w - 1 - k, yy = y + step * k;
				if (a > c)
					break;
				if (a == c) {
					b.set(a, yy, zz, full);
					b.set(a, yy + 1, zz, Builder.slab(slab, false));
					break;
				}
				if (step == 2) {
					b.set(a, yy, zz, full);
					b.set(c, yy, zz, full);
					b.set(a, yy + 1, zz, Builder.stairs(cs, EAST, false));
					b.set(c, yy + 1, zz, Builder.stairs(cs, WEST, false));
				} else {
					b.set(a, yy, zz, Builder.stairs(cs, EAST, false));
					b.set(c, yy, zz, Builder.stairs(cs, WEST, false));
				}
			}
	}

	/** Підйомна балка під щипцем ремісничого дому: колода над вулицею, ланцюг, дощаний люк горища. */
	private static void hoist(Builder b, int w, int y) {
		int x = (w - 1) / 2;
		b.set(x, y + 1, 0, s(Blocks.SPRUCE_PLANKS));
		b.set(x, y, 0, s(Blocks.SPRUCE_PLANKS));
		b.set(x, y + 2, -1, s(Blocks.SPRUCE_FENCE));
		b.set(x, y + 2, -2, s(Blocks.SPRUCE_FENCE));
		b.set(x, y + 1, -2, s(Blocks.CHAIN));
	}

	/** Ступінчастий щипець: уступи по два блоки, кожен накритий плитою; у щипці — віконця. */
	private static int steppedGable(Builder b, M m, Geo g, int w, int E, int[][] bays) {
		int half = (w - 1) / 2, top = E;
		BlockState cap = g.frame == F_STONE || g.frame == F_BRICK ? m.frameSlab : m.trimSlab;
		BlockState edge = g.frame == F_NONE ? m.gable : m.frame;
		for (int x = 0; x < w; x++) {
			int l = Math.min(x, w - 1 - x);
			int H = l >= half ? 2 * (half / 2) + 3 : 2 * (l / 2) + 2;
			for (int j = 1; j <= H; j++)
				b.set(x, E + j, 0, j == H ? edge : m.gable);
			b.set(x, E + H + 1, 0, Builder.slab(cap, false));
			top = Math.max(top, E + H + 2);
		}
		for (int[] bay : bays)
			for (int x = bay[0]; x < bay[0] + bay[1]; x++) {
				int l = Math.min(x, w - 1 - x);
				int H = l >= half ? 2 * (half / 2) + 3 : 2 * (l / 2) + 2;
				if (H >= 5) {
					b.set(x, E + 2, 0, m.pane);
					b.set(x, E + 3, 0, m.pane);
				}
			}
		return top;
	}

	/**
	 * Бароковий щипець: по боках — волюти (завитки, що здіймаються до шиї), шия з пілястрами й віконцем, угорі — фронтончик
	 * зі шпилем. Профіль вищий за гребінь даху, тож дах видно лише за волютами.
	 */
	private static int voluteGable(Builder b, M m, int w, int E, int[][] bays) {
		int half = (w - 1) / 2;
		int R = 2 * half + 1;
		int nm = Math.max(1, (w + 1) / 5);
		int[] H = new int[w];
		for (int x = 0; x < w; x++) {
			int l = Math.min(x, w - 1 - x);
			H[x] = l < nm ? (l == nm - 1 ? 2 : 1) : R + 1 - (half - l);
		}
		int top = E;
		for (int x = 0; x < w; x++) {
			int l = Math.min(x, w - 1 - x);
			boolean left = x <= (w - 1) / 2;
			boolean center = l == half;
			for (int j = 1; j < H[x]; j++) {
				boolean neckEdge = l == nm && j > H[Math.max(0, nm - 1)];
				b.set(x, E + j, 0, neckEdge ? m.trim : m.gable);
			}
			BlockState cap;
			if (center)
				cap = m.trim;
			else if (l < nm - 1)
				cap = Builder.slab(m.trimSlab, false);
			else
				cap = Builder.stairs(m.trimStairs, left ? EAST : WEST, false);
			b.set(x, E + H[x], 0, cap);
			top = Math.max(top, E + H[x] + 1);
		}
		int jb = 3;
		for (int x = nm; x <= w - 1 - nm; x++)
			b.set(x, E + jb, -1, Builder.stairs(m.trimStairs, SOUTH, true));
		for (int[] bay : bays)
			for (int x = bay[0]; x < bay[0] + bay[1]; x++) {
				int l = Math.min(x, w - 1 - x);
				if (l > nm && H[x] > jb + 3) {
					b.set(x, E + jb + 1, 0, m.pane);
					b.set(x, E + jb + 2, 0, m.pane);
				}
			}
		if (H[half] - 2 > jb + 3)
			b.set(half, E + H[half] - 2, 0, m.pane);
		// шпиль з тесаного каменю на вершечку (не ваза)
		b.set(half, E + H[half] + 1, 0, m.baluster);
		if (w % 2 == 0)
			b.set(half + 1, E + H[half + 1] + 1, 0, m.baluster);
		return top + 1;
	}

	/** Класичний фронтон: похилі карнизи з тесаного каменю, тимпан у тиньку з віконцем-окулюсом. */
	private static void pediment(Builder b, M m, int w, int y) {
		for (int k = 0;; k++) {
			int a = k, c = w - 1 - k, yy = y + k;
			if (a > c)
				break;
			for (int z = -1; z <= 0; z++) {
				if (a == c) {
					b.set(a, yy, z, m.trim);
					b.set(a, yy + 1, z, Builder.slab(m.trimSlab, false));
				} else {
					b.set(a, yy, z, Builder.stairs(m.trimStairs, EAST, false));
					b.set(c, yy, z, Builder.stairs(m.trimStairs, WEST, false));
				}
			}
		}
		int half = (w - 1) / 2;
		if (half >= 3)
			b.set(half, y + half / 2, 0, m.pane);
		if (w % 2 == 0 && half >= 3)
			b.set(half + 1, y + half / 2, 0, m.pane);
	}

	/** Аттик: фасад здіймається над карнизом, угорі — балюстрада з тумбами; на осях — віконця мезоніну. */
	private static void attic(Builder b, M m, int w, int E, int[][] bays) {
		for (int x = 0; x < w; x++) {
			b.set(x, E + 1, 0, m.wall);
			b.set(x, E + 2, 0, m.trim);
		}
		for (int[] bay : bays)
			for (int x = bay[0]; x < bay[0] + bay[1]; x++)
				b.set(x, E + 1, 0, m.pane);
		for (int x = 0; x < w; x++) {
			boolean post = x == 0 || x == w - 1 || x % 3 == 0 && x > 1 && x < w - 2;
			b.set(x, E + 3, 0, post ? m.trim : m.baluster);
			b.set(x, E + 4, 0, Builder.slab(m.trimSlab, false));
			// задня стінка аттика: дах за ним низький, і крізь балясини видно було небо — дім читався як без даху
			b.set(x, E + 2, 1, m.wall);
			b.set(x, E + 3, 1, m.wall);
		}
	}

	/** Мансарда: круті нижні схили (з люкарнами) і пологі верхні, гребінь уздовж вулиці. Повертає верх. */
	private static int mansard(Builder b, M m, int w, int d, int E, int[][] bays) {
		int top = E;
		int[] T = new int[d];
		for (int z = 0; z < d; z++) {
			int i = Math.min(z, d - 1 - z);
			T[z] = i < 2 ? 2 * (i + 1) : 4 + (i - 1);
		}
		for (int z = 0; z < d; z++) {
			int i = Math.min(z, d - 1 - z), prev = i == 0 ? 0 : z <= (d - 1) / 2 ? T[z - 1] : T[z + 1];
			boolean front = z < (d - 1) / 2.0, back = z > (d - 1) / 2.0;
			for (int x = 0; x < w; x++) {
				for (int j = prev + 1; j <= T[z]; j++) {
					BlockState st;
					if (j < T[z])
						st = m.roofFull;
					else if (front)
						st = Builder.stairs(m.roofStairs, SOUTH, false);
					else if (back)
						st = Builder.stairs(m.roofStairs, NORTH, false);
					else
						st = Builder.slab(m.roofSlab, false);
					b.set(x, E + j, z, st);
				}
				if (x == 0 || x == w - 1)
					for (int j = 1; j <= prev; j++)
						b.set(x, E + j, z, m.gable);
			}
			top = Math.max(top, E + T[z]);
		}
		for (int[] bay : bays)
			for (int x = bay[0]; x < bay[0] + bay[1]; x++) {
				b.set(x, E + 1, 0, m.pane);
				b.set(x, E + 2, 0, Builder.stairs(m.trimStairs, SOUTH, false));
				b.set(x, E + 3, 1, m.pane);
			}
		return top + 1;
	}

	/** Люкарни на передньому схилі (дах від z = 0) — на осях вікон. */
	private static void dormers(Builder b, M m, int w, int E, int[][] bays, int cb) {
		for (int i = 0; i < bays.length; i++) {
			if (bays.length >= 3 && i % 2 == 1 && i != cb)
				continue;
			int bx = bays[i][0], bw = bays[i][1];
			if (bx - 1 < 1 || bx + bw > w - 2)
				continue;
			for (int x = bx; x < bx + bw; x++) {
				b.set(x, E + 2, 1, m.pane);
				b.set(x, E + 3, 1, Builder.slab(m.roofSlab, false));
			}
			b.set(bx - 1, E + 2, 1, m.trim);
			b.set(bx + bw, E + 2, 1, m.trim);
			b.set(bx - 1, E + 3, 1, Builder.stairs(m.roofStairs, EAST, false));
			b.set(bx + bw, E + 3, 1, Builder.stairs(m.roofStairs, WEST, false));
		}
	}

	/** Дах гребенем уздовж вулиці; щипці — на сусідів. z0 — початок (0 — від фасаду, 1 — за аттиком). Повертає верх. */
	private static int sideGable(Builder b, M m, int w, int d, int z0, int z1, int y, boolean over) {
		int top = y;
		if (over) // звис над вулицею
			for (int x = 0; x < w; x++)
				b.set(x, y - 1, z0 - 1, Builder.stairs(m.roofStairs, SOUTH, false));
		for (int k = 0;; k++) {
			int a = z0 + k, c = z1 - k, yy = y + k;
			if (a > c)
				return top;
			for (int x = 0; x < w; x++) {
				if (a == c) {
					b.set(x, yy, a, Builder.slab(m.roofSlab, false));
					continue;
				}
				b.set(x, yy, a, Builder.stairs(m.roofStairs, SOUTH, false));
				b.set(x, yy, c, Builder.stairs(m.roofStairs, NORTH, false));
			}
			for (int z = Math.max(0, a + 1); z < c; z++) {
				b.set(0, yy, z, m.gable);
				b.set(w - 1, yy, z, m.gable);
			}
			top = yy + 1;
		}
	}

	/** Низький дах уздовж вулиці: схил пів блока на блок (плити). */
	private static int lowRoof(Builder b, M m, int w, int d, int y, boolean over) {
		int mid = (d - 1) / 2, top = y;
		if (over)
			for (int x = 0; x < w; x++)
				b.set(x, y - 1, -1, Builder.slab(m.roofSlab, true));
		for (int z = 0; z < d; z++) {
			int j = Math.min(z, d - 1 - z), yy = y + j / 2;
			boolean hi = j % 2 == 1;
			for (int x = 0; x < w; x++) {
				b.set(x, yy, z, Builder.slab(m.roofSlab, hi));
				if (x == 0 || x == w - 1)
					for (int k = y; k < yy; k++)
						b.set(x, k, z, m.gable);
			}
			top = Math.max(top, yy + 1);
		}
		return top + (mid % 2 == 0 ? 0 : 0);
	}

	/** Вальмовий дах: схили на всі чотири боки, гребінь коротший за дім. */
	private static int hipRoof(Builder b, M m, int w, int d, int y, boolean over) {
		int top = y;
		if (over)
			for (int x = 0; x < w; x++)
				b.set(x, y - 1, -1, Builder.stairs(m.roofStairs, SOUTH, false));
		for (int k = 0;; k++) {
			int x0 = k, x1 = w - 1 - k, z0 = k, z1 = d - 1 - k, yy = y + k;
			if (x0 > x1 || z0 > z1)
				return top;
			for (int x = x0; x <= x1; x++)
				for (int z = z0; z <= z1; z++) {
					boolean edge = x == x0 || x == x1 || z == z0 || z == z1;
					if (!edge)
						continue;
					BlockState st;
					if (z0 == z1 || x0 == x1)
						st = Builder.slab(m.roofSlab, false);
					else if (z == z0)
						st = Builder.stairs(m.roofStairs, SOUTH, false);
					else if (z == z1)
						st = Builder.stairs(m.roofStairs, NORTH, false);
					else if (x == x0)
						st = Builder.stairs(m.roofStairs, EAST, false);
					else
						st = Builder.stairs(m.roofStairs, WEST, false);
					b.set(x, yy, z, st);
				}
			top = yy + 1;
		}
	}

	// ------------------------------------------------------------------ усередині

	/**
	 * Кімната поверху k: ставить меблі лише туди, де вони нікому не заважають — не на сходи й не на виходи з них, не в
	 * прохідні ряди й стовпчики (від дверей до сходів, від сходів до сходів, до кухні).
	 */
	private static final class Room {
		final Builder b;
		final Geo g;
		final int w, d, k, F, y, x0, x1, z0, z1;
		final java.util.Set<Long> keep = new java.util.HashSet<>();

		Room(Builder b, Geo g, int w, int d, int k, int F, int x0, int z0) {
			this.b = b;
			this.g = g;
			this.w = w;
			this.d = d;
			this.k = k;
			this.F = F;
			this.y = g.fh * k + 1;
			this.x0 = x0;
			this.x1 = w - 2;
			this.z0 = z0;
			this.z1 = d - 2;
		}

		void row(int z) {
			for (int x = x0; x <= x1; x++)
				keep.add((long) x << 16 | z);
		}

		void col(int x, int za, int zb) {
			for (int z = za; z <= zb; z++)
				keep.add((long) x << 16 | z);
		}

		boolean free(int x, int z) {
			return x >= x0 && x <= x1 && z >= z0 && z <= z1 && !keep.contains((long) x << 16 | z) && !stairCell(g, w, k, F, x, z) && b.get(x, y, z).isAir();
		}

		boolean put(int x, int z, BlockState st) {
			if (!free(x, z))
				return false;
			b.set(x, y, z, st);
			return true;
		}

		/** Стіл зі стільцями (спереду й ззаду) у вільному місці між za і zb; повертає x стола або -1. */
		int[] table(int za, int zb, BlockState top) {
			for (int z = za + 1; z < zb; z++)
				for (int x : order())
					if (free(x, z) && free(x, z - 1) && free(x, z + 1)) {
						b.set(x, y, z, top);
						b.set(x, y, z - 1, Builder.stairs(s(Blocks.SPRUCE_STAIRS), NORTH, false));
						b.set(x, y, z + 1, Builder.stairs(s(Blocks.SPRUCE_STAIRS), SOUTH, false));
						return new int[] {x, z};
					}
			return null;
		}

		/** x від середини до країв. */
		int[] order() {
			int n = x1 - x0 + 1, c = (x0 + x1) / 2;
			int[] r = new int[Math.max(0, n)];
			int j = 0;
			for (int i = 0; j < n && i < 4 * n + 4; i++) {
				int x = c + (i % 2 == 0 ? i / 2 : -(i / 2 + 1));
				if (x >= x0 && x <= x1)
					r[j++] = x;
			}
			return java.util.Arrays.copyOf(r, j);
		}

		/** Ставить st у перші вільні клітинки ряду z (від краю), не більше n. */
		int along(int z, int n, BlockState... st) {
			int put = 0;
			for (int x = x0; x <= x1 && put < n; x++)
				if (put(x, z, st[put % st.length]))
					put++;
			return put;
		}

		/** Ікона в покуті — на глухій стіні, не перед вікном. */
		void icon(int x, int z, Direction face) {
			int wx = face == EAST ? x - 1 : face == WEST ? x + 1 : x, wz = face == SOUTH ? z - 1 : face == NORTH ? z + 1 : z;
			BlockState ws = b.get(wx, y + 2, wz);
			if (ws.isSolid() && !ws.is(Blocks.GLASS_PANE) && b.get(x, y + 2, z).isAir() && !stairCell(g, w, k, F, x, z))
				b.set(x, y + 2, z, Builder.facing(s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.HOLY_ICON), face));
		}
	}

	/** Стовпчик біля сходів поверху k (зсередини), яким до них підходять. */
	private static int beside(int w, int k) {
		return k % 2 == 0 ? w - 3 : 2;
	}

	/**
	 * Перший поверх житла: сіни біля дверей, кухня під задньою стіною (вогнище під комином, мисник, горщики, діжка),
	 * посередині — стіл зі стільцями. Заможний дім — книжкова шафа, мідний посуд, килим, свічка; бідний — балія, мішок.
	 * Вільні: ряд за фасадом (від дверей до сходів), ряд перед кухнею і стовпчик від дверей до неї.
	 */
	private static void groundHome(Builder b, Culture c, Geo g, int w, int d, int F, int dx, RandomSource r, Profession craft) {
		boolean ua = c.ukrainian;
		int x0 = g.ground == G_GATE ? g.gateX + 3 : 1;
		Room rm = new Room(b, g, w, d, 0, F, x0, g.front + 1);
		int z0 = rm.z0, z1 = rm.z1;
		rm.row(z0);
		rm.row(z1 - 1);
		int aisle = F >= 2 && dx == up(w, 0) ? dx - 1 : Math.max(x0, Math.min(w - 2, dx));
		rm.col(aisle, z0, z1 - 1);
		// кухня: вогнище під комином, над ним — цегляний кап
		int hx = hearthX(g, d);
		if (hx >= x0) {
			b.set(hx, 1, z1, Builder.facing(s(Blocks.SMOKER), NORTH));
			b.set(hx, 2, z1, s(Blocks.BRICKS));
			b.set(hx, 3, z1 - 1, Builder.stairs(s(Blocks.BRICK_STAIRS), NORTH, true));
		}
		rm.along(z1, 4, Builder.facing(s(DecorBlocks.MYSNYK), NORTH), s(Blocks.BARREL), net.mcreator.mythologyolenchik.decor.Retired.pot(),
				g.tier == 2 ? Builder.facing(s(DecorBlocks.MIDNYI_POSUD), NORTH) : s(Blocks.CAULDRON));
		if (g.ground == G_WORKSHOP) {
			// майстерня на першому поверсі: верстак, точило, колоди, ковадло
			rm.along(z0 + 1, 3, s(Blocks.CRAFTING_TABLE), s(Blocks.GRINDSTONE), Builder.axis(s(Blocks.STRIPPED_SPRUCE_LOG), Direction.Axis.X));
			rm.along(z0 + 2, 3, s(Blocks.BARREL), s(Blocks.SMITHING_TABLE), Builder.facing(s(DecorBlocks.PRYADKA), NORTH));
			return;
		}
		int[] t = rm.table(z0, z1 - 1, Builder.facing(s(DecorBlocks.STIL), NORTH));
		if (t != null && g.tier == 2)
			b.set(t[0], 2, t[1], s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
		// під боковою стіною — скрині й книжки, прядка; у бідних — балія й мішок
		int sx = t != null && t[0] <= (x0 + w - 2) / 2 ? w - 2 : x0;
		Direction in = sx == x0 ? EAST : WEST;
		for (int z = z0 + 1; z < z1 - 1; z++) {
			BlockState st = switch (g.tier) {
				case 2 -> z % 2 == 0 ? s(Blocks.BOOKSHELF) : Builder.facing(s(ua ? DecorBlocks.SKRYNIA : Blocks.CHEST), in);
				case 1 -> z % 2 == 0 ? Builder.facing(s(ua ? DecorBlocks.SKRYNIA : Blocks.CHEST), in) : Builder.facing(s(DecorBlocks.PRYADKA), in);
				default -> z % 2 == 0 ? s(DecorBlocks.BALIA) : s(MillMechanisms.FLOUR_SACK);
			};
			// домашнє ремесло: верстат господаря (ткацький чи кроїльний) і прядка господині — справжні робочі місця
			if (z == z0 + 1) {
				net.minecraft.world.level.block.Block wb = CityPeople.station(craft, false);
				st = wb == DecorBlocks.KROSNA ? Builder.facing(s(wb), in) : s(wb);
			} else if (z == z0 + 2)
				st = Builder.facing(s(DecorBlocks.PRYADKA), in);
			rm.put(sx, z, st);
		}
		if (ua)
			rm.icon(x0, z0 + 1, EAST); // покуть
	}

	/** Чи клітинка поверху k зайнята сходами / виходом зі сходів (там нічого не ставимо). */
	static boolean stairCell(Geo g, int w, int k, int F, int x, int z) {
		if (k + 1 < F && x == up(w, k) && z >= g.flightZ(k) - 1 && z <= g.flightZ(k) + g.fh)
			return true;
		return k >= 1 && x == up(w, k - 1) && z >= g.flightZ(k - 1) - 1 && z <= g.flightZ(k - 1) + g.fh;
	}

	/** Чи на поверсі k — світлиця (бельетаж заможного дому), а не спальня. */
	private static boolean parlour(Geo g, int k) {
		return k == 1 && g.floors >= 3 && g.tier >= 1;
	}

	/** Де на поверсі k стоять ліжка (x ніг; ліжко від z = d-3 до d-2, головою до задньої стіни). */
	static List<Integer> bedXs(Geo g, int w, int d, int k, int F) {
		List<Integer> r = new ArrayList<>();
		if (parlour(g, k))
			return r;
		int arrive = k >= 1 ? beside(w, k - 1) : -9; // поруч із виходом зі сходів — прохід
		for (int x = w - 2; x >= 1 && r.size() < 2; x--) {
			if (stairCell(g, w, k, F, x, d - 3) || stairCell(g, w, k, F, x, d - 2) || x == arrive)
				continue;
			r.add(x);
			x--; // прохід між ліжками
		}
		return r;
	}

	/**
	 * Верхні поверхи. Світлиця (бельетаж заможного дому): стіл зі стільцями, книжкові шафи й пюпітр під задньою стіною,
	 * прядка, килим, ікона. Спальня: ліжка головою до задньої стіни, скрині під вікнами, колиска, балія. Вільні: ряд перед
	 * ліжками (від виходу зі сходів) і стовпчик до наступного маршу.
	 */
	private static void upstairs(Builder b, Culture c, Geo g, int w, int d, int k, int F, RandomSource r) {
		boolean ua = c.ukrainian;
		Room rm = new Room(b, g, w, d, k, F, 1, 1);
		int y = rm.y;
		rm.row(d - 4);
		rm.col(beside(w, k), 1, d - 4);
		rm.col(beside(w, k - 1), d - 4, d - 2);
		BlockState chest = Builder.facing(s(ua ? DecorBlocks.SKRYNIA : Blocks.CHEST), SOUTH);
		BlockState rug = Builder.facing(s(DecorBlocks.KYLYM), NORTH);
		if (parlour(g, k)) {
			int[] t = rm.table(1, d - 4, Builder.facing(s(DecorBlocks.STIL), NORTH));
			if (t != null && g.tier == 2)
				b.set(t[0], y + 1, t[1], s(Blocks.CANDLE).setValue(BlockStateProperties.LIT, true));
			rm.along(d - 2, 4, s(Blocks.BOOKSHELF), g.tier == 2 ? Builder.facing(s(DecorBlocks.MIDNYI_POSUD), NORTH) : s(Blocks.BOOKSHELF), s(Blocks.BOOKSHELF),
					Builder.facing(s(Blocks.LECTERN), NORTH));
			rm.along(d - 3, 2, Builder.facing(s(DecorBlocks.PRYADKA), NORTH), chest);
			for (int z = 1; z < d - 4; z++)
				if (rm.free(w / 2, z) && b.get(w / 2, y - 1, z).isSolid())
					Buildings.carpet(b, w / 2, y, z, rug);
			if (ua)
				rm.icon(1, 1, SOUTH);
			return;
		}
		BlockState[] beds = {s(Blocks.RED_BED), s(Blocks.WHITE_BED), s(Blocks.BLUE_BED), s(Blocks.GREEN_BED)};
		for (int x : bedXs(g, w, d, k, F))
			b.bed(x, y, d - 3, beds[(x + k) % beds.length], SOUTH);
		// під вікнами — скрині з одягом (у бідних — ще й мішок), колиска — на горішньому поверсі
		rm.along(1, 2, chest, g.tier == 0 ? s(MillMechanisms.FLOUR_SACK) : s(Blocks.BARREL));
		if (k == F - 1)
			rm.along(2, 1, s(DecorBlocks.KOLYSKA));
		rm.along(3, 1, s(DecorBlocks.BALIA));
		int cx = w / 2;
		if (rm.free(cx, 2))
			Buildings.carpet(b, cx, y, 2, rug);
		if (ua)
			rm.icon(cx, 1, SOUTH);
	}

	/**
	 * Задній дворик: вимощений тими ж плитами, що й тротуар, низький мур із сусідами й позаду, світло на тилу і одна
	 * господарська «сцена» на дім — дровітня під дашком, білизна на мотузці, робочий куток із драбиною, ручний візок біля
	 * дощової діжки чи комора з сіном і ящиками. Прохід від тилу до муру лишається вільним.
	 */
	private static void backyard(Builder b, Culture c, int w, int d, int pd, BlockPos o, RandomSource r) {
		if (pd <= d)
			return;
		for (int x = 0; x < w; x++)
			for (int z = d; z < pd; z++) {
				BlockPos p = b.world(x, 0, z);
				b.set(x, 0, z, Buildings.cityPave(c, p.getX(), p.getZ(), 2, 0, 0, 1));
			}
		if (pd - d < 2)
			return;
		for (int z = d; z < pd; z++) {
			yardWall(b, 0, z, o);
			yardWall(b, w - 1, z, o);
		}
		for (int x = 1; x < w - 1; x++)
			yardWall(b, x, pd - 1, o);
		int x0 = 1, x1 = w - 2, zb = pd - 2, u = pd - 1 - d; // u — рядів між тилом і муром
		if (x1 - x0 < 2) {
			yardPut(b, x1, 1, zb, s(Blocks.BARREL));
			return;
		}
		BlockState lamp = net.mcreator.mythologyolenchik.decor.CityDecorBlocks.wallLamp(SOUTH);
		yardPut(b, w / 2, 3, d, lamp);
		int v = Math.floorMod(hash(o, 17), 5);
		if (v == 1 && u < 2)
			v = 0;
		switch (v) {
			case 0 -> { // дровітня: поліна в штабелі під дашком, колода-пеньок для рубання
				int xa = Math.max(x0 + 1, x1 - 3);
				for (int x = xa; x <= x1; x++) {
					yardPut(b, x, 1, zb, Builder.axis(s(Blocks.OAK_LOG), Direction.Axis.Z));
					yardPut(b, x, 2, zb, Builder.axis(s((x & 1) == 0 ? Blocks.OAK_LOG : Blocks.BIRCH_LOG), Direction.Axis.Z));
					yardPut(b, x, 3, zb, Builder.slab(s(Blocks.SPRUCE_SLAB), false));
					if (u >= 2)
						yardPut(b, x, 3, zb - 1, Builder.slab(s(Blocks.SPRUCE_SLAB), false));
				}
				if (u >= 2)
					for (int x : new int[] {xa, x1})
						for (int y = 1; y <= 2; y++)
							yardPut(b, x, y, zb - 1, s(Blocks.SPRUCE_FENCE));
				yardPut(b, x0, 1, zb, Builder.axis(s(Blocks.STRIPPED_OAK_LOG), Direction.Axis.Y));
			}
			case 1 -> { // білизна: два стовпи, мотузка-жердина, полотна; балія під муром
				int zl = d + (u + 1) / 2;
				for (int y = 1; y <= 3; y++) {
					yardPut(b, x0, y, zl, s(Blocks.SPRUCE_FENCE));
					yardPut(b, x1, y, zl, s(Blocks.SPRUCE_FENCE));
				}
				BlockState rail = s(Blocks.SPRUCE_FENCE).setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true);
				Block[] cloth = {Blocks.WHITE_WALL_BANNER, Blocks.LIGHT_GRAY_WALL_BANNER, Blocks.WHITE_WALL_BANNER, Blocks.LIGHT_BLUE_WALL_BANNER};
				for (int x = x0 + 1; x < x1; x++) {
					yardPut(b, x, 3, zl, rail);
					if (x % 3 != 0)
						yardPut(b, x, 2, zl + 1, Builder.facing(s(cloth[Math.floorMod(x + hash(o, 23), cloth.length)]), SOUTH));
				}
				yardPut(b, x1, 1, zb, s(DecorBlocks.BALIA));
			}
			case 2 -> { // робочий куток: верстак, точило, діжки, драбина під дах
				yardPut(b, x0, 1, zb, s(Blocks.CRAFTING_TABLE));
				yardPut(b, x0 + 1, 1, zb, Builder.facing(s(Blocks.GRINDSTONE), SOUTH));
				yardPut(b, x1, 1, zb, s(Blocks.BARREL));
				yardPut(b, x1, 2, zb, s(Blocks.BARREL));
				for (int y = 1; y <= 3; y++)
					yardPut(b, x1, y, d, Builder.facing(s(Blocks.LADDER), SOUTH));
			}
			case 3 -> { // ручний візок (справжній, з поклажею), дощова діжка під кутом тилу, компостник
				Buildings.handCart(b, x1 - 1, 1, zb, WEST);
				yardPut(b, x0, 1, d, s(Blocks.WATER_CAULDRON).setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
				yardPut(b, x0, 1, zb, s(Blocks.COMPOSTER));
			}
			default -> { // комора просто неба: сіно, ящики з городиною, мішки
				yardPut(b, x0, 1, zb, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
				yardPut(b, x0, 2, zb, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
				yardPut(b, x0 + 1, 1, zb, Builder.axis(s(Blocks.HAY_BLOCK), Direction.Axis.Y));
				yardPut(b, x1, 1, zb, Builder.facing(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.crate(hash(o, 29)), NORTH));
				yardPut(b, x1 - 1, 1, zb, Builder.facing(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.crate(hash(o, 29) + 1), NORTH));
				yardPut(b, x0 + 2, 1, zb, s(net.mcreator.mythologyolenchik.decor.CityDecorBlocks.SACK)); // мішок — на землі, не на ящику (висів у повітрі)
			}
		}
	}

	/** Межа двору: півтора блока каменю (де-не-де замшілого), плита зверху. */
	private static void yardWall(Builder b, int x, int z, BlockPos o) {
		if (!b.get(x, 1, z).isAir())
			return;
		BlockPos p = b.world(x, 0, z);
		b.set(x, 1, z, s(Buildings.noise(p.getX(), p.getZ(), 37) % 5 == 0 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS));
		if (b.get(x, 2, z).isAir())
			b.set(x, 2, z, Builder.slab(s(Blocks.STONE_BRICK_SLAB), false));
	}

	private static void yardPut(Builder b, int x, int y, int z, BlockState st) {
		if (b.get(x, y, z).isAir())
			b.set(x, y, z, st);
	}

	// ------------------------------------------------------------------ для мешканців

	/** Скільки поверхів у цьому будинку (за записом ділянки). */
	static int floorsOf(SettlementData.Building b) {
		return geo(b).floors;
	}

	/** Висота стін (до карниза) над підлогою. */
	static int eaveOf(SettlementData.Building b) {
		return geo(b).eave();
	}

	/** Де спить: ліжка на верхньому поверсі, а як ліжок замало — біля них. */
	static BlockPos bed(SettlementData.Building b, int slot) {
		Geo g = geo(b);
		int F = g.floors;
		int k = F >= 2 ? F - 1 : 0;
		List<Integer> xs = bedXs(g, b.w(), b.d(), k, F);
		int x = xs.isEmpty() ? Math.max(1, b.w() / 2) : xs.get(slot % xs.size());
		return b.local(x, g.fh * k + 1, b.d() - 3);
	}

	/** Посеред першого поверху, біля входу. */
	static BlockPos inside(SettlementData.Building b) {
		Geo g = geo(b);
		return b.local(g.ground == G_GATE ? Math.max(g.gateX + 3, b.w() / 2) : b.w() / 2, 1, 1 + g.front);
	}
}
