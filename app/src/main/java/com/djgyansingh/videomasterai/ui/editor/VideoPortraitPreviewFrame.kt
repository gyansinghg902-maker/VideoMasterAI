
package com.djgyansingh.videomasterai.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * DJ GYAN Mix - Portrait Video Preview
 *
 * Fixed 9:16 aspect ratio.
 * Fits inside available editor space.
 */
@Composable
fun VideoPortraitPreviewFrame(
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {

        val frameWidth = minOf(
            maxWidth,
            maxHeight * (9f / 16f)
        )

        val frameHeight = frameWidth * (16f / 9f)

        Box(
            modifier = Modifier
                .width(frameWidth)
                .height(frameHeight)
                .clip(
                    RoundedCornerShape(14.dp)
                )
                .background(
                    Color(0xFF050408)
                ),
            contentAlignment = Alignment.Center
        ) {

            content(
                Modifier.fillMaxSize()
            )
        }
    }
}
