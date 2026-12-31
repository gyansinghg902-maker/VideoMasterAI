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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.history.VideoHistoryStore
import java.text.DateFormat
import java.util.Date

private val VideoHistoryBackground = Color(0xFF100B1D)
private val VideoHistoryCard = Color(0xFF211832)
private val VideoHistoryPurple = Color(0xFF8B5CF6)
private val VideoHistoryGold = Color(0xFFD6B66A)

@Composable
fun VideoHistoryFeatureScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val records = remember(context) {
        mutableStateListOf<VideoHistoryStore.Record>().apply {
            addAll(VideoHistoryStore.getRecords(context))
        }
    }
    var selectedRecord by remember { mutableStateOf<VideoHistoryStore.Record?>(null) }
    var showClearConfirmation by remember { mutableStateOf(false) }
    var recordToDelete by remember { mutableStateOf<VideoHistoryStore.Record?>(null) }

    fun refreshRecords() {
        records.clear()
        records.addAll(VideoHistoryStore.getRecords(context))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VideoHistoryBackground)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack) {
                Text("‹ Home", color = VideoHistoryPurple)
            }
            Text(
                text = "VIDEO HISTORY",
                color = VideoHistoryGold,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = "आपकी वीडियो गतिविधियाँ",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Export और processing के सफल या असफल रिकॉर्ड यहाँ दिखाई देंगे।",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${records.size} रिकॉर्ड", color = VideoHistoryGold, fontWeight = FontWeight.SemiBold)
            TextButton(
                enabled = records.isNotEmpty(),
                onClick = { showClearConfirmation = true }
            ) {
                Text("सभी हटाएँ", color = Color(0xFFFF8A8A))
            }
        }

        if (records.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = VideoHistoryCard)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🕘", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "अभी कोई इतिहास नहीं है",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "जब कोई export या processing दर्ज होगी, वह यहाँ दिखेगी।",
                        color = Color.LightGray
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { refreshRecords() }) {
                        Text("Refresh")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(records, key = { it.id }) { record ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = VideoHistoryCard)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    record.title,
                                    modifier = Modifier.weight(1f),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (record.status == VideoHistoryStore.Status.COMPLETED) "पूर्ण" else "असफल",
                                    color = if (record.status == VideoHistoryStore.Status.COMPLETED) {
                                        Color(0xFF80D8A0)
                                    } else {
                                        Color(0xFFFF8A8A)
                                    },
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text("काम: ${record.operation}", color = Color.LightGray)
                            Text(
                                DateFormat.getDateTimeInstance().format(Date(record.createdAt)),
                                color = Color.LightGray,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { selectedRecord = record }) {
                                    Text("विवरण", color = VideoHistoryGold)
                                }
                                TextButton(onClick = { recordToDelete = record }) {
                                    Text("हटाएँ", color = Color(0xFFFF8A8A))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { selectedRecord = null },
            title = { Text(record.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Operation: ${record.operation}")
                    Text("Status: ${record.status.name}")
                    if (record.outputPath.isNotBlank()) {
                        Text("Output: ${record.outputPath}")
                    }
                    if (record.message.isNotBlank()) {
                        Text("Message: ${record.message}")
                    }
                    Text("Date: ${DateFormat.getDateTimeInstance().format(Date(record.createdAt))}")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedRecord = null }) {
                    Text("बंद करें")
                }
            }
        )
    }

    recordToDelete?.let { record ->
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            title = { Text("रिकॉर्ड हटाएँ?") },
            text = { Text("यह रिकॉर्ड history से हट जाएगा।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        VideoHistoryStore.deleteRecord(context, record.id)
                        recordToDelete = null
                        refreshRecords()
                    }
                ) {
                    Text("हटाएँ", color = Color(0xFFD32F2F))
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) {
                    Text("रद्द करें")
                }
            }
        )
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("पूरी History साफ़ करें?") },
            text = { Text("सभी export और processing रिकॉर्ड हट जाएँगे।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        VideoHistoryStore.clear(context)
                        showClearConfirmation = false
                        refreshRecords()
                    }
                ) {
                    Text("सभी हटाएँ", color = Color(0xFFD32F2F))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) {
                    Text("रद्द करें")
                }
            }
        )
    }
}
