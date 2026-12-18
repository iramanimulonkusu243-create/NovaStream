package com.example.novastream.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.novastream.sites.faviconUrl

/**
 * Icône d'un site : le fichier déjà téléchargé sur le téléphone (voir SiteIconStore) quand il existe, donc visible
 * sans connexion ; sinon l'icône est demandée en ligne. [modifier] donne la taille et la forme (clip).
 *
 * [placeholder] est dessiné tant que l'icône du site n'est pas disponible (premier lancement hors connexion, par exemple).
 */
@Composable
fun SiteIcon(
    siteUrl: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    placeholder: (@Composable BoxScope.() -> Unit)? = null
) {
    val store = LocalSiteIcons.current
    val version by store.version.collectAsStateWithLifecycle()
    val model: Any? = remember(siteUrl, version) { store.fileFor(siteUrl) ?: faviconUrl(siteUrl) }
    var loaded by remember(model) { mutableStateOf(false) }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (!loaded) placeholder?.invoke(this)
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            onSuccess = { loaded = true }
        )
    }
}
