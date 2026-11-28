package net.mcreator.mythologyolenchik.client.gui;

import org.lwjgl.glfw.GLFW;

import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.ChatFormatting;

import java.util.List;
import java.util.ArrayList;

/**
 * Основа всіх розмов-субтитрів. Нащадок у {@link #build()} каже, хто й що говорить ({@link #say}),
 * і які є відповіді ({@link #choice}). Текст ділиться на сторінки знаком «|»; сторінка, що починається з «@», — слова гравця.
 * Клік чи пробіл: спершу показати репліку цілком, тоді наступна сторінка. Відповіді з'являються, коли договорено останню сторінку.
 * Поки сервер не відповів — {@link #waiting()}: три крапки.
 */
public abstract class TalkScreen extends Screen implements Subtitles.Conversation {
	protected final int speakerId;
	private String name = "";
	private String[] pages = {""};
	private int page;
	private boolean waiting;
	private final List<Object[]> options = new ArrayList<>();
	/** Тіки від відкриття розмови й від початку поточної сторінки. */
	private int open, ticks;
	private int dots;
	private boolean firstLine = true;
	private boolean built;

	protected TalkScreen(int speakerId, String title) {
		super(Component.literal(title));
		this.speakerId = speakerId;
		if (Subtitles.continuing(speakerId))
			open = 20; // та сама розмова триває — без повторного насування смуг
	}

	@Override
	public int speakerId() {
		return speakerId;
	}

	/** Заповнює розмову: say(...) і choice(...). Викликається при відкритті й після {@link #rebuild()}. */
	protected abstract void build();

	protected final void say(String speaker, String text) {
		name = speaker;
		pages = text.split("\\|");
		for (int i = 0; i < pages.length; i++)
			pages[i] = ChatFormatting.stripFormatting(pages[i].trim());
		page = 0;
		waiting = false;
		awaiting = false;
		startPage();
	}

	/** Поки сервер не сказав, про що мова, — співрозмовник «думає». */
	protected final void waiting(String speaker) {
		name = speaker;
		waiting = true;
		Subtitles.silence();
	}

	/** Відповідь надіслано серверу: співрозмовник думає над нею (якщо сервер мовчить — розмова тихо закінчується). */
	protected final void awaitReply(String speaker) {
		options.clear();
		waiting(speaker);
		ticks = 0;
		awaiting = true;
		layout();
	}

	private boolean awaiting;

	protected final void choice(String label, Runnable action) {
		options.add(new Object[] {label, action});
	}

	/** Відповідь, що закриває розмову. */
	protected final void bye(String label) {
		choice(label, this::onClose);
	}

	/** Перебудувати розмову (нова гілка). */
	protected final void rebuild() {
		options.clear();
		build();
		layout();
	}

	private void startPage() {
		ticks = 0;
		boolean player = playerPage();
		dots = player ? 0 : firstLine ? (Subtitles.continuing(speakerId) ? 12 : 22) : 9; // завжди спершу три крапки
		firstLine = false;
		if (player)
			Subtitles.silence();
		else
			Subtitles.speak(speakerId, text(), dots);
	}

	private boolean playerPage() {
		return pages[page].startsWith("@");
	}

	private String text() {
		return playerPage() ? pages[page].substring(1) : pages[page];
	}

	private boolean revealed() {
		return !waiting && ticks >= dots && (ticks - dots) * Subtitles.CPS >= text().length();
	}

	private boolean lastPage() {
		return page >= pages.length - 1;
	}

	/** Чи вже видно відповіді. */
	protected final boolean answering() {
		return lastPage() && revealed();
	}

	/** Номер сторінки, що зараз на екрані (для малюнків до певної сторінки). */
	protected final int page() {
		return page;
	}

	@Override
	protected void init() {
		if (!built) {
			built = true;
			options.clear();
			build();
		}
		layout();
	}

	private void layout() {
		clearWidgets();
		if (!answering())
			return;
		int widest = 0;
		for (Object[] o : options)
			widest = Math.max(widest, font.width((String) o[0]) + font.width("▸ 9. "));
		int x = (width - widest) / 2, y = choicesTop();
		for (int i = 0; i < options.size(); i++) {
			Subtitles.Choice c = new Subtitles.Choice(i, (String) options.get(i)[0], (Runnable) options.get(i)[1]);
			c.setX(x);
			c.setY(y + i * 13);
			c.setWidth(widest);
			addRenderableWidget(c);
		}
	}

	private int choicesTop() {
		return height - Subtitles.BAR - 6 - options.size() * 13;
	}

	@Override
	public void tick() {
		open++;
		if (awaiting && ticks > 30) {
			onClose();
			return;
		}
		boolean was = answering();
		ticks++;
		if (answering() != was)
			layout();
	}

	private void advance() {
		if (waiting)
			return;
		if (!revealed()) {
			ticks = dots + (int) Math.ceil(text().length() / Subtitles.CPS) + 1;
			Subtitles.silence();
			layout();
			return;
		}
		if (!lastPage()) {
			page++;
			startPage();
			layout();
		}
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		if (super.mouseClicked(x, y, button))
			return true;
		if (!answering() || options.isEmpty()) {
			advance();
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(int key, int scan, int mods) {
		if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9 && answering()) {
			int i = key - GLFW.GLFW_KEY_1;
			if (i < options.size()) {
				((Runnable) options.get(i)[1]).run();
				return true;
			}
		}
		if ((key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_E) && !answering()) {
			advance();
			return true;
		}
		return super.keyPressed(key, scan, mods);
	}

	/** Додаткова картинка над субтитром (рецепт тощо): нащадок малює в межах [top, bottom). */
	protected void extra(GuiGraphics g, int mouseX, int mouseY, int bottom) {
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
		Subtitles.bars(g, width, height, open + pt);
		int bottom = answering() && !options.isEmpty() ? choicesTop() - 6 : height - Subtitles.BAR - 8;
		boolean player = !waiting && playerPage();
		Minecraft mc = Minecraft.getInstance();
		String who = player ? (mc.player == null ? "Ти" : mc.player.getName().getString()) : name;
		float t = ticks + pt;
		boolean dotting = waiting || t < dots;
		int top = Subtitles.line(g, font, width, bottom, who, waiting ? "" : text(), player, Math.max(0, (t - dots) * Subtitles.CPS), dotting, t);
		if (revealed() && !lastPage())
			g.drawCenteredString(font, "§8▾", width / 2, bottom - 9, 0xFFFFFFFF);
		extra(g, mouseX, mouseY, top - 6);
		super.render(g, mouseX, mouseY, pt);
	}

	@Override
	public void removed() {
		Subtitles.closed(speakerId);
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
