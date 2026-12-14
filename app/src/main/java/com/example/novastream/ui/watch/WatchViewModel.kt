package com.example.novastream.ui.watch

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.novastream.youtube.YouTubeVideo

/**
 * Vidéo YouTube en cours de lecture dans l'app, et la liste d'où elle vient (accueil, résultats de recherche, vidéos
 * enregistrées) : c'est cette liste qui alimente « À suivre » sous le lecteur.
 */
class WatchViewModel : ViewModel() {
    var video by mutableStateOf<YouTubeVideo?>(null)
        private set
    var pool by mutableStateOf<List<YouTubeVideo>>(emptyList())
        private set

    fun open(video: YouTubeVideo, pool: List<YouTubeVideo>) {
        this.video = video
        this.pool = pool
    }

    /** Une vidéo choisie dans « À suivre » : la liste d'origine reste la même. */
    fun openSuggestion(video: YouTubeVideo) {
        this.video = video
    }
}
