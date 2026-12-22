package com.example.novastream.download

import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

private val DIMENSIONS = Regex("""(\d{3,4})\s*[x×X]\s*(\d{3,4})""")
private val HEIGHT_WITH_P = Regex("""(?<![0-9])(\d{3,4})\s*[pP](?![a-zA-Z0-9])""")
private val URL_HEIGHT = Regex("""[_\-./](\d{3,4})[pP](?![a-zA-Z0-9])""")
private val PIXELS = Regex("""(\d{2,5})\s*(?:px|w)\b""", RegexOption.IGNORE_CASE)
private val STANDARD_HEIGHTS = setOf(144, 240, 270, 360, 480, 540, 576, 720, 1080, 1440, 2160, 4320)

/** Hauteur en pixels (144, 360, 720, 1080…) devinée d'un libellé comme « 720p », « 1920x1080 », « HD » ou « 4K » ; 0 si inconnue. */
fun heightFromLabel(label: String): Int {
    val text = label.trim()
    if (text.isEmpty()) return 0
    DIMENSIONS.find(text)?.let { match ->
        val (first, second) = match.destructured
        return minOf(first.toInt(), second.toInt())
    }
    HEIGHT_WITH_P.find(text)?.let { return it.groupValues[1].toInt() }
    val upper = text.uppercase(Locale.ROOT)
    return when {
        upper == "4K" || upper == "UHD" || upper.contains("2160") -> 2160
        upper == "2K" || upper == "QHD" -> 1440
        upper == "FHD" || upper == "FULL HD" -> 1080
        upper == "HD" -> 720
        upper == "SD" -> 480
        else -> text.toIntOrNull()?.takeIf { it in STANDARD_HEIGHTS } ?: 0
    }
}

/** Hauteur annoncée dans une adresse de fichier (« …/film_720p.mp4 ») ; 0 si l'adresse n'en dit rien. */
fun heightFromUrl(url: String): Int {
    val path = url.substringBefore('?').substringBefore('#')
    return URL_HEIGHT.find(path)?.groupValues?.get(1)?.toIntOrNull() ?: 0
}

/** Étiquette d'une qualité vidéo : « 144P », « 480P », « 720P HD », « 1080P HD ». */
fun qualityLabel(height: Int): String = when {
    height <= 0 -> ""
    height >= 720 -> "${height}P HD"
    else -> "${height}P"
}

/**
 * Étiquette affichée pour une version d'un fichier. Vidéo : la qualité (« 720P HD ») d'après le libellé ou l'adresse ;
 * image : la largeur (« 1200 px ») ou le libellé tel quel (« Original ») ; autre : le libellé, raccourci. Vide si rien.
 */
fun displayQuality(kind: FileKind, label: String, url: String): String {
    val clean = label.trim().replace(Regex("""\s+"""), " ").take(24)
    return when (kind) {
        FileKind.VIDEO -> {
            val height = heightFromLabel(clean).takeIf { it > 0 } ?: heightFromUrl(url)
            if (height > 0) qualityLabel(height) else clean
        }
        FileKind.IMAGE -> PIXELS.find(clean)?.let { "${it.groupValues[1]} px" } ?: clean
        else -> clean
    }
}

/** Classement des versions d'une vidéo, de la plus basse à la plus haute qualité (comme sur la feuille de référence). */
fun qualityOrder(label: String): Int = heightFromLabel(label)

/**
 * Libellé d'un nombre d'octets en « 5,80 Mo » : utile quand Android n'est pas disponible (tests). L'interface utilise
 * `Formatter.formatShortFileSize`, qui suit la langue du téléphone.
 */
fun plainSize(bytes: Long, locale: Locale = Locale.FRANCE): String {
    if (bytes < 0) return ""
    val units = listOf("o", "ko", "Mo", "Go", "To")
    var value = bytes.toDouble()
    var index = 0
    while (value >= 1000.0 && index < units.lastIndex) {
        value /= 1000.0
        index++
    }
    return if (index == 0) "${bytes} o" else String.format(locale, "%.2f %s", value, units[index])
}
