package net.mcreator.mythologyolenchik.settlement;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;
import net.minecraft.core.registries.Registries;

import static net.minecraft.world.level.block.Blocks.*;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class SleepingGiants {
	public static EntityType<WalkingGiant> entity;

	private SleepingGiants() {}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Registration {
		@SubscribeEvent
		public static void register(RegisterEvent event) {
			event.register(Registries.ENTITY_TYPE, helper -> helper.register(new ResourceLocation("mythology_olenchik", "walking_giant"),
					entity = EntityType.Builder.of(WalkingGiant::new, MobCategory.MISC).sized(4.5F, 26F)
							.clientTrackingRange(16).updateInterval(2).build("walking_giant")));
		}

		@SubscribeEvent
		public static void attributes(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
			event.put(entity, WalkingGiant.attributes().build());
		}
	}

	public static BlockState rock(int variant) {
		return switch (variant) {
			case 0 -> MOSSY_COBBLESTONE.defaultBlockState();
			case 1 -> TUFF.defaultBlockState();
			case 2 -> PACKED_MUD.defaultBlockState();
			case 3 -> ANDESITE.defaultBlockState();
			case 4 -> DEEPSLATE.defaultBlockState();
			default -> GRANITE.defaultBlockState();
		};
	}

	public static BlockState coat(int variant) {
		return switch (variant) {
			case 0 -> MOSS_BLOCK.defaultBlockState();
			case 1 -> CALCITE.defaultBlockState();
			case 2 -> GRASS_BLOCK.defaultBlockState();
			case 3 -> MOSSY_STONE_BRICKS.defaultBlockState();
			case 4 -> MUD_BRICKS.defaultBlockState();
			default -> COARSE_DIRT.defaultBlockState();
		};
	}

	static int variant(WaysideSites.Site site) {
		return site.ordinal() - WaysideSites.Site.FOREST_GIANT.ordinal();
	}

	private static BlockPos rest(BlockPos at, int part, int version) {
		return version == 5 ? at.offset(part == 0 ? -11 : 11, 0, part == 0 ? -2 : 4) : at;
	}

	/** Тіло велетня з блоків (див. GiantBody): той самий набір клітинок і в пагорбі, і в ходячому велетні. */
	static GiantBody body(int version, int part, BlockPos center, int ground) {
		return GiantBody.of(version, part, center.asLong(), ground);
	}

	private static GiantBody body(int version, CompoundTag rec) {
		return body(version, rec.getInt("Part"), BlockPos.of(rec.getLong("Bed")), rec.getInt("Palette"));
	}

	/** Повітря, трава, квіти, сніговий шар — те, що пагорб може зайняти, не руйнуючи нічого. */
	private static boolean free(BlockState state) {
		return state.isAir() || state.canBeReplaced();
	}

	static void build(Builder b, CompoundTag data, WaysideSites.Site site) {
		int version = variant(site);
		var at = b.world(0, 0, 0);
		for (int part = 0; part < (version == 5 ? 2 : 1); part++) {
			var center = rest(at, part, version);
			var top = b.level.getBlockState(center);
			int ground = b.level.getBlockState(center.above()).is(SNOW) ? GiantBody.SNOWY : GiantBody.groundOf(top);
			var body = body(version, part, center, ground);
			var shape = body.blocks;
			var record = new CompoundTag();
			record.putLong("Bed", center.asLong());
			record.putInt("Part", part);
			record.putInt("Palette", ground);
			var placed = new it.unimi.dsi.fastutil.longs.LongArrayList();
			int dx = center.getX() - at.getX(), dz = center.getZ() - at.getZ();
			for (var entry : shape.entrySet()) {
				var rel = entry.getKey();
				int x = dx + rel.getX(), z = dz + rel.getZ(), y = rel.getY();
				if (b.inChunk(x, y, z) && free(b.get(x, y, z))) {
					b.set(x, y, z, entry.getValue());
					placed.add(rel.asLong());
				}
			}
			// у ямках під тілом — земля до самого ґрунту, щоб горб не висів у повітрі
			var under = GiantBody.palette(ground)[1];
			var fill = new it.unimi.dsi.fastutil.longs.LongArrayList();
			for (long saved : placed) {
				var rel = BlockPos.of(saved);
				if (shape.containsKey(rel.below()))
					continue;
				int x = dx + rel.getX(), z = dz + rel.getZ();
				for (int y = rel.getY() - 1; y > rel.getY() - 11 && b.inChunk(x, y, z) && free(b.get(x, y, z)); y--) {
					b.set(x, y, z, under);
					fill.add(new BlockPos(rel.getX(), y, rel.getZ()).asLong());
				}
			}
			record.putLongArray("Voxels", placed.toLongArray());
			record.putLongArray("Fill", fill.toLongArray());
			data.put("Brother" + part, record);
			if (version == 0 || version == 1 || version == 3) {
				// корінь чи брила лежить просто на голові — притискає сплячого до землі
				var near = body.onHead();
				BlockPos blocker = center.offset(near);
				if (b.inChunk(dx + near.getX(), near.getY(), dz + near.getZ()) && free(b.get(dx + near.getX(), near.getY(), dz + near.getZ()))) {
					b.set(dx + near.getX(), near.getY(), dz + near.getZ(), obstacle(version));
					record.putLong("Obstacle", blocker.asLong());
				}
			}
		}
	}

	private static BlockState obstacle(int variant) {
		return (variant == 0 ? MANGROVE_ROOTS : variant == 3 ? MOSSY_COBBLESTONE : TUFF).defaultBlockState();
	}

	private static CompoundTag record(CompoundTag site, int part) {
		return site.getCompound("Brother" + part);
	}

	private static boolean bounds(BlockPos at, BlockPos pos, int pad) {
		return Math.abs(at.getX() - pos.getX()) <= 26 + pad && Math.abs(at.getZ() - pos.getZ()) <= 26 + pad
				&& pos.getY() >= at.getY() && pos.getY() < at.getY() + 36 + pad;
	}

	private static CompoundTag nearby(ServerLevel level, BlockPos pos) {
		CompoundTag best = null;
		double nearest = 60 * 60;
		for (var entry : WaysideSites.family(level, WaysideSites.Family.GIANT)) {
			var at = BlockPos.of(entry.getLong("At"));
			double gap = at.distSqr(pos);
			if (gap < nearest) {
				nearest = gap;
				best = entry;
			}
		}
		return best;
	}

	private static int partAt(CompoundTag site, BlockPos pos, int pad) {
		for (int i = 0; i < 2; i++) {
			var record = record(site, i);
			if (record.contains("Bed") && record.getInt("Stage") == 0 && bounds(BlockPos.of(record.getLong("Bed")), pos, pad))
				return i;
		}
		return -1;
	}

	@SubscribeEvent
	public static void placed(BlockEvent.EntityPlaceEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			var level = player.serverLevel();
			var site = nearby(level, event.getPos());
			if (site == null)
				return;
			int part = partAt(site, event.getPos(), 1);
			if (part < 0)
				return;
			var rec = record(site, part);
			var edits = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(rec.getLongArray("PlayerBlocks"));
			edits.add(event.getPos().asLong());
			rec.putLongArray("PlayerBlocks", edits.toLongArray());
			SettlementData.get(level).changed();
		}
	}

	@SubscribeEvent
	public static void broken(BlockEvent.BreakEvent event) {
		if (!(event.getPlayer() instanceof ServerPlayer player))
			return;
		var level = player.serverLevel();
		var site = nearby(level, event.getPos());
		if (site == null)
			return;
		int part = partAt(site, event.getPos(), 1);
		if (part < 0)
			return;
		var rec = record(site, part);
		if (voxel(rec, event.getPos())) {
			event.setCanceled(true);
			hit(level, site, part, player, event.getPos());
			return;
		}
		var edits = new it.unimi.dsi.fastutil.longs.LongOpenHashSet(rec.getLongArray("PlayerBlocks"));
		edits.remove(event.getPos().asLong());
		rec.putLongArray("PlayerBlocks", edits.toLongArray());
		if (rec.contains("Obstacle") && rec.getLong("Obstacle") == event.getPos().asLong()) {
			var kind = WaysideSites.Site.named(site.getString("Kind"));
			if (event.getState().equals(obstacle(variant(kind)))) {
				rec.putBoolean("Unblocked", true);
				wake(level, site, part, player, false);
			}
		}
		SettlementData.get(level).changed();
	}

	@SubscribeEvent
	public static void strike(PlayerInteractEvent.LeftClickBlock event) {
		if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !(event.getEntity() instanceof ServerPlayer player))
			return;
		var level = player.serverLevel();
		var site = nearby(level, event.getPos());
		if (site == null)
			return;
		int part = partAt(site, event.getPos(), 0);
		if (part < 0)
			return;
		if (!voxel(record(site, part), event.getPos()))
			return;
		event.setCanceled(true);
		hit(level, site, part, player, event.getPos());
	}

	private static boolean voxel(CompoundTag rec, BlockPos pos) {
		if (rec.getInt("Stage") != 0 || !rec.contains("Bed"))
			return false;
		long rel = pos.subtract(BlockPos.of(rec.getLong("Bed"))).asLong();
		return Arrays.stream(rec.getLongArray("Voxels")).anyMatch(value -> value == rel);
	}

	/** Удар по сплячому: двічі — бурчить, утретє — прокидається сердитий. */
	private static void hit(ServerLevel level, CompoundTag site, int part, ServerPlayer player, BlockPos pos) {
		var rec = record(site, part);
		long now = level.getGameTime();
		if (rec.contains("LastHit") && now - rec.getLong("LastHit") < 8)
			return;
		rec.putLong("LastHit", now);
		int hits = rec.getInt("Hits") + 1;
		rec.putInt("Hits", hits);
		if (hits >= 3)
			wake(level, site, part, player, true);
		else {
			level.playSound(null, pos, SoundEvents.RAVAGER_AMBIENT, SoundSource.NEUTRAL, 1.5F, .45F);
			player.displayClientMessage(Component.literal(hits == 1 ? "Камінь не піддається — він ніби пружинить під ударом." : "Пагорб глухо бурчить і здригається."), true);
		}
		SettlementData.get(level).changed();
	}

	@SubscribeEvent
	public static void call(LivingEntityUseItemEvent.Start event) {
		if (!(event.getEntity() instanceof ServerPlayer player) || !event.getItem().is(Items.GOAT_HORN))
			return;
		var level = player.serverLevel();
		var site = nearby(level, player.blockPosition());
		if (site == null)
			return;
		int part = partAt(site, player.blockPosition(), 3);
		if (part < 0)
			return;
		var rec = record(site, part);
		var kind = WaysideSites.Site.named(site.getString("Kind"));
		var head = BlockPos.of(rec.getLong("Bed")).offset(body(variant(kind), rec).besideHead());
		if (player.blockPosition().distSqr(head) < 14 * 14)
			wake(level, site, part, player, false);
	}

	@SubscribeEvent
	public static void weather(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.isSpectator()
				|| player.level().dimension() != Level.OVERWORLD || player.tickCount % 100 != 11)
			return;
		var level = player.serverLevel();
		var site = nearby(level, player.blockPosition());
		if (site == null)
			return;
		int part = partAt(site, player.blockPosition(), 6);
		if (part < 0)
			return;
		var kind = WaysideSites.Site.named(site.getString("Kind"));
		var rec = record(site, part);
		if (rec.contains("Obstacle") && !rec.getBoolean("Unblocked") && player.tickCount % 300 == 11) {
			var stone = BlockPos.of(rec.getLong("Obstacle"));
			if (stone.closerToCenterThan(player.position(), 7) && level.getBlockState(stone).equals(obstacle(variant(kind))))
				player.displayClientMessage(Component.literal(switch (variant(kind)) {
					case 0 -> "Мангрове коріння вп'ялося в горб, як пута. Під ним щось важко дихає.";
					case 3 -> "Замшілий камінь лежить на горбі, наче придавив комусь скроню.";
					default -> "Туфова брила тисне на вершину горба. Якби її збити…";
				}), true);
		}
		if (level.isThundering() && (kind == WaysideSites.Site.ROCK_GIANT || kind == WaysideSites.Site.RIVER_GIANT) && player.getRandom().nextInt(6) == 0)
			wake(level, site, part, player, false);
	}

	static void campfire(ServerPlayer player, BlockPos campfire) {
		var level = player.serverLevel();
		var site = nearby(level, campfire);
		if (site == null)
			return;
		int part = partAt(site, campfire, 5);
		if (part >= 0 && partAt(site, campfire, 0) < 0)
			wake(level, site, part, player, false);
	}

	static boolean wake(ServerLevel level, CompoundTag site, int part, ServerPlayer player, boolean angry) {
		var rec = record(site, part);
		if (rec.getInt("Stage") != 0)
			return false;
		if (rec.getLongArray("PlayerBlocks").length != 0) {
			player.displayClientMessage(Component.literal("Під ногами глухо бурчить. Спершу забери свої блоки з велетня."), false);
			return false;
		}
		var kind = WaysideSites.Site.named(site.getString("Kind"));
		var center = BlockPos.of(rec.getLong("Bed"));
		var body = body(variant(kind), rec);
		var shape = body.blocks;
		long[] pieces = rec.getLongArray("Voxels");
		if (pieces.length < 60)
			return false;
		int same = 0;
		for (long saved : pieces) {
			var offset = BlockPos.of(saved);
			var pos = center.offset(offset);
			if (!level.hasChunkAt(pos))
				return false;
			var state = level.getBlockState(pos);
			if (samePiece(state, shape.get(offset)) || Builder.natural(state) && !state.isAir())
				same++;
		}
		// старий пагорб (інша форма) теж прокидається, але не той, якого розібрали чи забудували
		if (same < pieces.length * .6) {
			player.displayClientMessage(Component.literal("Велетень ворушиться, але від нього лишилось замало — розібраний камінь не встане."), true);
			return false;
		}
		var giant = entity.create(level);
		if (giant == null)
			return false;
		giant.begin(BlockPos.of(site.getLong("At")), part, variant(kind), angry);
		giant.bed(center, rec.getInt("Palette"));
		giant.moveTo(center.offset(body.standCell()), 0, 0);
		if (!level.addFreshEntity(giant))
			return false;
		var top = GiantBody.palette(rec.getInt("Palette"))[0];
		var gone = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
		for (long saved : pieces) {
			var pos = center.offset(BlockPos.of(saved));
			var state = level.getBlockState(pos);
			if (!state.isAir() && (samePiece(state, shape.get(BlockPos.of(saved))) || Builder.natural(state))) {
				level.setBlock(pos, AIR.defaultBlockState(), 2);
				gone.add(saved);
			}
		}
		// земля, якою були засипані ямки під ним, теж була його ложем — він забирає й її
		for (long saved : rec.getLongArray("Fill")) {
			var pos = center.offset(BlockPos.of(saved));
			if (level.getBlockState(pos).is(net.minecraft.tags.BlockTags.DIRT) || level.getBlockState(pos).is(GiantBody.palette(rec.getInt("Palette"))[1].getBlock())) {
				level.setBlock(pos, AIR.defaultBlockState(), 2);
				gone.add(saved);
			}
		}
		// де він лежав, трава під ним зблякла в землю — відновлюємо дерен, щоб не лишалось «відбитка»
		for (long saved : gone) {
			var below = center.offset(BlockPos.of(saved)).below();
			if (!gone.contains(BlockPos.of(saved).below().asLong()) && level.getBlockState(below).is(DIRT) && level.isEmptyBlock(below.above())
					&& (top.is(GRASS_BLOCK) || top.is(MYCELIUM) || top.is(PODZOL) || top.is(MOSS_BLOCK)))
				level.setBlock(below, top, 2);
		}
		rec.putInt("Stage", 1);
		rec.putInt("Hits", 0);
		rec.putUUID("Actor", giant.getUUID());
		if (rec.contains("Obstacle"))
			rec.putBoolean("Unblocked", true);
		level.sendParticles(ParticleTypes.POOF, center.getX() + .5, center.getY() + 3, center.getZ() + .5, 50, 5, 2, 5, .07);
		level.playSound(null, center, SoundEvents.RAVAGER_ROAR, SoundSource.NEUTRAL, 3, .43F);
		if (!angry && player != null)
			WindLesson.teach(player, net.mcreator.mythologyolenchik.quest.Adventurer.Spell.SHIFT,
					"Велетень, потягуючись, сперся на пагорб — і той зсунувся, наче подушка. «Вагу не тягнуть, її вмовляють», — прогудів він. Вивчено Зрушення.");
		SettlementData.get(level).changed();
		return true;
	}

	private static boolean samePiece(BlockState existing, BlockState expected) {
		if (existing == expected)
			return true;
		if (expected == null)
			return false;
		// трава під снігом чи під кущем стає землею, земля заростає — це все ще той самий пагорб
		if (existing.is(net.minecraft.tags.BlockTags.DIRT) && expected.is(net.minecraft.tags.BlockTags.DIRT))
			return true;
		if (existing.is(net.minecraft.tags.BlockTags.LEAVES) && expected.is(net.minecraft.tags.BlockTags.LEAVES))
			return true;
		if (!existing.is(expected.getBlock()))
			return false;
		var distance = net.minecraft.world.level.block.state.properties.BlockStateProperties.DISTANCE;
		var snowy = net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY;
		return existing.hasProperty(distance) && existing.setValue(distance, expected.getValue(distance)).equals(expected)
				|| existing.hasProperty(snowy) && existing.setValue(snowy, expected.getValue(snowy)).equals(expected);
	}

	static boolean rest(WalkingGiant giant, ServerPlayer player) {
		var level = player.serverLevel();
		BlockPos bed = bedOf(giant, level);
		if (bed == null)
			return false;
		var origin = giant.origin();
		var kind = WaysideSites.Site.values()[WaysideSites.Site.FOREST_GIANT.ordinal() + giant.variant()];
		var rec = record(WaysideSites.site(level, origin, kind), giant.part());
		var plan = body(giant.variant(), rec).blocks.keySet();
		int room = 0;
		for (var offset : plan) {
			BlockPos pos = bed.offset(offset);
			if (!level.hasChunkAt(pos))
				return false;
			if (free(level.getBlockState(pos)))
				room++;
		}
		if (room < plan.size() * .7)
			return false;
		giant.toBed();
		return true;
	}

	/** Центр лежбища цього велетня або null, якщо місце вже невідоме. */
	static BlockPos bedOf(WalkingGiant giant, ServerLevel level) {
		var kind = WaysideSites.Site.values()[WaysideSites.Site.FOREST_GIANT.ordinal() + giant.variant()];
		var site = WaysideSites.site(level, giant.origin(), kind);
		if (site == null)
			return null;
		var rec = record(site, giant.part());
		return rec.contains("Bed") ? BlockPos.of(rec.getLong("Bed")) : null;
	}

	/** Ліг — стає знову брилами. 0 — готово, 1 — зачекати (хтось стоїть на лежбищі), 2 — місце завалене. */
	static int settle(WalkingGiant giant, ServerLevel level) {
		var origin = giant.origin();
		var kind = WaysideSites.Site.values()[WaysideSites.Site.FOREST_GIANT.ordinal() + giant.variant()];
		var site = WaysideSites.site(level, origin, kind);
		if (site == null)
			return 2;
		var rec = record(site, giant.part());
		var center = BlockPos.of(rec.getLong("Bed"));
		var body = body(giant.variant(), rec);
		var plan = body.blocks;
		int room = 0;
		for (var offset : plan.keySet()) {
			BlockPos pos = center.offset(offset);
			if (!level.hasChunkAt(pos))
				return 1;
			if (free(level.getBlockState(pos)))
				room++;
		}
		if (room < plan.size() * .7)
			return 2;
		// чекає лише тих, хто стоїть усередині майбутнього пагорба; на нього самого потім можна вилізти
		for (var p : level.players()) {
			var box = p.getBoundingBox();
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ)))
				if (plan.containsKey(pos.subtract(center)))
					return 1;
		}
		var placed = new it.unimi.dsi.fastutil.longs.LongArrayList();
		for (var entry : plan.entrySet()) {
			var pos = center.offset(entry.getKey());
			if (free(level.getBlockState(pos))) {
				level.setBlock(pos, entry.getValue(), 2);
				placed.add(entry.getKey().asLong());
			}
		}
		var under = GiantBody.palette(rec.getInt("Palette"))[1];
		var fill = new it.unimi.dsi.fastutil.longs.LongArrayList();
		for (long saved : placed) {
			var rel = BlockPos.of(saved);
			if (plan.containsKey(rel.below()))
				continue;
			for (int y = rel.getY() - 1; y > rel.getY() - 11; y--) {
				var pos = center.offset(rel.getX(), y, rel.getZ());
				if (!free(level.getBlockState(pos)))
					break;
				level.setBlock(pos, under, 2);
				fill.add(new BlockPos(rel.getX(), y, rel.getZ()).asLong());
			}
		}
		rec.putLongArray("Voxels", placed.toLongArray());
		rec.putLongArray("Fill", fill.toLongArray());
		rec.putInt("Stage", 0);
		rec.putInt("Hits", 0);
		rec.remove("Actor");
		giant.discard();
		level.sendParticles(ParticleTypes.POOF, center.getX() + .5, center.getY() + 3, center.getZ() + .5, 40, 5, 2, 5, .05);
		level.playSound(null, center, SoundEvents.RAVAGER_STEP, SoundSource.NEUTRAL, 2.5F, .35F);
		SettlementData.get(level).changed();
		return 0;
	}

	static void talk(WalkingGiant giant, ServerPlayer player) {
		if (giant.wakeTicks() < WalkingGiant.RISE)
			return;
		int variant = giant.variant();
		String hello = switch (variant) {
			case 0 -> "Хто тут крокує по моїй спині? Там у моху лишився пень. Вичеши його — підсоблю й тобі.";
			case 1 -> "Під каменем, де я лежав, був прохід. Може, ще пам’ятаю, де шукати його.";
			case 2 -> "Я тільки очі заплющив, а на мені вже хтось пасе худобу. Усіх зняли?";
			case 3 -> "Переправа тепер вільна. Давно я не відсував руку від цього берега.";
			case 4 -> "Тоді тут ішов битий шлях. Скільки зим відтоді минуло?";
			default -> giant.part() == 0 ? "Не буди брата. Він знов доводитиме, що заснув раніше." : "Мій брат каже, що спав довше. Та він учора ще казав «добраніч»!";
		};
		var options = new java.util.ArrayList<ForestStory.Opt>();
		if (variant == 5)
			options.add(new ForestStory.Opt("Розбудити другого брата", () -> {
				var level = player.serverLevel();
				var site = WaysideSites.site(level, giant.origin(), WaysideSites.Site.TWIN_GIANTS);
				if (site != null)
					wake(level, site, 1 - giant.part(), player, false);
			}));
		if (variant == 0 || variant == 1 || variant == 3)
			options.add(new ForestStory.Opt("Попросити розчистити прохід", () -> {
				var level = player.serverLevel();
				var kind = WaysideSites.Site.values()[WaysideSites.Site.FOREST_GIANT.ordinal() + variant];
				var site = WaysideSites.site(level, giant.origin(), kind);
				if (site == null)
					return;
				var state = record(site, giant.part());
				if (!state.contains("Obstacle"))
					return;
				BlockPos obstruction = BlockPos.of(state.getLong("Obstacle"));
				if (!state.getBoolean("Unblocked") && level.getBlockState(obstruction).equals(obstacle(variant))) {
					level.setBlockAndUpdate(obstruction, AIR.defaultBlockState());
					state.putBoolean("Unblocked", true);
					SettlementData.get(level).changed();
					level.playSound(null, obstruction, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 1.5F, .6F);
				}
			}));
		options.add(new ForestStory.Opt("Роздивитися околиці разом", () -> {
					var world = player.serverLevel();
					var cave = WaysideSites.closest(world, giant.origin(), WaysideSites.Family.CAVE, 1200);
					String text = cave == null ? "На цей час бачу поля й ліс. Далі туман." : "Є печера "
							+ WaysideSites.direction(giant.origin(), BlockPos.of(cave.getLong("At"))) + ". У землі вона, між старими каменями.";
					ForestStory.show(player, giant, giant.getName().getString(), text, List.of(ForestStory.bye("Дякую, велетню.")));
				}));
		options.add(new ForestStory.Opt("Можеш далі спати", () -> {
					if (!rest(giant, player))
						ForestStory.show(player, giant, giant.getName().getString(), "Мені треба більше місця. Відійди від старого лежбища і звільни його.", List.of(ForestStory.bye("Зрозумів.")));
				}));
		options.add(ForestStory.bye("Щасливої дороги."));
		ForestStory.show(player, giant, giant.getName().getString(), hello, options);
	}
}
