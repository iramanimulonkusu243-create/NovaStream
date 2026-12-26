# NovaStream — serveur

Petit service Cloudflare Worker, utilisé par l’application Android :

- il interroge l’API YouTube Data **à la place de l’application** : la clé d’API reste ici, jamais dans l’APK ;
- il économise le quota gratuit de YouTube grâce à des caches et à un plafond de recherches par jour ;
- il se protège des abus (limite de débit par adresse IP, paramètres vérifiés) ;
- il publie la page publique de politique de confidentialité, exigée par YouTube et Google Play.

Il n’y a **plus de connexion Google** : l’application fonctionne sans compte et le serveur ne stocke plus aucun jeton.

## Adresses

| Adresse | Rôle | Cache |
| --- | --- | --- |
| `/` | état du service | non |
| `/privacy` | politique de confidentialité (page web) | 1 heure |
| `/api/youtube/feed?categoryId=&regionCode=&pageToken=` | vidéos populaires, 12 par page | 5 minutes |
| `/api/youtube/search?q=&scope=&categoryId=&regionCode=&pageToken=` | recherche, 12 résultats par page ; `scope` vaut `videos` (par défaut), `all` (vidéos et listes de lecture mélangées) ou `playlists` ; `categoryId` ne s’applique qu’à `videos` | 5 minutes, et 6 heures en base |
| `/api/youtube/playlist?id=&pageToken=` | une page (25 vidéos) d’une liste de lecture ; la première page renvoie aussi `playlist` (titre, chaîne, nombre de vidéos) | 5 minutes |
| `/api/youtube/videos?ids=a,b,c` | détails de 1 à 50 vidéos (pour « mes vidéos enregistrées ») | 5 minutes |
| `/api/youtube/comments?videoId=&order=&pageToken=` | une page (20 fils) de commentaires d’une vidéo, avec leurs premières réponses ; `order` vaut `relevance` (populaires, par défaut) ou `time` (récents) | 5 minutes |
| `/api/youtube/replies?parentId=&pageToken=` | une page (50) de réponses à un commentaire | 5 minutes |
| `/oauth/*` | ancienne connexion Google, supprimée : répond `410` | non |

Seules les requêtes `GET` sont acceptées. Les paramètres sont tous facultatifs sauf `q` (recherche), `ids`, `id` (liste de lecture), `videoId` et `parentId` (commentaires) ; `regionCode` vaut `CD` par défaut, avec repli sur `US` quand YouTube n’a pas de liste pour le pays demandé.

Chaque vidéo renvoyée a la forme :

```json
{
  "kind": "video", "id": "…", "categoryId": "10",
  "title": "…", "channelTitle": "…", "channelId": "…",
  "channelThumbnailUrl": "https://yt3.ggpht.com/…",
  "thumbnailUrl": "https://i.ytimg.com/vi/…/hqdefault.jpg",
  "viewCount": "12345", "likeCount": "321", "durationSeconds": "3723",
  "publishedAt": "2026-01-02T03:04:05Z",
  "language": "fr", "channelCountry": "CD", "tags": ["…"], "commentCount": "1234"
}
```

`channelThumbnailUrl` (photo de la chaîne, 240 px, toujours en https) et `likeCount` peuvent être **vides** : la photo manque quand YouTube ne la renvoie pas, le nombre de « J’aime » quand la chaîne le masque. L’application affiche alors l’initiale de la chaîne, ou rien.

`categoryId` est la catégorie YouTube de la vidéo (10 = musique…) : l’application s’en sert, sur le téléphone seulement, pour retenir ce qui intéresse l’utilisateur.

`language` (langue de l’audio ou du titre, ex. `fr`), `channelCountry` (pays de la chaîne, code à deux lettres, ex. `CD`), `tags` (8 mots-clés au plus) et `commentCount` servent à proposer des **vidéos liées** : même chaîne, même artiste, même langue, même pays, même catégorie ou mêmes mots du titre. Ils sont **vides** (`""` ou `[]`) quand YouTube ne les donne pas ; rien n’est inventé.

Une page de commentaires a la forme `{ "items": […], "nextPageToken": "…" | null, "disabled": false }` ; un commentaire :

```json
{ "id": "Ugx…", "author": "@nom", "authorImageUrl": "https://yt3.ggpht.com/…",
  "text": "…", "likeCount": "10", "publishedAt": "2026-12-01T10:00:00Z",
  "replyCount": "5", "replies": [ { "id": "Ugx….9abc", "author": "…", "text": "…" } ] }
```

Les textes sont envoyés **en texte brut** (jamais de HTML). Quand la chaîne a désactivé les commentaires, la réponse est `200` avec `"items": []` et `"disabled": true` (ce n’est pas une panne).

Une recherche `scope=all` ou `scope=playlists` peut renvoyer, mêlée aux vidéos, des listes de lecture :

```json
{ "kind": "playlist", "id": "PL…", "title": "…", "channelTitle": "…", "channelId": "…",
  "channelThumbnailUrl": "https://yt3.ggpht.com/…", "thumbnailUrl": "https://i.ytimg.com/vi/…/hqdefault.jpg", "itemCount": "42" }
```

`itemCount` est vide quand YouTube ne le donne pas ; `channelThumbnailUrl` (photo de la chaîne) est vide quand elle n’a pas pu être récupérée, et l’application affiche alors l’initiale de la chaîne. La première page d’une liste de lecture (`playlist`) ne la renseigne pas : l’écran d’une liste n’affiche pas de photo de chaîne. Une réponse de recherche ou de liste de lecture a toujours la forme `{ "items": […], "nextPageToken": "…" | null }` (plus `playlist` pour la première page d’une liste de lecture).

Les erreurs ont toujours la forme `{ "error": "…", "code": "…" }` :

| Code | Statut | Signification |
| --- | --- | --- |
| `bad_request` | 400 | paramètre invalide ou manquant |
| `quota_exceeded` | 429 | quota YouTube du jour épuisé (ou plafond de recherches atteint) |
| `rate_limited` | 429 | trop de requêtes depuis cette adresse IP (`Retry-After: 60`) |
| `upstream_error` | 502 | YouTube a répondu par une erreur |
| `server_misconfigured` | 500 | `YOUTUBE_API_KEY` manque |
| `gone` | 410 | ancienne connexion Google |
| `method_not_allowed` / `not_found` | 405 / 404 | |

## Déployer

À faire sur ton ordinateur, dans un terminal (Node 20 ou plus récent). Le Worker existant s’appelle déjà `novastream-oauth` : l’adresse publique ne change pas.

```bash
cd backend
npm install
npx wrangler login      # ouvre le navigateur pour te connecter à Cloudflare
npx wrangler deploy
```

`wrangler.toml` conserve les variables et secrets déjà configurés dans le tableau de bord (`keep_vars = true`). Après le premier déploiement, vérifie dans Cloudflare (Workers, `novastream-oauth`, Settings, Variables and Secrets) que `YOUTUBE_API_KEY` est toujours là. Sinon :

```bash
npx wrangler secret put YOUTUBE_API_KEY
```

Contrôle ensuite dans un navigateur : `…/` doit afficher « online » et `…/privacy` la politique de confidentialité.

### Variables

| Nom | Obligatoire | Rôle |
| --- | --- | --- |
| `YOUTUBE_API_KEY` | oui | clé de l’API YouTube Data (secret) |
| `CONTACT_EMAIL` | avant publication | adresse affichée sur `/privacy` ; absente, la section « Contact » n’apparaît pas |
| `SEARCH_DAILY_CAP` | non | nombre maximal de recherches YouTube par jour (90 par défaut) |

### Limite de débit

`wrangler.toml` déclare une liaison `RATE_LIMITER` (100 requêtes par minute et par adresse IP, comptées par site Cloudflare). Elle est facultative : si le déploiement la refuse (ancienne version de Wrangler : il faut la 4.36 ou plus récente), supprime simplement le bloc `[[ratelimits]]` de `wrangler.toml`, le code l’ignore alors.

## Quota YouTube

Le quota gratuit est de **10 000 unités par jour** (remise à zéro à minuit, heure du Pacifique). Une recherche en coûte **100**, une liste de vidéos **1**, une liste de chaînes **1**, une liste de listes de lecture **1**, les éléments d’une liste de lecture **1**, une page de commentaires **1**, une page de réponses **1**.

- Les vidéos populaires et les détails sont gardés 5 minutes (cache Cloudflare, site par site) : une page n’est redemandée à YouTube qu’une fois toutes les 5 minutes environ, quel que soit le nombre d’utilisateurs.
- Les recherches sont gardées 6 heures dans la base D1 (YouTube autorise jusqu’à 30 jours) : une même recherche ne coûte qu’une fois. Une recherche `scope=all` ou `playlists` coûte 2 unités de plus (nombre de vidéos des listes trouvées, puis photos de leurs chaînes).
- Le fil **Pour vous** de l’application ne déclenche aucune recherche : il réutilise les listes « tendances » et des catégories (1 unité) et les résultats de recherche déjà reçus sur le téléphone.
- Une liste de lecture coûte 4 unités à la première page (éléments, informations de la liste, détails des vidéos, photos des chaînes) et 3 unités ensuite ; chaque page est gardée 5 minutes.
- Les photos de chaîne coûtent **1 unité de plus par page** : un seul appel `channels` récupère toutes les chaînes d’une page (50 au plus) ; les listes de lecture d’une recherche ont leur propre appel (1 unité, en parallèle de celui des listes). Si un appel échoue (quota, panne), les vidéos et les listes sont servies quand même, sans photo.
- Les **vidéos liées** n’utilisent jamais la recherche (100 unités) : l’application les construit avec les vidéos déjà reçues, la liste « mises en ligne » de la chaîne (3 à 4 unités) et, s’il en manque, les populaires de la catégorie (1 à 2 unités). YouTube a d’ailleurs supprimé le paramètre `relatedToVideoId`.
- Les commentaires ne sont demandés qu’à l’ouverture de la fenêtre « Commentaires » (1 unité par page de 20, gardée 5 minutes).
- Le plafond est de 90 recherches par jour (9 000 unités), ce qui laisse de la marge aux autres appels. Au-delà, l’application reçoit `quota_exceeded` et affiche un message clair au lieu de planter.

Avant le lancement public, demande une extension de quota à YouTube (formulaire de conformité des services API) : sans elle, une application populaire épuise ces 90 recherches très vite.

## Base de données (D1)

Le serveur crée tout seul deux petites tables dans la base `novastream-oauth-db` :

- `search_cache` : résultats de recherche gardés 6 heures, puis supprimés ;
- `api_usage` : nombre de recherches par jour (7 jours conservés).

Elles ne contiennent aucune donnée personnelle : ni adresse IP, ni identifiant d’appareil.

## Nettoyage de l’ancienne connexion Google (facultatif, à faire une fois)

L’ancienne version stockait un jeton Google chiffré dans la base. Il n’est plus utilisé ; pour tout effacer :

1. Révoque l’accès de NovaStream sur <https://myaccount.google.com/permissions> (compte Google qui s’était connecté).
2. Supprime les deux anciennes tables, `oauth_sessions` et `google_tokens` : console de la base `novastream-oauth-db` dans Cloudflare (D1), avec `DROP TABLE oauth_sessions;` puis `DROP TABLE google_tokens;`.
3. Supprime les secrets devenus inutiles : `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` et `TOKEN_ENCRYPTION_KEY` (tableau de bord Cloudflare, ou `npx wrangler secret delete <NOM>`).

## Politique de confidentialité

Le texte de `/privacy` est **le même** que celui de l’application. Sa source unique est `app/src/main/res/values/strings.xml` (clés `privacy_*`) : le script `tools/sync_privacy_page.py` le recopie dans `src/privacy-text.js` (fichier généré, à ne pas modifier à la main). Après toute modification du texte :

```bash
python3 tools/sync_privacy_page.py        # depuis la racine du dépôt (ou : cd backend && npm run privacy)
```

puis redéploie le serveur et augmente `CURRENT_POLICY_VERSION` dans `AppPreferences.kt` pour que l’application redemande l’acceptation. La CI échoue si `privacy-text.js` n’est plus à jour.

## Tests

```bash
cd backend
npm run check    # vérification de syntaxe
npm test         # sans réseau ni dépendance
```

YouTube, le cache Cloudflare, D1 et le limiteur de débit sont simulés : les tests vérifient la forme des réponses, l’ordre des vidéos, les photos de chaînes (et leur repli quand elles manquent), les listes de lecture, le cache de recherche, le plafond journalier, les erreurs de quota (429) et le fait que la clé d’API n’apparaît jamais dans une réponse ni dans les journaux.

Pour essayer le serveur en local : `npx wrangler dev` (il lit les secrets dans un fichier `.dev.vars`, ignoré par git, par exemple `YOUTUBE_API_KEY=…`).
