package com.example.novastream.ui.shorts

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.ui.browser.BrowserErrorOverlay
import com.example.novastream.ui.browser.BrowserState
import com.example.novastream.ui.browser.NovaWebView
import com.example.novastream.ui.browser.UNMUTE_MEDIA_SCRIPT
import com.example.novastream.ui.browser.loadChecked
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.util.ExternalLinks
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Onglet Shorts : la page des Shorts de YouTube, affichée dans le navigateur intégré de NovaStream. C'est le site
 * de YouTube lui-même, tel qu'il s'affiche dans n'importe quel navigateur (avec ses propres règles et publicités) :
 * NovaStream n'en modifie pas le contenu. Seul le mode « muet » du lecteur est retiré (voir [UNMUTE_MEDIA_SCRIPT]) :
 * YouTube lance sinon ses Shorts sans le son, jusqu'à un appui sur le haut-parleur.
 *
 * Actualiser : sur le premier Short du fil, tirer l'écran vers le bas (en partant du haut de l'écran) recharge le fil.
 * Sur les autres Shorts ce même geste ramène au Short précédent, comme sur YouTube, et n'actualise rien
 * (voir [ShortsFeedPosition]).
 */
@Composable
fun ShortsScreen(
    fullscreen: FullscreenController,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state = remember { BrowserState() }
    val position = remember { ShortsFeedPosition() }
    var pull by remember { mutableFloatStateOf(0f) }
    var refreshing by remember { mutableStateOf(false) }

    val thresholdPx = with(LocalDensity.current) { PULL_THRESHOLD.toPx() }
    val slopPx = LocalViewConfiguration.current.touchSlop

    // Retour : page précédente de YouTube tant qu'il y en a une ; sinon, retour normal de l'application.
    BackHandler(enabled = state.canGoBack) { state.webView?.goBack() }

    // YouTube change l'adresse à chaque Short : on retient celle du premier.
    LaunchedEffect(state.url) { position.onUrl(state.url) }
    // L'animation d'actualisation dure un instant ; la page se charge en dessous (barre de progression).
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(REFRESH_ANIMATION_MS)
            refreshing = false
        }
    }

    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.shorts_title))
        Box(Modifier.fillMaxWidth().height(3.dp)) {
            if (state.loading) {
                LinearProgressIndicator(
                    progress = { (state.progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .pullDownToRefresh(
                    // Armé seulement sur le premier Short du fil (voir ShortsFeedPosition).
                    canStart = { !refreshing && position.atFirst(state.url) },
                    onTouchDown = { position.onTouch() },
                    onPull = { pull = it },
                    onRelease = { reached ->
                        if (reached) {
                            refreshing = true
                            position.reset()
                            state.error = null
                            state.webView?.loadChecked(ExternalLinks.YOUTUBE_SHORTS)
                        }
                    },
                    thresholdPx = thresholdPx,
                    slopPx = slopPx
                )
        ) {
            NovaWebView(
                startUrl = ExternalLinks.YOUTUBE_SHORTS,
                state = state,
                modifier = Modifier.fillMaxSize(),
                fullscreen = fullscreen,
                // Les Shorts se lancent tout seuls, avec leur son (sinon YouTube les joue muets).
                allowAutoplay = true,
                unmuteMedia = true,
                onExternalLink = onOpenExternal,
                onDownloadBlocked = {
                    Toast.makeText(context, R.string.browser_download_unsupported, Toast.LENGTH_SHORT).show()
                }
            )
            PullIndicator(
                pull = { pull },
                thresholdPx = thresholdPx,
                refreshing = refreshing,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            val error = state.error
            if (error != null) {
                BrowserErrorOverlay(
                    error = error,
                    onRetry = {
                        state.error = null
                        state.webView?.reload()
                    }
                )
            }
        }
    }
}

/** Distance à tirer vers le bas pour actualiser. */
private val PULL_THRESHOLD = 100.dp

/** Le geste ne démarre que dans le haut de l'écran (30 %) : la feuille des commentaires, plus bas, n'est pas touchée. */
private const val PULL_START_ZONE = 0.30f

private val INDICATOR_SIZE = 40.dp

private const val REFRESH_ANIMATION_MS = 1_200L

/**
 * Observe le doigt SANS rien lui prendre : la page YouTube reçoit tous les gestes comme avant. Quand le geste est armé
 * ([canStart] vrai au moment où le doigt se pose, dans le haut de la zone), [onPull] suit la distance tirée vers le bas
 * et [onRelease] dit, au relâchement, si elle a atteint [thresholdPx]. Un mouvement vers le haut désarme le geste.
 */
private fun Modifier.pullDownToRefresh(
    canStart: () -> Boolean,
    onTouchDown: () -> Unit,
    onPull: (Float) -> Unit,
    onRelease: (reachedThreshold: Boolean) -> Unit,
    thresholdPx: Float,
    slopPx: Float
): Modifier = pointerInput(thresholdPx, slopPx) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var armed = canStart() && down.position.y <= size.height * PULL_START_ZONE
        onTouchDown()
        var pulled = 0f
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            if (armed) {
                val dy = change.position.y - down.position.y
                val dx = change.position.x - down.position.x
                when {
                    dy < -slopPx -> {
                        armed = false
                        pulled = 0f
                        onPull(0f)
                    }
                    dy > 0f && dy > abs(dx) -> {
                        pulled = dy
                        onPull(dy)
                    }
                }
            }
        }
        onRelease(armed && pulled >= thresholdPx)
        onPull(0f)
    }
}

/** Petit cercle qui descend du haut pendant qu'on tire, puis tourne pendant l'actualisation. */
@Composable
private fun PullIndicator(
    pull: () -> Float,
    thresholdPx: Float,
    refreshing: Boolean,
    modifier: Modifier = Modifier
) {
    val distance = pull()
    if (distance <= 0f && !refreshing) return
    val fraction = (distance / thresholdPx).coerceIn(0f, 1f)
    val sizePx = with(LocalDensity.current) { INDICATOR_SIZE.roundToPx() }
    val shown = if (refreshing) thresholdPx * 0.55f else (distance * 0.55f).coerceAtMost(thresholdPx * 0.8f)
    Surface(
        modifier = modifier
            .offset { IntOffset(0, shown.roundToInt() - sizePx) }
            .size(INDICATOR_SIZE),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 4.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (refreshing) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
            } else {
                CircularProgressIndicator(progress = { fraction }, modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
            }
        }
    }
}
