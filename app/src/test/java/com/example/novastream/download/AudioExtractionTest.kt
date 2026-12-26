package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioExtractionTest {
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

    private fun meta(id: Long, extract: Boolean) = DownloadMeta(
        id = id,
        title = "Titre $id",
        kind = FileKind.VIDEO,
        quality = "360P",
        posterUrl = "",
        pageUrl = "https://a.com/p$id",
        createdAt = id,
        extractAudio = extract
    )

    @Test
    fun laPisteAacEstTrouveeParSonTypeMime() {
        assertEquals(1, pickAacTrack(listOf("video/avc", "audio/mp4a-latm")))
        assertEquals(0, pickAacTrack(listOf("audio/mp4a-latm")))
        // Deux pistes AAC (deux langues) : la première.
        assertEquals(1, pickAacTrack(listOf("video/avc", "audio/mp4a-latm", "audio/mp4a-latm")))
    }

    @Test
    fun laPisteAacIgnoreLaCasseLesEspacesEtLesTypesInconnus() {
        assertEquals(0, pickAacTrack(listOf(" Audio/MP4A-LATM ")))
        assertEquals(2, pickAacTrack(listOf(null, "video/avc", "audio/mp4a-latm")))
    }

    @Test
    fun sansAacIlNyARienAExtraire() {
        assertNull(pickAacTrack(emptyList()))
        assertNull(pickAacTrack(listOf("video/avc")))
        // Opus, Vorbis ou MP3 ne se recopient pas dans un M4A sans être recompressés.
        assertNull(pickAacTrack(listOf("video/x-vnd.on2.vp9", "audio/opus", "audio/vorbis", "audio/mpeg")))
        assertNull(pickAacTrack(listOf(null, null)))
    }

    @Test
    fun leNomDuM4aVientDuTitre() {
        assertEquals("Été à Paris le clip.m4a", m4aFileName("Été à Paris : le clip"))
        assertEquals("chanson.m4a", m4aFileName("chanson.m4a"))
        assertEquals("audio.m4a", m4aFileName(""))
        assertEquals("audio.m4a", m4aFileName("///???"))
    }

    @Test
    fun laCleDeSourceRelieLeM4aAuTelechargement() {
        assertEquals("extract:12", extractSourceKey(12L))
        assertTrue(extractSourceKey(7L).startsWith(EXTRACT_SOURCE_PREFIX))
    }

    @Test
    fun leTamponDeLectureEstBorne() {
        assertEquals(MIN_SAMPLE_BUFFER, sampleBufferSize(null))
        assertEquals(MIN_SAMPLE_BUFFER, sampleBufferSize(1_536))
        assertEquals(MIN_SAMPLE_BUFFER, sampleBufferSize(-5))
        assertEquals(3 shl 20, sampleBufferSize(3 shl 20))
        assertEquals(MAX_SAMPLE_BUFFER, sampleBufferSize(Int.MAX_VALUE))
    }

    @Test
    fun laVideoLaPlusLegereEstChoisieParLaTaille() {
        val files = listOf(
            file("https://a.com/720.mp4", FileKind.VIDEO, "720P HD", 50_000_000L),
            file("https://a.com/360.mp4", FileKind.VIDEO, "360P", 9_000_000L),
            file("https://a.com/480.mp4", FileKind.VIDEO, "480P", 20_000_000L)
        )
        assertEquals("https://a.com/360.mp4", lightestVideo(files)?.url)
    }

    @Test
    fun uneTailleInconnueNeGagnePasContreUneTailleConnue() {
        val files = listOf(
            file("https://a.com/240.mp4", FileKind.VIDEO, "240P", -1L),
            file("https://a.com/720.mp4", FileKind.VIDEO, "720P HD", 50_000_000L)
        )
        assertEquals("https://a.com/720.mp4", lightestVideo(files)?.url)
    }

    @Test
    fun sansTailleConnueLaPlusBasseQualiteGagne() {
        val files = listOf(
            file("https://a.com/720.mp4", FileKind.VIDEO, "720P HD"),
            file("https://a.com/360.mp4", FileKind.VIDEO, "360P"),
            file("https://a.com/480.mp4", FileKind.VIDEO, "480P")
        )
        assertEquals("https://a.com/360.mp4", lightestVideo(files)?.url)
    }

    @Test
    fun sansTailleNiQualiteLaPremiereVideoEstChoisie() {
        val files = listOf(
            file("https://a.com/a.mp4", FileKind.VIDEO),
            file("https://a.com/b.mp4", FileKind.VIDEO)
        )
        assertEquals("https://a.com/a.mp4", lightestVideo(files)?.url)
    }

    @Test
    fun seulesLesVideosCompten() {
        val files = listOf(
            file("https://a.com/a.mp3", FileKind.AUDIO, "128 kbps", 100L),
            file("https://a.com/i.jpg", FileKind.IMAGE, "1200 px", 50L),
            file("https://a.com/v.mp4", FileKind.VIDEO, "720P HD", 50_000_000L)
        )
        assertEquals("https://a.com/v.mp4", lightestVideo(files)?.url)
        // Une page sans vidéo ne propose pas « son seulement ».
        assertNull(lightestVideo(files.filter { it.kind != FileKind.VIDEO }))
        assertNull(lightestVideo(emptyList()))
    }

    @Test
    fun lesExtractionsEnAttenteSontLesTelechargementsTerminesMarques() {
        val metas = listOf(meta(5, true), meta(4, false), meta(3, true), meta(2, true))
        // Le 2 n'est pas terminé ; le 4 n'est pas marqué ; l'ordre de la liste est gardé.
        assertEquals(listOf(5L, 3L), pendingExtractions(metas, completedIds = setOf(5L, 4L, 3L), busyIds = emptySet()).map { it.id })
    }

    @Test
    fun uneExtractionDejaEnCoursNeRepartPas() {
        val metas = listOf(meta(5, true), meta(3, true))
        assertEquals(listOf(3L), pendingExtractions(metas, setOf(5L, 3L), busyIds = setOf(5L)).map { it.id })
        assertTrue(pendingExtractions(metas, emptySet(), emptySet()).isEmpty())
        assertTrue(pendingExtractions(emptyList(), setOf(1L), emptySet()).isEmpty())
    }

    @Test
    fun unNomLibreResteTelQuel() {
        assertEquals("clip.m4a", uniqueName("clip.m4a") { false })
    }

    @Test
    fun unNomPrisRecoitUnNumero() {
        val taken = setOf("clip.m4a", "clip (1).m4a")
        assertEquals("clip (2).m4a", uniqueName("clip.m4a") { it in taken })
        assertEquals("clip (1).m4a", uniqueName("clip.m4a") { it == "clip.m4a" })
    }

    @Test
    fun unNomSansExtensionOuAvecUnPointInitialRecoitAussiUnNumero() {
        assertEquals("notes (1)", uniqueName("notes") { it == "notes" })
        assertEquals(".m4a (1)", uniqueName(".m4a") { it == ".m4a" })
    }

    @Test
    fun lesConstantesDuFormatSontCellesDUnM4a() {
        assertEquals("audio/mp4a-latm", MIME_AAC)
        assertEquals("audio/mp4", M4A_MIME_TYPE)
        assertEquals("m4a", M4A_EXTENSION)
        // Le type du fichier enregistré doit être reconnu comme du son par la liste « Mes dossiers ».
        assertEquals(FileKind.AUDIO, kindOf(M4A_MIME_TYPE, "x.m4a"))
        assertEquals(FileKind.AUDIO, kindOf("", "x.$M4A_EXTENSION"))
    }
}
