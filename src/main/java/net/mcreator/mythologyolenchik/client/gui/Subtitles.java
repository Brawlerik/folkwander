package net.mcreator.mythologyolenchik.client.gui;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.api.distmarker.Dist;

import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.util.Mth;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.talk.Talk;
import net.mcreator.mythologyolenchik.quest.Quests;

import java.util.List;

/**
 * Однаковий для всіх вигляд розмови: жодних вікон — лише субтитри внизу екрана, як у кіно.
 * Спершу співрозмовник «думає» (три крапки), тоді його слова з'являються літера за літерою, а рот рухається в такт.
 * Відповіді гравця — рядки під субтитрами (мишею або клавішами 1–9). Інтерфейс гри (хотбар, приціл) на час розмови ховається,
 * зверху й знизу насуваються тонкі темні смуги, а погляд гравця м'яко повертається до того, хто говорить.
 */
@Mod.EventBusSubscriber(modid = "mythology_olenchik", value = Dist.CLIENT)
public final class Subtitles {
	private Subtitles() {
	}

	/** Позначка екранів-розмов. */
	public interface Conversation {
		int speakerId();
	}

	/** Скільки літер на тік з'являється (≈ 30 літер на секунду). */
	public static final float CPS = 1.5F;
	static final int BAR = 16;

	static int clock;
	/** Хто зараз говорить, яку репліку й з якого тіку (для рота). */
	static int speaker = -1;
	static String mouthText = "";
	static int mouthStart;
	/** Коли востаннє закрили розмову і з ким — щоб наступна відповідь того ж співрозмовника не «думала» знову довго. */
	static int lastSpeaker = -1, lastClosed = -1000;

	private static final Talk.MouthHook HOOK = Subtitles::mouth;

	static boolean active() {
		return Minecraft.getInstance().screen instanceof Conversation;
	}

	/** Чи це продовження щойно закінченої розмови з тим самим співрозмовником. */
	static boolean continuing(int id) {
		return id >= 0 && id == lastSpeaker && clock - lastClosed < 40;
	}

	static void closed(int id) {
		lastSpeaker = id;
		lastClosed = clock;
		// відпускаємо співрозмовника не одразу: сервер може саме відповідати новою реплікою (тоді розмова триває)
		if (id >= 0)
			pendingEnd = id;
	}

	static int pendingEnd = -1;

	/** Почалася репліка співрозмовника: рот рухатиметься, поки текст з'являється. */
	static void speak(int id, String text, int delay) {
		speaker = id;
		mouthText = text;
		mouthStart = clock + delay;
	}

	static void silence() {
		mouthText = "";
	}

	static float mouth(Entity e, float pt) {
		if (e == null || e.getId() != speaker || !active() || mouthText.isEmpty())
			return -1;
		float i = (clock + pt - mouthStart) * CPS;
		if (i < 0)
			return 0; // думає: рот стулений
		if (i >= mouthText.length())
			return -1;
		int k = (int) i;
		float a = sound(mouthText.charAt(k)), b = k + 1 < mouthText.length() ? sound(mouthText.charAt(k + 1)) : 0;
		return a + (b - a) * (i - k);
	}

	private static float sound(char ch) {
		ch = Character.toLowerCase(ch);
		if ("аеєиіїоуюяaeiouy".indexOf(ch) >= 0)
			return "оуюou".indexOf(ch) >= 0 ? 0.7F : 1F;
		if ("мбпвфmbpvf".indexOf(ch) >= 0)
			return 0.05F;
		return Character.isLetter(ch) ? 0.3F : 0;
	}

	// ------------------------------------------------------------------ події

	@SubscribeEvent
	public static void tick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END)
			return;
		clock++;
		Talk.clientMouth = HOOK;
		Minecraft mc = Minecraft.getInstance();
		if (pendingEnd >= 0) {
			if (mc.screen instanceof Conversation c && c.speakerId() == pendingEnd)
				pendingEnd = -1;
			else if (clock - lastClosed > 12) {
				if (mc.getConnection() != null)
					Quests.CHANNEL.sendToServer(new Talk.End(pendingEnd));
				if (speaker == pendingEnd)
					speaker = -1;
				pendingEnd = -1;
			}
		}
		if (!(mc.screen instanceof Conversation c) || mc.player == null || mc.level == null)
			return;
		Entity e = mc.level.getEntity(c.speakerId());
		if (e == null)
			return;
		// погляд м'яко повертається до обличчя співрозмовника
		Vec3 d = e.getEyePosition().subtract(mc.player.getEyePosition());
		double flat = Math.sqrt(d.x * d.x + d.z * d.z);
		if (flat < 0.3)
			return;
		float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90, pitch = (float) -(Mth.atan2(d.y, flat) * Mth.RAD_TO_DEG);
		float dy = Mth.wrapDegrees(yaw - mc.player.getYRot()), dp = pitch - mc.player.getXRot();
		mc.player.setYRot(mc.player.getYRot() + Mth.clamp(dy * 0.18F, -7, 7));
		mc.player.setXRot(Mth.clamp(mc.player.getXRot() + Mth.clamp(dp * 0.18F, -5, 5), -90, 90));
		mc.player.setYHeadRot(mc.player.getYRot());
	}

	/** Хотбар, приціл, серця — геть, поки йде розмова. */
	@SubscribeEvent(priority = EventPriority.HIGH)
	public static void hud(RenderGuiOverlayEvent.Pre event) {
		if (active())
			event.setCanceled(true);
	}

	// ------------------------------------------------------------------ малювання

	/** Темні смуги зверху й знизу, що насуваються за перші тіки розмови. */
	static void bars(GuiGraphics g, int w, int h, float t) {
		float k = Mth.clamp(t / 7F, 0, 1);
		k = k * k * (3 - 2 * k);
		int b = (int) (BAR * k);
		if (b <= 0)
			return;
		g.fill(0, 0, w, b, 0xE0000000);
		g.fill(0, h - b, w, h, 0xE0000000);
	}

	/**
	 * Субтитр: ім'я й репліка по центру внизу. shown — скільки літер уже видно (решта ще не сказана);
	 * dots — замість тексту три крапки, що «думають». bottom — нижній край субтитра. Повертає верхній край.
	 */
	static int line(GuiGraphics g, Font font, int w, int bottom, String name, String text, boolean player, float shown, boolean dots, float t) {
		text = net.minecraft.ChatFormatting.stripFormatting(text);
		int cut = name.indexOf(" · "); // співрозмовник — лише на ім'я, без довідки про нього
		if (cut < 0)
			cut = name.indexOf(" §7· ");
		if (cut > 0)
			name = name.substring(0, cut);
		int maxW = Math.min(400, w - 48);
		List<FormattedCharSequence> lines = font.split(Component.literal(text), maxW);
		int widest = 0;
		for (FormattedCharSequence l : lines)
			widest = Math.max(widest, font.width(l));
		widest = Math.max(widest, font.width(name));
		int n = dots ? 1 : lines.size();
		int boxW = (dots ? Math.max(40, font.width(name)) : widest) + 20, boxH = n * 10 + 18;
		int x0 = (w - boxW) / 2, y0 = bottom - boxH;
		g.fill(x0, y0, x0 + boxW, bottom, 0x9A000000);
		g.fill(x0 + 1, y0, x0 + boxW - 1, y0 + 1, 0x22FFFFFF);
		g.drawCenteredString(font, (player ? "§a" : "§6") + name, w / 2, y0 + 4, 0xFFFFFFFF);
		int y = y0 + 15;
		if (dots) {
			int k = 1 + (int) (t / 5) % 3;
			g.drawCenteredString(font, ".".repeat(k) + " ".repeat(3 - k), w / 2, y, 0xFFE8E0D0);
			return y0;
		}
		// розкладка рядків стала з першої літери — слова не перескакують між рядками, поки з'являються
		int left = (int) shown;
		String plain = text;
		int offset = 0;
		for (FormattedCharSequence l : lines) {
			StringBuilder sb = new StringBuilder();
			l.accept((i, style, cp) -> {
				sb.appendCodePoint(cp);
				return true;
			});
			String s = sb.toString();
			int len = s.length();
			int vis = Mth.clamp(left - offset, 0, len);
			int lx = (w - font.width(s)) / 2;
			if (vis > 0)
				g.drawString(font, s.substring(0, vis), lx, y, player ? 0xFFCFEFC0 : 0xFFF2ECDF, true);
			offset += len;
			// пробіл, на якому рядок розірвано
			if (offset < plain.length() && plain.charAt(offset) == ' ')
				offset++;
			y += 10;
		}
		return y0;
	}

	/** Рядок-відповідь гравця під субтитром. */
	public static final class Choice extends AbstractWidget {
		final int index;
		final Runnable action;

		Choice(int index, String label, Runnable action) {
			super(0, 0, 0, 12, Component.literal(label));
			this.index = index;
			this.action = action;
		}

		@Override
		public void onClick(double x, double y) {
			action.run();
		}

		@Override
		protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
			Font font = Minecraft.getInstance().font;
			boolean hot = isHoveredOrFocused();
			// суцільна темна підкладка під усіма відповідями (рядки стоять щільно, по 13) — щоб читалось на будь-якому тлі
			g.fill(getX() - 10, getY() - 2, getX() + width + 10, getY() + height + 1, 0xB4000000);
			if (hot)
				g.fill(getX() - 10, getY() - 2, getX() + width + 10, getY() + height + 1, 0x30FFE080);
			String num = (index < 9 ? (index + 1) + "." : "•") + " ";
			g.drawString(font, (hot ? "§e▸ " : "§6  ") + num, getX(), getY() + 1, 0xFFFFFFFF, true);
			g.drawString(font, getMessage().getString(), getX() + font.width("▸ 9. "), getY() + 1, hot ? 0xFFFFF4A0 : 0xFFE6E0D2, true);
		}

		@Override
		protected void updateWidgetNarration(NarrationElementOutput out) {
			out.add(NarratedElementType.TITLE, getMessage());
		}
	}
}
