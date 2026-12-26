package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveFolderTest {
    @Test
    fun surAndroid9EtMoinsChaqueTypeAEnPlusDeTelechargementsSonDossier() {
        assertEquals(listOf(SaveFolder.DOWNLOADS, SaveFolder.MOVIES), SaveFolder.optionsFor(FileKind.VIDEO, 28))
        assertEquals(listOf(SaveFolder.DOWNLOADS, SaveFolder.MUSIC), SaveFolder.optionsFor(FileKind.AUDIO, 24))
        assertEquals(listOf(SaveFolder.DOWNLOADS, SaveFolder.PICTURES), SaveFolder.optionsFor(FileKind.IMAGE, 26))
        assertEquals(listOf(SaveFolder.DOWNLOADS, SaveFolder.DOCUMENTS), SaveFolder.optionsFor(FileKind.DOCUMENT, 28))
        assertEquals(listOf(SaveFolder.DOWNLOADS), SaveFolder.optionsFor(FileKind.ARCHIVE, 28))
        assertEquals(listOf(SaveFolder.DOWNLOADS), SaveFolder.optionsFor(FileKind.APP, 28))
        assertEquals(listOf(SaveFolder.DOWNLOADS), SaveFolder.optionsFor(FileKind.OTHER, 28))
    }

    @Test
    fun surAndroid10EtPlusSeulTelechargementsEstProposeCarLeRestePlanteraitLeTelechargement() {
        for (sdk in listOf(29, 30, 33, 34, 36)) {
            for (kind in FileKind.entries) {
                assertEquals("kind=$kind sdk=$sdk", listOf(SaveFolder.DOWNLOADS), SaveFolder.optionsFor(kind, sdk))
            }
        }
    }

    @Test
    fun laLimiteEstAndroid10() {
        assertEquals(29, DOWNLOADS_ONLY_FROM_SDK)
        assertEquals(2, SaveFolder.optionsFor(FileKind.VIDEO, DOWNLOADS_ONLY_FROM_SDK - 1).size)
        assertEquals(1, SaveFolder.optionsFor(FileKind.VIDEO, DOWNLOADS_ONLY_FROM_SDK).size)
    }

    @Test
    fun telechargementsEstToujoursLePremierChoixDoncLeChoixParDefaut() {
        for (sdk in listOf(24, 28, 29, 36)) {
            for (kind in FileKind.entries) {
                assertEquals(SaveFolder.DOWNLOADS, SaveFolder.optionsFor(kind, sdk).first())
            }
        }
    }

    @Test
    fun unChoixEnregistreEstGardeSiLeTelephoneLePermetEtCorrigeSinon() {
        assertEquals(SaveFolder.MOVIES, SaveFolder.usable(SaveFolder.MOVIES, FileKind.VIDEO, 28))
        // Le téléphone a été mis à jour vers Android 10 : Films n'est plus accepté.
        assertEquals(SaveFolder.DOWNLOADS, SaveFolder.usable(SaveFolder.MOVIES, FileKind.VIDEO, 34))
        // Un dossier qui n'a pas de sens pour ce type de fichier est écarté.
        assertEquals(SaveFolder.DOWNLOADS, SaveFolder.usable(SaveFolder.MUSIC, FileKind.VIDEO, 28))
        // Rien d'enregistré : Téléchargements.
        assertEquals(SaveFolder.DOWNLOADS, SaveFolder.usable(null, FileKind.AUDIO, 28))
        assertEquals(SaveFolder.DOWNLOADS, SaveFolder.usable(null, FileKind.AUDIO, 36))
    }

    @Test
    fun lesIdentifiantsEnregistresSontUniquesEtRelus() {
        val ids = SaveFolder.entries.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        for (folder in SaveFolder.entries) assertEquals(folder, SaveFolder.fromId(folder.id))
        assertNull(SaveFolder.fromId(null))
        assertNull(SaveFolder.fromId("inconnu"))
    }

    @Test
    fun lesNomsDeDossiersPublicsSontCeuxDAndroid() {
        assertEquals(
            listOf("Download", "Movies", "Music", "Pictures", "Documents"),
            SaveFolder.entries.map { it.publicDir }
        )
        assertTrue(SAVE_SUBFOLDER.isNotBlank() && !SAVE_SUBFOLDER.contains('/'))
    }
}
