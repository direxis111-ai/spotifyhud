package pl.spotifylyrics;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class SettingsScreen extends Screen {
    private final Screen parent;
    private ButtonWidget modBtn, lyrBtn, scaleBtn, offsetBtn;
    private final List<ButtonWidget> themeBtns = new ArrayList<>();
    private boolean dragging;
    private double grabX, grabY;
    private int colX;

    public SettingsScreen(Screen parent) {
        super(Text.literal("Spotify Lyrics HUD"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        Config cfg = Config.get();
        int w = 220;
        colX = this.width - w - 12;
        int x = colX;

        TextFieldWidget field = new TextFieldWidget(this.textRenderer, x, 24, w, 20, Text.literal("Client ID"));
        field.setMaxLength(64);
        field.setText(cfg.clientId);
        field.setChangedListener(s -> cfg.clientId = s.trim());
        addDrawableChild(field);

        addDrawableChild(ButtonWidget.builder(Text.literal("Połącz ze Spotify"), b -> {
            Config.save();
            Auth.startLogin();
        }).dimensions(x, 46, w, 20).build());

        modBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            cfg.enabled = !cfg.enabled;
            refresh();
        }).dimensions(x, 68, 108, 20).build());

        lyrBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            cfg.showLyrics = !cfg.showLyrics;
            refresh();
        }).dimensions(x + 112, 68, 108, 20).build());

        themeBtns.clear();
        List<Theme> themes = Theme.all();
        for (int i = 0; i < themes.size(); i++) {
            Theme th = themes.get(i);
            int bx = x + (i % 2) * 112;
            int by = 102 + (i / 2) * 22;
            themeBtns.add(addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
                cfg.theme = th.name();
                refresh();
            }).dimensions(bx, by, 108, 20).build()));
        }

        int rowY = 102 + ((themes.size() + 1) / 2) * 22 + 4;

        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            cfg.scale = Math.max(0.5f, Math.round((cfg.scale - 0.1f) * 10) / 10f);
            refresh();
        }).dimensions(x, rowY, 30, 20).build());
        scaleBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            cfg.scale = 1.0f;
            refresh();
        }).dimensions(x + 32, rowY, 156, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            cfg.scale = Math.min(2.0f, Math.round((cfg.scale + 0.1f) * 10) / 10f);
            refresh();
        }).dimensions(x + 190, rowY, 30, 20).build());

        rowY += 22;
        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            cfg.lyricsOffsetMs = Math.max(-5000, cfg.lyricsOffsetMs - 100);
            refresh();
        }).dimensions(x, rowY, 30, 20).build());
        offsetBtn = addDrawableChild(ButtonWidget.builder(Text.empty(), b -> {
            cfg.lyricsOffsetMs = 0;
            refresh();
        }).dimensions(x + 32, rowY, 156, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            cfg.lyricsOffsetMs = Math.min(5000, cfg.lyricsOffsetMs + 100);
            refresh();
        }).dimensions(x + 190, rowY, 30, 20).build());

        rowY += 26;
        addDrawableChild(ButtonWidget.builder(Text.literal("Gotowe"), b -> close())
                .dimensions(x, rowY, w, 20).build());

        refresh();
    }

    private void refresh() {
        Config cfg = Config.get();
        modBtn.setMessage(Text.literal("Mod: " + (cfg.enabled ? "WŁ" : "WYŁ")));
        lyrBtn.setMessage(Text.literal("Tekst: " + (cfg.showLyrics ? "WŁ" : "WYŁ")));
        scaleBtn.setMessage(Text.literal("Rozmiar: " + Math.round(cfg.scale * 100) + "% (klik = reset)"));
        offsetBtn.setMessage(Text.literal("Synchro: " + cfg.lyricsOffsetMs + " ms"));
        List<Theme> themes = Theme.all();
        for (int i = 0; i < themeBtns.size() && i < themes.size(); i++) {
            Theme th = themes.get(i);
            String label = (th.name().equals(cfg.theme) ? "▶ " : "") + th.name();
            themeBtns.get(i).setMessage(Text.literal(label).styled(s -> s.withColor(th.accent() & 0xFFFFFF)));
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        ctx.drawTextWithShadow(this.textRenderer, "Spotify Client ID:", colX, 12, 0xFFFFFFFF);
        ctx.drawTextWithShadow(this.textRenderer, "Motyw:", colX, 92, 0xFFFFFFFF);
        ctx.drawTextWithShadow(this.textRenderer, "Przeciągnij okienko myszką, żeby zmienić jego pozycję",
                12, this.height - 28, 0xFFAAAAAA);
        ctx.drawTextWithShadow(this.textRenderer, SpotifyService.status, 12, this.height - 16, 0xFFFFFFFF);
        Hud.render(ctx, true);
    }

    private boolean overHud(double mx, double my) {
        Config c = Config.get();
        return mx >= c.x && mx <= c.x + Hud.boxW(c) && my >= c.y && my <= c.y + Hud.boxH(c);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && overHud(mouseX, mouseY)) {
            dragging = true;
            grabX = mouseX - Config.get().x;
            grabY = mouseY - Config.get().y;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (dragging) {
            Config c = Config.get();
            c.x = (int) Math.max(0, Math.min(this.width - Hud.boxW(c), mouseX - grabX));
            c.y = (int) Math.max(0, Math.min(this.height - Hud.boxH(c), mouseY - grabY));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging) {
            dragging = false;
            Config.save();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void close() {
        Config.save();
        this.client.setScreen(parent);
    }
}
