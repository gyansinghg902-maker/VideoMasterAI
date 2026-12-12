package com.djgyansingh.videomasterai

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.djgyansingh.videomasterai.engine.DraftsStorage
import com.djgyansingh.videomasterai.engine.GalleryExporter
import com.djgyansingh.videomasterai.engine.TimelineClip
import com.djgyansingh.videomasterai.engine.VideoEditorEngine
import com.djgyansingh.videomasterai.ui.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val editorEngine = VideoEditorEngine(this)

        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF8B5CF6))) {
                var drafts by remember { mutableStateOf(DraftsStorage.loadDrafts(this)) }
                var activeVideoUri by remember { mutableStateOf<Uri?>(null) }
                var clips by remember { mutableStateOf<List<TimelineClip>>(emptyList()) }
                var colorAdjust by remember { mutableStateOf(ColorAdjustState()) }
                var overlayText by remember { mutableStateOf("") }
                var isExporting by remember { mutableStateOf(false) }

                fun openEditorWithUri(uri: Uri) {
                    activeVideoUri = uri
                    clips = listOf(
                        TimelineClip(
                            uri = uri,
                            startMs = 0L,
                            endMs = 15_000L, // वीडियो लोड होने पर असली duration से अपडेट करें
                            speed = 1.0f
                        )
                    )
                    val newDraft = ProjectDraft(
                        id = UUID.randomUUID().toString(),
                        title = "Project ${drafts.size + 1}",
                        videoUri = uri,
                        durationText = "00:15",
                        lastEdited = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date())
                    )
                    val updated = listOf(newDraft) + drafts
                    drafts = updated
                    DraftsStorage.saveDrafts(this@MainActivity, updated)
                }

                BackHandler(enabled = activeVideoUri != null && !isExporting) {
                    activeVideoUri = null
                }

                if (activeVideoUri == null) {
                    // बाहर वाला VN Home Screen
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
                    // अंदर वाला VN Editor Screen
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            LivePreviewBox(
                                videoUri = activeVideoUri,
                                isPlaying = false,
                                seekToMs = null,
                                colorAdjust = colorAdjust,
                                overlayText = overlayText,
                                onPositionChanged = { /* Playhead sync */ },
                                onDurationLoaded = { totalMs ->
                                    if (clips.size == 1 && clips.first().endMs == 15_000L && totalMs > 0) {
                                        clips = listOf(clips.first().copy(endMs = totalMs))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.42f)
                            )

                            VNStyleEditorScreen(
                                onImportClick = { activeVideoUri = null },
                                onExportClick = { _, _ ->
                                    if (clips.isEmpty()) return@VNStyleEditorScreen
                                    isExporting = true
                                    val tempFile = File(cacheDir, "export_${System.currentTimeMillis()}.mp4")
                                    editorEngine.exportProject(
                                        clips = clips,
                                        outputFile = tempFile,
                                        onCompleted = { file ->
                                            val saved = GalleryExporter.saveVideoToGallery(
                                                this@MainActivity,
                                                file,
                                                "VideoMasterAI_${System.currentTimeMillis()}"
                                            )
                                            file.delete()
                                            isExporting = false
                                            Toast.makeText(
                                                this@MainActivity,
                                                if (saved) "Saved to Gallery!" else "Exported locally",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onError = { msg ->
                                            isExporting = false
                                            Toast.makeText(this@MainActivity, "Error: $msg", Toast.LENGTH_LONG).show()
                                        }
                                    )
                                },
                                onSplitClip = {
                                    clips = editorEngine.splitClipAt(clips, playheadMs = 2_000L)
                                    Toast.makeText(this@MainActivity, "Clips count: ${clips.size}", Toast.LENGTH_SHORT).show()
                                },
                                onDeleteClip = {
                                    clips.firstOrNull()?.let { first ->
                                        clips = editorEngine.deleteClip(clips, first.id)
                                    }
                                }
                            )
                        }

                        if (isExporting) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.75f),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                                    Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = Color(0xFF8B5CF6))
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text("Exporting Video...", color = Color.White)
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
