# NovaStream

NovaStream est une application Android native de découverte vidéo et de navigation Web, développée en Kotlin et Jetpack Compose.

## Navigation principale

L'application utilise quatre onglets :
- **Accueil** : recherche YouTube, catégories, raccourcis vers des sites et flux de vidéos publiques récupérées depuis YouTube Data API v3 via le Worker NovaStream.
- **Vidéos courtes** : accès au service officiel YouTube Shorts. L'API YouTube Data ne fournit pas de flux Shorts public dédié permettant de reconstruire librement l'expérience TikTok dans l'application.
- **Mes dossiers** : vidéos locales importées, favoris, historique de lecture locale et téléchargements directs uniquement lorsque l'utilisateur est autorisé à récupérer le fichier.
- **Moi** : profil et connexion Google/YouTube via le flux OAuth configuré.

## Technologies

- Kotlin, Jetpack Compose et Material 3
- AndroidX Media3 / ExoPlayer pour les fichiers locaux et les flux directs autorisés
- Room pour les données locales
- Coil pour les miniatures et favicons
- WebView pour la navigation intégrée
- Cloudflare Worker et D1 pour le flux OAuth et le proxy YouTube
- YouTube Data API v3

## Fonctionnalités actuellement présentes

- Le flux public et la recherche vidéo utilisent les routes Worker `/api/youtube/feed` et `/api/youtube/search`.
- Les cartes affichent les miniatures, titres, chaînes, vues et durées retournés par l'API.
- La pagination du flux est demandée explicitement depuis l'écran d'accueil.
- La recherche reconnaît les domaines et URL pour les ouvrir dans le navigateur intégré.
- Le catalogue de sites est filtrable et permet de gérer les favoris.
- La navigation Web comprend précédent, suivant et actualisation.
- Les vidéos du téléphone sont importées via le sélecteur Android et organisées localement avec Room.

## Limites connues — ne pas présenter comme terminées

- **Abonnements YouTube** : la récupération authentifiée des abonnements n'est pas encore reliée au flux. La catégorie affiche donc un message explicite au lieu de présenter le flux populaire comme des abonnements.
- **Shorts** : ouverture du service officiel YouTube ; pas encore de lecteur vertical natif alimenté par un flux Shorts officiel.
- **Recommandations personnalisées** : l'API publique ne donne pas accès à l'algorithme privé de recommandations YouTube.
- **Lecteur des vidéos YouTube** : les vidéos sont ouvertes sur le service officiel dans le navigateur intégré. ExoPlayer n'est pas utilisé pour lire directement les pages YouTube.
- **Historique et onglets du navigateur** : pas encore disponibles.
- **Suggestions de recherche** : pas encore disponibles.
- **Photo de profil des chaînes et date de publication dans les cartes** : les champs sont partiellement disponibles dans la réponse API mais pas encore affichés dans toutes les cartes.

## Respect des services

NovaStream ne doit pas scraper YouTube, contourner DRM, ni simuler des téléchargements de vidéos YouTube. Les téléchargements restent limités aux fichiers directs que l'utilisateur est autorisé à télécharger.
