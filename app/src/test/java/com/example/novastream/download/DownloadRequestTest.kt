package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRequestTest {
    private val page = "https://exemple.org/films/42"

    private fun ready(json: String, pageUrl: String = page): DownloadRequest {
        val result = parseDownloadRequest(json, pageUrl)
        assertTrue("attendu : demande prête, obtenu $result", result is RequestParse.Ready)
        return (result as RequestParse.Ready).request
    }

    private fun item(url: String, label: String = "", type: String = "", kind: String = "") =
        """{"url":"$url","label":"$label","type":"$type","kind":"$kind"}"""

    private fun body(vararg items: String) =
        """{"v":1,"pageTitle":"Ma page","title":"","poster":"","duration":0,"items":[${items.joinToString(",")}]}"""

    @Test
    fun uneDemandeValideDonneLesVersionsSansDoublonEnHttps() {
        val json = """{"v":1,"pageTitle":"Ma page","poster":"http://exemple.org/p.jpg","duration":61.7,"items":[""" +
            item("https://cdn.exemple.org/v_720p.mp4", "720p", "video/mp4", "video") + "," +
            item("http://cdn.exemple.org/v_360p.mp4", "360p", "video/mp4", "video") + "," +
            item("https://cdn.exemple.org/v_720p.mp4", "doublon", "video/mp4", "video") + "]}"
        val request = ready(json)
        assertEquals(page, request.pageUrl)
        assertEquals(2, request.sources.size)
        assertEquals("https://cdn.exemple.org/v_360p.mp4", request.sources[1].url)
        assertEquals(FileKind.VIDEO, request.sources[0].kind)
        assertEquals("720p", request.sources[0].label)
        assertEquals("Ma page", request.title)
        assertEquals("https://exemple.org/p.jpg", request.posterUrl)
        assertEquals(61L, request.durationSeconds)
    }

    @Test
    fun leTitreDeLaDemandeLEmporteSurCeluiDeLaPage() {
        val json = """{"v":1,"pageTitle":"Ma page","title":"Mon titre","items":[${item("https://a.com/a.mp4")}]}"""
        assertEquals("Mon titre", ready(json).title)
    }

    @Test
    fun lesImagesNeSontPasDesSourcesTelechargeables() {
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.NOTHING),
            parseDownloadRequest(body(item("https://a.com/photo.png", "Original", "image/png", "image")), page)
        )
    }

    @Test
    fun seulesLesSourcesAudioEtVideoSontConservees() {
        val request = ready(
            body(
                item("https://a.com/photo.png", "Image", "image/png", "image"),
                item("https://a.com/guide.pdf", "Document", "application/pdf"),
                item("https://a.com/music.mp3", "Audio", "audio/mpeg", "audio"),
                item("https://a.com/movie.mp4", "Vidéo", "video/mp4", "video"),
                item("https://a.com/archive.zip", "Archive", "application/zip")
            )
        )
        assertEquals(listOf(FileKind.AUDIO, FileKind.VIDEO), request.sources.map { it.kind })
        assertEquals(
            listOf("https://a.com/music.mp3", "https://a.com/movie.mp4"),
            request.sources.map { it.url }
        )
    }

    @Test
    fun lIndiceDeFamilleServQuandLAdresseNEnDitRien() {
        val request = ready(body(item("https://a.com/stream/123", "", "", "audio")))
        assertEquals(FileKind.AUDIO, request.sources[0].kind)
    }

    @Test
    fun uneAdresseDeYouTubeSurLaPageEstToujoursRefusee() {
        val result = parseDownloadRequest(body(item("https://a.com/a.mp4")), "https://www.youtube.com/watch?v=abc")
        assertEquals(RequestParse.Unsupported(UnsupportedReason.YOUTUBE), result)
    }

    @Test
    fun lesFichiersHebergesParYouTubeSontEcartes() {
        val result = parseDownloadRequest(
            body(item("https://rr1---sn-abc.googlevideo.com/videoplayback?id=1", "720p", "video/mp4", "video")),
            page
        )
        assertEquals(RequestParse.Unsupported(UnsupportedReason.YOUTUBE), result)
        val mixed = ready(
            body(
                item("https://rr1---sn-abc.googlevideo.com/videoplayback?id=1"),
                item("https://a.com/b.mp4")
            )
        )
        assertEquals(1, mixed.sources.size)
    }

    @Test
    fun uneAdresseBlobNeConstituePasUnePreuveDeProtectionDrm() {
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.STREAM),
            parseDownloadRequest(body(item("blob:https://exemple.org/0a1b-2c3d", "", "", "video")), page)
        )
    }

    @Test
    fun lesManifestesHlsEtDashSontReconnusCommeFluxNonDirects() {
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.STREAM),
            parseDownloadRequest(body(item("https://a.com/live/index.m3u8", "", "application/vnd.apple.mpegurl")), page)
        )
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.STREAM),
            parseDownloadRequest(body(item("https://a.com/live/manifest.mpd", "", "application/dash+xml")), page)
        )
    }

    @Test
    fun lesDonneesIntegreesNeSontPasTraiteesCommeUnFichierServeur() {
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.PROTECTED),
            parseDownloadRequest(body(item("data:video/mp4;base64,AAAA", "", "video/mp4", "video")), page)
        )
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.STREAM),
            parseDownloadRequest(body(item("https://a.com/live/index.m3u8", "", "application/vnd.apple.mpegurl")), page)
        )
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.NOTHING),
            parseDownloadRequest(body(item("javascript:alert(1)"), item("ftp://a.com/a.mp4"), item("")), page)
        )
    }

    @Test
    fun unFluxMelangeAUnFichierGardeLeFichier() {
        val request = ready(
            body(
                item("https://a.com/live/index.m3u8"),
                item("blob:https://exemple.org/1"),
                item("https://a.com/direct.mp4", "", "video/mp4")
            )
        )
        assertEquals(listOf("https://a.com/direct.mp4"), request.sources.map { it.url })
    }

    @Test
    fun uneDemandeIllisibleOuInvalideEstRefusee() {
        assertEquals(RequestParse.Invalid, parseDownloadRequest("pas du json", page))
        assertEquals(RequestParse.Invalid, parseDownloadRequest(null, page))
        assertEquals(RequestParse.Invalid, parseDownloadRequest("", page))
        assertEquals(RequestParse.Invalid, parseDownloadRequest("""{"v":2,"items":[]}""", page))
        assertEquals(RequestParse.Invalid, parseDownloadRequest("""{"v":1}""", page))
        assertEquals(RequestParse.Invalid, parseDownloadRequest(body(item("https://a.com/a.mp4")), "about:blank"))
        assertEquals(RequestParse.Invalid, parseDownloadRequest(body(item("https://a.com/a.mp4")), null))
        val tooLong = """{"v":1,"items":[],"pageTitle":"${"x".repeat(70_000)}"}"""
        assertEquals(RequestParse.Invalid, parseDownloadRequest(tooLong, page))
    }

    @Test
    fun auPlusDouzeVersionsSontGardees() {
        val items = (1..30).map { item("https://a.com/v$it.mp4") }.toTypedArray()
        assertEquals(MAX_SOURCES, ready(body(*items)).sources.size)
    }

    @Test
    fun unTypeMimeInventeNEstPasRetenu() {
        val request = ready(body(item("https://a.com/a.mp4", "", "<script>alert(1)</script>")))
        assertEquals("", request.sources[0].mimeType)
        assertEquals(FileKind.VIDEO, request.sources[0].kind)
    }

    @Test
    fun uneAfficheDeYouTubeNEstPasRetenue() {
        val json = """{"v":1,"poster":"https://i.ytimg.com/vi/x/hq.jpg","items":[${item("https://a.com/a.mp4")}]}"""
        assertNull(ready(json).posterUrl)
    }

    @Test
    fun unLienPdfEstRefuse() {
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.NOTHING),
            requestForLink(page, "http://a.com/files/rapport.pdf", "application/pdf", "attachment; filename=\"Rapport 2026.pdf\"")
        )
    }

    @Test
    fun unLienVideoDirectResteAcceptable() {
        val result = requestForLink(page, "http://a.com/files/movie.mp4", "video/mp4", null)
        assertTrue(result is RequestParse.Ready)
        val request = (result as RequestParse.Ready).request
        assertEquals(listOf("https://a.com/files/movie.mp4"), request.sources.map { it.url })
        assertEquals(FileKind.VIDEO, request.sources[0].kind)
    }

    @Test
    fun unLienDeFichierSurYouTubeOuVersYouTubeEstRefuse() {
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.YOUTUBE),
            requestForLink("https://www.youtube.com/watch?v=x", "https://a.com/a.mp4", "video/mp4", null)
        )
        assertEquals(
            RequestParse.Unsupported(UnsupportedReason.YOUTUBE),
            requestForLink(page, "https://rr2---sn-x.googlevideo.com/videoplayback", "video/mp4", null)
        )
    }
}
