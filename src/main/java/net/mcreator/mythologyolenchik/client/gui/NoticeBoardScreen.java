package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;

import net.mcreator.mythologyolenchik.settlement.VillageNet;
import net.mcreator.mythologyolenchik.settlement.SettlementData;
import net.mcreator.mythologyolenchik.quest.Quests;

/** Дошка оголошень: назва селища, народ, твоя репутація, добробут, будівництво, служба й оголошення з кнопками. */
public class NoticeBoardScreen extends Screen {
	private static final int W = 340;
	private int H = 221;
	private static final int BOARD = 0xFF6B4A2B, BOARD_DARK = 0xFF4A3220, PAPER = 0xFFEDE3C8, INK = 0xFF2B2117, FADED = 0xFF7A6A52;
	private final CompoundTag d;
	private final ListTag quests, news;
	private int left, top, selected, listOffset, detailOffset, newsOffset;
	private boolean showingNews;

	public NoticeBoardScreen(CompoundTag d) {
		super(Component.literal(d.getString("Name")));
		this.d = d;
		this.quests = d.getList("Quests", Tag.TAG_COMPOUND);
		this.news = d.getList("News", Tag.TAG_COMPOUND);
	}

	public static void open(CompoundTag d) {
		Screen cur = Minecraft.getInstance().screen;
		NoticeBoardScreen s = new NoticeBoardScreen(d);
		if (cur instanceof NoticeBoardScreen old) {
			s.selected = Math.min(old.selected, Math.max(0, s.quests.size() - 1));
			s.listOffset = old.listOffset;
			s.showingNews = old.showingNews && !s.news.isEmpty();
		}
		Minecraft.getInstance().setScreen(s);
	}

	private void send(int action, int arg) {
		Quests.CHANNEL.sendToServer(new VillageNet.ActionMessage(action, 0, d.getLong("Pos"), arg));
	}

	@Override
	protected void init() {
		H = Math.min(height - 8, 318);
		left = (width - W) / 2;
		top = (height - H) / 2;
		listOffset = Math.min(listOffset, Math.max(0, quests.size() - visibleRows()));
		int actions = top + H - 27;
		addRenderableWidget(Button.builder(Component.literal("Відійти"), b -> onClose()).bounds(left + W - 66, actions, 58, 18).build());
		if (!news.isEmpty()) {
			addRenderableWidget(Button.builder(Component.literal(showingNews ? "Справи" : "Новини"), b -> {
				showingNews = !showingNews;
				rebuildWidgets();
			}).bounds(left + 8, actions, 72, 18).build());
		}
		if (showingNews || selected >= quests.size())
			return;
		CompoundTag q = quests.getCompound(selected);
		int id = q.getInt("Id"), st = q.getInt("S");
		int bx = left + 104;
		if (st == 0)
			addRenderableWidget(Button.builder(Component.literal("Взятися"), b -> send(VillageNet.BOARD_TAKE, id)).bounds(bx, actions, 65, 18).build());
		if (st == 1)
			addRenderableWidget(Button.builder(Component.literal("Здати"), b -> send(VillageNet.BOARD_TURN_IN, id)).bounds(bx, actions, 65, 18).build());
		if (st == 1 || st == 3)
			addRenderableWidget(Button.builder(Component.literal("Відмовитись"), b -> send(VillageNet.BOARD_DROP, id)).bounds(bx + 69, actions, 81, 18).build());
	}

	private int contentTop() { return top + 107; }

	private int contentBottom() { return top + H - 34; }

	private int visibleRows() { return Math.max(1, (contentBottom() - contentTop()) / 14); }

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		int y0 = contentTop();
		int end = Math.min(quests.size(), listOffset + visibleRows());
		if (!showingNews && button == 0 && mx >= left + 8 && mx < left + 120 && my >= y0 && my < y0 + (end - listOffset) * 14) {
			selected = listOffset + (int) ((my - y0) / 14);
			detailOffset = 0;
			rebuildWidgets();
			return true;
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double amount) {
		if (mx < left + 8 || mx > left + W - 8 || my < contentTop() || my >= contentBottom())
			return super.mouseScrolled(mx, my, amount);
		int step = amount > 0 ? -1 : 1;
		int window = contentBottom() - contentTop();
		if (showingNews)
			newsOffset = scroll(newsOffset + step * 15, newsHeight() - window);
		else if (mx < left + 120)
			listOffset = scroll(listOffset + step, quests.size() - visibleRows());
		else
			detailOffset = scroll(detailOffset + step * 15, detailHeight() - window + 4);
		return true;
	}

	private static int scroll(int offset, int max) {
		return Math.max(0, Math.min(offset, max));
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float pt) {
		renderBackground(g);
		g.fill(left, top, left + W, top + H, BOARD_DARK);
		g.fill(left + 4, top + 4, left + W - 4, top + H - 4, BOARD);
		// шапка
		g.fill(left + 8, top + 8, left + W - 8, top + 95, PAPER);
		g.drawCenteredString(font, "§l" + d.getString("Name"), left + W / 2, top + 12, INK);
		g.drawCenteredString(font, "§o" + d.getString("Culture"), left + W / 2, top + 23, FADED);
		int rep = d.getInt("Rep");
		g.drawString(font, "Тебе тут знають як: " + SettlementData.repColor(rep) + SettlementData.repTitle(rep), left + 14, top + 36, INK, false);
		g.drawString(font, "Добробут: " + d.getInt("Prosperity") + "/100 · Жителів: " + d.getInt("People"), left + 14, top + 47, INK, false);
		g.drawString(font, font.plainSubstrByWidth("§8" + d.getString("Status"), W - 28), left + 14, top + 58, FADED, false);
		g.drawString(font, font.plainSubstrByWidth("§8" + d.getString("Service"), W - 28), left + 14, top + 69, FADED, false);
		g.drawString(font, font.plainSubstrByWidth("§6" + d.getString("Festival"), W - 28), left + 14, top + 80, FADED, false);
		if (showingNews) {
			renderNews(g);
		} else {
			renderQuests(g);
		}
		super.render(g, mouseX, mouseY, pt);
	}

	private void renderQuests(GuiGraphics g) {
		g.drawString(font, "Справи для охочих", left + 10, top + 97, 0xFFFFFFFF, false);
		int y = contentTop();
		if (quests.isEmpty())
			g.drawString(font, "Справ поки нема.", left + 10, y + 2, 0xFFDDDDDD, false);
		int end = Math.min(quests.size(), listOffset + visibleRows());
		for (int i = listOffset; i < end; i++, y += 14) {
			CompoundTag q = quests.getCompound(i);
			int st = q.getInt("S");
			g.fill(left + 8, y, left + 120, y + 12, i == selected ? 0xFFFFF4D0 : st == 2 ? 0xFFB8AC90 : PAPER);
			String mark = st == 1 || st == 3 ? "§2✎ " : st == 2 ? "§8✖ " : "§0• ";
			g.drawString(font, mark + font.plainSubstrByWidth(q.getString("T"), 96), left + 11, y + 2, INK, false);
		}
		if (quests.size() > visibleRows())
			g.drawString(font, (listOffset + 1) + "–" + end + " / " + quests.size(), left + 128, top + 97, 0xFFFFFFFF, false);
		if (selected >= quests.size())
			return;
		CompoundTag q = quests.getCompound(selected);
		int x = left + 128, w = W - 138;
		g.fill(x - 4, contentTop(), left + W - 8, contentBottom(), PAPER);
		g.enableScissor(x - 4, contentTop(), left + W - 8, contentBottom());
		int titleY = contentTop() + 4 - detailOffset;
		g.drawWordWrap(font, Component.literal("§l" + q.getString("T")), x, titleY, w, INK);
		int ty = titleY + font.wordWrapHeight("§l" + q.getString("T"), w) + 4;
		g.drawWordWrap(font, Component.literal(q.getString("X")), x, ty, w, INK);
		ty += font.wordWrapHeight(q.getString("X"), w) + 4;
		g.drawWordWrap(font, Component.literal(stateText(q)), x, ty, w, FADED);
		g.disableScissor();
	}

	private void renderNews(GuiGraphics g) {
		g.drawString(font, "Новини громади", left + 10, top + 97, 0xFFFFFFFF, false);
		g.fill(left + 8, contentTop(), left + W - 8, contentBottom(), PAPER);
		g.enableScissor(left + 8, contentTop(), left + W - 8, contentBottom());
		int y = contentTop() + 5 - newsOffset;
		for (int i = 0; i < news.size(); i++) {
			String line = newsLine(news.getCompound(i));
			g.drawWordWrap(font, Component.literal(line), left + 14, y, W - 28, INK);
			y += font.wordWrapHeight(line, W - 28) + 6;
		}
		g.disableScissor();
	}

	private static String newsLine(CompoundTag n) {
		return "§l" + n.getString("T") + "§r. " + n.getString("X");
	}

	private int newsHeight() {
		if (news.isEmpty())
			return 0;
		int h = 6;
		for (int i = 0; i < news.size(); i++)
			h += font.wordWrapHeight(newsLine(news.getCompound(i)), W - 28) + 6;
		return h;
	}

	/** Висота тексту обраного оголошення (назва, опис, нагорода). */
	private int detailHeight() {
		if (selected >= quests.size())
			return 0;
		CompoundTag q = quests.getCompound(selected);
		int w = W - 138;
		return font.wordWrapHeight("§l" + q.getString("T"), w) + 4 + font.wordWrapHeight(q.getString("X"), w) + 4 + font.wordWrapHeight(stateText(q), w) + 2;
	}

	private static String stateText(CompoundTag q) {
		int st = q.getInt("S");
		return st == 0 ? "Нагорода: " + net.mcreator.mythologyolenchik.settlement.Economy.format(q.getInt("R")) : st == 2 ? "§8Цю справу вже взяв хтось інший." : st == 3 ? "§2Заверши справу в розмові." : "§2Ти взявся за цю справу.";
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
