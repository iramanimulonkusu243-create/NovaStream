package com.example.novastream.ui.menu

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.novastream.R
import com.example.novastream.ui.theme.FavoriteColor

/**
 * Premium est caché pour l'instant : NovaStream n'a encore rien à vendre. Pour le montrer de nouveau, mettre `true` :
 * l'entrée du menu et l'écran reviennent tels quels (rien d'autre à changer).
 */
const val SHOW_PREMIUM = false

/** Les groupes d'entrées du menu latéral. */
enum class MenuSection(@StringRes val title: Int) {
    EXPLORE(R.string.menu_section_explore),
    LIBRARY(R.string.menu_section_library),
    PREFERENCES(R.string.menu_section_preferences),
    APP(R.string.menu_section_app)
}

/**
 * Les entrées du menu latéral, dans l'ordre d'affichage. [section] est null pour « Mon compte », qui se tient en bas du
 * menu. Chaque entrée a une icône vectorielle (contour) et sa version pleine, affichée quand l'entrée est celle
 * de l'écran en cours.
 */
enum class MenuEntry(
    val section: MenuSection?,
    @StringRes val label: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    HOME(MenuSection.EXPLORE, R.string.menu_home, Icons.Outlined.Home, Icons.Filled.Home),
    DISCOVER(MenuSection.EXPLORE, R.string.menu_discover, Icons.Outlined.Explore, Icons.Filled.Explore),
    SEARCH(MenuSection.EXPLORE, R.string.menu_search, Icons.Filled.Search, Icons.Filled.Search),

    FAVORITES(MenuSection.LIBRARY, R.string.menu_favorites, Icons.Outlined.StarBorder, Icons.Filled.Star),
    SAVED(MenuSection.LIBRARY, R.string.menu_saved, Icons.Outlined.BookmarkBorder, Icons.Filled.Bookmark),
    HISTORY(MenuSection.LIBRARY, R.string.menu_history, Icons.Outlined.History, Icons.Filled.History),
    DOWNLOADS(MenuSection.LIBRARY, R.string.menu_downloads, Icons.Outlined.Download, Icons.Filled.Download),

    NOTIFICATIONS(
        MenuSection.PREFERENCES, R.string.menu_notifications, Icons.Outlined.Notifications, Icons.Filled.Notifications
    ),
    LANGUAGE(MenuSection.PREFERENCES, R.string.menu_language, Icons.Outlined.Language, Icons.Filled.Language),
    SECURITY(MenuSection.PREFERENCES, R.string.menu_security, Icons.Outlined.Security, Icons.Filled.Security),
    THEME(MenuSection.PREFERENCES, R.string.menu_theme, Icons.Outlined.Palette, Icons.Filled.Palette),

    PREMIUM(
        MenuSection.APP, R.string.menu_premium, Icons.Outlined.WorkspacePremium, Icons.Filled.WorkspacePremium
    ),
    SHARE(MenuSection.APP, R.string.menu_share, Icons.Outlined.Share, Icons.Filled.Share),
    HOW_TO_USE(MenuSection.APP, R.string.menu_how_to_use, Icons.Outlined.Lightbulb, Icons.Filled.Lightbulb),
    ABOUT(MenuSection.APP, R.string.menu_about, Icons.Outlined.Info, Icons.Filled.Info),

    ACCOUNT(null, R.string.menu_account, Icons.Outlined.AccountCircle, Icons.Filled.AccountCircle);

    /** Faux pour une entrée volontairement cachée du menu (aujourd'hui seulement Premium, voir [SHOW_PREMIUM]). */
    val shownInMenu: Boolean get() = this != PREMIUM || SHOW_PREMIUM
}

/**
 * Contenu du menu latéral, à placer dans `ModalNavigationDrawer`. Le tiroir lui-même (glissement, voile, geste,
 * animation d'ouverture et de fermeture) vient de Material 3 ; ici on soigne l'apparence : coins arrondis, couleurs
 * du thème clair ou sombre, rubrique en cours surlignée, et un fondu avec léger glissement des lignes à l'ouverture.
 *
 * [selected] est la rubrique de l'écran affiché (null si aucune), [open] vaut true dès que le menu s'ouvre.
 */
@Composable
fun NovaDrawerSheet(
    selected: MenuEntry?,
    open: Boolean,
    onSelect: (MenuEntry) -> Unit
) {
    // 86 % de la largeur de l'écran, 340 dp au plus : il reste de quoi toucher l'écran pour refermer.
    val width = minOf((LocalConfiguration.current.screenWidthDp * 0.86f).dp, 340.dp)
    ModalDrawerSheet(
        modifier = Modifier.width(width),
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerTonalElevation = 0.dp
    ) {
        Column(Modifier.fillMaxSize()) {
            DrawerHeader(open)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)
            ) {
                var index = 1
                MenuSection.entries.forEach { section ->
                    DrawerSectionTitle(stringResource(section.title))
                    MenuEntry.entries.filter { it.section == section && it.shownInMenu }.forEach { entry ->
                        DrawerRow(
                            entry = entry,
                            selected = selected == entry,
                            open = open,
                            index = index,
                            onClick = { onSelect(entry) }
                        )
                        index += 1
                    }
                }
            }
            DrawerAccount(selected = selected == MenuEntry.ACCOUNT, open = open) { onSelect(MenuEntry.ACCOUNT) }
        }
    }
}

@Composable
private fun DrawerHeader(open: Boolean) {
    Row(
        Modifier.revealOnOpen(open, 0).fillMaxWidth()
            .padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppMark(size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DrawerSectionTitle(title: String) {
    Text(
        title,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun DrawerRow(
    entry: MenuEntry,
    selected: Boolean,
    open: Boolean,
    index: Int,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) scheme.surfaceVariant else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "menuRowBackground"
    )
    val iconTint = when {
        entry == MenuEntry.PREMIUM -> FavoriteColor
        selected -> scheme.primary
        else -> scheme.onSurfaceVariant
    }
    Row(
        Modifier.revealOnOpen(open, index)
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(background)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (selected) entry.selectedIcon else entry.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.width(16.dp))
        Text(
            stringResource(entry.label),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        // Premium n'est pas encore en vente : la pastille le dit dès le menu.
        if (entry == MenuEntry.PREMIUM) MenuPill(stringResource(R.string.menu_badge_soon))
    }
}

/** « Mon compte », en bas du menu : une carte avec un avatar, comme le profil en bas du menu de ChatGPT. */
@Composable
private fun DrawerAccount(selected: Boolean, open: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) scheme.surfaceVariant else scheme.background,
        animationSpec = tween(durationMillis = 200),
        label = "menuAccountBackground"
    )
    Row(
        Modifier.revealOnOpen(open, 16)
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(background)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = MenuEntry.ACCOUNT.selectedIcon,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(28.dp)
            )
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                stringResource(R.string.menu_account),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                stringResource(R.string.menu_account_hint),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Fondu avec léger glissement depuis la gauche, ligne après ligne, quand le menu s'ouvre. L'opacité ne tombe jamais
 * sous 35 % : même pendant un glissement du doigt, avant que le menu ne soit « ouvert », rien ne disparaît.
 */
@Composable
private fun Modifier.revealOnOpen(open: Boolean, index: Int): Modifier {
    val progress = animateFloatAsState(
        targetValue = if (open) 1f else 0f,
        animationSpec = tween(
            durationMillis = 260,
            delayMillis = if (open) 30 + minOf(index, 12) * 22 else 0,
            easing = FastOutSlowInEasing
        ),
        label = "menuReveal"
    )
    return graphicsLayer {
        val value = progress.value
        alpha = 0.35f + 0.65f * value
        translationX = (1f - value) * -20.dp.toPx()
    }
}
