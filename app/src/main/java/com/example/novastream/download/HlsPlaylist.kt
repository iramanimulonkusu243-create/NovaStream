package com.example.novastream.download

import java.net.URL
import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/**
 * Lecture des listes de lecture HLS (.m3u8) pour enregistrer une vidéo diffusée en morceaux.
 *
 * NovaStream n'enregistre que des flux **ordinaires et complets** : des morceaux que n'importe quel lecteur télécharge
 * tels quels, sans clé. Un flux chiffré ou sous DRM, un direct (sans fin) ou un flux dont le son est dans une liste
 * séparée ne sont PAS enregistrés (pas de contournement de protection, pas de fichier muet).
 */

/** Pourquoi un flux n'est pas enregistré. L'interface choisit le message. */
enum class HlsUnsupported {
    /** Ce n'est pas une liste HLS (page Web, fichier vide…). */
    NOT_HLS,

    /** Morceaux chiffrés ou protégés (EXT-X-KEY autre que NONE) : pas de contournement. */
    ENCRYPTED,

    /** Direct : la liste n'a pas de fin. */
    LIVE,

    /** Le son est dans une liste séparée de celle de la vidéo. */
    SEPARATE_AUDIO,

    /** Morceaux désignés par plages d'octets dans un seul fichier. */
    BYTE_RANGES,

    /** Aucun morceau utilisable (ou trop nombreux). */
    EMPTY
}

/** Une qualité proposée par une liste principale. */
data class HlsVariant(
    val url: String,
    /** Débit annoncé en bits par seconde, 0 s'il est inconnu. */
    val bandwidth: Long,
    val width: Int,
    val height: Int,
    /** Vrai si le son de cette qualité est dans une autre liste : elle ne serait pas enregistrée avec son son. */
    val separateAudio: Boolean,
    /** Vrai si les codecs annoncés ne contiennent aucune vidéo (son seul). */
    val audioOnly: Boolean
)

data class HlsSegment(val url: String, val seconds: Double)

sealed interface HlsParse {
    /** Liste principale : les qualités disponibles (dans l'ordre de la page). */
    data class Master(val variants: List<HlsVariant>) : HlsParse

    /** Liste de morceaux complète et enregistrable. [initUrl] : en-tête commun des morceaux fMP4 (EXT-X-MAP). */
    data class Media(val segments: List<HlsSegment>, val initUrl: String?) : HlsParse {
        val totalSeconds: Double get() = segments.sumOf { it.seconds }

        /** Vrai pour des morceaux fMP4 : le fichier obtenu est un MP4 ; sinon ce sont des morceaux MPEG-TS (.ts). */
        val fragmented: Boolean get() = initUrl != null
    }

    data class Unsupported(val reason: HlsUnsupported) : HlsParse
}

const val MAX_HLS_SEGMENTS = 30_000
const val HLS_MIME_TYPE = "application/vnd.apple.mpegurl"

/** Vrai pour une liste HLS (type MIME ou extension .m3u8) ; faux pour DASH et les autres flux. */
fun isHlsPlaylist(mimeType: String?, nameOrUrl: String = ""): Boolean {
    val mime = mimeType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
    if (mime == "application/vnd.apple.mpegurl" || mime == "application/x-mpegurl" || mime == "audio/mpegurl" || mime == "audio/x-mpegurl") return true
    return extensionOf(nameOrUrl) == "m3u8"
}

/** Extension du fichier enregistré pour [media] : « mp4 » pour des morceaux fMP4, « ts » pour des morceaux MPEG-TS. */
fun hlsExtension(media: HlsParse.Media): String = if (media.fragmented) "mp4" else "ts"

fun hlsMimeType(extension: String): String = if (extension == "mp4") "video/mp4" else "video/mp2t"

/** Adresse absolue (https, jamais YouTube) de [reference] vue depuis [base] ; null si elle n'est pas valable. */
fun resolveHlsUrl(base: String, reference: String): String? {
    val ref = reference.trim()
    if (ref.isEmpty()) return null
    val resolved = try {
        URL(URL(base), ref).toString()
    } catch (invalid: Exception) {
        return null
    }
    val https = toHttpsUrl(resolved) ?: return null
    return https.takeUnless { isYouTubeHost(hostOfWebUrl(it)) }
}

/** Attributs d'une balise « #TAG:A=1,B="x,y" » : valeurs sans guillemets, noms en majuscules. */
internal fun hlsAttributes(text: String): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    var index = 0
    while (index < text.length) {
        val equals = text.indexOf('=', index)
        if (equals < 0) break
        val name = text.substring(index, equals).trim().uppercase(Locale.ROOT)
        var valueStart = equals + 1
        val value: String
        if (valueStart < text.length && text[valueStart] == '"') {
            valueStart++
            val close = text.indexOf('"', valueStart).let { if (it < 0) text.length else it }
            value = text.substring(valueStart, close)
            index = minOf(close + 1, text.length)
            if (index < text.length && text[index] == ',') index++
        } else {
            val comma = text.indexOf(',', valueStart).let { if (it < 0) text.length else it }
            value = text.substring(valueStart, comma).trim()
            index = minOf(comma + 1, text.length)
        }
        if (name.isNotEmpty()) result[name] = value
    }
    return result
}

/** Lit une liste HLS. [baseUrl] est l'adresse (finale, après redirections) de la liste : les adresses relatives en partent. */
fun parseHlsPlaylist(text: String, baseUrl: String): HlsParse {
    val lines = text.lineSequence().map { it.trim().trimStart('\uFEFF') }.filter { it.isNotEmpty() }.toList()
    if (lines.isEmpty() || !lines.first().startsWith("#EXTM3U")) return HlsParse.Unsupported(HlsUnsupported.NOT_HLS)
    return if (lines.any { it.startsWith("#EXT-X-STREAM-INF") }) parseMaster(lines, baseUrl) else parseMedia(lines, baseUrl)
}

private fun parseMaster(lines: List<String>, baseUrl: String): HlsParse {
    // Groupes de sons qui ont leur propre liste (EXT-X-MEDIA TYPE=AUDIO avec URI).
    val audioGroupsWithUri = HashSet<String>()
    for (line in lines) {
        if (!line.startsWith("#EXT-X-MEDIA:")) continue
        val attributes = hlsAttributes(line.substringAfter(':'))
        if (attributes["TYPE"].equals("AUDIO", ignoreCase = true) && !attributes["URI"].isNullOrBlank()) {
            attributes["GROUP-ID"]?.let { audioGroupsWithUri += it }
        }
    }
    val variants = ArrayList<HlsVariant>()
    var index = 0
    while (index < lines.size) {
        val line = lines[index]
        index++
        if (!line.startsWith("#EXT-X-STREAM-INF:")) continue
        val attributes = hlsAttributes(line.substringAfter(':'))
        var uriLine: String? = null
        while (index < lines.size) {
            val next = lines[index]
            index++
            if (!next.startsWith("#")) {
                uriLine = next
                break
            }
        }
        val url = uriLine?.let { resolveHlsUrl(baseUrl, it) } ?: continue
        val size = attributes["RESOLUTION"].orEmpty().lowercase(Locale.ROOT).split('x')
        val codecs = attributes["CODECS"].orEmpty().lowercase(Locale.ROOT)
        val videoCodec = codecs.split(',').any {
            val name = it.trim()
            name.startsWith("avc") || name.startsWith("hvc") || name.startsWith("hev") || name.startsWith("vp") ||
                name.startsWith("av01") || name.startsWith("dvh")
        }
        variants += HlsVariant(
            url = url,
            bandwidth = attributes["BANDWIDTH"]?.toLongOrNull() ?: attributes["AVERAGE-BANDWIDTH"]?.toLongOrNull() ?: 0L,
            width = size.getOrNull(0)?.toIntOrNull() ?: 0,
            height = size.getOrNull(1)?.toIntOrNull() ?: 0,
            separateAudio = attributes["AUDIO"]?.let { it in audioGroupsWithUri } ?: false,
            audioOnly = codecs.isNotEmpty() && !videoCodec && size.size < 2
        )
    }
    val distinct = variants.distinctBy { it.url }
    if (distinct.isEmpty()) return HlsParse.Unsupported(HlsUnsupported.EMPTY)
    if (distinct.all { it.separateAudio }) return HlsParse.Unsupported(HlsUnsupported.SEPARATE_AUDIO)
    return HlsParse.Master(distinct)
}

private fun parseMedia(lines: List<String>, baseUrl: String): HlsParse {
    val segments = ArrayList<HlsSegment>()
    var initUrl: String? = null
    var ended = false
    var vod = false
    var pendingSeconds = 0.0
    for (line in lines) {
        when {
            line.startsWith("#EXT-X-KEY:") -> {
                val method = hlsAttributes(line.substringAfter(':'))["METHOD"].orEmpty()
                if (!method.equals("NONE", ignoreCase = true)) return HlsParse.Unsupported(HlsUnsupported.ENCRYPTED)
            }
            line.startsWith("#EXT-X-BYTERANGE") -> return HlsParse.Unsupported(HlsUnsupported.BYTE_RANGES)
            line.startsWith("#EXT-X-MAP:") -> {
                val attributes = hlsAttributes(line.substringAfter(':'))
                if (attributes.containsKey("BYTERANGE")) return HlsParse.Unsupported(HlsUnsupported.BYTE_RANGES)
                val url = attributes["URI"]?.let { resolveHlsUrl(baseUrl, it) }
                    ?: return HlsParse.Unsupported(HlsUnsupported.EMPTY)
                if (initUrl == null) initUrl = url
            }
            line.startsWith("#EXT-X-ENDLIST") -> ended = true
            line.startsWith("#EXT-X-PLAYLIST-TYPE:") -> if (line.substringAfter(':').trim().equals("VOD", ignoreCase = true)) vod = true
            line.startsWith("#EXTINF:") -> pendingSeconds = line.substringAfter(':').substringBefore(',').trim().toDoubleOrNull() ?: 0.0
            line.startsWith("#") -> Unit
            else -> {
                val url = resolveHlsUrl(baseUrl, line) ?: return HlsParse.Unsupported(HlsUnsupported.EMPTY)
                segments += HlsSegment(url, pendingSeconds)
                pendingSeconds = 0.0
                if (segments.size > MAX_HLS_SEGMENTS) return HlsParse.Unsupported(HlsUnsupported.EMPTY)
            }
        }
    }
    if (segments.isEmpty()) return HlsParse.Unsupported(HlsUnsupported.EMPTY)
    if (!ended && !vod) return HlsParse.Unsupported(HlsUnsupported.LIVE)
    return HlsParse.Media(segments, initUrl)
}

/**
 * Le libellé de qualité d'une variante : « 720p » d'après sa hauteur, sinon d'après son débit (« 1500 kbps »), sinon vide.
 * Le texte passe ensuite par `displayQuality` (« 720P HD »).
 */
fun hlsVariantLabel(variant: HlsVariant): String = when {
    variant.height > 0 -> "${variant.height}p"
    variant.bandwidth > 0L -> "${variant.bandwidth / 1000} kbps"
    else -> ""
}

/** Les qualités enregistrables : avec leur son, vidéo d'abord, de la plus basse à la plus haute. */
fun usableVariants(variants: List<HlsVariant>): List<HlsVariant> =
    variants.filter { !it.separateAudio }
        .sortedWith(compareBy<HlsVariant>({ if (it.audioOnly) 1 else 0 }, { it.height }, { it.bandwidth }))

/** Poids approximatif (octets) d'une vidéo de [seconds] secondes au débit de [variant] ; -1 si l'un des deux est inconnu. */
fun estimatedBytes(variant: HlsVariant, seconds: Double): Long =
    if (variant.bandwidth > 0L && seconds > 0.0) (variant.bandwidth / 8.0 * seconds).toLong() else -1L
