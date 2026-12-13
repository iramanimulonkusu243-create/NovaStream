package com.example.novastream.data

import android.content.Context
import java.io.File

/**
 * Les règles de l'API YouTube limitent à 30 jours la conservation des données reçues. Les caches des réponses
 * HTTP et des images n'ont pas de date d'expiration propre : on les purge ici, au démarrage de l'application.
 */
object CacheHygiene {
    private const val PREFS_NAME = "novastream_cache_hygiene"
    private const val KEY_LAST_IMAGE_PURGE = "last_image_purge"
    private const val IMAGE_PURGE_INTERVAL_MS = 7L * 24 * 60 * 60 * 1000

    fun run(context: Context, now: Long = System.currentTimeMillis()) {
        // Cache HTTP : ses réponses ne servent que 5 minutes, inutile de les garder d'un lancement à l'autre.
        File(context.cacheDir, "http").deleteRecursively()

        // Cache d'images de Coil (dossier par défaut « image_cache »), vidé tous les 7 jours.
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastPurge = prefs.getLong(KEY_LAST_IMAGE_PURGE, 0L)
        if (now - lastPurge > IMAGE_PURGE_INTERVAL_MS) {
            File(context.cacheDir, "image_cache").deleteRecursively()
            prefs.edit().putLong(KEY_LAST_IMAGE_PURGE, now).apply()
        }
    }
}
