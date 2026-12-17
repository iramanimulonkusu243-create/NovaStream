package com.example.novastream.ui

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.novastream.sites.displayHost
import com.example.novastream.sites.popularSites
import com.example.novastream.ui.common.ImmersiveEffect
import com.example.novastream.ui.common.LocalDataSaver
import com.example.novastream.ui.common.LocalSiteIcons
import com.example.novastream.ui.downloads.DownloadsScreen
import com.example.novastream.ui.home.FeedViewModel
import com.example.novastream.ui.home.HomeScreen
import com.example.novastream.ui.home.quickLinkUrls
import com.example.novastream.ui.library.LibraryScreen
import com.example.novastream.ui.library.LibraryViewModel
import com.example.novastream.ui.player.PlayerScreen
import com.example.novastream.ui.player.PlayerSource
import com.example.novastream.ui.player.PlayerViewModel
import com.example.novastream.ui.playlist.PlaylistScreen
import com.example.novastream.ui.playlist.PlaylistViewModel
import com.example.novastream.ui.privacy.ConsentScreen
import com.example.novastream.ui.privacy.PrivacyPolicyScreen
import com.example.novastream.ui.profile.GameScreen
import com.example.novastream.ui.profile.ProfileScreen
import com.example.novastream.ui.search.SearchScreen
import com.example.novastream.ui.settings.SettingsScreen
import com.example.novastream.ui.shorts.ShortsScreen
import com.example.novastream.ui.sites.SitesScreen
import com.example.novastream.ui.watch.WatchScreen
import com.example.novastream.ui.watch.WatchViewModel
import com.example.novastream.ui.whatsapp.StatusScreen
import com.example.novastream.util.ExternalLinks
import com.example.novastream.util.resolveWebAddress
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
    const val SEARCH = "search"
    const val PLAYLIST = "playlist"
    const val DOWNLOADS = "downloads"
    const val WHATSAPP = "whatsapp"
}

/** Hauteur de la barre du bas (hors barre de navigation du système) : plus fine que la barre Material (80 dp). */
private val BottomBarHeight = 52.dp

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
        // Économie de données (miniatures et photos plus légères) et icônes de sites déjà téléchargées : lues par les composants.
        val dataSaver by container.preferences.dataSaver.collectAsStateWithLifecycle()
        CompositionLocalProvider(
            LocalDataSaver provides dataSaver,
            LocalSiteIcons provides container.siteIcons
        ) {
            NovaNav(container)
        }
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
    val playlistViewModel: PlaylistViewModel = viewModel(factory = factory)

    val saved by libraryViewModel.saved.collectAsStateWithLifecycle()
    val savedIds by libraryViewModel.savedIds.collectAsStateWithLifecycle()
    val local by libraryViewModel.local.collectAsStateWithLifecycle()
    val themeMode by container.preferences.themeMode.collectAsStateWithLifecycle()
    val dataSaver = LocalDataSaver.current
    val personalization by container.preferences.personalization.collectAsStateWithLifecycle()
    val searchHistory by container.searchHistory.entries.collectAsStateWithLifecycle()
    // Nombre de téléchargements en cours (pastille de l'icône Téléchargements) ; relevé seulement quand l'app est visible.
    val downloadCount = remember(container) { container.downloads.activeCountFlow() }

    // Les icônes des sites se téléchargent une fois, dès la première ouverture : elles s'affichent ensuite hors connexion.
    LaunchedEffect(container) {
        container.siteIcons.downloadMissing(quickLinkUrls + popularSites.map { it.url })
    }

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
        container.interests.recordWatch(video)
        watchViewModel.open(video, pool)
        navController.navigate(Routes.WATCH) { launchSingleTop = true }
    }
    val openSuggestion: (YouTubeVideo) -> Unit = { video ->
        container.interests.recordWatch(video)
        watchViewModel.openSuggestion(video)
    }
    // Enregistrer une vidéo révèle un centre d'intérêt (la retirer n'en efface aucun).
    val toggleSaved: (YouTubeVideo) -> Unit = { video ->
        if (video.id !in savedIds) container.interests.recordSave(video)
        libraryViewModel.toggleSaved(video)
    }
    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) { launchSingleTop = true }
    }
    // Un fichier du téléphone ou enregistré par NovaStream (téléchargement, statut WhatsApp) se lit dans le lecteur intégré.
    val playDownloaded: (String, String) -> Unit = { uri, title ->
        playerViewModel.open(PlayerSource.Downloaded(uri, title))
        navigateTo(Routes.PLAYER)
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
                    CompactBottomBar(
                        isSelected = { tab -> destination?.hierarchy?.any { it.route == tab.route } == true },
                        onSelect = openTab
                    )
                }
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding).imePadding()
            ) {
                composable(Routes.HOME) {
                    val downloadBadge by downloadCount.collectAsStateWithLifecycle(initialValue = 0)
                    HomeScreen(
                        viewModel = feedViewModel,
                        savedIds = savedIds,
                        downloadBadge = downloadBadge,
                        onToggleSaved = toggleSaved,
                        onOpenVideo = openVideo,
                        onOpenPlaylist = { playlist ->
                            playlistViewModel.open(playlist)
                            navigateTo(Routes.PLAYLIST)
                        },
                        onOpenSite = openSite,
                        onOpenSites = { navigateTo(Routes.SITES) },
                        onOpenShorts = { openTab(Tab.SHORTS) },
                        onOpenSearch = { navigateTo(Routes.SEARCH) },
                        onOpenDownloads = { navigateTo(Routes.DOWNLOADS) },
                        onOpenWhatsApp = { navigateTo(Routes.WHATSAPP) }
                    )
                }
                composable(Routes.SEARCH) {
                    // Seulement la barre de saisie et les recherches récentes : les résultats s'affichent sur l'accueil.
                    val feedState by feedViewModel.state.collectAsStateWithLifecycle()
                    SearchScreen(
                        history = searchHistory,
                        trending = feedState.trending,
                        initialQuery = feedState.query,
                        onSearch = { query ->
                            feedViewModel.submitQuery(query)
                            navController.popBackStack()
                        },
                        onOpenAddress = { value ->
                            val url = resolveWebAddress(value)
                            navController.popBackStack()
                            openSite(displayHost(url), url)
                        },
                        onRemoveHistory = container.searchHistory::remove,
                        onClearHistory = container.searchHistory::clear,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.PLAYLIST) {
                    PlaylistScreen(
                        viewModel = playlistViewModel,
                        savedIds = savedIds,
                        onToggleSaved = toggleSaved,
                        onOpenVideo = openVideo,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.DOWNLOADS) {
                    DownloadsScreen(
                        repository = container.downloads,
                        savedMedia = container.savedMedia,
                        onPlay = playDownloaded,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.WHATSAPP) {
                    StatusScreen(
                        savedMedia = container.savedMedia,
                        folderStore = container.statusFolders,
                        onPlay = playDownloaded,
                        onOpenDownloads = { navigateTo(Routes.DOWNLOADS) },
                        onBack = { navController.popBackStack() }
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
                        dataSaver = dataSaver,
                        onDataSaverChange = container.preferences::setDataSaver,
                        personalization = personalization,
                        onPersonalizationChange = container.preferences::setPersonalization,
                        onClearPersonalData = container::clearPersonalData,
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
                            onToggleSaved = toggleSaved,
                            onOpenSuggestion = openSuggestion,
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

/**
 * Barre du bas : quatre onglets, plus fine que la barre Material (52 dp contre 80 dp). Elle laisse en dessous la place
 * de la barre de navigation du système (boutons ou geste).
 */
@Composable
private fun CompactBottomBar(
    isSelected: (Tab) -> Boolean,
    onSelect: (Tab) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).height(BottomBarHeight),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tab.entries.forEach { tab ->
                val selected = isSelected(tab)
                val tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(selected = selected, onClick = { onSelect(tab) }, role = Role.Tab),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        if (selected) tab.selectedIcon else tab.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        stringResource(tab.label),
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
