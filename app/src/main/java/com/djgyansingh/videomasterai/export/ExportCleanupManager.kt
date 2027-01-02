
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

        if (!exportDirectory.exists() ||
            !exportDirectory.isDirectory
        ) {
            return@withContext CleanupSummary(0, 0L, 0)
        }

        val now = System.currentTimeMillis()
        val safeMaxAge = max(0L, maxAgeMs)

        val excluded = excludeFilePaths.map {
            File(it).canonicalPath
        }.toSet()

        var deletedCount = 0
        var freedBytes = 0L
        var remainingCount = 0

        val files = exportDirectory.listFiles()

        if (files == null) {
            return@withContext CleanupSummary(0, 0L, 0)
        }

        for (file in files) {

            if (!file.isFile) continue

            val canonicalPath = runCatching {
                file.canonicalPath
            }.getOrNull()

            if (canonicalPath == null ||
                canonicalPath in excluded
            ) {
                remainingCount++
                continue
            }

            val age = max(
                0L,
                now - file.lastModified()
            )

            if (age < safeMaxAge) {
                remainingCount++
                continue
            }

            val fileSize = max(0L, file.length())

            val deleted = runCatching {
                file.delete()
            }.getOrDefault(false)

            if (deleted) {
                deletedCount++
                freedBytes += fileSize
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

    suspend fun deleteExportFile(
        filePath: String
    ): Boolean = withContext(Dispatchers.IO) {

        if (filePath.isBlank()) return@withContext false

        val target = File(filePath)

        if (!target.exists() || !target.isFile) {
            return@withContext false
        }

        runCatching {
            target.delete()
        }.getOrDefault(false)
    }

    fun totalDirectorySizeBytes(
        directory: File
    ): Long {

        if (!directory.exists() ||
            !directory.isDirectory
        ) {
            return 0L
        }

        return directory.listFiles()
            ?.filter { it.isFile }
            ?.sumOf { max(0L, it.length()) }
            ?: 0L
    }
}
