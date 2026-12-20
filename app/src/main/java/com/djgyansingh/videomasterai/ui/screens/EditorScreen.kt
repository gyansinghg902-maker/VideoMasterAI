package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.ui.ColorAdjustState
import com.djgyansingh.videomasterai.ui.components.LivePreviewBox
import com.djgyansingh.videomasterai.ui.theme.AmethystBright
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.viewmodel.EditorUiState
import com.djgyansingh.videomasterai.viewmodel.EditorViewModel

@Composable
fun EditorScreen(
    state: EditorUiState,
    vm: EditorViewModel,
    onBack: () -> Unit = {},
    onExport: () -> Unit = {}
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(false) }
    var previewPositionMs by remember { mutableLongStateOf(0L) }
    var previewDurationMs by remember { mutableLongStateOf(0L) }
    var selectedFilter by remember { mutableStateOf("Vintage") }
    val colorAdjust = remember { ColorAdjustState() }

    val selectedClip = state.clips.firstOrNull { it.id == state.selectedClipId }
    val startMs = selectedClip?.trimStartMs ?: 0L
    val endMs = (selectedClip?.trimEndMs ?: 1L).coerceAtLeast(startMs + 1L)

    LaunchedEffect(context) { vm.attachContextAndLoadPersistedDrafts(context) }
    LaunchedEffect(selectedClip?.id) {
        isPlaying = false
        previewPositionMs = selectedClip?.trimStartMs ?: 0L
        previewDurationMs = selectedClip?.sourceDurationMs ?: 0L
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        uris.forEachIndexed { index, uri ->
            vm.persistUriPermission(context, uri)
            vm.importClip(context, uri, "Video ${index + 1}")
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = StudioObsidian) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // VN-style compact project header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { isPlaying = false; onBack() }) {
                    Text("‹ Back", color = AmethystBright)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("DJ GYAN Mix", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("${state.clips.size} video clips", color = Color(0xFFAAA4B8), fontSize = 10.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = state.canUndo, onClick = vm::undo) { Text("↶", color = Color.White, fontSize = 20.sp) }
                    TextButton(enabled = state.canRedo, onClick = vm::redo) { Text("↷", color = Color.White, fontSize = 20.sp) }
                    Button(
                        onClick = { isPlaying = false; onExport() },
                        enabled = state.clips.isNotEmpty() && !state.exporting,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                    ) { Text("Export", fontSize = 12.sp) }
                }
            }

            // Preview canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF050408)),
                contentAlignment = Alignment.Center
            ) {
                if (selectedClip != null) {
                    LivePreviewBox(
                        videoUri = selectedClip.uri,
                        isPlaying = isPlaying,
                        seekToMs = previewPositionMs,
                        colorAdjust = colorAdjust,
                        overlayText = state.overlays.firstOrNull()?.text.orEmpty(),
                        textPosX = state.overlays.firstOrNull()?.x ?: 0.5f,
                        textPosY = state.overlays.firstOrNull()?.y ?: 0.8f,
                        onPositionChanged = { position -> previewPositionMs = position.coerceIn(startMs, endMs) },
                        onDurationLoaded = { duration -> previewDurationMs = duration },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("▣", color = AmethystBright, fontSize = 42.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("अपना वीडियो चुनें", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("VN-style editing timeline", color = Color(0xFFAAA4B8), fontSize = 11.sp)
                    }
                }
            }

            // Playback / time controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTime(previewPositionMs), color = Color.White, fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        enabled = selectedClip != null,
                        onClick = { isPlaying = false; previewPositionMs = (previewPositionMs - 33L).coerceAtLeast(startMs) }
                    ) { Text("|◀", color = Color.White, fontSize = 13.sp) }
                    FilledIconButton(
                        enabled = selectedClip != null,
                        onClick = { isPlaying = !isPlaying },
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = RoyalPurple)
                    ) { Text(if (isPlaying) "Ⅱ" else "▶", color = Color.White) }
                    IconButton(
                        enabled = selectedClip != null,
                        onClick = { isPlaying = false; previewPositionMs = (previewPositionMs + 33L).coerceAtMost(endMs) }
                    ) { Text("▶|", color = Color.White, fontSize = 13.sp) }
                }
                Text(formatTime(previewDurationMs), color = Color(0xFFAAA4B8), fontSize = 11.sp)
            }
            Slider(
                value = previewPositionMs.coerceIn(startMs, endMs).toFloat(),
                onValueChange = { isPlaying = false; previewPositionMs = it.toLong() },
                valueRange = startMs.toFloat()..endMs.toFloat(),
                enabled = selectedClip != null,
                colors = SliderDefaults.colors(thumbColor = DjGyanGold, activeTrackColor = RoyalPurple)
            )

            // Timeline ruler and multi-track lanes
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("TIMELINE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text("${state.clips.size} clips  •  ${formatTime(state.clips.sumOf { it.timelineDurationMs })}", color = Color(0xFFAAA4B8), fontSize = 10.sp)
                TextButton(onClick = { videoPicker.launch(arrayOf("video/*")) }) {
                    Text("＋ Add", color = AmethystBright, fontSize = 12.sp)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioSurface)
                    .padding(vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                TimelineLane(
                    title = "VIDEO",
                    items = state.clips.map { it.title to it.timelineDurationMs },
                    selectedIndex = state.clips.indexOfFirst { it.id == state.selectedClipId },
                    accent = RoyalPurple,
                    onItemClick = { index -> state.clips.getOrNull(index)?.let { vm.selectClip(it.id); isPlaying = false } }
                )
                TimelineLane(
                    title = "PIP",
                    items = state.pipLayers.map { it.title to 5000L },
                    accent = Color(0xFF168C86)
                )
                TimelineLane(
                    title = "AUDIO",
                    items = state.audioTracks.map { it.title to it.durationMs.coerceAtLeast(2500L) },
                    accent = Color(0xFFB78A22)
                )
                TimelineLane(
                    title = "TEXT",
                    items = state.overlays.map { (it.text.ifBlank { "Text layer" }) to 3000L },
                    accent = Color(0xFFB64F9B)
                )
            }

            // Editing tool shelf
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                EditorTool("Split", "✂", enabled = selectedClip != null) {
                    selectedClip?.let { clip ->
                        val span = (clip.trimEndMs - clip.trimStartMs).coerceAtLeast(1L)
                        vm.splitSelectedAt(((previewPositionMs - clip.trimStartMs).toFloat() / span).coerceIn(0.15f, 0.85f))
                    }
                }
                EditorTool("Trim In", "⌁", enabled = selectedClip != null) {
                    selectedClip?.let { clip ->
                        if (previewPositionMs > clip.trimStartMs + 300L) vm.trimSelectedClip(previewPositionMs, clip.trimEndMs)
                    }
                }
                EditorTool("Trim Out", "⌁", enabled = selectedClip != null) {
                    selectedClip?.let { clip ->
                        if (previewPositionMs < clip.trimEndMs - 300L) vm.trimSelectedClip(clip.trimStartMs, previewPositionMs)
                    }
                }
                EditorTool("Move ◀", "←", enabled = selectedClip != null) {
                    val index = state.clips.indexOfFirst { it.id == state.selectedClipId }
                    if (index > 0) vm.moveClip(index, index - 1)
                }
                EditorTool("Move ▶", "→", enabled = selectedClip != null) {
                    val index = state.clips.indexOfFirst { it.id == state.selectedClipId }
                    if (index >= 0 && index < state.clips.lastIndex) vm.moveClip(index, index + 1)
                }
                EditorTool("Speed", "2×", enabled = selectedClip != null) { vm.setSelectedSpeed(2f) }
                EditorTool("Volume", "◖", enabled = selectedClip != null) { vm.setSelectedClipVolume(0f) }
                EditorTool("Filter", "◐", enabled = selectedClip != null) {
                    selectedFilter = if (selectedFilter == "Vintage") "Black & White" else "Vintage"
                    vm.setSelectedFilter(selectedFilter)
                }
                EditorTool("Duplicate", "▣", enabled = selectedClip != null) { vm.duplicateSelectedClip() }
                EditorTool("Delete", "⌫", enabled = selectedClip != null) { isPlaying = false; vm.cutDeleteSelectedClip() }
            }

            if (state.exporting) {
                LinearProgressIndicator(
                    progress = { state.exportProgress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = AmethystBright
                )
            }
        }
    }
}

@Composable
private fun TimelineLane(
    title: String,
    items: List<Pair<String, Long>>,
    selectedIndex: Int = -1,
    accent: Color,
    onItemClick: ((Int) -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth().height(43.dp).padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.width(48.dp), color = Color(0xFFB8B3C7), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.weight(1f).fillMaxHeight().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (items.isEmpty()) {
                Box(
                    modifier = Modifier.width(92.dp).height(29.dp).clip(RoundedCornerShape(6.dp)).background(StudioElevated),
                    contentAlignment = Alignment.Center
                ) { Text("+ Add", color = Color(0xFF777184), fontSize = 10.sp) }
            } else {
                items.forEachIndexed { index, item ->
                    val width = ((item.second / 110L).toInt()).coerceIn(66, 190)
                    Surface(
                        modifier = Modifier.width(width.dp).height(31.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = accent.copy(alpha = if (index == selectedIndex) 0.85f else 0.42f),
                        onClick = { onItemClick?.invoke(index) }
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 7.dp), contentAlignment = Alignment.CenterStart) {
                            Text(item.first, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorTool(
    title: String,
    icon: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(9.dp),
        color = StudioElevated
    ) {
        Column(
            modifier = Modifier.width(65.dp).height(55.dp).padding(5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(icon, color = if (enabled) AmethystBright else Color.Gray, fontSize = 17.sp)
            Text(title, color = if (enabled) Color.White else Color.Gray, fontSize = 9.sp, maxLines = 1)
        }
    }
}

private fun formatTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val minutes = safeMs / 60000L
    val seconds = (safeMs % 60000L) / 1000L
    val centiseconds = (safeMs % 1000L) / 10L
    return "%02d:%02d.%02d".format(minutes, seconds, centiseconds)
}
