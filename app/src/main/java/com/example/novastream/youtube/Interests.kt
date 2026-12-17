package com.example.novastream.youtube

import com.example.novastream.util.parseIsoInstantMillis
import kotlin.math.pow

// Centres d'intérêt de l'utilisateur et classement « Pour vous ». Fonctions pures, sans Android : testées sur la JVM.
//
// Comme sur YouTube, ce que l'utilisateur cherche, regarde et enregistre oriente ce qu'on lui propose ensuite. La
// différence : tout est calculé ET gardé sur son téléphone. YouTube ne donne à aucune application l'accès à l'historique
// de recherche ou de visionnage d'un compte Google, donc rien n'est lu chez YouTube ni envoyé à NovaStream.

const val HOUR_MS = 60L * 60 * 1000
private const val DAY_MS = 24L * HOUR_MS

/** Les intérêts perdent la moitié de leur poids en deux semaines : le fil suit les envies récentes. */
private const val HALF_LIFE_MS = 14L * DAY_MS
private const val MIN_WEIGHT = 0.05
private const val MIN_CATEGORY_WEIGHT = 0.5
private const val MAX_CATEGORIES = 12
private const val MAX_CHANNELS = 40

/** Part du poids d'un signal reportée sur la chaîne de la vidéo (l'autre part va à sa catégorie). */
private const val CHANNEL_SHARE = 0.7

/** Poids des gestes de l'utilisateur. */
object InterestWeights {
    /** Ouvrir une vidéo. */
    const val WATCH = 3.0

    /** Enregistrer une vidéo dans ses dossiers. */
    const val SAVE = 4.0

    /** Chacun des premiers résultats d'une recherche : le sujet cherché oriente vers la catégorie de ce qu'il trouve. */
    const val SEARCH_RESULT = 0.3

    /** Toucher une catégorie (Musique, Sport…) sur l'accueil. */
    const val CATEGORY_TAP = 1.0

    /** Nombre de résultats de recherche pris en compte. */
    const val SEARCH_RESULTS_COUNTED = 5
}

data class InterestProfile(
    /** Poids par catégorie YouTube (« 10 » = musique). */
    val categories: Map<String, Double> = emptyMap(),
    /** Poids par chaîne (identifiant de chaîne). */
    val channels: Map<String, Double> = emptyMap(),
    /** Instant (ms) auquel les poids ont été calculés. */
    val updatedAt: Long = 0L
) {
    val isEmpty: Boolean get() = categories.isEmpty() && channels.isEmpty()

    /** Poids ramenés à l'instant [now] : ils diminuent avec le temps (demi-vie de 14 jours). */
    fun decayedTo(now: Long): InterestProfile {
        val elapsed = now - updatedAt
        if (updatedAt <= 0L || elapsed <= 0L) return copy(updatedAt = now)
        val factor = 0.5.pow(elapsed.toDouble() / HALF_LIFE_MS)
        return InterestProfile(categories.scaled(factor), channels.scaled(factor), now)
    }

    /** Ajoute un signal pour cette vidéo : sa catégorie et sa chaîne. */
    fun record(video: YouTubeVideo, weight: Double, now: Long): InterestProfile {
        val base = decayedTo(now)
        return InterestProfile(
            categories = if (video.categoryId.isBlank()) base.categories else base.categories.adding(video.categoryId, weight),
            channels = if (video.channelId.isBlank()) base.channels else base.channels.adding(video.channelId, weight * CHANNEL_SHARE),
            updatedAt = now
        ).trimmed()
    }

    /** Ajoute un signal pour une catégorie seule (toucher « Musique » sur l'accueil). */
    fun recordCategory(categoryId: String, weight: Double, now: Long): InterestProfile {
        if (categoryId.isBlank()) return decayedTo(now)
        val base = decayedTo(now)
        return InterestProfile(base.categories.adding(categoryId, weight), base.channels, now).trimmed()
    }

    /** Les catégories préférées, la plus forte d'abord. Un signal très faible ne suffit pas à en faire une préférence. */
    fun topCategories(limit: Int): List<String> =
        categories.filterValues { it >= MIN_CATEGORY_WEIGHT }
            .entries.sortedByDescending { it.value }
            .take(limit)
            .map { it.key }

    private fun trimmed() = copy(categories = categories.top(MAX_CATEGORIES), channels = channels.top(MAX_CHANNELS))
}

private fun Map<String, Double>.scaled(factor: Double): Map<String, Double> =
    mapValues { it.value * factor }.filterValues { it >= MIN_WEIGHT }

private fun Map<String, Double>.adding(key: String, weight: Double): Map<String, Double> =
    this + (key to (getOrDefault(key, 0.0) + weight))

private fun Map<String, Double>.top(limit: Int): Map<String, Double> =
    if (size <= limit) this else entries.sortedByDescending { it.value }.take(limit).associate { it.key to it.value }

/**
 * Nombre pseudo-aléatoire stable dans [0 ; 1[ pour cette vidéo pendant cette heure : l'ordre du fil change à chaque
 * heure, sans bouger tant que l'heure ne change pas (le fil ne se mélange pas à chaque retour sur l'accueil).
 */
internal fun hourlyJitter(hourSeed: Long, videoId: String): Double {
    var x = hourSeed xor (videoId.hashCode().toLong() * -7046029254386353131L)
    x = (x xor (x ushr 30)) * -4658895280553007687L
    x = (x xor (x ushr 27)) * -7723592293110705685L
    x = x xor (x ushr 31)
    return (x ushr 11).toDouble() / (1L shl 53).toDouble()
}

private fun freshnessBonus(publishedAt: String, now: Long): Double {
    val published = parseIsoInstantMillis(publishedAt) ?: return 0.0
    val age = now - published
    return when {
        age < 0 -> 0.0
        age < 2 * DAY_MS -> 0.4
        age < 7 * DAY_MS -> 0.2
        else -> 0.0
    }
}

/**
 * Classe des vidéos pour l'accueil « Pour vous » : d'abord celles qui correspondent aux catégories et aux chaînes
 * qui intéressent l'utilisateur, ou à ses recherches ([searchIds]), puis les tendances ([trendingIds]) ; les vidéos
 * déjà vues passent après ; un peu de hasard, stable pendant une heure, renouvelle le fil à chaque heure.
 */
fun rankForYou(
    videos: List<YouTubeVideo>,
    profile: InterestProfile,
    nowMillis: Long,
    watchedIds: Set<String> = emptySet(),
    trendingIds: Set<String> = emptySet(),
    searchIds: Set<String> = emptySet()
): List<YouTubeVideo> {
    val hourSeed = nowMillis / HOUR_MS
    val maxCategory = profile.categories.values.maxOrNull() ?: 0.0
    val maxChannel = profile.channels.values.maxOrNull() ?: 0.0

    fun score(video: YouTubeVideo): Double {
        val category = if (maxCategory > 0.0) 2.0 * (profile.categories[video.categoryId] ?: 0.0) / maxCategory else 0.0
        val channel = if (maxChannel > 0.0) 1.5 * (profile.channels[video.channelId] ?: 0.0) / maxChannel else 0.0
        return category + channel +
            (if (video.id in trendingIds) 0.6 else 0.0) +
            (if (video.id in searchIds) 2.0 else 0.0) +
            (if (video.live == LiveStatus.LIVE) 0.3 else 0.0) +
            freshnessBonus(video.publishedAt, nowMillis) -
            (if (video.id in watchedIds) 2.5 else 0.0) +
            1.2 * hourlyJitter(hourSeed, video.id)
    }

    val ranked = videos.withIndex()
        .map { (index, video) -> Triple(index, video, score(video)) }
        .sortedWith(compareByDescending<Triple<Int, YouTubeVideo, Double>> { it.third }.thenBy { it.first })
        .map { it.second }
    return spreadChannels(ranked)
}

/** Évite deux vidéos de suite de la même chaîne quand une autre est disponible, sans changer l'ordre du reste. */
internal fun spreadChannels(ranked: List<YouTubeVideo>): List<YouTubeVideo> {
    val remaining = ranked.toMutableList()
    val result = ArrayList<YouTubeVideo>(ranked.size)
    while (remaining.isNotEmpty()) {
        val lastChannel = result.lastOrNull()?.channelId.orEmpty()
        val index = remaining.indexOfFirst { it.channelId.isBlank() || it.channelId != lastChannel }
        result += remaining.removeAt(if (index < 0) 0 else index)
    }
    return result
}

/** Nombre maximal de vidéos du premier écran « Pour vous » (le fil continue ensuite avec les tendances). */
const val FOR_YOU_LIMIT = 60

/**
 * Compose « Pour vous » : vidéos issues des recherches récentes de l'utilisateur ([fromSearches]), des catégories qu'il
 * aime ([byCategory]) et des tendances ([trending]), sans doublons ni directs programmés, classées par [rankForYou].
 */
fun blendForYou(
    trending: List<YouTubeVideo>,
    byCategory: List<List<YouTubeVideo>>,
    fromSearches: List<YouTubeVideo>,
    profile: InterestProfile,
    watchedIds: Set<String>,
    nowMillis: Long,
    limit: Int = FOR_YOU_LIMIT
): List<YouTubeVideo> {
    val candidates = (fromSearches + byCategory.flatten() + trending)
        .filter { it.live != LiveStatus.UPCOMING }
        .distinctBy { it.id }
    return rankForYou(
        videos = candidates,
        profile = profile,
        nowMillis = nowMillis,
        watchedIds = watchedIds,
        trendingIds = trending.map { it.id }.toSet(),
        searchIds = fromSearches.map { it.id }.toSet()
    ).take(limit)
}

/** [count] éléments pris à la suite dans [items], en commençant à un rang qui change à chaque heure. */
fun <T> rotatedForHour(items: List<T>, hourSeed: Long, count: Int): List<T> {
    if (items.isEmpty() || count <= 0) return emptyList()
    val start = Math.floorMod(hourSeed, items.size.toLong()).toInt()
    return List(minOf(count, items.size)) { items[(start + it) % items.size] }
}

/** Noms de chaînes des vidéos populaires, proposés comme « Tendances du moment » sur l'écran de recherche. */
fun trendingTerms(videos: List<YouTubeVideo>, limit: Int = 6): List<String> =
    videos.asSequence()
        .map { it.channelTitle.trim() }
        .filter { it.length in 2..28 }
        .distinctBy { it.lowercase() }
        .take(limit)
        .toList()
