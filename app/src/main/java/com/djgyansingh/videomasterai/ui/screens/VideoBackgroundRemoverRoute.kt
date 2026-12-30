package com.djgyansingh.videomasterai.ui.screens

import android.graphics.Color as AndroidColor
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.djgyansingh.videomasterai.ai.VideoBackgroundRemovalExportPipeline
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

/**
 * Connects the Background Remover UI to Android's document picker and export pipeline.
 *
 * Use this route from VideoMasterRoot instead of calling VideoBackgroundRemoverScreen
 * directly. The underlying frame controller/encoder implementations must exist and
 * compile for export to run.
 */
@Composable
fun VideoBackgroundRemoverRoute(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Some document providers do not grant persistable permissions.
            }

            selectedUri = uri
            selectedName = queryDisplayName(context, uri)
        }
    }

    VideoBackgroundRemoverScreen(
        selectedVideoName = selectedName,
        isProcessing = isProcessing,
        progress = progress,
        onBack = onBack,
        onPickVideo = {
            if (!isProcessing) picker.launch(arrayOf("video/*"))
        },
        onReset = {
            selectedUri = null
            selectedName = null
            progress = 0f
        },
        onExport = { options ->
            val inputUri = selectedUri
            if (inputUri == null) {
                Toast.makeText(context, "पहले वीडियो चुनें।", Toast.LENGTH_SHORT).show()
            } else if (!isProcessing) {
                scope.launch {
                    isProcessing = true
                    progress = 0f

                    val output = File(
                        context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
                            ?: context.filesDir,
                        "BackgroundRemoved_${System.currentTimeMillis()}.mp4"
                    )

                    try {
                        val (width, height, bitRate) = when (options.quality) {
                            ExportQuality.HD -> Triple(1280, 720, 5_000_000)
                            ExportQuality.FULL_HD -> Triple(1920, 1080, 8_000_000)
                            ExportQuality.UHD -> Triple(3840, 2160, 20_000_000)
                        }

                        val backgroundColor = when (options.backgroundMode) {
                            BackgroundMode.GREEN_SCREEN -> AndroidColor.GREEN
                            BackgroundMode.BLACK,
                            BackgroundMode.TRANSPARENT -> AndroidColor.BLACK
                            BackgroundMode.WHITE -> AndroidColor.WHITE
                        }

                        val pipeline = VideoBackgroundRemovalExportPipeline(context)
                        val exported = pipeline.export(
                            videoUri = inputUri,
                            outputFile = output,
                            width = width,
                            height = height,
                            frameIntervalMs = 100L,
                            bitRate = bitRate,
                            backgroundColor = backgroundColor,
                            includeOriginalAudio = options.keepOriginalAudio,
                            onProgress = { update ->
                                progress = if (update.totalFrames > 0) {
                                    (update.processedFrames.toFloat() /
                                        update.totalFrames.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    progress
                                }
                            }
                        )

                        Toast.makeText(
                            context,
                            "Export पूरा: ${exported.name}",
                            Toast.LENGTH_LONG
                        ).show()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Toast.makeText(
                            context,
                            error.message ?: "Background removal export असफल हुआ।",
                            Toast.LENGTH_LONG
                        ).show()
                    } finally {
                        isProcessing = false
                    }
                }
            }
        }
    )
}

private fun queryDisplayName(
    context: android.content.Context,
    uri: android.net.Uri
): String {
    val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
    return try {
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameColumn >= 0 && cursor.moveToFirst()) {
                cursor.getString(nameColumn)
            } else {
                null
            }
        } ?: (uri.lastPathSegment ?: "Selected video")
    } catch (_: Exception) {
        uri.lastPathSegment ?: "Selected video"
    }
}
