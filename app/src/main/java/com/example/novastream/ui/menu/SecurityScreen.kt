package com.example.novastream.ui.menu

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.example.novastream.R
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.util.ExternalLinks

/**
 * Sécurité : NovaStream n'a ni compte ni mot de passe, donc rien à protéger côté serveur. Cet écran réunit ce que
 * l'utilisateur peut contrôler sur son téléphone : masquer l'aperçu de l'app et bloquer les captures d'écran, effacer
 * ce que l'app a retenu, et accéder aux autorisations et à la confidentialité.
 */
@Composable
fun SecurityScreen(
    secureScreen: Boolean,
    onSecureScreenChange: (Boolean) -> Unit,
    onClearWatchHistory: () -> Unit,
    onClearCaches: () -> Unit,
    onClearPersonalData: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onOpenLink: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    fun clearWith(action: () -> Unit, @StringRes confirmation: Int) {
        action()
        Toast.makeText(context, confirmation, Toast.LENGTH_SHORT).show()
    }

    MenuScreenScaffold(
        title = stringResource(R.string.security_title),
        onBack = onBack,
        modifier = modifier
    ) {
        Text(
            stringResource(R.string.security_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        SectionTitle(stringResource(R.string.security_screen_section))
        MenuCard {
            MenuSwitchRow(
                title = stringResource(R.string.security_secure_screen),
                hint = stringResource(R.string.security_secure_screen_hint),
                checked = secureScreen,
                onCheckedChange = onSecureScreenChange
            )
        }

        SectionTitle(stringResource(R.string.security_data_section))
        MenuCard {
            MenuActionRow(
                icon = Icons.Outlined.History,
                title = stringResource(R.string.security_clear_history),
                subtitle = stringResource(R.string.security_clear_history_hint),
                onClick = { clearWith(onClearWatchHistory, R.string.security_history_cleared) }
            )
            HorizontalDivider()
            MenuActionRow(
                icon = Icons.Outlined.CleaningServices,
                title = stringResource(R.string.profile_clear_cache),
                subtitle = stringResource(R.string.profile_clear_cache_hint),
                onClick = { clearWith(onClearCaches, R.string.profile_cache_cleared) }
            )
            HorizontalDivider()
            MenuActionRow(
                icon = Icons.Outlined.Delete,
                title = stringResource(R.string.settings_clear_personal),
                subtitle = stringResource(R.string.settings_clear_personal_hint),
                onClick = { clearWith(onClearPersonalData, R.string.settings_personal_data_cleared) }
            )
        }

        SectionTitle(stringResource(R.string.security_access_section))
        MenuCard {
            MenuActionRow(
                icon = Icons.Outlined.Settings,
                title = stringResource(R.string.security_permissions),
                subtitle = stringResource(R.string.security_permissions_hint),
                onClick = onOpenAppSettings
            )
            HorizontalDivider()
            MenuActionRow(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.profile_privacy),
                onClick = onOpenPrivacy
            )
            HorizontalDivider()
            MenuActionRow(
                icon = Icons.Outlined.ManageAccounts,
                title = stringResource(R.string.profile_google_permissions),
                subtitle = stringResource(R.string.profile_google_permissions_hint),
                onClick = { onOpenLink(ExternalLinks.GOOGLE_PERMISSIONS) }
            )
        }
    }
}
