# Lyrics Zymu Custom (Fabric 1.21.11 / Java 21)

Modified client-side Fabric mod (`Dev.lyricszymu`) for **Minecraft 1.21.11** (Java 21, `fabric-loader >= 0.17.0`).

## Features Included
1. **Native YouTube Music Account Login & Playback (`Dev.lyricszymu.music`)**
   - Direct account authentication via session cookies (`SAPISID` / `__Secure-3PAPISID` + `SAPISIDHASH`) to fetch your personal Liked Music & library tracks.
   - Native **Shuffle**, **Next Track**, **Previous Track**, and real-time **LRCLIB** synced lyrics HUD overlay.
2. **Separated Photo & Screenshot Gallery (`Dev.lyricszymu.gallery`)**
   - Dedicated `Photos` folder (`<gameDir>/lyricszymu/gallery/photos`) separated from `Screenshots` (`<gameDir>/screenshots` & `<gameDir>/lyricszymu/gallery/screenshots`).
   - Bounded LRU native texture cache (max 16 textures in memory) for smooth performance on mobile launchers (Zalith Launcher 2 / PojavLauncher).
3. **Full In-Game Minecraft Wikipedia (`Dev.lyricszymu.wiki`)**
   - Queries official MediaWiki API (`minecraft.wiki` & `id.minecraft.wiki` toggleable in-game) with local JSON offline caching.
4. **Clean Build & GitHub Actions Ready**
   - All Pro-license checks, paywalls, Streamer Mode toggles, and unused bloat have been removed.
   - Includes `.github/workflows/build.yml` to automatically compile the `.jar` mod artifact on GitHub Actions upon pushing.

## Default Keybinds
- `J` — Open Tablet Dashboard (`YouTube Music`, `Gallery`, `Minecraft Wiki`)
- `N` — Next Track
- `M` — Toggle Shuffle
