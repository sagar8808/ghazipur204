package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.CropAspectRatio
import com.example.model.CropTransformState
import com.example.model.EditConfig
import com.example.model.ImageFormat
import com.example.model.LoadedImage
import com.example.model.ProcessedResult
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object ImageProcessor {

    private const val MAX_WORKING_DIMENSION = 4096

    fun decodeImageFromUri(context: Context, uri: Uri): Result<LoadedImage> {
        return runCatching {
            val resolver = context.contentResolver
            var fileName = "image_${System.currentTimeMillis()}"
            var sizeBytes = 0L

            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0) {
                            fileName = cursor.getString(nameIdx) ?: fileName
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx)
                        }
                    }
                }

            val mimeType = resolver.getType(uri) ?: inferMimeType(fileName)
            if (!isSupportedImage(mimeType, fileName)) {
                throw IllegalArgumentException(
                    "Unsupported file format ($mimeType). Please pick a JPG, PNG, WebP, BMP, or GIF image."
                )
            }

            if (sizeBytes <= 0L) {
                resolver.openInputStream(uri)?.use { stream ->
                    sizeBytes = stream.available().toLong()
                }
            }

            // Read bounds first
            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: throw IllegalStateException("Unable to open image stream.")

            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                throw IllegalArgumentException("File is corrupted or not a valid image.")
            }

            val sampleSize = calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                MAX_WORKING_DIMENSION,
                MAX_WORKING_DIMENSION
            )

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: throw IllegalStateException("Failed to decode image pixels.")

            val exifOrientation = resolver.openInputStream(uri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val orientedBitmap = applyExifOrientation(rawBitmap, exifOrientation)
            if (orientedBitmap !== rawBitmap) {
                rawBitmap.recycle()
            }

            val isRotated90 = exifOrientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                exifOrientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                exifOrientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                exifOrientation == ExifInterface.ORIENTATION_TRANSVERSE

            val origWidth = if (isRotated90) boundsOptions.outHeight else boundsOptions.outWidth
            val origHeight = if (isRotated90) boundsOptions.outWidth else boundsOptions.outHeight

            val sourceFormat = ImageFormat.fromMimeType(mimeType, fileName)
            val hasAlpha = sourceFormat.supportsTransparency && detectTransparency(orientedBitmap)

            LoadedImage(
                id = UUID.randomUUID().toString(),
                uri = uri,
                fileName = fileName,
                mimeType = mimeType,
                sourceFormat = sourceFormat,
                originalWidth = origWidth,
                originalHeight = origHeight,
                originalSizeBytes = max(sizeBytes, 1L),
                hasTransparency = hasAlpha,
                bitmap = orientedBitmap
            )
        }
    }

    fun processImage(source: LoadedImage, config: EditConfig): Result<ProcessedResult> {
        return runCatching {
            val startTime = System.currentTimeMillis()
            val transformed = applyCropAndOrientation(source.bitmap, config.cropTransform)

            val targetW = config.targetWidth.coerceIn(1, 8192)
            val targetH = config.targetHeight.coerceIn(1, 8192)

            val outputBitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outputBitmap)
            if (!config.outputFormat.supportsTransparency) {
                canvas.drawColor(Color.WHITE)
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            val srcRect = android.graphics.Rect(0, 0, transformed.width, transformed.height)
            val dstRect = android.graphics.Rect(0, 0, targetW, targetH)
            canvas.drawBitmap(transformed, srcRect, dstRect, paint)

            if (transformed !== source.bitmap) {
                transformed.recycle()
            }

            val quality = config.quality.coerceIn(10, 100)
            val baos = ByteArrayOutputStream()
            val ok = outputBitmap.compress(config.outputFormat.toBitmapCompressFormat(), quality, baos)
            if (!ok) {
                outputBitmap.recycle()
                throw IllegalStateException("Failed to encode image as ${config.outputFormat.displayName}.")
            }

            val bytes = baos.toByteArray()
            val elapsed = (System.currentTimeMillis() - startTime).coerceAtLeast(1L)

            ProcessedResult(
                bitmap = outputBitmap,
                bytes = bytes,
                width = targetW,
                height = targetH,
                format = config.outputFormat,
                quality = quality,
                sizeBytes = bytes.size.toLong(),
                processingTimeMs = elapsed
            )
        }
    }

    fun applyCropAndOrientation(bitmap: Bitmap, crop: CropTransformState): Bitmap {
        val rotated = if (crop.rotationDegrees != 0 || crop.flipHorizontal || crop.flipVertical) {
            val matrix = Matrix().apply {
                if (crop.flipHorizontal || crop.flipVertical) {
                    postScale(
                        if (crop.flipHorizontal) -1f else 1f,
                        if (crop.flipVertical) -1f else 1f
                    )
                }
                if (crop.rotationDegrees != 0) {
                    postRotate(crop.rotationDegrees.toFloat())
                }
            }
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } else {
            bitmap
        }

        val leftPx = (crop.leftFraction.coerceIn(0f, 0.98f) * rotated.width).roundToInt()
        val topPx = (crop.topFraction.coerceIn(0f, 0.98f) * rotated.height).roundToInt()
        val rightPx = (crop.rightFraction.coerceIn(0.02f, 1f) * rotated.width).roundToInt()
        val bottomPx = (crop.bottomFraction.coerceIn(0.02f, 1f) * rotated.height).roundToInt()

        val cropW = (rightPx - leftPx).coerceIn(1, rotated.width - leftPx)
        val cropH = (bottomPx - topPx).coerceIn(1, rotated.height - topPx)

        if (leftPx == 0 && topPx == 0 && cropW == rotated.width && cropH == rotated.height) {
            return rotated
        }

        val cropped = Bitmap.createBitmap(rotated, leftPx, topPx, cropW, cropH)
        if (rotated !== bitmap) {
            rotated.recycle()
        }
        return cropped
    }

    fun computeCroppedDimensions(
        sourceWidth: Int,
        sourceHeight: Int,
        crop: CropTransformState
    ): Pair<Int, Int> {
        val rot90 = crop.rotationDegrees == 90 || crop.rotationDegrees == 270
        val rotW = if (rot90) sourceHeight else sourceWidth
        val rotH = if (rot90) sourceWidth else sourceHeight
        val cropW = ((crop.rightFraction - crop.leftFraction) * rotW).roundToInt().coerceAtLeast(1)
        val cropH = ((crop.bottomFraction - crop.topFraction) * rotH).roundToInt().coerceAtLeast(1)
        return cropW to cropH
    }

    fun fitCropRectForAspectRatio(
        imageWidth: Int,
        imageHeight: Int,
        aspectRatio: CropAspectRatio
    ): CropTransformState {
        val targetRatio = aspectRatio.ratio ?: return CropTransformState(aspectRatio = CropAspectRatio.FREE)
        val currentRatio = imageWidth.toFloat() / imageHeight.coerceAtLeast(1).toFloat()

        return if (currentRatio > targetRatio) {
            // Image is wider than target ratio -> constrain width
            val normWidth = (targetRatio / currentRatio).coerceIn(0.05f, 1f)
            val margin = (1f - normWidth) / 2f
            CropTransformState(
                aspectRatio = aspectRatio,
                leftFraction = margin,
                topFraction = 0f,
                rightFraction = 1f - margin,
                bottomFraction = 1f
            )
        } else {
            // Image is taller than target ratio -> constrain height
            val normHeight = (currentRatio / targetRatio).coerceIn(0.05f, 1f)
            val margin = (1f - normHeight) / 2f
            CropTransformState(
                aspectRatio = aspectRatio,
                leftFraction = 0f,
                topFraction = margin,
                rightFraction = 1f,
                bottomFraction = 1f - margin
            )
        }
    }

    fun pixelsToCm(px: Int, dpi: Int): Float = (px * 2.54f) / dpi.coerceAtLeast(1)
    fun cmToPixels(cm: Float, dpi: Int): Int = ((cm * dpi.coerceAtLeast(1)) / 2.54f).roundToInt().coerceAtLeast(1)

    fun pixelsToInches(px: Int, dpi: Int): Float = px.toFloat() / dpi.coerceAtLeast(1)
    fun inchesToPixels(inches: Float, dpi: Int): Int = (inches * dpi.coerceAtLeast(1)).roundToInt().coerceAtLeast(1)

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }

    fun stripExtension(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        return if (dot > 0) fileName.substring(0, dot) else fileName
    }

    private fun detectTransparency(bitmap: Bitmap): Boolean {
        if (!bitmap.hasAlpha()) return false
        val stepX = max(1, bitmap.width / 24)
        val stepY = max(1, bitmap.height / 24)
        var y = 0
        while (y < bitmap.height) {
            var x = 0
            while (x < bitmap.width) {
                if (Color.alpha(bitmap.getPixel(x, y)) < 250) {
                    return true
                }
                x += stepX
            }
            y += stepY
        }
        return false
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        while ((width / inSampleSize) > reqWidth || (height / inSampleSize) > reqHeight) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun isSupportedImage(mimeType: String, fileName: String): Boolean {
        val lowerMime = mimeType.lowercase()
        val lowerName = fileName.lowercase()
        if (lowerMime.startsWith("image/")) return true
        return lowerName.endsWith(".jpg") ||
            lowerName.endsWith(".jpeg") ||
            lowerName.endsWith(".png") ||
            lowerName.endsWith(".webp") ||
            lowerName.endsWith(".bmp") ||
            lowerName.endsWith(".gif")
    }

    private fun inferMimeType(fileName: String): String {
        val lower = fileName.lowercase()
        return when {
            lower.endsWith(".png") -> "image/png"
            lower.endsWith(".webp") -> "image/webp"
            lower.endsWith(".gif") -> "image/gif"
            lower.endsWith(".bmp") -> "image/bmp"
            else -> "image/jpeg"
        }
    }
}
