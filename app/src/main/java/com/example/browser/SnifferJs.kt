package com.example.browser

import android.util.Base64
import android.webkit.WebResourceResponse
import com.example.data.FormatUtils
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets
import java.util.Locale

object SnifferJs {
    // 1x1 transparent GIF bytes for uBlock-style pixel surrogates
    private val TRANSPARENT_GIF_BYTES: ByteArray = Base64.decode(
        "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7",
        Base64.DEFAULT
    )

    private val NOOP_JS_BYTES: ByteArray = "/* Wolfy surrogate */".toByteArray(StandardCharsets.UTF_8)
    private val EMPTY_VAST_XML_BYTES: ByteArray =
        """<?xml version="1.0" encoding="UTF-8"?><VAST version="3.0"></VAST>""".toByteArray(StandardCharsets.UTF_8)
    private val EMPTY_VMAP_XML_BYTES: ByteArray =
        """<?xml version="1.0" encoding="UTF-8"?><vmap:VMAP xmlns:vmap="http://www.iab.net/videosuite/vmap" version="1.0"></vmap:VMAP>"""
            .toByteArray(StandardCharsets.UTF_8)
    private val EMPTY_JSON_BYTES: ByteArray = "{}".toByteArray(StandardCharsets.UTF_8)

    private val GA_STUB_BYTES: ByteArray =
        "window.ga=window.ga||function(){(window.ga.q=window.ga.q||[]).push(arguments);};window.dataLayer=window.dataLayer||[];window.gtag=window.gtag||function(){window.dataLayer.push(arguments);};"
            .toByteArray(StandardCharsets.UTF_8)
    private val ADSBYGOOGLE_STUB_BYTES: ByteArray =
        "window.adsbygoogle=window.adsbygoogle||{loaded:true,push:function(){}};"
            .toByteArray(StandardCharsets.UTF_8)
    private val GOOGLETAG_STUB_BYTES: ByteArray =
        "window.googletag=window.googletag||{cmd:[],pubads:function(){return{enableSingleRequest:function(){},collapseEmptyDivs:function(){},addEventListener:function(){},removeEventListener:function(){},refresh:function(){},setTargeting:function(){return this;},getSlots:function(){return[];}}},enableServices:function(){},defineSlot:function(){return{addService:function(){return this;},setTargeting:function(){return this;},defineSizeMapping:function(){return this;}};},defineOutOfPageSlot:function(){return null;},display:function(){},destroySlots:function(){}};"
            .toByteArray(StandardCharsets.UTF_8)
    private val IMA_STUB_BYTES: ByteArray =
        "(function(){var noop=function(){};window.google=window.google||{};window.google.ima=window.google.ima||{AdDisplayContainer:function(){this.initialize=noop;this.destroy=noop;},AdsLoader:function(){this.addEventListener=noop;this.removeEventListener=noop;this.requestAds=noop;this.contentComplete=noop;this.destroy=noop;},AdsRequest:function(){},AdsRenderingSettings:function(){},AdEvent:{Type:{ALL_ADS_COMPLETED:'allAdsCompleted',COMPLETE:'complete',LOADED:'loaded',STARTED:'started'}},AdErrorEvent:{Type:{AD_ERROR:'adError'}},AdsManagerLoadedEvent:{Type:{ADS_MANAGER_LOADED:'adsManagerLoaded'}},ViewMode:{NORMAL:'normal',FULLSCREEN:'fullscreen'},settings:{setVpaidMode:noop,setLocale:noop,setDisableCustomPlaybackForIOS10Plus:noop}};})();"
            .toByteArray(StandardCharsets.UTF_8)
    private val FBEVENTS_STUB_BYTES: ByteArray =
        "window.fbq=window.fbq||function(){};window._fbq=window._fbq||window.fbq;window.fbq.loaded=true;"
            .toByteArray(StandardCharsets.UTF_8)
    private val PREBID_STUB_BYTES: ByteArray =
        "window.pbjs=window.pbjs||{que:[],setConfig:function(){},addAdUnits:function(){},requestBids:function(o){if(o&&o.bidsBackHandler){try{o.bidsBackHandler({});}catch(e){}}},getAdserverTargeting:function(){return{};}};"
            .toByteArray(StandardCharsets.UTF_8)
    private val POP_STUB_BYTES: ByteArray =
        "window.PopAds=window.PopAds||{};window.popns='';window.BetterJsPop=window.BetterJsPop||{add:function(){},config:function(){}};"
            .toByteArray(StandardCharsets.UTF_8)
    private val TABOOLA_STUB_BYTES: ByteArray =
        "window._taboola=window._taboola||[];window._taboola.push=function(){return 0;};window.TRC=window.TRC||{};"
            .toByteArray(StandardCharsets.UTF_8)

    private val AD_HOST_PATTERNS = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "adservice.google.",
        "pagead2.googlesyndication",
        "tpc.googlesyndication",
        "imasdk.googleapis.com",
        "taboola.com",
        "outbrain.com",
        "scorecardresearch.com",
        "quantserve.com",
        "criteo.com",
        "criteo.net",
        "pubmatic.com",
        "rubiconproject.com",
        "adnxs.com",
        "moatads.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.net",
        "adsterra.com",
        "amazon-adsystem.com",
        "connect.facebook.net/signals",
        "connect.facebook.net/en_us/fbevents",
        "pixel.advertising.com",
        "ads.yahoo.com",
        "serving-sys.com",
        "zedo.com",
        "bidswitch.net",
        "adform.net",
        "adroll.com",
        "casalemedia.com",
        "openx.net",
        "smartadserver.com",
        "yieldmo.com",
        "indexww.com",
        "adsrvr.org",
        "media.net",
        "mgid.com",
        "revcontent.com",
        "clickadu.com",
        "hilltopads.net",
        "highperformanceformat.com",
        "profitabledisplaynetwork.com",
        "hotjar.com",
        "mc.yandex.ru",
        "bat.bing.com",
        "analytics.tiktok.com",
        "onclickads.",
        "onclkds.",
        "exosrv.com",
        "realsrv.com",
        "magsrv.com",
        "adxpansion.com",
        "plugrush.com",
        "trafficforce.com",
        "popmyads.com",
        "popundertotal.com",
        "bidvertiser.com",
        "zeropark.com",
        "pushub.net",
        "notifpush.com",
        "rtmark.net",
        "ad-maven.com",
        "admaven.com",
        "1xbet",
        "melbet",
        "mostbet",
        "baji",
        "jeetbuzz",
        "krikya",
        "linebet",
        "megapari",
        "betwinner",
        "4rabet",
        "parimatch",
        "effectivecpmgate",
        "highrevenuegate",
        "profitablecpmrate",
        "topcreativeformat",
        "alwingulla",
        "tzegilo",
        "nap5k",
        "gizokraijaw",
        "dooloust",
        "waisheph",
        "kulropea",
        "monetag",
        "galaksion",
        "tsyndicate",
        "acscdn",
        "a-ads.com",
        "adcash.com",
        "trafficstars.com",
        "monetag.com",
        "yllix.com",
        "evadav.com",
        "galaksion.com",
        "richpush.co",
        "trafficstars.com",
        "twinrdengine.com",
        "tsyndicate.com",
        "acscdn.com",
        "aucdn.net",
        "dtscout.com",
        "adskeeper.com",
        "infolinks.com",
        "viglink.com",
        "skimresources.com",
        "clksite.com",
        "clicksor.com",
        "revenuehits.com",
        "adsupply.com",
        "cpmstar.com",
        "ero-advertising.com",
        "trafficfactory.biz",
        "bidgear.com",
        "vidoomy.com",
        "teads.tv",
        "alwingulla.com",
        "dolohen.com",
        "choupsee.com",
        "whouphee.com",
        "glizauvo.net",
        "pemsrv.com",
        "s.opoxv.com",
        "syndication.dynsrvtbg.com",
        "a.realsrv.com",
        "go.reebr.com",
        "go.mnaspm.com",
        "tsyndicate.com",
        "wpadmngr.com",
        "in-page-push",
        "propu.sh",
        "pushame.com",
        "pushwelcome.com",
        "vixclick.com",
        "popunder.net"
    )

    private val NOISE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "svg", "ico", "bmp", "avif",
        "css", "js", "mjs", "woff", "woff2", "ttf", "otf", "eot",
        "json", "xml", "html", "htm", "php", "map"
    )

    private val SUBTITLE_EXTENSIONS = setOf("vtt", "srt", "ass", "ssa")

    private val MEDIA_EXTENSIONS = setOf(
        "m3u8", "mpd", "mp4", "m4v", "webm", "mkv", "mov", "avi", "flv", "3gp",
        "mp3", "m4a", "aac", "flac", "ogg", "opus", "wav"
    )

    private val AUDIO_EXTENSIONS = setOf("mp3", "m4a", "aac", "flac", "ogg", "opus", "wav")

    private val NOISE_SUBSTRINGS = listOf(
        "favicon", "thumbnail", "thumb_", "/thumbs/", "preview_sprite", "storyboard",
        "pixel", "beacon", "analytics", "telemetry", "tracking", "log_event",
        "doubleclick", "googlesyndication", "prebid", "vast.xml", "vmap",
        "blank.mp4", "silence.mp3", "dummy.mp4", "init.mp4", "segment-0.",
        ".m4s", "video_init", "audio_init", "bytestart=", "byteend="
    )

    private val HEIGHT_REGEXES = listOf(
        Regex("""(?:^|[^0-9])(2160|1440|1080|720|540|480|360|240)p(?:[^a-zA-Z0-9]|$)""", RegexOption.IGNORE_CASE),
        Regex("""[?&](?:height|res|quality|q|h)=(2160|1440|1080|720|540|480|360|240)(?:&|$)""", RegexOption.IGNORE_CASE),
        Regex("""_(2160|1440|1080|720|540|480|360|240)_"""),
        Regex("""/(2160|1440|1080|720|540|480|360|240)/""")
    )

    /**
     * Lightweight SnapTube/1DM hybrid media sniffer script.
     * Avoids MutationObserver and performance API polling for fast WebView rendering.
     * - Hooks <video> and <audio> play, playing, loadedmetadata, and resize events
     * - Hooks fetch/XMLHttpRequest calls matching .m3u8 / .mpd so blob:/MSE players are captured
     * - Uses WolfyBridge @JavascriptInterface with prompt() fallback transport (SnapTube pattern)
     */
    val INJECTED_SNIFFER_JS: String = """
        (function() {
            if (window.__wolfySnifferInstalled) return;
            window.__wolfySnifferInstalled = true;

            function sendMedia(src, h, w, dur, evName, kind) {
                try {
                    if (!src || typeof src !== 'string') return;
                    if (src.indexOf('blob:') === 0 || src.indexOf('data:') === 0) return;
                    var absUrl = src;
                    try { absUrl = new URL(src, window.location.href).href; } catch (e) {}
                    if (absUrl.indexOf('http://') !== 0 && absUrl.indexOf('https://') !== 0) return;
                    var title = document.title || '';
                    var page = window.location.href || '';
                    if (window.WolfyBridge && window.WolfyBridge.onVideoEvent) {
                        window.WolfyBridge.onVideoEvent(absUrl, title, page, h || 0, w || 0, isFinite(dur) ? dur : 0, evName || 'play');
                    } else {
                        var payload = JSON.stringify({ url: absUrl, title: title, page: page, h: h || 0, dur: isFinite(dur) ? dur : 0, kind: kind || 'video' });
                        window.prompt('wolfy:media:' + payload);
                    }
                } catch (e) {}
            }

            function looksLikeManifest(u) {
                if (!u || typeof u !== 'string') return false;
                var l = u.toLowerCase();
                return l.indexOf('.m3u8') !== -1 || l.indexOf('.mpd') !== -1;
            }

            function reportElement(el, eventName) {
                try {
                    if (!el) return;
                    var tag = (el.tagName || '').toLowerCase();
                    var src = el.currentSrc || el.src || '';
                    if (!src) {
                        var s = el.querySelector && el.querySelector('source[src]');
                        if (s) src = s.src || s.getAttribute('src') || '';
                    }
                    if (src) {
                        sendMedia(src, el.videoHeight || 0, el.videoWidth || 0, el.duration || 0, eventName, tag);
                    }
                    // Also check <track kind="subtitles|captions"> on active video
                    if (tag === 'video' && el.querySelectorAll) {
                        var tracks = el.querySelectorAll('track[src]');
                        for (var t = 0; t < tracks.length && t < 3; t++) {
                            var tr = tracks[t];
                            var trSrc = tr.src || tr.getAttribute('src') || '';
                            if (trSrc && (tr.kind === 'subtitles' || tr.kind === 'captions' || !tr.kind)) {
                                sendMedia(trSrc, 0, 0, 0, 'subtitle', 'subtitle');
                            }
                        }
                    }
                } catch (e) {}
            }

            var events = ['play', 'playing', 'loadedmetadata', 'resize'];
            for (var i = 0; i < events.length; i++) {
                (function(ev) {
                    document.addEventListener(ev, function(e) {
                        var t = e && e.target;
                        if (t && t.tagName) {
                            var tn = t.tagName.toLowerCase();
                            if (tn === 'video' || tn === 'audio') reportElement(t, ev);
                        }
                    }, true);
                })(events[i]);
            }

            // Capture manifest and media streams via Content-Type headers (catches extensionless /stream?token=... URLs)
            function isMediaContentType(ct) {
                if (!ct || typeof ct !== 'string') return false;
                var l = ct.toLowerCase();
                return l.indexOf('video/') === 0 ||
                    l.indexOf('audio/') === 0 ||
                    l.indexOf('application/vnd.apple.mpegurl') !== -1 ||
                    l.indexOf('application/x-mpegurl') !== -1 ||
                    l.indexOf('application/dash+xml') !== -1 ||
                    l.indexOf('text/vtt') !== -1;
            }

            try {
                if (window.fetch) {
                    var origFetch = window.fetch;
                    window.fetch = function(input) {
                        var u = '';
                        try {
                            u = typeof input === 'string' ? input : (input && input.url);
                            if (u && looksLikeManifest(u)) sendMedia(u, 0, 0, 0, 'manifest', 'manifest');
                        } catch (e) {}
                        var p = origFetch.apply(this, arguments);
                        if (p && p.then) {
                            return p.then(function(resp) {
                                try {
                                    var ct = resp && resp.headers && resp.headers.get && resp.headers.get('content-type');
                                    var finalUrl = (resp && resp.url) || u;
                                    if (finalUrl && isMediaContentType(ct)) {
                                        sendMedia(finalUrl, 0, 0, 0, 'header', ct.indexOf('text/vtt') !== -1 ? 'subtitle' : 'stream');
                                    }
                                } catch (e) {}
                                return resp;
                            });
                        }
                        return p;
                    };
                }
            } catch (e) {}

            try {
                var origOpen = XMLHttpRequest.prototype.open;
                XMLHttpRequest.prototype.open = function(method, url) {
                    var reqUrl = String(url || '');
                    try {
                        if (reqUrl && looksLikeManifest(reqUrl)) sendMedia(reqUrl, 0, 0, 0, 'manifest', 'manifest');
                        this.__wolfyReqUrl = reqUrl;
                        if (!this.__wolfyHookedHeaders) {
                            this.__wolfyHookedHeaders = true;
                            var self = this;
                            this.addEventListener('readystatechange', function() {
                                try {
                                    if (self.readyState >= 2 && self.status >= 200 && self.status < 400) {
                                        var ct = self.getResponseHeader && self.getResponseHeader('content-type');
                                        var finalUrl = self.responseURL || self.__wolfyReqUrl || '';
                                        if (finalUrl && isMediaContentType(ct)) {
                                            sendMedia(finalUrl, 0, 0, 0, 'header', ct.indexOf('text/vtt') !== -1 ? 'subtitle' : 'stream');
                                        }
                                    }
                                } catch (e) {}
                            });
                        }
                    } catch (e) {}
                    return origOpen.apply(this, arguments);
                };
            } catch (e) {}

            // Capture any video already playing when script injects
            try {
                var vids = document.getElementsByTagName('video');
                for (var j = 0; j < vids.length; j++) {
                    var v = vids[j];
                    if (!v.paused && v.currentTime >= 0) reportElement(v, 'playing');
                }
            } catch (e) {}
        })();
    """.trimIndent()

    /**
     * Brave-style popup & popunder shield injected into WebView pages when Shields are UP.
     * - Neutralizes window.open() popunders and cross-origin hijack windows
     * - Reports blocked popup URLs back to WolfyBridge so the user can allow legitimate ones
     * - Disables common anti-popup script errors via a harmless stub window handle
     */
    fun buildPopupShieldJs(pageBaseDomain: String): String {
        val safeBase = pageBaseDomain.lowercase(Locale.US).replace("'", "")
        return """
            (function() {
                if (window.__wolfyPopupShieldInstalled) return;
                window.__wolfyPopupShieldInstalled = true;
                var baseDomain = '$safeBase';
                var origOpen = window.open;
                function extractHost(u) {
                    try { return new URL(u, window.location.href).hostname.toLowerCase(); } catch (e) { return ''; }
                }
                function isSameSite(h) {
                    if (!h || !baseDomain) return false;
                    return h === baseDomain || h.endsWith('.' + baseDomain);
                }
                function makeStubWindow() {
                    return {
                        closed: false,
                        close: function() {},
                        focus: function() {},
                        blur: function() {},
                        postMessage: function() {},
                        location: { href: '', replace: function() {}, assign: function() {} },
                        document: { open: function() {}, write: function() {}, writeln: function() {}, close: function() {} }
                    };
                }
                function notifyBlocked(url) {
                    try {
                        if (window.WolfyBridge && window.WolfyBridge.onPopupBlocked) {
                            window.WolfyBridge.onPopupBlocked(String(url || ''));
                        }
                    } catch (e) {}
                }
                var shieldedOpen = function(url, target, features) {
                    try {
                        var raw = (url === undefined || url === null) ? '' : String(url).trim();
                        if (!raw || raw === 'about:blank' || raw.indexOf('javascript:') === 0) {
                            notifyBlocked(raw);
                            return makeStubWindow();
                        }
                        var absUrl = raw;
                        try { absUrl = new URL(raw, window.location.href).href; } catch (e) {}
                        var host = extractHost(absUrl);
                        if (!isSameSite(host)) {
                            notifyBlocked(absUrl);
                            return makeStubWindow();
                        }
                        if (typeof origOpen === 'function') {
                            return origOpen.apply(window, arguments);
                        }
                        return null;
                    } catch (e) {
                        return makeStubWindow();
                    }
                };
                try {
                    Object.defineProperty(window, 'open', {
                        value: shieldedOpen,
                        writable: false,
                        configurable: true
                    });
                } catch (e) {
                    window.open = shieldedOpen;
                }
                // Neutralize common popunder globals before they attach body click listeners
                try { window.PopAds = window.PopAds || {}; } catch (e) {}
                try { window.BetterJsPop = { add: function() {}, config: function() {} }; } catch (e) {}
                // Neutralize full-viewport invisible click-jacking anchor/div overlays on capture click
                try {
                    document.addEventListener('click', function(ev) {
                        try {
                            var el = ev.target;
                            if (!el || !el.closest) return;
                            var a = el.closest('a[target="_blank"], a[href]');
                            if (!a) return;
                            var href = a.getAttribute('href') || '';
                            if (!href || href.indexOf('#') === 0 || href.indexOf('javascript:') === 0) return;
                            var style = window.getComputedStyle(a);
                            var rect = a.getBoundingClientRect();
                            var coversScreen = rect.width >= window.innerWidth * 0.85 && rect.height >= window.innerHeight * 0.7;
                            var isInvisibleOverlay = (style.position === 'fixed' || style.position === 'absolute') &&
                                (parseFloat(style.opacity || '1') <= 0.1 || coversScreen) &&
                                parseInt(style.zIndex || '0', 10) >= 999;
                            if (isInvisibleOverlay) {
                                var absHref = a.href || href;
                                if (!isSameSite(extractHost(absHref))) {
                                    ev.preventDefault();
                                    ev.stopPropagation();
                                    if (a.parentNode) a.parentNode.removeChild(a);
                                    notifyBlocked(absHref);
                                }
                            }
                        } catch (e) {}
                    }, true);
                } catch (e) {}
                // Cosmetic CSS + continuous throttled MutationObserver overlay killer (Adsterra / Monetag / 1xBet / Fake-Captcha)
                try {
                    if (!document.getElementById('__wolfyCosmeticShield')) {
                        var styleEl = document.createElement('style');
                        styleEl.id = '__wolfyCosmeticShield';
                        styleEl.textContent =
                            'a[href*="1xbet"],a[href*="melbet"],a[href*="mostbet"],a[href*="betwinner"],a[href*="jeetbuzz"],' +
                            'a[href*="parimatch"],a[href*="4rabet"],a[href*="linebet"],a[href*="baji"],' +
                            'iframe[src*="1xbet"],iframe[src*="melbet"],iframe[src*="mostbet"],iframe[src*="adsterra"],iframe[src*="monetag"],' +
                            '[id*="adsterra"],[id*="monetag"],[id*="social-bar"],[class*="social-bar"],[class*="inpage-push"],[id*="inpage-push"]' +
                            '{display:none !important;visibility:hidden !important;pointer-events:none !important;}';
                        (document.head || document.documentElement).appendChild(styleEl);
                    }
                    var adKeywords = /(1xbet|melbet|mostbet|betwinner|jeetbuzz|krikya|linebet|megapari|4rabet|parimatch|big win alert|another winner today|make your bet now|start small.*win big|cashed out|your turn!|please go to captcha to access)/i;
                    var betHrefSelector = 'a[href*="1xbet"],a[href*="melbet"],a[href*="mostbet"],a[href*="betwinner"],a[href*="jeetbuzz"],a[href*="cpmgate"],a[href*="revenuegate"],a[href*="effectivecpmgate"],a[href*="highrevenuegate"]';

                    function isAdOverlay(node) {
                        if (!node || !node.tagName) return false;
                        var cs = null;
                        try { cs = window.getComputedStyle(node); } catch (e) { return false; }
                        var pos = cs.position;
                        if (pos !== 'fixed' && pos !== 'sticky') return false;
                        var zi = parseInt(cs.zIndex || '0', 10);
                        var txt = ((node.innerText || node.textContent || '')).slice(0, 400);
                        var hasBetLink = node.querySelector && node.querySelector(betHrefSelector);
                        if (hasBetLink) return true;
                        if (adKeywords.test(txt) && (zi >= 100 || pos === 'fixed')) return true;
                        return false;
                    }

                    function sweepRoot(root) {
                        if (!root || !root.querySelectorAll) return;
                        var els = root.querySelectorAll('div,section,aside,a,iframe');
                        for (var i = 0; i < els.length; i++) {
                            var node = els[i];
                            if (node.shadowRoot) {
                                try {
                                    var sEls = node.shadowRoot.querySelectorAll('div,section,aside,a,iframe');
                                    for (var j = 0; j < sEls.length; j++) {
                                        if (isAdOverlay(sEls[j])) {
                                            sEls[j].remove();
                                        }
                                    }
                                } catch (e) {}
                            }
                            if (isAdOverlay(node)) {
                                node.remove();
                            }
                        }
                    }

                    var sweepTimer = null;
                    function scheduleSweep() {
                        if (sweepTimer) return;
                        sweepTimer = setTimeout(function() {
                            sweepTimer = null;
                            try { sweepRoot(document); } catch (e) {}
                        }, 300);
                    }

                    scheduleSweep();
                    setInterval(function() {
                        try { sweepRoot(document); } catch (e) {}
                    }, 3000);
                    if (window.MutationObserver && document.documentElement) {
                        var mo = new MutationObserver(scheduleSweep);
                        mo.observe(document.documentElement, { childList: true, subtree: true });
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    fun isSubtitleUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        val ext = lower.substringBefore('?').substringBefore('#').substringAfterLast('.', "")
        return ext in SUBTITLE_EXTENSIONS
    }

    fun isDashUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        val path = lower.substringBefore('?').substringBefore('#')
        return path.endsWith(".mpd") || lower.contains("format=mpd") || lower.contains("mime=application/dash")
    }

    fun isAudioUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        val path = lower.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "")
        return ext in AUDIO_EXTENSIONS || lower.contains("mime=audio")
    }

    fun isMediaContentType(mime: String?): Boolean {
        val clean = mime?.substringBefore(';')?.trim()?.lowercase(Locale.US).orEmpty()
        return clean.startsWith("video/") ||
            clean.startsWith("audio/") ||
            clean.contains("mpegurl") ||
            clean.contains("dash+xml") ||
            clean == "text/vtt"
    }

    fun isInitOrFragmentUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        val path = lower.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "")
        return lower.contains("init.mp4") ||
            lower.contains("video_init") ||
            lower.contains("audio_init") ||
            lower.contains("segment-0.") ||
            lower.contains("bytestart=") ||
            lower.contains("byteend=") ||
            ext == "m4s" ||
            (ext == "ts" && (lower.contains("seg") || lower.contains("chunk") || lower.contains("frag")))
    }

    fun isNoiseUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return true
        if (lower.startsWith("blob:") || lower.startsWith("data:")) return true
        if (NOISE_SUBSTRINGS.any { lower.contains(it) }) return true
        val pathPart = lower.substringBefore('?').substringBefore('#')
        val ext = pathPart.substringAfterLast('.', "")
        if (ext in NOISE_EXTENSIONS) return true
        // Tiny segment TS chunks are usually part of an HLS playlist already captured via .m3u8
        if (ext == "ts" && (lower.contains("seg") || lower.contains("chunk") || lower.contains("frag"))) return true
        return false
    }

    fun isLikelyMediaUrl(url: String, contentType: String? = null): Boolean {
        if (isSubtitleUrl(url)) return true
        if (isMediaContentType(contentType)) return true
        if (isNoiseUrl(url)) return false
        val lower = url.lowercase(Locale.US)
        val path = lower.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "")
        return ext in MEDIA_EXTENSIONS ||
            lower.contains("mime=video") ||
            lower.contains("mime=audio") ||
            lower.contains("videoplayback") ||
            lower.contains(".m3u8") ||
            lower.contains(".mpd") ||
            lower.contains("/stream?") ||
            lower.contains("/stream/") ||
            lower.contains("/hls/") ||
            lower.contains("/hls2/") ||
            lower.contains("/dash/") ||
            lower.contains("/playlist") ||
            lower.contains("/master.") ||
            lower.contains("/manifest") ||
            lower.contains("/index.txt") ||
            lower.contains("format=m3u8") ||
            lower.contains("format=mpd") ||
            lower.contains("type=m3u8")
    }

    fun isRangeStreamRequest(url: String, requestHeaders: Map<String, String>?): Boolean {
        if (requestHeaders == null) return false
        val hasRange = requestHeaders.entries.any { (k, v) ->
            k.equals("Range", ignoreCase = true) && v.startsWith("bytes=", ignoreCase = true)
        }
        if (!hasRange) return false
        val lower = url.lowercase(Locale.US)
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
        if (isAdOrTracker(lower)) return false
        val pathPart = lower.substringBefore('?').substringBefore('#')
        val ext = pathPart.substringAfterLast('.', "")
        // Skip static assets (images/fonts/scripts/styles) even if requested with Range
        if (ext in NOISE_EXTENSIONS) return false
        return true
    }

    fun inferHeightFromUrl(url: String): Int {
        val lower = url.lowercase(Locale.US)
        if (lower.contains("4k") || lower.contains("uhd")) return 2160
        for (regex in HEIGHT_REGEXES) {
            val match = regex.find(lower) ?: continue
            val value = match.groupValues.getOrNull(1)?.toIntOrNull()
            if (value != null && value in 144..4320) return value
        }
        return 0
    }

    fun isAdOrTracker(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        val host = FormatUtils.extractHost(lower)
        if (host.isBlank()) return false
        for (pattern in AD_HOST_PATTERNS) {
            if (host.contains(pattern) || lower.contains(pattern)) return true
        }
        return lower.contains("/pagead/") ||
            lower.contains("/adsense/") ||
            lower.contains("/adserver/") ||
            lower.contains("/vast.xml") ||
            lower.contains("/vmap.xml") ||
            lower.contains("popunder") ||
            lower.contains("/afu.php") ||
            lower.contains("/click.php?") ||
            lower.contains("pop-under") ||
            lower.contains("onclick.js") ||
            lower.contains("/pu.js") ||
            lower.contains("/invoke.js") ||
            lower.contains("/vignette.js") ||
            lower.contains("/inpage.js") ||
            lower.contains("/social.js") ||
            lower.contains("/tag.min.js") ||
            lower.contains("1xbet") ||
            lower.contains("melbet") ||
            lower.contains("mostbet")
    }

    /**
     * uBlock-style surrogate response for blocked ad/tracker requests.
     * Prevents layout breakage, anti-adblock freezes, and stalled video players
     * by serving harmless JS/XML/GIF stubs instead of hard network errors.
     */
    fun surrogateResponseFor(url: String): WebResourceResponse {
        val lower = url.lowercase(Locale.US)
        val path = lower.substringBefore('?').substringBefore('#')
        return when {
            lower.contains("vmap") -> WebResourceResponse(
                "application/xml",
                "utf-8",
                ByteArrayInputStream(EMPTY_VMAP_XML_BYTES)
            )
            lower.contains("vast") -> WebResourceResponse(
                "application/xml",
                "utf-8",
                ByteArrayInputStream(EMPTY_VAST_XML_BYTES)
            )
            lower.contains("imasdk") || lower.contains("ima3") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(IMA_STUB_BYTES)
            )
            lower.contains("adsbygoogle") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(ADSBYGOOGLE_STUB_BYTES)
            )
            lower.contains("googletag") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(GOOGLETAG_STUB_BYTES)
            )
            lower.contains("google-analytics") || lower.contains("gtag") || lower.contains("/ga.js") || lower.contains("analytics.js") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(GA_STUB_BYTES)
            )
            lower.contains("fbevents") || lower.contains("connect.facebook.net") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(FBEVENTS_STUB_BYTES)
            )
            lower.contains("prebid") || lower.contains("pbjs") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(PREBID_STUB_BYTES)
            )
            lower.contains("popads") || lower.contains("popunder") || lower.contains("popcash") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(POP_STUB_BYTES)
            )
            lower.contains("taboola") || lower.contains("outbrain") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(TABOOLA_STUB_BYTES)
            )
            path.endsWith(".gif") || path.endsWith(".png") || path.endsWith(".jpg") || lower.contains("pixel") || lower.contains("beacon") -> WebResourceResponse(
                "image/gif",
                null,
                ByteArrayInputStream(TRANSPARENT_GIF_BYTES)
            )
            path.endsWith(".json") -> WebResourceResponse(
                "application/json",
                "utf-8",
                ByteArrayInputStream(EMPTY_JSON_BYTES)
            )
            path.endsWith(".js") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                ByteArrayInputStream(NOOP_JS_BYTES)
            )
            else -> WebResourceResponse(
                "text/plain",
                "utf-8",
                ByteArrayInputStream(ByteArray(0))
            )
        }
    }
}
