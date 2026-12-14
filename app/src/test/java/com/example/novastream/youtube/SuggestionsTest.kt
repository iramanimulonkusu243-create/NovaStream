package com.example.novastream.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionsTest {

    private fun video(id: String) = youTubePlaceholder(id).copy(title = "Vidéo $id")

    @Test
    fun laVideoEnCoursNEstJamaisProposee() {
        val pool = listOf(video("aaaaaaaaaaa"), video("bbbbbbbbbbb"), video("ccccccccccc"))
        val suggestions = suggestionsFor(pool[1], pool)
        assertEquals(listOf("aaaaaaaaaaa", "ccccccccccc"), suggestions.map { it.id })
    }

    @Test
    fun lOrdreDeLaListeEstConserve() {
        val pool = listOf("ccccccccccc", "aaaaaaaaaaa", "bbbbbbbbbbb", "ddddddddddd").map(::video)
        assertEquals(
            listOf("ccccccccccc", "bbbbbbbbbbb", "ddddddddddd"),
            suggestionsFor(video("aaaaaaaaaaa"), pool).map { it.id }
        )
    }

    @Test
    fun lesDoublonsSontRetires() {
        val pool = listOf("aaaaaaaaaaa", "bbbbbbbbbbb", "bbbbbbbbbbb", "ccccccccccc", "ccccccccccc").map(::video)
        assertEquals(
            listOf("bbbbbbbbbbb", "ccccccccccc"),
            suggestionsFor(video("aaaaaaaaaaa"), pool).map { it.id }
        )
    }

    @Test
    fun uneListeVideOuReduiteALaVideoEnCoursNeDonneRien() {
        val current = video("aaaaaaaaaaa")
        assertTrue(suggestionsFor(current, emptyList()).isEmpty())
        assertTrue(suggestionsFor(current, listOf(current, current)).isEmpty())
    }

    @Test
    fun uneVideoOuverteSansDetailsFonctionneAussi() {
        // Vidéo enregistrée dont les détails ne sont pas encore chargés : seul son identifiant compte.
        val pool = listOf(video("aaaaaaaaaaa"), video("bbbbbbbbbbb"))
        assertEquals(listOf("bbbbbbbbbbb"), suggestionsFor(youTubePlaceholder("aaaaaaaaaaa"), pool).map { it.id })
    }
}
