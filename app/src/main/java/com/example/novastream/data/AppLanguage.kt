package com.example.novastream.data

/**
 * Langue de l'interface, choisie dans le menu « Langue ». [tag] est l'étiquette de langue (BCP 47) ; `null` signifie
 * « comme le téléphone ». Pour ajouter une langue : un dossier `res/values-xx/strings.xml` et une ligne ici.
 */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    FRENCH("fr"),
    ENGLISH("en");

    companion object {
        /** Étiquette enregistrée → langue ; une valeur absente ou inconnue suit le téléphone. */
        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}
