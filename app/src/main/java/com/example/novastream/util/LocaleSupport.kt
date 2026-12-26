package com.example.novastream.util

import android.content.Context
import android.content.res.Configuration
import com.example.novastream.data.AppPreferences
import java.util.Locale

/**
 * Langue de l'interface choisie dans le menu « Langue ». Tant que l'utilisateur n'en a pas choisi (ou choisit « comme le
 * téléphone »), rien ne change : Android prend la langue du téléphone, et le français si elle n'est pas proposée.
 */
object LocaleSupport {
    /**
     * Contexte dont les textes sont dans la langue choisie. Appelé par l'application et par l'activité au moment où
     * leur contexte est attaché. Seule la langue est remplacée : la rotation, la taille d'écran, etc. restent ceux d'Android.
     */
    fun wrap(base: Context): Context {
        val tag = AppPreferences.storedLanguageTag(base) ?: return base
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val languageOnly = Configuration()
        languageOnly.setLocale(locale)
        return base.createConfigurationContext(languageOnly)
    }
}
