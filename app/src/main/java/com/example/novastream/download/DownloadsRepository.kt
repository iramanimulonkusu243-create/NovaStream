package com.example.novastream.download

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

enum class DownloadState { PENDING, RUNNING, PAUSED, COMPLETED, FAILED }

data class DownloadEntry(
    val id: Long,
    val title: String,
    val state: DownloadState,
    val bytes: Long,
    /** Taille totale, ou -1 tant que le serveur ne l'a pas indiquée. */
    val totalBytes: Long,
    val mimeType: String?,
    val modifiedAt: Long
) {
    val active: Boolean get() = state == DownloadState.PENDING || state == DownloadState.RUNNING || state == DownloadState.PAUSED

    /** Avancement de 0 à 1, ou null quand la taille totale est inconnue. */
    val progress: Float? get() =
        if (totalBytes > 0L) (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

/**
 * Les téléchargements de fichiers lancés par NovaStream (liens directs https, via le gestionnaire de
 * téléchargements d'Android). Android ne montre à chaque application que ses propres téléchargements.
 */
class DownloadsRepository(context: Context) {
    private val manager = context.applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager

    fun list(): List<DownloadEntry> {
        val cursor = try {
            manager.query(DownloadManager.Query())
        } catch (e: Exception) {
            null
        } ?: return emptyList()
        val entries = ArrayList<DownloadEntry>()
        cursor.use { c ->
            val id = c.getColumnIndex(DownloadManager.COLUMN_ID)
            val title = c.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val status = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val bytes = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val total = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val mime = c.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
            val modified = c.getColumnIndex(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)
            if (id < 0 || status < 0) return emptyList()
            while (c.moveToNext()) {
                entries += DownloadEntry(
                    id = c.getLong(id),
                    title = if (title >= 0) c.getString(title).orEmpty() else "",
                    state = stateOf(c.getInt(status)),
                    bytes = if (bytes >= 0) c.getLong(bytes) else 0L,
                    totalBytes = if (total >= 0) c.getLong(total) else -1L,
                    mimeType = if (mime >= 0) c.getString(mime)?.takeIf { it.isNotBlank() } else null,
                    modifiedAt = if (modified >= 0) c.getLong(modified) else 0L
                )
            }
        }
        return entries.sortedByDescending { it.modifiedAt }
    }

    /** Nombre de téléchargements en attente, en cours ou en pause (pastille de l'accueil). */
    fun activeCount(): Int {
        val query = DownloadManager.Query().setFilterByStatus(
            DownloadManager.STATUS_PENDING or DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PAUSED
        )
        val cursor = try {
            manager.query(query)
        } catch (e: Exception) {
            null
        } ?: return 0
        return cursor.use { it.count }
    }

    /** Adresse du fichier terminé, lisible par NovaStream (content://…), ou null s'il n'existe plus. */
    fun uriFor(id: Long): Uri? = try {
        manager.getUriForDownloadedFile(id)
    } catch (e: Exception) {
        null
    }

    /** Annule un téléchargement en cours, ou supprime le fichier d'un téléchargement terminé. */
    fun remove(id: Long) {
        try {
            manager.remove(id)
        } catch (e: Exception) {
            // Déjà supprimé : rien à faire.
        }
    }

    /** La liste, actualisée toutes les 1,5 seconde tant que quelqu'un l'observe (l'écran Téléchargements est ouvert). */
    fun entries(): Flow<List<DownloadEntry>> = flow {
        while (true) {
            emit(list())
            delay(LIST_INTERVAL_MS)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    /** Le nombre de téléchargements actifs : vérifié toutes les 2 secondes pendant un téléchargement, sinon toutes les 8 secondes. */
    fun activeCountFlow(): Flow<Int> = flow {
        while (true) {
            val count = activeCount()
            emit(count)
            delay(if (count > 0) BUSY_INTERVAL_MS else IDLE_INTERVAL_MS)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    private fun stateOf(status: Int): DownloadState = when (status) {
        DownloadManager.STATUS_PENDING -> DownloadState.PENDING
        DownloadManager.STATUS_RUNNING -> DownloadState.RUNNING
        DownloadManager.STATUS_PAUSED -> DownloadState.PAUSED
        DownloadManager.STATUS_SUCCESSFUL -> DownloadState.COMPLETED
        else -> DownloadState.FAILED
    }

    private companion object {
        const val LIST_INTERVAL_MS = 1_500L
        const val BUSY_INTERVAL_MS = 2_000L
        const val IDLE_INTERVAL_MS = 8_000L
    }
}
