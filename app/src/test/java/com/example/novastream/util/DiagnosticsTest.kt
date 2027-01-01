package com.example.novastream.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsTest {

    // ----- Adresse sans paramètres -----

    @Test
    fun adresseSansSchemaNiParametres() {
        assertEquals("www.facebook.com/tr/", diagnosticAddress("https://www.facebook.com/tr/?id=1&ev=PageView#x"))
        assertEquals("m.facebook.com/", diagnosticAddress("https://m.facebook.com/?wtsid=rdr_secret"))
        assertEquals("z-m-static.xx.fbcdn.net/rsrc.php/v4/a.js", diagnosticAddress("https://z-m-static.xx.fbcdn.net/rsrc.php/v4/a.js"))
    }

    @Test
    fun adresseVideOuAbsente() {
        assertEquals("?", diagnosticAddress(null))
        assertEquals("?", diagnosticAddress("   "))
        assertEquals("?", diagnosticAddress("https://?seulement=des-parametres"))
    }

    @Test
    fun adresseTropLongueEstCoupee() {
        assertEquals(160, diagnosticAddress("https://exemple.net/" + "a".repeat(500)).length)
    }

    // ----- Adresse d'une navigation -----

    @Test
    fun uneNavigationHttpGardeSeulementLHoteEtLeChemin() {
        assertEquals("m.facebook.com/unified/login_via/app/", diagnosticNavigation("https://m.facebook.com/unified/login_via/app/?token=abc#x"))
        assertEquals("exemple.net/a", diagnosticNavigation("http://exemple.net/a?x=1"))
    }

    @Test
    fun uneNavigationVersUneApplicationNeGardeNiIdentifiantNiJeton() {
        assertEquals("fb:…", diagnosticNavigation("fb://profile/100012345678"))
        assertEquals("market:…", diagnosticNavigation("market://details?id=com.facebook.katana"))
        assertEquals("javascript:…", diagnosticNavigation("javascript:alert(document.cookie)"))
        assertEquals(
            "intent: (application com.facebook.katana)",
            diagnosticNavigation("intent://profile/1234#Intent;scheme=fb;package=com.facebook.katana;S.token=secret;end")
        )
        assertEquals("intent:…", diagnosticNavigation("intent://profile/1234#Intent;scheme=fb;end"))
    }

    @Test
    fun uneNavigationVideOuIncomprehensibleDonneUnPointDInterrogation() {
        assertEquals("about:blank", diagnosticNavigation("about:blank#blocked"))
        assertEquals("?", diagnosticNavigation(null))
        assertEquals("?", diagnosticNavigation("   "))
        assertEquals("?", diagnosticNavigation("pas une adresse"))
        assertEquals("?", diagnosticNavigation("un schéma:invalide"))
    }

    // ----- Texte sans paramètres d'adresse -----

    @Test
    fun lesParametresDUneAdresseCiteeSontRetires() {
        val message = "Loading the image 'https://www.google.cd/pagead/1p-user-list/1032622309/?random=17&cv=11&fst=1' violates the policy"
        assertEquals(
            "Loading the image 'https://www.google.cd/pagead/1p-user-list/1032622309/?…' violates the policy",
            scrubDiagnosticText(message)
        )
    }

    @Test
    fun lesNumerosDeLigneEtDeColonneApresUneAdresseSontGardes() {
        assertEquals(
            "at a (https://z-m-static.xx.fbcdn.net/rsrc.php/v4/a.js?…:62:1234)",
            scrubDiagnosticText("at a (https://z-m-static.xx.fbcdn.net/rsrc.php/v4/a.js?x=1&y=2:62:1234)")
        )
        assertEquals(
            "https://exemple.net/a.js?…:7",
            scrubDiagnosticText("https://exemple.net/a.js?jeton=abc:7")
        )
    }

    @Test
    fun unTexteSansParametreResteIdentique() {
        val pile = "TypeError: Cannot read properties of undefined (reading 'getElementsByTagName')\n" +
            "    at f (https://z-m-static.xx.fbcdn.net/rsrc.php/v4/a.js:62:1234)\n" +
            "    at https://z-m-static.xx.fbcdn.net/rsrc.php/v4/b.js:3:99"
        assertEquals(pile, scrubDiagnosticText(pile))
    }

    @Test
    fun leTexteEstCoupeEtNullDonneVide() {
        assertEquals(MAX_DIAGNOSTIC_TEXT, scrubDiagnosticText("x".repeat(5000)).length)
        assertEquals("", scrubDiagnosticText(null))
    }

    // ----- Liste de lignes -----

    @Test
    fun laListeGardeLesPremieresEtLesDernieresLignes() {
        var lines = emptyList<String>()
        for (n in 1..100) lines = appendDiagnostic(lines, "ligne $n")
        assertEquals(60, lines.size)
        assertEquals((1..20).map { "ligne $it" }, lines.take(20))
        assertEquals((61..100).map { "ligne $it" }, lines.takeLast(40))
    }

    @Test
    fun uneListeCourteEstConserveeEntiere() {
        val lines = appendDiagnostic(appendDiagnostic(emptyList(), "a"), "b")
        assertEquals(listOf("a", "b"), lines)
        assertTrue(appendDiagnostic(emptyList(), "x".repeat(5000)).single().length <= MAX_DIAGNOSTIC_TEXT)
    }

    // ----- Résultat de evaluateJavascript -----

    @Test
    fun lesGuillemetsJsonDuResultatSontRetires() {
        assertEquals("{\"etat\":\"complete\",\"elements\":12}", tidyJsResult("\"{\\\"etat\\\":\\\"complete\\\",\\\"elements\\\":12}\""))
        assertEquals("null", tidyJsResult("null"))
        assertEquals("", tidyJsResult(null))
        assertFalse(tidyJsResult("\"abc\"").contains('"'))
    }
}
