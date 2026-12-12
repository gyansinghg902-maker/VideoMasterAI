package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.io.File

object MediaUriGuard {

    fun tryTakePersistableReadPermission(context: Context, uri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // कुछ providers persistable permission नहीं देते; अस्थायी read access फिर भी काम करता है
        } catch (_: Exception) {
        }
    }

    fun safeDelete(file: File?) {
        if (file == null) return
        try {
            if (file.exists()) {
                file.delete()
            }
        } catch (_: Exception) {
        }
    }
}
