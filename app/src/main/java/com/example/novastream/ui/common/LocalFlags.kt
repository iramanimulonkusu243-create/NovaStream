package com.example.novastream.ui.common

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.novastream.sites.SiteIconStore

/**
 * Économie de données : miniatures (320 × 180) et photos de chaînes plus légères. Fournie par NovaRoot à partir du
 * réglage de Paramètres (activée par défaut) ; les composants la lisent ici plutôt que de la recevoir de chaque écran.
 */
val LocalDataSaver = compositionLocalOf { true }

/** Icônes des sites déjà téléchargées sur le téléphone (voir [SiteIconStore]). Fournie par NovaRoot. */
val LocalSiteIcons = staticCompositionLocalOf<SiteIconStore> { error("SiteIconStore non fourni par NovaRoot") }
