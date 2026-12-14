package com.djgyansingh.videomasterai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

data class TextLayerItem(
    val id: String,
    val text: String,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val fontSizeSp: Float = 20f,
    val textColor: Color = Color.White
)

@Composable
fun DraggableTextLayerItem(
    item: TextLayerItem,
    isSelected: Boolean,
    onSelect: (String) -> Unit,
    onDragDelta: (String, Float, Float) -> Unit
) {
    if (item.text.isBlank()) return

    Box(
        modifier = Modifier
            .offset { IntOffset(item.offsetX.roundToInt(), item.offsetY.roundToInt()) }
            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
            .border(
                width = if (isSelected) 1.5.dp else 0.dp,
                color = if (isSelected) Color(0xFF8B5CF6) else Color.Transparent,
                shape = RoundedCornerShape(6.dp)
            )
            .pointerInput(item.id) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onSelect(item.id)
                    onDragDelta(item.id, dragAmount.x, dragAmount.y)
                }
            }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = item.text,
            color = item.textColor,
            fontSize = item.fontSizeSp.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
