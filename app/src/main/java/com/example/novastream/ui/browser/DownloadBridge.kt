package com.example.novastream.ui.browser

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.webkit.JavascriptInterface

/**
 * Le seul point d'entrée de la page vers l'application : `window.NovaDownload.request(json)`, appelé par le bouton de
 * téléchargement (voir [downloadButtonsScript]). La page est un site Web : rien de ce qu'elle envoie n'est cru sur
 * parole. Ce pont ne fait que transmettre le message au fil principal, qui ouvre la feuille de choix (jamais de
 * téléchargement automatique) ; il refuse les messages trop gros et limite le rythme (un message toutes les 400 ms).
 */
class DownloadBridge(private val onMessage: (String) -> Unit) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastAcceptedAt = 0L

    // Appelé par WebView sur un fil à lui, jamais sur le fil principal.
    @JavascriptInterface
    fun request(json: String?) {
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
    }
}
