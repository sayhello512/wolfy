# Wolfy — Complete App Overview & Technical Guide

**Package ID:** `com.wolfy.dm.pro`  
**Version:** `0.6.0-ytdlp` (`versionCode = 9`)  
**Platform:** Android (minSdk `24` / Android 7.0, targetSdk `35` / Android 15, `arm64-v8a`)  
**Project Folder:** `E:\wolfy\Wolfy-latest`  
**Latest Built APK:** `E:\wolfy\Wolfy-latest.apk` (also at `Wolfy-latest\app\build\outputs\apk\debug\app-debug.apk`)

---

## 1. What Wolfy Is
**Wolfy** is an all-in-one Android **download manager + ad-blocking media-grabbing browser** designed to merge the strengths of **1DM** and **SnapTube** into a single clean, ad-free app with **14 customizable themes** (9 dark + 5 light).

It supports:
- Direct multi-threaded HTTP/HTTPS downloads (up to `16x` connections per host)
- **YouTube** videos (up to **4K / 2160p**), Shorts, Audio (`M4A`), and **Playlists** (saved as a grouped folder or separate files)
- **1-tap Google Drive** direct downloads (auto-bypasses virus-scan warning HTML for public files)
- **Dailymotion, Facebook, TikTok, Vimeo, Instagram, X/Twitter** and general web video streams
- **HLS (`.m3u8`)** adaptive video playlists (including AES-128 decryption & fMP4 `init.mp4`) and **DASH (`.mpd`)** direct streams
- **Companion subtitles** (`.vtt` / `.srt`, converted cleanly to `.srt`)
- **Torrents / Magnet links** (real in-app BitTorrent downloading via **`libtorrent4j:2.1.0-38`** + pure-Kotlin opaque `magnet:?` & `.torrent` metadata parser)
- **Floating Share Popup (`Wolfy Quick Download`)** so sharing from YouTube/Facebook/other apps opens an overlay picker without switching apps

---

## 2. Folder Contents (`E:\wolfy`)
- `Wolfy-latest/` — Complete latest Android Studio / Gradle source project (Kotlin + Jetpack Compose + Material 3)
- `Wolfy-latest.apk` — Latest compiled & verified debug APK (`com.wolfy.dm.pro`)
- `WOLFY_OVERVIEW.md` — This complete reference document

---

## 3. Core Architecture & How It Works

### High-Level Stack
- **UI:** Kotlin + Jetpack Compose + Material 3 (`MainActivity.kt`, `SharePopupActivity.kt`)
- **State & Storage:** `WolfyViewModel.kt` + `BrowserStore.kt` (`SharedPreferences` JSON persistence for downloads, settings, bookmarks, history, extensions, shield whitelist, and open non-incognito browser tabs)
- **Networking:** Shared `OkHttpClient` (`maxRequests = 64`, `maxRequestsPerHost = 16`, 24-connection pool, `64 KB` I/O buffers) + dedicated fast-fail `probeClient` (`5s` connect / `6s` read / `9s` call timeout)
- **Background Service:** `DownloadService.kt` (Android foreground service with user-toggleable live progress/speed/ETA notification popup)

### Key Files Map
| File | Responsibility |
| --- | --- |
| `app/src/main/java/com/example/MainActivity.kt` | Main 4-tab Compose shell (`Home`, `Browser`, `Downloads`, `Settings`) & navigation |
| `app/src/main/java/com/example/SharePopupActivity.kt` | Floating `ACTION_SEND` overlay (`Wolfy Quick Download`) for videos, playlists, magnets, and direct links |
| `app/src/main/java/com/example/WolfyViewModel.kt` | Central state, Google Drive handler, YouTube browser auto-extraction, stream probing, real-title backfill, tab persistence |
| `app/src/main/java/com/example/engine/DownloadEngine.kt` | Multi-threaded HTTP, `?range=` YouTube chunking, parallel muxed video+audio, HLS/AES-128, `403` auto-refresh, `yt-dlp` fallback, MediaStore publishing |
| `app/src/main/java/com/example/engine/NewPipeEngine.kt` | Fast pure-JVM YouTube video & playlist extractor (`NewPipeExtractor v0.27.0`) with 5-min in-memory LRU cache & `forceRefresh` |
| `app/src/main/java/com/example/engine/YtDlpEngine.kt` | Fallback extractor & FFmpeg muxer (`youtubedl-android 0.18.1`) with `android,ios,web` player clients and runtime update support |
| `app/src/main/java/com/example/engine/PlatformExtractors.kt` | Pure-Kotlin extractors for Google Drive, Dailymotion, Vimeo, Facebook, TikTok + generic-title / `og:title` resolver |
| `app/src/main/java/com/example/engine/LibTorrentEngine.kt` | Real in-app BitTorrent engine powered by `libtorrent4j:2.1.0-38` (`arm64-v8a`), lazy `SessionManager`, DHT/peers, pause/resume/remove, auto-stop seeding |
| `app/src/main/java/com/example/engine/TorrentManager.kt` | Pure-Kotlin opaque `magnet:?` URI (`URLDecoder`) & `.torrent` Bencode metadata parser |
| `app/src/main/java/com/example/WolfyAppContainer.kt` | App-wide singleton container; pre-warms `NewPipeEngine`, initializes `YtDlpEngine`, and runs **weekly background `yt-dlp` auto-update** |
| `app/src/main/java/com/example/engine/LinkExtractor.kt` | HLS/DASH manifest parsing, WebVTT-to-SRT conversion, authenticated headers helper |
| `app/src/main/java/com/example/engine/MediaMuxerHelper.kt` | On-device native Android `MediaMuxer` combining adaptive video (`.mp4`) + audio (`.m4a`) tracks |
| `app/src/main/java/com/example/browser/SnifferJs.kt` | WebView JS media sniffer, ad/tracker surrogate blocker, popup/betting shield, continuous throttled `MutationObserver` + `shadowRoot` overlay killer |
| `app/src/main/java/com/example/ui/screens/HomeScreen.kt` | Grab & Download bar, clipboard detection, quick actions (`Browser`, `Magnet`, `.torrent`, `Batch`), category shortcuts, recent downloads |
| `app/src/main/java/com/example/ui/screens/BrowserScreen.kt` | Multi-tab persistent `FrameLayout` WebView browser, cached Speed Dial favicons, Shields panel, Captured Streams sheet, long-press context menu |
| `app/src/main/java/com/example/ui/screens/DownloadsScreen.kt` | Combined status + type filters, grouped Playlist Folder cards with drill-in view, multi-select bulk actions, illustrated vector icons |
| `app/src/main/java/com/example/ui/screens/SettingsScreen.kt` | Collapsible 14-theme picker, download threads/limits/retries, notification popup toggle, Wi-Fi only queue, ad-block & cookie controls, orphan temp cleanup |
| `app/src/main/java/com/example/ui/components/IllustratedFileIcon.kt` | Pure-Compose `Canvas` outlined colorful file-type vector icons + failed indicator badge |
| `app/src/main/java/com/example/ui/components/FileTypeVisuals.kt` | File extension / MIME classification & filter matching |
| `app/src/main/java/com/example/data/Models.kt` | Data models, enums (`AppTheme`, `DownloadTypeFilter`, `DownloadItem`, `AppSettings`, etc.) |
| `app/src/main/java/com/example/data/BrowserStore.kt` | `SharedPreferences` JSON storage (including persistent open browser tabs) |
| `app/src/main/java/com/example/ui/theme/Color.kt` | Live snapshot-backed palettes for all 14 themes |

---

## 4. Methods & Engines Used

### Hybrid YouTube Extraction Pipeline
1. **Primary (Fast Path): `NewPipeExtractor v0.27.0` (`NewPipeEngine.kt`)**
   - Pure JVM, zero Python startup overhead (~1–2s extraction).
   - Pre-warmed at app launch; 5-minute in-memory cache (`forceRefresh = true` on `HTTP 403`).
   - Direct bitrate/content-length size estimation (no extra HEAD probes before showing formats).
   - Automatically runs both from **Share Popup** AND **when opening a YouTube video inside Wolfy's Browser**.
2. **Download Transport for YouTube (`googlevideo.com`)**
   - Uses YouTube's native **`?range=start-end` query parameter** with **`2 MB` chunks** across parallel workers (`vThreads = 3` video, `aThreads = 2` audio = `5x` total) + matching `NewPipeEngine.USER_AGENT` (Firefox Desktop UA).
   - Both video and audio tracks download **in parallel** and share a unified progress/speed/ETA counter (preventing audio size from overwriting video total size).
   - Verified on Honor 200: **4K 2160p (`232.47 MB`) downloaded at `6.11 → 10.07 MB/s` and muxed cleanly in ~25 seconds**.
   - Max **2 concurrent YouTube downloads** in the queue (non-blocking — non-YouTube downloads sitting behind them still start immediately).
   - On `HTTP 403`: fails fast (no retry sleep loop), refreshes signed URLs via `NewPipeEngine(forceRefresh = true)`, clears stale partial chunks, and restarts cleanly.
   - Empty/corrupted outputs (`< 1 KB`) are rejected so broken files are never marked `Completed`.
3. **Fallback: `yt-dlp` (`youtubedl-android 0.18.1` + bundled `FFmpeg`)**
   - Triggered automatically if `NewPipeEngine` fails or still hits `HTTP 403`, or for non-YouTube platforms.
   - Configured with `--extractor-args youtube:player_client=android,ios,web`, `--no-playlist`, `--concurrent-fragments 4`, and retry flags.
   - Supports runtime `yt-dlp` updates (`YtDlpEngine.updateExtractor`).

### Google Drive Direct Resolver (`PlatformExtractors.kt`)
- Recognizes `/file/d/<ID>`, `/open?id=<ID>`, and `/uc?id=<ID>` URLs.
- Converts directly to `https://drive.usercontent.google.com/download?id=<ID>&export=download&confirm=t` to bypass the large-file virus-scan warning page.
- Parses hidden `confirm` / `uuid` form inputs if Drive still serves an HTML confirmation page.
- Reads the real filename from `Content-Disposition` or `og:title` and immediately starts downloading.
- Detects private files (redirecting to `accounts.google.com`) and prompts the user cleanly.

### Browser Media Sniffing & Ad-Blocking (`SnifferJs.kt`)
- Hooks `<video>` / `<audio>` DOM events (`play`, `playing`, `loadedmetadata`, `resize`), `<track>` subtitles, `fetch`, and `XMLHttpRequest` (matching `.m3u8`, `.mpd`, `video/*`, `audio/*`, `text/vtt`).
- **Ad & Betting Shield:** Intercepts ad/tracker hosts with harmless uBlock-style surrogates (1x1 GIF, empty VAST/VMAP XML, no-op JS stubs), blocks popunders & invisible click-jacking overlays, and runs a continuous throttled `MutationObserver` + `3s` sweep that also scans `shadowRoot` hosts for floating betting / in-page-push / fake-CAPTCHA overlays.
- **Real-Title Backfill:** Detects generic SPA titles (`"Dailymotion"`, `"YouTube"`, `"Video"`, `"Stream"`, etc.) and replaces them via Dailymotion's metadata API, page `og:title`, or later stream chunks with a real title.

### Storage, Permissions & Scoped Publishing (`Downloads/Wolfy/`)
- **First-launch permissions (`MainActivity.kt`):** Requests `POST_NOTIFICATIONS` (Android 13+) and `WRITE_EXTERNAL_STORAGE` (Android 9 & below).
- **8 folders auto-created:** `Wolfy`, `Videos`, `Music`, `Docs`, `Images`, `Archives`, `APKs`, `Others` (all available as horizontally scrollable chips in **Share Popup**, **New Download**, and **Settings** with smart `guessSubfolder` auto-selection).
- **Exact save paths:** Selecting **`Wolfy`** saves directly into `Downloads/Wolfy/`; selecting any subfolder saves inside `Downloads/Wolfy/<Subfolder>/`; playlist folders save inside `Downloads/Wolfy/<Subfolder>/<Playlist Name>/`. No spurious `wolfy_download_<timestamp>` folders.
- **Pre-download space check:** Checks available free space via `StatFs` before starting HTTP/Muxed downloads.
- Android 10+ (API 29+): atomic `MediaStore.Downloads` publishing via `IS_PENDING`. Android < 10: direct file write + `MediaScannerConnection.scanFile`.

### Notifications (`DownloadService.kt` + `notification_wolfy_design5.xml`)
- Full-width clean custom notification card (no side blue icon box, no duplicate system progress bar) with active filename, **5-segment progress bar**, `% • downloaded / total • speed`, `ETA`, and **`Pause All` / `↗ Downloads`** actions.
- Separate **`Download complete`** notifications (`<fileName> • <size>`) when any HTTP, HLS, Muxed, `yt-dlp`, or Torrent download finishes.
- Tapping **`↗ Downloads`** or a completion alert deep-links directly into the **Downloads** tab (`EXTRA_OPEN_TAB = "downloads"`).

### In-App BitTorrent Engine (`LibTorrentEngine.kt` + `TorrentManager.kt`)
- Powered by **`org.libtorrent4j:libtorrent4j:2.1.0-38`** + **`libtorrent4j-android-arm64:2.1.0-38`**.
- Lazy-started `SessionManager` (zero extra RAM/battery when no torrent is active).
- Full opaque `magnet:?` query decoding (`URLDecoder`), DHT/peer metadata discovery, live progress/speed/ETA, pause/resume/remove, and auto-stop seeding once completed.

---

## 5. Features Included
- **Home:** Grab & Download bar (direct HTTP, HLS, YouTube, Google Drive, magnet links), clipboard link banner, quick tools (`Browser`, `Magnet`, `.torrent`, `Batch`), category tiles, recent downloads.
- **Share Popup (`Wolfy Quick Download`):**
  - Separate **Video** and **Audio** format rows with sizes, resolutions, and durations
  - Editable filename + destination folder chips (`Wolfy`, `Videos`, `Music`, `Docs`)
  - **`Open App`** shortcut button
  - **YouTube Playlist mode:** editable **Playlist folder name**, **`Select all (N/Total)`** checkbox, and **Save as folder / Separate files** toggle
- **Browser:**
  - Persistent `FrameLayout` tab host (`VISIBLE` / `GONE` + `onPause`/`onResume` on background tabs for smooth switching)
  - Persistent open non-incognito tabs & active tab restored across app restarts
  - Real cached Speed Dial favicons (`LruCache` + shared `OkHttpClient`)
  - **Refresh** clears old captured links and resets YouTube auto-extraction cache; navigating to a different video path / `?v=` clears old links automatically
  - Long-press context menu for links, images, and image-links (proper `Handler` for `SRC_IMAGE_ANCHOR_TYPE` + DOM `elementFromPoint` fallback)
  - Brave-style Shields panel & floating pop-up blocked bar with 1-tap Allow
  - Incognito mode (tabs/cookies/history excluded from persistence)
- **Downloads:**
  - Two-row combined filters: Status (`All`, `Active`, `Completed`) × Type (`All`, `Videos`, `Music`, `Docs`, `APKs`, `Torrents`, `Images`, `Archives`, `Others`)
  - Sort by Date, Name, or Size (ascending/descending)
  - **Grouped Playlist Folder cards** showing `done/total`, combined progress bar, combined downloaded/total size, speed, ETA, and Pause/Resume Folder; tap to drill into individual files
  - Multi-select mode (long-press) with bulk Select All, Resume, Pause, and Delete (`List only` or `Delete files`)
  - **Illustrated outlined colorful vector icons** for Videos, Music, PDF/Docs, APKs, Torrents, Images, Archives/ZIP, Playlist Folders, and Others (+ red `!` badge on failed items)
  - Clean `Queued` state (no sweeping indeterminate bar at `0 B`) + monotonic progress guard
- **Settings:**
  - Collapsible **`Theme`** section with **14 themes** (9 dark: `Wolfy Emerald`, `Oceanic Blue`, `Cyber Amethyst`, `Ember Noir`, `Sakura Night`, `Crimson Red`, `Cyber Matrix`, `Royal Gold`, `Arctic Slate`; 5 light: `Nordic Light`, `Cloud Blue`, `Peach Cream`, `Lavender Mist`, `Rose Blossom`)
  - **Download Notification Popup** on/off toggle
  - Configurable default threads, max concurrent downloads, speed limit, retries, retry delay, Wi-Fi-only queue, per-domain thread limits, and orphan temp file cleanup

---

## 6. Build & Install Reference
From Windows PowerShell 5.1:
```powershell
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot"
$env:ANDROID_HOME = "E:\antigravity\android-sdk"
$env:ANDROID_SDK_ROOT = "E:\antigravity\android-sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;" + $env:Path
Set-Location "E:\wolfy\Wolfy-latest"
& "E:\antigravity\gradle\gradle-8.10.2\bin\gradle.bat" assembleDebug --no-daemon
```
Install via ADB:
```powershell
& "E:\antigravity\android-sdk\platform-tools\adb.exe" install -r "E:\wolfy\Wolfy-latest.apk"
```

---

## 7. Known Limits & Maintenance Notes
- **DRM / private content:** Widevine/FairPlay DRM streams, login-gated private Drive files, and account-only videos are intentionally not bypassed.
- **YouTube maintenance:** `yt-dlp` now **auto-updates weekly** in the background via `WolfyAppContainer.maybeAutoUpdateYtDlp()`. A full BotGuard/WebView `PoToken` attestor can be added later as a standalone module if YouTube tightens throttling further.
- **No API keys:** All leftover AI Studio `GEMINI_API_KEY` template references were removed; Wolfy requires zero external API keys.
- **Minor Kotlin warnings:** 3 harmless deprecation/nullability warnings remain (`BrowserStore.kt:421`, `BrowserScreen.kt:2512`, `HomeScreen.kt:434`).
