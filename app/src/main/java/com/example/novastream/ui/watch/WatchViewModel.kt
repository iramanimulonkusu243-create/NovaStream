package com.example.novastream.ui.watch

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastream.util.isValidVideoId
import com.example.novastream.youtube.CommentOrder
import com.example.novastream.youtube.CommentsPage
import com.example.novastream.youtube.FeedError
import com.example.novastream.youtube.YouTubeComment
import com.example.novastream.youtube.YouTubeRepository
import com.example.novastream.youtube.YouTubeVideo
import com.example.novastream.youtube.countRelated
import com.example.novastream.youtube.rankRelated
import com.example.novastream.youtube.uploadsPlaylistId
import com.example.novastream.youtube.youTubePlaceholder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Ce que l'écran de lecture affiche pour les commentaires de la vidéo en cours. */
data class CommentsState(
    val order: CommentOrder = CommentOrder.TOP,
    val items: List<YouTubeComment> = emptyList(),
    val nextPageToken: String? = null,
    /** Vrai pendant le chargement de la première page (au début, ou après un changement d'ordre). */
    val loading: Boolean = false,
    /** Vrai pendant le chargement d'une page suivante. */
    val loadingMore: Boolean = false,
    /** Vrai quand la chaîne a désactivé les commentaires de cette vidéo. */
    val disabled: Boolean = false,
    val error: FeedError? = null,
    /** Vrai une fois la première page reçue (ou inutile à demander : aucun commentaire). */
    val loaded: Boolean = false
)

/** Réponses à un commentaire, chargées quand on les déplie. */
data class RepliesState(
    val items: List<YouTubeComment> = emptyList(),
    val nextPageToken: String? = null,
    val loading: Boolean = false,
    val error: FeedError? = null,
    val expanded: Boolean = false
)

/** En dessous de ce nombre de vidéos liées, on va chercher aussi les populaires de la même catégorie (1 à 2 unités de quota). */
private const val ENOUGH_RELATED = 12

/** Vidéos reçues pendant la session qu'on garde en mémoire pour les suggestions (jamais écrites sur le téléphone). */
private const val MAX_KNOWN = 300

/**
 * Vidéo YouTube en cours de lecture dans l'app, avec ses suggestions et ses commentaires.
 *
 * - [pool] : la liste d'où l'on vient (accueil, résultats de recherche, vidéos enregistrées) ;
 * - [suggestions] : « À suivre », classées par lien avec la vidéo (même chaîne, même artiste, mêmes mots, même langue,
 *   même pays, même catégorie…). Elles sont calculées tout de suite avec ce que l'on connaît, puis complétées par les
 *   vidéos de la chaîne et par celles de la catégorie. Jamais de recherche YouTube (100 unités de quota chacune) ;
 * - [comments] et [replies] : commentaires, gardés en mémoire seulement.
 */
class WatchViewModel(private val repository: YouTubeRepository) : ViewModel() {
    var video by mutableStateOf<YouTubeVideo?>(null)
        private set
    var pool by mutableStateOf<List<YouTubeVideo>>(emptyList())
        private set
    var suggestions by mutableStateOf<List<YouTubeVideo>>(emptyList())
        private set
    var comments by mutableStateOf(CommentsState())
        private set
    var replies by mutableStateOf<Map<String, RepliesState>>(emptyMap())
        private set

    /** Vidéos ouvertes depuis le début : à lien égal, elles passent après celles que l'on n'a pas encore vues. */
    private val watched = LinkedHashSet<String>()

    /** Vidéos reçues pour compléter les suggestions (chaîne, catégorie). */
    private val known = LinkedHashMap<String, YouTubeVideo>()

    private var suggestionsJob: Job? = null
    private var commentsJob: Job? = null
    private var commentsVideoId: String? = null
    private val repliesJobs = HashMap<String, Job>()

    /** Ouvre une vidéo choisie dans une liste : cette liste alimente « À suivre ». */
    fun open(video: YouTubeVideo, pool: List<YouTubeVideo>) {
        this.pool = pool
        known.clear()
        show(video)
    }

    /** Une vidéo choisie dans « À suivre » : la liste d'origine reste la même. */
    fun openSuggestion(video: YouTubeVideo) {
        show(video)
    }

    /**
     * Lance la prochaine vidéo non regardée de la même chaîne.
     * Si elle n'est pas déjà connue, récupère la playlist des mises en ligne.
     */
    fun playNextFromSameChannel(onOpened: (YouTubeVideo) -> Unit) {
        val current = video ?: return
        val channelId = current.channelId
        if (channelId.isBlank()) return
        val nextKnown = candidates().firstOrNull {
            it.id != current.id && it.id !in watched && it.channelId == channelId
        }
        if (nextKnown != null) {
            show(nextKnown)
            onOpened(nextKnown)
            return
        }
        viewModelScope.launch {
            val uploads = uploadsPlaylistId(channelId) ?: return@launch
            val page = repository.playlist(uploads)
            val next = page.videos.firstOrNull {
                it.id != current.id && it.id !in watched && it.channelId == channelId
            } ?: return@launch
            remember(page.videos)
            if (video?.id == current.id) {
                show(next)
                onOpened(next)
            }
        }
    }

    /**
     * Ouvre une vidéo dont on ne connaît que l'identifiant (lien « Autres vidéos » du lecteur YouTube). Si elle fait partie
     * des vidéos déjà reçues, on l'utilise ; sinon on l'ouvre tout de suite (le lecteur n'a besoin de rien d'autre) et on
     * va chercher son titre, sa chaîne… pour les suggestions. [onResolved] reçoit la vidéo avec ses détails dès qu'on les a.
     */
    fun openById(videoId: String, onResolved: (YouTubeVideo) -> Unit) {
        if (!isValidVideoId(videoId) || videoId == video?.id) return
        val already = candidates().firstOrNull { it.id == videoId }
        if (already != null) {
            show(already)
            onResolved(already)
            return
        }
        show(youTubePlaceholder(videoId))
        viewModelScope.launch {
            val details = repository.details(listOf(videoId))[videoId] ?: return@launch
            // On a peut-être déjà choisi une autre vidéo entre-temps.
            if (video?.id == videoId) {
                show(details)
                onResolved(details)
            }
        }
    }

    private fun show(next: YouTubeVideo) {
        video = next
        watched.add(next.id)
        refreshSuggestions(next)
        loadCommentsFor(next)
    }

    // ----- Suggestions -----

    private fun candidates(): List<YouTubeVideo> = pool + known.values

    private fun rank(current: YouTubeVideo): List<YouTubeVideo> = rankRelated(current, candidates(), watched)

    private fun remember(videos: List<YouTubeVideo>) {
        videos.forEach { known[it.id] = it }
        while (known.size > MAX_KNOWN) known.remove(known.keys.first())
    }

    private fun refreshSuggestions(current: YouTubeVideo) {
        suggestionsJob?.cancel()
        // Tout de suite, avec ce que l'on connaît déjà : l'écran n'attend pas le réseau.
        suggestions = rank(current)
        suggestionsJob = viewModelScope.launch {
            val uploads = uploadsPlaylistId(current.channelId)
            if (uploads != null) {
                remember(repository.playlist(uploads).videos)
                suggestions = rank(current)
            }
            val category = current.categoryId
            if (category.isNotEmpty() && countRelated(current, candidates(), watched) < ENOUGH_RELATED) {
                remember(repository.load(query = "", youtubeCategoryId = category).videos)
                suggestions = rank(current)
            }
        }
    }

    // ----- Commentaires -----

    private fun loadCommentsFor(current: YouTubeVideo) {
        // Même vidéo (ses détails viennent d'arriver, ou on la rouvre) : les commentaires déjà reçus restent.
        if (commentsVideoId == current.id) return
        commentsVideoId = current.id
        commentsJob?.cancel()
        repliesJobs.values.forEach { it.cancel() }
        repliesJobs.clear()
        replies = emptyMap()
        if (current.commentCount == 0L) {
            // YouTube annonce zéro commentaire : inutile de dépenser une requête.
            comments = CommentsState(loaded = true)
            return
        }
        fetchFirstPage(current.id, CommentOrder.TOP)
    }

    private fun fetchFirstPage(videoId: String, order: CommentOrder) {
        commentsJob?.cancel()
        comments = CommentsState(order = order, loading = true)
        commentsJob = viewModelScope.launch {
            val page = repository.comments(videoId, order)
            if (commentsVideoId != videoId || comments.order != order) return@launch
            comments = CommentsState(
                order = order,
                items = page.items,
                nextPageToken = page.nextPageToken,
                disabled = page.disabled,
                error = page.error,
                loaded = page.error == null
            )
        }
    }

    /** Change l'ordre des commentaires (populaires / récents) et recharge la première page. */
    fun setCommentsOrder(order: CommentOrder) {
        val videoId = commentsVideoId ?: return
        if (order == comments.order && comments.error == null) return
        replies = emptyMap()
        repliesJobs.values.forEach { it.cancel() }
        repliesJobs.clear()
        fetchFirstPage(videoId, order)
    }

    /** Recharge la première page après une erreur. */
    fun retryComments() {
        val videoId = commentsVideoId ?: return
        if (comments.items.isNotEmpty()) loadMoreComments() else fetchFirstPage(videoId, comments.order)
    }

    /** Charge la page suivante (défilement jusqu'en bas de la liste, ou « Réessayer » après une erreur). */
    fun loadMoreComments() {
        val videoId = commentsVideoId ?: return
        val state = comments
        val token = state.nextPageToken ?: return
        if (state.loading || state.loadingMore) return
        comments = state.copy(loadingMore = true, error = null)
        commentsJob = viewModelScope.launch {
            val page = repository.comments(videoId, state.order, token)
            if (commentsVideoId != videoId || comments.order != state.order) return@launch
            comments = appendPage(comments, page)
        }
    }

    private fun appendPage(state: CommentsState, page: CommentsPage): CommentsState =
        if (page.error != null) {
            // On garde ce qui est déjà affiché ; la liste propose « Réessayer » en bas.
            state.copy(loadingMore = false, error = page.error)
        } else {
            state.copy(
                items = (state.items + page.items).distinctBy { it.id },
                nextPageToken = page.nextPageToken,
                loadingMore = false,
                error = null
            )
        }

    // ----- Réponses -----

    /** Déplie (en chargeant toutes les réponses) ou replie les réponses d'un commentaire. */
    fun toggleReplies(comment: YouTubeComment) {
        val current = replies[comment.id]
        if (current != null && current.expanded) {
            replies = replies + (comment.id to current.copy(expanded = false))
        } else if (current != null && current.error == null) {
            // Déjà chargées (ou en cours de chargement) : on les réaffiche simplement.
            replies = replies + (comment.id to current.copy(expanded = true))
        } else {
            // Les premières réponses reçues avec le commentaire s'affichent tout de suite, les autres arrivent ensuite.
            replies = replies + (comment.id to RepliesState(items = comment.replies, loading = true, expanded = true))
            fetchReplies(comment.id, token = null)
        }
    }

    /** Charge la suite des réponses d'un commentaire (ou réessaie après une erreur). */
    fun loadMoreReplies(commentId: String) {
        val state = replies[commentId] ?: return
        if (state.loading) return
        replies = replies + (commentId to state.copy(loading = true, error = null))
        fetchReplies(commentId, state.nextPageToken)
    }

    private fun fetchReplies(commentId: String, token: String?) {
        val videoId = commentsVideoId
        repliesJobs[commentId]?.cancel()
        repliesJobs[commentId] = viewModelScope.launch {
            val page = repository.replies(commentId, token)
            if (commentsVideoId != videoId) return@launch
            val state = replies[commentId] ?: return@launch
            replies = replies + (commentId to mergeReplies(state, page, firstPage = token == null))
        }
    }

    private fun mergeReplies(state: RepliesState, page: CommentsPage, firstPage: Boolean): RepliesState =
        if (page.error != null) {
            state.copy(loading = false, error = page.error)
        } else {
            RepliesState(
                // La première page remplace les quelques réponses reçues avec le commentaire (même ordre que YouTube).
                items = (if (firstPage) page.items else state.items + page.items).distinctBy { it.id },
                nextPageToken = page.nextPageToken,
                loading = false,
                error = null,
                // Replié pendant le chargement : il le reste.
                expanded = state.expanded
            )
        }
}
