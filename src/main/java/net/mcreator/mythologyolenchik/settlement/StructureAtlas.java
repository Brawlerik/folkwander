package net.mcreator.mythologyolenchik.settlement;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class StructureAtlas {
	private static final String MOD = "mythology_olenchik";
	private static final Map<StructureTemplateManager, Map<ResourceLocation, Optional<BlockPos>>> OFFSETS = new WeakHashMap<>();
	private static final Map<UUID, Selection> EDITS = new HashMap<>();
	private static final ArrayDeque<Runnable> BUILD = new ArrayDeque<>();

	private record Selection(BlockPos origin, BlockPos first, BlockPos last) {}

	private StructureAtlas() {}

	@SubscribeEvent
	public static void commands(RegisterCommandsEvent event) {
		var root = Commands.literal("atlas").requires(source -> source.hasPermission(2));
		root.then(Commands.literal("build").executes(ctx -> {
			var player = ctx.getSource().getPlayerOrException();
			var level = player.serverLevel();
			if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource) || level.dimension() != Level.OVERWORLD
					|| !BUILD.isEmpty()) {
				ctx.getSource().sendFailure(Component.literal("Атлас будується у пласкому Надсвіті. Якщо будівництво вже йде, дочекайся кінця."));
				return 0;
			}
			BlockPos origin = player.blockPosition().below().offset(12, 0, 12);
			if (origin.getY() < level.getMinBuildHeight() + 64) {
				ctx.getSource().sendFailure(Component.literal("Потрібен плаский світ із поверхнею на Y ≥ 0. Обери шаблон «Атлас Оленчика»."));
				return 0;
			}
			int count = enqueue(level, origin);
			ctx.getSource().sendSuccess(() -> Component.literal("Атлас будується від " + origin.toShortString() + ". Секцій: " + count), true);
			return count;
		}));
		for (String point : new String[] {"origin", "pos1", "pos2"}) {
			root.then(Commands.literal(point).then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(ctx -> {
				var player = ctx.getSource().getPlayerOrException();
				BlockPos pos = BlockPosArgument.getBlockPos(ctx, "pos");
				var old = EDITS.getOrDefault(player.getUUID(), new Selection(null, null, null));
				EDITS.put(player.getUUID(), switch (point) {
					case "origin" -> new Selection(pos, old.first, old.last);
					case "pos1" -> new Selection(old.origin, pos, old.last);
					default -> new Selection(old.origin, old.first, pos);
				});
				ctx.getSource().sendSuccess(() -> Component.literal(point + " · " + pos.toShortString()), false);
				return 1;
			})));
		}
		root.then(Commands.literal("save").then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> {
			var player = ctx.getSource().getPlayerOrException();
			var selection = EDITS.get(player.getUUID());
			String id = StringArgumentType.getString(ctx, "id");
			if (!id.matches("(village|city)_[a-z0-9_]+") || selection == null
					|| selection.origin == null || selection.first == null || selection.last == null) {
				ctx.getSource().sendFailure(Component.literal("Вкажи origin, pos1, pos2 і код будівлі з таблички."));
				return 0;
			}
			return save(player, selection, id);
		})));
		root.then(Commands.literal("id").then(Commands.argument("sign", BlockPosArgument.blockPos()).executes(ctx -> {
			BlockPos pos = BlockPosArgument.getLoadedBlockPos(ctx, "sign");
			if (!(ctx.getSource().getLevel().getBlockEntity(pos) instanceof SignBlockEntity sign)) {
				ctx.getSource().sendFailure(Component.literal("Вкажи координати таблички експоната."));
				return 0;
			}
			StringBuilder key = new StringBuilder();
			for (int line = 0; line < 4; line++)
				key.append(sign.getBackText().getMessage(line, false).getString());
			String code = key.isEmpty()
					? sign.getFrontText().getMessage(2, false).getString() + sign.getFrontText().getMessage(3, false).getString()
					: key.toString();
			if (code.isBlank())
				return 0;
			String id = squareCode(code);
			ctx.getSource().sendSuccess(() -> Component.literal(id).withStyle(st -> st.withClickEvent(
					new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.COPY_TO_CLIPBOARD, id))), false);
			return 1;
		})));
		event.getDispatcher().register(Commands.literal("olenchik").then(root));
	}

	private static int save(ServerPlayer player, Selection selection, String id) {
		var level = player.serverLevel();
		var bounds = BoundingBox.fromCorners(selection.first, selection.last);
		var min = new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
		var size = new BlockPos(bounds.getXSpan(), bounds.getYSpan(), bounds.getZSpan());
		var offset = min.subtract(selection.origin);
		if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource)
				|| size.getX() > 48 || size.getY() > 80 || size.getZ() > 48
				|| min.getY() < level.getMinBuildHeight() || bounds.maxY() >= level.getMaxBuildHeight()
				|| Math.abs(offset.getX()) > 6 || Math.abs(offset.getZ()) > 6 || Math.abs(offset.getY()) > 24) {
			player.sendSystemMessage(Component.literal("Вибір має бути в пласкому світі, до 48×80×48 і біля позначеного початку."));
			return 0;
		}
		loadArea(level, bounds);
		var manager = level.getStructureManager();
		var key = key(id);
		var template = manager.getOrCreate(key);
		template.fillFromWorld(level, min, size, false, Blocks.STRUCTURE_VOID);
		var data = template.save(new CompoundTag());
		data.putIntArray("OlenchykOffset", new int[] {offset.getX(), offset.getY(), offset.getZ()});
		try {
			Path output = worldTemplate(level, key);
			Files.createDirectories(output.getParent());
			NbtIo.writeCompressed(data, output.toFile());
			offsets(manager).put(key, Optional.of(offset));
		} catch (IOException e) {
			player.sendSystemMessage(Component.literal("Не вдалося записати шаблон у світ."));
			return 0;
		}
		Path dir = level.getServer().getServerDirectory().toPath().toAbsolutePath().normalize();
		String configured = System.getProperty("olenchik.structureSources");
		Path project = configured == null ? dir : Path.of(configured).toAbsolutePath().normalize();
		if (configured == null)
			while (project != null && !Files.isRegularFile(project.resolve("mythology_olenchik.mcreator")))
				project = project.getParent();
		if (project != null) {
			Path output = project.resolve("src/main/resources/data/" + MOD + "/structures/editor/" + id + ".nbt");
			try {
				Files.createDirectories(output.getParent());
				NbtIo.writeCompressed(data, output.toFile());
			} catch (IOException e) {
				player.sendSystemMessage(Component.literal("Шаблон у світі збережено. Запис до вихідних ресурсів не вдався."));
				return 1;
			}
		}
		player.sendSystemMessage(Component.literal(project == null ? "Шаблон записано в цей світ: " + key : "Шаблон записано в світ і вихідні ресурси: " + key));
		return 1;
	}

	private static String squareCode(String code) {
		int index = code.indexOf("_square_");
		if (index < 0)
			return code;
		boolean city = code.startsWith("city_");
		int width = 2 * SettlementStructure.squareR(city) + 1;
		return code.substring(0, index) + "_square_" + width + "_" + width + "_4_" + width + "_" + width + "_0_" + (city ? 1 : 0);
	}

	private static ResourceLocation key(String id) {
		return new ResourceLocation(MOD, "editor/" + id);
	}

	static String id(Culture c, BuildingType t, boolean city, int w, int d, int h, int pw, int pd, boolean garden, boolean fenced) {
		return (city ? "city_" : "village_") + c.id + "_" + t.name().toLowerCase(Locale.ROOT)
				+ "_" + w + "_" + d + "_" + h + "_" + pw + "_" + pd + "_" + (garden ? 1 : 0) + "_" + (fenced ? 1 : 0);
	}

	private static synchronized Map<ResourceLocation, Optional<BlockPos>> offsets(StructureTemplateManager manager) {
		return OFFSETS.computeIfAbsent(manager, ignored -> new ConcurrentHashMap<>());
	}

	private static Path worldTemplate(ServerLevel level, ResourceLocation key) {
		return level.getServer().getWorldPath(LevelResource.GENERATED_DIR).resolve(MOD).resolve("structures").resolve(key.getPath() + ".nbt");
	}

	private static Optional<BlockPos> readOffset(ServerLevel level, ResourceLocation key) {
		try {
			Path file = worldTemplate(level, key);
			CompoundTag data;
			if (Files.isRegularFile(file))
				data = NbtIo.readCompressed(file.toFile());
			else {
				var resource = level.getServer().getResourceManager().getResource(new ResourceLocation(MOD, "structures/" + key.getPath() + ".nbt"));
				if (resource.isEmpty())
					return Optional.empty();
				try (var in = resource.get().open()) {
					data = NbtIo.readCompressed(in);
				}
			}
			int[] offset = data.getIntArray("OlenchykOffset");
			return offset.length == 3 ? Optional.of(new BlockPos(offset[0], offset[1], offset[2])) : Optional.empty();
		} catch (IOException e) {
			com.mojang.logging.LogUtils.getLogger().warn("Could not read atlas template {}", key, e);
			return Optional.empty();
		}
	}

	static void apply(WorldGenLevel world, BoundingBox section, BlockPos origin, Direction facing, String id, RandomSource random) {
		ServerLevel level = world.getLevel();
		var manager = level.getStructureManager();
		var key = key(id);
		var offset = offsets(manager).computeIfAbsent(key, ignored -> readOffset(level, key));
		if (offset.isEmpty())
			return;
		manager.get(key).ifPresent(template -> {
			var delta = offset.get();
			var corner = Builder.toWorld(origin, facing, delta.getX(), delta.getY(), delta.getZ());
			var settings = new StructurePlaceSettings().setRotation(Builder.rotationFor(facing)).setIgnoreEntities(true).setBoundingBox(section);
			template.placeInWorld(world, corner, corner, settings, random, 2);
		});
	}

	public static boolean building() {
		return !BUILD.isEmpty();
	}

	public static int enqueue(ServerLevel level, BlockPos origin) {
		int sample = 0;
		var rng = RandomSource.create(20261126);
		for (Culture culture : Culture.values()) {
			for (BuildingType type : new BuildingType[] {BuildingType.SQUARE, BuildingType.HOUSE, BuildingType.RICH_HOUSE, BuildingType.ELDER,
					BuildingType.PUSTKA, BuildingType.SHRINE, BuildingType.SMITHY, BuildingType.TAVERN, BuildingType.MILL, BuildingType.BARN,
					BuildingType.GRANARY, BuildingType.BAKERY, BuildingType.WHEELWRIGHT, BuildingType.BATHHOUSE}) {
				int[] dim = RuralBuildings.applies(type) ? RuralBuildings.size(type) : SettlementStructure.size(type, culture, rng);
				if (type == BuildingType.SHRINE && culture.shrine == Culture.Shrine.BAROQUE)
					dim = new int[] {ViyChurch.W, ViyChurch.D, 8};
				int[] fixed = dim;
				var point = exhibit(origin, sample++);
				boolean home = Village.isHouse(type) && type != BuildingType.PUSTKA;
				BUILD.add(() -> plot(level, point, culture, type, fixed[0], fixed[1], fixed[2], fixed[0] + (home ? 8 : 5),
						fixed[1] + (home ? 25 : type == BuildingType.SHRINE ? 17 : 10), home, true, false));
			}
		}
		for (BuildingType type : BuildingType.values()) {
			if (type != BuildingType.SQUARE && type != BuildingType.TOWNHOUSE && type != BuildingType.SHOP
					&& type.ordinal() < BuildingType.BARRACKS.ordinal() && type != BuildingType.SHRINE && type != BuildingType.TAVERN)
				continue;
			if (type.ordinal() >= BuildingType.GRANARY.ordinal())
				continue;
			var point = exhibit(origin, sample++);
			int[] dim = SettlementStructure.atlasCitySize(type);
			BUILD.add(() -> plot(level, point, Culture.NADDNIPRO, type, dim[0], dim[1], dim[2], dim[3], dim[4], false, false, true));
		}
		for (var kind : CityShops.Kind.values()) {
			if (kind == CityShops.Kind.BAKERY)
				continue;
			var point = exhibit(origin, sample++);
			BUILD.add(() -> plot(level, point, Culture.NADDNIPRO, BuildingType.SHOP, 11, 12, kind.ordinal() + 1, 12, 15, false, false, true));
		}
		for (Farmyard.Style style : Farmyard.Style.values()) {
			var point = exhibit(origin, sample++);
			BUILD.add(() -> {
				loadArea(level, new BoundingBox(point.offset(-22, -8, -7)).encapsulate(point.offset(22, 12, 36)));
				var farm = Farmyard.plan(style, point, Direction.SOUTH, 20261126);
				Farmyard.buildPaths(level, farm, java.util.List.of());
				Farmyard.plots(level, farm, style, RandomSource.create(20261126));
				Farmyard.supplyCorner(level, farm, style);
				sign(level, point.north(3), "Польовий двір", style.title, "farm_" + style.name().toLowerCase(Locale.ROOT));
			});
		}
		for (int site : net.mcreator.mythologyolenchik.forest.ForestSites.atlasSites()) {
			var point = exhibit(origin, sample++).offset(40, 0, 40);
			BUILD.add(() -> {
				loadArea(level, new BoundingBox(point.offset(-40, -12, -40)).encapsulate(point.offset(40, 28, 40)));
				net.mcreator.mythologyolenchik.forest.ForestSites.atlasPlace(level, point, site);
				sign(level, point.north(34), "Лісова споруда", net.mcreator.mythologyolenchik.forest.ForestSites.atlasName(site), "forest_" + site);
			});
		}
		for (VillagePonds.Shape shape : VillagePonds.Shape.values()) {
			var point = origin.offset(128 * shape.ordinal(), 0, 1900);
			BUILD.add(() -> {
				loadArea(level, BoundingBox.fromCorners(point.offset(-shape.half - 1, -12, -2), point.offset(shape.half + 1, 8, shape.length + 1)));
				VillagePonds.build(level, point, Direction.SOUTH, shape, RandomSource.create(42));
				sign(level, point.north(3), "Ставок", shape.name(), "pond_" + shape.name().toLowerCase(Locale.ROOT));
			});
			sample++;
		}
		var roadInn = exhibit(origin, sample++);
		BUILD.add(() -> plot(level, roadInn, Culture.NADDNIPRO, BuildingType.TAVERN, Inns.W, Inns.D, Inns.H, Inns.PW, Inns.PD, false, false, false));
		var deep = exhibit(origin, sample++);
		var state = new CompoundTag();
		BUILD.add(() -> {
			loadArea(level, new BoundingBox(deep.offset(-20, -60, -4)).encapsulate(deep.offset(20, 12, 35)));
			sign(level, deep.north(3), "Підземелля", "Ворота до пекла", "deep_gate");
		});
		var deepArea = BoundingBox.fromCorners(deep.offset(-20, -60, -4), deep.offset(20, 12, 35));
		for (int i = 0; i < 20; i++)
			BUILD.add(() -> {
				if (!state.getBoolean("Built")) {
					loadArea(level, deepArea);
					DeepGate.buildSlice(level, state, deep);
				}
			});
		for (Community.Project project : new Community.Project[] {Community.Project.WELL, Community.Project.SCHOOL, Community.Project.BELFRY, Community.Project.FAIR}) {
			var point = exhibit(origin, sample++);
			BUILD.add(() -> {
				var area = BoundingBox.fromCorners(point.offset(-4, -12, -4), point.offset(28, 36, 32));
				loadArea(level, area);
				var builder = new Builder(level, area, point, Direction.NORTH);
				Community.atlasBuild(builder, Culture.NADDNIPRO, project);
				builder.finish();
				sign(level, point.north(3), project.title, "Толока", "community_" + project.name().toLowerCase(Locale.ROOT));
			});
		}
		var market = exhibit(origin, sample++);
		BUILD.add(() -> special(level, market, "Великий ярмарок", "road_fair", b -> Fairs.build(b, Culture.NADDNIPRO)));
		var post = exhibit(origin, sample++);
		BUILD.add(() -> special(level, post, "Поштова станція", "road_post", b -> PostStations.build(b, Culture.NADDNIPRO)));
		var oldMill = exhibit(origin, sample++);
		BUILD.add(() -> special(level, oldMill, "Млин із нечистю", "road_old_mill", b -> Mill.atlasBuild(level, oldMill)));
		sample = enqueueWayside(level, origin, sample);
		int layout = 0;
		for (Culture c : Culture.values()) {
			var point = origin.offset(180 + layout++ * 280, 0, -260);
			BUILD.add(() -> {
				SettlementStructure.atlasSettlement(level, point, c, false);
				sign(level, point.north(7), c.title, "Ціле село", "settlement_" + c.id);
			});
		}
		var city = origin.offset(200, 0, -800);
		BUILD.add(() -> {
			SettlementStructure.atlasSettlement(level, city, Culture.NADDNIPRO, true);
			sign(level, city.north(8), "Ціле місто", "Міська генерація", "city");
		});
		return sample + layout + 1;
	}

	static int enqueueWayside(ServerLevel level, BlockPos origin, int sample) {
		for (var site : WaysideSites.Site.values()) {
			var point = exhibit(origin, sample++).offset(19, 0, 19);
			BUILD.add(() -> {
				loadArea(level, WaysideSites.bounds(point, site));
				WaysideSites.atlas(level, point, site);
				sign(level, point.north(site.radius + 2), site.title, "Дикі околиці", site.id);
			});
		}
		for (var style : BridgeStyles.Style.values()) {
			var point = exhibit(origin, sample++).offset(16, 0, 16);
			BUILD.add(() -> special(level, point, style.title, style.id, b -> BridgeStyles.atlas(level, b, style)));
		}
		return sample;
	}

	private static void special(ServerLevel level, BlockPos point, String title, String id, java.util.function.Consumer<Builder> build) {
		var area = BoundingBox.fromCorners(point.offset(-8, -20, -8), point.offset(42, 42, 36));
		loadArea(level, area);
		var builder = new Builder(level, area, point, Direction.NORTH);
		build.accept(builder);
		builder.finish();
		sign(level, point.north(3), title, "Придорожня споруда", id);
	}

	private static BlockPos exhibit(BlockPos origin, int index) {
		return origin.offset((index % 12) * 88, 0, (index / 12) * 88);
	}

	private static void plot(ServerLevel level, BlockPos at, Culture c, BuildingType type, int w, int d, int h, int pw, int pd,
			boolean garden, boolean fenced, boolean city) {
		var area = new BoundingBox(at.offset(-4, -32, -4)).encapsulate(at.offset(Math.max(pw, 36) + 4, 52, Math.max(pd, 36) + 4));
		loadArea(level, area);
		var builder = new Builder(level, area, at, Direction.NORTH);
		String id = squareCode(id(c, type, city, w, d, h, pw, pd, garden, fenced));
		Culture.CITY.set(city);
		try {
			if (type == BuildingType.SQUARE) {
				int r = SettlementStructure.squareR(city);
				Buildings.squareTerrain(builder, c, r, city);
				Buildings.square(builder, c, r, city, city, ignored -> {});
			} else {
				Buildings.terraform(builder, c.palette(), pw, pd);
				Buildings.plot(builder, c, type, w, d, h, pw, pd, garden, fenced, RandomSource.create(42));
				if (city)
					CityDecor.apply(builder, c, type, w, d, h, pw, pd, at);
			}
			apply(level, area, at, Direction.NORTH, id, RandomSource.create(42));
			builder.finish();
		} finally {
			Culture.CITY.remove();
		}
		sign(level, at.north(3), type.title, c.title, id);
	}

	private static void loadArea(ServerLevel level, BoundingBox area) {
		for (int x = area.minX() >> 4; x <= area.maxX() >> 4; x++)
			for (int z = area.minZ() >> 4; z <= area.maxZ() >> 4; z++)
				level.getChunk(x, z);
	}

	private static void sign(ServerLevel level, BlockPos ground, String title, String culture, String id) {
		BlockPos pos = ground.above();
		level.setBlockAndUpdate(pos, Blocks.OAK_SIGN.defaultBlockState());
		if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
			var text = sign.getFrontText().setMessage(0, Component.literal(title)).setMessage(1, Component.literal(culture));
			if (id.length() <= 19)
				text = text.setMessage(2, Component.literal(id));
			else
				text = text.setMessage(2, Component.literal(id.substring(0, 19))).setMessage(3, Component.literal(id.substring(19)));
			sign.setText(text, true);
			var back = sign.getBackText();
			for (int line = 0, at = 0; line < 4 && at < id.length(); line++, at += 22)
				back = back.setMessage(line, Component.literal(id.substring(at, Math.min(at + 22, id.length()))));
			sign.setText(back, false);
			sign.setWaxed(true);
			sign.setChanged();
		}
	}

	@SubscribeEvent
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase == TickEvent.Phase.END && !BUILD.isEmpty()) {
			try {
				BUILD.removeFirst().run();
			} catch (RuntimeException e) {
				com.mojang.logging.LogUtils.getLogger().error("Could not build an atlas exhibit", e);
			}
		}
	}

	@SubscribeEvent
	public static void clear(ServerStoppedEvent event) {
		BUILD.clear();
		EDITS.clear();
		synchronized (StructureAtlas.class) {
			OFFSETS.clear();
		}
	}
}
