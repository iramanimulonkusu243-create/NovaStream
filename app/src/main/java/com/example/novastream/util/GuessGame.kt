package com.example.novastream.util

import kotlin.random.Random

/** Plus grand nombre possible du mini-jeu. */
const val GUESS_MAX = 20

enum class GuessResult { INVALID, TOO_LOW, TOO_HIGH, CORRECT }

/** TOO_LOW : le nombre proposé est trop petit (le secret est plus grand). */
fun evaluateGuess(secret: Int, guess: Int?, max: Int = GUESS_MAX): GuessResult = when {
    guess == null || guess !in 1..max -> GuessResult.INVALID
    guess == secret -> GuessResult.CORRECT
    guess < secret -> GuessResult.TOO_LOW
    else -> GuessResult.TOO_HIGH
}

/** Nouveau nombre secret entre 1 et max (inclus). */
fun newSecret(max: Int = GUESS_MAX, random: Random = Random.Default): Int = random.nextInt(1, max + 1)
