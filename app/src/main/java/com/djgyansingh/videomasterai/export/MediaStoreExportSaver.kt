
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

        if (!mimeType.startsWith("video/", ignoreCase = true)) {
            return@withContext SavedMediaResult(
                success = false,
                errorMessage = "Invalid video MIME type"
            )
        }

        val cleanName = sanitizeDisplayName(displayName, mimeType)
        val safeFolder = sanitizeFolderName(relativeSubfolder)

        val resolver = context.contentResolver

        val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(
                MediaStore.VOLUME_EXTERNAL_PRIMARY
            )
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, cleanName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/$safeFolder"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        var itemUri: Uri? = null

        try {
            itemUri = resolver.insert(collectionUri, values)
                ?: throw IOException("Failed to create MediaStore video entry")

            val outputStream = resolver.openOutputStream(itemUri, "w")
                ?: throw IOException("Unable to open gallery output stream")

            outputStream.use { output ->
                FileInputStream(sourceFile).use { input ->
                    val buffer = ByteArray(64 * 1024)

                    while (true) {
                        val count = input.read(buffer)
                        if (count == -1) break

                        output.write(buffer, 0, count)
                    }

                    output.flush()
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }

                val updatedRows = resolver.update(
                    itemUri,
                    publishValues,
                    null,
                    null
                )

                if (updatedRows <= 0) {
                    throw IOException("Failed to publish video in gallery")
                }
            }

            SavedMediaResult(
                success = true,
                contentUri = itemUri,
                displayName = cleanName
            )

        } catch (e: Exception) {

            itemUri?.let { uri ->
                runCatching {
                    resolver.delete(uri, null, null)
                }
            }

            SavedMediaResult(
                success = false,
                contentUri = null,
                displayName = cleanName,
                errorMessage = e.message
                    ?: "Failed to save video to gallery"
            )
        }
    }

    private fun sanitizeDisplayName(
        rawName: String,
        mimeType: String
    ): String {

        val extension = when {
            mimeType.contains("webm", ignoreCase = true) -> ".webm"
            mimeType.contains("quicktime", ignoreCase = true) -> ".mov"
            else -> ".mp4"
        }

        val cleaned = rawName
            .trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.')

        val base = if (cleaned.isBlank()) {
            "VideoMasterAI_${System.currentTimeMillis()}"
        } else {
            cleaned
        }

        val withoutOldExtension = base
            .removeSuffixIgnoreCase(".mp4")
            .removeSuffixIgnoreCase(".webm")
            .removeSuffixIgnoreCase(".mov")

        return withoutOldExtension + extension
    }

    private fun sanitizeFolderName(rawFolder: String): String {
        val cleaned = rawFolder
            .replace("\\", "_")
            .replace("/", "_")
            .replace("..", "_")
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .trim('_')

        return cleaned.ifBlank { "VideoMasterAI" }
    }

    private fun String.removeSuffixIgnoreCase(suffix: String): String {
        return if (endsWith(suffix, ignoreCase = true)) {
            dropLast(suffix.length)
        } else {
            this
        }
    }
}
