
package com.djgyansingh.videomasterai.ui.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.billing.BillingState
import com.djgyansingh.videomasterai.ui.theme.AmethystBright
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary

enum class AiStudioMode(val title: String, val creditCost: Int) {
    TEXT_TO_VIDEO("Text to Video", 3),
    IMAGE_TO_VIDEO("Image to Video", 2),
    SMART_CUT_CAPTIONS("Smart Cut & Captions", 1)
}

@Composable
fun AiGeneratorScreen(
    billingState: BillingState,
    onBack: () -> Unit,
    onOpenBilling: () -> Unit,
    onGenerateRequested: (mode: AiStudioMode, prompt: String, durationSec: Int, effectiveCost: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(AiStudioMode.TEXT_TO_VIDEO) }
    var promptText by remember { mutableStateOf("") }
    var durationSec by remember { mutableIntStateOf(6) }

    val hasUnlimitedAccess =
        billingState.isOwnerFreeAccess || billingState.hasActiveSubscription()
    val effectiveCost = if (hasUnlimitedAccess) 0 else selectedMode.creditCost

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                    Text(
                        text = "AI Video & Smart Studio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                }

                Surface(
                    color = StudioElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .border(
                            1.dp,
                            AmethystBright.copy(alpha = 0.4f),
                            RoundedCornerShape(10.dp)
                        )
                        .clickable { onOpenBilling() }
                ) {
                    Text(
                        text = if (hasUnlimitedAccess) {
                            "FREE / UNLIMITED"
                        } else {
                            "${billingState.creditBalance} Credits"
                        },
                        color = if (billingState.isOwnerFreeAccess) {
                            DjGyanGold
                        } else {
                            AmethystBright
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AiStudioMode.entries.forEach { mode ->
                    val selected = selectedMode == mode
                    FilterChip(
                        selected = selected,
                        onClick = { selectedMode = mode },
                        label = {
                            Text(
                                text = mode.title,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = when (mode) {
                                    AiStudioMode.TEXT_TO_VIDEO -> Icons.Rounded.AutoAwesome
                                    AiStudioMode.IMAGE_TO_VIDEO -> Icons.Rounded.MovieCreation
                                    AiStudioMode.SMART_CUT_CAPTIONS -> Icons.Rounded.Subtitles
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = StudioSurface,
                            labelColor = TextSecondary,
                            leadingIconColor = AmethystBright,
                            selectedContainerColor = RoyalPurple,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = promptText,
                onValueChange = { promptText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp),
                placeholder = {
                    Text(
                        text = "Prompt या caption निर्देश लिखें (उदा. Cinematic neon night reel in 9:16)...",
                        color = TextSecondary
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = StudioSurface,
                    unfocusedContainerColor = StudioSurface,
                    focusedBorderColor = RoyalPurple,
                    unfocusedBorderColor = StudioElevated,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Duration",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(4, 6, 10, 15).forEach { sec ->
                    val active = durationSec == sec
                    Box(
                        modifier = Modifier
                            .background(
                                if (active) RoyalPurple else StudioElevated,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { durationSec = sec }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${sec}s",
                            color = if (active) Color.White else TextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        Column {
            val canAfford =
                hasUnlimitedAccess || billingState.creditBalance >= effectiveCost

            Button(
                onClick = {
                    onGenerateRequested(
                        selectedMode,
                        promptText.trim(),
                        durationSec,
                        effectiveCost
                    )
                },
                enabled = canAfford &&
                    (selectedMode == AiStudioMode.SMART_CUT_CAPTIONS ||
                        promptText.isNotBlank()),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalPurple,
                    contentColor = Color.White,
                    disabledContainerColor = StudioElevated,
                    disabledContentColor = TextSecondary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (hasUnlimitedAccess) {
                        "Generate (Owner / Unlimited Free)"
                    } else {
                        "Generate ($effectiveCost Credits)"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
