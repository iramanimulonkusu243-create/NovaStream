package com.example.novastream

import android.app.Application
import android.content.Context
import android.net.http.HttpResponseCache
import coil.Coil
import com.example.novastream.data.AppPreferences
import com.example.novastream.data.CacheHygiene
import com.example.novastream.data.NovaDatabase
import com.example.novastream.data.RecentSitesStore
import com.example.novastream.util.BrowsingData
import com.example.novastream.youtube.FeedCache
import com.example.novastream.youtube.YouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException

class NovaApp : Application() {
    lateinit var container: AppContainer
        private set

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

    init {
        applicationScope.launch(Dispatchers.IO) { feedCache.prune() }
    }

    /**
     * Efface les données temporaires (listes de vidéos, miniatures, sites récents, cookies et cache du navigateur
     * intégré). Les dossiers ne sont pas touchés. À appeler sur le fil principal.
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
}
