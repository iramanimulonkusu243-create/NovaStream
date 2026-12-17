package com.example.novastream.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.novastream.sites.faviconUrl

/**
 * Icône d'un site : le fichier déjà téléchargé sur le téléphone (voir SiteIconStore) quand il existe, donc visible
 * sans connexion ; sinon l'icône est demandée en ligne. [modifier] donne la taille et la forme (clip).
 */
@Composable
fun SiteIcon(
    siteUrl: String,
    modifier: Modifier = Modifier,
    contentDescription: String? = null
) {
    val store = LocalSiteIcons.current
    val version by store.version.collectAsStateWithLifecycle()
    val model: Any? = remember(siteUrl, version) { store.fileFor(siteUrl) ?: faviconUrl(siteUrl) }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        AsyncImage(
            model = model,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize()
        )
    }
}
