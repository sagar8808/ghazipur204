package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.engine.ImageProcessor
import com.example.model.BulkImageItem
import com.example.model.BulkItemStatus
import com.example.model.ImageFormat
import com.example.ui.BulkConfigState
import com.example.ui.BulkResizeMode
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen
import kotlin.math.roundToInt

@Composable
fun BulkScreen(
    items: List<BulkImageItem>,
    config: BulkConfigState,
    isProcessing: Boolean,
    progress: Float,
    onAddImages: () -> Unit,
    onClearQueue: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onUpdateConfig: ((BulkConfigState) -> BulkConfigState) -> Unit,
    onProcessAll: () -> Unit,
    onDownloadSingle: (BulkImageItem) -> Unit,
    onDownloadAllZip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val doneCount = items.count { it.status == BulkItemStatus.DONE }
    val failedCount = items.count { it.status == BulkItemStatus.FAILED }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Bulk Image Resizer", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${items.size} image(s) in queue",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (items.isNotEmpty()) {
                        TextButton(
                            onClick = onClearQueue,
                            modifier = Modifier.testTag("bulk_clear_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Clear")
                        }
                    }
                    FilledTonalButton(
                        onClick = onAddImages,
                        modifier = Modifier.testTag("bulk_add_images_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add")
                    }
                }
            }
        }

        // Batch Settings Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Batch Settings", style = MaterialTheme.typography.titleMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BulkResizeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = config.mode == mode,
                                onClick = { onUpdateConfig { it.copy(mode = mode) } },
                                label = { Text(mode.label, maxLines = 1) },
                                modifier = Modifier.weight(1f).testTag("bulk_mode_${mode.name.lowercase()}")
                            )
                        }
                    }

                    when (config.mode) {
                        BulkResizeMode.EXACT_DIMENSIONS -> {
                            var wText by remember(config.widthPx) { mutableStateOf(config.widthPx.toString()) }
                            var hText by remember(config.heightPx) { mutableStateOf(config.heightPx.toString()) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = wText,
                                    onValueChange = { v ->
                                        wText = v
                                        v.toIntOrNull()?.takeIf { it > 0 }?.let { w ->
                                            onUpdateConfig { it.copy(widthPx = w.coerceIn(1, 8192)) }
                                        }
                                    },
                                    label = { Text("Width (px)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("bulk_width_input")
                                )
                                OutlinedTextField(
                                    value = hText,
                                    onValueChange = { v ->
                                        hText = v
                                        v.toIntOrNull()?.takeIf { it > 0 }?.let { h ->
                                            onUpdateConfig { it.copy(heightPx = h.coerceIn(1, 8192)) }
                                        }
                                    },
                                    label = { Text("Height (px)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("bulk_height_input")
                                )
                            }
                        }

                        BulkResizeMode.MAX_WIDTH -> {
                            var wText by remember(config.widthPx) { mutableStateOf(config.widthPx.toString()) }
                            OutlinedTextField(
                                value = wText,
                                onValueChange = { v ->
                                    wText = v
                                    v.toIntOrNull()?.takeIf { it > 0 }?.let { w ->
                                        onUpdateConfig { it.copy(widthPx = w.coerceIn(1, 8192)) }
                                    }
                                },
                                label = { Text("Target Width (px, keeps aspect ratio)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().testTag("bulk_fit_width_input")
                            )
                        }

                        BulkResizeMode.PERCENTAGE -> {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Scale Percentage", style = MaterialTheme.typography.titleSmall)
                                    Text("${config.scalePercent}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = config.scalePercent.toFloat(),
                                    onValueChange = { v -> onUpdateConfig { it.copy(scalePercent = v.roundToInt()) } },
                                    valueRange = 10f..200f
                                )
                            }
                        }
                    }

                    // Format + Quality
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImageFormat.entries.forEach { fmt ->
                            FilterChip(
                                selected = config.outputFormat == fmt,
                                onClick = { onUpdateConfig { it.copy(outputFormat = fmt) } },
                                label = { Text(fmt.displayName) },
                                modifier = Modifier.weight(1f).testTag("bulk_format_${fmt.name.lowercase()}")
                            )
                        }
                    }

                    if (config.outputFormat.supportsQuality) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Compression Quality", style = MaterialTheme.typography.titleSmall)
                                Text("${config.quality}%", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(
                                value = config.quality.toFloat(),
                                onValueChange = { v -> onUpdateConfig { it.copy(quality = v.roundToInt()) } },
                                valueRange = 10f..100f
                            )
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onProcessAll,
                            enabled = items.isNotEmpty() && !isProcessing,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("bulk_process_all_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isProcessing) "Processing..." else "Process (${items.size})")
                        }

                        OutlinedButton(
                            onClick = onDownloadAllZip,
                            enabled = doneCount > 0 && !isProcessing,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("bulk_download_zip_button")
                        ) {
                            Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("ZIP ($doneCount)")
                        }
                    }
                }
            }
        }

        // Progress & Summary Bar
        if (isProcessing || doneCount > 0 || failedCount > 0) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isProcessing) "Processing batch..." else "Batch Summary",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SuccessGreen.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "Success: $doneCount",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                if (failedCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = ErrorRed.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "Failed: $failedCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ErrorRed,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }

        // Empty State or Item List
        if (items.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Collections,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("Batch resize & ZIP export", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Select multiple photos to resize, compress, and convert them together, then download individually or as a single ZIP archive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onAddImages,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.height(48.dp).testTag("bulk_empty_select_button")
                        ) {
                            Text("Select Multiple Images")
                        }
                    }
                }
            }
        } else {
            items(items, key = { it.id }) { item ->
                BulkQueueItemCard(
                    item = item,
                    onDownload = { onDownloadSingle(item) },
                    onRemove = { onRemoveItem(item.id) }
                )
            }
        }
    }
}

@Composable
private fun BulkQueueItemCard(
    item: BulkImageItem,
    onDownload: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AsyncImage(
                model = item.uri,
                contentDescription = item.fileName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
            )

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.fileName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.originalWidth > 0) {
                    Text(
                        text = "${item.originalWidth}×${item.originalHeight} • ${ImageProcessor.formatBytes(item.originalSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (item.status) {
                    BulkItemStatus.PENDING -> Text(
                        "Ready to process",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    BulkItemStatus.PROCESSING -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp)
                        Text("Processing...", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    BulkItemStatus.DONE -> {
                        val res = item.result
                        if (res != null) {
                            Text(
                                text = "→ ${res.width}×${res.height} • ${ImageProcessor.formatBytes(res.sizeBytes)} (${res.format.displayName})",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = SuccessGreen
                            )
                        }
                    }
                    BulkItemStatus.FAILED -> Text(
                        text = item.errorMessage ?: "Failed",
                        style = MaterialTheme.typography.labelSmall,
                        color = ErrorRed
                    )
                }
            }

            when (item.status) {
                BulkItemStatus.DONE -> {
                    IconButton(
                        onClick = onDownload,
                        modifier = Modifier.size(48.dp).testTag("bulk_download_item_${item.id}")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "Download ${item.fileName}", tint = MaterialTheme.colorScheme.primary)
                    }
                }
                BulkItemStatus.FAILED -> {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = "Failed", tint = ErrorRed)
                }
                BulkItemStatus.PENDING, BulkItemStatus.PROCESSING -> Unit
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Remove ${item.fileName}")
            }
        }
    }
}
