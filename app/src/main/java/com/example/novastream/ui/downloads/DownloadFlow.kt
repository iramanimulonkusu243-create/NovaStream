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
import com.example.novastream.download.HlsJobs
import com.example.novastream.download.MediaTrackInfo
import com.example.novastream.download.downloadReport
import com.example.novastream.download.FileKind
import com.example.novastream.download.MetaChoice
import com.example.novastream.download.MetaProbe
import com.example.novastream.download.chooseMetaVideo
import com.example.novastream.download.displayQuality
import com.example.novastream.download.isMetaPage
import com.example.novastream.download.RequestParse
import com.example.novastream.download.UnsupportedReason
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

    /** Texte du diagnostic de la dernière demande (bouton « Copier le diagnostic »). */
    var report: String = ""
        private set

    private var lastTracks: List<MediaTrackInfo> = emptyList()

    private var job: Job? = null

    fun show(parse: RequestParse, userAgent: String) {
        when (parse) {
            is RequestParse.Ready -> {
                job?.cancel()
                this.userAgent = userAgent
                val request = parse.request
                lastTracks = emptyList()
                report = buildReport(request, "analyse en cours")
                state = DownloadSheetState.Analyzing(request)
                job = scope.launch {
                    val meta = isMetaPage(request.pageUrl) && request.sources.any { it.kind == FileKind.VIDEO }
                    val files = if (meta) metaFiles(request, userAgent) else DownloadAnalyzer.analyze(request, userAgent, cookieFor)
                    report = buildReport(request, when {
                        files.isNotEmpty() -> files.size.toString() + " version(s) proposée(s)" +
                            if (files.any { it.audioUrl != null }) ", image et son à réunir" else ""
                        meta -> "vidéo non reconnue avec certitude"
                        else -> "aucun fichier"
                    })
                    state = if (files.isEmpty() && meta) {
                        DownloadSheetState.Message(R.string.download_meta_unsure)
                    } else if (files.isEmpty()) {
                        DownloadSheetState.Message(R.string.download_none_found)
                    } else {
                        DownloadSheetState.Ready(request, files)
                    }
                }
            }
            is RequestParse.Unsupported -> {
                job?.cancel()
                report = downloadReport("", 0L, emptyList(), emptyList(), "refusé : " + parse.reason.name, HlsJobs.lastError)
                state = DownloadSheetState.Message(messageFor(parse.reason))
            }
            // Message illisible : rien n'est montré (une page peut envoyer n'importe quoi).
            RequestParse.Invalid -> Unit
        }
    }

    // Facebook et Instagram : la vidéo touchée est reconnue à sa durée ; image et son séparés seront réunis.
    private suspend fun metaFiles(request: DownloadRequest, userAgent: String): List<AnalyzedFile> {
        val tracks = MetaProbe.inspect(request.sources.map { it.url }, request.pageUrl, userAgent)
        lastTracks = tracks
        val choice = chooseMetaVideo(tracks, request.durationSeconds)
        val (video, audio) = when (choice) {
            is MetaChoice.Complete -> choice.file to null
            is MetaChoice.Pair -> choice.video to choice.audio.url
            MetaChoice.Unsure -> return emptyList()
        }
        val source = request.sources.first { it.url == video.url }
        return listOf(
            AnalyzedFile(
                source = source,
                url = video.url,
                sizeBytes = -1L,
                mimeType = "video/mp4",
                kind = FileKind.VIDEO,
                extension = "mp4",
                quality = displayQuality(FileKind.VIDEO, if (video.height > 0) "${video.height}p" else "", video.url),
                checked = true,
                audioUrl = audio
            )
        )
    }

    private fun buildReport(request: DownloadRequest, result: String): String = downloadReport(
        request.pageUrl, request.durationSeconds, request.sources.map { it.url }, lastTracks, result, HlsJobs.lastError
    )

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
