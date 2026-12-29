# Wolfy — Full App Planning & Build Guide

## 1. Product Vision & Engineering Constraints

**Wolfy** is a pure-Kotlin Android download manager and built-in media-grabbing browser designed for fast, reliable downloads on Android phones (tested on Redmi Note 7, `arm64-v8a`).

| Specification | Value |
| :--- | :--- |
| **App Name** | Wolfy |
| **Application ID** | `com.wolfy.downloader` |
| **Kotlin Package Namespace** | `com.goblin.downloader` |
| **Current Version** | `0.5.0` (`versionCode 8`) |
| **Target ABI** | `arm64-v8a` |
| **SDK Targets** | `minSdk 24` / `targetSdk 34` / `compileSdk 36` |
| **Project Root** | `E:\antigravity\MDM-Project\Goblin` |
| **Latest Verified APK** | `E:\antigravity\MDM-Project\Goblin\Wolfy-0.5.0-arm64-v8a-debug.apk` (~13.0 MB) |

### Non-Negotiable Architecture Rules
- **Pure Kotlin Android App**: No MDM code, no custom Rust/JNI binaries, and no embedded Python or `yt-dlp`.
- **Clean-Room Implementation**: All UX patterns and engine behaviors are written cleanly from scratch in Kotlin using standard Android APIs and approved JVM libraries (`NewPipeExtractor`, `libtorrent4j`, Android `MediaMuxer`, `WebView`).
- **Offline-Capable Builds**: Every build runs cleanly via Gradle `--offline` against the local dependency cache.

## 2. System Architecture & Module Map

All application code lives under `app/src/main/java/com/goblin/downloader/`.

| File | Layer | Core Responsibilities |
| :--- | :--- | :--- |
| `MainActivity.kt` | UI / Navigation | Hosts the OLED-dark tabbed UI (Home, Multi-Tab Browser, Downloads, Settings), Speed Dial, Tab Switcher, Ad-Block Shield dialog, 1DM-style Download Preview dialog, Sort menu, per-item Actions & Properties sheet, Torrent Details sheet, Video Preview trigger, and Clipboard Link Banner. |
| `GoblinTheme.kt` | Design System | Defines the `#0B0F14` OLED dark surface palette, `#10B981` emerald accents, typography, spacing, and reusable dark-mode styling helpers. |
| `Models.kt` | Data Models | Shared immutable/observable data structures for downloads, captured video streams, HLS variants, browser tabs, and torrent metadata. |
| `BrowserStore.kt` | Browser Persistence | `SharedPreferences`-backed JSON store for persistent Bookmarks, History (capped at 100 entries), and per-domain Ad-Block whitelist rules. |
| `SnifferJs.kt` | WebView Interception & JS Injection | Played-video-only `<video>` event listener (`play`, `playing`, `loadedmetadata`, `resize`), URL noise filtering (`isNoiseUrl`), URL resolution inference (`inferHeightFromUrl`), and uBlock-style ad-block surrogates (`surrogateResponseFor`). |
| `LinkExtractor.kt` | Stream Extraction | Resolves supported video links via `NewPipeExtractor`, extracting video/audio streams and estimating file size via bitrate × duration whenever `contentLength` is missing. |
| `DownloadEngine.kt` | Core Download Engine | Multi-threaded HTTP downloader (`1x`/`4x`/`8x`/`16x`), HLS `.m3u8` master/media variant probing (`probeHlsVariants`), authenticated media metadata probing (`probeMediaMeta`), smart `HTTP 429`/`503` backoff + automatic `1x` fallback, subfolder routing, `redownload`/`rename`, orphan temp-file cleanup (`cleanupOrphanTempFiles`), and `MediaScannerConnection` Gallery indexing on Android `< Q`. |
| `DownloadService.kt` | Background Execution | Android foreground service keeping active HTTP, HLS, and torrent transfers alive with persistent notification progress. |
| `MediaMuxerHelper.kt` | Media Post-Processing | Pure Android `MediaMuxer` pipeline that merges separate high-resolution/4K video and audio streams cleanly without external FFmpeg binaries. |
| `TorrentManager.kt` | P2P Engine | `libtorrent4j`-powered magnet link and `.torrent` file manager with peer/seed/tracker inspection. |

## 3. UI/UX Design Plan

### Visual Identity
- **Theme**: Minimal OLED dark interface (`#0B0F14` base, high-contrast neutral text, `#10B981` emerald primary accents).
- **Information Restraint**: No developer/engine telemetry cards on the Home screen; keep everyday actions within one tap.

### Screen-by-Screen Blueprint

1. **Home Screen**
   - **1-Tap Clipboard Link Banner**: Automatically checks the clipboard on `onResume` and offers a single-tap action to load a copied URL.
   - **Direct URL Input Card**: Paste any HTTP, HLS, magnet, or supported video page link.
   - **Quick Action Tiles**: `Browser`, `Magnet`, and `.torrent` file picker.
   - **Recent Downloads**: Live-updating compact list of active and completed items.

2. **Multi-Tab & Incognito Mobile Browser**
   - **Start Page**: Built-in Speed Dial with 8 quick shortcuts.
   - **Top Bar**: Address/search pill, **Shield** button (opens Ad-Block stats & per-site whitelist toggle), **Bookmark** toggle (`☆`/`★`), Reload button, and `⋮` overflow menu (**Bookmarks**, **History**, **New Tab**, **New Incognito Tab**, **Desktop Site**).
   - **Bottom Browser Toolbar**: Back (`←`), Forward (`→`), Home (`⌂`), Tab Switcher (`[N]`), and the captured-video pill (`↓ N`).
   - **Incognito Tabs**: Isolated session behavior that does not record browsing history into `BrowserStore`.

3. **Captured Video Sheet & Pre-Download Preview**
   - Lists only verified, actively played video streams (never ads, thumbnails, or tiny chunks) with format, resolution/quality, and real or estimated file size.
   - Includes a `▶` **Video Preview** button on each entry so the user can verify the stream before downloading.
   - Dynamically refreshes open-sheet metadata as `probeMediaMeta` and `probeHlsVariants` finish in the background.

4. **1DM-Style Download Preview Dialog**
   - Triggered on every download action (never starts blindly).
   - **Editable Filename** field.
   - **Subfolder Chips**: `Wolfy`, `Videos`, `Music`, `Docs`.
   - **Live Media Summary**: Size, quality, and container format.
   - **Thread Count Selector**: `1x`, `4x`, `8x`, `16x`.
   - **Actions**: `Cancel`, `Add Paused`, and `Start Download`.

5. **Downloads Tab & Item Inspector**
   - **Sort Menu**: Sort by **Date**, **Name**, or **Size** (ascending or descending).
   - **Per-Item Actions & Properties Sheet**: Pause/Resume, **Refresh Link in Browser** (for expired signed URLs), **Redownload**, **Rename**, Delete, and full **Properties** view.
   - **Torrent Details Sheet**: Displays torrent progress, peers, seeds, files, and status for P2P jobs.

6. **Settings**
   - Default thread count, save directory preferences, and a manual **Clean Leftover Temp Files** button hooked to `DownloadEngine.cleanupOrphanTempFiles()`.

## 4. Core Technical Mechanisms

### Played-Video-Only Media Sniffer
- Avoids heavy `MutationObserver` loops and `performance` polling to keep WebView rendering fast and battery-friendly.
- Hooks `<video>` element `play`, `playing`, `loadedmetadata`, and `resize` events to capture the exact media URL being played and upgrade resolution labels live as metadata loads.
- Filters out non-video noise (`SnifferJs.isNoiseUrl`) and discards sub-150 KB junk or non-media MIME responses after asynchronous probing.
- Uses `SnifferJs.inferHeightFromUrl(url)` as an immediate quality hint when stream dimensions are encoded in the URL path/query.
- Never calls `CookieManager` on sub-resources inside `shouldInterceptRequest`, preventing main-thread/IPC lock contention and slow page loads.

### uBlock-Style Ad-Block Surrogates
- Inside `shouldInterceptRequest`, requests matching ad/tracker rules check the per-site whitelist in `BrowserStore` first.
- Blocked analytics/ad scripts (`ga`, `gtag`, `adsbygoogle`, `googletag`) receive lightweight no-op JavaScript stubs from `SnifferJs.surrogateResponseFor(url)` instead of hard network errors, preventing broken site layouts or anti-adblock freezes.
- Blocked ad tracking pixels receive a 1×1 transparent GIF surrogate.

### HLS & NewPipe Probing Pipeline
- **Direct HTTP Streams**: `DownloadEngine.probeMediaMeta()` sends authenticated requests (carrying page cookies and `Referer`) to retrieve `Content-Length` and `Content-Type`.
- **HLS Playlists (`.m3u8`)**: `DownloadEngine.probeHlsVariants()` parses master playlists to expand individual quality variants (resolution + bandwidth) and inspects media playlists to calculate estimated total size from segment durations and bitrate.
- **NewPipe Extraction**: `LinkExtractor.kt` falls back to `bitrate × duration` size estimation whenever `itagItem?.contentLength` is unavailable.
- **4K Video + Audio Muxing**: Separate adaptive video and audio tracks are downloaded and muxed locally using `MediaMuxerHelper.kt`.

### Download Reliability & Storage Hygiene
- **Smart Rate-Limit Recovery**: When segmented downloads hit `HTTP 429` (Too Many Requests) or `HTTP 503` (Service Unavailable), `DownloadEngine` backs off and automatically falls back to a single-stream (`1x`) download.
- **Orphan Temp Cleanup**: `cleanupOrphanTempFiles()` runs automatically during `DownloadEngine.init()` and on demand from Settings to reclaim storage left by interrupted downloads.
- **Gallery Indexing**: Completed media files on Android versions below Q (`API < 29`) trigger `MediaScannerConnection.scanFile()` so downloaded videos and audio appear immediately in the device Gallery.

## 5. Development History & Next-Phase Roadmap

### Completed Milestones

| Version | `versionCode` | Key Deliverables |
| :--- | :---: | :--- |
| **v0.4.0** | 6 | Played-video-only sniffer, Speed Dial mobile browser UI + bottom toolbar, faster WebView (no `MutationObserver`, no sub-resource `CookieManager` lock), 1DM-style Download Preview dialog with subfolder chips, and minimal OLED-dark Home UI. |
| **v0.4.1** | 7 | HLS `.m3u8` master/media variant probing, live video height upgrades (`loadedmetadata`/`playing`/`resize`), URL resolution inference, authenticated cookie+referer probing, live open-sheet refresh, and NewPipe bitrate×duration size estimation. |
| **v0.5.0** | 8 | Multi-tab browser switcher + Incognito mode, persistent Bookmarks & History (`BrowserStore.kt`), uBlock-style JS & 1×1 GIF surrogates + per-site Ad-Block whitelist, `▶` Video Preview, Downloads Sort menu, Actions & Properties sheet (Refresh Link, Redownload, Rename), Torrent Details sheet, 1-tap Clipboard Banner, `HTTP 429`/`503` backoff + `1x` fallback, orphan temp cleanup, and `MediaScannerConnection` indexing. |

### Planned Roadmap (v0.6.0+)

| Phase | Feature | Scope & Implementation Notes |
| :--- | :--- | :--- |
| **v0.6.0** | **Queue & Scheduler** | Max concurrent downloads limit (1–5), Wi-Fi-only toggle, and scheduled start/stop window via `WorkManager` or `AlarmManager`. |
| **v0.6.0** | **Bandwidth Speed Limiter** | Optional per-download and global KB/s throttle inside `DownloadEngine` stream read loops. |
| **v0.6.1** | **Batch & Text-File Link Grabber** | Paste multiple URLs or import a `.txt` list to queue downloads in one dialog with shared folder and thread settings. |
| **v0.6.1** | **Custom User-Agent & Headers Editor** | Expandable "Advanced" section in Download Preview to inspect/edit `Referer`, `Cookie`, and `User-Agent` headers. |
| **v0.7.0** | **Bookmark/Settings Backup** | Export/import `BrowserStore` JSON (bookmarks + ad-block whitelist) to local storage. |
| **v0.7.0** | **Release Build & ProGuard/R8** | Configure signing keystore, R8 shrinking rules for `NewPipeExtractor`/`libtorrent4j`, and release APK build task. |

## 6. Step-by-Step Making & Offline Build Guide

### Step 1: Local Toolchain Setup
Configure the environment variables pointing to the local offline toolchain:

```powershell
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.21.103-hotspot"
$env:GRADLE_USER_HOME = "E:\antigravity\MDM-Project\BuildTools\gradle-home"
$env:ANDROID_USER_HOME = "E:\antigravity\MDM-Project\BuildTools\gradle-home\android"
$env:ANDROID_HOME = "E:\antigravity\MDM-Project\Emulator\android-sdk"
$env:ANDROID_SDK_ROOT = "E:\antigravity\MDM-Project\Emulator\android-sdk"
$gradle = "E:\antigravity\MDM-Project\BuildTools\gradle\gradle-8.14.3\bin\gradle.bat"
```

### Step 2: Increment Version Before Each Release
Update `versionCode` and `versionName` in `E:\antigravity\MDM-Project\Goblin\app\build.gradle` before building a new release (e.g., `versionCode 9`, `versionName '0.6.0'`).

### Step 3: Run Offline Debug Build
From `E:\antigravity\MDM-Project\Goblin`:

```powershell
cd "E:\antigravity\MDM-Project\Goblin"
& $gradle --no-daemon --offline --console=plain ":app:assembleDebug"
```

### Step 4: Copy & Version the APK Output
Copy the generated APK to the project root with its version tag:

```powershell
Copy-Item "E:\antigravity\MDM-Project\Goblin\app\build\outputs\apk\debug\app-debug.apk" `
          "E:\antigravity\MDM-Project\Goblin\Wolfy-0.5.0-arm64-v8a-debug.apk" -Force
```

### Step 5: Install & Verify on Device via Wireless ADB
Update in place (preserving app data, bookmarks, and history):

```powershell
& "E:\antigravity\android-sdk\platform-tools\adb.exe" -s adb-4ffdc4ed-Zz8rsP._adb-tls-connect._tcp install -r "E:\antigravity\MDM-Project\Goblin\Wolfy-0.5.0-arm64-v8a-debug.apk"
```

Clean reinstall (if switching signatures or testing first-run state):

```powershell
& "E:\antigravity\android-sdk\platform-tools\adb.exe" -s adb-4ffdc4ed-Zz8rsP._adb-tls-connect._tcp uninstall com.wolfy.downloader
& "E:\antigravity\android-sdk\platform-tools\adb.exe" -s adb-4ffdc4ed-Zz8rsP._adb-tls-connect._tcp install "E:\antigravity\MDM-Project\Goblin\Wolfy-0.5.0-arm64-v8a-debug.apk"
```

Check immediately for any startup crash via `logcat`:

```powershell
& "E:\antigravity\android-sdk\platform-tools\adb.exe" -s adb-4ffdc4ed-Zz8rsP._adb-tls-connect._tcp logcat -d -s AndroidRuntime:E
```

## 7. Known Pitfalls & Pre-Release Verification Checklist

### Critical Engineering Guardrails
- **WebView Initialization Order**: Never access a `lateinit var webView` inside `WebView(this).apply { ... }`. Always pass the local instance explicitly (e.g., `applyUserAgent(this)`) during tab creation to avoid `kotlin.UninitializedPropertyAccessException` on `onCreate`.
- **WebView Performance**: Keep `shouldInterceptRequest` lock-free (no per-subresource `CookieManager` reads) and avoid `MutationObserver` in injected JS.
- **No Unverified Native Dependencies**: Keep all new features pure Kotlin / JVM so the offline Gradle cache remains self-contained and APK size stays lean (~13 MB).

### Release Verification Checklist
- [ ] Cold app launch succeeds with zero `AndroidRuntime:E` crashes in `logcat`.
- [ ] Clipboard banner appears on Home resume when a valid URL is copied.
- [ ] Playing a video in the built-in browser populates the `↓ N` badge with accurate format, resolution, and size (both MP4 and HLS `.m3u8`).
- [ ] `▶` Video Preview plays the captured stream cleanly before download.
- [ ] Download Preview dialog allows editing filename, switching subfolder chips, and selecting thread count (`1x`–`16x`).
- [ ] Multi-tab switcher, Incognito mode, Bookmarks (`☆`/`★`), History, and Ad-Block per-site whitelist all persist/behave correctly.
- [ ] Downloads Sort menu, Refresh Link in Browser, Redownload, Rename, Properties, and Torrent Details sheets function cleanly.
- [ ] Settings cleanup removes leftover temp files without touching completed downloads.
