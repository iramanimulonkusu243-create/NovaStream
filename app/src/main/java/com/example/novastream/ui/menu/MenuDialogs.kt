package com.example.novastream.ui.menu

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.data.AppLanguage
import com.example.novastream.data.ThemeMode

/** Choix du thème (entrée « Thème » du menu) : le changement s'applique tout de suite, sans quitter l'écran. */
@Composable
fun ThemeDialog(
    current: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_theme)) },
        text = {
            Column(Modifier.selectableGroup()) {
                ChoiceRow(
                    selected = current == ThemeMode.SYSTEM,
                    title = stringResource(R.string.settings_theme_system),
                    hint = stringResource(R.string.settings_theme_system_hint),
                    onClick = { onSelect(ThemeMode.SYSTEM) }
                )
                ChoiceRow(
                    selected = current == ThemeMode.LIGHT,
                    title = stringResource(R.string.settings_theme_light),
                    hint = stringResource(R.string.settings_theme_light_hint),
                    onClick = { onSelect(ThemeMode.LIGHT) }
                )
                ChoiceRow(
                    selected = current == ThemeMode.DARK,
                    title = stringResource(R.string.settings_theme_dark),
                    hint = stringResource(R.string.settings_theme_dark_hint),
                    onClick = { onSelect(ThemeMode.DARK) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

/** Choix de la langue (entrée « Langue » du menu) : comme le téléphone, français ou anglais. */
@Composable
fun LanguageDialog(
    current: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.language_title)) },
        text = {
            Column(Modifier.selectableGroup()) {
                ChoiceRow(
                    selected = current == AppLanguage.SYSTEM,
                    title = stringResource(R.string.language_system),
                    hint = stringResource(R.string.language_system_hint),
                    onClick = { onSelect(AppLanguage.SYSTEM) }
                )
                ChoiceRow(
                    selected = current == AppLanguage.FRENCH,
                    title = stringResource(R.string.language_french),
                    hint = null,
                    onClick = { onSelect(AppLanguage.FRENCH) }
                )
                ChoiceRow(
                    selected = current == AppLanguage.ENGLISH,
                    title = stringResource(R.string.language_english),
                    hint = null,
                    onClick = { onSelect(AppLanguage.ENGLISH) }
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) }
        }
    )
}

/** Une option à bouton radio : toute la ligne est cliquable. */
@Composable
private fun ChoiceRow(
    selected: Boolean,
    title: String,
    hint: String?,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            if (hint != null) {
                Text(
                    hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
