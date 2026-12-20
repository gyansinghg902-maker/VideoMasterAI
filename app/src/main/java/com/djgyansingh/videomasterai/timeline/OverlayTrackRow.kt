
package com.djgyansingh.videomasterai.timeline

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.model.TimelineClip as ModelTimelineClip
import com.djgyansingh.videomasterai.settings.EditorSettings

@Composable
fun OverlayTrackRow(
    clips: List<ModelTimelineClip>,
    playheadMs: Long,
    editorSettings: EditorSettings,
    onDeleteClip: (String) -> Unit,
    onClipSnapped: (clipId: String, snappedStartMs: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (!editorSettings.showOverlayTrack) return

    val trackHeight = TimelineEngine
        .overlayTrackHeightDp(editorSettings.overlayTrackHeight)
        .dp

    // Model clips ko TimelineEngine ke local clip type mein convert karo.
    val engineClips = clips.map { clip ->
        TimelineClip(
            id = clip.id,
            startMs = clip.startMs.coerceAtLeast(0L),
            durationMs = clip.durationMs.coerceAtLeast(100L)
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Overlay Track (${editorSettings.overlayTrackHeight.name})",
            style = MaterialTheme.typography.labelMedium
        )

        Text(
            text = "Ripple: ${if (editorSettings.autoRipple) "ON" else "OFF"} • " +
                "Snap: ${if (editorSettings.objectSnapping) "ON" else "OFF"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant,
                    RoundedCornerShape(8.dp)
                )
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (clips.isEmpty()) {
                Text(
                    text = "No overlay clips",
                    modifier = Modifier.padding(8.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                clips.forEachIndexed { index, clip ->

                    val engineClip = engineClips[index]

                    val otherEngineClips = engineClips.filterNot {
                        it.id == engineClip.id
                    }

                    val snappedStart = TimelineEngine.snapTimeMs(
                        candidateTimeMs = engineClip.startMs,
                        otherClips = otherEngineClips,
                        playheadMs = playheadMs,
                        editorSettings = editorSettings
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(
                                horizontal = 6.dp,
                                vertical = 2.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = clip.title,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1
                        )

                        Text(
                            text = "${clip.durationMs} ms",
                            style = MaterialTheme.typography.labelSmall
                        )

                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(
                                onClick = {
                                    if (snappedStart != clip.startMs) {
                                        onClipSnapped(
                                            clip.id,
                                            snappedStart
                                        )
                                    }
                                },
                                contentPadding = PaddingValues(
                                    horizontal = 4.dp
                                )
                            ) {
                                Text("Snap")
                            }

                            TextButton(
                                onClick = {
                                    onDeleteClip(clip.id)
                                },
                                contentPadding = PaddingValues(
                                    horizontal = 4.dp
                                )
                            ) {
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }
}
