package com.djgyansingh.videomasterai.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private val BackgroundSettingsPurple = Color(0xFF8B5CF6)
private val BackgroundSettingsGold = Color(0xFFD6B66A)
private val BackgroundSettingsBase = Color(0xFF100B1D)
private val BackgroundSettingsPanel = Color(0xFF211832)

/**
 * Settings UI for the video background-removal export flow.
 * The parent owns the settings state and should persist it if required.
 */
@Composable
fun VideoBackgroundRemovalSettingsScreen(
    settings: VideoBackgroundRemovalSettings,
    onSettingsChange: (VideoBackgroundRemovalSettings) -> Unit,
    onBack: () -> Unit,
    onStartExport: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundSettingsBase)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack) { Text("वापस") }
            Spacer(Modifier.weight(1f))
            Text("EXPORT SETTINGS", color = BackgroundSettingsGold, style = MaterialTheme.typography.labelLarge)
        }

        Text(
            text = "Video Background Remover",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = "Export quality, frame sampling और original audio सेट करें।",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodyMedium
        )

        SettingsCard(title = "Resolution") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ResolutionPreset("480p", VideoBackgroundRemovalSettings.SD_480P, settings, onSettingsChange, Modifier.weight(1f))
                ResolutionPreset("720p", VideoBackgroundRemovalSettings.HD_720P, settings, onSettingsChange, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                ResolutionPreset("1080p", VideoBackgroundRemovalSettings.FULL_HD_1080P, settings, onSettingsChange, Modifier.weight(1f))
                ResolutionPreset("4K", VideoBackgroundRemovalSettings.UHD_4K, settings, onSettingsChange, Modifier.weight(1f))
            }
            Text(
                text = "चुना गया: ${settings.outputWidth} × ${settings.outputHeight}",
                color = Color.White,
                style = MaterialTheme.typography.bodyMedium
            )
        }

        SettingsCard(title = "Frame Quality") {
            Text("Frame interval: ${settings.frameIntervalMs} ms", color = Color.White)
            Slider(
                value = settings.frameIntervalMs.toFloat(),
                onValueChange = { value ->
                    onSettingsChange(settings.copy(frameIntervalMs = value.roundToLong().coerceIn(17L, 1000L)))
                },
                valueRange = 17f..1000f
            )
            Text(
                text = "लगभग ${settings.frameRate} FPS · कम interval से अधिक frames और processing time हो सकता है।",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(Modifier.height(8.dp))
            Text("Video bitrate: ${"%.1f".format(settings.bitRateMbps)} Mbps", color = Color.White)
            Slider(
                value = settings.videoBitRate.toFloat(),
                onValueChange = { value ->
                    onSettingsChange(settings.copy(videoBitRate = value.roundToInt().coerceIn(500_000, 50_000_000)))
                },
                valueRange = 500_000f..50_000_000f
            )
        }

        SettingsCard(title = "MP4 Background Color") {
            Text(
                "MP4 export में transparency नहीं रहती; transparent frames चुने गए रंग पर composite होंगे।",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackgroundColorChoice("Black", android.graphics.Color.BLACK, settings, onSettingsChange)
                BackgroundColorChoice("White", android.graphics.Color.WHITE, settings, onSettingsChange)
                BackgroundColorChoice("Green", android.graphics.Color.GREEN, settings, onSettingsChange)
                BackgroundColorChoice("Purple", 0xFF8B5CF6.toInt(), settings, onSettingsChange)
            }
        }

        SettingsCard(title = "Audio") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Original audio रखें", color = Color.White)
                    Text("वीडियो से original audio track जोड़ने का प्रयास होगा।", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = settings.preserveOriginalAudio,
                    onCheckedChange = { enabled ->
                        onSettingsChange(settings.copy(preserveOriginalAudio = enabled))
                    }
                )
            }
        }

        Button(
            onClick = onStartExport,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BackgroundSettingsPurple),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Export शुरू करें", color = Color.White)
        }
        Text(
            "नोट: यह स्क्रीन settings बदलती है। Export चलाने के लिए parent screen को इन्हें export pipeline में pass करना होगा।",
            color = Color.Gray,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = BackgroundSettingsPanel),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, color = BackgroundSettingsGold, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun ResolutionPreset(
    label: String,
    preset: VideoBackgroundRemovalSettings,
    current: VideoBackgroundRemovalSettings,
    onChange: (VideoBackgroundRemovalSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = current.outputWidth == preset.outputWidth && current.outputHeight == preset.outputHeight
    OutlinedButton(
        onClick = {
            onChange(
                preset.copy(
                    frameIntervalMs = current.frameIntervalMs,
                    backgroundColor = current.backgroundColor,
                    preserveOriginalAudio = current.preserveOriginalAudio
                )
            )
        },
        modifier = modifier,
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = if (selected) BackgroundSettingsGold else Color.White
        )
    ) {
        Text(label)
    }
}

@Composable
private fun BackgroundColorChoice(
    label: String,
    argb: Int,
    current: VideoBackgroundRemovalSettings,
    onChange: (VideoBackgroundRemovalSettings) -> Unit
) {
    val selected = current.backgroundColor == argb
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.clickable {
            onChange(current.copy(backgroundColor = argb))
        }
    ) {
        Spacer(
            modifier = Modifier
                .size(30.dp)
                .background(Color(argb), CircleShape)
                .then(
                    if (selected) Modifier.border(2.dp, BackgroundSettingsGold, CircleShape)
                    else Modifier.border(1.dp, Color.Gray, CircleShape)
                )
        )
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall)
    }
}
