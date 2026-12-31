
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
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

data class WalletTransaction(
    val id: String,
    val title: String,
    val amountRupees: Int,
    val transactionReference: String,
    val createdAt: Long,
    val status: TransactionStatus,
    val paymentMethod: String = "Razorpay",
    val description: String = ""
)

enum class TransactionStatus {
    SUCCESS,
    PENDING,
    FAILED,
    REFUNDED
}

private val TransactionBackground = Color(0xFF100B1D)
private val TransactionCard = Color(0xFF211832)
private val TransactionGold = Color(0xFFD6B66A)
private val TransactionPurple = Color(0xFF8B5CF6)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionHistoryFeatureScreen(
    transactions: List<WalletTransaction>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sortedTransactions = transactions.sortedByDescending {
        it.createdAt
    }

    val successfulAmount = sortedTransactions
        .filter { it.status == TransactionStatus.SUCCESS }
        .sumOf { it.amountRupees }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = TransactionBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Transaction History",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TransactionGold
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TransactionBackground
                )
            )
        }
    ) { padding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = TransactionCard
                )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "SUCCESSFUL PAYMENTS",
                        color = TransactionGold,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "₹$successfulAmount",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Text(
                        "${sortedTransactions.size} Total Transactions",
                        color = Color.LightGray
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                "All Transactions",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(12.dp))

            if (sortedTransactions.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 45.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.ReceiptLong,
                        contentDescription = null,
                        tint = TransactionPurple,
                        modifier = Modifier.height(55.dp)
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "अभी कोई Transaction नहीं है",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "आपके Payment Records यहाँ दिखाई देंगे।",
                        color = Color.LightGray
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = sortedTransactions,
                        key = { it.id }
                    ) { transaction ->

                        TransactionHistoryCard(transaction)
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionHistoryCard(
    transaction: WalletTransaction
) {
    val statusColor = when (transaction.status) {
        TransactionStatus.SUCCESS -> Color(0xFF65D69A)
        TransactionStatus.PENDING -> Color(0xFFFFC857)
        TransactionStatus.FAILED -> Color(0xFFFF7777)
        TransactionStatus.REFUNDED -> Color(0xFF80BFFF)
    }

    val statusText = when (transaction.status) {
        TransactionStatus.SUCCESS -> "SUCCESS"
        TransactionStatus.PENDING -> "PENDING"
        TransactionStatus.FAILED -> "FAILED"
        TransactionStatus.REFUNDED -> "REFUNDED"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = TransactionCard
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        transaction.title,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        transaction.description,
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Text(
                    "₹${transaction.amountRupees}",
                    color = TransactionGold,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    statusText,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    transaction.paymentMethod,
                    color = Color.LightGray
                )
            }

            Text(
                "Transaction ID: ${transaction.transactionReference}",
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                DateFormat.getDateTimeInstance().format(
                    Date(transaction.createdAt)
                ),
                color = Color.Gray,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
