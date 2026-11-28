
/*
 *	MCreator note: This file will be REGENERATED on each build.
 */
package net.mcreator.mythologyolenchik.init;

import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.common.extensions.IForgeMenuType;

import net.minecraft.world.inventory.MenuType;

import net.mcreator.mythologyolenchik.world.inventory.DomovykDialogueMenu;
import net.mcreator.mythologyolenchik.MythologyOlenchikMod;

public class MythologyOlenchikModMenus {
	public static final DeferredRegister<MenuType<?>> REGISTRY = DeferredRegister.create(ForgeRegistries.MENU_TYPES, MythologyOlenchikMod.MODID);
	public static final RegistryObject<MenuType<DomovykDialogueMenu>> DOMOVYK_DIALOGUE = REGISTRY.register("domovyk_dialogue", () -> IForgeMenuType.create(DomovykDialogueMenu::new));
}
