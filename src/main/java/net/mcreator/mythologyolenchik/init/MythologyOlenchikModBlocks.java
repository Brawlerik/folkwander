
/*
 *    MCreator note: This file will be REGENERATED on each build.
 */
package net.mcreator.mythologyolenchik.init;

import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.DeferredRegister;

import net.minecraft.world.level.block.Block;

import net.mcreator.mythologyolenchik.block.RitualObjectBlock;
import net.mcreator.mythologyolenchik.block.ForestMushroomBlock;
import net.mcreator.mythologyolenchik.MythologyOlenchikMod;

public class MythologyOlenchikModBlocks {
	public static final DeferredRegister<Block> REGISTRY = DeferredRegister.create(ForgeRegistries.BLOCKS, MythologyOlenchikMod.MODID);
	public static final RegistryObject<Block> RITUAL_OBJECT = REGISTRY.register("ritual_object", () -> new RitualObjectBlock());
	public static final RegistryObject<Block> FOREST_MUSHROOM = REGISTRY.register("forest_mushroom", () -> new ForestMushroomBlock());
}
