package com.example.novastream.download

/** Sous-dossier de NovaStream dans chaque dossier public du téléphone. */
const val SAVE_SUBFOLDER = "NovaStream"

/**
 * Où NovaStream enregistre un téléchargement. [publicDir] est le nom du dossier public d'Android (Download, Movies,
 * Music, Pictures, Documents) ; le fichier va dans son sous-dossier « NovaStream ». Pas besoin d'autorisation spéciale
 * sur Android 10 et plus : c'est le gestionnaire de téléchargements d'Android qui écrit le fichier.
 */
enum class SaveFolder(val id: String, val publicDir: String) {
    DOWNLOADS("downloads", "Download"),
    MOVIES("movies", "Movies"),
    MUSIC("music", "Music"),
    PICTURES("pictures", "Pictures"),
    DOCUMENTS("documents", "Documents");

    companion object {
        fun fromId(id: String?): SaveFolder? = entries.firstOrNull { it.id == id }

        /** Les dossiers qui ont un sens pour ce type de fichier (Téléchargements d'abord, c'est le choix par défaut). */
        fun optionsFor(kind: FileKind): List<SaveFolder> = when (kind) {
            FileKind.VIDEO -> listOf(DOWNLOADS, MOVIES)
            FileKind.AUDIO -> listOf(DOWNLOADS, MUSIC)
            FileKind.IMAGE -> listOf(DOWNLOADS, PICTURES)
            FileKind.DOCUMENT -> listOf(DOWNLOADS, DOCUMENTS)
            FileKind.ARCHIVE, FileKind.APP, FileKind.OTHER -> listOf(DOWNLOADS)
        }
    }
}
