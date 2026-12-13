package com.example.novastream.util

import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/** Horloge « m:ss » ou « h:mm:ss ». Zéro est autorisé. */
fun formatClock(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0L)
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val remaining = seconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, remaining)
    } else {
        String.format(Locale.ROOT, "%d:%02d", minutes, remaining)
    }
}

/** Durée d'une vidéo YouTube ; « --:-- » quand elle est inconnue (direct, API sans durée). */
fun formatDuration(seconds: Long): String = if (seconds <= 0) "--:--" else formatClock(seconds)

/** Nombre de vues abrégé : 999, 1,2 k, 3,4 M, 1,0 Md. */
fun formatViews(value: Long, locale: Locale = Locale.getDefault()): String {
    fun scaled(divisor: Double, suffix: String) = String.format(locale, "%.1f %s", value / divisor, suffix)
    return when {
        value >= 999_950_000L -> scaled(1_000_000_000.0, "Md")
        value >= 999_950L -> scaled(1_000_000.0, "M")
        value >= 1_000L -> scaled(1_000.0, "k")
        else -> value.toString()
    }
}

/** En dessous de ce seuil, on ne propose pas de reprendre la lecture. */
const val RESUME_MIN_MS = 5_000L

private const val RESUME_END_PERCENT = 95

/**
 * Libellé « Reprendre à 12:34 », ou null s'il n'y a rien à reprendre
 * (début de vidéo, ou vidéo presque terminée : on repart alors de zéro).
 */
fun resumeLabel(positionMs: Long, durationMs: Long): String? {
    if (positionMs < RESUME_MIN_MS) return null
    if (durationMs > 0 && positionMs >= durationMs * RESUME_END_PERCENT / 100) return null
    return formatClock(positionMs / 1000)
}

/** Position de départ de la lecture : la position enregistrée, ou 0 si la vidéo était presque finie. */
fun startPositionFor(positionMs: Long, durationMs: Long): Long =
    if (resumeLabel(positionMs, durationMs) == null) 0L else positionMs

private val VIDEO_ID = Regex("^[A-Za-z0-9_-]{11}$")

/** Un identifiant de vidéo YouTube fait toujours 11 caractères [A-Za-z0-9_-]. */
fun isValidVideoId(value: String): Boolean = VIDEO_ID.matches(value)
