package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Holder;

import net.mcreator.mythologyolenchik.decor.DecorBlocks;

import javax.annotation.Nullable;

/**
 * Народи, що живуть у селищах. Від народу залежить, з чого будують хати, який дах, паркан, святиня,
 * як звуть селища й жителів. Народ вибирається за біомом у центрі селища.
 */
public enum Culture {
	NADDNIPRO("naddnipro", "Наддніпрянське село", Roof.HIP, Shrine.BAROQUE, true),
	POLISSIA("polissia", "Поліське село", Roof.GABLE, Shrine.LOG, true),
	HUTSUL("hutsul", "Гуцульське село", Roof.STEEP, Shrine.CROSS, true),
	PODILLIA("podillia", "Подільське село", Roof.HIP, Shrine.STONE, true),
	STEP("step", "Степовий хутір", Roof.HIP, Shrine.SMALL, true),
	TATAR("tatar", "Кримськотатарське село", Roof.FLAT, Shrine.MOSQUE, false),
	NORD("nord", "Північне село", Roof.TURF, Shrine.STAVE, false),
	PODUNAVYA("podunavya", "Рибальське село Подунав'я", Roof.HIP, Shrine.SMALL, true);

	public enum Roof {
		HIP, GABLE, STEEP, FLAT, TURF
	}

	public enum Shrine {
		BAROQUE, LOG, CROSS, STONE, SMALL, MOSQUE, STAVE
	}

	public final String id, title;
	public final Roof roof;
	public final Shrine shrine;
	/** Українське село: піч-мазанка, рушники на покуті, призьба. */
	public final boolean ukrainian;
	@Nullable
	private Palette palette;

	Culture(String id, String title, Roof roof, Shrine shrine, boolean ukrainian) {
		this.id = id;
		this.title = title;
		this.roof = roof;
		this.shrine = shrine;
		this.ukrainian = ukrainian;
	}

	public static Culture byId(String id) {
		for (Culture c : values())
			if (c.id.equals(id))
				return c;
		return NADDNIPRO;
	}

	/** Який народ живе в цьому біомі (null — тут селищ нема). */
	@Nullable
	public static Culture forBiome(Holder<Biome> b) {
		if (b.is(Biomes.SNOWY_PLAINS) || b.is(Biomes.SNOWY_TAIGA) || b.is(Biomes.ICE_SPIKES))
			return NORD;
		if (b.is(Biomes.TAIGA) || b.is(Biomes.OLD_GROWTH_PINE_TAIGA) || b.is(Biomes.OLD_GROWTH_SPRUCE_TAIGA) || b.is(Biomes.MEADOW) || b.is(Biomes.WINDSWEPT_FOREST)
				|| b.is(Biomes.WINDSWEPT_HILLS))
			return HUTSUL;
		if (b.is(Biomes.FOREST) || b.is(Biomes.BIRCH_FOREST) || b.is(Biomes.OLD_GROWTH_BIRCH_FOREST) || b.is(Biomes.DARK_FOREST) || b.is(Biomes.SWAMP))
			return POLISSIA;
		if (b.is(Biomes.FLOWER_FOREST) || b.is(Biomes.CHERRY_GROVE))
			return PODILLIA;
		if (b.is(Biomes.PLAINS) || b.is(Biomes.SUNFLOWER_PLAINS))
			return NADDNIPRO;
		if (b.is(Biomes.SAVANNA) || b.is(Biomes.SAVANNA_PLATEAU) || b.is(Biomes.WINDSWEPT_SAVANNA))
			return STEP;
		if (b.is(Biomes.DESERT) || b.is(Biomes.BADLANDS) || b.is(Biomes.WOODED_BADLANDS))
			return TATAR;
		if (b.is(Biomes.BEACH) || b.is(Biomes.MANGROVE_SWAMP) || b.is(Biomes.RIVER))
			return PODUNAVYA;
		return null;
	}

	/** Матеріали народу. Береться ліниво, бо блоки мода реєструються пізніше за enum. */
	public Palette palette() {
		if (palette == null)
			palette = makePalette();
		if (CITY.get()) {
			if (cityPalette == null)
				cityPalette = makeCityPalette();
			return cityPalette;
		}
		return palette;
	}

	/**
	 * Поки будується міська ділянка (корчма, кузня, храм…), будівничі беруть міську палітру: стіни й стовпи кам'яні, дах
	 * черепичний, двір вимощений. Так сільські будівлі в місті не стоять дерев'яними й солом'яними.
	 */
	public static final ThreadLocal<Boolean> CITY = ThreadLocal.withInitial(() -> false);
	private Palette cityPalette;

	private Palette makeCityPalette() {
		Palette p = palette.copy();
		boolean sand = this == TATAR;
		p.wall = s(sand ? Blocks.SMOOTH_SANDSTONE : Blocks.STONE_BRICKS);
		p.gable = p.wall;
		p.shrineWall = p.wall;
		p.post = s(sand ? Blocks.CUT_SANDSTONE : Blocks.POLISHED_ANDESITE);
		p.log = p.post;
		p.planks = s(sand ? Blocks.SMOOTH_SANDSTONE : Blocks.STONE_BRICKS);
		p.foundation = s(Blocks.COBBLESTONE);
		p.roofStairs = s(DecorBlocks.CLAY_TILES_STAIRS);
		p.roofFull = s(DecorBlocks.CLAY_TILES);
		p.roofSlab = s(DecorBlocks.CLAY_TILES_SLAB);
		p.path = s(Blocks.POLISHED_ANDESITE);
		p.yard = s(sand ? Blocks.SANDSTONE : Blocks.COBBLESTONE);
		p.plaza = s(sand ? Blocks.CUT_SANDSTONE : Blocks.STONE_BRICKS);
		p.prizba = null;
		p.stripe = null;
		p.logWalls = false;
		return p;
	}

	private static BlockState s(Block b) {
		return b.defaultBlockState();
	}

	private Palette makePalette() {
		Palette p = new Palette();
		// типові значення — переписуються нижче
		p.floor = s(Blocks.OAK_PLANKS);
		p.foundation = s(Blocks.COBBLESTONE);
		p.window = s(Blocks.GLASS_PANE);
		p.path = s(Blocks.DIRT_PATH);
		p.plaza = s(Blocks.COARSE_DIRT);
		p.yard = s(Blocks.GRASS_BLOCK);
		p.planks = s(Blocks.OAK_PLANKS);
		p.planksStairs = s(Blocks.OAK_STAIRS);
		p.planksSlab = s(Blocks.OAK_SLAB);
		p.log = s(Blocks.OAK_LOG);
		p.stove = s(Blocks.CALCITE);
		p.bed = s(Blocks.RED_BED);
		p.carpet = s(Blocks.RED_CARPET);
		p.towel = 0;
		p.leaves = s(Blocks.CHERRY_LEAVES);
		switch (this) {
			case NADDNIPRO -> {
				p.wall = s(DecorBlocks.MAZANKA);
				p.stripe = s(Blocks.LIGHT_BLUE_TERRACOTTA);
				p.post = p.wall;
				p.stove = s(DecorBlocks.PICH);
				p.floor = s(Blocks.PACKED_MUD);
				p.foundation = s(Blocks.MUD_BRICKS);
				thatch(p);
				p.fence = s(SettlementContent.wattle);
				p.gate = s(SettlementContent.wattleGate);
				p.door = s(Blocks.OAK_DOOR);
				p.shutter = s(Blocks.SPRUCE_TRAPDOOR);
				p.prizba = s(Blocks.MUD_BRICK_SLAB);
				p.shrineWall = s(Blocks.CALCITE);
				p.dome = s(Blocks.WAXED_OXIDIZED_CUT_COPPER);
			}
			case POLISSIA -> {
				p.wall = s(Blocks.OAK_LOG);
				p.logWalls = true;
				p.post = s(Blocks.STRIPPED_OAK_LOG);
				p.floor = s(Blocks.SPRUCE_PLANKS);
				reed(p);
				p.gable = s(Blocks.SPRUCE_PLANKS);
				p.fence = s(DecorBlocks.POLE_FENCE);
				p.gate = s(DecorBlocks.POLE_GATE);
				p.stove = s(DecorBlocks.PICH);
				p.door = s(Blocks.SPRUCE_DOOR);
				p.shutter = s(Blocks.SPRUCE_TRAPDOOR);
				p.planks = s(Blocks.SPRUCE_PLANKS);
				p.planksStairs = s(Blocks.SPRUCE_STAIRS);
				p.planksSlab = s(Blocks.SPRUCE_SLAB);
				p.log = s(Blocks.OAK_LOG);
				p.shrineWall = s(Blocks.OAK_LOG);
				p.dome = s(Blocks.DARK_OAK_PLANKS);
				p.bed = s(Blocks.WHITE_BED);
				p.leaves = s(Blocks.OAK_LEAVES);
			}
			case HUTSUL -> {
				p.wall = s(Blocks.SPRUCE_LOG);
				p.logWalls = true;
				p.post = s(Blocks.STRIPPED_SPRUCE_LOG);
				p.floor = s(Blocks.SPRUCE_PLANKS);
				p.roofStairs = s(DecorBlocks.SHINGLES_STAIRS);
				p.roofFull = s(DecorBlocks.SHINGLES);
				p.roofSlab = s(DecorBlocks.SHINGLES_SLAB);
				p.gable = s(Blocks.SPRUCE_PLANKS);
				p.fence = s(DecorBlocks.PALISADE);
				p.gate = s(Blocks.SPRUCE_FENCE_GATE); // ворота ґражди прибрано (ТЗ VI.4)
				p.door = s(Blocks.SPRUCE_DOOR);
				p.shutter = s(Blocks.SPRUCE_TRAPDOOR);
				p.planks = s(Blocks.SPRUCE_PLANKS);
				p.planksStairs = s(Blocks.SPRUCE_STAIRS);
				p.planksSlab = s(Blocks.SPRUCE_SLAB);
				p.log = s(Blocks.SPRUCE_LOG);
				p.stove = s(DecorBlocks.PICH);
				p.path = s(Blocks.GRAVEL);
				p.plaza = s(Blocks.GRAVEL);
				p.shrineWall = s(Blocks.SPRUCE_PLANKS);
				p.dome = s(Blocks.DARK_OAK_PLANKS);
				p.bed = s(Blocks.ORANGE_BED);
				p.carpet = s(Blocks.ORANGE_CARPET);
				p.towel = 4;
				p.leaves = null;
			}
			case PODILLIA -> {
				p.wall = s(DecorBlocks.MAZANKA);
				p.stripe = s(DecorBlocks.PAINTED_WALL);
				p.post = s(Blocks.POLISHED_DIORITE);
				p.stove = s(DecorBlocks.PICH);
				p.floor = s(Blocks.BIRCH_PLANKS);
				p.roofStairs = s(DecorBlocks.CLAY_TILES_STAIRS);
				p.roofFull = s(DecorBlocks.CLAY_TILES);
				p.roofSlab = s(DecorBlocks.CLAY_TILES_SLAB);
				p.fence = s(DecorBlocks.FIELDSTONE_WALL);
				p.gate = s(SettlementContent.wattleGate);
				p.door = s(Blocks.BIRCH_DOOR);
				p.shutter = s(Blocks.BIRCH_TRAPDOOR);
				p.planks = s(Blocks.BIRCH_PLANKS);
				p.planksStairs = s(Blocks.BIRCH_STAIRS);
				p.planksSlab = s(Blocks.BIRCH_SLAB);
				p.log = s(Blocks.BIRCH_LOG);
				p.path = s(Blocks.GRAVEL);
				p.plaza = s(Blocks.COBBLESTONE);
				p.shrineWall = s(Blocks.CALCITE);
				p.dome = s(Blocks.WAXED_WEATHERED_CUT_COPPER);
				p.towel = 2;
			}
			case STEP -> {
				p.wall = s(DecorBlocks.SAMAN);
				p.stripe = s(DecorBlocks.MAZANKA_BLUE);
				p.post = p.wall;
				p.floor = s(Blocks.PACKED_MUD);
				p.foundation = s(Blocks.PACKED_MUD);
				p.stove = s(DecorBlocks.PICH);
				reed(p);
				p.fence = s(SettlementContent.wattle);
				p.gate = s(SettlementContent.wattleGate);
				p.door = s(Blocks.OAK_DOOR);
				p.shutter = s(Blocks.OAK_TRAPDOOR);
				p.prizba = s(Blocks.MUD_BRICK_SLAB);
				p.shrineWall = s(Blocks.CALCITE);
				p.dome = s(Blocks.LIGHT_BLUE_CONCRETE);
				p.leaves = s(Blocks.OAK_LEAVES);
			}
			case TATAR -> {
				p.wall = s(Blocks.SMOOTH_SANDSTONE);
				p.stripe = s(Blocks.CUT_SANDSTONE);
				p.post = s(Blocks.STRIPPED_DARK_OAK_LOG);
				p.floor = s(Blocks.DARK_OAK_PLANKS);
				p.foundation = s(Blocks.SANDSTONE);
				p.roofStairs = s(Blocks.SMOOTH_SANDSTONE_STAIRS);
				p.roofFull = s(Blocks.SMOOTH_SANDSTONE);
				p.roofSlab = s(Blocks.SMOOTH_SANDSTONE_SLAB);
				p.fence = s(DecorBlocks.FIELDSTONE_WALL);
				p.gate = s(Blocks.DARK_OAK_FENCE_GATE);
				p.door = s(Blocks.DARK_OAK_DOOR);
				p.shutter = s(Blocks.DARK_OAK_TRAPDOOR);
				p.planks = s(Blocks.DARK_OAK_PLANKS);
				p.planksStairs = s(Blocks.DARK_OAK_STAIRS);
				p.planksSlab = s(Blocks.DARK_OAK_SLAB);
				p.log = s(Blocks.DARK_OAK_LOG);
				p.stove = s(Blocks.SMOKER);
				p.path = s(Blocks.COARSE_DIRT);
				p.plaza = s(Blocks.SMOOTH_SANDSTONE);
				p.yard = s(Blocks.SAND);
				p.shrineWall = s(Blocks.CUT_SANDSTONE);
				p.dome = s(Blocks.WAXED_OXIDIZED_CUT_COPPER);
				p.towel = -1;
				p.leaves = s(Blocks.OAK_LEAVES);
			}
			case NORD -> {
				p.wall = s(Blocks.DARK_OAK_LOG);
				p.logWalls = true;
				p.post = s(Blocks.STRIPPED_DARK_OAK_LOG);
				p.floor = s(Blocks.SPRUCE_PLANKS);
				p.roofStairs = s(DecorBlocks.TURF_ROOF_STAIRS);
				p.roofFull = s(DecorBlocks.TURF_ROOF);
				p.roofSlab = s(DecorBlocks.TURF_ROOF_SLAB);
				p.gable = s(Blocks.DARK_OAK_PLANKS);
				p.fence = s(DecorBlocks.POLE_FENCE);
				p.gate = s(DecorBlocks.POLE_GATE);
				p.door = s(Blocks.DARK_OAK_DOOR);
				p.shutter = s(Blocks.DARK_OAK_TRAPDOOR);
				p.planks = s(Blocks.SPRUCE_PLANKS);
				p.planksStairs = s(Blocks.SPRUCE_STAIRS);
				p.planksSlab = s(Blocks.SPRUCE_SLAB);
				p.log = s(Blocks.DARK_OAK_LOG);
				p.stove = s(Blocks.COBBLESTONE);
				p.path = s(Blocks.GRAVEL);
				p.plaza = s(Blocks.COBBLESTONE);
				p.shrineWall = s(Blocks.DARK_OAK_PLANKS);
				p.dome = s(Blocks.DARK_OAK_PLANKS);
				p.bed = s(Blocks.BLUE_BED);
				p.carpet = s(Blocks.BLUE_CARPET);
				p.towel = -1;
				p.leaves = null;
			}
		}
		if (this == PODUNAVYA) {
			// хати на палях, сині мазанки під очеретом, дерев'яні кладки замість доріг
			p.wall = s(DecorBlocks.MAZANKA_BLUE);
			p.stripe = s(DecorBlocks.MAZANKA);
			p.post = s(DecorBlocks.MAZANKA);
			p.floor = s(Blocks.SPRUCE_PLANKS);
			p.foundation = s(Blocks.STRIPPED_OAK_LOG);
			reed(p);
			p.gable = s(Blocks.SPRUCE_PLANKS);
			p.fence = s(DecorBlocks.POLE_FENCE);
			p.gate = s(DecorBlocks.POLE_GATE);
			p.door = s(Blocks.SPRUCE_DOOR);
			p.shutter = s(Blocks.SPRUCE_TRAPDOOR);
			p.prizba = s(Blocks.SPRUCE_SLAB);
			p.planks = s(Blocks.SPRUCE_PLANKS);
			p.planksStairs = s(Blocks.SPRUCE_STAIRS);
			p.planksSlab = s(Blocks.SPRUCE_SLAB);
			p.log = s(Blocks.OAK_LOG);
			p.stove = s(DecorBlocks.PICH);
			p.path = s(Blocks.SPRUCE_PLANKS);
			p.plaza = s(Blocks.SAND);
			p.shrineWall = s(DecorBlocks.MAZANKA);
			p.dome = s(Blocks.LIGHT_BLUE_CONCRETE);
			p.bed = s(Blocks.BLUE_BED);
			p.carpet = s(Blocks.BLUE_CARPET);
			p.towel = 1;
			p.leaves = s(Blocks.OAK_LEAVES);
		}
		if (p.gable == null)
			p.gable = p.wall;
		return p;
	}

	private static void reed(Palette p) {
		p.roofStairs = s(DecorBlocks.REED_THATCH_STAIRS);
		p.roofFull = s(DecorBlocks.REED_THATCH);
		p.roofSlab = s(DecorBlocks.REED_THATCH_SLAB);
	}

	private static void thatch(Palette p) {
		p.roofStairs = s(SettlementContent.thatchStairs);
		p.roofFull = s(SettlementContent.thatch);
		p.roofSlab = s(SettlementContent.thatchSlab);
	}

	/** Матеріали одного народу. Поля, що можуть бути null: stripe, prizba, shutter, leaves. */
	public static final class Palette {
		public BlockState wall, post, floor, foundation, roofStairs, roofFull, roofSlab, gable, fence, gate, door, window, path, plaza, yard;
		public BlockState planks, planksStairs, planksSlab, log, stove, shrineWall, dome, bed, carpet;
		@Nullable
		public BlockState stripe, prizba, shutter, leaves;
		/** Стіни-зруб: колоди лежать уздовж стіни. */
		public boolean logWalls;
		/** Індекс рушника (TowelBlock.IDS) або -1. */
		public int towel;

		/** Копія, щоб вид хати міг замінити кілька матеріалів, не чіпаючи народної палітри. */
		public Palette copy() {
			Palette p = new Palette();
			p.wall = wall; p.post = post; p.floor = floor; p.foundation = foundation; p.roofStairs = roofStairs; p.roofFull = roofFull; p.roofSlab = roofSlab;
			p.gable = gable; p.fence = fence; p.gate = gate; p.door = door; p.window = window; p.path = path; p.plaza = plaza; p.yard = yard;
			p.planks = planks; p.planksStairs = planksStairs; p.planksSlab = planksSlab; p.log = log; p.stove = stove; p.shrineWall = shrineWall;
			p.dome = dome; p.bed = bed; p.carpet = carpet; p.stripe = stripe; p.prizba = prizba; p.shutter = shutter; p.leaves = leaves;
			p.logWalls = logWalls; p.towel = towel;
			return p;
		}
	}
}
