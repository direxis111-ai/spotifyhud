package pl.spotifylyrics;

import java.util.ArrayList;
import java.util.List;

/** Kolory w formacie ARGB. */
public record Theme(String name, int bg, int border, int accent, int text, int dim) {

    private static final List<Theme> BUILT_IN = List.of(
            new Theme("Niebieski",    0xE60B1B33, 0xFF1E88E5, 0xFF4FC3F7, 0xFFFFFFFF, 0xFF7FA6C9),
            new Theme("Pomarańczowy", 0xE62B140A, 0xFFFF7A18, 0xFFFFA24C, 0xFFFFF3E6, 0xFFC99A74),
            new Theme("Spotify",      0xE6121212, 0xFF1DB954, 0xFF1ED760, 0xFFFFFFFF, 0xFF9AA39D),
            new Theme("Fiolet",       0xE61A0B2E, 0xFFB44CFF, 0xFFE040FB, 0xFFFFFFFF, 0xFFA98BD1),
            new Theme("Różowy",       0xE62E1020, 0xFFFF6FA5, 0xFFFF9EC4, 0xFFFFF0F6, 0xFFD08AA8),
            new Theme("Czerwony",     0xE6260808, 0xFFFF3B30, 0xFFFF6B5E, 0xFFFFFFFF, 0xFFC98B86),
            new Theme("Midnight",     0xF0101010, 0xFF3A3A3A, 0xFFFFFFFF, 0xFFEEEEEE, 0xFF888888),
            new Theme("Szkło",        0x70000000, 0x80FFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFCCCCCC)
    );

    public static List<Theme> all() {
        List<Theme> l = new ArrayList<>(BUILT_IN);
        Config c = Config.get();
        l.add(new Theme("Własny",
                parse(c.customBg, 0xE6101820), parse(c.customBorder, 0xFF00E5A0),
                parse(c.customAccent, 0xFF00E5A0), parse(c.customText, 0xFFFFFFFF),
                parse(c.customDim, 0xFF8899AA)));
        return l;
    }

    public static Theme byName(String name) {
        for (Theme t : all()) if (t.name().equals(name)) return t;
        return BUILT_IN.get(0);
    }

    private static int parse(String s, int fallback) {
        try {
            String h = s.trim().replace("#", "");
            long v = Long.parseLong(h, 16);
            if (h.length() <= 6) v |= 0xFF000000L;
            return (int) v;
        } catch (Exception e) {
            return fallback;
        }
    }
}
