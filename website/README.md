# Site officiel NovaStream

Site statique de présentation, téléchargement et mise à jour de NovaStream pour Android.

## Aperçu

- Point d'entrée : website/index.html
- Design clair, responsive et adapté aux téléphones.
- Présentation des fonctions documentées dans le README de l'application.
- La zone de téléchargement interroge l'API publique GitHub Releases du dépôt iramanimulonkusu243-create/NovaStream.
- Seuls les APK attachés à une publication stable (ni brouillon ni préversion) sont proposés.
- En l'absence d'une publication stable avec APK, le bouton reste désactivé. Aucun APK de debug ou artefact temporaire n'est présenté comme version officielle.

## Publier une version Android

1. Générer et valider l'APK destiné à la distribution.
2. Vérifier le package Android et la signature de la version par rapport à l'application déjà installée.
3. Créer une GitHub Release stable dans le dépôt NovaStream.
4. Joindre le fichier APK à cette release.
5. Publier la release. Le site affichera automatiquement le tag, la date, les notes et le lien de téléchargement.

Pour permettre une mise à jour sans désinstallation, l'APK doit conserver le même applicationId (com.novastream.app) et être signé avec la même clé de signature que la version installée. Une clé différente empêche Android d'effectuer une mise à jour par-dessus l'application existante.

## Déploiement Cloudflare Pages

Créer un projet Pages relié au dépôt GitHub NovaStream avec les paramètres suivants :

- Framework preset : None
- Production branch : main
- Build command : laisser vide
- Build output directory : website
- Root directory : laisser vide

Cloudflare Pages publiera le contenu de website/. Les changements ne seront visibles sur le domaine public qu'après fusion de la branche de travail dans main et réussite du déploiement Pages.

## Domaine personnalisé

Dans le projet Cloudflare Pages, ouvrir Custom domains, ajouter le domaine ou sous-domaine choisi, puis suivre les instructions DNS affichées par Cloudflare. Ne pas annoncer d'adresse publique avant que le domaine soit configuré et que le déploiement soit réussi.

## Limites connues

- Le dépôt ne contient actuellement aucune GitHub Release stable avec APK ; le bouton restera donc désactivé jusqu'à la première publication officielle.
- La page Web ne peut pas lire de manière fiable la version installée sur le téléphone. Pour une mise à jour, elle propose le dernier APK ; Android décide s'il peut être installé comme mise à jour.
- Le site utilise l'API publique GitHub Releases et les images du dépôt. Une connexion Internet est nécessaire pour charger ces informations.
