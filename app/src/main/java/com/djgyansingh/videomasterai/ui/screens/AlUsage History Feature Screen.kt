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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val UsageBg = Color(0xFF100B1D)
private val UsageCardBg = Color(0xFF211832)
private val UsageGoldColor = Color(0xFFFFD36A)
private val UsageTextColor = Color(0xFFF7F2FF)
private val UsageMutedColor = Color(0xFFB9AEC9)

 data class AiUsageHistoryItem(
    val id: String,
    val featureName: String,
    val description: String,
    val creditsUsed: Int,
    val createdAt: String,
    val status: AiUsageStatus = AiUsageStatus.COMPLETED
)

enum class AiUsageStatus { COMPLETED, PROCESSING, FAILED, REFUNDED }

@Composable
fun AIUsageHistoryFeatureScreen(
    repository: AiUsageHistoryRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var records by remember { mutableStateOf<List<AiUsageHistoryItem>>(emptyList()) }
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

    LaunchedEffect(repository) { refresh() }

    Column(
        modifier = modifier.fillMaxSize().background(UsageBg).padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = UsageTextColor)
            }
            Text("AI Usage History", color = UsageTextColor, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { refresh() }, enabled = !loading) { Text("Refresh", color = UsageGoldColor) }
        }

        Card(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = UsageCardBg)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, contentDescription = null, tint = UsageGoldColor)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("AI Activity", color = UsageTextColor, fontWeight = FontWeight.SemiBold)
                    Text("${records.size} records", color = UsageMutedColor)
                }
            }
        }

        if (loading) {
            CircularProgressIndicator(color = UsageGoldColor, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
        error?.let {
            Text(it, color = Color(0xFFFF8585), modifier = Modifier.padding(vertical = 8.dp))
        }
        if (!loading && error == null && records.isEmpty()) {
            Text("अभी कोई AI usage record नहीं है।", color = UsageMutedColor)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(records, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = UsageCardBg)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(item.featureName, color = UsageTextColor, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("-${item.creditsUsed} credits", color = UsageGoldColor, fontWeight = FontWeight.Bold)
                        }
                        if (item.description.isNotBlank()) Text(item.description, color = UsageMutedColor)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.createdAt, color = UsageMutedColor, style = MaterialTheme.typography.labelSmall)
                            Text(item.status.name, color = when (item.status) {
                                AiUsageStatus.COMPLETED -> Color(0xFF70D6A5)
                                AiUsageStatus.PROCESSING -> UsageGoldColor
                                AiUsageStatus.FAILED -> Color(0xFFFF8585)
                                AiUsageStatus.REFUNDED -> Color(0xFFB69AFF)
                            }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
