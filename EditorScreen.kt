package com.djgyansingh.videomasterai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class EditorTool(val name: String, val icon: ImageVector)

@Composable
fun VNStyleEditorScreen(
    onImportClick: () -> Unit,
    onExportClick: (String, Int) -> Unit,
    onSplitClip: () -> Unit,
    onDeleteClip: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(false) }
    var selectedAspectRatio by remember { mutableStateOf("9:16") }
    var selectedTool by remember { mutableStateOf("Split") }
    var showExportSheet by remember { mutableStateOf(false) }

    val tools = listOf(
        EditorTool("Split", Icons.Default.ContentCut),
        EditorTool("Speed", Icons.Default.Speed),
        EditorTool("Filter", Icons.Default.AutoFixHigh),
        EditorTool("Trim", Icons.Default.Crop),
        EditorTool("Keyframe", Icons.Default.Diamond),
        EditorTool("Volume", Icons.Default.VolumeUp),
        EditorTool("Rotate", Icons.Default.RotateRight),
        EditorTool("Delete", Icons.Default.Delete)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D0D12))
    ) {
        // 1. TOP ACTION BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Video Master AI",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )

            // Aspect Ratio Selector
            Row(
                modifier = Modifier
                    .background(Color(0xFF1E1E28), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("9:16", "16:9", "1:1").forEach { ratio ->
                    Text(
                        text = ratio,
                        color = if (selectedAspectRatio == ratio) Color(0xFF8B5CF6) else Color.Gray,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { selectedAspectRatio = ratio }
                    )
                }
            }

            Button(
                onClick = { showExportSheet = true },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Export", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 2. VIDEO PREVIEW AREA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
                .padding(horizontal = 16.dp)
                .background(Color.Black, RoundedCornerShape(12.dp))
                .border(1.dp, Color(0xFF262632), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            // यहाँ आपका ExoPlayer / PlayerView रेंडर होगा
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onImportClick) {
                    Icon(Icons.Default.AddCircle, contentDescription = "Import", tint = Color(0xFF8B5CF6), modifier = Modifier.size(48.dp))
                }
                Text("Tap + to Import Video ($selectedAspectRatio)", color = Color.LightGray, fontSize = 13.sp)
            }
        }

        // 3. PLAYBACK CONTROLS BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("00:00.00 / 00:00.00", color = Color.Gray, fontSize = 12.sp)

            IconButton(onClick = { isPlaying = !isPlaying }) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.PauseCircleFilled else Icons.Default.PlayCircleFilled,
                    contentDescription = "Play/Pause",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = { /* Undo */ }) {
                    Icon(Icons.Default.Undo, contentDescription = "Undo", tint = Color.White)
                }
                IconButton(onClick = { /* Redo */ }) {
                    Icon(Icons.Default.Redo, contentDescription = "Redo", tint = Color.White)
                }
            }
        }

        // 4. MULTI-TRACK TIMELINE AREA (VN STYLE)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.35f)
                .background(Color(0xFF14141C))
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 150.dp), // ताकि क्लिप सेंटर प्लेहेड तक स्क्रॉल हो सके
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Track 1: Text / Subtitle Track
                TimelineTrackRow(label = "+ Tap to add Text", color = Color(0xFF3B2F63), widthDp = 260)

                // Track 2: PIP / Sticker Overlay Track
                TimelineTrackRow(label = "+ Tap to add PIP / Overlay", color = Color(0xFF23395D), widthDp = 260)

                // Track 3: Main Video Track
                TimelineTrackRow(label = "Main Video Clip (1080p)", color = Color(0xFF6D28D9), widthDp = 340, isMain = true)

                // Track 4: Music / Audio Track
                TimelineTrackRow(label = "+ Tap to add Music / Beat", color = Color(0xFF1E4D3B), widthDp = 300)
            }

            // CENTER PLAYHEAD LINE (VN की तरह बीच में स्थिर लाल/सफ़ेद लाइन)
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White)
            )
        }

        // 5. BOTTOM VN-STYLE TOOL DOCK
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1A24))
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            tools.forEach { tool ->
                val isSelected = selectedTool == tool.name
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .clickable {
                            selectedTool = tool.name
                            if (tool.name == "Split") onSplitClip()
                            if (tool.name == "Delete") onDeleteClip()
                        }
                        .padding(horizontal = 6.dp)
                ) {
                    Icon(
                        imageVector = tool.icon,
                        contentDescription = tool.name,
                        tint = if (isSelected) Color(0xFF8B5CF6) else Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = tool.name,
                        color = if (isSelected) Color(0xFF8B5CF6) else Color.LightGray,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    // Export Bottom Sheet (720p/1080p और FPS के लिए)
    if (showExportSheet) {
        AlertDialog(
            onDismissRequest = { showExportSheet = false },
            containerColor = Color(0xFF1E1E28),
            title = { Text("Export Settings", color = Color.White) },
            text = {
                Text("1080p Full HD • 60 FPS में एक्सपोर्ट शुरू करें?", color = Color.LightGray)
            },
            confirmButton = {
                Button(onClick = {
                    showExportSheet = false
                    onExportClick("1080p", 60)
                }) {
                    Text("Start Export")
                }
            }
        )
    }
}

@Composable
fun TimelineTrackRow(label: String, color: Color, widthDp: Int, isMain: Boolean = false) {
    Box(
        modifier = Modifier
            .width(widthDp.dp)
            .height(if (isMain) 48.dp else 34.dp)
            .background(color, RoundedCornerShape(6.dp))
            .border(
                width = if (isMain) 1.5.dp else 0.5.dp,
                color = if (isMain) Color.White else Color.Gray.copy(alpha = 0.4f),
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text = label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
