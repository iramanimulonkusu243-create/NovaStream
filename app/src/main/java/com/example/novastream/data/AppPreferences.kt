package com.example.novastream.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Réglages simples de l'app : acceptation de la politique de confidentialité, apparence (comme le téléphone par défaut),
 * langue (comme le téléphone par défaut), économie de données (désactivée par défaut : miniatures en haute
 * définition), personnalisation de « Pour vous » (activée par défaut),
 * notifications de téléchargement et masquage de l'écran (menu Notifications et Sécurité).
 */
class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(ThemeMode.fromStorage(prefs.getString(KEY_THEME_MODE, null)))

    /** Apparence choisie dans Paramètres ; l'interface la suit en direct. */
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString(KEY_THEME_MODE, mode.storageValue).apply()
    }

    private val _dataSaver = MutableStateFlow(prefs.getBoolean(KEY_DATA_SAVER, false))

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

    /** Langue choisie dans le menu (« comme le téléphone » par défaut). Elle s'applique dès le redémarrage de l'écran. */
    fun language(): AppLanguage = AppLanguage.fromTag(prefs.getString(KEY_LANGUAGE, null))

    fun setLanguage(language: AppLanguage) {
        val tag = language.tag
        val editor = prefs.edit()
        if (tag == null) editor.remove(KEY_LANGUAGE) else editor.putString(KEY_LANGUAGE, tag)
        editor.apply()
    }

    private val _downloadProgress = MutableStateFlow(prefs.getBoolean(KEY_DOWNLOAD_PROGRESS, true))

    /**
     * Notification de téléchargement : vrai (par défaut) = avancement puis fin ; faux = seulement la fin.
     * Elle s'applique aux téléchargements lancés ensuite.
     */
    val downloadProgressNotification: StateFlow<Boolean> = _downloadProgress.asStateFlow()

    fun setDownloadProgressNotification(enabled: Boolean) {
        _downloadProgress.value = enabled
        prefs.edit().putBoolean(KEY_DOWNLOAD_PROGRESS, enabled).apply()
    }

    private val _secureScreen = MutableStateFlow(prefs.getBoolean(KEY_SECURE_SCREEN, false))

    /** Écran masqué dans les applications récentes et captures d'écran bloquées (désactivé par défaut). */
    val secureScreen: StateFlow<Boolean> = _secureScreen.asStateFlow()

    fun setSecureScreen(enabled: Boolean) {
        _secureScreen.value = enabled
        prefs.edit().putBoolean(KEY_SECURE_SCREEN, enabled).apply()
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
         * Version 4 : historique des vidéos YouTube ouvertes (identifiants seulement), gardé sur le téléphone.
         * Version 5 : téléchargements depuis le navigateur intégré (registre sur le téléphone, espace privé),
         * commentaires et vidéos liées demandés au serveur à l'ouverture d'une vidéo.
         * Version 6 : cookies tiers autorisés dans le navigateur intégré pour améliorer la compatibilité des sessions.
         */
        const val CURRENT_POLICY_VERSION = 6
        private const val PREFS_NAME = "novastream_prefs"
        private const val KEY_POLICY_VERSION = "accepted_policy_version"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_DATA_SAVER = "data_saver"
        private const val KEY_PERSONALIZATION = "personalization"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_DOWNLOAD_PROGRESS = "download_progress_notification"
        private const val KEY_SECURE_SCREEN = "secure_screen"

        /**
         * Étiquette de la langue choisie dans le menu, lue sans créer [AppPreferences] : elle sert à l'application et à
         * l'activité dès l'attachement de leur contexte, avant que quoi que ce soit d'autre existe. Null = langue du téléphone.
         */
        fun storedLanguageTag(context: Context): String? {
            val stored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_LANGUAGE, null)
            return AppLanguage.fromTag(stored).tag
        }
    }
}
