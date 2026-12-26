package com.example.novastream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLanguageTest {
    @Test
    fun uneEtiquetteConnueDonneSaLangue() {
        assertEquals(AppLanguage.FRENCH, AppLanguage.fromTag("fr"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromTag("en"))
    }

    @Test
    fun uneEtiquetteAbsenteOuInconnueSuitLeTelephone() {
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(null))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag(""))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("sw"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromTag("FR"))
    }

    @Test
    fun suivreLeTelephoneNAUneAucuneEtiquette() {
        assertNull(AppLanguage.SYSTEM.tag)
    }

    @Test
    fun chaqueLangueAUneEtiquetteUnique() {
        val tags = AppLanguage.entries.mapNotNull { it.tag }
        assertEquals(tags.size, tags.toSet().size)
        assertTrue(tags.all { it.length == 2 })
        // Chaque étiquette enregistrée retrouve bien sa langue (aller-retour).
        AppLanguage.entries.forEach { assertEquals(it, AppLanguage.fromTag(it.tag)) }
    }
}
