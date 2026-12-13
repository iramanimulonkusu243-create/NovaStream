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
            publishedAt = "2024-01-02T03:04:05Z"
        )
        val copy = parseVideo(JSONObject(original.toJson().toString()))
        assertEquals(original, copy)
    }

    @Test
    fun erreurDeQuotaEstReconnue() {
        assertEquals(FeedError.QUOTA, classifyError(403, """{"error":"Quota","code":"quota_exceeded"}"""))
    }

    @Test
    fun tropDeDemandesEstReconnu() {
        assertEquals(FeedError.RATE_LIMITED, classifyError(429, """{"code":"rate_limited"}"""))
        assertEquals(FeedError.RATE_LIMITED, classifyError(429, ""))
    }

    @Test
    fun autresErreursSontDesErreursDeService() {
        assertEquals(FeedError.SERVICE, classifyError(500, "<html>oups</html>"))
        assertEquals(FeedError.SERVICE, classifyError(502, ""))
        assertEquals(FeedError.SERVICE, classifyError(400, """{"error":"Bad request","code":"bad_request"}"""))
    }
}
