package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.io.File

enum class AspectRatio(val label: String, val w: Int, val h: Int) {
    RATIO_9_16("9:16", 9, 16),
    RATIO_16_9("16:9", 16, 9),
    RATIO_1_1("1:1", 1, 1),
    RATIO_4_5("4:5", 4, 5)
}

enum class ExportResolution(val label: String, val shortSide: Int) {
    RES_480P("480p", 480),
    RES_720P("720p", 720),
    RES_1080P("1080p", 1080),
    RES_2K("2K", 1440),
    RES_4K("4K", 2160)
}

enum class ExportFps(val fps: Int) {
    FPS_24(24),
    FPS_30(30),
    FPS_60(60)
}

enum class ExportQuality(val label: String, val bitrateMultiplier: Float) {
    DRAFT("Draft", 0.65f),
    HIGH("High", 1.0f),
    ULTRA("Ultra", 1.5f)
}

data class TransformKeyframe(
    val id: String,
    val timeMs: Long,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f
)

data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorHex: Long = 0xFF00FF00,
    val similarity: Float = 0.28f,
    val smoothness: Float = 0.1f,
    val autoBgMatte: Boolean = false
)

data class PipLayerItem(
    val id: String,
    val title: String,
    val uri: Uri?,
    val x: Float = 0.75f,
    val y: Float = 0.25f,
    val scale: Float = 0.45f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1.0f,
    val maskShape: String = "rounded",
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val keyframes: List<TransformKeyframe> = emptyList()
)

data class TimelineClip(
    val id: String,
    val title: String,
    val uri: Uri,
    val sourceDurationMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val speed: Float = 1.0f,
    val speedCurve: String = "linear",
    val reverse: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val rotationDeg: Int = 0,
    val fineRotationDeg: Float = 0f,
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val cropZoom: Float = 1.0f,
    val brightness: Float = 0f,
    val exposure: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val hueShift: Float = 0f,
    val warmth: Float = 0f,
    val blurPx: Float = 0f,
    val filterId: String = "original",
    val lutId: String = "none",
    val fxId: String = "none",
    val maskShape: String = "none",
    val chromaKey: ChromaKeyConfig = ChromaKeyConfig(),
    val keyframes: List<TransformKeyframe> = emptyList(),
    val transitionAfter: String = "crossfade",
    val volume: Float = 1.0f,
    val muted: Boolean = false
) {
    val activeDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(300L) / speed.coerceAtLeast(0.25f)).toLong()
}

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val sourceType: String = "music", // music | sfx | voice | extracted
    val uri: Uri?,
    val volume: Float = 0.75f,
    val fadeInSec: Float = 0.3f,
    val fadeOutSec: Float = 0.8f,
    val noiseReduction: Boolean = false,
    val beatTimesMs: List<Long> = emptyList()
)

data class TextOverlayItem(
    val id: String,
    val text: String,
    val startMs: Long,
    val durationMs: Long,
    val colorHex: Long = 0xFFFFFFFF,
    val outlineColorHex: Long = 0xFF090612,
    val outlineWidth: Float = 4f,
    val shadowBlur: Float = 8f,
    val animation: String = "pop",
    val isSticker: Boolean = false,
    val isSubtitle: Boolean = false,
    val keyframes: List<TransformKeyframe> = emptyList()
)

data class StudioTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val ratio: AspectRatio,
    val filterId: String,
    val lutId: String,
    val defaultText: String
)

val STUDIO_TEMPLATES = listOf(
    StudioTemplate("tpl_club", "DJ Night Club Reel", "9:16 · Montages & Beat Sync", AspectRatio.RATIO_9_16, "royal-purple", "neon-club", "DJ GYAN SINGH LIVE"),
    StudioTemplate("tpl_gold", "Bollywood Gold Cinema", "16:9 · Teal-Gold LUT", AspectRatio.RATIO_16_9, "warm-gold", "bollywood-gold", "4K ULTRA HD MIX"),
    StudioTemplate("tpl_pip", "Captions & PIP Reaction", "4:5 · Dual Track + Subtitles", AspectRatio.RATIO_4_5, "neon-glow", "none", "DROP THE BASS")
)

data class ExportHistoryRecord(
    val id: String,
    val title: String,
    val resolution: ExportResolution,
    val fps: Int,
    val bitrateMbps: Int,
    val ratio: AspectRatio,
    val file: File,
    val createdAt: Long
)

data class CreditPlanTier(
    val id: String,
    val title: String,
    val priceInr: Int,
    val credits: Int,
    val isUnlimited: Boolean = false
)

val VIDEO_MASTER_TIERS = listOf(
    CreditPlanTier("pack_5", "5 Credits", 20, 5),
    CreditPlanTier("pack_15", "15 Credits", 50, 15),
    CreditPlanTier("pack_30", "30 Credits", 100, 30),
    CreditPlanTier("pack_60", "60 Credits", 150, 60),
    CreditPlanTier("plan_monthly", "Monthly Unlimited", 200, 0, isUnlimited = true),
    CreditPlanTier("plan_yearly", "Yearly Unlimited", 999, 0, isUnlimited = true)
)

data class AppLanguageOption(val code: String, val nativeName: String)

val APP_LANGUAGES = listOf(
    AppLanguageOption("en", "English"),
    AppLanguageOption("hi", "हिन्दी (Hindi)"),
    AppLanguageOption("pa", "ਪੰਜਾਬੀ (Punjabi)"),
    AppLanguageOption("ta", "தமிழ் (Tamil)"),
    AppLanguageOption("te", "తెలుగు (Telugu)"),
    AppLanguageOption("bn", "বাংলা (Bengali)"),
    AppLanguageOption("mr", "मराठी (Marathi)"),
    AppLanguageOption("gu", "ગુજરાતી (Gujarati)"),
    AppLanguageOption("es", "Español"),
    AppLanguageOption("ar", "العربية")
)
