
@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)

package com.djgyansingh.videomasterai.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    viewModel: SettingsViewModel = viewModel()
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val editor = settings.editor
    val export = settings.export

    val resolutions = listOf(
        Pair(720, 1280) to "720p (HD)",
        Pair(1080, 1920) to "1080p (Full HD)",
        Pair(2160, 3840) to "4K (Ultra HD)"
    )

    val currentResolution =
        Pair(export.resolutionWidth, export.resolutionHeight)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Video Master AI Settings",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {

            SectionHeader("Editor & Timeline Preferences")

            SwitchSettingItem(
                title = "Auto-Ripple",
                subtitle = "क्लिप डिलीट या ट्रिम करने पर आगे की क्लिप अपने आप जुड़ें।",
                checked = editor.autoRipple,
                onCheckedChange = viewModel::toggleAutoRipple
            )

            SwitchSettingItem(
                title = "Object Snapping",
                subtitle = "प्लेहेड और क्लिप किनारों को सटीक रूप से मिलाएं।",
                checked = editor.objectSnapping,
                onCheckedChange = viewModel::toggleObjectSnapping
            )

            SwitchSettingItem(
                title = "Track Linkage",
                subtitle = "जुड़े हुए ऑडियो और ओवरले साथ चलें।",
                checked = editor.trackLinkage,
                onCheckedChange = viewModel::toggleTrackLinkage
            )

            SwitchSettingItem(
                title = "Sub-Track Extension",
                subtitle = "ओवरले ट्रैक को मुख्य ट्रैक से आगे बढ़ने दें।",
                checked = editor.subTrackExtension,
                onCheckedChange = viewModel::toggleSubTrackExtension
            )

            ChipSelectorSetting(
                title = "Preview FPS",
                options = listOf(24, 30, 60),
                selectedOption = editor.previewFps,
                labelProvider = { "$it FPS" },
                onOptionSelected = viewModel::updatePreviewFps
            )

            ChipSelectorSetting(
                title = "Overlay Track Height",
                options = OverlayTrackHeight.values().toList(),
                selectedOption = editor.overlayTrackHeight,
                labelProvider = {
                    it.name.lowercase()
                        .replaceFirstChar { char -> char.uppercase() }
                },
                onOptionSelected = viewModel::updateOverlayTrackHeight
            )

            HorizontalDivider()

            SectionHeader("Timeline Tracks Visibility")

            SwitchSettingItem(
                title = "Show Overlay (PiP) Track",
                subtitle = "टाइमलाइन में वीडियो और फोटो लेयर दिखाएं।",
                checked = editor.showOverlayTrack,
                onCheckedChange = viewModel::toggleOverlayTrack
            )

            SwitchSettingItem(
                title = "Show Text & Sticker Track",
                subtitle = "टाइमलाइन में टेक्स्ट और स्टिकर ट्रैक दिखाएं।",
                checked = editor.showTextTrack,
                onCheckedChange = viewModel::toggleTextTrack
            )

            SwitchSettingItem(
                title = "Show Audio Track",
                subtitle = "टाइमलाइन में म्यूजिक और वॉइसओवर ट्रैक दिखाएं।",
                checked = editor.showAudioTrack,
                onCheckedChange = viewModel::toggleAudioTrack
            )

            HorizontalDivider()

            SectionHeader("Default Export Settings")

            ChipSelectorSetting(
                title = "Default Resolution (9:16)",
                options = resolutions.map { it.first },
                selectedOption = currentResolution,
                labelProvider = { resolution ->
                    resolutions.find { it.first == resolution }?.second
                        ?: "${resolution.first}x${resolution.second}"
                },
                onOptionSelected = { resolution ->
                    viewModel.updateResolution(
                        resolution.first,
                        resolution.second
                    )
                }
            )

            ChipSelectorSetting(
                title = "Export FPS",
                options = listOf(24, 30, 60),
                selectedOption = export.fps,
                labelProvider = { "$it FPS" },
                onOptionSelected = viewModel::updateExportFps
            )

            ChipSelectorSetting(
                title = "Bitrate Quality",
                options = listOf(6, 12, 24, 40),
                selectedOption = export.bitrateMbps,
                labelProvider = { "$it Mbps" },
                onOptionSelected = viewModel::updateBitrateMbps
            )

            SwitchSettingItem(
                title = "HDR Export",
                subtitle = "HDR वीडियो एक्सपोर्ट सक्षम करें। डिवाइस और एक्सपोर्ट इंजन का समर्थन आवश्यक है।",
                checked = export.hdrEnabled,
                onCheckedChange = viewModel::toggleHdr
            )

            ChipSelectorSetting(
                title = "Audio Sample Rate",
                options = listOf(44100, 48000, 96000),
                selectedOption = export.audioSampleRateHz,
                labelProvider = { "$it Hz" },
                onOptionSelected = viewModel::updateAudioSampleRate
            )

            ChipSelectorSetting(
                title = "Audio Bitrate",
                options = listOf(128, 192, 256, 320),
                selectedOption = export.audioBitrateKbps,
                labelProvider = { "$it Kbps" },
                onOptionSelected = viewModel::updateAudioBitrate
            )

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = viewModel::resetDefaults,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset All Settings to Default")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary
    )
}

@Composable
private fun SwitchSettingItem(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun <T> ChipSelectorSetting(
    title: String,
    options: List<T>,
    selectedOption: T,
    labelProvider: (T) -> String,
    onOptionSelected: (T) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                FilterChip(
                    selected = option == selectedOption,
                    onClick = {
                        onOptionSelected(option)
                    },
                    label = {
                        Text(labelProvider(option))
                    }
                )
            }
        }
    }
}
