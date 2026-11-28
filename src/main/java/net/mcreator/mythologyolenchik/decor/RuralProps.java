package net.mcreator.mythologyolenchik.decor;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class RuralProps {
	private RuralProps() {}

	public static Block laundry, toys, reeds, fishNet, vorit, zaslona;

	@SubscribeEvent
	static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> {
			h.register(id("laundry"), laundry = new LaundryLineBlock(Block.Properties.of().strength(.35F).sound(SoundType.WOOL).noCollission().noOcclusion()));
			h.register(id("wooden_toys"), toys = new ToysBlock(Block.Properties.of().strength(.45F).sound(SoundType.WOOD).noCollission().noOcclusion()));
			h.register(id("pond_reeds"), reeds = new DecorBlock(Block.Properties.of().strength(.12F).sound(SoundType.GRASS).noCollission().noOcclusion(),
					0, 0, new double[][] {{3, 0, 3, 13, 24, 13}}));
			h.register(id("vorit"), vorit = new Vorit.WinchBlock(Block.Properties.of().strength(2.5F, 6F).sound(SoundType.WOOD).noOcclusion()));
			h.register(id(Vorit.ZASLONA_ID), zaslona = new DecorBlock(Block.Properties.of().strength(5F, 12F).sound(SoundType.CHAIN).noOcclusion()
					.isSuffocating((st, l, p) -> false).isViewBlocking((st, l, p) -> false), 0, 0, new double[][] {{0, 0, 6, 16, 16, 10}}));
			h.register(id("rybalska_merezha"), fishNet = new Holds.NetBlock(Block.Properties.of().strength(.6F).sound(SoundType.WOOL).noOcclusion().ignitedByLava()));
		});
		event.register(Registries.BLOCK_ENTITY_TYPE, h -> {
			h.register(id("laundry"), DryingLine.TYPE = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(DryingLine::new, laundry).build(null));
			h.register(id("koromyslo"), Holds.YOKE = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Holds.Yoke::new, DecorBlocks.KOROMYSLO).build(null));
			h.register(id("koryto"), Holds.TROUGH = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Holds.Trough::new, DecorBlocks.KORYTO).build(null));
			h.register(id("mangal"), Holds.GRILL = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Holds.Grill::new, DecorBlocks.MANGAL).build(null));
			h.register(id("rybalska_merezha"), Holds.NET = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Holds.Net::new, fishNet).build(null));
			h.register(id("portable_store"), Portable.TYPE = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Portable.Store::new, CityDecorBlocks.SACK,
					net.mcreator.mythologyolenchik.forest.ForestItems.woodlandBasket).build(null));
			h.register(id("pryadka"), Spin.TYPE = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Spin::new, DecorBlocks.PRYADKA).build(null));
			h.register(id("jars"), Clusters.JARS = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Clusters.Jars::new, CityDecorBlocks.APOTHECARY_JARS).build(null));
			h.register(id("display"), Holds.DISPLAY = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(Holds.Display::new, CityDecorBlocks.BREAD_TRAY,
					DecorBlocks.SOFRA, DecorBlocks.RIH, DecorBlocks.SHCHYT).build(null));
			h.register(id("midnyi_posud"), CopperPot.TYPE = net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(CopperPot::new, DecorBlocks.MIDNYI_POSUD).build(null));
		});
		event.register(Registries.ITEM, h -> {
			CopperPot.items(h);
			WoodenBucket.items(h);
			h.register(id("pidhorile"), Holds.BURNT = new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationMod(0.1F).meat()
					.effect(() -> new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.HUNGER, 300, 0), 0.4F).build())));
			h.register(id("pecheni_hryby"), Holds.MUSHROOMS = new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(5).saturationMod(0.6F).build())));
			for (Block block : new Block[] {laundry, toys, reeds, fishNet, vorit, zaslona})
				h.register(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block), new BlockItem(block, new Item.Properties()));
		});
	}

	@SubscribeEvent
	static void tabs(net.minecraftforge.event.BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS)
			for (Block block : new Block[] {laundry, toys, reeds, fishNet, vorit, zaslona})
				event.accept(block);
		if (event.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FOOD_AND_DRINKS) {
			event.accept(Holds.MUSHROOMS);
			event.accept(Holds.BURNT);
		}
	}

	private static Block prop(SoundType sound) {
		return new DecorBlock(Block.Properties.of().strength(.45F).sound(sound).noCollission().noOcclusion(), 0, 0,
				new double[][] {{1, 0, 1, 15, 13, 15}});
	}

	private static ResourceLocation id(String name) {
		return new ResourceLocation("mythology_olenchik", name);
	}
}

