package com.example.novastream.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Images d'aperçu de vidéos (première image), gardées en mémoire le temps de la session. */
private object VideoFrames {
    private val cache = LruCache<String, Bitmap>(48)

    fun load(context: Context, uri: Uri): Bitmap? {
        cache.get(uri.toString())?.let { return it }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame == null) {
                null
            } else {
                val width = 320
                val height = (width.toFloat() * frame.height / frame.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(frame, width, height, true)
                if (scaled !== frame) frame.recycle()
                cache.put(uri.toString(), scaled)
                scaled
            }
        } catch (e: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (e: Exception) {
                // Rien à libérer.
            }
        }
    }
}

/** Première image d'une vidéo (fichier du téléphone ou document), calculée en arrière-plan. [modifier] donne la taille. */
@Composable
fun VideoFrameThumbnail(uri: Uri, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val frame by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) { VideoFrames.load(context, uri)?.asImageBitmap() }
    }
    val bitmap = frame
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    }
}

/** Image affichée en grand sur fond noir, par-dessus l'écran ; un appui la ferme. */
@Composable
fun ImagePreviewDialog(uri: Uri, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier.fillMaxSize().background(Color.Black).clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            AsyncImage(
                model = uri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}
