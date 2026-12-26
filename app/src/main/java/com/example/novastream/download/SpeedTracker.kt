package com.example.novastream.download

import java.util.Locale

// Fonctions pures (sans dépendance Android) : elles sont couvertes par des tests unitaires.

/**
 * Vitesse de chaque téléchargement en cours, déduite des relevés successifs du gestionnaire de téléchargements
 * (Android ne donne que le nombre d'octets reçus). La vitesse est lissée pour ne pas sauter à chaque relevé.
 */
class SpeedTracker {
    private class Sample(var bytes: Long, var timeMs: Long, var speed: Double)

    private val samples = HashMap<Long, Sample>()

    /**
     * Prend un relevé : [received] associe le numéro de chaque téléchargement actif aux octets déjà reçus.
     * Retourne la vitesse lissée en octets par seconde (0 tant qu'elle n'est pas connue) ; les téléchargements qui
     * ne sont plus dans [received] sont oubliés.
     */
    fun observe(received: Map<Long, Long>, nowMs: Long): Map<Long, Long> {
        samples.keys.retainAll(received.keys)
        val speeds = HashMap<Long, Long>()
        for ((id, bytes) in received) {
            val previous = samples[id]
            if (previous == null) {
                samples[id] = Sample(bytes, nowMs, 0.0)
                speeds[id] = 0L
                continue
            }
            val elapsed = nowMs - previous.timeMs
            if (elapsed <= 0L) {
                speeds[id] = previous.speed.toLong()
                continue
            }
            val gained = bytes - previous.bytes
            if (gained < 0L) {
                // Le téléchargement a recommencé : on repart de zéro.
                previous.speed = 0.0
            } else {
                val instant = gained * 1000.0 / elapsed
                previous.speed = if (previous.speed <= 0.0) instant else previous.speed * 0.6 + instant * 0.4
            }
            previous.bytes = bytes
            previous.timeMs = nowMs
            speeds[id] = previous.speed.toLong()
        }
        return speeds
    }
}

/** Secondes restantes pour [remainingBytes] à [bytesPerSecond] ; null si la vitesse ou la taille restante est inconnue. */
fun etaSeconds(remainingBytes: Long, bytesPerSecond: Long): Long? {
    if (remainingBytes <= 0L || bytesPerSecond <= 0L) return null
    return (remainingBytes + bytesPerSecond - 1) / bytesPerSecond
}

/** Durée restante en « 00:04 » (minutes:secondes) ou « 1:02:03 » (avec heures). */
fun formatEta(seconds: Long): String {
    val total = seconds.coerceAtLeast(0L)
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val rest = total % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, rest)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, rest)
    }
}
