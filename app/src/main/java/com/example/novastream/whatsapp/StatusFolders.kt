package com.example.novastream.whatsapp

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract

/** Les deux applications dont NovaStream sait lire le dossier des statuts. */
enum class WhatsAppApp(val packageName: String, val folderName: String) {
    STANDARD("com.whatsapp", "WhatsApp"),
    BUSINESS("com.whatsapp.w4b", "WhatsApp Business")
}

/** Un statut (image ou vidéo) que WhatsApp a gardé sur le téléphone après qu'on l'a regardé. */
data class StatusFile(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val modifiedAt: Long,
    val size: Long
) {
    val isVideo: Boolean get() = mimeType.startsWith("video/")
    val isImage: Boolean get() = mimeType.startsWith("image/")
}

/**
 * Lecture du dossier « .Statuses » de WhatsApp. NovaStream n'a aucun accès général aux fichiers : l'utilisateur choisit
 * lui-même ce dossier avec le sélecteur de dossiers d'Android (accès limité à ce seul dossier, en lecture), et
 * l'application n'en lit que les images et les vidéos.
 */
object StatusFolders {
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val STATUSES_FOLDER = ".Statuses"

    /** Où le sélecteur de dossiers doit s'ouvrir : le dossier des statuts, à l'emplacement utilisé par la version d'Android. */
    fun initialUri(app: WhatsAppApp): Uri {
        val path = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "Android/media/${app.packageName}/${app.folderName}/Media/$STATUSES_FOLDER"
        } else {
            "${app.folderName}/Media/$STATUSES_FOLDER"
        }
        return DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:$path")
    }

    /** Vrai si le dossier choisi est bien un dossier « .Statuses » (et non un autre dossier du téléphone). */
    fun isStatusesTree(treeUri: Uri): Boolean = try {
        DocumentsContract.getTreeDocumentId(treeUri).substringAfterLast('/') == STATUSES_FOLDER
    } catch (e: IllegalArgumentException) {
        false
    }

    /** Les images et vidéos du dossier, les plus récentes d'abord ; null si le dossier n'est plus accessible. */
    fun list(context: Context, treeUri: Uri): List<StatusFile>? {
        val parentId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (e: IllegalArgumentException) {
            return null
        }
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val cursor = try {
            context.contentResolver.query(children, projection, null, null, null)
        } catch (e: Exception) {
            null
        } ?: return null
        val files = ArrayList<StatusFile>()
        cursor.use { c ->
            while (c.moveToNext()) {
                val mime = c.getString(2).orEmpty()
                if (!mime.startsWith("image/") && !mime.startsWith("video/")) continue
                val documentId = c.getString(0) ?: continue
                files += StatusFile(
                    uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId),
                    name = c.getString(1).orEmpty(),
                    mimeType = mime,
                    modifiedAt = c.getLong(3),
                    size = c.getLong(4)
                )
            }
        }
        return files.sortedByDescending { it.modifiedAt }
    }

    /** Ouvre WhatsApp (ou WhatsApp Business) ; false s'il n'est pas installé. */
    fun openWhatsApp(context: Context): Boolean {
        for (app in WhatsAppApp.entries) {
            val intent = context.packageManager.getLaunchIntentForPackage(app.packageName) ?: continue
            try {
                context.startActivity(intent)
                return true
            } catch (e: ActivityNotFoundException) {
                // On essaie l'autre application.
            }
        }
        return false
    }
}

/** Dossier « .Statuses » choisi par l'utilisateur (adresse conservée avec l'autorisation persistante du système). */
class StatusFolderStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(): Uri? = prefs.getString(KEY_TREE, null)?.let { Uri.parse(it) }

    fun write(uri: Uri) {
        prefs.edit().putString(KEY_TREE, uri.toString()).apply()
    }

    fun clear(context: Context) {
        val current = read()
        if (current != null) {
            // On rend aussi au système l'autorisation d'accès au dossier : NovaStream n'en a plus besoin.
            try {
                context.contentResolver.releasePersistableUriPermission(current, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) {
                // Autorisation déjà retirée.
            }
        }
        prefs.edit().remove(KEY_TREE).apply()
    }

    private companion object {
        const val PREFS_NAME = "novastream_whatsapp"
        const val KEY_TREE = "statuses_tree"
    }
}
