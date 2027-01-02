package com.example.novastream.ui.home

import com.example.novastream.util.ExternalLinks
import com.example.novastream.youtube.FeedError
import java.net.URLEncoder

enum class HomeQuotaSurface {
    FOR_YOU,
    SEARCH,
    SHORTS,
    OTHER
}

sealed interface HomeQuotaDecision {
    data class SwitchToWeb(val url: String) : HomeQuotaDecision
    data object SuppressedUntilSuccess : HomeQuotaDecision
    data object KeepNative : HomeQuotaDecision
}

/**
 * Resolves the page that is allowed to switch to YouTube's website.
 * Searches launched from History or other entry points remain native.
 */
fun homeQuotaSurface(
    searching: Boolean,
    isForYouCategory: Boolean,
    homeSearchFallbackEnabled: Boolean
): HomeQuotaSurface = when {
    searching && homeSearchFallbackEnabled -> HomeQuotaSurface.SEARCH
    searching -> HomeQuotaSurface.OTHER
    isForYouCategory -> HomeQuotaSurface.FOR_YOU
    else -> HomeQuotaSurface.OTHER
}

/** Provides one web fallback after a confirmed quota response, then rearms only after an API success. */
class HomeQuotaFallback {
    private var waitingForSuccess = false

    fun onResult(error: FeedError?, surface: HomeQuotaSurface, query: String = ""): HomeQuotaDecision {
        if (error == null) {
            waitingForSuccess = false
            return HomeQuotaDecision.KeepNative
        }
        if (error != FeedError.QUOTA) return HomeQuotaDecision.KeepNative

        val url = homeQuotaFallbackUrl(surface, query) ?: return HomeQuotaDecision.KeepNative
        if (waitingForSuccess) return HomeQuotaDecision.SuppressedUntilSuccess

        waitingForSuccess = true
        return HomeQuotaDecision.SwitchToWeb(url)
    }
}

fun homeQuotaFallbackUrl(surface: HomeQuotaSurface, query: String = ""): String? = when (surface) {
    HomeQuotaSurface.FOR_YOU -> YOUTUBE_EXPLORE_URL
    HomeQuotaSurface.SEARCH -> query.trim().takeIf { it.isNotEmpty() }?.let {
        "$YOUTUBE_SEARCH_URL${URLEncoder.encode(it, Charsets.UTF_8.name())}"
    }
    HomeQuotaSurface.SHORTS -> ExternalLinks.YOUTUBE_SHORTS
    HomeQuotaSurface.OTHER -> null
}

private const val YOUTUBE_EXPLORE_URL = "https://www.youtube.com/feed/explore"
private const val YOUTUBE_SEARCH_URL = "https://www.youtube.com/results?search_query="
