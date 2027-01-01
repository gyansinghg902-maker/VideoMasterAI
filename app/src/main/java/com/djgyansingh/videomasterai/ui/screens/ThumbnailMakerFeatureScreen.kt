@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.djgyansingh.videomasterai.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.djgyansingh.videomasterai.media.ThumbnailMakerEngine
import java.io.File

private val ThumbBg = Color(0xFF100B1D)
private val ThumbCard = Color(0xFF211832)
private val ThumbPurple = Color(0xFF8B5CF6)
private val ThumbGold = Color(0xFFD6B66A)

/** Real thumbnail creation screen. Route VideoMasterRoot to this composable. */
@Composable
fun ThumbnailMakerFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var source by remember { mutableStateOf<Uri?>(null) }
    var preset by remember { mutableStateOf(ThumbnailMakerEngine.Preset.YOUTUBE_16_9) }
    var headline by remember { mutableStateOf("") }
    var framePosition by remember { mutableFloatStateOf(0f) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("वीडियो चुनें और thumbnail तैयार करें।") }
    var output by remember { mutableStateOf<File?>(null) }
    var preview by remember { mutableStateOf<android.graphics.Bitmap?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        source = uri
        output = null
        preview = null
        status = if (uri == null) "वीडियो नहीं चुना गया।" else "वीडियो चुना गया।"
        if (uri != null) runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    Scaffold(
        containerColor = ThumbBg,
        topBar = {
            TopAppBar(
                title = { Text("Thumbnail Maker", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ThumbBg)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = ThumbCard)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOURCE VIDEO", color = ThumbGold, fontWeight = FontWeight.Bold)
                    Text(source?.lastPathSegment ?: "कोई वीडियो नहीं चुना गया", color = Color.White)
                    Button(
                        onClick = { picker.launch(arrayOf("video/*")) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ThumbPurple)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null)
                        Text("  वीडियो चुनें")
                    }
                }
            }

            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = ThumbCard)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("THUMBNAIL FORMAT", color = ThumbGold, fontWeight = FontWeight.Bold)
                    PresetButton("YouTube 16:9 · 1280×720", preset == ThumbnailMakerEngine.Preset.YOUTUBE_16_9, !busy) { preset = ThumbnailMakerEngine.Preset.YOUTUBE_16_9 }
                    PresetButton("Shorts 9:16 · 720×1280", preset == ThumbnailMakerEngine.Preset.SHORTS_9_16, !busy) { preset = ThumbnailMakerEngine.Preset.SHORTS_9_16 }
                    PresetButton("Square 1:1 · 1080×1080", preset == ThumbnailMakerEngine.Preset.SQUARE_1_1, !busy) { preset = ThumbnailMakerEngine.Preset.SQUARE_1_1 }
                    OutlinedTextField(
                        value = headline,
                        onValueChange = { headline = it.take(70) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Thumbnail title (optional)") },
                        enabled = !busy,
                        singleLine = true
                    )
                    Text("Frame position: ${framePosition.toInt()} seconds", color = Color.White)
                    Slider(value = framePosition, onValueChange = { framePosition = it }, valueRange = 0f..300f, enabled = !busy)
                    Text("नोट: स्लाइडर 0–300 सेकंड का frame चुनता है। वीडियो इससे छोटा हुआ तो आखिरी उपलब्ध frame लिया जाएगा।", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                }
            }

            Button(
                onClick = {
                    val uri = source ?: return@Button
                    busy = true
                    status = "Thumbnail बनाया जा रहा है…"
                    ThumbnailMakerEngine.create(
                        context = context,
                        source = uri,
                        preset = preset,
                        positionMs = framePosition.toLong() * 1000L,
                        headline = headline,
                        callback = object : ThumbnailMakerEngine.Callback {
                            override fun onStarted() = Unit
                            override fun onCompleted(file: File) {
                                mainHandler.post {
                                    busy = false
                                    output = file
                                    preview = BitmapFactory.decodeFile(file.absolutePath)
                                    status = "Thumbnail सेव हो गया: ${file.name}"
                                }
                            }
                            override fun onError(message: String) {
                                mainHandler.post { busy = false; status = "त्रुटि: $message" }
                            }
                        }
                    )
                },
                enabled = source != null && !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = ThumbPurple)
            ) { Text("CREATE THUMBNAIL") }

            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = ThumbGold)
                    Text("Thumbnail तैयार हो रहा है…", color = Color.White)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { ThumbnailMakerEngine.cancel(); busy = false; status = "Cancel अनुरोध भेजा गया।" }) { Text("Cancel", color = ThumbGold) }
                }
            }
            Text(status, color = ThumbGold)
            preview?.let { bitmap ->
                Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = ThumbCard)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(bitmap.asImageBitmap(), contentDescription = "Generated thumbnail", modifier = Modifier.fillMaxWidth().height(220.dp))
                        Text(output?.absolutePath.orEmpty(), color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetButton(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = ThumbPurple)) { Text(label) }
    } else {
        TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Text(label, color = Color.White) }
    }
}
