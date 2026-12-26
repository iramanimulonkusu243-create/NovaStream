package com.example.novastream.sites

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * Icônes des sites (raccourcis de l'accueil et « Sites populaires »), téléchargées une seule fois, dès la première
 * ouverture : elles s'affichent ensuite sans connexion et sans consommer de données. Elles sont rangées dans le
 * stockage de l'application, pas dans le cache : Android ne les efface pas de lui-même, et « Vider le cache » non plus.
 */
class SiteIconStore(context: Context) {
    private val directory = File(context.filesDir, "site_icons")

    private val _version = MutableStateFlow(0)

    /** Augmente à chaque icône enregistrée : l'interface relit alors les fichiers. */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** Fichier de l'icône du site [siteUrl], ou null si elle n'a pas (encore) été téléchargée. */
    fun fileFor(siteUrl: String): File? {
        val file = target(siteUrl) ?: return null
        return file.takeIf { it.isFile && it.length() > 0L }
    }

    /**
     * Télécharge les icônes qui manquent. Silencieux : hors connexion, ce sera refait au prochain lancement.
     * Chaque icône pèse quelques kilo-octets ; tout le catalogue représente moins de 500 Ko, une seule fois.
     */
    suspend fun downloadMissing(siteUrls: Collection<String>) {
        withContext(Dispatchers.IO) {
            directory.mkdirs()
            for (siteUrl in siteUrls.distinct()) {
                val file = target(siteUrl) ?: continue
                if (file.isFile && file.length() > 0L) continue
                val remote = faviconUrl(siteUrl) ?: continue
                if (download(remote, file)) _version.update { it + 1 }
            }
        }
    }

    private fun target(siteUrl: String): File? {
        val host = runCatching { URI(siteUrl).host }.getOrNull()?.lowercase()?.ifBlank { null } ?: return null
        return File(directory, host.replace(UNSAFE_NAME_CHARS, "_") + ".png")
    }

    private fun download(remoteUrl: String, destination: File): Boolean {
        val temp = File(destination.parentFile, destination.name + ".tmp")
        return try {
            val connection = URL(remoteUrl).openConnection() as HttpURLConnection
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            try {
                if (connection.responseCode != HttpURLConnection.HTTP_OK) return false
                // Une page d'erreur (HTML) ne doit jamais être gardée à la place d'une icône.
                if (connection.contentType?.startsWith("image/") != true) return false
                var total = 0L
                connection.inputStream.use { input ->
                    temp.outputStream().use { output ->
                        val buffer = ByteArray(8 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_ICON_BYTES) return false
                            output.write(buffer, 0, read)
                        }
                    }
                }
                total > 0L && temp.renameTo(destination)
            } finally {
                connection.disconnect()
                temp.delete()
            }
        } catch (e: Exception) {
            false
        }
    }

    private companion object {
        const val TIMEOUT_MS = 8_000
        const val MAX_ICON_BYTES = 200L * 1024
        val UNSAFE_NAME_CHARS = Regex("[^a-z0-9.-]")
    }
}
