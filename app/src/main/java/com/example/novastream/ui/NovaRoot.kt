package com.example.novastream.ui

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.novastream.AppContainer
import com.example.novastream.BuildConfig
import com.example.novastream.R
import com.example.novastream.ui.browser.BrowserScreen
import com.example.novastream.ui.browser.BrowserViewModel
import com.example.novastream.ui.common.FullscreenController
import com.example.novastream.ui.common.FullscreenOverlay
import com.example.novastream.ui.common.ImmersiveEffect
import com.example.novastream.ui.home.FeedViewModel
import com.example.novastream.ui.home.HomeScreen
import com.example.novastream.ui.library.LibraryScreen
import com.example.novastream.ui.library.LibraryViewModel
import com.example.novastream.ui.player.PlayerScreen
import com.example.novastream.ui.player.PlayerSource
import com.example.novastream.ui.player.PlayerViewModel
import com.example.novastream.ui.privacy.ConsentScreen
import com.example.novastream.ui.privacy.PrivacyPolicyScreen
import com.example.novastream.ui.profile.GameScreen
import com.example.novastream.ui.profile.ProfileScreen
import com.example.novastream.ui.settings.SettingsScreen
import com.example.novastream.ui.shorts.ShortsScreen
import com.example.novastream.ui.sites.SitesScreen
import com.example.novastream.ui.watch.WatchScreen
import com.example.novastream.ui.watch.WatchViewModel
import com.example.novastream.util.ExternalLinks
import com.example.novastream.youtube.YouTubeVideo
import com.example.novastream.youtube.suggestionsFor

private object Routes {
    const val HOME = "home"
    const val SHORTS = "shorts"
    const val LIBRARY = "library"
    const val PROFILE = "profile"
    const val PLAYER = "player"
    const val SITES = "sites"
    const val GAME = "game"
    const val PRIVACY = "privacy"
    const val BROWSER = "browser"
    const val WATCH = "watch"
    const val SETTINGS = "settings"
}

/** Les quatre onglets de la barre du bas. Les autres écrans s'ouvrent par-dessus, sans barre. */
private enum class Tab(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    HOME(Routes.HOME, R.string.tab_home, Icons.Outlined.Home, Icons.Filled.Home),
    SHORTS(Routes.SHORTS, R.string.tab_shorts, Icons.Outlined.SmartDisplay, Icons.Filled.SmartDisplay),
    LIBRARY(Routes.LIBRARY, R.string.tab_library, Icons.Outlined.Folder, Icons.Filled.Folder),
    PROFILE(Routes.PROFILE, R.string.tab_profile, Icons.Outlined.Person, Icons.Filled.Person)
}

private fun toastCannotOpen(context: Context) {
    Toast.makeText(context, R.string.error_cannot_open, Toast.LENGTH_LONG).show()
}

/**
 * Racine de l'interface : écran d'acceptation de la politique de confidentialité au premier lancement
 * (obligatoire pour utiliser les services d'API YouTube), puis la navigation de l'app.
 */
@Composable
fun NovaRoot(container: AppContainer, onQuit: () -> Unit) {
    val context = LocalContext.current
    var accepted by remember { mutableStateOf(container.preferences.hasAcceptedCurrentPolicy()) }
    // Lien ouvert depuis l'écran d'acceptation (conditions de YouTube, règles de Google) : affiché dans le navigateur intégré.
    var consentLink by remember { mutableStateOf<String?>(null) }

    if (!accepted) {
        val link = consentLink
        if (link == null) {
            ConsentScreen(
                onAccept = {
                    container.preferences.acceptCurrentPolicy()
                    accepted = true
                },
                onDecline = onQuit,
                onOpenLink = { url -> consentLink = url }
            )
        } else {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                BrowserScreen(
                    startUrl = link,
                    onClose = { consentLink = null },
                    onOpenExternal = { url -> if (!ExternalLinks.openPhoneLink(context, url)) toastCannotOpen(context) },
                    modifier = Modifier.safeDrawingPadding()
                )
            }
        }
    } else {
        NovaNav(container)
    }
}

@Composable
private fun NovaNav(container: AppContainer) {
    val context = LocalContext.current

    // Les ViewModel appartiennent à l'activité : ils survivent aux changements d'onglet et aux rotations.
    val factory = remember(container) { NovaViewModelFactory(container) }
    val feedViewModel: FeedViewModel = viewModel(factory = factory)
    val libraryViewModel: LibraryViewModel = viewModel(factory = factory)
    val playerViewModel: PlayerViewModel = viewModel(factory = factory)
    val browserViewModel: BrowserViewModel = viewModel(factory = factory)
    val watchViewModel: WatchViewModel = viewModel(factory = factory)

    val saved by libraryViewModel.saved.collectAsStateWithLifecycle()
    val savedIds by libraryViewModel.savedIds.collectAsStateWithLifecycle()
    val local by libraryViewModel.local.collectAsStateWithLifecycle()
    val themeMode by container.preferences.themeMode.collectAsStateWithLifecycle()

    // Plein écran demandé par le lecteur YouTube ou par une page Web (vidéo en plein écran).
    val fullscreen = remember { FullscreenController() }
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    val showBottomBar = Tab.entries.any { tab -> destination?.hierarchy?.any { it.route == tab.route } == true }

    // Barres système masquées en plein écran, et sur l'écran de lecture quand le téléphone est tenu en paysage.
    ImmersiveEffect(fullscreen.active || (destination?.route == Routes.WATCH && landscape))

    val openTab: (Tab) -> Unit = { tab ->
        navController.navigate(tab.route) {
            // Un seul exemplaire de chaque onglet, avec son état (défilement, recherche) conservé.
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    // Toute adresse Web s'ouvre dans le navigateur intégré, jamais dans une autre application.
    val openBrowser: (String) -> Unit = { url ->
        browserViewModel.open(url)
        navController.navigate(Routes.BROWSER) { launchSingleTop = true }
    }
    val openSite: (String, String) -> Unit = { title, url ->
        container.recentSites.add(title, url)
        openBrowser(url)
    }
    // Toute vidéo YouTube se lit dans le lecteur intégré, avec « À suivre » tiré de la liste d'où elle vient.
    val openVideo: (YouTubeVideo, List<YouTubeVideo>) -> Unit = { video, pool ->
        watchViewModel.open(video, pool)
        navController.navigate(Routes.WATCH) { launchSingleTop = true }
    }
    val openPhoneLink: (String) -> Unit = { url ->
        if (!ExternalLinks.openPhoneLink(context, url)) toastCannotOpen(context)
    }
    val openOnYouTube: (String) -> Unit = { videoId ->
        if (!ExternalLinks.openYouTubeVideo(context, videoId)) toastCannotOpen(context)
    }
    val shareVideo: (YouTubeVideo) -> Unit = { video ->
        val title = video.title.ifBlank { context.getString(R.string.video_untitled) }
        ExternalLinks.shareText(
            context,
            "$title\n${ExternalLinks.youTubeWatchUrl(video.id)}",
            context.getString(R.string.watch_share)
        )
    }
    val shareApp: () -> Unit = {
        ExternalLinks.shareText(
            context,
            context.getString(R.string.share_text, BuildConfig.APPLICATION_ID),
            context.getString(R.string.profile_share)
        )
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        Tab.entries.forEach { tab ->
                            val selected = destination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { openTab(tab) },
                                icon = {
                                    Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null)
                                },
                                label = { Text(stringResource(tab.label)) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        viewModel = feedViewModel,
                        savedIds = savedIds,
                        onToggleSaved = libraryViewModel::toggleSaved,
                        onOpenVideo = openVideo,
                        onOpenSite = openSite,
                        onOpenSites = { navController.navigate(Routes.SITES) { launchSingleTop = true } },
                        onOpenShorts = { openTab(Tab.SHORTS) }
                    )
                }
                composable(Routes.SHORTS) {
                    ShortsScreen(fullscreen = fullscreen, onOpenExternal = openPhoneLink)
                }
                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        viewModel = libraryViewModel,
                        onOpenVideo = openVideo,
                        onPlayLocal = { video ->
                            playerViewModel.open(PlayerSource.Local(video.uri, video.title))
                            navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                        },
                        onPlayDirectLink = { url ->
                            playerViewModel.open(PlayerSource.Remote(url))
                            navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                        }
                    )
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(
                        savedCount = saved.size,
                        localCount = local.size,
                        onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                        onOpenGame = { navController.navigate(Routes.GAME) { launchSingleTop = true } },
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACY) { launchSingleTop = true } },
                        onShare = shareApp,
                        onOpenLink = openBrowser,
                        onClearCaches = container::clearCaches
                    )
                }
                composable(Routes.PLAYER) {
                    PlayerScreen(
                        source = playerViewModel.source,
                        localDao = container.database.localVideoDao(),
                        appScope = container.applicationScope,
                        onBack = { navController.popBackStack() },
                        onRemoveLocal = libraryViewModel::deleteLocal
                    )
                }
                composable(Routes.SITES) {
                    SitesScreen(
                        recentSites = container.recentSites,
                        onBack = { navController.popBackStack() },
                        onOpenSite = openSite
                    )
                }
                composable(Routes.GAME) {
                    GameScreen(onBack = { navController.popBackStack() })
                }
                composable(Routes.PRIVACY) {
                    PrivacyPolicyScreen(
                        onBack = { navController.popBackStack() },
                        onOpenLink = openBrowser
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        themeMode = themeMode,
                        onThemeModeChange = container.preferences::setThemeMode,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.BROWSER) {
                    BrowserScreen(
                        startUrl = browserViewModel.startUrl,
                        onClose = { navController.popBackStack() },
                        onOpenExternal = openPhoneLink,
                        fullscreen = fullscreen
                    )
                }
                composable(Routes.WATCH) {
                    val video = watchViewModel.video
                    if (video == null) {
                        // Rien à lire (l'app a été relancée par le système) : retour à l'écran précédent.
                        LaunchedEffect(Unit) { navController.popBackStack() }
                    } else {
                        val pool = watchViewModel.pool
                        val suggestions = remember(video.id, pool) { suggestionsFor(video, pool) }
                        WatchScreen(
                            video = video,
                            suggestions = suggestions,
                            savedIds = savedIds,
                            fullscreen = fullscreen,
                            onToggleSaved = libraryViewModel::toggleSaved,
                            onOpenSuggestion = watchViewModel::openSuggestion,
                            onOpenOnYouTube = openOnYouTube,
                            onShare = shareVideo,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
        // Au-dessus de tout : vidéo YouTube ou page Web en plein écran.
        FullscreenOverlay(fullscreen)
    }
}
