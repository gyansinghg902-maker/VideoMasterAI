package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.model.AiGenerationMode

enum class AiVisualStyle(val promptTag: String) {
    CINEMATIC_REALISTIC("photorealistic cinematic lighting, crisp focus, natural film grain, 8k detail"),
    VIBRANT_REEL("high-contrast vibrant colors, dynamic camera movement, punchy social media look"),
    NOIR_DRAMATIC("dramatic chiaroscuro lighting, deep shadows, moody atmosphere, sharp contrast"),
    GOLDEN_HOUR("warm golden hour sunlight, soft lens flare, rich amber and bronze tones"),
    FUTURISTIC_NEON("sleek neon accents, night reflections, modern sci-fi aesthetic, clean sharpness")
}

class AiPromptBuilder {

    fun buildPrompt(
        userPrompt: String,
        mode: AiGenerationMode = AiGenerationMode.TEXT_TO_VIDEO,
        style: AiVisualStyle = AiVisualStyle.CINEMATIC_REALISTIC,
        aspectRatio: String = "9:16",
        languageCode: String = "hi",
        includeHindiContextHint: Boolean = true
    ): String {
        val base = userPrompt.trim().replace(Regex("\\s+"), " ")
        if (base.isEmpty()) return ""

        val modeDirective = when (mode) {
            AiGenerationMode.TEXT_TO_VIDEO -> "smooth temporal motion, coherent subject consistency"
            AiGenerationMode.IMAGE_TO_VIDEO -> "animate the reference image naturally, preserve subject identity and key details, fluid motion"
        }

        val framingDirective = if (aspectRatio == "9:16") {
            "vertical 9:16 composition, full subject framing, sharp unblurred background, no watermark"
        } else {
            "aspect ratio $aspectRatio, sharp unblurred background, no watermark"
        }

        val langHint = if (includeHindiContextHint && languageCode.equals("hi", ignoreCase = true)) {
            "Hindi cultural context honored naturally"
        } else {
            ""
        }

        return listOf(
            base,
            modeDirective,
            style.promptTag,
            framingDirective,
            langHint
        ).filter { it.isNotBlank() }.joinToString(", ")
    }

    fun sanitizePrompt(rawPrompt: String): String {
        return rawPrompt
            .replace(Regex("[\\r\\n]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1_000)
    }
}
