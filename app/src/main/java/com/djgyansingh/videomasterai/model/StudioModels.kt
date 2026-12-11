package com.djgyansingh.videomasterai.model

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

object DraftStorage {
    private const val PREFS_NAME = "videomasterai_drafts_prefs"
    private const val KEY_DRAFTS_JSON = "saved_drafts_json"

    fun saveDrafts(context: Context, drafts: List<ProjectDraftSummary>) {
        val arr = JSONArray()
        drafts.forEach { d ->
            val obj = JSONObject().apply {
                put("id", d.id)
                put("name", d.name)
                put("updatedAt", d.updatedAt)
                put("clipCount", d.clipCount)
                put("aspectRatio", d.aspectRatio.name)
                put("canvasBackground", d.canvasBackground.name)
                put("autoSaveEnabled", d.settings.autoSaveEnabled)
                put("watermarkEnabled", d.settings.watermarkEnabled)
                put("watermarkText", d.settings.watermarkText)
                put("defaultResolution", d.settings.defaultResolution.name)
                put("defaultFps", d.settings.defaultFps.name)
                put("defaultBitrate", d.settings.defaultBitrate.name)
                put("clipUris", JSONArray(d.clipUris))
                put("pipUris", JSONArray(d.pipUris))
                put("audioUris", JSONArray(d.audioUris))

                val clipsArr = JSONArray()
                d.clipsSnapshot.forEach { c ->
                    clipsArr.put(JSONObject().apply {
                        put("id", c.id)
                        put("uriString", c.uriString)
                        put("title", c.title)
                        put("sourceDurationMs", c.sourceDurationMs)
                        put("trimStartMs", c.trimStartMs)
                        put("trimEndMs", c.trimEndMs)
                        put("speed", c.speed.toDouble())
                        put("speedCurve", c.speedCurve.name)
                        put("curvePoints", JSONArray(c.curvePoints.map { it.toDouble() }))
                        put("reverse", c.reverse)
                        put("isFrozenFrame", c.isFrozenFrame)
                        put("volume", c.volume.toDouble())
                        put("rotationDeg", c.rotationDeg)
                        put("flipHorizontal", c.flipHorizontal)
                        put("cropZoom", c.cropZoom.toDouble())
                        put("filter", c.filter)
                        put("fx", c.fx)
                        put("transition", c.transition.name)
                        put("transitionDurationMs", c.transitionDurationMs)
                    })
                }
                put("clipsSnapshot", clipsArr)

                val overlaysArr = JSONArray()
                d.overlaysSnapshot.forEach { o ->
                    overlaysArr.put(JSONObject().apply {
                        put("id", o.id)
                        put("text", o.text)
                        put("isSticker", o.isSticker)
                        put("isSubtitle", o.isSubtitle)
                        put("x", o.x.toDouble())
                        put("y", o.y.toDouble())
                        put("scale", o.scale.toDouble())
                    })
                }
                put("overlaysSnapshot", overlaysArr)
            }
            arr.put(obj)
        }

        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DRAFTS_JSON, arr.toString())
            .apply()
    }

    fun loadDrafts(context: Context): List<ProjectDraftSummary> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_DRAFTS_JSON, null) ?: return emptyList()

        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<ProjectDraftSummary>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val settings = StudioSettings(
                    autoSaveEnabled = obj.optBoolean("autoSaveEnabled", true),
                    watermarkEnabled = obj.optBoolean("watermarkEnabled", true),
                    watermarkText = obj.optString("watermarkText", "DJ GYAN SINGH • VIDEO MASTER AI"),
                    defaultResolution = enumOrDefault(obj.optString("defaultResolution"), ExportResolution.FHD_1080),
                    defaultFps = enumOrDefault(obj.optString("defaultFps"), ExportFps.FPS_30),
                    defaultBitrate = enumOrDefault(obj.optString("defaultBitrate"), ExportBitrate.HIGH)
                )

                val clipsList = mutableListOf<VideoClipItem>()
                val clipsArr = obj.optJSONArray("clipsSnapshot") ?: JSONArray()
                for (j in 0 until clipsArr.length()) {
                    val cObj = clipsArr.getJSONObject(j)
                    val uriStr = cObj.optString("uriString", "")
                    val ptsArr = cObj.optJSONArray("curvePoints") ?: JSONArray()
                    val pts = mutableListOf<Float>()
                    for (k in 0 until ptsArr.length()) {
                        pts.add(ptsArr.optDouble(k, 1.0).toFloat())
                    }
                    clipsList.add(
                        VideoClipItem(
                            id = cObj.optString("id", java.util.UUID.randomUUID().toString()),
                            uri = Uri.parse(uriStr),
                            uriString = uriStr,
                            title = cObj.optString("title", "Clip ${j + 1}"),
                            sourceDurationMs = cObj.optLong("sourceDurationMs", 10_000L),
                            trimStartMs = cObj.optLong("trimStartMs", 0L),
                            trimEndMs = cObj.optLong("trimEndMs", 10_000L),
                            speed = cObj.optDouble("speed", 1.0).toFloat(),
                            speedCurve = enumOrDefault(cObj.optString("speedCurve"), SpeedCurvePreset.NORMAL),
                            curvePoints = pts.ifEmpty { SpeedCurvePreset.NORMAL.points },
                            reverse = cObj.optBoolean("reverse", false),
                            isFrozenFrame = cObj.optBoolean("isFrozenFrame", false),
                            volume = cObj.optDouble("volume", 1.0).toFloat(),
                            rotationDeg = cObj.optInt("rotationDeg", 0),
                            flipHorizontal = cObj.optBoolean("flipHorizontal", false),
                            cropZoom = cObj.optDouble("cropZoom", 1.0).toFloat(),
                            filter = cObj.optString("filter", "original"),
                            fx = cObj.optString("fx", "none"),
                            transition = enumOrDefault(cObj.optString("transition"), TransitionType.NONE),
                            transitionDurationMs = cObj.optLong("transitionDurationMs", 600L)
                        )
                    )
                }

                val overlaysList = mutableListOf<TextOverlayItem>()
                val ovArr = obj.optJSONArray("overlaysSnapshot") ?: JSONArray()
                for (j in 0 until ovArr.length()) {
                    val oObj = ovArr.getJSONObject(j)
                    overlaysList.add(
                        TextOverlayItem(
                            id = oObj.optString("id", java.util.UUID.randomUUID().toString()),
                            text = oObj.optString("text", ""),
                            isSticker = oObj.optBoolean("isSticker", false),
                            isSubtitle = oObj.optBoolean("isSubtitle", false),
                            x = oObj.optDouble("x", 0.5).toFloat(),
                            y = oObj.optDouble("y", 0.8).toFloat(),
                            scale = oObj.optDouble("scale", 1.0).toFloat()
                        )
                    )
                }

                result.add(
                    ProjectDraftSummary(
                        id = obj.optString("id", java.util.UUID.randomUUID().toString()),
                        name = obj.optString("name", "Draft"),
                        updatedAt = obj.optString("updatedAt", ""),
                        clipCount = obj.optInt("clipCount", clipsList.size),
                        aspectRatio = enumOrDefault(obj.optString("aspectRatio"), CanvasAspectRatio.RATIO_9_16),
                        canvasBackground = enumOrDefault(obj.optString("canvasBackground"), CanvasBackgroundType.BLACK),
                        settings = settings,
                        clipUris = jsonArrayToStrings(obj.optJSONArray("clipUris")),
                        pipUris = jsonArrayToStrings(obj.optJSONArray("pipUris")),
                        audioUris = jsonArrayToStrings(obj.optJSONArray("audioUris")),
                        clipsSnapshot = clipsList,
                        overlaysSnapshot = overlaysList
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun jsonArrayToStrings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { idx -> arr.optString(idx, "") }.filter { it.isNotBlank() }
    }

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String?, default: T): T {
        if (name.isNullOrBlank()) return default
        return runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
