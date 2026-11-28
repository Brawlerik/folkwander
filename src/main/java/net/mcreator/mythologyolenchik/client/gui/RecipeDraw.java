package net.mcreator.mythologyolenchik.client.gui;

import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;

import javax.annotation.Nullable;

/**
 * Малює рецепти у ванільному стилі: клітинки 18×18, сітка верстата 3×3, стрілки, плюси.
 * Наведи мишку на предмет — з'явиться його назва (викликати renderHoverTooltip наприкінці render).
 */
public class RecipeDraw {
	/** Кольори клітинки: тінь, світло, заливка. */
	public record Style(int shadow, int light, int fill, int ink) {
	}

	/** Ванільні сірі клітинки. */
	public static final Style VANILLA = new Style(0xFF373737, 0xFFFFFFFF, 0xFF8B8B8B, 0xFF3F3F3F);
	/** Клітинки, "намальовані чорнилом" на пергаменті. */
	public static final Style PARCHMENT = new Style(0xFF5A4126, 0xFFF3E6C4, 0xFFC9B48A, 0xFF4A3420);

	private final GuiGraphics g;
	private final Font font;
	private final Style style;
	private final int mouseX, mouseY;
	@Nullable
	private ItemStack hovered;

	public RecipeDraw(GuiGraphics g, Font font, Style style, int mouseX, int mouseY) {
		this.g = g;
		this.font = font;
		this.style = style;
		this.mouseX = mouseX;
		this.mouseY = mouseY;
	}

	/** Клітинка 18×18 з предметом (stack може бути порожнім). */
	public void slot(int x, int y, ItemStack stack) {
		g.fill(x, y, x + 18, y + 18, style.shadow);
		g.fill(x + 1, y + 1, x + 18, y + 18, style.light);
		g.fill(x + 1, y + 1, x + 17, y + 17, style.fill);
		item(x + 1, y + 1, stack);
	}

	/** Предмет 16×16 без рамки. */
	public void item(int x, int y, ItemStack stack) {
		if (stack.isEmpty())
			return;
		g.renderItem(stack, x, y);
		g.renderItemDecorations(font, stack, x, y);
		if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16)
			hovered = stack;
	}

	/** Сітка верстата 3×3 (54×54). items — 9 предметів рядками, порожні — ItemStack.EMPTY. */
	public void grid(int x, int y, ItemStack... items) {
		for (int i = 0; i < 9; i++)
			slot(x + (i % 3) * 18, y + (i / 3) * 18, i < items.length ? items[i] : ItemStack.EMPTY);
	}

	/** Стрілка праворуч, 22×15 (як у верстаті). */
	public void arrow(int x, int y) {
		g.fill(x, y + 5, x + 14, y + 10, style.ink);
		for (int i = 0; i < 8; i++)
			g.fill(x + 14 + i, y + i, x + 15 + i, y + 15 - i, style.ink);
	}

	/** Маленька стрілка вниз, 9×10. */
	public void arrowDown(int x, int y) {
		g.fill(x + 3, y, x + 6, y + 5, style.ink);
		for (int i = 0; i < 5; i++)
			g.fill(x + i, y + 5 + i, x + 9 - i, y + 6 + i, style.ink);
	}

	/** Плюс, 9×9. */
	public void plus(int x, int y) {
		g.fill(x + 3, y, x + 6, y + 9, style.ink);
		g.fill(x, y + 3, x + 9, y + 6, style.ink);
	}

	public void text(String text, int x, int y) {
		g.drawString(font, Component.literal(text), x, y, style.ink, false);
	}

	public void centered(String text, int cx, int y) {
		g.drawString(font, Component.literal(text), cx - font.width(text) / 2, y, style.ink, false);
	}

	public void wrapped(String text, int x, int y, int width) {
		g.drawWordWrap(font, Component.literal(text), x, y, width, style.ink);
	}

	/** Назва предмета під мишкою — викликати останнім. */
	public void renderHoverTooltip() {
		if (hovered != null)
			g.renderTooltip(font, hovered, mouseX, mouseY);
	}
}
