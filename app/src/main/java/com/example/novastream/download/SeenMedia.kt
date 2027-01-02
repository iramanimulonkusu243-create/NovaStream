package com.example.novastream.download

import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

// Fonctions pures (sans dépendance Android autre que org.json) : elles sont couvertes par des tests unitaires.

private const val MAX_SEEN = 40
private val SEEN_EXTENSIONS = setOf("mp4", "m4v", "webm", "mov", "mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac", "m3u8")

/**
 * Vrai pour l'adresse d'un fichier vidéo ou son COMPLET, ou d'une liste HLS (.m3u8), que la page a demandé au réseau :
 * https, jamais un morceau de flux (.ts, .m4s), jamais DASH, jamais un site de YouTube.
 */
fun isSeenMediaUrl(url: String?): Boolean {
    val text = url?.trim().orEmpty()
    if (!text.startsWith("https://", ignoreCase = true)) return false
    val host = hostOfWebUrl(text) ?: return false
    if (isYouTubeHost(host)) return false
    if (isStreamingManifest(null, text) && !isHlsPlaylist(null, text)) return false // DASH : pas géré ; HLS : oui
    return extensionOf(text).lowercase(Locale.ROOT) in SEEN_EXTENSIONS
}

/**
 * Certains lecteurs (Facebook notamment) demandent un fichier par morceaux, avec les paramètres `bytestart` et `byteend`
 * dans l'adresse. Enregistrer un seul morceau donne un fichier illisible : ces deux paramètres sont retirés pour demander
 * le fichier entier. Les autres paramètres (jeton, signature) restent tels quels.
 */
fun withoutByteRange(url: String): String {
    val question = url.indexOf('?')
    if (question < 0) return url
    val all = url.substring(question + 1).split('&')
    val kept = all.filterNot {
        val name = it.substringBefore('=').lowercase(Locale.ROOT)
        name == "bytestart" || name == "byteend"
    }
    if (kept.size == all.size) return url
    val base = url.substring(0, question)
    return if (kept.isEmpty()) base else base + "?" + kept.joinToString("&")
}

/**
 * Mémoire des fichiers médias que la page en cours a demandés (les plus récents d'abord, au plus [MAX_SEEN]). Utile quand le
 * lecteur de la page cache l'adresse de sa vidéo (adresse interne blob:, ou fichier choisi par un script) : le fichier
 * demandé au réseau reste connu du navigateur. Rien n'est téléchargé ni modifié : c'est seulement une liste d'adresses.
 * Appelée depuis plusieurs fils (le WebView charge les ressources sur ses propres fils).
 */
class SeenMedia {
    private val urls = ArrayList<String>()

    @Synchronized
    fun record(url: String?) {
        if (!isSeenMediaUrl(url)) return
        val clean = withoutByteRange(url!!.trim())
        urls.remove(clean)
        urls.add(0, clean)
        while (urls.size > MAX_SEEN) urls.removeAt(urls.size - 1)
    }

    @Synchronized
    fun snapshot(): List<String> = ArrayList(urls)

    /** À appeler au début de chaque nouvelle page. */
    @Synchronized
    fun clear() {
        urls.clear()
    }
}

/**
 * Comme [parseDownloadRequest], avec une aide : quand la vidéo (ou le son) touchée n'offre aucun fichier utilisable
 * (adresse blob:, rien de trouvé, ou seulement un flux), les fichiers médias que la page a demandés au réseau ([seen])
 * sont proposés à la place. Une demande qui a déjà ses fichiers, un site de YouTube ou une image/un lien ne sont pas touchés.
 */
fun parseDownloadRequestWithSeen(json: String?, pageUrl: String?, seen: List<String>): RequestParse {
    val base = parseDownloadRequest(json, pageUrl)
    if (base !is RequestParse.Unsupported || base.reason == UnsupportedReason.YOUTUBE || seen.isEmpty()) return base
    val root = try {
        JSONObject(json.orEmpty())
    } catch (invalid: Exception) {
        return base
    }
    val kind = root.optString("kind")
    if (kind != "video" && kind != "audio") return base
    val items = root.optJSONArray("items") ?: JSONArray()
    val merged = JSONArray()
    for (index in 0 until items.length()) merged.put(items.opt(index))
    for (url in seen) {
        if (merged.length() >= MAX_SEEN * 2) break
        merged.put(JSONObject().put("url", url).put("type", "").put("label", "").put("kind", kind))
    }
    root.put("items", merged)
    val second = parseDownloadRequest(root.toString(), pageUrl)
    return if (second is RequestParse.Ready) second else base
}
