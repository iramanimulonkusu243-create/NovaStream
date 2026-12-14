package com.example.novastream.ui.profile

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.novastream.BuildConfig
import com.example.novastream.R
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.util.ExternalLinks

/**
 * Onglet « Moi » : statistiques réelles de la bibliothèque, outils et informations légales.
 * Il n'y a ni compte ni connexion dans NovaStream.
 */
@Composable
fun ProfileScreen(
    savedCount: Int,
    localCount: Int,
    onOpenSettings: () -> Unit,
    onOpenGame: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onShare: () -> Unit,
    onOpenLink: (String) -> Unit,
    onClearCaches: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.profile_title))
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(
                    value = savedCount,
                    label = stringResource(R.string.profile_stat_saved),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    value = localCount,
                    label = stringResource(R.string.profile_stat_local),
                    modifier = Modifier.weight(1f)
                )
            }

            SectionTitle(stringResource(R.string.profile_section_app))
            RowsCard {
                ProfileRow(
                    Icons.Outlined.Settings,
                    stringResource(R.string.profile_settings),
                    onOpenSettings,
                    subtitle = stringResource(R.string.profile_settings_hint)
                )
                HorizontalDivider()
                ProfileRow(Icons.Outlined.SportsEsports, stringResource(R.string.profile_game), onOpenGame)
                HorizontalDivider()
                ProfileRow(Icons.Outlined.Share, stringResource(R.string.profile_share), onShare)
                HorizontalDivider()
                ProfileRow(
                    Icons.Outlined.CleaningServices,
                    stringResource(R.string.profile_clear_cache),
                    onClick = {
                        onClearCaches()
                        Toast.makeText(context, R.string.profile_cache_cleared, Toast.LENGTH_SHORT).show()
                    },
                    subtitle = stringResource(R.string.profile_clear_cache_hint)
                )
            }

            SectionTitle(stringResource(R.string.profile_section_legal))
            RowsCard {
                ProfileRow(Icons.Outlined.Lock, stringResource(R.string.profile_privacy), onOpenPrivacy)
                HorizontalDivider()
                ProfileRow(Icons.Outlined.Gavel, stringResource(R.string.profile_youtube_terms), { onOpenLink(ExternalLinks.YOUTUBE_TERMS) })
                HorizontalDivider()
                ProfileRow(Icons.Outlined.Public, stringResource(R.string.profile_google_privacy), { onOpenLink(ExternalLinks.GOOGLE_PRIVACY) })
                HorizontalDivider()
                ProfileRow(
                    Icons.Outlined.ManageAccounts,
                    stringResource(R.string.profile_google_permissions),
                    { onOpenLink(ExternalLinks.GOOGLE_PERMISSIONS) },
                    subtitle = stringResource(R.string.profile_google_permissions_hint)
                )
            }

            Text(
                stringResource(R.string.profile_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(R.string.profile_disclaimer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StatCard(value: Int, label: String, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RowsCard(content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column { content() }
    }
}

@Composable
private fun ProfileRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    subtitle: String? = null
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
