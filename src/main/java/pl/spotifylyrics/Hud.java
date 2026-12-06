package pl.spotifylyrics;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

/** Rysuje okienko z piosenką i tekstem. Rozmiar bazowy 190 px, skalowany ustawieniem "scale". */
public final class Hud {
    private Hud() {}

    public static final int W = 190;

    private static final List<LyricLine> DEMO = List.of(
            new LyricLine(0, "To jest przykładowy tekst piosenki"),
            new LyricLine(4000, "Tak będą wyglądać linijki w grze"),
            new LyricLine(8000, "Przeciągnij okienko myszką, żeby je przesunąć"),
            new LyricLine(12000, "Zmień motyw przyciskami po prawej"));

    public static int baseHeight(Config c) {
        return c.showLyrics ? 92 : 38;
    }

    public static int boxW(Config c) {
        return Math.round(W * c.scale);
    }

    public static int boxH(Config c) {
        return Math.round(baseHeight(c) * c.scale);
    }

    public static void renderHud(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.options.hudHidden || mc.currentScreen instanceof SettingsScreen) return;
        if (!Config.get().enabled) return;
        render(ctx, false);
    }

    private static String fit(TextRenderer tr, String s, int max) {
        if (tr.getWidth(s) <= max) return s;
        return tr.trimToWidth(s, max - tr.getWidth("…")) + "…";
    }

    private static void centered(DrawContext ctx, TextRenderer tr, String s, int y, int color) {
        ctx.drawText(tr, s, (W - tr.getWidth(s)) / 2, y, color, false);
    }

    private static String clean(String s) {
        return s == null || s.isBlank() ? "♪" : s;
    }

    public static void render(DrawContext ctx, boolean preview) {
        Config cfg = Config.get();
        Theme th = Theme.byName(cfg.theme);
        SpotifyService.Track t = SpotifyService.track;

        String title, artist;
        long pos, dur;
        boolean playing;
        List<LyricLine> lines;
        int lstate;
        if (t != null) {
            title = t.title;
            artist = t.artist;
            pos = t.position();
            dur = t.durationMs;
            playing = t.playing;
            lines = t.lyrics;
            lstate = t.lyricsState;
        } else if (preview) {
            title = "Przykładowa piosenka";
            artist = "Wykonawca";
            dur = 16000;
            pos = System.currentTimeMillis() % 16000;
            playing = true;
            lines = DEMO;
            lstate = 1;
        } else {
            return;
        }

        long p = pos + cfg.lyricsOffsetMs;
        int idx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs() <= p) idx = i;
            else break;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        int h = baseHeight(cfg);

        MatrixStack m = ctx.getMatrices();
        m.push();
        m.translate(cfg.x, cfg.y, 0f);
        m.scale(cfg.scale, cfg.scale, 1f);

        Rounded.box(ctx, 0, 0, W, h, 8, th.bg(), th.border());

        ctx.drawText(tr, "♫", 8, 12, th.accent(), false);
        ctx.drawText(tr, fit(tr, title, W - 34), 22, 7, th.text(), true);
        ctx.drawText(tr, fit(tr, artist + (playing ? "" : "  (pauza)"), W - 34), 22, 18, th.dim(), false);

        int bx = 8, by = 31, bw = W - 16;
        Rounded.fill(ctx, bx, by, bw, 3, 1, (th.border() & 0x00FFFFFF) | 0x66000000);
        int filled = dur > 0 ? (int) (bw * Math.min(1.0, (double) pos / dur)) : 0;
        if (filled >= 2) Rounded.fill(ctx, bx, by, filled, 3, 1, th.accent());

        if (cfg.showLyrics) {
            ctx.fill(10, 37, W - 10, 38, (th.border() & 0x00FFFFFF) | 0x55000000);
            int ly = 42;
            if (lstate == 0) {
                centered(ctx, tr, "Ładowanie tekstu...", ly + 22, th.dim());
            } else if (lstate == 2 || lines.isEmpty()) {
                centered(ctx, tr, "Brak zsynchronizowanego tekstu", ly + 22, th.dim());
            } else {
                String prev = idx - 1 >= 0 ? clean(lines.get(idx - 1).text()) : "";
                String cur = idx >= 0 ? clean(lines.get(idx).text()) : "♪";
                String next = idx + 1 < lines.size() ? clean(lines.get(idx + 1).text()) : "";

                centered(ctx, tr, fit(tr, prev, W - 20), ly, th.dim());

                List<OrderedText> wrapped = tr.wrapLines(Text.literal(cur), W - 20);
                int n = Math.min(2, wrapped.size());
                int cy = ly + 12 + (n == 1 ? 5 : 0);
                for (int i = 0; i < n; i++) {
                    OrderedText ot = wrapped.get(i);
                    ctx.drawText(tr, ot, (W - tr.getWidth(ot)) / 2, cy + i * 10, th.accent(), true);
                }

                centered(ctx, tr, fit(tr, next, W - 20), ly + 34, th.dim());
            }
        }
        m.pop();
    }
}
