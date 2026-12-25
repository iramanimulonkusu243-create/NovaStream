package com.example.novastream.download

/** Sous-dossier de NovaStream dans chaque dossier public du téléphone. */
const val SAVE_SUBFOLDER = "NovaStream"

/**
 * Première version d'Android (10, API 29) où le gestionnaire de téléchargements n'écrit plus, sans autorisation de stockage,
 * que dans les dossiers de l'application et dans Téléchargements. Demander Films, Musique, Images ou Documents à ce
 * gestionnaire y est refusé (« Unsupported path »), même avec un sous-dossier NovaStream.
 */
const val DOWNLOADS_ONLY_FROM_SDK = 29

/**
 * Où NovaStream enregistre un téléchargement. [publicDir] est le nom du dossier public d'Android (Download, Movies,
 * Music, Pictures, Documents) ; le fichier va dans son sous-dossier « NovaStream ». C'est le gestionnaire de
 * téléchargements d'Android qui écrit le fichier : sur Android 9 et moins il demande l'autorisation de stockage (voir
 * [AuthorizedDownload.needsLegacyStoragePermission]), sur Android 10 et plus il n'accepte que Téléchargements (voir
 * [optionsFor]).
 */
enum class SaveFolder(val id: String, val publicDir: String) {
    DOWNLOADS("downloads", "Download"),
    MOVIES("movies", "Movies"),
    MUSIC("music", "Music"),
    PICTURES("pictures", "Pictures"),
    DOCUMENTS("documents", "Documents");

    companion object {
        fun fromId(id: String?): SaveFolder? = entries.firstOrNull { it.id == id }

        /**
         * Les dossiers où ce type de fichier peut être enregistré sur ce téléphone ([sdkInt] : version d'Android, `Build.VERSION.SDK_INT`),
         * Téléchargements d'abord : c'est le choix par défaut. Dès Android 10, Téléchargements est le seul accepté par le gestionnaire
         * de téléchargements : un choix unique est alors proposé, jamais un dossier qui ferait échouer le téléchargement.
         */
        fun optionsFor(kind: FileKind, sdkInt: Int): List<SaveFolder> {
            if (sdkInt >= DOWNLOADS_ONLY_FROM_SDK) return listOf(DOWNLOADS)
            return when (kind) {
                FileKind.VIDEO -> listOf(DOWNLOADS, MOVIES)
                FileKind.AUDIO -> listOf(DOWNLOADS, MUSIC)
                FileKind.IMAGE -> listOf(DOWNLOADS, PICTURES)
                FileKind.DOCUMENT -> listOf(DOWNLOADS, DOCUMENTS)
                FileKind.ARCHIVE, FileKind.APP, FileKind.OTHER -> listOf(DOWNLOADS)
            }
        }

        /**
         * Le dossier à utiliser : [saved] (celui choisi la dernière fois) s'il est encore permis pour ce type de fichier sur ce
         * téléphone, sinon Téléchargements. Un choix enregistré avant une mise à jour d'Android est ainsi toujours corrigé.
         */
        fun usable(saved: SaveFolder?, kind: FileKind, sdkInt: Int): SaveFolder =
            saved?.takeIf { it in optionsFor(kind, sdkInt) } ?: DOWNLOADS
    }
}
