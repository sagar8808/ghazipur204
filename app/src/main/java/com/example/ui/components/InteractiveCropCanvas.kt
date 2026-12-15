package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.engine.ImageProcessor
import com.example.model.CropTransformState
import com.example.ui.theme.CyanBright
import kotlin.math.abs

private enum class DragCorner {
    NONE, TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT, MOVE_BOX
}

@Composable
fun InteractiveCropCanvas(
    sourceBitmap: Bitmap,
    cropTransform: CropTransformState,
    onCropRectChanged: (Float, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    // Render rotated/flipped preview bitmap cleanly so crop overlay matches orientation!
    val orientedPreview = remember(
        sourceBitmap,
        cropTransform.rotationDegrees,
        cropTransform.flipHorizontal,
        cropTransform.flipVertical
    ) {
        val orientationOnly = CropTransformState(
            rotationDegrees = cropTransform.rotationDegrees,
            flipHorizontal = cropTransform.flipHorizontal,
            flipVertical = cropTransform.flipVertical
        )
        ImageProcessor.applyCropAndOrientation(sourceBitmap, orientationOnly)
    }

    val imageBitmap = remember(orientedPreview) { orientedPreview.asImageBitmap() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(270.dp)
            .clip(RoundedCornerShape(18.dp))
    ) {
        val density = LocalDensity.current
        val boxW = with(density) { maxWidth.toPx() }
        val boxH = with(density) { maxHeight.toPx() }

        val imgRatio = orientedPreview.width.toFloat() / orientedPreview.height.coerceAtLeast(1)
        val boxRatio = boxW / boxH.coerceAtLeast(1f)
        val drawW: Float
        val drawH: Float
        if (imgRatio > boxRatio) {
            drawW = boxW
            drawH = boxW / imgRatio
        } else {
            drawH = boxH
            drawW = boxH * imgRatio
        }
        val imgLeft = (boxW - drawW) / 2f
        val imgTop = (boxH - drawH) / 2f

        var activeCorner by remember { mutableStateOf(DragCorner.NONE) }

        CheckerboardBackdrop(modifier = Modifier.fillMaxSize())

        Image(
            bitmap = imageBitmap,
            contentDescription = "Crop preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(cropTransform, drawW, drawH, imgLeft, imgTop) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val cLeft = imgLeft + cropTransform.leftFraction * drawW
                            val cTop = imgTop + cropTransform.topFraction * drawH
                            val cRight = imgLeft + cropTransform.rightFraction * drawW
                            val cBottom = imgTop + cropTransform.bottomFraction * drawH
                            val hitR = 44.dp.toPx()

                            activeCorner = when {
                                abs(start.x - cLeft) < hitR && abs(start.y - cTop) < hitR -> DragCorner.TOP_LEFT
                                abs(start.x - cRight) < hitR && abs(start.y - cTop) < hitR -> DragCorner.TOP_RIGHT
                                abs(start.x - cLeft) < hitR && abs(start.y - cBottom) < hitR -> DragCorner.BOTTOM_LEFT
                                abs(start.x - cRight) < hitR && abs(start.y - cBottom) < hitR -> DragCorner.BOTTOM_RIGHT
                                start.x in cLeft..cRight && start.y in cTop..cBottom -> DragCorner.MOVE_BOX
                                else -> DragCorner.NONE
                            }
                        },
                        onDragEnd = { activeCorner = DragCorner.NONE },
                        onDragCancel = { activeCorner = DragCorner.NONE },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val dx = dragAmount.x / drawW.coerceAtLeast(1f)
                            val dy = dragAmount.y / drawH.coerceAtLeast(1f)
                            var l = cropTransform.leftFraction
                            var t = cropTransform.topFraction
                            var r = cropTransform.rightFraction
                            var b = cropTransform.bottomFraction

                            when (activeCorner) {
                                DragCorner.MOVE_BOX -> {
                                    val w = r - l
                                    val h = b - t
                                    l = (l + dx).coerceIn(0f, 1f - w)
                                    t = (t + dy).coerceIn(0f, 1f - h)
                                    r = l + w
                                    b = t + h
                                }
                                DragCorner.TOP_LEFT -> {
                                    l = (l + dx).coerceIn(0f, r - 0.1f)
                                    t = (t + dy).coerceIn(0f, b - 0.1f)
                                }
                                DragCorner.TOP_RIGHT -> {
                                    r = (r + dx).coerceIn(l + 0.1f, 1f)
                                    t = (t + dy).coerceIn(0f, b - 0.1f)
                                }
                                DragCorner.BOTTOM_LEFT -> {
                                    l = (l + dx).coerceIn(0f, r - 0.1f)
                                    b = (b + dy).coerceIn(t + 0.1f, 1f)
                                }
                                DragCorner.BOTTOM_RIGHT -> {
                                    r = (r + dx).coerceIn(l + 0.1f, 1f)
                                    b = (b + dy).coerceIn(t + 0.1f, 1f)
                                }
                                DragCorner.NONE -> Unit
                            }

                            // Enforce locked aspect ratio if selected
                            val targetRatio = cropTransform.aspectRatio.ratio
                            if (targetRatio != null && activeCorner != DragCorner.MOVE_BOX && activeCorner != DragCorner.NONE) {
                                val pixelW = (r - l) * orientedPreview.width
                                val desiredPixelH = pixelW / targetRatio
                                val normH = (desiredPixelH / orientedPreview.height).coerceIn(0.1f, 1f)
                                if (activeCorner == DragCorner.TOP_LEFT || activeCorner == DragCorner.TOP_RIGHT) {
                                    t = (b - normH).coerceAtLeast(0f)
                                } else {
                                    b = (t + normH).coerceAtMost(1f)
                                }
                            }

                            onCropRectChanged(l, t, r, b)
                        }
                    )
                }
        ) {
            val cLeft = imgLeft + cropTransform.leftFraction * drawW
            val cTop = imgTop + cropTransform.topFraction * drawH
            val cRight = imgLeft + cropTransform.rightFraction * drawW
            val cBottom = imgTop + cropTransform.bottomFraction * drawH
            val cW = (cRight - cLeft).coerceAtLeast(1f)
            val cH = (cBottom - cTop).coerceAtLeast(1f)

            // Dim outside crop region
            val scrim = Color.Black.copy(alpha = 0.56f)
            drawRect(scrim, Offset(imgLeft, imgTop), Size(drawW, (cTop - imgTop).coerceAtLeast(0f)))
            drawRect(scrim, Offset(imgLeft, cBottom), Size(drawW, (imgTop + drawH - cBottom).coerceAtLeast(0f)))
            drawRect(scrim, Offset(imgLeft, cTop), Size((cLeft - imgLeft).coerceAtLeast(0f), cH))
            drawRect(scrim, Offset(cRight, cTop), Size((imgLeft + drawW - cRight).coerceAtLeast(0f), cH))

            // Crop border
            drawRect(
                color = CyanBright,
                topLeft = Offset(cLeft, cTop),
                size = Size(cW, cH),
                style = Stroke(width = 2.5.dp.toPx())
            )

            // Rule of thirds grid
            val gridColor = Color.White.copy(alpha = 0.45f)
            drawLine(gridColor, Offset(cLeft + cW / 3f, cTop), Offset(cLeft + cW / 3f, cBottom), 1.dp.toPx())
            drawLine(gridColor, Offset(cLeft + 2f * cW / 3f, cTop), Offset(cLeft + 2f * cW / 3f, cBottom), 1.dp.toPx())
            drawLine(gridColor, Offset(cLeft, cTop + cH / 3f), Offset(cRight, cTop + cH / 3f), 1.dp.toPx())
            drawLine(gridColor, Offset(cLeft, cTop + 2f * cH / 3f), Offset(cRight, cTop + 2f * cH / 3f), 1.dp.toPx())

            // Corner handles
            val handleRadius = 7.dp.toPx()
            listOf(
                Offset(cLeft, cTop),
                Offset(cRight, cTop),
                Offset(cLeft, cBottom),
                Offset(cRight, cBottom)
            ).forEach { corner ->
                drawCircle(color = CyanBright, radius = handleRadius, center = corner)
                drawCircle(color = Color.White, radius = handleRadius * 0.5f, center = corner)
            }
        }
    }
}
