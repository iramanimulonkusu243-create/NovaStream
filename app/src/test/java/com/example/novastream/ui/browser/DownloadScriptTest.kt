package com.example.novastream.ui.browser

import com.example.novastream.download.YOUTUBE_DOMAINS
import com.example.novastream.download.isYouTubeHost
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Le script du bouton de téléchargement est du JavaScript écrit dans une chaîne Kotlin « brute » : ces tests vérifient que
 * rien n'y est déformé en route (marqueurs, « $ », guillemets) et qu'il parle bien le même langage que l'application
 * (nom du pont, message de secours, liste des sites de YouTube où il ne s'installe jamais).
 */
class DownloadScriptTest {
    @Test
    fun leTexteDeLInfoBulleEstInsereEntreGuillemetsEtLeMarqueurDisparait() {
        val script = downloadButtonsScript("Télécharger")
        assertFalse(script.contains("__NOVA_LABEL__"))
        assertTrue(script.contains("var LABEL = \"Télécharger\";"))
    }

    @Test
    fun unTexteAvecGuillemetsBarreInverseOuBaliseNeCassePasLeScript() {
        val script = downloadButtonsScript("a\"b\\c</script>\u2028")
        assertTrue(script, script.contains("var LABEL = \"a\\\"b\\\\c<\\/script>\\u2028\";"))
        // Une ligne de script ne contient jamais de vrai saut de ligne dans la valeur du texte.
        assertFalse(script.contains("\u2028"))
    }

    @Test
    fun leTexteEstLimiteA40Caracteres() {
        val script = downloadButtonsScript("x".repeat(100))
        assertTrue(script.contains("var LABEL = \"" + "x".repeat(40) + "\";"))
    }

    @Test
    fun lePontEtLeMessageDeSecoursPortentLesNomsQueLApplicationEcoute() {
        assertEquals("NovaDownload", DOWNLOAD_BRIDGE_NAME)
        assertEquals("NOVA_DL:", DOWNLOAD_CONSOLE_PREFIX)
        val script = downloadButtonsScript("Télécharger")
        assertTrue(script.contains("window.$DOWNLOAD_BRIDGE_NAME"))
        assertTrue(script.contains("console.log('$DOWNLOAD_CONSOLE_PREFIX'"))
        assertTrue(script.contains("window.__novaPick"))
    }

    @Test
    fun leScriptNeSInstallePasSurLesSitesDeYouTubeEtCetteListeEstCelleDeLApplication() {
        val script = downloadButtonsScript("Télécharger")
        // Les « $ » du script (fin d'expression régulière) arrivent intacts : Kotlin ne les a pas pris pour un modèle de texte.
        val expected = YOUTUBE_DOMAINS.joinToString("|") { it.replace(".", "\\.") }
        assertTrue(script, script.contains("($expected)\$/.test(hostName)"))
        for (domain in YOUTUBE_DOMAINS) assertTrue(domain, isYouTubeHost(domain))
    }

    @Test
    fun leScriptNeSeLanceQueSurLesPagesWebEtNeTouchePasAuxRetoursALaLigneDuTexte() {
        val script = downloadButtonsScript("Télécharger")
        assertTrue(script.contains("protocol !== 'http:' && protocol !== 'https:'"))
        // Un seul lancement par page : la garde est posée avant toute installation.
        assertTrue(script.indexOf("window.__novaDownloads") < script.indexOf("function boot()"))
    }

    @Test
    fun leScriptNAUtiliseNiRequestAnimationFrameNiIntersectionObserverQuiNeTournentPasQuandLeWebViewSeCroitCache() {
        val script = downloadButtonsScript("Télécharger")
        // On cherche l'usage, pas la mention dans un commentaire : un appel est suivi d'une parenthèse ou de « new ».
        assertFalse(script.contains("requestAnimationFrame("))
        assertFalse(script.contains("new IntersectionObserver"))
    }

    @Test
    fun lesAccoladesEtParenthesesDuScriptSontEquilibrees() {
        val script = downloadButtonsScript("Télécharger")
        // Contrôle grossier mais utile contre une coupure ou un doublon de texte : les cadres de code sont fermés.
        assertEquals(script.count { it == '{' }, script.count { it == '}' })
        assertEquals(script.count { it == '(' }, script.count { it == ')' })
    }
    @Test
    fun lesExpressionsRegulieresDesManifestesEtFichiersDirectsEchappentLePointUneSeuleFois() {
        val script = downloadButtonsScript("Télécharger")
        // Dans une chaîne Kotlin brute, le JavaScript doit contenir `\\.` pour matcher un point littéral.
        assertTrue(script.contains("if (/\\\\.(m3u8|mpd)(?:$|[?#])/i.test(address))"))
        assertTrue(script.contains("return /\\\\.(mp4|m4v|webm|mov|mp3|m4a|aac|wav|ogg|opus)(?:$|[?#])/i.test(item.url);"))
        assertFalse(script.contains("/\\\\\\\\.(m3u8|mpd)"))
    }

}
