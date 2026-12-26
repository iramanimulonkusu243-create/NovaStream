package com.example.novastream.ui.menu

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.ui.common.SectionTitle
import com.example.novastream.ui.theme.FavoriteColor

/**
 * Premium. NovaStream n'a pas encore d'offre payante : cet écran le dit franchement, au lieu d'un faux bouton
 * d'achat. Il promet aussi ce qui ne changera pas : regarder des vidéos YouTube reste gratuit, les règles de YouTube
 * interdisant de faire payer l'accès aux vidéos dans un lecteur intégré. [onFeedback] est null tant qu'aucune
 * adresse de contact n'est configurée (`novaContactEmail`) : le bouton n'apparaît alors pas.
 */
@Composable
fun PremiumScreen(
    onShare: () -> Unit,
    onFeedback: (() -> Unit)?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    MenuScreenScaffold(
        title = stringResource(R.string.premium_title),
        onBack = onBack,
        modifier = modifier
    ) {
        MenuCard {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(FavoriteColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        tint = FavoriteColor,
                        modifier = Modifier.size(30.dp)
                    )
                }
                MenuPill(stringResource(R.string.premium_badge))
                Text(
                    stringResource(R.string.premium_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        MenuCard {
            Column(Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.premium_plan, stringResource(R.string.premium_plan_free)),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        MenuCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.premium_free_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    stringResource(R.string.premium_free_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionTitle(stringResource(R.string.premium_ideas_title))
        MenuCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                IdeaRow(Icons.Outlined.Palette, R.string.premium_idea_themes)
                IdeaRow(Icons.Outlined.Lock, R.string.premium_idea_lock)
                IdeaRow(Icons.Outlined.Folder, R.string.premium_idea_private)
                Text(
                    stringResource(R.string.premium_ideas_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(onClick = onShare, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Share, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.premium_share))
        }
        if (onFeedback != null) {
            OutlinedButton(onClick = onFeedback, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.premium_feedback))
            }
        }
    }
}

@Composable
private fun IdeaRow(icon: ImageVector, @StringRes text: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(
            stringResource(text),
            modifier = Modifier.weight(1f).padding(start = 16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
