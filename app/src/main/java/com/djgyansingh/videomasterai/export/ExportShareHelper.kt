package com.djgyansingh.videomasterai.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

class ExportShareHelper(
    private val context: Context,
    private val authority: String = "${context.packageName}.fileprovider"
) {

    fun buildShareUri(
        filePath: String,
        directContentUri: Uri? = null
    ): Uri? {
        if (directContentUri != null) {
            return directContentUri
        }
        val file = File(filePath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            return null
        }
        return runCatching {
            FileProvider.getUriForFile(context.applicationContext, authority, file)
        }.getOrNull()
    }

    fun createShareVideoIntent(
        filePath: String,
        directContentUri: Uri? = null,
        mimeType: String = "video/mp4",
        chooserTitle: String = "Share Exported Video"
    ): Intent? {
        val uri = buildShareUri(filePath = filePath, directContentUri = directContentUri) ?: return null

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "video/mp4" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        return Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun createOpenVideoIntent(
        filePath: String,
        directContentUri: Uri? = null,
        mimeType: String = "video/mp4"
    ): Intent? {
        val uri = buildShareUri(filePath = filePath, directContentUri = directContentUri) ?: return null

        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType.ifBlank { "video/mp4" })
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun shareVideo(
        filePath: String,
        directContentUri: Uri? = null,
        mimeType: String = "video/mp4",
        chooserTitle: String = "Share Exported Video"
    ): Boolean {
        val chooserIntent = createShareVideoIntent(
            filePath = filePath,
            directContentUri = directContentUri,
            mimeType = mimeType,
            chooserTitle = chooserTitle
        ) ?: return false

        chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(chooserIntent)
            true
        }.getOrDefault(false)
    }

    fun openVideo(
        filePath: String,
        directContentUri: Uri? = null,
        mimeType: String = "video/mp4"
    ): Boolean {
        val viewIntent = createOpenVideoIntent(
            filePath = filePath,
            directContentUri = directContentUri,
            mimeType = mimeType
        ) ?: return false

        viewIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(viewIntent)
            true
        }.getOrDefault(false)
    }
}
