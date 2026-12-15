package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.engine.ExportManager
import com.example.engine.ImageProcessor
import com.example.model.CropAspectRatio
import com.example.model.CropTransformState
import com.example.model.EditConfig
import com.example.model.ImageFormat
import com.example.model.LoadedImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches Pixel Resizer`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Pixel Resizer", appName)
    }

    @Test
    fun `image processor resizes and converts PNG with transparency to JPEG and WebP`() {
        val srcBitmap = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).apply {
            val canvas = Canvas(this)
            canvas.drawColor(Color.TRANSPARENT)
            val paint = android.graphics.Paint().apply { color = Color.BLUE }
            canvas.drawRect(50f, 50f, 350f, 150f, paint)
        }

        val loaded = LoadedImage(
            id = "test-1",
            uri = Uri.parse("content://test/sample.png"),
            fileName = "sample.png",
            mimeType = "image/png",
            sourceFormat = ImageFormat.PNG,
            originalWidth = 400,
            originalHeight = 200,
            originalSizeBytes = 12000L,
            hasTransparency = true,
            bitmap = srcBitmap
        )

        val jpgRes = ImageProcessor.processImage(
            loaded,
            EditConfig(
                targetWidth = 200,
                targetHeight = 100,
                quality = 75,
                outputFormat = ImageFormat.JPEG
            )
        ).getOrThrow()

        assertEquals(200, jpgRes.width)
        assertEquals(100, jpgRes.height)
        assertEquals(ImageFormat.JPEG, jpgRes.format)
        assertTrue(jpgRes.sizeBytes > 0)
        // Corner pixel should be filled white when transparent PNG is converted to JPEG
        assertEquals(Color.WHITE, jpgRes.bitmap.getPixel(0, 0))

        val webpRes = ImageProcessor.processImage(
            loaded,
            EditConfig(
                targetWidth = 100,
                targetHeight = 50,
                quality = 80,
                outputFormat = ImageFormat.WEBP
            )
        ).getOrThrow()

        assertEquals(100, webpRes.width)
        assertEquals(50, webpRes.height)
        assertEquals(ImageFormat.WEBP, webpRes.format)
        assertTrue(webpRes.sizeBytes > 0)
    }

    @Test
    fun `crop rotation and aspect ratio fit compute exact dimensions`() {
        val fitSquare = ImageProcessor.fitCropRectForAspectRatio(1000, 500, CropAspectRatio.SQUARE)
        val rotated = fitSquare.copy(rotationDegrees = 90)
        val (w, h) = ImageProcessor.computeCroppedDimensions(1000, 500, rotated)
        assertEquals(500, w)
        assertEquals(500, h)
    }

    @Test
    fun `dpi cm and inches conversions are accurate`() {
        assertEquals(300, ImageProcessor.inchesToPixels(1f, 300))
        assertEquals(2.0f, ImageProcessor.pixelsToInches(600, 300), 0.01f)
        val px = ImageProcessor.cmToPixels(2.54f, 300)
        assertEquals(300, px)
    }

    @Test
    fun `export manager creates valid deduplicated zip archive`() {
        val zipBytes = ExportManager.createZipArchive(
            listOf(
                "photo.jpg" to byteArrayOf(1, 2, 3),
                "photo.jpg" to byteArrayOf(4, 5, 6),
                "banner.png" to byteArrayOf(7, 8, 9)
            )
        )
        val entryNames = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entryNames.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertEquals(listOf("photo.jpg", "photo_1.jpg", "banner.png"), entryNames)
    }
}
