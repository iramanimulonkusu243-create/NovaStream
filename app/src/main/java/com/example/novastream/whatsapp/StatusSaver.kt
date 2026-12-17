package com.example.novastream.whatsapp

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.novastream.data.SavedMedia
import com.example.novastream.data.SavedMediaStore
import com.example.novastream.download.sanitizeFileName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Copie un statut dans la galerie du téléphone (Images/NovaStream ou Films/NovaStream). Sur Android 10 et plus, aucune
 * autorisation n'est nécessaire (MediaStore) ; sur Android 9 et moins, l'écriture dans le stockage est demandée avant.
 */
object StatusSaver {
    private const val FOLDER = "NovaStream"

    sealed interface Result {
        data class Saved(val media: SavedMedia) : Result
        data object AlreadySaved : Result
        data object Failed : Result
    }

    fun needsLegacyPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            PackageManager.PERMISSION_GRANTED

    suspend fun save(context: Context, file: StatusFile, store: SavedMediaStore): Result = withContext(Dispatchers.IO) {
        if (store.isSaved(file.name)) return@withContext Result.AlreadySaved
        val displayName = sanitizeFileName("NovaStream_${file.name}", "NovaStream_statut")
        val savedUri = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveWithMediaStore(context, file, displayName)
            } else {
                saveLegacy(context, file, displayName)
            }
        } catch (e: Exception) {
            null
        }
        if (savedUri == null) return@withContext Result.Failed
        val media = SavedMedia(
            uri = savedUri.toString(),
            name = displayName,
            mimeType = file.mimeType,
            savedAt = System.currentTimeMillis(),
            source = file.name
        )
        store.add(media)
        Result.Saved(media)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveWithMediaStore(context: Context, file: StatusFile, displayName: String): Uri? {
        val resolver = context.contentResolver
        val collection = if (file.isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, file.mimeType)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                (if (file.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES) + "/" + FOLDER
            )
            // Le fichier reste invisible dans la galerie tant que la copie n'est pas terminée.
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val target = resolver.insert(collection, values) ?: return null
        return try {
            val input = resolver.openInputStream(file.uri) ?: throw java.io.IOException("statut illisible")
            input.use { source ->
                val output = resolver.openOutputStream(target) ?: throw java.io.IOException("destination illisible")
                output.use { destination -> source.copyTo(destination) }
            }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(target, done, null, null)
            target
        } catch (e: Exception) {
            resolver.delete(target, null, null)
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(context: Context, file: StatusFile, displayName: String): Uri? {
        val base = Environment.getExternalStoragePublicDirectory(
            if (file.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
        )
        val directory = File(base, FOLDER)
        if (!directory.isDirectory && !directory.mkdirs()) return null
        val destination = File(directory, displayName)
        val input = context.contentResolver.openInputStream(file.uri) ?: return null
        input.use { source -> destination.outputStream().use { output -> source.copyTo(output) } }
        // Fait apparaître le fichier dans la galerie.
        MediaScannerConnection.scanFile(context, arrayOf(destination.absolutePath), arrayOf(file.mimeType), null)
        return Uri.fromFile(destination)
    }
}
