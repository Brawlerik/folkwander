package net.mcreator.mythologyolenchik.pottery;

import com.pockyl.diegesis.api.client.ScreenOverlay;
import java.util.Arrays;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class PatternBookScreen extends Screen {
    private final PatternPanel panel = new PatternPanel(null, null, this::onClose, () -> {}, false, false, PotteryForm.FREE);

    PatternBookScreen() { super(PotteryControls.text("book")); }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBackground(graphics);
        panel.render(graphics, mouseX, mouseY, partial);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        return panel.mouseClicked(x, y, button) || super.mouseClicked(x, y, button);
    }

    @Override public void onClose() { Minecraft.getInstance().setScreen(null); }
    @Override public boolean isPauseScreen() { return false; }

    static final class PatternPanel implements ScreenOverlay {
        private static final int W = 360, H = 204, ROW = 13, FIRST = 43;
        private static final int INK = 0xFF442D1C, SOFT = 0xFF775437;
        private static final int LINE = 0xFFC49D70, TEAL = 0xFF355C5E, PALE = 0xFFFFE8B9;
        private static final ResourceLocation PAGES = PotteryContent.id("textures/gui/pottery_pattern_book.png");

        private final IntConsumer select;
        private final float[] shape;
        private final Runnable dismiss, closed;
        private final boolean finishing, clayCost;
        private final PotteryForm[] forms;
        private int left, top, selected;
        private float scale = 1;

        PatternPanel(IntConsumer select, float[] shape, Runnable dismiss, Runnable closed, boolean finishing, boolean clayCost, int pattern) {
            this.select = select;
            this.shape = shape;
            this.dismiss = dismiss;
            this.closed = closed;
            this.finishing = finishing;
            this.clayCost = clayCost;
            if (shape != null) {
                PotteryForm[] ranked = PotteryForm.ranked(shape);
                int best = ranked[0].score(shape);
                forms = finishing ? Arrays.stream(ranked)
                        .filter(form -> form.score(shape) >= PotteryContent.freeMinimum() && best - form.score(shape) <= PotteryForm.TIE)
                        .toArray(PotteryForm[]::new) : ranked;
            } else {
                forms = PotteryForm.ALL;
                if (PotteryForm.valid(pattern)) selected = pattern;
            }
        }

        @Override
        public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
            var font = Minecraft.getInstance().font;
            scale = Math.min(1.25F, Math.min((g.guiWidth() - 10F) / W, (g.guiHeight() - 10F) / H));
            left = Math.round((g.guiWidth() - W * scale) * .5F);
            top = Math.round((g.guiHeight() - H * scale) * .5F);
            int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x70231813);
            g.pose().pushPose();
            g.pose().translate(left, top, 0);
            g.pose().scale(scale, scale, 1);
            g.blit(PAGES, 0, 0, 0, 0, W, H, W, H);
            header(g, font, PotteryControls.text(finishing ? "choice_short" : shape == null ? "book" : "scores"), 24, 163);
            header(g, font, PotteryControls.text("pattern_page"), 197, 330);
            boolean hoverClose = inside(mx, my, 329, 17, 344, 34);
            g.fill(331, 18, 344, 31, hoverClose ? 0xFF985342 : 0xFF6D4734);
            centered(g, font, Component.literal("×"), 337, 20, PALE);
            for (int i = 0; i < forms.length; i++) {
                var form = forms[i];
                int y = FIRST + i * ROW;
                boolean hover = inside(mx, my, 23, y, 164, y + ROW);
                if (hover || selected == i) {
                    g.fill(24, y, 163, y + ROW - 1, selected == i ? 0xFFD6B487 : 0xFFE2C497);
                    g.fill(24, y, 26, y + ROW - 1, TEAL);
                }
                g.drawString(font, Integer.toString(i + 1), 30, y + 2, SOFT, false);
                Component name = PotteryContent.name(form);
                int nameWidth = shape == null ? 119 : 91;
                var lines = font.split(name, nameWidth);
                if (!lines.isEmpty()) g.drawString(font, lines.get(0), 47, y + 2, INK, false);
                if (shape != null) {
                    String score = form.score(shape) + "%";
                    g.drawString(font, score, 158 - font.width(score), y + 2, TEAL, false);
                }
            }
            if (forms.length > 0) {
                renderPattern(g, font, forms[selected]);
                if (select != null) button(g, font, PotteryControls.text(finishing ? "finish" : "start"), 201, 154, 131, mx, my);
            }
            if (select != null && shape == null)
                button(g, font, PotteryControls.text("free"), 25, 174, 135, mx, my);
            if (clayCost && select != null)
                centered(g, font, PotteryControls.text("clay_cost"), 266, 174, SOFT);
            else if (forms.length > 0)
                centered(g, font, Component.literal((selected + 1) + " / " + forms.length), 266, 176, SOFT);
            g.pose().popPose();
        }

        private void renderPattern(GuiGraphics g, Font font, PotteryForm form) {
            centered(g, font, PotteryContent.name(form), 266, 46, INK);
            g.fill(198, 60, 335, 139, LINE);
            g.fill(199, 61, 334, 138, 0xFFE6CDA2);
            for (int i = 204; i < 334; i += 8) g.fill(i, 61, i + 1, 138, 0xFFDCC093);
            for (int i = 66; i < 138; i += 8) g.fill(199, i, 334, i + 1, 0xFFDCC093);
            g.fill(266, 61, 267, 138, LINE);

            var pose = g.pose();
            pose.pushPose();
            pose.translate(231, 97, 3);
            pose.scale(3.15F, 3.15F, 1);
            g.renderItem(PotteryContent.stack(form, false, 1), -8, -8);
            pose.popPose();

            float[] measurements = form.profile();
            int base = 129, center = 300;
            int height = Math.max(14, Math.round(measurements[0] * 2.35F));
            g.fill(271, base, 330, base + 1, LINE);
            for (int i = 0; i < height; i++) {
                float fraction = i / (float) (height - 1);
                int radius = Math.max(2, Math.round(PotteryForm.radius(measurements, fraction) * 1.9F));
                int y = base - i - 1;
                g.fill(center - radius, y, center + radius + 1, y + 1, 0xFFBC815D);
                g.fill(center - radius, y, center - radius + 1, y + 1, 0xFF764F3A);
                g.fill(center + radius, y, center + radius + 1, y + 1, 0xFF764F3A);
            }
            g.fill(center, base - height - 2, center + 1, base + 1, 0x6676543C);
        }

        private static void header(GuiGraphics g, Font font, Component label, int x, int right) {
            g.fill(x, 36, right, 37, LINE);
            g.fill(x, 34, x + 3, 38, TEAL);
            g.drawString(font, label, x + 1, 24, INK, false);
        }

        private static void centered(GuiGraphics g, Font font, Component label, int x, int y, int color) {
            g.drawString(font, label, x - font.width(label) / 2, y, color, false);
        }

        private static void button(GuiGraphics g, Font font, Component label, int x, int y, int w, int mx, int my) {
            boolean hover = inside(mx, my, x, y, x + w, y + 16);
            g.fill(x, y, x + w, y + 16, 0xFF284243);
            g.fill(x + 1, y + 1, x + w - 1, y + 15, hover ? 0xFF527776 : TEAL);
            g.fill(x + 3, y + 2, x + w - 3, y + 3, 0x668DB7A2);
            centered(g, font, label, x + w / 2, y + 4, PALE);
        }

        private static boolean inside(double x, double y, int x1, int y1, int x2, int y2) {
            return x >= x1 && x < x2 && y >= y1 && y < y2;
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (button != 0) return true;
            double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
            if (inside(x, y, 329, 17, 345, 34)) dismiss.run();
            else if (inside(x, y, 23, FIRST, 164, FIRST + ROW * forms.length)) selected = (int) (y - FIRST) / ROW;
            else if (select != null && forms.length > 0 && inside(x, y, 201, 154, 332, 170)) select.accept(forms[selected].ordinal());
            else if (select != null && shape == null && inside(x, y, 25, 174, 160, 190)) select.accept(PotteryForm.FREE);
            return true;
        }

        @Override public void onClosed() { closed.run(); }
    }
}
