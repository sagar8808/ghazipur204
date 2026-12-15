package com.example

import com.example.engine.ExportManager
import com.example.engine.ImageProcessor
import com.example.model.CropAspectRatio
import com.example.model.ImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

class ExampleUnitTest {

    @Test
    fun `dpi cm and inches conversions are accurate`() {
        assertEquals(300, ImageProcessor.inchesToPixels(1f, 300))
        assertEquals(2.0f, ImageProcessor.pixelsToInches(600, 300), 0.01f)
        assertEquals(300, ImageProcessor.cmToPixels(2.54f, 300))
        assertEquals(2.54f, ImageProcessor.pixelsToCm(300, 300), 0.01f)
    }

    @Test
    fun `crop rotation and aspect ratio fit compute exact dimensions`() {
        val fitSquare = ImageProcessor.fitCropRectForAspectRatio(1000, 500, CropAspectRatio.SQUARE)
        assertEquals(0.25f, fitSquare.leftFraction, 0.01f)
        assertEquals(0.75f, fitSquare.rightFraction, 0.01f)
        val (w1, h1) = ImageProcessor.computeCroppedDimensions(1000, 500, fitSquare)
        assertEquals(500, w1)
        assertEquals(500, h1)

        // When rotated 90 deg (500x1000), refitting 1:1 produces 500x500
        val rotatedFit = ImageProcessor.fitCropRectForAspectRatio(500, 1000, CropAspectRatio.SQUARE)
            .copy(rotationDegrees = 90)
        val (w2, h2) = ImageProcessor.computeCroppedDimensions(1000, 500, rotatedFit)
        assertEquals(500, w2)
        assertEquals(500, h2)
    }

    @Test
    fun `image format metadata and mime detection work correctly`() {
        assertEquals(ImageFormat.PNG, ImageFormat.fromMimeType("image/png", "logo.png"))
        assertEquals(ImageFormat.WEBP, ImageFormat.fromMimeType(null, "hero.webp"))
        assertEquals(ImageFormat.JPEG, ImageFormat.fromMimeType("image/jpeg", "photo.jpg"))

        assertFalse(ImageFormat.JPEG.supportsTransparency)
        assertTrue(ImageFormat.PNG.supportsTransparency)
        assertTrue(ImageFormat.WEBP.supportsTransparency)
    }

    @Test
    fun `export manager builds sanitized filenames and valid deduplicated zip`() {
        val outName = ExportManager.buildOutputFileName("my holiday pic!", "IMG_001.png", ImageFormat.WEBP)
        assertEquals("my_holiday_pic_.webp", outName)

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
