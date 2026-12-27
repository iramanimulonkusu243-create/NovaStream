package com.example.novastream.ui.downloads

import androidx.annotation.StringRes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.novastream.R
import com.example.novastream.download.AnalyzedFile
import com.example.novastream.download.DownloadAnalyzer
import com.example.novastream.download.DownloadRequest
import com.example.novastream.download.RequestParse
import com.example.novastream.download.UnsupportedReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Ce que montre la feuille de téléchargement du navigateur. */
sealed interface DownloadSheetState {
    data object Hidden : DownloadSheetState

    /** La page a donné sa liste de fichiers : le serveur est interrogé (taille et qualité de chaque version). */
    data class Analyzing(val request: DownloadRequest) : DownloadSheetState

    data class Ready(val request: DownloadRequest, val files: List<AnalyzedFile>) : DownloadSheetState

    /** Rien à proposer : le texte explique pourquoi. */
    data class Message(@StringRes val text: Int) : DownloadSheetState
}

/**
 * Déroulement d'une demande de téléchargement dans le navigateur : la page envoie sa liste, la feuille s'ouvre tout de
 * suite avec le titre et la miniature, puis les qualités disponibles apparaissent dès que le serveur a répondu.
 * Une nouvelle demande remplace la précédente. Rien n'est téléchargé tant que la personne n'a pas appuyé sur le bouton.
 */
@Stable
class DownloadFlow(
    private val scope: CoroutineScope,
    private val cookieFor: (String) -> String?
) {
    var state by mutableStateOf<DownloadSheetState>(DownloadSheetState.Hidden)
        private set

    /** User-Agent du navigateur au moment de la demande : le téléchargement utilise le même. */
    var userAgent: String = ""
        private set

    private var job: Job? = null

    fun show(parse: RequestParse, userAgent: String) {
        when (parse) {
            is RequestParse.Ready -> {
                job?.cancel()
                this.userAgent = userAgent
                val request = parse.request
                state = DownloadSheetState.Analyzing(request)
                job = scope.launch {
                    try {
                        val files = DownloadAnalyzer.analyze(request, userAgent, cookieFor)
                        state = if (files.isEmpty()) {
                            DownloadSheetState.Message(R.string.download_none_found)
                        } else {
                            DownloadSheetState.Ready(request, files)
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        // Une erreur inattendue ne doit pas laisser la feuille bloquée indéfiniment sur « Analyse… ».
                        state = DownloadSheetState.Message(R.string.download_analysis_failed)
                    }
                }
            }
            is RequestParse.Unsupported -> {
                job?.cancel()
                job = null
                state = DownloadSheetState.Message(messageFor(parse.reason))
            }
            // Une page peut envoyer un message incomplet ou illisible : afficher une explication au lieu d'ignorer le toucher.
            RequestParse.Invalid -> {
                job?.cancel()
                job = null
                state = DownloadSheetState.Message(R.string.download_invalid_request)
            }
        }
    }

    fun dismiss() {
        job?.cancel()
        job = null
        state = DownloadSheetState.Hidden
    }

    @StringRes
    private fun messageFor(reason: UnsupportedReason): Int = when (reason) {
        UnsupportedReason.STREAM -> R.string.download_unsupported_stream
        UnsupportedReason.PROTECTED -> R.string.download_unsupported_protected
        UnsupportedReason.YOUTUBE -> R.string.download_unsupported_youtube
        UnsupportedReason.NOTHING -> R.string.download_unsupported_nothing
    }
}
