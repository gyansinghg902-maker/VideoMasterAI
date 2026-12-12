package com.djgyansingh.videomasterai.engine

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.ExportException

object Media3SafeRunner {

    @OptIn(UnstableApi::class)
    fun readableErrorMessage(exception: ExportException): String {
        return when (exception.errorCode) {
            ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
            ExportException.ERROR_CODE_DECODER_INIT_FAILED ->
                "Codec init failed on this device. Try 720p / 30 FPS."

            ExportException.ERROR_CODE_ENCODING_FAILED,
            ExportException.ERROR_CODE_DECODING_FAILED ->
                "Video encoding/decoding error. Check clip format and try again."

            ExportException.ERROR_CODE_IO_UNSPECIFIED,
            ExportException.ERROR_CODE_IO_READ_PERMISSION_FAILED,
            ExportException.ERROR_CODE_IO_NO_SPACE ->
                "Storage or file read error. Check free space and file access."

            ExportException.ERROR_CODE_MUXING_FAILED ->
                "Failed to write output MP4 file."

            else -> exception.localizedMessage ?: "Export error (${exception.errorCode})"
        }
    }
}
