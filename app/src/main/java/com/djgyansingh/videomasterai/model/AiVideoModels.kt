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

enum class AiStylePreset(val label: String, val promptSuffix: String) {
    CINEMATIC("Cinematic", "cinematic lighting, 4k, smooth camera motion"),
    REALISTIC("Realistic", "photorealistic, natural lighting, high detail"),
    REELS_VIRAL("Reels / Shorts", "dynamic vertical framing, punchy motion, high energy"),
    ANIME("Anime", "vibrant anime art style, expressive lighting, fluid motion")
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
    val id: String = UUID.randomUUID().toString(),
    val mode: AiGenerationMode,
    val prompt: String,
    val stylePreset: AiStylePreset = AiStylePreset.CINEMATIC,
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
