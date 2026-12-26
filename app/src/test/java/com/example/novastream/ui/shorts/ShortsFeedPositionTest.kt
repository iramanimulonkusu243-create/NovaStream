package com.example.novastream.ui.shorts

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortsFeedPositionTest {
    private val feed = "https://www.youtube.com/shorts"
    private val first = "https://www.youtube.com/shorts/aBcDeFgHiJk"
    private val second = "https://www.youtube.com/shorts/ZyXwVuTsRqP"

    @Test
    fun leDebutDuFilSansShortChoisiEstLePremier() {
        val position = ShortsFeedPosition()
        assertTrue(position.atFirst(feed))
        assertTrue(position.atFirst("$feed/"))
        assertTrue(position.atFirst("https://m.youtube.com/shorts"))
    }

    @Test
    fun lePremierShortVuAvantTouteActionEstRetenu() {
        val position = ShortsFeedPosition()
        position.onUrl(feed)
        position.onUrl(first)
        assertTrue(position.atFirst(first))
        // Un paramètre dans l'adresse ne change pas de Short.
        assertTrue(position.atFirst("$first?feature=share"))
        // Le Short suivant n'est pas le premier…
        position.onTouch()
        position.onUrl(second)
        assertFalse(position.atFirst(second))
        // … mais on est de nouveau au premier en revenant dessus.
        position.onUrl(first)
        assertTrue(position.atFirst(first))
    }

    @Test
    fun uneAdresseVueApresUnGesteNeDevientJamaisLePremierShort() {
        // YouTube ne met l'identifiant dans l'adresse qu'après un premier geste : le Short 2 n'est pas le premier.
        val position = ShortsFeedPosition()
        position.onUrl(feed)
        position.onTouch()
        position.onUrl(second)
        assertFalse(position.atFirst(second))
    }

    @Test
    fun uneActualisationOubliePremierShortEtGestes() {
        val position = ShortsFeedPosition()
        position.onUrl(first)
        position.onTouch()
        position.reset()
        assertFalse(position.atFirst(first))
        position.onUrl(second)
        assertTrue(position.atFirst(second))
    }

    @Test
    fun uneAutrePageDeYouTubeNEstPasLeDebutDuFil() {
        val position = ShortsFeedPosition()
        position.onUrl("https://www.youtube.com/@canal")
        assertFalse(position.atFirst("https://www.youtube.com/@canal"))
        assertFalse(position.atFirst("https://www.youtube.com/watch?v=aBcDeFgHiJk"))
        assertFalse(position.atFirst("https://exemple.org/shorts"))
    }
}
