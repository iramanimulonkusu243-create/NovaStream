package com.example.novastream.sites

import androidx.annotation.StringRes
import com.example.novastream.R
import java.net.URI

enum class SiteCategory(@StringRes val label: Int) {
    ALL(R.string.site_category_all),
    SOCIAL(R.string.site_category_social),
    COMMUNICATION(R.string.site_category_communication),
    SEARCH(R.string.site_category_search),
    VIDEO(R.string.site_category_video),
    AI(R.string.site_category_ai),
    NEWS(R.string.site_category_news),
    SHOPPING(R.string.site_category_shopping),
    TOOLS(R.string.site_category_tools)
}

/** Un site du catalogue. Le nom sert d'identifiant (favoris enregistrés par nom) : il doit rester unique. */
data class PopularSite(
    val name: String,
    val url: String,
    val category: SiteCategory
)

val popularSites = listOf(
    PopularSite("YouTube", "https://www.youtube.com/", SiteCategory.VIDEO),
    PopularSite("YouTube Music", "https://music.youtube.com/", SiteCategory.VIDEO),
    PopularSite("Netflix", "https://www.netflix.com/", SiteCategory.VIDEO),
    PopularSite("Dailymotion", "https://www.dailymotion.com/", SiteCategory.VIDEO),
    PopularSite("Twitch", "https://www.twitch.tv/", SiteCategory.VIDEO),
    PopularSite("Spotify", "https://open.spotify.com/", SiteCategory.VIDEO),
    PopularSite("WhatsApp", "https://www.whatsapp.com/", SiteCategory.COMMUNICATION),
    PopularSite("Telegram", "https://telegram.org/", SiteCategory.COMMUNICATION),
    PopularSite("Messenger", "https://www.messenger.com/", SiteCategory.COMMUNICATION),
    PopularSite("Gmail", "https://mail.google.com/", SiteCategory.COMMUNICATION),
    PopularSite("Outlook", "https://outlook.live.com/", SiteCategory.COMMUNICATION),
    PopularSite("Facebook", "https://www.facebook.com/", SiteCategory.SOCIAL),
    PopularSite("Instagram", "https://www.instagram.com/", SiteCategory.SOCIAL),
    PopularSite("TikTok", "https://www.tiktok.com/", SiteCategory.SOCIAL),
    PopularSite("X", "https://x.com/", SiteCategory.SOCIAL),
    PopularSite("Snapchat", "https://www.snapchat.com/", SiteCategory.SOCIAL),
    PopularSite("Pinterest", "https://www.pinterest.com/", SiteCategory.SOCIAL),
    PopularSite("LinkedIn", "https://www.linkedin.com/", SiteCategory.SOCIAL),
    PopularSite("Reddit", "https://www.reddit.com/", SiteCategory.SOCIAL),
    PopularSite("Google", "https://www.google.com/", SiteCategory.SEARCH),
    PopularSite("Bing", "https://www.bing.com/", SiteCategory.SEARCH),
    PopularSite("Yahoo", "https://www.yahoo.com/", SiteCategory.SEARCH),
    PopularSite("DuckDuckGo", "https://duckduckgo.com/", SiteCategory.SEARCH),
    PopularSite("Wikipédia", "https://www.wikipedia.org/", SiteCategory.SEARCH),
    PopularSite("ChatGPT", "https://chatgpt.com/", SiteCategory.AI),
    PopularSite("Gemini", "https://gemini.google.com/", SiteCategory.AI),
    PopularSite("Claude", "https://claude.ai/", SiteCategory.AI),
    PopularSite("Copilot", "https://copilot.microsoft.com/", SiteCategory.AI),
    PopularSite("Perplexity", "https://www.perplexity.ai/", SiteCategory.AI),
    PopularSite("BBC", "https://www.bbc.com/", SiteCategory.NEWS),
    PopularSite("CNN", "https://www.cnn.com/", SiteCategory.NEWS),
    PopularSite("France 24", "https://www.france24.com/", SiteCategory.NEWS),
    PopularSite("RFI", "https://www.rfi.fr/", SiteCategory.NEWS),
    PopularSite("Reuters", "https://www.reuters.com/", SiteCategory.NEWS),
    PopularSite("Amazon", "https://www.amazon.com/", SiteCategory.SHOPPING),
    PopularSite("AliExpress", "https://www.aliexpress.com/", SiteCategory.SHOPPING),
    PopularSite("Jumia", "https://www.jumia.com/", SiteCategory.SHOPPING),
    PopularSite("eBay", "https://www.ebay.com/", SiteCategory.SHOPPING),
    PopularSite("Google Drive", "https://drive.google.com/", SiteCategory.TOOLS),
    PopularSite("Dropbox", "https://www.dropbox.com/", SiteCategory.TOOLS),
    PopularSite("WeTransfer", "https://wetransfer.com/", SiteCategory.TOOLS)
)

/** Nom de domaine sans « www. », pour l'affichage. */
fun displayHost(url: String): String =
    runCatching { URI(url).host }.getOrNull()?.removePrefix("www.")?.ifBlank { null } ?: url

/** Icône du site, fournie par le service de favicons de Google (le domaine est envoyé à Google). */
fun faviconUrl(url: String): String? {
    val host = runCatching { URI(url).host }.getOrNull()?.ifBlank { null } ?: return null
    return "https://www.google.com/s2/favicons?domain=$host&sz=128"
}
