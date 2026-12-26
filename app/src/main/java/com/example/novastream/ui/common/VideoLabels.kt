package com.example.novastream.ui.common

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.novastream.R
import com.example.novastream.util.AgeUnit
import com.example.novastream.util.VideoAge
import com.example.novastream.util.formatViews
import com.example.novastream.util.videoAge
import com.example.novastream.youtube.YouTubeVideo

/** « à l'instant », « il y a 3 jours »… */
fun videoAgeLabel(resources: Resources, age: VideoAge): String = when (age.unit) {
    AgeUnit.NOW -> resources.getString(R.string.age_now)
    AgeUnit.MINUTES -> resources.getQuantityString(R.plurals.age_minutes, age.count, age.count)
    AgeUnit.HOURS -> resources.getQuantityString(R.plurals.age_hours, age.count, age.count)
    AgeUnit.DAYS -> resources.getQuantityString(R.plurals.age_days, age.count, age.count)
    AgeUnit.WEEKS -> resources.getQuantityString(R.plurals.age_weeks, age.count, age.count)
    AgeUnit.MONTHS -> resources.getQuantityString(R.plurals.age_months, age.count, age.count)
    AgeUnit.YEARS -> resources.getQuantityString(R.plurals.age_years, age.count, age.count)
}

/** Âge de la vidéo en toutes lettres, ou null quand sa date de publication est inconnue. */
@Composable
fun rememberVideoAge(publishedAt: String): String? {
    val resources = LocalContext.current.resources
    return remember(publishedAt, resources) { videoAge(publishedAt)?.let { videoAgeLabel(resources, it) } }
}

/** Nom de la chaîne, ou « Chaîne inconnue ». */
@Composable
fun channelNameOf(video: YouTubeVideo): String =
    video.channelTitle.ifBlank { stringResource(R.string.channel_unknown) }

/** « 1,2 M vues · il y a 3 jours » (sans le nom de la chaîne). */
@Composable
fun videoStatsLine(video: YouTubeVideo): String {
    val views = if (video.viewCount > 0) {
        pluralStringResource(
            R.plurals.video_views,
            video.viewCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
            formatViews(video.viewCount)
        )
    } else {
        null
    }
    return listOfNotNull(views, rememberVideoAge(video.publishedAt)).joinToString(" · ")
}

/** « Ma chaîne · 1,2 M vues · il y a 3 jours » : sous-titre des cartes et des listes. */
@Composable
fun videoSubtitle(video: YouTubeVideo): String {
    val stats = videoStatsLine(video)
    val channel = channelNameOf(video)
    return if (stats.isEmpty()) channel else "$channel · $stats"
}
