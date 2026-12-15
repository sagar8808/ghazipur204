package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CyanBright
import kotlin.math.roundToInt

@Composable
fun CheckerboardBackdrop(
    modifier: Modifier = Modifier
) {
    val lightTile = MaterialTheme.colorScheme.surfaceVariant
    val darkTile = MaterialTheme.colorScheme.surfaceContainerHigh
    Canvas(modifier = modifier) {
        val tileSize = 14.dp.toPx()
        val cols = (size.width / tileSize).toInt() + 1
        val rows = (size.height / tileSize).toInt() + 1
        for (r in 0..rows) {
            for (c in 0..cols) {
                val color = if ((r + c) % 2 == 0) lightTile else darkTile
                drawRect(
                    color = color,
                    topLeft = Offset(c * tileSize, r * tileSize),
                    size = Size(tileSize, tileSize)
                )
            }
        }
    }
}

@Composable
fun BeforeAfterComparisonView(
    originalBitmap: Bitmap,
    processedBitmap: Bitmap,
    originalMeta: String,
    processedMeta: String,
    modifier: Modifier = Modifier
) {
    var splitFraction by remember { mutableFloatStateOf(0.5f) }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val origImg = remember(originalBitmap) { originalBitmap.asImageBitmap() }
    val procImg = remember(processedBitmap) { processedBitmap.asImageBitmap() }

    Column(modifier = modifier) {
        // Zoom & Reset controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Drag divider to compare • Zoom ${(zoomScale * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilledTonalIconButton(
                    onClick = { zoomScale = (zoomScale - 0.5f).coerceAtLeast(1f); if (zoomScale == 1f) panOffset = Offset.Zero },
                    modifier = Modifier.size(48.dp).testTag("compare_zoom_out")
                ) {
                    Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
                }
                FilledTonalIconButton(
                    onClick = { zoomScale = (zoomScale + 0.5f).coerceAtMost(4f) },
                    modifier = Modifier.size(48.dp).testTag("compare_zoom_in")
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
                }
                FilledTonalIconButton(
                    onClick = { zoomScale = 1f; panOffset = Offset.Zero; splitFraction = 0.5f },
                    modifier = Modifier.size(48.dp).testTag("compare_reset_zoom")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset zoom and split")
                }
            }
        }

        // Interactive Split Viewport
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(290.dp)
                .clip(RoundedCornerShape(18.dp))
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextZoom = (zoomScale * zoom).coerceIn(1f, 4f)
                        zoomScale = nextZoom
                        if (nextZoom > 1f) {
                            val maxX = size.width * (nextZoom - 1f) / 2f
                            val maxY = size.height * (nextZoom - 1f) / 2f
                            panOffset = Offset(
                                (panOffset.x + pan.x).coerceIn(-maxX, maxX),
                                (panOffset.y + pan.y).coerceIn(-maxY, maxY)
                            )
                        } else {
                            panOffset = Offset.Zero
                        }
                    }
                }
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val dividerX = (splitFraction * widthPx).coerceIn(16f, widthPx - 16f)

            CheckerboardBackdrop(modifier = Modifier.fillMaxSize())

            // Base layer: Processed ("After")
            Image(
                bitmap = procImg,
                contentDescription = "Processed image preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = zoomScale,
                        scaleY = zoomScale,
                        translationX = panOffset.x,
                        translationY = panOffset.y
                    )
            )

            // Clipped overlay: Original ("Before") on the left side of divider
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        clip = true,
                        shape = androidx.compose.ui.graphics.RectangleShape
                    )
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Clipping handled below via drawWithContent? Even cleaner: draw clipped original bitmap using Canvas!
                    clipRect(left = 0f, top = 0f, right = dividerX, bottom = size.height) {
                        val imgRatio = origImg.width.toFloat() / origImg.height.coerceAtLeast(1)
                        val boxRatio = size.width / size.height.coerceAtLeast(1f)
                        val drawW: Float
                        val drawH: Float
                        if (imgRatio > boxRatio) {
                            drawW = size.width
                            drawH = size.width / imgRatio
                        } else {
                            drawH = size.height
                            drawW = size.height * imgRatio
                        }
                        val left = (size.width - drawW) / 2f
                        val top = (size.height - drawH) / 2f

                        val scaledW = drawW * zoomScale
                        val scaledH = drawH * zoomScale
                        val scaledLeft = (size.width - scaledW) / 2f + panOffset.x
                        val scaledTop = (size.height - scaledH) / 2f + panOffset.y

                        drawImage(
                            image = origImg,
                            dstOffset = androidx.compose.ui.unit.IntOffset(scaledLeft.roundToInt(), scaledTop.roundToInt()),
                            dstSize = androidx.compose.ui.unit.IntSize(scaledW.roundToInt(), scaledH.roundToInt())
                        )
                    }
                }
            }

            // Labels
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "BEFORE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Text(
                    text = "AFTER",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            // Vertical divider line & draggable handle
            Box(
                modifier = Modifier
                    .offset { IntOffset((dividerX - 24.dp.toPx()).roundToInt(), 0) }
                    .width(48.dp)
                    .fillMaxHeight()
                    .pointerInput(widthPx) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val next = ((splitFraction * widthPx) + dragAmount.x) / widthPx.coerceAtLeast(1f)
                            splitFraction = next.coerceIn(0.05f, 0.95f)
                        }
                    }
                    .testTag("before_after_slider_handle"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .background(CyanBright)
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.CompareArrows,
                            contentDescription = "Drag to compare before and after",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Metadata comparison strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Original", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(originalMeta, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("Resized / Output", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    Text(processedMeta, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}
