
package com.djgyansingh.videomasterai.ui.billing

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.billing.BillingState
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.PurpleLight
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary

data class CreditPackOffer(
    val id: String,
    val priceRupees: Int,
    val credits: Int,
    val badge: String? = null
)

data class UnlimitedPlanOffer(
    val id: String,
    val title: String,
    val durationLabel: String,
    val priceRupees: Int
)

@Composable
fun BillingAndCreditsScreen(
    billingState: BillingState,
    onBack: () -> Unit,
    onSelectCreditPack: (CreditPackOffer) -> Unit,
    onSelectUnlimitedPlan: (UnlimitedPlanOffer) -> Unit,
    modifier: Modifier = Modifier
) {
    val creditPacks = listOf(
        CreditPackOffer("pack_20", 20, 5),
        CreditPackOffer("pack_50", 50, 15),
        CreditPackOffer("pack_100", 100, 30, "Popular"),
        CreditPackOffer("pack_150", 150, 60, "Best Value")
    )

    val unlimitedPlans = listOf(
        UnlimitedPlanOffer(
            "sub_200_1m",
            "Unlimited Pro",
            "1 महीना",
            200
        ),
        UnlimitedPlanOffer(
            "sub_999_1y",
            "Unlimited Yearly",
            "1 साल",
            999
        )
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary
                )
            }

            Text(
                text = "Credits & Pro Plans",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (billingState.isOwnerFreeAccess) {
                        DjGyanGold
                    } else {
                        PurpleLight.copy(alpha = 0.45f)
                    },
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (billingState.isOwnerFreeAccess) {
                            "Owner Free Access Active"
                        } else {
                            "Available Balance"
                        },
                        color = if (billingState.isOwnerFreeAccess) {
                            DjGyanGold
                        } else {
                            TextSecondary
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = when {
                            billingState.isOwnerFreeAccess ->
                                "Unlimited AI & Pro (₹0 / Free)"

                            billingState.hasActiveSubscription() ->
                                billingState.activePlanTitle ?: "Unlimited Active"

                            else ->
                                "${billingState.creditBalance} Credits"
                        },
                        color = TextPrimary,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.Verified,
                    contentDescription = null,
                    tint = if (billingState.isOwnerFreeAccess) {
                        DjGyanGold
                    } else {
                        PurpleLight
                    }
                )
            }
        }

        Text(
            text = "Credit Packs",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        creditPacks.forEach { pack ->
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        StudioElevated,
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        onSelectCreditPack(pack)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = PurpleLight
                        )

                        Column(
                            modifier = Modifier.padding(start = 10.dp)
                        ) {
                            Text(
                                text = "${pack.credits} Credits",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge
                            )

                            if (pack.badge != null) {
                                Text(
                                    text = pack.badge,
                                    color = DjGyanGold,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onSelectCreditPack(pack)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalPurple,
                            contentColor = Color.White
                        )
                    ) {
                        Text(
                            text = "₹${pack.priceRupees}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Text(
            text = "Unlimited Plans",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        unlimitedPlans.forEach { plan ->
            Surface(
                color = StudioElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        RoyalPurple.copy(alpha = 0.6f),
                        RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        onSelectUnlimitedPlan(plan)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AllInclusive,
                            contentDescription = null,
                            tint = DjGyanGold
                        )

                        Column(
                            modifier = Modifier.padding(start = 10.dp)
                        ) {
                            Text(
                                text = "${plan.title} (${plan.durationLabel})",
                                color = TextPrimary,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge
                            )

                            Text(
                                text = "Unlimited AI & Export Access",
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    Button(
                        onClick = {
                            onSelectUnlimitedPlan(plan)
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DjGyanGold,
                            contentColor = StudioObsidian
                        )
                    ) {
                        Text(
                            text = "₹${plan.priceRupees}",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
