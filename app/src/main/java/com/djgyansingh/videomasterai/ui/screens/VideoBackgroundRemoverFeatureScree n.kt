@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.djgyansingh.videomasterai.ui.screens

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.ai.SelfieFrameSegmentationEngine
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private val BgRemoverBackground = Color(0xFF100B1D)
private val BgRemoverCard = Color(0xFF211832)
private val BgRemoverPurple = Color(0xFF8B5CF6)
private val BgRemoverGold = Color(0xFFD6B66A)

/**
 * Removes the background from one selected video frame and saves it as a
 * transparent PNG. This screen exports a still frame, not a complete video.
 */
@Composable
fun VideoBackgroundRemoverFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val worker = remember { Executors.newSingleThreadExecutor() }
    val engine = remember { SelfieFrameSegmentationEngine() }

    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var frameSeconds by remember { mutableFloatStateOf(0f) }
    var durationSeconds by remember { mutableFloatStateOf(0f) }
    var threshold by remember { mutableFloatStateOf(0.45f) }
    var processing by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf("वीडियो चुनें और वह समय चुनें जिसका background हटाना है।")
    }
    var resultBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var outputFile by remember { mutableStateOf<File?>(null) }

    DisposableEffect(engine, worker) {
        onDispose {
            worker.shutdownNow()
            engine.close()
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) {
            status = "वीडियो नहीं चुना गया।"
        } else {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            videoUri = uri
            frameSeconds = 0f
            durationSeconds = 0f
            resultBitmap = null
            outputFile = null
            processing = true
            status = "वीडियो की अवधि पढ़ी जा रही है…"

            worker.execute {
                var retriever: MediaMetadataRetriever? = null
                val duration = try {
                    retriever = MediaMetadataRetriever()
                    retriever.setDataSource(context, uri)
                    val durationMs = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_DURATION
                    )?.toLongOrNull() ?: 0L
                    (durationMs / 1000f).coerceAtLeast(0f)
                } catch (error: Exception) {
                    -1f
                } finally {
                    runCatching { retriever?.release() }
                }

                mainHandler.post {
                    if (videoUri == uri) {
                        durationSeconds = duration.coerceAtLeast(0f)
                        processing = false
                        status = if (duration > 0f) {
                            "वीडियो चुना गया। अवधि: ${duration.toInt()} सेकंड।"
                        } else {
                            "वीडियो चुना गया, लेकिन इसकी अवधि नहीं पढ़ी जा सकी।"
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        containerColor = BgRemoverBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Video Background Remover",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BgRemoverBackground
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BgRemoverCard)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("SOURCE VIDEO", color = BgRemoverGold, fontWeight = FontWeight.Bold)
                    Text(
                        videoUri?.lastPathSegment ?: "कोई वीडियो नहीं चुना गया",
                        color = Color.White
                    )
                    Button(
                        onClick = { picker.launch(arrayOf("video/*")) },
                        enabled = !processing,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = BgRemoverPurple)
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null)
                        Text("  वीडियो चुनें")
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = BgRemoverCard)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("FRAME SETTINGS", color = BgRemoverGold, fontWeight = FontWeight.Bold)
                    Text(
                        "Frame time: ${frameSeconds.toInt()} seconds",
                        color = Color.White
                    )
                    Slider(
                        value = frameSeconds,
                        onValueChange = { frameSeconds = it },
                        valueRange = 0f..durationSeconds.coerceAtLeast(1f),
                        enabled = videoUri != null && durationSeconds > 0f && !processing
                    )
                    Text(
                        "Mask confidence: ${(threshold * 100).toInt()}%",
                        color = Color.White
                    )
                    Slider(
                        value = threshold,
                        onValueChange = { threshold = it },
                        valueRange = 0.1f..0.9f,
                        enabled = !processing
                    )
                    Text(
                        "ऊँचा confidence mask को अधिक सख्त बनाता है; किनारों पर कुछ हिस्सा हट सकता है।",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Button(
                onClick = {
                    val selectedUri = videoUri ?: return@Button
                    val selectedTimeUs = (frameSeconds * 1_000_000L).toLong()
                    val selectedThreshold = threshold

                    processing = true
                    status = "वीडियो फ्रेम निकाला जा रहा है…"
                    resultBitmap = null
                    outputFile = null

                    worker.execute {
                        var frame: Bitmap? = null
                        val frameReleased = AtomicBoolean(false)

                        fun releaseFrame() {
                            if (frameReleased.compareAndSet(false, true)) {
                                frame?.let { bitmap ->
                                    if (!bitmap.isRecycled) bitmap.recycle()
                                }
                            }
                        }

                        try {
                            val retriever = MediaMetadataRetriever()
                            try {
                                retriever.setDataSource(context, selectedUri)
                                frame = retriever.getFrameAtTime(
                                    selectedTimeUs,
                                    MediaMetadataRetriever.OPTION_CLOSEST
                                ) ?: error("इस समय पर वीडियो फ्रेम नहीं मिला।")
                            } finally {
                                retriever.release()
                            }

                            val sourceFrame = frame ?: error("वीडियो फ्रेम उपलब्ध नहीं है।")

                            engine.processFrame(
                                source = sourceFrame,
                                confidenceThreshold = selectedThreshold,
                                onSuccess = { transparent ->
                                    try {
                                        val directory = File(
                                            context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
                                                ?: context.filesDir,
                                            "VideoMasterAI/BackgroundRemoved"
                                        )
                                        if (!directory.exists() && !directory.mkdirs()) {
                                            error("Output folder नहीं बन पाया।")
                                        }

                                        val file = File(
                                            directory,
                                            "VMAI_NoBackground_${System.currentTimeMillis()}.png"
                                        )
                                        FileOutputStream(file).use { stream ->
                                            val saved = transparent.compress(
                                                Bitmap.CompressFormat.PNG,
                                                100,
                                                stream
                                            )
                                            if (!saved) error("PNG save नहीं हुआ।")
                                            stream.flush()
                                        }

                                        mainHandler.post {
                                            resultBitmap = transparent
                                            outputFile = file
                                            status = "Background हटाकर transparent PNG सेव कर दिया गया।"
                                            processing = false
                                        }
                                    } catch (error: Exception) {
                                        if (!transparent.isRecycled) transparent.recycle()
                                        mainHandler.post {
                                            status = "त्रुटि: ${error.localizedMessage ?: "PNG save विफल"}"
                                            processing = false
                                        }
                                    } finally {
                                        releaseFrame()
                                    }
                                },
                                onFailure = { error ->
                                    releaseFrame()
                                    mainHandler.post {
                                        status = "त्रुटि: ${error.localizedMessage ?: "Segmentation विफल"}"
                                        processing = false
                                    }
                                }
                            )
                        } catch (error: Exception) {
                            releaseFrame()
                            mainHandler.post {
                                status = "त्रुटि: ${error.localizedMessage ?: "Frame processing विफल"}"
                                processing = false
                            }
                        }
                    }
                },
                enabled = videoUri != null && durationSeconds > 0f && !processing,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = BgRemoverPurple)
            ) {
                Text("REMOVE BACKGROUND FROM FRAME")
            }

            if (processing) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = BgRemoverGold)
                    Text("AI segmentation चल रही है…", color = Color.White)
                }
            }

            Text(status, color = BgRemoverGold)

            resultBitmap?.let { bitmap ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = BgRemoverCard)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Background removed video frame",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                        )
                        Text(
                            outputFile?.absolutePath.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}
