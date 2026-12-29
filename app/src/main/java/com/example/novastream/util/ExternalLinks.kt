package com.example.novastream.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Adresses de référence et ouvertures vers l'extérieur de l'app. Les sites Web s'ouvrent dans le navigateur
 * intégré et les vidéos YouTube dans le lecteur intégré : on ne sort de NovaStream que pour un lien mailto:, tel:
 * ou sms: (application du téléphone prévue pour cela), pour partager, quand YouTube refuse la lecture d'une
 * vidéo dans les applications (bouton « Regarder sur YouTube »), ou sur un appui explicite « Ouvrir dans le
 * navigateur du téléphone » (voir [openInBrowser]) quand un site refuse les navigateurs intégrés.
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

    /**
     * Ouvre une page https dans le navigateur du téléphone. Réservé à un appui explicite de la personne dans le navigateur
     * intégré (bouton « Ouvrir dans le navigateur », bandeau d'information) : un site qui refuse les navigateurs intégrés
     * (connexion Google, par exemple) se connecte là, avec les règles du navigateur du téléphone. Jamais automatique.
     */
    fun openInBrowser(context: Context, url: String): Boolean {
        if (!isHttpsUrl(url)) return false
        return openView(context, url.trim())
    }

    /** Ouvre la fiche d'une application dans le Play Store (ou sur son site si le Play Store manque), par exemple pour mettre à jour le moteur Web. */
    fun openStorePage(context: Context, packageName: String): Boolean {
        if (!isAndroidPackageName(packageName)) return false
        return openView(context, "market://details?id=$packageName") ||
            openView(context, "https://play.google.com/store/apps/details?id=$packageName")
    }

    /** Ouvre la page d'Android qui montre les autorisations et les réglages de NovaStream (menu Sécurité). */
    fun openAppSettings(context: Context): Boolean = try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (ignored: ActivityNotFoundException) {
        false
    }

    /**
     * Ouvre la page d'Android pour les notifications de NovaStream (menu Notifications). Avant Android 8, cette page
     * n'existe pas : on ouvre alors les réglages généraux de l'application.
     */
    fun openNotificationSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return openAppSettings(context)
        return try {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (ignored: ActivityNotFoundException) {
            false
        }
    }

    /** Ouvre l'application de messagerie du téléphone avec un nouveau message vers [address] (sujet prérempli). */
    fun composeEmail(context: Context, address: String, subject: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                .putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
                .putExtra(Intent.EXTRA_SUBJECT, subject)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (ignored: ActivityNotFoundException) {
            false
        }
    }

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
