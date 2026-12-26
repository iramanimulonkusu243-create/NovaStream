package com.example.novastream.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.novastream.AppContainer
import com.example.novastream.ui.browser.BrowserViewModel
import com.example.novastream.ui.home.FeedViewModel
import com.example.novastream.ui.library.LibraryViewModel
import com.example.novastream.ui.menu.HistoryViewModel
import com.example.novastream.ui.player.PlayerViewModel
import com.example.novastream.ui.playlist.PlaylistViewModel
import com.example.novastream.ui.watch.WatchViewModel

/** Construit les ViewModel de l'app à partir des objets partagés de AppContainer (pas de bibliothèque d'injection). */
class NovaViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(FeedViewModel::class.java) ->
            FeedViewModel(
                repository = container.youTubeRepository,
                cache = container.feedCache,
                forYou = container.forYouLoader,
                interests = container.interests,
                history = container.searchHistory
            ) as T

        modelClass.isAssignableFrom(PlaylistViewModel::class.java) ->
            PlaylistViewModel(container.youTubeRepository) as T

        modelClass.isAssignableFrom(LibraryViewModel::class.java) ->
            LibraryViewModel(
                savedDao = container.database.savedVideoDao(),
                localDao = container.database.localVideoDao(),
                repository = container.youTubeRepository,
                contentResolver = container.appContext.contentResolver
            ) as T

        modelClass.isAssignableFrom(HistoryViewModel::class.java) ->
            HistoryViewModel(
                store = container.watchHistory,
                repository = container.youTubeRepository
            ) as T

        modelClass.isAssignableFrom(PlayerViewModel::class.java) -> PlayerViewModel() as T
        modelClass.isAssignableFrom(BrowserViewModel::class.java) -> BrowserViewModel() as T
        modelClass.isAssignableFrom(WatchViewModel::class.java) -> WatchViewModel(container.youTubeRepository) as T

        else -> throw IllegalArgumentException("ViewModel inconnu : ${modelClass.name}")
    }
}
