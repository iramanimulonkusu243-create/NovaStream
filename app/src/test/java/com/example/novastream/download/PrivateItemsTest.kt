package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivateItemsTest {
    private fun item(id: String = "3f2a9c1e-7b44-4d0e-9a55-0c1d2e3f4a5b") =
        PrivateItem(id, "Mon clip", FileKind.VIDEO, "video/mp4", "mp4", 123_456L, "720P HD", 99L)

    @Test
    fun unNomDeFichierSurNeContientQueLettresChiffresEtTirets() {
        assertTrue(isSafePrivateId("3f2a9c1e-7b44-4d0e-9a55-0c1d2e3f4a5b"))
        assertTrue(isSafePrivateId("abc123"))
        assertFalse(isSafePrivateId(""))
        assertFalse(isSafePrivateId("../secret"))
        assertFalse(isSafePrivateId("a/b"))
        assertFalse(isSafePrivateId("a.b"))
        assertFalse(isSafePrivateId("a b"))
        assertFalse(isSafePrivateId("x".repeat(65)))
    }

    @Test
    fun laListeSEcritEtSeRelitSansPerte() {
        val items = listOf(item(), item("abc-123").copy(title = "Musique", kind = FileKind.AUDIO, quality = ""))
        assertEquals(items, parsePrivateItems(writePrivateItems(items)))
    }

    @Test
    fun uneListeIllisibleOuVideDonneUneListeVide() {
        assertEquals(emptyList<PrivateItem>(), parsePrivateItems(null))
        assertEquals(emptyList<PrivateItem>(), parsePrivateItems(""))
        assertEquals(emptyList<PrivateItem>(), parsePrivateItems("pas du json"))
    }

    @Test
    fun uneEntreeAuNomDangereuxEstIgnoree() {
        val raw = """[{"id":"../../etc/passwd","title":"x"},{"id":"ok-1","title":"bon","kind":"IMAGE"}]"""
        val parsed = parsePrivateItems(raw)
        assertEquals(listOf("ok-1"), parsed.map { it.id })
        assertEquals(FileKind.IMAGE, parsed.single().kind)
    }

    @Test
    fun unTypeInconnuDevientAutre() {
        val parsed = parsePrivateItems("""[{"id":"a1","title":"t","kind":"INCONNU"}]""")
        assertEquals(FileKind.OTHER, parsed.single().kind)
    }

    @Test
    fun laLigneDeMesDossiersPorteLAdresseDuFichierPrive() {
        val row = privateFileItemOf(item(), "file:///data/private/x")
        assertEquals("p3f2a9c1e-7b44-4d0e-9a55-0c1d2e3f4a5b", row.key)
        assertEquals("Mon clip", row.title)
        assertEquals("file:///data/private/x", row.uri)
        assertEquals(null, row.downloadId)
        assertEquals(99L, row.modifiedAt)
        assertEquals("720P HD", row.quality)
    }
}
