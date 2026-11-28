package net.mcreator.mythologyolenchik.settlement;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;

import net.mcreator.mythologyolenchik.home.HomeContent;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;
import net.mcreator.mythologyolenchik.settlement.SettlerEntity.Plan;

import static net.mcreator.mythologyolenchik.settlement.SettlerEntity.*;

/**
 * Міське повсякдення поверх сільського розкладу: покупці по крамницях (зранку черга до пекаря), крамарі замітають перед
 * лавкою, підмайстри носять товар, по воду й погомоніти — до міської криниці, у суботу — до лазні, хто читає — у
 * книгозбірні, у середу — суд (люди слухають справу), у понеділок — рада в ратуші. Увечері — дім ігор (шахи, «млин»),
 * вертеп у вихідні, прогулянки садом, вечеря в заїжджому дворі. Вибір сталий щогодини (Leisure.roll).
 */
final class CityLife {
	private CityLife() {
	}

	static boolean city(Settlement s) {
		return s.find(BuildingType.TOWNHOUSE) >= 0 || s.find(BuildingType.SHOP) >= 0;
	}

	private static List<Building> all(Settlement s, BuildingType t) {
		List<Building> out = new ArrayList<>();
		for (Building b : s.buildings)
			if (b.type() == t)
				out.add(b);
		return out;
	}

	@Nullable
	private static Building one(Settlement s, BuildingType t) {
		int i = s.find(t);
		return i < 0 ? null : s.buildings.get(i);
	}

	@Nullable
	private static Building townHall(Settlement s) {
		for (Building b : s.buildings)
			if (Village.townHall(b))
				return b;
		return null;
	}

	/** Місто → до якого тіку триває розвантаження валки і де стоїть віз (комірник допомагає носити). */
	private static final java.util.Map<Integer, long[]> UNLOAD = new java.util.HashMap<>();

	/** Чумак у місті: годину (1000 тіків) носить сіль від возу до складу, тоді йде торгувати. null — не треба. */
	@Nullable
	static Plan chumakUnload(SettlerEntity e, Settlement s, ServerLevel l, @Nullable CartEntity cart) {
		if (!city(s) || cart == null)
			return null;
		Building wh = one(s, BuildingType.WAREHOUSE);
		if (wh == null)
			return null;
		net.minecraft.nbt.CompoundTag pd = e.getPersistentData();
		long now = l.getGameTime(), at = pd.getLong("OlUnloadAt");
		if (pd.getBoolean("OlUnloaded"))
			return null;
		if (at == 0 || at > now) {
			pd.putLong("OlUnloadAt", at = now);
			e.say("Гей, комірнику! Сіль привезли — приймай!");
		}
		if (now - at > 1000) {
			pd.putBoolean("OlUnloaded", true);
			UNLOAD.remove(s.id);
			e.say("Здали до комори, і запис є. Тепер — на майдан, торгувати.");
			return null;
		}
		UNLOAD.put(s.id, new long[] {at + 1000, cart.blockPosition().asLong()});
		boolean toStore = (now - at) / 160 % 2 == 1;
		return p(toStore ? wh.door() : cart.blockPosition(), CARRY, 0.8F, toStore ? SettlementContent.salt : Items.AIR, false);
	}

	private static Plan p(BlockPos pos, int act, float speed, net.minecraft.world.item.Item hand, boolean sit) {
		return new Plan(pos, act, speed, hand, sit, false);
	}

	/** Господар крамниці — той з подружжя, хто за прилавком. */
	private static boolean keeper(SettlerEntity e, Building hb, Profession prof) {
		return hb != null && hb.type() == BuildingType.SHOP && CityShops.kind(hb).keeper == prof && e.female() == CityPeople.keeperFemale(hb.origin(), CityShops.kind(hb));
	}

	/** Другий з подружжя — у майстерні за перегородкою. */
	private static boolean partner(SettlerEntity e, Building hb, Profession prof) {
		return hb != null && hb.type() == BuildingType.SHOP && CityShops.kind(hb).keeper == prof && !keeper(e, hb, prof);
	}

	/** Перед якими домами висить ліхтар на кронштейні (CityHouses: кожен другий дім без відступу фасаду) — і де під ним стати. */
	private static List<BlockPos> lanterns(Settlement s) {
		List<BlockPos> out = new ArrayList<>();
		for (Building b : s.buildings)
			if (CityHouses.row(b.type()) && CityHouses.hash(b.origin(), 17) % 2 == 0 && CityHouses.geo(b).front() == 0)
				out.add(b.local(CityHouses.hash(b.origin(), 19) % 2 == 0 ? 0 : b.w() - 1, 1, -2));
		return out;
	}

	/** Тротуари перед домами — маршрут прибиральника. */
	private static BlockPos street(Settlement s, int k) {
		List<Building> rows = new ArrayList<>();
		for (Building b : s.buildings)
			if (CityHouses.row(b.type()))
				rows.add(b);
		if (rows.isEmpty())
			return s.square();
		Building b = rows.get(Math.floorMod(k, rows.size()));
		return b.local(Math.floorMod(k * 7, Math.max(1, b.w())), 1, -2);
	}

	/** Вуличні служби: ліхтарник (на світанку гасить, звечора запалює, удень лагодить), прибиральник, вантажник. */
	@Nullable
	static Plan streetJob(SettlerEntity e, Settlement s, ServerLevel l, Profession prof, long today, int h, boolean holy) {
		int me = Math.floorMod(e.getUUID().hashCode(), 97);
		long t = l.getGameTime();
		if (prof == Profession.LAMPLIGHTER) {
			List<BlockPos> ls = lanterns(s);
			if (ls.isEmpty())
				return null;
			// обхід: щохвилини (1200 тіків) — до наступного ліхтаря
			BlockPos at = ls.get((int) Math.floorMod(t / 1200 + me, ls.size()));
			if (h == 6 || h == 7 || h >= 18 && h <= 20)
				return p(at, WORK, 0.9F, h >= 18 ? Items.TORCH : Items.SHEARS, false);
			if (!holy && h >= 8 && h < 17 && h != 12)
				return p(at, WORK, 0.85F, Items.SHEARS, false); // чистить скло, підрізає ґноти, доливає олію
		}
		if (holy || h < 7 || h >= 17 || h == 12)
			return null;
		if (prof == Profession.SWEEPER)
			return p(street(s, (int) (t / 600) + me), SWEEP, 0.8F, HomeContent.broom, false);
		if (prof == Profession.PORTER) {
			Building wh = one(s, BuildingType.WAREHOUSE);
			List<Building> shops = all(s, BuildingType.SHOP);
			if (wh == null || shops.isEmpty())
				return null;
			// туди з діжкою, назад порожнем
			long leg = t / 240 + me;
			Building to = shops.get((int) Math.floorMod(leg / 2, shops.size()));
			return leg % 2 == 0 ? p(wh.door(), LOAD, 0.8F, Items.BARREL, false) : p(CityShops.customerSpot(to, 0), CARRY, 0.8F, Items.BARREL, false);
		}
		return null;
	}

	/** Денні міські справи (до 17-ї). null — нехай іде звичайний розклад. */
	@Nullable
	static Plan day(SettlerEntity e, Settlement s, ServerLevel l, Building hb, Profession prof, long today, int h, int seed, boolean holy, boolean rain, boolean winter) {
		if (!city(s) || e.child() && h >= 8)
			return null;
		int wd = Village.weekday(l);
		int me = Math.floorMod(e.getUUID().hashCode(), 97);
		boolean shopkeeper = keeper(e, hb, prof), mate = partner(e, hb, prof);
		Plan street = streetJob(e, s, l, prof, today, h, holy);
		if (street != null)
			return street;
		// пекарня: другий з подружжя удосвіта й до обіду місить і пече за перегородкою
		if (mate && CityShops.kind(hb) == CityShops.Kind.BAKERY && h >= 5 && h <= 11 && !holy)
			return p(CityShops.workSpot(hb), WORK, 0.8F, Items.BREAD, false);
		// по обіді майстер іде до верстата — а за прилавок стає другий
		if (mate && (h == 13 || h == 14) && !holy && CityShops.kind(hb) != CityShops.Kind.BAKERY)
			return p(CityShops.keeperSpot(hb), WORK, 0.8F, Items.AIR, false);
		// крамар до відчинення замітає перед лавкою й розкладає товар
		if (shopkeeper && h == 7 && Leisure.roll(e, today, h, 1) < 60)
			return p(Village.porch(hb, s.culture), SWEEP, 0.8F, HomeContent.broom, false);
		// пекар удосвіта — у пекарні за перегородкою: місить тісто й саджає хліб у піч, о сьомій відчиняє крамницю
		if (shopkeeper && CityShops.kind(hb) == CityShops.Kind.BAKERY && (h == 5 || h == 6))
			return p(CityShops.workSpot(hb), WORK, 0.8F, Items.BREAD, false);
		// майстер (столяр, бондар, гончар, швець, шорник, зброяр) по обіді — за верстатом, покупців кличе дзвоник
		if (shopkeeper && (h == 13 || h == 14) && !holy && CityShops.kind(hb) != CityShops.Kind.BAKERY && Leisure.roll(e, today, h, 15) < 70)
			return p(CityShops.workSpot(hb), WORK, 0.8F, Items.AIR, false);
		// суд (середа): суддя на помості, писар суду, люди на лавах слухають, свідки
		Building court = one(s, BuildingType.COURTHOUSE);
		if (court != null && wd == 3 && (h == 10 || h == 11) && !holy) {
			if (prof == Profession.JUDGE)
				return p(CityPublic.judgeSeat(court), TALK, 0.8F, Items.WRITABLE_BOOK, true);
			if (!e.child() && !shopkeeper && Leisure.roll(e, today, 10, 2) < 18)
				return p(CityPublic.courtSeat(court, me), TALK, 0.85F, Items.AIR, true);
		}
		// немає окремого суду — суддя судить у ратуші (середа), писар записує
		Building hall0 = court == null ? townHall(s) : null;
		if (hall0 != null && wd == 3 && (h == 10 || h == 11) && !holy && prof == Profession.JUDGE)
			return p(hall0.local(hall0.hx() + hall0.w() / 2 - 2, 1, hall0.hz() + 4), TALK, 0.8F, Items.WRITABLE_BOOK, false);
		// рада в ратуші (понеділок): суддя, купець, книжник, писар і священник — довкола столу в залі
		Building hall = townHall(s);
		if (hall != null && wd == 1 && h == 10 && !holy
				&& (prof == Profession.JUDGE || prof == Profession.MERCHANT || prof == Profession.LIBRARIAN || prof == Profession.PRIEST || prof == Profession.SCRIBE)) {
			int k = Math.floorMod(me, 6);
			return p(hall.local(hall.hx() + hall.w() / 2 - 2 + k % 3 * 2, 1, hall.hz() + 4 + k / 3 * 2), TALK, 0.85F, Items.AIR, false);
		}
		if (e.child())
			return null;
		// ранкова черга до пекаря
		if (h == 7 && !shopkeeper && (e.female() || Leisure.roll(e, today, h, 3) < 30) && Leisure.roll(e, today, h, 4) < 35) {
			List<Building> bakeries = new ArrayList<>();
			for (Building b : all(s, BuildingType.SHOP))
				if (CityShops.kind(b) == CityShops.Kind.BAKERY)
					bakeries.add(b);
			if (!bakeries.isEmpty()) {
				Building b = bakeries.get(me % bakeries.size());
				return p(CityShops.customerSpot(b, Leisure.roll(e, today, h, 5) % 4), TALK, 0.85F, Items.AIR, false);
			}
		}
		// по воду до міської криниці — заразом і новини почути
		List<Building> wells = all(s, BuildingType.CITY_WELL);
		if (!wells.isEmpty() && (h == 6 || h == 16) && e.female() && !winter && Leisure.roll(e, today, h, 6) < 30) {
			Building w = wells.get(me % wells.size());
			return p(CityPublic.wellSpot(w, me), Leisure.roll(e, today, h, 7) < 50 ? CARRY : TALK, 0.8F, Items.BUCKET, false);
		}
		if (holy || h < 8 || h >= 17 || h == 12)
			return null;
		// покупці: у крамницю свого кварталу чи до тієї, що треба; торгуються з господарем
		if (!shopkeeper && (h <= 10 || h == 14 || h == 15) && Leisure.roll(e, today, h, 8) < 16) {
			List<Building> shops = all(s, BuildingType.SHOP);
			if (!shops.isEmpty()) {
				Building b = shops.get(Leisure.roll(e, today, h, 9) % shops.size());
				return p(CityShops.customerSpot(b, me), TALK, 0.85F, Items.AIR, false);
			}
		}
		// приїхала валка: комірник приймає сіль — носить від возу до складу
		long[] un = UNLOAD.get(s.id);
		if (un != null && l.getGameTime() > un[0])
			UNLOAD.remove(s.id);
		else if (un != null && prof == Profession.STOREKEEPER) {
			Building wh = one(s, BuildingType.WAREHOUSE);
			if (wh != null) {
				boolean toStore = (l.getGameTime() / 160 + me) % 2 == 0;
				return p(toStore ? wh.door() : BlockPos.of(un[1]), CARRY, 0.85F, toStore ? SettlementContent.salt : Items.AIR, false);
			}
		}
		// підмайстер несе товар до крамниці чи на склад
		if ((prof == Profession.CARPENTER || prof == Profession.COOPER || prof == Profession.POTTER || prof == Profession.STOREKEEPER) && h == 10 && Leisure.roll(e, today, h, 10) < 30) {
			List<Building> shops = all(s, BuildingType.SHOP);
			Building th = one(s, BuildingType.TRADING_HOUSE);
			if (prof == Profession.STOREKEEPER && th != null)
				return p(CityPublic.unload(th), LOAD, 0.8F, net.minecraft.world.item.Item.byBlock(net.minecraft.world.level.block.Blocks.BARREL), false);
			if (!shops.isEmpty())
				return p(CityShops.customerSpot(shops.get(me % shops.size()), 1), CARRY, 0.8F, net.minecraft.world.item.Item.byBlock(net.minecraft.world.level.block.Blocks.BARREL), false);
		}
		// поштар розносить листи (до полудня), до пошти приходять із листами
		Building post = one(s, BuildingType.POST_OFFICE);
		if (post == null && prof == Profession.POSTMASTER && (h == 10 || h == 11)) {
			List<Building> homes = all(s, BuildingType.TOWNHOUSE);
			if (!homes.isEmpty()) // поштар при заїжджому дворі розносить листи, що привезли подорожні
				return p(Village.porch(homes.get((int) Math.floorMod(l.getGameTime() / 900 + me, homes.size())), s.culture), GIVE, 0.9F, Items.PAPER, false);
		}
		if (post != null) {
			if (prof == Profession.POSTMASTER && h == 11) {
				List<Building> homes = all(s, BuildingType.TOWNHOUSE);
				if (!homes.isEmpty())
					return p(Village.porch(homes.get(Leisure.roll(e, today, h, 11) % homes.size()), s.culture), GIVE, 0.9F, Items.PAPER, false);
			}
			if (!shopkeeper && h == 11 && Leisure.roll(e, today, h, 12) < 6)
				return p(CityPublic.postmaster(post).north(2), GIVE, 0.85F, Items.PAPER, false);
		}
		// книгозбірня: хто грамотний і вільний — посидіти над книгою
		Building lib = one(s, BuildingType.LIBRARY);
		if (lib != null && (h == 14 || h == 15) && Leisure.roll(e, today, h, 13) < (prof == Profession.SCRIBE || prof == Profession.TEACHER ? 40 : 5))
			return p(CityPublic.reader(lib, me), LEARN, 0.85F, Items.BOOK, true);
		// гробар доглядає могили
		Building cem = one(s, BuildingType.CEMETERY);
		if (cem != null && prof == Profession.GRAVEDIGGER)
			return p(CityPublic.grave(cem, (int) (today * 3 + h)), h % 3 == 0 ? DIG : SWEEP, 0.8F, h % 3 == 0 ? Items.IRON_SHOVEL : HomeContent.broom, false);
		// шпиталь: лікар ходить між ліжками
		Building hosp = one(s, BuildingType.HOSPITAL);
		if (hosp != null && prof == Profession.DOCTOR && h % 2 == 1)
			return p(CityPublic.ward(hosp, h).north(), WORK, 0.8F, Items.GLASS_BOTTLE, false);
		// субота — лазня (жінки до обіду, чоловіки по обіді)
		Building bath = one(s, BuildingType.BATHHOUSE);
		if (bath != null && wd == 6 && (e.female() ? h == 10 || h == 11 : h == 15 || h == 16) && prof != Profession.BATHKEEPER && Leisure.roll(e, today, 6, 14) < 45)
			return p(CityHalls.steam(bath, me), SIT, 0.8F, Items.AIR, true);
		return null;
	}

	/** Вечірні міські розваги (17–21). */
	@Nullable
	static Plan evening(SettlerEntity e, Settlement s, ServerLevel l, Building hb, Profession prof, long today, int h, int seed, boolean holy, boolean rain) {
		if (!city(s) || h < 17 || h > 21)
			return null;
		int wd = Village.weekday(l);
		int me = Math.floorMod(e.getUUID().hashCode(), 97);
		// крамар зачиняє: замітає поріг, тоді — нагору, до своїх
		if (h == 17 && keeper(e, hb, prof) && Leisure.roll(e, today, h, 26) < 70)
			return p(Village.porch(hb, s.culture), SWEEP, 0.8F, HomeContent.broom, false);
		// вертеп: у суботу й неділю (і на свята) — лялькар у скриньці, глядачі на лавах, діти спереду
		Building th = one(s, BuildingType.THEATRE);
		boolean show = th != null && !rain && (wd == 6 || wd == 0 || holy) && (h == 18 || h == 19);
		if (show) {
			if (prof == Profession.PUPPETEER)
				return p(CityPublic.puppeteer(th), MUSIC, 0.8F, wd == 0 ? net.mcreator.mythologyolenchik.decor.DecorBlocks.LIRA : Items.STICK, false);
			if (Leisure.roll(e, today, h, 20) < (e.child() ? 70 : 35))
				return p(CityPublic.audience(th, e.child() ? me % 6 : me), SIT, 0.9F, Items.AIR, true);
		}
		if (e.child())
			return null;
		// дім ігор: шахи, «млин», кості — двоє за столом
		Building gh = one(s, BuildingType.GAMEHOUSE);
		if (gh != null) {
			if (prof == Profession.GAMESMASTER)
				return p(CityPublic.gamesmaster(gh), WORK, 0.8F, Items.PAPER, false);
			if (h >= 18 && h <= 20 && !e.female() && Leisure.roll(e, today, 18, 21) < 18)
				return p(CityPublic.player(gh, me), TALK, 0.85F, Items.AIR, true);
		}
		// сад: прогулянка, пари на лавах
		Building park = one(s, BuildingType.PARK);
		if (park != null && !rain && h >= 17 && h <= 19 && Leisure.roll(e, today, h, 22) < 14)
			return p(CityPublic.parkSeat(park, me), TALK, 0.8F, Items.AIR, Leisure.roll(e, today, h, 23) < 60);
		// заїжджий двір: повечеряти й послухати новини від подорожніх
		Building inn = one(s, BuildingType.INN);
		if (inn != null) {
			if (prof == Profession.INNKEEPER && hb == inn)
				return p(CityPublic.innkeeper(inn), WORK, 0.8F, Items.HONEY_BOTTLE, false);
			if (h >= 18 && h <= 20 && Leisure.roll(e, today, 18, 24) < 10)
				return p(CityPublic.innSeat(inn, me), Leisure.roll(e, today, h, 25) < 50 ? EAT : TALK, 0.85F, Items.BREAD, true);
		}
		return null;
	}
}
