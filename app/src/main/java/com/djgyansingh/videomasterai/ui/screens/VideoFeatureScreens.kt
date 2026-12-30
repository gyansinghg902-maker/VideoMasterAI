package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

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
    FeatureWorkspace(
        title = "Video Compressor",
        subtitle = "Output size and quality controls",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*"),
        settingLabels = listOf("Resolution", "Codec", "Quality"),
        choices = listOf(listOf("Original", "1080p", "720p", "480p"), listOf("H.264", "H.265"), listOf("High", "Balanced", "Small file")),
        sliderLabel = "Target bitrate",
        switchLabel = "Preserve audio quality",
        actionLabel = "CONFIGURE COMPRESSION"
    )
}

@Composable
fun VideoConverterScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Video Converter",
        subtitle = "Container, codec and output format",
        onBack = onBack,
        pickerMimeTypes = arrayOf("video/*"),
        settingLabels = listOf("Output format", "Video codec", "Resolution"),
        choices = listOf(listOf("MP4", "MOV", "MKV", "WEBM"), listOf("H.264", "H.265"), listOf("Original", "1080p", "720p")),
        sliderLabel = "Output quality",
        switchLabel = "Keep source frame rate",
        actionLabel = "CONFIGURE CONVERSION"
    )
}

@Composable
fun VideoHistoryFeatureScreen(onBack: () -> Unit) {
    FeatureWorkspace(
        title = "Video History",
        subtitle = "Recent exports and processing records",
        onBack = onBack,
        pickerMimeTypes = emptyArray(),
        settingLabels = listOf("Show records", "Sort order"),
        choices = listOf(listOf("All", "Completed", "Failed"), listOf("Newest first", "Oldest first")),
        sliderLabel = "Items per page",
        switchLabel = "Show completed exports only",
        actionLabel = "REFRESH HISTORY",
        pickerEnabled = false
    )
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
