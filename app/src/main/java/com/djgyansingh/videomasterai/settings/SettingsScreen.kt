package com.djgyansingh.videomasterai.settings

import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

private val SettingsBackground = Color(0xFF100B1D)
private val SettingsPanel = Color(0xFF211832)
private val SettingsGold = Color(0xFFD6B66A)

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    vm: SettingsViewModel = viewModel()
) {
    val settings by vm.settingsState.collectAsState()
    val error by vm.errorMessage.collectAsState()
    val saving by vm.isSaving.collectAsState()
    var confirmReset by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().background(SettingsBackground)
            .verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBackClick) { Text("‹ Back", color = SettingsGold) }
            Text("Settings", style = MaterialTheme.typography.headlineSmall, color = Color.White)
            Spacer(Modifier.weight(1f))
            if (saving) Text("Saving…", color = SettingsGold)
        }

        SettingsSection("EDITOR") {
            SettingSwitch("Auto Ripple Editing", "Automatically close timeline gaps when clips are moved or removed.", settings.editor.autoRipple, vm::toggleAutoRipple)
            SettingSwitch("Sub-track Extension", "Extend linked sub-track edits with the parent clip.", settings.editor.subTrackExtension, vm::toggleSubTrackExtension)
            SettingSwitch("Track Linkage", "Keep linked timeline tracks together.", settings.editor.trackLinkage, vm::toggleTrackLinkage)
            SettingSwitch("Object Snapping", "Snap clips and overlays to timeline edges and markers.", settings.editor.objectSnapping, vm::toggleObjectSnapping)
            SettingSwitch("Show Audio Track", null, settings.editor.showAudioTrack, vm::toggleAudioTrack)
            SettingSwitch("Show Text Track", null, settings.editor.showTextTrack, vm::toggleTextTrack)
            SettingSwitch("Show Overlay Track", null, settings.editor.showOverlayTrack, vm::toggleOverlayTrack)
            Text("Preview FPS: ${settings.editor.previewFps}", color = Color.White)
            Slider(value = settings.editor.previewFps.toFloat(), onValueChange = { vm.updatePreviewFps(it.toInt()) }, valueRange = 15f..60f, steps = 8)
            Text("Overlay track height: ${settings.editor.overlayTrackHeight}", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverlayTrackHeight.values().forEach { height ->
                    OutlinedButton(onClick = { vm.updateOverlayTrackHeight(height) }) { Text(height.name) }
                }
            }
        }

        SettingsSection("VIDEO EXPORT") {
            Text("Resolution: ${settings.export.resolutionWidth} × ${settings.export.resolutionHeight}", color = Color.White)
            listOf(480 to 854, 720 to 1280, 1080 to 1920, 1440 to 2560, 2160 to 3840).forEach { (w, h) ->
                OutlinedButton(onClick = { vm.updateResolution(w, h) }, modifier = Modifier.fillMaxWidth()) {
                    Text("${w} × ${h} ${if (w == 2160) "(4K)" else ""}")
                }
            }
            Text("Export FPS: ${settings.export.fps}", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(24, 25, 30, 48, 50, 60, 120).forEach { fps ->
                    OutlinedButton(onClick = { vm.updateExportFps(fps) }) { Text("$fps") }
                }
            }
            Text("Video bitrate: ${settings.export.bitrateMbps} Mbps", color = Color.White)
            Slider(value = settings.export.bitrateMbps.toFloat(), onValueChange = { vm.updateBitrateMbps(it.toInt().coerceAtLeast(1)) }, valueRange = 1f..100f)
            SettingSwitch("HDR Export", "Enable HDR output when the selected encoder and source support it.", settings.export.hdrEnabled, vm::toggleHdr)
        }

        SettingsSection("AUDIO EXPORT") {
            Text("Audio sample rate: ${settings.export.audioSampleRateHz} Hz", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(44100, 48000, 96000).forEach { hz ->
                    OutlinedButton(onClick = { vm.updateAudioSampleRate(hz) }) { Text("${hz / 1000}k") }
                }
            }
            Text("Audio bitrate: ${settings.export.audioBitrateKbps} kbps", color = Color.White)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(96, 128, 192, 256, 320).forEach { kbps ->
                    OutlinedButton(onClick = { vm.updateAudioBitrate(kbps) }) { Text("$kbps") }
                }
            }
        }

        if (!error.isNullOrBlank()) {
            Text(error.orEmpty(), color = Color(0xFFFF7777))
            TextButton(onClick = vm::clearError) { Text("Dismiss", color = SettingsGold) }
        }

        Button(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Reset All Settings")
        }
        Spacer(Modifier.height(20.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset settings?") },
            text = { Text("All editor and export preferences will return to their default values.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; vm.resetDefaults() }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = SettingsPanel), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = SettingsGold, style = MaterialTheme.typography.titleMedium)
            Divider(color = Color(0xFF51445F))
            content()
        }
    }
}

@Composable
private fun SettingSwitch(
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White)
            if (description != null) Text(description, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
