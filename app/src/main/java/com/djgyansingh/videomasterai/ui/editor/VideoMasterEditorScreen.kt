package com.djgyansingh.videomasterai.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.billing.BillingState
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.ui.theme.BorderPurpleSubtle
import com.djgyansingh.videomasterai.ui.theme.BrightVioletSecondary
import com.djgyansingh.videomasterai.ui.theme.DeepPurpleBg
import com.djgyansingh.videomasterai.ui.theme.ElectricMagentaAccent
import com.djgyansingh.videomasterai.ui.theme.NeonPurplePrimary
import com.djgyansingh.videomasterai.ui.theme.PurpleSurface
import com.djgyansingh.videomasterai.ui.theme.PurpleSurfaceElevated
import com.djgyansingh.videomasterai.ui.theme.TextPrimaryWhite
import com.djgyansingh.videomasterai.ui.theme.TextSecondaryLavender

private data class EditorToolItem(
    val id: String,
    val title: String,
    val icon: ImageVector
)

@Composable
fun VideoMasterEditorScreen(
    timelineState: TimelineState,
    billingState: BillingState,
    onOpenAiGenerator: () -> Unit,
    onOpenBillingScreen: () -> Unit,
    onOpenExportScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember { mutableStateOf(false) }
    var playheadRatio by remember { mutableFloatStateOf(0.25f) }
    var selectedToolId by remember { mutableStateOf("keyframe") }
    var selectedTrackId by remember { mutableStateOf(timelineState.tracks.firstOrNull()?.id ?: "v1") }

    val tools = remember {
        listOf(
            EditorToolItem("keyframe", "Keyframes", Icons.Rounded.Tune),
            EditorToolItem("mask_chroma", "Mask & Chroma", Icons.Rounded.MovieFilter),
            EditorToolItem("speed", "Speed Curve", Icons.Rounded.Speed),
            EditorToolItem("text_sticker", "Text & Sticker", Icons.Rounded.TextFields),
            EditorToolItem("beat_audio", "Beat & Audio", Icons.Rounded.GraphicEq),
            EditorToolItem("ai_pro", "AI Studio", Icons.Rounded.AutoAwesome)
        )
    }

    val accessBadgeLabel = when {
        billingState.isOwnerFreeAccess -> "OWNER FREE UNLIMITED"
        billingState.hasActiveSubscription() -> billingState.activePlanTitle ?: "UNLIMITED ACTIVE"
        else -> "${billingState.creditBalance} Credits"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepPurpleBg, PurpleSurface, DeepPurpleBg)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "VideoMaster AI",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimaryWhite
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenBillingScreen() }
                        .padding(vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = ElectricMagentaAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = accessBadgeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricMagentaAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = PurpleSurfaceElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(1.dp, BorderPurpleSubtle, RoundedCornerShape(10.dp))
                        .clickable { onOpenAiGenerator() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "AI",
                            tint = BrightVioletSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "AI Gen",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimaryWhite
                        )
                    }
                }

                Button(
                    onClick = onOpenExportScreen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonPurplePrimary,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Upload,
                        contentDescription = "Export",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Export",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Live Preview Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF07040F))
                .border(1.5.dp, BorderPurpleSubtle, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "LIVE PREVIEW CANVAS",
                    style = MaterialTheme.typography.labelMedium,
                    color = BrightVioletSecondary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tool: ${tools.find { it.id == selectedToolId }?.title ?: "Keyframes"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimaryWhite
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Beats: ${timelineState.beatMarkersMs.size} | Clips: ${timelineState.tracks.sumOf { it.clips.size }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryLavender
                )
            }
        }

        // Play / Seek Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { isPlaying = !isPlaying },
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(NeonPurplePrimary)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = Color.White
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Slider(
                value = playheadRatio,
                onValueChange = { playheadRatio = it },
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = ElectricMagentaAccent,
                    activeTrackColor = NeonPurplePrimary,
                    inactiveTrackColor = PurpleSurfaceElevated
                )
            )
        }

        // Multi-Track Timeline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PurpleSurface)
                .border(1.dp, BorderPurpleSubtle)
                .padding(vertical = 8.dp)
        ) {
            val horizontalScroll = rememberScrollState()
            timelineState.tracks.forEach { track ->
                val isSelected = track.id == selectedTrackId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) PurpleSurfaceElevated else DeepPurpleBg)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) BrightVioletSecondary else BorderPurpleSubtle,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { selectedTrackId = track.id }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = track.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondaryLavender,
                        modifier = Modifier.width(72.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(horizontalScroll),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (track.clips.isEmpty()) {
                            TimelineClipBlock(
                                clipLabel = "+ Empty Track",
                                widthDp = 120,
                                accentColor = BorderPurpleSubtle
                            )
                        } else {
                            track.clips.forEach { clip ->
                                val widthDp = (clip.durationMs / 100L).toInt().coerceIn(72, 220)
                                TimelineClipBlock(
                                    clipLabel = clip.label.ifBlank { "Clip" },
                                    widthDp = widthDp,
                                    accentColor = NeonPurplePrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Pro Tool Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(DeepPurpleBg)
                .padding(vertical = 8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tools, key = { it.id }) { tool ->
                val active = selectedToolId == tool.id
                FilterChip(
                    selected = active,
                    onClick = {
                        selectedToolId = tool.id
                        if (tool.id == "ai_pro") {
                            onOpenAiGenerator()
                        }
                    },
                    label = {
                        Text(
                            text = tool.title,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = tool.icon,
                            contentDescription = tool.title,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = PurpleSurfaceElevated,
                        labelColor = TextSecondaryLavender,
                        iconColor = BrightVioletSecondary,
                        selectedContainerColor = NeonPurplePrimary,
                        selectedLabelColor = Color.White,
                        selectedIconColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun TimelineClipBlock(
    clipLabel: String,
    widthDp: Int,
    accentColor: Color
) {
    Box(
        modifier = Modifier
            .width(widthDp.dp)
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(accentColor.copy(alpha = 0.35f))
            .border(1.dp, accentColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = clipLabel,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimaryWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
