package com.example.novastream.ui.home

import com.example.novastream.youtube.FeedError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeQuotaFallbackTest {
    @Test
    fun laReponseNormaleGardeLeModeNatifEtRearmeLeBasculement() {
        val fallback = HomeQuotaFallback()
        assertEquals(
            HomeQuotaDecision.KeepNative,
            fallback.onResult(null, HomeQuotaSurface.FOR_YOU)
        )
        assertTrue(
            fallback.onResult(FeedError.QUOTA, HomeQuotaSurface.FOR_YOU) is HomeQuotaDecision.SwitchToWeb
        )
        assertEquals(
            HomeQuotaDecision.KeepNative,
            fallback.onResult(null, HomeQuotaSurface.FOR_YOU)
        )
        assertTrue(
            fallback.onResult(FeedError.QUOTA, HomeQuotaSurface.FOR_YOU) is HomeQuotaDecision.SwitchToWeb
        )
    }

    @Test
    fun seulsLesQuotasConfirmesBasculentEtLesErreursRepeteesSontIgnorees() {
        val fallback = HomeQuotaFallback()
        assertEquals(
            HomeQuotaDecision.KeepNative,
            fallback.onResult(FeedError.SERVICE, HomeQuotaSurface.SEARCH, "cats")
        )
        assertEquals(
            HomeQuotaDecision.KeepNative,
            fallback.onResult(FeedError.OFFLINE, HomeQuotaSurface.SEARCH, "cats")
        )
        assertEquals(
            HomeQuotaDecision.KeepNative,
            fallback.onResult(FeedError.RATE_LIMITED, HomeQuotaSurface.SEARCH, "cats")
        )
        assertTrue(
            fallback.onResult(FeedError.QUOTA, HomeQuotaSurface.SEARCH, "cats") is HomeQuotaDecision.SwitchToWeb
        )
        assertEquals(
            HomeQuotaDecision.SuppressedUntilSuccess,
            fallback.onResult(FeedError.QUOTA, HomeQuotaSurface.SEARCH, "cats")
        )
    }

    @Test
    fun seuleLaRechercheLanceeDepuisAccueilPeutBasculer() {
        assertEquals(
            HomeQuotaSurface.SEARCH,
            homeQuotaSurface(
                searching = true,
                isForYouCategory = true,
                homeSearchFallbackEnabled = true
            )
        )
        assertEquals(
            HomeQuotaSurface.OTHER,
            homeQuotaSurface(
                searching = true,
                isForYouCategory = true,
                homeSearchFallbackEnabled = false
            )
        )
        assertEquals(
            HomeQuotaSurface.FOR_YOU,
            homeQuotaSurface(
                searching = false,
                isForYouCategory = true,
                homeSearchFallbackEnabled = false
            )
        )
        assertEquals(
            HomeQuotaDecision.KeepNative,
            HomeQuotaFallback().onResult(FeedError.QUOTA, HomeQuotaSurface.OTHER)
        )
    }

    @Test
    fun seulesLesTroisSurfacesPrevuesOntUneDestinationYouTube() {
        assertEquals(
            "https://www.youtube.com/feed/explore",
            homeQuotaFallbackUrl(HomeQuotaSurface.FOR_YOU)
        )
        assertEquals(
            "https://www.youtube.com/results?search_query=chatons+%26+chiens",
            homeQuotaFallbackUrl(HomeQuotaSurface.SEARCH, "  chatons & chiens  ")
        )
        assertEquals(
            "https://www.youtube.com/shorts",
            homeQuotaFallbackUrl(HomeQuotaSurface.SHORTS)
        )
        assertNull(homeQuotaFallbackUrl(HomeQuotaSurface.SEARCH, "   "))
        assertNull(homeQuotaFallbackUrl(HomeQuotaSurface.OTHER))
    }
}
