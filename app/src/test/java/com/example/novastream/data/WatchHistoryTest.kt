package com.example.novastream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHistoryTest {
    private fun id(n: Int) = "video" + n.toString().padStart(6, '0')

    @Test
    fun laDerniereVideoOuverteEstEnTete() {
        val history = addToWatchHistory(listOf(WatchEntry("dQw4w9WgXcQ", 1L)), "9bZkp7q19f0", now = 2L)
        assertEquals(listOf("9bZkp7q19f0", "dQw4w9WgXcQ"), history.map { it.videoId })
        assertEquals(2L, history.first().watchedAt)
    }

    @Test
    fun uneVideoDejaVueRemonteEnTeteSansDoublon() {
        val history = listOf(WatchEntry("aaaaaaaaaaa", 3L), WatchEntry("bbbbbbbbbbb", 2L), WatchEntry("ccccccccccc", 1L))
        val updated = addToWatchHistory(history, "ccccccccccc", now = 9L)
        assertEquals(listOf("ccccccccccc", "aaaaaaaaaaa", "bbbbbbbbbbb"), updated.map { it.videoId })
        assertEquals(9L, updated.first().watchedAt)
    }

    @Test
    fun unIdentifiantInvalideEstIgnore() {
        val history = listOf(WatchEntry("aaaaaaaaaaa", 1L))
        assertEquals(history, addToWatchHistory(history, "", now = 2L))
        assertEquals(history, addToWatchHistory(history, "trop-court", now = 2L))
        assertEquals(history, addToWatchHistory(history, "caractere\$\$", now = 2L))
        assertEquals(history, addToWatchHistory(history, "a".repeat(12), now = 2L))
    }

    @Test
    fun lHistoriqueEstBorneAuxCentDernieres() {
        var history = emptyList<WatchEntry>()
        for (n in 1..150) history = addToWatchHistory(history, id(n), now = n.toLong())
        assertEquals(MAX_WATCH_HISTORY, history.size)
        assertEquals(id(150), history.first().videoId)
        assertEquals(id(51), history.last().videoId)
        assertTrue(history.none { it.videoId == id(50) })
    }

    @Test
    fun onPeutRetirerUneVideo() {
        val history = listOf(WatchEntry("aaaaaaaaaaa", 2L), WatchEntry("bbbbbbbbbbb", 1L))
        assertEquals(listOf("bbbbbbbbbbb"), removeFromWatchHistory(history, "aaaaaaaaaaa").map { it.videoId })
        assertEquals(history, removeFromWatchHistory(history, "inconnue-xx"))
        assertTrue(removeFromWatchHistory(emptyList(), "aaaaaaaaaaa").isEmpty())
    }
}
