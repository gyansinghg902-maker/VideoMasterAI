package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class AiGenerationMode {
    TEXT_TO_VIDEO,
    IMAGE_TO_VIDEO
}

enum class AiGenerationStatus {
    QUEUED,
    PROCESSING,
    COMPLETED,
    FAILED
}

data class AiGenerationRequest(
    val id: String = UUID.randomUUID().toString(),
    val mode: AiGenerationMode,
    val prompt: String,
    val sourceImageUri: String? = null,
    val aspectRatio: String = "9:16",
    val durationSeconds: Int = 5,
    val creditCost: Int = 1
)

data class AiGenerationJob(
    val jobId: String,
    val request: AiGenerationRequest,
    val status: AiGenerationStatus = AiGenerationStatus.QUEUED,
    val progressPercent: Int = 0,
    val remoteVideoUrl: String? = null,
    val localVideoPath: String? = null,
    val errorMessage: String? = null
)
