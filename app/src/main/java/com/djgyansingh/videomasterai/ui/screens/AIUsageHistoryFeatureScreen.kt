
package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val UsageBackground = Color(0xFF100B1D)
private val UsageCard = Color(0xFF211832)
private val UsageGold = Color(0xFFFFD36A)
private val UsagePurple = Color(0xFF8B5CF6)
private val UsageText = Color(0xFFF7F2FF)
private val UsageMuted = Color(0xFFB9AEC9)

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
    repository: AiUsageHistoryRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var records by remember {
        mutableStateOf<List<AiUsageHistoryItem>>(emptyList())
    }

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    fun refresh() {
        scope.launch {
            loading = true
            error = null

            try {
                records = repository.load()
            } catch (exception: Exception) {
                error = exception.message
                    ?: "AI Usage History लोड नहीं हो सकी।"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(repository) {
        refresh()
    }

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

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "AI Usage History",
                    color = UsageText,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "AI tools और credits का रिकॉर्ड",
                    color = UsageMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            TextButton(
                onClick = { refresh() },
                enabled = !loading
            ) {
                Text(
                    text = "Refresh",
                    color = UsageGold
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = UsageCard
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = UsageGold
                )

                Spacer(Modifier.width(12.dp))

                Column {
                    Text(
                        text = "AI Activity",
                        color = UsageText,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = "${records.size} usage records",
                        color = UsageMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        when {
            loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = UsageGold
                    )
                }
            }

            error != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = error.orEmpty(),
                        color = Color(0xFFFF8585)
                    )

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = { refresh() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = UsagePurple
                        )
                    ) {
                        Text("Try Again")
                    }
                }
            }

            records.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = UsagePurple,
                        modifier = Modifier.size(42.dp)
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = "अभी कोई AI usage record नहीं है।",
                        color = UsageText,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = "AI tools इस्तेमाल करने के बाद रिकॉर्ड यहाँ दिखेंगे।",
                        color = UsageMuted,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = records,
                        key = { it.id }
                    ) { record ->
                        UsageHistoryCard(record)
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageHistoryCard(
    record: AiUsageHistoryItem
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = UsageCard
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = record.featureName,
                        color = UsageText,
                        fontWeight = FontWeight.Bold,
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

            HorizontalDivider(
                color = Color(0xFF443653)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.createdAt,
                    color = UsageMuted,
                    style = MaterialTheme.typography.labelSmall
                )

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

private fun AiUsageStatus.displayLabel(): String {
    return when (this) {
        AiUsageStatus.COMPLETED -> "Completed"
        AiUsageStatus.PROCESSING -> "Processing"
        AiUsageStatus.FAILED -> "Failed"
        AiUsageStatus.REFUNDED -> "Refunded"
    }
}

private fun AiUsageStatus.displayColor(): Color {
    return when (this) {
        AiUsageStatus.COMPLETED -> Color(0xFF70D6A5)
        AiUsageStatus.PROCESSING -> UsageGold
        AiUsageStatus.FAILED -> Color(0xFFFF8585)
        AiUsageStatus.REFUNDED -> UsagePurple
    }
}
