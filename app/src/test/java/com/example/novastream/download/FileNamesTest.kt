package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {

    @Test
    fun nomSimpleInchange() {
        assertEquals("video.mp4", sanitizeFileName("video.mp4"))
    }

    @Test
    fun cheminRemonteEstRetire() {
        assertEquals("passwd", sanitizeFileName("../../etc/passwd"))
        assertEquals("clip.mkv", sanitizeFileName("C:\\Users\\x\\clip.mkv"))
    }

    @Test
    fun caracteresSpeciauxDeviennentDesSoulignes() {
        assertEquals("mon_film__final_.mp4", sanitizeFileName("mon film (final).mp4"))
        assertEquals("vid_o.mp4", sanitizeFileName("vidéo.mp4"))
    }

    @Test
    fun nomVideOuSansContenuUtileUtiliseLeNomParDefaut() {
        assertEquals("novastream.file", sanitizeFileName(""))
        assertEquals("novastream.file", sanitizeFileName("...."))
    }

    @Test
    fun pointsRepetesEtFichierCacheNettoyes() {
        assertEquals("hidden", sanitizeFileName(".hidden"))
        assertEquals("a.b", sanitizeFileName("a..b"))
    }

    @Test
    fun nomTresLongEstRaccourciEnGardantLExtension() {
        val result = sanitizeFileName("a".repeat(150) + ".mp4")
        assertEquals(100, result.length)
        assertTrue(result.endsWith(".mp4"))
    }
}
