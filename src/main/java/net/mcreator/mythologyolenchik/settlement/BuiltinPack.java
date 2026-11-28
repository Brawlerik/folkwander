package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.AddPackFindersEvent;

import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;

/**
 * Вбудований датапак src/main/resources/olenchik_data: вимикає ванільні селища (порожні теги
 * has_structure/village_*). Лежить окремо, бо MCreator при збірці стирає data/minecraft/tags/worldgen/biome.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BuiltinPack {
	private BuiltinPack() {
	}

	@SubscribeEvent
	public static void onPacks(AddPackFindersEvent event) {
		if (event.getPackType() != PackType.SERVER_DATA)
			return;
		Path path = ModList.get().getModFileById("mythology_olenchik").getFile().findResource("olenchik_data");
		Pack pack = Pack.readMetaAndCreate("mythology_olenchik:no_vanilla_villages", Component.literal("Mythology Olenchik: селища"), true,
				id -> new PathPackResources(id, path, true), PackType.SERVER_DATA, Pack.Position.TOP, PackSource.BUILT_IN);
		if (pack != null)
			event.addRepositorySource(add -> add.accept(pack));
	}
}
