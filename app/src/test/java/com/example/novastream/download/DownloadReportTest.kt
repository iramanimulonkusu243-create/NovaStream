package com.example.novastream.download

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadReportTest {
    @Test
    fun le_rapport_ne_contient_aucun_parametre() {
        val url = "https://v.fbcdn.net/a.mp4?oh=SECRET"
        val text = downloadReport(
            "https://www.facebook.com/watch?v=SECRET", 30, listOf(url),
            listOf(MediaTrackInfo(url, true, false, true, 720, 30_000)), "ok", null
        )
        assertFalse(text.contains("SECRET"))
        assertTrue(text.contains("image=true son=false"))
    }
}
