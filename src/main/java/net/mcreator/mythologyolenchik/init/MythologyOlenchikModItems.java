
/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package net.mcreator.mythologyolenchik.init;

import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.common.ForgeSpawnEggItem;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;

import net.mcreator.mythologyolenchik.item.WoodenPipeItem;
import net.mcreator.mythologyolenchik.item.StupaItem;
import net.mcreator.mythologyolenchik.item.PackedPipeItem;
import net.mcreator.mythologyolenchik.item.GroundMushroomItem;
import net.mcreator.mythologyolenchik.item.DomovykNotesItem;
import net.mcreator.mythologyolenchik.MythologyOlenchikMod;

public class MythologyOlenchikModItems {
	public static final DeferredRegister<Item> REGISTRY = DeferredRegister.create(ForgeRegistries.ITEMS, MythologyOlenchikMod.MODID);
	public static final RegistryObject<Item> DOMOVYK_SPAWN_EGG = REGISTRY.register("domovyk_spawn_egg", () -> new ForgeSpawnEggItem(MythologyOlenchikModEntities.DOMOVYK, -10079488, -3355648, new Item.Properties()));
	public static final RegistryObject<Item> RITUAL_OBJECT = block(MythologyOlenchikModBlocks.RITUAL_OBJECT);
	public static final RegistryObject<Item> FOREST_MUSHROOM = block(MythologyOlenchikModBlocks.FOREST_MUSHROOM);
	public static final RegistryObject<Item> STUPA = REGISTRY.register("stupa", () -> new StupaItem());
	public static final RegistryObject<Item> WOODEN_PIPE = REGISTRY.register("wooden_pipe", () -> new WoodenPipeItem());
	public static final RegistryObject<Item> GROUND_MUSHROOM = REGISTRY.register("ground_mushroom", () -> new GroundMushroomItem());
	public static final RegistryObject<Item> PACKED_PIPE = REGISTRY.register("packed_pipe", () -> new PackedPipeItem());
	public static final RegistryObject<Item> DOMOVYK_NOTES = REGISTRY.register("domovyk_notes", () -> new DomovykNotesItem());

	private static RegistryObject<Item> block(RegistryObject<Block> block) {
		return REGISTRY.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
	}
}
