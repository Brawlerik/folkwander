package net.mcreator.mythologyolenchik.hut;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.ServerChatEvent;

import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;

import javax.annotation.Nullable;

import java.util.ArrayList;

/**
 * Хату ламають — вона встає й гониться за кривдником (болотяна — починає бій).
 * «Хатко, хатко, стань до лісу задом, а до мене передом» — хата обертається дверима до гравця, сідає й до ранку наступного дня його не чіпає.
 * Болотяну закляттям не вмовиш — її треба перемогти.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik")
public final class HutEvents {
	public static final String FRIEND_TAG = "mythology_olenchik_hut_friend";

	private HutEvents() {
	}

	@Nullable
	private static HutHeartBlockEntity heartFor(ServerLevel level, BlockPos pos) {
		for (HutHeartBlockEntity be : new ArrayList<>(HutHeartBlockEntity.LOADED))
			if (!be.isRemoved() && be.getLevel() == level && HutEntity.inHut(level, be.getBlockPos(), pos))
				return be;
		return null;
	}

	@SubscribeEvent
	public static void onBreak(BlockEvent.BreakEvent event) {
		if (!(event.getLevel() instanceof ServerLevel level))
			return;
		HutHeartBlockEntity be = heartFor(level, event.getPos());
		if (be == null)
			return;
		if (event.getPlayer().isCreative()) {
			// для перевірки: у креативі зі Shift — болотяна встає на бій
			if (event.getPlayer().isShiftKeyDown() && be.kind() == HutKind.BOSS && !be.perched) {
				event.setCanceled(true);
				HutEntity.wake(level, be.getBlockPos(), HutEntity.BOSS, event.getPlayer());
			}
			return;
		}
		event.setCanceled(true);
		Player p = event.getPlayer();
		if (be.perched) {
			p.displayClientMessage(Component.literal("§7Хата тримається міцно — вона ж тебе прийняла."), true);
			return;
		}
		if (be.kind() == HutKind.BOSS) {
			HutEntity.wake(level, be.getBlockPos(), HutEntity.BOSS, p);
			return;
		}
		if (HutEntity.isFriend(p)) {
			p.displayClientMessage(Component.literal("§7Хатинка невдоволено рипить... Не ламай, вона ж тебе пустила."), true);
			return;
		}
		// двері ламають — то лише наполегливий стукіт; хата терпить двічі
		if (level.getBlockState(event.getPos()).getBlock() instanceof net.minecraft.world.level.block.DoorBlock && HutLife.doorBash(level, be, p))
			return;
		HutLife.offendHut(level, be, p);
		HutEntity.wake(level, be.getBlockPos(), HutEntity.ANGRY, p);
	}

	@SubscribeEvent
	public static void onChat(ServerChatEvent event) {
		String text = event.getRawText().toLowerCase();
		if (!text.contains("хатк") || !text.contains("передом"))
			return;
		ServerPlayer player = event.getPlayer();
		player.getServer().execute(() -> spell(player));
	}

	private static void spell(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level))
			return;
		player.getPersistentData().putLong(FRIEND_TAG, level.getGameTime() + 24000);
		// хата, що вже ходить, — повертається до гравця
		HutEntity walking = level.getEntitiesOfClass(HutEntity.class, player.getBoundingBox().inflate(32), h -> h.isActiveState() && h.kind() != HutKind.BOSS).stream()
				.min((a, b) -> Double.compare(a.distanceToSqr(player), b.distanceToSqr(player))).orElse(null);
		if (walking != null) {
			walking.turnTo(player);
			return;
		}
		BlockPos best = null;
		for (HutHeartBlockEntity be : new ArrayList<>(HutHeartBlockEntity.LOADED)) {
			if (be.isRemoved() || be.getLevel() != level || be.perched || be.kind() == HutKind.BOSS || be.getBlockPos().distSqr(player.blockPosition()) > 32 * 32)
				continue;
			if (best == null || be.getBlockPos().distSqr(player.blockPosition()) < best.distSqr(player.blockPosition()))
				best = be.getBlockPos();
		}
		if (best == null) {
			if (level.getEntitiesOfClass(HutEntity.class, player.getBoundingBox().inflate(32), h -> h.kind() == HutKind.BOSS).size() > 0)
				player.displayClientMessage(Component.literal("§2Болотяна хата лише сміється з твого закляття..."), true);
			return;
		}
		if (HutEntity.inHut(level, best, player.blockPosition()))
			return;
		HutEntity hut = HutEntity.wake(level, best, HutEntity.TURN, player);
		if (hut != null)
			hut.turnTo(player);
	}
}
