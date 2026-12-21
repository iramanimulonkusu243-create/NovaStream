package com.example.novastream.ui.player

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntRect
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import com.example.novastream.R
import com.example.novastream.util.PipAspect
import com.example.novastream.util.findActivity

/**
 * Petite fenêtre flottante (image dans l'image) : réservée au lecteur de NovaStream et aux vidéos hors ligne
 * (téléchargées ou du téléphone). Les vidéos YouTube, lues par le lecteur officiel, n'y passent jamais.
 */
internal val PlayerSource.allowsPictureInPicture: Boolean
    get() = this is PlayerSource.Local || this is PlayerSource.Downloaded

/** Ce que le lecteur demande à l'activité pour la petite fenêtre. */
data class PipRequest(
    val aspect: PipAspect,
    /** La vidéo est en lecture : quitter l'application l'envoie alors en petite fenêtre. */
    val playing: Boolean,
    /** Zone de la vidéo à l'écran (animation plus fluide à l'entrée dans la petite fenêtre), si elle est connue. */
    val sourceRect: IntRect?
)

/** Nom de l'action « lecture / pause » du bouton affiché dans la petite fenêtre (propre à l'application). */
internal fun pipPlayPauseAction(context: Context): String = context.packageName + ".PIP_PLAY_PAUSE"

/**
 * Fait le lien entre le lecteur et Android : tient à jour les paramètres de la petite fenêtre (proportions de la
 * vidéo, bouton lecture/pause) et y envoie la vidéo quand on quitte l'application pendant la lecture.
 *
 * Android 12 et plus : entrée automatique (`setAutoEnterEnabled`), avec une animation fluide.
 * Android 8 à 11 : entrée dans `onUserLeaveHint`, appelé quand on appuie sur le bouton d'accueil.
 * Android 7 et téléphones sans cette fonction : rien ne change, la vidéo se met en pause comme avant.
 */
class PictureInPictureController(private val activity: ComponentActivity) {
    private var request: PipRequest? = null

    /** Vrai si ce téléphone sait afficher une petite fenêtre flottante. */
    val supported: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)

    /** Vrai si, en quittant l'application maintenant, la vidéo partirait en petite fenêtre : elle ne doit alors pas être mise en pause. */
    val willEnterOnLeave: Boolean
        get() = supported && request?.playing == true

    /** Prend en compte l'état du lecteur ; `null` quand aucune vidéo hors ligne n'est affichée. */
    fun update(newRequest: PipRequest?) {
        request = newRequest
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !supported) return
        try {
            if (newRequest != null) {
                activity.setPictureInPictureParams(buildParams(newRequest))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Plus de vidéo : Android ne doit plus mettre l'application en petite fenêtre tout seul.
                activity.setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build())
            }
        } catch (_: RuntimeException) {
            // La petite fenêtre est un confort : une erreur ici ne doit jamais interrompre la lecture.
        }
    }

    /** À appeler depuis `Activity.onUserLeaveHint`. */
    fun onUserLeaveHint() {
        val sdk = Build.VERSION.SDK_INT
        // Android 12 et plus : l'entrée est automatique, appeler enterPictureInPictureMode gâcherait l'animation.
        if (sdk < Build.VERSION_CODES.O || sdk >= Build.VERSION_CODES.S || !supported) return
        val current = request ?: return
        if (!current.playing || activity.isInPictureInPictureMode) return
        try {
            activity.enterPictureInPictureMode(buildParams(current))
        } catch (_: RuntimeException) {
            // Refusé par le téléphone (réglage désactivé, par exemple) : la vidéo sera simplement mise en pause.
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildParams(current: PipRequest): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(current.aspect.width, current.aspect.height))
            .setActions(listOf(playPauseAction(current.playing)))
        current.sourceRect?.let { area ->
            if (area.width > 0 && area.height > 0) {
                builder.setSourceRectHint(Rect(area.left, area.top, area.right, area.bottom))
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Une vidéo ne se redimensionne pas « sans coupure » : Android fait alors un fondu plus propre.
            builder.setAutoEnterEnabled(current.playing).setSeamlessResizeEnabled(false)
        }
        return builder.build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun playPauseAction(playing: Boolean): RemoteAction {
        val label = activity.getString(if (playing) R.string.pip_pause else R.string.pip_play)
        val intent = Intent(pipPlayPauseAction(activity)).setPackage(activity.packageName)
        val pending = PendingIntent.getBroadcast(
            activity,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val icon = Icon.createWithResource(activity, if (playing) R.drawable.ic_pip_pause else R.drawable.ic_pip_play)
        return RemoteAction(icon, label, label, pending)
    }
}

/** Fourni par l'activité ; `null` hors de l'application (aperçus, tests). */
val LocalPictureInPicture = staticCompositionLocalOf<PictureInPictureController?> { null }

/** Vrai tant que l'application est affichée dans la petite fenêtre flottante. */
@Composable
fun rememberIsInPictureInPictureMode(): Boolean {
    val activity = LocalContext.current.findActivity() as? ComponentActivity
    var inPictureInPicture by remember(activity) { mutableStateOf(activity?.isInPictureInPictureMode == true) }
    DisposableEffect(activity) {
        if (activity == null) return@DisposableEffect onDispose { }
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            inPictureInPicture = info.isInPictureInPictureMode
        }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPictureInPicture
}
