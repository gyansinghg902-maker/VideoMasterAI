package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val UsageBackground = Color(0xFF100B1D)
private val UsageCard = Color(0xFF211832)
private val UsageGold = Color(0xFFFFD36A)
private val UsagePurple = Color(0xFF8B5CF6)
private val UsageText = Color(0xFFF7F2FF)
private val UsageMuted = Color(0xFFB9AEC9)

/** One completed or attempted AI operation shown in the usage history. */
data class AiUsageHistoryItem(
    val id: String,
    val featureName: String,
    val description: String,
    val creditsUsed: Int,
    val createdAt: String,
    val status: AiUsageStatus = AiUsageStatus.COMPLETED
)

enum class AiUsageStatus {
    COMPLETED,
    PROCESSING,
    FAILED,
    REFUNDED
}

@Composable
fun AIUsageHistoryFeatureScreen(
    items: List<AiUsageHistoryItem>,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(UsageBackground)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = UsageText
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Usage History",
                    style = MaterialTheme.typography.titleLarge,
                    color = UsageText,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "आपके AI tools और credits का रिकॉर्ड",
                    style = MaterialTheme.typography.bodySmall,
                    color = UsageMuted
                )
            }
            TextButton(onClick = onRefresh) {
                Text("Refresh", color = UsageGold)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = UsageCard)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = UsageGold
                )
                Column {
                    Text("AI Activity", color = UsageText, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "${items.size} usage record${if (items.size == 1) "" else "s"}",
                        color = UsageMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (items.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = UsageCard)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = UsagePurple)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("अभी कोई AI usage नहीं है", color = UsageText, fontWeight = FontWeight.SemiBold)
                    Text(
                        "AI tools इस्तेमाल करने के बाद रिकॉर्ड यहाँ दिखाई देंगे।",
                        color = UsageMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(items, key = { it.id }) { record ->
                    AiUsageHistoryRow(record)
                }
            }
        }
    }
}

@Composable
private fun AiUsageHistoryRow(record: AiUsageHistoryItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = UsageCard)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.featureName,
                        color = UsageText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (record.description.isNotBlank()) {
                        Text(
                            text = record.description,
                            color = UsageMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = "-${record.creditsUsed.coerceAtLeast(0)} credits",
                    color = UsageGold,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Divider(color = Color(0xFF443653))
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(record.createdAt, color = UsageMuted, style = MaterialTheme.typography.labelSmall)
                Text(
                    text = record.status.displayLabel(),
                    color = record.status.displayColor(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

private fun AiUsageStatus.displayLabel(): String = when (this) {
    AiUsageStatus.COMPLETED -> "Completed"
    AiUsageStatus.PROCESSING -> "Processing"
    AiUsageStatus.FAILED -> "Failed"
    AiUsageStatus.REFUNDED -> "Refunded"
}

private fun AiUsageStatus.displayColor(): Color = when (this) {
    AiUsageStatus.COMPLETED -> Color(0xFF70D6A5)
    AiUsageStatus.PROCESSING -> UsageGold
    AiUsageStatus.FAILED -> Color(0xFFFF8585)
    AiUsageStatus.REFUNDED -> UsagePurple
}
