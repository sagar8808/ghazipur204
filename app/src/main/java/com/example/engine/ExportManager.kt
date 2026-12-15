package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.model.ImageFormat
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ExportManager {

    fun buildOutputFileName(customName: String, originalName: String, format: ImageFormat): String {
        val cleanBase = customName.trim()
            .ifBlank { "${ImageProcessor.stripExtension(originalName)}_resized" }
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val stripped = ImageProcessor.stripExtension(cleanBase)
        return "$stripped.${format.extension}"
    }

    fun saveImageToMediaStore(
        context: Context,
        bytes: ByteArray,
        fileName: String,
        format: ImageFormat
    ): Result<Uri> {
        return runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                throw UnsupportedOperationException("Direct MediaStore save requires Android 10+. Use Save As.")
            }
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_PICTURES}/Pixel Resizer"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IllegalStateException("Could not create MediaStore entry.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                    out.flush()
                } ?: throw IllegalStateException("Could not open output stream.")

                contentValues.clear()
                contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
                uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }
    }

    fun saveZipToMediaStore(
        context: Context,
        zipBytes: ByteArray,
        zipFileName: String
    ): Result<Uri> {
        return runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                throw UnsupportedOperationException("Direct Downloads save requires Android 10+. Use Save As.")
            }
            val resolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, zipFileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    "${Environment.DIRECTORY_DOWNLOADS}/Pixel Resizer"
                )
                put(MediaStore.Downloads.IS_PENDING, 1)
            }

            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IllegalStateException("Could not create Downloads entry.")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(zipBytes)
                    out.flush()
                } ?: throw IllegalStateException("Could not write ZIP archive.")

                contentValues.clear()
                contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, contentValues, null, null)
                uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        }
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> {
        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(bytes)
                out.flush()
            } ?: throw IllegalStateException("Could not open destination file.")
        }
    }

    fun createZipArchive(entries: List<Pair<String, ByteArray>>): ByteArray {
        val baos = ByteArrayOutputStream()
        val usedNames = mutableSetOf<String>()
        ZipOutputStream(baos).use { zos ->
            for ((rawName, data) in entries) {
                val uniqueName = deduplicateName(rawName, usedNames)
                usedNames.add(uniqueName)
                zos.putNextEntry(ZipEntry(uniqueName))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun deduplicateName(fileName: String, used: Set<String>): String {
        if (fileName !in used) return fileName
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var index = 1
        while ("${base}_$index$ext" in used) {
            index++
        }
        return "${base}_$index$ext"
    }
}
