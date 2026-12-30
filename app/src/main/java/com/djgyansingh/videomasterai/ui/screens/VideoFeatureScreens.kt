package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.LinearProgressIndicator
import com.djgyansingh.videomasterai.media.FeatureMediaProcessor
import com.djgyansingh.videomasterai.history.VideoHistoryStore
import java.io.File
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FeatureBackground = Color(0xFF100B1D)
private val FeatureCard = Color(0xFF211832)
private val FeaturePurple = Color(0xFF8B5CF6)
private val FeatureGold = Color(0xFFD6B66A)

/**
 * Each feature below is a separate Compose screen with its own settings state.
 * Connect its primary action to the corresponding media engine before claiming
 * that the operation (render, remove, convert, etc.) is implemented.
 */

@Composable
fun VideoEditorFeatureScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Video Editor",
        subtitle = "Timeline editing workspace",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*"),
        settingLabels = listOf("Canvas ratio", "Preview quality", "Snap clips to beat"),
        choices = listOf(listOf("16:9", "9:16", "1:1", "4:5"), listOf("Draft", "High")),
        sliderLabel = "Timeline zoom",
        switchLabel = "Snap clips to beat",
        actionLabel = "OPEN EDITING TIMELINE"
    )
}

@Composable
fun VideoBackgroundRemoverScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Video Background Remover",
        subtitle = "Subject isolation settings",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*"),
        settingLabels = listOf("Removal quality", "Edge refinement"),
        choices = listOf(listOf("Standard", "High", "Ultra"), listOf("Soft", "Balanced", "Sharp")),
        sliderLabel = "Edge feather",
        switchLabel = "Keep original audio",
        actionLabel = "START BACKGROUND REMOVAL"
    )
}

@Composable
fun EffectsFiltersScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Effects & Filters",
        subtitle = "Visual look and effect controls",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*", "image/*"),
        settingLabels = listOf("Effect category", "Filter preset"),
        choices = listOf(listOf("Cinematic", "Color", "Blur", "Glow", "Vintage"), listOf("Natural", "Warm", "Cool", "B&W")),
        sliderLabel = "Effect intensity",
        switchLabel = "Apply to full clip",
        actionLabel = "APPLY VISUAL EFFECT"
    )
}

@Composable
fun TransitionsStudioScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Transitions Studio",
        subtitle = "Clip-to-clip transition controls",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*"),
        settingLabels = listOf("Transition", "Direction"),
        choices = listOf(listOf("Fade", "Dissolve", "Zoom", "Slide", "Wipe"), listOf("Left", "Right", "Up", "Down")),
        sliderLabel = "Transition duration",
        switchLabel = "Use smooth easing",
        actionLabel = "SET TRANSITION"
    )
}

@Composable
fun TextSubtitleEditorScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Text & Subtitle Editor",
        subtitle = "Titles, captions and subtitle styling",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*"),
        settingLabels = listOf("Text style", "Text position"),
        choices = listOf(listOf("Bold", "Minimal", "Neon", "Karaoke"), listOf("Top", "Center", "Bottom")),
        sliderLabel = "Text size",
        switchLabel = "Add text shadow",
        actionLabel = "ADD TEXT LAYER"
    )
}

@Composable
fun ThumbnailMakerScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Thumbnail Maker",
        subtitle = "Video cover and thumbnail composition",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*", "image/*"),
        settingLabels = listOf("Thumbnail size", "Layout preset"),
        choices = listOf(listOf("1280 × 720", "1080 × 1920", "1080 × 1080"), listOf("Bold", "Clean", "Creator")),
        sliderLabel = "Title scale",
        switchLabel = "Add safe-area guides",
        actionLabel = "PREPARE THUMBNAIL"
    )
}

@Composable
fun VideoCompressorScreen(onBack: () -> Unit) {
    VideoProcessingScreen("Video Compressor", "Compress video to a smaller MP4 file", onBack, false)
}

@Composable
fun VideoConverterScreen(onBack: () -> Unit) {
    VideoProcessingScreen("Video Converter", "Convert a selected video to MP4 / H.264", onBack, true)
}

@Composable
private fun VideoProcessingScreen(title: String, subtitle: String, onBack: () -> Unit, isConverter: Boolean) {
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
        status = if (uri == null) "कोई वीडियो नहीं चुना गया।" else "वीडियो चुना गया। अब प्रक्रिया शुरू करें।"
    }

    Scaffold(containerColor = FeatureBackground, topBar = {
        TopAppBar(
            title = { Column { Text(title, color = Color.White, fontWeight = FontWeight.Bold); Text(subtitle, color = FeatureGold, style = MaterialTheme.typography.labelSmall) } },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White) } },
            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(containerColor = FeatureBackground)
        )
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = FeatureCard)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOURCE VIDEO", color = FeatureGold, fontWeight = FontWeight.Bold)
                    Text(selectedUri?.lastPathSegment ?: "कोई वीडियो चुना नहीं गया", color = Color.White)
                    Button(onClick = { picker.launch(arrayOf("video/*")) }, enabled = !running, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = FeaturePurple)) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null); Text("  वीडियो चुनें")
                    }
                }
            }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = FeatureCard)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OUTPUT SETTINGS", color = FeatureGold, fontWeight = FontWeight.Bold)
                    Text("Resolution", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("1080p", "720p", "480p").forEach { option -> FilterChoice(option, resolution == option, !running) { resolution = option } } }
                    Text("Quality", color = Color.White)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("High", "Balanced", "Small").forEach { option -> FilterChoice(option, quality == option, !running) { quality = option } } }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Keep source audio", color = Color.White); Switch(checked = keepAudio, onCheckedChange = { keepAudio = it }, enabled = !running)
                    }
                    Text("Output: MP4 · H.264${if (keepAudio) " · AAC audio" else " · No audio"}", color = FeatureGold, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(status, color = Color.White)
            if (running) { LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth()); Text("${(progress * 100).toInt()}%", color = FeatureGold) }
            Button(enabled = selectedUri != null && !running, onClick = {
                val source = selectedUri ?: return@Button
                val (w, h) = when (resolution) { "1080p" -> 1920 to 1080; "480p" -> 854 to 480; else -> 1280 to 720 }
                val bitrate = when (quality) { "High" -> 8_000_000; "Small" -> 1_500_000; else -> 3_500_000 }
                running = true; progress = 0.01f; outputFile = null
                status = if (isConverter) "MP4 conversion शुरू हो रहा है…" else "Compression शुरू हो रही है…"
                FeatureMediaProcessor.transcode(context, source, FeatureMediaProcessor.Config(w, h, bitrate, keepAudio), object : FeatureMediaProcessor.Callback {
                    override fun onProgress(percent: Int) { progress = percent.coerceIn(0, 100) / 100f }
                    override fun onCompleted(file: File) { running = false; progress = 1f; outputFile = file; status = "पूरा हुआ: ${file.name}"; Toast.makeText(context, "वीडियो सेव हो गया", Toast.LENGTH_LONG).show() }
                    override fun onError(message: String) { running = false; status = "त्रुटि: $message" }
                })
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = FeaturePurple)) {
                Text(if (isConverter) "CONVERT TO MP4" else "COMPRESS VIDEO", fontWeight = FontWeight.Bold)
            }
            if (running) OutlinedButton(onClick = { FeatureMediaProcessor.cancel(); running = false; status = "प्रक्रिया रद्द की गई।" }, modifier = Modifier.fillMaxWidth()) { Text("CANCEL") }
            outputFile?.let { file ->
                Text("Saved: ${file.name}", color = FeatureGold)
                Text("App storage: Movies/VideoMasterAI", color = Color.White, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun FilterChoice(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (selected) Button(onClick = onClick, enabled = enabled, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text(label) }
    else OutlinedButton(onClick = onClick, enabled = enabled, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) { Text(label) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoHistoryFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val records = remember { mutableStateListOf<VideoHistoryStore.Record>() }
    var filter by remember { mutableStateOf("All") }
    var showClearDialog by remember { mutableStateOf(false) }

    fun refresh() {
        records.clear()
        records.addAll(VideoHistoryStore.getRecords(context))
    }

    LaunchedEffect(Unit) { refresh() }
    val visibleRecords = records.filter {
        filter == "All" || it.status.name.equals(filter, ignoreCase = true)
    }

    Scaffold(
        containerColor = FeatureBackground,
        topBar = {
            TopAppBar(
                title = { Text("Video History", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                actions = {
                    TextButton(onClick = { refresh() }) { Text("Refresh", color = FeatureGold) }
                    TextButton(onClick = { if (records.isNotEmpty()) showClearDialog = true }) {
                        Text("Clear", color = FeatureGold)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Saved locally on this device", color = Color.LightGray)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Completed", "Failed").forEach { option ->
                    FilterChoice(option, filter == option, true) { filter = option }
                }
            }
            Text("${visibleRecords.size} record(s)", color = FeatureGold, fontWeight = FontWeight.SemiBold)
            if (visibleRecords.isEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = FeatureCard), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No history yet", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Completed or failed media operations will appear here when connected to the history store.", color = Color.LightGray)
                    }
                }
            } else {
                visibleRecords.forEach { record ->
                    Card(colors = CardDefaults.cardColors(containerColor = FeatureCard), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(record.title, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(record.status.name, color = if (record.status == VideoHistoryStore.Status.COMPLETED) FeatureGold else Color(0xFFFF8A80))
                            }
                            Text(record.operation, color = Color.LightGray)
                            Text(SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(record.createdAt)), color = Color.Gray, style = MaterialTheme.typography.bodySmall)
                            if (record.outputPath.isNotBlank()) Text(record.outputPath, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                            if (record.message.isNotBlank()) Text(record.message, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = {
                                    VideoHistoryStore.deleteRecord(context, record.id)
                                    refresh()
                                }) { Text("Delete", color = FeatureGold) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear video history?") },
            text = { Text("This removes saved history records. It does not delete exported video files.") },
            confirmButton = {
                TextButton(onClick = {
                    VideoHistoryStore.clear(context)
                    refresh()
                    showClearDialog = false
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { showClearDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun MyProjectsFeatureScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "My Projects",
        subtitle = "Project library and draft preferences",
        onBack = onBack,
        pickerMimeTypes = emptyArray(),
        settingLabels = listOf("Project filter", "Sort projects"),
        choices = listOf(listOf("All projects", "Drafts", "Exported"), listOf("Recently edited", "Name A–Z")),
        sliderLabel = "Preview thumbnail size",
        switchLabel = "Show autosaved drafts",
        actionLabel = "REFRESH PROJECTS",
        pickerEnabled = false
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeatureWorkspace(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    pickerMimeTypes: Array<String>,
    settingLabels: List<String>,
    choices: List<List<String>>,
    sliderLabel: String,
    switchLabel: String,
    actionLabel: String,
    pickerEnabled: Boolean = true
) {
    var selectedUri by remember(title) { mutableStateOf<Uri?>(null) }
    var sliderValue by remember(title) { mutableFloatStateOf(0.5f) }
    var switchValue by remember(title) { mutableStateOf(true) }
    var actionMessage by remember(title) { mutableStateOf("Choose a source file or adjust this feature's settings.") }
    val selectedChoices = remember(title, choices) {
        choices.map { it.firstOrNull().orEmpty() }.toMutableList()
    }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        selectedUri = uri
        actionMessage = if (uri != null) "Source selected. Connect this screen's action to its media engine to process it." else "No file selected."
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
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = FeatureBackground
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
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = FeatureCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOURCE", color = FeatureGold, fontWeight = FontWeight.Bold)
                    Text(
                        selectedUri?.lastPathSegment ?: if (pickerEnabled) "No media selected" else "This section does not require a source file",
                        color = Color.White
                    )
                    if (pickerEnabled) {
                        Button(
                            onClick = { picker.launch(pickerMimeTypes) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = FeaturePurple)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Text("  CHOOSE MEDIA")
                        }
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = FeatureCard)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("FEATURE SETTINGS", color = FeatureGold, fontWeight = FontWeight.Bold)
                    choices.forEachIndexed { index, options ->
                        var expanded by remember(title, index) { mutableStateOf(false) }
                        var current by remember(title, index) { mutableStateOf(options.firstOrNull().orEmpty()) }
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(settingLabels.getOrElse(index) { "Option ${index + 1}" }, color = Color.White)
                            ExposedDropdownMenuBox(
                                expanded = expanded,
                                onExpandedChange = { expanded = !expanded }
                            ) {
                                OutlinedTextField(
                                    value = current,
                                    onValueChange = {},
                                    readOnly = true,
                                    modifier = Modifier.fillMaxWidth().menuAnchor(),
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                                )
                                ExposedDropdownMenu(
                                    expanded = expanded,
                                    onDismissRequest = { expanded = false }
                                ) {
                                    options.forEach { option ->
                                        DropdownMenuItem(
                                            text = { Text(option) },
                                            onClick = { current = option; expanded = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(sliderLabel, color = Color.White)
                    Slider(value = sliderValue, onValueChange = { sliderValue = it })
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(switchLabel, color = Color.White, modifier = Modifier.weight(1f))
                        Switch(checked = switchValue, onCheckedChange = { switchValue = it })
                    }
                }
            }

            OutlinedTextField(
                value = actionMessage,
                onValueChange = {},
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Status") }
            )
            Button(
                onClick = {
                    actionMessage = if (pickerEnabled && selectedUri == null) {
                        "Select a media file first."
                    } else {
                        "$actionLabel: settings are ready. Media-engine integration is still required for processing."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = FeaturePurple)
            ) {
                Text(actionLabel, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
