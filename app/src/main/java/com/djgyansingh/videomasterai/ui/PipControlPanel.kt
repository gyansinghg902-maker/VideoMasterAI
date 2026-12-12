
package com.djgyansingh.videomasterai.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PipControlPanel(
    pipState: PipLayerState,
    onPickPipClick: () -> Unit,
    onScaleChange: (Float) -> Unit,
    onClearPip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Color(0xFF16161F),
                RoundedCornerShape(
                    topStart = 14.dp,
                    topEnd = 14.dp
                )
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PIP / Overlay Layer",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pipState.pipUri != null) {
                    TextButton(
                        onClick = onClearPip
                    ) {
                        Text(
                            text = "Remove",
                            color = Color(0xFFF87171),
                            fontSize = 12.sp
                        )
                    }
                }

                Button(
                    onClick = onPickPipClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF8B5CF6)
                    ),
                    contentPadding = PaddingValues(
                        horizontal = 12.dp,
                        vertical = 4.dp
                    )
                ) {
                    Text(
                        text = if (pipState.pipUri == null) {
                            "+ Add PIP"
                        } else {
                            "Change PIP"
                        },
                        fontSize = 12.sp
                    )
                }
            }
        }

        if (pipState.pipUri != null) {

            Text(
                text = "Selected: ${pipState.label}",
                color = Color.LightGray,
                fontSize = 12.sp,
                maxLines = 1
            )

            Text(
                text = "PIP Scale (${String.format("%.1f", pipState.scale)}x)",
                color = Color.LightGray,
                fontSize = 12.sp
            )

            Slider(
                value = pipState.scale.coerceIn(0.6f, 1.6f),
                onValueChange = { value ->
                    onScaleChange(value.coerceIn(0.6f, 1.6f))
                },
                valueRange = 0.6f..1.6f
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Small", color = Color.Gray, fontSize = 10.sp)
                Text("Large", color = Color.Gray, fontSize = 10.sp)
            }

        } else {

            Text(
                text = "Select a video or image to place over main video.",
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}

/**
 * Gallery picker helper.
 * इसे EditorScreen में कॉल करें।
 */
@Composable
fun rememberPipGalleryPicker(
    onPipSelected: (android.net.Uri) -> Unit
): () -> Unit {

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            onPipSelected(uri)
        }
    }

    return {
        launcher.launch("*/*")
    }
}
