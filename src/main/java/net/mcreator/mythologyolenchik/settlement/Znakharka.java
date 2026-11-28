package net.mcreator.mythologyolenchik.settlement;

import javax.annotation.Nullable;

import net.minecraft.server.level.ServerLevel;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Building;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * До кого йти по пораду, коли в селі завелося щось недобре: знахарка свого села; як нема — знахарка сусіднього
 * (кажуть, у який бік і як далеко); як і там нема — стара баба-шептуха, що знає замовляння.
 */
final class Znakharka {
	private Znakharka() {
	}

	/** Хто радить: де живе, хто це і чи це справжня знахарка (а не шептуха). */
	record Who(Settlement village, Resident person, boolean herbalist) {
	}

	@Nullable
	static Who find(ServerLevel l, Settlement s) {
		Resident r = herbalist(s);
		if (r != null)
			return new Who(s, r, true);
		SettlementData data = SettlementData.get(l);
		Who near = null;
		double best = 900 * 900;
		for (Settlement o : data.all()) {
			if (o == s)
				continue;
			Resident h = herbalist(o);
			double d = o.center.distSqr(s.center);
			if (h != null && d < best) {
				best = d;
				near = new Who(o, h, true);
			}
		}
		if (near != null)
			return near;
		// баба-шептуха: найстарша жінка в селі
		Resident old = null;
		for (Resident x : s.residents)
			if (!x.dead && x.female && !x.child && (old == null || x.elder && !old.elder))
				old = x;
		return old == null ? null : new Who(s, old, false);
	}

	@Nullable
	private static Resident herbalist(Settlement s) {
		for (Resident x : s.residents)
			if (!x.dead && x.profession == Profession.HERBALIST)
				return x;
		return null;
	}

	static boolean is(ServerLevel l, Settlement s, SettlerEntity e) {
		Who w = find(l, s);
		return w != null && w.person().uuid.equals(e.getUUID());
	}

	/** «Іди до знахарки Ганни — її хата біля криниці» / «у сусідньому селі Липівка, на північ, кроків за 400». */
	static String where(ServerLevel l, Settlement s) {
		Who w = find(l, s);
		if (w == null)
			return "Знахарки в нас нема... Спитай у старих людей.";
		String name = w.person().name;
		String who = w.herbalist() ? "знахарки " + name : "баби " + name + " — вона шепче, замовляння знає";
		if (w.village() != s) {
			String dir = SettlementEvents.direction(w.village().center.getX() - s.center.getX(), w.village().center.getZ() - s.center.getZ());
			int dist = (int) Math.sqrt(w.village().center.distSqr(s.center));
			return "Іди до " + who + ". Тільки вона не в нас, а в селищі " + w.village().name + " — " + dir + ", кроків за " + (dist / 50 * 50 + 50) + ".";
		}
		Building b = s.building(w.person().home);
		return "Іди до " + who + (b != null ? ". Її хата — " + SettlementEvents.direction(b.door().getX() - s.center.getX(), b.door().getZ() - s.center.getZ()) + " від майдану." : ".");
	}
}
