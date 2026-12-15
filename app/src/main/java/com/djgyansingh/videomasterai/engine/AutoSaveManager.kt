package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.VideoProject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AutoSaveStatus {
    IDLE,
    SAVING,
    SAVED,
    ERROR
}

class AutoSaveManager(
    private val repository: ProjectStorageRepository,
    private val intervalMs: Long = 5_000L
) {
    private val _status = MutableStateFlow(AutoSaveStatus.IDLE)
    val status: StateFlow<AutoSaveStatus> = _status.asStateFlow()

    private var periodicJob: Job? = null
    private var latestProjectProvider: (() -> VideoProject?)? = null

    fun startPeriodicAutoSave(
        scope: CoroutineScope,
        projectProvider: () -> VideoProject?
    ) {
        latestProjectProvider = projectProvider
        periodicJob?.cancel()
        periodicJob = scope.launch {
            while (isActive) {
                delay(intervalMs)
                val current = latestProjectProvider?.invoke()
                if (current != null) {
                    saveNow(current)
                }
            }
        }
    }

    suspend fun saveNow(project: VideoProject): Boolean {
        return try {
            _status.value = AutoSaveStatus.SAVING
            val updated = project.copy(updatedAtEpochMs = System.currentTimeMillis())
            repository.saveDraft(updated)
            _status.value = AutoSaveStatus.SAVED
            true
        } catch (_: Exception) {
            _status.value = AutoSaveStatus.ERROR
            false
        }
    }

    suspend fun recoverLatestDraft(projectId: String): VideoProject? {
        return try {
            repository.loadDraft(projectId)
        } catch (_: Exception) {
            null
        }
    }

    fun stopPeriodicAutoSave() {
        periodicJob?.cancel()
        periodicJob = null
        _status.value = AutoSaveStatus.IDLE
    }
}
