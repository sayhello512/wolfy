package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppSettings
import com.example.data.AppTheme
import com.example.data.DownloadSubfolder
import com.example.data.FormatUtils
import com.example.data.SearchEngine
import com.example.engine.CleanupResult
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.OledBackground
import com.example.ui.theme.OledSurfaceContainer
import com.example.ui.theme.OledSurfaceContainerLow
import com.example.ui.theme.WolfyPalettes

@Composable
fun SettingsScreen(
    settings: AppSettings,
    whitelist: Set<String>,
    totalBlocked: Long,
    lastCleanup: CleanupResult?,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSetDomainPartLimit: (String, Int) -> Unit,
    onRemoveDomainPartLimit: (String) -> Unit,
    onRemoveWhitelistDomain: (String) -> Unit,
    onCleanTempFiles: () -> Unit,
    onExportBackup: () -> Unit
) {
    var showAddDomainLimitDialog by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBackground)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.nav_settings),
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            // Dedicated Collapsible Theme Section (10 themes)
            item {
                var showThemes by remember { mutableStateOf(false) }
                SettingsCard(title = "Theme", icon = Icons.Rounded.Palette) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = settings.appTheme.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = EmeraldBright
                            )
                            Text(
                                text = "${AppTheme.entries.size} themes available",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showThemes = !showThemes }) {
                            Text(if (showThemes) "Hide" else "Choose Theme", color = EmeraldBright)
                        }
                    }
                    if (showThemes) {
                        Spacer(Modifier.height(4.dp))
                        val rows = AppTheme.entries.chunked(2)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            rows.forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { theme ->
                                        ThemeSwatchCard(
                                            theme = theme,
                                            selected = settings.appTheme == theme,
                                            onClick = { onUpdateSettings { it.copy(appTheme = theme) } },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Engine & Queue Settings
            item {
                SettingsCard(title = "Download Engine", icon = Icons.Rounded.Speed) {
                    Text(
                        text = "Default Thread Count",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 4, 8, 16).forEach { count ->
                            val selected = settings.defaultThreads == count
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(defaultThreads = count) } },
                                label = { Text("${count}x") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = BorderHairline,
                                    selectedBorderColor = EmeraldPrimary
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_thread_${count}x")
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("Default Save Subfolder", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DownloadSubfolder.entries.forEach { folder ->
                            val selected = settings.defaultSubfolder == folder
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(defaultSubfolder = folder) } },
                                label = { Text(folder.label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = BorderHairline,
                                    selectedBorderColor = EmeraldPrimary
                                )
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text("Max Concurrent Downloads (${settings.maxConcurrentDownloads})", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (1..5).forEach { n ->
                            val selected = settings.maxConcurrentDownloads == n
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(maxConcurrentDownloads = n) } },
                                label = { Text("$n") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (settings.speedLimitKbps == 0) "Speed Limit: Unlimited"
                        else "Speed Limit: ${settings.speedLimitKbps} KB/s",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Off", 512 to "512K", 1024 to "1M", 2048 to "2M", 5120 to "5M").forEach { (kbps, label) ->
                            val selected = settings.speedLimitKbps == kbps
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(speedLimitKbps = kbps) } },
                                label = { Text(label, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                )
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Download Notification Popup", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Show live download progress popup in the notification shade",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.showDownloadPopups,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(showDownloadPopups = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Wi-Fi Only Queue", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Pause automatic queue starts on cellular data",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.wifiOnly,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(wifiOnly = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary)
                        )
                    }
                }
            }

            // Retry Rules & Per-Domain Part Limits (1DM pattern)
            item {
                SettingsCard(title = "Retry & Domain Limits", icon = Icons.Rounded.Tune) {
                    Text("Max Retries (${settings.maxRetries})", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(2, 4, 6, 8).forEach { n ->
                            val selected = settings.maxRetries == n
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(maxRetries = n) } },
                                label = { Text("${n}x") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text("Retry Delay (${settings.retryDelaySec}s)", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 5, 10).forEach { sec ->
                            val selected = settings.retryDelaySec == sec
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(retryDelaySec = sec) } },
                                label = { Text("${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Per-Domain Part Limits", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Cap threads on strict CDNs to avoid HTTP 429 bans",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { showAddDomainLimitDialog = true },
                            modifier = Modifier.testTag("settings_add_domain_limit_button")
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = EmeraldBright, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", color = EmeraldBright)
                        }
                    }
                    if (settings.domainPartLimits.isNotEmpty()) {
                        settings.domainPartLimits.entries.sortedBy { it.key }.forEach { (domain, parts) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = OledSurfaceContainerLow,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("$domain • max ${parts}x", style = MaterialTheme.typography.labelMedium)
                                    IconButton(onClick = { onRemoveDomainPartLimit(domain) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Remove limit", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Browser & Brave-Style Shields
            item {
                SettingsCard(title = "Browser & Shields", icon = Icons.Rounded.Shield) {
                    Text("Default Search Engine", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchEngine.entries.forEach { engine ->
                            val selected = settings.searchEngine == engine
                            FilterChip(
                                selected = selected,
                                onClick = { onUpdateSettings { it.copy(searchEngine = engine) } },
                                label = { Text(engine.displayName, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = BorderHairline,
                                    selectedBorderColor = EmeraldPrimary
                                ),
                                modifier = Modifier.testTag("settings_search_engine_${engine.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Block Ads & Trackers", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "$totalBlocked ads, trackers & pop-ups blocked total",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBright
                            )
                        }
                        Switch(
                            checked = settings.adBlockEnabled,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(adBlockEnabled = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Block Pop-ups & Redirects", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Stop unwanted popunder tabs and click-jack overlays",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.blockPopups,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(blockPopups = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Block 3rd-Party Cookies", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Prevent cross-site tracking cookies in WebView",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.blockThirdPartyCookies,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(blockThirdPartyCookies = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Upgrade HTTP to HTTPS", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Prefer encrypted connections when navigating",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.httpsUpgrade,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(httpsUpgrade = checked) } },
                            colors = SwitchDefaults.colors(checkedTrackColor = EmeraldPrimary)
                        )
                    }

                    if (whitelist.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Whitelisted Domains", style = MaterialTheme.typography.titleSmall)
                        whitelist.sorted().forEach { domain ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = OledSurfaceContainerLow,
                                border = BorderStroke(1.dp, BorderHairline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(domain, style = MaterialTheme.typography.labelMedium)
                                    IconButton(onClick = { onRemoveWhitelistDomain(domain) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Remove", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Storage & Hygiene
            item {
                SettingsCard(title = "Storage & Hygiene", icon = Icons.Rounded.Folder) {
                    Text(
                        text = "Downloads are saved to public storage: Downloads/${settings.defaultSubfolder.folderName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (lastCleanup != null) {
                        Text(
                            text = "Last cleanup: ${lastCleanup.removedFiles} item(s), freed ${FormatUtils.formatBytes(lastCleanup.reclaimedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldBright
                        )
                    }
                    Button(
                        onClick = onCleanTempFiles,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldContainer,
                            contentColor = EmeraldBright
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_cleanup_button")
                    ) {
                        Icon(Icons.Rounded.CleaningServices, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_clean_temp))
                    }
                    OutlinedButton(
                        onClick = onExportBackup,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_export_button")
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Bookmarks & Settings JSON", color = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }

            // About
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = OledSurfaceContainerLow,
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Wolfy Download Manager", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Pure-Kotlin HTTP, HLS & MediaMuxer engine",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "v0.5.0",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldBright
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddDomainLimitDialog) {
        var domainInput by remember { mutableStateOf("") }
        var selectedParts by remember { mutableStateOf(2) }
        AlertDialog(
            onDismissRequest = { showAddDomainLimitDialog = false },
            containerColor = OledSurfaceContainer,
            title = { Text("Per-Domain Part Limit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = domainInput,
                        onValueChange = { domainInput = it },
                        label = { Text("Domain (e.g. archive.org)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Max concurrent parts", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1, 2, 4, 8).forEach { count ->
                            val selected = selectedParts == count
                            FilterChip(
                                selected = selected,
                                onClick = { selectedParts = count },
                                label = { Text("${count}x") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldContainer,
                                    selectedLabelColor = EmeraldBright,
                                    containerColor = OledSurfaceContainerLow
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onSetDomainPartLimit(domainInput, selectedParts)
                        showAddDomainLimitDialog = false
                    }
                ) { Text("Save", color = EmeraldBright) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDomainLimitDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = OledSurfaceContainer,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleLarge)
            }
            content()
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    theme: AppTheme,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = WolfyPalettes.forTheme(theme)
    val borderColor = if (selected) palette.primary else BorderHairline
    val borderWidth = if (selected) 2.dp else 1.dp

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceContainerLow,
        border = BorderStroke(borderWidth, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("settings_theme_${theme.name.lowercase()}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Miniature live app preview strip
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary)
                            )
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.inkPrimary.copy(alpha = 0.85f))
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected theme",
                                    tint = if (palette.isLight) Color.White else palette.background,
                                    modifier = Modifier.size(11.dp)
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .width(16.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(palette.primaryContainer)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(palette.surfaceContainer)
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .width(42.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(palette.inkSecondary.copy(alpha = 0.6f))
                        )
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.primary)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = theme.displayName,
                style = MaterialTheme.typography.labelLarge,
                color = palette.inkPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = theme.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = palette.inkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
