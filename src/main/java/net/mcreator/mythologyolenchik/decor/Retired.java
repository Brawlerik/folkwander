package net.mcreator.mythologyolenchik.decor;

import net.mcreator.mythologyolenchik.forest.ForestItems;
import net.mcreator.mythologyolenchik.pottery.PotteryContent;
import net.mcreator.mythologyolenchik.pottery.PotteryForm;
import net.mcreator.mythologyolenchik.pottery.VesselBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.MissingMappingsEvent;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Блоки, прибрані за ТЗ 2026-11-27 (розділ VI), і чим їх замінено. Старі збереження не ламаються: коли світ знаходить
 * блок чи предмет, якого вже нема, він стає заміною (настінний ліхтар → вуличний ліхтар на кронштейні, глечик із декору →
 * гончарний глечик, знак на цвяшку → відьомський оберіг тощо). Генерація теж ставить заміни через методи нижче.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class Retired {
	private Retired() {}

	/** Гончарний глечик (молоко → сир чи ряжанка), горщик (борщ, куліш), макітра (тертий мак). */
	public static BlockState jug() {
		return VesselBlock.of(PotteryForm.JUG);
	}

	public static BlockState pot() {
		return VesselBlock.of(PotteryForm.POT);
	}

	public static BlockState makitra() {
		return VesselBlock.of(PotteryForm.MAKITRA);
	}

	/** Плетений кошик — замість сита та кошика для віяння. */
	public static BlockState basket() {
		return ForestItems.woodlandBasket.defaultBlockState();
	}

	/** Мотузка для сушіння з тим, що на ній висить (див. {@link DryingLine}). */
	public static BlockState line(int preset, net.minecraft.core.Direction facing) {
		return RuralProps.laundry.defaultBlockState().setValue(DecorBlock.FACING, facing).setValue(LaundryLineBlock.PRESET, preset);
	}

	private static final Map<String, Supplier<Block>> BLOCKS = Map.ofEntries(
			Map.entry("wall_lantern", () -> CityDecorBlocks.LAMP_HEAD),
			Map.entry("bollard", () -> Blocks.AIR),
			Map.entry("ad_pillar", () -> Blocks.AIR),
			Map.entry("ad_pillar_top", () -> Blocks.AIR),
			Map.entry("hrazhda_gate", () -> Blocks.SPRUCE_FENCE_GATE),
			Map.entry("ikona", () -> CityDecorBlocks.HOLY_ICON),
			Map.entry("hlechyk", () -> PotteryContent.VESSEL),
			Map.entry("makitra", () -> PotteryContent.VESSEL),
			Map.entry("horshchyky", () -> PotteryContent.VESSEL),
			Map.entry("sito", () -> Blocks.AIR),
			Map.entry("forest_mark", () -> ForestItems.hangingCharm),
			Map.entry("vyalena_ryba", () -> RuralProps.laundry),
			Map.entry("drying_herbs", () -> RuralProps.laundry),
			Map.entry("mokri_slidy", () -> ForestItems.forestTracks),
			Map.entry("leaning_tools", () -> Blocks.AIR),
			Map.entry("field_stubble", () -> Blocks.AIR),
			Map.entry("winnowing_basket", () -> ForestItems.woodlandBasket),
			Map.entry("sheaf_stack", () -> DecorBlocks.STIH));

	private static final Map<String, Supplier<Item>> ITEMS = Map.ofEntries(
			Map.entry("wall_lantern", () -> CityDecorBlocks.LAMP_HEAD.asItem()),
			Map.entry("bollard", () -> Items.COBBLESTONE),
			Map.entry("ad_pillar", () -> Items.PAPER),
			Map.entry("ad_pillar_top", () -> Items.PAPER),
			Map.entry("hrazhda_gate", () -> Items.SPRUCE_FENCE_GATE),
			Map.entry("ikona", () -> CityDecorBlocks.HOLY_ICON.asItem()),
			Map.entry("hlechyk", () -> item("ceramic_jug")),
			Map.entry("makitra", () -> item("ceramic_makitra")),
			Map.entry("horshchyky", () -> item("ceramic_pot")),
			Map.entry("sito", () -> Items.STRING),
			Map.entry("forest_mark", () -> ForestItems.hangingCharm.asItem()),
			Map.entry("vyalena_ryba", () -> item("taranya")),
			Map.entry("drying_herbs", () -> item("herb_bundle")),
			Map.entry("mokri_slidy", () -> Items.MUD),
			Map.entry("leaning_tools", () -> Items.STICK),
			Map.entry("field_stubble", () -> Items.WHEAT),
			Map.entry("winnowing_basket", () -> ForestItems.woodlandBasket.asItem()),
			Map.entry("sheaf_stack", () -> DecorBlocks.STIH.asItem()));

	private static Item item(String id) {
		Item i = ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("mythology_olenchik", id));
		return i == null ? Items.AIR : i;
	}

	@SubscribeEvent
	public static void migrate(MissingMappingsEvent event) {
		for (var map : event.getMappings(Registries.BLOCK, "mythology_olenchik")) {
			Supplier<Block> to = BLOCKS.get(map.getKey().getPath());
			if (to != null)
				map.remap(to.get());
		}
		for (var map : event.getMappings(Registries.ITEM, "mythology_olenchik")) {
			Supplier<Item> to = ITEMS.get(map.getKey().getPath());
			if (to != null)
				map.remap(to.get());
		}
	}
}
