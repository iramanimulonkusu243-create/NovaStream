# NovaStream

NovaStream est une application Android (Kotlin, Jetpack Compose) pour **découvrir et regarder des vidéos YouTube sans quitter l’application**, **naviguer sur le Web avec un navigateur intégré** et **regarder les vidéos de son téléphone**. Elle fonctionne **sans compte** : aucune connexion Google n’est demandée. Le thème est **clair par défaut** et se change dans **Moi, Paramètres**.

## L’application

| Onglet | Ce qu’on y trouve |
| --- | --- |
| **Accueil** | vidéos populaires par catégorie (Tout, Musique, Actualités, Divertissement, Sport, Technologie, Films, Éducation) avec la **photo de chaque chaîne**, recherche, raccourcis vers des sites (Google en premier), défilement infini. Toucher une miniature **lit la vidéo dans l’application** ; saisir une adresse web (ou toucher un raccourci) l’ouvre dans le **navigateur intégré**. Les dernières vidéos restent visibles hors ligne, 7 jours au plus. Le catalogue « Tous les sites » (recherche, catégories, favoris, récents) s’ouvre depuis les raccourcis. |
| **Lecture** (écran ouvert depuis une miniature) | lecteur YouTube intégré (qualité, sous-titres, vitesse et plein écran du lecteur officiel), photo et nom de la chaîne, vues, âge, nombre de « J’aime » (lecture seule), Enregistrer, Partager, YouTube, puis **À suivre** (les autres vidéos de la liste d’où l’on vient). En paysage, la vidéo occupe tout l’écran. |
| **Shorts** | la page YouTube Shorts, dans le navigateur intégré. |
| **Dossiers** | vidéos YouTube enregistrées (elles se lisent dans l’application), vidéos du téléphone (lecteur intégré, reprise là où on s’était arrêté) et lien direct vers un fichier vidéo (mp4, webm…) à lire ou télécharger quand on en a le droit. |
| **Moi** | statistiques, **Paramètres (apparence : clair par défaut, sombre ou comme le téléphone)**, jeu, partage de l’application, vidage des caches (y compris les cookies du navigateur intégré), politique de confidentialité, Conditions d’utilisation de YouTube. |

### Navigateur intégré

Toute adresse web s’ouvre **dans l’application**, jamais dans un autre navigateur : saisie sur l’accueil, raccourcis, catalogue de sites, liens légaux. Il démarre sur la page d’accueil de Google (avec son logo) ; la barre du haut accepte une adresse ou une recherche, et la barre du bas donne précédent, suivant, accueil Google et actualiser.

Règles de sécurité (fonctions testées : `decideNavigation`, `resolveWebAddress`) : seules les pages **https** s’affichent (une adresse http est passée en https) ; pas de contenu mixte ; certificat invalide = refus, sans bouton « continuer quand même » ; pas d’accès aux fichiers de l’application ; pas de cookies tiers ; les schémas `intent:`, `market:`, `file:`, `javascript:` et autres sont ignorés ; `mailto:`, `tel:` et `sms:` sont confiés à l’application du téléphone ; téléchargements, caméra, micro et position refusés. La connexion à un compte Google ne fonctionne pas dans un navigateur intégré (Google la refuse).

### Ce que l’application ne fait pas, volontairement

Pour respecter les règles de l’API YouTube et de Google Play :

- elle lit les vidéos YouTube **uniquement avec le lecteur intégré officiel de YouTube** (API IFrame, bibliothèque [android-youtube-player](https://github.com/PierfrancescoSoffritti/Android-YouTube-Player)) : rien n’est dessiné par-dessus, ni publicité retirée, ni vidéo extraite ;
- elle ne propose **ni téléchargement de vidéos YouTube, ni lecture en arrière-plan ou « piste audio seule », ni fenêtre flottante (popup)** pour ces vidéos : ces fonctions, courantes dans certaines applications concurrentes, sont interdites par les règles de l’API YouTube. Le lien direct (Dossiers) n’est pas prévu pour les adresses YouTube ;
- certaines vidéos interdisent la lecture dans les applications : le lecteur propose alors **Regarder sur YouTube** ;
- elle n’affiche pas les commentaires et ne permet pas d’aimer une vidéo (cela demande un compte Google) ;
- elle ne garde pas de données YouTube plus de 7 jours ;
- elle ne demande aucun compte et ne stocke aucun jeton ; la clé d’API YouTube n’est jamais dans l’APK.

## Comment ça marche

```
Application Android ──► Serveur NovaStream ──► API YouTube Data v3
(Compose, Room)         (Cloudflare Worker + D1)
                        clé d’API, caches, limite de débit,
                        page publique /privacy
```

Pour les **listes** (accueil, recherche, vidéos enregistrées), l’application ne parle jamais directement à l’API YouTube : elle interroge le serveur du dossier [`backend/`](backend/README.md), qui garde la clé d’API et économise le quota (il renvoie aussi la photo de chaque chaîne et le nombre de « J’aime »). Pour la **lecture**, le lecteur officiel de YouTube se connecte à YouTube lui-même. Sur le téléphone, Room conserve les vidéos enregistrées et la bibliothèque ; le flux est mis en cache 7 jours pour l’affichage hors ligne.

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

- Application : `gradle testDebugUnitTest` (formats, âge des vidéos, adresses web et règles de navigation, jeu, noms de fichiers, décodage JSON YouTube, thème, « À suivre »). La CI les lance à chaque poussée.
- Serveur : `cd backend && npm test`.

## Avant de publier sur Google Play

1. Confirmer l’identifiant d’application `com.novastream.app` (`app/build.gradle.kts`) : impossible à changer après la publication.
2. Renseigner l’adresse e-mail de contact (voir plus haut).
3. Décider du raccourci « 1XBET » de l’accueil (`HomeScreen.kt`) : c’est un site de paris, et la politique de Google Play sur les jeux d’argent est stricte. Recommandation : le retirer.
4. Demander à YouTube une extension de quota (formulaire de conformité des services API) : le quota gratuit est de 10 000 unités par jour, une recherche en coûte 100 et les photos de chaînes ajoutent 1 unité par page de résultats.
5. Respecter les règles de l’API YouTube pour toute fonction payante : l’accès aux vidéos YouTube et à leur lecture ne peut pas être vendu, les revenus doivent venir d’autre chose.
6. Créer la clé de publication (Play App Signing), puis configurer et tester le build de release (R8 / minification) : seul le build de débogage est testé aujourd’hui.
7. Remplir la fiche Play : politique de confidentialité, questionnaire « Sécurité des données », classification du contenu.
8. Essayer sur un vrai téléphone, avant toute publication : lecture de plusieurs vidéos (dont une qui interdit l’intégration), plein écran et rotation, navigateur intégré (Google, un site https, une page en erreur), changement de thème. Ces écrans n’ont été compilés que par la CI, jamais lancés sur un appareil.

## Structure du dépôt

```
app/                          application Android
  src/main/java/…/novastream/ data, util, youtube, download, sites, ui
  src/test/                   tests JUnit
backend/                      serveur Cloudflare Worker et ses tests
design/icon-master.png        image d’origine de l’icône
tools/generate_icons.py       régénère toutes les tailles d’icône
tools/sync_privacy_page.py    recopie la politique de confidentialité vers le serveur
.github/workflows/            CI Android, CI serveur, génération du wrapper Gradle
```
