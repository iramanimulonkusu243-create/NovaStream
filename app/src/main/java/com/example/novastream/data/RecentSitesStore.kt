package com.example.novastream.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class RecentSite(val title: String, val url: String)

/**
 * Sites ouverts depuis NovaStream (les plus récents en premier).
 * Les pages visitées ensuite dans le navigateur ne sont pas connues de l'app et ne sont jamais enregistrées.
 */
class RecentSitesStore(context: Context) {
    private val prefs = context.getSharedPreferences("novastream_recent_sites", Context.MODE_PRIVATE)

    fun read(): List<RecentSite> {
        val raw = prefs.getString(KEY_ENTRIES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val url = item.optString("url")
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        add(RecentSite(item.optString("title").ifBlank { url }, url))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun add(title: String, url: String): List<RecentSite> {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return read()
        val updated = (listOf(RecentSite(title.ifBlank { url }, url)) + read().filterNot { it.url == url })
            .take(MAX_ITEMS)
        write(updated)
        return updated
    }

    /** Retire un site de la liste (écran Historique du menu) ; renvoie la liste à jour. */
    fun remove(url: String): List<RecentSite> {
        val updated = read().filterNot { it.url == url }
        write(updated)
        return updated
    }

    fun clear() {
        prefs.edit().remove(KEY_ENTRIES).apply()
    }

    private fun write(sites: List<RecentSite>) {
        val array = JSONArray()
        sites.forEach { site -> array.put(JSONObject().put("title", site.title).put("url", site.url)) }
        prefs.edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    private companion object {
        const val KEY_ENTRIES = "entries"
        const val MAX_ITEMS = 12
    }
}
