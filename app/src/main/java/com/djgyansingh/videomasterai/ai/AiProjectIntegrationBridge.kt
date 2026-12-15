package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.ClipType
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.Track
import com.djgyansingh.videomasterai.model.TrackType
import java.util.UUID
import kotlin.math.max

data class AiClipInsertResult(
    val success: Boolean,
    val updatedTimeline: TimelineState,
    val insertedClipId: String? = null,
    val errorMessage: String? = null
)

class AiProjectIntegrationBridge {

    fun appendGeneratedClipToTimeline(
        timeline: TimelineState,
        generatedVideoUri: String,
        durationMs: Long,
        targetTrackId: String? = null,
        clipLabel: String = "AI Generated Clip"
    ): AiClipInsertResult {
        if (generatedVideoUri.isBlank()) {
            return AiClipInsertResult(
                success = false,
                updatedTimeline = timeline,
                errorMessage = "Generated video URI is empty"
            )
        }

        val safeDuration = max(500L, durationMs)
        val clipId = "ai_clip_${UUID.randomUUID().toString().take(8)}"

        val targetTrackIndex = when {
            !targetTrackId.isNullOrBlank() -> timeline.tracks.indexOfFirst { it.id == targetTrackId }
            else -> timeline.tracks.indexOfFirst { it.type == TrackType.VIDEO }
        }

        if (targetTrackIndex >= 0) {
            val existingTrack = timeline.tracks[targetTrackIndex]
            val startTime = existingTrack.clips.maxOfOrNull { it.startTimeMs + it.durationMs } ?: 0L
            val newClip = Clip(
                id = clipId,
                trackId = existingTrack.id,
                type = ClipType.VIDEO,
                mediaUri = generatedVideoUri,
                displayName = clipLabel,
                startTimeMs = startTime,
                durationMs = safeDuration,
                trimStartMs = 0L,
                trimEndMs = safeDuration
            )
            val updatedTrack = existingTrack.copy(clips = existingTrack.clips + newClip)
            val updatedTracks = timeline.tracks.toMutableList().apply {
                set(targetTrackIndex, updatedTrack)
            }
            val newTotalDuration = max(timeline.totalDurationMs, startTime + safeDuration)
            return AiClipInsertResult(
                success = true,
                updatedTimeline = timeline.copy(
                    tracks = updatedTracks,
                    totalDurationMs = newTotalDuration
                ),
                insertedClipId = clipId
            )
        }

        val newTrackId = "track_video_${UUID.randomUUID().toString().take(6)}"
        val newClip = Clip(
            id = clipId,
            trackId = newTrackId,
            type = ClipType.VIDEO,
            mediaUri = generatedVideoUri,
            displayName = clipLabel,
            startTimeMs = 0L,
            durationMs = safeDuration,
            trimStartMs = 0L,
            trimEndMs = safeDuration
        )
        val newTrack = Track(
            id = newTrackId,
            type = TrackType.VIDEO,
            index = timeline.tracks.size,
            clips = listOf(newClip)
        )
        return AiClipInsertResult(
            success = true,
            updatedTimeline = timeline.copy(
                tracks = timeline.tracks + newTrack,
                totalDurationMs = max(timeline.totalDurationMs, safeDuration)
            ),
            insertedClipId = clipId
        )
    }

    fun buildDefaultPromptForMode(
        mode: AiGenerationMode,
        languageCode: String = "hi"
    ): String {
        return when (mode) {
            AiGenerationMode.TEXT_TO_VIDEO -> if (languageCode.equals("hi", ignoreCase = true)) {
                "शानदार सिनेमाई दृश्य, स्पष्ट कैमरा मूवमेंट, जीवंत रंग"
            } else {
                "Cinematic scene with smooth camera motion and vivid colors"
            }
            AiGenerationMode.IMAGE_TO_VIDEO -> if (languageCode.equals("hi", ignoreCase = true)) {
                "इस फोटो को प्राकृतिक और सुचारू गति के साथ एनिमेट करें"
            } else {
                "Animate this image naturally with smooth motion"
            }
        }
    }
}
