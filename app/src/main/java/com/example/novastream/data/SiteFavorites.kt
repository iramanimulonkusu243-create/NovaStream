package com.example.novastream.data

import android.content.Context

/**
 * Sites favoris (étoile du catalogue « Sites populaires »), gardés sur le téléphone par leur nom. Lus et modifiés
 * par le catalogue et par l'écran Favoris du menu : un seul endroit pour le fichier et la clé de stockage.
 */
object SiteFavorites {
    private const val PREFS_NAME = "novastream_sites"
    private const val KEY_FAVORITES = "favorites"

    fun read(context: Context): Set<String> =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun write(context: Context, names: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_FAVORITES, names).apply()
    }
}
