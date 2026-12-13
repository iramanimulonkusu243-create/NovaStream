package com.example.novastream.youtube

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Dernière première page de chaque liste (catégorie ou recherche), pour afficher quelque chose tout de suite
 * et hors connexion. Les règles de l'API YouTube interdisent de garder ces données plus de 30 jours :
 * ici elles expirent après 7 jours, sont limitées à [MAX_ENTRIES] listes et purgées au démarrage de l'app.
 */
class FeedCache(
    context: Context,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(query: String, categoryId: String): YouTubeFeedResult? {
        val raw = prefs.getString(key(query, categoryId), null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val age = now() - root.optLong("savedAt", 0L)
            val sameList = root.optString("query") == normalize(query) && root.optString("category") == categoryId
            if (age !in 0..MAX_AGE_MS || !sameList) {
                null
            } else {
                val videos = parseVideoList(root.optJSONArray("items"))
                if (videos.isEmpty()) {
                    null
                } else {
                    YouTubeFeedResult(videos, root.optString("nextPageToken").takeIf { it.isNotBlank() })
                }
            }
        }.getOrNull()
    }

    fun write(query: String, categoryId: String, result: YouTubeFeedResult) {
        if (result.videos.isEmpty()) return
        val items = JSONArray()
        result.videos.forEach { items.put(it.toJson()) }
        val json = JSONObject()
            .put("savedAt", now())
            .put("query", normalize(query))
            .put("category", categoryId)
            .put("items", items)
            .put("nextPageToken", result.nextPageToken.orEmpty())
            .toString()
        prefs.edit().putString(key(query, categoryId), json).apply()
    }

    /** Supprime les listes expirées, puis les plus anciennes au-delà de [MAX_ENTRIES]. */
    fun prune() {
        val cutoff = now() - MAX_AGE_MS
        val saved = prefs.all.map { (name, value) ->
            val savedAt = runCatching { JSONObject(value as String).optLong("savedAt", 0L) }.getOrDefault(0L)
            name to savedAt
        }
        val editor = prefs.edit()
        saved.filter { it.second < cutoff }.forEach { editor.remove(it.first) }
        saved.filter { it.second >= cutoff }
            .sortedByDescending { it.second }
            .drop(MAX_ENTRIES)
            .forEach { editor.remove(it.first) }
        editor.apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private fun normalize(query: String) = query.trim().lowercase()

    private fun key(query: String, categoryId: String) = "feed_" + (normalize(query) + "|" + categoryId).hashCode()

    private companion object {
        const val PREFS_NAME = "novastream_youtube_feed_cache"
        const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000
        const val MAX_ENTRIES = 30
    }
}
