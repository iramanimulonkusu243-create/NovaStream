package com.example.novastream.download

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Enregistre une vidéo diffusée en morceaux HLS : télécharge les morceaux dans l'ordre (quelques-uns à la fois) et les
 * assemble en un seul fichier dans Téléchargements/NovaStream. Un service au premier plan garde le téléchargement en vie
 * quand on quitte l'application (voir [HlsDownloadService]).
 *
 * Limites voulues : flux chiffrés ou sous DRM, directs et flux à son séparé ne sont pas enregistrés (voir
 * [HlsUnsupported]) ; le fichier est un .ts (morceaux MPEG-TS, lisible par NovaStream et par les lecteurs vidéo courants)
 * ou un .mp4 (morceaux fMP4), sans reconversion.
 */
object HlsJobs {
    private const val PARALLEL_SEGMENTS = 4
    private const val MAX_SEGMENT_BYTES = 64 * 1024 * 1024
    private const val SEGMENT_ATTEMPTS = 3
    private const val MAX_RESUMES = 5
    private const val SEGMENT_TIMEOUT_MS = 20_000
    private const val PLAYLIST_TIMEOUT_MS = 10_000

    private class InvalidSegmentException(message: String) : IOException(message)

    /** Ce que la personne a choisi, et ce qu'il faut pour demander les morceaux comme le ferait la page. */
    class Params(
        val playlistUrl: String,
        val pageUrl: String,
        val userAgent: String,
        val fileName: String,
        val folder: SaveFolder,
        val cookieFor: (String) -> String?
    )

    /** Une liste de morceaux prête à être téléchargée. */
    class Plan(val media: HlsParse.Media, val extension: String)

    sealed interface Preparation {
        data class Ready(val plan: Plan) : Preparation
        data class Unsupported(val reason: HlsUnsupported) : Preparation
        data object Unreachable : Preparation
    }

    /** Cause du dernier échec (type et message, sans adresse), pour le diagnostic. */
    @Volatile
    var lastError: String? = null
        private set

    private fun describe(failure: Exception): String =
        (failure.javaClass.simpleName + " : " + failure.message.orEmpty().replace(Regex("""https?://\S+"""), "[adresse]")).take(200)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = ConcurrentHashMap<Long, Job>()

    @Volatile
    private var sharedStore: HlsJobStore? = null

    fun store(context: Context): HlsJobStore =
        sharedStore ?: synchronized(this) {
            sharedStore ?: HlsJobStore(context.applicationContext).also { sharedStore = it }
        }

    /** Lit la liste de lecture choisie (et, si c'est une liste principale, sa meilleure qualité avec son son). */
    suspend fun prepare(params: Params): Preparation = withContext<Preparation>(Dispatchers.IO) {
        var address = params.playlistUrl
        repeat(2) {
            val playlist = try {
                HlsNetwork.fetchPlaylist(address, params.pageUrl, params.userAgent, params.cookieFor, PLAYLIST_TIMEOUT_MS)
            } catch (failure: IOException) {
                return@withContext Preparation.Unreachable
            }
            when (val parsed = parseHlsPlaylist(playlist.text, playlist.url)) {
                is HlsParse.Media -> return@withContext Preparation.Ready(Plan(parsed, hlsExtension(parsed)))
                is HlsParse.Unsupported -> return@withContext Preparation.Unsupported(parsed.reason)
                is HlsParse.Master -> {
                    val best = usableVariants(parsed.variants).lastOrNull { !it.audioOnly }
                        ?: usableVariants(parsed.variants).lastOrNull()
                        ?: return@withContext Preparation.Unsupported(HlsUnsupported.SEPARATE_AUDIO)
                    address = best.url
                }
            }
        }
        Preparation.Unsupported(HlsUnsupported.NOT_HLS)
    }

    /** Lance le téléchargement ; renvoie son numéro (il apparaît tout de suite dans « Mes dossiers »). */
    fun enqueue(context: Context, params: Params, plan: Plan): Long {
        val app = context.applicationContext
        val store = store(app)
        val id = store.nextId()
        val name = withHlsExtension(params.fileName, plan.extension)
        val mime = hlsMimeType(plan.extension)
        store.put(
            HlsJobRecord(id, name, DownloadState.PENDING, 0L, -1L, mime, System.currentTimeMillis(), null)
        )
        // Le service garde le processus en vie ; s'il ne peut pas démarrer, le téléchargement continue tant que l'application vit.
        try {
            ContextCompat.startForegroundService(app, Intent(app, HlsDownloadService::class.java))
        } catch (refused: RuntimeException) {
            // Sans service : le téléchargement est quand même lancé.
        }
        running[id] = scope.launch {
            try {
                download(app, store, id, name, mime, params, plan)
            } finally {
                running.remove(id)
            }
        }
        return id
    }

    /** Télécharge l'image et le son séparés, puis les réunit en un MP4. Suivi comme les flux HLS. */
    fun enqueueMerge(context: Context, params: Params, audioUrl: String): Long {
        val app = context.applicationContext
        val store = store(app)
        val id = store.nextId()
        val name = withHlsExtension(params.fileName, "mp4")
        store.put(HlsJobRecord(id, name, DownloadState.PENDING, 0L, -1L, "video/mp4", System.currentTimeMillis(), null))
        try {
            ContextCompat.startForegroundService(app, Intent(app, HlsDownloadService::class.java))
        } catch (refused: RuntimeException) {
            // Sans service : le téléchargement est quand même lancé.
        }
        running[id] = scope.launch {
            try {
                merge(app, store, id, name, params, audioUrl)
            } finally {
                running.remove(id)
            }
        }
        return id
    }

    private suspend fun merge(context: Context, store: HlsJobStore, id: Long, name: String, params: Params, audioUrl: String) {
        val video = File(context.cacheDir, "merge-$id.video")
        val audio = File(context.cacheDir, "merge-$id.audio")
        val joined = File(context.cacheDir, "merge-$id.mp4")
        var output: Output? = null
        try {
            store.put(HlsJobRecord(id, name, DownloadState.RUNNING, 0L, -1L, "video/mp4", System.currentTimeMillis(), null))
            // Taille totale demandée d'avance pour afficher un pourcentage (-1 : inconnue).
            val sizes = listOf(params.playlistUrl, audioUrl).map { sizeOf(it, params) }
            val total = if (sizes.all { it > 0L }) sizes.sum() else -1L
            var bytes = 0L
            var shownAt = 0L
            for ((address, file) in listOf(params.playlistUrl to video, audioUrl to audio)) {
                val before = bytes
                fetchToFile(address, file, params) { received ->
                    bytes = before + received
                    val now = System.currentTimeMillis()
                    if (now - shownAt >= 400L) {
                        shownAt = now
                        store.progress(id, bytes, total)
                    }
                }
            }
            // Assemblage : la barre repasse en mode « en cours » sans pourcentage.
            store.progress(id, bytes, -1L)
            TrackMerger.merge(video, audio, joined)
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            val opened = openOutput(context, params.folder, name, "video/mp4")
            output = opened
            joined.inputStream().use { it.copyTo(opened.stream) }
            opened.stream.close()
            val localUri = opened.finish()
            output = null
            val size = joined.length()
            store.put(HlsJobRecord(id, name, DownloadState.COMPLETED, size, size, "video/mp4", System.currentTimeMillis(), localUri))
        } catch (cancelled: CancellationException) {
            output?.abort()
            throw cancelled
        } catch (failure: Exception) {
            output?.abort()
            lastError = describe(failure)
            store.put(HlsJobRecord(id, name, DownloadState.FAILED, 0L, -1L, "video/mp4", System.currentTimeMillis(), null))
        } finally {
            video.delete()
            audio.delete()
            joined.delete()
        }
    }

    private fun sizeOf(address: String, params: Params): Long = try {
        val opened = HlsNetwork.open(address, params.pageUrl, params.userAgent, params.cookieFor, SEGMENT_TIMEOUT_MS)
        try {
            opened.connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
        } finally {
            opened.connection.disconnect()
        }
    } catch (failure: IOException) {
        -1L
    }

    /** Télécharge un fichier entier ; après une coupure, reprend là où il s'était arrêté. */
    private suspend fun fetchToFile(address: String, file: File, params: Params, onProgress: (Long) -> Unit) {
        var received = 0L
        var failures = 0
        while (true) {
            val before = received
            try {
                val opened = HlsNetwork.open(
                    address, params.pageUrl, params.userAgent, params.cookieFor, SEGMENT_TIMEOUT_MS, received
                )
                try {
                    val connection = opened.connection
                    val resumed = connection.responseCode == 206
                    if (resumed && connection.getHeaderField("Content-Range")?.startsWith("bytes $received-") != true) {
                        received = 0L
                        throw IOException("reprise refusée")
                    }
                    if (!resumed) received = 0L
                    val length = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                    val expected = if (length < 0L) -1L else received + length
                    connection.inputStream.use { input ->
                        FileOutputStream(file, received > 0L).use { out ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                                out.write(buffer, 0, read)
                                received += read
                                onProgress(received)
                            }
                        }
                    }
                    if (expected < 0L || received >= expected) return
                    throw IOException("fichier incomplet")
                } finally {
                    opened.connection.disconnect()
                }
            } catch (failure: IOException) {
                if (failure is HlsNetwork.HttpStatusException && !failure.isRetryable) throw failure
                // Une tentative qui a avancé ne compte pas comme un échec de suite.
                if (received > before) failures = 0
                if (++failures > MAX_RESUMES) throw failure
                delay(2_000L * failures)
            }
        }
    }

    /** Annule un téléchargement en cours, ou supprime le fichier d'un téléchargement terminé. */
    fun remove(context: Context, id: Long) {
        val app = context.applicationContext
        val store = store(app)
        val record = store.get(id)
        running.remove(id)?.cancel()
        store.remove(id)
        record?.localUri?.let { deleteOutput(app, it) }
    }

    private suspend fun download(
        context: Context,
        store: HlsJobStore,
        id: Long,
        name: String,
        mime: String,
        params: Params,
        plan: Plan
    ) {
        var output: Output? = null
        try {
            store.put(HlsJobRecord(id, name, DownloadState.RUNNING, 0L, -1L, mime, System.currentTimeMillis(), null))
            val opened = openOutput(context, params.folder, name, mime)
            output = opened
            val urls = ArrayList<String>(plan.media.segments.size + 1)
            plan.media.initUrl?.let { urls += it }
            plan.media.segments.forEach { urls += it.url }
            var bytes = 0L
            var done = 0
            var lastProgressAt = 0L
            coroutineScope {
                val pending = java.util.ArrayDeque<Deferred<ByteArray>>()
                var next = 0
                while (done < urls.size) {
                    while (pending.size < PARALLEL_SEGMENTS && next < urls.size) {
                        val address = urls[next++]
                        pending.add(async { fetchSegment(address, params) })
                    }
                    val data = pending.removeFirst().await()
                    ensureActive()
                    opened.stream.write(data)
                    bytes += data.size
                    done++
                    val now = System.currentTimeMillis()
                    if (now - lastProgressAt >= 400L || done == urls.size) {
                        lastProgressAt = now
                        store.progress(id, bytes, if (done >= urls.size) bytes else bytes * urls.size / done)
                    }
                }
            }
            opened.stream.flush()
            opened.stream.close()
            val localUri = opened.finish()
            output = null
            store.put(HlsJobRecord(id, name, DownloadState.COMPLETED, bytes, bytes, mime, System.currentTimeMillis(), localUri))
        } catch (cancelled: CancellationException) {
            output?.abort()
            throw cancelled
        } catch (failure: Exception) {
            output?.abort()
            lastError = describe(failure)
            store.put(HlsJobRecord(id, name, DownloadState.FAILED, 0L, -1L, mime, System.currentTimeMillis(), null))
        }
    }

    /** Un morceau, en mémoire (nouvelle tentative possible sans rien écrire en double). */
    private suspend fun fetchSegment(address: String, params: Params): ByteArray {
        var lastFailure: IOException? = null
        for (attempt in 1..SEGMENT_ATTEMPTS) {
            try {
                val opened = HlsNetwork.open(address, params.pageUrl, params.userAgent, params.cookieFor, SEGMENT_TIMEOUT_MS)
                try {
                    val type = opened.connection.contentType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
                    if (
                        type.startsWith("text/") ||
                        type == "application/json" ||
                        type.endsWith("+json") ||
                        type == "application/xml" ||
                        type.endsWith("+xml")
                    ) {
                        throw InvalidSegmentException("réponse texte au lieu d'un morceau")
                    }
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(32 * 1024)
                    opened.connection.inputStream.use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            if (out.size() > MAX_SEGMENT_BYTES) throw InvalidSegmentException("morceau trop gros")
                        }
                    }
                    if (out.size() == 0) throw InvalidSegmentException("morceau vide")
                    return out.toByteArray()
                } finally {
                    opened.connection.disconnect()
                }
            } catch (failure: InvalidSegmentException) {
                throw failure
            } catch (failure: HlsNetwork.HttpStatusException) {
                lastFailure = failure
                if (!failure.isRetryable || attempt == SEGMENT_ATTEMPTS) throw failure
                delay(1_000L * attempt)
            } catch (failure: IOException) {
                lastFailure = failure
                if (attempt < SEGMENT_ATTEMPTS) delay(1_000L * attempt)
            }
        }
        throw lastFailure ?: IOException("morceau introuvable")
    }

    // ----- Le fichier de sortie : MediaStore (Android 10 et plus) ou dossier public (Android 9 et moins) -----

    private class Output(
        val stream: OutputStream,
        /** Termine l'écriture et donne l'adresse du fichier. */
        val finish: () -> String,
        /** Jette le fichier en cours. */
        val abort: () -> Unit
    )

    private fun openOutput(context: Context, folder: SaveFolder, name: String, mime: String): Output {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SAVE_SUBFOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: throw IOException("création refusée")
            val stream = try {
                resolver.openOutputStream(uri) ?: throw IOException("écriture refusée")
            } catch (failure: Exception) {
                resolver.delete(uri, null, null)
                throw IOException(failure)
            }
            return Output(
                stream = stream.buffered(256 * 1024),
                finish = {
                    val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                    if (resolver.update(uri, done, null, null) <= 0) {
                        throw IOException("publication du fichier refusée")
                    }
                    uri.toString()
                },
                abort = {
                    try { stream.close() } catch (ignored: Exception) { }
                    try { resolver.delete(uri, null, null) } catch (ignored: Exception) { }
                }
            )
        }
        @Suppress("DEPRECATION")
        val root = File(Environment.getExternalStoragePublicDirectory(folder.publicDir), SAVE_SUBFOLDER)
        if (!root.isDirectory && !root.mkdirs()) throw IOException("dossier refusé")
        val file = File(root, uniqueFileName(name) { File(root, it).exists() })
        val stream = FileOutputStream(file).buffered(256 * 1024)
        return Output(
            stream = stream,
            finish = { Uri.fromFile(file).toString() },
            abort = {
                try { stream.close() } catch (ignored: Exception) { }
                file.delete()
            }
        )
    }

    private fun deleteOutput(context: Context, uriString: String) {
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        } catch (ignored: Exception) {
            // Déjà supprimé : rien à faire.
        }
    }
}
