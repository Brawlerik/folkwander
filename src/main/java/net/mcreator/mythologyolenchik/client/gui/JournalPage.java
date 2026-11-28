package net.mcreator.mythologyolenchik.client.gui;

import net.mcreator.mythologyolenchik.client.gui.JournalIndex.Row;
import net.mcreator.mythologyolenchik.client.gui.JournalIndex.Side;
import net.mcreator.mythologyolenchik.client.gui.JournalScreen.Chapter;
import net.mcreator.mythologyolenchik.quest.ClientQuests;
import net.mcreator.mythologyolenchik.quest.FieldGuide;
import net.mcreator.mythologyolenchik.quest.Quest;
import net.mcreator.mythologyolenchik.quest.Quests;
import net.mcreator.mythologyolenchik.settlement.SettlementData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class JournalPage {
    static final int X = 168, END = 347;
    static final int INK = 0xFF352318, MUTED = 0xFF775E47, RULE = 0xFFD1AE7E, PALE = 0xFFFAE6BA;
    private static final int TOP = 43, BOTTOM = 198, WIDTH = END - X;
    private static final int BROWN = 0xFF6D5037, GREEN = 0xFF465D38;

    private final Font font;
    private final int left, top;
    private final float scale;
    private final JournalPortrait portraits = new JournalPortrait();
    private int maxScroll, pose, poseY = -1, color;

    JournalPage(Font font, int left, int top, float scale) {
        this.font = font;
        this.left = left;
        this.top = top;
        this.scale = scale;
    }

    private record Button(int x0, int y0, int x1, int y1, String action) {}
    private final java.util.List<Button> buttons = new java.util.ArrayList<>();
    private String action;

    int maxScroll() { return maxScroll; }

    String takeAction() {
        String a = action;
        action = null;
        return a;
    }

    void resetPose() {
        pose = 0;
        poseY = -1;
        maxScroll = 0;
    }

    boolean click(double x, double y) {
        for (Button b : buttons)
            if (JournalScreen.hit(x, y, b.x0(), b.y0(), b.x1(), b.y1())) {
                action = b.action();
                net.minecraft.client.Minecraft.getInstance().getSoundManager().play(
                        net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        if (poseY < 0 || !JournalScreen.hit(x, y, X, Math.max(TOP, poseY), END, Math.min(BOTTOM, poseY + 13)))
            return false;
        pose = Math.min(2, (int) ((x - X) * 3 / WIDTH));
        return true;
    }

    RecipeDraw render(GuiGraphics g, Row row, Chapter chapter, int scroll, CompoundTag discoveries, int mx, int my) {
        poseY = -1;
        buttons.clear();
        color = chapter.color;
        if (row == null) {
            maxScroll = 0;
            g.fill(X, TOP + 13, END, TOP + 15, RULE);
            g.drawWordWrap(font, Component.literal(chapter.empty), X, TOP + 24, WIDTH, MUTED);
            return null;
        }

        int y = TOP - scroll;
        RecipeDraw recipe = null;
        scissor(g, X - 2, TOP, END + 1, BOTTOM);
        try {
            y = paragraph(g, "§l" + row.title(), X, y, WIDTH, INK) + 3;
            if (row.value() instanceof Quest quest) {
                CompoundTag state = ClientQuests.data.getCompound(quest.id);
                boolean done = state.getInt("S") == Quests.DONE;
                int progress = done ? quest.steps.length : Mth.clamp(state.getInt("P"), 0, quest.steps.length);
                y = paragraph(g, quest.giverText().getString(), X, y, WIDTH, MUTED);
                y = badge(g, y, done ? "ВИКОНАНО" : "У РОБОТІ", done ? GREEN : color);
                y = progress(g, y, progress, quest.steps.length);
                for (int i = 0; i < quest.steps.length && i <= progress; i++) {
                    String step = quest.stepText(i).getString();
                    if (i == 0 && state.contains("H") && (quest == Quest.MILL || quest == Quest.FAIR_OMEN || quest == Quest.ZNAKHARKA)) {
                        BlockPos p = BlockPos.of(state.getLong("H"));
                        step += (quest == Quest.MILL ? " Млин · " : quest == Quest.ZNAKHARKA ? " Хата знахарки · " : " Місце видіння · ") + coords(p) + ".";
                    }
                    y = step(g, y, step, i < progress, i + 1);
                }
                QuestRecipes.Kind kind = done ? null : QuestRecipes.forStep(quest, progress);
                if (kind != null) {
                    boolean hover = JournalScreen.hit(mx, my, X, TOP, END, BOTTOM);
                    if (y < BOTTOM && y + QuestRecipes.HEIGHT >= TOP) {
                        recipe = new RecipeDraw(g, font, RecipeDraw.PARCHMENT, hover ? mx : -1, hover ? my : -1);
                        QuestRecipes.draw(recipe, kind, X + (WIDTH - QuestRecipes.WIDTH) / 2, y);
                    }
                    y += QuestRecipes.HEIGHT;
                }
            } else if (row.value() instanceof Side side) {
                y = paragraph(g, side.source(), X, y, WIDTH, MUTED);
                y = badge(g, y, side.done() ? "ВИКОНАНО" : side.ready() ? "МОЖНА ЗДАТИ" : "У РОБОТІ",
                        side.ready() || side.done() ? GREEN : color);
                for (int i = 0; i < side.steps().size(); i++)
                    y = step(g, y, side.steps().get(i), side.done() || i + 1 < side.steps().size(), i + 1);
                if (side.ready()) y = block(g, y, "Заверши справу у вказаного замовника.", GREEN);
            } else if (row.value() instanceof JournalIndex.Chronicle entry) {
                y = paragraph(g, entry.source(), X, y, WIDTH, MUTED);
                y = badge(g, y, "ЗАВЕРШЕНО", GREEN);
                y = block(g, y, entry.result(), INK);
                if (!entry.reward().isEmpty()) {
                    y = divider(g, y, "Нагорода");
                    y = block(g, y, entry.reward(), GREEN);
                }
            } else if (row.value() instanceof JournalIndex.Path) {
                y = path(g, y, mx, my);
            } else if (row.value() instanceof net.mcreator.mythologyolenchik.quest.Adventurer.Spell spell) {
                y = spell(g, spell, y, mx, my);
            } else if (row.value() instanceof CompoundTag village) {
                y = village(g, village, y);
            } else if (row.value() instanceof FieldGuide.Entry creature) {
                y = paragraph(g, creature.family() + " · " + creature.range(), X, y, WIDTH, MUTED) + 4;
                y = portrait(g, creature, y, mx, my);
                y = block(g, y, creature.note(), INK);
                y = firstMeeting(g, discoveries, creature.id(), y);
            } else if (row.value() instanceof FieldGuide.People people) {
                y = paragraph(g, people.land(), X, y, WIDTH, MUTED) + 4;
                y = portrait(g, people, y, mx, my);
                y = divider(g, y, "Житло й святині");
                y = block(g, y, people.building(), INK);
                y = block(g, y, people.note(), INK);
                y = firstMeeting(g, discoveries, people.id(), y);
            }
        } finally {
            g.disableScissor();
        }
        maxScroll = Math.max(0, y + scroll - BOTTOM);
        scrollMark(g, END + 3, TOP, BOTTOM, Math.min(scroll, maxScroll), maxScroll, color);
        return recipe;
    }

    // ------------------------------------------------------------------ розвиток персонажа

    private int path(GuiGraphics g, int y, int mx, int my) {
        CompoundTag d = net.mcreator.mythologyolenchik.quest.Adventurer.client();
        long xp = d.getLong("Xp");
        int level = net.mcreator.mythologyolenchik.quest.Adventurer.levelFor(xp), max = net.mcreator.mythologyolenchik.quest.Adventurer.MAX;
        y = divider(g, y, "Рівень мандрівника");
        if (y >= TOP && y + 18 < BOTTOM) {
            g.pose().pushPose();
            g.pose().translate(X, y, 0);
            g.pose().scale(2, 2, 1);
            g.drawString(font, level + " / " + max, 0, 0, INK, false);
            g.pose().popPose();
        }
        String stage = level >= max ? "Знаний на всіх шляхах" : level >= 20 ? "Бувалий мандрівник" : level >= 10 ? "Досвідчений мандрівник"
                : level >= 5 ? "Мандрівник" : "Початківець";
        text(g, stage, X + 70, y + 5, MUTED);
        y += 22;
        if (level < max) {
            long from = net.mcreator.mythologyolenchik.quest.Adventurer.threshold(level), to = net.mcreator.mythologyolenchik.quest.Adventurer.threshold(level + 1);
            y = block(g, y, "Досвід: " + group(xp) + " / " + group(to) + " XP", INK);
            y = progress(g, y, (int) (xp - from), (int) (to - from));
            y = block(g, y, "Залишилось " + group(to - xp) + " XP", MUTED);
        } else {
            y = block(g, y, "Максимальний рівень · " + group(xp) + " XP", GREEN);
        }

        y = divider(g, y, "Очки розвитку");
        y = block(g, y, "Вільні очки замовлянь: " + d.getInt("Pts"), INK);
        y = button(g, y, "До замовлянь", "spells", true, mx, my);

        y = divider(g, y, "Магічний поступ");
        StringBuilder line = new StringBuilder();
        for (var spell : net.mcreator.mythologyolenchik.quest.Adventurer.Spell.values()) {
            if (line.length() > 0) line.append("  ·  ");
            line.append(spell.title).append(' ').append(net.mcreator.mythologyolenchik.quest.Adventurer.roman(net.mcreator.mythologyolenchik.quest.Adventurer.tier(d, spell)));
        }
        y = block(g, y, line.toString(), INK);

        y = divider(g, y, "Нагорода рівня");
        y = block(g, y, "Кожен новий рівень: ✦ 1 очко + 1 сувій рецепта.", INK);
        String last = d.getString("Last");
        if (!last.isEmpty()) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            String name = last;
            if (mc.level != null) {
                var recipe = mc.level.getRecipeManager().byKey(new net.minecraft.resources.ResourceLocation(FieldGuide.MOD, last));
                if (recipe.isPresent()) name = recipe.get().getResultItem(mc.level.registryAccess()).getHoverName().getString();
            }
            if (y >= TOP && y + 16 < BOTTOM)
                g.renderItem(net.mcreator.mythologyolenchik.quest.Adventurer.scroll(last), X, y);
            paragraph(g, "Останній сувій: " + name, X + 20, y + 4, WIDTH - 20, INK);
            y += 20;
        }
        int pending = d.getList("Pending", Tag.TAG_STRING).size();
        if (pending > 0)
            y = block(g, y, "Сувої очікують отримання: " + pending + " (звільни місце в торбі)", BROWN);

        y = divider(g, y, "Останнє в хроніці");
        ListTag log = net.mcreator.mythologyolenchik.settlement.VillageNet.ClientVillages.data.getList("Chronicle", Tag.TAG_COMPOUND);
        if (log.isEmpty()) {
            y = block(g, y, "Поки немає завершених історій.", MUTED);
        } else {
            CompoundTag entry = log.getCompound(log.size() - 1);
            y = block(g, y, "§l" + entry.getString("Title"), INK);
            y = block(g, y, entry.getString("Result"), MUTED);
            y = button(g, y, "Переглянути хроніку", "chronicle", true, mx, my);
        }
        return y;
    }

    private int spell(GuiGraphics g, net.mcreator.mythologyolenchik.quest.Adventurer.Spell spell, int y, int mx, int my) {
        CompoundTag d = net.mcreator.mythologyolenchik.quest.Adventurer.client();
        int tier = net.mcreator.mythologyolenchik.quest.Adventurer.tier(d, spell);
        int level = net.mcreator.mythologyolenchik.quest.Adventurer.levelFor(d.getLong("Xp"));
        y = paragraph(g, "Вільні очки: " + d.getInt("Pts") + "  ·  рівень " + level, X, y, WIDTH, MUTED) + 2;
        y = badge(g, y, tier == 0 ? "ЩЕ НЕ ВИВЧЕНО" : "СТУПІНЬ " + net.mcreator.mythologyolenchik.quest.Adventurer.roman(tier), tier == 0 ? BROWN : GREEN);
        String blocked = net.mcreator.mythologyolenchik.quest.Adventurer.blocked(d, spell);
        for (int i = 1; i <= 4; i++) {
            int cost = net.mcreator.mythologyolenchik.quest.Adventurer.TIER_COST[i], need = net.mcreator.mythologyolenchik.quest.Adventurer.TIER_LEVEL[i];
            String state = i <= tier ? "Освоєно"
                    : i == 1 ? "Основу показує наставник у світі; очки за неї не беруть."
                    : i == tier + 1 ? (blocked == null ? "Можна поліпшити — " + cost + " очки" : blocked)
                    : "Рівень " + need + " · " + cost + " очки";
            y = step(g, y, net.mcreator.mythologyolenchik.quest.Adventurer.roman(i) + " · " + spell.tiers[i - 1] + " — " + state, i <= tier, i);
        }
        if (tier > 0 && tier < 4)
            y = button(g, y, "Вдосконалити", "upgrade:" + spell.ordinal(), blocked == null, mx, my);
        if (tier == 0)
            y = block(g, y, "Очки не згорають: вони чекають, доки ти не вивчиш основу.", MUTED);
        return y;
    }

    private int button(GuiGraphics g, int y, String label, String action, boolean enabled, int mx, int my) {
        int x1 = X + font.width(label) + 12;
        boolean visible = y >= TOP && y + 14 <= BOTTOM;
        boolean hover = enabled && visible && JournalScreen.hit(mx, my, X, y, x1, y + 14);
        if (visible) {
            g.fill(X, y, x1, y + 14, !enabled ? 0xFFE7C79C : hover ? color : BROWN);
            text(g, label, X + 6, y + 3, enabled ? PALE : MUTED);
            if (enabled) buttons.add(new Button(X, y, x1, y + 14, action));
        }
        return y + 19;
    }

    private static String group(long value) {
        String s = Long.toString(value);
        return s.length() > 3 ? s.substring(0, s.length() - 3) + " " + s.substring(s.length() - 3) : s;
    }


    private int village(GuiGraphics g, CompoundTag v, int y) {
        y = paragraph(g, v.getString("Culture"), X, y, WIDTH, MUTED);
        y = block(g, y, "X " + v.getInt("X") + "  ·  Z " + v.getInt("Z") + "  ·  " + v.getInt("Dist") + " бл.", BROWN);
        int rep = v.getInt("Rep");
        y = divider(g, y, "Ставлення громади");
        y = block(g, y, SettlementData.repColor(rep) + SettlementData.repTitle(rep), INK);
        ListTag reasons = v.getList("TrustReasons", Tag.TAG_STRING);
        for (int i = reasons.size() - 1; i >= 0; i--)
            y = block(g, y, reasons.getString(i), MUTED);
        y = divider(g, y, "Добробут");
        y = block(g, y, v.getString("Status"), INK);
        y = divider(g, y, "Місцеве життя");
        y = block(g, y, v.getString("Service"), INK);
        if (v.contains("MTitle")) {
            y = divider(g, y, v.getBoolean("MSolved") ? "Розкрита таємниця" : "Місцева таємниця");
            y = block(g, y, "§l" + v.getString("MTitle"), INK);
            for (String line : JournalIndex.mysterySteps(v)) y = block(g, y, line, MUTED);
            if (v.getBoolean("MHero")) y = block(g, y, "Ти розгадав цю таємницю.", GREEN);
        }
        y = villageTasks(g, y, v.getList("Quests", Tag.TAG_COMPOUND), "Дошка оголошень");
        y = villageTasks(g, y, v.getList("Requests", Tag.TAG_COMPOUND), "Обіцяв допомогти");
        ListTag people = v.getList("People", Tag.TAG_STRING);
        if (!people.isEmpty()) {
            y = divider(g, y, "Жителі · " + people.size());
            for (int i = 0; i < people.size(); i++) y = block(g, y, people.getString(i), INK);
        }
        return y;
    }

    private int villageTasks(GuiGraphics g, int y, ListTag tasks, String heading) {
        if (tasks.isEmpty()) return y;
        y = divider(g, y, heading);
        for (int i = 0; i < tasks.size(); i++) {
            CompoundTag task = tasks.getCompound(i);
            y = block(g, y, "§l" + task.getString("T"), task.getBoolean("R") ? GREEN : INK);
            y = block(g, y, task.getString("X"), MUTED);
        }
        return y;
    }

    private int firstMeeting(GuiGraphics g, CompoundTag discoveries, String id, int y) {
        if (!discoveries.contains(id)) return y;
        CompoundTag encounter = discoveries.getCompound(id);
        y = divider(g, y, "Перша зустріч");
        String dimension = encounter.getString("Dimension");
        String place = switch (dimension) {
            case "minecraft:overworld" -> "Верхній світ";
            case "minecraft:the_nether" -> "Незер";
            case "minecraft:the_end" -> "Край";
            default -> dimension;
        };
        return block(g, y, place + " · день " + encounter.getLong("Day") + " · "
                + coords(BlockPos.of(encounter.getLong("Position"))), MUTED);
    }

    private int portrait(GuiGraphics g, Object entry, int y, int mx, int my) {
        int panelHeight = 83;
        if (y < BOTTOM && y + panelHeight >= TOP) {
            int center = (X + END) / 2;
            int tint = entry instanceof FieldGuide.People ? 0xFFADAE85 : 0xFFAAB3AF;
            g.fill(X, y, END, y + panelHeight, BROWN);
            g.fillGradient(X + 2, y + 2, END - 2, y + panelHeight - 2, tint, 0xFFDFCC9E);
            for (int i = 0; i < 13; i++) {
                int x = X + 2 + i * 13;
                g.fill(x, y + 64 - (i * 7 % 15), x + 13, y + panelHeight - 2, 0xFF9EA781);
                g.fill(x, y + 73 - (i * 11 % 7), x + 13, y + panelHeight - 2, 0xFF88936E);
            }
            g.fill(center - 23, y + 73, center + 23, y + 76, 0x5571583B);
            g.fill(center - 17, y + 72, center + 17, y + 77, 0x5571583B);
            scissor(g, X + 2, y + 2, END - 2, y + panelHeight - 2);
            try {
                portraits.render(g, entry, pose, center, y + 73, 66);
            } finally {
                g.disableScissor();
            }
        }
        poseY = y + panelHeight + 2;
        String[] poses = portraits.poses(entry);
        for (int i = 0; i < poses.length; i++) {
            int x = X + WIDTH * i / 3, end = X + WIDTH * (i + 1) / 3 - 1;
            boolean hover = JournalScreen.hit(mx, my, x, poseY, end, poseY + 13);
            g.fill(x, poseY, end, poseY + 13, pose == i ? color : hover ? RULE : 0xFFE5C599);
            String label = fit(poses[i], end - x - 3);
            text(g, label, (x + end - font.width(label)) / 2, poseY + 3, pose == i ? PALE : INK);
        }
        return poseY + 19;
    }

    private int badge(GuiGraphics g, int y, String label, int tint) {
        int w = font.width(label);
        g.fill(X, y + 1, X + w + 8, y + 13, tint);
        text(g, label, X + 4, y + 3, PALE);
        return y + 17;
    }

    private int progress(GuiGraphics g, int y, int value, int max) {
        String count = value + "/" + max;
        int end = END - font.width(count) - 9;
        g.fill(X, y + 3, end, y + 8, RULE);
        int filled = (end - X) * Mth.clamp(value, 0, max) / Math.max(1, max);
        if (filled > 0) g.fill(X, y + 3, X + filled, y + 8, GREEN);
        text(g, count, end + 7, y + 1, MUTED);
        return y + 13;
    }

    private int step(GuiGraphics g, int y, String label, boolean done, int number) {
        int x = X + 21, w = END - x - 3;
        int height = Math.max(12, font.wordWrapHeight(label, w));
        g.fill(X, y, END, y + height + 7, done ? 0xFFE7C9A0 : 0xFFFFEBBD);
        g.fill(X, y, X + 2, y + height + 7, done ? 0xFF7C884C : color);
        g.fill(X + 5, y + 4, X + 17, y + 16, done ? GREEN : color);
        String mark = done ? "✓" : Integer.toString(number);
        text(g, mark, X + 11 - font.width(mark) / 2, y + 6, PALE);
        paragraph(g, label, x, y + 4, w, done ? MUTED : INK);
        return y + height + 11;
    }

    private int divider(GuiGraphics g, int y, String label) {
        g.fill(X, y + 1, END, y + 2, RULE);
        text(g, "§l" + label, X, y + 5, color);
        return y + 17;
    }

    private int block(GuiGraphics g, int y, String line, int tint) {
        if (line.isBlank()) return y;
        return paragraph(g, line, X, y, WIDTH, tint) + 4;
    }

    private int paragraph(GuiGraphics g, String value, int x, int y, int width, int tint) {
        var lines = font.split(Component.literal(value), width);
        int at = y;
        for (var line : lines) {
            if (at + font.lineHeight >= TOP && at < BOTTOM) g.drawString(font, line, x, at, tint, false);
            at += font.lineHeight;
        }
        return at;
    }

    static void scrollMark(GuiGraphics g, int x, int y, int bottom, int offset, int max, int tint) {
        if (max == 0) return;
        g.fill(x, y, x + 2, bottom, RULE);
        int at = y + (bottom - y - 14) * offset / max;
        g.fill(x, at, x + 2, at + 14, tint);
    }

    private void scissor(GuiGraphics g, int x, int y, int right, int bottom) {
        g.enableScissor(left + (int) (x * scale), top + (int) (y * scale),
                left + Math.round(right * scale), top + Math.round(bottom * scale));
    }

    private void text(GuiGraphics g, String label, int x, int y, int tint) {
        g.drawString(font, label, x, y, tint, false);
    }

    String fit(String title, int width) {
        return font.width(title) <= width ? title : font.plainSubstrByWidth(title, width - font.width("…")) + "…";
    }

    private static String coords(BlockPos p) {
        return p.getX() + ", " + p.getY() + ", " + p.getZ();
    }
}
