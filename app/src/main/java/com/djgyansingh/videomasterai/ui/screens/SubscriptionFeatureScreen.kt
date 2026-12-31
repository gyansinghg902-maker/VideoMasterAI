package com.djgyansingh.videomasterai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.CalendarMonth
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
import com.djgyansingh.videomasterai.ui.billing.UnlimitedPlanOffer
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.PurpleLight
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Dedicated subscription screen. Payment is started by the caller's callback. */
@Composable
fun SubscriptionFeatureScreen(
    billingState: BillingState,
    onBack: () -> Unit,
    onSubscribe: (UnlimitedPlanOffer) -> Unit,
    modifier: Modifier = Modifier
) {
    val plans = listOf(
        UnlimitedPlanOffer(
            id = "sub_200_1m",
            title = "Unlimited Pro",
            durationLabel = "1 महीना",
            priceRupees = 200
        ),
        UnlimitedPlanOffer(
            id = "sub_999_1y",
            title = "Unlimited Yearly",
            durationLabel = "1 साल",
            priceRupees = 999
        )
    )

    val isActive = billingState.hasActiveSubscription()
    val expiryText = if (billingState.subscriptionExpiryEpochMs > 0L) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("en", "IN"))
            .format(Date(billingState.subscriptionExpiryEpochMs))
    } else {
        "लागू नहीं"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                text = "Subscription Plans",
                color = TextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }

        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (billingState.isOwnerFreeAccess) DjGyanGold else PurpleLight,
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = if (billingState.isOwnerFreeAccess) DjGyanGold else PurpleLight
                    )
                    Text(
                        text = when {
                            billingState.isOwnerFreeAccess -> "Owner Free Access Active"
                            isActive -> "Subscription Active"
                            else -> "No Active Subscription"
                        },
                        modifier = Modifier.padding(start = 8.dp),
                        color = if (billingState.isOwnerFreeAccess) DjGyanGold else TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = billingState.activePlanTitle
                        ?: if (billingState.isOwnerFreeAccess) "Unlimited AI & Pro Access" else "Plan not active",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                    Text(
                        text = if (billingState.isOwnerFreeAccess) "Expiry: Owner access" else "Expiry: $expiryText",
                        modifier = Modifier.padding(start = 8.dp),
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        Text(
            text = "Choose Your Pro Subscription",
            color = TextPrimary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        plans.forEach { plan ->
            Surface(
                color = StudioElevated,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, RoyalPurple.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plan.title,
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = plan.durationLabel,
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.AllInclusive,
                            contentDescription = null,
                            tint = DjGyanGold
                        )
                    }
                    Text(
                        text = "Unlimited AI & Pro Access",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = { onSubscribe(plan) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = RoyalPurple,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Subscribe · ₹${plan.priceRupees}", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Payment Razorpay/backend verification के माध्यम से parent screen के onSubscribe callback में शुरू होना चाहिए। इस screen में payment success या subscription activation को locally assume नहीं किया जाता।",
            color = TextSecondary,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
