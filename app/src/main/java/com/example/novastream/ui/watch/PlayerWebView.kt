package com.example.novastream.ui.watch

import android.view.View
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.novastream.youtube.PlayerLink
import com.example.novastream.youtube.classifyPlayerLink

/** Le WebView que la bibliothèque du lecteur YouTube cache dans ses vues, ou null s'il n'y en a pas. */
internal fun findWebView(view: View): WebView? {
    if (view is WebView) return view
    if (view is ViewGroup) {
        for (index in 0 until view.childCount) {
            val found = findWebView(view.getChildAt(index))
            if (found != null) return found
        }
    }
    return null
}

/**
 * Garde dans NovaStream les liens touchés dans le lecteur YouTube : « Autres vidéos » (affichées en pause et à la fin),
 * chaîne, titre, logo, publicité. Sans cela, le WebView du lecteur les confie à l'application YouTube ou au
 * navigateur du téléphone, et l'utilisateur quitte NovaStream.
 *
 * - une AUTRE vidéo YouTube : [onOpenVideo] la lit dans NovaStream ;
 * - toute autre page Web (chaîne, publicité, titre ou logo de la vidéo en cours) : [onOpenPage], le navigateur intégré.
 *
 * Seules les navigations de la page principale sont examinées : le lecteur lui-même est dans un cadre (iframe) qui
 * doit se charger normalement. Le lecteur reste le lecteur officiel : ni ses commandes ni ses liens ne sont masqués,
 * ils mènent simplement à l'intérieur de l'application. Si le WebView est introuvable, rien ne change.
 */
internal fun keepPlayerLinksInApp(
    root: View,
    currentVideoId: () -> String,
    onOpenVideo: (String) -> Unit,
    onOpenPage: (String) -> Unit
) {
    val webView = findWebView(root) ?: return
    // On ne remplace pas le WebChromeClient de la bibliothèque (affiche de la vidéo, plein écran) : seulement le WebViewClient.
    webView.setWebViewClient(object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            if (!request.isForMainFrame) return false
            when (val link = classifyPlayerLink(request.url.toString(), currentVideoId())) {
                is PlayerLink.Video -> onOpenVideo(link.videoId)
                is PlayerLink.Page -> onOpenPage(link.url)
                PlayerLink.Ignore -> Unit
            }
            // Dans tous les cas la page du lecteur reste en place : elle n'est jamais remplacée par le lien.
            return true
        }
    })
}
