package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Test

class MetaVideoTest {
    private fun file(name: String, video: Boolean, audio: Boolean, seconds: Long, height: Int = 0) =
        MediaTrackInfo("https://v.fbcdn.net/$name.mp4", video, audio, video, height, seconds * 1000)

    @Test
    fun image_et_son_de_la_meme_duree_sont_reunis_et_les_autres_videos_ignorees() {
        val video = file("v720", true, false, 30, 720)
        val audio = file("a", false, true, 30)
        val files = listOf(file("autre", true, false, 55, 1080), file("autreson", false, true, 55), file("v360", true, false, 30, 360), video, audio)
        assertEquals(MetaChoice.Pair(video, audio), chooseMetaVideo(files, 30))
    }

    @Test
    fun un_fichier_complet_passe_avant() {
        val complete = file("c", true, true, 12, 480)
        assertEquals(MetaChoice.Complete(complete), chooseMetaVideo(listOf(file("v", true, false, 12, 720), complete), 12))
    }

    @Test
    fun dans_le_doute_rien_n_est_propose() {
        assertEquals(MetaChoice.Unsure, chooseMetaVideo(listOf(file("a", false, true, 30)), 30))
        assertEquals(MetaChoice.Unsure, chooseMetaVideo(listOf(file("c", true, true, 30)), 0))
        assertEquals(MetaChoice.Unsure, chooseMetaVideo(listOf(file("c", true, true, 30), file("d", true, true, 31)), 30))
    }
}
