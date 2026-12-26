package com.example.novastream.ui.menu

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.novastream.R

private class HowToStep(
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val text: Int,
    val onOpen: () -> Unit
)

/**
 * Comment utiliser : sept gestes essentiels, chacun avec un bouton « Ouvrir » qui mène à l'écran concerné (le guide
 * n'explique rien qu'on ne puisse essayer aussitôt).
 */
@Composable
fun HowToUseScreen(
    onOpenMenu: () -> Unit,
    onOpenHome: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenShorts: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        HowToStep(Icons.Filled.Menu, R.string.howto_menu_title, R.string.howto_menu_text, onOpenMenu),
        HowToStep(Icons.Filled.PlayArrow, R.string.howto_watch_title, R.string.howto_watch_text, onOpenHome),
        HowToStep(Icons.Filled.Search, R.string.howto_search_title, R.string.howto_search_text, onOpenSearch),
        HowToStep(Icons.Outlined.SmartDisplay, R.string.howto_shorts_title, R.string.howto_shorts_text, onOpenShorts),
        HowToStep(Icons.Outlined.Folder, R.string.howto_files_title, R.string.howto_files_text, onOpenFiles),
        HowToStep(Icons.Outlined.Download, R.string.howto_status_title, R.string.howto_status_text, onOpenStatus),
        HowToStep(Icons.Outlined.Settings, R.string.howto_settings_title, R.string.howto_settings_text, onOpenSettings)
    )

    MenuScreenScaffold(
        title = stringResource(R.string.howto_title),
        onBack = onBack,
        modifier = modifier
    ) {
        Text(
            stringResource(R.string.howto_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        steps.forEach { step ->
            MenuCard {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(step.icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) {
                        Text(
                            stringResource(step.title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(step.text),
                            modifier = Modifier.padding(top = 2.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = step.onOpen, contentPadding = PaddingValues(horizontal = 0.dp)) {
                            Text(stringResource(R.string.howto_open))
                        }
                    }
                }
            }
        }
    }
}
