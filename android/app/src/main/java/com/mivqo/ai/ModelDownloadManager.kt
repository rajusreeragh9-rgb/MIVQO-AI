package com.mivqo.ai

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File

/**
 * Downloads the optional GGUF model to app-private external storage.
 * This only manages the model file; it does not run inference.
 */
class ModelDownloadManager(private val context: Context) {
    companion object {
        const val MODEL_URL = "https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF/resolve/main/qwen2.5-1.5b-instruct-q4_k_m.gguf"
        const val MODEL_FILE = "qwen2.5-1.5b-instruct-q4_k_m.gguf"
        private const val PREFS = "mivqo_model"
        private const val KEY_DOWNLOAD_ID = "download_id"
    }

    data class Status(
        val state: State,
        val downloadedBytes: Long = 0,
        val totalBytes: Long = -1,
        val reason: Int = 0
    ) {
        enum class State { NOT_DOWNLOADED, QUEUED, DOWNLOADING, PAUSED, COMPLETE, FAILED }
        val progressPercent: Int
            get() = if (totalBytes > 0) ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100) else 0
    }

    private val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun startDownload(): Long {
        val request = DownloadManager.Request(Uri.parse(MODEL_URL))
            .setTitle("MIVQO AI Offline Model")
            .setDescription("Downloading Qwen 1.5B GGUF model (about 1.12 GB)")
            .setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI or DownloadManager.Request.NETWORK_MOBILE)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, MODEL_FILE)
        val id = downloadManager.enqueue(request)
        prefs.edit().putLong(KEY_DOWNLOAD_ID, id).apply()
        return id
    }

    fun currentStatus(): Status {
        val modelFile = modelFile()
        if (modelFile.exists() && modelFile.length() > 0L) {
            val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
            if (id == -1L) return Status(Status.State.COMPLETE, modelFile.length(), modelFile.length())
        }
        val id = prefs.getLong(KEY_DOWNLOAD_ID, -1L)
        if (id == -1L) return if (modelFile.exists()) Status(Status.State.COMPLETE, modelFile.length(), modelFile.length()) else Status(Status.State.NOT_DOWNLOADED)
        val query = DownloadManager.Query().setFilterById(id)
        downloadManager.query(query).use { cursor ->
            if (cursor == null || !cursor.moveToFirst()) return Status(Status.State.NOT_DOWNLOADED)
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val reasonIndex = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
            val reason = if (reasonIndex >= 0) cursor.getInt(reasonIndex) else 0
            val state = when (status) {
                DownloadManager.STATUS_PENDING -> Status.State.QUEUED
                DownloadManager.STATUS_RUNNING -> Status.State.DOWNLOADING
                DownloadManager.STATUS_PAUSED -> Status.State.PAUSED
                DownloadManager.STATUS_SUCCESSFUL -> Status.State.COMPLETE
                DownloadManager.STATUS_FAILED -> Status.State.FAILED
                else -> Status.State.NOT_DOWNLOADED
            }
            return Status(state, downloaded, total, reason)
        }
    }

    fun modelFile(): File = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), MODEL_FILE)
}
