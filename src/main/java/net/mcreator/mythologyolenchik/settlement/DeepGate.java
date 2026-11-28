package net.mcreator.mythologyolenchik.settlement;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

public final class DeepGate {
	private static final String DATA = "DeepGate", MAP_MARK = "HellEntrance";
	private static final int WIDTH = 35, LENGTH = 31, DEPTH = 60;
	private static Block ash, basalt, bands, entrance, gate, portal;
	public static Item key;
	public static EntityType<GateGuardian> guardian;
	private static final Map<UUID, FloatingEye> EYES = new HashMap<>();

	private DeepGate() {}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik", bus = Mod.EventBusSubscriber.Bus.MOD)
	public static final class Content {
		@SubscribeEvent public static void register(RegisterEvent event) {
			event.register(Registries.BLOCK, r -> {
				r.register(id("deep_gate_stone"), ash = new Block(stone()));
				r.register(id("deep_gate_basalt"), basalt = new Block(stone()));
				r.register(id("deep_gate_bands"), bands = new Block(stone()));
				r.register(id("deep_gate_entrance"), entrance = new Seal());
				r.register(id("deep_gate_door"), gate = new DeepGateDoorBlock(stone().noOcclusion()));
				r.register(id("deep_gate_portal"), portal = new Block(stone().noCollission().noOcclusion().lightLevel(s -> 11)) {
					@Override public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
						if (!(entity instanceof ServerPlayer p) || p.isOnPortalCooldown() || p.isPassenger())
							return;
						ServerLevel nether = p.server.getLevel(Level.NETHER);
						if (nether != null) {
							if (!Quests.isActive(p, Quest.HELL_ROAD) && !Quests.isDone(p, Quest.HELL_ROAD))
								Quests.start(p, Quest.HELL_ROAD);
							Quests.complete(p, Quest.HELL_ROAD);
							p.setPortalCooldown();
							p.changeDimension(nether);
						}
					}
				});
			});
			event.register(Registries.ITEM, r -> r.register(id("deep_gate_key"), key = new Item(new Item.Properties().stacksTo(1).fireResistant())));
			event.register(Registries.ENTITY_TYPE, r -> r.register(id("gate_guardian"), guardian = EntityType.Builder.of(GateGuardian::new,
					MobCategory.MONSTER).sized(1.65F, 3.9F).clientTrackingRange(10).build("gate_guardian")));
		}

		@SubscribeEvent public static void attributes(EntityAttributeCreationEvent event) {
			event.put(guardian, GateGuardian.attributes().build());
		}
		@SubscribeEvent public static void tabs(BuildCreativeModeTabContentsEvent event) {
			if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES)
				event.accept(key);
		}
	}

	private static Block.Properties stone() {
		return Block.Properties.of().strength(-1, 3600000).pushReaction(PushReaction.BLOCK).noLootTable();
	}
	private static ResourceLocation id(String name) { return new ResourceLocation("mythology_olenchik", name); }

	private static CompoundTag data(ServerLevel level) {
		return SettlementData.get(level).global.getCompound(DATA);
	}

	private static BlockPos origin(CompoundTag tag) { return BlockPos.of(tag.getLong("Origin")); }

	private static BlockPos survey(ServerLevel level) {
		RandomSource r = RandomSource.create(level.getSeed() ^ 0xD33F6A7EL);
		double angle = r.nextDouble() * Math.PI * 2;
		BlockPos spawn = level.getSharedSpawnPos();
		for (int i = 0; i < 8; i++) {
			double radius = 760 + 65 * i;
			int x = spawn.getX() + (int) (Math.cos(angle + i * 1.7) * radius);
			int z = spawn.getZ() + (int) (Math.sin(angle + i * 1.7) * radius);
			if (SettlementData.get(level).all().stream().anyMatch(s -> {
				long dx = s.center.getX() - (long)x, dz = s.center.getZ() - (long)z;
				return dx * dx + dz * dz < (long)(s.radius + 60) * (s.radius + 60);
			}))
				continue;
			BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x - 10, 0, z + 5));
			BlockPos at = surface.offset(10, 0, -5);
			if (at.getY() >= level.getMinBuildHeight() + DEPTH + 8 && level.getFluidState(surface.below()).isEmpty())
				return at;
		}
		return null;
	}

	public static boolean mark(ServerPlayer player, ItemStack map) {
		if (!(map.getItem() instanceof OldMap.MapItem) || player.level().dimension() != Level.OVERWORLD)
			return false;
		ServerLevel level = player.serverLevel();
		SettlementData saved = SettlementData.get(level);
		CompoundTag state = data(level);
		if (!state.contains("Origin")) {
			BlockPos at = survey(level);
			if (at == null)
				return false;
			state.putLong("Origin", at.asLong());
			saved.global.put(DATA, state);
			saved.changed();
		}
		map.getOrCreateTag().putLong(MAP_MARK, state.getLong("Origin"));
		player.getInventory().setChanged();
		if (Quests.isActive(player, Quest.END_EYE)) {
			player.displayClientMessage(Component.literal("Яга: «На шлях до твердині наклали печать. Око чує її, та вже не може взяти слід.»"), false);
			Quests.complete(player, Quest.END_EYE);
		}
		player.displayClientMessage(Component.literal("Яга позначила на старій мапі кам’яний вхід. Покажи мапу біля печаті."), false);
		return true;
	}

	/** Місце входу в Пекельне підземелля (вибирається один раз) — для мітки болотяної відьми (W1). */
	public static BlockPos reveal(ServerLevel level) {
		SettlementData saved = SettlementData.get(level);
		CompoundTag state = data(level);
		if (!state.contains("Origin")) {
			BlockPos at = survey(level);
			if (at == null)
				return null;
			state.putLong("Origin", at.asLong());
			saved.global.put(DATA, state);
			saved.changed();
		}
		return origin(state);
	}

	static BlockPos markOn(ItemStack map) {
		return map.hasTag() && map.getTag().contains(MAP_MARK) ? BlockPos.of(map.getTag().getLong(MAP_MARK)) : null;
	}

	private static boolean protectedAt(ServerLevel level, BlockPos p) {
		if (level.dimension() != Level.OVERWORLD)
			return false;
		CompoundTag state = data(level);
		if (!state.contains("Origin"))
			return false;
		BlockPos o = origin(state);
		return Math.abs(p.getX() - o.getX()) <= 17 && p.getZ() >= o.getZ() - 2 && p.getZ() <= o.getZ() + 30
				&& p.getY() >= o.getY() - DEPTH && p.getY() <= o.getY() + 6;
	}

	@Mod.EventBusSubscriber(modid = "mythology_olenchik")
	public static final class WorldEvents {
		@SubscribeEvent public static void mine(BlockEvent.BreakEvent event) {
			if (event.getLevel() instanceof ServerLevel l && protectedAt(l, event.getPos()))
				event.setCanceled(true);
		}
		@SubscribeEvent public static void place(BlockEvent.EntityPlaceEvent event) {
			if (event.getLevel() instanceof ServerLevel l && protectedAt(l, event.getPos()))
				event.setCanceled(true);
		}
		@SubscribeEvent public static void explode(ExplosionEvent.Detonate event) {
			if (event.getLevel() instanceof ServerLevel l && data(l).contains("Origin"))
				event.getAffectedBlocks().removeIf(p -> protectedAt(l, p));
		}
		@SubscribeEvent public static void eye(PlayerInteractEvent.RightClickItem event) {
			ItemStack held = event.getItemStack();
			if (!held.is(Items.ENDER_EYE) || event.getLevel().dimension() != Level.OVERWORLD)
				return;
			event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
			event.setCanceled(true);
			if (!(event.getEntity() instanceof ServerPlayer p) || p.getCooldowns().isOnCooldown(Items.ENDER_EYE))
				return;
			ServerLevel l = p.serverLevel();
			EyeOfEnder eye = new EyeOfEnder(l, p.getX(), p.getY() + 1.7, p.getZ());
			eye.setItem(held.copyWithCount(1));
			eye.signalTo(p.blockPosition().above(8));
			eye.setDeltaMovement(0, .16, 0);
			if (!l.addFreshEntity(eye))
				return;
			EYES.put(p.getUUID(), new FloatingEye(p, eye, l.getGameTime()));
			l.playSound(null, p, SoundEvents.ENDER_EYE_LAUNCH, SoundSource.PLAYERS, .8F, 1F);
			p.getCooldowns().addCooldown(Items.ENDER_EYE, 40);
			if (!p.getAbilities().instabuild)
				held.shrink(1);
		}
		@SubscribeEvent public static void tick(TickEvent.LevelTickEvent event) {
			if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD)
				return;
			updateEyes(level);
			CompoundTag state = data(level);
			if (!state.contains("Origin"))
				return;
			BlockPos o = origin(state);
			if (level.players().stream().noneMatch(p -> Math.abs(p.getX() - o.getX()) < 60 && Math.abs(p.getZ() - o.getZ()) < 60))
				return;
			if (!state.getBoolean("Built")) {
				buildSlice(level, state, o);
			} else {
				advanceDoor(level, state, o);
				if (level.getGameTime() % 20 == 0)
					stock(level, state, o);
			}
		}
	}

	private record FloatingEye(ServerPlayer owner, EyeOfEnder eye, long start) {}
	private static void updateEyes(ServerLevel level) {
		for (Iterator<FloatingEye> it = EYES.values().iterator(); it.hasNext();) {
			FloatingEye flight = it.next();
			if (flight.eye.level() != level)
				continue;
			if (level.getGameTime() - flight.start < 26 && !flight.eye.isRemoved()) {
				flight.eye.setDeltaMovement(0, .16, 0);
				continue;
			}
			level.levelEvent(2003, flight.eye.blockPosition(), 0);
			level.sendParticles(ParticleTypes.REVERSE_PORTAL, flight.eye.getX(), flight.eye.getY(), flight.eye.getZ(), 28, .35, .35, .35, .08);
			flight.eye.discard();
			Quests.start(flight.owner, Quest.END_EYE);
			it.remove();
		}
	}

	static void buildSlice(ServerLevel level, CompoundTag state, BlockPos o) {
		int cursor = state.getInt("Build");
		int cells = WIDTH * LENGTH * (DEPTH + 1);
		int end = Math.min(cells, cursor + 3500);
		for (; cursor < end; cursor++) {
			int x = cursor % WIDTH - 17, z = cursor / WIDTH % LENGTH, y = -cursor / (WIDTH * LENGTH);
			BlockPos at = o.offset(x, y, z);
			if (!level.isLoaded(at))
				break;
			BlockState block = layout(x, y, z);
			if (block != null)
				level.setBlock(at, block, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		state.putInt("Build", cursor);
		if (cursor == cells && level.isLoaded(o)) {
			buildHead(level, o);
			state.putBoolean("Built", true);
			state.putBoolean("GatePanels", true);
		}
		SettlementData.get(level).changed();
	}

	private static final int[] FLOOR = {-13, -24, -35, -46, -60};
	private static BlockState layout(int x, int y, int z) {
		for (int i = 0; i < FLOOR.length; i++) {
			int xShaft = i % 2 == 0 ? -10 : 10;
			int zShaft = i % 2 == 0 ? 5 : 21;
			int top = i == 0 ? 0 : FLOOR[i - 1];
			if (y > FLOOR[i] && y <= top) {
				if (x == xShaft && z == zShaft)
					return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH);
				if (x == xShaft && z == zShaft + 1)
					return basalt.defaultBlockState();
			}
		}
		for (int i = 0; i < FLOOR.length; i++) {
			int floor = FLOOR[i], height = i == 4 ? 11 : 7;
			int half = i == 4 ? 17 : i == 0 ? 12 : 15;
			if (y < floor || y > floor + height || Math.abs(x) > half || z < 2 || z > 30)
				continue;
			if (y == floor || y == floor + height || Math.abs(x) == half || z == 2 || z == 30)
				return ((x * 31 + z * 17 + y * 11) & 7) == 0 ? basalt.defaultBlockState() : ash.defaultBlockState();
			if (i == 4 && z == 26) {
				if (Math.abs(x) <= 4 && y <= floor + 8)
					return DeepGateDoorBlock.panel(gate, x, y - floor - 1);
				return bands.defaultBlockState();
			}
			if (i < 4 && z == 13 && Math.abs(x - (i % 2 == 0 ? 6 : -6)) > 2)
				return bands.defaultBlockState();
			if ((Math.abs(x) == half - 3 || i == 4 && Math.abs(x) == 7) && z % 6 == 0) {
				if (y == floor + 3)
					return Blocks.SHROOMLIGHT.defaultBlockState();
				return basalt.defaultBlockState();
			}
			return Blocks.AIR.defaultBlockState();
		}
		if (x == -10 && z == 5 && y == 0)
			return Blocks.AIR.defaultBlockState();
		return null;
	}

	private static void buildHead(ServerLevel level, BlockPos o) {
		BlockPos mouth = o.offset(-10, 0, 5);
		for (int x = -3; x <= 3; x++)
			for (int z = -2; z <= 3; z++)
				for (int y = 0; y <= 5; y++) {
					BlockPos at = mouth.offset(x, y, z);
					if (x == 0 && z == 0 && y == 0) continue;
					boolean front = z == -2 && y < 4 && y > 0 && Math.abs(x) <= 1;
					boolean shell = Math.abs(x) == 3 || z == -2 || z == 3 || y == 0 || y == 5;
					level.setBlock(at, front ? entrance.defaultBlockState() : shell ? ash.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
				}
		level.setBlock(mouth.offset(-2, 3, -3), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
		level.setBlock(mouth.offset(2, 3, -3), Blocks.SHROOMLIGHT.defaultBlockState(), 2);
	}

	private static void stock(ServerLevel level, CompoundTag s, BlockPos o) {
		if (!level.isPositionEntityTicking(o.offset(0, FLOOR[4] + 1, 20)))
			return;
		for (int i = 0; i < 2; i++) {
			String id = "Guard" + i;
			if (s.hasUUID(id) || (s.getInt("Defeated") & (1 << i)) != 0)
				continue;
			GateGuardian g = guardian.create(level);
			if (g == null)
				return;
			g.guardIndex(i);
			g.setPersistenceRequired();
			g.moveTo(o.getX() + (i == 0 ? -5.5 : 5.5), o.getY() + FLOOR[4] + 1, o.getZ() + 20.5, 180, 0);
			if (level.addFreshEntity(g)) {
				s.putUUID(id, g.getUUID());
				SettlementData.get(level).changed();
			}
		}
	}

	static void defeated(ServerLevel level, GateGuardian g, int i) {
		CompoundTag state = data(level);
		if (i >= 0 && i < 2 && state.hasUUID("Guard" + i) && state.getUUID("Guard" + i).equals(g.getUUID())) {
			state.putInt("Defeated", state.getInt("Defeated") | 1 << i);
			SettlementData.get(level).changed();
		}
	}

	static BlockState doorPanel(int x, int bottomRow) {
		return DeepGateDoorBlock.panel(gate, x, bottomRow);
	}

	static void openDoor(ServerPlayer p, BlockPos pos, InteractionHand hand) {
		ServerLevel level = p.serverLevel();
		CompoundTag s = data(level);
		if (!s.contains("Origin") || s.contains("Opening") || s.getBoolean("Opened"))
			return;
		if (s.getInt("Defeated") != 3 || !p.getItemInHand(hand).is(key)) {
			p.displayClientMessage(Component.literal(s.getInt("Defeated") != 3 ? "Печатку тримають двоє вартових." : "Брамі потрібен кований ключ."), true);
			return;
		}
		s.putLong("Opening", level.getGameTime());
		SettlementData.get(level).changed();
		level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.4F, .48F);
	}

	private static void advanceDoor(ServerLevel level, CompoundTag state, BlockPos origin) {
		BlockPos bottom = origin.offset(0, FLOOR[4] + 1, 26);
		if (!level.isLoaded(bottom.offset(-4, 0, 0)) || !level.isLoaded(bottom.offset(4, 0, 3)))
			return;
		if (!state.getBoolean("GatePanels")) {
			for (int x = -4; x <= 4; x++)
				for (int row = 0; row < 8; row++) {
					BlockPos at = bottom.offset(x, row, 0);
					if (level.getBlockState(at).is(gate))
						level.setBlock(at, doorPanel(x, row), 2);
				}
			state.putBoolean("GatePanels", true);
			SettlementData.get(level).changed();
		}
		if (!state.contains("Opening"))
			return;
		int lift = (int) Math.min(8, (level.getGameTime() - state.getLong("Opening")) / 4);
		if (lift <= state.getInt("GateLift"))
			return;
		for (int x = -4; x <= 4; x++)
			for (int row = 0; row < 8; row++) {
				BlockPos at = bottom.offset(x, row, 0);
				if (row < lift)
					level.removeBlock(at, false);
				else
					level.setBlock(at, doorPanel(x, row - lift), 2);
				if (lift == 8)
					level.setBlock(at.south(3), portal.defaultBlockState(), 3);
			}
		BlockPos stone = bottom.above(lift);
		level.sendParticles(ParticleTypes.ASH, stone.getX() + .5, stone.getY(), stone.getZ() + .5, 32, 3.7, .18, .2, .08);
		if (lift == 8) {
			state.putBoolean("Opened", true);
			state.remove("Opening");
			level.playSound(null, bottom, SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 1.2F, .62F);
		}
		state.putInt("GateLift", lift);
		SettlementData.get(level).changed();
	}

	private static final class Seal extends Block {
		Seal() { super(stone()); }

		@Override public InteractionResult use(BlockState block, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
			if (!(player instanceof ServerPlayer p))
				return InteractionResult.SUCCESS;
			ServerLevel l = p.serverLevel();
			CompoundTag s = data(l);
			ItemStack held = p.getItemInHand(hand);
			BlockPos o = origin(s);
			if (!(held.getItem() instanceof OldMap.MapItem) || !o.equals(markOn(held))) {
				p.displayClientMessage(Component.literal("Камінь оживе від старої мапи з позначкою Яги."), true);
				return InteractionResult.CONSUME;
			}
			for (int x = -1; x <= 1; x++)
				for (int y = 1; y <= 3; y++)
					l.removeBlock(o.offset(x - 10, y, 3), false);
			l.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 1.4F, .48F);
			l.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5, 48, 1.5, 1, .45, .12);
			return InteractionResult.CONSUME;
		}
	}
}
