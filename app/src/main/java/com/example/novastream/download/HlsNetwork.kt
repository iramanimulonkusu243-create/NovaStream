package com.example.novastream.download

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Requêtes réseau des flux HLS (liste de lecture et morceaux). Mêmes règles que le reste des téléchargements :
 * https seulement (http passe en https), jamais YouTube (redirections comprises), et les cookies de la page ne partent
 * que vers le même site. Les redirections sont suivies une à une (au plus [MAX_REDIRECTS]).
 */
object HlsNetwork {
    private const val MAX_REDIRECTS = 5
    private const val MAX_PLAYLIST_BYTES = 2_000_000

    class HttpStatusException(val statusCode: Int) : IOException("réponse $statusCode") {
        val isRetryable: Boolean
            get() = statusCode == 408 || statusCode == 425 || statusCode == 429 || statusCode in 500..599
    }

    /** Une réponse ouverte : [connection] doit être refermée (`disconnect`) par l'appelant ; [url] est l'adresse finale. */
    class Opened(val connection: HttpURLConnection, val url: String)

    class Playlist(val url: String, val text: String)

    @Throws(IOException::class)
    fun open(
        address: String,
        pageUrl: String,
        userAgent: String,
        cookieFor: (String) -> String?,
        timeoutMs: Int,
        rangeStart: Long = 0L
    ): Opened {
        var current = toHttpsUrl(address) ?: throw IOException("adresse refusée")
        var redirects = 0
        while (true) {
            if (isYouTubeHost(hostOfWebUrl(current))) throw IOException("adresse refusée")
            val connection = URL(current).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = timeoutMs
                connection.readTimeout = timeoutMs
                connection.requestMethod = "GET"
                connection.setRequestProperty("Accept", "*/*")
                connection.setRequestProperty("Accept-Encoding", "identity")
                if (rangeStart > 0L) connection.setRequestProperty("Range", "bytes=$rangeStart-")
                if (userAgent.isNotBlank()) connection.setRequestProperty("User-Agent", clean(userAgent))
                if (pageUrl.isNotBlank()) connection.setRequestProperty("Referer", clean(pageUrl))
                if (isSameSite(pageUrl, current)) {
                    cookieFor(current)?.takeIf { it.isNotBlank() }?.let { connection.setRequestProperty("Cookie", clean(it)) }
                }
                val code = connection.responseCode
                when (code) {
                    in 200..299 -> return Opened(connection, current)
                    in 300..399 -> {
                        val location = connection.getHeaderField("Location")?.trim().orEmpty()
                        connection.disconnect()
                        if (++redirects > MAX_REDIRECTS || location.isEmpty()) throw IOException("trop de redirections")
                        current = toHttpsUrl(URL(URL(current), location).toString()) ?: throw IOException("redirection refusée")
                    }
                    else -> {
                        connection.disconnect()
                        throw HttpStatusException(code)
                    }
                }
            } catch (failure: IOException) {
                connection.disconnect()
                throw failure
            } catch (failure: RuntimeException) {
                connection.disconnect()
                throw IOException(failure)
            }
        }
    }

    /** Le texte d'une liste de lecture (2 Mo au plus) et son adresse finale. */
    @Throws(IOException::class)
    fun fetchPlaylist(
        address: String,
        pageUrl: String,
        userAgent: String,
        cookieFor: (String) -> String?,
        timeoutMs: Int
    ): Playlist {
        val opened = open(address, pageUrl, userAgent, cookieFor, timeoutMs)
        try {
            val type = opened.connection.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
            if (type.startsWith("video/") || type.startsWith("image/")) throw IOException("ce n'est pas une liste")
            val bytes = opened.connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    if (out.size() > MAX_PLAYLIST_BYTES) throw IOException("liste trop grosse")
                }
                out.toByteArray()
            }
            return Playlist(opened.url, String(bytes, Charsets.UTF_8))
        } finally {
            opened.connection.disconnect()
        }
    }

    private fun clean(value: String): String = value.replace("\r", "").replace("\n", "")
}
