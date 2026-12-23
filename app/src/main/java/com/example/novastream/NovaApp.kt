package com.example.novastream

import android.app.Application
import android.content.Context
import android.net.http.HttpResponseCache
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.novastream.data.AppPreferences
import com.example.novastream.data.CacheHygiene
import com.example.novastream.data.InterestStore
import com.example.novastream.data.NovaDatabase
import com.example.novastream.data.RecentSitesStore
import com.example.novastream.data.SavedMediaStore
import com.example.novastream.data.SearchHistoryStore
import com.example.novastream.data.WatchHistoryStore
import com.example.novastream.download.DownloadMetaStore
import com.example.novastream.download.DownloadsRepository
import com.example.novastream.download.PrivateStore
import com.example.novastream.sites.SiteIconStore
import com.example.novastream.util.BrowsingData
import com.example.novastream.util.LocaleSupport
import com.example.novastream.whatsapp.StatusFolderStore
import com.example.novastream.youtube.FeedCache
import com.example.novastream.youtube.ForYouLoader
import com.example.novastream.youtube.YouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

class NovaApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    /** Les textes lus par l'application elle-même (téléchargements, notifications…) suivent la langue choisie dans le menu. */
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LocaleSupport.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        CacheHygiene.run(this)
        // Cache HTTP : les réponses du backend portent « Cache-Control: max-age=300 ».
        try {
            HttpResponseCache.install(File(cacheDir, "http"), 10L * 1024 * 1024)
        } catch (e: IOException) {
            // Sans cache HTTP l'app fonctionne normalement, avec un peu plus de données consommées.
        }
        container = AppContainer(this)
    }

    /**
     * Chargeur d'images (miniatures, photos de chaînes). Les images déjà affichées sont gardées dans le stockage de
     * l'application (150 Mo au plus), pas dans le cache : elles restent visibles sans connexion et ne sont pas
     * retéléchargées. Coil ne tient pas compte des en-têtes de cache du serveur (sinon il reviendrait vérifier chaque
     * image en ligne). [CacheHygiene] vide ce dossier tous les 25 jours : les règles de l'API YouTube interdisent de
     * garder ses données plus de 30 jours.
     */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.20).build() }
        .diskCache {
            DiskCache.Builder()
                .directory(File(filesDir, CacheHygiene.IMAGE_CACHE_DIRECTORY))
                .maxSizeBytes(IMAGE_CACHE_BYTES)
                .build()
        }
        .respectCacheHeaders(false)
        .build()

    private companion object {
        const val IMAGE_CACHE_BYTES = 150L * 1024 * 1024
    }
}

/** Objets partagés de l'application (base de données, dépôts, caches), créés une seule fois. */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    /** Pour les tâches qui doivent survivre à un écran (ex. enregistrer la position de lecture en quittant). */
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database: NovaDatabase by lazy { NovaDatabase.getInstance(appContext) }
    val preferences = AppPreferences(appContext)
    val youTubeRepository = YouTubeRepository(BuildConfig.API_BASE_URL)
    val feedCache = FeedCache(appContext)
    val recentSites = RecentSitesStore(appContext)

    /** Recherches récentes et centres d'intérêt : gardés sur le téléphone, jamais envoyés au serveur. */
    val searchHistory = SearchHistoryStore(appContext)
    val interests = InterestStore(appContext, enabled = { preferences.personalization.value })
    val forYouLoader = ForYouLoader(youTubeRepository, feedCache, interests, searchHistory)

    /** Vidéos YouTube ouvertes dans l'app (identifiants seulement) : écran Historique du menu. */
    val watchHistory = WatchHistoryStore(appContext)

    /** Icônes des sites, téléchargées une fois pour s'afficher hors connexion. */
    val siteIcons: SiteIconStore by lazy { SiteIconStore(appContext) }

    /** Écran Téléchargements : fichiers du gestionnaire de téléchargements d'Android et statuts WhatsApp enregistrés. */
    val downloads: DownloadsRepository by lazy { DownloadsRepository(appContext) }

    /** Nom affiché, qualité, miniature et page d'origine des fichiers téléchargés depuis le navigateur (sur le téléphone seulement). */
    val downloadMeta: DownloadMetaStore by lazy { DownloadMetaStore(appContext) }

    /** Espace privé de « Mes dossiers » : fichiers copiés dans le stockage interne, montrés seulement après le verrouillage du téléphone. */
    val privateFiles: PrivateStore by lazy { PrivateStore(appContext) }
    val savedMedia: SavedMediaStore by lazy { SavedMediaStore(appContext) }
    val statusFolders: StatusFolderStore by lazy { StatusFolderStore(appContext) }

    init {
        applicationScope.launch(Dispatchers.IO) { feedCache.prune() }
    }

    /**
     * Efface les données temporaires (listes de vidéos, miniatures, sites récents, cookies et cache du navigateur
     * intégré). Les dossiers, l'historique de recherche et les icônes des sites ne sont pas touchés.
     * À appeler sur le fil principal.
     */
    fun clearCaches() {
        feedCache.clear()
        recentSites.clear()
        BrowsingData.clear(appContext)
        applicationScope.launch(Dispatchers.IO) {
            val imageLoader = Coil.imageLoader(appContext)
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        }
    }

    /** Oublie ce que NovaStream a appris sur les goûts de l'utilisateur, et ses recherches récentes. */
    fun clearPersonalData() {
        interests.clear()
        searchHistory.clear()
    }
}
