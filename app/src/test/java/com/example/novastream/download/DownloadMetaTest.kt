package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadMetaTest {
    private fun meta(id: Long, title: String = "Titre $id") = DownloadMeta(
        id = id,
        title = title,
        kind = FileKind.VIDEO,
        quality = "720P HD",
        posterUrl = "https://a.com/p$id.jpg",
        pageUrl = "https://a.com/page$id",
        createdAt = 1_000L + id
    )

    @Test
    fun uneListeEcriteSeRelitIdentique() {
        val list = listOf(meta(1), meta(2, "Été à Paris"))
        assertEquals(list, parseDownloadMetaList(writeDownloadMetaList(list)))
    }

    @Test
    fun uneListeIllisibleDonneUneListeVide() {
        assertTrue(parseDownloadMetaList(null).isEmpty())
        assertTrue(parseDownloadMetaList("").isEmpty())
        assertTrue(parseDownloadMetaList("pas du json").isEmpty())
    }

    @Test
    fun unElementSansNumeroEstIgnoreEtUneFamilleInconnueDevientAutre() {
        val raw = """[{"title":"sans numéro"},{"id":5,"title":"ok","kind":"MACHIN"},{"id":-3,"title":"négatif"}]"""
        val list = parseDownloadMetaList(raw)
        assertEquals(1, list.size)
        assertEquals(5L, list[0].id)
        assertEquals(FileKind.OTHER, list[0].kind)
    }

    @Test
    fun unNouvelElementPasseEnTeteEtRemplaceLAncienDuMemeNumero() {
        val list = listOf(meta(1), meta(2))
        val updated = withMeta(list, meta(2, "Nouveau"))
        assertEquals(listOf(2L, 1L), updated.map { it.id })
        assertEquals("Nouveau", updated[0].title)
    }

    @Test
    fun laListeEstLimitee() {
        var list = emptyList<DownloadMeta>()
        for (id in 1L..(MAX_DOWNLOAD_META + 20L)) list = withMeta(list, meta(id))
        assertEquals(MAX_DOWNLOAD_META, list.size)
        assertEquals(MAX_DOWNLOAD_META + 20L, list.first().id)
    }

    @Test
    fun retirerEtRenommerNeToucheQueLeBonElement() {
        val list = listOf(meta(1), meta(2), meta(3))
        assertEquals(listOf(1L, 3L), withoutMeta(list, 2).map { it.id })
        val renamed = withTitle(list, 3, "Autre nom")
        assertEquals(listOf("Titre 1", "Titre 2", "Autre nom"), renamed.map { it.title })
    }

    @Test
    fun laCaseSonSeulementSeRelitEtSeConserveAuRenommage() {
        val audio = meta(7).copy(extractAudio = true)
        val back = parseDownloadMetaList(writeDownloadMetaList(listOf(audio, meta(8)))).associateBy { it.id }
        assertTrue(back.getValue(7L).extractAudio)
        assertTrue(!back.getValue(8L).extractAudio)
        assertTrue(withTitle(listOf(audio), 7, "Autre nom")[0].extractAudio)
    }

    @Test
    fun laCaseSonSeulementNEstEcriteQueQuandElleEstCochee() {
        // Les téléchargements ordinaires gardent exactement la même forme qu'avant l'extraction du son.
        assertTrue(!meta(1).toJson().has("extract"))
        assertTrue(meta(1).copy(extractAudio = true).toJson().has("extract"))
        // Une donnée ancienne, sans la clé, se relit avec la case décochée.
        val old = parseDownloadMetaList("""[{"id":3,"title":"ancien","kind":"VIDEO"}]""")
        assertEquals(1, old.size)
        assertTrue(!old[0].extractAudio)
    }
}
