package com.mivqo.ai

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Keeps a second copy of the GGUF model in a user-selected SAF folder.
 * The selected folder and its file survive app updates; after reinstall the
 * user only needs to select that folder again because app preferences reset.
 */
class PersistentModelStorage(private val context: Context) {
    companion object {
        private const val PREFS = "mivqo_persistent_model"
        private const val KEY_TREE_URI = "tree_uri"
    }

    fun savedTreeUri(): Uri? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TREE_URI, null)?.let(Uri::parse)

    fun rememberFolder(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_TREE_URI, uri.toString()).apply()
    }

    private fun modelDocument(): DocumentFile? {
        val tree = savedTreeUri()?.let { DocumentFile.fromTreeUri(context, it) } ?: return null
        return tree.findFile(ModelDownloadManager.MODEL_FILE)
    }

    suspend fun syncFromApp(privateFile: File): Boolean = withContext(Dispatchers.IO) {
        if (!privateFile.isFile || privateFile.length() <= 0L) return@withContext false
        val tree = savedTreeUri()?.let { DocumentFile.fromTreeUri(context, it) } ?: return@withContext false
        var target = tree.findFile(ModelDownloadManager.MODEL_FILE)
        if (target == null) {
            target = tree.createFile("application/octet-stream", ModelDownloadManager.MODEL_FILE)
        }
        target ?: return@withContext false
        try {
            context.contentResolver.openOutputStream(target.uri, "wt")?.use { output ->
                privateFile.inputStream().use { input -> input.copyTo(output) }
            } ?: return@withContext false
            target.length() == privateFile.length()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun restoreToApp(privateFile: File): Boolean = withContext(Dispatchers.IO) {
        if (privateFile.isFile && privateFile.length() > 0L) return@withContext true
        val source = modelDocument() ?: return@withContext false
        if (!source.isFile || source.length() <= 0L) return@withContext false
        try {
            privateFile.parentFile?.mkdirs()
            context.contentResolver.openInputStream(source.uri)?.use { input ->
                privateFile.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext false
            if (privateFile.length() == source.length()) true else {
                privateFile.delete()
                false
            }
        } catch (_: Exception) {
            privateFile.delete()
            false
        }
    }

    fun hasSavedModel(): Boolean = (modelDocument()?.length() ?: 0L) > 0L
}
