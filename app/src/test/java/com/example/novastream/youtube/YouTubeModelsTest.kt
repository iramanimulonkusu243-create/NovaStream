package com.example.novastream.youtube

import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeModelsTest {
    @Test
    fun laMiniatureLegereEstLaQualiteMoyenne() {
        assertEquals(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg",
            lighterThumbnail("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg")
        )
        assertEquals(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg",
            lighterThumbnail("https://i.ytimg.com/vi/dQw4w9WgXcQ/maxresdefault.jpg")
        )
        assertEquals(
            "https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault_live.jpg",
            lighterThumbnail("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault_live.jpg")
        )
    }

    @Test
    fun lesAutresMiniaturesNeChangentPas() {
        val medium = "https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg"
        assertEquals(medium, lighterThumbnail(medium))
        val other = "https://exemple.com/vi/dQw4w9WgXcQ/hqdefault.jpg"
        assertEquals(other, lighterThumbnail(other))
        assertEquals("", lighterThumbnail(""))
    }

    @Test
    fun lesMiniaturesEssayentLaPlusNetteEnPremier() {
        assertEquals(
            listOf(
                "https://i.ytimg.com/vi_webp/dQw4w9WgXcQ/maxresdefault.webp",
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/sddefault.jpg",
                "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"
            ),
            thumbnailCandidates("dQw4w9WgXcQ")
        )
    }

    @Test
    fun lEconomieDeDonneesNeGardeQueLaMiniatureLegere() {
        assertEquals(
            listOf("https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg"),
            thumbnailCandidates("dQw4w9WgXcQ", dataSaver = true)
        )
    }

    @Test
    fun lesPetitesVignettesNeTelechargentQuUneImageMoyenne() {
        assertEquals(
            listOf("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"),
            thumbnailCandidates("dQw4w9WgXcQ", compact = true)
        )
        // L'économie de données passe avant : la plus légère des images.
        assertEquals(
            listOf("https://i.ytimg.com/vi/dQw4w9WgXcQ/mqdefault.jpg"),
            thumbnailCandidates("dQw4w9WgXcQ", dataSaver = true, compact = true)
        )
    }

    @Test
    fun lIdentifiantDeLaVideoSeRetrouveDansUneMiniature() {
        assertEquals("dQw4w9WgXcQ", videoIdFromThumbnailUrl("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"))
        assertEquals("a-b_c-d_e-f", videoIdFromThumbnailUrl("https://i.ytimg.com/vi_webp/a-b_c-d_e-f/maxresdefault.webp"))
        assertEquals(null, videoIdFromThumbnailUrl(""))
        assertEquals(null, videoIdFromThumbnailUrl("https://exemple.com/vi/dQw4w9WgXcQ/hqdefault.jpg"))
        assertEquals(null, videoIdFromThumbnailUrl("https://i.ytimg.com/vi/court/hqdefault.jpg"))
        assertEquals(null, videoIdFromThumbnailUrl("http://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg"))
    }

    @Test
    fun laDerniereMiniatureExisteToujours() {
        // « hqdefault » est la seule qui existe pour toutes les vidéos : c'est le dernier recours de la chaîne.
        assertEquals("https://i.ytimg.com/vi/a-b_c-d_e-f/hqdefault.jpg", thumbnailCandidates("a-b_c-d_e-f").last())
    }

    @Test
    fun laPhotoDeChaineEstReduite() {
        assertEquals(
            "https://yt3.ggpht.com/abc=s120-c-k-c0x00ffffff-no-rj",
            smallerAvatar("https://yt3.ggpht.com/abc=s240-c-k-c0x00ffffff-no-rj")
        )
        assertEquals(
            "https://yt3.ggpht.com/abc=s64-c-k",
            smallerAvatar("https://yt3.ggpht.com/abc=s800-c-k", pixels = 64)
        )
    }

    @Test
    fun uneAdresseInconnueResteTelle() {
        val other = "https://exemple.com/photo=s240-c"
        assertEquals(other, smallerAvatar(other))
        assertEquals("https://yt3.ggpht.com/sans-taille", smallerAvatar("https://yt3.ggpht.com/sans-taille"))
    }

    @Test
    fun lesResultatsExposentLesVideosSeules() {
        val video = youTubePlaceholder("dQw4w9WgXcQ")
        val playlist = YouTubePlaylist("PLabcdefghij1234567890", "Mix", "C", "UC", "", null)
        val result = YouTubeFeedResult(listOf(video, playlist, video.copy(id = "a-b_c-d_e-f")), null)
        assertEquals(listOf("dQw4w9WgXcQ", "a-b_c-d_e-f"), result.videos.map { it.id })
        assertEquals(3, result.items.size)
    }
}
