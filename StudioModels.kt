fun exportToMp4(context: Context, resolution: ExportResolution) {
    val s = _state.value

    if (s.clips.isEmpty()) {
        _state.value = s.copy(statusMessage = "Import a video first")
        return
    }

    if (s.exporting) return

    val file = File(
        context.getExternalFilesDir(null) ?: context.filesDir,
        "VideoMaster_${System.currentTimeMillis()}_${resolution.label}_${s.exportFps.fps}fps.mp4"
    )

    _state.value = s.copy(
        exporting = true,
        statusMessage = "Exporting ${resolution.label}..."
    )

    try {
        Media3ExportEngine.exportProject(
            context = context,
            clips = s.clips,
            pipLayers = s.pipLayers,
            audioTracks = s.audioTracks,
            ratio = s.ratio,
            resolution = resolution,
            fps = s.exportFps,
            bitrateMbps = s.bitrateMbps,
            outputFile = file,
            onCompleted = { output ->
                val record = ExportHistoryRecord(
                    id = UUID.randomUUID().toString(),
                    title = s.title,
                    resolution = resolution,
                    fps = s.exportFps.fps,
                    bitrateMbps = s.bitrateMbps,
                    ratio = s.ratio,
                    file = output,
                    createdAt = System.currentTimeMillis()
                )

                _state.value = _state.value.copy(
                    exporting = false,
                    exportHistory = listOf(record) +
                        _state.value.exportHistory,
                    statusMessage = "Export completed: ${output.name}"
                )
            },
            onError = { error ->
                _state.value = _state.value.copy(
                    exporting = false,
                    statusMessage = "Export failed: ${error.localizedMessage}"
                )
            }
        )
    } catch (error: Exception) {
        _state.value = _state.value.copy(
            exporting = false,
            statusMessage = "Export failed: ${error.localizedMessage}"
        )
    }
}
