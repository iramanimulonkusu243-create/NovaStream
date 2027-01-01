package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsPlaylistTest {
    private val base = "https://cdn.exemple.org/v/42/master.m3u8?token=abc"

    private fun media(text: String) = parseHlsPlaylist(text.trimIndent(), base)

    @Test
    fun uneListeDeMorceauxCompleteEstLue() {
        val parsed = media(
            """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:10
            #EXT-X-PLAYLIST-TYPE:VOD
            #EXTINF:9.5,
            seg0.ts
            #EXTINF:10.0,
            /abs/seg1.ts?x=1
            #EXTINF:4.25,
            http://autre.exemple.org/seg2.ts
            #EXT-X-ENDLIST
            """
        )
        assertTrue("obtenu $parsed", parsed is HlsParse.Media)
        parsed as HlsParse.Media
        assertEquals(
            listOf(
                "https://cdn.exemple.org/v/42/seg0.ts",
                "https://cdn.exemple.org/abs/seg1.ts?x=1",
                "https://autre.exemple.org/seg2.ts"
            ),
            parsed.segments.map { it.url }
        )
        assertEquals(23.75, parsed.totalSeconds, 0.001)
        assertFalse(parsed.fragmented)
        assertEquals("ts", hlsExtension(parsed))
        assertEquals("video/mp2t", hlsMimeType("ts"))
    }

    @Test
    fun desMorceauxFmp4AvecEnTeteDonnentUnMp4() {
        val parsed = media(
            """
            #EXTM3U
            #EXT-X-MAP:URI="init.mp4"
            #EXTINF:6,
            a.m4s
            #EXTINF:6,
            b.m4s
            #EXT-X-ENDLIST
            """
        ) as HlsParse.Media
        assertEquals("https://cdn.exemple.org/v/42/init.mp4", parsed.initUrl)
        assertTrue(parsed.fragmented)
        assertEquals("mp4", hlsExtension(parsed))
        assertEquals("video/mp4", hlsMimeType("mp4"))
    }

    @Test
    fun chiffre_direct_plages_et_vide_sont_refuses() {
        val encrypted = media(
            """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="https://k.exemple.org/key"
            #EXTINF:6,
            a.ts
            #EXT-X-ENDLIST
            """
        )
        assertEquals(HlsParse.Unsupported(HlsUnsupported.ENCRYPTED), encrypted)
        val drm = media("#EXTM3U\n#EXT-X-KEY:METHOD=SAMPLE-AES,URI=\"skd://x\"\n#EXTINF:6,\na.ts\n#EXT-X-ENDLIST")
        assertEquals(HlsParse.Unsupported(HlsUnsupported.ENCRYPTED), drm)
        val none = media("#EXTM3U\n#EXT-X-KEY:METHOD=NONE\n#EXTINF:6,\na.ts\n#EXT-X-ENDLIST")
        assertTrue(none is HlsParse.Media)
        assertEquals(
            HlsParse.Unsupported(HlsUnsupported.LIVE),
            media("#EXTM3U\n#EXT-X-TARGETDURATION:6\n#EXTINF:6,\na.ts\n#EXTINF:6,\nb.ts")
        )
        assertEquals(
            HlsParse.Unsupported(HlsUnsupported.BYTE_RANGES),
            media("#EXTM3U\n#EXTINF:6,\n#EXT-X-BYTERANGE:1000@0\nall.ts\n#EXT-X-ENDLIST")
        )
        assertEquals(HlsParse.Unsupported(HlsUnsupported.EMPTY), media("#EXTM3U\n#EXT-X-ENDLIST"))
        assertEquals(HlsParse.Unsupported(HlsUnsupported.NOT_HLS), media("<html>pas une liste</html>"))
        assertEquals(HlsParse.Unsupported(HlsUnsupported.NOT_HLS), parseHlsPlaylist("", base))
    }

    @Test
    fun uneListePrincipaleDonneLesQualitesAvecLeurSon() {
        val parsed = media(
            """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,CODECS="avc1.4d401e,mp4a.40.2"
            360/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2800000,RESOLUTION=1280x720,CODECS="avc1.64001f,mp4a.40.2"
            720/index.m3u8
            #EXT-X-I-FRAME-STREAM-INF:BANDWIDTH=100000,URI="iframe.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=64000,CODECS="mp4a.40.2"
            audio/index.m3u8
            """
        )
        assertTrue("obtenu $parsed", parsed is HlsParse.Master)
        val variants = (parsed as HlsParse.Master).variants
        assertEquals(3, variants.size)
        assertEquals("https://cdn.exemple.org/v/42/720/index.m3u8", variants[1].url)
        assertEquals(720, variants[1].height)
        assertEquals(2_800_000L, variants[1].bandwidth)
        assertTrue(variants[2].audioOnly)
        assertEquals(listOf(360, 720, 0), usableVariants(variants).map { it.height })
        assertEquals("720p", hlsVariantLabel(variants[1]))
        assertEquals("64 kbps", hlsVariantLabel(variants[2]))
        assertEquals(2_800_000L / 8 * 60L, estimatedBytes(variants[1], 60.0))
        assertEquals(-1L, estimatedBytes(variants[1], 0.0))
    }

    @Test
    fun unSonSepareNEstPasEnregistreSansSonPropre() {
        val text = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="fr",URI="audio/fr.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=2800000,RESOLUTION=1280x720,AUDIO="aud"
            720/index.m3u8
        """
        assertEquals(HlsParse.Unsupported(HlsUnsupported.SEPARATE_AUDIO), media(text))
        val mixed = media(text + "\n#EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=640x360\n360/index.m3u8".trimIndent()) as HlsParse.Master
        assertEquals(listOf(360), usableVariants(mixed.variants).map { it.height })
    }

    @Test
    fun lesAdressesDangereusesOuYoutubeSontRefusees() {
        assertEquals("https://cdn.exemple.org/v/42/a.ts", resolveHlsUrl(base, "a.ts"))
        assertEquals("https://x.exemple.org/a.ts", resolveHlsUrl(base, "//x.exemple.org/a.ts"))
        assertNull(resolveHlsUrl(base, ""))
        assertNull(resolveHlsUrl(base, "file:///etc/passwd"))
        assertNull(resolveHlsUrl(base, "ftp://x.exemple.org/a.ts"))
        assertNull(resolveHlsUrl(base, "https://rr1.googlevideo.com/a.ts"))
        assertNull(resolveHlsUrl(base, "javascript:alert(1)"))
    }

    @Test
    fun laDetectionDuFormatDistingueHlsEtDash() {
        assertTrue(isHlsPlaylist("application/vnd.apple.mpegurl"))
        assertTrue(isHlsPlaylist("application/x-mpegURL; charset=utf-8"))
        assertTrue(isHlsPlaylist("", "https://a.com/x/index.m3u8?token=1"))
        assertFalse(isHlsPlaylist("application/dash+xml", "https://a.com/m.mpd"))
        assertFalse(isHlsPlaylist("video/mp4", "https://a.com/a.mp4"))
    }

    @Test
    fun lesAttributsGardentLesVirgulesDesValeursEntreGuillemets() {
        val attributes = hlsAttributes("""BANDWIDTH=123,CODECS="avc1.4d,mp4a.40",NAME="a b",RESOLUTION=10x20""")
        assertEquals("123", attributes["BANDWIDTH"])
        assertEquals("avc1.4d,mp4a.40", attributes["CODECS"])
        assertEquals("a b", attributes["NAME"])
        assertEquals("10x20", attributes["RESOLUTION"])
    }
}
