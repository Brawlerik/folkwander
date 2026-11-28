package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;

import net.mcreator.mythologyolenchik.forest.ForestClimate;
import net.mcreator.mythologyolenchik.forest.HiddenForests;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
final class WaysideSites {
	private static final int CELL = 12;
	private static final String KEY = "WaysideSites";
	private static final Queue<Candidate> PENDING = new ConcurrentLinkedQueue<>();

	enum Family {
		WELL(7, 7, 15, 0x46D145L),
		TREE(13, 30, 3, 0x0B291DL),
		CAVE(20, 8, 23, 0x307AA5L),
		GIANT(25, 36, 4, 0x77B410L),
		TREASURE(12, 22, 11, 0x5E1AB3L);

		final int radius, height, depth;
		final long salt;
		Family(int radius, int height, int depth, long salt) {
			this.radius = radius;
			this.height = height;
			this.depth = depth;
			this.salt = salt;
		}
	}

	enum Site {
		DEVIL_WELL("Криниця з чортом", "devil_well", Family.WELL),
		DOUBLE_BOTTOM("Криниця з подвійним дном", "double_bottom", Family.WELL),
		PRISONER_WELL("Криниця з ув’язненим", "prisoner_well", Family.WELL),
		SWINDLER_WELL("Криниця шахрая", "swindler_well", Family.WELL),
		DRY_WELL("Суха криниця", "dry_well", Family.WELL),
		OLD_WINCH("Криниця зі старим механізмом", "old_winch", Family.WELL),
		TUG_WELL("Криниця з неспокійним відром", "tug_well", Family.WELL),
		OWL_HOME("Дім сови", "owl_home", Family.TREE),
		HERMIT_TREE("Дерево відлюдника", "hermit_tree", Family.TREE),
		DOUBLE_HOME("Дерево з двома оселями", "double_home", Family.TREE),
		HOLLOW_TREE("Порожнє дуплисте дерево", "hollow_tree", Family.TREE),
		THIEVES_TREE("Дерево зі злодійською схованкою", "thieves_tree", Family.TREE),
		TINY_TREE("Дерево з маленькою громадою", "tiny_tree", Family.TREE),
		LIVING_TREE("Живе дерево", "living_tree", Family.TREE),
		BEAR_CAVE("Лігво ведмедя-берсерка", "bear_cave", Family.CAVE),
		CAVE_HOME("Підземна оселя", "cave_home", Family.CAVE),
		TREASURE_CAVE("Скарбова печера", "treasure_cave", Family.CAVE),
		TRAP_CAVE("Печера з пастками", "trap_cave", Family.CAVE),
		FLOODED_CAVE("Затоплена печера", "flooded_cave", Family.CAVE),
		BURIAL_CAVE("Стародавнє поховання", "burial_cave", Family.CAVE),
		SMUGGLER_CAVE("Схованка контрабандистів", "smuggler_cave", Family.CAVE),
		MUSHROOM_CAVE("Печера велетенських грибів", "mushroom_cave", Family.CAVE),
		MINE_CAVE("Покинута виробка", "mine_cave", Family.CAVE),
		GREEN_CAVE("Підземна зелена долина", "green_cave", Family.CAVE),
		FOREST_GIANT("Лісовий велетень", "forest_giant", Family.GIANT),
		ROCK_GIANT("Кам’яний велетень", "rock_giant", Family.GIANT),
		STEPPE_GIANT("Степовий велетень", "steppe_giant", Family.GIANT),
		RIVER_GIANT("Велетень біля річки", "river_giant", Family.GIANT),
		SITTING_GIANT("Велетень-сидун", "sitting_giant", Family.GIANT),
		TWIN_GIANTS("Два сплячі брати", "twin_giants", Family.GIANT),
		WIND_SPIRE("Шпиль вітрів", "wind_spire", Family.TREASURE),
		BELFRY("Скриня на дзвіниці", "belfry", Family.TREASURE),
		BARROW_STONE("Камінь під курганом", "barrow_stone", Family.TREASURE),
		ICE_CELLAR("Крижаний погріб", "ice_cellar", Family.TREASURE),
		MILLER_CHEST("Підвішена скриня млинаря", "miller_chest", Family.TREASURE),
		TWO_CLIFFS("Нитка між двома скелями", "two_cliffs", Family.TREASURE),
		THREE_WEIGHTS("Три тягарі", "three_weights", Family.TREASURE),
		THRESHOLD("Пороговий сховок", "threshold", Family.TREASURE),
		FLOODED_SHAFT("Скриня над затопленою штольнею", "flooded_shaft", Family.TREASURE),
		// сюжетні споруди (Story) — лише за якорем, не випадково
		SHIP_YARD("Майстерня летючого корабля", "ship_yard", Family.TREASURE, 18, 24, 4),
		FALLEN_OAK("Повалений дуб", "fallen_oak", Family.TREASURE, 16, 12, 4),
		GNOME_VILLAGE("Гномське селище", "gnome_village", Family.TREASURE, 24, 26, 6),
		GNOME_MINE("Гномська шахта", "gnome_mine", Family.TREASURE, 8, 12, 30),
		WEAVER_HOUSE("Хата ткача", "weaver_house", Family.TREASURE, 10, 12, 4),
		SPIDER_ABYSS("Павуча прірва", "spider_abyss", Family.TREASURE, 26, 12, 44),
		STORM_MILL("Буревійний млин", "storm_mill", Family.TREASURE, 14, 30, 6),
		OBSERVATORY("Стара обсерваторія", "observatory", Family.TREASURE, 14, 28, 6),
		ARCHIVE_VAULT("Архів під старою ратушею", "archive_vault", Family.TREASURE, 9, 10, 10),
		SWAMP_HOUSE("Хата болотяної сестри", "swamp_house", Family.TREASURE, 12, 14, 4),
		PRAMATIR("Праматір ходячих хатин", "pramatir", Family.TREASURE, 22, 40, 4),
		KEEPER_TOWER("Вежа останнього ключника", "keeper_tower", Family.TREASURE, 14, 44, 6),
		BABAI_BARN("Стара клуня за селом", "babai_barn", Family.TREASURE, 10, 12, 4),
		CATFISH_POOL("Сомове плесо", "catfish_pool", Family.TREASURE, 18, 10, 10),
		GIANT_MITTEN("Рукавичка кам'яного велетня", "giant_mitten", Family.TREASURE, 20, 18, 4),
		SERPENT_LAIR("Лігво змія", "serpent_lair", Family.TREASURE, 18, 18, 8);

		final String title, id;
		final Family family;
		final int radius, height, depth;
		final long salt;

		Site(String title, String id, Family family) {
			this(title, id, family, family.radius, family.height, family.depth);
		}

		/** Сюжетні локації (Story): власні розміри, родина TREASURE — щоб працювали захист, замки й приймачі. */
		Site(String title, String id, Family family, int radius, int height, int depth) {
			this.title = title;
			this.id = id;
			this.family = family;
			this.radius = radius;
			this.height = height;
			this.depth = depth;
			salt = family.salt;
		}

		static Site named(String id) {
			for (Site site : values())
				if (site.id.equals(id))
					return site;
			return null;
		}
	}

	private record Candidate(ServerLevel level, ChunkPos chunk, Site site, int attempts, long due) {}

	private WaysideSites() {}

	static boolean selected(long seed, ChunkPos chunk, Site site) {
		int cell = site.family == Family.GIANT ? 26 : site.family == Family.CAVE ? 22 : site.family == Family.TREASURE ? 30 : CELL;
		int rx = Math.floorDiv(chunk.x, cell), rz = Math.floorDiv(chunk.z, cell);
		var random = RandomSource.create(seed ^ site.salt ^ (rx * 341873128712L + rz * 132897987541L));
		return Math.floorMod(chunk.x, cell) == random.nextInt(cell) && Math.floorMod(chunk.z, cell) == random.nextInt(cell);
	}

	@SubscribeEvent
	public static void chunk(ChunkEvent.Load event) {
		if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
				|| level.getChunkSource().getGenerator() instanceof FlatLevelSource)
			return;
		for (Site site : List.of(Site.DEVIL_WELL, Site.OWL_HOME, Site.BEAR_CAVE, Site.FOREST_GIANT, Site.WIND_SPIRE))
			if (selected(level.getSeed(), event.getChunk().getPos(), site))
				PENDING.add(new Candidate(level, event.getChunk().getPos(), site, 0, 0));
	}

	@SubscribeEvent
	public static void tick(TickEvent.ServerTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		// Великим локаціям (велетні, печери) потрібні завантажені сусідні чанки. Раніше кандидат вичерпував 64 спроби
		// за півтори секунди, поки гравець ще не підійшов, і пропадав назавжди — тому велетнів не було взагалі.
		// Тепер кандидат чекає до ~20 хвилин, перевіряючись раз на дві секунди.
		int budget = 2, scan = Math.min(PENDING.size(), 64);
		for (int i = 0; i < scan && budget > 0; i++) {
			Candidate job = PENDING.poll();
			if (job == null)
				break;
			if (job.level().getServer() != event.getServer())
				continue;
			long now = job.level().getGameTime();
			if (job.due() > now) {
				PENDING.add(job);
				continue;
			}
			budget--;
			if (!placeNatural(job) && job.attempts() < 600)
				PENDING.add(new Candidate(job.level(), job.chunk(), job.site(), job.attempts() + 1, now + 40));
		}
	}

	@SubscribeEvent
	public static void stopped(ServerStoppedEvent event) {
		PENDING.removeIf(job -> job.level().getServer() == event.getServer());
	}

	@SubscribeEvent
	public static void commands(RegisterCommandsEvent event) {
		var root = Commands.literal("okolytsi").requires(source -> source.hasPermission(2));
		var build = Commands.literal("postavyty");
		for (Site kind : Site.values())
			build.then(Commands.literal(kind.id).executes(ctx -> {
				var source = ctx.getSource();
				var level = source.getLevel();
				var pos = BlockPos.containing(source.getPosition());
				int x = pos.getX(), z = pos.getZ() - kind.radius - 3;
				BlockPos at = new BlockPos(x, Builder.realGround(level, x, z), z);
				atlas(level, at, kind);
				source.sendSuccess(() -> Component.literal(kind.title + " поставлено — " + at.getX() + " " + at.getY() + " " + at.getZ()), true);
				return 1;
			}));
		root.then(build);
		for (Site kind : Site.values())
			root.then(Commands.literal(kind.id).executes(ctx -> {
				var source = ctx.getSource();
				var level = source.getLevel();
				var site = level.dimension() == Level.OVERWORLD ? nearest(level, BlockPos.containing(source.getPosition()), kind, 16384, s -> true) : null;
				if (site == null) {
					source.sendFailure(Component.literal("Поблизу ще немає згенерованих локацій цього типу."));
					return 0;
				}
				BlockPos at = BlockPos.of(site.getLong("At"));
				source.sendSuccess(() -> Component.literal(kind.title + " — " + at.getX() + " " + at.getY() + " " + at.getZ()), false);
				return 1;
			}));
		event.getDispatcher().register(Commands.literal("olenchik").then(root));
	}

	private static boolean placeNatural(Candidate job) {
		ServerLevel level = job.level();
		ChunkPos chunkPos = job.chunk();
		var chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
		if (chunk == null)
			return false;
		if (surfaceStructure(level, chunk))
			return true;
		int x = chunkPos.getMinBlockX() + 7, z = chunkPos.getMinBlockZ() + 7;
		int y = Builder.realGround(level, x, z);
		BlockPos at = new BlockPos(x, y, z);
		var biome = level.getBiome(at);
		Culture culture = Culture.forBiome(biome);
		boolean forest = ForestClimate.isForest(biome);
		Site site = job.site().family == Family.TREASURE ? Treasures.pick(biome, forest, level.getSeed() ^ at.asLong())
				: pick(job.site().family, culture, forest, level.getSeed() ^ at.asLong());
		if (site == null)
			return true;
		if (y <= level.getMinBuildHeight() + site.depth || y + site.height >= level.getMaxBuildHeight())
			return true;
		var data = SettlementData.get(level);
		var bounds = bounds(at, site);
		for (int cx = bounds.minX() >> 4; cx <= bounds.maxX() >> 4; cx++)
			for (int cz = bounds.minZ() >> 4; cz <= bounds.maxZ() >> 4; cz++) {
				var nearby = level.getChunkSource().getChunkNow(cx, cz);
				if (nearby == null)
					return false;
				if (surfaceStructure(level, nearby))
					return true;
			}
		if (data.near(at, 96) != null || HiddenForests.reservesRoad(level.getSeed(), x, z, 26)
				|| Roads.intersectsRoute(data, new AABB(at).inflate(site.radius + 4))
				|| overlapsRoadside(data, bounds) || !groundFits(level, at, site))
			return true;
		place(level, at, site);
		return true;
	}

	private static Site pick(Family family, Culture culture, boolean forest, long seed) {
		var random = RandomSource.create(seed);
		int roll = random.nextInt(100);
		return switch (family) {
			case WELL -> !forest && culture != Culture.NADDNIPRO && culture != Culture.PODILLIA && culture != Culture.STEP
					? null : pick(random, roll < 45 ? new Site[] {Site.DRY_WELL, Site.OLD_WINCH}
							: roll < 80 ? new Site[] {Site.DOUBLE_BOTTOM, Site.SWINDLER_WELL}
							: new Site[] {Site.DEVIL_WELL, Site.PRISONER_WELL, Site.TUG_WELL});
			case TREE -> !forest && (culture == Culture.TATAR || culture == Culture.STEP || roll >= 40) ? null
					: pick(random, roll < 45 ? new Site[] {Site.HOLLOW_TREE, Site.HERMIT_TREE}
							: roll < 80 ? new Site[] {Site.DOUBLE_HOME, Site.THIEVES_TREE}
							: new Site[] {Site.OWL_HOME, Site.TINY_TREE, Site.LIVING_TREE});
			case CAVE -> culture == Culture.TATAR || culture == Culture.NORD ? null
					: pick(random, roll < 45 ? new Site[] {Site.MINE_CAVE, Site.CAVE_HOME, Site.GREEN_CAVE}
							: roll < 80 ? new Site[] {Site.TREASURE_CAVE, Site.TRAP_CAVE, Site.BURIAL_CAVE, Site.FLOODED_CAVE}
							: new Site[] {Site.BEAR_CAVE, Site.SMUGGLER_CAVE, Site.MUSHROOM_CAVE});
			case GIANT -> forest ? pick(random, new Site[] {Site.FOREST_GIANT, Site.ROCK_GIANT, Site.SITTING_GIANT, Site.TWIN_GIANTS})
					: culture == Culture.PODUNAVYA ? Site.RIVER_GIANT
					: culture == Culture.STEP || culture == Culture.NADDNIPRO ? pick(random, new Site[] {Site.STEPPE_GIANT, Site.TWIN_GIANTS})
					: pick(random, new Site[] {Site.ROCK_GIANT, Site.SITTING_GIANT});
			case TREASURE -> null;
		};
	}

	private static Site pick(RandomSource random, Site[] sites) {
		return sites[random.nextInt(sites.length)];
	}

	/** Лише наземні структури (села, храми, вежі) заважають; шахти, данжі, міста стародавніх тощо — під землею. */
	private static boolean surfaceStructure(ServerLevel level, net.minecraft.world.level.chunk.ChunkAccess chunk) {
		var registry = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
		for (var entry : chunk.getAllReferences().entrySet()) {
			if (entry.getValue().isEmpty())
				continue;
			var id = registry.getKey(entry.getKey());
			String path = id == null ? "" : id.getPath();
			if (path.contains("mineshaft") || path.contains("stronghold") || path.contains("ancient_city") || path.contains("trial")
					|| path.contains("buried") || path.contains("monument") || path.contains("ruined_portal") || path.contains("shipwreck")
					|| path.contains("ocean_ruin") || path.contains("trail_ruins"))
				continue;
			return true;
		}
		return false;
	}

	private static boolean overlapsRoadside(SettlementData data, BoundingBox bounds) {
		for (int[] box : Roads.roadside(data))
			if (bounds.intersects(box[0] - 8, box[1] - 8, box[2] + 8, box[3] + 8))
				return true;
		return false;
	}

	private static boolean groundFits(ServerLevel level, BlockPos at, Site site) {
		int r = switch (site.family) { case WELL -> 3; case TREE -> 4; case CAVE -> 2; case GIANT -> 8; case TREASURE -> 3; };
		int relief = site.family == Family.GIANT ? 9 : site.family == Family.CAVE || site.family == Family.TREASURE ? 5 : 3;
		for (int dx = -r; dx <= r; dx++) {
			for (int dz = -r; dz <= r; dz++) {
				int y = Builder.realGround(level, at.getX() + dx, at.getZ() + dz);
				if (Math.abs(y - at.getY()) > relief)
					return false;
				BlockPos top = at.offset(dx, y - at.getY(), dz);
				if (Builder.icy(level, top.above()) || !Builder.natural(level.getBlockState(top)))
					return false;
				for (int height = 1; height <= 5; height++) {
					var state = level.getBlockState(top.above(height));
					if (!Builder.natural(state) || site.family != Family.GIANT && state.is(net.minecraft.tags.BlockTags.LOGS))
						return false;
				}
			}
		}
		return true;
	}

	static BoundingBox bounds(BlockPos at, Site site) {
		int r = site.radius;
		return BoundingBox.fromCorners(at.offset(-r, -site.depth, -r), at.offset(r, site.height, r));
	}

	static CompoundTag place(ServerLevel level, BlockPos at, Site site) {
		var data = SettlementData.get(level);
		var sites = entries(data);
		String key = key(at);
		if (sites.contains(key, Tag.TAG_COMPOUND))
			return sites.getCompound(key);
		CompoundTag state = new CompoundTag();
		state.putString("Kind", site.id);
		state.putLong("At", at.asLong());
		Builder b = new Builder(level, bounds(at, site), at, Direction.NORTH);
		switch (site) {
			case DEVIL_WELL -> WellDevil.build(b, state);
			case OWL_HOME -> OwlHome.build(b, state);
			default -> {
				switch (site.family) {
					case WELL -> WaysideWells.build(b, state, site);
					case TREE -> WaysideTrees.build(b, state, site);
					case CAVE -> WaysideCaves.build(b, state, site);
					case GIANT -> SleepingGiants.build(b, state, site);
					case TREASURE -> Treasures.build(b, state, site);
				}
			}
		}
		b.finish();
		sites.put(key, state);
		data.changed();
		return state;
	}

	static void atlas(ServerLevel level, BlockPos at, Site site) {
		level.getChunkAt(at);
		place(level, at, site);
	}

	static CompoundTag site(ServerLevel level, BlockPos at, Site kind) {
		var entry = entries(SettlementData.get(level)).getCompound(key(at));
		return entry.getString("Kind").equals(kind.id) ? entry : null;
	}

	static CompoundTag nearest(ServerLevel level, BlockPos at, Site kind, int range, Predicate<CompoundTag> filter) {
		CompoundTag sites = entries(SettlementData.get(level));
		CompoundTag best = null;
		double distance = (double) range * range;
		for (String key : sites.getAllKeys()) {
			var entry = sites.getCompound(key);
			double candidate = BlockPos.of(entry.getLong("At")).distSqr(at);
			if (entry.getString("Kind").equals(kind.id) && candidate < distance && filter.test(entry)) {
				best = entry;
				distance = candidate;
			}
		}
		return best;
	}

	static void routeReservations(SettlementData data, List<int[]> reservations) {
		CompoundTag sites = entries(data);
		for (String key : sites.getAllKeys()) {
			CompoundTag entry = sites.getCompound(key);
			BlockPos at = BlockPos.of(entry.getLong("At"));
			Site site = Site.named(entry.getString("Kind"));
			if (site == null)
				continue;
			int r = site.radius;
			reservations.add(new int[] {at.getX() - r, at.getZ() - r, at.getX() + r, at.getZ() + r});
		}
	}

	static boolean occupies(SettlementData data, AABB area) {
		var reservations = new ArrayList<int[]>();
		routeReservations(data, reservations);
		for (int[] bounds : reservations)
			if (area.maxX > bounds[0] && area.minX < bounds[2] + 1 && area.maxZ > bounds[1] && area.minZ < bounds[3] + 1)
				return true;
		return false;
	}

	static List<CompoundTag> wells(SettlementData data) {
		var sites = entries(data);
		List<CompoundTag> result = new ArrayList<>();
		for (String key : sites.getAllKeys())
			if (sites.getCompound(key).getString("Kind").equals(Site.DEVIL_WELL.id))
				result.add(sites.getCompound(key));
		return result;
	}

	static List<CompoundTag> family(ServerLevel level, Family kind) {
		var sites = entries(SettlementData.get(level));
		var result = new ArrayList<CompoundTag>();
		for (String key : sites.getAllKeys()) {
			var entry = sites.getCompound(key);
			Site site = Site.named(entry.getString("Kind"));
			if (site != null && site.family == kind)
				result.add(entry);
		}
		return result;
	}

	static CompoundTag closest(ServerLevel level, BlockPos pos, Family kind, int range) {
		CompoundTag result = null;
		double nearest = (double) range * range;
		for (var site : family(level, kind)) {
			double d = BlockPos.of(site.getLong("At")).distSqr(pos);
			if (d < nearest) {
				nearest = d;
				result = site;
			}
		}
		return result;
	}

	@SubscribeEvent
	public static void interact(PlayerInteractEvent.RightClickBlock event) {
		if (!(event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player)
				|| event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND || event.getLevel().dimension() != Level.OVERWORLD)
			return;
		var level = player.serverLevel();
		var pos = event.getPos();
		var block = level.getBlockState(pos).getBlock();
		if ((block == Blocks.CAMPFIRE || block == Blocks.SOUL_CAMPFIRE)
				&& player.getMainHandItem().is(net.minecraft.world.item.Items.FLINT_AND_STEEL)) {
			SleepingGiants.campfire(player, pos);
			return;
		}
		Family family = block == Blocks.GRINDSTONE ? Family.WELL : block == Blocks.SPRUCE_FENCE ? Family.TREE
				: block == Blocks.LEVER || block == Blocks.STONE_BRICK_SLAB ? Family.CAVE : null;
		if (family == null)
			return;
		var site = closest(level, pos, family, 36);
		if (site == null || !site.contains("Control") || site.getLong("Control") != pos.asLong())
			return;
		var kind = Site.named(site.getString("Kind"));
		switch (family) {
			case WELL -> WaysideWells.use(player, site, kind, pos);
			case TREE -> WaysideTrees.use(player, site, pos);
			case CAVE -> WaysideCaves.use(player, site, kind);
			default -> { return; }
		}
		event.setCanceled(true);
		event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
	}

	@SubscribeEvent
	public static void discover(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof net.minecraft.server.level.ServerPlayer player)
				|| player.isSpectator() || player.level().dimension() != Level.OVERWORLD || player.tickCount % 3 != 0)
			return;
		var level = player.serverLevel();
		for (var family : List.of(Family.TREE, Family.CAVE)) {
			var data = closest(level, player.blockPosition(), family, 23);
			if (data != null)
				WaysideCaves.discover(player, data, Site.named(data.getString("Kind")));
		}
	}

	private static CompoundTag entries(SettlementData data) {
		if (!(data.global.get(KEY) instanceof CompoundTag))
			data.global.put(KEY, new CompoundTag());
		return data.global.getCompound(KEY);
	}

	private static String key(BlockPos at) {
		return Long.toString(at.asLong());
	}

	static BlockPos stand(ServerLevel level, int x, int z) {
		BlockPos at = new BlockPos(x, 0, z);
		if (!level.hasChunkAt(at))
			return null;
		at = at.atY(Builder.realGround(level, x, z) + 1);
		if (level.getBlockState(at.below()).is(Blocks.DIRT_PATH)
				|| level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP))
			if (level.getBlockState(at).getCollisionShape(level, at).isEmpty() && level.getFluidState(at).isEmpty()
					&& level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty())
				return at;
		return null;
	}

	static String direction(BlockPos from, BlockPos to) {
		double angle = Math.atan2(to.getZ() - from.getZ(), to.getX() - from.getX());
		String[] names = {"на схід", "на південний схід", "на південь", "на південний захід",
				"на захід", "на північний захід", "на північ", "на північний схід"};
		return names[Math.floorMod((int) Math.round(angle / (Math.PI / 4)), 8)];
	}
}
