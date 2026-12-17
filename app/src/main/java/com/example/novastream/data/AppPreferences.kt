package com.example.novastream.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Réglages simples de l'app : acceptation de la politique de confidentialité, apparence (thème clair par défaut),
 * économie de données (activée par défaut) et personnalisation de « Pour vous » (activée par défaut).
 */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("novastream_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)))

    /** Apparence choisie dans Paramètres ; l'interface la suit en direct. */
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
    }

    private val _dataSaver = MutableStateFlow(prefs.getBoolean(KEY_DATA_SAVER, true))

    /** Économie de données : miniatures et photos de chaînes plus légères. */
    val dataSaver: StateFlow<Boolean> = _dataSaver.asStateFlow()

    fun setDataSaver(enabled: Boolean) {
        _dataSaver.value = enabled
        prefs.edit().putBoolean(KEY_DATA_SAVER, enabled).apply()
    }

    private val _personalization = MutableStateFlow(prefs.getBoolean(KEY_PERSONALIZATION, true))

    /** « Pour vous » apprend de ce que l'utilisateur cherche, regarde et enregistre (sur le téléphone uniquement). */
    val personalization: StateFlow<Boolean> = _personalization.asStateFlow()

    fun setPersonalization(enabled: Boolean) {
        _personalization.value = enabled
        prefs.edit().putBoolean(KEY_PERSONALIZATION, enabled).apply()
    }

    fun hasAcceptedCurrentPolicy(): Boolean = prefs.getInt(KEY_POLICY_VERSION, 0) >= CURRENT_POLICY_VERSION

    fun acceptCurrentPolicy() {
        prefs.edit().putInt(KEY_POLICY_VERSION, CURRENT_POLICY_VERSION).apply()
    }

    companion object {
        /**
         * À incrémenter quand la politique de confidentialité change : l'écran d'acceptation réapparaît alors.
         * Version 2 : lecteur YouTube intégré, navigateur intégré, photos des chaînes.
         * Version 3 : historique de recherche et centres d'intérêt gardés sur le téléphone, accès au dossier des
         * statuts WhatsApp (à la demande de l'utilisateur), icônes de sites gardées sur le téléphone.
         */
        const val CURRENT_POLICY_VERSION = 3
        private const val KEY_POLICY_VERSION = "accepted_policy_version"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DATA_SAVER = "data_saver"
        private const val KEY_PERSONALIZATION = "personalization"
    }
}
