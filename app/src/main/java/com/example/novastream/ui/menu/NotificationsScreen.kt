package com.example.novastream.ui.menu

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.novastream.R
import com.example.novastream.ui.common.SectionTitle

/**
 * Notifications. NovaStream n'envoie aucune notification de son propre chef : seules celles des téléchargements
 * (affichées par Android) existent. Ici on choisit si elles montrent l'avancement, et on ouvre les réglages d'Android
 * pour les autoriser ou les couper.
 */
@Composable
fun NotificationsScreen(
    downloadProgress: Boolean,
    onDownloadProgressChange: (Boolean) -> Unit,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MenuScreenScaffold(
        title = stringResource(R.string.notifications_title),
        onBack = onBack,
        modifier = modifier
    ) {
        Text(
            stringResource(R.string.notifications_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        SectionTitle(stringResource(R.string.notifications_downloads_section))
        MenuCard {
            MenuSwitchRow(
                title = stringResource(R.string.notifications_progress),
                hint = stringResource(R.string.notifications_progress_hint),
                checked = downloadProgress,
                onCheckedChange = onDownloadProgressChange
            )
        }
        MenuCard {
            MenuActionRow(
                icon = Icons.Outlined.Notifications,
                title = stringResource(R.string.notifications_system_settings),
                subtitle = stringResource(R.string.notifications_system_settings_hint),
                onClick = onOpenSystemSettings
            )
        }
    }
}
