
package com.djgyansingh.videomasterai.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.engine.ThumbnailExtractor
import com.djgyansingh.videomasterai.model.TimelineClip
import kotlinx.coroutines.flow.collect
import kotlin.math.max

@Composable
fun ZoomableTimelineView(
    clips: List<TimelineClip>,
    selectedClipId: String?,
    currentPlayheadMs: Long,
    onSelectClip: (String) -> Unit,
    onSeekPlayhead: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var thumbnails by remember {
        mutableStateOf<List<Bitmap>>(emptyList())
    }

    val scrollState = rememberScrollState()

    val firstUri = clips.firstOrNull()?.uri

    LaunchedEffect(firstUri) {
        thumbnails = if (firstUri != null) {
            ThumbnailExtractor.extractFrames(
                context,
                firstUri,
                count = 10
            )
        } else {
            emptyList()
        }
    }

    val dpPerMs = (60f * zoomScale) / 1000f

    val pxPerMs = with(density) {
        dpPerMs.dp.toPx()
    }

    val totalDurationMs = remember(clips) {
        clips.sumOf {
            it.durationMs.coerceAtLeast(0L)
        }.coerceAtLeast(1000L)
    }

    // Playback के साथ timeline scroll
    LaunchedEffect(currentPlayheadMs, pxPerMs) {
        val targetPx = (currentPlayheadMs * pxPerMs)
            .toInt()
            .coerceAtLeast(0)

        if (!scrollState.isScrollInProgress) {
            scrollState.scrollTo(
                targetPx.coerceIn(0, scrollState.maxValue)
            )
        }
    }

    // Manual scrolling से playhead update
    LaunchedEffect(scrollState, pxPerMs, totalDurationMs) {
        snapshotFlow {
            scrollState.value to scrollState.isScrollInProgress
        }.collect { (scrollPx, isScrolling) ->
            if (isScrolling && pxPerMs > 0f) {
                val positionMs = (scrollPx / pxPerMs)
                    .toLong()
                    .coerceIn(0L, totalDurationMs)

                onSeekPlayhead(positionMs)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFF14141C))
            .padding(vertical = 6.dp)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {

            Text(
                text = "Playhead: ${
                    String.format("%.1f", currentPlayheadMs / 1000f)
                }s / ${
                    String.format("%.1f", totalDurationMs / 1000f)
                }s",
                color = Color.LightGray,
                fontSize = 11.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {

                IconButton(
                    onClick = {
                        zoomScale =
                            (zoomScale - 0.25f).coerceAtLeast(0.6f)
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Default.ZoomOut,
                        contentDescription = "Zoom Out",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    "${String.format("%.1f", zoomScale)}x",
                    color = Color(0xFF8B5CF6),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )

                IconButton(
                    onClick = {
                        zoomScale =
                            (zoomScale + 0.25f).coerceAtMost(2.5f)
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        Icons.Default.ZoomIn,
                        contentDescription = "Zoom In",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
        ) {

            val centerSpace = maxWidth / 2

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {

                // Video track
                Row(
                    modifier = Modifier.height(50.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Spacer(modifier = Modifier.width(centerSpace))

                    if (clips.isEmpty()) {

                        Box(
                            modifier = Modifier
                                .width(200.dp)
                                .fillMaxHeight()
                                .background(
                                    Color(0xFF232330),
                                    RoundedCornerShape(6.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No video clip",
                                color = Color.Gray,
                                fontSize = 11.sp
                            )
                        }

                    } else {

                        clips.forEach { clip ->

                            val clipWidthDp = max(
                                48f,
                                clip.durationMs * dpPerMs
                            ).dp

                            val isSelected =
                                clip.id == selectedClipId

                            val isFirstClip =
                                clip.id == clips.firstOrNull()?.id

                            Row(
                                modifier = Modifier
                                    .width(clipWidthDp)
                                    .fillMaxHeight()
                                    .background(
                                        Color(0xFF2A1D4E),
                                        RoundedCornerShape(6.dp)
                                    )
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            Color(0xFF8B5CF6)
                                        } else {
                                            Color.White.copy(alpha = 0.3f)
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .clickable {
                                        onSelectClip(clip.id)
                                    }
                                    .padding(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {

                                if (isFirstClip && thumbnails.isNotEmpty()) {

                                    val imageWidth =
                                        clipWidthDp / thumbnails.size

                                    thumbnails.forEach { bitmap ->
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "Video thumbnail",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .width(imageWidth)
                                                .fillMaxHeight()
                                        )
                                    }

                                } else {

                                    Text(
                                        text = "${clip.speed}x • ${
                                            String.format(
                                                "%.1f",
                                                clip.durationMs / 1000f
                                            )
                                        }s",
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        modifier = Modifier.padding(
                                            horizontal = 6.dp
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(centerSpace))
                }

                // Audio track
                Row(
                    modifier = Modifier.height(30.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Spacer(modifier = Modifier.width(centerSpace))

                    Box(
                        modifier = Modifier
                            .width(
                                max(
                                    120f,
                                    totalDurationMs * dpPerMs
                                ).dp
                            )
                            .fillMaxHeight()
                            .background(
                                Color(0xFF16382C),
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            "Audio Track (BGM / Original)",
                            color = Color(0xFF4ADE80),
                            fontSize = 11.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(centerSpace))
                }
            }

            // Center playhead
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(Color.White)
            )
        }
    }
}
