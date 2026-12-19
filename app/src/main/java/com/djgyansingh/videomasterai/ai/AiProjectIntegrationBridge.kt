
package com.djgyansingh.videomasterai.ai

import android.net.Uri
import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.LayerType
import com.djgyansingh.videomasterai.model.MediaSourceType
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.TimelineTrack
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

        val targetIndex = if (!targetTrackId.isNullOrBlank()) {
            timeline.tracks.indexOfFirst {
                it.id == targetTrackId
            }
        } else {
            timeline.tracks.indexOfFirst {
                it.layerType == LayerType.VIDEO
            }
        }

        val clipTrack = if (targetIndex >= 0) {
            timeline.tracks[targetIndex]
        } else {
            TimelineTrack(
                id = "track_video_${UUID.randomUUID().toString().take(6)}",
                layerType = LayerType.VIDEO,
                index = timeline.tracks.size,
                title = "AI Video",
                clips = emptyList()
            )
        }

        val startTime = clipTrack.clips.maxOfOrNull {
            it.startTimeMs + it.durationMs
        } ?: 0L

        val newClip = Clip(
            id = clipId,
            trackId = clipTrack.id,
            layerType = LayerType.VIDEO,
            sourceType = MediaSourceType.GENERATED_AI,
            uri = Uri.parse(generatedVideoUri),
            title = clipLabel,
            startTimeMs = startTime,
            endTimeMs = startTime + safeDuration,
            sourceStartMs = 0L,
            sourceEndMs = safeDuration,
            durationMs = safeDuration
        )

        val updatedTrack = clipTrack.copy(
            clips = clipTrack.clips + newClip
        )

        val updatedTracks = timeline.tracks.toMutableList().apply {
            if (targetIndex >= 0) {
                set(targetIndex, updatedTrack)
            } else {
                add(updatedTrack)
            }
        }

        return AiClipInsertResult(
            success = true,
            updatedTimeline = timeline.copy(
                tracks = updatedTracks,
                totalDurationMs = max(
                    timeline.totalDurationMs,
                    startTime + safeDuration
                )
            ),
            insertedClipId = clipId
        )
    }

    fun buildDefaultPromptForMode(
        mode: AiGenerationMode,
        languageCode: String = "hi"
    ): String {

        return when (mode) {

            AiGenerationMode.TEXT_TO_VIDEO -> {
                if (languageCode.equals("hi", true)) {
                    "शानदार सिनेमाई दृश्य, स्पष्ट कैमरा मूवमेंट, जीवंत रंग"
                } else {
                    "Cinematic scene with smooth camera motion and vivid colors"
                }
            }

            AiGenerationMode.IMAGE_TO_VIDEO -> {
                if (languageCode.equals("hi", true)) {
                    "इस फोटो को प्राकृतिक और सुचारू गति के साथ एनिमेट करें"
                } else {
                    "Animate this image naturally with smooth motion"
                }
            }
        }
    }
}
