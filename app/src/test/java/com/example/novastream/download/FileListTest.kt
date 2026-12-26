package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

class FileListTest {
    private fun entry(
        id: Long = 12L,
        title: String = "Clip (720P HD).mp4",
        state: DownloadState = DownloadState.COMPLETED,
        bytes: Long = 100L,
        total: Long = 100L,
        mime: String? = "video/mp4",
        modified: Long = 1_000L
    ) = DownloadEntry(id, title, state, bytes, total, mime, modified)

    private fun meta(title: String = "Mon clip", kind: FileKind = FileKind.VIDEO) =
        DownloadMeta(12L, title, kind, "720P HD", "https://img.example.com/p.jpg", "https://example.com/page", 5L)

    private fun item(title: String, modified: Long, size: Long) =
        fileItemOf(entry(id = modified, title = "$title.mp4", total = size, modified = modified), null)

    @Test
    fun leNomAffichePerdSonExtension() {
        assertEquals("Clip 720P", displayNameOf("Clip 720P.mp4"))
        assertEquals("archive", displayNameOf("archive"))
        assertEquals("Mon.film.final", displayNameOf("Mon.film.final.mkv"))
        assertEquals("notes v2", displayNameOf("notes v2"))
        assertEquals(".mp4", displayNameOf(".mp4"))
    }

    @Test
    fun uneLigneAvecSesInformationsNovaStream() {
        val result = fileItemOf(entry(), meta())
        assertEquals("d12", result.key)
        assertEquals("Mon clip", result.title)
        assertEquals(FileKind.VIDEO, result.kind)
        assertEquals("mp4", result.extension)
        assertEquals("720P HD", result.quality)
        assertEquals("https://img.example.com/p.jpg", result.posterUrl)
        assertEquals("https://example.com/page", result.pageUrl)
        assertEquals(12L, result.downloadId)
        assertEquals(null, result.uri)
    }

    @Test
    fun sansInformationsNovaStreamLeNomVientDuGestionnaire() {
        val result = fileItemOf(entry(title = "Rapport annuel.pdf", mime = "application/pdf"), null)
        assertEquals("Rapport annuel", result.title)
        assertEquals(FileKind.DOCUMENT, result.kind)
        assertEquals("pdf", result.extension)
        assertEquals("", result.quality)
        assertEquals("", result.posterUrl)
    }

    @Test
    fun uneTailleTotaleInconnueUtiliseLesOctetsRecus() {
        assertEquals(100L, fileItemOf(entry(bytes = 100L, total = -1L), null).sizeBytes)
        assertEquals(500L, fileItemOf(entry(bytes = 100L, total = 500L), null).sizeBytes)
    }

    @Test
    fun letypeInconnuDuGestionnaireReprendCeluiDeNovaStream() {
        val unknown = fileItemOf(entry(title = "fichier", mime = null), meta(kind = FileKind.AUDIO))
        assertEquals(FileKind.AUDIO, unknown.kind)
        // Un type reconnu par Android l'emporte sur celui qui avait été noté.
        val recognised = fileItemOf(entry(title = "fichier.mp3", mime = "audio/mpeg"), meta(kind = FileKind.VIDEO))
        assertEquals(FileKind.AUDIO, recognised.kind)
    }

    @Test
    fun leTriParDateMetLesRecentsEnPremier() {
        val list = listOf(item("a", 1, 10), item("b", 3, 10), item("c", 2, 10))
        assertEquals(listOf("b", "c", "a"), sortItems(list, SortOrder.DATE).map { it.title })
    }

    @Test
    fun leTriParNomIgnoreLesMajusculesEtGardeLaDateEnCasDEgalite() {
        val list = listOf(item("banane", 1, 10), item("Abricot", 2, 10), item("cerise", 3, 10), item("abricot", 4, 10))
        assertEquals(listOf("abricot", "Abricot", "banane", "cerise"), sortItems(list, SortOrder.NAME).map { it.title })
    }

    @Test
    fun leTriParTaillePlaceLesPlusGrosEnPremier() {
        val list = listOf(item("petit", 1, 10), item("gros", 2, 900), item("moyen", 3, 50), item("autre", 4, 50))
        assertEquals(listOf("gros", "autre", "moyen", "petit"), sortItems(list, SortOrder.SIZE).map { it.title })
    }

    @Test
    fun laDateDependDuFuseauHoraire() {
        val millis = Instant.parse("2026-12-19T23:30:00Z").toEpochMilli()
        assertEquals("2026-12-19", fileDateText(millis, TimeZone.getTimeZone("UTC")))
        assertEquals("2026-12-20", fileDateText(millis, TimeZone.getTimeZone("Africa/Bujumbura")))
        assertEquals("", fileDateText(0L))
    }

    @Test
    fun laLigneDInformationsSautePartiesInconnues() {
        val millis = Instant.parse("2026-12-19T10:00:00Z").toEpochMilli()
        val utc = TimeZone.getTimeZone("UTC")
        assertEquals("61.62 MB | MP4 | 2026-12-19", fileInfoLine("61.62 MB", "mp4", millis, utc))
        assertEquals("MP4 | 2026-12-19", fileInfoLine("", "mp4", millis, utc))
        assertEquals("1 MB", fileInfoLine("1 MB", "", 0L, utc))
        assertEquals("", fileInfoLine("", "", 0L, utc))
    }

    @Test
    fun lesOngletsVideosEtMusiqueFiltrentParType() {
        assertTrue(FileKind.VIDEO.matches(FileFilter.VIDEOS))
        assertTrue(!FileKind.AUDIO.matches(FileFilter.VIDEOS))
        assertTrue(FileKind.AUDIO.matches(FileFilter.MUSIC))
        assertTrue(!FileKind.IMAGE.matches(FileFilter.MUSIC))
        FileKind.entries.forEach { assertTrue(it.matches(FileFilter.ALL)) }
    }

    private fun active(state: DownloadState, bytes: Long, total: Long, speed: Long = 0L) =
        activeItemOf(entry(state = state, bytes = bytes, total = total), meta(), speed)

    @Test
    fun unTelechargementEnAttenteOuSansReponseDuServeurAttend() {
        assertEquals(ActiveStatus.Waiting, activeStatusOf(active(DownloadState.PENDING, 0L, -1L)))
        assertEquals(ActiveStatus.Waiting, activeStatusOf(active(DownloadState.RUNNING, 0L, -1L)))
    }

    @Test
    fun unTelechargementEnCoursMontreVitesseEtTempsRestant() {
        val status = activeStatusOf(active(DownloadState.RUNNING, 400_000L, 1_000_000L, speed = 100_000L))
        assertEquals(ActiveStatus.Running(100_000L, 6L), status)
        // Vitesse encore inconnue : pas de temps restant.
        assertEquals(ActiveStatus.Running(0L, null), activeStatusOf(active(DownloadState.RUNNING, 400_000L, 1_000_000L)))
        // Taille totale inconnue : pas de temps restant non plus.
        assertEquals(ActiveStatus.Running(50_000L, null), activeStatusOf(active(DownloadState.RUNNING, 400_000L, -1L, speed = 50_000L)))
    }

    @Test
    fun enPauseEtEchecSontDistingues() {
        assertEquals(ActiveStatus.Paused, activeStatusOf(active(DownloadState.PAUSED, 10L, 100L)))
        assertEquals(ActiveStatus.Failed, activeStatusOf(active(DownloadState.FAILED, 10L, 100L)))
    }

    @Test
    fun laLigneEnCoursPorteNomQualiteEtAvancement() {
        val result = active(DownloadState.RUNNING, 250L, 1_000L, speed = 10L)
        assertEquals("Mon clip", result.title)
        assertEquals("720P HD", result.quality)
        assertEquals(0.25f, result.progress ?: -1f, 0.0001f)
        assertEquals(null, active(DownloadState.RUNNING, 250L, -1L).progress)
    }

    @Test
    fun unTelechargementSonSeulementAnnonceM4aAuLieuDeLaQualite() {
        val normal = active(DownloadState.RUNNING, 250L, 1_000L)
        assertEquals(false, normal.audioOnly)
        assertEquals("720P HD", normal.badge)
        val audio = activeItemOf(
            entry(state = DownloadState.RUNNING, bytes = 250L, total = 1_000L),
            meta().copy(extractAudio = true),
            0L
        )
        assertEquals(true, audio.audioOnly)
        assertEquals("M4A", audio.badge)
        // Sans donnée enregistrée pour ce téléchargement : jamais « son seulement ».
        assertEquals(false, activeItemOf(entry(), null, 0L).audioOnly)
    }

    @Test
    fun unCheminLocalSeDecodeEtUneAdresseContentNeDitRien() {
        assertEquals(
            "/storage/emulated/0/Download/NovaStream/Mon clip.mp4",
            pathOfLocalUri("file:///storage/emulated/0/Download/NovaStream/Mon%20clip.mp4")
        )
        assertEquals("", pathOfLocalUri("content://downloads/all_downloads/12"))
        assertEquals("", pathOfLocalUri(null))
        assertEquals("", pathOfLocalUri(""))
        assertEquals("", pathOfLocalUri("file://%zz"))
    }

    @Test
    fun laLigneIndiqueLEmplacementEtSiElleEstPriveeSonIdentifiant() {
        val withPath = fileItemOf(entry().copy(localUri = "file:///storage/emulated/0/Movies/NovaStream/a.mp4"), null)
        assertEquals("/storage/emulated/0/Movies/NovaStream/a.mp4", withPath.path)
        assertEquals(null, withPath.privateId)
        assertEquals("abc-1", withPath.copy(key = "pabc-1").privateId)
        assertEquals(null, withPath.copy(key = "shttps://x").privateId)
    }

    @Test
    fun unStatutEnregistreEstUneLigneSansTailleConnue() {
        val image = savedStatusItemOf("content://media/external/images/media/7", "Statut 1.jpg", "image/jpeg", 9_000L)
        assertEquals("scontent://media/external/images/media/7", image.key)
        assertEquals("Statut 1", image.title)
        assertEquals(FileKind.IMAGE, image.kind)
        assertEquals("jpg", image.extension)
        assertEquals(0L, image.sizeBytes)
        assertEquals(9_000L, image.modifiedAt)
        assertEquals(null, image.downloadId)
        assertEquals("content://media/external/images/media/7", image.uri)
        // Une adresse content:// ne donne pas de dossier ; une adresse file:// en donne un.
        assertEquals("", image.path)
        assertEquals(null, image.privateId)
        val video = savedStatusItemOf("file:///storage/emulated/0/Movies/NovaStream/Statut%202.mp4", "Statut 2.mp4", "video/mp4", 1L)
        assertEquals(FileKind.VIDEO, video.kind)
        assertEquals("/storage/emulated/0/Movies/NovaStream/Statut 2.mp4", video.path)
        // Le type inconnu se déduit de l'extension du nom.
        assertEquals(FileKind.VIDEO, savedStatusItemOf("file:///a", "clip.mp4", "", 1L).kind)
    }
}
