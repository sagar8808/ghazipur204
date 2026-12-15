package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.ImageProcessor
import com.example.model.CompressionPreset
import com.example.model.CropAspectRatio
import com.example.model.EditorSubTab
import com.example.model.ImageFormat
import com.example.model.ResizePreset
import com.example.model.ResizeUnit
import com.example.ui.PixelResizerUiState
import com.example.ui.components.BeforeAfterComparisonView
import com.example.ui.components.CheckerboardBackdrop
import com.example.ui.components.InteractiveCropCanvas
import com.example.ui.theme.SuccessGreen

@Composable
fun EditorScreen(
    uiState: PixelResizerUiState,
    onPickImage: () -> Unit,
    onSelectSubTab: (EditorSubTab) -> Unit,
    onWidthPxChanged: (Int) -> Unit,
    onHeightPxChanged: (Int) -> Unit,
    onPercentageChanged: (Int) -> Unit,
    onToggleAspectLock: () -> Unit,
    onSelectUnit: (ResizeUnit) -> Unit,
    onSelectDpi: (Int) -> Unit,
    onSelectPreset: (ResizePreset) -> Unit,
    onResetDimensions: () -> Unit,
    onQualityChanged: (Int) -> Unit,
    onSelectCompressionPreset: (CompressionPreset) -> Unit,
    onSelectFormat: (ImageFormat) -> Unit,
    onSelectCropRatio: (CropAspectRatio) -> Unit,
    onCropRectChanged: (Float, Float, Float, Float) -> Unit,
    onRotateCrop: (Int) -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onResetCrop: () -> Unit,
    onCustomFileNameChanged: (String) -> Unit,
    onDownloadImage: (ImageFormat?) -> Unit,
    onSaveAsDocument: () -> Unit,
    modifier: Modifier = Modifier
) {
    val loaded = uiState.loadedImage
    if (loaded == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(52.dp)
                    )
                    Text("Open a photo to start editing", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Resize, compress, convert formats, crop, and compare before & after locally on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = onPickImage,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp).testTag("editor_empty_pick_button")
                    ) {
                        Text("Select Image")
                    }
                }
            }
        }
        return
    }

    val processed = uiState.processedResult
    val origMeta = "${loaded.originalWidth}×${loaded.originalHeight} px • ${ImageProcessor.formatBytes(loaded.originalSizeBytes)}"
    val procMeta = if (processed != null) {
        "${processed.width}×${processed.height} px • ${ImageProcessor.formatBytes(processed.sizeBytes)} (${processed.format.displayName})"
    } else {
        "Processing..."
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // File & Dimensions Summary Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = loaded.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = uiState.activeQuickToolTitle?.let { "$it • $origMeta" } ?: "Original: $origMeta",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onPickImage,
                    modifier = Modifier.testTag("editor_change_photo_button")
                ) {
                    Text("Change")
                }
            }
        }

        // Live Preview / Crop / Compare Viewport
        item {
            when (uiState.editorSubTab) {
                EditorSubTab.CROP -> {
                    InteractiveCropCanvas(
                        sourceBitmap = loaded.bitmap,
                        cropTransform = uiState.editConfig.cropTransform,
                        onCropRectChanged = onCropRectChanged
                    )
                }

                EditorSubTab.COMPARE -> {
                    if (processed != null) {
                        BeforeAfterComparisonView(
                            originalBitmap = loaded.bitmap,
                            processedBitmap = processed.bitmap,
                            originalMeta = origMeta,
                            processedMeta = procMeta
                        )
                    }
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(18.dp))
                    ) {
                        CheckerboardBackdrop(modifier = Modifier.fillMaxSize())
                        val previewBitmap = processed?.bitmap ?: loaded.bitmap
                        val imgBmp = remember(previewBitmap) { previewBitmap.asImageBitmap() }
                        Image(
                            bitmap = imgBmp,
                            contentDescription = "Live resized image preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Live dimensions & processing badge
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = procMeta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }

                        if (uiState.isProcessingPreview) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    Text("Updating", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sub-Tab Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EditorSubTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        EditorSubTab.RESIZE -> Icons.Rounded.PhotoSizeSelectLarge
                        EditorSubTab.COMPRESS -> Icons.Rounded.Compress
                        EditorSubTab.CONVERT -> Icons.Rounded.Transform
                        EditorSubTab.CROP -> Icons.Rounded.Crop
                        EditorSubTab.COMPARE -> Icons.Rounded.Compare
                    }
                    FilterChip(
                        selected = uiState.editorSubTab == tab,
                        onClick = { onSelectSubTab(tab) },
                        label = { Text(tab.label, maxLines = 1) },
                        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("editor_subtab_${tab.name.lowercase()}")
                    )
                }
            }
        }

        // Active Sub-Tool Panel
        item {
            when (uiState.editorSubTab) {
                EditorSubTab.RESIZE -> ResizePanel(
                    loadedImage = loaded,
                    editConfig = uiState.editConfig,
                    selectedPresetId = uiState.selectedPresetId,
                    onWidthPxChanged = onWidthPxChanged,
                    onHeightPxChanged = onHeightPxChanged,
                    onPercentageChanged = onPercentageChanged,
                    onToggleAspectLock = onToggleAspectLock,
                    onSelectUnit = onSelectUnit,
                    onSelectDpi = onSelectDpi,
                    onSelectPreset = onSelectPreset,
                    onResetDimensions = onResetDimensions
                )

                EditorSubTab.COMPRESS -> CompressPanel(
                    loadedImage = loaded,
                    editConfig = uiState.editConfig,
                    processedResult = processed,
                    onQualityChanged = onQualityChanged,
                    onSelectPreset = onSelectCompressionPreset,
                    onSwitchFormat = onSelectFormat
                )

                EditorSubTab.CONVERT -> ConvertPanel(
                    loadedImage = loaded,
                    editConfig = uiState.editConfig,
                    onSelectFormat = onSelectFormat,
                    onQualityChanged = onQualityChanged
                )

                EditorSubTab.CROP -> CropPanel(
                    loadedImage = loaded,
                    editConfig = uiState.editConfig,
                    onSelectAspectRatio = onSelectCropRatio,
                    onRotateLeft = { onRotateCrop(-90) },
                    onRotateRight = { onRotateCrop(90) },
                    onFlipHorizontal = onFlipHorizontal,
                    onFlipVertical = onFlipVertical,
                    onResetCrop = onResetCrop
                )

                EditorSubTab.COMPARE -> {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Before & After Inspection", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "Drag the cyan divider left or right to inspect pixel clarity, edge sharpness, and compression artifacts. Pinch or tap + / - to zoom up to 400%.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Download & Export Options Card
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
                    Text("Download & Export", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = uiState.editConfig.customFileName,
                        onValueChange = onCustomFileNameChanged,
                        label = { Text("Custom Filename") },
                        suffix = { Text(".${uiState.editConfig.outputFormat.extension}") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("export_custom_filename_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onDownloadImage(null) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("export_save_primary_button")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save ${uiState.editConfig.outputFormat.displayName}")
                        }

                        OutlinedButton(
                            onClick = onSaveAsDocument,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_save_as_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save As")
                        }
                    }

                    // Quick 1-tap format download pills
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImageFormat.entries.forEach { fmt ->
                            FilledTonalButton(
                                onClick = { onDownloadImage(fmt) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("quick_download_${fmt.name.lowercase()}")
                            ) {
                                Text("As ${fmt.displayName}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }

                    Text(
                        text = "Original file stays untouched. Exported files are saved to Pictures/Pixel Resizer.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessGreen
                    )
                }
            }
        }
    }
}
