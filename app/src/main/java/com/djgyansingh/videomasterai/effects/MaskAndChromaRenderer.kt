package com.djgyansingh.videomasterai.effects

import android.graphics.Color
import android.graphics.PorterDuff
import android.os.Build
import androidx.annotation.RequiresApi
import com.djgyansingh.videomasterai.model.BlendMode
import com.djgyansingh.videomasterai.model.ChromaKeyConfig
import com.djgyansingh.videomasterai.model.MaskConfig
import com.djgyansingh.videomasterai.model.MaskShapeType

data class MaskUniforms(
    val enabled: Boolean,
    val shapeTypeIndex: Int,
    val centerX: Float,
    val centerY: Float,
    val width: Float,
    val height: Float,
    val rotationRad: Float,
    val feather: Float,
    val invert: Boolean
)

data class ChromaKeyUniforms(
    val enabled: Boolean,
    val keyRed: Float,
    val keyGreen: Float,
    val keyBlue: Float,
    val similarity: Float,
    val smoothness: Float,
    val spillSuppression: Float
)

class MaskAndChromaRenderer {

    fun toMaskUniforms(config: MaskConfig): MaskUniforms {
        val active = config.enabled && config.shape != MaskShapeType.NONE
        val shapeIdx = when (config.shape) {
            MaskShapeType.NONE -> 0
            MaskShapeType.LINEAR -> 1
            MaskShapeType.CIRCLE -> 2
            MaskShapeType.RECTANGLE -> 3
        }
        return MaskUniforms(
            enabled = active,
            shapeTypeIndex = shapeIdx,
            centerX = config.centerX.coerceIn(0f, 1f),
            centerY = config.centerY.coerceIn(0f, 1f),
            width = config.width.coerceIn(0.05f, 1f),
            height = config.height.coerceIn(0.05f, 1f),
            rotationRad = Math.toRadians(config.rotationDeg.toDouble()).toFloat(),
            feather = config.feather.coerceIn(0f, 1f),
            invert = config.invert
        )
    }

    fun toChromaKeyUniforms(config: ChromaKeyConfig): ChromaKeyUniforms {
        val argb = config.keyColorArgb
        return ChromaKeyUniforms(
            enabled = config.enabled,
            keyRed = Color.red(argb) / 255f,
            keyGreen = Color.green(argb) / 255f,
            keyBlue = Color.blue(argb) / 255f,
            similarity = config.similarity.coerceIn(0f, 1f),
            smoothness = config.smoothness.coerceIn(0f, 1f),
            spillSuppression = config.spillSuppression.coerceIn(0f, 1f)
        )
    }

    fun toPorterDuffMode(blendMode: BlendMode): PorterDuff.Mode {
        return when (blendMode) {
            BlendMode.NORMAL -> PorterDuff.Mode.SRC_OVER
            BlendMode.MULTIPLY -> PorterDuff.Mode.MULTIPLY
            BlendMode.SCREEN -> PorterDuff.Mode.SCREEN
            BlendMode.OVERLAY -> PorterDuff.Mode.OVERLAY
            BlendMode.DARKEN -> PorterDuff.Mode.DARKEN
            BlendMode.LIGHTEN -> PorterDuff.Mode.LIGHTEN
            BlendMode.ADD -> PorterDuff.Mode.ADD
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    fun toPlatformBlendMode(blendMode: BlendMode): android.graphics.BlendMode {
        return when (blendMode) {
            BlendMode.NORMAL -> android.graphics.BlendMode.SRC_OVER
            BlendMode.MULTIPLY -> android.graphics.BlendMode.MULTIPLY
            BlendMode.SCREEN -> android.graphics.BlendMode.SCREEN
            BlendMode.OVERLAY -> android.graphics.BlendMode.OVERLAY
            BlendMode.DARKEN -> android.graphics.BlendMode.DARKEN
            BlendMode.LIGHTEN -> android.graphics.BlendMode.LIGHTEN
            BlendMode.ADD -> android.graphics.BlendMode.PLUS
        }
    }
}
