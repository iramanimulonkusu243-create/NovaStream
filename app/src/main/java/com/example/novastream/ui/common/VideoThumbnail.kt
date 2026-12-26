package com.example.novastream.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.novastream.youtube.thumbnailCandidates
import java.util.concurrent.ConcurrentHashMap

/**
 * Niveau de miniature qui a fonctionné pour chaque vidéo pendant cette session : en revenant sur une carte, on repart
 * directement de la bonne adresse au lieu de réessayer (et de rater) la plus nette.
 */
private val workingLevel = ConcurrentHashMap<String, Int>()

/**
 * Miniature d'une vidéo, la plus nette disponible (voir [thumbnailCandidates]). Si une adresse n'existe pas (HTTP 404,
 * fréquent pour la haute définition des vidéos anciennes), la suivante est essayée. Le recadrage 16:9 retire les
 * bandes noires des images 4:3. L'image apparaît en fondu. [compact] : petites vignettes (une seule adresse, plus légère).
 */
@Composable
fun VideoThumbnail(
    videoId: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    contentDescription: String? = null
) {
    val dataSaver = LocalDataSaver.current
    val context = LocalContext.current
    val candidates = remember(videoId, dataSaver, compact) { thumbnailCandidates(videoId, dataSaver, compact) }
    var level by remember(candidates) {
        mutableIntStateOf((workingLevel[videoId] ?: 0).coerceIn(0, candidates.lastIndex))
    }
    val request = remember(candidates, level) {
        ImageRequest.Builder(context).data(candidates[level]).crossfade(250).build()
    }
    AsyncImage(
        model = request,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = ContentScale.Crop,
        onSuccess = { workingLevel[videoId] = level },
        onError = {
            if (level < candidates.lastIndex) {
                level += 1
            }
        }
    )
}
