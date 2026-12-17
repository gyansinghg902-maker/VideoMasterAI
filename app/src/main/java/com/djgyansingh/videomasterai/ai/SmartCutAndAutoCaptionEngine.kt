
package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.billing.BillingActionResult
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.LayerType
import com.djgyansingh.videomasterai.model.MediaSourceType
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.TimelineTrack
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

data class SmartCutSegment(
    val id: String = UUID.randomUUID().toString(),
    val startMs: Long,
    val endMs: Long,
    val suggestedTransition: String = "GLITCH",
    val reason: String = "Beat-aligned cut"
) {
    val durationMs: Long
        get() = max(0L, endMs - startMs)
}

data class AutoCaptionSegment(
    val id: String = UUID.randomUUID().toString(),
    val startTimeMs: Long,
    val endTimeMs: Long,
    val text: String,
    val highlightWord: String? = null
)

data class SmartCutAndCaptionResult(
    val cutSegments: List<SmartCutSegment> = emptyList(),
    val captionSegments: List<AutoCaptionSegment> = emptyList(),
    val creditsUsed: Int = 0,
    val errorMessage: String? = null
)

class SmartCutAndAutoCaptionEngine(
    private val billingManager: BillingManager = BillingManager()
) {

    fun generateSmartCuts(
        clip: Clip,
        beatTimestampsMs: List<Long> = emptyList(),
        minSegmentDurationMs: Long = 1_200L,
        maxSegmentDurationMs: Long = 4_500L
    ): List<SmartCutSegment> {
        val clipDuration = clip.durationMs.coerceAtLeast(0L)

        if (clipDuration <= minSegmentDurationMs) {
            return if (clipDuration > 0L) {
                listOf(
                    SmartCutSegment(
                        startMs = 0L,
                        endMs = clipDuration,
                        suggestedTransition = "DISSOLVE",
                        reason = "Single short clip"
                    )
                )
            } else {
                emptyList()
            }
        }

        val safeMin = minSegmentDurationMs.coerceAtLeast(400L)
        val safeMax = max(safeMin + 500L, maxSegmentDurationMs)

        val validBeats = beatTimestampsMs
            .map { it.coerceIn(0L, clipDuration) }
            .filter { it >= safeMin && it <= clipDuration - safeMin }
            .distinct()
            .sorted()

        val cutPoints = mutableListOf(0L)
        var currentStart = 0L

        for (beat in validBeats) {
            val delta = beat - currentStart

            if (delta in safeMin..safeMax) {
                cutPoints.add(beat)
                currentStart = beat
            } else if (delta > safeMax) {
                var cursor = currentStart + safeMax

                while (cursor < beat - safeMin) {
                    cutPoints.add(cursor)
                    cursor += safeMax
                }

                if (beat - cutPoints.last() >= safeMin) {
                    cutPoints.add(beat)
                    currentStart = beat
                }
            }
        }

        while (clipDuration - cutPoints.last() > safeMax) {
            cutPoints.add(cutPoints.last() + safeMax)
        }

        cutPoints.add(clipDuration)

        val distinctPoints = cutPoints.distinct().sorted()
        val segments = mutableListOf<SmartCutSegment>()
        val transitions = listOf(
            "GLITCH",
            "ZOOM_IN",
            "PURPLE_FLASH",
            "SLIDE_LEFT"
        )

        for (i in 0 until distinctPoints.lastIndex) {
            val start = distinctPoints[i]
            val end = distinctPoints[i + 1]

            if (end - start < 250L && segments.isNotEmpty()) {
                val previous = segments.removeAt(segments.lastIndex)
                segments.add(previous.copy(endMs = end))
            } else {
                segments.add(
                    SmartCutSegment(
                        startMs = start,
                        endMs = end,
                        suggestedTransition = transitions[i % transitions.size],
                        reason = if (validBeats.contains(end)) {
                            "Beat sync cut"
                        } else {
                            "Pacing split"
                        }
                    )
                )
            }
        }

        return segments
    }

    fun generateAutoCaptions(
        transcript: String,
        totalDurationMs: Long,
        maxWordsPerCaption: Int = 5
    ): List<AutoCaptionSegment> {
        val cleanText = transcript.trim()
        val safeDuration = totalDurationMs.coerceAtLeast(1_000L)

        if (cleanText.isEmpty()) return emptyList()

        val words = cleanText
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        if (words.isEmpty()) return emptyList()

        val chunkSize = maxWordsPerCaption.coerceIn(2, 10)
        val chunks = words.chunked(chunkSize)
        val slotDuration = max(700L, safeDuration / chunks.size)

        return chunks.mapIndexed { index, chunkWords ->
            val start = min(
                safeDuration - 300L,
                index * slotDuration
            ).coerceAtLeast(0L)

            val end = if (index == chunks.lastIndex) {
                safeDuration
            } else {
                min(
                    safeDuration,
                    max(start + 500L, (index + 1) * slotDuration)
                )
            }

            val captionText = chunkWords.joinToString(" ")
            val longestWord = chunkWords.maxByOrNull { it.length }

            AutoCaptionSegment(
                startTimeMs = start,
                endTimeMs = end,
                text = captionText,
                highlightWord = longestWord
            )
        }
    }

    fun applyCaptionsToTimeline(
        state: TimelineState,
        captions: List<AutoCaptionSegment>,
        baseStartOffsetMs: Long = 0L
    ): TimelineState {
        if (captions.isEmpty()) return state

        val existingTextTrack = state.tracks.firstOrNull {
            it.layerType == LayerType.TEXT &&
                it.title.equals("Auto Captions", ignoreCase = true)
        }

        val targetTrackId = existingTextTrack?.id
            ?: "track_captions_${UUID.randomUUID()}"

        val captionClips = captions.map { segment ->
            val start = max(
                0L,
                baseStartOffsetMs + segment.startTimeMs
            )

            val end = max(
                start + 300L,
                baseStartOffsetMs + segment.endTimeMs
            )

            Clip(
                id = "cap_${segment.id}",
                trackId = targetTrackId,
                layerType = LayerType.TEXT,
                sourceType = MediaSourceType.GENERATED_AI,
                sourceUri = "",
                label = segment.text,
                startTimeMs = start,
                durationMs = end - start
            )
        }

        val updatedTracks = if (existingTextTrack != null) {
            state.tracks.map { track ->
                if (track.id == existingTextTrack.id) {
                    track.copy(clips = track.clips + captionClips)
                } else {
                    track
                }
            }
        } else {
            state.tracks + TimelineTrack(
                id = targetTrackId,
                layerType = LayerType.TEXT,
                index = state.tracks.size,
                title = "Auto Captions",
                clips = captionClips
            )
        }

        val newTotalDuration = max(
            state.totalDurationMs,
            captionClips.maxOfOrNull { it.endTimeMs } ?: 0L
        )

        return state.copy(
            tracks = updatedTracks,
            totalDurationMs = newTotalDuration
        )
    }

    fun runSmartCutAndCaption(
        clip: Clip,
        transcript: String,
        beatTimestampsMs: List<Long> = emptyList(),
        creditCost: Int = 1
    ): SmartCutAndCaptionResult {
        val safeCost = creditCost.coerceAtLeast(0)

        val actualCreditsUsed = when (
            val billingResult = billingManager.consumeCredits(safeCost)
        ) {
            is BillingActionResult.InsufficientCredits -> {
                return SmartCutAndCaptionResult(
                    errorMessage = "Insufficient credits: required ${billingResult.requiredCredits}, available ${billingResult.currentCredits}"
                )
            }

            is BillingActionResult.Failure -> {
                return SmartCutAndCaptionResult(
                    errorMessage = billingResult.message
                )
            }

            is BillingActionResult.Granted -> {
                if (billingResult.isUnlimited) 0 else safeCost
            }

            is BillingActionResult.PurchaseSuccess -> safeCost
        }

        val cuts = generateSmartCuts(
            clip = clip,
            beatTimestampsMs = beatTimestampsMs
        )

        val captions = generateAutoCaptions(
            transcript = transcript,
            totalDurationMs = clip.durationMs.coerceAtLeast(1_000L)
        )

        return SmartCutAndCaptionResult(
            cutSegments = cuts,
            captionSegments = captions,
            creditsUsed = actualCreditsUsed
        )
    }
}
