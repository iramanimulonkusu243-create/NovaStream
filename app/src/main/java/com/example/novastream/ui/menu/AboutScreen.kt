package com.example.novastream.ui.menu

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.novastream.BuildConfig
import com.example.novastream.R
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.util.ExternalLinks

/** Noms des logiciels libres sur lesquels NovaStream s'appuie (des noms propres : ils ne se traduisent pas). */
private val openSourceLibraries = listOf(
    "Jetpack Compose",
    "AndroidX Navigation · Lifecycle · Room",
    "AndroidX Media3 (ExoPlayer)",
    "Coil",
    "Kotlin Coroutines",
    "android-youtube-player"
)

/**
 * À propos : version installée, description, textes légaux, contact (seulement si une adresse est configurée, voir
 * [onContact]) et logiciels libres utilisés.
 */
@Composable
fun AboutScreen(
    onOpenPrivacy: () -> Unit,
    onOpenLink: (String) -> Unit,
    onContact: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MenuScreenScaffold(
        title = stringResource(R.string.about_title),
        onBack = onBack,
        modifier = modifier
    ) {
        MenuCard {
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AppMark(size = 72.dp)
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.about_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }

        MenuCard {
            MenuActionRow(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.profile_privacy),
                onClick = onOpenPrivacy
            )
            HorizontalDivider()
            MenuActionRow(
                icon = Icons.Outlined.Gavel,
                title = stringResource(R.string.profile_youtube_terms),
                onClick = { onOpenLink(ExternalLinks.YOUTUBE_TERMS) }
            )
            HorizontalDivider()
            MenuActionRow(
                icon = Icons.Outlined.Public,
                title = stringResource(R.string.profile_google_privacy),
                onClick = { onOpenLink(ExternalLinks.GOOGLE_PRIVACY) }
            )
            if (onContact != null) {
                HorizontalDivider()
                MenuActionRow(
                    icon = Icons.Outlined.Email,
                    title = stringResource(R.string.about_contact),
                    subtitle = stringResource(R.string.about_contact_hint, BuildConfig.CONTACT_EMAIL),
                    onClick = onContact
                )
            }
        }

        SectionTitle(stringResource(R.string.about_libraries_section))
        MenuCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.about_libraries_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                openSourceLibraries.forEach { name ->
                    Text(
                        "•  $name",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Text(
            stringResource(R.string.profile_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
