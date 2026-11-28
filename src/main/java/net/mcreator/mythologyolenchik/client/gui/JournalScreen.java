package net.mcreator.mythologyolenchik.client.gui;

import java.util.EnumMap;
import java.util.List;
import net.mcreator.mythologyolenchik.client.gui.JournalIndex.Row;
import net.mcreator.mythologyolenchik.quest.ClientQuests;
import net.mcreator.mythologyolenchik.quest.FieldGuide;
import net.mcreator.mythologyolenchik.quest.JournalDiscoveries;
import net.mcreator.mythologyolenchik.settlement.VillageNet;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = FieldGuide.MOD, value = Dist.CLIENT)
public final class JournalScreen extends Screen {
    private static final int W = 368, H = 222;
    private static final int INDEX_X = 19, INDEX_RIGHT = 146, TOP = 43, BOTTOM = 198, ROW_HEIGHT = 20;
    private static final int ROWS_VISIBLE = (BOTTOM - TOP) / ROW_HEIGHT;
    private static final ResourceLocation BOOK = new ResourceLocation(FieldGuide.MOD, "textures/gui/hero_journal.png");

    enum Chapter {
        QUESTS("Справи", 0xFF873E30, "Записуй доручення й повертайся до них, коли відшукаєш нову зачіпку."),
        VILLAGES("Селища", 0xFF496849, "Тут будуть відвідані села, їхні жителі, прохання й таємниці."),
        CREATURES("Бестіарій", 0xFF4C6478, "Візьми записник і натисни ПКМ по істоті. Розмови з тими, хто відповідає, теж додають записи."),
        PEOPLES("Народи", 0xFF755346, ""),
        GROWTH("Розвиток", 0xFF765031, "Тут з’явиться твій шлях мандрівника і хроніка завершених справ."),
        SPELLS("Замовляння", 0xFF4E4A78, "Замовляння вчать наставники у світі.");

        final String title, empty;
        final int color;
        Chapter(String title, int color, String empty) {
            this.title = title;
            this.color = color;
            this.empty = empty;
        }
    }

    private static Chapter lastChapter = Chapter.QUESTS;
    private final EnumMap<Chapter, String> selection = new EnumMap<>(Chapter.class);
    private final long opened = Util.getMillis();
    private Chapter chapter = lastChapter;
    private List<Row> rows = List.of();
    private CompoundTag discoveries = new CompoundTag();
    private JournalPage page;
    private int left, top, indexScroll, detailScroll;
    private int questVersion = -1, villageVersion = -1;
    private float scale;
    private long turned;
    private boolean creative;

    private JournalScreen() {
        super(Component.literal("Записник мандрівника"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new JournalScreen());
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientQuests.data = new CompoundTag();
        ClientQuests.version++;
        VillageNet.ClientVillages.data = new CompoundTag();
        VillageNet.ClientVillages.version++;
        lastChapter = Chapter.QUESTS;
        QuestBanner.clear();
    }

    @Override
    protected void init() {
        scale = Math.min(1.35F, Math.min((width - 12F) / W, (height - 12F) / H));
        left = Math.round((width - W * scale) / 2);
        top = Math.round((height - H * scale) / 2);
        page = new JournalPage(font, left, top, scale);
        collect();
    }

    @Override
    public void tick() {
        if (questVersion != ClientQuests.version || villageVersion != VillageNet.ClientVillages.version
                || creative != creativePlayer())
            collect();
    }

    private boolean creativePlayer() {
        return minecraft != null && minecraft.player != null && minecraft.player.isCreative();
    }

    private void collect() {
        questVersion = ClientQuests.version;
        villageVersion = VillageNet.ClientVillages.version;
        creative = creativePlayer();
        discoveries = ClientQuests.data.getCompound(JournalDiscoveries.SNAPSHOT);
        rows = switch (chapter) {
            case QUESTS -> JournalIndex.quests();
            case VILLAGES -> JournalIndex.villages();
            case CREATURES -> JournalIndex.creatures(discoveries, creative);
            case PEOPLES -> JournalIndex.peoples();
            case GROWTH -> JournalIndex.growth();
            case SPELLS -> JournalIndex.spells();
        };
        if (selected() == null) {
            selection.remove(chapter);
            rows.stream().filter(row -> row.id() != null).findFirst().ifPresent(row -> selection.put(chapter, row.id()));
            detailScroll = 0;
            page.resetPose();
        }
        indexScroll = Mth.clamp(indexScroll, 0, indexMax());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        renderBackground(g);
        long now = Util.getMillis();
        float opening = Mth.clamp((now - opened) / 370F, 0, 1);
        float bookScale = .12F + .88F * (1 - (float) Math.pow(1 - opening, 3));
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(scale, scale, 1);
        if (opening < .72F) {
            g.pose().translate(W / 2F, 0, 0);
            g.pose().scale(bookScale, 1, 1);
            g.pose().translate(-W / 2F, 0, 0);
        }
        g.blit(BOOK, 0, 0, 0, 0, W, H, W, H);
        if (opening >= .72F) {
            tabs(g, mx, my);
            g.fill(INDEX_X, 27, INDEX_RIGHT, 28, JournalPage.RULE);
            g.fill(JournalPage.X, 27, JournalPage.END, 28, JournalPage.RULE);
            text(g, "Польовий записник", INDEX_X, 31, JournalPage.INK);
            text(g, chapter.title, JournalPage.X, 31, chapter.color);
            index(g, mx, my);
            RecipeDraw recipe = page.render(g, selected(), chapter, detailScroll, discoveries, mx, my);
            detailScroll = Math.min(detailScroll, page.maxScroll());
            footer(g, mx, my);
            int wipe = (int) (108 * (1 - Mth.clamp((now - turned) / 220F, 0, 1)));
            if (wipe > 0) {
                g.fill(JournalPage.X - 3, 42, JournalPage.X + wipe, BOTTOM, 0x44E6C38A);
                g.fill(JournalPage.X + wipe - 1, 42, JournalPage.X + wipe + 1, BOTTOM, 0x3B714F31);
            }
            if (recipe != null && now - turned >= 220) recipe.renderHoverTooltip();
        }
        g.pose().popPose();
    }

    private void tabs(GuiGraphics g, int mx, int my) {
        for (Chapter c : Chapter.values()) {
            int x = tabX(c);
            boolean hover = hit(mx, my, x, 2, x + TAB_W, 23);
            int y = c == chapter ? 3 : 7;
            g.fill(x, y, x + TAB_W, 23, 0xFF442918);
            g.fill(x + 1, y + 1, x + TAB_W - 1, 22, c.color);
            g.fill(x + 4, y + 2, x + TAB_W - 4, y + 3, hover ? 0xFFC6AE83 : 0x55EBD6A4);
            int w = font.width(c.title);
            float k = Math.min(1F, (TAB_W - 5F) / w);
            g.pose().pushPose();
            g.pose().translate(x + TAB_W / 2F, y + 6 + (1 - k) * 4, 0);
            g.pose().scale(k, k, 1);
            g.drawString(font, c.title, -w / 2, 0, JournalPage.PALE, false);
            g.pose().popPose();
        }
        boolean hover = hit(mx, my, 344, 6, 360, 22);
        g.fill(345, 7, 358, 20, hover ? 0xFF9A4840 : 0xFF5D3927);
        centered(g, "×", 351, 9, JournalPage.PALE);
    }

    private static final int TAB_W = 52;

    private static int tabX(Chapter c) {
        return 15 + c.ordinal() * 54;
    }

    private void index(GuiGraphics g, int mx, int my) {
        if (chapter == Chapter.CREATURES) {
            long seen = rows.stream().filter(r -> r.id() != null).count();
            text(g, (creative ? "Повний каталог" : "Зустрінуто") + " · " + seen + "/" + FieldGuide.entries().size(),
                    JournalPage.X + 61, 31, JournalPage.MUTED);
        }
        String chosen = selection.get(chapter);
        for (int slot = 0; slot < ROWS_VISIBLE && slot + indexScroll < rows.size(); slot++) {
            Row row = rows.get(slot + indexScroll);
            int y = TOP + slot * ROW_HEIGHT;
            if (row.id() == null) {
                text(g, row.title(), INDEX_X + 1, y + 6, chapter.color);
                g.fill(INDEX_X, y + 17, INDEX_RIGHT, y + 18, JournalPage.RULE);
                continue;
            }
            boolean selected = row.id().equals(chosen);
            if (selected || hit(mx, my, INDEX_X, y, INDEX_RIGHT, y + ROW_HEIGHT)) {
                g.fill(INDEX_X, y + 1, INDEX_RIGHT, y + 18, selected ? 0xFFDDB984 : 0xFFE7C693);
                g.fill(INDEX_X, y + 1, INDEX_X + 2, y + 18, chapter.color);
            }
            int sub = row.subtitle().isEmpty() ? 0 : 4;
            g.fill(INDEX_X + 5, y + 9 - sub, INDEX_X + 8, y + 12 - sub, chapter.color);
            text(g, page.fit(row.title(), INDEX_RIGHT - INDEX_X - 16), INDEX_X + 12, y + 6 - sub, JournalPage.INK);
            if (sub != 0) text(g, row.subtitle(), INDEX_X + 12, y + 10, JournalPage.MUTED);
        }
        JournalPage.scrollMark(g, INDEX_RIGHT + 2, TOP, TOP + ROWS_VISIBLE * ROW_HEIGHT, indexScroll, indexMax(), chapter.color);
    }

    private void footer(GuiGraphics g, int mx, int my) {
        List<Row> pages = pages();
        int index = pages.indexOf(selected());
        if (index < 0) return;
        text(g, (index + 1) + " / " + pages.size(), JournalPage.X, 205, JournalPage.MUTED);
        arrow(g, 309, "<", index > 0, mx, my);
        arrow(g, 330, ">", index + 1 < pages.size(), mx, my);
    }

    private void arrow(GuiGraphics g, int x, String glyph, boolean enabled, int mx, int my) {
        boolean hover = enabled && hit(mx, my, x, 201, x + 17, 215);
        int color = !enabled ? 0xFFE7C79C : hover ? chapter.color : JournalPage.RULE;
        g.fill(x, 201, x + 17, 215, color);
        centered(g, glyph, x + 8, 204, hover ? JournalPage.PALE : enabled ? JournalPage.INK : JournalPage.MUTED);
    }

    private void text(GuiGraphics g, String label, int x, int y, int color) {
        g.drawString(font, label, x, y, color, false);
    }

    private void centered(GuiGraphics g, String label, int x, int y, int color) {
        text(g, label, x - font.width(label) / 2, y, color);
    }

    private Row selected() {
        String id = selection.get(chapter);
        for (Row row : rows) if (row.id() != null && row.id().equals(id)) return row;
        return null;
    }

    private List<Row> pages() {
        return rows.stream().filter(row -> row.id() != null).toList();
    }

    private int indexMax() {
        return Math.max(0, rows.size() - ROWS_VISIBLE);
    }

    static boolean hit(double x, double y, int left, int top, int right, int bottom) {
        return x >= left && x < right && y >= top && y < bottom;
    }

    private void turnPage() {
        turned = Util.getMillis();
        detailScroll = 0;
        page.resetPose();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }

    private void select(Row row) {
        if (row.id().equals(selection.get(chapter))) return;
        selection.put(chapter, row.id());
        int index = rows.indexOf(row);
        if (index < indexScroll) indexScroll = index;
        if (index >= indexScroll + ROWS_VISIBLE) indexScroll = index - ROWS_VISIBLE + 1;
        turnPage();
    }

    private boolean navigate(int shift) {
        List<Row> pages = pages();
        int current = pages.indexOf(selected());
        int next = current + shift;
        if (current < 0 || next < 0 || next >= pages.size()) return false;
        select(pages.get(next));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || Util.getMillis() - opened < 290) return false;
        double x = (mouseX - left) / scale, y = (mouseY - top) / scale;
        if (hit(x, y, 344, 6, 360, 22)) {
            onClose();
            return true;
        }
        for (Chapter candidate : Chapter.values()) {
            int start = tabX(candidate);
            if (hit(x, y, start, 2, start + TAB_W, 23)) {
                open(candidate);
                return true;
            }
        }
        if (hit(x, y, INDEX_X, TOP, INDEX_RIGHT, TOP + ROWS_VISIBLE * ROW_HEIGHT)) {
            int i = (int) (y - TOP) / ROW_HEIGHT + indexScroll;
            if (i < rows.size() && rows.get(i).id() != null) select(rows.get(i));
            return true;
        }
        if (hit(x, y, 309, 201, 326, 215)) return navigate(-1);
        if (hit(x, y, 330, 201, 347, 215)) return navigate(1);
        if (page.click(x, y)) {
            act(page.takeAction());
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void open(Chapter candidate) {
        if (chapter == candidate) return;
        chapter = lastChapter = candidate;
        indexScroll = 0;
        collect();
        int index = rows.indexOf(selected());
        if (index >= ROWS_VISIBLE) indexScroll = index - ROWS_VISIBLE + 1;
        turnPage();
    }

    /** Кнопки на сторінці: «До замовлянь», «Переглянути хроніку», «Вдосконалити». */
    private void act(String action) {
        if (action == null) return;
        if (action.equals("spells")) {
            open(Chapter.SPELLS);
        } else if (action.equals("chronicle")) {
            rows.stream().filter(r -> r.id() != null && r.id().startsWith("chronicle.")).findFirst().ifPresent(this::select);
        } else if (action.startsWith("upgrade:")) {
            int spell = Integer.parseInt(action.substring(8));
            net.mcreator.mythologyolenchik.quest.Adventurer.requestUpgrade(net.mcreator.mythologyolenchik.quest.Adventurer.Spell.values()[spell]);
        }
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        double x = (mx - left) / scale, y = (my - top) / scale;
        if (!hit(x, y, INDEX_X, TOP, JournalPage.END + 6, BOTTOM)) return false;
        int direction = (int) Math.signum(delta);
        if (x < JournalPage.X) indexScroll = Mth.clamp(indexScroll - direction, 0, indexMax());
        else detailScroll = Mth.clamp(detailScroll - direction * 17, 0, page.maxScroll());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_LEFT && navigate(-1)) return true;
        if (key == GLFW.GLFW_KEY_RIGHT && navigate(1)) return true;
        if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
            detailScroll = Mth.clamp(detailScroll + (key == GLFW.GLFW_KEY_DOWN ? 17 : -17), 0, page.maxScroll());
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
