package com.djgyansingh.videomasterai

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.engine.*
import com.djgyansingh.videomasterai.ui.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val baseEngine = VideoEditorEngine(this)
        val exportEngine = AdvancedExportEngine(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF8B5CF6))) {
                var drafts by remember { mutableStateOf(DraftsStorage.loadDrafts(this)) }
                var activeVideoUri by remember { mutableStateOf<Uri?>(null) }

                // Timeline & Playback States
                var clips by remember { mutableStateOf<List<TimelineClip>>(emptyList()) }
                var selectedClipId by remember { mutableStateOf<String?>(null) }
                var isPlaying by remember { mutableStateOf(false) }
                var playheadMs by remember { mutableStateOf(0L) }
                var seekTargetMs by remember { mutableStateOf<Long?>(null) }

                // Effects, Text & Audio States
                var colorAdjust by remember { mutableStateOf(ColorAdjustState()) }
                var overlayText by remember { mutableStateOf("") }
                var textPosX by remember { mutableStateOf(0f) }
                var textPosY by remember { mutableStateOf(0f) }
                var musicUri by remember { mutableStateOf<Uri?>(null) }
                var musicName by remember { mutableStateOf<String?>(null) }
                var activeSubPanel by remember { mutableStateOf<String?>(null) } // "color", "text", "speed"

                // Export States
                var isExporting by remember { mutableStateOf(false) }
                var exportProgress by remember { mutableStateOf(0) }

                // History Manager for Undo / Redo
                val historyManager = remember {
                    EditorHistoryManager(
                        EditorSnapshot(
                            clips = emptyList(),
                            colorAdjust = ColorAdjustState(),
                            overlayText = "",
                            textPosX = 0f,
                            textPosY = 0f
                        )
                    )
                }
                var canUndo by remember { mutableStateOf(false) }
                var canRedo by remember { mutableStateOf(false) }

                fun syncUndoRedoFlags() {
                    canUndo = historyManager.canUndo
                    canRedo = historyManager.canRedo
                }

                fun commitChange(
                    newClips: List<TimelineClip> = clips,
                    newColor: ColorAdjustState = colorAdjust,
                    newText: String = overlayText,
                    newX: Float = textPosX,
                    newY: Float = textPosY
                ) {
                    clips = newClips
                    colorAdjust = newColor
                    overlayText = newText
                    textPosX = newX
                    textPosY = newY
                    historyManager.recordState(
                        EditorSnapshot(
                            clips = newClips,
                            colorAdjust = newColor,
                            overlayText = newText,
                            textPosX = newX,
                            textPosY = newY
                        )
                    )
                    syncUndoRedoFlags()
                }

                val audioPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri: Uri? ->
                    if (uri != null) {
                        musicUri = uri
                        musicName = uri.lastPathSegment ?: "Selected Audio"
                    }
                }

                fun openEditorWithUri(uri: Uri) {
                    isPlaying = false
                    playheadMs = 0L
                    seekTargetMs = 0L
                    activeSubPanel = null
                    musicUri = null
                    musicName = null

                    val initialClip = TimelineClip(
                        uri = uri,
                        startMs = 0L,
                        endMs = 15_000L,
                        speed = 1.0f
                    )
                    val initialList = listOf(initialClip)
                    clips = initialList
                    selectedClipId = initialClip.id
                    colorAdjust = ColorAdjustState()
                    overlayText = ""
                    textPosX = 0f
                    textPosY = 0f

                    historyManager.reset(
                        EditorSnapshot(
                            clips = initialList,
                            colorAdjust = ColorAdjustState(),
                            overlayText = "",
                            textPosX = 0f,
                            textPosY = 0f
                        )
                    )
                    syncUndoRedoFlags()

                    activeVideoUri = uri

                    val newDraft = ProjectDraft(
                        id = UUID.randomUUID().toString(),
                        title = "Project ${drafts.size + 1}",
                        videoUri = uri,
                        durationText = "00:15",
                        lastEdited = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())
                    )
                    val updatedDrafts = listOf(newDraft) + drafts
                    drafts = updatedDrafts
                    DraftsStorage.saveDrafts(this@MainActivity, updatedDrafts)
                }

                BackHandler(enabled = activeVideoUri != null && !isExporting) {
                    isPlaying = false
                    activeVideoUri = null
                }

                if (activeVideoUri == null) {
                    VNHomeScreen(
                        drafts = drafts,
                        onOpenEditor = { uri -> openEditorWithUri(uri) },
                        onDeleteDraft = { id ->
                            val updated = drafts.filterNot { it.id == id }
                            drafts = updated
                            DraftsStorage.saveDrafts(this@MainActivity, updated)
                        },
                        onLogoutClick = {
                            Toast.makeText(this@MainActivity, "Logout clicked", Toast.LENGTH_SHORT).show()
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0D0D12))
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Top Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        isPlaying = false
                                        activeVideoUri = null
                                    }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back",
                                            tint = Color.White
                                        )
                                    }
                                    Text(
                                        text = "VN Editor",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            historyManager.undo()?.let { snap ->
                                                clips = snap.clips
                                                colorAdjust = snap.colorAdjust
                                                overlayText = snap.overlayText
                                                textPosX = snap.textPosX
                                                textPosY = snap.textPosY
                                                selectedClipId = snap.clips.firstOrNull()?.id
                                                syncUndoRedoFlags()
                                            }
                                        },
                                        enabled = canUndo
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Undo,
                                            contentDescription = "Undo",
                                            tint = if (canUndo) Color.White else Color.DarkGray
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            historyManager.redo()?.let { snap ->
                                                clips = snap.clips
                                                colorAdjust = snap.colorAdjust
                                                overlayText = snap.overlayText
                                                textPosX = snap.textPosX
                                                textPosY = snap.textPosY
                                                selectedClipId = snap.clips.firstOrNull()?.id
                                                syncUndoRedoFlags()
                                            }
                                        },
                                        enabled = canRedo
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Redo,
                                            contentDescription = "Redo",
                                            tint = if (canRedo) Color.White else Color.DarkGray
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            if (clips.isEmpty() || isExporting) return@Button
                                            isPlaying = false
                                            isExporting = true
                                            exportProgress = 0
                                            val tempFile = File(cacheDir, "export_${System.currentTimeMillis()}.mp4")
                                            exportEngine.exportWithEffectsAndMusic(
                                                clips = clips,
                                                colorAdjust = colorAdjust,
                                                overlayText = overlayText,
                                                textPosX = textPosX,
                                                textPosY = textPosY,
                                                musicUri = musicUri,
                                                outputFile = tempFile,
                                                onProgress = { pct ->
                                                    runOnUiThread {
                                                        exportProgress = pct.coerceIn(0, 100)
                                                    }
                                                },
                                                onCompleted = { file ->
                                                    val saved = GalleryExporter.saveVideoToGallery(
                                                        this@MainActivity,
                                                        file,
                                                        "VideoMasterAI_${System.currentTimeMillis()}"
                                                    )
                                                    if (file.exists()) {
                                                        file.delete()
                                                    }
                                                    runOnUiThread {
                                                        isExporting = false
                                                        Toast.makeText(
                                                            this@MainActivity,
                                                            if (saved) "Saved to Gallery!" else "Exported locally",
                                                            Toast.LENGTH_SHORT
                                                        ).show()
                                                    }
                                                },
                                                onError = { msg ->
                                                    if (tempFile.exists()) {
                                                        tempFile.delete()
                                                    }
                                                    runOnUiThread {
                                                        isExporting = false
                                                        Toast.makeText(
                                                            this@MainActivity,
                                                            "Export Error: $msg",
                                                            Toast.LENGTH_LONG
                                                        ).show()
                                                    }
                                                }
                                            )
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "Export",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }

                            // 1. Live Preview + Play/Pause
                            LivePreviewBox(
                                videoUri = activeVideoUri,
                                isPlaying = isPlaying,
                                seekToMs = seekTargetMs,
                                colorAdjust = colorAdjust,
                                overlayText = overlayText,
                                textPosX = textPosX,
                                textPosY = textPosY,
                                onPositionChanged = { pos ->
                                    playheadMs = pos
                                    seekTargetMs = null
                                },
                                onDurationLoaded = { totalMs ->
                                    if (clips.size == 1 && clips.first().endMs == 15_000L && totalMs > 0L) {
                                        val updated = listOf(clips.first().copy(endMs = totalMs))
                                        clips = updated
                                        historyManager.reset(
                                            EditorSnapshot(
                                                clips = updated,
                                                colorAdjust = colorAdjust,
                                                overlayText = overlayText,
                                                textPosX = textPosX,
                                                textPosY = textPosY
                                            )
                                        )
                                        syncUndoRedoFlags()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.38f)
                                    .padding(horizontal = 12.dp)
                            )

                            // Play / Pause Strip
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { isPlaying = !isPlaying }) {
                                    Icon(
                                        imageVector = if (isPlaying) {
                                            Icons.Default.PauseCircleFilled
                                        } else {
                                            Icons.Default.PlayCircleFilled
                                        },
                                        contentDescription = "Play/Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            // 2. Zoomable Timeline with Thumbnails & Playhead Sync
                            ZoomableTimelineView(
                                clips = clips,
                                selectedClipId = selectedClipId,
                                currentPlayheadMs = playheadMs,
                                onSelectClip = { id -> selectedClipId = id },
                                onSeekPlayhead = { target ->
                                    isPlaying = false
                                    playheadMs = target
                                    seekTargetMs = target
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.32f)
                            )

                            // 3. Active Sub-Panel (Color / Text & Music / Speed)
                            when (activeSubPanel) {
                                "color" -> ColorAdjustPanel(
                                    adjustState = colorAdjust,
                                    onChange = { newCol -> commitChange(newColor = newCol) },
                                    onReset = { commitChange(newColor = ColorAdjustState()) }
                                )

                                "text" -> TextOverlayPanel(
                                    currentText = overlayText,
                                    onTextChange = { newTxt -> commitChange(newText = newTxt) },
                                    onPickAudioClick = { audioPickerLauncher.launch("audio/*") },
                                    selectedAudioName = musicName
                                )

                                "speed" -> {
                                    val targetId = selectedClipId ?: clips.firstOrNull()?.id
                                    val currentSpeed = clips.find { it.id == targetId }?.speed ?: 1.0f
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Color(0xFF16161F))
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Speed: ${currentSpeed}x",
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                                                val active = currentSpeed == spd
                                                Box(
                                                    modifier = Modifier
                                                        .background(
                                                            if (active) Color(0xFF8B5CF6) else Color(0xFF232330),
                                                            RoundedCornerShape(8.dp)
                                                        )
                                                        .clickable {
                                                            if (targetId != null) {
                                                                val updated = baseEngine.updateClipSpeed(clips, targetId, spd)
                                                                commitChange(newClips = updated)
                                                            }
                                                        }
                                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                                ) {
                                                    Text("${spd}x", color = Color.White, fontSize = 12.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Bottom Tool Dock
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color(0xFF1A1A24))
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(18.dp)
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        val splitList = baseEngine.splitClipAt(clips, playheadMs)
                                        if (splitList.size > clips.size) {
                                            commitChange(newClips = splitList)
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Split into ${splitList.size} clips",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "Move playhead inside clip to split",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ContentCut, contentDescription = "Split", tint = Color.White)
                                    Text("Split", color = Color.LightGray, fontSize = 11.sp)
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        activeSubPanel = if (activeSubPanel == "speed") null else "speed"
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Speed,
                                        contentDescription = "Speed",
                                        tint = if (activeSubPanel == "speed") Color(0xFF8B5CF6) else Color.White
                                    )
                                    Text("Speed", color = Color.LightGray, fontSize = 11.sp)
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        activeSubPanel = if (activeSubPanel == "color") null else "color"
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoFixHigh,
                                        contentDescription = "Adjust",
                                        tint = if (activeSubPanel == "color") Color(0xFF8B5CF6) else Color.White
                                    )
                                    Text("Adjust", color = Color.LightGray, fontSize = 11.sp)
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        activeSubPanel = if (activeSubPanel == "text") null else "text"
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.TextFields,
                                        contentDescription = "Text/Music",
                                        tint = if (activeSubPanel == "text") Color(0xFF8B5CF6) else Color.White
                                    )
                                    Text("Text/BGM", color = Color.LightGray, fontSize = 11.sp)
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        val targetId = selectedClipId ?: clips.lastOrNull()?.id
                                        if (targetId != null && clips.size > 1) {
                                            val updated = baseEngine.deleteClip(clips, targetId)
                                            selectedClipId = updated.firstOrNull()?.id
                                            commitChange(newClips = updated)
                                        } else {
                                            Toast.makeText(
                                                this@MainActivity,
                                                "At least 1 clip required",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFF87171))
                                    Text("Delete", color = Color(0xFFF87171), fontSize = 11.sp)
                                }
                            }
                        }

                        // Export Progress Overlay
                        if (isExporting) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.8f),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = Color(0xFF8B5CF6))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Exporting Video... $exportProgress%",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
