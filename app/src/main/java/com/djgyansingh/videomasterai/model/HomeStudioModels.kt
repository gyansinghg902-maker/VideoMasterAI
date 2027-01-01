package com.djgyansingh.videomasterai.model

enum class AspectRatio(val label: String) {
    PORTRAIT_9_16("9:16"),
    LANDSCAPE_16_9("16:9"),
    SQUARE_1_1("1:1"),
    PORTRAIT_4_5("4:5")
}

data class StudioTemplate(
    val id: String,
    val title: String,
    val subtitle: String
)

val STUDIO_TEMPLATES = listOf(
    StudioTemplate(
        id = "reel",
        title = "Instagram Reel",
        subtitle = "Vertical 9:16 video template"
    ),
    StudioTemplate(
        id = "shorts",
        title = "YouTube Shorts",
        subtitle = "Short-form vertical video"
    ),
    StudioTemplate(
        id = "cinematic",
        title = "Cinematic Video",
        subtitle = "Wide 16:9 video template"
    ),
    StudioTemplate(
        id = "square",
        title = "Square Social Video",
        subtitle = "1:1 social media template"
    )
)
