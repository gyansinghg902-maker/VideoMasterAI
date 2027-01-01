
package com.djgyansingh.videomasterai.ui.screens

import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

private const val SONG_POLL_INTERVAL = 5000L

private fun terminalSongStatus(value: String): Boolean =
    value.lowercase() in setOf(
        "succeeded", "success", "completed",
        "failed", "cancelled", "canceled"
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISongStudioScreen(onBack: () -> Unit) {

    val context = LocalContext.current

    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }

    var language by remember { mutableStateOf("hi") }
    var genre by remember { mutableStateOf("desi_dj") }
    var mood by remember { mutableStateOf("energetic") }
    var vocalType by remember { mutableStateOf("male") }

    var maleVocalStyle by remember {
        mutableStateOf("male_powerful_bollywood")
    }

    var femaleVocalStyle by remember {
        mutableStateOf("female_melodic")
    }

    var duetStructure by remember {
        mutableStateOf("alternating_verses")
    }

    var vocalDirection by remember {
        mutableStateOf("Natural studio-quality singing with clear regional pronunciation")
    }

    var arrangement by remember {
        mutableStateOf("full_bollywood_orchestra")
    }

    var autoGenerateLyrics by remember { mutableStateOf(true) }

    var bpmText by remember { mutableStateOf("110") }
    var durationText by remember { mutableStateOf("60") }
    var format by remember { mutableStateOf("mp3") }

    var configured by remember { mutableStateOf(false) }
    var configLoaded by remember { mutableStateOf(false) }
    var providerName by remember { mutableStateOf("Checking provider...") }

    var creditCost by remember { mutableIntStateOf(2) }
    var maxDuration by remember { mutableIntStateOf(180) }

    var busy by remember { mutableStateOf(false) }
    var lyricsBusy by remember { mutableStateOf(false) }
    var statusBusy by remember { mutableStateOf(false) }

    var jobId by remember { mutableStateOf("") }
    var audioUrl by remember { mutableStateOf("") }

    var status by remember { mutableStateOf("Ready") }
    var error by remember { mutableStateOf("") }

    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var audioPrepared by remember { mutableStateOf(false) }
    var audioPlaying by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf("") }

    // ------------------------------------------------
    // Configuration
    // ------------------------------------------------

    fun readConfig(response: String) {
        try {
            val json = JSONObject(response)

            if (json.has("success") &&
                !json.optBoolean("success", true)
            ) {
                configured = false
                error = json.optString(
                    "error",
                    "Provider configuration failed"
                )
                return
            }

            configured = json.optBoolean("configured", false)

            providerName = json.optString(
                "providerName",
                "AI Music Provider"
            )

            creditCost = json.optInt("creditCost", 2)
                .coerceAtLeast(0)

            maxDuration = json.optInt(
                "maxDurationSec", 180
            ).coerceIn(15, 600)

            status = json.optString(
                "message",
                if (configured) "Provider ready"
                else "Provider unavailable"
            )

            error = if (configured) "" else status

        } catch (_: Exception) {
            configured = false
            error = "Provider configuration response invalid"
        } finally {
            configLoaded = true
        }
    }

    LaunchedEffect(Unit) {
        BackendApi.getAiSongConfig(::readConfig)
    }

    // ------------------------------------------------
    // Status response
    // ------------------------------------------------

    fun readSongStatus(response: String) {
        try {
            val json = JSONObject(response)

            if (json.has("success") &&
                !json.optBoolean("success", true)
            ) {
                error = json.optString(
                    "error",
                    json.optString("message", "Status request failed")
                )
                return
            }

            val state = json.optString(
                "status", "unknown"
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

            val returnedUrl = json.optString(
                "audioUrl",
                json.optString("audio_url", "")
            )

            if (returnedUrl.startsWith("https://")) {
                audioUrl = returnedUrl
            }

            when (state) {
                "failed", "cancelled", "canceled" -> {
                    error = json.optString(
                        "error",
                        json.optString("message", status)
                    )
                }

                "succeeded", "success", "completed" -> {
                    error = if (audioUrl.isBlank()) {
                        "Song complete, but valid audio URL was not returned."
                    } else {
                        ""
                    }
                }

                else -> error = ""
            }

        } catch (_: Exception) {
            error = "Invalid song status response"
        }
    }

    // ------------------------------------------------
    // Manual status refresh
    // ------------------------------------------------

    fun refreshStatus() {
        if (jobId.isBlank() || statusBusy || busy) return

        statusBusy = true

        BackendApi.getAiSongStatus(jobId) { response ->
            readSongStatus(response)
            statusBusy = false
        }
    }

    // ------------------------------------------------
    // Automatic status polling
    // ------------------------------------------------

    LaunchedEffect(jobId) {
        if (jobId.isBlank()) return@LaunchedEffect

        while (true) {
            delay(SONG_POLL_INTERVAL)

            if (terminalSongStatus(status)) {
                break
            }

            if (!statusBusy && !busy) {
                statusBusy = true

                BackendApi.getAiSongStatus(jobId) { response ->
                    readSongStatus(response)
                    statusBusy = false
                }
            }
        }
    }

    // ------------------------------------------------
    // Audio player lifecycle
    // ------------------------------------------------

    DisposableEffect(audioUrl) {
        audioPrepared = false
        audioPlaying = false
        audioError = ""

        var media: MediaPlayer? = null

        if (audioUrl.startsWith("https://")) {
            try {
                media = MediaPlayer()
                player = media

                media.setOnPreparedListener {
                    audioPrepared = true
                    audioError = ""
                }

                media.setOnCompletionListener {
                    audioPlaying = false
                }

                media.setOnErrorListener { _, _, _ ->
                    audioPlaying = false
                    audioPrepared = false
                    audioError = "Audio playback failed"
                    true
                }

                media.setDataSource(
                    context,
                    Uri.parse(audioUrl)
                )

                media.prepareAsync()

            } catch (e: Exception) {
                audioError = e.message ?: "Audio player error"
            }
        }

        onDispose {
            runCatching {
                media?.release()
            }
            if (player === media) player = null
            audioPrepared = false
            audioPlaying = false
        }
    }

    // ------------------------------------------------
    // Song submission
    // ------------------------------------------------

    fun submitSong(finalLyrics: String) {

        if (busy) return

        val duration = (
            durationText.toIntOrNull() ?: 60
        ).coerceIn(15, maxDuration)

        val bpm = (
            bpmText.toIntOrNull() ?: 110
        ).coerceIn(40, 240)

        val requestId = UUID.randomUUID().toString()

        val selectedMode = when {
            vocalType == "none" -> "instrumental"
            finalLyrics.isNotBlank() -> "lyrics_to_song"
            else -> "text_to_song"
        }

        val body = JSONObject().apply {

            put("clientRequestId", requestId)
            put("title", title.trim())
            put("mode", selectedMode)

            put("prompt", prompt.trim())
            put("lyrics", finalLyrics)

            put("language", language)
            put("multilingual", false)

            put("genre", genre)
            put("mood", mood)
            put("vocalType", vocalType)

            put(
                "maleVocalStyle",
                if (vocalType == "male" || vocalType == "duet")
                    maleVocalStyle else ""
            )

            put(
                "femaleVocalStyle",
                if (vocalType == "female" || vocalType == "duet")
                    femaleVocalStyle else ""
            )

            put(
                "duetStructure",
                if (vocalType == "duet")
                    duetStructure else ""
            )

            put("vocalDirection", vocalDirection)
            put("arrangement", arrangement)

            put("autoGenerateLyrics", autoGenerateLyrics)

            put(
                "hindiPronunciationHint",
                language == "hi" || language == "bgc"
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
        status = "Submitting song request..."

        BackendApi.generateAiSong(
            jsonBody = body.toString(),
            clientRequestId = requestId
        ) { response ->

            busy = false

            try {
                val json = JSONObject(response)

                if (json.has("success") &&
                    !json.optBoolean("success", true)
                ) {
                    error = json.optString(
                        "error",
                        json.optString("message", "Song generation failed")
                    )
                    status = "Request failed"
                    return@generateAiSong
                }

                val id = json.optString(
                    "jobId",
                    json.optString("id", "")
                )

                val state = json.optString(
                    "status", "queued"
                ).lowercase()

                jobId = id

                val returnedUrl = json.optString(
                    "audioUrl",
                    json.optString("audio_url", "")
                )

                if (returnedUrl.startsWith("https://")) {
                    audioUrl = returnedUrl
                }

                status = when {
                    id.isNotBlank() ->
                        "Song job submitted: $state"

                    audioUrl.isNotBlank() ->
                        "Song generated successfully"

                    else -> "Invalid generation response"
                }

                if (id.isBlank() && audioUrl.isBlank()) {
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
    }

    // ------------------------------------------------
    // Generate lyrics separately
    // ------------------------------------------------

    fun generateLyrics() {

        if (lyricsBusy || busy) return

        val request = JSONObject().apply {
            put("language", language)
            put("prompt", prompt.trim())
            put("genre", genre)
            put("mood", mood)
            put("vocalType", vocalType)

            put("maleVocalStyle", maleVocalStyle)
            put("femaleVocalStyle", femaleVocalStyle)
            put("duetStructure", duetStructure)

            put("vocalDirection", vocalDirection)
            put("arrangement", arrangement)

            put("autoGenerateLyrics", true)
            put(
                "hindiPronunciationHint",
                language == "hi" || language == "bgc"
            )
        }

        lyricsBusy = true
        error = ""
        status = "Generating original lyrics..."

        BackendApi.generateAiLyrics(
            request.toString()
        ) { response ->

            lyricsBusy = false

            try {
                val json = JSONObject(response)

                val generated = json.optString(
                    "lyrics",
                    json.optString("text", "")
                )

                if (json.has("success") &&
                    !json.optBoolean("success", true)
                ) {
                    error = json.optString(
                        "error", "Lyrics generation failed"
                    )
                } else if (generated.isNotBlank()) {
                    lyrics = generated
                    status = "Original lyrics generated"
                } else {
                    error = json.optString(
                        "error",
                        "Lyrics response में lyrics नहीं मिले।"
                    )
                }

            } catch (_: Exception) {
                error = "Lyrics API response invalid"
            }
        }
    }

    // ------------------------------------------------
    // Main UI
    // ------------------------------------------------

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
            "Original Lyrics • Vocals • Music Generation",
            color = Color.LightGray
        )

        // Provider card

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
                    when {
                        !configLoaded -> "Checking provider..."
                        configured -> "Provider: $providerName"
                        else -> "AI Song Provider unavailable"
                    },
                    color = if (configured) SongGold
                    else Color(0xFFFFB4AB),
                    fontWeight = FontWeight.Bold
                )

                Text(
                    if (configured) {
                        "Cost: $creditCost credits • Maximum ${maxDuration}s"
                    } else {
                        "Server AI provider configuration required."
                    },
                    color = Color.LightGray
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Song Title") },
            singleLine = true
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Song Description / Prompt") },
            placeholder = {
                Text("हरियाणवी DJ शादी का गाना, ढोल और दमदार बीट...")
            },
            minLines = 3
        )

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
                "ur" to "Urdu",
                "raj" to "Rajasthani"
            )
        ) { language = it }

        // Lyrics

        Text(
            "Lyrics Generator",
            color = SongGold,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = lyrics,
            onValueChange = { lyrics = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Original Lyrics") },
            placeholder = {
                Text("अपने गीत के बोल लिखें...")
            },
            minLines = 5
        )

        Button(
            onClick = ::generateLyrics,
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
                    modifier = Modifier.size(20.dp),
                    color = SongGold
                )
            } else {
                Text("Generate Original Lyrics", color = SongGold)
            }
        }

        // Auto lyrics option

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Checkbox(
                checked = autoGenerateLyrics,
                onCheckedChange = { autoGenerateLyrics = it },
                enabled = !busy
            )

            Text(
                "Automatic Lyrics Generation",
                color = Color.White,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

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

        // Vocal Type

        Text(
            "Vocal Studio",
            color = SongGold,
            fontWeight = FontWeight.Bold
        )

        SongChoiceField(
            "Vocal Type",
            vocalType,
            listOf(
                "male" to "Male Vocal",
                "female" to "Female Vocal",
                "duet" to "Male + Female Duet",
                "none" to "Instrumental"
            )
        ) { vocalType = it }

        if (vocalType == "male" || vocalType == "duet") {
            SongChoiceField(
                "Male Vocal Style",
                maleVocalStyle,
                listOf(
                    "male_romantic" to "Romantic",
                    "male_powerful_bollywood" to "Powerful Bollywood",
                    "male_deep_ghazal" to "Deep Ghazal",
                    "male_punjabi_folk" to "Punjabi Folk",
                    "male_haryanvi_desi" to "Haryanvi Desi",
                    "male_rap_hiphop" to "Rap / Hip Hop",
                    "male_classical" to "Classical",
                    "male_devotional" to "Devotional"
                )
            ) { maleVocalStyle = it }
        }

        if (vocalType == "female" || vocalType == "duet") {
            SongChoiceField(
                "Female Vocal Style",
                femaleVocalStyle,
                listOf(
                    "female_melodic" to "Melodic",
                    "female_soulful_bollywood" to "Soulful Bollywood",
                    "female_emotional" to "Emotional",
                    "female_classical" to "Classical",
                    "female_energetic_pop" to "Energetic Pop",
                    "female_punjabi_folk" to "Punjabi Folk",
                    "female_devotional" to "Devotional",
                    "female_soft_lofi" to "Soft Lo-fi"
                )
            ) { femaleVocalStyle = it }
        }

        if (vocalType == "duet") {
            SongChoiceField(
                "Duet Structure",
                duetStructure,
                listOf(
                    "alternating_verses" to "Alternating Verses",
                    "call_and_response" to "Call and Response",
                    "male_lead_female_harmony" to "Male Lead / Female Harmony",
                    "female_lead_male_harmony" to "Female Lead / Male Harmony",
                    "combined_chorus_heavy" to "Combined Duet Chorus"
                )
            ) { duetStructure = it }
        }

        if (vocalType != "none") {
            SongChoiceField(
                "Vocal Direction",
                vocalDirection,
                listOf(
                    "Natural studio-quality singing with clear regional pronunciation" to "Natural Studio",
                    "Powerful expressive cinematic vocal performance" to "Powerful",
                    "Authentic regional folk singing pronunciation" to "Desi Folk",
                    "Energetic DJ performance with rhythmic vocals" to "DJ Performance"
                )
            ) { vocalDirection = it }
        }

        SongChoiceField(
            "Arrangement",
            arrangement,
            listOf(
                "full_bollywood_orchestra" to "Full Bollywood Orchestra",
                "acoustic_unplugged" to "Acoustic Unplugged",
                "modern_pop_electro" to "Modern Pop Electro",
                "desi_dhol_dj" to "Desi Dhol DJ",
                "classical_semi_classical" to "Classical",
                "cinematic_epic" to "Cinematic Epic",
                "lofi_chill" to "Lo-fi Chill",
                "devotional_temple" to "Devotional Temple"
            )
        ) { arrangement = it }

        // BPM / Duration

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

        // Generate

        Button(
            onClick = {
                if (autoGenerateLyrics && lyrics.isBlank() && vocalType != "none") {
                    lyricsBusy = true
                    error = ""
                    status = "Generating lyrics before song..."

                    val request = JSONObject().apply {
                        put("language", language)
                        put("prompt", prompt.trim())
                        put("genre", genre)
                        put("mood", mood)
                        put("vocalType", vocalType)
                        put("maleVocalStyle", maleVocalStyle)
                        put("femaleVocalStyle", femaleVocalStyle)
                        put("duetStructure", duetStructure)
                        put("vocalDirection", vocalDirection)
                        put("arrangement", arrangement)
                        put("autoGenerateLyrics", true)
                        put(
                            "hindiPronunciationHint",
                            language == "hi" || language == "bgc"
                        )
                    }

                    BackendApi.generateAiLyrics(
                        request.toString()
                    ) { response ->
                        lyricsBusy = false

                        try {
                            val json = JSONObject(response)
                            val generated = json.optString(
                                "lyrics",
                                json.optString("text", "")
                            )

                            if (generated.isBlank() ||
                                (json.has("success") &&
                                    !json.optBoolean("success", true))
                            ) {
                                error = json.optString(
                                    "error",
                                    "Automatic lyrics generation failed"
                                )
                                status = "Lyrics generation failed"
                            } else {
                                lyrics = generated
                                submitSong(generated)
                            }

                        } catch (_: Exception) {
                            error = "Lyrics API response invalid"
                        }
                    }
                } else {
                    submitSong(lyrics.trim())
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
            Text(
                "Generate Original Song",
                color = Color.White
            )
        }

        // Status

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

                if (busy || lyricsBusy || statusBusy) {
                    CircularProgressIndicator(
                        color = SongGold,
                        modifier = Modifier.size(24.dp)
                    )
                }

                if (jobId.isNotBlank()) {
                    Text(
                        "Job ID: $jobId",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Button(
                        onClick = ::refreshStatus,
                        enabled = !statusBusy && !busy,
                        modifier = Modifier.fillMaxWidth()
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

        // Audio Preview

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

                    if (!audioPrepared) {
                        CircularProgressIndicator(color = SongGold)

                        Text(
                            "Preparing audio...",
                            color = Color.LightGray
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    runCatching {
                                        player?.start()
                                        audioPlaying = true
                                    }.onFailure {
                                        audioError = it.message ?: "Playback error"
                                    }
                                },
                                enabled = !audioPlaying
                            ) {
                                Text("Play")
                            }

                            Button(
                                onClick = {
                                    runCatching {
                                        player?.pause()
                                        audioPlaying = false
                                    }.onFailure {
                                        audioError = it.message ?: "Pause error"
                                    }
                                },
                                enabled = audioPlaying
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

// ----------------------------------------------------
// Reusable dropdown
// ----------------------------------------------------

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
