# Wolfy

**Fast Android multi-threaded download manager & ad-blocking media-grabbing browser.**

Wolfy combines multi-threaded downloading, YouTube/playlist extraction, Google Drive direct links, HLS/DASH sniffing, ad & popup blocking, and real in-app BitTorrent downloading (`libtorrent4j`) into a single clean Kotlin + Jetpack Compose app with **14 themes** (9 dark + 5 light).

## Highlights

- **Download Engine (`16x` max per host):** Multi-threaded segmented HTTP/HTTPS downloads with `64 KB` I/O buffers, pre-download free-space check, pause/resume, auto-resume on reconnect, and `Retry Failed`.
- **YouTube & Playlists (up to 4K / 2160p):** Hybrid extractor using `NewPipeExtractor v0.27.0` with native `?range=` `2 MB` chunked parallel downloads (video + audio), `HTTP 403` auto-refresh, and weekly auto-updating `yt-dlp` + FFmpeg fallback.
- **Floating Quick Download Popup:** Share videos, playlists, magnets, or links from any app without switching apps — separate Video & Audio rows, editable filenames, playlist folder name + `Select all`, and 8 save folders.
- **Google Drive 1-Tap Downloads:** Automatically converts public Drive share links to direct download streams and bypasses virus-scan warning HTML.
- **Ad-Blocking Media Browser:** Persistent `FrameLayout` tab host, persistent open non-incognito tabs, cached Speed Dial favicons, fixed long-press menu for links/images, fresh links on refresh, continuous `MutationObserver` + `shadowRoot` overlay killer, and automatic real-title backfill (Dailymotion, Facebook, SPAs).
- **In-App BitTorrent (`libtorrent4j:2.1.0-38`):** Full `arm64-v8a` peer-to-peer downloading for magnet links & `.torrent` files with DHT, live progress/speed/ETA, pause/resume, and auto-stop seeding when finished.
- **Storage & Notifications:** Clean `Downloads/Wolfy/` folder tree (`Videos`, `Music`, `Docs`, `Images`, `Archives`, `APKs`, `Others`), full-width 5-segment progress notification, `Download complete` alerts, and deep-link to the Downloads tab.
- **Customization:** **14 themes** (9 dark OLED + 5 light), theme-aware illustrated vector file-type icons, multi-select bulk actions, and grouped Playlist Folder cards.

## Download

Grab the latest APK from the **[Releases](https://github.com/sayhello512/wolfy/releases)** page.

- **Package:** `com.wolfy.dm.pro`
- **Minimum Android:** 7.0 (`minSdk 24`)
- **Architecture:** `arm64-v8a`

## Documentation

See **[WOLFY_OVERVIEW.md](WOLFY_OVERVIEW.md)** for the full architecture map, engines, and build guide.

## Build from Source

Requires Android SDK (`compileSdk 35`), JDK 17, and Gradle 8.10.2:

```bash
./gradlew assembleDebug
```
