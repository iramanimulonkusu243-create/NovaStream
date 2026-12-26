package com.example.novastream.ui.shorts

/**
 * Où en est le fil des Shorts : permet de savoir si l'écran affiche le PREMIER Short du fil.
 *
 * C'est alors, et seulement alors, qu'un geste vers le bas actualise le fil. Ailleurs, ce même geste ramène au Short
 * précédent, comme sur YouTube : l'actualisation ne doit jamais le gêner.
 *
 * Le premier Short est la première adresse « /shorts/identifiant » vue après le chargement du fil et avant tout geste
 * de l'utilisateur (YouTube change l'adresse à chaque Short). Tant que la page est encore sur l'adresse sans
 * identifiant (« /shorts »), on est aussi au début du fil.
 */
class ShortsFeedPosition {
    private var firstUrl: String? = null
    private var touched = false

    /** Nouveau fil (chargement ou actualisation) : on oublie le premier Short et les gestes déjà faits. */
    fun reset() {
        firstUrl = null
        touched = false
    }

    /** L'utilisateur a posé le doigt sur la page : les adresses vues ensuite ne peuvent plus être celle du premier Short. */
    fun onTouch() {
        touched = true
    }

    /** La page vient de passer à cette adresse. */
    fun onUrl(url: String) {
        if (firstUrl == null && !touched && isShortUrl(url)) firstUrl = clean(url)
    }

    /** Vrai si [currentUrl] est celle du premier Short du fil (ou le début du fil, avant que YouTube choisisse un Short). */
    fun atFirst(currentUrl: String): Boolean {
        val url = clean(currentUrl)
        return isFeedStart(url) || (firstUrl != null && url == firstUrl)
    }

    private companion object {
        /** Adresse d'un Short : https://www.youtube.com/shorts/identifiant (ou m.youtube.com). */
        private val SHORT = Regex("^https://(www\\.|m\\.)?youtube\\.com/shorts/[A-Za-z0-9_-]{6,}$")

        /** Adresse du fil sans Short choisi : https://www.youtube.com/shorts (avec ou sans « / » final). */
        private val FEED_START = Regex("^https://(www\\.|m\\.)?youtube\\.com/shorts/?$")

        /** Retire ce qui suit l'adresse (paramètres, ancre) : seul le chemin identifie le Short. */
        fun clean(url: String): String = url.trim().substringBefore('#').substringBefore('?')

        fun isShortUrl(url: String): Boolean = SHORT.matches(clean(url))

        fun isFeedStart(cleanUrl: String): Boolean = FEED_START.matches(cleanUrl)
    }
}
