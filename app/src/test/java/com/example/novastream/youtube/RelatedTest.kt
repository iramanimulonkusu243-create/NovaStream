package com.example.novastream.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelatedTest {

    private fun video(
        id: String,
        title: String = "",
        channel: String = "",
        channelId: String = "",
        language: String = "",
        country: String = "",
        category: String = "",
        tags: List<String> = emptyList()
    ) = YouTubeVideo(
        id = id,
        title = title,
        channelTitle = channel,
        channelId = channelId,
        thumbnailUrl = "",
        viewCount = 0L,
        durationSeconds = 0L,
        publishedAt = "",
        categoryId = category,
        language = language,
        channelCountry = country,
        tags = tags
    )

    private val current = video(
        "current",
        title = "Fally Ipupa - Eloko Oyo (Clip officiel)",
        channel = "Fally Ipupa",
        channelId = "UC_fally",
        language = "fr",
        country = "CD",
        category = "10"
    )

    // ----- normalisation et mots du titre -----

    @Test
    fun normalizeTextEnleveAccentsMajusculesEtPonctuation() {
        assertEquals("ca va ete ecoute", normalizeText("  Ça va ! Été—ÉCOUTE  "))
        assertEquals("", normalizeText("!!! ???"))
    }

    @Test
    fun titleTokensIgnoreMotsCourantsChiffresEtMotsTropCourts() {
        assertEquals(
            setOf("fally", "ipupa", "eloko", "oyo"),
            titleTokens("Fally Ipupa - Eloko Oyo (Clip Officiel) HD 2026 [Lyrics] de la")
        )
        assertTrue(titleTokens("").isEmpty())
    }

    // ----- artiste probable -----

    @Test
    fun artisteEstLeDebutDuTitreAvantLeTiret() {
        assertEquals(listOf("fally ipupa"), artistNames(current))
        assertEquals(listOf("burna boy"), artistNames(video("a", title = "Burna Boy | Last Last")))
    }

    @Test
    fun plusieursArtistesSontSepares() {
        assertEquals(listOf("naza", "niska"), artistNames(video("a", title = "Naza x Niska - Titre")))
        assertEquals(listOf("fally ipupa", "dadju"), artistNames(video("a", title = "Fally Ipupa feat. Dadju - Titre")))
        assertEquals(listOf("sexion d assaut", "maitre gims"), artistNames(video("a", title = "Sexion d'Assaut & Maître Gims - Titre")))
    }

    @Test
    fun sansTiretOnPrendLeNomDeLaChaineNettoye() {
        assertEquals(listOf("fally ipupa"), artistNames(video("a", title = "Eloko Oyo", channel = "Fally Ipupa - Topic")))
        assertEquals(listOf("adele"), artistNames(video("a", title = "Hello", channel = "AdeleVEVO")))
        assertEquals(listOf("damso"), artistNames(video("a", title = "Titre", channel = "Damso Officiel")))
    }

    @Test
    fun unDebutDeTitreTropLongNEstPasUnArtiste() {
        val long = "Un très long début de titre qui n'est certainement pas le nom d'un artiste - suite"
        assertEquals(listOf("chaine"), artistNames(video("a", title = long, channel = "Chaine")))
    }

    @Test
    fun uneVideoSansRienNAPasDArtiste() {
        assertTrue(artistNames(youTubePlaceholder("placeholder1")).isEmpty())
    }

    // ----- score -----

    @Test
    fun laMemeChaineSuffit() {
        val same = video("a", title = "Tout autre sujet", channelId = "UC_fally")
        assertTrue(relatedScore(current, same) >= RELATED_THRESHOLD)
    }

    @Test
    fun leMemeArtisteDansLeTitreOuLeNomDeChaineSuffit() {
        val inTitle = video("a", title = "Fally Ipupa - Autre chanson", channelId = "UC_autre")
        val inChannel = video("b", title = "Une chanson", channel = "Fally Ipupa - Topic", channelId = "UC_topic")
        assertTrue(relatedScore(current, inTitle) >= RELATED_THRESHOLD)
        assertTrue(relatedScore(current, inChannel) >= RELATED_THRESHOLD)
    }

    @Test
    fun unNomPresqueIdentiqueNEstPasLeMemeArtiste() {
        val other = video("a", title = "Fallyx Ipupas - Autre chanson", channelId = "UC_autre")
        assertTrue(relatedScore(current, other) < RELATED_THRESHOLD)
    }

    @Test
    fun leMemeTitreParUnAutreArtisteEstLie() {
        val cover = video("a", title = "Eloko Oyo cover par Jean", channel = "Jean", channelId = "UC_jean")
        assertTrue(relatedScore(current, cover) >= RELATED_THRESHOLD)
    }

    @Test
    fun uneVideoSansAucunLienNaPasDeScore() {
        val stranger = video("a", title = "Recette de gâteau au chocolat", channel = "Cuisine", channelId = "UC_cuisine")
        assertEquals(0.0, relatedScore(current, stranger), 0.0)
    }

    @Test
    fun langueEtPaysEnsembleSuffisentMaisPasSeuls() {
        val both = video("a", title = "Sujet", channelId = "UC_x", language = "fr", country = "CD")
        val languageOnly = video("b", title = "Sujet", channelId = "UC_x", language = "fr", country = "FR")
        val countryOnly = video("c", title = "Sujet", channelId = "UC_x", language = "en", country = "CD")
        assertTrue(relatedScore(current, both) >= RELATED_THRESHOLD)
        assertTrue(relatedScore(current, languageOnly) < RELATED_THRESHOLD)
        assertTrue(relatedScore(current, countryOnly) < RELATED_THRESHOLD)
    }

    @Test
    fun laCategorieSeuleNeSuffitPasMaisAideUnLienFaible() {
        val categoryOnly = video("a", title = "Sujet", channelId = "UC_x", category = "10")
        val categoryAndLanguage = video("b", title = "Sujet", channelId = "UC_x", category = "10", language = "fr")
        assertTrue(relatedScore(current, categoryOnly) < RELATED_THRESHOLD)
        assertTrue(relatedScore(current, categoryAndLanguage) >= RELATED_THRESHOLD)
    }

    @Test
    fun troisMotsClesEnCommunSuffisent() {
        val base = current.copy(tags = listOf("Rumba", "Congo", "Kinshasa", "Ndombolo"))
        val three = video("a", title = "Sujet", channelId = "UC_x", tags = listOf("rumba", "KINSHASA", "ndombolo", "autre"))
        val two = video("b", title = "Sujet", channelId = "UC_x", tags = listOf("rumba", "congo"))
        assertTrue(relatedScore(base, three) >= RELATED_THRESHOLD)
        assertTrue(relatedScore(base, two) < RELATED_THRESHOLD)
    }

    @Test
    fun siUneChaineNAPasDIdentifiantOnCompareLesNoms() {
        val saved = youTubePlaceholder("saved").copy(title = "Titre", channelTitle = "Ma Chaîne")
        val same = video("a", title = "Autre", channel = "MA CHAINE", channelId = "UC_ma_chaine")
        val other = video("b", title = "Autre", channel = "Une autre chaîne", channelId = "UC_autre")
        assertTrue(relatedScore(saved, same) >= RELATED_THRESHOLD)
        assertEquals(0.0, relatedScore(saved, other), 0.0)
    }

    @Test
    fun deuxIdentifiantsDeChaineDifferentsNeFontPasLaMemeChaine() {
        // Même nom d'artiste sur une chaîne officielle et une chaîne « Topic » : le lien est « même artiste », pas « même chaîne ».
        val official = video("x", title = "Titre", channel = "Damso", channelId = "UC_1")
        val topic = video("y", title = "Autre", channel = "Damso - Topic", channelId = "UC_2")
        val score = relatedScore(official, topic)
        assertTrue(score >= RELATED_THRESHOLD)
        assertTrue(score < 6.0)
    }

    // ----- classement -----

    @Test
    fun lesVideosLieesSontClasseesDuPlusAuMoinsLie() {
        val sameChannel = video("sameChannel", title = "Sujet", channelId = "UC_fally")
        val sameArtist = video("sameArtist", title = "Fally Ipupa - Autre", channelId = "UC_autre")
        val sameCover = video("cover", title = "Eloko Oyo cover par Jean", channelId = "UC_jean")
        val stranger = video("stranger", title = "Rien à voir", channelId = "UC_zzz")
        val ranked = rankRelated(current, listOf(stranger, sameArtist, sameCover, sameChannel), minimum = 0)
        // Même chaîne (comme les « autres vidéos » du lecteur), puis même titre, puis même artiste.
        assertEquals(listOf("sameChannel", "cover", "sameArtist"), ranked.map { it.id })
    }

    @Test
    fun aLienEgalLOrdreDArriveeEstConserve() {
        val one = video("one", title = "A", channelId = "UC_fally")
        val two = video("two", title = "B", channelId = "UC_fally")
        val three = video("three", title = "C", channelId = "UC_fally")
        assertEquals(listOf("one", "two", "three"), rankRelated(current, listOf(one, two, three), minimum = 0).map { it.id })
        assertEquals(listOf("three", "two", "one"), rankRelated(current, listOf(three, two, one), minimum = 0).map { it.id })
    }

    @Test
    fun onNeProposeQueDesVideosLieesQuandIlYEnAAssez() {
        val related = (1..10).map { video("r$it", title = "Sujet $it", channelId = "UC_fally") }
        val strangers = (1..10).map { video("s$it", title = "Autre $it", channelId = "UC_zzz") }
        val ranked = rankRelated(current, strangers + related, minimum = 8)
        assertEquals(10, ranked.size)
        assertTrue(ranked.all { it.id.startsWith("r") })
    }

    @Test
    fun siPeuDeVideosSontLieesOnCompleteJusquAuMinimum() {
        val related = listOf(video("r1", title = "Sujet", channelId = "UC_fally"))
        val strangers = (1..10).map { video("s$it", title = "Autre $it", channelId = "UC_zzz") }
        val ranked = rankRelated(current, strangers + related, minimum = 4)
        assertEquals(listOf("r1", "s1", "s2", "s3"), ranked.map { it.id })
    }

    @Test
    fun lesVideosMoinsLieesPassentAvantLesAutresDansLeComplement() {
        val weak = video("weak", title = "Sujet", channelId = "UC_zzz", category = "10")
        val none = video("none", title = "Autre", channelId = "UC_zzz")
        val ranked = rankRelated(current, listOf(none, weak), minimum = 2)
        assertEquals(listOf("weak", "none"), ranked.map { it.id })
    }

    @Test
    fun laVideoEnCoursEtLesDoublonsNeSontJamaisProposes() {
        val same = video("same", title = "Sujet", channelId = "UC_fally")
        val ranked = rankRelated(current, listOf(current, same, same, current.copy(title = "Autre titre")), minimum = 0)
        assertEquals(listOf("same"), ranked.map { it.id })
    }

    @Test
    fun uneVideoDejaVuePasseApresLesAutres() {
        val seen = video("seen", title = "Fally Ipupa - A", channelId = "UC_autre")
        val fresh = video("fresh", title = "Fally Ipupa - B", channelId = "UC_autre")
        val ranked = rankRelated(current, listOf(seen, fresh), watched = setOf("seen"), minimum = 0)
        assertEquals(listOf("fresh", "seen"), ranked.map { it.id })
    }

    @Test
    fun uneVideoDejaVueResteProposeeSiElleEstTresLiee() {
        val seen = video("seen", title = "Sujet", channelId = "UC_fally")
        val ranked = rankRelated(current, listOf(seen), watched = setOf("seen"), minimum = 0)
        assertEquals(listOf("seen"), ranked.map { it.id })
    }

    @Test
    fun laListeEstLimitee() {
        val many = (1..60).map { video("m$it", title = "Sujet $it", channelId = "UC_fally") }
        assertEquals(40, rankRelated(current, many).size)
        assertEquals(5, rankRelated(current, many, limit = 5).size)
    }

    @Test
    fun uneVideoOuverteSansDetailsRecoitQuandMemeDesSuggestions() {
        // Vidéo dont on ne connaît que l'identifiant : rien à comparer, la liste d'origine est proposée telle quelle.
        val pool = (1..5).map { video("p$it", title = "Titre $it", channelId = "UC_$it") }
        val ranked = rankRelated(youTubePlaceholder("placeholder1"), pool, minimum = 8)
        assertEquals(pool.map { it.id }, ranked.map { it.id })
    }

    @Test
    fun countRelatedCompteLesVideosVraimentLiees() {
        val related = video("r", title = "Sujet", channelId = "UC_fally")
        val stranger = video("s", title = "Autre", channelId = "UC_zzz")
        assertEquals(1, countRelated(current, listOf(current, related, related, stranger)))
        assertEquals(0, countRelated(current, emptyList()))
    }

    // ----- liste « mises en ligne » -----

    @Test
    fun laListeDesMisesEnLigneVientDeLIdentifiantDeChaine() {
        assertEquals("UUabcdefghijklmnopqrstuv", uploadsPlaylistId("UCabcdefghijklmnopqrstuv"))
        assertEquals("UU-_AbCdEfGhIjKlMnOpQrSt", uploadsPlaylistId("UC-_AbCdEfGhIjKlMnOpQrSt"))
    }

    @Test
    fun unIdentifiantQuiNEstPasUneChaineDonneNull() {
        assertNull(uploadsPlaylistId(""))
        assertNull(uploadsPlaylistId("UC_fally"))
        assertNull(uploadsPlaylistId("PLabcdefghijklmnopqrstuv"))
        assertNull(uploadsPlaylistId("UCabcdefghijklmnopqrstu v"))
        assertFalse(uploadsPlaylistId("UCabcdefghijklmnopqrstuv")!!.startsWith("UC"))
    }
}
