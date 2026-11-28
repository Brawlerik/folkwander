package net.mcreator.mythologyolenchik.client.gui;

import java.util.ArrayDeque;
import java.util.Deque;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.mcreator.mythologyolenchik.quest.QuestPresentation;

@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class QuestBanner {
	private static final Deque<QuestPresentation.Notice> QUEUE = new ArrayDeque<>();
	private static final int DURATION = 3100;
	private static QuestPresentation.Notice current;
	private static long shown, combatUntil;
	private static int lastHurtTick;

	private QuestBanner() {
	}

	@SubscribeEvent
	public static void register(RegisterGuiOverlaysEvent event) {
		event.registerAboveAll("quest_banner", (gui, graphics, partial, width, height) -> draw(graphics, width, height));
	}

	static void clear() {
		QUEUE.clear();
		current = null;
		combatUntil = 0;
	}

	public static void receive(QuestPresentation.Notice notice) {
		if (QUEUE.size() >= 12)
			QUEUE.removeFirst();
		QUEUE.addLast(notice);
	}

	private static void draw(GuiGraphics g, int width, int height) {
		Minecraft mc = Minecraft.getInstance();
		if (!QuestPresentation.NOTICES.get() || mc.player == null || mc.options.hideGui)
			return;
		long now = Util.getMillis();
		if (mc.player.hurtTime > 0 && mc.player.tickCount != lastHurtTick) {
			lastHurtTick = mc.player.tickCount;
			combatUntil = now + 2400;
		}
		if (mc.screen != null || mc.player.fallDistance > 2.0F || now < combatUntil) {
			if (current != null) {
				QUEUE.addFirst(current);
				current = null;
			}
			return;
		}
		if (current != null && now - shown >= DURATION)
			current = null;
		if (current == null) {
			current = QUEUE.pollFirst();
			if (current == null)
				return;
			shown = now;
			float volume = QuestPresentation.VOLUME.get().floatValue();
			if (volume > 0)
				mc.getSoundManager().play(SimpleSoundInstance.forUI(current.kind() == QuestPresentation.FINISH || current.kind() == QuestPresentation.LEVEL
						? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.UI_TOAST_IN, 1.05F, volume));
		}
		var font = mc.font;
		// Не аркуш паперу, а темна смуга з позолотою посередині екрана, трохи вище прицілу; проявляється й тане.
		long age = now - shown;
		float alpha = QuestPresentation.ANIMATION.get() ? Math.max(0, Math.min(1, Math.min(age / 260f, (DURATION - age) / 420f))) : 1;
		if (alpha <= 0.02F)
			return;
		int accent = switch (current.kind()) {
			case QuestPresentation.START -> 0xE2B85A;
			case QuestPresentation.CLUE -> 0x9CC4D8;
			case QuestPresentation.FINISH -> 0xA8D483;
			case QuestPresentation.LEVEL -> 0xF0C060;
			default -> 0xD9A46A;
		};
		String heading = switch (current.kind()) {
			case QuestPresentation.START -> "НОВЕ ЗАВДАННЯ";
			case QuestPresentation.CLUE -> "НОВА ЗАЧІПКА";
			case QuestPresentation.FINISH -> "СПРАВУ ЗАВЕРШЕНО";
			case QuestPresentation.LEVEL -> "НОВИЙ РІВЕНЬ МАНДРІВНИКА";
			default -> "ДОРУЧЕННЯ";
		};
		float big = 1.5F;
		String title = font.plainSubstrByWidth(current.title(), (int) ((width - 40) / big));
		String detail = font.plainSubstrByWidth(current.detail(), width - 40);
		int textW = Math.max(Math.max((int) (font.width(title) * big), font.width(detail)), font.width(heading)) + 60;
		int half = Math.min(width / 2 - 4, Math.max(130, textW / 2));
		int cx = width / 2, top = height / 2 - 84 + Math.round(6 * (1 - alpha)), h = 58;
		int a = (int) (alpha * 255) << 24;
		// тло: густо посередині, прозоре до країв
		for (int k = 0; k < 6; k++) {
			int edge = half - k * half / 7, shade = (int) (alpha * (40 + k * 26)) << 24;
			g.fill(cx - edge, top, cx + edge, top + h, shade | 0x140E09);
		}
		// позолочені лінії згори й знизу, що тануть до країв
		for (int k = 0; k < 8; k++) {
			int edge = half - k * half / 9, line = (int) (alpha * (30 + k * 28)) << 24;
			g.fill(cx - edge, top, cx + edge, top + 1, line | accent);
			g.fill(cx - edge, top + h - 1, cx + edge, top + h, line | accent);
		}
		// ромбики-орнамент над заголовком
		for (int side = -1; side <= 1; side += 2) {
			int ox = cx + side * (font.width(heading) / 2 + 12);
			g.fill(ox - 1, top + 9, ox + 2, top + 12, a | accent);
			g.fill(ox, top + 8, ox + 1, top + 13, a | accent);
			g.fill(ox + side * 5, top + 10, ox + side * 5 + (side > 0 ? 18 : -18), top + 11, (int) (alpha * 140) << 24 | accent);
		}
		g.drawString(font, heading, cx - font.width(heading) / 2, top + 6, a | accent, false);
		g.pose().pushPose();
		g.pose().translate(cx - font.width(title) * big / 2, top + 20, 0);
		g.pose().scale(big, big, 1);
		g.drawString(font, title, 0, 0, a | 0xF6E9CC, true);
		g.pose().popPose();
		g.drawString(font, detail, cx - font.width(detail) / 2, top + 42, a | 0xC9BBA2, false);
	}
}
