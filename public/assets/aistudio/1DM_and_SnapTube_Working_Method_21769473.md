# How 1DM & SnapTube Work (Working Methods)

This document summarizes the technical working methods of **SnapTube** (`com.snaptube.premium` v7.71.0) and **1DM / IDM** (`idm.internet.download.manager` v15.2), based on static analysis of their APKs.

---

## 1. SnapTube — Working Method

SnapTube is a **social-video extractor + super-app** built around **hot-swappable runtime plugins** and a **WebView JavaScript bridge**.

### Step-by-Step Pipeline
1. **Link Capture**
   - In-app browsing (seeded from `assets/full_sites.json`)
   - Android Share sheet (`ActionSendDispatchActivity`)
   - Clipboard monitoring (`ClipMonitorService`)
2. **Dynamic Plugin Loading (`com.snaptube.plugin.PluginId`)**
   - Uses `dalvik.system.DexClassLoader` to load external plugin APKs at runtime so extractor logic can update without updating the main app:
     - `site_extractor` (min `2.24.522`, hot-swappable, local backup)
     - `youtube-data-adapter` (min `1.1.105`, hot-swappable, local backup)
     - `video_search_engine` (min `1.4.78`, hot-swappable, local backup)
     - `ffmpeg` (min `6.0.5`, downloads `libffmpeg.so` into `plugins/ffmpeg_<version>/lib/` and injects it into the `ClassLoader`)
     - `push_ctr_engine`, `ad_infomobi`, `ad_ifc`
3. **WebView JavaScript Bridge (`assets/js/loader.js`)**
   - Injects a webpack-bundled JS bridge (`AutoBridge`) into WebViews with 3 fallback transports:
     1. `@JavascriptInterface` (`nativeBridge`)
     2. `prompt()` interception (`snaptube@<secret>:<action>`)
     3. Local loopback XHR polling (`xhrBridge`)
   - Intercepts clicks on `.youtube.com` (`/watch?v=`, `/playlist?list=`, `/shorts`) and calls `exec("ui", "interceptYoutube", { url })` to open the native format picker.
4. **Media Extraction (`com.snaptube.extractor.pluginlib.youtube`)**
   - Proof-of-Origin (**PoToken**) providers (`BaseJsPatchPoTokenProvider`, `BotGuardPoTokenProvider` with a circuit breaker `PoTokenFailureBreaker` and `assets/youtube/getpo_precoded`)
   - **UMP / SABR** streaming helpers (`UmpRequestHelper`, `SabrFormatStrategy`)
   - Signature deciphering (`VideoDecipherInfo`, `YouTubeSignCodeServer`) and `visitorData` retrieval
   - Background WebView extraction fallback (`BackgroundWebExtractProvider`)
   - Subtitle & auto-translate selection
5. **Download & Task Manager**
   - Managed by `com.phoenix.download.DownloadService` and `com.snaptube.taskManager`
   - Task states: `RUNNING`, `PENDING`, `ERROR`, `PAUSED`, `FINISH`, `DELETED`, `WARNING`
   - Fails cleanly into typed `FailReason` codes (extraction vs. download errors)
6. **Local Media Post-Processing (without requiring FFmpeg)**
   - **Audio + Video Muxing**: `CombinTask` calls native `libvideo_v1.so` (`combvideo(audioPath, videoPath, outputPath)`) to combine separate adaptive streams locally.
   - **M4A → MP3 Conversion**: `M4a2Mp3Task` calls native `libmp3cvt.so` (`convertM4aToMp3`, default 128 kbps).
   - **Advanced Operations**: Downloads the `ffmpeg` plugin on demand.
7. **Other Subsystems**
   - **Keep-Alive Daemon**: `:keeper` process (`KeeperService`, `RebirthJobService`, `libdaemon_api20/21.so`)
   - **Built-in Ad-Blocker**: `assets/ad_block_host` (2,361 blocked domains)
   - **Cleaner & Private Vault**: `com.dayuwuxian.clean.*` (uses `libimagehash.so`) and `SingleVaultActivity`

---

## 2. 1DM (IDM) — Working Method

1DM is a **multi-process download manager fused with a forked Lightning Browser** (`acr.browser.lightning.*`). Instead of hot-swappable DEX plugins, it bundles its heavy native engines directly inside the APK.

### Step-by-Step Pipeline
1. **Multi-Process Architecture**
   - Default UI process
   - `:DownloadService` — core download engine (survives UI closes)
   - `:MediaScannerService` — indexes finished files into Android MediaStore
   - `:IDMTileService` — 4 configurable Quick Settings tiles
   - `:CheckAppVersion` — update checker
   - `:TempFilesDeletionService` — cleans orphaned temp/part files
2. **Embedded Browser & Ad-Blocker (`acr.browser.lightning.*`)**
   - Full tabbed `WebView` browser with Incognito mode, Reader Mode (`ReadingActivity`), per-site permissions (`WebsiteSettingsListActivity`), and Guardian Project PanicKit support.
   - Ad-blocker uses hosts lists, filter subscriptions, manual rules, and whitelists.
   - Returns **43 local uBlock-style surrogate stubs** from `assets/adblocker/` (e.g., `1x1.gif`, stubbed analytics/ad JS files) inside `shouldInterceptRequest()` so blocking ads doesn't break page scripts.
3. **Live Media & Resource Sniffer (`PageResourceListActivity`)**
   - Monitors outgoing browser requests/responses in `shouldInterceptRequest()`.
   - Classifies downloadable files, video/audio streams, HLS (`.m3u8`), DASH (`.mpd`), and subtitles.
   - Surfaces a badge count; tapping opens the list to preview or send straight to `:DownloadService`.
4. **Website Grabber (`GrabberActivity`)**
   - Crawls a webpage with **JSoup** to collect links, images, and media files for batch filtering and downloading.
5. **Segmented Download Engine (`:DownloadService`)**
   - Splits HTTP/HTTPS files into concurrent byte-range (`Range`) parts (global default + **per-domain part limits** via `DomainPartLimitActivity`).
   - Supports pause/resume, retry rules (`pref_retry.xml`), HTTP/SOCKS proxy (`pref_proxy.xml`), custom User-Agent/headers, WakeLock/Wi-Fi lock, speed limiter, pre-created empty files, and post-completion automation (`pref_automation.xml`).
   - Floating progress overlay (`overlay_notification.xml`) drawn over other apps.
6. **Built-in Native Engines (bundled in `lib/armeabi-v7a/`)**
   - **MobileFFmpeg** (`libavcodec`, `libavformat`, `libavfilter`, `libavutil`, `libswscale`, `libswresample`, `libmobileffmpeg.so`): converts/remuxes HLS/DASH `.ts` streams and muxes audio/video locally.
   - **jlibtorrent 1.2.11.0** (`libjlibtorrent-1.2.11.0.so`): native BitTorrent/magnet downloading (DHT, LSD, uTP, UPnP, NAT-PMP, sequential mode, encryption, IP filtering).
7. **2-Level Settings Hierarchy**
   - **Level 1 (`pref_headers.xml`)**: General, Automation, Notification, Retry, Proxy, Torrent, Advanced, Overlay Window, Browser Settings.
   - **Level 2 (`preferences_headers.xml`)**: General, Bookmarks, Display, Privacy, Website Permissions, Site Settings List, Accessibility, Advanced, FAQ.

---

## 3. Quick Comparison

| Aspect | SnapTube | 1DM (IDM) |
| :--- | :--- | :--- |
| **Core Focus** | Social-video extraction + super-app | General multi-threaded download manager + browser |
| **Architecture** | Base APK + hot-swappable `DexClassLoader` plugins | Multi-process app + forked Lightning Browser |
| **Video Detection** | Site extractors + WebView `loader.js` JS bridge | Passive `WebView` request sniffer + JSoup grabber |
| **Media Processing** | Lightweight native muxer (`libvideo_v1.so`) & MP3 converter (`libmp3cvt.so`) + optional FFmpeg plugin | Full bundled **MobileFFmpeg** |
| **Torrents** | Not the primary engine | Bundled **jlibtorrent 1.2.11.0** |
| **Ad-Blocker** | Domain list (`ad_block_host`, 2,361 hosts) | Filter lists + hosts + 43 uBlock-style surrogate stubs |
| **Extras** | Keep-alive `:keeper` daemon, junk/photo cleaner, vault | Floating overlay, 4 Quick Settings tiles, PanicKit, custom themes |
