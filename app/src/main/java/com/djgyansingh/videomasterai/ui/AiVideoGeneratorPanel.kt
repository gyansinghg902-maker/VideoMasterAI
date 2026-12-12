
package com.djgyansingh.videomasterai.ui

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.djgyansingh.videomasterai.engine.AiCreditPlans
import com.djgyansingh.videomasterai.engine.AiMode
import com.djgyansingh.videomasterai.engine.AiWalletState
import com.djgyansingh.videomasterai.engine.CreditPlan
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Purple = Color(0xFF8B5CF6)
private val PanelBackground = Color(0xFF16161F)
private val CardBackground = Color(0xFF222230)
private val SecondaryBackground = Color(0xFF232330)

@Composable
fun AiVideoGeneratorPanel(
    wallet: AiWalletState,
    selectedMode: AiMode,
    promptText: String,
    referenceImageUri: Uri?,
    isGenerating: Boolean,
    statusMessage: String?,
    onSelectMode: (AiMode) -> Unit,
    onPromptChange: (String) -> Unit,
    onPickReferenceImage: () -> Unit,
    onPurchasePlan: (CreditPlan) -> Unit,
    onGenerateVideo: () -> Unit
) {
    val isUnlimited = wallet.hasActiveUnlimited()

    val formattedExpiry = remember(wallet.unlimitedUntilEpochMs) {
        if (wallet.unlimitedUntilEpochMs > System.currentTimeMillis()) {
            SimpleDateFormat(
                "dd MMM yyyy",
                Locale.getDefault()
            ).format(Date(wallet.unlimitedUntilEpochMs))
        } else {
            ""
        }
    }

    val hasEnoughCredits = wallet.canGenerate(1)

    val canGenerate = !isGenerating &&
        promptText.isNotBlank() &&
        hasEnoughCredits &&
        (
            selectedMode != AiMode.IMAGE_TO_VIDEO ||
                referenceImageUri != null
            )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                PanelBackground,
                RoundedCornerShape(
                    topStart = 14.dp,
                    topEnd = 14.dp
                )
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        // Header and wallet status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "AI Video Generator",
                    tint = Purple
                )

                Text(
                    text = "AI Video Generator",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            Surface(
                color = Color(0xFF252338),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isUnlimited) {
                        "Unlimited • $formattedExpiry"
                    } else {
                        "Credits: ${wallet.credits}"
                    },
                    color = Color(0xFFA78BFA),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(
                        horizontal = 10.dp,
                        vertical = 6.dp
                    )
                )
            }
        }

        // Text-to-Video / Image-to-Video mode
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AiMode.entries.forEach { mode ->

                val active = selectedMode == mode

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(
                            color = if (active) Purple else SecondaryBackground,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable(
                            enabled = !isGenerating
                        ) {
                            onSelectMode(mode)
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = mode.label,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Reference image picker
        if (selectedMode == AiMode.IMAGE_TO_VIDEO) {

            OutlinedButton(
                onClick = onPickReferenceImage,
                enabled = !isGenerating,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = "Select Image",
                    modifier = Modifier.size(18.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = if (referenceImageUri != null) {
                        "Reference Image Selected"
                    } else {
                        "Select Reference Image"
                    },
                    color = Color.White,
                    fontSize = 12.sp
                )
            }
        }

        // Prompt input
        OutlinedTextField(
            value = promptText,
            onValueChange = onPromptChange,
            enabled = !isGenerating,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "हिंदी या किसी भी भाषा में अपना वीडियो दृश्य लिखें...",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            },
            minLines = 2,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                disabledTextColor = Color.Gray,
                focusedBorderColor = Purple,
                unfocusedBorderColor = Color(0xFF333346),
                cursorColor = Purple
            )
        )

        // Plans
        Text(
            text = "Recharge / Unlimited Plans",
            color = Color.LightGray,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(
                items = AiCreditPlans.allPlans,
                key = { it.id }
            ) { plan ->

                Surface(
                    color = CardBackground,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.clickable(
                        enabled = !isGenerating
                    ) {
                        onPurchasePlan(plan)
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(
                            horizontal = 12.dp,
                            vertical = 10.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "₹${plan.priceInr}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )

                        Text(
                            text = if (plan.unlimitedDays != null) {
                                if (plan.unlimitedDays == 30L) {
                                    "Unlimited • 1 Month"
                                } else {
                                    "Unlimited • 1 Year"
                                }
                            } else {
                                "${plan.creditsGranted} Credits"
                            },
                            color = Color(0xFF4ADE80),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        // Status message
        if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage,
                color = Color(0xFFFACC15),
                fontSize = 12.sp
            )
        }

        // Insufficient credits warning
        if (!hasEnoughCredits && !isUnlimited) {
            Text(
                text = "आपके पास पर्याप्त Credits नहीं हैं। कृपया Plan खरीदें।",
                color = Color(0xFFFCA5A5),
                fontSize = 12.sp
            )
        }

        // Generate button
        Button(
            onClick = onGenerateVideo,
            enabled = canGenerate,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Purple,
                disabledContainerColor = Color(0xFF393344)
            ),
            shape = RoundedCornerShape(10.dp)
        ) {

            if (isGenerating) {

                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = "Generating AI Video...",
                    fontSize = 13.sp
                )

            } else {

                Text(
                    text = when {
                        !hasEnoughCredits && !isUnlimited ->
                            "Buy Credits to Generate"

                        isUnlimited ->
                            "Generate AI Video • Unlimited"

                        else ->
                            "Generate AI Video • 1 Credit on Success"
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
