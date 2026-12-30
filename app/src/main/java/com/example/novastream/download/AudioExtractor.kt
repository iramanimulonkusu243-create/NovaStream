package com.example.novastream.download

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.novastream.data.SavedMedia
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

/**
 * Extrait le son d'une vidéo téléchargée et l'enregistre en M4A dans Musique/NovaStream.
 *
 * La piste AAC de la vidéo est recopiée telle quelle dans un nouveau fichier MP4 sans image : le son n'est ni décodé ni
 * recompressé, donc aucune perte de qualité et l'opération ne dure que le temps d'une copie. Une vidéo dont le son n'est
 * pas de l'AAC (WebM avec Opus ou Vorbis, par exemple) est refusée ([Outcome.NoAac]) plutôt que recompressée.
 *
 * Tout se passe sur le téléphone : aucun serveur n'est contacté. Le M4A est d'abord écrit dans le cache de l'application,
 * puis copié dans la musique du téléphone ; un fichier à moitié écrit n'est donc jamais visible.
 */
object AudioExtractor {
    sealed interface Outcome {
        /** Le M4A est enregistré (et déjà inscrit par `onSaved`) ; [media] est la ligne de la liste des fichiers enregistrés. */
        data class Saved(val media: SavedMedia) : Outcome

        /** La vidéo n'a pas de piste son AAC. */
        data object NoAac : Outcome

        /** Android 9 et inférieur : l'autorisation d'écrire dans le stockage manque. */
        data object NeedsPermission : Outcome

        data object Failed : Outcome
    }

    /** Sur Android 9 et inférieur, écrire dans le dossier Musique demande l'autorisation de stockage. */
    fun needsLegacyPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

    /**
     * Extrait le son de la vidéo [source] et l'enregistre sous le nom tiré de [title]. [sourceKey] relie le M4A à son
     * origine dans la liste des fichiers enregistrés.
     *
     * [onSaved] est appelé dès que le M4A est enregistré, sans point d'arrêt possible entre l'écriture du fichier et cet appel :
     * une annulation ne peut donc jamais laisser un M4A que la liste ne connaît pas. Annulable : une annulation supprime le
     * fichier provisoire, et le M4A lui-même s'il vient juste d'être écrit.
     */
    suspend fun extractToMusic(
        context: Context,
        source: Uri,
        title: String,
        sourceKey: String,
        onSaved: (SavedMedia) -> Unit
    ): Outcome =
        withContext(Dispatchers.IO) {
            if (needsLegacyPermission(context)) return@withContext Outcome.NeedsPermission
            purgeStaleTemporaries(context)
            val temporary = File(context.cacheDir, tempAudioName(System.nanoTime()))
            try {
                when (copyAacTrack(context, source, temporary)) {
                    Copy.NO_AAC -> Outcome.NoAac
                    Copy.FAILED -> Outcome.Failed
                    Copy.DONE -> {
                        val saved = save(context, temporary, m4aFileName(title), title)
                        if (saved == null) {
                            Outcome.Failed
                        } else {
                            val media = SavedMedia(
                                uri = saved.uri.toString(),
                                name = saved.name,
                                mimeType = M4A_MIME_TYPE,
                                savedAt = System.currentTimeMillis(),
                                source = sourceKey
                            )
                            // Annulé pendant l'écriture : « Annuler » ne laisse rien derrière lui, le M4A est retiré.
                            if (!coroutineContext.isActive) {
                                discard(context, saved)
                                coroutineContext.ensureActive()
                            }
                            onSaved(media)
                            Outcome.Saved(media)
                        }
                    }
                }
            } finally {
                temporary.delete()
            }
        }

    /** Supprime les fichiers provisoires oubliés par une extraction interrompue (application arrêtée en cours de route). */
    private fun purgeStaleTemporaries(context: Context) {
        runCatching {
            val now = System.currentTimeMillis()
            context.cacheDir.listFiles()?.forEach { file ->
                if (file.isFile && isStaleTempAudio(file.name, file.lastModified(), now)) file.delete()
            }
        }
    }

    private enum class Copy { DONE, NO_AAC, FAILED }

    /** Recopie la première piste AAC de [source] dans [target] (MP4 sans image). */
    private suspend fun copyAacTrack(context: Context, source: Uri, target: File): Copy {
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var started = false
        try {
            extractor.setDataSource(context, source, null)
            val mimes: List<String?> = (0 until extractor.trackCount).map { number ->
                extractor.getTrackFormat(number).getString(MediaFormat.KEY_MIME)
            }
            val track = pickAacTrack(mimes) ?: return Copy.NO_AAC
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)

            val output = MediaMuxer(target.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = output
            val index = output.addTrack(format)
            output.start()
            started = true

            val announced = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else {
                null
            }
            val buffer = ByteBuffer.allocate(sampleBufferSize(announced))
            val info = MediaCodec.BufferInfo()
            var firstTime = -1L
            var samples = 0
            while (true) {
                coroutineContext.ensureActive()
                buffer.clear()
                val size = extractor.readSampleData(buffer, 0)
                if (size < 0) break
                val time = extractor.sampleTime
                if (firstTime < 0L) firstTime = time
                val flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    MediaCodec.BUFFER_FLAG_KEY_FRAME
                } else {
                    0
                }
                // Le premier échantillon est ramené à 0 : le M4A commence au début du son, pas au décalage de la vidéo.
                info.set(0, size, maxOf(0L, time - firstTime), flags)
                output.writeSampleData(index, buffer, info)
                samples++
                extractor.advance()
            }
            if (samples == 0) return Copy.FAILED
            // stop() écrit l'index du fichier : sans lui le M4A serait illisible. Une erreur ici compte comme un échec.
            started = false
            output.stop()
            return Copy.DONE
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            return Copy.FAILED
        } catch (memory: OutOfMemoryError) {
            // Téléphone à court de mémoire : un échec propre (la vidéo est gardée) plutôt qu'un arrêt de l'application.
            return Copy.FAILED
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    /** Un M4A enregistré : son adresse, le nom qu'il porte vraiment, et le fichier lui-même quand c'est un fichier ordinaire (Android 9 et inférieur). */
    private class SavedFile(val uri: Uri, val name: String, val file: File? = null)

    private fun save(context: Context, source: File, displayName: String, title: String): SavedFile? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, source, displayName, title)
        } else {
            saveLegacy(context, source, displayName, title)
        }
    } catch (failure: Exception) {
        null
    }

    /** Retire un M4A déjà enregistré (extraction annulée juste après l'écriture). */
    private fun discard(context: Context, saved: SavedFile) {
        runCatching { if (saved.uri.scheme == "content") context.contentResolver.delete(saved.uri, null, null) }
        runCatching { saved.file?.delete() }
    }

    /** Android 10 et plus : Musique/NovaStream via MediaStore, sans autorisation. */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveWithMediaStore(context: Context, source: File, displayName: String, title: String): SavedFile? {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, M4A_MIME_TYPE)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MUSIC + "/" + SAVE_SUBFOLDER)
            put(MediaStore.MediaColumns.TITLE, title)
            // Le fichier reste invisible dans la musique du téléphone tant que la copie n'est pas terminée.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = resolver.insert(collection, values) ?: return null
        return try {
            val output = resolver.openOutputStream(target) ?: throw IOException("destination illisible")
            output.use { destination -> source.inputStream().use { input -> input.copyTo(destination) } }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(target, done, null, null)
            SavedFile(target, storedName(context, target) ?: displayName)
        } catch (failure: Exception) {
            resolver.delete(target, null, null)
            null
        }
    }

    /**
     * Le nom que MediaStore a vraiment donné au fichier : il en ajoute un numéro (« clip (1).m4a ») quand le nom est déjà
     * pris dans le dossier, et c'est ce nom-là que la liste « Mes dossiers » doit montrer. Null si on ne peut pas le lire.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun storedName(context: Context, target: Uri): String? = runCatching {
        context.contentResolver.query(target, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Android 9 et inférieur : copie dans Musique/NovaStream (autorisation de stockage déjà accordée), puis inscription dans MediaStore. */
    @Suppress("DEPRECATION")
    private fun saveLegacy(context: Context, source: File, displayName: String, title: String): SavedFile? {
        val directory = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), SAVE_SUBFOLDER)
        if (!directory.isDirectory && !directory.mkdirs()) return null
        val destination = File(directory, uniqueName(displayName) { File(directory, it).exists() })
        try {
            source.inputStream().use { input -> destination.outputStream().use { output -> input.copyTo(output) } }
        } catch (failure: Exception) {
            destination.delete()
            return null
        }
        val seconds = System.currentTimeMillis() / 1000L
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DATA, destination.absolutePath)
            put(MediaStore.MediaColumns.DISPLAY_NAME, destination.name)
            put(MediaStore.MediaColumns.MIME_TYPE, M4A_MIME_TYPE)
            put(MediaStore.MediaColumns.TITLE, title)
            // Sans taille ni dates, la ligne resterait à 0 octet et mal classée jusqu'au prochain passage du scanner.
            put(MediaStore.MediaColumns.SIZE, destination.length())
            put(MediaStore.MediaColumns.DATE_ADDED, seconds)
            put(MediaStore.MediaColumns.DATE_MODIFIED, seconds)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
        }
        // Une adresse content:// plutôt que file:// : c'est la seule qu'une autre application peut recevoir en partage.
        val inserted = try {
            context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        } catch (failure: Exception) {
            null
        }
        // Le scanner de médias complète la ligne (durée, album…) ; si l'inscription a échoué, c'est lui qui la crée.
        val scanned = scanFile(context, destination, waitForUri = inserted == null)
        return SavedFile(inserted ?: scanned ?: Uri.fromFile(destination), destination.name, destination)
    }

    /** Demande au scanner de médias d'indexer [file] ; attend son adresse (3 secondes au plus) quand [waitForUri]. */
    private fun scanFile(context: Context, file: File, waitForUri: Boolean): Uri? {
        val latch = if (waitForUri) CountDownLatch(1) else null
        var found: Uri? = null
        try {
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(M4A_MIME_TYPE)) { _, uri ->
                found = uri
                latch?.countDown()
            }
            latch?.await(SCAN_WAIT_SECONDS, TimeUnit.SECONDS)
        } catch (failure: Exception) {
            return null
        }
        return if (waitForUri) found else null
    }

    private const val SCAN_WAIT_SECONDS = 3L
}
