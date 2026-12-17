package com.example.novastream.ui.settings

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.data.ThemeMode
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.SectionTitle

/**
 * Paramètres : apparence (clair par défaut, sombre, ou comme le téléphone), économie de données (miniatures plus
 * légères) et « Pour vous » (vidéos choisies d'après ce que l'utilisateur cherche et regarde, sur son téléphone).
 */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    dataSaver: Boolean,
    onDataSaverChange: (Boolean) -> Unit,
    personalization: Boolean,
    onPersonalizationChange: (Boolean) -> Unit,
    onClearPersonalData: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.settings_title), onBack = onBack)
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionTitle(stringResource(R.string.settings_appearance))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.selectableGroup()) {
                    ThemeOption(
                        selected = themeMode == ThemeMode.LIGHT,
                        title = R.string.settings_theme_light,
                        hint = R.string.settings_theme_light_hint,
                        onSelect = { onThemeModeChange(ThemeMode.LIGHT) }
                    )
                    HorizontalDivider()
                    ThemeOption(
                        selected = themeMode == ThemeMode.DARK,
                        title = R.string.settings_theme_dark,
                        hint = R.string.settings_theme_dark_hint,
                        onSelect = { onThemeModeChange(ThemeMode.DARK) }
                    )
                    HorizontalDivider()
                    ThemeOption(
                        selected = themeMode == ThemeMode.SYSTEM,
                        title = R.string.settings_theme_system,
                        hint = R.string.settings_theme_system_hint,
                        onSelect = { onThemeModeChange(ThemeMode.SYSTEM) }
                    )
                }
            }

            SectionTitle(stringResource(R.string.settings_data_section))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                SwitchOption(
                    title = R.string.settings_data_saver,
                    hint = R.string.settings_data_saver_hint,
                    checked = dataSaver,
                    onCheckedChange = onDataSaverChange
                )
            }

            SectionTitle(stringResource(R.string.settings_for_you_section))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    SwitchOption(
                        title = R.string.settings_personalization,
                        hint = R.string.settings_personalization_hint,
                        checked = personalization,
                        onCheckedChange = onPersonalizationChange
                    )
                    HorizontalDivider()
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            stringResource(R.string.settings_clear_personal_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                onClearPersonalData()
                                Toast.makeText(context, R.string.settings_personal_data_cleared, Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            Text(stringResource(R.string.settings_clear_personal))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeOption(
    selected: Boolean,
    @StringRes title: Int,
    @StringRes hint: Int,
    onSelect: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Une ligne avec un interrupteur : toute la ligne est cliquable. */
@Composable
private fun SwitchOption(
    @StringRes title: Int,
    @StringRes hint: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
