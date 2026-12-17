package com.example.novastream.ui.player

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.novastream.R
import com.example.novastream.data.LocalVideoDao
import com.example.novastream.ui.common.EmptyState
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.util.isHttpsUrl
import com.example.novastream.util.startPositionFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val SAVE_INTERVAL_MS = 5_000L

/** Mémorise si le lecteur a déjà été prêt, sans provoquer de recomposition. */
private class PlaybackTracker {
    var ready = false
}

/**
 * Lecteur pour les vidéos du téléphone et les liens directs https.
 * Il se met en pause dès que l'app passe en arrière-plan (pas de lecture en tâche de fond) et,
 * pour les vidéos du téléphone, enregistre la position toutes les 5 secondes et en quittant l'écran.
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
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                player.pause()
                savePosition()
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
            if (!landscape) ScreenHeader(title = title, onBack = onBack)
            val frame = if (landscape) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)
            AndroidView(
                factory = { playerView },
                modifier = Modifier.fillMaxWidth().then(frame).background(Color.Black)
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
