package com.example.novastream.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.novastream.R
import com.example.novastream.ui.theme.LiveColor
import com.example.novastream.youtube.smallerAvatar

/**
 * Photo ronde d'une chaîne YouTube. L'initiale de la chaîne est dessinée dessous : elle reste visible tant que
 * la photo se charge, ou si elle est absente ou n'a pas pu être chargée.
 *
 * [live] : la chaîne diffuse en direct, la photo reçoit un anneau rouge et la mention « EN DIRECT », comme sur YouTube.
 */
@Composable
fun ChannelAvatar(
    photoUrl: String,
    channelName: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    live: Boolean = false
) {
    val initial = channelName.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "?"
    // Économie de données : la photo est demandée en 120 pixels (elle s'affiche en 40 dp), pas en 800.
    val dataSaver = LocalDataSaver.current
    val model = remember(photoUrl, dataSaver) { if (dataSaver) smallerAvatar(photoUrl) else photoUrl }
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .then(if (live) Modifier.border(2.dp, LiveColor, CircleShape) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Text(
                initial,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.42f).sp
            )
            if (photoUrl.isNotBlank()) {
                AsyncImage(
                    model = model,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().padding(if (live) 2.dp else 0.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
        }
        if (live) {
            Text(
                stringResource(R.string.live_badge),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(LiveColor)
                    .padding(horizontal = 3.dp, vertical = 1.dp),
                color = Color.White,
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
