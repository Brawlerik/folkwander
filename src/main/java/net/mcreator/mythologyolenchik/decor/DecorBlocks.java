package net.mcreator.mythologyolenchik.decor;

import net.minecraft.world.level.block.state.BlockState;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemNameBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BowlFoodItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;

/** ЗГЕНЕРОВАНО blockbench/decor_gen.py — не редагувати вручну. Нові блоки й предмети селищ. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class DecorBlocks {
	public static Block REED_THATCH, REED_THATCH_STAIRS, REED_THATCH_SLAB, SHINGLES, SHINGLES_STAIRS, SHINGLES_SLAB, TURF_ROOF, TURF_ROOF_STAIRS, TURF_ROOF_SLAB, CLAY_TILES, CLAY_TILES_STAIRS, CLAY_TILES_SLAB, SAMAN, MAZANKA, MAZANKA_BLUE, PAINTED_WALL, PICH, PICH_CHELO, FIELDSTONE, FIELDSTONE_WALL, PALISADE, POLE_FENCE, POLE_GATE, PERELAZ, LAVA, STIL, MYSNYK, SKRYNIA, BALIA, STUPA_DEREVIANA, KOROMYSLO, PRYADKA, KROSNA, KOLYSKA, VULYK, WINDMILL_SAILS, ZHURAVEL, KYLYM, KYLYM_BLUE, MANGAL, MIDNYI_POSUD, SOFRA, MINBAR, RIH, SHCHYT, SANI, LELECHE_HNIZDO, KHREST, ZOLOTYI_KHREST, SUSHYLKA, RYBALSKA_SITKA, STIH, KORYTO, PLUG, KAMIANA_BABA, CORN_CROP, SUNFLOWER_CROP, POPPY_CROP, TOBACCO_CROP, GRAPE_CROP, HOPS_CROP;
	public static Item REED_THATCH_ITEM, REED_THATCH_STAIRS_ITEM, REED_THATCH_SLAB_ITEM, SHINGLES_ITEM, SHINGLES_STAIRS_ITEM, SHINGLES_SLAB_ITEM, TURF_ROOF_ITEM, TURF_ROOF_STAIRS_ITEM, TURF_ROOF_SLAB_ITEM, CLAY_TILES_ITEM, CLAY_TILES_STAIRS_ITEM, CLAY_TILES_SLAB_ITEM, SAMAN_ITEM, MAZANKA_ITEM, MAZANKA_BLUE_ITEM, PAINTED_WALL_ITEM, PICH_ITEM, PICH_CHELO_ITEM, FIELDSTONE_ITEM, FIELDSTONE_WALL_ITEM, PALISADE_ITEM, POLE_FENCE_ITEM, POLE_GATE_ITEM, PERELAZ_ITEM, LAVA_ITEM, STIL_ITEM, MYSNYK_ITEM, SKRYNIA_ITEM, BALIA_ITEM, STUPA_DEREVIANA_ITEM, KOROMYSLO_ITEM, PRYADKA_ITEM, KROSNA_ITEM, KOLYSKA_ITEM, VULYK_ITEM, WINDMILL_SAILS_ITEM, ZHURAVEL_ITEM, KYLYM_ITEM, KYLYM_BLUE_ITEM, MANGAL_ITEM, MIDNYI_POSUD_ITEM, SOFRA_ITEM, MINBAR_ITEM, RIH_ITEM, SHCHYT_ITEM, SANI_ITEM, LELECHE_HNIZDO_ITEM, KHREST_ITEM, ZOLOTYI_KHREST_ITEM, SUSHYLKA_ITEM, RYBALSKA_SITKA_ITEM, STIH_ITEM, KORYTO_ITEM, PLUG_ITEM, KAMIANA_BABA_ITEM, CORN, SUNFLOWER_SEEDS, POPPY_SEEDS, TOBACCO, GRAPES, HOPS, KOBZA, TREMBITA, SKRYPKA, LIRA, BOROSHNO, TERTYI_MAK, KUTIA, BORSHCH, KULISH, VARENYKY, MAKIVNYK, SHASHLYK, SYR, KAVA, MEDOVUKHA, RYAZHANKA;
	public static BlockEntityType<SkryniaBlockEntity> SKRYNIA_ENTITY;
	public static BlockEntityType<RotorBlockEntity> ROTOR_ENTITY;

	private DecorBlocks() {
	}

	private static ResourceLocation id(String p) {
		return new ResourceLocation("mythology_olenchik", p);
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> {
			h.register(id("reed_thatch"), REED_THATCH = new Block(Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.GRASS).ignitedByLava()));
			h.register(id("reed_thatch_stairs"), REED_THATCH_STAIRS = new StairBlock(() -> REED_THATCH.defaultBlockState(), Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.GRASS).ignitedByLava()));
			h.register(id("reed_thatch_slab"), REED_THATCH_SLAB = new SlabBlock(Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.GRASS).ignitedByLava()));
			h.register(id("shingles"), SHINGLES = new Block(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava()));
			h.register(id("shingles_stairs"), SHINGLES_STAIRS = new StairBlock(() -> SHINGLES.defaultBlockState(), Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava()));
			h.register(id("shingles_slab"), SHINGLES_SLAB = new SlabBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava()));
			h.register(id("turf_roof"), TURF_ROOF = new Block(Properties.of().mapColor(MapColor.GRASS).strength(0.7F).sound(SoundType.GRASS)));
			h.register(id("turf_roof_stairs"), TURF_ROOF_STAIRS = new StairBlock(() -> TURF_ROOF.defaultBlockState(), Properties.of().mapColor(MapColor.GRASS).strength(0.7F).sound(SoundType.GRASS)));
			h.register(id("turf_roof_slab"), TURF_ROOF_SLAB = new SlabBlock(Properties.of().mapColor(MapColor.GRASS).strength(0.7F).sound(SoundType.GRASS)));
			h.register(id("clay_tiles"), CLAY_TILES = new Block(Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8F).sound(SoundType.DECORATED_POT)));
			h.register(id("clay_tiles_stairs"), CLAY_TILES_STAIRS = new StairBlock(() -> CLAY_TILES.defaultBlockState(), Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8F).sound(SoundType.DECORATED_POT)));
			h.register(id("clay_tiles_slab"), CLAY_TILES_SLAB = new SlabBlock(Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE).strength(0.8F).sound(SoundType.DECORATED_POT)));
			h.register(id("saman"), SAMAN = new Block(Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS)));
			h.register(id("mazanka"), MAZANKA = new Block(Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS)));
			h.register(id("mazanka_blue"), MAZANKA_BLUE = new Block(Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS)));
			h.register(id("painted_wall"), PAINTED_WALL = new Block(Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS)));
			h.register(id("pich"), PICH = new Block(Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS)));
			h.register(id("pich_chelo"), PICH_CHELO = new ClayOvenBlock(Properties.of().mapColor(MapColor.SNOW).strength(1.2F, 3.0F).sound(SoundType.MUD_BRICKS).lightLevel(s -> s.getValue(ClayOvenBlock.LIT) ? 13 : 0).noOcclusion()));
			h.register(id("fieldstone"), FIELDSTONE = new Block(Properties.of().mapColor(MapColor.STONE).strength(1.8F, 6.0F).sound(SoundType.STONE)));
			h.register(id("fieldstone_wall"), FIELDSTONE_WALL = new WallBlock(Properties.of().mapColor(MapColor.STONE).strength(1.8F, 6.0F).sound(SoundType.STONE).forceSolidOn()));
			h.register(id("palisade"), PALISADE = new WallBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().forceSolidOn()));
			h.register(id("pole_fence"), POLE_FENCE = new FenceBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().forceSolidOn()));
			h.register(id("pole_gate"), POLE_GATE = new FenceGateBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().forceSolidOn(), WoodType.OAK));
			h.register(id("perelaz"), PERELAZ = new DecorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{0.0, 0.0, 6.0, 2.0, 16.0, 10.0}, {14.0, 0.0, 6.0, 16.0, 16.0, 10.0}, {2.0, 6.0, 4.0, 14.0, 8.0, 12.0}}));
			h.register(id("lava"), LAVA = new DecorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), DecorBlock.SEAT, 0.45, new double[][]{{0.0, 7.0, 4.0, 16.0, 9.0, 12.0}, {1.0, 0.0, 5.0, 3.0, 7.0, 11.0}, {13.0, 0.0, 5.0, 15.0, 7.0, 11.0}}));
			h.register(id("stil"), STIL = new TableBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), new double[][]{{0.0, 0.0, 0.0, 16.0, 15.0, 16.0}}));
			h.register(id("mysnyk"), MYSNYK = new MysnykBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava(), 0, 2, 16, 16));
			h.register(id("skrynia"), SKRYNIA = new SkryniaBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion()));
			h.register(id("balia"), BALIA = new WorkBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{0.0, 0.0, 0.0, 16.0, 9.0, 16.0}}));
			h.register(id("stupa_dereviana"), STUPA_DEREVIANA = new WorkBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{3.0, 0.0, 3.0, 13.0, 12.0, 13.0}}));
			h.register(id("koromyslo"), KOROMYSLO = new Holds.YokeBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava(), 0, 2, 16, 14.5));
			h.register(id("pryadka"), PRYADKA = new Spin.Wheel(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{2.0, 0.0, 4.0, 14.0, 14.0, 12.0}}));
			h.register(id("krosna"), KROSNA = new WorkBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{0.0, 0.0, 1.0, 2.0, 16.0, 3.0}, {14.0, 0.0, 1.0, 16.0, 16.0, 3.0}, {0.0, 0.0, 13.0, 2.0, 12.0, 15.0}, {14.0, 0.0, 13.0, 16.0, 12.0, 15.0}, {2.0, 14.0, 1.0, 14.0, 16.0, 3.0}, {2.0, 3.0, 1.0, 14.0, 5.0, 3.0}, {2.0, 10.0, 13.0, 14.0, 12.0, 15.0}, {0.0, 6.0, 3.0, 2.0, 8.0, 13.0}, {14.0, 6.0, 3.0, 16.0, 8.0, 13.0}, {2.0, 8.0, 2.0, 14.0, 8.5, 14.0}, {2.0, 5.0, 1.9, 14.0, 14.0, 2.1}, {0.5, 12.0, 7.0, 1.5, 13.0, 8.0}, {2.0, 7.0, 8.0, 14.0, 9.0, 9.5}, {2.0, 9.0, 8.5, 14.0, 13.0, 9.0}}));
			h.register(id("kolyska"), KOLYSKA = new WorkBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{2.0, 0.0, 3.0, 14.0, 11.0, 13.0}}));
			h.register(id("vulyk"), VULYK = new HiveBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{3.0, 0.0, 3.0, 13.0, 16.0, 13.0}}));
			h.register(id("windmill_sails"), WINDMILL_SAILS = new RotorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, new double[][]{{5.0, 5.0, 4.0, 11.0, 11.0, 16.0}}));
			h.register(id("zhuravel"), ZHURAVEL = new RotorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 1, new double[][]{{6.0, 0.0, 6.0, 10.0, 16.0, 10.0}}));
			h.register(id("kylym"), KYLYM = new DecorBlock(Properties.of().mapColor(MapColor.COLOR_RED).strength(0.4F).sound(SoundType.WOOL).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{0.0, 0.0, 0.0, 16.0, 1.0, 16.0}}));
			h.register(id("kylym_blue"), KYLYM_BLUE = new DecorBlock(Properties.of().mapColor(MapColor.COLOR_RED).strength(0.4F).sound(SoundType.WOOL).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{0.0, 0.0, 0.0, 16.0, 1.0, 16.0}}));
			h.register(id("mangal"), MANGAL = new Holds.GrillBlock(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 4.0F).sound(SoundType.COPPER).lightLevel(s -> s.getValue(WorkBlock.STAGE) > 0 ? 11 : 0).noOcclusion(), new double[][]{{2.0, 0.0, 4.0, 14.0, 10.0, 12.0}}));
			h.register(id("midnyi_posud"), MIDNYI_POSUD = new CopperPot.Pot(Properties.of().mapColor(MapColor.METAL).strength(2.0F, 4.0F).sound(SoundType.COPPER).noOcclusion(), new double[][]{{2.0, 0.0, 2.0, 14.0, 1.0, 14.0}, {6.0, 1.0, 6.0, 10.0, 6.0, 10.0}, {6.5, 6.0, 6.5, 9.5, 7.0, 9.5}, {10.0, 4.0, 7.5, 13.5, 5.0, 8.5}, {3.0, 1.0, 3.0, 6.0, 3.0, 6.0}, {10.0, 1.0, 10.0, 13.0, 3.0, 13.0}, {3.5, 2.8, 3.5, 5.5, 3.02, 5.5}, {10.5, 2.8, 10.5, 12.5, 3.02, 12.5}}));
			h.register(id("sofra"), SOFRA = new Holds.DisplayBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), new double[][]{{0.0, 4.0, 0.0, 16.0, 6.0, 16.0}, {1.0, 6.0, 1.0, 15.0, 6.2, 15.0}, {3.0, 0.0, 3.0, 5.0, 4.0, 5.0}, {11.0, 0.0, 3.0, 13.0, 4.0, 5.0}, {3.0, 0.0, 11.0, 5.0, 4.0, 13.0}, {11.0, 0.0, 11.0, 13.0, 4.0, 13.0}}));
			h.register(id("minbar"), MINBAR = new DecorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), DecorBlock.SEAT, 0.8, new double[][]{{2.0, 0.0, 0.0, 14.0, 4.0, 16.0}, {2.0, 4.0, 4.0, 14.0, 8.0, 16.0}, {2.0, 8.0, 8.0, 14.0, 12.0, 16.0}, {2.0, 12.0, 9.0, 14.0, 12.5, 16.0}, {1.0, 0.0, 0.0, 2.0, 16.0, 16.0}, {14.0, 0.0, 0.0, 15.0, 16.0, 16.0}, {1.0, 16.0, 8.0, 15.0, 17.0, 16.0}}));
			h.register(id("rih"), RIH = new Holds.DisplayWallBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava(), 0.5, 2, 15.5, 14));
			h.register(id("shchyt"), SHCHYT = new Holds.DisplayWallBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava(), 1, 1, 15, 15));
			h.register(id("sani"), SANI = new DecorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), DecorBlock.SEAT, 0.35, new double[][]{{2.0, 0.0, 0.0, 3.0, 2.0, 16.0}, {13.0, 0.0, 0.0, 14.0, 2.0, 16.0}, {2.0, 2.0, -1.0, 3.0, 5.0, 1.0}, {13.0, 2.0, -1.0, 14.0, 5.0, 1.0}, {1.0, 3.0, 1.0, 15.0, 5.0, 15.0}, {3.0, 2.0, 3.0, 4.0, 3.0, 4.0}, {12.0, 2.0, 12.0, 13.0, 3.0, 13.0}, {2.0, 5.0, 13.0, 14.0, 9.0, 15.0}, {3.0, 5.0, 2.0, 13.0, 6.0, 12.0}}));
			h.register(id("leleche_hnizdo"), LELECHE_HNIZDO = new StorkNestBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.GRASS).ignitedByLava().noOcclusion(), new double[][]{{1.0, 0.0, 1.0, 15.0, 4.0, 15.0}}));
			h.register(id("khrest"), KHREST = new DecorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{6.0, 0.0, 6.0, 10.0, 16.0, 10.0}}));
			h.register(id("zolotyi_khrest"), ZOLOTYI_KHREST = new CrossBlock(Properties.of().mapColor(MapColor.GOLD).strength(3.0F, 6.0F).sound(SoundType.METAL).noOcclusion(), new double[][]{{6.0, 0.0, 6.0, 10.0, 16.0, 10.0}, {2.0, 0.0, 7.0, 14.0, 16.0, 9.0}}));
			h.register(id("sushylka"), SUSHYLKA = new WorkBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{0.0, 0.0, 7.0, 16.0, 16.0, 9.0}}));
			h.register(id("rybalska_sitka"), RYBALSKA_SITKA = new DecorWallBlock(Properties.of().mapColor(MapColor.COLOR_RED).strength(0.4F).sound(SoundType.WOOL).ignitedByLava(), 0, 0, 16, 16));
			h.register(id("stih"), STIH = new WorkBlock(Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.6F).sound(SoundType.GRASS).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{1.0, 0.0, 1.0, 15.0, 16.0, 15.0}}) {
				@Override
				public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx) {
					return DecorUse.stih(ctx.getClickedPos()).setValue(DecorBlock.FACING, ctx.getHorizontalDirection().getOpposite());
				}
			});
			h.register(id("koryto"), KORYTO = new Holds.TroughBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), new double[][]{{1.0, 0.0, 4.0, 15.0, 6.0, 12.0}}));
			h.register(id("plug"), PLUG = new DecorBlock(Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 2.0F).sound(SoundType.WOOD).ignitedByLava().noOcclusion(), 0, 0, new double[][]{{6.0, 0.0, 0.0, 10.0, 8.0, 13.0}, {5.0, 1.0, 12.0, 11.0, 14.0, 13.0}}));
			h.register(id("kamiana_baba"), KAMIANA_BABA = new DecorBlock(Properties.of().mapColor(MapColor.STONE).strength(1.8F, 6.0F).sound(SoundType.STONE).noOcclusion(), 0, 0, new double[][]{{4.0, 0.0, 5.0, 12.0, 16.0, 11.0}}));
			h.register(id("corn_crop"), CORN_CROP = new DecorCropBlock(Properties.copy(Blocks.WHEAT), () -> CORN));
			h.register(id("sunflower_crop"), SUNFLOWER_CROP = new DecorCropBlock(Properties.copy(Blocks.WHEAT), () -> SUNFLOWER_SEEDS));
			h.register(id("poppy_crop"), POPPY_CROP = new DecorCropBlock(Properties.copy(Blocks.WHEAT), () -> POPPY_SEEDS));
			h.register(id("tobacco_crop"), TOBACCO_CROP = new DecorCropBlock(Properties.copy(Blocks.WHEAT), () -> TOBACCO));
			h.register(id("grape_crop"), GRAPE_CROP = new DecorCropBlock(Properties.copy(Blocks.WHEAT), () -> GRAPES));
			h.register(id("hops_crop"), HOPS_CROP = new DecorCropBlock(Properties.copy(Blocks.WHEAT), () -> HOPS));
		});
		event.register(Registries.ITEM, h -> {
			h.register(id("reed_thatch"), REED_THATCH_ITEM = new BlockItem(REED_THATCH, new Item.Properties()));
			h.register(id("reed_thatch_stairs"), REED_THATCH_STAIRS_ITEM = new BlockItem(REED_THATCH_STAIRS, new Item.Properties()));
			h.register(id("reed_thatch_slab"), REED_THATCH_SLAB_ITEM = new BlockItem(REED_THATCH_SLAB, new Item.Properties()));
			h.register(id("shingles"), SHINGLES_ITEM = new BlockItem(SHINGLES, new Item.Properties()));
			h.register(id("shingles_stairs"), SHINGLES_STAIRS_ITEM = new BlockItem(SHINGLES_STAIRS, new Item.Properties()));
			h.register(id("shingles_slab"), SHINGLES_SLAB_ITEM = new BlockItem(SHINGLES_SLAB, new Item.Properties()));
			h.register(id("turf_roof"), TURF_ROOF_ITEM = new BlockItem(TURF_ROOF, new Item.Properties()));
			h.register(id("turf_roof_stairs"), TURF_ROOF_STAIRS_ITEM = new BlockItem(TURF_ROOF_STAIRS, new Item.Properties()));
			h.register(id("turf_roof_slab"), TURF_ROOF_SLAB_ITEM = new BlockItem(TURF_ROOF_SLAB, new Item.Properties()));
			h.register(id("clay_tiles"), CLAY_TILES_ITEM = new BlockItem(CLAY_TILES, new Item.Properties()));
			h.register(id("clay_tiles_stairs"), CLAY_TILES_STAIRS_ITEM = new BlockItem(CLAY_TILES_STAIRS, new Item.Properties()));
			h.register(id("clay_tiles_slab"), CLAY_TILES_SLAB_ITEM = new BlockItem(CLAY_TILES_SLAB, new Item.Properties()));
			h.register(id("saman"), SAMAN_ITEM = new BlockItem(SAMAN, new Item.Properties()));
			h.register(id("mazanka"), MAZANKA_ITEM = new BlockItem(MAZANKA, new Item.Properties()));
			h.register(id("mazanka_blue"), MAZANKA_BLUE_ITEM = new BlockItem(MAZANKA_BLUE, new Item.Properties()));
			h.register(id("painted_wall"), PAINTED_WALL_ITEM = new BlockItem(PAINTED_WALL, new Item.Properties()));
			h.register(id("pich"), PICH_ITEM = new BlockItem(PICH, new Item.Properties()));
			h.register(id("pich_chelo"), PICH_CHELO_ITEM = new BlockItem(PICH_CHELO, new Item.Properties()));
			h.register(id("fieldstone"), FIELDSTONE_ITEM = new BlockItem(FIELDSTONE, new Item.Properties()));
			h.register(id("fieldstone_wall"), FIELDSTONE_WALL_ITEM = new BlockItem(FIELDSTONE_WALL, new Item.Properties()));
			h.register(id("palisade"), PALISADE_ITEM = new BlockItem(PALISADE, new Item.Properties()));
			h.register(id("pole_fence"), POLE_FENCE_ITEM = new BlockItem(POLE_FENCE, new Item.Properties()));
			h.register(id("pole_gate"), POLE_GATE_ITEM = new BlockItem(POLE_GATE, new Item.Properties()));
			h.register(id("perelaz"), PERELAZ_ITEM = new BlockItem(PERELAZ, new Item.Properties()));
			h.register(id("lava"), LAVA_ITEM = new BlockItem(LAVA, new Item.Properties()));
			h.register(id("stil"), STIL_ITEM = new BlockItem(STIL, new Item.Properties()));
			h.register(id("mysnyk"), MYSNYK_ITEM = new BlockItem(MYSNYK, new Item.Properties()));
			h.register(id("skrynia"), SKRYNIA_ITEM = new BlockItem(SKRYNIA, new Item.Properties()));
			h.register(id("balia"), BALIA_ITEM = new BlockItem(BALIA, new Item.Properties()));
			h.register(id("stupa_dereviana"), STUPA_DEREVIANA_ITEM = new BlockItem(STUPA_DEREVIANA, new Item.Properties()));
			h.register(id("koromyslo"), KOROMYSLO_ITEM = new BlockItem(KOROMYSLO, new Item.Properties()));
			h.register(id("pryadka"), PRYADKA_ITEM = new BlockItem(PRYADKA, new Item.Properties()));
			h.register(id("krosna"), KROSNA_ITEM = new BlockItem(KROSNA, new Item.Properties()));
			h.register(id("kolyska"), KOLYSKA_ITEM = new BlockItem(KOLYSKA, new Item.Properties()));
			h.register(id("vulyk"), VULYK_ITEM = new BlockItem(VULYK, new Item.Properties()));
			h.register(id("windmill_sails"), WINDMILL_SAILS_ITEM = new BlockItem(WINDMILL_SAILS, new Item.Properties()));
			h.register(id("zhuravel"), ZHURAVEL_ITEM = new BlockItem(ZHURAVEL, new Item.Properties()));
			h.register(id("kylym"), KYLYM_ITEM = new BlockItem(KYLYM, new Item.Properties()));
			h.register(id("kylym_blue"), KYLYM_BLUE_ITEM = new BlockItem(KYLYM_BLUE, new Item.Properties()));
			h.register(id("mangal"), MANGAL_ITEM = new BlockItem(MANGAL, new Item.Properties()));
			h.register(id("midnyi_posud"), MIDNYI_POSUD_ITEM = new BlockItem(MIDNYI_POSUD, new Item.Properties()));
			h.register(id("sofra"), SOFRA_ITEM = new BlockItem(SOFRA, new Item.Properties()));
			h.register(id("minbar"), MINBAR_ITEM = new BlockItem(MINBAR, new Item.Properties()));
			h.register(id("rih"), RIH_ITEM = new BlockItem(RIH, new Item.Properties()));
			h.register(id("shchyt"), SHCHYT_ITEM = new BlockItem(SHCHYT, new Item.Properties()));
			h.register(id("sani"), SANI_ITEM = new BlockItem(SANI, new Item.Properties()));
			h.register(id("leleche_hnizdo"), LELECHE_HNIZDO_ITEM = new BlockItem(LELECHE_HNIZDO, new Item.Properties()));
			h.register(id("khrest"), KHREST_ITEM = new BlockItem(KHREST, new Item.Properties()));
			h.register(id("zolotyi_khrest"), ZOLOTYI_KHREST_ITEM = new BlockItem(ZOLOTYI_KHREST, new Item.Properties()));
			h.register(id("sushylka"), SUSHYLKA_ITEM = new BlockItem(SUSHYLKA, new Item.Properties()));
			h.register(id("rybalska_sitka"), RYBALSKA_SITKA_ITEM = new BlockItem(RYBALSKA_SITKA, new Item.Properties()));
			h.register(id("stih"), STIH_ITEM = new BlockItem(STIH, new Item.Properties()));
			h.register(id("koryto"), KORYTO_ITEM = new BlockItem(KORYTO, new Item.Properties()));
			h.register(id("plug"), PLUG_ITEM = new BlockItem(PLUG, new Item.Properties()));
			h.register(id("kamiana_baba"), KAMIANA_BABA_ITEM = new BlockItem(KAMIANA_BABA, new Item.Properties()));
			h.register(id("corn"), CORN = new ItemNameBlockItem(CORN_CROP, new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationMod(0.5F).build())));
			h.register(id("sunflower_seeds"), SUNFLOWER_SEEDS = new ItemNameBlockItem(SUNFLOWER_CROP, new Item.Properties().food(new FoodProperties.Builder().nutrition(1).saturationMod(0.2F).fast().build())));
			h.register(id("poppy_seeds"), POPPY_SEEDS = new ItemNameBlockItem(POPPY_CROP, new Item.Properties()));
			h.register(id("tobacco"), TOBACCO = new ItemNameBlockItem(TOBACCO_CROP, new Item.Properties()));
			h.register(id("grapes"), GRAPES = new ItemNameBlockItem(GRAPE_CROP, new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).build())));
			h.register(id("hops"), HOPS = new ItemNameBlockItem(HOPS_CROP, new Item.Properties()));
			h.register(id("kobza"), KOBZA = new InstrumentItem(new Item.Properties(), () -> SoundEvents.NOTE_BLOCK_GUITAR, 6));
			h.register(id("trembita"), TREMBITA = new InstrumentItem(new Item.Properties(), () -> SoundEvents.GOAT_HORN_SOUND_VARIANTS.get(1), 70) {
				// трембіта — довгий дерев'яний ріг: протяжний клич замість гудіння
				@Override
				public float pitchFor(int step) {
					return .85F + (step % 3) * .08F;
				}
			});
			h.register(id("skrypka"), SKRYPKA = new InstrumentItem(new Item.Properties(), () -> SoundEvents.NOTE_BLOCK_FLUTE, 5));
			h.register(id("lira"), LIRA = new InstrumentItem(new Item.Properties(), () -> SoundEvents.NOTE_BLOCK_BANJO, 8) {
				// колісна ліра: мелодія поверх безперервного бурдону
				@Override
				public net.minecraft.sounds.SoundEvent drone() {
					return SoundEvents.NOTE_BLOCK_DIDGERIDOO.value();
				}
			});
			h.register(id("boroshno"), BOROSHNO = new Item(new Item.Properties()));
			h.register(id("tertyi_mak"), TERTYI_MAK = new Item(new Item.Properties()));
			h.register(id("kutia"), KUTIA = new BowlFoodItem(new Item.Properties().stacksTo(1).food(new FoodProperties.Builder().nutrition(8).saturationMod(0.8F).build())));
			h.register(id("borshch"), BORSHCH = new BowlFoodItem(new Item.Properties().stacksTo(1).food(new FoodProperties.Builder().nutrition(10).saturationMod(1.0F).effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 100, 0), 1.0F).build())));
			h.register(id("kulish"), KULISH = new BowlFoodItem(new Item.Properties().stacksTo(1).food(new FoodProperties.Builder().nutrition(9).saturationMod(0.9F).build())));
			h.register(id("varenyky"), VARENYKY = new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationMod(0.8F).build())));
			h.register(id("makivnyk"), MAKIVNYK = new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(7).saturationMod(0.7F).build())));
			h.register(id("shashlyk"), SHASHLYK = new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(9).saturationMod(0.9F).meat().build())));
			h.register(id("syr"), SYR = new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.6F).build())));
			h.register(id("kava"), KAVA = new DrinkItem(new Item.Properties().food(new FoodProperties.Builder().nutrition(1).saturationMod(0.1F).alwaysEat().effect(() -> new MobEffectInstance(MobEffects.DIG_SPEED, 2400, 0), 1.0F).effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 0), 1.0F).build())));
			h.register(id("medovukha"), MEDOVUKHA = new DrinkItem(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.2F).alwaysEat().effect(() -> new MobEffectInstance(MobEffects.DAMAGE_BOOST, 1200, 0), 1.0F).effect(() -> new MobEffectInstance(MobEffects.CONFUSION, 160, 0), 0.4F).build())));
			h.register(id("ryazhanka"), RYAZHANKA = new DrinkItem(new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationMod(0.8F).effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 100, 0), 1.0F).build())));
		});
		event.register(Registries.BLOCK_ENTITY_TYPE, h -> {
			h.register(id("skrynia"), SKRYNIA_ENTITY = BlockEntityType.Builder.of(SkryniaBlockEntity::new, SKRYNIA, MYSNYK).build(null));
			h.register(id("rotor"), ROTOR_ENTITY = BlockEntityType.Builder.of(RotorBlockEntity::new, WINDMILL_SAILS, ZHURAVEL).build(null));
		});
	}

	@SubscribeEvent
	public static void tabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
			event.accept(REED_THATCH_ITEM);
			event.accept(REED_THATCH_STAIRS_ITEM);
			event.accept(REED_THATCH_SLAB_ITEM);
			event.accept(SHINGLES_ITEM);
			event.accept(SHINGLES_STAIRS_ITEM);
			event.accept(SHINGLES_SLAB_ITEM);
			event.accept(TURF_ROOF_ITEM);
			event.accept(TURF_ROOF_STAIRS_ITEM);
			event.accept(TURF_ROOF_SLAB_ITEM);
			event.accept(CLAY_TILES_ITEM);
			event.accept(CLAY_TILES_STAIRS_ITEM);
			event.accept(CLAY_TILES_SLAB_ITEM);
			event.accept(SAMAN_ITEM);
			event.accept(MAZANKA_ITEM);
			event.accept(MAZANKA_BLUE_ITEM);
			event.accept(PAINTED_WALL_ITEM);
			event.accept(PICH_ITEM);
			event.accept(FIELDSTONE_ITEM);
			event.accept(FIELDSTONE_WALL_ITEM);
			event.accept(PALISADE_ITEM);
			event.accept(POLE_FENCE_ITEM);
			event.accept(POLE_GATE_ITEM);
		}
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
			event.accept(PICH_CHELO_ITEM);
			event.accept(PERELAZ_ITEM);
			event.accept(LAVA_ITEM);
			event.accept(STIL_ITEM);
			event.accept(MYSNYK_ITEM);
			event.accept(SKRYNIA_ITEM);
			event.accept(BALIA_ITEM);
			event.accept(STUPA_DEREVIANA_ITEM);
			event.accept(KOROMYSLO_ITEM);
			event.accept(PRYADKA_ITEM);
			event.accept(KROSNA_ITEM);
			event.accept(KOLYSKA_ITEM);
			event.accept(VULYK_ITEM);
			event.accept(WINDMILL_SAILS_ITEM);
			event.accept(ZHURAVEL_ITEM);
			event.accept(KYLYM_ITEM);
			event.accept(KYLYM_BLUE_ITEM);
			event.accept(MANGAL_ITEM);
			event.accept(MIDNYI_POSUD_ITEM);
			event.accept(SOFRA_ITEM);
			event.accept(MINBAR_ITEM);
			event.accept(RIH_ITEM);
			event.accept(SHCHYT_ITEM);
			event.accept(SANI_ITEM);
			event.accept(LELECHE_HNIZDO_ITEM);
			event.accept(KHREST_ITEM);
			event.accept(ZOLOTYI_KHREST_ITEM);
			event.accept(SUSHYLKA_ITEM);
			event.accept(RYBALSKA_SITKA_ITEM);
			event.accept(STIH_ITEM);
			event.accept(KORYTO_ITEM);
			event.accept(PLUG_ITEM);
			event.accept(KAMIANA_BABA_ITEM);
		}
		if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
			event.accept(CORN);
			event.accept(SUNFLOWER_SEEDS);
			event.accept(GRAPES);
			event.accept(KUTIA);
			event.accept(BORSHCH);
			event.accept(KULISH);
			event.accept(VARENYKY);
			event.accept(MAKIVNYK);
			event.accept(SHASHLYK);
			event.accept(SYR);
			event.accept(KAVA);
			for (Item d : new Item[] {CopperPot.KAKAO, CopperPot.CHAI, CopperPot.CHAI_MED, CopperPot.UZVAR, CopperPot.VIDVAR})
				event.accept(d);
			event.accept(WoodenBucket.EMPTY);
			event.accept(WoodenBucket.WATER);
			event.accept(MEDOVUKHA);
			event.accept(RYAZHANKA);
		}
		if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
			event.accept(POPPY_SEEDS);
			event.accept(TOBACCO);
			event.accept(HOPS);
			event.accept(BOROSHNO);
			event.accept(TERTYI_MAK);
		}
		if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
			event.accept(KOBZA);
			event.accept(TREMBITA);
			event.accept(SKRYPKA);
			event.accept(LIRA);
		}
	}
}
