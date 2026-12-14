package com.example.novastream.ui.browser

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/** Page d'accueil du navigateur intégré : Google, dont le logo s'affiche dès l'ouverture. */
const val BROWSER_HOME_URL = "https://www.google.com/"

/** Transmet l'adresse à ouvrir (saisie sur l'accueil, site choisi…) au navigateur intégré. */
class BrowserViewModel : ViewModel() {
    var startUrl by mutableStateOf(BROWSER_HOME_URL)
        private set

    fun open(url: String) {
        startUrl = url
    }
}
