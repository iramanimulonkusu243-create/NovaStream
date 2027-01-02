package com.example.novastream.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ForYouLoaderTest {
    @Test
    fun leQuotaDuneCategorieOuDesTendancesEstPropageMemeSiLesAutresRequetesReussissent() {
        assertEquals(FeedError.QUOTA, forYouQuotaError(FeedError.QUOTA, listOf(null, null)))
        assertEquals(FeedError.QUOTA, forYouQuotaError(null, listOf(null, FeedError.QUOTA)))
        assertNull(forYouQuotaError(null, listOf(null, FeedError.OFFLINE, FeedError.SERVICE)))
    }

    @Test
    fun uneReponseApiReussieRearmeLeModeNatifMemeSiUneAutreCategorieEchoue() {
        assertTrue(forYouApiSucceeded(FeedError.SERVICE, listOf(null, FeedError.OFFLINE)))
        assertFalse(forYouApiSucceeded(FeedError.QUOTA, listOf(FeedError.SERVICE)))
    }
}
