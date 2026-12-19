
package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class AiGenerationStatus {
    IDLE,
    QUEUED,
    PROCESSING,
    RENDERING,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class AiStylePreset(
    val label: String,
    val promptSuffix: String
) {
    CINEMATIC(
        "Cinematic",
        "cinematic lighting, 4k, smooth camera motion"
    ),
    REALISTIC(
        "Realistic",
        "photorealistic, natural lighting, high detail"
    ),
    REELS_VIRAL(
        "Reels / Shorts",
        "dynamic vertical framing, punchy motion, high energy"
    ),
    ANIME(
        "Anime",
        "vibrant anime art style, expressive lighting, fluid motion"
    )
}

data class AiCreditTier(
    val id: String,
    val label: String,
    val priceInr: Int,
    val credits: Int?,
    val durationDays: Int? = null,
    val isUnlimited: Boolean = false
)

data class AiGenerationRequest(
    val requestId: String = UUID.randomUUID().toString(),
    val prompt: String,
    val mode: AiGenerationMode = AiGenerationMode.TEXT_TO_VIDEO,
    val sourceImageUri: String? = null,
    val aspectRatio: String = "9:16",
    val durationSeconds: Int = 6,
    val languageCode: String = "hi",
    val creditCost: Int = 1,
    val stylePreset: AiStylePreset = AiStylePreset.CINEMATIC
) {
    val id: String
        get() = requestId
}

data class AiGenerationResult(
    val requestId: String,
    val status: AiGenerationStatus = AiGenerationStatus.IDLE,
    val progressPercent: Int = 0,
    val outputUri: String? = null,
    val creditsUsed: Int = 0,
    val errorMessage: String? = null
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
