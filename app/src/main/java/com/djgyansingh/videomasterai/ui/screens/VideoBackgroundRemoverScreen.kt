package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.unit.sp

private val StudioPurple = Color(0xFF8B5CF6)
private val StudioBackground = Color(0xFF100B1D)
private val StudioCard = Color(0xFF211832)
private val StudioGold = Color(0xFFE6C36A)

/**
 * Standalone UI for the Video Background Remover feature.
 *
 * Connect [onPickVideo] to an ActivityResultContracts.GetContent/OpenDocument picker,
 * and connect [onExport] to the real segmentation/export pipeline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoBackgroundRemoverScreen(
    selectedVideoName: String? = null,
    isProcessing: Boolean = false,
    progress: Float = 0f,
    onBack: () -> Unit = {},
    onPickVideo: () -> Unit = {},
    onExport: (VideoBackgroundRemoverOptions) -> Unit = {},
    onReset: () -> Unit = {}
) {
    var backgroundMode by remember { mutableStateOf(BackgroundMode.TRANSPARENT) }
    var quality by remember { mutableStateOf(ExportQuality.FULL_HD) }
    var keepOriginalAudio by remember { mutableStateOf(true) }
    var edgeSmoothness by remember { mutableFloatStateOf(0.65f) }
    var feather by remember { mutableFloatStateOf(0.35f) }

    val options = VideoBackgroundRemoverOptions(
        backgroundMode = backgroundMode,
        quality = quality,
        keepOriginalAudio = keepOriginalAudio,
        edgeSmoothness = edgeSmoothness,
        feather = feather
    )

    Scaffold(
        containerColor = StudioBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Background Remover", fontWeight = FontWeight.Bold, color = Color.White)
                        Text("AI Video Cutout Studio", fontSize = 11.sp, color = StudioGold)
                    }
                },
                navigationIcon = {
                    OutlinedButton(
                        onClick = onBack,
                        contentPadding = ButtonDefaults.ContentPadding
                    ) { Text("Back", color = Color.White) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = StudioBackground)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = StudioGold)
                        Text(
                            "  Source Video",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(154.dp)
                            .background(Color(0xFF171222), RoundedCornerShape(16.dp))
                            .border(1.dp, StudioPurple.copy(alpha = 0.55f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selectedVideoName.isNullOrBlank()) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.VideoLibrary,
                                    contentDescription = null,
                                    tint = StudioPurple,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("अपना वीडियो चुनें", color = Color.White, fontWeight = FontWeight.Medium)
                                Text("MP4 / MOV / अन्य समर्थित वीडियो", color = Color.LightGray, fontSize = 11.sp)
                            }
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = StudioGold, modifier = Modifier.size(38.dp))
                                Text(selectedVideoName, color = Color.White, fontWeight = FontWeight.Medium)
                                Text("वीडियो चुना गया", color = Color(0xFF9BE7B0), fontSize = 12.sp)
                            }
                        }
                    }
                    Button(
                        onClick = onPickVideo,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioPurple),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Text("  Select Video")
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeading("Background Output")
                    Text("वीडियो का बैकग्राउंड किस तरह रखना है?", color = Color.LightGray, fontSize = 12.sp)
                    BackgroundMode.entries.forEach { mode ->
                        ChoiceRow(
                            title = mode.title,
                            subtitle = mode.description,
                            selected = backgroundMode == mode,
                            onClick = { backgroundMode = mode }
                        )
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Tune, contentDescription = null, tint = StudioGold)
                        Text("  Cutout Settings", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    }
                    Text("Edge Smoothness  ${(edgeSmoothness * 100).toInt()}%", color = Color.White)
                    Slider(
                        value = edgeSmoothness,
                        onValueChange = { edgeSmoothness = it },
                        valueRange = 0f..1f
                    )
                    Text("Edge Feather  ${(feather * 100).toInt()}%", color = Color.White)
                    Slider(
                        value = feather,
                        onValueChange = { feather = it },
                        valueRange = 0f..1f
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Keep Original Audio", color = Color.White, fontWeight = FontWeight.Medium)
                            Text("Export में source video की आवाज़ रखें", color = Color.LightGray, fontSize = 11.sp)
                        }
                        Switch(checked = keepOriginalAudio, onCheckedChange = { keepOriginalAudio = it })
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = StudioCard)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeading("Export Quality")
                    ExportQuality.entries.forEach { item ->
                        ChoiceRow(
                            title = item.title,
                            subtitle = item.details,
                            selected = quality == item,
                            onClick = { quality = item }
                        )
                    }
                }
            }

            if (isProcessing) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = StudioCard),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                progress = { progress.coerceIn(0f, 1f) },
                                color = StudioGold,
                                trackColor = Color.DarkGray,
                                modifier = Modifier.size(24.dp)
                            )
                            Text("  Processing video… ${(progress.coerceIn(0f, 1f) * 100).toInt()}%", color = Color.White)
                        }
                        Slider(value = progress.coerceIn(0f, 1f), onValueChange = {}, enabled = false)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        backgroundMode = BackgroundMode.TRANSPARENT
                        quality = ExportQuality.FULL_HD
                        keepOriginalAudio = true
                        edgeSmoothness = 0.65f
                        feather = 0.35f
                        onReset()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Text(" Reset")
                }
                Button(
                    onClick = { onExport(options) },
                    enabled = !isProcessing && !selectedVideoName.isNullOrBlank(),
                    modifier = Modifier.weight(1.5f),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioPurple),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Text(if (isProcessing) " Processing" else " Export Video")
                }
            }

            Text(
                "ध्यान दें: यह स्क्रीन UI और user settings देती है। वास्तविक AI background removal तथा MP4 export के लिए callbacks को segmentation/export engine से जोड़ना होगा।",
                color = Color(0xFFB8AEC9),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 18.dp)
            )
        }
    }
}

@Composable
private fun SectionHeading(text: String) {
    Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
}

@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (selected) StudioPurple.copy(alpha = 0.16f) else Color(0xFF171222),
                RoundedCornerShape(13.dp)
            )
            .border(
                1.dp,
                if (selected) StudioPurple else Color(0xFF3A304A),
                RoundedCornerShape(13.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color.LightGray, fontSize = 11.sp)
        }
        if (selected) {
            Surface(shape = CircleShape, color = StudioPurple, modifier = Modifier.size(25.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

enum class BackgroundMode(val title: String, val description: String) {
    TRANSPARENT("Transparent", "Transparent background output (alpha support required)"),
    GREEN_SCREEN("Green Screen", "Replace background with chroma green"),
    BLACK("Solid Black", "Use a plain black background"),
    WHITE("Solid White", "Use a plain white background")
}

enum class ExportQuality(val title: String, val details: String) {
    HD("HD 720p", "1280 × 720"),
    FULL_HD("Full HD 1080p", "1920 × 1080"),
    UHD("4K UHD", "3840 × 2160")
}

data class VideoBackgroundRemoverOptions(
    val backgroundMode: BackgroundMode,
    val quality: ExportQuality,
    val keepOriginalAudio: Boolean,
    val edgeSmoothness: Float,
    val feather: Float
)
