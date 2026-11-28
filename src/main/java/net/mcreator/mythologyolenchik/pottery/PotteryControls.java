package net.mcreator.mythologyolenchik.pottery;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = PotteryContent.MOD, value = Dist.CLIENT)
public final class PotteryControls implements StationBehavior {
    private static PotteryControls active;
    private StationView station;
    private boolean guide = true, dragging, overlay, eDown;
    private boolean openingBook, bookTurnSound;
    private boolean lastAligned;
    private float bookFrom, bookTo;
    private long bookMovedAt;
    private static final int BOOK_MOTION_MS = 640;
    private int band, pendingBand, lastPhase = -1, dragAxis;
    private float previousX, previousY, side, width, height;
    private float[] prediction;
    private long predictedUntil;

    static Component text(String key, Object... args) { return Component.translatable("pottery." + PotteryContent.MOD + "." + key, args); }

    private static WheelEntity wheel(StationView view) {
        return view != null && view.level().getBlockEntity(view.pos()) instanceof WheelEntity wheel ? wheel : null;
    }
    private static boolean mine(WheelEntity wheel) {
        var player = Minecraft.getInstance().player;
        return player != null && wheel.owns(player.getUUID());
    }

    public static boolean watchingWheel() {
        return DiegesisClient.isFocused() && DiegesisClient.focusedStation().map(view -> wheel(view) != null).orElse(false);
    }

    static boolean showOutline(WheelEntity wheel) {
        return aligned(wheel) && active.guide && !active.bookInMotion() && DiegesisClient.arrival() >= .98F;
    }

    private static boolean aligned(WheelEntity wheel) {
        return active != null && active.station != null && active.station.isFocused() && wheel == wheel(active.station) && mine(wheel)
                && wheel.phase() == WheelEntity.SHAPING && PotteryForm.valid(wheel.target());
    }

    static float wheelAngle(WheelEntity wheel, float partial) {
        return aligned(wheel) ? PotteryLayout.GUIDED_ANGLE : PotteryLayout.rotation(wheel.getLevel().getGameTime(), partial);
    }

    static float[] visibleProfile(WheelEntity wheel) {
        if (active != null && active.prediction != null && wheel.phase() == WheelEntity.SHAPING && wheel == wheel(active.station)
                && (active.dragging || wheel.getLevel().getGameTime() <= active.predictedUntil)) return active.prediction;
        return wheel.shape();
    }

    static float bookOpenness(WheelEntity wheel) {
        return active != null && active.station != null && active.station.isFocused() && wheel == wheel(active.station)
            ? active.bookOpenness() : 0;
    }

    private float bookOpenness() {
        float time = PotteryForm.clamp((Util.getMillis() - bookMovedAt) / (float) BOOK_MOTION_MS, 0, 1);
        return PotteryForm.mix(bookFrom, bookTo, time);
    }

    private void moveBook(float to) {
        bookFrom = bookOpenness();
        bookTo = to;
        bookMovedAt = Util.getMillis();
    }

    private boolean reading() { return openingBook || overlay; }
    private boolean bookInMotion() { return reading() || bookOpenness() > .03F; }

    @Override public void onOpen(StationView view) {
        station = view;
        active = this;
        lastPhase = -1;
        guide = true;
        bookFrom = bookTo = 0;
        openingBook = bookTurnSound = false;
    }

    @Override public void onClose(StationView view) {
        flush(view);
        if (active == this) active = null;
        station = null;
        dragging = false;
        overlay = false;
        openingBook = false;
        bookFrom = bookTo = 0;
        prediction = null;
        eDown = false;
        view.loopSound("wheel", SoundEvents.GRINDSTONE_USE, 0, .65F);
    }

    @Override public void frame(StationView view, float delta) {
        if (!view.isFocused()) return;
        if (active != this) active = this;
        station = view;
        WheelEntity wheel = wheel(view);
        if (wheel == null) return;
        boolean owner = mine(wheel);
        view.node("clay").ifPresent(node -> node.setEnabled(wheel.phase() == WheelEntity.SHAPING && owner && !reading()));
        view.node("book").ifPresent(node -> node.setEnabled(!reading() && bookOpenness() < .03F));
        if (openingBook) {
            if (!bookTurnSound && bookOpenness() >= .53F) {
                view.playSound(SoundEvents.BOOK_PAGE_TURN, "book", .65F, .92F);
                bookTurnSound = true;
            }
            if (bookOpenness() >= 1) showPatterns(view, wheel);
        }
        boolean phaseChanged = lastPhase != wheel.phase();
        if (phaseChanged) {
            lastPhase = wheel.phase();
            dragging = false;
            prediction = null;
        }
        boolean aligned = aligned(wheel);
        if (phaseChanged || lastAligned != aligned) {
            lastAligned = aligned;
            boolean spinning = wheel.phase() != WheelEntity.EMPTY && !aligned;
            view.loopSound("wheel", SoundEvents.GRINDSTONE_USE, spinning ? .13F : 0, .65F);
        }
    }

    @Override public void tick(StationView view) {
        if (!view.isFocused()) return;
        flush(view);
        if (eDown && GLFW.glfwGetKey(Minecraft.getInstance().getWindow().getWindow(), GLFW.GLFW_KEY_E) == GLFW.GLFW_RELEASE)
            eDown = false;
    }

    @Override public void onEvent(StationView view, SceneEvent event) {
        WheelEntity wheel = wheel(view);
        if (wheel == null || !view.isFocused()) return;
        if (event instanceof SceneEvent.Click click && click.button() == 0 && "book".equals(click.node())) {
            openBook(view);
            return;
        }
        if (!(event instanceof SceneEvent.Stroke stroke) || stroke.button() != 0 || !"clay".equals(stroke.node())
                || wheel.phase() != WheelEntity.SHAPING || !mine(wheel) || reading()) return;
        float x = (stroke.point().x() - PotteryLayout.WHEEL_X) / PotteryLayout.CLAY_SCALE;
        float y = (stroke.point().y() - PotteryLayout.WORK_Y) / PotteryLayout.CLAY_SCALE;
        switch (stroke.phase()) {
            case START -> {
                float[] current = visibleProfile(wheel);
                float heightAtPointer = hitHeight(view, wheel, current, x, y);
                if (!Float.isFinite(heightAtPointer)) return;
                float ratio = heightAtPointer / current[0];
                prediction = current.clone();
                band = Math.min(6, Math.max(1, Math.round(ratio * 5) + 1));
                side = x < 0 ? -1 : 1;
                previousX = x;
                previousY = y;
                dragAxis = 0;
                dragging = true;
            }
            case MOVE -> {
                if (!dragging) return;
                float dx = x - previousX, dy = y - previousY;
                boolean plate = wheel.target() == PotteryForm.PLATE.ordinal();
                if (plate && dragAxis == 0) {
                    if (Math.max(Math.abs(dx), Math.abs(dy)) < .15F) return;
                    dragAxis = Math.abs(dx) > Math.abs(dy) ? 1 : 2;
                }
                float horizontal = dragAxis == 2 ? 0 : PotteryForm.clamp(dx * side * (plate ? .9F : .75F), -1.6F, 1.6F);
                float vertical = dragAxis == 1 ? 0 : PotteryForm.clamp(dy * (plate ? .55F : .86F), -1.6F, 1.6F);
                previousX = x;
                previousY = y;
                if (Math.abs(horizontal) + Math.abs(vertical) < .006F) return;
                if (pendingBand != 0 && pendingBand != band) flush(view);
                pendingBand = band;
                float nextWidth = PotteryForm.clamp(width + horizontal, -1.6F, 1.6F);
                float nextHeight = PotteryForm.clamp(height + vertical, -1.6F, 1.6F);
                PotteryForm.stroke(prediction, band, nextWidth - width, nextHeight - height, wheel.target());
                width = nextWidth;
                height = nextHeight;
            }
            case END -> {
                dragging = false;
                predictedUntil = view.level().getGameTime() + 6;
            }
            default -> {}
        }
    }

    private float hitHeight(StationView view, WheelEntity wheel, float[] profile, float pointerX, float pointerY) {
        // Diegesis reports the mouse on a plane through the axle. A click on
        // the front lip of a low plate projects below that plane's worktop.
        // Pick the closest band at the same angle used to draw the clay.
        var mc = Minecraft.getInstance();
        var eye = mc.gameRenderer.getMainCamera().getPosition()
            .subtract(view.toWorld(PotteryLayout.WHEEL_X, PotteryLayout.WORK_Y, PotteryLayout.WHEEL_Z))
            .scale(16 / PotteryLayout.CLAY_SCALE);
        var facing = view.facing();
        float eyeX = (float)(facing.getStepX() * eye.z - facing.getStepZ() * eye.x);
        float eyeZ = (float)-(facing.getStepX() * eye.x + facing.getStepZ() * eye.z);
        float angle = wheelAngle(wheel, mc.getFrameTime());
        return PotteryLayout.surfaceHeight(profile, eyeX, (float)eye.y, eyeZ, pointerX, pointerY, angle);
    }

    private void flush(StationView view) {
        if (pendingBand == 0) return;
        CompoundTag data = new CompoundTag();
        data.putInt("Band", pendingBand);
        data.putFloat("Width", width);
        data.putFloat("Height", height);
        view.sendAction("sculpt", data);
        pendingBand = 0;
        width = height = 0;
    }

    @Override public boolean onKey(StationView view, int key, int scan, int modifiers) {
        WheelEntity wheel = wheel(view);
        if (wheel == null) return false;
        if (key == GLFW.GLFW_KEY_B) {
            if (overlay) view.showOverlay(null);
            else if (openingBook) {
                openingBook = false;
                moveBook(0);
            } else openBook(view);
            return true;
        }
        if (key == GLFW.GLFW_KEY_G && wheel.phase() == WheelEntity.SHAPING && mine(wheel)) {
            guide = !guide;
            return true;
        }
        if (reading() || !mine(wheel)) return false;
        if (key == GLFW.GLFW_KEY_R && wheel.phase() != WheelEntity.EMPTY) {
            view.sendAction("reclaim", new CompoundTag());
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER && wheel.phase() == WheelEntity.SHAPING) {
            finish(view, wheel);
            return true;
        }
        if (key == GLFW.GLFW_KEY_E && wheel.phase() == WheelEntity.FINISHING) {
            if (!eDown) {
                eDown = true;
                view.sendAction("smooth", new CompoundTag());
            }
            return true;
        }
        return false;
    }

    private void openBook(StationView view) {
        if (reading()) return;
        flush(view);
        dragging = false;
        openingBook = true;
        bookTurnSound = false;
        moveBook(1);
    }

    private void showPatterns(StationView view, WheelEntity wheel) {
        openingBook = false;
        overlay = true;
        boolean canChoose = wheel.phase() == WheelEntity.EMPTY || wheel.phase() == WheelEntity.SHAPING && mine(wheel);
        view.showOverlay(new PatternBookScreen.PatternPanel(canChoose ? form -> action(view, "pattern", form) : null, null,
            () -> view.showOverlay(null), () -> {
            overlay = false;
            moveBook(0);
        }, false, wheel.phase() == WheelEntity.EMPTY, wheel.target()));
    }

    private void showMatches(StationView view, WheelEntity wheel, boolean pickResult) {
        dragging = false;
        overlay = true;
        view.showOverlay(new PatternBookScreen.PatternPanel(pickResult ? form -> action(view, "finish", form) : null,
            wheel.shape(), () -> view.showOverlay(null), () -> overlay = false, pickResult, false, PotteryForm.FREE));
    }

    private void action(StationView view, String name, int form) {
        var player = Minecraft.getInstance().player;
        WheelEntity wheel = wheel(view);
        if ("pattern".equals(name) && wheel != null && wheel.phase() == WheelEntity.EMPTY
                && player != null && !player.getAbilities().instabuild
                && player.getInventory().findSlotMatchingItem(new ItemStack(Items.CLAY_BALL)) < 0
                && !player.getOffhandItem().is(Items.CLAY_BALL)) {
            if (overlay) view.showOverlay(null);
            view.showCaption(text("need_clay"), 4);
            return;
        }
        CompoundTag data = new CompoundTag();
        data.putInt("Form", form);
        if ("pattern".equals(name)) {
            guide = true;
            prediction = null;
        }
        view.sendAction(name, data);
        if (overlay) view.showOverlay(null);
    }

    private void finish(StationView view, WheelEntity wheel) {
        float[] profile = wheel.shape();
        if (wheel.target() >= 0) {
            if (PotteryForm.at(wheel.target()).score(profile) >= PotteryContent.guidedMinimum()) action(view, "finish", wheel.target());
            return;
        }
        PotteryForm[] forms = PotteryForm.ranked(profile);
        int best = forms[0].score(profile), second = forms[1].score(profile);
        if (best < PotteryContent.freeMinimum()) return;
        if (second >= PotteryContent.freeMinimum() && best - second <= PotteryForm.TIE) showMatches(view, wheel, true);
        else action(view, "finish", forms[0].ordinal());
    }

    private record HudLayout(int width, int height) {
        static final int BUTTON_HEIGHT = 16;
        static final int SCORE_Y = 8;

        int center() { return width / 2; }
        int buttonTop() { return height - 22; }
        int hintTop() { return height - 36; }
        int buttonWidth() { return Math.min(118, center() - 8); }
        int finishLeft(boolean free) { return center() - (free ? buttonWidth() + 2 : buttonWidth() / 2); }
        int matchesLeft() { return center() + 2; }

        boolean hits(double x, double y, int left) {
            return y >= buttonTop() && y < buttonTop() + BUTTON_HEIGHT && x >= left && x < left + buttonWidth();
        }
    }

    @SubscribeEvent public static void hud(ScreenEvent.Render.Post event) {
        if (active == null || active.bookInMotion() || active.station == null || !active.station.isFocused()
                || !DiegesisClient.isStationScreen(event.getScreen())) return;
        WheelEntity wheel = wheel(active.station);
        if (wheel == null) return;
        active.drawHud(event.getGuiGraphics(), wheel, event.getMouseX(), event.getMouseY());
    }

    private void drawHud(GuiGraphics graphics, WheelEntity wheel, int mx, int my) {
        HudLayout layout = new HudLayout(graphics.guiWidth(), graphics.guiHeight());
        if (wheel.phase() == WheelEntity.EMPTY) {
            hudText(graphics, text("browse"), layout.center(), layout.hintTop(), layout.width() - 12, 0xffecd6a8);
        } else if (!mine(wheel)) {
            hudText(graphics, text("other"), layout.center(), layout.hintTop(), layout.width() - 12, 0xffecd6a8);
        } else if (wheel.phase() == WheelEntity.FINISHING) {
            boolean complete = wheel.steps() >= PotteryForm.FINISH_STEPS && wheel.finishProgress(0) >= 1;
            hudText(graphics, text(complete ? "collect" : "smooth", wheel.steps()), layout.center(), layout.hintTop(), layout.width() - 12, 0xffefdbb1);
            hudText(graphics, PotteryContent.name(PotteryForm.at(wheel.target())),
                layout.center(), HudLayout.SCORE_Y, layout.width() - 12, 0xfff2bb75);
        } else {
            float[] profile = visibleProfile(wheel);
            boolean free = wheel.target() < 0;
            PotteryForm form = free ? PotteryForm.ranked(profile)[0] : PotteryForm.at(wheel.target());
            int score = form.score(profile), minimum = free ? PotteryContent.freeMinimum() : PotteryContent.guidedMinimum();
            hudText(graphics, text(free ? "free_score" : "target_score", PotteryContent.name(form), score),
                layout.center(), HudLayout.SCORE_Y, layout.width() - 12, score >= minimum ? 0xffc6ed98 : 0xffffcb82);
            String help = free ? "free_help" : wheel.target() == PotteryForm.PLATE.ordinal() ? "plate_help" : "guided_help";
            hudText(graphics, text(help), layout.center(), layout.hintTop(), layout.width() - 12, 0xffefdbb1);
            button(graphics, layout, score >= minimum ? text("finish") : text("threshold", minimum),
                layout.finishLeft(free), mx, my, score >= minimum);
            if (free) button(graphics, layout, text("scores"), layout.matchesLeft(), mx, my, true);
        }
    }

    private static void hudText(GuiGraphics graphics, Component text, int center, int y, int maxWidth, int color) {
        var font = Minecraft.getInstance().font;
        float scale = Math.min(1, maxWidth / (float)Math.max(1, font.width(text)));
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(center, y, 0);
        pose.scale(scale, scale, 1);
        graphics.drawCenteredString(font, text, 0, 0, color);
        pose.popPose();
    }

    private void button(GuiGraphics graphics, HudLayout layout, Component label, int x, int mx, int my, boolean enabled) {
        int y = layout.buttonTop(), width = layout.buttonWidth();
        boolean hover = layout.hits(mx, my, x);
        graphics.fill(x, y, x + width, y + HudLayout.BUTTON_HEIGHT, !enabled ? 0xb5484036 : hover ? 0xff9e6342 : 0xff72492e);
        hudText(graphics, label, x + width / 2, y + 4, width - 8, 0xffffe9bf);
    }

    @SubscribeEvent public static void clickHud(ScreenEvent.MouseButtonPressed.Pre event) {
        if (active == null || active.bookInMotion() || active.station == null || !active.station.isFocused()
                || event.getButton() != 0 || !DiegesisClient.isStationScreen(event.getScreen())) return;
        WheelEntity wheel = wheel(active.station);
        if (wheel == null || wheel.phase() != WheelEntity.SHAPING || !mine(wheel)) return;
        var window = Minecraft.getInstance().getWindow();
        HudLayout layout = new HudLayout(window.getGuiScaledWidth(), window.getGuiScaledHeight());
        double mx = event.getMouseX(), my = event.getMouseY();
        boolean free = wheel.target() < 0;
        if (layout.hits(mx, my, layout.finishLeft(free))) {
            active.finish(active.station, wheel);
            event.setCanceled(true);
        } else if (free && layout.hits(mx, my, layout.matchesLeft())) {
            active.showMatches(active.station, wheel, false);
            event.setCanceled(true);
        }
    }
}
