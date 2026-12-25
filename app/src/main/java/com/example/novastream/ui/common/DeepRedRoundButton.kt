package com.example.novastream.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.novastream.ui.theme.NovaDeepRed
import kotlinx.coroutines.launch

/**
 * Bouton rond rouge profond de NovaStream, icône blanche : base du bouton « revenir en haut » et du bouton de téléchargement.
 *
 * Réponse au toucher, dans l'ordre où l'œil la perçoit :
 *  - le bouton s'enfonce (il rétrécit à 88 %) tant que le doigt est posé, puis rebondit en reprenant sa taille ;
 *  - une onde claire part du doigt (effet de vague d'Android, limité au disque) ;
 *  - l'icône se déplace de [iconNudge] puis revient en rebondissant (négatif = elle monte, positif = elle descend) ;
 *  - si [ringOnClick], un anneau rouge s'élargit autour du bouton puis s'efface (0,56 s).
 *
 * Les animations suivent le réglage « Supprimer les animations » d'Android : elles sont alors instantanées.
 *
 * @param diameter diamètre du disque (48 dp au moins pour rester facile à toucher)
 * @param contentDescription nom du bouton pour les lecteurs d'écran
 */
@Composable
fun DeepRedRoundButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    iconNudge: Dp = 0.dp,
    ringOnClick: Boolean = false
) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) PRESSED_SCALE else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "deepRedPress"
    )
    val scope = rememberCoroutineScope()
    val ring = remember { Animatable(0f) }   // 0 : au repos ; entre 0 et 1 : l'anneau s'élargit
    val nudge = remember { Animatable(0f) }  // 0 : icône en place ; 1 : icône déplacée de [iconNudge]

    Box(
        modifier = modifier
            .size(diameter)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .drawBehind {
                val progress = ring.value
                if (progress > 0f && progress < 1f) {
                    val reach = RING_REACH.toPx()
                    drawCircle(
                        color = NovaDeepRed.copy(alpha = RING_ALPHA * (1f - progress)),
                        radius = size.minDimension / 2f + reach * progress,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = Stroke(width = (RING_STROKE.toPx() * (1f - progress)).coerceAtLeast(1f))
                    )
                }
            }
            .shadow(elevation = 6.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(NovaDeepRed)
            .clickable(
                interactionSource = interactions,
                indication = LocalIndication.current,
                role = Role.Button
            ) {
                if (ringOnClick) {
                    scope.launch {
                        ring.snapTo(0f)
                        ring.animateTo(1f, tween(durationMillis = RING_MILLIS, easing = FastOutSlowInEasing))
                    }
                }
                if (iconNudge != 0.dp) {
                    scope.launch {
                        nudge.animateTo(1f, tween(durationMillis = 110, easing = FastOutSlowInEasing))
                        nudge.animateTo(
                            0f,
                            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
                        )
                    }
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer { translationY = nudge.value * iconNudge.toPx() }
        )
    }
}

private const val PRESSED_SCALE = 0.88f
private const val RING_ALPHA = 0.55f
private const val RING_MILLIS = 560
private val RING_REACH = 14.dp
private val RING_STROKE = 4.dp
