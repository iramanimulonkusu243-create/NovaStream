package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadAnalysisTest {
    private fun file(url: String, kind: FileKind, quality: String = "", size: Long = -1L) = AnalyzedFile(
        source = DownloadSource(url, quality, "", kind),
        url = url,
        sizeBytes = size,
        mimeType = "",
        kind = kind,
        extension = "",
        quality = quality,
        checked = true
    )

    @Test
    fun lesSectionsSuiventLOrdreDeLaFeuilleDeReference() {
        val files = listOf(
            file("https://a.com/d.pdf", FileKind.DOCUMENT),
            file("https://a.com/i.jpg", FileKind.IMAGE),
            file("https://a.com/v.mp4", FileKind.VIDEO, "720P HD"),
            file("https://a.com/a.mp3", FileKind.AUDIO, "128 kbps")
        )
        assertEquals(
            listOf(FileKind.AUDIO, FileKind.VIDEO, FileKind.IMAGE, FileKind.DOCUMENT),
            sortedForSheet(files).map { it.kind }
        )
    }

    @Test
    fun lesQualitesVontDeLaPlusBasseALaPlusHaute() {
        val files = listOf(
            file("https://a.com/3", FileKind.VIDEO, "1080P HD", 30),
            file("https://a.com/1", FileKind.VIDEO, "144P", 10),
            file("https://a.com/2", FileKind.VIDEO, "720P HD", 20),
            file("https://a.com/x", FileKind.VIDEO, "Original", 5)
        )
        assertEquals(listOf("144P", "720P HD", "1080P HD", "Original"), sortedForSheet(files).map { it.quality })
    }

    @Test
    fun sansQualiteLaPlusPetiteTailleVientEnPremierEtLOrdreDeLaPageDepartageLeReste() {
        val files = listOf(
            file("https://a.com/b", FileKind.IMAGE, size = 500),
            file("https://a.com/a", FileKind.IMAGE, size = 100),
            file("https://a.com/c", FileKind.IMAGE),
            file("https://a.com/d", FileKind.IMAGE)
        )
        assertEquals(listOf("a", "b", "c", "d"), sortedForSheet(files).map { it.url.substringAfterLast('/') })
    }

    @Test
    fun lesDoublonsDAdresseDisparaissent() {
        val files = listOf(file("https://a.com/x", FileKind.VIDEO), file("https://a.com/x", FileKind.VIDEO))
        assertEquals(1, sortedForSheet(files).size)
    }

    @Test
    fun laQualiteEntreDansLeNomSeulementQuandPlusieursVersionsExistent() {
        val one = file("https://a.com/a", FileKind.VIDEO, "720P HD")
        val two = file("https://a.com/b", FileKind.VIDEO, "360P")
        assertFalse(shouldAddQualityToName(listOf(one), one))
        assertTrue(shouldAddQualityToName(listOf(one, two), one))
        val plain = file("https://a.com/c", FileKind.DOCUMENT)
        assertFalse(shouldAddQualityToName(listOf(plain, plain.copy(url = "https://a.com/d")), plain))
    }

    @Test
    fun laLigneMontreLaQualiteEtLExtensionEnMajuscules() {
        assertEquals("720P HD (MP4)", rowLabel(file("https://a.com/a", FileKind.VIDEO, "720P HD").copy(extension = "mp4")))
        assertEquals("1200 px (JPG)", rowLabel(file("https://a.com/b", FileKind.IMAGE, "1200 px").copy(extension = "jpg")))
        assertEquals("PDF", rowLabel(file("https://a.com/c", FileKind.DOCUMENT).copy(extension = "pdf")))
        assertEquals("Original", rowLabel(file("https://a.com/d", FileKind.IMAGE, "Original")))
        assertEquals("", rowLabel(file("https://a.com/e", FileKind.OTHER)))
    }

    @Test
    fun uneVideoEstCocheeALaPlusHauteQualiteJusqua720() {
        val files = listOf(
            file("https://a.com/1", FileKind.VIDEO, "144P"),
            file("https://a.com/2", FileKind.VIDEO, "480P"),
            file("https://a.com/3", FileKind.VIDEO, "720P HD"),
            file("https://a.com/4", FileKind.VIDEO, "1080P HD")
        )
        assertEquals("720P HD", defaultSelection(files)?.quality)
    }

    @Test
    fun sansVideoLegereOnPrendLaPlusBasseQualite() {
        val files = listOf(file("https://a.com/1", FileKind.VIDEO, "2160P HD"), file("https://a.com/2", FileKind.VIDEO, "1440P HD"))
        assertEquals("1440P HD", defaultSelection(files)?.quality)
    }

    @Test
    fun sansQualiteConnueLaPremiereVideoEstCochee() {
        val files = listOf(file("https://a.com/1", FileKind.VIDEO), file("https://a.com/2", FileKind.VIDEO))
        assertEquals("https://a.com/1", defaultSelection(files)?.url)
    }

    @Test
    fun lesVideosPassentAvantLesSonsPuisLesImagesLesPlusLourdesPrennentLeDessus() {
        val audio = file("https://a.com/a.mp3", FileKind.AUDIO, "128 kbps")
        val video = file("https://a.com/v.mp4", FileKind.VIDEO, "360P")
        assertEquals("360P", defaultSelection(listOf(audio, video))?.quality)
        assertEquals("128 kbps", defaultSelection(listOf(audio))?.quality)
        val small = file("https://a.com/s.jpg", FileKind.IMAGE, "300 px", 10)
        val large = file("https://a.com/l.jpg", FileKind.IMAGE, "1200 px", 90)
        assertEquals("1200 px", defaultSelection(listOf(small, large))?.quality)
        assertEquals(null, defaultSelection(emptyList()))
    }
}
