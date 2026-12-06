package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.model.CreditPlanTier
import com.djgyansingh.videomasterai.model.VIDEO_MASTER_TIERS
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold

@Composable
fun PlansCreditsScreen(
    currentCredits: Int,
    activePlan: String,
    onPurchase: (CreditPlanTier) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Premium Plans & Credits", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Balance: $currentCredits Credits · Plan: $activePlan", color = DjGyanGold)
            Spacer(Modifier.height(6.dp))
        }
        items(VIDEO_MASTER_TIERS) { tier ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(tier.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            if (tier.isUnlimited) "Unlimited AI & 1080p Exports" else "Instant Credit Pack",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Button(onClick = { onPurchase(tier) }) {
                        Text("₹${tier.priceInr}")
                    }
                }
            }
        }
    }
}
