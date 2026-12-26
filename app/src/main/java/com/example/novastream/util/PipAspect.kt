package com.example.novastream.util

/** Proportions de la petite fenêtre flottante (image dans l'image) : largeur et hauteur, sans unité. */
data class PipAspect(val width: Int, val height: Int)

/** Proportions utilisées tant que la taille de la vidéo n'est pas connue. */
val PIP_DEFAULT_ASPECT = PipAspect(16, 9)

// Android refuse les proportions plus larges que 2,39:1 ou plus hautes que 1:2,39 (exception à l'exécution).
// On reste un peu en deçà de ces limites pour qu'un arrondi ne les dépasse jamais.
private const val PIP_MAX_RATIO = 2.38
private const val PIP_MIN_RATIO = 0.42

/**
 * Proportions de la petite fenêtre pour une vidéo de [videoWidth] × [videoHeight] pixels, dont les pixels ne sont pas
 * forcément carrés ([pixelRatio], 1 dans presque tous les cas). La fenêtre est horizontale pour une vidéo horizontale,
 * verticale pour une vidéo verticale ; les formats extrêmes sont ramenés à la limite acceptée par Android.
 */
fun pipAspectFor(videoWidth: Int, videoHeight: Int, pixelRatio: Float = 1f): PipAspect {
    if (videoWidth <= 0 || videoHeight <= 0) return PIP_DEFAULT_ASPECT
    val ratioOfPixels = if (pixelRatio.isFinite() && pixelRatio > 0f) pixelRatio.toDouble() else 1.0
    val width = videoWidth * ratioOfPixels
    val ratio = width / videoHeight
    return when {
        ratio >= PIP_MAX_RATIO -> PipAspect(238, 100)
        ratio <= PIP_MIN_RATIO -> PipAspect(42, 100)
        else -> reduced((width * 100).toInt().coerceAtLeast(1), videoHeight * 100)
    }
}

private fun reduced(width: Int, height: Int): PipAspect {
    var a = width
    var b = height
    while (b != 0) {
        val rest = a % b
        a = b
        b = rest
    }
    return PipAspect(width / a, height / a)
}
