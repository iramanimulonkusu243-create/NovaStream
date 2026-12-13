package com.example.novastream.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

/**
 * Ouvertures vers l'extérieur de l'app : onglet Chrome personnalisé pour les sites Web,
 * application YouTube (ou navigateur) pour les vidéos. NovaStream ne lit jamais une vidéo YouTube elle-même.
 */
object ExternalLinks {
    const val YOUTUBE_TERMS = "https://www.youtube.com/t/terms"
    const val GOOGLE_PRIVACY = "https://policies.google.com/privacy"
    const val GOOGLE_PERMISSIONS = "https://myaccount.google.com/permissions"
    const val YOUTUBE_SHORTS = "https://www.youtube.com/shorts"

    /** Ouvre une page http(s) dans un onglet personnalisé. Retourne false si rien n'a pu l'ouvrir. */
    fun openWeb(context: Context, url: String): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        if (uri.scheme != "https" && uri.scheme != "http") return false
        return try {
            val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
            if (context !is Activity) tab.intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            tab.launchUrl(context, uri)
            true
        } catch (ignored: ActivityNotFoundException) {
            false
        }
    }

    /** Ouvre la vidéo dans l'application YouTube, ou à défaut dans le navigateur. */
    fun openYouTubeVideo(context: Context, videoId: String): Boolean {
        if (!isValidVideoId(videoId)) return false
        return openView(context, "https://www.youtube.com/watch?v=$videoId")
    }

    fun openYouTubeShorts(context: Context): Boolean = openView(context, YOUTUBE_SHORTS)

    fun shareText(context: Context, text: String, chooserTitle: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, chooserTitle)
        if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    private fun openView(context: Context, url: String): Boolean = try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (ignored: ActivityNotFoundException) {
        false
    }
}
