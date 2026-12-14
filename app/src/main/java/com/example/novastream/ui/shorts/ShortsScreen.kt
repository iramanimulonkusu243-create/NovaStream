package com.example.novastream.ui.shorts

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.ui.browser.BrowserErrorOverlay
import com.example.novastream.ui.browser.BrowserState
import com.example.novastream.ui.browser.NovaWebView
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.util.ExternalLinks

/**
 * Onglet Shorts : la page des Shorts de YouTube, affichée dans le navigateur intégré de NovaStream. C'est le site
 * de YouTube lui-même, tel qu'il s'affiche dans n'importe quel navigateur (avec ses propres règles et publicités) :
 * NovaStream n'en modifie ni le contenu ni la lecture.
 */
@Composable
fun ShortsScreen(
    fullscreen: FullscreenController,
    onOpenExternal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state = remember { BrowserState() }

    // Retour : page précédente de YouTube tant qu'il y en a une ; sinon, retour normal de l'application.
    BackHandler(enabled = state.canGoBack) { state.webView?.goBack() }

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
        Box(Modifier.weight(1f).fillMaxWidth()) {
            NovaWebView(
                startUrl = ExternalLinks.YOUTUBE_SHORTS,
                state = state,
                modifier = Modifier.fillMaxSize(),
                fullscreen = fullscreen,
                onExternalLink = onOpenExternal,
                onDownloadBlocked = {
                    Toast.makeText(context, R.string.browser_download_unsupported, Toast.LENGTH_SHORT).show()
                }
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
