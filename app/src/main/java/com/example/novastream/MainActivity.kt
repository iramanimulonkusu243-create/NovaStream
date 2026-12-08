package com.example.novastream

import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.IntentSenderRequest
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.novastream.data.NovaDatabase
import com.example.novastream.data.LocalVideoDao
import com.example.novastream.data.LocalVideoEntity
import com.example.novastream.data.SavedVideoDao
import com.example.novastream.data.SavedVideoEntity
import com.example.novastream.download.AuthorizedDownload
import com.example.novastream.browser.EmbeddedBrowserScreen
import com.example.novastream.browser.resolveWebAddress
import com.example.novastream.sites.SitesCatalogScreen
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val AppBackground = Color(0xFF101014)
private val Panel = Color(0xFF202027)
private val Muted = Color(0xFF92929D)
private val Accent = Color(0xFF3F8CFF)
private val Highlight = Color(0xFFFF354B)

private const val NOVASTREAM_OAUTH_WORKER = "https://novastream-oauth.ir-amanimulonkusu243.workers.dev"

// Scopes minimaux : lecture des informations de chaîne et adresse e-mail.
private val YouTubeScopes = listOf(
    Scope("https://www.googleapis.com/auth/youtube.readonly"),
    Scope("https://www.googleapis.com/auth/userinfo.email")
)

class MainActivity : ComponentActivity() {
    private val database by lazy { NovaDatabase.getInstance(applicationContext) }
    private var oauthCallbackUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        oauthCallbackUri = intent?.dataString
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    background = AppBackground,
                    surface = Panel,
                    onBackground = Color.White,
                    onSurface = Color.White
                )
            ) {
                NovaStreamApp(
                    database.savedVideoDao(),
                    database.localVideoDao(),
                    oauthCallbackUri = oauthCallbackUri
                )
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        oauthCallbackUri = intent.dataString
    }
}

private data class VideoItem(
    val id: Int,
    val title: String,
    val channel: String,
    val views: String,
    val duration: String,
    val tag: String,
    val category: String,
    val colors: List<Color>
)

private val sampleVideos = listOf(
    VideoItem(1, "BIG BOSS | EP 54 |", "CLAM VEVO · il y a 3 h", "126 k vues", "25:41", "NOUVEL ÉPISODE", "Subscriptions", listOf(Color(0xFF8D3029), Color(0xFFEF8B4D), Color(0xFF242238))),
    VideoItem(2, "Comprendre les marchés et investir intelligemment", "Finance & Vision · il y a 5 h", "36 k vues", "15:57", "À LA UNE", "Tous", listOf(Color(0xFF243B55), Color(0xFF3C78A8), Color(0xFF101A2B))),
    VideoItem(3, "Les meilleures idées pour apprendre chaque jour", "Nova Découverte · hier", "18 k vues", "12:08", "DÉCOUVERTE", "Musique", listOf(Color(0xFF285B55), Color(0xFF4B9A80), Color(0xFF182D32))),
    VideoItem(4, "Les moments les plus drôles de la semaine", "Shorts Studio · il y a 1 h", "8,2 k vues", "00:48", "FORMAT COURT", "Vidéos courtes", listOf(Color(0xFF542D76), Color(0xFFB34F8C), Color(0xFF251A3C)))
)

@Composable
private fun NovaStreamApp(
    dao: SavedVideoDao,
    localDao: LocalVideoDao,
    oauthCallbackUri: String?
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var selectedLocalVideo by remember { mutableStateOf<LocalVideoEntity?>(null) }
    var browserUrl by remember { mutableStateOf<String?>(null) }
    var showSitesCatalog by remember { mutableStateOf(false) }
    var showGame by remember { mutableStateOf(false) }
    val savedEntities by dao.observeSavedVideos().collectAsState(initial = emptyList())
    val localVideos by localDao.observeAll().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Surface(modifier = Modifier.fillMaxSize(), color = AppBackground) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                when {
                    browserUrl != null -> EmbeddedBrowserScreen(initialUrl = browserUrl!!, onClose = { browserUrl = null })
                    showSitesCatalog -> SitesCatalogScreen(
                        onBack = { showSitesCatalog = false },
                        onOpenSite = { browserUrl = it; showSitesCatalog = false }
                    )
                    selectedLocalVideo != null -> LocalVideoPlayerScreen(video = selectedLocalVideo!!, dao = localDao, onBack = { selectedLocalVideo = null })
                    selectedVideo != null -> VideoPlayerScreen(video = selectedVideo!!, onBack = { selectedVideo = null })
                    showGame -> GameScreen(onBack = { showGame = false })
                    selectedTab == 0 -> HomeScreen(
                        onSave = { video -> scope.launch { dao.save(video.toEntity()) } },
                        onRemoveSaved = { video -> scope.launch { dao.deleteById(video.id) } },
                        onPlay = { video -> selectedVideo = video },
                        onSearch = { text -> browserUrl = resolveWebAddress(text) },
                        onOpenSite = { browserUrl = it },
                        onOpenSites = { showSitesCatalog = true },
                        onOpenShorts = { selectedTab = 1 }
                    )
                    selectedTab == 1 -> ShortsScreen(onPlay = { video -> selectedVideo = video }, onOpenShortsWeb = { browserUrl = "https://www.youtube.com/shorts/" })
                    selectedTab == 2 -> FoldersScreen(
                        savedVideos = savedEntities,
                        localVideos = localVideos,
                        onRemove = { entity -> scope.launch { dao.deleteById(entity.videoId) } },
                        onImportLocal = { uri, title -> scope.launch { localDao.save(LocalVideoEntity(uri = uri.toString(), title = title)) } },
                        onOpenLocal = { selectedLocalVideo = it },
                        onToggleFavorite = { item -> scope.launch { localDao.toggleFavorite(item.uri) } },
                        onDeleteLocal = { item -> scope.launch { localDao.delete(item.uri) } }
                    )
                    else -> ProfileScreen(
                        savedCount = savedEntities.size,
                        oauthCallbackUri = oauthCallbackUri,
                        onOpenGame = { showGame = true }
                    )
                }
            }
            BottomNavigation(selectedTab = selectedTab, onSelect = { selectedTab = it })
        }
    }
}

private fun VideoItem.toEntity() = SavedVideoEntity(
    videoId = id,
    title = title,
    channel = channel,
    views = views,
    duration = duration,
    tag = tag,
    category = category
)

@Composable
private fun HomeScreen(
    onSave: (VideoItem) -> Unit,
    onRemoveSaved: (VideoItem) -> Unit,
    onPlay: (VideoItem) -> Unit,
    onSearch: (String) -> Unit,
    onOpenSite: (String) -> Unit,
    onOpenSites: () -> Unit,
    onOpenShorts: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Tous") }
    val categories = listOf("Vidéos courtes", "Tous", "Subscriptions", "Musique", "Actualités", "Divertissement", "Sport", "Technologie", "Films", "Éducation")
    val visibleVideos = emptyList<VideoItem>()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.weight(1f).height(56.dp),
                        singleLine = true,
                        placeholder = { Text("Rechercher une vidéo…", color = Muted, maxLines = 1) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Rechercher", tint = Color.White) },
                        shape = RoundedCornerShape(30.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Panel,
                            unfocusedContainerColor = Panel,
                            focusedBorderColor = Accent,
                            unfocusedBorderColor = Panel,
                            cursorColor = Accent
                        )
                    )
                    Spacer(Modifier.width(9.dp))
                    Box(
                        modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF16C7A1), Color(0xFF477BFF))))
                            .clickable { onSearch(query) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("→", fontWeight = FontWeight.Black, fontSize = 25.sp, color = Color.White)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    categories.forEach { label ->
                        val selected = selectedCategory == label
                        Surface(
                            color = if (selected) Color.White else Panel,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.clip(RoundedCornerShape(24.dp)).clickable { selectedCategory = label }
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
                Spacer(Modifier.height(22.dp))
                QuickLinks(onOpenSite = onOpenSite, onOpenSites = onOpenSites)
                Spacer(Modifier.height(22.dp))
                Text(
                    "Vidéos YouTube",
                    modifier = Modifier.padding(horizontal = 18.dp),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.height(12.dp))
            }
        }
        if (visibleVideos.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 28.dp)) {
                    Text(
                        "Le flux YouTube réel sera affiché ici.",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Les anciennes cartes de démonstration ont été retirées pour ne pas présenter de fausses vidéos. Tu peux déjà rechercher un sujet ou ouvrir YouTube.",
                        color = Muted
                    )
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { onSearch(query.ifBlank { "vidéos populaires" }) }) {
                        Text("Rechercher sur YouTube", color = Accent)
                    }
                }
            }
        } else {
            items(visibleVideos, key = { it.id }) { video ->
                VideoCard(video = video, onSave = { onSave(video) }, onRemove = { onRemoveSaved(video) }, onPlay = { onPlay(video) })
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun QuickLinks(
    onOpenSite: (String) -> Unit,
    onOpenSites: () -> Unit
) {
    val links = listOf(
        Triple("YouTube", "▶", "https://www.youtube.com/"),
        Triple("WhatsApp", "W", "https://www.whatsapp.com/"),
        Triple("Facebook", "f", "https://www.facebook.com/"),
        Triple("TikTok", "♪", "https://www.tiktok.com/")
    )
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        links.forEach { (name, symbol, url) ->
            Column(
                modifier = Modifier.width(66.dp).clickable { onOpenSite(url) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(
                        when (name) {
                            "YouTube" -> Color(0xFFE53945)
                            "WhatsApp" -> Color(0xFF20C765)
                            "Facebook" -> Color(0xFF3978D8)
                            else -> Color(0xFF24242C)
                        }
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(symbol, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(7.dp))
                Text(name, color = Muted, fontSize = 12.sp, maxLines = 1)
            }
        }
        Column(
            modifier = Modifier.width(66.dp).clickable { onOpenSites() },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(48.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xFF5C65D8)), contentAlignment = Alignment.Center) {
                Text("•••", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(7.dp))
            Text("Sites", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun VideoCard(video: VideoItem, onSave: () -> Unit, onRemove: () -> Unit, onPlay: () -> Unit = {}) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(208.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(video.colors))
                .clickable { onPlay() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
                Text(video.tag, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                Spacer(Modifier.height(7.dp))
                Text(video.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Box(
                modifier = Modifier.size(54.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.48f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Lire (aperçu)", tint = Color.White, modifier = Modifier.size(38.dp))
            }
            IconButton(onClick = onSave, modifier = Modifier.align(Alignment.TopStart)) {
                Icon(Icons.Filled.Add, contentDescription = "Ajouter au dossier", tint = Color.White)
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
            IconButton(onClick = onSave) {
                Icon(Icons.Filled.Download, contentDescription = "Enregistrer dans Mes dossiers", tint = Color.White)
            }
            IconButton(onClick = { }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Plus d'options", tint = Muted)
            }
        }
    }
}

@Composable
private fun ShortsScreen(
    onPlay: (VideoItem) -> Unit,
    onOpenShortsWeb: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.Black).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("YouTube Shorts", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Text(
            "Pour afficher de véritables Shorts, ouvre le lecteur officiel YouTube. L'API publique ne fournit pas de flux Shorts dédié que NovaStream pourrait reproduire librement.",
            color = Color.LightGray
        )
        Spacer(Modifier.height(22.dp))
        Button(onClick = onOpenShortsWeb, colors = ButtonDefaults.buttonColors(containerColor = Highlight)) {
            Text("Ouvrir YouTube Shorts")
        }
    }
}

@Composable
private fun GameScreen(onBack: () -> Unit = {}) {
    var guess by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Devine le nombre secret entre 1 et 5.") }
    var attempts by remember { mutableIntStateOf(0) }
    val secret = 3

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TextButton(onClick = onBack) { Text("Retour au profil", color = Accent) }
        Box(
            modifier = Modifier.size(78.dp).clip(RoundedCornerShape(24.dp)).background(Panel),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.SportsEsports, contentDescription = null, tint = Accent, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Mini-jeu : le nombre secret", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(message, color = Muted)
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = guess,
            onValueChange = { guess = it.filter(Char::isDigit).take(1) },
            label = { Text("Ton nombre (1 à 5)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val value = guess.toIntOrNull()
                attempts++
                message = when {
                    value == null || value !in 1..5 -> "Entre un chiffre de 1 à 5."
                    value == secret -> "Bravo ! Tu as trouvé en $attempts essai(s)."
                    value < secret -> "Le nombre secret est plus grand. Réessaie !"
                    else -> "Le nombre secret est plus petit. Réessaie !"
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Accent)
        ) {
            Text("Vérifier")
        }
        TextButton(onClick = {
            guess = ""
            attempts = 0
            message = "Nouvelle partie : devine le nombre entre 1 et 5."
        }) {
            Text("Recommencer", color = Color.White)
        }
    }
}

@Composable
private fun FoldersScreen(
    savedVideos: List<SavedVideoEntity>,
    localVideos: List<LocalVideoEntity>,
    onRemove: (SavedVideoEntity) -> Unit,
    onImportLocal: (android.net.Uri, String) -> Unit,
    onOpenLocal: (LocalVideoEntity) -> Unit,
    onToggleFavorite: (LocalVideoEntity) -> Unit,
    onDeleteLocal: (LocalVideoEntity) -> Unit
) {
    val context = LocalContext.current
    var downloadUrl by remember { mutableStateOf("") }
    var libraryFilter by remember { mutableStateOf("TOUT") }
    val visibleLocalVideos = when (libraryFilter) {
        "FAVORIS" -> localVideos.filter { it.isFavorite }
        "HISTORIQUE" -> localVideos.filter { it.lastPlayedAt > 0L }.sortedByDescending { it.lastPlayedAt }
        else -> localVideos
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            val title = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Vidéo locale"
            onImportLocal(uri, title)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Mes dossiers", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("${savedVideos.size + localVideos.size} élément(s) dans ta bibliothèque", color = Muted, modifier = Modifier.padding(top = 5.dp, bottom = 8.dp))
            Button(onClick = { picker.launch(arrayOf("video/*")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent)) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Importer une vidéo du téléphone")
            }
            Spacer(Modifier.height(8.dp))
            Text("Bibliothèque locale", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("TOUT" to "Tout", "FAVORIS" to "Favoris", "HISTORIQUE" to "Historique").forEach { (key, label) ->
                    TextButton(onClick = { libraryFilter = key }) {
                        Text(label, color = if (libraryFilter == key) Accent else Color.White)
                    }
                }
            }
        }
        item {
            Column(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Panel).padding(16.dp)
            ) {
                Text("Télécharger un fichier autorisé", color = Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text("Colle un lien direct HTTP ou HTTPS vers un fichier que tu as le droit de télécharger.", color = Muted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = downloadUrl,
                    onValueChange = { downloadUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("https://exemple.com/video.mp4") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri)
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val downloadId = AuthorizedDownload.enqueue(context, downloadUrl)
                        if (downloadId != null) {
                            Toast.makeText(context, "Téléchargement ajouté à la file.", Toast.LENGTH_LONG).show()
                            downloadUrl = ""
                        } else {
                            Toast.makeText(context, "Lien invalide. Utilise une URL directe HTTP ou HTTPS autorisée.", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Accent)
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Lancer le téléchargement")
                }
            }
        }
        if (visibleLocalVideos.isEmpty()) {
            item { Text("Aucune vidéo locale importée. Appuie sur « Importer une vidéo » pour commencer.", color = Muted) }
        } else {
            items(visibleLocalVideos, key = { it.uri }) { video ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.SmartDisplay, contentDescription = null, tint = Accent, modifier = Modifier.size(32.dp))
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp).clickable { onOpenLocal(video) }) {
                        Text(video.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(if (video.lastPositionMs > 0L) "Reprendre à ${video.lastPositionMs / 60000} min" else "Vidéo locale", color = Muted, fontSize = 12.sp)
                    }
                    TextButton(onClick = { onToggleFavorite(video) }) { Text(if (video.isFavorite) "★" else "☆", color = Color(0xFFFFC857), fontSize = 21.sp) }
                    TextButton(onClick = { onDeleteLocal(video) }) { Text("×", color = Highlight, fontSize = 20.sp) }
                }
            }
        }
        if (savedVideos.isEmpty() && localVideos.isEmpty()) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Outlined.Folder, contentDescription = null, tint = Accent, modifier = Modifier.size(54.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Ton dossier est vide", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Utilise le bouton + sur une vidéo pour l'enregistrer ici.", color = Muted)
                }
            }
        } else {
            items(savedVideos, key = { it.videoId }) { video ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(54.dp).clip(RoundedCornerShape(12.dp)).background(
                            Brush.linearGradient(
                                sampleVideos.firstOrNull { it.id == video.videoId }?.colors
                                    ?: listOf(Color(0xFF243B55), Accent)
                            )
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(video.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(video.channel, color = Muted, fontSize = 12.sp)
                    }
                    TextButton(onClick = { onRemove(video) }) {
                        Text("Retirer", color = Highlight)
                    }
                }
            }
        }
        item {
            Text("Les vidéos enregistrées dans cette liste sont conservées localement avec Room. Les fichiers téléchargés par Android sont enregistrés dans le dossier public Téléchargements/NovaStream.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun VideoPlayerScreen(video: VideoItem, onBack: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    var url by remember(video.id) { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(player, owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_PAUSE) player.pause() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); player.release() }
    }
    Column(Modifier.fillMaxSize().background(AppBackground)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.Home, contentDescription = "Retour", tint = Color.White) }
            Text("Lecteur NovaStream · ${video.title}", color = Color.White, maxLines = 1)
        }
        AndroidView(modifier = Modifier.fillMaxWidth().height(230.dp), factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true; layoutParams = ViewGroup.LayoutParams(-1, -1) } }, update = { it.player = player })
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Text("Lien direct d'une vidéo autorisée", color = Color.White, fontWeight = FontWeight.Bold)
            OutlinedTextField(value = url, onValueChange = { url = it; error = "" }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("https://exemple.com/video.mp4") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri))
            Button(onClick = {
                val uri = runCatching { android.net.Uri.parse(url.trim()) }.getOrNull()
                if (uri == null || (uri.scheme != "https" && uri.scheme != "http") || uri.host.isNullOrBlank()) error = "URL HTTP/HTTPS invalide."
                else runCatching { player.setMediaItem(MediaItem.fromUri(uri)); player.prepare(); player.play(); error = "" }.onFailure { error = "Lecture impossible : vérifie le lien et le format." }
            }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Accent)) { Icon(Icons.Filled.PlayArrow, contentDescription = null); Text("Lire la vidéo") }
            if (error.isNotBlank()) Text(error, color = Highlight)
            Text("Commandes de lecture, pause et progression intégrées.", color = Muted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun LocalVideoPlayerScreen(
    video: LocalVideoEntity,
    dao: LocalVideoDao,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val player = remember(video.uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(android.net.Uri.parse(video.uri)))
            prepare()
            if (video.lastPositionMs > 0L) seekTo(video.lastPositionMs)
            playWhenReady = true
        }
    }
    DisposableEffect(player, video.uri) {
        onDispose {
            val position = player.currentPosition.coerceAtLeast(0L)
            player.pause()
            player.release()
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                dao.updatePlayback(video.uri, position, System.currentTimeMillis())
            }
        }
    }
    Column(Modifier.fillMaxSize().background(AppBackground)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.Home, contentDescription = "Retour", tint = Color.White) }
            Text(video.title, color = Color.White, maxLines = 1)
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(230.dp),
            factory = { ctx -> PlayerView(ctx).apply { this.player = player; useController = true; layoutParams = ViewGroup.LayoutParams(-1, -1) } },
            update = { it.player = player }
        )
        Text("Lecture locale · la progression est mémorisée à la fermeture du lecteur.", color = Muted, modifier = Modifier.padding(18.dp))
    }
}

private data class YouTubeAccount(
    val title: String,
    val channelId: String,
    val email: String,
    val avatarUrl: String
)

private suspend fun loadYouTubeAccount(accessToken: String): YouTubeAccount? = withContext(Dispatchers.IO) {
    fun requestJson(url: String): JSONObject? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (connection.responseCode !in 200..299) null
            else JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    runCatching {
        val channelRoot = requestJson("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true")
            ?: return@runCatching null
        val channel = channelRoot.optJSONArray("items")?.optJSONObject(0) ?: return@runCatching null
        val snippet = channel.optJSONObject("snippet") ?: JSONObject()
        val thumbnails = snippet.optJSONObject("thumbnails")
        val avatar = thumbnails?.optJSONObject("default")?.optString("url").orEmpty()
        val user = requestJson("https://www.googleapis.com/oauth2/v2/userinfo")
        YouTubeAccount(
            title = snippet.optString("title", "Chaîne YouTube"),
            channelId = channel.optString("id"),
            email = user?.optString("email").orEmpty(),
            avatarUrl = avatar
        )
    }.getOrNull()
}

private suspend fun loadOAuthStatus(state: String): JSONObject? = withContext(Dispatchers.IO) {
    runCatching {
        val connection = (URL("$NOVASTREAM_OAUTH_WORKER/oauth/status?state=$state").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            if (connection.responseCode !in 200..299) null
            else JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }.getOrNull()
}

@Composable
private fun ProfileScreen(savedCount: Int, oauthCallbackUri: String?, onOpenGame: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showConnectIntro by remember { mutableStateOf(false) }
    var account by remember { mutableStateOf<YouTubeAccount?>(null) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(oauthCallbackUri) {
        val rawUri = oauthCallbackUri ?: return@LaunchedEffect
        val callback = runCatching { android.net.Uri.parse(rawUri) }.getOrNull()
        if (callback?.scheme != "novastream" ||
            callback.host != "oauth" ||
            callback.path != "/callback"
        ) {
            message = "Lien de retour OAuth non reconnu."
            return@LaunchedEffect
        }

        val returnedState = callback.getQueryParameter("state")
        val callbackStatus = callback.getQueryParameter("status")
        val prefs = context.getSharedPreferences("youtube_connection", android.content.Context.MODE_PRIVATE)
        val expectedState = prefs.getString("pending_oauth_state", null)

        if (returnedState.isNullOrBlank() || expectedState.isNullOrBlank() ||
            !java.security.MessageDigest.isEqual(
                returnedState.toByteArray(Charsets.UTF_8),
                expectedState.toByteArray(Charsets.UTF_8)
            )
        ) {
            message = "Retour Google reçu, mais la vérification de sécurité a échoué. Recommence la connexion."
        } else if (callbackStatus == "success") {
            busy = true
            message = "Autorisation Google reçue. Vérification du compte…"
            scope.launch {
                var statusResult: JSONObject? = null
                for (attempt in 0 until 4) {
                    statusResult = loadOAuthStatus(returnedState)
                    if (statusResult?.optString("status") != "pending") break
                    kotlinx.coroutines.delay(600)
                }

                if (statusResult?.optString("status") == "success") {
                    val profile = YouTubeAccount(
                        title = statusResult?.optString("channel_title").orEmpty().ifBlank { "Compte Google connecté" },
                        channelId = statusResult?.optString("channel_id").orEmpty(),
                        email = statusResult?.optString("email").orEmpty(),
                        avatarUrl = statusResult?.optString("avatar_url").orEmpty()
                    )
                    account = profile
                    prefs.edit()
                        .putString("channel_id", profile.channelId)
                        .putString("channel_title", profile.title)
                        .putString("email", profile.email)
                        .putString("avatar_url", profile.avatarUrl)
                        .remove("pending_oauth_state")
                        .apply()
                    message = if (profile.channelId.isNotBlank()) {
                        "Chaîne YouTube connectée avec succès."
                    } else {
                        "Compte Google connecté. Aucune chaîne YouTube n'a été trouvée sur ce compte."
                    }
                } else {
                    prefs.edit().remove("pending_oauth_state").apply()
                    message = statusResult?.optString("error_message")
                        ?.takeIf { it.isNotBlank() }
                        ?: "La connexion serveur n'a pas abouti. Réessaie."
                }
                busy = false
            }
        } else {
            prefs.edit().remove("pending_oauth_state").apply()
            message = "Google n'a pas terminé la connexion. Réessaie."
        }
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("youtube_connection", android.content.Context.MODE_PRIVATE)
        val channelId = prefs.getString("channel_id", null)
        if (!channelId.isNullOrBlank()) {
            account = YouTubeAccount(
                title = prefs.getString("channel_title", "Chaîne YouTube") ?: "Chaîne YouTube",
                channelId = channelId,
                email = prefs.getString("email", "").orEmpty(),
                avatarUrl = prefs.getString("avatar_url", "").orEmpty()
            )
        }
    }

    if (showConnectIntro) {
        Column(
            modifier = Modifier.fillMaxSize().background(Color.White).padding(horizontal = 26.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = Color(0xFF202124), fontSize = 34.sp, modifier = Modifier.clickable { showConnectIntro = false }.padding(end = 18.dp))
                Text("Se connecter avec YouTube", color = Color(0xFF202124), fontSize = 20.sp)
            }
            Spacer(Modifier.height(54.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text("N", color = Color.White, fontWeight = FontWeight.Black, fontSize = 38.sp,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Accent).padding(horizontal = 18.dp, vertical = 12.dp))
                Text("  ↔  ", color = Color.LightGray, fontSize = 34.sp)
                Text("▶", color = Color.White, fontWeight = FontWeight.Black, fontSize = 38.sp,
                    modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(Color(0xFFFF0000)).padding(horizontal = 18.dp, vertical = 12.dp))
            }
            Spacer(Modifier.height(48.dp))
            Text("Se connecter avec YouTube", color = Color(0xFF202124), fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text("pour profiter des fonctionnalités suivantes", color = Color.Gray, fontSize = 18.sp)
            Spacer(Modifier.height(30.dp))
            listOf(
                "Nom et photo de la chaîne",
                "Identifiant de la chaîne YouTube",
                "Adresse e-mail si l'accès est autorisé",
                "Informations de chaîne en lecture seule"
            ).forEachIndexed { index, label ->
                Text(listOf("▣", "◷", "◴", "●")[index] + "  " + label, color = Color(0xFF303030), fontSize = 17.sp, modifier = Modifier.padding(vertical = 9.dp))
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    busy = true
                    message = ""
                    runCatching {
                        val randomState = ByteArray(32).also { java.security.SecureRandom().nextBytes(it) }
                        val state = android.util.Base64.encodeToString(
                            randomState,
                            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING
                        )
                        context.getSharedPreferences("youtube_connection", android.content.Context.MODE_PRIVATE)
                            .edit()
                            .putString("pending_oauth_state", state)
                            .apply()

                        val startUri = android.net.Uri.parse("$NOVASTREAM_OAUTH_WORKER/oauth/start")
                            .buildUpon()
                            .appendQueryParameter("state", state)
                            .build()
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, startUri))
                    }.onFailure {
                        busy = false
                        message = "Impossible d'ouvrir la page de connexion Google. Vérifie ton navigateur."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(58.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE94343)),
                enabled = !busy
            ) { Text(if (busy) "Connexion en cours…" else "Se connecter", fontSize = 18.sp, fontWeight = FontWeight.Bold) }
            if (message.isNotBlank()) Text(message, color = Color(0xFF444444), modifier = Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(22.dp))
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(AppBackground),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Panel).padding(18.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (account == null) {
                            Button(onClick = { showConnectIntro = true }, colors = ButtonDefaults.buttonColors(containerColor = Color.White)) {
                                Icon(Icons.Filled.Person, contentDescription = null, tint = Color.Black)
                                Spacer(Modifier.width(8.dp))
                                Text("Se connecter", color = Color.Black, fontSize = 17.sp)
                            }
                        } else {
                            Column(Modifier.weight(1f)) {
                                Text(account!!.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                                Text(account!!.email, color = Muted, fontSize = 12.sp)
                            }
                            TextButton(
                                enabled = !busy,
                                onClick = {
                                    busy = true
                                    val revokeRequest = RevokeAccessRequest.builder()
                                        .setScopes(YouTubeScopes)
                                        .build()
                                    Identity.getAuthorizationClient(context).revokeAccess(revokeRequest)
                                        .addOnSuccessListener {
                                            context.getSharedPreferences("youtube_connection", android.content.Context.MODE_PRIVATE)
                                                .edit().clear().apply()
                                            account = null
                                            busy = false
                                            message = "Compte déconnecté et autorisation Google révoquée."
                                        }
                                        .addOnFailureListener {
                                            // Efface toujours les données locales, même si Google ne confirme pas la révocation.
                                            context.getSharedPreferences("youtube_connection", android.content.Context.MODE_PRIVATE)
                                                .edit().clear().apply()
                                            account = null
                                            busy = false
                                            message = "Compte retiré de NovaStream, mais Google n'a pas confirmé la révocation. Vérifie les accès de ton compte Google."
                                        }
                                }
                            ) { Text(if (busy) "Déconnexion…" else "Déconnecter", color = Highlight) }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        ProfileShortcut("Mes Fichiers", "⇩")
                        ProfileShortcut("Historique", "◷")
                        ProfileShortcut("Abonnements", "▣")
                        ProfileShortcut("Playlist", "☷")
                    }
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Panel).padding(18.dp)) {
                    val actions = listOf("Partager", "Nous aimer", "Mettre à jour", "Avis", "Aide", "Paramètres", "Nettoyage", "Booster")
                    actions.chunked(4).forEach { group ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            group.forEach { action ->
                                Column(Modifier.weight(1f).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(when (action) { "Partager" -> "↗"; "Nous aimer" -> "f"; "Mettre à jour" -> "↑"; "Avis" -> "☏"; "Aide" -> "?"; "Paramètres" -> "⚙"; "Nettoyage" -> "▱"; else -> "♧" },
                                        color = Color.White, fontSize = 25.sp)
                                    Text(action, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                if (message.isNotBlank()) Text(message, color = Muted)
                Text("Vidéos populaires", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Éléments enregistrés : $savedCount", color = Muted)
                TextButton(onClick = onOpenGame) { Text("Ouvrir le mini-jeu", color = Accent) }
                if (account == null) Text("Connecte ton compte YouTube pour afficher les informations de ta chaîne.", color = Muted)
                else Text("Profil mémorisé sur cet appareil : ${account!!.title}. L'accès aux données Google peut nécessiter une nouvelle autorisation après expiration du jeton.", color = Muted)
            }
        }
    }
}

@Composable
private fun ProfileShortcut(label: String, symbol: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
        Text(symbol, color = Highlight, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = Color.White)
        Text(value, color = Muted)
    }
}

@Composable
private fun BottomNavigation(selectedTab: Int, onSelect: (Int) -> Unit) {
    val navItems = listOf(
        Triple("ACCUEIL", Icons.Filled.Home, 0),
        Triple("VIDÉOS COURTES", Icons.Filled.VideoLibrary, 1),
        Triple("MES DOSSIERS", Icons.Outlined.Folder, 2),
        Triple("MOI", Icons.Filled.Person, 3)
    )
    NavigationBar(containerColor = Color(0xFF202025), tonalElevation = 0.dp) {
        navItems.forEach { (label, icon, index) ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = { Icon(icon, contentDescription = label, modifier = Modifier.size(23.dp)) },
                label = { Text(label, fontSize = 9.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = Highlight,
                    selectedTextColor = Highlight,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = Color.White,
                    unselectedTextColor = Color.White
                )
            )
        }
    }
}
