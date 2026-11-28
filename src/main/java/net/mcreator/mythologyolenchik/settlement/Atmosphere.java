package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.EntityType;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;

/**
 * Атмосфера селища: півні на світанку, собаки вночі, дим із комина, коли топлять піч, світло у вікнах увечері,
 * худоба в хлівах і дворах; пастух уранці виганяє череду на пасовище, увечері — назад.
 */
public final class Atmosphere {
	private Atmosphere() {
	}

	static final String HERD = "MOHerd";

	static void tick(ServerLevel l, Settlement s, SettlementData data, int sec) {
		int h = Village.hour(l);
		RandomSource r = l.random;
		// півні
		if (h == 5 && r.nextInt(3) == 0) {
			BlockPos p = randomHouse(s, r);
			if (p != null)
				l.playSound(null, p, SoundEvents.CHICKEN_AMBIENT, SoundSource.AMBIENT, 3F, 0.55F);
		}
		// собаки вночі
		if ((h >= 22 || h < 4) && r.nextInt(12) == 0) {
			BlockPos p = randomHouse(s, r);
			if (p != null)
				l.playSound(null, p, r.nextBoolean() ? SoundEvents.WOLF_AMBIENT : SoundEvents.WOLF_GROWL, SoundSource.AMBIENT, 1.6F, 1.1F + r.nextFloat() * 0.2F);
		}
		// пісні з шинку ввечері
		if (h >= 19 && h < 23 && r.nextInt(4) == 0) {
			int t = s.find(BuildingType.TAVERN);
			if (t >= 0)
				l.playSound(null, Village.inside(s.buildings.get(t), s.culture), SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.AMBIENT, 0.9F,
						0.6F + r.nextInt(10) * 0.08F);
		}
		boolean cooking = h >= 5 && h < 8 || h >= 11 && h < 13 || h >= 17 && h < 21 || s.culture == Culture.NORD && h >= 5 && h < 22;
		boolean lights = h >= 18 && h < 22;
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (!Village.isHouse(b.type()) && b.type() != BuildingType.TAVERN || b.type() == BuildingType.PUSTKA || b.reserved() || !s.populated.contains(i))
				continue;
			BlockPos in = Village.inside(b, s.culture);
			if (!l.isLoaded(in))
				continue;
			boolean lived = alive(s, i) || b.type() == BuildingType.TAVERN;
			// дим (де на комині вже димар — він курить сам)
			if (cooking && lived && sec % 2 == 0 && !Lights.hasChimney(l, s, i)) {
				BlockPos top = l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, b.local(b.hx() + b.w() / 2, 0, b.hz() + b.d() / 2));
				for (ServerPlayer sp : l.players())
					if (sp.blockPosition().closerThan(top, 96))
						l.sendParticles(sp, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, top.getX() + 0.5, top.getY() + 0.3, top.getZ() + 0.5, 1, 0.15, 0.2, 0.15, 0.01);
			}
		}
		// світло у вікнах: свічки й ліхтарі запалюють і гасять самі жителі
		Lights.tick(l, s, sec);
		if (sec % 10 == 0)
			herd(l, s, h);
	}

	private static boolean alive(Settlement s, int home) {
		for (Resident x : s.residents)
			if (x.home == home && !x.dead)
				return true;
		return false;
	}

	private static BlockPos randomHouse(Settlement s, RandomSource r) {
		if (s.buildings.size() < 2)
			return null;
		Building b = s.buildings.get(1 + r.nextInt(s.buildings.size() - 1));
		return b.reserved() ? null : Village.yard(b);
	}

	// ------------------------------------------------------------------ худоба

	/** Завести худобу в нову будівлю (викликається при заселенні). */
	static void livestock(ServerLevel l, Settlement s, Building b, int index, RandomSource r) {
		Culture c = s.culture;
		switch (b.type()) {
			case BARN -> {
				int cows = c == Culture.TATAR ? 1 : 2, sheep = c == Culture.TATAR || c == Culture.HUTSUL || c == Culture.NORD ? 4 : 2;
				for (int k = 0; k < cows; k++)
					spawn(l, s, k == 0 && c.ukrainian ? SettlementContent.ox : EntityType.COW, Village.inside(b, c), r, true, null);
				for (int k = 0; k < sheep; k++)
					spawn(l, s, EntityType.SHEEP, Village.inside(b, c), r, true, null);
				if (c == Culture.TATAR)
					spawn(l, s, EntityType.GOAT, Village.inside(b, c), r, true, null);
			}
			case HOUSE, RICH_HOUSE -> {
				int hens = b.garden() ? 3 : r.nextInt(3) == 0 ? 2 : 0;
				// своя худоба — у своїй загороді (якщо її нема — на подвір'ї); одразу знаємо господаря
				BlockPos pen = Village.pen(b);
				if (l.getBlockState(pen.below()).is(Blocks.FARMLAND))
					pen = Village.yard(b);
				for (int k = 0; k < hens; k++)
					spawn(l, s, EntityType.CHICKEN, pen, r, false, null, index);
				if (b.type() == BuildingType.RICH_HOUSE)
					spawn(l, s, c == Culture.TATAR ? EntityType.HORSE : EntityType.PIG, pen, r, false, null, index);
				if (c == Culture.PODUNAVYA) {
					// човен-каюк біля хати рибалки
					BlockPos y = Village.yard(b);
					net.minecraft.world.entity.vehicle.Boat boat = new net.minecraft.world.entity.vehicle.Boat(l, y.getX() + 0.5, y.getY() + 0.1, y.getZ() + 2.5);
					boat.setVariant(r.nextBoolean() ? net.minecraft.world.entity.vehicle.Boat.Type.SPRUCE : net.minecraft.world.entity.vehicle.Boat.Type.OAK);
					boat.setYRot(r.nextFloat() * 360);
					l.addFreshEntity(boat);
					for (int k = 0; k < 2; k++)
						spawn(l, s, EntityType.CHICKEN, y, r, false, null, index);
				}
			}
			default -> {
			}
		}
	}

	/** Чия худоба: номер хати-господаря + 1 (0 — ще не знаємо). Череда в хліві спільна для випасу, але кожна корова — чиясь. */
	static final String OWNER = "MOOwner";

	/** Чия це тварина; кому досі не призначено — визначити раз і запам'ятати: біля чиєї хати живе, а з череди — за жеребом. */
	static int owner(Animal a, Settlement s) {
		int o = a.getPersistentData().getInt(OWNER);
		if (o > 0)
			return o - 1;
		List<Integer> houses = new java.util.ArrayList<>();
		int best = -1;
		double bd = 64;
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (!Village.isHouse(b.type()) || b.reserved())
				continue;
			houses.add(i);
			double d = Village.yard(b).distSqr(a.blockPosition());
			if (d < bd) {
				bd = d;
				best = i;
			}
		}
		if (a.getPersistentData().getInt(HERD) > 0 || best < 0)
			best = houses.isEmpty() ? -1 : houses.get(Math.floorMod(a.getUUID().hashCode(), houses.size()));
		if (best < 0)
			return -1;
		a.getPersistentData().putInt(OWNER, best + 1);
		return best;
	}

	static void spawn(ServerLevel l, Settlement s, EntityType<? extends Animal> type, BlockPos at, RandomSource r, boolean herd, String name, int owner) {
		Animal a = type.create(l);
		if (a == null)
			return;
		a.getPersistentData().putInt(OWNER, owner + 1);
		spawnIt(l, s, a, at, r, herd, name);
	}

	private static void spawn(ServerLevel l, Settlement s, EntityType<? extends Animal> type, BlockPos at, RandomSource r, boolean herd, String name) {
		Animal a = type.create(l);
		if (a == null)
			return;
		spawnIt(l, s, a, at, r, herd, name);
	}

	private static void spawnIt(ServerLevel l, Settlement s, Animal a, BlockPos at, RandomSource r, boolean herd, String name) {
		BlockPos p = Growth.safeSpot(l, at.offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1));
		a.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360, 0);
		a.setPersistenceRequired();
		if (name != null)
			a.setCustomName(Component.literal(name));
		if (herd)
			a.getPersistentData().putInt(HERD, s.id + 1);
		l.addFreshEntity(a);
	}

	/** Череда: з 7 до 17 — на пасовищі, ввечері й уночі — біля хліва. */
	private static void herd(ServerLevel l, Settlement s, int h) {
		if (RuralOutskirts.pasture(s) != null)
			return;
		int barn = s.find(BuildingType.BARN);
		if (barn < 0)
			return;
		Building b = s.buildings.get(barn);
		boolean out = h >= 7 && h < 17 && !l.isRaining();
		BlockPos home = Village.inside(b, s.culture);
		BlockPos field = Village.pasture(s, s.id * 31);
		int key = s.id + 1;
		for (Animal a : l.getEntitiesOfClass(Animal.class, new AABB(s.center).inflate(s.radius + 40), x -> x.getPersistentData().getInt(HERD) == key)) {
			BlockPos goal = out ? field : home;
			if (a.blockPosition().closerThan(goal, out ? 7 : 4))
				continue;
			BlockPos g = goal.offset(a.getRandom().nextInt(5) - 2, 0, a.getRandom().nextInt(5) - 2);
			a.getNavigation().moveTo(g.getX() + 0.5, g.getY(), g.getZ() + 0.5, 1.0);
		}
	}
}
