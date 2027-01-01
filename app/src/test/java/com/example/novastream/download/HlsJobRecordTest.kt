package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsJobRecordTest {
    private fun record(id: Long, state: DownloadState = DownloadState.COMPLETED, uri: String? = "content://media/1") =
        HlsJobRecord(id, "Clip (720P).ts", state, 1000L, 2000L, "video/mp2t", 55L, uri)

    @Test
    fun lesNumerosDeFluxNeCroisentPasCeuxDAndroid() {
        assertFalse(isHlsJobId(1L))
        assertFalse(isHlsJobId(123_456L))
        assertTrue(isHlsJobId(HLS_ID_BASE + 1))
    }

    @Test
    fun lesEnregistrementsFontLeTourDuJson() {
        val list = listOf(record(HLS_ID_BASE + 2), record(HLS_ID_BASE + 1, DownloadState.FAILED, null))
        val back = parseHlsJobRecords(writeHlsJobRecords(list))
        assertEquals(list, back)
        assertNull(back[1].localUri)
        assertEquals(emptyList<HlsJobRecord>(), parseHlsJobRecords("pas du json"))
        assertEquals(emptyList<HlsJobRecord>(), parseHlsJobRecords(null))
    }

    @Test
    fun unNumeroQuiNEstPasUnNumeroDeFluxEstIgnore() {
        assertEquals(emptyList<HlsJobRecord>(), parseHlsJobRecords("""[{"id":5,"name":"a.ts","state":"COMPLETED"}]"""))
    }

    @Test
    fun lEntreeAffichePourLaListeDesTelechargements() {
        val entry = record(HLS_ID_BASE + 3, DownloadState.RUNNING, null).toEntry()
        assertEquals("Clip (720P).ts", entry.title)
        assertTrue(entry.active)
        assertEquals(0.5f, entry.progress!!, 0.001f)
        assertEquals("video/mp2t", entry.mimeType)
    }

    @Test
    fun unTelechargementInterrompuPasseEnEchec() {
        val list = markInterrupted(
            listOf(
                record(HLS_ID_BASE + 1, DownloadState.RUNNING, null),
                record(HLS_ID_BASE + 2, DownloadState.PENDING, null),
                record(HLS_ID_BASE + 3)
            )
        )
        assertEquals(listOf(DownloadState.FAILED, DownloadState.FAILED, DownloadState.COMPLETED), list.map { it.state })
    }

    @Test
    fun laListeGardeLesPlusRecentsSansDoublon() {
        var list = emptyList<HlsJobRecord>()
        for (i in 1..(MAX_HLS_RECORDS + 20)) list = withHlsRecord(list, record(HLS_ID_BASE + i))
        assertEquals(MAX_HLS_RECORDS, list.size)
        assertEquals(HLS_ID_BASE + MAX_HLS_RECORDS + 20, list.first().id)
        val again = withHlsRecord(list, record(list.last().id, DownloadState.FAILED))
        assertEquals(DownloadState.FAILED, again.first().state)
        assertEquals(MAX_HLS_RECORDS, again.size)
    }

    @Test
    fun lExtensionDuFichierSuitLeFormatDesMorceaux() {
        assertEquals("Clip (720P).mp4", withHlsExtension("Clip (720P).ts", "mp4"))
        assertEquals("Clip.ts", withHlsExtension("Clip.ts", "ts"))
        assertEquals("Clip 2.0.ts", withHlsExtension("Clip 2.0", "ts"))
        assertEquals("Clip.mp4", withHlsExtension(" Clip.mp4 ", "mp4"))
    }

    @Test
    fun unNomLibreEstChoisiAvecUnCompteur() {
        val taken = setOf("Clip.ts", "Clip (1).ts")
        assertEquals("Clip (2).ts", uniqueFileName("Clip.ts") { it in taken })
        assertEquals("Autre.ts", uniqueFileName("Autre.ts") { it in taken })
        assertEquals("Sans (1)", uniqueFileName("Sans") { it == "Sans" })
    }
}
