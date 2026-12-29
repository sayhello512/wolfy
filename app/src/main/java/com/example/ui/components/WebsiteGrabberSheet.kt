package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.GrabbedCategory
import com.example.data.GrabbedLinkItem
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.OledBackground
import com.example.ui.theme.OledSurfaceContainer
import com.example.ui.theme.OledSurfaceContainerHigh
import com.example.ui.theme.OledSurfaceContainerLow

/**
 * 1DM-style Website Grabber modal sheet for batch-filtering and downloading
 * links, media, documents, archives, and images extracted from the active page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebsiteGrabberSheet(
    items: List<GrabbedLinkItem>,
    onDismiss: () -> Unit,
    onDownloadSelected: (List<GrabbedLinkItem>) -> Unit
) {
    val editable = remember(items) { mutableStateListOf<GrabbedLinkItem>().apply { addAll(items) } }
    var activeCategory by remember { mutableStateOf(GrabbedCategory.ALL) }

    val filteredIndices = editable.indices.filter { idx ->
        activeCategory == GrabbedCategory.ALL || editable[idx].category == activeCategory
    }
    val selectedCount = editable.count { it.selected }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBottomPadding = rememberSheetBottomPadding()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        containerColor = OledSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = sheetBottomPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Page Link Grabber", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${editable.size} found • $selectedCount selected",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldBright
                    )
                }
                TextButton(
                    onClick = {
                        val allFilteredSelected = filteredIndices.isNotEmpty() && filteredIndices.all { editable[it].selected }
                        filteredIndices.forEach { idx ->
                            editable[idx] = editable[idx].copy(selected = !allFilteredSelected)
                        }
                    }
                ) {
                    val allSelected = filteredIndices.isNotEmpty() && filteredIndices.all { editable[it].selected }
                    Text(if (allSelected) "None" else "Select All", color = EmeraldBright)
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GrabbedCategory.entries.forEach { cat ->
                    val count = if (cat == GrabbedCategory.ALL) editable.size else editable.count { it.category == cat }
                    val selected = activeCategory == cat
                    FilterChip(
                        selected = selected,
                        onClick = { activeCategory = cat },
                        label = { Text("${cat.label} ($count)", maxLines = 1) },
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

            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 10.dp)
            ) {
                items(filteredIndices, key = { editable[it].url }) { idx ->
                    val entry = editable[idx]
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OledSurfaceContainerLow,
                        border = BorderStroke(1.dp, if (entry.selected) EmeraldPrimary else BorderHairline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editable[idx] = entry.copy(selected = !entry.selected) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = entry.selected,
                                onCheckedChange = { checked -> editable[idx] = entry.copy(selected = checked) },
                                colors = CheckboxDefaults.colors(checkedColor = EmeraldPrimary, checkmarkColor = OledBackground)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = OledSurfaceContainerHigh
                            ) {
                                Text(
                                    text = entry.formatLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldBright,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onDownloadSelected(editable.filter { it.selected }) },
                enabled = selectedCount > 0,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary, contentColor = OledBackground),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp, top = 4.dp)
                    .height(50.dp)
                    .testTag("grabber_download_selected_button")
            ) {
                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Download Selected ($selectedCount)", fontWeight = FontWeight.Bold)
            }
        }
    }
}
