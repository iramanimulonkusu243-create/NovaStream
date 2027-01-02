package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeenMediaTest {
    private val page = "https://exemple.org/video/42"

    private fun body(kind: String, vararg urls: String) =
        """{"v":1,"kind":"$kind","pageTitle":"Ma page","poster":"","duration":0,"items":[""" +
            urls.joinToString(",") { """{"url":"$it","label":"","type":"","kind":"$kind"}""" } + "]}"

    @Test
    fun seuls_les_fichiers_medias_complets_en_https_sont_retenus() {
        assertTrue(isSeenMediaUrl("https://cdn.exemple.org/v/clip_720p.mp4?token=abc"))
        assertTrue(isSeenMediaUrl("https://cdn.exemple.org/son.M4A"))
        assertFalse(isSeenMediaUrl("http://cdn.exemple.org/clip.mp4"))
        assertTrue(isSeenMediaUrl("https://cdn.exemple.org/v/master.m3u8?token=1"))
        assertFalse(isSeenMediaUrl("https://cdn.exemple.org/manifest.mpd"))
        assertFalse(isSeenMediaUrl("https://cdn.exemple.org/seg/001.ts"))
        assertFalse(isSeenMediaUrl("https://cdn.exemple.org/seg/001.m4s"))
        assertFalse(isSeenMediaUrl("https://cdn.exemple.org/page.html"))
        assertFalse(isSeenMediaUrl("https://cdn.exemple.org/image.jpg"))
        assertFalse(isSeenMediaUrl("https://rr1---sn.googlevideo.com/videoplayback.mp4"))
        assertFalse(isSeenMediaUrl("https://www.youtube.com/clip.mp4"))
        assertFalse(isSeenMediaUrl(null))
        assertFalse(isSeenMediaUrl("blob:https://exemple.org/abc.mp4"))
    }

    @Test
    fun la_memoire_garde_les_plus_recents_sans_doublon_et_se_vide() {
        val seen = SeenMedia()
        seen.record("https://cdn.exemple.org/a.mp4")
        seen.record("https://cdn.exemple.org/b.mp4")
        seen.record("https://cdn.exemple.org/a.mp4")
        seen.record("https://cdn.exemple.org/manifest.mpd")
        assertEquals(listOf("https://cdn.exemple.org/a.mp4", "https://cdn.exemple.org/b.mp4"), seen.snapshot())
        for (i in 1..30) seen.record("https://cdn.exemple.org/v$i.mp4")
        assertEquals(12, seen.snapshot().size)
        assertEquals("https://cdn.exemple.org/v30.mp4", seen.snapshot().first())
        seen.clear()
        assertTrue(seen.snapshot().isEmpty())
    }

    @Test
    fun une_video_blob_recoit_les_fichiers_vus_par_la_page() {
        val json = body("video", "blob:https://exemple.org/1234")
        val result = parseDownloadRequestWithSeen(json, page, listOf("https://cdn.exemple.org/clip_720p.mp4"))
        assertTrue("obtenu $result", result is RequestParse.Ready)
        val sources = (result as RequestParse.Ready).request.sources
        assertEquals(listOf("https://cdn.exemple.org/clip_720p.mp4"), sources.map { it.url })
        assertEquals(FileKind.VIDEO, sources.first().kind)
    }

    @Test
    fun sans_fichier_vu_le_message_d_origine_reste() {
        val json = body("video", "blob:https://exemple.org/1234")
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.PROTECTED),
            parseDownloadRequestWithSeen(json, page, emptyList())
        )
    }

    @Test
    fun une_demande_qui_a_deja_son_fichier_n_est_pas_modifiee() {
        val json = body("video", "https://cdn.exemple.org/propre.mp4")
        val result = parseDownloadRequestWithSeen(json, page, listOf("https://cdn.exemple.org/autre.mp4"))
        assertEquals(listOf("https://cdn.exemple.org/propre.mp4"), (result as RequestParse.Ready).request.sources.map { it.url })
    }

    @Test
    fun une_image_et_youtube_ne_recoivent_jamais_de_fichiers_vus() {
        val image = body("image", "blob:https://exemple.org/1234")
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.PROTECTED),
            parseDownloadRequestWithSeen(image, page, listOf("https://cdn.exemple.org/a.mp4"))
        )
        val video = body("video", "blob:https://www.youtube.com/1234")
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.YOUTUBE),
            parseDownloadRequestWithSeen(video, "https://www.youtube.com/watch?v=x", listOf("https://cdn.exemple.org/a.mp4"))
        )
    }

    @Test
    fun un_flux_dash_seul_prend_les_fichiers_vus_et_un_message_illisible_reste_illisible() {
        val stream = body("video", "https://cdn.exemple.org/manifest.mpd")
        assertTrue(
            parseDownloadRequestWithSeen(stream, page, listOf("https://cdn.exemple.org/a.mp4")) is RequestParse.Ready
        )
        assertEquals(RequestParse.Invalid, parseDownloadRequestWithSeen("pas du json", page, listOf("https://cdn.exemple.org/a.mp4")))
    }

    @Test
    fun les_morceaux_deviennent_une_seule_adresse_de_fichier_entier() {
        val seen = SeenMedia()
        seen.record("https://video.exemple.org/v.mp4?oh=abc&bytestart=0&byteend=999&oe=12")
        seen.record("https://video.exemple.org/v.mp4?oh=abc&bytestart=1000&byteend=1999&oe=12")
        assertEquals(listOf("https://video.exemple.org/v.mp4?oh=abc&oe=12"), seen.snapshot())
        assertEquals("https://a.org/v.mp4", withoutByteRange("https://a.org/v.mp4?bytestart=0&byteend=9"))
        assertEquals("https://a.org/v.mp4?x=1", withoutByteRange("https://a.org/v.mp4?x=1"))
    }
}
