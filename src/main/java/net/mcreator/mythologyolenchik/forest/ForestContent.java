package net.mcreator.mythologyolenchik.forest;

import net.minecraftforge.registries.RegisterEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;

import java.util.LinkedHashMap;
import java.util.Map;

/** Реєстрація ознак світогенерації й звуків прихованих лісів. */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ForestContent {
	public static Feature<NoneFeatureConfiguration> trail, ancientOak, fallenLog, sites, forester, twistedGrove, entGrove;
	public static net.minecraft.world.level.levelgen.placement.PlacementModifierType<ForestSites.NotInSite> notInSite;
	public static net.minecraft.world.entity.EntityType<LisovykEntity> lisovyk;
	public static net.minecraft.world.entity.EntityType<WhiteDeerEntity> whiteDeer;
	public static net.minecraft.world.entity.EntityType<ForestEnt> ent;
	public static net.minecraft.world.entity.EntityType<ForestGuardian> guardian;
	public static net.minecraft.world.entity.EntityType<ForestBird> bird;
	public static net.minecraft.world.entity.EntityType<WildOwlEntity> wildOwl;
	public static net.minecraft.world.entity.EntityType<ForestRoots> roots;
	public static net.minecraft.world.entity.EntityType<ForestFace> face;

	/** Усі звуки лісу (назва → подія). Файли — у assets/mythology_olenchik/sounds/forest. */
	public static final Map<String, SoundEvent> SOUNDS = new LinkedHashMap<>();
	public static SoundEvent hiddenLoop, masterLoop, hiddenAdditions, masterAdditions, masterMusic;
	public static SoundEvent whistle, laugh, call, twig, steps, rustle, creak, masterVoice, growl, hush, heartbeat;

	private ForestContent() {
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation("mythology_olenchik", path);
	}

	private static SoundEvent sound(String name) {
		SoundEvent e = SoundEvent.createVariableRangeEvent(id(name));
		SOUNDS.put(name, e);
		return e;
	}

	@SubscribeEvent
	public static void attributes(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
		event.put(lisovyk, LisovykEntity.createAttributes().build());
		event.put(whiteDeer, WhiteDeerEntity.attributes().build());
		event.put(ent, ForestEnt.attributes().build());
		event.put(guardian, ForestGuardian.attributes().build());
		event.put(bird, ForestBird.attributes().build());
		event.put(wildOwl, WildOwlEntity.attributes().build());
	}

	@SubscribeEvent
	public static void register(RegisterEvent event) {
		event.register(Registries.ENTITY_TYPE, h -> {
			h.register(id("lisovyk"), lisovyk = net.minecraft.world.entity.EntityType.Builder.of(LisovykEntity::new,
					net.minecraft.world.entity.MobCategory.MISC).sized(.7F, 2.2F).clientTrackingRange(10).build("lisovyk"));
			h.register(id("white_deer"), whiteDeer = net.minecraft.world.entity.EntityType.Builder.of(WhiteDeerEntity::new,
					net.minecraft.world.entity.MobCategory.CREATURE).sized(1.1F, 1.7F).clientTrackingRange(10).build("white_deer"));
			h.register(id("forest_ent"), ent = net.minecraft.world.entity.EntityType.Builder.of(ForestEnt::new,
					net.minecraft.world.entity.MobCategory.MONSTER).sized(1.4F, 3.6F).clientTrackingRange(10).build("forest_ent"));
			h.register(id("forest_guardian"), guardian = net.minecraft.world.entity.EntityType.Builder.of(ForestGuardian::new,
					net.minecraft.world.entity.MobCategory.MISC).sized(1.5F, 3.9F).clientTrackingRange(10).build("forest_guardian"));
			h.register(id("woodland_bird"), bird = net.minecraft.world.entity.EntityType.Builder.of(ForestBird::new,
					net.minecraft.world.entity.MobCategory.AMBIENT).sized(.42F, .54F).clientTrackingRange(7).build("woodland_bird"));
			h.register(id("wild_owl"), wildOwl = net.minecraft.world.entity.EntityType.Builder.of(WildOwlEntity::new,
					net.minecraft.world.entity.MobCategory.MISC).sized(.5F, .75F).clientTrackingRange(8).build("wild_owl"));
			h.register(id("living_roots"), roots = net.minecraft.world.entity.EntityType.Builder.<ForestRoots>of(ForestRoots::new,
					net.minecraft.world.entity.MobCategory.MISC).sized(1.1F, 1.2F).clientTrackingRange(8).updateInterval(1).build("living_roots"));
			h.register(id("tree_face"), face = net.minecraft.world.entity.EntityType.Builder.<ForestFace>of(ForestFace::new,
					net.minecraft.world.entity.MobCategory.MISC).sized(.8F, 1.8F).clientTrackingRange(8).updateInterval(5).fireImmune().build("tree_face"));
		});
		event.register(Registries.PLACEMENT_MODIFIER_TYPE,
				h -> h.register(id("not_in_site"), notInSite = () -> ForestSites.NotInSite.CODEC));
		event.register(Registries.FEATURE, h -> {
			h.register(id("forest_sites"), sites = new ForestSites.Sites());
			h.register(id("forest_forester"), forester = new ForestSites.Forester());
			h.register(id("forest_trail"), trail = new ForestFeatures.Trail());
			h.register(id("ancient_oak"), ancientOak = new ForestFeatures.AncientOak());
			h.register(id("fallen_log"), fallenLog = new ForestFeatures.FallenLog());
			h.register(id("twisted_grove"), twistedGrove = new ForestGroves(false));
			h.register(id("ent_grove"), entGrove = new ForestGroves(true));
		});
		event.register(Registries.SOUND_EVENT, h -> {
			hiddenLoop = sound("forest.hidden.loop");
			masterLoop = sound("forest.master.loop");
			hiddenAdditions = sound("forest.hidden.additions");
			masterAdditions = sound("forest.master.additions");
			masterMusic = sound("forest.master.music");
			whistle = sound("forest.whistle");
			laugh = sound("forest.laugh");
			call = sound("forest.call");
			twig = sound("forest.twig");
			steps = sound("forest.steps");
			rustle = sound("forest.rustle");
			creak = sound("forest.creak");
			masterVoice = sound("forest.master_voice");
			growl = sound("forest.growl");
			hush = sound("forest.hush");
			heartbeat = sound("forest.heartbeat");
			SOUNDS.forEach((n, e) -> h.register(id(n), e));
		});
	}
}
