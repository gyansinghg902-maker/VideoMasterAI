package com.djgyansingh.videomasterai.ui.screens

import android.graphics.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.ui.theme.*
import java.io.File
import java.io.FileOutputStream

@Composable
fun MemeStudioScreen() {
    val context = LocalContext.current
    var topText by remember { mutableStateOf("WHEN THE BASS DROPS AT 2 AM") }
    var bottomText by remember { mutableStateOf("AND YOUR EXPORT HITS 1080P") }
    var emoji by remember { mutableStateOf("🔥") }
    var savedPath by remember { mutableStateOf<String?>(null) }

    val memeBitmap = remember(topText, bottomText, emoji) {
        Bitmap.createBitmap(720, 720, Bitmap.Config.ARGB_8888).apply {
            val canvas = Canvas(this)
            canvas.drawColor(android.graphics.Color.parseColor("#130D22"))
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textSize = 44f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            canvas.drawText(topText, 360f, 110f, paint)
            canvas.drawText(bottomText, 360f, 620f, paint)
            paint.textSize = 84f
            canvas.drawText(emoji, 640f, 650f, paint)
            paint.textSize = 22f
            paint.color = android.graphics.Color.parseColor("#F59E0B")
            paint.textAlign = Paint.Align.LEFT
            canvas.drawText("Video Master AI · DJ Gyan Singh", 28f, 685f, paint)
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Meme Studio", style = MaterialTheme.typography.headlineSmall)
        Image(bitmap = memeBitmap.asImageBitmap(), contentDescription = "Meme Preview", modifier = Modifier.fillMaxWidth().aspectRatio(1f))
        OutlinedTextField(value = topText, onValueChange = { topText = it }, label = { Text("Top Text") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = bottomText, onValueChange = { bottomText = it }, label = { Text("Bottom Text") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("🔥", "😂", "💀", "🎧", "👑").forEach { e ->
                OutlinedButton(onClick = { emoji = e }) { Text(e) }
            }
        }
        Button(
            onClick = {
                val f = File(context.getExternalFilesDir(null) ?: context.filesDir, "meme_dj_gyan_${System.currentTimeMillis()}.png")
                FileOutputStream(f).use { memeBitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                savedPath = f.name
            },
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = DjGyanGold, contentColor = StudioObsidian)
        ) {
            Text("Save Meme PNG")
        }
        savedPath?.let { Text("Saved PNG: $it", color = DjGyanGold) }
    }
}
