
package com.djgyansingh.videomasterai.export

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.io.FileInputStream

object MediaStoreExporter {

    fun saveVideoToGallery(
        context: Context,
        tempVideoFile: File,
        displayName: String =
            "VideoMasterAI_${System.currentTimeMillis()}.mp4"
    ): Uri? {

        if (!tempVideoFile.exists() || tempVideoFile.length() == 0L) {
            return null
        }

        val resolver = context.contentResolver

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "Movies/VideoMasterAI"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val collectionUri =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(
                    MediaStore.VOLUME_EXTERNAL_PRIMARY
                )
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

        val itemUri = resolver.insert(collectionUri, values)
            ?: return null

        return try {
            val outputStream = resolver.openOutputStream(itemUri)
                ?: throw IllegalStateException("Gallery output stream unavailable")

            outputStream.use { output ->
                FileInputStream(tempVideoFile).use { input ->
                    input.copyTo(output)
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val completedValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }

                resolver.update(
                    itemUri,
                    completedValues,
                    null,
                    null
                )
            }

            itemUri

        } catch (e: Exception) {
            resolver.delete(itemUri, null, null)
            null
        }
    }
}
