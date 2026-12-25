package com.example.novastream.ui.common

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.novastream.R

/**
 * Bouton rond rouge profond « revenir en haut » : il apparaît en fondu quand on a fait défiler la liste vers le bas
 * ([visible]) et ramène tout en haut d'un geste ([onClick]). L'écran qui l'affiche le place en bas, au centre.
 */
@Composable
fun ScrollToTopButton(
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
            icon = Icons.Filled.KeyboardArrowUp,
            contentDescription = stringResource(R.string.action_scroll_top),
            onClick = onClick,
            diameter = 48.dp,
            iconSize = 30.dp,
            iconNudge = (-6).dp   // la flèche monte au toucher
        )
    }
}
