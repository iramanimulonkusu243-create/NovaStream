package com.example.novastream.ui.common

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * État d'un en-tête qui défile avec la liste qu'il surmonte (barre de recherche, catégories, raccourcis…).
 *
 * - Quand on fait défiler la liste vers le bas de l'écran (le doigt monte), l'en-tête remonte avec elle jusqu'à
 *   disparaître : il ne reste que les vidéos.
 * - Dès qu'on remonte, même d'un geste léger et même au milieu de la liste, l'en-tête redescend : on retrouve la
 *   recherche sans avoir à revenir tout en haut.
 *
 * Branchement : [connection] sur le parent de l'en-tête et de la liste (`Modifier.nestedScroll(state.connection)`),
 * puis [CollapsingHeader] autour du contenu de l'en-tête.
 */
@Stable
class CollapsingHeaderState {
    /** Hauteur de l'en-tête déplié, en pixels (mesurée par [CollapsingHeader]). */
    var heightPx by mutableFloatStateOf(0f)
        internal set

    /** Décalage actuel : 0 = déplié, `-heightPx` = entièrement caché. */
    var offsetPx by mutableFloatStateOf(0f)
        internal set

    /** Vrai : l'en-tête reste déplié quoi qu'on fasse défiler (sélection de fichiers en cours, espace privé verrouillé…). */
    var pinned by mutableStateOf(false)
        private set

    /** Replie ou déplie l'en-tête d'un coup (après un changement de recherche ou de catégorie, il est de nouveau visible). */
    fun expand() {
        offsetPx = 0f
    }

    /** Épingle l'en-tête déplié ([pinned] = true) ou le libère : il se déplie aussitôt s'il est épinglé. */
    fun pin(pinned: Boolean) {
        this.pinned = pinned
        if (pinned) expand()
    }

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val height = heightPx
            if (pinned || height <= 0f || available.y == 0f) return Offset.Zero
            val previous = offsetPx
            val next = nextOffset(previous, available.y, height)
            offsetPx = next
            // Ce que l'en-tête a absorbé n'est plus transmis à la liste : elle ne bouge qu'une fois l'en-tête replié.
            return Offset(0f, next - previous)
        }
    }
}

@Composable
fun rememberCollapsingHeaderState(): CollapsingHeaderState = remember { CollapsingHeaderState() }

/**
 * Contenu de l'en-tête. Sa hauteur visible suit [CollapsingHeaderState.offsetPx] : la liste placée dessous remonte
 * donc exactement avec lui, et ce qui dépasse en haut est rogné.
 */
@Composable
fun CollapsingHeader(
    state: CollapsingHeaderState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier
            .clipToBounds()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                val height = placeable.height.toFloat()
                if (state.heightPx != height) state.heightPx = height
                // Si l'en-tête a rétréci (autre contenu), le décalage ne doit pas dépasser sa nouvelle hauteur.
                val offset = state.offsetPx.coerceIn(-height, 0f)
                if (offset != state.offsetPx) state.offsetPx = offset
                val visible = (placeable.height + offset).roundToInt().coerceAtLeast(0)
                layout(placeable.width, visible) { placeable.placeRelative(0, offset.roundToInt()) }
            }
    ) {
        content()
    }
}
