package com.example.novastream.youtube

import java.text.Normalizer
import kotlin.math.min

// Vidéos « liées » à celle que l'on regarde. YouTube ne propose plus de liste de vidéos associées (le paramètre
// relatedToVideoId a été supprimé de l'API) : NovaStream classe donc lui-même les vidéos qu'il connaît, d'après ce
// qu'elles ont en commun avec la vidéo en cours (chaîne, artiste, mots du titre, langue, pays, catégorie, mots-clés).
// Tout se calcule sur le téléphone, avec des fonctions pures couvertes par des tests unitaires.

private const val SAME_CHANNEL = 6.0
private const val SAME_ARTIST = 4.0
private const val TITLE_WORD = 1.2
private const val TITLE_WORDS_MAX = 4.8
private const val SAME_TITLE = 3.0
private const val SAME_LANGUAGE = 1.5
private const val SAME_COUNTRY = 1.5
private const val SAME_CATEGORY = 1.0
private const val TAG_WORD = 0.7
private const val TAGS_MAX = 3.0

/** Une vidéo déjà regardée passe après les autres, à lien égal. */
private const val WATCHED_FACTOR = 0.6

/** Part minimale de mots du titre en commun pour parler d'un « même titre » (reprise, autre version…). */
private const val SAME_TITLE_SHARE = 0.6

/** Score à partir duquel une vidéo est « liée » : un seul lien fort suffit, sinon il faut au moins deux liens faibles. */
const val RELATED_THRESHOLD = 2.0

/** Nombre minimal de vidéos proposées : en dessous, on complète avec des vidéos moins liées plutôt que de laisser vide. */
const val MIN_SUGGESTIONS = 8

/** Nombre maximal de vidéos proposées sous le lecteur. */
const val MAX_SUGGESTIONS = 40

private const val MAX_ARTIST_LENGTH = 40
private const val MIN_ARTIST_LENGTH = 3
private const val MAX_ARTISTS = 3

/** Mots trop courants pour rapprocher deux vidéos : articles, « official video », « lyrics »… */
private val STOP_WORDS = setOf(
    "les", "des", "une", "aux", "ces", "sur", "par", "pour", "avec", "dans", "qui", "que", "est", "pas", "plus",
    "the", "and", "for", "with", "from", "this", "that", "you", "your", "are", "feat", "featuring",
    "official", "officiel", "officielle", "video", "videos", "clip", "audio", "lyrics", "lyric", "paroles",
    "music", "musique", "visualizer", "teaser", "trailer", "episode", "part", "partie", "full", "version", "new",
    "nouveau", "nouvelle"
)

private val COMBINING_MARKS = Regex("\\p{M}+")
private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

/** Minuscules, sans accents ni ponctuation, mots séparés par une espace : « Ça va ! » devient « ca va ». */
internal fun normalizeText(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .lowercase()
        .replace(NON_WORD, " ")
        .trim()

private fun String.isUsefulWord(): Boolean = length >= 3 && this !in STOP_WORDS && !all(Char::isDigit)

/** Mots qui comptent dans un titre (sans accents, sans mots courants ni nombres seuls). */
internal fun titleTokens(title: String): Set<String> =
    normalizeText(title).split(' ').filterTo(LinkedHashSet()) { it.isUsefulWord() }

/** Mots-clés d'une vidéo, normalisés comme les titres. */
private fun tagTokens(tags: List<String>): Set<String> =
    tags.map(::normalizeText).filterTo(LinkedHashSet()) { it.isUsefulWord() }

private val TITLE_SPLIT = Regex("\\s[-–—|]\\s")
private val ARTIST_SEPARATORS = Regex("(?i)\\s+(?:feat\\.?|ft\\.?|featuring|avec|x|et|and)\\s+|\\s*[&,+/]\\s*")
private val CHANNEL_NOISE = Regex("(?i)(?:\\s*-\\s*topic|\\s*vevo|\\s+official(?:\\s+channel)?|\\s+officiel(?:le)?|\\s+music|\\s+musique)$")

/**
 * Noms d'artistes probables de la vidéo (normalisés, 3 au plus) : le début du titre quand il a la forme
 * « Artiste - Titre » (« feat. », « x » et « & » séparent plusieurs artistes), sinon le nom de la chaîne sans
 * « - Topic » ni « VEVO ».
 */
internal fun artistNames(video: YouTubeVideo): List<String> {
    val parts = video.title.split(TITLE_SPLIT, limit = 2)
    val head = if (parts.size == 2) parts[0].trim() else ""
    val raw = if (head.isNotEmpty() && head.length <= MAX_ARTIST_LENGTH) head else video.channelTitle.replace(CHANNEL_NOISE, "")
    return raw.split(ARTIST_SEPARATORS)
        .map(::normalizeText)
        .filter { it.length >= MIN_ARTIST_LENGTH }
        .distinct()
        .take(MAX_ARTISTS)
}

/** Vrai si [needle] apparaît dans [haystack] comme mot entier ou suite de mots entiers (textes déjà normalisés). */
private fun containsPhrase(haystack: String, needle: String): Boolean = " $haystack ".contains(" $needle ")

/** Ce qu'il faut savoir de la vidéo en cours, calculé une seule fois pour comparer avec chaque candidate. */
private class Profile(val video: YouTubeVideo) {
    val channelName = normalizeText(video.channelTitle)
    val artists = artistNames(video)

    /** Mots du titre SANS le nom de l'artiste : celui-ci compte déjà dans le lien « même artiste ». */
    val tokens: Set<String> = titleTokens(video.title) - artists.flatMap { it.split(' ') }.toSet()
    val tags = tagTokens(video.tags)
}

private fun sameChannel(profile: Profile, candidate: YouTubeVideo, candidateChannelName: String): Boolean {
    val current = profile.video
    if (current.channelId.isNotEmpty() && candidate.channelId.isNotEmpty()) return current.channelId == candidate.channelId
    // Identifiant inconnu d'un côté (vidéo enregistrée sans détails) : on compare les noms de chaîne.
    return profile.channelName.isNotEmpty() && profile.channelName == candidateChannelName
}

private fun score(profile: Profile, candidate: YouTubeVideo): Double {
    val current = profile.video
    val title = normalizeText(candidate.title)
    val channelName = normalizeText(candidate.channelTitle)
    var total = 0.0

    if (sameChannel(profile, candidate, channelName)) total += SAME_CHANNEL
    if (profile.artists.any { containsPhrase(title, it) || containsPhrase(channelName, it) }) total += SAME_ARTIST

    val candidateTokens = titleTokens(candidate.title)
    val sharedWords = profile.tokens.count { it in candidateTokens }
    total += min(sharedWords * TITLE_WORD, TITLE_WORDS_MAX)
    val smaller = min(profile.tokens.size, candidateTokens.size)
    if (sharedWords >= 2 && smaller > 0 && sharedWords.toDouble() / smaller >= SAME_TITLE_SHARE) total += SAME_TITLE

    if (current.language.isNotEmpty() && current.language == candidate.language) total += SAME_LANGUAGE
    if (current.channelCountry.isNotEmpty() && current.channelCountry == candidate.channelCountry) total += SAME_COUNTRY
    if (current.categoryId.isNotEmpty() && current.categoryId == candidate.categoryId) total += SAME_CATEGORY

    if (profile.tags.isNotEmpty() && candidate.tags.isNotEmpty()) {
        val candidateTags = tagTokens(candidate.tags)
        total += min(profile.tags.count { it in candidateTags } * TAG_WORD, TAGS_MAX)
    }
    return total
}

/** Force du lien entre [candidate] et [current] (0 = aucun lien). Voir [RELATED_THRESHOLD]. */
fun relatedScore(current: YouTubeVideo, candidate: YouTubeVideo): Double = score(Profile(current), candidate)

private class Scored(val video: YouTubeVideo, val score: Double, val index: Int)

private val BY_SCORE_THEN_POSITION = compareByDescending<Scored> { it.score }.thenBy { it.index }

/**
 * Vidéos à proposer après [current], parmi [candidates] (liste d'où l'on vient, vidéos de la chaîne, populaires de la
 * catégorie…) : les vidéos LIÉES d'abord, les plus liées en tête, à lien égal dans l'ordre d'arrivée.
 *
 * On ne propose que des vidéos liées. Seul cas où l'on complète avec d'autres : moins de [minimum] vidéos liées (vidéo
 * sans mots-clés ni chaîne connue…), pour que l'écran ne reste pas vide. Les vidéos de [watched] passent après les autres.
 * La vidéo en cours n'est jamais proposée, ni aucun doublon.
 */
fun rankRelated(
    current: YouTubeVideo,
    candidates: Collection<YouTubeVideo>,
    watched: Set<String> = emptySet(),
    minimum: Int = MIN_SUGGESTIONS,
    limit: Int = MAX_SUGGESTIONS
): List<YouTubeVideo> {
    val profile = Profile(current)
    val scored = candidates.asSequence()
        .filter { it.id != current.id }
        .distinctBy { it.id }
        .mapIndexed { index, video ->
            val raw = score(profile, video)
            Scored(video, if (video.id in watched) raw * WATCHED_FACTOR else raw, index)
        }
        .toList()
    val related = scored.filter { it.score >= RELATED_THRESHOLD }.sortedWith(BY_SCORE_THEN_POSITION)
    val result = related.mapTo(ArrayList()) { it.video }
    if (result.size < minimum) {
        scored.filter { it.score < RELATED_THRESHOLD }
            .sortedWith(BY_SCORE_THEN_POSITION)
            .take(minimum - result.size)
            .forEach { result.add(it.video) }
    }
    return result.take(limit)
}

/** Nombre de vidéos de [candidates] qui sont vraiment liées à [current] (score au moins égal à [RELATED_THRESHOLD]). */
fun countRelated(current: YouTubeVideo, candidates: Collection<YouTubeVideo>, watched: Set<String> = emptySet()): Int {
    val profile = Profile(current)
    return candidates.asSequence()
        .filter { it.id != current.id }
        .distinctBy { it.id }
        .count { video ->
            val raw = score(profile, video)
            (if (video.id in watched) raw * WATCHED_FACTOR else raw) >= RELATED_THRESHOLD
        }
}

private val CHANNEL_ID = Regex("^UC[A-Za-z0-9_-]{22}$")

/**
 * Liste « mises en ligne » d'une chaîne : son identifiant (« UC… ») avec « UU » à la place de « UC ». C'est une liste
 * de lecture publique que l'API lit pour 1 unité de quota ; null si [channelId] n'a pas la forme d'une chaîne YouTube.
 */
fun uploadsPlaylistId(channelId: String): String? =
    if (CHANNEL_ID.matches(channelId)) "UU" + channelId.substring(2) else null
