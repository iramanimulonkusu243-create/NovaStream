package com.example.novastream.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/**
 * Puce de l'application (catégories, filtres, onglets) : sans contour, de la même couleur que la barre de recherche
 * (« surface ») et arrondie comme elle. La puce choisie prend la couleur inversée (sombre sur le thème clair, claire sur
 * le thème sombre).
 *
 * [selected] = null : puce d'action, qui ouvre un écran et n'a pas d'état « choisi » (la puce Shorts de l'accueil).
 */
@Composable
fun NovaChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = false,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val chosen = selected == true
    val container = if (chosen) MaterialTheme.colorScheme.inverseSurface else MaterialTheme.colorScheme.surface
    val content = if (chosen) MaterialTheme.colorScheme.inverseOnSurface else MaterialTheme.colorScheme.onSurface
    val behaviour = if (selected == null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier.selectable(selected = selected, role = Role.Tab, onClick = onClick)
    }
    Row(
        modifier = modifier
            .height(ChipHeight)
            .clip(CircleShape)
            .background(container)
            .then(behaviour)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.width(6.dp))
        }
        Text(label, color = content, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Hauteur d'une puce : fine, comme celle de l'application de référence. */
private val ChipHeight = 34.dp
