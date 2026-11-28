package net.mcreator.mythologyolenchik.decor;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;

/**
 * Міський вуличний декор (написано вручну, окремо від згенерованого DecorBlocks): кований ліхтар на стовпі (цоколь,
 * стовп, голова), настінний ліхтар на кронштейні, кам'яна відбійна тумба, кам'яна лава. Моделі й текстури —
 * blockbench/city_decor_gen.py.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class CityDecorBlocks {
	public static Block LAMP_BASE, LAMP_POST, LAMP_HEAD, STONE_BENCH, KERB;
	/** Вуличне життя: гірлянда, ящики з городиною, мішок, віз (колесо й голоблі), смугасті маркізи. */
	public static Block BUNTING, SACK, AWNING_RED, AWNING_BLUE, AWNING_GREEN, AWNING_YELLOW;
	public static Block[] AWNINGS;
	/** Ящик для харчів (9 гнізд, видно вміст) та храмова ікона на 16 сюжетів. */
	public static Block FOOD_CRATE, HOLY_ICON, FOUNTAIN_STATUE;
	public static net.minecraft.world.level.block.entity.BlockEntityType<FoodCrateBlockEntity> FOOD_CRATE_ENTITY;
	/** Декор за довідником: афіші, вивіски ремесел на кронштейнах, ринви, ґрати, таблички, дашки, ніші, фонтанчики, коновʼязі, тумби, крам. */
	public static Block[] POSTERS, SIGNS;
	public static Block DRAINPIPE, DRAINPIPE_SHOE, WINDOW_GRILLE, DOOR_CANOPY, WALL_NICHE, WALL_FOUNTAIN, HITCHING_POST, BIRD_CAGE,
			BREAD_TRAY, APOTHECARY_JARS, CLOTH_BOLTS, STOOL, GUTTER_GRATE;
	public static final String[] POSTER_IDS = {"theatre", "fair", "wanted", "lost_cat", "guild", "ship"};
	public static final String[] SIGN_IDS = {"bread", "boot", "mug", "bottle", "scissors", "pot", "book", "anvil"};
	private static final java.util.List<String> MORE_IDS = new java.util.ArrayList<>();
	private static final java.util.List<Block> MORE = new java.util.ArrayList<>();
	private static final java.util.List<Item> EXTRA = new java.util.ArrayList<>();
	public static Item LAMP_BASE_ITEM, LAMP_POST_ITEM, LAMP_HEAD_ITEM, STONE_BENCH_ITEM, KERB_ITEM;

	private CityDecorBlocks() {
	}

	/** Ліхтар на кронштейні до стіни (колишній окремий «настінний ліхтар» тепер — вуличний ліхтар, повішений на стіну). */
	public static net.minecraft.world.level.block.state.BlockState wallLamp(net.minecraft.core.Direction facing) {
		return MountedLanternBlock.wall(facing);
	}

	/** Ящик для харчів із міського ринку: вміст (i — яблука, морква, буряк і картопля, усячина) наповниться сам. */
	public static net.minecraft.world.level.block.state.BlockState crate(int i) {
		return FOOD_CRATE.defaultBlockState().setValue(FoodCrateBlock.GOODS, 1 + Math.floorMod(i, 4));
	}

	private static ResourceLocation id(String p) {
		return new ResourceLocation("mythology_olenchik", p);
	}

	private static Properties iron() {
		return Properties.of().mapColor(MapColor.COLOR_BLACK).strength(3.0F, 6.0F).sound(SoundType.LANTERN).requiresCorrectToolForDrops().noOcclusion();
	}

	private static Properties stone() {
		return Properties.of().mapColor(MapColor.STONE).strength(1.5F, 6.0F).sound(SoundType.STONE).requiresCorrectToolForDrops().noOcclusion();
	}

	private static Properties wood() {
		return Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD).noOcclusion();
	}

	private static Properties paper() {
		return Properties.of().mapColor(MapColor.WOOL).strength(0.2F).sound(SoundType.WOOL).noOcclusion().noCollission();
	}

	private static Block more(RegisterEvent.RegisterHelper<Block> h, String name, Block b) {
		h.register(id(name), b);
		MORE_IDS.add(name);
		MORE.add(b);
		return b;
	}

	private static Properties cloth() {
		return Properties.of().mapColor(MapColor.WOOL).strength(0.5F).sound(SoundType.WOOL).noOcclusion().noCollission();
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> {
			h.register(id("lamp_base"), LAMP_BASE = new DecorBlock(iron(), 0, 0, new double[][] {{4, 0, 4, 12, 3, 12}, {5, 3, 5, 11, 5, 11}, {7, 5, 7, 9, 16, 9}}));
			h.register(id("lamp_post"), LAMP_POST = new DecorBlock(iron(), 0, 0, new double[][] {{7, 0, 7, 9, 16, 9}}));
			h.register(id("lamp_head"), LAMP_HEAD = new MountedLanternBlock(iron().lightLevel(s -> 15)));
			h.register(id("stone_bench"), STONE_BENCH = new DecorBlock(stone(), DecorBlock.SEAT, 0.5, new double[][] {{0, 6, 3, 16, 8, 13}, {1, 0, 4, 4, 6, 12}, {12, 0, 4, 15, 6, 12}}));
			// бордюр: кам'яна смуга з боку тротуару (позаду), перед — до проїзду
			h.register(id("kerb"), KERB = new DecorBlock(stone(), 0, 0, new double[][] {{0, 0, 13, 16, 3, 16}}));
			h.register(id("bunting"), BUNTING = new DecorBlock(cloth(), 0, 0, new double[][] {{0, 9, 7, 16, 16, 9}}));
			h.register(id("sack"), SACK = new Portable.SackBlock(wood().sound(SoundType.WOOL), new double[][] {{3, 0, 3, 13, 11, 13}}));
			double[][] aw = {{0, 5, 0, 16, 9, 4}, {0, 9, 4, 16, 12, 16}, {0, 4, 14, 2, 12, 16}, {14, 4, 14, 16, 12, 16}};
			h.register(id("awning_red"), AWNING_RED = new DecorBlock(cloth(), 0, 0, aw));
			h.register(id("awning_blue"), AWNING_BLUE = new DecorBlock(cloth(), 0, 0, aw));
			h.register(id("awning_green"), AWNING_GREEN = new DecorBlock(cloth(), 0, 0, aw));
			h.register(id("awning_yellow"), AWNING_YELLOW = new DecorBlock(cloth(), 0, 0, aw));
			POSTERS = new Block[POSTER_IDS.length];
			for (int i = 0; i < POSTERS.length; i++)
				POSTERS[i] = more(h, "poster_" + POSTER_IDS[i], new DecorBlock(paper(), 0, 0, new double[][] {{1, 1, 15, 15, 15, 16}}));
			SIGNS = new Block[SIGN_IDS.length];
			for (int i = 0; i < SIGNS.length; i++)
				SIGNS[i] = more(h, "sign_" + SIGN_IDS[i], new DecorBlock(wood().noCollission(), 0, 0, new double[][] {{7, 2, 0, 9, 15, 16}}));
			DRAINPIPE = more(h, "drainpipe", new DecorBlock(iron(), 0, 0, new double[][] {{5.5, 0, 11.5, 10.5, 16, 16}}));
			DRAINPIPE_SHOE = more(h, "drainpipe_shoe", new DecorBlock(iron(), 0, 0, new double[][] {{6, 1, 8, 10, 16, 16}}));
			WINDOW_GRILLE = more(h, "window_grille", new DecorBlock(iron(), 0, 0, new double[][] {{0, 0, 14.5, 16, 16, 15.5}}));
			DOOR_CANOPY = more(h, "door_canopy", new DecorBlock(wood().noCollission(), 0, 0, new double[][] {{0, 8, 3, 16, 16, 16}}));
			WALL_NICHE = more(h, "wall_niche", new DecorBlock(stone().lightLevel(s -> 8), 0, 0, new double[][] {{2.5, 1, 11, 13.5, 15, 16}}));
			WALL_FOUNTAIN = more(h, "wall_fountain", new FountainBlock(stone(), new double[][] {{2, 0, 8, 14, 6, 16}, {3, 6, 13, 13, 16, 16}}));
			HITCHING_POST = more(h, "hitching_post", new DecorBlock(wood(), 0, 0, new double[][] {{0, 0, 7, 16, 11, 9}}));
			BIRD_CAGE = more(h, "bird_cage", new CageBlock(wood()));
			BREAD_TRAY = more(h, "bread_tray", new Holds.DisplayBlock(wood(), new double[][] {{1, 0, 2, 15, 1.5, 14}}));
			APOTHECARY_JARS = more(h, "apothecary_jars", new Clusters.JarsBlock(stone().sound(SoundType.GLASS)));
			CLOTH_BOLTS = more(h, "cloth_bolts", Clusters.bolts(wood().sound(SoundType.WOOL)));
			STOOL = more(h, "stool", new DecorBlock(wood(), DecorBlock.SEAT, 0.45, new double[][] {{4, 0, 4, 12, 7.5, 12}}));
			GUTTER_GRATE = more(h, "gutter_grate", new DecorBlock(iron().noCollission(), 0, 0, new double[][] {{2, 0, 2, 14, 0.5, 14}}));
			FOOD_CRATE = more(h, "food_crate", new FoodCrateBlock(wood()));
			HOLY_ICON = more(h, "holy_icon", new HolyIconBlock(Properties.of().mapColor(MapColor.GOLD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava()));
			FOUNTAIN_STATUE = more(h, "fountain_statue", new DecorBlock(stone().sound(SoundType.METAL), 0, 0, new double[][] {{3, 0, 3, 13, 16, 13}}));
			AWNINGS = new Block[] {AWNING_RED, AWNING_BLUE, AWNING_GREEN, AWNING_YELLOW};
		});
		event.register(Registries.BLOCK_ENTITY_TYPE, h -> h.register(id("food_crate"),
				FOOD_CRATE_ENTITY = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(FoodCrateBlockEntity::new, FOOD_CRATE).build(null)));
		event.register(Registries.ITEM, h -> {
			h.register(id("lamp_base"), LAMP_BASE_ITEM = new BlockItem(LAMP_BASE, new Item.Properties()));
			h.register(id("lamp_post"), LAMP_POST_ITEM = new BlockItem(LAMP_POST, new Item.Properties()));
			h.register(id("lamp_head"), LAMP_HEAD_ITEM = new BlockItem(LAMP_HEAD, new Item.Properties()));
			h.register(id("stone_bench"), STONE_BENCH_ITEM = new BlockItem(STONE_BENCH, new Item.Properties()));
			h.register(id("kerb"), KERB_ITEM = new BlockItem(KERB, new Item.Properties()));
			String[] ids = {"bunting", "sack", "awning_red", "awning_blue",
					"awning_green", "awning_yellow"};
			Block[] bs = {BUNTING, SACK, AWNING_RED, AWNING_BLUE, AWNING_GREEN, AWNING_YELLOW};
			for (int i = 0; i < ids.length; i++) {
				Item it = new BlockItem(bs[i], new Item.Properties());
				h.register(id(ids[i]), it);
				EXTRA.add(it);
			}
			for (int i = 0; i < MORE.size(); i++) {
				Item it = new BlockItem(MORE.get(i), new Item.Properties());
				h.register(id(MORE_IDS.get(i)), it);
				EXTRA.add(it);
			}
		});
	}

	@SubscribeEvent
	public static void tabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
			event.accept(LAMP_BASE_ITEM);
			event.accept(LAMP_POST_ITEM);
			event.accept(LAMP_HEAD_ITEM);
			event.accept(STONE_BENCH_ITEM);
			event.accept(KERB_ITEM);
			for (Item it : EXTRA)
				event.accept(it);
		}
	}
}
