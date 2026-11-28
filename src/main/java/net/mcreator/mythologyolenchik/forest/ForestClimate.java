package net.mcreator.mythologyolenchik.forest;

import com.google.common.base.Suppliers;
import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.MapCodec;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.level.LevelEvent;

import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.Level;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

/**
 * Вбудовує приховані ліси у ванільний верхній світ без TerraBlender і mixin.
 *
 * Кліматична «температура» в межах лісу підміняється позначкою 3 (звичайний ліс) або 4 (головний).
 * Ванільні біоми мають температуру в межах [-1, 1], тож ці значення бачать лише наші записи
 * в списку параметрів. Рельєф, ріки й печери лишаються ванільними.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ForestClimate {
	private static final Logger LOG = LogUtils.getLogger();
	public static final ResourceKey<Biome> HIDDEN = ResourceKey.create(Registries.BIOME, new ResourceLocation("mythology_olenchik", "hidden_forest"));
	public static final ResourceKey<Biome> MASTER = ResourceKey.create(Registries.BIOME, new ResourceLocation("mythology_olenchik", "master_forest"));
	static final double T_HIDDEN = 3.0, T_MASTER = 4.0;

	private ForestClimate() {
	}

	public static boolean isForest(Holder<Biome> b) {
		return b.is(HIDDEN) || b.is(MASTER);
	}

	// ---------------------------------------------------------------- список біомів

	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void aboutToStart(ServerAboutToStartEvent event) {
		try {
			var access = event.getServer().registryAccess();
			Registry<LevelStem> stems = access.registryOrThrow(Registries.LEVEL_STEM);
			LevelStem ow = stems.get(LevelStem.OVERWORLD);
			if (ow == null || !(ow.generator().getBiomeSource() instanceof MultiNoiseBiomeSource src))
				return;
			Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
			Optional<Holder.Reference<Biome>> hidden = biomes.getHolder(HIDDEN), master = biomes.getHolder(MASTER);
			if (hidden.isEmpty() || master.isEmpty())
				return;
			Field ef = field(MultiNoiseBiomeSource.class, Either.class);
			@SuppressWarnings("unchecked")
			Either<Climate.ParameterList<Holder<Biome>>, Holder<MultiNoiseBiomeSourceParameterList>> either = (Either<Climate.ParameterList<Holder<Biome>>, Holder<MultiNoiseBiomeSourceParameterList>>) ef.get(src);
			Climate.ParameterList<Holder<Biome>> extended;
			if (either.right().isPresent()) {
				MultiNoiseBiomeSourceParameterList pl = either.right().get().value();
				Field pf = field(MultiNoiseBiomeSourceParameterList.class, Climate.ParameterList.class);
				@SuppressWarnings("unchecked")
				Climate.ParameterList<Holder<Biome>> old = (Climate.ParameterList<Holder<Biome>>) pf.get(pl);
				extended = extend(old, hidden.get(), master.get());
				if (extended == old)
					return;
				pf.set(pl, extended);
			} else {
				Climate.ParameterList<Holder<Biome>> old = either.left().get();
				extended = extend(old, hidden.get(), master.get());
				if (extended == old)
					return;
				ef.set(src, Either.left(extended));
			}
			// скинути запам'ятовані списки можливих біомів і порядку ознак
			Set<Holder<Biome>> possible = extended.values().stream().map(Pair::getSecond).collect(Collectors.toUnmodifiableSet());
			field(BiomeSource.class, Supplier.class).set(src, Suppliers.ofInstance(possible));
			ChunkGenerator gen = ow.generator();
			@SuppressWarnings("unchecked")
			Function<Holder<Biome>, BiomeGenerationSettings> getter = (Function<Holder<Biome>, BiomeGenerationSettings>) field(ChunkGenerator.class, Function.class).get(gen);
			Supplier<List<FeatureSorter.StepFeatureData>> steps = Suppliers.memoize(() -> FeatureSorter.buildFeaturesPerStep(List.copyOf(possible), b -> getter.apply(b).features(), true));
			field(ChunkGenerator.class, Supplier.class).set(gen, steps);
			LOG.info("[ліси] приховані ліси вбудовано у верхній світ");
		} catch (Throwable t) {
			LOG.error("[ліси] не вдалося вбудувати приховані ліси", t);
		}
	}

	private static Climate.ParameterList<Holder<Biome>> extend(Climate.ParameterList<Holder<Biome>> old, Holder<Biome> hidden, Holder<Biome> master) {
		for (Pair<Climate.ParameterPoint, Holder<Biome>> p : old.values())
			if (isForest(p.getSecond()))
				return old;
		List<Pair<Climate.ParameterPoint, Holder<Biome>>> list = new ArrayList<>(old.values());
		Climate.Parameter any = Climate.Parameter.span(-2f, 2f);
		Climate.Parameter surface = Climate.Parameter.span(-1f, 0.15f);
		list.add(Pair.of(Climate.parameters(Climate.Parameter.span(2.9f, 3.1f), any, any, any, surface, any, 0f), hidden));
		list.add(Pair.of(Climate.parameters(Climate.Parameter.span(3.9f, 4.1f), any, any, any, surface, any, 0f), master));
		return new Climate.ParameterList<>(list);
	}

	// ---------------------------------------------------------------- позначка в кліматі

	@SubscribeEvent
	public static void levelLoad(LevelEvent.Load event) {
		if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD)
			return;
		try {
			RandomState rs = level.getChunkSource().randomState();
			NoiseRouter r = rs.router();
			if (r.temperature() instanceof Marker)
				return;
			ChunkGenerator generator = level.getChunkSource().getGenerator();
			HiddenForests layout = new HiddenForests(level.getSeed(), r.continents(), r.erosion(), (x, z, water) ->
					generator.getBaseHeight(x, z, water ? net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG
							: net.minecraft.world.level.levelgen.Heightmap.Types.OCEAN_FLOOR_WG, level, rs), ForestSize.radius(level));
			HiddenForests.install(layout);
			DensityFunction temp = new Marker(r.temperature(), r.continents(), r.depth(), r.ridges(), layout);
			NoiseRouter nr = new NoiseRouter(r.barrierNoise(), r.fluidLevelFloodednessNoise(), r.fluidLevelSpreadNoise(), r.lavaNoise(), temp, r.vegetation(), r.continents(), r.erosion(), r.depth(), r.ridges(),
					r.initialDensityWithoutJaggedness(), r.finalDensity(), r.veinToggle(), r.veinRidged(), r.veinGap());
			field(RandomState.class, NoiseRouter.class).set(rs, nr);
			Climate.Sampler s = rs.sampler();
			Climate.Sampler ns = new Climate.Sampler(new Marker(s.temperature(), s.continentalness(), s.depth(), s.weirdness(), layout), s.humidity(), s.continentalness(), s.erosion(), s.depth(), s.weirdness(), s.spawnTarget());
			field(RandomState.class, Climate.Sampler.class).set(rs, ns);
			HiddenForests.Forest m = layout.master();
			LOG.info("[ліси] головний ліс Господаря: {} {}", m.cx, m.cz);
		} catch (Throwable t) {
			LOG.error("[ліси] не вдалося позначити приховані ліси в кліматі", t);
		}
	}

	@SubscribeEvent
	public static void levelUnload(LevelEvent.Unload event) {
		if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD)
			HiddenForests.install(null);
	}

	/** Температура з позначкою прихованого лісу. */
	record Marker(DensityFunction inner, DensityFunction cont, DensityFunction depth, DensityFunction ridges, HiddenForests layout) implements DensityFunction {
		@Override
		public double compute(FunctionContext ctx) {
			HiddenForests.Forest f = layout.at(ctx.blockX(), ctx.blockZ());
			if (f == null || depth.compute(ctx) > 0.15 || cont.compute(ctx) < -0.11 || Math.abs(ridges.compute(ctx)) < 0.05)
				return inner.compute(ctx);
			return f.master ? T_MASTER : T_HIDDEN;
		}

		@Override
		public void fillArray(double[] arr, ContextProvider provider) {
			provider.fillAllDirectly(arr, this);
		}

		@Override
		public DensityFunction mapAll(Visitor v) {
			return v.apply(new Marker(inner.mapAll(v), cont.mapAll(v), depth.mapAll(v), ridges.mapAll(v), layout));
		}

		@Override
		public double minValue() {
			return Math.min(inner.minValue(), T_HIDDEN);
		}

		@Override
		public double maxValue() {
			return Math.max(inner.maxValue(), T_MASTER);
		}

		@Override
		public KeyDispatchDataCodec<? extends DensityFunction> codec() {
			return KeyDispatchDataCodec.of(MapCodec.unit(this));
		}
	}

	// ---------------------------------------------------------------- рефлексія

	static Field field(Class<?> owner, Class<?> type) throws NoSuchFieldException {
		for (Field f : owner.getDeclaredFields())
			if (!Modifier.isStatic(f.getModifiers()) && f.getType() == type) {
				f.setAccessible(true);
				return f;
			}
		throw new NoSuchFieldException(owner.getSimpleName() + " має поле " + type.getSimpleName());
	}
}
