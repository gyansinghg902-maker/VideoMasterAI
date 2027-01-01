
package com.djgyansingh.videomasterai.ui.screens

import android.media.MediaPlayer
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
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val SongPurple = Color(0xFF8B5CF6)
private val SongGold = Color(0xFFD6B66A)
private val SongBackground = Color(0xFF100B1D)
private val SongPanel = Color(0xFF211832)

private const val POLL_INTERVAL_MS = 5000L

private fun isTerminalSongStatus(status: String): Boolean {
    return status.lowercase() in setOf(
        "succeeded",
        "success",
        "completed",
        "failed",
        "cancelled",
        "canceled"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISongStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    var prompt by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }

    var language by remember { mutableStateOf("hi") }
    var genre by remember { mutableStateOf("desi_dj") }
    var mood by remember { mutableStateOf("energetic") }
    var vocalType by remember { mutableStateOf("male") }

    var maleVocalStyle by remember { mutableStateOf("powerful") }
    var femaleVocalStyle by remember { mutableStateOf("melodic") }
    var duetStructure by remember { mutableStateOf("alternating") }
    var vocalDirection by remember { mutableStateOf("natural") }
    var arrangement by remember { mutableStateOf("full_band") }

    var autoGenerateLyrics by remember { mutableStateOf(true) }
    var bpmText by remember { mutableStateOf("110") }
    var durationText by remember { mutableStateOf("60") }
    var format by remember { mutableStateOf("mp3") }

    var configured by remember { mutableStateOf(false) }
    var configLoaded by remember { mutableStateOf(false) }
    var providerName by remember {
        mutableStateOf("Checking server provider…")
    }
    var creditCost by remember { mutableStateOf(2) }
    var maxDuration by remember { mutableStateOf(180) }

    var busy by remember { mutableStateOf(false) }
    var lyricsBusy by remember { mutableStateOf(false) }
    var polling by remember { mutableStateOf(false) }

    var jobId by remember { mutableStateOf("") }
    var audioUrl by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Ready") }
    var error by remember { mutableStateOf("") }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var audioPrepared by remember { mutableStateOf(false) }
    var audioPlaying by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf("") }

    fun readConfig(response: String) {
        try {
            val json = JSONObject(response)

            configured = json.optBoolean("configured", false)
            providerName = json.optString(
                "providerName",
                "AI music provider"
            )
            creditCost = json.optInt("creditCost", 2).coerceAtLeast(0)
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

    fun readSongStatus(response: String) {
        try {
            val json = JSONObject(response)

            val state = json.optString(
                "status",
                "unknown"
            ).lowercase()

            status = when (state) {
                "succeeded", "success", "completed" ->
                    "Song generated successfully"

                "queued", "starting", "processing", "running" ->
                    "Song generation: $state"

                "failed" -> "Generation failed"

                "cancelled", "canceled" ->
                    "Generation cancelled"

                else -> "Generation status: $state"
            }

            val returnedAudio = json.optString(
                "audioUrl",
                json.optString("audio_url", "")
            )

            if (returnedAudio.startsWith("https://")) {
                audioUrl = returnedAudio
            }

            if (state == "failed" ||
                state == "cancelled" ||
                state == "canceled"
            ) {
                error = json.optString(
                    "error",
                    json.optString("message", status)
                )
            } else if (state == "succeeded" ||
                state == "success" ||
                state == "completed"
            ) {
                if (audioUrl.isBlank()) {
                    error = "Generation complete, लेकिन audio URL नहीं मिला।"
                } else {
                    error = ""
                }
            }
        } catch (_: Exception) {
            error = "Status response पढ़ा नहीं जा सका।"
        }
    }

    fun refreshStatus() {
        if (jobId.isBlank() || busy) return

        busy = true
        error = ""

        BackendApi.getAiSongStatus(jobId) { response ->
            readSongStatus(response)
            busy = false
        }
    }

    // Load provider configuration.
    LaunchedEffect(Unit) {
        BackendApi.getAiSongConfig(::readConfig)
    }

    // Automatic status polling every five seconds.
    LaunchedEffect(jobId) {
        if (jobId.isBlank()) return@LaunchedEffect

        polling = true

        try {
            while (true) {
                delay(POLL_INTERVAL_MS)

                if (isTerminalSongStatus(status)) {
                    break
                }

                BackendApi.getAiSongStatus(jobId) { response ->
                    readSongStatus(response)
                }
            }
        } finally {
            polling = false
        }
    }

    // Release audio resources when the screen or URL changes.
    DisposableEffect(audioUrl) {
        audioPrepared = false
        audioPlaying = false
        audioError = ""

        player?.release()
        player = null

        if (audioUrl.startsWith("https://")) {
            try {
                val mediaPlayer = MediaPlayer()
                player = mediaPlayer

                mediaPlayer.setOnPreparedListener {
                    audioPrepared = true
                    audioError = ""
                }

                mediaPlayer.setOnCompletionListener {
                    audioPlaying = false
                }

                mediaPlayer.setOnErrorListener { _, _, _ ->
                    audioPlaying = false
                    audioPrepared = false
                    audioError = "Audio preview चल नहीं सका।"
                    true
                }

                mediaPlayer.setDataSource(
                    context,
                    Uri.parse(audioUrl)
                )
                mediaPlayer.prepareAsync()
            } catch (e: Exception) {
                audioError = "Audio player error: ${e.message}"
            }
        }

        onDispose {
            player?.release()
            player = null
        }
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
            "AI Song Studio",
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Text(
            "Original Lyrics, Vocals और Music Generator",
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
                    color = if (configured) SongGold
                    else Color(0xFFFFB4AB),
                    fontWeight = FontWeight.SemiBold
                )

                Text(
                    if (configured) {
                        "Cost: $creditCost credits · Maximum ${maxDuration}s"
                    } else {
                        "Backend provider configure होने तक Generate बंद रहेगा।"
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
            label = { Text("Song title") },
            singleLine = true
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Song description / Prompt") },
            placeholder = {
                Text("हरियाणवी DJ शादी का गाना, ढोल और दमदार बीट…")
            },
            minLines = 3
        )

        // Lyrics Generator
        Text(
            "Lyrics Generator",
            color = SongGold,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = lyrics,
            onValueChange = { lyrics = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("अपने Lyrics लिखें या Generate करें") },
            placeholder = {
                Text("यहाँ अपने original lyrics लिखें…")
            },
            minLines = 4
        )

        Button(
            onClick = {
                val lyricsRequest = JSONObject().apply {
                    put("language", language)
                    put("prompt", prompt.trim())
                    put("genre", genre)
                    put("mood", mood)
                    put("vocalType", vocalType)
                    put("maleVocalStyle", maleVocalStyle)
                    put("femaleVocalStyle", femaleVocalStyle)
                    put("duetStructure", duetStructure)
                    put("vocalDirection", vocalDirection)
                    put("autoGenerateLyrics", true)
                }

                lyricsBusy = true
                error = ""
                status = "Generating original lyrics…"

                BackendApi.generateAiLyrics(
                    lyricsRequest.toString()
                ) { response ->
                    lyricsBusy = false

                    try {
                        val json = JSONObject(response)
                        val generated = json.optString(
                            "lyrics",
                            json.optString("text", "")
                        )

                        if (generated.isNotBlank()) {
                            lyrics = generated
                            status = "Lyrics generated successfully"
                        } else {
                            error = json.optString(
                                "error",
                                json.optString(
                                    "message",
                                    "Lyrics response में lyrics नहीं मिले।"
                                )
                            )
                        }
                    } catch (_: Exception) {
                        error = "Lyrics API response पढ़ा नहीं जा सका।"
                    }
                }
            },
            enabled = configured &&
                configLoaded &&
                !lyricsBusy &&
                !busy &&
                prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SongPanel
            )
        ) {
            if (lyricsBusy) {
                CircularProgressIndicator(
                    color = SongGold,
                    modifier = Modifier.height(20.dp)
                )
            } else {
                Text("Generate Original Lyrics", color = SongGold)
            }
        }

        // Language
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

        // Genre
        SongChoiceField(
            "Music Genre",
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

        // Mood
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

        // Male / Female / Duet / Instrumental
        SongChoiceField(
            "Vocal Type",
            vocalType,
            listOf(
                "male" to "Male Vocal",
                "female" to "Female Vocal",
                "duet" to "Male + Female Duet",
                "none" to "Instrumental Only"
            )
        ) { vocalType = it }

        if (vocalType == "male" || vocalType == "duet") {
            SongChoiceField(
                "Male Vocal Style",
                maleVocalStyle,
                listOf(
                    "powerful" to "Powerful",
                    "soft" to "Soft",
                    "romantic" to "Romantic",
                    "folk" to "Desi Folk",
                    "energetic" to "Energetic"
                )
            ) { maleVocalStyle = it }
        }

        if (vocalType == "female" || vocalType == "duet") {
            SongChoiceField(
                "Female Vocal Style",
                femaleVocalStyle,
                listOf(
                    "melodic" to "Melodic",
                    "powerful" to "Powerful",
                    "soft" to "Soft",
                    "folk" to "Desi Folk",
                    "energetic" to "Energetic"
                )
            ) { femaleVocalStyle = it }
        }

        if (vocalType == "duet") {
            SongChoiceField(
                "Duet Structure",
                duetStructure,
                listOf(
                    "alternating" to "Male / Female Alternating",
                    "call_response" to "Call and Response",
                    "chorus_together" to "Together in Chorus",
                    "verse_chorus" to "Separate Verses, Shared Chorus"
                )
            ) { duetStructure = it }
        }

        if (vocalType != "none") {
            SongChoiceField(
                "Vocal Direction",
                vocalDirection,
                listOf(
                    "natural" to "Natural",
                    "studio" to "Studio Quality",
                    "folk" to "Desi Folk Style",
                    "dj" to "DJ Performance"
                )
            ) { vocalDirection = it }
        }

        SongChoiceField(
            "Arrangement",
            arrangement,
            listOf(
                "full_band" to "Full Music Arrangement",
                "acoustic" to "Acoustic",
                "electronic" to "Electronic",
                "dhol" to "Desi Dhol",
                "minimal" to "Minimal"
            )
        ) { arrangement = it }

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
            "Output Format",
            format,
            listOf(
                "mp3" to "MP3",
                "wav" to "WAV"
            )
        ) { format = it }

        // Generate Song
        Button(
            onClick = {
                val duration = durationText.toIntOrNull()
                    ?.coerceIn(15, maxDuration) ?: 60

                val bpm = bpmText.toIntOrNull()
                    ?.coerceIn(40, 240) ?: 110

                val requestId = UUID.randomUUID().toString()

                val selectedMode = when {
                    vocalType == "none" -> "instrumental"
                    lyrics.isNotBlank() -> "lyrics_to_song"
                    autoGenerateLyrics -> "text_to_song"
                    else -> "text_to_song"
                }

                val body = JSONObject().apply {
                    put("clientRequestId", requestId)
                    put("title", title.trim())
                    put("mode", selectedMode)
                    put("prompt", prompt.trim())
                    put("lyrics", lyrics.trim())
                    put("language", language)
                    put("multilingual", false)
                    put("genre", genre)
                    put("mood", mood)
                    put("vocalType", vocalType)
                    put("maleVocalStyle", maleVocalStyle)
                    put("femaleVocalStyle", femaleVocalStyle)
                    put("duetStructure", duetStructure)
                    put("vocalDirection", vocalDirection)
                    put("arrangement", arrangement)
                    put("autoGenerateLyrics", autoGenerateLyrics)
                    put(
                        "hindiPronunciationHint",
                        if (language == "hi" || language == "bgc") {
                            "Use natural Hindi/Haryanvi pronunciation."
                        } else {
                            ""
                        }
                    )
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

                BackendApi.generateAiSong(
                    jsonBody = body.toString(),
                    clientRequestId = requestId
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
                        ).lowercase()

                        val returnedAudio = json.optString(
                            "audioUrl",
                            json.optString("audio_url", "")
                        )

                        if (returnedAudio.startsWith("https://")) {
                            audioUrl = returnedAudio
                        }

                        status = if (id.isNotBlank()) {
                            "Song job submitted: $state"
                        } else {
                            json.optString(
                                "message",
                                "Request received"
                            )
                        }

                        if (json.has("success") &&
                            !json.optBoolean("success")
                        ) {
                            error = json.optString(
                                "error",
                                json.optString(
                                    "message",
                                    "Song request failed"
                                )
                            )
                        } else if (id.isBlank() && audioUrl.isBlank()) {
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
                !lyricsBusy &&
                prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SongPurple
            )
        ) {
            Text("Generate Original Song")
        }

        // Generation status
        Card(
            colors = CardDefaults.cardColors(
                containerColor = SongPanel
            ),
            shape = RoundedCornerShape(14.dp)
        ) {
            Column(
                Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Generation Status",
                    color = SongGold,
                    fontWeight = FontWeight.Bold
                )

                Text(status, color = Color.White)

                if (busy || polling || lyricsBusy) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SongGold,
                            modifier = Modifier.height(22.dp)
                        )
                        Text(
                            if (polling) "Automatic status checking…"
                            else "Please wait…",
                            color = Color.LightGray
                        )
                    }
                }

                if (jobId.isNotBlank()) {
                    Text(
                        "Job ID: $jobId",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Button(
                        onClick = ::refreshStatus,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SongPurple
                        )
                    ) {
                        Text("Refresh Status Now")
                    }
                }
            }
        }

        if (error.isNotBlank()) {
            Text(
                error,
                color = Color(0xFFFFB4AB)
            )
        }

        // In-app Audio Preview
        if (audioUrl.startsWith("https://")) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = SongPanel
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Audio Preview",
                        color = SongGold,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Generated song",
                        color = Color.White
                    )

                    if (!audioPrepared) {
                        CircularProgressIndicator(color = SongGold)
                        Text(
                            "Audio तैयार हो रहा है…",
                            color = Color.LightGray
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    runCatching {
                                        player?.start()
                                        audioPlaying = true
                                    }.onFailure {
                                        audioError = it.message
                                            ?: "Playback error"
                                    }
                                },
                                enabled = !audioPlaying,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SongPurple
                                )
                            ) {
                                Text("Play")
                            }

                            Button(
                                onClick = {
                                    runCatching {
                                        player?.pause()
                                        audioPlaying = false
                                    }.onFailure {
                                        audioError = it.message
                                            ?: "Pause error"
                                    }
                                },
                                enabled = audioPlaying,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SongPurple
                                )
                            ) {
                                Text("Pause")
                            }
                        }
                    }

                    if (audioError.isNotBlank()) {
                        Text(
                            audioError,
                            color = Color(0xFFFFB4AB)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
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
    var expanded by remember { mutableStateOf(false) }

    val selectedLabel = options
        .firstOrNull { it.first == selected }
        ?.second ?: selected

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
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
            onDismissRequest = { expanded = false }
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
