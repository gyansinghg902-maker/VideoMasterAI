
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.billing.BillingPlanType
import com.djgyansingh.videomasterai.billing.BillingProduct
import com.djgyansingh.videomasterai.billing.BillingState
import com.djgyansingh.videomasterai.ui.theme.DjGyanGold
import com.djgyansingh.videomasterai.ui.theme.RoyalPurple
import com.djgyansingh.videomasterai.ui.theme.StudioElevated
import com.djgyansingh.videomasterai.ui.theme.StudioObsidian
import com.djgyansingh.videomasterai.ui.theme.StudioSurface
import com.djgyansingh.videomasterai.ui.theme.TextPrimary
import com.djgyansingh.videomasterai.ui.theme.TextSecondary
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletFeatureScreen(
    billingState: BillingState,
    onBack: () -> Unit,
    onPurchase: (BillingProduct) -> Unit,
    modifier: Modifier = Modifier
) {
    val products = BillingManager().catalogProducts()

    val creditProducts = products.filter {
        it.planType == BillingPlanType.CREDIT_PACK
    }

    val subscriptionProducts = products.filter {
        it.planType != BillingPlanType.CREDIT_PACK
    }

    val unlimitedActive = billingState.hasActiveSubscription()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TopAppBar(
            title = {
                Text(
                    "My Wallet",
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            },
            navigationIcon = {
                TextButton(onClick = onBack) {
                    Text("‹ Back", color = DjGyanGold)
                }
            },
            colors = androidx.compose.material3.TopAppBarDefaults
                .topAppBarColors(
                    containerColor = StudioObsidian
                )
        )

        Text(
            "VIDEO MASTER AI WALLET",
            color = DjGyanGold,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )

        // Current wallet balance
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (billingState.isOwnerFreeAccess) {
                        DjGyanGold
                    } else {
                        RoyalPurple
                    },
                    RoundedCornerShape(18.dp)
                ),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = StudioSurface
            )
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    if (billingState.isOwnerFreeAccess) {
                        "DJ GYAN OWNER ACCESS"
                    } else {
                        "AVAILABLE CREDITS"
                    },
                    color = DjGyanGold,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    if (billingState.isOwnerFreeAccess) {
                        "UNLIMITED"
                    } else {
                        "${billingState.creditBalance} Credits"
                    },
                    color = TextPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold
                )

                Text(
                    when {
                        billingState.isOwnerFreeAccess ->
                            "Owner Free Access Active"

                        unlimitedActive ->
                            billingState.activePlanTitle
                                ?: "Unlimited Plan Active"

                        else ->
                            "AI और Pro Features के लिए Credits"
                    },
                    color = TextSecondary
                )
            }
        }

        // Subscription information
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = StudioElevated
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    "Subscription Status",
                    color = DjGyanGold,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    when {
                        billingState.isOwnerFreeAccess ->
                            "Owner Unlimited Access"

                        billingState.subscriptionExpiryEpochMs >
                            System.currentTimeMillis() ->
                            "Active"

                        else ->
                            "No Active Subscription"
                    },
                    color = TextPrimary
                )

                if (
                    !billingState.isOwnerFreeAccess &&
                    billingState.subscriptionExpiryEpochMs >
                        System.currentTimeMillis()
                ) {
                    Text(
                        "Valid until: ${
                            DateFormat.getDateTimeInstance().format(
                                Date(
                                    billingState.subscriptionExpiryEpochMs
                                )
                            )
                        }",
                        color = TextSecondary
                    )
                }
            }
        }

        // Credit packs
        Text(
            "Buy Credit Packs",
            color = TextPrimary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        creditProducts.forEach { product ->
            WalletProductCard(
                product = product,
                description = "${product.creditsGranted} AI Credits",
                onPurchase = {
                    onPurchase(product)
                }
            )
        }

        // Unlimited subscriptions
        Text(
            "Unlimited Pro Plans",
            color = TextPrimary,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        subscriptionProducts.forEach { product ->
            WalletProductCard(
                product = product,
                description = when (product.planType) {
                    BillingPlanType.SUBSCRIPTION_MONTHLY ->
                        "30 Days Unlimited Access"

                    BillingPlanType.SUBSCRIPTION_YEARLY ->
                        "365 Days Unlimited Access"

                    else -> "Unlimited Access"
                },
                onPurchase = {
                    onPurchase(product)
                }
            )
        }

        // Last payment information
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = StudioSurface
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Last Transaction",
                    color = DjGyanGold,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    billingState.lastTransactionId
                        ?: "No transaction available",
                    color = TextPrimary
                )

                billingState.lastErrorMessage?.let { error ->
                    Text(
                        error,
                        color = Color(0xFFFF8A8A)
                    )
                }
            }
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Back to Home")
        }

        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun WalletProductCard(
    product: BillingProduct,
    description: String,
    onPurchase: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                RoyalPurple.copy(alpha = 0.5f),
                RoundedCornerShape(14.dp)
            ),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = StudioElevated
        )
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        product.title,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        description,
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text(
                    "₹${product.priceInr}",
                    color = DjGyanGold,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Button(
                onClick = onPurchase,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RoyalPurple,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    "Continue to Payment",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
