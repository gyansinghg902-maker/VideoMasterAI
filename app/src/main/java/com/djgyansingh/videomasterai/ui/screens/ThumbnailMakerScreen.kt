package com.djgyansingh.videomasterai.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val ThumbBackground = Color(0xFF100B1D)
private val ThumbPanel = Color(0xFF211832)
private val ThumbPurple = Color(0xFF8B5CF6)
private val ThumbGold = Color(0xFFD6B66A)

@Composable
fun ThumbnailMakerScreen(
    onBack: () -> Unit
) {
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var title by remember { mutableStateOf("MY VIDEO TITLE") }
    var subtitle by remember { mutableStateOf("WATCH NOW") }
    var titleSize by remember { mutableFloatStateOf(30f) }
    var selectedStyle by remember { mutableStateOf("Gold") }
    var selectedRatio by remember { mutableStateOf("16:9") }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> imageUri = uri }

    val styles = listOf("Gold", "Purple", "White", "Red")
    val ratios = listOf("16:9", "1:1", "9:16")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ThumbBackground)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Back", color = ThumbGold, fontSize = 16.sp)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Thumbnail Maker",
                color = Color.White,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            "THUMBNAIL PREVIEW",
            color = ThumbGold,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))

        val previewRatio = when (selectedRatio) {
            "1:1" -> 1f
            "9:16" -> 9f / 16f
            else -> 16f / 9f
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (selectedRatio == "9:16") Modifier.height(300.dp)
                    else Modifier.height(if (selectedRatio == "1:1") 290.dp else 190.dp)
                ),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = ThumbPanel),
            border = BorderStroke(1.dp, ThumbGold.copy(alpha = 0.55f))
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (imageUri != null) {
                    AsyncImage(
                        model = imageUri,
                        contentDescription = "Thumbnail background image",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                androidx.compose.ui.graphics.Brush.linearGradient(
                                    listOf(Color(0xFF39245F), Color(0xFF171020))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Add a background image",
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.38f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = title.ifBlank { "YOUR TITLE" },
                            color = when (selectedStyle) {
                                "Purple" -> ThumbPurple
                                "Red" -> Color(0xFFFF5252)
                                "White" -> Color.White
                                else -> ThumbGold
                            },
                            fontSize = titleSize.sp,
                            fontWeight = FontWeight.Black,
                            textAlign = TextAlign.Center,
                            lineHeight = (titleSize * 1.12f).sp
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(Modifier.height(7.dp))
                            Text(
                                subtitle,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        OutlinedButton(
            onClick = { imagePicker.launch("image/*") },
            modifier = Modifier.fillMaxWidth(),
            border = BorderStroke(1.dp, ThumbPurple),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) {
            Text(if (imageUri == null) "Choose Background Image" else "Change Background Image")
        }

        Spacer(Modifier.height(12.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = ThumbPanel),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("TEXT", color = ThumbGold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                ThumbnailTextField(
                    value = title,
                    onValueChange = { title = it },
                    hint = "Enter thumbnail title"
                )
                Spacer(Modifier.height(8.dp))
                ThumbnailTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    hint = "Enter subtitle"
                )
                Spacer(Modifier.height(12.dp))
                Text("Title size: ${titleSize.toInt()} sp", color = Color.White)
                Slider(
                    value = titleSize,
                    onValueChange = { titleSize = it },
                    valueRange = 18f..48f,
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = ThumbGold,
                        activeTrackColor = ThumbPurple
                    )
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Text("TEXT COLOR", color = ThumbGold, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.forEach { style ->
                val chosen = selectedStyle == style
                Surface(
                    onClick = { selectedStyle = style },
                    color = if (chosen) ThumbPurple else ThumbPanel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (chosen) ThumbGold else Color.Transparent)
                ) {
                    Text(
                        style,
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        color = Color.White,
                        fontSize = 12.sp
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        Text("CANVAS RATIO", color = ThumbGold, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ratios.forEach { ratio ->
                val chosen = selectedRatio == ratio
                Surface(
                    onClick = { selectedRatio = ratio },
                    color = if (chosen) ThumbPurple else ThumbPanel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (chosen) ThumbGold else Color.Transparent)
                ) {
                    Text(
                        ratio,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        color = Color.White
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { },
            modifier = Modifier.fillMaxWidth(),
            enabled = false,
            colors = ButtonDefaults.buttonColors(
                containerColor = ThumbPurple,
                disabledContainerColor = ThumbPurple.copy(alpha = 0.45f)
            )
        ) {
            Text("Export Thumbnail — Export integration pending", color = Color.White)
        }
        Text(
            "अभी यह स्क्रीन thumbnail का live design preview देती है। PNG/JPG को Gallery में export करना अभी जोड़ा नहीं गया है।",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )
    }
}

@Composable
private fun ThumbnailTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String
) {
    Surface(
        color = Color(0xFF171020),
        shape = RoundedCornerShape(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 13.dp)
        ) {
            if (value.isEmpty()) {
                Text(hint, color = Color.White.copy(alpha = 0.4f), fontSize = 14.sp)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = Color.White,
                    fontSize = 14.sp
                )
            )
        }
    }
}
