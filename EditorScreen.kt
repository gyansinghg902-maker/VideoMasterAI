package com.djgyansingh.videomasterai.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class ProjectDraft(
    val id: String,
    val title: String,
    val videoUri: Uri,
    val durationText: String,
    val lastEdited: String
)

@Composable
fun VNHomeScreen(
    drafts: List<ProjectDraft>,
    onOpenEditor: (Uri) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onLogoutClick: () -> Unit
) {
    // गैलरी से वीडियो चुनने का लॉन्चर
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { onOpenEditor(it) }
    }

    Scaffold(
        containerColor = Color(0xFF0D0D12),
        floatingActionButton = {
            // VN जैसा बड़ा '+' New Project बटन
            FloatingActionButton(
                onClick = { videoPickerLauncher.launch("video/*") },
                containerColor = Color(0xFF8B5CF6),
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.size(64.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "New Project", modifier = Modifier.size(32.dp))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            // TOP HEADER (आपकी ब्रांडिंग और स्टेटस के साथ)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Video Master AI", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    Text("by DJ Gyan Singh", color = Color.Gray, fontSize = 12.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        color = Color(0xFF123524),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            "Online",
                            color = Color(0xFF22C55E),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        color = Color(0xFF2A2111),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            "5 Cr",
                            color = Color(0xFFFACC15),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onLogoutClick) {
                        Icon(Icons.Default.Logout, contentDescription = "Logout", tint = Color(0xFF8B5CF6))
                    }
                }
            }

            // BIG NEW PROJECT CARD (VN की तरह)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color(0xFF6D28D9), Color(0xFF4C1D95))
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { videoPickerLauncher.launch("video/*") }
                    .padding(20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = CircleShape,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.VideoCall, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text("New Project", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Import video to open multi-track editor", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // DRAFTS / PROJECTS SECTION
            Text(
                text = "My Projects (${drafts.size})",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))

            if (drafts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No saved drafts yet. Tap + to start editing!", color = Color.Gray, fontSize = 14.sp)
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(drafts) { draft ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF181822), RoundedCornerShape(12.dp))
                                .clickable { onOpenEditor(draft.videoUri) }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Movie, contentDescription = null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(32.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(draft.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Text("${draft.durationText} • ${draft.lastEdited}", color = Color.Gray, fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = { onDeleteDraft(draft.id) }) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete", tint = Color.Gray)
                            }
                        }
                    }
                }
            }
        }
    }
}
