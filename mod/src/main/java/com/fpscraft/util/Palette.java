package com.fpscraft.util;

/** The measured palette from the video UI, as ARGB. */
public final class Palette {
    public static final int BLUE = 0xFF3FA9E8;
    public static final int RED = 0xFFE24B4B;
    public static final int WHITE = 0xFFF4F4F4;
    public static final int YELLOW = 0xFFE8C34A;
    public static final int GREEN = 0xFF57C878;
    public static final int CYAN = 0xFF5FE0E8;
    public static final int OLIVE = 0xFFB8BE5A;
    public static final int DARK = 0xFF101010;
    public static final int BLACK = 0xFF000000;

    public static int panel(int alpha) {
        return (alpha << 24) | 0x101010;
    }

    public static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    public static int scale(int color, float factor) {
        int a = (color >>> 24) & 0xFF;
        int r = Math.min(255, Math.round(((color >> 16) & 0xFF) * factor));
        int g = Math.min(255, Math.round(((color >> 8) & 0xFF) * factor));
        int b = Math.min(255, Math.round((color & 0xFF) * factor));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private Palette() {
    }
}
