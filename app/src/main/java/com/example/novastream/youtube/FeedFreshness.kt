package com.example.novastream.youtube

/**
 * Les vidéos de l'accueil se renouvellent toutes les heures : une liste plus récente est réutilisée sans appeler le
 * réseau (moins de données, moins de quota YouTube), une liste plus ancienne est actualisée.
 */
const val FEED_MAX_AGE_MS = HOUR_MS

/** Vrai quand une liste enregistrée à [savedAtMillis] doit être actualisée à l'instant [nowMillis]. */
fun isStale(savedAtMillis: Long, nowMillis: Long, maxAgeMs: Long = FEED_MAX_AGE_MS): Boolean =
    savedAtMillis <= 0L || nowMillis < savedAtMillis || nowMillis - savedAtMillis >= maxAgeMs
