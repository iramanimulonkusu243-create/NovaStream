# NovaStream

NovaStream est une application Android de découverte et d'organisation de contenus vidéo, conçue avec Kotlin et Jetpack Compose.

## Vision

Proposer une expérience mobile moderne permettant de découvrir des vidéos, d'accéder rapidement à des plateformes et de gérer ses contenus enregistrés depuis une interface unique.

## Navigation principale

- **Accueil** : recherche, catégories, raccourcis vers des plateformes et recommandations vidéo.
- **Vidéos courtes** : espace dédié aux formats courts.
- **Jeu** : espace de divertissement et de mini-jeux.
- **Mes dossiers** : contenus téléchargés ou enregistrés, organisés par dossiers.
- **Moi** : profil, préférences et paramètres.

## Principes de conception

- Interface sombre, moderne et lisible.
- Navigation inférieure à cinq onglets.
- Cartes vidéo avec miniature, titre, chaîne, durée et actions.
- Architecture Android native.
- Respect des droits d'auteur, des conditions des plateformes et des protections DRM : les téléchargements seront limités aux contenus et URL pour lesquels l'utilisateur dispose d'une autorisation.

## Stack technique prévue

- Kotlin
- Jetpack Compose et Material 3
- Navigation Compose
- Architecture MVVM
- Room pour les données locales
- DataStore pour les préférences
- Kotlin Coroutines
- Android DownloadManager pour les téléchargements autorisés

## État du projet

Initialisation du dépôt. Le périmètre fonctionnel et l'interface seront développés progressivement.

## Développement

Le projet Android sera ajouté dans le dossier `app/`.
