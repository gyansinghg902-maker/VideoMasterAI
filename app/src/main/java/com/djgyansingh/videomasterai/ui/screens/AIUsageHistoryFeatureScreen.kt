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
            } catch (e: Exception) {
                error = e.message ?: "AI usage history लोड नहीं हो सकी।"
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
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = UsageText
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "AI Usage History",
                    color = UsageText,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleLarge
                )

                Text(
                    "AI tools और credits का रिकॉर्ड",
                    color = UsageMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            TextButton(
                onClick = { refresh() },
                enabled = !loading
            ) {
                Text("Refresh", color = UsageGold)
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
                    Icons.Default.History,
                    contentDescription = null,
                    tint = UsageGold
                )

                Spacer(Modifier.width(12.dp))

                Column {
                    Text(
                        "AI Activity",
                        color = UsageText,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        "${records.size} records",
                        color = UsageMuted
                    )
                }
            }
        }

        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = UsageGold)
            }
        }

        error?.let {
            Text(
                text = it,
                color = Color(0xFFFF8585),
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        if (!loading && error == null && records.isEmpty()) {
            Text(
                "अभी कोई AI usage record नहीं है।",
                color = UsageMuted
            )
        }

        if (records.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    UsageHistoryRow(record)
                }
            }
        }
    }
}

@Composable
private fun UsageHistoryRow(
    record: AiUsageHistoryItem
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = UsageCard
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        record.featureName,
                        color = UsageText,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (record.description.isNotBlank()) {
                        Text(
                            record.description,
                            color = UsageMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    "-${record.creditsUsed.coerceAtLeast(0)} credits",
                    color = UsageGold,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = Color(0xFF443653))
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    record.createdAt,
                    color = UsageMuted,
                    style = MaterialTheme.typography.labelSmall
                )

                Text(
                    record.status.name,
                    color = when (record.status) {
                        AiUsageStatus.COMPLETED ->
                            Color(0xFF70D6A5)

                        AiUsageStatus.PROCESSING ->
                            UsageGold

                        AiUsageStatus.FAILED ->
                            Color(0xFFFF8585)

                        AiUsageStatus.REFUNDED ->
                            UsagePurple
                    },
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
