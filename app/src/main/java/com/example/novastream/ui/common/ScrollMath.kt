package com.example.novastream.ui.common

/**
 * Nouveau décalage d'un en-tête de hauteur [height] (en pixels) quand le doigt se déplace de [delta] (négatif : vers le
 * haut, l'en-tête se replie ; positif : il se déplie), de sorte que le décalage reste entre `-height` et 0.
 */
fun nextOffset(current: Float, delta: Float, height: Float): Float =
    (current + delta).coerceIn(-height, 0f)

/** Un centimètre (en pixels, [pixels]) converti en dp pour une densité [density], borné à 56–96 dp. */
fun centimeterInDp(pixels: Float, density: Float): Float =
    if (density <= 0f || pixels <= 0f) 64f else (pixels / density).coerceIn(56f, 96f)
