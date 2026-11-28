package net.mcreator.mythologyolenchik.pottery;

import java.util.Arrays;
import java.util.Comparator;

/** Profile measurements in model pixels, from foot to lip. Keep this order for saved data. */
public enum PotteryForm {
    PLATE(2.0F, 5.45F, 5.7F, 6.15F, 6.7F, 6.9F, 6.9F),
    MAKITRA(5.85F, 4.0F, 4.55F, 5.2F, 5.55F, 5.9F, 6.15F),
    CUP(4.3F, 2.65F, 2.95F, 3.2F, 3.5F, 3.8F, 3.8F),
    MUG(6.6F, 2.8F, 3.15F, 3.15F, 3.15F, 3.2F, 3.2F),
    POT(7.9F, 4.25F, 5.0F, 5.0F, 5.0F, 3.85F, 4.05F),
    JUG(10.65F, 3.65F, 4.35F, 4.35F, 3.85F, 2.25F, 2.5F),
    FLASK(12.1F, 2.75F, 3.35F, 3.35F, 3.25F, 1.7F, 1.75F),
    JAR(11.5F, 5.35F, 6.0F, 6.0F, 6.0F, 4.9F, 4.9F),
    VASE(11.25F, 3.55F, 4.15F, 4.15F, 2.65F, 2.85F, 4.45F),
    CANDLEHOLDER(2.9F, 3.3F, 3.3F, 2.95F, 2.05F, 2.05F, 2.05F);

    public static final PotteryForm[] ALL = values();
    public static final int FREE = -1;
    public static final int GUIDED_MIN = 60, FREE_MIN = 70, TIE = 5, FINISH_STEPS = 5, STEP_TICKS = 7;
    public static final int SIZE = 7;
    static final float CORNER_BEVEL = .92F;
    static final float CANDLE_SEAT_Y = 2.1F;
    private static final float[] BLANK = {4.0F, 2.85F, 4.35F, 4.5F, 4.05F, 2.9F, 2.0F};
    private final float[] profile;

    PotteryForm(float... profile) { this.profile = profile; }
    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
    public float[] profile() { return profile.clone(); }
    public static float[] blank() { return BLANK.clone(); }
    public static boolean valid(int form) { return form >= 0 && form < ALL.length; }
    public static PotteryForm at(int form) { return ALL[valid(form) ? form : 0]; }
    public static float radius(float[] profile, float t) {
        float index = Math.max(0, Math.min(5, t * 5));
        int low = Math.min(4, (int) index);
        return mix(profile[low + 1], profile[low + 2], index - low);
    }

    public int score(float[] shape) {
        if (shape.length != SIZE) return 0;
        float height = Math.abs(shape[0] - profile[0]);
        float widths = 0;
        for (int i = 1; i < SIZE; i++) widths += Math.abs(shape[i] - profile[i]);
        float rim = Math.abs((shape[6] - shape[4]) - (profile[6] - profile[4]));
        float aspect = Math.abs(shape[0] / (shape[3] + 1) - profile[0] / (profile[3] + 1));
        return Math.round(Math.max(0, 100 - height * 5.6F - widths * 4.2F - rim * 4 - aspect * 7));
    }

    public static PotteryForm[] ranked(float[] shape) {
        PotteryForm[] forms = ALL.clone();
        Arrays.sort(forms, Comparator.comparingInt((PotteryForm form) -> form.score(shape)).reversed());
        return forms;
    }

    public static int quality(int score) { return score >= 90 ? 3 : score >= 80 ? 2 : score >= 70 ? 1 : 0; }
    public static float mix(float from, float to, float t) { return from + (to - from) * t; }

    /** A broad thumb stroke affects its anchor and both neighbouring anchors. */
    public static void stroke(float[] shape, int band, float horizontal, float vertical) {
        stroke(shape, band, horizontal, vertical, FREE);
    }

    public static void stroke(float[] shape, int band, float horizontal, float vertical, int pattern) {
        shape[0] = clamp(shape[0] + vertical, 2, 14.6F);
        if (pattern == PLATE.ordinal() && band >= 4 && horizontal != 0) {
            // A plate's wall is too low to work each band separately. Fan the
            // wall out as the player opens the rim, keeping control of its size.
            float rim = clamp(shape[6] + horizontal, 1.35F, 7.35F);
            float strength = Math.min(1, Math.abs(horizontal) * .65F);
            for (int i = 1; i < 6; i++)
                shape[i] = clamp(mix(shape[i], PLATE.profile[i] * rim / PLATE.profile[6], strength), 1.35F, 7.35F);
            shape[6] = rim;
            return;
        }
        for (int i = 1; i < SIZE; i++) {
            int distance = Math.abs(i - band);
            float weight = distance == 0 ? 1 : distance == 1 ? .23F : 0;
            shape[i] = clamp(shape[i] + horizontal * weight, 1.35F, 7.35F);
        }
    }

    public static float ease(float fraction) {
        float t = clamp(fraction, 0, 1);
        return t * t * (3 - 2 * t);
    }

    public static float clamp(float value, float lo, float hi) { return Math.max(lo, Math.min(hi, value)); }
}
