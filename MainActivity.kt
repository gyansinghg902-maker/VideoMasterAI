
package com.djgyansingh.videomasterai

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PauseCircleFilled
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.engine.AdvancedExportEngine
import com.djgyansingh.videomasterai.engine.ColorAdjustState
import com.djgyansingh.videomasterai.engine.DraftsStorage
import com.djgyansingh.videomasterai.engine.EditorHistoryManager
import com.djgyansingh.videomasterai.engine.EditorSnapshot
import com.djgyansingh.videomasterai.engine.GalleryExporter
import com.djgyansingh.videomasterai.engine.ProjectDraft
import com.djgyansingh.videomasterai.engine.TimelineClip
import com.djgyansingh.videomasterai.engine.VideoEditorEngine
import com.djgyansingh.videomasterai.ui.ColorAdjustPanel
import com.djgyansingh.videomasterai.ui.LivePreviewBox
import com.djgyansingh.videomasterai.ui.TextOverlayPanel
import com.djgyansingh.videomasterai.ui.VNHomeScreen
import com.djgyansingh.videomasterai.ui.ZoomableTimelineView
import com.djgyansingh.videomasterai.ui.theme.AmethystBright
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary
import com.djgyansingh.videomasterai.ui.theme.VideoMasterTheme
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity(),
    PaymentResultWithDataListener {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val baseEngine = VideoEditorEngine(this)
        val exportEngine = AdvancedExportEngine(this)
        val billingManager = BillingManager()

        setContent {
            VideoMasterTheme {
                val billingState by billingManager.state.collectAsState()

                var drafts by remember {
                    mutableStateOf(DraftsStorage.loadDrafts(this))
                }

                var activeVideoUri by remember {
                    mutableStateOf<Uri?>(null)
                }

                // Timeline & Playback States
                var clips by remember {
                    mutableStateOf<List<TimelineClip>>(emptyList())
                }

                var selectedClipId by remember {
                    mutableStateOf<String?>(null)
                }

                var isPlaying by remember { mutableStateOf(false) }
                var playheadMs by remember { mutableLongStateOf(0L) }
                var seekTargetMs by remember { mutableStateOf<Long?>(null) }

                // Effects, Text & Audio States
                var colorAdjust by remember {
                    mutableStateOf(ColorAdjustState())
                }

                var overlayText by remember { mutableStateOf("") }
                var textPosX by remember { mutableStateOf(0f) }
                var textPosY by remember { mutableStateOf(0f) }
                var musicUri by remember { mutableStateOf<Uri?>(null) }
                var musicName by remember { mutableStateOf<String?>(null) }

                var activeSubPanel by remember {
                    mutableStateOf<String?>(null)
                }

                // Export States
                var isExporting by remember { mutableStateOf(false) }
                var exportProgress by remember { mutableIntStateOf(0) }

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

                val audioPickerLauncher =
                    rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.GetContent()
                    ) { uri: Uri? ->
                        if (uri != null) {
                            musicUri = uri
                            musicName =
                                uri.lastPathSegment ?: "Selected Audio"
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
                        lastEdited = SimpleDateFormat(
                            "dd MMM, HH:mm",
                            Locale.getDefault()
                        ).format(Date())
                    )

                    val updatedDrafts = listOf(newDraft) + drafts
                    drafts = updatedDrafts

                    DraftsStorage.saveDrafts(
                        this@MainActivity,
                        updatedDrafts
                    )
                }

                BackHandler(
                    enabled = activeVideoUri != null && !isExporting
                ) {
                    isPlaying = false
                    activeVideoUri = null
                }

                if (activeVideoUri == null) {

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(StudioObsidian)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        VNHomeScreen(
                            drafts = drafts,
                            onOpenEditor = { uri ->
                                openEditorWithUri(uri)
                            },
                            onDeleteDraft = { id ->
                                val updated = drafts.filterNot {
                                    it.id == id
                                }

                                drafts = updated

                                DraftsStorage.saveDrafts(
                                    this@MainActivity,
                                    updated
                                )
                            },
                            onLogoutClick = {
                                Toast.makeText(
                                    this@MainActivity,
                                    "Logout clicked",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }

                } else {

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(StudioObsidian)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {

                        Column(
                            modifier = Modifier.fillMaxSize()
                        ) {

                            // Top Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = 12.dp,
                                        vertical = 8.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {

                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {

                                    IconButton(
                                        onClick = {
                                            isPlaying = false
                                            activeVideoUri = null
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Back",
                                            tint = TextPrimary
                                        )
                                    }

                                    Column {
                                        Text(
                                            text = "VideoMaster AI",
                                            color = TextPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        )

                                        if (billingState.isOwnerFreeAccess) {
                                            Text(
                                                text = "Owner Free Unlimited",
                                                color = DjGyanGold,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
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
                                                selectedClipId =
                                                    snap.clips.firstOrNull()?.id

                                                syncUndoRedoFlags()
                                            }
                                        },
                                        enabled = canUndo
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Undo,
                                            contentDescription = "Undo",
                                            tint = if (canUndo) {
                                                TextPrimary
                                            } else {
                                                TextSecondary.copy(alpha = 0.4f)
                                            }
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
                                                selectedClipId =
                                                    snap.clips.firstOrNull()?.id

                                                syncUndoRedoFlags()
                                            }
                                        },
                                        enabled = canRedo
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Redo,
                                            contentDescription = "Redo",
                                            tint = if (canRedo) {
                                                TextPrimary
                                            } else {
                                                TextSecondary.copy(alpha = 0.4f)
                                            }
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            if (clips.isEmpty() || isExporting) {
                                                return@Button
                                            }

                                            isPlaying = false
                                            isExporting = true
                                            exportProgress = 0

                                            val tempFile = File(
                                                cacheDir,
                                                "export_${System.currentTimeMillis()}.mp4"
                                            )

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
                                                        exportProgress =
                                                            pct.coerceIn(0, 100)
                                                    }
                                                },
                                                onCompleted = { file ->

                                                    val saved =
                                                        GalleryExporter.saveVideoToGallery(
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
                                                            if (saved) {
                                                                "Saved to Gallery!"
                                                            } else {
                                                                "Exported locally"
                                                            },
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
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = RoyalPurple
                                        ),
                                        contentPadding = PaddingValues(
                                            horizontal = 14.dp,
                                            vertical = 6.dp
                                        ),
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

                                    if (
                                        clips.size == 1 &&
                                        clips.first().endMs == 15_000L &&
                                        totalMs > 0L
                                    ) {
                                        val updated = listOf(
                                            clips.first().copy(
                                                endMs = totalMs
                                            )
                                        )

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
                                    .padding(
                                        horizontal = 16.dp,
                                        vertical = 4.dp
                                    ),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        isPlaying = !isPlaying
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) {
                                            Icons.Default.PauseCircleFilled
                                        } else {
                                            Icons.Default.PlayCircleFilled
                                        },
                                        contentDescription = "Play/Pause",
                                        tint = TextPrimary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            // 2. Zoomable Timeline
                            ZoomableTimelineView(
                                clips = clips,
                                selectedClipId = selectedClipId,
                                currentPlayheadMs = playheadMs,
                                onSelectClip = { id ->
                                    selectedClipId = id
                                },
                                onSeekPlayhead = { target ->
                                    isPlaying = false
                                    playheadMs = target
                                    seekTargetMs = target
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(0.32f)
                            )

                            // 3. Active Sub-Panel
                            when (activeSubPanel) {

                                "color" -> ColorAdjustPanel(
                                    adjustState = colorAdjust,
                                    onChange = { newCol ->
                                        commitChange(newColor = newCol)
                                    },
                                    onReset = {
                                        commitChange(
                                            newColor = ColorAdjustState()
                                        )
                                    }
                                )

                                "text" -> TextOverlayPanel(
                                    currentText = overlayText,
                                    onTextChange = { newTxt ->
                                        commitChange(newText = newTxt)
                                    },
                                    onPickAudioClick = {
                                        audioPickerLauncher.launch("audio/*")
                                    },
                                    selectedAudioName = musicName
                                )

                                "speed" -> {

                                    val targetId =
                                        selectedClipId ?: clips.firstOrNull()?.id

                                    val currentSpeed =
                                        clips.find {
                                            it.id == targetId
                                        }?.speed ?: 1.0f

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(StudioSurface)
                                            .padding(
                                                horizontal = 14.dp,
                                                vertical = 10.dp
                                            ),
                                        horizontalArrangement =
                                            Arrangement.SpaceBetween,
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {

                                        Text(
                                            text = "Speed: ${currentSpeed}x",
                                            color = TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Row(
                                            horizontalArrangement =
                                                Arrangement.spacedBy(8.dp)
                                        ) {

                                            listOf(
                                                0.5f,
                                                1.0f,
                                                1.5f,
                                                2.0f
                                            ).forEach { spd ->

                                                val active =
                                                    currentSpeed == spd

                                                Box(
                                                    modifier = Modifier
                                                        .background(
                                                            if (active) {
                                                                RoyalPurple
                                                            } else {
                                                                StudioElevated
                                                            },
                                                            RoundedCornerShape(8.dp)
                                                        )
                                                        .clickable {
                                                            if (targetId != null) {
                                                                val updated =
                                                                    baseEngine.updateClipSpeed(
                                                                        clips,
                                                                        targetId,
                                                                        spd
                                                                    )

                                                                commitChange(
                                                                    newClips = updated
                                                                )
                                                            }
                                                        }
                                                        .padding(
                                                            horizontal = 10.dp,
                                                            vertical = 6.dp
                                                        )
                                                ) {
                                                    Text(
                                                        "${spd}x",
                                                        color = TextPrimary,
                                                        fontSize = 12.sp
                                                    )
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
                                    .background(StudioSurface)
                                    .horizontalScroll(
                                        rememberScrollState()
                                    )
                                    .padding(
                                        vertical = 10.dp,
                                        horizontal = 10.dp
                                    ),
                                horizontalArrangement =
                                    Arrangement.spacedBy(18.dp)
                            ) {

                                Column(
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {

                                        val splitList =
                                            baseEngine.splitClipAt(
                                                clips,
                                                playheadMs
                                            )

                                        if (splitList.size > clips.size) {

                                            commitChange(
                                                newClips = splitList
                                            )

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
                                    Icon(
                                        Icons.Default.ContentCut,
                                        contentDescription = "Split",
                                        tint = TextPrimary
                                    )

                                    Text(
                                        "Split",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }

                                Column(
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        activeSubPanel =
                                            if (activeSubPanel == "speed") {
                                                null
                                            } else {
                                                "speed"
                                            }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Speed,
                                        contentDescription = "Speed",
                                        tint = if (activeSubPanel == "speed") {
                                            AmethystBright
                                        } else {
                                            TextPrimary
                                        }
                                    )

                                    Text(
                                        "Speed",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }

                                Column(
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        activeSubPanel =
                                            if (activeSubPanel == "color") {
                                                null
                                            } else {
                                                "color"
                                            }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoFixHigh,
                                        contentDescription = "Adjust",
                                        tint = if (activeSubPanel == "color") {
                                            AmethystBright
                                        } else {
                                            TextPrimary
                                        }
                                    )

                                    Text(
                                        "Adjust",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }

                                Column(
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {
                                        activeSubPanel =
                                            if (activeSubPanel == "text") {
                                                null
                                            } else {
                                                "text"
                                            }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.TextFields,
                                        contentDescription = "Text/Music",
                                        tint = if (activeSubPanel == "text") {
                                            AmethystBright
                                        } else {
                                            TextPrimary
                                        }
                                    )

                                    Text(
                                        "Text/BGM",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }

                                Column(
                                    horizontalAlignment =
                                        Alignment.CenterHorizontally,
                                    modifier = Modifier.clickable {

                                        val targetId =
                                            selectedClipId
                                                ?: clips.lastOrNull()?.id

                                        if (
                                            targetId != null &&
                                            clips.size > 1
                                        ) {
                                            val updated =
                                                baseEngine.deleteClip(
                                                    clips,
                                                    targetId
                                                )

                                            selectedClipId =
                                                updated.firstOrNull()?.id

                                            commitChange(
                                                newClips = updated
                                            )

                                        } else {

                                            Toast.makeText(
                                                this@MainActivity,
                                                "At least 1 clip required",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Delete",
                                        tint = Color(0xFFF87171)
                                    )

                                    Text(
                                        "Delete",
                                        color = Color(0xFFF87171),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }

                        // Export Progress Overlay
                        if (isExporting) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.8f),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment =
                                            Alignment.CenterHorizontally
                                    ) {
                                        CircularProgressIndicator(
                                            color = RoyalPurple
                                        )

                                        Spacer(
                                            modifier = Modifier.height(12.dp)
                                        )

                                        Text(
                                            text = "Exporting Video... $exportProgress%",
                                            color = TextPrimary,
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

    // Razorpay Payment Success Callback
    override fun onPaymentSuccess(
        razorpayPaymentID: String?,
        paymentData: PaymentData?
    ) {
        runOnUiThread {
            RazorpayPaymentManager.onPaymentSuccess(paymentData)
        }
    }

    // Razorpay Payment Failure Callback
    override fun onPaymentError(
        code: Int,
        description: String?,
        paymentData: PaymentData?
    ) {
        runOnUiThread {
            RazorpayPaymentManager.onPaymentError(
                code,
                description
            )
        }
    }
}
