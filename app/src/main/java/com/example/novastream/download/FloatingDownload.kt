package com.example.novastream.download

/**
 * Le bouton de téléchargement flottant de l'application (rond, rouge profond, en bas à droite de la page) est un filet de
 * sécurité : il n'apparaît que si la page contient un fichier à télécharger et qu'aucun bouton rond de la page n'est visible
 * à l'écran (fichier plus loin dans la page, trop petit pour porter un bouton, ou recouvert par la page elle-même).
 * Dès qu'un bouton de la page est affiché, c'est lui qui sert : jamais deux boutons à la fois.
 *
 * @param pageUrl adresse de la page affichée : jamais de bouton sur YouTube (voir [canOfferDownloads])
 * @param files nombre de fichiers que la page annonce (voir `window.NovaDownload.status` dans DownloadScript.kt)
 * @param pageButtons nombre de boutons ronds actuellement affichés par la page
 * @param hasError la page ne s'affiche pas (hors ligne, certificat refusé)
 */
fun showsFloatingDownload(pageUrl: String?, files: Int, pageButtons: Int, hasError: Boolean): Boolean =
    !hasError && files > 0 && pageButtons <= 0 && canOfferDownloads(pageUrl)

/**
 * Temps pendant lequel cette situation doit durer avant que le bouton flottant paraisse : pendant un défilement, les boutons
 * de la page passent en un instant d'un fichier à l'autre, et le bouton flottant ne doit pas clignoter entre les deux.
 */
const val FLOATING_DOWNLOAD_DELAY_MS = 500L
