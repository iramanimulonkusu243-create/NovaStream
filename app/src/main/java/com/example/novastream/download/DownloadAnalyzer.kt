package com.example.novastream.download

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Vérifie auprès du serveur chaque version proposée par la page (existence, taille, type) pour remplir la feuille de
 * choix de qualité. Le navigateur de la page n'est pas utilisé : NovaStream interroge lui-même le serveur, avec les
 * mêmes en-têtes que le téléchargement (User-Agent, page d'origine, cookies du site).
 *
 * Règles :
 * - https seulement (http est passé en https), jamais un site de YouTube, y compris après une redirection ;
 * - les cookies de la page ne sont envoyés qu'au même site (jamais à un autre domaine, même après une redirection) ;
 * - au plus quatre vérifications en parallèle et six secondes en tout : une version qui ne répond pas à temps reste
 *   proposée, avec une taille inconnue ;

 * - un serveur qui refuse la vérification (401, 403, 405…) n'écarte pas la version : elle reste proposée, taille inconnue ;
 * - une adresse qui répond « introuvable » ou qui renvoie une page Web (et non un fichier) est écartée.
 */
object DownloadAnalyzer {
    private const val MAX_REDIRECTS = 5
    private const val OVERALL_DEADLINE_MS = 6_000L
    private const val PARALLEL_CHECKS = 4
    private const val MAX_REQUEST_TIMEOUT_MS = 3_000
    private const val MIN_REQUEST_TIMEOUT_MS = 300

    /** Résultat de la vérification d'une version. */
    private sealed interface Probe {
        data class Found(val file: AnalyzedFile) : Probe

        /** Une liste HLS principale : une version par qualité. */
        data class FoundMany(val files: List<AnalyzedFile>) : Probe

        data object Rejected : Probe
    }

    /**
     * Les versions réellement disponibles, dans l'ordre de la feuille. [userAgent] est celui du navigateur de la page ;
     * [cookieFor] donne les cookies enregistrés pour une adresse (appelé hors du fil principal).
     */
    suspend fun analyze(
        request: DownloadRequest,
        userAgent: String,
        cookieFor: (String) -> String?
    ): List<AnalyzedFile> {
        val results = ConcurrentHashMap<Int, Probe>()
        val deadline = System.nanoTime() + OVERALL_DEADLINE_MS * 1_000_000L
        val gate = Semaphore(PARALLEL_CHECKS)
        coroutineScope {
            val jobs = request.sources.mapIndexed { index, source ->
                launch(Dispatchers.IO) {
                    gate.withPermit {
                        results[index] = probe(request, source, userAgent, cookieFor, deadline)
                    }
                }
            }
            // La limite de temps arrête l'attente ; les vérifications restantes sont annulées juste après.
            withTimeoutOrNull(OVERALL_DEADLINE_MS) { jobs.joinAll() }
            jobs.forEach { it.cancel() }
        }
        val files = request.sources.flatMapIndexed { index, source ->
            when (val outcome = results[index]) {
                is Probe.Found -> listOf(outcome.file)
                is Probe.FoundMany -> outcome.files
                Probe.Rejected -> emptyList()
                // Pas de réponse à temps : la version reste proposée, sans sa taille.
                null -> listOf(unchecked(source, source.url))
            }
        }
        // Une même adresse vue deux fois (liste trouvée seule, puis dans la liste principale) : celle qui a sa qualité passe d'abord.
        return sortedForSheet(files.sortedByDescending { it.quality.isNotBlank() })
    }

    private fun unchecked(source: DownloadSource, url: String): AnalyzedFile {
        val kind = if (source.kind == FileKind.OTHER) kindOf(source.mimeType, url) else source.kind
        return AnalyzedFile(
            source = source,
            url = url,
            sizeBytes = -1L,
            mimeType = source.mimeType,
            kind = kind,
            extension = if (isHlsPlaylist(source.mimeType, url)) "ts" else chooseExtension(url, null, source.mimeType),
            quality = displayQuality(kind, source.label, url),
            checked = false
        )
    }

    /** Ce que le serveur répond à une requête : seulement ce dont la feuille a besoin. */
    private class Reply(
        val code: Int,
        val location: String?,
        val contentType: String,
        val disposition: String?,
        val size: Long
    )

    private fun probe(
        request: DownloadRequest,
        source: DownloadSource,
        userAgent: String,
        cookieFor: (String) -> String?,
        deadline: Long
    ): Probe {
        if (isHlsPlaylist(source.mimeType, source.url)) return probeHls(request, source, userAgent, cookieFor, deadline)
        var current = source.url
        var useRange = false
        var redirects = 0
        while (true) {
            val remainingMs = (deadline - System.nanoTime()) / 1_000_000L
            if (remainingMs < MIN_REQUEST_TIMEOUT_MS) return Probe.Found(unchecked(source, current))
            val timeout = remainingMs.coerceAtMost(MAX_REQUEST_TIMEOUT_MS.toLong()).toInt()
            val reply = try {
                ask(current, request.pageUrl, userAgent, cookieFor, useRange, timeout)
            } catch (failure: IOException) {
                // Pas de réponse du serveur : on garde la version, la taille est simplement inconnue.
                return Probe.Found(unchecked(source, current))
            } catch (failure: RuntimeException) {
                return Probe.Found(unchecked(source, current))
            }

            when (reply.code) {
                in 300..399 -> {
                    if (++redirects > MAX_REDIRECTS) return Probe.Rejected
                    val next = nextAddress(current, reply.location) ?: return Probe.Rejected
                    if (isYouTubeHost(hostOfWebUrl(next))) return Probe.Rejected
                    current = next
                }
                in 200..299 -> return judge(source, current, reply)
                404, 410 -> return Probe.Rejected
                // Certains serveurs refusent HEAD : une seconde tentative demande les premiers octets seulement.
                405, 501, 400, 403, 401 -> {
                    // Certains serveurs refusent toute vérification à part (adresse signée, un seul accès) mais livrent le
                    // fichier au vrai téléchargement : la version reste proposée, taille inconnue. Si le téléchargement
                    // échoue, il l'indiquera (« Échec du téléchargement »).
                    if (useRange) return Probe.Found(unchecked(source, current))
                    useRange = true
                }
                else -> return Probe.Found(unchecked(source, current))
            }
        }
    }

    /** Une liste HLS : une version par qualité (liste principale) ou une seule (liste de morceaux) ; flux non enregistrable : écarté. */
    private fun probeHls(
        request: DownloadRequest,
        source: DownloadSource,
        userAgent: String,
        cookieFor: (String) -> String?,
        deadline: Long
    ): Probe {
        val remainingMs = (deadline - System.nanoTime()) / 1_000_000L
        if (remainingMs < MIN_REQUEST_TIMEOUT_MS) return Probe.Found(unchecked(source, source.url))
        val timeout = remainingMs.coerceAtMost(MAX_REQUEST_TIMEOUT_MS.toLong()).toInt()
        val playlist = try {
            HlsNetwork.fetchPlaylist(source.url, request.pageUrl, userAgent, cookieFor, timeout)
        } catch (failure: IOException) {
            return Probe.Found(unchecked(source, source.url))
        } catch (failure: RuntimeException) {
            return Probe.Found(unchecked(source, source.url))
        }
        return when (val parsed = parseHlsPlaylist(playlist.text, playlist.url)) {
            is HlsParse.Master -> {
                val files = usableVariants(parsed.variants).map { variant ->
                    val kind = if (variant.audioOnly) FileKind.AUDIO else FileKind.VIDEO
                    AnalyzedFile(
                        source = DownloadSource(variant.url, hlsVariantLabel(variant), HLS_MIME_TYPE, kind),
                        url = variant.url,
                        sizeBytes = estimatedBytes(variant, request.durationSeconds.toDouble()),
                        mimeType = HLS_MIME_TYPE,
                        kind = kind,
                        extension = "ts",
                        quality = displayQuality(kind, hlsVariantLabel(variant), variant.url),
                        checked = true
                    )
                }
                if (files.isEmpty()) Probe.Rejected else Probe.FoundMany(files)
            }
            is HlsParse.Media -> Probe.Found(
                AnalyzedFile(
                    source = source,
                    url = playlist.url,
                    sizeBytes = -1L,
                    mimeType = HLS_MIME_TYPE,
                    kind = source.kind,
                    extension = hlsExtension(parsed),
                    quality = displayQuality(source.kind, source.label, playlist.url),
                    checked = true
                )
            )
            is HlsParse.Unsupported -> Probe.Rejected
        }
    }

    private fun judge(source: DownloadSource, url: String, reply: Reply): Probe {
        val served = reply.contentType
        // Une page Web ou une liste de lecture en flux n'est pas un fichier à enregistrer.
        if (served.startsWith("text/html") || served == "application/xhtml+xml") return Probe.Rejected
        if (isStreamingManifest(served, url)) return Probe.Rejected
        val mime = when {
            served.isNotEmpty() && served != "application/octet-stream" -> served
            else -> source.mimeType
        }
        val detected = kindOf(mime, url)
        val kind = if (detected != FileKind.OTHER) detected else source.kind
        return Probe.Found(
            AnalyzedFile(
                source = source,
                url = url,
                sizeBytes = reply.size,
                mimeType = mime,
                kind = kind,
                extension = chooseExtension(url, reply.disposition, mime),
                quality = displayQuality(kind, source.label, url),
                checked = true
            )
        )
    }

    /** L'adresse de la redirection (relative ou absolue), en https ; null si elle n'est pas valable. */
    private fun nextAddress(current: String, location: String?): String? {
        val target = location?.trim().orEmpty()
        if (target.isEmpty()) return null
        val resolved = try {
            URL(URL(current), target).toString()
        } catch (invalid: Exception) {
            return null
        }
        return toHttpsUrl(resolved)
    }

    private fun ask(
        address: String,
        pageUrl: String,
        userAgent: String,
        cookieFor: (String) -> String?,
        useRange: Boolean,
        timeoutMs: Int
    ): Reply {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false // les redirections sont suivies une à une, avec les mêmes règles
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.requestMethod = if (useRange) "GET" else "HEAD"
            connection.setRequestProperty("Accept", "*/*")
            connection.setRequestProperty("Accept-Encoding", "identity") // la taille annoncée est celle du fichier
            if (useRange) connection.setRequestProperty("Range", "bytes=0-0")
            if (userAgent.isNotBlank()) connection.setRequestProperty("User-Agent", clean(userAgent))
            if (pageUrl.isNotBlank()) connection.setRequestProperty("Referer", clean(pageUrl))
            downloadCookieUrl(pageUrl, address)?.let { cookieAddress ->
                cookieFor(cookieAddress)?.takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("Cookie", clean(it)) }
            }
            val code = connection.responseCode
            val contentType = connection.contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return Reply(
                code = code,
                location = connection.getHeaderField("Location"),
                contentType = contentType,
                disposition = connection.getHeaderField("Content-Disposition"),
                size = sizeOf(connection, code, useRange)
            )
        } finally {
            connection.disconnect() // pas de lecture du contenu : seuls les en-têtes comptent
        }
    }

    private fun sizeOf(connection: HttpURLConnection, code: Int, useRange: Boolean): Long {
        if (code == 206 || useRange) {
            // « Content-Range: bytes 0-0/12345 » : le total est après la barre oblique.
            val total = connection.getHeaderField("Content-Range")?.substringAfterLast('/')?.trim()?.toLongOrNull()
            if (total != null && total > 0L) return total
            if (code == 206) return -1L
        }
        return connection.contentLengthLong.takeIf { it > 0L } ?: -1L
    }

    private fun clean(value: String): String = value.replace("\r", "").replace("\n", "")
}

/** Les en-têtes envoyés avec le téléchargement : mêmes règles que la vérification (cookies du même site seulement). */
fun downloadHeaders(pageUrl: String, fileUrl: String, userAgent: String, cookie: String?): Map<String, String> {
    val headers = LinkedHashMap<String, String>()
    if (userAgent.isNotBlank()) headers["User-Agent"] = userAgent
    if (pageUrl.isNotBlank()) headers["Referer"] = pageUrl
    if (!cookie.isNullOrBlank() && downloadCookieUrl(pageUrl, fileUrl) != null) headers["Cookie"] = cookie
    return headers
}
