package com.example.novastream.download

// Fonctions pures : couvertes par des tests unitaires.

/** Adresse sans paramètres ni fragment (les jetons et signatures ne sortent jamais du téléphone). */
fun reportAddress(url: String): String = url.substringBefore('?').substringBefore('#').take(160)

/** Texte à copier quand un téléchargement ne donne pas le bon résultat. Aucun cookie, aucun jeton. */
fun downloadReport(
    pageUrl: String,
    durationSeconds: Long,
    candidates: List<String>,
    tracks: List<MediaTrackInfo>,
    result: String,
    lastError: String?
): String = buildString {
    appendLine("Diagnostic de téléchargement NovaStream")
    appendLine("Page : ${reportAddress(pageUrl)}")
    appendLine("Durée de la vidéo touchée : $durationSeconds s")
    appendLine("Fichiers candidats : ${candidates.size}")
    candidates.take(20).forEach { url ->
        val t = tracks.firstOrNull { it.url == url }
        val content = if (t == null) "" else
            " | image=${t.hasVideo} son=${t.hasAudio} h264=${t.h264} ${t.height}p ${t.durationMs / 1000.0} s"
        appendLine("- ${reportAddress(url)}$content")
    }
    appendLine("Résultat : $result")
    if (lastError != null) appendLine("Dernier échec : $lastError")
}
