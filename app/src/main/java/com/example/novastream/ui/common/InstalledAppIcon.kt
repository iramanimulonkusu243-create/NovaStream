package com.example.novastream.ui.common

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

/** WhatsApp, puis WhatsApp Business (les deux sont déclarés dans `<queries>` du manifeste : Android 11 et plus l'exigent). */
val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

/** Nom d'un éventuel fichier `res/drawable/whatsapp_icon.png` ajouté par le propriétaire de l'application (voir README). */
const val WHATSAPP_ICON_OVERRIDE = "whatsapp_icon"

private const val ICON_SIZE_PX = 192

/**
 * L'icône de l'application installée telle que le téléphone l'affiche (jamais redessinée par NovaStream), ou null si
 * aucune des applications de [packageNames] n'est installée. Un fichier `res/drawable/<overrideName>` fourni avec
 * l'application a la priorité.
 */
@Composable
fun rememberAppIcon(packageNames: List<String>, overrideName: String? = null): ImageBitmap? {
    val context = LocalContext.current
    return remember(context, packageNames, overrideName) { loadAppIcon(context, packageNames, overrideName) }
}

fun loadAppIcon(context: Context, packageNames: List<String>, overrideName: String? = null): ImageBitmap? {
    if (overrideName != null) {
        val id = context.resources.getIdentifier(overrideName, "drawable", context.packageName)
        if (id != 0) {
            val bitmap = runCatching { ContextCompat.getDrawable(context, id)?.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX) }.getOrNull()
            if (bitmap != null) return bitmap.asImageBitmap()
        }
    }
    val manager = context.packageManager
    for (name in packageNames) {
        val drawable = try {
            manager.getApplicationIcon(name)
        } catch (e: PackageManager.NameNotFoundException) {
            continue // pas installée (ou non déclarée dans <queries>)
        }
        val bitmap = runCatching { drawable.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX) }.getOrNull() ?: continue
        return bitmap.asImageBitmap()
    }
    return null
}
