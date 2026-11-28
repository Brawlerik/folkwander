package net.mcreator.mythologyolenchik.settlement;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import net.mcreator.mythologyolenchik.settlement.SettlementData.Resident;
import net.mcreator.mythologyolenchik.settlement.SettlementData.Settlement;

/**
 * Прикмети й нічні гості: спільне для «Чорної кішки» й «Вогняного гостя» — як жителі поводяться (план дня),
 * кнопки в розмові (знахарка, господар, вдова, священник), що кажуть у плітках, чия смерть «збулася».
 */
final class Omens {
	private Omens() {
	}

	/** Підправити план жителя: родина з кішкою на порозі ховається, сусіди обходять, вдова встає до «чоловіка». */
	@Nullable
	static SettlerEntity.Plan adjust(SettlerEntity e, @Nullable SettlerEntity.Plan p) {
		if (!(e.level() instanceof ServerLevel l) || e.ghost() || e.corpse() || e.settlementId() < 0)
			return p;
		Settlement s = e.settlement();
		if (s == null || Mystery.solved(s))
			return p;
		if (s.mystery == Mystery.BLACK_CAT)
			return BlackCat.adjust(l, e, s, p);
		if (s.mystery == Mystery.PERELESNYK)
			return Perelesnyk.adjust(l, e, s, p);
		return p;
	}

	/** Кнопки розмови: знахарка може бути й із сусіднього села, тому дивимось усі знайомі гравцеві таємниці. */
	static void options(ServerPlayer sp, SettlerEntity e, Settlement es, ListTag opts) {
		ServerLevel l = sp.serverLevel();
		for (Settlement s : SettlementData.get(l).all()) {
			if (Mystery.solved(s) && s.mystery != Mystery.PERELESNYK || !s.mysteryKnown.contains(sp.getUUID()))
				continue;
			if (s.mystery == Mystery.BLACK_CAT)
				BlackCat.options(l, sp, e, es, s, opts);
			else if (s.mystery == Mystery.PERELESNYK)
				Perelesnyk.options(l, sp, e, es, s, opts);
		}
	}

	static boolean owns(int a) {
		return a >= BlackCat.ASK_HERB && a < 240;
	}

	static void action(ServerPlayer sp, SettlerEntity e, int a) {
		if (a < Perelesnyk.FIRST)
			BlackCat.action(sp, e, a);
		else
			Perelesnyk.action(sp, e, a);
	}

	/** «Що дивного?» — особливі відповіді (свідчення сусідів, подяка господаря). null — звичайна чутка. */
	@Nullable
	static String talk(ServerPlayer sp, SettlerEntity e, Settlement s, SettlementData data) {
		if (s.mystery == Mystery.BLACK_CAT)
			return BlackCat.talk(sp, e, s, data);
		if (s.mystery == Mystery.PERELESNYK)
			return Perelesnyk.talk(sp, e, s, data);
		return null;
	}

	/** Плітки: забобонні й тверезі кажуть різне. */
	static void gossip(SettlerEntity e, Settlement s, List<String> lines, RandomSource r) {
		if (s.mystery == Mystery.BLACK_CAT)
			BlackCat.gossip(e, s, lines, r);
		else if (s.mystery == Mystery.PERELESNYK)
			Perelesnyk.gossip(e, s, lines, r);
	}

	/** Природна смерть у селі — чи не «збулася» прикмета. */
	static void died(ServerLevel l, Settlement s, Resident x) {
		if (s.mystery == Mystery.BLACK_CAT)
			BlackCat.died(l, s, x);
		else if (s.mystery == Mystery.PERELESNYK)
			Perelesnyk.died(l, s, x);
	}

	static boolean superstitious(SettlerEntity e) {
		return Folk.has(e, Folk.SUPERSTITIOUS) || e.elder() && e.female() || Folk.has(e, Folk.PIOUS) && (e.getUUID().getLeastSignificantBits() & 1) == 0;
	}

	static String pick(RandomSource r, String... v) {
		return v[r.nextInt(v.length)];
	}

	/** Номер ночі: вечір і передсвітанок — одна ніч (доба гри починається о 6:00, тож до шостої — ще той самий день). */
	static long night(ServerLevel l) {
		int h = Village.hour(l);
		return h >= 6 && h < 12 ? Village.day(l) - 1 : Village.day(l);
	}

	static int minute(ServerLevel l) {
		return (int) (l.getDayTime() % 1000L * 60 / 1000);
	}
}
