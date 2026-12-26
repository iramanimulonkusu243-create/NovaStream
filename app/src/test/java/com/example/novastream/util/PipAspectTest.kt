package com.example.novastream.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PipAspectTest {
    private fun ratio(aspect: PipAspect) = aspect.width.toDouble() / aspect.height

    @Test
    fun uneVideoHorizontaleDonneUneFenetreHorizontale() {
        assertEquals(PipAspect(16, 9), pipAspectFor(1920, 1080))
        assertEquals(PipAspect(4, 3), pipAspectFor(640, 480))
    }

    @Test
    fun uneVideoVerticaleDonneUneFenetreVerticale() {
        assertEquals(PipAspect(9, 16), pipAspectFor(1080, 1920))
        assertEquals(PipAspect(3, 4), pipAspectFor(720, 960))
    }

    @Test
    fun uneVideoCarreeResteCarree() {
        assertEquals(PipAspect(1, 1), pipAspectFor(500, 500))
    }

    @Test
    fun tantQueLaTailleEstInconnueOnPrendSeizeSurNeuf() {
        assertEquals(PIP_DEFAULT_ASPECT, pipAspectFor(0, 0))
        assertEquals(PIP_DEFAULT_ASPECT, pipAspectFor(-1, 720))
        assertEquals(PIP_DEFAULT_ASPECT, pipAspectFor(1280, 0))
    }

    @Test
    fun uneVideoTropLargeEstRamenee() {
        val aspect = pipAspectFor(3840, 800)
        assertEquals(2.38, ratio(aspect), 0.001)
        assertTrue(ratio(aspect) <= 2.39)
    }

    @Test
    fun uneVideoTropHauteEstRamenee() {
        val aspect = pipAspectFor(400, 1920)
        assertEquals(0.42, ratio(aspect), 0.001)
        assertTrue(ratio(aspect) >= 1 / 2.39)
    }

    @Test
    fun leFormatDesPixelsEstPrisEnCompte() {
        // Une vidéo 720 × 576 aux pixels allongés (1,4222) s'affiche en 16:9.
        assertEquals(16.0 / 9.0, ratio(pipAspectFor(720, 576, 1.4222f)), 0.001)
    }

    @Test
    fun uneValeurAbsurdeDuFormatDesPixelsEstIgnoree() {
        val normal = pipAspectFor(1280, 720)
        assertEquals(normal, pipAspectFor(1280, 720, Float.NaN))
        assertEquals(normal, pipAspectFor(1280, 720, 0f))
        assertEquals(normal, pipAspectFor(1280, 720, -2f))
        assertEquals(normal, pipAspectFor(1280, 720, Float.POSITIVE_INFINITY))
    }

    @Test
    fun lesProportionsRestentToujoursDansLesLimitesAcceptees() {
        val sizes = listOf(1, 2, 7, 100, 480, 640, 720, 1080, 1280, 1920, 2160, 3840, 7680)
        for (w in sizes) {
            for (h in sizes) {
                val aspect = pipAspectFor(w, h)
                assertTrue("$w×$h → $aspect", aspect.width > 0 && aspect.height > 0)
                val value = ratio(aspect)
                assertTrue("$w×$h → $aspect", value >= 1 / 2.39 && value <= 2.39)
            }
        }
    }
}
