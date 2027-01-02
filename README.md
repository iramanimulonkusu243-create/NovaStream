# NovaStream

NovaStream est une application Android (Kotlin, Jetpack Compose) pour **découvrir et regarder des vidéos YouTube sans quitter l’application**, **naviguer sur le Web avec un navigateur intégré** (et **y télécharger** images, vidéos, sons et fichiers, sauf sur YouTube et Facebook), **regarder les vidéos de son téléphone** et **enregistrer les statuts WhatsApp déjà regardés**. Elle fonctionne **sans compte** : aucune connexion Google n’est demandée. Le thème et la langue **suivent ceux du téléphone par défaut** (clair ou sombre ; français ou anglais) et se changent dans le menu latéral (**Thème**, **Langue**) ou dans **Moi, Paramètres**. Un **menu latéral** (bouton en haut à gauche, ou glissement depuis le bord gauche de l’écran) donne accès à toutes les rubriques (voir plus bas), en français ou en anglais.

## L’application

| Onglet | Ce qu’on y trouve |
| --- | --- |
| **Accueil** | en haut, une barre de recherche (un appui ouvre l’**écran de recherche**) et l’icône **Téléchargements**, avec une pastille quand des téléchargements sont en cours. Dessous : les catégories (**Pour vous**, Tendances, Musique, Actualités, Divertissement, Sport, Technologie, Films, Éducation), les raccourcis (Google, YouTube, Facebook, Snapchat, **Status** (les statuts WhatsApp, avec l’icône de l’application WhatsApp installée sur le téléphone), **Netflix**, Autres sites), puis, après un espace d’**au moins 1 cm**, les vidéos avec la **photo de chaque chaîne**, en défilement infini. **Quand on descend dans la liste, la barre de recherche, les catégories et les raccourcis défilent avec les vidéos** jusqu’à disparaître en haut ; **un simple geste vers le haut les fait redescendre**. Toucher une miniature **lit la vidéo dans l’application** ; saisir une adresse web (ou toucher un raccourci) l’ouvre dans le **navigateur intégré**. La liste se renouvelle **toutes les heures**. Le catalogue « Tous les sites » (recherche, catégories, favoris, récents) s’ouvre depuis les raccourcis. |
| **Lecture** (écran ouvert depuis une miniature) | lecteur YouTube intégré (qualité, sous-titres, vitesse et plein écran du lecteur officiel), photo et nom de la chaîne, vues, âge, nombre de « J’aime » (lecture seule), Enregistrer, Partager, YouTube, les **commentaires** (feuille du bas), puis **À suivre** : des vidéos **liées** à celle qu’on regarde (même chaîne, même artiste ou même titre, même langue, même pays, même catégorie). Un bouton rond **« retour en haut »** apparaît dès qu’on descend dans la page. En paysage, la vidéo occupe tout l’écran. Dans le lecteur, choisir une vidéo de la liste « Autres vidéos » la lit **dans NovaStream** (voir « Commentaires, vidéos liées et Autres vidéos »). |
| **Shorts** | la page YouTube Shorts, dans le navigateur intégré, **avec le son** (la lecture automatique n’est autorisée que dans cet onglet ; ailleurs, une page ne peut pas lancer un son toute seule). Sur le premier Short du fil, **tirer l’écran vers le bas** (en partant du haut) recharge le fil ; sur les autres Shorts ce geste ramène au Short précédent, comme sur YouTube. L’icône de l’onglet est un dessin propre à NovaStream (vidéo verticale), pas le logo de YouTube Shorts. |
| **Mes dossiers** | le même écran que l’icône Téléchargements de l’accueil, à cinq onglets : **Téléchargements** (en cours, avec vitesse et temps restant, puis terminés, et statuts WhatsApp enregistrés), **Vidéos**, **Musique**, **Privé** (verrouillé par le code du téléphone) et **Bibliothèque** (vidéos YouTube enregistrées, qui se lisent dans l’application ; vidéos du téléphone avec reprise là où on s’était arrêté ; lien direct vers un fichier vidéo (mp4, webm…) à lire ou télécharger quand on en a le droit). Voir « Mes dossiers » plus bas. |
| **Moi** | statistiques, **Paramètres (apparence : comme le téléphone par défaut, clair ou sombre)**, partage de l’application, vidage des caches (y compris les cookies du navigateur intégré), politique de confidentialité, Conditions d’utilisation de YouTube. C’est aussi l’écran qu’ouvre **Mon compte** dans le menu latéral (l’application n’a pas de compte). |

### Menu latéral

Il s’ouvre avec le bouton à trois traits, en haut à gauche de l’accueil, de Mes dossiers et de Moi, ou en faisant glisser l’écran depuis le bord gauche sur ces trois écrans (l’onglet Shorts n’a ni bouton ni glissement, pour ne pas gêner le défilement des vidéos) ; on le ferme en touchant en dehors, en le faisant glisser vers la gauche ou avec le retour d’Android. Les rubriques apparaissent l’une après l’autre à l’ouverture, et il suit le thème clair ou sombre. Chaque rubrique a une icône vectorielle (Material Icons) et **une vraie action** :

| Section | Rubrique | Ce qu’elle fait |
| --- | --- | --- |
| Explorer | **Accueil** | revient à l’accueil, sur « Pour vous », sans recherche en cours |
| | **Découvrir** | accueil, catégorie **Tendances** |
| | **Recherche** | ouvre l’écran de recherche |
| Ma bibliothèque | **Favoris** | sites favoris (étoile du catalogue « Tous les sites ») et vidéos du téléphone favorites (étoile dans la Bibliothèque) |
| | **Enregistrés** | Mes dossiers, onglet **Bibliothèque** (vidéos YouTube enregistrées avec le marque-page) |
| | **Historique** | vidéos ouvertes (100 au plus), recherches récentes et sites récents, avec suppression d’un élément ou de tout |
| | **Téléchargements** | Mes dossiers, onglet **Téléchargements** |
| Préférences | **Notifications** | interrupteur « Suivre l’avancement » (notification de progression ou seulement à la fin) et raccourci vers les réglages Android des notifications |
| | **Langue** | Comme le téléphone, Français ou English ; s’applique tout de suite |
| | **Sécurité** | masquer l’aperçu et bloquer les captures d’écran, effacer l’historique des vidéos, droits de l’application (réglages Android) |
| | **Thème** | Clair, Sombre ou Comme le téléphone ; s’applique tout de suite |
| NovaStream | **Premium** | écran honnête « Bientôt disponible » : aucun paiement n’existe encore (voir plus bas) |
| | **Partager** | la feuille de partage d’Android avec l’adresse de l’application sur Google Play |
| | **Comment utiliser** | guide en sept étapes, chacune avec un bouton **Ouvrir** vers l’écran concerné (remplace « Aide et assistance ») |
| | **À propos** | version, description, informations légales, contact (si l’e-mail est renseigné) et logiciels libres utilisés |
| Pied du menu | **Mon compte** | ouvre l’écran **Moi** |

- Il n’y avait **pas de menu latéral** avant : ni onglet « Jeux », ni « Aide et assistance ». Le seul jeu était la ligne « Mini-jeu : devine le nombre » de l’écran Moi : elle est retirée (l’écran du jeu et ses tests restent dans le code, sans accès depuis l’application).
- **Premium** ne vend rien : pas de facturation Google Play, pas de bouton d’achat. Les règles de l’API YouTube interdisent de faire payer la lecture de vidéos YouTube ou l’accès à leurs données ; un futur Premium ne pourra donc porter que sur d’autres fonctions (idées à valider : thèmes de couleurs, verrouillage de l’application par empreinte ou code, chiffrement de l’espace privé de « Mes dossiers », qui est gratuit pour l’instant). Le bouton « Donner mon avis » n’apparaît que si l’e-mail de contact est renseigné.
- **Langue** : le français et l’anglais sont fournis (`res/values/strings.xml` et `res/values-en/strings.xml`). Le choix est gardé dans les préférences et appliqué dès le démarrage de l’application. Pour ajouter une langue : créer `res/values-xx/strings.xml` (mêmes clés) et ajouter une ligne à `AppLanguage`. Le texte de confidentialité en anglais est une traduction de courtoisie ; la page web `/privacy` du serveur reste en français.
- **Historique des vidéos** : l’application garde sur le téléphone les identifiants des 100 dernières vidéos YouTube ouvertes (rien d’autre) ; titres et miniatures sont redemandés au serveur à l’affichage. La politique de confidentialité le dit, tout comme elle décrit les téléchargements, l’espace privé, les commentaires et les vidéos liées (version 5 : les utilisateurs doivent la réaccepter).
- **Notifications** : NovaStream n’envoie aucune notification de lui-même ; seuls les téléchargements en affichent une, gérée par Android.

### Recherche

Un appui sur la barre de l’accueil ouvre un écran qui ne montre que la **saisie** et les **recherches récentes** (20 au plus, gardées sur le téléphone ; un appui long en supprime une, la corbeille les efface toutes), puis les **tendances du moment**. « ENTRER » (ou la touche entrée du clavier) revient à l’accueil avec les résultats : vidéos et **listes de lecture** mélangées, avec les filtres **Tout / Listes de lecture / catégories**. Une adresse web saisie s’ouvre dans le navigateur intégré. Toucher une liste de lecture ouvre son contenu, avec **Tout lire**.

Les « tendances du moment » sont les noms de chaînes de la liste des tendances : ce ne sont **pas** des statistiques de recherche (YouTube n’en donne pas aux applications).

### Pour vous, et renouvellement toutes les heures

Comme YouTube, NovaStream retient ce qui intéresse l’utilisateur et le propose en premier, mais **tout est calculé et gardé sur son téléphone** : chaque vidéo ouverte (poids 3), enregistrée (4) ou trouvée parmi les premiers résultats d’une recherche (0,3 chacune), et chaque catégorie touchée (1), renforce sa catégorie et sa chaîne. Les poids baissent de moitié en 14 jours, pour suivre les envies récentes. L’onglet **Pour vous** mélange les tendances, les catégories préférées (3 au plus) et les vidéos des recherches récentes ; les vidéos déjà ouvertes passent après les autres, et un peu de hasard, stable pendant une heure, change l’ordre à chaque heure : les miniatures changent donc toutes les heures. Une liste chargée depuis moins d’une heure n’est pas redemandée au serveur, ce qui économise les données ; en ouvrant l’application ou en revenant dessus, une liste plus vieille est renouvelée. Dans **Moi, Paramètres**, on peut couper « Pour vous » et effacer les centres d’intérêt et les recherches.

Pourquoi pas la connexion à un compte Google ? **L’API YouTube ne donne à aucune application l’historique de recherche ou de visionnage d’un compte, ni ses recommandations**, même avec une connexion : elle ne donne que les abonnements et les vidéos aimées, et demande une validation de Google. Une application qui affiche pourtant l’historique YouTube de l’utilisateur le fait en ouvrant YouTube dans une page web connectée à son compte, ce qui n’est pas reproductible ici de façon conforme (Google refuse la connexion dans un navigateur intégré, et contourner ce refus est interdit).

### Télécharger depuis le navigateur intégré

Dans le **navigateur intégré** (jamais sur YouTube ni Facebook), un **bouton rond rouge**, avec une petite animation au toucher, apparaît en bas à droite de chaque image, vidéo, son ou fichier téléchargeable (PDF, archive, document…) que la page expose clairement. Le bouton **ne lance jamais un téléchargement à lui seul** : il ouvre, après quelques instants d’analyse, une **feuille de choix** qui propose :

- les **vidéos** de la page, de la plus petite à la plus grande qualité (144P… 1080P HD), avec leur poids quand le site l’indique, les **sons** (128K, 256K, MP3, M4A…), les **images** et les autres **fichiers** ;
- le **nom** du fichier (bouton **Renommer**) et le **dossier** (**Modifier** : Téléchargements, Films, Musique, Images ou Documents, toujours dans un sous-dossier `NovaStream`), avec l’espace libre ;
- le gros bouton rouge **TÉLÉCHARGER**, qui lance le téléchargement et ouvre **Mes dossiers**.

Règles : seules les adresses **https** sont proposées (une adresse http est passée en https) ; les fichiers **blob:, data:, les flux HLS/DASH et les contenus protégés** ne s’enregistrent pas (la feuille le dit) ; les cookies d’un site ne sont envoyés qu’à ce site, jamais à un autre ; chaque fichier est vérifié avant d’être proposé (type, poids, redirections suivies, cinq au plus). Les **vidéos YouTube et les contenus de Facebook ne sont jamais téléchargeables depuis NovaStream** : aucun bouton de téléchargement n’y apparaît. Pour ce test, les téléchargements restent disponibles sur les autres sites.

Limites : NovaStream ne **convertit pas** une vidéo en son (la rubrique Musique ne liste que les fichiers audio que la page expose elle-même) ; « Renommer » change le nom **affiché** dans NovaStream, pas le nom du fichier sur le téléphone ; les vidéos d’un cadre (iframe) d’une autre page ne sont pas détectées.

### Mes dossiers

L’icône en haut à droite de l’accueil et l’onglet **Mes dossiers** de la barre du bas ouvrent **le même écran** :

- **Téléchargements** : « En cours de téléchargement » (miniature avec la qualité et la durée, avancement, **vitesse** et **temps restant**, « En attente… » tant que rien n’est reçu ; trois lignes, puis **Afficher plus**), puis « Téléchargé » (miniature, nom, `taille | TYPE | date` ; huit lignes, puis **Tous les fichiers**) ; les statuts WhatsApp enregistrés y figurent aussi ;
- **Vidéos** et **Musique** : les fichiers terminés, filtrés par type ;
- **Privé** : voir plus bas ;
- **Bibliothèque** : l’ancien écran « Mes vidéos » (vidéos YouTube enregistrées, vidéos du téléphone, lien direct).

En haut à droite, la **corbeille** démarre la **sélection** (un appui long sur un fichier aussi) pour en supprimer plusieurs d’un coup ; les **trois points** choisissent le **tri** (date, nom ou taille). Chaque fichier a un menu : **Ouvrir** (vidéo ou son dans le lecteur de NovaStream, image en grand, autre fichier dans une application du téléphone), **Renommer**, **Partager**, **Déplacer vers l’espace privé**, **Informations**, **Ouvrir la page d’origine** et **Supprimer** ; un téléchargement en cours se **annule** ou se rouvre sur sa page d’origine.

**Espace privé.** « Déplacer vers l’espace privé » **copie** le fichier dans le stockage interne de NovaStream, puis supprime l’original : il disparaît de la galerie et des autres applications. L’onglet Privé ne s’ouvre qu’avec le **code, le schéma ou l’empreinte du téléphone** (un verrouillage d’écran est donc nécessaire), se referme dès que l’application quitte l’écran ou qu’on change d’onglet, et bloque les captures d’écran tant qu’il est ouvert. **Ce n’est pas un coffre chiffré** : Android isole ces fichiers, mais ils ne sont pas chiffrés, et **ils disparaissent si l’application est désinstallée ou si ses données sont effacées**. « Sortir de l’espace privé » les remet dans `Téléchargements/NovaStream`. Les vidéos YouTube n’y figurent pas (voir plus bas).

### Commentaires, vidéos liées et « Autres vidéos »

- **Commentaires** : un bouton de la page de lecture ouvre une feuille comme sur YouTube : commentaires **Populaires** ou **Récents**, photo et nom de l’auteur, date, « J’aime », réponses (« N réponses », puis « Afficher plus de réponses »), « Lire la suite » pour les longs textes. Ils sont en **lecture seule** : écrire, répondre ou aimer demande un compte Google, que NovaStream ne gère pas. Ils ne sont demandés au serveur qu’à l’ouverture de la feuille et ne sont **jamais gardés sur le disque**.
- **À suivre** : les vidéos proposées sous la lecture sont **liées** à la vidéo ouverte : d’abord la même chaîne, puis le même artiste ou le même titre, la même langue, le même pays de la chaîne, la même catégorie ou des mots-clés communs. Des vidéos sans lien ne complètent la liste que s’il y en a moins de huit.
- **« Autres vidéos »** (la liste que le lecteur YouTube montre en bas de la vidéo) : choisir une vidéo **la lit dans NovaStream** au lieu d’ouvrir YouTube ; un appui sur la chaîne, le titre, le logo ou une publicité ouvre la page dans le navigateur intégré. Cette liste appartient à YouTube : l’API officielle ne permet ni de la lire ni de la modifier, donc elle peut différer de « À suivre » (NovaStream ne l’invente pas et ne la recopie pas).

### Petite fenêtre (image dans l’image)

Quand on regarde une vidéo **du téléphone ou téléchargée** (Mes dossiers) et qu’on quitte l’application avec le bouton Accueil d’Android, la lecture continue dans une **petite fenêtre flottante** à la forme de la vidéo (horizontale ou verticale), avec lecture et pause ; fermer la fenêtre arrête la lecture. Il faut Android 8 ou plus. Cela ne concerne **jamais les vidéos YouTube** (règles de l’API YouTube) ni les liens directs.

### Statuts WhatsApp

Le raccourci **Status** de l’accueil ouvre l’écran **Statuts WhatsApp**. NovaStream **ne se connecte pas** à WhatsApp : l’utilisateur autorise, avec le sélecteur de dossiers d’Android, la lecture du seul dossier `.Statuses` où WhatsApp (ou WhatsApp Business) garde les statuts déjà regardés ; l’application l’ouvre directement sur le bon dossier. Elle liste les images et les vidéos, les montre, et copie celles qu’on choisit dans **Images/NovaStream** ou **Films/NovaStream**, ce qui n’exige aucune permission de stockage sur Android 10 et plus (Android 9 et moins demandent l’écriture). Le nom de WhatsApp ne désigne ici que l’application tierce ; l’icône du raccourci est **celle de l’application WhatsApp installée sur le téléphone**, telle qu’Android l’affiche (NovaStream ne la dessine jamais) ; sans WhatsApp installé, l’icône du site de WhatsApp (téléchargée une fois, comme celles des autres raccourcis), puis une pastille verte générique, la remplacent. Le propriétaire de l’application peut imposer sa propre image en ajoutant un fichier `app/src/main/res/drawable/whatsapp_icon.png`, qui passe avant tout le reste, et l’écran rappelle que NovaStream n’est ni affiliée à WhatsApp ni approuvée par elle.

### Hors connexion et économie de données

- les **miniatures et photos de chaînes** déjà affichées sont gardées dans le stockage de l’application (150 Mo au plus) et s’affichent sans réseau ; elles sont **purgées tous les 25 jours**, car les règles de l’API YouTube interdisent de garder ses données plus de 30 jours. Elles ne sont donc pas « permanentes » ;
- les **vidéos** ne se lisent pas hors connexion : le lecteur le dit tout de suite au lieu d’attendre ;
- les **icônes des sites** sont téléchargées une seule fois, à la première ouverture après acceptation de la confidentialité, et gardées sur le téléphone ;
- **Économiser les données** (désactivé par défaut, réglable dans Paramètres) charge des miniatures de 320 x 180 px et des photos de chaîne de 120 px au lieu de la haute définition (miniatures de 1280 x 720 px en WebP, environ moitié moins lourdes qu’un JPEG, avec repli automatique sur 640 x 480 puis 480 x 360 quand YouTube n’a pas la plus grande) ; les listes de moins d’une heure ne sont pas redemandées ; les réponses du serveur sont mises en cache ; seules les images visibles sont chargées.

### Navigateur intégré

Toute adresse web s’ouvre **dans l’application**, jamais automatiquement dans un autre navigateur : saisie sur l’accueil, raccourcis, catalogue de sites, liens légaux. Il démarre sur la page d’accueil de Google (avec son logo) ; la barre du haut accepte une adresse ou une recherche, et la barre du bas donne précédent, suivant, accueil Google, actualiser et **Ouvrir dans le navigateur du téléphone** (un appui explicite, pour les sites qui refusent les navigateurs intégrés).

Règles de sécurité (fonctions testées : `decideNavigation`, `resolveWebAddress`, `canOpenSecurePopup`) : seules les pages **https** s’affichent (une adresse http est passée en https) ; pas de contenu mixte ; certificat invalide = refus, sans bouton « continuer quand même » ; pas d’accès aux fichiers de l’application ; les cookies tiers sont autorisés dans le WebView du navigateur pour améliorer la compatibilité des sessions et des sites intégrés (cela peut aussi permettre à des services tiers d’utiliser leurs cookies de suivi) ; les fenêtres secondaires ne sont acceptées que depuis une page HTTPS valide après un geste utilisateur (une seule à la fois) ; les schémas `intent:`, `market:`, `file:`, `javascript:` et autres sont ignorés ; `mailto:`, `tel:` et `sms:` sont confiés à l’application du téléphone ; caméra, micro et position refusés ; les téléchargements ne se font que par le bouton rond rouge et sa feuille de choix (jamais automatiquement, jamais sur YouTube). **Limite importante : Google bloque les connexions OAuth lancées dans un navigateur intégré** (`403 disallowed_useragent`) ; activer les cookies ou les fenêtres ne contourne pas cette règle. Une connexion Google doit passer par le navigateur système/Custom Tabs ou une intégration native autorisée. Certains autres sites peuvent aussi refuser les WebView ou renvoyer leurs propres erreurs HTTP ; NovaStream ne peut pas garantir que chaque service autorise la connexion.

**Audit du navigateur intégré (Facebook, Pinterest, Snapchat…).** Ce que le code d’avant faisait, et ce qui a changé (fonctions pures testées : `allowsSubFrameLoad`, `isGoogleSignInUrl`, `classifyHttpStatus`, `isOutdatedWebView`, `cookieDomainsFor`… dans `WebCompat.kt`) :

- **Fenêtres de connexion.** Une page qui ouvre une fenêtre avec `window.open(…)` et des dimensions (connexion Facebook, Apple, GitHub, partage…) obtient maintenant une **vraie fenêtre visible** posée par-dessus le navigateur, **reliée à la page d’origine** (`window.opener`, `postMessage`), que la page ferme avec `window.close()` ou que l’on ferme avec la croix ; Retour revient dans la fenêtre puis la ferme. Avant, la fenêtre était invisible puis détruite après avoir recopié son adresse dans la page : le lien avec la page était perdu et ces connexions ne pouvaient pas se terminer. Les liens `target=_blank` continuent de s’ouvrir dans la page principale.
- **Erreurs HTTP.** Une page qui répond par une erreur (400, 401, 403, 429, 5xx) n’est plus remplacée par un écran plein : elle reste affichée, et un **bandeau** donne le code, ce que cela veut dire et une action (réessayer, ouvrir dans le navigateur du téléphone, et pour l’erreur 400 **effacer les données de ce site seulement** : un cookie périmé ou trop gros est une cause fréquente de « Bad Request »). Les erreurs réseau montrent leur **détail technique** (par exemple `net::ERR_NAME_NOT_RESOLVED`).
- **Connexion Google.** Quand un site propose « Continuer avec Google », Google refuse sa page dans un navigateur intégré (règle de Google, non contournée : l’identité du navigateur n’est pas falsifiée). Un bandeau l’explique et propose d’ouvrir la page du site dans le navigateur du téléphone ; une connexion faite là n’est pas partagée avec NovaStream. Les autres méthodes de connexion du site (e-mail, téléphone) fonctionnent dans NovaStream.
- **Cadres intégrés (iframes).** `about:blank`, `about:srcdoc`, `blob:` et `data:` ne sont plus annulés ; http, `intent:`, `market:`, `file:`, `content:` restent refusés.
- **Envoi de fichiers.** Les boutons « Choisir un fichier » des sites (photo, publication) ouvrent maintenant le sélecteur de fichiers du téléphone.
- **Sessions.** Les cookies sont écrits sur le disque quand l’application passe en arrière-plan et à la fermeture de la page, pour que les connexions survivent à l’arrêt de l’application par Android.
- **Moteur Web ancien.** Si Android System WebView a une version majeure inférieure à 100, un bandeau (une fois par lancement) propose de le mettre à jour ; c’est un avertissement, pas un diagnostic.

Non vérifié sur téléphone (aucun appareil disponible pour l’audit) : l’effet réel de ces corrections sur Facebook, Pinterest et Snapchat. Si une page échoue encore, le bandeau ou l’écran d’erreur donne maintenant le code ou le détail technique à transmettre.

### Ce que l’application ne fait pas, volontairement

Pour respecter les règles de l’API YouTube et de Google Play :

- elle lit les vidéos YouTube **uniquement avec le lecteur intégré officiel de YouTube** (API IFrame, bibliothèque [android-youtube-player](https://github.com/PierfrancescoSoffritti/Android-YouTube-Player)) : rien n’est dessiné par-dessus, ni publicité retirée, ni vidéo extraite ;
- elle ne propose **ni téléchargement de vidéos YouTube, ni lecture en arrière-plan ou « piste audio seule », ni fenêtre flottante (popup)** pour ces vidéos : ces fonctions, courantes dans certaines applications concurrentes, sont interdites par les règles de l’API YouTube. Le lien direct (Mes dossiers, onglet Bibliothèque) n’est pas prévu pour les adresses YouTube ;
- certaines vidéos interdisent la lecture dans les applications : le lecteur propose alors **Regarder sur YouTube** ;
- elle n’écrit pas de commentaire et ne permet pas d’aimer une vidéo (cela demande un compte Google) : les commentaires sont en lecture seule ;
- elle **ne reprend pas l’historique de recherche ou de visionnage du compte YouTube de l’utilisateur** (inaccessible par l’API, voir « Pour vous ») et ne retrouve pas ses recherches dans l’application YouTube : ses recherches récentes sont locales à NovaStream ;
- elle ne reproduit pas les onglets Instagram, Facebook et Image ni les filtres Type, Durée et Date d’ajout d’autres applications : la recherche propose Tout, Listes de lecture et les catégories ;
- elle ne garde pas de données YouTube plus de 30 jours (listes : 7 jours au plus, images : 25 jours, commentaires : jamais sur le disque) ;
- elle ne demande aucun compte et ne stocke aucun jeton ; la clé d’API YouTube n’est jamais dans l’APK.

## Comment ça marche

```
Application Android ──► Serveur NovaStream ──► API YouTube Data v3
(Compose, Room)         (Cloudflare Worker + D1)
                        clé d’API, caches, limite de débit,
                        page publique /privacy
```

Pour les **listes** (accueil, recherche, vidéos enregistrées, vidéos liées, commentaires), l’application ne parle jamais directement à l’API YouTube : elle interroge le serveur du dossier [`backend/`](backend/README.md), qui garde la clé d’API et économise le quota (il renvoie aussi la photo de chaque chaîne et le nombre de « J’aime »). Pour la **lecture**, le lecteur officiel de YouTube se connecte à YouTube lui-même. Sur le téléphone, Room conserve les vidéos enregistrées et la bibliothèque ; les listes sont mises en cache 7 jours au plus pour l’affichage hors ligne, les images 25 jours au plus, et les centres d’intérêt, recherches récentes et statuts enregistrés restent dans des préférences privées de l’application.

## Installer l’application (test)

1. Ouvre l’onglet **Actions** du dépôt, puis la dernière exécution réussie de « Android build ».
2. Télécharge l’artefact **NovaStream-debug** (un zip qui contient `app-debug.apk`).
3. Copie l’APK sur le téléphone et ouvre-le (Android demande d’autoriser l’installation depuis cette source).

## Signature

Android n’installe une mise à jour que si l’APK est signé avec **la même clé** que la version déjà installée. Sans réglage, la CI signe chaque APK avec une clé de débogage différente : il faut alors désinstaller l’ancienne version à chaque fois.

Pour garder une signature stable, ajoute **une seule fois** le secret GitHub `DEBUG_KEYSTORE_BASE64` (Settings, Secrets and variables, Actions, New repository secret) avec le contenu du fichier `.b64` généré ainsi :

```bash
keytool -genkeypair -keystore novastream-debug.keystore -storetype PKCS12 \
  -alias androiddebugkey -storepass android -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
base64 -w0 novastream-debug.keystore > novastream-debug.keystore.b64   # macOS : base64 -i novastream-debug.keystore
```

Cette clé est une clé de **débogage** : son mot de passe (« android ») est public, elle sert seulement à garder une signature stable entre les APK de test. Elle ne doit jamais servir pour Google Play, et aucun fichier `.keystore` ou `.jks` ne doit entrer dans le dépôt (ils sont ignorés par git).

Les changements décrits ici n’ont modifié ni l’`applicationId` (`com.novastream.app`), ni le nom, ni l’icône, ni la configuration de signature : une mise à jour s’installe par-dessus la version précédente **si la clé de signature est la même** (secret `DEBUG_KEYSTORE_BASE64` ajouté ; la CI affiche un avertissement tant qu’il manque).

Changer d’`applicationId` ou de clé de signature crée une application distincte : l’ancienne reste installée à côté et ses données ne sont pas transférées.

## Compiler soi-même

Android Studio récent (ou JDK 17 et SDK Android 36) et Gradle 8.13. Le dépôt ne contient pas encore `gradlew` : Android Studio utilise sa propre installation ; pour l’ajouter, lance le workflow **Generate Gradle wrapper** (onglet Actions).

```bash
gradle assembleDebug testDebugUnitTest
# Options : adresse du serveur et e-mail de contact
gradle assembleDebug -PnovaApiBase=https://mon-serveur.example -PnovaContactEmail=contact@exemple.org
```

L’APK se trouve dans `app/build/outputs/apk/debug/`.

## Serveur

Le dossier [`backend/`](backend/README.md) contient le Worker Cloudflare (adresses, déploiement, variables, quota YouTube, nettoyage de l’ancienne connexion Google).

## Confidentialité et règles YouTube

- La politique de confidentialité s’affiche au premier lancement (l’application ne s’utilise qu’après acceptation), puis dans l’onglet **Moi**, et est publiée en page web sur `/privacy` du serveur : `https://novastream-oauth.ir-amanimulonkusu243.workers.dev/privacy` (adresse à donner à Google Play).
- Son texte a une **source unique** : `app/src/main/res/values/strings.xml` (clés `privacy_*`). Après l’avoir modifié : `python3 tools/sync_privacy_page.py`, redéployer le serveur, puis augmenter `CURRENT_POLICY_VERSION` dans `AppPreferences.kt` pour que l’application redemande l’acceptation. La CI vérifie que la page et l’application disent la même chose.
- L’adresse e-mail de contact (`novaContactEmail` dans `gradle.properties`, `CONTACT_EMAIL` sur le serveur) est vide pour l’instant : la section « Contact » n’apparaît pas tant qu’elle n’est pas renseignée. **À renseigner avant la publication.**

## Icône

L’icône vient de `design/icon-master.png`. Pour la changer, remplace ce fichier puis lance `python3 tools/generate_icons.py` (Pillow et numpy) : le script produit les icônes classiques, l’icône adaptative d’Android 8+ et la version 512 px demandée par Google Play.

## Tests

- Application : `gradle testDebugUnitTest` (formats, âge des vidéos, adresses web et règles de navigation, jeu, noms de fichiers, décodage JSON YouTube dont listes de lecture, thème, langue, « À suivre », centres d’intérêt et classement « Pour vous », historique de recherche, historique des vidéos ouvertes, fraîcheur des listes, vidéos liées, commentaires, petite fenêtre, téléchargeur (adresses, noms, qualités, analyse), liste et tri de « Mes dossiers », espace privé, vitesse et temps restant). La CI les lance à chaque poussée.
- Serveur : `cd backend && npm test`.

## Avant de publier sur Google Play

1. Confirmer l’identifiant d’application `com.novastream.app` (`app/build.gradle.kts`) : impossible à changer après la publication.
2. Renseigner l’adresse e-mail de contact (voir plus haut).
3. Le raccourci « 1XBET » (site de paris, très risqué pour Google Play) a été remplacé par **WhatsApp**. Relire la politique de Google Play sur les contenus d’autres personnes et la propriété intellectuelle avant de publier la fonction « Statuts WhatsApp » ; le raccourci « Status » affiche l’icône de l’application WhatsApp installée (ou, à défaut, celle du site ; ceux de Netflix, Facebook, Snapchat… affichent celle du leur) : vérifier les règles de marque de chacun et la règle de Google Play sur l’usurpation d’identité, et remplacer par des icônes neutres si besoin ; remplir la déclaration « Sécurité des données » (dossier des statuts lu sur le téléphone, rien envoyé).
4. Demander à YouTube une extension de quota (formulaire de conformité des services API) : le quota gratuit est de 10 000 unités par jour, une recherche en coûte 100 (la recherche mixte vidéos + listes de lecture en coûte 2 de plus) et les photos de chaînes ajoutent 1 unité par page de résultats.
5. Respecter les règles de l’API YouTube pour toute fonction payante : l’accès aux vidéos YouTube et à leur lecture ne peut pas être vendu, les revenus doivent venir d’autre chose. La rubrique **Premium** du menu n’est aujourd’hui qu’un écran « Bientôt disponible » : choisir ce qu’il vendra, puis brancher Google Play Billing (compte Play Console requis) avant d’y ajouter un bouton d’achat.
6. Créer la clé de publication (Play App Signing), puis configurer et tester le build de release (R8 / minification) : seul le build de débogage est testé aujourd’hui.
7. Remplir la fiche Play : politique de confidentialité, questionnaire « Sécurité des données », classification du contenu.
8. Essayer sur un vrai téléphone, avant toute publication : lecture de plusieurs vidéos (dont une qui interdit l’intégration), plein écran et rotation, navigateur intégré (Google, un site https, une page en erreur), changement de thème, commentaires et « Autres vidéos », défilement de l’accueil, petite fenêtre (vidéo du téléphone puis bouton Accueil), bouton rond rouge sur un site (feuille de choix, téléchargement, Mes dossiers, partage, espace privé avec le code du téléphone). Ces écrans n’ont été compilés que par la CI, jamais lancés sur un appareil.

## Structure du dépôt

```
app/                          application Android
  src/main/java/…/novastream/ data, util, youtube, download, sites, whatsapp, ui (dont ui/menu : menu latéral et ses écrans)
  src/main/res/values(-en)/   textes en français (référence) et en anglais
  src/test/                   tests JUnit
backend/                      serveur Cloudflare Worker et ses tests
design/icon-master.png        image d’origine de l’icône
tools/generate_icons.py       régénère toutes les tailles d’icône
tools/sync_privacy_page.py    recopie la politique de confidentialité vers le serveur
.github/workflows/            CI Android, CI serveur, génération du wrapper Gradle
```
