
package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.net.Uri
import com.djgyansingh.videomasterai.ui.ColorAdjustState
import com.djgyansingh.videomasterai.ui.ProjectDraft
import org.json.JSONArray
import org.json.JSONObject

data class SavedProjectMeta(
    val draft: ProjectDraft,
    val colorAdjust: ColorAdjustState = ColorAdjustState(),
    val overlayText: String = "",
    val textPosX: Float = 0f,
    val textPosY: Float = 0f,
    val speed: Float = 1f
)

object ExtendedDraftsStorage {

    private const val PREFS_NAME = "video_master_ai_full_drafts"
    private const val KEY_ITEMS = "full_drafts_json"

    fun loadAll(context: Context): List<SavedProjectMeta> {

        val raw = context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        ).getString(KEY_ITEMS, null) ?: return emptyList()

        return try {
            val arr = JSONArray(raw)

            buildList {
                for (i in 0 until arr.length()) {

                    val o = arr.getJSONObject(i)

                    val draft = ProjectDraft(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        videoUri = Uri.parse(o.getString("uri")),
                        durationText = o.getString("durationText"),
                        lastEdited = o.getString("lastEdited")
                    )

                    val color = ColorAdjustState(
                        brightness = o.optDouble(
                            "brightness", 0.0
                        ).toFloat(),
                        contrast = o.optDouble(
                            "contrast", 1.0
                        ).toFloat(),
                        saturation = o.optDouble(
                            "saturation", 1.0
                        ).toFloat()
                    )

                    add(
                        SavedProjectMeta(
                            draft = draft,
                            colorAdjust = color,
                            overlayText = o.optString(
                                "overlayText", ""
                            ),
                            textPosX = o.optDouble(
                                "textPosX", 0.0
                            ).toFloat(),
                            textPosY = o.optDouble(
                                "textPosY", 0.0
                            ).toFloat(),
                            speed = o.optDouble(
                                "speed", 1.0
                            ).toFloat().coerceIn(0.25f, 4f)
                        )
                    )
                }
            }

        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAll(
        context: Context,
        items: List<SavedProjectMeta>
    ) {

        val arr = JSONArray()

        items.forEach { item ->

            arr.put(
                JSONObject().apply {

                    put("id", item.draft.id)
                    put("title", item.draft.title)
                    put("uri", item.draft.videoUri.toString())
                    put("durationText", item.draft.durationText)
                    put("lastEdited", item.draft.lastEdited)

                    put(
                        "brightness",
                        item.colorAdjust.brightness.toDouble()
                    )
                    put(
                        "contrast",
                        item.colorAdjust.contrast.toDouble()
                    )
                    put(
                        "saturation",
                        item.colorAdjust.saturation.toDouble()
                    )

                    put("overlayText", item.overlayText)
                    put("textPosX", item.textPosX.toDouble())
                    put("textPosY", item.textPosY.toDouble())
                    put("speed", item.speed.toDouble())
                }
            )
        }

        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }
}
