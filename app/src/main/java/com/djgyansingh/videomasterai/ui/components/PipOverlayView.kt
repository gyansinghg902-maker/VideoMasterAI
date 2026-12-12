
package com.djgyansingh.videomasterai.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

data class PipLayerState(
    val pipUri: Uri? = null,
    val label: String = "PIP Layer",
    val offsetX: Float = 60f,
    val offsetY: Float = 60f,
    val scale: Float = 1f
)

@Composable
fun PipOverlayBox(
    pipState: PipLayerState,
    onUpdateOffset: (Float, Float) -> Unit,
    onUpdateScale: (Float) -> Unit,
    onRemovePip: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (pipState.pipUri == null) return

    val widthDp = (110f * pipState.scale).coerceIn(70f, 200f).dp
    val heightDp = (75f * pipState.scale).coerceIn(50f, 150f).dp

    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    pipState.offsetX.roundToInt(),
                    pipState.offsetY.roundToInt()
                )
            }
            .size(widthDp, heightDp)
            .background(Color(0xCC1E1E2E), RoundedCornerShape(10.dp))
            .border(
                1.5.dp,
                Color(0xFF8B5CF6),
                RoundedCornerShape(10.dp)
            )
            .pointerInput(pipState.offsetX, pipState.offsetY) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onUpdateOffset(
                        pipState.offsetX + dragAmount.x,
                        pipState.offsetY + dragAmount.y
                    )
                }
            }
            .padding(6.dp)
    ) {
        IconButton(
            onClick = onRemovePip,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(24.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove PIP",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        }

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.PictureInPictureAlt,
                contentDescription = null,
                tint = Color(0xFF8B5CF6),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = pipState.label,
                color = Color.White,
                fontSize = 10.sp,
                maxLines = 1
            )
        }
    }
}
