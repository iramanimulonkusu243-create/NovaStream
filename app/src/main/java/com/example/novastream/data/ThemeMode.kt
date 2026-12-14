package com.example.novastream.data

/** Apparence choisie dans Paramètres. Clair par défaut ; « Système » suit le réglage du téléphone. */
enum class ThemeMode(val storageValue: String) {
    LIGHT("light"),
    DARK("dark"),
    SYSTEM("system");

    /** Vrai si l'application doit s'afficher en sombre, sachant si le téléphone est en mode sombre. */
    fun isDark(systemInDarkTheme: Boolean): Boolean = when (this) {
        LIGHT -> false
        DARK -> true
        SYSTEM -> systemInDarkTheme
    }

    companion object {
        val Default = LIGHT

        /** Valeur enregistrée → mode ; une valeur absente ou inconnue donne le thème clair par défaut. */
        fun fromStorage(value: String?): ThemeMode = entries.firstOrNull { it.storageValue == value } ?: Default
    }
}
