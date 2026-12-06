package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.R
import com.djgyansingh.videomasterai.model.AspectRatio
import com.djgyansingh.videomasterai.model.STUDIO_TEMPLATES
import com.djgyansingh.videomasterai.model.StudioTemplate
import com.djgyansingh.videomasterai.ui.theme.*

@Composable
fun HomeScreen(
    selectedRatio: AspectRatio,
    clipCount: Int,
    onSelectRatio: (AspectRatio) -> Unit,
    onImportVideos: (List<Uri>) -> Unit,
    onApplyTemplate: (StudioTemplate) -> Unit,
    onNavigateTab: (Int) -> Unit
) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            onImportVideos(uris)
            onNavigateTab(1)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.dj_gyan_singh_logo),
                            contentDescription = "DJ Gyan Singh Official Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(76.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(StudioObsidian)
                                .border(2.dp, DjGyanGold, RoundedCornerShape(16.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Video Master AI by DJ Gyan Singh", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("480p - 4K · 24/30/60 FPS · VN Pro Multi-Track", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }

                    Text("Canvas Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AspectRatio.entries.forEach { ratio ->
                            val active = selectedRatio == ratio
                            OutlinedButton(
                                onClick = { onSelectRatio(ratio) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (active) RoyalPurple else StudioObsidian,
                                    contentColor = TextPrimary
                                )
                            ) {
                                Text(ratio.label, maxLines = 1)
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { picker.launch("video/*") },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                        ) {
                            Text("Import Video")
                        }
                        OutlinedButton(
                            onClick = { onNavigateTab(1) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Open Editor ($clipCount)")
                        }
                    }
                }
            }
        }

        item {
            Text("Pro Studio Templates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(STUDIO_TEMPLATES) { tpl ->
            Card(colors = CardDefaults.cardColors(containerColor = StudioSurface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tpl.title, fontWeight = FontWeight.SemiBold)
                        Text(tpl.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Button(
                        onClick = {
                            onApplyTemplate(tpl)
                            onNavigateTab(1)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalPurple)
                    ) {
                        Text("Use")
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { onNavigateTab(2) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StudioElevated)) {
                    Text("Launch AI Text-to-Video Studio", color = DjGyanGold)
                }
                Button(onClick = { onNavigateTab(3) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StudioElevated)) {
                    Text("Launch Meme Studio", color = TextPrimary)
                }
                Button(onClick = { onNavigateTab(4) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = StudioElevated)) {
                    Text("Credits & Unlimited Plans (₹20 - ₹999)", color = DjGyanGold)
                }
            }
        }
    }
}
