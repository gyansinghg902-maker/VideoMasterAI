
package com.djgyansingh.videomasterai.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.djgyansingh.videomasterai.BackendApi
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val SongPurple = Color(0xFF8B5CF6)
private val SongGold = Color(0xFFD6B66A)
private val SongBackground = Color(0xFF100B1D)
private val SongPanel = Color(0xFF211832)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISongStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var prompt by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var language by remember { mutableStateOf("hi") }
    var genre by remember { mutableStateOf("bollywood_original") }
    var mood by remember { mutableStateOf("energetic") }
    var vocalType by remember { mutableStateOf("male") }
    var bpmText by remember { mutableStateOf("110") }
    var durationText by remember { mutableStateOf("60") }
    var format by remember { mutableStateOf("mp3") }

    var configured by remember { mutableStateOf(false) }
    var configLoaded by remember { mutableStateOf(false) }
    var providerName by remember { mutableStateOf("Checking server provider…") }
    var creditCost by remember { mutableStateOf(2) }
    var maxDuration by remember { mutableStateOf(180) }
    var busy by remember { mutableStateOf(false) }
    var jobId by remember { mutableStateOf("") }
    var audioUrl by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Ready") }
    var error by remember { mutableStateOf("") }

    fun readConfig(response: String) {
        try {
            val json = JSONObject(response)

            configured = json.optBoolean("configured", false)
            providerName = json.optString(
                "providerName",
                "AI music provider"
            )
            creditCost = json.optInt("creditCost", 2)
                .coerceAtLeast(0)

            maxDuration = json.optInt("maxDurationSec", 180)
                .coerceIn(15, 600)

            status = json.optString(
                "message",
                if (configured) "Provider ready"
                else "Provider not configured"
            )

            error = if (configured) "" else status
        } catch (_: Exception) {
            configured = false
            error = "Server configuration response सही JSON नहीं है।"
            status = "Provider unavailable"
        }

        configLoaded = true
    }

    fun refreshStatus() {
        if (jobId.isBlank() || busy) return

        busy = true
        error = ""

        BackendApi.generateAiSong(
    jsonBody = body.toString(),
    clientRequestId = requestId
) { response ->

            busy = false

            try {
                val json = JSONObject(response)
                val state = json.optString(
                    "status",
                    "unknown"
                ).lowercase()

                status = when (state) {
                    "succeeded",
                    "success",
                    "completed" ->
                        "Song generated successfully"

                    "queued",
                    "starting",
                    "processing",
                    "running" ->
                        "Song generation: $state"

                    "failed" -> "Generation failed"

                    "cancelled",
                    "canceled" ->
                        "Generation cancelled"

                    else -> "Generation status: $state"
                }

                audioUrl = json.optString(
                    "audioUrl",
                    json.optString("audio_url", "")
                )

                if (
                    state == "failed" ||
                    state == "cancelled" ||
                    state == "canceled"
                ) {
                    error = json.optString(
                        "error",
                        json.optString("message", status)
                    )
                }
            } catch (_: Exception) {
                error = "Status response पढ़ा नहीं जा सका।"
            }
        }
    }

    LaunchedEffect(Unit) {
        BackendApi.get(
            "/api/ai/song/config",
            ::readConfig
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SongBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = onBack) {
                Text("‹ Home", color = SongPurple)
            }

            Text(
                "DJ GYAN SINGH",
                color = SongGold,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            "AI Song Generator",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Original songs, vocals और instrumental music बनाएं।",
            color = Color.LightGray
        )

        Card(
            colors = CardDefaults.cardColors(
                containerColor = SongPanel
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    if (!configLoaded) {
                        "Server provider जाँचा जा रहा है…"
                    } else if (configured) {
                        "Provider: $providerName"
                    } else {
                        "AI Song Provider उपलब्ध नहीं है"
                    },
                    color = if (configured) {
                        SongGold
                    } else {
                        Color(0xFFFFB4AB)
                    },
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    if (configured) {
                        "Server-controlled cost: $creditCost credits · अधिकतम ${maxDuration}s"
                    } else {
                        "Backend पर AI provider configure होने तक Generate बंद रहेगा।"
                    },
                    color = Color.LightGray,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Song title (optional)") },
            singleLine = true
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Song description / prompt") },
            placeholder = {
                Text("Energetic Haryanvi DJ wedding song with dhol…")
            },
            minLines = 3
        )

        OutlinedTextField(
            value = lyrics,
            onValueChange = { lyrics = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Lyrics (optional)") },
            placeholder = {
                Text("अपने original lyrics लिखें…")
            },
            minLines = 3
        )

        SongChoiceField(
            "Language",
            language,
            listOf(
                "hi" to "Hindi",
                "bgc" to "Haryanvi",
                "pa" to "Punjabi",
                "en" to "English",
                "bho" to "Bhojpuri",
                "mr" to "Marathi",
                "ur" to "Urdu"
            )
        ) { language = it }

        SongChoiceField(
            "Mode",
            genre,
            listOf(
                "bollywood_original" to "Bollywood Original",
                "desi_dj" to "Desi DJ",
                "pop" to "Pop",
                "lofi" to "Lo-fi",
                "devotional" to "Devotional",
                "folk" to "Folk"
            )
        ) { genre = it }

        SongChoiceField(
            "Mood",
            mood,
            listOf(
                "energetic" to "Energetic",
                "romantic" to "Romantic",
                "emotional" to "Emotional",
                "happy" to "Happy",
                "devotional" to "Devotional",
                "chill" to "Chill"
            )
        ) { mood = it }

        SongChoiceField(
            "Vocal",
            vocalType,
            listOf(
                "male" to "Male",
                "female" to "Female",
                "duet" to "Duet",
                "none" to "Instrumental"
            )
        ) { vocalType = it }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = bpmText,
                onValueChange = {
                    bpmText = it.filter(Char::isDigit).take(3)
                },
                modifier = Modifier.weight(1f),
                label = { Text("BPM") },
                singleLine = true
            )

            OutlinedTextField(
                value = durationText,
                onValueChange = {
                    durationText = it.filter(Char::isDigit).take(3)
                },
                modifier = Modifier.weight(1f),
                label = { Text("Duration (sec)") },
                singleLine = true
            )
        }

        SongChoiceField(
            "Output format",
            format,
            listOf(
                "mp3" to "MP3",
                "wav" to "WAV"
            )
        ) { format = it }

        Button(
            onClick = {
                val duration = durationText.toIntOrNull()
                    ?.coerceIn(15, maxDuration) ?: 60

                val bpm = bpmText.toIntOrNull()
                    ?.coerceIn(40, 240) ?: 110

                val requestId = UUID.randomUUID().toString()

                val body = JSONObject().apply {
                    put("clientRequestId", requestId)
                    put("title", title.trim())
                    put(
                        "mode",
                        if (lyrics.isNotBlank()) {
                            "lyrics_to_song"
                        } else if (vocalType == "none") {
                            "instrumental"
                        } else {
                            "text_to_song"
                        }
                    )
                    put("prompt", prompt.trim())
                    put("lyrics", lyrics.trim())
                    put("language", language)
                    put("multilingual", false)
                    put("genre", genre)
                    put("mood", mood)
                    put("vocalType", vocalType)
                    put("bpm", bpm)
                    put("durationSec", duration)
                    put("format", format)
                    put("instruments", JSONArray())
                    put("originalitySafeguard", true)
                }

                busy = true
                error = ""
                audioUrl = ""
                jobId = ""
                status = "Submitting song request…"

                BackendApi.postJson(
                    "/api/ai/song/generate",
                    body.toString()
                ) { response ->

                    busy = false

                    try {
                        val json = JSONObject(response)

                        val id = json.optString(
                            "jobId",
                            json.optString("id", "")
                        )

                        jobId = id

                        val state = json.optString(
                            "status",
                            "queued"
                        )

                        audioUrl = json.optString(
                            "audioUrl",
                            json.optString("audio_url", "")
                        )

                        status = if (id.isNotBlank()) {
                            "Song job submitted: $state"
                        } else {
                            json.optString(
                                "message",
                                "Request received"
                            )
                        }

                        if (
                            json.has("success") &&
                            !json.optBoolean("success")
                        ) {
                            error = json.optString(
                                "error",
                                json.optString(
                                    "message",
                                    "Song request failed"
                                )
                            )
                        } else if (
                            id.isBlank() && audioUrl.isBlank()
                        ) {
                            error = json.optString(
                                "error",
                                "Server response में jobId नहीं मिला।"
                            )
                        }
                    } catch (_: Exception) {
                        error = "Song API response पढ़ा नहीं जा सका।"
                        status = "Request failed"
                    }
                }
            },
            enabled = configured &&
                configLoaded &&
                !busy &&
                prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SongPurple
            )
        ) {
            Text("Generate Original Song")
        }

        if (busy) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(color = SongGold)
                Text(status, color = Color.White)
            }
        } else {
            Text(status, color = Color.White)
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = Color(0xFFFFB4AB)
            )
        }

        if (jobId.isNotBlank()) {
            Button(
                onClick = ::refreshStatus,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SongPanel
                )
            ) {
                Text(
                    "Refresh Generation Status",
                    color = SongGold
                )
            }
        }

        if (audioUrl.startsWith("https://")) {
            Button(
                onClick = {
                    val uri = Uri.parse(audioUrl)
                    val intent = Intent(
                        Intent.ACTION_VIEW,
                        uri
                    ).setDataAndType(uri, "audio/*")

                    runCatching {
                        context.startActivity(intent)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SongPurple
                )
            ) {
                Text("Open / Play Generated Song")
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongChoiceField(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    val selectedLabel = options
        .firstOrNull { it.first == selected }
        ?.second ?: selected

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            expanded = !expanded
        }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            }
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelected(value)
                        expanded = false
                    }
                )
            }
        }
    }
}
