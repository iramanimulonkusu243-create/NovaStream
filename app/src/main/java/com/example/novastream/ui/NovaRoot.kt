package com.example.novastream.ui

import android.content.Context
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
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
import com.example.novastream.ui.common.ShortsFilledIcon
import com.example.novastream.ui.common.ShortsOutlinedIcon
import com.example.novastream.ui.downloads.DOWNLOADS_TAB_ACTIVE
import com.example.novastream.ui.downloads.DOWNLOADS_TAB_AUTO
import com.example.novastream.ui.downloads.DOWNLOADS_TAB_LIBRARY
import com.example.novastream.ui.downloads.DOWNLOADS_TAB_SAVED
import com.example.novastream.ui.downloads.DownloadsScreen
import com.example.novastream.ui.home.FeedCategory
import com.example.novastream.ui.home.FeedViewModel
import com.example.novastream.ui.home.HomeScreen
import com.example.novastream.ui.home.quickLinkUrls
import com.example.novastream.ui.library.LibraryViewModel
import com.example.novastream.ui.menu.AboutScreen
import com.example.novastream.ui.menu.FavoritesScreen
import com.example.novastream.ui.menu.HistoryScreen
import com.example.novastream.ui.menu.HistoryViewModel
import com.example.novastream.ui.menu.HowToUseScreen
import com.example.novastream.ui.menu.LanguageDialog
import com.example.novastream.ui.menu.MenuEntry
import com.example.novastream.ui.menu.NotificationsScreen
import com.example.novastream.ui.menu.NovaDrawerSheet
import com.example.novastream.ui.menu.PremiumScreen
import com.example.novastream.ui.menu.SecurityScreen
import com.example.novastream.ui.menu.ThemeDialog
import com.example.novastream.ui.player.PlayerScreen
import com.example.novastream.ui.player.PlayerSource
import com.example.novastream.ui.player.PlayerViewModel
import com.example.novastream.ui.playlist.PlaylistScreen
import com.example.novastream.ui.playlist.PlaylistViewModel
import com.example.novastream.ui.privacy.ConsentScreen
import com.example.novastream.ui.privacy.PrivacyPolicyScreen
import com.example.novastream.ui.profile.ProfileScreen
import com.example.novastream.ui.search.SearchScreen
import com.example.novastream.ui.settings.SettingsScreen
import com.example.novastream.ui.shorts.ShortsScreen
import com.example.novastream.ui.sites.SitesScreen
import com.example.novastream.ui.watch.CommentsController
import com.example.novastream.ui.watch.WatchScreen
import com.example.novastream.ui.watch.WatchViewModel
import com.example.novastream.ui.whatsapp.StatusScreen
import com.example.novastream.util.ExternalLinks
import com.example.novastream.util.findActivity
import com.example.novastream.util.resolveWebAddress
import com.example.novastream.youtube.YouTubeVideo
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private object Routes {
    const val HOME = "home"
    const val SHORTS = "shorts"
    const val LIBRARY = "library"
    const val PROFILE = "profile"
    const val PLAYER = "player"
    const val SITES = "sites"
    const val PRIVACY = "privacy"
    const val BROWSER = "browser"
    const val WATCH = "watch"
    const val SETTINGS = "settings"
    const val SEARCH = "search"
    const val PLAYLIST = "playlist"
    const val WHATSAPP = "whatsapp"

    // Rubriques du menu latéral qui ont leur propre écran.
    const val FAVORITES = "favorites"
    const val HISTORY = "history"
    const val NOTIFICATIONS = "notifications"
    const val SECURITY = "security"
    const val PREMIUM = "premium"
    const val HOW_TO_USE = "how_to_use"
    const val ABOUT = "about"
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
    SHORTS(Routes.SHORTS, R.string.tab_shorts, ShortsOutlinedIcon, ShortsFilledIcon),
    LIBRARY(Routes.LIBRARY, R.string.tab_library, Icons.Outlined.SaveAlt, Icons.Filled.SaveAlt),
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
    // L'espace privé de « Mes dossiers » se referme dès que l'appli quitte l'écran (accueil du téléphone, autre appli).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { container.privateFiles.lock() }
    // Onglet ouvert dans « Mes dossiers » : tenu ici, pour que « Enregistrés » et « Téléchargements » du menu latéral
    // ouvrent chacun le leur. Catégorie de l'accueil : « Découvrir » du menu = Tendances.
    var libraryTab by rememberSaveable { mutableIntStateOf(DOWNLOADS_TAB_AUTO) }
    val feedCategory by remember(feedViewModel) {
        feedViewModel.state.map { it.category }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = FeedCategory.FOR_YOU)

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
    val currentRoute = destination?.route
    // Seule la recherche ouverte depuis la barre de l'accueil peut utiliser le quota fallback.
    var searchFromHome by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(currentRoute) {
        if (currentRoute != Routes.SEARCH) searchFromHome = false
    }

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
        container.watchHistory.add(video.id)
        watchViewModel.open(video, pool)
        navController.navigate(Routes.WATCH) { launchSingleTop = true }
    }
    val openSuggestion: (YouTubeVideo) -> Unit = { video ->
        container.interests.recordWatch(video)
        container.watchHistory.add(video.id)
        watchViewModel.openSuggestion(video)
    }
    // « Autres vidéos » du lecteur YouTube : la vidéo choisie se lit dans NovaStream, sans passer par le site de YouTube.
    val openVideoById: (String) -> Unit = { videoId ->
        container.watchHistory.add(videoId)
        watchViewModel.openById(videoId) { resolved -> container.interests.recordWatch(resolved) }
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

    // ----- Menu latéral : tiroir, rubrique affichée et action de chaque entrée -----
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }
    val closeMenu: () -> Unit = { scope.launch { drawerState.close() } }
    var showThemeDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    // « Mes dossiers » sur un onglet précis (le menu et quelques écrans y mènent).
    val openLibrary: (Int) -> Unit = { tab ->
        libraryTab = tab
        openTab(Tab.LIBRARY)
    }
    // Contact : seulement si une adresse est configurée (propriété Gradle novaContactEmail), sinon rien ne s'affiche.
    val contactAvailable = BuildConfig.CONTACT_EMAIL.isNotBlank()
    val sendEmail: (Int) -> Unit = { subject ->
        if (!ExternalLinks.composeEmail(context, BuildConfig.CONTACT_EMAIL, context.getString(subject))) {
            toastCannotOpen(context)
        }
    }

    // Entrée surlignée dans le menu : celle de l'écran affiché.
    val selectedEntry: MenuEntry? = when (currentRoute) {
        Routes.HOME -> if (feedCategory == FeedCategory.TRENDING) MenuEntry.DISCOVER else MenuEntry.HOME
        Routes.SEARCH -> MenuEntry.SEARCH
        Routes.FAVORITES -> MenuEntry.FAVORITES
        Routes.LIBRARY -> if (libraryTab == DOWNLOADS_TAB_LIBRARY) MenuEntry.SAVED else MenuEntry.DOWNLOADS
        Routes.HISTORY -> MenuEntry.HISTORY
        Routes.NOTIFICATIONS -> MenuEntry.NOTIFICATIONS
        Routes.SECURITY -> MenuEntry.SECURITY
        Routes.PREMIUM -> MenuEntry.PREMIUM
        Routes.HOW_TO_USE -> MenuEntry.HOW_TO_USE
        Routes.ABOUT -> MenuEntry.ABOUT
        Routes.PROFILE -> MenuEntry.ACCOUNT
        else -> null
    }

    val onMenuSelect: (MenuEntry) -> Unit = { entry ->
        closeMenu()
        when (entry) {
            MenuEntry.HOME -> {
                feedViewModel.clearQuery()
                feedViewModel.selectCategory(FeedCategory.FOR_YOU)
                openTab(Tab.HOME)
            }
            MenuEntry.DISCOVER -> {
                feedViewModel.clearQuery()
                feedViewModel.selectCategory(FeedCategory.TRENDING)
                openTab(Tab.HOME)
            }
            MenuEntry.SEARCH -> {
                searchFromHome = false
                navigateTo(Routes.SEARCH)
            }
            MenuEntry.FAVORITES -> navigateTo(Routes.FAVORITES)
            MenuEntry.SAVED -> openLibrary(DOWNLOADS_TAB_LIBRARY)
            MenuEntry.HISTORY -> navigateTo(Routes.HISTORY)
            MenuEntry.DOWNLOADS -> openLibrary(DOWNLOADS_TAB_AUTO)
            MenuEntry.NOTIFICATIONS -> navigateTo(Routes.NOTIFICATIONS)
            MenuEntry.LANGUAGE -> { showLanguageDialog = true }
            MenuEntry.SECURITY -> navigateTo(Routes.SECURITY)
            MenuEntry.THEME -> { showThemeDialog = true }
            MenuEntry.PREMIUM -> navigateTo(Routes.PREMIUM)
            MenuEntry.SHARE -> shareApp()
            MenuEntry.HOW_TO_USE -> navigateTo(Routes.HOW_TO_USE)
            MenuEntry.ABOUT -> navigateTo(Routes.ABOUT)
            // Il n'y a pas de compte dans NovaStream : « Mon compte » ouvre l'écran « Moi ».
            MenuEntry.ACCOUNT -> openTab(Tab.PROFILE)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        // Geste de glissement seulement sur les onglets (pas sur Shorts, où il gênerait le défilement). Une fois le
        // menu ouvert, il reste actif : c'est lui qui referme le menu quand on touche le voile.
        gesturesEnabled = drawerState.isOpen || (showBottomBar && currentRoute != Routes.SHORTS),
        drawerContent = {
            NovaDrawerSheet(
                selected = selectedEntry,
                open = drawerState.targetValue == DrawerValue.Open,
                onSelect = onMenuSelect
            )
        }
    ) {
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
                            onOpenSearch = {
                                searchFromHome = true
                                navigateTo(Routes.SEARCH)
                            },
                            // Même écran que « Mes dossiers » ; « En cours » s'il y a des téléchargements.
                            onOpenDownloads = { openLibrary(DOWNLOADS_TAB_AUTO) },
                            onOpenWhatsApp = { navigateTo(Routes.WHATSAPP) },
                            onOpenMenu = openMenu,
                            onOpenQuotaFallback = openBrowser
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
                                feedViewModel.submitQuery(query, allowHomeQuotaFallback = searchFromHome)
                                searchFromHome = false
                                navController.popBackStack()
                            },
                            onOpenAddress = { value ->
                                searchFromHome = false
                                val url = resolveWebAddress(value)
                                navController.popBackStack()
                                openSite(displayHost(url), url)
                            },
                            onRemoveHistory = container.searchHistory::remove,
                            onClearHistory = container.searchHistory::clear,
                            onBack = {
                                searchFromHome = false
                                navController.popBackStack()
                            }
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
                    composable(Routes.WHATSAPP) {
                        StatusScreen(
                            savedMedia = container.savedMedia,
                            folderStore = container.statusFolders,
                            onPlay = playDownloaded,
                            onOpenDownloads = { openLibrary(DOWNLOADS_TAB_SAVED) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.SHORTS) {
                        ShortsScreen(fullscreen = fullscreen, onOpenExternal = openPhoneLink)
                    }
                    composable(Routes.LIBRARY) {
                        DownloadsScreen(
                            repository = container.downloads,
                            savedMedia = container.savedMedia,
                            downloadMeta = container.downloadMeta,
                            privateStore = container.privateFiles,
                            library = libraryViewModel,
                            onPlay = playDownloaded,
                            onOpenVideo = openVideo,
                            onPlayLocal = { video ->
                                playerViewModel.open(PlayerSource.Local(video.uri, video.title))
                                navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                            },
                            onPlayDirectLink = { url ->
                                playerViewModel.open(PlayerSource.Remote(url))
                                navController.navigate(Routes.PLAYER) { launchSingleTop = true }
                            },
                            // « Ouvrir la page d'origine » d'un fichier : dans le navigateur intégré.
                            onOpenPage = openBrowser,
                            selectedTab = libraryTab,
                            onSelectTab = { libraryTab = it },
                            onOpenMenu = openMenu
                        )
                    }
                    composable(Routes.PROFILE) {
                        ProfileScreen(
                            savedCount = saved.size,
                            localCount = local.size,
                            onOpenSettings = { navController.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                            onOpenPrivacy = { navController.navigate(Routes.PRIVACY) { launchSingleTop = true } },
                            onShare = shareApp,
                            onOpenLink = openBrowser,
                            onClearCaches = container::clearCaches,
                            onOpenMenu = openMenu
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
                    composable(Routes.FAVORITES) {
                        FavoritesScreen(
                            localFavorites = local.filter { it.isFavorite },
                            onOpenSite = openSite,
                            onBrowseSites = { navigateTo(Routes.SITES) },
                            onPlayLocal = { video ->
                                playerViewModel.open(PlayerSource.Local(video.uri, video.title))
                                navigateTo(Routes.PLAYER)
                            },
                            onToggleLocalFavorite = libraryViewModel::toggleFavorite,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.HISTORY) {
                        // Créé à l'ouverture de l'écran : les détails des vidéos ne sont demandés à YouTube que si on y va.
                        val historyViewModel: HistoryViewModel = viewModel(factory = factory)
                        var recentSites by remember { mutableStateOf(container.recentSites.read()) }
                        HistoryScreen(
                            viewModel = historyViewModel,
                            searches = searchHistory,
                            sites = recentSites,
                            onOpenVideo = openVideo,
                            onSearch = { query ->
                                feedViewModel.submitQuery(query)
                                openTab(Tab.HOME)
                            },
                            onOpenSite = openSite,
                            onRemoveSearch = container.searchHistory::remove,
                            onClearSearches = container.searchHistory::clear,
                            onRemoveSite = { url -> recentSites = container.recentSites.remove(url) },
                            onClearSites = {
                                container.recentSites.clear()
                                recentSites = emptyList()
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.NOTIFICATIONS) {
                        val downloadProgress by container.preferences.downloadProgressNotification
                            .collectAsStateWithLifecycle()
                        NotificationsScreen(
                            downloadProgress = downloadProgress,
                            onDownloadProgressChange = container.preferences::setDownloadProgressNotification,
                            onOpenSystemSettings = {
                                if (!ExternalLinks.openNotificationSettings(context)) toastCannotOpen(context)
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.SECURITY) {
                        val secureScreen by container.preferences.secureScreen.collectAsStateWithLifecycle()
                        SecurityScreen(
                            secureScreen = secureScreen,
                            onSecureScreenChange = container.preferences::setSecureScreen,
                            onClearWatchHistory = container.watchHistory::clear,
                            onClearCaches = container::clearCaches,
                            onClearPersonalData = container::clearPersonalData,
                            onOpenAppSettings = {
                                if (!ExternalLinks.openAppSettings(context)) toastCannotOpen(context)
                            },
                            onOpenPrivacy = { navigateTo(Routes.PRIVACY) },
                            onOpenLink = openBrowser,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.PREMIUM) {
                        PremiumScreen(
                            onShare = shareApp,
                            onFeedback = if (contactAvailable) {
                                { sendEmail(R.string.premium_feedback_subject) }
                            } else {
                                null
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.HOW_TO_USE) {
                        HowToUseScreen(
                            onOpenMenu = openMenu,
                            onOpenHome = { openTab(Tab.HOME) },
                            onOpenSearch = {
                                searchFromHome = false
                                navigateTo(Routes.SEARCH)
                            },
                            onOpenShorts = { openTab(Tab.SHORTS) },
                            onOpenFiles = { openLibrary(DOWNLOADS_TAB_AUTO) },
                            onOpenStatus = { navigateTo(Routes.WHATSAPP) },
                            onOpenSettings = { navigateTo(Routes.SETTINGS) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.ABOUT) {
                        AboutScreen(
                            onOpenPrivacy = { navigateTo(Routes.PRIVACY) },
                            onOpenLink = openBrowser,
                            onContact = if (contactAvailable) {
                                { sendEmail(R.string.app_name) }
                            } else {
                                null
                            },
                            onBack = { navController.popBackStack() }
                        )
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
                            // Après un téléchargement : « Mes fichiers » s'ouvre par-dessus la page, le retour revient à la page.
                            onOpenDownloads = {
                                libraryTab = DOWNLOADS_TAB_ACTIVE
                                navController.navigate(Routes.LIBRARY) { launchSingleTop = true }
                            },
                            fullscreen = fullscreen
                        )
                    }
                    composable(Routes.WATCH) {
                        val video = watchViewModel.video
                        if (video == null) {
                            // Rien à lire (l'app a été relancée par le système) : retour à l'écran précédent.
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        } else {
                            val comments = CommentsController(
                                state = watchViewModel.comments,
                                replies = watchViewModel.replies,
                                onOrderChange = watchViewModel::setCommentsOrder,
                                onRetry = watchViewModel::retryComments,
                                onLoadMore = watchViewModel::loadMoreComments,
                                onToggleReplies = watchViewModel::toggleReplies,
                                onLoadMoreReplies = watchViewModel::loadMoreReplies
                            )
                            WatchScreen(
                                video = video,
                                suggestions = watchViewModel.suggestions,
                                comments = comments,
                                savedIds = savedIds,
                                fullscreen = fullscreen,
                                onToggleSaved = toggleSaved,
                                onOpenSuggestion = openSuggestion,
                                onOpenVideoById = openVideoById,
                                onOpenPage = openBrowser,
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

    // Retour : referme d'abord le menu. Ce gestionnaire n'existe que tant que le menu est ouvert, pour passer avant les
    // autres (recherche en cours sur l'accueil, navigation).
    if (drawerState.targetValue == DrawerValue.Open) {
        BackHandler { closeMenu() }
    }

    // Entrées « Thème » et « Langue » : une fenêtre de choix, sans quitter l'écran.
    if (showThemeDialog) {
        ThemeDialog(
            current = themeMode,
            onSelect = container.preferences::setThemeMode,
            onDismiss = { showThemeDialog = false }
        )
    }
    if (showLanguageDialog) {
        LanguageDialog(
            current = container.preferences.language(),
            onSelect = { language ->
                showLanguageDialog = false
                if (language != container.preferences.language()) {
                    container.preferences.setLanguage(language)
                    // L'écran redémarre pour relire tous les textes dans la nouvelle langue.
                    context.findActivity()?.recreate()
                }
            },
            onDismiss = { showLanguageDialog = false }
        )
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
