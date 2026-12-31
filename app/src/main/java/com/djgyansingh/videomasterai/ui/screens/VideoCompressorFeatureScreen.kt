package com.djgyansingh.videomasterai.ui.screens

import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

private val CompressorBackground = Color(0xFF100B1D)
private val CompressorCard = Color(0xFF211832)
private val CompressorPurple = Color(0xFF8B5CF6)
private val CompressorGold = Color(0xFFD6B66A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoCompressorFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedVideo by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("कोई वीडियो चुना नहीं गया") }
    var durationText by remember { mutableStateOf("--:--") }
    var quality by remember { mutableFloatStateOf(70f) }
    var resolution by remember { mutableStateOf("720p") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedVideo = uri
            fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Selected video"
            durationText = try {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(context, uri)
                val millis = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                retriever.release()
                val totalSeconds = millis / 1000
                String.format(
                    Locale.getDefault(),
                    "%02d:%02d",
                    totalSeconds / 60,
                    totalSeconds % 60
                )
            } catch (_: Exception) {
                "--:--"
            }
        }
    }

    Scaffold(
        containerColor = CompressorBackground,
        topBar = {
            TopAppBar(
                title = { Text("Video Compressor", color = Color.White, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    Text(
                        "‹",
                        color = CompressorGold,
                        style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .background(CompressorCard, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp)
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CompressorBackground)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        // Back action is provided as a separate visible control below.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "वीडियो का साइज़ कम करने के लिए फ़ाइल चुनें और आउटपुट सेटिंग तय करें।",
                color = Color(0xFFCDC5D9)
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = CompressorCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOURCE VIDEO", color = CompressorGold, fontWeight = FontWeight.Bold)
                    Text(fileName, color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Duration: $durationText", color = Color(0xFFBDB4CA))
                    OutlinedButton(
                        onClick = { picker.launch(arrayOf("video/*")) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CompressorGold)
                    ) {
                        Text(if (selectedVideo == null) "वीडियो चुनें" else "दूसरा वीडियो चुनें")
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = CompressorCard),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("OUTPUT RESOLUTION", color = CompressorGold, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("480p", "720p", "1080p").forEach { option ->
                            val active = resolution == option
                            OutlinedButton(
                                onClick = { resolution = option },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = if (active) Color.White else Color(0xFFBDB4CA),
                                    containerColor = if (active) CompressorPurple else Color.Transparent
                                ),
                                modifier = Modifier.weight(1f)
                            ) { Text(option) }
                        }
                    }

                    Text("QUALITY: ${quality.toInt()}%", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = quality,
                        onValueChange = { quality = it },
                        valueRange = 20f..100f,
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = CompressorGold,
                            activeTrackColor = CompressorPurple,
                            inactiveTrackColor = Color(0xFF51465F)
                        )
                    )
                    Text(
                        "कम quality से फ़ाइल छोटी हो सकती है; वास्तविक output size source वीडियो पर निर्भर करेगा।",
                        color = Color(0xFFBDB4CA),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF302238)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "ध्यान दें: इस स्क्रीन में फ़ाइल चयन और compression settings तैयार हैं। वास्तविक वीडियो encoding/export engine अभी connect नहीं है; इसलिए यहाँ कोई compressed फ़ाइल बनाई नहीं जाएगी।",
                    color = Color(0xFFFFDDA0),
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (selectedVideo == null) "पहले वीडियो चुनें।"
                            else "Compression engine integration बाकी है; अभी export उपलब्ध नहीं है।"
                        )
                    }
                },
                enabled = selectedVideo != null,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CompressorPurple,
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF40364C)
                )
            ) {
                Text("Compress Video", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CompressorGold)
            ) {
                Text("वापस जाएँ")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
