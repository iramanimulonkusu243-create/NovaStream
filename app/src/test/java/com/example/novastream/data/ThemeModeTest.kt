package com.example.novastream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test
    fun leThemeDuTelephoneEstLeDefaut() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.Default)
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage(""))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("violet"))
    }

    @Test
    fun unChoixDejaEnregistreEstConserve() {
        // Les personnes qui avaient choisi « Clair » ou « Sombre » gardent leur choix après la mise à jour.
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorage("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage("dark"))
    }

    @Test
    fun parDefautLApplicationSuitLeModeSombreDuTelephone() {
        assertTrue(ThemeMode.Default.isDark(systemInDarkTheme = true))
        assertFalse(ThemeMode.Default.isDark(systemInDarkTheme = false))
    }

    @Test
    fun chaqueModeSeRetrouveAPartirDeSaValeurEnregistree() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.fromStorage(it.storageValue)) }
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorage("dark"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorage("system"))
    }

    @Test
    fun lesValeursEnregistreesSontDistinctes() {
        assertEquals(ThemeMode.entries.size, ThemeMode.entries.map { it.storageValue }.toSet().size)
    }

    @Test
    fun clairResteClairMemeSiLeTelephoneEstEnModeSombre() {
        assertFalse(ThemeMode.LIGHT.isDark(systemInDarkTheme = true))
        assertFalse(ThemeMode.LIGHT.isDark(systemInDarkTheme = false))
    }

    @Test
    fun sombreResteSombreMemeSiLeTelephoneEstEnModeClair() {
        assertTrue(ThemeMode.DARK.isDark(systemInDarkTheme = false))
        assertTrue(ThemeMode.DARK.isDark(systemInDarkTheme = true))
    }

    @Test
    fun systemSuitLeTelephone() {
        assertTrue(ThemeMode.SYSTEM.isDark(systemInDarkTheme = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemInDarkTheme = false))
    }
}
