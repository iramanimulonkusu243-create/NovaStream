package com.example.novastream.ui.common

import android.util.TypedValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Un centimètre mesuré sur l'écran du téléphone, converti en dp : la taille physique d'un dp varie d'un téléphone à
 * l'autre, alors qu'un centimètre doit rester un centimètre. Une valeur aberrante (téléphone qui annonce une mauvaise
 * densité de pixels) est ramenée entre 56 et 96 dp, soit autour de 0,9 à 1,5 cm sur un téléphone ordinaire.
 */
@Composable
fun oneCentimeter(): Dp {
    val metrics = LocalContext.current.resources.displayMetrics
    val density = LocalDensity.current.density
    return remember(metrics.xdpi, density) {
        val pixels = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_MM, 10f, metrics)
        centimeterInDp(pixels, density).dp
    }
}
