# GAME BOOSTER PRO

Design v2: calm dark UI (cyan/violet accent), hero RAM ring, metric cards, segmented mode control, redesigned game circle and edge monitor.

Android game booster (Kotlin, ViewBinding, Material 3). Arabic + English, no root, official Android APIs only.

## Open & build
1. Android Studio Hedgehog (2023.1.1) or newer, JDK 17.
2. File > Open > select this folder, wait for Gradle sync (needs internet the first time).
3. Run on a device/emulator with Android 7.0+ (API 24+). Build APK: Build > Build APK(s).

## Features
- Live RAM / CPU (estimated) / battery temperature gauges + thermal state.
- BOOST NOW: asks Android to stop background processes of user apps (never system apps, launcher, keyboard, protected apps).
- Modes: PERFORMANCE, BALANCED (spares recently used apps, needs Usage access), BATTERY SAVER.
- Games list (auto-detected + manual marking) with BOOST & PLAY.
- Game assistant: floating monitor appears when a game opens (needs Usage access), shows stats briefly, then tucks into a draggable edge tab; tap to expand, quick BOOST inside. Hides when you leave the game.
- Boost circle: when a game opens, a big glowing circle (rocket, GAME BOOSTER ACTIVATED, spinning blue/purple rings, particles, 0-100% counter) appears over the game for ~4s while a real boost runs, then shrinks and fades. Can be turned off in the app.
- Setup & permissions card, device info, lifetime boost stats, Quick Settings tile, haptic feedback.
- Network diagnostics: connection type, Wi-Fi signal, TCP latency, jitter, packet loss.
- Own-cache cleaning + shortcut to Android Storage settings.

## Honest limits
- Other apps' FPS and true CPU usage are not readable without root; the app shows screen refresh rate and a CPU estimate.
- Other apps' caches cannot be cleared by apps. Android may restart killed apps.
- No guarantee of higher FPS or lower ping.
