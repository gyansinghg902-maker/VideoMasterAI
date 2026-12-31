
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

private val ExportHistoryBg = Color(0xFF100B1D)
private val ExportHistoryCard = Color(0xFF211832)
private val ExportHistoryGold = Color(0xFFD6B66A)
private val ExportHistoryPurple = Color(0xFF8B5CF6)

@Composable
fun ExportHistoryFeatureScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val records = remember {
        mutableStateListOf<VideoHistoryStore.Record>().apply {
            addAll(VideoHistoryStore.getRecords(context))
        }
    }

    var selectedRecord by remember {
        mutableStateOf<VideoHistoryStore.Record?>(null)
    }

    var deleteRecord by remember {
        mutableStateOf<VideoHistoryStore.Record?>(null)
    }

    var showClearDialog by remember {
        mutableStateOf(false)
    }

    fun refreshHistory() {
        records.clear()
        records.addAll(VideoHistoryStore.getRecords(context))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ExportHistoryBg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack) {
                Text("‹ Back", color = ExportHistoryPurple)
            }

            Text(
                text = "EXPORT HISTORY",
                color = ExportHistoryGold,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = "आपके Export Records",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.headlineSmall
        )

        Text(
            text = "Completed और Failed वीडियो प्रोसेसिंग रिकॉर्ड।",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${records.size} Records",
                color = ExportHistoryGold,
                fontWeight = FontWeight.Bold
            )

            TextButton(
                enabled = records.isNotEmpty(),
                onClick = { showClearDialog = true }
            ) {
                Text("Clear All", color = Color(0xFFFF8A8A))
            }
        }

        if (records.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = ExportHistoryCard
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "📂",
                        style = MaterialTheme.typography.displayMedium
                    )

                    Spacer(Modifier.height(10.dp))

                    Text(
                        "कोई Export Record नहीं है",
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "वीडियो Export होने के बाद रिकॉर्ड यहाँ दिखाई देंगे।",
                        color = Color.LightGray
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedButton(onClick = { refreshHistory() }) {
                        Text("Refresh")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = records,
                    key = { it.id }
                ) { record ->

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = ExportHistoryCard
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = record.title,
                                    modifier = Modifier.weight(1f),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    text = if (
                                        record.status ==
                                        VideoHistoryStore.Status.COMPLETED
                                    ) "COMPLETED" else "FAILED",
                                    color = if (
                                        record.status ==
                                        VideoHistoryStore.Status.COMPLETED
                                    ) Color(0xFF80D8A0)
                                    else Color(0xFFFF8A8A),
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(Modifier.height(6.dp))

                            Text(
                                "Operation: ${record.operation}",
                                color = Color.LightGray
                            )

                            Text(
                                DateFormat.getDateTimeInstance().format(
                                    Date(record.createdAt)
                                ),
                                color = Color.Gray,
                                style = MaterialTheme.typography.bodySmall
                            )

                            Spacer(Modifier.height(10.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        selectedRecord = record
                                    }
                                ) {
                                    Text(
                                        "Details",
                                        color = ExportHistoryGold
                                    )
                                }

                                TextButton(
                                    onClick = {
                                        deleteRecord = record
                                    }
                                ) {
                                    Text(
                                        "Delete",
                                        color = Color(0xFFFF8A8A)
                                    )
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
            onDismissRequest = {
                selectedRecord = null
            },
            title = {
                Text("Export Details")
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Title: ${record.title}")
                    Text("Operation: ${record.operation}")
                    Text("Status: ${record.status.name}")
                    Text(
                        "Date: ${
                            DateFormat.getDateTimeInstance().format(
                                Date(record.createdAt)
                            )
                        }"
                    )

                    if (record.outputPath.isNotBlank()) {
                        Text("Output Path:")
                        Text(
                            record.outputPath,
                            color = ExportHistoryPurple
                        )
                    }

                    if (record.message.isNotBlank()) {
                        Text("Message: ${record.message}")
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        selectedRecord = null
                    }
                ) {
                    Text("Close")
                }
            }
        )
    }

    deleteRecord?.let { record ->
        AlertDialog(
            onDismissRequest = {
                deleteRecord = null
            },
            title = {
                Text("Delete Export Record?")
            },
            text = {
                Text("यह रिकॉर्ड History से हट जाएगा।")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        VideoHistoryStore.deleteRecord(
                            context,
                            record.id
                        )
                        deleteRecord = null
                        refreshHistory()
                    }
                ) {
                    Text(
                        "Delete",
                        color = Color(0xFFD32F2F)
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deleteRecord = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = {
                showClearDialog = false
            },
            title = {
                Text("Clear Export History?")
            },
            text = {
                Text("सभी Export History Records हट जाएँगे।")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        VideoHistoryStore.clear(context)
                        showClearDialog = false
                        refreshHistory()
                    }
                ) {
                    Text(
                        "Clear All",
                        color = Color(0xFFD32F2F)
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
