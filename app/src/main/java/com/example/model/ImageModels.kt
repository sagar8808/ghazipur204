package com.example.model

import android.graphics.Bitmap
import android.net.Uri
import android.os.Build

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class ImageFormat(
    val displayName: String,
    val extension: String,
    val mimeType: String,
    val supportsTransparency: Boolean,
    val supportsQuality: Boolean
) {
    JPEG(
        displayName = "JPG",
        extension = "jpg",
        mimeType = "image/jpeg",
        supportsTransparency = false,
        supportsQuality = true
    ),
    PNG(
        displayName = "PNG",
        extension = "png",
        mimeType = "image/png",
        supportsTransparency = true,
        supportsQuality = false
    ),
    WEBP(
        displayName = "WebP",
        extension = "webp",
        mimeType = "image/webp",
        supportsTransparency = true,
        supportsQuality = true
    );

    @Suppress("DEPRECATION")
    fun toBitmapCompressFormat(): Bitmap.CompressFormat {
        return when (this) {
            JPEG -> Bitmap.CompressFormat.JPEG
            PNG -> Bitmap.CompressFormat.PNG
            WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
        }
    }

    companion object {
        fun fromMimeType(mimeType: String?, fileName: String?): ImageFormat {
            val lowerMime = mimeType?.lowercase().orEmpty()
            val lowerName = fileName?.lowercase().orEmpty()
            return when {
                lowerMime.contains("png") || lowerName.endsWith(".png") -> PNG
                lowerMime.contains("webp") || lowerName.endsWith(".webp") -> WEBP
                else -> JPEG
            }
        }
    }
}

enum class ResizeUnit(val label: String, val shortLabel: String) {
    PIXELS("Pixels", "px"),
    PERCENT("Percent", "%"),
    CENTIMETERS("Centimeters", "cm"),
    INCHES("Inches", "in")
}

data class ResizePreset(
    val id: String,
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val subtitle: String = "${widthPx} × ${heightPx} px",
    val isCustom: Boolean = false
)

val StandardResizePresets = listOf(
    ResizePreset("100", "100 × 100", 100, 100),
    ResizePreset("256", "256 × 256", 256, 256),
    ResizePreset("512", "512 × 512", 512, 512),
    ResizePreset("720", "720 × 720", 720, 720),
    ResizePreset("1080", "1080 × 1080", 1080, 1080),
    ResizePreset("1280x720", "1280 × 720", 1280, 720, "HD 16:9"),
    ResizePreset("1920x1080", "1920 × 1080", 1920, 1080, "Full HD"),
    ResizePreset("1080x1920", "1080 × 1920", 1080, 1920, "Story 9:16"),
    ResizePreset("custom", "Custom Size", 0, 0, "Any dimension", isCustom = true)
)

enum class CompressionPreset(val label: String, val quality: Int, val description: String) {
    LOW("Low", 90, "Minimal loss • Sharpest"),
    MEDIUM("Medium", 72, "Balanced • Recommended"),
    HIGH("High", 45, "Smallest size • Web fast")
}

enum class CropAspectRatio(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("Square (1:1)", 1f),
    PORTRAIT("Portrait (3:4)", 3f / 4f),
    LANDSCAPE("Landscape (4:3)", 4f / 3f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_9_16("9:16", 9f / 16f)
}

data class CropTransformState(
    val aspectRatio: CropAspectRatio = CropAspectRatio.FREE,
    val leftFraction: Float = 0f,
    val topFraction: Float = 0f,
    val rightFraction: Float = 1f,
    val bottomFraction: Float = 1f,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false
) {
    val isDefault: Boolean
        get() = aspectRatio == CropAspectRatio.FREE &&
            leftFraction <= 0.001f &&
            topFraction <= 0.001f &&
            rightFraction >= 0.999f &&
            bottomFraction >= 0.999f &&
            rotationDegrees == 0 &&
            !flipHorizontal &&
            !flipVertical
}

enum class EditorSubTab(val label: String) {
    RESIZE("Resize"),
    COMPRESS("Compress"),
    CONVERT("Convert"),
    CROP("Crop"),
    COMPARE("Compare")
}

data class LoadedImage(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val sourceFormat: ImageFormat,
    val originalWidth: Int,
    val originalHeight: Int,
    val originalSizeBytes: Long,
    val hasTransparency: Boolean,
    val bitmap: Bitmap
)

data class EditConfig(
    val targetWidth: Int,
    val targetHeight: Int,
    val lockAspectRatio: Boolean = true,
    val unit: ResizeUnit = ResizeUnit.PIXELS,
    val dpi: Int = 300,
    val quality: Int = 85,
    val outputFormat: ImageFormat = ImageFormat.JPEG,
    val customFileName: String = "",
    val cropTransform: CropTransformState = CropTransformState()
)

data class ProcessedResult(
    val bitmap: Bitmap,
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val format: ImageFormat,
    val quality: Int,
    val sizeBytes: Long,
    val processingTimeMs: Long
)

enum class BulkItemStatus {
    PENDING,
    PROCESSING,
    DONE,
    FAILED
}

data class BulkImageItem(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val originalWidth: Int,
    val originalHeight: Int,
    val originalSizeBytes: Long,
    val sourceFormat: ImageFormat,
    val hasTransparency: Boolean,
    val status: BulkItemStatus = BulkItemStatus.PENDING,
    val errorMessage: String? = null,
    val result: ProcessedResult? = null
)

data class RecentImageEntry(
    val id: String,
    val uri: Uri,
    val fileName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val format: ImageFormat,
    val lastAction: String
)

enum class QuickToolId {
    SIZE_REDUCER,
    PASSPORT_PHOTO,
    SOCIAL_MEDIA,
    INSTAGRAM_POST,
    INSTAGRAM_STORY,
    YOUTUBE_THUMBNAIL,
    FACEBOOK_COVER,
    WHATSAPP_DP,
    WEBSITE_OPTIMIZER
}

data class QuickToolSpec(
    val id: QuickToolId,
    val title: String,
    val subtitle: String,
    val badge: String,
    val targetWidth: Int?,
    val targetHeight: Int?,
    val targetFormat: ImageFormat,
    val targetQuality: Int,
    val initialSubTab: EditorSubTab
)

val AllQuickTools = listOf(
    QuickToolSpec(
        id = QuickToolId.SIZE_REDUCER,
        title = "Image Size Reducer",
        subtitle = "Shrink KB/MB size cleanly",
        badge = "Compress",
        targetWidth = null,
        targetHeight = null,
        targetFormat = ImageFormat.JPEG,
        targetQuality = 70,
        initialSubTab = EditorSubTab.COMPRESS
    ),
    QuickToolSpec(
        id = QuickToolId.PASSPORT_PHOTO,
        title = "Passport Photo",
        subtitle = "2×2 in (600 × 600 px @ 300 DPI)",
        badge = "600×600",
        targetWidth = 600,
        targetHeight = 600,
        targetFormat = ImageFormat.JPEG,
        targetQuality = 95,
        initialSubTab = EditorSubTab.RESIZE
    ),
    QuickToolSpec(
        id = QuickToolId.SOCIAL_MEDIA,
        title = "Social Media",
        subtitle = "Universal HD square post",
        badge = "1080×1080",
        targetWidth = 1080,
        targetHeight = 1080,
        targetFormat = ImageFormat.JPEG,
        targetQuality = 88,
        initialSubTab = EditorSubTab.RESIZE
    ),
    QuickToolSpec(
        id = QuickToolId.INSTAGRAM_POST,
        title = "Instagram Post",
        subtitle = "Crisp 4:5 portrait feed frame",
        badge = "1080×1350",
        targetWidth = 1080,
        targetHeight = 1350,
        targetFormat = ImageFormat.JPEG,
        targetQuality = 88,
        initialSubTab = EditorSubTab.RESIZE
    ),
    QuickToolSpec(
        id = QuickToolId.INSTAGRAM_STORY,
        title = "Instagram Story",
        subtitle = "Full-screen vertical 9:16",
        badge = "1080×1920",
        targetWidth = 1080,
        targetHeight = 1920,
        targetFormat = ImageFormat.JPEG,
        targetQuality = 86,
        initialSubTab = EditorSubTab.RESIZE
    ),
    QuickToolSpec(
        id = QuickToolId.YOUTUBE_THUMBNAIL,
        title = "YouTube Thumbnail",
        subtitle = "Widescreen 16:9 HD cover",
        badge = "1280×720",
        targetWidth = 1280,
        targetHeight = 720,
        targetFormat = ImageFormat.JPEG,
        targetQuality = 90,
        initialSubTab = EditorSubTab.RESIZE
    ),
    QuickToolSpec(
        id = QuickToolId.FACEBOOK_COVER,
        title = "Facebook Cover",
        subtitle = "Desktop & mobile banner fit",
        badge = "820×312",
        targetWidth = 820,
        targetHeight = 312,
        targetFormat = ImageFormat.PNG,
        targetQuality = 90,
        initialSubTab = EditorSubTab.RESIZE
    ),
    QuickToolSpec(
        id = QuickToolId.WHATSAPP_DP,
        title = "WhatsApp DP",
        subtitle = "Centered circular-safe avatar",
        badge = "640×640",
        targetWidth = 640,
        targetHeight = 640,
        targetFormat = ImageFormat.JPEG,
        targetQuality = 88,
        initialSubTab = EditorSubTab.RESIZE
    ),
    QuickToolSpec(
        id = QuickToolId.WEBSITE_OPTIMIZER,
        title = "Website Optimizer",
        subtitle = "Next-gen WebP • Fast page load",
        badge = "WebP 80%",
        targetWidth = 1600,
        targetHeight = null,
        targetFormat = ImageFormat.WEBP,
        targetQuality = 80,
        initialSubTab = EditorSubTab.CONVERT
    )
)
