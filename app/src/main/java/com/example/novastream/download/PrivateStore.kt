package com.example.novastream.download

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * L'espace privé de « Mes dossiers » : des fichiers copiés dans le stockage interne de NovaStream. Ils n'apparaissent ni
 * dans la galerie ni dans les autres applications ; l'écran ne les montre qu'après le verrou choisi : celui du téléphone, ou un code PIN, un schéma ou un mot de passe définis dans
 * l'application. Ils ne sont pas chiffrés (le système Android les isole), et ils disparaissent si NovaStream est désinstallée
 * ou si ses données sont effacées. Aucune copie ne quitte le téléphone.
 */
class PrivateStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val directory = File(appContext.filesDir, DIRECTORY_NAME)

    // Les entrées dont le fichier a disparu (stockage effacé à la main) sont oubliées au démarrage.
    private val _items = MutableStateFlow(
        parsePrivateItems(prefs.getString(KEY_ITEMS, null)).filter { File(directory, it.id).isFile }
    )
    val items: StateFlow<List<PrivateItem>> = _items.asStateFlow()

    // Ouvert après le code du téléphone ; refermé quand l'appli quitte l'écran, quand on change d'onglet ou de page.
    // L'état vit ici (et non dans l'écran) pour que la fermeture de l'appli le referme même depuis le lecteur.
    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    // Le verrou de l'espace privé : celui du téléphone par défaut, ou un code, schéma ou mot de passe de l'application.
    private val _lock = MutableStateFlow(parsePrivateLockType(prefs.getString(KEY_LOCK_TYPE, null)))
    val lock: StateFlow<PrivateLockType> = _lock.asStateFlow()

    fun unlock() {
        _unlocked.value = true
    }

    fun lock() {
        _unlocked.value = false
    }

    /**
     * Définit le verrou de l'espace privé. Pour un code, un schéma ou un mot de passe, [secret] est la valeur déjà
     * validée par l'interface (le schéma sérialisé par [serializePattern]) : seule son empreinte avec sel est gardée,
     * jamais le secret lui-même. Pour le verrou du téléphone, tout secret mémorisé est effacé.
     */
    fun setLock(type: PrivateLockType, secret: String?) {
        if (type == PrivateLockType.DEVICE) {
            prefs.edit().remove(KEY_LOCK_SALT).remove(KEY_LOCK_HASH).putString(KEY_LOCK_TYPE, type.name).apply()
            _lock.value = type
            return
        }
        val value = secret?.trim().orEmpty()
        val valid = when (type) {
            PrivateLockType.PIN -> isValidPrivatePin(value)
            PrivateLockType.PASSWORD -> isValidPrivatePassword(value)
            PrivateLockType.PATTERN -> parsePattern(value) != null
            else -> false
        }
        if (!valid) return
        val salt = privateLockSalt()
        prefs.edit()
            .putString(KEY_LOCK_TYPE, type.name)
            .putString(KEY_LOCK_SALT, salt)
            .putString(KEY_LOCK_HASH, privateLockHash(value, salt))
            .apply()
        _lock.value = type
    }

    /** Vrai si [value] (code, mot de passe ou schéma sérialisé) correspond au verrou choisi dans l'application. */
    fun verify(value: String): Boolean {
        val salt = prefs.getString(KEY_LOCK_SALT, null) ?: return false
        val hash = prefs.getString(KEY_LOCK_HASH, null) ?: return false
        return verifyPrivateLock(value.trim(), salt, hash)
    }

    fun fileOf(item: PrivateItem): File = File(directory, item.id)
    /**
     * Copie [source] dans l'espace privé. Retourne l'élément créé, ou null si la copie a échoué (place insuffisante,
     * fichier illisible) : l'original n'est alors pas touché, c'est à l'appelant de le supprimer après un succès.
     */
    suspend fun add(
        source: Uri,
        title: String,
        kind: FileKind,
        mimeType: String,
        extension: String,
        quality: String
    ): PrivateItem? = withContext(Dispatchers.IO) {
        directory.mkdirs()
        val id = UUID.randomUUID().toString()
        val target = File(directory, id)
        try {
            val input = appContext.contentResolver.openInputStream(source) ?: return@withContext null
            input.use { stream -> target.outputStream().use { out -> stream.copyTo(out) } }
        } catch (failure: Exception) {
            target.delete()
            return@withContext null
        }
        val item = PrivateItem(id, title, kind, mimeType, extension, target.length(), quality, System.currentTimeMillis())
        update { listOf(item) + it }
        item
    }

    fun rename(id: String, title: String) = update { list -> list.map { if (it.id == id) it.copy(title = title) else it } }

    fun remove(id: String) {
        if (!isSafePrivateId(id)) return
        File(directory, id).delete()
        update { list -> list.filterNot { it.id == id } }
    }

    /**
     * Remet le fichier dans le dossier Téléchargements/NovaStream du téléphone, puis le retire de l'espace privé.
     * Retourne faux si la copie échoue (le fichier reste alors dans l'espace privé). Android 9 et inférieur : demande
     * l'autorisation d'écriture, déjà accordée si un téléchargement a été lancé depuis le navigateur.
     */
    suspend fun restore(item: PrivateItem): Boolean = withContext(Dispatchers.IO) {
        val file = fileOf(item)
        if (!file.isFile) return@withContext false
        val name = friendlyFileName(item.title, item.extension)
        val copied = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType.ifBlank { "application/octet-stream" })
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$SAVE_SUBFOLDER")
                }
                val target = appContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (target == null) {
                    false
                } else {
                    val out = appContext.contentResolver.openOutputStream(target)
                    if (out == null) {
                        false
                    } else {
                        out.use { stream -> file.inputStream().use { it.copyTo(stream) } }
                        true
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), SAVE_SUBFOLDER)
                folder.mkdirs()
                file.copyTo(freeName(folder, name))
                true
            }
        } catch (failure: Exception) {
            false
        }
        if (copied) remove(item.id)
        copied
    }

    private fun freeName(folder: File, name: String): File {
        var candidate = File(folder, name)
        var number = 1
        val stem = name.substringBeforeLast('.', name)
        val extension = if (name.contains('.')) "." + name.substringAfterLast('.') else ""
        while (candidate.exists() && number < 1000) {
            candidate = File(folder, "$stem ($number)$extension")
            number++
        }
        return candidate
    }

    private fun update(change: (List<PrivateItem>) -> List<PrivateItem>) {
        val updated = change(_items.value)
        if (updated == _items.value) return
        _items.value = updated
        prefs.edit().putString(KEY_ITEMS, writePrivateItems(updated)).apply()
    }

    private companion object {
        const val PREFS_NAME = "novastream_private"
        const val KEY_ITEMS = "items"
        const val DIRECTORY_NAME = "private"
        const val KEY_LOCK_TYPE = "lockType"
        const val KEY_LOCK_SALT = "lockSalt"
        const val KEY_LOCK_HASH = "lockHash"
    }
}
