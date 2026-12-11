package com.djgyansingh.videomasterai.model

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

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

                // Clips + Color Grading + Keyframes + Transitions + Speed Curves
                val clipsArr = JSONArray()
                d.clipsSnapshot.forEach { c ->
                    val kfArr = JSONArray()
                    c.keyframes.forEach { kf ->
                        kfArr.put(JSONObject().apply {
                            put("id", kf.id)
                            put("positionFraction", kf.positionFraction.toDouble())
                            put("zoom", kf.zoom.toDouble())
                            put("rotationDeg", kf.rotationDeg.toDouble())
                            put("opacity", kf.opacity.toDouble())
                        })
                    }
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
                        put("exposure", c.exposure.toDouble())
                        put("saturation", c.saturation.toDouble())
                        put("warmth", c.warmth.toDouble())
                        put("brightness", c.brightness.toDouble())
                        put("contrast", c.contrast.toDouble())
                        put("fx", c.fx)
                        put("transition", c.transition.name)
                        put("transitionDurationMs", c.transitionDurationMs)
                        put("chromaKeyEnabled", c.chromaKeyEnabled)
                        put("autoBgMatte", c.autoBgMatte)
                        put("keyframes", kfArr)
                    })
                }
                put("clipsSnapshot", clipsArr)

                // PIP Layers
                val pipArr = JSONArray()
                d.pipSnapshot.forEach { p ->
                    pipArr.put(JSONObject().apply {
                        put("id", p.id)
                        put("uriString", p.uriString)
                        put("title", p.title)
                        put("x", p.x.toDouble())
                        put("y", p.y.toDouble())
                        put("scale", p.scale.toDouble())
                        put("rotationDeg", p.rotationDeg.toDouble())
                        put("opacity", p.opacity.toDouble())
                    })
                }
                put("pipSnapshot", pipArr)

                // Audio Tracks + Beat Markers + Fades
                val audioArr = JSONArray()
                d.audioSnapshot.forEach { a ->
                    audioArr.put(JSONObject().apply {
                        put("id", a.id)
                        put("title", a.title)
                        put("uriString", a.uriString ?: JSONObject.NULL)
                        put("type", a.type)
                        put("volume", a.volume.toDouble())
                        put("fadeInSec", a.fadeInSec.toDouble())
                        put("fadeOutSec", a.fadeOutSec.toDouble())
                        put("noiseReduction", a.noiseReduction)
                        put("beatMarkersMs", JSONArray(a.beatMarkersMs))
                    })
                }
                put("audioSnapshot", audioArr)

                // Text & Stickers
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

                    val kfList = mutableListOf<ClipKeyframe>()
                    val kfArr = cObj.optJSONArray("keyframes") ?: JSONArray()
                    for (k in 0 until kfArr.length()) {
                        val kObj = kfArr.getJSONObject(k)
                        kfList.add(
                            ClipKeyframe(
                                id = kObj.optString("id", UUID.randomUUID().toString()),
                                positionFraction = kObj.optDouble("positionFraction", 0.0).toFloat(),
                                zoom = kObj.optDouble("zoom", 1.0).toFloat(),
                                rotationDeg = kObj.optDouble("rotationDeg", 0.0).toFloat(),
                                opacity = kObj.optDouble("opacity", 1.0).toFloat()
                            )
                        )
                    }

                    clipsList.add(
                        VideoClipItem(
                            id = cObj.optString("id", UUID.randomUUID().toString()),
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
                            exposure = cObj.optDouble("exposure", 0.0).toFloat(),
                            saturation = cObj.optDouble("saturation", 0.0).toFloat(),
                            warmth = cObj.optDouble("warmth", 0.0).toFloat(),
                            brightness = cObj.optDouble("brightness", 0.0).toFloat(),
                            contrast = cObj.optDouble("contrast", 0.0).toFloat(),
                            fx = cObj.optString("fx", "none"),
                            transition = enumOrDefault(cObj.optString("transition"), TransitionType.NONE),
                            transitionDurationMs = cObj.optLong("transitionDurationMs", 600L),
                            chromaKeyEnabled = cObj.optBoolean("chromaKeyEnabled", false),
                            autoBgMatte = cObj.optBoolean("autoBgMatte", false),
                            keyframes = kfList
                        )
                    )
                }

                val pipList = mutableListOf<PipLayerItem>()
                val pipArr = obj.optJSONArray("pipSnapshot") ?: JSONArray()
                for (j in 0 until pipArr.length()) {
                    val pObj = pipArr.getJSONObject(j)
                    val pUriStr = pObj.optString("uriString", "")
                    pipList.add(
                        PipLayerItem(
                            id = pObj.optString("id", UUID.randomUUID().toString()),
                            uri = Uri.parse(pUriStr),
                            uriString = pUriStr,
                            title = pObj.optString("title", "PIP ${j + 1}"),
                            x = pObj.optDouble("x", 0.5).toFloat(),
                            y = pObj.optDouble("y", 0.5).toFloat(),
                            scale = pObj.optDouble("scale", 0.4).toFloat(),
                            rotationDeg = pObj.optDouble("rotationDeg", 0.0).toFloat(),
                            opacity = pObj.optDouble("opacity", 1.0).toFloat()
                        )
                    )
                }

                val audioList = mutableListOf<AudioTrackItem>()
                val audioArr = obj.optJSONArray("audioSnapshot") ?: JSONArray()
                for (j in 0 until audioArr.length()) {
                    val aObj = audioArr.getJSONObject(j)
                    val aUriStr = if (aObj.isNull("uriString")) null else aObj.optString("uriString", "").takeIf { it.isNotBlank() }
                    val beatsArr = aObj.optJSONArray("beatMarkersMs") ?: JSONArray()
                    val beats = mutableListOf<Long>()
                    for (k in 0 until beatsArr.length()) {
                        beats.add(beatsArr.optLong(k, 0L))
                    }
                    audioList.add(
                        AudioTrackItem(
                            id = aObj.optString("id", UUID.randomUUID().toString()),
                            title = aObj.optString("title", "Audio ${j + 1}"),
                            uri = aUriStr?.let { Uri.parse(it) },
                            uriString = aUriStr,
                            type = aObj.optString("type", "music"),
                            volume = aObj.optDouble("volume", 1.0).toFloat(),
                            fadeInSec = aObj.optDouble("fadeInSec", 0.0).toFloat(),
                            fadeOutSec = aObj.optDouble("fadeOutSec", 0.0).toFloat(),
                            noiseReduction = aObj.optBoolean("noiseReduction", false),
                            beatMarkersMs = beats
                        )
                    )
                }

                val overlaysList = mutableListOf<TextOverlayItem>()
                val ovArr = obj.optJSONArray("overlaysSnapshot") ?: JSONArray()
                for (j in 0 until ovArr.length()) {
                    val oObj = ovArr.getJSONObject(j)
                    overlaysList.add(
                        TextOverlayItem(
                            id = oObj.optString("id", UUID.randomUUID().toString()),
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
                        id = obj.optString("id", UUID.randomUUID().toString()),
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
                        pipSnapshot = pipList,
                        audioSnapshot = audioList,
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
