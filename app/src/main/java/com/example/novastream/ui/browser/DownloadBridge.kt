package com.example.novastream.ui.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.JavascriptInterface

/**
 * Les points d'entrée de la page vers l'application : `window.NovaDownload.request(json)` (un bouton rond a été touché) et
 * `window.NovaDownload.status(fichiers, boutons)` (combien de fichiers la page contient, combien de boutons sont affichés),
 * appelés par le script du bouton de téléchargement (voir [downloadButtonsScript]). La page est un site Web : rien de ce
 * qu'elle envoie n'est cru sur parole. Le pont ne fait que transmettre au fil principal, qui ouvre la feuille de choix
 * (jamais de téléchargement automatique) ; il refuse les messages trop gros et limite le rythme (un message toutes les
 * 400 ms). Les nombres de [status] sont bornés et regroupés (un seul envoi en attente à la fois).
 */
class DownloadBridge(
    private val onMessage: (String) -> Unit,
    private val onStatus: (files: Int, buttons: Int) -> Unit = { _, _ -> }
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile
    var isAuthenticationPage: Boolean = false
        private set

    private var lastAcceptedAt = 0L
    private var statusPending = false
    private var latestFiles = 0
    private var latestButtons = 0

    // Le document principal signale aussi les formulaires de connexion dont l'URL ne contient pas « login ».
    @JavascriptInterface
    fun setAuthenticationPage(value: Boolean) {
        // Une page Web peut signaler « authentification », mais ne peut pas lever elle-même ce verrou.
        if (value) {
            isAuthenticationPage = true
            mainHandler.post { onStatus(0, 0) }
        }
    }

    /** Réinitialisé uniquement par l'application au début d'une nouvelle navigation principale. */
    fun resetAuthenticationPage() {
        isAuthenticationPage = false
    }

    // Appelé par WebView sur un fil à lui, jamais sur le fil principal.
    @JavascriptInterface
    fun request(json: String?) {
        accept(json)
    }

    // Idem. Plusieurs annonces rapprochées donnent un seul appel de [onStatus], avec les derniers nombres.
    @JavascriptInterface
    fun status(files: Int, buttons: Int) {
        synchronized(this) {
            latestFiles = if (isAuthenticationPage) 0 else files.coerceIn(0, MAX_COUNT)
            latestButtons = if (isAuthenticationPage) 0 else buttons.coerceIn(0, MAX_COUNT)
            if (statusPending) return
            statusPending = true
        }
        mainHandler.post {
            val f: Int
            val b: Int
            synchronized(this) {
                f = latestFiles
                b = latestButtons
                statusPending = false
            }
            onStatus(f, b)
        }
    }

    /**
     * Un message du bouton, arrivé par le pont ou, en secours, par la console de la page (voir [DOWNLOAD_CONSOLE_PREFIX]).
     * Cette méthode n'a pas l'annotation de WebView : la page ne peut pas l'appeler elle-même.
     */
    fun accept(json: String?) {
        if (isAuthenticationPage) return
        val text = json ?: return
        if (text.length > MAX_MESSAGE_CHARS) return
        val now = SystemClock.elapsedRealtime()
        synchronized(this) {
            if (lastAcceptedAt != 0L && now - lastAcceptedAt < MIN_GAP_MS) return
            lastAcceptedAt = now
        }
        mainHandler.post { onMessage(text) }
    }

    private companion object {
        const val MAX_MESSAGE_CHARS = 60_000
        const val MIN_GAP_MS = 400L
        const val MAX_COUNT = 999
    }
}
