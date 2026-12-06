# Spotify Lyrics HUD (Fabric 1.21.4)

Mod kliencki pokazujący w grze aktualną piosenkę ze Spotify oraz **zsynchronizowany tekst**
w zaokrąglonym okienku. Ma GUI z motywami kolorystycznymi (niebieski, pomarańczowy, Spotify,
fiolet, różowy, czerwony, midnight, szkło + własny).

## Budowanie
**Na GitHubie:** wrzuć repo -> zakładka *Actions* -> workflow `build` -> w artefaktach pobierz `.jar`.
**Lokalnie:** Java 21 + Gradle 8.11 -> `gradle build` -> `build/libs/spotify-lyrics-hud-1.0.0.jar`.
(Opcjonalnie wygeneruj wrappera: `gradle wrapper --gradle-version 8.11.1`.)

## Instalacja
Fabric Loader 0.16+, **Fabric API** dla 1.21.4, wrzuć jar do `mods/`.

## Konfiguracja Spotify (raz)
1. https://developer.spotify.com/dashboard -> *Create app*.
2. *Redirect URI*: `http://127.0.0.1:8888/callback`
3. Zaznacz *Web API*. Skopiuj **Client ID**.
4. W grze naciśnij **K** -> wklej Client ID -> *Połącz ze Spotify* -> zaloguj się w przeglądarce.

Tekst piosenek pochodzi z darmowego https://lrclib.net (nie wszystkie utwory mają tekst).
Jeśli tekst jest przesunięty - popraw "Synchro" w GUI (klik na środkowy przycisk = reset).

## Edycja
- Ustawienia: `config/spotifylyrics.json` (m.in. kolory motywu "Własny": `customBg`, `customBorder`, ...).
- Nowe motywy: `Theme.java` (lista `BUILT_IN`).
- Wygląd okienka: `Hud.java`, zaokrąglenia: `Rounded.java`.
