package pl.spotifylyrics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pobiera zsynchronizowane teksty (format LRC) z darmowego API lrclib.net. */
public final class Lyrics {
    private Lyrics() {}

    private static final Pattern TS = Pattern.compile("\\[(\\d+):(\\d+(?:[.:]\\d+)?)\\]");

    public static List<LyricLine> fetch(String artist, String title, String album, long durationMs) {
        try {
            String a = Http.enc(artist.split(",")[0].trim());
            String t = Http.enc(title);
            int dur = (int) Math.round(durationMs / 1000.0);

            String url = "https://lrclib.net/api/get?artist_name=" + a + "&track_name=" + t
                    + "&album_name=" + Http.enc(album == null ? "" : album) + "&duration=" + dur;
            Http.Response r = Http.get(url, null);
            if (r.code() == 200) {
                List<LyricLine> l = parseObj(JsonParser.parseString(r.body()).getAsJsonObject());
                if (!l.isEmpty()) return l;
            }

            r = Http.get("https://lrclib.net/api/search?track_name=" + t + "&artist_name=" + a, null);
            if (r.code() == 200) {
                JsonArray arr = JsonParser.parseString(r.body()).getAsJsonArray();
                List<LyricLine> fallback = List.of();
                for (JsonElement e : arr) {
                    JsonObject o = e.getAsJsonObject();
                    List<LyricLine> l = parseObj(o);
                    if (l.isEmpty()) continue;
                    double d = o.has("duration") && !o.get("duration").isJsonNull() ? o.get("duration").getAsDouble() : -100;
                    if (Math.abs(d - dur) <= 3) return l;
                    if (fallback.isEmpty()) fallback = l;
                }
                return fallback;
            }
        } catch (Exception e) {
            System.err.println("[SpotifyLyrics] Błąd pobierania tekstu: " + e);
        }
        return List.of();
    }

    private static List<LyricLine> parseObj(JsonObject o) {
        if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) return List.of();
        return parse(o.get("syncedLyrics").getAsString());
    }

    public static List<LyricLine> parse(String lrc) {
        List<LyricLine> out = new ArrayList<>();
        for (String line : lrc.split("\\R")) {
            Matcher m = TS.matcher(line);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                long min = Long.parseLong(m.group(1));
                double sec = Double.parseDouble(m.group(2).replace(':', '.'));
                times.add(min * 60000L + (long) (sec * 1000));
                end = m.end();
            }
            if (times.isEmpty()) continue;
            String text = line.substring(end).replaceAll("<\\d+:\\d+(\\.\\d+)?>", "").trim();
            for (long t : times) out.add(new LyricLine(t, text));
        }
        out.sort(Comparator.comparingLong(LyricLine::timeMs));
        return out;
    }
}
