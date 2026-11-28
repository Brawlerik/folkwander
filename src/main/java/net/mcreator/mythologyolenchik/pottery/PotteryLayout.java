package net.mcreator.mythologyolenchik.pottery;

/** Positions in model pixels for the north-facing wheel. The asset baker uses the same measurements. */
final class PotteryLayout {
    static final float WHEEL_X = 8.0F;
    static final float WHEEL_Z = 10.5F;
    static final float WORK_Y = 13.0F;
    static final float CLAY_SCALE = 0.60F;
    static final float BOOK_X = 10.1F;
    static final float BOOK_Y = 10.5F;
    static final float BOOK_Z = 3.25F;
    static final float BOOK_SCALE = 0.78F;
    static final float GUIDED_ANGLE = (float)(Math.PI / 4);

    static float rotation(long time, float partial) {
        return ((time % 6000) + partial) * .10471976F;
    }

    static float surfaceHeight(float[] profile, float eyeX, float eyeY, float eyeZ, float pointerX, float pointerY, float angle) {
        if (eyeZ >= -10) return Float.NaN;
        float sin = (float)Math.sin(angle), cos = (float)Math.cos(angle);
        for (float z = -11; z <= 11; z += .125F) {
            if (z <= eyeZ) continue;
            float depth = (z - eyeZ) / -eyeZ;
            float y = PotteryForm.mix(eyeY, pointerY, depth);
            if (y < -.28F || y > profile[0] + .35F) continue;
            float x = PotteryForm.mix(eyeX, pointerX, depth);
            float a = Math.abs(x * cos - z * sin), b = Math.abs(z * cos + x * sin);
            float radius = PotteryForm.radius(profile, y / profile[0]) + .3F;
            if (Math.max(a, b) <= radius && a + b <= (1 + PotteryForm.CORNER_BEVEL) * radius)
                return PotteryForm.clamp(y, 0, profile[0]);
        }
        return Float.NaN;
    }

    private PotteryLayout() {}
}
