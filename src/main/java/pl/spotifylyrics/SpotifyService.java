package pl.spotifylyrics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Odpytuje Spotify co ~2 s o aktualny utwór; pozycję między odpytaniami liczy lokalnie. */
public final class SpotifyService {
    private SpotifyService() {}

    public static final class Track {
        public final String id, title, artist, album;
        public final long durationMs;
        public volatile long progressMs;
        public volatile long pollNanos;
        public volatile boolean playing;
        public volatile List<LyricLine> lyrics = List.of();
        /** 0 = ładowanie, 1 = jest tekst, 2 = brak tekstu */
        public volatile int lyricsState = 0;

        Track(String id, String title, String artist, String album, long durationMs) {
            this.id = id;
            this.title = title;
            this.artist = artist;
            this.album = album;
            this.durationMs = durationMs;
        }

        public long position() {
            long p = progressMs;
            if (playing) p += (System.nanoTime() - pollNanos) / 1_000_000L;
            return Math.max(0, Math.min(p, durationMs));
        }
    }

    public static volatile Track track;
    public static volatile String status = "Nie połączono ze Spotify (klawisz K)";
    private static volatile long backoffUntil;
    private static ExecutorService lyricsExec;

    public static void start() {
        ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "SpotifyLyrics-Poller");
            t.setDaemon(true);
            return t;
        });
        lyricsExec = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "SpotifyLyrics-Lyrics");
            t.setDaemon(true);
            return t;
        });
        exec.scheduleWithFixedDelay(() -> {
            try {
                poll();
            } catch (Throwable e) {
                status = "Błąd: " + e.getMessage();
            }
        }, 1, 2, TimeUnit.SECONDS);
    }

    private static String str(JsonObject o, String key, String def) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : def;
    }

    private static void poll() throws Exception {
        if (!Config.get().enabled) return;
        if (System.currentTimeMillis() < backoffUntil) return;
        if (!Auth.connected()) {
            track = null;
            if (!status.startsWith("Dokończ") && !status.startsWith("Błąd") && !status.startsWith("Sesja")
                    && !status.startsWith("Wpisz") && !status.startsWith("Logowanie") && !status.startsWith("Spotify"))
                status = "Nie połączono ze Spotify (klawisz K)";
            return;
        }
        String tok = Auth.token();
        if (tok == null) return;

        long t0 = System.nanoTime();
        Http.Response r = Http.get("https://api.spotify.com/v1/me/player/currently-playing?additional_types=track,episode",
                Map.of("Authorization", "Bearer " + tok));
        long pollNanos = (t0 + System.nanoTime()) / 2;

        switch (r.code()) {
            case 200 -> {}
            case 204 -> { track = null; status = "Połączono ✔ - nic teraz nie gra"; return; }
            case 401 -> { Auth.invalidate(); return; }
            case 429 -> { backoffUntil = System.currentTimeMillis() + Math.max(r.retryAfter(), 5) * 1000L; return; }
            default -> { status = "Błąd Spotify (" + r.code() + ")"; return; }
        }

        JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
        if (!o.has("item") || o.get("item").isJsonNull()) {
            track = null;
            status = "Połączono ✔ - reklama lub brak danych";
            return;
        }
        JsonObject item = o.getAsJsonObject("item");
        String type = str(item, "type", "track");
        String title = str(item, "name", "?");
        String artist = "";
        if (item.has("artists") && item.get("artists").isJsonArray()) {
            StringBuilder sb = new StringBuilder();
            JsonArray arr = item.getAsJsonArray("artists");
            for (JsonElement e : arr) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(str(e.getAsJsonObject(), "name", ""));
            }
            artist = sb.toString();
        } else if (item.has("show") && item.get("show").isJsonObject()) {
            artist = str(item.getAsJsonObject("show"), "name", "");
        }
        String album = item.has("album") && item.get("album").isJsonObject()
                ? str(item.getAsJsonObject("album"), "name", "") : "";
        long duration = item.has("duration_ms") ? item.get("duration_ms").getAsLong() : 0;
        String id = str(item, "id", title + "|" + artist);
        long progress = o.has("progress_ms") && !o.get("progress_ms").isJsonNull() ? o.get("progress_ms").getAsLong() : 0;
        boolean playing = o.has("is_playing") && o.get("is_playing").getAsBoolean();

        status = "Połączono ✔";
        Track cur = track;
        if (cur == null || !cur.id.equals(id)) {
            Track n = new Track(id, title, artist, album, duration);
            n.progressMs = progress;
            n.pollNanos = pollNanos;
            n.playing = playing;
            track = n;
            if ("track".equals(type)) fetchLyrics(n);
            else n.lyricsState = 2;
        } else {
            cur.progressMs = progress;
            cur.pollNanos = pollNanos;
            cur.playing = playing;
        }
    }

    private static void fetchLyrics(Track t) {
        lyricsExec.submit(() -> {
            List<LyricLine> l = Lyrics.fetch(t.artist, t.title, t.album, t.durationMs);
            t.lyrics = l;
            t.lyricsState = l.isEmpty() ? 2 : 1;
        });
    }
}
