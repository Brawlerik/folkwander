package net.mcreator.mythologyolenchik.forest;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Лісовий олень (ТЗ VII.1): природна поява в лісах (biome_modifier deer_spawns) і скинутий ріг. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class Deer {
	private Deer() {}

	public static Item ANTLER;

	@SubscribeEvent
	static void register(RegisterEvent event) {
		event.register(Registries.ITEM, h -> h.register(new ResourceLocation("mythology_olenchik", "deer_antler"), ANTLER = new Item(new Item.Properties())));
	}

	@SubscribeEvent
	static void placements(SpawnPlacementRegisterEvent event) {
		event.register(ForestContent.whiteDeer, SpawnPlacements.Type.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, WhiteDeerEntity::canSpawn,
				SpawnPlacementRegisterEvent.Operation.REPLACE);
	}

	@SubscribeEvent
	static void tabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.INGREDIENTS)
			event.accept(ANTLER);
	}
}
