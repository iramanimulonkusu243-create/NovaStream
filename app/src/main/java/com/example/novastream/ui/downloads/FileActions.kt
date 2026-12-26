package com.example.novastream.ui.downloads

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.novastream.R
import java.io.File

// Gestes sur les fichiers de « Mes dossiers » : ouvrir, partager, supprimer, lire la durée.

internal fun fileExists(context: Context, uri: Uri): Boolean = try {
    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
} catch (e: Exception) {
    false
}

internal fun fileSize(context: Context, uri: Uri?): Long {
    if (uri == null) return 0L
    return try {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
    } catch (e: Exception) {
        0L
    }
}

/** Ouvre le fichier avec une autre application (PDF, archive…) ; l'autorisation de lecture est prêtée à cette application seulement. */
internal fun openWithOtherApp(context: Context, uri: Uri, mime: String) {
    val intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, mime.ifBlank { "*/*" })
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.error_cannot_open, Toast.LENGTH_LONG).show()
    }
}

/** Partage le fichier avec une autre application (messagerie, Bluetooth…) : le fichier lui-même est prêté, pas son adresse Web. */
internal fun shareFile(context: Context, uri: Uri, mime: String) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(mime.ifBlank { "*/*" })
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // ClipData : c'est elle qui transmet l'autorisation de lecture à l'application choisie dans la liste.
    send.clipData = ClipData.newRawUri("", uri)
    try {
        context.startActivity(Intent.createChooser(send, context.getString(R.string.files_share_chooser)))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(context, R.string.error_cannot_open, Toast.LENGTH_LONG).show()
    }
}

/** Supprime un fichier enregistré dans la galerie (MediaStore) ou, sur Android 9 et inférieur, un simple fichier. */
internal fun deleteSavedFile(context: Context, uriString: String) {
    val uri = Uri.parse(uriString)
    try {
        if (uri.scheme == "file") {
            uri.path?.let { File(it).delete() }
        } else {
            context.contentResolver.delete(uri, null, null)
        }
    } catch (e: Exception) {
        // Le fichier n'existe plus ou n'est plus à nous : la ligne disparaît quand même de la liste.
    }
}

/** Durée d'une vidéo ou d'un son en millisecondes, 0 si elle ne peut pas être lue (à appeler hors du fil principal). */
internal fun readDurationMs(context: Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (e: Exception) {
        0L
    } finally {
        try {
            retriever.release()
        } catch (e: Exception) {
            // Rien à libérer.
        }
    }
}

/** Adresse prêtable à une autre application pour un fichier de l'espace privé (voir res/xml/file_paths.xml). */
internal fun privateShareUri(context: Context, file: File): Uri? = try {
    FileProvider.getUriForFile(context, context.packageName + ".files", file)
} catch (e: IllegalArgumentException) {
    null
}
