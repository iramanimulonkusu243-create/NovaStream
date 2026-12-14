package com.example.novastream.ui.common

import android.content.pm.ActivityInfo
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.novastream.util.findActivity

/**
 * Plein écran partagé par le lecteur YouTube et le navigateur : le lecteur (ou la page) remet la vue plein écran
 * à [enter], et [FullscreenOverlay] l'affiche par-dessus toute l'application, en paysage et sans barres système.
 */
class FullscreenController {
    var view by mutableStateOf<View?>(null)
        private set
    private var onExit: (() -> Unit)? = null

    /** Conteneur dans lequel [FullscreenOverlay] a placé la vue (renseigné par l'overlay). */
    internal var host: ViewGroup? = null

    val active: Boolean get() = view != null

    fun enter(fullscreenView: View, onExit: () -> Unit) {
        this.onExit = onExit
        view = fullscreenView
    }

    /**
     * Le lecteur ou la page a quitté le plein écran. La vue est détachée tout de suite, pas au prochain affichage :
     * le lecteur la remet dans sa propre mise en page juste après, et Android refuse une vue qui a déjà un parent.
     */
    fun clear() {
        val current = view
        val parent = current?.parent
        if (current != null && parent != null && parent === host) (parent as ViewGroup).removeView(current)
        view = null
        onExit = null
    }

    /** Bouton retour : on détache la vue, puis on demande au lecteur (ou à la page) de quitter le plein écran. */
    fun exit() {
        val callback = onExit
        clear()
        callback?.invoke()
    }
}

/** Couche plein écran, à placer au-dessus du reste de l'interface. N'affiche rien tant qu'aucun plein écran n'est demandé. */
@Composable
fun FullscreenOverlay(controller: FullscreenController) {
    val content = controller.view ?: return
    val activity = LocalContext.current.findActivity()

    DisposableEffect(activity) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }
    BackHandler { controller.exit() }

    AndroidView(
        factory = { context ->
            FrameLayout(context).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                controller.host = this
                addView(
                    content,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                )
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { container ->
            container.removeAllViews()
            if (controller.host === container) controller.host = null
        }
    )
}

/** Masque la barre d'état et la barre de navigation tant que [enabled] est vrai (un balayage depuis le bord les rappelle). */
@Composable
fun ImmersiveEffect(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        val window = view.context.findActivity()?.window
        if (enabled && window != null) {
            val controller = WindowInsetsControllerCompat(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
            onDispose { controller.show(WindowInsetsCompat.Type.systemBars()) }
        } else {
            onDispose { }
        }
    }
}
