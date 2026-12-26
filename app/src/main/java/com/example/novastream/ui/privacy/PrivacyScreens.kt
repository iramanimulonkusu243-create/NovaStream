package com.example.novastream.ui.privacy

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.novastream.BuildConfig
import com.example.novastream.R
import com.example.novastream.ui.common.ScreenHeader
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.util.ExternalLinks

// Le même texte est publié par le serveur sur /privacy. La source unique est strings.xml (clés privacy_*) :
// après toute modification, lancer `python3 tools/sync_privacy_page.py`, redéployer le serveur, puis augmenter
// AppPreferences.CURRENT_POLICY_VERSION pour que l'app redemande l'acceptation.

/** Écran affiché au premier lancement : l'app ne s'utilise qu'après acceptation. */
@Composable
fun ConsentScreen(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    stringResource(R.string.consent_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    stringResource(R.string.consent_agreement),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                PolicyContent(onOpenLink)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(onClick = onDecline, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.consent_quit))
                }
                Button(onClick = onAccept, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.consent_accept))
                }
            }
        }
    }
}

/** Politique de confidentialité consultable à tout moment depuis l'onglet « Moi ». */
@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize()) {
        ScreenHeader(title = stringResource(R.string.privacy_title), onBack = onBack)
        PolicyContent(
            onOpenLink,
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun PolicyContent(onOpenLink: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            stringResource(R.string.privacy_intro),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        PolicySection(R.string.privacy_youtube_title, R.string.privacy_youtube_body) {
            LinkButton(R.string.profile_youtube_terms, ExternalLinks.YOUTUBE_TERMS, onOpenLink)
            LinkButton(R.string.profile_google_privacy, ExternalLinks.GOOGLE_PRIVACY, onOpenLink)
        }
        PolicySection(R.string.privacy_server_title, R.string.privacy_server_body)
        PolicySection(R.string.privacy_player_title, R.string.privacy_player_body)
        PolicySection(R.string.privacy_none_title, R.string.privacy_none_body)
        PolicySection(R.string.privacy_device_title, R.string.privacy_device_body)
        PolicySection(R.string.privacy_whatsapp_title, R.string.privacy_whatsapp_body)
        PolicySection(R.string.privacy_downloads_title, R.string.privacy_downloads_body)
        PolicySection(R.string.privacy_third_title, R.string.privacy_third_body)
        PolicySection(R.string.privacy_revoke_title, R.string.privacy_revoke_body) {
            LinkButton(R.string.privacy_revoke_link, ExternalLinks.GOOGLE_PERMISSIONS, onOpenLink)
        }
        PolicySection(R.string.privacy_age_title, R.string.privacy_age_body)
        PolicySection(R.string.privacy_changes_title, R.string.privacy_changes_body)
        // Le contact est défini à la compilation (novaContactEmail dans gradle.properties) : rien n'est affiché tant qu'il est vide.
        if (BuildConfig.CONTACT_EMAIL.isNotBlank()) {
            SectionTitle(stringResource(R.string.privacy_contact_title))
            Text(
                stringResource(R.string.privacy_contact_body, BuildConfig.CONTACT_EMAIL),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun PolicySection(
    @StringRes title: Int,
    @StringRes body: Int,
    extra: @Composable ColumnScope.() -> Unit = {}
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionTitle(stringResource(title))
        Text(
            stringResource(body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        extra()
    }
}

@Composable
private fun LinkButton(@StringRes label: Int, url: String, onOpenLink: (String) -> Unit) {
    TextButton(onClick = { onOpenLink(url) }) { Text(stringResource(label)) }
}
