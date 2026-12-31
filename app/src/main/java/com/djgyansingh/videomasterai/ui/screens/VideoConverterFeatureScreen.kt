@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.ui.screens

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
import androidx.compose.foundation.layout.height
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
import kotlinx.coroutines.launch
import java.io.File

private val ConverterBg = Color(0xFF100B1D)
private val ConverterCard = Color(0xFF211832)
private val ConverterPurple = Color(0xFF8B5CF6)
private val ConverterGold = Color(0xFFD6B66A)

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
    var resultPath by remember { mutableStateOf<String?>(null) }
    var transformer by remember { mutableStateOf<Transformer?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            source = uri
            resultPath = null
        }
    }

    DisposableEffect(Unit) {
        onDispose { if (running) runCatching { transformer?.cancel() } }
    }

    fun startConversion() {
        val input = source ?: return
        if (running) return
        val dimensions = when (resolution) {
            "480p" -> 854 to 480
            "720p" -> 1280 to 720
            "1080p" -> 1920 to 1080
            else -> null
        }
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "VideoMasterAI/Converted")
        if (!dir.exists() && !dir.mkdirs()) {
            scope.launch { snackbar.showSnackbar("Output folder नहीं बन पाया") }
            return
        }
        val output = File(dir, "VMAI_Converted_${System.currentTimeMillis()}.mp4")
        val effects = if (dimensions == null) Effects(emptyList(), emptyList()) else Effects(
            emptyList(),
            listOf(Presentation.createForWidthAndHeight(dimensions.first, dimensions.second, Presentation.LAYOUT_SCALE_TO_FIT))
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
                resultPath = output.absolutePath
                scope.launch { snackbar.showSnackbar("MP4 कन्वर्ज़न पूरा हुआ") }
            }

            override fun onError(composition: androidx.media3.transformer.Composition, exportResult: ExportResult, exportException: ExportException) {
                running = false
                output.delete()
                scope.launch { snackbar.showSnackbar("कन्वर्ज़न विफल: ${exportException.message ?: "अज्ञात त्रुटि"}") }
            }
        }).build()
        transformer = active
        running = true
        progress = 0
        resultPath = null
        active.start(androidx.media3.transformer.Composition.Builder(listOf(sequence)).build(), output.absolutePath)
        scope.launch {
            while (running) {
                val holder = ProgressHolder()
                val state = runCatching { active.getProgress(holder) }.getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) progress = holder.progress
                kotlinx.coroutines.delay(400)
            }
        }
    }

    Scaffold(
        containerColor = ConverterBg,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text("Video Converter", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = { OutlinedButton(onClick = onBack) { Text("← वापस", color = ConverterGold) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ConverterBg)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("वीडियो को MP4 में कन्वर्ट करें", color = Color.White, fontWeight = FontWeight.Bold)
            Card(colors = CardDefaults.cardColors(containerColor = ConverterCard), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("इनपुट वीडियो", color = ConverterGold, fontWeight = FontWeight.Bold)
                    Text(source?.lastPathSegment ?: "अभी कोई वीडियो नहीं चुनी गई", color = Color.White)
                    Button(onClick = { picker.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ConverterPurple)) {
                        Text("फोन से वीडियो चुनें")
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = ConverterCard), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("आउटपुट सेटिंग्स", color = ConverterGold, fontWeight = FontWeight.Bold)
                    Text("फॉर्मेट: MP4 (H.264/AAC डिवाइस सपोर्ट के अनुसार)", color = Color.White)
                    Text("रिज़ॉल्यूशन: $resolution", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Original", "480p", "720p", "1080p").forEach { item ->
                            OutlinedButton(onClick = { resolution = item }, colors = ButtonDefaults.outlinedButtonColors(contentColor = if (resolution == item) ConverterGold else Color.White)) { Text(item) }
                        }
                    }
                    Text("वीडियो क्वालिटी लक्ष्य: $quality%", color = Color.White)
                    Slider(value = quality.toFloat(), onValueChange = { quality = it.toInt() }, valueRange = 40f..100f)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Checkbox(checked = keepAudio, onCheckedChange = { keepAudio = it })
                        Text("ऑडियो शामिल करें", color = Color.White)
                    }
                    Text("नोट: Media3 उपलब्ध डिवाइस encoder के अनुसार bitrate चुनता है; quality slider अभी केवल लक्ष्य सेटिंग है।", color = Color(0xFFBDB5CA))
                }
            }
            Button(onClick = { startConversion() }, enabled = source != null && !running, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ConverterPurple)) {
                Text(if (running) "कन्वर्ट हो रहा है…" else "Convert to MP4")
            }
            if (running) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(progress = { progress / 100f }, color = ConverterGold)
                    Text("प्रगति: $progress%", color = Color.White)
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { transformer?.cancel(); running = false }) { Text("रद्द करें") }
                }
            }
            resultPath?.let { path ->
                Card(colors = CardDefaults.cardColors(containerColor = ConverterCard), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("कन्वर्ज़न पूरा", color = ConverterGold, fontWeight = FontWeight.Bold)
                        Text(path, color = Color.White)
                    }
                }
            }
            Text("आउटपुट: Android app के Movies/VideoMasterAI/Converted फ़ोल्डर में MP4 फ़ाइल।", color = Color(0xFFBDB5CA))
        }
    }
}
