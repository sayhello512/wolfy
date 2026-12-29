package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.util.concurrent.atomic.AtomicReference
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.DownloadItem
import com.example.data.MainTab
import com.example.ui.components.BatchGrabberDialog
import com.example.ui.components.DownloadInspectorSheet
import com.example.ui.components.DownloadPreviewDialog
import com.example.ui.components.MagnetInputDialog
import com.example.ui.components.TorrentDetailsSheet
import com.example.ui.components.VideoPreviewDialog
import com.example.ui.components.WebsiteGrabberSheet
import com.example.ui.screens.BrowserScreen
import com.example.ui.screens.CapturedStreamsSheet
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.OledBackground
import com.example.ui.theme.OledSurface
import com.example.ui.theme.OledSurfaceContainerHigh
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.WolfyPalettes
import com.example.ui.theme.WolfyTheme
import com.example.ui.theme.applyWolfyThemePalette
import java.io.File

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_OPEN_BROWSER_URL = "extra_open_browser_url"
        const val EXTRA_OPEN_TAB = "extra_open_tab"
    }

    private val viewModel: WolfyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialTheme = viewModel.settings.value.appTheme
        applyWolfyThemePalette(initialTheme)
        val initialPalette = WolfyPalettes.forTheme(initialTheme)
        val initialNavColor = initialPalette.background.toArgb()
        enableEdgeToEdge(
            statusBarStyle = if (initialPalette.isLight) {
                SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            } else {
                SystemBarStyle.dark(Color.TRANSPARENT)
            },
            navigationBarStyle = if (initialPalette.isLight) {
                SystemBarStyle.light(initialNavColor, initialNavColor)
            } else {
                SystemBarStyle.dark(initialNavColor)
            }
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = initialPalette.isLight
            isAppearanceLightNavigationBars = initialPalette.isLight
        }
        handleIncomingIntent(intent)
        requestInitialPermissionsAndEnsureFolders()

        setContent {
            val currentSettings by viewModel.settings.collectAsStateWithLifecycle()
            val palette = WolfyPalettes.forTheme(currentSettings.appTheme)
            LaunchedEffect(currentSettings.appTheme) {
                applyWolfyThemePalette(currentSettings.appTheme)
                val navColor = palette.background.toArgb()
                enableEdgeToEdge(
                    statusBarStyle = if (palette.isLight) {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (palette.isLight) {
                        SystemBarStyle.light(navColor, navColor)
                    } else {
                        SystemBarStyle.dark(navColor)
                    }
                )
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = palette.isLight
                    isAppearanceLightNavigationBars = palette.isLight
                }
            }
            WolfyTheme(appTheme = currentSettings.appTheme) {
                WolfyAppRoot(
                    viewModel = viewModel,
                    onOpenFile = ::openDownloadedFile,
                    onShareFile = ::shareDownloadedFile,
                    onOpenExternalMagnet = ::openExternalMagnet,
                    onShareBackupJson = ::shareBackupJson
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun requestInitialPermissionsAndEnsureFolders() {
        val missing = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            if (androidx.core.content.ContextCompat.checkSelfPermission(
                    this,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                missing.add(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (missing.isNotEmpty()) {
            androidx.core.app.ActivityCompat.requestPermissions(this, missing.toTypedArray(), 9021)
        }
        WolfyAppContainer.get(this).downloadEngine.ensureWolfyFoldersCreated()
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 9021) {
            WolfyAppContainer.get(this).downloadEngine.ensureWolfyFoldersCreated()
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.checkClipboard()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val openTab = intent.getStringExtra(EXTRA_OPEN_TAB)
        if (openTab == "downloads") {
            intent.removeExtra(EXTRA_OPEN_TAB)
            viewModel.openDownloadsWithFilter(com.example.data.DownloadFilter.ALL)
            return
        }
        val openBrowserUrl = intent.getStringExtra(EXTRA_OPEN_BROWSER_URL)
        if (!openBrowserUrl.isNullOrBlank()) {
            intent.removeExtra(EXTRA_OPEN_BROWSER_URL)
            viewModel.openUrlInBrowser(openBrowserUrl, inNewTab = true)
            return
        }
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT)
            viewModel.handleSharedText(shared)
            return
        }
        val data = intent.data ?: return
        if (data.scheme.equals("magnet", ignoreCase = true)) {
            viewModel.openMagnetPreview(data.toString())
        }
    }

    private fun resolveSavedUri(item: DownloadItem): Uri? {
        if (item.savedPath.isBlank()) return null
        if (item.savedPath.startsWith("content://")) {
            return Uri.parse(item.savedPath)
        }
        val file = File(item.savedPath)
        if (!file.exists()) return null
        return runCatching {
            FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        }.getOrNull()
    }

    private fun openDownloadedFile(item: DownloadItem) {
        val uri = resolveSavedUri(item)
        if (uri == null) {
            viewModel.showMessage("File not found on disk")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Open with"))
        }.onFailure {
            viewModel.showMessage("No app available to open this file")
        }
    }

    private fun shareDownloadedFile(item: DownloadItem) {
        val uri = resolveSavedUri(item)
        if (uri == null) {
            viewModel.showMessage("File not found on disk")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Share ${item.fileName}"))
        }.onFailure {
            viewModel.showMessage("Unable to share file")
        }
    }

    private fun openExternalMagnet(magnetUri: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(magnetUri)))
        }.onFailure {
            viewModel.showMessage("No torrent client installed to handle magnet links")
        }
    }

    private fun shareBackupJson(json: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_SUBJECT, "Wolfy Backup JSON")
                putExtra(Intent.EXTRA_TEXT, json)
            }
            startActivity(Intent.createChooser(intent, "Export Wolfy Backup"))
        }.onFailure {
            viewModel.showMessage("Unable to export backup")
        }
    }
}

@Composable
private fun WolfyAppRoot(
    viewModel: WolfyViewModel,
    onOpenFile: (DownloadItem) -> Unit,
    onShareFile: (DownloadItem) -> Unit,
    onOpenExternalMagnet: (String) -> Unit,
    onShareBackupJson: (String) -> Unit
) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val clipboardUrl by viewModel.clipboardUrl.collectAsStateWithLifecycle()
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val extensions by viewModel.extensions.collectAsStateWithLifecycle()
    val whitelist by viewModel.whitelist.collectAsStateWithLifecycle()
    val totalBlocked by viewModel.totalBlocked.collectAsStateWithLifecycle()
    val pendingNav by viewModel.pendingBrowserNavigation.collectAsStateWithLifecycle()
    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val typeFilter by viewModel.typeFilter.collectAsStateWithLifecycle()
    val sortBy by viewModel.sortBy.collectAsStateWithLifecycle()
    val sortDirection by viewModel.sortDirection.collectAsStateWithLifecycle()
    val pendingDownload by viewModel.pendingDownload.collectAsStateWithLifecycle()
    val previewStream by viewModel.previewStream.collectAsStateWithLifecycle()
    val inspectedDownload by viewModel.inspectedDownload.collectAsStateWithLifecycle()
    val inspectedTorrent by viewModel.inspectedTorrent.collectAsStateWithLifecycle()
    val extractedStreams by viewModel.extractedStreamsSheet.collectAsStateWithLifecycle()
    val isExtracting by viewModel.isExtractingUrl.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val lastCleanup by viewModel.lastCleanup.collectAsStateWithLifecycle()
    val grabbedLinks by viewModel.grabbedLinks.collectAsStateWithLifecycle()
    val isGrabbingLinks by viewModel.isGrabbingLinks.collectAsStateWithLifecycle()

    // Keep browser WebViews alive across MainTab switches so downloads/navigation never kill active pages
    val webViews = remember { mutableStateMapOf<String, WebView>() }
    val pageUrlRefs = remember { mutableStateMapOf<String, AtomicReference<String>>() }

    LaunchedEffect(tabs) {
        val liveIds = tabs.map { it.id }.toSet()
        val stale = webViews.keys.filterNot { it in liveIds }
        stale.forEach { id ->
            pageUrlRefs.remove(id)
            webViews.remove(id)?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.destroy()
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViews.values.forEach { wv ->
                runCatching { wv.destroy() }
            }
            webViews.clear()
            pageUrlRefs.clear()
        }
    }

    var showMagnetDialog by remember { mutableStateOf(false) }
    var showBatchDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Request POST_NOTIFICATIONS on Android 13+ and legacy WRITE_EXTERNAL_STORAGE on Android 9 and below
    val context = androidx.compose.ui.platform.LocalContext.current
    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            results[Manifest.permission.WRITE_EXTERNAL_STORAGE] == false
        ) {
            viewModel.showMessage("Grant storage permission to save files to public Downloads/")
        }
    }
    LaunchedEffect(Unit) {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (needed.isNotEmpty()) {
            runtimePermLauncher.launch(needed.toTypedArray())
        }
    }

    // Zero-permission SAF .torrent file picker
    val torrentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.handleTorrentFileUri(uri)
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val activeDownloadCount = downloads.count { it.isActive }
    val navItems = listOf(
        Triple(MainTab.HOME, R.string.nav_home, Pair(Icons.Rounded.Home, Icons.Outlined.Home)),
        Triple(MainTab.BROWSER, R.string.nav_browser, Pair(Icons.Rounded.Public, Icons.Outlined.Public)),
        Triple(MainTab.DOWNLOADS, R.string.nav_downloads, Pair(Icons.Rounded.Download, Icons.Outlined.Download)),
        Triple(MainTab.SETTINGS, R.string.nav_settings, Pair(Icons.Rounded.Settings, Icons.Outlined.Settings))
    )

    val isBrowserMode = currentTab == MainTab.BROWSER

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 720.dp

        Scaffold(
            containerColor = OledBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = OledSurfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onBackground
                    )
                }
            },
            bottomBar = {
                if (!isExpanded && !isBrowserMode) {
                    NavigationBar(
                        containerColor = OledSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        navItems.forEach { (tab, labelRes, icons) ->
                            val selected = currentTab == tab
                            val label = stringResource(labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectMainTab(tab) },
                                icon = {
                                    BadgedBox(
                                        badge = {
                                            if (tab == MainTab.DOWNLOADS && activeDownloadCount > 0) {
                                                Badge(containerColor = EmeraldPrimary, contentColor = OledBackground) {
                                                    Text("$activeDownloadCount")
                                                }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = label
                                        )
                                    }
                                },
                                label = { Text(label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldBright,
                                    selectedTextColor = EmeraldBright,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpanded && !isBrowserMode) {
                    NavigationRail(
                        containerColor = OledSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navItems.forEach { (tab, labelRes, icons) ->
                            val selected = currentTab == tab
                            val label = stringResource(labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectMainTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = EmeraldBright,
                                    selectedTextColor = EmeraldBright,
                                    indicatorColor = EmeraldContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        MainTab.HOME -> HomeScreen(
                            clipboardUrl = clipboardUrl,
                            recentDownloads = downloads,
                            isExtractingUrl = isExtracting,
                            onLoadClipboardUrl = { url ->
                                viewModel.dismissClipboardBanner()
                                viewModel.handleDirectInput(url)
                            },
                            onDismissClipboard = viewModel::dismissClipboardBanner,
                            onSubmitUrl = viewModel::handleDirectInput,
                            onOpenBrowser = { viewModel.selectMainTab(MainTab.BROWSER) },
                            onOpenMagnetDialog = { showMagnetDialog = true },
                            onPickTorrentFile = {
                                torrentPickerLauncher.launch(arrayOf("application/x-bittorrent", "application/octet-stream", "*/*"))
                            },
                            onOpenBatchDialog = { showBatchDialog = true },
                            onOpenDownloadsTab = { viewModel.selectMainTab(MainTab.DOWNLOADS) },
                            onOpenCategory = viewModel::openDownloadsWithFilter,
                            onDownloadClick = viewModel::inspectDownload,
                            onPauseResume = { item ->
                                if (item.isActive) viewModel.downloadEngine.pauseDownload(item.id)
                                else viewModel.downloadEngine.resumeDownload(item.id)
                            }
                        )

                        MainTab.BROWSER -> BrowserScreen(
                            viewModel = viewModel,
                            webViews = webViews,
                            pageUrlRefs = pageUrlRefs,
                            tabs = tabs,
                            activeTabId = activeTabId,
                            bookmarks = bookmarks,
                            history = history,
                            extensions = extensions,
                            whitelist = whitelist,
                            totalBlocked = totalBlocked,
                            settings = settings,
                            isGrabbingLinks = isGrabbingLinks,
                            activeDownloadCount = activeDownloadCount,
                            pendingNavigation = pendingNav
                        )

                        MainTab.DOWNLOADS -> DownloadsScreen(
                            downloads = downloads,
                            statusFilter = statusFilter,
                            typeFilter = typeFilter,
                            sortBy = sortBy,
                            sortDirection = sortDirection,
                            onSelectStatusFilter = viewModel::setStatusFilter,
                            onSelectTypeFilter = viewModel::setTypeFilter,
                            onSelectSort = { by -> viewModel.setSort(by) },
                            onPauseAll = { viewModel.downloadEngine.pauseAll() },
                            onResumeAll = { viewModel.downloadEngine.resumeAll() },
                            onItemClick = viewModel::inspectDownload,
                            onPauseResume = { item ->
                                if (item.isActive) viewModel.downloadEngine.pauseDownload(item.id)
                                else viewModel.downloadEngine.resumeDownload(item.id)
                            },
                            onBulkPause = { ids ->
                                ids.forEach { id -> viewModel.downloadEngine.pauseDownload(id) }
                                viewModel.showMessage("Paused ${ids.size} item(s)")
                            },
                            onBulkResume = { ids ->
                                ids.forEach { id -> viewModel.downloadEngine.resumeDownload(id) }
                                viewModel.showMessage("Resumed ${ids.size} item(s)")
                            },
                            onBulkDelete = { ids, deleteFiles ->
                                ids.forEach { id -> viewModel.downloadEngine.deleteDownload(id, deleteFiles) }
                                viewModel.showMessage("Deleted ${ids.size} item(s)")
                            }
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            whitelist = whitelist,
                            totalBlocked = totalBlocked,
                            lastCleanup = lastCleanup,
                            onUpdateSettings = viewModel::updateSettings,
                            onSetDomainPartLimit = viewModel::setDomainPartLimit,
                            onRemoveDomainPartLimit = viewModel::removeDomainPartLimit,
                            onRemoveWhitelistDomain = viewModel::toggleSiteWhitelist,
                            onCleanTempFiles = viewModel::runTempCleanup,
                            onExportBackup = {
                                onShareBackupJson(viewModel.browserStore.exportBackupJson())
                            }
                        )
                    }
                }
            }
        }
    }

    // 1DM-style Download Preview Dialog
    pendingDownload?.let { req ->
        DownloadPreviewDialog(
            request = req,
            defaultThreads = settings.defaultThreads,
            onDismiss = viewModel::dismissPendingDownload,
            onConfirm = { fileName, folder, threads, startNow, referer, ua, selectedSubtitle ->
                viewModel.confirmPendingDownload(fileName, folder, threads, startNow, referer, ua, selectedSubtitle)
            }
        )
    }

    // Extracted Streams Picker Sheet (from Home URL inspection)
    extractedStreams?.let { streams ->
        CapturedStreamsSheet(
            streams = streams,
            onDismiss = viewModel::dismissExtractedStreams,
            onClearAll = viewModel::dismissExtractedStreams,
            onPreview = { stream ->
                viewModel.dismissExtractedStreams()
                viewModel.openVideoPreview(stream)
            },
            onDownload = viewModel::openDownloadPreviewFromStream
        )
    }

    // In-App Video Preview Dialog
    previewStream?.let { stream ->
        VideoPreviewDialog(
            stream = stream,
            onDismiss = viewModel::dismissVideoPreview,
            onDownload = viewModel::openDownloadPreviewFromStream
        )
    }

    // Download Actions & Properties Sheet
    inspectedDownload?.let { current ->
        val liveItem = downloads.firstOrNull { it.id == current.id } ?: current
        DownloadInspectorSheet(
            item = liveItem,
            onDismiss = { viewModel.inspectDownload(null) },
            onPauseResume = {
                if (liveItem.isActive) viewModel.downloadEngine.pauseDownload(liveItem.id)
                else viewModel.downloadEngine.resumeDownload(liveItem.id)
            },
            onCancelDownload = {
                viewModel.downloadEngine.cancelDownload(liveItem.id)
                viewModel.inspectDownload(null)
                viewModel.showMessage("Cancelled: ${liveItem.fileName}")
            },
            onRefreshLink = { viewModel.refreshLinkInBrowser(liveItem) },
            onUpdateLink = { newUrl ->
                viewModel.downloadEngine.updateDownloadUrl(liveItem.id, newUrl, restartNow = true)
                viewModel.showMessage("Updated link & resumed download")
            },
            onRedownload = {
                viewModel.downloadEngine.redownload(liveItem.id)
                viewModel.inspectDownload(null)
            },
            onRename = { newName ->
                viewModel.downloadEngine.renameDownload(liveItem.id, newName)
            },
            onOpenFile = { onOpenFile(liveItem) },
            onShareFile = { onShareFile(liveItem) },
            onDelete = { deleteFile ->
                viewModel.downloadEngine.deleteDownload(liveItem.id, deleteFile)
                viewModel.inspectDownload(null)
            }
        )
    }

    // Torrent Details Sheet
    inspectedTorrent?.let { current ->
        val liveItem = downloads.firstOrNull { it.id == current.id } ?: current
        TorrentDetailsSheet(
            item = liveItem,
            onDismiss = { viewModel.inspectDownload(null) },
            onOpenExternalMagnet = onOpenExternalMagnet,
            onDelete = {
                viewModel.downloadEngine.deleteDownload(liveItem.id, deleteFile = false)
                viewModel.inspectDownload(null)
            }
        )
    }

    // Magnet Input Dialog
    if (showMagnetDialog) {
        MagnetInputDialog(
            onDismiss = { showMagnetDialog = false },
            onSubmit = { magnet -> viewModel.openMagnetPreview(magnet) }
        )
    }

    // Batch Link Grabber Dialog
    if (showBatchDialog) {
        BatchGrabberDialog(
            defaultSubfolder = settings.defaultSubfolder,
            defaultThreads = settings.defaultThreads,
            onDismiss = { showBatchDialog = false },
            onSubmit = { raw, folder, threads ->
                viewModel.openBatchLinks(raw, folder, threads)
            }
        )
    }

    // 1DM-style Website Grabber Sheet
    grabbedLinks?.let { links ->
        val activeTab = tabs.firstOrNull { it.id == activeTabId }
        val activeUrl = activeTab?.url.orEmpty()
        WebsiteGrabberSheet(
            items = links,
            onDismiss = viewModel::dismissGrabbedLinks,
            onDownloadSelected = { selected ->
                val cookies = if (activeTab?.isIncognito == true || activeUrl.isBlank()) "" else runCatching {
                    CookieManager.getInstance().getCookie(activeUrl).orEmpty()
                }.getOrDefault("")
                val ua = webViews[activeTabId]?.settings?.userAgentString.orEmpty()
                viewModel.downloadGrabbedLinks(
                    items = selected,
                    subfolder = settings.defaultSubfolder,
                    threads = settings.defaultThreads,
                    referer = activeUrl,
                    cookies = cookies,
                    userAgent = ua
                )
            }
        )
    }
}
