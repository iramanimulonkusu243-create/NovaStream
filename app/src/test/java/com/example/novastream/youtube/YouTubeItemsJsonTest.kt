package com.example.novastream.youtube

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeItemsJsonTest {
    private val playlistId = "PLabcdefghij1234567890"

    private fun playlist(extra: String = "") =
        """{"kind":"playlist","id":"$playlistId","title":"Mix - Titre","channelTitle":"Chaîne du mix","channelId":"UC_mix",""" +
            """"thumbnailUrl":"https://i.ytimg.com/vi/mix/hqdefault.jpg","itemCount":"23"$extra}"""

    private fun video(id: String, extra: String = "") =
        """{"kind":"video","id":"$id","title":"V","channelTitle":"C","channelId":"UC1","viewCount":"5","durationSeconds":"60",""" +
            """"publishedAt":"2026-01-02T03:04:05Z"$extra}"""

    // ---------- listes de lecture ----------

    @Test
    fun uneListeDeLectureEstLue() {
        val parsed = parsePlaylist(JSONObject(playlist()))
        assertNotNull(parsed)
        assertEquals(playlistId, parsed!!.id)
        assertEquals("Mix - Titre", parsed.title)
        assertEquals("Chaîne du mix", parsed.channelTitle)
        assertEquals("https://i.ytimg.com/vi/mix/hqdefault.jpg", parsed.thumbnailUrl)
        assertEquals(23L, parsed.itemCount)
    }

    @Test
    fun leNombreDeVideosInconnuOuNegatifDonneNull() {
        assertNull(parsePlaylist(JSONObject(playlist().replace("\"itemCount\":\"23\"", "\"itemCount\":\"\"")))!!.itemCount)
        assertNull(parsePlaylist(JSONObject(playlist().replace("\"itemCount\":\"23\"", "\"itemCount\":\"-4\"")))!!.itemCount)
    }

    @Test
    fun unIdentifiantDeListeInvalideEstRefuse() {
        assertNull(parsePlaylist(JSONObject("""{"kind":"playlist","id":"court"}""")))
        assertNull(parsePlaylist(JSONObject("""{"kind":"playlist","id":"PL abc defghij123"}""")))
        assertNull(parsePlaylist(JSONObject("""{"kind":"playlist","id":"${"a".repeat(65)}"}""")))
    }

    @Test
    fun leTypeDecideSiLElementEstUneVideoOuUneListe() {
        assertTrue(parseItem(JSONObject(playlist())) is YouTubePlaylist)
        assertTrue(parseItem(JSONObject(video("dQw4w9WgXcQ"))) is YouTubeVideo)
        // Les anciens caches n'ont pas de « kind » : ce sont des vidéos.
        assertTrue(parseItem(JSONObject("""{"id":"dQw4w9WgXcQ"}""")) is YouTubeVideo)
        // Une liste dont l'identifiant a la forme d'une vidéo n'est pas prise pour une vidéo.
        assertNull(parseItem(JSONObject("""{"kind":"playlist","id":"dQw4w9WgXcQ"}""")))
    }

    @Test
    fun uneReponseMelangeeGardeLOrdreEtIgnoreLesEntreesInvalides() {
        val body = """{"items":[${video("aaaaaaaaaaa")},${playlist()},{"kind":"playlist","id":"x"},${video("bbbbbbbbbbb")},${playlist()}],"nextPageToken":"N"}"""
        val result = parseFeedBody(body)
        assertEquals(listOf("aaaaaaaaaaa", playlistId, "bbbbbbbbbbb"), result.items.map { it.id })
        assertEquals(listOf("aaaaaaaaaaa", "bbbbbbbbbbb"), result.videos.map { it.id })
        assertEquals("N", result.nextPageToken)
        assertNull(result.playlist)
    }

    @Test
    fun laReponseDUneListeContientSesInformations() {
        val result = parseFeedBody("""{"playlist":${playlist()},"items":[${video("aaaaaaaaaaa")}],"nextPageToken":null}""")
        assertEquals("Mix - Titre", result.playlist!!.title)
        assertEquals(1, result.videos.size)
        assertNull(parseFeedBody("""{"playlist":null,"items":[]}""").playlist)
    }

    @Test
    fun uneListeEcriteEtRelueResteIdentique() {
        val original = parsePlaylist(JSONObject(playlist()))!!
        assertEquals(original, parsePlaylist(JSONObject(original.toJson().toString())))
        val sansNombre = original.copy(itemCount = null)
        assertEquals(sansNombre, parsePlaylist(JSONObject(sansNombre.toJson().toString())))
    }

    @Test
    fun leCacheLocalGardeLesVideosEtLesListes() {
        val items = listOf(
            parseVideo(JSONObject(video("aaaaaaaaaaa")))!!,
            parsePlaylist(JSONObject(playlist()))!!
        )
        val array = JSONArray()
        items.forEach { array.put(it.toJsonObject()) }
        assertEquals(items, parseItemList(JSONArray(array.toString())))
    }

    // ---------- directs et catégorie ----------

    @Test
    fun unDirectEnCoursAvecSesSpectateurs() {
        val parsed = parseVideo(JSONObject(video("aaaaaaaaaaa", ""","live":"live","liveViewers":"2473","categoryId":"20"""")))!!
        assertEquals(LiveStatus.LIVE, parsed.live)
        assertEquals(2473L, parsed.liveViewers)
        assertEquals("20", parsed.categoryId)
        assertEquals("", parsed.scheduledStart)
    }

    @Test
    fun unDirectProgrammeAUneHeureDeDebutEtPasDeSpectateurs() {
        val parsed = parseVideo(JSONObject(video("aaaaaaaaaaa", ""","live":"upcoming","scheduledStart":"2026-12-20T18:00:00Z","liveViewers":"9"""")))!!
        assertEquals(LiveStatus.UPCOMING, parsed.live)
        assertEquals("2026-12-20T18:00:00Z", parsed.scheduledStart)
        assertNull(parsed.liveViewers)
    }

    @Test
    fun uneVideoOrdinaireNEstPasEnDirect() {
        for (value in listOf("", "none", "LIVE", "completed")) {
            val parsed = parseVideo(JSONObject(video("aaaaaaaaaaa", ""","live":"$value","liveViewers":"5"""")))!!
            assertEquals(value, LiveStatus.NONE, parsed.live)
            assertNull(value, parsed.liveViewers)
        }
    }

    @Test
    fun uneCategorieInvalideEstIgnoree() {
        for (value in listOf("", "abc", "1234", "1 0", "-1")) {
            assertEquals(value, "", parseVideo(JSONObject(video("aaaaaaaaaaa", ""","categoryId":"$value"""")))!!.categoryId)
        }
        assertEquals("10", parseVideo(JSONObject(video("aaaaaaaaaaa", ""","categoryId":"10"""")))!!.categoryId)
    }

    @Test
    fun unDirectEcritEtRelu() {
        val live = parseVideo(JSONObject(video("aaaaaaaaaaa", ""","live":"live","liveViewers":"12","categoryId":"20"""")))!!
        assertEquals(live, parseVideo(JSONObject(live.toJson().toString())))
        val upcoming = parseVideo(JSONObject(video("bbbbbbbbbbb", ""","live":"upcoming","scheduledStart":"2026-12-20T18:00:00Z"""")))!!
        assertEquals(upcoming, parseVideo(JSONObject(upcoming.toJson().toString())))
    }

    @Test
    fun unAncienCacheSansCesChampsResteLisible() {
        val parsed = parseVideo(JSONObject("""{"id":"dQw4w9WgXcQ","title":"Ancien","viewCount":"1"}"""))!!
        assertEquals(LiveStatus.NONE, parsed.live)
        assertEquals("", parsed.categoryId)
    }
}
