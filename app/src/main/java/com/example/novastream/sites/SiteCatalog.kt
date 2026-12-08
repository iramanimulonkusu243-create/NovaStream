package com.example.novastream.sites

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class PopularSite(
    val name: String,
    val url: String,
    val category: String,
    val symbol: String
)

val popularSites = listOf(
    PopularSite("YouTube", "https://www.youtube.com/", "Vidéo", "▶"),
    PopularSite("Netflix", "https://www.netflix.com/", "Vidéo", "N"),
    PopularSite("Dailymotion", "https://www.dailymotion.com/", "Vidéo", "D"),
    PopularSite("Twitch", "https://www.twitch.tv/", "Vidéo", "T"),
    PopularSite("Spotify", "https://open.spotify.com/", "Vidéo", "♫"),
    PopularSite("WhatsApp", "https://www.whatsapp.com/", "Communication", "W"),
    PopularSite("Telegram", "https://telegram.org/", "Communication", "➤"),
    PopularSite("Messenger", "https://www.messenger.com/", "Communication", "M"),
    PopularSite("Gmail", "https://mail.google.com/", "Communication", "G"),
    PopularSite("Outlook", "https://outlook.live.com/", "Communication", "O"),
    PopularSite("Facebook", "https://www.facebook.com/", "Réseaux sociaux", "f"),
    PopularSite("Instagram", "https://www.instagram.com/", "Réseaux sociaux", "◎"),
    PopularSite("TikTok", "https://www.tiktok.com/", "Réseaux sociaux", "♪"),
    PopularSite("X", "https://x.com/", "Réseaux sociaux", "X"),
    PopularSite("Snapchat", "https://www.snapchat.com/", "Réseaux sociaux", "S"),
    PopularSite("Pinterest", "https://www.pinterest.com/", "Réseaux sociaux", "P"),
    PopularSite("LinkedIn", "https://www.linkedin.com/", "Réseaux sociaux", "in"),
    PopularSite("Reddit", "https://www.reddit.com/", "Réseaux sociaux", "r"),
    PopularSite("Google", "https://www.google.com/", "Recherche", "G"),
    PopularSite("Bing", "https://www.bing.com/", "Recherche", "b"),
    PopularSite("Yahoo", "https://www.yahoo.com/", "Recherche", "Y"),
    PopularSite("DuckDuckGo", "https://duckduckgo.com/", "Recherche", "D"),
    PopularSite("Wikipédia", "https://www.wikipedia.org/", "Recherche", "W"),
    PopularSite("ChatGPT", "https://chatgpt.com/", "Intelligence artificielle", "✳"),
    PopularSite("Gemini", "https://gemini.google.com/", "Intelligence artificielle", "✦"),
    PopularSite("Claude", "https://claude.ai/", "Intelligence artificielle", "C"),
    PopularSite("Copilot", "https://copilot.microsoft.com/", "Intelligence artificielle", "C"),
    PopularSite("Perplexity", "https://www.perplexity.ai/", "Intelligence artificielle", "P"),
    PopularSite("BBC", "https://www.bbc.com/", "Actualités", "B"),
    PopularSite("CNN", "https://www.cnn.com/", "Actualités", "C"),
    PopularSite("France 24", "https://www.france24.com/", "Actualités", "24"),
    PopularSite("RFI", "https://www.rfi.fr/", "Actualités", "R"),
    PopularSite("Reuters", "https://www.reuters.com/", "Actualités", "R"),
    PopularSite("Amazon", "https://www.amazon.com/", "Shopping", "a"),
    PopularSite("AliExpress", "https://www.aliexpress.com/", "Shopping", "A"),
    PopularSite("Jumia", "https://www.jumia.com/", "Shopping", "J"),
    PopularSite("eBay", "https://www.ebay.com/", "Shopping", "e"),
    PopularSite("Google Drive", "https://drive.google.com/", "Outils", "D"),
    PopularSite("Dropbox", "https://www.dropbox.com/", "Outils", "D"),
    PopularSite("WeTransfer", "https://wetransfer.com/", "Outils", "W")
)

private val siteCategories = listOf("Tous", "Réseaux sociaux", "Communication", "Recherche", "Vidéo", "Intelligence artificielle", "Actualités", "Shopping", "Outils")

@Composable
fun SitesCatalogScreen(
    onBack: () -> Unit,
    onOpenSite: (String) -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("novastream_sites", Context.MODE_PRIVATE) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Tous") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
    val visible = popularSites.filter { site ->
        (category == "Tous" || site.category == category) &&
            (site.name.contains(query, true) || site.url.contains(query, true)) &&
            (!favoritesOnly || site.name in favorites)
    }

    Column(Modifier.fillMaxSize().background(Color(0xFFF4F4F6))) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Retour", tint = Color(0xFF17171B)) }
            Text("Sites populaires", color = Color(0xFF17171B), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            singleLine = true,
            placeholder = { Text("Rechercher un site") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) }
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(selected = !favoritesOnly, onClick = { favoritesOnly = false }, label = { Text("Tous") })
            FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = true }, label = { Text("Favoris") })
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(siteCategories) { item ->
                    FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) })
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visible, key = { it.name }) { site ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)
                        .clickable { onOpenSite(site.url) }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        Modifier.size(44.dp).clip(CircleShape).background(Color(0xFFE9ECF3)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(site.symbol, color = Color(0xFF27324A), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(site.name, color = Color(0xFF17171B), fontWeight = FontWeight.SemiBold)
                        Text(site.url, color = Color(0xFF777780), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        favorites = if (site.name in favorites) favorites - site.name else favorites + site.name
                        prefs.edit().putStringSet("favorites", favorites).apply()
                    }) {
                        Icon(
                            if (site.name in favorites) Icons.Filled.Star else Icons.Filled.StarBorder,
                            contentDescription = "Favori",
                            tint = Color(0xFFE0A52B)
                        )
                    }
                }
            }
            if (visible.isEmpty()) item { Text("Aucun site trouvé.", color = Color.DarkGray) }
        }
    }
}
