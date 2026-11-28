package net.mcreator.mythologyolenchik.settlement;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.LanternBlock;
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

import java.util.Set;
import java.util.List;
import java.util.HashSet;
import java.util.ArrayList;

/**
 * Як селище живе й росте: заселення будівель, покращення хат за проханням господарів, відбудова пустки,
 * будівництво нових хат на запасних ділянках, коли зростає добробут (по етапу на день), і новосели.
 */
public final class Growth {
	private Growth() {
	}

	public static final int BUILD_COST = 40;

	// ------------------------------------------------------------------ заселення

	/** Міські ремесла (у міщанських домах). */
	private static final Profession[] CITY_CRAFTS = {Profession.SHOEMAKER, Profession.COOPER, Profession.WEAVER, Profession.BASKETMAKER, Profession.SCRIBE,
			Profession.STOREKEEPER, Profession.CARPENTER, Profession.POTTER, Profession.TAILOR, Profession.CHUMAK};

	private static final Profession[] CRAFTS = {Profession.HERBALIST, Profession.WEAVER, Profession.POTTER, Profession.BEEKEEPER, Profession.SHEPHERD,
			Profession.COOPER, Profession.SHOEMAKER, Profession.CARPENTER, Profession.TAILOR, Profession.BASKETMAKER};

	private record Who(Profession p, boolean female, boolean child, boolean elder) {
		Who(Profession p, boolean female, boolean child) {
			this(p, female, child, false);
		}
	}

	/** Поселити жителів у будівлю i, якщо її чанк завантажено. Повертає true, коли зроблено. */
	/** Створити жителя в будівлі i і записати його в селище. */
	/** Вільне місце для людини (дві клітинки повітря, тверде під ногами) якнайближче до p — щоб не з'явитись у сіні чи стіні. */
	static BlockPos safeSpot(ServerLevel l, BlockPos p) {
		for (int rr = 0; rr <= 4; rr++)
			for (int dy = 0; dy <= 2; dy++)
				for (int dx = -rr; dx <= rr; dx++)
					for (int dz = -rr; dz <= rr; dz++) {
						if (Math.max(Math.abs(dx), Math.abs(dz)) != rr)
							continue;
						for (int sy : new int[] {dy, -dy}) {
							BlockPos q = p.offset(dx, sy, dz);
							if (SettlerEntity.walkable(l, q) && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty()
									&& l.getFluidState(q).isEmpty() && l.getBlockState(q.below()).isFaceSturdy(l, q.below(), net.minecraft.core.Direction.UP))
								return q;
						}
					}
		return l.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p);
	}

	/** Де з'являються новоселені (нова родина приїжджає від краю села); null — у самій хаті. */
	static BlockPos ARRIVAL;

	static SettlerEntity spawnResident(ServerLevel l, Settlement s, int i, Profession prof, boolean female, boolean child, boolean elder, String name, int slot,
			RandomSource r) {
		SettlerEntity e = SettlementContent.settler.create(l);
		if (e == null)
			return null;
		Building b = s.buildings.get(i);
		BlockPos at = ARRIVAL != null ? ARRIVAL : Village.inside(b, s.culture);
		e.setup(s, i, prof, female, child, name, r.nextInt(SettlerEntity.FACE_VARIANTS), slot);
		e.setElder(elder);
		BlockPos p = safeSpot(l, at.offset(r.nextInt(3) - 1, 0, r.nextInt(3) - 1));
		e.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, r.nextFloat() * 360, 0);
		l.addFreshEntity(e);
		Resident res = new Resident();
		res.uuid = e.getUUID();
		res.name = name;
		res.profession = prof;
		res.female = female;
		res.child = child;
		res.home = i;
		res.reqDay = -10;
		res.elder = elder;
		s.residents.add(res);
		return e;
	}

	/** Народження: раз на день (о 8-й) у хаті з парою й менше ніж трьома дітьми може з'явитися немовля. */
	static void births(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		if (s.birthDay == day || Village.hour(l) != 8)
			return;
		s.birthDay = day;
		data.changed();
		RandomSource r = l.random;
		int[] fc = Community.facets(s);
		if (r.nextInt(8) != 0 || fc[0] < 35 || fc[3] < 25)
			return;
		List<Integer> homes = new ArrayList<>();
		for (int i = 0; i < s.buildings.size(); i++) {
			Building b = s.buildings.get(i);
			if (!s.populated.contains(i) || b.type() != BuildingType.HOUSE && b.type() != BuildingType.RICH_HOUSE || !l.isPositionEntityTicking(Village.inside(b, s.culture)))
				continue;
			int men = 0, women = 0, kids = 0;
			for (Resident x : s.residents)
				if (x.home == i && !x.dead) {
					if (x.child)
						kids++;
					else if (x.female)
						women++;
					else
						men++;
				}
			int all = 0;
			for (Resident x : s.residents)
				if (x.home == i && !x.dead)
					all++;
			// немовляті потрібне своє місце (колиска поруч — але спати йому з матір'ю нема де): лише коли є вільне ліжко чи піч
			if (men > 0 && women > 0 && kids < 3 && all < Sleep.capacity(l, s, i))
				homes.add(i);
		}
		if (homes.isEmpty())
			return;
		int i = homes.get(r.nextInt(homes.size()));
		boolean f = r.nextBoolean();
		String name = PeopleNames.first(s.culture, f, r);
		if (spawnResident(l, s, i, Profession.CHILD, f, true, false, name, 3, r) == null)
			return;
		s.christenHome = i;
		s.christenDay = day;
		announce(l, s, "§dУ селищі " + s.name + " народилося немовля — " + name + "! Батьки шукають кумів на " + (s.culture.ukrainian ? "хрестини." : "свято імені."));
	}

	static boolean populate(ServerLevel l, Settlement s, int i, SettlementData data) {
		Building b = s.buildings.get(i);
		if (b.reserved())
			return false;
		BlockPos at = Village.inside(b, s.culture);
		if (!l.isPositionEntityTicking(at) || ARRIVAL != null && !l.isPositionEntityTicking(ARRIVAL))
			return false;
		// заселяти, лише коли вся ділянка вже збудована (усі її чанки згенеровані), — інакше стіни виростуть навколо людей
		for (int[] k : new int[][] {{0, 0}, {b.pw() - 1, 0}, {0, b.pd() - 1}, {b.pw() - 1, b.pd() - 1}})
			if (!l.isPositionEntityTicking(b.local(k[0], 0, k[1])))
				return false;
		s.populated.add(i);
		data.changed();
		RandomSource r = RandomSource.create(b.seed() ^ 0xFA111L ^ i);
		// місто: хто де живе й працює — за спільним міським реєстром (спершу посади, тоді люди, тоді житло)
		if (CityPeople.handles(s, b)) {
			String family = PeopleNames.family(s.culture, r);
			int slot = 0;
			for (CityPeople.Who w : CityPeople.of(s, i)) {
				String first = PeopleNames.first(s.culture, w.female(), r);
				spawnResident(l, s, i, w.p(), w.female(), w.child(), w.elder(), w.child() ? first : PeopleNames.full(s.culture, first, family, w.female()), slot++, r);
			}
			if (b.type() == BuildingType.TAVERN)
				Services.stableHorses(l, s, b);
			return true;
		}
		List<Who> who = new ArrayList<>();
		switch (b.type()) {
			case HOUSE, RICH_HOUSE -> {
				Profession craft = Profession.FARMER;
				Set<Profession> have = new HashSet<>();
				for (Resident x : s.residents)
					if (!x.dead)
						have.add(x.profession);
				for (Profession c : CRAFTS)
					if (!have.contains(c)) {
						craft = c;
						break;
					}
				// там, де завелося лихо (кішка на порозі, вогняний гість), знахарка — перша, кого селу треба
				boolean needHerb = (s.mystery == Mystery.BLACK_CAT || s.mystery == Mystery.PERELESNYK) && !have.contains(Profession.HERBALIST);
				// знахарка — у кожному селі: першу ж хату без неї віддають їй, ні рибалка, ні хлібороб її не витісняють
				if (needHerb || !have.contains(Profession.HERBALIST))
					craft = Profession.HERBALIST;
				else if ((s.culture == Culture.PODUNAVYA || s.culture == Culture.NORD) && (!have.contains(Profession.FISHER) || r.nextInt(3) == 0))
					craft = Profession.FISHER;
				else if (r.nextInt(3) == 0)
					craft = Profession.FARMER;
				// самотня вдова: у селі з «вогняним гостем» — перша ж хата, інакше — зрідка
				if (!needHerb && b.type() == BuildingType.HOUSE && Perelesnyk.loneWidowHere(s, r)) {
					boolean old = r.nextInt(3) == 0;
					String fam = PeopleNames.family(s.culture, r);
					String name = PeopleNames.full(s.culture, PeopleNames.first(s.culture, true, r), fam, true);
					SettlerEntity w = spawnResident(l, s, i, Profession.FARMER, true, false, old, name, 0, r);
					Perelesnyk.markLone(s, i, w == null ? null : w.getUUID(), PeopleNames.full(s.culture, PeopleNames.first(s.culture, false, r), fam, false));
					Atmosphere.livestock(l, s, b, i, r);
					return true;
				}
				boolean craftWoman = craft == Profession.WEAVER || craft == Profession.HERBALIST;
				who.add(new Who(craftWoman ? Profession.FARMER : craft, false, false));
				who.add(new Who(craftWoman ? craft : Profession.FARMER, true, false));
				int kids = b.type() == BuildingType.RICH_HOUSE ? 1 + r.nextInt(2) : r.nextInt(2);
				for (int k = 0; k < kids; k++)
					who.add(new Who(Profession.CHILD, r.nextBoolean(), true));
				// дід чи баба
				if (r.nextInt(3) == 0)
					who.add(new Who(Profession.FARMER, r.nextBoolean(), false, true));
				// не заселяти більше, ніж є де спати (ліжка, піч, лави + один піл, який господар доставить)
				int room = Math.max(2, Sleep.capacity(l, s, i) + 1);
				while (who.size() > room)
					who.remove(who.size() - 1);
			}
			case SHOP -> {
				// крамниця: господар за прилавком, жінка чи чоловік поруч займається своїм ремеслом удома, діти
				Profession k = CityShops.kind(b).keeper;
				boolean f = k == Profession.HERBALIST || k == Profession.TAILOR ? r.nextInt(3) > 0 : r.nextInt(4) == 0;
				who.add(new Who(k, f, false));
				who.add(new Who(f ? Profession.CARPENTER : Profession.WEAVER, !f, false));
				for (int k2 = r.nextInt(3); k2 > 0; k2--)
					who.add(new Who(Profession.CHILD, r.nextBoolean(), true));
				int room = Math.max(2, Sleep.capacity(l, s, i) + 1);
				while (who.size() > room)
					who.remove(who.size() - 1);
			}
			case TOWNHOUSE -> {
				// міщани: ремесла, яких у місті ще нема, далі — будь-які міські
				Set<Profession> have = new HashSet<>();
				for (Resident x : s.residents)
					if (!x.dead)
						have.add(x.profession);
				Profession craft = CITY_CRAFTS[r.nextInt(CITY_CRAFTS.length)];
				for (Profession c : CITY_CRAFTS)
					if (!have.contains(c)) {
						craft = c;
						break;
					}
				boolean craftWoman = craft == Profession.WEAVER || craft == Profession.HERBALIST;
				who.add(new Who(craftWoman ? Profession.CARPENTER : craft, false, false));
				who.add(new Who(craftWoman ? craft : Profession.WEAVER, true, false));
				for (int k = r.nextInt(3); k > 0; k--)
					who.add(new Who(Profession.CHILD, r.nextBoolean(), true));
				if (r.nextInt(4) == 0)
					who.add(new Who(Profession.WEAVER, true, false, true)); // стара мати
				int room = Math.max(2, Sleep.capacity(l, s, i) + 1);
				while (who.size() > room)
					who.remove(who.size() - 1);
			}
			case WAREHOUSE, GRANARY -> who.add(new Who(Profession.STOREKEEPER, false, false));
			case BAKERY -> who.add(new Who(Profession.BAKER, r.nextBoolean(), false));
			case WHEELWRIGHT -> who.add(new Who(Profession.CARPENTER, r.nextBoolean(), false));
			case BATHHOUSE -> who.add(new Who(Profession.BATHKEEPER, r.nextBoolean(), false));
			case STABLE -> who.add(new Who(Profession.HOSTLER, false, false));
			case COURTHOUSE -> who.add(new Who(Profession.JUDGE, false, false));
			case POST_OFFICE -> who.add(new Who(Profession.POSTMASTER, r.nextInt(3) == 0, false));
			case HOSPITAL -> who.add(new Who(Profession.DOCTOR, r.nextBoolean(), false));
			case LIBRARY -> who.add(new Who(Profession.LIBRARIAN, r.nextInt(3) == 0, false));
			case TRADING_HOUSE -> who.add(new Who(Profession.MERCHANT, r.nextInt(4) == 0, false));
			case GAMEHOUSE -> who.add(new Who(Profession.GAMESMASTER, false, false));
			case THEATRE -> who.add(new Who(Profession.PUPPETEER, r.nextBoolean(), false));
			case CEMETERY -> who.add(new Who(Profession.GRAVEDIGGER, false, false, r.nextBoolean()));
			case INN -> {
				// заїжджий двір: господар з господинею, конюх; кімнати нагорі — для подорожніх
				who.add(new Who(Profession.INNKEEPER, false, false));
				who.add(new Who(Profession.INNKEEPER, true, false));
				who.add(new Who(Profession.HOSTLER, false, false));
			}
			case MAYOR_HOUSE -> {
				// родина війта (сам війт ходить між домом і ратушею)
				who.add(new Who(Profession.WEAVER, true, false));
				for (int k = 1 + r.nextInt(2); k > 0; k--)
					who.add(new Who(Profession.CHILD, r.nextBoolean(), true));
			}
			case SMITHY -> who.add(new Who(Profession.SMITH, false, false));
			case TAVERN -> {
				boolean f = r.nextBoolean();
				if (s.inn())
					f = false;
				who.add(new Who(Profession.INNKEEPER, f, false));
				if (s.inn())
					who.add(new Who(Profession.INNKEEPER, true, false));
				who.add(new Who(Profession.HOSTLER, false, false));
			}
			case SHRINE -> {
				who.add(new Who(Profession.PRIEST, false, false));
				who.add(new Who(Profession.TEACHER, false, false));
			}
			case MILL -> who.add(new Who(Profession.MILLER, false, false));
			case BARN -> who.add(new Who(Profession.SHEPHERD, r.nextBoolean(), false));
			default -> {
				if (Village.townHall(b)) // у ратуші служить писар (канцелярія), сам війт — у ратуші від початку
					who.add(new Who(Profession.SCRIBE, r.nextInt(4) == 0, false));
				else
					return true;
			}
		}
		String family = PeopleNames.family(s.culture, r);
		int slot = 0;
		if (!s.city() && Village.isHouse(b.type()) && !who.isEmpty())
			RuralDecor.workyard(l, b, who.stream().map(Who::p).toList());
		for (Who w : who) {
			String first = PeopleNames.first(s.culture, w.female, r);
			String name = w.child ? first : PeopleNames.full(s.culture, first, family, w.female);
			spawnResident(l, s, i, w.p, w.female, w.child, w.elder, name, slot++, r);
		}
		if (!CityHouses.row(b.type()) && !Village.townHall(b) && b.type() != BuildingType.WAREHOUSE && b.type() != BuildingType.BATHHOUSE && b.type() != BuildingType.STABLE
				&& !CityPublic.is(b.type()))
			Atmosphere.livestock(l, s, b, i, r);
		if (b.type() == BuildingType.TAVERN)
			Services.stableHorses(l, s, b);
		if (!s.city() && b.type() == BuildingType.MILL)
			RuralServices.millCarts(l, b);
		if (!s.city() && ViyManor.is(b) && b.pd() - b.hz() - ViyManor.D >= 12) {
			String keeper = PeopleNames.full(s.culture, PeopleNames.first(s.culture, false, r), PeopleNames.family(s.culture, r), false);
			spawnResident(l, s, i, Profession.HOSTLER, false, false, false, keeper, 6, r);
		}
		return true;
	}

	// ------------------------------------------------------------------ живе будівництво

	private static Builder liveBuilder(ServerLevel l, Building b) {
		BoundingBox area = b.box().inflatedBy(5);
		return new Builder(l, area, b.origin(), b.facing());
	}

	/** Звести (чи перебудувати) хату на ділянці; limit — до якої локальної висоти (Integer.MAX_VALUE — повністю). */
	static void build(ServerLevel l, Culture c, Building b, BuildingType type, int limit, boolean terrain) {
		Builder bd = liveBuilder(l, b);
		if (terrain)
			Buildings.terraform(bd, c.palette(), b.pw(), b.pd());
		bd.limitY(limit);
		Buildings.plot(bd, c, type, b.w(), b.d(), b.h(), b.pw(), b.pd(), b.garden(), true, RandomSource.create(b.seed()));
		bd.limitY(Integer.MAX_VALUE);
		bd.finish();
	}

	/** Пустку відбудовано громадою: тепер це хата, в яку приїде родина. */
	static void restorePustka(ServerLevel l, Settlement s, SettlementData data) {
		int i = s.find(BuildingType.PUSTKA);
		if (i < 0)
			return;
		Building b = s.buildings.get(i).withType(BuildingType.HOUSE, false);
		s.buildings.set(i, b);
		if (b.w() > 0 && l.isLoaded(b.origin()))
			build(l, s.culture, b, BuildingType.HOUSE, Integer.MAX_VALUE, false);
		s.populated.remove(i);
		smoke(l, b);
		announce(l, s, "§6Громада відбудувала пустку " + s.kindIn() + " " + s.name + "! Скоро туди приїде нова родина.");
		data.changed();
	}

	/** Господар покращив хату: квіти під вікнами, вулик, ліхтарі на паркані, соняхи. */
	static void upgradeHouse(ServerLevel l, Settlement s, int home, SettlementData data) {
		Building b = s.building(home);
		if (b == null || b.w() <= 0)
			return;
		int lvl = s.upgrade(home) + 1;
		s.upgrades.put(home, lvl);
		s.prosperity = Math.min(100, s.prosperity + 3);
		decorate(l, s.culture, b, lvl);
		smoke(l, b);
		data.changed();
	}

	private static void put(ServerLevel l, BlockPos p, BlockState st) {
		if (l.getBlockState(p).canBeReplaced() && l.getBlockState(p.below()).isSolid())
			l.setBlockAndUpdate(p, st);
	}

	/** Чи клітинка двору вільна: не в хаті й не впритул до її стін, тверда земля під нею, повітря над нею. */
	private static boolean freeYard(ServerLevel l, Building b, int x, int z) {
		int hx = b.hx(), hz = b.hz();
		if (x >= hx - 1 && x <= hx + b.w() && z >= hz - 1 && z <= hz + b.d())
			return false;
		if (x < 1 || x > b.pw() - 2 || z < 1 || z > b.pd() - 2)
			return false;
		BlockPos p = b.local(x, 1, z);
		return l.getBlockState(p).canBeReplaced() && l.getFluidState(p).isEmpty() && l.getBlockState(p.below()).isSolid() && l.getBlockState(p.above()).isAir();
	}

	private static void yardPut(ServerLevel l, Building b, int x, int z, BlockState st) {
		if (freeYard(l, b, x, z))
			l.setBlockAndUpdate(b.local(x, 1, z), st);
	}

	static void decorate(ServerLevel l, Culture c, Building b, int lvl) {
		int w = b.w(), hx = b.hx(), hz = b.hz();
		// задній двір: усе ставиться біля заднього паркану, а не впритул до хати (k — ряд від паркану)
		int back = hz + b.d() + 1;
		java.util.function.IntUnaryOperator row = k -> Math.max(back, b.pd() - 2 - k);
		net.minecraft.core.Direction f = b.facing();
		if (lvl >= 1) {
			// квіти в горщиках під вікнами (на підвіконні знадвору — лише де під ними тверде)
			BlockState[] pots = {Blocks.POTTED_POPPY.defaultBlockState(), Blocks.POTTED_CORNFLOWER.defaultBlockState(), Blocks.POTTED_OXEYE_DAISY.defaultBlockState(),
					Blocks.POTTED_RED_TULIP.defaultBlockState()};
			for (int x = hx + 5; x <= hx + w - 2; x += 2)
				put(l, b.local(x, 1, hz - 1), pots[(x / 2) % pots.length]);
		}
		if (lvl >= 2) {
			// вулик і копиця на подвір'ї за хатою
			yardPut(l, b, 1, row.applyAsInt(1), Blocks.BEEHIVE.defaultBlockState().setValue(BeehiveBlock.FACING, f));
			yardPut(l, b, b.pw() - 2, row.applyAsInt(1), Blocks.HAY_BLOCK.defaultBlockState());
			for (int x : new int[] {0, b.pw() - 1}) {
				BlockPos post = b.local(x, 1, 0);
				if (!l.getBlockState(post).isAir() && l.getBlockState(post.above()).isAir())
					l.setBlockAndUpdate(post.above(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
			}
		}
		if (lvl >= 4) {
			// пасіка й лава
			yardPut(l, b, b.pw() - 3, row.applyAsInt(1), net.mcreator.mythologyolenchik.decor.DecorBlocks.VULYK.defaultBlockState()
					.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, f));
			yardPut(l, b, 2, row.applyAsInt(2), net.mcreator.mythologyolenchik.decor.DecorBlocks.LAVA.defaultBlockState()
					.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, f.getOpposite()));
		}
		if (lvl >= 5) {
			// сушарка з рушниками й гніздо лелеки на стовпі — ознака щасливої хати
			yardPut(l, b, 4, row.applyAsInt(1), net.mcreator.mythologyolenchik.decor.DecorBlocks.SUSHYLKA.defaultBlockState()
					.setValue(net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING, f));
			int pz = row.applyAsInt(0);
			if (freeYard(l, b, b.pw() - 2, pz)) {
				BlockPos pole = b.local(b.pw() - 2, 1, pz);
				boolean clear = true;
				for (int k = 1; k <= 5; k++)
					clear &= l.getBlockState(pole.above(k)).isAir();
				if (clear) {
					for (int k = 0; k < 4; k++)
						l.setBlockAndUpdate(pole.above(k), Blocks.OAK_LOG.defaultBlockState());
					l.setBlockAndUpdate(pole.above(4), net.mcreator.mythologyolenchik.decor.DecorBlocks.LELECHE_HNIZDO.defaultBlockState());
				}
			}
		}
		if (lvl >= 3) {
			// соняхи й квітник уздовж заднього паркану
			BlockState[] fl = {Blocks.POPPY.defaultBlockState(), Blocks.CORNFLOWER.defaultBlockState(), Blocks.AZURE_BLUET.defaultBlockState(), Blocks.LILY_OF_THE_VALLEY.defaultBlockState()};
			int z = row.applyAsInt(0);
			for (int x = 1; x < b.pw() - 1; x++) {
				if (!freeYard(l, b, x, z))
					continue;
				BlockPos p = b.local(x, 1, z);
				if (x % 3 == 0 && c != Culture.NORD) {
					if (l.getBlockState(p.above(2)).isAir()) {
						l.setBlockAndUpdate(p, Blocks.SUNFLOWER.defaultBlockState());
						l.setBlockAndUpdate(p.above(), Blocks.SUNFLOWER.defaultBlockState().setValue(net.minecraft.world.level.block.DoublePlantBlock.HALF,
								net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
					}
				} else {
					BlockState below = l.getBlockState(p.below());
					if (below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT) || below.is(Blocks.PODZOL) || below.is(Blocks.COARSE_DIRT))
						l.setBlockAndUpdate(p, fl[x % fl.length]);
				}
			}
		}
	}

	private static void smoke(ServerLevel l, Building b) {
		BlockPos c = b.local(b.hx() + b.w() / 2, 2, b.hz() + b.d() / 2);
		l.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 30, b.w() / 2.0, 1.5, b.d() / 2.0, 0.1);
		l.playSound(null, c, SoundEvents.VILLAGER_WORK_MASON, SoundSource.BLOCKS, 1F, 1F);
	}

	static void announce(ServerLevel l, Settlement s, String text) {
		for (ServerPlayer sp : l.players())
			if (sp.blockPosition().closerThan(s.center, s.radius + 64))
				sp.displayClientMessage(Component.literal(text), false);
	}

	/** Чи будується зараз щось (і що). */
	public static String status(Settlement s) {
		if (s.building >= 0)
			return "Громада будує нову хату (етап " + s.buildStage + " з 4).";
		boolean free = false;
		for (Building b : s.buildings)
			free |= b.reserved();
		if (!free)
			return "Вільних ділянок не лишилось.";
		return "Нова хата буде, коли добробут сягне " + BUILD_COST + " (зараз " + s.prosperity + ").";
	}

	// ------------------------------------------------------------------ щосекунди

	static void tick(ServerLevel l, Settlement s, SettlementData data) {
		long day = Village.day(l);
		if (s.building < 0) {
			if (s.prosperity < BUILD_COST)
				return;
			for (int i = 0; i < s.buildings.size(); i++) {
				Building b = s.buildings.get(i);
				if (!b.reserved() || !l.isLoaded(b.origin()) || !l.isLoaded(b.local(b.pw(), 0, b.pd())))
					continue;
				s.building = i;
				s.buildStage = 1;
				s.buildDay = day;
				s.prosperity -= 20;
				build(l, s.culture, b, BuildingType.HOUSE, 0, true);
				Community.scaffold(l, b.origin(), b.facing(), b.pw(), b.d() + 4, b.h() + 3, true);
				announce(l, s, "§6" + s.Kind() + " " + s.name + " росте: громада заклала нову хату!");
				data.changed();
				return;
			}
			return;
		}
		Building b = s.building(s.building);
		if (b == null || !b.reserved()) {
			s.building = -1;
			data.changed();
			return;
		}
		if (day <= s.buildDay || Village.hour(l) < 7 || !l.isLoaded(b.origin()))
			return;
		s.buildStage++;
		s.buildDay = day;
		if (s.buildStage == 2)
			build(l, s.culture, b, BuildingType.HOUSE, 2, false);
		else if (s.buildStage == 3)
			build(l, s.culture, b, BuildingType.HOUSE, b.h() + 1, false);
		else {
			Community.scaffold(l, b.origin(), b.facing(), b.pw(), b.d() + 4, b.h() + 3, false);
			build(l, s.culture, b, BuildingType.HOUSE, Integer.MAX_VALUE, false);
			s.buildings.set(s.building, b.withType(BuildingType.HOUSE, false));
			s.populated.remove(s.building);
			s.building = -1;
			smoke(l, b);
			announce(l, s, "§6До " + s.kindOf() + " " + s.name + " приїхали новосели!");
		}
		data.changed();
	}

	/** Робоче місце будівельника (якщо зараз щось будують — хату чи громадську споруду). */
	static BlockPos site(Settlement s) {
		Building b = s.building(s.building);
		return b == null ? Community.site(s) : b.local(b.pw() / 2, 1, Math.max(1, b.hz() - 2));
	}
}
