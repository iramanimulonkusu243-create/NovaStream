package com.example.novastream.download

import java.util.Locale
import org.json.JSONObject

// Fonctions pures (sans dépendance Android autre que org.json) : elles sont couvertes par des tests unitaires.

/** Une version téléchargeable d'un fichier trouvée sur la page (une qualité d'une vidéo, une taille d'une image…). */
data class DownloadSource(
    /** Adresse https du fichier. */
    val url: String,
    /** Libellé donné par la page (« 720p », « Original »…), vide s'il n'y en a pas. */
    val label: String,
    /** Type MIME annoncé par la page, vide s'il est inconnu (la vérification auprès du serveur le précise). */
    val mimeType: String,
    val kind: FileKind
)

/** Ce que la personne a touché sur la page : le titre, la miniature et les versions disponibles. */
data class DownloadRequest(
    /** Adresse de la page, lue par l'application elle-même (jamais fournie par la page). */
    val pageUrl: String,
    val title: String,
    /** Image affichée dans la feuille (affiche de la vidéo, ou l'image elle-même), https, ou null. */
    val posterUrl: String?,
    /** Durée en secondes d'une vidéo ou d'un son, 0 si inconnue. */
    val durationSeconds: Long,
    val sources: List<DownloadSource>
)

/** Pourquoi il n'y a rien à télécharger ici. L'interface choisit le message. */
enum class UnsupportedReason {
    /** Lecture en flux (HLS, DASH…) : la page n'a pas de fichier à proposer. */
    STREAM,

    /** Le lecteur ne fournit pas d'adresse de fichier directe (blob: ou data:). Cela ne prouve pas un DRM. */
    PROTECTED,

    /** Site de YouTube : jamais de téléchargement. */
    YOUTUBE,

    NOTHING
}

sealed interface RequestParse {
    data class Ready(val request: DownloadRequest) : RequestParse
    data class Unsupported(val reason: UnsupportedReason) : RequestParse
    data object Invalid : RequestParse
}

private const val MAX_JSON_CHARS = 60_000
private const val MAX_RAW_ITEMS = 40
const val MAX_SOURCES = 12
private const val MAX_URL_CHARS = 2_048
private val MIME_SHAPE = Regex("""^[a-z0-9][a-z0-9.+-]{0,40}/[a-z0-9][a-z0-9.+-]{0,60}$""")

/**
 * Transforme le message envoyé par le bouton de la page en demande de téléchargement. Le message vient d'une page Web :
 * rien n'est cru sur parole. L'adresse de la page est celle que l'application lit elle-même ([pageUrl]) ; seules les
 * adresses http(s) hors YouTube sont gardées (http devient https) ; les listes de lecture en flux et les adresses
 * blob: ou data: sont écartées ; il y a au plus [MAX_SOURCES] versions, sans doublon.
 */
fun parseDownloadRequest(json: String?, pageUrl: String?): RequestParse {
    val pageHost = hostOfWebUrl(pageUrl) ?: return RequestParse.Invalid
    if (isYouTubeHost(pageHost)) return RequestParse.Unsupported(UnsupportedReason.YOUTUBE)
    if (json.isNullOrBlank() || json.length > MAX_JSON_CHARS) return RequestParse.Invalid
    val root = try {
        JSONObject(json)
    } catch (invalid: Exception) {
        return RequestParse.Invalid
    }
    if (root.optLong("v", 0L) != 1L) return RequestParse.Invalid
    val items = root.optJSONArray("items") ?: return RequestParse.Invalid

    var streams = 0
    var protectedOnes = 0
    var youTube = 0
    val sources = ArrayList<DownloadSource>()
    for (index in 0 until minOf(items.length(), MAX_RAW_ITEMS)) {
        if (sources.size >= MAX_SOURCES) break
        val item = items.optJSONObject(index) ?: continue
        val raw = item.optString("url").trim()
        if (raw.isEmpty() || raw.length > MAX_URL_CHARS) continue
        val lower = raw.lowercase(Locale.ROOT)
        if (lower.startsWith("blob:")) {
            // blob: est une URL locale du navigateur, souvent utilisée par les lecteurs HLS/DASH.
            // Elle ne prouve pas qu'un DRM est actif : classer comme source de flux indisponible.
            streams++
            continue
        }
        if (lower.startsWith("data:")) {
            protectedOnes++
            continue
        }
        val url = toHttpsUrl(raw) ?: continue
        if (isYouTubeHost(hostOfWebUrl(url))) {
            youTube++
            continue
        }
        val mime = item.optString("type").trim().lowercase(Locale.ROOT).takeIf { MIME_SHAPE.matches(it) }.orEmpty()
        if (isStreamingManifest(mime, url)) {
            streams++
            continue
        }
        if (sources.any { it.url == url }) continue
        val hint = when (item.optString("kind")) {
            "video" -> FileKind.VIDEO
            "audio" -> FileKind.AUDIO
            "image" -> FileKind.IMAGE
            else -> FileKind.OTHER
        }
        val detected = kindOf(mime, url)
        val mediaKind = if (detected == FileKind.OTHER) hint else detected
        // NovaStream ne propose que les fichiers audio et vidéo, jamais les images ou documents.
        if (mediaKind != FileKind.AUDIO && mediaKind != FileKind.VIDEO) continue
        sources += DownloadSource(
            url = url,
            label = item.optString("label").replace(Regex("""\s+"""), " ").trim().take(40),
            mimeType = mime,
            kind = mediaKind
        )
    }
    if (sources.isEmpty()) {
        val reason = when {
            streams > 0 -> UnsupportedReason.STREAM
            protectedOnes > 0 -> UnsupportedReason.PROTECTED
            youTube > 0 -> UnsupportedReason.YOUTUBE
            else -> UnsupportedReason.NOTHING
        }
        return RequestParse.Unsupported(reason)
    }

    val first = sources.first()
    val posterRaw = root.optString("poster").trim()
    val poster = toHttpsUrl(posterRaw)?.takeIf { posterRaw.length <= MAX_URL_CHARS && !isYouTubeHost(hostOfWebUrl(it)) }
        ?: first.url.takeIf { first.kind == FileKind.IMAGE }
    val duration = (root.opt("duration") as? Number)?.toDouble()?.takeIf { it.isFinite() && it >= 0.0 }?.toLong() ?: 0L
    return RequestParse.Ready(
        DownloadRequest(
            pageUrl = pageUrl.orEmpty().trim(),
            title = proposedTitle(root.optString("title"), root.optString("pageTitle"), first.url),
            posterUrl = poster,
            durationSeconds = duration,
            sources = sources
        )
    )
}

/**
 * Demande de téléchargement pour un lien que la page a déclenché elle-même (le navigateur a reçu un fichier à
 * télécharger) : mêmes règles que [parseDownloadRequest], avec une seule version.
 */
fun requestForLink(pageUrl: String?, url: String, mimeType: String?, disposition: String?): RequestParse {
    val item = JSONObject()
        .put("url", url)
        .put("type", mimeType.orEmpty())
        .put("label", "")
    val json = JSONObject()
        .put("v", 1)
        .put("pageTitle", dispositionFileName(disposition)?.substringBeforeLast('.').orEmpty())
        .put("items", org.json.JSONArray().put(item))
    return parseDownloadRequest(json.toString(), pageUrl)
}
