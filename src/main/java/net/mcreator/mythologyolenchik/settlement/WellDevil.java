package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.mcreator.mythologyolenchik.forest.ForestStory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "mythology_olenchik")
final class WellDevil {
	private static final String ORIGIN = "WellDevilOrigin", OFFERING = "WellOffering";
	private static final String NAME = "Чорт із криниці";
	private static final int TRAPPED = 0, CLIMBING = 1, FREE = 2;

	private enum Temper {
		GREEDY("Скинь срібняк. А як скинеш, тоді поговоримо, скільки мені ще треба.", 18, 12),
		TIMID("Не лий нічого! І каміння не кидай. Спершу скажи, чого тобі треба.", 8, 5),
		LIAR("У мене тут під ногами скарбу на ціле село! Підсоби мені вилізти, поділюся.", 12, 7),
		BOLD("Чого витріщився? Кинь щось їстівне, поки я сам не стягнув твоє відро.", 14, 10),
		PRISONER("Мене замкнули тут під час повені. Ворот заклинив, та з повідцем, може, й виберуся.", 6, 0);

		final String greeting;
		final int price, bargain;
		Temper(String greeting, int price, int bargain) {
			this.greeting = greeting;
			this.price = price;
			this.bargain = bargain;
		}
	}

	private WellDevil() {}

	static void build(Builder b, CompoundTag site) {
		var rock = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
		var stone = Blocks.STONE_BRICKS.defaultBlockState();
		var timber = Blocks.SPRUCE_LOG.defaultBlockState();
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				if (Math.abs(x) + Math.abs(z) == 4)
					continue;
				b.set(x, -8, z, rock);
				boolean rim = Math.abs(x) == 2 || Math.abs(z) == 2;
				if (rim) {
					b.fill(x, -7, z, x, 0, z, stone);
					b.set(x, 1, z, rock);
				} else {
					b.air(x, -7, z, x, 1, z);
					if (x == -1)
						b.set(x, -7, z, Blocks.WATER.defaultBlockState());
				}
			}
		}
		b.fill(1, -7, 0, 1, 1, 0, Builder.facing(Blocks.LADDER.defaultBlockState(), Direction.WEST));
		for (int x : new int[] {-2, 2})
			b.fill(x, 2, 0, x, 4, 0, timber);
		b.fill(-2, 3, 0, 2, 3, 0, Builder.axis(timber, Direction.Axis.X));
		b.set(0, 2, 0, Blocks.CHAIN.defaultBlockState());
		b.set(0, 1, 0, Blocks.CHAIN.defaultBlockState());
		b.set(-1, 3, -1, Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true));
		b.set(-1, 4, -1, Builder.axis(timber, Direction.Axis.X));
		for (int x = -3; x <= 3; x++) {
			b.set(x, 4, -2, Builder.stairs(Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
			b.set(x, 4, 2, Builder.stairs(Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.NORTH, false));
			b.set(x, 5, -1, Builder.stairs(Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.SOUTH, false));
			b.set(x, 5, 1, Builder.stairs(Blocks.SPRUCE_STAIRS.defaultBlockState(), Direction.NORTH, false));
			b.set(x, 6, 0, Builder.slab(Blocks.SPRUCE_SLAB.defaultBlockState(), false));
		}
		b.set(0, 0, -3, stone);
		b.set(0, 1, -3, Builder.facing(Blocks.GRINDSTONE.defaultBlockState(), Direction.NORTH));
		b.set(-1, 0, -3, Blocks.GRAVEL.defaultBlockState());
		b.set(1, 0, -3, Blocks.COARSE_DIRT.defaultBlockState());
		b.set(2, 0, -3, Blocks.ROOTED_DIRT.defaultBlockState());
		b.set(-3, 0, 0, Blocks.COARSE_DIRT.defaultBlockState());
		b.set(-3, 1, 0, Blocks.FLOWER_POT.defaultBlockState());

		if (b.level instanceof ServerLevel level) {
			BlockPos at = b.world(0, 0, 0);
			var rand = RandomSource.create(level.getSeed() ^ at.asLong());
			site.putInt("Temper", rand.nextInt(Temper.values().length));
			spawn(level, site, at.offset(0, -7, -1));
		}
	}

	private static void spawn(ServerLevel level, CompoundTag site, BlockPos place) {
		var devil = SettlementContent.millGuest.create(level);
		if (devil == null)
			return;
		devil.moveTo(place, 180, 0);
		devil.setKind(MillGuestEntity.PIGLET);
		devil.setCustomName(Component.literal(NAME));
		devil.getPersistentData().putLong(ORIGIN, site.getLong("At"));
		if (level.addFreshEntity(devil)) {
			site.putUUID("Actor", devil.getUUID());
			site.putLong("ActorAt", place.asLong());
			SettlementData.get(level).changed();
		}
	}

	static boolean owns(MillGuestEntity guest) {
		return guest.getPersistentData().contains(ORIGIN);
	}

	@SubscribeEvent
	public static void click(PlayerInteractEvent.RightClickBlock event) {
		if (!(event.getEntity() instanceof ServerPlayer player) || event.getHand() != InteractionHand.MAIN_HAND
				|| !event.getLevel().getBlockState(event.getPos()).is(Blocks.GRINDSTONE))
			return;
		var site = WaysideSites.site(player.serverLevel(), event.getPos().offset(0, -1, 3), WaysideSites.Site.DEVIL_WELL);
		if (site == null || site.getInt("Stage") >= FREE)
			return;
		event.setCanceled(true);
		event.setCancellationResult(InteractionResult.SUCCESS);
		if (actor(player.serverLevel(), site) instanceof MillGuestEntity devil)
			talk(devil, player);
	}

	@SubscribeEvent
	public static void toss(ItemTossEvent event) {
		if (!(event.getPlayer() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD)
			return;
		ItemStack stack = event.getEntity().getItem();
		if (!stack.is(Economy.copper) && !stack.is(Economy.silver) && !stack.is(Items.APPLE) && !stack.is(Items.BREAD))
			return;
		var site = WaysideSites.nearest(player.serverLevel(), player.blockPosition(), WaysideSites.Site.DEVIL_WELL, 8,
				s -> s.getInt("Stage") == TRAPPED);
		if (site != null) {
			event.getEntity().getPersistentData().putLong(OFFERING, site.getLong("At"));
			event.getEntity().getPersistentData().putUUID("WellDonor", player.getUUID());
		}
	}

	static void talk(MillGuestEntity devil, ServerPlayer player) {
		var level = player.serverLevel();
		BlockPos at = BlockPos.of(devil.getPersistentData().getLong(ORIGIN));
		var site = WaysideSites.site(level, at, WaysideSites.Site.DEVIL_WELL);
		if (site == null || actor(level, site) != devil || !canTalk(player, devil, at, site))
			return;
		int stage = site.getInt("Stage");
		if (stage == FREE) {
			freeTalk(devil, player, site);
			return;
		}
		if (stage == CLIMBING) {
			reply(player, devil, "Тягни рівно! Ще трохи…");
			return;
		}
		var temper = Temper.values()[Math.floorMod(site.getInt("Temper"), Temper.values().length)];
		int price = site.getBoolean("Bargained") ? temper.bargain : temper.price;
		int credit = site.getCompound("Offers").getInt(player.getUUID().toString());
		int remaining = Math.max(0, price - credit);
		var choices = new ArrayList<ForestStory.Opt>();
		choices.add(new ForestStory.Opt(remaining == 0 ? "Домовитись і витягти чорта" : "Витягти за " + Economy.format(remaining), () -> {
			if (!canTalk(player, devil, at, site) || site.getInt("Stage") != TRAPPED)
				return;
			if (!player.getMainHandItem().is(Items.LEAD) && !player.getOffhandItem().is(Items.LEAD)) {
				reply(player, devil, "Повідця маєш? Зачепи його за старий ланцюг, і я вилізу.");
				return;
			}
			if (!clearShaft(level, at)) {
				reply(player, devil, "Вище мене щось застрягло. Розчисти шахту.");
				return;
			}
			int currentPrice = site.getBoolean("Bargained") ? temper.bargain : temper.price;
			int due = Math.max(0, currentPrice - site.getCompound("Offers").getInt(player.getUUID().toString()));
			if (!Economy.pay(player, due)) {
				reply(player, devil, "Ані повної плати, ані доброї поруки. Я почекаю.");
				return;
			}
			site.putInt("Stage", CLIMBING);
			site.putUUID("Rescuer", player.getUUID());
			site.putBoolean("Favor", temper != Temper.LIAR || site.getBoolean("Bargained"));
			SettlementData.get(level).changed();
			level.playSound(null, at, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, .8F, .75F);
		}));
		if (!site.getBoolean("Bargained"))
			choices.add(new ForestStory.Opt(temper == Temper.LIAR ? "Збрехати, що скарб уже у твоїх руках" : "Поторгуватися",
					() -> bargain(player, devil, at, site, temper)));
		choices.add(new ForestStory.Opt("Чого ти тут сидиш?", () ->
				reply(player, devil, "Колись я допався до чужих грошей. Звідтоді кручуся на дні. Кинеш хліб, яблуко, мідяк чи срібняк — зарахую в плату.")));
		choices.add(ForestStory.bye("Ну, сиди далі."));
		ForestStory.show(player, devil, NAME, temper.greeting + (credit > 0 ? " За підношення я вже записав тобі " + Economy.format(credit) + "." : ""), choices);
	}

	private static boolean canTalk(ServerPlayer player, MillGuestEntity devil, BlockPos at, CompoundTag site) {
		return player.level() == devil.level() && devil.isAlive() && actor(player.serverLevel(), site) == devil
				&& (player.distanceToSqr(devil) <= 25 || site.getInt("Stage") < FREE && at.closerToCenterThan(player.position(), 5));
	}

	private static boolean clearShaft(ServerLevel level, BlockPos at) {
		for (int y = -7; y <= 1; y++) {
			BlockPos p = at.offset(0, y, -1);
			if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty())
				return false;
		}
		return true;
	}

	private static void bargain(ServerPlayer player, MillGuestEntity devil, BlockPos at, CompoundTag site, Temper temper) {
		if (!canTalk(player, devil, at, site) || site.getInt("Stage") != TRAPPED || site.getBoolean("Bargained"))
			return;
		boolean leverage = switch (temper) {
			case GREEDY, BOLD -> site.getCompound("Offers").getInt(player.getUUID().toString()) >= 2;
			case TIMID -> player.isHolding(Items.WATER_BUCKET) || player.isHolding(Items.COBBLESTONE);
			case LIAR, PRISONER -> true;
		};
		if (leverage) {
			site.putBoolean("Bargained", true);
			SettlementData.get(player.serverLevel()).changed();
		}
		String text = switch (temper) {
			case TIMID -> leverage ? "Гаразд, гаразд! Тільки відро чи каміння прибери." : "Чим ти мене лякаєш? Оце я маю боятися твого голосу?";
			case LIAR -> "Бачив ти, кажеш, мої скарби з того боку? А, пропади вони. Давай за менше.";
			case PRISONER -> "Умовились. Якщо справді витягнеш, мені нічого більш і не треба.";
			default -> leverage ? "Гаразд, половини ласки я тобі не забуду." : "Спершу покажи, що з тобою є про що домовлятися. Кинь хоч хліб.";
		};
		reply(player, devil, text);
	}

	private static void reply(ServerPlayer player, MillGuestEntity devil, String text) {
		ForestStory.show(player, devil, NAME, text, List.of(new ForestStory.Opt("Продовжити розмову", () -> talk(devil, player)), ForestStory.bye("Гаразд.")));
	}

	private static net.minecraft.world.entity.Entity actor(ServerLevel level, CompoundTag site) {
		return site.hasUUID("Actor") ? level.getEntity(site.getUUID("Actor")) : null;
	}

	static void tick(MillGuestEntity devil, ServerLevel level) {
		BlockPos at = BlockPos.of(devil.getPersistentData().getLong(ORIGIN));
		var site = WaysideSites.site(level, at, WaysideSites.Site.DEVIL_WELL);
		if (site == null || !site.hasUUID("Actor") || !site.getUUID("Actor").equals(devil.getUUID())) {
			devil.discard();
			return;
		}
		if (site.getInt("Stage") == TRAPPED) {
			if (devil.tickCount % 20 == 2)
				acceptOfferings(devil, level, at, site);
			if (devil.tickCount % 160 == 11 && level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 22, false) != null) {
				level.playSound(null, at.below(2), SoundEvents.EVOKER_AMBIENT, SoundSource.NEUTRAL, .42F, .65F);
				level.playSound(null, at.below(2), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, .36F, .9F);
			}
			if (site.getInt("Temper") == Temper.BOLD.ordinal() && devil.tickCount % 200 == 80
					&& level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 7, false) != null) {
				level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM,
						new ItemStack(Items.FLINT)), at.getX() + .5, at.getY() + .65, at.getZ() + .5, 6, .28, .45, .28, .07);
				level.playSound(null, at, SoundEvents.STONE_HIT, SoundSource.BLOCKS, .55F, .8F);
			}
			return;
		}
		if (site.getInt("Stage") == CLIMBING) {
			if (!clearShaft(level, at))
				return;
			devil.setNoGravity(true);
			devil.setAct(MillGuestEntity.FLY);
			double top = at.getY() + 0.92;
			double y = Math.min(top, devil.getY() + .13);
			devil.setPos(at.getX() + .5, y, at.getZ() - .5);
			devil.setDeltaMovement(Vec3.ZERO);
			if (y < top)
				return;
			var exit = WaysideSites.stand(level, at.getX() + 3, at.getZ() - 3);
			if (exit == null)
				exit = WaysideSites.stand(level, at.getX(), at.getZ() - 4);
			if (exit == null)
				return;
			devil.moveTo(exit, 90, 0);
			devil.setNoGravity(false);
			devil.setAct(MillGuestEntity.LAUGH);
			site.putInt("Stage", FREE);
			site.putLong("ActorAt", exit.asLong());
			site.putLong("WanderAfter", level.getGameTime() + 3200);
			SettlementData.get(level).changed();
			return;
		}
		devil.setNoGravity(false);
		if (devil.tickCount % 100 == 22) {
			site.putLong("ActorAt", devil.blockPosition().asLong());
			SettlementData.get(level).changed();
			roam(devil, level, site);
		}
	}

	private static void acceptOfferings(MillGuestEntity devil, ServerLevel level, BlockPos at, CompoundTag site) {
		if (!(site.get("Offers") instanceof CompoundTag))
			site.put("Offers", new CompoundTag());
		var ledger = site.getCompound("Offers");
		AABB bottom = new AABB(at.offset(-1, -7, -1), at.offset(2, -4, 2));
		for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, bottom,
				e -> e.getPersistentData().contains(OFFERING) && e.getPersistentData().getLong(OFFERING) == at.asLong())) {
			var stack = item.getItem();
			int value = stack.is(Items.APPLE) || stack.is(Items.BREAD) ? 2 : Economy.worth(stack);
			if (value <= 0 || !item.getPersistentData().hasUUID("WellDonor"))
				continue;
			String donor = item.getPersistentData().getUUID("WellDonor").toString();
			int count = Math.min(stack.getCount(), (30 - ledger.getInt(donor)) / value);
			if (count <= 0)
				continue;
			ledger.putInt(donor, ledger.getInt(donor) + value * count);
			stack.shrink(count);
			if (stack.isEmpty())
				item.discard();
			else
				item.setItem(stack.copy());
			devil.setAct(MillGuestEntity.LAUGH);
			level.playSound(null, at.below(2), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, .6F, 1.13F);
			SettlementData.get(level).changed();
		}
	}

	private static void roam(MillGuestEntity devil, ServerLevel level, CompoundTag site) {
		devil.setAct(MillGuestEntity.IDLE);
		var data = SettlementData.get(level);
		var village = data.byId(site.getInt("Village"));
		var around = village == null ? BlockPos.of(site.getLong("At")) : village.center;
		if (village != null && !site.contains("Pocket")) {
			var loose = level.getEntitiesOfClass(ItemEntity.class, devil.getBoundingBox().inflate(2),
					e -> e.getItem().is(Items.WHEAT) || e.getItem().is(Items.APPLE) || e.getItem().is(Items.BREAD));
			if (!loose.isEmpty()) {
				var item = loose.get(0);
				site.put("Pocket", item.getItem().split(1).save(new CompoundTag()));
				if (item.getItem().isEmpty())
					item.discard();
				SettlementData.get(level).changed();
			}
		}
		int reach = village == null ? 12 : Math.min(36, village.radius);
		for (int i = 0; i < 8; i++) {
			int x = around.getX() + devil.getRandom().nextInt(-reach, reach + 1);
			int z = around.getZ() + devil.getRandom().nextInt(-reach, reach + 1);
			var dest = WaysideSites.stand(level, x, z);
			if (dest != null && (village == null || village.buildingAt(dest) < 0) && devil.getNavigation().moveTo(x + .5, dest.getY(), z + .5, .8))
				break;
		}
	}

	private static void freeTalk(MillGuestEntity devil, ServerPlayer player, CompoundTag site) {
		var choices = new ArrayList<ForestStory.Opt>();
		boolean friend = site.getBoolean("Favor") && site.hasUUID("Rescuer") && site.getUUID("Rescuer").equals(player.getUUID());
		choices.add(new ForestStory.Opt("Що маєш на продаж?", () -> {
			if (player.distanceToSqr(devil) > 25)
				return;
			long day = player.serverLevel().getDayTime() / 24000;
			if (site.contains("TradeDay") && site.getLong("TradeDay") == day) {
				reply(player, devil, "На сьогодні вже все виторгував.");
				return;
			}
			int price = friend ? 4 : 8;
			ForestStory.show(player, devil, NAME, "Кремінь і вугілля віддам за " + Economy.format(price) + ".", List.of(
					new ForestStory.Opt("Купити", () -> {
						if (player.distanceToSqr(devil) > 25 || site.contains("TradeDay") && site.getLong("TradeDay") == day || !Economy.pay(player, price))
							return;
						site.putLong("TradeDay", day);
						SettlementData.get(player.serverLevel()).changed();
						give(player, new ItemStack(Items.FLINT, 2));
						give(player, new ItemStack(Items.COAL, 2));
					}), ForestStory.bye("Обійдуся.")));
		}));
		if (friend)
			choices.add(new ForestStory.Opt("Просити ласку за давню угоду", () -> {
				if (player.distanceToSqr(devil) > 25)
					return;
				if (site.contains("Pocket")) {
					ItemStack stack = ItemStack.of(site.getCompound("Pocket"));
					site.remove("Pocket");
					give(player, stack);
					reply(player, devil, "Знайшлося на дорозі. Як питатимуть, то мене тут не бачив.");
				} else if (!site.getBoolean("PaidFavor")) {
					site.putBoolean("PaidFavor", true);
					Economy.award(player, 8);
					reply(player, devil, "Колись ти мене з дна витяг. На тобі мідяків на дорогу.");
				} else
					reply(player, devil, "Давні рахунки вже звели. Коли назбираю чогось цікавого, спитай знову.");
				SettlementData.get(player.serverLevel()).changed();
			}));
		choices.add(ForestStory.bye("Побачимось."));
		ForestStory.show(player, devil, NAME, friend ? "Хто б подумав, що я знову тебе зустріну!" : "Села великі, а розійтися з людьми ніяк.", choices);
	}

	private static void give(ServerPlayer player, ItemStack stack) {
		if (!player.getInventory().add(stack))
			player.drop(stack, false);
	}

	@SubscribeEvent
	public static void travel(TickEvent.LevelTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
				|| level.getGameTime() % 100 != 0 || level.players().isEmpty())
			return;
		var data = SettlementData.get(level);
		for (var site : WaysideSites.wells(data)) {
			if (site.getInt("Stage") != FREE || level.getGameTime() < site.getLong("WanderAfter"))
				continue;
			var from = BlockPos.of(site.getLong("ActorAt"));
			if (level.getNearestPlayer(from.getX(), from.getY(), from.getZ(), 36, false) != null)
				continue;
			var village = data.all().stream().filter(s -> s.id != site.getInt("Village") && s.center.distSqr(from) < 1100 * 1100
					&& level.getNearestPlayer(s.center.getX(), s.center.getY(), s.center.getZ(), 90, false) != null)
					.min(Comparator.comparingDouble(s -> s.center.distSqr(from))).orElse(null);
			if (village == null)
				continue;
			var arrival = village.buildings.stream().filter(b -> b.type() == BuildingType.TAVERN || b.type() == BuildingType.SQUARE).findFirst();
			BlockPos near = arrival.map(b -> b.door().relative(b.facing(), 3)).orElse(village.center.north(7));
			BlockPos spot = WaysideSites.stand(level, near.getX(), near.getZ());
			if (spot == null)
				continue;
			var old = actor(level, site);
			if (old != null) {
				old.teleportTo(spot.getX() + .5, spot.getY(), spot.getZ() + .5);
				site.putLong("ActorAt", spot.asLong());
			} else {
				if (level.hasChunkAt(from))
					continue;
				spawn(level, site, spot);
			}
			site.putInt("Village", village.id);
			site.putLong("WanderAfter", level.getGameTime() + 24000);
			data.changed();
		}
	}
}
