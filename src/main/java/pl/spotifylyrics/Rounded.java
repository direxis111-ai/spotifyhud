package pl.spotifylyrics;

import net.minecraft.client.gui.DrawContext;

/** Rysowanie zaokrąglonych prostokątów za pomocą DrawContext.fill. */
public final class Rounded {
    private Rounded() {}

    private static int inset(int i, int r) {
        double dy = r - i - 0.5;
        return (int) Math.round(r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    public static void fill(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            int o = inset(i, r);
            c.fill(x + o, y + i, x + w - o, y + i + 1, color);
            c.fill(x + o, y + h - 1 - i, x + w - o, y + h - i, color);
        }
        c.fill(x, y + r, x + w, y + h - r, color);
    }

    public static void box(DrawContext c, int x, int y, int w, int h, int r, int bg, int border) {
        r = Math.min(r, Math.min(w, h) / 2);
        for (int i = 0; i < r; i++) {
            int o = inset(i, r);
            if (i == 0) {
                c.fill(x + o, y, x + w - o, y + 1, border);
                c.fill(x + o, y + h - 1, x + w - o, y + h, border);
                continue;
            }
            int bw = Math.max(1, inset(i - 1, r) - o);
            int[] rows = {y + i, y + h - 1 - i};
            for (int ry : rows) {
                c.fill(x + o, ry, x + o + bw, ry + 1, border);
                c.fill(x + w - o - bw, ry, x + w - o, ry + 1, border);
                c.fill(x + o + bw, ry, x + w - o - bw, ry + 1, bg);
            }
        }
        c.fill(x, y + r, x + 1, y + h - r, border);
        c.fill(x + w - 1, y + r, x + w, y + h - r, border);
        c.fill(x + 1, y + r, x + w - 1, y + h - r, bg);
    }
}
