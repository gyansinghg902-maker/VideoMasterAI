package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.djgyansingh.videomasterai.engine.ProjectStorageRepository
import com.djgyansingh.videomasterai.media.FeatureMediaProcessor
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FeatureBackground = Color(0xFF100B1D)
private val FeatureCard = Color(0xFF211832)
private val FeaturePurple = Color(0xFF8B5CF6)
private val FeatureGold = Color(0xFFD6B66A)

@Composable
fun VideoCompressorScreen(onBack: () -> Unit) {
    VideoProcessingScreen(
        title = "Video Compressor",
        subtitle = "Compress video to a smaller MP4 file",
        onBack = onBack,
        isConverter = false
    )
}

@Composable
fun VideoConverterScreen(onBack: () -> Unit) {
    VideoProcessingScreen(
        title = "Video Converter",
        subtitle = "Convert selected video to MP4 / H.264",
        onBack = onBack,
        isConverter = true
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoProcessingScreen(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    isConverter: Boolean
) {
    val context = LocalContext.current
    var selectedUri by remember(title) { mutableStateOf<Uri?>(null) }
    var resolution by remember(title) { mutableStateOf(if (isConverter) "1080p" else "720p") }
    var quality by remember(title) { mutableStateOf(if (isConverter) "High" else "Balanced") }
    var keepAudio by remember(title) { mutableStateOf(true) }
    var running by remember(title) { mutableStateOf(false) }
    var progress by remember(title) { mutableFloatStateOf(0f) }
    var status by remember(title) { mutableStateOf("वीडियो चुनें और आउटपुट सेटिंग तय करें।") }
    var outputFile by remember(title) { mutableStateOf<File?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selectedUri = uri
        status = if (uri == null) "कोई वीडियो नहीं चुना गया।" else "वीडियो चुना गया।"
    }

    Scaffold(
        containerColor = FeatureBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(subtitle, color = FeatureGold, style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = FeatureBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = FeatureCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOURCE VIDEO", color = FeatureGold, fontWeight = FontWeight.Bold)
                    Text(selectedUri?.lastPathSegment ?: "कोई वीडियो नहीं चुना गया", color = Color.White)
                    Button(
                        onClick = { picker.launch(arrayOf("video/*")) },
                        enabled = !running,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = FeaturePurple)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Text("  वीडियो चुनें")
                    }
                }
            }

            Card(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = FeatureCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OUTPUT SETTINGS", color = FeatureGold, fontWeight = FontWeight.Bold)
                    Text("Resolution", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("1080p", "720p", "480p").forEach { option ->
                            ChoiceButton(option, resolution == option, !running) { resolution = option }
                        }
                    }
                    Text("Quality / Bitrate", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("High", "Balanced", "Small").forEach { option ->
                            ChoiceButton(option, quality == option, !running) { quality = option }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Keep source audio", color = Color.White)
                        Switch(checked = keepAudio, onCheckedChange = { keepAudio = it }, enabled = !running)
                    }
                    Text(
                        "Output: MP4 · H.264${if (keepAudio) " · AAC audio" else " · No audio"}",
                        color = FeatureGold,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Text(status, color = Color.White)
            if (running) {
                LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                Text("${(progress * 100).toInt()}%", color = FeatureGold)
            }
            Button(
                enabled = selectedUri != null && !running,
                onClick = {
                    val source = selectedUri ?: return@Button
                    val (width, height) = when (resolution) {
                        "1080p" -> 1920 to 1080
                        "480p" -> 854 to 480
                        else -> 1280 to 720
                    }
                    val bitrate = when (quality) {
                        "High" -> 8_000_000
                        "Small" -> 1_500_000
                        else -> 3_500_000
                    }
                    running = true
                    progress = 0.01f
                    outputFile = null
                    status = if (isConverter) "MP4 conversion शुरू हो रहा है…" else "Compression शुरू हो रही है…"
                    FeatureMediaProcessor.transcode(
                        context,
                        source,
                        FeatureMediaProcessor.Config(width, height, bitrate, keepAudio),
                        object : FeatureMediaProcessor.Callback {
                            override fun onProgress(percent: Int) {
                                progress = percent.coerceIn(0, 100) / 100f
                            }

                            override fun onCompleted(file: File) {
                                running = false
                                progress = 1f
                                outputFile = file
                                status = "पूरा हुआ: ${file.name}"
                                Toast.makeText(context, "वीडियो सेव हो गया", Toast.LENGTH_LONG).show()
                            }

                            override fun onError(message: String) {
                                running = false
                                status = "त्रुटि: $message"
                            }
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = FeaturePurple)
            ) {
                Text(if (isConverter) "CONVERT TO MP4" else "COMPRESS VIDEO", fontWeight = FontWeight.Bold)
            }
            if (running) {
                OutlinedButton(
                    onClick = {
                        FeatureMediaProcessor.cancel()
                        running = false
                        status = "प्रक्रिया रद्द की गई।"
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("CANCEL") }
            }
            outputFile?.let { file ->
                Text("Saved: ${file.name}", color = FeatureGold)
                Text(file.absolutePath, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun ChoiceButton(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(
            onClick = onClick,
            enabled = enabled,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) { Text(label) }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)
        ) { Text(label) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MyProjectsFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = remember(context) { ProjectStorageRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    var projects by remember { mutableStateOf(emptyList<com.djgyansingh.videomasterai.model.VideoProject>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    fun refreshProjects() {
        scope.launch {
            loading = true
            error = null
            runCatching { repository.getAllProjects() }
                .onSuccess { projects = it }
                .onFailure { error = it.localizedMessage ?: "Projects load नहीं हुए।" }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refreshProjects() }

    Scaffold(
        containerColor = FeatureBackground,
        topBar = {
            TopAppBar(
                title = { Text("My Projects", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    TextButton(onClick = { refreshProjects() }) { Text("Refresh", color = FeatureGold) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = FeatureBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Saved projects on this device", color = FeatureGold)
            when {
                loading -> LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error != null -> Text(error.orEmpty(), color = Color(0xFFFF8A80))
                projects.isEmpty() -> Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = FeatureCard)
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("अभी कोई project सेव नहीं है", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("नया project बनाकर Save करने पर वह यहाँ दिखाई देगा।", color = Color.LightGray)
                    }
                }
                else -> projects.forEach { project ->
                    Card(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = FeatureCard)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(project.title, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                "Updated: ${SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(project.updatedAtEpochMs))}",
                                color = Color.LightGray,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text("Canvas: ${project.aspectRatioWidth}:${project.aspectRatioHeight}", color = FeatureGold)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    scope.launch {
                                        val deleted = repository.deleteProject(project.id)
                                        if (!deleted) error = "Project delete नहीं हुआ।" else refreshProjects()
                                    }
                                }) { Text("Delete", color = FeatureGold) }
                            }
                        }
                    }
                }
            }
        }
    }
}
