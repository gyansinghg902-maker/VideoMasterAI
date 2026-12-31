@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private val VcBackground = Color(0xFF100B1D)
private val VcCard = Color(0xFF211832)
private val VcPurple = Color(0xFF8B5CF6)
private val VcGold = Color(0xFFD6B66A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoConverterFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var source by remember { mutableStateOf<Uri?>(null) }
    var resolution by remember { mutableStateOf("Original") }
    var quality by remember { mutableIntStateOf(80) }
    var keepAudio by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var status by remember { mutableStateOf("वीडियो चुनें और MP4 आउटपुट सेट करें।") }
    var transformer by remember { mutableStateOf<Transformer?>(null) }
    var progressJob by remember { mutableStateOf<Job?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            source = uri
            resultFile = null
            status = "वीडियो चुना गया।"
        }
    }

    fun cancelConversion() {
        progressJob?.cancel()
        progressJob = null
        runCatching { transformer?.cancel() }
        transformer = null
        running = false
        status = "कन्वर्ज़न रद्द किया गया।"
    }

    DisposableEffect(Unit) {
        onDispose {
            progressJob?.cancel()
            if (running) runCatching { transformer?.cancel() }
        }
    }

    fun startConversion() {
        val input = source ?: return
        if (running) return

        val dimensions: Pair<Int, Int>? = when (resolution) {
            "480p" -> 854 to 480
            "720p" -> 1280 to 720
            "1080p" -> 1920 to 1080
            else -> null
        }
        val baseBitrate = when (resolution) {
            "480p" -> 1_500_000
            "720p" -> 3_500_000
            "1080p" -> 8_000_000
            else -> 6_000_000
        }
        val targetBitrate = (baseBitrate * (quality / 80.0)).toInt().coerceIn(500_000, 25_000_000)
        val outputDir = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
            "VideoMasterAI/Converted"
        )
        if (!outputDir.exists() && !outputDir.mkdirs()) {
            status = "Output folder नहीं बन पाया।"
            scope.launch { snackbar.showSnackbar(status) }
            return
        }
        val output = File(outputDir, "VMAI_Converted_${System.currentTimeMillis()}.mp4")
        val videoEffects = if (dimensions == null) emptyList() else listOf(
            Presentation.createForWidthAndHeight(
                dimensions.first,
                dimensions.second,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
        )
        val editedItem = EditedMediaItem.Builder(MediaItem.fromUri(input))
            .setRemoveAudio(!keepAudio)
            .setEffects(Effects(emptyList(), videoEffects))
            .build()
        val sequence = EditedMediaItemSequence.Builder(editedItem).build()
        val composition = Composition.Builder(listOf(sequence)).build()
        val encoderSettings = VideoEncoderSettings.Builder()
            .setBitrate(targetBitrate)
            .build()
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(encoderSettings)
            .build()

        running = true
        progress = 1
        resultFile = null
        status = "MP4 (H.264${if (keepAudio) "/AAC" else ""}) कन्वर्ज़न शुरू…"

        val active = Transformer.Builder(context)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .setEncoderFactory(encoderFactory)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    progressJob?.cancel()
                    running = false
                    progress = 100
                    transformer = null
                    if (output.exists() && output.length() > 0L) {
                        resultFile = output
                        status = "कन्वर्ज़न पूरा हुआ।"
                        scope.launch { snackbar.showSnackbar("MP4 वीडियो तैयार है।") }
                    } else {
                        output.delete()
                        status = "Export file नहीं बनी।"
                        scope.launch { snackbar.showSnackbar(status) }
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    progressJob?.cancel()
                    output.delete()
                    running = false
                    transformer = null
                    status = "कन्वर्ज़न विफल: ${exportException.localizedMessage ?: "अज्ञात त्रुटि"}"
                    scope.launch { snackbar.showSnackbar(status) }
                }
            })
            .build()

        transformer = active
        try {
            active.start(composition, output.absolutePath)
            progressJob?.cancel()
            progressJob = scope.launch {
                val holder = ProgressHolder()
                while (running) {
                    val state = runCatching { active.getProgress(holder) }
                        .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        progress = holder.progress.coerceIn(0, 99)
                    }
                    delay(350)
                }
            }
        } catch (error: Exception) {
            output.delete()
            running = false
            transformer = null
            status = "Export शुरू नहीं हुआ: ${error.localizedMessage ?: "त्रुटि"}"
            scope.launch { snackbar.showSnackbar(status) }
        }
    }

    Scaffold(
        containerColor = VcBackground,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Video Converter", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    OutlinedButton(onClick = onBack, enabled = !running) {
                        Text("← वापस", color = VcGold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = VcBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("वीडियो को MP4 में बदलें", color = Color.White, fontWeight = FontWeight.Bold)
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VcCard)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOURCE VIDEO", color = VcGold, fontWeight = FontWeight.Bold)
                    Text(source?.lastPathSegment ?: "कोई वीडियो नहीं चुना गया", color = Color.White)
                    Button(
                        onClick = { picker.launch(arrayOf("video/*")) },
                        enabled = !running,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = VcPurple)
                    ) { Text("फोन से वीडियो चुनें") }
                }
            }
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VcCard)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("OUTPUT SETTINGS", color = VcGold, fontWeight = FontWeight.Bold)
                    Text("Format: MP4 · H.264${if (keepAudio) " · AAC Audio" else " · No Audio"}", color = Color.White)
                    Text("Resolution: $resolution", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Original", "480p", "720p", "1080p").forEach { option ->
                            if (resolution == option) {
                                Button(onClick = { resolution = option }, enabled = !running) { Text(option) }
                            } else {
                                OutlinedButton(onClick = { resolution = option }, enabled = !running) { Text(option) }
                            }
                        }
                    }
                    Text("Bitrate quality: $quality%", color = Color.White)
                    Slider(
                        value = quality.toFloat(),
                        onValueChange = { quality = it.toInt() },
                        valueRange = 40f..100f,
                        enabled = !running
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("ऑडियो शामिल करें", color = Color.White)
                        Switch(checked = keepAudio, onCheckedChange = { keepAudio = it }, enabled = !running)
                    }
                }
            }
            Text(status, color = if (status.startsWith("कन्वर्ज़न विफल") || status.startsWith("Export")) Color(0xFFFF8A80) else VcGold)
            if (running) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(progress = { progress / 100f }, color = VcGold)
                    Text("  $progress%", color = Color.White)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { cancelConversion() }) { Text("रद्द करें") }
                }
            }
            Button(
                onClick = { startConversion() },
                enabled = source != null && !running,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = VcPurple)
            ) { Text("CONVERT TO MP4", fontWeight = FontWeight.Bold) }
            resultFile?.let { file ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = VcCard)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("सफलतापूर्वक सेव हुआ", color = VcGold, fontWeight = FontWeight.Bold)
                        Text(file.name, color = Color.White)
                        Text(file.absolutePath, color = Color.LightGray)
                        Text("Size: ${file.length() / 1024} KB", color = Color.White)
                    }
                }
            }
            Text(
                "सेव स्थान: Android app के Movies/VideoMasterAI/Converted फ़ोल्डर में। केवल MP4 आउटपुट उपलब्ध है।",
                color = Color(0xFFBDB5CA)
            )
        }
    }
}
