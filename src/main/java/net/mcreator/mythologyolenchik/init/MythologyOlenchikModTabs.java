
/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package net.mcreator.mythologyolenchik.init;

import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.core.registries.Registries;

import net.mcreator.mythologyolenchik.MythologyOlenchikMod;

@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.MOD)
public class MythologyOlenchikModTabs {
	public static final DeferredRegister<CreativeModeTab> REGISTRY = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MythologyOlenchikMod.MODID);

	@SubscribeEvent
	public static void buildTabContentsVanilla(BuildCreativeModeTabContentsEvent tabData) {

		if (tabData.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
			tabData.accept(MythologyOlenchikModBlocks.RITUAL_OBJECT.get().asItem());
		}

		if (tabData.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
			tabData.accept(MythologyOlenchikModItems.DOMOVYK_SPAWN_EGG.get());
		}

		if (tabData.getTabKey() == CreativeModeTabs.INGREDIENTS) {
			tabData.accept(MythologyOlenchikModItems.GROUND_MUSHROOM.get());
		}

		if (tabData.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
			tabData.accept(MythologyOlenchikModBlocks.FOREST_MUSHROOM.get().asItem());
		}

		if (tabData.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
			tabData.accept(MythologyOlenchikModItems.STUPA.get());
			tabData.accept(MythologyOlenchikModItems.WOODEN_PIPE.get());
			tabData.accept(MythologyOlenchikModItems.PACKED_PIPE.get());
			tabData.accept(MythologyOlenchikModItems.DOMOVYK_NOTES.get());
		}
	}
}
