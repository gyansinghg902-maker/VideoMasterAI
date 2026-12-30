package com.djgyansingh.videomasterai.ui.screens

import android.content.Context
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import java.text.DateFormat
import java.util.Date

private val HistoryBg = Color(0xFF100B1D)
private val HistoryPanel = Color(0xFF211832)
private val HistoryPurple = Color(0xFF8B5CF6)
private val HistoryGold = Color(0xFFD6B66A)

private data class VideoHistoryEntry(
    val id: String,
    val title: String,
    val uri: String,
    val createdAt: Long
)

private class VideoHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("video_history_screen", Context.MODE_PRIVATE)

    fun load(): List<VideoHistoryEntry> {
        val count = prefs.getInt("count", 0).coerceIn(0, 100)
        return (0 until count).mapNotNull { index ->
            val id = prefs.getString("id_$index", null) ?: return@mapNotNull null
            val title = prefs.getString("title_$index", "Video") ?: "Video"
            val uri = prefs.getString("uri_$index", null) ?: return@mapNotNull null
            val time = prefs.getLong("time_$index", 0L)
            VideoHistoryEntry(id, title, uri, time)
        }
    }

    fun save(entries: List<VideoHistoryEntry>) {
        prefs.edit().clear().putInt("count", entries.size.coerceAtMost(100)).apply {
            entries.take(100).forEachIndexed { index, entry ->
                putString("id_$index", entry.id)
                putString("title_$index", entry.title)
                putString("uri_$index", entry.uri)
                putLong("time_$index", entry.createdAt)
            }
        }.apply()
    }
}

@Composable
fun VideoHistoryFeatureScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val store = remember(context) { VideoHistoryStore(context.applicationContext) }
    val entries = remember { mutableStateListOf<VideoHistoryEntry>().apply { addAll(store.load()) } }
    var selectedEntry by remember { mutableStateOf<VideoHistoryEntry?>(null) }
    var showClearConfirmation by remember { mutableStateOf(false) }

    fun persist() = store.save(entries.toList())

    DisposableEffect(Unit) {
        onDispose { persist() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(HistoryBg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(
                onClick = onBack,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = HistoryPurple)
            ) { Text("‹ Home") }

            Text(
                "VIDEO HISTORY",
                color = HistoryGold,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            "आपकी हाल की वीडियो गतिविधियाँ",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            "इस स्क्रीन में यहाँ से जोड़ी गई वीडियो की सूची सुरक्षित रहती है।",
            color = Color.LightGray,
            style = MaterialTheme.typography.bodySmall
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${entries.size} items", color = HistoryGold, fontWeight = FontWeight.SemiBold)
            TextButton(
                onClick = { showClearConfirmation = true },
                enabled = entries.isNotEmpty()
            ) {
                Text("Clear History", color = Color(0xFFFF8A8A))
            }
        }

        if (entries.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = HistoryPanel)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🕘", style = MaterialTheme.typography.displayMedium)
                    Spacer(Modifier.height(8.dp))
                    Text("अभी कोई इतिहास नहीं है", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        "वीडियो एडिटर या अन्य टूल से गतिविधियाँ जोड़ने पर वे यहाँ दिखाई देंगी।",
                        color = Color.LightGray
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedEntry = entry },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = HistoryPanel)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(entry.title, color = Color.White, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                DateFormat.getDateTimeInstance().format(Date(entry.createdAt)),
                                color = Color.LightGray,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text("टैप करके विवरण देखें", color = HistoryGold, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }

    selectedEntry?.let { entry ->
        AlertDialog(
            onDismissRequest = { selectedEntry = null },
            title = { Text(entry.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("URI: ${entry.uri}")
                    Text("तारीख: ${DateFormat.getDateTimeInstance().format(Date(entry.createdAt))}")
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedEntry = null }) { Text("बंद करें") }
            }
        )
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("इतिहास साफ़ करें?") },
            text = { Text("इस स्क्रीन की स्थानीय history सूची हट जाएगी।") },
            confirmButton = {
                TextButton(
                    onClick = {
                        entries.clear()
                        persist()
                        showClearConfirmation = false
                    }
                ) { Text("साफ़ करें", color = Color(0xFFD32F2F)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) { Text("रद्द करें") }
            }
        )
    }
}

/**
 * Optional helper for editor/export flows to add a video to this screen's
 * local history. Call after a real video operation succeeds.
 */
fun addVideoHistoryEntry(
    context: Context,
    title: String,
    uri: Uri
) {
    val prefs = context.applicationContext.getSharedPreferences(
        "video_history_screen",
        Context.MODE_PRIVATE
    )
    val count = prefs.getInt("count", 0).coerceIn(0, 100)
    val oldEntries = (0 until count).mapNotNull { index ->
        val id = prefs.getString("id_$index", null) ?: return@mapNotNull null
        val oldTitle = prefs.getString("title_$index", "Video") ?: "Video"
        val oldUri = prefs.getString("uri_$index", null) ?: return@mapNotNull null
        VideoHistoryEntry(id, oldTitle, oldUri, prefs.getLong("time_$index", 0L))
    }

    val newEntry = VideoHistoryEntry(
        id = "${System.currentTimeMillis()}_${title.hashCode()}",
        title = title.ifBlank { "Video" },
        uri = uri.toString(),
        createdAt = System.currentTimeMillis()
    )
    val updated = (listOf(newEntry) + oldEntries).take(100)

    prefs.edit().clear().putInt("count", updated.size).apply {
        updated.forEachIndexed { index, entry ->
            putString("id_$index", entry.id)
            putString("title_$index", entry.title)
            putString("uri_$index", entry.uri)
            putLong("time_$index", entry.createdAt)
        }
    }.apply()
}
