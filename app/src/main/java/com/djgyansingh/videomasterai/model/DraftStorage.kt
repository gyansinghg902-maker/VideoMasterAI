package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.net.Uri
import com.djgyansingh.videomasterai.ui.ProjectDraft
import org.json.JSONArray
import org.json.JSONObject

object DraftsStorage {
    private const val PREFS_NAME = "video_master_ai_drafts"
    private const val KEY_DRAFTS = "drafts_json"

    fun loadDrafts(context: Context): List<ProjectDraft> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DRAFTS, null) ?: return emptyList()

        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        ProjectDraft(
                            id = obj.getString("id"),
                            title = obj.getString("title"),
                            videoUri = Uri.parse(obj.getString("uri")),
                            durationText = obj.getString("durationText"),
                            lastEdited = obj.getString("lastEdited")
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveDrafts(context: Context, drafts: List<ProjectDraft>) {
        val array = JSONArray()
        drafts.forEach { draft ->
            array.put(
                JSONObject().apply {
                    put("id", draft.id)
                    put("title", draft.title)
                    put("uri", draft.videoUri.toString())
                    put("durationText", draft.durationText)
                    put("lastEdited", draft.lastEdited)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DRAFTS, array.toString())
            .apply()
    }
}
