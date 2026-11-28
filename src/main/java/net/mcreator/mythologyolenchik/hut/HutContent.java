package net.mcreator.mythologyolenchik.hut;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;

/** Реєстрація хатинок на курячих ніжках: серце, драбина, невидимі ноги, предмети для креативу, хата-моб. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class HutContent {
	public static Block heart, ladder, legBlock;
	public static final Item[] placers = new Item[HutKind.values().length];
	public static BlockEntityType<HutHeartBlockEntity> heartEntity;
	public static EntityType<HutEntity> chickenHut;
	public static EntityType<HutWitchEntity> witch;
	public static EntityType<HutSnakeEntity> snake;
	public static Item witchEgg, snakeEgg;

	private HutContent() {
	}

	private static ResourceLocation id(String path) {
		return new ResourceLocation("mythology_olenchik", path);
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.BLOCK, h -> {
			h.register(id("hut_heart"), heart = new HutHeartBlock());
			h.register(id("hut_ladder"), ladder = new HutLadderBlock());
			h.register(id("hut_leg"), legBlock = new HutLegBlock());
		});
		event.register(Registries.BLOCK_ENTITY_TYPE, h -> h.register(id("hut_heart"), heartEntity = BlockEntityType.Builder.of(HutHeartBlockEntity::new, heart).build(null)));
		event.register(Registries.ITEM, h -> {
			for (HutKind k : HutKind.values())
				h.register(id("hut_" + k.id), placers[k.ordinal()] = new HutPlacerItem(k));
			h.register(id("hut_witch_spawn_egg"), witchEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> witch, 0x3B3328, 0x6E8F3A, new Item.Properties()));
			h.register(id("hut_snake_spawn_egg"), snakeEgg = new net.minecraftforge.common.ForgeSpawnEggItem(() -> snake, 0x1C1E1A, 0xE8C832, new Item.Properties()));
		});
		event.register(Registries.ENTITY_TYPE, h -> h.register(id("chicken_hut"), chickenHut = EntityType.Builder.<HutEntity>of(HutEntity::new, MobCategory.MISC)
				.sized(2.6F, 5.5F).clientTrackingRange(12).fireImmune().build("chicken_hut")));
		event.register(Registries.ENTITY_TYPE, h -> h.register(id("hut_witch"), witch = EntityType.Builder.<HutWitchEntity>of(HutWitchEntity::new, MobCategory.MISC)
				.sized(0.6F, 1.5F).clientTrackingRange(10).build("hut_witch")));
		event.register(Registries.ENTITY_TYPE, h -> h.register(id("hut_snake"), snake = EntityType.Builder.<HutSnakeEntity>of(HutSnakeEntity::new, MobCategory.MISC)
				.sized(0.6F, 0.3F).clientTrackingRange(8).build("hut_snake")));
	}

	@SubscribeEvent
	public static void attributes(EntityAttributeCreationEvent event) {
		event.put(chickenHut, HutEntity.createAttributes().build());
		event.put(witch, HutWitchEntity.createAttributes().build());
		event.put(snake, HutSnakeEntity.createAttributes().build());
	}
}
