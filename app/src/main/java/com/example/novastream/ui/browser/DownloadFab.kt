package com.example.novastream.ui.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.ui.common.DeepRedRoundButton

/**
 * Bouton de téléchargement flottant de l'application, en bas à droite de la page web : rond, rouge profond, avec la même
 * réponse au toucher que les boutons posés sur les fichiers (enfoncement, onde, flèche qui tombe, anneau).
 *
 * C'est le filet de sécurité des boutons de la page : il n'est visible que lorsque la page contient un fichier mais qu'aucun
 * bouton de la page n'est affiché à l'écran (voir [com.example.novastream.download.showsFloatingDownload]). Un appui demande à la
 * page d'ouvrir la feuille de choix pour son fichier principal (`window.__novaPick()` dans DownloadScript.kt) ; rien n'est
 * téléchargé sans la confirmation de la personne.
 */
@Composable
fun DownloadFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(initialScale = 0.6f),
        exit = fadeOut() + scaleOut(targetScale = 0.6f)
    ) {
        DeepRedRoundButton(
            icon = Icons.Filled.Download,
            contentDescription = stringResource(R.string.download_button_label),
            onClick = onClick,
            diameter = 56.dp,
            iconSize = 28.dp,
            iconNudge = 6.dp,   // la flèche « tombe » au toucher
            ringOnClick = true
        )
    }
}
