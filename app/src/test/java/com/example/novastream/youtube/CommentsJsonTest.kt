package com.example.novastream.youtube

import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CommentsJsonTest {

    private val page = """
        {"items":[
          {"id":"Ugx1","author":"@auteur","authorImageUrl":"https://yt3.ggpht.com/a=s48","text":"Super clip !\nMerci","likeCount":"10",
           "publishedAt":"2026-12-01T10:00:00Z","replyCount":"5",
           "replies":[{"id":"Ugx1.r1","author":"@autre","authorImageUrl":"","text":"Je suis d'accord","likeCount":"0","publishedAt":"2026-12-02T10:00:00Z"}]},
          {"id":"Ugx2","author":"@sans-reponse","authorImageUrl":"https://yt3.ggpht.com/b=s48","text":"Bien","likeCount":"0",
           "publishedAt":"2026-12-03T10:00:00Z","replyCount":"0","replies":[]}
        ],"nextPageToken":"NEXT","disabled":false}
    """.trimIndent()

    @Test
    fun unePageDeCommentairesEstLue() {
        val result = parseCommentsBody(page)
        assertEquals("NEXT", result.nextPageToken)
        assertFalse(result.disabled)
        assertNull(result.error)
        assertEquals(listOf("Ugx1", "Ugx2"), result.items.map { it.id })
        val first = result.items[0]
        assertEquals("@auteur", first.author)
        assertEquals("https://yt3.ggpht.com/a=s48", first.authorImageUrl)
        assertEquals("Super clip !\nMerci", first.text)
        assertEquals(10L, first.likeCount)
        assertEquals("2026-12-01T10:00:00Z", first.publishedAt)
        assertEquals(5L, first.replyCount)
        assertEquals(1, first.replies.size)
        assertEquals("Ugx1.r1", first.replies[0].id)
        assertEquals("Je suis d'accord", first.replies[0].text)
        assertEquals("", first.replies[0].authorImageUrl)
        assertEquals(0L, first.replies[0].replyCount)
    }

    @Test
    fun uneListeSansSuiteNAPasDeJeton() {
        assertNull(parseCommentsBody("""{"items":[],"nextPageToken":null}""").nextPageToken)
        assertNull(parseCommentsBody("""{"items":[],"nextPageToken":""}""").nextPageToken)
        assertNull(parseCommentsBody("""{"items":[]}""").nextPageToken)
    }

    @Test
    fun desCommentairesDesactivesSontSignalesSansErreur() {
        val result = parseCommentsBody("""{"items":[],"nextPageToken":null,"disabled":true}""")
        assertTrue(result.disabled)
        assertTrue(result.items.isEmpty())
        assertNull(result.error)
    }

    @Test
    fun lesEntreesInvalidesEtLesDoublonsSontIgnores() {
        val body = """{"items":[
            {"id":"Ugx1","author":"a","text":"un"},
            {"author":"sans identifiant","text":"x"},
            {"id":"","author":"identifiant vide","text":"x"},
            "pas un objet",
            {"id":"Ugx1","author":"doublon","text":"deux"},
            {"id":"Ugx3","author":"c","text":"trois"}
        ]}"""
        assertEquals(listOf("Ugx1", "Ugx3"), parseCommentsBody(body).items.map { it.id })
        assertEquals("un", parseCommentsBody(body).items[0].text)
    }

    @Test
    fun photoNonHttpsEtNombresInvalidesSontRamenesAUneValeurSure() {
        val body = """{"items":[{"id":"Ugx1","author":"a","authorImageUrl":"http://exemple.fr/a.jpg",
            "text":"t","likeCount":"-4","replyCount":"beaucoup"}]}"""
        val comment = parseCommentsBody(body).items.single()
        assertEquals("", comment.authorImageUrl)
        assertEquals(0L, comment.likeCount)
        assertEquals(0L, comment.replyCount)
    }

    @Test
    fun leNombreDeReponsesNEstJamaisInferieurAuxReponsesRecues() {
        val body = """{"items":[{"id":"Ugx1","author":"a","text":"t","replyCount":"0",
            "replies":[{"id":"r1","text":"x"},{"id":"r2","text":"y"}]}]}"""
        assertEquals(2L, parseCommentsBody(body).items.single().replyCount)
    }

    @Test
    fun jsonInvalideLanceUneException() {
        try {
            parseCommentsBody("pas du json")
            fail("JSONException attendue")
        } catch (expected: JSONException) {
            // attendu
        }
    }

    @Test
    fun uneReponseALaMemeFormeQuUnCommentaire() {
        // /api/youtube/replies renvoie la même forme de page que /api/youtube/comments.
        val replies = parseCommentsBody("""{"items":[{"id":"Ugx1.r1","author":"a","text":"t"}],"nextPageToken":"MORE"}""")
        assertEquals(listOf("Ugx1.r1"), replies.items.map { it.id })
        assertEquals("MORE", replies.nextPageToken)
    }
}
