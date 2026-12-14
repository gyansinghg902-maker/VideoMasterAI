package com.djgyansingh.videomasterai.data

import android.content.Context
import com.djgyansingh.videomasterai.model.CanvasAspectRatio
import com.djgyansingh.videomasterai.model.CanvasBackgroundType
import com.djgyansingh.videomasterai.model.ProjectDraftSummary
import com.djgyansingh.videomasterai.model.StudioSettings
import org.json.JSONArray
import org.json.JSONObject

object DraftStorage {
    private const val PREFS_NAME = "video_master_ai_drafts"
    private const val KEY_DRAFTS = "drafts_json"

    fun loadDrafts(context: Context): List<ProjectDraftSummary> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DRAFTS, null) ?: return emptyList()

        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)

                    val aspectRatio = obj.optString("aspectRatio", CanvasAspectRatio.RATIO_9_16.name)
                        .let { name ->
                            runCatching { CanvasAspectRatio.valueOf(name) }
                                .getOrDefault(CanvasAspectRatio.RATIO_9_16)
                        }

                    val canvasBg = obj.optString("canvasBackground", CanvasBackgroundType.BLACK.name)
                        .let { name ->
                            runCatching { CanvasBackgroundType.valueOf(name) }
                                .getOrDefault(CanvasBackgroundType.BLACK)
                        }

                    val autoSave = obj.optBoolean("autoSaveEnabled", true)
                    val watermarkEnabled = obj.optBoolean("watermarkEnabled", true)
                    val watermarkText = obj.optString(
                        "watermarkText",
                        "DJ GYAN SINGH • VIDEO MASTER AI"
                    )

                    add(
                        ProjectDraftSummary(
                            id = obj.optString("id"),
                            name = obj.optString("name", "Draft"),
                            updatedAt = obj.optString("updatedAt", ""),
                            clipCount = obj.optInt("clipCount", 0),
                            aspectRatio = aspectRatio,
                            canvasBackground = canvasBg,
                            settings = StudioSettings(
                                autoSaveEnabled = autoSave,
                                watermarkEnabled = watermarkEnabled,
                                watermarkText = watermarkText
                            ),
                            clipUris = obj.optJSONArray("clipUris").toStringList(),
                            pipUris = obj.optJSONArray("pipUris").toStringList(),
                            audioUris = obj.optJSONArray("audioUris").toStringList()
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveDrafts(context: Context, drafts: List<ProjectDraftSummary>) {
        val array = JSONArray()
        drafts.forEach { draft ->
            array.put(
                JSONObject().apply {
                    put("id", draft.id)
                    put("name", draft.name)
                    put("updatedAt", draft.updatedAt)
                    put("clipCount", draft.clipCount)
                    put("aspectRatio", draft.aspectRatio.name)
                    put("canvasBackground", draft.canvasBackground.name)
                    put("autoSaveEnabled", draft.settings.autoSaveEnabled)
                    put("watermarkEnabled", draft.settings.watermarkEnabled)
                    put("watermarkText", draft.settings.watermarkText)
                    put("clipUris", JSONArray(draft.clipUris))
                    put("pipUris", JSONArray(draft.pipUris))
                    put("audioUris", JSONArray(draft.audioUris))
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DRAFTS, array.toString())
            .apply()
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val item = optString(i, "")
                if (item.isNotBlank()) add(item)
            }
        }
    }
}
