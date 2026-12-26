package com.example.novastream.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GuessGameTest {

    @Test
    fun bonneReponse() {
        assertEquals(GuessResult.CORRECT, evaluateGuess(7, 7))
    }

    @Test
    fun tropPetitEtTropGrand() {
        assertEquals(GuessResult.TOO_LOW, evaluateGuess(7, 3))
        assertEquals(GuessResult.TOO_HIGH, evaluateGuess(7, 12))
    }

    @Test
    fun propositionsInvalidesNeComptentPas() {
        assertEquals(GuessResult.INVALID, evaluateGuess(7, null))
        assertEquals(GuessResult.INVALID, evaluateGuess(7, 0))
        assertEquals(GuessResult.INVALID, evaluateGuess(7, GUESS_MAX + 1))
    }

    @Test
    fun laLimiteHauteEstAcceptee() {
        assertEquals(GuessResult.TOO_HIGH, evaluateGuess(7, GUESS_MAX))
    }

    @Test
    fun leNombreSecretResteDansLaPlage() {
        val draws = List(1000) { newSecret(random = Random(it)) }
        assertTrue(draws.all { it in 1..GUESS_MAX })
        assertTrue("le minimum doit pouvoir sortir", 1 in draws)
        assertTrue("le maximum doit pouvoir sortir", GUESS_MAX in draws)
    }
}
