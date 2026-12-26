package com.example.novastream.data

/** Apparence choisie dans Paramètres. Par défaut, « Système » : l'application suit le réglage clair ou sombre du téléphone. */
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
        val Default = SYSTEM

        /** Valeur enregistrée → mode ; une valeur absente ou inconnue donne le thème du téléphone (par défaut). */
        fun fromStorage(value: String?): ThemeMode = entries.firstOrNull { it.storageValue == value } ?: Default
    }
}
