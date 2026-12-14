package com.example.novastream.ui.settings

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.data.ThemeMode
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.SectionTitle

/** Paramètres : pour l'instant, l'apparence de l'application (clair par défaut, sombre, ou comme le téléphone). */
@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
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
