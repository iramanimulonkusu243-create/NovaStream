package com.example.novastream.util

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView

/** Données laissées par les sites visités dans le navigateur intégré. */
object BrowsingData {
    /**
     * Efface les cookies, le stockage des sites et le cache du navigateur intégré. À appeler sur le fil principal
     * (WebView l'exige). Ne plante jamais : si le moteur Web du téléphone est indisponible, il n'y a rien à effacer.
     */
    fun clear(context: Context) {
        runCatching {
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
            WebStorage.getInstance().deleteAllData()
            // Le cache est commun à tous les WebView de l'app, mais l'effacer demande une instance.
            WebView(context.applicationContext).apply {
                clearCache(true)
                clearHistory()
                destroy()
            }
        }
    }
}
