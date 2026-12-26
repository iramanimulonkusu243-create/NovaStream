package com.example.novastream.util

import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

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

/** Comme [formatViews] sans la décimale nulle : « 149 k » et non « 149,0 k » (nombre de « J'aime »). */
fun formatCount(value: Long, locale: Locale = Locale.getDefault()): String =
    formatViews(value, locale).replace(Regex("[.,]0 "), " ")

/** Unité de l'âge d'une vidéo : l'interface choisit le texte (« il y a 3 jours »…) dans les ressources. */
enum class AgeUnit { NOW, MINUTES, HOURS, DAYS, WEEKS, MONTHS, YEARS }

data class VideoAge(val unit: AgeUnit, val count: Int)

private val ISO_INSTANT =
    Regex("""^(\d{4})-(\d{2})-(\d{2})T(\d{2}):(\d{2}):(\d{2})(?:\.\d+)?(Z|[+-]\d{2}:\d{2})$""")

/** Date ISO 8601 (2026-01-02T03:04:05Z, avec ou sans fraction de seconde ou décalage) en millisecondes ; null si illisible. */
fun parseIsoInstantMillis(value: String): Long? {
    val match = ISO_INSTANT.matchEntire(value.trim()) ?: return null
    val (year, month, day, hour, minute, second, zone) = match.destructured
    val calendar = GregorianCalendar(TimeZone.getTimeZone("UTC"))
    calendar.isLenient = false
    calendar.clear()
    calendar.set(year.toInt(), month.toInt() - 1, day.toInt(), hour.toInt(), minute.toInt(), second.toInt())
    val utcMillis = try {
        calendar.timeInMillis
    } catch (invalid: IllegalArgumentException) {
        return null // 2026-02-30, 25 h…
    }
    val offsetMinutes = if (zone == "Z") {
        0
    } else {
        val sign = if (zone.startsWith("-")) -1 else 1
        sign * (zone.substring(1, 3).toInt() * 60 + zone.substring(4, 6).toInt())
    }
    return utcMillis - offsetMinutes * 60_000L
}

/** Âge d'une vidéo, arrondi à l'unité inférieure comme sur YouTube ; null si la date est illisible. */
fun videoAge(publishedAt: String, nowMillis: Long = System.currentTimeMillis()): VideoAge? {
    val published = parseIsoInstantMillis(publishedAt) ?: return null
    val minutes = (nowMillis - published).coerceAtLeast(0L) / 60_000L
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> VideoAge(AgeUnit.NOW, 0)
        hours < 1 -> VideoAge(AgeUnit.MINUTES, minutes.toInt())
        days < 1 -> VideoAge(AgeUnit.HOURS, hours.toInt())
        days < 7 -> VideoAge(AgeUnit.DAYS, days.toInt())
        days < 30 -> VideoAge(AgeUnit.WEEKS, (days / 7).toInt())
        days < 365 -> VideoAge(AgeUnit.MONTHS, (days / 30).toInt())
        else -> VideoAge(AgeUnit.YEARS, (days / 365).toInt())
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

private val PLAYLIST_ID = Regex("^[A-Za-z0-9_-]{12,64}$")

/** Un identifiant de liste de lecture : 12 à 64 caractères [A-Za-z0-9_-] (13 pour un « Mix », 34 pour une liste classique). */
fun isValidPlaylistId(value: String): Boolean = PLAYLIST_ID.matches(value)
