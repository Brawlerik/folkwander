package net.mcreator.mythologyolenchik.home;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.common.ForgeSpawnEggItem;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.network.chat.Component;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;

import net.mcreator.mythologyolenchik.village.ElderEntity;

/**
 * Реєстрація всього, що додано руками поза MCreator: пил, мишача нора, віник, миша, мудрий старець.
 * Тут, а не в init/*, бо ті файли MCreator перегенеровує. Назви — у language_map файлу .mcreator.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HomeContent {
	public static Block mouseBurrow, mousetrap;
	public static Item mousetrapItem;
	public static Block dust, mouseHole, leaningBroom, horseshoe, oldLapot;
	public static Item broom, mouseSpawnEgg, elderSpawnEgg, sourMilk, moldyBread, journal, horseshoeItem, herbBundle, lapotItem, oldLapotItem;
	public static final Block[] towels = new Block[TowelBlock.IDS.length];
	public static final Item[] towelItems = new Item[TowelBlock.IDS.length];
	public static EntityType<MouseEntity> mouse;
	public static EntityType<ElderEntity> elder;
	public static EntityType<net.mcreator.mythologyolenchik.entity.ThrownHouseItem> thrownHouseItem;

	private HomeContent() {
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation("mythology_olenchik", path);
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> {
			h.register(id("dust"), dust = new DustBlock());
			h.register(id("mouse_hole"), mouseHole = new MouseHoleBlock());
			h.register(id("mouse_burrow"), mouseBurrow = new MouseBurrowBlock());
			h.register(id("mousetrap"), mousetrap = new MousetrapBlock());
			h.register(id("leaning_broom"), leaningBroom = new LeaningBroomBlock());
			h.register(id("horseshoe"), horseshoe = new HorseshoeBlock());
			h.register(id("old_lapot"), oldLapot = new net.mcreator.mythologyolenchik.village.OldLapotBlock());
			for (int i = 0; i < towels.length; i++)
				h.register(id(TowelBlock.IDS[i]), towels[i] = new TowelBlock(i));
		});
		event.register(Registries.CREATIVE_MODE_TAB, h -> h.register(id("mythology"), CreativeModeTab.builder()
				.title(Component.translatable("itemGroup.mythology_olenchik"))
				.icon(() -> new ItemStack(broom))
				.displayItems((params, out) -> {
					// усі предмети мода; яйця виклику — наприкінці
					List<Item> eggs = new ArrayList<>();
					for (Item item : ForgeRegistries.ITEMS) {
						ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
						if (key == null || !key.getNamespace().equals("mythology_olenchik"))
							continue;
						if (item instanceof SpawnEggItem)
							eggs.add(item);
						else
							out.accept(item);
					}
					eggs.forEach(out::accept);
				}).build()));
		event.register(Registries.ENTITY_TYPE, h -> {
			h.register(id("mouse"), mouse = EntityType.Builder.<MouseEntity>of(MouseEntity::new, MobCategory.CREATURE).sized(0.35F, 0.25F).clientTrackingRange(8).build("mouse"));
			h.register(id("elder"), elder = EntityType.Builder.<ElderEntity>of(ElderEntity::new, MobCategory.MISC).sized(0.6F, 1.9F).clientTrackingRange(10).build("elder"));
			h.register(id("thrown_house_item"), thrownHouseItem = EntityType.Builder.<net.mcreator.mythologyolenchik.entity.ThrownHouseItem>of(net.mcreator.mythologyolenchik.entity.ThrownHouseItem::new, MobCategory.MISC)
					.sized(0.3F, 0.3F).clientTrackingRange(4).updateInterval(10).build("thrown_house_item"));
		});
		event.register(Registries.ITEM, h -> {
			h.register(id("broom"), broom = new BroomItem());
			h.register(id("mousetrap"), mousetrapItem = new net.minecraft.world.item.BlockItem(mousetrap, new Item.Properties()));
			h.register(id("sour_milk"), sourMilk = new SpoiledFood.SourMilk());
			h.register(id("moldy_bread"), moldyBread = new SpoiledFood.MoldyBread());
			h.register(id("journal"), journal = new net.mcreator.mythologyolenchik.quest.JournalItem());
			h.register(id("horseshoe"), horseshoeItem = new net.minecraft.world.item.BlockItem(horseshoe, new Item.Properties()) {
				@Override
				public boolean isBarVisible(ItemStack stack) {
					return stack.getTag() != null && stack.getTag().contains(net.mcreator.mythologyolenchik.settlement.HorseShoes.WEAR);
				}

				@Override
				public int getBarWidth(ItemStack stack) {
					return isBarVisible(stack) ? Math.round(13F * stack.getTag().getInt(net.mcreator.mythologyolenchik.settlement.HorseShoes.WEAR)
							/ net.mcreator.mythologyolenchik.settlement.HorseShoes.LIFE) : 0;
				}

				@Override
				public int getBarColor(ItemStack stack) {
					return net.minecraft.util.Mth.hsvToRgb(getBarWidth(stack) / 39F, 1F, 1F);
				}

				@Override
				public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, java.util.List<net.minecraft.network.chat.Component> tip,
						net.minecraft.world.item.TooltipFlag flag) {
					if (isBarVisible(stack))
						tip.add(net.minecraft.network.chat.Component.translatable("message.mythology_olenchik.horseshoes_wear",
								stack.getTag().getInt(net.mcreator.mythologyolenchik.settlement.HorseShoes.WEAR)));
				}
			});
			for (int i = 0; i < towels.length; i++)
				h.register(id(TowelBlock.IDS[i]), towelItems[i] = new net.minecraft.world.item.BlockItem(towels[i], new Item.Properties()));
			h.register(id("herb_bundle"), herbBundle = new HerbBundleItem());
			h.register(id("old_lapot"), oldLapotItem = new net.minecraft.world.item.BlockItem(oldLapot, new Item.Properties()));
			h.register(id("domovyk_lapot"), lapotItem = new net.mcreator.mythologyolenchik.village.LapotItem());
			h.register(id("mouse_spawn_egg"), mouseSpawnEgg = new ForgeSpawnEggItem(() -> mouse, 0x7a6e64, 0xd9a3a0, new Item.Properties()));
			h.register(id("elder_spawn_egg"), elderSpawnEgg = new ForgeSpawnEggItem(() -> elder, 0x5b4a3a, 0xe6e2da, new Item.Properties()));
		});
	}

	@SubscribeEvent
	public static void attributes(EntityAttributeCreationEvent event) {
		event.put(mouse, MouseEntity.createAttributes().build());
		event.put(elder, ElderEntity.createAttributes().build());
	}

	@SubscribeEvent
	public static void creativeTabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
			event.accept(broom);
			event.accept(mousetrapItem);
		}
		if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
			event.accept(sourMilk);
			event.accept(moldyBread);
		}
		if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
			event.accept(mouseSpawnEgg);
			event.accept(elderSpawnEgg);
		}
	}
}
