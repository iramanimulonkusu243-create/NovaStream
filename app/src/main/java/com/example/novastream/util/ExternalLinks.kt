package com.example.novastream.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Adresses de référence et ouvertures vers l'extérieur de l'app. Les sites Web s'ouvrent dans le navigateur
 * intégré et les vidéos YouTube dans le lecteur intégré : on ne sort de NovaStream que pour un lien mailto:, tel:
 * ou sms: (application du téléphone prévue pour cela), pour partager, ou quand YouTube refuse la lecture d'une
 * vidéo dans les applications (bouton « Regarder sur YouTube »).
 */
object ExternalLinks {
    const val YOUTUBE_TERMS = "https://www.youtube.com/t/terms"
    const val GOOGLE_PRIVACY = "https://policies.google.com/privacy"
    const val GOOGLE_PERMISSIONS = "https://myaccount.google.com/permissions"
    const val YOUTUBE_SHORTS = "https://www.youtube.com/shorts"

    private val PHONE_SCHEMES = setOf("mailto", "tel", "sms")

    /** Ouvre un lien mailto:, tel: ou sms: dans l'application du téléphone. Tout autre schéma est refusé. */
    fun openPhoneLink(context: Context, url: String): Boolean {
        val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme !in PHONE_SCHEMES) return false
        return openView(context, url)
    }

    /** Ouvre la vidéo dans l'application YouTube (ou le navigateur du téléphone) : repli quand le lecteur intégré ne peut pas la lire. */
    fun openYouTubeVideo(context: Context, videoId: String): Boolean {
        if (!isValidVideoId(videoId)) return false
        return openView(context, youTubeWatchUrl(videoId))
    }

    /** Adresse publique de la vidéo, pour la partager. */
    fun youTubeWatchUrl(videoId: String): String = "https://www.youtube.com/watch?v=$videoId"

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
