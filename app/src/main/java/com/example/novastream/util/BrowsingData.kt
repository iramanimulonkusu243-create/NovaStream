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

    /**
     * Efface les cookies et le stockage d'un seul site (celui de [pageUrl], avec ses domaines parents) sans toucher aux
     * autres sites ni à leurs connexions. Un cookie périmé ou trop volumineux est une cause fréquente d'erreur 400
     * (« Bad Request »). À appeler sur le fil principal. Ne plante jamais.
     */
    fun clearSite(pageUrl: String) {
        runCatching {
            val host = httpsHost(pageUrl) ?: return
            val manager = CookieManager.getInstance()
            val origin = "https://$host/"
            val names = (cookieNames(manager.getCookie(origin)) + cookieNames(manager.getCookie(pageUrl))).distinct()
            val domains = cookieDomainsFor(host)
            for (name in names) {
                manager.setCookie(origin, expiredCookie(name, null))
                for (domain in domains) manager.setCookie(origin, expiredCookie(name, domain))
            }
            manager.flush()
            val storage = WebStorage.getInstance()
            storage.deleteOrigin("https://$host")
            domains.filterNot { it.startsWith('.') }.forEach { storage.deleteOrigin("https://$it") }
        }
    }
}
