package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

/** Щосекундне життя селища, поки його дошка завантажена. */
public final class VillageLife {
	private VillageLife() {
	}

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		populateAll(l, s, data);
		boolean players = false;
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(s.center, s.radius + 48)) {
				players = true;
				break;
			}
		if (!players)
			return;
		if (sec % 10 == 0)
			BoardQuests.refresh(l, s, data);
		Mystery.tick(l, s, data);
		ViyStory.tick(l, s, data, sec);
		if (sec % 5 == 0) {
			BoardQuests.tickHunts(l, s);
			Growth.tick(l, s, data);
			Community.tick(l, s, data);
			Fate.tick(l, s, data);
			Folk.tick(l, s, data);
		}
		service(l, s, data);
		Festivals.tick(l, s, data);
		Atmosphere.tick(l, s, data, sec);
		if (sec % 5 == 2)
			Stalls.tick(l, s);
		if (sec % 10 == 7)
			Workshops.tick(l, s);
		if (Village.winter(l) && !l.isRaining())
			for (ServerPlayer sp : l.players())
				if (sp.blockPosition().closerThan(s.center, s.radius + 16))
					l.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, sp.getX(), sp.getY() + 8, sp.getZ(), 40, 10, 3, 10, 0.02);
		Caravans.tick(l, s, data);
		Bandits.tick(l, s, data);
		Ghosts.tick(l, s, data);
		VillageEvents.tick(l, s, data, sec);
		CityEvents.tick(l, s, data, sec);
		WitchHunt.tick(l, s, data, sec);
		Storks.tick(l, s, data, sec);
		Farms.tick(l, s, data, sec);
		RuralOutskirts.tick(l, s, data, sec);
		VillageMice.tick(l, s, data, sec);
		if (sec % 10 == 5)
			Plitka.tick(l, s, data, false);
		// нічна варта
		int h = Village.hour(l);
		if (h >= 21 || h < 5)
			for (ServerPlayer sp : l.players())
				if (sp.blockPosition().closerThan(s.center, s.radius))
					BoardQuests.watch(sp, s, data);
	}

	/** Заселити одразу всі будівлі, чиї чанки завантажені (решта — щойно гравець підійде). */
	static void populateAll(ServerLevel l, Settlement s, SettlementData data) {
		for (int i = 1; i < s.buildings.size(); i++)
			if (!s.populated.contains(i) && !s.buildings.get(i).reserved())
				Growth.populate(l, s, i, data);
	}

	/** Дзвін на службу в святий день і репутація за те, що прийшов. */
	private static void service(ServerLevel l, Settlement s, SettlementData data) {
		if (ViyStory.silenced(l, s))
			return;
		int i = s.find(BuildingType.SHRINE);
		if (i < 0 || !Village.isHoly(l, s.culture))
			return;
		Building b = s.buildings.get(i);
		long day = Village.day(l);
		int t = (int) (l.getDayTime() % 24000L);
		if (s.serviceDay != day && t >= 900 && t < 3000) {
			s.serviceDay = day;
			s.attended.clear();
			data.changed();
			BlockPos bell = Community.belfryBell(s) != null ? Community.belfryBell(s) : b.local(2 + b.w() / 2, b.h() + 2, 2 + b.d() / 2);
			for (int k = 0; k < 3; k++)
				l.playSound(null, bell, s.culture == Culture.TATAR ? SoundEvents.NOTE_BLOCK_DIDGERIDOO.value() : SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 3F, 0.7F + k * 0.1F);
			Growth.announce(l, s, s.culture == Culture.TATAR ? "§6З мечеті " + s.kindOf() + " " + s.name + " лунає азан — кличе на джума-намаз." : "§6Дзвін " + s.kindIn() + " " + s.name + " кличе на службу.");
		}
		if (Village.serviceTime(l, s.culture) && l.getGameTime() % 100 == 0)
			for (ServerPlayer sp : l.players())
				if (b.box().isInside(sp.blockPosition()) && s.attended.add(sp.getUUID())) {
					int rep = s.addRep(sp.getUUID(), 3);
					data.changed();
					sp.displayClientMessage(Component.literal("§aГромада бачить, що ти прийшов на службу. §7(" + SettlementData.repTitle(rep) + ")"), true);
				}
	}

	/** Чумаки: раз на кілька днів уранці приїздять з возом солі, стоять на майдані до вечора, наступного ранку їдуть далі. */
	static final class Chumaks {
		private Chumaks() {
		}

		static void tick(ServerLevel l, Settlement s, SettlementData data) {
			long day = Village.day(l);
			int h = Village.hour(l);
			if (h < 7 || h > 9 || s.chumakDay >= 0 && day - s.chumakDay < 3)
				return;
			s.chumakDay = day;
			data.changed();
			RandomSource r = l.random;
			if (r.nextInt(4) == 0)
				return; // цього разу не доїхали
			double a = r.nextDouble() * Math.PI * 2;
			int dist = s.radius + 6;
			BlockPos edge = s.square().offset((int) (Math.cos(a) * dist), 0, (int) (Math.sin(a) * dist));
			if (!l.isPositionEntityTicking(edge))
				return;
			edge = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, edge);
			if (!l.getFluidState(edge.below()).isEmpty())
				return;
			Culture from = s.culture == Culture.TATAR ? Culture.NADDNIPRO : s.culture.ukrainian ? s.culture : Culture.STEP;
			int caravans = 1;
			for (int k = 0; k < caravans; k++) {
				BlockPos at = edge.offset(k * 3, 0, k * 2);
				at = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
				CartEntity cart = SettlementContent.cart.create(l);
				SettlerEntity ch = SettlementContent.settler.create(l);
				if (cart == null || ch == null)
					return;
				cart.setPair(true);
				cart.cargo().setItem(0, new ItemStack(SettlementContent.salt, 32));
				cart.cargo().setItem(1, new ItemStack(SettlementContent.taranya, 16));
				cart.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, r.nextFloat() * 360, 0);
				String name = PeopleNames.full(from, PeopleNames.first(from, false, r), PeopleNames.family(from, r), false);
				ch.setupWanderer(s, edge, day, cart.getUUID(), name, from);
				ch.moveTo(at.getX() + 1.5, at.getY(), at.getZ() + 0.5, 0, 0);
				cart.setLeader(ch.getUUID());
				l.addFreshEntity(cart);
				l.addFreshEntity(ch);
			}
			Growth.announce(l, s, "§6До " + s.kindOf() + " " + s.name + " в'їжджають чумаки з сіллю й тараню!");
			l.playSound(null, edge, SoundEvents.COW_AMBIENT, SoundSource.NEUTRAL, 2F, 0.6F);
		}
	}
}
