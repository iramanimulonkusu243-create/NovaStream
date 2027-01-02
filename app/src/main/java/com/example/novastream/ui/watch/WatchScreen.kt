package com.example.novastream.ui.watch

import android.content.res.Configuration
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.novastream.R
import com.example.novastream.ui.common.ChannelAvatar
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.ScrollToTopButton
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.ui.common.VideoCard
import com.example.novastream.ui.common.videoSubtitle
import com.example.novastream.util.formatCount
import com.example.novastream.util.isOnline
import com.example.novastream.youtube.YouTubeVideo
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.FullscreenListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Au bout de ce délai sans lecteur prêt (hors ligne, YouTube injoignable), on propose de réessayer. */
private const val PLAYER_TIMEOUT_MS = 20_000L

/**
 * Lecture d'une vidéo YouTube dans NovaStream, avec le lecteur intégré OFFICIEL de YouTube (IFrame) : il affiche
 * ses propres commandes (qualité, sous-titres, vitesse, plein écran) et ses éventuelles publicités. NovaStream
 * ne dessine rien par-dessus, ne télécharge pas la vidéo et ne la lit pas en arrière-plan (règles de l'API YouTube).
 *
 * En paysage, le lecteur occupe tout l'écran ; en portrait, il est suivi des informations de la vidéo, des commentaires
 * et de « À suivre » (vidéos liées à celle-ci), avec un bouton « revenir en haut » quand on a fait défiler la liste.
 *
 * Les liens touchés DANS le lecteur (« Autres vidéos », chaîne, publicité) restent dans l'application : une autre vidéo
 * se lit ici ([onOpenVideoById]), une page Web s'ouvre dans le navigateur intégré ([onOpenPage]).
 */
@Composable
fun WatchScreen(
    video: YouTubeVideo,
    suggestions: List<YouTubeVideo>,
    comments: CommentsController,
    savedIds: Set<String>,
    fullscreen: FullscreenController,
    onToggleSaved: (YouTubeVideo) -> Unit,
    onOpenSuggestion: (YouTubeVideo) -> Unit,
    onOpenVideoById: (String) -> Unit,
    onAutoNext: () -> Unit,
    onOpenPage: (String) -> Unit,
    onOpenOnYouTube: (String) -> Unit,
    onShare: (YouTubeVideo) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    // Le bouton « revenir en haut » apparaît dès qu'on a dépassé les informations et les actions de la vidéo.
    val showScrollTop by remember { derivedStateOf { listState.firstVisibleItemIndex >= 2 } }
    var showComments by rememberSaveable { mutableStateOf(false) }

    // Les rappels du lecteur sont créés une seule fois : ils lisent toujours la vidéo et les actions les plus récentes.
    val latestVideoId by rememberUpdatedState(video.id)
    val latestOpenVideoById by rememberUpdatedState(onOpenVideoById)
    val latestAutoNext by rememberUpdatedState(onAutoNext)
    val latestOpenPage by rememberUpdatedState(onOpenPage)

    var attempt by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    // Vrai quand le téléphone n'a aucune connexion : une vidéo YouTube ne peut pas se lire hors ligne.
    var offline by remember { mutableStateOf(false) }
    var player by remember { mutableStateOf<YouTubePlayer?>(null) }

    // Le lecteur reste en place quand on choisit une autre vidéo : on lui demande seulement de la charger.
    LaunchedEffect(player, video.id) {
        failed = false
        player?.loadVideo(video.id, 0f)
        listState.scrollToItem(0)
    }

    // Une autre vidéo s'ouvre (« Autres vidéos », suggestion) : la fenêtre des commentaires de la précédente se ferme.
    LaunchedEffect(video.id) { showComments = false }

    LaunchedEffect(attempt) {
        offline = !isOnline(context)
        if (offline) {
            // Pas la peine d'attendre 20 secondes : on le dit tout de suite.
            failed = true
        } else {
            delay(PLAYER_TIMEOUT_MS)
            if (!ready) failed = true
        }
    }

    // Si l'écran se ferme pendant le plein écran, la couche plein écran ne doit pas rester affichée.
    DisposableEffect(fullscreen) {
        onDispose { if (fullscreen.active) fullscreen.clear() }
    }

    // La structure reste identique en portrait et en paysage (seuls les modificateurs changent) :
    // le lecteur n'est donc pas recréé quand on tourne le téléphone, et la vidéo continue.
    Column(
        modifier.fillMaxSize().background(if (landscape) Color.Black else MaterialTheme.colorScheme.background)
    ) {
        if (!landscape) ScreenHeader(title = stringResource(R.string.watch_title), onBack = onBack)

        Box(
            modifier = if (landscape) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.aspectRatio(16f / 9f).background(Color.Black)) {
                if (failed) {
                    PlayerErrorPanel(
                        offline = offline,
                        onRetry = {
                            failed = false
                            ready = false
                            player = null
                            attempt++
                        },
                        onOpenOnYouTube = { onOpenOnYouTube(video.id) }
                    )
                } else {
                    key(attempt) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { context ->
                                YouTubePlayerView(context).apply {
                                    // Initialisation manuelle, avec les options du lecteur et l'écoute de ses événements.
                                    enableAutomaticInitialization = false
                                    enableBackgroundPlayback(false)
                                    addFullscreenListener(object : FullscreenListener {
                                        override fun onEnterFullscreen(fullscreenView: View, exitFullscreen: () -> Unit) {
                                            fullscreen.enter(fullscreenView, exitFullscreen)
                                        }

                                        override fun onExitFullscreen() {
                                            fullscreen.clear()
                                        }
                                    })
                                    val options = IFramePlayerOptions.Builder(context)
                                        .controls(1)
                                        .rel(0)
                                        .ivLoadPolicy(3)
                                        .ccLoadPolicy(0)
                                        .fullscreen(1)
                                        .build()
                                    // « Autres vidéos », chaîne, publicité : ces liens restent dans NovaStream (voir PlayerWebView.kt).
                                    val keepLinksInApp = {
                                        keepPlayerLinksInApp(
                                            root = this,
                                            currentVideoId = { latestVideoId },
                                            onOpenVideo = { id -> latestOpenVideoById(id) },
                                            onOpenPage = { url -> latestOpenPage(url) }
                                        )
                                    }
                                    keepLinksInApp()
                                    initialize(
                                        object : AbstractYouTubePlayerListener() {
                                            override fun onReady(youTubePlayer: YouTubePlayer) {
                                                ready = true
                                                player = youTubePlayer
                                                // Au cas où le WebView n'existait pas encore à la création de la vue.
                                                keepLinksInApp()
                                            }

                                            override fun onStateChange(
                                                youTubePlayer: YouTubePlayer,
                                                state: PlayerConstants.PlayerState
                                            ) {
                                                if (state == PlayerConstants.PlayerState.ENDED) latestAutoNext()
                                            }

                                            override fun onError(
                                                youTubePlayer: YouTubePlayer,
                                                error: PlayerConstants.PlayerError
                                            ) {
                                                failed = true
                                            }
                                        },
                                        options
                                    )
                                    // Le lecteur se met en pause quand l'app quitte l'écran.
                                    lifecycleOwner.lifecycle.addObserver(this)
                                }
                            },
                            onRelease = { view ->
                                lifecycleOwner.lifecycle.removeObserver(view)
                                view.release()
                            }
                        )
                    }
                    // Simple témoin de chargement : il disparaît dès que le lecteur est prêt.
                    if (!ready) {
                        CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
                    }
                }
            }
        }

        if (!landscape) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item(key = "info") { VideoInfo(video) }
                    item(key = "actions") {
                        val saved = video.id in savedIds
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            ActionButton(
                                icon = if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                label = stringResource(if (saved) R.string.watch_saved else R.string.watch_save),
                                onClick = { onToggleSaved(video) },
                                modifier = Modifier.weight(1f)
                            )
                            ActionButton(
                                icon = Icons.Outlined.Share,
                                label = stringResource(R.string.watch_share),
                                onClick = { onShare(video) },
                                modifier = Modifier.weight(1f)
                            )
                            ActionButton(
                                icon = Icons.Outlined.SmartDisplay,
                                label = stringResource(R.string.watch_on_youtube),
                                onClick = { onOpenOnYouTube(video.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item(key = "comments") {
                        CommentsCard(
                            commentCount = video.commentCount,
                            controller = comments,
                            onOpen = { showComments = true }
                        )
                    }
                    if (suggestions.isNotEmpty()) {
                        item(key = "next_title") {
                            SectionTitle(
                                stringResource(R.string.watch_up_next),
                                Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
                            )
                        }
                        items(suggestions, key = { it.id }) { suggestion ->
                            VideoCard(
                                video = suggestion,
                                saved = suggestion.id in savedIds,
                                onOpen = { onOpenSuggestion(suggestion) },
                                onToggleSaved = { onToggleSaved(suggestion) }
                            )
                        }
                    }
                    item(key = "attribution") {
                        Text(
                            stringResource(R.string.youtube_attribution),
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                ScrollToTopButton(
                    visible = showScrollTop,
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
                )
            }
            if (showComments) {
                CommentsSheet(
                    commentCount = video.commentCount,
                    controller = comments,
                    onDismiss = { showComments = false }
                )
            }
        }
    }
}

/** Photo de la chaîne, titre, « chaîne · vues · âge » et nombre de « J'aime » (affiché seulement quand la chaîne ne le masque pas). */
@Composable
private fun VideoInfo(video: YouTubeVideo) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        ChannelAvatar(photoUrl = video.channelThumbnailUrl, channelName = video.channelTitle, size = 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                video.title.ifBlank { stringResource(R.string.video_untitled) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                videoSubtitle(video),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            val likes = video.likeCount
            if (likes != null) {
                Spacer(Modifier.height(8.dp))
                LikesPill(likes)
            }
        }
    }
}

/** Nombre de « J'aime » : lecture seule, car aimer une vidéo demande un compte Google et NovaStream n'en gère pas. */
@Composable
private fun LikesPill(count: Long) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.ThumbUp,
            contentDescription = stringResource(R.string.watch_likes),
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        Text(
            formatCount(count),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Remplace le lecteur quand YouTube refuse la lecture (vidéo non autorisée dans les applications, hors ligne…). */
@Composable
private fun PlayerErrorPanel(
    offline: Boolean,
    onRetry: () -> Unit,
    onOpenOnYouTube: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxSize().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            stringResource(if (offline) R.string.watch_offline_title else R.string.watch_error_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (offline) R.string.watch_offline_message else R.string.watch_error_message),
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onRetry,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) { Text(stringResource(R.string.action_retry)) }
            // Sans connexion, regarder sur YouTube ne marcherait pas non plus.
            if (!offline) {
                Button(onClick = onOpenOnYouTube) { Text(stringResource(R.string.watch_open_in_youtube)) }
            }
        }
    }
}
