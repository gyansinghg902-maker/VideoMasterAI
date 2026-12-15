package com.djgyansingh.videomasterai.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException

data class SavedMediaResult(
    val success: Boolean,
    val contentUri: Uri? = null,
    val displayName: String? = null,
    val errorMessage: String? = null
)

class MediaStoreExportSaver(
    private val context: Context
) {

    suspend fun saveVideoToGallery(
        sourceFilePath: String,
        displayName: String = "VideoMasterAI_${System.currentTimeMillis()}.mp4",
        mimeType: String = "video/mp4",
        relativeSubfolder: String = "VideoMasterAI"
    ): SavedMediaResult = withContext(Dispatchers.IO) {
        val sourceFile = File(sourceFilePath)
        if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0L) {
            return@withContext SavedMediaResult(
                success = false,
                errorMessage = "Exported video file does not exist or is empty"
            )
        }

        val cleanName = sanitizeDisplayName(displayName, mimeType)
        val relativePath = "${Environment.DIRECTORY_MOVIES}/$relativeSubfolder"

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, cleanName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        var itemUri: Uri? = null
        try {
            itemUri = resolver.insert(collectionUri, values)
                ?: return@withContext SavedMediaResult(
                    success = false,
                    errorMessage = "Failed to create MediaStore video entry"
                )

            resolver.openOutputStream(itemUri)?.use { outStream ->
                FileInputStream(sourceFile).use { inStream ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read <= 0) break
                        outStream.write(buffer, 0, read)
                    }
                    outStream.flush()
                }
            } ?: throw IOException("Unable to open output stream for MediaStore URI")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(itemUri, publishValues, null, null)
            }

            SavedMediaResult(
                success = true,
                contentUri = itemUri,
                displayName = cleanName,
                errorMessage = null
            )
        } catch (e: Exception) {
            if (itemUri != null) {
                runCatching { resolver.delete(itemUri, null, null) }
            }
            SavedMediaResult(
                success = false,
                contentUri = null,
                displayName = cleanName,
                errorMessage = e.message ?: "Failed to save video to gallery"
            )
        }
    }

    private fun sanitizeDisplayName(rawName: String, mimeType: String): String {
        val ext = if (mimeType.contains("webm", ignoreCase = true)) ".webm" else ".mp4"
        val cleaned = rawName.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        val base = if (cleaned.isBlank()) "VideoMasterAI_${System.currentTimeMillis()}" else cleaned
        return if (base.endsWith(ext, ignoreCase = true)) base else "$base$ext"
    }
}
