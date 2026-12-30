package com.djgyansingh.videomasterai.history

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small persistent store for Video Master AI processing/export history.
 * Records are stored locally in app-private SharedPreferences.
 */
object VideoHistoryStore {

    private const val PREFS_NAME = "video_master_ai_history"
    private const val KEY_RECORDS = "records_json"
    private const val MAX_RECORDS = 200

    enum class Status { COMPLETED, FAILED }

    data class Record(
        val id: String,
        val title: String,
        val operation: String,
        val outputPath: String,
        val status: Status,
        val createdAt: Long,
        val message: String = ""
    )

    @Synchronized
    fun recordCompleted(
        context: Context,
        title: String,
        operation: String,
        outputPath: String,
        message: String = ""
    ): Record = save(
        context,
        Record(
            id = "${System.currentTimeMillis()}_${(1000..9999).random()}",
            title = title,
            operation = operation,
            outputPath = outputPath,
            status = Status.COMPLETED,
            createdAt = System.currentTimeMillis(),
            message = message
        )
    )

    @Synchronized
    fun recordFailed(
        context: Context,
        title: String,
        operation: String,
        message: String
    ): Record = save(
        context,
        Record(
            id = "${System.currentTimeMillis()}_${(1000..9999).random()}",
            title = title,
            operation = operation,
            outputPath = "",
            status = Status.FAILED,
            createdAt = System.currentTimeMillis(),
            message = message
        )
    )

    @Synchronized
    fun getRecords(context: Context): List<Record> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_RECORDS, "[]") ?: "[]"

        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val status = runCatching {
                        Status.valueOf(item.optString("status", Status.FAILED.name))
                    }.getOrDefault(Status.FAILED)
                    add(
                        Record(
                            id = item.optString("id"),
                            title = item.optString("title", "Untitled video"),
                            operation = item.optString("operation", "Export"),
                            outputPath = item.optString("outputPath"),
                            status = status,
                            createdAt = item.optLong("createdAt"),
                            message = item.optString("message")
                        )
                    )
                }
            }.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun deleteRecord(context: Context, id: String): Boolean {
        val remaining = getRecords(context).filterNot { it.id == id }
        return writeRecords(context, remaining)
    }

    @Synchronized
    fun clear(context: Context): Boolean = writeRecords(context, emptyList())

    private fun save(context: Context, record: Record): Record {
        val updated = (listOf(record) + getRecords(context))
            .distinctBy { it.id }
            .take(MAX_RECORDS)
        writeRecords(context, updated)
        return record
    }

    private fun writeRecords(context: Context, records: List<Record>): Boolean {
        val array = JSONArray()
        records.take(MAX_RECORDS).forEach { record ->
            array.put(
                JSONObject().apply {
                    put("id", record.id)
                    put("title", record.title)
                    put("operation", record.operation)
                    put("outputPath", record.outputPath)
                    put("status", record.status.name)
                    put("createdAt", record.createdAt)
                    put("message", record.message)
                }
            )
        }
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_RECORDS, array.toString())
            .commit()
    }
}
