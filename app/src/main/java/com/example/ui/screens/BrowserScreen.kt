package com.example.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.util.LruCache
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.MainTab
import kotlinx.coroutines.delay
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Schedule
import com.example.R
import com.example.WolfyViewModel
import com.example.browser.SnifferJs
import com.example.data.AppSettings
import com.example.data.BrowserBookmark
import com.example.data.BrowserExtension
import com.example.data.BrowserHistoryEntry
import com.example.data.BrowserTabState
import com.example.data.CapturedStream
import com.example.data.FormatUtils
import com.example.data.SearchEngine
import com.example.ui.components.rememberSheetBottomPadding
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.IncognitoAccent
import com.example.ui.theme.IncognitoContainer
import com.example.ui.theme.OledBackground
import com.example.ui.theme.OledSurface
import com.example.ui.theme.OledSurfaceContainer
import com.example.ui.theme.OledSurfaceContainerHigh
import com.example.ui.theme.OledSurfaceContainerLow

private const val MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
private const val DESKTOP_UA =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: WolfyViewModel,
    webViews: MutableMap<String, WebView>,
    pageUrlRefs: MutableMap<String, AtomicReference<String>>,
    tabs: List<BrowserTabState>,
    activeTabId: String,
    bookmarks: List<BrowserBookmark>,
    history: List<BrowserHistoryEntry>,
    extensions: List<BrowserExtension>,
    whitelist: Set<String>,
    totalBlocked: Long,
    settings: AppSettings,
    isGrabbingLinks: Boolean,
    activeDownloadCount: Int,
    pendingNavigation: Pair<String, String>?
) {
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    val focusManager = LocalFocusManager.current
    val addressFocusRequester = remember { FocusRequester() }
    val braveOrange = Color(0xFFFB542B)

    val extensionPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importExtensionFromUri(uri)
        }
    }

    var addressField by remember(activeTab.id) {
        mutableStateOf(TextFieldValue(text = activeTab.url))
    }
    var isAddressFocused by remember { mutableStateOf(false) }
    var pendingSelectAll by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showExtensionsSheet by remember { mutableStateOf(false) }
    var showAddQuickExtDialog by remember { mutableStateOf(false) }
    var showShieldDialog by remember { mutableStateOf(false) }
    var showSearchEngineSheet by remember { mutableStateOf(false) }
    var showCapturedSheet by remember { mutableStateOf(false) }
    var longPressLinkUrl by remember { mutableStateOf<String?>(null) }
    var longPressImageUrl by remember { mutableStateOf<String?>(null) }
    val clipboardManager = LocalClipboardManager.current
    val browserContext = LocalContext.current
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val exitFullscreen: () -> Unit = {
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        customFullscreenView = null
    }

    // Keep address bar in sync with page navigation only when not actively editing
    LaunchedEffect(activeTab.id, activeTab.url, isAddressFocused) {
        if (!isAddressFocused) {
            addressField = TextFieldValue(
                text = activeTab.url,
                selection = TextRange.Zero
            )
        }
    }

    // Auto-dismiss transient "Pop-up blocked" banner after 6 seconds
    LaunchedEffect(activeTab.id, activeTab.blockedPopupBannerVisible, activeTab.lastBlockedPopupUrl) {
        if (activeTab.blockedPopupBannerVisible) {
            delay(6_000L)
            viewModel.dismissBlockedPopupBanner(activeTab.id)
        }
    }

    // Select the entire URL right after focus gain (Chrome/Brave behavior)
    LaunchedEffect(pendingSelectAll) {
        if (pendingSelectAll) {
            delay(25L)
            if (isAddressFocused && addressField.text.isNotEmpty()) {
                addressField = addressField.copy(
                    selection = TextRange(0, addressField.text.length)
                )
            }
            pendingSelectAll = false
        }
    }

    // Sync third-party cookie policy live with Brave Shields toggle
    LaunchedEffect(activeTab.id, settings.blockThirdPartyCookies, activeTab.isIncognito) {
        webViews[activeTab.id]?.let { wv ->
            runCatching {
                CookieManager.getInstance()
                    .setAcceptThirdPartyCookies(wv, !activeTab.isIncognito && !settings.blockThirdPartyCookies)
            }
        }
    }

    val isBookmarked = remember(bookmarks, activeTab.url) {
        activeTab.url.isNotBlank() && bookmarks.any { it.url.equals(activeTab.url, ignoreCase = true) }
    }

    val currentHost = remember(activeTab.url) { FormatUtils.extractHost(activeTab.url) }
    val isSiteWhitelisted = remember(currentHost, whitelist) {
        currentHost.isNotBlank() && whitelist.any { currentHost == it || currentHost.endsWith(".$it") }
    }
    val shieldsActiveForSite = (settings.adBlockEnabled || settings.blockPopups) && !isSiteWhitelisted
    val hasValidParentTab = remember(activeTab.parentTabId, tabs) {
        val pid = activeTab.parentTabId
        pid != null && tabs.any { it.id == pid }
    }

    val navigateBackOrCloseChild: () -> Unit = {
        val wv = webViews[activeTab.id]
        when {
            customFullscreenView != null -> {
                exitFullscreen()
            }
            isAddressFocused -> {
                focusManager.clearFocus()
                addressField = TextFieldValue(text = activeTab.url, selection = TextRange.Zero)
            }
            wv?.canGoBack() == true || (activeTab.url.isNotBlank() && activeTab.canGoBack) -> {
                wv?.goBack()
            }
            hasValidParentTab -> {
                // Close popup / child tab and return straight to the previous page
                viewModel.closeBrowserTab(activeTab.id)
            }
            activeTab.url.isNotBlank() -> {
                // Stay in the browser and go back to Speed Dial instead of dumping user to Home
                focusManager.clearFocus()
                addressField = TextFieldValue("")
                viewModel.goBrowserHome(activeTab.id)
            }
            else -> {
                viewModel.selectMainTab(MainTab.HOME)
            }
        }
    }

    // Proper Brave-style Back behavior: exit fullscreen -> unfocus bar -> WebView back -> close popup tab -> Speed Dial -> Home
    BackHandler(enabled = true) {
        navigateBackOrCloseChild()
    }

    // Load pending external navigation (e.g., from Home or Refresh Link)
    LaunchedEffect(pendingNavigation, webViews.size, activeTab.id) {
        pendingNavigation?.let { (tabId, targetUrl) ->
            val targetWv = webViews[tabId]
            if (targetWv != null) {
                pageUrlRefs.getOrPut(tabId) { AtomicReference("") }.set(targetUrl)
                targetWv.loadUrl(targetUrl)
                viewModel.consumePendingNavigation(tabId)
            }
        }
    }

    // Apply Desktop/Mobile UA toggle live
    LaunchedEffect(activeTab.id, activeTab.isDesktopMode) {
        webViews[activeTab.id]?.let { wv ->
            val desired = if (activeTab.isDesktopMode) DESKTOP_UA else MOBILE_UA
            if (wv.settings.userAgentString != desired) {
                wv.settings.userAgentString = desired
                if (activeTab.url.isNotBlank()) wv.reload()
            }
        }
    }

    val loadUrlInActiveTab: (String) -> Unit = { raw ->
        val rawNormalized = FormatUtils.normalizeBrowserInput(raw, settings.searchEngine)
        val normalized = viewModel.upgradeToHttpsIfNeeded(rawNormalized) ?: rawNormalized
        if (normalized.isNotBlank()) {
            focusManager.clearFocus()
            addressField = TextFieldValue(text = normalized, selection = TextRange.Zero)
            val existingWv = webViews[activeTab.id]
            pageUrlRefs.getOrPut(activeTab.id) { AtomicReference("") }.set(normalized)
            // Only queue pendingNavigation if the WebView isn't mounted yet; otherwise load directly once.
            viewModel.openUrlInBrowser(normalized, inNewTab = false, triggerPendingNav = (existingWv == null))
            existingWv?.loadUrl(normalized)
        }
    }

    val accentColor = if (activeTab.isIncognito) IncognitoAccent else EmeraldPrimary
    val pillBg = if (activeTab.isIncognito) IncognitoContainer.copy(alpha = 0.65f) else OledSurfaceContainerLow

    Box(modifier = Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
    ) {
        // Top Browser Bar
        Surface(
            color = OledSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Proper browser address / search pill (select-all on tap + clear cross button)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = pillBg,
                        border = BorderStroke(
                            width = if (isAddressFocused) 1.4.dp else 1.dp,
                            color = if (isAddressFocused) accentColor.copy(alpha = 0.8f) else BorderHairline
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("browser_address_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = if (isAddressFocused && addressField.text.isNotEmpty()) 2.dp else 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when {
                                activeTab.isIncognito -> Icon(
                                    imageVector = Icons.Rounded.VisibilityOff,
                                    contentDescription = "Incognito",
                                    tint = IncognitoAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                !isAddressFocused && activeTab.url.startsWith("https://", ignoreCase = true) -> Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Secure connection",
                                    tint = EmeraldBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                !isAddressFocused && activeTab.url.startsWith("http://", ignoreCase = true) -> Icon(
                                    imageVector = Icons.Rounded.LockOpen,
                                    contentDescription = "Unencrypted HTTP connection",
                                    tint = braveOrange,
                                    modifier = Modifier.size(14.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = Color(settings.searchEngine.accentHex),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isAddressFocused) {
                                        addressFocusRequester.requestFocus()
                                    },
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (!isAddressFocused && activeTab.url.isNotBlank()) {
                                    Text(
                                        text = activeTab.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else if (addressField.text.isEmpty()) {
                                    Text(
                                        text = if (activeTab.isIncognito) {
                                            "Private search (${settings.searchEngine.shortName})"
                                        } else {
                                            "Search ${settings.searchEngine.shortName} or URL"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = addressField,
                                    onValueChange = { addressField = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        color = if (isAddressFocused) MaterialTheme.colorScheme.onBackground else Color.Transparent
                                    ),
                                    cursorBrush = SolidColor(if (isAddressFocused) accentColor else Color.Transparent),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                    keyboardActions = KeyboardActions(
                                        onGo = { loadUrlInActiveTab(addressField.text) }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(addressFocusRequester)
                                        .onFocusChanged { state ->
                                            val gainedFocus = state.isFocused && !isAddressFocused
                                            isAddressFocused = state.isFocused
                                            if (gainedFocus && addressField.text.isNotEmpty()) {
                                                pendingSelectAll = true
                                            }
                                        }
                                )
                            }
                            if (isAddressFocused && addressField.text.isNotEmpty()) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            addressField = TextFieldValue("")
                                            addressFocusRequester.requestFocus()
                                        }
                                        .testTag("browser_address_clear_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear address",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Brave-Style Shields button (total blocked ads + pop-ups badge)
                    val totalPageBlocked = activeTab.blockedOnPage + activeTab.popupsBlockedOnPage
                    IconButton(
                        onClick = { showShieldDialog = true },
                        modifier = Modifier.testTag("browser_shield_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = stringResource(R.string.cd_shield),
                                tint = if (shieldsActiveForSite) braveOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            if (totalPageBlocked > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(if (shieldsActiveForSite) braveOrange else MaterialTheme.colorScheme.onSurfaceVariant)
                                        .padding(horizontal = 3.dp)
                                ) {
                                    Text(
                                        text = if (totalPageBlocked > 99) "99" else "$totalPageBlocked",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    // Bookmark toggle
                    IconButton(
                        onClick = { viewModel.toggleBookmark(activeTab.title, activeTab.url) },
                        enabled = activeTab.url.isNotBlank(),
                        modifier = Modifier.testTag("browser_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(R.string.cd_bookmark),
                            tint = if (isBookmarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    // Stop / Reload toggle
                    IconButton(
                        onClick = {
                            if (activeTab.isLoading) {
                                webViews[activeTab.id]?.stopLoading()
                            } else {
                                viewModel.clearCapturedStreams(activeTab.id)
                                webViews[activeTab.id]?.reload()
                            }
                        },
                        enabled = activeTab.url.isNotBlank(),
                        modifier = Modifier.testTag("browser_reload_button")
                    ) {
                        Icon(
                            imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                            contentDescription = if (activeTab.isLoading) "Stop loading" else stringResource(R.string.cd_reload),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    // Overflow menu (includes Home, Downloads, Settings moved out of bottom bar)
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("browser_overflow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_more),
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            containerColor = OledSurfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nav_home)) },
                                leadingIcon = { Icon(Icons.Rounded.Home, null, tint = MaterialTheme.colorScheme.onBackground) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.selectMainTab(MainTab.HOME)
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (activeDownloadCount > 0) "${stringResource(R.string.nav_downloads)} ($activeDownloadCount)"
                                        else stringResource(R.string.nav_downloads)
                                    )
                                },
                                leadingIcon = { Icon(Icons.Rounded.Download, null, tint = EmeraldBright) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.selectMainTab(MainTab.DOWNLOADS)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.nav_settings)) },
                                leadingIcon = { Icon(Icons.Rounded.Settings, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.selectMainTab(MainTab.SETTINGS)
                                }
                            )
                            HorizontalDivider(color = BorderHairline)
                            DropdownMenuItem(
                                text = { Text("Bookmarks") },
                                leadingIcon = { Icon(Icons.Rounded.Bookmark, null, tint = MaterialTheme.colorScheme.tertiary) },
                                onClick = {
                                    showOverflowMenu = false
                                    showBookmarksSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("History") },
                                leadingIcon = { Icon(Icons.Rounded.History, null) },
                                onClick = {
                                    showOverflowMenu = false
                                    showHistorySheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Search Engine: ${settings.searchEngine.shortName}") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Color(settings.searchEngine.accentHex)) },
                                onClick = {
                                    showOverflowMenu = false
                                    showSearchEngineSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Extensions (${extensions.count { it.enabled }})") },
                                leadingIcon = { Icon(Icons.Rounded.Extension, null, tint = EmeraldBright) },
                                onClick = {
                                    showOverflowMenu = false
                                    showExtensionsSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (isGrabbingLinks) "Grabbing links…" else "Grab Page Links") },
                                leadingIcon = { Icon(Icons.Rounded.Link, null, tint = EmeraldPrimary) },
                                enabled = activeTab.url.isNotBlank() && !isGrabbingLinks,
                                onClick = {
                                    showOverflowMenu = false
                                    val wv = webViews[activeTab.id]
                                    val cookies = if (activeTab.isIncognito) "" else runCatching {
                                        CookieManager.getInstance().getCookie(activeTab.url).orEmpty()
                                    }.getOrDefault("")
                                    val ua = wv?.settings?.userAgentString.orEmpty()
                                    viewModel.grabPageLinks(activeTab.url, cookies, ua)
                                }
                            )
                            HorizontalDivider(color = BorderHairline)
                            DropdownMenuItem(
                                text = { Text("New Tab") },
                                leadingIcon = { Icon(Icons.Rounded.Add, null, tint = EmeraldPrimary) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.addTab(incognito = false)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New Incognito Tab") },
                                leadingIcon = { Icon(Icons.Rounded.VisibilityOff, null, tint = IncognitoAccent) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.addTab(incognito = true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(if (activeTab.isDesktopMode) "Mobile Site" else "Desktop Site") },
                                leadingIcon = { Icon(Icons.Rounded.DesktopWindows, null, tint = if (activeTab.isDesktopMode) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant) },
                                onClick = {
                                    showOverflowMenu = false
                                    viewModel.toggleDesktopMode(activeTab.id)
                                }
                            )
                        }
                    }
                }

                if (activeTab.isLoading && activeTab.url.isNotBlank()) {
                    LinearProgressIndicator(
                        progress = { (activeTab.loadProgress / 100f).coerceIn(0.05f, 1f) },
                        color = accentColor,
                        trackColor = OledBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                } else {
                    HorizontalDivider(color = BorderHairline)
                }
            }
        }

        // Main Browser Viewport (Speed Dial or WebView)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (activeTab.url.isBlank()) {
                SpeedDialPage(
                    isIncognito = activeTab.isIncognito,
                    settings = settings,
                    totalBlocked = totalBlocked,
                    onOpenUrl = loadUrlInActiveTab,
                    onOpenShields = { showShieldDialog = true },
                    onOpenSearchEnginePicker = { showSearchEngineSheet = true }
                )
            } else {
                // Persistent FrameLayout tab host: keeps WebViews attached and toggles VISIBLE/GONE
                // so switching tabs preserves GPU surfaces and feels instant like a real browser.
                val tabId = activeTab.id
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        }
                    },
                    update = { container ->
                        val target = webViews[tabId] ?: run {
                            val ref = pageUrlRefs.getOrPut(tabId) { AtomicReference(activeTab.url) }
                            createConfiguredWebView(
                                context = container.context,
                                tabId = tabId,
                                pageUrlRef = ref,
                                initialDesktopMode = activeTab.isDesktopMode,
                                isIncognito = activeTab.isIncognito,
                                blockThirdPartyCookies = settings.blockThirdPartyCookies,
                                viewModel = viewModel,
                                onShowFullscreen = { view, callback ->
                                    customViewCallback?.onCustomViewHidden()
                                    customFullscreenView = view
                                    customViewCallback = callback
                                },
                                onHideFullscreen = {
                                    customFullscreenView = null
                                    customViewCallback = null
                                },
                                onLongPressHit = { linkUrl, imageUrl ->
                                    longPressLinkUrl = linkUrl
                                    longPressImageUrl = imageUrl
                                }
                            ).also { created ->
                                webViews[tabId] = created
                                val initialUrl = if (pendingNavigation?.first == tabId) {
                                    pendingNavigation.second.also { viewModel.consumePendingNavigation(tabId) }
                                } else {
                                    activeTab.url
                                }
                                if (initialUrl.isNotBlank()) {
                                    ref.set(initialUrl)
                                    created.loadUrl(initialUrl)
                                }
                            }
                        }

                        if (target.parent !== container) {
                            (target.parent as? ViewGroup)?.removeView(target)
                            container.addView(
                                target,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                        if (pendingNavigation?.first == tabId) {
                            val pendingUrl = pendingNavigation.second
                            pageUrlRefs.getOrPut(tabId) { AtomicReference("") }.set(pendingUrl)
                            target.loadUrl(pendingUrl)
                            viewModel.consumePendingNavigation(tabId)
                        }
                        if (target.tag != tabId) {
                            target.tag = tabId
                        }

                        for (i in 0 until container.childCount) {
                            val child = container.getChildAt(i)
                            if (child === target) {
                                if (child.visibility != View.VISIBLE) {
                                    child.visibility = View.VISIBLE
                                    (child as? WebView)?.onResume()
                                }
                            } else {
                                if (child.visibility != View.GONE) {
                                    (child as? WebView)?.onPause()
                                    child.visibility = View.GONE
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Brave-style floating "Pop-up blocked" bar with 1-tap Allow
            androidx.compose.animation.AnimatedVisibility(
                visible = activeTab.blockedPopupBannerVisible && activeTab.lastBlockedPopupUrl.isNotBlank(),
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = OledSurfaceContainerHigh,
                    border = BorderStroke(1.dp, braveOrange.copy(alpha = 0.55f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("popup_blocked_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = braveOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pop-up blocked",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            Text(
                                text = FormatUtils.extractHost(activeTab.lastBlockedPopupUrl)
                                    .ifBlank { activeTab.lastBlockedPopupUrl },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { viewModel.allowBlockedPopup(activeTab.id) },
                            modifier = Modifier.testTag("popup_blocked_allow_button")
                        ) {
                            Text("Allow", color = braveOrange, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(
                            onClick = { viewModel.dismissBlockedPopupBanner(activeTab.id) },
                            modifier = Modifier.testTag("popup_blocked_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Browser Toolbar
        Surface(
            color = OledSurface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                HorizontalDivider(color = BorderHairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val canTriggerBack = activeTab.canGoBack || hasValidParentTab || activeTab.url.isNotBlank()
                    IconButton(
                        onClick = navigateBackOrCloseChild,
                        enabled = canTriggerBack,
                        modifier = Modifier.testTag("browser_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = if (canTriggerBack) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }

                    IconButton(
                        onClick = { webViews[activeTab.id]?.goForward() },
                        enabled = activeTab.url.isNotBlank() && activeTab.canGoForward,
                        modifier = Modifier.testTag("browser_forward_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_forward),
                            tint = if (activeTab.canGoForward) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        )
                    }

                    IconButton(
                        onClick = {
                            focusManager.clearFocus()
                            addressField = TextFieldValue("")
                            viewModel.goBrowserHome(activeTab.id)
                        },
                        modifier = Modifier.testTag("browser_home_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = stringResource(R.string.cd_home),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Tab Switcher [N]
                    IconButton(
                        onClick = { showTabSwitcher = true },
                        modifier = Modifier.testTag("browser_tab_switcher_button")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (activeTab.isIncognito) IncognitoContainer else Color.Transparent,
                            border = BorderStroke(1.8.dp, if (activeTab.isIncognito) IncognitoAccent else MaterialTheme.colorScheme.onBackground),
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${tabs.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeTab.isIncognito) IncognitoAccent else MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }

                    // Captured Video Pill (↓ N)
                    val count = activeTab.capturedStreams.size
                    Surface(
                        onClick = { showCapturedSheet = true },
                        shape = RoundedCornerShape(999.dp),
                        color = if (count > 0) EmeraldPrimary else OledSurfaceContainerHigh,
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("browser_captured_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = stringResource(R.string.cd_captured_videos),
                                tint = if (count > 0) OledBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (count > 0) OledBackground else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    // Tab Switcher Sheet
    if (showTabSwitcher) {
        val tabSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val tabSheetBottom = rememberSheetBottomPadding()
        ModalBottomSheet(
            onDismissRequest = { showTabSwitcher = false },
            sheetState = tabSheetState,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            containerColor = OledSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = tabSheetBottom)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tabs (${tabs.size})", style = MaterialTheme.typography.titleLarge)
                    Row {
                        TextButton(onClick = {
                            viewModel.addTab(incognito = true)
                            showTabSwitcher = false
                        }) {
                            Icon(Icons.Rounded.VisibilityOff, null, tint = IncognitoAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Incognito", color = IncognitoAccent)
                        }
                        TextButton(onClick = {
                            viewModel.addTab(incognito = false)
                            showTabSwitcher = false
                        }) {
                            Icon(Icons.Rounded.Add, null, tint = EmeraldPrimary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("New Tab", color = EmeraldPrimary)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 24.dp)
                ) {
                    items(tabs, key = { it.id }) { tab ->
                        val isSelected = tab.id == activeTab.id
                        val border = when {
                            isSelected && tab.isIncognito -> IncognitoAccent
                            isSelected -> EmeraldPrimary
                            else -> BorderHairline
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (tab.isIncognito) IncognitoContainer.copy(alpha = 0.4f) else OledSurfaceContainerLow,
                            border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, border),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectBrowserTab(tab.id)
                                    showTabSwitcher = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (tab.isIncognito) {
                                    Icon(Icons.Rounded.VisibilityOff, null, tint = IncognitoAccent, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tab.url.ifBlank { "Speed Dial" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { viewModel.closeBrowserTab(tab.id) }) {
                                    Icon(Icons.Rounded.Close, stringResource(R.string.cd_close), modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Bookmarks Sheet
    if (showBookmarksSheet) {
        val bmSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val bmSheetBottom = rememberSheetBottomPadding()
        ModalBottomSheet(
            onDismissRequest = { showBookmarksSheet = false },
            sheetState = bmSheetState,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            containerColor = OledSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = bmSheetBottom)
            ) {
                Text("Bookmarks", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (bookmarks.isEmpty()) {
                    Text(
                        "No bookmarks yet. Tap the star icon in the address bar to save a site.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        items(bookmarks, key = { it.id }) { bm ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = OledSurfaceContainerLow,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarksSheet = false
                                        loadUrlInActiveTab(bm.url)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Bookmark, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(bm.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { viewModel.removeBookmark(bm.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // History Sheet
    if (showHistorySheet) {
        val histSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val histSheetBottom = rememberSheetBottomPadding()
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = histSheetState,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            containerColor = OledSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = histSheetBottom)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("History (${history.size}/100)", style = MaterialTheme.typography.titleLarge)
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { viewModel.clearHistory() }) {
                            Text("Clear all", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (history.isEmpty()) {
                    Text(
                        "Your browsing history is empty. Incognito tabs never record history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        items(history, key = { it.id }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = OledSurfaceContainerLow,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistorySheet = false
                                        loadUrlInActiveTab(entry.url)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(entry.url, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Brave-Style Shields Bottom Sheet
    if (showShieldDialog) {
        val shieldSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val shieldSheetBottom = rememberSheetBottomPadding()
        val hostLabel = currentHost.ifBlank { "All Sites" }
        ModalBottomSheet(
            onDismissRequest = { showShieldDialog = false },
            sheetState = shieldSheetState,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            containerColor = OledSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = shieldSheetBottom),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (shieldsActiveForSite) braveOrange.copy(alpha = 0.16f) else OledSurfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = if (shieldsActiveForSite) braveOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = if (shieldsActiveForSite) "Shields are UP" else "Shields are DOWN",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (shieldsActiveForSite) braveOrange else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = hostLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (currentHost.isNotBlank()) {
                        Switch(
                            checked = !isSiteWhitelisted,
                            onCheckedChange = {
                                viewModel.toggleSiteWhitelist(currentHost)
                                webViews[activeTab.id]?.reload()
                            },
                            colors = SwitchDefaults.colors(
                                checkedTrackColor = braveOrange,
                                checkedThumbColor = Color.White
                            ),
                            modifier = Modifier.testTag("shield_site_toggle")
                        )
                    }
                }

                // Live Stats Row (Ads, Pop-ups, Total)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShieldStatTile(
                        label = "Ads & Trackers",
                        value = "${activeTab.blockedOnPage}",
                        accent = braveOrange,
                        modifier = Modifier.weight(1f)
                    )
                    ShieldStatTile(
                        label = "Pop-ups",
                        value = "${activeTab.popupsBlockedOnPage}",
                        accent = EmeraldBright,
                        modifier = Modifier.weight(1f)
                    )
                    ShieldStatTile(
                        label = "Total Saved",
                        value = "$totalBlocked",
                        accent = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Granular Brave Shields Controls
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = OledSurfaceContainerLow,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        ShieldToggleRow(
                            title = "Block Ads & Trackers",
                            subtitle = "uBlock-style surrogates & filter rules",
                            checked = settings.adBlockEnabled,
                            accent = braveOrange,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(adBlockEnabled = enabled) }
                            }
                        )
                        HorizontalDivider(color = BorderHairline)
                        ShieldToggleRow(
                            title = "Block Pop-ups & Redirects",
                            subtitle = "Stops popunders and click-jack tabs",
                            checked = settings.blockPopups,
                            accent = braveOrange,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(blockPopups = enabled) }
                                webViews[activeTab.id]?.reload()
                            }
                        )
                        HorizontalDivider(color = BorderHairline)
                        ShieldToggleRow(
                            title = "Block 3rd-Party Cookies",
                            subtitle = "Prevents cross-site tracking cookies",
                            checked = settings.blockThirdPartyCookies,
                            accent = braveOrange,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(blockThirdPartyCookies = enabled) }
                            }
                        )
                        HorizontalDivider(color = BorderHairline)
                        ShieldToggleRow(
                            title = "Upgrade HTTP to HTTPS",
                            subtitle = "Forces encrypted page navigation",
                            checked = settings.httpsUpgrade,
                            accent = EmeraldPrimary,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(httpsUpgrade = enabled) }
                            }
                        )
                    }
                }

                if (activeTab.lastBlockedPopupUrl.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OledSurfaceContainerLow,
                        border = BorderStroke(1.dp, braveOrange.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Last blocked pop-up", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = FormatUtils.extractHost(activeTab.lastBlockedPopupUrl)
                                        .ifBlank { activeTab.lastBlockedPopupUrl },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(onClick = {
                                showShieldDialog = false
                                viewModel.allowBlockedPopup(activeTab.id)
                            }) {
                                Text("Open", color = braveOrange, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Search Engine Picker Sheet
    if (showSearchEngineSheet) {
        SearchEngineSheet(
            selected = settings.searchEngine,
            onDismiss = { showSearchEngineSheet = false },
            onSelect = { engine ->
                viewModel.setSearchEngine(engine)
                showSearchEngineSheet = false
            }
        )
    }

    // Captured Videos Sheet
    if (showCapturedSheet) {
        CapturedStreamsSheet(
            streams = activeTab.capturedStreams,
            onDismiss = { showCapturedSheet = false },
            onClearAll = { viewModel.clearCapturedStreams(activeTab.id) },
            onPreview = { stream ->
                showCapturedSheet = false
                viewModel.openVideoPreview(stream)
            },
            onDownload = { stream ->
                showCapturedSheet = false
                viewModel.openDownloadPreviewFromStream(stream)
            }
        )
    }

    // Userscript / JS Extensions Manager Sheet
    if (showExtensionsSheet) {
        val extSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val extSheetBottom = rememberSheetBottomPadding()
        ModalBottomSheet(
            onDismissRequest = { showExtensionsSheet = false },
            sheetState = extSheetState,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            containerColor = OledSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 8.dp, bottom = extSheetBottom),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Extensions (${extensions.size})", style = MaterialTheme.typography.titleLarge)
                    Row {
                        TextButton(onClick = { showAddQuickExtDialog = true }) {
                            Icon(Icons.Rounded.Add, null, tint = EmeraldPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New", color = EmeraldPrimary)
                        }
                        TextButton(onClick = {
                            extensionPickerLauncher.launch(arrayOf("application/javascript", "text/javascript", "text/plain", "*/*"))
                        }) {
                            Icon(Icons.Rounded.FolderOpen, null, tint = EmeraldBright, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Load .js", color = EmeraldBright)
                        }
                    }
                }
                Text(
                    text = "Load local JavaScript userscripts (.js) to run inside WebView pages. Android WebView does not support native Chrome .crx binaries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (extensions.isEmpty()) {
                    Text(
                        text = "No extensions loaded yet. Tap Load .js to import a script from your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        items(extensions, key = { it.id }) { ext ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = OledSurfaceContainerLow,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ext.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "Match: ${ext.matchPattern} • ${ext.sourceLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Switch(
                                        checked = ext.enabled,
                                        onCheckedChange = { viewModel.toggleExtension(ext.id) },
                                        colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary)
                                    )
                                    IconButton(onClick = { viewModel.deleteExtension(ext.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete extension", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddQuickExtDialog) {
        var extName by remember { mutableStateOf("") }
        var extMatch by remember { mutableStateOf("*") }
        var extCode by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddQuickExtDialog = false },
            containerColor = OledSurfaceContainer,
            title = { Text("New JS Userscript") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = extName,
                        onValueChange = { extName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = extMatch,
                        onValueChange = { extMatch = it },
                        label = { Text("Match domain or *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = extCode,
                        onValueChange = { extCode = it },
                        label = { Text("JavaScript") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addQuickExtension(extName, extMatch, extCode)
                    showAddQuickExtDialog = false
                }) { Text("Save", color = EmeraldBright) }
            },
            dismissButton = {
                TextButton(onClick = { showAddQuickExtDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Fullscreen HTML5 video overlay (WebChromeClient.onShowCustomView)
    customFullscreenView?.let { fsView ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = {
                    (fsView.parent as? ViewGroup)?.removeView(fsView)
                    fsView
                },
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = exitFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    .testTag("fullscreen_exit_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Exit fullscreen",
                    tint = Color.White
                )
            }
        }
    }

    // Real Browser Long-Press Context Menu (Links & Images)
    if (longPressLinkUrl != null || longPressImageUrl != null) {
        val linkUrl = longPressLinkUrl
        val imageUrl = longPressImageUrl
        val headerUrl = linkUrl ?: imageUrl.orEmpty()
        val sheetBottom = rememberSheetBottomPadding(extraBottom = 16.dp)
        ModalBottomSheet(
            onDismissRequest = {
                longPressLinkUrl = null
                longPressImageUrl = null
            },
            containerColor = OledSurfaceContainer
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = sheetBottom),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (imageUrl != null && linkUrl != null) "Link & Image"
                    else if (imageUrl != null) "Image"
                    else "Link",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = headerUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider(color = BorderHairline)
                if (linkUrl != null) {
                    TextButton(onClick = {
                        viewModel.openUrlInBrowser(linkUrl, inNewTab = true, incognito = false)
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Open in new tab", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onBackground)
                    }
                    TextButton(onClick = {
                        viewModel.openUrlInBrowser(linkUrl, inNewTab = true, incognito = true)
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Open in incognito tab", modifier = Modifier.fillMaxWidth(), color = IncognitoAccent)
                    }
                    TextButton(onClick = {
                        clipboardManager.setText(AnnotatedString(linkUrl))
                        viewModel.showMessage("Link copied")
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Copy link address", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onBackground)
                    }
                    TextButton(onClick = {
                        viewModel.onBrowserFileDownload(linkUrl, null, null, -1L, activeTab.url, "", "")
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Download link", modifier = Modifier.fillMaxWidth(), color = EmeraldBright)
                    }
                    TextButton(onClick = {
                        runCatching {
                            browserContext.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, linkUrl)
                            }, "Share link"))
                        }
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Share link", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onBackground)
                    }
                }
                if (imageUrl != null) {
                    TextButton(onClick = {
                        viewModel.onBrowserFileDownload(imageUrl, null, "image/*", -1L, activeTab.url, "", "")
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Save image", modifier = Modifier.fillMaxWidth(), color = EmeraldBright)
                    }
                    TextButton(onClick = {
                        viewModel.openUrlInBrowser(imageUrl, inNewTab = true, incognito = false)
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Open image in new tab", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onBackground)
                    }
                    TextButton(onClick = {
                        clipboardManager.setText(AnnotatedString(imageUrl))
                        viewModel.showMessage("Image link copied")
                        longPressLinkUrl = null; longPressImageUrl = null
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text("Copy image link", modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ShieldStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = OledSurfaceContainerLow,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = accent,
                checkedThumbColor = Color.White
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchEngineSheet(
    selected: SearchEngine,
    onDismiss: () -> Unit,
    onSelect: (SearchEngine) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBottom = rememberSheetBottomPadding()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = OledSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = sheetBottom),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Search Engine", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Used when you search from the address bar or New Tab page.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
            ) {
                items(SearchEngine.entries, key = { it.name }) { engine ->
                    val isSelected = engine == selected
                    val accent = Color(engine.accentHex)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) accent.copy(alpha = 0.14f) else OledSurfaceContainerLow,
                        border = BorderStroke(
                            width = if (isSelected) 1.4.dp else 1.dp,
                            color = if (isSelected) accent else BorderHairline
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(engine) }
                            .testTag("search_engine_option_${engine.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = engine.shortName.take(2).uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = engine.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = FormatUtils.extractHost(engine.homeUrl),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private object FaviconCache {
    val memory = LruCache<String, Bitmap>(64)
    val client: okhttp3.OkHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(6, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }
}

@Composable
private fun SpeedDialPage(
    isIncognito: Boolean,
    settings: AppSettings,
    totalBlocked: Long,
    onOpenUrl: (String) -> Unit,
    onOpenShields: () -> Unit,
    onOpenSearchEnginePicker: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    val braveOrange = Color(0xFFFB542B)
    val engineAccent = Color(settings.searchEngine.accentHex)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Brave-style privacy stats pill row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onOpenShields,
                shape = RoundedCornerShape(999.dp),
                color = OledSurfaceContainer,
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.testTag("speed_dial_shields_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (settings.adBlockEnabled || settings.blockPopups) braveOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (settings.adBlockEnabled || settings.blockPopups) {
                            "Shields UP • $totalBlocked blocked"
                        } else {
                            "Shields OFF"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Surface(
                onClick = onOpenSearchEnginePicker,
                shape = RoundedCornerShape(999.dp),
                color = OledSurfaceContainer,
                border = BorderStroke(1.dp, engineAccent.copy(alpha = 0.45f)),
                modifier = Modifier.testTag("speed_dial_engine_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = engineAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = settings.searchEngine.shortName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowDropDown,
                        contentDescription = "Choose search engine",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = if (isIncognito) "Private Tab" else "New Tab",
            style = MaterialTheme.typography.headlineMedium,
            color = if (isIncognito) IncognitoAccent else MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (isIncognito) "History is not saved while browsing privately"
            else "Ads, trackers & pop-ups blocked automatically",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search ${settings.searchEngine.displayName} or paste URL") },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = if (isIncognito) IncognitoAccent else engineAccent) },
            trailingIcon = if (search.isNotEmpty()) {
                {
                    IconButton(onClick = { search = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else null,
            singleLine = true,
            shape = RoundedCornerShape(999.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onOpenUrl(search) }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = OledSurfaceContainer,
                unfocusedContainerColor = OledSurfaceContainer,
                focusedBorderColor = if (isIncognito) IncognitoAccent else engineAccent,
                unfocusedBorderColor = BorderHairline
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("speed_dial_search_input")
        )
        Spacer(Modifier.height(24.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(FormatUtils.DEFAULT_SPEED_DIALS) { dial ->
                val host = remember(dial.url) { FormatUtils.extractHost(dial.url) }
                val ctx = LocalContext.current
                var favicon by remember(host) { mutableStateOf<Bitmap?>(FaviconCache.memory.get(host)) }
                LaunchedEffect(host) {
                    if (host.isNotBlank() && favicon == null) {
                        favicon = withContext(Dispatchers.IO) {
                            FaviconCache.memory.get(host)?.let { return@withContext it }
                            val dir = File(ctx.cacheDir, "favicons").apply { mkdirs() }
                            val file = File(dir, "$host.png")
                            val decoded = if (file.exists() && file.length() > 0L) {
                                BitmapFactory.decodeFile(file.absolutePath)
                            } else {
                                runCatching {
                                    val req = okhttp3.Request.Builder()
                                        .url("https://www.google.com/s2/favicons?domain=$host&sz=128")
                                        .get()
                                        .build()
                                    FaviconCache.client.newCall(req).execute().use { resp ->
                                        if (!resp.isSuccessful) return@use null
                                        val bytes = resp.body?.bytes() ?: return@use null
                                        if (bytes.isEmpty()) return@use null
                                        file.writeBytes(bytes)
                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    }
                                }.getOrNull()
                            }
                            if (decoded != null) {
                                FaviconCache.memory.put(host, decoded)
                            }
                            decoded
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenUrl(dial.url) }
                        .padding(vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(dial.colorHex).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = favicon
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = dial.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Text(
                                text = dial.shortCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(dial.colorHex)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = dial.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private enum class CapturedSortMode(val label: String) {
    RESOLUTION("Resolution"),
    SIZE("Size"),
    NAME("Name")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapturedStreamsSheet(
    streams: List<CapturedStream>,
    onDismiss: () -> Unit,
    onClearAll: () -> Unit,
    onPreview: (CapturedStream) -> Unit,
    onDownload: (CapturedStream) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBottomPadding = rememberSheetBottomPadding()
    var showAll by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(CapturedSortMode.RESOLUTION) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val hiddenCount = remember(streams) { streams.count { it.isFiltered } }
    val visibleStreams = remember(streams, showAll, sortMode) {
        val base = if (showAll) streams else streams.filterNot { it.isFiltered }
        val videos = base.filterNot { it.isSubtitle }
        val subs = base.filter { it.isSubtitle }
        val sortedVideos = when (sortMode) {
            CapturedSortMode.RESOLUTION -> videos.sortedWith(
                compareByDescending<CapturedStream> { it.heightPx }
                    .thenByDescending { it.sizeBytes }
                    .thenByDescending { it.detectedAt }
            )
            CapturedSortMode.SIZE -> videos.sortedWith(
                compareByDescending<CapturedStream> { it.sizeBytes }
                    .thenByDescending { it.heightPx }
                    .thenBy { it.title.lowercase() }
            )
            CapturedSortMode.NAME -> videos.sortedBy { it.title.lowercase() }
        }
        val sortedSubs = when (sortMode) {
            CapturedSortMode.SIZE -> subs.sortedByDescending { it.sizeBytes }
            CapturedSortMode.NAME, CapturedSortMode.RESOLUTION -> subs.sortedBy { it.languageName.ifBlank { it.title }.lowercase() }
        }
        sortedVideos + sortedSubs
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = OledSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = sheetBottomPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Captured Streams (${visibleStreams.size})",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FilterChip(
                    selected = showAll,
                    onClick = { showAll = !showAll },
                    label = {
                        Text(
                            text = if (!showAll && hiddenCount > 0) "Show all (+$hiddenCount)" else "Show all",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldContainer,
                        selectedLabelColor = EmeraldBright,
                        containerColor = OledSurfaceContainerLow
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = showAll,
                        borderColor = BorderHairline,
                        selectedBorderColor = EmeraldPrimary
                    ),
                    modifier = Modifier.testTag("captured_show_all_chip")
                )
            }
            Spacer(Modifier.height(8.dp))

            if (visibleStreams.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (hiddenCount > 0) "$hiddenCount unverified/fragment link(s) hidden" else "No playable streams detected yet",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (hiddenCount > 0) "Toggle \"Show all\" above to inspect them." else "Tap Play on a video in the browser. Wolfy captures HLS, DASH, MP4, audio, and subtitle tracks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 10.dp)
                ) {
                    items(visibleStreams, key = { it.id }) { stream ->
                        CapturedStreamRow(
                            stream = stream,
                            onPreview = onPreview,
                            onDownload = onDownload
                        )
                    }
                }
            }

            HorizontalDivider(color = BorderHairline, thickness = 1.dp)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onClearAll,
                    enabled = streams.isNotEmpty(),
                    modifier = Modifier.testTag("captured_clear_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = if (streams.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Clear All", color = if (streams.isNotEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                }

                Box {
                    TextButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.testTag("captured_sort_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Sort,
                            contentDescription = "Sort streams",
                            modifier = Modifier.size(18.dp),
                            tint = EmeraldBright
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Sort: ${sortMode.label}", color = EmeraldBright)
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false },
                        containerColor = OledSurfaceContainerHigh
                    ) {
                        CapturedSortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        mode.label,
                                        color = if (mode == sortMode) EmeraldBright else MaterialTheme.colorScheme.onBackground
                                    )
                                },
                                leadingIcon = if (mode == sortMode) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, tint = EmeraldBright, modifier = Modifier.size(16.dp)) }
                                } else null,
                                onClick = {
                                    sortMode = mode
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("captured_close_button")
                ) {
                    Text("Close", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CapturedStreamRow(
    stream: CapturedStream,
    onPreview: (CapturedStream) -> Unit,
    onDownload: (CapturedStream) -> Unit
) {
    val iconVector = when {
        stream.isSubtitle -> Icons.Rounded.Subtitles
        stream.isAudio -> Icons.Rounded.Audiotrack
        else -> Icons.Rounded.Movie
    }
    val iconTint = when {
        stream.isSubtitle -> Color(0xFF60A5FA)
        stream.isAudio -> Color(0xFFFBBF24)
        stream.isFiltered -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> EmeraldBright
    }
    val iconBg = when {
        stream.isSubtitle -> Color(0xFF172554)
        stream.isAudio -> Color(0xFF451A03)
        stream.isFiltered -> OledSurfaceContainerHigh
        else -> EmeraldContainer
    }

    val compactDuration = FormatUtils.formatDurationCompact(stream.durationSec)
    val resolutionText = stream.resolution.ifBlank {
        if (!stream.isSubtitle && stream.qualityLabel.isNotBlank() && !stream.qualityLabel.equals(stream.formatLabel, ignoreCase = true)) {
            stream.qualityLabel
        } else ""
    }
    val displayTitle = if (stream.isSubtitle && stream.languageName.isNotBlank()) {
        stream.languageName
    } else {
        stream.title
    }
    val cleanUrl = stream.url.removePrefix("https://").removePrefix("http://")

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (stream.isFiltered) OledSurfaceContainerLow.copy(alpha = 0.72f) else OledSurfaceContainerLow,
        border = BorderStroke(1.dp, if (stream.isSubtitle) Color(0xFF1E3A8A).copy(alpha = 0.65f) else BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = if (stream.isSubtitle) "Subtitle" else if (stream.isAudio) "Audio" else "Video",
                    tint = iconTint,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StreamPill(
                        text = stream.formatLabel,
                        bg = if (stream.isSubtitle) Color(0xFF1E3A8A) else EmeraldContainer,
                        fg = if (stream.isSubtitle) Color(0xFF93C5FD) else EmeraldBright
                    )
                    if (resolutionText.isNotBlank()) {
                        StreamPill(resolutionText, OledSurfaceContainerHigh, MaterialTheme.colorScheme.onBackground)
                    }
                    if (stream.isSubtitle && stream.language.isNotBlank()) {
                        StreamPill(stream.language.uppercase(), OledSurfaceContainerHigh, MaterialTheme.colorScheme.onBackground)
                    }
                    if (stream.isFiltered) {
                        StreamPill("Filtered", OledSurfaceContainerHigh, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (stream.isProbing) {
                        CircularProgressIndicator(
                            strokeWidth = 1.5.dp,
                            color = EmeraldBright,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                val metaParts = buildList {
                    if (stream.sizeBytes > 0L) {
                        add((if (stream.isEstimatedSize) "~" else "") + FormatUtils.formatBytes(stream.sizeBytes))
                    }
                    if (stream.segmentCount > 0) {
                        add("${stream.segmentCount} parts")
                    }
                    if (compactDuration.isNotBlank()) {
                        add(compactDuration)
                    }
                }
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts.joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBright.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = cleanUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!stream.isSubtitle) {
                IconButton(
                    onClick = { onPreview(stream) },
                    modifier = Modifier.testTag("captured_preview_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_preview_video),
                        tint = EmeraldBright
                    )
                }
            }
            IconButton(
                onClick = { onDownload(stream) },
                modifier = Modifier.testTag("captured_download_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = stringResource(R.string.action_download),
                    tint = if (stream.isSubtitle) Color(0xFF60A5FA) else EmeraldPrimary
                )
            }
        }
    }
}

@Composable
private fun StreamPill(text: String, bg: Color, fg: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createConfiguredWebView(
    context: android.content.Context,
    tabId: String,
    pageUrlRef: AtomicReference<String>,
    initialDesktopMode: Boolean,
    isIncognito: Boolean,
    blockThirdPartyCookies: Boolean,
    viewModel: WolfyViewModel,
    onShowFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onHideFullscreen: () -> Unit,
    onLongPressHit: (linkUrl: String?, imageUrl: String?) -> Unit = { _, _ -> }
): WebView {
    // Never access a lateinit var webView inside WebView(ctx).apply { ... }
    return WebView(context).apply {
        tag = tabId
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = !isIncognito
            databaseEnabled = !isIncognito
            mediaPlaybackRequiresUserGesture = false
            useWideViewPort = true
            loadWithOverviewMode = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            setSupportMultipleWindows(true)
            // Brave-style: block JS scripts from spawning popup windows automatically
            javaScriptCanOpenWindowsAutomatically = false
            cacheMode = if (isIncognito) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = if (initialDesktopMode) DESKTOP_UA else MOBILE_UA
        }

        // Only adjust per-WebView third-party cookie policy; never disable the global CookieManager singleton.
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, !isIncognito && !blockThirdPartyCookies)

        val localWebView = this

        // Real browser long-press context menu for links & images (with SRC_IMAGE_ANCHOR_TYPE + DOM fallback)
        isLongClickable = true
        var lastTouchX = 0f
        var lastTouchY = 0f
        setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_DOWN || ev.action == MotionEvent.ACTION_MOVE) {
                lastTouchX = ev.x
                lastTouchY = ev.y
            }
            false
        }
        setOnLongClickListener {
            val hit = localWebView.hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    val href = hit.extra?.takeIf { it.startsWith("http", true) }
                    if (href != null) {
                        onLongPressHit(href, null)
                        true
                    } else false
                }
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val img = hit.extra?.takeIf { it.startsWith("http", true) }
                    if (img != null) {
                        onLongPressHit(null, img)
                        true
                    } else false
                }
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val img = hit.extra?.takeIf { it.startsWith("http", true) }
                    val mainHandler = Handler(Looper.getMainLooper()) { message ->
                        val href = message.data?.getString("url")?.takeIf { it.startsWith("http", true) }
                        if (href != null || img != null) {
                            onLongPressHit(href, img)
                        }
                        true
                    }
                    val msg = Message.obtain(mainHandler)
                    localWebView.requestFocusNodeHref(msg)
                    true
                }
                else -> {
                    // Fallback for nested HTML links (<a><div>...</div></a>) where hitTestResult is UNKNOWN_TYPE
                    val density = localWebView.resources.displayMetrics.density.coerceAtLeast(1f)
                    val cssX = (lastTouchX / density).toInt()
                    val cssY = (lastTouchY / density).toInt()
                    val js = """
                        (function() {
                            var el = document.elementFromPoint($cssX, $cssY);
                            if (!el) return '';
                            var a = el.closest ? el.closest('a[href]') : null;
                            var img = (el.tagName === 'IMG' ? el : (el.closest ? el.closest('img[src]') : null)) || (a && a.querySelector ? a.querySelector('img[src]') : null);
                            var href = (a && a.href) ? a.href : '';
                            var src = (img && (img.currentSrc || img.src)) ? (img.currentSrc || img.src) : '';
                            if (!href && !src) return '';
                            return JSON.stringify({ href: href, img: src });
                        })();
                    """.trimIndent()
                    localWebView.evaluateJavascript(js) { raw ->
                        val cleaned = raw?.trim().orEmpty()
                        if (cleaned.length > 2 && cleaned != "null" && cleaned != "\"\"") {
                            runCatching {
                                val decoded = org.json.JSONTokener(cleaned).nextValue() as? String ?: return@runCatching
                                val obj = JSONObject(decoded)
                                val href = obj.optString("href").takeIf { it.startsWith("http", true) }
                                val img = obj.optString("img").takeIf { it.startsWith("http", true) }
                                if (href != null || img != null) {
                                    onLongPressHit(href, img)
                                }
                            }
                        }
                    }
                    true
                }
            }
        }

        // Capture direct downloadable file links (PDF, APK, ZIP, DOC, MP4, etc.) clicked in WebView
        setDownloadListener { url, userAgent, contentDisposition, mimetype, contentLength ->
            if (!url.isNullOrBlank()) {
                val cookies = if (isIncognito) "" else runCatching {
                    CookieManager.getInstance().getCookie(url).orEmpty()
                }.getOrDefault("")
                val referer = pageUrlRef.get().orEmpty()
                viewModel.onBrowserFileDownload(
                    url = url,
                    contentDisposition = contentDisposition,
                    mimeType = mimetype,
                    contentLength = contentLength,
                    referer = referer,
                    cookies = cookies,
                    userAgent = userAgent.orEmpty().ifBlank { localWebView.settings.userAgentString.orEmpty() }
                )
            }
        }

        addJavascriptInterface(
            object {
                @JavascriptInterface
                fun onVideoEvent(
                    src: String,
                    title: String,
                    pageUrl: String,
                    videoHeight: Int,
                    @Suppress("UNUSED_PARAMETER") videoWidth: Int,
                    duration: Double,
                    @Suppress("UNUSED_PARAMETER") eventName: String
                ) {
                    localWebView.post {
                        val cookies = if (isIncognito) "" else runCatching {
                            CookieManager.getInstance().getCookie(src).orEmpty()
                        }.getOrDefault("")
                        val ua = localWebView.settings.userAgentString.orEmpty()
                        viewModel.onVideoCaptured(
                            tabId = tabId,
                            url = src,
                            title = title,
                            pageUrl = pageUrl.ifBlank { pageUrlRef.get().orEmpty() },
                            heightPx = videoHeight,
                            durationSec = duration,
                            cookies = cookies,
                            userAgent = ua
                        )
                    }
                }

                @JavascriptInterface
                fun onPopupBlocked(blockedUrl: String) {
                    localWebView.post {
                        val currentPageUrl = pageUrlRef.get().orEmpty()
                        if (viewModel.shouldBlockPopups(currentPageUrl)) {
                            viewModel.recordPopupBlocked(
                                tabId = tabId,
                                popupUrl = blockedUrl,
                                showBanner = true
                            )
                        }
                    }
                }
            },
            "WolfyBridge"
        )

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                view ?: return
                val u = view.url.orEmpty()
                if (u.isNotBlank()) pageUrlRef.set(u)
                viewModel.updateTabNavigation(
                    tabId = tabId,
                    url = u,
                    title = view.title.orEmpty(),
                    isLoading = newProgress in 1..99,
                    progress = newProgress,
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward()
                )
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                view ?: return
                viewModel.updateTabNavigation(
                    tabId = tabId,
                    url = view.url.orEmpty(),
                    title = title.orEmpty(),
                    isLoading = view.progress in 1..99,
                    progress = view.progress,
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward()
                )
            }

            // SnapTube-style prompt() fallback bridge transport if @JavascriptInterface is shadowed
            override fun onJsPrompt(
                view: WebView?,
                url: String?,
                message: String?,
                defaultValue: String?,
                result: JsPromptResult?
            ): Boolean {
                if (message != null && message.startsWith("wolfy:media:")) {
                    val jsonStr = message.removePrefix("wolfy:media:")
                    runCatching {
                        val obj = JSONObject(jsonStr)
                        val mediaUrl = obj.optString("url")
                        if (mediaUrl.isNotBlank()) {
                            localWebView.post {
                                val cookies = if (isIncognito) "" else runCatching {
                                    CookieManager.getInstance().getCookie(mediaUrl).orEmpty()
                                }.getOrDefault("")
                                viewModel.onVideoCaptured(
                                    tabId = tabId,
                                    url = mediaUrl,
                                    title = obj.optString("title"),
                                    pageUrl = obj.optString("page").ifBlank { pageUrlRef.get().orEmpty() },
                                    heightPx = obj.optInt("h", 0),
                                    durationSec = obj.optDouble("dur", 0.0),
                                    cookies = cookies,
                                    userAgent = localWebView.settings.userAgentString.orEmpty()
                                )
                            }
                        }
                    }
                    result?.confirm("ok")
                    return true
                }
                return super.onJsPrompt(view, url, message, defaultValue, result)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    onShowFullscreen(view, callback)
                } else {
                    super.onShowCustomView(view, callback)
                }
            }

            override fun onHideCustomView() {
                onHideFullscreen()
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val currentPageUrl = pageUrlRef.get().orEmpty()
                val blockPopupsHere = viewModel.shouldBlockPopups(currentPageUrl)
                // Immediately reject automatic/non-gesture popups when Brave Shields popup blocking is ON
                if (blockPopupsHere && !isUserGesture) {
                    viewModel.recordPopupBlocked(tabId, "", showBanner = false)
                    return false
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val handled = AtomicBoolean(false)
                val tempWebView = WebView(context).apply {
                    fun handlePopupTarget(popupView: WebView?, targetUrl: String) {
                        if (!handled.compareAndSet(false, true)) return
                        val cleanUrl = targetUrl.trim()
                        if (cleanUrl.isNotBlank()) {
                            val pageUrl = pageUrlRef.get().orEmpty()
                            val shieldsOn = viewModel.shouldBlockPopups(pageUrl)
                            when {
                                cleanUrl.startsWith("magnet:?", ignoreCase = true) -> {
                                    viewModel.openMagnetPreview(cleanUrl)
                                }
                                !(cleanUrl.startsWith("http://", true) || cleanUrl.startsWith("https://", true)) -> {
                                    // Drop non-HTTP(S) ad scheme traps silently
                                }
                                viewModel.shouldBlockUrl(pageUrl, cleanUrl) -> {
                                    viewModel.recordAdBlocked(tabId)
                                    viewModel.recordPopupBlocked(tabId, cleanUrl, showBanner = false)
                                }
                                shieldsOn && (isDialog || !FormatUtils.isSameSite(pageUrl, cleanUrl)) -> {
                                    // Block cross-site popup windows and offer 1-tap Allow banner
                                    viewModel.recordPopupBlocked(tabId, cleanUrl, showBanner = true)
                                }
                                else -> {
                                    // Legitimate same-site new tab: record parentTabId so Back returns to previous page
                                    viewModel.openUrlInBrowser(
                                        url = cleanUrl,
                                        inNewTab = true,
                                        incognito = isIncognito,
                                        parentTabId = tabId
                                    )
                                }
                            }
                        }
                        popupView?.post { runCatching { popupView.stopLoading(); popupView.destroy() } }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            popupView: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            handlePopupTarget(popupView, request?.url?.toString().orEmpty())
                            return true
                        }

                        override fun onPageStarted(popupView: WebView?, url: String?, favicon: Bitmap?) {
                            if (!url.isNullOrBlank() && !url.equals("about:blank", ignoreCase = true)) {
                                handlePopupTarget(popupView, url)
                            }
                        }
                    }
                }
                // Guard against empty popups that never trigger navigation
                tempWebView.postDelayed({
                    if (handled.compareAndSet(false, true)) {
                        runCatching { tempWebView.stopLoading(); tempWebView.destroy() }
                    }
                }, 4_000L)
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        webViewClient = object : WebViewClient() {
            // Keep shouldInterceptRequest lock-free: NEVER call CookieManager or view.url here!
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                val currentPageUrl = pageUrlRef.get().orEmpty()
                    .ifBlank { request.requestHeaders["Referer"].orEmpty() }
                if (viewModel.shouldBlockUrl(currentPageUrl, reqUrl)) {
                    viewModel.recordAdBlocked(tabId)
                    return SnifferJs.surrogateResponseFor(reqUrl)
                }
                // 1DM-style passive request sniffer: catches HLS/DASH/MP4/audio/subtitles + Range: bytes= iframe/extensionless video streams
                val isInitFrag = SnifferJs.isInitOrFragmentUrl(reqUrl)
                val isMedia = SnifferJs.isLikelyMediaUrl(reqUrl)
                val isRangeVideo = SnifferJs.isRangeStreamRequest(reqUrl, request.requestHeaders)
                if ((isMedia || isRangeVideo || isInitFrag) && !SnifferJs.isAdOrTracker(reqUrl)) {
                    val capturedPageUrl = request.requestHeaders["Referer"].orEmpty()
                        .ifBlank { currentPageUrl }
                    localWebView.post {
                        val cookies = if (isIncognito) "" else runCatching {
                            CookieManager.getInstance().getCookie(reqUrl).orEmpty()
                        }.getOrDefault("")
                        val ua = localWebView.settings.userAgentString.orEmpty()
                        val pageTitle = localWebView.title.orEmpty()
                        viewModel.onVideoCaptured(
                            tabId = tabId,
                            url = reqUrl,
                            title = pageTitle,
                            pageUrl = capturedPageUrl,
                            heightPx = SnifferJs.inferHeightFromUrl(reqUrl),
                            durationSec = 0.0,
                            cookies = cookies,
                            userAgent = ua,
                            isFiltered = isInitFrag && !isMedia && !isRangeVideo
                        )
                    }
                }
                return null
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("magnet:?", ignoreCase = true)) {
                    viewModel.openMagnetPreview(url)
                    return true
                }
                if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                    // Block ad-triggered app/intent/market redirects
                    return true
                }
                val currentPageUrl = pageUrlRef.get().orEmpty()
                if (request.isForMainFrame && viewModel.shouldBlockUrl(currentPageUrl, url)) {
                    viewModel.recordAdBlocked(tabId)
                    viewModel.recordPopupBlocked(tabId, url, showBanner = false)
                    return true
                }
                if (request.isForMainFrame) {
                    val upgraded = viewModel.upgradeToHttpsIfNeeded(url)
                    if (upgraded != null) {
                        view?.loadUrl(upgraded)
                        return true
                    }
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                view ?: return
                val startedUrl = url.orEmpty()
                if (startedUrl.isNotBlank()) pageUrlRef.set(startedUrl)
                view.evaluateJavascript(SnifferJs.INJECTED_SNIFFER_JS, null)
                if (viewModel.shouldBlockPopups(startedUrl)) {
                    view.evaluateJavascript(
                        SnifferJs.buildPopupShieldJs(FormatUtils.extractBaseDomain(startedUrl)),
                        null
                    )
                }
                viewModel.updateTabNavigation(
                    tabId = tabId,
                    url = startedUrl,
                    title = view.title.orEmpty(),
                    isLoading = true,
                    progress = 10,
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward()
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                view ?: return
                val finalUrl = url.orEmpty()
                if (finalUrl.isNotBlank()) pageUrlRef.set(finalUrl)
                view.evaluateJavascript(SnifferJs.INJECTED_SNIFFER_JS, null)
                if (viewModel.shouldBlockPopups(finalUrl)) {
                    view.evaluateJavascript(
                        SnifferJs.buildPopupShieldJs(FormatUtils.extractBaseDomain(finalUrl)),
                        null
                    )
                }
                val finalTitle = view.title.orEmpty()
                // Inject enabled matching JS userscript extensions
                if (!isIncognito) {
                    viewModel.matchingExtensionsForUrl(finalUrl).forEach { ext ->
                        view.evaluateJavascript(ext.scriptContent, null)
                    }
                }
                viewModel.updateTabNavigation(
                    tabId = tabId,
                    url = finalUrl,
                    title = finalTitle,
                    isLoading = false,
                    progress = 100,
                    canGoBack = view.canGoBack(),
                    canGoForward = view.canGoForward()
                )
                viewModel.recordHistoryIfNotIncognito(tabId, finalTitle, finalUrl)
            }
        }
    }
}
