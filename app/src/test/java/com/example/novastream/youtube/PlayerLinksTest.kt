package com.example.novastream.youtube

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerLinksTest {

    private val current = "aaaaaaaaaaa"
    private val other = "dQw4w9WgXcQ"

    private fun classify(url: String) = classifyPlayerLink(url, current)

    @Test
    fun lesAdressesDeLectureDUneAutreVideoSeLisentDansLApplication() {
        listOf(
            "https://www.youtube.com/watch?v=$other",
            "https://m.youtube.com/watch?feature=share&v=$other&t=10s",
            "https://youtube.com/watch?v=$other#t=5",
            "https://www.youtube.com/watch/?v=$other",
            "https://youtu.be/$other?t=5",
            "http://youtu.be/$other",
            "https://www.youtube.com/shorts/$other",
            "https://www.youtube.com/embed/$other?rel=0",
            "https://www.youtube-nocookie.com/embed/$other",
            "https://www.youtube.com/live/$other?feature=share",
            "HTTPS://WWW.YOUTUBE.COM/watch?v=$other"
        ).forEach { assertEquals(it, PlayerLink.Video(other), classify(it)) }
    }

    @Test
    fun laVideoEnCoursOuvreLaPageDansLeNavigateurIntegre() {
        val title = "https://www.youtube.com/watch?v=$current"
        assertEquals(PlayerLink.Page(title), classify(title))
        assertEquals(PlayerLink.Page("https://youtu.be/$current"), classify("https://youtu.be/$current"))
    }

    @Test
    fun uneChaineOuUneListeOuvrentLaPageDansLeNavigateurIntegre() {
        listOf(
            "https://www.youtube.com/channel/UCabcdefghijklmnopqrstuv",
            "https://www.youtube.com/@fallyipupa",
            "https://www.youtube.com/playlist?list=PLabcdefghijklmnop",
            "https://www.youtube.com/",
            "https://music.youtube.com/watch?v=$other"
        ).forEach { assertEquals(it, PlayerLink.Page(it), classify(it)) }
    }

    @Test
    fun unSiteQuiRessembleAYouTubeNEstPasYouTube() {
        listOf(
            "https://www.youtube.com.faux.example/watch?v=$other",
            "https://faux.example/watch?v=$other",
            "https://www.youtube.com@faux.example/watch?v=$other",
            "https://faux-youtu.be/$other"
        ).forEach { assertEquals(it, PlayerLink.Page(it), classify(it)) }
    }

    @Test
    fun unIdentifiantInvalideNEstPasUneVideo() {
        listOf(
            "https://www.youtube.com/watch?v=court",
            "https://www.youtube.com/watch?x=$other",
            "https://www.youtube.com/watch",
            "https://www.youtube.com/shorts/trop-court"
        ).forEach { assertEquals(it, PlayerLink.Page(it), classify(it)) }
    }

    @Test
    fun uneAdresseWebQuelconqueOuvreLeNavigateurIntegre() {
        val ad = "https://www.example.com/promo?ref=player"
        assertEquals(PlayerLink.Page(ad), classify("  $ad  "))
        assertEquals(PlayerLink.Page("http://www.example.com/"), classify("http://www.example.com/"))
    }

    @Test
    fun lesAutresSchemasSontIgnores() {
        listOf(
            "intent://scan/#Intent;scheme=zxing;end",
            "market://details?id=com.example",
            "javascript:alert(1)",
            "file:///etc/passwd",
            "about:blank",
            "data:text/html,<b>x</b>",
            "vnd.youtube://$other",
            "",
            "pas une adresse"
        ).forEach { assertEquals(it, PlayerLink.Ignore, classify(it)) }
    }
}
