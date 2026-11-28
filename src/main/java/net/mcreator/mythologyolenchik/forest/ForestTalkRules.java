package net.mcreator.mythologyolenchik.forest;

import javax.annotation.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

import net.mcreator.mythologyolenchik.client.model.LisovykModel;

/**
 * Коли з лісовиком можна говорити. Правило одне для всіх лісових духів (і про нього пише сторінка «Як говорити з
 * лісовиком»): він не говорить із тим, хто біжить, тримає сокиру чи зброю, щойно рубав живе або має на собі гнів лісу.
 * Гостинець (хліб, мед, ягоди) в руці пом'якшує гнів. Люди в лісі (лісничий, заблукалий, чумак…) говорять завжди.
 * Коли розмова можлива, дух сам подає знак: дивиться на гравця, над ним в'ється пилок, а вперше — тиха підказка.
 */
public final class ForestTalkRules {
	private ForestTalkRules() {
	}

	/** Ролі лісових духів, із якими можна говорити (решта — видіння, тіні, переслідувачі). */
	static boolean spiritTalker(LisovykEntity e) {
		int r = e.role();
		return r == LisovykEntity.R_HOST || r == LisovykEntity.R_REST || r == LisovykEntity.R_HELPER || r == LisovykEntity.R_GUARD
				|| r == LisovykEntity.R_MASTER || r == LisovykEntity.R_TRAVELER || r == LisovykEntity.R_MOKHOVYK
				|| r == LisovykEntity.R_GATHER && e.look() != LisovykModel.LOOK_PEASANT && e.look() != LisovykModel.LOOK_HUNTER;
	}

	static boolean weapon(ItemStack s) {
		return s.getItem() instanceof AxeItem || s.getItem() instanceof SwordItem || s.getItem() instanceof BowItem || s.getItem() instanceof CrossbowItem
				|| s.getItem() instanceof TridentItem;
	}

	static boolean gift(ItemStack s) {
		return s.is(Items.BREAD) || s.is(Items.HONEY_BOTTLE) || s.is(Items.SWEET_BERRIES) || s.is(Items.GLOW_BERRIES) || s.is(Items.APPLE)
				|| s.is(ForestItems.wildHoney) || s.is(ForestItems.forestGift);
	}

	/** Чому дух зараз мовчить; null — можна говорити. */
	@Nullable
	static String refusal(ServerPlayer p, LisovykEntity e, ItemStack hand) {
		if (!spiritTalker(e))
			return null;
		boolean master = e.role() == LisovykEntity.R_MASTER;
		if (weapon(p.getMainHandItem()) || weapon(p.getOffhandItem()))
			return master ? "Господар лісів дивиться на зброю в твоїх руках і мовчить. Опусти її." : "Він не зводить очей зі зброї в твоїх руках. Сховай її — тоді заговорить.";
		if (p.isSprinting())
			return "Хто біжить лісом, того ліс не чує. Зупинись.";
		if (master || e.role() == LisovykEntity.R_GUARD)
			return null; // далі — їхня власна історія (гнів, угода, двобій)
		if (gift(hand))
			return null;
		if (ForestLogging.rage(p) >= 4)
			return "Від тебе пахне свіжою живицею. Він відвертається.";
		HiddenForests.Forest f = Deception.forestAt(p.serverLevel(), e.blockPosition());
		if (f != null && ForestMemory.get(p.server).of(p.getUUID(), f.key).hostility > 60)
			return "Він дивиться крізь тебе, ніби тебе тут нема. Ліс ще не простив. Може, гостинець у руці пом'якшить його?";
		return null;
	}

	/** Сервер, раз на секунду для кожного духа: знак, що він готовий говорити. */
	static void beckon(ServerLevel level, LisovykEntity e, ServerPlayer p) {
		if (!spiritTalker(e) || e.distanceTo(p) > 7 || refusal(p, e, p.getMainHandItem()) != null)
			return;
		e.getLookControl().setLookAt(p, 20, 20);
		level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, e.getX(), e.getEyeY() + 0.5, e.getZ(), 2, 0.25, 0.15, 0.25, 0);
		if (!e.talkHinted && LisovykEntity.lookedAt(p, e, 0.95)) {
			e.talkHinted = true;
			p.displayClientMessage(Component.literal("§7§oВін дивиться на тебе й чекає. Заговори (ПКМ)."), true);
		}
	}
}
