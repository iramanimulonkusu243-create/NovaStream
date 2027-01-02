package com.example.novastream.youtube

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class YouTubeJsonTest {

    private fun item(id: String, extra: String = ""): String =
        """{"id":"$id","title":"Titre $id","channelTitle":"Chaîne","channelId":"UC1",""" +
            """"thumbnailUrl":"https://i.ytimg.com/vi/$id/hqdefault.jpg","viewCount":"1234",""" +
            """"durationSeconds":212,"publishedAt":"2024-01-02T03:04:05Z"$extra}"""

    @Test
    fun uneVideoCompleteEstLue() {
        val video = parseVideo(JSONObject(item("dQw4w9WgXcQ")))
        assertNotNull(video)
        assertEquals("dQw4w9WgXcQ", video!!.id)
        assertEquals("Titre dQw4w9WgXcQ", video.title)
        assertEquals("Chaîne", video.channelTitle)
        assertEquals("UC1", video.channelId)
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", video.thumbnailUrl)
        assertEquals(1234L, video.viewCount)
        assertEquals(212L, video.durationSeconds)
        assertEquals("2024-01-02T03:04:05Z", video.publishedAt)
    }

    @Test
    fun identifiantInvalideEstRefuse() {
        assertNull(parseVideo(JSONObject("""{"id":"court","title":"x"}""")))
        assertNull(parseVideo(JSONObject("""{"title":"sans identifiant"}""")))
        assertNull(parseVideo(JSONObject("""{"id":"dQw4w9WgXc!","title":"x"}""")))
    }

    @Test
    fun champsNullOuAbsentsDonnentDesTextesVides() {
        val video = parseVideo(JSONObject("""{"id":"dQw4w9WgXcQ","title":null,"channelTitle":null}"""))
        assertNotNull(video)
        assertEquals("", video!!.title)
        assertEquals("", video.channelTitle)
        assertEquals("", video.thumbnailUrl)
        assertEquals(0L, video.viewCount)
        assertEquals(0L, video.durationSeconds)
    }

    @Test
    fun miniatureNonHttpsEstIgnoree() {
        val video = parseVideo(JSONObject("""{"id":"dQw4w9WgXcQ","thumbnailUrl":"http://exemple.com/a.jpg"}"""))
        assertEquals("", video!!.thumbnailUrl)
    }

    @Test
    fun nombresAcceptesEnTexteOuEnNombre() {
        val video = parseVideo(JSONObject("""{"id":"dQw4w9WgXcQ","viewCount":98765,"durationSeconds":"61"}"""))
        assertEquals(98765L, video!!.viewCount)
        assertEquals(61L, video.durationSeconds)
    }

    @Test
    fun listeIgnoreLesEntreesInvalidesEtLesDoublons() {
        val array = JSONArray("[" + item("dQw4w9WgXcQ") + "," + item("short") + "," + item("dQw4w9WgXcQ") + "," + item("a-b_c-d_e-f") + ",42]")
        val videos = parseVideoList(array)
        assertEquals(listOf("dQw4w9WgXcQ", "a-b_c-d_e-f"), videos.map { it.id })
    }

    @Test
    fun listeAbsenteDonneUneListeVide() {
        assertTrue(parseVideoList(null).isEmpty())
    }

    @Test
    fun reponseDuServeurAvecPageSuivante() {
        val result = parseFeedBody("""{"items":[${item("dQw4w9WgXcQ")}],"nextPageToken":"CAoQAA"}""")
        assertEquals(1, result.videos.size)
        assertEquals("CAoQAA", result.nextPageToken)
        assertNull(result.error)
    }

    @Test
    fun reponseSansPageSuivante() {
        assertNull(parseFeedBody("""{"items":[${item("dQw4w9WgXcQ")}]}""").nextPageToken)
        assertNull(parseFeedBody("""{"items":[],"nextPageToken":null}""").nextPageToken)
        assertNull(parseFeedBody("""{"items":[],"nextPageToken":""}""").nextPageToken)
    }

    @Test
    fun jsonInvalideLanceUneException() {
        try {
            parseFeedBody("pas du json")
            fail("JSONException attendue")
        } catch (expected: JSONException) {
            // attendu
        }
    }

    @Test
    fun ecritureEtRelectureDonnentLaMemeVideo() {
        val original = YouTubeVideo(
            id = "dQw4w9WgXcQ",
            title = "Titre avec « guillemets » et \"citation\"",
            channelTitle = "Chaîne",
            channelId = "UC1",
            thumbnailUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
            viewCount = 5_000_000_000L,
            durationSeconds = 3_600L,
            publishedAt = "2024-01-02T03:04:05Z",
            channelThumbnailUrl = "https://yt3.ggpht.com/abc=s240-c-k",
            likeCount = 149_000L,
            categoryId = "10",
            language = "fr",
            channelCountry = "CD",
            tags = listOf("rumba", "Fally Ipupa", "tag avec « guillemets »"),
            commentCount = 1_234L
        )
        val copy = parseVideo(JSONObject(original.toJson().toString()))
        assertEquals(original, copy)
    }

    @Test
    fun ecritureEtRelectureSansPhotoNiJaimeDonnentLaMemeVideo() {
        val original = youTubePlaceholder("dQw4w9WgXcQ")
        val json = original.toJson()
        assertTrue("« J'aime » inconnu : aucune clé écrite", !json.has("likeCount"))
        assertEquals(original, parseVideo(JSONObject(json.toString())))
    }

    @Test
    fun photoDeChaineEtJaimeSontLus() {
        val video = parseVideo(
            JSONObject(item("dQw4w9WgXcQ", ""","channelThumbnailUrl":"https://yt3.ggpht.com/a=s240","likeCount":"149000""""))
        )
        assertEquals("https://yt3.ggpht.com/a=s240", video!!.channelThumbnailUrl)
        assertEquals(149_000L, video.likeCount)
    }

    @Test
    fun photoDeChaineNonHttpsEstIgnoree() {
        val http = parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","channelThumbnailUrl":"http://yt3.ggpht.com/a"""")))
        assertEquals("", http!!.channelThumbnailUrl)
        val script = parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","channelThumbnailUrl":"javascript:alert(1)"""")))
        assertEquals("", script!!.channelThumbnailUrl)
    }

    @Test
    fun jaimeAbsentVideOuInvalideEstInconnu() {
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ")))!!.likeCount)
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","likeCount":""""")))!!.likeCount)
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","likeCount":null""")))!!.likeCount)
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","likeCount":"beaucoup"""")))!!.likeCount)
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","likeCount":-5""")))!!.likeCount)
    }

    @Test
    fun jaimeZeroEstUnVraiZero() {
        assertEquals(0L, parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","likeCount":"0"""")))!!.likeCount)
        assertEquals(12L, parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","likeCount":12""")))!!.likeCount)
    }

    @Test
    fun ancienCacheSansLesNouveauxChampsResteLisible() {
        // Entrée enregistrée par une version précédente : ni photo de chaîne ni « J'aime », ni langue, pays, mots-clés.
        val video = parseVideo(JSONObject(item("dQw4w9WgXcQ")))
        assertEquals("", video!!.channelThumbnailUrl)
        assertNull(video.likeCount)
        assertEquals("", video.language)
        assertEquals("", video.channelCountry)
        assertTrue(video.tags.isEmpty())
        assertNull(video.commentCount)
    }

    @Test
    fun laLangueEstRamenee() {
        fun language(raw: String) = parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","language":"$raw"""")))!!.language
        assertEquals("fr", language("fr"))
        assertEquals("fr", language("fr-CD"))
        assertEquals("en", language("EN-us"))
        assertEquals("zh", language("zh-Hans-CN"))
        assertEquals("fil", language("fil"))
        assertEquals("", language("f"))
        assertEquals("", language("français"))
        assertEquals("", language("<script>"))
        assertEquals("", language(""))
    }

    @Test
    fun paysDeLaChaineEstUnCodeAJeuxLettres() {
        fun country(raw: String) = parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","channelCountry":"$raw"""")))!!.channelCountry
        assertEquals("CD", country("CD"))
        assertEquals("BI", country("bi"))
        assertEquals("", country("congo"))
        assertEquals("", country("C1"))
        assertEquals("", country(""))
    }

    @Test
    fun motsClesSontNettoyesSansDoublonEtLimites() {
        val tags = """["rumba"," rumba ","","  ",null,"Fally Ipupa","a","b","c","d","e","f","g","h"]"""
        val video = parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","tags":$tags""")))!!
        assertEquals(listOf("rumba", "Fally Ipupa", "a", "b", "c", "d", "e", "f"), video.tags)
        val long = "x".repeat(100)
        assertEquals(40, parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","tags":["$long"]""")))!!.tags.single().length)
        assertTrue(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","tags":"pas un tableau"""")))!!.tags.isEmpty())
    }

    @Test
    fun nombreDeCommentairesAbsentVideOuInvalideEstInconnu() {
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ")))!!.commentCount)
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","commentCount":""""")))!!.commentCount)
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","commentCount":"beaucoup"""")))!!.commentCount)
        assertNull(parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","commentCount":-3""")))!!.commentCount)
        assertEquals(1234L, parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","commentCount":"1234"""")))!!.commentCount)
        assertEquals(0L, parseVideo(JSONObject(item("dQw4w9WgXcQ", ""","commentCount":"0"""")))!!.commentCount)
    }

    @Test
    fun ecritureSansLesNouveauxChampsNEcritPasDeNombreDeCommentaires() {
        val json = youTubePlaceholder("dQw4w9WgXcQ").toJson()
        assertTrue(!json.has("commentCount"))
        assertTrue(json.optJSONArray("tags")!!.length() == 0)
    }

    @Test
    fun erreurDeQuotaEstReconnue() {
        assertEquals(FeedError.QUOTA, classifyError(403, """{"error":"Quota","code":"quota_exceeded"}"""))
    }

    @Test
    fun un403SansCodeDeQuotaOuUneErreurDAuthentificationNeSontPasUnQuota() {
        assertEquals(FeedError.SERVICE, classifyError(403, """{"code":"upstream_error","error":"Forbidden"}"""))
        assertEquals(FeedError.SERVICE, classifyError(401, """{"code":"unauthorized"}"""))
        assertEquals(FeedError.SERVICE, classifyError(400, """{"code":"bad_request"}"""))
    }

    @Test
    fun tropDeDemandesEstReconnu() {
        assertEquals(FeedError.RATE_LIMITED, classifyError(429, """{"code":"rate_limited"}"""))
        assertEquals(FeedError.RATE_LIMITED, classifyError(429, ""))
    }

    @Test
    fun routeIntrouvableEstUneFonctionIndisponible() {
        // Ancien serveur sans la route des directs : « Not found » sans code, ou nouveau serveur avec le code not_found.
        assertEquals(FeedError.UNAVAILABLE, classifyError(404, """{"error":"Not found"}"""))
        assertEquals(FeedError.UNAVAILABLE, classifyError(404, """{"error":"Not found","code":"not_found"}"""))
        assertEquals(FeedError.UNAVAILABLE, classifyError(404, ""))
    }

    @Test
    fun autresErreursSontDesErreursDeService() {
        assertEquals(FeedError.SERVICE, classifyError(500, "<html>oups</html>"))
        assertEquals(FeedError.SERVICE, classifyError(502, ""))
        assertEquals(FeedError.SERVICE, classifyError(400, """{"error":"Bad request","code":"bad_request"}"""))
    }
}
