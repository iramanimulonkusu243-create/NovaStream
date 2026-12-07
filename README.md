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

Le dépôt contient le squelette Android Gradle et une première interface Jetpack Compose avec cinq onglets. La recherche filtre les vidéos de démonstration, le mini-jeu du nombre secret fonctionne et les vidéos peuvent être ajoutées à Mes dossiers pendant la session. Les éléments ajoutés à Mes dossiers sont maintenant conservés localement avec Room, même après fermeture de l'application. Le gestionnaire Android DownloadManager accepte les liens directs HTTP/HTTPS fournis par l'utilisateur, pour les fichiers qu'il est autorisé à télécharger. Aucune plateforme vidéo n'est encore connectée et les protections DRM ne sont pas contournées.

## Développement

Le module Android se trouve dans le dossier `app/`. Ouvre le dépôt avec Android Studio ou un environnement compatible Gradle, puis synchronise le projet. Le Gradle Wrapper est configuré pour Gradle 8.13.


## Lecteur vidéo (étape 4)

Le lecteur utilise AndroidX Media3 / ExoPlayer 1.11.1. Depuis une carte vidéo, l'utilisateur ouvre le lecteur, colle une URL directe HTTP ou HTTPS autorisée, puis utilise les commandes natives de lecture, pause et progression. Les cartes de démonstration ne contiennent pas de flux vidéo réel. La lecture de pages de plateformes ou le contournement de DRM n'est pas pris en charge.

## Bibliothèque locale (étape 5)

- Import de vidéos depuis le téléphone avec le sélecteur de documents Android (sans demander un accès global au stockage).
- Conservation des références aux fichiers et des favoris dans Room.
- Lecteur local basé sur Media3 / ExoPlayer.
- Mémorisation de la position de lecture à la fermeture du lecteur pour reprendre plus tard.
- Filtres **Tout**, **Favoris** et **Historique** dans Mes dossiers.
- Migration Room 1 vers 2 pour conserver les vidéos déjà enregistrées par les versions précédentes.

Les vidéos importées restent des fichiers du téléphone : NovaStream conserve une autorisation d'accès au document choisi, sans copier le fichier ni l'envoyer sur un serveur.

