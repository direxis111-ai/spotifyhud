package pl.spotifylyrics;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Ustawienia zapisywane w config/spotifylyrics.json (można edytować ręcznie). */
public class Config {
    public String clientId = "";
    public String refreshToken = "";
    public boolean enabled = true;
    public boolean showLyrics = true;
    public String theme = "Niebieski";
    public int x = 8;
    public int y = 8;
    public float scale = 1.0f;
    /** Przesunięcie tekstu w ms (dodatnie = tekst wcześniej). */
    public int lyricsOffsetMs = 0;

    // Motyw "Własny" - kolory w formacie #AARRGGBB albo #RRGGBB
    public String customBg = "#E6101820";
    public String customBorder = "#FF00E5A0";
    public String customAccent = "#FF00E5A0";
    public String customText = "#FFFFFFFF";
    public String customDim = "#FF8899AA";

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Config instance = new Config();

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("spotifylyrics.json");
    }

    public static Config get() {
        return instance;
    }

    public static void load() {
        try {
            Path p = path();
            if (Files.exists(p)) {
                Config c = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), Config.class);
                if (c != null) instance = c;
            }
        } catch (Exception e) {
            System.err.println("[SpotifyLyrics] Nie można wczytać configu: " + e);
        }
        save();
    }

    public static synchronized void save() {
        try {
            Files.writeString(path(), GSON.toJson(instance), StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[SpotifyLyrics] Nie można zapisać configu: " + e);
        }
    }
}
