package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.engine.ImageProcessor
import com.example.model.CompressionPreset
import com.example.model.CropAspectRatio
import com.example.model.EditConfig
import com.example.model.ImageFormat
import com.example.model.LoadedImage
import com.example.model.ProcessedResult
import com.example.model.ResizePreset
import com.example.model.ResizeUnit
import com.example.model.StandardResizePresets
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResizePanel(
    loadedImage: LoadedImage,
    editConfig: EditConfig,
    selectedPresetId: String,
    onWidthPxChanged: (Int) -> Unit,
    onHeightPxChanged: (Int) -> Unit,
    onPercentageChanged: (Int) -> Unit,
    onToggleAspectLock: () -> Unit,
    onSelectUnit: (ResizeUnit) -> Unit,
    onSelectDpi: (Int) -> Unit,
    onSelectPreset: (ResizePreset) -> Unit,
    onResetDimensions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (baseW, baseH) = ImageProcessor.computeCroppedDimensions(
        loadedImage.originalWidth,
        loadedImage.originalHeight,
        editConfig.cropTransform
    )
    val currentPercent = ((editConfig.targetWidth.toFloat() / max(1, baseW)) * 100f).roundToInt().coerceIn(5, 400)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Unit selector row + Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ResizeUnit.entries.forEach { unit ->
                    FilterChip(
                        selected = editConfig.unit == unit,
                        onClick = { onSelectUnit(unit) },
                        label = { Text(unit.shortLabel) },
                        modifier = Modifier.testTag("unit_chip_${unit.name.lowercase()}")
                    )
                }
            }
            TextButton(
                onClick = onResetDimensions,
                modifier = Modifier.testTag("resize_reset_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset")
            }
        }

        // DPI selector for print units (cm / inches)
        if (editConfig.unit == ResizeUnit.CENTIMETERS || editConfig.unit == ResizeUnit.INCHES) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Print DPI:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                listOf(72, 150, 300).forEach { dpiOption ->
                    FilterChip(
                        selected = editConfig.dpi == dpiOption,
                        onClick = { onSelectDpi(dpiOption) },
                        label = { Text("$dpiOption DPI") }
                    )
                }
            }
        }

        // Percentage slider or Dimension Fields
        if (editConfig.unit == ResizeUnit.PERCENT) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Scale Percentage", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "$currentPercent% (${editConfig.targetWidth} × ${editConfig.targetHeight} px)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = currentPercent.toFloat(),
                        onValueChange = { onPercentageChanged(it.roundToInt()) },
                        valueRange = 10f..200f,
                        modifier = Modifier.testTag("resize_percentage_slider")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(25, 50, 75, 100, 150).forEach { pct ->
                            FilterChip(
                                selected = currentPercent == pct,
                                onClick = { onPercentageChanged(pct) },
                                label = { Text("$pct%") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        } else {
            val formattedWidth = when (editConfig.unit) {
                ResizeUnit.PIXELS -> editConfig.targetWidth.toString()
                ResizeUnit.CENTIMETERS -> String.format(Locale.US, "%.2f", ImageProcessor.pixelsToCm(editConfig.targetWidth, editConfig.dpi))
                ResizeUnit.INCHES -> String.format(Locale.US, "%.2f", ImageProcessor.pixelsToInches(editConfig.targetWidth, editConfig.dpi))
                ResizeUnit.PERCENT -> currentPercent.toString()
            }
            val formattedHeight = when (editConfig.unit) {
                ResizeUnit.PIXELS -> editConfig.targetHeight.toString()
                ResizeUnit.CENTIMETERS -> String.format(Locale.US, "%.2f", ImageProcessor.pixelsToCm(editConfig.targetHeight, editConfig.dpi))
                ResizeUnit.INCHES -> String.format(Locale.US, "%.2f", ImageProcessor.pixelsToInches(editConfig.targetHeight, editConfig.dpi))
                ResizeUnit.PERCENT -> currentPercent.toString()
            }

            var widthInput by remember(editConfig.unit, editConfig.dpi) { mutableStateOf(formattedWidth) }
            var heightInput by remember(editConfig.unit, editConfig.dpi) { mutableStateOf(formattedHeight) }

            LaunchedEffect(editConfig.targetWidth) {
                val parsedCurrent = widthInput.toFloatOrNull()
                val matchesPx = when (editConfig.unit) {
                    ResizeUnit.PIXELS -> parsedCurrent?.roundToInt() == editConfig.targetWidth
                    ResizeUnit.CENTIMETERS -> parsedCurrent?.let { ImageProcessor.cmToPixels(it, editConfig.dpi) } == editConfig.targetWidth
                    ResizeUnit.INCHES -> parsedCurrent?.let { ImageProcessor.inchesToPixels(it, editConfig.dpi) } == editConfig.targetWidth
                    ResizeUnit.PERCENT -> true
                }
                if (!matchesPx) widthInput = formattedWidth
            }

            LaunchedEffect(editConfig.targetHeight) {
                val parsedCurrent = heightInput.toFloatOrNull()
                val matchesPx = when (editConfig.unit) {
                    ResizeUnit.PIXELS -> parsedCurrent?.roundToInt() == editConfig.targetHeight
                    ResizeUnit.CENTIMETERS -> parsedCurrent?.let { ImageProcessor.cmToPixels(it, editConfig.dpi) } == editConfig.targetHeight
                    ResizeUnit.INCHES -> parsedCurrent?.let { ImageProcessor.inchesToPixels(it, editConfig.dpi) } == editConfig.targetHeight
                    ResizeUnit.PERCENT -> true
                }
                if (!matchesPx) heightInput = formattedHeight
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = widthInput,
                    onValueChange = { raw ->
                        widthInput = raw
                        val parsed = raw.toFloatOrNull()
                        if (parsed != null && parsed > 0f) {
                            val px = when (editConfig.unit) {
                                ResizeUnit.PIXELS -> parsed.roundToInt()
                                ResizeUnit.CENTIMETERS -> ImageProcessor.cmToPixels(parsed, editConfig.dpi)
                                ResizeUnit.INCHES -> ImageProcessor.inchesToPixels(parsed, editConfig.dpi)
                                ResizeUnit.PERCENT -> parsed.roundToInt()
                            }
                            onWidthPxChanged(px)
                        }
                    },
                    label = { Text("Width (${editConfig.unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (editConfig.unit == ResizeUnit.PIXELS) KeyboardType.Number else KeyboardType.Decimal
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("resize_width_input")
                )

                FilledTonalIconButton(
                    onClick = onToggleAspectLock,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("aspect_ratio_lock_button")
                ) {
                    Icon(
                        imageVector = if (editConfig.lockAspectRatio) Icons.Rounded.Link else Icons.Rounded.LinkOff,
                        contentDescription = if (editConfig.lockAspectRatio) "Unlock aspect ratio" else "Lock aspect ratio",
                        tint = if (editConfig.lockAspectRatio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = heightInput,
                    onValueChange = { raw ->
                        heightInput = raw
                        val parsed = raw.toFloatOrNull()
                        if (parsed != null && parsed > 0f) {
                            val px = when (editConfig.unit) {
                                ResizeUnit.PIXELS -> parsed.roundToInt()
                                ResizeUnit.CENTIMETERS -> ImageProcessor.cmToPixels(parsed, editConfig.dpi)
                                ResizeUnit.INCHES -> ImageProcessor.inchesToPixels(parsed, editConfig.dpi)
                                ResizeUnit.PERCENT -> parsed.roundToInt()
                            }
                            onHeightPxChanged(px)
                        }
                    },
                    label = { Text("Height (${editConfig.unit.shortLabel})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (editConfig.unit == ResizeUnit.PIXELS) KeyboardType.Number else KeyboardType.Decimal
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("resize_height_input")
                )
            }
        }

        // Preset Dimensions
        Text(
            text = "Preset Dimensions",
            style = MaterialTheme.typography.titleSmall
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StandardResizePresets.forEach { preset ->
                val isSelected = selectedPresetId == preset.id ||
                    (!preset.isCustom && editConfig.targetWidth == preset.widthPx && editConfig.targetHeight == preset.heightPx)
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectPreset(preset) },
                    label = { Text(preset.label) },
                    modifier = Modifier.testTag("preset_chip_${preset.id}")
                )
            }
        }
    }
}

@Composable
fun CompressPanel(
    loadedImage: LoadedImage,
    editConfig: EditConfig,
    processedResult: ProcessedResult?,
    onQualityChanged: (Int) -> Unit,
    onSelectPreset: (CompressionPreset) -> Unit,
    onSwitchFormat: (ImageFormat) -> Unit,
    modifier: Modifier = Modifier
) {
    val origBytes = loadedImage.originalSizeBytes
    val newBytes = processedResult?.sizeBytes ?: origBytes
    val savedBytes = origBytes - newBytes
    val savedPct = if (origBytes > 0) (savedBytes.toFloat() / origBytes) * 100f else 0f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Real Compression Stats Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                label = "Original",
                value = ImageProcessor.formatBytes(origBytes),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "Compressed",
                value = ImageProcessor.formatBytes(newBytes),
                highlightColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = if (savedBytes >= 0) "Saved" else "Delta",
                value = if (savedBytes >= 0) {
                    "${ImageProcessor.formatBytes(savedBytes)} (${String.format(Locale.US, "%.0f%%", savedPct)})"
                } else {
                    "+${ImageProcessor.formatBytes(-savedBytes)}"
                },
                highlightColor = if (savedBytes >= 0) SuccessGreen else WarningAmber,
                modifier = Modifier.weight(1.2f)
            )
        }

        if (!editConfig.outputFormat.supportsQuality) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "PNG uses lossless encoding, so the quality slider does not reduce PNG file size. Switch to WebP or JPG for smart compression.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { onSwitchFormat(ImageFormat.WEBP) }) {
                            Text("Use WebP (Alpha)")
                        }
                        FilledTonalButton(onClick = { onSwitchFormat(ImageFormat.JPEG) }) {
                            Text("Use JPG")
                        }
                    }
                }
            }
        }

        // Compression Presets
        Text("Compression Presets", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompressionPreset.entries.forEach { preset ->
                val selected = editConfig.quality == preset.quality && editConfig.outputFormat.supportsQuality
                Card(
                    shape = RoundedCornerShape(14.dp),
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectPreset(preset) }
                        .testTag("compress_preset_${preset.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(preset.label, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${preset.quality}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            preset.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Quality Slider 10% to 100%
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Output Quality", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${editConfig.quality}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = editConfig.quality.toFloat(),
                    onValueChange = { onQualityChanged(it.roundToInt()) },
                    valueRange = 10f..100f,
                    enabled = editConfig.outputFormat.supportsQuality,
                    modifier = Modifier.testTag("compress_quality_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("10% (Smallest)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("100% (Max)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun ConvertPanel(
    loadedImage: LoadedImage,
    editConfig: EditConfig,
    onSelectFormat: (ImageFormat) -> Unit,
    onQualityChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Convert ${loadedImage.sourceFormat.displayName} → ${editConfig.outputFormat.displayName}",
            style = MaterialTheme.typography.titleSmall
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ImageFormat.entries.forEach { fmt ->
                val selected = editConfig.outputFormat == fmt
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onSelectFormat(fmt) }
                        .testTag("convert_format_${fmt.name.lowercase()}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(fmt.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (fmt.supportsTransparency) "Alpha: Yes" else "Alpha: No",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (fmt.supportsTransparency) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            if (fmt.supportsQuality) "Lossy/Size" else "Lossless",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Transparency Warning when converting transparent image to JPG
        if (loadedImage.hasTransparency && !editConfig.outputFormat.supportsTransparency) {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = WarningAmber.copy(alpha = 0.16f)
                ),
                border = BorderStroke(1.dp, WarningAmber),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transparency_warning_banner")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = "Transparency warning", tint = WarningAmber)
                    Text(
                        text = "This ${loadedImage.sourceFormat.displayName} contains transparent pixels. JPG does not support transparency, so transparent regions will be filled with white. Choose PNG or WebP to keep transparency.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (editConfig.outputFormat.supportsQuality) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Conversion Quality", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${editConfig.quality}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = editConfig.quality.toFloat(),
                        onValueChange = { onQualityChanged(it.roundToInt()) },
                        valueRange = 10f..100f,
                        modifier = Modifier.testTag("convert_quality_slider")
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CropPanel(
    loadedImage: LoadedImage,
    editConfig: EditConfig,
    onSelectAspectRatio: (CropAspectRatio) -> Unit,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onFlipHorizontal: () -> Unit,
    onFlipVertical: () -> Unit,
    onResetCrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (croppedW, croppedH) = ImageProcessor.computeCroppedDimensions(
        loadedImage.originalWidth,
        loadedImage.originalHeight,
        editConfig.cropTransform
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cropped Region: $croppedW × $croppedH px",
                style = MaterialTheme.typography.titleSmall
            )
            TextButton(
                onClick = onResetCrop,
                modifier = Modifier.testTag("crop_reset_button")
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Reset Crop")
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CropAspectRatio.entries.forEach { ratio ->
                FilterChip(
                    selected = editConfig.cropTransform.aspectRatio == ratio,
                    onClick = { onSelectAspectRatio(ratio) },
                    label = { Text(ratio.label) },
                    modifier = Modifier.testTag("crop_ratio_${ratio.name.lowercase()}")
                )
            }
        }

        Text("Rotate & Flip", style = MaterialTheme.typography.titleSmall)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onRotateLeft,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("crop_rotate_left")
            ) {
                Icon(Icons.Rounded.RotateLeft, contentDescription = "Rotate left 90 degrees")
            }
            OutlinedButton(
                onClick = onRotateRight,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("crop_rotate_right")
            ) {
                Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate right 90 degrees")
            }
            OutlinedButton(
                onClick = onFlipHorizontal,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("crop_flip_h")
            ) {
                Icon(Icons.Rounded.Flip, contentDescription = "Flip horizontally")
            }
            OutlinedButton(
                onClick = onFlipVertical,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("crop_flip_v")
            ) {
                Icon(Icons.Rounded.SwapVert, contentDescription = "Flip vertically")
            }
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    highlightColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = highlightColor
            )
        }
    }
}
