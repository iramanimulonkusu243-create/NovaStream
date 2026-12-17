package com.example.novastream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchHistoryTest {
    @Test
    fun uneRechercheEstNettoyee() {
        assertEquals("darasa la saba", normalizeQuery("  darasa   la\tsaba \n"))
        assertEquals("", normalizeQuery("   "))
        assertEquals(200, normalizeQuery("a".repeat(500)).length)
    }

    @Test
    fun laDerniereRechercheEstEnTete() {
        assertEquals(listOf("big boss", "darasa la saba"), addToHistory(listOf("darasa la saba"), "big boss"))
    }

    @Test
    fun uneRechercheIdentiqueEstDeplaceeSansDoublonQuelleQueSoitLaCasse() {
        val history = listOf("big boss", "darasa la saba", "rebo")
        assertEquals(listOf("Darasa La Saba", "big boss", "rebo"), addToHistory(history, "Darasa  La Saba"))
    }

    @Test
    fun uneRechercheVideEstIgnoree() {
        val history = listOf("rebo")
        assertEquals(history, addToHistory(history, "   "))
        assertEquals(history, addToHistory(history, ""))
    }

    @Test
    fun lHistoriqueEstBorne() {
        var history = emptyList<String>()
        for (index in 1..30) history = addToHistory(history, "recherche $index")
        assertEquals(MAX_SEARCH_HISTORY, history.size)
        assertEquals("recherche 30", history.first())
        assertEquals("recherche 11", history.last())
        assertEquals(3, addToHistory(listOf("a", "b", "c"), "d", max = 3).size)
    }

    @Test
    fun onPeutSupprimerUneRechercheSansTenirCompteDeLaCasse() {
        assertEquals(listOf("rebo"), removeFromHistory(listOf("Big Boss", "rebo"), "big  boss"))
        assertEquals(listOf("rebo"), removeFromHistory(listOf("rebo"), "inconnue"))
        assertTrue(removeFromHistory(emptyList(), "x").isEmpty())
    }
}
