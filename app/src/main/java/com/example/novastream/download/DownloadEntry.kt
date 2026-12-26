package com.example.novastream.download

// Données pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

enum class DownloadState { PENDING, RUNNING, PAUSED, COMPLETED, FAILED }

data class DownloadEntry(
    val id: Long,
    val title: String,
    val state: DownloadState,
    val bytes: Long,
    /** Taille totale, ou -1 tant que le serveur ne l'a pas indiquée. */
    val totalBytes: Long,
    val mimeType: String?,
    val modifiedAt: Long,
    /** Adresse locale du fichier (file:///storage/…) donnée par le gestionnaire de téléchargements, si elle est connue. */
    val localUri: String? = null
) {
    val active: Boolean get() = state == DownloadState.PENDING || state == DownloadState.RUNNING || state == DownloadState.PAUSED

    /** Avancement de 0 à 1, ou null quand la taille totale est inconnue. */
    val progress: Float? get() =
        if (totalBytes > 0L) (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}
