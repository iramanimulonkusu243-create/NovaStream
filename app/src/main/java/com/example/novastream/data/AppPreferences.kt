package com.example.novastream.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Réglages simples de l'app : acceptation de la politique de confidentialité et apparence (thème clair par défaut). */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("novastream_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)))

    /** Apparence choisie dans Paramètres ; l'interface la suit en direct. */
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
    }

    fun hasAcceptedCurrentPolicy(): Boolean = prefs.getInt(KEY_POLICY_VERSION, 0) >= CURRENT_POLICY_VERSION

    fun acceptCurrentPolicy() {
        prefs.edit().putInt(KEY_POLICY_VERSION, CURRENT_POLICY_VERSION).apply()
    }

    companion object {
        /**
         * À incrémenter quand la politique de confidentialité change : l'écran d'acceptation réapparaît alors.
         * Version 2 : lecteur YouTube intégré, navigateur intégré, photos des chaînes.
         */
        const val CURRENT_POLICY_VERSION = 2
        private const val KEY_POLICY_VERSION = "accepted_policy_version"
        private const val KEY_THEME_MODE = "theme_mode"
    }
}
