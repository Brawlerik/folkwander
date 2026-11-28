package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

/** Реєстр для цвинтарних історій (упир, Вій): блоки, предмети, моби, звуки. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GraveContent {
	public static GraveBlocks.Coffin coffin;
	public static Block leaningCross, brokenTomb, desk, mirror, mechanism;
	public static Item deskItem, mirrorItem, mechanismItem, coffinItem, leaningCrossItem, brokenTombItem, medallion, upyrEgg;
	public static EntityType<UpyrEntity> upyr;
	public static SoundEvent upyrKnock, upyrGroan, upyrWhisper, viyVoice, viyStep, viyLids, viyRumble, viyCall;

	private GraveContent() {
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation("mythology_olenchik", path);
	}

	private static SoundEvent sound(RegisterEvent.RegisterHelper<SoundEvent> h, String name) {
		SoundEvent e = SoundEvent.createVariableRangeEvent(id(name));
		h.register(id(name), e);
		return e;
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> {
			h.register(id("truna"), coffin = new GraveBlocks.Coffin());
			h.register(id("khrest_pokhylenyi"), leaningCross = new GraveBlocks.Shaped(
					BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(1.5F).sound(SoundType.WOOD), Block.box(5, 0, 5, 11, 16, 11)));
			h.register(id("nadhrobok_rozbytyi"), brokenTomb = new GraveBlocks.Shaped(
					BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.5F, 6F).sound(SoundType.STONE).requiresCorrectToolForDrops(),
					Block.box(1, 0, 1, 15, 9, 15)));
			h.register(id("pysmovyi_stil"), desk = new ViyBlocks.Desk());
			h.register(id("obertove_dzerkalo"), mirror = new ViyBlocks.Mirror());
			h.register(id("vorit_zaslony"), mechanism = new ViyBlocks.Winch());
		});
		event.register(Registries.ENTITY_TYPE, h -> h.register(id("upyr"), upyr = EntityType.Builder.<UpyrEntity>of(UpyrEntity::new, MobCategory.MONSTER)
				.sized(0.6F, 1.9F).clientTrackingRange(10).build("upyr")));
		event.register(Registries.ITEM, h -> {
			h.register(id("truna"), coffinItem = new BlockItem(coffin, new Item.Properties()));
			h.register(id("khrest_pokhylenyi"), leaningCrossItem = new BlockItem(leaningCross, new Item.Properties()));
			h.register(id("nadhrobok_rozbytyi"), brokenTombItem = new BlockItem(brokenTomb, new Item.Properties()));
			h.register(id("pysmovyi_stil"), deskItem = new BlockItem(desk, new Item.Properties()));
			h.register(id("obertove_dzerkalo"), mirrorItem = new BlockItem(mirror, new Item.Properties()));
			h.register(id("vorit_zaslony"), mechanismItem = new BlockItem(mechanism, new Item.Properties()));
			h.register(id("rodynnyi_medalion"), medallion = new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));
			h.register(id("upyr_spawn_egg"), upyrEgg = new ForgeSpawnEggItem(() -> upyr, 0x9AA28E, 0x4E3E2C, new Item.Properties()));
		});
		event.register(Registries.SOUND_EVENT, h -> {
			upyrKnock = sound(h, "upyr.knock");
			upyrGroan = sound(h, "upyr.groan");
			upyrWhisper = sound(h, "upyr.whisper");
			viyVoice = sound(h, "viy.voice");
			viyStep = sound(h, "viy.step");
			viyLids = sound(h, "viy.lids");
			viyRumble = sound(h, "viy.rumble");
			viyCall = sound(h, "viy.call");
		});
	}

	@SubscribeEvent
	public static void attributes(EntityAttributeCreationEvent event) {
		event.put(upyr, UpyrEntity.createAttributes().build());
	}

	@SubscribeEvent
	public static void tabs(BuildCreativeModeTabContentsEvent event) {
		if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
			event.accept(coffinItem);
			event.accept(leaningCrossItem);
			event.accept(brokenTombItem);
			event.accept(deskItem);
			event.accept(mirrorItem);
			event.accept(mechanismItem);
		}
		if (event.getTabKey() == CreativeModeTabs.INGREDIENTS)
			event.accept(medallion);
		if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS)
			event.accept(upyrEgg);
	}
}
