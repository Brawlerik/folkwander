package net.mcreator.mythologyolenchik.settlement;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.TickEvent;

import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

import java.util.UUID;
import java.util.Map;
import java.util.HashMap;

/**
 * Без ванільних селян; назва селища, коли заходиш; репутація за вчинки (вбивство й кривда жителів, крадіжка,
 * чужі скрині, худоба, нечисть уночі); таємниці (упир, замурована стіна, скарб, вінок для мавки); план скарбу.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class SettlementEvents {
	private static final Map<UUID, Integer> INSIDE = new HashMap<>();
	private static final Map<UUID, Long> WARNED = new HashMap<>();

	private SettlementEvents() {
	}

	@SubscribeEvent
	public static void onJoin(EntityJoinLevelEvent event) {
		EntityType<?> t = event.getEntity().getType();
		if (!event.getLevel().isClientSide && event.getLevel().dimension() == Level.OVERWORLD
				&& (event.getEntity() instanceof net.minecraft.world.entity.monster.AbstractIllager
						|| t == EntityType.RAVAGER)) {
			event.setCanceled(true);
			return;
		}
		if (t == EntityType.VILLAGER || t == EntityType.WANDERING_TRADER || t == EntityType.TRADER_LLAMA || t == EntityType.ZOMBIE_VILLAGER)
			event.setCanceled(true);
	}

	/** Ванільних рейдів нема — замість них розбійники шляхом (Bandits). */
	@SubscribeEvent
	public static void onServerStarted(net.minecraftforge.event.server.ServerStartedEvent event) {
		event.getServer().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DISABLE_RAIDS).set(true, event.getServer());
	}

	@SubscribeEvent
	public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
		if (event.getEntity() instanceof ServerPlayer sp)
			VillageNet.syncJournal(sp);
	}

	@SubscribeEvent
	public static void onLevelTick(TickEvent.LevelTickEvent event) {
		if (event.phase == TickEvent.Phase.END && event.level instanceof net.minecraft.server.level.ServerLevel sl && sl.dimension() == Level.OVERWORLD)
		{
			Roads.tick(sl);
			Services.tick(sl);
			Travelers.tickWorld(sl);
			Kibitky.tickWorld(sl);
			Wagons.tickWorld(sl);
			Ships.tickWorld(sl);
		}
	}

	@SubscribeEvent
	public static void onTick(TickEvent.PlayerTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer sp) || sp.tickCount % 20 != 0)
			return;
		FairProphecy.tick(sp);
		if (sp.tickCount % 80 == 0 && sp.level().dimension() == Level.OVERWORLD)
			BarWork.removeUnsupported(sp.serverLevel(), sp.getBoundingBox().inflate(32, 12, 32));
		ItemStack held = sp.getMainHandItem().is(SettlementContent.oldPlan) ? sp.getMainHandItem() : sp.getOffhandItem();
		if (held.is(SettlementContent.oldPlan))
			planHint(sp, held);
		SettlementData data = SettlementData.get(sp.serverLevel());
		Settlement s = sp.level().dimension() == Level.OVERWORLD ? data.at(sp.blockPosition()) : null;
		int now = s == null ? -1 : s.id;
		Integer was = INSIDE.get(sp.getUUID());
		if (was != null && was == now)
			return;
		INSIDE.put(sp.getUUID(), now);
		if (s != null) {
			int rep = s.rep(sp.getUUID());
			sp.connection.send(new ClientboundSetTitlesAnimationPacket(10, 50, 20));
			String subtitle=s.inn()?"§7Придорожня корчма · нічліг і стайня"
					:"§7" + (s.city() ? "Місто" : "Село") + " · " + s.culture.title + " · " + SettlementData.repColor(rep) + SettlementData.repTitle(rep);
			sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
			sp.connection.send(new ClientboundSetTitleTextPacket(Component.literal("§6" + s.name)));
			if (s.visitors.add(sp.getUUID()))
				data.changed();
			VillageNet.syncJournal(sp);
		} else if (was != null && was >= 0) {
			Settlement old = data.byId(was);
			if (old != null)
				sp.displayClientMessage(Component.literal("§7Ти покинув " + (old.inn()?"корчму":old.city()?"місто":"село") + " §6" + old.name), true);
		}
	}

	@SubscribeEvent
	public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		INSIDE.remove(event.getEntity().getUUID());
	}

	// ------------------------------------------------------------------ репутація

	private static void rep(ServerPlayer sp, Settlement s, SettlementData data, int delta, String why) {
		String old = SettlementData.repTitle(s.rep(sp.getUUID()));
		int v = s.trust(sp.getUUID(), delta, why);
		String next = SettlementData.repTitle(v);
		data.changed();
		long now = sp.level().getGameTime();
		Long last = WARNED.get(sp.getUUID());
		if (delta > 0 || last == null || now - last > 100) {
			WARNED.put(sp.getUUID(), now);
			sp.displayClientMessage(Component.literal((delta < 0 ? "§c" : "§a") + why + (old.equals(next) ? "" : " §7" + s.name + " · " + next)), true);
		}
	}

	@SubscribeEvent
	public static void onAttack(LivingAttackEvent event) {
		Entity victim = event.getEntity();
		if (victim.level().isClientSide)
			return;
		if (victim instanceof SettlerEntity actor && !actor.isWanderer()) {
			Settlement village = SettlementData.get((ServerLevel) victim.level()).byId(actor.settlementId());
			if (village != null && ViyStory.needed(village, actor.getUUID())) {
				event.setCanceled(true);
				return;
			}
		}
		ServerPlayer sp = event.getSource().getEntity() instanceof ServerPlayer p ? p : null;
		if (Mystery.alliedGuards(victim, event.getSource().getEntity()) || Mystery.upyrHurt(victim, sp) || Mystery.spiritHurt(victim, sp, SettlementData.get((ServerLevel) victim.level()))) {
			event.setCanceled(true);
			return;
		}
		if (sp != null && victim instanceof SettlerEntity sh && sh.getPersistentData().hasUUID("MOTrip")
				&& ((ServerLevel) victim.level()).getEntity(sh.getPersistentData().getUUID("MOTrip")) instanceof PostHorseEntity ph)
			ph.flee(sp);
		if (sp != null && victim instanceof SettlerEntity se0 && !Bandits.isBandit(se0) && (se0.isWanderer() || se0.profession() == Profession.HOSTLER)) {
			// образа: такий уже не візьме на віз і не підвезе
			se0.getPersistentData().putUUID("MOOffender", sp.getUUID());
		}
		if (sp != null && victim instanceof SettlerEntity se && !se.isWanderer()) {
			SettlementData data = SettlementData.get(sp.serverLevel());
			Settlement s = data.byId(se.settlementId());
			if (s != null && victim.invulnerableTime <= 10)
				rep(sp, s, data, -5, "Ти вдарив жителя! Люди обурені.");
		}
	}

	@SubscribeEvent
	public static void onDeath(LivingDeathEvent event) {
		Entity victim = event.getEntity();
		if (!(victim.level() instanceof ServerLevel sl))
			return;
		SettlementData data = SettlementData.get(sl);
		ServerPlayer sp = event.getSource().getEntity() instanceof ServerPlayer p ? p : null;
		if (victim instanceof SettlerEntity chumak && chumak.isWanderer() && chumak.profession() == Profession.CHUMAK
				&& chumak.cartId() != null && sl.getEntity(chumak.cartId()) instanceof CartEntity cart)
			cart.driverDied(chumak);
		Mystery.upyrDied(victim, sp, data);
		Ships.died(victim);
		if (sp == null)
			return;
		BoardQuests.killed(sp, victim, data);
		Caravans.banditKilled(sp, victim, data);
		if (victim instanceof SettlerEntity pk && Ships.isPirate(pk)) {
			Ships.pirateKilled(sp, pk, data);
			return;
		}
		if (victim instanceof SettlerEntity sb && Bandits.isBandit(sb)) {
			Bandits.killed(sp, sb, data);
			return;
		}
		if (victim instanceof SettlerEntity kb && Kibitky.isMember(kb))
			Kibitky.killed(sp, kb, data);
		if (victim instanceof SettlerEntity se) {
			Settlement s = data.byId(se.settlementId());
			if (s != null)
				rep(sp, s, data, se.isWanderer() ? -15 : -40, "Ти вбив людину! Селище тобі цього не забуде.");
			return;
		}
		Settlement s = data.at(victim.blockPosition());
		if (s == null)
			return;
		var farm = Farms.farm(s);
		if (victim instanceof Animal && farm != null && !farm.none && farm.inPen(victim.position()))
			rep(sp, s, data, -3, "Це чужа худоба!");
	}

	@SubscribeEvent
	public static void onWake(net.minecraftforge.event.entity.player.PlayerWakeUpEvent event) {
		if (event.getEntity() instanceof ServerPlayer sp && !event.wakeImmediately() && sp.level().getDayTime() % 24000L < 2000)
			Community.wokeUp(sp, SettlementData.get(sp.serverLevel()));
	}

	@SubscribeEvent
	public static void onBreak(BlockEvent.BreakEvent event) {
		if (!(event.getPlayer() instanceof ServerPlayer sp) || sp.isCreative() || !(event.getLevel() instanceof ServerLevel sl))
			return;
		SettlementData data = SettlementData.get(sl);
		BlockPos pos = event.getPos();
		Settlement s = data.at(pos);
		if (Mystery.sealedMound(data, pos)) {
			event.setCanceled(true);
			sp.displayClientMessage(Component.literal("Спочатку запали поминальну свічку біля кам’яної баби."), true);
			return;
		}
		BlockState st = event.getState();
		if (st.getBlock() instanceof CropBlock crop && crop.isMaxAge(st)) {
			for (Settlement village : data.all())
				if (pos.closerThan(village.center, village.radius + 128) && Community.harvest(sp, village, pos, data))
					return;
		}
		if (s == null)
			return;
		Mystery.brokeBlock(sp, pos, s, data);
		if (st.getBlock() instanceof CropBlock) {
			if (!mayUse(sp, s, pos))
				rep(sp, s, data, -2, "Ти взяв урожай із чужого городу.");
		} else if (s.buildingAt(pos) >= 0 && !mayUse(sp, s, pos) && !(s.mystery == Mystery.WALLED && s.mysteryPos != null && pos.distManhattan(s.mysteryPos) <= 1)) {
			rep(sp, s, data, -1, "Ти псуєш чужу хату!");
		}
	}

	@SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
	public static void onFencePlaced(BlockEvent.EntityPlaceEvent event) {
		if (!(event.getEntity() instanceof ServerPlayer sp) || !event.getPlacedBlock().is(net.minecraft.tags.BlockTags.FENCES))
			return;
		SettlementData data = SettlementData.get(sp.serverLevel());
		Settlement s = data.at(event.getPos());
		if (s != null)
			Community.repairFence(sp, s, event.getPos(), data);
	}

	@SubscribeEvent
	public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
		if (!(event.getEntity() instanceof ServerPlayer sp))
			return;
		ServerLevel sl = sp.serverLevel();
		BlockPos pos = event.getPos();
		SettlementData data = SettlementData.get(sl);
		ItemStack offering = event.getItemStack().is(net.minecraft.tags.ItemTags.CANDLES) || event.getItemStack().is(net.minecraft.world.item.Items.AMETHYST_SHARD)
				? event.getItemStack() : sp.getOffhandItem();
		if (sl.getBlockState(pos).is(net.mcreator.mythologyolenchik.decor.DecorBlocks.KAMIANA_BABA)
				&& Mystery.offerAtMound(sp, pos, offering, data)) {
			event.setCanceled(true);
			event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
			return;
		}
		Settlement at = data.at(pos);
		if (sp.level().dimension() == net.minecraft.world.level.Level.OVERWORLD && ViyStory.use(sp, pos, data)) {
			event.setCanceled(true);
			event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
			return;
		}
		if (at != null && Mystery.inspectGrave(sp, pos, offering, at, data)) {
			event.setCanceled(true);
			event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
			return;
		}
		var be = sl.getBlockEntity(pos);
		if (!(be instanceof ChestBlockEntity) && !(be instanceof BarrelBlockEntity))
			return;
		if (!sp.isCreative() && Mystery.sealedMound(data, pos)) {
			event.setCanceled(true);
			sp.displayClientMessage(Component.literal("Спочатку запали поминальну свічку біля кам’яної баби."), true);
			return;
		}
		BlockState chest = sl.getBlockState(pos);
		if (be instanceof ChestBlockEntity && chest.getBlock() instanceof net.minecraft.world.level.block.ChestBlock chestBlock
				&& net.minecraft.world.level.block.ChestBlock.getContainer(chestBlock, chest, sl, pos, false) != null) {
			for (Settlement mystery : data.all())
				if (pos.equals(mystery.mysteryPos)) {
					Mystery.openedChest(sp, pos, mystery, data);
					break;
				}
		}
		Settlement s = data.near(pos, 32);
		if (s != null && !sp.isCreative() && s.buildingAt(pos) >= 0 && !mayUse(sp, s, pos) && !diaryAccess(sp, s, pos))
			rep(sp, s, data, -3, "Ти лізеш у чужу скриню!");
	}

	private static boolean mayUse(ServerPlayer player, Settlement s, BlockPos at) {
		String key = "Own" + player.getUUID();
		return s.extra.contains(key) && s.extra.getInt(key) == s.buildingAt(at)
				|| s.inn() && Inns.mayUse(player, s, at);
	}

	private static boolean diaryAccess(ServerPlayer player, Settlement s, BlockPos at) {
		if (s.mystery != Mystery.SUSPECT || Mystery.solved(s) || !s.mysteryKnown.contains(player.getUUID())
				|| !s.extra.contains("SusDiaryHouse"))
			return false;
		var house = s.building(s.extra.getInt("SusDiaryHouse"));
		return house != null && at.equals(house.local(house.hx() + house.w() - 3, 1, house.hz() + house.d() - 2));
	}

	@SubscribeEvent
	public static void onInteractEntity(PlayerInteractEvent.EntityInteract event) {
		if (!(event.getEntity() instanceof ServerPlayer sp) || event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND)
			return;
		SettlementData data = SettlementData.get(sp.serverLevel());
		ItemStack st = sp.getMainHandItem();
		Entity target = event.getTarget();
		if (BlackCat.feed(sp, target, st, data)
				|| target instanceof net.minecraft.world.entity.animal.Cow && st.is(net.minecraft.world.item.Items.BUCKET) && Mystery.milkStolen(sp, target, data)) {
			event.setCanceled(true);
			event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
		}
	}

	@SubscribeEvent
	public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
		if (!(event.getEntity() instanceof ServerPlayer sp))
			return;
		ItemStack st = event.getItemStack();
		SettlementData data = SettlementData.get(sp.serverLevel());
		Mystery.readEvidence(sp, st, data);
		Mystery.readWill(sp, st, data);
		if (st.is(SettlementContent.wreath)) {
			Settlement s = data.near(sp.blockPosition(), 48);
			if (s != null && Mystery.wreath(sp, s, data)) {
				if (s.mysteryStage >= Mystery.SOLVED && !sp.isCreative())
					st.shrink(1);
				event.setCanceled(true);
			}
		} else if (st.is(net.minecraft.world.item.Items.POPPY) || st.is(net.mcreator.mythologyolenchik.home.HomeContent.herbBundle)) {
			Settlement s = data.near(sp.blockPosition(), 48);
			if (s != null && Mystery.poppy(sp, s, data)) {
				if (!sp.isCreative() && st.is(net.minecraft.world.item.Items.POPPY))
					st.shrink(1);
				event.setCanceled(true);
			}
		} else if (st.is(SettlementContent.oldPlan)) {
			if (st.getTag() == null || !st.getTag().contains("Target")) {
				String v = Mystery.bindPlan(sp, st, data);
				if (v == null) {
					sp.displayClientMessage(Component.literal("§7План старий і стертий: поблизу ніхто не шукає скарбу. Спитай у селищах про чутки (дошка оголошень → «Чутки»)."), false);
					event.setCanceled(true);
					return;
				}
				sp.displayClientMessage(Component.literal("§6Розгорнув план. Схованка біля селища " + v + ". Тримай план у руці, щоб звірити напрям."), false);
			}
			planHint(sp, st);
			event.setCanceled(true);
		} else if (st.is(SettlementContent.letter) && st.getTag() != null && st.getTag().contains("Text")) {
			sp.displayClientMessage(Component.literal("§f" + st.getTag().getString("Text")), false);
			event.setCanceled(true);
		}
	}

	/** Підказка з плану скарбу: напрям і відстань (над панеллю предметів). */
	static void planHint(ServerPlayer sp, ItemStack st) {
		if (st.getTag() == null || !st.getTag().contains("Target"))
			return;
		boolean cache = st.getTag().contains("Entrance");
		BlockPos t = BlockPos.of(st.getTag().getLong(cache ? "Entrance" : "Target"));
		int dx = t.getX() - sp.getBlockX(), dz = t.getZ() - sp.getBlockZ();
		int dist = (int) Math.sqrt(dx * dx + dz * dz);
		if (cache) {
			sp.displayClientMessage(Component.literal(dist < 12 ? "Шукай замшілий кам’яний знак і дерев’яний люк."
					: "Схованка лежить " + direction(dx, dz) + ", " + (dist < 35 ? "вже недалеко." : "за межами дворів.")), true);
			return;
		}
		sp.displayClientMessage(Component.literal(dist < 3 ? "§6Тут! Копай униз — скриня зі скарбом під ногами (2–3 блоки)."
				: "§6Скарб: " + dist + " кроків " + direction(dx, dz) + (dist < 12 ? ". Уже близько — стережись сторожів!" : ".")), true);
	}

	static String direction(int dx, int dz) {
		double a = Math.toDegrees(Math.atan2(dx, -dz));
		String[] d = {"на північ", "на північний схід", "на схід", "на південний схід", "на південь", "на південний захід", "на захід", "на північний захід"};
		return d[(int) Math.floorMod(Math.round(a / 45.0), 8)];
	}
}
