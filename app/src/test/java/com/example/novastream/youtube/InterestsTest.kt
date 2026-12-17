package com.example.novastream.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InterestsTest {
    private val day = 24L * HOUR_MS
    private val t0 = 1_800_000_000_000L // un instant quelconque (décembre 2027)

    private fun video(
        id: String,
        category: String = "",
        channel: String = "UC_$id",
        published: String = "2020-01-01T00:00:00Z",
        live: LiveStatus = LiveStatus.NONE
    ) = youTubePlaceholder(id.padEnd(11, '_')).copy(categoryId = category, channelId = channel, publishedAt = published, live = live)

    // ---------- profil ----------

    @Test
    fun unSignalAjouteLaCategorieEtLaChaine() {
        val profile = InterestProfile().record(video("aaa", category = "10", channel = "UC1"), 3.0, t0)
        assertEquals(3.0, profile.categories.getValue("10"), 1e-9)
        assertEquals(2.1, profile.channels.getValue("UC1"), 1e-9)
        assertEquals(t0, profile.updatedAt)
        assertFalse(profile.isEmpty)
    }

    @Test
    fun uneVideoSansCategorieNiChaineNeChangeRien() {
        val profile = InterestProfile().record(video("aaa", category = "", channel = ""), 3.0, t0)
        assertTrue(profile.isEmpty)
    }

    @Test
    fun lesSignauxSAdditionnent() {
        val profile = InterestProfile()
            .record(video("aaa", category = "10"), 3.0, t0)
            .record(video("bbb", category = "10"), 4.0, t0)
        assertEquals(7.0, profile.categories.getValue("10"), 1e-9)
    }

    @Test
    fun lesPoidsDiminuentDeMoitieEnDeuxSemaines() {
        val profile = InterestProfile().record(video("aaa", category = "10"), 4.0, t0)
        val later = profile.decayedTo(t0 + 14 * day)
        assertEquals(2.0, later.categories.getValue("10"), 1e-9)
        assertEquals(t0 + 14 * day, later.updatedAt)
        assertEquals(1.0, profile.decayedTo(t0 + 28 * day).categories.getValue("10"), 1e-9)
    }

    @Test
    fun lesPoidsDevenusNegligeablesDisparaissent() {
        val profile = InterestProfile().record(video("aaa", category = "10"), 1.0, t0)
        assertTrue(profile.decayedTo(t0 + 120 * day).isEmpty)
    }

    @Test
    fun uneHorlogeEnArriereNeFaitPasGrossirLesPoids() {
        val profile = InterestProfile().record(video("aaa", category = "10"), 3.0, t0)
        assertEquals(3.0, profile.decayedTo(t0 - day).categories.getValue("10"), 1e-9)
    }

    @Test
    fun lesCategoriesPreferreesSontTrieesEtUnSignalFaibleNeSuffitPas() {
        val profile = InterestProfile()
            .recordCategory("10", 5.0, t0)
            .recordCategory("17", 2.0, t0)
            .recordCategory("25", 0.2, t0)
        assertEquals(listOf("10", "17"), profile.topCategories(5))
        assertEquals(listOf("10"), profile.topCategories(1))
    }

    @Test
    fun lesListesDeInteretsSontBornees() {
        var profile = InterestProfile()
        for (index in 1..30) profile = profile.recordCategory("$index", index.toDouble(), t0)
        for (index in 1..80) profile = profile.record(video("v$index", channel = "UC$index"), index.toDouble(), t0)
        assertEquals(12, profile.categories.size)
        assertEquals(40, profile.channels.size)
        assertTrue("les plus forts sont gardés", profile.categories.containsKey("30"))
        assertFalse(profile.categories.containsKey("1"))
    }

    @Test
    fun uneRechercheOrienteVersLesCategoriesDeSesPremiersResultats() {
        var profile = InterestProfile()
        repeat(5) { profile = profile.record(video("m$it", category = "10"), InterestWeights.SEARCH_RESULT, t0) }
        assertEquals(listOf("10"), profile.topCategories(3))
    }

    // ---------- classement ----------

    @Test
    fun lesVideosQuiInteressentPassentAvantLesAutres() {
        val profile = InterestProfile().recordCategory("10", 5.0, t0)
        val videos = (1..12).map { video("autre$it", category = "24") } + video("musique", category = "10")
        val ranked = rankForYou(videos, profile, t0)
        assertEquals("musique".padEnd(11, '_'), ranked.first().id)
    }

    @Test
    fun uneChaineSuivieRemonte() {
        val profile = InterestProfile().record(video("vu", channel = "UC_fan"), 4.0, t0)
        val videos = (1..10).map { video("x$it") } + video("fan", channel = "UC_fan")
        assertEquals("fan".padEnd(11, '_'), rankForYou(videos, profile, t0).first().id)
    }

    @Test
    fun lesVideosDeSesRecherchesPassentAvantLesTendances() {
        val searched = video("cherche")
        val trending = (1..10).map { video("t$it") }
        val ranked = rankForYou(trending + searched, InterestProfile(), t0, trendingIds = trending.map { it.id }.toSet(), searchIds = setOf(searched.id))
        assertEquals(searched.id, ranked.first().id)
    }

    @Test
    fun lesVideosDejaVuesPassentApres() {
        val videos = (1..10).map { video("v$it") }
        val watched = videos.first()
        val ranked = rankForYou(videos, InterestProfile(), t0, watchedIds = setOf(watched.id))
        assertEquals(watched.id, ranked.last().id)
    }

    @Test
    fun lOrdreEstStablePendantUneHeureEtChangeLHeureSuivante() {
        val videos = (1..30).map { video("v$it") }
        val profile = InterestProfile()
        val hour = 1_800_000_000_000L / HOUR_MS * HOUR_MS
        val first = rankForYou(videos, profile, hour + 1_000)
        val sameHour = rankForYou(videos, profile, hour + 59 * 60_000L)
        val nextHour = rankForYou(videos, profile, hour + HOUR_MS + 1_000)
        assertEquals(first.map { it.id }, sameHour.map { it.id })
        assertNotEquals("le fil se renouvelle toutes les heures", first.map { it.id }, nextHour.map { it.id })
        assertEquals(videos.map { it.id }.toSet(), nextHour.map { it.id }.toSet())
    }

    @Test
    fun leHasardResteDansSesBornes() {
        for (seed in 0L..200L) {
            val value = hourlyJitter(seed, "dQw4w9WgXcQ")
            assertTrue("$seed -> $value", value >= 0.0 && value < 1.0)
        }
    }

    @Test
    fun uneChaineNEstPasRepeteeDeSuiteQuandUneAutreExiste() {
        val videos = listOf(
            video("a1", channel = "A"), video("a2", channel = "A"), video("a3", channel = "A"),
            video("b1", channel = "B"), video("c1", channel = "C")
        )
        val spread = spreadChannels(videos)
        assertEquals(videos.map { it.id }.toSet(), spread.map { it.id }.toSet())
        spread.zipWithNext().take(2).forEach { (left, right) -> assertNotEquals(left.channelId, right.channelId) }
        assertEquals("a1".padEnd(11, '_'), spread.first().id)
    }

    @Test
    fun siTouteLaListeVientDeLaMemeChaineOnGardeSonOrdre() {
        val videos = (1..4).map { video("a$it", channel = "A") }
        assertEquals(videos.map { it.id }, spreadChannels(videos).map { it.id })
    }

    // ---------- composition ----------

    @Test
    fun laCompositionSupprimeLesDoublonsEtLesDirectsProgrammes() {
        val shared = video("partage", category = "10")
        val upcoming = video("bientot", live = LiveStatus.UPCOMING)
        val result = blendForYou(
            trending = listOf(shared, video("t1")),
            byCategory = listOf(listOf(shared, upcoming)),
            fromSearches = listOf(video("s1")),
            profile = InterestProfile(),
            watchedIds = emptySet(),
            nowMillis = t0
        )
        assertEquals(result.map { it.id }.distinct(), result.map { it.id })
        assertFalse(result.any { it.live == LiveStatus.UPCOMING })
        assertEquals(setOf(shared.id, "t1".padEnd(11, '_'), "s1".padEnd(11, '_')), result.map { it.id }.toSet())
    }

    @Test
    fun laCompositionEstLimitee() {
        val trending = (1..100).map { video("t$it") }
        assertEquals(60, blendForYou(trending, emptyList(), emptyList(), InterestProfile(), emptySet(), t0).size)
        assertEquals(5, blendForYou(trending, emptyList(), emptyList(), InterestProfile(), emptySet(), t0, limit = 5).size)
    }

    @Test
    fun sansCentreDInteretLaCompositionRestePossible() {
        val result = blendForYou(listOf(video("a"), video("b")), emptyList(), emptyList(), InterestProfile(), emptySet(), t0)
        assertEquals(2, result.size)
    }

    @Test
    fun lesRecherchesRecentesTournentChaqueHeure() {
        val queries = listOf("un", "deux", "trois", "quatre")
        assertEquals(listOf("un", "deux"), rotatedForHour(queries, 0, 2))
        assertEquals(listOf("deux", "trois"), rotatedForHour(queries, 1, 2))
        assertEquals(listOf("quatre", "un"), rotatedForHour(queries, 3, 2))
        assertEquals(listOf("un", "deux"), rotatedForHour(queries, 4, 2))
        assertEquals(listOf("seule"), rotatedForHour(listOf("seule"), 7, 2))
        assertTrue(rotatedForHour(emptyList<String>(), 7, 2).isEmpty())
    }

    // ---------- tendances ----------

    @Test
    fun lesTendancesSontLesNomsDeChainesSansDoublonNiNomsAbsurdes() {
        val videos = listOf("Mbosso", "mbosso", "  Fally Ipupa ", "", "X", "Un nom de chaîne bien trop long pour une suggestion", "Innoss'B", "Zuchu", "Ali Kiba", "Harmonize", "Diamond")
            .mapIndexed { index, name -> video("v$index").copy(channelTitle = name) }
        assertEquals(listOf("Mbosso", "Fally Ipupa", "Innoss'B", "Zuchu", "Ali Kiba", "Harmonize"), trendingTerms(videos))
        assertEquals(listOf("Mbosso", "Fally Ipupa"), trendingTerms(videos, limit = 2))
    }
}
