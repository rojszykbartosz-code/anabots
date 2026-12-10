# AnaBoty

Multi-bot client do Minecrafta **1.21.4** (Fabric).

Menu: klawisz **X**.

## Funkcje

- Do **300** botów, kolejka join + jitter
- Hasło `/login` `/register` + auto-captcha (kody, nawiasy, proste działania)
- Formacje: brak / szereg / kolejka / koło
- Auto-follow, auto-reconnect, anti-AFK
- Auto `/afk` po 60 s + strefa AFK (komenda / warp)
- Masowe komendy (`/spawn`, `/home`, `/warp afk`…)
- Proxy **SOCKS5** (lista IP, rotacja)
- Status botów w GUI, niebieski motyw, 3 profile
- Limit FPS logiki botów (domyślnie 15)
- Powiadomienia o kick/ban

## Wymagania

- Minecraft 1.21.4
- Fabric Loader ≥ 0.16
- Fabric API
- Java 21+

## Build (JAR)

```bash
./gradlew build
```

Gotowy mod: `build/libs/anaboty-1.3.1.jar` → wrzuć do `mods/`.

> Źródła używają nazw **intermediary** (`class_304` itd.).  
> Jeśli Loom ma problem z mapowaniami, przełącz w `build.gradle` na Yarn i zrób migrate mappings w IDE.

## Konfiguracja

Plik: `.minecraft/config/anaboty.txt` (tworzy się automatycznie).

## Licencja

MIT
