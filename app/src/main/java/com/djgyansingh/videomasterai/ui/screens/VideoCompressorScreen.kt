@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.ui.screens

import android.media.MediaMetadataRetriever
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
import androidx.compose.foundation.layout.height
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
import androidx.media3.effect.Presentation
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

private val CompressorBg = Color(0xFF100B1D)
private val CompressorPanel = Color(0xFF211832)
private val CompressorPurple = Color(0xFF8B5CF6)
private val CompressorGold = Color(0xFFD6B66A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoCompressorScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var source by remember { mutableStateOf<Uri?>(null) }
    var sourceName by remember { mutableStateOf("अभी कोई वीडियो नहीं चुनी गई") }
    var duration by remember { mutableStateOf("--:--") }
    var resolution by remember { mutableStateOf("720p") }
    var qualityTarget by remember { mutableIntStateOf(75) }
    var keepAudio by remember { mutableStateOf(true) }
    var running by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var outputPath by remember { mutableStateOf<String?>(null) }
    var transformer by remember { mutableStateOf<Transformer?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            source = uri
            sourceName = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected video"
            outputPath = null
            duration = runCatching {
                MediaMetadataRetriever().use { retriever ->
                    retriever.setDataSource(context, uri)
                    val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    String.format(Locale.getDefault(), "%02d:%02d", ms / 60000, (ms / 1000) % 60)
                }
            }.getOrDefault("--:--")
        }
    }

    DisposableEffect(Unit) {
        onDispose { if (running) runCatching { transformer?.cancel() } }
    }

    fun startCompression() {
        val input = source ?: return
        if (running) return
        val dimensions = when (resolution) {
            "480p" -> 854 to 480
            "720p" -> 1280 to 720
            "1080p" -> 1920 to 1080
            else -> null
        }
        val folder = File(
            context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir,
            "VideoMasterAI/Compressed"
        )
        if (!folder.exists() && !folder.mkdirs()) {
            scope.launch { snackbar.showSnackbar("Output folder नहीं बन पाया") }
            return
        }
        val output = File(folder, "VMAI_Compressed_${System.currentTimeMillis()}.mp4")
        val effects = if (dimensions == null) Effects(emptyList(), emptyList()) else Effects(
            emptyList(),
            listOf(Presentation.createForWidthAndHeight(
                dimensions.first, dimensions.second, Presentation.LAYOUT_SCALE_TO_FIT
            ))
        )
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(input))
            .setRemoveAudio(!keepAudio)
            .setEffects(effects)
            .build()
        val sequence = EditedMediaItemSequence.Builder(edited).build()
        val active = Transformer.Builder(context).addListener(object : Transformer.Listener {
            override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                running = false
                progress = 100
                outputPath = output.absolutePath
                scope.launch { snackbar.showSnackbar("Compression पूरा हुआ — MP4 सेव हो गई") }
            }

            override fun onError(
                composition: androidx.media3.transformer.Composition,
                exportResult: ExportResult,
                exportException: ExportException
            ) {
                running = false
                output.delete()
                scope.launch {
                    snackbar.showSnackbar("Compression विफल: ${exportException.message ?: "Encoder error"}")
                }
            }
        }).build()
        transformer = active
        running = true
        progress = 0
        outputPath = null
        active.start(androidx.media3.transformer.Composition.Builder(listOf(sequence)).build(), output.absolutePath)
        scope.launch {
            while (running) {
                val holder = ProgressHolder()
                val state = runCatching { active.getProgress(holder) }
                    .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) progress = holder.progress
                delay(400)
            }
        }
    }

    Scaffold(
        containerColor = CompressorBg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Video Compressor", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = { OutlinedButton(onClick = onBack) { Text("← वापस", color = CompressorGold) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CompressorBg)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("वीडियो को कम resolution में दोबारा encode करके MP4 फ़ाइल बनाएँ।", color = Color.White)
            Card(colors = CardDefaults.cardColors(containerColor = CompressorPanel), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOURCE VIDEO", color = CompressorGold, fontWeight = FontWeight.Bold)
                    Text(sourceName, color = Color.White)
                    Text("Duration: $duration", color = Color(0xFFBDB5CA))
                    Button(onClick = { picker.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = CompressorPurple)) {
                        Text(if (source == null) "वीडियो चुनें" else "दूसरा वीडियो चुनें")
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = CompressorPanel), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("COMPRESSION SETTINGS", color = CompressorGold, fontWeight = FontWeight.Bold)
                    Text("Output resolution: $resolution", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("480p", "720p", "1080p").forEach { item ->
                            OutlinedButton(onClick = { resolution = item },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = if (resolution == item) CompressorGold else Color.White
                                )) { Text(item) }
                        }
                    }
                    Text("Quality target: $qualityTarget%", color = Color.White)
                    Slider(value = qualityTarget.toFloat(), onValueChange = { qualityTarget = it.toInt() }, valueRange = 40f..100f)
                    Text("नोट: Media3 device encoder से output bitrate चुनता है। Quality target फिलहाल UI target है; bitrate पर सीधा नियंत्रण नहीं करता।", color = Color(0xFFBDB5CA))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = keepAudio, onCheckedChange = { keepAudio = it })
                        Text("ऑडियो रखें", color = Color.White)
                    }
                }
            }
            Button(onClick = { startCompression() }, enabled = source != null && !running,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CompressorPurple)) {
                Text(if (running) "Compressing…" else "Compress Video", fontWeight = FontWeight.Bold)
            }
            if (running) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(progress = { progress / 100f }, color = CompressorGold)
                    Text("Progress: $progress%", color = Color.White)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { transformer?.cancel(); running = false }) { Text("Cancel") }
                }
            }
            outputPath?.let { path ->
                Card(colors = CardDefaults.cardColors(containerColor = CompressorPanel), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("Compression complete", color = CompressorGold, fontWeight = FontWeight.Bold)
                        Text(path, color = Color.White)
                    }
                }
            }
            Text("आउटपुट: Android app के Movies/VideoMasterAI/Compressed फ़ोल्डर में MP4।", color = Color(0xFFBDB5CA))
        }
    }
}
