package com.example.novastream.download

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Les téléchargements de flux HLS (voir [HlsJobs]) : nom, avancement, adresse du fichier terminé. Gardé sur le téléphone
 * seulement. L'avancement (octets reçus) n'est écrit qu'en mémoire ; l'état (en cours, terminé, échec) est enregistré.
 */
class HlsJobStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _items = MutableStateFlow(markInterrupted(parseHlsJobRecords(prefs.getString(KEY_ITEMS, null))))
    val items: StateFlow<List<HlsJobRecord>> = _items.asStateFlow()

    fun get(id: Long): HlsJobRecord? = _items.value.firstOrNull { it.id == id }

    @Synchronized
    fun nextId(): Long {
        val next = maxOf(prefs.getLong(KEY_LAST_ID, HLS_ID_BASE), _items.value.maxOfOrNull { it.id } ?: HLS_ID_BASE) + 1L
        prefs.edit().putLong(KEY_LAST_ID, next).apply()
        return next
    }

    /** Ajoute ou remplace un enregistrement, et l'écrit. */
    @Synchronized
    fun put(record: HlsJobRecord) {
        _items.value = withHlsRecord(_items.value, record)
        save()
    }

    /** Avancement seulement (en mémoire). */
    @Synchronized
    fun progress(id: Long, bytes: Long, totalBytes: Long) {
        _items.value = _items.value.map {
            if (it.id == id && it.state == DownloadState.RUNNING) it.copy(bytes = bytes, totalBytes = totalBytes, modifiedAt = System.currentTimeMillis()) else it
        }
    }

    @Synchronized
    fun remove(id: Long) {
        _items.value = _items.value.filterNot { it.id == id }
        save()
    }

    private fun save() {
        prefs.edit().putString(KEY_ITEMS, writeHlsJobRecords(_items.value)).apply()
    }

    private companion object {
        const val PREFS_NAME = "novastream_hls_jobs"
        const val KEY_ITEMS = "items"
        const val KEY_LAST_ID = "last_id"
    }
}
