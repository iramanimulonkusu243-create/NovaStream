# NovaStream

NovaStream est une application Android (Kotlin, Jetpack Compose) pour **découvrir et regarder des vidéos YouTube sans quitter l’application**, **naviguer sur le Web avec un navigateur intégré** (et **y télécharger** images, vidéos, sons et fichiers, sauf sur YouTube), **regarder les vidéos de son téléphone** et **enregistrer les statuts WhatsApp déjà regardés**. Elle fonctionne **sans compte** : aucune connexion Google n’est demandée. Le thème et la langue **suivent ceux du téléphone par défaut** (clair ou sombre ; français ou anglais) et se changent dans le menu latéral (**Thème**, **Langue**) ou dans **Moi, Paramètres**. Un **menu latéral** (bouton en haut à gauche, ou glissement depuis le bord gauche de l’écran) donne accès à toutes les rubriques (voir plus bas), en français ou en anglais.

## L’application

| Onglet | Ce qu’on y trouve |
| --- | --- |
| **Accueil** | en haut, une barre de recherche (un appui ouvre l’**écran de recherche**) et l’icône **Téléchargements**, avec une pastille quand des téléchargements sont en cours. Dessous : les catégories (**Pour vous**, Tendances, Musique, Actualités, Divertissement, Sport, Technologie, Films, Éducation), les raccourcis (Google, YouTube, Facebook, Snapchat, **Status** (les statuts WhatsApp, avec l’icône de l’application WhatsApp installée sur le téléphone), **Netflix**, Autres sites), puis, après un espace d’**environ 0,7 cm** (deux tiers de centimètre, mesuré sur l’écran du téléphone), les vidéos avec la **photo de chaque chaîne**, en défilement infini. **Quand on descend dans la liste, la barre de recherche, les catégories et les raccourcis défilent avec les vidéos** jusqu’à disparaître en haut ; **un simple geste vers le haut les fait redescendre**. Toucher une miniature **lit la vidéo dans l’application** ; saisir une adresse web (ou toucher un raccourci) l’ouvre dans le **navigateur intégré**. La liste se renouvelle **toutes les heures**. Le catalogue « Tous les sites » (recherche, catégories, favoris, récents) s’ouvre depuis les raccourcis. |
| **Lecture** (écran ouvert depuis une miniature) | lecteur YouTube intégré (qualité, sous-titres, vitesse et plein écran du lecteur officiel), photo et nom de la chaîne, vues, âge, nombre de « J’aime » (lecture seule), Enregistrer, Partager, YouTube, les **commentaires** (feuille du bas), puis **À suivre** : des vidéos **liées** à celle qu’on regarde (même chaîne, même artiste ou même titre, même langue, même pays, même catégorie). Un bouton rond **rouge profond « retour en haut »** apparaît, **au centre en bas de l’écran**, dès qu’on descend dans la page. En paysage, la vidéo occupe tout l’écran. Dans le lecteur, choisir une vidéo de la liste « Autres vidéos » la lit **dans NovaStream** (voir « Commentaires, vidéos liées et Autres vidéos »). |
| **Shorts** | la page YouTube Shorts, dans le navigateur intégré, **avec le son** (la lecture automatique n’est autorisée que dans cet onglet ; ailleurs, une page ne peut pas lancer un son toute seule). Sur le premier Short du fil, **tirer l’écran vers le bas** (en partant du haut) recharge le fil ; sur les autres Shorts ce geste ramène au Short précédent, comme sur YouTube. L’icône de l’onglet est un dessin propre à NovaStream (vidéo verticale), pas le logo de YouTube Shorts. |
| **Mes dossiers** | le même écran que l’icône Téléchargements de l’accueil, à cinq onglets : **Téléchargements** (en cours, avec vitesse et temps restant, puis terminés, et statuts WhatsApp enregistrés), **Vidéos**, **Musique**, **Privé** (verrouillé par le code du téléphone) et **Bibliothèque** (vidéos YouTube enregistrées, qui se lisent dans l’application ; vidéos du téléphone avec reprise là où on s’était arrêté ; lien direct vers un fichier vidéo (mp4, webm…) à lire ou télécharger quand on en a le droit). Le titre et les onglets défilent avec la liste (ils reviennent dès qu’on remonte). Voir « Mes dossiers » plus bas. |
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
| NovaStream | **Premium** | **cachée pour l’instant** : il n’y a encore rien à vendre (voir plus bas) |
| | **Partager** | la feuille de partage d’Android avec l’adresse de l’application sur Google Play |
| | **Comment utiliser** | guide en sept étapes, chacune avec un bouton **Ouvrir** vers l’écran concerné (remplace « Aide et assistance ») |
| | **À propos** | version, description, informations légales, contact (si l’e-mail est renseigné) et logiciels libres utilisés |
| Pied du menu | **Mon compte** | ouvre l’écran **Moi** |

- Il n’y avait **pas de menu latéral** avant : ni onglet « Jeux », ni « Aide et assistance ». Le seul jeu était la ligne « Mini-jeu : devine le nombre » de l’écran Moi : elle est retirée (l’écran du jeu et ses tests restent dans le code, sans accès depuis l’application).
- **Premium** est **cachée du menu** tant qu’il n’y a rien à vendre (`SHOW_PREMIUM = false` dans `ui/menu/NovaDrawer.kt` ; mettre `true` la réaffiche, avec son écran honnête « Bientôt disponible »). Elle ne vend rien : pas de facturation Google Play, pas de bouton d’achat. Les règles de l’API YouTube interdisent de faire payer la lecture de vidéos YouTube ou l’accès à leurs données ; un futur Premium ne pourra donc porter que sur d’autres fonctions (idées à valider : thèmes de couleurs, verrouillage de l’application par empreinte ou code, chiffrement de l’espace privé de « Mes dossiers », qui est gratuit pour l’instant). Le bouton « Donner mon avis » n’apparaît que si l’e-mail de contact est renseigné.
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

Dans le **navigateur intégré** (jamais sur YouTube), un **bouton rond rouge profond**, avec une petite animation au toucher (enfoncement, onde, flèche qui tombe), apparaît en bas à droite de chaque image, vidéo, son ou fichier téléchargeable (PDF, archive, document…) que la page expose clairement. Quand la page contient un fichier mais qu’**aucun de ces boutons n’est visible à l’écran** (fichier plus bas dans la page, trop petit pour porter un bouton, bouton recouvert par la page), **un seul bouton flottant** du même style apparaît en bas à droite du navigateur, une demi-seconde plus tard : un appui propose le fichier principal de la page, et il s’efface dès qu’un bouton de la page est visible (jamais deux boutons à la fois). Dans les deux cas, le bouton **ne lance jamais un téléchargement à lui seul** : il ouvre, après quelques instants d’analyse, une **feuille de choix** qui propose :

- les **vidéos** de la page, de la plus petite à la plus grande qualité (144P… 1080P HD), avec leur poids quand le site l’indique, les **sons** (128K, 256K, MP3, M4A…), les **images** et les autres **fichiers** ;
- **Son seulement (M4A)**, en tête de la rubrique Musique quand la page contient une vidéo : NovaStream télécharge la **vidéo la plus légère dont le format peut contenir du son AAC** (MP4, M4V ou MOV d’abord ; WebM, AVI, FLV et autres formats sans AAC ne sont jamais choisis, et l’option disparaît si la page n’en propose pas d’autre) dans Téléchargements, puis en **extrait la piste audio AAC**, sans la recompresser, dans `Musique/NovaStream`, et retire la vidéo une fois le son enregistré (voir « Mes dossiers ») ;
- le **nom** du fichier (bouton **Renommer**) et le **dossier**, toujours dans un sous-dossier `NovaStream`, avec l’espace libre. Sur Android 9 et moins, **Modifier** permet de choisir Téléchargements, Films, Musique, Images ou Documents ; **dès Android 10**, le gestionnaire de téléchargements d’Android n’accepte, sans permission de stockage, que **Téléchargements** : le bouton Modifier n’apparaît donc pas ;
- le gros bouton rouge **TÉLÉCHARGER**, qui lance le téléchargement et ouvre **Mes dossiers**.

Règles : seules les adresses **https** sont proposées (une adresse http est passée en https) ; les fichiers **blob:, data:, les flux HLS/DASH et les contenus protégés** ne s’enregistrent pas (la feuille le dit) ; les cookies d’un site ne sont envoyés qu’à ce site, jamais à un autre ; chaque fichier est vérifié avant d’être proposé (type, poids, redirections suivies, cinq au plus). Les **vidéos YouTube ne sont jamais téléchargeables** : aucun bouton n’y apparaît (règles de l’API YouTube).

Limites, dites sans détour :

- le bouton n’apparaît que pour un fichier dont la page **donne l’adresse** (balises vidéo, audio, image, lien, cadre, ou lien « télécharger » reconnu). Un bouton « Télécharger » dont l’adresse n’est fabriquée par le script du site qu’au moment de l’appui, ou un flux **blob:**, **HLS/DASH** ou protégé, ne peut pas être enregistré ;
- les vidéos d’un cadre (iframe) venant d’un autre site ne sont détectées que si la version de WebView du téléphone permet d’y lancer le script de NovaStream dès le chargement de la page ;
- « Renommer » change le nom **affiché** dans NovaStream, pas le nom du fichier sur le téléphone ;
- « Son seulement » **n’encode rien** : il recopie la piste audio AAC de la vidéo (pas de choix de qualité audio, pas de MP3). Si le format de la vidéo ne permet pas de savoir à l’avance quel son elle contient (MKV, 3GP…) et que le son n’est pas en AAC, l’application le dit et **garde la vidéo**. Le nom du fichier M4A reprend le titre sans l’extension de la vidéo (`clip.mp4` donne `clip.m4a`, jamais `clip.mp4.m4a`). Comme il faut d’abord télécharger la vidéo la plus légère, cette option consomme **plus de données** que le son seul.

### Mes dossiers

L’icône en haut à droite de l’accueil et l’onglet **Mes dossiers** de la barre du bas ouvrent **le même écran** :

- **Téléchargements** : « En cours de téléchargement » (miniature avec la qualité et la durée, avancement, **vitesse** et **temps restant**, « En attente… » tant que rien n’est reçu ; trois lignes, puis **Afficher plus**), puis « Téléchargé » (miniature, nom, `taille | TYPE | date` ; huit lignes, puis **Tous les fichiers**) ; les statuts WhatsApp enregistrés y figurent aussi ;
- **Vidéos** et **Musique** : les fichiers terminés, filtrés par type ;
- **Privé** : voir plus bas ;
- **Bibliothèque** : l’ancien écran « Mes vidéos » (vidéos YouTube enregistrées, vidéos du téléphone, lien direct).

Le **titre et les onglets défilent avec la liste** quand on descend et reviennent dès qu’on remonte ; ils restent en place pendant une sélection et tant que l’onglet Privé est verrouillé. En haut à droite, la **corbeille** démarre la **sélection** (un appui long sur un fichier aussi) pour en supprimer plusieurs d’un coup ; les **trois points** choisissent le **tri** (date, nom ou taille). Chaque fichier a un menu : **Ouvrir** (vidéo ou son dans le lecteur de NovaStream, image en grand, autre fichier dans une application du téléphone), **Renommer**, **Partager**, **Extraire le son (M4A)** (vidéos hors espace privé), **Déplacer vers l’espace privé**, **Informations**, **Ouvrir la page d’origine** et **Supprimer** ; un téléchargement en cours se **annule** ou se rouvre sur sa page d’origine.

**Extraire le son (M4A).** Cette action recopie la piste audio AAC d’une **vidéo**, sans la recompresser, dans `Musique/NovaStream` ; la vidéo est **conservée**. Une fenêtre avec une barre de progression et **Annuler** s’affiche pendant l’opération, une seule à la fois. Si la vidéo n’a pas de piste AAC (WebM : Opus ou Vorbis), si la copie échoue ou si la mémoire du téléphone manque, rien n’est enregistré et la vidéo reste intacte. **Annuler** supprime aussi le M4A déjà écrit si l’annulation arrive au dernier moment : jamais de fichier orphelin. Le M4A est inscrit **tout de suite** dans la musique du téléphone, avec son poids et sa date, y compris sur Android 9 et moins, et le nom affiché est le nom réellement enregistré (Android 10 et plus peut ajouter « (1) » si le nom existe déjà). Les fichiers temporaires d’une extraction interrompue sont nettoyés au lancement suivant. L’extraction n’a lieu que **pendant que Mes dossiers est ouvert** : pour un téléchargement « Son seulement », elle démarre quand la vidéo est reçue et, si on quitte l’écran avant la fin, **reprend à la prochaine ouverture** (la vidéo n’est retirée qu’une fois le son enregistré). Sur Android 9 et moins, Android demande d’abord l’autorisation d’écrire dans le stockage.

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

Toute adresse web s’ouvre **dans l’application**, jamais dans un autre navigateur : saisie sur l’accueil, raccourcis, catalogue de sites, liens légaux. Il démarre sur la page d’accueil de Google (avec son logo) ; la barre du haut accepte une adresse ou une recherche, et la barre du bas donne précédent, suivant, accueil Google et actualiser.

Règles de sécurité (fonctions testées : `decideNavigation`, `resolveWebAddress`) : seules les pages **https** s’affichent (une adresse http est passée en https) ; pas de contenu mixte ; certificat invalide = refus, sans bouton « continuer quand même » ; pas d’accès aux fichiers de l’application ; pas de cookies tiers ; les schémas `intent:`, `market:`, `file:`, `javascript:` et autres sont ignorés ; `mailto:`, `tel:` et `sms:` sont confiés à l’application du téléphone ; caméra, micro et position refusés ; les téléchargements ne se font que par un bouton rond rouge profond (celui de la page ou le bouton flottant) et sa feuille de choix (jamais automatiquement, jamais sur YouTube). La connexion à un compte Google ne fonctionne pas dans un navigateur intégré (Google la refuse).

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

Pour garder une signature stable, ajoute **une seule fois** ces quatre secrets GitHub (Settings, Secrets and variables, Actions, New repository secret) :

| Secret | Contenu |
| --- | --- |
| `DEBUG_KEYSTORE_BASE64` | le contenu du fichier `.b64` généré par la commande ci-dessous |
| `DEBUG_KEY_ALIAS` | l’alias de la clé (`androiddebugkey` avec la commande ci-dessous) |
| `DEBUG_KEYSTORE_PASSWORD` | le mot de passe du fichier de clés (`android` avec la commande ci-dessous) |
| `DEBUG_KEY_PASSWORD` | le mot de passe de la clé (`android` avec la commande ci-dessous) |

Le fichier se génère ainsi :

```bash
keytool -genkeypair -keystore novastream-debug.keystore -storetype PKCS12 \
  -alias androiddebugkey -storepass android -keypass android \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
base64 -w0 novastream-debug.keystore > novastream-debug.keystore.b64   # macOS : base64 -i novastream-debug.keystore
```

Chaque secret se colle **tel quel, sur une seule ligne**, sans espace ni retour à la ligne à la fin. Si tu choisis d’autres alias ou mots de passe que ceux de la commande, mets les mêmes dans les secrets. Quand `DEBUG_KEYSTORE_BASE64` est présent mais qu’un des trois autres secrets manque, la CI s’arrête et nomme le secret absent ; quand `DEBUG_KEYSTORE_BASE64` est absent, elle signe avec une clé temporaire et affiche un avertissement.

Cette clé est une clé de **débogage** : elle sert seulement à garder une signature stable entre les APK de test. Elle ne doit jamais servir pour Google Play, et aucun fichier `.keystore` ou `.jks` ne doit entrer dans le dépôt (ils sont ignorés par git).

Les changements décrits ici n’ont modifié ni l’`applicationId` (`com.novastream.app`), ni le nom, ni l’icône, ni la configuration de signature : une mise à jour s’installe par-dessus la version précédente **si la clé de signature est la même** (les quatre secrets ci-dessus ajoutés ; la CI affiche un avertissement tant que `DEBUG_KEYSTORE_BASE64` manque).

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

Le workflow **Deploy backend to Cloudflare** (`.github/workflows/deploy-backend.yml`) déploie le Worker `novastream-oauth` **à chaque modification de `backend/` fusionnée dans `main`**, ou à la demande depuis l’onglet Actions. **Fusionner une Pull Request qui touche `backend/` met donc le serveur en production.** Il lit deux secrets GitHub : `CLOUDFLARE_API_TOKEN` (le jeton seul, sur une seule ligne : jamais la commande `curl` de test qui sert à le vérifier) et `CLOUDFLARE_ACCOUNT_ID`. Le jeton ne doit jamais être écrit dans le dépôt, une issue ou une conversation ; s’il l’a été, il faut le révoquer dans Cloudflare et en créer un nouveau.

## Confidentialité et règles YouTube

- La politique de confidentialité s’affiche au premier lancement (l’application ne s’utilise qu’après acceptation), puis dans l’onglet **Moi**, et est publiée en page web sur `/privacy` du serveur : `https://novastream-oauth.ir-amanimulonkusu243.workers.dev/privacy` (adresse à donner à Google Play).
- Son texte a une **source unique** : `app/src/main/res/values/strings.xml` (clés `privacy_*`). Après l’avoir modifié : `python3 tools/sync_privacy_page.py`, redéployer le serveur, puis augmenter `CURRENT_POLICY_VERSION` dans `AppPreferences.kt` pour que l’application redemande l’acceptation. La CI vérifie que la page et l’application disent la même chose.
- L’adresse e-mail de contact (`novaContactEmail` dans `gradle.properties`, `CONTACT_EMAIL` sur le serveur) est vide pour l’instant : la section « Contact » n’apparaît pas tant qu’elle n’est pas renseignée. **À renseigner avant la publication.**

## Icône

L’icône vient de `design/icon-master.png`. Pour la changer, remplace ce fichier puis lance `python3 tools/generate_icons.py` (Pillow et numpy) : le script produit les icônes classiques, l’icône adaptative d’Android 8+ et la version 512 px demandée par Google Play.

## Tests

- Application : `gradle testDebugUnitTest` (formats, âge des vidéos, adresses web et règles de navigation, jeu, noms de fichiers, décodage JSON YouTube dont listes de lecture, thème, langue, « À suivre », centres d’intérêt et classement « Pour vous », historique de recherche, historique des vidéos ouvertes, fraîcheur des listes, vidéos liées, commentaires, petite fenêtre, téléchargeur (adresses, noms, qualités, analyse, script injecté dans les pages, bouton flottant, dossiers d’enregistrement, extraction du son M4A), défilement de l’en-tête, liste et tri de « Mes dossiers », espace privé, vitesse et temps restant). La CI les lance à chaque poussée.
- Serveur : `cd backend && npm test`.

## Avant de publier sur Google Play

1. Confirmer l’identifiant d’application `com.novastream.app` (`app/build.gradle.kts`) : impossible à changer après la publication.
2. Renseigner l’adresse e-mail de contact (voir plus haut).
3. Le raccourci « 1XBET » (site de paris, très risqué pour Google Play) a été remplacé par **WhatsApp**. Relire la politique de Google Play sur les contenus d’autres personnes et la propriété intellectuelle avant de publier la fonction « Statuts WhatsApp » ; le raccourci « Status » affiche l’icône de l’application WhatsApp installée (ou, à défaut, celle du site ; ceux de Netflix, Facebook, Snapchat… affichent celle du leur) : vérifier les règles de marque de chacun et la règle de Google Play sur l’usurpation d’identité, et remplacer par des icônes neutres si besoin ; remplir la déclaration « Sécurité des données » (dossier des statuts lu sur le téléphone, rien envoyé).
4. Demander à YouTube une extension de quota (formulaire de conformité des services API) : le quota gratuit est de 10 000 unités par jour, une recherche en coûte 100 (la recherche mixte vidéos + listes de lecture en coûte 2 de plus) et les photos de chaînes ajoutent 1 unité par page de résultats.
5. Respecter les règles de l’API YouTube pour toute fonction payante : l’accès aux vidéos YouTube et à leur lecture ne peut pas être vendu, les revenus doivent venir d’autre chose. La rubrique **Premium** du menu est aujourd’hui **cachée** (`SHOW_PREMIUM` dans `NovaDrawer.kt`) et son écran n’est qu’un « Bientôt disponible » : choisir ce qu’elle vendra, puis brancher Google Play Billing (compte Play Console requis) avant de la réafficher avec un bouton d’achat.
6. Créer la clé de publication (Play App Signing), puis configurer et tester le build de release (R8 / minification) : seul le build de débogage est testé aujourd’hui.
7. Remplir la fiche Play : politique de confidentialité, questionnaire « Sécurité des données », classification du contenu.
8. Essayer sur un vrai téléphone, avant toute publication : lecture de plusieurs vidéos (dont une qui interdit l’intégration), plein écran et rotation, navigateur intégré (Google, un site https, une page en erreur), changement de thème, commentaires et « Autres vidéos », défilement de l’accueil, petite fenêtre (vidéo du téléphone puis bouton Accueil), bouton rond rouge profond sur plusieurs sites (celui de la page, puis le bouton flottant ; feuille de choix, téléchargement, « Son seulement (M4A) » avec une vidéo AAC et une vidéo WebM, Mes dossiers, « Extraire le son » (dont un appui sur Annuler tout à la fin, un M4A du même nom déjà présent, et, sur Android 9, une rotation de l’écran pendant la demande d’autorisation), partage, espace privé avec le code du téléphone), et le même parcours sur un téléphone Android 9 ou moins si tu en as un. Ces écrans n’ont été compilés que par la CI, jamais lancés sur un appareil.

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
.github/workflows/            CI Android, CI serveur, déploiement du serveur, génération du wrapper Gradle
```
