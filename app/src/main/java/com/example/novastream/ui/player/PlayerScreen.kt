package com.example.novastream.ui.player

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.novastream.R
import com.example.novastream.data.LocalVideoDao
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.util.PIP_DEFAULT_ASPECT
import com.example.novastream.util.isHttpsUrl
import com.example.novastream.util.pipAspectFor
import com.example.novastream.util.startPositionFor
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SAVE_INTERVAL_MS = 5_000L

/** Mémorise si le lecteur a déjà été prêt, sans provoquer de recomposition. */
private class PlaybackTracker {
    var ready = false
}

/** Vrai si le lecteur joue ou va jouer : lecture demandée, ni terminée ni arrêtée. */
private fun Player.wantsToPlay(): Boolean =
    playWhenReady && (playbackState == Player.STATE_READY || playbackState == Player.STATE_BUFFERING)

/**
 * Lecteur pour les vidéos du téléphone, les fichiers téléchargés et les liens directs https.
 * Il se met en pause dès que l'app passe en arrière-plan (pas de lecture en tâche de fond), sauf pour une vidéo
 * hors ligne (téléphone ou téléchargée) : en quittant l'app pendant la lecture, elle continue dans une petite fenêtre
 * flottante, horizontale ou verticale selon le format de la vidéo, et s'arrête si on ferme cette fenêtre.
 * Pour les vidéos du téléphone, la position est enregistrée toutes les 5 secondes et en quittant l'écran.
 */
@Composable
fun PlayerScreen(
    source: PlayerSource?,
    localDao: LocalVideoDao,
    appScope: CoroutineScope,
    onBack: () -> Unit,
    onRemoveLocal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (source) {
        null -> PlayerFailure(
            title = stringResource(R.string.player_title),
            message = R.string.player_session_lost,
            onBack = onBack,
            modifier = modifier
        )
        // key(source) : chaque nouvelle source repart avec un lecteur neuf.
        is PlayerSource.Local -> key(source) {
            ActivePlayer(source, localDao, appScope, onBack, onRemoveLocal, modifier)
        }
        is PlayerSource.Downloaded -> key(source) {
            ActivePlayer(source, localDao, appScope, onBack, onRemoveLocal, modifier)
        }
        is PlayerSource.Remote -> if (isHttpsUrl(source.url)) {
            key(source) { ActivePlayer(source, localDao, appScope, onBack, onRemoveLocal, modifier) }
        } else {
            PlayerFailure(
                title = stringResource(R.string.player_title),
                message = R.string.link_invalid_https,
                onBack = onBack,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun ActivePlayer(
    source: PlayerSource,
    localDao: LocalVideoDao,
    appScope: CoroutineScope,
    onBack: () -> Unit,
    onRemoveLocal: (String) -> Unit,
    modifier: Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val pip = LocalPictureInPicture.current
    val inPictureInPicture = rememberIsInPictureInPictureMode()

    val localUri = (source as? PlayerSource.Local)?.uri
    val title = when (source) {
        is PlayerSource.Local -> source.title
        is PlayerSource.Downloaded -> source.title
        is PlayerSource.Remote -> Uri.parse(source.url).host ?: source.url
    }

    val player = remember { ExoPlayer.Builder(context).build() }
    val playerView = remember(player) {
        PlayerView(context).apply {
            this.player = player
            useController = true
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
    }
    val tracker = remember { PlaybackTracker() }
    var failed by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    // Petite fenêtre flottante : lecture demandée, proportions de la vidéo et zone qu'elle occupe à l'écran.
    var wantsToPlay by remember { mutableStateOf(false) }
    var aspect by remember { mutableStateOf(PIP_DEFAULT_ASPECT) }
    var videoArea by remember { mutableStateOf<IntRect?>(null) }

    // Enregistre la position des vidéos du téléphone. Jamais avant que l'image soit prête :
    // un lecteur qui n'a rien chargé écraserait la vraie position par 0.
    val savePosition: () -> Unit = remember(player, localUri) {
        {
            if (localUri != null && tracker.ready) {
                val position = player.currentPosition.coerceAtLeast(0L)
                val playedAt = System.currentTimeMillis()
                // Lancé dans le scope de l'application : l'écriture se termine même si l'écran se ferme.
                appScope.launch { localDao.updatePlayback(localUri, position, playedAt) }
            }
        }
    }

    // Chargement : une vidéo du téléphone reprend là où elle s'était arrêtée.
    LaunchedEffect(player, source) {
        val (mediaUri, startMs) = when (source) {
            is PlayerSource.Local -> {
                val entry = localDao.find(source.uri)
                Uri.parse(source.uri) to (entry?.let { startPositionFor(it.lastPositionMs, it.durationMs) } ?: 0L)
            }
            is PlayerSource.Downloaded -> Uri.parse(source.uri) to 0L
            is PlayerSource.Remote -> Uri.parse(source.url) to 0L
        }
        player.setMediaItem(MediaItem.fromUri(mediaUri), startMs)
        player.prepare()
        player.playWhenReady = true
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && !tracker.ready) {
                    tracker.ready = true
                    val durationMs = player.duration
                    if (localUri != null && durationMs > 0L) {
                        appScope.launch { localDao.updateDuration(localUri, durationMs) }
                    }
                }
                wantsToPlay = player.wantsToPlay()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                wantsToPlay = player.wantsToPlay()
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                aspect = pipAspectFor(videoSize.width, videoSize.height, videoSize.pixelWidthHeightRatio)
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                failed = true
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    // Pause + sauvegarde dès que l'app quitte l'écran ; libération du lecteur en fermant l'écran.
    // Seule exception : une vidéo hors ligne en lecture, que le téléphone met en petite fenêtre flottante ; elle
    // continue alors de jouer, et s'arrête (ON_STOP) quand on ferme la petite fenêtre ou que l'app n'est plus visible.
    DisposableEffect(lifecycleOwner, player, pip) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    savePosition()
                    if (pip?.willEnterOnLeave != true) player.pause()
                }
                Lifecycle.Event.ON_STOP -> {
                    player.pause()
                    savePosition()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            savePosition()
            playerView.player = null
            player.release()
        }
    }

    // Petite fenêtre : dit à Android quand elle est possible (vidéo hors ligne qui se lit), avec les proportions de la
    // vidéo, et la retire dès qu'on quitte le lecteur pour que l'accueil du téléphone ne l'ouvre jamais à tort.
    val pipAllowed = source.allowsPictureInPicture && !failed
    LaunchedEffect(pip, pipAllowed, wantsToPlay, aspect, videoArea) {
        pip?.update(if (pipAllowed) PipRequest(aspect, wantsToPlay, videoArea) else null)
    }
    DisposableEffect(pip) {
        onDispose { pip?.update(null) }
    }

    // Bouton lecture / pause affiché par Android dans la petite fenêtre.
    DisposableEffect(context, player, pip) {
        if (pip?.supported != true || !source.allowsPictureInPicture) return@DisposableEffect onDispose { }
        val action = pipPlayPauseAction(context)
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                if (intent.action != action) return
                if (player.wantsToPlay()) {
                    player.pause()
                } else {
                    if (player.playbackState == Player.STATE_ENDED) player.seekToDefaultPosition()
                    player.play()
                }
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose { context.unregisterReceiver(receiver) }
    }

    // Dans la petite fenêtre, seule la vidéo reste : ni en-tête ni commandes (Android affiche les siennes).
    SideEffect { playerView.useController = !inPictureInPicture }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            delay(SAVE_INTERVAL_MS)
            savePosition()
        }
    }

    if (failed) {
        PlayerFailure(
            title = title,
            message = if (localUri != null || source is PlayerSource.Downloaded) {
                R.string.player_error_local
            } else {
                R.string.player_error_remote
            },
            onBack = onBack,
            modifier = modifier,
            onRemove = localUri?.let { uri ->
                {
                    onRemoveLocal(uri)
                    onBack()
                }
            }
        )
    } else {
        Column(modifier.fillMaxSize()) {
            if (!landscape && !inPictureInPicture) ScreenHeader(title = title, onBack = onBack)
            val frame = if (landscape || inPictureInPicture) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)
            AndroidView(
                factory = { playerView },
                modifier = Modifier
                    .fillMaxWidth()
                    .then(frame)
                    .background(Color.Black)
                    .onGloballyPositioned { coordinates ->
                        // Zone de la vidéo avant réduction : Android s'en sert pour animer l'entrée en petite fenêtre.
                        if (!inPictureInPicture) {
                            val bounds = coordinates.boundsInWindow()
                            val area = IntRect(
                                bounds.left.roundToInt(),
                                bounds.top.roundToInt(),
                                bounds.right.roundToInt(),
                                bounds.bottom.roundToInt()
                            )
                            if (area != videoArea) videoArea = area
                        }
                    }
            )
        }
    }
}

@Composable
private fun PlayerFailure(
    title: String,
    @StringRes message: Int,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRemove: (() -> Unit)? = null
) {
    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = title, onBack = onBack)
        EmptyState(
            icon = Icons.Outlined.ErrorOutline,
            title = stringResource(message)
        ) {
            if (onRemove != null) {
                Button(onClick = onRemove) { Text(stringResource(R.string.player_remove_from_library)) }
            }
            OutlinedButton(onClick = onBack) { Text(stringResource(R.string.action_back)) }
        }
    }
}
