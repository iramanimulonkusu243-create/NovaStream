package com.example.novastream.ui.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Icône de l'onglet Shorts : une vidéo verticale (écran de téléphone aux coins arrondis, avec un triangle de lecture).
 * C'est un dessin propre à NovaStream : ce n'est pas le logo de YouTube Shorts, qui est une marque de YouTube.
 * Version « contour » (onglet non choisi) et version « pleine » (onglet choisi).
 */
val ShortsOutlinedIcon: ImageVector by lazy { verticalVideoIcon(filled = false) }
val ShortsFilledIcon: ImageVector by lazy { verticalVideoIcon(filled = true) }

private fun verticalVideoIcon(filled: Boolean): ImageVector =
    ImageVector.Builder(
        name = if (filled) "VerticalVideoFilled" else "VerticalVideoOutlined",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Règle pair-impair : une zone couverte par un nombre pair de formes reste vide.
        path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
            // Forme extérieure : rectangle vertical aux coins arrondis.
            moveTo(9.5f, 2f)
            lineTo(14.5f, 2f)
            quadTo(18f, 2f, 18f, 5.5f)
            lineTo(18f, 18.5f)
            quadTo(18f, 22f, 14.5f, 22f)
            lineTo(9.5f, 22f)
            quadTo(6f, 22f, 6f, 18.5f)
            lineTo(6f, 5.5f)
            quadTo(6f, 2f, 9.5f, 2f)
            close()
            if (!filled) {
                // Creux intérieur : ne laisse que le contour.
                moveTo(9.5f, 4f)
                lineTo(14.5f, 4f)
                quadTo(16f, 4f, 16f, 5.5f)
                lineTo(16f, 18.5f)
                quadTo(16f, 20f, 14.5f, 20f)
                lineTo(9.5f, 20f)
                quadTo(8f, 20f, 8f, 18.5f)
                lineTo(8f, 5.5f)
                quadTo(8f, 4f, 9.5f, 4f)
                close()
            }
            // Triangle de lecture : plein dans la version contour, évidé dans la version pleine.
            moveTo(10.5f, 8.5f)
            lineTo(10.5f, 15.5f)
            lineTo(15f, 12f)
            close()
        }
    }.build()
