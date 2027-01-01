package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioExtractionTest {
    private fun file(
        url: String,
        kind: FileKind,
        quality: String = "",
        size: Long = -1L,
        extension: String = "",
        mime: String = ""
    ) = AnalyzedFile(
        source = DownloadSource(url, quality, "", kind),
        url = url,
        sizeBytes = size,
        mimeType = mime,
        kind = kind,
        extension = extension,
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
    fun leNomDuM4aNeGardePasLExtensionDeLaVideo() {
        assertEquals("clip.m4a", m4aFileName("clip.mp4"))
        assertEquals("VID-20201010-WA0001.m4a", m4aFileName("VID-20201010-WA0001.mp4"))
        assertEquals("Mon clip.m4a", m4aFileName("Mon clip.MKV "))
        assertEquals("chanson.m4a", m4aFileName("chanson.mp3"))
        // Un « ? » ou un « : » avant l'extension ne la cache pas.
        assertEquals("Pourquoi Le clip.m4a", m4aFileName("Pourquoi ? Le clip.mp4"))
    }

    @Test
    fun uneFinQuiNEstPasUneExtensionDeMediaResteDansLeNom() {
        assertEquals("Musique 3.5.m4a", m4aFileName("Musique 3.5"))
        assertEquals("archive.zip.m4a", m4aFileName("archive.zip"))
        assertEquals("Mix 2020.m4a", m4aFileName("Mix 2020"))
        assertEquals("Fin.m4a", m4aFileName("Fin."))
    }

    @Test
    fun sansExtensionDeMediaLeTitreResteTelQuel() {
        assertEquals("clip", withoutMediaExtension("clip.mp4"))
        assertEquals("clip", withoutMediaExtension("  clip.webm  "))
        assertEquals("clip", withoutMediaExtension("clip"))
        assertEquals(".mp4", withoutMediaExtension(".mp4"))
        assertEquals("", withoutMediaExtension("   "))
        assertEquals("fichier.pdf", withoutMediaExtension("fichier.pdf"))
    }

    @Test
    fun lesFichiersProvisoiresOublisSontReconnusParLeurNomEtLeurAge() {
        val now = 10_000_000_000L
        val old = now - TEMP_AUDIO_MAX_AGE_MS - 1L
        assertEquals("audio-123.m4a", tempAudioName(123L))
        assertTrue(tempAudioName(987_654_321L).startsWith(TEMP_AUDIO_PREFIX))
        // Trop vieux : supprimé ; récent (extraction en cours) : gardé.
        assertTrue(isStaleTempAudio(tempAudioName(5L), old, now))
        assertFalse(isStaleTempAudio(tempAudioName(5L), now - 1_000L, now))
        assertFalse(isStaleTempAudio(tempAudioName(5L), now - TEMP_AUDIO_MAX_AGE_MS, now))
        // Une date dans le futur (horloge changée) n'est pas « vieille ».
        assertFalse(isStaleTempAudio(tempAudioName(5L), now + 5_000L, now))
        // Un nombre négatif (nanoTime peut l'être) fait toujours partie des noms provisoires.
        assertTrue(isStaleTempAudio(tempAudioName(-42L), old, now))
    }

    @Test
    fun seulsLesNomsProvisoiresDeNovaStreamSontSupprimables() {
        val now = 10_000_000_000L
        val old = now - TEMP_AUDIO_MAX_AGE_MS - 1L
        assertFalse(isStaleTempAudio("audio-12.mp3", old, now))
        assertFalse(isStaleTempAudio("audio-.m4a", old, now))
        assertFalse(isStaleTempAudio("audio-12a.m4a", old, now))
        assertFalse(isStaleTempAudio("mon audio-12.m4a", old, now))
        assertFalse(isStaleTempAudio("clip.m4a", old, now))
        assertFalse(isStaleTempAudio("", old, now))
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
    fun unWebmPlusLegerNEstPasChoisiQuandUnMp4Existe() {
        val files = listOf(
            file("https://a.com/v.webm", FileKind.VIDEO, "240P", 2_000_000L, extension = "webm"),
            file("https://a.com/v.mp4", FileKind.VIDEO, "360P", 9_000_000L, extension = "mp4")
        )
        // Le WebM n'a pas de son AAC : le télécharger pour s'entendre dire « non compatible » gaspillerait des données.
        assertEquals("https://a.com/v.mp4", lightestVideo(files)?.url)
    }

    @Test
    fun sansConteneurCompatibleOnNeProposePasSonSeulement() {
        val files = listOf(
            file("https://a.com/a.webm", FileKind.VIDEO, "360P", 3_000_000L, extension = "webm"),
            file("https://a.com/b.avi", FileKind.VIDEO, "480P", 5_000_000L, extension = "avi"),
            file("https://a.com/c.flv", FileKind.VIDEO, "720P HD", 8_000_000L, extension = "flv")
        )
        assertNull(lightestVideo(files))
    }

    @Test
    fun leMp4EstPrefereAuxConteneursIncertains() {
        val files = listOf(
            file("https://a.com/v.mkv", FileKind.VIDEO, "240P", 1_000_000L, extension = "mkv"),
            file("https://a.com/v.3gp", FileKind.VIDEO, "144P", 500_000L, extension = "3gp"),
            file("https://a.com/v.mp4", FileKind.VIDEO, "720P HD", 50_000_000L, extension = "mp4")
        )
        assertEquals("https://a.com/v.mp4", lightestVideo(files)?.url)
    }

    @Test
    fun unConteneurIncertainResteUtilisableQuandIlEstSeul() {
        val files = listOf(
            file("https://a.com/v.mkv", FileKind.VIDEO, "480P", 7_000_000L, extension = "mkv"),
            file("https://a.com/v.3gp", FileKind.VIDEO, "144P", 500_000L, extension = "3gp"),
            file("https://a.com/v.webm", FileKind.VIDEO, "144P", 100_000L, extension = "webm")
        )
        // Le WebM est écarté ; entre le 3GP et le MKV, le plus léger gagne.
        assertEquals("https://a.com/v.3gp", lightestVideo(files)?.url)
    }

    @Test
    fun leConteneurVientDuTypeMimeSansExtension() {
        val webm = file("https://a.com/stream", FileKind.VIDEO, size = 1_000L, mime = "video/webm")
        val mp4 = file("https://a.com/other", FileKind.VIDEO, size = 9_000L, mime = "video/mp4; codecs=avc1")
        assertEquals(AacOdds.UNLIKELY, aacOdds(webm))
        assertEquals(AacOdds.LIKELY, aacOdds(mp4))
        assertEquals("https://a.com/other", lightestVideo(listOf(webm, mp4))?.url)
    }

    @Test
    fun leConteneurVientDeLAdresseEnDernierRecours() {
        assertEquals(AacOdds.LIKELY, aacOdds(file("https://a.com/clip.MP4?token=1", FileKind.VIDEO)))
        assertEquals(AacOdds.UNLIKELY, aacOdds(file("https://a.com/clip.webm", FileKind.VIDEO)))
        // Ni extension, ni type, ni adresse parlante : on ne sait pas, on tente.
        assertEquals(AacOdds.UNKNOWN, aacOdds(file("https://a.com/download?id=7", FileKind.VIDEO)))
        assertEquals(AacOdds.UNKNOWN, aacOdds(file("https://a.com/clip.3gp", FileKind.VIDEO, extension = "3gp")))
    }

    @Test
    fun lesExtractionsEnAttenteSontLesTelechargementsTerminesMarques() {
        val metas = listOf(meta(5, true), meta(4, false), meta(3, true), meta(2, true))
        // Le 2 n'est pas terminé ; le 4 n'est pas marqué ; l'ordre de la liste est gardé.
        assertEquals(listOf(5L, 3L), pendingExtractions(metas, completedIds = setOf(5L, 4L, 3L)).map { it.id })
    }

    @Test
    fun sansTelechargementTermineIlNyARienAExtraire() {
        val metas = listOf(meta(5, true), meta(3, true))
        assertTrue(pendingExtractions(metas, emptySet()).isEmpty())
        assertTrue(pendingExtractions(emptyList(), setOf(1L)).isEmpty())
        // Un téléchargement terminé mais non marqué « son seulement » n'est jamais touché.
        assertTrue(pendingExtractions(listOf(meta(1, false)), setOf(1L)).isEmpty())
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
