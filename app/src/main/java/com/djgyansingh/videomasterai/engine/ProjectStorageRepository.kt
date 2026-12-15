package com.djgyansingh.videomasterai.engine

import android.content.Context
import com.djgyansingh.videomasterai.model.VideoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ProjectStorageRepository(
    private val context: Context
) {
    private val projectsDir: File by lazy {
        File(context.filesDir, "videomaster_projects").apply {
            if (!exists()) mkdirs()
        }
    }

    private val draftsDir: File by lazy {
        File(context.filesDir, "videomaster_drafts").apply {
            if (!exists()) mkdirs()
        }
    }

    suspend fun saveProject(project: VideoProject) = withContext(Dispatchers.IO) {
        val file = File(projectsDir, "${project.id}.json")
        file.writeText(serializeProject(project).toString())
    }

    suspend fun loadProject(projectId: String): VideoProject? = withContext(Dispatchers.IO) {
        val file = File(projectsDir, "$projectId.json")
        if (!file.exists()) return@withContext null
        deserializeProject(JSONObject(file.readText()))
    }

    suspend fun getAllProjects(): List<VideoProject> = withContext(Dispatchers.IO) {
        projectsDir.listFiles { f -> f.isFile && f.extension == "json" }
            ?.mapNotNull { file ->
                runCatching { deserializeProject(JSONObject(file.readText())) }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAtEpochMs }
            ?: emptyList()
    }

    suspend fun deleteProject(projectId: String): Boolean = withContext(Dispatchers.IO) {
        val projectFile = File(projectsDir, "$projectId.json")
        val draftFile = File(draftsDir, "${projectId}_draft.json")
        if (draftFile.exists()) draftFile.delete()
        if (projectFile.exists()) projectFile.delete() else false
    }

    suspend fun saveDraft(project: VideoProject) = withContext(Dispatchers.IO) {
        val file = File(draftsDir, "${project.id}_draft.json")
        file.writeText(serializeProject(project).toString())
    }

    suspend fun loadDraft(projectId: String): VideoProject? = withContext(Dispatchers.IO) {
        val file = File(draftsDir, "${projectId}_draft.json")
        if (!file.exists()) return@withContext null
        deserializeProject(JSONObject(file.readText()))
    }

    private fun serializeProject(project: VideoProject): JSONObject {
        return JSONObject().apply {
            put("id", project.id)
            put("title", project.title)
            put("createdAtEpochMs", project.createdAtEpochMs)
            put("updatedAtEpochMs", project.updatedAtEpochMs)
            put("aspectRatioWidth", project.aspectRatioWidth)
            put("aspectRatioHeight", project.aspectRatioHeight)
            put("playheadPositionMs", project.timelineState.playheadPositionMs)
            put("totalDurationMs", project.timelineState.totalDurationMs)
            put("zoomLevel", project.timelineState.zoomLevel)
            put("selectedClipId", project.timelineState.selectedClipId)
            put("selectedTrackId", project.timelineState.selectedTrackId)
            put("tracks", JSONArray())
        }
    }

    private fun deserializeProject(json: JSONObject): VideoProject {
        return VideoProject(
            id = json.optString("id"),
            title = json.optString("title", "Untitled Project"),
            createdAtEpochMs = json.optLong("createdAtEpochMs", System.currentTimeMillis()),
            updatedAtEpochMs = json.optLong("updatedAtEpochMs", System.currentTimeMillis()),
            aspectRatioWidth = json.optInt("aspectRatioWidth", 9),
            aspectRatioHeight = json.optInt("aspectRatioHeight", 16)
        )
    }
}
