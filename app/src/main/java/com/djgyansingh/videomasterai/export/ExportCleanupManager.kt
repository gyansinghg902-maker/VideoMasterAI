package com.djgyansingh.videomasterai.export

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

data class CleanupSummary(
    val deletedFileCount: Int,
    val freedBytes: Long,
    val remainingFileCount: Int
)

class ExportCleanupManager {

    suspend fun cleanupStaleExports(
        exportDirectory: File,
        maxAgeMs: Long = 24L * 60L * 60L * 1000L,
        excludeFilePaths: Set<String> = emptySet()
    ): CleanupSummary = withContext(Dispatchers.IO) {
        if (!exportDirectory.exists() || !exportDirectory.isDirectory) {
            return@withContext CleanupSummary(
                deletedFileCount = 0,
                freedBytes = 0L,
                remainingFileCount = 0
            )
        }

        val now = System.currentTimeMillis()
        val safeMaxAge = max(0L, maxAgeMs)
        var deletedCount = 0
        var freedBytes = 0L
        var remainingCount = 0

        val files = exportDirectory.listFiles().orEmpty()
        for (file in files) {
            if (!file.isFile) continue
            if (file.absolutePath in excludeFilePaths) {
                remainingCount++
                continue
            }

            val ageMs = max(0L, now - file.lastModified())
            if (ageMs >= safeMaxAge) {
                val size = file.length()
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    deletedCount++
                    freedBytes += max(0L, size)
                } else {
                    remainingCount++
                }
            } else {
                remainingCount++
            }
        }

        CleanupSummary(
            deletedFileCount = deletedCount,
            freedBytes = freedBytes,
            remainingFileCount = remainingCount
        )
    }

    suspend fun deleteExportFile(filePath: String): Boolean = withContext(Dispatchers.IO) {
        if (filePath.isBlank()) return@withContext false
        val target = File(filePath)
        if (!target.exists() || !target.isFile) return@withContext false
        runCatching { target.delete() }.getOrDefault(false)
    }

    fun totalDirectorySizeBytes(directory: File): Long {
        if (!directory.exists() || !directory.isDirectory) return 0L
        return directory.listFiles()
            .orEmpty()
            .filter { it.isFile }
            .sumOf { max(0L, it.length()) }
    }
}
