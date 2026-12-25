package com.example.novastream.ui.common

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollMathTest {
    private val height = 200f

    @Test
    fun enDefilantVersLeBasLEnTeteSeReplieJusquAuBout() {
        assertEquals(-30f, nextOffset(0f, -30f, height), 0f)
        assertEquals(-80f, nextOffset(-30f, -50f, height), 0f)
        assertEquals(-200f, nextOffset(-150f, -500f, height), 0f)
    }

    @Test
    fun enRemontantLEnTeteSeDeplieMemeAuMilieuDeLaListe() {
        assertEquals(-120f, nextOffset(-200f, 80f, height), 0f)
        assertEquals(0f, nextOffset(-20f, 300f, height), 0f)
    }

    @Test
    fun lEnTeteDeplieResteDeplieQuandOnRemonte() {
        assertEquals(0f, nextOffset(0f, 40f, height), 0f)
    }

    @Test
    fun lEnTeteReplieResteRepliePendantQueLaListeDefile() {
        assertEquals(-200f, nextOffset(-200f, -75f, height), 0f)
    }

    @Test
    fun lAbsorptionEstExactementLeDeplacementDeLEnTete() {
        // Ce que l'en-tete absorbe (nouveau - ancien) est retire du geste : la liste ne recoit que le reste.
        val delta = -260f
        val absorbed = nextOffset(0f, delta, height) - 0f
        assertEquals(-200f, absorbed, 0f)
        assertEquals(-60f, delta - absorbed, 0f)
    }

    @Test
    fun unCentimetreVautEnviron63DpSurUnEcranOrdinaire() {
        // 160 dpi : 1 cm = 63 px, densité 1 -> 63 dp.
        assertEquals(63f, centimeterInDp(63f, 1f), 0.1f)
        // Pixel (densité 2,625, environ 428 dpi) : 1 cm = 168,5 px -> 64 dp.
        assertEquals(64.2f, centimeterInDp(168.5f, 2.625f), 0.1f)
    }

    @Test
    fun uneMesureAberranteEstRamenee() {
        assertEquals(96f, centimeterInDp(600f, 2f), 0f)
        assertEquals(56f, centimeterInDp(40f, 2f), 0f)
        assertEquals(64f, centimeterInDp(0f, 2f), 0f)
        assertEquals(64f, centimeterInDp(100f, 0f), 0f)
    }

    @Test
    fun lEspaceSousLesRaccourcisEstLesDeuxTiersDUnCentimetre() {
        assertEquals(2f / 3f, SHORTCUTS_GAP_OF_CENTIMETER, 1e-6f)
        // Écran ordinaire : 1 cm = 63 dp -> 42 dp ; Pixel : 64,2 dp -> 42,8 dp.
        assertEquals(42f, centimeterInDp(63f, 1f) * SHORTCUTS_GAP_OF_CENTIMETER, 0.1f)
        assertEquals(42.8f, centimeterInDp(168.5f, 2.625f) * SHORTCUTS_GAP_OF_CENTIMETER, 0.1f)
    }

    @Test
    fun lEspaceSousLesRaccourcisResteBorneMemeAvecUneMesureAberrante() {
        assertEquals(64f, centimeterInDp(600f, 2f) * SHORTCUTS_GAP_OF_CENTIMETER, 0.01f)
        assertEquals(37.33f, centimeterInDp(40f, 2f) * SHORTCUTS_GAP_OF_CENTIMETER, 0.01f)
        assertEquals(42.67f, centimeterInDp(0f, 2f) * SHORTCUTS_GAP_OF_CENTIMETER, 0.01f)
    }
}
