package net.mcreator.mythologyolenchik.client.gui;

import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

import net.mcreator.mythologyolenchik.forest.ForestPages;

/**
 * Читання знайденої сторінки. Кожен вид аркуша має свій папір і своє «чорнило»: вирвана сторінка,
 * бересто, лист із печаткою, сторінка мисливського записника, малюнок вуглиною, клапоть мапи.
 */
public class ForestPageScreen extends Screen {
    /** Розмір аркуша на текстурі 256×256 для кожного виду. */
    private static final int[][] SIZE = {{190, 226}, {214, 196}, {200, 218}, {182, 232}, {200, 232}, {220, 212}};
    /** Текстове поле: зсув x, зсув y, ширина, нижня межа. */
    private static final int[][] TEXT = {{24, 22, 142, 210}, {28, 30, 158, 176}, {26, 26, 148, 186}, {32, 22, 134, 220},
            {24, 120, 152, 220}, {28, 116, 164, 198}};
    private static final int[] INK = {0x3b2a18, 0x2a1d12, 0x1f2846, 0x2e2d4c, 0x2a2622, 0x4a2c14};
    private static final String[] NAMES = {"torn", "bark", "letter", "notebook", "drawing", "map"};

    private final ItemStack stack;
    private final boolean wrapped;
    private final int kind;
    private final ResourceLocation paper, sketch;
    private int age;

    private ForestPageScreen(ItemStack stack, boolean wrapped) {
        super(ForestPages.screenTitle(stack));
        this.stack = stack;
        this.wrapped = wrapped;
        kind = ForestPages.screenKind(stack);
        paper = new ResourceLocation("mythology_olenchik", "textures/screens/forest_page_" + NAMES[kind] + ".png");
        String story = ForestPages.screenStory(stack);
        String drawn = switch (story) {
            case ForestPages.SIGNS -> "signs";
            case ForestPages.CHILD -> "child";
            case ForestPages.LOST -> "lost";
            default -> kind == ForestPages.DRAWING ? "child" : kind == ForestPages.MAP ? "trail" : null;
        };
        sketch = drawn == null ? null : new ResourceLocation("mythology_olenchik", "textures/screens/forest_sketch_" + drawn + ".png");
    }

    public static void open(ItemStack stack, boolean wrapped) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new ForestPageScreen(stack, wrapped));
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, .9F + mc.level.random.nextFloat() * .2F, .8F));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() { age++; }

    @Override public boolean mouseClicked(double x, double y, int button) {
        onClose();
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTicks) {
        renderBackground(g);
        int w = SIZE[kind][0], h = SIZE[kind][1];
        float t = Mth.clamp((age + partialTicks) / 7F, 0, 1);
        float ease = 1 - (1 - t) * (1 - t) * (1 - t);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(width / 2F, height / 2F + (1 - ease) * 18, 0);
        // аркуш «підноситься до очей»: трохи обертається й випрямляється
        pose.mulPose(Axis.ZP.rotationDegrees((1 - ease) * -7 + tilt()));
        float s = Math.min(1, Math.min((height - 16) / (float) h, (width - 16) / (float) w)) * (.92F + .08F * ease);
        pose.scale(s, s, 1);
        pose.translate(-w / 2F, -h / 2F, 0);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1, 1, 1, ease);
        g.blit(paper, 0, 0, 0, 0, w, h, 256, 256);
        if (sketch != null) g.blit(sketch, (w - 160) / 2, kind == ForestPages.MAP ? 16 : 14, 0, 0, 160, 96, 160, 96);
        RenderSystem.setShaderColor(1, 1, 1, 1);

        int ink = INK[kind] | (Math.max(4, (int) (ease * 255)) << 24);
        int[] box = TEXT[kind];
        int x = box[0], y = box[1], width = box[2], bottom = box[3];
        if (sketch == null) {
            // заголовок — підпис зверху, як його вивела рука автора
            List<FormattedCharSequence> head = font.split(title, width);
            for (FormattedCharSequence line : head) {
                g.drawString(font, line, x + (width - font.width(line)) / 2, y, ink, false);
                y += 10;
            }
            int line = INK[kind] & 0xFFFFFF | 0x60000000;
            g.fill(x + width / 2 - 30, y + 1, x + width / 2 + 30, y + 2, line);
            y += 7;
        }
        List<FormattedCharSequence> lines = font.split(ForestPages.screenBody(stack), width);
        float room = bottom - y - (wrapped ? 12 : 0);
        float fit = Math.min(1, room / Math.max(1, lines.size() * 10F));
        pose.pushPose();
        pose.translate(x, y, 0);
        pose.scale(fit, fit, 1);
        int ly = 0;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, 0, ly, ink, false);
            ly += 10;
        }
        pose.popPose();
        if (wrapped) {
            Component note = Component.translatable("forest.mythology_olenchik.page.wrapped_note");
            g.drawString(font, note, x + (width - font.width(note)) / 2, bottom - 9, INK[kind] & 0xFFFFFF | 0xA0000000, false);
        }
        pose.popPose();
        super.render(g, mouseX, mouseY, partialTicks);
    }

    private float tilt() {
        return switch (kind) {
            case ForestPages.TORN -> -1.5F;
            case ForestPages.BARK -> 1F;
            case ForestPages.MAP -> 2F;
            case ForestPages.DRAWING -> -.8F;
            default -> 0;
        };
    }
}
