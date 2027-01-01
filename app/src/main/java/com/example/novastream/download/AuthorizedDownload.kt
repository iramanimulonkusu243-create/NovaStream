package com.example.novastream.download

import android.Manifest
import android.app.DownloadManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.webkit.URLUtil
import androidx.core.content.ContextCompat
import com.example.novastream.R
import com.example.novastream.util.isHttpsUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

/**
 * Téléchargement d'un fichier dont l'utilisateur a le droit : lien direct https uniquement.
 * Ne sert jamais à récupérer des vidéos YouTube (interdit par les conditions d'utilisation de YouTube).
 */
object AuthorizedDownload {
    data class Prepared(
        val uri: Uri,
        val fileName: String,
        val mimeType: String?,
        /** En-têtes envoyés avec la requête (User-Agent, Referer, Cookie du site) ; vide pour un lien direct simple. */
        val headers: Map<String, String> = emptyMap(),
        /** Dossier public d'Android où le fichier est enregistré (dans son sous-dossier NovaStream). */
        val folder: SaveFolder = SaveFolder.DOWNLOADS
    )

    sealed interface Outcome {
        data class Queued(val downloadId: Long) : Outcome
        data object PermissionDenied : Outcome
        data object Failed : Outcome
    }

    /** Valide le lien et détermine le nom du fichier (en-tête Content-Disposition, type MIME, sinon URL). */
    suspend fun prepare(rawUrl: String): Prepared? = withContext(Dispatchers.IO) {
        if (!isHttpsUrl(rawUrl)) return@withContext null
        val url = rawUrl.trim()
        var disposition: String? = null
        var mimeType: String? = null
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = true
            }
            try {
                disposition = connection.getHeaderField("Content-Disposition")
                mimeType = connection.contentType?.substringBefore(';')?.trim()?.takeIf { it.isNotEmpty() }
            } finally {
                connection.disconnect()
            }
        }
        val guessedName = URLUtil.guessFileName(url, disposition, mimeType)
        Prepared(
            uri = Uri.parse(url),
            fileName = sanitizeFileName(guessedName),
            mimeType = mimeType?.takeIf { it != "application/octet-stream" }
        )
    }

    /** Sur Android 9 et inférieur, l'écriture dans Téléchargements demande une autorisation. */
    fun needsLegacyStoragePermission(context: Context): Boolean =
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

    /**
     * Lance le téléchargement. [showProgress] (menu Notifications) : vrai = une notification suit l'avancement puis
     * prévient à la fin ; faux = seulement la notification de fin.
     */
    fun enqueue(context: Context, prepared: Prepared, showProgress: Boolean = true): Outcome {
        return try {
            // Dernière barrière de sécurité : uniquement les fichiers HTTPS directs, jamais les hôtes YouTube.
            if (!prepared.uri.scheme.equals("https", ignoreCase = true) || isYouTubeHost(prepared.uri.host)) {
                return Outcome.Failed
            }
            val manager = context.applicationContext
                .getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return Outcome.Failed

            val visibility = if (showProgress) {
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            } else {
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_ONLY_COMPLETION
            }
            val request = DownloadManager.Request(prepared.uri)
                .setTitle(prepared.fileName)
                .setDescription(context.getString(R.string.download_notification_description))
                .setNotificationVisibility(visibility)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(
                    prepared.folder.publicDir,
                    "$SAVE_SUBFOLDER/${prepared.fileName}"
                )
            prepared.mimeType?.let { request.setMimeType(it) }
            prepared.headers.forEach { (name, value) ->
                // Une valeur avec un retour à la ligne serait refusée : les en-têtes sont nettoyés avant l'envoi.
                request.addRequestHeader(name, value.replace("\r", "").replace("\n", ""))
            }

            val id = manager.enqueue(request)
            if (id > 0L) Outcome.Queued(id) else Outcome.Failed
        } catch (e: SecurityException) {
            Outcome.PermissionDenied
        } catch (e: Exception) {
            // Android peut aussi refuser la destination ou l'état du stockage avant même l'appel à enqueue().
            Outcome.Failed
        }
    }
}
