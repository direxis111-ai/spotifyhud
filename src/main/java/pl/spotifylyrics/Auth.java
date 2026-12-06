package pl.spotifylyrics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/** Logowanie do Spotify (OAuth Authorization Code + PKCE, bez client secret). */
public final class Auth {
    private Auth() {}

    public static final int PORT = 8888;
    public static final String REDIRECT = "http://127.0.0.1:" + PORT + "/callback";
    private static final String TOKEN_URL = "https://accounts.spotify.com/api/token";

    private static String accessToken;
    private static long expiresAtMs;
    private static volatile boolean loginRunning;

    public static boolean connected() {
        return !Config.get().refreshToken.isEmpty();
    }

    public static synchronized void invalidate() {
        accessToken = null;
    }

    /** Zwraca ważny access token albo null. Wywoływane z wątku pollera. */
    public static synchronized String token() {
        long now = System.currentTimeMillis();
        if (accessToken != null && now < expiresAtMs - 60_000) return accessToken;
        Config cfg = Config.get();
        if (cfg.refreshToken.isEmpty() || cfg.clientId.isBlank()) return null;
        try {
            Http.Response r = Http.postForm(TOKEN_URL, Map.of(
                    "grant_type", "refresh_token",
                    "refresh_token", cfg.refreshToken,
                    "client_id", cfg.clientId.trim()));
            if (r.code() != 200) {
                accessToken = null;
                if (r.code() == 400 || r.code() == 401) {
                    cfg.refreshToken = "";
                    Config.save();
                    SpotifyService.status = "Sesja wygasła - połącz ponownie (klawisz K)";
                } else {
                    SpotifyService.status = "Błąd odświeżania tokenu (" + r.code() + ")";
                }
                return null;
            }
            applyTokens(JsonParser.parseString(r.body()).getAsJsonObject());
            return accessToken;
        } catch (Exception e) {
            SpotifyService.status = "Brak połączenia z internetem?";
            return null;
        }
    }

    private static void applyTokens(JsonObject o) {
        accessToken = o.get("access_token").getAsString();
        expiresAtMs = System.currentTimeMillis() + o.get("expires_in").getAsLong() * 1000L;
        if (o.has("refresh_token") && !o.get("refresh_token").isJsonNull()) {
            Config.get().refreshToken = o.get("refresh_token").getAsString();
            Config.save();
        }
    }

    public static void startLogin() {
        if (loginRunning) return;
        String clientId = Config.get().clientId.trim();
        if (clientId.isEmpty()) {
            SpotifyService.status = "Wpisz Client ID aplikacji ze Spotify";
            return;
        }
        loginRunning = true;
        Thread t = new Thread(() -> {
            try {
                login(clientId);
            } catch (Exception e) {
                SpotifyService.status = "Błąd logowania: " + e.getMessage();
            } finally {
                loginRunning = false;
            }
        }, "SpotifyLyrics-Login");
        t.setDaemon(true);
        t.start();
    }

    private static String b64(byte[] b) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static void login(String clientId) throws Exception {
        SecureRandom rnd = new SecureRandom();
        byte[] vb = new byte[48];
        rnd.nextBytes(vb);
        String verifier = b64(vb);
        String challenge = b64(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
        byte[] sb = new byte[12];
        rnd.nextBytes(sb);
        String state = b64(sb);

        String url = "https://accounts.spotify.com/authorize?client_id=" + Http.enc(clientId)
                + "&response_type=code&redirect_uri=" + Http.enc(REDIRECT)
                + "&code_challenge_method=S256&code_challenge=" + challenge
                + "&state=" + state
                + "&scope=" + Http.enc("user-read-currently-playing user-read-playback-state");

        String code = null;
        try (ServerSocket ss = new ServerSocket(PORT, 1, InetAddress.getByName("127.0.0.1"))) {
            ss.setSoTimeout(2000);
            SpotifyService.status = "Dokończ logowanie w przeglądarce...";
            MinecraftClient mc = MinecraftClient.getInstance();
            mc.execute(() -> mc.keyboard.setClipboard(url)); // link też ląduje w schowku
            Util.getOperatingSystem().open(URI.create(url));

            long deadline = System.currentTimeMillis() + 180_000;
            while (code == null && System.currentTimeMillis() < deadline) {
                try (Socket s = ss.accept()) {
                    s.setSoTimeout(3000);
                    BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                    String req = in.readLine();
                    if (req == null || !req.startsWith("GET /callback")) {
                        s.getOutputStream().write("HTTP/1.1 404 Not Found\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.UTF_8));
                        continue;
                    }
                    Map<String, String> q = query(req);
                    String msg;
                    if (q.containsKey("code") && state.equals(q.get("state"))) {
                        code = q.get("code");
                        msg = "Gotowe! Mozesz wrocic do Minecrafta.";
                    } else {
                        msg = "Blad logowania: " + q.getOrDefault("error", "nieprawidlowa odpowiedz");
                    }
                    String html = "<html><head><meta charset=utf-8></head><body style=\"font-family:sans-serif;background:#121212;color:#fff;text-align:center;padding-top:80px\"><h2>" + msg + "</h2></body></html>";
                    byte[] body = html.getBytes(StandardCharsets.UTF_8);
                    s.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nConnection: close\r\nContent-Length: " + body.length + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
                    s.getOutputStream().write(body);
                    s.getOutputStream().flush();
                } catch (SocketTimeoutException ignored) {
                }
            }
        }
        if (code == null) {
            SpotifyService.status = "Logowanie anulowane lub przekroczono czas";
            return;
        }

        Http.Response r = Http.postForm(TOKEN_URL, Map.of(
                "grant_type", "authorization_code",
                "code", code,
                "redirect_uri", REDIRECT,
                "client_id", clientId,
                "code_verifier", verifier));
        if (r.code() != 200) {
            SpotifyService.status = "Spotify odrzucił logowanie (" + r.code() + ")";
            return;
        }
        synchronized (Auth.class) {
            applyTokens(JsonParser.parseString(r.body()).getAsJsonObject());
        }
        SpotifyService.status = "Połączono ze Spotify ✔";
    }

    private static Map<String, String> query(String requestLine) {
        Map<String, String> m = new HashMap<>();
        int q = requestLine.indexOf('?');
        if (q < 0) return m;
        String qs = requestLine.substring(q + 1);
        int sp = qs.indexOf(' ');
        if (sp >= 0) qs = qs.substring(0, sp);
        for (String pair : qs.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0) m.put(URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8),
                    URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
        }
        return m;
    }
}
