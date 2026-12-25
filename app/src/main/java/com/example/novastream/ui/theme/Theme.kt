package com.example.novastream.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Thème clair et thème sombre : par défaut celui du téléphone, sinon au choix de l'utilisateur (voir data/ThemeMode.kt).
// Tous les écrans utilisent MaterialTheme.colorScheme : plus de couleurs fixes, donc plus de texte blanc sur fond blanc.

private val LightColors = lightColorScheme(
    primary = Color(0xFFD92D3A),
    onPrimary = Color.White,
    secondary = Color(0xFF2F6FDB),
    onSecondary = Color.White,
    background = Color(0xFFF4F4F6),
    onBackground = Color(0xFF202027),
    surface = Color.White,
    onSurface = Color(0xFF202027),
    surfaceVariant = Color(0xFFE9ECF3),
    onSurfaceVariant = Color(0xFF55555F),
    outline = Color(0xFF8A8A94),
    error = Color(0xFFB3261E),
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFF6B75),
    onPrimary = Color(0xFF3A0008),
    secondary = Color(0xFF7DB0FF),
    onSecondary = Color(0xFF00255A),
    background = Color(0xFF101014),
    onBackground = Color(0xFFEDEDF2),
    surface = Color(0xFF1B1B21),
    onSurface = Color(0xFFEDEDF2),
    surfaceVariant = Color(0xFF2A2A33),
    onSurfaceVariant = Color(0xFFB4B4C0),
    outline = Color(0xFF8A8A94),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

/** Couleur des étoiles « favori ». */
val FavoriteColor = Color(0xFFE0A52B)

/**
 * Rouge profond des boutons ronds d'action rapide (« revenir en haut », « télécharger »). Le même dans les thèmes clair et
 * sombre : le texte et l'icône y sont toujours blancs. Le script de téléchargement des pages web utilise la même valeur
 * (`#B71C1C`, voir DownloadScript.kt).
 */
val NovaDeepRed = Color(0xFFB71C1C)

/** [darkTheme] vient du réglage de l'application ([com.example.novastream.data.ThemeMode.isDark]), qui suit le téléphone par défaut. */
@Composable
fun NovaTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
