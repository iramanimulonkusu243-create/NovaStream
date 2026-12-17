package com.example.novastream.ui.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/** Ce que le lecteur doit jouer. Les vidéos YouTube ne passent jamais par ici : elles se lisent avec le lecteur officiel de YouTube (écran Lecture). */
sealed interface PlayerSource {
    /** Vidéo choisie sur le téléphone ; sa position de lecture est enregistrée. */
    data class Local(val uri: String, val title: String) : PlayerSource

    /** Lien direct https vers un fichier vidéo. */
    data class Remote(val url: String) : PlayerSource

    /** Fichier téléchargé ou enregistré par NovaStream (écran Téléchargements) : lu tel quel, sans position mémorisée. */
    data class Downloaded(val uri: String, val title: String) : PlayerSource
}

/**
 * Transmet la source de lecture de « Mes dossiers » au lecteur. Perdue si Android a arrêté le processus
 * de l'app en arrière-plan : le lecteur affiche alors un message et propose de revenir en arrière.
 */
class PlayerViewModel : ViewModel() {
    var source by mutableStateOf<PlayerSource?>(null)
        private set

    fun open(newSource: PlayerSource) {
        source = newSource
    }
}
