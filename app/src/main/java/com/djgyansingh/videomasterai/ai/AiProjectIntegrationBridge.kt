
package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.LayerType
import com.djgyansingh.videomasterai.model.MediaSourceType
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.TimelineTrack
import java.util.UUID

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

        // Validate generated video URI
        if (generatedVideoUri.isBlank()) {
            return AiClipInsertResult(
                success = false,
                updatedTimeline = timeline,
                errorMessage = "Generated video URI is empty"
            )
        }

        // Ensure valid duration
        val safeDuration = durationMs.coerceAtLeast(500L)

        // Generate unique clip ID
        val clipId = "ai_clip_${UUID.randomUUID().toString().take(8)}"

        // Only VIDEO tracks are valid for generated video clips
        val targetIndex = if (!targetTrackId.isNullOrBlank()) {
            timeline.tracks.indexOfFirst {
                it.id == targetTrackId &&
                    it.layerType == LayerType.VIDEO
            }
        } else {
            timeline.tracks.indexOfFirst {
                it.layerType == LayerType.VIDEO
            }
        }

        val clipTrack: TimelineTrack
        val startTime: Long

        if (targetIndex >= 0) {

            clipTrack = timeline.tracks[targetIndex]

            startTime = clipTrack.clips.maxOfOrNull {
                safeAdd(it.startTimeMs, it.durationMs)
            } ?: 0L

        } else {

            clipTrack = TimelineTrack(
                id = "track_video_${UUID.randomUUID().toString().take(6)}",
                layerType = LayerType.VIDEO,
                index = timeline.tracks.size,
                title = "AI Video",
                clips = emptyList()
            )

            startTime = 0L
        }

        // Create generated AI video clip
        val newClip = Clip(
            id = clipId,
            trackId = clipTrack.id,
            layerType = LayerType.VIDEO,
            sourceType = MediaSourceType.GENERATED_AI,
            sourceUri = generatedVideoUri,
            label = clipLabel.ifBlank { "AI Generated Clip" },
            startTimeMs = startTime,
            durationMs = safeDuration,
            sourceStartOffsetMs = 0L,
            sourceEndOffsetMs = safeDuration
        )

        // Add clip to selected VIDEO track
        val updatedTrack = clipTrack.copy(
            clips = clipTrack.clips + newClip
        )

        // Update timeline tracks
        val updatedTracks = timeline.tracks.toMutableList().apply {
            if (targetIndex >= 0) {
                set(targetIndex, updatedTrack)
            } else {
                add(updatedTrack)
            }
        }

        // Calculate updated timeline duration
        val clipEndTime = safeAdd(startTime, safeDuration)

        val updatedTimeline = timeline.copy(
            tracks = updatedTracks,
            totalDurationMs = maxOf(
                timeline.totalDurationMs,
                clipEndTime
            )
        )

        return AiClipInsertResult(
            success = true,
            updatedTimeline = updatedTimeline,
            insertedClipId = clipId
        )
    }

    fun buildDefaultPromptForMode(
        mode: AiGenerationMode,
        languageCode: String = "hi"
    ): String {

        return when (mode) {

            AiGenerationMode.TEXT_TO_VIDEO -> {
                if (languageCode.equals("hi", ignoreCase = true)) {
                    "शानदार सिनेमाई दृश्य, स्पष्ट कैमरा मूवमेंट, जीवंत रंग"
                } else {
                    "Cinematic scene with smooth camera motion and vivid colors"
                }
            }

            AiGenerationMode.IMAGE_TO_VIDEO -> {
                if (languageCode.equals("hi", ignoreCase = true)) {
                    "इस फोटो को प्राकृतिक और सुचारू गति के साथ एनिमेट करें"
                } else {
                    "Animate this image naturally with smooth motion"
                }
            }
        }
    }

    // Prevent Long overflow while calculating timeline positions
    private fun safeAdd(first: Long, second: Long): Long {
        if (second > 0L && first > Long.MAX_VALUE - second) {
            return Long.MAX_VALUE
        }

        if (second < 0L && first < Long.MIN_VALUE - second) {
            return Long.MIN_VALUE
        }

        return first + second
    }
}
