package com.example.novastream.download

import android.media.MediaExtractor
import android.media.MediaFormat
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull

/** Lit les pistes et la durée de chaque fichier candidat, sans le télécharger en entier. */
object MetaProbe {
    private const val DEADLINE_MS = 20_000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    suspend fun inspect(urls: List<String>, pageUrl: String, userAgent: String): List<MediaTrackInfo> {
        val found = ConcurrentHashMap<String, MediaTrackInfo>()
        val gate = Semaphore(4)
        // Portée à part : la lecture d'un fichier ne s'interrompt pas, l'attente si.
        val jobs = urls.map { url -> scope.launch { gate.withPermit { read(url, pageUrl, userAgent)?.let { found[url] = it } } } }
        withTimeoutOrNull(DEADLINE_MS) { jobs.joinAll() }
        jobs.forEach { it.cancel() }
        return urls.mapNotNull { found[it] }
    }

    private fun read(url: String, pageUrl: String, userAgent: String): MediaTrackInfo? {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(url, mapOf("User-Agent" to userAgent, "Referer" to pageUrl))
            var video = false
            var audio = false
            var h264 = false
            var height = 0
            var durationUs = 0L
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (format.containsKey(MediaFormat.KEY_DURATION)) durationUs = maxOf(durationUs, format.getLong(MediaFormat.KEY_DURATION))
                if (mime.startsWith("video/")) {
                    video = true
                    h264 = mime == MediaFormat.MIMETYPE_VIDEO_AVC
                    if (format.containsKey(MediaFormat.KEY_HEIGHT)) height = format.getInteger(MediaFormat.KEY_HEIGHT)
                } else if (mime.startsWith("audio/")) {
                    audio = true
                }
            }
            MediaTrackInfo(url, video, audio, h264, height, durationUs / 1000)
        } catch (failure: Exception) {
            null
        } finally {
            extractor.release()
        }
    }
}
