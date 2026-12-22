package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileKindTest {
    @Test
    fun lExtensionVientDuDernierElementDuChemin() {
        assertEquals("mp4", extensionOf("https://a.com/dir/Video.MP4?x=1#t"))
        assertEquals("jpeg", extensionOf("photo.jpeg"))
        assertEquals("gz", extensionOf("file.tar.gz"))
        assertEquals("", extensionOf("sans_extension"))
        assertEquals("", extensionOf("https://a.com/a.b/c"))
        assertEquals("", extensionOf("archive.uneextensiontroplongue"))
        assertEquals("", extensionOf("fichier.mp@"))
    }

    @Test
    fun leTypeMimeDecideEnPremier() {
        assertEquals(FileKind.VIDEO, kindOf("video/mp4"))
        assertEquals(FileKind.AUDIO, kindOf("audio/mpeg; charset=binary"))
        assertEquals(FileKind.IMAGE, kindOf("IMAGE/PNG"))
        assertEquals(FileKind.DOCUMENT, kindOf("application/pdf"))
        assertEquals(FileKind.ARCHIVE, kindOf("application/zip"))
        assertEquals(FileKind.APP, kindOf("application/vnd.android.package-archive"))
    }

    @Test
    fun sansTypeConnuLExtensionDecide() {
        assertEquals(FileKind.AUDIO, kindOf(null, "a.MP3"))
        assertEquals(FileKind.DOCUMENT, kindOf("application/octet-stream", "rapport.pdf"))
        assertEquals(FileKind.ARCHIVE, kindOf("", "dossier.zip"))
        assertEquals(FileKind.APP, kindOf(null, "appli.apk"))
        assertEquals(FileKind.VIDEO, kindOf(null, "https://a.com/v.mkv?token=1"))
        assertEquals(FileKind.OTHER, kindOf(null, "inconnu.xyz"))
        assertEquals(FileKind.OTHER, kindOf(null, ""))
    }

    @Test
    fun lesListesDeLectureEnFluxSontReconnues() {
        assertTrue(isStreamingManifest("application/vnd.apple.mpegurl"))
        assertTrue(isStreamingManifest("application/dash+xml; charset=utf-8"))
        assertTrue(isStreamingManifest("", "https://a.com/live/index.m3u8?token=1"))
        assertTrue(isStreamingManifest(null, "https://a.com/manifest.mpd"))
        assertFalse(isStreamingManifest("video/mp4", "https://a.com/a.mp4"))
        assertFalse(isStreamingManifest(null, ""))
    }

    @Test
    fun lExtensionDUnTypeCourantEstConnue() {
        assertEquals("mp3", extensionForMime("audio/mpeg"))
        assertEquals("jpg", extensionForMime("image/jpeg"))
        assertEquals("mp4", extensionForMime("video/mp4; codecs=avc1"))
        assertEquals("", extensionForMime("truc/machin"))
        assertEquals("", extensionForMime(null))
    }

    @Test
    fun lesLiensDeFichierNeContiennentPasDePagesWeb() {
        assertTrue("pdf" in DOWNLOADABLE_EXTENSIONS)
        assertTrue("mp4" in DOWNLOADABLE_EXTENSIONS)
        assertFalse("html" in DOWNLOADABLE_EXTENSIONS)
        assertFalse("php" in DOWNLOADABLE_EXTENSIONS)
    }
}
