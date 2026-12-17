package com.example.novastream.data

import android.content.Context
import java.io.File

/**
 * Les règles de l'API YouTube limitent à 30 jours la conservation des données reçues. Les caches des réponses
 * HTTP et des images n'ont pas de date d'expiration propre : on les purge ici, au démarrage de l'application.
 *
 * Les images (miniatures, photos de chaînes) sont rangées dans le stockage de l'application, et non dans le cache
 * qu'Android peut effacer à tout moment : elles restent ainsi visibles sans connexion, pendant 25 jours.
 */
object CacheHygiene {
    /** Dossier du cache d'images de Coil, dans le stockage de l'application. */
    const val IMAGE_CACHE_DIRECTORY = "image_cache"

    /** 25 jours : une marge de sécurité sous les 30 jours des règles de l'API YouTube. */
    const val IMAGE_PURGE_INTERVAL_MS = 25L * 24 * 60 * 60 * 1000

    private const val PREFS_NAME = "novastream_cache_hygiene"
    private const val KEY_LAST_IMAGE_PURGE = "last_image_purge"

    fun run(context: Context, now: Long = System.currentTimeMillis()) {
        // Cache HTTP : ses réponses ne servent que 5 minutes, inutile de les garder d'un lancement à l'autre.
        File(context.cacheDir, "http").deleteRecursively()

        // Ancien emplacement du cache d'images (cache d'Android) : il n'est plus utilisé.
        File(context.cacheDir, IMAGE_CACHE_DIRECTORY).deleteRecursively()

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastPurge = prefs.getLong(KEY_LAST_IMAGE_PURGE, 0L)
        if (now - lastPurge > IMAGE_PURGE_INTERVAL_MS) {
            File(context.filesDir, IMAGE_CACHE_DIRECTORY).deleteRecursively()
            prefs.edit().putLong(KEY_LAST_IMAGE_PURGE, now).apply()
        }
    }
}
