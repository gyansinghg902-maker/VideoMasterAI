package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CreditsBackground = Color(0xFF100B1D)
private val CreditsCard = Color(0xFF211832)
private val CreditsPurple = Color(0xFF8B5CF6)
private val CreditsGold = Color(0xFFFFD166)
private val CreditsText = Color(0xFFF7F2FF)
private val CreditsMuted = Color(0xFFB9AEC9)

data class AiCreditPack(
    val id: String,
    val title: String,
    val credits: Int,
    val priceInRupees: Int,
    val description: String = ""
)

@Composable
fun AiCreditsFeatureScreen(
    creditBalance: Int,
    creditPacks: List<AiCreditPack>,
    onBack: () -> Unit,
    onBuyCredits: (AiCreditPack) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPackId by remember(creditPacks) {
        mutableStateOf(creditPacks.firstOrNull()?.id)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(CreditsBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onBack,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = CreditsText)
            ) {
                Text("← वापस")
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "AI CREDITS",
                color = CreditsGold,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CreditsCard)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("आपका उपलब्ध बैलेंस", color = CreditsMuted)
                Text(
                    text = "$creditBalance Credits",
                    color = CreditsGold,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    "AI फीचर्स में इस्तेमाल करने के लिए उपलब्ध क्रेडिट",
                    color = CreditsMuted,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Text(
            "Credit Packs",
            color = CreditsText,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        if (creditPacks.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = CreditsCard)
            ) {
                Text(
                    "अभी कोई Credit Pack उपलब्ध नहीं है।",
                    color = CreditsMuted,
                    modifier = Modifier.padding(18.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                creditPacks.forEach { pack ->
                    val selected = selectedPackId == pack.id
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPackId = pack.id },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (selected) Color(0xFF34234D) else CreditsCard
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    pack.title,
                                    color = CreditsText,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${pack.credits} Credits",
                                    color = CreditsGold,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (pack.description.isNotBlank()) {
                                    Text(
                                        pack.description,
                                        color = CreditsMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Text(
                                "₹${pack.priceInRupees}",
                                color = CreditsText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                    }
                }
            }

            val selectedPack = creditPacks.firstOrNull { it.id == selectedPackId }
            Button(
                onClick = { selectedPack?.let(onBuyCredits) },
                enabled = selectedPack != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CreditsPurple,
                    contentColor = Color.White
                )
            ) {
                Text("चुना हुआ Pack खरीदें", fontWeight = FontWeight.Bold)
            }
        }
    }
}
