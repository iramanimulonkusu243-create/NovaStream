package com.example.novastream

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val AppBackground = Color(0xFF101014)
private val Panel = Color(0xFF202027)
private val Muted = Color(0xFF92929D)
private val Accent = Color(0xFF3F8CFF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Accent,
                background = AppBackground,
                surface = Panel,
                onBackground = Color.White,
                onSurface = Color.White
            )) {
                NovaStreamApp()
            }
        }
    }
}

private data class VideoItem(
    val title: String,
    val channel: String,
    val views: String,
    val duration: String,
    val tag: String,
    val colors: List<Color>
)

private val sampleVideos = listOf(
    VideoItem(
        "BIG BOSS | EP 54 |",
        "CLAM VEVO · il y a 3 h",
        "126 k vues",
        "25:41",
        "NOUVEL ÉPISODE",
        listOf(Color(0xFF8D3029), Color(0xFFEF8B4D), Color(0xFF242238))
    ),
    VideoItem(
        "Comprendre les marchés et investir intelligemment",
        "Finance & Vision · il y a 5 h",
        "36 k vues",
        "15:57",
        "À LA UNE",
        listOf(Color(0xFF243B55), Color(0xFF3C78A8), Color(0xFF101A2B))
    ),
    VideoItem(
        "Les meilleures idées pour apprendre chaque jour",
        "Nova Découverte · hier",
        "18 k vues",
        "12:08",
        "DÉCOUVERTE",
        listOf(Color(0xFF285B55), Color(0xFF4B9A80), Color(0xFF182D32))
    )
)

@Composable
private fun NovaStreamApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableIntStateOf(1) }
    var query by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = AppBackground) {
        Column(modifier = Modifier.fillMaxSize()) {
            when (selectedTab) {
                0 -> HomeScreen(
                    modifier = Modifier.weight(1f),
                    query = query,
                    onQueryChange = { query = it },
                    selectedCategory = selectedCategory,
                    onCategoryChange = { selectedCategory = it }
                )
                1 -> PlaceholderScreen("Vidéos courtes", "Retrouve ici les formats courts.")
                2 -> PlaceholderScreen("Jeu", "Un espace de mini-jeux arrivera bientôt.")
                3 -> PlaceholderScreen("Mes dossiers", "Tes vidéos autorisées et fichiers enregistrés.")
                else -> PlaceholderScreen("Moi", "Ton profil et tes préférences NovaStream.")
            }
            BottomNavigation(selectedTab = selectedTab, onSelect = { selectedTab = it })
        }
    }
}

@Composable
private fun HomeScreen(
    modifier: Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
    selectedCategory: Int,
    onCategoryChange: (Int) -> Unit
) {
    val categories = listOf("Vidéos courtes", "Tous", "Subscriptions", "En direct", "Musique")
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 18.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        modifier = Modifier.weight(1f).height(56.dp),
                        singleLine = true,
                        placeholder = { Text("Recherchez ou entrez une adresse…", color = Muted, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Rechercher", tint = Color.White) },
                        shape = RoundedCornerShape(30.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Panel,
                            unfocusedContainerColor = Panel,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = Panel,
                            cursorColor = Accent
                        )
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF16C7A1), Color(0xFF477BFF)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("N", fontWeight = FontWeight.Black, fontSize = 23.sp, color = Color.White)
                    }
                    IconButton(onClick = { }) {
                        Icon(Icons.Filled.Download, contentDescription = "Téléchargements", tint = Color.White)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    categories.forEachIndexed { index, label ->
                        val selected = selectedCategory == index
                        Surface(
                            color = if (selected) Color.White else Panel,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.clip(RoundedCornerShape(24.dp)).clickable { onCategoryChange(index) }
                        ) {
                            Text(
                                label,
                                color = if (selected) Color(0xFF17171B) else Color.White,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                QuickLinks()
                Spacer(Modifier.height(22.dp))
                Text(
                    "Recommandé pour toi",
                    modifier = Modifier.padding(horizontal = 18.dp),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(12.dp))
            }
        }
        items(sampleVideos) { video ->
            VideoCard(video)
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun QuickLinks() {
    val links = listOf(
        "YouTube" to Color(0xFFE53945),
        "WhatsApp" to Color(0xFF20C765),
        "Facebook" to Color(0xFF3978D8),
        "TikTok" to Color(0xFF24242C),
        "Sites" to Color(0xFF5C65D8)
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        links.forEach { (name, color) ->
            Column(
                modifier = Modifier.width(66.dp).clickable { },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(color),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = when (name) {
                            "YouTube" -> "▶"
                            "WhatsApp" -> "◔"
                            "Facebook" -> "f"
                            "TikTok" -> "♪"
                            else -> "•••"
                        },
                        color = Color.White,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(7.dp))
                Text(name, color = Muted, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun VideoCard(video: VideoItem) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(208.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(video.colors)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(video.tag, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(7.dp))
                Text(video.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier.size(54.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Lire", tint = Color.White, modifier = Modifier.size(38.dp))
            }
            IconButton(onClick = { }, modifier = Modifier.align(Alignment.TopStart)) {
                Icon(Icons.Filled.Add, contentDescription = "Ajouter", tint = Color.White)
            }
            Text(video.views, modifier = Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color.White, fontSize = 12.sp)
            Text(video.duration, modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp), color = Color.White, fontSize = 12.sp)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF34343D)),
                contentAlignment = Alignment.Center
            ) {
                Text(video.channel.take(1), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                Text(video.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(video.channel, color = Muted, fontSize = 12.sp)
            }
            IconButton(onClick = { }) {
                Icon(Icons.Filled.Download, contentDescription = "Enregistrer", tint = Color.White)
            }
            IconButton(onClick = { }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Plus d'options", tint = Muted)
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, subtitle: String) {
    Column(
        modifier = Modifier.fillMaxSize().background(AppBackground).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(24.dp)).background(Panel),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Outlined.SmartDisplay, contentDescription = null, tint = Accent, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = Muted, fontSize = 14.sp)
    }
}

@Composable
private fun BottomNavigation(selectedTab: Int, onSelect: (Int) -> Unit) {
    val items = listOf(
        Triple("ACCUEIL", Icons.Filled.Home, 0),
        Triple("VIDÉOS COURTES", Icons.Filled.VideoLibrary, 1),
        Triple("JEU", Icons.Filled.SportsEsports, 2),
        Triple("MES DOSSIERS", Icons.Outlined.Folder, 3),
        Triple("MOI", Icons.Filled.Person, 4)
    )
    NavigationBar(containerColor = Color(0xFF202025), tonalElevation = 0.dp) {
        items.forEach { (label, icon, index) ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(23.dp)) },
                label = { Text(label, fontSize = 9.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Color(0xFFFF3348),
                    selectedTextColor = Color(0xFFFF3348),
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = Color.White,
                    unselectedTextColor = Color.White
                )
            )
        }
    }
}
