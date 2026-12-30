package com.blackberry.emoji;

public record Style(int mode, int start, int end, int effects) {
    public static final int SLIDE = 1, FADE_IN = 2, FADE_OUT = 4, STILL = 8;
    public static final Style DEFAULT = new Style(0, 0xff365e, 0xffbd65, 7);

    public Style {
        if (mode < 0 || mode > 2) mode = 0;
        start &= 0xffffff;
        end &= 0xffffff;
        effects &= 15;
    }

    public boolean enabled(int bit) { return (effects & bit) != 0; }

    public int color(double fraction) {
        if (mode == 0) return 0xffecd2;
        if (mode == 1) return start;
        double t = Math.clamp(fraction, 0, 1);
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int a = (start >> shift) & 255, b = (end >> shift) & 255;
            result |= (int)Math.round(a + (b - a) * t) << shift;
        }
        return result;
    }

    public double alpha(long elapsed) {
        double in = enabled(FADE_IN) ? elapsed / 180.0 : 1;
        double out = enabled(FADE_OUT) ? (LIFETIME - elapsed) / 420.0 : 1;
        return Math.clamp(Math.min(in, out), 0, 1);
    }

    public static final int LIFETIME = 3200;
    public int offset(long elapsed, int distance) {
        if (!enabled(SLIDE)) return 0;
        double t = 1 - Math.clamp(elapsed / 300.0, 0, 1);
        return (int)Math.round(distance * t * t * (2.35 * t - 1.35));
    }
}
