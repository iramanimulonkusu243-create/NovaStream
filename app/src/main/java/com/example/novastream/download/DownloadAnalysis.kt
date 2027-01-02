package com.example.novastream.download

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/** Une version de fichier après vérification auprès du serveur : ce que la feuille de téléchargement affiche. */
data class AnalyzedFile(
    val source: DownloadSource,
    /** Adresse finale, après les redirections éventuelles (c'est elle qui est téléchargée). */
    val url: String,
    /** Taille en octets ; -1 quand le serveur ne l'indique pas. */
    val sizeBytes: Long,
    /** Type MIME connu (annoncé par le serveur, sinon par la page) ; vide s'il est inconnu. */
    val mimeType: String,
    val kind: FileKind,
    /** Extension du fichier, sans point ; vide si inconnue. */
    val extension: String,
    /** Qualité affichée (« 720P HD », « 1200 px »), vide si elle n'a pas de sens. */
    val quality: String,
    /** Vrai si le serveur a répondu (sinon la taille est inconnue mais le téléchargement reste possible). */
    val checked: Boolean,
    /** Son dans un fichier séparé, à réunir avec l'image (Facebook, Instagram). */
    val audioUrl: String? = null
)

/** Position d'une famille de fichiers dans la feuille : Musique, Vidéos, Images, puis le reste. */
fun sectionOrder(kind: FileKind): Int = when (kind) {
    FileKind.AUDIO -> 0
    FileKind.VIDEO -> 1
    FileKind.IMAGE -> 2
    else -> 3
}

/**
 * Les versions dans l'ordre de la feuille : par section, puis de la plus basse à la plus haute qualité, puis de la plus
 * petite à la plus grande taille ; l'ordre de la page est gardé quand rien ne départage. Sans doublon d'adresse.
 */
fun sortedForSheet(files: List<AnalyzedFile>): List<AnalyzedFile> =
    files.distinctBy { it.url }
        .withIndex()
        .sortedWith(
            compareBy<IndexedValue<AnalyzedFile>>(
                { sectionOrder(it.value.kind) },
                { qualityOrder(it.value.quality).let { height -> if (height > 0) height else Int.MAX_VALUE } },
                { if (it.value.sizeBytes > 0L) it.value.sizeBytes else Long.MAX_VALUE },
                { it.index }
            )
        )
        .map { it.value }

/** Vrai quand la feuille doit ajouter la qualité au nom du fichier : plusieurs versions du même contenu sont proposées. */
fun shouldAddQualityToName(files: List<AnalyzedFile>, chosen: AnalyzedFile): Boolean =
    chosen.quality.isNotBlank() && files.count { it.kind == chosen.kind } > 1

/** Texte d'une ligne de la feuille : « 720P HD (MP4) », « 128 kbps (MP3) », « 1200 px (JPG) », ou seulement « PDF » ; vide si rien n'est connu. */
fun rowLabel(file: AnalyzedFile): String {
    val extension = file.extension.uppercase(java.util.Locale.ROOT)
    return when {
        file.quality.isNotBlank() && extension.isNotEmpty() -> "${file.quality} ($extension)"
        file.quality.isNotBlank() -> file.quality
        else -> extension
    }
}

/**
 * La version cochée à l'ouverture de la feuille : pour une vidéo, la plus haute qualité jusqu'à 720P (assez nette
 * sans peser lourd), sinon la plus basse ; sans vidéo, le premier son ; sans son, l'image la plus lourde ; sinon la première.
 */
fun defaultSelection(files: List<AnalyzedFile>): AnalyzedFile? {
    if (files.isEmpty()) return null
    val videos = files.filter { it.kind == FileKind.VIDEO }
    if (videos.isNotEmpty()) {
        val known = videos.filter { qualityOrder(it.quality) > 0 }
        val comfortable = known.filter { qualityOrder(it.quality) <= 720 }
        return comfortable.maxByOrNull { qualityOrder(it.quality) }
            ?: known.minByOrNull { qualityOrder(it.quality) }
            ?: videos.first()
    }
    files.firstOrNull { it.kind == FileKind.AUDIO }?.let { return it }
    val images = files.filter { it.kind == FileKind.IMAGE }
    if (images.isNotEmpty()) return images.maxByOrNull { it.sizeBytes } ?: images.first()
    return files.first()
}
