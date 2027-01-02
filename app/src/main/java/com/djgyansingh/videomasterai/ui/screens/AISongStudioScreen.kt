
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
import androidx.compose.ui.Alignment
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

private val terminalSongStates = setOf(
    "succeeded",
    "success",
    "completed",
    "failed",
    "cancelled",
    "canceled"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AISongStudioScreen(onBack: () -> Unit) {

    val context = LocalContext.current

    // Song details
    var title by remember { mutableStateOf("") }
    var prompt by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }

    // Music settings
    var language by remember { mutableStateOf("hi") }
    var genre by remember { mutableStateOf("desi_dj") }
    var mood by remember { mutableStateOf("energetic") }
    var arrangement by remember { mutableStateOf("desi_dhol_dj") }

    // Vocal selection
    var vocalType by remember { mutableStateOf("duet") }

    var maleVocalStyle by remember {
        mutableStateOf("male_powerful_bollywood")
    }

    var femaleVocalStyle by remember {
        mutableStateOf("female_soulful_bollywood")
    }

    var duetStructure by remember {
        mutableStateOf("combined_chorus_heavy")
    }

    var vocalDirection by remember {
        mutableStateOf("Natural studio-quality Hindi/Haryanvi vocals")
    }

    // Song settings
    var autoGenerateLyrics by remember { mutableStateOf(true) }
    var bpmText by remember { mutableStateOf("110") }
    var durationText by remember { mutableStateOf("60") }
    var format by remember { mutableStateOf("mp3") }

    // Backend configuration
    var configLoaded by remember { mutableStateOf(false) }
    var configured by remember { mutableStateOf(false) }
    var providerName by remember { mutableStateOf("Checking provider...") }
    var creditCost by remember { mutableStateOf(2) }
    var maxDuration by remember { mutableStateOf(180) }

    // Request state
    var busy by remember { mutableStateOf(false) }
    var lyricsBusy by remember { mutableStateOf(false) }
    var statusRequestInFlight by remember { mutableStateOf(false) }

    var jobId by remember { mutableStateOf("") }
    var statusCode by remember { mutableStateOf("ready") }
    var songStatus by remember { mutableStateOf("Ready") }
    var audioUrl by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var polling by remember { mutableStateOf(false) }

    // Audio player
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var audioPrepared by remember { mutableStateOf(false) }
    var audioPlaying by remember { mutableStateOf(false) }
    var audioLoading by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf("") }

    // Read server configuration
    fun readConfig(response: String) {
        try {
            val json = JSONObject(response)

            configured = json.optBoolean("configured", false)

            providerName = json.optString(
                "providerName",
                "AI Music Provider"
            )

            creditCost = json.optInt(
                "creditCost",
                2
            ).coerceAtLeast(0)

            maxDuration = json.optInt(
                "maxDurationSec",
                180
            ).coerceIn(15, 600)

            songStatus = json.optString(
                "message",
                if (configured) "Provider ready"
                else "Provider not configured"
            )

            error = if (configured) "" else songStatus

        } catch (_: Exception) {
            configured = false
            songStatus = "Provider unavailable"
            error = "Invalid provider configuration response."
        }

        configLoaded = true
    }

    // Parse song status
    fun readSongStatus(response: String) {
        try {
            val json = JSONObject(response)

            val state = json.optString(
                "status",
                "unknown"
            ).trim().lowercase()

            statusCode = state

            songStatus = when (state) {
                "queued" -> "Song queued"
                "starting" -> "Starting song generation"
                "processing" -> "Song is processing"
                "running" -> "Song generation running"

                "succeeded",
                "success",
                "completed" ->
                    "Song generated successfully"

                "failed" ->
                    "Song generation failed"

                "cancelled",
                "canceled" ->
                    "Song generation cancelled"

                else ->
                    "Generation status: $state"
            }

            val returnedUrl = json.optString(
                "audioUrl",
                json.optString("audio_url", "")
            )

            if (
                returnedUrl.startsWith("https://") ||
                returnedUrl.startsWith("http://")
            ) {
                audioUrl = returnedUrl
            }

            when (state) {
                "failed", "cancelled", "canceled" -> {
                    error = json.optString(
                        "error",
                        json.optString("message", songStatus)
                    )
                }

                "succeeded", "success", "completed" -> {
                    error = if (audioUrl.isBlank()) {
                        "Song completed, but audio URL was not returned."
                    } else {
                        ""
                    }
                }

                else -> {
                    error = ""
                }
            }

        } catch (_: Exception) {
            error = response.take(500).ifBlank {
                "Unable to read status response."
            }
        }
    }

    // Manual and automatic status refresh
    fun refreshStatus() {
        if (jobId.isBlank() || statusRequestInFlight) return

        statusRequestInFlight = true

        BackendApi.getAiSongStatus(jobId) { response ->
            readSongStatus(response)
            statusRequestInFlight = false
        }
    }

    // Load configuration
    LaunchedEffect(Unit) {
        BackendApi.getAiSongConfig(::readConfig)
    }

    // Automatic polling.
    // Stop only when the actual status code becomes terminal.
    LaunchedEffect(jobId) {

        if (jobId.isBlank()) {
            polling = false
            return@LaunchedEffect
        }

        polling = true

        try {
            while (statusCode !in terminalSongStates) {

                delay(SONG_POLL_INTERVAL)

                if (statusCode in terminalSongStates) {
                    break
                }

                if (!statusRequestInFlight) {
                    refreshStatus()
                }
            }
        } finally {
            polling = false
        }
    }

    // Authenticated audio preview lifecycle
    DisposableEffect(audioUrl) {

        var disposed = false
        var mediaPlayer: MediaPlayer? = null

        audioPrepared = false
        audioPlaying = false
        audioLoading = audioUrl.isNotBlank()
        audioError = ""

        player?.release()
        player = null

        if (audioUrl.startsWith("https://") ||
            audioUrl.startsWith("http://")
        ) {

            BackendApi.getIdToken { token, tokenError ->

                if (disposed) return@getIdToken

                if (token.isNullOrBlank()) {
                    audioLoading = false
                    audioError = tokenError ?: "Authentication failed"
                    return@getIdToken
                }

                try {
                    val mp = MediaPlayer()
                    mediaPlayer = mp
                    player = mp

                    mp.setOnPreparedListener {
                        if (!disposed) {
                            audioPrepared = true
                            audioLoading = false
                            audioError = ""
                        }
                    }

                    mp.setOnCompletionListener {
                        if (!disposed) {
                            audioPlaying = false
                        }
                    }

                    mp.setOnErrorListener { _, _, _ ->
                        if (!disposed) {
                            audioPlaying = false
                            audioPrepared = false
                            audioLoading = false
                            audioError = "Audio playback failed."
                        }
                        true
                    }

                    mp.setDataSource(
                        context,
                        Uri.parse(audioUrl),
                        mapOf(
                            "Authorization" to "Bearer $token",
                            "Accept" to "*/*"
                        )
                    )

                    mp.prepareAsync()

                } catch (e: Exception) {
                    mediaPlayer?.release()
                    mediaPlayer = null
                    audioLoading = false
                    audioError = e.message ?: "Audio player error"
                }
            }
        } else {
            audioLoading = false
        }

        onDispose {
            disposed = true
            mediaPlayer?.release()
            mediaPlayer = null
            player = null
        }
    }

    // Vocal-specific lyrics instructions
    val lyricsSectionInstructions = when (vocalType) {

        "male" -> """
            Use these exact section markers:
            [Male Intro]
            [Male Verse 1]
            [Male Chorus]
            [Male Verse 2]
            [Male Bridge]
            [Male Final Chorus]
            [Male Outro]
            Only male singer performs all sections.
        """.trimIndent()

        "female" -> """
            Use these exact section markers:
            [Female Intro]
            [Female Verse 1]
            [Female Chorus]
            [Female Verse 2]
            [Female Bridge]
            [Female Final Chorus]
            [Female Outro]
            Only female singer performs all sections.
        """.trimIndent()

        "duet" -> """
            Use these exact section markers:
            [Male Intro]
            [Female Response]
            [Male Verse 1]
            [Female Verse 1]
            [Male Pre-Chorus]
            [Female Pre-Chorus]
            [Male + Female Chorus]
            [Male Verse 2]
            [Female Verse 2]
            [Male + Female Bridge]
            [Male + Female Final Chorus]
            [Male + Female Outro]

            Male and female must have distinct singing parts.
            Both singers must sing together in duet chorus.
            Do not write the entire song for only one singer.
        """.trimIndent()

        else -> """
            Instrumental only.
            Do not generate sung vocal sections.
        """.trimIndent()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SongBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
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
            "Original Lyrics • Male • Female • Duet",
            color = Color.LightGray
        )

        // Provider information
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
                        !configLoaded -> "Checking server provider..."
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
                        "Backend provider must be configured before generation."
                    },
                    color = Color.LightGray
                )
            }
        }

        // Song title
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Song Title") },
            singleLine = true
        )

        // Prompt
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
                "ta" to "Tamil",
                "te" to "Telugu",
                "gu" to "Gujarati",
                "bn" to "Bengali",
                "raj" to "Rajasthani"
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

        // Vocal selection
        Text(
            "Vocal Selection",
            color = SongGold,
            fontWeight = FontWeight.Bold
        )

        SongChoiceField(
            "Vocal Type",
            vocalType,
            listOf(
                "male" to "Male Only",
                "female" to "Female Only",
                "duet" to "Male + Female Duet",
                "none" to "Instrumental Only"
            )
        ) { vocalType = it }

        // Male settings
        if (vocalType == "male" || vocalType == "duet") {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = SongPanel
                )
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Male Vocal Settings",
                        color = SongGold,
                        fontWeight = FontWeight.Bold
                    )

                    SongChoiceField(
                        "Male Vocal Style",
                        maleVocalStyle,
                        listOf(
                            "male_romantic" to "Male Romantic",
                            "male_powerful_bollywood" to "Male Powerful Bollywood",
                            "male_deep_ghazal" to "Male Deep Ghazal",
                            "male_punjabi_folk" to "Male Punjabi Folk",
                            "male_haryanvi_desi" to "Male Haryanvi Desi",
                            "male_rap_hiphop" to "Male Rap / Hip-Hop",
                            "male_classical" to "Male Classical",
                            "male_devotional" to "Male Devotional"
                        )
                    ) { maleVocalStyle = it }
                }
            }
        }

        // Female settings
        if (vocalType == "female" || vocalType == "duet") {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = SongPanel
                )
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Female Vocal Settings",
                        color = SongGold,
                        fontWeight = FontWeight.Bold
                    )

                    SongChoiceField(
                        "Female Vocal Style",
                        femaleVocalStyle,
                        listOf(
                            "female_melodic" to "Female Melodic",
                            "female_soulful_bollywood" to "Female Soulful Bollywood",
                            "female_emotional" to "Female Emotional",
                            "female_classical" to "Female Classical",
                            "female_energetic_pop" to "Female Energetic Pop",
                            "female_punjabi_folk" to "Female Punjabi Folk",
                            "female_devotional" to "Female Devotional",
                            "female_soft_lofi" to "Female Soft Lo-fi"
                        )
                    ) { femaleVocalStyle = it }
                }
            }
        }

        // Duet settings
        if (vocalType == "duet") {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = SongPanel
                )
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Male + Female Duet Structure",
                        color = SongGold,
                        fontWeight = FontWeight.Bold
                    )

                    SongChoiceField(
                        "Duet Structure",
                        duetStructure,
                        listOf(
                            "alternating_verses" to "Separate Male / Female Verses",
                            "call_and_response" to "Call and Response",
                            "male_lead_female_harmony" to "Male Lead + Female Harmony",
                            "female_lead_male_harmony" to "Female Lead + Male Harmony",
                            "combined_chorus_heavy" to "Both Sing Together"
                        )
                    ) { duetStructure = it }

                    Text(
                        "Male और Female की अलग आवाज़ें और साथ में duet chorus।",
                        color = Color.LightGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // Vocal direction
        if (vocalType != "none") {
            SongChoiceField(
                "Vocal Direction",
                vocalDirection,
                listOf(
                    "Natural studio-quality Hindi/Haryanvi vocals" to "Natural Studio",
                    "Powerful live performance vocals" to "Powerful Performance",
                    "Authentic regional folk pronunciation" to "Regional Folk",
                    "Energetic DJ performance vocals" to "DJ Performance"
                )
            ) { vocalDirection = it }
        }

        // Arrangement
        SongChoiceField(
            "Music Arrangement",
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

        // Lyrics generator
        Text(
            "Original Lyrics Generator",
            color = SongGold,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = lyrics,
            onValueChange = { lyrics = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Song Lyrics") },
            placeholder = {
                Text("अपने original lyrics लिखें या Generate करें...")
            },
            minLines = 5
        )

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = autoGenerateLyrics,
                onCheckedChange = {
                    autoGenerateLyrics = it
                }
            )

            Text(
                "Automatic Lyrics Generation",
                color = Color.White
            )
        }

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
                    put("arrangement", arrangement)
                    put("autoGenerateLyrics", true)
                    put("lyricsSectionInstructions", lyricsSectionInstructions)

                    put(
                        "hindiPronunciationHint",
                        language == "hi" || language == "bgc"
                    )

                    if (language == "bgc") {
                        put(
                            "languageInstruction",
                            "Write authentic conversational Haryanvi in readable Devanagari. Use natural Haryana regional vocabulary and pronunciation, not standard Hindi."
                        )
                    }
                }

                lyricsBusy = true
                error = ""
                songStatus = "Generating original lyrics..."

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
                            songStatus = "Original lyrics generated"
                            error = ""
                        } else {
                            error = json.optString(
                                "error",
                                json.optString(
                                    "message",
                                    "Lyrics were not returned."
                                )
                            )
                        }

                    } catch (_: Exception) {
                        error = response.take(500).ifBlank {
                            "Unable to read lyrics response."
                        }
                    }
                }
            },
            enabled = configLoaded &&
                configured &&
                !busy &&
                !lyricsBusy &&
                prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = SongPanel
            )
        ) {
            if (lyricsBusy) {
                CircularProgressIndicator(
                    color = SongGold,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    "Generate Original Lyrics",
                    color = SongGold
                )
            }
        }

        // BPM and duration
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

        // Format
        SongChoiceField(
            "Output Format",
            format,
            listOf(
                "mp3" to "MP3",
                "wav" to "WAV"
            )
        ) { format = it }

        // Generate original song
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

                    put("lyricsSectionInstructions", lyricsSectionInstructions)
                    put("arrangement", arrangement)
                    put("autoGenerateLyrics", autoGenerateLyrics)

                    put(
                        "hindiPronunciationHint",
                        language == "hi" || language == "bgc"
                    )

                    if (language == "bgc") {
                        put(
                            "languageInstruction",
                            "Authentic Haryanvi singing and pronunciation. Use natural Haryana dialect, not standard Hindi."
                        )
                    }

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
                statusCode = "queued"
                songStatus = "Submitting song request..."

                BackendApi.generateAiSong(
                    jsonBody = body.toString(),
                    clientRequestId = requestId
                ) { response ->

                    busy = false

                    try {
                        val json = JSONObject(response)

                        if (
                            json.has("success") &&
                            !json.optBoolean("success")
                        ) {
                            error = json.optString(
                                "error",
                                json.optString(
                                    "message",
                                    "Song generation request failed."
                                )
                            )
                            statusCode = "failed"
                            songStatus = "Request failed"

                        } else {

                            val id = json.optString(
                                "jobId",
                                json.optString("id", "")
                            )

                            val state = json.optString(
                                "status",
                                if (id.isNotBlank()) "queued" else "unknown"
                            ).lowercase()

                            val returnedUrl = json.optString(
                                "audioUrl",
                                json.optString("audio_url", "")
                            )

                            if (returnedUrl.startsWith("https://") ||
                                returnedUrl.startsWith("http://")
                            ) {
                                audioUrl = returnedUrl
                            }

                            statusCode = state

                            if (id.isNotBlank()) {
                                jobId = id
                                songStatus = "Song generation: $state"
                                error = ""
                            } else if (audioUrl.isNotBlank()) {
                                songStatus = "Song generated successfully"
                                statusCode = "completed"
                                error = ""
                            } else {
                                error = json.optString(
                                    "error",
                                    json.optString(
                                        "message",
                                        "Server did not return a job ID or audio URL."
                                    )
                                )
                                statusCode = "failed"
                                songStatus = "Request failed"
                            }
                        }

                    } catch (_: Exception) {
                        error = response.take(500).ifBlank {
                            "Song API response could not be read."
                        }
                        statusCode = "failed"
                        songStatus = "Request failed"
                    }
                }
            },
            enabled = configLoaded &&
                configured &&
                !busy &&
                !lyricsBusy &&
                (prompt.isNotBlank() || lyrics.isNotBlank()),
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                Text(
                    "Generation Status",
                    color = SongGold,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    songStatus,
                    color = Color.White
                )

                if (busy || polling || statusRequestInFlight) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SongGold,
                            modifier = Modifier.size(22.dp)
                        )

                        Text(
                            if (polling) "Automatic status checking..."
                            else "Please wait...",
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
                        onClick = { refreshStatus() },
                        enabled = !statusRequestInFlight,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SongPurple
                        )
                    ) {
                        Text("Refresh Status Now")
                    }

                    Button(
                        onClick = {
                            if (!statusRequestInFlight) {
                                statusRequestInFlight = true

                                BackendApi.cancelAiSong(jobId) { response ->
                                    statusRequestInFlight = false
                                    readSongStatus(response)
                                }
                            }
                        },
                        enabled = !statusRequestInFlight &&
                            statusCode !in terminalSongStates,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SongPanel
                        )
                    ) {
                        Text("Cancel Generation", color = SongGold)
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

        // Authenticated audio preview
        if (audioUrl.isNotBlank()) {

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
                        "Generated Audio Preview",
                        color = SongGold,
                        fontWeight = FontWeight.Bold
                    )

                    when {
                        audioLoading -> {
                            CircularProgressIndicator(
                                color = SongGold
                            )

                            Text(
                                "Preparing authenticated audio...",
                                color = Color.LightGray
                            )
                        }

                        audioPrepared -> {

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
                                                ?: "Playback failed"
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
                                                ?: "Pause failed"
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

                        else -> {
                            Text(
                                "Audio player is not ready.",
                                color = Color.LightGray
                            )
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
