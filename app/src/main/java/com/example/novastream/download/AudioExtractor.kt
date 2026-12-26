package com.example.novastream.download

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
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
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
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
        /** Le M4A est enregistré ; [media] est la ligne à ajouter à la liste des fichiers enregistrés. */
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
     * origine dans la liste des fichiers enregistrés. Annulable : une annulation supprime le fichier provisoire.
     */
    suspend fun extractToMusic(context: Context, source: Uri, title: String, sourceKey: String): Outcome =
        withContext(Dispatchers.IO) {
            if (needsLegacyPermission(context)) return@withContext Outcome.NeedsPermission
            val temporary = File(context.cacheDir, "audio-" + System.nanoTime() + "." + M4A_EXTENSION)
            try {
                when (copyAacTrack(context, source, temporary)) {
                    Copy.NO_AAC -> Outcome.NoAac
                    Copy.FAILED -> Outcome.Failed
                    Copy.DONE -> {
                        val saved = save(context, temporary, m4aFileName(title), title)
                        if (saved == null) {
                            Outcome.Failed
                        } else {
                            Outcome.Saved(
                                SavedMedia(
                                    uri = saved.uri.toString(),
                                    name = saved.name,
                                    mimeType = M4A_MIME_TYPE,
                                    savedAt = System.currentTimeMillis(),
                                    source = sourceKey
                                )
                            )
                        }
                    }
                }
            } finally {
                temporary.delete()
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
        } finally {
            if (started) runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
        }
    }

    private class SavedFile(val uri: Uri, val name: String)

    private fun save(context: Context, source: File, displayName: String, title: String): SavedFile? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStore(context, source, displayName, title)
        } else {
            saveLegacy(context, source, displayName, title)
        }
    } catch (failure: Exception) {
        null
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
            SavedFile(target, displayName)
        } catch (failure: Exception) {
            resolver.delete(target, null, null)
            null
        }
    }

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
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DATA, destination.absolutePath)
            put(MediaStore.MediaColumns.DISPLAY_NAME, destination.name)
            put(MediaStore.MediaColumns.MIME_TYPE, M4A_MIME_TYPE)
            put(MediaStore.MediaColumns.TITLE, title)
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
        }
        // Une adresse content:// plutôt que file:// : c'est la seule qu'une autre application peut recevoir en partage.
        val inserted = try {
            context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        } catch (failure: Exception) {
            null
        }
        return SavedFile(inserted ?: Uri.fromFile(destination), destination.name)
    }
}
