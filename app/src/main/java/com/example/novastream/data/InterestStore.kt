package com.example.novastream.data

import android.content.Context
import com.example.novastream.youtube.InterestProfile
import com.example.novastream.youtube.InterestWeights
import com.example.novastream.youtube.YouTubeVideo
import org.json.JSONArray
import org.json.JSONObject

/**
 * Ce qui intéresse l'utilisateur (catégories et chaînes), appris à partir de ce qu'il fait dans NovaStream :
 * vidéos ouvertes, enregistrées, résultats de ses recherches. Les données restent sur le téléphone : elles ne sont
 * jamais envoyées au serveur (qui ne reçoit que « quelles catégories populaires ? »). Désactivable dans Paramètres.
 */
class InterestStore(
    context: Context,
    private val enabled: () -> Boolean,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val prefs = context.getSharedPreferences("novastream_interests", Context.MODE_PRIVATE)

    private var profile: InterestProfile = readProfile()
    private var watched: List<String> = readWatched()

    /** Vrai quand l'utilisateur laisse NovaStream apprendre de ses usages (réglage « Pour vous »). */
    fun isEnabled(): Boolean = enabled()

    /** Centres d'intérêt actuels, vides si la personnalisation est désactivée. */
    @Synchronized
    fun currentProfile(): InterestProfile = if (enabled()) profile.decayedTo(clock()) else InterestProfile()

    /** Dernières vidéos ouvertes : elles passent après les autres dans « Pour vous ». */
    @Synchronized
    fun watchedIds(): Set<String> = if (enabled()) watched.toSet() else emptySet()

    @Synchronized
    fun recordWatch(video: YouTubeVideo) {
        if (!enabled()) return
        profile = profile.record(video, InterestWeights.WATCH, clock())
        watched = (listOf(video.id) + watched.filterNot { it == video.id }).take(MAX_WATCHED)
        save()
    }

    @Synchronized
    fun recordSave(video: YouTubeVideo) {
        if (!enabled()) return
        profile = profile.record(video, InterestWeights.SAVE, clock())
        save()
    }

    /** Les premiers résultats d'une recherche orientent vers la catégorie du sujet cherché. */
    @Synchronized
    fun recordSearch(results: List<YouTubeVideo>) {
        if (!enabled() || results.isEmpty()) return
        val now = clock()
        results.take(InterestWeights.SEARCH_RESULTS_COUNTED).forEach {
            profile = profile.record(it, InterestWeights.SEARCH_RESULT, now)
        }
        save()
    }

    @Synchronized
    fun recordCategory(categoryId: String) {
        if (!enabled()) return
        profile = profile.recordCategory(categoryId, InterestWeights.CATEGORY_TAP, clock())
        save()
    }

    /** Oublie tout ce qui a été appris. */
    @Synchronized
    fun clear() {
        profile = InterestProfile()
        watched = emptyList()
        prefs.edit().clear().apply()
    }

    private fun save() {
        val json = JSONObject()
            .put("updatedAt", profile.updatedAt)
            .put("categories", profile.categories.toJson())
            .put("channels", profile.channels.toJson())
            .put("watched", JSONArray(watched))
        prefs.edit().putString(KEY_STATE, json.toString()).apply()
    }

    private fun readRoot(): JSONObject? {
        val raw = prefs.getString(KEY_STATE, null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun readProfile(): InterestProfile {
        val root = readRoot() ?: return InterestProfile()
        return runCatching {
            InterestProfile(
                categories = root.optJSONObject("categories").toMap(),
                channels = root.optJSONObject("channels").toMap(),
                updatedAt = root.optLong("updatedAt", 0L)
            )
        }.getOrDefault(InterestProfile())
    }

    private fun readWatched(): List<String> {
        val array = readRoot()?.optJSONArray("watched") ?: return emptyList()
        return buildList {
            for (index in 0 until array.length()) {
                val id = array.optString(index)
                if (id.isNotBlank()) add(id)
            }
        }.take(MAX_WATCHED)
    }

    private fun Map<String, Double>.toJson(): JSONObject {
        val json = JSONObject()
        forEach { (key, value) -> json.put(key, value) }
        return json
    }

    private fun JSONObject?.toMap(): Map<String, Double> {
        if (this == null) return emptyMap()
        val result = LinkedHashMap<String, Double>()
        val names = keys()
        while (names.hasNext()) {
            val name = names.next()
            val weight = optDouble(name, 0.0)
            if (weight > 0.0) result[name] = weight
        }
        return result
    }

    private companion object {
        const val KEY_STATE = "state"
        const val MAX_WATCHED = 100
    }
}
